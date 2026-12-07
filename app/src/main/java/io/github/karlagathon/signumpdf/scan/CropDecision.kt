package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs
import kotlin.math.hypot

/**
 * 1.2.6 S01 (P0): the crop of the captured photo must be the object the user saw outlined in the camera.
 *
 * The photo is analysed again at full resolution (more precise edges), but that second analysis can lock onto an
 * inner rectangle (the photo box of an ID card, a text block, one page of an open book) and cut content away. The
 * live outline is therefore the reference: the photo's crop is used only when it agrees with it; a smaller crop
 * (part of the object) is never accepted silently. Corners are normalized 0..1 (TL, TR, BR, BL), both upright.
 */
object CropDecision {
    data class Result(val corners: FloatArray?, val uncertain: Boolean, val source: String)

    fun area(q: FloatArray): Float {
        var s = 0f
        for (i in 0 until 4) { val j = (i + 1) % 4; s += q[2 * i] * q[2 * j + 1] - q[2 * j] * q[2 * i + 1] }
        return abs(s) / 2f
    }

    /** largest distance between matching corners */
    fun cornerShift(a: FloatArray, b: FloatArray): Float = (0 until 4).maxOf { hypot(a[2 * it] - b[2 * it], a[2 * it + 1] - b[2 * it + 1]) }

    /** share of [inner]'s corners that lie inside [outer] (with a small margin) */
    fun cornersInside(inner: FloatArray, outer: FloatArray, slop: Float = 0.02f): Int = (0 until 4).count { i ->
        val x = inner[2 * i]; val y = inner[2 * i + 1]
        var sign = 0
        var inside = true
        for (k in 0 until 4) {
            val ax = outer[2 * k]; val ay = outer[2 * k + 1]; val bx = outer[2 * ((k + 1) % 4)]; val by = outer[2 * ((k + 1) % 4) + 1]
            val len = hypot(bx - ax, by - ay).coerceAtLeast(1e-6f)
            val cross = ((bx - ax) * (y - ay) - (by - ay) * (x - ax)) / len
            val s = if (cross > slop) 1 else if (cross < -slop) -1 else 0
            if (s != 0) { if (sign == 0) sign = s else if (s != sign) inside = false }
        }
        inside
    }

    fun decide(capture: FloatArray?, live: FloatArray?): Result {
        if (live == null && capture == null) return Result(null, true, "none")
        if (live == null) return Result(capture, false, "capture")
        if (capture == null) return Result(live, false, "live")
        val ratio = area(capture) / area(live).coerceAtLeast(1e-6f)
        val shift = cornerShift(capture, live)
        return when {
            // both agree: the full-resolution edges are the more precise ones
            ratio in 0.88f..1.15f && shift <= 0.07f -> Result(capture, false, "capture")
            // the photo found only a part (inner box, one page): keep what the user saw
            ratio < 0.88f && cornersInside(capture, live) >= 3 -> Result(live, ratio < 0.45f, "live")
            // the photo found something larger around it (table edge, second sheet): keep what the user saw
            ratio > 1.15f && cornersInside(live, capture) >= 3 -> Result(live, false, "live")
            // they disagree in another way: never guess — show the whole photo with editable corners
            else -> Result(live, true, "disagree")
        }
    }
}
