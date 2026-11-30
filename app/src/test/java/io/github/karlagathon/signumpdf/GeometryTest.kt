package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.pdf.Affine
import io.github.karlagathon.signumpdf.pdf.PageGeom
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class GeometryTest {
    private fun roundTrip(g: PageGeom) {
        for ((x, y) in listOf(0f to 0f, 10f to 20f, g.width to g.height, 123.5f to 77.25f)) {
            val u = g.toUser(x, y)
            val d = g.toDisplay(u[0], u[1])
            assertEquals(x, d[0], 0.001f); assertEquals(y, d[1], 0.001f)
        }
    }

    @Test fun displayUserRoundTripAllRotations() {
        for (r in listOf(0, 90, 180, 270)) roundTrip(PageGeom(10f, 20f, 622f, 812f, r))
    }

    @Test fun rotatedPageSizeSwaps() {
        val g = PageGeom(0f, 0f, 595f, 842f, 90)
        assertEquals(842f, g.width, 0f); assertEquals(595f, g.height, 0f)
        // display top-left of a 90° page is the user-space bottom-left corner
        assertArrayEquals(floatArrayOf(0f, 0f), g.toUser(0f, 0f), 0.001f)
    }

    @Test fun affineInverse() {
        val m = floatArrayOf(2f, 0.5f, -0.3f, 1.5f, 10f, -4f)
        val id = Affine.mul(m, Affine.inv(m))
        assertArrayEquals(floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f), id, 1e-4f)
    }
}
