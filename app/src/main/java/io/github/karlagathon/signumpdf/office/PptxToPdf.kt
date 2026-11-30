package io.github.karlagathon.signumpdf.office

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import java.io.File
import kotlin.math.max

/**
 * PPTX -> PDF, one page per visible slide at the slide size. Reproduced: text boxes and placeholders (position
 * inherited from the slide layout/master when the slide omits it), paragraph alignment, bullets, bold/italic/
 * underline, sizes, colours, autofit scale, solid shape fills/outlines (rectangles, rounded rectangles,
 * ellipses), pictures, simple tables, solid slide backgrounds, groups. Not reproduced (reported): theme
 * colours/fonts and gradients, master decorations, charts, SmartArt, media, animations, EMF/WMF pictures.
 */
object PptxToPdf {
    private const val EMU = 12700f

    private class Xf(val x: Float, val y: Float, val w: Float, val h: Float)
    private class G(val ox: Float, val oy: Float, val sx: Float, val sy: Float) {
        fun map(x: Xf) = Xf(ox + x.x * sx, oy + x.y * sy, x.w * sx, x.h * sy)
    }

    fun convert(src: File, out: File): ConversionReport {
        val pkg = OoxmlPackage.open(src)
        val presPath = pkg.mainPart()?.takeIf { pkg.has(it) } ?: "ppt/presentation.xml"
        val pres = pkg.xml(presPath) ?: throw OfficeFormatException("no ppt/presentation.xml – not a PPTX file")
        val prels = pkg.rels(presPath)
        val sz = pres.child("sldSz")
        val sw = (sz?.attr("cx")?.toFloatOrNull() ?: 9144000f) / EMU
        val sh = (sz?.attr("cy")?.toFloatOrNull() ?: 6858000f) / EMU
        val notes = LinkedHashMap<String, Int>()
        fun note(k: String) { notes[k] = (notes[k] ?: 0) + 1 }

        PDDocument().use { d ->
            val c = PdfComposer(d)
            var count = 0
            for (sid in pres.child("sldIdLst")?.all("sldId").orEmpty()) {
                val path = prels[sid.attr("r:id") ?: continue] ?: continue
                val slide = pkg.xml(path) ?: continue
                if (slide.attr("show") == "0") continue
                val srels = pkg.rels(path)
                val layoutPath = srels.values.firstOrNull { it.contains("slideLayouts/") }
                val layout = layoutPath?.let { pkg.xml(it) }
                val masterPath = layoutPath?.let { lp -> pkg.rels(lp).values.firstOrNull { it.contains("slideMasters/") } }
                val master = masterPath?.let { pkg.xml(it) }

                val page = PDPage(PDRectangle(sw, sh)); d.addPage(page); count++
                PDPageContentStream(d, page).use { cs ->
                    val bg = (slide.path("cSld", "bg") ?: layout?.path("cSld", "bg") ?: master?.path("cSld", "bg"))
                    bg?.path("bgPr", "solidFill")?.let { srgb(it) }?.let { col -> c.rgb(cs, col, false); cs.addRect(0f, 0f, sw, sh); cs.fill() }
                        ?: bg?.let { if (it.first("gradFill") != null || it.first("blipFill") != null || it.child("bgRef") != null) note("theme/gradient/picture backgrounds") }
                    val tree = slide.path("cSld", "spTree") ?: return@use
                    drawTree(pkg, c, cs, sh, tree, srels, G(0f, 0f, 1f, 1f), layout, master, ::note)
                }
            }
            if (count == 0) { d.addPage(PDPage(PDRectangle(sw, sh))); count = 1; note("presentation has no visible slides") }
            PdfEngine.saveVerified(d, out)
            val list = notes.map { (k, v) -> if (v > 1) "$k ($v)" else k } + if (c.skippedImages > 0) listOf("unsupported picture formats (${c.skippedImages})") else emptyList()
            return ConversionReport(count, list, c.replacedChars)
        }
    }

