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

    /** A shape that triggered a search for a wider outline can still be the entire page. */
    internal fun confirmedOuterBoundary(result: Result, live: FloatArray?, supportedSides: Int): Boolean =
        live != null && result.source == "capture" && !result.uncertain && supportedSides >= 3

    /**
     * beta.27: exactly one side of [capture] lies further out than [live] by at most 15 % of the page size, and the
     * two other corners agree within [maxShift]. A whole background strip (blanket, table) is far more than that.
     */
    internal fun oneSideExtension(capture: FloatArray, live: FloatArray, maxShift: Float): Boolean {
        val limit = kotlin.math.sqrt(area(live)) * 0.15f
        val cx = (0..3).map { live[it * 2] }.average().toFloat(); val cy = (0..3).map { live[it * 2 + 1] }.average().toFloat()
        fun shift(i: Int) = hypot(capture[2 * i] - live[2 * i], capture[2 * i + 1] - live[2 * i + 1])
        fun outward(i: Int) = hypot(capture[2 * i] - cx, capture[2 * i + 1] - cy) >= hypot(live[2 * i] - cx, live[2 * i + 1] - cy)
        return (0..3).count { side ->
            val a = side; val b = (side + 1) % 4
            val others = (0..3).filter { it != a && it != b }
            others.all { shift(it) <= maxShift } && listOf(a, b).all { outward(it) && shift(it) <= limit } &&
                listOf(a, b).any { shift(it) > maxShift }
        } == 1
    }

    fun decide(capture: FloatArray?, live: FloatArray?): Result {
        if (live == null && capture == null) return Result(null, true, "none")
        if (live == null) return Result(capture, false, "capture")
        if (capture == null) return Result(live, false, "live")
        val ratio = area(capture) / area(live).coerceAtLeast(1e-6f)
        val shift = cornerShift(capture, live)
        val maxShift = (kotlin.math.sqrt(area(live)) * 0.10f).coerceIn(0.015f, 0.055f)
        return when {
            // both agree: the full-resolution edges are the more precise ones
            ratio in 0.88f..1.15f && shift <= maxShift -> Result(capture, false, "capture")
            // the photo found only a part (inner box, one page): keep what the user saw
            ratio < 0.88f && cornersInside(capture, live, maxShift / 2) >= 3 -> Result(live, ratio < 0.45f, "live")
            // beta.27 (owner 14.12.2026, form cut above its last line): the live outline stopped on a line inside
            // the page; the photo moves ONE side a little further out to the real paper edge and agrees elsewhere
            ratio > 1.0f && oneSideExtension(capture, live, maxShift) -> Result(capture, false, "capture")
            // the photo found something larger around it (table edge, second sheet): keep what the user saw
            ratio > 1.15f && cornersInside(live, capture, maxShift / 2) >= 3 -> Result(live, false, "live")
            // they disagree in another way: never guess — show the whole photo with editable corners
            else -> Result(live, true, "disagree")
        }
    }

    /**
     * 1.2.7 (P0, "only half the ID card"): an inner rectangle — the bright half of a card under a lamp, the photo
     * box, a hologram, a text block — can have crisper sides than the object around it. When a candidate fully
     * contains the winner, is clearly larger (at most ~2.8×: a half card → the card, never the book under it) and
     * is reasonably well supported, the whole object is taken.
     */
    fun outermost(winner: FloatArray, best: Double, candidates: List<Pair<FloatArray, Double>>): FloatArray {
        val area = CropDecision.area(winner)
        val outer = candidates.filter { (q, score) ->
            // larger, but not the table or the book the object lies on (that is many times larger)
            score >= best * 0.55 && CropDecision.area(q) in area * 1.22f..area * 2.8f && CropDecision.cornersInside(winner, q, 0.01f) == 4
        }.maxByOrNull { CropDecision.area(it.first) } ?: return winner
        val q = outer.first
        val cx = (q[0] + q[2] + q[4] + q[6]) / 4; val cy = (q[1] + q[3] + q[5] + q[7]) / 4
        return FloatArray(8) { i -> val c = if (i % 2 == 0) cx else cy; (c + (q[i] - c) * 1.012f).coerceIn(0f, 1f) }
    }


    /**
     * 1.4.3 (owner 16.12.2026, two sheets side by side): should the Auto-detect edges outline [edges] replace the
     * automatic [crop]? Only when the automatic crop cuts print or is [uncertain], and the outline itself cuts no
     * print; an uncertain crop that cuts nothing is only replaced by an outline of similar size (never a text block).
     * [full] marks a crop that is the whole photo (never "cuts print"). Pure pixel arithmetic, tested on the JVM.
     */
    fun preferAutoDetect(px: IntArray, w: Int, h: Int, crop: FloatArray, edges: FloatArray, uncertain: Boolean, full: Boolean = false): Boolean {
        val cutCrop = if (full) 0 else CropCheck.sidesCuttingPrint(px, w, h, crop)
        if (cutCrop == 0 && !uncertain) return false
        if (CropCheck.sidesCuttingPrint(px, w, h, edges) > 0) return false
        if (cutCrop == 0 && (area(edges) < area(crop) * 0.5f ||
                (cornersInside(edges, crop, 0.01f) == 4 && area(edges) < area(crop) * 0.9f))) return false
        return true
    }
}
