package io.github.karlagathon.signumpdf.pdf

import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.cos.COSString
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.math.abs

/**
 * 1.5.9 (owner 23.12.2026): a part of a line was moved and the rest of the line slid to the left, below the moved words. Here only the
 * chosen letters leave the line; exactly their width stays free, so everything else stands where it stood. Every letter that stays is
 * compared with its old place afterwards; when anything is not exactly right the answer is false and nothing is written.
 */
object TextCut159 {
    fun cut(src: File, out: File, pageIndex: Int, chosen: List<CharBox>): Boolean {
        val left = PdfEngine.withDoc(src) { d ->
            val page = d.getPage(pageIndex); val g = PdfEngine.geom(page)
            val glyphs = ContentScanner(page, g).scan().glyphs
            val gone = pick(glyphs, chosen); if (gone.isEmpty()) return false
            val t = PdfEngine.tokens(page); val state = state(t)
            // from the last to the first: the places of the earlier operators do not change
            for (op in gone.map { glyphs[it].opIndex }.distinct().sortedDescending()) {
                val at = t.pos(op); if (at < 1) return false
                val name = (t.list[at] as Operator).name; val s = state[at] ?: return false
                val mine = glyphs.indices.filter { glyphs[it].opIndex == op }; val font = glyphs[mine.first()].font
                if (font.isVertical || s.size == 0f) return false
                val parts = when (val a = t.list[at - 1]) { is COSArray -> a.toList(); is COSString -> listOf(a); else -> return false }
                val array = COSArray(); var k = 0; var free = 0f
                fun flush() { if (free != 0f) { array.add(COSFloat(free)); free = 0f } }
                for (p in parts) when (p) {
                    is COSNumber -> free += p.floatValue()
                    is COSString -> { val b = p.bytes; val ins = ByteArrayInputStream(b); val keep = java.io.ByteArrayOutputStream()
                        while (ins.available() > 0) { val from = b.size - ins.available(); val code = font.readCode(ins); val to = b.size - ins.available()
                            if (k >= mine.size) return false
                            if (mine[k] in gone) {
                                if (keep.size() > 0) { array.add(COSString(keep.toByteArray())); keep.reset() }
                                val word = if (to - from == 1 && b[from].toInt() == 32) s.word else 0f
                                free -= font.getWidth(code) + (s.space + word) / s.size * 1000f
                            } else { flush(); keep.write(b, from, to - from) }
                            k++ }
                        if (keep.size() > 0) array.add(COSString(keep.toByteArray())) }
                    else -> return false
                }
                flush(); if (k != mine.size) return false
                when (name) {
                    "TJ" -> t.list[at - 1] = array
                    "Tj" -> { t.list[at - 1] = array; t.list[at] = Operator.getOperator("TJ") }
                    "'" -> { t.list[at - 1] = Operator.getOperator("T*"); t.list[at] = array; t.list.add(at + 1, Operator.getOperator("TJ")) }
                    else -> return false
                }
            }
            PdfEngine.writeTokens(d, page, t.list); PdfEngine.saveVerified(d, out)
            glyphs.indices.filter { it !in gone }.map { glyphs[it].let { x -> Triple(x.unicode, x.baseX, x.baseY) } }
        }
        val now = PdfEngine.withDoc(out) { d -> val page = d.getPage(pageIndex); ContentScanner(page, PdfEngine.geom(page)).scan().glyphs.map { Triple(it.unicode, it.baseX, it.baseY) } }
        val same = now.size == left.size && now.indices.all { now[it].first == left[it].first && abs(now[it].second - left[it].second) < .25f && abs(now[it].third - left[it].third) < .25f }
        if (!same) out.delete()
        return same
    }

    /** the letters that were chosen on the page */
    internal fun pick(glyphs: List<GlyphRec>, chosen: List<CharBox>): Set<Int> {
        val out = HashSet<Int>()
        for ((i, g) in glyphs.withIndex()) { if (g.invisible || g.unicode.isNullOrBlank()) continue
            val x = (g.x0 + g.x1) / 2; val y = (g.y0 + g.y1) / 2
            if (chosen.any { c -> c.text.isNotBlank() && c.box.contains(x, y, .2f) && (c.text == g.unicode || c.text in g.unicode || g.unicode in c.text) }) out += i }
        return out
    }

    private class Text(val size: Float, val space: Float, val word: Float)

    /** size, letter and word spacing at every operator that shows text */
    private fun state(t: PdfEngine.Tokens): Map<Int, Text> {
        val out = HashMap<Int, Text>(); val stack = ArrayList<Text>(); var s = Text(0f, 0f, 0f)
        for (i in t.list.indices) { val op = (t.list[i] as? Operator)?.name ?: continue
            fun n(back: Int) = (t.list.getOrNull(i - back) as? COSNumber)?.floatValue() ?: 0f
            when (op) {
                "q" -> stack += s
                "Q" -> s = stack.removeLastOrNull() ?: s
                "Tf" -> s = Text(n(1), s.space, s.word)
                "Tc" -> s = Text(s.size, n(1), s.word)
                "Tw" -> s = Text(s.size, s.space, n(1))
                "Tj", "TJ", "'" -> out[i] = s
            } }
        return out
    }

}
