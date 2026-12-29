package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.positionInRoot

import androidx.compose.foundation.magnifier
import androidx.compose.ui.geometry.isSpecified

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.ImageObj
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageGeom
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import io.github.karlagathon.signumpdf.pdf.PageScan
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class PageCallbacks(
    val onTap: (page: Int, x: Float, y: Float) -> Unit,
    /** page index, tap position in page pixels, current page width in pixels */
    val onDoubleTap: (Int, Float, Float, Float) -> Unit,
    val onInk: (page: Int, pts: List<Float>) -> Unit,
    val onSelect: (String) -> Unit,
    val onLive: (Overlay) -> Unit,
    val onCommit: (Overlay) -> Unit,
    /** a movement that was cut off: the object is where it was before */
    val onLiveDropped: () -> Unit,
    val onNativeLive: (RectF2) -> Unit,
    val onSelStart: (page: Int, x: Float, y: Float) -> Unit = { _, _, _ -> },
    val onSelMove: (page: Int, x: Float, y: Float) -> Unit = { _, _, _ -> },
    val onSelHandle: (page: Int, start: Boolean, x: Float, y: Float) -> Unit = { _, _, _, _ -> },
    val onInlineText: (String) -> Unit = {},
    val onInlineDone: () -> Unit = {},
    val onNewText: (String) -> Unit = {},
    val onNewTextDone: () -> Unit = {},
    val onNativeText: (String) -> Unit = {},
    val onNativeDone: () -> Unit = {},
    val onObjectGesture: (Boolean) -> Unit = {},
    val onSelEnd: () -> Unit = {},
    /** 1.2.3: a plain tap on an added text object (page coordinates of the tap) – edits it unless "Select object" */
    val onOverlayTap: (id: String, x: Float, y: Float) -> Unit = { _, _, _ -> },
    /** 1.4.2: the small ⋯ next to a selected object opens its menu */
    val onObjectMenu: () -> Unit = {},
    /** 1.6.1: while the one bar is there its groups have everything, so no second menu on the frame */
    val menuDots: Boolean = true,
    /** 1.8.5: a copy that has just been made shines for a moment, so that it is found */
    val glow: String? = null,
    /** 1.2.3 Fill Form: text typed into a real form field, and the keyboard's Next / Done */
    val onFieldText: (String) -> Unit = {},
    val onFieldAlign: (Int) -> Unit = {},
    val onFieldNext: () -> Unit = {},
    /** 1.2.3 Fill Form: the value(s) picked in a dropdown / list field; null = closed without a choice */
    val onChoice: (io.github.karlagathon.signumpdf.pdf.FormWidget, List<String>?) -> Unit = { _, _ -> },
    /** 1.2.3 Edit Form: a field widget picked, moved live, and released at its new rectangle */
    val onFormSelect: (io.github.karlagathon.signumpdf.pdf.FormWidget) -> Unit = {},
    val onFormLive: (RectF2) -> Unit = {},
    val onFormCommit: (RectF2) -> Unit = {},
)

