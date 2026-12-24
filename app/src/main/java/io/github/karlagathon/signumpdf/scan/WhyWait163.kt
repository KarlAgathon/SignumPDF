package io.github.karlagathon.signumpdf.scan

/**
 * 1.6.3 (owner's report 24.12.2026: 43 seconds between two sides, and the report did not say why): when the camera has a reason not to
 * take the picture for two seconds, that reason stands in the report once. Pure (tested); only the reason, nothing of the picture.
 */
class WhyWait163 {
    private var reason = ""
    private var since = 0L
    private var said = false

    /** the line for the report, or null */
    fun feed(now: String, at: Long): String? {
        if (now != reason) { reason = now; since = at; said = false; return null }
        if (said || at - since < LEAST || now !in TOLD) return null
        said = true
        return "WAIT_" + now.uppercase()
    }

    companion object {
        const val LEAST = 2_000L
        private val TOLD = setOf("looked_at", "too_small", "shape", "ambiguous", "stability", "duplicate_or_card_side", "awaiting_manual_or_new_frame", "geometry", "DARK", "BRIGHT", "BLURRED")
    }
}
