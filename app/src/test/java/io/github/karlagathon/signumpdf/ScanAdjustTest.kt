package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.ScanAdjust
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanAdjustTest {
    @Test fun neutralLeavesPixelsUnchanged() {
        val px = intArrayOf(0xFF123456.toInt(), -1, 0xFF000000.toInt(), 0x80FF0000.toInt())
        val copy = px.copyOf()
        ScanAdjust.apply(px, 0, 0)
        assertArrayEquals(copy, px)
    }

    @Test fun brightnessRaisesAndClamps() {
        assertEquals(208, ScanAdjust.level(128, 100, 0))
        assertEquals(48, ScanAdjust.level(128, -100, 0))
        assertEquals(255, ScanAdjust.level(250, 100, 0))
        assertEquals(0, ScanAdjust.level(5, -100, 0))
    }

    @Test fun contrastPivotsOnMidGrey() {
        assertEquals(128, ScanAdjust.level(128, 0, 100))
        assertTrue(ScanAdjust.level(200, 0, 100) > 200)
        assertTrue(ScanAdjust.level(60, 0, 100) < 60)
        assertTrue(ScanAdjust.level(200, 0, -100) < 200)
    }

    @Test fun alphaIsKept() {
        val px = intArrayOf(0x40808080)
        ScanAdjust.apply(px, 50, 0)
        assertEquals(0x40, px[0] ushr 24)
    }

    @Test fun binaryDetection() {
        assertTrue(ScanAdjust.isBinary(intArrayOf(-1, 0xFF000000.toInt())))
        val px = intArrayOf(-1, 0xFF000000.toInt()); ScanAdjust.apply(px, 0, -60)
        assertTrue(!ScanAdjust.isBinary(px))
    }
}
