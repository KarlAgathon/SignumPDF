package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.read.ReaderScale
import io.github.karlagathon.signumpdf.ui.read.contentBounds151
import io.github.karlagathon.signumpdf.ui.read.readerPageWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Release151Test {
    private fun src(path: String) = listOf(File(path), File("app/$path")).first { it.exists() }.readText()

    @Test fun marginsAreCutOnlyAroundThePrint() {
        val w = 100; val h = 140
        val px = IntArray(w * h) { 0xFFFFFFFF.toInt() }
        for (y in 30 until 110) for (x in 20 until 80) px[y * w + x] = 0xFF202020.toInt()
        val b = contentBounds151(px, w, h)!!
        fun near(v: Float, lo: Float, hi: Float) = assertTrue("$v not in $lo..$hi", v >= lo && v <= hi)
        near(b[0], .17f, .2f); near(b[2], .8f, .83f)
        near(b[1], .19f, .22f); near(b[3], .78f, .8f)
        assertNull(contentBounds151(IntArray(w * h) { 0xFFFFFFFF.toInt() }, w, h))
    }

    @Test fun marginlessFillsTheWidth() {
        assertEquals(800f, readerPageWidth(800f, 400f, .71f, ReaderScale.MARGINLESS), .01f)
    }

    @Test fun landscapeStartsWithoutMargins() {
        val r = src("src/main/java/io/github/karlagathon/signumpdf/ui/read/ReaderScreen.kt")
        assertTrue(r.contains("val fallback = if (landscape) \"MARGINLESS\" else \"AUTO\""))
    }

    @Test fun readingFirstAndEditingTools() {
        val w = src("src/main/java/io/github/karlagathon/signumpdf/ui/workspace/WorkspaceScreen.kt")
        assertTrue(w.contains("mutableStateOf(scr.mode == WsMode.VIEW && scr.action == StartAction.NONE)"))
        val d = src("src/main/java/io/github/karlagathon/signumpdf/ui/workspace/Dock144.kt")
        assertTrue(d.contains("val moveOn = editing && movable144(st)"))
    }

    @Test fun smartReadBackAlwaysLeaves() {
        val r = src("src/main/java/io/github/karlagathon/signumpdf/ui/read/SmartReadScreen.kt")
        assertTrue(r.contains("internal fun leaveTo151("))
    }

    @Test fun columnZoomCentresTheTappedHalf() {
        assertEquals(.5f, io.github.karlagathon.signumpdf.ui.read.columnPan151(true, 2f), .001f)
        assertEquals(-.5f, io.github.karlagathon.signumpdf.ui.read.columnPan151(false, 2f), .001f)
    }

    @Test fun chapterIsTheLastEntryBeforeThePage() {
        val o = listOf(io.github.karlagathon.signumpdf.pdf.OutlineEntry("Intro", 0, 0), io.github.karlagathon.signumpdf.pdf.OutlineEntry("Files", 10, 0),
            io.github.karlagathon.signumpdf.pdf.OutlineEntry("Permissions", 14, 1))
        assertEquals("Intro", io.github.karlagathon.signumpdf.ui.read.chapterAt151(o, 5))
        assertEquals("Files", io.github.karlagathon.signumpdf.ui.read.chapterAt151(o, 12))
        assertEquals("Permissions", io.github.karlagathon.signumpdf.ui.read.chapterAt151(o, 20))
        assertNull(io.github.karlagathon.signumpdf.ui.read.chapterAt151(emptyList(), 3))
    }

    @Test fun versionIs151() {
        val g = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(g.contains("versionCode = 138")); assertTrue(g.contains("versionName = \"1.5.1\""))
    }
}
