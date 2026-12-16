package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.CaptureCountdown
import io.github.karlagathon.signumpdf.scan.FairScanInput
import io.github.karlagathon.signumpdf.scan.FairScanModel
import io.github.karlagathon.signumpdf.scan.PageTurnCapture
import org.junit.Assert.*
import org.junit.Test

class ScannerBuild30Test {
    @Test fun googleRequiresAnExplicitScannerPreference() {
        val options = io.github.karlagathon.signumpdf.scan.ScannerSelection.entries
        val google = io.github.karlagathon.signumpdf.scan.ScannerProvider.GOOGLE
        assertEquals(listOf(io.github.karlagathon.signumpdf.scan.ScannerSelection.GOOGLE),
            options.filter { it.preferred == google })
    }

    @Test fun outerBoundaryMustShareTheBrochureSides() {
        val geometry = io.github.karlagathon.signumpdf.scan.CropGeometry
        val lower = floatArrayOf(.21f, .52f, .72f, .50f, .74f, .86f, .20f, .85f)
        val whole = floatArrayOf(.22f, .19f, .70f, .17f, .74f, .86f, .20f, .85f)
        val table = floatArrayOf(.03f, .06f, .94f, .06f, .94f, .94f, .03f, .94f)
        assertTrue(geometry.surroundsPartial(lower, whole))
        assertFalse(geometry.surroundsPartial(lower, table))
        val margin = geometry.expand(whole, 1.04f)
        assertTrue(margin[0] < whole[0] && margin[5] > whole[5])
    }

