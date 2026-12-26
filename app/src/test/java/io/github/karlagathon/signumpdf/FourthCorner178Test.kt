package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.FourthCorner178
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.7.8: an invented white sheet on a light table; one corner of the outline lies far away on the table */
class FourthCorner178Test {
    private val w = 900
    private val h = 1200
    private val x = floatArrayOf(232f, 678f, 720f, 200f)
    private val y = floatArrayOf(325f, 320f, 997f, 1002f)
    private val good = FloatArray(8) { if (it % 2 == 0) x[it / 2] / (w - 1) else y[it / 2] / (h - 1) }
    private fun photo(): IntArray { val r = java.util.Random(3)
        return IntArray(w * h) { i -> val px = i % w; val py = i / w
            val inside = (0..3).all { k -> val n = (k + 1) % 4; (x[n] - x[k]) * (py - y[k]) - (y[n] - y[k]) * (px - x[k]) >= 0 }
            (if (inside) 200 else if (px > 800) 60 else 184) + r.nextInt(7) - 3 } }

    @Test fun eachWrongCornerComesBackToThePaper() {
        val g = photo()
        for ((i, at) in listOf(1 to (780f to 60f), 0 to (60f to 90f), 2 to (795f to 1190f), 3 to (30f to 1195f))) {
            val q = good.copyOf(); q[2 * i] = at.first / (w - 1); q[2 * i + 1] = at.second / (h - 1)
            assertTrue("corner $i", FourthCorner178.odd(q, w / h.toFloat()))
            val r = FourthCorner178.mend(g, w, h, q); assertTrue("corner $i not found", r != null)
            for (k in 0..7) assertTrue("corner $i, value $k: ${good[k]} ${r!![k]}", kotlin.math.abs(good[k] - r[k]) < .012f)
        }
    }

    @Test fun aGoodOutlineIsNotTouched() { assertFalse(FourthCorner178.odd(good, w / h.toFloat())); assertNull(FourthCorner178.mend(photo(), w, h, good)) }

    @Test fun withoutAnEdgeNothingIsChanged() {
        val q = good.copyOf(); q[2] = .867f; q[3] = .05f; val r = java.util.Random(5)
        assertNull(FourthCorner178.mend(IntArray(w * h) { 190 + r.nextInt(7) - 3 }, w, h, q))
    }
}
