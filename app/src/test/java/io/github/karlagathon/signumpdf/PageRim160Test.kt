package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.PageRim160
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max

/** 1.6.0 (owner's video 23.12.2026): the edge of a page is cleaned without touching the print */
class PageRim160Test {
    private val w = 640; private val h = 900
    /** a made-up letter: small print near the lower edge, the light falls off towards the bottom and the left */
    private fun letter(dim: Boolean = true) = IntArray(w * h) { i ->
        val x = i % w; val y = i / w
        val paper = if (!dim) 225 else (172 - 46f * (y / h.toFloat()) * (y / h.toFloat()) - 14f * (1 - x / w.toFloat())).toInt()
        val print = (y in 852..882 && x in 22..600 && (y / 5) % 2 == 0 && (x / 3) % 3 != 0) || (y in 200..700 && x in 60..500 && (y / 7) % 3 == 0 && (x / 4) % 3 != 0) || (x in 14..15 && y in 846..886)
        if (print) paper / 3 else paper
    }

    @Test fun paperInTheShadowIsPaper() {
        assertNull("nothing is painted", PageRim160.wedges(letter(), w, h)); assertArrayEquals(intArrayOf(0, 0, 0, 0), PageRim160.trim(letter(), w, h))
        assertNull(PageRim160.wedges(letter(false), w, h))
    }

    /** 1.7.7: the lower edge is lifted and lies in a deep soft shadow, small print in it */
    @Test fun printInADeepSoftShadowStays() {
        val g = IntArray(w * h) { i ->
            val x = i % w; val y = i / w; val paper = 150 - (max(0, y - 730) * 60 / 170)
            if (y in 858..884 && x in 40..600 && (y / 5) % 2 == 0 && (x / 3) % 3 != 0 || y == 890) paper / 3 else paper
        }
        val r = PageRim160.wedges(g, w, h)
        assertTrue("painted: ${r?.runs?.get(3)?.count { it > 0 }}", r == null || r.runs[3].all { it == 0 })
    }

    /** 1.7.8: a letterhead band close to the upper edge, and a wedge of a dark chair above the white margin */
    @Test fun theChairAboveALetterheadGoes() {
        fun chair(x: Int) = 3 + 14 * x / w
        val g = IntArray(w * h) { i -> val x = i % w; val y = i / w; if (y < chair(x)) 30 else if (y in 34..110 && x in 14..620) 95 else 215 }
        val r = PageRim160.wedges(g, w, h); assertNotNull(r)
        for (x in 40 until w - 40) assertTrue("line $x: ${r!!.runs[2][x]} of ${chair(x)}", r.runs[2][x] in chair(x) - 2..chair(x) + 3)
    }

    @Test fun theTableBesideThePageGoesAndThePrintStays() {
        val g = letter(); fun table(y: Int) = 12 * (h - y) / h     // a wedge on the left: 12 px at the top, nothing at the bottom
        for (y in 0 until h) for (x in 0 until table(y)) g[y * w + x] = 60 + (x * 7 + y * 3) % 20
        val r = PageRim160.wedges(g, w, h); assertNotNull(r)
        for (y in 20 until h - 20) assertTrue("line $y: ${r!!.runs[0][y]} of ${table(y)}", r.runs[0][y] in table(y) - 1..table(y) + 2)
        assertTrue("the small print", (846..886).all { r!!.runs[0][it] < 14 }); assertEquals(0, r!!.runs[3].max()); assertEquals(0, r.runs[1].max())
        assertTrue("the colour of the paper right there", r.level[0][880] < r.level[0][60])
    }

    @Test fun anEvenStripIsCutAlsoInDimLight() {
        val g = letter(); for (y in h - 6 until h) for (x in 0 until w) g[y * w + x] = 40
        assertEquals(7, PageRim160.trim(g, w, h)[3]); assertEquals(0, PageRim160.trim(g, w, h)[2])
    }

    @Test fun ofAWedgeOnlyTheCommonPartIsCut() {
        val g = letter(); fun table(y: Int) = 2 + 14 * (h - y) / h
        for (y in 0 until h) for (x in 0 until table(y)) g[y * w + x] = 50
        assertTrue(PageRim160.trim(g, w, h)[0] in 3..9)
    }

    @Test fun theBandUnderItsOwnAddressIsNotPaintedOver() {
        // a made-up folder back: a dark band at the foot with light lettering close to the lower edge
        val g = IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            if (y < 780) 235 else if (y in 852..878 && x in 140..500 && (x / 6) % 2 == 0) 245 else 30
        }
        val r = PageRim160.wedges(g, w, h)
        assertTrue("nothing under the lettering is painted", r == null || r.runs[3].all { it == 0 })
    }

    /** 1.7.8: a violet band with light lettering begins at the very edge: nothing of it is painted or cut; a brown table there still goes */
    @Test fun aColouredBandAtTheEdgeIsPrint() {
        fun page(colour: Int) = IntArray(w * h) { i -> val x = i % w; val y = i / w
            if (x < 26 && y in 40..h - 40) { if (x in 14..20 && y in 80..h / 2 && (y / 5) % 2 == 0) 0xffe8e0e4.toInt() else colour } else 0xffdcd8d2.toInt() }
        fun grey(p: IntArray) = IntArray(p.size) { ((p[it] shr 16 and 255) * 77 + (p[it] shr 8 and 255) * 150 + (p[it] and 255) * 29) shr 8 }
        val band = page(0xff5a3a60.toInt()); val r = PageRim160.wedges(grey(band), w, h, band)
        assertTrue("band painted", r == null || r.runs[0].all { it == 0 }); assertEquals(0, PageRim160.trim(grey(band), w, h, band)[0])
        assertTrue(PageRim160.printed(page(0xffc0446a.toInt()), w, h, 0)[h / 2]); assertTrue(!PageRim160.printed(page(0xff8a5a32.toInt()), w, h, 0)[h / 2]); assertTrue(!PageRim160.printed(page(0xff3a3a3c.toInt()), w, h, 0)[h / 2])
    }

    @Test fun aDarkPageIsLeftAlone() { assertNull(PageRim160.wedges(IntArray(w * h) { 60 }, w, h)) }
}
