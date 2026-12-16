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
}
