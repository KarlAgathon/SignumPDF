package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 1.7.8 (owner's letter on a white table, 26.12.2026): three corners were right and the fourth lay on the corner of the table, so the page
 * came out slanted. Opposite sides of a sheet run nearly the same way; when they do not, each corner in turn is taken as the wrong one: the
 * two sides that meet there are looked for again, starting from the good corners beside it, along the real edge of the paper. The new
 * corner is taken only when its two edges are clearly better to be seen than the old ones. Pure (tested).
 */
object FourthCorner178 {
    /** degrees between opposite sides from which on the outline is looked at again */
    const val ODD = 11.0

    private fun turn(a: Double, b: Double): Double { var d = Math.toDegrees(a - b); while (d > 180) d -= 360.0; while (d < -180) d += 360.0; return abs(d) }

    fun odd(q: FloatArray, aspect: Float): Boolean {
        fun way(a: Int, b: Int) = atan2((q[2 * b + 1] - q[2 * a + 1]).toDouble(), ((q[2 * b] - q[2 * a]) * aspect).toDouble())
        return q.size == 8 && (turn(way(0, 1), way(3, 2)) > ODD || turn(way(0, 3), way(1, 2)) > ODD)
    }

    /** [g] = brightness of the photo, w x h; [q] = top left, top right, bottom right, bottom left (0..1). null = leave it as it is */
    fun mend(g: IntArray, w: Int, h: Int, q: FloatArray): FloatArray? {
        val aspect = w.toFloat() / h
        if (!odd(q, aspect)) return null
        val x = DoubleArray(4) { q[2 * it] * (w - 1).toDouble() }; val y = DoubleArray(4) { q[2 * it + 1] * (h - 1).toDouble() }
        var best: FloatArray? = null; var most = 0.0
        for (i in 0..3) {
            val p = (i + 3) % 4; val n = (i + 1) % 4; val o = (i + 2) % 4
            // where it would be if the sheet were seen from straight above; the edge is looked for round that direction
            val a = edge(g, w, h, x[p], y[p], atan2(y[n] - y[o], x[n] - x[o]), hypot(x[n] - x[o], y[n] - y[o])) ?: continue
            val b = edge(g, w, h, x[n], y[n], atan2(y[p] - y[o], x[p] - x[o]), hypot(x[p] - x[o], y[p] - y[o])) ?: continue
            val c = cross(a, b) ?: continue
            if (c.first < 0 || c.second < 0 || c.first > w - 1 || c.second > h - 1) continue
            val r = q.copyOf(); r[2 * i] = (c.first / (w - 1)).toFloat(); r[2 * i + 1] = (c.second / (h - 1)).toFloat()
            if (!Patience178.sheet(r, aspect) || odd(r, aspect)) continue
            val old = min(seen(g, w, h, x[p], y[p], x[i], y[i]), seen(g, w, h, x[n], y[n], x[i], y[i])); val now = min(a.sure, b.sure)
            if (now > max(old * 1.35, LEAST) && now > most) { most = now; best = r }
        }
        return best
    }

    private class Ray(val x: Double, val y: Double, val way: Double, val sure: Double)

    private fun cross(a: Ray, b: Ray): Pair<Double, Double>? {
        val ax = cos(a.way); val ay = sin(a.way); val bx = cos(b.way); val by = sin(b.way); val d = ax * by - ay * bx
        if (abs(d) < .3) return null
        val t = ((b.x - a.x) * by - (b.y - a.y) * bx) / d
        return a.x + ax * t to a.y + ay * t
    }

    /** the clearest edge that begins near a point and runs about [way] */
    private fun edge(g: IntArray, w: Int, h: Int, x: Double, y: Double, way: Double, length: Double): Ray? {
        val out = max(3, w / 130); var best: Ray? = null
        for (s in -out..out) { val sx = x - sin(way) * s; val sy = y + cos(way) * s
            var a = -13.0
            while (a <= 13.0) { val t = way + Math.toRadians(a); val v = seen(g, w, h, sx, sy, sx + cos(t) * length * .88, sy + sin(t) * length * .88)
                if (best == null || v > best.sure) best = Ray(sx, sy, t, v); a += .25 } }
        return best?.takeIf { it.sure >= LEAST }
    }

    /** how clear an edge is along a line: the change of brightness across it, times the share of places where it goes the same way */
    private fun seen(g: IntArray, w: Int, h: Int, x0: Double, y0: Double, x1: Double, y1: Double): Double {
        val l = hypot(x1 - x0, y1 - y0); if (l < 20) return 0.0
        val nx = -(y1 - y0) / l; val ny = (x1 - x0) / l; val n = 60; var plus = 0; var minus = 0; var sum = 0.0; var all = 0
        for (k in 2 until n - 1) { val t = k / n.toDouble(); val px = x0 + (x1 - x0) * t; val py = y0 + (y1 - y0) * t
            fun at(d: Double): Int { val u = (px + nx * d).roundToInt(); val v = (py + ny * d).roundToInt(); return if (u < 0 || v < 0 || u >= w || v >= h) -1 else g[v * w + u] }
            val i = at(2.0); val o = at(-2.0); if (i < 0 || o < 0) return 0.0
            val d = i - o; all++; if (d >= 2) plus++ else if (d <= -2) minus++; sum += d.coerceIn(-25, 25) }
        return abs(sum / all) * max(plus, minus) / all
    }

    private const val LEAST = 2.5
}
