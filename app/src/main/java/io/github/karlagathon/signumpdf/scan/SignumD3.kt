package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * "SD3" (owner 27.12.2026, a trial): what is done after [SignumD2] on a page that was photographed in poor conditions. Patterned table cloth
 * along the edge becomes white, grain on the paper goes away, and printed letters that got a faint blue from cold light are black again.
 * Pens, stamps, highlighters, logos and panels stay; a clean page is given back as it was. Plain Kotlin on ARGB pixels (tested on the JVM).
 */
object SignumD3 {
    /** below this many pixels across, a preview has no grain worth cleaning */
    private const val SMALL = 700

    fun clean(px: IntArray, w: Int, h: Int) {
        require(px.size >= w * h)
        if (minOf(w, h) < SMALL) return
        rim(px, w, h); grain(px, w, h); black(px, w, h)
    }

    private fun lum(c: Int) = ((c shr 16 and 255) * 77 + (c shr 8 and 255) * 150 + (c and 255) * 29) shr 8
    private fun chroma(c: Int): Int { val r = c shr 16 and 255; val g = c shr 8 and 255; val b = c and 255; return maxOf(r, g, b) - minOf(r, g, b) }
    private fun least(c: Int) = minOf(c shr 16 and 255, c shr 8 and 255, c and 255)

    /** connected spots (8 neighbours), kept as runs of a row, so a large page needs little memory; label 0 is not used */
    private class Spots(val w: Int, val h: Int, mask: (Int) -> Boolean) {
        var row = IntArray(1 shl 14); var from = IntArray(1 shl 14); var to = IntArray(1 shl 14); var label = IntArray(1 shl 14); var runs = 0
        val n: Int; val area: IntArray; val x0: IntArray; val y0: IntArray; val x1: IntArray; val y1: IntArray

        init {
            var parent = IntArray(1 shl 14)
            fun root(a: Int): Int { var i = a; while (parent[i] != i) { parent[i] = parent[parent[i]]; i = parent[i] }; return i }
            var before = 0; var beforeEnd = 0
            for (y in 0 until h) {
                val start = runs; var x = 0; val o = y * w; var k = before
                while (x < w) {
                    if (!mask(o + x)) { x++; continue }
                    val a = x; while (x < w && mask(o + x)) x++
                    if (runs == row.size) { val s = runs * 2; row = row.copyOf(s); from = from.copyOf(s); to = to.copyOf(s); label = label.copyOf(s); parent = parent.copyOf(s) }
                    val me = runs++; row[me] = y; from[me] = a; to[me] = x; parent[me] = me // to = first place behind the run
                    while (k < beforeEnd && to[k] < a) k++
                    var j = k
                    while (j < beforeEnd && from[j] <= x) { val p = root(j); val q = root(me); if (p != q) { if (p < q) parent[q] = p else parent[p] = q }; j++ }
                }
                before = start; beforeEnd = runs
            }
            var count = 0
            for (i in 0 until runs) { val r = root(i); label[i] = if (r == i) ++count else label[r] }
            n = count + 1; area = IntArray(n); x0 = IntArray(n) { Int.MAX_VALUE }; y0 = IntArray(n) { Int.MAX_VALUE }; x1 = IntArray(n); y1 = IntArray(n)
            for (i in 0 until runs) { val l = label[i]; area[l] += to[i] - from[i]; x0[l] = minOf(x0[l], from[i]); x1[l] = maxOf(x1[l], to[i]); y0[l] = minOf(y0[l], row[i]); y1[l] = maxOf(y1[l], row[i] + 1) }
        }
        fun wide(l: Int) = x1[l] - x0[l]
        fun high(l: Int) = y1[l] - y0[l]
        inline fun each(use: (label: Int, index: Int) -> Unit) { for (i in 0 until runs) { val o = row[i] * w; for (x in from[i] until to[i]) use(label[i], o + x) } }
        fun mask(which: BooleanArray): BooleanArray { val m = BooleanArray(w * h); for (i in 0 until runs) if (which[label[i]]) m.fill(true, row[i] * w + from[i], row[i] * w + to[i]); return m }
    }

