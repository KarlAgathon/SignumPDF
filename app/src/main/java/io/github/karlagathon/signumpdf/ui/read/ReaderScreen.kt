package io.github.karlagathon.signumpdf.ui.read

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.border
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asAndroidColorFilter
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Pageview
import androidx.compose.material.icons.outlined.Search
import io.github.karlagathon.signumpdf.ui.components.Search156
import io.github.karlagathon.signumpdf.ui.components.SearchBar156
import io.github.karlagathon.signumpdf.ui.components.SearchSheet156
import kotlinx.coroutines.flow.first
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.workspace.Dial180
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.pdf.PageGeom
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** How the pages are laid out in reading mode. */
enum class ReaderLayout { VERTICAL, SWIPE, DOUBLE, FLIP }

/** Page colours in reading mode. */
enum class ReaderScale { AUTO, WIDTH, PAGE, MARGINLESS }

/**
 * 1.5.1 (owner 21.12.2026, "Bez margina"): the printed area of a page as fractions (left, top, right, bottom) — the
 * white page margins are cut off for display only, the PDF is not changed. Null when the page looks empty.
 */
internal fun contentBounds151(px: IntArray, w: Int, h: Int): FloatArray? {
    if (w <= 0 || h <= 0 || px.size < w * h) return null
    val cols = IntArray(w); val rows = IntArray(h)
    for (y in 0 until h) for (x in 0 until w) {
        val c = px[y * w + x]
        val lum = (((c shr 16) and 255) * 3 + ((c shr 8) and 255) * 6 + (c and 255)) / 10
        if (lum < 225) { cols[x]++; rows[y]++ }
    }
    val minCol = maxOf(1, h / 300); val minRow = maxOf(1, w / 300)
    val l = cols.indexOfFirst { it >= minCol }; val r = cols.indexOfLast { it >= minCol }
    val t = rows.indexOfFirst { it >= minRow }; val b = rows.indexOfLast { it >= minRow }
    if (l < 0 || t < 0 || r <= l || b <= t) return null
    val padX = w * .012f; val padY = h * .012f
    return floatArrayOf(((l - padX) / w).coerceIn(0f, 1f), ((t - padY) / h).coerceIn(0f, 1f),
        ((r + 1 + padX) / w).coerceIn(0f, 1f), ((b + 1 + padY) / h).coerceIn(0f, 1f))
}

/** The printed area of page [index]; 1.5.7: one letter size for the whole document (see [Trim157]). */
@Composable
private fun rememberCrop151(trim: Trim157, index: Int, on: Boolean): FloatArray? {
    if (!on) return null
    trim.Page(index)
    return if (trim.ready) trim.of(index) else null
}

internal fun readerPageWidth(viewWidth: Float, viewHeight: Float, aspect: Float, scale: ReaderScale): Float {
    if (!viewWidth.isFinite() || !viewHeight.isFinite() || !aspect.isFinite() ||
        viewWidth <= 0f || viewHeight <= 0f || aspect <= 0f) return 0f
    val fitPage = minOf(viewWidth, viewHeight * aspect)
    return when (scale) {
        ReaderScale.WIDTH, ReaderScale.MARGINLESS -> viewWidth
        ReaderScale.PAGE -> fitPage
        ReaderScale.AUTO -> when {
            aspect >= 1f -> fitPage
            viewWidth > viewHeight -> maxOf(fitPage, viewWidth * .68f)
            else -> viewWidth
        }
    }
}

enum class ReaderTone { ORIGINAL, SEPIA, NIGHT }

/** 1.5.1: horizontal pan (share of the view width) that centres the left or right column at zoom [z]. */
internal fun columnPan151(left: Boolean, z: Float): Float = ((if (left) .25f else -.25f) * z).coerceIn(-(z - 1f) / 2f, (z - 1f) / 2f)

/**
 * Next update: reading mode ("book"). Vertical scroll, one page at a time with a swipe, or two pages side by side;
 * original / sepia / night colours; brightness; one tap hides the bars. Page and layout are remembered per document.
 * The document is only shown, never changed.
 */
