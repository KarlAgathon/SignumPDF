package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.components.Place180
import io.github.karlagathon.signumpdf.ui.read.Marks180
import io.github.karlagathon.signumpdf.ui.read.Near180
import io.github.karlagathon.signumpdf.ui.workspace.Paper180
import io.github.karlagathon.signumpdf.ui.workspace.Size180
import io.github.karlagathon.signumpdf.ui.workspace.Where180
import io.github.karlagathon.signumpdf.update.Attempt180
import io.github.karlagathon.signumpdf.update.Step180
import io.github.karlagathon.signumpdf.update.UpdateLog180
import io.github.karlagathon.signumpdf.update.Why180
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 1.8.0: the rules behind the one menu, the icons, the bookmarks and the update log */
@RunWith(RobolectricTestRunner::class)
class Menus180Test {
    private val none = Float.NaN

    @Test fun thePageStepsAsideAndTheMenuStays() {
        assertEquals("nothing covered", 0, Place180.aside(1000, 700, 300, 100, 160))
        assertEquals("the page goes up", 160, Place180.aside(1000, 700, 300, 800, 860))
        assertEquals("the page goes down", -200, Place180.aside(1000, 0, 300, 100, 160))
        for (y in 0..700 step 50) for (f in 0..940 step 20) { val by = Place180.aside(1000, y, 300, f, f + 60); val a = f - by; assertTrue("$y $f $by", a + 60 <= y || a >= y + 300) }
    }

    @Test fun aMenuNeverTakesMoreThanHalf() {
        assertEquals("a large phone: three rows", 46 + 87 * 3 + 14, Place180.most(1900, 87, 46, 14))
        assertEquals("a small phone: half", 270, Place180.most(540, 87, 46, 14))
        assertEquals("with the keyboard: one row is always there", 147, Place180.most(200, 87, 46, 14))
    }

    @Test fun aMenuOpensOnTheOtherSideOfTheWork() {
        assertEquals("nothing touched: at the bottom", 700, Place180.y(1000, 300, none, null, null))
        assertEquals("work above: at the bottom", 700, Place180.y(1000, 300, none, 100, 160))
        assertEquals("work below: at the top", 0, Place180.y(1000, 300, none, 800, 860))
        assertEquals("the own place is kept", 350, Place180.y(1000, 300, .5f, null, null))
        assertEquals("1.8.5: also on the work, it never jumps back", 700, Place180.y(1000, 300, 1f, 800, 860))
        for (h in 100..1400 step 100) for (s in listOf(none, 0f, .3f, 1f)) assertTrue(Place180.y(1000, h, s, 400, 500) in 0..1000)
    }

    @Test fun smallGroupsShareARow() {
        assertEquals(listOf(listOf(0), listOf(1)), Place180.rows(listOf(6, 6), 4))
        assertEquals(listOf(listOf(0, 1)), Place180.rows(listOf(1, 1), 4))
        assertEquals("an empty group disappears", listOf(listOf(1)), Place180.rows(listOf(0, 3), 4))
        assertTrue(Place180.rows(listOf(0, 0), 4).isEmpty())
        assertEquals("lying: two strips of the same length", listOf(listOf(0, 1), listOf(2)), Place180.strips(listOf(4, 6, 7), 7))
        assertEquals(listOf(listOf(0), listOf(1)), Place180.strips(listOf(6, 6), 6)); assertEquals(listOf(listOf(0, 2)), Place180.strips(listOf(2, 0, 3), 7)); assertTrue(Place180.strips(listOf(0), 7).isEmpty())
    }

    @Test fun theOwnOrderSurvivesNewIcons() {
        val all = listOf("a", "b", "c", "d")
        assertEquals(all, Place180.arrange(all, null) { it })
        assertEquals(listOf("c", "a", "d"), Place180.arrange(all, listOf("c" to true, "b" to false, "a" to true, "old" to true)) { it })
    }

    @Test fun theIconsFitIntoEveryScreen() {
        for (n in 4..5) for (room in 230..900 step 10) { val (icon, gap) = Size180.fit(n, room.toFloat()); if (room >= 215) assertTrue("$n in $room", Size180.high(n, icon to gap) <= room); assertTrue(icon >= 34) }
    }

    @Test fun nothingStandsTwice() {
        val all = Where180.ADD + Where180.SIGN + Where180.SAVE + Where180.FIND + Where180.READ
        assertEquals(all.size, all.toSet().size); assertTrue("highlight" !in all)
        assertEquals("insert", Where180.back("date")); assertEquals("doc", Where180.back("save")); assertEquals("save", Where180.back("format")); assertEquals("format", Where180.back("fmt_jpg")); assertNull(Where180.back("doc"))
    }

    @Test fun bookmarks() {
        assertEquals(listOf(1, 4), Marks180.toggle(listOf(4), 1)); assertEquals(listOf(4), Marks180.toggle(listOf(1, 4), 1))
        assertEquals(listOf(2, 7), Marks180.read("7,2,x,-1,7")); assertTrue(Marks180.read(null).isEmpty())
    }

    @Test fun theMarkersStandBesideTheWords() {
        assertEquals("below", 220, Near180.y(150f, 200f, 60, 1000, 20f)); assertEquals("above when there is no room below", 830, Near180.y(900f, 960f, 60, 1000, 20f))
        for (t in 0..950 step 25) assertTrue(Near180.y(t.toFloat(), t + 50f, 60, 1000, 20f) in 0..940)
    }

