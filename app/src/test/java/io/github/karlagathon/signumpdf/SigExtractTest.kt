package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.sign.SigExtract
import org.junit.AfterClass
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 1.2.4 items 02 / 06 acceptance with synthetic data only: signatures drawn as anti-aliased polylines with a KNOWN
 * alpha mask over synthetic backgrounds (white, ruled, shadow, coloured paper, patterned card-like with printed text,
 * dark page) in blue / black / red ink and faint pencil. Measures foreground recall, background false positives and
 * halo on the extracted RGBA; writes all numbers to build/test-output/signature/METRICS.txt. Thresholds are stated
 * per case; difficult cases must at least be flagged (issues), never silently pass as clean.
 */
class SigExtractTest {
    companion object {
        private val lines = StringBuilder()
        @JvmStatic @AfterClass fun write() {
            File("build/test-output/signature").apply { mkdirs() }.resolve("METRICS.txt").writeText(
                "case | recall(GT>0.5) | bg false positives | dot recall | max halo (lum above ink) | issues\n$lines")
        }
    }

    private val W = 600; private val H = 260

    private class Rng(var s: Long) { fun next(): Float { s = (s * 6364136223846793005L + 1442695040888963407L); return ((s ushr 33) % 10000) / 10000f } }

    /** a synthetic "signature": a few connected loops + a separate dot; returns polylines in pixel space */
    private fun signature(seed: Long, scale: Float = 1f, ox: Float = 80f, oy: Float = 130f): List<List<Pair<Float, Float>>> {
        val r = Rng(seed)
        val main = ArrayList<Pair<Float, Float>>()
        var x = ox; val n = 260
        for (i in 0 until n) {
            val t = i / n.toFloat()
            x += 1.6f * scale
            val y = oy + scale * (38f * sin(t * 2 * PI.toFloat() * 3.3f) * (0.6f + 0.4f * r.next()) + 18f * cos(t * 2 * PI.toFloat() * 7f))
            main += x to y
        }
        val tail = (0 until 60).map { i -> val t = i / 60f; (ox + 40f * scale + 380f * scale * t) to (oy + 55f * scale + 6f * sin(t * 6f)) }
        val dot = listOf((ox + 300f * scale) to (oy - 60f * scale), (ox + 301.5f * scale) to (oy - 60f * scale))
        return listOf(main, tail, dot)
    }

    private fun distSeg(px: Float, py: Float, a: Pair<Float, Float>, b: Pair<Float, Float>): Float {
        val vx = b.first - a.first; val vy = b.second - a.second
        val l2 = vx * vx + vy * vy
        val t = if (l2 == 0f) 0f else (((px - a.first) * vx + (py - a.second) * vy) / l2).coerceIn(0f, 1f)
        val dx = px - (a.first + t * vx); val dy = py - (a.second + t * vy)
        return sqrt(dx * dx + dy * dy)
    }

    /** ground-truth coverage 0..1 of strokes with half width [hw] */
    private fun mask(strokes: List<List<Pair<Float, Float>>>, hw: Float): FloatArray {
        val m = FloatArray(W * H)
        for (s in strokes) for (k in 0 until s.size - 1) {
            val a = s[k]; val b = s[k + 1]
            val x0 = (min(a.first, b.first) - hw - 2).toInt().coerceAtLeast(0); val x1 = (max(a.first, b.first) + hw + 2).toInt().coerceAtMost(W - 1)
            val y0 = (min(a.second, b.second) - hw - 2).toInt().coerceAtLeast(0); val y1 = (max(a.second, b.second) + hw + 2).toInt().coerceAtMost(H - 1)
            for (y in y0..y1) for (x in x0..x1) {
                val c = (hw + 0.5f - distSeg(x + 0.5f, y + 0.5f, a, b)).coerceIn(0f, 1f)
                if (c > m[y * W + x]) m[y * W + x] = c
            }
        }
        return m
    }

    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    private fun background(kind: String, seed: Long): IntArray {
        val r = Rng(seed)
        return IntArray(W * H) { i ->
            val x = i % W; val y = i / W
            val n = ((r.next() - 0.5f) * 10).toInt()
            when (kind) {
                "white" -> rgb(246 + n, 246 + n, 244 + n)
                "ruled" -> if (y % 32 in 0..1) rgb(150 + n, 175 + n, 225 + n) else rgb(247 + n, 247 + n, 245 + n)
                "shadow" -> { val k = 0.55f + 0.45f * (x / W.toFloat()); rgb(((245 + n) * k).toInt(), ((244 + n) * k).toInt(), ((240 + n) * k).toInt()) }
                "yellow" -> rgb(250 + n, 240 + n, 190 + n)
                "pattern" -> {
                    // card-like guilloche in pale green / pink with blocks of printed text
                    val g = (sin(x * 0.11f + 4f * sin(y * 0.05f)) + 1f) * 0.5f
                    val p = (sin(y * 0.13f + 3f * sin(x * 0.04f)) + 1f) * 0.5f
                    var cr = 236 - (14 * g).toInt() + n; var cg = 244 - (6 * g).toInt() + n; var cb = 236 - (10 * p).toInt() + n
                    if (y in 20..34 && x in 30..420 && (x / 7) % 3 != 0) { cr = 70; cg = 70; cb = 80 }   // printed text line
                    if (y in 40..52 && x in 30..300 && (x / 6) % 4 != 0) { cr = 90; cg = 90; cb = 100 }
                    rgb(cr, cg, cb)
                }
                "dark" -> rgb(205 + n, 205 + n, 200 + n)
                "blank" -> rgb(246 + n, 246 + n, 244 + n)
                else -> error(kind)
            }
        }
    }

