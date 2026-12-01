package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.karlagathon.signumpdf.office.DocxToPdf
import io.github.karlagathon.signumpdf.office.OoxmlPackage
import io.github.karlagathon.signumpdf.office.PdfToOffice
import io.github.karlagathon.signumpdf.office.PptxToPdf
import io.github.karlagathon.signumpdf.office.XlsxToPdf
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.Redactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Office conversions on fixtures produced by independent software (python-docx / openpyxl+LibreOffice /
 * python-pptx, see tools/), and permanent redaction verified on the written file's raw objects.
 * Outputs are copied to build/test-output for the CI interoperability check (LibreOffice / python readers).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class OfficeAndRedactionTest {
    private lateinit var dir: File
    private val outDir = File(System.getProperty("user.dir") ?: ".", "build/test-output").apply { mkdirs() }

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        PDFBoxResourceLoader.init(ctx)
        PdfEngine.init(ctx)
        dir = File(ctx.cacheDir, "o").apply { deleteRecursively(); mkdirs() }
    }

    private fun fixture(name: String): File {
        val f = File(dir, name)
        javaClass.classLoader!!.getResourceAsStream("fixtures/$name")!!.use { ins -> f.outputStream().use { ins.copyTo(it) } }
        return f
    }

    private fun text(f: File) = PdfEngine.withDoc(f) { PDFTextStripper().getText(it) }.replace(Regex("\\s+"), " ")
    private fun pageText(f: File, p: Int) = PdfEngine.withDoc(f) { PDFTextStripper().apply { startPage = p + 1; endPage = p + 1 }.getText(it) }
    private fun imagesOn(f: File, p: Int) = PdfEngine.withDoc(f) { d -> d.getPage(p).resources.xObjectNames.count { d.getPage(p).resources.getXObject(it) is PDImageXObject } }
    private fun keep(f: File) = f.copyTo(File(outDir, f.name), overwrite = true)

    @Test fun docxToPdf() {
        val out = File(dir, "docx.pdf")
        val r = DocxToPdf.convert(fixture("sample.docx"), out)
        keep(out)
        val t = text(out)
        listOf("Signum Fixture Report", "Section One Überblick", "bold text", "italic text", "čćšđž", "ÄÖÜß",
            "First bullet item", "Numbered two", "R2C3", "R3C1", "Second Page Heading", "Long wrapping paragraph text number 59.")
            .forEach { assertTrue("missing '$it'", t.contains(it)) }
        assertTrue(t.contains("•"))
        assertTrue("numbered list", t.contains("2.") )
        assertTrue(r.pages >= 2)
        assertTrue(pageText(out, r.pages - 1).isNotBlank())
        assertFalse(pageText(out, 0).contains("Second Page Heading"))
        assertEquals(1, imagesOn(out, 0))
        PdfEngine.withDoc(out) { d -> assertEquals(612f, d.getPage(0).mediaBox.width, 1f) } // python-docx default: Letter
        assertEquals(0, r.replacedChars)
    }

    @Test fun xlsxToPdf() {
        val out = File(dir, "xlsx.pdf")
        val r = XlsxToPdf.convert(fixture("sample.xlsx"), out)
        keep(out)
        val t = text(out)
        listOf("Item", "Rent", "950.5", "2026-01-15", "Insurance", "1070.5", "Second sheet čćž", "42", "Row 89")
            .forEach { assertTrue("missing '$it'", t.contains(it)) }
        assertTrue(r.pages >= 2)
        assertTrue(pageText(out, 0).contains("Rent"))
        assertFalse(pageText(out, 0).contains("Row 89"))
    }

    @Test fun xlsxFormulaWithoutCacheIsReported() {
        val out = File(dir, "nocache.pdf")
        val r = XlsxToPdf.convert(fixture("nocache.xlsx"), out)
        assertTrue(r.notRendered.any { it.contains("formulas without stored results") })
        assertTrue(text(out).contains("Rent"))
    }

    @Test fun pptxToPdf() {
        val out = File(dir, "pptx.pdf")
        val r = PptxToPdf.convert(fixture("sample.pptx"), out)
        keep(out)
        assertEquals(3, r.pages)
        PdfEngine.withDoc(out) { d -> assertEquals(720f, d.getPage(0).mediaBox.width, 1f); assertEquals(540f, d.getPage(0).mediaBox.height, 1f) }
        assertTrue(pageText(out, 0).contains("Signum Slide Title"))
        assertTrue(pageText(out, 0).contains("Subtitle placeholder text"))
        val p2 = pageText(out, 1)
        listOf("Agenda Points", "First bullet point", "Second bullet point", "Free text box čćž").forEach { assertTrue("missing '$it'", p2.contains(it)) }
        assertTrue(pageText(out, 2).contains("Shape text"))
        assertEquals(1, imagesOn(out, 2))
    }

    @Test fun malformedOfficeFileIsRejected() {
        val bad = File(dir, "bad.docx").apply { writeText("not a zip") }
        assertTrue(runCatching { DocxToPdf.convert(bad, File(dir, "bad.pdf")) }.isFailure)
        assertFalse(File(dir, "bad.pdf").exists())
    }

    private fun tablePdf(): File {
        val f = File(dir, "table.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            val font = PdfEngine.loadFont(d)
            PDPageContentStream(d, p).use { cs ->
                fun at(x: Float, y: Float, s: String, size: Float = 11f) { cs.beginText(); cs.setFont(font, size); cs.newLineAtOffset(x, y); cs.showText(s); cs.endText() }
                at(72f, 780f, "Quarterly Report Heading", 18f)
                at(72f, 740f, "Plain paragraph line for the Word export.")
                listOf(Triple("Item", "Amount", "Date"), Triple("Rent", "950,50", "15.01.2026"), Triple("Insurance", "1.200,00", "01.02.2026"))
                    .forEachIndexed { i, (a, b, c) -> val y = 680f - i * 20f; at(72f, y, a); at(260f, y, b); at(400f, y, c) }
            }
            d.save(f)
        }
        return f
    }

    @Test fun pdfToDocxIsEditableReconstruction() {
        val out = File(dir, "recon.docx")
        val r = PdfToOffice.toDocx(tablePdf(), out)
        keep(out)
        val doc = OoxmlPackage.open(out).xml("word/document.xml")!!
        val all = doc.find("t").joinToString(" ") { it.text.toString() }
        assertTrue(all.contains("Quarterly Report Heading"))
        assertTrue(all.contains("Plain paragraph line for the Word export."))
        assertTrue(r.paragraphs >= 2)
    }

    @Test fun pdfToXlsxExtractsTableCells() {
        val out = File(dir, "table.xlsx")
        PdfToOffice.toXlsx(tablePdf(), out)
        keep(out)
        val sheet = OoxmlPackage.open(out).xml("xl/worksheets/sheet1.xml")!!
        val cells = sheet.find("c").associate { c -> c.attr("r")!! to (c.child("v")?.text?.toString() ?: c.first("t")?.text?.toString() ?: "") }
        val rentRow = cells.entries.first { it.value == "Rent" }.key.filter { it.isDigit() }
        assertEquals("950.50", cells["B$rentRow"])
        assertEquals("1200.00", cells["B${rentRow.toInt() + 1}"])
        assertEquals("46037", cells["C$rentRow"]) // real Excel date (serial) shown as 15.01.2026
        assertEquals(null, PdfToOffice.parseNumber("00123"))
        assertEquals("1234.5", PdfToOffice.parseNumber("1.234,5"))
    }

    @Test fun redactionRemovesContentPermanently() {
        val src = File(dir, "secret.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); p.rotation = 90; d.addPage(p)
            d.addPage(PDPage(PDRectangle.A4))
            val font = PdfEngine.loadFont(d)
            PDPageContentStream(d, p).use { cs ->
                cs.beginText(); cs.setFont(font, 14f); cs.newLineAtOffset(72f, 700f); cs.showText("IBAN TOPSECRET 1234"); cs.endText()
                cs.beginText(); cs.setFont(font, 14f); cs.newLineAtOffset(72f, 600f); cs.showText("Public line stays"); cs.endText()
            }
            d.documentInformation = PDDocumentInformation().apply { title = "TOPSECRET title" }
            d.save(src)
        }
        // area around the secret line, defined in PDF user space and mapped to display space (page has /Rotate 90)
        val area = PdfEngine.withDoc(src) { d ->
            val g = PdfEngine.geom(d.getPage(0))
            val p1 = g.toDisplay(66f, 694f); val p2 = g.toDisplay(262f, 718f)
            io.github.karlagathon.signumpdf.pdf.RectF2(minOf(p1[0], p2[0]), minOf(p1[1], p2[1]), maxOf(p1[0], p2[0]), maxOf(p1[1], p2[1]))
        }
        val out = File(dir, "redacted.pdf")
        val res = Redactor.redact(src, out, mapOf(0 to listOf(area)), 150, { _, w, h -> Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) })
        keep(out)
        assertTrue(res.verified)
        assertTrue(res.removedText.any { it.contains("TOPSECRET") })
        val t = text(out)
        assertFalse(t.contains("TOPSECRET"))
        assertTrue(t.contains("Public line stays"))
        PdfEngine.withDoc(out) { d ->
            assertEquals(2, d.numberOfPages)
            assertEquals(90, d.getPage(0).rotation)
            assertNull(d.documentInformation.title)
            // no object anywhere in the file still carries the secret
            for (o in d.document.objects) {
                val b = o.`object`
                if (b is COSStream) {
                    val raw = b.createInputStream().use { String(it.readBytes(), Charsets.ISO_8859_1) }
                    assertFalse(raw.contains("TOPSECRET"))
                }
            }
        }
        val raw = String(out.readBytes(), Charsets.ISO_8859_1)
        assertFalse(raw.contains("TOPSECRET"))
    }
}
