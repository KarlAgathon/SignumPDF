package io.github.karlagathon.signumpdf.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdfparser.PDFStreamParser
import com.tom_roush.pdfbox.pdfwriter.ContentStreamWriter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDVectorFont
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionGoTo
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionURI
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationRubberStamp
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDSignatureField
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Real PDF engine operations on files (PdfBox-Android). Every operation reads one file and writes a NEW file;
 * the input is never modified. Callers run these off the main thread.
 */
object PdfEngine {
    private lateinit var app: Context
    fun init(ctx: Context) { app = ctx.applicationContext }

    /** A file from the app's assets (bundled fonts). */
    fun asset(path: String): InputStream = app.assets.open(path)

    fun fontStream(bold: Boolean = false): InputStream =
        app.assets.open(if (bold) "fonts/DejaVuSans-Bold.ttf" else "fonts/DejaVuSans.ttf")

    /**
     * Every character on the page that a text extractor can read – also text inside nested form XObjects,
     * annotations-free page content and the invisible OCR layer – in reading order, one group per line.
     */
    fun selectableChars(d: PDDocument, pageIndex: Int, g: PageGeom, scannedPage: Boolean = false): List<CharBox> {
        val out = ArrayList<CharBox>()
        var line = -1
        var vertical = 0
        val st = object : com.tom_roush.pdfbox.text.PDFTextStripper() {
            override fun writeString(text: String, positions: MutableList<com.tom_roush.pdfbox.text.TextPosition>) {
                line++
                var gapNext = false
                var prevRight = Float.NaN; var prevSize = 0f
                for (tp in positions) {
                    val u = tp.unicode ?: continue
                    if (u.isBlank()) { gapNext = true; continue }
                    val m = tp.textMatrix
                    val a = m.scaleX; val b = m.shearY; val c = m.shearX; val dd = m.scaleY
                    val hu = kotlin.math.hypot(a.toDouble(), b.toDouble()).toFloat().coerceAtLeast(0.001f)
                    val hv = kotlin.math.hypot(c.toDouble(), dd.toDouble()).toFloat().coerceAtLeast(0.001f)
                    val ux = a / hu; val uy = b / hu; val vx = c / hv; val vy = dd / hv
                    val w = tp.widthDirAdj.coerceAtLeast(hv * 0.2f)
                    val ox = m.translateX; val oy = m.translateY
                    val pts = listOf(
                        floatArrayOf(ox - vx * hv * 0.22f, oy - vy * hv * 0.22f), floatArrayOf(ox + ux * w - vx * hv * 0.22f, oy + uy * w - vy * hv * 0.22f),
                        floatArrayOf(ox + vx * hv * 0.9f, oy + vy * hv * 0.9f), floatArrayOf(ox + ux * w + vx * hv * 0.9f, oy + uy * w + vy * hv * 0.9f),
                    ).map { g.toDisplay(it[0], it[1]) }
                    val box = RectF2(pts.minOf { it[0] }, pts.minOf { it[1] }, pts.maxOf { it[0] }, pts.maxOf { it[1] })
                    // reading direction on screen: along the baseline
                    val b0 = g.toDisplay(ox, oy); val b1 = g.toDisplay(ox + ux * w, oy + uy * w)
                    if (kotlin.math.abs(b1[1] - b0[1]) > kotlin.math.abs(b1[0] - b0[0])) vertical++
                    val gap = gapNext || (!prevRight.isNaN() && box.left - prevRight > prevSize * 0.18f)
                    out += CharBox(u, box, line, gap && out.lastOrNull()?.run == line)
                    gapNext = false; prevRight = box.right; prevSize = hv
                }
            }
        }
        st.sortByPosition = true
        st.startPage = pageIndex + 1; st.endPage = pageIndex + 1
        runCatching { st.getText(d) }
        // 15.12.2026 (owner's Adobe Scan "Rješenje" PDF): some scanners write their hidden text layer turned by 90° against
        // the picture — selecting then paints tall blue columns over the page. On a scanned page whose hidden text runs
        // mostly top-to-bottom, that layer does not match what is seen, so it is not offered for selection at all
        // (the page behaves like a picture; the user can still run text recognition on request).
        if (scannedPage && out.size >= 20 && vertical > out.size * 0.6f) {
            io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("TEXT_LAYER_ROTATED_IGNORED")
            return emptyList()
        }
        return out
    }

    fun loadFont(doc: PDDocument, bold: Boolean = false): PDType0Font = fontStream(bold).use { PDType0Font.load(doc, it) }

    /** Bundled DejaVu faces (Bitstream Vera licence): DejaVuSans, DejaVuSans-Bold, DejaVuSerif, DejaVuSerif-Bold, DejaVuSansMono. */
    fun supportsDocumentText(text: String, familyId: String, bold: Boolean, italic: Boolean): Boolean {
        return runCatching {
            PDDocument().use { document ->
                val path = DocumentFonts.family(familyId).path(bold, italic)
                val font = app.assets.open(path).use { PDType0Font.load(document, it) }
                text.lineSequence().forEach { font.encode(it) }
            }
        }.isSuccess
    }

    fun loadFontNamed(doc: PDDocument, name: String): PDType0Font =
        runCatching { app.assets.open("fonts/$name.ttf").use { PDType0Font.load(doc, it) } }.getOrElse { loadFont(doc, true) }

    fun open(file: File, password: String? = null): PDDocument = try {
        PDDocument.load(file, password ?: "", MemoryUsageSetting.setupMixed(48L * 1024 * 1024))
    } catch (e: InvalidPasswordException) {
        throw PdfPasswordException()
    }

    inline fun <T> withDoc(file: File, password: String? = null, block: (PDDocument) -> T): T {
        val d = open(file, password)
        try { return block(d) } finally { d.close() }
    }

    /** Saves to [out] and checks the result opens again with the expected page count. */
    fun saveVerified(doc: PDDocument, out: File, expectPages: Int = doc.numberOfPages, password: String? = null) {
        out.parentFile?.mkdirs()
        val tmp = File(out.parentFile, out.name + ".part")
        doc.save(tmp)
        val n = withDoc(tmp, password) { it.numberOfPages }
        if (n != expectPages) { tmp.delete(); error("verification failed: $n != $expectPages pages") }
        if (out.exists()) out.delete()
        if (!tmp.renameTo(out)) { tmp.copyTo(out, overwrite = true); tmp.delete() }
    }

    fun geom(page: PDPage): PageGeom {
        val cb = page.cropBox
        val r = ((page.rotation % 360) + 360) % 360
        return PageGeom(cb.lowerLeftX, cb.lowerLeftY, cb.upperRightX, cb.upperRightY, if (r % 90 == 0) r else 0)
    }

    fun geoms(file: File): List<PageGeom> = withDoc(file) { d -> d.pages.map { geom(it) } }
    fun geoms(d: PDDocument): List<PageGeom> = d.pages.map { geom(it) }

    fun needsPassword(file: File): Boolean = try { withDoc(file) { false } } catch (e: PdfPasswordException) { true }

    fun info(file: File, password: String? = null): DocInfo = withDoc(file, password) { info(it) }

