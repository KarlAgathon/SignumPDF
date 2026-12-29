package io.github.karlagathon.signumpdf.pdf

import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSObject
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.util.Calendar
import java.util.IdentityHashMap

/** Page numbers / header / footer, bookmarks, sanitizer and "repeat last month" date shifting. */
object PdfExtra {

    // ------------------------------------------------------------------ page numbers, header, footer

    /** 0 "1", 1 "1 / 9", 2 "Seite 1 von 9" (localised word), 3 "- 1 -" */
    fun pageLabel(format: Int, n: Int, total: Int, pageWord: String = "Page", ofWord: String = "of"): String = when (format) {
        1 -> "$n / $total"
        2 -> "$pageWord $n $ofWord $total"
        3 -> "- $n -"
        else -> "$n"
    }

    /**
     * Draws text into each page's content (as the user sees the page, rotation respected).
     * [position]: 0 top-left, 1 top-centre, 2 top-right, 3 bottom-left, 4 bottom-centre, 5 bottom-right.
     */
    fun addPageNumbers(
        src: File, out: File, format: Int, position: Int, startAt: Int = 1, skipFirst: Boolean = false,
        header: String = "", footer: String = "", fontSize: Float = 10f, pageWord: String = "Page", ofWord: String = "of",
        password: String? = null,
        /** 1.4.0: only these pages (0-based) get the number, header and footer; null = all */
        only: ((Int) -> Boolean)? = null,
    ): Int = PdfEngine.withDoc(src, password) { d ->
        val font = PdfEngine.loadFont(d)
        val total = d.numberOfPages - (if (skipFirst) 1 else 0) + startAt - 1
        var drawn = 0
        d.pages.forEachIndexed { i, page ->
            if (only != null && !only(i)) return@forEachIndexed
            val g = PdfEngine.geom(page)
            val margin = 24f
            fun put(text: String, pos: Int) {
                if (text.isBlank()) return
                val t = safe(font, text)
                val tw = font.getStringWidth(t) / 1000f * fontSize
                val x = when (pos % 3) { 0 -> margin; 1 -> (g.width - tw) / 2; else -> g.width - margin - tw }
                val yBase = if (pos < 3) margin + fontSize else g.height - margin   // display space, baseline
                val o = g.toUser(x, yBase)
                val ux = g.toUser(x + 1, yBase); val vy = g.toUser(x, yBase - 1)
                val u = floatArrayOf(ux[0] - o[0], ux[1] - o[1]); val v = floatArrayOf(vy[0] - o[0], vy[1] - o[1])
                PDPageContentStream(d, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.saveGraphicsState()
                    cs.setNonStrokingColor(0.15f, 0.15f, 0.15f)
                    cs.beginText(); cs.setFont(font, fontSize)
                    cs.setTextMatrix(Matrix(u[0], u[1], v[0], v[1], o[0], o[1]))
                    cs.showText(TextShaping.visual(t)); cs.endText()
                    cs.restoreGraphicsState()
                }
            }
            if (header.isNotBlank()) put(header, 1)
            if (footer.isNotBlank()) put(footer, if (position == 4) 3 else 4)
            if (!(skipFirst && i == 0)) {
                val n = i + startAt - (if (skipFirst) 1 else 0)
                put(pageLabel(format, n, total, pageWord, ofWord), position); drawn++
            }
        }
        PdfEngine.saveVerified(d, out)
        drawn
    }

    private fun safe(font: PDFont, s: String) = buildString { s.forEach { ch -> append(if (runCatching { font.encode(ch.toString()) }.isSuccess) ch else '?') } }

    // ------------------------------------------------------------------ bookmarks

    // 1.8.5 (owner 29.12.2026: "bookmarks must be in the PDF, seen on the laptop"): the user's own marks are ordinary bookmarks of the PDF,
    // with a sign of Signum on them so that they are not taken for chapters
    private val MARK185 = COSName.getPDFName("SignumMark")
    internal fun isMark(item: PDOutlineItem): Boolean = item.cosObject.containsKey(MARK185)

    /** the marked pages, from 0, in the order of the pages */
    fun marks(src: File, password: String? = null): List<Int> = PdfEngine.withDoc(src, password) { marks(it) }