    private fun mix(a: Float, ink: Int, b: Int, sh: Int) = (a * ((ink shr sh) and 255) + (1 - a) * ((b shr sh) and 255)).toInt()

    private class Score(val recall: Float, val fp: Float, val dot: Float, val halo: Float, val res: SigExtract.Result)

    private fun run(name: String, bgKind: String, ink: Int, hw: Float, seed: Long, inkStrength: Float = 1f): Score {
        val strokes = signature(seed)
        val gt = mask(strokes, hw)
        val dotGt = mask(listOf(strokes[2]), hw)
        val bg = background(bgKind, seed + 7)
        val px = IntArray(W * H) { i ->
            val a = if (bgKind == "blank") 0f else gt[i] * inkStrength
            val b = bg[i]
            rgb(mix(a, ink, b, 16), mix(a, ink, b, 8), mix(a, ink, b, 0))
        }
        val res = SigExtract.extract(px, W, H)
        val pred = FloatArray(W * H) { (res.alpha[it].toInt() and 255) / 255f }
        var tp = 0; var pos = 0; var fp = 0; var neg = 0; var dTp = 0; var dPos = 0
        for (i in 0 until W * H) {
            if (gt[i] > 0.5f) { pos++; if (pred[i] > 0.5f) tp++ }
            if (gt[i] < 0.02f) { neg++; if (pred[i] > 0.5f) fp++ }
            if (dotGt[i] > 0.5f) { dPos++; if (pred[i] > 0.5f) dTp++ }
        }
        // halo: extracted colour of visible pixels must not be much lighter than the ink
        fun l(c: Int) = 0.299f * ((c shr 16) and 255) + 0.587f * ((c shr 8) and 255) + 0.114f * (c and 255)
        var halo = 0f
        for (c in res.argb) if ((c ushr 24) > 25) halo = max(halo, l(c) - l(ink))
        val s = Score(if (pos > 0) tp.toFloat() / pos else 1f, fp.toFloat() / max(1, neg), if (dPos > 0) dTp.toFloat() / dPos else 1f, halo, res)
        lines.append("%s | %.3f | %.4f | %.2f | %.0f | %s\n".format(name, s.recall, s.fp, s.dot, s.halo, res.issues.sorted().joinToString(",")))
        return s
    }

    private val BLUE = rgb(25, 45, 165); private val BLACK = rgb(22, 22, 26); private val RED = rgb(175, 25, 30); private val PENCIL = rgb(120, 120, 125)

    @Test fun blackInkOnWhitePaper() {
        val s = run("black/white", "white", BLACK, 1.6f, 1)
        assertTrue("recall ${s.recall}", s.recall > 0.95f); assertTrue("fp ${s.fp}", s.fp < 0.002f)
        assertTrue("dot ${s.dot}", s.dot > 0.8f); assertTrue("halo ${s.halo}", s.halo < 60f)
        assertTrue(s.res.issues.isEmpty() || s.res.issues == setOf(SigExtract.Issue.BLURRY))
    }

    @Test fun blueInkOnRuledPaperKeepsCrossingStrokes() {
        val s = run("blue/ruled", "ruled", BLUE, 1.5f, 2)
        assertTrue("recall ${s.recall}", s.recall > 0.85f); assertTrue("fp ${s.fp}", s.fp < 0.01f)
        assertTrue("dot ${s.dot}", s.dot > 0.7f)
    }

