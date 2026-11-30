package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationTextMarkup
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.karlagathon.signumpdf.pdf.EditMode
import io.github.karlagathon.signumpdf.pdf.MarkupType
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.TextFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class AnnotateEditTest {
    private lateinit var dir: File

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        PDFBoxResourceLoader.init(ctx); PdfEngine.init(ctx)
        dir = File(ctx.cacheDir, "ae").apply { deleteRecursively(); mkdirs() }
    }

    private fun doc(): File {
        val f = File(dir, "doc.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            val font = PdfEngine.loadFont(d)
            PDPageContentStream(d, p).use { cs ->
                cs.beginText(); cs.setFont(font, 14f); cs.newLineAtOffset(72f, 700f); cs.showText("First line of the contract"); cs.endText()
                cs.beginText(); cs.setFont(font, 14f); cs.newLineAtOffset(72f, 680f); cs.showText("Second line continues here"); cs.endText()
            }
            d.save(f)
        }
        return f
    }

    private fun text(f: File) = PdfEngine.withDoc(f) { PDFTextStripper().getText(it) }

    @Test fun charBoxesSupportWordAndMultiLineSelection() {
        val sc = PdfEngine.scanPage(doc(), 0)
        assertEquals(2, sc.runs.size)
        val text = sc.chars.joinToString("") { (if (it.spaceBefore) " " else "") + it.text }
        assertTrue(text, text.startsWith("First line of the contract"))
        assertTrue(sc.chars.all { it.box.width > 0f && it.box.height > 0f })
        assertEquals(setOf(0, 1), sc.chars.map { it.run }.toSet())
    }

    @Test fun multiLineHighlightWithCommentAndVisibleInViewCopy() {
        val src = doc()
        val sc = PdfEngine.scanPage(src, 0)
        val lines = sc.chars.groupBy { it.run }.values.map { l -> RectF2(l.minOf { it.box.left }, l.minOf { it.box.top }, l.maxOf { it.box.right }, l.maxOf { it.box.bottom }) }
        val out = File(dir, "hl.pdf")
        PdfTools.addMarkup(src, out, 0, lines, MarkupType.HIGHLIGHT, 0xFFFFEB3B.toInt(), "Check this clause")
        PdfEngine.withDoc(out) { d ->
            val a = d.getPage(0).annotations.filterIsInstance<PDAnnotationTextMarkup>().single()
            assertEquals(16, a.quadPoints.size)               // two lines -> two quads
            assertEquals("Check this clause", a.contents)
            assertNotNull(a.normalAppearanceStream)
        }
        // Android's renderer ignores annotations: the view copy must paint them into the page
        val view = PdfTools.displayCopy(out)
        assertNotNull(view)
        PdfEngine.withDoc(view!!) { d ->
            assertEquals(0, d.getPage(0).annotations.size)
            assertTrue(d.getPage(0).resources.xObjectNames.any())   // appearance drawn as form XObject
        }
        assertTrue(text(view).contains("First line of the contract"))
        assertNull("no copy needed without annotations", PdfTools.displayCopy(src))
    }

    @Test fun formattedReplacementAndRepeatedEditing() {
        val src = doc()
        val run = PdfEngine.scanPage(src, 0).runs.first { it.text.startsWith("First") }
        val a = File(dir, "a.pdf")
        val r = PdfEngine.replaceText(src, a, 0, run.opIndices, "First line BOLD red", format = TextFormat(bold = true, sizeFactor = 1.3f, color = 0xFFD32F2F.toInt()))
        assertEquals(EditMode.SUBSTITUTED, r.mode); assertTrue(r.verified)
        // the edited line can be found and edited again, any number of times
        var cur = a
        repeat(3) { n ->
            val again = PdfEngine.scanPage(cur, 0).runs.first { it.text.startsWith("First line") }
            val next = File(dir, "e$n.pdf")
            assertTrue(PdfEngine.replaceText(cur, next, 0, again.opIndices, "First line edit $n").verified)
            cur = next
        }
        val t = text(cur)
        assertTrue(t.contains("First line edit 2")); assertFalse(t.contains("BOLD")); assertFalse(t.contains("edit 1"))
        assertTrue(t.contains("Second line continues here"))
    }

    @Test fun inkMovedAndScaledIsExportedAtNewPlace() {
        val ink = Overlay("i", OverlayKind.INK, 0, 60f, 60f, 20f, 20f, color = 0x6E1A237E, strokeWidth = 3f, points = listOf(50f, 50f, 70f, 70f), lockAspect = false)
        val moved = ink.copy(cx = 300f, cy = 400f, w = 40f, h = 40f)
        assertEquals(listOf(280f, 380f, 320f, 420f), moved.inkPoints(false))
        val out = File(dir, "ink.pdf")
        PdfEngine.export(doc(), out, listOf(moved, Overlay("a", OverlayKind.ARROW, 0, 200f, 200f, 120f, 24f, color = 0xFF2E7D32.toInt())), { null }, false)
        PdfEngine.withDoc(out) { d -> assertEquals(1, d.numberOfPages) }
    }

    @Test fun watermarkTextColorFontAndImage() {
        val out = File(dir, "wm.pdf")
        val bmp = Bitmap.createBitmap(80, 40, Bitmap.Config.ARGB_8888)
        PdfTools.watermark(doc(), out, "CONFIDENTIAL", 0.3f, 48f, 45f, null, color = 0xFFD32F2F.toInt(), fontName = "DejaVuSerif-Bold", image = bmp, imageWidthFrac = 0.4f)
        assertTrue(text(out).replace(Regex("\\s+"), "").contains("CONFIDENTIAL"))
        PdfEngine.withDoc(out) { d ->
            val res = d.getPage(0).resources
            assertTrue(res.xObjectNames.any { res.getXObject(it) is PDImageXObject })
            assertTrue(res.fontNames.any { res.getFont(it).name.contains("Serif") })
        }
    }
}
