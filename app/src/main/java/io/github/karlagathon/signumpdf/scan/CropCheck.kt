package io.github.karlagathon.signumpdf.scan

import kotlin.math.hypot

/**
 * 15.12.2026 (owner: "tokom skena vidi cijeli dokument, a u pregledu ga odreže"): a page's real edge has no print
 * running across it — inside is the paper margin, outside the table, blanket or wall. A crop that lies inside the
 * page (a table frame, a text block) has the print running through its sides: lines of text and table rules cross
 * the boundary and continue on the other side.
 *
 * For every side, a line of samples just inside and a line just outside the side are read; print crossing the side
 * shows as many dark/light changes along BOTH lines. A side counts as cutting through print when both lines have
 * at least [MIN_CHANGES] changes. Pure pixel arithmetic (no Android), so it is tested on the JVM.
 */
object CropCheck {
    const val MIN_CHANGES = 6
    private const val SAMPLES = 240

    /** number of sides (0..4) of [quad] (normalized TL, TR, BR, BL on the [w]×[h] picture) that cut through print */
    fun sidesCuttingPrint(px: IntArray, w: Int, h: Int, quad: FloatArray): Int {
        if (w < 32 || h < 32) return 0
        val cx = (quad[0] + quad[2] + quad[4] + quad[6]) / 4f * w
        val cy = (quad[1] + quad[3] + quad[5] + quad[7]) / 4f * h
        val off = (maxOf(w, h) / 160f).coerceIn(2.5f, 8f)
        var cut = 0
        for (s in 0 until 4) {
            val ax = quad[2 * s] * w; val ay = quad[2 * s + 1] * h
            val bx = quad[2 * ((s + 1) % 4)] * w; val by = quad[2 * ((s + 1) % 4) + 1] * h
            val len = hypot(bx - ax, by - ay)
            if (len < 20f) continue
            // unit normal pointing to the inside (towards the centre)
            var nx = -(by - ay) / len; var ny = (bx - ax) / len
            val mx = (ax + bx) / 2; val my = (ay + by) / 2
            if ((cx - mx) * nx + (cy - my) * ny < 0) { nx = -nx; ny = -ny }
            val inside = changes(px, w, h, ax, ay, bx, by, nx * off, ny * off)
            val outside = changes(px, w, h, ax, ay, bx, by, -nx * off, -ny * off)
            if (inside >= MIN_CHANGES && outside >= MIN_CHANGES) cut++
        }
        return cut
    }

    /** dark/light changes along the side a→b moved by (dx, dy); the ends (corners) are left out */
    private fun changes(px: IntArray, w: Int, h: Int, ax: Float, ay: Float, bx: Float, by: Float, dx: Float, dy: Float): Int {
        val lum = IntArray(SAMPLES)
        var n = 0
        for (i in 0 until SAMPLES) {
            val t = 0.06f + 0.88f * i / (SAMPLES - 1)
            val x = (ax + (bx - ax) * t + dx).toInt(); val y = (ay + (by - ay) * t + dy).toInt()
            if (x < 0 || y < 0 || x >= w || y >= h) continue
            val c = px[y * w + x]
            lum[n++] = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000
        }
        if (n < SAMPLES / 2) return 0
        var lo = 255; var hi = 0
        for (i in 0 until n) { if (lum[i] < lo) lo = lum[i]; if (lum[i] > hi) hi = lum[i] }
        if (hi - lo < 70) return 0
        val t = (lo + hi) / 2
        var state = 0; var count = 0
        for (i in 0 until n) {
            val v = lum[i]
            val now = if (v < t - 18) -1 else if (v > t + 18) 1 else state
            if (state != 0 && now != state) count++
            state = now
        }
        return count
    }
}