@Composable
fun ReaderScreen(sessionId: String) {
    val s = Sessions.get(sessionId) ?: run { LaunchedEffect(Unit) { App.back() }; return }
    // 1.2.6 P0 reader sync: pending (unsaved) edits are part of what is read. The snapshot is rebuilt for every new
    // revision (edit, undo, redo, save), its own renderer has its own page cache (nothing stale), and it is closed
    // and deleted when the reader closes or the revision changes. Without pending edits the session renderer is used.
    val ctxR = LocalContext.current
    val revision = s.current
    var snapRenderer by remember { mutableStateOf<io.github.karlagathon.signumpdf.pdf.PageRenderer?>(null) }
    var snapReady by remember(revision) { mutableStateOf(revision.overlays.none { it.kind != io.github.karlagathon.signumpdf.pdf.OverlayKind.REDACT }) }
    androidx.compose.runtime.DisposableEffect(revision) {
        var file: java.io.File? = null
        val job = App.scope.launch {
            val snap = runCatching { s.readerSnapshot(ctxR.applicationContext) }.getOrNull()
            if (snap != null && snap.first === s.current) {
                file = snap.second
                snapRenderer = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { io.github.karlagathon.signumpdf.pdf.PageRenderer(snap.second) }
            }
            snapReady = true
        }
        onDispose {
            job.cancel()
            snapRenderer?.close(); snapRenderer = null
            file?.delete()
        }
    }
    val renderer = if (revision.overlays.none { it.kind != io.github.karlagathon.signumpdf.pdf.OverlayKind.REDACT }) s.renderer else snapRenderer
    val c = LocalSignum.current
    val key = s.sourceUri?.toString() ?: s.id
    val count = s.geoms.size.coerceAtLeast(1)
    // 1.5.1: landscape has its own size choice and starts as "Bez margina"; portrait keeps the previous choice
    val landscape151 = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    // 1.5.8 (owner 23.12.2026): a phone that is turned starts with the large text; another way only once it was chosen lying down
    val phone158 = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp < 600
    // 1.8.2: what was chosen under View comes first; without such a choice everything is as before
    var layout by remember(landscape151) { mutableStateOf(View182.layout(View182.chosen(s), landscape151, phone158) ?: if (landscape151 && phone158 && !s.wayOpened157) ReaderLayout.VERTICAL else ReaderPrefs.layout(key, landscape151)) }
    var viewing by remember { mutableStateOf(false) }
    var scale by remember(landscape151) { mutableStateOf(ReaderPrefs.scale(key, landscape151)) }
    var zoom by rememberSaveable { mutableStateOf(1f) }
    var tone by rememberSaveable { mutableStateOf(ReaderPrefs.tone()) }
    var light by rememberSaveable { mutableStateOf(ReaderPrefs.brightness()) }
    val trim157 = rememberTrim157(renderer, s.geoms, scale == ReaderScale.MARGINLESS, s.lastPage)
    // 1.5.6 (owner 22.12.2026, mockup "Čitanje koraci"): only the page and three small dots; the dots open the row of round icons
    var dots by rememberSaveable { mutableStateOf(true) }
    var options by remember { mutableStateOf(false) }
    var contents by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf(false) }
    val find = remember { Search156() }
    var panel by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf((if (s.sourceUri == null) s.lastPage else Prefs.pagePosition(key)).coerceIn(0, count - 1)) }
    fun keepPage(p: Int) { page = p; s.lastPage = p; Prefs.setPagePosition(key, p); Prefs.setPageCount151(key, count) }
    var jump151 by remember { mutableStateOf<Int?>(null) }
    var goto151 by remember { mutableStateOf(false) }
    // 1.6.8: text can be chosen while reading; the pages' letters are read only for the pages on screen
    val scans = remember(revision) { androidx.compose.runtime.mutableStateMapOf<Int, io.github.karlagathon.signumpdf.pdf.PageScan>() }
    var picked by remember(revision) { mutableStateOf<io.github.karlagathon.signumpdf.ui.workspace.TextSel?>(null) }
    var picking by remember { mutableStateOf(false) }
    var place180 by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }; var note180 by remember { mutableStateOf(false) }; var moving180 by remember { mutableStateOf(false) }
    val scope168 = androidx.compose.runtime.rememberCoroutineScope()
    fun loadScan(i: Int) { if (scans[i] == null) scope168.launch {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { io.github.karlagathon.signumpdf.pdf.PdfEngine.scanPage(revision.rev, i) }.getOrNull() }?.let { scans[i] = it } } }
    val over168: @Composable (Int, PageGeom, FloatArray?) -> Unit = { i, g, crop ->
        io.github.karlagathon.signumpdf.ui.components.LeftToRight180 { Box(Modifier.fillMaxSize()) { Pick168(i, g, crop, scans[i], picked, { loadScan(i) }, { picked = it; options = false }, { picking = it }, { place180 = it },
            added = { x, y -> if (s.info?.canModify != true || picked != null) null else s.current.overlays.lastOrNull { it.page == i && it.kind != io.github.karlagathon.signumpdf.pdf.OverlayKind.REDACT && (io.github.karlagathon.signumpdf.ui.workspace.hitOverlay(it, x, y) || io.github.karlagathon.signumpdf.ui.workspace.hitInk159(it, x, y)) }?.id },
            onAdded = { id -> page = i; Hand185.give(s.id, id); Back180.next = s.id to io.github.karlagathon.signumpdf.ui.Screen.Reader(s.id)
                s.current.overlays.firstOrNull { it.id == id }?.let { o -> Hand168.next = Jump168(s.id, i, o.cx, o.cy) }
                s.lastPage = i; Prefs.setPagePosition(key, i); leaveTo151(s.id, io.github.karlagathon.signumpdf.ui.StartAction.EDIT) }) { App.toast(App.str(R.string.d159_no_text)) } } }
    }
    fun leave(action: io.github.karlagathon.signumpdf.ui.StartAction) { s.lastPage = page; Prefs.setPagePosition(key, page); leaveTo151(s.id, action) }
    BackHandler {
        when { picked != null -> picked = null; find.list -> find.list = false; find.open -> find.close(); options -> options = false; panel -> panel = false; viewing -> viewing = false; else -> if (!View182.close(s)) App.back() }
    }

    // The fold follows the gesture directly. Pager settling still obeys Android animation settings.
    // 1.8.2: a turning page that was chosen under View turns also where the phone has its animations switched off
    val asked182 = View182.chosen(s)?.kind == Kind182.FLIP
    val reduceMotion = rememberReducedMotion(panel) && !asked182
    val animateTurn = layout == ReaderLayout.FLIP && !reduceMotion
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val filter = remember(tone) { toneFilter(tone) }
    val window = androidx.activity.compose.LocalActivity.current?.window
    androidx.compose.runtime.DisposableEffect(window) {
        val before = window?.attributes?.screenBrightness ?: android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        onDispose { window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = before } } }
    }
    // the whole screen while reading: no clock, battery or phone buttons (a swipe from the edge shows them)
    androidx.compose.runtime.DisposableEffect(window) {
        val ctl = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView) }
        ctl?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        val before = window?.attributes?.let { if (android.os.Build.VERSION.SDK_INT >= 28) it.layoutInDisplayCutoutMode else 0 } ?: 0
        fun edge(mode: Int) { if (android.os.Build.VERSION.SDK_INT >= 28) window?.let { w -> w.attributes = w.attributes.also { it.layoutInDisplayCutoutMode = mode } } }
        edge(android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES)
        onDispose { edge(before); ctl?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
    }
    LaunchedEffect(window, light) {
        window?.let { w -> w.attributes = w.attributes.apply {
            screenBrightness = if (light >= 0.999f) android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else light } }
    }
    val paper = when (tone) { ReaderTone.ORIGINAL -> Color(0xFF2A2A2A); ReaderTone.SEPIA -> Color(0xFF3B3226); ReaderTone.NIGHT -> Color.Black }

    val density = LocalDensity.current
    val cutTop = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxSize().background(paper).testTag("reader")) {
        // 1.5.0 (owner 21.12.2026, mockup "Izgled čitanja"): the layout panel is a bottom sheet with drawn cards
        if (panel) androidx.compose.ui.window.Dialog({ panel = false },
            androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Box(Modifier.fillMaxSize().background(Color(0x40000000)).clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { panel = false }) {
                ReaderLookSheet150(scale, tone, light,
                    onScale = { scale = it; ReaderPrefs.setScale(key, it, landscape151) },
                    onTone = { tone = it; ReaderPrefs.setTone(it) }, onLight = { light = it; ReaderPrefs.setBrightness(it) },
                    onHide = { panel = false }, modifier = Modifier.align(Alignment.BottomCenter))
            }
        }
        // the paper goes up to the camera; pages that stand still keep away from it
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).padding(top = if (layout == ReaderLayout.VERTICAL) 0.dp else cutTop).clipToBounds()) {
            // 1.2.6 R01: pinch zoom (fit … 4x) and pan in every layout; while zoomed, one finger pans and pages do not
            // turn; double tap = fit / 2.5x. The zoom is reset when the page or the layout changes.
            var panRelative by rememberSaveable { mutableStateOf(listOf(0f, 0f)) }
            val boxW = constraints.maxWidth.toFloat(); val boxH = constraints.maxHeight.toFloat()
            fun movePan(delta: androidx.compose.ui.geometry.Offset, z: Float) {
                val limit = (z - 1f) / 2f
                panRelative = listOf((panRelative[0] + delta.x / boxW.coerceAtLeast(1f)).coerceIn(-limit, limit),
                    (panRelative[1] + delta.y / boxH.coerceAtLeast(1f)).coerceIn(-limit, limit))
            }
            fun resetZoom() { zoom = 1f; panRelative = listOf(0f, 0f) }
            val gestures = Modifier
                .pointerInput(boxW, boxH) {
                    awaitEachGesture {
                        val start = awaitFirstDown(requireUnconsumed = false)
                        var moved = false
                        do {
                            val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            val fingers = ev.changes.count { it.pressed }
                            if (fingers >= 2) {
                                val z = (zoom * ev.calculateZoom()).coerceIn(1f, 4f)
                                movePan(ev.calculatePan(), z); zoom = z
                                ev.changes.forEach { it.consume() }
                            } else if (fingers == 1 && zoom > 1.01f && !picking && (moved || ev.changes.any { (it.position - start.position).getDistance() > viewConfiguration.touchSlop }.also { moved = it })) {
                                // 1.6.8: a finger that rests may choose a word; only a finger that moves shifts the zoomed page
                                movePan(ev.calculatePan(), zoom)
                                ev.changes.forEach { it.consume() }
                            }
                        } while (ev.changes.any { it.pressed })
                        if (zoom < 1.02f) resetZoom()
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { if (picked != null) picked = null else if (options) options = false else dots = !dots },
                        // 1.5.1 (owner 21.12.2026, "pametni zum"): double tap zooms the half (column) that was tapped to the
                        // full width; a double tap on the other half moves to that column, on the same half returns to fit
                        onDoubleTap = { at ->
                            val z = 2f
                            val left = at.x < boxW / 2f
                            val target = columnPan151(left, z)
                            if (zoom > 1.01f && kotlin.math.abs(panRelative[0] - target) < .05f) resetZoom()
                            else {
                                zoom = z
                                val ty = ((at.y - boxH / 2f) * (1f - z) / boxH.coerceAtLeast(1f)).coerceIn(-(z - 1f) / 2f, (z - 1f) / 2f)
                                panRelative = listOf(target, if (zoom > 1.01f && panRelative[1] != 0f) panRelative[1] else ty)
                            }
                        },
                    )
                }
            val zoomLayer = Modifier.graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = panRelative[0] * boxW; translationY = panRelative[1] * boxH }
            // pages render sharper while zoomed (bounded), not just enlarged
            val sharp = zoom.coerceIn(1f, 2.5f)
            Box(Modifier.fillMaxSize().then(gestures).testTag("reader_zoom")) {
            when (layout) {
                ReaderLayout.VERTICAL -> {
                    val list = rememberLazyListState(page)
                    LaunchedEffect(list.isScrollInProgress) { moving180 = list.isScrollInProgress }
                    val paddingPx = with(density) { (if (scale == ReaderScale.MARGINLESS) 20.dp else 16.dp).toPx() }
                    val viewportW = boxW - paddingPx
                    val viewportH = boxH - paddingPx
                    var previousSizing by remember { mutableStateOf(Triple(viewportW, viewportH, scale)) }
                    LaunchedEffect(viewportW, viewportH, scale) {
                        val (oldW, oldH, oldScale) = previousSizing
                        if (viewportW <= 0 || viewportH <= 0) return@LaunchedEffect
                        val index = list.firstVisibleItemIndex
                        val aspect = s.geoms[index].width / s.geoms[index].height.coerceAtLeast(1f)
                        val before = readerPageWidth(oldW, oldH, aspect, oldScale)
                        val after = readerPageWidth(viewportW, viewportH, aspect, scale)
                        previousSizing = Triple(viewportW, viewportH, scale)
                        if (before > 0f && after > 0f && before != after) {
                            // never while the list is just being laid out (turning the phone)
                            androidx.compose.runtime.withFrameNanos { }
                            list.scrollToItem(index, (list.firstVisibleItemScrollOffset * after / before).toInt())
                        }
                    }
                    LaunchedEffect(list) { snapshotFlow { list.firstVisibleItemIndex }.collect { keepPage(it) } }
                    LaunchedEffect(jump151) { jump151?.let { list.scrollToItem(it.coerceIn(0, count - 1)); jump151 = null } }
                    // a found place stands in the upper third of the screen
                    LaunchedEffect(find.jump) {
                        val h = find.current ?: return@LaunchedEffect
                        if (find.jump == 0) return@LaunchedEffect
                        list.scrollToItem(h.page.coerceIn(0, count - 1))
                        val box = kotlinx.coroutines.withTimeoutOrNull(6000) { snapshotFlow { find.place(h) }.first { it != null } } ?: return@LaunchedEffect
                        val g = s.geoms.getOrNull(h.page) ?: return@LaunchedEffect
                        repeat(2) { androidx.compose.runtime.withFrameNanos { } }
                        val size = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == h.page }?.size ?: return@LaunchedEffect
                        list.scrollToItem(h.page, ((box.top + box.bottom) / 2 / g.height.coerceAtLeast(1f) * size - boxH * .33f).toInt().coerceAtLeast(0))
                    }
                    val gap182 = View182.gap
                    LazyColumn(Modifier.fillMaxSize().then(zoomLayer), state = list, contentPadding = (if (scale == ReaderScale.MARGINLESS) 10.dp else 8.dp).let { PaddingValues(start = it, end = it, top = it + cutTop, bottom = it) },
                        verticalArrangement = Arrangement.spacedBy(room182(gap182, count)), horizontalAlignment = Alignment.CenterHorizontally,
                        userScrollEnabled = zoom <= 1.01f) {
                        itemsIndexed(s.geoms) { i, g ->
                            val crop = rememberCrop151(trim157, i, scale == ReaderScale.MARGINLESS)
                            val cw = crop?.let { (it[2] - it[0]).coerceAtLeast(.05f) } ?: 1f
                            val ch = crop?.let { (it[3] - it[1]).coerceAtLeast(.05f) } ?: 1f
                            val aspect = ((g.width * cw) / (g.height * ch).coerceAtLeast(1f)).coerceAtLeast(.01f)
                            val width = readerPageWidth(viewportW, viewportH, aspect, scale)
                            if (width > 0f) Box {
                                if (gap182 && i + 1 < count) Gap182(i + 2, count, room182(true, count))
                                ReaderPage(renderer, i, g, Modifier.width(with(density) { width.toDp() }).aspectRatio(aspect), filter, sharp, crop = crop, marks = find.marks(i), over = { over168(i, g, crop) })
                            }
                        }
                    }
                }
                ReaderLayout.SWIPE, ReaderLayout.DOUBLE, ReaderLayout.FLIP -> {
                    val per = if (layout == ReaderLayout.DOUBLE) 2 else 1
                    val pager = androidx.compose.runtime.key(per) {
                        rememberPagerState(page / per) { (count + per - 1) / per }
                    }
                    LaunchedEffect(jump151) { jump151?.let { pager.scrollToPage((it.coerceIn(0, count - 1)) / per); jump151 = null } }
                    LaunchedEffect(find.jump) { if (find.jump > 0) find.current?.let { pager.scrollToPage(it.page.coerceIn(0, count - 1) / per) } }
                    LaunchedEffect(pager, per, layout) {
                        snapshotFlow { if (layout == ReaderLayout.FLIP) pager.settledPage else pager.currentPage }
                            .collect { keepPage((it * per).coerceAtMost(count - 1)) }
                    }
                    HorizontalPager(pager, Modifier.fillMaxSize().testTag("reader_pager"), key = { it * per }, userScrollEnabled = zoom <= 1.01f,
                        // a quarter of the way is enough to turn the page
                        flingBehavior = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(pager, snapPositionalThreshold = .25f).let { f -> if (asked182) remember(f) { Turn182(f) } else f },
                        beyondViewportPageCount = 1) { spread ->
                        val turningFrom = pager.settledPage
                        val drag = (pager.currentPage - turningFrom) + pager.currentPageOffsetFraction
                        val incoming = turningFrom + if (drag < 0f) -1 else 1
                        val departing = spread == turningFrom
                        val pin = if (animateTurn) Modifier
                            .zIndex(if (departing) 1f else 0f)
                            .graphicsLayer {
                                val offset = (pager.currentPage - spread) + pager.currentPageOffsetFraction
                                translationX = direction * offset * size.width
                                alpha = if (departing || (spread == incoming && drag != 0f)) 1f else 0f
                            } else Modifier
                        val fold = if (animateTurn && departing) drag * direction else 0f
                        // 1.2.6 R02: the pages of a spread sit side by side as one unit (4 dp gutter), as large as fits
                        val geoms = (0 until per).mapNotNull { k -> s.geoms.getOrNull(spread * per + k)?.let { spread * per + k to it } }
                        val gutter = with(LocalDensity.current) { 4.dp.toPx() }
                        val pad = with(LocalDensity.current) { 6.dp.toPx() }
                        // 1.5.1: "Bez margina" page by page too — the printed area of each page fills the spread
                        val crops = geoms.map { (i, g) -> rememberCrop151(trim157, i, scale == ReaderScale.MARGINLESS) }
                        val aspects = geoms.mapIndexed { k, (_, g) ->
                            val cr = crops[k]
                            val cw = cr?.let { (it[2] - it[0]).coerceAtLeast(.05f) } ?: 1f
                            val ch = cr?.let { (it[3] - it[1]).coerceAtLeast(.05f) } ?: 1f
                            (g.width * cw) / (g.height * ch).coerceAtLeast(1f)
                        }
                        val availW = boxW - 2 * pad - gutter * (geoms.size - 1); val availH = boxH - 2 * pad
                        val hPx = minOf(availH, availW / aspects.sum().coerceAtLeast(0.01f))
                        // 1.5.8: page by page lying down: the page is as wide as the screen and scrolls, instead of a small whole page
                        if (layout == ReaderLayout.SWIPE && boxW > boxH && scale != ReaderScale.PAGE && aspects.isNotEmpty()) {
                            val (i, g) = geoms[0]; val crop = crops[0]
                            val wide = readerPageWidth(availW, availH, aspects[0].coerceAtLeast(.01f), scale); val tall = wide / aspects[0].coerceAtLeast(.01f)
                            if (tall > availH + 1f) {
                                val down = androidx.compose.foundation.rememberScrollState()
                                LaunchedEffect(find.jump) {
                                    val h = find.current?.takeIf { find.jump > 0 && it.page == i } ?: return@LaunchedEffect
                                    val box = kotlinx.coroutines.withTimeoutOrNull(6000) { snapshotFlow { find.place(h) }.first { it != null } } ?: return@LaunchedEffect
                                    val top = crop?.get(1) ?: 0f; val part = ((crop?.get(3) ?: 1f) - top).coerceAtLeast(.05f)
                                    down.scrollTo((((box.top + box.bottom) / 2 / g.height.coerceAtLeast(1f) - top) / part * tall - boxH * .33f).toInt().coerceAtLeast(0))
                                }
                                Box(Modifier.fillMaxSize().then(if (spread == pager.currentPage) zoomLayer else Modifier).verticalScroll(down, enabled = zoom <= 1.01f).testTag("reader_tall158"),
                                    contentAlignment = Alignment.TopCenter) {
                                    val dens = LocalDensity.current
                                    ReaderPage(renderer, i, g, Modifier.padding(vertical = 6.dp).size(with(dens) { wide.toDp() }, with(dens) { tall.toDp() }), filter, sharp, crop = crop, marks = find.marks(i), over = { over168(i, g, crop) })
                                }
                                return@HorizontalPager
                            }
                        }
                        // 1.2.7: zoom only the spread on screen — a zoomed neighbour grew into view from the side
                        Row(Modifier.fillMaxSize().then(pin).then(if (spread == pager.currentPage) zoomLayer else Modifier), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically) {
                            val dens = LocalDensity.current
                            geoms.forEachIndexed { k, (i, g) ->
                                ReaderPage(renderer, i, g, Modifier.size(with(dens) { (hPx * aspects[k]).toDp() }, with(dens) { hPx.toDp() }), filter, sharp, fold,
                                    crop = crops[k], marks = if (fold == 0f) find.marks(i) else emptyList(), over = { over168(i, g, crops[k]) })
                            }
                        }
                    }
                }
            }
            }
            // 1.2.6 R03: real screen brightness for this window only (no system permission); restored when leaving
        }
        var outline by remember(s.current.rev) { mutableStateOf(emptyList<io.github.karlagathon.signumpdf.ui.components.Chapter156>()) }
        LaunchedEffect(s.current.rev) {
            outline = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { io.github.karlagathon.signumpdf.ui.components.Chapters156.of(io.github.karlagathon.signumpdf.pdf.PdfTools.outline(s.current.rev)) }.getOrDefault(emptyList())
            }
        }
        val added = remember(s.current) { s.current.overlays.filter { it.kind == io.github.karlagathon.signumpdf.pdf.OverlayKind.TEXT && it.text.isNotBlank() }.map {
            io.github.karlagathon.signumpdf.pdf.Extra156(it.page, it.text, io.github.karlagathon.signumpdf.pdf.RectF2(it.cx - it.w / 2, it.cy - it.h / 2, it.cx + it.w / 2, it.cy + it.h / 2), io.github.karlagathon.signumpdf.pdf.SearchSource.ADDED_TEXT) } }
        if (find.open) {
            find.Work(s.current.rev, count, added) { page..minOf(count - 1, page + 2) }
            SearchBar156(find.query, find.at, find.total, { find.query = it }, { find.step(it) }, { find.list = true }) { find.close() }
            if (find.list) SearchSheet156(find.query, find.hits, find.at, find.options, { find.options = it }, onPick = { find.pick(it); find.list = false }, onDismiss = { find.list = false })
        }
        if (dots && !options && !panel && !viewing && picked == null) Box(Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.displayCutout).padding(end = 10.dp, bottom = 12.dp)) {
            Dots154(if (count <= 1) 1f else (page + 1f) / count, { options = true }) }
        if (dots && !options && !panel && !viewing && picked == null && !find.open && !contents && !notes && !goto151) PageNo185(s, page, count, Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.displayCutout).padding(end = 74.dp, bottom = 14.dp)) { goto151 = true }
        // 1.8.0: the same four icons as in the document, in every way of reading; afterwards the user is back on this page
        fun back180() { io.github.karlagathon.signumpdf.ui.read.Back180.next = s.id to io.github.karlagathon.signumpdf.ui.Screen.Reader(s.id) }
        fun hand(action: io.github.karlagathon.signumpdf.ui.StartAction, back: io.github.karlagathon.signumpdf.ui.Screen?) {
            val t = picked ?: return; val sc = scans[t.page] ?: return; val n = t.norm()
            val a = sc.chars.getOrNull(n.a)?.box ?: return; val b = sc.chars.getOrNull(n.b)?.box ?: return
            Hand168.next = Jump168(s.id, n.page, (a.left + a.right) / 2, (a.top + a.bottom) / 2, (b.left + b.right) / 2, (b.top + b.bottom) / 2, true, back)
            picked = null; page = n.page; leave(action)
        }
        if (dots && !options && !panel && !viewing && !find.open && !contents && !notes && !goto151 && Prefs.dial179 && s.info?.canModify == true) Dial180(listOf(
            io.github.karlagathon.signumpdf.ui.workspace.Key180("plus", Icons.Outlined.Add, stringResource(R.string.insert)),
            io.github.karlagathon.signumpdf.ui.workspace.Key180("text", Icons.Outlined.TextFields, stringResource(R.string.text), lit = picked != null, why = R.string.m180_first_text, tag = "dock144_text"),
            io.github.karlagathon.signumpdf.ui.workspace.Key180("shapes", Icons.Outlined.Category, stringResource(R.string.mk_shapes), tag = "dock144_shapes"),
            io.github.karlagathon.signumpdf.ui.workspace.Key180("move", Icons.Outlined.OpenWith, stringResource(R.string.dp_move), lit = picked != null, why = R.string.m180_first_move, tag = "dock144_move")), faint = picking) { k ->
            back180(); if (picked != null && (k == "text" || k == "move")) { Hand180.move = k == "move"; hand(io.github.karlagathon.signumpdf.ui.StartAction.EDIT, null) } else leave(dial179(k)) }
        if (viewing && !options && !panel) ViewSheet182(s, Kind182.of(layout), { k ->
            viewing = false; View182.pick(s, k, landscape151); s.lastPage = page; Prefs.setPagePosition(key, page)
            when (k) { Kind182.SCROLL -> { View182.opened(s, null); leave(io.github.karlagathon.signumpdf.ui.StartAction.NONE) }
                Kind182.SMART -> View182.go(s, io.github.karlagathon.signumpdf.ui.Screen.SmartRead(s.id))
                else -> { View182.opened(s, io.github.karlagathon.signumpdf.ui.Screen.Reader(s.id)); layout = View182.layout(Pick182(k, landscape151), landscape151, phone158) ?: layout } } }, { viewing = false })
        PageTag180(page, count, s, !dots && !options && !panel && !viewing && picked == null && !find.open && !contents && !notes, moving180) { goto151 = true }
        if (options) {
            fun opt(key: String, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, run: () -> Unit) = Option154(key, icon, label) { options = false; run() }
            OptionsRow154(s, listOf(
                opt("goto", io.github.karlagathon.signumpdf.ui.components.Icons183.Page, stringResource(R.string.w160_page)) { goto151 = true },
                opt("contents", Icons.AutoMirrored.Outlined.List, stringResource(R.string.d154_contents)) { contents = true },
                opt("notes", io.github.karlagathon.signumpdf.ui.components.Icons153.Note, stringResource(R.string.d153_fan_notes)) { notes = true },
                opt("search", Icons.Outlined.Search, stringResource(R.string.search)) { find.start(page) },
                opt("view", Icons.Outlined.ViewDay, stringResource(R.string.v182_view)) { viewing = true },
                opt("look", Icons.Outlined.FormatSize, stringResource(R.string.sr_look)) { panel = true },
                opt("aloud", Icons.AutoMirrored.Outlined.VolumeUp, stringResource(R.string.d154_aloud)) { s.lastPage = page; App.go(io.github.karlagathon.signumpdf.ui.Screen.SmartRead(s.id, autoPlay = true)) },
                opt("magnifier", Icons.Outlined.ZoomIn, stringResource(R.string.d159_lens)) {
                    val g = s.geoms.getOrNull(page)
                    if (g != null) { Hand168.next = Jump168(s.id, page, g.width / 2, g.height * .3f, back = io.github.karlagathon.signumpdf.ui.Screen.Reader(s.id)); leave(io.github.karlagathon.signumpdf.ui.StartAction.LENS) } },
                opt("smart", Icons.Outlined.AutoStories, stringResource(R.string.w160_smart)) { s.lastPage = page; App.go(io.github.karlagathon.signumpdf.ui.Screen.SmartRead(s.id)) },
                opt("night", if (tone == ReaderTone.NIGHT) Icons.Outlined.LightMode else Icons.Outlined.DarkMode, stringResource(if (tone == ReaderTone.NIGHT) R.string.reader_original else R.string.reader_night)) {
                    tone = if (tone == ReaderTone.NIGHT) ReaderTone.ORIGINAL else ReaderTone.NIGHT; ReaderPrefs.setTone(tone) }), leave = { if (it != io.github.karlagathon.signumpdf.ui.StartAction.DIAL_TOOLS) back180(); leave(it) }) { options = false }
        }
        // 1.8.0: right beside the chosen words: Highlight, Underline, Strike, Note, Copy
        val t168 = picked; val sc168 = t168?.let { scans[it.page] }
        if (t168 != null && sc168 != null && !picking && !options) {
            val n = t168.norm()
            fun write(t: io.github.karlagathon.signumpdf.ui.components.MarkTool154, comment: String?) {
                val lines = io.github.karlagathon.signumpdf.ui.workspace.selectionLines(sc168, n); val look = io.github.karlagathon.signumpdf.ui.components.MarkStyles156.of(t.type)
                picked = null
                App.scope.launch { runCatching { s.commitNative(access = io.github.karlagathon.signumpdf.data.DocumentAccess.ANNOTATE) { a, b ->
                    io.github.karlagathon.signumpdf.pdf.PdfTools.addMarkup(a, b, n.page, lines, t.type, look.argb, comment, width = look.width, opacity = look.opacity) } }.onFailure { App.fail(it) } }
            }
            if (!note180) QuickMarks180(place180, t168, onCopy = {
                if (s.info?.canCopy == false) App.toast(App.str(R.string.restricted_text)) else {
                    ctxR.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("text", io.github.karlagathon.signumpdf.ui.workspace.selectionText(sc168, n)))
                    App.toast(App.str(R.string.copied)); picked = null } }) { t ->
                if (s.info?.canAnnotate != true) App.toast(App.str(R.string.restricted_text)) else if (t == io.github.karlagathon.signumpdf.ui.components.MarkTool154.NOTE) note180 = true else write(t, null) }
            if (note180) { var text by remember { mutableStateOf("") }
                io.github.karlagathon.signumpdf.ui.components.SignumDialog(stringResource(R.string.note), { note180 = false }, stringResource(R.string.apply), { note180 = false; write(io.github.karlagathon.signumpdf.ui.components.MarkTool154.NOTE, text) }, confirmEnabled = text.isNotBlank()) {
                    io.github.karlagathon.signumpdf.ui.components.STextField(text, { text = it }, stringResource(R.string.comment), singleLine = false) } }
        }
        if (contents) io.github.karlagathon.signumpdf.ui.components.ContentsSheet156(outline, page, count, onPage = { jump151 = it }, onChapter = { contents = false; jump151 = it.page },
            onSearch = { contents = false; find.start(page) }) { contents = false }
        if (notes) io.github.karlagathon.signumpdf.ui.workspace.NotesSheet154(s, { notes = false }, onAdd = { notes = false; leave(io.github.karlagathon.signumpdf.ui.StartAction.MARK) }, onPick = { n -> notes = false; jump151 = n.page })
        if (goto151) io.github.karlagathon.signumpdf.ui.workspace.GoToSheet150(page + 1, count, thumb = { i, m ->
            s.geoms.getOrNull(i)?.let { g -> ReaderPage(renderer, i, g, m.aspectRatio((g.width / g.height.coerceAtLeast(1f)).coerceIn(.3f, 3f)), null) }
        }, onGo = { p -> s.sourceUri?.let { u -> io.github.karlagathon.signumpdf.data.Prefs.setLastRead152(u.toString(), page + 1) }; goto151 = false; jump151 = p - 1 },
            // the reader has no overview or bookmark list of its own: those tiles are not shown here (before, they only closed the sheet)
            onOverview = null, onBookmarks = null,
            lastRead = s.sourceUri?.let { u -> io.github.karlagathon.signumpdf.data.Prefs.lastRead152(u.toString()) },
            onDismiss = { goto151 = false })
    }
}

