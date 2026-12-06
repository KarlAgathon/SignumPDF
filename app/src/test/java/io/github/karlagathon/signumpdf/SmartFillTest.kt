package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.SfLine
import io.github.karlagathon.signumpdf.pdf.SfNativeField
import io.github.karlagathon.signumpdf.pdf.SfPage
import io.github.karlagathon.signumpdf.pdf.SfSource
import io.github.karlagathon.signumpdf.pdf.SfType
import io.github.karlagathon.signumpdf.pdf.SmartFill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic fixtures only (fictional labels, no personal data). SFxx = Smart Fill contract case. */
class SmartFillTest {
    private fun line(text: String, top: Float, left: Float = 40f, right: Float = 40f + text.length * 6f) =
        SfLine(text, RectF2(left, top, right, top + 12f))

    private fun page(vararg lines: SfLine, ocr: Boolean = false) = SfPage(0, 595f, 842f, lines.toList(), ocr)

    // SF04 / SF05 – every shipped language, independent of the UI language, Latin and Cyrillic
    @Test fun multilingualSynonyms() {
        val cases = mapOf(
            "Vorname" to SfType.FIRST_NAME, "First name" to SfType.FIRST_NAME, "Ime" to SfType.FIRST_NAME, "Име" to SfType.FIRST_NAME,
            "Nachname" to SfType.LAST_NAME, "Surname" to SfType.LAST_NAME, "Prezime" to SfType.LAST_NAME, "Презиме" to SfType.LAST_NAME,
            "Geburtsdatum" to SfType.BIRTH_DATE, "Date of birth" to SfType.BIRTH_DATE, "Datum rođenja" to SfType.BIRTH_DATE,
            "Датум рођења" to SfType.BIRTH_DATE, "Geburtsort" to SfType.BIRTH_PLACE, "Mjesto rođenja" to SfType.BIRTH_PLACE,
            "Straße" to SfType.STREET, "Ulica" to SfType.STREET, "Улица" to SfType.STREET,
            "Hausnummer" to SfType.HOUSE_NUMBER, "Kućni broj" to SfType.HOUSE_NUMBER,
            "PLZ" to SfType.POSTAL_CODE, "Postal code" to SfType.POSTAL_CODE, "Poštanski broj" to SfType.POSTAL_CODE,
            "Wohnort" to SfType.CITY, "City" to SfType.CITY, "Grad" to SfType.CITY,
            "PLZ / Ort" to SfType.POSTAL_CITY, "Land" to SfType.COUNTRY, "Država" to SfType.COUNTRY,
            "Telefon" to SfType.PHONE, "Tel." to SfType.PHONE, "Phone" to SfType.PHONE, "E-Mail" to SfType.EMAIL,
            "Unterschrift" to SfType.SIGNATURE, "Signature" to SfType.SIGNATURE, "Potpis" to SfType.SIGNATURE, "Потпис" to SfType.SIGNATURE,
            "Datum" to SfType.DATE, "Date" to SfType.DATE, "Датум" to SfType.DATE,
            "Ort, Datum" to SfType.PLACE_DATE, "Mjesto i datum" to SfType.PLACE_DATE,
            "Name, Vorname" to SfType.FULL_NAME, "Ime i prezime" to SfType.FULL_NAME, "Straße und Hausnummer" to SfType.ADDRESS,
        )
        for ((label, type) in cases) assertEquals(label, type, SmartFill.classify(label))
    }

    // SF06 – birth date is not today's date; third parties and vague labels are not filled
    @Test fun ambiguityAndThirdParties() {
        assertEquals(SfType.BIRTH_DATE, SmartFill.classify("Geburtsdatum des Kindes"))
        assertTrue(SmartFill.isThirdParty("Geburtsdatum des Kindes"))
        assertTrue(SmartFill.isThirdParty("Name des Ehepartners"))
        assertTrue(SmartFill.isThirdParty("Ime oca"))
        assertTrue(SmartFill.isThirdParty("Witness signature"))
        assertTrue(SmartFill.isAmbiguous("Name", SmartFill.classify("Name")))
        assertEquals(SfType.UNKNOWN, SmartFill.classify("Name der Bank und Filiale"))
        assertEquals(SfType.UNKNOWN, SmartFill.classify("Ort der Tätigkeit im Ausland"))
        val c = SmartFill.detect(listOf(page(line("Name des Kindes:", 100f))), emptyList()).single()
        assertTrue(c.thirdParty); assertFalse(c.suggested)
    }