    private fun srgb(fill: XNode?): Int? {
        val v = fill?.child("srgbClr")?.attr("val") ?: return null
        return v.toIntOrNull(16)?.let { it or 0xFF000000.toInt() }
    }

    private fun xf(n: XNode?): Xf? {
        val off = n?.child("off") ?: return null; val ext = n.child("ext") ?: return null
        return Xf((off.attr("x")?.toFloatOrNull() ?: 0f) / EMU, (off.attr("y")?.toFloatOrNull() ?: 0f) / EMU,
            (ext.attr("cx")?.toFloatOrNull() ?: 0f) / EMU, (ext.attr("cy")?.toFloatOrNull() ?: 0f) / EMU)
    }

    private fun ph(sp: XNode): XNode? = sp.path("nvSpPr", "nvPr", "ph") ?: sp.path("nvPicPr", "nvPr", "ph")

    private fun inherited(sp: XNode, vararg trees: XNode?): XNode? {
        val p = ph(sp) ?: return null
        val type = p.attr("type") ?: "body"; val idx = p.attr("idx")
        for (t in trees) {
            val shapes = t?.path("cSld", "spTree")?.find("sp").orEmpty()
            shapes.firstOrNull { s -> ph(s)?.let { q -> idx != null && q.attr("idx") == idx } == true }?.let { return it }
            shapes.firstOrNull { s -> ph(s)?.let { q -> (q.attr("type") ?: "body") == type || (type == "ctrTitle" && q.attr("type") == "title") || (type == "subTitle" && q.attr("type") == "body") } == true }?.let { return it }
        }
        return null
    }

    private fun drawTree(
        pkg: OoxmlPackage, c: PdfComposer, cs: PDPageContentStream, pageH: Float, tree: XNode, rels: Map<String, String>,
        g: G, layout: XNode?, master: XNode?, note: (String) -> Unit,
    ) {
        for (el in tree.children) when (el.name) {
            "sp" -> shape(c, cs, pageH, el, g, layout, master)
            "pic" -> {
                val x = xf(el.path("spPr", "xfrm")) ?: continue
                val id = el.first("blip")?.attr("r:embed") ?: continue
                val path = rels[id] ?: continue
                if (path.endsWith(".emf", true) || path.endsWith(".wmf", true) || path.endsWith(".svg", true)) { note("EMF/WMF/SVG pictures"); continue }
                val img = pkg.bytes(path)?.let { c.image(it) } ?: continue
                val m = g.map(x)
                cs.drawImage(img, m.x, pageH - m.y - m.h, m.w, m.h)
            }
            "grpSp" -> {
                val gx = el.path("grpSpPr", "xfrm")
                val off = xf(gx); val ch = gx?.child("chOff"); val che = gx?.child("chExt")
                val ng = if (off != null && ch != null && che != null) {
                    val cx = (ch.attr("x")?.toFloatOrNull() ?: 0f) / EMU; val cy = (ch.attr("y")?.toFloatOrNull() ?: 0f) / EMU
                    val cw = max(0.01f, (che.attr("cx")?.toFloatOrNull() ?: 1f) / EMU); val chh = max(0.01f, (che.attr("cy")?.toFloatOrNull() ?: 1f) / EMU)
                    val sx = off.w / cw; val sy = off.h / chh
                    val o = g.map(Xf(off.x - cx * sx, off.y - cy * sy, 0f, 0f))
                    G(o.x, o.y, g.sx * sx, g.sy * sy)
                } else g
                drawTree(pkg, c, cs, pageH, el, rels, ng, layout, master, note)
            }
            "graphicFrame" -> {
                val tbl = el.first("tbl")
                val x = xf(el.child("xfrm"))
                if (tbl != null && x != null) table(c, cs, pageH, tbl, g.map(x)) else note("charts / SmartArt / media")
            }
            "cxnSp" -> {
                val x = xf(el.path("spPr", "xfrm")) ?: continue
                val col = srgb(el.path("spPr", "ln", "solidFill")) ?: continue
                val m = g.map(x)
                c.rgb(cs, col, true); cs.setLineWidth(1f)
                cs.moveTo(m.x, pageH - m.y); cs.lineTo(m.x + m.w, pageH - m.y - m.h); cs.stroke()
            }
            else -> Unit
        }
    }

