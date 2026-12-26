package io.github.karlagathon.signumpdf.scan

/** 1.5.8, since 1.6.3 only the rules that are left of it: the back waits for the turn, and the sharper of two pictures stays. Pure (tested). */
object CarefulCard158 {
    /** the least time between the two sides */
    const val TURN = 1_500L
    /** nobody waits forever for a turn that was not seen */
    const val TURN_LONGEST = 4_000L
    /** corners that moved further than this: the paper is not lying still any more */
    const val MOVED = .05f

    fun moved(a: FloatArray?, b: FloatArray?): Float = if (a == null || b == null || a.size != b.size) 0f else a.indices.maxOf { kotlin.math.abs(a[it] - b[it]) }

    /** may the back be taken? [turned] = the card was seen moving or gone since the front */
    fun backMayCome(sinceFront: Long, turned: Boolean, pause: Long = TURN): Boolean = sinceFront >= pause && (turned || sinceFront >= maxOf(TURN_LONGEST, pause + TURN))

    /** the second picture counts only when it is really sharper and still shows the same side */
    fun better(first: Double, second: Double, sameSide: Boolean): Boolean = sameSide && second > first * 1.05
}
