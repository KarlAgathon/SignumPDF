package io.github.karlagathon.signumpdf.read

import com.tom_roush.pdfbox.contentstream.PDFStreamEngine
import com.tom_roush.pdfbox.contentstream.operator.DrawObject
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.contentstream.operator.state.Concatenate
import com.tom_roush.pdfbox.contentstream.operator.state.Restore
import com.tom_roush.pdfbox.contentstream.operator.state.Save
import com.tom_roush.pdfbox.contentstream.operator.state.SetGraphicsStateParameters
import com.tom_roush.pdfbox.contentstream.operator.state.SetMatrix
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import java.io.File
import java.util.IdentityHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** TOC_ENTRY text is "title\tpage" (dot leaders removed). IMAGE blocks carry [ReadBlock.image]. */
enum class BlockType { HEADING, PARAGRAPH, LIST_ITEM, TOC_ENTRY, NO_TEXT, IMAGE }

/** A styled range of a block's text: [start, end) with the look it has in the PDF. */
data class ReadSpan(val start: Int, val end: Int, val bold: Boolean, val italic: Boolean, val color: Int)

/**
 * One reflowed block. [text] is the plain text (also used for search, read-aloud and Word export);
 * [spans] keep bold/italic/colour from the PDF; [level] is the heading level (1 = biggest);
 * [scale] is the block's font size relative to the body text.
 */
data class ReadBlock(
    val type: BlockType,
    val text: String,
    val page: Int,
    val uncertain: Boolean = false,
    val spans: List<ReadSpan> = emptyList(),
    val level: Int = 0,
    val scale: Float = 1f,
    val y: Float = 0f,
    val image: File? = null,
    val widthFrac: Float = 1f,
    val aspect: Float = 1f,
    /** 1.5.6: a small sign (a warning triangle) that stands beside the first line of this text on the page */
    val icon: File? = null,
)

private const val BLACK = 0xFF000000.toInt()
private val COLOR_OPS = setOf("cs", "sc", "scn", "rg", "g", "k")
private fun style(bold: Boolean, italic: Boolean, color: Int) = Triple(bold, italic, color)
private typealias Sty = Triple<Boolean, Boolean, Int>
private val PLAIN: Sty = style(false, false, BLACK)

/** Text with one style per character. */
private class SBuf {
    val sb = StringBuilder(); val st = ArrayList<Sty>()
    val length get() = sb.length
    fun append(t: String, s: Sty) { sb.append(t); repeat(t.length) { st += s } }
    fun append(o: SBuf) { sb.append(o.sb); st.addAll(o.st) }
    fun appendTrimmed(o: SBuf) { val (t, s) = o.trimmed(); sb.append(t); st.addAll(s) }
    fun dropLast() { sb.setLength(sb.length - 1); st.removeAt(st.size - 1) }
    fun endsWith(s: String) = sb.endsWith(s)
    fun clear() { sb.setLength(0); st.clear() }
    fun trimmed(): Pair<String, List<Sty>> {
        var a = 0; var b = sb.length
        while (a < b && sb[a].isWhitespace()) a++
        while (b > a && sb[b - 1].isWhitespace()) b--
        return sb.substring(a, b) to st.subList(a, b).toList()
    }
}

private class Seg(val buf: SBuf, val x0: Float, val x1: Float, val y: Float, val size: Float)
private class Line(val buf: SBuf, var x0: Float, var x1: Float, val y: Float, val size: Float) {
    val text get() = buf.sb.toString()
    val allBold get() = buf.st.isNotEmpty() && buf.sb.indices.all { buf.sb[it].isWhitespace() || buf.st[it].first }
}

private class Img(val file: File, val x0: Float, val y0: Float, val w: Float, val h: Float)

/**
 * Smart Read extraction: text runs with positions and look -> lines -> columns -> reading order ->
 * headings / paragraphs / lists / contents entries, plus the page's pictures in place.
 * The source text is never summarised or reworded; only line breaks and end-of-line hyphenation are joined.
 */