    /** the same out of a document that is open already */
    fun info(d: PDDocument): DocInfo {
        val form = d.documentCatalog.acroForm
        val sigs = runCatching { form?.fieldTree?.any { it is PDSignatureField && it.cosObject.getDictionaryObject(COSName.V) != null } ?: false }.getOrDefault(false)
        return DocInfo(
            pageCount = d.numberOfPages,
            encrypted = d.isEncrypted,
            hasSignatures = sigs,
            hasXfa = runCatching { form?.hasXFA() ?: false }.getOrDefault(false),
            hasForm = form != null && runCatching { form.fields.isNotEmpty() }.getOrDefault(false),
            canModify = d.currentAccessPermission.canModify(),
            canCopy = d.currentAccessPermission.canExtractContent(),
            canAnnotate = d.currentAccessPermission.canModifyAnnotations(),
            canFill = d.currentAccessPermission.canFillInForm(),
            owner = d.currentAccessPermission.isOwnerPermission,
            canPrint = d.currentAccessPermission.canPrint(),
            title = runCatching { d.documentInformation?.title?.trim()?.takeIf { it.isNotEmpty() } }.getOrNull(),
            author = runCatching { d.documentInformation?.author?.trim()?.takeIf { it.isNotEmpty() } }.getOrNull(),
            subject = runCatching { d.documentInformation?.subject?.trim()?.takeIf { it.isNotEmpty() } }.getOrNull(),
            keywords = runCatching { d.documentInformation?.keywords?.trim()?.takeIf { it.isNotEmpty() } }.getOrNull(),
            creator = runCatching { d.documentInformation?.creator?.trim()?.takeIf { it.isNotEmpty() } }.getOrNull(),
            producer = runCatching { d.documentInformation?.producer?.trim()?.takeIf { it.isNotEmpty() } }.getOrNull(),
            created = runCatching { d.documentInformation?.creationDate?.timeInMillis }.getOrNull(),
            modified = runCatching { d.documentInformation?.modificationDate?.timeInMillis }.getOrNull(),
            version = runCatching { d.version.takeIf { it > 0f }?.let { "%.1f".format(java.util.Locale.ROOT, it) } }.getOrNull(),
            pageWidthPt = runCatching { if (d.numberOfPages > 0) geom(d.getPage(0)).let { g -> if (g.rotation % 180 == 0) g.urx - g.llx else g.ury - g.lly } else null }.getOrNull(),
            pageHeightPt = runCatching { if (d.numberOfPages > 0) geom(d.getPage(0)).let { g -> if (g.rotation % 180 == 0) g.ury - g.lly else g.urx - g.llx } else null }.getOrNull(),
            fieldCount = runCatching { form?.fieldTree?.count { it !is PDSignatureField && it is com.tom_roush.pdfbox.pdmodel.interactive.form.PDTerminalField } ?: 0 }.getOrDefault(0),
            signatureCount = runCatching { form?.fieldTree?.count { it is PDSignatureField && it.cosObject.getDictionaryObject(COSName.V) != null } ?: 0 }.getOrDefault(0),
        )
    }

    /** Removes the protection of a file the user has the password for (working copy only). */
    fun decryptTo(src: File, password: String, out: File) {
        withDoc(src, password) { d ->
            d.isAllSecurityToBeRemoved = true
            saveVerified(d, out)
        }
    }

    // ---------------------------------------------------------------- scanning

    fun scanPage(file: File, pageIndex: Int): PageScan = withDoc(file) { d ->
        val page = d.getPage(pageIndex)
        val g = geom(page)
        val sc = ContentScanner(page, g).scan()
        val pairs = sc.runs()
        val runs = pairs.map { it.first }
        val imgs = sc.images.map { ImageObj(it.opIndex, it.bounds, it.pxW, it.pxH) }
        // a scanned page: one picture covers most of it
        val scanned = imgs.any { it.bounds.width * it.bounds.height >= g.width * g.height * 0.8f }
        val chars = selectableChars(d, pageIndex, g, scanned)
        PageScan(runs, imgs, pageLinks(page, g), runs.isNotEmpty() || sc.nestedTextSeen, chars)
    }

    internal fun pageLinks(page: PDPage, g: PageGeom): List<LinkObj> = runCatching {
            page.annotations.filterIsInstance<PDAnnotationLink>().mapNotNull { l ->
                val r = l.rectangle ?: return@mapNotNull null
                val p1 = g.toDisplay(r.lowerLeftX, r.lowerLeftY); val p2 = g.toDisplay(r.upperRightX, r.upperRightY)
                val bounds = RectF2(minOf(p1[0], p2[0]), minOf(p1[1], p2[1]), maxOf(p1[0], p2[0]), maxOf(p1[1], p2[1]))
                when (val a = runCatching { l.action }.getOrNull()) {
                    is PDActionURI -> LinkObj(bounds, a.uri, null)
                    is PDActionGoTo -> (a.destination as? PDPageDestination)?.let { LinkObj(bounds, null, it.retrievePageNumber()) }
                    else -> (runCatching { l.destination }.getOrNull() as? PDPageDestination)?.let { LinkObj(bounds, null, it.retrievePageNumber()) }
                }
            }
        }.getOrDefault(emptyList())

    // ---------------------------------------------------------------- native content editing

    internal class Tokens(val list: MutableList<Any>) {
        val opPos: IntArray = list.indices.filter { list[it] is Operator }.toIntArray()
        fun pos(opIndex: Int) = opPos.getOrElse(opIndex) { -1 }
    }

    internal fun tokens(page: PDPage): Tokens {
        val p = PDFStreamParser(page)
        p.parse()
        @Suppress("UNCHECKED_CAST")
        return Tokens(ArrayList(p.tokens as List<Any>))
    }

    internal fun writeTokens(doc: PDDocument, page: PDPage, list: List<Any>) {
        val s = PDStream(doc)
        s.createOutputStream(COSName.FLATE_DECODE).use { ContentStreamWriter(it).writeTokens(list) }
        page.setContents(s)
    }

    /** Encodes text in the run's own font; null when the embedded font cannot show every character. */
    private fun encodeNative(font: PDFont, text: String): ByteArray? {
        val bytes = try { font.encode(text) } catch (e: Exception) { return null }
        val ins = ByteArrayInputStream(bytes)
        val decoded = StringBuilder()
        while (ins.available() > 0) {
            val code = try { font.readCode(ins) } catch (e: Exception) { return null }
            if (font is PDVectorFont && !runCatching { font.hasGlyph(code) }.getOrDefault(false)) return null
            decoded.append(runCatching { font.toUnicode(code) }.getOrNull() ?: return null)
        }
        return if (decoded.toString() == text) bytes else null
    }

    private fun setOpText(t: Tokens, opIndex: Int, bytes: ByteArray) {
        val p = t.pos(opIndex)
        if (p <= 0) throw UnsupportedEditException("operator not found")
        val op = (t.list[p] as Operator).name
        when (op) {
            "Tj", "'", "\"" -> t.list[p - 1] = COSString(bytes)
            "TJ" -> t.list[p - 1] = COSArray().apply { add(COSString(bytes)) }
            else -> throw UnsupportedEditException("not a text operator: $op")
        }
    }

    private fun pageText(doc: PDDocument, pageIndex: Int): String {
        val s = PDFTextStripper(); s.startPage = pageIndex + 1; s.endPage = pageIndex + 1
        return s.getText(doc)
    }

    private fun norm(s: String) = s.replace(Regex("\\s+"), "")

