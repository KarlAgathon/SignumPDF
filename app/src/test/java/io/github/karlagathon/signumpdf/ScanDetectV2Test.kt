package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.QuadDetector
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Edge detection 1.1.1 on synthetic photos: textured backgrounds (knitted blanket, checked cloth, carpet),
 * low contrast desk, wood, shadow, ID card, page cut by the frame, whiteboard, and empty backgrounds that
 * must NOT be reported as a document. Same scenes as used to develop the algorithm.
 * (Synthetic pictures cannot replace tests with a real phone camera.)
 */
class ScanDetectV2Test {
    private val W = 600; private val H = 800
    private val doc = floatArrayOf(140f, 120f, 470f, 100f, 500f, 600f, 130f, 620f)
    // an ID card held as the camera screen asks: filling a good part of the picture
    private val card = floatArrayOf(90f, 300f, 510f, 265f, 525f, 530f, 98f, 565f)
    // a small card far away: may stay undetected (then the corners are set by hand), but never a wrong polygon
    private val smallCard = floatArrayOf(180f, 300f, 420f, 280f, 430f, 430f, 185f, 450f)
    private val cut = floatArrayOf(80f, -30f, 560f, -10f, 540f, 640f, 60f, 660f)
    private val board = floatArrayOf(30f, 60f, 580f, 50f, 590f, 700f, 20f, 720f)

    private fun inside(x: Float, y: Float, q: FloatArray): Boolean {
        var sign = 0
        for (i in 0 until 4) {
            val ax = q[i * 2]; val ay = q[i * 2 + 1]; val bx = q[(i + 1) % 4 * 2]; val by = q[(i + 1) % 4 * 2 + 1]
            val c = (bx - ax) * (y - ay) - (by - ay) * (x - ax)
            val s = if (c >= 0) 1 else -1
            if (sign == 0) sign = s else if (s != sign) return false
        }
        return true
    }

    private fun texture(kind: String, seed: Long): FloatArray {
        val r = java.util.Random(seed)
        val t = FloatArray(W * H)
        for (y in 0 until H) for (x in 0 until W) {
            val v = when (kind) {
                "knit" -> 128 + 35 * sin((x + y) * 0.55) * sin((x - y) * 0.45) + 25 * sin(y * 0.05 + sin(x * 0.02) * 3) + r.nextGaussian() * 18
                "plaid" -> 150 + 40.0 * ((x / 18) % 2) - 30.0 * ((y / 24) % 2) + r.nextGaussian() * 15
                "wood" -> 90 + 20 * sin(x * 0.08 + sin(y * 0.01) * 4) + r.nextGaussian() * 5
                "desk" -> 205 + r.nextGaussian() * 3
                else -> 120 + r.nextGaussian() * 40          // carpet (blurred below)
            }
            t[y * W + x] = v.toFloat()
        }
        return if (kind == "carpet") blur(t, 1) else t
    }

    private fun blur(a: FloatArray, r: Int): FloatArray {
        val o = FloatArray(a.size)
        for (y in 0 until H) for (x in 0 until W) {
            var s = 0f; var n = 0
            for (dy in -r..r) for (dx in -r..r) { val xx = x + dx; val yy = y + dy; if (xx in 0 until W && yy in 0 until H) { s += a[yy * W + xx]; n++ } }
            o[y * W + x] = s / n
        }
        return o
    }

    /** paper with three columns of "text" lines, optional shadow, mild blur */
    private fun scene(bg: String, q: FloatArray?, paper: Float = 228f, shadow: Boolean = false, seed: Long = 1): IntArray {
        val g = texture(bg, seed)
        if (q != null) {
            val r = java.util.Random(3)
            for (y in 0 until H) for (x in 0 until W) if (inside(x + 0f, y + 0f, q)) g[y * W + x] = paper + r.nextGaussian().toFloat() * 3
            for (k in 4 until 36) {
                val t = k / 40f
                val lx = q[0] + (q[6] - q[0]) * t; val ly = q[1] + (q[7] - q[1]) * t
                val rx = q[2] + (q[4] - q[2]) * t; val ry = q[3] + (q[5] - q[3]) * t
                for (s in 0 until 3) {
                    val a = 0.08f + s * 0.3f; val b = a + 0.22f * r.nextFloat()
                    val n = 200
                    for (i in 0..n) {
                        val u = a + (b - a) * i / n
                        val px = lx + (rx - lx) * u; val py = ly + (ry - ly) * u
                        for (oy in -1..1) for (ox in -1..1) { val xx = (px + ox).toInt(); val yy = (py + oy).toInt(); if (xx in 0 until W && yy in 0 until H) g[yy * W + xx] = 50f }
                    }
                }
            }
        }
        if (shadow) for (y in 0 until H) for (x in 0 until W) g[y * W + x] *= 0.55f + 0.45f * ((x + y) / 900f).coerceIn(0f, 1f)
        val b = blur(g, 1)
        return IntArray(W * H) { b[it].toInt().coerceIn(0, 255) }
    }

