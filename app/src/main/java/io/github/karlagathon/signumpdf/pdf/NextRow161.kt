package io.github.karlagathon.signumpdf.pdf

import kotlin.math.abs

/**
 * 1.6.1 (owner 24.12.2026: "when I duplicate, put it right in line, not somewhere"): a copy stands in the same column, one row below. The
 * rows are those of a table on the page, else those of the things already there: what stands in another column below tells where the next row is.
 */
internal object NextRow161 {
    /** Pure (tested): the middle of the copy of [o]; [all] = everything on the same page, [rows] = the middles of the table rows at this place */
    fun of(o: Overlay, all: List<Overlay>, pageH: Float, rows: List<Float> = emptyList()): Float {
        val h = o.h.coerceAtLeast(1f)
        val rest = all.filter { it.id != o.id && it.h < h * 2.5f && it.h > h * .4f }
        fun taken(y: Float) = rest.any { abs(it.cy - y) < h * .6f && it.cx - it.w / 2 < o.cx + o.w / 2 && it.cx + it.w / 2 > o.cx - o.w / 2 }
        val here = rows.filter { abs(it - o.cy) < h * .9f }.minByOrNull { abs(it - o.cy) }
        if (here != null) {
            val below = rows.filter { it > here + h * .5f }.sorted(); val off = o.cy - here
            // level with what already stands in that row, else as high in its row as the first one is in its own
            below.map { m -> rest.filter { abs(it.cy - m) < h * .6f }.minByOrNull { abs(it.cy - m - off) }?.cy ?: (m + off) }.firstOrNull { !taken(it) }?.let { return it }
        }
        fun steps(l: List<Overlay>) = l.map { abs(it.cy - o.cy) }.filter { it > h * .7f && it < h * 4f }
        val column = rest.filter { abs((it.cx - it.w / 2) - (o.cx - o.w / 2)) < h * 1.5f || abs(it.cx - o.cx) < h }
        val step = steps(column).minOrNull() ?: steps(rest).minOrNull() ?: (h * 1.15f)
        var y = o.cy
        repeat(80) {
            val next = rest.map { it.cy }.filter { it > y + h * .7f && it < y + step * 1.5f }.minOrNull() ?: (y + step)
            if (next + h / 2 > pageH) return if (o.cy + h * 1.5f <= pageH) o.cy + h else o.cy - h
            if (!taken(next)) return next
            y = next
        }
        return y
    }
}
