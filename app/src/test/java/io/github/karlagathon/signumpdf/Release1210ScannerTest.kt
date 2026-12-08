package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.CaptureCountdown
import io.github.karlagathon.signumpdf.scan.SteadyGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.2.10: the scanner of 1.2.4 is back (strict hold, 3-2-1, one picture). Synthetic outlines only. */
class Release1210ScannerTest {
    private fun page(dx: Float = 0f) = floatArrayOf(0.1f + dx, 0.1f, 0.9f + dx, 0.1f, 0.9f + dx, 0.9f, 0.1f + dx, 0.9f)

    @Test fun gate124NeedsEightHundredMillisecondsAndFourStillFrames() {
        val gate = SteadyGate.v124()
        var t = 1_000L
        gate.feed(page(), t)
        repeat(3) { t += 160; gate.feed(page(), t) }
        assertFalse("3 frames / 480 ms is not enough", gate.ready)
        repeat(3) { t += 160; gate.feed(page(), t) }
        assertTrue(gate.ready)
    }

    @Test fun gate124RestartsOnTwoPercentMovement() {
        val gate = SteadyGate.v124()
        var t = 1_000L
        gate.feed(page(), t)
        repeat(5) { t += 160; gate.feed(page(), t) }
        t += 160; gate.feed(page(0.02f), t)
        assertEquals(0f, gate.progress, 0.0001f)
        assertFalse(gate.ready)
    }

    @Test fun lostPageResetsTheGate() {
        val gate = SteadyGate.v124()
        var t = 1_000L
        repeat(7) { gate.feed(page(), t); t += 160 }
        assertTrue(gate.ready)
        gate.feed(null, t)
        assertFalse(gate.ready)
    }

    @Test fun countdownShowsThreeTwoOneAndFiresOnce() {
        val c = CaptureCountdown()
        assertEquals(3, c.update(0, true).first)
        assertEquals(2, c.update(500, true).first)
        assertEquals(1, c.update(1000, true).first)
        val (n, fire) = c.update(1400, true)
        assertNull(n); assertTrue(fire)
        assertFalse(c.update(1500, false).second)
    }
}
