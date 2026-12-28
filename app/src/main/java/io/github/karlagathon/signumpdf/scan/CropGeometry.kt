package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs
import kotlin.math.min

internal object CropGeometry {
    fun valid(q: FloatArray): Boolean {
        if (q.size != 8 || q.any { !it.isFinite() || it !in 0f..1f }) return false
        return (0..3).all { k ->
            val a = k * 2
            val b = ((k + 1) % 4) * 2
            val c = ((k + 2) % 4) * 2
            (q[b] - q[a]) * (q[c+1] - q[b+1]) - (q[b+1] - q[a+1]) * (q[c] - q[b]) > 0.0001f
        }
    }

    fun rectangular(q: FloatArray) = valid(q) && abs(q[0]-q[6]) < 0.0001f &&
        abs(q[2]-q[4]) < 0.0001f && abs(q[1]-q[3]) < 0.0001f && abs(q[5]-q[7]) < 0.0001f

    fun resize(q: FloatArray, corner: Int, dx: Float, dy: Float, width: Int, height: Int): FloatArray =
        scale(q, q[2 * corner], q[2 * corner + 1], dx, dy, width, height)

    /** 1.8.3: Ratio stays on when a whole side is pulled: everything grows or shrinks with the middle of that side */
    fun resizeSide(q: FloatArray, side: Int, dx: Float, dy: Float, width: Int, height: Int): FloatArray {
        val a = side * 2; val b = ((side + 1) % 4) * 2
        return scale(q, (q[a] + q[b]) / 2, (q[a + 1] + q[b + 1]) / 2, dx, dy, width, height)
    }

    /** round the middle, so that the point [px], [py] goes the finger's way */
    private fun scale(q: FloatArray, px: Float, py: Float, dx: Float, dy: Float, width: Int, height: Int): FloatArray {
        val cx = (q[0] + q[2] + q[4] + q[6]) / 4
        val cy = (q[1] + q[3] + q[5] + q[7]) / 4
        val x = (px - cx) * width
        val y = (py - cy) * height
        val distance = x * x + y * y
        if (distance == 0f) return q
        val factor = 1 + (x * dx * width + y * dy * height) / distance
        val maxScale = q.indices.minOf { i ->
            val center = if (i % 2 == 0) cx else cy
            val offset = q[i] - center
            when {
                offset > 0f -> (1 - center) / offset
                offset < 0f -> center / -offset
                else -> Float.POSITIVE_INFINITY
            }
        }
        val scale = factor.coerceIn(min(maxScale, 8f / kotlin.math.sqrt(distance)), maxScale)
        return FloatArray(8) { i ->
            val center = if (i%2 == 0) cx else cy
            (center + (q[i]-center)*scale).coerceIn(0f,1f)
        }
    }

    fun translate(q: FloatArray, dx: Float, dy: Float): FloatArray {
        val x = dx.coerceIn(-(0..3).minOf { q[it * 2] }, 1 - (0..3).maxOf { q[it * 2] })
        val y = dy.coerceIn(-(0..3).minOf { q[it * 2 + 1] }, 1 - (0..3).maxOf { q[it * 2 + 1] })
        return FloatArray(8) { i -> q[i] + if (i%2 == 0) x else y }
    }

    /**
     * 1.8.2: moves one whole side ([side] = the one between corner [side] and the next) by the finger's way [dx], [dy] (shares of the picture).
     * Only what goes across the side counts, so its direction stays; it stops at the edge of the picture.
     */
    fun moveSide(q: FloatArray, side: Int, dx: Float, dy: Float, width: Int, height: Int): FloatArray {
        if (width <= 0 || height <= 0) return q
        val a = side * 2; val b = ((side + 1) % 4) * 2
        val ex = (q[b] - q[a]) * width; val ey = (q[b + 1] - q[a + 1]) * height; val far = ex * ex + ey * ey
        if (far <= 0f) return q
        val across = (dx * width * -ey + dy * height * ex) / far
        var mx = across * -ey / width; var my = across * ex / height
        // the whole side stops together, or it would turn at the edge of the picture
        var part = 1f
        for (i in listOf(a, b)) {
            if (mx > 0f) part = min(part, (1f - q[i]) / mx) else if (mx < 0f) part = min(part, q[i] / -mx)
            if (my > 0f) part = min(part, (1f - q[i + 1]) / my) else if (my < 0f) part = min(part, q[i + 1] / -my)
        }
        part = part.coerceIn(0f, 1f); mx *= part; my *= part
        val out = q.copyOf()
        for (i in listOf(a, b)) { out[i] = (out[i] + mx).coerceIn(0f, 1f); out[i + 1] = (out[i + 1] + my).coerceIn(0f, 1f) }
        return if (valid(out)) out else q
    }

    /**
     * Largest axis-aligned rectangle with the given aspect ([ratio] = long side / short side) that fits inside
     * the bounding box of [q], centred on it. Orientation follows the current crop (portrait stays portrait).
     */
    fun withRatio(q: FloatArray, ratio: Float, width: Int, height: Int): FloatArray {
        if (width <= 0 || height <= 0 || ratio <= 0f) return q
        val x0 = (0..3).minOf { q[it * 2] } * width; val x1 = (0..3).maxOf { q[it * 2] } * width
        val y0 = (0..3).minOf { q[it * 2 + 1] } * height; val y1 = (0..3).maxOf { q[it * 2 + 1] } * height
        val bw = x1 - x0; val bh = y1 - y0
        if (bw <= 1f || bh <= 1f) return q
        val r = if (bw >= bh) kotlin.math.max(ratio, 1f / ratio) else kotlin.math.min(ratio, 1f / ratio)
        var w = bw; var h = bw / r
        if (h > bh) { h = bh; w = bh * r }
        val cx = (x0 + x1) / 2; val cy = (y0 + y1) / 2
        val l = (cx - w / 2) / width; val rr = (cx + w / 2) / width
        val t = (cy - h / 2) / height; val b = (cy + h / 2) / height
        return floatArrayOf(l, t, rr, t, rr, b, l, b).takeIf(::valid) ?: q
    }

