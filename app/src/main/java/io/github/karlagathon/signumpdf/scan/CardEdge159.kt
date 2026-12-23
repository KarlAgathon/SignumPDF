package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * 1.5.9 (owner 23.12.2026, two cards taken with Careful): the title printed near the edge has more contrast than the edge itself, so
 * the cut ran through its letters; on another card a thin strip of the rim stayed. Now, for Careful only, every straight line near the
 * outline is looked at and the four are taken that together have the shape of a real card, 85.6 x 54 mm. A title is no straight line
 * from end to end, and a frame, a shadow or a line that is printed on the card gives another shape. When no four lines fit, the answer
 * is null and the card is cut as it always was. Pure (tested); nothing here touches resolution, sharpness or colours.
 */
object CardEdge159 {
    const val CARD = 85.60 / 53.98
    /** how far the shape may be from a real card */
    const val SHAPE = .010
    /** share of the samples along a side that must lie on the line */
    const val STRAIGHT = .72f
    private const val SAMPLES = 33

    /** a straight line beside a side: distance from the side at its two ends (positive = inside), in pixels */
    internal class Line(val from: Double, val to: Double, val share: Float, val contrast: Double)

    /**
     * [near] = outline found until now (normalised, clockwise), [focal] = focal length in pixels of this picture.
     * The answer lies exactly on the edge, moved in by about 0.15 mm so that nothing of the rim is seen.
     */
    fun find(px: IntArray, w: Int, h: Int, near: FloatArray, focal: Double): FloatArray? {
        if (w < 200 || h < 200 || px.size < w * h || !CropGeometry.valid(near)) return null
        val p = Array(4) { doubleArrayOf(near[it * 2] * w.toDouble(), near[it * 2 + 1] * h.toDouble()) }
        val len = DoubleArray(4) { hypot(p[(it + 1) % 4][0] - p[it][0], p[(it + 1) % 4][1] - p[it][1]) }
        val long = max((len[0] + len[2]) / 2, (len[1] + len[3]) / 2); val mm = long / 85.6
        if (mm < 5 || abs(ln(long / min((len[0] + len[2]) / 2, (len[1] + len[3]) / 2) / CARD)) > .14) return null
        val sides = List(4) { lines(px, w, h, p[it], p[(it + 1) % 4], (5.0 * mm).toInt(), (3.5 * mm).toInt(), mm) }
        if (sides.any { it.isEmpty() }) return null
        class Fit(val pick: IntArray, val score: Double)
        val fits = ArrayList<Fit>()
        for (a in sides[0].indices) for (b in sides[1].indices) for (c in sides[2].indices) for (d in sides[3].indices) {
            val pick = intArrayOf(a, b, c, d); val q = corners(p, sides, pick) ?: continue
            val shape = ratio(q, w, h, focal); if (!shape.isFinite() || shape <= 0) continue
            val off = min(abs(ln(shape / CARD)), abs(ln(shape * CARD)))
            if (off > SHAPE) continue
            var s = -off * 120
            for (k in 0..3) sides[k][pick[k]].let { s += it.share + min(it.contrast, 60.0) / 120 }
            fits += Fit(pick, s)
        }
        var chosen = fits.maxByOrNull { it.score } ?: return null
        // a frame printed on the card may have the shape of a card too, or share a side with it: the card lies around it
        fun at(f: Fit, k: Int) = sides[k][f.pick[k]].let { (it.from + it.to) / 2 }
        fits.filter { f -> f.score > chosen.score - 1.0 && (0..3).all { at(f, it) <= at(chosen, it) + .3 * mm } && (0..3).sumOf { at(chosen, it) - at(f, it) } > mm }
            .maxByOrNull { it.score }?.let { chosen = it }
        val pick = chosen.pick
        // the rim of a thick card is seen as a second line right beside the edge: the inner one is the face of the card
        for (k in 0..3) { val now = sides[k][pick[k]]
            sides[k].withIndex().filter { (_, l) -> val m = (l.from + l.to - now.from - now.to) / 2; m > 0 && m < .6 * mm && abs(l.from - now.from) < .8 * mm && abs(l.to - now.to) < .8 * mm }
                .maxByOrNull { it.value.from + it.value.to }?.let { pick[k] = it.index } }
        val q = corners(p, sides, pick, .15 * mm) ?: return null
        return FloatArray(8) { (q[it / 2][it % 2] / (if (it % 2 == 0) w else h)).toFloat().coerceIn(0f, 1f) }.takeIf(CropGeometry::valid)
    }

    private fun corners(p: Array<DoubleArray>, sides: List<List<Line>>, pick: IntArray, inset: Double = 0.0): Array<DoubleArray>? {
        val l = Array(4) { k -> val a = p[k]; val b = p[(k + 1) % 4]; val n = hypot(b[0] - a[0], b[1] - a[1]); val nx = (a[1] - b[1]) / n; val ny = (b[0] - a[0]) / n
            val s = sides[k][pick[k]]; doubleArrayOf(a[0] + nx * (s.from + inset), a[1] + ny * (s.from + inset), b[0] + nx * (s.to + inset), b[1] + ny * (s.to + inset)) }
        return Array(4) { k -> val u = l[(k + 3) % 4]; val v = l[k]
            val dx = u[2] - u[0]; val dy = u[3] - u[1]; val ex = v[2] - v[0]; val ey = v[3] - v[1]; val det = dx * ey - dy * ex
            if (abs(det) < 1e-6) return null
            val t = ((v[0] - u[0]) * ey - (v[1] - u[1]) * ex) / det; doubleArrayOf(u[0] + t * dx, u[1] + t * dy) }
    }

