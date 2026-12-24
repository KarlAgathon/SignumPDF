package io.github.karlagathon.signumpdf

import androidx.compose.ui.geometry.Offset
import io.github.karlagathon.signumpdf.ui.scan.Follow164
import io.github.karlagathon.signumpdf.ui.scan.GuideMath164
import io.github.karlagathon.signumpdf.ui.scan.Settle164
import io.github.karlagathon.signumpdf.ui.scan.TurnShown164
import org.junit.Assert.*
import org.junit.Test

/** 1.6.4: the guide lies on the card itself */
class Release164Test {
    private fun card(x: Float = .5f, y: Float = .5f, w: Float = .5f) = floatArrayOf(x - w / 2, y - w / 4, x + w / 2, y - w / 4, x + w / 2, y + w / 4, x - w / 2, y + w / 4)

    @Test fun oneThingAtATime() {
        val m = GuideMath164
        assertEquals("PLACE", m.step(false, false, false, false, false).name); assertEquals("CLOSER", m.step(true, false, true, false, false).name)
        assertEquals("STILL", m.step(true, false, false, false, false).name); assertEquals("SURE", m.step(true, true, true, true, false).name)
        assertEquals("the picture is there: that is said first", "TAKEN", m.step(true, true, true, true, true).name)
        assertEquals("while the hand turns the card nothing else is asked", "TURN", m.step(false, true, false, false, false).name); assertEquals("TURN", m.step(true, true, true, false, false).name)
    }

    /** nearer is sharper: asked for a moment, but nobody is kept waiting */
    @Test fun closerIsAskedNotForced() {
        val m = GuideMath164; assertTrue(m.closer(.35f, 9_000)); assertTrue(m.closer(.45f, 0)); assertTrue(m.closer(.5f, 900)); assertFalse(m.closer(.45f, 1_300)); assertFalse(m.closer(.56f, 0))
    }

    /** the line lies on the card while the telephone moves, and does not tremble when the hand does */
    @Test fun theLineFollowsTheCard() {
        val f = Follow164(); assertNull(f.feed(null, 1_000)); assertArrayEquals(card(), f.feed(card(), 1_100), 0f)
        assertArrayEquals("a movement is followed at once", card(.58f, .47f), f.feed(card(.58f, .47f), 1_300), 1e-6f)
        val calm = f.feed(card(.583f, .47f), 1_500)!!; assertTrue(calm[0] > card(.58f)[0] && calm[0] < card(.582f)[0])
        assertNotNull("one missed picture does not make it blink", f.feed(null, 1_660)); assertNull(f.feed(null, 1_900))
    }

    /** the card that turns is drawn over the front only, never over the back */
    @Test fun theDrawingGoesWhenTheHandComes() {
        val t = TurnShown164(); assertFalse(t.feed(false, card(), 1_000)); assertTrue(t.feed(true, card(), 1_200)); assertTrue("the hand trembles", t.feed(true, card(.52f), 1_400))
        assertFalse("taken away", t.feed(true, null, 1_600)); assertFalse("the back lies there", t.feed(true, card(), 1_800)); assertFalse(t.feed(true, card(), 3_900))
        assertTrue("the same side again for a while", t.feed(true, card(), 4_500)); assertFalse("pushed far away", t.feed(true, card(.75f), 4_700)); assertFalse(t.feed(false, card(), 4_900)); assertTrue("the next card", t.feed(true, card(), 5_100))
    }

    /** the sentence does not jump while the hand turns the card */
    @Test fun turningIsSaidCalmly() {
        val s = Settle164(); assertFalse(s.feed(false, true, 1_000)); assertTrue(s.feed(true, true, 1_200)); var n = 1_300L
        repeat(12) { assertTrue("jump $it", s.feed(true, it % 2 == 0, n)); n += 170 }
        assertTrue("no card in sight", s.feed(true, null, n)); assertTrue(s.feed(true, false, n + 170)); assertTrue(s.feed(true, false, n + 400)); assertFalse("the back lies there", s.feed(true, false, n + 560))
        assertFalse(s.feed(true, true, n + 700)); assertFalse(s.feed(true, true, n + 1_700)); assertTrue("it is the front after all", s.feed(true, true, n + 2_000))
    }

    /** owner's comparison: the 2nd and 5th page were never taken, because a resting outline asked only the old check */
    @Test fun aRestingPageIsAskedSoon() {
        val p = io.github.karlagathon.signumpdf.scan.Patient163 { a, b, _, _ -> a[0] == b[0] }; var n = 1_000L; fun page(k: Int) = IntArray(48) { k }
        repeat(6) { p.feed(page(1), 8, false, true, n, true); n += 170 }; assertTrue(p.ready); p.captured(); assertFalse(p.ready)
        repeat(20) { p.feed(page(1), 8, false, true, n, true); n += 170 }; assertFalse("nothing moved: the same page", p.ready)
        p.feed(page(1), 8, true, false, n); n += 170; repeat(12) { p.feed(page(1), 8, false, true, n, true); n += 170 }; assertFalse("moved, but the same page", p.ready)
        p.feed(page(2), 8, true, false, n); n += 170; val t = n; while (!p.ready && n < t + 5_000) { p.feed(page(2), 8, false, true, n, true); n += 170 }; assertTrue("${n - t}", p.ready && n - t <= 900)
    }

    /** a light sofa along the page is no paper; more paper is */
    @Test fun theMarginStaysOnPaper() {
        val w = 600; val h = 840; val r = java.util.Random(3)
        fun photo(cloth: Boolean) = IntArray(w * h) { i -> val x = i % w; val y = i / w
            if (x in 90 until 510 && y in 100 until 740) 0xFF000000.toInt() or (190 shl 16) or (178 shl 8) or 156 else { val k = if (cloth) r.nextInt(33) - 16 else 0; val c = if (cloth) intArrayOf(186, 168, 126) else intArrayOf(190, 178, 156); 0xFF000000.toInt() or ((c[0] + k) shl 16) or ((c[1] + k) shl 8) or (c[2] + k) } }
        val q = floatArrayOf(92f / w, 102f / h, 508f / w, 102f / h, 508f / w, 738f / h, 92f / w, 738f / h); val c = io.github.karlagathon.signumpdf.scan.CropCheck
        assertArrayEquals("cloth", q, c.paperMargin(photo(true), w, h, q), 1e-6f); val more = c.paperMargin(photo(false), w, h, q); assertTrue(more[0] < q[0] - .004f && more[5] > q[5] + .004f)
    }

    /** the drawing turns with the card, also when it stands upright or lies askew */
    @Test fun theDrawingLiesAsTheCardLies() {
        val up = listOf(Offset(100f, 100f), Offset(200f, 110f), Offset(195f, 270f), Offset(95f, 260f)); val p = GuideMath164.along(up)
        assertTrue((p[1] - p[0]).getDistance() > (p[3] - p[0]).getDistance()); assertEquals(up.toSet(), p.toSet()); val flat = listOf(Offset(0f, 0f), Offset(160f, 8f), Offset(158f, 104f), Offset(2f, 98f)); assertEquals(flat, GuideMath164.along(flat))
        for ((k, u, v) in listOf(Triple(0, 0f, 0f), Triple(1, 1f, 0f), Triple(2, 1f, 1f), Triple(3, 0f, 1f))) assertEquals(0f, (GuideMath164.at(flat, u, v) - flat[k]).getDistance(), .001f)
    }
}