/** One page: rendered bitmap (derived data) + editable layers positioned in page points × scale. */
@Composable
fun PageView(
    index: Int,
    geom: PageGeom,
    renderer: PageRenderer?,
    widthDp: Dp,
    overlays: List<Overlay>,
    selectedId: String?,
    scan: PageScan?,
    showRuns: Boolean,
    inkMode: Boolean,
    inkColor: Int,
    inkWidth: Float,
    nativeSel: Pair<ImageObj, RectF2>?,
    cb: PageCallbacks,
    textSel: TextSel? = null,
    mark: RectF2? = null,
    /** 1.5.3: clean reading — added objects cannot be moved by accident, touches go to the page */
    locked: Boolean = false,
    /** 1.5.3: the note picked in My notes, circled in gold */
    ring: RectF2? = null,
    /** 1.5.9: what can be touched (a thin gold line, on the screen only) and what was touched */
    lines159: List<RectF2> = emptyList(),
    touched159: List<RectF2> = emptyList(),
    searchHighlights: List<Pair<RectF2, Boolean>> = emptyList(),
    inline: InlineEdit? = null,
    newText: NewTextDraft? = null,
    nativeEdit: NativeTextEdit? = null,
    smartMenuAt: androidx.compose.ui.geometry.Offset? = null,
    smartMenu: (@Composable () -> Unit)? = null,
    placingNewText: Boolean = false,
    selectEnabled: Boolean = true,
    dragSelect: Boolean = false,
    /** 1.5.4: a marking tool is on — a finger drawn along a line marks it, up and down still scrolls */
    markDrag: Boolean = false,
    selMenu: (@Composable () -> Unit)? = null,
    fieldEdit: FieldEdit? = null,
    /** Edit Form: every widget of this page outlined; the selected one can be moved and resized */
    formOutlines: List<io.github.karlagathon.signumpdf.pdf.FormWidget>? = null,
    formSel: io.github.karlagathon.signumpdf.pdf.FormWidget? = null,
    formLive: RectF2? = null,
    choicePick: io.github.karlagathon.signumpdf.pdf.FormWidget? = null,
    /** the field Smart Fill is asking about: gold frame */
    focusField: RectF2? = null,
    /** 1.5.6: the last pictures of the pages, kept over a change of the document */
    lastBitmaps: MutableMap<Int, Bitmap>? = null,
    /** 1.5.7: the columns of the page that are shown (left and right share), when its white edges are left out */
    columns: Pair<Float, Float>? = null,
    /** 1.3.7 beta: where this page is on screen (root pixels) and its pixels per point — for the floating menu */
    onPlaced: ((Int, androidx.compose.ui.geometry.Offset, Float) -> Unit)? = null,
) {
    val c = LocalSignum.current
    val density = LocalDensity.current
    val pxW = with(density) { widthDp.toPx() }
    val scale = pxW / geom.width                 // px per pt
    // gestures run in long-lived coroutines: always read the current scale (zoom / layout changes), never a stale one
    val sNow = rememberUpdatedState(scale)
    val heightDp = widthDp * (geom.height / geom.width)
    val bucket = ((pxW.coerceAtMost(2600f) / 320f).roundToInt().coerceAtLeast(1) * 320)
    // keep the last valid picture (any resolution) on screen until the sharper one is ready: no white flashes
    // 1.5.4: also when the document was changed (a mark was written): the old picture stays until the new one is drawn
    // (the page is made anew for every change, so the picture is kept outside of it)
    fun kept() = lastBitmaps?.get(index)?.takeIf { !it.isRecycled && kotlin.math.abs(it.width.toFloat() / it.height - geom.width / geom.height) < .02f }
    fun keep(b: Bitmap?) { if (b == null) lastBitmaps?.remove(index) else lastBitmaps?.put(index, b) }
    var bmp by remember(renderer, index) { mutableStateOf<Bitmap?>(renderer?.cachedClosest(index, bucket) ?: kept()) }
    LaunchedEffect(renderer, index, bucket) {
        val r = renderer ?: return@LaunchedEffect
        val h = (bucket * geom.height / geom.width).roundToInt()
        r.cached(index, bucket)?.let { bmp = it; keep(it); return@LaunchedEffect }
        // during a pinch the bucket changes many times per second: wait briefly so obsolete renders are
        // cancelled (this effect restarts) instead of queueing behind each other while pages stay blank
        val old = bmp != null && r.cachedClosest(index, bucket) == null
        if (bmp != null && !old) kotlinx.coroutines.delay(140)
        val fresh = r.render(index, bucket, h)
        // a picture of the earlier state never stays when the new one cannot be drawn
        if (fresh != null) { bmp = fresh; keep(fresh) } else if (old) { bmp = null; keep(null) }
    }
    val cbState = rememberUpdatedState(cb)
    val desc = stringResource(R.string.page_n, index + 1)
    // magnifier ("loupe") above the finger while a selection is dragged, like in other PDF apps
    var loupe by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Unspecified) }
    // 1.8.5 (owner 29.12.2026): half a size larger, never wider than the screen. On words it shows the word under the finger, on empty paper what lies under itself
    val loupeWide = minOf(255, androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - 16).coerceAtLeast(150).dp
    val loupeLift = with(LocalDensity.current) { 86.dp.toPx() }; val onWords185 = rememberUpdatedState(textSel != null)
    // 1.3.9: where the page is on screen. A long press zooms in (smart focus) and the page moves under a finger that
    // did not move — that layout move must not stretch the selection over the line above (found by the emulator test)
    val pageRoot = remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }

    Box(
        Modifier.requiredSize(widthDp, heightDp).background(if (darkPagesNow()) Color(0xFF141414) else if (io.github.karlagathon.signumpdf.data.Prefs.sepia157) Color(0xFFF4ECD8) else Color.White)
            .onGloballyPositioned { pageRoot.value = it.positionInRoot(); onPlaced?.invoke(index, pageRoot.value, scale) }
            .magnifier(sourceCenter = { if (loupe.isSpecified && !onWords185.value) loupe - androidx.compose.ui.geometry.Offset(0f, loupeLift) else loupe }, magnifierCenter = { if (loupe.isSpecified) loupe - androidx.compose.ui.geometry.Offset(0f, loupeLift) else androidx.compose.ui.geometry.Offset.Unspecified },
                zoom = 1.8f, size = androidx.compose.ui.unit.DpSize(loupeWide, 96.dp), cornerRadius = 16.dp)
            .clipToBounds()
            .semantics { contentDescription = desc }
            .pointerInput(index, inkMode, placingNewText) {
                if (!inkMode && !placingNewText) detectTapGestures(
                    onTap = { o -> if (io.github.karlagathon.signumpdf.BuildConfig.DEBUG) android.util.Log.d("SIGNUM_TAP", "page $index tap px=${o.x},${o.y} pt=${o.x / sNow.value},${o.y / sNow.value} size=$size"); cbState.value.onTap(index, o.x / sNow.value, o.y / sNow.value) },
                    onDoubleTap = { o -> cbState.value.onDoubleTap(index, o.x, o.y, pxW) },
                )
            }
            .pointerInput(index, dragSelect, scan) {
                // "Select text" tool: a drag that starts on text selects it right away (no long-press);
                // a drag that starts beside the text is left to the page so it still scrolls.
                if (dragSelect) awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val x0 = down.position.x / sNow.value; val y0 = down.position.y / sNow.value
                    val onText = scan?.chars?.any { it.box.contains(x0, y0, 4f) } == true
                    if (!onText) return@awaitEachGesture
                    down.consume()
                    cbState.value.onSelStart(index, x0, y0); loupe = down.position
                    val startRoot = pageRoot.value + down.position
                    var fingerMoved = false
                    do {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!fingerMoved && (pageRoot.value + ch.position - startRoot).getDistance() > viewConfiguration.touchSlop) fingerMoved = true
                        if (ch.positionChanged()) { ch.consume(); loupe = ch.position; if (fingerMoved) cbState.value.onSelMove(index, ch.position.x / sNow.value, ch.position.y / sNow.value) }
                    } while (ch.pressed)
                    loupe = androidx.compose.ui.geometry.Offset.Unspecified
                    cbState.value.onSelEnd()
                }
            }
            .pointerInput(index, markDrag, scan) {
                if (markDrag) awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var marking = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        if (ev.changes.count { it.pressed } > 1) break
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        if (!marking) {
                            if (ch.isConsumed) break
                            val d = ch.position - down.position
                            if (d.getDistance() <= viewConfiguration.touchSlop) continue
                            val x0 = down.position.x / sNow.value; val y0 = down.position.y / sNow.value
                            if (kotlin.math.abs(d.x) <= kotlin.math.abs(d.y) || scan?.chars?.any { it.box.contains(x0, y0, 6f) } != true) break
                            marking = true
                            cbState.value.onSelStart(index, x0, y0)
                        }
                        ch.consume(); loupe = ch.position
                        cbState.value.onSelMove(index, ch.position.x / sNow.value, ch.position.y / sNow.value)
                    }
                    loupe = androidx.compose.ui.geometry.Offset.Unspecified
                    if (marking) cbState.value.onSelEnd()
                }
            }
            .pointerInput(index, inkMode, selectEnabled) {
                // long-press starts a text selection, keep the finger down and drag to extend it
                var startRoot = androidx.compose.ui.geometry.Offset.Zero
                var fingerMoved = false
                if (!inkMode && selectEnabled) detectDragGesturesAfterLongPress(
                    onDragStart = { o -> loupe = o; startRoot = pageRoot.value + o; fingerMoved = false; cbState.value.onSelStart(index, o.x / sNow.value, o.y / sNow.value) },
                    onDrag = { ch, _ ->
                        ch.consume(); loupe = ch.position
                        // only a real finger movement extends the selection (not the page moving under the finger)
                        if (!fingerMoved && (pageRoot.value + ch.position - startRoot).getDistance() > viewConfiguration.touchSlop) fingerMoved = true
                        if (fingerMoved) cbState.value.onSelMove(index, ch.position.x / sNow.value, ch.position.y / sNow.value)
                    },
                    onDragEnd = { loupe = androidx.compose.ui.geometry.Offset.Unspecified; cbState.value.onSelEnd() },
                    onDragCancel = { loupe = androidx.compose.ui.geometry.Offset.Unspecified; cbState.value.onSelEnd() },
                )
            }
    ) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.requiredSize(widthDp, heightDp), contentScale = ContentScale.FillBounds,
            colorFilter = pageFilter157()) }
        // larger than the picture can be: the part on the screen at its real size
        if (pxW > 2650f && !inkMode) {
            val fw = pxW.roundToInt(); val fh = (pxW * geom.height / geom.width).roundToInt()
            io.github.karlagathon.signumpdf.ui.components.Sharp157(renderer, index, fw, fh, 0f, 0f, ((columns?.first ?: 0f) * fw).toInt(), ((columns?.second ?: 1f) * fw).toInt().coerceAtMost(fw), pageFilter157())
        }

        if (searchHighlights.isNotEmpty()) Canvas(Modifier.fillMaxSize().testTag("search_highlight_$index")) {
            for ((box, active) in searchHighlights) {
                // 1.5.6: gold = the place that is shown, pale = the others
                val at = Offset(box.left * scale - 2f, box.top * scale - 1f)
                val sz = androidx.compose.ui.geometry.Size((box.width * scale + 4f).coerceAtLeast(0f), (box.height * scale + 2f).coerceAtLeast(0f))
                val r = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                drawRoundRect(if (active) Color(0xFFE0A92E).copy(alpha = .55f) else Color(0xFFC7AA72).copy(alpha = .32f), at, sz, r)
                if (active) drawRoundRect(Color(0xFF7A5A12), at, sz, r, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
            }
        }

        if (showRuns && scan != null) {
            Canvas(Modifier.requiredSize(widthDp, heightDp)) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                scan.runs.forEach { r ->
                    drawRect(c.handle.copy(alpha = 0.55f), Offset(r.bounds.left * scale, r.bounds.top * scale),
                        androidx.compose.ui.geometry.Size(r.bounds.width * scale, r.bounds.height * scale), style = Stroke(1f, pathEffect = dash))
                }
                scan.images.forEach { im ->
                    drawRect(c.handle.copy(alpha = 0.45f), Offset(im.bounds.left * scale, im.bounds.top * scale),
                        androidx.compose.ui.geometry.Size(im.bounds.width * scale, im.bounds.height * scale), style = Stroke(1f, pathEffect = dash))
                }
            }
        }

        // an object already in the PDF that was tapped (old signature, drawing...): dashed gold frame
        // 1.5.9: a thin gold line below what can be touched; never part of the document
        if (lines159.isNotEmpty() || touched159.isNotEmpty()) Canvas(Modifier.fillMaxSize().testTag("touch_lines159")) {
            val s = 1.7.dp.toPx()
            touched159.forEach { b -> drawRoundRect(Color(0x66E3BE6E), Offset(b.left * scale - s, b.top * scale - s), androidx.compose.ui.geometry.Size((b.right - b.left) * scale + 2 * s, (b.bottom - b.top) * scale + 3 * s),
                androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())) }
            lines159.forEach { b -> val y = b.bottom * scale + 1.3.dp.toPx()
                drawLine(Color(0xFFC79A3F), Offset(b.left * scale, y), Offset(b.right * scale, y), s, androidx.compose.ui.graphics.StrokeCap.Round) }
        }
        if (ring != null) Canvas(Modifier.fillMaxSize().testTag("note_ring153")) {
            val pad = 8.dp.toPx()
            val l = ring.left * scale - pad; val t = ring.top * scale - pad
            val rw = (ring.right - ring.left) * scale + 2 * pad; val rh = (ring.bottom - ring.top) * scale + 2 * pad
            // something small gets a circle, a long line a rounded frame
            val r = minOf(minOf(rw, rh) / 2, 26.dp.toPx())
            drawRoundRect(Color(0xFFB08A3C), Offset(l, t), androidx.compose.ui.geometry.Size(rw, rh), androidx.compose.ui.geometry.CornerRadius(r),
                style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
        }
        if (mark != null) Canvas(Modifier.fillMaxSize()) {
            drawRect(Color(0xFFB79A58), topLeft = Offset(mark.left * scale - 3f, mark.top * scale - 3f),
                size = androidx.compose.ui.geometry.Size((mark.right - mark.left) * scale + 6f, (mark.bottom - mark.top) * scale + 6f),
                style = Stroke(2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 8f))))
        }

        // text selection: thin translucent blue layer over the selected characters + two drag handles
        val chars = scan?.chars.orEmpty()
        val sel = textSel?.takeIf { it.page == index }?.norm()
        if (sel != null && chars.isNotEmpty()) {
            val a = sel.a.coerceIn(0, chars.size - 1); val b = sel.b.coerceIn(0, chars.size - 1)
            val lines = io.github.karlagathon.signumpdf.pdf.Column161.pick(chars, a, b, sel.band).groupBy { it.run }.values.map { l ->
                RectF2(l.minOf { it.box.left }, l.minOf { it.box.top }, l.maxOf { it.box.right }, l.maxOf { it.box.bottom })
            }
            Canvas(Modifier.requiredSize(widthDp, heightDp)) {
                lines.forEach { r ->
                    drawRect(Color(0x552196F3), Offset(r.left * scale, r.top * scale), androidx.compose.ui.geometry.Size(r.width * scale, r.height * scale))
                }
            }
            val first = if (sel.band == null) chars[a].box else lines.firstOrNull() ?: chars[a].box; val last = if (sel.band == null) chars[b].box else lines.lastOrNull() ?: chars[b].box
            SelHandle(first.left * scale, first.bottom * scale, true, onActive = { a -> loupe = if (a) androidx.compose.ui.geometry.Offset(first.left * scale, (first.top + first.bottom) / 2 * scale) else androidx.compose.ui.geometry.Offset.Unspecified }) { dx, dy -> cbState.value.onSelHandle(index, true, dx / sNow.value, dy / sNow.value) }
            SelHandle(last.right * scale, last.bottom * scale, false, onActive = { a -> loupe = if (a) androidx.compose.ui.geometry.Offset(last.right * scale, (last.top + last.bottom) / 2 * scale) else androidx.compose.ui.geometry.Offset.Unspecified }) { dx, dy -> cbState.value.onSelHandle(index, false, dx / sNow.value, dy / sNow.value) }
            // floating menu next to the selection (above it, or below when there is no room above)
            if (selMenu != null) {
                val top = lines.minOf { it.top } * scale; val bottom = lines.maxOf { it.bottom } * scale
                val left = lines.minOf { it.left } * scale; val right = lines.maxOf { it.right } * scale
                val gap = with(density) { 10.dp.roundToPx() }; val below = with(density) { 34.dp.roundToPx() }
                androidx.compose.ui.window.Popup(
                    popupPositionProvider = remember(top, bottom, left, right) {
                        object : androidx.compose.ui.window.PopupPositionProvider {
                            override fun calculatePosition(
                                anchorBounds: androidx.compose.ui.unit.IntRect, windowSize: androidx.compose.ui.unit.IntSize,
                                layoutDirection: androidx.compose.ui.unit.LayoutDirection, popupContentSize: androidx.compose.ui.unit.IntSize,
                            ): IntOffset {
                                val cx = anchorBounds.left + ((left + right) / 2).roundToInt() - popupContentSize.width / 2
                                val x = cx.coerceIn(8, (windowSize.width - popupContentSize.width - 8).coerceAtLeast(8))
                                val above = anchorBounds.top + top.roundToInt() - popupContentSize.height - gap
                                val minTop = with(density) { 90.dp.roundToPx() }
                                val y = if (above >= minTop) above
                                    else (anchorBounds.top + bottom.roundToInt() + below).coerceAtMost(windowSize.height - popupContentSize.height - 8)
                                return IntOffset(x, y)
                            }
                        }
                    },
                    properties = androidx.compose.ui.window.PopupProperties(focusable = false, clippingEnabled = false),
                ) { selMenu() }
            }
        }

        // inline editing of an existing line directly on the page
        if (inline != null && inline.page == index) {
            val bg = remember(bmp, inline.run.bounds) { pageBackground(bmp, inline.run.bounds, geom) }
            InlineEditor(inline, scale, cbState, bg, remember(bmp, inline.run.bounds, bg) { pageInk(bmp, inline.run.bounds, geom, bg) })
        }

        // live freehand stroke while drawing (finished strokes become movable objects)
        val current = remember(index) { mutableStateListOf<Float>() }
        Canvas(Modifier.requiredSize(widthDp, heightDp)) {
            val pts = current.toList()
            if (pts.size >= 4) {
                val p = Path(); p.moveTo(pts[0] * scale, pts[1] * scale)
                var i = 2; while (i + 1 < pts.size) { p.lineTo(pts[i] * scale, pts[i + 1] * scale); i += 2 }
                drawPath(p, Color(inkColor), style = Stroke(inkWidth * scale, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }

        overlays.forEach { o ->
            OverlayBox(o, scale, o.id == selectedId, cbState, locked)
        }

        nativeSel?.let { (img, b) -> NativeImageBox(img, b, scale, cbState, bmp, geom.width, geom.height) }
        // 1.4.5 item 13 (owner): while Draw is on, every touch is a pen stroke — the drawing layer sits above the
        // objects, so a long or slow stroke over a signature or shape never selects it or shows its frame
        if (inkMode) {
            Box(Modifier.requiredSize(widthDp, heightDp).testTag("ink_layer_$index").pointerInput(index) {
                detectDragGestures(
                    onDragStart = { o -> current.clear(); current.add(o.x / sNow.value); current.add(o.y / sNow.value) },
                    onDrag = { ch, _ -> ch.consume(); current.add(ch.position.x / sNow.value); current.add(ch.position.y / sNow.value) },
                    onDragEnd = { cbState.value.onInk(index, current.toList()); current.clear() },
                    onDragCancel = { current.clear() },
                )
            })
        }
        // Text placement has its own topmost tap target; it must not wait for a
        // double-tap gesture or select an existing overlay beneath the insertion point.
        if (placingNewText) {
            Box(Modifier.matchParentSize().testTag("new_text_placement_$index")
                .pointerInput(index) {
                    detectTapGestures(onTap = { p ->
                        cbState.value.onTap(index,p.x/sNow.value,p.y/sNow.value)
                    })
                })
        }
        if (focusField != null) Canvas(Modifier.fillMaxSize()) {
            drawRect(Color(0xFFC6A66B), topLeft = Offset(focusField.left * scale - 4f, focusField.top * scale - 4f),
                size = androidx.compose.ui.geometry.Size(focusField.width * scale + 8f, focusField.height * scale + 8f),
                style = Stroke(2.5.dp.toPx()))
        }
        if (formOutlines != null) FormEditLayer(index, formOutlines, formSel, formLive, scale, cbState)
        if (fieldEdit != null && fieldEdit.w.page == index) FieldEditor(fieldEdit, scale, cbState)
        if (choicePick != null && choicePick.page == index) ChoicePicker(choicePick, scale, cbState)
        if (newText != null && newText.page == index) NewTextEditor(newText, geom, scale, cbState)
        if (nativeEdit != null && nativeEdit.page == index) {
            val bg = remember(bmp, nativeEdit.rect) { pageBackground(bmp, nativeEdit.rect, geom) }
            NativeEditor(nativeEdit, scale, cbState, bg, remember(bmp, nativeEdit.rect, bg) { pageInk(bmp, nativeEdit.rect, geom, bg) })
        }
        // Smart Fill menu anchored at the tapped field (it opens above or below, as space allows)
        if (smartMenu != null && smartMenuAt != null) Box(Modifier.offset {
            IntOffset((smartMenuAt.x * scale).roundToInt(), (smartMenuAt.y * scale).roundToInt())
        }.size(1.dp)) { smartMenu() }
    }
}

/** Draggable selection handle; reports the finger position in page pixels. */
@Composable
private fun SelHandle(x: Float, y: Float, start: Boolean, onActive: (Boolean) -> Unit = {}, onMove: (Float, Float) -> Unit) {
    val density = LocalDensity.current
    val r = with(density) { 11.dp.toPx() }
    var pos by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier.offset { IntOffset(if (start) (x - 2 * r).roundToInt() else x.roundToInt(), y.roundToInt()) }
            .size(22.dp).background(Color(0xFF2196F3), if (start) androidx.compose.foundation.shape.RoundedCornerShape(11.dp, 0.dp, 11.dp, 11.dp) else androidx.compose.foundation.shape.RoundedCornerShape(0.dp, 11.dp, 11.dp, 11.dp))
            .pointerInput(start) {
                detectDragGestures(
                    onDragStart = { pos = Offset(x, y - r); onActive(true) },
                    onDrag = { ch, d -> ch.consume(); pos += d; onMove(pos.x, pos.y) },
                    onDragEnd = { onActive(false) },
                    onDragCancel = { onActive(false) },
                )
            }
    )
}