    // SF23 – declarations / consent are never suggested
    @Test fun consentIsNeverSuggested() {
        assertTrue(SmartFill.isConsent("Ich willige in die Verarbeitung ein"))
        assertTrue(SmartFill.isConsent("I agree to the terms"))
        assertTrue(SmartFill.isConsent("Saglasan sam"))
    }

    // SF02 – flat text form: label, free space to the right as target
    @Test fun flatTextLabelsGetTargetsRightOfLabel() {
        val cands = SmartFill.detect(listOf(page(line("Vorname: ____________", 100f), line("Nachname:", 130f))), emptyList())
        assertEquals(2, cands.size)
        val first = cands[0]
        assertEquals(SfType.FIRST_NAME, first.type); assertEquals(SfSource.PAGE_TEXT, first.source)
        val t = assertNotNullRect(first.target)
        assertTrue(t.left > 40f && t.right <= 595f && t.width >= 50f)
        assertTrue(first.suggested)
    }

    // SF07 – a value already written after the label is kept and not suggested
    @Test fun prefilledIsNotSuggested() {
        val c = SmartFill.detect(listOf(page(line("Vorname: Alex", 100f))), emptyList()).single()
        assertEquals("Alex", c.existing); assertFalse(c.suggested)
    }

    // SF03 – OCR lines are handled like text and marked as OCR
    @Test fun ocrSource() {
        val c = SmartFill.detect(listOf(page(line("Prezime:", 200f), ocr = true)), emptyList()).single()
        assertEquals(SfSource.OCR, c.source)
    }

    // SF01 / SF24 – native fields are filled by name and win over the same label in the page text
    @Test fun nativeFieldsWinAndKeepValues() {
        val fields = listOf(
            SfNativeField("form.Vorname", text = true, signature = false, value = "", readOnly = false, page = 0),
            SfNativeField("form.txtNachname", text = true, signature = false, value = "Muster", readOnly = false, page = 0),
            SfNativeField("form.Unterschrift", text = false, signature = true, value = "", readOnly = false, page = 0),
            SfNativeField("form.Locked", text = true, signature = false, value = "", readOnly = true, page = 0),
        )
        val c = SmartFill.detect(listOf(page(line("Vorname:", 100f))), fields)
        assertEquals(3, c.size)
        assertTrue(c.all { it.source == SfSource.FORM_FIELD })
        assertEquals(SfType.FIRST_NAME, c[0].type); assertTrue(c[0].suggested)
        assertEquals(SfType.LAST_NAME, c[1].type); assertFalse(c[1].suggested) // SF07 prefilled
        assertEquals(SfType.SIGNATURE, c[2].type); assertFalse(c[2].suggested) // SF13 signature separate
    }

    // prose is not a form
    @Test fun sentencesAreIgnored() {
        val c = SmartFill.detect(listOf(page(line("Please enter the date when you received the letter", 100f))), emptyList())
        assertTrue(c.isEmpty())
    }

    // SF18 – long and Unicode values pass through unchanged
    @Test fun valuesFromPersonalData() {
        val data = mapOf("first_name" to "Đurđa", "last_name" to "Ćosić-Mustermann", "street" to "Hauptstraße", "house_number" to "12a",
            "postal_code" to "24534", "city" to "Neumünster")
        assertEquals("Đurđa Ćosić-Mustermann", SmartFill.valueFor(SfType.FULL_NAME, data, "06.12.2026"))
        assertEquals("Hauptstraße 12a", SmartFill.valueFor(SfType.ADDRESS, data, ""))
        assertEquals("24534 Neumünster", SmartFill.valueFor(SfType.POSTAL_CITY, data, ""))
        assertEquals("Neumünster, 06.12.2026", SmartFill.valueFor(SfType.PLACE_DATE, data, "06.12.2026"))
        assertEquals("", SmartFill.valueFor(SfType.SIGNATURE, data, ""))
        assertEquals("", SmartFill.valueFor(SfType.BIRTH_DATE, data, ""))
    }

