package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.pdf.FormCheck
import io.github.karlagathon.signumpdf.scan.BookFlatten
import io.github.karlagathon.signumpdf.scan.CropDecision
import io.github.karlagathon.signumpdf.scan.ScanEnhance
import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.sign.SigDetect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

/** 1.2.6 owner package: S01 crop, S02 Auto, G01 signature, C01 versions, C02 scanned forms, S04 book. */
class Release126Test {
    private fun quad(l: Float, t: Float, r: Float, b: Float) = floatArrayOf(l, t, r, t, r, b, l, b)

    @Test fun partialCropOfThePhotoIsNeverAccepted() {
        val seen = quad(0.1f, 0.1f, 0.9f, 0.7f)
        val inner = quad(0.15f, 0.15f, 0.45f, 0.45f)           // e.g. the portrait box of an ID card
        val r = CropDecision.decide(inner, seen)
        assertEquals("live", r.source)
        assertTrue(r.corners!!.contentEquals(seen))
    }

    @Test fun agreeingCropUsesThePreciseOne() {
        val seen = quad(0.1f, 0.1f, 0.9f, 0.7f)
        val photo = quad(0.11f, 0.105f, 0.895f, 0.705f)
        val r = CropDecision.decide(photo, seen)
        assertEquals("capture", r.source); assertFalse(r.uncertain)
    }

    @Test fun disagreeingCropsOpenTheEditor() {
        val r = CropDecision.decide(quad(0.5f, 0.1f, 0.95f, 0.6f), quad(0.05f, 0.4f, 0.45f, 0.95f))
        assertTrue(r.uncertain)
    }

    @Test fun smallCardCannotShiftIntoBackgroundBySeveralPercentOfFrame() {
        val seen = quad(0.30f, 0.40f, 0.58f, 0.57f)
        val shifted = quad(0.34f, 0.40f, 0.62f, 0.57f)
        val result = CropDecision.decide(shifted, seen)
        assertTrue(result.uncertain)
        assertTrue(result.corners!!.contentEquals(seen))
    }

    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test fun autoKeepsCardsAndPhotosNatural() {
        val yellowCard = IntArray(10_000) { if (it % 17 == 0) rgb(30, 30, 30) else rgb(240, 200, 20) }
        assertEquals(ScanFilter.PHOTO, ScanEnhance.resolveAuto(yellowCard, 100, 100))
        val whitePage = IntArray(10_000) { if (it % 13 == 0) rgb(20, 20, 20) else rgb(245, 245, 240) }
        assertEquals(ScanFilter.PHOTO, ScanEnhance.resolveAuto(whitePage, 40, whitePage.size / 40, card = true))
        assertEquals(ScanFilter.DOCUMENT_CLEAN, ScanEnhance.resolveAuto(whitePage, 40, whitePage.size / 40))
    }

    @Test fun gentleLevelsKeepTheCardColour() {
        val px = IntArray(1000) { rgb(235, 195, 25) }
        io.github.karlagathon.signumpdf.scan.ScanLooks.autoLevels(px)
        val c = px[0]
        assertTrue("yellow stays yellow", ((c shr 16) and 255) > 200 && (c and 255) < 90)
    }

    @Test fun separatedSignaturePartsAreMergedIntoOne() {
        val merged = SigDetect.merge(listOf(intArrayOf(10, 50, 80, 80), intArrayOf(95, 52, 200, 82), intArrayOf(10, 200, 300, 230)))
        assertEquals(2, merged.size)
        assertTrue(merged.any { it[0] == 10 && it[2] == 200 })
    }

    @Test fun printedTitleIsNotTakenForHandwriting() {
        val w = 300; val h = 60
        val px = IntArray(w * h) { -1 }
        // block capitals on one strict line (a printed title)
        for (x in 10 until 290) if ((x / 6) % 2 == 0) for (y in 20 until 40) px[y * w + x] = rgb(20, 20, 20)
        assertFalse(SigDetect.looksHandwritten(px, w, intArrayOf(5, 10, 295, 50)))
        // a wavy handwritten line
        val hand = IntArray(w * h) { -1 }
        for (x in 10 until 290) { val y = 30 + (15 * sin(x / 7.0)).toInt(); hand[y * w + x] = rgb(20, 20, 120); hand[(y + 1) * w + x] = rgb(20, 20, 120) }
        assertTrue(SigDetect.looksHandwritten(hand, w, intArrayOf(5, 10, 295, 50)))
    }

    @Test fun scannedFormBlanksAreAdvisoryAndSkipWrittenPages() {
        val page = "Antrag\nName: ____________\nDatum ..........\nUnterschrift: __________\nHinweis: bitte lesen"
        val found = FormCheck.scannedBlanks(listOf(page, page), written = setOf(1))
        assertEquals(listOf("Name", "Datum", "Unterschrift"), found.map { it.label })
        assertTrue(found.all { it.page == 0 })
    }

    @Test fun versionsKeepOnlyTheNewest() {
        val d = java.nio.file.Files.createTempDirectory("v").toFile()
        for (t in 1..8) java.io.File(d, "${1000 + t}.pdf").writeText("%PDF-$t")
        io.github.karlagathon.signumpdf.data.Versions.prune(d, 5)
        assertEquals((1004..1008).map { "$it.pdf" }.toSet(), d.list()!!.toSet())
    }

    @Test fun bentBookPageIsStraightenedFlatPageUntouched() {
        val w = 120; val h = 100
        val flat = IntArray(w * h) { rgb(240, 240, 235) }
        assertTrue(BookFlatten.flatten(flat, w, h).contentEquals(flat))
        // the paper starts lower in the middle columns (a bend), dark table above
        val bent = IntArray(w * h) { i -> val x = i % w; val y = i / w; val top = (8 * sin(Math.PI * x / w)).toInt(); if (y < top) rgb(40, 30, 20) else rgb(240, 240, 235) }
        val out = BookFlatten.flatten(bent, w, h)
        val dark = (0 until w).count { x -> ((out[x] shr 8) and 255) < 100 }
        assertTrue("no table left on the top row, $dark", dark < w / 10)
    }

    @Test fun fingerInTheMarginIsPaintedWithPaper() {
        val w = 200; val h = 50
        val px = IntArray(w * h) { i -> val x = i % w; if (x < 8) rgb(215, 160, 130) else rgb(245, 245, 240) }
        val out = BookFlatten.cleanFingers(px, w, h)
        assertFalse(BookFlatten.isSkin(out[3]))
        assertEquals(px[100], out[100])
    }
}
