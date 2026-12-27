package io.github.karlagathon.signumpdf.scan

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** How a scanned page should look. */
enum class ScanFilter { SCAN, GRAY, BW, ORIGINAL, WHITEBOARD, DOCUMENT_BW, DOCUMENT_BW_EXPLICIT,
    // 1.2.4 (owner request): more looks, all computed from the kept original photo
    DOCUMENT_COLOR, SHADOW_FREE, HIGH_CONTRAST, RECEIPT, INK, PHOTO,
    // next update: AUTO picks "Document" or "Colour" per page; DOCUMENT_CLEAN = white paper, ink with soft edges
    AUTO, DOCUMENT_CLEAN,
    // 1.4.5 item 43 (owner): white paper, black text, and only the parts that are really coloured keep their colour
    SMART_BW,
    // 1.7.7 test: white paper (also yellow forms), colours and pale marks kept, no model
    SIGNUM_D2,
    // 27.12.2026, a trial: SD2 and then grain, cloth at the edge and bluish print cleaned ([SignumD3]); never chosen by itself
    SIGNUM_D3,
    // 1.7.3 test: cleaned by a model in its own process; paper documents only, always last
    SIGNUM_D;

    /** not offered for identity documents */
    val paperOnly: Boolean get() = this == SIGNUM_D2 || this == SIGNUM_D3 || this == SIGNUM_D

    val isDocumentBw: Boolean get() = this == DOCUMENT_BW || this == DOCUMENT_BW_EXPLICIT

    /** looks that start from the paper-normalised colour image and get their own tone curve ([ScanLooks]) */
    val isLook: Boolean get() = this in setOf(DOCUMENT_COLOR, SHADOW_FREE, HIGH_CONTRAST, RECEIPT, INK)

    companion object {
        /** the first four keep their 1.2.3 places; the new looks follow */
        /** next update: those shown first (Auto, 1.7.8: SD2, Document, Colour, Original); the rest sit under "Other filters" */
        val main = listOf(AUTO, SIGNUM_D2, SIGNUM_D3, DOCUMENT_CLEAN, DOCUMENT_COLOR, ORIGINAL)
        val others = listOf(SMART_BW, DOCUMENT_BW, GRAY, SCAN, SHADOW_FREE, HIGH_CONTRAST, RECEIPT, INK, WHITEBOARD, PHOTO, SIGNUM_D)
        val documentOrder = main + others

        fun restore(name: String): ScanFilter = entries.firstOrNull { it.name == name } ?: DOCUMENT_BW
    }
}

/**
 * "Scanned, not photographed": estimates the paper colour across the page (bright 15 % of every block, smoothed),
 * divides it out — which removes shadows, yellow/blue light and uneven lighting — then pushes paper to pure
 * white and darkens ink slightly. Colour stamps and logos keep their colour (SCAN), or the page becomes
 * grayscale (GRAY) or clean black-and-white (BW). Works on ARGB pixels so it is testable without Android.
 */
