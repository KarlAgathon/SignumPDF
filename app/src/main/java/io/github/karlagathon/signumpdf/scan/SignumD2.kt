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
                // 1.7.8 (owner's red letterhead turned pink): where the light under a printed area was guessed too low, all three
                // channels go down together; cutting off only the brightest one would change the colour
                val most = maxOf(fr, fg, fb); val room = if (most - minOf(fr, fg, fb) > .25f * most) FULL else 255f
                if (most > room) { val down = room / most; fr *= down; fg *= down; fb *= down }
                val r = (fr + .5f).toInt(); val g = (fg + .5f).toInt(); val bl = (fb + .5f).toInt()
                px[i] = (0xff shl 24) or (r shl 16) or (g shl 8) or bl
                flat[i] = minOf(255, (r * 77 + g * 150 + bl * 29) shr 8).toByte()
            }
        }
        // thin strokes: how much darker a spot is than what closes over it
        val radius = maxOf(2, minOf(w, h) / 420)
        val closed = extreme(extreme(flat, w, h, radius, true), w, h, radius, false)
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
                // paper and its grain: white
                if (chroma < .09f && (l >= WHITE || (l > .85f && around >= .865f))) { px[i] = -1; continue }
                val coloured = ((chroma - .08f) / .14f).coerceIn(0f, 1f)
                // brightness: text darker, very pale print (watermark) stays, coloured areas as they are
                var v = when {
                    l >= WHITE -> 1f
                    l >= KEEP -> KEEP + (l - KEEP) / (WHITE - KEEP) * (1f - KEEP)
                    else -> KEEP * Math.pow((l / KEEP).toDouble(), 1.0 + .55 * (1 - coloured)).toFloat()
                }
                v += (l.coerceAtMost(1f) - v) * coloured * coloured // a panel or highlighter keeps its own lightness
                val stroke = ((closed[i].toInt() and 255) - here[x]) / FULL
                // unsharp on edges only
                val edge = l - around
                if (kotlin.math.abs(edge) > .045f) v = (v + edge * .7f).coerceIn(0f, 1f)
                // a coloured pen (red, green, blue) is told from black before it is darkened, else red turns brown (owner's colour sheet, 26.12.2026)
                val top = maxOf(r, g, b)
                val pen = if (stroke > .10f && top > .02f) ((chroma - .07f) / .07f).coerceIn(0f, 1f) * ((chroma / top - .20f) / .20f).coerceIn(0f, 1f) else 0f
                if (stroke > .10f) v *= 1f - ((stroke - .10f) / .30f).coerceAtMost(1f) * .28f * (1f - pen)
                // a very dark blue or green ballpoint is lifted a little, or nobody sees that it is not black (26.12.2026)
                if (pen > 0f) v += (minOf(1f, maxOf(l * 1.10f, .12f)) - v) * pen
                val k = if (l > .004f) v / l else 0f
                r *= k; g *= k; b *= k
                val m = .299f * r + .587f * g + .114f * b
                // grey and black ink loses the colour cast of the camera; colours stay, thin pens get richer
                // printed areas keep exactly the colour they have (owner: his letterhead is raspberry pink, not red); only thin pens are freshened
                val s = if (chroma < .06f) .35f else 1f + .55f * pen
                r = (m + (r - m) * s).coerceIn(0f, 1f); g = (m + (g - m) * s).coerceIn(0f, 1f); b = (m + (b - m) * s).coerceIn(0f, 1f)
                px[i] = (0xff shl 24) or ((r * 255f + .5f).toInt() shl 16) or ((g * 255f + .5f).toInt() shl 8) or (b * 255f + .5f).toInt()
            }
            val swap = above; above = here; here = swap
        }
    }

    private const val FULL = 232f   // value of the paper itself in the levelled picture (room above it for glare)
    private const val KEEP = .80f  // print darker than this is made a little stronger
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

    /** the light is made even with one factor for all three channels, so every colour stays the colour it is */
    private fun evenLight(px: IntArray, w: Int, h: Int, cell: Int, gw: Int, gh: Int) {
        val n = gw * gh
        var light = FloatArray(n)
        for (gy in 0 until gh) for (gx in 0 until gw) {
            var sum = 0L; var k = 0
            for (y in gy * cell until minOf(h, gy * cell + cell)) for (x in gx * cell until minOf(w, gx * cell + cell)) {
                val p = px[y * w + x]
                if (saturation(p) >= .22f) { sum += luma(p); k++ }
            }
            light[gy * gw + gx] = if (k * 3 >= cell * cell) sum.toFloat() / k else 0f
        }
        val page = median(light.filter { it > 0f }.toFloatArray()).coerceAtLeast(1f)
        for (i in 0 until n) if (light[i] < page * .4f) light[i] = 0f // print and dark things are no light
        // lettering takes its light from the colour round it
        var guard = gw + gh
        while (light.any { it == 0f } && guard-- > 0) {
            val before = light.copyOf()
            for (gy in 0 until gh) for (gx in 0 until gw) if (before[gy * gw + gx] == 0f) {
                var sum = 0f; var k = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val x = gx + dx; val y = gy + dy
                    if (x in 0 until gw && y in 0 until gh && before[y * gw + x] > 0f) { sum += before[y * gw + x]; k++ }
                }
                if (k > 0) light[gy * gw + gx] = sum / k
            }
        }
        repeat(maxOf(4, minOf(gw, gh) / 12)) { light = blur(light, gw, gh) }
        // as bright as it goes without burning out the lightest print
        val histogram = IntArray(256); var seen = 0
        val step = maxOf(1, minOf(w, h) / 400)
        for (y in 0 until h step step) for (x in 0 until w step step) {
            val p = px[y * w + x]; val l = light[minOf(gh - 1, y / cell) * gw + minOf(gw - 1, x / cell)].coerceAtLeast(1f)
            histogram[(maxOf(p shr 16 and 255, p shr 8 and 255, p and 255) * page / l).toInt().coerceIn(0, 255)]++; seen++
        }
        var acc = 0; var high = 255
        for (v in 255 downTo 0) { acc += histogram[v]; if (acc > seen * .01f) { high = v; break } }
        val lift = (246f / high.coerceAtLeast(1)).coerceIn(1f, 1.5f)
        for (y in 0 until h) {
            val fy = ((y + .5f) / cell - .5f).coerceIn(0f, (gh - 1).toFloat()); val y0 = fy.toInt(); val y1 = minOf(gh - 1, y0 + 1); val ty = fy - y0
            for (x in 0 until w) {
                val fx = ((x + .5f) / cell - .5f).coerceIn(0f, (gw - 1).toFloat()); val x0 = fx.toInt(); val x1 = minOf(gw - 1, x0 + 1); val tx = fx - x0
                val l = (light[y0 * gw + x0] * (1 - tx) + light[y0 * gw + x1] * tx) * (1 - ty) + (light[y1 * gw + x0] * (1 - tx) + light[y1 * gw + x1] * tx) * ty
                val p = px[y * w + x]
                val r = p shr 16 and 255; val g = p shr 8 and 255; val b = p and 255
                val k = minOf(lift * (page / l.coerceAtLeast(1f)).coerceIn(.6f, 1.8f), 255f / maxOf(1, r, g, b))
                // the colour a little fresher: away from its own grey, so the hue stays; lettering and glare are not coloured, nothing is clipped
                val m = .299f * r + .587f * g + .114f * b
                var fresh = 1f + .28f * ((saturation(p) - .22f) / .16f).coerceIn(0f, 1f)
                val low = m - minOf(r, g, b); val up = maxOf(r, g, b) - m
                if (low > 0f) fresh = minOf(fresh, maxOf(1f, m * .92f / low))
                if (up > 0f) fresh = minOf(fresh, maxOf(1f, (250f / k - m) / up))
                fun out(c: Int) = ((m + (c - m) * fresh) * k + .5f).toInt().coerceIn(0, 255)
                px[y * w + x] = (0xff shl 24) or (out(r) shl 16) or (out(g) shl 8) or out(b)
            }
        }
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
        // everything else takes its light from the paper around it
        // cells on the rim of something printed carry some of it; only paper well inside the paper is a source of light
        val inner = BooleanArray(n) { i ->
            val gx = i % gw; val gy = i / gw
            isPaper[i] && (-1..1).all { dy -> (-1..1).all { dx -> isPaper[(gy + dy).coerceIn(0, gh - 1) * gw + (gx + dx).coerceIn(0, gw - 1)] } }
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

    private fun blur(a: FloatArray, gw: Int, gh: Int): FloatArray = FloatArray(a.size) { i ->
        val gx = i % gw; val gy = i / gw
        var sum = 0f
        for (dy in -1..1) for (dx in -1..1) sum += a[(gy + dy).coerceIn(0, gh - 1) * gw + (gx + dx).coerceIn(0, gw - 1)]
        sum / 9f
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
