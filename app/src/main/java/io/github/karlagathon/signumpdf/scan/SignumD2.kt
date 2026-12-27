package io.github.karlagathon.signumpdf.scan

/**
 * "Signum D2" (owner 26.12.2026): the Document Colour idea without a model. The paper is found by its own colour, so a
 * yellow form becomes white too; printed stripes, panels, stamps and signatures are not paper and keep their
 * colour. A very faint watermark is cleaned away (owner: it looked like a stain). Plain Kotlin on ARGB pixels, so it is tested without a phone.
 */
object SignumD2 {
    private const val CELLS = 220

    fun clean(px: IntArray, w: Int, h: Int) {
        require(px.size >= w * h)
        if (w < 16 || h < 16) return
        val cell = maxOf(4, maxOf(w, h) / CELLS)
        val gw = (w + cell - 1) / cell
        val gh = (h + cell - 1) / cell
        if (colouredPage(px, w, h)) { evenLight(px, w, h, cell, gw, gh); return }
        val paper = paperLight(px, w, h, cell, gw, gh)
        val flat = ByteArray(w * h) // brightness against the paper, 200 = paper
        val x0 = IntArray(w); val x1 = IntArray(w); val tx = FloatArray(w)
        for (x in 0 until w) {
            val f = ((x + .5f) / cell - .5f).coerceIn(0f, (gw - 1).toFloat())
            x0[x] = f.toInt(); x1[x] = minOf(gw - 1, x0[x] + 1); tx[x] = f - x0[x]
        }
        // first pass: the light is taken out of every channel
        val row = Array(3) { FloatArray(gw) }
        for (y in 0 until h) {
            val f = ((y + .5f) / cell - .5f).coerceIn(0f, (gh - 1).toFloat())
            val y0 = f.toInt(); val y1 = minOf(gh - 1, y0 + 1); val ty = f - y0
            for (c in 0..2) for (g in 0 until gw) row[c][g] = paper[c][y0 * gw + g] * (1 - ty) + paper[c][y1 * gw + g] * ty
            for (x in 0 until w) {
                val i = y * w + x
                val p = px[i]
                val t = tx[x]; val a = x0[x]; val b = x1[x]
                var fr = (p shr 16 and 255) * FULL / (row[0][a] * (1 - t) + row[0][b] * t)
                var fg = (p shr 8 and 255) * FULL / (row[1][a] * (1 - t) + row[1][b] * t)
                var fb = (p and 255) * FULL / (row[2][a] * (1 - t) + row[2][b] * t)
                // glare: brighter than the paper in every channel is never print; on yellowish paper it would come out blue
                if (fr >= FULL && fg >= FULL && fb >= FULL) { fr = FULL; fg = FULL; fb = FULL }
                // 1.7.8 (owner's red letterhead turned pink): where the light under a printed area was guessed too low, all three
                // channels go down together; cutting off only the brightest one would change the colour
                val most = maxOf(fr, fg, fb); val room = 255f - (255f - FULL) * ((((most - minOf(fr, fg, fb)) / most.coerceAtLeast(1f)) - .14f) / .11f).coerceIn(0f, 1f) // no step, or a marker gets blotches
                if (most > room) { val down = room / most; fr *= down; fg *= down; fb *= down }
                val r = (fr + .5f).toInt(); val g = (fg + .5f).toInt(); val bl = (fb + .5f).toInt()
                px[i] = (0xff shl 24) or (r shl 16) or (g shl 8) or bl
                flat[i] = minOf(255, (r * 77 + g * 150 + bl * 29) shr 8).toByte()
            }
        }
        clearHaze(px, flat, w, h)
        // thin strokes: how much darker a spot is than what closes over it
        val radius = maxOf(2, minOf(w, h) / 420)
        val closed = extreme(extreme(flat, w, h, radius, true), w, h, radius, false)
        // how light the page is round every cell: paper with writing on it, or a dark printed field
        var ground = FloatArray(gw * gh)
        for (gy in 0 until gh) for (gx in 0 until gw) {
            var sum = 0L; var k = 0
            for (y in gy * cell until minOf(h, gy * cell + cell) step 2) for (x in gx * cell until minOf(w, gx * cell + cell) step 2) { sum += flat[y * w + x].toInt() and 255; k++ }
            ground[gy * gw + gx] = sum / (k.coerceAtLeast(1) * FULL)
        }
        repeat(3) { ground = blur(ground, gw, gh) }
        val ink = penColours(px, flat, closed, w, h)
        // 1.7.8: faint crumbs of a light, rough table along the rim: near the edge of the page only what has real ink in it stays
        val least = IntArray(gw * gh) { c -> var m = 255; val cx = c % gw; val cy = c / gw
            for (y in cy * cell until minOf(h, cy * cell + cell)) for (x in cx * cell until minOf(w, cx * cell + cell)) m = minOf(m, flat[y * w + x].toInt() and 255); m }
        val crumbs = BooleanArray(gw * gh) { c -> val cx = c % gw; val cy = c / gw
            minOf(cx, gw - 1 - cx) < gw * .045f && (-1..1).all { dy -> (-1..1).all { dx -> least[(cy + dy).coerceIn(0, gh - 1) * gw + (cx + dx).coerceIn(0, gw - 1)] > FULL * .5f } } }
        // second pass: tone, colour, ink
        var above = IntArray(w); var here = IntArray(w)
        for (x in 0 until w) { above[x] = flat[x].toInt() and 255 }
        for (y in 0 until h) {
            val yb = minOf(h - 1, y + 1)
            for (x in 0 until w) here[x] = flat[y * w + x].toInt() and 255
            for (x in 0 until w) {
                val i = y * w + x
                val l = here[x] / FULL
                val xa = maxOf(0, x - 1); val xc = minOf(w - 1, x + 1)
                val around = (above[xa] + above[x] + above[xc] + here[xa] + here[x] + here[xc] +
                    (flat[yb * w + xa].toInt() and 255) + (flat[yb * w + x].toInt() and 255) + (flat[yb * w + xc].toInt() and 255)) / (9f * FULL)
                val p = px[i]
                var r = (p shr 16 and 255) / FULL; var g = (p shr 8 and 255) / FULL; var b = (p and 255) / FULL
                val chroma = maxOf(r, g, b) - minOf(r, g, b)
                val stroke = ((closed[i].toInt() and 255) - here[x]) / FULL
                // paper and its grain: white
                if (chroma < .09f && (l >= WHITE || (l > .85f && around >= .865f) || crumbs[minOf(gh - 1, y / cell) * gw + minOf(gw - 1, x / cell)])) { px[i] = -1; continue }
                val coloured = ((chroma - .08f) / .14f).coerceIn(0f, 1f)
                // brightness: text darker, very pale print (watermark) stays, coloured areas as they are
                var v = when {
                    l >= WHITE -> 1f
                    l >= KEEP -> KEEP + (l - KEEP) / (WHITE - KEEP) * (1f - KEEP)
                    else -> KEEP * Math.pow((l / KEEP).toDouble(), 1.0 + .55 * (1 - coloured)).toFloat()
                }
                // a pale grey watermark or crease that is no stroke goes softly to white, so no patch stays round a word
                if (chroma < .09f && stroke < .07f && l > .765f) v += (1f - v) * ((l - .765f) / .035f).coerceAtMost(1f)
                v += (l.coerceAtMost(1f) - v) * coloured * coloured // a panel or highlighter keeps its own lightness
                // unsharp on edges only
                val edge = l - around
                if (kotlin.math.abs(edge) > .045f) v = (v + edge * .7f).coerceIn(0f, 1f)
                // a pale marker is lifted only as far as its brightest channel allows, or orange turns yellow in blotches
                if (coloured > 0f) { val most = maxOf(r, g, b) * (if (l > .004f) v / l else 0f); if (most > 1f) v += (v / most - v) * coloured }
                // a coloured pen (red, green, blue) is told from black before it is darkened, else red turns brown (owner's colour sheet, 26.12.2026)
                val round = ground[minOf(gh - 1, y / cell) * gw + minOf(gw - 1, x / cell)] // a pen writes on paper; what lies between light letters on a dark field is no pen
                var pen = 0f; var calm = 1f
                if (stroke > .10f && round > .52f && !ink.rule[i]) {
                    val spot = minOf(ink.h - 1, y / ink.cell) * ink.w + minOf(ink.w - 1, x / ink.cell)
                    // right beside a pen stroke lies paper; the grain of a printed colour is no pen, or the colour gets blotches (owner's lifebelt, 26.12.2026)
                    pen = ink.sure[spot] * ((round - .52f) / .12f).coerceAtMost(1f) * maxOf(((closed[i].toInt() and 255) / FULL - .76f) / .10f, (.50f - l) / .10f).coerceIn(0f, 1f)
                    if (pen > 0f) {
                        // the whole stroke has one colour: a spot the camera saw almost black gets the colour of its stroke
                        val m0 = .299f * r + .587f * g + .114f * b
                        val deep = ((1f - l) / .45f).coerceIn(0f, 1f) * pen
                        if (ink.blue[spot]) calm = 1f - BLUE_CALM * deep // owner: the blue was a little too loud
                        r += (maxOf(0f, m0 + ink.r[spot]) - r) * deep; g += (maxOf(0f, m0 + ink.g[spot]) - g) * deep; b += (maxOf(0f, m0 + ink.b[spot]) - b) * deep
                    }
                }
                if (stroke > .10f) v *= 1f - ((stroke - .10f) / .30f).coerceAtMost(1f) * .28f * (1f - pen)
                // a very dark blue or green ballpoint is lifted a little, or nobody sees that it is not black (26.12.2026)
                if (pen > 0f) v += (minOf(1f, maxOf(l * .98f, .15f)) - v) * pen
                val lum = if (pen > 0f) .299f * r + .587f * g + .114f * b else l
                val k = if (lum > .004f) v / lum else 0f
                if (pen > 0f) { val add = v - lum; r += add; g += add; b += add } else { r *= k; g *= k; b *= k }
                val m = .299f * r + .587f * g + .114f * b
                // grey and black ink loses the colour cast of the camera; colours stay, thin pens get richer
                // printed areas keep exactly the colour they have (owner: his letterhead is raspberry pink, not red); only thin pens are freshened
                val s = if (pen > 0f) 1f + .25f * pen else if (chroma < .06f || (stroke > .10f && chroma < .12f)) .35f else 1f
                r = (m + (r - m) * s).coerceIn(0f, 1f) * calm; g = (m + (g - m) * s).coerceIn(0f, 1f) * calm; b = (m + (b - m) * s).coerceIn(0f, 1f) * calm
                // a printed area is never lighter than it looks on the paper (owner 26.12.2026: "do not make the colours too light"): strong, bright colours
                // are taken down evenly, so their hue stays; highlighters and pale tints are left alone
                if (coloured > 0f && pen == 0f) {
                    val high = maxOf(r, g, b); val low = minOf(r, g, b)
                    val strong = ((high - low) / high.coerceAtLeast(.01f) - .28f) / .17f
                    val sure = strong.coerceIn(0f, 1f) * ((.78f - l) / .14f).coerceIn(0f, 1f)
                    val down = if (high > DEEP) 1f - (1f - (DEEP + (high - DEEP) * .35f) / high) * sure else 1f
                    r *= down; g *= down; b *= down
                    // owner 26.12.2026: "every colour a little darker, 22 %, but leave the signatures alone": thin strokes are not touched here
                    // around: the mean of the spot, or the grain of a print would come out in blotches; a stroke counts only on paper
                    val thin = 1f - ((stroke - .12f) / .08f).coerceIn(0f, 1f) * ((round - .72f) / .12f).coerceIn(0f, 1f)
                    val more = minOf(1f, (1f - tint(high, low, around) * thin) / down).coerceAtLeast(.88f - .10f * ((down - .88f) / .12f).coerceIn(0f, 1f))
                    r *= more; g *= more; b *= more
                }
                px[i] = (0xff shl 24) or ((r * 255f + .5f).toInt() shl 16) or ((g * 255f + .5f).toInt() shl 8) or (b * 255f + .5f).toInt()
            }
            val swap = above; above = here; here = swap
        }
    }

