package io.github.karlagathon.signumpdf.sign

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 1.2.4 items 02 / 06: separates handwritten ink from paper or a printed / patterned background and returns a soft
 * alpha matte plus the estimated ink colour per pixel (RGBA, no white halo). Pure Kotlin on ARGB int arrays so it
 * runs the same in the app, in JVM tests and on any device; images are processed at a bounded size (≤ [MAX_SIDE]).
 *
 * Steps (conservative – it never invents strokes):
 *  1. background estimate: per block the bright paper level (high percentile), smoothly interpolated – handles
 *     shadows, uneven light and coloured paper;
 *  2. ink score per pixel: darkening relative to the local background, plus colour difference (blue / red ink on
 *     paper of another hue), so faint coloured ink is not lost;
 *  3. noise level of the paper measured from the image itself; soft alpha between noise-based thresholds (no single
 *     global hard threshold);
 *  4. thin straight ruled lines that run across most of the region are reduced – but only where the ink score is not
 *     clearly stronger than the line itself, so strokes crossing a line keep their pixels;
 *  5. tiny isolated specks are removed unless they are near real strokes (i-dots, diacritics stay);
 *  6. ink colour = (observed − (1 − α)·background) / α, so edges carry the ink colour instead of a light fringe;
 *  7. tight crop with safe padding; quality findings (empty, clipped, low contrast, noisy, uncertain, blurry, glare).
 */
object SigExtract {
    const val MAX_SIDE = 2400

    enum class Issue { EMPTY, CLIPPED, LOW_CONTRAST, NOISY, UNCERTAIN, BLURRY, GLARE, PRINTED_OVERLAP }

    data class Options(
        /** 0 = keep everything that might be ink, 1 = strong cleanup */
        val cleanup: Float = 0.5f,
        val removeRuledLines: Boolean = true,
        /** keep the estimated ink colour (default) or paint every pixel in this colour */
        val recolor: Int? = null,
        /** −2..+2 px: bounded thinning / thickening of the matte */
        val thickness: Int = 0,
        val opacity: Float = 1f,
    )

    class Result(
        val w: Int, val h: Int,
        /** premultiplied-free ARGB with real alpha */
        val argb: IntArray,
        /** 0..255 matte before cropping, size srcW × srcH (kept for manual refinement / reset) */
        val alpha: ByteArray,
        val crop: IntArray, // l, t, r, b in source pixels (exclusive r/b)
        val issues: Set<Issue>,
        val stats: Map<String, Float>,
    )

    // ------------------------------------------------------------------ helpers

    private fun lum(c: Int): Float = (0.299f * ((c shr 16) and 255) + 0.587f * ((c shr 8) and 255) + 0.114f * (c and 255))

    /** background colour per pixel from a block grid of bright percentiles, bilinear between block centres */
    internal fun background(px: IntArray, w: Int, h: Int, block: Int = max(16, max(w, h) / 24)): IntArray {
        val bw = (w + block - 1) / block; val bh = (h + block - 1) / block
        val br = FloatArray(bw * bh); val bg = FloatArray(bw * bh); val bb = FloatArray(bw * bh)
        val tmp = ArrayList<Int>(block * block)
        for (by in 0 until bh) for (bx in 0 until bw) {
            tmp.clear()
            val y0 = by * block; val x0 = bx * block
            for (y in y0 until min(h, y0 + block) step 2) for (x in x0 until min(w, x0 + block) step 2) tmp += px[y * w + x]
            // the brightest ~25 % is paper (ink rarely covers three quarters of a block)
            tmp.sortBy { lum(it) }
            val from = (tmp.size * 0.70f).toInt(); val to = max(from + 1, (tmp.size * 0.95f).toInt())
            var r = 0f; var g = 0f; var b = 0f; var n = 0
            for (k in from until min(to, tmp.size)) { val c = tmp[k]; r += (c shr 16) and 255; g += (c shr 8) and 255; b += c and 255; n++ }
            val i = by * bw + bx
            if (n > 0) { br[i] = r / n; bg[i] = g / n; bb[i] = b / n }
        }
        // smooth the grid once (3×3) so one dark block (a big stroke) does not leave a hole
        fun smooth(a: FloatArray): FloatArray = FloatArray(a.size) { i ->
            val x = i % bw; val y = i / bw
            var s = 0f; var n = 0; var mx = 0f
            for (dy in -1..1) for (dx in -1..1) { val xx = x + dx; val yy = y + dy; if (xx in 0 until bw && yy in 0 until bh) { val v = a[yy * bw + xx]; s += v; n++; if (v > mx) mx = v } }
            // lean towards the brighter neighbours: paper is the bright level
            0.5f * (s / n) + 0.5f * max(a[i], mx * 0.97f)
        }
        val sr = smooth(br); val sg = smooth(bg); val sb = smooth(bb)
        val out = IntArray(w * h)
        for (y in 0 until h) {
            val fy = ((y + 0.5f) / block - 0.5f).coerceIn(0f, (bh - 1).toFloat())
            val y0 = fy.toInt(); val y1 = min(bh - 1, y0 + 1); val ty = fy - y0
            for (x in 0 until w) {
                val fx = ((x + 0.5f) / block - 0.5f).coerceIn(0f, (bw - 1).toFloat())
                val x0 = fx.toInt(); val x1 = min(bw - 1, x0 + 1); val tx = fx - x0
                fun bil(a: FloatArray) = (a[y0 * bw + x0] * (1 - tx) + a[y0 * bw + x1] * tx) * (1 - ty) + (a[y1 * bw + x0] * (1 - tx) + a[y1 * bw + x1] * tx) * ty
                out[y * w + x] = (0xFF shl 24) or (bil(sr).roundToInt().coerceIn(0, 255) shl 16) or (bil(sg).roundToInt().coerceIn(0, 255) shl 8) or bil(sb).roundToInt().coerceIn(0, 255)
            }
        }
        return out
    }

