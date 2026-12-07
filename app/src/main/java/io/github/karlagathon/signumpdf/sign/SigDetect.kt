package io.github.karlagathon.signumpdf.sign

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * 1.2.7 — finds handwritten signatures on a scanned page, ID card or bank card (always asked, never automatic).
 *
 * A signature is ink made by a hand, never machine print. The detector:
 * 1. finds thin dark strokes against their own surroundings (a "black-hat" filter: works on white paper, grey cards,
 *    the white strip of a bank card, any pen colour — black, blue, violet);
 * 2. removes table rules and long printed lines, and everything that is not stroke-like (photos, flags, holograms,
 *    big printed blocks);
 * 3. groups the remaining marks into lines of writing and scores each line: printed text sits on one strict baseline
 *    with letters of the same height; handwriting wanders, mixes heights and joins letters;
 * 4. optional [Hint]s from the on-device text recognition: words it reads as print are masked out, and the labels
 *    "Signature / Potpis / Unterschrift / …" point to where a signature is expected.
 * Every signature on the page is returned (a form can carry several), best first, as (left, top, right, bottom).
 */
object SigDetect {
    /** [printed]: boxes of text recognised as print (masked); [labels]: boxes of "Signature"-type labels. */
    class Hint(val printed: List<IntArray> = emptyList(), val labels: List<IntArray> = emptyList())

    /** words that label a signature place, in the app's languages (lower case, accents optional) */
    val LABEL = Regex(
        "(signature|signatur|unterschrift|potpis|потпис|подпис|podpis|podpis|firma|assinatura|handtekening|aláírás|alairas|" +
            "semn[aă]tur|imza|i̇mza|underskrift|allekirjoitus|υπογραφή|podpisu|signatura)", RegexOption.IGNORE_CASE)

    fun find(px: IntArray, w: Int, h: Int, idCard: Boolean, hint: Hint = Hint()): IntArray? =
        findAll(px, w, h, idCard, hint, 1).firstOrNull()

    /** used by "Signature from a document" — the same detector, several candidates */
    fun rank(px: IntArray, w: Int, h: Int, idCard: Boolean = false, limit: Int = 4, hint: Hint = Hint()): List<IntArray> =
        findAll(px, w, h, idCard, hint, limit)

