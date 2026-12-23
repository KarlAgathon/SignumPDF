package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.pdf.CharBox
import io.github.karlagathon.signumpdf.pdf.Compare159
import io.github.karlagathon.signumpdf.pdf.PageScan
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.Touch159
import io.github.karlagathon.signumpdf.pdf.Touch159.Kind
import io.github.karlagathon.signumpdf.scan.PageGap159
import io.github.karlagathon.signumpdf.scan.Qr159
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.5.9: what can be touched, codes, missing pages, two versions — all with made-up data */
class Release159Test {
    private fun f(vararg l: String) = Touch159.find(l.toList()).map { it.kind to it.use }

    @Test fun telephoneNumbers() {
        assertEquals(listOf(Kind.PHONE to "04321000000"), f("Telefon 04321 000 000"))
        assertEquals(listOf(Kind.PHONE to "+4943211234567"), f("Mobil: +49 (0) 4321 1234567"))
        assertEquals(listOf(Kind.PHONE to "+38733123456"), f("Ruf uns an +387 33 123 456."))
        assertEquals(listOf(Kind.PHONE to "0432112345"), f("Tel.: 04321/12345, Fax folgt"))
        // an invoice number, a price and a customer number are no telephone numbers
        for (t in listOf("Rechnung 0001234567", "Betrag 1.234.567,89 EUR", "Kunde 4711 0815", "Zählerstand 012345678", "2.140 kWh", "0,75 kg", "§ 0815")) assertEquals(t, emptyList<Any>(), f(t))
    }

    @Test fun datesThatExist() {
        assertEquals(listOf(Kind.DATE to "2027-01-15"), f("bis zum 15.01.2027."))
        assertEquals(listOf(Kind.DATE to "2027-01-05"), f("fällig am 5. Januar 2027"))
        assertEquals(listOf(Kind.DATE to "2026-12-23"), f("Sarajevo, 23. decembra 2026"))
        assertEquals(listOf(Kind.DATE to "2028-02-29"), f("29.2.2028"))
        assertEquals(listOf(Kind.DATE to "2026-10-03"), f("Datum: 2026-10-03"))
        assertEquals(emptyList<Any>(), f("31.02.2027")); assertEquals(emptyList<Any>(), f("Version 1.5.9")); assertEquals(emptyList<Any>(), f("99.99.2027"))
        assertEquals(listOf("2027-03-04"), Touch159.find(listOf("Due 03/04/2027"), monthFirst = true).map { it.use })
        assertEquals(listOf("2027-04-03"), Touch159.find(listOf("Due 03/04/2027")).map { it.use })
        assertEquals(listOf("2027-04-13"), Touch159.find(listOf("Due 04/13/2027")).map { it.use })
    }

    @Test fun onlyRealAccountNumbers() {
        // the example numbers of the standard
        assertEquals(listOf(Kind.IBAN to "DE89370400440532013000"), f("IBAN DE89 3704 0044 0532 0130 00 BIC folgt"))
        assertEquals(listOf(Kind.IBAN to "GB82WEST12345698765432"), f("GB82 WEST 1234 5698 7654 32"))
        assertEquals("one wrong digit", emptyList<Any>(), f("IBAN DE89 3704 0044 0532 0130 01").filter { it.first == Kind.IBAN })
        assertTrue(Touch159.ibanValid("BA39 1290 0794 0102 8494")); assertFalse(Touch159.ibanValid("BA39 1290 0794 0102 8495"))
    }

    @Test fun addressesAndMail() {
        assertEquals(listOf(Kind.ADDRESS to "Musterweg 12, 24534 Neumünster"), f("Musterweg 12, 24534 Neumünster"))
        assertEquals(listOf(Kind.ADDRESS to "Am Alten Markt 3a, 71000 Sarajevo"), f("Am Alten Markt 3a", "71000 Sarajevo"))
        assertEquals(listOf(Kind.MAIL to "service@example.de"), f("E-Mail service@example.de"))
        assertEquals(listOf(Kind.WEB to "https://www.example.de/strom"), f("siehe www.example.de/strom."))
        assertEquals(emptyList<Any>(), f("Verbrauch im Jahr 2026, 2140 Kilowattstunden"))
    }

