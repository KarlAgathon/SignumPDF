package io.github.karlagathon.signumpdf.ui.workspace

import io.github.karlagathon.signumpdf.pdf.Overlay
import kotlin.math.abs

/**
 * 1.4.4 Smart Alignment / Smart Snap (owner's package 17.12.2026). While an object is dragged, its edges and centre
 * are compared with the other objects on the same page and with the page centre. Within [threshold] points it is
 * pulled lightly onto the line (never locked: the finger position is kept separately, so dragging on releases it),
 * and the matching lines are returned as guides. Guides are never saved or printed. The joystick does not use it.
 * Pure arithmetic (page points), tested on the JVM.
 */
object Snap144 {
    data class Result(val overlay: Overlay, val xs: List<Float>, val ys: List<Float>) {
        val aligned get() = xs.isNotEmpty() || ys.isNotEmpty()
    }

    /** [rows] = middles of the table rows at that place; [o] = where the finger has it; [others] = the other objects on that page; returns the snapped position */
    fun snap(o: Overlay, others: List<Overlay>, pageW: Float, pageH: Float, threshold: Float, pull: Boolean, rows: List<Float> = emptyList()): Result {
        val hw = o.w / 2; val hh = o.h / 2
        // 1.6.2 (owner 24.12.2026: "previše linija"): only what belongs together: beginning with beginning, middle with middle, end with end
        val vx = listOf(ArrayList<Float>(), arrayListOf(pageW / 2), ArrayList()); val vy = listOf(ArrayList<Float>(), arrayListOf(pageH / 2), ArrayList())
        others.filter { it.id != o.id && it.page == o.page }.forEach { b ->
            vx[0] += b.cx - b.w / 2; vx[1] += b.cx; vx[2] += b.cx + b.w / 2
            vy[0] += b.cy - b.h / 2; vy[1] += b.cy; vy[2] += b.cy + b.h / 2
        }
        fun best(edges: List<Float>, lines: List<List<Float>>, reach: Float = threshold): Pair<Float, Float>? {
            var pick: Pair<Float, Float>? = null
            for ((i, e) in edges.withIndex()) for (l in lines[i]) {
                val d = l - e
                if (abs(d) <= reach && (pick == null || abs(d) < abs(pick.first))) pick = d to l
            }
            return pick
        }
        val bx = best(listOf(o.cx - hw, o.cx, o.cx + hw), vx)
        // 1.6.1: also into the middle of a table row
        // 1.6.2: over a table only its rows count, and they catch from further away: first level with what is already written in the row
        // (the date beside it), else its middle
        val row = rows.minByOrNull { abs(it - o.cy) }?.takeIf { abs(it - o.cy) <= threshold * 1.8f }
        val beside = if (row == null) null else others.filter { it.id != o.id && it.page == o.page && abs(it.h - o.h) < 1f && abs(it.cy - row) <= o.h * .45f }.minByOrNull { abs(it.cx - o.cx) }
        val by = if (row != null) (beside?.cy ?: row).let { (it - o.cy) to it } else best(listOf(o.cy - hh, o.cy, o.cy + hh), vy)
        // drawn marks keep their points relative to their own box (Overlay.inkPoints): moving cx / cy is enough
        val moved = if (pull) o.copy(cx = o.cx + (bx?.first ?: 0f), cy = o.cy + (by?.first ?: 0f)) else o
        return Result(moved, listOfNotNull(bx?.second), listOfNotNull(by?.second))
    }
}
