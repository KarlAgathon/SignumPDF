package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.karlagathon.signumpdf.scan.DocCornerModel
import io.github.karlagathon.signumpdf.scan.PageTurnCapture
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.random.Random

/**
 * 1.2.8 — the on-device corner model on the device runtime (ONNX Runtime), synthetic scenes only (no real ID data):
 * a card at an angle on a red patterned cover, a card on grey textured fabric, a grey card on white, and empty
 * backgrounds (no document must be reported). Corners within 3 % of the true ones.
 */
@RunWith(AndroidJUnit4::class)
class Release128ScannerModelTest {
    private val w = 720; private val h = 960

    private fun scene(bg: String, quad: List<Pair<Float, Float>>?, card: Int, seed: Int = 7): IntArray {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = Random(seed)
        when (bg) {
            "red" -> { c.drawColor(Color.rgb(190, 50, 50))
                repeat(8) { p.color = Color.rgb(120 + rnd.nextInt(60), 30, 40)
                    c.drawPath(Path().apply { moveTo(rnd.nextInt(w).toFloat(), rnd.nextInt(h).toFloat())
                        lineTo(rnd.nextInt(w).toFloat(), rnd.nextInt(h).toFloat()); lineTo(rnd.nextInt(w).toFloat(), rnd.nextInt(h).toFloat()); close() }, p) } }
            "grey" -> { val px = IntArray(w * h) { val v = (110 + rnd.nextInt(-30, 30)).coerceIn(0, 255); Color.rgb(v, v, v) }
                bmp.setPixels(px, 0, w, 0, 0, w, h) }
            else -> c.drawColor(Color.rgb(236, 236, 232))
        }
        if (quad != null) {
            p.color = card
            c.drawPath(Path().apply { moveTo(quad[0].first, quad[0].second); quad.drop(1).forEach { lineTo(it.first, it.second) }; close() }, p)
            p.color = Color.rgb(40, 40, 60); p.strokeWidth = 3f
            for (k in 1..6) { val t = 0.1f + 0.13f * k
                val ax = quad[0].first + (quad[3].first - quad[0].first) * t; val ay = quad[0].second + (quad[3].second - quad[0].second) * t
                val bx = quad[1].first + (quad[2].first - quad[1].first) * t; val by = quad[1].second + (quad[2].second - quad[1].second) * t
                c.drawLine(ax + (bx - ax) * 0.45f, ay + (by - ay) * 0.45f, ax + (bx - ax) * 0.9f, ay + (by - ay) * 0.9f, p) }
        }
        return IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h); bmp.recycle() }
    }

    private fun check(bg: String, quad: List<Pair<Float, Float>>, card: Int) {
        val r = DocCornerModel.detect(scene(bg, quad, card), w, h)
        assertNotNull("model runs on the device ($bg)", r)
        val q = DocCornerModel.usable(r)
        assertNotNull("document found ($bg, score ${r!!.score})", q)
        val err = (0 until 4).maxOf { maxOf(abs(q!![2 * it] - quad[it].first / w), abs(q[2 * it + 1] - quad[it].second / h)) }
        assertTrue("corners within 3 % ($bg: $err)", err < 0.03f)
    }

    @Test fun cardAtAnAngleOnARedPatternedCover() =
        check("red", listOf(180f to 500f, 560f to 490f, 600f to 760f, 150f to 780f), Color.rgb(200, 215, 230))

    @Test fun cardOnGreyTexturedFabric() =
        check("grey", listOf(120f to 420f, 600f to 430f, 590f to 730f, 110f to 720f), Color.rgb(205, 220, 235))

    @Test fun greyCardOnWhite() =
        check("white", listOf(160f to 400f, 560f to 420f, 540f to 690f, 150f to 670f), Color.rgb(170, 175, 180))

    @Test fun pageAtAStrongAngle() =
        check("grey", listOf(240f to 300f, 520f to 330f, 560f to 700f, 200f to 680f), Color.rgb(240, 240, 240))

    @Test fun emptyBackgroundsReportNoDocument() {
        for (bg in listOf("red", "grey", "white")) assertNull(bg, DocCornerModel.usable(DocCornerModel.detect(scene(bg, null, 0, 11), w, h)))
    }

    @Test fun theBackMustDifferFromTheFront() {
        val front = IntArray(192) { (it % 12) * 6 - 30 }
        assertTrue(!PageTurnCapture.clearlyDifferent(front, front.copyOf()))
        assertTrue(!PageTurnCapture.clearlyDifferent(front, IntArray(192) { front[it] + if (it % 7 == 0) 25 else 2 }))
        assertTrue(PageTurnCapture.clearlyDifferent(front, IntArray(192) { 40 - (it / 12) * 5 }))
    }
}