    /** the same out of a document that is open already */
    fun marks(d: com.tom_roush.pdfbox.pdmodel.PDDocument): List<Int> {
        val top = d.documentCatalog.documentOutline ?: return emptyList()
        return generateSequence(top.firstChild) { it.nextSibling }.take(20_000).filter(::isMark).flatMap { m -> sequenceOf(m) + generateSequence(m.firstChild) { it.nextSibling }.take(20_000) }
            .mapNotNull { o -> runCatching { o.findDestinationPage(d)?.let { d.pages.indexOf(it) } }.getOrNull() }.filter { it >= 0 }.distinct().sorted().toList()
    }

    /** exactly [pages] are marked afterwards; chapters stay as they are. With chapters the marks stand together under [group], at the end. */
    fun writeMarks(src: File, out: File, pages: List<Int>, group: String, title: (Int) -> String) = PdfEngine.withDoc(src, null) { d ->
        val old = d.documentCatalog.documentOutline; val top = old?.let { o -> generateSequence(o.firstChild) { it.nextSibling }.take(20_000).toList() }.orEmpty(); val keep = top.filterNot(::isMark)
        val wanted = pages.filter { it in 0 until d.numberOfPages }.distinct().sorted()
        val outline = if (old != null && keep.size == top.size) old else PDDocumentOutline().also { fresh -> keep.forEach { k -> listOf(COSName.PREV, COSName.NEXT, COSName.PARENT).forEach { n -> k.cosObject.removeItem(n) }; fresh.addLast(k) } }
        fun item(name: String) = PDOutlineItem().apply { this.title = name.take(200); cosObject.setBoolean(MARK185, true) }
        val made = wanted.map { p -> item(title(p + 1)).apply { destination = com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitWidthDestination().apply { page = d.getPage(p) } } }
        if (made.isNotEmpty()) { if (keep.isEmpty()) made.forEach { outline.addLast(it) } else { val parent = item(group).apply { destination = com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitWidthDestination().apply { page = d.getPage(wanted.first()) } }; made.forEach { parent.addLast(it) }; outline.addLast(parent) } }
        d.documentCatalog.documentOutline = if (keep.isEmpty() && made.isEmpty()) null else outline
        if (made.isNotEmpty()) outline.openNode()
        PdfEngine.saveVerified(d, out)
    }

    fun addBookmark(src: File, out: File, pageIndex: Int, title: String, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val outline = d.documentCatalog.documentOutline ?: PDDocumentOutline().also { d.documentCatalog.documentOutline = it }
        val item = PDOutlineItem().apply { this.title = title.take(200); destination = com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitWidthDestination().apply { page = d.getPage(pageIndex); top = PdfEngine.geom(d.getPage(pageIndex)).ury.toInt() } }
        // keep page order in the outline
        val after = generateSequence(outline.firstChild) { it.nextSibling }.lastOrNull { o ->
            val p = runCatching { o.findDestinationPage(d) }.getOrNull()
            p != null && d.pages.indexOf(p) <= pageIndex
        }
        if (after == null) { val first = outline.firstChild; if (first == null) outline.addLast(item) else first.insertSiblingBefore(item) }
        else after.insertSiblingAfter(item)
        outline.openNode()
        PdfEngine.saveVerified(d, out)
    }

    fun removeBookmark(src: File, out: File, index: Int, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val outline = d.documentCatalog.documentOutline ?: return@withDoc
        val items = generateSequence(outline.firstChild) { it.nextSibling }.toList()
        items.getOrNull(index)?.let { outline.cosObject.let { _ ->
            // unlink by rebuilding the sibling chain
            val keep = items.filterIndexed { i, _ -> i != index }
            val fresh = PDDocumentOutline()
            keep.forEach { k -> k.cosObject.removeItem(COSName.PREV); k.cosObject.removeItem(COSName.NEXT); k.cosObject.removeItem(COSName.PARENT); fresh.addLast(k) }
            d.documentCatalog.documentOutline = if (keep.isEmpty()) null else fresh
        } }
        PdfEngine.saveVerified(d, out)
    }

    // ------------------------------------------------------------------ sanitizer

    data class SanitizeReport(
        val metadata: Boolean, val javascript: Int, val attachments: Int, val actions: Int,
        val thumbnails: Int, val privateData: Int, val hiddenLayers: Int,
    ) {
        val total get() = (if (metadata) 1 else 0) + javascript + attachments + actions + thumbnails + privateData + hiddenLayers
    }

