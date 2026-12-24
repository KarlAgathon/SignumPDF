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

    /** two sheets over each other: the outline jumps, the telephone rests. The same page is never taken twice by this */
    @Test fun theTelephoneRestsNotTheOutline() {
        var asked = 0; val p = io.github.karlagathon.signumpdf.scan.Patient163 { a, b, _, _ -> asked++; a[0] == b[0] }; var n = 1_000L
        fun page(k: Int) = IntArray(48) { k }
        fun rest(k: Int, ms: Long, found: Boolean = true): Boolean { val end = n + ms; while (n < end) { p.feed(page(k), 8, false, found, n); n += 90 }; return p.ready }
        fun move(k: Int) { p.feed(page(k), 8, true, false, n); n += 90 }
        assertFalse(rest(1, 900)); assertTrue(rest(1, 700)); assertEquals("the first page needs no comparison", 0, asked); p.captured(); assertFalse(p.ready)
        assertFalse("nothing moved", rest(1, 5_000)); assertEquals(0, asked); move(1); assertFalse("the same page", rest(1, 5_000)); assertTrue("not asked all the time: $asked", asked in 3..7)
        move(2); assertTrue("another page", rest(2, 1_700)); move(2); assertFalse("moving again", p.ready); assertTrue(rest(2, 1_700)); p.captured(); move(3); assertFalse("no paper", rest(3, 4_000, false)); assertTrue(rest(3, 9_000).let { p.reset(); rest(3, 1_700) })
    }

    private fun slanted(top: Float, bottom: Float): IntArray { val w = 900; val h = 1270; val r = java.util.Random(3); val px = IntArray(w * h) { -1 }
        for (l in 0 until 34) { var x = 90; val y0 = 120 + l * 31; while (x < 800) { val n = 14 + r.nextInt(70); for (c in 0 until n / 9) { val gx = x + c * 9
            val t = (y0 / h.toFloat()).let { top + (bottom - top) * it }; val y = y0 + ((gx - w / 2) * kotlin.math.tan(Math.toRadians(t.toDouble()))).toInt()
            for (yy in 0 until 11) for (xx in 0 until 6) if ((xx + yy * 3 + c) % 4 != 0) { val i = (y + yy) * w + gx + xx; if (i in px.indices) px[i] = 0xFF202020.toInt() } }; x += n + 12 } }
        return px }

    /** the lines say how slanted a page is, above and below; a level page is left alone, and a page without text as well */
    @Test fun theLinesLevelThePage() {
        val t = io.github.karlagathon.signumpdf.scan.TextLevel163; fun of(a: Float, b: Float) = t.level(t.ink(slanted(a, b), 900, 1270), 900, 1270)
        val l = of(5f, 1.5f)!!; assertEquals(5f, l.top, .9f); assertEquals(1.5f, l.bottom, .9f); assertNull(t.corners(of(0f, 0f)!!, 900, 1270)); assertNull(t.level(t.ink(IntArray(900 * 1270) { -1 }, 900, 1270), 900, 1270))
        val c = t.corners(l, 900, 1270)!!; assertTrue("${c.toList()}", c[1] < 0f && c[3] > 0f && c[5] > 1f && c[7] < 1f)
        // the corners in the photo go through the perspective of the crop
        val q = floatArrayOf(.1f, .1f, .9f, .15f, .95f, .9f, .05f, .85f); for ((k, uv) in listOf(0f to 0f, 1f to 0f, 1f to 1f, 0f to 1f).withIndex()) { val (x, y) = t.inPhoto(q, uv.first, uv.second, 3000f, 4000f); assertEquals(q[k * 2], x, .001f); assertEquals(q[k * 2 + 1], y, .001f) }
        val n = t.crop(q, l, 900, 1270, 3000, 4000)!!; assertTrue(n.all { it in 0f..1f }); assertTrue(n[1] < q[1] && n[3] > q[3])
        assertTrue(t.better(l, of(.3f, 0f), 1000, 990)); assertFalse("something was cut off", t.better(l, of(.3f, 0f), 1000, 900)); assertFalse("not better", t.better(l, of(4f, 1f), 1000, 1000)); assertFalse(t.better(l, null, 1000, 1000))
    }
}