@Composable
internal fun rememberReducedMotion(panel: Boolean): Boolean {
    val resolver = LocalContext.current.contentResolver
    val setting = android.provider.Settings.Global.ANIMATOR_DURATION_SCALE
    fun reduced(): Boolean {
        val scale = android.provider.Settings.Global.getFloat(resolver, setting, 1f)
        // 1.5.6: only the setting of the phone counts; battery saving must not take the page turning away
        return scale == 0f
    }
    var result by remember(resolver) { mutableStateOf(reduced()) }
    LaunchedEffect(resolver, panel) { result = reduced() }
    androidx.compose.runtime.DisposableEffect(resolver) {
        val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { result = reduced() }
        }
        resolver.registerContentObserver(android.provider.Settings.Global.getUriFor(setting), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return result
}

@Composable
private fun ReaderPage(renderer: io.github.karlagathon.signumpdf.pdf.PageRenderer?, index: Int, geom: PageGeom, modifier: Modifier, filter: ColorFilter?, sharp: Float = 1f, fold: Float = 0f, crop: FloatArray? = null,
                       marks: List<Pair<io.github.karlagathon.signumpdf.pdf.RectF2, Boolean>> = emptyList(),
                       over: (@Composable () -> Unit)? = null) {
    BoxWithConstraints(if (fold == 0f) modifier.background(Color.White) else modifier) {
        // bounded: at most ~3000 px wide even when zoomed (memory); with "Bez margina" the whole page is rendered
        // wider so the printed part fills the box
        val step = if (sharp >= 1.8f) 2f else if (sharp >= 1.3f) 1.5f else 1f
        val cropW = crop?.let { (it[2] - it[0]).coerceAtLeast(.05f) } ?: 1f
        val wPx = (with(LocalDensity.current) { maxWidth.toPx() } * step / cropW).roundToInt().coerceIn(200, 3000)
        var bmp by remember(renderer, index, wPx) { mutableStateOf(renderer?.cachedClosest(index, wPx)) }
        LaunchedEffect(renderer, index, wPx) {
            renderer?.render(index, wPx, (wPx * geom.height / geom.width.coerceAtLeast(1f)).roundToInt())?.let { bmp = it }
        }
        bmp?.let { bitmap ->
            if (crop != null && fold == 0f) {
                val img = remember(bitmap) { bitmap.asImageBitmap() }
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val sx = (crop[0] * img.width).roundToInt(); val sy = (crop[1] * img.height).roundToInt()
                    val sw = ((crop[2] - crop[0]) * img.width).roundToInt().coerceAtLeast(1)
                    val sh = ((crop[3] - crop[1]) * img.height).roundToInt().coerceAtLeast(1)
                    drawImage(img, androidx.compose.ui.unit.IntOffset(sx, sy), androidx.compose.ui.unit.IntSize(sw, sh),
                        dstSize = androidx.compose.ui.unit.IntSize(size.width.roundToInt(), size.height.roundToInt()), colorFilter = filter)
                }
            } else if (fold == 0f) {
                Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, colorFilter = filter)
            } else {
                val paint = remember(filter) {
                    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
                        .apply { colorFilter = filter?.asAndroidColorFilter() }
                }
                // "Bez margina": the sheet shows the same printed part as the page did
                val part = remember(bitmap, crop) { crop?.let { c -> runCatching {
                    val x = (c[0] * bitmap.width).roundToInt().coerceIn(0, bitmap.width - 1); val y = (c[1] * bitmap.height).roundToInt().coerceIn(0, bitmap.height - 1)
                    android.graphics.Bitmap.createBitmap(bitmap, x, y, ((c[2] - c[0]) * bitmap.width).roundToInt().coerceIn(1, bitmap.width - x), ((c[3] - c[1]) * bitmap.height).roundToInt().coerceIn(1, bitmap.height - y))
                }.getOrNull() } ?: bitmap }
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize().testTag("reader_turning156")) { foldedSheet156(part, fold, paint) }
            }
        }
        // larger than its picture can be: the part on the screen at its real size
        val full157 = (with(LocalDensity.current) { maxWidth.toPx() } / cropW).roundToInt()
        if (fold == 0f && full157 > 3050) { val fh = (full157 * geom.height / geom.width.coerceAtLeast(1f)).roundToInt(); val l = crop?.get(0) ?: 0f; val tp = crop?.get(1) ?: 0f
            io.github.karlagathon.signumpdf.ui.components.Sharp157(renderer, index, full157, fh, -l * full157, -tp * fh, (l * full157).toInt(), ((crop?.get(2) ?: 1f) * full157).toInt(), filter) }
        // found places: gold = the one that is shown
        if (marks.isNotEmpty() && fold == 0f) androidx.compose.foundation.Canvas(Modifier.fillMaxSize().testTag("reader_found_$index")) {
            val l = (crop?.get(0) ?: 0f) * geom.width; val tp = (crop?.get(1) ?: 0f) * geom.height
            val kx = size.width / (((crop?.get(2) ?: 1f) - (crop?.get(0) ?: 0f)) * geom.width).coerceAtLeast(1f)
            val ky = size.height / (((crop?.get(3) ?: 1f) - (crop?.get(1) ?: 0f)) * geom.height).coerceAtLeast(1f)
            marks.forEach { (b, on) ->
                val at = androidx.compose.ui.geometry.Offset((b.left - l) * kx - 2f, (b.top - tp) * ky - 1f); val sz = androidx.compose.ui.geometry.Size(b.width * kx + 4f, b.height * ky + 2f)
                val r = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                drawRoundRect(if (on) Color(0xFFE0A92E).copy(alpha = .55f) else Color(0xFFC7AA72).copy(alpha = .32f), at, sz, r)
                if (on) drawRoundRect(Color(0xFF7A5A12), at, sz, r, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
            }
        }
        if (fold == 0f) over?.invoke()
    }
}