    @Test fun redInkWithShadow() {
        val s = run("red/shadow", "shadow", RED, 1.5f, 3)
        assertTrue("recall ${s.recall}", s.recall > 0.85f); assertTrue("fp ${s.fp}", s.fp < 0.01f)
    }

    @Test fun blueInkOnColouredPaper() {
        val s = run("blue/yellow", "yellow", BLUE, 1.5f, 4)
        assertTrue("recall ${s.recall}", s.recall > 0.85f); assertTrue("fp ${s.fp}", s.fp < 0.01f)
    }

    @Test fun thinStrokesSurvive() {
        val s = run("black thin/white", "white", BLACK, 0.7f, 5)
        assertTrue("recall ${s.recall}", s.recall > 0.75f)
    }

    @Test fun faintPencilIsKeptOrFlagged() {
        val s = run("pencil faint/white", "white", PENCIL, 1.2f, 6, inkStrength = 0.55f)
        assertTrue("faint ink must be found or flagged: recall ${s.recall} issues ${s.res.issues}",
            s.recall > 0.7f || SigExtract.Issue.LOW_CONTRAST in s.res.issues || SigExtract.Issue.UNCERTAIN in s.res.issues)
    }

    @Test fun patternedCardWithPrintedTextIsReportedHonestly() {
        val s = run("blue/pattern+text", "pattern", BLUE, 1.5f, 7)
        // printed text is ink too: a clean result is not claimed – either false positives stay small or it is flagged
        assertTrue("recall ${s.recall}", s.recall > 0.7f)
        assertTrue("printed text must not pass silently: fp ${s.fp} issues ${s.res.issues}", s.fp < 0.02f || s.res.issues.isNotEmpty())
    }

    @Test fun darkPaperNoWhiteHalo() {
        val s = run("black/grey paper", "dark", BLACK, 1.5f, 8)
        assertTrue("recall ${s.recall}", s.recall > 0.85f); assertTrue("halo ${s.halo}", s.halo < 60f)
    }

    @Test fun blankImageIsEmpty() {
        val s = run("blank", "blank", BLACK, 1.5f, 9)
        assertTrue(s.res.issues.toString(), SigExtract.Issue.EMPTY in s.res.issues)
    }

    @Test fun outputIsRealRgbaWithTransparentCorners() {
        val s = run("rgba check", "white", BLUE, 1.5f, 10)
        val r = s.res
        listOf(0, r.w - 1, (r.h - 1) * r.w, r.h * r.w - 1).forEach { assertTrue("corner alpha", (r.argb[it] ushr 24) == 0) }
        assertTrue("some opaque ink", r.argb.any { (it ushr 24) > 240 })
        assertTrue("antialiased edges", r.argb.any { (it ushr 24) in 40..200 })
        // aspect ratio of the content is kept: crop is the stroke bbox plus padding, never stretched
        assertTrue(r.w > r.h)
    }

    @Test fun candidatesFindTheSignatureRegion() {
        val strokes = signature(11)
        val gt = mask(strokes, 1.5f)
        val bg = background("white", 12)
        fun m(a: Float, b: Int, sh: Int) = (a * ((BLUE shr sh) and 255) + (1 - a) * ((b shr sh) and 255)).toInt()
        val px = IntArray(W * H) { i -> rgb(m(gt[i], bg[i], 16), m(gt[i], bg[i], 8), m(gt[i], bg[i], 0)) }
        val c = SigExtract.candidates(px, W, H)
        assertTrue(c.isNotEmpty())
        val best = c.first()
        // the best candidate covers most of the signature's width
        assertTrue("candidate ${best.toList()}", best[0] < 120 && best[2] > 420)
    }

    @Test fun homographyMapsCorners() {
        val m = SigExtract.homography(floatArrayOf(0f, 0f, 100f, 0f, 100f, 50f, 0f, 50f), floatArrayOf(10f, 20f, 110f, 25f, 105f, 80f, 5f, 70f))
        fun map(x: Float, y: Float): Pair<Float, Float> { val d = m[6] * x + m[7] * y + m[8]; return (m[0] * x + m[1] * y + m[2]) / d to (m[3] * x + m[4] * y + m[5]) / d }
        val p = map(100f, 50f)
        assertTrue(abs(p.first - 105f) < 0.01f && abs(p.second - 80f) < 0.01f)
    }
}
