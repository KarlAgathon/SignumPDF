package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.CropDecision
import io.github.karlagathon.signumpdf.scan.PageTurnCapture
import io.github.karlagathon.signumpdf.scan.SteadyGate
import io.github.karlagathon.signumpdf.ui.scan.ScanKind
import io.github.karlagathon.signumpdf.ui.scan.guideQuad
import io.github.karlagathon.signumpdf.ui.scan.idDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** 1.2.7 (P0) — the ID-card scanner regressions reported on 07.12.2026, as unit tests (synthetic data only). */
class Release127ScannerTest {
    private fun rect(l: Float, t: Float, r: Float, b: Float) = floatArrayOf(l, t, r, t, r, b, l, b)

    @Test fun halfACardNeverWinsOverTheWholeCard() {
        val half = rect(0.50f, 0.40f, 0.80f, 0.60f)      // the bright right half under a lamp
        val card = rect(0.20f, 0.40f, 0.80f, 0.60f)      // the whole card around it
        val book = rect(0.05f, 0.10f, 0.95f, 0.95f)      // the book the card lies on
        val chosen = CropDecision.outermost(half, 1.0, listOf(half to 1.0, card to 0.7, book to 0.9))
        assertTrue("the card, not the half", abs(chosen[0] - 0.20f) < 0.02f && abs(chosen[2] - 0.80f) < 0.02f)
        // never the book under it
        val alone = CropDecision.outermost(card, 1.0, listOf(card to 1.0, book to 0.95))
        assertTrue(abs(alone[0] - 0.20f) < 0.001f)
        // a weak outline around it does not replace a strong one
        assertTrue(abs(CropDecision.outermost(half, 1.0, listOf(card to 0.3))[0] - 0.5f) < 0.001f)
    }

    @Test fun cardFlickerOnABusyBackgroundIsNotADuplicate() {
        val gate = PageTurnCapture()
        val front = IntArray(192) { (it % 24) - 12 }
        gate.captured(front)
        // the outline flickers away for a few frames on a red patterned book, the card stays: no second picture
        repeat(5) {
            repeat(4) { assertFalse(gate.canCapture(null, stable = false)) }
            repeat(3) { assertFalse(gate.canCapture(front, stable = true)) }
        }
        // hand shake is never "a new page" for an ID document (movingPage = false)
        val shaken = IntArray(192) { if (it < 20) front[it] + 30 else front[it] }
        repeat(10) { assertFalse(gate.canCapture(shaken, stable = true, movingPage = false)) }
        // the card turned over: clearly different for a few frames → the back is taken
        val back = IntArray(192) { 60 - (it % 40) * 3 }
        var taken = false
        repeat(6) { taken = taken || gate.canCapture(back, stable = true) }
        assertTrue(taken)
    }

    @Test fun idGateNeedsAStillOutlineButNotAPerfectlyStillHand() {
        val gate = SteadyGate(tolerance = 0.02f, holdMs = 800L, minFrames = 4)
        val card = rect(0.2f, 0.4f, 0.8f, 0.6f)
        var t = 1000L
        // jumping outline (detection hopping between card and half card): never ready
        repeat(20) { k -> gate.feed(if (k % 2 == 0) card else rect(0.5f, 0.4f, 0.8f, 0.6f), t); t += 160 }
        assertFalse(gate.ready)
        // a slight tremor (±0.5 %) for about a second: ready
        gate.reset()
        repeat(8) { k -> gate.feed(FloatArray(8) { card[it] + if (k % 2 == 0) 0.005f else -0.005f }, t); t += 160 }
        assertTrue(gate.ready)
    }

    @Test fun guideFrameHasTheShapeOfTheDocument() {
        val id = guideQuad(ScanKind.CARD, 3f / 4f)!!
        val idRatio = (id[2] - id[0]) * 3f / ((id[5] - id[1]) * 4f)       // back to pixels of a 3:4 picture
        assertEquals(85.6f / 54f, idRatio, 0.01f)
        val pass = guideQuad(ScanKind.PASSPORT, 3f / 4f)!!
        assertEquals(125f / 88f, (pass[2] - pass[0]) * 3f / ((pass[5] - pass[1]) * 4f), 0.01f)
        assertTrue("centred, inside the picture", id.all { it in 0.05f..0.95f })
        assertNull(guideQuad(ScanKind.DOCUMENT, 0.75f))
        assertTrue(ScanKind.CARD.idDocument && ScanKind.PASSPORT.idDocument && !ScanKind.BUSINESS.idDocument)
    }
}
