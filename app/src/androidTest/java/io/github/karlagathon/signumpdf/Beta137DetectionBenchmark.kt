package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.karlagathon.signumpdf.scan.CardBoundary
import io.github.karlagathon.signumpdf.scan.FairScanModel
import io.github.karlagathon.signumpdf.scan.OpenCvScanner
import io.github.karlagathon.signumpdf.scan.QuadDetector
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

/**
 * 1.3.7 beta, Master 26 P0-A — baseline of the real live pipeline (OpenCV + FairScan mask, one analysis frame
 * 720 × 960) on synthetic scenes with known corners. Reports counts only (logcat tag SignumBench); it does not fail
 * on quality, it records it. Fictional documents only.
 */
@RunWith(AndroidJUnit4::class)
class Beta137DetectionBenchmark {
    private val w = 720
    private val h = 960
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext

    private fun surface(c: Canvas, kind: String, r: Random) {
        when (kind) {
            "white" -> { c.drawColor(Color.rgb(226, 226, 222)); val p = Paint().apply { color = Color.argb(30, 0, 0, 0) }
                c.drawRect(0f, h * 0.7f, w.toFloat(), h.toFloat(), p) }
            "wood" -> { c.drawColor(Color.rgb(150, 100, 60)); val p = Paint().apply { strokeWidth = 3f }
                for (y in 0 until h step 7) { p.color = Color.rgb(140 + r.nextInt(25), 92 + r.nextInt(15), 55); c.drawLine(0f, y.toFloat(), w.toFloat(), y + 20f * r.nextFloat(), p) } }
            "cloth" -> { c.drawColor(Color.rgb(205, 196, 182)); val p = Paint().apply { strokeWidth = 5f; color = Color.rgb(170, 160, 148) }
                for (y in 0 until h step 11) c.drawLine(0f, y.toFloat(), w.toFloat(), y.toFloat(), p)
                p.color = Color.rgb(225, 218, 206); for (x in 0 until w step 13) c.drawLine(x.toFloat(), 0f, x.toFloat(), h.toFloat(), p) }
            else -> c.drawColor(Color.rgb(45, 45, 48))
        }
    }