object Reflow {
    fun extract(file: File, password: String? = null, imageDir: File? = null, clean: Boolean = false, onPage: (Int, Int) -> Unit = { _, _ -> }): List<ReadBlock> =
        PdfEngine.withDoc(file, password) { d ->
            val out = ArrayList<ReadBlock>()
            val n = d.numberOfPages
            imageDir?.mkdirs()
            class Sheet(val segs: List<Seg>, val w: Float, val h: Float, val imgs: List<Img>)
            val sheets = ArrayList<Sheet>()
            for (p in 0 until n) {
                val segs = ArrayList<Seg>()
                val colors = IdentityHashMap<TextPosition, Int>()
                val st = object : PDFTextStripper() {
                    init {
                        // the text stripper ignores colour operators by default; register them so the reader sees colours
                        addOperator(com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColorSpace())
                        addOperator(com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColor())
                        addOperator(com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColorN())
                        addOperator(com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceRGBColor())
                        addOperator(com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceGrayColor())
                        addOperator(com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceCMYKColor())
                    }
                    override fun processOperator(operator: Operator, operands: MutableList<COSBase>) {
                        // colour is only a nice-to-have here: an odd colour space must never stop the text extraction
                        if (operator.name in COLOR_OPS) { runCatching { super.processOperator(operator, operands) }; return }
                        super.processOperator(operator, operands)
                    }
                    override fun processTextPosition(text: TextPosition) {
                        colors[text] = runCatching { graphicsState.nonStrokingColor.toRGB() or BLACK }.getOrDefault(BLACK)
                        super.processTextPosition(text)
                    }
                    override fun writeString(text: String, textPositions: MutableList<TextPosition>) {
                        if (textPositions.isEmpty() || text.isBlank()) return
                        val buf = SBuf()
                        for (tp in textPositions) {
                            val u = tp.unicode ?: continue
                            val fn = runCatching { tp.font?.name.orEmpty() }.getOrDefault("").lowercase()
                            val fd = runCatching { tp.font?.fontDescriptor }.getOrNull()
                            val bold = "bold" in fn || "black" in fn || "heavy" in fn || "semibold" in fn || "demi" in fn ||
                                (fd != null && (fd.isForceBold || fd.fontWeight >= 600f))
                            val italic = "italic" in fn || "oblique" in fn || (fd != null && fd.isItalic)
                            buf.append(u, style(bold, italic, colors[tp] ?: BLACK))
                        }
                        if (buf.length == 0) return
                        val f = textPositions.first(); val l = textPositions.last()
                        segs += Seg(buf, f.xDirAdj, l.xDirAdj + l.widthDirAdj, f.yDirAdj, max(1f, f.fontSizeInPt.takeIf { it > 0 } ?: f.heightDir))
                    }
                }
                st.sortByPosition = true
                st.startPage = p + 1; st.endPage = p + 1
                st.getText(d)
                val page = d.getPage(p)
                val pageW = page.cropBox.width
                val imgs = if (imageDir != null) runCatching { images(page, p, imageDir) }.getOrDefault(emptyList()) else emptyList()
                val turned = page.rotation % 180 != 0
                sheets += Sheet(segs, pageW, if (turned) page.cropBox.width else page.cropBox.height, imgs)
                onPage(p + 1, n)
            }
            // 1.5.6: page numbers and running lines are not part of the text (only for reading, never for the Word file)
            val all = if (clean) sheets.flatMapIndexed { p, s -> s.segs.map { p to it } } else emptyList()
            val gone = java.util.Collections.newSetFromMap(IdentityHashMap<Seg, Boolean>())
            if (clean) Furniture156.of(all.map { (p, s) -> Furniture156.Bit(p, s.buf.sb.toString(), s.y, sheets[p].h, s.x0) }).forEach { gone += all[it].second }
            sheets.forEachIndexed { p, s ->
                val kept = s.segs.filter { it !in gone }.ifEmpty { s.segs }
                val merged = placeImages(layout(kept, s.w, p), s.imgs, s.w, p, kept)
                if (merged.isEmpty()) out += ReadBlock(BlockType.NO_TEXT, "", p) else out += merged
            }
            levels(out)
        }

