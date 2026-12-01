package io.github.karlagathon.signumpdf.scan

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Finds a document's four corners in a grayscale image, also on a light background (white paper on a white
 * desk): blurred Sobel edges with non-maximum suppression -> orientation-aware Hough lines -> every pair of
 * "horizontal" and "vertical" lines is a candidate quadrilateral -> scored by how much of its four sides is
 * really covered by edges, its size and its shape. Pure Kotlin on an IntArray so it runs on camera frames and
 * in unit tests. Corners are normalized (0..1) in the order TL, TR, BR, BL.
 */
object QuadDetector {
    enum class Kind { DOCUMENT, CARD, BOOK }

    private const val WORK = 256

    /** [gray] 0..255 values, row-major, [w] x [h]. */
    fun detect(gray: IntArray, w: Int, h: Int, kind: Kind = Kind.DOCUMENT): FloatArray? {
        if (w < 16 || h < 16) return null
        val s = WORK.toFloat() / max(w, h)
        val (g, W, H) = if (s < 1f) downscale(gray, w, h, (w * s).roundToInt().coerceAtLeast(8), (h * s).roundToInt().coerceAtLeast(8)) else Triple(gray, w, h)
        val b = blur(g, W, H)
        // Sobel
        val mag = FloatArray(W * H); val ang = FloatArray(W * H)
        for (y in 1 until H - 1) for (x in 1 until W - 1) {
            val i = y * W + x
            val gx = (b[i - W + 1] + 2 * b[i + 1] + b[i + W + 1]) - (b[i - W - 1] + 2 * b[i - 1] + b[i + W - 1])
            val gy = (b[i + W - 1] + 2 * b[i + W] + b[i + W + 1]) - (b[i - W - 1] + 2 * b[i - W] + b[i - W + 1])
            mag[i] = hypot(gx.toFloat(), gy.toFloat()); ang[i] = atan2(gy.toFloat(), gx.toFloat())
        }
        // threshold: strong part of the gradient distribution, with an absolute floor (faint paper edges count)
        val sorted = mag.copyOf().also { it.sort() }
        val thr = max(5f, sorted[(sorted.size * 0.70f).toInt()])
        val edge = BooleanArray(W * H)
        for (y in 2 until H - 2) for (x in 2 until W - 2) {
            val i = y * W + x; val m = mag[i]; if (m < thr) continue
            // non-maximum suppression along the gradient
            val a = ang[i]; val dx = cos(a); val dy = sin(a)
            val ox = dx.roundToInt(); val oy = dy.roundToInt()
            if (m >= mag[i + oy * W + ox] && m >= mag[i - oy * W - ox]) edge[i] = true
        }
        // dilated edge map with orientation for side support
        val near = BooleanArray(W * H)
        for (y in 1 until H - 1) for (x in 1 until W - 1) if (edge[y * W + x]) for (k in -1..1) for (l in -1..1) near[(y + k) * W + x + l] = true

        // Hough: theta 0..179 deg (line normal), rho in [-diag, diag]
        val diag = hypot(W.toDouble(), H.toDouble()).toInt() + 1
        val nr = 2 * diag + 1
        val acc = IntArray(180 * nr)
        val cs = FloatArray(180) { cos(it * PI / 180).toFloat() }; val sn = FloatArray(180) { sin(it * PI / 180).toFloat() }
        for (y in 0 until H) for (x in 0 until W) {
            val i = y * W + x; if (!edge[i]) continue
            var t0 = Math.toDegrees(ang[i].toDouble()).roundToInt()
            if (t0 < 0) t0 += 180; if (t0 >= 180) t0 -= 180
            for (dt in -12..12) {
                val t = (t0 + dt + 180) % 180
                val r = (x * cs[t] + y * sn[t]).roundToInt() + diag
                acc[t * nr + r]++
            }
        }
        // peaks with non-maximum suppression
        data class L(val t: Int, val r: Float, val votes: Int)
        val minVotes = (min(W, H) * if (kind == Kind.CARD) 0.10f else 0.16f).toInt()
        val peaks = ArrayList<L>()
        val order = acc.indices.filter { acc[it] >= minVotes }.sortedByDescending { acc[it] }
        for (idx in order) {
            val t = idx / nr; val r = idx % nr - diag
            if (peaks.any { p -> angDiff(p.t, t) < 5 && abs(p.r - (if (abs(p.t - t) > 90) -r else r)) < 7 }) continue
            peaks += L(t, r.toFloat(), acc[idx])
            if (peaks.size >= 60) break
        }
        val hor = peaks.filter { it.t in 45..134 }.take(24)
        val ver = peaks.filter { it.t !in 45..134 }.take(24)

        val cands = ArrayList<FloatArray>()
        for (i in hor.indices) for (j in i + 1 until hor.size) for (k in ver.indices) for (l in k + 1 until ver.size) {
            val q = quad(hor[i].t, hor[i].r, hor[j].t, hor[j].r, ver[k].t, ver[k].r, ver[l].t, ver[l].r, cs, sn) ?: continue
            cands += q
        }
        // the old bright-region guess is still a good candidate on dark backgrounds
        brightRegion(b, W, H)?.let { cands += it }

        val minArea = when (kind) { Kind.CARD -> 0.035f; else -> 0.10f }
        var best: FloatArray? = null; var bestScore = 0f
        for (q in cands) {
            val area = polyArea(q) / (W * H)
            if (area < minArea || area > 1.02f) continue
            if (!shapeOk(q)) continue
            // corners may sit slightly outside the frame (document cut off), but not far
            if ((0 until 4).any { q[it * 2] < -0.04f * W || q[it * 2] > 1.04f * W || q[it * 2 + 1] < -0.04f * H || q[it * 2 + 1] > 1.04f * H }) continue
            val sup = FloatArray(4) { side -> support(q, side, near, W, H) }
            val sortedSup = sup.sorted()
            if (sortedSup[1] < 0.45f || sortedSup[0] < 0.2f) continue
            // a side that is part of a much longer line (table edge, desk edge) is probably not the paper's edge
            val eff = FloatArray(4) { side -> sup[side] * (1f - extension(q, side, near, W, H)) }
            var score = eff.average().toFloat() * (0.8f + min(area, 0.9f))
            if (kind == Kind.CARD) {
                val ar = aspect(q).let { if (it < 1f) 1f / it else it }
                score *= 1f / (1f + abs(ar - 1.586f) * 1.5f)
            }
            if (score > bestScore) { bestScore = score; best = q }
        }
        val q = best ?: return null
        return FloatArray(8) { i -> (q[i] / if (i % 2 == 0) W else H).coerceIn(0f, 1f) }
    }

