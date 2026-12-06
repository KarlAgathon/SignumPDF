package io.github.karlagathon.signumpdf.scan

/**
 * Visible 3-2-1 before an automatic capture (1.2.3 item 01). It starts only while the page is ready (edges stable,
 * picture usable), shows 3, 2, 1 and fires once; any movement or loss of the edges resets it, so one steady page
 * gives exactly one capture. Pure and time-injected so it can be tested without a camera.
 */
class CaptureCountdown(private val stepMs: Long = 450, private val steps: Int = 3) {
    private var startedAt: Long? = null

    /** @return the number to show (3, 2, 1) or null, and whether to capture now */
    fun update(now: Long, ready: Boolean): Pair<Int?, Boolean> {
        if (!ready) { startedAt = null; return null to false }
        val s = startedAt ?: now.also { startedAt = it }
        val step = ((now - s) / stepMs).toInt()
        if (step >= steps) { startedAt = null; return null to true }
        return (steps - step) to false
    }

    fun reset() { startedAt = null }
}