    @Test fun placesOnThePage() {
        fun line(t: String, run: Int): List<CharBox> { var space = false; return t.mapIndexedNotNull { i, ch -> if (ch == ' ') { space = true; null } else CharBox(ch.toString(), RectF2(i * 5f, run * 20f, i * 5f + 5f, run * 20f + 10f), run, space).also { space = false } } }
        val sc = PageScan(emptyList(), emptyList(), emptyList(), true, line("bis 15.01.2027 zahlen", 0) + line("Weg 5", 1) + line("24534 Neumünster", 2))
        val s = Touch159.spots(sc)
        assertEquals(listOf(Kind.DATE, Kind.ADDRESS), s.map { it.found.kind })
        assertEquals(20f, s[0].boxes[0].left, .01f); assertEquals(70f, s[0].boxes[0].right, .01f); assertEquals(2, s[1].boxes.size)
    }

    @Test fun codes() {
        val w = Qr159.of("https://example.de/rechnung/0001") as Qr159.Web; assertEquals("example.de", w.host); assertEquals("/rechnung/0001", w.rest)
        assertEquals("the real place, not the name in front", "evil.example", (Qr159.of("https://bank.de@evil.example/login") as Qr159.Web).host)
        val p = Qr159.of("BCD\n002\n1\nSCT\n\nMusterfirma GmbH\nDE89370400440532013000\nEUR42.90\n\n\nRechnung 0001\n") as Qr159.Pay
        assertEquals("Musterfirma GmbH", p.name); assertEquals("DE89 3704 0044 0532 0130 00", p.iban); assertEquals("42.90 EUR", p.amount); assertEquals("Rechnung 0001", p.purpose)
        assertTrue("a wrong account number is shown as text only", Qr159.of("BCD\n002\n1\nSCT\n\nX\nDE00370400440532013000\nEUR1") is Qr159.Words)
        val n = Qr159.of("WIFI:T:WPA;S:Gast\\;Netz;P:geheim123;;") as Qr159.Wifi; assertEquals("Gast;Netz", n.name); assertEquals("geheim123", n.key)
        val c = Qr159.of("BEGIN:VCARD\nVERSION:3.0\nN:Muster;Mia\nTEL;TYPE=CELL:+49 1\nEMAIL:mia@example.de\nEND:VCARD") as Qr159.Contact; assertEquals("Mia Muster", c.name); assertEquals(2, c.lines.size)
        assertTrue(Qr159.of("Nur Text") is Qr159.Words); assertTrue(Qr159.of("javascript:alert(1)") is Qr159.Words)
    }

    @Test fun missingPages() {
        fun no(vararg t: String) = PageGap159.read(t.toList())
        assertEquals(PageGap159.No(2, 5), no("Mietvertrag", "Seite 2 von 5")); assertEquals(PageGap159.No(3, 4), no("3/4")); assertEquals(PageGap159.No(1, 3), no("Stranica 1 od 3"))
        assertNull(no("Seite 7 von 5")); assertNull(no("01/2027")); assertNull(no("3/4 Tasse Mehl")); assertNull(no("Seite 2 von 5", "Seite 3 von 5"))
        val g = PageGap159.of(listOf(1, 2, 4, 5).map { PageGap159.No(it, 5) })!!; assertEquals(listOf(3), g.missing); assertEquals(2, PageGap159.place(g.seen, 3))
        assertNull("one page says nothing: no claim", PageGap159.of(listOf(PageGap159.No(1, 3), null)))
        assertNull("nothing is missing", PageGap159.of((1..3).map { PageGap159.No(it, 3) }))
        assertNull("only a few were wanted", PageGap159.of(listOf(PageGap159.No(3, 40), PageGap159.No(4, 40))))
        assertEquals(2, PageGap159.place(listOf(1, 2), 3))
    }

