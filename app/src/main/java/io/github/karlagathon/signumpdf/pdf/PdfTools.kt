package io.github.karlagathon.signumpdf.pdf

import android.graphics.Bitmap
import kotlinx.coroutines.ensureActive
import android.graphics.BitmapFactory
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.graphics.blend.BlendMode
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDColor
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceRGB
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationTextMarkup
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDChoice
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDSignatureField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min

enum class FieldType { TEXT, CHECK, RADIO, CHOICE, SIGNATURE, OTHER }
data class FieldInfo(val name: String, val type: FieldType, val value: String, val options: List<String>, val readOnly: Boolean, val page: Int, val dateFormatAction: String? = null,
    /** first widget in display space (1.2.2, Smart Fill navigation / manual placement); null when unknown */
    val bounds: RectF2? = null)
data class OutlineEntry(val title: String, val page: Int, val level: Int)
data class SearchHit(val page: Int, val snippet: String)
data class OcrLine(val text: String, val box: RectF2) // display space of the page
enum class MarkupType { HIGHLIGHT, UNDERLINE, DASHED_UNDERLINE, STRIKEOUT }
enum class CompressLevel { LOSSLESS, BALANCED, STRONG }
enum class SearchSource { PAGE_TEXT, NOTE, ADDED_TEXT }

data class LocatedSearchHit(val page: Int, val text: String, val boxes: List<RectF2>, val source: SearchSource)

internal data class SearchOptions(val matchCase: Boolean = false, val wholeWords: Boolean = false) {
    fun matches(text: CharSequence, literal: String): Sequence<IntRange> = sequence {
        if (literal.isEmpty()) return@sequence
        fun word(cp: Int) = Character.isLetterOrDigit(cp) || when (Character.getType(cp)) {
            Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(),
            Character.ENCLOSING_MARK.toInt(), Character.CONNECTOR_PUNCTUATION.toInt() -> true
            else -> false
        }
        var cursor = 0
        while (cursor < text.length) {
            val start = text.indexOf(literal, cursor, ignoreCase = !matchCase)
            if (start < 0) break
            val end = start + literal.length
            if (!wholeWords || ((start == 0 || !word(Character.codePointBefore(text, start))) &&
                    (end == text.length || !word(Character.codePointAt(text, end))))) {
                yield(start until end)
                cursor = end
            } else cursor = start + 1
        }
    }
}

internal fun glyphMatches(chars: List<CharBox>, query: String, options: SearchOptions = SearchOptions()): List<List<RectF2>> {
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    val text = StringBuilder()
    val positions = ArrayList<CharBox?>()
    chars.forEachIndexed { index, glyph ->
        if (index > 0 && (glyph.spaceBefore || glyph.run != chars[index - 1].run)) {
            text.append(' ')
            positions.add(null)
        }
        text.append(glyph.text)
        repeat(glyph.text.length) { positions.add(glyph) }
    }
    return options.matches(text, term).map { range ->
        positions.subList(range.first, range.last + 1).filterNotNull().map { it.box }.distinct()
    }.toList()
}

data class DiffLine(val page: Int, val kind: Char, val text: String) // '+', '-'

object PdfTools {
    /** author written into new notes and comments (from the profile) */
    @Volatile var author: String = ""

    private fun clonePage(p: PDPage, dropWidgets: Boolean): PDPage {
        val dict = COSDictionary(p.cosObject)
        val copy = PDPage(dict)
        if (dropWidgets) runCatching {
            val annots = p.annotations.filter { it !is PDAnnotationWidget }
            copy.annotations = annots
        }
        return copy
    }

    /** Rebuilds the page order in place. [order] lists source page indices; repeats become copies. */
    fun reorder(src: File, out: File, order: List<Int>, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val pages = (0 until d.numberOfPages).map { d.getPage(it) }
        pages.forEach { d.pages.remove(it) }
        val used = HashSet<Int>()
        order.forEach { i -> d.addPage(if (used.add(i)) pages[i] else clonePage(pages[i], true)) }
        PdfEngine.saveVerified(d, out, order.size)
    }

    fun rotate(src: File, out: File, indices: Collection<Int>, deg: Int, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        indices.forEach { i -> val p = d.getPage(i); p.rotation = (((p.rotation + deg) % 360) + 360) % 360 }
        PdfEngine.saveVerified(d, out)
    }

    fun insertBlank(src: File, out: File, at: Int, size: PDRectangle, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val page = PDPage(size)
        if (at >= d.numberOfPages) d.addPage(page) else d.pages.insertBefore(page, d.getPage(at))
        PdfEngine.saveVerified(d, out)
    }

    fun insertFrom(src: File, other: File, out: File, at: Int, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        PdfEngine.withDoc(other) { o ->
            val n0 = d.numberOfPages
            o.pages.forEach { d.importPage(it) }
            val added = d.numberOfPages - n0
            val order = (0 until at.coerceAtMost(n0)) + (n0 until n0 + added) + (at.coerceAtMost(n0) until n0)
            val pages = (0 until d.numberOfPages).map { d.getPage(it) }
            pages.forEach { d.pages.remove(it) }
            order.forEach { d.addPage(pages[it]) }
            PdfEngine.saveVerified(d, out, n0 + added)
        }
    }

    /** Keeps only [indices] (document-level structure retained). */
    fun extract(src: File, out: File, indices: List<Int>, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val keep = indices.toSet()
        (d.numberOfPages - 1 downTo 0).forEach { if (it !in keep) d.removePage(it) }
        if (d.isEncrypted) d.isAllSecurityToBeRemoved = true
        PdfEngine.saveVerified(d, out, keep.size)
    }

    /** Unknown content, even invisible text or a very small drawing, keeps the page out of the list. */
    internal fun emptyPages(src: File, overlayPages: Set<Int>): List<Int> = PdfEngine.withDoc(src) { doc ->
        (0 until doc.numberOfPages).filter { index ->
            val page = doc.getPage(index)
            index !in overlayPages && page.annotations.isEmpty() &&
                (!page.hasContents() || PdfEngine.tokens(page).list.isEmpty())
        }
    }

    fun delete(src: File, out: File, indices: Collection<Int>, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val n = d.numberOfPages
        indices.sortedDescending().forEach { d.removePage(it) }
        PdfEngine.saveVerified(d, out, n - indices.size)
    }

    fun merge(files: List<File>, out: File) {
        val m = PDFMergerUtility()
        m.destinationFileName = out.absolutePath
        files.forEach { m.addSource(it) }
        m.mergeDocuments(MemoryUsageSetting.setupMixed(48L * 1024 * 1024))
        PdfEngine.withDoc(out) { require(it.numberOfPages > 0) }
    }

