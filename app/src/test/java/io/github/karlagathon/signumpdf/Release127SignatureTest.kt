package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.sign.SigDetect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

/**
 * 1.2.7 — signature spotting on synthetic pages only (no real card or ID data): handwriting is found wherever it is
 * (paper, form table, grey card, white strip of a bank card, any pen colour), machine print never is.
 */
class Release127SignatureTest {
    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    private class Page(val w: Int, val h: Int, bg: Int) {
        val px = IntArray(w * h) { bg }
        fun fill(l: Int, t: Int, r: Int, b: Int, c: Int) { for (y in t until b) for (x in l until r) if (x in 0 until w && y in 0 until h) px[y * w + x] = c }
        fun dot(x: Int, y: Int, c: Int, r: Int = 1) = fill(x - r, y - r, x + r + 1, y + r + 1, c)
    }

    /** machine print: letters of one height on one strict baseline, regular spacing */
    private fun print(p: Page, x0: Int, base: Int, letters: Int, size: Int, c: Int) {
        var x = x0
        repeat(letters) { k ->
            val wide = size * 2 / 3
            // an "H"-like glyph: two stems and a bar, all of one height
            p.fill(x, base - size, x + 2, base, c); p.fill(x + wide - 2, base - size, x + wide, base, c)
            p.fill(x, base - size / 2 - 1, x + wide, base - size / 2 + 1, c)
            x += wide + size / 3 + (if (k % 5 == 4) size / 2 else 0)
        }
    }

    /** a handwritten signature: one joined, wandering stroke with loops of changing height */
    private fun signature(p: Page, x0: Int, y0: Int, len: Int, amp: Int, c: Int, seed: Int = 0) {
        var px = -1; var py = -1
        for (i in 0..len * 3) {
            val t = i / 3.0
            val x = x0 + t.toInt()
            val y = y0 + (amp * sin(t / (6.0 + seed)) * (0.6 + 0.4 * sin(t / 23.0 + seed))).toInt() + (t / 18).toInt() % 3
            if (px >= 0) {
                val steps = maxOf(1, kotlin.math.abs(y - py))
                for (s in 0..steps) p.dot(px + (x - px) * s / steps, py + (y - py) * s / steps, c)
            }
            px = x; py = y
        }
    }

    private fun inside(box: IntArray, l: Int, t: Int, r: Int, b: Int) =
        minOf(box[2], r) - maxOf(box[0], l) > (r - l) / 2 && minOf(box[3], b) - maxOf(box[1], t) > (b - t) / 3

    @Test fun printedPageOffersNoSignature() {
        val p = Page(800, 1000, rgb(250, 250, 248))
        for (line in 0 until 20) print(p, 60, 80 + line * 40, 28, 18, rgb(20, 20, 20))
        print(p, 60, 950, 10, 34, rgb(10, 10, 10))   // a big bold title
        assertTrue(SigDetect.findAll(p.px, p.w, p.h, idCard = false).isEmpty())
    }

    @Test fun everySignatureInAFormTableIsFound() {
        val p = Page(800, 1000, rgb(252, 252, 252))
        val black = rgb(15, 15, 15)
        // table rules
        for (row in 0..8) p.fill(80, 200 + row * 60, 720, 202 + row * 60, black)
        for (col in listOf(80, 260, 480, 720)) p.fill(col, 200, col + 2, 682, black)
        print(p, 90, 240, 8, 14, black); print(p, 270, 240, 9, 14, black); print(p, 490, 240, 9, 14, black)
        // three people signed in the middle column
        val rows = listOf(2, 3, 5)
        rows.forEachIndexed { k, row -> signature(p, 290, 200 + row * 60 + 30, 160, 14, rgb(20, 30, 110), k) }
        val found = SigDetect.findAll(p.px, p.w, p.h, idCard = false, limit = 6)
        assertEquals("one box per signature", 3, found.size)
        for (row in rows) assertTrue("row $row", found.any { inside(it, 290, 200 + row * 60 + 12, 450, 200 + row * 60 + 50) })
    }

