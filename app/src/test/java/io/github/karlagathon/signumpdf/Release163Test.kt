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

    /** the frame, the drawing, the sentence and the button never lie over each other, on a phone upright and lying down and on a tablet (in dp) */
    @Test fun theDrawingCoversNothing() {
        for ((w, h) in listOf(384f to 590f, 360f to 560f, 640f to 384f, 660f to 330f, 800f to 1000f, 1050f to 720f)) for (bottom in listOf(14f, 72f)) for (ratio in listOf(1.585f, 1.42f)) {
            val aspect = if (h > w) .75f else 1.3333f; val cw = minOf(w, h * aspect); val ch = cw / aspect; val seen = androidx.compose.ui.geometry.Rect((w - cw) / 2, (h - ch) / 2, (w + cw) / 2, (h + ch) / 2)
            val (f, d) = io.github.karlagathon.signumpdf.ui.scan.GuideMath163.places(w, h, seen, ratio, 72f, bottom, 16f, 168f); val s = "$w x $h, $bottom, $ratio: $f $d"
            for (r in listOf(f, d)) assertTrue(s, r.left >= 0f && r.right <= w + .1f && r.top >= 71.9f && r.bottom <= h - bottom + .1f && r.width > 150f && r.height > 110f)
            assertFalse(s, f.overlaps(d)); assertEquals(s, ratio, f.width / f.height, .01f); assertTrue("in the picture: $s", f.left >= seen.left - .1f && f.right <= seen.right + .1f && f.top >= seen.top && f.bottom <= seen.bottom)
        }
    }

    /** strong light from outside: less light step by step, back again when it is dim, and a blurred card is focused again */
    @Test fun theCameraHelpsItself() {
        val l = io.github.karlagathon.signumpdf.scan.Light163(); var n = 10_000L
        fun run(mean: Double?, ms: Long): Int { val end = n + ms; while (n < end) { l.light(mean, n); n += 60 }; return l.less }
        assertEquals("an ordinary page", 0, run(180.0, 5_000)); assertEquals(-2, run(245.0, 700)); assertEquals(-4, run(245.0, 900)); assertEquals("never more", -4, run(250.0, 5_000))
        assertEquals("it stays while it is good", -4, run(170.0, 5_000)); assertEquals("nothing found: nothing changes", -4, run(null, 3_000)); assertEquals(0, run(90.0, 3_000))
        val f = io.github.karlagathon.signumpdf.scan.Light163(); assertFalse(f.focus(true, true, 10_000)); assertTrue(f.focus(true, true, 10_400)); assertFalse("not all the time", f.focus(true, true, 11_000)); assertTrue(f.focus(true, true, 12_300)); assertFalse(f.focus(false, true, 20_000)); assertFalse(f.focus(true, false, 20_500))
        val i = io.github.karlagathon.signumpdf.scan.Light163; assertEquals(-4, i.index(-4, 1f / 3, -12)); assertEquals(-8, i.index(-4, 1f / 6, -24)); assertEquals("a camera that can do less", -2, i.index(-4, 1f / 3, -2)); assertEquals(0, i.index(-2, 0f, -5)); assertEquals(0, i.index(0, .5f, -4))
    }

    /** a card that lies high in the picture stays in it when the camera enlarges */
    @Test fun theZoomKeepsTheCard() {
        val z = io.github.karlagathon.signumpdf.ui.scan.zoomRoom163(.35f, .22f, .65f, .38f); assertTrue("$z", z in 1.5f..1.7f); assertTrue(.5f + (.22f - .5f) * z >= .04f)
        assertTrue("in the middle there is room", io.github.karlagathon.signumpdf.ui.scan.zoomRoom163(.35f, .42f, .65f, .58f) >= 2f)
    }
}
