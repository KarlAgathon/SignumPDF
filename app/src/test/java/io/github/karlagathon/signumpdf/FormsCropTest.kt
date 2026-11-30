package io.github.karlagathon.signumpdf

import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import io.github.karlagathon.signumpdf.pdf.FieldType
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.RectF2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class FormsCropTest {
    private lateinit var dir: File

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        PDFBoxResourceLoader.init(ctx); PdfEngine.init(ctx)
        dir = File(ctx.cacheDir, "f").apply { deleteRecursively(); mkdirs() }
    }

    private fun blank(rotation: Int = 0): File {
        val f = File(dir, "blank$rotation.pdf")
        PDDocument().use { d -> d.addPage(PDPage(PDRectangle.A4).apply { this.rotation = rotation }); d.addPage(PDPage(PDRectangle.A4)); d.save(f) }
        return f
    }

    @Test fun createFillRenameDeleteFields() {
        val a = File(dir, "a.pdf"); val b = File(dir, "b.pdf"); val c = File(dir, "c.pdf"); val d = File(dir, "d.pdf"); val e = File(dir, "e.pdf")
        PdfTools.addField(blank(90), a, 0, RectF2(100f, 100f, 280f, 122f), PdfTools.NewField.TEXT, "Text1")
        PdfTools.addField(a, b, 1, RectF2(100f, 200f, 114f, 214f), PdfTools.NewField.CHECKBOX, "Check1")
        val fields = PdfTools.readFields(b)
        assertEquals(listOf("Text1" to FieldType.TEXT, "Check1" to FieldType.CHECK), fields.map { it.name to it.type })
        assertEquals(0, fields[0].page); assertEquals(1, fields[1].page)
        // fill with appearance streams, reopen and read back
        val failed = PdfTools.fillFields(b, c, mapOf("Text1" to "Ana Ćosić", "Check1" to "true"), flatten = false)
        assertTrue(failed.isEmpty())
        val back = PdfTools.readFields(c).associate { it.name to it.value }
        assertEquals("Ana Ćosić", back["Text1"])
        assertTrue(back["Check1"] != "Off" && back["Check1"]!!.isNotEmpty())
        PdfEngine.withDoc(c) { doc ->
            val w = doc.documentCatalog.acroForm.getField("Text1").widgets.first()
            assertTrue("text field needs an appearance stream", w.normalAppearanceStream != null)
        }
        PdfTools.renameField(c, d, "Text1", "FullName")
        assertEquals(setOf("FullName", "Check1"), PdfTools.readFields(d).map { it.name }.toSet())
        PdfTools.deleteField(d, e, "Check1")
        assertEquals(listOf("FullName"), PdfTools.readFields(e).map { it.name })
        PdfEngine.withDoc(e) { doc -> assertEquals(0, doc.getPage(1).annotations.size) }
    }

    @Test fun cropSetsCropBoxInDisplaySpace() {
        val out = File(dir, "crop.pdf")
        val mm10 = 10f * 72f / 25.4f
        PdfTools.crop(blank(90), out, listOf(0), mm10, 0f, 0f, 0f) // 10 mm from the visible left edge
        PdfEngine.withDoc(out) { d ->
            val g = PdfEngine.geom(d.getPage(0))
            // rotated page: visible width is the A4 height; cropping 10 mm from the visible left reduces it
            assertEquals(PDRectangle.A4.height - mm10, g.width, 0.5f)
            assertEquals(PDRectangle.A4.width, g.height, 0.5f)
            assertEquals(PDRectangle.A4.width, d.getPage(1).cropBox.width, 0.5f)
        }
    }
}