    private val JS = COSName.getPDFName("JS"); private val JAVASCRIPT = COSName.getPDFName("JavaScript")
    private val EMBEDDED = COSName.getPDFName("EmbeddedFiles"); private val PIECE = COSName.getPDFName("PieceInfo")
    private val THUMB = COSName.getPDFName("Thumb"); private val OCPROPS = COSName.getPDFName("OCProperties")
    private val OPEN_ACTION = COSName.getPDFName("OpenAction"); private val AA = COSName.getPDFName("AA")
    private val META = COSName.METADATA; private val LAST_MOD = COSName.getPDFName("LastModified")
    private val ACTION_S = setOf("JavaScript", "Launch", "SubmitForm", "ImportData", "Rendition", "Sound", "Movie", "GoToE", "ResetForm")
    private val FILE_ATTACH = COSName.getPDFName("FileAttachment")

    /**
     * Writes a NEW file without hidden data: document info + XMP metadata, JavaScript, auto actions, embedded files
     * and file attachment annotations, page thumbnails, application private data (PieceInfo) and the content of
     * hidden (switched-off) layers. The file is fully rewritten, so old revisions and unreferenced objects are gone.
     */
    fun sanitize(src: File, out: File, password: String? = null): SanitizeReport = PdfEngine.withDoc(src, password) { d ->
        val cat = d.documentCatalog.cosObject
        var meta = false; var js = 0; var att = 0; var act = 0; var th = 0; var piece = 0; var layers = 0
        // info + XMP
        val info = d.documentInformation
        if (info.cosObject.keySet().isNotEmpty()) meta = true
        d.documentInformation = PDDocumentInformation()
        d.document.trailer.removeItem(COSName.INFO)
        if (cat.containsKey(META)) { cat.removeItem(META); meta = true }
        // names tree: JavaScript, EmbeddedFiles
        (cat.getDictionaryObject(COSName.NAMES) as? COSDictionary)?.let { names ->
            if (names.containsKey(JAVASCRIPT)) { names.removeItem(JAVASCRIPT); js++ }
            if (names.containsKey(EMBEDDED)) { names.removeItem(EMBEDDED); att++ }
        }
        if (cat.containsKey(OPEN_ACTION)) {
            val oa = cat.getDictionaryObject(OPEN_ACTION)
            if (oa is COSDictionary) { cat.removeItem(OPEN_ACTION); act++ }   // array form (= go to page) is harmless
        }
        if (cat.containsKey(AA)) { cat.removeItem(AA); act++ }
        if (cat.containsKey(PIECE)) { cat.removeItem(PIECE); piece++ }
        // AcroForm: field actions + XFA
        (cat.getDictionaryObject(COSName.ACRO_FORM) as? COSDictionary)?.let { af ->
            if (af.containsKey(COSName.getPDFName("XFA"))) { af.removeItem(COSName.getPDFName("XFA")); piece++ }
        }
        // hidden layers: content inside /OC of switched-off groups is removed, then layer config dropped
        val off = HashSet<COSBase>()
        (cat.getDictionaryObject(OCPROPS) as? COSDictionary)?.let { oc ->
            ((oc.getDictionaryObject(COSName.D) as? COSDictionary)?.getDictionaryObject(COSName.OFF) as? COSArray)?.forEach { b -> deref(b)?.let { off.add(it) } }
        }
        d.pages.forEachIndexed { pi, page ->
            val pd = page.cosObject
            if (pd.containsKey(THUMB)) { pd.removeItem(THUMB); th++ }
            if (pd.containsKey(PIECE)) { pd.removeItem(PIECE); piece++ }
            if (pd.containsKey(AA)) { pd.removeItem(AA); act++ }
            if (pd.containsKey(META)) { pd.removeItem(META); meta = true }
            pd.removeItem(LAST_MOD)
            // annotations
            val annots = pd.getDictionaryObject(COSName.ANNOTS) as? COSArray
            if (annots != null) {
                val keep = COSArray()
                for (a in annots) {
                    val ad = deref(a) as? COSDictionary ?: continue
                    if (ad.getCOSName(COSName.SUBTYPE) == FILE_ATTACH) { att++; continue }
                    if (ad.containsKey(AA)) { ad.removeItem(AA); act++ }
                    (ad.getDictionaryObject(COSName.A) as? COSDictionary)?.let { a2 ->
                        if (a2.getNameAsString(COSName.S) in ACTION_S) { ad.removeItem(COSName.A); act++ }
                    }
                    keep.add(a)
                }
                pd.setItem(COSName.ANNOTS, keep)
            }
            // per-image XMP
            page.resources?.let { res ->
                for (n in res.xObjectNames) {
                    val x = runCatching { res.getXObject(n) }.getOrNull() ?: continue
                    if (x.cosObject.containsKey(META)) { x.cosObject.removeItem(META); meta = true }
                    if (x.cosObject.containsKey(PIECE)) { x.cosObject.removeItem(PIECE); piece++ }
                }
            }
            if (off.isNotEmpty()) layers += stripHiddenContent(d, pi, off)
        }
        if (cat.containsKey(OCPROPS) && off.isNotEmpty()) cat.removeItem(OCPROPS)
        // field-level JavaScript (calculations, keystroke actions)
        d.documentCatalog.acroForm?.fieldIterator?.forEach { f ->
            if (f.cosObject.containsKey(AA)) { f.cosObject.removeItem(AA); js++ }
        }
        d.document.trailer.removeItem(COSName.getPDFName("ID"))
        PdfEngine.saveVerified(d, out)
        SanitizeReport(meta, js, att, act, th, piece, layers)
    }

