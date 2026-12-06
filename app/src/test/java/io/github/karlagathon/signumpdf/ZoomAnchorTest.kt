package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.workspace.ZoomAnchor
import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomAnchorTest {
    private val tol = 1f

    @Test fun specExampleStationaryCentroid() {
        assertEquals(-300f, ZoomAnchor.translation(1f, 0f, 300f, 300f, 2f), tol)
        assertEquals(-500f, ZoomAnchor.translation(1f, 0f, 500f, 500f, 2f), tol)
    }

    @Test fun specExampleMovingCentroid() {
        assertEquals(-280f, ZoomAnchor.translation(1f, 0f, 300f, 320f, 2f), tol)
        assertEquals(-480f, ZoomAnchor.translation(1f, 0f, 500f, 520f, 2f), tol)
    }

    @Test fun documentPointStaysUnderFingersAnywhere() {
        val viewport = 1080f; val base = 1060f; val pad = 32f
        for (cx in listOf(100f, 540f, 900f, 123f)) for (z1 in listOf(1.5f, 2f, 3.7f, 5f)) {
            val z0 = 1f; val s0 = 0f
            val col0 = ZoomAnchor.columnWidth(viewport, base, z0, pad)
            val u = ZoomAnchor.horizontalAnchor(s0, cx, col0, z0)
            val col1 = ZoomAnchor.columnWidth(viewport, base, z1, pad)
            val s1 = ZoomAnchor.horizontalScroll(u, cx, col1, viewport, z1)
            // document point (relative to column centre, zoom-1 units) under cx after zoom
            val after = (s1 + cx - col1 / 2f) / z1
            assertEquals("cx=$cx z=$z1", u, after, tol)
        }
    }

    @Test fun zoomOutReturnsToSamePoint() {
        val viewport = 1080f; val base = 1060f; val pad = 32f; val cx = 700f
        val col3 = ZoomAnchor.columnWidth(viewport, base, 3f, pad)
        val scroll3 = 900f
        val u = ZoomAnchor.horizontalAnchor(scroll3, cx, col3, 3f)
        val col2 = ZoomAnchor.columnWidth(viewport, base, 2f, pad)
        val s2 = ZoomAnchor.horizontalScroll(u, cx, col2, viewport, 2f)
        assertEquals(u, (s2 + cx - col2 / 2f) / 2f, tol)
    }

    @Test fun clampOnlyAtBounds() {
        val s = ZoomAnchor.horizontalScroll(-10000f, 0f, 3000f, 1080f, 2f)
        assertEquals(0f, s, 0f)
        val e = ZoomAnchor.horizontalScroll(10000f, 0f, 3000f, 1080f, 2f)
        assertEquals(1920f, e, 0f)
        assertEquals(5f, ZoomAnchor.clampScale(9f), 0f)
        assertEquals(0.5f, ZoomAnchor.clampScale(0.1f), 0f)
    }

    @Test fun verticalRoundTrip() {
        for (cy in listOf(0f, 400f, 1999f)) for (z0 in listOf(0.7f, 1f, 2.5f)) for (z1 in listOf(1f, 2f, 4.2f)) {
            val top0 = -350f
            val dy = ZoomAnchor.verticalAnchor(cy, top0, z0)
            val top1 = ZoomAnchor.pageTop(dy, cy, z1)
            // inverse: the same page-local point is again under cy
            assertEquals(dy, (cy - top1) / z1, 0.01f)
            if (z1 == z0) assertEquals(top0, top1, 0.01f)
        }
    }

    @Test fun movingCentroidNoDoublePan() {
        val dy = ZoomAnchor.verticalAnchor(500f, 0f, 1f)
        // fingers move 20 px down without zooming: page follows exactly 20 px
        assertEquals(20f, ZoomAnchor.pageTop(dy, 520f, 1f), 0.01f)
    }
}

class CenteredZoomTest {
    @Test fun pointUnderFingersStaysForCentreScaledImage() {
        val size = 1000f; val center = size / 2f
        for (c in listOf(100f, 500f, 873f)) for (s1 in listOf(1.5f, 2f, 4f)) {
            val s0 = 1f; val t0 = 0f
            val d = center + (c - center - t0) / s0          // document point under the fingers
            val t1 = ZoomAnchor.centeredTranslation(t0, s0, s1, c, 0f, center)
            val v = center + t1 + s1 * (d - center)
            assertEquals(c, v, 0.5f)
        }
    }

    @Test fun movingMidpointCarriesThePan() {
        val t1 = ZoomAnchor.centeredTranslation(0f, 2f, 2f, 320f, 20f, 500f)
        assertEquals(20f, t1, 0.01f)
    }