    /** everything within a disc of [r] round what is set */
    private fun grow(m: BooleanArray, w: Int, h: Int, r: Int, value: Boolean = true): BooleanArray {
        val out = BooleanArray(m.size) { !value }
        val half = IntArray(2 * r + 1) { val d = it - r; sqrt((r * r - d * d).toDouble()).roundToInt() }
        for (y in 0 until h) {
            var x = 0; val o = y * w
            while (x < w) {
                if (m[o + x] != value) { x++; continue }
                val a = x; while (x < w && m[o + x] == value) x++
                for (d in -r..r) { val t = y + d; if (t in 0 until h) out.fill(value, t * w + maxOf(0, a - half[d + r]), t * w + minOf(w, x + half[d + r])) }
            }
        }
        return out
    }
    private fun shrink(m: BooleanArray, w: Int, h: Int, r: Int) = grow(m, w, h, r, false)

    /** how far every place is from what is set, in fifths of a pixel */
    private fun distance(m: BooleanArray, w: Int, h: Int): ShortArray {
        val d = ShortArray(m.size) { if (m[it]) 0 else 30_000 }
        fun at(x: Int, y: Int) = if (x < 0 || y < 0 || x >= w || y >= h) 30_000 else d[y * w + x].toInt()
        for (y in 0 until h) for (x in 0 until w) { val i = y * w + x; val v = d[i].toInt(); if (v == 0) continue
            d[i] = minOf(v, minOf(at(x - 1, y) + 5, at(x, y - 1) + 5), minOf(at(x - 1, y - 1) + 7, at(x + 1, y - 1) + 7)).toShort() }
        for (y in h - 1 downTo 0) for (x in w - 1 downTo 0) { val i = y * w + x; val v = d[i].toInt(); if (v == 0) continue
            d[i] = minOf(v, minOf(at(x + 1, y) + 5, at(x, y + 1) + 5), minOf(at(x + 1, y + 1) + 7, at(x - 1, y + 1) + 7)).toShort() }
        return d
    }

