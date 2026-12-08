package io.github.karlagathon.signumpdf

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.karlagathon.signumpdf.scan.CardBoundary
import io.github.karlagathon.signumpdf.scan.CardSides
import io.github.karlagathon.signumpdf.scan.OpenCvScanner
import io.github.karlagathon.signumpdf.scan.QuadDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 1.2.10 build 29 on the device's real OpenCV: a fictional pale card on a woven cloth (the owner's failing case,
 * re-created synthetically — no real document), the camera analysis frame size 720 × 960.
 */
@RunWith(AndroidJUnit4::class)
class Release1210b29ScannerTest {
    private val w = 720
    private val h = 960

    @Before fun init() { assertTrue(OpenCvScanner.initialize()) }

    private fun weave(x: Int, y: Int): Int {
        val v = sin(x / 18.0 * 2 * PI) * sin(y / 10.0 * 2 * PI)
        val block = if (((x / 108) + (y / 72)) % 2 == 0) 1.0 else 0.6
        val n = ((x * 73856093 xor y * 19349663) and 15) - 8
        val g = (200 + 40 * v * block + n).toInt().coerceIn(0, 255)
        return (g shl 16) or ((g - 6).coerceIn(0, 255) shl 8) or (g - 18).coerceIn(0, 255)
    }

    /** card 0.74 × frame width, ratio 85.6 : 54, turned by [angle]°; [back] = the other side; [flip] = 180° */
    private fun scene(angle: Double, back: Boolean, flip: Boolean = false, card: Boolean = true): Pair<IntArray, FloatArray> {
        val cw = w * 0.74; val ch = cw * 54 / 85.6; val cx = w / 2.0; val cy = h / 2.0 + 20
        val a = (angle + if (flip) 180.0 else 0.0) * PI / 180; val ca = cos(a); val sa = sin(a)
        val px = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val dx = x - cx; val dy = y - cy
            val u = (dx * ca + dy * sa) / cw + 0.5; val v = (-dx * sa + dy * ca) / ch + 0.5
            px[y * w + x] = if (!card || u !in 0.0..1.0 || v !in 0.0..1.0) weave(x, y) else {
                // pale pink-green card, like the owner's licence
                var r = (238 - 14 * u).toInt(); var g = (226 + 8 * u).toInt(); var b = (226 + 4 * u).toInt()
                if (!back) {
                    if (u < 0.2 && v < 0.2) { r = 40; g = 60; b = 170 }               // EU box touching the corner
                    if (u in 0.04..0.28 && v in 0.32..0.86) { r = 70; g = 62; b = 58 } // photo
                    if (u in 0.34..0.9 && ((v * 14).toInt() % 2 == 0) && v in 0.3..0.8) { r -= 120; g -= 120; b -= 120 }
                } else {
                    if ((v * 20).toInt() % 2 == 0 && u in 0.05..0.95) { r -= 60; g -= 60; b -= 60 } // table rows
                    if (u in 0.33..0.35 || u in 0.66..0.68) { r -= 80; g -= 80; b -= 80 }
                }
                (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
            }
        }
        val corners = FloatArray(8)
        val local = arrayOf(-0.5 to -0.5, 0.5 to -0.5, 0.5 to 0.5, -0.5 to 0.5)
        val pts = local.map { (u, v) -> val x = u * cw; val y = v * ch; (cx + x * ca - y * sa) to (cy + x * sa + y * ca) }
        val start = pts.indices.minBy { pts[it].first / w + pts[it].second / h }
        for (i in 0 until 4) { val p = pts[(start + i) % 4]; corners[2 * i] = (p.first / (w - 1)).toFloat(); corners[2 * i + 1] = (p.second / (h - 1)).toFloat() }
        return px to corners
    }

    private fun detect(px: IntArray) = OpenCvScanner.analyze(QuadDetector.luminance(px), w, h, px, OpenCvScanner.Profile.CARD)

    @Test fun paleCardOnClothIsFoundWhole() {
        for (angle in doubleArrayOf(0.0, 6.0, -9.0)) {
            val (px, truth) = scene(angle, back = false)
            val d = detect(px)
            assertNotNull("angle $angle: no outline", d.corners)
            val iou = CardBoundary.iou(d.corners!!, truth)
            assertTrue("angle $angle: outline overlaps the card only ${"%.2f".format(iou)}", iou >= 0.85)
        }
    }

    @Test fun emptyClothIsNoCard() {
        assertNull(detect(scene(0.0, back = false, card = false).first).corners)
    }

    @Test fun backAndFrontAreToldApart() {
        val front = detect(scene(4.0, back = false).first).scene
        val back = detect(scene(-3.0, back = true).first).scene
        val again = detect(scene(-5.0, back = false, flip = true).first).scene
        assertNotNull(front); assertNotNull(back); assertNotNull(again)
        assertEquals(CardSides.Verdict.OTHER_SIDE, CardSides.verdict(back, front))
        assertTrue("the same side turned by 180° must not be the back",
            CardSides.verdict(again, front) != CardSides.Verdict.OTHER_SIDE)
    }
}
