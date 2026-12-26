package io.github.karlagathon.signumpdf.scan

/**
 * 1.7.6 (owner 26.12.2026: a cover with a black foot lost the foot with its web address): the outline stops where
 * white paper ends and a printed stripe begins. After the outline is decided, every side is looked at once more:
 *  1. a plain stripe as wide as the page that ends in one straight step is taken in;
 *  2. letters standing on that same ground just outside the outline are taken in.
 * The outline only ever grows. Nothing found = the outline is returned as it was. Corners are TL, TR, BR, BL in 0..1.
 */
object Stripe176 {
    private const val MAXF = .13

    fun extend(argb: IntArray, w: Int, h: Int, crop: FloatArray): FloatArray {
        require(argb.size == w * h && crop.size == 8)
        val pic = Pic(argb, w, h)
        val wide = words(pic, stripe(pic, crop))
        return if (spoils(crop, wide, w, h)) crop else wide
    }

    /**
     * 1.7.8 (owner's signatures on a dark chair, 26.12.2026: "first it is right, then it moves and shows the chair"): an outline that already has the
     * proportions of A4 and loses them by growing was the whole sheet; what was added is the table. Pure (tested).
     */
    internal fun spoils(before: FloatArray, after: FloatArray, w: Int, h: Int): Boolean {
        fun off(q: FloatArray): Double? = PageShape178.ratio(q, w, h)?.let { r -> Math.abs(maxOf(r, 1 / r) / 1.41421356 - 1) }
        val a = off(before) ?: return false; val b = off(after) ?: return false
        return a < .035 && b > .045 && b > a + .025
    }

    private class Pic(argb: IntArray, val w: Int, val h: Int) {
        val l = FloatArray(w * h); val a = FloatArray(w * h); val b = FloatArray(w * h)
        val gray = IntArray(w * h)
        /** 0 not looked at, 1 plain, 2 ink */
        private val ink = ByteArray(w * h)

        init {
            val lin = DoubleArray(256) { val c = it / 255.0; if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4) }
            fun f(t: Double) = if (t > 0.008856) Math.cbrt(t) else 7.787 * t + 16.0 / 116
            for (i in argb.indices) {
                val c = argb[i]; val r = c shr 16 and 255; val g = c shr 8 and 255; val bl = c and 255
                gray[i] = (r * 4899 + g * 9617 + bl * 1868 + 8192) shr 14
                val x = (0.412453 * lin[r] + 0.357580 * lin[g] + 0.180423 * lin[bl]) / 0.950456
                val y = 0.212671 * lin[r] + 0.715160 * lin[g] + 0.072169 * lin[bl]
                val z = (0.019334 * lin[r] + 0.119193 * lin[g] + 0.950227 * lin[bl]) / 1.088754
                val fy = f(y)
                val lightness = if (y > 0.008856) 116 * fy - 16 else 903.3 * y
                l[i] = Math.rint(lightness * 255 / 100).toFloat()
                a[i] = Math.rint(500 * (f(x) - fy) + 128).toFloat()
                b[i] = Math.rint(200 * (fy - f(z)) + 128).toFloat()
            }
        }

        /** bilinear; the picture's own edge is repeated outside */
        fun lab(x: Double, y: Double, out: FloatArray, at: Int) {
            val x0 = Math.floor(x).toInt(); val y0 = Math.floor(y).toInt()
            val fx = (x - x0).toFloat(); val fy = (y - y0).toFloat()
            val xa = x0.coerceIn(0, w - 1); val xb = (x0 + 1).coerceIn(0, w - 1)
            val ya = y0.coerceIn(0, h - 1) * w; val yb = (y0 + 1).coerceIn(0, h - 1) * w
            fun s(p: FloatArray) = (p[ya + xa] * (1 - fx) + p[ya + xb] * fx) * (1 - fy) + (p[yb + xa] * (1 - fx) + p[yb + xb] * fx) * fy
            out[at] = s(l); out[at + 1] = s(a); out[at + 2] = s(b)
        }

        /** a stroke: far from the median of its 11 x 11 neighbourhood */
        private fun isInk(x: Int, y: Int): Float {
            if (x < 0 || y < 0 || x >= w || y >= h) return 0f
            val i = y * w + x
            if (ink[i].toInt() == 0) {
                val v = gray[i]; var above = 0; var below = 0
                for (dy in -5..5) {
                    val row = (y + dy).coerceIn(0, h - 1) * w
                    for (dx in -5..5) { val n = gray[row + (x + dx).coerceIn(0, w - 1)]; if (n > v + 38) above++; if (n < v - 38) below++ }
                }
                ink[i] = if (above >= 61 || below >= 61) 2 else 1
            }
            return if (ink[i].toInt() == 2) 1f else 0f
        }

