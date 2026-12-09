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
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewCarousel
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
import io.github.karlagathon.signumpdf.R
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
enum class ReaderScale { AUTO, WIDTH, PAGE }

internal fun readerPageWidth(viewWidth: Float, viewHeight: Float, aspect: Float, scale: ReaderScale): Float {
    if (!viewWidth.isFinite() || !viewHeight.isFinite() || !aspect.isFinite() ||
        viewWidth <= 0f || viewHeight <= 0f || aspect <= 0f) return 0f
    val fitPage = minOf(viewWidth, viewHeight * aspect)
    return when (scale) {
        ReaderScale.WIDTH -> viewWidth
        ReaderScale.PAGE -> fitPage
        ReaderScale.AUTO -> when {
            aspect >= 1f -> fitPage
            viewWidth > viewHeight -> maxOf(fitPage, viewWidth * .68f)
            else -> viewWidth
        }
    }
}

enum class ReaderTone { ORIGINAL, SEPIA, NIGHT }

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
    var layout by rememberSaveable { mutableStateOf(ReaderPrefs.layout(key)) }
    var scale by rememberSaveable { mutableStateOf(ReaderPrefs.scale(key)) }
    var zoom by rememberSaveable { mutableStateOf(1f) }
    var tone by rememberSaveable { mutableStateOf(ReaderPrefs.tone()) }
    var light by rememberSaveable { mutableStateOf(ReaderPrefs.brightness()) }
    var bars by rememberSaveable { mutableStateOf(true) }
    var panel by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf(Prefs.pagePosition(key).coerceIn(0, count - 1)) }
    fun keepPage(p: Int) { page = p; s.lastPage = p; Prefs.setPagePosition(key, p) }
    BackHandler { if (panel) panel = false else App.back() }

    // The fold follows the gesture directly. Pager settling still obeys Android animation settings.
    val reduceMotion = rememberReducedMotion(panel)
    val animateTurn = layout == ReaderLayout.FLIP && !reduceMotion
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val filter = remember(tone) { toneFilter(tone) }
    val window = androidx.activity.compose.LocalActivity.current?.window
    androidx.compose.runtime.DisposableEffect(window) {
        val before = window?.attributes?.screenBrightness ?: android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        onDispose { window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = before } } }
    }
    // 1.2.6 R02: true full screen while the bars are hidden (status and navigation bars too); back on exit
    LaunchedEffect(window, bars) {
        window?.let { w ->
            val ctl = androidx.core.view.WindowCompat.getInsetsController(w, w.decorView)
            ctl.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (bars) ctl.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) else ctl.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }
    androidx.compose.runtime.DisposableEffect(window) {
        onDispose { window?.let { w -> androidx.core.view.WindowCompat.getInsetsController(w, w.decorView).show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) } }
    }
    LaunchedEffect(window, light) {
        window?.let { w -> w.attributes = w.attributes.apply {
            screenBrightness = if (light >= 0.999f) android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else light } }
    }
    val paper = when (tone) { ReaderTone.ORIGINAL -> Color(0xFF2A2A2A); ReaderTone.SEPIA -> Color(0xFF3B3226); ReaderTone.NIGHT -> Color.Black }

    val density = LocalDensity.current
    Column(Modifier.fillMaxSize().background(paper).windowInsetsPadding(WindowInsets.safeDrawing).testTag("reader")) {
        if (bars) SignumTopBar(s.name, onBack = { App.back() }) {
            IconButton(onClick = { panel = !panel }, modifier = Modifier.testTag("reader_settings")) {
                Icon(Icons.Outlined.AutoStories, stringResource(R.string.reader_settings), tint = if (panel) c.accent else c.text)
            }
        }
        if (bars && panel) Column(Modifier.fillMaxWidth().weight(.75f, fill = false)
            .background(c.surface).verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.reader_scale), color = c.text2)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(ReaderScale.AUTO to R.string.scan_filter_auto, ReaderScale.WIDTH to R.string.reader_fit_width,
                    ReaderScale.PAGE to R.string.reader_full_page).forEach { (mode, label) ->
                    SButton(stringResource(label), { scale = mode; ReaderPrefs.setScale(key, mode) },
                        Modifier.weight(1f).testTag("reader_scale_" + mode.name.lowercase()), selected = scale == mode)
                }
            }
            if (layout != ReaderLayout.VERTICAL && scale != ReaderScale.PAGE) {
                Text(stringResource(R.string.reader_pager_fits), color = c.text2, style = MaterialTheme.typography.bodySmall)
            }
            Text(stringResource(R.string.reader_navigation), color = c.text2)
            // 1.2.6: layouts as 2 x 2 tiles with icons, colours as swatches, a compact brightness slider
            listOf(ReaderLayout.VERTICAL to R.string.reader_vertical, ReaderLayout.SWIPE to R.string.reader_swipe,
                ReaderLayout.DOUBLE to R.string.reader_double, ReaderLayout.FLIP to R.string.reader_flip).chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { (l, label) ->
                        SButton(stringResource(label), { layout = l; ReaderPrefs.setLayout(key, l) }, Modifier.weight(1f).testTag("reader_layout_" + l.name.lowercase()),
                            selected = layout == l, icon = when (l) {
                                ReaderLayout.VERTICAL -> Icons.Outlined.ViewAgenda; ReaderLayout.SWIPE -> Icons.Outlined.ViewCarousel
                                ReaderLayout.DOUBLE -> Icons.Outlined.AutoStories; ReaderLayout.FLIP -> Icons.AutoMirrored.Outlined.MenuBook })
                    }
                }
            }
            if (layout == ReaderLayout.FLIP && reduceMotion) {
                Text(stringResource(R.string.reader_flip_reduced_motion), color = c.text2,
                    style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                listOf(Triple(ReaderTone.ORIGINAL, R.string.reader_original, Color.White), Triple(ReaderTone.SEPIA, R.string.reader_sepia, Color(0xFFE9D9B8)),
                    Triple(ReaderTone.NIGHT, R.string.reader_night, Color(0xFF1C1C1C))).forEach { (t, label, swatch) ->
                    Column(Modifier.clip(RoundedCornerShape(10.dp)).clickable { tone = t; ReaderPrefs.setTone(t) }
                        .semantics { selected = tone == t }.padding(6.dp).testTag("reader_tone_" + t.name.lowercase()),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).background(swatch)
                            .border(if (tone == t) 3.dp else 1.dp, if (tone == t) c.accent else c.separator, androidx.compose.foundation.shape.CircleShape))
                        Text(stringResource(label), color = if (tone == t) c.accent else c.text, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Icon(Icons.Outlined.WbSunny, stringResource(R.string.reader_brightness), tint = c.text, modifier = Modifier.padding(start = 6.dp))
                Slider(light, { light = it; ReaderPrefs.setBrightness(it) }, valueRange = 0.05f..1f, modifier = Modifier.weight(1f).testTag("reader_brightness"),
                    colors = io.github.karlagathon.signumpdf.ui.workspace.sliderColors())
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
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
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            val fingers = ev.changes.count { it.pressed }
                            if (fingers >= 2) {
                                val z = (zoom * ev.calculateZoom()).coerceIn(1f, 4f)
                                movePan(ev.calculatePan(), z); zoom = z
                                ev.changes.forEach { it.consume() }
                            } else if (fingers == 1 && zoom > 1.01f) {
                                movePan(ev.calculatePan(), zoom)
                                ev.changes.forEach { it.consume() }
                            }
                        } while (ev.changes.any { it.pressed })
                        if (zoom < 1.02f) resetZoom()
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { bars = !bars; if (!bars) panel = false },
                        onDoubleTap = { if (zoom > 1.01f) resetZoom() else zoom = 2.5f },
                    )
                }
            val zoomLayer = Modifier.graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = panRelative[0] * boxW; translationY = panRelative[1] * boxH }
            // pages render sharper while zoomed (bounded), not just enlarged
            val sharp = zoom.coerceIn(1f, 2.5f)
            Box(Modifier.fillMaxSize().then(gestures).testTag("reader_zoom")) {
            when (layout) {
                ReaderLayout.VERTICAL -> {
                    val list = rememberLazyListState(page)
                    val paddingPx = with(density) { 16.dp.toPx() }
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
                            list.scrollToItem(index, (list.firstVisibleItemScrollOffset * after / before).toInt())
                        }
                    }
                    LaunchedEffect(list) { snapshotFlow { list.firstVisibleItemIndex }.collect { keepPage(it) } }
                    LazyColumn(Modifier.fillMaxSize().then(zoomLayer), state = list, contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        userScrollEnabled = zoom <= 1.01f) {
                        itemsIndexed(s.geoms) { i, g ->
                            val aspect = (g.width / g.height.coerceAtLeast(1f)).coerceAtLeast(.01f)
                            val width = readerPageWidth(viewportW, viewportH, aspect, scale)
                            if (width > 0f) ReaderPage(renderer, i, g,
                                Modifier.width(with(density) { width.toDp() }).aspectRatio(aspect), filter, sharp)
                        }
                    }
                }
                ReaderLayout.SWIPE, ReaderLayout.DOUBLE, ReaderLayout.FLIP -> {
                    val per = if (layout == ReaderLayout.DOUBLE) 2 else 1
                    val pager = androidx.compose.runtime.key(per) {
                        rememberPagerState(page / per) { (count + per - 1) / per }
                    }
                    LaunchedEffect(pager, per, layout) {
                        snapshotFlow { if (layout == ReaderLayout.FLIP) pager.settledPage else pager.currentPage }
                            .collect { keepPage((it * per).coerceAtMost(count - 1)) }
                    }
                    HorizontalPager(pager, Modifier.fillMaxSize().testTag("reader_pager"), key = { it * per }, userScrollEnabled = zoom <= 1.01f,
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
                        val aspects = geoms.map { it.second.width / it.second.height.coerceAtLeast(1f) }
                        val availW = boxW - 2 * pad - gutter * (geoms.size - 1); val availH = boxH - 2 * pad
                        val hPx = minOf(availH, availW / aspects.sum().coerceAtLeast(0.01f))
                        // 1.2.7: zoom only the spread on screen — a zoomed neighbour grew into view from the side
                        Row(Modifier.fillMaxSize().then(pin).then(if (spread == pager.currentPage) zoomLayer else Modifier), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically) {
                            val dens = LocalDensity.current
                            geoms.forEachIndexed { k, (i, g) ->
                                ReaderPage(renderer, i, g, Modifier.size(with(dens) { (hPx * aspects[k]).toDp() }, with(dens) { hPx.toDp() }), filter, sharp, fold)
                            }
                        }
                    }
                }
            }
            }
            // 1.2.6 R03: real screen brightness for this window only (no system permission); restored when leaving
            if (bars) Text("${page + 1} / $count", color = Color.White, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp).clip(RoundedCornerShape(8.dp))
                    .background(Color(0x99000000)).padding(horizontal = 10.dp, vertical = 4.dp).testTag("reader_counter"))
        }
    }
}