    /** Splits a book's two facing pages: left = TL, top-middle, bottom-middle, BL; right = the other half. */
    fun splitBook(q: FloatArray): Pair<FloatArray, FloatArray> {
        val tm = floatArrayOf((q[0] + q[2]) / 2, (q[1] + q[3]) / 2)
        val bm = floatArrayOf((q[4] + q[6]) / 2, (q[5] + q[7]) / 2)
        return floatArrayOf(q[0], q[1], tm[0], tm[1], bm[0], bm[1], q[6], q[7]) to floatArrayOf(tm[0], tm[1], q[2], q[3], q[4], q[5], bm[0], bm[1])
    }

    // ---------------------------------------------------------------- helpers

    private fun angDiff(a: Int, b: Int): Int { val d = abs(a - b) % 180; return min(d, 180 - d) }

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
        // order TL, TR, BR, BL by x+y and x-y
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

    /** fraction of a side's length (inside the image) that lies on detected edges */
    private fun support(q: FloatArray, side: Int, near: BooleanArray, W: Int, H: Int): Float {
        val a = side; val b = (side + 1) % 4
        val x0 = q[a * 2]; val y0 = q[a * 2 + 1]; val x1 = q[b * 2]; val y1 = q[b * 2 + 1]
        val n = 64; var hit = 0; var inside = 0
        for (k in 2 until n - 2) { // skip the corners themselves
            val t = k.toFloat() / n
            val x = (x0 + (x1 - x0) * t).roundToInt(); val y = (y0 + (y1 - y0) * t).roundToInt()
            if (x < 1 || y < 1 || x >= W - 1 || y >= H - 1) continue
            inside++
            if (near[y * W + x]) hit++
        }
        // a side running along the frame border (document cut off) gets neutral support
        if (inside < (n - 4) / 3) return 0.5f
        return hit.toFloat() / inside
    }

