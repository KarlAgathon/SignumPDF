package io.github.karlagathon.signumpdf.ui.read

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.Icons153
import io.github.karlagathon.signumpdf.ui.components.goldTopLine
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.champagne

/*
 * 1.5.4 (owner 22.12.2026, mockups SIGNUM_1.5.4_Smart_Read_otvaranje and _opcije_2): everything around the text of
 * Smart Read — the gold ring while a document is prepared, the dots with the reading progress around them, and one row
 * of round options that scrolls left and right with Close as one of them.
 */

private val Soft154 = Champagne.Soft
private val Grey154 = Color(0xFFA0A0A0)

/** an arc that fills clockwise from the top; [part] 0 … 1 */
@Composable
private fun Arc154(part: Float, size: Dp, stroke: Dp, track: Color, dot: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = stroke.toPx(); val r = (this.size.minDimension - w) / 2
        drawCircle(track, r, style = Stroke(w))
        val a = 360f * part.coerceIn(0f, 1f)
        if (a > 0f) drawArc(Brush.verticalGradient(listOf(Champagne.Light, Champagne.Line)), -90f, a, false, Offset(center.x - r, center.y - r), Size(2 * r, 2 * r),
            style = Stroke(w, cap = StrokeCap.Round))
        if (dot && a > 0f && a < 360f) {
            val t = Math.toRadians((a - 90f).toDouble())
            drawCircle(Color(0xFFFFF3D2), w * .95f, Offset(center.x + r * kotlin.math.cos(t).toFloat(), center.y + r * kotlin.math.sin(t).toFloat()))
        }
    }
}

/** preparing the text: real percent (pages done), the page and about how long it still takes */
@Composable
internal fun Preparing154(name: String, done: Int, total: Int, left: Int?, ready: Boolean, onCancel: () -> Unit) {
    val flat = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val part = if (ready) 1f else if (total <= 0) 0f else done.toFloat() / total
    val shown by animateFloatAsState(part, tween(260), label = "ring")
    @Composable fun ring() = Box(Modifier.size(200.dp).semantics { contentDescription = "${(part * 100).toInt()} %" }.testTag("sr_ring154"), contentAlignment = Alignment.Center) {
        Box(Modifier.size(200.dp).clip(CircleShape).background(Soft154.copy(alpha = .035f)))
        Box(Modifier.size(172.dp).clip(CircleShape).background(Color(0xFF121214)))
        Arc154(shown, 172.dp, 6.dp, Color(0xFF2B2923), !ready)
        if (ready) Icon(Icons.Outlined.Check, null, tint = Soft154, modifier = Modifier.size(84.dp))
        else Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons153.Book, null, tint = Soft154, modifier = Modifier.size(26.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${(part * 100).toInt()}", color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                Text("%", color = Soft154, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 3.dp, bottom = 8.dp))
            }
        }
    }
    @Composable fun words(align: Alignment.Horizontal, m: Modifier) = Column(m, horizontalAlignment = align) {
        val ta = if (align == Alignment.Start) TextAlign.Start else TextAlign.Center
        Text(name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = ta)
        Text(stringResource(if (ready) R.string.d154_ready else R.string.d154_preparing), color = Grey154, fontSize = 15.sp, textAlign = ta, modifier = Modifier.padding(top = 4.dp))
        if (!ready && total > 0) {
            Text(stringResource(R.string.sr_page_of, done.coerceAtLeast(1), total), color = Soft154, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = ta, modifier = Modifier.padding(top = 18.dp))
            Text(when { left == null -> " "; left < 60 -> stringResource(R.string.d154_left_s, left); else -> stringResource(R.string.d154_left_min, (left + 59) / 60) },
                color = Grey154, fontSize = 15.sp, textAlign = ta, modifier = Modifier.padding(top = 3.dp))
        }
    }
    @Composable fun cancel() = if (ready) Box(Modifier.size(88.dp)) else Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onCancel).padding(8.dp).testTag("sr_cancel154"),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Round154(Icons.Outlined.Close, 52.dp, false)
        Text(stringResource(R.string.cancel), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0D)).windowInsetsPadding(WindowInsets.navigationBars).windowInsetsPadding(WindowInsets.displayCutout).padding(20.dp).testTag("sr_preparing154")) {
        if (flat) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally)) {
            ring(); words(Alignment.Start, Modifier.weight(1f, fill = false).widthIn(max = 340.dp)); cancel()
        } else {
            Column(Modifier.align(Alignment.Center).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(26.dp)) {
                ring(); words(Alignment.CenterHorizontally, Modifier.fillMaxWidth()) }
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)) { cancel() }
        }
    }
}