    /** loose specks on the paper; only where the page is really grainy */
    internal fun grain(px: IntArray, w: Int, h: Int) {
        val u = maxOf(minOf(w, h) / 210f, 1f); val size = w * h
        val solid = run { // filled places: panels, markers, logos
            val r = maxOf(2, (.45f * u).toInt()); val pale = BooleanArray(size) { lum(px[it]) < 247 || chroma(px[it]) > 10 }
            grow(grow(shrink(pale, w, h, r), w, h, r), w, h, maxOf(1, (.3f * u).toInt()))
        }
        val s = Spots(w, h) { lum(px[it]) < 205 }; val n = s.n
        val dark = IntArray(n); val sum = LongArray(n); val inside = BooleanArray(n)
        s.each { l, i -> val v = 255 - lum(px[i]); if (v > dark[l]) dark[l] = v; sum[l] += v.toLong(); if (solid[i]) inside[l] = true }
        fun mean(l: Int) = sum[l].toFloat() / s.area[l].coerceAtLeast(1)
        val strong = BooleanArray(n) { l -> l > 0 && (s.area[l] > .55f * u * u && dark[l] > 150 && mean(l) > 95 || maxOf(s.wide(l), s.high(l)) > 3.2f * u && dark[l] > 125 && mean(l) > 85) }
        val far = distance(s.mask(strong), w, h)
        val near = IntArray(n) { Int.MAX_VALUE }; s.each { l, i -> if (far[i] < near[l]) near[l] = far[i].toInt() }
        val keep = BooleanArray(n) { l ->
            if (l == 0) false else { val m = mean(l); val a = s.area[l]; val dot = dark[l] > 150 && m > 88 && a > .035f * u * u; val full = a.toFloat() / (s.wide(l) * s.high(l))
                strong[l] || inside[l] || dot && near[l] < 7.5f * u && m > 100 || dot && a > .10f * u * u && m > 118 && full > .45f }
        }
        // how grainy is the page, in fields of a centimetre? a clean paper stays as it is
        val f = 10 * u; val gh = (h / f).toInt() + 1; val gw = (w / f).toInt() + 1; val count = IntArray(gw * gh)
        for (l in 1 until n) if (!keep[l] && near[l] > 6f * u) count[((s.y0[l] + s.high(l) / 2) / f).toInt() * gw + ((s.x0[l] + s.wide(l) / 2) / f).toInt()]++
        fun mirror(a: Int, top: Int) = if (top == 1) 0 else if (a < 0) -a else if (a >= top) 2 * top - 2 - a else a
        val grainy = BooleanArray(gw * gh) { c -> var k = 0; for (dy in -1..1) for (dx in -1..1) k += count[mirror(c / gw + dy, gh) * gw + mirror(c % gw + dx, gw)]; k >= 27 }
        if (grainy.any { it }) {
            val kept = grow(s.mask(keep), w, h, maxOf(2, (.22f * u).toInt()))
            for (y in 0 until h) { val g = (y.toLong() * gh / h).toInt() * gw; for (x in 0 until w) { val i = y * w + x; if (!kept[i] && !solid[i] && grainy[g + (x.toLong() * gw / w).toInt()]) px[i] = -1 } }
        }
        // the rim: loose grey bits that touch the edge of the picture or lie right beside it
        val p = Spots(w, h) { least(px[it]) < 250 }; val tint = LongArray(p.n); val writing = IntArray(p.n) { Int.MAX_VALUE }
        p.each { l, i -> tint[l] += chroma(px[i]).toLong(); if (far[i] < writing[l]) writing[l] = far[i].toInt() }
        val d = 5 * u; val t = .8f * u
        val gone = BooleanArray(p.n) { l ->
            if (l == 0) false else { val a = p.area[l]
                val band = p.x1[l] <= d || p.x0[l] >= w - d || p.y1[l] <= d || p.y0[l] >= h - 2.2f * d
                val touch = p.x0[l] <= t || p.x1[l] >= w - t || p.y0[l] <= t || p.y1[l] >= h - t
                band && tint[l].toFloat() / a < 45 && (touch && a < 60 * u * u || (a < .6f * u * u || p.wide(l) < .8f * u) && writing[l] > 12.5f * u) }
        }
        p.each { l, i -> if (gone[l]) px[i] = -1 }
    }

    /** a strip of patterned table cloth at the edge becomes white; an even printed bar belongs to the paper and stays */
    internal fun rim(px: IntArray, w: Int, h: Int) {
        val u = minOf(w, h) / 210f
        for (side in 0..3) {
            val long = if (side < 2) h else w; val deep = minOf((16 * u).toInt(), (if (side < 2) w else h) / 3); if (deep < 8) continue
            fun at(i: Int): Int { val a = i % long; val d = i / long; return when (side) { 0 -> a * w + d; 1 -> a * w + w - 1 - d; 2 -> d * w + a; else -> (h - 1 - d) * w + a } }
            val b = IntArray(long * deep) { px[at(it)] }
            if ((0 until long).none { least(b[it]) < 246 }) continue
            val r = maxOf(1, u.toInt())
            val joined = shrink(grow(BooleanArray(b.size) { least(b[it]) < 246 }, long, deep, r), long, deep, r)
            val s = Spots(long, deep) { joined[it] }
            // the colour in the middle of a spot, and how much of the spot has that colour
            val hist = arrayOfNulls<IntArray>(s.n)
            fun asked(l: Int) = l > 0 && s.y1[l] < deep - 1 && (s.y0[l] <= .6f * u || s.high(l) > 1.5f * u)
            for (l in 1 until s.n) if (asked(l)) hist[l] = IntArray(768)
            s.each { l, i -> hist[l]?.let { q -> val c = b[i]; q[c shr 16 and 255]++; q[256 + (c shr 8 and 255)]++; q[512 + (c and 255)]++ } }
            val middle = Array(s.n) { l -> IntArray(3) { c -> val q = hist[l] ?: return@IntArray 0; var left = s.area[l] / 2; var v = 0; while (v < 255 && left >= q[c * 256 + v]) { left -= q[c * 256 + v]; v++ }; v } }
            val same = IntArray(s.n)
            s.each { l, i -> if (hist[l] != null) { val c = b[i]; val m = middle[l]; if (maxOf(abs((c shr 16 and 255) - m[0]), abs((c shr 8 and 255) - m[1]), abs((c and 255) - m[2])) < 28) same[l]++ } }
            fun even(l: Int) = same[l].toFloat() / s.area[l].coerceAtLeast(1)
            fun edge(l: Int) = l > 0 && s.y0[l] <= .6f * u && s.y1[l] < deep - 1
            val off = BooleanArray(s.n) { l -> edge(l) && !(even(l) > .62f && s.wide(l) > .25f * long && middle[l].max() - middle[l].min() > 40) }
            if (off.none { it }) continue
            // loose rest of the same cloth, as deep as the strip that is taken away
            val down = (1 until s.n).filter { edge(it) }.maxOf { s.y1[it] } + (.8f * u).toInt()
            val rest = BooleanArray(s.n) { l -> l > 0 && s.y0[l] > .6f * u && s.y1[l] <= down && s.high(l) > 1.5f * u && even(l) < .62f }
            val first = grow(s.mask(off), long, deep, 3); val second = grow(s.mask(rest), long, deep, 4)
            for (i in b.indices) if (first[i] || second[i]) px[at(i)] = -1
        }
    }