    private fun words(t: String) = t.split(' ').mapIndexed { i, w -> Compare159.Word(w, 0, RectF2(i * 10f, 0f, i * 10f + 8f, 10f), i / 6) }
    @Test fun twoVersions() {
        val r = Compare159.compare(words("Die Miete beträgt 650 Euro im Monat und die Frist drei Monate"), words("Die Miete beträgt 690 Euro im Monat und die Frist sechs Monate Hunde sind verboten"))!!
        assertEquals(listOf("650" to "690", "drei" to "sechs", "" to "Hunde sind verboten"), r.changes.map { it.before to it.after })
        assertEquals(0, Compare159.compare(words("gleich ist „gleich“"), words("gleich ist \"gleich\""))!!.changes.size)
        assertEquals("a word divided at the end of a line", 0, Compare159.compare(words("die Kündi- gung gilt"), words("die Kündigung gilt"))!!.changes.size)
        val gone = Compare159.compare(words("a b c d"), words("a d"))!!.changes.single(); assertEquals("b c", gone.before); assertTrue(gone.newAt.isEmpty())
        assertEquals(1, Compare159.compare(words("a"), words("b"))!!.changes.size); assertNotNull(Compare159.compare(emptyList(), words("a b")))
        // random texts: applying the steps to the old one gives the new one
        val rnd = java.util.Random(7)
        repeat(300) {
            val a = List(rnd.nextInt(30)) { rnd.nextInt(5) }; val b = List(rnd.nextInt(30)) { rnd.nextInt(5) }
            val d = Compare159.diff(a, b)!!; val out = ArrayList<Int>(); val gone2 = d.filter { it.first == '-' }.map { it.second }.toSet(); val come = d.filter { it.first == '+' }.map { it.third }.toSet()
            var i = 0; for (j in b.indices) { if (j in come) out += b[j] else { while (i in gone2) i++; out += a[i++] } }
            while (i in gone2) i++
            assertEquals(b, out); assertEquals(a.size, i)
        }
    }

    /** a bright sheet on a darker table with grain; the finders disagree every half second, like on 23.12.2026 */
    @Test fun theOutlineStaysOnThePaper() {
        val w = 720; val h = 960; val rnd = java.util.Random(3)
        val gray = IntArray(w * h) { val x = it % w; val y = it / w; (if (x in 240..480 && y in 300..640) 205 else 120 + (y / 7 % 3) * 6) + rnd.nextInt(9) }
        val right = floatArrayOf(240f / w, 300f / h, 480f / w, 300f / h, 480f / w, 640f / h, 240f / w, 640f / h)
        val wrong = floatArrayOf(290f / w, 262f / h, 486f / w, 288f / h, 388f / w, 668f / h, 236f / w, 612f / h)
        val o = io.github.karlagathon.signumpdf.scan.OutlinePick159
        assertTrue("${o.support(gray, w, h, right)}", o.support(gray, w, h, right) > .9f); assertTrue("${o.support(gray, w, h, wrong)}", o.support(gray, w, h, wrong) < .45f)
        val p = io.github.karlagathon.signumpdf.scan.OutlinePick159(); val gate = io.github.karlagathon.signumpdf.scan.SteadyGate(.022f, 650L, 4); var at = -1L
        for (k in 0 until 30) { val now = 1000L + k * 170
            // LEAN: half a second right, half a second gone; the edge finder is wrong meanwhile
            val lean = if (k / 3 % 2 == 0) right else null
            val n = p.pick(gray, w, h, listOf(lean, null, wrong), now); val q = if (n == -1) p.outline else if (n == 0) lean else wrong
            gate.feed(q, now); if (gate.ready && at < 0) at = now - 1000 }
        assertTrue("steady after $at ms", at in 1..1400)
        // the first finder is wrong all the time, the edges are right: the edges win
        p.reset(); assertEquals(2, p.pick(gray, w, h, listOf(wrong, null, right), 1L))
        // white paper on a white table has no edges to look at: as before, the first finder counts
        val flat = IntArray(w * h) { 200 + rnd.nextInt(5) }; p.reset(); assertEquals(0, p.pick(flat, w, h, listOf(right, null, wrong), 1L))
        // a dark box printed inside of the paper never becomes the page
        val box = gray.copyOf(); for (y in 340 until 420) for (x in 260 until 460) box[y * w + x] = 60
        val inner = floatArrayOf(260f / w, 340f / h, 460f / w, 340f / h, 460f / w, 420f / h, 260f / w, 420f / h); p.reset(); assertEquals(0, p.pick(box, w, h, listOf(right, null, inner), 1L))
        // gone: it is not kept for ever
        p.reset(); p.pick(gray, w, h, listOf(right, null, null), 1L); val empty = IntArray(w * h) { 120 }; assertNull(p.pick(empty, w, h, listOf(null, null, null), 200L))
    }