object ScanEnhance {
    fun apply(
        px: IntArray, w: Int, h: Int, filter: ScanFilter,
        onDocumentFallback: () -> Unit = {},
    ): IntArray {
        if (filter == ScanFilter.AUTO) return apply(px, w, h, resolveAuto(px, w, h), onDocumentFallback)
        // the natural look is finished by ScanLooks.finish (gentle levels); here the photo stays as it is
        if (filter == ScanFilter.SMART_BW) {
            if (w < 8 || h < 8) return px
            // 1.4.7 (owner 21.12.2026: "every page the same — snow-white paper, black text, colour only where there
            // is colour, no yellow, no shadows"): one look for every document page, see [paperWhite]
            return paperWhite(px, w, h)
        }
        if (filter == ScanFilter.DOCUMENT_CLEAN) {
            if (w < 8 || h < 8) return px
            val bw = apply(px, w, h, ScanFilter.DOCUMENT_BW_EXPLICIT)
            val gray = normalizedGray(px, w, h)
            val mask = ByteArray(bw.size) { if (bw[it] == -1) 255.toByte() else 0 }
            val soft = softInk(gray, mask)
            val out = IntArray(soft.size) { val v = soft[it].toInt() and 255; 0xff000000.toInt() or (v * 0x010101) }
            keepInkColour(out, px)
            return out
        }
        if (filter.isDocumentBw && resemblesBinarySource(px)) {
            return if (filter == ScanFilter.DOCUMENT_BW_EXPLICIT) binaryPixels(px) else px
        }
        if (filter == ScanFilter.DOCUMENT_BW_EXPLICIT && (w < 8 || h < 8)) return binaryPixels(px)
        if (filter == ScanFilter.GRAY) return IntArray(px.size) { 0xff000000.toInt() or (lum(px[it]) * 0x010101) }
        if (filter == ScanFilter.ORIGINAL || filter == ScanFilter.PHOTO || w < 8 || h < 8) return px
        val bs = max(8, max(w, h) / 48)
        val gw = (w + bs - 1) / bs; val gh = (h + bs - 1) / bs
        val bgR = FloatArray(gw * gh); val bgG = FloatArray(gw * gh); val bgB = FloatArray(gw * gh)
        val hist = IntArray(256)
        for (gy in 0 until gh) for (gx in 0 until gw) {
            val x0 = gx * bs; val y0 = gy * bs; val x1 = min(w, x0 + bs); val y1 = min(h, y0 + bs)
            hist.fill(0); var n = 0
            for (y in y0 until y1) for (x in x0 until x1) { hist[lum(px[y * w + x])]++; n++ }
            // luminance at the 85th percentile = start of the "paper" pixels in this block
            var acc = 0; var t = 255; val want = (n * 0.85f).toInt()
            for (v in 0..255) { acc += hist[v]; if (acc > want) { t = v; break } }
            var r = 0L; var g = 0L; var b = 0L; var k = 0
            for (y in y0 until y1) for (x in x0 until x1) {
                val c = px[y * w + x]; if (lum(c) < t) continue
                r += (c shr 16) and 255; g += (c shr 8) and 255; b += c and 255; k++
            }
            val i = gy * gw + gx
            if (k == 0) { bgR[i] = 255f; bgG[i] = 255f; bgB[i] = 255f } else { bgR[i] = r.toFloat() / k; bgG[i] = g.toFloat() / k; bgB[i] = b.toFloat() / k }
        }
        // 15.12.2026 (owner, Zeitnachweis vs Adobe: the teal panel turned bright, blotchy cyan): inside a large coloured
        // area the brightest pixels are the colour itself, and dividing by it bleached / stained the panel. Only blocks
        // that look like paper (bright, almost no colour) describe the light; the others take it from paper around them.
        run {
            val lums = FloatArray(gw * gh) { 0.299f * bgR[it] + 0.587f * bgG[it] + 0.114f * bgB[it] }
            val paperLum = lums.sortedArray()[(lums.size * 0.9f).toInt().coerceAtMost(lums.size - 1)]
            // the paper's own tint (light may be warm or cool): taken from the brightest blocks
            val bright = lums.indices.filter { lums[it] >= paperLum * 0.97f }.ifEmpty { lums.indices.toList() }
            fun nrm(i: Int, ch: FloatArray) = ch[i] / lums[i].coerceAtLeast(1f)
            val pr = bright.map { nrm(it, bgR) }.sorted()[bright.size / 2]
            val pg = bright.map { nrm(it, bgG) }.sorted()[bright.size / 2]
            val pb = bright.map { nrm(it, bgB) }.sorted()[bright.size / 2]
            // a block is paper when its tint matches the paper's (a pastel panel differs by more than ~5 %)
            // a cast can also be a fixed offset (shadow keeps the same yellow): accept a small absolute difference too
            fun off(i: Int, ch: FloatArray) = ch[i] - lums[i]
            val ar = bright.map { off(it, bgR) }.sorted()[bright.size / 2]
            val ag = bright.map { off(it, bgG) }.sorted()[bright.size / 2]
            val ab = bright.map { off(it, bgB) }.sorted()[bright.size / 2]
            // 1.4.0 (owner 16.12.2026: strong light from above leaves a brown shadow; daylight is fine): a shadow is lit only by
            // the room's other light, so it is warmer/browner than the paper and failed the tint test above — it was kept
            // like a coloured panel. A block that is darker than the paper, has the paper's hue (or almost no colour) and
            // is only a little more saturated is a shadow and is evened out. Real panels (teal, pastel yellow) differ in
            // hue or are not darker, and keep their colour.
            fun hueSat(r: Float, g: Float, b: Float): Pair<Float, Float> {
                val mx = maxOf(r, g, b); val mn = minOf(r, g, b); val d = mx - mn
                val sat = if (mx <= 0f) 0f else d / mx
                if (d < 1f) return -1f to sat
                val h = when (mx) { r -> ((g - b) / d).mod(6f); g -> (b - r) / d + 2f; else -> (r - g) / d + 4f } * 60f
                return h to sat
            }
            val paperHs = hueSat(pr * 100f, pg * 100f, pb * 100f)
            fun shadowOfPaper(i: Int): Boolean {
                if (lums[i] >= paperLum * 0.93f) return false
                val (hue, sat) = hueSat(bgR[i], bgG[i], bgB[i])
                if (sat - paperHs.second > 0.32f) return false
                if (sat < 0.10f) return true
                val ph = paperHs.first
                if (ph < 0f) return hue in 15f..65f        // neutral paper, warm (brown/beige) shadow
                val dh = kotlin.math.abs(hue - ph).let { minOf(it, 360f - it) }
                return dh < 30f
            }
            val valid = BooleanArray(gw * gh) { i ->
                val d = maxOf(kotlin.math.abs(nrm(i, bgR) - pr), kotlin.math.abs(nrm(i, bgG) - pg), kotlin.math.abs(nrm(i, bgB) - pb))
                val da = maxOf(kotlin.math.abs(off(i, bgR) - ar), kotlin.math.abs(off(i, bgG) - ag), kotlin.math.abs(off(i, bgB) - ab))
                (d < 0.045f || da < 10f || shadowOfPaper(i)) && lums[i] > paperLum * 0.55f
            }
            if (valid.count { it } * 5 >= valid.size) {
                var left = valid.count { !it }; var rounds = 0
                while (left > 0 && rounds < gw + gh) {
                    rounds++
                    val nowValid = valid.copyOf()
                    for (gy in 0 until gh) for (gx in 0 until gw) {
                        val i = gy * gw + gx; if (valid[i]) continue
                        var r = 0f; var g = 0f; var b = 0f; var k = 0
                        for (dy in -1..1) for (dx in -1..1) {
                            val x = gx + dx; val y = gy + dy
                            if (x < 0 || y < 0 || x >= gw || y >= gh) continue
                            val j = y * gw + x; if (!valid[j]) continue
                            r += bgR[j]; g += bgG[j]; b += bgB[j]; k++
                        }
                        if (k > 0) { bgR[i] = r / k; bgG[i] = g / k; bgB[i] = b / k; nowValid[i] = true; left-- }
                    }
                    System.arraycopy(nowValid, 0, valid, 0, valid.size)
                }
            }
        }
        val sr = smooth(median(bgR, gw, gh), gw, gh); val sg = smooth(median(bgG, gw, gh), gw, gh); val sb = smooth(median(bgB, gw, gh), gw, gh)
        val out = IntArray(px.size)
        val document = if (filter.isDocumentBw) ByteArray(px.size) else null
        // curve: paper (>= 0.86 of the local background) -> white; ink a bit darker
        val lut = FloatArray(256) { v -> val n = v / 255f; if (n >= 0.86f) 1f else (n / 0.86f).pow(1.35f) }
        for (y in 0 until h) {
            val fy = ((y + 0.5f) / bs - 0.5f).coerceIn(0f, (gh - 1).toFloat())
            val y0 = fy.toInt(); val y1 = min(gh - 1, y0 + 1); val ty = fy - y0
            for (x in 0 until w) {
                val fx = ((x + 0.5f) / bs - 0.5f).coerceIn(0f, (gw - 1).toFloat())
                val x0 = fx.toInt(); val x1 = min(gw - 1, x0 + 1); val tx = fx - x0
                fun bil(a: FloatArray): Float {
                    val top = a[y0 * gw + x0] * (1 - tx) + a[y0 * gw + x1] * tx
                    val bot = a[y1 * gw + x0] * (1 - tx) + a[y1 * gw + x1] * tx
                    return max(1f, top * (1 - ty) + bot * ty)
                }
                val c = px[y * w + x]
                val nr = (((c shr 16) and 255) / bil(sr)).coerceIn(0f, 1f)
                val ng = (((c shr 8) and 255) / bil(sg)).coerceIn(0f, 1f)
                val nb = ((c and 255) / bil(sb)).coerceIn(0f, 1f)
                out[y * w + x] = when (filter) {
                    ScanFilter.DOCUMENT_BW, ScanFilter.DOCUMENT_BW_EXPLICIT -> {
                        document!![y * w + x] = ((0.299f * nr + 0.587f * ng + 0.114f * nb) * 255).roundToInt().toByte()
                        0
                    }
                    ScanFilter.SCAN -> {
                        var r = lut[(nr * 255).roundToInt()]; var g = lut[(ng * 255).roundToInt()]; var b = lut[(nb * 255).roundToInt()]
                        val m = (r + g + b) / 3f // a little more colour for stamps and logos
                        r = (m + (r - m) * 1.15f).coerceIn(0f, 1f); g = (m + (g - m) * 1.15f).coerceIn(0f, 1f); b = (m + (b - m) * 1.15f).coerceIn(0f, 1f)
                        argb(r, g, b)
                    }
                    ScanFilter.WHITEBOARD -> {
                        // the board becomes pure white (glare and grey haze gone), marker colours get stronger
                        fun wb(v: Float) = if (v >= 0.78f) 1f else (v / 0.78f).pow(1.6f)
                        var r = wb(nr); var g = wb(ng); var b = wb(nb)
                        val m = (r + g + b) / 3f
                        r = (m + (r - m) * 1.7f).coerceIn(0f, 1f); g = (m + (g - m) * 1.7f).coerceIn(0f, 1f); b = (m + (b - m) * 1.7f).coerceIn(0f, 1f)
                        argb(r, g, b)
                    }
                    ScanFilter.GRAY -> { val l = lut[((0.299f * nr + 0.587f * ng + 0.114f * nb) * 255).roundToInt()]; argb(l, l, l) }
                    // new looks: paper-normalised colour, the look's own curve follows in ScanLooks.finish
                    ScanFilter.DOCUMENT_COLOR, ScanFilter.SHADOW_FREE, ScanFilter.HIGH_CONTRAST, ScanFilter.RECEIPT, ScanFilter.INK -> argb(nr, ng, nb)
                    else -> { val l = ((0.299f * nr + 0.587f * ng + 0.114f * nb - 0.6f) / 0.2f).coerceIn(0f, 1f); argb(l, l, l) }
                }
            }
        }
        if (document != null) {
            val gate = ContrastGate(document, w, h)
            thresholdDocument(document, out, w, h)
            gate.apply(out)
            if (losesFineDetail(document, out, w, h, gate)) {
                val initialInk = out.count { it != -1 }
                thresholdDocument(document, out, w, h, finePrint = true)
                gate.apply(out)
                val excessInk = out.count { it != -1 } - initialInk
                if (filter == ScanFilter.DOCUMENT_BW &&
                    (excessInk.toLong() * 20 > px.size || losesFineDetail(document, out, w, h, gate))
                ) {
                    onDocumentFallback()
                    for (i in px.indices) {
                        val l = lum(px[i])
                        out[i] = 0xff000000.toInt() or (l * 0x010101)
                    }
                }
            }
        }
        return out
    }

