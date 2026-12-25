package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.ScanLooks
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.7.4: the board look keeps thin print and still makes the paper white. */
class Board174Test {
    private fun gray(v: Int) = (0xff shl 24) or (v * 0x010101)
    private fun red(p: Int) = p shr 16 and 255
    private fun look(v: Int, dark: Int) = intArrayOf(gray(v)).also { ScanLooks.whiteboard(it, byteArrayOf(dark.toByte())) }[0]

    @Test fun paperIsWhite() { assertTrue(red(look(235, 0)) == 255); assertTrue("grain stays white", red(look(225, 8)) == 255) }
    @Test fun faintThinPrintStays() { assertTrue(red(look(205, 45)) < 180) }
    @Test fun blackStaysBlack() { assertTrue(red(look(40, 200)) < 20) }
    @Test fun blackPrintGetsNoColouredSeam() {
        val p = intArrayOf((0xff shl 24) or (120 shl 16) or (108 shl 8) or 108).also { ScanLooks.whiteboard(it, byteArrayOf(0)) }[0]
        assertTrue(red(p) - (p and 255) < 20)
    }
    @Test fun markerColourStaysStrong() {
        val p = intArrayOf((0xff shl 24) or (200 shl 16) or (40 shl 8) or 40).also { ScanLooks.whiteboard(it, byteArrayOf(0)) }[0]
        assertTrue(red(p) > 200 && (p and 255) < 30)
    }
}
