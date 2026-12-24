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
        return (0 until 4).count { sideCutsPrint(px, w, h, quad, it) }
    }

    private fun offset(w: Int, h: Int) = (maxOf(w, h) / 160f).coerceIn(2.5f, 8f)

    /** side [s] (from corner s to s+1): pixel ends and the unit normal pointing to the inside (towards the centre) */
    private fun side(w: Int, h: Int, quad: FloatArray, s: Int): FloatArray? {
        val cx = (quad[0] + quad[2] + quad[4] + quad[6]) / 4f * w
        val cy = (quad[1] + quad[3] + quad[5] + quad[7]) / 4f * h
        val ax = quad[2 * s] * w; val ay = quad[2 * s + 1] * h
        val bx = quad[2 * ((s + 1) % 4)] * w; val by = quad[2 * ((s + 1) % 4) + 1] * h
        val len = hypot(bx - ax, by - ay)
        if (len < 20f) return null
        var nx = -(by - ay) / len; var ny = (bx - ax) / len
        val mx = (ax + bx) / 2; val my = (ay + by) / 2
        if ((cx - mx) * nx + (cy - my) * ny < 0) { nx = -nx; ny = -ny }
        return floatArrayOf(ax, ay, bx, by, nx, ny)
    }

    /** side [s] of [quad] cuts through print: print crosses both a line just inside and one just outside it */
    private fun sideCutsPrint(px: IntArray, w: Int, h: Int, quad: FloatArray, s: Int): Boolean {
        val e = side(w, h, quad, s) ?: return false
        val off = offset(w, h)
        val inside = changes(px, w, h, e[0], e[1], e[2], e[3], e[4] * off, e[5] * off)
        val outside = changes(px, w, h, e[0], e[1], e[2], e[3], -e[4] * off, -e[5] * off)
        return inside >= MIN_CHANGES && outside >= MIN_CHANGES
    }

    /** mean colour (r, g, b) along a line [d] pixels outside side [s]; null when it is mostly off the picture */
    private fun outsideColour(px: IntArray, w: Int, h: Int, quad: FloatArray, s: Int, d: Float): FloatArray? {
        val e = side(w, h, quad, s) ?: return null
        var r = 0L; var g = 0L; var b = 0L; var n = 0
        for (i in 0 until SAMPLES) {
            val t = 0.15f + 0.70f * i / (SAMPLES - 1)
            val x = (e[0] + (e[2] - e[0]) * t - e[4] * d).toInt(); val y = (e[1] + (e[3] - e[1]) * t - e[5] * d).toInt()
            if (x < 0 || y < 0 || x >= w || y >= h) continue
            val c = px[y * w + x]
            r += (c shr 16) and 255; g += (c shr 8) and 255; b += c and 255; n++
        }
        if (n < SAMPLES / 2) return null
        return floatArrayOf(r.toFloat() / n, g.toFloat() / n, b.toFloat() / n)
    }

    /**
     * 1.4.3 (owner 16.12.2026, VIKING CARE form with a turquoise header on a beige woven sofa): the live outline
     * stopped on the sharp line between the coloured header and the white part — its top side ran through the
     * header's print ("MITARBEITER", "KUNDE"), which a real paper edge never does. Every side of [quad] that cuts
     * print is moved outward along its two neighbouring sides (at most [maxGrow] of their length) until it no longer
     * cuts print and the line just beyond it has the colour of the background (sampled outside the neighbouring
     * sides). Returns the widened outline, or null when nothing changed. Paper only; pure pixel arithmetic.
     */
    fun extendPastPrint(px: IntArray, w: Int, h: Int, quad: FloatArray, maxGrow: Float = 0.6f): FloatArray? {
        if (w < 32 || h < 32 || quad.size != 8) return null
        val off = offset(w, h)
        var q = quad.copyOf()
        var changed = false
        for (s in 0 until 4) {
            if (!sideCutsPrint(px, w, h, q, s)) continue
            val a = s; val b = (s + 1) % 4; val pa = (s + 3) % 4; val pb = (s + 2) % 4
            // the background just outside the neighbouring sides (pa → a and b → pb)
            val background = listOfNotNull(outsideColour(px, w, h, q, pa, off * 3), outsideColour(px, w, h, q, b, off * 3))
            if (background.isEmpty()) continue
            var t = 0.02f
            var found: FloatArray? = null
            while (t <= maxGrow + 1e-4f) {
                val c = q.copyOf()
                c[2 * a] = q[2 * a] + (q[2 * a] - q[2 * pa]) * t; c[2 * a + 1] = q[2 * a + 1] + (q[2 * a + 1] - q[2 * pa + 1]) * t
                c[2 * b] = q[2 * b] + (q[2 * b] - q[2 * pb]) * t; c[2 * b + 1] = q[2 * b + 1] + (q[2 * b + 1] - q[2 * pb + 1]) * t
                if (c.any { it < 0f || it > 1f }) break
                if (!sideCutsPrint(px, w, h, c, s)) {
                    val beyond = outsideColour(px, w, h, c, s, off)
                    if (beyond != null && background.any { bg ->
                            kotlin.math.sqrt((0 until 3).sumOf { ((beyond[it] - bg[it]) * (beyond[it] - bg[it])).toDouble() }) < 30.0 }) {
                        found = c; break
                    }
                }
                t += 0.01f
            }
            if (found != null) { q = found; changed = true }
        }
        return if (changed) q else null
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
        // 1.4.3 (owner's sofa photos 16.12.2026): a woven blanket or sofa is as bright as paper and changes as often
        // as print. Paper is flat white between the marks: most samples lie close to the line's bright level
        // (measured 0.56–0.98 on paper, 0.17–0.27 on the sofa). A line that is not paper-like never counts as print.
        val sorted = lum.copyOf(n).also { it.sort() }
        val bright = sorted[n * 9 / 10]
        var flat = 0
        for (i in 0 until n) if (lum[i] >= bright - 14) flat++
        if (flat < n * 0.42f) return 0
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
            val inside = band(px, w, h, ax, ay, bx, by, -nx * d * 0.5f, -ny * d * 0.5f) ?: continue
            // 1.6.4 (owner's comparison 24.12.2026: a light sofa along the page): as bright as paper is not enough. Cloth is rough and
            // has another colour, and the new edge itself has to lie on paper too; otherwise half the way is tried
            fun paper(k: Float) = band(px, w, h, ax, ay, bx, by, nx * d * k, ny * d * k)?.let { it.light >= inside.light - 18 && it.dark < 0.04f &&
                it.rough <= inside.rough + 3f && kotlin.math.abs(it.tone - inside.tone) < 0.06f } == true
            val far = if (paper(0.6f) && paper(1.05f)) 1f else if (paper(0.3f) && paper(0.55f)) 0.5f else continue
            nx *= far; ny *= far
            out[2 * i] = (ax + nx * d).coerceIn(0f, 1f); out[2 * i + 1] = (ay + ny * d).coerceIn(0f, 1f)
            out[2 * j] = (bx + nx * d).coerceIn(0f, 1f); out[2 * j + 1] = (by + ny * d).coerceIn(0f, 1f)
            // the next side starts from the moved corner
            quad[2 * j] = out[2 * j]; quad[2 * j + 1] = out[2 * j + 1]
        }
        return out
    }

    /** mean luminance and share of dark pixels along a side shifted by (dx, dy) — normalized coordinates */
    private fun band(px: IntArray, w: Int, h: Int, ax: Float, ay: Float, bx: Float, by: Float, dx: Float, dy: Float): Band? {
        var sum = 0L; var n = 0; var dark = 0
        val lums = IntArray(SAMPLES); val tones = FloatArray(SAMPLES)
        for (k in 0 until SAMPLES) {
            val t = 0.08f + 0.84f * k / (SAMPLES - 1)
            val x = ((ax + (bx - ax) * t + dx) * w).toInt(); val y = ((ay + (by - ay) * t + dy) * h).toInt()
            if (x < 0 || y < 0 || x >= w || y >= h) continue
            val c = px[y * w + x]
            val l = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000
            tones[n] = (c and 255).toFloat() / ((c shr 16) and 255).coerceAtLeast(1); lums[n++] = l; sum += l
        }
        if (n < SAMPLES / 2) return null
        val mean = (sum / n).toInt()
        for (k in 0 until n) if (lums[k] < mean - 60 || lums[k] < 70) dark++
        val steps = IntArray(n - 2) { kotlin.math.abs(lums[it + 2] - lums[it]) }.also { it.sort() }; val tone = tones.copyOf(n).also { it.sort() }
        return Band(mean, dark.toFloat() / n, (steps[steps.size / 2] + steps[(steps.size - 1) / 2]) / 2f, tone[n / 2])
    }

    /** a line along a side: how bright, how much of it is dark, how much it changes from point to point, blue against red */
    private class Band(val light: Int, val dark: Float, val rough: Float, val tone: Float)
}
