package io.github.karlagathon.signumpdf.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotation
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDNonTerminalField
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Permanent redaction. For every page that has redaction areas the original page content is REMOVED and
 * replaced by a rendered image of the page with the areas painted solid black, so no text, vector path or
 * image data from the original page survives (nothing is merely covered). Text outside the areas is re-added
 * as an invisible, searchable layer from the original glyph positions; glyphs touching an area are dropped.
 * Annotations and form fields on redacted pages, document metadata, XMP, embedded files, document JavaScript,
 * bookmarks and the tag structure are removed from the copy. The file is fully rewritten (no incremental
 * update), so unreferenced old objects are not written. Always produces a NEW file.
 */
object Redactor {
    data class Result(
        val pages: Int,
        val removedText: List<String>,  // contiguous removed glyph sequences (for verification / summary)
        val keptGlyphs: Int,
        val verified: Boolean,
    )

    private fun hits(r: RectF2, x0: Float, y0: Float, x1: Float, y1: Float) =
        x0 < r.right && x1 > r.left && y0 < r.bottom && y1 > r.top

    /**
     * [render] must return the page as displayed (CropBox, /Rotate applied) at exactly widthPx x heightPx.
     */
    fun redact(
        src: File, out: File, areas: Map<Int, List<RectF2>>, dpi: Int,
        render: (page: Int, widthPx: Int, heightPx: Int) -> Bitmap?, password: String? = null,
    ): Result = PdfEngine.withDoc(src, password) { d ->
        if (d.isEncrypted) d.isAllSecurityToBeRemoved = true
        val removed = ArrayList<String>()
        var kept = 0
        val k = dpi / 72f
        val font = PdfEngine.loadFont(d)
        val pageDicts = HashSet<COSDictionary>()
        val widgetDicts = HashSet<COSDictionary>()
        val keptTextByPage = HashMap<Int, String>()

        for ((pi, rects) in areas.toSortedMap()) {
            if (rects.isEmpty() || pi !in 0 until d.numberOfPages) continue
            val page = d.getPage(pi)
            val g = PdfEngine.geom(page)
            pageDicts += page.cosObject

            // 1) classify glyphs (top-level content) before the content is discarded
            val scan = ContentScanner(page, g).scan()
            val keepGroups = ArrayList<Pair<GlyphRec, StringBuilder>>()
            val groupEnd = ArrayList<GlyphRec>()
            var cur: Pair<GlyphRec, StringBuilder>? = null
            var last: GlyphRec? = null
            val rem = StringBuilder()
            for (gl in scan.glyphs) {
                val hit = rects.any { hits(it, gl.x0, gl.y0, gl.x1, gl.y1) }
                if (hit) {
                    gl.unicode?.let { rem.append(it) }
                    cur = null; last = null
                    continue
                }
                if (rem.isNotBlank()) { removed += rem.toString().trim(); rem.clear() }
                val u = gl.unicode ?: continue
                kept++
                val l = last
                // same line = continues along the previous glyph's own text direction (works for any /Rotate)
                var gap = 0f
                val sameLine = l != null && cur != null && abs(gl.size - l.size) < 0.5f && run {
                    val dl = hypot(l.trm[0].toDouble(), l.trm[1].toDouble()).toFloat().coerceAtLeast(0.001f)
                    val ux = l.trm[0] / dl; val uy = l.trm[1] / dl
                    val dx = gl.trm[4] - l.trm[4]; val dy = gl.trm[5] - l.trm[5]
                    val along = dx * ux + dy * uy; val perp = abs(-dx * uy + dy * ux)
                    gap = along - l.adv
                    perp < max(1f, l.size * 0.35f) && gap > -l.size * 0.6f && gap < l.size * 2.2f
                }
                if (!sameLine) {
                    cur = gl to StringBuilder(u); keepGroups += cur!!; groupEnd += gl
                } else {
                    if (gap > l!!.size * 0.18f && u != " ") cur!!.second.append(' ')
                    cur!!.second.append(u); groupEnd[groupEnd.size - 1] = gl
                }
                last = gl
            }
            if (rem.isNotBlank()) removed += rem.toString().trim()
            keptTextByPage[pi] = keepGroups.joinToString("") { it.second.toString() }.replace(Regex("\\s+"), "")
            runCatching { page.annotations.filterIsInstance<PDAnnotationWidget>().forEach { widgetDicts += it.cosObject } }

            // 2) render the page as seen and burn the areas in
            val wPx = (g.width * k).roundToInt().coerceAtLeast(1)
            val hPx = (g.height * k).roundToInt().coerceAtLeast(1)
            val src0 = render(pi, wPx, hPx) ?: error("page ${pi + 1} could not be rendered")
            val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
            Canvas(bmp).apply {
                drawColor(Color.WHITE)
                drawBitmap(src0, null, android.graphics.Rect(0, 0, wPx, hPx), null)
                val p = Paint().apply { color = Color.BLACK; style = Paint.Style.FILL }
                rects.forEach { r -> drawRect(r.left * k, r.top * k, r.right * k, r.bottom * k, p) }
            }

            // 3) replace the page content and resources entirely
            page.resources = PDResources()
            page.cosObject.removeItem(COSName.getPDFName("Thumb"))
            page.cosObject.removeItem(COSName.getPDFName("PieceInfo"))
            page.cosObject.removeItem(COSName.METADATA)
            // 1.6.1: the hidden description of what Signum added (texts and pictures) goes too
            page.cosObject.removeItem(COSName.getPDFName("SignumObjects"))
            page.cosObject.removeItem(COSName.getPDFName("StructParents"))
            val img = JPEGFactory.createFromImage(d, bmp, 0.9f)
            bmp.recycle()
            val ubl = g.toUser(0f, g.height); val ubr = g.toUser(g.width, g.height); val utl = g.toUser(0f, 0f)
            PDPageContentStream(d, page, PDPageContentStream.AppendMode.OVERWRITE, true, true).use { cs ->
                cs.saveGraphicsState()
                cs.transform(Matrix(ubr[0] - ubl[0], ubr[1] - ubl[1], utl[0] - ubl[0], utl[1] - ubl[1], ubl[0], ubl[1]))
                cs.drawImage(img, 0f, 0f, 1f, 1f)
                cs.restoreGraphicsState()
                // invisible searchable text for everything that was not redacted
                if (keepGroups.isNotEmpty()) {
                    cs.beginText()
                    cs.setRenderingMode(RenderingMode.NEITHER)
                    keepGroups.forEachIndexed { i, (first, sb) ->
                        val txt = safe(font, sb.toString())
                        if (txt.isBlank()) return@forEachIndexed
                        val end = groupEnd[i]
                        val t = first.trm
                        val size = hypot(t[2].toDouble(), t[3].toDouble()).toFloat().coerceAtLeast(1f)
                        val ux = t[0] / size; val uy = t[1] / size; val vx = t[2] / size; val vy = t[3] / size
                        val span = hypot((end.trm[4] - t[4]).toDouble(), (end.trm[5] - t[5]).toDouble()).toFloat() + end.adv
                        val natural = font.getStringWidth(txt) / 1000f * size
                        cs.setFont(font, size)
                        cs.setHorizontalScaling(if (natural > 0f && span > 0f) (span / natural * 100f).coerceIn(10f, 500f) else 100f)
                        cs.setTextMatrix(Matrix(ux, uy, vx, vy, t[4], t[5]))
                        cs.showText(TextShaping.visual(txt))
                    }
                    cs.endText()
                }
            }

            // 4) annotations: keep only link annotations completely outside the areas
            val keepAnnots = ArrayList<PDAnnotation>()
            runCatching {
                for (a in page.annotations) {
                    if (a !is PDAnnotationLink) continue
                    val r = a.rectangle ?: continue
                    val p1 = g.toDisplay(r.lowerLeftX, r.lowerLeftY); val p2 = g.toDisplay(r.upperRightX, r.upperRightY)
                    if (rects.none { hits(it, min(p1[0], p2[0]), min(p1[1], p2[1]), max(p1[0], p2[0]), max(p1[1], p2[1])) }) keepAnnots += a
                }
            }
            page.annotations = keepAnnots
        }

        // 5) form fields whose widgets lived on redacted pages are removed with their values
        d.documentCatalog.acroForm?.let { form ->
            fun onRedactedPage(f: PDField) = f.widgets.any { w ->
                w.cosObject in widgetDicts || w.cosObject.getDictionaryObject(COSName.P).let { it is COSDictionary && it in pageDicts }
            }
            fun prune(list: List<PDField>): MutableList<PDField> {
                val res = ArrayList<PDField>()
                for (f in list) {
                    if (f is PDNonTerminalField) { f.children = prune(f.children); if (f.children.isNotEmpty()) res += f }
                    else if (!runCatching { onRedactedPage(f) }.getOrDefault(true)) res += f
                }
                return res
            }
            form.cosObject.removeItem(COSName.getPDFName("XFA"))
            form.fields = prune(form.fields)
            if (form.fields.isEmpty()) d.documentCatalog.cosObject.removeItem(COSName.ACRO_FORM)
        }

        // 6) document-level data that could repeat redacted content
        d.documentInformation = PDDocumentInformation()
        val cat = d.documentCatalog.cosObject
        cat.removeItem(COSName.METADATA)
        cat.removeItem(COSName.OUTLINES)
        cat.removeItem(COSName.getPDFName("StructTreeRoot"))
        cat.removeItem(COSName.getPDFName("MarkInfo"))
        cat.removeItem(COSName.getPDFName("OpenAction"))
        cat.removeItem(COSName.getPDFName("AA"))
        (cat.getDictionaryObject(COSName.NAMES) as? COSDictionary)?.let { names ->
            names.removeItem(COSName.getPDFName("EmbeddedFiles")); names.removeItem(COSName.getPDFName("JavaScript"))
        }

        PdfEngine.saveVerified(d, out)

        // 7) verification on the written file: no glyph inside an area, no removed text extractable
        val verified = PdfEngine.withDoc(out) { o ->
            areas.all { (pi, rects) ->
                if (pi !in 0 until o.numberOfPages || rects.isEmpty()) return@all true
                val pg = o.getPage(pi)
                val g = PdfEngine.geom(pg)
                val inner = rects.map { RectF2(it.left + 1f, it.top + 1f, it.right - 1f, it.bottom - 1f) }
                val leaked = ContentScanner(pg, g).scan().glyphs.any { gl -> inner.any { hits(it, gl.x0, gl.y0, gl.x1, gl.y1) } }
                val text = PDFTextStripper().apply { startPage = pi + 1; endPage = pi + 1 }.getText(o).replace(Regex("\\s+"), "")
                val keptText = keptTextByPage[pi].orEmpty()
                !leaked && removed.map { it.replace(Regex("\\s+"), "") }.filter { it.length >= 4 }
                    .none { n -> text.contains(n) && !keptText.contains(n) }
            }
        }
        Result(areas.count { it.value.isNotEmpty() }, removed, kept, verified)
    }

    private fun safe(font: PDFont, s: String): String = buildString {
        s.forEach { ch -> append(if (runCatching { font.encode(ch.toString()) }.isSuccess) ch else ' ') }
    }
}
