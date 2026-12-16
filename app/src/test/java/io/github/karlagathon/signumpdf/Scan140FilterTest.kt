package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.ScanEnhance
import io.github.karlagathon.signumpdf.scan.ScanFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.4.0 (owner 16.12.2026): blue pen keeps the page in colour; a brown shadow from strong top light is evened out */
class Scan140FilterTest {
    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    private fun note(w: Int, h: Int) = IntArray(w * h) { i ->
        val x = i % w; val y = i / w
        val shadow = x < w / 3 && y > h * 2 / 3                               // a brown shadow bottom-left (strong top light)
        val printed = y % 20 in 8..10 && x in 20 until w - 20 && (x / 3) % 2 == 0
        val pen = y in 60..62 && x in 30..140 && (x / 2) % 3 != 0
        when { printed -> rgb(25, 25, 25); pen -> rgb(40, 70, 190); shadow -> rgb(172, 152, 122); else -> rgb(238, 234, 226) }
    }

    @Test fun bluePenKeepsColour() {
        val w = 240; val h = 180
        assertEquals(ScanFilter.DOCUMENT_COLOR, ScanEnhance.resolveAuto(note(w, h), w, h))
    }

    @Test fun colourLookRemovesTheBrownShadow() {
        val w = 240; val h = 180
        val out = ScanEnhance.apply(note(w, h), w, h, ScanFilter.DOCUMENT_COLOR)
        val shade = (0 until w * h).filter { val x = it % w; val y = it / w; x in 8 until w / 3 - 8 && y in h * 2 / 3 + 8 until h - 4 && y % 20 !in 6..12 }
        fun lum(c: Int) = ((c ushr 16 and 255) * 299 + (c ushr 8 and 255) * 587 + (c and 255) * 114) / 1000
        assertTrue("shadow became paper: " + shade.count { lum(out[it]) >= 225 } + "/" + shade.size, shade.count { lum(out[it]) >= 225 } > shade.size * 0.9)
        val pen = (30..140).filter { (it / 2) % 3 != 0 }.map { out[61 * w + it] }
        assertTrue("blue pen stays blue", pen.count { (it and 255) > (it ushr 16 and 255) + 40 } > pen.size / 2)
    }

    @Test fun documentKeepsBlueInkAndWhitePaper() {
        val w = 240; val h = 180
        val out = ScanEnhance.apply(note(w, h), w, h, ScanFilter.DOCUMENT_CLEAN)
        val pen = (30..140).filter { (it / 2) % 3 != 0 }.map { out[61 * w + it] }
        assertTrue("blue pen stays blue", pen.count { (it and 255) > (it ushr 16 and 255) + 40 } > pen.size / 2)
        val paper = (0 until w * h).filter { val y = it / w; val x = it % w; y % 20 !in 6..12 && y !in 56..66 && x > 5 && x < w - 5 }
        assertTrue("paper white, also in the shadow", paper.count { out[it] and 255 >= 235 && (out[it] ushr 16 and 255) >= 235 } > paper.size * 0.9)
    }
}
