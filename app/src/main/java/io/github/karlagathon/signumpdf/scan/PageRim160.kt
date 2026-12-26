package io.github.karlagathon.signumpdf.scan

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 1.6.0 (owner's video 23.12.2026, a letter photographed in the evening): what is not paper along the edge of a cut-out page.
 * Until now every edge was compared with the brightest paper in the middle of the page. The lower part of the letter lay in a soft
 * shadow, so the paper there counted as table: it was painted over line by line, right through the small print, and what was left
 * became black teeth. Now each line is compared with the paper beside it, the depth has to agree with the lines around it, and the
 * colour that is painted is that of the paper right there. Pure, so it is tested on the JVM. Sides: 0 left, 1 right, 2 top, 3 bottom.
 */
internal object PageRim160 {
    private fun at(g: IntArray, w: Int, h: Int, side: Int, a: Int, d: Int) = when (side) { 0 -> g[a * w + d]; 1 -> g[a * w + w - 1 - d]; 2 -> g[d * w + a]; else -> g[(h - 1 - d) * w + a] }

    /** the paper of the page: the bright majority in its middle */
    fun paper(g: IntArray, w: Int, h: Int): Int {
        val count = IntArray(256); var n = 0
        for (y in h / 4 until h * 3 / 4 step 3) for (x in w / 4 until w * 3 / 4 step 3) { count[g[y * w + x].coerceIn(0, 255)]++; n++ }
        if (n == 0) return 0
        var left = (n * .8).toInt().coerceAtMost(n - 1)
        for (v in 0..255) { left -= count[v]; if (left < 0) return v }
        return 255
    }

    /** how much of each side is cut away: a narrow strip that is there along most of the side */
    fun trim(g: IntArray, w: Int, h: Int, argb: IntArray? = null): IntArray {
        val paper = paper(g, w, h)
        return IntArray(4) { side ->
            // 1.7.8: a printed band in colour that reaches the edge is part of the page
            if (argb != null) { val p = printed(argb, w, h, side); if (p.count { it } > p.size / 4) return@IntArray 0 }
            val depth = if (side < 2) w else h; val length = if (side < 2) h else w
            val limit = (depth * .03).roundToInt().coerceIn(2, 36); val probe = (limit + 4).coerceAtMost(depth - 1)
            val runs = ArrayList<Int>(); var started = 0
            for (a in length / 12 until length - length / 12 step max(1, length / 240)) {
                val inner = at(g, w, h, side, a, probe)
                if (inner < max(90f, min(150f, paper * .6f))) { runs.add(0); continue }   // dark inside too: a dark page or a photo, do not guess
                val step = min(38f, max(22f, inner * .25f)); var d = 0
                while (d < limit && inner - at(g, w, h, side, a, d) >= step) d++
                if (d > 0) started++
                runs.add(d)
            }
            runs.sort()
            fun part(f: Double) = runs[((runs.size - 1) * f).roundToInt()]
            // a run that hits the limit everywhere is not an edge strip (dark border printed on the page)
            if (runs.isEmpty() || started < runs.size * .55 || runs[runs.size / 2] >= limit) 0
            // an even strip goes completely; of a wedge only what is there nearly everywhere, so nothing of the page goes with it
            else ((if (part(.9) - part(.1) <= 6) part(.9) else part(.25)) + 1).coerceAtMost(limit)
        }
    }

    /** [runs]: for each side and line how many pixels from outside are not paper; [level]: the brightness of the paper beside them */
    class Rim(val runs: Array<IntArray>, val level: Array<IntArray>, val paper: Int) { val any get() = runs.any { r -> r.any { it > 0 } } }

    /**
     * 1.7.8 (owner's letter with a violet band at its side, 26.12.2026: "as if somebody had gone over it with a brush"): the crop ran through the
     * band, so the band began at the very edge and was taken for the table. Tables and wood are grey, black or brown; what is violet, pink,
     * red, blue or green at the edge is print. The answer is given for every line of the side, smoothed over its neighbours.
     */
    fun printed(argb: IntArray, w: Int, h: Int, side: Int): BooleanArray {
        val depth = if (side < 2) w else h; val length = if (side < 2) h else w; val far = max(4, depth / 90); val deep = min(depth, max(6, depth * 5 / 100))
        val grey = IntArray(w * h / 7 + 1) { val c = argb[min(it * 7, w * h - 1)]; (c shr 16 and 255) * 77 + (c shr 8 and 255) * 150 + (c and 255) * 29 shr 8 }; grey.sort()
        val dark = grey[grey.size * 7 / 10] * 72 / 100 // clearly darker than the paper
        val one = IntArray(length) { a ->
            // the first dark places from outside; light lettering may stand right at the edge
            var r = 0; var g = 0; var b = 0; var n = 0; var d = 1
            while (d < deep && n < far) { val c = at(argb, w, h, side, a, d++); val cr = c shr 16 and 255; val cg = c shr 8 and 255; val cb = c and 255
                if (cr * 77 + cg * 150 + cb * 29 shr 8 < dark) { r += cr; g += cg; b += cb; n++ } else if (n >= 1) break } // what comes after a light gap is something else (a chair, the margin, then the band)
            if (n < 2) return@IntArray 0
            r /= n; g /= n; b /= n; val top = max(r, max(g, b)); val low = min(r, min(g, b))
            if (top < max(46, dark * 52 / 100) || (top - low) < top * .24f) 0 else {
                // orange, brown and yellow can be wood; everything else is a printing colour
                val span = (top - low).toFloat(); val hue = when (top) { r -> ((g - b) / span * 60 + 360) % 360; g -> (b - r) / span * 60 + 120; else -> (r - g) / span * 60 + 240 }
                if (hue > 8 && hue < 78) 0 else 1 } }
        val near = max(6, length / 36); val sum = IntArray(length + 1); for (a in 0 until length) sum[a + 1] = sum[a] + one[a]
        // a band along most of the side is one piece: a dim or damaged place in it is print too
        if (sum[length] * 5 >= length * 2) return BooleanArray(length) { true }
        return BooleanArray(length) { a -> val from = max(0, a - near); val to = min(length, a + near + 1); (sum[to] - sum[from]) * 2 > to - from }
    }

    fun wedges(g: IntArray, w: Int, h: Int, argb: IntArray? = null): Rim? {
        val paper = paper(g, w, h); if (paper < 100) return null
        val runs = Array(4) { IntArray(if (it < 2) h else w) }; val levels = Array(4) { IntArray(if (it < 2) h else w) }
        for (side in 0 until 4) {
            val depth = if (side < 2) w else h; val length = if (side < 2) h else w
            val limit = (depth * .07).roundToInt().coerceAtLeast(2); val to = min(depth, limit * 3); if (to <= limit) continue
            val strip = IntArray(to - limit)
            val own = IntArray(length) { a -> for (d in strip.indices) strip[d] = at(g, w, h, side, a, limit + d); strip.sort(); strip[(strip.size * .75).toInt()] }
            val near = max(4, length / 40)
            // 1.7.3: a run is only table when paper follows it; under the letters of a printed band the band follows (owner's folder, 25.12.2026)
            val printed = BooleanArray(length)
            val raw = IntArray(length) { a ->
                val level = middle(own, a, near); levels[side][a] = level
                if (level < paper * .5f) 0 else {
                    val cut = level - max(26f, level * .2f); var d = 0
                    while (d < limit && at(g, w, h, side, a, d) < cut) d++
                    // a run that reaches the limit is not a wedge but content or a dark page border: leave the line
                    if (d in 1 until limit) {
                        var light = 0; var seen = 0
                        for (e in d + 1..min(depth - 1, d + limit)) { seen++; if (at(g, w, h, side, a, e) >= cut) light++ }
                        if (light * 10 < seen * 6) { printed[a] = true; d = 0 }
                        // 1.7.7 (owner's list, 26.12.2026): the light falls off softly towards a lifted lower edge, so paper there was "table" and the
                        // small print was painted over in stripes. A table ends with a step; in a shadow the paper just outside is about as bright as just inside
                        else if (upper(g, w, h, side, a, 0, d) >= upper(g, w, h, side, a, d + 1, min(depth, d + 11)) * .8f) { printed[a] = true; d = 0 }
                    }
                    if (d < limit) d else 0
                }
            }
            tableBeforeMargin(g, w, h, side, limit, paper)?.let { t -> for (a in 0 until length) if (t[a] > 0 && raw[a] == 0) { raw[a] = t[a]; levels[side][a] = max(paper, at(g, w, h, side, a, min(depth - 1, t[a] + 2))); printed[a] = false } }
            val around = max(4, length / 90)
            for (a in 0 until length) { val m = middle(raw, a, around); runs[side][a] = if (printed[a]) 0 else if (raw[a] == 0) m else min(raw[a], m + 2) }
            if (runs[side].count { it > 0 } < length / 5) runs[side].fill(0)
            // 1.7.8: beside a printed band the strip further in is dark; the colour to paint with is that of the margin right there
            for (a in 0 until length) runs[side][a].let { d -> if (d > 0) levels[side][a] = max(levels[side][a], at(g, w, h, side, a, min(depth - 1, d + 2))) }
            if (argb != null) { val p = printed(argb, w, h, side); for (a in 0 until length) if (p[a]) runs[side][a] = 0 }
            // 1.6.2: a small dark corner alone (the corner of the sheet was folded or cut off)
            if (side < 2) for (end in listOf(false, true)) corner(g, w, h, side, end, limit, levels[side])?.let { c -> for ((i, d) in c.withIndex()) { val a = if (end) length - 1 - i else i; runs[side][a] = max(runs[side][a], d) } }
        }
        return Rim(runs, levels, paper).takeIf { it.any }
    }

    /**
     * The table seen at one corner: how deep it is in each line, counted from the corner. Only something really dark that begins in the
     * corner itself, gets smaller and ends soon; a printed frame or a dark page runs on and is left alone.
     */
    private fun corner(g: IntArray, w: Int, h: Int, side: Int, end: Boolean, limit: Int, level: IntArray): IntArray? {
        val length = if (side < 2) h else w; val most = (length * .09).roundToInt().coerceAtLeast(3); val out = ArrayList<Int>(); var white = 0; var top = 0
        for (i in 0 until most) { val a = if (end) length - 1 - i else i; val cut = level[a] * .55f; var d = 0
            while (d < limit && at(g, w, h, side, a, d) < cut) d++
            if (d >= limit) return null
            top = max(top, d); out.add(d); white = if (d == 0) white + 1 else 0
            if (i == 3 && top < 2) return null
            if (white >= 3 && top >= 2) return IntArray(out.size) { k -> val r = out[k]; if (r > 0) r + 1 else 0 }.also { it2 -> if (it2.count { v -> v > 0 } < 2) return null } }
        return null
    }

    /**
     * 1.7.8 (owner's letterhead on a dark chair): a coloured band lies close to the edge, so the lines were not looked at and a dark
     * wedge of the chair stayed above it. The wedge begins at the very edge, ends in one step on the white margin, and its depth
     * changes evenly from line to line; under lettering in a dark band the depth jumps, so that is left alone.
     */
    private fun tableBeforeMargin(g: IntArray, w: Int, h: Int, side: Int, limit: Int, paper: Int): IntArray? {
        val length = if (side < 2) h else w; val dark = paper * .42f; val white = paper * .74f
        val found = IntArray(length) { a ->
            var d = 0; while (d < limit && at(g, w, h, side, a, d) < dark) d++
            if (d < 2 || d >= limit) 0 else {
                var e = d; while (e < min(d + 4, limit + 4) && at(g, w, h, side, a, e) < white) e++
                if (e < d + 4 && at(g, w, h, side, a, e + 1) >= white) e else 0
            }
        }
        val near = max(10, length / 40); val out = IntArray(length); var any = false
        for (a in 0 until length) if (found[a] > 0) {
            var same = 0; var seen = 0
            for (k in max(0, a - near)..min(length - 1, a + near)) { seen++; if (found[k] > 0 && kotlin.math.abs(found[k] - found[a]) <= 1 + kotlin.math.abs(k - a) / 8) same++ }
            if (same * 10 >= seen * 9) { out[a] = found[a]; any = true }
        }
        // a single line that did not fit (a crumb, a hair) goes with those beside it
        val steady = out.copyOf()
        for (a in 0 until length) if (steady[a] == 0) { val m = middle(steady, a, 6); if (m > 0) out[a] = m }
        return if (any) out else null
    }

    /** how bright the paper between the letters is from [from] until [to] */
    private fun upper(g: IntArray, w: Int, h: Int, side: Int, a: Int, from: Int, to: Int): Int {
        if (to <= from) return 0
        val p = IntArray(to - from) { at(g, w, h, side, a, from + it) }; p.sort(); return p[((p.size - 1) * .75f).toInt()]
    }

    private fun middle(v: IntArray, at: Int, r: Int): Int { val p = v.copyOfRange(max(0, at - r), min(v.size, at + r + 1)); p.sort(); return p[p.size / 2] }
}
