package io.github.karlagathon.signumpdf.ui.workspace

import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageGeom
import io.github.karlagathon.signumpdf.pdf.RectF2
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Smart boundary protection (1.2.3 item 21). Objects live in display space of their page (CropBox with /Rotate
 * applied, points). Moving, resizing and rotating keep every transformed corner (plus half the stroke) on the
 * visible page; a resize stops at the largest size that fits, a rotation that cannot fit is refused. Nothing changes
 * font or size on its own. Leaving the page on purpose is not offered (not approved by the owner).
 */
object PageBounds {
    const val PT_PER_MM = 72f / 25.4f
    /** D-pad steps in millimetres (technical default, adjustable) */
    // 1.4.5 item 15 (owner): 0.5 / 1 / 5 mm
    val STEPS_MM = listOf(0.5f, 1f, 5f)
    const val ROTATE_STEP = 1f

    fun mmToPt(mm: Float) = mm * PT_PER_MM

    /** half width / height of the axis-aligned box around the rotated object, stroke included */
    fun halfExtents(o: Overlay): Pair<Float, Float> {
        val r = Math.toRadians(o.rotation.toDouble())
        val c = abs(cos(r)).toFloat(); val s = abs(sin(r)).toFloat()
        val pad = when (o.kind) {
            OverlayKind.TEXT, OverlayKind.IMAGE, OverlayKind.SIGNATURE, OverlayKind.WHITEOUT, OverlayKind.REDACT -> 0f
            else -> o.strokeWidth / 2f
        }
        val w = o.w + 2 * pad; val h = o.h + 2 * pad
        return (w * c + h * s) / 2f to (w * s + h * c) / 2f
    }

    fun fits(o: Overlay, g: PageGeom): Boolean {
        val (hx, hy) = halfExtents(o)
        return hx * 2 <= g.width + 0.01f && hy * 2 <= g.height + 0.01f
    }

    fun inside(o: Overlay, g: PageGeom): Boolean {
        val (hx, hy) = halfExtents(o)
        return o.cx - hx >= -0.01f && o.cy - hy >= -0.01f && o.cx + hx <= g.width + 0.01f && o.cy + hy <= g.height + 0.01f
    }

    /**
     * The object moved back inside the page. When the new size / rotation cannot fit but [before] did, the size and
     * rotation of [before] are kept (the change is refused, not squeezed).
     */
    fun keepInside(o: Overlay, before: Overlay?, g: PageGeom): Overlay {
        var t = o
        if (!fits(t, g) && before != null && fits(before, g)) {
            val resized = o.w != before.w || o.h != before.h
            t = if (resized) {
                // a resize stops at the largest size that still fits the page (aspect kept)
                val (hx, hy) = halfExtents(o)
                val f = minOf(1f, g.width / (hx * 2), g.height / (hy * 2))
                o.copy(w = o.w * f, h = o.h * f, fontSize = if (o.kind == OverlayKind.TEXT) o.fontSize * f else o.fontSize)
                    .let { if (fits(it, g)) it else o.copy(w = before.w, h = before.h, rotation = before.rotation, fontSize = before.fontSize) }
            } else {
                // a rotation that cannot fit is refused: the previous geometry stays, nothing is shrunk
                o.copy(w = before.w, h = before.h, rotation = before.rotation, fontSize = before.fontSize, points = before.points)
            }
        }
        val (hx, hy) = halfExtents(t)
        val cx = if (hx * 2 > g.width) g.width / 2 else t.cx.coerceIn(hx, g.width - hx)
        val cy = if (hy * 2 > g.height) g.height / 2 else t.cy.coerceIn(hy, g.height - hy)
        return if (cx == t.cx && cy == t.cy) t else t.copy(cx = cx, cy = cy)
    }

    /** one D-pad step; the result is kept inside the page */
    fun nudge(o: Overlay, dxMm: Float, dyMm: Float, g: PageGeom): Overlay =
        keepInside(o.copy(cx = o.cx + mmToPt(dxMm), cy = o.cy + mmToPt(dyMm)), o, g)

    fun rotate(o: Overlay, deg: Float, g: PageGeom): Overlay =
        keepInside(o.copy(rotation = ((o.rotation + deg) % 360f + 360f) % 360f), o, g)

    /** a rectangle (form widget) moved by a D-pad step and kept on the page, size unchanged */
    fun nudge(r: RectF2, dxMm: Float, dyMm: Float, g: PageGeom): RectF2 {
        val dx = mmToPt(dxMm); val dy = mmToPt(dyMm)
        val l = (r.left + dx).coerceIn(0f, (g.width - r.width).coerceAtLeast(0f))
        val t = (r.top + dy).coerceIn(0f, (g.height - r.height).coerceAtLeast(0f))
        return RectF2(l, t, l + r.width, t + r.height)
    }

    /** a copy for another page: kept at the same place if it fits there, else null (the user chooses) */
    fun placeOnPage(o: Overlay, page: Int, g: PageGeom): Overlay? {
        val c = o.copy(page = page)
        if (!fits(c, g)) return null
        return keepInside(c, null, g)
    }

    /** scaled down (aspect kept) so it fits on [g]; text shrinks its font with it */
    fun shrinkToFit(o: Overlay, g: PageGeom): Overlay {
        val (hx, hy) = halfExtents(o)
        val k = minOf(1f, g.width / (hx * 2), g.height / (hy * 2)) * 0.98f
        if (k >= 0.98f && fits(o, g)) return keepInside(o, null, g)
        val s = o.copy(w = o.w * k, h = o.h * k, fontSize = if (o.kind == OverlayKind.TEXT) o.fontSize * k else o.fontSize)
        return keepInside(s, null, g)
    }
}
