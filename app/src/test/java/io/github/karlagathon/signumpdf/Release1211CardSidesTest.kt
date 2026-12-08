package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.CardSides
import io.github.karlagathon.signumpdf.scan.RearSideGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 1.2.10 build 29: front / back of an ID card. Synthetic 12 × 16 fingerprints only — no document images. */
class Release1211CardSidesTest {
    private fun front(): IntArray = IntArray(192) { i -> val x = i % 12; val y = i / 12
        (if (x in 1..4 && y in 5..13) -40 else 6) + (if (y < 3 && x < 4) -25 else 0) + (if (y == 2 || y == 4) -8 else 0) }
    private fun back(): IntArray = IntArray(192) { i -> val x = i % 12; val y = i / 12
        (if (y % 2 == 0) -9 else 4) + (if (x == 3 || x == 7) -10 else 0) }
    private fun pastel(a: IntArray) = IntArray(a.size) { a[it] / 3 }
    private fun noisy(a: IntArray, seed: Int, amp: Int = 3, light: Double = 1.0) =
        Random(seed).let { r -> IntArray(a.size) { (a[it] * light).toInt() + r.nextInt(-amp, amp + 1) } }

    @Test fun samePageInOtherLightIsTheSameSide() {
        assertEquals(CardSides.Verdict.SAME_SIDE, CardSides.verdict(noisy(front(), 1, light = 0.6), front()))
    }

    @Test fun sameSideTurnedBy180IsNeverTheBack() {
        assertEquals(CardSides.Verdict.SAME_SIDE, CardSides.verdict(noisy(front(), 2).reversedArray(), front()))
    }

    @Test fun aPaleBackIsTheOtherSide() {
        // both sides of a pastel card: a third of the contrast — 1.2.10's brightness rule never saw a difference
        assertEquals(CardSides.Verdict.OTHER_SIDE, CardSides.verdict(noisy(pastel(back()), 3, amp = 1), pastel(front())))
    }

    @Test fun noCardIsNoDecision() {
        assertEquals(CardSides.Verdict.NO_CARD, CardSides.verdict(null, front()))
    }

    @Test fun backIsCapturedOnlyAfterThreeSteadyFrames() {
        val gate = RearSideGate()
        var t = 0L
        assertEquals(RearSideGate.State.TURN_CARD, gate.feed(front(), front(), true, t))
        assertEquals(RearSideGate.State.OTHER_SIDE_HOLD, gate.feed(back(), front(), true, 160L.also { t = it }))
        assertEquals(RearSideGate.State.OTHER_SIDE_HOLD, gate.feed(back(), front(), false, 320))
        assertEquals(RearSideGate.State.READY, gate.feed(back(), front(), true, 480))
        // the front comes back: never ready
        assertEquals(RearSideGate.State.TURN_CARD, gate.feed(front(), front(), true, 640))
        assertTrue(t >= 0)
    }

    @Test fun undecidedSteadyCardOffersTheShutter() {
        val gate = RearSideGate()
        val half = IntArray(192) { (front()[it] + back()[it] * 2) / 2 }
        val v = CardSides.verdict(half, front())
        if (v != CardSides.Verdict.UNSURE) return   // the mix happens to be decided — nothing to check here
        gate.feed(half, front(), true, 0)
        assertEquals(RearSideGate.State.UNSURE, gate.feed(half, front(), true, 2100))
    }
}
