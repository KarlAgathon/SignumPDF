package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs
import kotlin.math.hypot

/**
 * 1.2.10 build 29 — the outer boundary of an ID card, passport page or business card (pure geometry, no OpenCV, unit tested).
 *
 * Owner's photos on a woven cloth (08.12.2026): the outline ran through the card because
 *  1. the printed header / blue EU box touched the card edge, so the contour lost the top-left corner and its
 *     4-point approximation drew a diagonal "top edge" through the card — [complete] extends the neighbouring
 *     sides over such a cut corner;
 *  2. a small, high-contrast printed box (photo, EU box) outscored the pale card itself — [outer] prefers the
 *     well-supported, larger outline that contains it.
 * Nothing here accepts an outline by itself: every proposal still passes the four-sided checks of OpenCvScanner.
 */
internal object CardBoundary {

    /** a scored, already validated outline: [q] normalized x0,y0..x3,y3; [area] share of the frame; [minSide] weakest side */
    class Candidate(val q: FloatArray, val score: Double, val area: Double, val aspect: Double, val minSide: Double)

    /**
     * A 5- or 6-gon whose shortest edge(s) cut a corner (at most 12 % of the perimeter each): extend the two
     * neighbouring sides to their intersection. Returns 0 or 1 quadrilaterals (points as [x, y]).
     */
    fun complete(points: List<DoubleArray>): List<List<DoubleArray>> {
        if (points.size !in 5..6) return emptyList()
        val perimeter = perimeter(points)
        var poly: List<DoubleArray> = points
        while (poly.size > 4) {
            val n = poly.size
            val i = (0 until n).minBy { edge(poly, it) }
            if (edge(poly, i) > perimeter * 0.12) return emptyList()
            poly = drop(poly, i) ?: return emptyList()
        }
        return listOf(poly)
    }

    /**
     * The chosen outline: the best one, unless a larger candidate contains it — a little larger (< 2×) only when it
     * scores at least 90 % as well, much larger (a card around its photo box) at 70 %; a very large outer outline
     * (> 2.8×) must also have card proportions, so a sheet of paper under the card never wins.
     */
    fun outer(candidates: List<Candidate>): Candidate? {
        if (candidates.isEmpty()) return null
        val sorted = candidates.sortedByDescending { it.score }
        var best = sorted[0]
        for (c in sorted.drop(1)) {
            val ratio = c.area / best.area
            if (ratio < 1.25 || c.score < best.score * (if (ratio < 2) 0.9 else 0.7)) continue
            if (c.minSide < 0.30) continue
            if (c.aspect !in 1.15..2.4 && ratio > 2.8) continue
            if (!contains(c.q, best.q)) continue
            best = c
        }
        return best
    }

    /** at least 92 % of [inner] lies inside [outer] (both convex quadrilaterals, normalized) */
    fun contains(outer: FloatArray, inner: FloatArray): Boolean {
        val a = List(4) { doubleArrayOf(outer[2*it].toDouble(), outer[2*it+1].toDouble()) }
        val b = List(4) { doubleArrayOf(inner[2*it].toDouble(), inner[2*it+1].toDouble()) }
        val innerArea = area(b)
        return innerArea > 0 && area(clip(b, a)) >= innerArea * 0.92
    }

    /** intersection over union of two convex quadrilaterals (normalized x0,y0..x3,y3) — tests and diagnostics */
    fun iou(a: FloatArray, b: FloatArray): Double {
        val pa = List(4) { doubleArrayOf(a[2*it].toDouble(), a[2*it+1].toDouble()) }
        val pb = List(4) { doubleArrayOf(b[2*it].toDouble(), b[2*it+1].toDouble()) }
        val inter = area(clip(pa, pb))
        val union = area(pa) + area(pb) - inter
        return if (union > 0) inter / union else 0.0
    }

    fun area(p: List<DoubleArray>): Double =
        abs(p.indices.sumOf { k -> val a = p[k]; val b = p[(k+1) % p.size]; a[0]*b[1] - b[0]*a[1] }) / 2

    /** Sutherland–Hodgman: [subject] clipped by the convex polygon [clipper] */
    private fun clip(subject: List<DoubleArray>, clipper: List<DoubleArray>): List<DoubleArray> {
        val orientation = clipper.indices.sumOf { k -> val a = clipper[k]; val b = clipper[(k+1) % clipper.size]; a[0]*b[1] - b[0]*a[1] }
        val sign = if (orientation >= 0) 1.0 else -1.0
        var out = subject
        for (k in clipper.indices) {
            if (out.isEmpty()) break
            val a = clipper[k]; val b = clipper[(k+1) % clipper.size]
            fun inside(p: DoubleArray) = sign * ((b[0]-a[0])*(p[1]-a[1]) - (b[1]-a[1])*(p[0]-a[0])) >= 0
            fun cross(p: DoubleArray, q: DoubleArray): DoubleArray {
                val d1x = q[0]-p[0]; val d1y = q[1]-p[1]; val d2x = b[0]-a[0]; val d2y = b[1]-a[1]
                val den = d1x*d2y - d1y*d2x
                if (abs(den) < 1e-12) return p
                val t = ((a[0]-p[0])*d2y - (a[1]-p[1])*d2x) / den
                return doubleArrayOf(p[0]+d1x*t, p[1]+d1y*t)
            }
            val input = out; val next = ArrayList<DoubleArray>()
            for (i in input.indices) {
                val cur = input[i]; val prev = input[(i + input.size - 1) % input.size]
                if (inside(cur)) { if (!inside(prev)) next.add(cross(prev, cur)); next.add(cur) }
                else if (inside(prev)) next.add(cross(prev, cur))
            }
            out = next
        }
        return out
    }

    private fun edge(p: List<DoubleArray>, i: Int): Double { val a = p[i]; val b = p[(i+1) % p.size]; return hypot(b[0]-a[0], b[1]-a[1]) }
    private fun perimeter(p: List<DoubleArray>) = p.indices.sumOf { edge(p, it) }

    /** remove edge i (p[i] → p[i+1]) by intersecting edge i−1 with edge i+1 */
    private fun drop(p: List<DoubleArray>, i: Int): List<DoubleArray>? {
        val n = p.size
        val a1 = p[(i - 1 + n) % n]; val a2 = p[i]; val b1 = p[(i + 1) % n]; val b2 = p[(i + 2) % n]
        val d1x = a2[0]-a1[0]; val d1y = a2[1]-a1[1]; val d2x = b2[0]-b1[0]; val d2y = b2[1]-b1[1]
        val den = d1x*(-d2y) - (-d2x)*d1y
        if (abs(den) < 1e-9) return null
        val t = ((b1[0]-a1[0])*(-d2y) - (-d2x)*(b1[1]-a1[1])) / den
        val x = doubleArrayOf(a1[0]+d1x*t, a1[1]+d1y*t)
        // the new corner must stay near the polygon (a near-parallel pair would shoot it far away)
        val span = perimeter(p)
        if (hypot(x[0]-a2[0], x[1]-a2[1]) > span * 0.25) return null
        val out = ArrayList<DoubleArray>()
        for (j in 0 until n) {
            if (j == i) out.add(x) else if (j != (i + 1) % n) out.add(p[j])
        }
        return out
    }
}
