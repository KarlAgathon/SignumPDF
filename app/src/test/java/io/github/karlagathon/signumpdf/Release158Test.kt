package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.CarefulCard158
import io.github.karlagathon.signumpdf.scan.CarefulCard158.Wait
import io.github.karlagathon.signumpdf.ui.home.FKind
import io.github.karlagathon.signumpdf.ui.home.FSort
import io.github.karlagathon.signumpdf.ui.home.FSource
import io.github.karlagathon.signumpdf.ui.home.FSpecial
import io.github.karlagathon.signumpdf.ui.home.FilesFilter
import io.github.karlagathon.signumpdf.ui.home.kind158
import io.github.karlagathon.signumpdf.ui.home.sorted158
import io.github.karlagathon.signumpdf.ui.home.source158
import io.github.karlagathon.signumpdf.ui.home.special158
import io.github.karlagathon.signumpdf.ui.scan.KINDS158
import io.github.karlagathon.signumpdf.ui.scan.START158
import io.github.karlagathon.signumpdf.ui.scan.ScanKind
import io.github.karlagathon.signumpdf.ui.scan.kindAt158
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Release158Test {
    private fun src(path: String) = listOf(File(path), File("app/$path")).first { it.exists() }.readText()
    private fun main(path: String) = src("src/main/java/io/github/karlagathon/signumpdf/$path")

    @Test fun everyKindOnceAndEndless() {
        assertEquals(ScanKind.entries.toSet(), KINDS158.toSet())
        for (first in ScanKind.entries) {
            assertEquals(first, kindAt158(START158, first))
            assertEquals(kindAt158(START158, first), kindAt158(START158 - KINDS158.size, first)); assertEquals(first, kindAt158(START158 + KINDS158.size * 7, first))
            assertEquals(ScanKind.entries.toSet(), (0 until KINDS158.size).map { kindAt158(START158 - 3 + it, first) }.toSet())
        }
    }

    @Test fun carefulNeverWaitsForever() {
        // sharp and focused: at once
        assertEquals(Wait.TAKE, CarefulCard158.next(300, focused = true, sharp = true, seen = true, moved = .01f))
        assertEquals(Wait.AGAIN, CarefulCard158.next(300, focused = false, sharp = true, seen = true, moved = .01f))
        assertEquals(Wait.AGAIN, CarefulCard158.next(900, focused = true, sharp = false, seen = true, moved = .01f))
        // whatever happens, after the longest wait there is a decision
        for (f in listOf(true, false)) for (s in listOf(true, false)) for (v in listOf(true, false)) assertTrue(CarefulCard158.next(CarefulCard158.LONGEST, f, s, v, 0f) != Wait.AGAIN)
        // the card was moved or taken away: no picture
        assertEquals(Wait.STOP, CarefulCard158.next(300, true, true, true, .09f)); assertEquals(Wait.STOP, CarefulCard158.next(700, true, true, false, 0f))
        assertTrue(CarefulCard158.LONGEST <= 1_200)
    }

    @Test fun theBackWaitsForTheTurn() {
        assertFalse(CarefulCard158.backMayCome(900, true)); assertTrue(CarefulCard158.backMayCome(1_600, true))
        assertFalse(CarefulCard158.backMayCome(1_600, false)); assertTrue(CarefulCard158.backMayCome(4_000, false))
    }

    @Test fun theSharperPictureStays() {
        assertTrue(CarefulCard158.better(60.0, 300.0, true)); assertFalse(CarefulCard158.better(300.0, 60.0, true)); assertFalse(CarefulCard158.better(60.0, 62.0, true))
        // another side of the card is never taken for the same one
        assertFalse(CarefulCard158.better(60.0, 900.0, false))
    }

    /** "Brzo" is the 1.5.7 way: the old rules stand unchanged, everything new only runs in the careful way */
    @Test fun fastIsTheOldWay() {
        val c = main("ui/scan/CameraScan.kt")
        for (old in listOf("SteadyGate(.022f, 550L, 3)", "SteadyGate(.022f, 650L, 4)", "now - steadySince >= 450L", "private const val BURST = 1", "needFrames = if (Prefs.carefulCard158) 4 else 2",
            "val careful = careful158 && !manual && shotKind.idDocument", "DIGITAL_CARD_ZOOM && !careful158 &&", "(!careful158 || io.github.karlagathon.signumpdf.scan.CarefulCard158.backMayCome")) assertTrue(old, c.contains(old))
        assertTrue(main("data/Prefs.kt").contains("getBoolean(\"card_careful158\", false)"))
        // the way the card is chosen never touches resolution or processing
        assertFalse(main("ui/scan/ScanScreen.kt").contains("carefulCard158"))
    }

    @Test fun nothingLostInTheSortBar() {
        val f = FilesFilter()
        assertTrue(f.sorted158(FSort.NEWEST).reversed); assertEquals(FSort.NAME, f.sorted158(FSort.NAME).sort); assertFalse(f.sorted158(FSort.NEWEST).sorted158(FSort.NAME).reversed)
        assertEquals(setOf(FSource.WHATSAPP, FSource.VIBER), f.source158(FSource.WHATSAPP).source158(FSource.VIBER).sources); assertTrue(f.source158(FSource.VIBER).source158(null).sources.isEmpty())
        val s = f.special158(FSpecial.SIGNED); assertEquals(setOf(FSpecial.SIGNED), s.special); assertTrue(s.kind158(FKind.WORD).special.isEmpty()); assertEquals(s, s.kind158(FKind.PDF))
        val bar = main("ui/home/SortBar158.kt")
        for (x in listOf("FSource.entries.map", "FSpecial.entries.map", "FKind.entries.filter", "listOf(-1, 0, 7, 30)")) assertTrue(x, bar.contains(x))
    }

    @Test fun version() {
        val g = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(g.contains("versionCode = 145")); assertTrue(g.contains("versionName = \"1.5.8\""))
    }
}
