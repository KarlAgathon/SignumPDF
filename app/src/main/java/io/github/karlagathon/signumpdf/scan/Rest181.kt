package io.github.karlagathon.signumpdf.scan

/**
 * Papers (Leo's documents on a patterned table cloth, 27.12.2026). Since the four speeds came (26.12.2026) the outline that rested was made to
 * wait, but at the quick steps the very frame in which it jumped to the cloth took the picture at once, with that wrong outline; at the calm
 * steps every small jump started the focus and the wait again until the time was up. Now it is the other way round: the picture is taken
 * while the outline rests; one odd frame neither ends the wait nor takes the picture; the camera focuses once, before it. Nobody waits for
 * ever: a paper whose outline never comes to rest is taken with the middle of the last outlines. Cards keep [Calm178]. Pure (tested).
 */
class Rest181 {
    private val recent = ArrayDeque<FloatArray>()
    private var since = 0L
    private var seen = 0L
    private var restSince = 0L
    private var restedAt = 0L
    private var anchor: FloatArray? = null
    private var askedAt = 0L
    private var asked = 0
    private var focused = false
    private var failed = false

    /** the last picture was taken because the time was up */
    var gaveUp = false
        private set
    /** how long the last paper waited, for the diagnostics */
    var took = 0L
        private set

    /** every frame of a paper: the outline the finders gave, null = none */
    fun see(outline: FloatArray?) {
        if (outline == null || outline.size != 8) { recent.clear(); return }
        recent.addLast(outline.copyOf()); while (recent.size > KEEP) recent.removeFirst()
    }

    /** where the paper is while the outline does not rest: a single jump to another place does not count */
    val outline: FloatArray? get() = if (recent.isEmpty()) null else FloatArray(8) { c -> val v = FloatArray(recent.size) { recent[it][c] }; v.sort(); v[(v.size - 1) / 2] }

    fun focus(number: Int, ok: Boolean) { if (number == asked) { focused = ok; failed = !ok } }

    /**
     * [wanted]: the camera would take the picture now. [resting]: the outline rests. [smooth]: that outline. [soft]: blurred, with a reflection, or no
     * shape a sheet can have. [rest], [longest]: see [Speed178]. [ask] starts the focus. The answer is whether the picture may be taken.
     */
    fun may(wanted: Boolean, resting: Boolean, smooth: FloatArray?, soft: Boolean, rest: Long, longest: Long, now: Long, ask: (Int) -> Unit): Boolean {
        if (since != 0L && now - seen > FORGET) reset()
        if (resting && since != 0L) {
            if (restSince == 0L || now - restedAt > GAP || CarefulCard158.moved(anchor, smooth) > ELSEWHERE) { restSince = now; anchor = smooth?.copyOf() }
            restedAt = now
        }
        if (!wanted || smooth == null) return false
        seen = now
        fun again() { focused = false; failed = false; askedAt = now; asked++; ask(asked) }
        if (since == 0L) { since = now; gaveUp = false; if (resting) { restSince = now; restedAt = now; anchor = smooth.copyOf() }; again() }
        else if (failed && now - askedAt >= REFOCUS) again()
        val sharp = focused || now - askedAt >= REFOCUS
        val calm = if (resting && restSince != 0L) now - restSince else -1L
        val good = calm >= rest && sharp && !soft
        val late = resting && sharp && now - since >= longest || now - since >= longest + MORE
        if (!good && !late) return false
        gaveUp = !good; took = now - since; reset()
        return true
    }

    fun reset() { since = 0L; restSince = 0L; restedAt = 0L; anchor = null }

    companion object {
        const val KEEP = 7
        const val MORE = 3_000L
        /** a camera that never answers is not waited for longer than this */
        const val REFOCUS = 1_500L
        const val FORGET = 1_500L
        /** the outline may be lost for so long without the wait starting again */
        const val GAP = 1_200L
        const val ELSEWHERE = .06f
    }
}
