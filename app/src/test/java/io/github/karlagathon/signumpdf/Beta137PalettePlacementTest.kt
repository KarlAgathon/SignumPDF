package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.workspace.PalettePlacement
import io.github.karlagathon.signumpdf.ui.workspace.PalettePlacement.Box
import io.github.karlagathon.signumpdf.ui.workspace.PalettePlacement.Edge
import io.github.karlagathon.signumpdf.ui.workspace.PalettePlacement.Pos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.3.7 beta: placement of the floating edit menu (pixels of the free document area 1080 × 1800). */
class Beta137PalettePlacementTest {
    private val aw = 1080f; private val ah = 1800f; private val m = 36f; private val gap = 30f
    private val w = 900f; private val h = 300f

    @Test fun sitsAboveTheSelectionWhenThereIsRoom() {
        val p = PalettePlacement.auto(Box(200f, 900f, 800f, 960f), w, h, aw, ah, m, gap)
        assertEquals(900f - gap - h, p.y, 0.01f)
        assertTrue("never over the selection", p.y + h <= 900f)
    }

    @Test fun goesBelowNearTheTop() {
        val p = PalettePlacement.auto(Box(200f, 60f, 800f, 120f), w, h, aw, ah, m, gap)
        assertEquals(120f + gap, p.y, 0.01f)
    }

    @Test fun besideALargeObjectAndAlwaysInside() {
        val p = PalettePlacement.auto(Box(100f, 100f, 500f, 1700f), 400f, h, aw, ah, m, gap)
        assertTrue(p.x >= 500f)
        assertTrue(p.x + 400f <= aw - m + 0.01f && p.y >= m && p.y + h <= ah - m + 0.01f)
    }

    @Test fun keyboardShrinksTheAreaAndTheMenuStaysAboveIt() {
        val smaller = 900f   // keyboard open
        val p = PalettePlacement.auto(Box(200f, 820f, 800f, 880f), w, h, aw, smaller, m, gap)
        assertTrue(p.y + h <= smaller - m + 0.01f)
    }

    @Test fun droppedNearAnEdgeDocks() {
        assertEquals(m, PalettePlacement.dock(Pos(50f, 700f), w / 2, h, aw, ah, m, 72f).x, 0.01f)
        assertEquals(ah - h - m, PalettePlacement.dock(Pos(100f, ah - h - 60f), w / 2, h, aw, ah, m, 72f).y, 0.01f)
        assertEquals(Edge.RIGHT, PalettePlacement.nearEdge(Pos(aw - w / 2 - m - 10f, 700f), w / 2, h, aw, ah, m, 72f))
        assertNull(PalettePlacement.nearEdge(Pos(300f, 700f), w / 2, h, aw, ah, m, 72f))
    }

    @Test fun storedPositionSurvivesRotationInside() {
        val code = PalettePlacement.encode(Pos(aw - w / 2 - m, 1200f), w / 2, h, aw, ah)
        val land = PalettePlacement.decode(code, w / 2, h, 1800f, 1000f, m)!!
        assertTrue(land.x + w / 2 <= 1800f - m + 0.01f && land.y + h <= 1000f - m + 0.01f && land.x > 900f)
        assertNull(PalettePlacement.decode("garbage", w, h, aw, ah, m))
        assertNull(PalettePlacement.decode("NaN,1", w, h, aw, ah, m))
    }

    @Test fun edgeActionsWithoutDragging() {
        val p = PalettePlacement.toEdge(Edge.TOP, Pos(300f, 900f), w / 2, h, aw, ah, m)
        assertEquals(m, p.y, 0.01f); assertEquals(300f, p.x, 0.01f)
    }
}
