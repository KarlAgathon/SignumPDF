package io.github.karlagathon.signumpdf

import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import io.github.karlagathon.signumpdf.pdf.ContentScanner
import io.github.karlagathon.signumpdf.pdf.MarkupType
import io.github.karlagathon.signumpdf.pdf.NoRoom156
import io.github.karlagathon.signumpdf.pdf.OutlineEntry
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.Pictures156
import io.github.karlagathon.signumpdf.pdf.Piece156
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.Restyle156
import io.github.karlagathon.signumpdf.pdf.TextFormat
import io.github.karlagathon.signumpdf.pdf.Find156
import io.github.karlagathon.signumpdf.read.Furniture156
import io.github.karlagathon.signumpdf.read.Reflow
import io.github.karlagathon.signumpdf.ui.components.Chapters156
import io.github.karlagathon.signumpdf.ui.components.Colour156
import io.github.karlagathon.signumpdf.ui.components.MarkStyle156
import io.github.karlagathon.signumpdf.ui.read.Turn156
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Release156Test {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val blue = 0xFF1554B8.toInt()
    @Before fun fonts() { com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx) }

    /** a heading in four pieces, a red word after it on the next line, and text right of the first line */
    private fun source(): File {
        val f = File(ctx.cacheDir, "s156.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            PDPageContentStream(d, p).use { c ->
                c.setNonStrokingColor(.2f, .2f, .2f)
                c.beginText(); c.setFont(PDType1Font.HELVETICA_BOLD, 16f); c.newLineAtOffset(60f, 700f)
                listOf("Adding ", "supple", "mental oxygen", " ").forEach { c.showText(it) }; c.endText()
                c.beginText(); c.setFont(PDType1Font.HELVETICA, 11f); c.newLineAtOffset(60f, 670f); c.showText("Oxygen may be prescribed by your clinician."); c.endText()
                c.beginText(); c.setFont(PDType1Font.HELVETICA, 11f); c.newLineAtOffset(60f, 640f); c.showText("short"); c.endText()
                c.beginText(); c.setFont(PDType1Font.HELVETICA, 11f); c.newLineAtOffset(100f, 640f); c.showText("neighbour"); c.endText()
            }
            d.save(f)
        }
        return f
    }
    private fun glyphs(f: File) = PdfEngine.withDoc(f) { d -> d.getPage(0).let { ContentScanner(it, PdfEngine.geom(it)).scan().runs() } }
    private fun line(f: File, t: String) = glyphs(f).first { it.first.text.contains(t) }

    @Test fun aLineInPiecesGetsANewColourAndKeepsItsLetters() {
        val src = source(); val out = File(ctx.cacheDir, "o156.pdf"); val (run, g) = line(src, "oxygen")
        assertTrue("the line is written in pieces", run.opIndices.size > 1)
        Restyle156.colour(src, out, 0, listOf(Piece156(run.opIndices, run.bounds)), blue)
        val (_, now) = line(out, "oxygen")
        val ink = now.filter { it.unicode?.isBlank() == false }
        assertTrue(ink.all { (it.color or 0xFF000000.toInt()) == blue })
        assertEquals(g.filter { it.unicode?.isBlank() == false }.map { it.unicode to it.font.name }, ink.map { it.unicode to it.font.name })
        g.zip(now).forEach { (a, b) -> assertEquals(a.x0, b.x0, .05f) }
        // the next line keeps its own colour
        assertTrue(line(out, "clinician").second.filter { it.unicode?.isBlank() == false }.all { it.color == line(src, "clinician").second.first().color })
    }

    @Test fun onlyTheChosenWordIsColoured() {
        val src = source(); val out = File(ctx.cacheDir, "o156b.pdf"); val (run, g) = line(src, "clinician")
        val at = run.text.indexOf("prescribed"); val part = g.subList(at, at + 10)
        val rect = RectF2(part.first().x0, run.bounds.top, part.last().x1, run.bounds.bottom)
        Restyle156.colour(src, out, 0, listOf(Piece156(run.opIndices, rect)), blue)
        val now = line(out, "clinician").second
        assertEquals("prescribed", now.filter { (it.color or 0xFF000000.toInt()) == blue }.joinToString("") { it.unicode.orEmpty() })
        g.zip(now).forEach { (a, b) -> assertEquals(a.x0, b.x0, .05f) }
    }

    @Test fun fontAndSizeOfALineInPieces() {
        val src = source(); val out = File(ctx.cacheDir, "o156c.pdf"); val (run, _) = line(src, "oxygen")
        val family = io.github.karlagathon.signumpdf.pdf.DocumentFonts.catalog.first().id
        Restyle156.font(src, out, 0, listOf(Piece156(run.opIndices, run.bounds)), TextFormat(true, 1.25f, blue, family)) { ctx.assets.open(it) }
        val now = line(out, "supplemental").second.filter { it.unicode?.isBlank() == false }
        assertEquals("Addingsupplementaloxygen", now.joinToString("") { it.unicode.orEmpty() }); assertTrue(now.all { (it.color or 0xFF000000.toInt()) == blue })
        assertEquals(20f, now.first().size, .6f); assertEquals(60f, now.first().baseX, .5f)
        assertEquals(1, glyphs(out).count { it.first.text.contains("oxygen") })
    }

    @Test fun wordsThatDoNotFitAreRefusedAndNothingIsWritten() {
        val src = source(); val out = File(ctx.cacheDir, "o156d.pdf").apply { delete() }; val (run, g) = line(src, "short")
        val word = g.take(5); val rect = RectF2(word.first().x0, run.bounds.top, word.last().x1, run.bounds.bottom)
        val family = io.github.karlagathon.signumpdf.pdf.DocumentFonts.catalog.first().id
        val e = runCatching { Restyle156.font(src, out, 0, listOf(Piece156(run.opIndices, rect)), TextFormat(false, 3f, null, family)) { ctx.assets.open(it) } }.exceptionOrNull()
        assertTrue("$e", e is NoRoom156); assertFalse(out.exists())
    }

    @Test fun colourBehindTheWordsComesBack() {
        val one = listOf<Any>(COSInteger.ONE, com.tom_roush.pdfbox.contentstream.operator.Operator.getOperator("g"))
        val q = com.tom_roush.pdfbox.contentstream.operator.Operator.getOperator("q"); val qq = com.tom_roush.pdfbox.contentstream.operator.Operator.getOperator("Q")
        assertEquals(one, Restyle156.fillBefore(one + q + COSInteger.ZERO + com.tom_roush.pdfbox.contentstream.operator.Operator.getOperator("g") + qq, 6))
    }

    @Test fun markLookIsInThePdf() {
        val src = source(); val out = File(ctx.cacheDir, "o156e.pdf"); val (run, _) = line(src, "clinician")
        PdfTools.addMarkup(src, out, 0, listOf(run.bounds), MarkupType.UNDERLINE, blue, null, width = 2f, opacity = .6f)
        val h = PdfTools.annotations(out, 0).single()
        assertEquals(blue, h.argb); assertEquals(2f, h.width, .01f); assertEquals(.6f, h.opacity!!, .01f)
    }

    @Test fun pageNumbersAndRunningLinesAreNotText() {
        val h = 800f
        val bits = (0 until 6).flatMap { p -> listOf(
            Furniture156.Bit(p, "Accessories", 28f, h), Furniture156.Bit(p, "${p + 3}", 770f, h),
            Furniture156.Bit(p, "WARNING", if (p < 3) 50f else 300f, h), Furniture156.Bit(p, "Step $p of the text", 200f, h)) } + Furniture156.Bit(0, "Accessories for the device", 120f, h)
        val gone = Furniture156.of(bits).map { bits[it].text }
        assertEquals(6, gone.count { it == "Accessories" }); assertEquals(6, gone.count { it.toIntOrNull() != null }); assertEquals(12, gone.size)
        // words that are nowhere else stay once; two pages are never enough
        val lone = (0 until 4).map { Furniture156.Bit(it, "Report of the river", 28f, h) } + (0 until 4).map { Furniture156.Bit(it, "text $it", 300f, h) }
        assertEquals(3, Furniture156.of(lone).size)
        assertTrue(Furniture156.of(bits.filter { it.page < 2 }).isEmpty())
        // numbers that do not run along with the pages are real
        assertTrue(Furniture156.of((0 until 5).map { Furniture156.Bit(it, listOf("12", "7", "90", "3", "41")[it], 770f, h) }).isEmpty())
    }

    @Test fun smallSignStandsBesideItsWord() {
        val f = File(ctx.cacheDir, "sign156.pdf")
        PDDocument().use { d -> repeat(4) { n ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            val img = PDImageXObject(d, java.io.ByteArrayInputStream(byteArrayOf(0, 1, 2, 1, 0, 2)), null, 3, 2, 8, com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceGray.INSTANCE).apply {
                cosObject.setItem(COSName.COLORSPACE, COSArray().apply { add(COSName.INDEXED); add(COSName.DEVICECMYK); add(COSInteger.get(2)); add(COSString(byteArrayOf(0, 0, 0, 0, 0, 0, 0, -1, 0, -1, -1, 0))) }) }
            PDPageContentStream(d, p).use { c ->
                fun t(x: Float, y: Float, s: Float, v: String) { c.beginText(); c.setFont(PDType1Font.HELVETICA, s); c.newLineAtOffset(x, y); c.showText(v); c.endText() }
                t(400f, 815f, 8f, "Accessories"); t(500f, 24f, 8f, "${n + 5}")
                t(60f, 750f, 11f, "Attach the filter to the port of the device $n.")
                c.drawImage(img, 60f, 600f, 200f, 100f); c.drawImage(img, 60f, 560f, 19f, 16f)
                t(86f, 562f, 14f, "WARNING"); t(60f, 535f, 11f, "Accessories are used by one patient only and never by two.")
            }
        }; d.save(f) }
        val pages = Reflow.extract(f, imageDir = File(ctx.cacheDir, "sign156").apply { deleteRecursively() }, clean = true).groupBy { it.page }
        assertEquals(4, pages.size)
        pages.values.forEach { b ->
            assertFalse(b.any { it.text.trim() == "Accessories" || it.text.trim().toIntOrNull() != null })
            assertTrue(b.any { it.text.startsWith("Accessories are used") })
            // Robolectric may not be able to save a picture; when it does, the sign is at its word
            if (b.any { it.image != null || it.icon != null }) assertTrue(b.single { it.text.startsWith("WARNING") }.icon != null)
        }
        // everything stays for the Word file
        assertTrue(Reflow.extract(f).any { it.text.contains("Accessories") && !it.text.contains("used") })
        PdfEngine.withDoc(f) { d ->
            val r = d.getPage(0).resources; val x = r.getXObject(r.xObjectNames.first()) as PDImageXObject
            val px = Pictures156.pixels(x)!!
            assertEquals(6, px.size); assertEquals(0xFFFFFFFF.toInt(), px[0]); assertEquals(px[1], px[3]); assertEquals(px[2], px[5]); assertTrue((px[1] and 0xFF) < 90 && (px[2] shr 16 and 0xFF) > 150)
        }
    }

    @Test fun searchCountsEveryWordAndStartsAtThePage() {
        val texts = listOf("the type of type", null, "Type A", "nothing")
        val hits = Find156.hits(texts, emptyList(), "type")
        assertEquals(listOf(0, 0, 2), hits.map { it.page }); assertEquals(listOf(0, 1, 0), hits.map { it.nth })
        assertEquals(2, Find156.startAt(hits, 1)); assertEquals(0, Find156.startAt(hits, 3))
    }

    @Test fun aWordWrittenInPiecesIsFoundInTheRealPdf() {
        val texts = arrayOfNulls<String>(1); Find156.read(source()) { i, t, _ -> texts[i] = t }
        assertEquals("${texts[0]}", 1, Find156.hits(texts.toList(), emptyList(), "supplemental").size)
        assertEquals(2, Find156.boxes(source(), 0, "oxygen").size)
    }

    @Test fun contentsAreInOrder() {
        val list = Chapters156.of(listOf(OutlineEntry("Setup", 2, 0), OutlineEntry("Filter", 3, 1), OutlineEntry("Care", 9, 0)))
        val tree = Chapters156.tree(list)
        assertEquals(2, tree.size); assertEquals("Filter", Chapters156.now(list, 5)?.title); assertEquals("Care", Chapters156.now(list, 12)?.title)
        assertNull(Chapters156.now(list, 0))
    }

    @Test fun ownColours() {
        assertEquals("#1554B8", Colour156.hex(blue)); assertEquals(blue, Colour156.parse("#1554b8")); assertEquals(blue, Colour156.parse("1554B8")); assertNull(Colour156.parse("#15"))
        val c = Colour156.hsl(blue); val back = Colour156.argb(c[0], c[1], c[2])
        for (s in listOf(16, 8, 0)) assertEquals((blue shr s and 255).toFloat(), (back shr s and 255).toFloat(), 2f)
        val m = MarkStyle156(blue, 2f, .5f); assertEquals(m, MarkStyle156.parse(m.text())); assertNull(MarkStyle156.parse("x"))
    }

    @Test fun aTurnedPageBeginsWithTheLineThatDidNotFit() {
        val rows = (0 until 30).map { Turn156.Row(20f + it * 40f, 55f + it * 40f) }
        // 20..1000: the line at 980..1015 is cut
        assertEquals(980f, Turn156.next(rows, 20f, 1000f), .01f)
        // a picture larger than the screen never stops the turning
        assertEquals(1000f, Turn156.next(listOf(Turn156.Row(-200f, 3000f)), 20f, 1000f), .01f)
        assertEquals(60f, Turn156.first(rows, 25f, 300f), .01f)
    }

    @Test fun version() {
        val g = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(g.contains("versionCode = 143")); assertTrue(g.contains("versionName = \"1.5.6\""))
    }
}
