package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.scan.SignumD2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.7.7: an invented yellow form under dim light: the paper turns white, what is printed on it stays. */
class SignumD2Test {
    private val w = 600
    private val h = 800
    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    private val page: IntArray = IntArray(w * h) { rgb(180, 165, 100) }.also { px ->
        fun fill(x0: Int, y0: Int, x1: Int, y1: Int, c: Int) { for (y in y0 until y1) for (x in x0 until x1) px[y * w + x] = c }
        fill(20, 40, 50, 760, rgb(75, 30, 80))                                    // a purple stripe
        for (line in 0 until 8) for (k in 0 until 30) fill(100 + k * 14, 120 + line * 30, 104 + k * 14, 134 + line * 30, rgb(30, 28, 18))
        fill(200, 500, 360, 600, rgb(135, 124, 75))                               // a grey printed mark
        fill(400, 500, 520, 600, rgb(170, 156, 94))                               // a very faint one behind the text
        SignumD2.clean(px, w, h)
    }
    private fun at(x: Int, y: Int) = page[y * w + x].let { Triple(it shr 16 and 255, it shr 8 and 255, it and 255) }

    @Test fun theYellowPaperTurnsWhite() {
        for ((x, y) in listOf(70 to 70, 560 to 60, 300 to 700, 560 to 400)) assertEquals("$x,$y", Triple(255, 255, 255), at(x, y))
    }

    @Test fun theStripeKeepsItsColour() {
        val (r, g, b) = at(35, 400)
        assertTrue("$r $g $b", g < r - 30 && g < b - 30 && b < 230)
    }

    @Test fun textIsDarkAGreyMarkStaysAndAFaintOneGoes() {
        assertTrue(at(101, 126).first < 60)
        val mark = at(280, 550).second
        assertTrue("$mark", mark in 130..235)
        assertEquals(255, at(460, 550).second)
    }

    @Test fun aTinyPictureIsLeftAloneAndTheFilterIsForPaperOnly() {
        val tiny = IntArray(64) { rgb(1, 2, 3) }
        SignumD2.clean(tiny, 8, 8)
        assertEquals(rgb(1, 2, 3), tiny[0])
        assertTrue(ScanFilter.SIGNUM_D2.paperOnly)
        assertEquals(ScanFilter.SIGNUM_D, ScanFilter.documentOrder.last())
    }
}
