package io.github.karlagathon.signumpdf.scan

import kotlin.math.max
import kotlin.math.min

/**
 * 1.2.6 S04 — open books. Works on the cropped page (ARGB), the original photo stays untouched.
 *
 * [flatten]: a curved page shows its top and bottom edge as a bend, with a little of the darker background above or
 * below. For every column the real top and bottom of the paper are found, smoothed, and the column is stretched to
 * the full height — the bend (and the text lines that follow it) become straight. A flat page stays as it is.
 *
 * [cleanFingers]: skin-coloured areas touching the outer margin (a thumb holding the book) are painted with the
 * paper colour of that row — only inside the margin band, never over text; nothing is invented.
 */
object BookFlatten {
    private fun lum(c: Int) = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000

    fun flatten(px: IntArray, w: Int, h: Int): IntArray {
        if (w < 40 || h < 40) return px
        val paper = paperLevel(px)
        val limit = (h * 0.12f).toInt()
        val top = IntArray(w); val bot = IntArray(w)
        for (x in 0 until w) {
            var t = 0
            while (t < limit && lum(px[t * w + x]) < paper * 0.72f) t++
            var b = h - 1
            while (b > h - 1 - limit && lum(px[b * w + x]) < paper * 0.72f) b--
            top[x] = if (t >= limit) 0 else t
            bot[x] = if (b <= h - 1 - limit) h - 1 else b
        }
        val st = smooth(top, max(5, w / 40)); val sb = smooth(bot, max(5, w / 40))
        // only a real bend counts (a few pixels of noise do not)
        val bend = max(st.max() - st.min(), sb.max() - sb.min())
        if (bend < max(3, h / 200)) return px
        val out = IntArray(px.size)
        for (x in 0 until w) {
            val y0 = st[x].toFloat(); val y1 = sb[x].toFloat().coerceAtLeast(y0 + 1)
            for (y in 0 until h) {
                val sy = y0 + (y1 - y0) * y / (h - 1).coerceAtLeast(1)
                val i0 = sy.toInt().coerceIn(0, h - 1); val i1 = min(h - 1, i0 + 1); val f = sy - i0
                out[y * w + x] = mix(px[i0 * w + x], px[i1 * w + x], f)
            }
        }
        return out
    }

    fun cleanFingers(px: IntArray, w: Int, h: Int): IntArray {
        if (w < 40 || h < 40) return px
        val band = max(4, (w * 0.07f).toInt())
        val out = px.copyOf()
        for (y in 0 until h) {
            for (side in 0..1) {
                val xs = if (side == 0) 0 until band else (w - band) until w
                val row = xs.map { px[y * w + it] }
                val clean = row.filter { !isSkin(it) }
                if (clean.size == row.size || clean.size < band / 4) continue
                val fill = clean.sortedBy { lum(it) }[clean.size * 3 / 4]
                for (x in xs) if (isSkin(px[y * w + x])) out[y * w + x] = fill
            }
        }
        return out
    }

    internal fun isSkin(c: Int): Boolean {
        val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
        val l = (r * 299 + g * 587 + b * 114) / 1000
        return l in 60..235 && r > g && g > b && r - b >= 30 && r - g in 10..90
    }

    private fun paperLevel(px: IntArray): Int {
        val hist = IntArray(256); var n = 0; var i = 0
        val step = max(1, px.size / 50_000)
        while (i < px.size) { hist[lum(px[i])]++; n++; i += step }
        var acc = 0
        for (v in 255 downTo 0) { acc += hist[v]; if (acc > n * 0.3f) return max(v, 60) }
        return 200
    }

    private fun smooth(a: IntArray, r: Int): IntArray = IntArray(a.size) { i ->
        val win = (max(0, i - r)..min(a.size - 1, i + r)).map { a[it] }.sorted()
        win[win.size / 2]
    }

    private fun mix(a: Int, b: Int, f: Float): Int {
        fun ch(c: Int, s: Int) = (c shr s) and 255
        fun m(s: Int) = (ch(a, s) * (1 - f) + ch(b, s) * f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (m(16) shl 16) or (m(8) shl 8) or m(0)
    }
}
