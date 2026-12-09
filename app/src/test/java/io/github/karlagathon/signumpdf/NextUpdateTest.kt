package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.pdf.FormCheck
import io.github.karlagathon.signumpdf.pdf.FormWidget
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.WidgetKind
import io.github.karlagathon.signumpdf.scan.ScanEnhance
import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.scan.ScanNames
import io.github.karlagathon.signumpdf.scan.Sharpness
import io.github.karlagathon.signumpdf.scan.SteadyGate
import io.github.karlagathon.signumpdf.sign.SigDetect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

/** Next update (after 1.2.4): shake-tolerant capture, sharpest-of-burst, empty-field check, scan names, looks, signature spotting. */
class NextUpdateTest {
    // ------------------------------------------------------------------ capture with a shaking hand
    private val page = floatArrayOf(0.2f, 0.15f, 0.8f, 0.15f, 0.8f, 0.85f, 0.2f, 0.85f)
    private fun shaken(amp: Float, t: Int) = FloatArray(8) { page[it] + amp * sin(t * 1.7 + it).toFloat() }

    @Test fun tremorOfTwoPercentStillCaptures() {
        val gate = SteadyGate()
        var now = 1000L
        var readyAt = -1L
        for (t in 0 until 40) {
            gate.feed(shaken(0.02f, t), now)
            if (gate.ready && readyAt < 0) readyAt = now
            now += 160
        }
        assertTrue("a 2 % tremor must still lead to a capture", readyAt > 0)
        assertTrue("within ~2.5 s, was ${readyAt - 1000} ms", readyAt - 1000 <= 2500)
    }

    @Test fun oldRuleWouldNeverHaveFiredOnTheSameTremor() {
        // the 1.2.4 rule: every corner within 1.5 % of the previous frame
        var moved = 0f
        for (t in 1 until 40) moved = maxOf(moved, (0 until 8).maxOf { kotlin.math.abs(shaken(0.02f, t)[it] - shaken(0.02f, t - 1)[it]) })
        assertTrue(moved > 0.015f)
    }

    @Test fun movingToAnotherPageResetsTheGate() {
        val gate = SteadyGate()
        var now = 1000L
        repeat(10) { gate.feed(page, now); now += 160 }
        assertTrue(gate.ready)
        gate.feed(FloatArray(8) { page[it] + 0.25f }, now)
        assertFalse(gate.ready)
        assertEquals(0f, gate.progress, 0.001f)
    }

    @Test fun noPageNoCapture() {
        val gate = SteadyGate()
        var now = 1000L
        repeat(20) { gate.feed(null, now); now += 160 }
        assertFalse(gate.ready)
    }

    @Test fun sharpestPictureOfTheBurstIsKept() {
        val w = 120; val h = 90
        val sharp = IntArray(w * h) { if ((it % w) / 4 % 2 == 0) 20 else 230 }
        val soft = IntArray(w * h) { val x = it % w; (125 + 100 * sin(x / 6.0)).toInt() }
        val flat = IntArray(w * h) { 128 }
        val scores = listOf(Sharpness.score(soft, w, h), Sharpness.score(sharp, w, h), Sharpness.score(flat, w, h))
        assertEquals(1, Sharpness.best(scores))
        assertTrue(scores[2] < Sharpness.SOFT)
    }

    // ------------------------------------------------------------------ empty fields before Save / Share
    private fun w(field: String, kind: WidgetKind, x: Float, y: Float, value: String = "", checked: Boolean = false,
                  required: Boolean = false, label: String = "", widget: Int = 0) =
        FormWidget(field, widget, 0, RectF2(x, y, x + if (kind == WidgetKind.TEXT) 150f else 10f, y + 10f), kind, value,
            onValue = "Yes", checked = checked, required = required, label = label)