    private fun a4Page(r: Random): Bitmap {
        val b = Bitmap.createBitmap(840, 1188, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.drawColor(Color.rgb(247, 247, 244))
        val band = Paint().apply { color = Color.rgb(150 + r.nextInt(40), 190 + r.nextInt(30), 195 + r.nextInt(30)) }
        val top = 1188 * (0.1f + r.nextFloat() * 0.08f)
        c.drawRect(70f, top, 790f, top + 110f, band)                                   // coloured inner rectangle
        val line = Paint().apply { color = Color.rgb(70, 70, 70); strokeWidth = 2.5f }
        for (i in 0..6) c.drawLine(100f, 400f + i * 42, 720f, 400f + i * 42, line)
        for (x in 0..5) c.drawLine(100f + x * 124, 400f, 100f + x * 124, 652f, line)
        val text = Paint().apply { color = Color.rgb(40, 40, 40); textSize = 26f; isAntiAlias = true }
        for (i in 0..9) c.drawText("Lorem ipsum dolor sit amet 0123", 90f, 720f + i * 36, text)
        return b
    }

    private fun idCard(r: Random): Bitmap {
        val b = Bitmap.createBitmap(856, 540, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.drawColor(Color.rgb(232, 222, 224))
        c.drawRect(20f, 20f, 180f, 120f, Paint().apply { color = Color.rgb(40, 60, 170) })
        c.drawRect(40f, 170f, 240f, 450f, Paint().apply { color = Color.rgb(80, 72, 66) })
        val text = Paint().apply { color = Color.rgb(50, 50, 50); textSize = 34f; isAntiAlias = true }
        for (i in 0..6) c.drawText("SPECIMEN 12.34.56", 290f, 170f + i * 48, text)
        return b
    }

    /** returns the frame and the true corners (normalized, clockwise from top left) */
    private fun scene(surfaceKind: String, card: Boolean, tilt: Float, r: Random): Pair<IntArray, FloatArray> {
        val frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(frame)
        surface(c, surfaceKind, r)
        val doc = if (card) idCard(r) else a4Page(r)
        val scale = if (card) 0.55f + r.nextFloat() * 0.25f else 0.62f + r.nextFloat() * 0.2f
        val dw = w * scale; val dh = dw * doc.height / doc.width
        val cx = w / 2f + (r.nextFloat() - .5f) * 50; val cy = h / 2f + (r.nextFloat() - .5f) * 60
        val shrink = 1f - tilt / 120f                                     // far edge shorter (perspective)
        val dst = floatArrayOf(cx - dw / 2 * shrink, cy - dh / 2, cx + dw / 2 * shrink, cy - dh / 2,
            cx + dw / 2, cy + dh / 2, cx - dw / 2, cy + dh / 2)
        val m = Matrix(); m.setPolyToPoly(floatArrayOf(0f, 0f, doc.width.toFloat(), 0f, doc.width.toFloat(), doc.height.toFloat(), 0f, doc.height.toFloat()), 0, dst, 0, 4)
        c.save(); c.translate(4f, 6f); c.concat(m)
        c.drawRect(0f, 0f, doc.width.toFloat(), doc.height.toFloat(), Paint().apply { color = Color.argb(40, 0, 0, 0) })
        c.restore(); c.drawBitmap(doc, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        doc.recycle()
        val px = IntArray(w * h); frame.getPixels(px, 0, w, 0, 0, w, h); frame.recycle()
        val n = Random(r.nextInt())
        for (i in px.indices) { val d = n.nextInt(-4, 5); val p = px[i]
            px[i] = (((p shr 16 and 255) + d).coerceIn(0, 255) shl 16) or (((p shr 8 and 255) + d).coerceIn(0, 255) shl 8) or ((p and 255) + d).coerceIn(0, 255) }
        return px to FloatArray(8) { dst[it] / if (it % 2 == 0) (w - 1) else (h - 1) }
    }

    @Test fun baseline() {
        assertTrue(OpenCvScanner.initialize())
        FairScanModel(ctx.applicationContext).use { fair ->
            val lines = ArrayList<String>()
            for (card in listOf(false, true)) for (surfaceKind in listOf("white", "wood", "cloth", "dark")) {
                var good = 0; var wrong = 0; var none = 0; var inner = 0; var n = 0; var ms = 0L
                val r = Random(if (card) 7 else 3)
                for (tilt in listOf(0f, 15f, 30f)) repeat(4) {
                    val (px, truth) = scene(surfaceKind, card, tilt, r)
                    val t0 = System.nanoTime()
                    val mask = fair.mask(px, w, h)
                    val d = OpenCvScanner.analyze(QuadDetector.luminance(px), w, h, px,
                        if (card) OpenCvScanner.Profile.CARD else OpenCvScanner.Profile.DOCUMENT, mask)
                    ms += (System.nanoTime() - t0) / 1_000_000; n++
                    val q = d.corners
                    when {
                        q == null || d.ambiguous -> none++
                        CardBoundary.iou(q, truth) >= 0.9 -> good++
                        else -> { wrong++; if (CardBoundary.contains(truth, q)) inner++ }
                    }
                }
                lines += "${if (card) "ID card" else "A4 page"} on $surfaceKind: correct $good/$n, wrong $wrong/$n " +
                    "(inside the document $inner), none/ambiguous $none/$n, mean ${ms / n} ms"
            }
            lines.forEach { Log.i("SignumBench", it) }
            InstrumentationRegistry.getInstrumentation().sendStatus(77, android.os.Bundle().apply { putString("bench", lines.joinToString("\n")) })
        }
    }
}
