package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.pdf.AnnotHit
import io.github.karlagathon.signumpdf.pdf.CharBox
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PdfDate153
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.Turn153
import io.github.karlagathon.signumpdf.scan.OpenCvScanner.Quality
import io.github.karlagathon.signumpdf.scan.ScanWhy153
import io.github.karlagathon.signumpdf.ui.workspace.NoteKind153
import io.github.karlagathon.signumpdf.ui.workspace.Notes153
import io.github.karlagathon.signumpdf.ui.workspace.Step153
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.TimeZone

class Release153Test {
    private fun src(path: String) = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }
        .let { File(it, "io/github/karlagathon/signumpdf/$path").readText() }

    // ---- the real reason after a scan
    @Test fun theReasonIsTheRealOne() {
        assertNull(ScanWhy153.of(true, Quality.READY, false, false))
        assertEquals(ScanWhy153.NO_EDGES, ScanWhy153.of(false, Quality.NO_BOUNDARY, false, true))
        assertEquals(ScanWhy153.DARK, ScanWhy153.of(true, Quality.DARK, true, true))
        assertEquals(ScanWhy153.BLURRED, ScanWhy153.of(true, Quality.READY, true, false))
        assertEquals(ScanWhy153.CHECK_EDGES, ScanWhy153.of(true, Quality.READY, false, true))
        // edges known although the photo check alone saw none: nothing to complain about
        assertNull(ScanWhy153.of(true, Quality.NO_BOUNDARY, false, false))
    }

    @Test fun oneReasonPerPage() {
        var s = ScanWhy153.put(emptySet(), "/a/1.jpg", ScanWhy153.DARK)
        s = ScanWhy153.put(s, "/a/2.jpg", ScanWhy153.BLURRED)
        s = ScanWhy153.put(s, "/a/1.jpg", ScanWhy153.NO_EDGES)
        assertEquals(2, s.size); assertEquals(ScanWhy153.NO_EDGES, ScanWhy153.find(s, "/a/1.jpg"))
        s = ScanWhy153.put(s, "/a/1.jpg", null)
        assertNull(ScanWhy153.find(s, "/a/1.jpg")); assertEquals(ScanWhy153.BLURRED, ScanWhy153.find(s, "/a/2.jpg"))
    }

    /** the owner's rule: the ID card and passport way must stay as it was */
    @Test fun idCardsKeepTheirOwnWay() {
        val t = src("ui/scan/ScanScreen.kt")
        assertTrue(t.contains("val straight = manual && !kind.idDocument"))
        assertTrue(t.contains("if (manual && !straight && (cropChoice.corners == null || cropChoice.uncertain))"))
    }

    // ---- notes
    @Test fun notesAreListedFromTopToBottomWithNothingMissing() {
        val chars = "Alat radi".mapIndexed { i, c -> CharBox(c.toString(), RectF2(10f + i * 6, 100f, 16f + i * 6, 112f), 0, false) }
        val mark = AnnotHit(0, RectF2(10f, 100f, 34f, 112f), "Highlight", "", listOf(RectF2(10f, 100f, 34f, 112f)))
        val note = AnnotHit(1, RectF2(10f, 20f, 30f, 40f), "Text", "Provjeriti", date = 5L)
        val own = listOf(Overlay("t", OverlayKind.TEXT, 1, 50f, 50f, 40f, 12f, text = "EDIN"), Overlay("i", OverlayKind.INK, 0, 50f, 300f, 40f, 12f),
            Overlay("w", OverlayKind.WHITEOUT, 0, 50f, 300f, 40f, 12f))
        val all = Notes153.list(listOf(0 to mark, 0 to note), own, mapOf(0 to chars))
        assertEquals(listOf(NoteKind153.COMMENT, NoteKind153.MARK, NoteKind153.DRAWING, NoteKind153.TEXT), all.map { it.kind })
        assertEquals("“Alat”", all[1].text); assertEquals(5L, all[0].date)
        val out = Notes153.export(all, { "str. $it" }, { it.name })
        assertEquals(4, out.lines().size); assertTrue(out.contains("str. 2 · TEXT · EDIN")); assertTrue(out.contains("str. 1 · DRAWING"))
    }

    @Test fun markedWordsKeepTheirSpaces() {
        fun c(t: String, x: Float, y: Float, run: Int, sp: Boolean = false) = CharBox(t, RectF2(x, y, x + 5, y + 10), run, sp)
        val chars = listOf(c("a", 0f, 0f, 0), c("b", 10f, 0f, 0, true), c("c", 0f, 20f, 1), c("d", 50f, 20f, 1))
        assertEquals("a b c", Notes153.wordsUnder(chars, listOf(RectF2(0f, 0f, 20f, 10f), RectF2(0f, 20f, 20f, 30f))))
    }

    @Test fun pdfDates() {
        val gmt = TimeZone.getTimeZone("GMT")
        fun at(h: Int) = Calendar.getInstance(gmt).apply { clear(); set(2026, 11, 22, h, 12, 0) }.timeInMillis
        assertEquals(at(8), PdfDate153.parse("D:20261222081200Z")); assertEquals(at(7), PdfDate153.parse("D:20261222081200+01'00'"))
        assertEquals(at(8), PdfDate153.parse("20261222081200", gmt)); assertNull(PdfDate153.parse("yesterday")); assertNull(PdfDate153.parse(null)); assertNull(PdfDate153.parse("D:20261340"))
        val now = Calendar.getInstance(TimeZone.getTimeZone("GMT-03:30")).apply { set(Calendar.MILLISECOND, 0) }
        assertEquals(now.timeInMillis, PdfDate153.parse(PdfDate153.now(now)))
    }

    // ---- editing steps
    @Test fun aTurnedPictureKeepsItsMiddleAndStaysOnThePage() {
        fun at(m: FloatArray, x: Float, y: Float) = m[0] * x + m[2] * y + m[4] to m[1] * x + m[3] * y + m[5]
        val m = Turn153.matrix(floatArrayOf(100f, 100f, 300f, 200f), 595f, 842f)
        // clockwise: the top left corner goes to the top right
        val (x, y) = at(m, 100f, 200f); assertEquals(250f, x, .01f); assertEquals(250f, y, .01f)
        val (cx, cy) = at(m, 200f, 150f); assertEquals(200f, cx, .01f); assertEquals(150f, cy, .01f)
        val wide = Turn153.matrix(floatArrayOf(0f, 0f, 1000f, 200f), 1000f, 500f)
        assertEquals(.5f, wide[2], .001f)
    }

    @Test fun sizeAndMove() {
        val o = Overlay("a", OverlayKind.TEXT, 0, 50f, 60f, 40f, 20f, fontSize = 12f)
        val big = Step153.scale(o, 1.5f); assertEquals(60f, big.w, .01f); assertEquals(18f, big.fontSize, .01f); assertEquals(50f, big.cx, 0f)
        assertEquals(o, Step153.scale(o.copy(), .1f)); assertEquals(90f, Step153.turn(o).rotation, 0f); assertEquals(0f, Step153.turn(o.copy(rotation = 270f)).rotation, 0f)
        val r = RectF2(10f, 10f, 50f, 50f)
        assertEquals(RectF2(5f, 5f, 55f, 55f), Step153.scale(r, 1.25f, 595f, 842f)); assertEquals(r, Step153.scale(r, 20f, 595f, 842f))
        assertEquals(RectF2(-20f, 10f, 20f, 50f), Step153.move(r, -500f, 0f, 595f, 842f))
    }

    // ---- what is gone
    @Test fun thePagesScreenIsGone() {
        assertFalse(src("ui/scan/ScanScreen.kt").contains("pagesSheet"))
        assertFalse(src("ui/workspace/Bar144.kt").contains("canEdit"))
    }

    @Test fun version() {
        val g = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(g.contains("versionCode = 140")); assertTrue(g.contains("versionName = \"1.5.3\""))
    }
}