/** The line being edited, as a text field exactly over the original text (original hidden underneath). */
@Composable
private fun InlineEditor(e: InlineEdit, scale: Float, cb: androidx.compose.runtime.State<PageCallbacks>, backing: Color, ink: Color) {
    val density = LocalDensity.current
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val b = e.run.bounds
    val fsPx = e.run.fontSize * e.sizeFactor * scale
    var value by remember(e.page, e.run.opIndices) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(e.text, androidx.compose.ui.text.TextRange(e.text.length))) }
    LaunchedEffect(e.page, e.run.opIndices) { runCatching { focus.requestFocus() } }
    SelectAllListener147(onCollapse = { value = collapsed(value) }, onFocus = { runCatching { focus.requestFocus() } }) { value = SelectAll147.all(value) }
    Box(
        Modifier.offset { IntOffset((b.left * scale).roundToInt() - 4, (b.top * scale).roundToInt() - 4) }
            .background(backing).border(1.5.dp, Color(0xFF2196F3)).padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.text.selection.LocalTextSelectionColors provides SelectionColors149) {
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = { SelectAll147.seen(it); value = it; cb.value.onInlineText(it.text) },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(
                color = e.color?.let { Color(it) } ?: ink,
                fontSize = with(density) { fsPx.toSp() },
                fontWeight = if (e.bold) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal,
            ),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { cb.value.onInlineDone() }),
            modifier = Modifier.focusRequester(focus).widthIn(min = with(density) { (b.width * scale).toDp() } + 16.dp),
        )
        }
    }
}

