package io.github.karlagathon.signumpdf.ui.read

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
enum class ReaderLayout { VERTICAL, SWIPE, DOUBLE }

/** Page colours in reading mode. */
enum class ReaderTone { ORIGINAL, SEPIA, NIGHT }

/**
 * Next update: reading mode ("book"). Vertical scroll, one page at a time with a swipe, or two pages side by side;
 * original / sepia / night colours; brightness; one tap hides the bars. Page and layout are remembered per document.
 * The document is only shown, never changed.
 */
@Composable
fun ReaderScreen(sessionId: String) {
    val s = Sessions.get(sessionId) ?: run { LaunchedEffect(Unit) { App.back() }; return }
    val c = LocalSignum.current
    val key = s.sourceUri?.toString() ?: s.id
    val count = s.geoms.size.coerceAtLeast(1)
    var layout by rememberSaveable { mutableStateOf(ReaderPrefs.layout(key)) }
    var tone by rememberSaveable { mutableStateOf(ReaderPrefs.tone()) }
    var light by rememberSaveable { mutableStateOf(ReaderPrefs.brightness()) }
    var bars by rememberSaveable { mutableStateOf(true) }
    var panel by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf(Prefs.pagePosition(key).coerceIn(0, count - 1)) }
    fun keepPage(p: Int) { page = p; s.lastPage = p; Prefs.setPagePosition(key, p) }
    BackHandler { if (panel) panel = false else App.back() }

    val filter = remember(tone) { toneFilter(tone) }
    val paper = when (tone) { ReaderTone.ORIGINAL -> Color(0xFF2A2A2A); ReaderTone.SEPIA -> Color(0xFF3B3226); ReaderTone.NIGHT -> Color.Black }

    Column(Modifier.fillMaxSize().background(paper).windowInsetsPadding(WindowInsets.safeDrawing).testTag("reader")) {
        if (bars) SignumTopBar(s.name, onBack = { App.back() }) {
            IconButton(onClick = { panel = !panel }, modifier = Modifier.testTag("reader_settings")) {
                Icon(Icons.Outlined.AutoStories, stringResource(R.string.reader_settings), tint = if (panel) c.accent else c.text)
            }
        }
        if (bars && panel) Column(Modifier.fillMaxWidth().background(c.surface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(ReaderLayout.VERTICAL to R.string.reader_vertical, ReaderLayout.SWIPE to R.string.reader_swipe,
                    ReaderLayout.DOUBLE to R.string.reader_double).forEach { (l, label) ->
                    SButton(stringResource(label), { layout = l; ReaderPrefs.setLayout(key, l) }, Modifier.weight(1f).testTag("reader_layout_" + l.name.lowercase()),
                        selected = layout == l, icon = when (l) { ReaderLayout.VERTICAL -> Icons.Outlined.ViewAgenda; ReaderLayout.SWIPE -> Icons.Outlined.ViewCarousel; else -> Icons.Outlined.AutoStories })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(ReaderTone.ORIGINAL to R.string.reader_original, ReaderTone.SEPIA to R.string.reader_sepia, ReaderTone.NIGHT to R.string.reader_night).forEach { (t, label) ->
                    SButton(stringResource(label), { tone = t; ReaderPrefs.setTone(t) }, Modifier.weight(1f).testTag("reader_tone_" + t.name.lowercase()), selected = tone == t)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.WbSunny, stringResource(R.string.reader_brightness), tint = c.text)
                Slider(light, { light = it; ReaderPrefs.setBrightness(it) }, valueRange = 0.4f..1f, modifier = Modifier.weight(1f).padding(start = 8.dp).testTag("reader_brightness"),
                    colors = io.github.karlagathon.signumpdf.ui.workspace.sliderColors())
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxHeight < maxWidth * 1.3f
            val toggle = Modifier.pointerInput(Unit) { detectTapGestures(onTap = { bars = !bars; if (!bars) panel = false }) }
            when (layout) {
                ReaderLayout.VERTICAL -> {
                    val list = rememberLazyListState(page)
                    LaunchedEffect(list) { snapshotFlow { list.firstVisibleItemIndex }.collect { keepPage(it) } }
                    LazyColumn(Modifier.fillMaxSize().then(toggle), state = list, contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        itemsIndexed(s.geoms) { i, g ->
                            ReaderPage(s.renderer, i, g, Modifier.fillMaxWidth().aspectRatio(g.width / g.height.coerceAtLeast(1f)), filter)
                        }
                    }
                }
                ReaderLayout.SWIPE, ReaderLayout.DOUBLE -> {
                    val per = if (layout == ReaderLayout.DOUBLE) 2 else 1
                    val pager = rememberPagerState(page / per) { (count + per - 1) / per }
                    LaunchedEffect(pager, per) { snapshotFlow { pager.currentPage }.collect { keepPage((it * per).coerceAtMost(count - 1)) } }
                    HorizontalPager(pager, Modifier.fillMaxSize().then(toggle).testTag("reader_pager"), key = { it * per }) { spread ->
                        Row(Modifier.fillMaxSize().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically) {
                            for (k in 0 until per) {
                                val i = spread * per + k
                                val g = s.geoms.getOrNull(i) ?: continue
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    ReaderPage(s.renderer, i, g, Modifier.fillMaxWidth().aspectRatio(g.width / g.height.coerceAtLeast(1f), matchHeightConstraintsFirst = wide), filter)
                                }
                            }
                        }
                    }
                }
            }
            // brightness: a dark veil over the page (the PDF itself is never changed)
            if (light < 0.999f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = (1f - light) * 0.85f)))
            if (bars) Text("${page + 1} / $count", color = Color.White, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp).clip(RoundedCornerShape(8.dp))
                    .background(Color(0x99000000)).padding(horizontal = 10.dp, vertical = 4.dp).testTag("reader_counter"))
        }
    }
}

@Composable
private fun ReaderPage(renderer: io.github.karlagathon.signumpdf.pdf.PageRenderer?, index: Int, geom: PageGeom, modifier: Modifier, filter: ColorFilter?) {
    BoxWithConstraints(modifier.background(Color.White)) {
        val wPx = with(LocalDensity.current) { maxWidth.toPx() }.roundToInt().coerceIn(200, 2400)
        var bmp by remember(renderer, index, wPx) { mutableStateOf(renderer?.cachedClosest(index, wPx)) }
        LaunchedEffect(renderer, index, wPx) {
            renderer?.render(index, wPx, (wPx * geom.height / geom.width.coerceAtLeast(1f)).roundToInt())?.let { bmp = it }
        }
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, colorFilter = filter) }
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
    fun tone(): ReaderTone = runCatching { ReaderTone.valueOf(sp.getString("tone", null) ?: "ORIGINAL") }.getOrDefault(ReaderTone.ORIGINAL)
    fun setTone(t: ReaderTone) { sp.edit().putString("tone", t.name).apply() }
    fun brightness(): Float = sp.getFloat("light", 1f)
    fun setBrightness(v: Float) { sp.edit().putFloat("light", v).apply() }
}
