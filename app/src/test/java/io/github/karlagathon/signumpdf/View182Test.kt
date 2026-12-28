package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.CropGeometry
import io.github.karlagathon.signumpdf.ui.read.Kept182
import io.github.karlagathon.signumpdf.ui.read.Kind182
import io.github.karlagathon.signumpdf.ui.read.Pick182
import io.github.karlagathon.signumpdf.ui.read.ReaderLayout
import io.github.karlagathon.signumpdf.ui.read.View182
import io.github.karlagathon.signumpdf.ui.settings.More182
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class View182Test {
    private fun p(k: Kind182, lying: Boolean = false) = Pick182(k, lying)

    @Test fun nothingChosenChangesNothing() { val k = Kept182(); assertNull(k.of("a")); assertTrue(k.forAll("a")); assertNull(View182.layout(k.of("a"), false, true)); assertNull(View182.layout(p(Kind182.SCROLL), false, true)); assertNull(View182.layout(p(Kind182.SMART), true, false)) }

    @Test fun oneChoiceForEveryDocument() { val k = Kept182().pick("a", p(Kind182.FLIP), true); for (d in listOf("a", "b")) assertEquals(p(Kind182.FLIP), k.of(d)) }

    @Test fun onlyThisDocument() {
        // chosen here for all and then only for this one: the others are as before
        val k = Kept182().pick("a", p(Kind182.FLIP), true).everywhere("a", false, p(Kind182.FLIP)); assertEquals(p(Kind182.FLIP), k.of("a")); assertNull(k.of("b")); assertTrue(!k.forAll("a") && k.forAll("b"))
        // all have one, and this one gets another
        val m = Kept182().pick("a", p(Kind182.ONE), true).everywhere("b", false, p(Kind182.ONE)).pick("b", p(Kind182.SCROLL), false); assertEquals(p(Kind182.ONE), m.of("a")); assertEquals(p(Kind182.SCROLL), m.of("b"))
        // two choices in a row in the same document still know what was there before
        val n = Kept182().pick("x", p(Kind182.SMART), true).pick("a", p(Kind182.ONE), true).pick("a", p(Kind182.FLIP), true).everywhere("a", false, p(Kind182.FLIP)); assertEquals(p(Kind182.SMART), n.of("x")); assertEquals(p(Kind182.FLIP), n.of("a"))
        assertEquals(p(Kind182.FLIP), n.everywhere("a", true, p(Kind182.FLIP)).of("x"))
    }

    @Test fun keptAsText() { for (k in Kind182.entries) for (l in listOf(true, false)) assertEquals(Pick182(k, l), Pick182.read(Pick182(k, l).text())); assertNull(Pick182.read(null)); assertNull(Pick182.read("GONE")) }

    @Test fun whatFitsOnTheScreen() {
        assertEquals(ReaderLayout.SWIPE, View182.layout(p(Kind182.TWO, true), false, true)); assertEquals(ReaderLayout.DOUBLE, View182.layout(p(Kind182.TWO), true, true)); assertEquals(ReaderLayout.DOUBLE, View182.layout(p(Kind182.TWO), false, false))
        assertEquals(ReaderLayout.FLIP, View182.layout(p(Kind182.FLIP), false, true)); assertEquals("large text when the phone is turned", ReaderLayout.SWIPE, View182.layout(p(Kind182.FLIP), true, true)); assertEquals(ReaderLayout.FLIP, View182.layout(p(Kind182.FLIP, true), true, true))
        for (l in ReaderLayout.entries) assertEquals(l, View182.layout(p(Kind182.of(l), true), true, true) ?: ReaderLayout.VERTICAL)
    }

    @Test fun settingsBelow() { assertEquals(3, More182.below(listOf(10f, 50f, 100.5f, 120f, 130f, 140f), 100f)); assertEquals(0, More182.below(listOf(10f), 100f)); assertEquals(1, More182.columns(411f, 1f)); assertEquals(2, More182.columns(830f, 1.3f)); assertEquals(1, More182.columns(600f, 1.5f)) }

    private val q = floatArrayOf(.2f, .1f, .8f, .1f, .8f, .9f, .2f, .9f)
    @Test fun aSideMovesAlone() {
        assertArrayEquals(floatArrayOf(.2f, .2f, .8f, .2f, .8f, .9f, .2f, .9f), CropGeometry.moveSide(q, 0, .3f, .1f, 1000, 1500), 1e-4f)
        assertArrayEquals(floatArrayOf(.2f, .1f, .7f, .1f, .7f, .9f, .2f, .9f), CropGeometry.moveSide(q, 1, -.1f, .4f, 1000, 1500), 1e-4f)
        assertArrayEquals("it stops at the edge", floatArrayOf(.2f, .1f, .8f, .1f, .8f, 1f, .2f, 1f), CropGeometry.moveSide(q, 2, 0f, .5f, 1000, 1500), 1e-4f)
        assertArrayEquals("never over the other side", q, CropGeometry.moveSide(q, 3, .7f, 0f, 1000, 1500), 1e-4f)
    }
    @Test fun aSlantedSideKeepsItsDirection() {
        val s = floatArrayOf(.2f, .15f, .8f, .1f, .85f, .9f, .15f, .88f)
        for (side in 0..3) for (d in listOf(.05f to 0f, 0f to .05f, -.4f to .3f, .5f to -.6f)) { val o = CropGeometry.moveSide(s, side, d.first, d.second, 1200, 1600); assertTrue(CropGeometry.valid(o)); val a = side * 2; val b = (side + 1) % 4 * 2
            assertEquals(s[b] - s[a], o[b] - o[a], 1e-3f); assertEquals(s[b + 1] - s[a + 1], o[b + 1] - o[a + 1], 1e-3f); for (i in 0..7) if (i != a && i != a + 1 && i != b && i != b + 1) assertEquals(s[i], o[i], 0f) }
    }
}