    /**
     * Next update, "Document" look: the threshold decides paper or ink (specks already removed), the ink keeps its
     * own tone so letters have soft edges like a real scan — not the hard photocopier look of pure black-and-white.
     * [gray] is the paper-normalised page (paper ≈ 245), [binary] 0 = ink, 255 = paper. Returns gray values.
     */
    fun softInk(gray: ByteArray, binary: ByteArray): ByteArray = ByteArray(gray.size) { i ->
        if ((binary[i].toInt() and 255) >= 128) 255.toByte() else {
            val v = (gray[i].toInt() and 255)
            val t = ((v - 24f) / (200f - 24f)).coerceIn(0f, 1f)
            (t.pow(1.25f) * 205f).roundToInt().toByte()
        }
    }

    /** Next update, AUTO: a page counts as colourful when clearly coloured ink covers a noticeable part of it. */
    fun isColorful(px: IntArray): Boolean {
        if (px.isEmpty()) return false
        val step = maxOf(1, px.size / 60_000)
        var n = 0; var col = 0
        var i = 0
        while (i < px.size) {
            val c = px[i]
            val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
            val mx = maxOf(r, g, b); val mn = minOf(r, g, b)
            val l = (r * 299 + g * 587 + b * 114) / 1000
            if (l in 35..235) { n++; if (mx - mn >= 60) col++ }
            i += step
        }
        val seen = px.size / step
        return seen > 0 && col.toLong() * 100 >= seen * 2L
    }

    /**
     * beta.16, owner rule 14.12.2026: "every document with colour on it is scanned in colour; only black-and-white
     * documents get Document B&W". Pale printed colour (a mint / teal form band, a light logo) has chroma of only
     * 20-35, below [isColorful]'s 60. After white-balancing on the brightest 10 % (paper), a page counts as coloured
     * when at least 4 % of its mid-tone pixels keep a chroma of 18 or more. Neutral paper under warm or cool light
     * stays below 1 %.
     */
    fun hasPrintedColour(px: IntArray): Boolean {
        if (px.size < 64) return false
        val lums = IntArray(px.size) { lum(px[it]) }
        val cut = lums.copyOf().also { it.sort() }[(px.size * .9).toInt().coerceAtMost(px.size - 1)]
        var sr = 0L; var sg = 0L; var sb = 0L; var n = 0
        for (i in px.indices) if (lums[i] >= cut) { val c = px[i]; sr += c ushr 16 and 255; sg += c ushr 8 and 255; sb += c and 255; n++ }
        if (n == 0) return false
        val mr = sr.toFloat() / n; val mg = sg.toFloat() / n; val mb = sb.toFloat() / n
        val top = maxOf(mr, mg, mb)
        if (top < 60f) return false
        val gr = top / mr.coerceAtLeast(1f); val gg = top / mg.coerceAtLeast(1f); val gb = top / mb.coerceAtLeast(1f)
        var mid = 0; var coloured = 0
        for (c in px) {
            val r = minOf(255f, (c ushr 16 and 255) * gr); val g = minOf(255f, (c ushr 8 and 255) * gg); val b = minOf(255f, (c and 255) * gb)
            val l = (r + g + b) / 3f
            if (l < 35f || l > 250f) continue
            mid++
            if (maxOf(r, g, b) - minOf(r, g, b) >= 18f) coloured++
        }
        return mid > 0 && coloured * 100 >= mid * 4
    }

    /**
     * 1.4.0 (user report 16.12.2026: a notarised page with a blue stamp and signature came out black and white):
     * small coloured marks — a stamp, a signature in blue ink — make the page "coloured" too. After white-balancing on
     * the paper, at least 3 % of the ink pixels (or 150 samples, at least 40) must carry clear colour.
     */
    /**
     * 1.4.0: on the Document look, a stroke that is ink here (dark after cleaning) and clearly coloured in the photo
     * keeps its own colour — a blue ballpoint signature stays blue, a stamp keeps its colour. Paper, shadows and
     * everything the cleaning made white stay white (no brown shadow comes back). Only real ink pixels are touched.
     */
    fun keepInkColour(out: IntArray, photo: IntArray) {
        if (out.size != photo.size) return
        for (i in out.indices) {
            val v = out[i] and 255
            if (v > 170) continue
            val c = photo[i]
            val r = c ushr 16 and 255; val g = c ushr 8 and 255; val b = c and 255
            val hi = maxOf(r, g, b); val lo = minOf(r, g, b)
            if (hi - lo < 45) continue
            // keep the hue of the ink, at the darkness the clean look gave it
            val k = (v + 40).coerceAtMost(200) / hi.coerceAtLeast(1).toFloat()
            out[i] = (0xff shl 24) or ((r * k).toInt().coerceIn(0, 255) shl 16) or ((g * k).toInt().coerceIn(0, 255) shl 8) or (b * k).toInt().coerceIn(0, 255)
        }
    }

