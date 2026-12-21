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
        assertTrue(b[0] in .17f...2f); assertTrue(b[2] in .8f...83f)
        assertTrue(b[1] in .19f...22f); assertTrue(b[3] in .78f...8f)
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

    @Test fun versionIs151() {
        val g = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(g.contains("versionCode = 138")); assertTrue(g.contains("versionName = \"1.5.1\""))
    }
}
