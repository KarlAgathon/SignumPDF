package io.github.karlagathon.signumpdf.scan

/**
 * 1.5.9 (owner's report 23.12.2026: the second paper took 20 seconds). Several finders look for the paper; when the first one was
 * unsure every half second, the outline jumped between two answers and the steady time began anew each time. Now an outline is
 * checked against the picture itself: along a real paper edge it is brighter (or darker) on one side almost everywhere. An outline that
 * really lies on edges overrules one that does not, and it is kept for a moment when the finders lose it. Papers only, never ID cards.
 */
class OutlinePick159 {
    private var last: FloatArray? = null
    private var sureAt = 0L
    /** the outline that was kept although no finder gave it this time */
    var held = false
        private set

    fun reset() { last = null; sureAt = 0L; held = false }

    /** [found] in the order in which they were trusted until now; null entries = nothing found. The answer is the index, -1 = [outline] is kept, null = nothing */
    fun pick(gray: IntArray, w: Int, h: Int, found: List<FloatArray?>, now: Long): Int? {
        held = false
        val usable = found.withIndex().filter { it.value?.let(CropGeometry::valid) == true }
        var best = usable.firstOrNull()?.index
        var score = best?.let { support(gray, w, h, found[it]!!) } ?: 0f
        for ((i, q) in usable) {
            if (i == best) continue
            val s = support(gray, w, h, q!!)
            // a box printed inside the paper never overrules the paper
            if (s >= CLEAR && s >= score + MORE && !CropGeometry.enclosesLarger(found[best!!]!!, q)) { best = i; score = s }
        }
        val old = last
        if (old != null && now - sureAt <= KEEP && (best == null || moved(found[best]!!, old) > NEAR)) {
            val s = support(gray, w, h, old)
            if (s >= CLEAR && s >= score - .1f && (best == null || !CropGeometry.enclosesLarger(found[best]!!, old))) { held = true; return -1 }
        }
        if (best == null) { if (now - sureAt > KEEP) last = null; return null }
        last = found[best]!!.copyOf(); sureAt = now
        return best
    }

    val outline: FloatArray? get() = last?.copyOf()

    companion object {
        /** share of an edge that must look like an edge */
        const val CLEAR = .6f
        const val MORE = .3f
        const val KEEP = 700L
        const val NEAR = .05f

        fun moved(a: FloatArray, b: FloatArray) = a.indices.maxOf { kotlin.math.abs(a[it] - b[it]) }

        /** 0..1: how much of the outline [q] (normalised corners, clockwise or not) lies on an edge between two brightnesses */
        fun support(gray: IntArray, w: Int, h: Int, q: FloatArray): Float {
            if (q.size != 8 || w < 40 || h < 40 || gray.size < w * h) return 0f
            val cx = (0..3).sumOf { (q[it * 2] * w).toDouble() } / 4; val cy = (0..3).sumOf { (q[it * 2 + 1] * h).toDouble() } / 4
            val d = maxOf(4.0, minOf(w, h) * .0085)
            fun at(x: Double, y: Double): Int { val xi = x.toInt(); val yi = y.toInt()
                if (xi < 1 || yi < 1 || xi >= w - 1 || yi >= h - 1) return -1
                var s = 0; for (yy in yi - 1..yi + 1) for (xx in xi - 1..xi + 1) s += gray[yy * w + xx] and 255
                return s / 9 }
            var sum = 0f
            for (k in 0..3) {
                val ax = (q[k * 2] * w).toDouble(); val ay = (q[k * 2 + 1] * h).toDouble(); val n = (k + 1) % 4
                val bx = (q[n * 2] * w).toDouble(); val by = (q[n * 2 + 1] * h).toDouble(); val len = kotlin.math.hypot(bx - ax, by - ay)
                if (len < 8) return 0f
                var nx = -(by - ay) / len; var ny = (bx - ax) / len
                if (nx * (cx - (ax + bx) / 2) + ny * (cy - (ay + by) / 2) < 0) { nx = -nx; ny = -ny }
                var brighter = 0; var darker = 0; var all = 0
                for (j in 0 until 24) {
                    val t = .08 + .84 * j / 23; val x = ax + (bx - ax) * t; val y = ay + (by - ay) * t
                    val i = at(x + nx * d, y + ny * d); val o = at(x - nx * d, y - ny * d)
                    if (i < 0 || o < 0) continue
                    all++; if (i - o > 14) brighter++ else if (o - i > 14) darker++
                }
                // a side outside of the picture says nothing
                sum += if (all < 6) 0f else maxOf(brighter, darker).toFloat() / all
            }
            return sum / 4
        }
    }
}