    /**
     * 1.4.5 item 43: the clean black-and-white page everywhere, except where the paper-normalised colour look is
     * clearly coloured (stamp, blue signature, logo, marker) — there the colour look is kept, with a one-pixel rim so
     * the edges of a coloured stroke are not left grey. Nothing is drawn: every pixel comes from one of the two looks.
     */
    /**
     * 1.4.7 — the paper-white look. 1) The light that falls on the paper is measured in small blocks (the brightest
     * paper in each block, holes from logos/photos filled from their neighbours) and every pixel is divided by it:
     * shadows, yellow light and a grey cast vanish, the paper becomes 255. 2) Pixels that are really coloured
     * (stamp, logo, blue pen) keep that colour; everything else becomes grey ink on white with a tone curve that
     * keeps black text black and the soft letter edges. Nothing is added: every output pixel is the input pixel,
     * only lit evenly. Pure, so it is tested on the JVM.
     */
    fun paperWhite(px: IntArray, w: Int, h: Int): IntArray {
        if (w < 8 || h < 8 || px.size < w * h) return px
        val bs = (maxOf(w, h) / 40).coerceAtLeast(4)
        val gw = (w + bs - 1) / bs; val gh = (h + bs - 1) / bs
        val bg = Array(3) { FloatArray(gw * gh) }
        val ok = BooleanArray(gw * gh)
        val lumBlock = FloatArray(gw * gh)
        val hist = IntArray(256)
        for (gy in 0 until gh) for (gx in 0 until gw) {
            java.util.Arrays.fill(hist, 0)
            val x0 = gx * bs; val y0 = gy * bs; val x1 = minOf(w, x0 + bs); val y1 = minOf(h, y0 + bs)
            var n = 0
            for (y in y0 until y1) for (x in x0 until x1) { hist[lum(px[y * w + x])]++; n++ }
            // the 90th brightest percent of the block is its paper
            var acc = 0; var cut = 255
            while (cut > 0 && acc + hist[cut] < n / 10) { acc += hist[cut]; cut-- }
            var sr = 0L; var sg = 0L; var sb = 0L; var m = 0
            for (y in y0 until y1) for (x in x0 until x1) {
                val c = px[y * w + x]; if (lum(c) >= cut) { sr += c ushr 16 and 255; sg += c ushr 8 and 255; sb += c and 255; m++ }
            }
            val k = gy * gw + gx
            if (m > 0) { bg[0][k] = sr.toFloat() / m; bg[1][k] = sg.toFloat() / m; bg[2][k] = sb.toFloat() / m; lumBlock[k] = cut.toFloat() }
        }
        // blocks much darker than the page's paper are a logo, photo or dark print — filled from their neighbours
        val paper = lumBlock.copyOf().also { it.sort() }[(lumBlock.size * 3) / 4].coerceAtLeast(40f)
        // a block is paper when it is not far darker than the page's paper, nor than the paper right around it (a
        // soft shadow darkens both), and it is not strongly coloured (a stamp or logo is never the light)
        for (k in ok.indices) {
            val gx = k % gw; val gy = k / gw
            var near = 0f
            for (dy in -2..2) for (dx in -2..2) { val yy = gy + dy; val xx = gx + dx; if (yy in 0 until gh && xx in 0 until gw) near = maxOf(near, lumBlock[yy * gw + xx]) }
            val sat = maxOf(bg[0][k], bg[1][k], bg[2][k]) - minOf(bg[0][k], bg[1][k], bg[2][k])
            ok[k] = lumBlock[k] >= paper * .45f && lumBlock[k] >= near * .6f && sat <= 70f
        }
        repeat(maxOf(gw, gh)) {
            var changed = false
            for (gy in 0 until gh) for (gx in 0 until gw) {
                val k = gy * gw + gx; if (ok[k]) continue
                var cnt = 0; val sum = FloatArray(3)
                for (dy in -1..1) for (dx in -1..1) {
                    val yy = gy + dy; val xx = gx + dx
                    if (yy in 0 until gh && xx in 0 until gw && ok[yy * gw + xx]) { val j = yy * gw + xx; for (c in 0..2) sum[c] += bg[c][j]; cnt++ }
                }
                if (cnt > 0) { for (c in 0..2) bg[c][k] = sum[c] / cnt; ok[k] = true; changed = true }
            }
            if (!changed) return@repeat
        }
        for (k in ok.indices) if (!ok[k]) { for (c in 0..2) bg[c][k] = paper }
        // gentle 3x3 smoothing of the light map
        val sm = Array(3) { c -> FloatArray(gw * gh) { k ->
            val gx = k % gw; val gy = k / gw; var s = 0f; var n = 0
            for (dy in -1..1) for (dx in -1..1) { val yy = gy + dy; val xx = gx + dx; if (yy in 0 until gh && xx in 0 until gw) { s += bg[c][yy * gw + xx]; n++ } }
            (s / n).coerceAtLeast(30f)
        } }
        val norm = IntArray(w * h)
        for (y in 0 until h) {
            val fy = ((y + .5f) / bs - .5f).coerceIn(0f, (gh - 1).toFloat()); val y0 = fy.toInt(); val y1 = minOf(gh - 1, y0 + 1); val ty = fy - y0
            for (x in 0 until w) {
                val fx = ((x + .5f) / bs - .5f).coerceIn(0f, (gw - 1).toFloat()); val x0 = fx.toInt(); val x1 = minOf(gw - 1, x0 + 1); val tx = fx - x0
                val c = px[y * w + x]
                var o = 0xff000000.toInt()
                for (ch in 0..2) {
                    val m = sm[ch]
                    val l = (m[y0 * gw + x0] * (1 - tx) + m[y0 * gw + x1] * tx) * (1 - ty) + (m[y1 * gw + x0] * (1 - tx) + m[y1 * gw + x1] * tx) * ty
                    val v = (c ushr (16 - ch * 8)) and 255
                    o = o or ((v * 255f / l).toInt().coerceIn(0, 255) shl (16 - ch * 8))
                }
                norm[y * w + x] = o
            }
        }
        return paperTone(norm, w, h)
    }

