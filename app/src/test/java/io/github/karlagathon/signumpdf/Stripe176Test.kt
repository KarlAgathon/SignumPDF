package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.Stripe176
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/** 1.7.6: a printed foot belongs to the page; a page without one and a sheet below stay as they were. */
class Stripe176Test {
    private val w = 600
    private val h = 900
    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    private fun picture(paint: (fill: (Int, Int, Int, Int, Int) -> Unit) -> Unit): IntArray {
        val px = IntArray(w * h) { rgb(125, 88, 56) }
        paint { x0, y0, x1, y1, c -> for (y in y0 until y1) for (x in x0 until x1) px[y * w + x] = c }
        return px
    }
    private fun crop(bottom: Int) = floatArrayOf(100f / w, 150f / h, 500f / w, 150f / h, 500f / w, bottom.toFloat() / h, 100f / w, bottom.toFloat() / h)
    private val paper = rgb(215, 214, 210)

    @Test fun aDarkFootIsTakenIn() {
        val px = picture { fill -> fill(100, 150, 500, 700, paper); fill(100, 700, 500, 750, rgb(45, 52, 54)) }
        val out = Stripe176.extend(px, w, h, crop(700))
        assertEquals(750f, out[5] * h, 6f)
        assertEquals(750f, out[7] * h, 6f)
        assertEquals("the top stays", 150f, out[1] * h, 1f)
    }

    @Test fun aPageWithoutAStripeStaysAsItWas() {
        val px = picture { fill -> fill(100, 150, 500, 750, paper) }
        assertArrayEquals(crop(750), Stripe176.extend(px, w, h, crop(750)), .002f)
    }

    @Test fun aWrittenSheetBelowIsNotTaken() {
        val px = picture { fill ->
            fill(100, 150, 500, 700, paper); fill(100, 725, 500, 900, paper)
            var x = 140
            while (x < 460) { fill(x, 750, x + 4, 768, rgb(30, 30, 30)); x += 11 }
        }
        assertArrayEquals(crop(700), Stripe176.extend(px, w, h, crop(700)), .002f)
    }
}
