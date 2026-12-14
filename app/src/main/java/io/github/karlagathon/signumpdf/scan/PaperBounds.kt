package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs

/**
 * beta.28 (owner 14.12.2026: a scanned form with a blanket strip on both sides — "it must know what is the
 * document and what is the picture around it").
 *
 * Paper is smooth: between letters and lines most small blocks of a page are even and light. Fabric, carpet, wood
 * grain and similar backgrounds are textured everywhere. Columns (and rows) at the border of a flattened page in which
 * almost no block is smooth are background and are cut away — only as a contiguous strip from the edge, at most 35 %
 * per side, and only when the strip is at least two blocks wide. Nothing is drawn or changed, only where to cut.
 */
object PaperBounds {
    /** left, top, right, bottom as fractions of the picture (0,0,1,1 = nothing to cut) */
    fun find(px: IntArray, w: Int, h: Int): FloatArray {
        val none = floatArrayOf(0f, 0f, 1f, 1f)
        if (w < 64 || h < 64) return none
        // work on ~400 px wide gray
        val tw = 400; val th = (h.toLong() * tw / w).toInt().coerceAtLeast(64)
        val g = FloatArray(tw * th)
        for (y in 0 until th) for (x in 0 until tw) {
            val p = px[(y * h / th) * w + (x * w / tw)]
            g[y * tw + x] = (((p shr 16) and 255) * 299 + ((p shr 8) and 255) * 587 + (p and 255) * 114) / 1000f
        }
        val b = 8; val bw = tw / b; val bh = th / b
        if (bw < 8 || bh < 8) return none
        val smooth = Array(bh) { BooleanArray(bw) }
        for (by in 0 until bh) for (bx in 0 until bw) {
            var tex = 0.0; var lum = 0.0
            for (yy in 0 until b) for (xx in 0 until b) {
                val x = bx * b + xx; val y = by * b + yy
                val v = g[y * tw + x]
                // difference to the 3 x 3 mean = fine texture
                var s = 0f; var n = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val xn = (x + dx).coerceIn(0, tw - 1); val yn = (y + dy).coerceIn(0, th - 1)
                    s += g[yn * tw + xn]; n++
                }
                tex += abs(v - s / n); lum += v
            }
            val area = (b * b).toDouble()
            smooth[by][bx] = tex / area < 2.5 && lum / area > 150
        }
        fun side(v: FloatArray): Int {
            val lim = (v.size * .35f).toInt()
            var i = 0
            while (i < lim && v[i] > .95f) i++          // the blank margin of a PDF page around the picture
            var j = i
            // one mixed column where the page margin and the background meet
            if (j + 1 < lim && v[j] < .4f && v[j + 1] < .2f) j++
            while (j < lim && v[j] < .2f) j++           // textured background
            return if (j - i >= 2) j else 0
        }
        val cols = FloatArray(bw) { x -> (0 until bh).count { smooth[it][x] }.toFloat() / bh }
        val l = side(cols); val r = bw - side(cols.reversedArray())
        if (r - l < 4) return none
        val rows = FloatArray(bh) { y -> (l until r).count { smooth[y][it] }.toFloat() / (r - l) }
        val t = side(rows); val bt = bh - side(rows.reversedArray())
        if (bt - t < 4) return none
        return floatArrayOf(l.toFloat() / bw, t.toFloat() / bh, r.toFloat() / bw, bt.toFloat() / bh)
    }

    /** the part [l, t, r, b] (fractions of the flattened page) of the crop quad TL, TR, BR, BL */
    fun shrink(q: FloatArray, f: FloatArray): FloatArray {
        fun at(u: Float, v: Float): Pair<Float, Float> {
            val tx = q[0] + (q[2] - q[0]) * u; val ty = q[1] + (q[3] - q[1]) * u
            val bx = q[6] + (q[4] - q[6]) * u; val by = q[7] + (q[5] - q[7]) * u
            return (tx + (bx - tx) * v) to (ty + (by - ty) * v)
        }
        val pts = listOf(at(f[0], f[1]), at(f[2], f[1]), at(f[2], f[3]), at(f[0], f[3]))
        return FloatArray(8) { i -> if (i % 2 == 0) pts[i / 2].first else pts[i / 2].second }
    }

    fun cuts(f: FloatArray) = f[0] > 0f || f[1] > 0f || f[2] < 1f || f[3] < 1f
}
