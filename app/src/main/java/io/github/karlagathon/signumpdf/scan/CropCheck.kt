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
    const val MIN_CHANGES = 4
    private const val SAMPLES = 400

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
        if (hi - lo < 40) return 0
        val t = (lo + hi) / 2
        var state = 0; var count = 0
        for (i in 0 until n) {
            val v = lum[i]
            val now = if (v < t - 10) -1 else if (v > t + 10) 1 else state
            if (state != 0 && now != state) count++
            state = now
        }
        return count
    }

    /**
     * 15.12.2026 (owner: "pomjeri par milimetara, previše odsiječe" — and then a dark stripe of table appeared at the
     * top): each side is moved out by [share] of the page size only where the band it gains is paper (as bright as
     * the paper just inside, almost no dark pixels). Where the band is table, blanket or shadow, that side stays.
     */
    fun paperMargin(px: IntArray, w: Int, h: Int, original: FloatArray, share: Float = 0.012f): FloatArray {
        val quad = original.copyOf()
        val cx = (quad[0] + quad[2] + quad[4] + quad[6]) / 4f; val cy = (quad[1] + quad[3] + quad[5] + quad[7]) / 4f
        val out = quad.copyOf()
        val size = kotlin.math.sqrt(CropDecision.area(quad))
        for (s in 0 until 4) {
            val i = s; val j = (s + 1) % 4
            val ax = quad[2 * i]; val ay = quad[2 * i + 1]; val bx = quad[2 * j]; val by = quad[2 * j + 1]
            val len = hypot(bx - ax, by - ay); if (len < 1e-4f) continue
            var nx = (by - ay) / len; var ny = -(bx - ax) / len
            // outward normal: away from the centre
            if (((ax + bx) / 2 - cx) * nx + ((ay + by) / 2 - cy) * ny < 0) { nx = -nx; ny = -ny }
            val d = share * size
            val inside = band(px, w, h, ax, ay, bx, by, -nx * d * 0.5f, -ny * d * 0.5f)
            val gained = band(px, w, h, ax, ay, bx, by, nx * d * 0.6f, ny * d * 0.6f)
            if (inside == null || gained == null) continue
            val paperLike = gained.first >= inside.first - 18 && gained.second < 0.04f
            if (!paperLike) continue
            out[2 * i] = (ax + nx * d).coerceIn(0f, 1f); out[2 * i + 1] = (ay + ny * d).coerceIn(0f, 1f)
            out[2 * j] = (bx + nx * d).coerceIn(0f, 1f); out[2 * j + 1] = (by + ny * d).coerceIn(0f, 1f)
            // the next side starts from the moved corner
            quad[2 * j] = out[2 * j]; quad[2 * j + 1] = out[2 * j + 1]
        }
        return out
    }

    /** mean luminance and share of dark pixels along a side shifted by (dx, dy) — normalized coordinates */
    private fun band(px: IntArray, w: Int, h: Int, ax: Float, ay: Float, bx: Float, by: Float, dx: Float, dy: Float): Pair<Int, Float>? {
        var sum = 0L; var n = 0; var dark = 0
        val lums = IntArray(SAMPLES)
        for (k in 0 until SAMPLES) {
            val t = 0.08f + 0.84f * k / (SAMPLES - 1)
            val x = ((ax + (bx - ax) * t + dx) * w).toInt(); val y = ((ay + (by - ay) * t + dy) * h).toInt()
            if (x < 0 || y < 0 || x >= w || y >= h) continue
            val c = px[y * w + x]
            val l = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000
            lums[n++] = l; sum += l
        }
        if (n < SAMPLES / 2) return null
        val mean = (sum / n).toInt()
        for (k in 0 until n) if (lums[k] < mean - 60 || lums[k] < 70) dark++
        return mean to dark.toFloat() / n
    }
}
