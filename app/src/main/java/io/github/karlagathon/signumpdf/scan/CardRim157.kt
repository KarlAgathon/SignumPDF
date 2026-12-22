package io.github.karlagathon.signumpdf.scan

import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 1.5.7 (owner 22.12.2026, health card): a thin strip of the table that stays around a card is cut off, whatever colour the
 * card has. Pure (tested). Only a narrow, straight strip goes (at most 3 % of a side), in the colour that also shows at the
 * round corners of the card — a printed frame stays. Nothing is ever painted on a card.
 */
object CardRim157 {
    /** left, top, right, bottom to cut, in pixels of [px] */
    fun of(px: IntArray, w: Int, h: Int): IntArray {
        if (w < 100 || h < 60) return IntArray(4)
        return IntArray(4) { k -> side(px, w, h, k) }
    }

    private fun far(a: Int, b: Int): Double {
        val r = (a shr 16 and 255) - (b shr 16 and 255); val g = (a shr 8 and 255) - (b shr 8 and 255); val c = (a and 255) - (b and 255)
        return sqrt((r * r + g * g + c * c).toDouble())
    }
    private fun median(v: List<Int>): Int {
        fun m(s: Int) = v.map { it shr s and 255 }.sorted()[v.size / 2]
        return (m(16) shl 16) or (m(8) shl 8) or m(0)
    }

    private fun side(px: IntArray, w: Int, h: Int, k: Int): Int {
        val flat = k == 1 || k == 3
        val depth = if (flat) h else w; val length = if (flat) w else h
        fun at(a: Int, d: Int) = when (k) { 0 -> px[a * w + d]; 1 -> px[d * w + a]; 2 -> px[a * w + w - 1 - d]; else -> px[(h - 1 - d) * w + a] }
        val limit = (depth * .03).roundToInt().coerceAtLeast(3)
        val lines = (length / 12 until length - length / 12).toList()
        val ref = median(lines.flatMap { listOf(at(it, 0), at(it, 1)) })
        val middle = median(lines.map { at(it, limit + 4) })
        // the round corners of a card show the table: a frame that is printed on the card has another colour there
        fun corner(from: Int) = median((0 until 3).flatMap { a -> (0 until 3).map { d -> at(from + a, d) } })
        if (listOf(corner(0), corner(length - 3)).any { far(it, ref) > 75.0 && far(it, ref) >= far(it, middle) * .8 }) return 0
        val runs = ArrayList<Int>()
        for (a in lines) {
            val inner = median((limit + 2..limit + 6).map { at(a, it) })
            if (far(ref, inner) < 60.0) continue
            var d = 0
            while (d < limit && far(at(a, d), ref) < far(at(a, d), inner)) d++
            if (d in 1 until limit) runs += d
        }
        if (runs.size < lines.size * .6) return 0
        runs.sort()
        val low = runs[(runs.size * .15).toInt()]; val high = runs[(runs.size * .85).toInt().coerceAtMost(runs.size - 1)]
        // the edge of a card is straight
        return if (high - low > (depth * .014).coerceAtLeast(2.0)) 0 else high + 1
    }
}
