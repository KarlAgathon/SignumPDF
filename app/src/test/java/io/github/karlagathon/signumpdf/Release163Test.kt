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

    /** what helps with difficult papers never holds up a slower phone */
    @Test fun aSlowPhoneIsNotHeldUp() {
        val p = io.github.karlagathon.signumpdf.scan.Pace163()
        assertEquals(300L, p.wait(300)); p.took(60); assertEquals("a quick phone as before", 300L, p.wait(300)); p.took(500); assertEquals(1_500L, p.wait(300)); assertEquals(1_500L, p.wait(600))
        assertTrue(p.again(400)); assertFalse("a slow camera is not asked twice", p.again(1_400))
        p.second(false); assertTrue(p.again(400)); p.second(false); assertFalse("it did not help twice", p.again(400))
    }

    /** white, blue, green: every step follows from what the camera sees, and the frame is only full when the picture is taken */
    @Test fun theGuideSaysOneThing() {
        val m = io.github.karlagathon.signumpdf.ui.scan.GuideMath163
        assertEquals("PLACE", m.step(false, false, false, false).name); assertEquals("CLOSER", m.step(true, false, true, false).name); assertEquals("STILL", m.step(true, false, false, false).name)
        assertEquals("TURN", m.step(true, true, true, false).name); assertEquals("SURE", m.step(true, true, true, true).name)
        val far = m.part(.12f, m.step(true, false, true, false)); val near = m.part(.35f, m.step(true, false, true, false)); val still = m.part(.5f, m.step(true, false, false, false))
        assertTrue("it grows: $far $near $still", far < near && near < still && still < 1f); assertEquals(1f, m.part(.5f, m.step(true, false, false, true)), 0f); assertEquals(0f, m.part(0f, m.step(false, false, false, false)), 0f)
    }

    /** lying down the frame leaves room for the sentence above and the button below */
    @Test fun theFrameCoversNoWords() {
        val m = io.github.karlagathon.signumpdf.ui.scan.GuideMath163
        val low = m.frame(1500f, 900f, 1.585f, 180f, 190f); assertTrue("$low", low.top >= 180f && low.bottom <= 710f); val tall = m.frame(1080f, 1440f, 1.585f, 0f, 0f); assertEquals(720f, tall.center.y, .5f); assertEquals(1080f * .86f, tall.width, .5f)
    }
}