    /** edge support of the side's line continued beyond both corners (30 % of its length) */
    private fun extension(q: FloatArray, side: Int, near: BooleanArray, W: Int, H: Int): Float {
        val a = side; val b = (side + 1) % 4
        val ax = q[a * 2]; val ay = q[a * 2 + 1]; val bx = q[b * 2]; val by = q[b * 2 + 1]
        val len = hypot(bx - ax, by - ay); if (len < 1f) return 0f
        val ux = (bx - ax) / len; val uy = (by - ay) / len
        var hit = 0; var inside = 0
        for ((px, py, sg) in listOf(Triple(ax, ay, -1f), Triple(bx, by, 1f))) {
            for (k in 3 until (len * 0.3f).toInt()) {
                val x = (px + sg * ux * k).roundToInt(); val y = (py + sg * uy * k).roundToInt()
                if (x < 1 || y < 1 || x >= W - 1 || y >= H - 1) break
                inside++; if (near[y * W + x]) hit++
            }
        }
        return if (inside >= 6) hit.toFloat() / inside else 0f
    }

    private fun brightRegion(g: IntArray, w: Int, h: Int): FloatArray? {
        val hist = IntArray(256); g.forEach { hist[it.coerceIn(0, 255)]++ }
        val total = g.size; var sum = 0.0; for (i in 0..255) sum += i * hist[i].toDouble()
        var sumB = 0.0; var wB = 0; var best = 0.0; var thr = 128
        for (t in 0..255) {
            wB += hist[t]; if (wB == 0) continue
            val wF = total - wB; if (wF == 0) break
            sumB += t * hist[t].toDouble()
            val mB = sumB / wB; val mF = (sum - sumB) / wF
            val between = wB.toDouble() * wF * (mB - mF) * (mB - mF)
            if (between > best) { best = between; thr = t }
        }
        val label = IntArray(total) { -1 }; val stack = IntArray(total)
        var bestLabel = -1; var bestSize = 0; var cur = 0
        for (start in 0 until total) {
            if (g[start] <= thr || label[start] != -1) continue
            var sp = 0; stack[sp++] = start; label[start] = cur; var size = 0
            while (sp > 0) {
                val i = stack[--sp]; size++
                val x = i % w; val y = i / w
                if (x > 0 && g[i - 1] > thr && label[i - 1] == -1) { label[i - 1] = cur; stack[sp++] = i - 1 }
                if (x < w - 1 && g[i + 1] > thr && label[i + 1] == -1) { label[i + 1] = cur; stack[sp++] = i + 1 }
                if (y > 0 && g[i - w] > thr && label[i - w] == -1) { label[i - w] = cur; stack[sp++] = i - w }
                if (y < h - 1 && g[i + w] > thr && label[i + w] == -1) { label[i + w] = cur; stack[sp++] = i + w }
            }
            if (size > bestSize) { bestSize = size; bestLabel = cur }
            cur++
        }
        if (bestLabel < 0) return null
        val frac = bestSize.toFloat() / total
        if (frac < 0.1f || frac > 0.97f) return null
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
        fun p(i: Int) = floatArrayOf((i % w) + 0.5f, (i / w) + 0.5f)
        return p(tl) + p(tr) + p(br) + p(bl)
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

    private fun blur(g: IntArray, w: Int, h: Int): IntArray {
        val t = IntArray(g.size); val o = IntArray(g.size)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0; var n = 0
            for (k in -2..2) { val xx = x + k; if (xx in 0 until w) { s += g[y * w + xx]; n++ } }
            t[y * w + x] = s / n
        }
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0; var n = 0
            for (k in -2..2) { val yy = y + k; if (yy in 0 until h) { s += t[yy * w + x]; n++ } }
            o[y * w + x] = s / n
        }
        return o
    }

    /** ARGB pixels to 0..255 luminance */
    fun luminance(px: IntArray): IntArray = IntArray(px.size) { i ->
        val c = px[i]; (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000
    }

    @Suppress("unused") private fun sq(x: Float) = sqrt(x)
}
