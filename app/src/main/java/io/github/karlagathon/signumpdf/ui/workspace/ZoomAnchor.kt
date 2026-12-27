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

/** Pure helpers for editing text in place (1.2.2). */
object TextEditMath {
    /** readable glyph height on screen, in dp */
    const val TARGET_DP = 24f
    const val MIN_DP = 20f

    /**
     * Zoom for comfortable editing: unchanged when the text is already readable (>= [MIN_DP]), otherwise just enough
     * for [TARGET_DP], never below the current zoom and never above [max].
     */
    fun editZoom(glyphDp: Float, z0: Float, max: Float = 4f): Float =
        if (glyphDp <= 0f || glyphDp >= MIN_DP) z0 else (z0 * TARGET_DP / glyphDp).coerceIn(z0, maxOf(z0, max))

    /** Character index under a tap inside a text box (top-left [left],[top] in points, line height 1.25 em). */
    fun caretAt(text: String, fontSize: Float, left: Float, top: Float, width: Float, x: Float, y: Float): Int {
        if (text.isEmpty()) return 0
        val lines = text.split('\n')
        val line = ((y - top) / (fontSize * 1.25f).coerceAtLeast(0.1f)).toInt().coerceIn(0, lines.lastIndex)
        val before = lines.take(line).sumOf { it.length + 1 }
        val chars = lines[line].length
        val usable = (width - 4f).coerceAtLeast(1f)
        val longest = lines.maxOf { it.length }.coerceAtLeast(1)
        // proportional within the longest line keeps short lines proportional too
        val col = (((x - left - 2f) / usable) * longest).let { kotlin.math.round(it).toInt() }.coerceIn(0, chars)
        return (before + col).coerceIn(0, text.length)
    }
}

/** Pure geometry for symbols and shapes (1.2.2): flip, rotation, stroke presets. */
object ShapeMath {
    const val STROKE_MIN = 0.5f
    const val STROKE_MAX = 12f
    val STROKE_PRESETS = floatArrayOf(1f, 2f, 4f)   // thin / normal / thick

    fun norm(deg: Float): Float = ((deg % 360f) + 360f) % 360f

    /**
     * New rotation after mirroring an object turned by [rotation] degrees. [apexUp] = the object points "up" when
     * not rotated (triangle); line-like and symmetric objects point along the box (0°).
     * Mirroring a direction φ: horizontally → 180° − φ, vertically → −φ.
     */
    fun flipRotation(rotation: Float, horizontal: Boolean, apexUp: Boolean = false, symmetric: Boolean = false): Float {
        if (symmetric) return norm(-rotation)
        val phi = if (apexUp) rotation - 90f else rotation
        val mirrored = if (horizontal) 180f - phi else -phi
        return norm(if (apexUp) mirrored + 90f else mirrored)
    }

    /** Mirrors freehand points (x0,y0,x1,y1,…) inside their own bounding box. */
    fun mirrorPoints(points: List<Float>, horizontal: Boolean): List<Float> {
        if (points.size < 4) return points
        val xs = points.filterIndexed { i, _ -> i % 2 == 0 }; val ys = points.filterIndexed { i, _ -> i % 2 == 1 }
        val sx = xs.min() + xs.max(); val sy = ys.min() + ys.max()
        return points.mapIndexed { i, v -> if (horizontal && i % 2 == 0) sx - v else if (!horizontal && i % 2 == 1) sy - v else v }
    }

    fun clampStroke(w: Float): Float = w.coerceIn(STROKE_MIN, STROKE_MAX)

