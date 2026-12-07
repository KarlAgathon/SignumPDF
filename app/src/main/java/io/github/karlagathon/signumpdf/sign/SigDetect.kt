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

    /**
     * 1.2.6 G01/G02 — one ranking for both paths (scan suggestion and "Signature from a document"): candidate blocks
     * from [SigExtract.candidates], nearby pieces merged into one signature (a separated first name, dots, accents),
     * handwriting before print, pen colour and (on cards) the lower part preferred. Boxes in pixels (l, t, r, b).
     */
    fun rank(px: IntArray, w: Int, h: Int, idCard: Boolean = false, limit: Int = 4): List<IntArray> {
        if (w < 40 || h < 40 || px.size != w * h) return emptyList()
        val merged = merge(SigExtract.candidates(px, w, h, 14))
        fun score(b: IntArray): Float {
            val hand = handwriting(px, w, b)
            var sc = hand
            val penShare = penShare(px, w, b)
            if (penShare > 0.25f) sc += 0.6f
            if (idCard && (b[1] + b[3]) / 2 > h * 0.5f) sc += 0.3f
            sc += 0.15f * ((b[2] - b[0]).toFloat() / w).coerceAtMost(0.6f)
            return sc
        }
        return merged.map { it to score(it) }.filter { it.second > 0.15f }.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    /** joins blocks on the same line that are close together (one signature written in two or three parts) */
    internal fun merge(boxes: List<IntArray>): List<IntArray> {
        val out = boxes.map { it.copyOf() }.toMutableList()
        var changed = true
        while (changed) {
            changed = false
            loop@ for (i in out.indices) for (j in i + 1 until out.size) {
                val a = out[i]; val b = out[j]
                val ha = a[3] - a[1]; val hb = b[3] - b[1]
                val overlap = minOf(a[3], b[3]) - maxOf(a[1], b[1])
                val gap = maxOf(a[0], b[0]) - minOf(a[2], b[2])
                if (overlap > 0.4f * minOf(ha, hb) && gap < 1.6f * maxOf(ha, hb)) {
                    out[i] = intArrayOf(minOf(a[0], b[0]), minOf(a[1], b[1]), maxOf(a[2], b[2]), maxOf(a[3], b[3]))
                    out.removeAt(j); changed = true; break@loop
                }
            }
        }
        return out
    }

    private fun penShare(px: IntArray, w: Int, b: IntArray): Float {
        var ink = 0; var pen = 0
        for (y in b[1] until b[3]) for (x in b[0] until b[2]) {
            val c = px[y * w + x]
            val l = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000
            if (l < 160) { ink++; if (isPen(c)) pen++ }
        }
        return if (ink == 0) 0f else pen.toFloat() / ink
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
        val box = merge(SigExtract.candidates(masked, w, h, 6)).maxByOrNull { (it[2] - it[0]) * (it[3] - it[1]) } ?: return null
        return box.takeIf { looksHandwritten(masked, w, it) }
    }

    private fun cardSignature(px: IntArray, w: Int, h: Int): IntArray? =
        rank(px, w, h, idCard = true, limit = 1).firstOrNull()?.takeIf { looksHandwritten(px, w, it) }

    /**
     * Handwriting vs. print inside a block: a signature is wide, not too dense, and its ink does not sit on one
     * strict baseline — the lowest ink of each column wanders much more than with printed letters.
     */
    internal fun looksHandwritten(px: IntArray, w: Int, box: IntArray): Boolean = handwriting(px, w, box) >= 0.30f

    /**
     * 0..1: how much the block looks handwritten. Printed words (titles, names, numbers) have both a strict baseline
     * and a strict top line (cap / x-height); handwriting wanders on at least one of them.
     */
    internal fun handwriting(px: IntArray, w: Int, box: IntArray): Float {
        val l = box[0]; val t = box[1]; val r = box[2]; val b = box[3]
        val bw = r - l; val bh = b - t
        if (bw < 24 || bh < 8 || bw < bh * 1.2f) return 0f
        var ink = 0
        val bottoms = ArrayList<Int>(); val tops = ArrayList<Int>()
        for (x in l until r) {
            var low = -1; var high = -1
            for (y in t until b) {
                val c = px[y * w + x]
                val lum = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000
                if (c != -1 && lum < 150) { ink++; low = y; if (high < 0) high = y }
            }
            if (low >= 0) { bottoms += low; tops += high }
        }
        val density = ink.toFloat() / (bw * bh)
        if (density < 0.015f || density > 0.32f || bottoms.size < bw / 5) return 0f
        bottoms.sort(); tops.sort()
        val sb = (bottoms[bottoms.size * 9 / 10] - bottoms[bottoms.size / 10]).toFloat() / bh
        val st = (tops[tops.size * 9 / 10] - tops[tops.size / 10]).toFloat() / bh
        return ((sb + st) / 2f * 1.4f).coerceIn(0f, 1f)
    }

    @Suppress("unused")
    private fun legacyHandwritten(px: IntArray, w: Int, box: IntArray): Boolean {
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
