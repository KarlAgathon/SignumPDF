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

    /** Finds the document's corners (see [QuadDetector]); null when nothing plausible is found. */
    fun detect(bmp: Bitmap, kind: QuadDetector.Kind = QuadDetector.Kind.DOCUMENT): FloatArray? {
        val s = 1000f / max(bmp.width, bmp.height)
        val w = max(8, (bmp.width * s).roundToInt()); val h = max(8, (bmp.height * s).roundToInt())
        val small = Bitmap.createScaledBitmap(bmp, w, h, true)
        val px = IntArray(w * h); small.getPixels(px, 0, w, 0, 0, w, h)
        if (small !== bmp) small.recycle()
        return QuadDetector.findPrecise(QuadDetector.luminance(px), w, h, kind)?.quad
    }

    /** Applies a [ScanFilter] to a bitmap (returns a new bitmap, or the same one for ORIGINAL). */
    fun filter(bmp: Bitmap, f: ScanFilter): Bitmap {
        if (f == ScanFilter.ORIGINAL) return bmp
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h); bmp.getPixels(px, 0, w, 0, 0, w, h)
        val out = ScanEnhance.apply(px, w, h, f)
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }
}