    /**
     * Replaces the text of an existing line. First tries the original embedded font (true native edit);
     * if it lacks glyphs, removes the original operators and writes the new text with an embedded licensed
     * font at the same position/size (reported as SUBSTITUTED). Result is verified by text re-extraction.
     */
    /**
     * Replaces only the glyphs of a line whose centres lie inside [sel] (display space) with [newText]; the rest
     * of the line keeps its text. [format] then applies to the replaced part only.
     */
    fun replaceInRun(src: File, out: File, pageIndex: Int, opIndices: List<Int>, sel: RectF2, newText: String, format: TextFormat? = null, password: String? = null, strictNative: Boolean = false): EditResult {
        val (full, range) = withDoc(src, password) { d ->
            val page = d.getPage(pageIndex)
            val sc = ContentScanner(page, geom(page)).scan()
            val glyphs = sc.runs().firstOrNull { it.first.opIndices == opIndices }?.second ?: throw UnsupportedEditException("text changed")
            // rebuild the line text exactly as runs() does, remembering where each glyph starts and ends
            val sb = StringBuilder(); val starts = IntArray(glyphs.size); val ends = IntArray(glyphs.size)
            for ((i, g) in glyphs.withIndex()) {
                if (i > 0) { val p = glyphs[i - 1]; if (g.x0 - p.x1 > p.size * 0.18f && sb.isNotEmpty() && sb.last() != ' ' && g.unicode != " ") sb.append(' ') }
                starts[i] = sb.length; sb.append(g.unicode ?: "\uFFFD"); ends[i] = sb.length
            }
            val inSel = glyphs.indices.filter { i -> val g = glyphs[i]; sel.contains((g.x0 + g.x1) / 2, (g.y0 + g.y1) / 2, 1f) && g.unicode?.isNotBlank() == true }
            if (inSel.isEmpty()) throw UnsupportedEditException("selection not on this line")
            val text = sb.toString()
            val lead = text.length - text.trimStart().length
            (text to (starts[inSel.first()] - lead until ends[inSel.last()] - lead))
        }
        val trimmed = full.trim()
        val explicitFont = format?.fontFamilyId != null
        if (explicitFont && (range.first != 0 || range.last + 1 != trimmed.length)) {
            throw UnsupportedEditException("choose a complete line for a font change")
        }
        val newFull = trimmed.substring(0, range.first.coerceIn(0, trimmed.length)) + newText + trimmed.substring((range.last + 1).coerceIn(0, trimmed.length))
        val styled = if (format != null && !explicitFont) (range.first until range.first + newText.length) else null
        return replaceText(src, out, pageIndex, opIndices, newFull, password, format, styled, strictNative)
    }

    internal data class Replacement(
        val page: Int, val operator: Int?, val before: String, val after: String, val occurrences: Int,
        val eligible: Boolean
    )

    internal fun planReplacements(src: File, term: String, replacement: String, options: SearchOptions,
                                  pages: Set<Int>? = null): List<Replacement> {
        require(term.isNotBlank())
        return withDoc(src) { doc ->
            buildList {
                for (pageIndex in 0 until doc.numberOfPages) {
                    if (pages != null && pageIndex !in pages) continue
                    val page = doc.getPage(pageIndex)
                    val stream = tokens(page)
                    val runs = ContentScanner(page, geom(page)).scan().runs()
                    val uses = runs.flatMap { it.first.opIndices }.groupingBy { it }.eachCount()
                    for ((run, glyphs) in runs) {
                        val ranges = options.matches(run.text, term).toList()
                        if (ranges.isEmpty()) continue
                        val after = StringBuilder(run.text).apply {
                            for (range in ranges.asReversed()) replace(range.first, range.last + 1, replacement)
                        }.toString()
                        val op = run.opIndices.singleOrNull()
                        val pos = op?.let(stream::pos) ?: -1
                        val font = glyphs.first().font
                        val plain = page.rotation % 360 == 0 && pos > 0 && (stream.list[pos] as Operator).name == "Tj" &&
                            uses[op] == 1 && run.unicodeComplete && !font.isVertical &&
                            glyphs.all { !it.invisible && it.unicode?.length == 1 && it.trm[0] > 0f &&
                                it.trm[3] > 0f && it.trm[1] == 0f && it.trm[2] == 0f } &&
                            glyphs.joinToString("") { it.unicode.orEmpty() } == run.text
                        val fits = plain && after != run.text && encodeNative(font, after) != null &&
                            font.getStringWidth(after) <= font.getStringWidth(run.text) &&
                            (font.getStringWidth(after) == font.getStringWidth(run.text) ||
                                stream.opPos.getOrNull(requireNotNull(op) + 1)?.let { (stream.list[it] as Operator).name } == "ET")
                        add(Replacement(pageIndex, op, run.text, after, ranges.size, fits))
                    }
                }
            }
        }
    }

    internal fun applyReplacements(src: File, out: File, selected: List<Replacement>) {
        require(selected.isNotEmpty() && selected.all { it.eligible } && src != out)
        withDoc(src) { doc ->
            for ((pageIndex, changes) in selected.groupBy { it.page }) {
                val page = doc.getPage(pageIndex)
                val stream = tokens(page)
                val runs = ContentScanner(page, geom(page)).scan().runs()
                require(changes.map { it.operator }.distinct().size == changes.size)
                for (change in changes) {
                    val op = requireNotNull(change.operator)
                    val run = runs.single { it.first.opIndices == listOf(op) && it.first.text == change.before }
                    val bytes = encodeNative(run.second.first().font, change.after)
                        ?: throw UnsupportedEditException("Font cannot encode replacement")
                    setOpText(stream, op, bytes)
                }
                writeTokens(doc, page, stream.list)
            }
            saveVerified(doc, out)
        }
        try {
            withDoc(src) { original ->
                withDoc(out) { doc ->
                    for ((pageIndex, changes) in selected.groupBy { it.page }) {
                        fun glyphs(document: PDDocument): Map<Int, List<GlyphRec>> {
                            val page = document.getPage(pageIndex)
                            return ContentScanner(page, geom(page)).scan().glyphs.groupBy { it.opIndex }
                        }
                        val before = glyphs(original)
                        val after = glyphs(doc)
                        val edited = changes.mapNotNull { it.operator }.toSet()
                        check(before.keys - edited == after.keys - edited)
                        for (op in before.keys - edited) {
                            val prior = before.getValue(op)
                            val next = after.getValue(op)
                            check(prior.size == next.size && prior.indices.all { i ->
                                prior[i].unicode == next[i].unicode && prior[i].trm.contentEquals(next[i].trm)
                            })
                        }
                        for (change in changes) {
                            val written = after[change.operator].orEmpty()
                            check(written.joinToString("") { it.unicode.orEmpty() } == change.after)
                            if (written.isNotEmpty()) {
                                val prior = before.getValue(requireNotNull(change.operator))
                                check(written.first().trm.contentEquals(prior.first().trm))
                                check(written.maxOf { it.x1 } <= prior.maxOf { it.x1 } + 0.1f)
                            }
                        }
                    }
                }
            }
        } catch (failure: Throwable) {
            out.delete()
            throw failure
        }
    }

