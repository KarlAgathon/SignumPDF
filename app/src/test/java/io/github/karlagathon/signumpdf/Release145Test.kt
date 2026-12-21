package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.diagnostics.Diag2
import io.github.karlagathon.signumpdf.diagnostics.Privacy
import io.github.karlagathon.signumpdf.diagnostics.Stats
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.TextLayout145
import io.github.karlagathon.signumpdf.pdf.TextLinks145
import io.github.karlagathon.signumpdf.scan.ScanEnhance
import io.github.karlagathon.signumpdf.ui.workspace.InkStyle145
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 1.4.5 (owner's list 18.–20.12.2026): links, text layout, smart B/W, ink style, diagnostics 2.0, edge-to-edge scans. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class Release145Test {

    @Test fun linksAndEmailsAreFoundNotInvented() {
        val t = "Mail info@example.org or visit www.example.com/help."
        val f = TextLinks145.find(t)
        assertEquals(2, f.size)
        assertEquals("mailto:info@example.org", f[0].uri)
        assertEquals("https://www.example.com/help", f[1].uri)
        assertNull(TextLinks145.at("Nothing to open here", .5f))
        // an e-mail is never also reported as a web address
        assertEquals(1, TextLinks145.find("a.b@firma.de").size)
    }

    @Test fun alignmentAndJustify() {
        assertEquals(2f, TextLayout145.lineX(TextLayout145.LEFT, 50f, 100f), 0.01f)
        assertEquals(25f, TextLayout145.lineX(TextLayout145.CENTER, 50f, 100f), 0.01f)
        assertEquals(48f, TextLayout145.lineX(TextLayout145.RIGHT, 50f, 100f), 0.01f)
        assertEquals(0f, TextLayout145.justifyGap("one two", 50f, 100f, isLast = true), 0.01f)
        assertEquals(0f, TextLayout145.justifyGap("single", 50f, 100f, isLast = false), 0.01f)
        assertEquals(23f, TextLayout145.justifyGap("a b c", 50f, 100f, isLast = false), 0.01f)
    }

    @Test fun listsAddAndRemoveMarkers() {
        val bullets = TextLayout145.apply("milk\nbread", TextLayout145.ListKind.BULLET)
        assertEquals(TextLayout145.ListKind.BULLET, TextLayout145.kindOf(bullets))
        val numbers = TextLayout145.apply("milk\nbread", TextLayout145.ListKind.NUMBER)
        assertEquals(TextLayout145.ListKind.NUMBER, TextLayout145.kindOf(numbers))
        assertTrue(numbers.lines()[1].contains("2"))
        val plain = TextLayout145.apply(numbers, TextLayout145.ListKind.NONE)
        assertEquals("milk\nbread", plain)
        assertEquals(1 to "x", TextLayout145.strip("    • x"))
    }

    @Test fun smartBwKeepsOnlyRealColour() {
        val w = 6; val h = 6
        val white = 0xFFFFFFFF.toInt(); val black = 0xFF000000.toInt(); val blue = 0xFF1030C0.toInt()
        val clean = IntArray(w * h) { white }.also { it[0] = black }
        val colour = IntArray(w * h) { 0xFFF0E8D0.toInt() }      // slightly yellow paper in the colour look
        for (y in 2..4) for (x in 2..4) colour[y * w + x] = blue  // a blue stamp
        colour[5] = blue                                          // a single coloured speck = noise
        val out = ScanEnhance.smartMix(clean, colour, w, h)
        assertEquals(blue, out[3 * w + 3])     // the stamp stays blue
        assertEquals(white, out[5 * w + 0])    // the paper is the clean white, not yellow
        assertEquals(black, out[0])            // text from the clean look
        assertEquals(white, out[5])            // the speck is dropped
        // nothing is invented: every pixel comes from one of the two looks
        out.forEachIndexed { i, c -> assertTrue(c == clean[i] || c == colour[i]) }
    }

    @Test fun inkStyleKeepsTransparentBackground() {
        val w = 5; val h = 5
        val src = IntArray(w * h) { 0 }.also { it[12] = 0xFF000000.toInt() }
        val red = 0xFFD00000.toInt()
        val out = InkStyle145.process(src, w, h, red, 0, 0, 0)
        assertEquals(0, out[0] ushr 24)
        assertTrue((out[12] ushr 24) > 200)
        assertTrue((out[12] shr 16 and 255) > 150)
        val thick = InkStyle145.process(src, w, h, 0, 0, 0, 1)
        assertTrue((thick[11] ushr 24) > 0)   // one pixel thicker
    }

    @Test fun cpuIsShareOfWholePhoneAndCores() {
        val c = Diag2.cpu(2000, 1000)
        assertNotNull(c)
        assertEquals(2.0, c!!.cores, 1e-9)
        assertEquals(200.0 / c.coreCount, c.totalPercent, 1e-9)
        assertNull(Diag2.cpu(10, 0))
    }

    @Test fun statsShowSampleCountAndPrivacyCleans() {
        assertNull(Stats.summary(emptyList()))
        val s = Stats.summary((1..100).map { it.toDouble() })!!
        assertEquals(100, s.n)
        assertEquals(50.0, s.p50, 1.0)
        val t = Privacy.clean("file /storage/emulated/0/Doc.pdf from a@b.de nr 123456789012")
        assertFalse(t.contains("emulated") || t.contains("a@b.de") || t.contains("123456789012"))
    }

    @Test fun automaticPageHasNoWhiteBorder() {
        val box = PdfTools.pageBox(PdfTools.PageLayout(PdfTools.Paper.FIT), 1000, 1400)
        assertEquals(1000f / 1400f, box.width / box.height, 0.001f)
        assertEquals(842f, box.height, 0.5f)
    }

    @Test fun releaseIs145() {
        val g = listOf(java.io.File("build.gradle.kts"), java.io.File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        // 1.4.6: later versions keep counting up
        assertTrue(Regex("versionCode = (\\d+)").find(g)!!.groupValues[1].toInt() >= 132)
    }
}
