package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 1.7.8 (owner's sheets 26.12.2026: every A4 page came out 7 to 12 % too short): a sheet photographed from an angle looks
 * shorter than it is. Its real proportions follow from the four corners and the focal length of the camera (the geometry of a
 * rectangle in one picture, Zhang and He 2002; own code). No model, a few dozen multiplications.
 */
object PageShape178 {
    private const val A4 = 1.41421356
    /** focal length of a phone's main camera as part of the picture's diagonal (24 mm of 43.3 mm) */
    private const val FOCAL = 24.0 / 43.27

    /** height divided by width of the sheet; null = the corners say nothing useful */
    fun ratio(q: FloatArray, width: Int, height: Int, focal: Double = FOCAL): Double? {
        if (q.size != 8 || width < 8 || height < 8) return null
        val f = focal * hypot(width.toDouble(), height.toDouble())
        fun corner(i: Int) = doubleArrayOf((q[2 * i] - .5) * width / f, (q[2 * i + 1] - .5) * height / f, 1.0)
        val m1 = corner(0); val m2 = corner(1); val m4 = corner(2); val m3 = corner(3) // m3 = below m1, m4 = opposite m1
        fun cross(a: DoubleArray, b: DoubleArray) = doubleArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
        fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        val d2 = dot(cross(m2, m4), m3); val d3 = dot(cross(m3, m4), m2)
        if (abs(d2) < 1e-9 || abs(d3) < 1e-9) return null
        val k2 = dot(cross(m1, m4), m3) / d2; val k3 = dot(cross(m1, m4), m2) / d3
        if (k2 !in .3..3.0 || k3 !in .3..3.0) return null
        val across = DoubleArray(3) { k2 * m2[it] - m1[it] }; val down = DoubleArray(3) { k3 * m3[it] - m1[it] }
        val r = sqrt(dot(down, down) / dot(across, across))
        return r.takeIf { it.isFinite() && it > .05 && it < 20 }
    }

    /**
     * Width and height of the straightened page. The sheet gets its real proportions; within 3 % of A4 it is A4. When the result
     * would be far from what the corners show (more than two fifths), the picture is not trusted and stays as before.
     */
    fun size(q: FloatArray, width: Int, height: Int): Pair<Int, Int> {
        fun side(a: Int, b: Int) = hypot((q[2 * a] - q[2 * b]) * width.toDouble(), (q[2 * a + 1] - q[2 * b + 1]) * height.toDouble())
        val w = max(side(0, 1), side(2, 3)).coerceAtLeast(2.0); val h = max(side(1, 2), side(3, 0)).coerceAtLeast(2.0)
        val plain = w.roundToInt() to h.roundToInt()
        var r = ratio(q, width, height) ?: return plain
        if (r / (h / w) !in .7..1.45) return plain
        if (abs(r / A4 - 1) < .03) r = A4 else if (abs(r * A4 - 1) < .03) r = 1 / A4
        // nothing is made smaller, the shorter side grows
        return if (w * r >= h) w.roundToInt() to (w * r).roundToInt() else (h / r).roundToInt() to h.roundToInt()
    }
}
