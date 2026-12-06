package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.CropGeometry
import io.github.karlagathon.signumpdf.scan.ScanEnhance
import io.github.karlagathon.signumpdf.scan.ScanFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 1.2.3 scanner calibration on synthetic pages (no owner photos, no personal data). Reproduces the owner-reported
 * failures: folds turning into heavy black lines, low-light speckle, warm flash cast, stacked sheets.
 * See docs/scanner-benchmark/MANIFEST.md for the case list and the before/after numbers.
 */
class ScanCalibrationTest {
    private class Page(val w: Int, val h: Int, val px: IntArray, val ink: BooleanArray, val fold: BooleanArray)

    private fun page(seed: Int, warm: Boolean, fold: Boolean, low: Boolean): Page {
        val w = 600; val h = 800
        val rnd = java.util.Random(seed.toLong())
        val refl = FloatArray(w * h) { 1f }
        val ink = BooleanArray(w * h); val foldMask = BooleanArray(w * h)
        fun rect(x0: Int, y0: Int, x1: Int, y1: Int, v: Float) {
            for (y in y0 until y1) for (x in x0 until x1) { refl[y * w + x] = minOf(refl[y * w + x], v); ink[y * w + x] = true }
        }
        for (k in 0..6) rect(40, 480 + k * 36, 560, 481 + k * 36, 0.55f)          // 1 px table rules
        for (k in 0..3) rect(40 + k * 173, 480, 41 + k * 173, 697, 0.55f)
        for (row in 0 until 15) for (c in 0 until 46) {                            // 2 px glyph strokes
            if (rnd.nextFloat() < 0.15f) continue
            val x = 40 + c * 11; val y = 60 + row * 26; val v = 0.18f + rnd.nextFloat() * 0.12f
            rect(x, y, x + 2, y + 9, v)
            if (rnd.nextBoolean()) rect(x + 2, y + 7, x + 6, y + 9, v)
        }
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            var r = refl[i]
            if (fold) {
                val d = x - 300f
                r *= 1f - 0.26f * exp(-(d * d) / 98f) + 0.06f * exp(-((d - 14) * (d - 14)) / 72f)
                val dy = y - 230f
                r *= 1f - 0.2f * exp(-(dy * dy) / 50f)
                if ((abs(d) < 12 || abs(dy) < 9) && !ink[i]) foldMask[i] = true
            }
            r *= 1f - 0.04f * (sin(x / 23f + y / 31f) * cos(y / 17f))
            var light = 0.95f - 0.35f * (x.toFloat() / w) * (y.toFloat() / h)
            if (low) light *= 0.42f
            val noise = (rnd.nextGaussian() * if (low) 0.025 else 0.01).toFloat()
            fun c(m: Float) = ((r * light * m + noise) * 255).roundToInt().coerceIn(0, 255)
            out[i] = (0xFF shl 24) or (c(1f) shl 16) or (c(if (warm) 0.86f else 1f) shl 8) or c(if (warm) 0.70f else 1f)
        }
        return Page(w, h, out, ink, foldMask)
    }

    private fun share(result: IntArray, mask: BooleanArray, black: Boolean = true): Double {
        var n = 0; var k = 0
        for (i in result.indices) if (mask[i]) { n++; if (((result[i] and 0xff) < 128) == black) k++ }
        return k.toDouble() / maxOf(1, n)
    }

    @Test fun foldStaysWhiteAndTextStaysBlackInNormalLight() {
        val p = page(2, warm = true, fold = true, low = false)
        val bw = ScanEnhance.apply(p.px, p.w, p.h, ScanFilter.DOCUMENT_BW_EXPLICIT)
        assertTrue("ink kept ${share(bw, p.ink)}", share(bw, p.ink) > 0.995)
        // before 1.2.3: 56 % of the fold area became black
        assertTrue("fold black ${share(bw, p.fold)}", share(bw, p.fold) < 0.03)
    }

    @Test fun lowLightWrinkledPageHasLittleSpeckleAndKeepsFineLines() {
        val p = page(3, warm = false, fold = true, low = true)
        val bw = ScanEnhance.apply(p.px, p.w, p.h, ScanFilter.DOCUMENT_BW_EXPLICIT)
        val paper = BooleanArray(p.px.size) { !p.ink[it] && !p.fold[it] }
        // before 1.2.3: 24 % of plain paper became black speckle and 55 % of the fold
        assertTrue("speckle ${share(bw, paper)}", share(bw, paper) < 0.04)
        assertTrue("fold black ${share(bw, p.fold)}", share(bw, p.fold) < 0.25)
        assertTrue("ink kept ${share(bw, p.ink)}", share(bw, p.ink) > 0.98)
    }

    @Test fun automaticBlackAndWhiteNoLongerFallsBackToGrayOnACleanPage() {
        val p = page(1, warm = false, fold = false, low = false)
        var fallback = false
        val bw = ScanEnhance.apply(p.px, p.w, p.h, ScanFilter.DOCUMENT_BW) { fallback = true }
        assertFalse("clean page fell back to grayscale", fallback)
        assertTrue(share(bw, p.ink) > 0.995)
    }

    @Test fun boldStrokesAreFilledNotHollow() {
        val w = 1200; val h = 1200
        val px = IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            val v = if (x in 100..139 && y in 60..240) 40 else 235
            0xff000000.toInt() or (v * 0x010101)
        }
        val bw = ScanEnhance.apply(px, w, h, ScanFilter.DOCUMENT_BW_EXPLICIT)
        var black = 0
        for (y in 60..240) for (x in 100..139) if (bw[y * w + x] == 0xff000000.toInt()) black++
        assertTrue("bold stroke filled $black", black > 40 * 181 * 0.98)
    }

    @Test fun warmFlashCastIsRemovedFromPaper() {
        val p = page(4, warm = true, fold = false, low = false)
        val scan = ScanEnhance.apply(p.px, p.w, p.h, ScanFilter.SCAN)
        var rg = 0.0; var gb = 0.0; var n = 0
        for (i in scan.indices) if (!p.ink[i]) {
            val c = scan[i]; rg += (c shr 16 and 255) - (c shr 8 and 255); gb += (c shr 8 and 255) - (c and 255); n++
        }
        assertTrue("paper cast r-g ${rg / n} g-b ${gb / n}", abs(rg / n) < 2 && abs(gb / n) < 2)
    }

    @Test fun stackedSheetsAreAmbiguousButOneClearPageIsNot() {
        val top = floatArrayOf(0.15f, 0.12f, 0.85f, 0.12f, 0.85f, 0.88f, 0.15f, 0.88f)
        val below = floatArrayOf(0.10f, 0.05f, 0.92f, 0.08f, 0.90f, 0.95f, 0.08f, 0.93f)
        val sameEdgeTwice = floatArrayOf(0.151f, 0.121f, 0.849f, 0.12f, 0.851f, 0.879f, 0.15f, 0.881f)
        assertTrue(CropGeometry.ambiguous(top, 1.0, listOf(below to 0.97)))
        assertFalse("a weak second boundary is no doubt", CropGeometry.ambiguous(top, 1.0, listOf(below to 0.6)))
        assertFalse("the same edge found twice is no doubt", CropGeometry.ambiguous(top, 1.0, listOf(sameEdgeTwice to 1.0)))
    }
}