/**
 * Text that is part of the PDF, edited on the page (1.2.2): a real text field exactly over the selected text
 * (a backing in the page's own colour around the text hides the old text only on screen — 1.3.7 beta: no longer
 * white, so white text on a coloured page stays visible; the engine replaces it on Done). Native keyboard, caret,
 * selection handles, cut / copy / paste / select all.
 */
@Composable
private fun NativeEditor(e: NativeTextEdit, scale: Float, cb: androidx.compose.runtime.State<PageCallbacks>, backing: Color, ink: Color) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val focus = remember(e.d) { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var field by remember(e.d) {
        mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(e.text,
            androidx.compose.ui.text.TextRange(if (e.caret in 0..e.text.length) e.caret else e.text.length)))
    }
    val b = e.rect
    val pt = (e.size ?: e.baseSize ?: (b.height * 0.8f)).coerceIn(4f, 200f)
    val face = remember(e.family, e.bold, e.italic) {
        e.family?.let { OverlayRender.typeface(context, e.bold, it, e.italic) }
    }
    LaunchedEffect(e.d) {
        androidx.compose.runtime.withFrameNanos { }
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }
    SelectAllListener147(onCollapse = { field = collapsed(field) }, onFocus = { runCatching { focus.requestFocus() } }) { field = SelectAll147.all(field) }
    Box(
        Modifier.offset { IntOffset((b.left * scale).roundToInt() - 3, (b.top * scale).roundToInt() - 3) }
            .background(backing).border(1.5.dp, Color(0xFF2196F3)).padding(horizontal = 2.dp)
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.text.selection.LocalTextSelectionColors provides SelectionColors149) {
        androidx.compose.foundation.text.BasicTextField(
            value = field,
            onValueChange = { SelectAll147.seen(it); field = it; cb.value.onNativeText(it.text) },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(
                color = e.color?.let { Color(it) } ?: ink,
                fontSize = with(density) { (pt * scale).toSp() },
                fontWeight = if (e.bold) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal,
                fontStyle = if (e.italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                fontFamily = face?.let { androidx.compose.ui.text.font.FontFamily(it) },
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
            ),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { cb.value.onNativeDone() }),
            modifier = Modifier.focusRequester(focus).widthIn(min = with(density) { (b.width * scale).toDp() } + 8.dp)
                .testTag("native_text_on_page"),
        )
        }
    }
}

/** A real editable field on the document, using the same bundled face as PDF export.
 * No white backing is painted: underlying document content remains visible. */
@Composable
private fun NewTextEditor(d: NewTextDraft, geom: PageGeom, scale: Float,
                          cb: androidx.compose.runtime.State<PageCallbacks>) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val c = LocalSignum.current
    val focus = remember(d.id) { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var field by remember(d.id) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(d.text,
        androidx.compose.ui.text.TextRange(if (d.caret in 0..d.text.length) d.caret else d.text.length))) }
    LaunchedEffect(d.text) {
        if (field.text != d.text) field = androidx.compose.ui.text.input.TextFieldValue(d.text, androidx.compose.ui.text.TextRange(d.text.length))
    }
    val style = d.style
    val face = remember(style.familyId, style.bold, style.italic) {
        OverlayRender.typeface(context, style.bold, style.familyId, style.italic)
    }
    val available = with(density) { ((geom.width-d.x-2f).coerceAtLeast(1f)*scale).toDp() }
    val minimum = with(density) { (style.size*scale*3f).toDp() }.coerceAtMost(available)
    val sizeSp = with(density) { (style.size*scale).toSp() }
    val lineSp = with(density) { (style.size*1.25f*scale).toSp() }
    LaunchedEffect(d.id) {
        androidx.compose.runtime.withFrameNanos { }
        focus.requestFocus()
        keyboard?.show()
    }
    SelectAllListener147(onCollapse = { field = collapsed(field) }, onFocus = { runCatching { focus.requestFocus() } }) { field = SelectAll147.all(field) }
    Box(Modifier.offset { IntOffset(((d.x+2f)*scale).roundToInt(), (d.y*scale).roundToInt()) }
        .border(1.dp, c.accent)) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.text.selection.LocalTextSelectionColors provides SelectionColors149) {
        androidx.compose.foundation.text.BasicTextField(
            value = field,
            onValueChange = { SelectAll147.seen(it); field = it; cb.value.onNewText(it.text) },
            singleLine = false,
            textStyle = androidx.compose.ui.text.TextStyle(
                color = Color(style.color),
                fontSize = sizeSp,
                lineHeight = lineSp,
                fontFamily = androidx.compose.ui.text.font.FontFamily(face),
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                textDecoration = androidx.compose.ui.text.style.TextDecoration.combine(listOfNotNull(
                    androidx.compose.ui.text.style.TextDecoration.Underline.takeIf { style.underline },
                    androidx.compose.ui.text.style.TextDecoration.LineThrough.takeIf { style.strike })),
                background = if (style.highlight != 0) Color(style.highlight) else Color.Unspecified,
                textAlign = when (if (d.align >= 0) d.align else if (d.text.contains('\n')) io.github.karlagathon.signumpdf.data.Prefs.textAlign145 else 0) {
                    1 -> androidx.compose.ui.text.style.TextAlign.Center; 2 -> androidx.compose.ui.text.style.TextAlign.End
                    3 -> androidx.compose.ui.text.style.TextAlign.Justify; else -> androidx.compose.ui.text.style.TextAlign.Start },
            ),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(style.color)),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Default),
            modifier = Modifier.widthIn(min = minimum, max = available)
                .focusRequester(focus).testTag("new_text_on_page"),
        )
        }
    }
}

/**
 * Typing into a real form field (1.2.3 item 20): the standard Android keyboard opens at once, with the keyboard type
 * the field's metadata allows (email, phone, number); max length, multi-line and the field's font size are respected.
 * The box covers the field so the old appearance is not seen twice; the value becomes the field's /V on commit.
 */