    /**
     * 1.4.7 (owner 21.12.2026, PNT letter: grey haze round the text lines; Whiteboard had none): the camera's own
     * sharpening leaves bright rims round letters, so the paper level near text comes out too high and the paper
     * there grey (~0.85 of white). Like the Whiteboard curve, everything near paper becomes white; black text stays
     * black; pixels that are really coloured (and not a lone speck) keep their colour. Works on an evenly lit page.
     */
    fun paperTone(norm: IntArray, w: Int, h: Int): IntArray {
        if (w < 3 || h < 3 || norm.size < w * h) return norm
        val colour = BooleanArray(w * h) { i ->
            val c = norm[i]; val r = c ushr 16 and 255; val g = c ushr 8 and 255; val b = c and 255
            maxOf(r, g, b) - minOf(r, g, b) >= 48 && lum(c) < 236
        }
        val tone = IntArray(256) { l ->
            val t = ((l - 70f) / (212f - 70f)).coerceIn(0f, 1f)
            (255f * Math.pow(t.toDouble(), 1.7).toFloat()).toInt().coerceIn(0, 255)
        }
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            var n = 0
            if (colour[i]) for (dy in -1..1) for (dx in -1..1) { val yy = y + dy; val xx = x + dx; if (yy in 0 until h && xx in 0 until w && colour[yy * w + xx]) n++ }
            out[i] = if (n >= 3) norm[i] else 0xff000000.toInt() or (tone[lum(norm[i])] * 0x010101)
        }
        return out
    }

    fun smartMix(clean: IntArray, colour: IntArray, w: Int, h: Int): IntArray {
        if (clean.size != colour.size || clean.size != w * h) return clean
        val mask = BooleanArray(clean.size) { i ->
            val c = colour[i]
            val r = c ushr 16 and 255; val g = c ushr 8 and 255; val b = c and 255
            maxOf(r, g, b) - minOf(r, g, b) >= 42 && lum(c) < 238
        }
        // drop single specks (noise) and grow real colour areas by one pixel
        val out = clean.copyOf()
        for (y in 0 until h) for (x in 0 until w) {
            var n = 0
            for (dy in -1..1) for (dx in -1..1) {
                val yy = y + dy; val xx = x + dx
                if (yy in 0 until h && xx in 0 until w && mask[yy * w + xx]) n++
            }
            if (n >= 3) out[y * w + x] = colour[y * w + x]
        }
        return out
    }

    fun hasColouredInk(px: IntArray): Boolean {
        if (px.size < 64) return false
        val lums = IntArray(px.size) { lum(px[it]) }
        val cut = lums.copyOf().also { it.sort() }[(px.size * .9).toInt().coerceAtMost(px.size - 1)]
        var sr = 0L; var sg = 0L; var sb = 0L; var n = 0
        for (i in px.indices) if (lums[i] >= cut) { val c = px[i]; sr += c ushr 16 and 255; sg += c ushr 8 and 255; sb += c and 255; n++ }
        if (n == 0) return false
        val mr = sr.toFloat() / n; val mg = sg.toFloat() / n; val mb = sb.toFloat() / n
        val top = maxOf(mr, mg, mb)
        if (top < 60f) return false
        val gr = top / mr.coerceAtLeast(1f); val gg = top / mg.coerceAtLeast(1f); val gb = top / mb.coerceAtLeast(1f)
        var ink = 0; var coloured = 0
        for (c in px) {
            val r = minOf(255f, (c ushr 16 and 255) * gr); val g = minOf(255f, (c ushr 8 and 255) * gg); val b = minOf(255f, (c and 255) * gb)
            val l = (r + g + b) / 3f
            if (l < 25f || l > 175f) continue
            ink++
            if (maxOf(r, g, b) - minOf(r, g, b) >= 34f) coloured++
        }
        // a thin blue ballpoint signature is only a few percent of all ink on a printed page (Leo, 16.12.2026)
        return coloured >= 40 && (coloured * 100 >= ink * 3 || coloured >= 150)
    }

    /** Classify the rectified page after discounting shadows and the colour of the light. */
    fun resolveAuto(px: IntArray, w: Int, h: Int, card: Boolean = false): ScanFilter {
        if (card) return ScanFilter.PHOTO
        if (w < 8 || h < 8) return ScanFilter.PHOTO
        val stride = ((max(w, h) + 239) / 240).coerceAtLeast(1)
        val width = (w + stride - 1) / stride
        val height = (h + stride - 1) / stride
        val sample = IntArray(width * height) { i -> px[(i / width) * stride * w + (i % width) * stride] }
        val hasBrightPaper = paperShare(sample) >= .40f
        val plausibleDimPaper = sample.count { pixel ->
            val brightest = maxOf(pixel ushr 16 and 255, pixel ushr 8 and 255, pixel and 255)
            val darkest = minOf(pixel ushr 16 and 255, pixel ushr 8 and 255, pixel and 255)
            lum(pixel) >= 75 && brightest - darkest <= 48
        } * 100 >= sample.size * 65
        if (!hasBrightPaper && !plausibleDimPaper) return ScanFilter.PHOTO

        val corrected = apply(sample, width, height, ScanFilter.SHADOW_FREE)
        ScanLooks.preserveColourInk(corrected, sample)
        // 1.4.0 (owner 16.12.2026 09:11): blue pen keeps the page in colour; the shadow is removed by the colour look itself
        // 1.4.3 (user, notarised power of attorney 16.12.2026): a thin blue signature almost vanishes in the 240 px
        // sample, so the ink is also looked for in a denser one (~720 px) before the page is called black and white
        val denseInk by lazy {
            val st2 = ((max(w, h) + 719) / 720).coerceAtLeast(1)
            if (st2 >= stride) false else {
                val w2 = (w + st2 - 1) / st2; val h2 = (h + st2 - 1) / st2
                hasColouredInk(IntArray(w2 * h2) { i -> px[(i / w2) * st2 * w + (i % w2) * st2] })
            }
        }
        if (isColorful(corrected) || hasPrintedColour(sample) || hasColouredInk(sample) || denseInk) {
            val saturatedArea = sample.count { pixel ->
                val r = pixel ushr 16 and 255
                val g = pixel ushr 8 and 255
                val b = pixel and 255
                maxOf(r, g, b) - minOf(r, g, b) >= 38
            }
            return if (saturatedArea * 100 >= sample.size * 8 && hasContinuousTones(sample)) {
                ScanFilter.PHOTO
            } else ScanFilter.SMART_BW
        }
        val ink = corrected.count { lum(it) < 185 }
        val darkInk = corrected.count { lum(it) < 55 }
        val cleanPaper = corrected.count { lum(it) >= 230 }
        if (hasBrightPaper && cleanPaper * 100 >= corrected.size * 86 &&
            ink * 100 in (corrected.size * 3)..(corrected.size * 12) &&
            darkInk * 5 < ink * 2) return ScanFilter.SHADOW_FREE
        if (hasPrintedRows(corrected, width, height)) return cleanestDocument(sample, width, height)
        if (hasContinuousTones(corrected)) return ScanFilter.SHADOW_FREE
        if (!hasBrightPaper && (ink * 1000 < corrected.size * 3 || paperShare(corrected) < .70f)) return ScanFilter.PHOTO
        return cleanestDocument(sample, width, height)
    }

    /**
     * beta.27 (owner: "Signum does not find the filter with the cleanest picture"): the crisp black-and-white look
     * stays the first choice, but in dim light or under a shadow it can turn parts of the paper into dark blotches.
     * Both looks are tried on the small sample; when the crisp one makes far more of the page dark than the
     * shadow-free one (text alone is never that much), the shadow-free look is the cleaner, truer page.
     * Nothing is drawn or invented — both looks only change brightness of what is there.
     */
    private fun cleanestDocument(sample: IntArray, width: Int, height: Int): ScanFilter {
        val crisp = runCatching { apply(sample.copyOf(), width, height, ScanFilter.DOCUMENT_CLEAN) }.getOrNull() ?: return ScanFilter.DOCUMENT_CLEAN
        val soft = runCatching { apply(sample.copyOf(), width, height, ScanFilter.SHADOW_FREE) }.getOrNull() ?: return ScanFilter.DOCUMENT_CLEAN
        val darkCrisp = crisp.count { lum(it) < 128 }.toFloat() / crisp.size.coerceAtLeast(1)
        val darkSoft = soft.count { lum(it) < 128 }.toFloat() / soft.size.coerceAtLeast(1)
        return if (darkCrisp > .22f && darkCrisp > darkSoft * 1.8f) ScanFilter.SHADOW_FREE else ScanFilter.DOCUMENT_CLEAN
    }

    /** Repeated rows of fine, aligned ink should not mistake a shaded form for a photograph. */
    private fun hasPrintedRows(pixels: IntArray, w: Int, h: Int): Boolean {
        fun bands(along: Int, across: Int, brightness: (Int, Int) -> Int): Int {
            var groups = 0
            var previous = false
            for (row in 2 until across - 2) {
                var fineInk = 0
                var runs = 0
                var inRun = false
                for (col in 2 until along - 2) {
                    val current = brightness(col, row)
                    val isInk = current < 210 &&
                        minOf(brightness(col, row - 2), brightness(col, row + 2)) - current >= 17
                    if (isInk) {
                        fineInk++
                        if (!inRun) runs++
                    }
                    inRun = isInk
                }
                val printed = fineInk >= maxOf(5, along / 7) && runs >= 4
                if (printed && !previous) groups++
                previous = printed
            }
            return groups
        }
        return bands(w, h) { x, y -> lum(pixels[y * w + x]) } >= 4 ||
            bands(h, w) { y, x -> lum(pixels[y * w + x]) } >= 4
    }

    /** A clipped patch surrounded by darker material suggests direct flash reflection on a glossy page. */
    internal fun hasFlashHotspot(gray: ByteArray, width: Int, height: Int): Boolean {
        fun light(x: Int, y: Int) = gray[y * width + x].toInt() and 255
        for (y in 2 until height - 3) for (x in 2 until width - 3) {
            if (minOf(light(x, y), light(x + 1, y), light(x, y + 1), light(x + 1, y + 1)) < 246) continue
            val surroundings = listOf(light(x - 2, y), light(x + 3, y), light(x, y - 2), light(x, y + 3))
            if (surroundings.count { it in 55..218 } >= 3) return true
        }
        return false
    }

    /** Mixed illustrations and faint handwriting benefit from keeping midtones. */
    private fun hasContinuousTones(px: IntArray): Boolean {
        val bins = IntArray(8)
        val step = (px.size / 60_000).coerceAtLeast(1)
        var samples = 0
        for (i in px.indices step step) {
            val light = lum(px[i])
            if (light in 72..199) bins[(light - 72) / 16]++
            samples++
        }
        if (samples == 0) return false
        return bins.sum() * 5 >= samples && bins.count { it * 100 >= samples } >= 5
    }

    /** share of bright, nearly colourless pixels (white paper) */
    fun paperShare(px: IntArray): Float {
        if (px.isEmpty()) return 0f
        val step = maxOf(1, px.size / 60_000)
        var n = 0; var paper = 0; var i = 0
        while (i < px.size) {
            val c = px[i]
            val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
            if ((r * 299 + g * 587 + b * 114) / 1000 >= 150 && maxOf(r, g, b) - minOf(r, g, b) < 40) paper++
            n++; i += step
        }
        return paper.toFloat() / n
    }

    private fun binaryPixels(px: IntArray): IntArray =
        IntArray(px.size) { if (lum(px[it]) < 128) 0xFF000000.toInt() else -1 }

    /** Local Sauvola threshold with rolling sums, using O(width) extra working memory. */
    private fun thresholdDocument(gray: ByteArray, out: IntArray, w: Int, h: Int, finePrint: Boolean = false) {
        val penalty = if (finePrint) 0.035 else 0.08
        val ceiling = if (finePrint) 245.0 else 239.0
        val radius = (min(w, h) / 50).coerceIn(8, 48)
        val sums = IntArray(w)
        val squares = IntArray(w)
        fun updateRow(y: Int, sign: Int) {
            for (x in 0 until w) {
                val value = gray[y * w + x].toInt() and 255
                sums[x] += sign * value
                squares[x] += sign * value * value
            }
        }
        for (y in 0 until min(radius, h)) updateRow(y, 1)
        for (y in 0 until h) {
            if (y + radius < h) updateRow(y + radius, 1)
            if (y > radius) updateRow(y - radius - 1, -1)
            val rows = min(h - 1, y + radius) - max(0, y - radius) + 1
            var sum = 0
            var square = 0
            for (x in 0 until min(radius, w)) {
                sum += sums[x]
                square += squares[x]
            }
            for (x in 0 until w) {
                if (x + radius < w) {
                    sum += sums[x + radius]
                    square += squares[x + radius]
                }
                if (x > radius) {
                    sum -= sums[x - radius - 1]
                    square -= squares[x - radius - 1]
                }
                val count = rows * (min(w - 1, x + radius) - max(0, x - radius) + 1)
                val mean = sum.toDouble() / count
                val deviation = kotlin.math.sqrt((square.toDouble() / count - mean * mean).coerceAtLeast(0.0))
                // A high paper estimate plus a lower contrast penalty retains fine antialiased strokes.
                val threshold = (mean * (1 + penalty * (deviation / 128 - 1))).coerceIn(150.0, ceiling)
                val index = y * w + x
                out[index] = if ((gray[index].toInt() and 255) < threshold) 0xFF000000.toInt() else -1
            }
        }
    }

    /** Already processed black/white JPEGs can contain mild ringing around the two tones. */
    private fun resemblesBinarySource(pixels: IntArray): Boolean {
        var count = 0
        var midtones = 0
        var dark = 0
        var colored = 0
        for (i in pixels.indices step (pixels.size / 20_000).coerceAtLeast(1)) {
            val p = pixels[i]
            val l = lum(p)
            if (l in 25..238) midtones++
            if (l < 25) dark++
            val r = p shr 16 and 255
            val g = p shr 8 and 255
            val b = p and 255
            if (maxOf(r, g, b) - minOf(r, g, b) > 8) colored++
            count++
        }
        return dark >= count * 0.002 && midtones < count * 0.012 && colored < count * 0.002
    }

    /** Reject a threshold that erases too many locally distinguishable marks or tonal regions. */
    private fun losesFineDetail(gray: ByteArray, binary: IntArray, w: Int, h: Int, gate: ContrastGate? = null): Boolean {
        var edges = 0
        var lost = 0
        fun l(i: Int) = gray[i].toInt() and 255
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val center = l(i)
            val neighbor = maxOf(l(i - 1), l(i + 1), l(i - w), l(i + w))
            // shallow folds, wrinkles and noise are not detail that black-and-white has to keep
            if (center < 248 && neighbor - center >= 10 && gate?.ink(i) != false) {
                edges++
                if (binary[i] == -1) lost++
            }
        }
        return lost >= 4 && lost.toLong() * 100 >= edges.toLong() * 4
    }

    /**
     * 1.2.3 contrast gate for black-and-white documents. Real ink is either a narrow valley (thin strokes, pale
     * table rules: at least 5 % darker than the paper on both sides within ~3 px on a clean page, more when the
     * sensor noise is higher) or deep (below 70 % of the paper within ~12 px, or below half of white after
     * normalisation, which also fills bold strokes). A fold, crease, wrinkle or low-light noise is a wide,
     * shallow dip or a one-sided slope and fails both tests, so it stays white instead of becoming a heavy
     * black line or speckle. In noisy pages the paper level is estimated from a
     * slightly smoothed copy so that noise peaks do not raise it; the pixel itself is compared unsmoothed.
     */
    internal class ContrastGate(private val value: ByteArray, private val w: Int, private val h: Int,
                                /** noise of the unsmoothed page; pass it when [value] was already denoised */
                                val noise: Float = estimateNoise(value, w, h)) {
        private val unit = max(1, (min(w, h) / 900f).roundToInt())
        // 8-bit working planes (a 12 MP page needs 3 x 12 MB, not 3 x 48 MB)
        /** brightest pixel in a short run along the row / the column (radius = unit) */
        private val rowMax: ByteArray
        private val colMax: ByteArray
        private val large: ByteArray
        init {
            val base = if (noise >= 3f) blur3(value, w, h) else value
            rowMax = maxLine(base, w, h, unit, horizontal = true)
            colMax = maxLine(base, w, h, unit, horizontal = false)
            large = maxLine(maxLine(base, w, h, 12 * unit, horizontal = true), w, h, 12 * unit, horizontal = false)
        }
        /** a thin mark must be this much darker than the paper on both sides: 5 % on a clean page, more with noise */
        private val thin = 1f - maxOf(0.05f, 3.5f * noise / 255f).coerceAtMost(0.22f)
        private fun u(a: ByteArray, i: Int) = a[i].toInt() and 255
        fun ink(i: Int): Boolean {
            val v = u(value, i)
            if (v < 128 || v * 10 < u(large, i) * 7) return true
            val x = i % w; val y = i / w; val o = 2 * unit
            // a valley: darker than the paper on BOTH sides along the row or the column. A fold or a
            // shadow edge is a slope (darker on one side only) or a valley that is too wide to be ink.
            if (x - o >= 0 && x + o < w && v < min(u(rowMax, i - o), u(rowMax, i + o)) * thin) return true
            if (y - o >= 0 && y + o < h && v < min(u(colMax, i - o * w), u(colMax, i + o * w)) * thin) return true
            return false
        }
        /** [out]: ARGB black (0xFF000000) or white (-1) */
        fun apply(out: IntArray) {
            for (i in out.indices) {
                if (u(value, i) < 128) out[i] = 0xFF000000.toInt()
                else if (out[i] != -1 && !ink(i)) out[i] = -1
            }
        }
        /** [binary]: 8-bit 0 = ink, 255 = paper (OpenCV threshold output) */
        fun apply(binary: ByteArray) {
            for (i in binary.indices) {
                if (u(value, i) < 128) binary[i] = 0
                else if (binary[i].toInt() and 255 < 128 && !ink(i)) binary[i] = 255.toByte()
            }
        }
    }

    /** Robust noise level: median absolute difference to the 3x3 median on bright (paper) pixels, x1.48. */
    internal fun estimateNoise(v: ByteArray, w: Int, h: Int): Float {
        if (w < 3 || h < 3) return 0f
        val hist = IntArray(256); var n = 0
        val buf = IntArray(9)
        val step = max(1, (w * h) / 60_000)
        var i = w + 1
        while (i < w * h - w - 1) {
            val x = i % w
            if (x in 1 until w - 1) {
                var k = 0
                for (dy in -1..1) for (dx in -1..1) buf[k++] = v[i + dy * w + dx].toInt() and 255
                buf.sort()
                val med = buf[4]
                if (med > 180) { hist[kotlin.math.abs((v[i].toInt() and 255) - med).coerceAtMost(255)]++; n++ }
            }
            i += step
        }
        if (n == 0) return 0f
        var acc = 0
        for (d in 0..255) { acc += hist[d]; if (acc * 2 >= n) return d * 1.48f }
        return 0f
    }

    /** [1 2 1] x [1 2 1] smoothing, 8-bit. */
    private fun blur3(v: ByteArray, w: Int, h: Int): ByteArray {
        fun u(i: Int) = v[i].toInt() and 255
        val tmp = ByteArray(v.size); val out = ByteArray(v.size)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            tmp[i] = ((u(y * w + max(0, x - 1)) + 2 * u(i) + u(y * w + min(w - 1, x + 1))) / 4).toByte()
        }
        fun t(i: Int) = tmp[i].toInt() and 255
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            out[i] = ((t(max(0, y - 1) * w + x) + 2 * t(i) + t(min(h - 1, y + 1) * w + x)) / 4).toByte()
        }
        return out
    }

    /** 1-D maximum along rows or columns (radius r) with a monotonic deque: O(pixels), 8-bit. */
    private fun maxLine(v: ByteArray, w: Int, h: Int, r: Int, horizontal: Boolean): ByteArray {
        val out = ByteArray(v.size)
        val len = if (horizontal) w else h
        val lines = if (horizontal) h else w
        val dq = IntArray(len)
        fun at(line: Int, p: Int) = if (horizontal) line * w + p else p * w + line
        for (line in 0 until lines) {
            var head = 0; var tail = 0; var next = 0
            for (p in 0 until len) {
                while (next < len && next <= p + r) {
                    val value = v[at(line, next)].toInt() and 255
                    while (tail > head && (v[at(line, dq[tail - 1])].toInt() and 255) <= value) tail--
                    dq[tail++] = next; next++
                }
                while (dq[head] < p - r) head++
                out[at(line, p)] = v[at(line, dq[head])]
            }
        }
        return out
    }

    fun isDarkOrBlurry(gray: IntArray, w: Int, h: Int): Boolean {
        if (w < 3 || h < 3) return false
        if (gray.average() < 45.0) return true
        var sum = 0.0
        var squares = 0.0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val laplacian = 4 * gray[i] - gray[i - 1] - gray[i + 1] - gray[i - w] - gray[i + w]
            sum += laplacian
            squares += laplacian * laplacian
        }
        val count = (w - 2) * (h - 2)
        val mean = sum / count
        return squares / count - mean * mean < 36.0
    }

    /** Paper-normalised luminance (paper ≈ 245) with the same paper estimate as [apply]. */
    private fun normalizedGray(px: IntArray, w: Int, h: Int): ByteArray {
        val g = apply(px, w, h, ScanFilter.SHADOW_FREE)
        return ByteArray(g.size) { (lum(g[it]) * 245 / 255).toByte() }
    }

    private fun lum(c: Int) = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000
    private fun argb(r: Float, g: Float, b: Float) =
        (0xFF shl 24) or ((r * 255).roundToInt() shl 16) or ((g * 255).roundToInt() shl 8) or (b * 255).roundToInt()

    private fun median(a: FloatArray, w: Int, h: Int): FloatArray {
        val o = FloatArray(a.size); val buf = FloatArray(9)
        for (y in 0 until h) for (x in 0 until w) {
            var n = 0
            for (k in -1..1) for (l in -1..1) { val yy = (y + k).coerceIn(0, h - 1); val xx = (x + l).coerceIn(0, w - 1); buf[n++] = a[yy * w + xx] }
            buf.sort(0, n); o[y * w + x] = buf[n / 2]
        }
        return o
    }

    private fun smooth(a: FloatArray, w: Int, h: Int): FloatArray {
        val o = FloatArray(a.size)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f; var n = 0
            for (k in -1..1) for (l in -1..1) { val yy = y + k; val xx = x + l; if (yy in 0 until h && xx in 0 until w) { s += a[yy * w + xx]; n++ } }
            o[y * w + x] = s / n
        }
        return o
    }


}