    private fun deref(b: COSBase?): COSBase? = if (b is COSObject) b.getObject() else b

    /** removes "/OC /name BDC … EMC" blocks whose optional-content group is switched off */
    private fun stripHiddenContent(d: com.tom_roush.pdfbox.pdmodel.PDDocument, pageIndex: Int, off: Set<COSBase>): Int {
        val page = d.getPage(pageIndex)
        val props = page.resources?.cosObject?.getDictionaryObject(COSName.PROPERTIES) as? COSDictionary ?: return 0
        val hiddenNames = props.keySet().filter { k -> deref(props.getItem(k)) in off }.map { it.name }.toSet()
        if (hiddenNames.isEmpty()) return 0
        val t = PdfEngine.tokens(page)
        val outList = ArrayList<Any>(t.list.size)
        var depth = 0; var skipping = -1; var removed = 0
        val args = ArrayList<Any>()
        for (tok in t.list) {
            if (tok is com.tom_roush.pdfbox.contentstream.operator.Operator) {
                val op = tok.name
                if (skipping < 0 && op == "BDC" && args.size >= 2 && (args[0] as? COSName)?.name == "OC" && (args[1] as? COSName)?.name in hiddenNames) {
                    skipping = depth; depth++; removed++; args.clear(); continue
                }
                if (op == "BDC" || op == "BMC") depth++
                if (op == "EMC") { depth--; if (skipping >= 0 && depth == skipping) { skipping = -1; args.clear(); continue } }
                if (skipping < 0) { outList.addAll(args); outList += tok }
                args.clear()
            } else args += tok
        }
        if (skipping < 0) outList.addAll(args)
        if (removed > 0) PdfEngine.writeTokens(d, page, outList)
        return removed
    }

    // ------------------------------------------------------------------ repeat last month

    private val MONTHS = listOf(
        listOf("januar", "january", "januar", "jan"), listOf("februar", "february", "februar", "feb"),
        listOf("märz", "march", "mart", "mär"), listOf("april", "april", "april", "apr"),
        listOf("mai", "may", "maj", "mai"), listOf("juni", "june", "juni", "jun"),
        listOf("juli", "july", "juli", "jul"), listOf("august", "august", "august", "aug"),
        listOf("september", "september", "septembar", "sep"), listOf("oktober", "october", "oktobar", "okt"),
        listOf("november", "november", "novembar", "nov"), listOf("dezember", "december", "decembar", "dez"),
    )
    private val DMY = Regex("""\b(\d{1,2})([./])(\d{1,2})\2(\d{4}|\d{2})\b""")
    private val ISO = Regex("""\b(\d{4})-(\d{2})-(\d{2})\b""")
    private val MY = Regex("""(?<![\d.])(\d{1,2})[./](\d{4})\b""")
    private val NAME_Y = Regex("""(?i)\b(januar|january|februar|february|märz|maerz|march|mart|april|mai|may|maj|juni|june|juli|july|august|september|septembar|oktober|october|oktobar|november|novembar|dezember|december|decembar)(\s+)(\d{4})\b""")

    private fun monthIndex(name: String): Int { val n = name.lowercase().replace("maerz", "märz"); return MONTHS.indexOfFirst { l -> l.any { it == n } } }

