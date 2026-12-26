package io.github.karlagathon.signumpdf.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** owner 26.12.2026: on by default, and off stays off */
class DiagnosticsDefault178Test {
    @Test fun onFromTheFirstStartAndOffStaysOff() {
        assertTrue(Diagnostics.startsOn(null, false)); assertTrue(Diagnostics.startsOn("auto", false)); assertTrue(Diagnostics.startsOn("on", true))
        assertFalse(Diagnostics.startsOn("off", false)); assertFalse(Diagnostics.startsOn(null, true))
    }
}
