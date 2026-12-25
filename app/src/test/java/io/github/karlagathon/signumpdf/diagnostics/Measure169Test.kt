package io.github.karlagathon.signumpdf.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Measure169Test {
    @Test fun aWholeScanIsCounted() {
        val c = Measure169.Clock()
        c.enter(1000); c.tap(); c.ready(1900); c.ready(5000); c.shot(6000); c.shown(7500); c.tap(); c.retake()
        assertEquals(Measure169.Scan(900, 4100, 1500, 3000, 2, 1), c.done(10_500))
        assertNull(c.done(11_000))
    }

    @Test fun aMissingStepLeavesTheScanOut() {
        val c = Measure169.Clock()
        c.enter(0); c.shot(10); c.shown(20); assertNull(c.done(30))
        c.enter(0); c.ready(5); c.leave(); c.shot(10); assertNull(c.done(30))
    }

    @Test fun numbers() {
        assertNull(Measure169.average(emptyList()))
        assertEquals(Measure169.Scan(2, 3, 4, 5, 2, 0), Measure169.average(listOf(Measure169.Scan(1, 2, 3, 4, 1, 0), Measure169.Scan(3, 4, 5, 6, 3, 0))))
        assertEquals(25, Measure169.cpu(2000, 1000, 8))
        assertNull(Measure169.cpu(1, 0, 8))
        assertNull(Measure169.perTenMinutes(1, 60_000))
        assertEquals(2f, Measure169.perTenMinutes(1, 300_000)!!, .001f)
        assertTrue(Measure169.cameBack(200, 220)); assertFalse(Measure169.cameBack(200, 221))
    }
}
