package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.tan

/**
 * 1.6.3 (owner 24.12.2026: a bound contract, the corner turned over and other sheets looking out below): the corners then belong partly to
 * another sheet and the page comes out slanted, at the top more than at the bottom. The printed lines know better than the edge: their
 * slope is measured above, in the middle and below, and the upper and lower edge of the crop are turned until the lines lie level.
 * Pure (tested). Only when the lines are clear, only a little, and the caller takes it only when the result is really more level.
 */
object TextLevel163 {
    /** degrees; [sure] = how much the best angle stands out */
    class Slope(val angle: Float, val sure: Float)

    /** 1 = part of a letter; large things (pictures, stamps, table edges, holes) do not count */
    fun ink(px: IntArray, w: Int, h: Int): ByteArray {
        val lum = IntArray(px.size) { val c = px[it]; (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000 }
        val b = max(8, w / 38); val gw = (w + b - 1) / b; val gh = (h + b - 1) / b; val paper = IntArray(gw * gh); val hist = IntArray(256)
        for (gy in 0 until gh) for (gx in 0 until gw) {
            hist.fill(0); var n = 0
            for (y in gy * b until minOf(h, gy * b + b)) for (x in gx * b until minOf(w, gx * b + b)) { hist[lum[y * w + x]]++; n++ }
            var acc = 0; var v = 255; while (v > 0) { acc += hist[v]; if (acc * 5 >= n) break; v-- }; paper[gy * gw + gx] = v
        }
        val out = ByteArray(px.size); val left = w * 7 / 100; val right = w - w * 4 / 100; val top = h * 2 / 100; val low = h - h * 2 / 100
        for (y in top until low) { val fy = ((y + .5f) / b - .5f).coerceIn(0f, gh - 1f); val y0 = fy.toInt(); val y1 = minOf(gh - 1, y0 + 1); val ty = fy - y0
            for (x in left until right) { val fx = ((x + .5f) / b - .5f).coerceIn(0f, gw - 1f); val x0 = fx.toInt(); val x1 = minOf(gw - 1, x0 + 1); val tx = fx - x0
                val p = (paper[y0 * gw + x0] * (1 - tx) + paper[y0 * gw + x1] * tx) * (1 - ty) + (paper[y1 * gw + x0] * (1 - tx) + paper[y1 * gw + x1] * tx) * ty
                if (lum[y * w + x] < p.coerceAtLeast(30f) * .80f) out[y * w + x] = 1 } }
        // only what is as small as letters
        val seen = BooleanArray(px.size); val queue = IntArray(px.size); val tall = max(6, h * 3 / 100); val wide = max(12, w * 12 / 100)
        for (s in out.indices) if (out[s].toInt() == 1 && !seen[s]) {
            var head = 0; var tail = 0; queue[tail++] = s; seen[s] = true; var a = w; var c = 0; var d = h; var e = 0
            while (head < tail) { val i = queue[head++]; val x = i % w; val y = i / w; if (x < a) a = x; if (x > c) c = x; if (y < d) d = y; if (y > e) e = y
                for (dy in -1..1) for (dx in -1..1) { val nx = x + dx; val ny = y + dy; if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue; val j = ny * w + nx; if (out[j].toInt() == 1 && !seen[j]) { seen[j] = true; queue[tail++] = j } } }
            if (tail < 3 || e - d + 1 > tall || c - a + 1 > wide) for (k in 0 until tail) out[queue[k]] = 0
        }
        return out
    }

    /** the slope of the lines between two heights (0..1), null = too little text */
    fun slope(ink: ByteArray, w: Int, h: Int, from: Float, to: Float): Slope? {
        val y0 = (h * from).toInt(); val y1 = (h * to).toInt().coerceAtMost(h); var n = 0
        for (i in y0 * w until y1 * w) if (ink[i].toInt() == 1) n++
        if (n < w * .9f) return null
        val step = max(1, n / 24_000); val xs = FloatArray(n / step + 1); val ys = FloatArray(n / step + 1); var k = 0; var m = 0
        for (y in y0 until y1) for (x in 0 until w) if (ink[y * w + x].toInt() == 1) { if (m++ % step == 0 && k < xs.size) { xs[k] = x - w / 2f; ys[k] = (y - y0).toFloat(); k++ } }
        val pad = (w / 2f * tan(Math.toRadians(MOST.toDouble())).toFloat()).toInt() + 2; val rows = IntArray(y1 - y0 + 2 * pad + 2); val scores = FloatArray(STEPS)
        for (a in 0 until STEPS) { val t = tan(Math.toRadians((a * .25 - MOST))).toFloat(); rows.fill(0)
            for (i in 0 until k) rows[(ys[i] - xs[i] * t).roundToInt() + pad]++
            var sum = 0.0; for (i in 1 until rows.size) { val d = (rows[i] - rows[i - 1]).toDouble(); sum += d * d }; scores[a] = (sum / k).toFloat() }
        val best = scores.indices.maxBy { scores[it] }; val middle = scores.sorted()[STEPS / 2].coerceAtLeast(1e-6f)
        return Slope(best * .25f - MOST, scores[best] / middle)
    }

    class Level(val top: Float, val bottom: Float, val worst: Float)

    /** what the lines say about the whole page: the slope at its upper and lower edge, null = not clear enough */
    fun level(ink: ByteArray, w: Int, h: Int): Level? {
        val s = listOf(0f to .34f, .33f to .67f, .66f to 1f).map { slope(ink, w, h, it.first, it.second) }
        val good = s.withIndex().filter { val v = it.value; v != null && v.sure >= SURE && abs(v.angle) < MOST }
        if (good.size < 2) return null
        // a straight line through the slopes of the thirds
        val x = good.map { .17f + .33f * it.index }; val y = good.map { it.value!!.angle }; val mx = x.average().toFloat(); val my = y.average().toFloat()
        val k = x.indices.sumOf { ((x[it] - mx) * (y[it] - my)).toDouble() }.toFloat() / x.sumOf { ((it - mx) * (it - mx)).toDouble() }.toFloat()
        return Level((my - k * mx).coerceIn(-MOST, MOST), (my + k * (1 - mx)).coerceIn(-MOST, MOST), y.maxOf { abs(it) })
    }

    /** the new corners on the page itself (0..1, may lie a little outside), or null when it is level enough. [part] = how much of the turn */
    fun corners(l: Level, w: Int, h: Int, part: Float = 1f): FloatArray? {
        if (max(abs(l.top), abs(l.bottom)) < LEAST) return null
        fun shift(a: Float) = tan(Math.toRadians(a.toDouble())).toFloat() * w / 2 / h * part
        val t = shift(l.top); val b = shift(l.bottom)
        return floatArrayOf(0f, -t, 1f, t, 1f, 1 + b, 0f, 1 - b)
    }

    /** a point of the page (0..1) in the photo whose crop is [q] (0..1), through the same perspective as the crop itself; [aw] x [ah] = size of the photo */
    fun inPhoto(q: FloatArray, u: Float, v: Float, aw: Float, ah: Float): Pair<Float, Float> {
        val x = DoubleArray(4) { q[it * 2].toDouble() * aw }; val y = DoubleArray(4) { q[it * 2 + 1].toDouble() * ah }
        val dx1 = x[1] - x[2]; val dx2 = x[3] - x[2]; val sx = x[0] - x[1] + x[2] - x[3]; val dy1 = y[1] - y[2]; val dy2 = y[3] - y[2]; val sy = y[0] - y[1] + y[2] - y[3]
        val den = dx1 * dy2 - dx2 * dy1; val g = if (den == 0.0) 0.0 else (sx * dy2 - dx2 * sy) / den; val i = if (den == 0.0) 0.0 else (dx1 * sy - sx * dy1) / den
        val a = x[1] - x[0] + g * x[1]; val b = x[3] - x[0] + i * x[3]; val d = y[1] - y[0] + g * y[1]; val e = y[3] - y[0] + i * y[3]; val z = g * u + i * v + 1
        return ((a * u + b * v + x[0]) / z / aw).toFloat() to ((d * u + e * v + y[0]) / z / ah).toFloat()
    }

    /** the crop turned to the lines; the turn becomes smaller until every corner lies in the photo; null = nothing to do */
    fun crop(q: FloatArray, l: Level, w: Int, h: Int, photoW: Int, photoH: Int): FloatArray? {
        for (part in floatArrayOf(1f, .8f, .6f, .4f)) {
            val c = corners(l, w, h, part) ?: return null
            val out = FloatArray(8); for (i in 0..3) { val (x, y) = inPhoto(q, c[i * 2], c[i * 2 + 1], photoW.toFloat(), photoH.toFloat()); out[i * 2] = x; out[i * 2 + 1] = y }
            if (out.all { it.isFinite() && it >= -.002f && it <= 1.002f }) return FloatArray(8) { out[it].coerceIn(0f, 1f) }
        }
        return null
    }

    /** is the turned page really better: clearly more level, and nothing written was lost? */
    fun better(before: Level, after: Level?, inkBefore: Int, inkAfter: Int): Boolean = after != null && after.worst <= max(before.worst * .6f, .6f) && inkAfter >= inkBefore * .965f

    private const val MOST = 8f
    private const val STEPS = 65
    const val SURE = 5f
    const val LEAST = .8f
}
