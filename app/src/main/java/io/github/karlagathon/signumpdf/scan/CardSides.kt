package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * 1.2.10 build 29 — front / back of an ID card or passport (owner's report 08.12.2026: the back of a driving licence was in
 * view, but "Turn the card over" never went away and the back was never captured).
 *
 * Cause in 1.2.10: the back had to differ from the front by a fixed amount of brightness on the 12 × 16 page
 * fingerprint. Both sides of a pastel card are pale, so that amount was rarely reached; and the same side turned by
 * 180° did pass (a duplicate instead of the back).
 *
 * Now: the fingerprints of the rectified card are compared by normalized correlation (independent of light and
 * contrast), in both orientations. Synthetic check (see the release notes, build 29): same side incl. 180° — never taken as the
 * back; a real back — taken automatically in most cases, otherwise "unsure" and the shutter is offered.
 * Never certain: the user can always take the back by hand, or finish with "No back side".
 */
internal object CardSides {
    enum class Verdict { NO_CARD, SAME_SIDE, OTHER_SIDE, UNSURE }

    const val OTHER_BELOW = 0.45
    const val SAME_ABOVE = 0.70

    fun ncc(a: IntArray, b: IntArray): Double {
        if (a.size != b.size || a.isEmpty()) return 0.0
        val ma = a.average(); val mb = b.average()
        var ab = 0.0; var aa = 0.0; var bb = 0.0
        for (i in a.indices) { val x = a[i] - ma; val y = b[i] - mb; ab += x * y; aa += x * x; bb += y * y }
        val d = sqrt(aa * bb)
        return if (d > 0) ab / d else 0.0
    }

    /** the higher correlation of [scene] with [front] as it is and turned by 180° */
    fun similarity(scene: IntArray, front: IntArray): Double = max(ncc(scene, front), ncc(scene, front.reversedArray()))

    /** the 1.2.8 brightness rule, now required in both orientations */
    private fun brightnessDifferent(scene: IntArray, front: IntArray): Boolean {
        fun one(o: IntArray): Boolean {
            val changed = scene.indices.count { abs(scene[it] - o[it]) > 18 }
            val difference = scene.indices.sumOf { abs(scene[it] - o[it]) }
            return changed * 3 >= scene.size && difference > scene.size * 12
        }
        return one(front) && one(front.reversedArray())
    }

    fun verdict(scene: IntArray?, front: IntArray?): Verdict {
        if (scene == null || scene.isEmpty()) return Verdict.NO_CARD
        if (front == null || front.size != scene.size) return Verdict.OTHER_SIDE
        val s = similarity(scene, front)
        return when {
            s > SAME_ABOVE -> Verdict.SAME_SIDE
            s < OTHER_BELOW || brightnessDifferent(scene, front) -> Verdict.OTHER_SIDE
            else -> Verdict.UNSURE
        }
    }
}

/**
 * The back side, frame by frame: after the front is committed the camera waits for a different side; the back is
 * captured automatically only when the same verdict "other side" held for [needFrames] frames in a row and the
 * outline is steady. An undecided, steady card for [unsureMs] turns into [State.UNSURE] (the shutter is offered).
 */
internal class RearSideGate(private val needFrames: Int = 3, private val unsureMs: Long = 2000) {
    enum class State { TURN_CARD, OTHER_SIDE_HOLD, UNSURE, READY }

    var state = State.TURN_CARD
        private set
    private var otherFrames = 0
    private var unsureSince = 0L

    fun feed(scene: IntArray?, front: IntArray?, stable: Boolean, now: Long): State {
        val v = CardSides.verdict(scene, front)
        if (v == CardSides.Verdict.OTHER_SIDE) otherFrames++ else otherFrames = 0
        if (v == CardSides.Verdict.UNSURE) { if (unsureSince == 0L) unsureSince = now } else unsureSince = 0L
        state = when {
            v == CardSides.Verdict.OTHER_SIDE && otherFrames >= needFrames && stable -> State.READY
            v == CardSides.Verdict.OTHER_SIDE -> State.OTHER_SIDE_HOLD
            v == CardSides.Verdict.UNSURE && now - unsureSince >= unsureMs -> State.UNSURE
            v == CardSides.Verdict.UNSURE -> State.OTHER_SIDE_HOLD
            else -> State.TURN_CARD
        }
        return state
    }

    fun reset() { state = State.TURN_CARD; otherFrames = 0; unsureSince = 0L }
}
