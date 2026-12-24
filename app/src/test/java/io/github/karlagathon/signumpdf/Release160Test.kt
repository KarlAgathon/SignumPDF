package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.io.SaveHere160
import io.github.karlagathon.signumpdf.scan.ScanWhy153
import io.github.karlagathon.signumpdf.ui.scan.AFTER160
import io.github.karlagathon.signumpdf.ui.scan.Fit160
import io.github.karlagathon.signumpdf.ui.scan.ScanKind
import io.github.karlagathon.signumpdf.ui.scan.afterDefault160
import io.github.karlagathon.signumpdf.ui.scan.afterKey160
import io.github.karlagathon.signumpdf.ui.scan.helps160
import io.github.karlagathon.signumpdf.ui.scan.numbered160
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.6.0: the pure parts of the scan tools, of saving and of the picture after a shot */
class Release160Test {
    @Test fun aRowThatFitsUsesTheRoom() {
        val w = Fit160.widths(listOf(40f, 60f, 70f), 360f)
        assertTrue(w.sum() <= 360.5f); assertTrue(w.all { it >= Fit160.LEAST })
    }

    @Test fun aLongRowShowsHalfOfTheNextOne() {
        for (room in listOf(300f, 340f, 360f, 392f, 412f, 480f)) {
            val w = Fit160.widths(List(9) { 58f + it }, room); var x = 0f; var cut = false
            for (v in w) { if (x < room && x + v > room) cut = (room - x) / v in 0.4f..0.6f; x += v }
            assertTrue("$room: $w", cut); assertTrue(w.zip(List(9) { 58f + it }).all { (a, b) -> a >= b })
        }
    }

    @Test fun backLeadsToTheToolItCameFrom() { assertEquals("filter", Fit160.parent("adjust")); assertEquals("format", Fit160.parent("margin")); assertEquals("pages", Fit160.parent("remove")); assertNull(Fit160.parent("filter")) }

    @Test fun whatHelpsLightsUp() { assertEquals(emptySet<String>(), helps160(null)); assertEquals(setOf("crop", "retake"), helps160(ScanWhy153.NO_EDGES)) }

    @Test fun nothingIsWrittenOver() {
        assertEquals("Letter.pdf", SaveHere160.free("Letter.pdf") { false })
        val there = setOf("Letter.pdf", "Letter (2).pdf"); assertEquals("Letter (3).pdf", SaveHere160.free("Letter.pdf") { it in there })
        assertEquals("Letter (2)", SaveHere160.free("Letter") { it == "Letter" })
    }

    @Test fun theExactPlace() {
        assertEquals(listOf("Documents", "Signum"), SaveHere160.folders("/storage/emulated/0/Documents/Signum/a.pdf"))
        assertEquals(listOf("1A2B-3C4D", "Papers"), SaveHere160.folders("/storage/1A2B-3C4D/Papers/a.pdf"))
    }

    @Test fun pagesAsPicturesGetNumbers() { assertEquals("Scan-2.jpg", numbered160("Scan.jpg", 1, 3)); assertEquals("Scan.jpg", numbered160("Scan.jpg", 0, 1)) }

    @Test fun everyKindBeginsWithItsOwnLook() {
        val look = { k: ScanKind -> io.github.karlagathon.signumpdf.data.Prefs.startLook160(k.name) }
        for (k in listOf(ScanKind.CARD, ScanKind.PASSPORT)) assertEquals("AUTO", look(k)); assertEquals("DOCUMENT_BW", look(ScanKind.BOOK))
        for (k in listOf(ScanKind.DOCUMENT, ScanKind.BUSINESS, ScanKind.WHITEBOARD)) assertEquals("WHITEBOARD", look(k))
        for (k in ScanKind.entries) assertTrue(look(k), io.github.karlagathon.signumpdf.scan.ScanFilter.entries.any { it.name == look(k) })
    }

    @Test fun onlyTheCarefulWayWaitsByItself() {
        assertEquals(-1, afterDefault160(afterKey160(ScanKind.CARD, true))); assertEquals(-1, afterDefault160(afterKey160(ScanKind.PASSPORT, true)))
        for (k in ScanKind.entries) assertEquals(k.name, 0, afterDefault160(afterKey160(k, false)))
        assertEquals("Off is always there", 0, AFTER160.first())
    }

    @Test fun theCardOfTheMagnifierNeverCoversTheFinger() {
        val lens = io.github.karlagathon.signumpdf.ui.v159.LensMath159
        for (area in listOf(700f, 1100f, 2100f)) for (y in listOf(0f, .1f, .3f, .5f, .7f, 1f).map { it * area }) {
            val high = lens.most(y, area, 100f, area * .5f); val top = lens.top(y, high, area, 100f)
            assertTrue("$area $y: $top + $high", top + high <= y - 99f || top >= y + 99f || high <= 1f)
        }
    }

    @Test fun version() {
        val g = listOf(java.io.File("build.gradle.kts"), java.io.File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(g.contains("versionCode = 147")); assertTrue(g.contains("versionName = \"1.6.0\""))
    }
}
