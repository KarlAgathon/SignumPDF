package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.CarefulCard158
import io.github.karlagathon.signumpdf.scan.WhyWait163
import io.github.karlagathon.signumpdf.ui.scan.CARD_LEAST163
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.6.3: the old camera again, a card may be further away, and the report says why the camera waits. */
class Release163Test {
    /** 85.6 mm on 40 % of the short side of a 12 megapixel picture (3000 dots) */
    @Test fun aSmallerCardStillHasEnoughDots() { assertTrue(CARD_LEAST163 * 3000 / (85.6 / 25.4) >= 300); assertTrue("closer than before", CARD_LEAST163 < .45f) }

    @Test fun theBackWaitsForTheTurn() {
        assertFalse(CarefulCard158.backMayCome(900, true)); assertTrue(CarefulCard158.backMayCome(1_600, true))
        assertFalse(CarefulCard158.backMayCome(1_600, false)); assertTrue(CarefulCard158.backMayCome(4_000, false))
    }

    @Test fun aReasonIsSaidOnceAndOnlyWhenItLasts() {
        val w = WhyWait163()
        assertNull(w.feed("too_small", 0)); assertNull(w.feed("too_small", 1_900)); assertEquals("WAIT_TOO_SMALL", w.feed("too_small", 2_000)); assertNull("once", w.feed("too_small", 9_000))
        assertNull(w.feed("stability", 9_100)); assertNull("a new reason begins anew", w.feed("too_small", 10_000)); assertEquals("WAIT_TOO_SMALL", w.feed("too_small", 12_000))
        assertNull(w.feed("ready", 13_000)); assertNull("ready is no waiting", w.feed("ready", 19_000))
    }
}
