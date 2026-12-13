package io.github.karlagathon.signumpdf.ui.workspace

import kotlin.math.abs

/**
 * 1.3.7 beta (Master 26 items 07 / 09, floating interface): where the floating edit menu sits. Pure geometry in
 * pixels of the free document area (the space between the top bar and the keyboard / navigation bar), unit tested.
 *
 * - [auto]: next to the selected thing — above it, else below it, else beside it, never over it when avoidable.
 * - [clamp]: always fully inside the free area, [margin] from every edge.
 * - [dock]: a menu dropped near an edge snaps to that edge.
 * - [encode] / [decode]: the user's own position, stored as fractions so it survives rotation and resizing.
 */
internal object PalettePlacement {
    data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width get() = right - left
        val height get() = bottom - top
    }

    data class Pos(val x: Float, val y: Float)

    enum class Edge { LEFT, RIGHT, TOP, BOTTOM }

    fun clamp(pos: Pos, w: Float, h: Float, areaW: Float, areaH: Float, margin: Float): Pos {
        val maxX = (areaW - w - margin).coerceAtLeast(margin)
        val maxY = (areaH - h - margin).coerceAtLeast(margin)
        return Pos(pos.x.coerceIn(margin, maxX), pos.y.coerceIn(margin, maxY))
    }

    /** above the target, else below, else at the side with more room; centred on it where possible */
    fun auto(target: Box?, w: Float, h: Float, areaW: Float, areaH: Float, margin: Float, gap: Float): Pos {
        if (target == null) return clamp(Pos((areaW - w) / 2, areaH - h - margin), w, h, areaW, areaH, margin)
        val cx = (target.left + target.right) / 2 - w / 2
        val above = target.top - gap - h
        val below = target.bottom + gap
        val pos = when {
            above >= margin -> Pos(cx, above)
            below + h <= areaH - margin -> Pos(cx, below)
            else -> {
                // no room above or below (a large object, or the keyboard is open): beside it
                val leftRoom = target.left; val rightRoom = areaW - target.right
                val x = if (rightRoom >= leftRoom) target.right + gap else target.left - gap - w
                Pos(x, (target.top + target.bottom) / 2 - h / 2)
            }
        }
        return clamp(pos, w, h, areaW, areaH, margin)
    }

    /** the edge the menu was dropped against (within [snap] pixels), or null */
    fun nearEdge(pos: Pos, w: Float, h: Float, areaW: Float, areaH: Float, margin: Float, snap: Float): Edge? {
        val d = listOf(
            Edge.LEFT to abs(pos.x - margin), Edge.RIGHT to abs(areaW - margin - (pos.x + w)),
            Edge.TOP to abs(pos.y - margin), Edge.BOTTOM to abs(areaH - margin - (pos.y + h)),
        ).filter { it.second <= snap }
        return d.minByOrNull { it.second }?.first
    }

    fun dock(pos: Pos, w: Float, h: Float, areaW: Float, areaH: Float, margin: Float, snap: Float): Pos {
        val p = clamp(pos, w, h, areaW, areaH, margin)
        return when (nearEdge(p, w, h, areaW, areaH, margin, snap)) {
            Edge.LEFT -> p.copy(x = margin)
            Edge.RIGHT -> p.copy(x = areaW - w - margin)
            Edge.TOP -> p.copy(y = margin)
            Edge.BOTTOM -> p.copy(y = areaH - h - margin)
            null -> p
        }.let { clamp(it, w, h, areaW, areaH, margin) }
    }

    /** the menu placed against [edge] (accessibility actions, no dragging needed), keeping the other coordinate */
    fun toEdge(edge: Edge, pos: Pos, w: Float, h: Float, areaW: Float, areaH: Float, margin: Float): Pos = clamp(when (edge) {
        Edge.LEFT -> pos.copy(x = margin)
        Edge.RIGHT -> pos.copy(x = areaW - w - margin)
        Edge.TOP -> pos.copy(y = margin)
        Edge.BOTTOM -> pos.copy(y = areaH - h - margin)
    }, w, h, areaW, areaH, margin)

    /** stored as the fraction of the free room (0 = left / top, 1 = right / bottom) */
    fun encode(pos: Pos, w: Float, h: Float, areaW: Float, areaH: Float): String {
        val fx = if (areaW - w > 0) pos.x / (areaW - w) else 0f
        val fy = if (areaH - h > 0) pos.y / (areaH - h) else 0f
        return "%.4f,%.4f".format(java.util.Locale.ROOT, fx.coerceIn(0f, 1f), fy.coerceIn(0f, 1f))
    }

    fun decode(value: String, w: Float, h: Float, areaW: Float, areaH: Float, margin: Float): Pos? {
        val parts = value.split(',')
        if (parts.size != 2) return null
        val fx = parts[0].toFloatOrNull() ?: return null
        val fy = parts[1].toFloatOrNull() ?: return null
        if (!fx.isFinite() || !fy.isFinite()) return null
        return clamp(Pos(fx.coerceIn(0f, 1f) * (areaW - w).coerceAtLeast(0f), fy.coerceIn(0f, 1f) * (areaH - h).coerceAtLeast(0f)),
            w, h, areaW, areaH, margin)
    }
}
