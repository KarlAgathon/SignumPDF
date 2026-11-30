package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.karlagathon.signumpdf.pdf.EditMode
import io.github.karlagathon.signumpdf.pdf.OcrLine
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.RectF2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Real engine operations on synthetic PDFs, verified by independent re-parsing and text extraction
 * (no mocks). Fixtures are generated here; no personal documents are used.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class EngineTest {
    private lateinit var dir: File

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        PDFBoxResourceLoader.init(ctx)
        PdfEngine.init(ctx)
        dir = File(ctx.cacheDir, "t").apply { deleteRecursively(); mkdirs() }
    }

    private fun text(f: File, page: Int = 0) = PdfEngine.withDoc(f) { d ->
        PDFTextStripper().apply { startPage = page + 1; endPage = page + 1 }.getText(d)
    }

    /** Text drawn with an embedded (subset) TrueType font, plus a second line, rotation optional. */
    private fun fixture(rotation: Int = 0, subset: Boolean = false): File {
        val f = File(dir, "fx_${rotation}_$subset.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); p.rotation = rotation; d.addPage(p)
            val font = PdfEngine.fontStream().use { PDType0Font.load(d, it, subset) }
            PDPageContentStream(d, p).use { cs ->
                cs.beginText(); cs.setFont(font, 14f); cs.newLineAtOffset(72f, 700f); cs.showText("Ugovor broj 42 čćšđž"); cs.endText()
                cs.beginText(); cs.setFont(font, 12f); cs.newLineAtOffset(72f, 650f); cs.showText("Second line stays"); cs.endText()
            }
            d.save(f)
        }
        return f
    }

    @Test fun nativeTextReplacementUsesOriginalFont() {
        val src = fixture()
        val run = PdfEngine.scanPage(src, 0).runs.first { it.text.startsWith("Ugovor") }
        val out = File(dir, "native.pdf")
        // only glyphs that exist in the embedded subset -> must be a true native edit
        val r = PdfEngine.replaceText(src, out, 0, run.opIndices, "Ugovor broj 24 žđšćč")
        assertEquals(EditMode.NATIVE, r.mode)
        assertTrue(r.verified)
        val t = text(out)
        assertTrue(t.contains("Ugovor broj 24 žđšćč"))
        assertFalse(t.contains("broj 42"))
        assertTrue(t.contains("Second line stays"))
    }

    /** Subset fonts (most real PDFs): whatever path is taken, the result must be correct and verified. */
    @Test fun replacementInSubsetFontIsCorrect() {
        val src = fixture(subset = true)
        val run = PdfEngine.scanPage(src, 0).runs.first { it.text.startsWith("Ugovor") }
        val out = File(dir, "subset.pdf")
        val r = PdfEngine.replaceText(src, out, 0, run.opIndices, "Ugovor broj 24")
        println("subset-font replacement mode = ${r.mode}")
        assertTrue(r.verified)
        assertTrue(text(out).contains("Ugovor broj 24"))
        assertFalse(text(out).contains("broj 42"))
    }

    @Test fun substitutionRemovesOldTextAndKeepsNewSearchable() {
        val src = fixture(subset = true)
        val run = PdfEngine.scanPage(src, 0).runs.first { it.text.startsWith("Ugovor") }
        val out = File(dir, "subst.pdf")
        val r = PdfEngine.replaceText(src, out, 0, run.opIndices, "Vertrag Nr. 7 – Zürich")
        assertEquals(EditMode.SUBSTITUTED, r.mode)
        val t = text(out)
        assertTrue(t.contains("Vertrag Nr. 7"))
        assertFalse(t.contains("Ugovor"))
    }

    private fun signatureBitmap(): Bitmap {
        val b = Bitmap.createBitmap(200, 80, Bitmap.Config.ARGB_8888)
        b.setHasAlpha(true)
        b.eraseColor(Color.TRANSPARENT)
        for (x in 10 until 190) for (y in 38 until 42) b.setPixel(x, y, Color.rgb(13, 27, 76))
        return b
    }

    @Test fun signatureEmbeddedWithSoftMaskOnRotatedPage() {
        for (rot in listOf(0, 90)) {
            val src = fixture(rot)
            val out = File(dir, "sig_$rot.pdf")
            val o = Overlay("s1", OverlayKind.SIGNATURE, 0, 200f, 300f, 150f, 60f, rotation = 10f, ref = "x")
            PdfEngine.export(src, out, listOf(o), { signatureBitmap() }, stampSignatures = false)
            PdfEngine.withDoc(out) { d ->
                val res = d.getPage(0).resources
                val img = res.xObjectNames.map { res.getXObject(it) }.filterIsInstance<PDImageXObject>().single()
                assertNotNull("alpha must be kept as soft mask", img.cosObject.getDictionaryObject(COSName.SMASK))
            }
            assertTrue(text(out).contains("Second line stays"))
        }
    }

    @Test fun signatureAsEditableStampAnnotation() {
        val src = fixture()
        val out = File(dir, "stamp.pdf")
        val o = Overlay("s2", OverlayKind.SIGNATURE, 0, 200f, 300f, 150f, 60f, ref = "x")
        PdfEngine.export(src, out, listOf(o), { signatureBitmap() }, stampSignatures = true)
        PdfEngine.withDoc(out) { d ->
            val a = d.getPage(0).annotations.single()
            assertEquals("Stamp", a.subtype)
            assertNotNull(a.normalAppearanceStream)
        }
    }

    @Test fun addedTextIsRealSearchableContent() {
        val src = fixture()
        val out = File(dir, "addtext.pdf")
        val o = Overlay("t1", OverlayKind.TEXT, 0, 300f, 400f, 200f, 20f, text = "Datum: 30.11.2026 Neumünster", fontSize = 12f)
        PdfEngine.export(src, out, listOf(o), { null }, stampSignatures = false)
        assertTrue(text(out).contains("Datum: 30.11.2026 Neumünster"))
    }

    @Test fun existingImageCanBeMovedAndDeleted() {
        val src = File(dir, "img.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            val img = com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory.createFromImage(d, signatureBitmap())
            PDPageContentStream(d, p).use { it.drawImage(img, 100f, 500f, 200f, 80f) }
            d.save(src)
        }
        val im = PdfEngine.scanPage(src, 0).images.single()
        val moved = File(dir, "moved.pdf")
        PdfEngine.transformImage(src, moved, 0, im.opIndex, RectF2(im.bounds.left + 50f, im.bounds.top + 20f, im.bounds.right + 150f, im.bounds.bottom + 60f))
        val im2 = PdfEngine.scanPage(moved, 0).images.single()
        assertEquals(im.bounds.left + 50f, im2.bounds.left, 0.5f)
        assertEquals(im.bounds.width + 100f, im2.bounds.width, 0.5f)
        val del = File(dir, "del.pdf")
        PdfEngine.transformImage(moved, del, 0, im2.opIndex, null)
        assertTrue(PdfEngine.scanPage(del, 0).images.isEmpty())
    }

    @Test fun ocrLayerIsSearchableAndNotDuplicated() {
        val src = File(dir, "scan.pdf")
        PDDocument().use { d -> d.addPage(PDPage(PDRectangle.A4)); d.save(src) }
        val out = File(dir, "ocr.pdf")
        PdfTools.addOcrLayer(src, out, mapOf(0 to listOf(OcrLine("Rechnung Nummer 15", RectF2(72f, 100f, 300f, 118f)))))
        assertTrue(text(out).contains("Rechnung Nummer 15"))
        assertTrue(PdfTools.hasOcrLayer(out, 0))
        val again = File(dir, "ocr2.pdf")
        PdfTools.addOcrLayer(out, again, mapOf(0 to listOf(OcrLine("Rechnung Nummer 15", RectF2(72f, 100f, 300f, 118f)))))
        assertEquals(1, Regex("Rechnung").findAll(text(again)).count())
    }

    @Test fun pageOperationsAndRanges() {
        val src = File(dir, "multi.pdf")
        PDDocument().use { d ->
            val font = PdfEngine.loadFont(d)
            for (i in 1..5) {
                val p = PDPage(PDRectangle.A4); d.addPage(p)
                PDPageContentStream(d, p).use { cs -> cs.beginText(); cs.setFont(font, 20f); cs.newLineAtOffset(72f, 700f); cs.showText("Seite $i"); cs.endText() }
            }
            d.save(src)
        }
        val reordered = File(dir, "re.pdf")
        PdfTools.reorder(src, reordered, listOf(4, 0, 1, 1, 2, 3))
        assertTrue(text(reordered, 0).contains("Seite 5"))
        assertTrue(text(reordered, 3).contains("Seite 2"))
        assertEquals(6, PdfEngine.withDoc(reordered) { it.numberOfPages })
        val ex = File(dir, "ex.pdf")
        PdfTools.extract(src, ex, PdfTools.parseRanges("2-3", 5)!!.flatten())
        assertEquals(2, PdfEngine.withDoc(ex) { it.numberOfPages })
        assertEquals(listOf(listOf(0, 1, 2), listOf(4)), PdfTools.parseRanges("1-3, 5", 5))
        val rot = File(dir, "rot.pdf")
        PdfTools.rotate(src, rot, listOf(0), 90)
        assertEquals(90, PdfEngine.withDoc(rot) { it.getPage(0).rotation })
    }

    @Test fun protectAndUnlock() {
        val src = fixture()
        val prot = File(dir, "p.pdf")
        PdfTools.protect(src, prot, "test1234", "owner99", true, true, false)
        assertTrue(PdfEngine.needsPassword(prot))
        val un = File(dir, "u.pdf")
        assertTrue(PdfTools.unlock(prot, un, "owner99"))
        assertFalse(PdfEngine.needsPassword(un))
    }

    @Test fun compareFindsChangedLine() {
        val d = PdfTools.compare(listOf("a\nb\nc"), listOf("a\nB\nc"))
        assertEquals(2, d.size)
    }
}