@Composable
private fun Round154(icon: ImageVector, size: Dp, gold: Boolean) {
    Box(Modifier.size(size).clip(CircleShape).then(if (gold) Modifier.champagne() else Modifier.background(Color(0xFF22201C)).border(1.dp, Color(0xFF786848), CircleShape)),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (gold) Champagne.Ink else Soft154, modifier = Modifier.size(size * .5f)) }
}

/** the three dots; the thin gold ring shows how much of the document is read */
@Composable
internal fun Dots154(read: Float, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.d153_menu)
    val pct = stringResource(R.string.read_progress, (read * 100).toInt())
    Box(modifier.size(56.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onOpen).semantics { contentDescription = "$label, $pct" }.testTag("sr_menu_handle"),
        contentAlignment = Alignment.Center) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0xE6222120)), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.MoreHoriz, null, tint = Soft154, modifier = Modifier.size(28.dp)) }
        Arc154(read, 46.dp, 2.5.dp, Color(0xFF5A5038), false)
    }
}

internal class Option154(val key: String, val icon: ImageVector, val label: String, val run: () -> Unit)

/** Pure (tested): Close is the fifth on a phone held upright, and the last one where everything fits at once */
internal object Options154 {
    fun <T> order(items: List<T>, close: T, seen: Int): List<T> =
        if (items.size + 1 <= seen) items + close else items.take(seen - 1) + close + items.drop(seen - 1)
    /** whole circles only: how many fit into [width] dp */
    fun seen(width: Float, all: Int): Int = (width / 68f).toInt().coerceIn(4, all.coerceAtLeast(4)).let { if (width < 480f) it.coerceAtMost(5) else it }
}

/** one row of round options at the bottom; it stops only where whole circles are seen, nothing covers anything */
@Composable
internal fun BoxScope.OptionsRow154(items: List<Option154>, onClose: () -> Unit) {
    val closeLabel = stringResource(R.string.close)
    BoxWithConstraints(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        .background(Brush.verticalGradient(0f to Color(0x000B0B0C), .42f to Color(0xF20B0B0C), 1f to Color(0xFF0B0B0C)))
        .windowInsetsPadding(WindowInsets.navigationBars).padding(top = 64.dp, bottom = 10.dp).testTag("sr_options154"), contentAlignment = Alignment.TopCenter) {
        val seen = Options154.seen(maxWidth.value - 12f, items.size + 1)
        val all = remember(items, seen) { Options154.order(items, Option154("close", Icons.Outlined.Close, closeLabel, onClose), seen) }
        val w = (maxWidth - 12.dp) / seen
        val row = rememberLazyListState()
        val sheets = (all.size + seen - 1) / seen
        val sheet by remember(all.size, seen) { derivedStateOf {
            if (!row.canScrollForward) sheets - 1 else ((row.firstVisibleItemIndex + seen / 2) / seen).coerceIn(0, sheets - 1) } }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LazyRow(Modifier.width(w * seen), state = row, flingBehavior = rememberSnapFlingBehavior(row)) {
                items(all.size) { i ->
                    val o = all[i]; val gold = o.key == "close"
                    var out by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { out = true }
                    val t by animateFloatAsState(if (out) 1f else 0f, tween(170, delayMillis = (i % seen) * 25), label = "option")
                    Column(Modifier.width(w).graphicsLayer { alpha = t; translationY = (1f - t) * 40.dp.toPx() }
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = o.run)
                        .semantics { contentDescription = o.label }.testTag("sr_opt_${o.key}"), horizontalAlignment = Alignment.CenterHorizontally) {
                        Round154(o.icon, 54.dp, gold)
                        AdaptiveLabel(o.label, if (gold) Soft154 else Color.White, Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 6.dp), maxSp = 13f, minSp = 8f)
                    }
                }
            }
            if (sheets > 1) Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(sheets) { i -> Box(Modifier.size(if (i == sheet) 6.dp else 5.dp).clip(CircleShape).background(if (i == sheet) Soft154 else Color(0xFF4A4A4E))) }
            }
        }
    }
}

