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
        val vx = mutableListOf(pageW / 2); val vy = mutableListOf(pageH / 2)
        others.filter { it.id != o.id && it.page == o.page }.forEach { b ->
            vx += listOf(b.cx - b.w / 2, b.cx, b.cx + b.w / 2)
            vy += listOf(b.cy - b.h / 2, b.cy, b.cy + b.h / 2)
        }
        fun best(edges: List<Float>, lines: List<Float>): Pair<Float, Float>? {
            var pick: Pair<Float, Float>? = null
            for (e in edges) for (l in lines) {
                val d = l - e
                if (abs(d) <= threshold && (pick == null || abs(d) < abs(pick.first))) pick = d to l
            }
            return pick
        }
        val bx = best(listOf(o.cx - hw, o.cx, o.cx + hw), vx)
        // 1.6.1: also into the middle of a table row
        val by = listOfNotNull(best(listOf(o.cy - hh, o.cy, o.cy + hh), vy), best(listOf(o.cy), rows)).minByOrNull { abs(it.first) }
        // drawn marks keep their points relative to their own box (Overlay.inkPoints): moving cx / cy is enough
        val moved = if (pull) o.copy(cx = o.cx + (bx?.first ?: 0f), cy = o.cy + (by?.first ?: 0f)) else o
        return Result(moved, listOfNotNull(bx?.second), listOfNotNull(by?.second))
    }
}