    fun replaceText(src: File, out: File, pageIndex: Int, opIndices: List<Int>, newText: String, password: String? = null, format: TextFormat? = null, styledRange: IntRange? = null, strictNative: Boolean = false): EditResult =
        withDoc(src, password) { d ->
            val page = d.getPage(pageIndex)
            val g = geom(page)
            val sc = ContentScanner(page, g).scan()
            val run = sc.runs().firstOrNull { it.first.opIndices == opIndices } ?: throw UnsupportedEditException("text changed")
            val glyphs = run.second
            val oldText = run.first.text
            val before = pageText(d, pageIndex)
            val t = tokens(page)
            val font = glyphs.first().font
            val scanned = run.first.invisible
            val explicitFace = format?.fontFamilyId?.let { DocumentFonts.family(it).path(format.bold, format.italic) }
            val chosen = explicitFace?.let { face -> app.assets.open(face).use { PDType0Font.load(d, it) } }
            if (chosen != null) {
                val proposed = runCatching { chosen.getStringWidth(newText) * (format?.sizeFactor ?: 1f) }.getOrNull()
                val original = runCatching { font.getStringWidth(oldText) }.getOrNull()
                if (scanned || !run.first.unicodeComplete || opIndices.size != 1 || proposed == null ||
                    original == null || proposed > original + 1f) {
                    throw UnsupportedEditException("selected font cannot safely fit in the original line")
                }
            }
            // P0 Unicode: a font that is not embedded is only kept for characters the line already showed; new
            // non-ASCII characters (č, ć, Cyrillic …) are written with an embedded font so every viewer can draw them
            val notEmbeddedNewChars = !runCatching { font.isEmbedded }.getOrDefault(true) && newText.any { it.code > 126 && it !in oldText }
            val native = if (format == null && !scanned && !notEmbeddedNewChars && glyphs.all { it.font === font }) encodeNative(font, newText) else null
            if (strictNative && (native == null || opIndices.size != 1 || !run.first.unicodeComplete ||
                    font.getStringWidth(newText) > font.getStringWidth(oldText) + 1f)) {
                throw UnsupportedEditException("original font or space cannot safely represent replacement")
            }
            val mode: EditMode
            // only operators that show text carry the line's string (T*, Td … in between are kept as they are)
            val shows = opIndices.filter { i -> val p = t.pos(i); p > 0 && (t.list[p] as? Operator)?.name in setOf("Tj", "TJ", "'", "\"") }
            if (shows.isEmpty()) throw UnsupportedEditException("no text operator")
            if (native != null) {
                setOpText(t, shows.first(), native)
                shows.drop(1).forEach { setOpText(t, it, ByteArray(0)) }
                writeTokens(d, page, t.list)
                mode = EditMode.NATIVE
            } else {
                shows.forEach { setOpText(t, it, ByteArray(0)) }
                writeTokens(d, page, t.list)
                if (newText.isNotEmpty()) {
                    val f = glyphs.first()
                    val m = f.trm
                    val baseBold = run.first.fontName.contains("Bold", ignoreCase = true)
                    val newFont = chosen ?: loadFont(d, if (styledRange == null) (format?.bold ?: baseBold) else baseBold)
                    val k = if (styledRange == null) (format?.sizeFactor ?: 1f) else 1f
                    PDPageContentStream(d, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        if (scanned) {
                            // OCR text sits over a picture: cover the old picture text, then write visible text
                            val b = run.first.bounds
                            val c1 = g.toUser(b.left - 1f, b.top - 1f); val c2 = g.toUser(b.right + 1f, b.bottom + 1f)
                            cs.setNonStrokingColor(1f, 1f, 1f)
                            cs.addRect(minOf(c1[0], c2[0]), minOf(c1[1], c2[1]), kotlin.math.abs(c2[0] - c1[0]), kotlin.math.abs(c2[1] - c1[1])); cs.fill()
                        }
                        cs.beginText()
                        if (scanned) cs.setRenderingMode(com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode.FILL)
                        cs.setFont(newFont, 1f)
                        setFill(cs, format?.color ?: if (scanned) 0xFF000000.toInt() else f.color)
                        if (styledRange == null || format == null) {
                            cs.setTextMatrix(Matrix(m[0] * k, m[1] * k, m[2] * k, m[3] * k, m[4], m[5]))
                            cs.showText(TextShaping.visual(newText))
                        } else {
                            // prefix / formatted part / suffix in one line; the text matrix advances after each part
                            val fs = kotlin.math.hypot(m[2].toDouble(), m[3].toDouble()).toFloat().coerceAtLeast(0.01f)
                            cs.setTextMatrix(Matrix(m[0] / fs, m[1] / fs, m[2] / fs, m[3] / fs, m[4], m[5]))
                            val r0 = styledRange.first.coerceIn(0, newText.length); val r1 = (styledRange.last + 1).coerceIn(r0, newText.length)
                            val boldFont = if (format.bold != baseBold) loadFont(d, format.bold) else newFont
                            listOf(Triple(newText.substring(0, r0), false, 0), Triple(newText.substring(r0, r1), true, 0), Triple(newText.substring(r1), false, 0)).forEach { (part, fmt, _) ->
                                if (part.isEmpty()) return@forEach
                                cs.setFont(if (fmt) boldFont else newFont, fs * (if (fmt) format.sizeFactor else 1f))
                                setFill(cs, if (fmt) (format.color ?: if (scanned) 0xFF000000.toInt() else f.color) else if (scanned) 0xFF000000.toInt() else f.color)
                                cs.showText(TextShaping.visual(part))
                            }
                        }
                        cs.endText()
                    }
                }
                mode = if (scanned) EditMode.SCAN_COVERED else EditMode.SUBSTITUTED
            }
            saveVerified(d, out)
            // verification: new text extractable, old occurrence removed
            val verified = withDoc(out) { o ->
                val after = pageText(o, pageIndex)
                val newOk = newText.isBlank() || norm(after).contains(norm(newText))
                val oldGone = norm(newText).contains(norm(oldText)) ||
                    Regex.escape(norm(oldText)).toRegex().findAll(norm(after)).count() < Regex.escape(norm(oldText)).toRegex().findAll(norm(before)).count()
                newOk && oldGone
            }
            if ((strictNative || chosen != null) && !verified) {
                out.delete()
                throw UnsupportedEditException("replacement could not be verified")
            }
            EditResult(mode, verified, run.first.fontName)
        }

    /** Removes an image drawn by the page (the Do operator), or moves/resizes it by rewriting its matrix. */
    fun transformImage(src: File, out: File, pageIndex: Int, opIndex: Int, newBounds: RectF2?, password: String? = null,
                       flipH: Boolean = false, flipV: Boolean = false, opacity: Float? = null,
                       /** 1.5.3: a quarter turn clockwise around the middle, a little smaller when it would leave the page */
                       turn: Boolean = false) =
        withDoc(src, password) { d ->
            val page = d.getPage(pageIndex)
            val g = geom(page)
            val sc = ContentScanner(page, g).scan()
            val img = sc.images.firstOrNull { it.opIndex == opIndex } ?: throw UnsupportedEditException("image changed")
            val t = tokens(page)
            val p = t.pos(opIndex)
            if (p <= 0 || (t.list[p] as Operator).name != "Do") throw UnsupportedEditException("not an image operator")
            val nameTok = t.list[p - 1]
            if (newBounds == null) {
                t.list.removeAt(p); t.list.removeAt(p - 1)
            } else {
                // old/new boxes in user space (axis-aligned because /Rotate is a multiple of 90)
                fun userBox(r: RectF2): FloatArray {
                    val a = g.toUser(r.left, r.top); val b = g.toUser(r.right, r.bottom)
                    return floatArrayOf(minOf(a[0], b[0]), minOf(a[1], b[1]), maxOf(a[0], b[0]), maxOf(a[1], b[1]))
                }
                val o = userBox(img.bounds); val n = userBox(newBounds)
                val sx = (n[2] - n[0]) / max(0.01f, o[2] - o[0]); val sy = (n[3] - n[1]) / max(0.01f, o[3] - o[1])
                // mirror inside the new box (1.2.2); on pages turned by 90°/270° the screen axes are the other user axes
                val sideways = g.rotation == 90 || g.rotation == 270
                val mirrorX = if (sideways) flipV else flipH
                val mirrorY = if (sideways) flipH else flipV
                val pMat = if (turn) Turn153.matrix(o, page.cropBox.width, page.cropBox.height) else floatArrayOf(
                    if (mirrorX) -sx else sx, 0f, 0f, if (mirrorY) -sy else sy,
                    if (mirrorX) n[2] + sx * o[0] else n[0] - sx * o[0],
                    if (mirrorY) n[3] + sy * o[1] else n[1] - sy * o[1],
                )
                // 1.6.0: a frame that would cut the picture at its new place goes along
                if (opacity == null || opacity >= 0.999f) {
                    val c = listOf(o[0] to o[1], o[2] to o[1], o[0] to o[3], o[2] to o[3]).map { (x, y) -> Affine.apply(pMat, x, y).let { g.toDisplay(it[0], it[1]) } }
                    val to = RectF2(c.minOf { it[0] }, c.minOf { it[1] }, c.maxOf { it[0] }, c.maxOf { it[1] })
                    if (MoveOut160.move(t.list, g, listOf(GfxItem(p - 1, p, img.bounds, img.ctm, true)), to, pMat)) { writeTokens(d, page, t.list); saveVerified(d, out); return@withDoc }
                }
                val nMat = Affine.mul(Affine.mul(img.ctm, pMat), Affine.inv(img.ctm))
                val repl = ArrayList<Any>()
                repl += Operator.getOperator("q")
                if (opacity != null && opacity < 0.999f) {
                    val gs = PDExtendedGraphicsState().apply {
                        nonStrokingAlphaConstant = opacity.coerceIn(0.05f, 1f); strokingAlphaConstant = opacity.coerceIn(0.05f, 1f)
                    }
                    val res = page.resources ?: com.tom_roush.pdfbox.pdmodel.PDResources().also { page.resources = it }
                    repl += res.add(gs)
                    repl += Operator.getOperator("gs")
                }
                nMat.forEach { repl += COSFloat(it) }
                repl += Operator.getOperator("cm")
                repl += nameTok
                repl += Operator.getOperator("Do")
                repl += Operator.getOperator("Q")
                t.list.removeAt(p); t.list.removeAt(p - 1)
                t.list.addAll(p - 1, repl)
            }
            writeTokens(d, page, t.list)
            saveVerified(d, out)
        }