    /** Puts each picture before the first text block that starts below it. */
    private fun placeImages(blocks: List<ReadBlock>, imgs: List<Img>, pageW: Float, page: Int, segs: List<Seg>): List<ReadBlock> {
        if (imgs.isEmpty()) return blocks
        val res = ArrayList(blocks)
        // 1.5.4: thin leftovers (rules, pieces of frames) are not shown as pictures; slices of one picture stay
        val real = imgs.filter { a -> !Match154.sliver(a.w, a.h, imgs.any { b -> b !== a && b.x0 < a.x0 + a.w && a.x0 < b.x0 + b.w &&
            (kotlin.math.abs(b.y0 + b.h - a.y0) < 2f || kotlin.math.abs(a.y0 + a.h - b.y0) < 2f) }) }
        // 1.5.6: from the top down — a picture above another one stays above it
        for (im in real.sortedBy { it.y0 }) {
            // a small sign right before the first words of a block stays beside them
            if (im.h < 40f && im.w < 48f) {
                val beside = segs.filter { it.y > im.y0 + im.h * .3f && it.y < im.y0 + im.h * 1.35f && it.x0 >= im.x0 + im.w - 3f && it.x0 - im.x0 - im.w < 28f }.minByOrNull { it.x0 }
                val k = if (beside == null) -1 else res.indexOfFirst { it.type != BlockType.IMAGE && it.type != BlockType.TOC_ENTRY && it.icon == null && abs(it.y - beside.y) < 2f && it.text.startsWith(beside.buf.sb.toString().trim().take(12)) }
                if (k >= 0) { res[k] = res[k].copy(icon = im.file); continue }
            }
            val b = ReadBlock(BlockType.IMAGE, "", page, y = im.y0, image = im.file,
                widthFrac = (im.w / pageW).coerceIn(0.05f, 1f), aspect = (im.w / im.h).coerceIn(0.05f, 20f))
            val at = res.indexOfFirst { it.type != BlockType.IMAGE && it.y > im.y0 + 2f }
            if (at < 0) res += b else res.add(at, b)
        }
        return res
    }

    /** Heading levels across the whole document: biggest heading size = level 1, next = 2, the rest = 3. */
    private fun levels(blocks: List<ReadBlock>): List<ReadBlock> {
        val sizes = blocks.filter { it.type == BlockType.HEADING }.map { (it.scale * 20).toInt() }.distinct().sortedDescending()
        return blocks.map { b ->
            if (b.type != BlockType.HEADING) b
            else b.copy(level = (sizes.indexOf((b.scale * 20).toInt()) + 1).coerceIn(1, 3))
        }
    }