    /** 0 = grey or black ink, 1 = surely a coloured pen. Black ink never leans to blue in a photo, so little is enough; warm light makes it reddish, so red needs more */
    private fun coloured(r: Float, g: Float, b: Float, reddish: Float): Float {
        val top = maxOf(r, g, b); val chroma = top - minOf(r, g, b)
        val blue = if (b > r && b > g) ((b - (r + g) / 2 - .040f) / .030f).coerceIn(0f, 1f) else 0f
        val red = ((r - g - reddish) / .025f).coerceIn(0f, 1f) * ((r - b - .020f) / .020f).coerceIn(0f, 1f) // black ink in lamp light stays below this
        return maxOf(blue, red, ((chroma - .08f - (reddish - .040f) * (if (r > g) 1f else 0f)) / .05f).coerceIn(0f, 1f) * ((chroma / top.coerceAtLeast(.02f) - .20f) / .12f).coerceIn(0f, 1f))
    }

    /** colour of the pen around every small cell: how sure it is a coloured one, and how far each channel lies from its grey */
    private class Ink(val w: Int, val h: Int, val cell: Int, size: Int) { val rule = BooleanArray(size); val blue = BooleanArray(w * h); val sure = FloatArray(w * h); val r = FloatArray(w * h); val g = FloatArray(w * h); val b = FloatArray(w * h) }

