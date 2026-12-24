package io.github.karlagathon.signumpdf.scan

/**
 * 1.6.3 (owner 24.12.2026: "blurred, and it takes long, above all when the light from outside is too strong"): until now the camera only
 * said "too bright" and waited, and a blurred card that lay still was never focused again. Now it helps itself: it takes light away step
 * by step, focuses again, and when nothing helps it takes the picture anyway. Pure (tested); nothing of the finished picture is changed.
 */
class Light163 {
    private var brightSince = 0L
    private var normalSince = 0L
    private var softSince = 0L
    private var changedAt = 0L
    private var focusedAt = 0L

    /** how much light is taken away, in thirds of a step of exposure: 0, -2, -4 */
    var less = 0
        private set

    /** [mean] = brightness of the found page 0..255, null = nothing found. True = [less] has changed */
    fun light(mean: Double?, now: Long): Boolean {
        if (mean == null) { brightSince = 0; normalSince = 0; return false }
        if (mean > GLARING) { normalSince = 0; if (brightSince == 0L) brightSince = now } else brightSince = 0
        if (mean < DIM) { if (normalSince == 0L) normalSince = now } else normalSince = 0
        val next = when {
            brightSince != 0L && now - brightSince >= 350 && now - changedAt >= 600 -> (less - 2).coerceAtLeast(-4)
            normalSince != 0L && now - normalSince >= 600 && now - changedAt >= 600 -> (less + 2).coerceAtMost(0)
            else -> less
        }
        if (next == less) return false
        less = next; changedAt = now; brightSince = 0; normalSince = 0; return true
    }

    /** a found page that stays blurred is focused again, not more often than every [AGAIN] */
    fun focus(blurred: Boolean, found: Boolean, now: Long): Boolean {
        if (!blurred || !found) { softSince = 0; return false }
        if (softSince == 0L) softSince = now
        if (now - softSince < 350 || focusedAt != 0L && now - focusedAt < AGAIN) return false
        focusedAt = now; softSince = 0; return true
    }

    fun reset() { less = 0; brightSince = 0; normalSince = 0; softSince = 0; changedAt = 0; focusedAt = 0 }

    companion object {
        const val GLARING = 232.0
        const val DIM = 105.0
        const val AGAIN = 1_600L
        /** too bright for so long although light was taken away: the picture is taken anyway */
        const val PATIENCE = 1_400L

        /** the steps of this camera for [thirds] of an exposure value */
        fun index(thirds: Int, step: Float, lower: Int): Int = if (step <= 0f) 0 else Math.round(thirds / 3f / step).coerceIn(lower.coerceAtMost(0), 0)
    }
}
