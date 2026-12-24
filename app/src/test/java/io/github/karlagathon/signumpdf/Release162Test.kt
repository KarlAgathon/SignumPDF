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
        assertFalse("reading along a line", LensMove162.slides(1500f, 120f)); assertFalse("slowly down", LensMove162.slides(10f, 240f)); assertFalse("diagonal", LensMove162.slides(800f, 900f))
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
}