    fun findAll(px: IntArray, w: Int, h: Int, idCard: Boolean, hint: Hint = Hint(), limit: Int = 4): List<IntArray> {
        if (w < 40 || h < 40 || px.size != w * h) return emptyList()
        val strength = strokes(px, w, h)
        val ink = BooleanArray(w * h) { strength[it] >= INK }
        removeRules(ink, w, h)
        for (b in hint.printed) clear(ink, w, h, b, 2)
        for (b in hint.labels) clear(ink, w, h, b, 2)
        // faint marks (card texture, guilloche, paper grain) are not pen strokes: relative to the page's own ink
        val floor = max(56, (percentile(strength, ink, 0.97f) * 0.30f).toInt())
        val comps = components(ink, strength, w, h).filter { it.strength >= floor }
        val lines = lines(comps)
        val scored = ArrayList<Pair<IntArray, Float>>()
        for (line in lines) {
            val hand = lineScore(line, ink, w, max(6f, min(w, h) * 0.012f))
            if (hand == PRINT) continue
            scored += box(line) to hand
        }
        // a first and a last name written apart are one signature
        val joined = joinParts(scored)
        val minWidth = w * (if (idCard) 0.09f else 0.06f)
        val out = joined.mapNotNull { (b, hand) ->
            if (b[2] - b[0] < minWidth) return@mapNotNull null
            var s = hand
            val near = hint.labels.any { nearLabel(b, it) }
            if (near) s += 0.45f
            if (idCard && (b[1] + b[3]) / 2 > h * 0.45f) s += 0.08f
            // blue / violet pen: almost never print on a card or form
            if (penShare(px, strength, w, b) > 0.3f) s += 0.3f
            s += 0.12f * ((b[2] - b[0]).toFloat() / w).coerceAtMost(0.5f)
            val need = if (near) 0.38f else ACCEPT
            if (hand >= need) b to s else null
        }
        return out.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    private const val INK = 40

    private fun percentile(v: IntArray, mask: BooleanArray, q: Float): Int {
        val hist = IntArray(256); var n = 0
        for (i in v.indices) if (mask[i]) { hist[v[i]]++; n++ }
        if (n == 0) return 0
        var acc = 0; val target = (n * q).toInt()
        for (k in 0..255) { acc += hist[k]; if (acc >= target) return k }
        return 255
    }
    private const val ACCEPT = 0.52f
    /** [lineScore] for a line that is clearly machine print */
    internal const val PRINT = -1f

    // ---------------------------------------------------------------------------------------------------- strokes

    /**
     * 0..255 per pixel: how much darker (or more coloured) a pixel is than the brightest level around it within a
     * small window — a morphological black-hat. Thin strokes score high; flat grey areas, shadows and the card body
     * score 0, whatever their absolute brightness.
     */
    internal fun strokes(px: IntArray, w: Int, h: Int): IntArray {
        val k = (max(9, min(w, h) / 45)) or 1
        val lum = IntArray(w * h)
        val low = IntArray(w * h)
        for (i in px.indices) {
            val c = px[i]; val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
            lum[i] = (r * 299 + g * 587 + b * 114) / 1000
            low[i] = min(r, min(g, b))
        }
        val cl = closing(lum, w, h, k); val cm = closing(low, w, h, k)
        return IntArray(w * h) { max(cl[it] - lum[it], (cm[it] - low[it]) * 4 / 5).coerceIn(0, 255) }
    }

    /** grey closing (max filter, then min filter) with a k×k square, separable, O(n) per pass */
    internal fun closing(a: IntArray, w: Int, h: Int, k: Int): IntArray {
        val r = k / 2
        val t = IntArray(a.size); val u = IntArray(a.size)
        slide(a, t, w, h, r, true, true); slide(t, u, w, h, r, false, true)
        slide(u, t, w, h, r, true, false); slide(t, u, w, h, r, false, false)
        return u
    }

    /** sliding max (or min) along rows ([horizontal]) or columns with a monotonic deque */
    private fun slide(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean, max: Boolean) {
        val n = if (horizontal) w else h
        val lines = if (horizontal) h else w
        val q = IntArray(n)
        for (line in 0 until lines) {
            fun at(i: Int) = if (horizontal) src[line * w + i] else src[i * w + line]
            var head = 0; var tail = 0; var next = 0
            for (i in 0 until n) {
                while (next < n && next <= i + r) {
                    val v = at(next)
                    while (tail > head && (if (max) at(q[tail - 1]) <= v else at(q[tail - 1]) >= v)) tail--
                    q[tail++] = next; next++
                }
                while (q[head] < i - r) head++
                val v = at(q[head])
                if (horizontal) dst[line * w + i] = v else dst[i * w + line] = v
            }
        }
    }

    /** table rules and long printed lines: runs longer than ~5 % of the page, removed with a 1-px margin */
    internal fun removeRules(ink: BooleanArray, w: Int, h: Int) {
        val line = BooleanArray(ink.size)
        val lh = max(20, w / 20); val lv = max(20, h / 20)
        for (y in 0 until h) { var x = 0
            while (x < w) { if (!ink[y * w + x]) { x++; continue }
                val s = x; while (x < w && ink[y * w + x]) x++
                if (x - s >= lh) for (xx in s until x) line[y * w + xx] = true } }
        for (x in 0 until w) { var y = 0
            while (y < h) { if (!ink[y * w + x]) { y++; continue }
                val s = y; while (y < h && ink[y * w + x]) y++
                if (y - s >= lv) for (yy in s until y) line[yy * w + x] = true } }
        for (y in 0 until h) for (x in 0 until w) if (line[y * w + x])
            for (dy in -1..1) for (dx in -1..1) { val xx = x + dx; val yy = y + dy; if (xx in 0 until w && yy in 0 until h) ink[yy * w + xx] = false }
    }

    private fun clear(ink: BooleanArray, w: Int, h: Int, b: IntArray, pad: Int) {
        for (y in max(0, b[1] - pad) until min(h, b[3] + pad)) for (x in max(0, b[0] - pad) until min(w, b[2] + pad)) ink[y * w + x] = false
    }

    // ------------------------------------------------------------------------------------------------- components

    /** one connected mark: bounding box (l, t, r exclusive, b exclusive), pixel count, mean stroke strength */
    internal class Comp(val l: Int, val t: Int, val r: Int, val b: Int, val n: Int, val strength: Int) {
        val w get() = r - l
        val h get() = b - t
    }

    internal fun components(ink: BooleanArray, strength: IntArray, w: Int, h: Int): List<Comp> {
        val seen = BooleanArray(ink.size)
        val stack = IntArray(ink.size)
        val out = ArrayList<Comp>()
        for (st in ink.indices) {
            if (!ink[st] || seen[st]) continue
            var sp = 0; stack[sp++] = st; seen[st] = true
            var l = w; var t = h; var r = 0; var b = 0; var n = 0; var sum = 0L
            while (sp > 0) {
                val i = stack[--sp]; val x = i % w; val y = i / w
                n++; sum += strength[i]
                if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y
                for (dy in -1..1) for (dx in -1..1) {
                    val xx = x + dx; val yy = y + dy
                    if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue
                    val j = yy * w + xx
                    if (ink[j] && !seen[j]) { seen[j] = true; stack[sp++] = j }
                }
            }
            val bw = r - l + 1; val bh = b - t + 1
            if (n < 5) continue
            // photos, flags, frames, big printed blocks: not a stroke
            val fill = n.toFloat() / (bw * bh)
            if ((bw.toLong() * bh > 0.03 * w * h && fill > 0.2f) || bh > h / 3 || bw > w * 4 / 5) continue
            if (fill > 0.55f && bw * bh > 400) continue
            out += Comp(l, t, r + 1, b + 1, n, (sum / n).toInt())
        }
        return out
    }

    /** marks that sit next to each other on one line of writing */
    internal fun lines(cs: List<Comp>): List<List<Comp>> {
        val parent = IntArray(cs.size) { it }
        fun root(i: Int): Int { var k = i; while (parent[k] != k) { parent[k] = parent[parent[k]]; k = parent[k] }; return k }
        val order = cs.indices.sortedBy { cs[it].l }
        for ((oi, i) in order.withIndex()) {
            val a = cs[i]
            if (a.h < 4) continue
            for (oj in oi + 1 until order.size) {
                val b = cs[order[oj]]
                if (b.l > a.r + 2 * max(a.h, 8)) break
                if (b.h < 3) continue
                val overlap = min(a.b, b.b) - max(a.t, b.t)
                val gap = b.l - a.r
                val big = max(a.h, b.h); val small = min(a.h, b.h)
                val centres = abs((a.t + a.b) - (b.t + b.b)) / 2
                if (overlap >= 0.35f * small && gap <= 1.1f * big && big <= 2.5f * small + 3 && centres <= 0.6f * big)
                    parent[root(i)] = root(order[oj])
            }
        }
        // small marks (dots, accents) join the line they touch
        val groups = cs.indices.groupBy { root(it) }.values.map { g -> g.map { cs[it] } }
        // 1.2.8: two printed lines chained together through an accent or a tall letter are split again by the height
        // of their letters' centres ("REPUBLIKA HRVATSKA" over "REPUBLIC OF CROATIA" looked like one wavy line)
        return groups.flatMap { splitRows(it) }
    }

    internal fun splitRows(g: List<Comp>): List<List<Comp>> {
        val tall = g.filter { it.h >= 4 }
        if (tall.size < 6) return listOf(g)
        val med = tall.map { it.h }.sorted()[tall.size / 2].toFloat()
        val top = g.minOf { it.t }; val bottom = g.maxOf { it.b }
        if (bottom - top <= 2.2f * med) return listOf(g)
        val byY = g.sortedBy { it.t + it.b }
        val rows = ArrayList<MutableList<Comp>>()
        for (c in byY) {
            val last = rows.lastOrNull()
            val centre = (c.t + c.b) / 2f
            val lastCentre = last?.let { r -> r.map { (it.t + it.b) / 2f }.average().toFloat() }
            if (last != null && lastCentre != null && centre - lastCentre <= 0.6f * med) last += c else rows += mutableListOf(c)
        }
        // a signature's loops are not rows: only real lines of several letters count; stray marks (an accent, a tall
        // letter between the lines) join the nearest real line
        val real = rows.filter { r -> r.count { it.h >= 0.6f * med } >= 3 }
        if (real.size < 2) return listOf(g)
        val out = real.map { it.toMutableList() }
        for (r in rows) if (r !in real) for (c in r) {
            val cy = (c.t + c.b) / 2f
            out.minByOrNull { row -> abs(row.map { (it.t + it.b) / 2f }.average().toFloat() - cy) }!! += c
        }
        return out
    }

    private fun box(line: List<Comp>) = intArrayOf(line.minOf { it.l }, line.minOf { it.t }, line.maxOf { it.r }, line.maxOf { it.b })

    /**
     * 0..1: how much a line of marks looks handwritten. Print: one strict baseline AND top line, letters of one
     * height, many small letters. Handwriting: wandering baseline/top, mixed heights, joined (wide) strokes.
     */
    internal fun lineScore(line: List<Comp>, ink: BooleanArray, w: Int, minLetter: Float = 6f): Float {
        val tall = line.filter { it.h >= 4 }
        if (tall.isEmpty()) return 0f
        val med = tall.map { it.h }.sorted()[tall.size / 2].toFloat()
        val main = tall.filter { it.h >= 0.6f * med }
        val b = box(line)
        val bw = b[2] - b[0]; val bh = b[3] - b[1]
        if (bw < 2.5f * med || bw < 24 || main.size > 40) return 0f
        // a photo, a hologram or several lines chained together; specks of texture
        if (bh > 4.5f * med || med < minLetter) return 0f
        if (line.map { it.strength }.average() < 66) return 0f
        val heights = main.map { it.h.toFloat() }
        val mean = heights.average().toFloat()
        val cv = sqrt(heights.map { (it - mean) * (it - mean) }.average().toFloat()) / max(mean, 1f)
        val wide = main.count { it.w > 2.4f * med }
        var resB = 0f; var resT = 0f
        if (main.size >= 3) {
            resB = residual(main.map { (it.l + it.r) / 2f }, main.map { it.b.toFloat() }) / max(med, 1f)
            resT = residual(main.map { (it.l + it.r) / 2f }, main.map { it.t.toFloat() }) / max(med, 1f)
        }
        // strict print: one baseline, one top line, one letter height
        if (main.size >= 4 && resB < 0.07f && resT < 0.14f && cv < 0.3f) return PRINT
        // 1.2.8: the full-height letters alone (broken or small pieces of letters left out) sit exactly on one line
        // with one height — print, even when some letters fell apart in a soft photo
        val full = main.filter { it.h >= 0.8f * med && it.h <= 1.25f * med }
        if (full.size >= 5 && med >= 12f && full.size >= main.size * 0.6f) {
            // share of letters whose top and bottom sit on the common line (a stray mark from the next line is
            // tolerated; handwriting wanders well beyond 6 % of the letter height)
            val mb = full.map { it.b }.sorted()[full.size / 2]; val mt = full.map { it.t }.sorted()[full.size / 2]
            val tol = max(1.5f, 0.06f * med)
            val onLine = full.count { abs(it.b - mb) <= tol && abs(it.t - mt) <= tol }
            if (onLine >= 5 && onLine >= full.size * 0.8f) return PRINT
        }
        // print in several words or sizes ("GÜLTIG BIS 12/28"): each word on its own is strictly regular
        if (printedWords(main, med) >= 0.7f) return PRINT
        var s = (resB + resT) / 0.30f * 0.55f
        s = min(s, 0.55f) + min(cv / 0.45f, 1f) * 0.2f + min(wide / 2f, 1f) * 0.3f
        // one or two marks: decide by the shape of the strokes themselves (a joined signature, a flourish)
        val shape = handwriting(ink, w, b)
        if (main.size <= 2) s = if (wide > 0) shape else 0f
        else s = max(s, shape * 0.9f)
        return s.coerceIn(0f, 1f)
    }

    /** share (by width) of the line's words that are strictly regular print; words of < 3 letters do not count */
    private fun printedWords(main: List<Comp>, med: Float): Float {
        val sorted = main.sortedBy { it.l }
        val words = ArrayList<MutableList<Comp>>()
        for (c in sorted) {
            val last = words.lastOrNull()
            if (last != null && c.l - last.maxOf { it.r } <= 0.45f * med) last += c else words += mutableListOf(c)
        }
        var printed = 0; var judged = 0
        for (wd in words) {
            if (wd.size < 3) continue
            val wm = wd.map { it.h }.sorted()[wd.size / 2].toFloat()
            val width = wd.maxOf { it.r } - wd.minOf { it.l }
            judged += width
            val xs = wd.map { (it.l + it.r) / 2f }
            val rb = residual(xs, wd.map { it.b.toFloat() }) / max(wm, 1f)
            val rt = residual(xs, wd.map { it.t.toFloat() }) / max(wm, 1f)
            val hs = wd.map { it.h.toFloat() }; val m = hs.average().toFloat()
            val cv = sqrt(hs.map { (it - m) * (it - m) }.average().toFloat()) / max(m, 1f)
            if (rb < 0.08f && rt < 0.16f && cv < 0.25f) printed += width
        }
        return if (judged == 0) 0f else printed.toFloat() / judged
    }

    /** median absolute distance from a least-squares line through (x, y) */
    private fun residual(xs: List<Float>, ys: List<Float>): Float {
        val n = xs.size
        val mx = xs.average().toFloat(); val my = ys.average().toFloat()
        var sxy = 0f; var sxx = 0f
        for (i in 0 until n) { sxy += (xs[i] - mx) * (ys[i] - my); sxx += (xs[i] - mx) * (xs[i] - mx) }
        val k = if (sxx > 0f) sxy / sxx else 0f
        val d = (0 until n).map { abs(ys[it] - (my + k * (xs[it] - mx))) }.sorted()
        return d[n / 2]
    }

    /** parts of one signature on the same line (first name, surname, a flourish) become one box */
    private fun joinParts(parts: List<Pair<IntArray, Float>>): List<Pair<IntArray, Float>> {
        val used = BooleanArray(parts.size)
        val out = ArrayList<Pair<IntArray, Float>>()
        for (i in parts.indices.sortedByDescending { parts[it].second }) {
            if (used[i] || parts[i].second < 0.3f) continue
            used[i] = true
            val box = parts[i].first.copyOf(); var score = parts[i].second
            val h0 = box[3] - box[1]
            var grew = true
            while (grew) {
                grew = false
                for (j in parts.indices) {
                    if (used[j]) continue
                    val p = parts[j].first
                    val hp = p[3] - p[1]; val hb = box[3] - box[1]
                    val overlap = min(box[3], p[3]) - max(box[1], p[1])
                    val gap = max(box[0], p[0]) - min(box[2], p[2])
                    val top = min(box[1], p[1]); val bottom = max(box[3], p[3])
                    if (overlap > 0.4f * min(hp, hb) && gap < 2.5f * max(h0, hp) && hp <= 1.4f * h0 && 2.2f * hp >= h0 * 0.5f &&
                        bottom - top <= 1.35f * h0) {
                        box[0] = min(box[0], p[0]); box[1] = top; box[2] = max(box[2], p[2]); box[3] = bottom
                        score = max(score, parts[j].second); used[j] = true; grew = true
                    }
                }
            }
            out += box to score
        }
        return out
    }

    /** right of the label on its line, or just below it */
    private fun nearLabel(b: IntArray, label: IntArray): Boolean {
        val lh = max(8, label[3] - label[1])
        val right = b[0] >= label[0] && b[0] <= label[2] + 14 * lh &&
            min(b[3], label[3] + 2 * lh) - max(b[1], label[1] - 2 * lh) > 0
        val below = b[1] >= label[1] && b[1] <= label[3] + 5 * lh && b[2] > label[0] - 2 * lh && b[0] < label[2] + 10 * lh
        return right || below
    }

    // ------------------------------------------------------------------------------------- kept from 1.2.5 / 1.2.6

    /** joins blocks on the same line that are close together (one signature written in two or three parts) */
    internal fun merge(boxes: List<IntArray>): List<IntArray> {
        val out = boxes.map { it.copyOf() }.toMutableList()
        var changed = true
        while (changed) {
            changed = false
            loop@ for (i in out.indices) for (j in i + 1 until out.size) {
                val a = out[i]; val b = out[j]
                val ha = a[3] - a[1]; val hb = b[3] - b[1]
                val overlap = minOf(a[3], b[3]) - maxOf(a[1], b[1])
                val gap = maxOf(a[0], b[0]) - minOf(a[2], b[2])
                if (overlap > 0.4f * minOf(ha, hb) && gap < 1.6f * maxOf(ha, hb)) {
                    out[i] = intArrayOf(minOf(a[0], b[0]), minOf(a[1], b[1]), maxOf(a[2], b[2]), maxOf(a[3], b[3]))
                    out.removeAt(j); changed = true; break@loop
                }
            }
        }
        return out
    }

    /** share of the block's stroke pixels in pen colours */
    private fun penShare(px: IntArray, strength: IntArray, w: Int, b: IntArray): Float {
        var ink = 0; var pen = 0
        for (y in b[1] until b[3]) for (x in b[0] until b[2]) {
            val i = y * w + x
            if (strength[i] >= INK) { ink++; if (isPen(px[i])) pen++ }
        }
        return if (ink == 0) 0f else pen.toFloat() / ink
    }

    /** blue / violet ballpoint or gel ink, clearly different from black print */
    internal fun isPen(c: Int): Boolean {
        val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
        val l = (r * 299 + g * 587 + b * 114) / 1000
        return l < 190 && b - max(r, g) >= 28
    }

    internal fun looksHandwritten(px: IntArray, w: Int, box: IntArray): Boolean = handwriting(px, w, box) >= 0.30f

    /** column top/bottom spread of the ink in a block (pixels: -1 = background; else ARGB with lum < 150 = ink) */
    internal fun handwriting(px: IntArray, w: Int, box: IntArray): Float {
        val ink = BooleanArray(px.size) { px[it] != -1 && lumOf(px[it]) < 150 }
        return handwriting(ink, w, box)
    }

    internal fun handwriting(ink: BooleanArray, w: Int, box: IntArray): Float {
        val l = box[0]; val t = box[1]; val r = box[2]; val b = box[3]
        val bw = r - l; val bh = b - t
        if (bw < 24 || bh < 8 || bw < bh * 1.2f) return 0f
        var n = 0
        val bottoms = ArrayList<Int>(); val tops = ArrayList<Int>()
        for (x in l until r) {
            var low = -1; var high = -1
            for (y in t until b) if (ink[y * w + x]) { n++; low = y; if (high < 0) high = y }
            if (low >= 0) { bottoms += low; tops += high }
        }
        val density = n.toFloat() / (bw * bh)
        if (density < 0.015f || density > 0.32f || bottoms.size < bw / 5) return 0f
        bottoms.sort(); tops.sort()
        val sb = (bottoms[bottoms.size * 9 / 10] - bottoms[bottoms.size / 10]).toFloat() / bh
        val st = (tops[tops.size * 9 / 10] - tops[tops.size / 10]).toFloat() / bh
        return ((sb + st) / 2f * 1.4f).coerceIn(0f, 1f)
    }

    private fun lumOf(c: Int) = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000

    /** the block grown a little, so the save screen starts with the whole signature */
    fun padded(box: IntArray, w: Int, h: Int): IntArray {
        val px = (box[2] - box[0]) / 8; val py = (box[3] - box[1]) / 4
        return intArrayOf(max(0, box[0] - px), max(0, box[1] - py), min(w, box[2] + px), min(h, box[3] + py))
    }
}
