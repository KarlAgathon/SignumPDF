package io.github.karlagathon.signumpdf.scan

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Finds a document's four corners in a grayscale image (pure Kotlin, runs on camera frames and in unit tests).
 *
 * Version 2 (1.1.1), made for textured / uneven backgrounds (blankets, carpets, checked cloth, wood):
 *  1. Candidates from two independent sources:
 *     - straight lines (Hough on Sobel edges; edges inside dense texture are left out),
 *     - bright, smooth regions (paper is brighter and less textured than most backgrounds; printed text is
 *       closed first so it does not cut the page), whose outline is reduced to four corners and then
 *       snapped to the real paper edge by a robust line fit on edge pixels of the right polarity.
 *  2. Every candidate is scored by: edge support of its four sides (gradient direction must match the side,
 *     and all sides must have the same polarity: paper brighter or darker than the background), no long
 *     continuation of a side beyond the corners (table edges), contrast between inside and outside along all
 *     four sides in the same direction, a uniform paper band inside, size and plausible shape.
 *  3. The best candidate is returned only with enough confidence; a background polygon is not "a document".
 * Corners are normalized (0..1) in the order TL, TR, BR, BL.
 */
object QuadDetector {
    enum class Kind { DOCUMENT, CARD, BOOK }

    /** a detected document: corners and a confidence (≈0.4 … 1.8, higher = surer) */
    class Hit(val quad: FloatArray, val confidence: Float)

    private const val WORK = 256
    private const val ATOL = 0.35f            // ~20° orientation tolerance
    private const val BINS = 36               // 10° direction bins (full circle, polarity kept)

    /** test hook: receives a short description of the best candidates of each source */
    @Volatile internal var debug: ((String) -> Unit)? = null

    fun minConfidence(kind: Kind) = if (kind == Kind.CARD) 0.36f else 0.45f

    /** [gray] 0..255 values, row-major, [w] x [h]. */
    fun detect(gray: IntArray, w: Int, h: Int, kind: Kind = Kind.DOCUMENT): FloatArray? = find(gray, w, h, kind)?.quad

    fun find(gray: IntArray, w: Int, h: Int, kind: Kind = Kind.DOCUMENT, minConf: Float = minConfidence(kind)): Hit? {
        if (w < 16 || h < 16) return null
        val s = WORK.toFloat() / max(w, h)
        val (g, W, H) = if (s < 1f) downscale(gray, w, h, (w * s).roundToInt().coerceAtLeast(8), (h * s).roundToInt().coerceAtLeast(8)) else Triple(gray, w, h)
        return Ctx(g, W, H, kind).run(minConf)
    }

    /**
     * For photos: detection at working size, then the corners are fitted again on a sharper (up to 720 px)
     * version of the picture, so the crop sits on the paper edge and not a few pixels beside it.
     */
    fun findPrecise(gray: IntArray, w: Int, h: Int, kind: Kind = Kind.DOCUMENT): Hit? {
        val hit = find(gray, w, h, kind) ?: return null
        if (max(w, h) <= WORK * 1.5f) return hit
        val s = 720f / max(w, h)
        val (g, W, H) = if (s < 1f) downscale(gray, w, h, (w * s).roundToInt(), (h * s).roundToInt()) else Triple(gray, w, h)
        val c = Ctx(g, W, H, kind)
        var q: FloatArray = FloatArray(8) { i -> hit.quad[i] * if (i % 2 == 0) W else H }
        for (band in floatArrayOf(10f, 5f)) q = c.refine(q, band) ?: return hit
        val norm = FloatArray(8) { i -> (q[i] / if (i % 2 == 0) W else H).coerceIn(0f, 1f) }
        // a refinement that moves a corner a lot found something else: keep the first result
        if ((0 until 8).any { abs(norm[it] - hit.quad[it]) > 0.03f }) return hit
        return Hit(norm, hit.confidence)
    }

    /** Splits a book's two facing pages: left = TL, top-middle, bottom-middle, BL; right = the other half. */
    fun splitBook(q: FloatArray): Pair<FloatArray, FloatArray> {
        val tm = floatArrayOf((q[0] + q[2]) / 2, (q[1] + q[3]) / 2)
        val bm = floatArrayOf((q[4] + q[6]) / 2, (q[5] + q[7]) / 2)
        return floatArrayOf(q[0], q[1], tm[0], tm[1], bm[0], bm[1], q[6], q[7]) to floatArrayOf(tm[0], tm[1], q[2], q[3], q[4], q[5], bm[0], bm[1])
    }