    /** width : height of the real rectangle behind the four corners, seen with a camera of this focal length (tilt is taken out) */
    internal fun ratio(q: Array<DoubleArray>, w: Int, h: Int, focal: Double): Double {
        fun m(i: Int) = doubleArrayOf((q[i][0] - w / 2.0) / focal, (q[i][1] - h / 2.0) / focal, 1.0)
        fun cross(a: DoubleArray, b: DoubleArray) = doubleArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
        fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        val m1 = m(0); val m2 = m(1); val m3 = m(3); val m4 = m(2); val c = cross(m1, m4)
        val k2 = dot(c, m3) / dot(cross(m2, m4), m3); val k3 = dot(c, m2) / dot(cross(m3, m4), m2)
        val u = DoubleArray(3) { k2 * m2[it] - m1[it] }; val v = DoubleArray(3) { k3 * m3[it] - m1[it] }
        return sqrt(dot(u, u) / dot(v, v))
    }

    /** all straight lines near one side, at most five, the best supported first */
    private fun lines(px: IntArray, w: Int, h: Int, a: DoubleArray, b: DoubleArray, out: Int, into: Int, mm: Double): List<Line> {
        val len = hypot(b[0] - a[0], b[1] - a[1]); val tx = (b[0] - a[0]) / len; val ty = (b[1] - a[1]) / len; val nx = -ty; val ny = tx
        val n = out + into + 1; val wide = max(2, (mm * .25).toInt()); val step = 3
        // every sample: where the colour changes along the way from outside to inside
        val seen = ArrayList<Array<FloatArray>>()
        val peaks = List(SAMPLES) { j ->
            val at = (.09 + .82 * j / (SAMPLES - 1)) * len
            val col = Array(3) { FloatArray(n) }
            for (i in 0 until n) { var r = 0; var g = 0; var c = 0; var m = 0
                for (e in -wide..wide) { val x = (a[0] + tx * (at + e) + nx * (i - out)).toInt(); val y = (a[1] + ty * (at + e) + ny * (i - out)).toInt()
                    if (x < 0 || y < 0 || x >= w || y >= h) continue
                    val v = px[y * w + x]; r += v shr 16 and 255; g += v shr 8 and 255; c += v and 255; m++ }
                if (m == 0) { col[0][i] = Float.NaN } else { col[0][i] = r.toFloat() / m; col[1][i] = g.toFloat() / m; col[2][i] = c.toFloat() / m } }
            seen += col
            val change = DoubleArray(n)
            for (i in step until n - step) { var s = 0.0
                for (c in 0..2) { var x = 0f; var y = 0f; for (e in 1..step) { x += col[c][i - e]; y += col[c][i + e] }; s += abs(x - y) / step }
                change[i] = if (s.isNaN()) 0.0 else s / 3 }
            (step until n - step).filter { i -> change[i] >= 7 && (1..3).all { change[i] >= change[(i - it).coerceAtLeast(0)] && change[i] > change[(i + it).coerceAtMost(n - 1)] } }
                .map { i -> val l = change[i - 1]; val r = change[i + 1]; val den = l - 2 * change[i] + r
                    doubleArrayOf(i - out + (if (abs(den) < 1e-9) 0.0 else ((l - r) / (2 * den)).coerceIn(-.5, .5)), change[i]) }
                .sortedByDescending { it[1] }.take(7)
        }
        val near = max(1.6, .07 * mm); val found = ArrayList<Line>()
        fun t(j: Int) = .09 + .82 * j / (SAMPLES - 1)
        for (i in 0 until SAMPLES / 3 step 2) for (j in SAMPLES * 2 / 3 until SAMPLES step 2) for (u in peaks[i]) for (v in peaks[j]) {
            var slope = (v[0] - u[0]) / (t(j) - t(i)); if (abs(slope) > .045 * len) continue
            var start = u[0] - slope * t(i)
            var share = 0f; var contrast = 0.0
            for (turn in 0..1) {
                var sw = 0.0; var st = 0.0; var sd = 0.0; var stt = 0.0; var std = 0.0; contrast = 0.0
                for (k in 0 until SAMPLES) { val want = start + slope * t(k)
                    val hit = peaks[k].filter { abs(it[0] - want) <= near }.minByOrNull { abs(it[0] - want) } ?: continue
                    sw += 1; st += t(k); sd += hit[0]; stt += t(k) * t(k); std += t(k) * hit[0]; contrast += hit[1] }
                share = (sw / SAMPLES).toFloat(); if (share < STRAIGHT * .8f) break
                contrast /= sw; val den = sw * stt - st * st; if (den < 1e-9) break
                slope = (sw * std - st * sd) / den; start = (sd - slope * st) / sw
            }
            if (share >= STRAIGHT) found += Line(start, start + slope, share, contrast)
        }
        /** the same colour on both sides: a line printed on the card (or lying on the table), not its edge */
        fun printed(l: Line): Boolean {
            val d = (0..2).map { c -> val v = (0 until SAMPLES).mapNotNull { k -> val at = l.from + (l.to - l.from) * t(k) + out; val i = (at - 1.1 * mm).toInt(); val o = (at + 1.1 * mm).toInt()
                if (i < 0 || o >= n) null else (seen[k][c][i] - seen[k][c][o]).takeIf { it.isFinite() } }.sorted(); if (v.size < SAMPLES / 2) return false else abs(v[v.size / 2]) }
            return d.sum() / 3 < 6
        }
        val keep = ArrayList<Line>()
        for (l in found.sortedByDescending { it.share + min(it.contrast, 60.0) / 120 }) {
            // never deep into the card: rather the cut as it always was
            if ((l.from + l.to) / 2 > 1.8 * mm || printed(l)) continue
            if (keep.none { abs(it.from - l.from) < 2.5 * near && abs(it.to - l.to) < 2.5 * near }) keep += l
            if (keep.size == 6) break
        }
        return keep
    }
}
