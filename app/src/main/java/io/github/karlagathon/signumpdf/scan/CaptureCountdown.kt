package io.github.karlagathon.signumpdf.scan

/**
 * Visible 3-2-1 before an automatic capture (1.2.3 item 01). It starts only while the page is ready (edges stable,
 * picture usable), shows 3, 2, 1 and fires once; any movement or loss of the edges resets it, so one steady page
 * gives exactly one capture. Pure and time-injected so it can be tested without a camera.
 */
class CaptureCountdown(private val stepMs: Long = 450, private val steps: Int = 3) {
    private var startedAt: Long? = null
    private var pausedAt: Long? = null
    private var shown = steps

    /** @return the number to show (3, 2, 1) or null, and whether to capture now */
    fun update(now: Long, ready: Boolean, temporaryQualityDip: Boolean = false): Pair<Int?, Boolean> {
        if (!ready) {
            val start = startedAt
            if (temporaryQualityDip && start != null) {
                val pause = pausedAt ?: now.also { pausedAt = it }
                if (now - pause <= stepMs) return shown to false
            }
            reset()
            return null to false
        }
        pausedAt?.let { pause ->
            val start = startedAt
            if (start != null && now - pause <= stepMs) {
                startedAt = start + now - pause
                pausedAt = null
            } else reset()
        }
        val s = startedAt ?: now.also { startedAt = it }
        val remaining = (steps - ((now - s) / stepMs).toInt()).coerceAtLeast(0)
        if (remaining < shown - 1) {
            // A slow frame can extend the countdown, but must never skip a visible number.
            shown--
            startedAt = now - (steps - shown) * stepMs
        } else shown = remaining
        if (shown == 0) { reset(); return null to true }
        return shown to false
    }

    fun reset() {
        startedAt = null
        pausedAt = null
        shown = steps
    }
}