    /** ARGB pixels to 0..255 luminance */
    fun luminance(px: IntArray): IntArray = IntArray(px.size) { i ->
        val c = px[i]; (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000
    }

    // =================================================================================================

    private class Ctx(gray: IntArray, val W: Int, val H: Int, val kind: Kind) {
        val n = W * H
        val b = boxBlur(gray.map { it.toFloat() }.toFloatArray(), W, H, 2)
        val mag = FloatArray(n); val ang = FloatArray(n)
        val edge = BooleanArray(n)
        /** per pixel: bit set of gradient directions (10° bins) of edge pixels in its 3x3 neighbourhood */
        val dirMask = LongArray(n)
        var edgeX = IntArray(0); var edgeY = IntArray(0)

        init {
            for (y in 1 until H - 1) for (x in 1 until W - 1) {
                val i = y * W + x
                val gx = (b[i - W + 1] + 2 * b[i + 1] + b[i + W + 1]) - (b[i - W - 1] + 2 * b[i - 1] + b[i + W - 1])
                val gy = (b[i + W - 1] + 2 * b[i + W] + b[i + W + 1]) - (b[i - W - 1] + 2 * b[i - W] + b[i - W + 1])
                mag[i] = hypot(gx, gy); ang[i] = atan2(gy, gx)
            }
            val thr = max(5f, percentile(mag, 0.70f))
            val xs = ArrayList<Int>(); val ys = ArrayList<Int>()
            for (y in 2 until H - 2) for (x in 2 until W - 2) {
                val i = y * W + x; val m = mag[i]; if (m < thr) continue
                val ox = cos(ang[i]).roundToInt(); val oy = sin(ang[i]).roundToInt()
                if (m >= mag[i + oy * W + ox] && m >= mag[i - oy * W - ox]) { edge[i] = true; xs += x; ys += y }
            }
            edgeX = xs.toIntArray(); edgeY = ys.toIntArray()
            for (k in edgeX.indices) {
                val x = edgeX[k]; val y = edgeY[k]
                val bit = 1L shl bin(ang[y * W + x])
                for (dy in -1..1) for (dx in -1..1) dirMask[(y + dy) * W + x + dx] = dirMask[(y + dy) * W + x + dx] or bit
            }
        }

        fun bin(a: Float): Int { var t = a.toDouble(); while (t < 0) t += 2 * PI; return ((t / (2 * PI)) * BINS).toInt().coerceIn(0, BINS - 1) }

        /** mask of the bins within ±ATOL of direction [a] */
        fun maskAround(a: Float): Long {
            var m = 0L
            val c = bin(a); val r = (ATOL / (2 * PI / BINS)).roundToInt()
            for (d in -r..r) m = m or (1L shl ((c + d + BINS) % BINS))
            return m
        }

        fun run(minConf: Float): Hit? {
            val cands = ArrayList<FloatArray>()
            houghCandidates(cands)
            val nHough = cands.size
            regionCandidates(cands)
            var best: FloatArray? = null; var bestScore = 0f
            var bh = 0f; var bhq: FloatArray? = null; var br = 0f; var brq: FloatArray? = null
            for ((ci, q) in cands.withIndex()) {
                val sc = score(q) ?: continue
                if (ci < nHough) { if (sc > bh) { bh = sc; bhq = q } } else if (sc > br) { br = sc; brq = q }
                if (sc > bestScore) { bestScore = sc; best = q }
            }
            debug?.let { d ->
                fun f(q: FloatArray?) = q?.let { (0 until 8).joinToString(",") { i -> "%.3f".format(it[i] / if (i % 2 == 0) W else H) } }
                d("hough ${nHough} best=$bh ${f(bhq)} | region ${cands.size - nHough} best=$br ${f(brq)}")
            }
            val q = best ?: return null
            if (bestScore < minConf) return null
            return Hit(FloatArray(8) { i -> (q[i] / if (i % 2 == 0) W else H).coerceIn(0f, 1f) }, bestScore)
        }

        // ------------------------------------------------------------------ candidates: lines

        private fun houghCandidates(out: MutableList<FloatArray>) {
            // edges in dense texture (cloth, carpet) are not used for lines
            val dens = boxBlur(FloatArray(n) { if (edge[it]) 1f else 0f }, W, H, 5)
            val diag = hypot(W.toDouble(), H.toDouble()).toInt() + 1
            val nr = 2 * diag + 1
            val acc = IntArray(180 * nr)
            val cs = FloatArray(180) { cos(it * PI / 180).toFloat() }; val sn = FloatArray(180) { sin(it * PI / 180).toFloat() }
            for (k in edgeX.indices) {
                val x = edgeX[k]; val y = edgeY[k]; val i = y * W + x
                if (dens[i] >= 0.22f) continue
                var t0 = Math.toDegrees(ang[i].toDouble()).roundToInt()
                if (t0 < 0) t0 += 180; if (t0 >= 180) t0 -= 180
                for (dt in -12..12) {
                    val t = (t0 + dt + 180) % 180
                    val r = (x * cs[t] + y * sn[t]).roundToInt() + diag
                    acc[t * nr + r]++
                }
            }
            data class L(val t: Int, val r: Float)
            val minVotes = (min(W, H) * if (kind == Kind.CARD) 0.10f else 0.16f).toInt()
            val peaks = ArrayList<L>()
            val order = acc.indices.filter { acc[it] >= minVotes }.sortedByDescending { acc[it] }
            for (idx in order) {
                val t = idx / nr; val r = idx % nr - diag
                if (peaks.any { p -> angDiff(p.t, t) < 5 && abs(p.r - (if (abs(p.t - t) > 90) -r else r)) < 7 }) continue
                peaks += L(t, r.toFloat())
                if (peaks.size >= 60) break
            }
            val hor = peaks.filter { it.t in 45..134 }.take(18)
            val ver = peaks.filter { it.t !in 45..134 }.take(18)
            for (i in hor.indices) for (j in i + 1 until hor.size) for (k in ver.indices) for (l in k + 1 until ver.size) {
                quad(hor[i].t, hor[i].r, hor[j].t, hor[j].r, ver[k].t, ver[k].r, ver[l].t, ver[l].r, cs, sn)?.let { out += it }
            }
        }

        // ------------------------------------------------------------------ candidates: regions

        private fun regionCandidates(out: MutableList<FloatArray>) {
            val e = boxBlur(mag, W, H, 3)
            val p = FloatArray(n) { b[it] - 0.6f * e[it] }
            // printed text closed away (dark thin strokes on bright paper)
            val bc = erode(dilate(b, 3), 3)
            val gc = FloatArray(n)
            for (y in 0 until H) for (x in 0 until W) {
                val i = y * W + x
                val dx = (bc[y * W + min(W - 1, x + 1)] - bc[y * W + max(0, x - 1)]) / (if (x in 1 until W - 1) 2f else 1f)
                val dy = (bc[min(H - 1, y + 1) * W + x] - bc[max(0, y - 1) * W + x]) / (if (y in 1 until H - 1) 2f else 1f)
                gc[i] = hypot(dx, dy) * 4
            }
            val ec = boxBlur(gc, W, H, 3)
            val pc = FloatArray(n) { bc[it] - 0.6f * ec[it] }

            val masks = ArrayList<BooleanArray>()
            for (pct in floatArrayOf(0.75f, 0.85f, 0.90f)) {
                val t = percentile(pc, pct)
                masks += fillHoles(open(BooleanArray(n) { pc[it] > t }, 2))
            }
            val ts = floatArrayOf(otsu(p), percentile(p, 0.70f), percentile(p, 0.80f), percentile(p, 0.88f))
            for (t in ts) {
                val m = BooleanArray(n) { p[it] > t }
                masks += fillHoles(close(open(m, 2), 3))
                masks += open(fillHoles(close(open(m, 1), 6)), 2)
            }
            for (m in masks) components(m) { hull ->
                // corners by the diagonal extremes, and by reducing the hull to its 4 most important corners
                for (q in listOfNotNull(diagCorners(hull), reduceHull(hull))) {
                    out += q
                    val r = refined(q)
                    if (r != null) out += r
                    // a page part the region missed (dark print close to the edge): sweep each side outwards
                    sweep(r ?: q)?.let { out += it }
                }
            }
        }

        private fun refined(q: FloatArray): FloatArray? {
            var r = q
            for (band in floatArrayOf(7f, 4f)) r = refine(r, band) ?: return if (r === q) null else r
            return r
        }

        /** moves each side onto the paper edge: robust line fit through edge pixels of the matching polarity */
        fun refine(q: FloatArray, band: Float): FloatArray? {
            val lines = arrayOfNulls<FloatArray>(4)   // px, py, dx, dy
            for (side in 0 until 4) {
                val a = side; val bb = (side + 1) % 4
                val ax = q[a * 2]; val ay = q[a * 2 + 1]; val dx0 = q[bb * 2] - ax; val dy0 = q[bb * 2 + 1] - ay
                val len = hypot(dx0, dy0); if (len < 10f) return null
                val ux = dx0 / len; val uy = dy0 / len; val nx = -uy; val ny = ux
                if (onBorder(q, side)) { lines[side] = floatArrayOf(ax, ay, ux, uy); continue }
                val nin = inward(q, side)
                val tP = ArrayList<Float>(); val dP = ArrayList<Float>(); val tN = ArrayList<Float>(); val dN = ArrayList<Float>()
                for (k in edgeX.indices) {
                    val rx = edgeX[k] - ax; val ry = edgeY[k] - ay
                    val t = rx * ux + ry * uy; if (t <= 0.08f * len || t >= 0.92f * len) continue
                    val d = rx * nx + ry * ny; if (abs(d) >= band) continue
                    val da = angAbs(ang[edgeY[k] * W + edgeX[k]] - nin)
                    if (da < ATOL) { tP += t; dP += d } else if (da > PI.toFloat() - ATOL) { tN += t; dN += d }
                }
                val (ts, ds) = if (tP.size >= tN.size) tP to dP else tN to dN
                if (ts.size < 0.25f * len) continue
                var tt = ts.toFloatArray(); var dd = ds.toFloatArray()
                var c0 = 0f; var c1 = 0f
                for (iter in 0 until 3) {
                    val fit = lineFit(tt, dd) ?: break
                    c0 = fit[0]; c1 = fit[1]
                    val res = FloatArray(tt.size) { j -> abs(dd[j] - (c0 + c1 * tt[j])) }
                    val lim = max(1.5f, percentile(res, 0.70f))
                    val keep = res.indices.filter { res[it] < lim }
                    tt = FloatArray(keep.size) { tt[keep[it]] }; dd = FloatArray(keep.size) { dd[keep[it]] }
                    if (tt.size < 10) break
                }
                var dx = ux + nx * c1; var dy = uy + ny * c1
                val dl = hypot(dx, dy); dx /= dl; dy /= dl
                lines[side] = floatArrayOf(ax + nx * c0, ay + ny * c0, dx, dy)
            }
            val o = FloatArray(8)
            for (i in 0 until 4) {
                val l1 = lines[(i + 3) % 4]; val l2 = lines[i]
                if (l1 == null || l2 == null) { o[i * 2] = q[i * 2]; o[i * 2 + 1] = q[i * 2 + 1]; continue }
                val det = l1[2] * (-l2[3]) - (-l2[2]) * l1[3]
                if (abs(det) < 1e-6f) { o[i * 2] = q[i * 2]; o[i * 2 + 1] = q[i * 2 + 1]; continue }
                val rx = l2[0] - l1[0]; val ry = l2[1] - l1[1]
                val s = (rx * (-l2[3]) - (-l2[2]) * ry) / det
                o[i * 2] = l1[0] + l1[2] * s; o[i * 2 + 1] = l1[1] + l1[3] * s
            }
            return o
        }

        /**
         * Each side is replaced by the best supported line among parallel / slightly turned lines from 30 % inside
         * to 8 % outside of the quad; only edges whose brightness step matches "paper inside" count.
         */
        private fun sweep(q: FloatArray): FloatArray? {
            val cx = (q[0] + q[2] + q[4] + q[6]) / 4; val cy = (q[1] + q[3] + q[5] + q[7]) / 4
            val lines = arrayOfNulls<FloatArray>(4)
            for (side in 0 until 4) {
                val a = side; val bb = (side + 1) % 4
                val ax = q[a * 2]; val ay = q[a * 2 + 1]; val dx = q[bb * 2] - ax; val dy = q[bb * 2 + 1] - ay
                val len = hypot(dx, dy)
                if (len < 10f || onBorder(q, side)) { lines[side] = floatArrayOf(ax, ay, dx / max(len, 1e-3f), dy / max(len, 1e-3f)); continue }
                val ux = dx / len; val uy = dy / len
                var nx = -uy; var ny = ux
                val mx = ax + dx / 2; val my = ay + dy / 2
                if ((cx - mx) * nx + (cy - my) * ny < 0) { nx = -nx; ny = -ny }
                val o1 = (side + 2) % 4; val o2 = (side + 3) % 4
                val omx = (q[o1 * 2] + q[o2 * 2]) / 2; val omy = (q[o1 * 2 + 1] + q[o2 * 2 + 1]) / 2
                val depth = abs((omx - mx) * nx + (omy - my) * ny)
                var bestSc = -1f; var bestOff = 0f; var bestUx = ux; var bestUy = uy
                var angDeg = -6
                while (angDeg <= 6) {
                    val th = Math.toRadians(angDeg.toDouble())
                    val vx = (ux * cos(th) - uy * sin(th)).toFloat(); val vy = (ux * sin(th) + uy * cos(th)).toFloat()
                    var mnx = -vy; var mny = vx
                    if (mnx * nx + mny * ny < 0) { mnx = -mnx; mny = -mny }
                    val mask = maskAround(atan2(mny, mnx))
                    var off = -0.08f * depth
                    while (off < 0.30f * depth) {
                        val px = mx + nx * off; val py = my + ny * off
                        var hit = 0; var ins = 0
                        for (k in -20..20) {
                            val t = k / 40f * len * 0.8f
                            val x = (px + vx * t).roundToInt(); val y = (py + vy * t).roundToInt()
                            if (x < 1 || y < 1 || x >= W - 1 || y >= H - 1) continue
                            ins++
                            if (dirMask[y * W + x] and mask != 0L) hit++
                        }
                        if (ins >= 15) {
                            val sc = hit.toFloat() / ins - 0.002f * abs(off)
                            if (sc > bestSc) { bestSc = sc; bestOff = off; bestUx = vx; bestUy = vy }
                        }
                        off += 1f
                    }
                    angDeg += 2
                }
                if (bestSc < 0.5f) continue
                lines[side] = floatArrayOf(mx + nx * bestOff, my + ny * bestOff, bestUx, bestUy)
            }
            return intersectLines(q, lines)
        }

        private fun intersectLines(q: FloatArray, lines: Array<FloatArray?>): FloatArray {
            val o = FloatArray(8)
            for (i in 0 until 4) {
                val l1 = lines[(i + 3) % 4]; val l2 = lines[i]
                if (l1 == null || l2 == null) { o[i * 2] = q[i * 2]; o[i * 2 + 1] = q[i * 2 + 1]; continue }
                val det = l1[2] * (-l2[3]) - (-l2[2]) * l1[3]
                if (abs(det) < 1e-6f) { o[i * 2] = q[i * 2]; o[i * 2 + 1] = q[i * 2 + 1]; continue }
                val rx = l2[0] - l1[0]; val ry = l2[1] - l1[1]
                val s = (rx * (-l2[3]) - (-l2[2]) * ry) / det
                o[i * 2] = l1[0] + l1[2] * s; o[i * 2 + 1] = l1[1] + l1[3] * s
            }
            return o
        }

        // ------------------------------------------------------------------ scoring

        fun score(q: FloatArray): Float? {
            val area = polyArea(q) / (W * H)
            val minA = if (kind == Kind.CARD) 0.035f else 0.10f
            if (area < minA || area > 1.02f || !shapeOk(q)) return null
            for (i in 0 until 4) if (q[i * 2] < -0.04f * W || q[i * 2] > 1.04f * W || q[i * 2 + 1] < -0.04f * H || q[i * 2 + 1] > 1.04f * H) return null
            if ((0 until 4).count { onBorder(q, it) } >= 3) return null   // the picture frame itself is no document
            val rp = FloatArray(4) { support(q, it, 1) }; val rn = FloatArray(4) { support(q, it, -1) }
            val raw = if (rp.sum() >= rn.sum()) rp else rn
            val sorted = raw.sorted()
            if (sorted[1] < 0.45f || sorted[0] < 0.2f) return null
            val eff = FloatArray(4) { raw[it] * (1f - extension(q, it)) }
            var sc = eff.average().toFloat() * (0.8f + min(area, 0.9f)) * (0.25f + region(q))
            if (kind == Kind.CARD) {
                val ar = aspect(q).let { if (it < 1f) 1f / it else it }
                sc *= 1f / (1f + abs(ar - 1.586f) * 1.5f)
            }
            return sc
        }

        private fun onBorder(q: FloatArray, side: Int): Boolean {
            val a = side; val bb = (side + 1) % 4; val m = 0.025f
            val ax = q[a * 2]; val ay = q[a * 2 + 1]; val bx = q[bb * 2]; val by = q[bb * 2 + 1]
            return (ax < m * W && bx < m * W) || (ax > (1 - m) * W && bx > (1 - m) * W) || (ay < m * H && by < m * H) || (ay > (1 - m) * H && by > (1 - m) * H)
        }

        private fun inward(q: FloatArray, side: Int): Float {
            val a = side; val bb = (side + 1) % 4
            val cx = (q[0] + q[2] + q[4] + q[6]) / 4; val cy = (q[1] + q[3] + q[5] + q[7]) / 4
            val dx = q[bb * 2] - q[a * 2]; val dy = q[bb * 2 + 1] - q[a * 2 + 1]
            val l = hypot(dx, dy).coerceAtLeast(1e-3f)
            var nx = -dy / l; var ny = dx / l
            val mx = (q[a * 2] + q[bb * 2]) / 2; val my = (q[a * 2 + 1] + q[bb * 2 + 1]) / 2
            if ((cx - mx) * nx + (cy - my) * ny < 0) { nx = -nx; ny = -ny }
            return atan2(ny, nx)
        }

        /** fraction of the side covered by edges whose gradient points into (pol 1) or out of (pol -1) the quad */
        private fun support(q: FloatArray, side: Int, pol: Int): Float {
            if (onBorder(q, side)) return 0.6f
            val a = side; val bb = (side + 1) % 4
            val x0 = q[a * 2]; val y0 = q[a * 2 + 1]; val x1 = q[bb * 2]; val y1 = q[bb * 2 + 1]
            val nin = inward(q, side)
            val mask = maskAround(if (pol > 0) nin else nin + PI.toFloat())
            val n = 64; var hit = 0; var inside = 0
            for (k in 2 until n - 2) {
                val t = k.toFloat() / n
                val x = (x0 + (x1 - x0) * t).roundToInt(); val y = (y0 + (y1 - y0) * t).roundToInt()
                if (x < 1 || y < 1 || x >= W - 1 || y >= H - 1) continue
                inside++
                if (dirMask[y * W + x] and mask != 0L) hit++
            }
            if (inside < (n - 4) / 3) return 0.5f
            return hit.toFloat() / inside
        }

        /** edge support of the side's line continued beyond both corners (30 % of its length) */
        private fun extension(q: FloatArray, side: Int): Float {
            val a = side; val bb = (side + 1) % 4
            val ax = q[a * 2]; val ay = q[a * 2 + 1]; val bx = q[bb * 2]; val by = q[bb * 2 + 1]
            val len = hypot(bx - ax, by - ay); if (len < 1f) return 0f
            val ux = (bx - ax) / len; val uy = (by - ay) / len
            val nAng = atan2(ux, -uy)
            val mask = maskAround(nAng) or maskAround(nAng + PI.toFloat())
            var hit = 0; var inside = 0
            for (sg in intArrayOf(-1, 1)) {
                val px = if (sg < 0) ax else bx; val py = if (sg < 0) ay else by
                for (k in 3 until (len * 0.3f).toInt()) {
                    val x = (px + sg * ux * k).roundToInt(); val y = (py + sg * uy * k).roundToInt()
                    if (x < 1 || y < 1 || x >= W - 1 || y >= H - 1) break
                    inside++; if (dirMask[y * W + x] and mask != 0L) hit++
                }
            }
            return if (inside >= 6) hit.toFloat() / inside else 0f
        }

        /** inside vs outside along all sides: one consistent step (paper brighter or darker) and a smooth paper band */
        private fun region(q: FloatArray): Float {
            val cx = (q[0] + q[2] + q[4] + q[6]) / 4; val cy = (q[1] + q[3] + q[5] + q[7]) / 4
            val diffs = ArrayList<Float>(); var madIn = 0f; var madOut = 0f
            for (side in 0 until 4) {
                val a = side; val bb = (side + 1) % 4
                val ax = q[a * 2]; val ay = q[a * 2 + 1]; val dx = q[bb * 2] - ax; val dy = q[bb * 2 + 1] - ay
                val l = hypot(dx, dy); if (l < 1f) continue
                var nx = -dy / l; var ny = dx / l
                if ((cx - (ax + dx / 2)) * nx + (cy - (ay + dy / 2)) * ny < 0) { nx = -nx; ny = -ny }
                val vin = ArrayList<Float>(); val vout = ArrayList<Float>()
                for (k in 2 until 22) {
                    val t = k / 24f; val px = ax + dx * t; val py = ay + dy * t
                    for (d in intArrayOf(3, 5, 7)) {
                        val xi = (px + nx * d).roundToInt(); val yi = (py + ny * d).roundToInt()
                        if (xi in 0 until W && yi in 0 until H) vin += b[yi * W + xi]
                        val xo = (px - nx * d).roundToInt(); val yo = (py - ny * d).roundToInt()
                        if (xo in 0 until W && yo in 0 until H) vout += b[yo * W + xo]
                    }
                }
                if (vin.size < 12 || vout.size < 12) continue
                val mi = median(vin); val mo = median(vout)
                diffs += mi - mo
                madIn += median(vin.map { abs(it - mi) }); madOut += median(vout.map { abs(it - mo) })
            }
            if (diffs.isEmpty()) return 0.5f
            val sgn = if (diffs.count { it > 0 } >= diffs.count { it < 0 }) 1f else -1f
            val step = exp(diffs.map { ln((sgn * it / 24f).coerceIn(0.05f, 1f)) }.average()).toFloat()
            val mi = madIn / diffs.size; val mo = madOut / diffs.size
            return step * (1f - mi / (mi + mo + 2f))
        }

        // ------------------------------------------------------------------ morphology / regions

        private fun dilate(a: FloatArray, r: Int): FloatArray = minMax(a, r, true)
        private fun erode(a: FloatArray, r: Int): FloatArray = minMax(a, r, false)
        private fun minMax(a: FloatArray, r: Int, isMax: Boolean): FloatArray {
            val t = FloatArray(n); val o = FloatArray(n)
            for (y in 0 until H) for (x in 0 until W) {
                var v = a[y * W + x]
                for (k in max(0, x - r)..min(W - 1, x + r)) { val c = a[y * W + k]; if (if (isMax) c > v else c < v) v = c }
                t[y * W + x] = v
            }
            for (y in 0 until H) for (x in 0 until W) {
                var v = t[y * W + x]
                for (k in max(0, y - r)..min(H - 1, y + r)) { val c = t[k * W + x]; if (if (isMax) c > v else c < v) v = c }
                o[y * W + x] = v
            }
            return o
        }
        private fun bDilate(m: BooleanArray, r: Int): BooleanArray = boolMinMax(m, r, true)
        private fun bErode(m: BooleanArray, r: Int): BooleanArray = boolMinMax(m, r, false)
        private fun boolMinMax(m: BooleanArray, r: Int, isMax: Boolean): BooleanArray {
            // separable square structuring element (2r+1); outside the image counts as "false" for both
            val t = BooleanArray(n); val o = BooleanArray(n)
            for (y in 0 until H) for (x in 0 until W) {
                var v = !isMax
                for (k in x - r..x + r) { val c = if (k in 0 until W) m[y * W + k] else false; if (isMax) { if (c) { v = true; break } } else if (!c) { v = false; break } }
                t[y * W + x] = v
            }
            for (y in 0 until H) for (x in 0 until W) {
                var v = !isMax
                for (k in y - r..y + r) { val c = if (k in 0 until H) t[k * W + x] else false; if (isMax) { if (c) { v = true; break } } else if (!c) { v = false; break } }
                o[y * W + x] = v
            }
            return o
        }
        private fun open(m: BooleanArray, r: Int) = bDilate(bErode(m, r), r)
        private fun close(m: BooleanArray, r: Int) = bErode(bDilate(m, r), r)

        private fun fillHoles(m: BooleanArray): BooleanArray {
            val outside = BooleanArray(n); val stack = IntArray(n); var sp = 0
            fun push(i: Int) { if (!m[i] && !outside[i]) { outside[i] = true; stack[sp++] = i } }
            for (x in 0 until W) { push(x); push((H - 1) * W + x) }
            for (y in 0 until H) { push(y * W); push(y * W + W - 1) }
            while (sp > 0) {
                val i = stack[--sp]; val x = i % W; val y = i / W
                if (x > 0) push(i - 1); if (x < W - 1) push(i + 1); if (y > 0) push(i - W); if (y < H - 1) push(i + W)
            }
            return BooleanArray(n) { !outside[it] }
        }

        /** calls [onHull] with the convex hull (x,y pairs) of every component larger than 2 % of the picture */
        private fun components(m: BooleanArray, onHull: (FloatArray) -> Unit) {
            val label = IntArray(n) { -1 }; val stack = IntArray(n); var cur = 0
            for (start in 0 until n) {
                if (!m[start] || label[start] != -1) continue
                var sp = 0; stack[sp++] = start; label[start] = cur
                val minX = IntArray(H) { Int.MAX_VALUE }; val maxX = IntArray(H) { Int.MIN_VALUE }; var size = 0
                while (sp > 0) {
                    val i = stack[--sp]; size++
                    val x = i % W; val y = i / W
                    if (x < minX[y]) minX[y] = x; if (x > maxX[y]) maxX[y] = x
                    if (x > 0 && m[i - 1] && label[i - 1] == -1) { label[i - 1] = cur; stack[sp++] = i - 1 }
                    if (x < W - 1 && m[i + 1] && label[i + 1] == -1) { label[i + 1] = cur; stack[sp++] = i + 1 }
                    if (y > 0 && m[i - W] && label[i - W] == -1) { label[i - W] = cur; stack[sp++] = i - W }
                    if (y < H - 1 && m[i + W] && label[i + W] == -1) { label[i + W] = cur; stack[sp++] = i + W }
                }
                cur++
                if (size < 0.02f * n) continue
                val pts = ArrayList<Pair<Float, Float>>()
                for (y in 0 until H) if (minX[y] != Int.MAX_VALUE) { pts += minX[y].toFloat() to y.toFloat(); if (maxX[y] != minX[y]) pts += maxX[y].toFloat() to y.toFloat() }
                val hull = convexHull(pts)
                if (hull.size >= 4) onHull(FloatArray(hull.size * 2) { if (it % 2 == 0) hull[it / 2].first else hull[it / 2].second })
            }
        }

        private fun diagCorners(h: FloatArray): FloatArray? {
            val k = h.size / 2
            fun pick(f: (Float, Float) -> Float, maxi: Boolean): Int = (0 until k).let { r -> if (maxi) r.maxBy { f(h[it * 2], h[it * 2 + 1]) } else r.minBy { f(h[it * 2], h[it * 2 + 1]) } }
            val idx = intArrayOf(pick({ x, y -> x + y }, false), pick({ x, y -> x - y }, true), pick({ x, y -> x + y }, true), pick({ x, y -> x - y }, false))
            if (idx.toSet().size < 4) return null
            return FloatArray(8) { h[idx[it / 2] * 2 + it % 2] }
        }

        private fun reduceHull(h: FloatArray): FloatArray? {
            val p = ArrayList<FloatArray>(); for (i in 0 until h.size / 2) p += floatArrayOf(h[i * 2], h[i * 2 + 1])
            while (p.size > 4) {
                var bi = 0; var ba = Float.MAX_VALUE
                for (i in p.indices) {
                    val a = p[(i - 1 + p.size) % p.size]; val bb = p[i]; val c = p[(i + 1) % p.size]
                    val ar = abs((bb[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (bb[1] - a[1])) / 2
                    if (ar < ba) { ba = ar; bi = i }
                }
                p.removeAt(bi)
            }
            if (p.size < 4) return null
            val tl = p.minBy { it[0] + it[1] }; val br = p.maxBy { it[0] + it[1] }
            val tr = p.maxBy { it[0] - it[1] }; val bl = p.minBy { it[0] - it[1] }
            if (setOf(tl, tr, br, bl).size < 4) return null
            return floatArrayOf(tl[0], tl[1], tr[0], tr[1], br[0], br[1], bl[0], bl[1])
        }

        private fun otsu(v: FloatArray): Float {
            val lo = percentile(v, 0.01f); val hi = percentile(v, 0.99f)
            if (hi <= lo) return lo
            val hist = IntArray(64)
            for (x in v) hist[(((x.coerceIn(lo, hi) - lo) / (hi - lo)) * 63.999f).toInt()]++
            val cen = FloatArray(64) { lo + (it + 0.5f) * (hi - lo) / 64 }
            var w0 = 0.0; var m0 = 0.0; val tot = v.size.toDouble(); val mt = (0 until 64).sumOf { hist[it] * cen[it].toDouble() }
            var best = 0.0; var thr = cen[32]
            for (i in 0 until 63) {
                w0 += hist[i]; m0 += hist[i] * cen[i]
                val w1 = tot - w0; if (w0 == 0.0 || w1 == 0.0) continue
                val a = m0 / w0; val bb = (mt - m0) / w1
                val between = w0 * w1 * (a - bb) * (a - bb)
                if (between > best) { best = between; thr = cen[i] }
            }
            return thr
        }
    }

    // =================================================================================================

    private fun angDiff(a: Int, b: Int): Int { val d = abs(a - b) % 180; return min(d, 180 - d) }
    private fun angAbs(d: Float): Float { var x = (d + PI).rem(2 * PI); if (x < 0) x += 2 * PI; return abs(x - PI).toFloat() }

    private fun intersect(t1: Int, r1: Float, t2: Int, r2: Float, cs: FloatArray, sn: FloatArray): FloatArray? {
        val a1 = cs[t1]; val b1 = sn[t1]; val a2 = cs[t2]; val b2 = sn[t2]
        val det = a1 * b2 - a2 * b1
        if (abs(det) < 1e-3f) return null
        return floatArrayOf((r1 * b2 - r2 * b1) / det, (a1 * r2 - a2 * r1) / det)
    }

    private fun quad(ht1: Int, hr1: Float, ht2: Int, hr2: Float, vt1: Int, vr1: Float, vt2: Int, vr2: Float, cs: FloatArray, sn: FloatArray): FloatArray? {
        val p = listOfNotNull(
            intersect(ht1, hr1, vt1, vr1, cs, sn), intersect(ht1, hr1, vt2, vr2, cs, sn),
            intersect(ht2, hr2, vt1, vr1, cs, sn), intersect(ht2, hr2, vt2, vr2, cs, sn),
        )
        if (p.size < 4) return null
        val tl = p.minBy { it[0] + it[1] }; val br = p.maxBy { it[0] + it[1] }
        val tr = p.maxBy { it[0] - it[1] }; val bl = p.minBy { it[0] - it[1] }
        if (setOf(tl, tr, br, bl).size < 4) return null
        return floatArrayOf(tl[0], tl[1], tr[0], tr[1], br[0], br[1], bl[0], bl[1])
    }

    private fun polyArea(q: FloatArray): Float {
        var a = 0f
        for (i in 0 until 4) { val j = (i + 1) % 4; a += q[i * 2] * q[j * 2 + 1] - q[j * 2] * q[i * 2 + 1] }
        return abs(a) / 2
    }

    private fun aspect(q: FloatArray): Float {
        val wTop = hypot(q[2] - q[0], q[3] - q[1]); val wBot = hypot(q[4] - q[6], q[5] - q[7])
        val hL = hypot(q[6] - q[0], q[7] - q[1]); val hR = hypot(q[4] - q[2], q[5] - q[3])
        return ((wTop + wBot) / 2) / ((hL + hR) / 2).coerceAtLeast(1e-3f)
    }

    /** convex, corners between 50 and 130 degrees, opposite sides not wildly different (perspective) */
    private fun shapeOk(q: FloatArray): Boolean {
        var sign = 0
        for (i in 0 until 4) {
            val a = i; val b = (i + 1) % 4; val c = (i + 2) % 4
            val ux = q[b * 2] - q[a * 2]; val uy = q[b * 2 + 1] - q[a * 2 + 1]
            val vx = q[c * 2] - q[b * 2]; val vy = q[c * 2 + 1] - q[b * 2 + 1]
            val cross = ux * vy - uy * vx
            val s = if (cross > 0) 1 else -1
            if (sign == 0) sign = s else if (s != sign) return false
            val lu = hypot(ux, uy); val lv = hypot(vx, vy)
            if (lu < 8 || lv < 8) return false
            val cosA = -(ux * vx + uy * vy) / (lu * lv)
            val deg = Math.toDegrees(kotlin.math.acos(cosA.coerceIn(-1f, 1f).toDouble()))
            if (deg < 50 || deg > 130) return false
        }
        val wTop = hypot(q[2] - q[0], q[3] - q[1]); val wBot = hypot(q[4] - q[6], q[5] - q[7])
        val hL = hypot(q[6] - q[0], q[7] - q[1]); val hR = hypot(q[4] - q[2], q[5] - q[3])
        return min(wTop, wBot) / max(wTop, wBot) > 0.5f && min(hL, hR) / max(hL, hR) > 0.5f
    }

    private fun convexHull(pts: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
        val p = pts.distinct().sortedWith(compareBy({ it.first }, { it.second }))
        if (p.size < 3) return p
        fun cross(o: Pair<Float, Float>, a: Pair<Float, Float>, b: Pair<Float, Float>) = (a.first - o.first) * (b.second - o.second) - (a.second - o.second) * (b.first - o.first)
        val lower = ArrayList<Pair<Float, Float>>()
        for (x in p) { while (lower.size >= 2 && cross(lower[lower.size - 2], lower[lower.size - 1], x) <= 0) lower.removeAt(lower.size - 1); lower += x }
        val upper = ArrayList<Pair<Float, Float>>()
        for (x in p.reversed()) { while (upper.size >= 2 && cross(upper[upper.size - 2], upper[upper.size - 1], x) <= 0) upper.removeAt(upper.size - 1); upper += x }
        return lower.dropLast(1) + upper.dropLast(1)
    }

    private fun lineFit(t: FloatArray, d: FloatArray): FloatArray? {
        val n = t.size; if (n < 2) return null
        var st = 0.0; var sd = 0.0; var stt = 0.0; var std = 0.0
        for (i in 0 until n) { st += t[i]; sd += d[i]; stt += t[i] * t[i].toDouble(); std += t[i] * d[i].toDouble() }
        val den = n * stt - st * st; if (abs(den) < 1e-9) return floatArrayOf((sd / n).toFloat(), 0f)
        val c1 = (n * std - st * sd) / den; val c0 = (sd - c1 * st) / n
        return floatArrayOf(c0.toFloat(), c1.toFloat())
    }

    private fun percentile(a: FloatArray, p: Float): Float {
        if (a.isEmpty()) return 0f
        val s = a.copyOf(); s.sort(); return s[(p * (s.size - 1)).roundToInt().coerceIn(0, s.size - 1)]
    }
    private fun median(a: List<Float>): Float { val s = a.sorted(); return if (s.isEmpty()) 0f else s[s.size / 2] }

    private fun boxBlur(a: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val t = FloatArray(a.size); val o = FloatArray(a.size)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f; var n = 0
            for (k in -r..r) { val xx = x + k; if (xx in 0 until w) { s += a[y * w + xx]; n++ } }
            t[y * w + x] = s / n
        }
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f; var n = 0
            for (k in -r..r) { val yy = y + k; if (yy in 0 until h) { s += t[yy * w + x]; n++ } }
            o[y * w + x] = s / n
        }
        return o
    }

    private fun downscale(g: IntArray, w: Int, h: Int, nw: Int, nh: Int): Triple<IntArray, Int, Int> {
        val out = IntArray(nw * nh)
        for (y in 0 until nh) {
            val y0 = y * h / nh; val y1 = max(y0 + 1, (y + 1) * h / nh)
            for (x in 0 until nw) {
                val x0 = x * w / nw; val x1 = max(x0 + 1, (x + 1) * w / nw)
                var s = 0; var n = 0
                for (yy in y0 until y1) for (xx in x0 until x1) { s += g[yy * w + xx]; n++ }
                out[y * nw + x] = s / n
            }
        }
        return Triple(out, nw, nh)
    }
}