    @Test fun magnifier() {
        val m = io.github.karlagathon.signumpdf.ui.v159.LensMath159
        val a = m.part(100f, 50f, 0f, 2f, 600f, 200f); assertEquals(100f, a[0], .01f); assertEquals(300f, a[2], .01f); assertEquals(0f, a[1], .01f)
        assertEquals("the word stays under the finger at the right edge too", 400f, m.part(400f, 50f, 1f, 2f, 600f, 200f).let { it[0] + it[2] }, .01f)
        assertEquals(60f, m.top(300f, 200f, 800f, 40f), .01f); assertEquals("no room above: below", 140f, m.top(100f, 200f, 800f, 40f), .01f)
        var run = -1; val chars = ArrayList<CharBox>()
        fun line(t: String, y: Float) { run++; var sp = false; t.forEachIndexed { i, ch -> if (ch == ' ') sp = true else { chars += CharBox(ch.toString(), RectF2(i * 5f, y, i * 5f + 5f, y + 10f), run, sp); sp = false } } }
        line("Erster Satz. Die Kündi-", 0f); line("gung gilt ab dem 3. Januar 2027. Ende.", 14f); line("Überschrift", 60f)
        val sc = PageScan(emptyList(), emptyList(), emptyList(), true, chars); val i = m.near(sc, 32f, 19f)!!
        val (text, from, to) = m.sentence(sc, i); assertEquals("Die Kündigung gilt ab dem 3. Januar 2027.", text); assertEquals("gilt", text.substring(from, to))
        assertEquals("Überschrift", m.sentence(sc, chars.size - 2).first)
    }

    @Test fun pagesLeftOut() {
        val l = io.github.karlagathon.signumpdf.ui.v159.Left159; val f = listOf("a", "b", "a", "c")
        assertEquals(listOf("a#0", "b#0", "a#1", "c#0"), l.keys(f)); assertEquals(setOf(0, 1, 2, 3), l.taken(f, emptySet()))
        assertEquals("only the second copy is left out", setOf(0, 1, 3), l.taken(f, setOf("a#1"))); assertEquals("order does not matter", setOf(0, 2, 3), l.taken(listOf("c", "b", "a", "a"), setOf("b#0")))
    }

    @Test fun sameDocuments() {
        class F(val p: String, val s: Long, val t: Long, val h: String?)
        val all = listOf(F("/a/new.pdf", 10, 5, "x"), F("/a/old.pdf", 10, 1, "x"), F("/a/other.pdf", 10, 2, "y"), F("/a/alone.pdf", 7, 2, "x"), F("/a/unread.pdf", 10, 0, null), F("/a/old.pdf", 10, 1, "x"), F("/b/1", 0, 0, "z"), F("/b/2", 0, 0, "z"))
        val asked = ArrayList<String>(); val g = io.github.karlagathon.signumpdf.ui.v159.Twins159.find(all, { it.p }, { it.s }, { it.t }, { asked += it.p; it.h })
        assertEquals(listOf(listOf("/a/old.pdf", "/a/new.pdf")), g.map { l -> l.map { it.p } }); assertTrue("a file of another size is never read", "/a/alone.pdf" !in asked)
    }

    @Test fun proposedPassword() {
        val p = io.github.karlagathon.signumpdf.ui.v159.Pass159; val many = (1..400).map { p.new() }
        assertTrue(many.all { Regex("[A-Z][a-z]{3}-[A-Z][a-z]{3}-[A-Z][a-z]{3}-[1-9][0-9]{2}").matches(it) }); assertEquals(400, many.toSet().size)
    }

