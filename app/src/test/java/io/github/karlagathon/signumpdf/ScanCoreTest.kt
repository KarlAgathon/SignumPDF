package io.github.karlagathon.signumpdf

import org.junit.Assert.assertFalse
import io.github.karlagathon.signumpdf.scan.IdCardLayout
import io.github.karlagathon.signumpdf.scan.QuadDetector
import io.github.karlagathon.signumpdf.scan.ScanEnhance
import io.github.karlagathon.signumpdf.scan.ScanFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Pure-Kotlin scanner core: page-edge detection and the "scanned look". */
class ScanCoreTest {
    private val W = 600; private val H = 800
    // a tilted page: TL, TR, BR, BL in pixels
    private val page = floatArrayOf(130f, 110f, 470f, 95f, 495f, 560f, 150f, 585f)

    private fun inside(x: Float, y: Float, q: FloatArray): Boolean {
        var sign = 0
        for (i in 0 until 4) {
            val ax = q[i * 2]; val ay = q[i * 2 + 1]; val bx = q[(i + 1) % 4 * 2]; val by = q[(i + 1) % 4 * 2 + 1]
            val c = (bx - ax) * (y - ay) - (by - ay) * (x - ax)
            val s = if (c >= 0) 1 else -1
            if (sign == 0) sign = s else if (s != sign) return false
        }
        return true
    }

    /** white paper with "text" and table lines on a light desk, a strong desk edge below, plus noise */
    private fun scene(desk: Int, paper: Int): IntArray {
        val g = IntArray(W * H)
        val rnd = java.util.Random(7)
        for (y in 0 until H) for (x in 0 until W) {
            var v = if (y > 660) 95 else desk                                       // desk front edge / floor
            if (inside(x + 0f, y + 0f, page)) {
                v = paper
                val u = (x - 150) ; val r = (y - 140)
                if (r in 0..380 && r % 22 in 0..3 && u in 20..300 && (u / 7) % 3 != 0) v = 40     // text rows
                if (r in 200..202 && u in 0..320) v = 30                             // a table line
            }
            g[y * W + x] = (v + rnd.nextInt(7) - 3).coerceIn(0, 255)
        }
        return g
    }

    private fun assertNear(exp: FloatArray, got: FloatArray, tol: Float) {
        for (i in 0 until 8) assertTrue("corner $i: ${got.toList()} vs ${exp.toList()}", abs(exp[i] - got[i]) < tol)
    }

    @Test fun findsWhitePageOnLightDeskNotTheDeskEdgeOrTableLines() {
        val q = QuadDetector.detect(scene(desk = 205, paper = 222), W, H)
        assertNotNull(q)
        val exp = FloatArray(8) { page[it] / if (it % 2 == 0) W else H }
        assertNear(exp, q!!, 0.035f)
    }

    @Test fun findsPageOnDarkDesk() {
        val q = QuadDetector.detect(scene(desk = 70, paper = 230), W, H)
        assertNotNull(q)
        assertNear(FloatArray(8) { page[it] / if (it % 2 == 0) W else H }, q!!, 0.035f)
    }

    @Test fun nothingOnAnEmptyDesk() {
        val g = IntArray(W * H) { 200 + (it * 31 % 5) }
        assertEquals(null, QuadDetector.detect(g, W, H))
    }