    @Test fun theMarksKeepOffTheIconsAndTheEdges() {
        assertEquals("beside the icons", 150, Near180.x(100f, 700, 150, 1060)); assertEquals("at the right edge", 360, Near180.x(1040f, 700, 150, 1060)); assertEquals(200, Near180.x(550f, 700, 150, 1060))
        for (t in -400..1400 step 20) assertTrue("never cut", Near180.y(t.toFloat(), t + 50f, 100, 1000, 20f) in 0..900)
        assertTrue(Near180.seen(10f, 60f, 1000)); assertTrue(!Near180.seen(-90f, -10f, 1000)); assertTrue(!Near180.seen(1001f, 1060f, 1000))
    }

    @Test fun theJoystickKeepsOffTheChosenThing() {
        fun y(home: Float, t: Float, b: Float, beside: Boolean = true) = io.github.karlagathon.signumpdf.ui.workspace.Pad180.y(2000f, 600f, home, 1300f, t, b, beside)
        assertEquals("far away it stays", 0f, y(0f, 300f, 500f)); assertEquals("beside it stays", 0f, y(0f, 1700f, 1900f, false)); assertEquals("above it", -300f, y(0f, 1700f, 1900f)); assertEquals("below it", -500f, y(-1000f, 500f, 900f))
        for (t in 0..1900 step 50) for (h in listOf(0f, -400f, -1300f)) assertTrue(y(h, t.toFloat(), t + 150f) in -1300f..0f)
    }

    @Test fun theSearchForgivesMarksAndFindsEveryWord() {
        val f = io.github.karlagathon.signumpdf.ui.home.Find180
        assertTrue(f.hit("Pretvori · Čitaj đački", "citaj dacki")); assertTrue(f.hit("Antrag_Straße 2026.pdf", "strasse 2026")); assertTrue(f.hit("Convert", "CONV")); assertTrue(!f.hit("Convert", "convert word")); assertTrue(!f.hit("x", " "))
        assertEquals(listOf(0, 1, 2, 3), listOf("Convert", "PDF convert", "Reconvert", "Merge").map { f.rank(it, "convert") })
    }

    @Test fun theColourOfThePaper() {
        val w = 40; val h = 20; val paper = 0xFFF4F1E6.toInt()
        val px = IntArray(w * h) { i -> val x = i % w; val y = i / w; if (x in 6..33 && y in 6..13) 0xFF000000.toInt() else if (x == 0 && y < 6) 0xFF222222.toInt() else paper }
        val c = Paper180.of(px, w, h, 4)!!; for (s in listOf(16, 8, 0)) assertTrue(kotlin.math.abs((c shr s and 255) - (paper shr s and 255)) <= 2)
    }

    @Test fun theUpdateLogKeepsTheLastTenAndTheReason() {
        val l = (1..14).map { Attempt180(it.toLong(), "1.7.8", "1.8.0", 175, Step180.DOWNLOAD, Why180.INTERNET, "x$it", wifi = it % 2 == 0, fileOk = null) }
        val back = UpdateLog180.read(UpdateLog180.write(l)); assertEquals(l.takeLast(10), back); assertTrue(UpdateLog180.read("broken").isEmpty())
        assertEquals(Why180.SPACE, UpdateLog180.whyLoad("IOException", "write failed: ENOSPC", false, true)); assertEquals(Why180.SERVER, UpdateLog180.whyLoad("IOException", "HTTP 503", false, true))
        assertEquals(Why180.INTERNET, UpdateLog180.whyLoad("SocketTimeoutException", null, false, true)); assertEquals(Why180.INTERNET, UpdateLog180.whyLoad("IOException", null, false, false)); assertEquals(Why180.FILE, UpdateLog180.whyLoad("SecurityException", "x", true, true))
        assertEquals(Why180.CANCELLED, UpdateLog180.whyInstall(3)); assertEquals(Why180.CONFLICT, UpdateLog180.whyInstall(5)); assertEquals(Why180.OTHER, UpdateLog180.whyInstall(1))
    }

    @Test fun onlyRealPaymentPagesAreTaken() {
        val s = io.github.karlagathon.signumpdf.ui.home.Support180
        fun j(a: String, b: String, c: String) = "{\"support\":{\"3\":\"$a\",\"5\":\"$b\",\"10\":\"$c\"}}"
        val ok = "https://buy.stripe.com/abcDEF123"; assertEquals(mapOf(3 to ok, 5 to ok, 10 to ok), s.read(j(ok, ok, ok)))
        for (bad in listOf("", "http://buy.stripe.com/abcDEF123", "https://buy.stripe.com.evil.org/abcDEF", "https://example.org/abcDEF123", "https://buy.stripe.com/abc?x=https://a.b")) assertTrue(bad, s.read(j(ok, bad, ok)).isEmpty())
        assertTrue(s.read("").isEmpty()); assertTrue(s.read("{}").isEmpty())
        val q = s.squares(ok); assertTrue(q.size >= 21 && q.all { it.size == q.size } && q[0][0] && q[0][6] && !q[1][1])
    }
}