@Composable
private fun FieldEditor(e: FieldEdit, scale: Float, cb: androidx.compose.runtime.State<PageCallbacks>) {
    val density = LocalDensity.current
    val c = LocalSignum.current
    val w = e.w
    val focus = remember(w.key) { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var field by remember(w.key) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(e.text,
        androidx.compose.ui.text.TextRange(e.text.length))) }
    val b = w.bounds
    val boxH = b.height
    val pt = when {
        w.fontSize > 0f -> w.fontSize
        w.multiline -> 10f
        else -> (boxH * 0.62f).coerceIn(6f, 14f)
    }
    val sizeSp = with(density) { (pt * scale).toSp() }
    LaunchedEffect(w.key) {
        androidx.compose.runtime.withFrameNanos { }
        focus.requestFocus()
        keyboard?.show()
    }
    val type = when (w.keyboard) {
        io.github.karlagathon.signumpdf.pdf.FieldKeyboard.EMAIL -> androidx.compose.ui.text.input.KeyboardType.Email
        io.github.karlagathon.signumpdf.pdf.FieldKeyboard.PHONE -> androidx.compose.ui.text.input.KeyboardType.Phone
        io.github.karlagathon.signumpdf.pdf.FieldKeyboard.NUMBER -> androidx.compose.ui.text.input.KeyboardType.Number
        else -> androidx.compose.ui.text.input.KeyboardType.Text
    }
    // 1.4.9 (owner 21.12.2026: "Select all selects the box, not my text; I can't align it"): a field bar above the
    // field — Select all marks the typed text, Left / Centre / Right set the field's own alignment (/Q)
    SelectAllListener147(onCollapse = { field = collapsed(field) }, onFocus = { runCatching { focus.requestFocus() } }) { field = SelectAll147.all(field) }
    Row(Modifier.offset { IntOffset((b.left * scale).roundToInt(), ((b.top * scale).roundToInt() - with(density) { 60.dp.roundToPx() }).coerceAtLeast(0)) }
        .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).background(Color(0xFF1C1B19))
        .border(1.dp, Color(0xFFC6A66B), androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
        .padding(horizontal = 4.dp).testTag("form_field_bar149"),
        verticalAlignment = Alignment.CenterVertically) {
        @Composable fun btn(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, on: Boolean, tag: String, click: () -> Unit) {
            Box(Modifier.size(52.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                .background(if (on) Color(0xFF3A3122) else Color.Transparent).clickable(onClick = click).testTag(tag),
                contentAlignment = Alignment.Center) {
                Icon(icon, androidx.compose.ui.res.stringResource(label), tint = Color(0xFFD6B46E), modifier = Modifier.size(28.dp))
            }
        }
        btn(Icons.Outlined.SelectAll, R.string.s147_select_all, false, "field_select_all") { field = SelectAll147.all(field); runCatching { focus.requestFocus() } }
        if (!w.comb) {
            btn(Icons.AutoMirrored.Outlined.FormatAlignLeft, R.string.a145_left, e.align == 0, "field_align_0") { cb.value.onFieldAlign(0) }
            btn(Icons.Outlined.FormatAlignCenter, R.string.a145_center, e.align == 1, "field_align_1") { cb.value.onFieldAlign(1) }
            btn(Icons.AutoMirrored.Outlined.FormatAlignRight, R.string.a145_right, e.align == 2, "field_align_2") { cb.value.onFieldAlign(2) }
        }
    }
    Box(Modifier.offset { IntOffset((b.left * scale).roundToInt(), (b.top * scale).roundToInt()) }
        .requiredSize(with(density) { (b.width * scale).toDp() }, with(density) { (b.height * scale).toDp() })
        .background(Color.White).border(1.5.dp, Color(0xFFC6A66B))
        .testTag("form_field_editor")) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.text.selection.LocalTextSelectionColors provides SelectionColors149) {
        androidx.compose.foundation.text.BasicTextField(
            value = field,
            onValueChange = { v -> SelectAll147.seen(v)
                val limited = if (w.maxLen > 0 && v.text.length > w.maxLen) v.copy(text = v.text.take(w.maxLen),
                    selection = androidx.compose.ui.text.TextRange(minOf(v.selection.end, w.maxLen))) else v
                val clean = if (!w.multiline && limited.text.contains('\n')) limited.copy(text = limited.text.replace("\n", " ")) else limited
                field = clean; cb.value.onFieldText(clean.text)
            },
            singleLine = !w.multiline,
            textStyle = androidx.compose.ui.text.TextStyle(color = Color.Black, fontSize = sizeSp,
                textAlign = when (e.align) { 1 -> androidx.compose.ui.text.style.TextAlign.Center; 2 -> androidx.compose.ui.text.style.TextAlign.End; else -> androidx.compose.ui.text.style.TextAlign.Start },
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.Black),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = type,
                imeAction = if (w.multiline) androidx.compose.ui.text.input.ImeAction.Default else androidx.compose.ui.text.input.ImeAction.Next,
                autoCorrectEnabled = w.keyboard == io.github.karlagathon.signumpdf.pdf.FieldKeyboard.TEXT && !w.password),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onNext = { cb.value.onFieldNext() }),
            visualTransformation = if (w.password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp).focusRequester(focus).testTag("form_field_input"),
        )
        }
        if (w.maxLen > 0) androidx.compose.material3.Text("${field.text.length}/${w.maxLen}", color = c.muted,
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.BottomEnd).padding(1.dp))
    }
}

