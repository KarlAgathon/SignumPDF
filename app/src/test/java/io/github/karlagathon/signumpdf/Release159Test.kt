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
}
