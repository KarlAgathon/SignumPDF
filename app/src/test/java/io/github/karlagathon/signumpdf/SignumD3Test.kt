package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.scan.SignumD3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/** SD3, a trial filter of 27.12.2026 */
class SignumD3Test {
    private val w = 1050; private val h = 1485; private val white = -1
    private fun rgb(r: Int, g: Int, b: Int) = (0xff shl 24) or (r shl 16) or (g shl 8) or b
    private fun fill(p: IntArray, x0: Int, y0: Int, x1: Int, y1: Int, c: Int) { for (y in y0 until y1) for (x in x0 until x1) p[y * w + x] = c }
    /** a page with lines of letters (small bars), a blue signature, a yellow marker, a red panel */
    private fun page(ink: Int): IntArray { val p = IntArray(w * h) { white }
        for (line in 0 until 20) for (k in 0 until 50) { val x = 110 + k * 16; val y = 200 + line * 40; fill(p, x, y, x + 5, y + 14, ink); fill(p, x, y, x + 10, y + 4, ink) }
        for (t in 0 until 300) fill(p, 200 + t, 1200 + (t * 7 % 40), 204 + t, 1204 + (t * 7 % 40), rgb(30, 50, 170))
        fill(p, 110, 1050, 500, 1080, rgb(250, 235, 60)); fill(p, 600, 1050, 900, 1120, rgb(190, 30, 50)); return p }

    @Test fun aCleanPageStaysAsItIs() { val a = page(rgb(20, 20, 20)); val b = a.copyOf(); SignumD3.clean(b, w, h); assertTrue(a.contentEquals(b)) }

    @Test fun grainGoesAndEverythingElseStays() {
        val a = page(rgb(20, 20, 20)); val b = a.copyOf(); val r = Random(3); val specks = ArrayList<Int>()
        repeat(16_000) { val i = (60 + r.nextInt(h - 120)) * w + 60 + r.nextInt(w - 120); if ((-14..14).all { dy -> (-14..14).all { dx -> a[i + dy * w + dx] == white } }) { b[i] = rgb(150, 150, 150); specks += i } }
        SignumD3.clean(b, w, h); assertTrue("${specks.count { b[it] != white }} of ${specks.size}", specks.count { b[it] != white } < specks.size / 20)
        assertTrue(a.indices.all { a[it] == white || a[it] == b[it] })
    }

    @Test fun bluishPrintBecomesBlackAndTheSignatureStaysBlue() {
        val b = page(rgb(30, 35, 60)); SignumD3.clean(b, w, h); val letter = b[206 * w + 112]; assertEquals(letter and 255, letter shr 16 and 255)
        val pen = page(0); assertTrue((0 until 300).all { t -> val i = (1201 + t * 7 % 40) * w + 201 + t; b[i] == pen[i] }); assertEquals(rgb(250, 235, 60), b[1060 * w + 300]); assertEquals(rgb(190, 30, 50), b[1080 * w + 700])
    }

    @Test fun clothAtTheEdgeGoesAnEvenBarStays() {
        val a = page(rgb(20, 20, 20)); val r = Random(5); for (y in 0 until 22) for (x in 0 until w) a[y * w + x] = if ((x / 6 + y / 6) % 2 == 0) rgb(120 + r.nextInt(30), 90, 60) else rgb(225, 220, 215)
        SignumD3.clean(a, w, h); assertTrue((0 until 22 * w).all { a[it] == white })
        val c = page(rgb(20, 20, 20)); fill(c, 0, 0, w, 22, rgb(160, 30, 60)); val before = c.copyOf(); SignumD3.clean(c, w, h); assertTrue(before.contentEquals(c))
    }

    @Test fun itIsOnlyAChoiceForPapers() { assertTrue(ScanFilter.SIGNUM_D3.paperOnly); assertEquals(ScanFilter.SIGNUM_D3, ScanFilter.restore("SIGNUM_D3")); assertEquals(2, ScanFilter.documentOrder.indexOf(ScanFilter.SIGNUM_D3)) }
}