/**
 * 1.2.4 scan looks (owner request: as many choices as Adobe Scan). Input: the paper-normalised colour page (paper ≈
 * white, shadows divided out) – or the untouched photo for PHOTO. Pure functions on ARGB pixels; the original photo
 * file is never changed, so every look can be changed or reset later.
 */
object ScanLooks {
    private fun ch(c: Int, s: Int) = ((c shr s) and 255) / 255f
    private fun pack(r: Float, g: Float, b: Float) = (0xFF shl 24) or ((r.coerceIn(0f, 1f) * 255).roundToInt() shl 16) or
        ((g.coerceIn(0f, 1f) * 255).roundToInt() shl 8) or (b.coerceIn(0f, 1f) * 255).roundToInt()
    private fun sat(r: Float, g: Float, b: Float, k: Float): Triple<Float, Float, Float> {
        val m = 0.299f * r + 0.587f * g + 0.114f * b
        return Triple(m + (r - m) * k, m + (g - m) * k, m + (b - m) * k)
    }

    /** A solid ink patch can fill the local paper sample. Restore its colour when whitening erases it. */
    fun preserveColourInk(result: IntArray, source: IntArray, offset: Int = 0) {
        for (i in source.indices) {
            val original = source[i]
            val r = original ushr 16 and 255
            val g = original ushr 8 and 255
            val b = original and 255
            val range = maxOf(r, g, b) - minOf(r, g, b)
            val luminance = (77 * r + 150 * g + 29 * b) ushr 8
            if (range < 42 || luminance >= 190) continue
            val index = offset + i
            val processed = result[index]
            val pr = processed ushr 16 and 255
            val pg = processed ushr 8 and 255
            val pb = processed and 255
            if ((maxOf(pr, pg, pb) - minOf(pr, pg, pb)) * 2 >= range) continue
            result[index] = pack((0.7f * r + 0.3f * pr) / 255f,
                (0.7f * g + 0.3f * pg) / 255f, (0.7f * b + 0.3f * pb) / 255f)
        }
    }

