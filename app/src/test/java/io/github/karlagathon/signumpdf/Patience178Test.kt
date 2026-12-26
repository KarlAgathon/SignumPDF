package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.Patience178
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.7.8: an odd outline is given one more second; the picture is always taken in the end */
class Patience178Test {
    private val page = floatArrayOf(.15f, .2f, .84f, .18f, .9f, .85f, .1f, .87f)
    /** the outline of the owner's video: a kite across the lower half of the poster */
    private val kite = floatArrayOf(.55f, .46f, .69f, .67f, .48f, .78f, .16f, .58f)
    private val a = .75f

    @Test fun aSheetIsTakenAtOnce() {
        assertTrue(Patience178().may(true, page, a, 1000)); assertFalse(Patience178().may(false, page, a, 1000)); assertTrue(Patience178().may(true, null, a, 1000))
    }
    @Test fun aKiteWaitsOneSecondAndIsTakenThen() {
        val p = Patience178(); var taken = -1L
        for (t in 5000L..9000L step 100) if (taken < 0 && p.may(true, kite, a, t)) taken = t
        assertEquals(6000L, taken); assertTrue(p.gaveUp)
    }
    @Test fun aBetterOutlineEndsTheWait() {
        val p = Patience178(); assertFalse(p.may(true, kite, a, 5000)); assertFalse(p.may(true, kite, a, 5300)); assertTrue(p.may(true, page, a, 5400)); assertFalse(p.gaveUp)
    }
    @Test fun aFlickeringOutlineDoesNotStartTheWaitAnew() {
        val p = Patience178(); var taken = -1L
        for (t in 5000L..12000L step 100) if (taken < 0 && p.may((t / 300) % 2 == 0L, kite, a, t)) taken = t
        assertTrue("$taken", taken in 5900L..6700L)
    }
    @Test fun sheetsSeenFromAnAngleAreSheets() {
        assertTrue(Patience178.sheet(page, a))
        assertTrue("from below", Patience178.sheet(floatArrayOf(.2f, .2f, .8f, .2f, .95f, .85f, .05f, .85f), a))
        assertTrue("turned a little", Patience178.sheet(floatArrayOf(.25f, .12f, .92f, .25f, .75f, .88f, .08f, .75f), a))
        assertTrue("lying", Patience178.sheet(floatArrayOf(.05f, .35f, .95f, .34f, .94f, .8f, .06f, .81f), a))
        assertTrue("a receipt", Patience178.sheet(floatArrayOf(.4f, .05f, .6f, .05f, .61f, .95f, .39f, .95f), a))
        assertFalse(Patience178.sheet(kite, a))
        assertFalse("three corners in a line", Patience178.sheet(floatArrayOf(.43f, .8f, .65f, .8f, .65f, .95f, .16f, .95f), a))
    }
}