    private fun shape(c: PdfComposer, cs: PDPageContentStream, pageH: Float, sp: XNode, g: G, layout: XNode?, master: XNode?) {
        val inhL = inherited(sp, layout); val inhM = inherited(sp, master)
        val x = xf(sp.path("spPr", "xfrm")) ?: xf(inhL?.path("spPr", "xfrm")) ?: xf(inhM?.path("spPr", "xfrm")) ?: return
        val m = g.map(x)
        val spPr = sp.child("spPr")
        val geom = spPr?.child("prstGeom")?.attr("prst") ?: "rect"
        val fill = srgb(spPr?.child("solidFill"))
        val line = spPr?.child("ln")?.let { srgb(it.child("solidFill")) }
        if (fill != null || line != null) {
            cs.saveGraphicsState()
            fill?.let { c.rgb(cs, it, false) }; line?.let { c.rgb(cs, it, true); cs.setLineWidth(((spPr?.child("ln")?.attr("w")?.toFloatOrNull() ?: 12700f) / EMU).coerceAtLeast(0.5f)) }
            val bx = m.x; val by = pageH - m.y - m.h
            if (geom == "ellipse") {
                val k = 0.5523f; val rx = m.w / 2; val ry = m.h / 2; val cx = bx + rx; val cy = by + ry
                cs.moveTo(cx + rx, cy)
                cs.curveTo(cx + rx, cy + k * ry, cx + k * rx, cy + ry, cx, cy + ry); cs.curveTo(cx - k * rx, cy + ry, cx - rx, cy + k * ry, cx - rx, cy)
                cs.curveTo(cx - rx, cy - k * ry, cx - k * rx, cy - ry, cx, cy - ry); cs.curveTo(cx + k * rx, cy - ry, cx + rx, cy - k * ry, cx + rx, cy)
                cs.closePath()
            } else cs.addRect(bx, by, m.w, m.h)
            when { fill != null && line != null -> cs.fillAndStroke(); fill != null -> cs.fill(); else -> cs.stroke() }
            cs.restoreGraphicsState()
        }
        val body = sp.child("txBody") ?: return
        val type = ph(sp)?.attr("type")
        val defSize = when (type) { "title", "ctrTitle" -> 40f; "subTitle" -> 22f; "body", null -> if (ph(sp) != null) 24f else 18f; else -> 18f }
        val scale = (body.path("bodyPr", "normAutofit")?.attr("fontScale")?.toFloatOrNull() ?: 100000f) / 100000f
        val bodyPr = body.child("bodyPr")
        val li = (bodyPr?.attr("lIns")?.toFloatOrNull() ?: 91440f) / EMU; val ri = (bodyPr?.attr("rIns")?.toFloatOrNull() ?: 91440f) / EMU
        val ti = (bodyPr?.attr("tIns")?.toFloatOrNull() ?: 45720f) / EMU; val bi = (bodyPr?.attr("bIns")?.toFloatOrNull() ?: 45720f) / EMU
        val w = max(4f, m.w - li - ri)
        val isBodyPh = ph(sp) != null && (type == null || type == "body" || type == "obj")
        val laid = ArrayList<Pair<LaidLine, Align>>()
        for (p in body.all("p")) {
            val ppr = p.child("pPr")
            val al = when (ppr?.attr("algn")) { "ctr" -> Align.CENTER; "r" -> Align.RIGHT; else -> if (type == "ctrTitle" || type == "subTitle") Align.CENTER else Align.LEFT }
            val pieces = ArrayList<Piece>()
            var first: TStyle? = null
            for (r in p.children) {
                val rpr = r.child("rPr")
                val st = TStyle(
                    bold = rpr?.attr("b") == "1", italic = rpr?.attr("i") == "1",
                    size = ((rpr?.attr("sz")?.toFloatOrNull()?.div(100f)) ?: defSize) * scale,
                    color = srgb(rpr?.child("solidFill")) ?: 0xFF000000.toInt(),
                    underline = rpr?.attr("u")?.let { it != "none" } ?: false,
                )
                when (r.name) {
                    "r", "fld" -> { pieces += Piece.Txt(r.child("t")?.text?.toString() ?: "", st); if (first == null) first = st }
                    "br" -> pieces += Piece.Txt("\n", st)
                }
            }
            val bullet = ppr?.child("buChar")?.attr("char") ?: if (isBodyPh && ppr?.child("buNone") == null && pieces.isNotEmpty()) "•" else null
            if (bullet != null && pieces.isNotEmpty()) pieces.add(0, Piece.Txt("$bullet ", first ?: TStyle(size = defSize * scale)))
            val ls = c.layout(pieces, w, emptySize = defSize * scale)
            ls.forEach { laid += it to al }
        }
        val totalH = laid.sumOf { it.first.height.toDouble() }.toFloat()
        val anchor = bodyPr?.attr("anchor") ?: if (type == "ctrTitle" || type == "title") "ctr" else "t"
        var y = m.y + ti + when (anchor) { "ctr" -> max(0f, (m.h - ti - bi - totalH) / 2); "b" -> max(0f, m.h - ti - bi - totalH); else -> 0f }
        for ((l, al) in laid) y += c.drawLine(cs, pageH, l, m.x + li, y, w, al)
    }