    /** Adds bounded luminance detail to colour scans using three rows of scratch space. */
    fun sharpenColor(px: IntArray, width: Int, height: Int) {
        if (width < 3 || height < 3) return
        val rows = Array(3) { IntArray(width) }
        fun readRow(y: Int) {
            val row = rows[y % 3]
            for (x in row.indices) {
                val rgb = px[y * width + x]
                row[x] = ((rgb ushr 16 and 255) * 77 + (rgb ushr 8 and 255) * 150 + (rgb and 255) * 29) ushr 8
            }
        }
        readRow(0)
        readRow(1)
        for (y in 1 until height - 1) {
            readRow(y + 1)
            val above = rows[(y - 1) % 3]
            val center = rows[y % 3]
            val below = rows[(y + 1) % 3]
            for (x in 1 until width - 1) {
                val edge = 4 * center[x] - center[x - 1] - center[x + 1] - above[x] - below[x]
                val delta = (edge / 12).coerceIn(-8, 8)
                if (delta == 0) continue
                val i = y * width + x
                val rgb = px[i]
                val r = rgb ushr 16 and 255
                val g = rgb ushr 8 and 255
                val b = rgb and 255
                val safe = delta.coerceIn(-minOf(r, g, b), 255 - maxOf(r, g, b))
                px[i] = rgb + safe * 0x010101
            }
        }
    }