    /** 0..1 ink evidence: relative darkening + colour distance from the local paper */
    internal fun score(c: Int, b: Int): Float {
        val lr = lum(c); val lb = max(lum(b), 1f)
        val dark = ((lb - lr) / lb).coerceAtLeast(0f)
        val dr = ((c shr 16) and 255) - ((b shr 16) and 255)
        val dg = ((c shr 8) and 255) - ((b shr 8) and 255)
        val db = (c and 255) - (b and 255)
        // chroma difference with the luminance part removed
        val m = (dr + dg + db) / 3f
        val chroma = sqrt(((dr - m) * (dr - m) + (dg - m) * (dg - m) + (db - m) * (db - m)) / 3f) / 128f
        return max(dark, chroma * 0.9f).coerceIn(0f, 1f)
    }

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }

    // ------------------------------------------------------------------ main entry

    /** The source image with its estimated background and ink evidence (computed once, reused while refining). */
    class Prepared(val px: IntArray, val w: Int, val h: Int, val bg: IntArray, val score: FloatArray)

    fun prepare(px: IntArray, w: Int, h: Int): Prepared {
        require(px.size == w * h && w > 0 && h > 0)
        val bgc = background(px, w, h)
        return Prepared(px, w, h, bgc, FloatArray(w * h) { score(px[it], bgc[it]) })
    }

    /** automatic matte (0..1 per source pixel) for [opt] */
    fun matte(p: Prepared, opt: Options = Options()): Pair<FloatArray, Map<String, Float>> {
        val s = p.score; val w = p.w; val h = p.h
        // noise of the paper: median + spread of the scores (mostly background)
        val count = min(s.size, 40000)
        val sample = FloatArray(count) { s[(it.toLong() * s.size / count).toInt()] }.sorted()
        val med = sample[sample.size / 2]
        val p90 = sample[(sample.size * 0.9f).toInt().coerceAtMost(sample.size - 1)]
        val noise = max(0.02f, med + (p90 - med) * 0.35f)
        val lo = (noise * (1.4f + opt.cleanup * 1.6f)).coerceIn(0.05f, 0.45f)
        val hi = (lo + 0.10f + opt.cleanup * 0.08f).coerceAtMost(0.85f)
        val a = FloatArray(w * h) { smoothstep(lo, hi, s[it]) }
        if (opt.removeRuledLines) suppressLines(a, s, w, h)
        removeSpecks(a, w, h, opt.cleanup)
        if (opt.thickness != 0) morph(a, w, h, opt.thickness.coerceIn(-2, 2))
        return a to mapOf("noise" to noise, "lo" to lo, "hi" to hi)
    }

    fun extract(px: IntArray, w: Int, h: Int, opt: Options = Options()): Result {
        val p = prepare(px, w, h)
        val (a, st) = matte(p, opt)
        return compose(p, a, opt, st)
    }

    /** RGBA result for a (possibly hand-refined) matte: quality findings, halo-free colour, tight crop + padding. */
    fun compose(p: Prepared, a: FloatArray, opt: Options = Options(), extra: Map<String, Float> = emptyMap()): Result {
        val px = p.px; val w = p.w; val h = p.h; val s = p.score; val bgc = p.bg
        var fg = 0; var mid = 0; var inkSum = 0f; var l = w; var t = h; var r = -1; var b = -1
        var gradSum = 0f; var gradN = 0; var glare = 0
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (lum(px[i]) > 252f) glare++
            val v = a[i]
            if (v > 0.5f) {
                fg++; inkSum += s[i]
                if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y
            }
            if (v in 0.25f..0.75f) mid++
            if (v > 0.1f && x > 0 && y > 0 && x < w - 1 && y < h - 1) {
                val gx = lum(px[i + 1]) - lum(px[i - 1]); val gy = lum(px[i + w]) - lum(px[i - w])
                gradSum += sqrt(gx * gx + gy * gy); gradN++
            }
        }
        val issues = HashSet<Issue>()
        val area = w.toFloat() * h
        if (fg < max(30f, area * 0.0004f)) issues += Issue.EMPTY
        if (fg > 0) {
            val edge = 2
            if (l <= edge || t <= edge || r >= w - 1 - edge || b >= h - 1 - edge) issues += Issue.CLIPPED
            if (inkSum / fg < 0.22f) issues += Issue.LOW_CONTRAST
            if (mid > fg * 0.9f) issues += Issue.UNCERTAIN
            if (fg > area * 0.45f) issues += Issue.NOISY
            if ((if (gradN > 0) gradSum / gradN else 0f) < 18f) issues += Issue.BLURRY
            if (printedText(a, w, h)) issues += Issue.PRINTED_OVERLAP
        }
        if (glare > area * 0.08f) issues += Issue.GLARE

        val pad = max(6, (max(w, h) * 0.02f).roundToInt())
        val cl = if (r >= l) max(0, l - pad) else 0; val ct = if (b >= t) max(0, t - pad) else 0
        val cr = if (r >= l) min(w, r + 1 + pad) else w; val cb = if (b >= t) min(h, b + 1 + pad) else h
        val inkTone = typicalInk(px, a, w, h)
        val ow = cr - cl; val oh = cb - ct
        val out = IntArray(ow * oh)
        for (y in ct until cb) for (x in cl until cr) {
            val i = y * w + x
            val v = (a[i] * opt.opacity).coerceIn(0f, 1f)
            val alpha = (v * 255f).roundToInt()
            val rgb = when {
                alpha == 0 -> 0
                opt.recolor != null -> opt.recolor and 0xFFFFFF
                else -> unmix(px[i], bgc[i], a[i], inkTone)
            }
            out[(y - ct) * ow + (x - cl)] = (alpha shl 24) or rgb
        }
        val matteBytes = ByteArray(w * h) { (a[it] * 255f).roundToInt().coerceIn(0, 255).toByte() }
        return Result(ow, oh, out, matteBytes, intArrayOf(cl, ct, cr, cb), issues,
            extra + mapOf("fg" to fg.toFloat(), "uncertain" to if (fg > 0) mid.toFloat() / fg else 0f))
    }

    /**
     * Printed text or form lines in the region: many small components of the same height standing on one baseline
     * (handwriting has few, irregular components). Then the result is not presented as a clean signature.
     */
    private fun printedText(a: FloatArray, w: Int, h: Int): Boolean {
        val lab = IntArray(w * h) { -1 }
        val boxes = ArrayList<IntArray>()
        val stack = IntArray(w * h)
        for (st in 0 until w * h) {
            if (a[st] <= 0.5f || lab[st] >= 0) continue
            val id = boxes.size; var sp = 0; stack[sp++] = st; lab[st] = id
            var l = w; var t = h; var r = 0; var b = 0
            while (sp > 0) {
                val i = stack[--sp]; val x = i % w; val y = i / w
                if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y
                if (x > 0 && a[i - 1] > 0.5f && lab[i - 1] < 0) { lab[i - 1] = id; stack[sp++] = i - 1 }
                if (x < w - 1 && a[i + 1] > 0.5f && lab[i + 1] < 0) { lab[i + 1] = id; stack[sp++] = i + 1 }
                if (y > 0 && a[i - w] > 0.5f && lab[i - w] < 0) { lab[i - w] = id; stack[sp++] = i - w }
                if (y < h - 1 && a[i + w] > 0.5f && lab[i + w] < 0) { lab[i + w] = id; stack[sp++] = i + w }
            }
            boxes += intArrayOf(l, t, r, b)
        }
        val small = boxes.filter { val bh = it[3] - it[1] + 1; bh in 5..60 && (it[2] - it[0] + 1) <= bh * 3 }
        // group by bottom line and height
        val groups = small.groupBy { (it[3] / 3) * 10000 + (it[3] - it[1] + 1) / 3 }
        return groups.values.any { g -> g.size >= 8 && (g.maxOf { it[2] } - g.minOf { it[0] }) > w * 0.2f }
    }

    /** foreground colour for a pixel that is α ink over the background */
    private fun unmix(c: Int, b: Int, alpha: Float, tone: Int): Int {
        if (alpha < 0.2f) return tone and 0xFFFFFF
        fun ch(sh: Int): Int {
            val cv = (c shr sh) and 255; val bv = (b shr sh) and 255
            return ((cv - (1 - alpha) * bv) / alpha).roundToInt().coerceIn(0, 255)
        }
        var r = ch(16); var g = ch(8); var bl = ch(0)
        // never lighter than the typical ink: a pale edge pixel takes the ink tone (no white halo on dark pages)
        val tl = lum(tone); val pl = 0.299f * r + 0.587f * g + 0.114f * bl
        if (pl > tl + 40f) { r = (tone shr 16) and 255; g = (tone shr 8) and 255; bl = tone and 255 }
        return (r shl 16) or (g shl 8) or bl
    }

    /** median colour of the confident ink pixels */
    private fun typicalInk(px: IntArray, a: FloatArray, w: Int, h: Int): Int {
        val rs = ArrayList<Int>(); val gs = ArrayList<Int>(); val bs = ArrayList<Int>()
        val step = max(1, (w * h) / 200000)
        var i = 0
        while (i < px.size) { if (a[i] > 0.85f) { val c = px[i]; rs += (c shr 16) and 255; gs += (c shr 8) and 255; bs += c and 255 }; i += step }
        if (rs.isEmpty()) return 0x1A1A1A
        rs.sort(); gs.sort(); bs.sort()
        return (rs[rs.size / 2] shl 16) or (gs[gs.size / 2] shl 8) or bs[bs.size / 2]
    }

    /**
     * Ruled lines: a row (or column) whose ink covers most of the width in a thin band. Such pixels lose their alpha
     * unless their score is clearly above the line's own typical score (a stroke crossing the line).
     */
    private fun suppressLines(a: FloatArray, s: FloatArray, w: Int, h: Int) {
        fun handle(rows: Boolean) {
            val n = if (rows) h else w; val len = if (rows) w else h
            val cover = IntArray(n)
            for (k in 0 until n) { var c = 0; for (j in 0 until len) { val i = if (rows) k * w + j else j * w + k; if (a[i] > 0.3f) c++ }; cover[k] = c }
            var k = 0
            while (k < n) {
                if (cover[k] < len * 0.55f) { k++; continue }
                var e = k; while (e + 1 < n && cover[e + 1] >= len * 0.55f) e++
                if (e - k + 1 <= max(3, (if (rows) h else w) / 120)) {
                    // typical line score = median over the band
                    val vals = ArrayList<Float>()
                    for (q in k..e) for (j in 0 until len step 3) vals += s[if (rows) q * w + j else j * w + q]
                    vals.sort(); val lineScore = vals[vals.size / 2]
                    for (q in (k - 1).coerceAtLeast(0)..(e + 1).coerceAtMost(n - 1)) for (j in 0 until len) {
                        val i = if (rows) q * w + j else j * w + q
                        if (s[i] < lineScore + 0.18f) a[i] = 0f
                    }
                }
                k = e + 1
            }
        }
        handle(true); handle(false)
    }

    /** removes small components that are not close to a larger one (keeps dots of i / j and diacritics) */
    private fun removeSpecks(a: FloatArray, w: Int, h: Int, cleanup: Float) {
        val lab = IntArray(w * h) { -1 }
        val sizes = ArrayList<Int>(); val boxes = ArrayList<IntArray>()
        val stack = IntArray(w * h)
        for (start in 0 until w * h) {
            if (a[start] <= 0.35f || lab[start] >= 0) continue
            val id = sizes.size; var sp = 0; stack[sp++] = start; lab[start] = id
            var n = 0; var l = w; var t = h; var r = 0; var b = 0
            while (sp > 0) {
                val i = stack[--sp]; n++
                val x = i % w; val y = i / w
                if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y
                for (dy in -1..1) for (dx in -1..1) {
                    val xx = x + dx; val yy = y + dy
                    if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue
                    val j = yy * w + xx
                    if (lab[j] < 0 && a[j] > 0.35f) { lab[j] = id; stack[sp++] = j }
                }
            }
            sizes += n; boxes += intArrayOf(l, t, r, b)
        }
        if (sizes.isEmpty()) return
        val biggest = sizes.maxOrNull() ?: return
        val minKeep = max(4, (w * h * (0.000004f + 0.00002f * cleanup)).roundToInt())
        val near = max(w, h) * 0.04f
        val big = sizes.indices.filter { sizes[it] >= max(minKeep * 4, biggest / 20) }
        val drop = BooleanArray(sizes.size)
        for (id in sizes.indices) {
            if (sizes[id] >= minKeep) continue
            val bx = boxes[id]
            val cx = (bx[0] + bx[2]) / 2f; val cy = (bx[1] + bx[3]) / 2f
            val close = big.any { g -> val q = boxes[g]; cx >= q[0] - near && cx <= q[2] + near && cy >= q[1] - near && cy <= q[3] + near }
            if (!close) drop[id] = true
        }
        for (i in a.indices) { val id = lab[i]; if (id >= 0 && drop[id]) a[i] = 0f }
        // the faint fringe of a dropped speck (alpha ≤ 0.35) goes too
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (lab[i] >= 0 || a[i] == 0f) continue
            var keep = false
            loop@ for (dy in -2..2) for (dx in -2..2) {
                val xx = x + dx; val yy = y + dy
                if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue
                val id = lab[yy * w + xx]
                if (id >= 0 && !drop[id]) { keep = true; break@loop }
            }
            if (!keep) a[i] = 0f
        }
    }

    /** bounded thickening (> 0) / thinning (< 0) of the matte by max / min filtering */
    internal fun morph(a: FloatArray, w: Int, h: Int, steps: Int) {
        repeat(abs(steps)) {
            val src = a.copyOf()
            for (y in 0 until h) for (x in 0 until w) {
                var v = src[y * w + x]
                for (dy in -1..1) for (dx in -1..1) {
                    val xx = x + dx; val yy = y + dy
                    if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue
                    val n = src[yy * w + xx]
                    v = if (steps > 0) max(v, n * 0.85f) else min(v, n)
                }
                a[y * w + x] = v
            }
        }
    }

    // ------------------------------------------------------------------ candidates (signature regions)

    /**
     * Regions that look like handwriting: ink blobs merged horizontally, scored by width/height ratio, ink density
     * and size. Returned largest score first, display pixels of the given image. Suggestions only – the user confirms.
     */
    fun candidates(px: IntArray, w: Int, h: Int, limit: Int = 4): List<IntArray> {
        val bgc = background(px, w, h)
        val ink = BooleanArray(w * h) { score(px[it], bgc[it]) > 0.28f }
        // horizontal dilation joins letters / strokes of one signature
        val rad = max(2, w / 60)
        val dil = BooleanArray(w * h)
        for (y in 0 until h) { var last = -100000; for (x in 0 until w) { if (ink[y * w + x]) last = x; if (x - last <= rad) dil[y * w + x] = true }
            last = 100000; for (x in w - 1 downTo 0) { if (ink[y * w + x]) last = x; if (last - x <= rad) dil[y * w + x] = true } }
        val lab = IntArray(w * h) { -1 }; val out = ArrayList<Pair<Float, IntArray>>()
        val stack = IntArray(w * h)
        var id = 0
        for (st in 0 until w * h) {
            if (!dil[st] || lab[st] >= 0) continue
            var sp = 0; stack[sp++] = st; lab[st] = id
            var l = w; var t = h; var r = 0; var b = 0; var n = 0
            while (sp > 0) {
                val i = stack[--sp]; val x = i % w; val y = i / w
                if (ink[i]) n++
                if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y
                if (x > 0 && dil[i - 1] && lab[i - 1] < 0) { lab[i - 1] = id; stack[sp++] = i - 1 }
                if (x < w - 1 && dil[i + 1] && lab[i + 1] < 0) { lab[i + 1] = id; stack[sp++] = i + 1 }
                if (y > 0 && dil[i - w] && lab[i - w] < 0) { lab[i - w] = id; stack[sp++] = i - w }
                if (y < h - 1 && dil[i + w] && lab[i + w] < 0) { lab[i + w] = id; stack[sp++] = i + w }
            }
            id++
            val bw = r - l + 1; val bh = b - t + 1
            if (bw < w * 0.05f || bh < 6) continue
            val density = n.toFloat() / (bw * bh)
            val ratio = bw.toFloat() / bh
            // handwriting: wider than tall, sparse ink (print blocks are denser and very regular)
            val sc = (min(ratio, 6f) / 6f) * (1f - abs(density - 0.12f) * 3f).coerceAtLeast(0.05f) * sqrt(bw.toFloat() * bh / (w * h))
            val pad = max(4, bh / 4)
            out += sc to intArrayOf(max(0, l - pad), max(0, t - pad), min(w, r + 1 + pad), min(h, b + 1 + pad))
        }
        return out.sortedByDescending { it.first }.take(limit).map { it.second }
    }

    // ------------------------------------------------------------------ geometry

    /** perspective correction: samples the quad (tl, tr, br, bl in source pixels) into an outW × outH image */
    fun warp(px: IntArray, w: Int, h: Int, quad: FloatArray, outW: Int, outH: Int): IntArray {
        val m = homography(floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat()), quad)
        val out = IntArray(outW * outH)
        for (y in 0 until outH) for (x in 0 until outW) {
            val fx = x + 0.5f; val fy = y + 0.5f
            val d = m[6] * fx + m[7] * fy + m[8]
            val sx = (m[0] * fx + m[1] * fy + m[2]) / d - 0.5f
            val sy = (m[3] * fx + m[4] * fy + m[5]) / d - 0.5f
            out[y * outW + x] = bilinear(px, w, h, sx, sy)
        }
        return out
    }

    private fun bilinear(px: IntArray, w: Int, h: Int, x: Float, y: Float): Int {
        val x0 = x.toInt().coerceIn(0, w - 1); val y0 = y.toInt().coerceIn(0, h - 1)
        val x1 = min(w - 1, x0 + 1); val y1 = min(h - 1, y0 + 1)
        val tx = (x - x0).coerceIn(0f, 1f); val ty = (y - y0).coerceIn(0f, 1f)
        var res = 0xFF shl 24
        for (sh in intArrayOf(16, 8, 0)) {
            fun c(i: Int) = (px[i] shr sh) and 255
            val v = (c(y0 * w + x0) * (1 - tx) + c(y0 * w + x1) * tx) * (1 - ty) + (c(y1 * w + x0) * (1 - tx) + c(y1 * w + x1) * tx) * ty
            res = res or (v.roundToInt().coerceIn(0, 255) shl sh)
        }
        return res
    }

    /** 3×3 homography mapping the 4 points [src] onto [dst] (x0,y0,…x3,y3) */
    internal fun homography(src: FloatArray, dst: FloatArray): FloatArray {
        val a = Array(8) { DoubleArray(9) }
        for (i in 0 until 4) {
            val x = src[2 * i].toDouble(); val y = src[2 * i + 1].toDouble(); val u = dst[2 * i].toDouble(); val v = dst[2 * i + 1].toDouble()
            a[2 * i] = doubleArrayOf(x, y, 1.0, 0.0, 0.0, 0.0, -u * x, -u * y, u)
            a[2 * i + 1] = doubleArrayOf(0.0, 0.0, 0.0, x, y, 1.0, -v * x, -v * y, v)
        }
        for (c in 0 until 8) {
            var p = c; for (r in c + 1 until 8) if (abs(a[r][c]) > abs(a[p][c])) p = r
            val tmp = a[c]; a[c] = a[p]; a[p] = tmp
            val d = a[c][c]; if (abs(d) < 1e-12) continue
            for (k in c until 9) a[c][k] /= d
            for (r in 0 until 8) if (r != c) { val f = a[r][c]; if (f != 0.0) for (k in c until 9) a[r][k] -= f * a[c][k] }
        }
        return FloatArray(9) { if (it < 8) a[it][8].toFloat() else 1f }
    }
}