    private fun table(c: PdfComposer, cs: PDPageContentStream, pageH: Float, tbl: XNode, box: Xf) {
        val cols = tbl.child("tblGrid")?.all("gridCol")?.map { (it.attr("w")?.toFloatOrNull() ?: 0f) / EMU }.orEmpty()
        if (cols.isEmpty()) return
        val sx = box.w / max(1f, cols.sum())
        var y = box.y
        cs.setStrokingColor(0.4f, 0.4f, 0.4f); cs.setLineWidth(0.6f)
        for (tr in tbl.all("tr")) {
            val h = max((tr.attr("h")?.toFloatOrNull() ?: 0f) / EMU, 14f)
            var x = box.x
            var rowH = h
            val cells = tr.all("tc")
            val laidCells = cells.mapIndexed { i, tc ->
                val cw = (cols.getOrNull(i) ?: 0f) * sx
                val pieces = ArrayList<Piece>()
                tc.child("txBody")?.all("p")?.forEachIndexed { pi, p ->
                    if (pi > 0) pieces += Piece.Txt("\n", TStyle(size = 12f))
                    p.all("r").forEach { r ->
                        val rpr = r.child("rPr")
                        pieces += Piece.Txt(r.child("t")?.text?.toString() ?: "", TStyle(bold = rpr?.attr("b") == "1", size = rpr?.attr("sz")?.toFloatOrNull()?.div(100f) ?: 14f))
                    }
                }
                val ls = c.layout(pieces, max(4f, cw - 8f), emptySize = 12f)
                rowH = max(rowH, ls.sumOf { it.height.toDouble() }.toFloat() + 8f)
                ls to cw
            }
            for ((ls, cw) in laidCells) {
                var ty = y + 4f
                for (l in ls) ty += c.drawLine(cs, pageH, l, x + 4f, ty, cw - 8f, Align.LEFT)
                cs.addRect(x, pageH - y - rowH, cw, rowH); cs.stroke()
                x += cw
            }
            y += rowH
        }
    }
}
