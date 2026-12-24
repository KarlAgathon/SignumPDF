package io.github.karlagathon.signumpdf.scan

/**
 * 1.6.3 (owner's report 24.12.2026: 18 seconds for a sheet with others below it and a corner turned over; the outline jumped between two
 * sheets and never came to rest). The outline need not rest, the telephone has to: when it is held still over a paper for a moment, the
 * picture is taken; the corners are found on the photo itself afterwards. So that the same page is not taken again, the view must have
 * moved since the last picture and [same] (two grey pictures, width, height) must say that it is another page. Papers only, never cards.
 * Pure (tested); called from two threads.
 */
class Patient163(private val same: (IntArray, IntArray, Int, Int) -> Boolean) {
    private var last: IntArray? = null
    private var taken: IntArray? = null
    private var width = 0
    private var takenWidth = 0
    private var moved = true
    private var calmSince = 0L
    private var frames = 0
    private var found = 0
    private var askedAt = 0L
    @Volatile private var go = false

    val ready: Boolean get() = go

    /** one frame of the camera in grey, whether it is moving, whether any outline was found */
    fun feed(view: IntArray, w: Int, moving: Boolean, outline: Boolean, now: Long, rests: Boolean = false) {
        val before: IntArray
        synchronized(this) {
            last = view; width = w
            if (moving) { moved = true; rest(); return }
            if (calmSince == 0L) { rest(); calmSince = now }
            frames++; if (outline) found++
            if (go || !moved || now - calmSince < (if (rests) SOON else REST) || frames < (if (rests) 3 else 5) || found * 10 < frames * 7 || now - askedAt < AGAIN) return
            before = taken?.takeIf { it.size == view.size && takenWidth == w } ?: run { go = true; return }
            askedAt = now
        }
        // looking closely takes a moment, so nobody has to wait for it
        val other = !same(before, view, w, view.size / w)
        synchronized(this) { if (calmSince != 0L && taken === before) { if (other) go = true } }
    }

    private fun rest() { calmSince = 0; frames = 0; found = 0; go = false }

    @Synchronized fun captured() { taken = last; takenWidth = width; moved = false; rest() }

    @Synchronized fun reset() { taken = null; moved = true; rest() }

    companion object {
        const val REST = 1_300L
        /** 1.6.4: the outline rests as well */
        const val SOON = 450L
        const val AGAIN = 700L
    }
}
