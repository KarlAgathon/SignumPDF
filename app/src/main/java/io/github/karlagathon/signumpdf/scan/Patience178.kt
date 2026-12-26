package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * 1.7.8 (owner's video 26.12.2026: a white poster on a white board; the outline stood across it like a kite, turned green and the
 * picture was taken). When everything is ready but the outline cannot be a sheet, the camera looks for [LIMIT] ms more, in case a
 * better outline comes. After that the picture is taken whatever the outline is (owner: "or it would wait for ever"). An outline that
 * looks like a sheet never waits. The finders themselves are not touched. Papers only. Pure (tested).
 */
class Patience178 {
    private var since = 0L
    private var seen = 0L
    /** the last picture was taken although the outline was odd */
    var gaveUp = false
        private set

    /** [wanted]: the camera would take the picture now. The answer is whether it may */
    fun may(wanted: Boolean, outline: FloatArray?, aspect: Float, now: Long): Boolean {
        if (since != 0L && now - seen > FORGET) since = 0L
        if (!wanted) return false
        seen = now
        if (outline == null || sheet(outline, aspect)) { gaveUp = false; since = 0L; return true }
        if (since == 0L) since = now
        if (now - since < LIMIT) return false
        gaveUp = true; since = 0L
        return true
    }

    companion object {
        const val LIMIT = 1_000L
        const val FORGET = 2_500L

        /** could these corners (top left, top right, bottom right, bottom left, 0..1) be a sheet seen by a phone? [aspect] = width / height of the picture */
        fun sheet(q: FloatArray, aspect: Float): Boolean {
            if (q.size != 8) return false
            fun x(i: Int) = q[(i % 4) * 2] * aspect
            fun y(i: Int) = q[(i % 4) * 2 + 1]
            val side = FloatArray(4) { hypot(x(it + 1) - x(it), y(it + 1) - y(it)) }
            if (side.any { it < .05f }) return false
            // every corner between 62 and 118 degrees
            for (i in 0..3) {
                val a = atan2(y(i + 3) - y(i), x(i + 3) - x(i)); val b = atan2(y(i + 1) - y(i), x(i + 1) - x(i))
                var turn = Math.toDegrees((a - b).toDouble()); while (turn < 0) turn += 360.0; if (turn > 180) turn = 360 - turn
                if (turn !in 62.0..118.0) return false
            }
            // opposite sides not too different, and it does not stand on one corner
            if (maxOf(side[0], side[2]) > 1.7f * minOf(side[0], side[2]) || maxOf(side[1], side[3]) > 1.7f * minOf(side[1], side[3])) return false
            for (i in 0..3) {
                var lean = Math.toDegrees(atan2(y(i + 1) - y(i), x(i + 1) - x(i)).toDouble()); while (lean > 45) lean -= 90.0; while (lean < -45) lean += 90.0
                if (abs(lean) > 26) return false
            }
            return true
        }
    }
}
