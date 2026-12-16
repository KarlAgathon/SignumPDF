package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.CropCheck
import io.github.karlagathon.signumpdf.scan.CropDecision
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 1.4.3 (owner 16.12.2026): two printed sheets side by side on a woven blanket. The automatic crop cut through the
 * print of both sheets while Auto-detect edges found the left page; the automatic crop must now take that outline.
 */
class Crop143Test {
    private val w = 900; private val h = 1200

    private fun rect(x0: Float, y0: Float, x1: Float, y1: Float) = floatArrayOf(x0, y0, x1, y0, x1, y1, x0, y1)

    private fun scene(): IntArray {
        val px = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val weave = if ((x / 9 + y / 9) % 2 == 0) 150 else 172      // soft blanket texture (< 40 levels)
            px[y * w + x] = grey(weave)
        }
        sheet(px, 0.15f, 0.12f, 0.70f, 0.80f)
        sheet(px, 0.72f, 0.08f, 0.99f, 0.75f)
        return px
    }

    private fun grey(v: Int) = (0xFF shl 24) or (v shl 16) or (v shl 8) or v

    /** white paper with a 7 % margin and lines of "words" */
    private fun sheet(px: IntArray, fx0: Float, fy0: Float, fx1: Float, fy1: Float) {
        val x0 = (fx0 * w).toInt(); val x1 = (fx1 * w).toInt(); val y0 = (fy0 * h).toInt(); val y1 = (fy1 * h).toInt()
        val mx = ((x1 - x0) * 0.07f).toInt(); val my = ((y1 - y0) * 0.07f).toInt()
        for (y in y0 until y1) for (x in x0 until x1) {
            val tx = x - x0 - mx; val ty = y - y0 - my
            val text = x in x0 + mx until x1 - mx && y in y0 + my until y1 - my && ty % 20 in 6..13 && ((tx + (ty / 20) * 17) % 42 + 42) % 42 < 30
            px[y * w + x] = grey(if (text) 30 else 245)
        }
    }

    private val page = rect(0.15f, 0.12f, 0.70f, 0.80f)
    private val wrong = rect(0.38f, 0.10f, 0.82f, 0.66f)

    @Test fun wrongCropAcrossTwoSheetsTakesTheAutoDetectOutline() {
        val px = scene()
        assertTrue(CropCheck.sidesCuttingPrint(px, w, h, wrong) > 0)
        assertTrue(CropCheck.sidesCuttingPrint(px, w, h, page) == 0)
        assertTrue(CropDecision.preferAutoDetect(px, w, h, wrong, page, uncertain = false))
        assertTrue(CropDecision.preferAutoDetect(px, w, h, wrong, page, uncertain = true))
    }

    @Test fun goodCropIsKept() {
        val px = scene()
        val other = rect(0.16f, 0.13f, 0.69f, 0.79f)
        assertFalse(CropDecision.preferAutoDetect(px, w, h, page, other, uncertain = false))
    }

    @Test fun neverReplacedByAnOutlineThatCutsPrint() {
        val px = scene()
        assertFalse(CropDecision.preferAutoDetect(px, w, h, page, wrong, uncertain = true))
    }

    @Test fun uncertainPageIsNotShrunkToTheTextBlock() {
        val px = scene()
        val block = rect(0.19f, 0.165f, 0.66f, 0.755f)
        assertFalse(CropDecision.preferAutoDetect(px, w, h, page, block, uncertain = true))
    }

    /** a small receipt beside an A4 page, on a white table: the page is found, the receipt never cut into */
    @Test fun differentSizesOnWhiteTable() {
        val px = IntArray(w * h) { grey(250) }
        sheet(px, 0.05f, 0.10f, 0.62f, 0.85f)
        sheet(px, 0.66f, 0.30f, 0.95f, 0.60f)
        val a4 = rect(0.05f, 0.10f, 0.62f, 0.85f)
        val across = rect(0.30f, 0.20f, 0.80f, 0.70f)
        assertTrue(CropCheck.sidesCuttingPrint(px, w, h, across) > 0)
        assertTrue(CropDecision.preferAutoDetect(px, w, h, across, a4, uncertain = false))
    }

    /** an overlapping second sheet: an outline over both cuts print, the top page alone does not */
    @Test fun overlappingSheets() {
        val px = scene()
        sheet(px, 0.55f, 0.40f, 0.95f, 0.95f)           // lies over the lower right corner of the first page
        val top = rect(0.55f, 0.40f, 0.95f, 0.95f)
        val across = rect(0.30f, 0.30f, 0.80f, 0.90f)
        assertTrue(CropDecision.preferAutoDetect(px, w, h, across, top, uncertain = true))
    }

    /**
     * Live outline on the VIKING CARE form (owner 16.12.2026): turquoise header on a beige woven sofa; the outline
     * stopped on the header's print. It must move up to the real top of the paper, and a correct outline stays.
     */
    private fun sofaForm(): Pair<IntArray, Pair<Int, Int>> {
        val fw = 600; val fh = 800
        fun c(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        val px = IntArray(fw * fh)
        for (y in 0 until fh) for (x in 0 until fw) {
            val v = if ((x / 7 + y / 7) % 2 == 0) 12 else -12
            px[y * fw + x] = c(192 + v, 182 + v, 166 + v)
        }
        for (y in (0.30f * fh).toInt() until (0.80f * fh).toInt()) for (x in (0.25f * fw).toInt() until (0.70f * fw).toInt()) {
            val fy = y.toFloat() / fh; val fx = x.toFloat() / fw
            px[y * fw + x] = if (fy < 0.42f) {
                val text = listOf(0.32f, 0.35f, 0.388f).any { r0 -> fy >= r0 && fy < r0 + 0.024f } && (x / 9) % 3 == 0 &&
                    fx < 0.67f && fx > 0.28f
                if (text) c(40, 60, 70) else c(175, 215, 222)
            } else {
                val rule = fy < 0.65f && ((x - (0.25f * fw).toInt()) % 40 < 2 || y % 25 < 2)
                if (rule) c(30, 30, 30) else c(245, 245, 245)
            }
        }
        return px to (fw to fh)
    }

    @Test fun liveOutlineMovesPastTheHeaderToThePaperTop() {
        val (px, size) = sofaForm(); val (fw, fh) = size
        val live = floatArrayOf(0.26f, 0.40f, 0.69f, 0.40f, 0.69f, 0.79f, 0.26f, 0.79f)
        val wide = CropCheck.extendPastPrint(px, fw, fh, live)
        assertTrue(wide != null)
        assertTrue("top ${wide!![1]}", wide[1] in 0.29f..0.315f && wide[3] in 0.29f..0.315f)
        assertTrue(wide[5] == 0.79f && wide[7] == 0.79f)                     // the other sides stay
        val good = floatArrayOf(0.25f, 0.30f, 0.70f, 0.30f, 0.70f, 0.80f, 0.25f, 0.80f)
        assertTrue(CropCheck.extendPastPrint(px, fw, fh, good) == null)
    }

    /** a high-contrast woven sofa (as bright as paper): the real page edge — or just outside it — never "cuts print" */
    @Test fun wovenSofaIsNotPrint() {
        val px = IntArray(w * h) { i -> val x = i % w; val y = i / w; grey(60 + ((x * 7 + y * 13) % 9) * 18) }
        sheet(px, 0.15f, 0.12f, 0.70f, 0.80f)
        assertTrue(CropCheck.sidesCuttingPrint(px, w, h, page) == 0)
        assertTrue(CropCheck.sidesCuttingPrint(px, w, h, rect(0.14f, 0.11f, 0.71f, 0.81f)) == 0)
        assertTrue(CropCheck.sidesCuttingPrint(px, w, h, rect(0.38f, 0.30f, 0.82f, 0.66f)) > 0)
    }
}
