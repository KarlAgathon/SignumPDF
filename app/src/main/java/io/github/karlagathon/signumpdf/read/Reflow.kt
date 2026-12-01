package io.github.karlagathon.signumpdf.read

import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** TOC_ENTRY text is "title\tpage" (dot leaders removed). */
enum class BlockType { HEADING, PARAGRAPH, LIST_ITEM, TOC_ENTRY, NO_TEXT }
data class ReadBlock(val type: BlockType, val text: String, val page: Int, val uncertain: Boolean = false)

private class Seg(val text: String, val x0: Float, val x1: Float, val y: Float, val size: Float)
private class Line(var text: String, var x0: Float, var x1: Float, val y: Float, val size: Float)

/**
 * Smart Read extraction: text runs with positions -> lines -> columns -> reading order -> paragraphs/headings/lists.
 * The source text is never summarised or reworded; only line breaks and end-of-line hyphenation are joined.
 */
object Reflow {
    fun extract(file: File, password: String? = null, onPage: (Int, Int) -> Unit = { _, _ -> }): List<ReadBlock> =
        PdfEngine.withDoc(file, password) { d ->
            val out = ArrayList<ReadBlock>()
            val n = d.numberOfPages
            for (p in 0 until n) {
                val segs = ArrayList<Seg>()
                val st = object : PDFTextStripper() {
                    override fun writeString(text: String, textPositions: MutableList<TextPosition>) {
                        if (textPositions.isEmpty() || text.isBlank()) return
                        val f = textPositions.first(); val l = textPositions.last()
                        segs += Seg(text, f.xDirAdj, l.xDirAdj + l.widthDirAdj, f.yDirAdj, max(1f, f.fontSizeInPt.takeIf { it > 0 } ?: f.heightDir))
                    }
                }
                st.sortByPosition = true
                st.startPage = p + 1; st.endPage = p + 1
                st.getText(d)
                val pageW = d.getPage(p).cropBox.width
                val blocks = layout(segs, pageW, p)
                if (blocks.isEmpty()) out += ReadBlock(BlockType.NO_TEXT, "", p) else out += blocks
                onPage(p + 1, n)
            }
            out
        }

    private fun layout(segs: List<Seg>, pageW: Float, page: Int): List<ReadBlock> {
        if (segs.isEmpty()) return emptyList()
        // 1) merge segments into lines
        val lines = ArrayList<Line>()
        for (s in segs.sortedWith(compareBy({ it.y }, { it.x0 }))) {
            val last = lines.lastOrNull { abs(it.y - s.y) < s.size * 0.45f && s.x0 - it.x1 < s.size * 1.8f && s.x0 >= it.x0 }
            if (last != null) { last.text = last.text + (if (s.x0 - last.x1 > s.size * 0.15f) " " else "") + s.text; last.x1 = max(last.x1, s.x1) }
            else lines += Line(s.text, s.x0, s.x1, s.y, s.size)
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
        val cur = StringBuilder(); var curType = BlockType.PARAGRAPH
        fun flush() {
            val t = cur.toString().trim()
            if (t.isNotEmpty()) out += ReadBlock(curType, t, page)
            cur.setLength(0); curType = BlockType.PARAGRAPH
        }
        val bullet = Regex("^(\\u2022|\\u25CF|\\u25AA|-|\\*|\\d{1,3}[.)]|[a-z][.)])\\s+")
        // table of contents: "Title ........ 12" (dots, middle dots, ellipses or underscores as leaders)
        val leader = Regex("^(.*?\\S)\\s*(?:[.·…_]\\s?){4,}\\s*([0-9]{1,4}|[ivxlcIVXLC]{1,6})\\s*$")
        // right edge of the text column a line belongs to (lines starting near the same x)
        fun colRight(l: Line) = ordered.filter { abs(it.x0 - l.x0) < body * 2.5f }.maxOf { it.x1 }
        for ((i, ln) in ordered.withIndex()) {
            val prev = ordered.getOrNull(i - 1)
            val toc = leader.find(ln.text.trim())
            if (toc != null) {
                flush()
                out += ReadBlock(BlockType.TOC_ENTRY, toc.groupValues[1].trim().trimEnd('.', '·', '…', ' ') + "\t" + toc.groupValues[2], page)
                continue
            }
            // a previous line that ended clearly before the column edge closes its paragraph
            val prevShort = prev != null && cur.isNotEmpty() && prev.x1 < colRight(prev) - body * 5f
            val heading = ln.size >= body * 1.22f && ln.text.length < 140
            val isBullet = bullet.containsMatchIn(ln.text.trim())
            val gap = if (prev == null) 0f else ln.y - prev.y
            val newBlock = prev == null || heading != (curType == BlockType.HEADING) || isBullet ||
                gap > lineGap * 1.55f || gap < 0 || abs(ln.size - prev.size) > body * 0.15f || prevShort ||
                (ln.x0 - minX > body * 1.5f && (prev.x1 - prev.x0) < (ln.x1 - ln.x0) * 0.8f)
            if (newBlock) {
                flush()
                curType = when { heading -> BlockType.HEADING; isBullet -> BlockType.LIST_ITEM; else -> BlockType.PARAGRAPH }
                cur.append(ln.text.trim())
            } else {
                val t = ln.text.trim()
                if (cur.endsWith("-") && t.firstOrNull()?.isLowerCase() == true) { cur.setLength(cur.length - 1); cur.append(t) }
                else cur.append(' ').append(t)
            }
        }
        flush()
        return out.map { if (twoCol) it.copy(uncertain = false) else it }.filter { it.text.isNotBlank() }.let {
            // flag pages whose structure is unusual (many tiny fragments = tables/forms)
            val tiny = ordered.count { l -> l.x1 - l.x0 < body * 4 }
            if (tiny > ordered.size * 0.5f && ordered.size > 8) it.map { b -> b.copy(uncertain = true) } else it
        }
    }

    @Suppress("unused") private fun clamp(v: Float, a: Float, b: Float) = min(b, max(a, v))
}