    /**
     * 1.7.8 (owner: "blue signatures are the hardest"): thin ballpoint is almost black in a photo, and spot by spot half of a blue stroke
     * looked black. The colour is now taken from all the ink of a stroke near a spot. Coloured rims of black print cancel out
     * in this mean, so print stays black. Long straight rules of a table are left out, or a signature on a line would turn grey.
     */
    private fun penColours(px: IntArray, flat: ByteArray, closed: ByteArray, w: Int, h: Int): Ink {
        val cell = maxOf(2, minOf(w, h) / 500); val iw = (w + cell - 1) / cell; val ih = (h + cell - 1) / cell
        val out = Ink(iw, ih, cell, w * h); val n = iw * ih
        fun inked(i: Int) = (closed[i].toInt() and 255) - (flat[i].toInt() and 255) > .16f * FULL
        val rule = out.rule; val long = maxOf(24, w / 22)
        // a long straight run is a rule only when it is grey or black itself; a straight line of a coloured pen is ink
        fun mark(start: Int, step: Int, size: Int) {
            var r = 0L; var g = 0L; var b = 0L
            for (k in 0 until size) { val p = px[start + k * step]; r += p shr 16 and 255; g += p shr 8 and 255; b += p and 255 }
            val full = size * FULL
            if (coloured(r / full, g / full, b / full, .040f) < .5f) for (k in 0 until size) rule[start + k * step] = true
        }
        for (y in 0 until h) { var from = 0; for (x in 0..w) if (x == w || !inked(y * w + x)) { if (x - from >= long) mark(y * w + from, 1, x - from); from = x + 1 } }
        // down the page, but read line by line: jumping from line to line is slow on a phone
        val since = IntArray(w)
        for (y in 0..h) for (x in 0 until w) if (y == h || !inked(y * w + x)) { if (y - since[x] >= long) mark(since[x] * w + x, w, y - since[x]); since[x] = y + 1 }
        var sr = FloatArray(n); var sg = FloatArray(n); var sb = FloatArray(n); var count = FloatArray(n)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (rule[i] || !inked(i)) continue
            val p = px[i]; val c = (y / cell) * iw + x / cell
            sr[c] += (p shr 16 and 255) / FULL; sg[c] += (p shr 8 and 255) / FULL; sb[c] += (p and 255) / FULL; count[c] += 1f
        }
        val mark = together(count, iw, ih, 3)
        val sums = Array((mark.maxOrNull() ?: 0) + 1) { FloatArray(4) }
        for (c in 0 until n) if (mark[c] > 0) { val o = sums[mark[c]]; o[0] += sr[c]; o[1] += sg[c]; o[2] += sb[c]; o[3] += count[c] }
        val word = sums.map { if (it[3] < 16f) null else Word(it[0] / it[3], it[1] / it[3], it[2] / it[3], it[3]) }
        decide(word.filterNotNull())
        // the edge of a stroke lies a cell or two beside its ink
        val side = IntArray(n); for (y in 0 until ih) for (x in 0 until iw) { val c = y * iw + x; if (mark[c] == 0) continue
            for (yy in maxOf(0, y - 1)..minOf(ih - 1, y + 1)) for (xx in maxOf(0, x - 1)..minOf(iw - 1, x + 1)) { val k = yy * iw + xx; if (mark[k] == 0 && side[k] == 0) side[k] = mark[c] } }
        for (c in 0 until n) if (mark[c] == 0) mark[c] = side[c]
        fun spread(times: Int) = repeat(times) { sr = blur(sr, iw, ih); sg = blur(sg, iw, ih); sb = blur(sb, iw, ih); count = blur(count, iw, ih) }
        spread(3)
        val nr = sr; val ng = sg; val nb = sb; val near = count
        // the same over a few letters: the thin end of a coloured stroke belongs to its word. On a grid of a third, so it costs nothing
        val ww = (iw + 2) / 3; sr = wide(sr, iw, ih); sg = wide(sg, iw, ih); sb = wide(sb, iw, ih); count = wide(count, iw, ih)
        // small black print is often a little reddish in a photo (owner's letter with captions, 26.12.2026); on a page with much black ink, red has to be surer
        var black = 0; var all = 0
        for (c in 0 until n) if (near[c] >= .15f) { all++; val r = nr[c] / near[c]; val g = ng[c] / near[c]; val b = nb[c] / near[c]; if (maxOf(r, g, b) - minOf(r, g, b) < .05f) black++ }
        // print and pen that touch are one mark with two colours; its mean says nothing, so there the spots decide alone
        val odd = FloatArray(word.size); val whole = FloatArray(word.size)
        for (c in 0 until n) { val w = word[mark[c]] ?: continue; if (w.pen <= 0f || near[c] < .15f) continue
            whole[mark[c]] += near[c]; if (w.leans(nr[c] / near[c], ng[c] / near[c], nb[c] / near[c]) < .45f) odd[mark[c]] += near[c] }
        for (q in word.indices) word[q]?.let { if (odd[q] > whole[q] * .16f) it.pen = 0f }
        val reddish = if (black > all * .3f) .085f else .040f
        for (c in 0 until n) {
            if (near[c] < .02f) continue
            var r = nr[c] / near[c]; var g = ng[c] / near[c]; var b = nb[c] / near[c]
            var sure = if (near[c] < .15f) 0f else coloured(r, g, b, reddish)
            val far = c / iw / 3 * ww + c % iw / 3
            if (sure < 1f && count[far] > .2f) {
                val wr = sr[far] / count[far]; val wg = sg[far] / count[far]; val wb = sb[far] / count[far]
                // only where the spot itself leans the same way a little; black print beside a signature does not
                val lean = if (wb > wr) ((b - (r + g) / 2 - .012f) / .014f).coerceIn(0f, 1f) else ((r - g - reddish * .55f) / .014f).coerceIn(0f, 1f) * (if (r > b) 1f else 0f)
                val word = coloured(wr, wg, wb, reddish) * lean
                if (word > sure) { sure = word; r = wr; g = wg; b = wb }
            }
            word[mark[c]]?.let { w ->
                if (w.plain && r >= b && maxOf(r, g, b) - minOf(r, g, b) < .17f) sure = 0f // the reddish end of a black stroke
                else if (w.pen > sure) {
                    // only where the spot leans the same way: black print that touches a signature stays black
                    val same = w.pen * ((w.leans(r, g, b) - .20f) / .25f).coerceIn(0f, 1f)
                    if (same > sure) { sure = same; r = w.cr; g = w.cg; b = w.cb }
                }
            }
            if (sure <= 0f) continue
            // a blue pen over a pink watermark is still a blue pen
            if (b > r && r > g + .25f * (b - g) && b - g < .16f) r = g + .25f * (b - g)
            out.blue[c] = b > g && r <= g + .4f * (b - g)
            val m = .299f * r + .587f * g + .114f * b
            val chroma = maxOf(r, g, b) - minOf(r, g, b)
            val violet = b > g && r > g && !out.blue[c] && b > r * .8f && chroma > .12f // printed violet bands keep their own colour
            val rich = if (violet) 1f else maxOf(1.45f, .42f / chroma).coerceAtMost(4.2f) // never paler than a pen on paper looks
            out.sure[c] = sure; out.r[c] = (r - m) * rich; out.g[c] = (g - m) * rich; out.b[c] = (b - m) * rich
        }
        return out
    }

    /** the ink of one letter or joined word: mean colour, and what it was decided to be */
    internal class Word(val r: Float, val g: Float, val b: Float, val ink: Float) {
        val blue get() = b - (r + g) / 2; val red get() = r - g; val warm get() = g - b
        /** 0..1 surely a blue or red pen */
        var pen = 0f
        /** black or grey ink, brown only from the lamp */
        var plain = false
        /** how far it stands from black ink under this lamp */
        var lean = 0f; var lampBlue = 0f; var lampRed = 0f
        fun leans(r: Float, g: Float, b: Float) = if (cb > cr) (b - (r + g) / 2 - lampBlue) / lean else (r - g - lampRed) / lean
        /** its colour without the lamp */
        var cr = r; var cg = g; var cb = b
    }

    /**
     * Owner's pens under strong lamps (26.12.2026: "first it is right, then the blue turns black"): there blue ink is nearly black, and spot by spot half of a
     * word was taken for black. Over a whole letter the noise is gone, and black ink on the same page shows what the lamp does to a colour. Blue then stands
     * clearly above it, on every sample; brown (red, green and blue going down in equal steps) is black in warm light, a red pen has equal green and blue. Pure (tested).
     */
    internal fun decide(words: List<Word>) {
        val grey = words.filter { it.red > -.02f && it.red < .06f && it.blue > -.13f && it.blue < .012f }
        val known = grey.isNotEmpty() && grey.sumOf { it.ink.toDouble() } > words.sumOf { it.ink.toDouble() } * .10
        fun mid(f: (Word) -> Float) = if (known) median(FloatArray(grey.size) { f(grey[it]) }) else 0f
        val m = { w: Word -> .299f * w.r + .587f * w.g + .114f * w.b }
        val lr = mid { it.r - m(it) }; val lg = mid { it.g - m(it) }; val lb = mid { it.b - m(it) }
        val lampBlue = minOf(0f, lb - (lr + lg) / 2); val lampRed = maxOf(0f, lr - lg)
        // a pen stands apart from black ink. When there are many words in between, black print is slowly getting bluish across the page: that is the light
        // (a letter from another phone, 26.12.2026), and a faint blue word is left as it is
        val edge = lampBlue + .036f
        val top = if (known) FloatArray(grey.size) { grey[it].blue }.also { it.sort() }[(grey.size - 1) * 9 / 10] else 0f // the bluest of the black words
        val between = words.sumOf { if (it.red < .06f && it.blue > top + .012f && it.blue < edge) it.ink.toDouble() else 0.0 }
        val faint = words.sumOf { if (it.red < .06f && it.blue >= edge && it.blue < .07f) it.ink.toDouble() else 0.0 }
        val light = known && between > faint * .8
        for (w in words) {
            val blue = if (w.b <= w.g || w.red >= .06f || (light && w.blue < .07f)) 0f
                else if (!known) ((w.blue - .012f) / .008f).coerceIn(0f, 1f) // black ink alone never leans to blue
                else minOf((w.blue - lampBlue - .040f) / .010f, (w.blue - .008f) / .006f).coerceIn(0f, 1f)
            val red = ((w.red - maxOf(0f, lampRed - .015f) - .062f) / .018f).coerceIn(0f, 1f) * ((w.red - 2.1f * w.warm) / (.4f * w.warm.coerceAtLeast(.004f))).coerceIn(0f, 1f) * ((w.warm + .008f) / .008f).coerceIn(0f, 1f) // small print in a photo is reddish too, but towards violet
            w.pen = maxOf(blue, red)
            if (w.pen > 0f) { 
                w.cr = w.r - lr; w.cg = w.g - lg; w.cb = w.b - lb; w.lampBlue = lampBlue; w.lampRed = lampRed
                w.lean = maxOf(.01f, if (w.cb > w.cr) w.blue - lampBlue else w.red - lampRed)
            }
            else w.plain = w.r >= w.g - .012f && w.g >= w.b - .012f && w.r - w.b < .17f && w.red < maxOf(.045f, 2.1f * w.warm)
        }
    }

    /** every cell with ink gets the number of its letter or word (from 1); cells up to [reach] apart belong together */
    private fun together(count: FloatArray, w: Int, h: Int, reach: Int): IntArray {
        val out = IntArray(w * h); val stack = IntArray(w * h); var next = 0
        for (i in out.indices) {
            if (count[i] <= 0f || out[i] != 0) continue
            next++; out[i] = next; var top = 0; stack[top++] = i
            while (top > 0) {
                val c = stack[--top]; val x = c % w; val y = c / w
                for (yy in maxOf(0, y - reach)..minOf(h - 1, y + reach)) for (xx in maxOf(0, x - reach)..minOf(w - 1, x + reach)) {
                    val k = yy * w + xx
                    if (out[k] == 0 && count[k] > 0f) { out[k] = next; stack[top++] = k }
                }
            }
        }
        return out
    }

    private const val TINT = .22f
    /** how much darker a printed colour is made: highlighters and pale tints stay clean (yellow would turn olive), what is dark already hardly changes; the hue stays */
    internal fun tint(high: Float, low: Float, light: Float): Float =
        TINT * ((.82f - light) / .12f).coerceIn(0f, 1f) * (((high - low) / high.coerceAtLeast(.01f) - .16f) / .26f).coerceIn(0f, 1f) * ((high - .22f) / .26f).coerceIn(0f, 1f)

    private const val DEEP = .76f // what is brighter in a strong printed colour is taken down (his FEK letter: 235 in the scan, 204 on the paper; good scans stay)
    private const val BLUE_CALM = .22f // how much darker blue ink is made (owner chose 22 % of 15, 22 and 30, 26.12.2026)
    /**
     * 1.7.8 (owner's letter under a lamp, 26.12.2026: "the colours are too light"): stray light in the lens lies like a haze over the whole
     * picture, so black print is grey and every colour is washed out. How much there is can be read from the blackest print of the page:
     * it is taken off every channel. Only when the page has enough black print, so pens and markers alone are never misread.
     */
    private fun clearHaze(px: IntArray, flat: ByteArray, w: Int, h: Int) {
        val count = IntArray(256); var all = 0
        for (y in h / 20 until h - h / 20 step 2) for (x in w / 20 until w - w / 20 step 2) {
            all++
            val i = y * w + x; val p = px[i]; val r = p shr 16 and 255; val g = p shr 8 and 255; val b = p and 255
            if (maxOf(r, g, b) - minOf(r, g, b) < .10f * FULL) count[flat[i].toInt() and 255]++
        }
        // the blackest neutral places, a few of ten thousand
        var acc = 0; var black = 0; while (black < 255) { acc += count[black]; if (acc * 2500L >= all) break; black++ }
        val haze = black / FULL
        if (haze < .09f || haze > .36f) return
        // real print has much of about the same black, not only a dot
        var print = 0; for (v in black..minOf(255, black + (.16f * FULL).toInt())) print += count[v]
        if (print * 200L < all) return
        val off = haze * FULL; val k = 1f / (1f - haze); val map = IntArray(256) { ((it - off) * k + .5f).toInt().coerceIn(0, 255) }
        for (i in 0 until w * h) {
            val p = px[i]; val r = map[p shr 16 and 255]; val g = map[p shr 8 and 255]; val b = map[p and 255]
            px[i] = (0xff shl 24) or (r shl 16) or (g shl 8) or b
            flat[i] = minOf(255, (r * 77 + g * 150 + b * 29) shr 8).toByte()
        }
    }

    private const val FULL = 232f   // value of the paper itself in the levelled picture (room above it for glare)
    private const val KEEP = .80f  // print darker than this is made a little stronger
    private const val EVEN = .75   // how much of the light is taken out of a page in one colour; a little stays, or its edges glow
    private const val WHITE = .875f // from here on it is paper

    private fun saturation(p: Int): Float {
        val r = p shr 16 and 255; val g = p shr 8 and 255; val b = p and 255
        val top = maxOf(r, g, b)
        return if (top == 0) 0f else (top - minOf(r, g, b)) / top.toFloat()
    }

    /**
     * A card or cover printed in one strong colour (owner's green card, 26.12.2026) is not paper that should turn white. Most of the page
     * is coloured, and it is either no paper colour at all or has print that is lighter than the page itself. Yellow forms stay paper.
     */
    internal fun colouredPage(px: IntArray, w: Int, h: Int): Boolean {
        val step = maxOf(1, minOf(w, h) / 200)
        val r = ArrayList<Float>(); val g = ArrayList<Float>(); val b = ArrayList<Float>()
        var seen = 0; var strong = 0
        for (y in h / 20 until h - h / 20 step step) for (x in w / 20 until w - w / 20 step step) {
            val p = px[y * w + x]
            seen++
            if (saturation(p) < .30f || luma(p) < 24) continue
            strong++
            r.add((p shr 16 and 255).toFloat()); g.add((p shr 8 and 255).toFloat()); b.add((p and 255).toFloat())
        }
        if (seen == 0 || strong < seen * .6f) return false
        val mr = median(r.toFloatArray()); val mg = median(g.toFloatArray()); val mb = median(b.toFloatArray())
        val top = maxOf(mr, mg, mb).coerceAtLeast(1f)
        val yellow = mb <= mr && mb <= mg && minOf(mr, mg) > top * .78f
        val page = .299f * mr + .587f * mg + .114f * mb
        var light = 0
        for (y in h / 20 until h - h / 20 step step) for (x in w / 20 until w - w / 20 step step) {
            val p = px[y * w + x]
            if (luma(p) > page * 1.3f && saturation(p) < .22f) light++
        }
        return if (yellow) light > seen * .02f else (top - minOf(mr, mg, mb)) / top > .36f || light > seen * .02f
    }

    /**
     * The light is made even with one factor for all three channels, so every colour stays the colour it is. 1.7.8 (owner's blue box,
     * 26.12.2026): only what has the page's own colour tells about the light; lettering and a second, darker blue are print. The light
     * is a smooth curve over the whole page, so a printed pattern keeps its lighter and darker parts, and light lettering becomes white.
     */
    private fun evenLight(px: IntArray, w: Int, h: Int, cell: Int, gw: Int, gh: Int) {
        fun share(p: Int, c: Int): Float { val r = p shr 16 and 255; val g = p shr 8 and 255; val b = p and 255; return (if (c == 0) r else if (c == 1) g else b) / (r + g + b).coerceAtLeast(1).toFloat() }
        val step = maxOf(1, minOf(w, h) / 300)
        // the page's own colour, and the lightest print on it
        val own = Array(3) { ArrayList<Float>() }
        for (y in 0 until h step step) for (x in 0 until w step step) { val p = px[y * w + x]; if (saturation(p) >= .30f && luma(p) >= 24) for (c in 0..2) own[c].add(share(p, c)) }
        val hue = FloatArray(3) { median(own[it].toFloatArray()) }
        fun ofPage(p: Int) = saturation(p) >= .22f && (0..2).all { kotlin.math.abs(share(p, it) - hue[it]) < .035f }
        // brightness of every cell that has this colour, over places from -1 to 1
        val us = ArrayList<Float>(); val vs = ArrayList<Float>(); val ls = ArrayList<Float>()
        for (gy in 0 until gh) for (gx in 0 until gw) {
            var sum = 0L; var k = 0; var all = 0
            for (y in gy * cell until minOf(h, gy * cell + cell) step 2) for (x in gx * cell until minOf(w, gx * cell + cell) step 2) { val p = px[y * w + x]; all++; if (ofPage(p)) { sum += luma(p); k++ } }
            if (k * 10 >= all * 8 && sum > 0) { us.add((gx + .5f) / gw * 2 - 1); vs.add((gy + .5f) / gh * 2 - 1); ls.add(kotlin.math.ln(sum.toFloat() / k)) }
        }
        val curve = if (ls.size >= 40) surface(us, vs, ls) else DoubleArray(6)
        fun light(u: Double, v: Double) = curve[0] + curve[1] * u + curve[2] * v + curve[3] * u * u + curve[4] * u * v + curve[5] * v * v
        val middle = if (ls.isEmpty()) 0.0 else { val m = FloatArray(ls.size) { light(us[it].toDouble(), vs[it].toDouble()).toFloat() }; median(m).toDouble() }
        // light lettering tells the colour of the lamp and how far the page can be lifted
        val page = if (ls.isEmpty()) 0.0 else Math.exp(middle)
        val lr = ArrayList<Float>(); val lg = ArrayList<Float>(); val lb = ArrayList<Float>(); val tops = ArrayList<Float>()
        for (y in h / 40 until h - h / 40 step step) for (x in w / 40 until w - w / 40 step step) {
            val p = px[y * w + x]; val k = Math.exp(EVEN * (middle - light((x + .5) / w * 2 - 1, (y + .5) / h * 2 - 1))).toFloat().coerceIn(.6f, 1.8f)
            tops.add(maxOf(p shr 16 and 255, p shr 8 and 255, p and 255) * k)
            if (luma(p) > page * 1.45 && saturation(p) < .30f && !ofPage(p)) { lr.add((p shr 16 and 255) * k); lg.add((p shr 8 and 255) * k); lb.add((p and 255) * k) }
        }
        tops.sort()
        val lamp = FloatArray(3) { 1f }; var warm = false
        var high = if (tops.isEmpty()) 246f else tops[((tops.size - 1) * .99f).toInt()]
        if (lr.size > tops.size / 150) {
            val white = floatArrayOf(median(lr.toFloatArray()), median(lg.toFloatArray()), median(lb.toFloatArray())); val best = maxOf(white[0], white[1], white[2])
            // only the yellow light of a room lamp is taken out; bluish daylight stays, or a green card gets lighter than it is (owner 26.12.2026)
            warm = white[0] > white[2] * 1.03f
            if (warm) for (c in 0..2) lamp[c] = (best / white[c].coerceAtLeast(1f)).coerceIn(1f, 1.3f)
            high = best
        }
        val even = if (warm) EVEN else .5 // otherwise the page stays closer to the photo
        val lift = (246f / high.coerceAtLeast(1f)).coerceIn(1f, if (warm) 1.15f else 1.04f)
        for (y in 0 until h) {
            val v = (y + .5) / h * 2 - 1
            for (x in 0 until w) {
                val k = lift * Math.exp(even * (middle - light((x + .5) / w * 2 - 1, v))).toFloat().coerceIn(.6f, 1.8f)
                val p = px[y * w + x]
                var r = (p shr 16 and 255) * k * lamp[0]; var g = (p shr 8 and 255) * k * lamp[1]; var b = (p and 255) * k * lamp[2]
                val most = maxOf(r, g, b); val least = minOf(r, g, b)
                if (most > 255f) { val down = 255f / most; r *= down; g *= down; b *= down }
                // the colour a little fresher: away from its own grey, so the hue stays; lettering and glare are not coloured, nothing is clipped
                val m = .299f * r + .587f * g + .114f * b
                var fresh = 1f + .22f * (((most - least) / most.coerceAtLeast(1f) - .30f) / .16f).coerceIn(0f, 1f)
                val low = m - minOf(r, g, b); val up = maxOf(r, g, b) - m
                if (low > 0f) fresh = minOf(fresh, maxOf(1f, m * .92f / low))
                if (up > 0f) fresh = minOf(fresh, maxOf(1f, (250f - m) / up))
                val dark = 1f - tint(most.coerceAtMost(255f) / 255f, least / most.coerceAtLeast(1f) * most.coerceAtMost(255f) / 255f, m / 255f)
                fun out(c: Float) = ((m + (c - m) * fresh) * dark + .5f).toInt().coerceIn(0, 255)
                px[y * w + x] = (0xff shl 24) or (out(r) shl 16) or (out(g) shl 8) or out(b)
            }
        }
    }

    /** a smooth curve through the brightness of the page; places far from it (glare, a pattern) count less in the second and third round */
    private fun surface(us: List<Float>, vs: List<Float>, ls: List<Float>): DoubleArray {
        val n = ls.size; val weight = DoubleArray(n) { 1.0 }; var c = DoubleArray(6)
        repeat(3) {
            val m = Array(6) { DoubleArray(7) }
            for (i in 0 until n) {
                val u = us[i].toDouble(); val v = vs[i].toDouble(); val f = doubleArrayOf(1.0, u, v, u * u, u * v, v * v)
                for (a in 0..5) { for (b in 0..5) m[a][b] += weight[i] * f[a] * f[b]; m[a][6] += weight[i] * f[a] * ls[i] }
            }
            for (a in 1..5) m[a][a] += n * .002 // a page that is only partly seen does not get a wild curve
            for (a in 0..5) {
                var best = a; for (q in a..5) if (kotlin.math.abs(m[q][a]) > kotlin.math.abs(m[best][a])) best = q
                val t = m[a]; m[a] = m[best]; m[best] = t
                if (kotlin.math.abs(m[a][a]) < 1e-9) return DoubleArray(6).also { it[0] = ls.average() }
                for (b in 0..5) if (b != a) { val k = m[b][a] / m[a][a]; for (j in a..6) m[b][j] -= k * m[a][j] }
            }
            c = DoubleArray(6) { m[it][6] / m[it][it] }
            for (i in 0 until n) { val u = us[i]; val v = vs[i]; val off = ls[i] - (c[0] + c[1] * u + c[2] * v + c[3] * u * u + c[4] * u * v + c[5] * v * v); weight[i] = 1.0 / (1.0 + off * off / .01) }
        }
        return c
    }

    private fun median(values: FloatArray): Float = values.also { it.sort() }.let { if (it.isEmpty()) 0f else it[it.size / 2] }

    /** the colour of the bare paper under every cell, per channel */
    private fun paperLight(px: IntArray, w: Int, h: Int, cell: Int, gw: Int, gh: Int): Array<FloatArray> {
        val n = gw * gh
        val seen = Array(3) { FloatArray(n) }
        val light = FloatArray(n)
        val histogram = IntArray(256)
        for (gy in 0 until gh) for (gx in 0 until gw) {
            val xa = gx * cell; val ya = gy * cell; val xb = minOf(w, xa + cell); val yb = minOf(h, ya + cell)
            histogram.fill(0)
            var count = 0
            for (y in ya until yb) for (x in xa until xb) { histogram[luma(px[y * w + x])]++; count++ }
            var acc = 0; var from = 255
            for (v in 0..255) { acc += histogram[v]; if (acc > count * .7f) { from = v; break } }
            var r = 0L; var g = 0L; var b = 0L; var k = 0
            for (y in ya until yb) for (x in xa until xb) {
                val p = px[y * w + x]
                if (luma(p) >= from) { r += p shr 16 and 255; g += p shr 8 and 255; b += p and 255; k++ }
            }
            val i = gy * gw + gx
            val d = maxOf(1, k)
            seen[0][i] = r.toFloat() / d; seen[1][i] = g.toFloat() / d; seen[2][i] = b.toFloat() / d
            light[i] = (.299f * r + .587f * g + .114f * b) / d
        }
        val top = light.copyOf().also { it.sort() }[(n * .85f).toInt().coerceAtMost(n - 1)].coerceAtLeast(1f)
        val bright = (0 until n).filter { light[it] >= top * .9f }
        // the paper's own colour (white, yellow, pink ...) as share of its brightness
        val tint = FloatArray(3) { c -> median(FloatArray(bright.size) { seen[c][bright[it]] / light[bright[it]].coerceAtLeast(1f) }) }
        fun like(i: Int, allowed: Float): Boolean {
            val l = light[i].coerceAtLeast(1f)
            return (0..2).all { kotlin.math.abs(seen[it][i] / l - tint[it]) < allowed }
        }
        // paper grows from the bright places through soft changes of light; a printed box has a hard edge and stops it
        val isPaper = BooleanArray(n)
        val queue = IntArray(n)
        var tail = 0
        for (i in bright) if (like(i, .055f)) { isPaper[i] = true; queue[tail++] = i }
        var head = 0
        while (head < tail) {
            val i = queue[head++]
            val gx = i % gw; val gy = i / gw
            for (d in 0..3) {
                val x = gx + intArrayOf(1, -1, 0, 0)[d]; val y = gy + intArrayOf(0, 0, 1, -1)[d]
                if (x < 0 || y < 0 || x >= gw || y >= gh) continue
                val j = y * gw + x
                if (isPaper[j] || light[j] < top * .4f) continue
                if (kotlin.math.abs(light[j] - light[i]) > .045f * light[i] || !like(j, if (light[j] < .8f * top) .10f else .055f)) continue
                // a soft edge climbs down in small steps: look three cells back as well
                val bx = (x - 3 * intArrayOf(1, -1, 0, 0)[d]).coerceIn(0, gw - 1); val by = (y - 3 * intArrayOf(0, 0, 1, -1)[d]).coerceIn(0, gh - 1)
                if (kotlin.math.abs(light[j] - light[by * gw + bx]) > .075f * light[by * gw + bx]) continue
                isPaper[j] = true; queue[tail++] = j
            }
        }
        // 1.7.8: a pale watermark under a word left a grey or pink patch round it; in a small spot, a cell nearly like the paper near it is paper too
        val first = isPaper.copyOf(); val visited = isPaper.copyOf()
        for (start in 0 until n) {
            if (visited[start]) continue
            head = 0; tail = 0; queue[tail++] = start; visited[start] = true; var rim = false
            while (head < tail) {
                val i = queue[head++]; val gx = i % gw; val gy = i / gw
                if (gx == 0 || gy == 0 || gx == gw - 1 || gy == gh - 1) rim = true
                for (d in 0..3) { val x = gx + intArrayOf(1, -1, 0, 0)[d]; val y = gy + intArrayOf(0, 0, 1, -1)[d]; if (x < 0 || y < 0 || x >= gw || y >= gh) continue; val j = y * gw + x; if (!visited[j]) { visited[j] = true; queue[tail++] = j } }
            }
            if (rim || tail > n / 200) continue
            for (k in 0 until tail) {
                val i = queue[k]; val gx = i % gw; val gy = i / gw; val near = FloatArray(3); var seenNear = 0; var all = 0f
                for (y in maxOf(0, gy - 5)..minOf(gh - 1, gy + 5)) for (x in maxOf(0, gx - 5)..minOf(gw - 1, gx + 5)) { val j = y * gw + x; if (first[j]) { all += light[j]; for (c in 0..2) near[c] += seen[c][j]; seenNear++ } }
                if (seenNear < 8) continue
                if (light[i] > all / seenNear * .84f && (0..2).all { kotlin.math.abs(seen[it][i] / light[i].coerceAtLeast(1f) - near[it] / all) < .06f }) isPaper[i] = true
            }
        }
        // everything else takes its light from the paper around it
        // cells on the rim of something printed carry some of it; only paper well inside the paper is a source of light
        val inner = BooleanArray(n) { i ->
            val gx = i % gw; val gy = i / gw
            isPaper[i] && (!first[i] || (-1..1).all { dy -> (-1..1).all { dx -> isPaper[(gy + dy).coerceIn(0, gh - 1) * gw + (gx + dx).coerceIn(0, gw - 1)] } })
        }
        val known = if (inner.count { it } > n / 20) inner else isPaper.copyOf()
        val out = Array(3) { seen[it].copyOf() }
        var left = known.count { !it }
        if (left == n) return Array(3) { c -> FloatArray(n) { maxOf(40f, tint[c] * top) } }
        while (left > 0) {
            val before = known.copyOf()
            var filled = 0
            for (gy in 0 until gh) for (gx in 0 until gw) {
                val i = gy * gw + gx
                if (before[i]) continue
                var r = 0f; var g = 0f; var b = 0f; var k = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val x = gx + dx; val y = gy + dy
                    if (x < 0 || y < 0 || x >= gw || y >= gh) continue
                    val j = y * gw + x
                    if (before[j]) { r += out[0][j]; g += out[1][j]; b += out[2][j]; k++ }
                }
                if (k > 0) { out[0][i] = r / k; out[1][i] = g / k; out[2][i] = b / k; known[i] = true; filled++ }
            }
            if (filled == 0) break
            left -= filled
        }
        for (c in 0..2) {
            repeat(3) { out[c] = blur(out[c], gw, gh) }
            for (i in 0 until n) out[c][i] = maxOf(40f, out[c][i])
        }
        return out
    }

    /** mean of 3 x 3 places; two passes of plain additions, because it is asked for many times on a phone */
    private fun blur(a: FloatArray, gw: Int, gh: Int): FloatArray {
        val mid = FloatArray(a.size); val out = FloatArray(a.size)
        for (y in 0 until gh) { val o = y * gw
            if (gw == 1) mid[o] = a[o] * 3 else {
                for (x in 1 until gw - 1) mid[o + x] = a[o + x - 1] + a[o + x] + a[o + x + 1]
                mid[o] = a[o] * 2 + a[o + 1]; mid[o + gw - 1] = a[o + gw - 1] * 2 + a[o + gw - 2] } }
        for (y in 0 until gh) { val o = y * gw; val u = maxOf(0, y - 1) * gw; val d = minOf(gh - 1, y + 1) * gw
            for (x in 0 until gw) out[o + x] = (mid[u + x] + mid[o + x] + mid[d + x]) / 9f }
        return out
    }

    /** a wide mean (about 20 places across) on a grid of a third */
    private fun wide(a: FloatArray, gw: Int, gh: Int): FloatArray {
        val w = (gw + 2) / 3; val h = (gh + 2) / 3; var s = FloatArray(w * h)
        for (y in 0 until gh) { val o = y / 3 * w; for (x in 0 until gw) s[o + x / 3] += a[y * gw + x] }
        s = blur(blur(s, w, h), w, h)
        return s
    }

    private fun luma(p: Int) = ((p shr 16 and 255) * 77 + (p shr 8 and 255) * 150 + (p and 255) * 29) shr 8

    /** max (or min) filter, rows then columns */
    private fun extreme(source: ByteArray, w: Int, h: Int, r: Int, largest: Boolean): ByteArray {
        fun better(a: Int, b: Int) = if (largest) maxOf(a, b) else minOf(a, b)
        val across = ByteArray(source.size)
        for (y in 0 until h) for (x in 0 until w) {
            var v = source[y * w + x].toInt() and 255
            for (k in maxOf(0, x - r)..minOf(w - 1, x + r)) v = better(v, source[y * w + k].toInt() and 255)
            across[y * w + x] = v.toByte()
        }
        val down = ByteArray(source.size)
        val line = IntArray(w)
        for (y in 0 until h) {
            for (x in 0 until w) line[x] = across[y * w + x].toInt() and 255
            for (k in maxOf(0, y - r)..minOf(h - 1, y + r)) for (x in 0 until w) line[x] = better(line[x], across[k * w + x].toInt() and 255)
            for (x in 0 until w) down[y * w + x] = line[x].toByte()
        }
        return down
    }
}