    @Test fun clampKeepsImageCovering() {
        assertEquals(500f, ZoomAnchor.clampCentered(900f, 2f, 1000f), 0f)
        assertEquals(0f, ZoomAnchor.clampCentered(50f, 1f, 1000f), 0f)
    }
}

class DoubleTapAnchorTest {
    @Test fun tappedPointStaysUnderFinger() {
        val viewport = 1080f; val base = 1064f; val pad = 16f
        val z0 = 1f; val z1 = 2.2f
        val pagePx = base * z0
        val col0 = ZoomAnchor.columnWidth(viewport, base, z0, pad)
        val scroll0 = 0f
        for (x in listOf(50f, 532f, 1000f)) {
            val cx = col0 / 2f - pagePx / 2f - scroll0 + x
            val a = ZoomAnchor.tapAnchor(0, x, 300f, pagePx, z0)
            val col1 = ZoomAnchor.columnWidth(viewport, base, z1, pad)
            val s1 = ZoomAnchor.horizontalScroll(a.u, cx, col1, viewport, z1)
            assertEquals(a.u, (s1 + cx - col1 / 2f) / z1, 1f)
            assertEquals(cx, ZoomAnchor.pageTop(a.dy, 300f, z1) + a.dy * z1 + (cx - 300f), 0.01f)
        }
    }
}

/** TE05 – automatic edit zoom; TE01 – caret where the user tapped */
class TextEditMathTest {
    @Test fun smallTextZoomsLargeTextStays() {
        val z = io.github.karlagathon.signumpdf.ui.workspace.TextEditMath.editZoom(8f, 1f)
        assertEquals(3f, z, 0.01f)
        assertEquals(1.5f, io.github.karlagathon.signumpdf.ui.workspace.TextEditMath.editZoom(26f, 1.5f), 0f)
        assertEquals(4f, io.github.karlagathon.signumpdf.ui.workspace.TextEditMath.editZoom(2f, 1f), 0f)
        assertEquals(4f, io.github.karlagathon.signumpdf.ui.workspace.TextEditMath.editZoom(12f, 2f), 0f)
    }

    @Test fun caretFollowsTap() {
        val m = io.github.karlagathon.signumpdf.ui.workspace.TextEditMath
        assertEquals(0, m.caretAt("Hello", 10f, 0f, 0f, 54f, 0f, 5f))
        assertEquals(5, m.caretAt("Hello", 10f, 0f, 0f, 54f, 60f, 5f))
        assertEquals(3, m.caretAt("Hello", 10f, 0f, 0f, 54f, 32f, 5f))
        // second line
        assertEquals(6, m.caretAt("abc\ndefg", 10f, 0f, 0f, 44f, 22f, 14f))
        assertEquals(0, m.caretAt("", 10f, 0f, 0f, 10f, 5f, 5f))
    }
}

/** S04 – flip and rotation of symbols and shapes */
class ShapeMathTest {
    private val m = io.github.karlagathon.signumpdf.ui.workspace.ShapeMath

    @Test fun arrowFlipsDirection() {
        assertEquals(180f, m.flipRotation(0f, horizontal = true), 0.01f)
        assertEquals(0f, m.flipRotation(0f, horizontal = false), 0.01f)
        assertEquals(330f, m.flipRotation(30f, horizontal = false), 0.01f)
        assertEquals(150f, m.flipRotation(30f, horizontal = true), 0.01f)
    }

    @Test fun triangleFlipsUpsideDown() {
        assertEquals(180f, m.flipRotation(0f, horizontal = false, apexUp = true), 0.01f)
        assertEquals(0f, m.flipRotation(0f, horizontal = true, apexUp = true), 0.01f)
    }

    @Test fun symmetricShapesMirrorTheirTurn() {
        assertEquals(340f, m.flipRotation(20f, horizontal = true, symmetric = true), 0.01f)
    }

    @Test fun mirrorTickPoints() {
        val tick = listOf(0f, 9f, 6f, 16f, 16f, 0f)
        assertEquals(listOf(16f, 9f, 10f, 16f, 0f, 0f), m.mirrorPoints(tick, true))
        assertEquals(listOf(0f, 7f, 6f, 0f, 16f, 16f), m.mirrorPoints(tick, false))
        assertEquals(tick, m.mirrorPoints(m.mirrorPoints(tick, true), true))
    }

    @Test fun strokeLimitsAndBold() {
        assertEquals(12f, m.clampStroke(40f), 0f)
        assertEquals(0.5f, m.clampStroke(0.1f), 0f)
        assertEquals(3.5f, m.bolder(2f, true), 0.001f)
        assertEquals(12f, m.bolder(10f, true), 0f)
    }
}
