package io.github.karlagathon.signumpdf.sign

import kotlin.math.max
import kotlin.math.min

/**
 * Next update: "a signature was found on this scan — save it to your signatures?" (always asked, never automatic).
 *
 * Kept deliberately careful so it does not ask about every printed line:
 * - documents: only pen-coloured ink (blue / violet, the usual signing pens) that forms one handwriting-like block;
 * - ID cards: the handwriting-like block in the lower part of the card, where cards carry the holder's signature.
 * Returns the block (left, top, right, bottom in pixels) or null.
 */
object SigDetect {
    fun find(px: IntArray, w: Int, h: Int, idCard: Boolean): IntArray? {
        if (w < 40 || h < 40 || px.size != w * h) return null
        return if (idCard) cardSignature(px, w, h) else penSignature(px, w, h)
    }

    /** blue / violet ballpoint or gel ink, clearly different from black print */
    internal fun isPen(c: Int): Boolean {
        val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
        val l = (r * 299 + g * 587 + b * 114) / 1000
        return l < 190 && b - max(r, g) >= 28
    }

    private fun penSignature(px: IntArray, w: Int, h: Int): IntArray? {
        var pen = 0
        val masked = IntArray(px.size) { if (isPen(px[it])) { pen++; px[it] } else -1 }
        // too little pen ink (a stamp dot) or a whole coloured page (a photo, a form printed in blue)
        if (pen < w * h / 4000 || pen > w * h / 12) return null
        val box = SigExtract.candidates(masked, w, h, 1).firstOrNull() ?: return null
        return box.takeIf { looksHandwritten(masked, w, it) }
    }

    private fun cardSignature(px: IntArray, w: Int, h: Int): IntArray? {
        val top = (h * 0.55f).toInt()
        val sub = IntArray(w * (h - top)) { px[(top + it / w) * w + it % w] }
        val hits = SigExtract.candidates(sub, w, h - top, 4)
            .filter { looksHandwritten(sub, w, it) }
            .maxByOrNull { (it[2] - it[0]) * (it[3] - it[1]) } ?: return null
        return intArrayOf(hits[0], hits[1] + top, hits[2], hits[3] + top)
    }

    /**
     * Handwriting vs. print inside a block: a signature is wide, not too dense, and its ink does not sit on one
     * strict baseline — the lowest ink of each column wanders much more than with printed letters.
     */
    internal fun looksHandwritten(px: IntArray, w: Int, box: IntArray): Boolean {
        val l = box[0]; val t = box[1]; val r = box[2]; val b = box[3]
        val bw = r - l; val bh = b - t
        if (bw < 24 || bh < 8 || bw < bh * 1.4f) return false
        var ink = 0
        val bottoms = ArrayList<Int>()
        for (x in l until r) {
            var low = -1
            for (y in t until b) {
                val c = px[y * w + x]
                val lum = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000
                if (c != -1 && lum < 150) { ink++; low = y }
            }
            if (low >= 0) bottoms += low
        }
        val density = ink.toFloat() / (bw * bh)
        if (density < 0.02f || density > 0.30f || bottoms.size < bw / 4) return false
        bottoms.sort()
        val spread = (bottoms[bottoms.size * 9 / 10] - bottoms[bottoms.size / 10]).toFloat() / bh
        return spread > 0.28f
    }

    /** the block grown a little, so the save screen starts with the whole signature */
    fun padded(box: IntArray, w: Int, h: Int): IntArray {
        val px = (box[2] - box[0]) / 8; val py = (box[3] - box[1]) / 4
        return intArrayOf(max(0, box[0] - px), max(0, box[1] - py), min(w, box[2] + px), min(h, box[3] + py))
    }
}
