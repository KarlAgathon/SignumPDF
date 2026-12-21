package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.scan.ScanKind
import io.github.karlagathon.signumpdf.ui.scan.WHEEL150
import io.github.karlagathon.signumpdf.ui.scan.wheelStep150
import io.github.karlagathon.signumpdf.ui.workspace.GoTo150
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Release150Test {
    private fun src(path: String) = listOf(File(path), File("app/$path")).first { it.exists() }.readText()

    @Test fun kindWheelWrapsBothWays() {
        assertEquals(ScanKind.CARD, wheelStep150(ScanKind.DOCUMENT, 1))
        assertEquals(WHEEL150.last(), wheelStep150(ScanKind.DOCUMENT, -1))
        assertEquals(ScanKind.DOCUMENT, wheelStep150(ScanKind.DOCUMENT, WHEEL150.size))
        assertEquals(ScanKind.PASSPORT, wheelStep150(ScanKind.DOCUMENT, 2))
        // the five "Nastavi skenirati" cards
        assertEquals(listOf(ScanKind.DOCUMENT, ScanKind.CARD, ScanKind.PASSPORT, ScanKind.WHITEBOARD, ScanKind.BOOK), WHEEL150.take(5))
    }

    @Test fun goToPageParsesAndSteps() {
        assertEquals(31, GoTo150.parse("31", 906))
        assertNull(GoTo150.parse("0", 906)); assertNull(GoTo150.parse("907", 906)); assertNull(GoTo150.parse("", 906))
        assertEquals(1, GoTo150.step(5, -10, 906)); assertEquals(906, GoTo150.step(900, 10, 906)); assertEquals(32, GoTo150.step(31, 1, 906))
        assertEquals(1, GoTo150.step(1, 1, 1))
    }

    @Test fun singleShotIsTheDefault() {
        val prefs = src("src/main/java/io/github/karlagathon/signumpdf/data/Prefs.kt")
        assertTrue(prefs.contains("getBoolean(\"scan_continuous150\", false)"))
        val scan = src("src/main/java/io/github/karlagathon/signumpdf/ui/scan/ScanScreen.kt")
        assertTrue(scan.contains("continuous = io.github.karlagathon.signumpdf.data.Prefs.scanContinuous150"))
    }

    @Test fun versionIs150() {
        val g = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(g.contains("versionCode = 137")); assertTrue(g.contains("versionName = \"1.5.0\""))
    }
}