    /** Pictures drawn on the page (also inside form XObjects), saved as PNG files for the reader. */
    private fun images(page: PDPage, pageIndex: Int, dir: File): List<Img> {
        val found = ArrayList<Img>()
        val box = page.cropBox
        val eng = object : PDFStreamEngine() {
            init {
                addOperator(Concatenate()); addOperator(DrawObject()); addOperator(SetGraphicsStateParameters())
                addOperator(Save()); addOperator(Restore()); addOperator(SetMatrix())
            }
            override fun processOperator(operator: Operator, operands: MutableList<COSBase>) {
                if (operator.name == "Do" && operands.firstOrNull() is COSName) {
                    val xo = runCatching { resources.getXObject(operands[0] as COSName) }.getOrNull()
                    when (xo) {
                        is PDImageXObject -> {
                            val m = graphicsState.currentTransformationMatrix
                            val w = abs(m.scalingFactorX); val h = abs(m.scalingFactorY)
                            if (w < 14f || h < 14f) return                                  // tiny decorations / dots
                            if (w * h > box.width * box.height * 0.85f) return              // page backgrounds / scans
                            if (found.size >= 40) return
                            val x0 = m.translateX - box.lowerLeftX
                            val yTop = box.upperRightY - (m.translateY + h)
                            val f = File(dir, "q${pageIndex}_${found.size}.png")
                            val ok = f.exists() || runCatching {
                                val bmp = io.github.karlagathon.signumpdf.pdf.Pictures156.bitmap(xo) ?: return@runCatching false
                                val k = min(1f, 1400f / max(bmp.width, bmp.height))
                                val scaled = if (k < 1f) android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt().coerceAtLeast(1), (bmp.height * k).toInt().coerceAtLeast(1), true) else bmp
                                f.outputStream().use { o -> scaled.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o) }
                                true
                            }.getOrDefault(false)
                            if (ok && f.length() > 0) found += Img(f, x0, yTop, w, h)
                            return
                        }
                        is PDFormXObject -> { showForm(xo); return }
                        else -> {}
                    }
                }
                super.processOperator(operator, operands)
            }
        }
        eng.processPage(page)
        return found
    }

    private fun spansOf(styles: List<Sty>): List<ReadSpan> {
        val out = ArrayList<ReadSpan>()
        var i = 0
        while (i < styles.size) {
            var j = i + 1
            while (j < styles.size && styles[j] == styles[i]) j++
            val s = styles[i]
            if (s != PLAIN) out += ReadSpan(i, j, s.first, s.second, s.third)
            i = j
        }
        return out
    }

    /** Pure (tested): is a big line the second half of the heading above it? Two chapters below each other stay two. */
    internal fun headingGoesOn157(before: String, line: String, sizeBefore: Float, size: Float, gap: Float): Boolean {
        if (abs(size - sizeBefore) > size * .06f || gap <= 0f || gap > size * 1.75f) return false
        if (before.isEmpty() || line.isEmpty() || line.first().isDigit() || before.last() in ".!?") return false
        val a = before.split(Regex("\\W+")).firstOrNull { it.isNotEmpty() }?.lowercase(); val b = line.split(Regex("\\W+")).firstOrNull { it.isNotEmpty() }?.lowercase()
        // "Chapter 1 …" and "Chapter 2 …"
        return a == null || a != b || line.none { it.isDigit() }
    }

    private fun layout(segs: List<Seg>, pageW: Float, page: Int): List<ReadBlock> {
        if (segs.isEmpty()) return emptyList()
        // 1) merge segments into lines
        val lines = ArrayList<Line>()
        for (s in segs.sortedWith(compareBy({ it.y }, { it.x0 }))) {
            val last = lines.lastOrNull { abs(it.y - s.y) < s.size * 0.45f && s.x0 - it.x1 < s.size * 1.8f && s.x0 >= it.x0 }
            if (last != null) {
                if (s.x0 - last.x1 > s.size * 0.15f) last.buf.append(" ", last.buf.st.lastOrNull() ?: PLAIN)
                last.buf.append(s.buf); last.x1 = max(last.x1, s.x1)
            } else lines += Line(SBuf().also { it.append(s.buf) }, s.x0, s.x1, s.y, s.size)
        }
        // 2) detect a two-column layout by a vertical gutter near the middle
        val mid = pageW / 2
        val left = lines.count { it.x1 < mid + pageW * 0.03f }
        val right = lines.count { it.x0 > mid - pageW * 0.03f }
        val spanning = lines.count { it.x0 < mid - pageW * 0.05f && it.x1 > mid + pageW * 0.05f }
        val twoCol = left > 6 && right > 6 && spanning < lines.size * 0.15f
        val ordered = if (twoCol) {
            val spanTop = lines.filter { it.x0 < mid - pageW * 0.05f && it.x1 > mid + pageW * 0.05f }
            val l = lines.filter { it !in spanTop && (it.x0 + it.x1) / 2 < mid }.sortedBy { it.y }
            val r = lines.filter { it !in spanTop && (it.x0 + it.x1) / 2 >= mid }.sortedBy { it.y }
            val firstCol = l.firstOrNull()?.y ?: Float.MAX_VALUE
            spanTop.filter { it.y < firstCol }.sortedBy { it.y } + l + r + spanTop.filter { it.y >= firstCol }.sortedBy { it.y }
        } else lines.sortedWith(compareBy({ it.y }, { it.x0 }))
        // 3) paragraphs
        val sizes = ordered.map { it.size }.sorted()
        val body = sizes[sizes.size / 2]
        val gaps = ordered.zipWithNext { a, b -> b.y - a.y }.filter { it > 0 }.sorted()
        val lineGap = if (gaps.isEmpty()) body * 1.2f else gaps[gaps.size / 2]
        val minX = ordered.minOf { it.x0 }
        val out = ArrayList<ReadBlock>()
        val cur = SBuf(); var curType = BlockType.PARAGRAPH; var curSize = body; var curY = 0f
        fun flush() {
            val (t, sty) = cur.trimmed()
            if (t.isNotEmpty()) out += ReadBlock(curType, t, page, spans = spansOf(sty), scale = curSize / body, y = curY)
            cur.clear(); curType = BlockType.PARAGRAPH
        }
        val bullet = Regex("^(\\u2022|\\u25CF|\\u25AA|\\u25A0|-|\\*|\\d{1,3}[.)]|[a-z][.)])\\s+")
        // table of contents: "Title ........ 12" (dots, middle dots, ellipses or underscores as leaders)
        val leader = Regex("^(.*?\\S)\\s*(?:[.·…_]\\s?){4,}\\s*([0-9]{1,4}|[ivxlcIVXLC]{1,6})\\s*$")
        // right edge of the text column a line belongs to (lines starting near the same x)
        fun colRight(l: Line) = ordered.filter { abs(it.x0 - l.x0) < body * 2.5f }.maxOf { it.x1 }
        for ((i, ln) in ordered.withIndex()) {
            val prev = ordered.getOrNull(i - 1)
            val next = ordered.getOrNull(i + 1)
            val toc = leader.find(ln.text.trim())
            if (toc != null) {
                flush()
                out += ReadBlock(BlockType.TOC_ENTRY, toc.groupValues[1].trim().trimEnd('.', '·', '…', ' ') + "\t" + toc.groupValues[2], page, y = ln.y)
                continue
            }
            val t = ln.text.trim()
            // a previous line that ended clearly before the column edge closes its paragraph
            val prevShort = prev != null && cur.length > 0 && prev.x1 < colRight(prev) - body * 5f
            // headings: clearly bigger text, or a short bold line of its own (like "Warnings" or "1.2 Setup")
            val boldHeading = ln.allBold && t.length < 90 && !t.endsWith('.') && !t.endsWith(',') &&
                (next == null || !next.allBold || next.y - ln.y > lineGap * 1.3f || abs(next.size - ln.size) > body * 0.1f) &&
                (prev == null || ln.y - prev.y > lineGap * 1.2f || !prev.allBold)
            val heading = (ln.size >= body * 1.18f && t.length < 160) || boldHeading
            val isBullet = bullet.containsMatchIn(t)
            val gap = if (prev == null) 0f else ln.y - prev.y
            // 1.5.7: a chapter's name that is broken over two lines is one heading
            val goesOn = prev != null && heading && curType == BlockType.HEADING && cur.length > 0 && ln.size >= body * 1.18f && !isBullet &&
                headingGoesOn157(prev.text.trim(), t, prev.size, ln.size, gap)
            val newBlock = !goesOn && (prev == null || heading != (curType == BlockType.HEADING) || isBullet ||
                gap > lineGap * 1.55f || gap < 0 || abs(ln.size - prev.size) > body * 0.15f || prevShort ||
                (ln.x0 - minX > body * 1.5f && (prev.x1 - prev.x0) < (ln.x1 - ln.x0) * 0.8f))
            if (newBlock) {
                flush()
                curType = when { heading -> BlockType.HEADING; isBullet -> BlockType.LIST_ITEM; else -> BlockType.PARAGRAPH }
                curSize = ln.size; curY = ln.y
                cur.appendTrimmed(ln.buf)
            } else {
                if (cur.endsWith("-") && t.firstOrNull()?.isLowerCase() == true) cur.dropLast()
                else cur.append(" ", cur.st.lastOrNull() ?: PLAIN)
                cur.appendTrimmed(ln.buf)
            }
        }
        flush()
        return out.filter { it.text.isNotBlank() }.let {
            // flag pages whose structure is unusual (many tiny fragments = tables/forms)
            val tiny = ordered.count { l -> l.x1 - l.x0 < body * 4 }
            if (tiny > ordered.size * 0.5f && ordered.size > 8) it.map { b -> b.copy(uncertain = true) } else it
        }
    }
}
