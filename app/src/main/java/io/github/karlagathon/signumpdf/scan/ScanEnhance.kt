package io.github.karlagathon.signumpdf.scan

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** How a scanned page should look. */
enum class ScanFilter { SCAN, GRAY, BW, ORIGINAL, WHITEBOARD, DOCUMENT_BW, DOCUMENT_BW_EXPLICIT;

    val isDocumentBw: Boolean get() = this == DOCUMENT_BW || this == DOCUMENT_BW_EXPLICIT

    companion object {
        val documentOrder = listOf(DOCUMENT_BW, ORIGINAL, GRAY, SCAN)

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
        if (filter.isDocumentBw && resemblesBinarySource(px)) {
            return if (filter == ScanFilter.DOCUMENT_BW_EXPLICIT) binaryPixels(px) else px
        }
        if (filter == ScanFilter.DOCUMENT_BW_EXPLICIT && (w < 8 || h < 8)) return binaryPixels(px)
        if (filter == ScanFilter.GRAY) return IntArray(px.size) { 0xff000000.toInt() or (lum(px[it]) * 0x010101) }
        if (filter == ScanFilter.ORIGINAL || w < 8 || h < 8) return px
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
                    else -> { val l = ((0.299f * nr + 0.587f * ng + 0.114f * nb - 0.6f) / 0.2f).coerceIn(0f, 1f); argb(l, l, l) }
                }
            }
        }
        if (document != null) {
            thresholdDocument(document, out, w, h)
            if (losesFineDetail(document, out, w, h)) {
                val initialInk = out.count { it != -1 }
                thresholdDocument(document, out, w, h, finePrint = true)
                val excessInk = out.count { it != -1 } - initialInk
                if (filter == ScanFilter.DOCUMENT_BW &&
                    (excessInk.toLong() * 20 > px.size || losesFineDetail(document, out, w, h))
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
    private fun losesFineDetail(gray: ByteArray, binary: IntArray, w: Int, h: Int): Boolean {
        var edges = 0
        var lost = 0
        fun l(i: Int) = gray[i].toInt() and 255
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val center = l(i)
            val neighbor = maxOf(l(i - 1), l(i + 1), l(i - w), l(i + w))
            if (center < 248 && neighbor - center >= 10) {
                edges++
                if (binary[i] == -1) lost++
            }
        }
        return lost >= 4 && lost.toLong() * 100 >= edges.toLong() * 4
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

    /** ID card: front and back at real size (85.6 x 54 mm) on one A4 page, 200 dpi. Inputs are ARGB card images. */
    fun idCardPage(front: Pair<IntArray, IntArray>?, back: Pair<IntArray, IntArray>?): Triple<IntArray, Int, Int> {
        // each Pair = (pixels, [w, h])
        val W = 1654; val H = 2339
        val out = IntArray(W * H) { -1 }
        val cw = (85.6f / 210f * W).roundToInt(); val ch = (54f / 297f * H).roundToInt()
        fun put(card: Pair<IntArray, IntArray>, top: Int) {
            val (p, d) = card; val w = d[0]; val h = d[1]
            // landscape cards: rotate portrait shots
            val portrait = h > w
            val longSide = maxOf(w, h)
            val shortSide = minOf(w, h)
            val scale = minOf(cw.toDouble() / longSide, ch.toDouble() / shortSide)
            val width = (longSide * scale).roundToInt().coerceIn(1, cw)
            val height = (shortSide * scale).roundToInt().coerceIn(1, ch)
            val left = (W - width) / 2
            val yOffset = top + (ch - height) / 2
            for (y in 0 until height) for (x in 0 until width) {
                val sx = if (portrait) (height - 1 - y) * w / height else x * w / width
                val sy = if (portrait) x * h / width else y * h / height
                out[(yOffset + y) * W + left + x] = p[sy * w + sx]
            }
        }
        front?.let { put(it, (H * 0.12f).roundToInt()) }
        back?.let { put(it, (H * 0.12f).roundToInt() + ch + (H * 0.06f).roundToInt()) }
        return Triple(out, W, H)
    }
}
