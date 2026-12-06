package io.github.karlagathon.signumpdf.ui.workspace

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Pinch-to-zoom anchor math (pure, unit-tested without Android).
 *
 * Root cause of the 1.2.1 "zoom goes to the upper-left corner" bug: the viewer zooms by changing the page
 * layout width (LazyColumn + horizontalScroll) but never moved the scroll positions, so the scroll offsets
 * stayed fixed while the content grew around the top-left origin.
 *
 * Contract for a uniform scale model v = s*d + t: the document point under the finger midpoint at the start
 * of the pinch stays under the (possibly moving) midpoint. The anchor is captured in zoom-1 units, so pan is
 * contained in the centroid movement and never added twice.
 */
object ZoomAnchor {
    const val MIN = 0.5f
    const val MAX = 5f

    fun clampScale(s: Float, min: Float = MIN, max: Float = MAX): Float = s.coerceIn(min, max)

    /** t1 = c1 - s1 * (c0 - t0) / s0 */
    fun translation(s0: Float, t0: Float, c0: Float, c1: Float, s1: Float): Float = c1 - s1 * ((c0 - t0) / s0)

    /** Width of the scrolled column: pages are centred in a column at least as wide as the viewport. */
    fun columnWidth(viewport: Float, basePage: Float, z: Float, padding: Float): Float =
        maxOf(viewport, basePage * z + padding)

    /** Horizontal anchor: offset of the finger point from the column centre, in zoom-1 units. */
    fun horizontalAnchor(scroll: Float, cx: Float, colW: Float, z: Float): Float = (scroll + cx - colW / 2f) / z

    /** Horizontal scroll that puts anchor [u] under [cx] at zoom [z]; clamped only as far as the bounds require. */
    fun horizontalScroll(u: Float, cx: Float, colW: Float, viewport: Float, z: Float): Float =
        (colW / 2f + u * z - cx).coerceIn(0f, (colW - viewport).coerceAtLeast(0f))

    /** Vertical anchor: distance of the finger point below the page top, in zoom-1 units. */
    fun verticalAnchor(cy: Float, pageTop: Float, z: Float): Float = (cy - pageTop) / z

    /** Where the page top must be (viewport px) so the anchor sits under [cy] at zoom [z]. */
    fun pageTop(dy: Float, cy: Float, z: Float): Float = cy - dy * z

    /** Anchor for a tap at ([xPx], [yPx]) page pixels on a page [pagePx] wide at zoom [z] (page centred in the column). */
    fun tapAnchor(page: Int, xPx: Float, yPx: Float, pagePx: Float, z: Float): PinchAnchor =
        PinchAnchor(page, yPx / z, (xPx - pagePx / 2f) / z)

    /**
     * Same contract for a view scaled around its centre (graphicsLayer default origin): v = C + t + s*(d - C).
     * [c1] is the current midpoint, [pan] its movement since the previous event.
     */
    fun centeredTranslation(t: Float, s0: Float, s1: Float, c1: Float, pan: Float, center: Float): Float {
        val c0 = c1 - pan
        return c1 - center - (s1 / s0) * (c0 - center - t)
    }

    /** Keeps a centre-scaled view covering its box: |t| <= (s - 1) * size / 2. */
    fun clampCentered(t: Float, s: Float, size: Float): Float {
        val m = ((s - 1f) * size / 2f).coerceAtLeast(0f)
        return t.coerceIn(-m, m)
    }
}

/** Pinch anchor captured at gesture start or when the number of fingers changes. */
data class PinchAnchor(val page: Int, val dy: Float, val u: Float)

/**
 * Connects [ZoomAnchor] to the viewer's real scroll state (LazyColumn for pages, ScrollState for the wide
 * column). Layout numbers are refreshed on every composition of the document box.
 */
class ZoomGeo(
    private val list: androidx.compose.foundation.lazy.LazyListState,
    private val h: androidx.compose.foundation.ScrollState,
    private val scope: kotlinx.coroutines.CoroutineScope,
) {
    var viewportPx = 1f
    var basePagePx = 1f
    var paddingPx = 0f
    private var hGen = 0

    fun capture(c: androidx.compose.ui.geometry.Offset, z: Float): PinchAnchor? {
        val info = list.layoutInfo
        val items = info.visibleItemsInfo
        if (items.isEmpty() || z <= 0f) return null
        val pad = info.beforeContentPadding
        // the page under the midpoint; in a gap between pages the nearest page keeps a stable anchor
        val item = items.firstOrNull { c.y >= it.offset + pad && c.y < it.offset + pad + it.size }
            ?: items.minBy { minOf(kotlin.math.abs(c.y - (it.offset + pad)), kotlin.math.abs(c.y - (it.offset + pad + it.size))) }
        val dy = ZoomAnchor.verticalAnchor(c.y, (item.offset + pad).toFloat(), z)
        val col = ZoomAnchor.columnWidth(viewportPx, basePagePx, z, paddingPx)
        val u = ZoomAnchor.horizontalAnchor(h.value.toFloat(), c.x, col, z)
        return PinchAnchor(item.index, dy, u)
    }

    fun applyAnchor(a: PinchAnchor, c: androidx.compose.ui.geometry.Offset, z1: Float) {
        val pad = list.layoutInfo.beforeContentPadding
        val top = ZoomAnchor.pageTop(a.dy, c.y, z1)
        val offset = kotlin.math.round(pad - top).toInt()
        scope.launch {
            try { list.scrollToItem(a.page, offset) }
            catch (e: IllegalArgumentException) { list.scrollToItem(a.page, offset.coerceAtLeast(0)) }
        }
        val col = ZoomAnchor.columnWidth(viewportPx, basePagePx, z1, paddingPx)
        val target = kotlin.math.round(ZoomAnchor.horizontalScroll(a.u, c.x, col, viewportPx, z1)).toInt()
        val gen = ++hGen
        scope.launch {
            // the wider column is measured in the next frame; wait (briefly) until the scroll range allows the target
            if (target > h.maxValue) kotlinx.coroutines.withTimeoutOrNull(250) {
                androidx.compose.runtime.snapshotFlow { h.maxValue }.first { it >= target }
            }
            if (gen == hGen) h.scrollTo(target)
        }
    }

    /** Double tap: zoom to [z1] keeping the tapped page point ([xPx], [yPx] in page pixels at [z0]) in place. */
    fun doubleTap(page: Int, xPx: Float, yPx: Float, pagePx: Float, z0: Float, z1: Float) {
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == page } ?: return
        if (z0 <= 0f) return
        val cy = item.offset + info.beforeContentPadding + yPx
        val col = ZoomAnchor.columnWidth(viewportPx, basePagePx, z0, paddingPx)
        val cx = col / 2f - pagePx / 2f - h.value + xPx
        applyAnchor(ZoomAnchor.tapAnchor(page, xPx, yPx, pagePx, z0), androidx.compose.ui.geometry.Offset(cx, cy), z1)
    }
}