    /** Parses "1-3, 5, 8-" style ranges (1-based) into 0-based groups. */
    fun parseRanges(spec: String, pageCount: Int): List<List<Int>>? {
        val groups = ArrayList<List<Int>>()
        for (part in spec.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }) {
            val m = Regex("^(\\d*)\\s*-\\s*(\\d*)$").find(part)
            val (a, b) = if (m != null) {
                (m.groupValues[1].toIntOrNull() ?: 1) to (m.groupValues[2].toIntOrNull() ?: pageCount)
            } else { val v = part.toIntOrNull() ?: return null; v to v }
            if (a < 1 || b > pageCount || a > b) return null
            groups += (a - 1 until b).toList()
        }
        return groups.ifEmpty { null }
    }

    // ------------------------------------------------------------------ creation / conversion

    fun loadBitmapOriented(path: String, maxSide: Int): Bitmap? {
        val bmp = PdfEngine.decodeBitmapFile(path, maxSide) ?: return null
        val exif = runCatching { androidx.exifinterface.media.ExifInterface(path) }.getOrNull() ?: return bmp
        if (exif.rotationDegrees == 0 && !exif.isFlipped) return bmp
        val matrix = android.graphics.Matrix().apply {
            if (exif.isFlipped) postScale(-1f, 1f)
            postRotate(exif.rotationDegrees.toFloat())
        }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true).also {
            if (it !== bmp) bmp.recycle()
        }
    }

    /** One page per image. a4 = A4 portrait/landscape with margin, otherwise page = image aspect. */
    /**
     * One page per image. a4 = A4 portrait/landscape with margin, otherwise page = image aspect.
     * [embedJpeg]: upright JPEG files made by the app are put into the PDF as they are (no second lossy encoding).
     */
    fun imagesToPdf(images: List<File>, out: File, a4: Boolean, quality: Float, embedJpeg: Boolean = false, progress: (Int) -> Unit = {}) {
        PDDocument().use { d ->
            images.forEachIndexed { i, f ->
                val jpegAsIs = embedJpeg && (f.name.endsWith(".jpg", true) || f.name.endsWith(".jpeg", true))
                var bmp: android.graphics.Bitmap? = null
                val img: PDImageXObject
                val iw: Int; val ih: Int
                if (jpegAsIs) {
                    img = f.inputStream().use { JPEGFactory.createFromStream(d, it) }
                    iw = img.width; ih = img.height
                } else {
                    val b = loadBitmapOriented(f.absolutePath, 3000) ?: error("unreadable image ${i + 1}")
                    bmp = b
                    img = if (b.hasAlpha() && f.name.endsWith(".png", true)) LosslessFactory.createFromImage(d, b) else JPEGFactory.createFromImage(d, b, quality)
                    iw = b.width; ih = b.height
                }
                addImagePage(d, img, iw, ih, a4)
                bmp?.recycle()
                progress(i + 1)
            }
            PdfEngine.saveVerified(d, out, images.size)
        }
    }

    /**
     * 1.3.8 (user feedback 15.12.2026, Images → PDF): how a picture sits on the chosen page. The picture is never
     * stretched or deformed — its proportions always stay as they are.
     * REAL = its real size from the resolution stored in the image (300 DPI when the image has none), made smaller only
     * when it would not fit; FIT = as large as the paper allows, edge to edge (1.3.9, owner: a payment slip on portrait
     * A4 is then exactly 210 mm wide, like the real one); MARGIN = as large as fits inside a margin.
     */
    enum class ImageScale { REAL, FIT, MARGIN }

    /** dots per inch stored in the image; 300 when missing or a meaningless default (phones write 72) */
    fun imageDpi(f: File): Float = runCatching {
        val e = androidx.exifinterface.media.ExifInterface(f.absolutePath)
        val x = e.getAttributeDouble(androidx.exifinterface.media.ExifInterface.TAG_X_RESOLUTION, 0.0)
        val unit = e.getAttributeInt(androidx.exifinterface.media.ExifInterface.TAG_RESOLUTION_UNIT, 2)
        val dpi = if (unit == 3) x * 2.54 else x
        if (dpi in 100.0..1200.0) dpi.toFloat() else 300f
    }.getOrDefault(300f)

    fun imagesToPdf(images: List<File>, out: File, layout: PageLayout, scale: ImageScale, quality: Float,
                    crops: List<FloatArray?> = emptyList(), progress: (Int) -> Unit = {}) {
        val lay = layout.copy(marginPt = if (scale == ImageScale.FIT) 0f else layout.marginPt)
        PDDocument().use { d ->
            images.forEachIndexed { i, f ->
                val loaded = loadBitmapOriented(f.absolutePath, 3000) ?: error("unreadable image ${i + 1}")
                // the bitmap may be reduced on loading: the real size follows the original pixel count
                val origW = runCatching {
                    val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeFile(f.absolutePath, o); max(o.outWidth, o.outHeight)
                }.getOrDefault(0).takeIf { it > 0 } ?: max(loaded.width, loaded.height)
                val factor = origW.toFloat() / max(loaded.width, loaded.height)
                // 1.3.9: only the document — the corners the user marked (or that were found), straightened like a scan
                val quad = crops.getOrNull(i)
                val b = if (quad != null) io.github.karlagathon.signumpdf.scan.Perspective.warp(loaded, quad).also { if (it !== loaded) loaded.recycle() } else loaded
                val img = if (b.hasAlpha() && f.name.endsWith(".png", true)) LosslessFactory.createFromImage(d, b) else JPEGFactory.createFromImage(d, b, quality)
                val maxScale = if (scale == ImageScale.REAL) 72f / imageDpi(f) * factor else Float.MAX_VALUE
                addImagePage(d, img, b.width, b.height, lay, maxScale)
                b.recycle()
                progress(i + 1)
            }
            PdfEngine.saveVerified(d, out, images.size)
        }
    }

    /** 1.2.4 (owner request): paper size, orientation and margin of scanned pages in the PDF */
    private const val MM = 72f / 25.4f
    /** paper sizes in points (portrait); ID_CARD = ISO/IEC 7810 ID-1, PASSPORT = ID-3 */
    enum class Paper(val w: Float, val h: Float) {
        FIT(0f, 0f), A4(595.28f, 841.89f), A3(841.89f, 1190.55f), A5(419.53f, 595.28f), LETTER(612f, 792f), LEGAL(612f, 1008f),
        ID_CARD(53.98f * MM, 85.60f * MM), PASSPORT(88f * MM, 125f * MM)
    }
    enum class Orientation { AUTO, PORTRAIT, LANDSCAPE }
    /** the real size of what was scanned, when known: then it is placed 1:1 instead of filling the page */
    enum class RealSize(val w: Float, val h: Float) { FIT(0f, 0f), ID_CARD(85.60f * MM, 53.98f * MM), PASSPORT(125f * MM, 88f * MM) }
    data class PageLayout(val paper: Paper = Paper.A4, val orientation: Orientation = Orientation.AUTO, val marginPt: Float = 24f,
                          val realSize: RealSize = RealSize.FIT)

    /** the page box for an image of [width] × [height] pixels; the image is never stretched (aspect kept) */
    fun pageBox(layout: PageLayout, width: Int, height: Int): PDRectangle {
        if (layout.paper == Paper.FIT) {
            // 1.4.5 (owner 20.12.2026: "no white edges, only the edges of the document"): an automatic page is
            // exactly the scanned document — no white frame around it
            val scale = 842f / max(width, height)
            return PDRectangle(width * scale, height * scale)
        }
        val landscape = when (layout.orientation) {
            Orientation.AUTO -> width > height
            Orientation.PORTRAIT -> false
            Orientation.LANDSCAPE -> true
        }
        return if (landscape) PDRectangle(layout.paper.h, layout.paper.w) else PDRectangle(layout.paper.w, layout.paper.h)
    }

    fun scanPagesToPdf(
        pageCount: Int,
        out: File,
        a4: Boolean,
        lossless: (Int) -> Boolean = { false },
        layout: PageLayout? = null,
        pageLayout: (Int) -> PageLayout? = { null },
        actualSize: Boolean = false,
        /** 1.3.7 beta (item 02): an A4 sheet of independent images (ID card front / back) instead of [render] */
        sheet: ((Int) -> List<SheetImage>?)? = null,
        render: (Int) -> Triple<Bitmap, Boolean, Float>,
    ) {
        PDDocument(com.tom_roush.pdfbox.io.MemoryUsageSetting.setupTempFileOnly().setTempDir(out.parentFile)).use { document ->
            if (actualSize) {
                val viewer = com.tom_roush.pdfbox.cos.COSDictionary()
                viewer.setName(com.tom_roush.pdfbox.cos.COSName.getPDFName("PrintScaling"), "None")
                document.documentCatalog.cosObject.setItem(com.tom_roush.pdfbox.cos.COSName.getPDFName("ViewerPreferences"), viewer)
            }
            repeat(pageCount) { index ->
                io.github.karlagathon.signumpdf.data.Progress183.at(.02f + .66f * index / pageCount)
                if (sheet != null && addSheetPage(document, index, sheet)) return@repeat
                val (bitmap, monochrome, quality) = render(index)
                try {
                    val image = if (monochrome) monochromeImage(document, bitmap)
                    else if (lossless(index)) LosslessFactory.createFromImage(document, bitmap)
                    else JPEGFactory.createFromImage(document, bitmap, quality)
                    val effectiveLayout = pageLayout(index) ?: layout
                    if (effectiveLayout != null) addImagePage(document, image, bitmap.width, bitmap.height, effectiveLayout)
                    else addImagePage(document, image, bitmap.width, bitmap.height, a4)
                } finally {
                    bitmap.recycle()
                }
            }
            io.github.karlagathon.signumpdf.data.Progress183.at(.68f)
            PdfEngine.saveVerified(document, out, pageCount)
        }
        io.github.karlagathon.signumpdf.data.Progress183.at(.76f); io.github.karlagathon.signumpdf.data.Progress183.picture(out)
    }

    /**
     * One image on a portrait A4 sheet, placed in millimetres from the top left. The bitmap is embedded at its own
     * full resolution — its physical size on the page never reduces its pixels.
     */
    class SheetImage(val bitmap: Bitmap, val monochrome: Boolean, val lossless: Boolean, val quality: Float,
                     val xMm: Float, val yMm: Float, val wMm: Float, val hMm: Float)

    private fun addSheetPage(document: PDDocument, index: Int, sheet: (Int) -> List<SheetImage>?): Boolean {
        val images = sheet(index) ?: return false
        val page = PDPage(PDRectangle.A4)
        document.addPage(page)
        val pt = 72f / 25.4f
        try {
            PDPageContentStream(document, page).use { cs ->
                for (img in images) {
                    val x = if (img.monochrome) monochromeImage(document, img.bitmap)
                        else if (img.lossless) LosslessFactory.createFromImage(document, img.bitmap)
                        else JPEGFactory.createFromImage(document, img.bitmap, img.quality)
                    cs.drawImage(x, img.xMm * pt, page.mediaBox.height - (img.yMm + img.hMm) * pt, img.wMm * pt, img.hMm * pt)
                }
            }
        } finally { images.forEach { it.bitmap.recycle() } }
        return true
    }

    private fun monochromeImage(document: PDDocument, bitmap: Bitmap): PDImageXObject {
        val width = bitmap.width
        val height = bitmap.height
        val row = IntArray(width)
        val packed = ByteArray((width + 7) / 8)
        val bytes = java.io.ByteArrayOutputStream()
        java.util.zip.DeflaterOutputStream(bytes).use { compressed ->
            for (y in 0 until height) {
                bitmap.getPixels(row, 0, width, 0, y, width, 1)
                packed.fill(0)
                for (x in row.indices) if ((row[x] and 255) >= 128) {
                    val index = x / 8
                    packed[index] = (packed[index].toInt() or (0x80 shr (x % 8))).toByte()
                }
                compressed.write(packed)
            }
        }
        return bytes.toByteArray().inputStream().use {
            PDImageXObject(document, it, COSName.FLATE_DECODE, width, height, 1,
                com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceGray.INSTANCE)
        }
    }

    private fun imageScale(layout: PageLayout, size: PDRectangle, width: Int, height: Int): Float {
        val margin = if (layout.paper == Paper.FIT) 0f else layout.marginPt.coerceIn(0f, min(size.width, size.height) / 4)
        var scale = min((size.width - 2 * margin) / width, (size.height - 2 * margin) / height)
        if (layout.realSize != RealSize.FIT) {
            // true size (printing at 100 % gives the document 1:1): the long side of the scan = the long side of the document
            val real = max(layout.realSize.w, layout.realSize.h) / max(width, height)
            if (real < scale) scale = real
        }
        return scale
    }

    /** where the scan stands on its page (left, top, width, height in points), the same in the preview and in the file */
    fun imageBox(layout: PageLayout, width: Int, height: Int): FloatArray {
        val size = pageBox(layout, width, height); val k = imageScale(layout, size, width, height)
        return floatArrayOf((size.width - width * k) / 2, (size.height - height * k) / 2, width * k, height * k)
    }

    private fun addImagePage(document: PDDocument, image: PDImageXObject, width: Int, height: Int, layout: PageLayout,
                             maxScale: Float = Float.MAX_VALUE) {
        val size = pageBox(layout, width, height)
        val page = PDPage(size)
        document.addPage(page)
        var scale = imageScale(layout, size, width, height)
        // 1.3.8: real size from the image's resolution — never larger than the page allows
        if (maxScale < scale) scale = maxScale
        val w = width * scale; val h = height * scale
        PDPageContentStream(document, page).use { it.drawImage(image, (size.width - w) / 2, (size.height - h) / 2, w, h) }
    }

    private fun addImagePage(document: PDDocument, image: PDImageXObject, width: Int, height: Int, a4: Boolean) {
        val size = if (a4) {
            if (width > height) PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width) else PDRectangle.A4
        } else {
            val scale = 842f / max(width, height)
            PDRectangle(width * scale, height * scale)
        }
        val page = PDPage(size)
        document.addPage(page)
        val margin = if (a4) 24f else 0f
        val scale = min((size.width - 2 * margin) / width, (size.height - 2 * margin) / height)
        val w = width * scale
        val h = height * scale
        PDPageContentStream(document, page).use { it.drawImage(image, (size.width - w) / 2, (size.height - h) / 2, w, h) }
    }

    private fun safeText(font: PDFont, s: String): String = buildString {
        s.forEach { ch -> append(if (runCatching { font.encode(ch.toString()) }.isSuccess) ch else '?') }
    }

    fun textToPdf(text: String, out: File, fontSize: Float = 11f, paper: PDRectangle = PDRectangle.A4) {
        PDDocument().use { d ->
            val font = PdfEngine.loadFont(d)
            val page0 = paper
            val margin = 56f; val leading = fontSize * 1.35f
            val maxW = page0.width - 2 * margin
            val lines = ArrayList<String>()
            text.replace("\r\n", "\n").replace('\t', ' ').split('\n').forEach { para ->
                if (para.isEmpty()) { lines += ""; return@forEach }
                var line = StringBuilder()
                para.split(' ').forEach { word ->
                    val w = safeText(font, word)
                    val trial = if (line.isEmpty()) w else "$line $w"
                    if (font.getStringWidth(trial) / 1000f * fontSize <= maxW) { line = StringBuilder(trial) }
                    else {
                        if (line.isNotEmpty()) lines += line.toString()
                        var rest = w
                        while (font.getStringWidth(rest) / 1000f * fontSize > maxW && rest.length > 1) {
                            var k = rest.length
                            while (k > 1 && font.getStringWidth(rest.substring(0, k)) / 1000f * fontSize > maxW) k--
                            lines += rest.substring(0, k); rest = rest.substring(k)
                        }
                        line = StringBuilder(rest)
                    }
                }
                lines += line.toString()
            }
            val perPage = ((page0.height - 2 * margin) / leading).toInt()
            lines.chunked(max(1, perPage)).ifEmpty { listOf(listOf("")) }.forEach { chunk ->
                val page = PDPage(page0); d.addPage(page)
                PDPageContentStream(d, page).use { cs ->
                    cs.beginText(); cs.setFont(font, fontSize); cs.setLeading(leading)
                    cs.newLineAtOffset(margin, page0.height - margin - fontSize)
                    chunk.forEach { cs.showText(TextShaping.visual(it)); cs.newLine() }
                    cs.endText()
                }
            }
            PdfEngine.saveVerified(d, out)
        }
    }

    fun extractText(src: File, password: String? = null, sorted: Boolean = true): String = PdfEngine.withDoc(src, password) { d ->
        val s = PDFTextStripper(); s.sortByPosition = sorted
        val sb = StringBuilder()
        for (i in 0 until d.numberOfPages) {
            s.startPage = i + 1; s.endPage = i + 1
            sb.append(s.getText(d)).append("\n\u000C\n")
        }
        sb.toString()
    }

    fun pageTexts(src: File, password: String? = null): List<String> = PdfEngine.withDoc(src, password) { d ->
        val s = PDFTextStripper(); s.sortByPosition = true
        (0 until d.numberOfPages).map { s.startPage = it + 1; s.endPage = it + 1; s.getText(d) }
    }

    /** Writes the actual embedded image objects (JPEG bytes unchanged; other filters decoded losslessly to PNG). */
    fun extractImages(src: File, zipOut: File, password: String? = null): Int = PdfEngine.withDoc(src, password) { d ->
        var n = 0
        val seen = HashSet<Any>()
        ZipOutputStream(zipOut.outputStream().buffered()).use { zip ->
            fun walk(res: PDResources?, pageNo: Int, depth: Int) {
                if (res == null || depth > 4) return
                for (name in res.xObjectNames) {
                    val x = runCatching { res.getXObject(name) }.getOrNull() ?: continue
                    if (!seen.add(x.cosObject)) continue
                    when (x) {
                        is PDImageXObject -> {
                            val filters = x.cosObject.filters
                            val isJpeg = filters?.toString()?.contains("DCTDecode") == true
                            n++
                            if (isJpeg) {
                                zip.putNextEntry(ZipEntry("page${pageNo}_image$n.jpg"))
                                x.cosObject.createRawInputStream().use { it.copyTo(zip) }
                            } else {
                                val bmp = runCatching { Pictures156.bitmap(x) }.getOrNull() ?: continue
                                zip.putNextEntry(ZipEntry("page${pageNo}_image$n.png"))
                                bmp.compress(Bitmap.CompressFormat.PNG, 100, zip)
                            }
                            zip.closeEntry()
                        }
                        is PDFormXObject -> walk(x.resources, pageNo, depth + 1)
                        else -> Unit
                    }
                }
            }
            d.pages.forEachIndexed { i, p -> walk(p.resources, i + 1, 0) }
        }
        n
    }

    // ------------------------------------------------------------------ forms

    fun signatureSpot(src: File, pageIndex: Int, x: Float, y: Float, chars: List<CharBox>): RectF2? =
        PdfEngine.withDoc(src) { doc ->
            val page = doc.getPage(pageIndex)
            val g = PdfEngine.geom(page)
            val field = page.annotations.filterIsInstance<PDAnnotationWidget>().firstNotNullOfOrNull { widget ->
                val fieldType = (widget.cosObject.getDictionaryObject(COSName.PARENT) as? COSDictionary)
                    ?.getNameAsString(COSName.FT) ?: widget.cosObject.getNameAsString(COSName.FT)
                if (fieldType != "Sig") return@firstNotNullOfOrNull null
                val rect = widget.rectangle ?: return@firstNotNullOfOrNull null
                val a = g.toDisplay(rect.lowerLeftX, rect.lowerLeftY)
                val b = g.toDisplay(rect.upperRightX, rect.upperRightY)
                RectF2(minOf(a[0], b[0]), minOf(a[1], b[1]), maxOf(a[0], b[0]), maxOf(a[1], b[1]))
                    .takeIf { it.contains(x, y) }
            }
            field ?: signatureLabelSpot(chars, g, x, y)
        }

    internal fun signatureLabelSpot(chars: List<CharBox>, geom: PageGeom, x: Float, y: Float): RectF2? {
        val label = Regex("""(?i)^(potpis|signature|unterschrift(?: des arbeitnehmers)?|signed|sign here)[:_ ]*$""")
        if (chars.any { it.box.contains(x, y) && it.text != "_" }) return null
        return chars.groupBy { it.run }.values.asSequence().mapNotNull { line ->
            val text = line.joinToString("") { (if (it.spaceBefore) " " else "") + it.text }.trim()
            if (!label.matches(text)) return@mapNotNull null
            val left = line.minOf { it.box.left }
            val top = line.minOf { it.box.top }
            val bottom = line.maxOf { it.box.bottom }
            val right = line.maxOf { it.box.right }
            val above = RectF2(left, (top - 44f).coerceAtLeast(0f), (left + 160f).coerceAtMost(geom.width), top)
            val beside = RectF2(right, (top - 16f).coerceAtLeast(0f), (right + 160f).coerceAtMost(geom.width), bottom)
            listOf(above, beside).firstOrNull { box ->
                box.width >= 35f && box.height >= 12f && box.contains(x, y) &&
                    chars.none { it.text != "_" && box.contains((it.box.left + it.box.right) / 2, (it.box.top + it.box.bottom) / 2) }
            }
        }.firstOrNull()
    }

    internal fun fitSignatureSpot(spot: RectF2, width: Int, height: Int): RectF2 {
        val scale = minOf(spot.width / width.coerceAtLeast(1), spot.height / height.coerceAtLeast(1))
        val w = width.coerceAtLeast(1) * scale
        val h = height.coerceAtLeast(1) * scale
        return RectF2(spot.left, spot.bottom - h, spot.left + w, spot.bottom)
    }

    fun readFields(src: File, password: String? = null): List<FieldInfo> = PdfEngine.withDoc(src, password) { d ->
        val form = d.documentCatalog.acroForm ?: return@withDoc emptyList()
        form.fieldTree.mapNotNull { f -> info(d, f) }
    }

    private fun info(d: PDDocument, f: PDField): FieldInfo? {
        val type = when (f) {
            is PDTextField -> FieldType.TEXT
            is PDCheckBox -> FieldType.CHECK
            is PDRadioButton -> FieldType.RADIO
            is PDChoice -> FieldType.CHOICE
            is PDSignatureField -> FieldType.SIGNATURE
            else -> return null
        }
        val options = when (f) {
            is PDRadioButton -> runCatching { f.exportValues.ifEmpty { f.onValues.toList() } }.getOrDefault(emptyList())
            is PDChoice -> runCatching { f.optionsDisplayValues }.getOrDefault(emptyList())
            else -> emptyList()
        }
        val page = runCatching {
            val w = f.widgets.firstOrNull()
            val p = w?.page
            if (p != null) d.pages.indexOf(p) else -1
        }.getOrDefault(-1)
        val format = f.cosObject.getCOSDictionary(COSName.AA)?.getCOSDictionary(COSName.F)?.getString(COSName.getPDFName("JS"))
        // widget without /P: find the page that lists it; then its rectangle in display space
        val widget = runCatching { f.widgets.firstOrNull() }.getOrNull()
        val pageIdx = if (page >= 0 || widget == null) page else runCatching {
            d.pages.indexOfFirst { pg -> pg.annotations.any { it.cosObject == widget.cosObject } }
        }.getOrDefault(-1)
        val bounds = runCatching {
            val r = widget?.rectangle
            if (pageIdx < 0 || r == null) null else {
                val g = PdfEngine.geom(d.getPage(pageIdx))
                val a = g.toDisplay(r.lowerLeftX, r.lowerLeftY); val b = g.toDisplay(r.upperRightX, r.upperRightY)
                RectF2(minOf(a[0], b[0]), minOf(a[1], b[1]), maxOf(a[0], b[0]), maxOf(a[1], b[1]))
            }
        }.getOrNull()
        return FieldInfo(f.fullyQualifiedName ?: "", type, runCatching { f.valueAsString ?: "" }.getOrDefault(""), options, f.isReadOnly, pageIdx, format, bounds)
    }

    /** Fills fields and regenerates their appearance streams so every viewer and printer shows the values. */
    fun fillFields(src: File, out: File, values: Map<String, String>, flatten: Boolean, password: String? = null): List<String> =
        PdfEngine.withDoc(src, password) { d ->
            val form = d.documentCatalog.acroForm ?: error("no form")
            val failed = ArrayList<String>()
            values.forEach { (name, v) ->
                val f = form.getField(name) ?: return@forEach
                runCatching {
                    when (f) {
                        is PDCheckBox -> if (v == "true") f.check() else f.unCheck()
                        is PDRadioButton -> if (v.isNotEmpty()) f.setValue(v)
                        is PDChoice -> FormEngine.choiceUnicode(d, form, f) { f.setValue(v) }
                        // keeps every character: the field font when it can draw them, else the embedded Unicode font
                        is PDTextField -> FormEngine.setText(d, form, f, v)
                        else -> Unit
                    }
                }.onFailure { failed += name }
            }
            runCatching { FormData.recalculate(d) }
            form.needAppearances = false
            if (flatten) runCatching { form.flatten() }.onFailure { failed += "flatten" }
            PdfEngine.saveVerified(d, out)
            failed
        }

    // ------------------------------------------------------------------ security / optimisation

    fun protect(src: File, out: File, userPw: String, ownerPw: String, allowPrint: Boolean, allowCopy: Boolean, allowModify: Boolean, password: String? = null) =
        PdfEngine.withDoc(src, password) { d ->
            if (d.isEncrypted) d.isAllSecurityToBeRemoved = true
            PdfEngine.protect(d, userPw, ownerPw.ifEmpty { userPw }, allowPrint, allowCopy, allowModify)
            PdfEngine.saveVerified(d, out, password = userPw)
        }

    /** Removes protection only with the right password and owner rights (or modify+copy permission). */
    fun unlock(src: File, out: File, password: String): Boolean = PdfEngine.withDoc(src, password) { d ->
        val ap = d.currentAccessPermission
        if (!ap.isOwnerPermission && !(ap.canModify() && ap.canExtractContent())) return@withDoc false
        d.isAllSecurityToBeRemoved = true
        PdfEngine.saveVerified(d, out)
        true
    }

    internal data class TargetResult(val file: File?, val bytes: Long, val level: CompressLevel?)

    /** The caller owns the returned file; every attempt starts from the same original. */
    internal suspend fun compressToTarget(src: File, directory: File, limit: Long): TargetResult {
        require(limit > 0 && src.length() > 0)
        if (src.length() <= limit) return TargetResult(null, src.length(), null)
        require(!PdfEngine.info(src).encrypted)
        var best = TargetResult(null, src.length(), null)
        var transferred = false
        try {
            val geometry = PdfEngine.geoms(src)
            for (level in CompressLevel.values()) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val candidate = File.createTempFile("size-", ".pdf", directory)
                try {
                    compress(src, candidate, level)
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    val bytes = candidate.length()
                    require(bytes > 0 && PdfEngine.geoms(candidate) == geometry)
                    if (bytes < best.bytes) {
                        best.file?.delete()
                        best = TargetResult(candidate, bytes, level)
                    }
                    if (best.bytes <= limit) break
                } finally { if (best.file != candidate) candidate.delete() }
            }
            transferred = true
            return best
        } finally { if (!transferred) best.file?.delete() }
    }

    fun compress(src: File, out: File, level: CompressLevel, password: String? = null): Int = PdfEngine.withDoc(src, password) { d ->
        var changed = 0
        if (level != CompressLevel.LOSSLESS) {
            val maxSide = if (level == CompressLevel.BALANCED) 1700 else 1100
            val q = if (level == CompressLevel.BALANCED) 0.72f else 0.55f
            // 1.6.1: a picture used on several pages is made smaller on every one of them, else both versions were in the file
            val done = HashMap<Any, PDImageXObject?>(); val seenForms = HashSet<Any>()
            fun walk(res: PDResources?, depth: Int) {
                if (res == null || depth > 4) return
                for (name in res.xObjectNames.toList()) {
                    val x = runCatching { res.getXObject(name) }.getOrNull() ?: continue
                    when (x) {
                        is PDImageXObject -> {
                            if (x.cosObject in done) { done[x.cosObject]?.let { res.put(name, it); changed++ }; continue }
                            done[x.cosObject] = null
                            // keep masked/transparent images untouched (transparency must survive)
                            if (x.bitsPerComponent == 1 || x.cosObject.getDictionaryObject(COSName.SMASK) != null || x.isStencil ||
                                x.cosObject.getDictionaryObject(COSName.MASK) != null) continue
                            if (max(x.width, x.height) <= maxSide && x.cosObject.filters?.toString()?.contains("DCTDecode") == true) continue
                            // colours that cannot be read with certainty are never written anew
                            if (!Pictures156.sure(x)) continue
                            val bmp = runCatching { Pictures156.bitmap(x) }.getOrNull() ?: continue
                            val s = min(1f, maxSide.toFloat() / max(bmp.width, bmp.height))
                            val scaled = if (s < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * s).toInt().coerceAtLeast(1), (bmp.height * s).toInt().coerceAtLeast(1), true) else bmp
                            val opaque = scaled.copy(Bitmap.Config.ARGB_8888, false)
                            val nimg = JPEGFactory.createFromImage(d, opaque, q)
                            if (nimg.cosObject.length < x.cosObject.length) { res.put(name, nimg); done[x.cosObject] = nimg; done[nimg.cosObject] = null; changed++ }
                        }
                        is PDFormXObject -> if (seenForms.add(x.cosObject)) walk(x.resources, depth + 1)
                        else -> Unit
                    }
                }
            }
            d.pages.forEach { walk(it.resources, 0) }
        }
        PdfEngine.saveVerified(d, out)
        changed
    }

    /**
     * Text and/or image watermark on [pages] (null = all), centred, rotated by [angle] as the user sees the page.
     * Drawn into the page content with the given opacity; the original content stays underneath.
     */
    fun watermark(
        src: File, out: File, text: String, opacity: Float, sizePt: Float, angle: Float, pages: Collection<Int>?,
        password: String? = null, color: Int = 0xFF808080.toInt(), fontName: String = "DejaVuSans-Bold",
        image: Bitmap? = null, imageWidthFrac: Float = 0.5f,
        /** beta.26 (1.18): repeat the text over the whole page in a diagonal grid instead of once in the middle */
        tiled: Boolean = false,
    ) = PdfEngine.withDoc(src, password) { d ->
        val font = if (text.isNotBlank()) PdfEngine.loadFontNamed(d, fontName) else null
        val img = image?.let { if (it.hasAlpha()) LosslessFactory.createFromImage(d, it) else JPEGFactory.createFromImage(d, it, 0.9f) }
        val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = opacity; strokingAlphaConstant = opacity }
        d.pages.forEachIndexed { i, page ->
            if (pages != null && i !in pages) return@forEachIndexed
            val g = PdfEngine.geom(page)
            val c = g.toUser(g.width / 2, g.height / 2)
            val t = Math.toRadians(angle.toDouble())
            val ct = kotlin.math.cos(t).toFloat(); val st = kotlin.math.sin(t).toFloat()
            val cd = floatArrayOf(g.width / 2, g.height / 2)
            fun dir(dx: Float, dy: Float): FloatArray { val p1 = g.toUser(cd[0] + dx, cd[1] + dy); return floatArrayOf(p1[0] - c[0], p1[1] - c[1]) }
            val u = dir(ct, -st); val v = dir(-st, -ct)
            PDPageContentStream(d, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                cs.saveGraphicsState()
                cs.setGraphicsStateParameters(gs)
                if (img != null) {
                    val w = g.width * imageWidthFrac.coerceIn(0.05f, 1.5f); val h = w * img.height / max(1, img.width)
                    // unit square -> centred, rotated image
                    val ox = c[0] - u[0] * w / 2 - v[0] * h / 2; val oy = c[1] - u[1] * w / 2 - v[1] * h / 2
                    cs.transform(Matrix(u[0] * w, u[1] * w, v[0] * h, v[1] * h, ox, oy))
                    cs.drawImage(img, 0f, 0f, 1f, 1f)
                    cs.restoreGraphicsState(); cs.saveGraphicsState(); cs.setGraphicsStateParameters(gs)
                }
                if (font != null) {
                    val txt = safeText(font, text)
                    val tw = font.getStringWidth(txt) / 1000f * sizePt
                    cs.setNonStrokingColor(((color shr 16) and 255) / 255f, ((color shr 8) and 255) / 255f, (color and 255) / 255f)
                    // one copy in the middle, or a grid in the text's own direction that covers the whole page
                    val offsets = if (!tiled) listOf(0f to 0f) else {
                        val stepU = tw + sizePt * 2.5f; val stepV = sizePt * 4f
                        val reach = kotlin.math.hypot(g.width, g.height) / 2 + max(stepU, stepV)
                        val nu = (reach / stepU).toInt() + 1; val nv = (reach / stepV).toInt() + 1
                        (-nv..nv).flatMap { j -> (-nu..nu).map { i -> (i * stepU + (if (j % 2 == 0) 0f else stepU / 2)) to (j * stepV) } }
                    }
                    cs.beginText(); cs.setFont(font, sizePt)
                    for ((du, dv) in offsets) {
                        val ox = c[0] - u[0] * tw / 2 - v[0] * sizePt / 3 + u[0] * du + v[0] * dv
                        val oy = c[1] - u[1] * tw / 2 - v[1] * sizePt / 3 + u[1] * du + v[1] * dv
                        cs.setTextMatrix(Matrix(u[0], u[1], v[0], v[1], ox, oy))
                        cs.showText(TextShaping.visual(txt))
                    }
                    cs.endText()
                }
                cs.restoreGraphicsState()
            }
        }
        PdfEngine.saveVerified(d, out)
    }

    // ------------------------------------------------------------------ OCR output

    private val OCR_KEY: COSName = COSName.getPDFName("SignumOCR")

    fun hasOcrLayer(src: File, pageIndex: Int): Boolean = PdfEngine.withDoc(src) { it.getPage(pageIndex).cosObject.getBoolean(OCR_KEY, false) }

    /** Adds an invisible, correctly placed text layer over the scan. The visible page is untouched. */
    fun addOcrLayer(src: File, out: File, linesByPage: Map<Int, List<OcrLine>>, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val font = PdfEngine.loadFont(d)
        linesByPage.forEach { (pi, lines) ->
            val page = d.getPage(pi)
            if (page.cosObject.getBoolean(OCR_KEY, false) || lines.isEmpty()) return@forEach
            val g = PdfEngine.geom(page)
            PDPageContentStream(d, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                cs.beginText()
                cs.setRenderingMode(RenderingMode.NEITHER)
                for (l in lines) {
                    val txt = safeText(font, l.text)
                    if (txt.isBlank()) continue
                    val size = (l.box.height * 0.82f).coerceAtLeast(2f)
                    val natural = font.getStringWidth(txt) / 1000f * size
                    val o = g.toUser(l.box.left, l.box.bottom - l.box.height * 0.18f)
                    val ux = g.toUser(l.box.left + 1f, l.box.bottom); val uy = g.toUser(l.box.left, l.box.bottom - 1f)
                    val base = g.toUser(l.box.left, l.box.bottom)
                    val u = floatArrayOf(ux[0] - base[0], ux[1] - base[1]); val v = floatArrayOf(uy[0] - base[0], uy[1] - base[1])
                    cs.setFont(font, size)
                    cs.setHorizontalScaling(if (natural > 0) (l.box.width / natural * 100f).coerceIn(20f, 400f) else 100f)
                    cs.setTextMatrix(Matrix(u[0], u[1], v[0], v[1], o[0], o[1]))
                    cs.showText(TextShaping.visual(txt))
                }
                cs.endText()
            }
            page.cosObject.setBoolean(OCR_KEY, true)
        }
        PdfEngine.saveVerified(d, out)
    }

    /** Separate, clearly labelled editable reconstruction: visible text at the recognised positions, no scan image. */
    fun reconstruct(geoms: List<PageGeom>, linesByPage: Map<Int, List<OcrLine>>, out: File) {
        PDDocument().use { d ->
            val font = PdfEngine.loadFont(d)
            geoms.forEachIndexed { pi, g ->
                val page = PDPage(PDRectangle(g.width, g.height)); d.addPage(page)
                val lines = linesByPage[pi].orEmpty()
                if (lines.isEmpty()) return@forEachIndexed
                PDPageContentStream(d, page).use { cs ->
                    cs.beginText()
                    for (l in lines) {
                        val txt = safeText(font, l.text)
                        if (txt.isBlank()) continue
                        val size = (l.box.height * 0.8f).coerceIn(4f, 72f)
                        cs.setFont(font, size)
                        cs.setTextMatrix(Matrix(1f, 0f, 0f, 1f, l.box.left, g.height - l.box.bottom + l.box.height * 0.18f))
                        cs.showText(TextShaping.visual(txt))
                    }
                    cs.endText()
                }
            }
            PdfEngine.saveVerified(d, out, geoms.size)
        }
    }

    // ------------------------------------------------------------------ annotations

    private fun rgb(argb: Int) = PDColor(floatArrayOf(((argb shr 16) and 255) / 255f, ((argb shr 8) and 255) / 255f, (argb and 255) / 255f), PDDeviceRGB.INSTANCE)

    fun addMarkup(src: File, out: File, pageIndex: Int, bounds: RectF2, type: MarkupType, argb: Int, password: String? = null) =
        addMarkup(src, out, pageIndex, listOf(bounds), type, argb, null, password)

    /**
     * Standard text-markup annotation (one per selection, one quad per line) with its own appearance stream so it
     * shows in every viewer and in print. [comment] becomes the annotation's note text.
     */
    /**
     * 1.4.5 item 18: an existing highlight (or underline / strike-out) gets a new colour and see-through amount —
     * the quads, the type and the note stay exactly the same; the annotation is rebuilt with its own appearance.
     */
    fun restyleMarkup(src: File, out: File, pageIndex: Int, annotIndex: Int, argb: Int, password: String? = null, width: Float? = null, opacity: Float? = null): Boolean {
        var before = 1f
        val found = PdfEngine.withDoc(src, password) { d ->
            val ann = d.getPage(pageIndex).annotations.getOrNull(annotIndex) as? PDAnnotationTextMarkup ?: return@withDoc null
            val q = ann.quadPoints ?: return@withDoc null
            val type = when (ann.subtype) {
                PDAnnotationTextMarkup.SUB_TYPE_HIGHLIGHT -> MarkupType.HIGHLIGHT
                PDAnnotationTextMarkup.SUB_TYPE_UNDERLINE -> MarkupType.UNDERLINE
                PDAnnotationTextMarkup.SUB_TYPE_STRIKEOUT -> MarkupType.STRIKEOUT
                else -> return@withDoc null
            }
            before = ann.cosObject.getFloat(WIDTH156, 1f)
            val g = PdfEngine.geom(d.getPage(pageIndex))
            // quads back to display rectangles (TL, TR, BL, BR per line)
            val lines = (0 until q.size / 8).map { i ->
                val pts = (0 until 4).map { k -> g.toDisplay(q[i * 8 + k * 2], q[i * 8 + k * 2 + 1]) }
                RectF2(pts.minOf { it[0] }, pts.minOf { it[1] }, pts.maxOf { it[0] }, pts.maxOf { it[1] })
            }
            Triple(type, lines, ann.contents)
        } ?: return false
        val tmp = File(out.parentFile, "restyle_${System.nanoTime()}.pdf")
        try {
            deleteAnnotation(src, tmp, pageIndex, annotIndex)
            addMarkup(tmp, out, pageIndex, found.second, found.first, argb, found.third, password, width ?: before, opacity)
        } finally { tmp.delete() }
        return true
    }

    /** 1.4.5 item 18: highlight see-through amount (0.1 … 0.9), chosen by the user; 0.42 was the fixed value before */
    @Volatile var highlightOpacity = 0.42f

    private val WIDTH156 = COSName.getPDFName("SIGNUMWidth")

    /** 1.5.6: [width] = strength of an underline / strike-out (1 = thin), [opacity] 0.1 … 1 (null = as before) */
    fun addMarkup(src: File, out: File, pageIndex: Int, lines: List<RectF2>, type: MarkupType, argb: Int, comment: String?, password: String? = null,
                  width: Float = 1f, opacity: Float? = null) =
        PdfEngine.withDoc(src, password) { d ->
            require(lines.isNotEmpty())
            val page = d.getPage(pageIndex)
            val g = PdfEngine.geom(page)
            // each line rectangle -> user-space quad (x1,y1 top-left ... per spec order: TL, TR, BL, BR)
            val quads = lines.map { r ->
                val tl = g.toUser(r.left, r.top); val tr = g.toUser(r.right, r.top); val bl = g.toUser(r.left, r.bottom); val br = g.toUser(r.right, r.bottom)
                floatArrayOf(tl[0], tl[1], tr[0], tr[1], bl[0], bl[1], br[0], br[1])
            }
            val xs = quads.flatMap { q -> listOf(q[0], q[2], q[4], q[6]) }; val ys = quads.flatMap { q -> listOf(q[1], q[3], q[5], q[7]) }
            val x0 = xs.min(); val x1 = xs.max(); val y0 = ys.min(); val y1 = ys.max()
            val rect = PDRectangle(x0, y0, x1 - x0, y1 - y0)
            val sub = when (type) { MarkupType.HIGHLIGHT -> PDAnnotationTextMarkup.SUB_TYPE_HIGHLIGHT; MarkupType.UNDERLINE, MarkupType.DASHED_UNDERLINE -> PDAnnotationTextMarkup.SUB_TYPE_UNDERLINE; MarkupType.STRIKEOUT -> PDAnnotationTextMarkup.SUB_TYPE_STRIKEOUT }
            val ann = PDAnnotationTextMarkup(sub)
            if (author.isNotBlank()) ann.titlePopup = author
            ann.rectangle = rect
            ann.quadPoints = quads.flatMap { it.toList() }.toFloatArray()
            ann.color = rgb(argb)
            ann.isPrinted = true
            if (!comment.isNullOrBlank()) ann.contents = comment
            ann.annotationName = "signum-" + System.nanoTime()
            ann.modifiedDate = PdfDate153.now()
            val seen = (opacity ?: if (type == MarkupType.HIGHLIGHT) highlightOpacity else 1f).coerceIn(0.1f, 1f)
            ann.constantOpacity = seen
            if (type != MarkupType.HIGHLIGHT) ann.cosObject.setFloat(WIDTH156, width.coerceIn(.5f, 4f))
            val ap = PDAppearanceStream(d)
            ap.bBox = rect
            ap.resources = PDResources()
            PDPageContentStream(d, ap).use { cs ->
                val r = ((argb shr 16) and 255) / 255f; val gg = ((argb shr 8) and 255) / 255f; val bb = (argb and 255) / 255f
                if (type == MarkupType.HIGHLIGHT) {
                    cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = seen; blendMode = BlendMode.MULTIPLY })
                    cs.setNonStrokingColor(r, gg, bb)
                    for (q in quads) { cs.moveTo(q[0], q[1]); cs.lineTo(q[2], q[3]); cs.lineTo(q[6], q[7]); cs.lineTo(q[4], q[5]); cs.closePath() }
                    cs.fill()
                } else {
                    if (seen < .995f) cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply { strokingAlphaConstant = seen })
                    cs.setStrokingColor(r, gg, bb)
                    if (type == MarkupType.DASHED_UNDERLINE) cs.setLineDashPattern(floatArrayOf(3f, 2f), 0f)
                    for (q in quads) {
                        // baseline/middle line along the quad's bottom/centre edge (works for rotated pages)
                        val h = kotlin.math.hypot((q[0] - q[4]).toDouble(), (q[1] - q[5]).toDouble()).toFloat()
                        cs.setLineWidth(max(0.8f, h * 0.07f) * width.coerceIn(.5f, 4f))
                        val t = if (type == MarkupType.STRIKEOUT) 0.45f else 0.12f
                        val ax = q[4] + (q[0] - q[4]) * t; val ay = q[5] + (q[1] - q[5]) * t
                        val bx = q[6] + (q[2] - q[6]) * t; val by = q[7] + (q[3] - q[7]) * t
                        cs.moveTo(ax, ay); cs.lineTo(bx, by); cs.stroke()
                    }
                }
            }
            ann.appearance = PDAppearanceDictionary().apply { setNormalAppearance(ap) }
            val list = page.annotations; list.add(ann); page.annotations = list
            PdfEngine.saveVerified(d, out)
        }

    fun addNote(src: File, out: File, pageIndex: Int, dx: Float, dy: Float, text: String, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val page = d.getPage(pageIndex)
        val g = PdfEngine.geom(page)
        val p = g.toUser(dx, dy)
        val rect = PDRectangle(p[0], p[1] - 20f, 20f, 20f)
        val ann = PDAnnotationText()
        ann.rectangle = rect
        ann.contents = text
        if (author.isNotBlank()) ann.titlePopup = author
        ann.color = rgb(0xFFF2C94C.toInt())
        ann.isPrinted = true
        ann.modifiedDate = PdfDate153.now()
        val ap = PDAppearanceStream(d)
        ap.bBox = rect
        ap.resources = PDResources()
        PDPageContentStream(d, ap).use { cs ->
            cs.setNonStrokingColor(0.95f, 0.79f, 0.30f); cs.setStrokingColor(0.35f, 0.3f, 0.1f); cs.setLineWidth(0.8f)
            cs.addRect(rect.lowerLeftX + 1, rect.lowerLeftY + 1, 18f, 18f); cs.fillAndStroke()
            cs.moveTo(rect.lowerLeftX + 5, rect.lowerLeftY + 14); cs.lineTo(rect.lowerLeftX + 15, rect.lowerLeftY + 14)
            cs.moveTo(rect.lowerLeftX + 5, rect.lowerLeftY + 10); cs.lineTo(rect.lowerLeftX + 15, rect.lowerLeftY + 10)
            cs.moveTo(rect.lowerLeftX + 5, rect.lowerLeftY + 6); cs.lineTo(rect.lowerLeftX + 12, rect.lowerLeftY + 6); cs.stroke()
        }
        ann.appearance = PDAppearanceDictionary().apply { setNormalAppearance(ap) }
        val list = page.annotations; list.add(ann); page.annotations = list
        PdfEngine.saveVerified(d, out)
    }

    /** Merges annotations into page content (optional, explicit). */
    fun flattenAnnotations(src: File, out: File, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        d.pages.forEach { page ->
            val keep = ArrayList<com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotation>()
            val annots = page.annotations
            PDPageContentStream(d, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                for (a in annots) {
                    val ap = a.normalAppearanceStream
                    if (a is PDAnnotationWidget || a.subtype == "Link" || ap == null || a.isHidden || a.isNoView) { keep += a; continue }
                    val rect = a.rectangle ?: continue
                    val bbox = ap.bBox ?: rect
                    val form = PDFormXObject(ap.cosObject)
                    cs.saveGraphicsState()
                    cs.transform(Matrix(rect.width / bbox.width, 0f, 0f, rect.height / bbox.height,
                        rect.lowerLeftX - bbox.lowerLeftX * rect.width / bbox.width, rect.lowerLeftY - bbox.lowerLeftY * rect.height / bbox.height))
                    cs.drawForm(form)
                    cs.restoreGraphicsState()
                }
            }
            page.annotations = keep
        }
        PdfEngine.saveVerified(d, out)
    }

    // ------------------------------------------------------------------ navigation / search / compare

    fun outline(src: File, password: String? = null): List<OutlineEntry> = PdfEngine.withDoc(src, password) { d ->
        val out = ArrayList<OutlineEntry>()
        fun walk(node: PDOutlineNode, level: Int) {
            for (item: PDOutlineItem in node.children()) {
                if (PdfExtra.isMark(item)) continue   // the user's own marks stand in "Notes and bookmarks", not among the chapters
                val page = runCatching { item.findDestinationPage(d)?.let { d.pages.indexOf(it) } }.getOrNull() ?: -1
                out += OutlineEntry(item.title ?: "", page, level)
                if (level < 6) walk(item, level + 1)
            }
        }
        d.documentCatalog.documentOutline?.let { walk(it, 0) }
        out
    }

    internal fun locateMatches(src: File, query: String, overlays: List<Overlay>, options: SearchOptions = SearchOptions(), onlyPage: Int? = null): List<LocatedSearchHit> = with(PdfEngine) {
        val term = query.trim()
        if (term.isEmpty()) return emptyList()
        withDoc(src) { doc ->
            buildList {
                val pages = onlyPage?.let { it..it } ?: (0 until doc.numberOfPages)
                for (pageIndex in pages) {
                    if (pageIndex !in 0 until doc.numberOfPages) continue
                    val page = doc.getPage(pageIndex)
                    val geom = geom(page)
                    glyphMatches(selectableChars(doc, pageIndex, geom), term, options).forEach {
                        add(LocatedSearchHit(pageIndex, term, it, SearchSource.PAGE_TEXT))
                    }
                    page.annotations.forEach { annotation ->
                        val content = annotation.contents ?: return@forEach
                        val rect = annotation.rectangle ?: return@forEach
                        if (options.matches(content, term).none()) return@forEach
                        val a = geom.toDisplay(rect.lowerLeftX, rect.lowerLeftY)
                        val b = geom.toDisplay(rect.upperRightX, rect.upperRightY)
                        val box = RectF2(minOf(a[0], b[0]), minOf(a[1], b[1]), maxOf(a[0], b[0]), maxOf(a[1], b[1]))
                        val source = if (annotation.subtype in setOf("FreeText", "Stamp")) SearchSource.ADDED_TEXT else SearchSource.NOTE
                        add(LocatedSearchHit(pageIndex, content, listOf(box), source))
                    }
                    overlays.filter { it.page == pageIndex && it.kind == OverlayKind.TEXT && options.matches(it.text, term).any() }.forEach {
                        val box = RectF2(it.cx - it.w / 2, it.cy - it.h / 2, it.cx + it.w / 2, it.cy + it.h / 2)
                        add(LocatedSearchHit(pageIndex, it.text, listOf(box), SearchSource.ADDED_TEXT))
                    }
                }
            }
        }
    }

    fun search(texts: List<String>, query: String): List<SearchHit> {
        if (query.isBlank()) return emptyList()
        val hits = ArrayList<SearchHit>()
        texts.forEachIndexed { i, t ->
            var idx = t.indexOf(query, ignoreCase = true)
            while (idx >= 0 && hits.size < 500) {
                val s = max(0, idx - 30); val e = min(t.length, idx + query.length + 30)
                hits += SearchHit(i, t.substring(s, e).replace('\n', ' '))
                idx = t.indexOf(query, idx + query.length, ignoreCase = true)
            }
        }
        return hits
    }

    /** Line-level text comparison per page (LCS). Visual-only differences are not detected. */
    fun compare(a: List<String>, b: List<String>): List<DiffLine> {
        val out = ArrayList<DiffLine>()
        for (p in 0 until max(a.size, b.size)) {
            val la = a.getOrElse(p) { "" }.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val lb = b.getOrElse(p) { "" }.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (la.size * lb.size > 4_000_000) { out += DiffLine(p, '?', "page too large to compare line by line"); continue }
            val dp = Array(la.size + 1) { IntArray(lb.size + 1) }
            for (i in la.indices.reversed()) for (j in lb.indices.reversed())
                dp[i][j] = if (la[i] == lb[j]) dp[i + 1][j + 1] + 1 else max(dp[i + 1][j], dp[i][j + 1])
            var i = 0; var j = 0
            while (i < la.size && j < lb.size) {
                when {
                    la[i] == lb[j] -> { i++; j++ }
                    dp[i + 1][j] >= dp[i][j + 1] -> { out += DiffLine(p, '-', la[i]); i++ }
                    else -> { out += DiffLine(p, '+', lb[j]); j++ }
                }
            }
            while (i < la.size) { out += DiffLine(p, '-', la[i++]) }
            while (j < lb.size) { out += DiffLine(p, '+', lb[j++]) }
        }
        return out
    }

    fun renderPagesToZip(src: File, zip: File, pages: List<Int>, png: Boolean, dpi: Int, renderer: (Int, Int) -> Bitmap?) {
        ZipOutputStream(zip.outputStream().buffered()).use { z ->
            pages.forEach { p ->
                val bmp = renderer(p, dpi) ?: return@forEach
                z.putNextEntry(ZipEntry("page_${p + 1}." + if (png) "png" else "jpg"))
                bmp.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, if (png) 100 else 90, z)
                z.closeEntry(); bmp.recycle()
            }
        }
    }

    @Suppress("unused") private fun unused(b: BitmapFactory.Options) = b

    // ------------------------------------------------------------------ crop / form-field authoring

    /**
     * Crops pages by margins given in points as the user sees the page (left, top, right, bottom of the
     * displayed page). Sets the CropBox only – content outside stays in the file (crop is not redaction).
     */
    fun crop(src: File, out: File, indices: Collection<Int>, l: Float, t: Float, r: Float, b: Float, password: String? = null) =
        PdfEngine.withDoc(src, password) { d ->
            indices.forEach { i ->
                val page = d.getPage(i)
                val g = PdfEngine.geom(page)
                require(l + r < g.width - 10f && t + b < g.height - 10f) { "crop larger than page" }
                val p1 = g.toUser(l, t); val p2 = g.toUser(g.width - r, g.height - b)
                page.cropBox = PDRectangle(min(p1[0], p2[0]), min(p1[1], p2[1]), kotlin.math.abs(p2[0] - p1[0]), kotlin.math.abs(p2[1] - p1[1]))
            }
            PdfEngine.saveVerified(d, out)
        }

    fun cropSelection(src: File, out: File, pageIndex: Int, region: RectF2) = PdfEngine.withDoc(src) { doc ->
        val page = doc.getPage(pageIndex)
        val g = PdfEngine.geom(page)
        val a = g.toUser(region.left.coerceIn(0f, g.width), region.top.coerceIn(0f, g.height))
        val b = g.toUser(region.right.coerceIn(0f, g.width), region.bottom.coerceIn(0f, g.height))
        val width = kotlin.math.abs(b[0] - a[0])
        val height = kotlin.math.abs(b[1] - a[1])
        require(width > 0f && height > 0f)
        page.cropBox = PDRectangle(min(a[0], b[0]), min(a[1], b[1]), width, height)
        for (index in doc.numberOfPages - 1 downTo 0) if (index != pageIndex) doc.removePage(index)
        PdfEngine.saveVerified(doc, out)
    }

    enum class NewField { TEXT, CHECKBOX, DROPDOWN, DATE, NUMBER }

    /** Adds a standard AcroForm field (with appearance streams) at a display-space rectangle. */
    fun addField(src: File, out: File, pageIndex: Int, rect: RectF2, type: NewField, name: String, password: String? = null, options: List<String> = emptyList()) =
        PdfEngine.withDoc(src, password) { d ->
            val cat = d.documentCatalog
            val form = cat.acroForm ?: com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm(d).also { cat.acroForm = it }
            require(form.getField(name) == null) { "field name exists" }
            val fontName = unicodeFormFont(d, form)
            if (form.defaultAppearance.isNullOrEmpty()) form.defaultAppearance = "/${fontName.name} 0 Tf 0 g"
            val page = d.getPage(pageIndex)
            val g = PdfEngine.geom(page)
            val a = g.toUser(rect.left, rect.top); val bb = g.toUser(rect.right, rect.bottom)
            val r = PDRectangle(min(a[0], bb[0]), min(a[1], bb[1]), kotlin.math.abs(bb[0] - a[0]), kotlin.math.abs(bb[1] - a[1]))
            val field: PDField = when (type) {
                NewField.TEXT, NewField.DATE, NewField.NUMBER -> PDTextField(form).also { it.defaultAppearance = "/${fontName.name} 11 Tf 0 g" }
                NewField.CHECKBOX -> PDCheckBox(form)
                NewField.DROPDOWN -> com.tom_roush.pdfbox.pdmodel.interactive.form.PDComboBox(form).also {
                    it.defaultAppearance = "/${fontName.name} 11 Tf 0 g"; it.setOptions(options.ifEmpty { listOf("—") })
                }
            }
            field.partialName = name
            val w = field.widgets.first()
            w.rectangle = r
            w.page = page
            w.isPrinted = true
            w.appearanceCharacteristics = com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceCharacteristicsDictionary(COSDictionary()).apply {
                borderColour = PDColor(floatArrayOf(0.2f, 0.2f, 0.2f), PDDeviceRGB.INSTANCE)
                if (g.rotation != 0) rotation = g.rotation
            }
            if (type == NewField.CHECKBOX) {
                // explicit on/off appearances so every viewer shows and prints the state
                fun ap(on: Boolean) = PDAppearanceStream(d).also { st ->
                    st.bBox = PDRectangle(r.width, r.height); st.resources = PDResources()
                    PDPageContentStream(d, st).use { cs ->
                        cs.setStrokingColor(0.2f, 0.2f, 0.2f); cs.setLineWidth(1f); cs.addRect(0.5f, 0.5f, r.width - 1f, r.height - 1f); cs.stroke()
                        if (on) { cs.setLineWidth(max(1.2f, r.width / 10f)); cs.moveTo(r.width * 0.2f, r.height * 0.5f); cs.lineTo(r.width * 0.42f, r.height * 0.22f); cs.lineTo(r.width * 0.8f, r.height * 0.8f); cs.stroke() }
                    }
                }
                val normal = COSDictionary()
                normal.setItem(COSName.getPDFName("Yes"), ap(true).cosObject)
                normal.setItem(COSName.Off, ap(false).cosObject)
                val apd = PDAppearanceDictionary()
                apd.cosObject.setItem(COSName.N, normal)
                w.appearance = apd
                w.cosObject.setItem(COSName.AS, COSName.Off)
            }
            val annots = page.annotations; annots.add(w); page.annotations = annots
            form.fields = form.fields + field
            // Acrobat-compatible format / keystroke actions: date and number fields keep working in other viewers
            fun jsAction(code: String) = COSDictionary().apply { setItem(COSName.S, COSName.getPDFName("JavaScript")); setString(COSName.getPDFName("JS"), code) }
            when (type) {
                NewField.DATE -> field.cosObject.setItem(COSName.AA, COSDictionary().apply {
                    setItem(COSName.getPDFName("F"), jsAction("AFDate_FormatEx(\"dd.mm.yyyy\");")); setItem(COSName.getPDFName("K"), jsAction("AFDate_KeystrokeEx(\"dd.mm.yyyy\");"))
                })
                NewField.NUMBER -> field.cosObject.setItem(COSName.AA, COSDictionary().apply {
                    setItem(COSName.getPDFName("F"), jsAction("AFNumber_Format(2, 2, 0, 0, \"\", true);")); setItem(COSName.getPDFName("K"), jsAction("AFNumber_Keystroke(2, 2, 0, 0, \"\", true);"))
                })
                else -> Unit
            }
            if (type == NewField.TEXT || type == NewField.DATE || type == NewField.NUMBER) runCatching { (field as PDTextField).setValue("") }
            if (type == NewField.DROPDOWN) runCatching { (field as com.tom_roush.pdfbox.pdmodel.interactive.form.PDComboBox).setValue(options.firstOrNull() ?: "—") }
            PdfEngine.saveVerified(d, out)
        }

    /**
     * Full (not subset) embedded DejaVu Sans in the form's default resources, so field values can use any
     * Latin/Cyrillic character (ć, č, đ, š, ž …) and appearance streams can be generated now and later.
     */
    internal fun unicodeFormFont(d: PDDocument, form: com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm): COSName {
        if (form.defaultResources == null) form.defaultResources = PDResources()
        val dr = form.defaultResources
        dr.fontNames.firstOrNull { n -> runCatching { dr.getFont(n)?.name?.contains("DejaVu") == true }.getOrDefault(false) }?.let { return it }
        val font = PdfEngine.fontStream().use { com.tom_roush.pdfbox.pdmodel.font.PDType0Font.load(d, it, false) }
        return dr.add(font)
    }

    /** Annotations on a page that can be removed (not form fields, not links), display space, topmost last. */
    fun annotations(src: File, page: Int, password: String? = null): List<AnnotHit> = PdfEngine.withDoc(src, password) { d ->
        val p = d.getPage(page); val g = PdfEngine.geom(p)
        pageAnnotations(p, g)
    }

    internal fun annotationIndex(src: File): List<Pair<Int, AnnotHit>> = PdfEngine.withDoc(src) { doc ->
        buildList {
            for (page in 0 until doc.numberOfPages) {
                val p = doc.getPage(page)
                pageAnnotations(p, PdfEngine.geom(p)).forEach { add(page to it) }
            }
        }
    }

    private val editableAnnotations = setOf("Text", "FreeText", "Highlight", "Underline", "StrikeOut",
        "Squiggly", "Square", "Circle", "Ink", "Stamp", "Line", "Polygon", "PolyLine", "Caret")

    /** Reader taps need only the page annotation dictionaries, including destinations. */
    fun readerTargets(src: File, page: Int) = PdfEngine.withDoc(src) { doc ->
        val p = doc.getPage(page)
        val g = PdfEngine.geom(p)
        PdfEngine.pageLinks(p, g) to pageAnnotations(p, g)
    }

    private fun pageAnnotations(p: com.tom_roush.pdfbox.pdmodel.PDPage, g: PageGeom): List<AnnotHit> {
        return p.annotations.mapIndexedNotNull { i, a ->
            val st = a.subtype ?: ""
            if (st !in editableAnnotations || a.isHidden || a.isNoView) return@mapIndexedNotNull null
            val r = a.rectangle ?: return@mapIndexedNotNull null
            val c1 = g.toDisplay(r.lowerLeftX, r.lowerLeftY); val c2 = g.toDisplay(r.upperRightX, r.upperRightY)
            val q = (a as? PDAnnotationTextMarkup)?.quadPoints
            val lines = if (q == null) emptyList() else (0 until q.size / 8).map { l ->
                val pts = (0 until 4).map { k -> g.toDisplay(q[l * 8 + k * 2], q[l * 8 + k * 2 + 1]) }
                RectF2(pts.minOf { it[0] }, pts.minOf { it[1] }, pts.maxOf { it[0] }, pts.maxOf { it[1] })
            }
            AnnotHit(i, RectF2(minOf(c1[0], c2[0]), minOf(c1[1], c2[1]), maxOf(c1[0], c2[0]), maxOf(c1[1], c2[1])), st, a.contents.orEmpty(), lines,
                PdfDate153.parse(runCatching { a.modifiedDate }.getOrNull() ?: a.cosObject.getString(COSName.getPDFName("CreationDate"))),
                runCatching { a.color?.toRGB()?.let { it or 0xFF000000.toInt() } }.getOrNull(),
                a.cosObject.getFloat(WIDTH156, 1f), a.cosObject.getFloat(COSName.CA, -1f).takeIf { it in 0f..1f })
        }
    }

    /** Changes the text of a note / comment (its pop-up shows the same text in every PDF app). */
    fun setAnnotationText(src: File, out: File, page: Int, index: Int, text: String, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val a = d.getPage(page).annotations.getOrNull(index) ?: error("no such annotation")
        require(a.subtype in editableAnnotations && !a.isLocked && !a.isReadOnly)
        a.contents = text
        (a.cosObject.getDictionaryObject(COSName.getPDFName("Popup")) as? com.tom_roush.pdfbox.cos.COSDictionary)?.setString(COSName.CONTENTS, text)
        a.modifiedDate = PdfDate153.now()
        PdfEngine.saveVerified(d, out)
    }

    /** Removes one annotation (index on the page) and the pop-ups that belong to it. */
    fun deleteAnnotation(src: File, out: File, page: Int, index: Int, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val p = d.getPage(page)
        val list = p.annotations
        val target = list.getOrNull(index) ?: error("no such annotation")
        require(target.subtype in editableAnnotations && !target.isLocked && !target.isReadOnly)
        val popup = target.cosObject.getDictionaryObject(COSName.getPDFName("Popup"))
        p.annotations = ArrayList(list.filter { it !== target && it.cosObject !== popup && it.cosObject.getDictionaryObject(COSName.getPDFName("Parent")) !== target.cosObject })
        PdfEngine.saveVerified(d, out)
    }

    /** Removes a field and its widgets from all pages. */
    fun deleteField(src: File, out: File, name: String, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val form = d.documentCatalog.acroForm ?: error("no form")
        val f = form.getField(name) ?: error("no such field")
        val widgets = f.widgets.map { it.cosObject }.toSet()
        // build a NEW list: PdfBox's COSArrayList does not write in-place removals back to the page
        d.pages.forEach { p -> val a = p.annotations; val keep = a.filter { it.cosObject !in widgets }; if (keep.size != a.size) p.annotations = ArrayList(keep) }
        val parent = f.parent
        if (parent == null) form.fields = form.fields.filter { it.fullyQualifiedName != f.fullyQualifiedName }
        else parent.children = parent.children.filter { it.fullyQualifiedName != f.fullyQualifiedName }
        PdfEngine.saveVerified(d, out)
    }

    fun renameField(src: File, out: File, name: String, newPartial: String, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val form = d.documentCatalog.acroForm ?: error("no form")
        val f = form.getField(name) ?: error("no such field")
        require(newPartial.isNotBlank() && !newPartial.contains('.')) { "invalid name" }
        f.partialName = newPartial
        PdfEngine.saveVerified(d, out)
    }

    // ------------------------------------------------------------------ view copy with visible annotations

    /** Draws an annotation's normal appearance into [cs] per PDF 32000 12.5.5 (BBox x Matrix mapped onto Rect). */
    private fun drawAppearance(cs: PDPageContentStream, a: com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotation): Boolean {
        val ap = a.normalAppearanceStream ?: return false
        val rect = a.rectangle ?: return false
        val bbox = ap.bBox ?: return false
        if (rect.width <= 0f || rect.height <= 0f || bbox.width <= 0f || bbox.height <= 0f) return false
        val m = ap.matrix
        val pts = listOf(bbox.lowerLeftX to bbox.lowerLeftY, bbox.upperRightX to bbox.lowerLeftY, bbox.upperRightX to bbox.upperRightY, bbox.lowerLeftX to bbox.upperRightY)
            .map { (x, y) -> m.transformPoint(x, y) }
        val tx0 = pts.minOf { it.x }; val ty0 = pts.minOf { it.y }; val tx1 = pts.maxOf { it.x }; val ty1 = pts.maxOf { it.y }
        if (tx1 - tx0 <= 0f || ty1 - ty0 <= 0f) return false
        val sx = rect.width / (tx1 - tx0); val sy = rect.height / (ty1 - ty0)
        cs.saveGraphicsState()
        a.cosObject.getFloat(COSName.CA, 1f).takeIf { it < 1f }?.let { op ->
            cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = op; strokingAlphaConstant = op })
        }
        cs.transform(Matrix(sx, 0f, 0f, sy, rect.lowerLeftX - tx0 * sx, rect.lowerLeftY - ty0 * sy))
        cs.drawForm(PDFormXObject(ap.cosObject))
        cs.restoreGraphicsState()
        return true
    }

    /**
     * Returns a view-only copy of [src] in which every visible annotation (markup, notes, stamps, ink, form
     * widgets with their current values) is painted into the page, or null when the file has none.
     */
    fun displayCopy(src: File): File? = PdfEngine.withDoc(src) { displayCopy(it, src) }

    /** the same out of a document that is open already; [d] is changed by it and must not be used for anything else afterwards */
    fun displayCopy(d: PDDocument, src: File): File? {
        var any = missingAppearances(d) > 0
        for (page in d.pages) {
            val annots = runCatching { page.annotations }.getOrDefault(emptyList())
            val drawable = annots.filter { it.subtype != "Link" && it.subtype != "Popup" && !it.isHidden && !it.isNoView && it.normalAppearanceStream != null }
            if (drawable.isEmpty()) continue
            PDPageContentStream(d, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                drawable.forEach { a -> if (runCatching { drawAppearance(cs, a) }.getOrDefault(false)) any = true }
            }
            page.annotations = annots.filter { it.subtype == "Link" }
        }
        // P0 Unicode: not-embedded fonts get a full Unicode substitute so č, ć, đ, Cyrillic … are not dropped
        if (FontFallback.substitute(d) > 0) any = true
        if (!any) return null
        if (d.isEncrypted) d.isAllSecurityToBeRemoved = true
        val out = File(src.parentFile, src.nameWithoutExtension + ".view" + System.nanoTime() + ".pdf")
        d.save(out)
        return out
    }

    /**
     * View copy only: text and choice fields that have a value but no appearance (or a form that asks viewers to
     * build them, NeedAppearances) get one, as Acrobat does when it opens the file. A field font that cannot show a
     * character falls back to the embedded Unicode font. Returns the number of fields given an appearance.
     */
    internal fun missingAppearances(d: PDDocument): Int {
        val form = runCatching { d.documentCatalog.acroForm }.getOrNull() ?: return 0
        val need = runCatching { form.needAppearances }.getOrDefault(false)
        var n = 0
        val fields = runCatching { form.fieldTree.toList() }.getOrDefault(emptyList())
        val todo = fields.filter { f ->
            (f is com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField || f is com.tom_roush.pdfbox.pdmodel.interactive.form.PDChoice) &&
                (f as com.tom_roush.pdfbox.pdmodel.interactive.form.PDTerminalField).let { t ->
                    t.valueAsString.isNotEmpty() && (need || t.widgets.any { it.normalAppearanceStream == null })
                }
        }
        if (todo.isEmpty()) return 0
        form.needAppearances = false
        for (f in todo) {
            val ok = runCatching {
                when (f) {
                    is com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField -> FormEngine.setText(d, form, f, f.value ?: "")
                    is com.tom_roush.pdfbox.pdmodel.interactive.form.PDChoice -> FormEngine.choiceUnicode(d, form, f) { f.setValue(f.value) }
                    else -> Unit
                }
            }.isSuccess
            if (ok) n++
        }
        return n
    }

    // ------------------------------------------------------------------ make nested text editable

    /**
     * Copies the content of form XObjects used on the page into the page's own content stream (q, cm, BBox clip,
     * the form's operators with resources renamed into the page, Q). The page looks the same, but all text is
     * then top-level content that can be edited line by line. Returns false when the page has no forms.
     */
    fun inlineForms(src: File, out: File, pageIndex: Int, password: String? = null): Boolean = PdfEngine.withDoc(src, password) { d ->
        val page = d.getPage(pageIndex)
        val originalResources = page.resources ?: return@withDoc false
        val pageRes = PDResources(COSDictionary(originalResources.cosObject))
        var counter = 0
        var changed = false
        val expandedPageForms = mutableSetOf<COSName>()
        val catFor = mapOf(
            "Tf" to COSName.FONT, "gs" to COSName.EXT_G_STATE, "Do" to COSName.XOBJECT, "cs" to COSName.COLORSPACE,
            "CS" to COSName.COLORSPACE, "sh" to COSName.SHADING, "scn" to COSName.PATTERN, "SCN" to COSName.PATTERN,
            "BDC" to COSName.PROPERTIES, "DP" to COSName.PROPERTIES,
        )
        fun importName(cat: COSName, name: COSName, from: PDResources): COSName {
            val sd = from.cosObject.getCOSDictionary(cat) ?: return name
            val v = sd.getItem(name) ?: return name
            val current = pageRes.cosObject.getCOSDictionary(cat)
            val dd = if (current != null && current !== originalResources.cosObject.getCOSDictionary(cat)) current
                else (current?.let { COSDictionary(it) } ?: COSDictionary()).also { pageRes.cosObject.setItem(cat, it) }
            var n: COSName
            do { n = COSName.getPDFName("Sg${counter++}") } while (dd.containsKey(n))
            dd.setItem(n, v)
            return n
        }
        fun process(tokens: List<Any>, res: PDResources, depth: Int, outTok: MutableList<Any>) {
            val operands = ArrayList<Any>()
            for (t in tokens) {
                if (t !is com.tom_roush.pdfbox.contentstream.operator.Operator) { operands += t; continue }
                val op = t.name
                if (op == "Do" && depth < 5) {
                    val nm = operands.lastOrNull() as? COSName
                    val x = nm?.let { runCatching { res.getXObject(it) }.getOrNull() }
                    if (x is PDFormXObject) {
                        val ft = runCatching { com.tom_roush.pdfbox.pdfparser.PDFStreamParser(x).let { p -> p.parse(); p.tokens } }.getOrNull()
                        if (ft != null) {
                            val m = x.matrix
                            outTok += com.tom_roush.pdfbox.contentstream.operator.Operator.getOperator("q")
                            listOf(m.scaleX, m.shearY, m.shearX, m.scaleY, m.translateX, m.translateY).forEach { outTok += com.tom_roush.pdfbox.cos.COSFloat(it) }
                            outTok += com.tom_roush.pdfbox.contentstream.operator.Operator.getOperator("cm")
                            x.bBox?.let { bb ->
                                listOf(bb.lowerLeftX, bb.lowerLeftY, bb.width, bb.height).forEach { outTok += com.tom_roush.pdfbox.cos.COSFloat(it) }
                                outTok += com.tom_roush.pdfbox.contentstream.operator.Operator.getOperator("re")
                                outTok += com.tom_roush.pdfbox.contentstream.operator.Operator.getOperator("W")
                                outTok += com.tom_roush.pdfbox.contentstream.operator.Operator.getOperator("n")
                            }
                            process(ft, x.resources ?: res, depth + 1, outTok)
                            outTok += com.tom_roush.pdfbox.contentstream.operator.Operator.getOperator("Q")
                            if (depth == 0 && nm != null) expandedPageForms += nm
                            operands.clear(); changed = true
                            continue
                        }
                    }
                }
                if (depth > 0) {
                    val cat = catFor[op]
                    if (cat != null) for (i in operands.indices) {
                        val o = operands[i]
                        if (o is COSName && !(cat == COSName.COLORSPACE && o.name in setOf("DeviceRGB", "DeviceGray", "DeviceCMYK", "Pattern"))) {
                            operands[i] = importName(cat, o, res)
                        }
                    }
                }
                outTok.addAll(operands); outTok += t; operands.clear()
            }
            outTok.addAll(operands)
        }
        val tokens = com.tom_roush.pdfbox.pdfparser.PDFStreamParser(page).let { p -> p.parse(); p.tokens }
        val outTok = ArrayList<Any>()
        process(tokens, originalResources, 0, outTok)
        if (!changed) return@withDoc false
        val remainingNames = outTok.indices.mapNotNull { index ->
            if ((outTok[index] as? com.tom_roush.pdfbox.contentstream.operator.Operator)?.name == "Do")
                outTok.getOrNull(index - 1) as? COSName else null
        }.toSet()
        pageRes.cosObject.getCOSDictionary(COSName.XOBJECT)?.let { original ->
            val xObjects = COSDictionary(original)
            (expandedPageForms - remainingNames).forEach { xObjects.removeItem(it) }
            pageRes.cosObject.setItem(COSName.XOBJECT, xObjects)
        }
        val stream = com.tom_roush.pdfbox.pdmodel.common.PDStream(d)
        stream.createOutputStream(COSName.FLATE_DECODE).use { os -> com.tom_roush.pdfbox.pdfwriter.ContentStreamWriter(os).writeTokens(outTok) }
        page.resources = pageRes
        page.setContents(stream)
        PdfEngine.saveVerified(d, out)
        true
    }
}
