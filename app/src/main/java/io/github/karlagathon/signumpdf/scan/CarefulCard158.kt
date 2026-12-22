package io.github.karlagathon.signumpdf.scan

/**
 * 1.5.8 (owner 22.12.2026, "Pažljivo"): when an ID card is taken. Pure (tested). The outline, the full resolution, the cut and the
 * look of the picture are exactly those of 1.5.7 — only the moment is chosen better, and it can never get stuck.
 */
object CarefulCard158 {
    /** the longest wait for a sharp picture; after that it is taken as it was until now */
    const val LONGEST = 1_200L
    /** focusing may take this long */
    const val FOCUS = 800L
    /** the least time between the two sides */
    const val TURN = 1_500L
    /** nobody waits forever for a turn that was not seen */
    const val TURN_LONGEST = 4_000L
    /** below this a second picture is taken and the sharper of the two is kept (score of [Sharpness]) */
    const val SOFT = 150.0
    /** corners that moved further than this: the card is not lying still any more */
    const val MOVED = .05f

    enum class Wait { AGAIN, TAKE, STOP }

    /** while the frame fills: [sharp] = the live picture is sharp, [moved] = how far the corners moved since the start */
    fun next(since: Long, focused: Boolean, sharp: Boolean, seen: Boolean, moved: Float): Wait = when {
        moved > MOVED -> Wait.STOP
        !seen && since > 500 -> Wait.STOP
        focused && sharp && seen -> Wait.TAKE
        since >= LONGEST -> if (seen) Wait.TAKE else Wait.STOP
        else -> Wait.AGAIN
    }

    fun moved(a: FloatArray?, b: FloatArray?): Float = if (a == null || b == null || a.size != b.size) 0f else a.indices.maxOf { kotlin.math.abs(a[it] - b[it]) }

    /** may the back be taken? [turned] = the card was seen moving or gone since the front */
    fun backMayCome(sinceFront: Long, turned: Boolean): Boolean = sinceFront >= TURN && (turned || sinceFront >= TURN_LONGEST)

    /** the second picture counts only when it is really sharper and still shows the same side */
    fun better(first: Double, second: Double, sameSide: Boolean): Boolean = sameSide && second > first * 1.05
}