    /**
     * Moves every date in [text] by [months] (also days in dd.mm.yyyy that do not exist in the new month are clamped,
     * e.g. 31.01 → 28.02). Keeps the writing style (zero padding, 2-digit years, separators, month names + case).
     */
    fun shiftDates(text: String, months: Int): String {
        var s = DMY.replace(text) { m ->
            val (d, sep, mo, y) = m.destructured
            val yy = if (y.length == 2) 2000 + y.toInt() else y.toInt()
            if (mo.toInt() !in 1..12 || d.toInt() !in 1..31) return@replace m.value
            val c = Calendar.getInstance().apply { clear(); set(yy, mo.toInt() - 1, 1); add(Calendar.MONTH, months) }
            val day = minOf(d.toInt(), c.getActualMaximum(Calendar.DAY_OF_MONTH))
            val nd = if (d.length == 2) "%02d".format(day) else "$day"
            val nm = if (mo.length == 2) "%02d".format(c.get(Calendar.MONTH) + 1) else "${c.get(Calendar.MONTH) + 1}"
            val ny = if (y.length == 2) "%02d".format(c.get(Calendar.YEAR) % 100) else "${c.get(Calendar.YEAR)}"
            "$nd$sep$nm$sep$ny"
        }
        s = ISO.replace(s) { m ->
            val (y, mo, d) = m.destructured
            if (mo.toInt() !in 1..12) return@replace m.value
            val c = Calendar.getInstance().apply { clear(); set(y.toInt(), mo.toInt() - 1, 1); add(Calendar.MONTH, months) }
            val day = minOf(d.toInt(), c.getActualMaximum(Calendar.DAY_OF_MONTH))
            "%04d-%02d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, day)
        }
        s = NAME_Y.replace(s) { m ->
            val (name, sp, y) = m.destructured
            val idx = monthIndex(name); if (idx < 0) return@replace m.value
            val lang = MONTHS[idx].indexOf(name.lowercase().replace("maerz", "märz")).coerceAtLeast(0).coerceAtMost(2)
            val c = Calendar.getInstance().apply { clear(); set(y.toInt(), idx, 1); add(Calendar.MONTH, months) }
            var nn = MONTHS[c.get(Calendar.MONTH)][lang]
            nn = when { name.all { !it.isLetter() || it.isUpperCase() } -> nn.uppercase(); name[0].isUpperCase() -> nn.replaceFirstChar { it.uppercase() }; else -> nn }
            "$nn$sp${c.get(Calendar.YEAR)}"
        }
        s = MY.replace(s) { m ->
            val (mo, y) = m.destructured
            if (mo.toInt() !in 1..12) return@replace m.value
            val c = Calendar.getInstance().apply { clear(); set(y.toInt(), mo.toInt() - 1, 1); add(Calendar.MONTH, months) }
            val sep = m.value[mo.length]
            val nm = if (mo.length == 2) "%02d".format(c.get(Calendar.MONTH) + 1) else "${c.get(Calendar.MONTH) + 1}"
            "$nm$sep${c.get(Calendar.YEAR)}"
        }
        return s
    }

    /** Copy of a monthly form with all dates moved by [months]; returns how many text pieces were changed. */
    fun repeatMonth(src: File, out: File, months: Int = 1, password: String? = null): Int {
        var cur = src; var changed = 0
        val tmp = ArrayList<File>()
        val pages = PdfEngine.withDoc(src, password) { it.numberOfPages }
        try {
            for (p in 0 until pages) {
                val runs = PdfEngine.scanPage(cur, p).runs
                    .filter { !it.invisible && it.unicodeComplete && shiftDates(it.text, months) != it.text }
                    .sortedByDescending { it.opIndices.maxOrNull() ?: 0 }
                for (r in runs) {
                    val next = File.createTempFile("rmonth", ".pdf", src.parentFile).also { tmp += it }
                    val ok = runCatching { PdfEngine.replaceText(cur, next, p, r.opIndices, shiftDates(r.text, months)) }.isSuccess
                    if (ok) { cur = next; changed++ }
                }
            }
            if (cur == src) src.copyTo(out, true) else cur.copyTo(out, true)
        } finally { tmp.forEach { it.delete() } }
        return changed
    }

    /** identity set of visited objects for walks over shared resources */
    internal fun visited() = java.util.Collections.newSetFromMap(IdentityHashMap<Any, Boolean>())

    @Suppress("unused") private fun streamOf(b: COSBase?) = deref(b) as? COSStream
}