    /**
     * Rotates the crop around its centre by [degrees] in picture pixels, so the flattened page comes out
     * turned the other way (straightening a slightly tilted page). Shrinks the crop if it would leave the photo.
     */
    fun rotate(q: FloatArray, degrees: Float, width: Int, height: Int): FloatArray {
        if (width <= 0 || height <= 0 || degrees == 0f) return q
        val a = Math.toRadians(degrees.toDouble())
        val cos = kotlin.math.cos(a).toFloat(); val sin = kotlin.math.sin(a).toFloat()
        val cx = (0..3).map { q[it * 2] }.average().toFloat() * width
        val cy = (0..3).map { q[it * 2 + 1] }.average().toFloat() * height
        var scale = 1f
        repeat(40) {
            val out = FloatArray(8) { 0f }
            for (k in 0..3) {
                val x = (q[k * 2] * width - cx) * scale; val y = (q[k * 2 + 1] * height - cy) * scale
                out[k * 2] = (cx + x * cos - y * sin) / width
                out[k * 2 + 1] = (cy + x * sin + y * cos) / height
            }
            if (out.all { it in 0f..1f } && valid(out)) return out
            scale *= 0.97f
        }
        return q
    }

    /**
     * beta.27: [outer] is a clearly larger page (at least 1.3× the area) that contains every corner of [inner]
     * (a table or a coloured block inside the page that the edge finder took for the page).
     */
    fun enclosesLarger(outer: FloatArray, inner: FloatArray): Boolean {
        if (!valid(outer) || !valid(inner) || area(outer) < area(inner) * 1.3f) return false
        val grown = expand(outer, 1.03f)
        return (0..3).all { k -> inside(grown, inner[k * 2], inner[k * 2 + 1]) }
    }

    private fun inside(q: FloatArray, x: Float, y: Float): Boolean = (0..3).all { k ->
        val a = k * 2; val b = ((k + 1) % 4) * 2
        (q[b] - q[a]) * (y - q[a + 1]) - (q[b + 1] - q[a + 1]) * (x - q[a]) >= 0f
    }

    private fun area(q: FloatArray): Float =
        abs((0..3).sumOf { k -> val n = (k + 1) % 4; (q[2*k]*q[2*n+1] - q[2*n]*q[2*k+1]).toDouble() }).toFloat() / 2

    fun expand(q: FloatArray, factor: Float): FloatArray {
        val x = (0..3).map { q[it * 2] }.average().toFloat()
        val y = (0..3).map { q[it * 2 + 1] }.average().toFloat()
        return FloatArray(8) { i ->
            val center = if (i % 2 == 0) x else y
            (center + (q[i] - center) * factor).coerceIn(0f, 1f)
        }.takeIf(::valid) ?: q
    }

    /** Larger candidate must enclose the smaller one and share opposing side lines. */
    fun surroundsPartial(inner: FloatArray, outer: FloatArray): Boolean {
        if (!valid(inner) || !valid(outer) || area(outer) < area(inner) * 1.17f) return false
        fun distance(x: Float, y: Float, edge: Int): Float {
            val a = edge * 2
            val b = ((edge + 1) % 4) * 2
            val dx = outer[b] - outer[a]
            val dy = outer[b + 1] - outer[a + 1]
            return (dx * (y - outer[a + 1]) - dy * (x - outer[a])) / kotlin.math.hypot(dx, dy)
        }
        if ((0..3).any { k -> (0..3).any { distance(inner[k * 2], inner[k * 2 + 1], it) < -.022f } }) return false
        fun aligned(edge: Int): Boolean {
            val next = (edge + 1) % 4
            return abs(distance(inner[edge * 2], inner[edge * 2 + 1], edge)) < .025f &&
                abs(distance(inner[next * 2], inner[next * 2 + 1], edge)) < .025f
        }
        return (aligned(0) && aligned(2)) || (aligned(1) && aligned(3))
    }

    /**
     * Stacked sheets, overlapping brochures or a page lying on another page give two plausible boundaries.
     * The result is ambiguous when a clearly different crop (a corner moved by more than [cornerShift] of the
     * picture or a different size) scores almost as well as the winner. The caller then asks for a manual
     * crop instead of silently choosing one of them.
     */
    fun ambiguous(best: FloatArray, bestScore: Double, alternatives: List<Pair<FloatArray, Double>>,
                  ratio: Double = 0.93, cornerShift: Float = 0.06f): Boolean {
        if (bestScore <= 0.0) return false
        val bestArea = area(best)
        return alternatives.any { (q, score) ->
            if (score < bestScore * ratio || q.size != 8) return@any false
            val moved = (0..3).maxOf { k -> maxOf(abs(q[2*k] - best[2*k]), abs(q[2*k+1] - best[2*k+1])) }
            val sized = abs(area(q) - bestArea) / maxOf(bestArea, 0.0001f)
            moved > cornerShift && sized > 0.08f
        }
    }
}
