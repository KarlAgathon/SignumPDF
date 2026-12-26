package io.github.karlagathon.signumpdf.scan

/**
 * 1.7.8 (Leo, 26.12.2026: "it tears the card out of your hands"; nine of ten fronts were soft, the back was good): a card used to be taken after
 * half a second of rest and before the camera had focused; only the back had time, because the card has to be turned. Now a card that is ready first
 * gets the focus, and it has to lie still for a moment. A blurred picture or a reflection gets a little more time to go away. Nobody waits for
 * ever: after [Pace.longest] what rests is taken as it is, and after twice that in any case. Paper gets the same, only shorter. Pure (tested).
 */
class Calm178 {
    /** [calm] = how long it lies still, after the outline has come to rest (about half a second); [longest] = when it is taken anyway */
    enum class Pace(val calm: Long, val longest: Long) {
        FRONT(1_100L, 3_000L),
        /** the back had its time while it was turned */
        BACK(600L, 3_000L),
        PAPER(800L, 1_800L)
    }

    private var since = 0L
    private var seen = 0L
    private var calmSince = 0L
    private var askedAt = 0L
    private var asked = 0
    private var anchor: FloatArray? = null
    private var focused = false
    private var failed = false

    /** the last picture was taken because the time was up, not because all was well */
    var gaveUp = false
        private set
    /** how long the last card was calmed, for the diagnostics */
    var took = 0L
        private set

    /** the camera says that it has focused (or that it could not); [number] = which request */
    fun focus(number: Int, ok: Boolean) { if (number == asked) { focused = ok; failed = !ok } }

    /**
     * [wanted]: the camera would take the picture now. [soft]: blurred or with a reflection. [ask] starts the focus and gets the number of the request.
     * The answer is whether the picture may be taken.
     */
    fun may(wanted: Boolean, outline: FloatArray?, soft: Boolean, pace: Pace, now: Long, ask: (Int) -> Unit): Boolean {
        if (since != 0L && now - seen > FORGET) since = 0L
        if (!wanted || outline == null) return false
        seen = now
        fun again() { focused = false; failed = false; askedAt = now; asked++; ask(asked) }
        if (since == 0L) { since = now; calmSince = now; anchor = outline.copyOf(); gaveUp = false; again() }
        else if (CarefulCard158.moved(anchor, outline) > MOVED) { anchor = outline.copyOf(); calmSince = now; if (now - askedAt >= REFOCUS) again() }
        else if (failed && now - askedAt >= REFOCUS) again()
        val calm = now - calmSince
        val good = calm >= pace.calm && focused && !soft
        val late = (now - since >= pace.longest && calm >= LEAST) || now - since >= 2 * pace.longest
        if (!good && !late) return false
        gaveUp = !good; took = now - since; since = 0L
        return true
    }

    fun reset() { since = 0L }

    companion object {
        const val LEAST = 400L
        const val REFOCUS = 700L
        const val FORGET = 700L
        const val MOVED = .02f
    }
}