    /** printed letters that got a faint blue from cold light become black; pens, stamps and print that is blue on purpose stay */
    internal fun black(px: IntArray, w: Int, h: Int) {
        val u = minOf(w, h) / 210f; val s = Spots(w, h) { lum(px[it]) < 165 }; val n = s.n; if (n < 25) return
        val red = LongArray(n); val blue = LongArray(n)
        s.each { l, i -> red[l] += (px[i] shr 16 and 255).toLong(); blue[l] += (px[i] and 255).toLong() }
        val d = FloatArray(n) { if (it == 0) 0f else (blue[it] - red[it]).toFloat() / s.area[it] }
        val letters = (1 until n).filter { val a = s.high(it); a > u && a < 5 * u && s.wide(it) < 9 * u && s.area[it] > .15f * u * u }.sortedBy { s.y0[it] + s.high(it) / 2f }
        val mid = FloatArray(letters.size) { s.y0[letters[it]] + s.high(letters[it]) / 2f }
        // a printed line: at least seven letters of about the same height close to each other on one line
        val print = BooleanArray(n); var a = 0
        for ((k, i) in letters.withIndex()) {
            while (mid[a] < mid[k] - .9f * u) a++
            var j = a; var mates = 0
            while (j < letters.size && mid[j] < mid[k] + .9f * u && mates < 7) { val o = letters[j]; if (abs(s.x0[o] - s.x0[i]) < 60 * u && s.high(o) > .55f * s.high(i) && s.high(o) < 1.8f * s.high(i)) mates++; j++ }
            print[i] = mates >= 7
        }
        // blue on purpose measured 86..102, black under cold light 5..66 (Leo's page, 27.12.2026); a few letters of a logo are left alone
        if ((1 until n).count { print[it] && d[it] > 12 && d[it] < 62 } < 25) return
        val fix = BooleanArray(n) { print[it] && d[it] > 3 && d[it] < 74 }
        val zone = grow(s.mask(fix), w, h, maxOf(1, (1.1f * u).toInt())); val beside = BooleanArray(n); s.each { l, i -> if (zone[i]) beside[l] = true }
        for (l in 1 until n) if (beside[l] && s.high(l) < 1.6f * u && s.wide(l) < 1.6f * u && d[l] < 70) fix[l] = true
        val change = grow(s.mask(fix), w, h, 2)
        val big = grow(s.mask(BooleanArray(n) { it > 0 && (d[it] >= 74 || s.high(it) >= 5 * u || s.wide(it) >= 9 * u) }), w, h, 2)
        for (i in 0 until w * h) if (change[i] && !big[i]) { val l = lum(px[i]); val v = if (l < 120) (l * .62f).toInt() else l; px[i] = (0xff shl 24) or (v * 0x010101) }
    }
}