    @Test fun signatureOnAGreyCardAndOnABankCardStripIsFound() {
        // ID-card-like: grey body, printed fields, a black signature bottom right
        val id = Page(860, 540, rgb(196, 198, 200))
        for (line in 0 until 6) print(id, 300, 120 + line * 40, 14, 16, rgb(30, 30, 30))
        id.fill(40, 90, 260, 380, rgb(120, 110, 105))                       // the photo
        signature(id, 520, 470, 260, 18, rgb(25, 25, 25))
        val a = SigDetect.find(id.px, id.w, id.h, idCard = true)
        assertTrue("ID card signature", a != null && inside(a, 520, 450, 780, 490))
        // bank card: grey card, white strip, blue pen
        val bank = Page(860, 540, rgb(150, 152, 155))
        bank.fill(30, 160, 600, 240, rgb(245, 245, 245))
        print(bank, 40, 300, 16, 22, rgb(20, 20, 20)); print(bank, 40, 400, 18, 26, rgb(230, 230, 230))
        signature(bank, 50, 200, 420, 20, rgb(40, 50, 170), 2)
        val b = SigDetect.find(bank.px, bank.w, bank.h, idCard = true)
        assertTrue("bank card strip signature", b != null && inside(b, 50, 180, 470, 220))
    }

    @Test fun labelPointsToTheSignatureAndPrintedHintsAreMasked() {
        val p = Page(900, 600, rgb(250, 250, 250))
        signature(p, 80, 150, 220, 16, rgb(20, 20, 20), 1)                  // a doodle top left
        signature(p, 560, 470, 240, 16, rgb(20, 20, 20), 3)                 // the real one, next to the label
        val label = intArrayOf(420, 460, 540, 480)
        print(p, 420, 480, 7, 16, rgb(20, 20, 20))
        val withLabel = SigDetect.findAll(p.px, p.w, p.h, idCard = false, hint = SigDetect.Hint(labels = listOf(label)))
        assertTrue("label wins", withLabel.isNotEmpty() && inside(withLabel[0], 560, 450, 800, 490))
        // what the text recognition reads as print is never offered
        val masked = SigDetect.findAll(p.px, p.w, p.h, idCard = false,
            hint = SigDetect.Hint(printed = listOf(intArrayOf(60, 120, 320, 180), intArrayOf(540, 440, 820, 500))))
        assertTrue(masked.isEmpty())
    }

    @Test fun twoPrintedTitleLinesJoinedByAnAccentAreStillPrint() {
        // 1.2.8: card header "REPUBLIKA … / REPUBLIC OF …" — two caps lines, a tall mark touching both
        val p = Page(1600, 1000, rgb(225, 232, 240))
        print(p, 500, 110, 18, 32, rgb(70, 80, 90)); print(p, 500, 160, 18, 32, rgb(70, 80, 90))
        p.fill(700, 80, 704, 150, rgb(70, 80, 90))
        assertTrue(SigDetect.findAll(p.px, p.w, p.h, idCard = true).isEmpty())
    }

    @Test fun signatureLabelsAreRecognisedInTheAppLanguages() {
        for (t in listOf("Potpis / Signature", "Unterschrift", "ПОТПИС", "Podpis", "Firma", "Aláírás", "İmza", "Semnătura", "Handtekening"))
            assertTrue(t, SigDetect.LABEL.containsMatchIn(t))
        assertTrue(!SigDetect.LABEL.containsMatchIn("Datum / Date"))
    }

    @Test fun tinyOrEmptyInputIsSafe() {
        assertNull(SigDetect.find(IntArray(10) { -1 }, 5, 2, idCard = false))
        assertTrue(SigDetect.findAll(IntArray(100 * 100) { -1 }, 100, 100, idCard = true).isEmpty())
    }
}