    @Test fun yoloRegionAccountsForLetterboxPaddingAndRemapsEdges() {
        val count = 18_900
        val output = FloatArray(count * 5)
        val yolo = io.github.karlagathon.signumpdf.scan.YoloDocumentModel
        assertNull(yolo.regionFromOutput(output, 1200, 600))
        output[5] = 480f
        output[5 + count] = 480f
        output[5 + 2 * count] = 400f
        output[5 + 3 * count] = 200f
        output[5 + 4 * count] = .9f
        val roi = requireNotNull(yolo.regionFromOutput(output, 1200, 600))
        assertEquals(275, roi.left)
        assertEquals(137, roi.top)
        assertEquals(925, roi.right)
        assertEquals(463, roi.bottom)
        val corners = roi.toImage(floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f), 1200, 600)
        assertEquals(275f / 1199, corners[0], 0.0001f)
        assertEquals(462f / 599, corners[5], 0.0001f)
    }

    @Test fun rgbNormalizationAndBilinearCoordinates() {
        val src = intArrayOf(0xff0000, 0x00ff00, 0x0000ff, 0xffffff)
        val pixels = IntArray(FairScanInput.PIXELS)
        FairScanModel.resize(src, 2, 2, pixels)
        val data = FairScanInput.encode(pixels)
        assertArrayEquals(floatArrayOf(1f, -1f, -1f), FloatArray(3) { data.getFloat(it * 4) }, 0f)
        assertArrayEquals(floatArrayOf(-1f, 1f, -1f), FloatArray(3) { data.getFloat((255 * 3 + it) * 4) }, 0f)
        assertEquals(0x0000ff, pixels[255 * 256])
        assertEquals(0xffffff, pixels.last())
        val black = FairScanInput.encode(IntArray(FairScanInput.PIXELS))
        assertEquals(-1f, black.getFloat(), 0f)
    }

    @Test fun cameraRotationKeepsSegmentationInUprightCoordinates() {
        val src = intArrayOf(0xff0000, 0x00ff00, 0x0000ff, 0xffffff, 0, 0xffff00)
        val (upright, width, height) = io.github.karlagathon.signumpdf.ui.scan.rotate(src, 3, 2, 90)
        assertEquals(2, width)
        assertEquals(3, height)
        assertArrayEquals(intArrayOf(0xffffff, 0xff0000, 0, 0x00ff00, 0xffff00, 0x0000ff), upright)
        val scaled = IntArray(FairScanInput.PIXELS)
        FairScanModel.resize(upright, width, height, scaled)
        assertEquals(0xffffff, scaled.first())
        assertEquals(0xff0000, scaled[FairScanInput.SIZE - 1])
        assertEquals(0x0000ff, scaled.last())
    }

    @Test fun masksRejectBadShapeNonFiniteAndDegenerateCoverage() {
        assertNull(FairScanInput.candidateMask(FloatArray(5)))
        assertNull(FairScanInput.candidateMask(FloatArray(FairScanInput.PIXELS)))
        assertNull(FairScanInput.candidateMask(FloatArray(FairScanInput.PIXELS) { 1f }))
        val receipt = FloatArray(FairScanInput.PIXELS) { -1f }
        for (y in 20..220) for (x in 105..147) receipt[y * 256 + x] = 4f
        val mask = requireNotNull(FairScanInput.candidateMask(receipt))
        assertEquals(201 * 43, mask.count { it != 0.toByte() })
        receipt[2] = Float.NaN
        assertNull(FairScanInput.candidateMask(receipt))
    }

    @Test fun similarStationaryPagesAdvanceWithoutRepeatingTheCurrentPage() {
        val gate = PageTurnCapture()
        val scene = IntArray(192) { (it % 20) - 10 }
        assertTrue(gate.canCapture(scene, true, stationaryChanges = true))
        repeat(24) { page ->
            val previous = scene.copyOf()
            gate.captured(previous)
            // 1.4.0 (owner 16.12.2026): without the page being taken away, the same page is never taken again
            assertFalse(gate.canCapture(previous, true, stationaryChanges = true))
            val offset = page * 7 % 160
            for (i in offset until offset + 22) scene[i] += if (i % 2 == 0) 30 else -30
            repeat(5) { assertFalse(gate.canCapture(scene, true, stationaryChanges = true)) }
            assertTrue(gate.canCapture(scene, true, stationaryChanges = true))
        }
    }

    @Test fun panningBetweenSimilarSheetsRearmsOnlyForChangedContent() {
        val gate = PageTurnCapture()
        val first = IntArray(192) { (it % 20) - 10 }
        val outline = floatArrayOf(.2f, .2f, .7f, .2f, .7f, .8f, .2f, .8f)
        val panned = FloatArray(8) { i -> outline[i] + if (i % 2 == 0) .08f else 0f }
        gate.captured(first, outline)
        repeat(8) { assertFalse(gate.canCapture(first, true, stationaryChanges = true, corners = panned)) }
        val next = first.copyOf().apply {
            for (i in 8..17) this[i] += if (i % 2 == 0) 30 else -30
        }
        repeat(5) { assertFalse(gate.canCapture(next, true, stationaryChanges = true, corners = panned)) }
        assertTrue(gate.canCapture(next, true, stationaryChanges = true, corners = panned))
    }

    @Test fun automaticFilterPreservesMixedTonesAndSanitizesExportNames() {
        val mixed = IntArray(1000) { if (it < 630) -1 else (72 + (it % 128)) * 0x010101 }
        assertEquals(io.github.karlagathon.signumpdf.scan.ScanFilter.SHADOW_FREE,
            io.github.karlagathon.signumpdf.scan.ScanEnhance.resolveAuto(mixed, 40, mixed.size / 40))
        val names = io.github.karlagathon.signumpdf.scan.ScanNames
        assertEquals("Račun 1.pdf", names.pdfName("../Račun:1.PDF"))
        assertNull(names.pdfName("../.pdf"))
    }

    @Test fun autoUsesDocumentForTextAndPreservesIdentityCardTones() {
        val document = IntArray(1000) { if (it % 5 == 0) 0xff191919.toInt() else -1 }
        assertEquals(io.github.karlagathon.signumpdf.scan.ScanFilter.DOCUMENT_CLEAN, io.github.karlagathon.signumpdf.scan.ScanEnhance.resolveAuto(document, 40, document.size / 40))
        assertEquals(io.github.karlagathon.signumpdf.scan.ScanFilter.PHOTO, io.github.karlagathon.signumpdf.scan.ScanEnhance.resolveAuto(document, 40, document.size / 40, card = true))
    }

    @Test fun delayedFramesStillShowAllThreeNumbersBeforeCapture() {
        val gate = CaptureCountdown()
        assertEquals(3 to false, gate.update(0, true))
        assertEquals(2 to false, gate.update(2000, true))
        assertEquals(1 to false, gate.update(3000, true))
        assertEquals(null to true, gate.update(3500, true))
    }

    @Test fun shortBlurPausesCountdownAndLongBlurDisarmsIt() {
        val gate = CaptureCountdown()
        assertEquals(3 to false, gate.update(100, true))
        assertEquals(2 to false, gate.update(550, true))
        assertEquals(2 to false, gate.update(700, false, temporaryQualityDip = true))
        assertEquals(2 to false, gate.update(1000, true))
        assertEquals(1 to false, gate.update(1350, true))
        assertEquals(null to true, gate.update(1750, true))
        assertEquals(3 to false, gate.update(1950, true))
        gate.update(2000, false, temporaryQualityDip = true)
        assertEquals(null to false, gate.update(2500, false, temporaryQualityDip = true))
        assertEquals(3 to false, gate.update(2550, true))
    }
}
