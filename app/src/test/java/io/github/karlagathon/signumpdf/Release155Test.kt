package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.home.HomeNames155
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Release155Test {
    @Test fun namesOnTheStartScreen() {
        assertEquals("BLANKO V…", HomeNames155.short("BLANKO VIKING.pdf"))
        assertEquals("BLANKO…", HomeNames155.short("BLANKO   Y.PDF"))
        assertEquals("Racun", HomeNames155.short("Racun.pdf"))
        assertEquals("12345678", HomeNames155.short("12345678.pdf"))
        assertEquals("ASTRAL BEATMUNG", HomeNames155.bare("ASTRAL BEATMUNG .pdf"))
        assertEquals(".pdf", HomeNames155.bare(".pdf"))
        val emoji = "\uD83D\uDE00"
        assertEquals(emoji.repeat(8) + "…", HomeNames155.short(emoji.repeat(9) + ".pdf"))
    }

    @Test fun version() {
        val g = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(g.contains("versionCode = 142")); assertTrue(g.contains("versionName = \"1.5.5\""))
    }
}
