package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.PageShape178
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/** 1.7.8: a sheet photographed from an angle gets its real proportions back */
class PageShape178Test {
    /** the corners of a sheet [w] x [h] (mm) seen by a camera with [focal] (mm of a 36 x 27 picture turned upright), tilted forwards and turned */
    private fun seen(w: Double, h: Double, tilt: Double, turn: Double, focal: Double = 24.0, side: Double = 0.0): FloatArray {
        val a = Math.toRadians(tilt); val b = Math.toRadians(turn); val s = Math.toRadians(side)
        val out = FloatArray(8)
        listOf(-w / 2 to -h / 2, w / 2 to -h / 2, w / 2 to h / 2, -w / 2 to h / 2).forEachIndexed { i, (x0, y0) ->
            val x = x0 * cos(b) - y0 * sin(b); val y = x0 * sin(b) + y0 * cos(b)
            val z = 420 + y * sin(a) + x * sin(s)
            out[2 * i] = (.5 + focal * x * cos(s) / z / 26.0).toFloat(); out[2 * i + 1] = (.5 + focal * y * cos(a) / z / 34.6).toFloat()
        }
        return out
    }
    private fun shape(q: FloatArray) = PageShape178.size(q, 3060, 4080).let { it.second.toDouble() / it.first }

    @Test fun aTiltedA4IsA4() {
        for (tilt in listOf(0.0, 8.0, 15.0, -15.0, 25.0)) for (turn in listOf(0.0, 4.0, -7.0)) for (side in listOf(0.0, 6.0))
            assertEquals("tilt $tilt turn $turn side $side", 1.414, shape(seen(210.0, 297.0, tilt, turn, side = side)), .004)
    }
    @Test fun alsoLyingDownAndWithAnotherLens() {
        assertEquals(.707, shape(seen(297.0, 210.0, 12.0, 3.0)), .004)
        for (focal in listOf(22.0, 26.0, 28.0)) assertEquals("lens $focal", 1.414, shape(seen(210.0, 297.0, 18.0, 2.0, focal)), .045)
    }
    @Test fun otherPaperKeepsItsOwnShape() {
        assertEquals("letter", 1.294, shape(seen(216.0, 279.0, 15.0, 0.0)), .01)
        assertEquals("a square", 1.0, shape(seen(180.0, 180.0, 15.0, 5.0)), .01)
        assertTrue("a receipt stays long", shape(seen(80.0, 260.0, 10.0, 0.0)) > 3.1)
    }
    @Test fun nothingIsMadeSmallerAndOddCornersStay() {
        val q = seen(210.0, 297.0, 20.0, 0.0); val (w, h) = PageShape178.size(q, 3060, 4080)
        assertTrue(w >= (q[4] - q[6]) * 3060 - 2 && h >= (q[7] - q[1]) * 4080 - 2)
        val odd = floatArrayOf(.1f, .1f, .9f, .12f, .55f, .5f, .1f, .9f); PageShape178.size(odd, 3060, 4080).let { assertTrue(it.first > 10 && it.second > 10) }
    }
}