    @Test fun bookSplitsIntoTwoHalves() {
        val (l, r) = QuadDetector.splitBook(floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f))
        assertEquals(0.5f, l[2], 1e-4f); assertEquals(0.5f, l[4], 1e-4f)
        assertEquals(0.5f, r[0], 1e-4f); assertEquals(1f, r[2], 1e-4f)
    }

    @Test fun scanLookMakesShadowedPaperWhiteAndKeepsInkDark() {
        val w = 400; val h = 300
        val px = IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            // paper with a shadow from dark (left) to bright (right) and a yellowish cast
            val light = 140 + (x * 100 / w)
            var r = light; var g = light - 6; var b = light - 30
            if (y in 140..150 && x in 40..360) { r = light / 4; g = light / 4; b = light / 4 } // ink line
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val out = ScanEnhance.apply(px, w, h, ScanFilter.SCAN)
        fun lum(c: Int) = ((c shr 16) and 255) * 0.299 + ((c shr 8) and 255) * 0.587 + (c and 255) * 0.114
        // paper in the shadow and in the light both become (almost) white, without the yellow cast
        for (x in listOf(10, 200, 390)) {
            val c = out[60 * w + x]
            assertTrue("paper at x=$x is ${Integer.toHexString(c)}", lum(c) > 245 && abs(((c shr 16) and 255) - (c and 255)) < 12)
        }
        // ink stays dark
        assertTrue(lum(out[145 * w + 200]) < 90)
        val bw = ScanEnhance.apply(px, w, h, ScanFilter.BW)
        assertEquals(0xFFFFFFFF.toInt(), bw[60 * w + 20]); assertEquals(0xFF000000.toInt(), bw[145 * w + 200])
    }

    @Test fun documentFilterKeepsThinGlyphsBlackOnShadowedPaper() {
        val width = 400
        val height = 300
        fun ink(x: Int, y: Int) = x in 20..379 && y in 72..228 && (x % 18 == 0 || y % 26 == 0)
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            val paper = 100 + x * 145 / width
            val level = if (ink(x, y)) paper * 3 / 5 else paper
            0xff000000.toInt() or (level * 0x010101)
        }

        val output = ScanEnhance.apply(pixels, width, height, ScanFilter.DOCUMENT_BW)
        var blackInk = 0
        var totalInk = 0
        var whitePaper = 0
        for (i in pixels.indices) {
            if (ink(i % width, i / width)) {
                totalInk++
                if (output[i] == 0xff000000.toInt()) blackInk++
            } else if (output[i] == -1) whitePaper++
        }
        assertTrue("Thin-stroke coverage: ${blackInk.toFloat() / totalInk}", blackInk > totalInk * 0.99)
        assertTrue("White paper pixels: $whitePaper", whitePaper > (pixels.size - totalInk) * 0.99)
    }

    @Test fun filterOrderAndLegacySessionNamesStayConsistent() {
        // next update: Auto, Document, Colour, Original first; every older look still offered under "Other filters"
        assertEquals(listOf(ScanFilter.AUTO, ScanFilter.SIGNUM_D2, ScanFilter.SIGNUM_D3, ScanFilter.DOCUMENT_CLEAN, ScanFilter.DOCUMENT_COLOR, ScanFilter.ORIGINAL), ScanFilter.documentOrder.take(6))
        assertTrue(ScanFilter.documentOrder.containsAll(listOf(ScanFilter.DOCUMENT_BW, ScanFilter.GRAY, ScanFilter.SCAN)))
        assertEquals(ScanFilter.ORIGINAL, ScanFilter.restore("ORIGINAL"))
        assertEquals(ScanFilter.SCAN, ScanFilter.restore("SCAN"))
        assertEquals(ScanFilter.DOCUMENT_BW, ScanFilter.restore(""))
    }

    @Test fun continuousCaptureWaitsForPageTurnAndStability() {
        val state = io.github.karlagathon.signumpdf.scan.PageTurnCapture()
        val first = IntArray(64) { 200 }
        val second = IntArray(64) { 165 }
        assertTrue(state.canCapture(first, stable = true))
        state.captured(first)
        repeat(5) { assertTrue(!state.canCapture(first, stable = true)) }
        repeat(3) { assertTrue(!state.canCapture(second, stable = false)) }
        assertTrue(!state.canCapture(second, stable = false))
        assertTrue(state.canCapture(second, stable = true))
    }

    @Test fun passingHandDoesNotRearmStationaryPageButRemovalAllowsIntentionalDuplicate() {
        val gate = io.github.karlagathon.signumpdf.scan.PageTurnCapture()
        val page = IntArray(192) { (it % 32) - 16 }
        val occlusion = IntArray(192) { 100 - it % 80 }
        gate.captured(page)
        repeat(5) { org.junit.Assert.assertFalse(gate.canCapture(occlusion, stable = false)) }
        repeat(8) { org.junit.Assert.assertFalse(gate.canCapture(page, stable = true)) }
        // 1.2.7: a short flicker of the outline (busy background) is not "taken away" …
        repeat(6) { org.junit.Assert.assertFalse(gate.canCapture(null, stable = false)) }
        org.junit.Assert.assertFalse(gate.canCapture(page, stable = true))
        // … about two seconds without the page are
        repeat(12) { org.junit.Assert.assertFalse(gate.canCapture(null, stable = false)) }
        assertTrue(gate.canCapture(page, stable = true))
    }

    @Test fun googleEdgeCheckKeepsMonochromeHeadersAndOutsideMarks() {
        val w = 500
        val h = 500
        fun crop(rgb: Int, marked: Boolean): FloatArray {
            val image = IntArray(w*h) { if (it / w < 20) rgb else -1 }
            if (marked) image[10*w+33] = android.graphics.Color.BLACK
            return io.github.karlagathon.signumpdf.scan.GoogleScanEdges.crop(image,w,h)
        }
        val unchanged = floatArrayOf(0f,0f,1f,0f,1f,1f,0f,1f)
        org.junit.Assert.assertArrayEquals(unchanged, crop(0xff242424.toInt(),false), 0f)
        org.junit.Assert.assertArrayEquals(unchanged, crop(0xff604530.toInt(),true), 0f)
        val cleanBorder = crop(0xff604530.toInt(),false)
        assertTrue(cleanBorder[1] > .02f && cleanBorder[1] < .04f)
        assertEquals(1f,cleanBorder[5],0f)
    }

    @Test fun horizontalDocumentWithMatchingCameraOutlinePassesBoundaryReview() {
        val camera = floatArrayOf(.15f, .29f, .80f, .29f, .80f, .65f, .15f, .65f)
        val still = floatArrayOf(.16f, .28f, .81f, .28f, .81f, .65f, .16f, .65f)
        val partial = floatArrayOf(.15f, .49f, .80f, .49f, .80f, .65f, .15f, .65f)
        val decision = io.github.karlagathon.signumpdf.scan.CropDecision
        assertTrue(decision.confirmedOuterBoundary(decision.decide(still, camera), camera, 3))
        assertFalse(decision.confirmedOuterBoundary(decision.decide(still, camera), camera, 2))
        assertFalse(decision.confirmedOuterBoundary(decision.decide(still, null), null, 4))
        assertFalse(decision.confirmedOuterBoundary(decision.decide(partial, camera), camera, 4))
    }

    @Test fun rejectedAutoCaptureDoesNotRepeatOnTheSameScene() {
        val gate = io.github.karlagathon.signumpdf.scan.PageTurnCapture()
        val rejected = IntArray(192) { if (it < 96) -35 else 35 }
        val changed = IntArray(192) { -rejected[it] }
        gate.captured(rejected)
        repeat(30) {
            assertFalse(gate.canCapture(rejected.map { it + it % 4 }.toIntArray(), stable = true))
        }
        repeat(3) { assertFalse(gate.canCapture(changed, stable = true)) }
        assertTrue(gate.canCapture(changed, stable = true))
    }

    @Test fun idCardFrontAndBackOnOneA4Page() {
        val aspect = 85.6f / 54f
        for (scale in IdCardLayout.scales) {
            val (front, back) = IdCardLayout.place(listOf(aspect, aspect), scale)
            assertEquals(85.6f * scale / 100, front.w, .001f)
            assertEquals(54f * scale / 100, back.h, .001f)
            assertEquals(18f, back.y - front.y - front.h, .001f)
            assertEquals(IdCardLayout.WIDTH / 2f, front.x + front.w / 2f, .001f)
            assertEquals(IdCardLayout.HEIGHT, front.y + back.y + back.h, .001f)
            val centered = IdCardLayout.place(listOf(1f), scale).single()
            assertEquals(centered.h, centered.w, .001f)
            assertEquals(IdCardLayout.HEIGHT / 2f, centered.y + centered.h / 2f, .001f)
        }
    }
    @Test fun documentFilterKeepsPreprocessedBlackWhiteWithoutRetoning() {
        val width = 128
        val height = 80
        val source = IntArray(width * height) { if (it / width in 20..24 && it % width in 10..110) 0xff080808.toInt() else -1 }
        org.junit.Assert.assertArrayEquals(source, ScanEnhance.apply(source, width, height, ScanFilter.DOCUMENT_BW))
    }

    @Test fun documentFilterRetainsPaleFineTableRulesOrFallsBack() {
        val width = 240
        val height = 160
        fun ink(x: Int, y: Int) = x in 20..219 && (y == 40 || y == 80 || y == 120 || (y in 56..65 && x % 9 == 0))
        val source = IntArray(width * height) {
            val x = it % width
            val v = if (ink(x, it / width)) 231 else 244 + x / 24
            0xff000000.toInt() or (v * 0x010101)
        }
        var fallback = false
        val result = ScanEnhance.apply(source, width, height, ScanFilter.DOCUMENT_BW) { fallback = true }
        for (i in result.indices) if (ink(i % width, i / width)) {
            org.junit.Assert.assertTrue((result[i] and 255) < (result[i - 1 - (i % width - 18)] and 255))
        }
        if (fallback) org.junit.Assert.assertArrayEquals(source, result)
        val explicit = ScanEnhance.apply(source, width, height, ScanFilter.DOCUMENT_BW_EXPLICIT) {
            throw AssertionError("Explicit black and white must not fall back to grayscale")
        }
        assertTrue(explicit.all { it == -1 || it == 0xff000000.toInt() })
        assertTrue(explicit.any { it == 0xff000000.toInt() })
        assertEquals(ScanFilter.DOCUMENT_BW_EXPLICIT, ScanFilter.restore(ScanFilter.DOCUMENT_BW_EXPLICIT.name))
    }

    @Test fun continuousCaptureRejectsEmptyInitialFingerprint() {
        val gate = io.github.karlagathon.signumpdf.scan.PageTurnCapture()
        assertTrue(!gate.canCapture(intArrayOf(), stable = true))
        assertTrue(!gate.canCapture(null, stable = true))
        assertTrue(gate.canCapture(IntArray(64) { 100 }, stable = true))
    }

    @Test fun invalidFingerprintClearsAccumulatedMotionEvidence() {
        val gate = io.github.karlagathon.signumpdf.scan.PageTurnCapture()
        val first = IntArray(64) { 100 }
        val similar = IntArray(64) { if (it < 8) 130 else 100 }
        gate.captured(first)
        repeat(3) { assertTrue(!gate.canCapture(similar, stable = false, movingPage = true)) }
        assertTrue(!gate.canCapture(intArrayOf(), stable = false))
        repeat(5) { assertTrue(!gate.canCapture(similar, stable = true)) }
    }
}
