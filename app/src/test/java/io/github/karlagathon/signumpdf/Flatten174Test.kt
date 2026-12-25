package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.Flatten174
import org.junit.Assert.assertEquals
import org.junit.Test

/** 1.7.4: the net of the flattening model is read the right way round. */
class Flatten174Test {
    private val gw = Flatten174.GRID_W
    private val gh = Flatten174.GRID_H
    /** the net that changes nothing: every point of the flat page is at the same place of the photo */
    private val same = FloatArray(2 * gw * gh) { i ->
        val p = i % (gw * gh)
        if (i < gw * gh) (p % gw) * 2f / (gw - 1) - 1f else (p / gw) * 2f / (gh - 1) - 1f
    }

    @Test fun aNetThatChangesNothingKeepsEveryPoint() {
        val xs = FloatArray(100); val ys = FloatArray(100)
        for (y in listOf(0, 37, 199)) {
            Flatten174.row(same, y, 100, 200, 100, 200, xs, ys)
            for (x in listOf(0, 1, 50, 99)) { assertEquals(x.toFloat(), xs[x], .01f); assertEquals(y.toFloat(), ys[x], .01f) }
        }
    }

    @Test fun aLargerFlatPageReadsTheWholePhoto() {
        val xs = FloatArray(300); val ys = FloatArray(300)
        Flatten174.row(same, 599, 300, 600, 100, 200, xs, ys)
        assertEquals(0f, xs[0], .01f); assertEquals(99f, xs[299], .01f); assertEquals(199f, ys[299], .01f)
    }

    @Test fun theAskedPartHasAMarginAndStaysOnThePhoto() {
        val r = Flatten174.frame(floatArrayOf(.2f, .1f, .8f, .1f, .8f, .99f, .2f, .99f))
        assertEquals(.17f, r[0], .001f); assertEquals(.83f, r[2], .001f); assertEquals(1f, r[3], .001f)
    }
}
