package io.github.karlagathon.signumpdf.scan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Document corners as normalized coordinates (0..1) in the order top-left, top-right, bottom-right,
 * bottom-left: [x0,y0, x1,y1, x2,y2, x3,y3].
 */
object Perspective {
    val FULL = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)

    /** Warps the quadrilateral to an upright rectangle (perspective correction). */
    fun warp(src: Bitmap, q: FloatArray): Bitmap {
        if (q.contentEquals(FULL)) return src
        val p = FloatArray(8) { i -> q[i] * if (i % 2 == 0) src.width else src.height }
        val w = max(hypot(p[2] - p[0], p[3] - p[1]), hypot(p[4] - p[6], p[5] - p[7])).roundToInt().coerceIn(16, 6000)
        val h = max(hypot(p[6] - p[0], p[7] - p[1]), hypot(p[4] - p[2], p[5] - p[3])).roundToInt().coerceIn(16, 8000)
        val m = Matrix()
        if (!m.setPolyToPoly(p, 0, floatArrayOf(0f, 0f, w.toFloat(), 0f, w.toFloat(), h.toFloat(), 0f, h.toFloat()), 0, 4)) return src
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    /**
     * Finds a light document on a darker background: Otsu threshold on a small grayscale copy, the largest
     * bright connected region, then its extreme corner points. Returns null when no plausible page is found
     * (the user then adjusts the corners by hand).
     */
    fun detect(bmp: Bitmap): FloatArray? {
        val s = 160f / max(bmp.width, bmp.height)
        val w = max(8, (bmp.width * s).roundToInt()); val h = max(8, (bmp.height * s).roundToInt())
        val small = Bitmap.createScaledBitmap(bmp, w, h, true)
        val px = IntArray(w * h); small.getPixels(px, 0, w, 0, 0, w, h)
        val gray = IntArray(px.size) { i -> val c = px[i]; (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000 }
        val hist = IntArray(256); gray.forEach { hist[it]++ }
        // Otsu
        val total = gray.size; var sum = 0.0; for (i in 0..255) sum += i * hist[i].toDouble()
        var sumB = 0.0; var wB = 0; var best = 0.0; var thr = 128
        for (t in 0..255) {
            wB += hist[t]; if (wB == 0) continue
            val wF = total - wB; if (wF == 0) break
            sumB += t * hist[t].toDouble()
            val mB = sumB / wB; val mF = (sum - sumB) / wF
            val between = wB.toDouble() * wF * (mB - mF) * (mB - mF)
            if (between > best) { best = between; thr = t }
        }
        // largest bright 4-connected component
        val label = IntArray(total) { -1 }
        var bestLabel = -1; var bestSize = 0; var cur = 0
        val stack = IntArray(total)
        for (start in 0 until total) {
            if (gray[start] <= thr || label[start] != -1) continue
            var sp = 0; stack[sp++] = start; label[start] = cur; var size = 0
            while (sp > 0) {
                val i = stack[--sp]; size++
                val x = i % w; val y = i / w
                fun push(j: Int) { if (gray[j] > thr && label[j] == -1) { label[j] = cur; stack[sp++] = j } }
                if (x > 0) push(i - 1); if (x < w - 1) push(i + 1); if (y > 0) push(i - w); if (y < h - 1) push(i + w)
            }
            if (size > bestSize) { bestSize = size; bestLabel = cur }
            cur++
        }
        if (bestLabel < 0) return null
        val frac = bestSize.toFloat() / total
        if (frac < 0.15f || frac > 0.97f) return null
        var tl = 0; var tr = 0; var br = 0; var bl = 0
        var vTl = Int.MAX_VALUE; var vBr = Int.MIN_VALUE; var vTr = Int.MIN_VALUE; var vBl = Int.MAX_VALUE
        for (i in 0 until total) {
            if (label[i] != bestLabel) continue
            val x = i % w; val y = i / w
            if (x + y < vTl) { vTl = x + y; tl = i }
            if (x + y > vBr) { vBr = x + y; br = i }
            if (x - y > vTr) { vTr = x - y; tr = i }
            if (x - y < vBl) { vBl = x - y; bl = i }
        }
        fun n(i: Int) = floatArrayOf(((i % w) + 0.5f) / w, ((i / w) + 0.5f) / h)
        val r = n(tl) + n(tr) + n(br) + n(bl)
        return FloatArray(8) { r[it].coerceIn(0f, 1f) }
    }
}