/** Dropdown / list field: its own choices; a multi-select list keeps the menu open until OK. */
@Composable
private fun ChoicePicker(w: io.github.karlagathon.signumpdf.pdf.FormWidget, scale: Float, cb: androidx.compose.runtime.State<PageCallbacks>) {
    val c = LocalSignum.current
    val current = w.value.split('\n').filter { it.isNotEmpty() }
    val picked = remember(w.key) { mutableStateListOf<String>().apply { addAll(current) } }
    Box(Modifier.offset { IntOffset((w.bounds.left * scale).roundToInt(), (w.bounds.bottom * scale).roundToInt()) }.size(1.dp)) {
        androidx.compose.material3.DropdownMenu(true, { cb.value.onChoice(w, if (w.multiSelect) picked.toList() else null) },
            containerColor = c.surface2, border = androidx.compose.foundation.BorderStroke(1.dp, c.accent),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            modifier = Modifier.widthIn(min = 220.dp, max = 360.dp).testTag("form_choice_menu")) {
            w.options.forEachIndexed { i, opt ->
                val export = w.exportOptions.getOrNull(i) ?: opt
                val on = opt in picked || export in picked
                androidx.compose.material3.DropdownMenuItem(
                    text = { androidx.compose.material3.Text(opt.ifBlank { "—" }, color = c.text) },
                    trailingIcon = if (on) ({ Icon(Icons.Outlined.Check, null, tint = c.accent) }) else null,
                    onClick = {
                        if (w.multiSelect) { if (on) { picked.remove(opt); picked.remove(export) } else picked.add(opt) }
                        else cb.value.onChoice(w, listOf(opt))
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("form_choice_item"),
                )
            }
            if (w.multiSelect) androidx.compose.material3.DropdownMenuItem(
                text = { androidx.compose.material3.Text(stringResource(R.string.ok), color = c.accent) },
                onClick = { cb.value.onChoice(w, picked.toList()) }, modifier = Modifier.heightIn(min = 48.dp))
        }
    }
}

/**
 * Edit Form (1.2.3 item 23): dashed frames on every real field; the selected widget moves 1:1 with the finger and
 * resizes from its corner handle. Geometry is committed once on release (kept inside the page by the engine).
 */
@Composable
private fun FormEditLayer(index: Int, widgets: List<io.github.karlagathon.signumpdf.pdf.FormWidget>,
                          sel: io.github.karlagathon.signumpdf.pdf.FormWidget?, live: RectF2?, scale: Float,
                          cb: androidx.compose.runtime.State<PageCallbacks>) {
    val c = LocalSignum.current
    val density = LocalDensity.current
    val sNow = rememberUpdatedState(scale)
    Canvas(Modifier.fillMaxSize()) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
        widgets.forEach { w ->
            if (sel != null && w.key == sel.key) return@forEach
            drawRect(Color(0xFFC6A66B), Offset(w.bounds.left * scale, w.bounds.top * scale),
                androidx.compose.ui.geometry.Size(w.bounds.width * scale, w.bounds.height * scale), style = Stroke(1.5.dp.toPx(), pathEffect = dash))
        }
    }
    // tap targets for picking a widget
    widgets.forEach { w ->
        if (sel != null && w.key == sel.key) return@forEach
        Box(Modifier.offset { IntOffset((w.bounds.left * scale).roundToInt(), (w.bounds.top * scale).roundToInt()) }
            .requiredSize(with(density) { (w.bounds.width * scale).toDp() }, with(density) { (w.bounds.height * scale).toDp() })
            .pointerInput(w.key) { detectTapGestures(onTap = { cb.value.onFormSelect(w) }) }
            .testTag("form_edit_widget"))
    }
    if (sel != null && sel.page == index) {
        val r = live ?: sel.bounds
        val curR = rememberUpdatedState(r)
        var work by remember(sel.key) { mutableStateOf<RectF2?>(null) }
        val wDp = with(density) { (r.width * scale).toDp() }; val hDp = with(density) { (r.height * scale).toDp() }
        Box(Modifier.offset { IntOffset((r.left * scale).roundToInt(), (r.top * scale).roundToInt()) }
            .requiredSize(wDp, hDp).border(2.dp, c.handle).background(c.handle.copy(alpha = 0.10f))
            .pointerInput(sel.key) {
                detectDragGestures(
                    onDragStart = { work = curR.value },
                    onDrag = { ch, d -> ch.consume(); val b = work ?: curR.value
                        work = RectF2(b.left + d.x / sNow.value, b.top + d.y / sNow.value, b.right + d.x / sNow.value, b.bottom + d.y / sNow.value)
                        cb.value.onFormLive(work!!) },
                    onDragEnd = { work?.let { cb.value.onFormCommit(it) }; work = null },
                    onDragCancel = { work = null },
                )
            }.testTag("form_edit_selected"))
        Box(Modifier.offset { IntOffset((r.right * scale).roundToInt() - with(density) { 15.dp.roundToPx() },
            (r.bottom * scale).roundToInt() - with(density) { 15.dp.roundToPx() }) }
            .size(30.dp).background(c.handle, CircleShape)
            .semantics { contentDescription = "resize" }
            .pointerInput(sel.key) {
                detectDragGestures(
                    onDragStart = { work = curR.value },
                    onDrag = { ch, d -> ch.consume(); val b = work ?: curR.value
                        work = RectF2(b.left, b.top, (b.right + d.x / sNow.value).coerceAtLeast(b.left + 6f), (b.bottom + d.y / sNow.value).coerceAtLeast(b.top + 6f))
                        cb.value.onFormLive(work!!) },
                    onDragEnd = { work?.let { cb.value.onFormCommit(it) }; work = null },
                    onDragCancel = { work = null },
                )
            }, contentAlignment = Alignment.Center) { Icon(Icons.Outlined.OpenInFull, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
    }
}

private fun rot(dx: Float, dy: Float, deg: Float): Pair<Float, Float> {
    val r = Math.toRadians(deg.toDouble()); val cs = cos(r).toFloat(); val sn = sin(r).toFloat()
    return (dx * cs - dy * sn) to (dx * sn + dy * cs)
}

@Composable
private fun OverlayBox(o: Overlay, scale: Float, selected: Boolean, cb: androidx.compose.runtime.State<PageCallbacks>, locked: Boolean = false) {
    val sNow = rememberUpdatedState(scale)
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val cur = rememberUpdatedState(o)
    var work by remember { mutableStateOf<Overlay?>(null) }
    val wDp = with(density) { (o.w * scale).toDp() }
    val hDp = with(density) { (o.h * scale).toDp() }
    // Handles live inside a padding ring so they are hit-testable (Compose does not hit-test outside a parent's bounds).
    val pad = if (selected) 44.dp else 0.dp
    val padPx = with(density) { pad.toPx() }
    var bitmap by remember(o.ref, o.kind) { mutableStateOf<Bitmap?>(null) }
    if (o.kind == OverlayKind.SIGNATURE || o.kind == OverlayKind.IMAGE) {
        LaunchedEffect(o.ref) { bitmap = withContext(Dispatchers.IO) { OverlayRender.bitmap(o) } }
    }
    Box(
        Modifier
            .offset { IntOffset(((o.cx - o.w / 2) * scale - padPx).roundToInt(), ((o.cy - o.h / 2) * scale - padPx).roundToInt()) }
            .requiredSize(wDp + pad * 2, hDp + pad * 2)
            .graphicsLayer { rotationZ = o.rotation }
    ) {
        Box(
            Modifier
                .offset(pad, pad)
                .requiredSize(wDp, hDp)
                .then(if (selected) Modifier.border(1.5.dp, Color(0xFFE2C98F)) else Modifier)
                // 1.4.0: keyed on the selection too — the gesture code reads "selected", and a stale value made a
                // freshly placed text move only after it was picked two or three times
                .then(if (locked) Modifier else Modifier.pointerInput(o.id, selected) {
                    // one finger moves 1:1 with the finger; two fingers pinch to resize and twist to rotate
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // 1.2.3: an added text is edited by a plain tap; it is selected as an object by dragging it,
                        // by a long press, or when "Select object" is on (decided by the workspace on the tap)
                        val textObject = cur.value.kind == OverlayKind.TEXT
                        if (!textObject || selected) cb.value.onSelect(cur.value.id)
                        cb.value.onObjectGesture(true)
                        // 1.5.8 (owner 23.12.2026): choosing the object restarts this code in the middle of a touch; the end
                        // was then never told and zooming and marking stayed blocked until the document was closed
                        try {
                        var moved = 0f
                        var active = false
                        var held = Offset.Zero
                        do {
                            val ev = awaitPointerEvent()
                            var pan = ev.calculatePan(); val zoom = ev.calculateZoom()
                            if (!active) { held += pan }
                            val turn = if (ev.changes.count { it.pressed } >= 2) ev.calculateRotation() else 0f
                            moved += pan.getDistance()
                            if (!active && (moved > viewConfiguration.touchSlop || zoom != 1f)) {
                                active = true; pan = held // include the slop: 1:1 with the finger
                                if (textObject && !selected) cb.value.onSelect(cur.value.id)
                            }
                            if (active) {
                                val b = work ?: cur.value
                                val (dx, dy) = rot(pan.x / sNow.value, pan.y / sNow.value, b.rotation)
                                var z = zoom
                                if (b.w * z < 8f || b.h * z < 6f) z = 1f
                                val fs = if (b.kind == OverlayKind.TEXT) b.fontSize * z else b.fontSize
                                work = b.copy(cx = b.cx + dx, cy = b.cy + dy, w = b.w * z, h = b.h * z, fontSize = fs,
                                    rotation = if (b.kind == OverlayKind.REDACT) 0f else (b.rotation + turn) % 360f)
                                cb.value.onLive(work!!)
                                ev.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                            // a plain tap on an object only selects it; the page must not treat it as a tap too
                            if (!active && ev.changes.none { it.pressed }) {
                                ev.changes.forEach { it.consume() }
                                if (textObject) {
                                    val up = ev.changes.firstOrNull { it.id == down.id }
                                    val held = (up?.uptimeMillis ?: down.uptimeMillis) - down.uptimeMillis
                                    if (held >= viewConfiguration.longPressTimeoutMillis) cb.value.onSelect(cur.value.id)
                                    else {
                                        val o0 = cur.value
                                        val p = up?.position ?: down.position
                                        cb.value.onOverlayTap(o0.id, o0.cx - o0.w / 2 + p.x / sNow.value, o0.cy - o0.h / 2 + p.y / sNow.value)
                                    }
                                }
                            }
                        } while (ev.changes.any { it.pressed })
                        work?.let { cb.value.onCommit(it) }; work = null
                        } finally {
                            if (work != null) { work = null; cb.value.onLiveDropped() }
                            cb.value.onObjectGesture(false)
                        }
                    }
                })
        ) {
            when (o.kind) {
                OverlayKind.SIGNATURE, OverlayKind.IMAGE -> bitmap?.let {
                    Image(it.asImageBitmap(), null, Modifier.requiredSize(wDp, hDp), contentScale = ContentScale.FillBounds,
                        alpha = if (o.kind == OverlayKind.IMAGE) ((o.color ushr 24) and 255).let { a -> if (a == 0) 1f else a / 255f } else 1f)
                }
                OverlayKind.TEXT -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    if (o.highlight != 0) drawRect(Color(o.highlight))
                    val p = OverlayRender.paint(ctx, o, scale)
                    drawIntoCanvas { cv ->
                        // 1.4.5 item 36: left / centre / right / justified, same maths as the PDF writer
                        val lines = o.text.split('\n')
                        lines.forEachIndexed { i, line ->
                            val y = (o.fontSize + i * o.fontSize * 1.25f) * scale
                            val lw = p.measureText(line)
                            val last = i == lines.lastIndex || lines[i + 1].isBlank()
                            if (o.align == io.github.karlagathon.signumpdf.pdf.TextLayout145.JUSTIFY && !last && line.trim().contains(' ')) {
                                val gap = io.github.karlagathon.signumpdf.pdf.TextLayout145.justifyGap(line, lw / scale, o.w, false) * scale
                                var x = 2f * scale
                                line.split(' ').forEach { word ->
                                    cv.nativeCanvas.drawText(word, x, y, p)
                                    x += p.measureText("$word ") + gap
                                }
                            } else cv.nativeCanvas.drawText(line, io.github.karlagathon.signumpdf.pdf.TextLayout145.lineX(o.align, lw / scale, o.w) * scale, y, p)
                        }
                    }
                }
                OverlayKind.RECT -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    val sw = o.strokeWidth * scale
                    val offset = Offset(sw / 2, sw / 2)
                    val interior = androidx.compose.ui.geometry.Size((size.width - sw).coerceAtLeast(0f), (size.height - sw).coerceAtLeast(0f))
                    val style = if (o.filled) androidx.compose.ui.graphics.drawscope.Fill else Stroke(sw)
                    if (o.rounded) drawRoundRect(Color(o.color), offset, interior, androidx.compose.ui.geometry.CornerRadius(size.minDimension * 0.18f), style = style)
                    else drawRect(Color(o.color), offset, interior, style = style)
                }
                OverlayKind.ELLIPSE -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    val sw = o.strokeWidth * scale
                    drawOval(Color(o.color), Offset(sw / 2, sw / 2), androidx.compose.ui.geometry.Size((size.width - sw).coerceAtLeast(0f), (size.height - sw).coerceAtLeast(0f)), style = if (o.filled) androidx.compose.ui.graphics.drawscope.Fill else Stroke(sw))
                }
                OverlayKind.LINE -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    drawLine(Color(o.color), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), o.strokeWidth * scale, cap = StrokeCap.Round)
                }
                OverlayKind.WHITEOUT -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    drawRect(Color(o.color or (0xFF shl 24)))
                    if (selected) drawRect(Color(0xFFA88F5B), style = Stroke(1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
                }
                OverlayKind.REDACT -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    drawRect(Color.Black.copy(alpha = 0.55f))
                    drawRect(Color(0xFFD32F2F), style = Stroke(1.5.dp.toPx()))
                }
                OverlayKind.ARROW -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    val sw = o.strokeWidth * scale; val head = ((o.strokeWidth * 4f + 6f) * scale).coerceAtMost(size.width * 0.45f)
                    val y = size.height / 2
                    drawLine(Color(o.color), Offset(0f, y), Offset(size.width, y), sw, cap = StrokeCap.Round)
                    drawLine(Color(o.color), Offset(size.width - head, y - head * 0.6f), Offset(size.width, y), sw, cap = StrokeCap.Round)
                    drawLine(Color(o.color), Offset(size.width - head, y + head * 0.6f), Offset(size.width, y), sw, cap = StrokeCap.Round)
                }
                OverlayKind.TRIANGLE -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    val sw = o.strokeWidth * scale
                    val p = Path(); p.moveTo(sw / 2, size.height - sw / 2); p.lineTo(size.width - sw / 2, size.height - sw / 2); p.lineTo(size.width / 2, sw / 2); p.close()
                    drawPath(p, Color(o.color), style = Stroke(sw, join = StrokeJoin.Round))
                }
                OverlayKind.INK -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    val pts = o.inkPoints(withRotation = false)
                    if (pts.size >= 4) {
                        val ox = o.cx - o.w / 2; val oy = o.cy - o.h / 2
                        val p = Path(); p.moveTo((pts[0] - ox) * scale, (pts[1] - oy) * scale)
                        var i = 2; while (i + 1 < pts.size) { p.lineTo((pts[i] - ox) * scale, (pts[i + 1] - oy) * scale); i += 2 }
                        drawPath(p, Color(o.color), style = Stroke(o.strokeWidth * scale, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
        if (selected) {
            // resize handle at the bottom-right corner; the top-left corner stays anchored
            Box(
                Modifier.offset(pad + wDp - 2.dp, pad + hDp - 2.dp).size(30.dp).background(Color(0xFFE2C98F), CircleShape)
                    .semantics { contentDescription = "resize" }
                    .pointerInput(o.id) {
                        detectDragGestures(
                            onDragStart = { work = cur.value },
                            onDrag = { ch, d ->
                                ch.consume()
                                val b = work ?: cur.value
                                var nw = (b.w + d.x / sNow.value).coerceAtLeast(8f)
                                var nh = (b.h + d.y / sNow.value).coerceAtLeast(6f)
                                if (b.lockAspect || b.kind == OverlayKind.TEXT) { val f = nw / b.w; nw = b.w * f; nh = b.h * f }
                                val (sx, sy) = rot((nw - b.w) / 2, (nh - b.h) / 2, b.rotation)
                                val fs = if (b.kind == OverlayKind.TEXT) b.fontSize * (nw / b.w) else b.fontSize
                                work = b.copy(w = nw, h = nh, cx = b.cx + sx, cy = b.cy + sy, fontSize = fs)
                                cb.value.onLive(work!!)
                            },
                            onDragEnd = { work?.let { cb.value.onCommit(it) }; work = null },
                            onDragCancel = { work?.let { cb.value.onCommit(it) }; work = null },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.OpenInFull, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
            // 1.4.4 (owner's package): a short stem from the top centre to a round gold rotation handle. Press, hold and
            // drag it around the object's centre like a windshield wiper: free rotation through 360° and beyond in both
            // directions (no slider, no size change, no forced snap); the live angle shows while turning
            var turning by remember { mutableStateOf(false) }
            Canvas(Modifier.offset(pad + wDp / 2 - 1.dp, 34.dp).size(2.dp, (pad - 34.dp).coerceAtLeast(2.dp))) {
                drawRect(Color(0xFFE2C98F))
            }
            Box(
                Modifier.offset(pad + wDp / 2 - 15.dp, 4.dp).size(30.dp).background(Color(0xFFE2C98F), CircleShape)
                    .semantics { contentDescription = "rotate" }
                    .pointerInput(o.id) {
                        // pointer positions are in this (already turned) box: the angle of the finger seen from the
                        // object's centre, relative to "up", is added to the current angle on every move
                        val centre = Offset((pad + wDp / 2 - (pad + wDp / 2 - 15.dp)).toPx(), (pad + hDp / 2 - 4.dp).toPx())
                        detectDragGestures(
                            onDragStart = { work = cur.value; turning = true },
                            onDrag = { ch, _ ->
                                ch.consume()
                                val b = work ?: cur.value
                                val v = ch.position - centre
                                if (v.getDistance() > 4f) {
                                    val delta = Math.toDegrees(kotlin.math.atan2(v.x.toDouble(), -v.y.toDouble())).toFloat()
                                    val r = ((b.rotation + delta) % 360f + 360f) % 360f
                                    work = b.copy(rotation = r); cb.value.onLive(work!!)
                                }
                            },
                            onDragEnd = { turning = false; work?.let { cb.value.onCommit(it) }; work = null },
                            onDragCancel = { turning = false; work?.let { cb.value.onCommit(it) }; work = null },
                        )
                    }.testTag("rotate_handle144"),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.RotateRight, null, tint = Color(0xFF141414), modifier = Modifier.size(18.dp)) }
            if (turning) Text("${(((work ?: o).rotation % 360f + 360f) % 360f).roundToInt()}°", color = Color(0xFFE2C98F),
                fontSize = 12.sp, modifier = Modifier.offset(pad + wDp / 2 + 20.dp, 8.dp)
                    .background(Color(0xFF17171A), androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
            // 1.8.5 (owner 29.12.2026): the three dots of the chosen thing stand at its lower left corner, opposite to the size; a thin light ring keeps them seen on every ground
            // where the lower corner lies beyond the edge of the screen they stand at the upper one
            var under185 by remember(o.id) { mutableStateOf(false) }
            val view185 = androidx.compose.ui.platform.LocalView.current; val foot185 = androidx.compose.foundation.layout.WindowInsets.navigationBars.getBottom(density)
            if (cb.value.menuDots && o.kind != OverlayKind.REDACT) Box(Modifier.offset(pad - 40.dp, pad + hDp - 2.dp).size(42.dp).onGloballyPositioned { under185 = it.localToWindow(androidx.compose.ui.geometry.Offset(it.size.width / 2f, it.size.height.toFloat())).y > view185.height - foot185 })
            if (cb.value.menuDots && o.kind != OverlayKind.REDACT) Box(
                Modifier.offset(pad - 40.dp, if (under185) pad - 40.dp else pad + hDp - 2.dp).size(42.dp).background(Color.White.copy(alpha = .7f), CircleShape).padding(2.dp).background(Color(0xFF101012), CircleShape)
                    .border(2.dp, Color(0xFFE2C98F), CircleShape)
                    .semantics { contentDescription = "menu"; role = androidx.compose.ui.semantics.Role.Button }
                    .clickable { cb.value.onObjectMenu() }.testTag("object_menu_dots"),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.MoreHoriz, null, tint = Color(0xFFE2C98F), modifier = Modifier.size(24.dp)) }
        }
        if (cb.value.glow == o.id) {
            val shine = remember { androidx.compose.animation.core.Animatable(0f) }
            LaunchedEffect(Unit) { repeat(2) { shine.animateTo(1f, androidx.compose.animation.core.tween(260)); shine.animateTo(0f, androidx.compose.animation.core.tween(420)) } }
            Canvas(Modifier.offset(pad - 6.dp, pad - 6.dp).requiredSize(wDp + 12.dp, hDp + 12.dp)) { drawRoundRect(Color(0xFFFFD36B).copy(alpha = shine.value), cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()), style = Stroke(6.dp.toPx())) }
        }
    }
}

/** Selection for an image that already exists in the PDF content: move / resize, written back to its matrix. */
@Composable
private fun NativeImageBox(img: ImageObj, b: RectF2, scale: Float, cb: androidx.compose.runtime.State<PageCallbacks>, page: Bitmap?, pageW: Float, pageH: Float) {
    val sNow = rememberUpdatedState(scale)
    val gold = Color(0xFFE2C98F)
    val density = LocalDensity.current
    val cur = rememberUpdatedState(b)
    val pad = 24.dp
    val padPx = with(density) { pad.toPx() }
    val wDp = with(density) { (b.width * scale).toDp() }
    val hDp = with(density) { (b.height * scale).toDp() }
    // 1.5.9: the drawing goes along with the finger; its white paper is left out, the old place turns pale until it is let go
    val from = img.bounds
    if (page != null && b != from) Canvas(Modifier.requiredSize(with(density) { (pageW * scale).toDp() }, with(density) { (pageH * scale).toDp() }).testTag("native_live159")) {
        val dark = page.width / pageW; val high = page.height / pageH
        drawRect(Color.White.copy(alpha = .78f), Offset(from.left * scale, from.top * scale), androidx.compose.ui.geometry.Size(from.width * scale, from.height * scale))
        val x = (from.left * dark).toInt().coerceIn(0, page.width - 1); val y = (from.top * high).toInt().coerceIn(0, page.height - 1)
        drawImage(page.asImageBitmap(), IntOffset(x, y), androidx.compose.ui.unit.IntSize((from.width * dark).toInt().coerceIn(1, page.width - x), (from.height * high).toInt().coerceIn(1, page.height - y)),
            IntOffset((b.left * scale).roundToInt(), (b.top * scale).roundToInt()), androidx.compose.ui.unit.IntSize((b.width * scale).roundToInt().coerceAtLeast(1), (b.height * scale).roundToInt().coerceAtLeast(1)),
            blendMode = androidx.compose.ui.graphics.BlendMode.Multiply)
    }
    Box(
        Modifier.offset { IntOffset((b.left * scale - padPx).roundToInt(), (b.top * scale - padPx).roundToInt()) }
            .requiredSize(wDp + pad * 2, hDp + pad * 2)
    ) {
        Box(
            Modifier.offset(pad, pad).requiredSize(wDp, hDp).border(1.5.dp, gold)
                .pointerInput(img.opIndex) {
                    detectDragGestures { ch, d ->
                        ch.consume(); val r = cur.value
                        cb.value.onNativeLive(RectF2(r.left + d.x / sNow.value, r.top + d.y / sNow.value, r.right + d.x / sNow.value, r.bottom + d.y / sNow.value))
                    }
                }
        )
        Box(
            Modifier.offset(pad + wDp - 15.dp, pad + hDp - 15.dp).size(30.dp).background(gold, CircleShape)
                .pointerInput(img.opIndex) {
                    detectDragGestures { ch, d ->
                        ch.consume(); val r = cur.value
                        val nw = (r.width + d.x / sNow.value).coerceAtLeast(8f); val nh = r.height * nw / r.width
                        cb.value.onNativeLive(RectF2(r.left, r.top, r.left + nw, r.top + nh))
                    }
                },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.OpenInFull, null, tint = Color(0xFF17130B), modifier = Modifier.size(16.dp)) }
    }
}

/** beta.26 (1.4.2): dark pages always, or together with a dark app theme */
@Composable
internal fun darkPagesNow(): Boolean = io.github.karlagathon.signumpdf.data.Prefs.nightView ||
    (io.github.karlagathon.signumpdf.data.Prefs.darkPagesMode == 1 && io.github.karlagathon.signumpdf.ui.theme.isDarkUi())

/** 1.5.7: warm paper, the same as in Reading */
private val WARM = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(floatArrayOf(
    0.957f, 0f, 0f, 0f, 0f,
    0f, 0.925f, 0f, 0f, 0f,
    0f, 0f, 0.847f, 0f, 0f,
    0f, 0f, 0f, 1f, 0f)))

@Composable
private fun pageFilter157(): androidx.compose.ui.graphics.ColorFilter? = if (darkPagesNow()) NIGHT else if (io.github.karlagathon.signumpdf.data.Prefs.sepia157) WARM else null

/** night view: inverted page colours, slightly softened (paper becomes dark grey, black text light grey) */
private val NIGHT = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(floatArrayOf(
    -0.86f, 0f, 0f, 0f, 235f,
    0f, -0.86f, 0f, 0f, 235f,
    0f, 0f, -0.86f, 0f, 235f,
    0f, 0f, 0f, 1f, 0f,
)))


