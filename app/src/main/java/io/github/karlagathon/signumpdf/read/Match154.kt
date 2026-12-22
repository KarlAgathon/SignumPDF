package io.github.karlagathon.signumpdf.read

import io.github.karlagathon.signumpdf.pdf.CharBox
import io.github.karlagathon.signumpdf.pdf.RectF2
import java.text.Normalizer

/**
 * 1.5.4: Smart Read shows re-flowed text; a mark made there belongs on the real page. This finds, for every letter of a
 * block, the same letter on the page. It never guesses: a letter that is not found stays -1, and a mark is only written
 * when practically the whole selection was found. Pure and tested.
 */
object Match154 {
    private fun skip(c: Char) = c.isWhitespace() || c == '\u00AD' || c == '-' || c == '\u2010' || c == '\u2011' || c == '\u00A0' || c == '\u200B'

    /** letters without spaces and hyphens, small, ligatures taken apart, each with the index it came from */
    private class Flat(val text: String, val from: IntArray)

    private fun flat(n: Int, at: (Int) -> String): Flat {
        val sb = StringBuilder(); val idx = ArrayList<Int>()
        for (i in 0 until n) for (ch in Normalizer.normalize(at(i), Normalizer.Form.NFKC)) if (!skip(ch)) { sb.append(ch.lowercaseChar()); idx += i }
        return Flat(sb.toString(), idx.toIntArray())
    }

    /** for each character of [text] the index in [chars], or -1; [y] = where the block starts on the page */
    fun align(text: String, chars: List<CharBox>, y: Float = Float.NaN): IntArray {
        val out = IntArray(text.length) { -1 }
        val need = flat(text.length) { text[it].toString() }
        val page = flat(chars.size) { chars[it].text }
        val n = need.text; val p = page.text
        var i = 0; var last = -1
        while (i < n.length) {
            var best = -1; var len = 0; var far = Float.MAX_VALUE
            var k = p.indexOf(n[i])
            while (k >= 0) {
                var l = 0
                while (i + l < n.length && k + l < p.length && n[i + l] == p[k + l]) l++
                // the longest piece wins; equal pieces: the one that goes on where the last ended, else the nearest
                val d = if (last >= 0) (if (k > last) (k - last).toFloat() else 100_000f + (last - k))
                    else if (y.isNaN()) k.toFloat() else kotlin.math.abs(chars[page.from[k]].box.bottom - y)
                if (l > len || (l == len && d < far)) { best = k; len = l; far = d }
                k = p.indexOf(n[i], k + 1)
            }
            // short pieces are only believed when they finish the block or follow right behind the last piece
            val follows = last >= 0 && best > last && best - last <= 3
            if (best >= 0 && (len >= 5 || follows || len == n.length || (len >= 3 && len == n.length - i))) {
                for (j in 0 until len) if (out[need.from[i + j]] < 0) out[need.from[i + j]] = page.from[best + j]
                last = best + len - 1; i += len
            } else i++
        }
        return out
    }

    /** the lines on the page under [start, end) of the block, or null when too little of it was found */
    fun lines(text: String, map: IntArray, start: Int, end: Int, chars: List<CharBox>): List<RectF2>? {
        val letters = (start until end.coerceAtMost(text.length)).filter { !skip(text[it]) }
        if (letters.isEmpty()) return null
        val hit = letters.mapNotNull { map[it].takeIf { m -> m >= 0 } }
        if (hit.size < letters.size * .9f) return null
        val out = ArrayList<RectF2>(); var a = -1; var b = -1
        fun close() { if (a >= 0) out += chars.subList(a, b + 1).let { l -> RectF2(l.minOf { it.box.left }, l.minOf { it.box.top }, l.maxOf { it.box.right }, l.maxOf { it.box.bottom }) } }
        for (h in hit.distinct().sorted()) {
            if (a >= 0 && chars[h].run == chars[b].run && h - b <= 3) b = h else { close(); a = h; b = h }
        }
        close()
        return out
    }

    /** the parts of the block that lie under the marked [lines] of a note */
    fun ranges(text: String, map: IntArray, lines: List<RectF2>, chars: List<CharBox>): List<IntRange> {
        fun inside(i: Int): Boolean? {
            val m = map[i]; if (m < 0) return null
            val b = chars[m].box; val x = (b.left + b.right) / 2; val y = (b.top + b.bottom) / 2
            return lines.any { x >= it.left && x <= it.right && y >= it.top && y <= it.bottom }
        }
        val out = ArrayList<IntRange>(); var s = -1; var e = -1
        for (i in text.indices) when (inside(i)) {
            true -> { if (s < 0) s = i; e = i }
            false -> { if (s >= 0) out += s..e; s = -1 }
            null -> Unit   // a space or a joined hyphen: belongs to what is around it
        }
        if (s >= 0) out += s..e
        return out
    }

    /** the whole word around [i] */
    fun word(text: String, i: Int): IntRange {
        if (text.isEmpty()) return 0..0
        val at = i.coerceIn(0, text.lastIndex)
        if (text[at].isWhitespace()) return at..at
        var a = at; while (a > 0 && !text[a - 1].isWhitespace()) a--
        var b = at; while (b < text.lastIndex && !text[b + 1].isWhitespace()) b++
        return a..b
    }

    /** seconds that are left when [done] of [total] took [spent] ms; null while it is too early to say */
    fun left(done: Int, total: Int, spent: Long): Int? =
        if (done < 3 || spent < 700 || done >= total) null else ((spent.toDouble() / done * (total - done)) / 1000.0).let { kotlin.math.ceil(it).toInt().coerceAtLeast(1) }

    /** minutes to read the rest, at 200 words a minute */
    fun minutes(words: Int): Int = if (words <= 0) 0 else ((words + 199) / 200)

    /** a thin strip that is no picture for a reader (a rule, the rest of a frame); [touches] = part of a sliced picture */
    fun sliver(w: Float, h: Float, touches: Boolean): Boolean = !touches && (w < 6f || h < 6f || (h < 14f && w / h > 14f) || (w < 14f && h / w > 14f))
}
