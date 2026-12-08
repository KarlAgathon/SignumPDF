package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.CardBoundary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** 1.2.10 build 29: outer card boundary on a busy background. Synthetic geometry only — no document images. */
class Release1211CardBoundaryTest {
    private fun rect(l: Float, t: Float, r: Float, b: Float) = floatArrayOf(l, t, r, t, r, b, l, b)
    private fun p(x: Double, y: Double) = doubleArrayOf(x, y)

    @Test fun aCutTopLeftCornerIsCompletedToTheRealCorner() {
        // card 100..600 × 330..650, the contour cuts the top-left corner from (100,400) to (240,330)
        val pentagon = listOf(p(100.0, 400.0), p(240.0, 330.0), p(600.0, 330.0), p(600.0, 650.0), p(100.0, 650.0))
        val quads = CardBoundary.complete(pentagon)
        assertEquals(1, quads.size)
        val corner = quads[0].minBy { it[0] + it[1] }
        assertEquals(100.0, corner[0], 0.5); assertEquals(330.0, corner[1], 0.5)
    }

    @Test fun aLongEdgeIsNeverTreatedAsACutCorner() {
        // a real pentagon (house shape): the shortest edge is far longer than a cut corner
        val house = listOf(p(0.0, 300.0), p(250.0, 0.0), p(500.0, 300.0), p(500.0, 600.0), p(0.0, 600.0))
        assertTrue(CardBoundary.complete(house).isEmpty())
    }

    @Test fun theCardWinsOverItsOwnPhotoBox() {
        val photo = CardBoundary.Candidate(rect(0.15f, 0.40f, 0.30f, 0.58f), 0.56, 0.036, 1.28, 1.0)
        val card = CardBoundary.Candidate(rect(0.06f, 0.30f, 0.94f, 0.72f), 0.42, 0.30, 1.6, 0.34)
        assertTrue(CardBoundary.outer(listOf(photo, card)) === card)
    }

    @Test fun aWeakSlightlyLargerOutlineDoesNotReplaceAGoodOne() {
        val card = CardBoundary.Candidate(rect(0.2f, 0.35f, 0.8f, 0.62f), 0.73, 0.16, 1.6, 1.0)
        val withShadow = CardBoundary.Candidate(rect(0.17f, 0.33f, 0.83f, 0.66f), 0.46, 0.22, 1.55, 0.79)
        assertTrue(CardBoundary.outer(listOf(card, withShadow)) === card)
    }

    @Test fun aSheetUnderTheCardNeverWins() {
        val card = CardBoundary.Candidate(rect(0.35f, 0.42f, 0.65f, 0.55f), 0.70, 0.04, 1.6, 1.0)
        val sheet = CardBoundary.Candidate(rect(0.05f, 0.05f, 0.95f, 0.95f), 0.60, 0.81, 1.0, 0.9)
        assertTrue(CardBoundary.outer(listOf(card, sheet)) === card)
    }

    @Test fun containsNeedsTheInnerOutlineInside() {
        assertTrue(CardBoundary.contains(rect(0f, 0f, 1f, 1f), rect(0.2f, 0.2f, 0.4f, 0.4f)))
        assertFalse(CardBoundary.contains(rect(0f, 0f, 0.5f, 0.5f), rect(0.3f, 0.3f, 0.8f, 0.8f)))
        assertEquals(0.25, CardBoundary.area(listOf(p(0.0, 0.0), p(0.5, 0.0), p(0.5, 0.5), p(0.0, 0.5))), 1e-9)
    }
}
