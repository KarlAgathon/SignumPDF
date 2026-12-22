package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.outlined.LineWeight
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.MarkupType
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlin.math.abs
import kotlin.math.roundToInt

/** what the marking bar can stay switched on for */
enum class MarkTool154(val type: MarkupType, val label: Int) {
    HIGHLIGHT(MarkupType.HIGHLIGHT, R.string.highlight), UNDERLINE(MarkupType.UNDERLINE, R.string.underline),
    STRIKE(MarkupType.STRIKEOUT, R.string.strikeout), NOTE(MarkupType.HIGHLIGHT, R.string.note);

    val icon: ImageVector get() = when (this) {
        HIGHLIGHT -> Icons.Outlined.BorderColor; UNDERLINE -> Icons.Outlined.FormatUnderlined
        STRIKE -> Icons.Outlined.FormatStrikethrough; NOTE -> Icons153.Note
    }
}

/** an extra entry of the bar (Copy, Edit …), shown only while text is chosen */
class MarkExtra154(val key: String, val icon: ImageVector, val label: String, val run: () -> Unit)

/**
 * Where the bar is. 1.5.6: it belongs to the text — it goes along with it, waits at the edge while its place is off the
 * screen and is back at its place when the text comes back. It never lies over the three dots.
 */
@Stable
class MarkBarState154 {
    /** the wanted place of its top in pixels, also outside the screen; NaN = not placed yet */
    private var want by mutableFloatStateOf(Float.NaN)
    /** -1 / 1 = waits at the left / right edge as a small tab, 0 = open */
    var side by mutableIntStateOf(0)
    var area by mutableIntStateOf(0)
        private set
    private var own by mutableIntStateOf(0)
    private var free by mutableIntStateOf(0)
    /** the look is being chosen: 0 = no, 1 = colour, 2 = line strength and opacity */
    var styling by mutableIntStateOf(0)

    /** top of the bar in pixels, always on the screen */
    val y: Float get() = if (want.isNaN()) Float.NaN else clamp(want)

    /** [freePx] is kept free at the bottom (the three dots and half a centimetre) */
    fun measured(areaPx: Int, ownPx: Int, freePx: Int = 0) {
        if (areaPx <= 0 || ownPx <= 0) return
        val part = when { want.isNaN() || area == 0 -> Prefs.markBarAt154; area != areaPx -> y / area; else -> Float.NaN }
        area = areaPx; own = ownPx; free = freePx
        if (!part.isNaN()) want = clamp(part * areaPx)
    }
    /** the text was scrolled by [dy] pixels (up = negative) */
    fun follow(dy: Float) { if (!want.isNaN()) want += dy }
    fun drag(dy: Float) { if (!want.isNaN()) want = clamp(clamp(want) + dy) }
    fun keep() { if (area > 0 && !want.isNaN()) Prefs.markBarAt154 = y / area }
    fun hide(to: Int) { side = if (to < 0) -1 else 1; Prefs.markBarSide154 = side; styling = 0 }
    private fun clamp(v: Float): Float = v.coerceIn(0f, (area - own - free).coerceAtLeast(0).toFloat())
}

/**
 * 1.5.4 (owner 22.12.2026, mockup "Traka za označavanje"): the floating marking bar, the same in a document and in
 * Smart Read. A tool stays on until it is tapped again, Hide leaves a small tab at the edge that brings it back.
 * 1.5.6: moved up and down by any part of it; Colour, Thickness and Opacity open inside the same bar.
 */
