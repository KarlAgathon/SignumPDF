package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.Calm178
import io.github.karlagathon.signumpdf.scan.Speed178
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Leo 26.12.2026: the camera was too eager with cards */
class Calm178Test {
    private val card = floatArrayOf(.2f, .3f, .8f, .3f, .8f, .6f, .2f, .6f)
    private fun at(shift: Float) = FloatArray(8) { card[it] + shift }

    /** feeds a frame every 100 ms; the time of the picture, or -1 */
    private fun run(calm: Calm178, rest: Long = 1_100, longest: Long = 3_000, focusAfter: Long = 300, ok: (Int) -> Boolean = { true }, soft: (Long) -> Boolean = { false }, wanted: (Long) -> Boolean = { true }, where: (Long) -> Float = { 0f }): Long {
        var answer = 0L to 0
        for (t in 0L..20_000L step 100L) {
            if (answer.second != 0 && t >= answer.first) { calm.focus(answer.second, ok(answer.second)); answer = 0L to 0 }
            if (calm.may(wanted(t), at(where(t)), soft(t), rest, longest, 1_000 + t) { answer = (t + focusAfter) to it }) return t
        }
        return -1
    }

    @Test fun aQuietCardIsTakenAfterAGoodSecond() { val c = Calm178(); assertEquals(1_100L, run(c)); assertFalse(c.gaveUp); assertEquals(600L, run(Calm178(), 600)) }

    @Test fun paperIsQuickerButAlsoCalm() {
        assertEquals(800L, run(Calm178(), 800, 1_800)); assertEquals(1_800L, run(Calm178(), 800, 1_800, soft = { true }))
        assertEquals(1_300L, run(Calm178(), 800, 1_800, where = { t -> if (t < 500) t / 500f * .2f else .2f }))
    }

    @Test fun itWaitsForTheFocus() { assertEquals(1_800L, run(Calm178(), focusAfter = 1_800)); assertTrue(run(Calm178(), ok = { it > 1 }) in 1_100..1_300) }

    @Test fun aHandThatStillMovesStartsTheWaitAgain() { assertEquals(2_100L, run(Calm178(), where = { t -> if (t < 1_000) t / 1_000f * .3f else .3f })) }

    @Test fun aReflectionThatGoesAwayIsNotInThePicture() { assertEquals(2_000L, run(Calm178(), soft = { it < 2_000 })) }

    /** the owner's rule: the camera never waits for ever */
    @Test fun nobodyWaitsForEver() {
        val blurred = Calm178(); assertEquals(3_000L, run(blurred, soft = { true })); assertTrue(blurred.gaveUp)
        assertEquals(3_000L, run(Calm178(), ok = { false })); assertEquals(3_000L, run(Calm178(), focusAfter = 60_000))
        assertEquals(6_000L, run(Calm178(), where = { t -> (t / 100 % 2) * .1f }))
    }

    /** owner 26.12.2026: four steps; each is calmer than the one before, and also the slowest never waits for ever */
    @Test fun fourSpeeds() {
        var before = 0L
        for (v in Speed178.entries) { val t = run(Calm178(), v.calm, v.longest(true)) + Speed178.OUTLINE
            assertTrue("$v $t", t in v.rest * 100L..v.rest * 100L + 200 || v == Speed178.FAST && t <= 1_000); assertTrue(t > before && v.turn > 0); before = t
            assertTrue(run(Calm178(), v.calm, v.longest(false), soft = { true }) in v.calm..5_000L); assertTrue(run(Calm178(), v.calm, v.longest(true), where = { q -> (q / 100 % 2) * .1f }) in 0L..8_000L) }
        assertEquals(Speed178.SLOW, Speed178.of(null)); assertEquals(Speed178.SLOW, Speed178.of("SLOW")); assertEquals(Speed178.NORMAL, Speed178.of("NORMAL"))
        assertFalse(io.github.karlagathon.signumpdf.scan.CarefulCard158.backMayCome(2_500, true, Speed178.CALM.turn)); assertTrue(io.github.karlagathon.signumpdf.scan.CarefulCard158.backMayCome(3_100, true, Speed178.CALM.turn))
    }

    @Test fun aCardTakenAwayBeginsAnew() { assertEquals(3_100L, run(Calm178(), wanted = { it < 500 || it >= 2_000 })) }
}