/**
 * 1.3.7 beta (Master 26 item 08): the colour of the page just around [r] (page points), from the rendered page —
 * the median of samples along a frame 3 pt outside the text. White when the page is not rendered yet.
 */
internal fun pageBackground(bmp: Bitmap?, r: RectF2, geom: PageGeom): Color {
    val b = bmp ?: return Color.White
    if (b.isRecycled || geom.width <= 0f || geom.height <= 0f) return Color.White
    val sx = b.width / geom.width; val sy = b.height / geom.height
    val pad = 3f
    val pts = ArrayList<Pair<Float, Float>>()
    for (i in 0..8) {
        val t = i / 8f
        val x = r.left - pad + (r.width + 2 * pad) * t
        val y = r.top - pad + (r.height + 2 * pad) * t
        pts += x to r.top - pad; pts += x to r.bottom + pad
        pts += r.left - pad to y; pts += r.right + pad to y
    }
    val rs = IntArray(pts.size); val gs = IntArray(pts.size); val bs = IntArray(pts.size)
    pts.forEachIndexed { i, (x, y) ->
        val px = b.getPixel((x * sx).toInt().coerceIn(0, b.width - 1), (y * sy).toInt().coerceIn(0, b.height - 1))
        rs[i] = (px shr 16) and 255; gs[i] = (px shr 8) and 255; bs[i] = px and 255
    }
    rs.sort(); gs.sort(); bs.sort()
    val m = pts.size / 2
    return Color(rs[m], gs[m], bs[m])
}

