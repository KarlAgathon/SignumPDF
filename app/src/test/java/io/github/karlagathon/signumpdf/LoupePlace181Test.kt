package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.scan.LoupePlace181
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class LoupePlace181Test {
    /** phone, small phone lying, tablet, a narrow room; in dp */
    private val rooms = listOf(344f to 460f, 300f to 230f, 900f to 640f, 240f to 520f)

    @Test fun neverUnderTheFingerNeverCut() {
        for ((w, h) in rooms) { val r = minOf(60f, minOf(w, h) * .3f)
            for (i in 0..20) for (j in 0..20) { val x = w * i / 20; val y = h * j / 20; val s = LoupePlace181.of(x, y, w, h, r, 42f, 16f)
                assertTrue("$w $h $x $y", s.x >= r - 16.01f && s.x <= w - r + 16.01f && s.y >= r - 16.01f && s.y <= h - r + 16.01f)
                assertTrue("finger $w $h $x $y ${s.x} ${s.y}", hypot(s.x - x, s.y - y) >= r + 24f) } }
    }
    @Test fun aboveWhenThereIsRoom() { val s = LoupePlace181.of(170f, 400f, 344f, 460f, 60f, 42f, 16f); assertTrue(s.above); assertEquals(170f, s.x); assertEquals(298f, s.y) }
    @Test fun besideAtTheTop() { val s = LoupePlace181.of(320f, 5f, 344f, 460f, 60f, 42f, 16f); assertFalse(s.above); assertTrue(s.x < 320f - 60f) }
}
