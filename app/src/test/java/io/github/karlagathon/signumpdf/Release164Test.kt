package io.github.karlagathon.signumpdf

import androidx.compose.ui.geometry.Offset
import io.github.karlagathon.signumpdf.ui.scan.Follow164
import io.github.karlagathon.signumpdf.ui.scan.GuideMath164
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

    /** the drawing turns with the card, also when it stands upright or lies askew */
    @Test fun theDrawingLiesAsTheCardLies() {
        val up = listOf(Offset(100f, 100f), Offset(200f, 110f), Offset(195f, 270f), Offset(95f, 260f)); val p = GuideMath164.along(up)
        assertTrue((p[1] - p[0]).getDistance() > (p[3] - p[0]).getDistance()); assertEquals(up.toSet(), p.toSet()); val flat = listOf(Offset(0f, 0f), Offset(160f, 8f), Offset(158f, 104f), Offset(2f, 98f)); assertEquals(flat, GuideMath164.along(flat))
        for ((k, u, v) in listOf(Triple(0, 0f, 0f), Triple(1, 1f, 0f), Triple(2, 1f, 1f), Triple(3, 0f, 1f))) assertEquals(0f, (GuideMath164.at(flat, u, v) - flat[k]).getDistance(), .001f)
    }
}