        fun inkAt(x: Double, y: Double): Float {
            val x0 = Math.floor(x).toInt(); val y0 = Math.floor(y).toInt()
            val fx = (x - x0).toFloat(); val fy = (y - y0).toFloat()
            return (isInk(x0, y0) * (1 - fx) + isInk(x0 + 1, y0) * fx) * (1 - fy) + (isInk(x0, y0 + 1) * (1 - fx) + isInk(x0 + 1, y0 + 1) * fx) * fy
        }
    }

    /** one side of the outline: its two ends and the directions in which the neighbouring sides run outwards */
    private class Side(p: DoubleArray, i: Int) {
        val ax = p[i * 2]; val ay = p[i * 2 + 1]
        val bx = p[(i + 1) % 4 * 2]; val by = p[(i + 1) % 4 * 2 + 1]
        val vax: Double; val vay: Double; val vbx: Double; val vby: Double; val length: Double

        init {
            val x1 = ax - p[(i + 3) % 4 * 2]; val y1 = ay - p[(i + 3) % 4 * 2 + 1]
            val x2 = bx - p[(i + 2) % 4 * 2]; val y2 = by - p[(i + 2) % 4 * 2 + 1]
            val n1 = Math.hypot(x1, y1); val n2 = Math.hypot(x2, y2)
            length = (n1 + n2) / 2
            vax = x1 / n1; vay = y1 / n1; vbx = x2 / n2; vby = y2 / n2
        }

        fun x(d: Double, t: Double) = (ax + vax * d) * (1 - t) + (bx + vbx * d) * t
        fun y(d: Double, t: Double) = (ay + vay * d) * (1 - t) + (by + vby * d) * t
    }

    private fun grow(out: DoubleArray, i: Int, s: Side, e: Double) {
        out[i * 2] += s.vax * e; out[i * 2 + 1] += s.vay * e
        out[(i + 1) % 4 * 2] += s.vbx * e; out[(i + 1) % 4 * 2 + 1] += s.vby * e
    }

    private fun corners(pic: Pic, crop: FloatArray) = DoubleArray(8) { crop[it].toDouble() * if (it % 2 == 0) pic.w else pic.h }
    private fun back(pic: Pic, p: DoubleArray) = FloatArray(8) { (p[it] / if (it % 2 == 0) pic.w else pic.h).toFloat().coerceIn(0f, 1f) }
    private fun spread(from: Double, to: Double, n: Int) = DoubleArray(n) { from + (to - from) * it / (n - 1) }

    private fun median(v: FloatArray, n: Int = v.size): Float {
        v.sort(0, n)
        return if (n % 2 == 1) v[n / 2] else (v[n / 2 - 1] + v[n / 2]) / 2
    }

    /** the middle colour of the samples [from] until [to] of [s] (three values each) */
    private fun colour(s: FloatArray, from: Int, to: Int): FloatArray {
        val n = to - from
        val v = FloatArray(n)
        return FloatArray(3) { c -> for (i in 0 until n) v[i] = s[(from + i) * 3 + c]; median(v) }
    }

    private fun far(s: FloatArray, at: Int, c: FloatArray): Double {
        val x = s[at] - c[0]; val y = s[at + 1] - c[1]; val z = s[at + 2] - c[2]
        return Math.sqrt((x * x + y * y + z * z).toDouble())
    }

    private fun stripe(pic: Pic, crop: FloatArray): FloatArray {
        val p = corners(pic, crop); val out = p.copyOf()
        val ts = spread(.06, .94, 110); val nt = ts.size
        for (i in 0..3) {
            val side = Side(p, i)
            if (side.length < 40) continue
            val first = -4
            val n = (MAXF * side.length).toInt() + 16 - first
            val s = FloatArray(n * nt * 3)
            for (j in 0 until n) for (k in 0 until nt) {
                val d = (first + j).toDouble()
                pic.lab(side.x(d, ts[k]), side.y(d, ts[k]), s, (j * nt + k) * 3)
            }
            // the step along the way out, per column
            val g = Array(n) { FloatArray(nt) }
            for (j in 3 until n - 3) for (k in 0 until nt) {
                val u = ((j + 3) * nt + k) * 3; val v = ((j - 3) * nt + k) * 3
                val x = s[u] - s[v]; val y = s[u + 1] - s[v + 1]; val z = s[u + 2] - s[v + 2]
                g[j][k] = Math.sqrt((x * x + y * y + z * z).toDouble()).toFloat()
            }
            val med = FloatArray(n) { median(g[it].copyOf()) }
            val steps = (0 until n).filter { j -> med[j] > 18 && (maxOf(0, j - 4)..minOf(n - 1, j + 4)).all { med[it] <= med[j] } }
            var best: Int? = null
            for (j in steps) {
                val e = first + j
                if (e < 7 || e > MAXF * side.length || j + 10 >= n) continue
                // the outline may stop a little before the stripe: paper left over is not part of it
                val start = steps.map { first + it }.filter { it < e - 9 && it <= 16 }.maxOfOrNull { it + 3 }?.coerceAtLeast(0) ?: 0
                val lo = start - first; val hi = e - 3 - first
                if (hi - lo < 4) continue
                val col = colour(s, lo * nt, hi * nt)
                var plain = 0
                for (q in lo * nt until hi * nt) if (far(s, q * 3, col) < 16) plain++
                var straight = 0
                for (k in 0 until nt) if ((j - 3..j + 3).maxOf { g[it][k] } > 18 * .8f) straight++
                val beyond = colour(s, (j + 4) * nt, minOf(n, j + 12) * nt)
                val diff = far(beyond, 0, col)
                // as wide as the page: just outside the page's sides the stripe's colour stops
                var own = 0; var asked = 0
                val one = FloatArray(3)
                var d = start + 1
                while (d < e - 3) {
                    for (t in doubleArrayOf(-.05, -.03, 1.03, 1.05)) {
                        pic.lab(side.x(d.toDouble(), t), side.y(d.toDouble(), t), one, 0); asked++
                        if (far(one, 0, col) < 16) own++
                    }
                    d += 2
                }
                if (sameAsTable(pic, side, col, e)) continue
                if (asked > 0 && plain > .6 * (hi - lo) * nt && straight > .8 * nt && diff > 20 && own < .35 * asked) best = e
            }
            best?.let { grow(out, i, side, it.toDouble()) }
        }
        return back(pic, out)
    }

    /** the "stripe" looks like what lies beside the page: a dark chair in uneven light is no printed foot (owner 26.12.2026) */
    private fun sameAsTable(pic: Pic, side: Side, col: FloatArray, e: Int): Boolean {
        val one = FloatArray(3)
        fun alike(ts: DoubleArray): Double {
            var same = 0; var all = 0; var d = -.12 * side.length
            while (d < e) { for (t in ts) { pic.lab(side.x(d, t), side.y(d, t), one, 0); all++; if (far(one, 0, col) < 26) same++ }; d += 3 }
            return same / all.coerceAtLeast(1).toDouble()
        }
        return alike(doubleArrayOf(-.04, -.06, -.09)) > .5 || alike(doubleArrayOf(1.04, 1.06, 1.09)) > .5
    }

    private fun words(pic: Pic, crop: FloatArray): FloatArray {
        val p = corners(pic, crop); val out = p.copyOf()
        val ts = spread(.08, .92, 160); val nt = ts.size
        for (i in 0..3) {
            val side = Side(p, i)
            if (side.length < 40) continue
            val max = MAXF * side.length
            val n = max.toInt() + 14 - 4
            val r = FloatArray(n) { j ->
                var sum = 0f
                for (t in ts) sum += pic.inkAt(side.x(4.0 + j, t), side.y(4.0 + j, t))
                sum / nt
            }
            val on = (0 until n).filter { r[it] > .035f && 4 + it < max }
            if (on.size < 4) continue
            val from = on[0]; var last = from
            for (j in on) { if (j - last <= 4) last = j else break }
            val height = last - from + 1
            val quiet = minOf(n, last + 14) - (last + 4)
            if (height < 5 || height > .06 * side.length || quiet < 6) continue
            if (median(r.copyOfRange(last + 4, last + 4 + quiet)) > .012f) continue
            // the letters stand on the very ground that begins at the outline: no other colour and no gap between
            val rows = minOf(n, last + 5)
            val s = FloatArray(maxOf(rows, 4) * nt * 3)
            for (j in 0 until maxOf(rows, 4)) for (k in 0 until nt) pic.lab(side.x(4.0 + j, ts[k]), side.y(4.0 + j, ts[k]), s, (j * nt + k) * 3)
            val ground = colour(s, 0, 4 * nt)
            if ((1 until rows step 2).any { far(colour(s, it * nt, (it + 1) * nt), 0, ground) > 16 }) continue
            grow(out, i, side, minOf((4 + from + 4 + last).toDouble(), max))
        }
        return back(pic, out)
    }
}