    private fun err(got: FloatArray, q: FloatArray): Float =
        (0 until 4).maxOf { i -> hypot(got[i * 2] - (q[i * 2] / W).coerceIn(0f, 1f), got[i * 2 + 1] - (q[i * 2 + 1] / H).coerceIn(0f, 1f)) }

    private fun check(name: String, bg: String, q: FloatArray, kind: QuadDetector.Kind = QuadDetector.Kind.DOCUMENT, paper: Float = 228f, shadow: Boolean = false) {
        val g = scene(bg, q, paper, shadow)
        val t0 = System.nanoTime()
        val hit = QuadDetector.find(g, W, H, kind)
        val ms = (System.nanoTime() - t0) / 1_000_000
        println("$name: ${hit?.quad?.let { err(it, q) }} conf=${hit?.confidence} ${ms}ms")
        var dbg = ""
        QuadDetector.debug = { dbg = it }
        val any = QuadDetector.find(g, W, H, kind, minConf = 0f)
        QuadDetector.debug = null
        assertTrue("$name not found (best without threshold: conf=${any?.confidence} err=${any?.quad?.let { err(it, q) }}, ${ms} ms; $dbg)", hit != null)
        assertTrue("$name corners off: ${err(hit!!.quad, q)}", err(hit.quad, q) < 0.04f)
    }

    @Test fun pageOnKnittedBlanket() = check("doc_knit", "knit", doc)
    @Test fun pageOnCheckedCloth() = check("doc_plaid", "plaid", doc, paper = 235f)
    @Test fun pageOnCarpet() = check("doc_carpet", "carpet", doc, paper = 230f)
    @Test fun pageOnLightDeskLowContrast() = check("doc_desk", "desk", doc, paper = 226f)
    @Test fun pageOnWood() = check("doc_wood", "wood", doc)
    @Test fun pageWithShadowOnBlanket() = check("doc_shadow", "knit", doc, shadow = true)
    @Test fun idCardOnBlanket() = check("card_knit", "knit", card, QuadDetector.Kind.CARD, paper = 225f)
    @Test fun idCardOnCarpet() = check("card_carpet", "carpet", card, QuadDetector.Kind.CARD, paper = 230f)
    @Test fun smallCardIsRightOrNothing() {
        for ((bg, paper) in listOf("knit" to 225f, "carpet" to 230f)) {
            val g = scene(bg, smallCard, paper)
            val hit = QuadDetector.find(g, W, H, QuadDetector.Kind.CARD)
            if (hit != null) assertTrue("$bg small card wrong polygon ${err(hit.quad, smallCard)}", err(hit.quad, smallCard) < 0.04f)
        }
    }
    @Test fun pageCutByTheFrame() = check("doc_cut", "knit", cut)
    @Test fun whiteboard() = check("board", "wood", board, paper = 235f)

    private var maxEmpty = 0f
    @Test fun emptyBackgroundsAreNotDocuments() {
        for (bg in listOf("knit", "plaid", "carpet", "desk", "wood")) for (seed in 1L..3L) {
            val g = scene(bg, null, seed = seed * 13)
            for (k in listOf(QuadDetector.Kind.DOCUMENT, QuadDetector.Kind.CARD)) {
                val hit = QuadDetector.find(g, W, H, k)
                assertNull("$bg/$seed/$k reported a document (conf ${hit?.confidence})", hit)
                maxEmpty = maxOf(maxEmpty, QuadDetector.find(g, W, H, k, minConf = 0f)?.confidence ?: 0f)
            }
        }
        System.err.println("max confidence on empty backgrounds: $maxEmpty")
        assertTrue("empty max $maxEmpty", maxEmpty < 0.30f)
    }

    @Test fun rotatedAndSmallerPages() {
        // a few tilted pages at different places, on all backgrounds
        var ok = 0; var n = 0
        val r = java.util.Random(42)
        for (bg in listOf("knit", "plaid", "carpet", "wood", "desk")) repeat(3) {
            val w = 260f + r.nextFloat() * 120f; val h = w * 1.414f
            val cx = 300f + (r.nextFloat() - 0.5f) * 80f; val cy = 400f + (r.nextFloat() - 0.5f) * 100f
            val a = Math.toRadians((r.nextFloat() - 0.5) * 40)
            val q = FloatArray(8)
            listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f).forEachIndexed { i, (sx, sy) ->
                val x = sx * w / 2; val y = sy * h / 2
                q[i * 2] = (cx + x * cos(a) - y * sin(a)).toFloat(); q[i * 2 + 1] = (cy + x * sin(a) + y * cos(a)).toFloat()
            }
            val hit = QuadDetector.find(scene(bg, q, paper = 215f + r.nextFloat() * 25f, seed = r.nextInt(999).toLong()), W, H)
            n++
            if (hit != null && err(hit.quad, q) < 0.04f) ok++
            // never a wrong frame: either right or nothing
            if (hit != null) assertTrue("$bg wrong polygon ${err(hit.quad, q)}", err(hit.quad, q) < 0.08f)
        }
        println("rotated: $ok / $n")
        assertTrue("only $ok of $n found", ok >= n * 0.7)
    }
}
