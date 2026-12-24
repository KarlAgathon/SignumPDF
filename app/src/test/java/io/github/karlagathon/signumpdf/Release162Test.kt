package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.diagnostics.Report162
import io.github.karlagathon.signumpdf.ui.v159.LensMove162
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.6.2: the magnifier moves the page with a quick stroke, knows the right page at an edge, and the report says only what it knows. */
class Release162Test {
    @Test fun aQuickStrokeMovesASlowFingerReads() {
        assertTrue(LensMove162.slides(80f, -900f)); assertTrue(LensMove162.slides(0f, 700f))
        assertFalse("reading along a line", LensMove162.slides(1500f, 120f)); assertFalse("slowly down", LensMove162.slides(10f, 230f)); assertFalse("diagonal", LensMove162.slides(800f, 900f))
    }
    @Test fun nearerToTheEdgeIsFaster() {
        assertEquals(0f, LensMove162.edge(0f), 0f); assertEquals(0f, LensMove162.edge(-1f), 0f); assertTrue(LensMove162.edge(.2f) < 130f); assertTrue(LensMove162.edge(1f) > 800f); assertEquals(LensMove162.edge(1f), LensMove162.edge(4f), 0f)
    }
    /** owner's video 24.12.2026: with cut margins page 7 reaches under page 8, and its hidden rest was shown */
    @Test fun theShownPartDecides() {
        val shown = listOf(Triple(7, -400f, 370f), Triple(8, 384f, 1200f))
        assertEquals(7, LensMove162.page(300f, shown)); assertEquals(8, LensMove162.page(390f, shown)); assertEquals(8, LensMove162.page(430f, shown)); assertEquals(7, LensMove162.page(372f, shown)); assertNull(LensMove162.page(10f, emptyList()))
    }
    private fun report(crashes: String, errors: String = "0") = "SIGNUM PDF DIAGNOSTIC REPORT\napp_version=1.6.2\n[DEVICE_AND_ENVIRONMENT]\ncpu_cores=8\n[SUMMARY]\nobserved_crashes=$crashes\nobserved_anrs=0\nhandled_failures=$errors\n[MEMORY]\npss_avg_mib=407.48\n[CPU]\naverage_core_equivalent_percent=40.0\n[RENDERING]\nmissed_deadline_percent=3.79"
    @Test fun wellOnlyWhenTheReportSaysSo() {
        assertEquals(true, Report162.well(report("0"))); assertEquals(false, Report162.well(report("1"))); assertEquals(false, Report162.well(report("0", "3"))); assertNull("unknown is not good", Report162.well(report("N/A"))); assertNull(Report162.well(""))
    }
    @Test fun theSameProcessorNumberAsOnTheScreen() {
        assertEquals(5.0, Report162.processor(report("0"))!!, .01); assertEquals(407.48, Report162.memory(report("0"))!!, .01); assertEquals(96.21, Report162.onTime(report("0"))!!, .01); assertNull(Report162.processor("x=1"))
    }
    @Test fun jobsAreCounted() {
        assertEquals(12 to 1, Report162.jobs(listOf("PDF_OPEN success=10 failure=1 cancelled=0", "PDF_SAVE success=2 failure=0"))); assertNull(Report162.jobs(listOf("nothing")))
    }
    @Test fun theSignatureStaysOnThePaper() {
        val m = io.github.karlagathon.signumpdf.ui.scan.SignMath162; val s = io.github.karlagathon.signumpdf.ui.scan.SignSpec149("a", .55f, .78f, .32f); val tall = .25f
        val far = m.move(s, 9f, 9f, tall); assertEquals(1f, far.x + far.w, .001f); assertEquals(1f, far.y + far.w * tall, .001f); assertEquals(0f, m.move(s, -9f, -9f, tall).x, 0f)
        val put = m.put(s, .5f, .4f, tall); assertEquals(.5f, put.x + put.w / 2, .001f); assertEquals(.4f, put.y + put.w * tall / 2, .001f)
        val big = m.grow(put, 1.5f, tall); assertEquals(.48f, big.w, .001f); assertEquals(.5f, big.x + big.w / 2, .001f); assertEquals(.4f, big.y + big.w * tall / 2, .001f)
        assertEquals(1f, m.grow(s, 99f, tall).w, .001f); assertEquals(m.LEAST, m.grow(s, .0001f, tall).w, .001f)
        val c = m.corner(s, .1f, tall); assertEquals(s.x, c.x, 0f); assertEquals(.42f, c.w, .001f); assertEquals(.45f, m.corner(s, 5f, tall).w, .001f)
        assertTrue("a very tall signature fits as well", m.keep(s.copy(w = 1f), 4f).let { it.w * 4f <= 1.001f })
    }
    /** owner's video: the closed code was read again at once */
    @Test fun aClosedCodeStaysClosed() {
        val c = io.github.karlagathon.signumpdf.ui.v159.Closed162(2500); assertTrue(c.shows("a", 0)); c.close("a", 1000)
        for (t in 1100L..9000L step 200) assertFalse("still before the camera at $t", c.shows("a", t))
        assertTrue("away for a while and back", c.shows("a", 12_000)); c.close("a", 13_000); assertTrue("another code at once", c.shows("b", 13_100))
    }
    private val pw = 640; private val ph = 900
    private fun page(level: (Int, Int) -> Int = { _, _ -> 235 }) = IntArray(pw * ph) { level(it % pw, it / pw) }
    /** owner's video: a small black corner stayed at the lower left */
    @Test fun aDarkCornerIsPaper() {
        val rim = io.github.karlagathon.signumpdf.scan.PageRim160
        val g = page { x, y -> if (x < 14 - (ph - 1 - y) / 3) 15 else 235 }; val r = rim.wedges(g, pw, ph)
        assertTrue("found", r != null); assertTrue("at the corner ${r!!.runs[0][ph - 1]}", r.runs[0][ph - 1] in 14..16); assertEquals("only there", 0, r.runs[0][ph / 2]); assertTrue(r.runs[1].all { it == 0 })
        val cutOff = rim.wedges(page { x, y -> if (x > pw - 1 - (16 - y).coerceAtLeast(0)) 10 else 235 }, pw, ph); assertTrue("upper right", cutOff != null && cutOff.runs[1][0] >= 15)
    }
    @Test fun printNearTheCornerStays() {
        val rim = io.github.karlagathon.signumpdf.scan.PageRim160
        assertNull("a mark a little inside", rim.wedges(page { x, y -> if (x in 6..30 && y in ph - 12..ph - 9 || x in 6..9 && y in ph - 40..ph - 9) 10 else 235 }, pw, ph))
        assertNull("a line that runs along the lower edge", rim.wedges(page { _, y -> if (y >= ph - 3) 10 else 235 }, pw, ph)?.takeIf { r -> r.runs[0].any { it > 0 } || r.runs[1].any { it > 0 } })
        assertNull("one letter of grey", rim.wedges(page { x, y -> if (x < 5 && y > ph - 8) 190 else 235 }, pw, ph))
    }
    /** what is shown while a size is chosen stands in the file at the same place */
    @Test fun theScanStandsOnItsPaper() {
        val t = io.github.karlagathon.signumpdf.pdf.PdfTools; fun l(p: io.github.karlagathon.signumpdf.pdf.PdfTools.Paper, m: Float) = io.github.karlagathon.signumpdf.pdf.PdfTools.PageLayout(p, marginPt = m)
        val fit = t.imageBox(l(io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.FIT, 48f), 1000, 1400); assertEquals(0f, fit[0], .01f); assertEquals(842f, fit[3], .01f)
        val a4 = t.imageBox(l(io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.A4, 24f), 1000, 1400); val b = t.pageBox(l(io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.A4, 24f), 1000, 1400)
        assertEquals("in the middle", b.width, a4[0] * 2 + a4[2], .01f); assertEquals(b.height, a4[1] * 2 + a4[3], .01f); assertEquals("not stretched", 1.4f, a4[3] / a4[2], .001f); assertTrue(a4[0] >= 23.9f && a4[1] >= 23.9f)
        assertTrue("a larger margin", t.imageBox(l(io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.A4, 48f), 1000, 1400)[2] < a4[2])
    }
    private fun words(id: String, cx: Float, cy: Float, text: String = "Haus am Hafen", w: Float = 100f, h: Float = 20f) = io.github.karlagathon.signumpdf.pdf.Overlay(id, io.github.karlagathon.signumpdf.pdf.OverlayKind.TEXT, 0, cx, cy, w, h, text = text, fontSize = 14f)
    /** owner's video: too many blue lines over the whole page */
    @Test fun oneShortLineEachWay() {
        val o = words("a", 300f, 200f); val date = words("d", 60f, 200f, "25.12.26", 50f); val above = words("b", 300f, 150f)
        val s = io.github.karlagathon.signumpdf.ui.workspace.Guide162.of(o, listOf(date, above), 250f, 200f)
        assertEquals(250f, s.up!!.first, 0f); assertEquals("from the text above", 135f, s.up!!.second, .01f); assertEquals(215f, s.up!!.third, .01f)
        assertEquals("under the letters", 210f, s.across!!.first, 0f); assertEquals("from the date", 30f, s.across!!.second, .01f); assertEquals(355f, s.across!!.third, .01f)
        assertNull(io.github.karlagathon.signumpdf.ui.workspace.Guide162.of(o, emptyList(), null, null).up)
    }
    @Test fun inATableTheRowCatchesAndTheDateDecides() {
        val snap = io.github.karlagathon.signumpdf.ui.workspace.Snap144; val o = words("a", 300f, 207f); val date = words("d", 60f, 201.5f, "25.12.26", 50f); val other = words("e", 60f, 208f, "x", 50f, 60f)
        assertEquals("level with the date", 201.5f, snap.snap(o, listOf(date, other), 600f, 800f, 4f, true, listOf(185f, 200f, 215f).filter { it != 215f }).overlay.cy, .01f)
        assertEquals("an empty row: its middle", 200f, snap.snap(o, listOf(other), 600f, 800f, 4f, true, listOf(185f, 200f)).overlay.cy, .01f)
        // the beginning of one is never pulled to the middle of another
        assertTrue(snap.snap(words("a", 300f, 600f), listOf(words("m", 251f, 100f, w = 30f)), 900f, 800f, 4f, true).xs.isEmpty())
    }
    @Test fun theMagnifierReadsAddedText() {
        val t = io.github.karlagathon.signumpdf.ui.v159.LensTyped162; val o = words("a", 300f, 200f)
        val r = t.at(listOf(o), null, 340f, 201f)!!; assertEquals("Haus am Hafen", r.first); assertEquals("Hafen", r.first.substring(r.second, r.third)); assertEquals("Haus", t.at(listOf(o), null, 252f, 201f)!!.let { it.first.substring(it.second, it.third) })
        val two = words("b", 300f, 210f, "eins zwei\ndrei vier", h = 40f); assertEquals("drei", t.at(listOf(two), null, 256f, 215f)!!.let { it.first.substring(it.second, it.third) }); assertNull(t.at(emptyList(), null, 1f, 1f))
    }
    @Test fun theSpeedOfAFingerAlsoOnASlowPhone() {
        fun s(step: Long, by: Float, n: Int = 8) = io.github.karlagathon.signumpdf.ui.v159.Speed162().apply { for (k in 0 until n) add(k * step, 0f, k * by) }.now().second
        assertEquals(1000f, s(8, 8f), 1f); assertEquals("one picture every 60 ms", 1000f, s(60, 60f), 1f); assertEquals(0f, s(10, 0f), 0f); assertEquals("a single touch", 0f, s(10, 9f, 1), 0f)
        val stop = io.github.karlagathon.signumpdf.ui.v159.Speed162().apply { for (k in 0..5) add(k * 10L, 0f, k * 30f); for (k in 6..30) add(k * 10L, 0f, 150f) }; assertEquals("it has stopped", 0f, stop.now().second, 0f)
    }
}