@Composable
private fun rememberReducedMotion(panel: Boolean): Boolean {
    val resolver = LocalContext.current.contentResolver
    val setting = android.provider.Settings.Global.ANIMATOR_DURATION_SCALE
    fun reduced(): Boolean {
        val scale = android.provider.Settings.Global.getFloat(resolver, setting, 1f)
        return scale == 0f || !android.animation.ValueAnimator.areAnimatorsEnabled()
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
private fun ReaderPage(renderer: io.github.karlagathon.signumpdf.pdf.PageRenderer?, index: Int, geom: PageGeom, modifier: Modifier, filter: ColorFilter?, sharp: Float = 1f, fold: Float = 0f) {
    BoxWithConstraints(if (fold == 0f) modifier.background(Color.White) else modifier) {
        // bounded: at most ~3000 px wide even when zoomed (memory)
        val step = if (sharp >= 1.8f) 2f else if (sharp >= 1.3f) 1.5f else 1f
        val wPx = (with(LocalDensity.current) { maxWidth.toPx() } * step).roundToInt().coerceIn(200, 3000)
        var bmp by remember(renderer, index, wPx) { mutableStateOf(renderer?.cachedClosest(index, wPx)) }
        LaunchedEffect(renderer, index, wPx) {
            renderer?.render(index, wPx, (wPx * geom.height / geom.width.coerceAtLeast(1f)).roundToInt())?.let { bmp = it }
        }
        bmp?.let { bitmap ->
            if (fold == 0f) {
                Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, colorFilter = filter)
            } else {
                val paint = remember(filter) {
                    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
                        .apply { colorFilter = filter?.asAndroidColorFilter() }
                }
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val columns = 24
                    val amount = kotlin.math.abs(fold).coerceIn(0f, 1f)
                    val fromLeft = fold > 0
                    val foldWidth = (.28f + .72f * amount)
                    val sheetWidth = (1f - amount).coerceAtLeast(.001f)
                    val vertices = FloatArray((columns + 1) * 4)
                    val shade = IntArray((columns + 1) * 2)
                    for (row in 0..1) for (col in 0..columns) {
                        val fraction = col.toFloat() / columns
                        val u = if (fromLeft) fraction else 1 - fraction
                        val bend = ((u - (1 - foldWidth)) / foldWidth).coerceIn(0f, 1f)
                        val curve = kotlin.math.sin(bend * 1.57f)
                        val x = u * sheetWidth - .18f * 4 * amount * (1 - amount) * curve * curve
                        val lift = .055f * 4 * amount * (1 - amount) * curve
                        val indexInMesh = row * (columns + 1) + col
                        vertices[indexInMesh * 2] = size.width * if (fromLeft) x else 1 - x
                        vertices[indexInMesh * 2 + 1] = size.height * if (row == 0) lift else 1 - lift
                        val light = (255 - 105 * curve * kotlin.math.sin(amount * 3.14f)).roundToInt().coerceIn(0, 255)
                        shade[indexInMesh] = 0xff000000.toInt() or (light * 0x010101)
                    }
                    drawIntoCanvas {
                        it.nativeCanvas.drawBitmapMesh(bitmap, columns, 1, vertices, 0, shade, 0, paint)
                    }
                }
            }
        }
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
    fun layout(doc: String): ReaderLayout = runCatching { ReaderLayout.valueOf(sp.getString("l_" + doc.hashCode(), null) ?: "VERTICAL") }.getOrDefault(ReaderLayout.VERTICAL)
    fun setLayout(doc: String, l: ReaderLayout) { sp.edit().putString("l_" + doc.hashCode(), l.name).apply() }
    fun scale(doc: String): ReaderScale = runCatching {
        ReaderScale.valueOf(sp.getString("scale_" + doc.hashCode(), null) ?: "AUTO")
    }.getOrDefault(ReaderScale.AUTO)
    fun setScale(doc: String, scale: ReaderScale) { sp.edit().putString("scale_" + doc.hashCode(), scale.name).apply() }
    fun tone(): ReaderTone = runCatching { ReaderTone.valueOf(sp.getString("tone", null) ?: "ORIGINAL") }.getOrDefault(ReaderTone.ORIGINAL)
    fun setTone(t: ReaderTone) { sp.edit().putString("tone", t.name).apply() }
    fun brightness(): Float = sp.getFloat("light", 1f)
    fun setBrightness(v: Float) { sp.edit().putFloat("light", v).apply() }
}