    @Test fun genderTickBoxesOnOneLineFormOneQuestion() {
        val widgets = listOf(
            w("Name", WidgetKind.TEXT, 50f, 50f, label = "Name"),
            w("m", WidgetKind.CHECKBOX, 50f, 100f, label = "männlich"),
            w("w", WidgetKind.CHECKBOX, 120f, 100f, label = "weiblich"),
            w("d", WidgetKind.CHECKBOX, 190f, 100f, label = "divers"),
            w("consent", WidgetKind.CHECKBOX, 50f, 300f, label = "optional newsletter"),
        )
        val missing = FormCheck.unfilled(widgets)
        assertEquals(listOf("Name", "männlich / weiblich / divers"), missing.map { it.label })
    }

    @Test fun oneTickedBoxAnswersTheGroup() {
        val widgets = listOf(
            w("sex.male", WidgetKind.CHECKBOX, 50f, 100f), w("sex.female", WidgetKind.CHECKBOX, 50f, 140f, checked = true),
        )
        assertTrue(FormCheck.unfilled(widgets).isEmpty())
    }

    @Test fun sameParentNameGroupsEvenOnDifferentLines() {
        val widgets = listOf(w("Pol.musko", WidgetKind.CHECKBOX, 50f, 100f), w("Pol.zensko", WidgetKind.CHECKBOX, 50f, 200f))
        assertEquals(listOf("Pol"), FormCheck.unfilled(widgets).map { it.label })
    }

    @Test fun signatureAndTextCoveredByPlacedObjectsCountAsFilled() {
        val sig = w("Unterschrift", WidgetKind.SIGNATURE, 300f, 700f, label = "Unterschrift")
        val date = w("Datum", WidgetKind.TEXT, 50f, 700f, label = "Datum")
        val overlays = listOf(
            Overlay("a", OverlayKind.SIGNATURE, 0, 305f, 705f, 60f, 20f),
            Overlay("b", OverlayKind.TEXT, 0, 80f, 705f, 60f, 10f, text = "07.12.2026"),
        )
        assertTrue(FormCheck.unfilled(listOf(sig, date), overlays).isEmpty())
        assertEquals(2, FormCheck.unfilled(listOf(sig, date)).size)
    }

    @Test fun radioGroupWithoutChoiceIsReportedOnce() {
        val widgets = listOf(w("Family", WidgetKind.RADIO, 50f, 100f, widget = 0), w("Family", WidgetKind.RADIO, 120f, 100f, widget = 1))
        assertEquals(1, FormCheck.unfilled(widgets).size)
    }

    @Test fun readOnlyAndFilledFieldsAreIgnored() {
        val widgets = listOf(w("A", WidgetKind.TEXT, 0f, 0f, value = "x"), w("B", WidgetKind.TEXT, 0f, 40f).copy(readOnly = true))
        assertTrue(FormCheck.unfilled(widgets).isEmpty())
    }

    // ------------------------------------------------------------------ scans: names, Auto, Document look
    @Test fun scanNameReadsLikeADocument() {
        assertEquals("Lična karta 07.12.2026.pdf", ScanNames.fileName("Lična karta", "07.12.2026.", java.util.Date()))
        assertEquals("Dokument 7 12 2026.pdf", ScanNames.fileName("Dokument", "7/12/2026", java.util.Date()))
    }

    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test fun autoPicksColourOnlyForColourfulPages() {
        val text = IntArray(10_000) { if (it % 13 == 0) rgb(20, 20, 20) else rgb(245, 245, 240) }
        val stamp = IntArray(10_000) { if (it % 20 == 0) rgb(30, 60, 200) else if (it % 13 == 0) rgb(20, 20, 20) else rgb(245, 245, 240) }
        assertEquals(ScanFilter.DOCUMENT_CLEAN, ScanEnhance.resolveAuto(text, 100, text.size / 100))
        assertEquals(ScanFilter.DOCUMENT_COLOR, ScanEnhance.resolveAuto(stamp, 100, stamp.size / 100))
    }

