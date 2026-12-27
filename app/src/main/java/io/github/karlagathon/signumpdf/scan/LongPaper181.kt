package io.github.karlagathon.signumpdf.scan

import kotlin.math.hypot

/**
 * Labels, tickets and receipts (owner's video 27.12.2026: a label of 2.5 : 1 was outlined well for half a minute and never taken). Since 14.12.2026
 * nothing longer than 2.2 : 1 was taken by itself, because the white head of a form (6 : 1) had once passed for a page. Now a long paper is
 * taken as well when a finder of papers sees it, not only an edge; what is longer than [LONGEST] never. Ordinary pages are not concerned. Pure (tested).
 */
object LongPaper181 {
    const val PAGE = 2.2
    const val LONGEST = 4.5
    /** the finders take turns; one of them must have seen it so recently */
    const val SEEN = 1_500L

    /** long side : short side of an outline (0..1) in a picture of [w] to [h] */
    fun ratio(q: FloatArray, w: Float, h: Float): Double {
        fun d(a: Int, b: Int) = hypot(((q[a * 2] - q[b * 2]) * w).toDouble(), ((q[a * 2 + 1] - q[b * 2 + 1]) * h).toDouble())
        val wide = (d(0, 1) + d(3, 2)) / 2; val high = (d(0, 3) + d(1, 2)) / 2
        return maxOf(wide, high) / minOf(wide, high).coerceAtLeast(1e-6)
    }

    fun long(ratio: Double) = ratio > PAGE && ratio <= LONGEST

    /** may this shape not be taken? [since] = how long ago a finder of papers saw it */
    fun wrong(ratio: Double, since: Long): Boolean = ratio > LONGEST || ratio > PAGE && since > SEEN
}
