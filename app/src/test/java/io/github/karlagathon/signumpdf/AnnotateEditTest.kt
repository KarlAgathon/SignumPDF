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

    /** Text drawn inside a form XObject (as Word/InDesign exports do). */
    private fun nestedDoc(): File {
        val f = File(dir, "nested.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            val font = PdfEngine.loadFont(d)
            val form = com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream(d)
            form.bBox = PDRectangle(0f, 0f, 400f, 100f)
            form.resources = com.tom_roush.pdfbox.pdmodel.PDResources()
            PDPageContentStream(d, form).use { cs ->
                cs.beginText(); cs.setFont(font, 14f); cs.newLineAtOffset(10f, 50f); cs.showText("Nested form text line"); cs.endText()
            }
            PDPageContentStream(d, p).use { cs ->
                cs.saveGraphicsState(); cs.transform(com.tom_roush.pdfbox.util.Matrix.getTranslateInstance(60f, 600f)); cs.drawForm(form); cs.restoreGraphicsState()
            }
            d.save(f)
        }
        return f
    }

    @Test fun nestedTextIsSelectableAndBecomesEditable() {
        val src = nestedDoc()
        val sc = PdfEngine.scanPage(src, 0)
        assertTrue("no top-level runs before", sc.runs.isEmpty())
        val sel = sc.chars.joinToString("") { (if (it.spaceBefore) " " else "") + it.text }
        assertEquals("Nested form text line", sel)
        // char boxes sit where the text is drawn: x ~ 70.., display y ~ 842-650 = 192
        assertTrue(sc.chars.first().box.left in 65f..75f)
        assertTrue(sc.chars.first().box.bottom in 185f..200f)
        val flat = File(dir, "flat.pdf")
        assertTrue(PdfTools.inlineForms(src, flat, 0))
        val run = PdfEngine.scanPage(flat, 0).runs.single()
        assertEquals("Nested form text line", run.text)
        assertEquals(sc.chars.first().box.left, run.bounds.left, 1.5f)    // same place on the page
        val out = File(dir, "nested-edited.pdf")
        assertTrue(PdfEngine.replaceText(flat, out, 0, run.opIndices, "Edited nested line").verified)
        val t = text(out)
        assertTrue(t.contains("Edited nested line")); assertFalse(t.contains("Nested form text"))
    }

    @Test fun scannedOcrTextIsEditedVisibly() {
        // a "scan": OCR-style invisible text over an image
        val f = File(dir, "scan.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            val font = PdfEngine.loadFont(d)
            PDPageContentStream(d, p).use { cs ->
                cs.beginText(); cs.setRenderingMode(com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode.NEITHER)
                cs.setFont(font, 14f); cs.newLineAtOffset(72f, 700f); cs.showText("Scanned invoice 4711"); cs.endText()
            }
            d.save(f)
        }
        val run = PdfEngine.scanPage(f, 0).runs.single()
        assertTrue(run.invisible)
        val out = File(dir, "scan-edited.pdf")
        val r = PdfEngine.replaceText(f, out, 0, run.opIndices, "Scanned invoice 4712")
        assertEquals(EditMode.SCAN_COVERED, r.mode); assertTrue(r.verified)
        val after = PdfEngine.scanPage(out, 0).runs.single { it.text.contains("4712") }
        assertFalse("new text must be visible", after.invisible)
    }

    @Test fun tableOfContentsReflowsAsEntries() {
        val f = File(dir, "toc.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            val font = PdfEngine.loadFont(d)
            PDPageContentStream(d, p).use { cs ->
                listOf("Introduction ........................ 1", "Indications for use ................. 1", "Contraindications ................... 2", "Adverse effects ..................... 2")
                    .forEachIndexed { i, t -> cs.beginText(); cs.setFont(font, 11f); cs.newLineAtOffset(72f, 700f - i * 16f); cs.showText(t); cs.endText() }
            }
            d.save(f)
        }
        val blocks = io.github.karlagathon.signumpdf.read.Reflow.extract(f)
        val toc = blocks.filter { it.type == io.github.karlagathon.signumpdf.read.BlockType.TOC_ENTRY }
        assertEquals(listOf("Introduction\t1", "Indications for use\t1", "Contraindications\t2", "Adverse effects\t2"), toc.map { it.text })
    }

    @Test fun editOnlyTheSelectedWordKeepsTheRestOfTheLine() {
        val f = doc()
        val sc = PdfEngine.scanPage(f, 0)
        val run = sc.runs.single { it.text.startsWith("First line") }
        // select the word "line" (characters 6..9 of the page's selectable text)
        val all = sc.chars.joinToString("") { (if (it.spaceBefore) " " else "") + it.text }
        assertTrue(all, all.startsWith("First line"))
        val boxes = sc.chars.filter { it.run == sc.chars.first().run }.let { l -> l.subList(5, 9) }
        assertEquals("line", boxes.joinToString("") { it.text })
        val sel = RectF2(boxes.minOf { it.box.left }, boxes.minOf { it.box.top }, boxes.maxOf { it.box.right }, boxes.maxOf { it.box.bottom })
        val out = File(dir, "sel.pdf")
        val r = PdfEngine.replaceInRun(f, out, 0, run.opIndices, sel, "row")
        assertTrue(r.verified)
        val t = text(out)
        assertTrue(t, t.contains("First row of the contract"))
        assertTrue(t, t.contains("Second line continues here"))
    }

    @Test fun smartReadKeepsBoldColourAndHeadingLevels() {
        val f = File(dir, "styled.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            val font = PdfEngine.loadFont(d)
            PDPageContentStream(d, p).use { cs ->
                cs.setNonStrokingColor(0.1f, 0.3f, 0.7f)
                cs.beginText(); cs.setFont(font, 24f); cs.newLineAtOffset(72f, 760f); cs.showText("Chapter One"); cs.endText()
                cs.setNonStrokingColor(0f, 0f, 0f)
                cs.beginText(); cs.setFont(font, 17f); cs.newLineAtOffset(72f, 720f); cs.showText("Part A"); cs.endText()
                listOf("This is ordinary body text that runs over", "several lines so the body size is known and", "the paragraph is joined by the reader view.").forEachIndexed { i, t ->
                    cs.beginText(); cs.setFont(font, 11f); cs.newLineAtOffset(72f, 690f - i * 14f); cs.showText(t); cs.endText()
                }
                cs.setNonStrokingColor(0.8f, 0.1f, 0.1f)
                cs.beginText(); cs.setFont(font, 11f); cs.newLineAtOffset(72f, 630f); cs.showText("Red warning sentence inside the text."); cs.endText()
            }
            d.save(f)
        }
        val blocks = io.github.karlagathon.signumpdf.read.Reflow.extract(f)
        val heads = blocks.filter { it.type == io.github.karlagathon.signumpdf.read.BlockType.HEADING }
        assertEquals(listOf("Chapter One", "Part A"), heads.map { it.text })
        assertEquals(listOf(1, 2), heads.map { it.level })
        val c1 = heads[0].spans.single().color
        assertTrue("heading keeps its blue", android.graphics.Color.blue(c1) > 150 && android.graphics.Color.red(c1) < 60)
        val body = blocks.first { it.text.startsWith("This is ordinary") }
        assertTrue(body.text, body.text.contains("known and the paragraph"))
        val red = blocks.first { it.text.contains("Red warning") }
        assertTrue("red text keeps its colour", red.spans.any { android.graphics.Color.red(it.color) > 180 && android.graphics.Color.green(it.color) < 60 })
    }

    @Test fun eraseRemovesOnlyTheSelectedWord() {
        val f = doc()
        val sc = PdfEngine.scanPage(f, 0)
        val run = sc.runs.single { it.text.startsWith("First line") }
        val boxes = sc.chars.filter { it.run == sc.chars.first().run }.subList(5, 9) // "line"
        val sel = RectF2(boxes.minOf { it.box.left }, boxes.minOf { it.box.top }, boxes.maxOf { it.box.right }, boxes.maxOf { it.box.bottom })
        val out = File(dir, "erase.pdf")
        assertTrue(PdfEngine.replaceInRun(f, out, 0, run.opIndices, sel, "").verified)
        val t = text(out)
        assertTrue(t, t.replace(Regex(" +"), " ").contains("First of the contract")); assertFalse(t, t.contains("First line"))
        assertTrue(t, t.contains("Second line continues here"))
    }

    @Test fun eraseWholeLine() {
        val f = doc()
        val sc = PdfEngine.scanPage(f, 0)
        val run = sc.runs.single { it.text.startsWith("First line") }
        val out = File(dir, "erase_all.pdf")
        PdfEngine.replaceInRun(f, out, 0, run.opIndices, run.bounds, "")
        val t = text(out)
        assertFalse(t, t.contains("First line")); assertTrue(t, t.contains("Second line continues here"))
    }

    @Test fun oldAnnotationCanBeFoundAndRemoved() {
        val f = doc()
        val marked = File(dir, "marked.pdf")
        val sc = PdfEngine.scanPage(f, 0)
        val run = sc.runs.single { it.text.startsWith("First line") }
        PdfTools.addMarkup(f, marked, 0, listOf(run.bounds), MarkupType.HIGHLIGHT, 0xFFFFEB3B.toInt(), null)
        val list = PdfTools.annotations(marked, 0)
        assertEquals(1, list.size); assertEquals("Highlight", list[0].subtype)
        assertTrue(list[0].bounds.contains((run.bounds.left + run.bounds.right) / 2, (run.bounds.top + run.bounds.bottom) / 2, 2f))
        val out = File(dir, "unmarked.pdf")
        PdfTools.deleteAnnotation(marked, out, 0, list[0].index)
        assertEquals(0, PdfTools.annotations(out, 0).size)
    }
}
