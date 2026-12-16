package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.PageTurnCapture
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.4.0: the second text page is taken quickly while the hand shakes, and a shaking first page is never taken twice */
class PageTurn140Test {
    private val rnd = java.util.Random(7)
    private fun shaky(base: IntArray, amount: Int) = IntArray(base.size) { base[it] + rnd.nextInt(2 * amount + 1) - amount }

    @Test fun secondTextPageIsTakenWhileTheHandShakes() {
        val page1 = IntArray(192) { (it * 37 % 23) - 11 }
        val page2 = IntArray(192) { page1[it] + if ((it * 13) % 5 < 2) 16 else -6 }
        val gate = PageTurnCapture()
        gate.captured(page1)
        repeat(30) { assertFalse("same page must not be taken again", gate.canCapture(shaky(page1, 4), true, stationaryChanges = true)) }
        var frames = 0
        while (frames < 10 && !gate.canCapture(shaky(page2, 4), true, stationaryChanges = true)) frames++
        assertTrue("second page taken after $frames frames", frames < 8)
    }

    /** owner check 16.12.2026: at least 20 different pages in a row, each taken once, none twice */
    @Test fun twentyFivePagesInARowEachTakenOnce() {
        val gate = PageTurnCapture()
        var page = IntArray(192) { (it * 37 % 23) - 11 }
        gate.captured(page)
        repeat(25) { n ->
            repeat(20) { assertFalse("page ${n + 1} taken twice", gate.canCapture(shaky(page, 3), true, stationaryChanges = true)) }
            repeat(4) { assertFalse(gate.canCapture(null, false, stationaryChanges = true)) }   // the hand turns the page
            val next = IntArray(192) { i -> ((i * (n + 41) + n * 17) % 29) - 14 }
            var frames = 0
            while (frames < 12 && !gate.canCapture(shaky(next, 3), true, stationaryChanges = true)) frames++
            assertTrue("page ${n + 2} waited $frames frames", frames < 8)
            gate.captured(next)
            page = next
        }
    }

    /** owner 16.12.2026 09:30: after the page was taken away, the next steady page is taken at once — even the same one */
    @Test fun afterThePageWasTakenAwayTheNextIsTakenAtOnce() {
        val gate = PageTurnCapture()
        val page = IntArray(192) { (it * 37 % 23) - 11 }
        gate.captured(page)
        repeat(3) { assertFalse(gate.canCapture(null, false, stationaryChanges = true)) }
        assertTrue(gate.canCapture(page, true, stationaryChanges = true))
    }
}
