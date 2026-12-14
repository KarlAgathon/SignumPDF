package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.PaperBounds
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** beta.28: textured strips (blanket) beside a smooth page are found; a plain page is left alone. */
class PaperBoundsTest {
    private fun page(w: Int, h: Int, fabricLeft: Int, fabricRight: Int) = IntArray(w * h) { i ->
        val x = i % w; val y = i / w
        val fabric = x < fabricLeft || x >= w - fabricRight
        val v = if (fabric) (if ((x / 2 + y / 2) % 2 == 0) 230 else 150)       // coarse weave
            else if (y % 40 == 20 && x % 7 < 5) 30 else 245                       // paper with a few lines of text
        (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }

    @Test fun blanketStripsAreCut() {
        val f = PaperBounds.find(page(800, 1100, 80, 120), 800, 1100)
        assertTrue("left ${f[0]}", f[0] in 0.08f..0.13f)
        assertTrue("right ${f[2]}", f[2] in 0.82f..0.87f)
        assertTrue(PaperBounds.cuts(f))
    }

    @Test fun plainPageIsNotCut() {
        val f = PaperBounds.find(page(800, 1100, 0, 0), 800, 1100)
        assertArrayEquals(floatArrayOf(0f, 0f, 1f, 1f), f, 0f)
    }
}
