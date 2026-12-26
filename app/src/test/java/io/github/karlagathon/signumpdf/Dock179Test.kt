package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.workspace.Dock179
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.7.9: the three icons on the left never lie under a bar */
class Dock179Test {
    @Test fun inTheMiddleWhileThereIsRoom() { assertEquals(315f, Dock179.place(800f, 170f, null, null, 8f)!!, .01f); assertEquals(315f, Dock179.place(800f, 170f, 700f, 790f, 8f)!!, .01f); assertEquals(315f, Dock179.place(800f, 170f, 10f, 90f, 8f)!!, .01f) }
    @Test fun theyStepAsideForABar() { val y = Dock179.place(800f, 170f, 400f, 790f, 8f)!!; assertEquals(222f, y, .01f); val z = Dock179.place(800f, 170f, 100f, 500f, 8f)!!; assertEquals(508f, z, .01f) }
    @Test fun withoutRoomTheyWait() { assertNull(Dock179.place(330f, 170f, 120f, 325f, 8f)); assertNull(Dock179.place(150f, 170f, null, null, 8f)) }
    @Test fun neverOnTheBar() { for (room in 300..1400 step 50) for (top in 0 until room step 20) for (high in listOf(80, 160, 300)) { val b = minOf(top + high, room).toFloat(); Dock179.place(room.toFloat(), 170f, top.toFloat(), b, 8f)?.let { y -> assertTrue("$room $top $b $y", y >= 0f && y + 170f <= room && (y + 170f <= top || y >= b)) } } }
}