private fun toneFilter(t: ReaderTone): ColorFilter? = when (t) {
    ReaderTone.ORIGINAL -> null
    ReaderTone.SEPIA -> ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        0.393f, 0.769f, 0.189f, 0f, 0f,
        0.349f, 0.686f, 0.168f, 0f, 0f,
        0.272f, 0.534f, 0.131f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f)).apply { /* sepia */ })
    // night: inverted, slightly warm so white text on black is easy on the eyes
    ReaderTone.NIGHT -> ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        -0.85f, 0f, 0f, 0f, 225f,
        0f, -0.85f, 0f, 0f, 215f,
        0f, 0f, -0.85f, 0f, 200f,
        0f, 0f, 0f, 1f, 0f)))
}

/** Reading-mode settings: layout per document, colours and brightness for all documents. */
object ReaderPrefs {
    private val sp get() = App.appCtx.getSharedPreferences("reader", android.content.Context.MODE_PRIVATE)
    /** 1.5.6: upright the pages turn like in a book; lying down a whole page would be too small to read, so there it scrolls until something else is chosen */
    fun layout(doc: String, landscape: Boolean = false): ReaderLayout {
        val k = if (landscape) "lL_" else "l_"; val fallback = if (landscape) ReaderLayout.VERTICAL else ReaderLayout.FLIP
        return (sp.getString(k + doc.hashCode(), null) ?: sp.getString(k + "last156", null))?.let { v -> ReaderLayout.entries.firstOrNull { it.name == v } } ?: fallback
    }
    fun setLayout(doc: String, l: ReaderLayout, landscape: Boolean = false) { val k = if (landscape) "lL_" else "l_"; sp.edit().putString(k + doc.hashCode(), l.name).putString(k + "last156", l.name).apply() }
    /** Smart Read has its own way of reading, upright and lying down apart */
    fun smart(lying: Boolean): ReaderLayout = sp.getString("smart157_$lying", null)?.let { v -> ReaderLayout.entries.firstOrNull { it.name == v } } ?: ReaderLayout.FLIP
    fun setSmart(l: ReaderLayout, lying: Boolean) { sp.edit().putString("smart157_$lying", l.name).apply() }
    fun scale(doc: String, landscape: Boolean = false): ReaderScale = runCatching {
        val fallback = if (landscape) "MARGINLESS" else "AUTO"
        ReaderScale.valueOf(sp.getString((if (landscape) "scaleL_" else "scale_") + doc.hashCode(), null) ?: fallback)
    }.getOrDefault(if (landscape) ReaderScale.MARGINLESS else ReaderScale.AUTO)
    fun setScale(doc: String, scale: ReaderScale, landscape: Boolean = false) {
        sp.edit().putString((if (landscape) "scaleL_" else "scale_") + doc.hashCode(), scale.name).apply()
    }
    fun tone(): ReaderTone = runCatching { ReaderTone.valueOf(sp.getString("tone", null) ?: "ORIGINAL") }.getOrDefault(ReaderTone.ORIGINAL)
    fun setTone(t: ReaderTone) { sp.edit().putString("tone", t.name).apply() }
    fun brightness(): Float = sp.getFloat("light", 1f)
    fun setBrightness(v: Float) { sp.edit().putFloat("light", v).apply() }
}
