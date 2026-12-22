package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.workspace.GoTo150
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Release150Test {
    private fun src(path: String) = listOf(File(path), File("app/$path")).first { it.exists() }.readText()

    @Test fun goToPageParsesAndSteps() {
        assertEquals(31, GoTo150.parse("31", 906))
        assertNull(GoTo150.parse("0", 906)); assertNull(GoTo150.parse("907", 906)); assertNull(GoTo150.parse("", 906))
        assertEquals(1, GoTo150.step(5, -10, 906)); assertEquals(906, GoTo150.step(900, 10, 906)); assertEquals(32, GoTo150.step(31, 1, 906))
        assertEquals(1, GoTo150.step(1, 1, 1))
    }

    @Test fun versionIs150() {
        val g = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(Regex("versionCode = (\\d+)").find(g)!!.groupValues[1].toInt() >= 137)
    }
}