@Composable
fun BoxScope.MarkBar154(bar: MarkBarState154, tool: MarkTool154?, extras: List<MarkExtra154>, onTool: (MarkTool154) -> Unit) {
    var areaH by remember { mutableIntStateOf(0) }
    var areaW by remember { mutableIntStateOf(0) }
    var ownH by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    // the three dots take 68 dp at the bottom right; half a centimetre above them stays free
    val dots = with(density) { 91.dp.roundToPx() }
    val barW = with(density) { minOf(areaW - 20.dp.toPx(), 640.dp.toPx()) }
    val over = bar.side > 0 || (bar.side == 0 && (areaW + barW) / 2 > areaW - with(density) { 78.dp.toPx() })
    LaunchedEffect(areaH, ownH, over) { bar.measured(areaH, ownH, if (over) dots else 0) }
    // the number of an own colour is typed: the bar stands above the keyboard
    val ime = WindowInsets.ime.getBottom(density)
    Box(Modifier.matchParentSize().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).padding(vertical = 8.dp).onSizeChanged { areaH = it.height; areaW = it.width }) {
        fun top(): Int = (if (bar.y.isNaN()) 0 else bar.y.roundToInt()).let { if (ime > 0) it.coerceAtMost((areaH - ime - ownH).coerceAtLeast(0)) else it }
        if (bar.side != 0) {
            val left = bar.side < 0
            val r = 22.dp
            val shape = if (left) RoundedCornerShape(topEnd = r, bottomEnd = r) else RoundedCornerShape(topStart = r, bottomStart = r)
            val back = stringResource(R.string.d154_bar_back)
            Box(Modifier.align(if (left) Alignment.TopStart else Alignment.TopEnd).offset { IntOffset(0, top()) }.size(46.dp, 64.dp).onSizeChanged { ownH = it.height }.clip(shape)
                .background(Color(0xFF101012)).border(1.dp, Color(0xFF786848), shape)
                .pointerInput(bar) { detectVerticalDragGestures(onDragEnd = { bar.keep() }) { ch, d -> ch.consume(); bar.drag(d) } }
                .clickable(role = Role.Button) { bar.side = 0 }
                .semantics { contentDescription = back }.testTag("mark_tab154"), contentAlignment = Alignment.Center) {
                Icon(tool?.icon ?: Icons153.Pen, null, tint = Champagne.Soft, modifier = Modifier.size(26.dp))
            }
            return@Box
        }
        val shape = RoundedCornerShape(20.dp)
        val type = tool?.type ?: MarkupType.HIGHLIGHT
        Row(Modifier.align(Alignment.TopCenter).offset { IntOffset(0, top()) }.padding(horizontal = 10.dp).widthIn(max = 640.dp).fillMaxWidth()
            .onSizeChanged { ownH = it.height }.shadow(10.dp, shape).clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFF5A5038), shape)
            .goldTopLine()
            // any part of the bar moves it up and down; left and right still scrolls the icons
            .pointerInput(bar) { detectVerticalDragGestures(onDragEnd = { bar.keep() }) { ch, d -> ch.consume(); bar.drag(d) } }
            .testTag("mark_bar154"), verticalAlignment = Alignment.CenterVertically) {
            if (bar.styling != 0) {
                StylePanel156(type, MarkStyles156.of(type), { MarkStyles156.put(type, it) }, { bar.styling = 0 }, part = bar.styling - 1)
                return@Row
            }
            val moveLabel = stringResource(R.string.dp_move)
            var sideways by remember { mutableStateOf(0f) }
            var down by remember { mutableStateOf(0f) }
            Box(Modifier.size(36.dp, 72.dp).pointerInput(bar) {
                detectDragGestures(onDragStart = { sideways = 0f; down = 0f },
                    onDragEnd = { if (abs(sideways) > 70.dp.toPx() && abs(sideways) > abs(down)) bar.hide(if (sideways < 0) -1 else 1); bar.keep() }) { ch, d ->
                    ch.consume(); sideways += d.x; down += d.y; bar.drag(d.y)
                }
            }.semantics { contentDescription = moveLabel }.testTag("mark_move154"), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.DragIndicator, null, tint = Color(0xFFA0A0A0), modifier = Modifier.size(26.dp))
            }
            Box(Modifier.width(1.dp).height(40.dp).background(Color(0xFF33333A)))
            val style = MarkStyles156.of(type)
            BoxWithConstraints(Modifier.weight(1f)) {
                // lying down there is room for everything; upright "Colour" leads to all three
                val wide = maxWidth > 420.dp
                val looks = if (wide) (if (type == MarkupType.HIGHLIGHT) 2 else 3) else 1
                val count = MarkTool154.entries.size + looks + extras.size
                // whole icons only; when there are more, the row stops at whole icons and the points say so
                val seen = if (maxWidth.value / count >= 52f) count else (maxWidth.value / 62f).toInt().coerceIn(3, 10)
                val w = maxWidth / seen
                val row = rememberLazyListState()
                val sheets = (count + seen - 1) / seen
                val sheet by remember(count, seen) { derivedStateOf {
                    if (!row.canScrollForward) sheets - 1 else ((row.firstVisibleItemIndex + seen / 2) / seen).coerceIn(0, sheets - 1) } }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LazyRow(state = row, flingBehavior = rememberSnapFlingBehavior(row)) {
                    items(MarkTool154.entries, key = { it.name }) { t -> Entry154(t.icon, stringResource(t.label), t == tool, "mark_${t.name}", Modifier.width(w)) { onTool(t) } }
                    item(key = "colour") { Entry154(null, stringResource(R.string.sel_colour), false, "mark_colour156", Modifier.width(w), Color(style.argb)) { bar.styling = 1 } }
                    if (wide && type != MarkupType.HIGHLIGHT) item(key = "width") { Entry154(Icons.Outlined.LineWeight, stringResource(R.string.i145_thickness), false, "mark_width156", Modifier.width(w)) { bar.styling = 2 } }
                    if (wide) item(key = "opacity") { Entry154(Icons.Outlined.Opacity, stringResource(R.string.opacity), false, "mark_opacity156", Modifier.width(w)) { bar.styling = 2 } }
                    items(extras, key = { it.key }) { e -> Entry154(e.icon, e.label, false, "mark_x_${e.key}", Modifier.width(w)) { e.run() } }
                }
                if (sheets > 1) Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(sheets) { i -> Box(Modifier.size(5.dp).clip(CircleShape).background(if (i == sheet) Champagne.Soft else Color(0xFF4A4A4E))) }
                }
                }
            }
            Box(Modifier.width(1.dp).height(40.dp).background(Color(0xFF33333A)))
            val right = Prefs.markBarSide154 >= 0
            Entry154(if (right) Icons.Outlined.KeyboardDoubleArrowRight else Icons.Outlined.KeyboardDoubleArrowLeft, stringResource(R.string.sr_hide), false, "mark_hide154", Modifier.width(56.dp)) {
                bar.hide(Prefs.markBarSide154) }
        }
    }
}

@Composable
private fun Entry154(icon: ImageVector?, label: String, on: Boolean, tag: String, modifier: Modifier, colour: Color? = null, run: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.heightIn(min = 68.dp).padding(horizontal = 1.dp, vertical = 5.dp).clip(shape)
        .then(if (on) Modifier.background(Champagne.Chosen).border(1.dp, Champagne.Soft, shape) else Modifier)
        .clickable(role = Role.Button, onClick = run).semantics { selected = on }.padding(vertical = 6.dp).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (icon != null) Icon(icon, null, tint = Champagne.Soft, modifier = Modifier.size(26.dp))
        else Box(Modifier.size(26.dp).clip(CircleShape).background(colour ?: Champagne.Soft).border(1.5.dp, Champagne.Soft, CircleShape))
        AdaptiveLabel(label, if (on) Champagne.Soft else Color.White, Modifier.fillMaxWidth().padding(horizontal = 1.dp), maxSp = 13f, minSp = 8f)
    }
}
