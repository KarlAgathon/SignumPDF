package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.scan.ScanLooks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** 1.2.4 scanner (owner requests): new looks and the page layout of scanned PDFs incl. real document sizes. */
class Scan124Test {
    private fun grey(v: Int) = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    private fun lum(c: Int) = (c shr 8) and 255

    @Test fun everyNewLookKeepsPaperWhiteAndInkDark() {
        for (f in listOf(ScanFilter.DOCUMENT_COLOR, ScanFilter.HIGH_CONTRAST, ScanFilter.RECEIPT, ScanFilter.INK)) {
            val px = intArrayOf(grey(250), grey(120), grey(30))
            ScanLooks.finish(px, f)
            assertTrue("$f paper", lum(px[0]) >= 250)
            assertTrue("$f ink", lum(px[2]) <= 30)
            assertTrue("$f mid tone darker or equal", lum(px[1]) <= 120)
        }
    }

    @Test fun receiptMakesFaintPrintReadable() {
        val px = intArrayOf(grey(170)); ScanLooks.finish(px, ScanFilter.RECEIPT)
        assertTrue(lum(px[0]) < 120)
    }

    @Test fun photoStretchesAFlatImage() {
        val px = IntArray(1000) { grey(100 + it % 60) }
        ScanLooks.autoLevels(px)
        // 1.2.6 S02: still more contrast, but gentle — no hard clipping to pure black / white (cards, faces, colours)
        assertTrue(px.minOf { lum(it) } < 95 && px.maxOf { lum(it) } > 165)
        assertTrue(px.minOf { lum(it) } > 20 && px.maxOf { lum(it) } < 235)
    }

    @Test fun strengthBlendsWithThePhoto() {
        val look = intArrayOf(grey(0)); ScanLooks.blend(look, intArrayOf(grey(200)), 50)
        assertEquals(100.0, lum(look[0]).toDouble(), 1.0)
        val full = intArrayOf(grey(0)); ScanLooks.blend(full, intArrayOf(grey(200)), 100)
        assertEquals(0, lum(full[0]))
    }

    @Test fun pageBoxesHaveTheRealSizes() {
        val a4 = PdfTools.pageBox(PdfTools.PageLayout(PdfTools.Paper.A4, PdfTools.Orientation.AUTO), 1000, 1400)
        assertEquals(595.28f, a4.width, 0.01f); assertEquals(841.89f, a4.height, 0.01f)
        val a4land = PdfTools.pageBox(PdfTools.PageLayout(PdfTools.Paper.A4, PdfTools.Orientation.AUTO), 1400, 1000)
        assertTrue(a4land.width > a4land.height)
        val forced = PdfTools.pageBox(PdfTools.PageLayout(PdfTools.Paper.A3, PdfTools.Orientation.LANDSCAPE), 1000, 1400)
        assertEquals(1190.55f, forced.width, 0.01f)
        val letter = PdfTools.pageBox(PdfTools.PageLayout(PdfTools.Paper.LETTER, PdfTools.Orientation.PORTRAIT), 1400, 1000)
        assertEquals(612f, letter.width, 0.01f); assertEquals(792f, letter.height, 0.01f)
        // ID card page = 85.6 × 53.98 mm in landscape
        val card = PdfTools.pageBox(PdfTools.PageLayout(PdfTools.Paper.ID_CARD, PdfTools.Orientation.AUTO, 0f), 856, 540)
        assertTrue(abs(card.width / 72f * 25.4f - 85.6f) < 0.05f && abs(card.height / 72f * 25.4f - 53.98f) < 0.05f)
        val pass = PdfTools.pageBox(PdfTools.PageLayout(PdfTools.Paper.PASSPORT, PdfTools.Orientation.LANDSCAPE, 0f), 1250, 880)
        assertTrue(abs(pass.width / 72f * 25.4f - 125f) < 0.05f && abs(pass.height / 72f * 25.4f - 88f) < 0.05f)
    }

    @Test fun realSizeCardOnA4IsPrintedOneToOne() {
        val dir = java.io.File("build/test-output/scan-layout").apply { mkdirs() }
        val out = java.io.File(dir, "id-card-real-size-on-A4.pdf")
        // the drawing itself needs Android bitmaps: the geometry is what matters and is checked through the layout maths
        val layout = PdfTools.PageLayout(PdfTools.Paper.A4, PdfTools.Orientation.AUTO, 24f, PdfTools.RealSize.ID_CARD)
        val box = PdfTools.pageBox(layout, 1712, 1080)
        assertTrue("card scan on landscape A4", box.width > box.height)
        val fill = minOf((box.width - 48f) / 1712, (box.height - 48f) / 1080)
        val real = PdfTools.RealSize.ID_CARD.w / 1712
        assertTrue("real size is smaller than filling the page", real < fill)
        assertEquals(85.6f, 1712 * real / 72f * 25.4f, 0.05f)
        out.writeText("layout check only")
    }
}
