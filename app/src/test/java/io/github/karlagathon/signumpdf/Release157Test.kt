package io.github.karlagathon.signumpdf

import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import io.github.karlagathon.signumpdf.read.BlockType
import io.github.karlagathon.signumpdf.read.Furniture156
import io.github.karlagathon.signumpdf.read.Reflow
import io.github.karlagathon.signumpdf.ui.components.Bands157
import io.github.karlagathon.signumpdf.ui.components.Fit157
import io.github.karlagathon.signumpdf.ui.components.Place157
import io.github.karlagathon.signumpdf.ui.read.Frames157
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Release157Test {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    @Before fun fonts() { com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx) }

    @Test fun aBarStandsWhereItWasLeft() {
        // any corner, never over the three dots at the bottom right
        assertEquals(0, Place157.at(0f, 0f, 1000, 2000, 600, 100, 80, 90).x); assertEquals(0, Place157.at(0f, 0f, 1000, 2000, 600, 100, 80, 90).y)
        val low = Place157.at(1f, 1f, 1000, 2000, 600, 100, 80, 90)
        assertEquals(400, low.x); assertEquals(2000 - 90 - 100, low.y)
        assertEquals(1900, Place157.at(0f, 1f, 1000, 2000, 600, 100, 80, 90).y)
        // above the keyboard
        assertEquals(2000 - 700 - 100, Place157.at(0f, 1f, 1000, 2000, 600, 100, 80, 90, 700).y)
        assertEquals(.5f, Place157.share(200f, 400), .001f); assertEquals(1f, Place157.share(900f, 400), .001f)
    }

    @Test fun oneLetterSizeAndNothingCut() {
        val pages = mapOf(0 to floatArrayOf(.12f, .08f, .88f, .9f), 1 to floatArrayOf(.16f, .08f, .92f, .9f), 2 to floatArrayOf(.12f, .1f, .5f, .3f), 3 to floatArrayOf(.16f, .08f, .92f, .9f), 4 to floatArrayOf(.12f, .08f, .88f, .9f))
        val f = Frames157.from(pages)!!
        val widths = (0 until 5).map { f.of(it, pages[it]).let { b -> b[2] - b[0] } }
        widths.forEach { assertEquals(widths[0], it, .01f) }
        for ((i, own) in pages) { val b = f.of(i, own); assertTrue("page $i", b[0] <= own[0] + .005f && b[2] >= own[2] - .005f && b[1] <= own[1] && b[3] >= own[3]) }
        // a wide table is shown whole
        val wide = f.of(6, floatArrayOf(.02f, .1f, .98f, .8f)); assertTrue(wide[0] <= .021f && wide[2] >= .979f)
        // a page with three words is never blown up more than twice
        assertTrue(Frames157.from(mapOf(0 to floatArrayOf(.4f, .4f, .5f, .5f)))!!.of(0, floatArrayOf(.4f, .4f, .5f, .5f)).let { it[2] - it[0] } >= .499f)
        assertEquals(listOf(0), Frames157.sample(0, 1))
    }

    @Test fun onlyTheBandsOnTheScreenAreDrawn() {
        assertTrue(Bands157.visible(3000f, 5000, 1000).isEmpty())
        assertEquals(0..1, Bands157.visible(0f, 5000, 1000)); assertEquals(2..3, Bands157.visible(-2000f, 5000, 1000))
    }

    @Test fun menusFillEveryScreen() {
        val tabLying = Fit157(true, true, 1280, 800); val tab = Fit157(true, false, 800, 1280); val lying = Fit157(false, true, 850, 390); val up = Fit157(false, false, 390, 850)
        assertEquals(listOf(5, 3, 4, 2), listOf(tabLying, tab, lying, up).map { it.favourites })
        assertEquals(listOf(true, true, true, false), listOf(tabLying, tab, lying, up).map { it.one })
        assertTrue(lying.low && !tabLying.low); assertEquals(1f, up.scale, 0f); assertTrue(tab.scale > 1f)
        assertEquals(2, up.groups(1f)); assertEquals(1, up.groups(1.5f)); assertEquals(3, tab.tools(1f)); assertEquals(4, tabLying.tools(1f))
    }

    /** the book of the owner: number and chapter at the foot, also over two lines and in a chapter of one page */
    @Test fun footersWithTheChapterAreNotText() {
        val h = 800f
        fun b(p: Int, t: String, y: Float, x: Float = 60f) = Furniture156.Bit(p, t, y, h, x)
        val bits = listOf(
            b(0, "Chapter 1: In the Dingey of the \"Lady Vain\"", 60f), b(0, "The sea was calm", 300f), b(0, "Chapter 1: In the Dingey of the \"Lady Vain\" | 3", 750f),
            b(1, "went on", 300f), b(1, "4 | Chapter 1: In the Dingey of the \"Lady Vain\"", 750f),
            b(2, "Chapter 2: The Man Who was Going", 60f), b(2, "Nowhere", 85f), b(2, "The cabin", 300f), b(2, "Chapter 2: The Man Who was Going", 750f), b(2, "Nowhere | 5", 762f),
            b(3, "more", 300f), b(3, "6", 750f, 60f), b(3, "| Chapter 2: The Man Who was", 750f, 75f), b(3, "Going Nowhere", 762f),
            b(4, "Chapter 3: The Strange Face", 60f), b(4, "We left", 300f), b(4, "Chapter 3: The Strange Face | 7", 750f),
            b(5, "In 1887 there were 12", 300f), b(5, "8 | Only here and nowhere else", 750f))
        val gone = Furniture156.of(bits)
        val left = bits.indices.filter { it !in gone }.map { bits[it].text }
        assertFalse(left.toString(), left.any { it.contains("|") && !it.contains("Only here") })
        assertEquals(left.toString(), 1, left.count { it.startsWith("Chapter 1") }); assertEquals(1, left.count { it.startsWith("Chapter 2") }); assertEquals(1, left.count { it == "Nowhere" })
        assertFalse(left.toString(), left.contains("Going Nowhere")); assertEquals(1, left.count { it.startsWith("Chapter 3") })
        // words that are only there are never lost
        assertTrue(left.any { it.contains("Only here") }); assertTrue(left.contains("In 1887 there were 12"))
        assertEquals(14, Furniture156.value("xiv")); assertEquals(9, Furniture156.value("IX")); assertEquals(null, Furniture156.value("sea"))
    }

    @Test fun aHeadingInTwoLinesIsOneHeading() {
        assertTrue(Reflow.headingGoesOn157("Chapter 2: The Man Who was", "Going Nowhere", 20f, 20f, 25f))
        assertFalse(Reflow.headingGoesOn157("Chapter 1 By the water", "Chapter 2 On the hill", 20f, 20f, 25f))
        assertFalse(Reflow.headingGoesOn157("Safety", "1. Before use", 20f, 20f, 25f)); assertFalse(Reflow.headingGoesOn157("Safety", "Before use", 20f, 14f, 25f)); assertFalse(Reflow.headingGoesOn157("Safety", "Before use", 20f, 20f, 60f))
        val f = File(ctx.cacheDir, "h157.pdf")
        PDDocument().use { d -> val p = PDPage(PDRectangle.A4); d.addPage(p)
            PDPageContentStream(d, p).use { c ->
                fun t(y: Float, s: Float, v: String) { c.beginText(); c.setFont(PDType1Font.HELVETICA, s); c.newLineAtOffset(60f, y); c.showText(v); c.endText() }
                t(760f, 22f, "Chapter 2: The Man Who was Going"); t(733f, 22f, "Nowhere")
                for (k in 0 until 12) t(690f - k * 14f, 11f, "The cabin in which I found myself was small and rather untidy, line $k")
            }; d.save(f) }
        val heads = Reflow.extract(f, clean = true).filter { it.type == BlockType.HEADING }
        assertEquals(listOf("Chapter 2: The Man Who was Going Nowhere"), heads.map { it.text }); assertNotNull(heads)
    }

    /** 1.8.0, owner's video: a white title on a coloured picture became purple when it was moved */
    @Test fun theColourOfTheLettersComesFromTheDocument() {
        val f = File(ctx.cacheDir, "ink180.pdf")
        PDDocument().use { d -> val p = PDPage(PDRectangle.A4); d.addPage(p)
            PDPageContentStream(d, p).use { c ->
                for (n in 0 until 60) { c.setNonStrokingColor(200 - n * 2, 60, 80 + n * 2); c.addRect(n * 10f, 500f, 10f, 300f); c.fill() }
                fun t(y: Float, v: String, r: Int, g: Int, b: Int) { c.setNonStrokingColor(r, g, b); c.beginText(); c.setFont(PDType1Font.HELVETICA_BOLD, 40f); c.newLineAtOffset(60f, y); c.showText(v); c.endText() }
                t(700f, "Welcome Guide", 255, 255, 255); t(400f, "Blue words", 21, 101, 192); t(300f, "Dark", 17, 17, 17)
            }; d.save(f) }
        val runs = io.github.karlagathon.signumpdf.pdf.PdfEngine.scanPage(f, 0).runs
        fun ink(t: String) = io.github.karlagathon.signumpdf.pdf.Ink161.exact(runs.first { it.text == t }.ink!!)
        assertEquals(0xFFFFFFFF.toInt(), ink("Welcome Guide")); assertEquals(0xFF1565C0.toInt(), ink("Blue words")); assertEquals(0xFF000000.toInt(), ink("Dark"))
    }

    /** generated card: blue with bright bars up to the edge, round corners, [rim] pixels of a brown table around it */
    private fun card(rim: Int, frame: Boolean = false, w: Int = 900, h: Int = 567): IntArray {
        val r = 33
        return IntArray(w * h) { i -> val x = i % w; val y = i / w
            val ax = minOf(x - rim, w - 1 - rim - x); val ay = minOf(y - rim, h - 1 - rim - y)
            val out = ax < 0 || ay < 0 || (ax < r && ay < r && (r - ax) * (r - ax) + (r - ay) * (r - ay) > r * r)
            if (out) 0x5A2210 + (x * 7 + y * 3) % 9 else if (frame && minOf(ax, ay) < 12) 0xF0F0F0 else if (y > h / 2 && y / 40 % 2 == 0) 0xEDE6DA else 0x1E4FA3 }
    }

    @Test fun theTableAroundACardGoesAndTheCardIsNeverPainted() {
        val cut = io.github.karlagathon.signumpdf.scan.CardRim157.of(card(9), 900, 567)
        cut.forEach { assertTrue(cut.toList().toString(), it in 9..12) }
        assertEquals(listOf(0, 0, 0, 0), io.github.karlagathon.signumpdf.scan.CardRim157.of(card(0), 900, 567).toList())
        // a white frame that is printed on the card stays
        assertEquals(listOf(0, 0, 0, 0), io.github.karlagathon.signumpdf.scan.CardRim157.of(card(0, frame = true), 900, 567).toList())
        // no stripes: every pixel of the card is as it was photographed
        val px = card(0).map { it or (0xFF shl 24) }.toIntArray()
        val b = android.graphics.Bitmap.createBitmap(px, 900, 567, android.graphics.Bitmap.Config.ARGB_8888)
        val o = io.github.karlagathon.signumpdf.scan.OpenCvScanner.cleanExterior(b, card = true)
        val got = IntArray(o.width * o.height).also { o.getPixels(it, 0, o.width, 0, 0, o.width, o.height) }
        assertEquals(900 * 567, got.size); assertTrue(got.contentEquals(px))
    }
}