/** the colour of the text inside [r]: the pixels that differ most from [bg] (top 10 %), averaged; black if unknown */
internal fun pageInk(bmp: Bitmap?, r: RectF2, geom: PageGeom, bg: Color): Color {
    val b = bmp ?: return Color.Black
    if (b.isRecycled || geom.width <= 0f || geom.height <= 0f || r.width <= 0f || r.height <= 0f) return Color.Black
    val sx = b.width / geom.width; val sy = b.height / geom.height
    val br = (bg.red * 255).toInt(); val bgc = (bg.green * 255).toInt(); val bb = (bg.blue * 255).toInt()
    val samples = ArrayList<IntArray>()
    for (j in 0 until 12) for (i in 0 until 40) {
        val x = ((r.left + r.width * (i + 0.5f) / 40) * sx).toInt().coerceIn(0, b.width - 1)
        val y = ((r.top + r.height * (j + 0.5f) / 12) * sy).toInt().coerceIn(0, b.height - 1)
        val px = b.getPixel(x, y)
        val pr = (px shr 16) and 255; val pg = (px shr 8) and 255; val pb = px and 255
        samples += intArrayOf(kotlin.math.abs(pr - br) + kotlin.math.abs(pg - bgc) + kotlin.math.abs(pb - bb), pr, pg, pb)
    }
    samples.sortByDescending { it[0] }
    val top = samples.take((samples.size / 10).coerceAtLeast(1)).filter { it[0] > 60 }
    if (top.isEmpty()) return if (bg.luminance() < 0.4f) Color.White else Color.Black
    return Color(top.sumOf { it[1] } / top.size, top.sumOf { it[2] } / top.size, top.sumOf { it[3] } / top.size)
}

/** 1.6.2: what was added to a page (text, signature, marks), drawn like on the page itself but not to be touched */
@Composable
internal fun Added162(overlays: List<Overlay>, scale: Float) {
    val none = rememberUpdatedState(remember { PageCallbacks(onTap = { _, _, _ -> }, onDoubleTap = { _, _, _, _ -> }, onInk = { _, _ -> }, onSelect = {}, onLive = {}, onCommit = {}, onLiveDropped = {}, onNativeLive = {}) })
    overlays.forEach { o -> androidx.compose.runtime.key(o.id) { OverlayBox(o, scale, false, none, locked = true) } }
}