    @Test fun version() {
        val g = listOf(java.io.File("build.gradle.kts"), java.io.File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(g.contains("versionCode = 146")); assertTrue(g.contains("versionName = \"1.5.9\""))
    }

    /** one bar: the user's order, switched off entries, new ones of a later version at the end */
    @Test fun oneBarOrder() {
        val now = listOf("edit", "insert", "share", "print")
        val pick = { l: List<Pair<String, Boolean>> -> io.github.karlagathon.signumpdf.ui.workspace.One159.pick(l, now) { it } }
        assertEquals(now, pick(emptyList())); assertEquals(listOf("share", "edit", "insert"), pick(listOf("share" to true, "print" to false, "gone" to true)))
        val back = io.github.karlagathon.signumpdf.ui.workspace.One159::back
        assertEquals("insert", back("shapes")); assertEquals("doc", back("insert")); assertEquals("doc", back("save")); assertNull(back("doc"))
        for (l in listOf(io.github.karlagathon.signumpdf.ui.workspace.One159.TEXT, io.github.karlagathon.signumpdf.ui.workspace.One159.DOC)) assertEquals(l.size, l.map { it.key }.toSet().size)
        assertTrue("Move is among the first", io.github.karlagathon.signumpdf.ui.workspace.One159.TEXT.indexOfFirst { it.key == "x_move" } < 4)
        // half an entry is always seen, and a push against the edge hides the bar
        val p = io.github.karlagathon.signumpdf.ui.components.Place157
        assertEquals(4.5f, p.seen(333f), .01f); assertEquals(.5f, p.seen(560f) % 1f, .01f)
        assertEquals(-30f, p.push(-10f, -20f, 16), .01f); assertEquals(24f, p.push(0f, 40f, 16), .01f); assertEquals(0f, p.push(50f, 8f, 16), .01f)
    }

    /** ID card, Careful: a printed title is not the edge of the card, and a frame printed on it neither */
    @Test fun cardIsCutAtItsEdge() {
        val w = 1200; val h = 900; val mm = 8.0; val cw = 85.6 * mm; val ch = 53.98 * mm; val x0 = 250.0; val y0 = 200.0; val turn = Math.toRadians(2.0)
        fun corner(x: Double, y: Double) = doubleArrayOf(x0 + x * Math.cos(turn) - y * Math.sin(turn), y0 + x * Math.sin(turn) + y * Math.cos(turn))
        fun shot(card: Int, table: Int, title: Boolean, frame: Boolean) = IntArray(w * h) { i -> val dx = i % w - x0; val dy = i / w - y0
            val x = (dx * Math.cos(turn) + dy * Math.sin(turn)) / mm; val y = (-dx * Math.sin(turn) + dy * Math.cos(turn)) / mm
            when { x < 0 || y < 0 || x > 85.6 || y > 53.98 -> table
                title && y in 1.6..3.6 && x in 18.0..68.0 && (x * 10).toInt() % 14 < 7 -> 0xFFFFFFFF.toInt()
                frame && (x in 2.0..2.3 || x in 83.3..83.6 || y in 2.0..2.3 || y in 51.68..51.98) && x in 2.0..83.6 && y in 2.0..51.98 -> 0xFFFFFFFF.toInt()
                else -> card } }
        fun near(l: Double, t: Double, r: Double, b: Double) = listOf(corner(l * mm, t * mm), corner(cw - r * mm, t * mm), corner(cw - r * mm, ch - b * mm), corner(l * mm, ch - b * mm))
            .flatMap { listOf((it[0] / w).toFloat(), (it[1] / h).toFloat()) }.toFloatArray()
        fun off(q: FloatArray): Double { val real = near(0.0, 0.0, 0.0, 0.0); return (0..3).maxOf { Math.hypot((q[it * 2] - real[it * 2]) * w.toDouble(), (q[it * 2 + 1] - real[it * 2 + 1]) * h.toDouble()) } / mm }
        val find = { px: IntArray, q: FloatArray -> io.github.karlagathon.signumpdf.scan.CardEdge159.find(px, w, h, q, 900.0) }
        val blue = 0xFF4E73B2.toInt(); val brown = 0xFF3C3028.toInt()
        assertTrue("title", off(find(shot(blue, brown, true, false), near(0.0, 1.7, 0.0, 0.0))!!) < .5)
        assertTrue("frame", off(find(shot(blue, brown, false, true), near(2.0, 2.0, 2.0, 2.0))!!) < .5)
        assertTrue("a strip of the table", off(find(shot(blue, brown, true, false), near(-.8, .0, -.9, -.5))!!) < .5)
        // nothing certain to see: the card is cut as it always was
        assertEquals(null, find(IntArray(w * h) { 0xFFF0F0F0.toInt() }, near(0.0, 0.0, 0.0, 0.0)))
    }

    private fun main(path: String) = listOf("src/main", "app/src/main").map { java.io.File("$it/java/io/github/karlagathon/signumpdf/$path") }.first { it.exists() }.readText()

    /** lying down the white edges are left out; what was placed there is not */
    @Test fun placedThingsAreNeverCutOff() {
        val f = floatArrayOf(.1f, .05f, .9f, .4f); val g = io.github.karlagathon.signumpdf.pdf.PageGeom(0f, 0f, 600f, 800f, 0)
        val o = io.github.karlagathon.signumpdf.pdf.Overlay("a", io.github.karlagathon.signumpdf.pdf.OverlayKind.INK, 0, 300f, 600f, 160f, 60f)
        val w = { l: List<io.github.karlagathon.signumpdf.pdf.Overlay>, e: Boolean -> io.github.karlagathon.signumpdf.ui.read.with159(f, l, g, e) }
        assertTrue(w(emptyList(), false) === f); assertTrue(w(listOf(o), false).let { it[3] >= 630f / 800 && it[0] == .1f && it[2] == .9f && it[1] == .05f })
        assertTrue("turned", w(listOf(o.copy(rotation = 90f)), false)[3] >= 680f / 800); assertEquals(1f, w(emptyList(), true)[3], 0f); assertEquals(0f, w(listOf(o.copy(cx = 20f)), false)[0], 0f)
    }

    /** the bar steps aside for what was chosen, and only then */
    @Test fun barStepsAside() {
        val d = io.github.karlagathon.signumpdf.ui.components.Place157::dodge
        assertEquals(null, d(800, 190, 1040, 100, 300)); assertEquals(610, d(800, 190, 1040, 800, 960)); assertEquals(260, d(0, 190, 1040, 60, 260)); assertEquals("too large", null, d(800, 190, 1040, 100, 1000)); assertEquals("touches only", null, d(800, 190, 1040, 700, 800))
    }

    /** Fast is never touched by it */
    @Test fun exactCutIsOnlyForCareful() {
        val c = main("ui/scan/CardCut159.kt"); assertTrue(c.contains("kind != ScanKind.CARD || !Prefs.carefulCard158")); assertTrue(main("ui/scan/ScanScreen.kt").contains("cardCut159(jpeg, kind, edges) ?: CropGeometry.expand(edges, 1.025f)"))
    }

    /** every entry of the bar stands in one line, so its height never changes */
    @Test fun barKeepsItsHeight() {
        val b = main("ui/components/FloatBar157.kt"); val row = b.substringAfter("private fun RowScope.LongRow159(").substringBefore("/** the row goes on here */")
        assertEquals(Regex("Entry157\\(").findAll(row).count(), Regex(", 1\\)").findAll(row).count())
        assertTrue(io.github.karlagathon.signumpdf.ui.workspace.One159.TEXT.indexOfFirst { it.key == "x_lens" } in 0..6); assertTrue(io.github.karlagathon.signumpdf.ui.workspace.One159.DOC.indexOfFirst { it.key == "lens" } in 0..5)
    }

    /** a short message never covers an open bar */
    @Test fun messagesStandAboveTheBar() {
        val l = { top: Float, h: Float -> io.github.karlagathon.signumpdf.ui.components.Place157.lift(top, h) }
        assertEquals(80f, l(400f, 90f), 0f); assertTrue(l(110f, 90f) > 110f); assertTrue("lying down", l(90f, 72f) > 90f); assertEquals(80f, l(60f, 50f), 0f)
    }

    /** a mark, a moved line or Undo leaves the page exactly where it is */
    @Test fun placeOnThePageStays() {
        val old = floatArrayOf(.1f, .1f, .9f, .9f); val g = { n: FloatArray -> io.github.karlagathon.signumpdf.ui.read.grown157(old, n) }
        assertTrue(g(floatArrayOf(.1f, .1f, .9f, .9f)) === old); assertTrue("less on it", g(floatArrayOf(.2f, .3f, .8f, .7f)) === old); assertTrue("empty now", g(floatArrayOf(0f, 0f, 0f, 1f)) === old)
        assertEquals(listOf(.1f, .05f, .9f, .9f), g(floatArrayOf(.3f, .05f, .5f, .5f)).toList())
        val s = io.github.karlagathon.signumpdf.ui.read.Spot159; val whole = floatArrayOf(0f, 0f, 1f, 1f)
        val share = s.share(400, old, 800); assertEquals(.5f, share, .001f); assertEquals(500, s.offset(share, whole, 1000)); assertEquals(400, s.offset(share, old, 800)); assertEquals(0, s.offset(.02f, old, 800))
    }
}