    @Test fun autoUsesDocumentForPrintedPaperInUnevenWarmLight() {
        val width = 180
        val height = 220
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            val light = 87 + (x * 52 / width) + (y * 22 / height)
            val ink = x in 18..160 && y in 23..205 && (y % 14 == 0 || (x % 18 in 0..2 && y % 14 in 2..6))
            if (ink) rgb(39, 34, 28) else rgb(light + 14, light, light - 16)
        }
        assertEquals(ScanFilter.DOCUMENT_CLEAN, ScanEnhance.resolveAuto(pixels, width, height))
    }

    @Test fun autoUsesDocumentForShadedMonochromeForms() {
        val width = 196
        val height = 220
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            val paper = 151 + x * 69 / width + y * 24 / height
            val printed = x in 14..176 && y in 18..201 &&
                (y % 14 == 1 || (y % 14 in 4..6 && x % 9 in 2..4))
            val shade = if (printed) paper - 44 else paper
            rgb(shade, shade, shade)
        }
        assertEquals(ScanFilter.DOCUMENT_CLEAN, ScanEnhance.resolveAuto(pixels, width, height))
    }

    @Test fun autoPreservesPencilMidtonesOnWhitePaper() {
        val width = 160
        val height = 180
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            val shade = if (x in 12..145 && y % 17 in 3..4) 95 + (x * 53 + y) % 70 else 243
            rgb(shade, shade, shade)
        }
        assertEquals(ScanFilter.SHADOW_FREE, ScanEnhance.resolveAuto(pixels, width, height))
    }

    @Test fun flashHotspotIsDistinctFromEvenlyLitWhitePaper() {
        val width = 12
        val height = 16
        val evenlyWhite = ByteArray(width * height) { 252.toByte() }
        val glossy = ByteArray(width * height) { 168.toByte() }
        for (y in 6..8) for (x in 4..6) glossy[y * width + x] = 252.toByte()
        assertFalse(ScanEnhance.hasFlashHotspot(evenlyWhite, width, height))
        assertTrue(ScanEnhance.hasFlashHotspot(glossy, width, height))
    }

    @Test fun documentLookKeepsWhitePaperAndSoftInkEdges() {
        val gray = byteArrayOf(245.toByte(), 10, 150.toByte(), 200.toByte())
        val mask = byteArrayOf(255.toByte(), 0, 0, 255.toByte())
        val out = ScanEnhance.softInk(gray, mask).map { it.toInt() and 255 }
        assertEquals(255, out[0]); assertEquals(255, out[3])
        assertTrue("dark core stays dark: ${out[1]}", out[1] < 10)
        assertTrue("edge pixel is a soft grey, not black or white: ${out[2]}", out[2] in 60..200)
    }

    @Test fun documentLookOnARealisticPageHasNoSpecksAndWhitePaper() {
        val w = 200; val h = 160
        val px = IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            val shade = (200 + 45 * x / w)                       // light falls off to the left (soft shadow)
            val ink = y in 40..44 && x in 30..170 && (x / 3) % 2 == 0
            if (ink) rgb(30, 30, 30) else rgb(shade, shade, shade - 5)
        }
        val out = ScanEnhance.apply(px, w, h, ScanFilter.DOCUMENT_CLEAN)
        val paper = out.indices.filter { (it / w) !in 36..48 }
        assertTrue("paper white despite the shadow", paper.count { (out[it] and 255) >= 250 } > paper.size * 0.97)
        assertTrue("ink kept", out.count { (it and 255) < 100 } > 100)
    }

    // ------------------------------------------------------------------ signature spotting (asked, never automatic)
    @Test fun blueHandwritingIsOfferedPrintIsNot() {
        val w = 300; val h = 200
        val white = rgb(250, 250, 250)
        val doc = IntArray(w * h) { white }
        // printed black lines on a strict baseline
        for (line in 0 until 5) for (x in 20 until 280) for (y in 20 + line * 14 until 26 + line * 14) if ((x / 4) % 3 != 0) doc[y * w + x] = rgb(15, 15, 15)
        assertNull("print only: no offer", SigDetect.find(doc, w, h, idCard = false))
        // a wavy blue signature
        for (x in 60 until 220) {
            val yc = 150 + (18 * sin(x / 9.0)).toInt()
            for (dy in -1..1) doc[(yc + dy) * w + x] = rgb(25, 45, 170)
        }
        assertNotNull("blue handwriting is offered", SigDetect.find(doc, w, h, idCard = false))
    }
}