    /** 1.3.7 beta.15 (redesign 1.6 image bar): where an image is used and which picture it is. */
    private class ImageAt(val page: PDPage, val t: Tokens, val p: Int, val name: COSName, val ctm: FloatArray, val img: PDImageXObject)

    private fun imageAt(d: PDDocument, pageIndex: Int, opIndex: Int): ImageAt {
        val page = d.getPage(pageIndex)
        val rec = ContentScanner(page, geom(page)).scan().images.firstOrNull { it.opIndex == opIndex } ?: throw UnsupportedEditException("image changed")
        val t = tokens(page)
        val p = t.pos(opIndex)
        if (p <= 0 || (t.list[p] as Operator).name != "Do") throw UnsupportedEditException("not an image operator")
        val name = t.list[p - 1] as? COSName ?: throw UnsupportedEditException("image name")
        val img = page.resources?.getXObject(name) as? PDImageXObject ?: throw UnsupportedEditException("not a page image")
        return ImageAt(page, t, p, name, rec.ctm, img)
    }

    private fun drawAgain(name: COSName, ctm: FloatArray, dx: Float = 0f, dy: Float = 0f): List<Any> {
        val r = ArrayList<Any>()
        r.add(Operator.getOperator("q"))
        if (dx != 0f || dy != 0f) { listOf(1f, 0f, 0f, 1f, dx, dy).forEach { r.add(COSFloat(it)) }; r.add(Operator.getOperator("cm")) }
        ctm.forEach { r.add(COSFloat(it)) }
        r.add(Operator.getOperator("cm")); r.add(name); r.add(Operator.getOperator("Do")); r.add(Operator.getOperator("Q"))
        return r
    }

    /** The picture itself, at its own resolution (for "Save as PNG"). */
    fun imageBitmap(src: File, pageIndex: Int, opIndex: Int, password: String? = null): Bitmap =
        withDoc(src, password) { d -> imageAt(d, pageIndex, opIndex).img.let { Pictures156.bitmap(it) ?: it.image } }

    /** Moves an image above everything ([front]) or below everything on its page. */
    fun arrangeImage(src: File, out: File, pageIndex: Int, opIndex: Int, front: Boolean, password: String? = null) =
        withDoc(src, password) { d ->
            val a = imageAt(d, pageIndex, opIndex)
            val list = ArrayList<Any>(a.t.list)
            list.removeAt(a.p); list.removeAt(a.p - 1)
            val wrapped = ArrayList<Any>()
            if (!front) wrapped.addAll(drawAgain(a.name, a.ctm))
            wrapped.add(Operator.getOperator("q")); wrapped.addAll(list); wrapped.add(Operator.getOperator("Q"))
            if (front) wrapped.addAll(drawAgain(a.name, a.ctm))
            writeTokens(d, a.page, wrapped)
            saveVerified(d, out)
        }

    /** A second copy of the image, shifted a little right and down, drawn on top. */
    fun duplicateImage(src: File, out: File, pageIndex: Int, opIndex: Int, password: String? = null) =
        withDoc(src, password) { d ->
            val a = imageAt(d, pageIndex, opIndex)
            val g = geom(a.page)
            // 14 pt to the right and down on screen, whatever the page rotation
            val o = g.toUser(0f, 0f); val m = g.toUser(14f, 14f)
            val list = ArrayList<Any>()
            list.add(Operator.getOperator("q")); list.addAll(a.t.list); list.add(Operator.getOperator("Q"))
            list.addAll(drawAgain(a.name, a.ctm, m[0] - o[0], m[1] - o[1]))
            writeTokens(d, a.page, list)
            saveVerified(d, out)
        }

    /**
     * beta.26 (redesign 1.6 image bar): crops a picture of the PDF. [l], [t], [r], [b] are the parts cut away from
     * each side as fractions of the picture (top-left origin). The cropped picture gets its own name and is drawn
     * on the same place of the same page, in the same order, so only the kept part stays where it was.
     */
    fun cropImage(src: File, out: File, pageIndex: Int, opIndex: Int, l: Float, t: Float, r: Float, b: Float,
                  password: String? = null) =
        withDoc(src, password) { d ->
            val a = imageAt(d, pageIndex, opIndex)
            val full = Pictures156.bitmap(a.img) ?: a.img.image
            val w0 = full.width; val h0 = full.height
            val x0 = (l * w0).toInt().coerceIn(0, w0 - 1); val y0 = (t * h0).toInt().coerceIn(0, h0 - 1)
            val x1 = ((1f - r) * w0).toInt().coerceIn(x0 + 1, w0); val y1 = ((1f - b) * h0).toInt().coerceIn(y0 + 1, h0)
            if (x0 == 0 && y0 == 0 && x1 == w0 && y1 == h0) throw UnsupportedEditException("nothing to crop")
            val part = Bitmap.createBitmap(full, x0, y0, x1 - x0, y1 - y0)
            val fresh = imageFor(d, part)
            if (part !== full) part.recycle()
            val newName = a.page.resources.add(fresh)
            // image space: (0,0) bottom-left, (1,1) top-right of the picture
            val u0 = x0.toFloat() / w0; val u1 = x1.toFloat() / w0
            val v0 = 1f - y1.toFloat() / h0; val v1 = 1f - y0.toFloat() / h0
            val repl = ArrayList<Any>()
            repl += Operator.getOperator("q")
            listOf(u1 - u0, 0f, 0f, v1 - v0, u0, v0).forEach { repl += COSFloat(it) }
            repl += Operator.getOperator("cm")
            repl += newName
            repl += Operator.getOperator("Do")
            repl += Operator.getOperator("Q")
            a.t.list.removeAt(a.p); a.t.list.removeAt(a.p - 1)
            a.t.list.addAll(a.p - 1, repl)
            writeTokens(d, a.page, a.t.list)
            saveVerified(d, out)
        }

    /**
     * Makes the white / near-white background of a picture transparent (logos, stamps, signatures on paper).
     * The new picture gets its own name, so other uses of the old one stay unchanged.
     */
    fun removeImageBackground(src: File, out: File, pageIndex: Int, opIndex: Int, password: String? = null): Int =
        withDoc(src, password) { d ->
            val a = imageAt(d, pageIndex, opIndex)
            val bmp = (Pictures156.bitmap(a.img) ?: a.img.image).copy(Bitmap.Config.ARGB_8888, true)
            val w = bmp.width; val h = bmp.height
            val px = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
            var cleared = 0
            for (i in px.indices) {
                val c = px[i]
                val r = (c shr 16) and 255; val gg = (c shr 8) and 255; val b = c and 255
                val lo = minOf(r, gg, b); val hi = maxOf(r, gg, b)
                // light and nearly neutral = paper; a soft ramp keeps anti-aliased edges smooth
                if (hi - lo < 40 && lo >= 200) {
                    val alpha = if (lo >= 235) 0 else ((235 - lo) * 255 / 35)
                    px[i] = (alpha shl 24) or (c and 0xFFFFFF); cleared++
                }
            }
            if (cleared == 0) throw UnsupportedEditException("no light background")
            bmp.setPixels(px, 0, w, 0, 0, w, h)
            val fresh = LosslessFactory.createFromImage(d, bmp)
            bmp.recycle()
            val newName = a.page.resources.add(fresh)
            a.t.list[a.p - 1] = newName
            writeTokens(d, a.page, a.t.list)
            saveVerified(d, out)
            cleared * 100 / (w * h)
        }

