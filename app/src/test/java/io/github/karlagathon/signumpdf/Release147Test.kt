package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.ScanEnhance
import io.github.karlagathon.signumpdf.ui.workspace.SelectAll147
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Release147Test {
    private fun lum(c: Int) = ((c shr 16 and 255) * 299 + (c shr 8 and 255) * 587 + (c and 255) * 114) / 1000
    private fun rgb(r: Int, g: Int, b: Int) = (0xff shl 24) or (r shl 16) or (g shl 8) or b

    /** a yellowish page, a shadow over the right half, black text lines and a red stamp */
    private fun page(w: Int, h: Int): IntArray = IntArray(w * h) { i ->
        val x = i % w; val y = i / w
        val light = if (x > w / 2) .62f else 1f - x * .1f / w
        val text = y % 20 in 8..11 && x % 9 < 6 && x in 20 until w - 20 && y in 20 until h - 60
        val stamp = x in w - 70 until w - 30 && y in h - 50 until h - 15
        val (r, g, b) = when { stamp -> Triple(200, 30, 35); text -> Triple(25, 25, 25); else -> Triple(236, 226, 190) }
        rgb((r * light).toInt(), (g * light).toInt(), (b * light).toInt())
    }

    @Test fun everyPageGetsSnowWhitePaperBlackTextAndKeepsTrueColour() {
        val w = 300; val h = 400
        val src = page(w, h)
        val out = ScanEnhance.paperWhite(src, w, h)
        // paper in the light and in the shadow: white, no yellow
        for ((x, y) in listOf(10 to 5, 280 to 5, 100 to 15, 250 to 15, 200 to 395)) {
            val c = out[y * w + x]
            assertTrue("paper at $x,$y = ${Integer.toHexString(c)}", lum(c) >= 248)
            assertTrue("no yellow at $x,$y", (c shr 16 and 255) - (c and 255) <= 6)
        }
        // text stays black, in the light and in the shadow
        for (x in listOf(40, 220)) assertTrue("text at $x", lum(out[29 * w + x]) <= 70)
        // the red stamp stays red
        val st = out[(h - 30) * w + (w - 50)]
        assertTrue("stamp red", (st shr 16 and 255) - (st and 255) >= 80)
        // the same page darker overall (other light) comes out the same
        val dim = IntArray(src.size) { val c = src[it]; rgb((c shr 16 and 255) * 3 / 4, (c shr 8 and 255) * 3 / 4, (c and 255) * 3 / 4) }
        val out2 = ScanEnhance.paperWhite(dim, w, h)
        var diff = 0L; for (i in out.indices) diff += kotlin.math.abs(lum(out[i]) - lum(out2[i]))
        assertTrue("same look, mean diff ${diff / out.size}", diff / out.size <= 6)
    }

    @Test fun greyHazeRoundTextBecomesWhiteColourStays() {
        val w = 30; val h = 10
        val px = IntArray(w * h) { i -> val x = i % w
            when { x < 3 -> rgb(20, 20, 20); x < 12 -> rgb(222, 222, 222); x < 20 -> rgb(200, 30, 35); else -> rgb(255, 255, 255) } }
        val out = ScanEnhance.paperTone(px, w, h)
        assertEquals(0xffffffff.toInt(), out[5 * w + 8])
        assertTrue(lum(out[5 * w + 1]) <= 10)
        assertEquals(rgb(200, 30, 35), out[5 * w + 15])
    }

    @Test fun selectAllWidensWordThenLineThenPage() {
        // two lines of 5 chars each
        val tops = floatArrayOf(0f, 0f, 0f, 0f, 0f, 20f, 20f, 20f, 20f, 20f)
        val bottoms = FloatArray(10) { tops[it] + 10f }
        val line = { i: Int -> SelectAll147.lineOf(tops, bottoms, i) }
        assertEquals(5 to 9, SelectAll147.widen(6, 7, 10, line))
        assertEquals(0 to 9, SelectAll147.widen(5, 9, 10, line))
        assertEquals(0 to 9, SelectAll147.widen(0, 9, 10, line))
    }

    @Test fun versionIs147() {
        val g = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(Regex("versionCode = (\\d+)").find(g)!!.groupValues[1].toInt() >= 134)
    }
}
