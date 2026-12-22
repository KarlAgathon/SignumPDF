package io.github.karlagathon.signumpdf

import androidx.test.core.app.ApplicationProvider
import io.github.karlagathon.signumpdf.pdf.CharBox
import io.github.karlagathon.signumpdf.pdf.MarkupType
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.read.BlockType
import io.github.karlagathon.signumpdf.read.Match154
import io.github.karlagathon.signumpdf.read.Reflow
import io.github.karlagathon.signumpdf.ui.read.Options154
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class Release154Test {
    /** lines of a page, each letter 6 wide, lines 14 apart */
    private fun page(vararg lines: String, x: Float = 0f): List<CharBox> = lines.flatMapIndexed { n, l ->
        var sp = false
        l.mapIndexedNotNull { i, c -> if (c == ' ') { sp = true; null } else CharBox(c.toString(), RectF2(x + i * 6f, n * 14f, x + i * 6f + 6f, n * 14f + 12f), n, sp).also { sp = false } }
    }

    @Test fun joinedHyphensAndLineBreaksAreFound() {
        val ch = page("Uredjaj postavi na rav-", "nu i cvrstu podlogu.")
        val text = "Uredjaj postavi na ravnu i cvrstu podlogu."
        val map = Match154.align(text, ch)
        assertTrue(text.indices.filter { !text[it].isWhitespace() }.all { map[it] >= 0 })
        val at = text.indexOf("ravnu"); val lines = Match154.lines(text, map, at, at + 5, ch)!!
        assertEquals(2, lines.size); assertEquals(19 * 6f, lines[0].left, .01f); assertEquals(0f, lines[1].left, .01f); assertEquals(12f, lines[1].right, .01f)
    }

    @Test fun theSameWordsAreTakenWhereTheBlockIs() {
        val ch = page("Prije upotrebe procitaj uputstvo.", "Nesto drugo stoji ovdje.", "Prije upotrebe procitaj uputstvo.")
        val low = Match154.align("Prije upotrebe procitaj uputstvo.", ch, 40f)
        assertEquals(2, ch[low[0]].run); assertEquals(0, ch[Match154.align("Prije upotrebe procitaj uputstvo.", ch, 11f)[0]].run)
    }

    @Test fun nothingIsMarkedWhenTheWordsAreNotThere() {
        val ch = page("Sasvim drugi tekst na ovoj stranici.")
        val text = "Ovoga ovdje uopste nema"
        assertNull(Match154.lines(text, Match154.align(text, ch), 0, text.length, ch))
        assertNull(Match154.lines("   ", Match154.align("   ", ch), 0, 3, ch))
    }

    @Test fun ligaturesAndTwoColumns() {
        val left = page("prvi stupac ima", "svoje recenice"); val right = page("drugi stupac je", "tamo desno sam", x = 300f).map { it.copy(run = it.run + 5) }
        // the page lists the columns line by line, the text column by column
        val ch = left.filter { it.run == 0 } + right.filter { it.run == 5 } + left.filter { it.run == 1 } + right.filter { it.run == 6 }
        val text = "prvi stupac ima svoje recenice"
        val r = Match154.lines(text, Match154.align(text, ch), 0, text.length, ch)!!
        assertEquals(2, r.size); assertTrue(r.all { it.right < 200f })
        val lig = listOf(CharBox("e", RectF2(0f, 0f, 6f, 12f), 0, false), CharBox("ﬃ", RectF2(6f, 0f, 20f, 12f), 0, false), CharBox("cient", RectF2(20f, 0f, 50f, 12f), 0, false))
        assertTrue(Match154.align("efficient", lig).all { it >= 0 })
    }

    @Test fun marksComeBackIntoTheText() {
        val ch = page("Uputstvo cuvaj blizu uredjaja."); val text = "Uputstvo cuvaj blizu uredjaja."
        val map = Match154.align(text, ch); val lines = Match154.lines(text, map, 9, 20, ch)!!
        assertEquals(listOf(9..19), Match154.ranges(text, map, lines, ch))
        assertEquals(9..13, Match154.word(text, 11)); assertEquals(0..7, Match154.word(text, 0))
    }

    /** a real PDF: what is marked in Smart Read is the same words on the page, and it is read back */
    @Test fun aMarkFromSmartReadIsInTheRealPdf() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
        val src = File(ctx.cacheDir, "m154.pdf"); val out = File(ctx.cacheDir, "m154b.pdf")
        com.tom_roush.pdfbox.pdmodel.PDDocument().use { d ->
            val p = com.tom_roush.pdfbox.pdmodel.PDPage(com.tom_roush.pdfbox.pdmodel.common.PDRectangle.A4); d.addPage(p)
            com.tom_roush.pdfbox.pdmodel.PDPageContentStream(d, p).use { cs ->
                listOf("Place the device on a flat and solid base, at least", "ten centimetres from the wall so that air can pass.").forEachIndexed { i, l ->
                    cs.beginText(); cs.setFont(com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA, 12f); cs.newLineAtOffset(60f, 700f - i * 15f); cs.showText(l); cs.endText() }
            }
            d.save(src)
        }
        val b = Reflow.extract(src).first { it.type == BlockType.PARAGRAPH }
        val ch = PdfEngine.scanPage(src, 0).chars
        val at = b.text.indexOf("solid"); val end = b.text.indexOf("centimetres") + "centimetres".length
        val map = Match154.align(b.text, ch, b.y)
        val lines = Match154.lines(b.text, map, at, end, ch); assertNotNull(lines); assertEquals(2, lines!!.size)
        PdfTools.addMarkup(src, out, 0, lines, MarkupType.UNDERLINE, 0xFFD32F2F.toInt(), null)
        val hit = PdfTools.annotations(out, 0).single()
        assertEquals("Underline", hit.subtype); assertEquals(0xFFD32F2F.toInt(), hit.argb)
        assertEquals(b.text.substring(at, end), Match154.ranges(b.text, map, hit.lines, ch).single().let { b.text.substring(it.first, it.last + 1) })
    }

    @Test fun closeIsOneOfTheIconsAndNothingIsCut() {
        val ten = (1..10).map { "$it" }
        assertEquals(5, Options154.seen(348f, 11)); assertEquals("X", Options154.order(ten, "X", 5)[4]); assertEquals(11, Options154.order(ten, "X", 5).size)
        assertEquals(11, Options154.seen(800f, 11)); assertEquals("X", Options154.order(ten, "X", 11).last())
    }

    @Test fun timeIsOnlyShownWhenItIsKnown() {
        assertNull(Match154.left(1, 92, 5000)); assertNull(Match154.left(10, 92, 300)); assertNull(Match154.left(92, 92, 9000))
        assertEquals(6, Match154.left(35, 92, 3600)); assertEquals(1, Match154.minutes(1)); assertEquals(0, Match154.minutes(0)); assertEquals(40, Match154.minutes(8000))
    }

    @Test fun thinLeftoversAreNoPictures() {
        assertTrue(Match154.sliver(120f, 4f, false)); assertFalse(Match154.sliver(120f, 4f, true)); assertTrue(Match154.sliver(200f, 10f, false))
        assertFalse(Match154.sliver(60f, 20f, false)); assertFalse(Match154.sliver(12f, 12f, false))
    }

    @Test fun version() {
        val g = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(g.contains("versionCode = 141")); assertTrue(g.contains("versionName = \"1.5.4\""))
    }
}