    // ---------------------------------------------------------------- overlays -> real PDF content

    private fun setFill(cs: PDPageContentStream, argb: Int) {
        cs.setNonStrokingColor(((argb shr 16) and 255) / 255f, ((argb shr 8) and 255) / 255f, (argb and 255) / 255f)
    }

    /** Applies the colour's alpha (marker pens, translucent shapes) as a graphics state. */
    private fun alpha(cs: PDPageContentStream, argb: Int) {
        val a = (argb ushr 24) and 255
        if (a in 1..254) cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply { strokingAlphaConstant = a / 255f; nonStrokingAlphaConstant = a / 255f })
    }

    private fun setStroke(cs: PDPageContentStream, argb: Int) {
        cs.setStrokingColor(((argb shr 16) and 255) / 255f, ((argb shr 8) and 255) / 255f, (argb and 255) / 255f)
    }

    /** Corners of an overlay (display space): bottom-left, bottom-right, top-left in the object's own frame. */
    private fun frame(o: Overlay, g: PageGeom): FloatArray {
        val rad = Math.toRadians(o.rotation.toDouble())
        val cs = cos(rad).toFloat(); val sn = sin(rad).toFloat()
        fun rot(x: Float, y: Float) = floatArrayOf(o.cx + x * cs - y * sn, o.cy + x * sn + y * cs)
        val bl = rot(-o.w / 2, o.h / 2); val br = rot(o.w / 2, o.h / 2); val tl = rot(-o.w / 2, -o.h / 2)
        val ubl = g.toUser(bl[0], bl[1]); val ubr = g.toUser(br[0], br[1]); val utl = g.toUser(tl[0], tl[1])
        // image-unit-square matrix: (0,0)->bl, (1,0)->br, (0,1)->tl
        return floatArrayOf(ubr[0] - ubl[0], ubr[1] - ubl[1], utl[0] - ubl[0], utl[1] - ubl[1], ubl[0], ubl[1])
    }

    private fun unitFrame(o: Overlay, g: PageGeom): FloatArray {
        val f = frame(o, g)
        return floatArrayOf(f[0] / o.w, f[1] / o.w, f[2] / o.h, f[3] / o.h, f[4], f[5])
    }

    private fun imageFor(doc: PDDocument, bmp: Bitmap): PDImageXObject =
        if (bmp.hasAlpha()) LosslessFactory.createFromImage(doc, bmp) else JPEGFactory.createFromImage(doc, bmp, 0.92f)

    private fun bboxUser(o: Overlay, g: PageGeom): PDRectangle {
        val f = frame(o, g)
        val xs = floatArrayOf(f[4], f[4] + f[0], f[4] + f[2], f[4] + f[0] + f[2])
        val ys = floatArrayOf(f[5], f[5] + f[1], f[5] + f[3], f[5] + f[1] + f[3])
        return PDRectangle(xs.min(), ys.min(), xs.max() - xs.min(), ys.max() - ys.min())
    }

    /**
     * Writes all overlays into [out]. Signatures/images are image XObjects with soft-mask alpha (no white box).
     * If [stampSignatures] is true, signatures become standard rubber-stamp annotations (movable in other PDF apps).
     */

    // ---------------------------------------------------------------- 1.4.2: objects stay editable after Save

    private val SIGNUM_OBJ: COSName = COSName.getPDFName("SignumObj")
    private val SIGNUM_OBJECTS: COSName = COSName.getPDFName("SignumObjects")

    /** the page remembers its Signum objects: description (JSON) + the picture, for the next open in Signum */
    private fun storeObjects(page: com.tom_roush.pdfbox.pdmodel.PDPage, list: List<Overlay>,
                             images: Map<String, com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject>) {
        val arr = com.tom_roush.pdfbox.cos.COSArray()
        list.forEach { o ->
            val e = com.tom_roush.pdfbox.cos.COSDictionary()
            e.setString(COSName.getPDFName("J"), o.toJson().toString())
            images[o.id]?.let { e.setItem(COSName.getPDFName("Img"), it.cosObject) }
            arr.add(e)
        }
        page.cosObject.setItem(SIGNUM_OBJECTS, arr)
    }

    /**
     * 1.4.2 (owner 16.12.2026: "everything I add must always stay editable"): takes Signum's own objects out of the
     * page again — only when the drawn part is still exactly where Signum put it (marked block with the same id) —
     * and returns them as live objects. Anything that does not match stays normal page content. Never on signed PDFs.
     */
    /** is there anything in it that Signum added and can make movable again? */
    fun hasSignumObjects(d: PDDocument): Boolean = d.pages.any { it.cosObject.getDictionaryObject(SIGNUM_OBJECTS) != null }

    fun liftSignumObjects(src: File, out: File, imageDir: File, signatureKnown: (String) -> Boolean): List<Overlay> = withDoc(src) { liftSignumObjects(it, out, imageDir, signatureKnown) }

    fun liftSignumObjects(d: PDDocument, out: File, imageDir: File, signatureKnown: (String) -> Boolean): List<Overlay> {
        val found = ArrayList<Overlay>()
        if (d.documentCatalog.acroForm?.fieldTree?.any { it is PDSignatureField && it.cosObject.getDictionaryObject(COSName.V) != null } == true) return found
        var changed = false
        d.pages.forEachIndexed { pi, page ->
            val arr = page.cosObject.getDictionaryObject(SIGNUM_OBJECTS) as? com.tom_roush.pdfbox.cos.COSArray ?: return@forEachIndexed
            val stored = (0 until arr.size()).mapNotNull { i ->
                val e = arr.getObject(i) as? com.tom_roush.pdfbox.cos.COSDictionary ?: return@mapNotNull null
                val o = runCatching { Overlay.fromJson(org.json.JSONObject(e.getString(COSName.getPDFName("J")))) }.getOrNull() ?: return@mapNotNull null
                o.copy(page = pi) to e
            }.associateBy { it.first.id }
            page.cosObject.removeItem(SIGNUM_OBJECTS); changed = true
            if (stored.isEmpty()) return@forEachIndexed
            val parser = com.tom_roush.pdfbox.pdfparser.PDFStreamParser(page)
            parser.parse()
            val tokens = parser.tokens
            val kept = ArrayList<Any>(tokens.size)
            val lifted = HashSet<String>()
            var skip = 0
            for (t in tokens) {
                if (skip > 0) {
                    if (t is com.tom_roush.pdfbox.contentstream.operator.Operator) {
                        when (t.name) { "BDC", "BMC" -> skip++; "EMC" -> skip-- }
                    }
                    continue
                }
                if (t is com.tom_roush.pdfbox.contentstream.operator.Operator && t.name == "BDC" && kept.size >= 2) {
                    val tag = kept[kept.size - 2]; val props = kept[kept.size - 1]
                    // 1.4.6 item 2: PDFBox writes the property list as a named resource (/SignumObj /Prop0 BDC), not inline —
                    // the id has to be looked up in the page's /Properties, or no object was ever found again
                    val dict = (props as? com.tom_roush.pdfbox.cos.COSDictionary)
                        ?: (props as? COSName)?.let { n -> runCatching { page.resources?.getProperties(n)?.cosObject }.getOrNull() }
                    val id = dict?.getString(COSName.getPDFName("Id"))
                    if (tag == SIGNUM_OBJ && id != null && id in stored) {
                        kept.removeAt(kept.size - 1); kept.removeAt(kept.size - 1)
                        lifted += id; skip = 1
                        continue
                    }
                }
                kept += t
            }
            if (skip > 0 || lifted.isEmpty()) return@forEachIndexed          // something unexpected: leave the page as it is
            val ns = com.tom_roush.pdfbox.pdmodel.common.PDStream(d)
            ns.createOutputStream(COSName.FLATE_DECODE).use { os -> com.tom_roush.pdfbox.pdfwriter.ContentStreamWriter(os).writeTokens(kept) }
            page.setContents(ns)
            // signature stamps written by Signum (annotations) go back to live signatures too
            val annots = page.annotations
            val keepAnnots = annots.filterNot { an ->
                val nm = an.annotationName ?: return@filterNot false
                nm.startsWith("signum-sig-") && nm.removePrefix("signum-sig-") in lifted
            }
            if (keepAnnots.size != annots.size) page.annotations = keepAnnots
            for (id in lifted) {
                val (o, e) = stored[id] ?: continue
                val img = (e.getDictionaryObject(COSName.getPDFName("Img")) as? com.tom_roush.pdfbox.cos.COSStream)?.let { st ->
                    runCatching { com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject(com.tom_roush.pdfbox.pdmodel.common.PDStream(st), null).image }.getOrNull()
                }
                fun savedImage(): String? = img?.let { b ->
                    imageDir.mkdirs()
                    val f = File(imageDir, "lifted_${o.id}.png")
                    f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; f.absolutePath
                }
                found += when (o.kind) {
                    OverlayKind.IMAGE -> if (File(o.ref).isFile) o else savedImage()?.let { o.copy(ref = it) } ?: continue
                    OverlayKind.SIGNATURE -> if (signatureKnown(o.ref)) o else savedImage()?.let { o.copy(kind = OverlayKind.IMAGE, ref = it) } ?: continue
                    else -> o
                }
            }
        }
        if (changed) d.save(out)
        return found
    }

    fun export(
        src: File, out: File, overlays: List<Overlay>, bitmapFor: (Overlay) -> Bitmap?,
        stampSignatures: Boolean, password: String? = null, encryptWith: String? = null,
        /** 1.4.2: also store each object in the page (hidden) so Signum can make it editable again on the next open */
        keepEditable: Boolean = false,
    ) = withDoc(src, password) { d ->
        if (d.isEncrypted) d.isAllSecurityToBeRemoved = true
        val fonts = HashMap<String, PDType0Font>()
        val keptImages = HashMap<String, com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject>()
        overlays.groupBy { it.page }.forEach { (pi, list) ->
            require(pi in 0 until d.numberOfPages) { "Invalid overlay page" }
            val page = d.getPage(pi)
            val g = geom(page)
            PDPageContentStream(d, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                for (o in list) {
                    val editable = keepEditable && o.kind != OverlayKind.REDACT
                    if (editable) cs.beginMarkedContent(SIGNUM_OBJ, com.tom_roush.pdfbox.pdmodel.documentinterchange.markedcontent.PDPropertyList.create(
                        com.tom_roush.pdfbox.cos.COSDictionary().apply { setString(COSName.getPDFName("Id"), o.id) }))
                    when (o.kind) {
                        OverlayKind.IMAGE, OverlayKind.SIGNATURE -> {
                            val bmp = bitmapFor(o) ?: throw java.io.IOException("Required document image unavailable")
                            val img = imageFor(d, bmp)
                            if (keepEditable) keptImages[o.id] = img
                            val m = frame(o, g)
                            if (o.kind == OverlayKind.SIGNATURE && stampSignatures) {
                                val stamp = PDAnnotationRubberStamp()
                                val rect = bboxUser(o, g)
                                stamp.rectangle = rect
                                stamp.annotationName = "signum-sig-" + o.id
                                stamp.isPrinted = true
                                val ap = PDAppearanceStream(d)
                                ap.bBox = rect
                                ap.resources = com.tom_roush.pdfbox.pdmodel.PDResources()
                                PDPageContentStream(d, ap).use { acs ->
                                    acs.saveGraphicsState()
                                    acs.transform(Matrix(m[0], m[1], m[2], m[3], m[4], m[5]))
                                    acs.drawImage(img, 0f, 0f, 1f, 1f)
                                    acs.restoreGraphicsState()
                                }
                                stamp.appearance = PDAppearanceDictionary().apply { setNormalAppearance(ap) }
                                val annots = page.annotations
                                annots.add(stamp)
                                page.annotations = annots
                            } else {
                                cs.saveGraphicsState()
                                // picture opacity (1.2.2) is kept in the alpha of the object's colour
                                if (o.kind == OverlayKind.IMAGE) alpha(cs, o.color)
                                cs.transform(Matrix(m[0], m[1], m[2], m[3], m[4], m[5]))
                                cs.drawImage(img, 0f, 0f, 1f, 1f)
                                cs.restoreGraphicsState()
                            }
                        }
                        OverlayKind.TEXT -> {
                            val face = DocumentFonts.family(o.fontFamilyId).path(o.bold, o.italic)
                            val font = fonts.getOrPut(face) { app.assets.open(face).use { PDType0Font.load(d, it) } }
                            val u = unitFrame(o, g)
                            val lines = o.text.split('\n')
                            if (o.highlight != 0) {
                                // marker behind the text (Uredi v2): a filled box in the marker colour, drawn first
                                cs.saveGraphicsState()
                                alpha(cs, o.highlight)
                                cs.transform(Matrix(u[0], u[1], u[2], u[3], u[4], u[5]))
                                setFill(cs, o.highlight)
                                cs.addRect(0f, 0f, o.w, o.h); cs.fill()
                                cs.restoreGraphicsState()
                            }
                            // 1.6.1: how strong a text is (its transparency)
                            cs.saveGraphicsState(); alpha(cs, o.color)
                            cs.beginText()
                            cs.setFont(font, o.fontSize)
                            setFill(cs, o.color)
                            lines.forEachIndexed { i, line ->
                                val down = o.h - (o.fontSize * 1.0f + i * o.fontSize * 1.25f) // from bottom-left upwards
                                val shown = TextShaping.visual(line)
                                val lw = runCatching { font.getStringWidth(shown) / 1000f * o.fontSize }.getOrDefault(0f)
                                val last = i == lines.lastIndex || lines[i + 1].isBlank()
                                // right-to-left paragraphs (Arabic) start at the right edge of the box
                                if (TextShaping.isRtlParagraph(line)) {
                                    val across = (o.w - 2f - lw).coerceAtLeast(2f)
                                    cs.setTextMatrix(Matrix(u[0], u[1], u[2], u[3], u[4] + u[2] * down + u[0] * across, u[5] + u[3] * down + u[1] * across))
                                    cs.showText(shown)
                                } else if (o.align == TextLayout145.JUSTIFY && !last && line.trim().contains(' ')) {
                                    // 1.4.5 item 36: justified — word by word with the extra space spread over the gaps
                                    val gap = TextLayout145.justifyGap(line, lw, o.w, false)
                                    var across = 2f
                                    line.split(' ').forEach { word ->
                                        cs.setTextMatrix(Matrix(u[0], u[1], u[2], u[3], u[4] + u[2] * down + u[0] * across, u[5] + u[3] * down + u[1] * across))
                                        cs.showText(TextShaping.visual(word))
                                        across += runCatching { font.getStringWidth("$word ") / 1000f * o.fontSize }.getOrDefault(0f) + gap
                                    }
                                } else {
                                    val across = TextLayout145.lineX(o.align, lw, o.w)
                                    cs.setTextMatrix(Matrix(u[0], u[1], u[2], u[3], u[4] + u[2] * down + u[0] * across, u[5] + u[3] * down + u[1] * across))
                                    cs.showText(shown)
                                }
                            }
                            cs.endText()
                            if (o.underline) {
                                // underline (1.2.2): a real drawn line under each text line, same colour
                                cs.saveGraphicsState()
                                cs.transform(Matrix(u[0], u[1], u[2], u[3], u[4], u[5]))
                                setStroke(cs, o.color)
                                cs.setLineWidth((o.fontSize * 0.06f).coerceAtLeast(0.5f))
                                lines.forEachIndexed { i, line ->
                                    val down = o.h - (o.fontSize * 1.0f + i * o.fontSize * 1.25f) - o.fontSize * 0.12f
                                    val lineWidth = runCatching { font.getStringWidth(line) / 1000f * o.fontSize }.getOrDefault(0f)
                                    if (lineWidth > 0f) { val x = TextLayout145.lineX(o.align, lineWidth, o.w); cs.moveTo(x, down); cs.lineTo(x + lineWidth, down) }
                                }
                                cs.stroke()
                                cs.restoreGraphicsState()
                            }
                            if (o.strike) {
                                cs.saveGraphicsState()
                                cs.transform(Matrix(u[0], u[1], u[2], u[3], u[4], u[5]))
                                setStroke(cs, o.color)
                                cs.setLineWidth((o.fontSize * 0.06f).coerceAtLeast(0.5f))
                                lines.forEachIndexed { i, line ->
                                    val mid = o.h - (o.fontSize * 1.0f + i * o.fontSize * 1.25f) + o.fontSize * 0.3f
                                    val lineWidth = runCatching { font.getStringWidth(line) / 1000f * o.fontSize }.getOrDefault(0f)
                                    if (lineWidth > 0f) { val x = TextLayout145.lineX(o.align, lineWidth, o.w); cs.moveTo(x, mid); cs.lineTo(x + lineWidth, mid) }
                                }
                                cs.stroke()
                                cs.restoreGraphicsState()
                            }
                            cs.restoreGraphicsState()
                        }
                        OverlayKind.RECT, OverlayKind.ELLIPSE, OverlayKind.LINE, OverlayKind.ARROW, OverlayKind.TRIANGLE -> {
                            val u = unitFrame(o, g)
                            cs.saveGraphicsState()
                            alpha(cs, o.color)
                            cs.transform(Matrix(u[0], u[1], u[2], u[3], u[4], u[5]))
                            setStroke(cs, o.color)
                            cs.setLineWidth(o.strokeWidth)
                            cs.setLineCapStyle(1); cs.setLineJoinStyle(1)
                            when (o.kind) {
                                OverlayKind.RECT -> if (o.rounded) roundedRect(cs, o.w, o.h) else cs.addRect(0f, 0f, o.w, o.h)
                                OverlayKind.ELLIPSE -> ellipse(cs, o.w, o.h)
                                OverlayKind.TRIANGLE -> { cs.moveTo(0f, 0f); cs.lineTo(o.w, 0f); cs.lineTo(o.w / 2, o.h); cs.closePath() }
                                OverlayKind.ARROW -> {
                                    val head = (o.strokeWidth * 4f + 6f).coerceAtMost(o.w * 0.45f)
                                    cs.moveTo(0f, o.h / 2); cs.lineTo(o.w, o.h / 2)
                                    cs.moveTo(o.w - head, o.h / 2 + head * 0.6f); cs.lineTo(o.w, o.h / 2); cs.lineTo(o.w - head, o.h / 2 - head * 0.6f)
                                }
                                else -> { cs.moveTo(0f, o.h / 2); cs.lineTo(o.w, o.h / 2) }
                            }
                            if (o.filled && (o.kind == OverlayKind.RECT || o.kind == OverlayKind.ELLIPSE)) {
                                setFill(cs, o.color)
                                cs.fill()
                            } else cs.stroke()
                            cs.restoreGraphicsState()
                        }
                        OverlayKind.REDACT -> Unit // marks are applied only by Redactor
                        OverlayKind.WHITEOUT -> {
                            // Paint a visual cover using the chosen paper colour.
                            val u = unitFrame(o, g)
                            cs.saveGraphicsState()
                            cs.transform(Matrix(u[0], u[1], u[2], u[3], u[4], u[5]))
                            setFill(cs, o.color)
                            cs.addRect(0f, 0f, o.w, o.h); cs.fill()
                            cs.restoreGraphicsState()
                        }
                        OverlayKind.INK -> {
                            if (o.points.size < 4) continue
                            val pts = o.inkPoints(withRotation = true)
                            cs.saveGraphicsState()
                            alpha(cs, o.color)
                            setStroke(cs, o.color)
                            cs.setLineWidth(o.strokeWidth)
                            cs.setLineCapStyle(1); cs.setLineJoinStyle(1)
                            val p0 = g.toUser(pts[0], pts[1])
                            cs.moveTo(p0[0], p0[1])
                            var i = 2
                            while (i + 1 < pts.size) {
                                val p = g.toUser(pts[i], pts[i + 1]); cs.lineTo(p[0], p[1]); i += 2
                            }
                            cs.stroke()
                            cs.restoreGraphicsState()
                        }
                    }
                    if (editable) cs.endMarkedContent()
                }
            }
            if (keepEditable) storeObjects(page, list.filter { it.kind != OverlayKind.REDACT }, keptImages)
        }
        if (encryptWith != null) protect(d, encryptWith, encryptWith)
        saveVerified(d, out, password = encryptWith)
    }

    private fun roundedRect(cs: PDPageContentStream, w: Float, h: Float) {
        val r = minOf(w, h) * 0.18f
        val k = r * 0.5522848f
        cs.moveTo(r, 0f)
        cs.lineTo(w - r, 0f)
        cs.curveTo(w - r + k, 0f, w, r - k, w, r)
        cs.lineTo(w, h - r)
        cs.curveTo(w, h - r + k, w - r + k, h, w - r, h)
        cs.lineTo(r, h)
        cs.curveTo(r - k, h, 0f, h - r + k, 0f, h - r)
        cs.lineTo(0f, r)
        cs.curveTo(0f, r - k, r - k, 0f, r, 0f)
        cs.closePath()
    }

    private fun ellipse(cs: PDPageContentStream, w: Float, h: Float) {
        val k = 0.5523f; val rx = w / 2; val ry = h / 2; val cx = rx; val cy = ry
        cs.moveTo(cx + rx, cy)
        cs.curveTo(cx + rx, cy + k * ry, cx + k * rx, cy + ry, cx, cy + ry)
        cs.curveTo(cx - k * rx, cy + ry, cx - rx, cy + k * ry, cx - rx, cy)
        cs.curveTo(cx - rx, cy - k * ry, cx - k * rx, cy - ry, cx, cy - ry)
        cs.curveTo(cx + k * rx, cy - ry, cx + rx, cy - k * ry, cx + rx, cy)
        cs.closePath()
    }

    fun protect(d: PDDocument, userPw: String, ownerPw: String, allowPrint: Boolean = true, allowCopy: Boolean = true, allowModify: Boolean = true) {
        val ap = AccessPermission()
        ap.setCanPrint(allowPrint); ap.setCanExtractContent(allowCopy); ap.setCanModify(allowModify)
        val pol = StandardProtectionPolicy(ownerPw, userPw, ap)
        pol.encryptionKeyLength = 256
        d.protect(pol)
    }

    fun decodeBitmapFile(path: String, maxSide: Int = 2400): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o)
        var s = 1
        while (max(o.outWidth, o.outHeight) / s > maxSide) s *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = s })
    }

    @Suppress("unused")
    private fun cos0(b: COSBase?) = b
}