/** the thin gold slider */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SlimSlider154(value: Float, range: ClosedFloatingPointRange<Float>, tag: String, onChange: (Float) -> Unit) {
    Slider(value, onChange, Modifier.fillMaxWidth().testTag(tag), valueRange = range,
        thumb = { Box(Modifier.size(20.dp).clip(CircleShape).champagne()) },
        track = {
            val span = range.endInclusive - range.start
            val part = if (span <= 0f) 0f else ((value - range.start) / span).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF3A3A3E))) {
                Box(Modifier.fillMaxWidth(part).height(4.dp).background(Soft154)) }
        })
}

internal class Chapter154(val index: Int, val title: String, val page: Int, val level: Int)

/** chapters, the page and how long the rest takes, in one place */
@Composable
internal fun ContentsSheet154(chapters: List<Chapter154>, current: Int, page: Int, pages: Int, minutes: Int, onPage: (Int) -> Unit, onChapter: (Chapter154) -> Unit,
                              onSearch: () -> Unit, onFold: (Boolean) -> Unit, onDismiss: () -> Unit) {
    var at by remember { mutableStateOf(page.toFloat()) }
    val list = rememberLazyListState((chapters.indexOfFirst { it.index == current } - 2).coerceAtLeast(0))
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0x80000000)).windowInsetsPadding(WindowInsets.statusBars)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(top = 32.dp).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Color(0xFF101012)).goldTopLine()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 16.dp, vertical = 10.dp).testTag("sr_contents154")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.d154_contents), color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Box(Modifier.size(50.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onSearch).testTag("sr_contents_search154"), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Search, stringResource(R.string.search), tint = Soft154, modifier = Modifier.size(28.dp)) }
                }
                Row(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.sr_page_of, at.toInt() + 1, pages), color = Soft154, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (minutes > 0) Text(stringResource(R.string.d154_left_min, minutes), color = Grey154, fontSize = 15.sp)
                }
                if (pages > 1) SlimSlider154(at, 0f..(pages - 1).toFloat(), "sr_page_slider154") { at = it; onPage(it.toInt()) }
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 460.dp), state = list) {
                    items(chapters, key = { it.index }) { ch ->
                        val on = ch.index == current
                        val shape = RoundedCornerShape(14.dp)
                        Row(Modifier.fillMaxWidth().clip(shape).then(if (on) Modifier.background(Champagne.Chosen).border(1.dp, Soft154, shape) else Modifier)
                            .clickable(role = Role.Button) { onChapter(ch) }.heightIn(min = 50.dp).padding(start = if (ch.level > 1) 26.dp else 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
                            .testTag("sr_chapter154"), verticalAlignment = Alignment.CenterVertically) {
                            Text(ch.title, color = if (on) Soft154 else Color.White, fontSize = if (ch.level > 1) 16.sp else 17.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("${ch.page + 1}", color = if (on) Soft154 else Grey154, fontSize = 15.sp, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
                if (chapters.isNotEmpty()) Row(Modifier.fillMaxWidth()) {
                    listOf(R.string.expand_all to true, R.string.collapse_all to false).forEach { (l, open) ->
                        Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button) { onFold(open) }.testTag("sr_fold_$open"), contentAlignment = Alignment.Center) {
                            Text(stringResource(l), color = Soft154, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
                    }
                }
            }
        }
    }
}

/** search: one line at the top, only while searching */
@Composable
internal fun BoxScope.SearchLine154(query: String, hits: Int?, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.displayCutout).padding(10.dp).widthIn(max = 620.dp).fillMaxWidth().clip(shape).background(Color(0xFF101012))
        .border(1.dp, Champagne.Line, shape).padding(start = 14.dp).testTag("sr_search154"), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Search, null, tint = Soft154, modifier = Modifier.size(24.dp))
        BasicTextField(query, onQuery, Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 16.dp).focusRequester(focus), singleLine = true, cursorBrush = SolidColor(Soft154),
            textStyle = TextStyle(color = Color.White, fontSize = 17.sp),
            decorationBox = { inner -> Box { if (query.isEmpty()) Text(stringResource(R.string.search_in_document), color = Grey154, fontSize = 17.sp, maxLines = 1); inner() } })
        if (hits != null) Text("$hits", color = Soft154, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.size(52.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose).testTag("sr_search_close154"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White, modifier = Modifier.size(24.dp)) }
    }
}
