package io.github.karlagathon.signumpdf

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import io.github.karlagathon.signumpdf.pdf.TextLayout145
import io.github.karlagathon.signumpdf.ui.components.DragOrder149
import io.github.karlagathon.signumpdf.ui.scan.Scope149
import io.github.karlagathon.signumpdf.ui.scan.SignSpec149
import io.github.karlagathon.signumpdf.ui.workspace.Loop149
import io.github.karlagathon.signumpdf.ui.workspace.SelectAll147
import io.github.karlagathon.signumpdf.ui.workspace.collapsed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Release149Test {
    @Test fun alignmentLinesUpEveryLine() {
        // owner's text: "TWST / NE TEST / RAZNII" typed with spaces at the line starts
        assertEquals("TWST\nNE TEST\nRAZNII", TextLayout145.trimLines("TWST\n  NE TEST\n      RAZNII  "))
        assertEquals("a b\n\nc", TextLayout145.trimLines(" a b \n \n\tc"))
    }

    @Test fun selectAllAndCollapse() {
        val v = TextFieldValue("13.12.26", TextRange(3))
        assertEquals(TextRange(0, 8), SelectAll147.all(v).selection)
        assertEquals(TextRange(8), collapsed(SelectAll147.all(v)).selection)
        assertEquals(v, collapsed(v))
    }

    @Test fun dragOrderMovesRows() {
        assertEquals(2, DragOrder149.target(0, 130f, 64f, 5))
        assertEquals(0, DragOrder149.target(3, -500f, 64f, 5))
        assertEquals(listOf("b", "c", "a", "d"), DragOrder149.move(listOf("a", "b", "c", "d"), 0, 2))
        assertEquals(listOf("a", "b"), DragOrder149.move(listOf("a", "b"), 0, 5))
    }

    @Test fun scopeChoosesPages() {
        assertEquals(setOf(2), Scope149.targets(Scope149.THIS, 2, setOf(0, 1), 5))
        assertEquals(setOf(0, 1, 2, 3, 4), Scope149.targets(Scope149.ALL, 2, emptySet(), 5))
        assertEquals(setOf(0, 4), Scope149.targets(Scope149.PICKED, 2, setOf(0, 4, 9), 5))
        assertEquals(setOf(2), Scope149.targets(Scope149.PICKED, 2, emptySet(), 5))
    }

    @Test fun loopRowShowsFirstItemFirst() {
        val n = 7
        assertEquals(0, Loop149.item(Loop149.start(n), n))
        assertEquals(n - 1, Loop149.item(Loop149.start(n) - 1, n))
    }

    @Test fun signatureSpecRoundTrip() {
        val s = SignSpec149("abc", .5f, .75f, .3f)
        assertEquals(s, SignSpec149.parse(s.encode()))
        assertNull(SignSpec149.parse("broken"))
        assertTrue(SignSpec149.parse("x|2|-1|0")!!.let { it.x == 1f && it.y == 0f && it.w >= .03f })
    }

    @Test fun versionIs149() {
        val g = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(g.contains("versionCode = 136")); assertTrue(g.contains("versionName = \"1.4.9\""))
    }
}
