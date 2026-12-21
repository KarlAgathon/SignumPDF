package io.github.karlagathon.signumpdf.pdf

/**
 * 1.4.6 item 4 (owner 21.12.2026, VIKING CARE scan: a tap on the logo selected the whole page as one picture):
 * finds the one thing under the finger on a scanned page — a logo, stamp, signature, tick or block of print — as the
 * group of ink pixels around the tap. Pixels closer than [gap] are one group, so the letters of a logo stay together.
 * Pure (pixels in, box out) so it is tested on the JVM. Nothing is changed in the document here.
 */
object Region146 {
    /** box in pixels (left, top, right, bottom, inclusive) or null when there is no ink near the tap or it is huge */
    fun find(px: IntArray, w: Int, h: Int, tx: Int, ty: Int, gap: Int = 4, reach: Int = 14, maxShare: Float = 0.35f): IntArray? {
        if (w <= 0 || h <= 0 || px.size < w * h) return null
        val ink = BooleanArray(w * h) { i ->
            val p = px[i]; val r = (p shr 16) and 255; val g = (p shr 8) and 255; val b = p and 255
            val lum = (r * 299 + g * 587 + b * 114) / 1000
            lum < 150 || (maxOf(r, g, b) - minOf(r, g, b) > 70 && lum < 235)
        }
        // nearest ink pixel to the finger
        var start = -1; var best = Int.MAX_VALUE
        for (y in (ty - reach).coerceAtLeast(0)..(ty + reach).coerceAtMost(h - 1))
            for (x in (tx - reach).coerceAtLeast(0)..(tx + reach).coerceAtMost(w - 1)) {
                val i = y * w + x
                if (ink[i]) { val d = (x - tx) * (x - tx) + (y - ty) * (y - ty); if (d < best) { best = d; start = i } }
            }
        if (start < 0) return null
        val limit = (w * h * maxShare).toInt()
        val seen = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0; var tail = 0
        queue[tail++] = start; seen[start] = true
        var l = w; var t = h; var r = -1; var b = -1
        while (head < tail) {
            val i = queue[head++]
            val x = i % w; val y = i / w
            if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y
            if (tail > limit) return null
            for (ny in (y - gap).coerceAtLeast(0)..(y + gap).coerceAtMost(h - 1))
                for (nx in (x - gap).coerceAtLeast(0)..(x + gap).coerceAtMost(w - 1)) {
                    val j = ny * w + nx
                    if (!seen[j] && ink[j]) { seen[j] = true; queue[tail++] = j }
                }
        }
        // a long thin rule (table line, page border) is not "a thing"
        val bw = r - l + 1; val bh = b - t + 1
        if ((bw > w * 0.6f && bh < 6) || (bh > h * 0.6f && bw < 6)) return null
        if (bw.toLong() * bh > (w.toLong() * h * maxShare)) return null
        return intArrayOf(l, t, r, b)
    }
}