    /**
     * 1.7.4, the board look of a scanned page. [dark]: how much darker each spot is than the paper round it (0..255).
     * Paper and glare become white; thin print that is clearly darker than its surroundings stays readable; only real
     * colour (markers, stamps) is made stronger, so black print does not get coloured seams.
     */
    fun whiteboard(px: IntArray, dark: ByteArray) {
        val curve = FloatArray(256) { val v = it / 255f; if (v >= 0.86f) 1f else (v / 0.86f) * (v / 0.86f) }
        for (i in px.indices) {
            val p = px[i]; val r0 = p shr 16 and 255; val g0 = p shr 8 and 255; val b0 = p and 255
            var r = curve[r0]; var g = curve[g0]; var b = curve[b0]
            val m = (r + g + b) / 3f
            val chroma = (maxOf(r0, g0, b0) - minOf(r0, g0, b0)) / 255f
            val k = 1f + 0.7f * ((chroma - 0.15f) / 0.15f).coerceIn(0f, 1f)
            r = (m + (r - m) * k).coerceIn(0f, 1f); g = (m + (g - m) * k).coerceIn(0f, 1f); b = (m + (b - m) * k).coerceIn(0f, 1f)
            val d = dark[i].toInt() and 255
            if (d > 22) {
                val ink = ((255f - d * 1.8f) / 255f).coerceAtLeast(0f); val light = 0.299f * r + 0.587f * g + 0.114f * b
                if (light > ink) { val f = 1f - ((d - 22) / 16f).coerceAtMost(1f) * (1f - ink / light); r *= f; g *= f; b *= f }
            }
            px[i] = (0xff shl 24) or ((r * 255f + 0.5f).toInt() shl 16) or ((g * 255f + 0.5f).toInt() shl 8) or (b * 255f + 0.5f).toInt()
        }
    }

    /** finishes [px] in place for [filter]; [whiteboardCurve]: the WHITEBOARD look still needs its curve */
    fun finish(px: IntArray, filter: ScanFilter, whiteboardCurve: Boolean = false) {
        when (filter) {
            ScanFilter.PHOTO -> autoLevels(px)
            ScanFilter.WHITEBOARD -> if (whiteboardCurve) for (i in px.indices) {
                fun wb(v: Float) = if (v >= 0.78f) 1f else (v / 0.78f).pow(1.6f)
                val (r, g, b) = sat(wb(ch(px[i], 16)), wb(ch(px[i], 8)), wb(ch(px[i], 0)), 1.7f)
                px[i] = pack(r, g, b)
            }
            ScanFilter.SHADOW_FREE -> Unit // the normalised page itself: lighting gone, tones and colours kept
            ScanFilter.DOCUMENT_COLOR -> for (i in px.indices) {
                // 15.12.2026 (like Adobe): the curve works on brightness and keeps each colour's hue and strength —
                // per-channel curves turned teal into bright cyan. Only paper (bright, no colour) becomes pure white;
                // text gets darker and crisp; colours just a touch richer
                val r0 = ch(px[i], 16); val g0 = ch(px[i], 8); val b0 = ch(px[i], 0)
                val l = 0.299f * r0 + 0.587f * g0 + 0.114f * b0
                val chroma = maxOf(r0, g0, b0) - minOf(r0, g0, b0)
                if (l >= 0.88f && chroma < 0.045f) { px[i] = -1; continue }
                val target = if (l >= 0.90f) l + (1f - l) * 0.6f else (l / 0.90f).pow(1.35f) * 0.90f
                val k = if (l > 0.001f) target / l else 0f
                // 1.4.0: a thin blue/violet ballpoint stroke keeps a clearly visible colour; every other colour (red stamp,
                // logos, photos) keeps the usual gentle 1.08 so the page does not look over-coloured
                val blueInk = chroma >= 0.10f && l < 0.80f && b0 > r0 && b0 > g0
                val (r, g, b) = sat(r0 * k, g0 * k, b0 * k, if (blueInk) 1.20f else 1.08f)
                px[i] = pack(r, g, b)
            }
            ScanFilter.HIGH_CONTRAST -> for (i in px.indices) {
                val l = 0.299f * ch(px[i], 16) + 0.587f * ch(px[i], 8) + 0.114f * ch(px[i], 0)
                val x = ((l - 0.30f) / 0.55f).coerceIn(0f, 1f); val v = x * x * (3 - 2 * x)
                px[i] = pack(v, v, v)
            }
            ScanFilter.RECEIPT -> for (i in px.indices) {
                // faded thermal print: light grey becomes readable black, paper white
                val l = 0.299f * ch(px[i], 16) + 0.587f * ch(px[i], 8) + 0.114f * ch(px[i], 0)
                val v = if (l >= 0.85f) 1f else (l / 0.85f).pow(3.5f)
                px[i] = pack(v, v, v)
            }
            ScanFilter.INK -> for (i in px.indices) {
                // handwriting / pen: strokes stronger and more saturated, paper white
                fun t(v: Float) = if (v >= 0.90f) 1f else (v / 0.90f).pow(1.8f)
                val (r, g, b) = sat(t(ch(px[i], 16)), t(ch(px[i], 8)), t(ch(px[i], 0)), 1.5f)
                px[i] = pack(r, g, b)
            }
            else -> Unit
        }
    }

    /** photo look: per-channel stretch between the 0.5 % and 99.5 % levels, slightly richer colour */
    fun autoLevels(px: IntArray) {
        if (px.isEmpty()) return
        val lo = IntArray(3); val hi = IntArray(3)
        for ((k, s) in intArrayOf(16, 8, 0).withIndex()) {
            val hist = IntArray(256); for (c in px) hist[(c shr s) and 255]++
            // 1.2.6: gentle — at most 0.2 % clipped per end, so highlights (white text, holograms) are not blown
            val cut = (px.size * 0.002f).toInt()
            var acc = 0; lo[k] = 0; for (v in 0..255) { acc += hist[v]; if (acc > cut) { lo[k] = v; break } }
            acc = 0; hi[k] = 255; for (v in 255 downTo 0) { acc += hist[v]; if (acc > cut) { hi[k] = v; break } }
            if (hi[k] - lo[k] < 32) { lo[k] = 0; hi[k] = 255 }
            // never stretch one channel much more than the others (keeps the card's own colour, e.g. a yellow card)
            lo[k] = minOf(lo[k], 40); hi[k] = maxOf(hi[k], 215)
        }
        for (i in px.indices) {
            val c = px[i]
            fun st(s: Int, k: Int) = ((((c shr s) and 255) - lo[k]).toFloat() / (hi[k] - lo[k])).coerceIn(0f, 1f)
            val (r, g, b) = sat(st(16, 0), st(8, 1), st(0, 2), 1.03f)
            px[i] = ((c ushr 24) shl 24) or (pack(r, g, b) and 0xFFFFFF)
        }
    }

    /** intensity 0..100 of a look: blends the finished look with the plain photo */
    fun blend(look: IntArray, original: IntArray, strength: Int) {
        val s = strength.coerceIn(0, 100) / 100f
        if (s >= 1f || look.size != original.size) return
        for (i in look.indices) {
            val a = look[i]; val o = original[i]
            fun m(sh: Int) = (((o shr sh) and 255) * (1 - s) + ((a shr sh) and 255) * s).roundToInt().coerceIn(0, 255)
            look[i] = (0xFF shl 24) or (m(16) shl 16) or (m(8) shl 8) or m(0)
        }
    }
}