    // target below the label when there is no room on the right
    @Test fun targetBelowWhenLineIsFull() {
        val l = line("Adresse:", 100f, left = 40f, right = 90f)
        val next = line("Telefon:", 100f, left = 110f, right = 160f)
        val c = SmartFill.detect(listOf(page(l, next)), emptyList())
        val address = c.first { it.type == SfType.ADDRESS }
        assertTrue(assertNotNullRect(address.target).top > l.box.bottom)
    }

    // SF24 – a form field knows its own box, so it can be shown and, if needed, written as page text instead
    @Test fun nativeFieldCarriesItsBox() {
        val box = RectF2(100f, 200f, 300f, 216f)
        val c = SmartFill.detect(emptyList(), listOf(SfNativeField("Telefon", true, false, "", false, 1, box))).single()
        assertEquals(SfType.PHONE, c.type); assertEquals(box, c.target); assertEquals(1, c.page)
    }

    // Smart Fill on tap (addendum): field meaning from the nearest label, independent of the UI language
    @Test fun tapRecognisesFieldFromNearbyLabel() {
        val p = SfPage(0, 595f, 842f, listOf(
            SfLine("Mitarbeiter:in:", RectF2(40f, 100f, 130f, 112f)),
            SfLine("Monat/ Jahr:", RectF2(40f, 140f, 110f, 152f)),
            SfLine("Geburtsdatum:", RectF2(40f, 180f, 120f, 192f)),
            SfLine("Datum:", RectF2(300f, 180f, 340f, 192f)),
            SfLine("Unterschrift Mitarbeiter:in", RectF2(40f, 400f, 200f, 412f)),
            SfLine("Privatwagen", RectF2(70f, 250f, 140f, 262f)),
            SfLine("ÖPNV", RectF2(70f, 280f, 110f, 292f)),
        ), false)
        val emp = SmartFill.spotAt(p, 200f, 106f)
        assertEquals(SfType.FULL_NAME, emp.type); assertTrue(emp.target.left >= 130f); assertFalse(emp.checkbox)
        assertEquals(SfType.MONTH_YEAR, SmartFill.spotAt(p, 160f, 146f).type)
        assertEquals(SfType.BIRTH_DATE, SmartFill.spotAt(p, 180f, 186f).type)
        assertEquals(SfType.DATE, SmartFill.spotAt(p, 380f, 186f).type)
        assertEquals(SfType.SIGNATURE, SmartFill.spotAt(p, 100f, 430f).type)
        val box = SmartFill.spotAt(p, 60f, 256f)
        assertTrue(box.checkbox)
        assertTrue(SmartFill.spotAt(p, 60f, 286f).checkbox)
        // nothing near: no guess
        assertEquals(SfType.UNKNOWN, SmartFill.spotAt(p, 450f, 700f).type)
    }

    @Test fun monthYearAndVehicleValues() {
        assertEquals("12/2026", SmartFill.valueFor(SfType.MONTH_YEAR, emptyMap(), "06.12.2026", "12/2026"))
        assertEquals("", SmartFill.valueFor(SfType.VEHICLE, emptyMap(), ""))
        assertEquals("NMS-AB 123", SmartFill.valueFor(SfType.VEHICLE, mapOf("vehicle_plate" to "NMS-AB 123"), ""))
        assertEquals(SfType.VEHICLE, SmartFill.classify("Kennzeichen"))
        assertEquals(SfType.FULL_NAME, SmartFill.classify("Arbeitnehmer"))
        assertEquals(SfType.SIGNATURE, SmartFill.classify("Unterschrift Arbeitnehmer"))
    }

    /** 1.2.3 requirement 14: labels from the master package, independent of the UI language. */
    @Test fun contextLabelsFromThe123Package() {
        assertEquals(SfType.FULL_NAME, SmartFill.classify("Mitarbeiter:in"))
        assertEquals(SfType.FULL_NAME, SmartFill.classify("Mitarbeiter/in"))
        assertEquals(SfType.DATE, SmartFill.classify("Datum"))
        assertEquals(SfType.BIRTH_DATE, SmartFill.classify("Geburtsdatum"))
        assertEquals(SfType.MONTH_YEAR, SmartFill.classify("Monat/Jahr"))
        assertEquals(SfType.SIGNATURE, SmartFill.classify("Unterschrift Mitarbeiter:in"))
    }

    private fun assertNotNullRect(r: RectF2?): RectF2 { assertNotNull(r); return r!! }
}