    /** "Bold" for a drawn mark = a thicker line, never a font weight */
    fun bolder(w: Float, bold: Boolean): Float = clampStroke(if (bold) w * 1.75f else w / 1.75f)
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
    /** width of a page at zoom 1, in pixels (pages may differ in size) */
    var pageBaseOf: (Int) -> Float = { basePagePx }
    var paddingPx = 0f
    /** 1.5.7: the shown part of a page (left, top, right, bottom as shares) and its height for a width of 1 */
    var frameOf: (Int) -> FloatArray = { io.github.karlagathon.signumpdf.ui.read.Trim157.WHOLE }
    var ratioOf: (Int) -> Float = { 1f }
    private fun middle(page: Int) = frameOf(page).let { (it[0] + it[2]) / 2f }
    private fun cutTop(page: Int, pagePx: Float) = frameOf(page)[1] * pagePx * ratioOf(page)
    private var hGen = 0
    private var vGen = 0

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
        val turn = ++vGen
        scope.launch {
            try { list.scrollToItem(a.page, offset) }
            catch (e: IllegalArgumentException) { list.scrollToItem(a.page, offset.coerceAtLeast(0)) }
            // 1.6.0 (owner's video 23.12.2026): this places it with the old size of the page above; when that page has grown it has pushed
            // the touched word down, away from the finger. So the place is looked at once more as soon as the new sizes are there
            repeat(2) {
                androidx.compose.runtime.withFrameNanos { }
                if (turn != vGen) return@launch
                val now = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == a.page }?.offset ?: return@repeat
                val off = (now + offset).toFloat()
                if (kotlin.math.abs(off) > 1f) list.dispatchRawDelta(off)
            }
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
        val cut = cutTop(page, pagePx); val mid = middle(page)
        val cy = item.offset + info.beforeContentPadding + yPx - cut
        val col = ZoomAnchor.columnWidth(viewportPx, basePagePx, z0, paddingPx)
        val cx = col / 2f - pagePx * mid - h.value + xPx
        applyAnchor(ZoomAnchor.tapAnchor(page, xPx - pagePx * (mid - .5f), yPx - cut, pagePx, z0), androidx.compose.ui.geometry.Offset(cx, cy), z1)
    }

    /**
     * Zoom to [z1] keeping the page point ([xPt], [yPt] in points on a page [pageWidthPt] wide) where it is on screen
     * (used for the automatic edit zoom). Returns false when the page is not visible.
     */
    fun focus(page: Int, xPt: Float, yPt: Float, pageWidthPt: Float, z0: Float, z1: Float): Boolean {
        if (list.layoutInfo.visibleItemsInfo.none { it.index == page } || pageWidthPt <= 0f) return false
        val pagePx = pageBaseOf(page) * z0
        val k = pagePx / pageWidthPt
        doubleTap(page, xPt * k, yPt * k, pagePx, z0, z1)
        return true
    }

    /**
     * Scrolls (without zooming) so the page point [yPt] is about a third from the top of the viewport and [xPt] is
     * visible in a zoomed column – used to bring the next form field into view (Smart Fill, Next on the keyboard).
     */
    suspend fun reveal(page: Int, xPt: Float, yPt: Float, pageWidthPt: Float, z: Float, share: Float = 1 / 3f) {
        if (pageWidthPt <= 0f) return
        val k = pageBaseOf(page) * z / pageWidthPt
        val viewH = list.layoutInfo.viewportSize.height.takeIf { it > 0 } ?: 1200
        val offset = (yPt * k - cutTop(page, pageBaseOf(page) * z) - viewH * share).toInt().coerceAtLeast(0)
        runCatching { list.animateScrollToItem(page, offset) }
        if (z > 1.01f) {
            val col = ZoomAnchor.columnWidth(viewportPx, basePagePx, z, paddingPx)
            val pageLeft = col / 2f - pageBaseOf(page) * z * middle(page)
            val target = (pageLeft + xPt * k - viewportPx / 4f).toInt().coerceIn(0, h.maxValue)
            runCatching { h.animateScrollTo(target) }
        }
    }

    /** 1.4.2: like [reveal], but the point lands in the horizontal middle (the text being edited stays in focus) */
    suspend fun center(page: Int, xPt: Float, yPt: Float, pageWidthPt: Float, z: Float) {
        if (pageWidthPt <= 0f) return
        val k = pageBaseOf(page) * z / pageWidthPt
        val viewH = list.layoutInfo.viewportSize.height.takeIf { it > 0 } ?: 1200
        val offset = (yPt * k - cutTop(page, pageBaseOf(page) * z) - viewH / 3f).toInt().coerceAtLeast(0)
        runCatching { list.animateScrollToItem(page, offset) }
        if (z > 1.01f) {
            val col = ZoomAnchor.columnWidth(viewportPx, basePagePx, z, paddingPx)
            val pageLeft = col / 2f - pageBaseOf(page) * z * middle(page)
            val target = (pageLeft + xPt * k - viewportPx / 2f).toInt().coerceIn(0, h.maxValue)
            runCatching { h.animateScrollTo(target) }
        }
    }

    /** glyph height of [fontPt] on [page] at zoom [z], in pixels */
    fun glyphPx(page: Int, fontPt: Float, pageWidthPt: Float, z: Float): Float =
        if (pageWidthPt <= 0f) 0f else fontPt * pageBaseOf(page) * z / pageWidthPt
}
