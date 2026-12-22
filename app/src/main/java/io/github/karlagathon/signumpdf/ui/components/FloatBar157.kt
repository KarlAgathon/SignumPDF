package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlin.math.abs
import kotlin.math.roundToInt

/** Pure (tested): where a bar stands. Its place is a share of the free room, so it survives turning the phone. */
internal object Place157 {
    /** top left corner; [free] = room at the bottom right that belongs to the three dots, [keys] = height of the keyboard */
    fun at(fx: Float, fy: Float, areaW: Int, areaH: Int, w: Int, h: Int, freeW: Int, freeH: Int, keys: Int = 0): IntOffset {
        val x = (fx * (areaW - w).coerceAtLeast(0)).roundToInt()
        var y = (fy * (areaH - h).coerceAtLeast(0)).roundToInt()
        // never over the three dots
        if (x + w > areaW - freeW) y = y.coerceAtMost((areaH - freeH - h).coerceAtLeast(0))
        if (keys > 0) y = y.coerceAtMost((areaH - keys - h).coerceAtLeast(0))
        return IntOffset(x, y)
    }
    fun share(px: Float, room: Int): Float = if (room <= 0) .5f else (px / room).coerceIn(0f, 1f)
}

/**
 * 1.5.7 (owner 22.12.2026): a bar stays exactly where it was left; pages turn and scroll below it. It can be put anywhere,
 * hidden to a small tab at the nearer edge, or closed. Its place is remembered, upright and lying down apart.
 */
@Stable
open class BarSpot157(val key: String) {
    /** -1 / 1 = waits at the left / right edge as a small tab, 0 = open */
    var side by mutableIntStateOf(0)
    private var fx by mutableFloatStateOf(.5f)
    private var fy by mutableFloatStateOf(.7f)
    private var flat: Boolean? = null
    internal fun turned(lying: Boolean) { if (flat != lying) { flat = lying; fx = Prefs.barX157(key, lying); fy = Prefs.barY157(key, lying) } }
    internal fun place(aw: Int, ah: Int, w: Int, h: Int, freeW: Int, freeH: Int, keys: Int) = Place157.at(fx, fy, aw, ah, w, h, freeW, freeH, keys)
    internal fun drag(dx: Float, dy: Float, now: IntOffset, aw: Int, ah: Int, w: Int, h: Int) {
        fx = Place157.share(now.x + dx, aw - w); fy = Place157.share(now.y + dy, ah - h) }
    internal fun dragTab(dy: Float, y: Int, ah: Int, h: Int) { fy = Place157.share(y + dy, ah - h) }
    internal fun keep() { flat?.let { Prefs.putBar157(key, it, fx, fy) } }
    /** to the edge the bar is nearer to */
    fun hide() { side = if (fx < .5f) -1 else 1 }
    fun hide(to: Int) { side = if (to < 0) -1 else 1 }
    val left: Boolean get() = fx < .5f
}

/** an entry of a bar */
class BarItem157(val key: String, val icon: ImageVector?, val label: String, val on: Boolean = false, val colour: Color? = null,
                 val draw: (@Composable () -> Unit)? = null, val run: () -> Unit)

/** [inside] replaces the entries while something is being chosen; [wide] entries stand only where there is much room */
@Composable
fun BoxScope.FloatBar157(bar: BarSpot157, tag: String, tab: ImageVector, items: (wide: Boolean) -> List<BarItem157>, onClose: () -> Unit, maxWidth: Dp = 700.dp,
                         closeTag: String = "${tag}_close157", hideTag: String = "${tag}_hide157", moveTag: String = "${tag}_move157", tabTag: String = "${tag}_tab157", itemTag: (String) -> String = { "${tag}_$it" },
                         inside: (@Composable RowScope.() -> Unit)? = null, lead: (@Composable RowScope.(Dp) -> Unit)? = null) {
    var areaH by remember { mutableIntStateOf(0) }; var areaW by remember { mutableIntStateOf(0) }
    var ownH by remember { mutableIntStateOf(0) }; var ownW by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val lying = areaW > areaH
    LaunchedEffect(lying, areaW > 0) { if (areaW > 0) bar.turned(lying) }
    val freeH = with(density) { 91.dp.roundToPx() }; val freeW = with(density) { 78.dp.roundToPx() }
    val keys = WindowInsets.ime.getBottom(density)
    Box(Modifier.matchParentSize().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).padding(vertical = 8.dp).onSizeChanged { areaH = it.height; areaW = it.width }) {
        if (areaW == 0) return@Box
        fun at(w: Int, h: Int) = bar.place(areaW, areaH, w, h, freeW, freeH, keys)
        if (bar.side != 0) {
            val left = bar.side < 0; val r = 22.dp
            val shape = if (left) RoundedCornerShape(topEnd = r, bottomEnd = r) else RoundedCornerShape(topStart = r, bottomStart = r)
            val back = stringResource(R.string.d154_bar_back)
            Box(Modifier.align(if (left) Alignment.TopStart else Alignment.TopEnd).offset {
                    val y = at(0, size157(ownH, 64.dp.roundToPx())).y
                    IntOffset(0, if (left) y else y.coerceAtMost((areaH - freeH - 64.dp.roundToPx()).coerceAtLeast(0))) }
                .size(46.dp, 64.dp).onSizeChanged { ownH = it.height }.clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFF786848), shape)
                .pointerInput(bar) { detectVerticalDragGestures(onDragEnd = { bar.keep() }) { ch, d -> ch.consume()
                    bar.dragTab(d, at(0, ownH).y, areaH, ownH) } }
                .clickable(role = Role.Button) { bar.side = 0 }.semantics { contentDescription = back }.testTag(tabTag), contentAlignment = Alignment.Center) {
                Icon(tab, null, tint = Champagne.Soft, modifier = Modifier.size(26.dp)) }
            return@Box
        }
        val shape = RoundedCornerShape(20.dp)
        // upright on a phone it is a little narrower than the screen, so it can be moved to the sides too
        val barW = with(density) { val a = areaW.toDp(); minOf(maxWidth, if (a < 600.dp) (a * .9f).coerceAtLeast(minOf(a, 320.dp)) else a - 20.dp) }
        val moveNow by rememberUpdatedState<(Offset) -> Unit> { d -> bar.drag(d.x, d.y, at(ownW, ownH), areaW, areaH, ownW, ownH) }
        var scrolls by remember { mutableStateOf(false) }
        val slides by rememberUpdatedState(inside != null || scrolls)
        Row(Modifier.align(Alignment.TopStart).offset { if (ownH == 0) IntOffset(areaW * 2, 0) else at(ownW, ownH) }.width(barW)
            .onSizeChanged { ownH = it.height; ownW = it.width }.shadow(10.dp, shape).clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFF5A5038), shape).goldTopLine()
            // any part of the bar moves it; where the icons can scroll, a movement along the row scrolls them
            .pointerInput(bar) {
                val grip = 36.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var sum = Offset.Zero; var mine = false
                    while (true) {
                        val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        val d = ch.positionChange()
                        if (!mine) {
                            sum += d
                            if (sum.getDistance() <= viewConfiguration.touchSlop) continue
                            // along the row: the icons (or the slider) may move; everywhere else and in every other direction the bar
                            if (slides && down.position.x > grip && abs(sum.x) > abs(sum.y) * 1.4f) break
                            mine = true; ch.consume(); moveNow(sum)
                        } else { ch.consume(); moveNow(d) }
                    }
                    if (mine) bar.keep()
                }
            }
            .testTag(tag), verticalAlignment = Alignment.CenterVertically) {
            if (inside != null) { inside(); return@Row }
            val moveLabel = stringResource(R.string.dp_move)
            Box(Modifier.size(34.dp, 72.dp).semantics { contentDescription = moveLabel }.testTag(moveTag), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.DragIndicator, null, tint = Color(0xFFA0A0A0), modifier = Modifier.size(26.dp)) }
            Line157()
            lead?.invoke(this, barW)
            BoxWithConstraints(Modifier.weight(1f)) {
                val list = items(barW > 540.dp)
                val count = list.size.coerceAtLeast(1)
                val seen = if (this.maxWidth.value / count >= 54f) count else (this.maxWidth.value / 60f).toInt().coerceIn(3, 12)
                val w = this.maxWidth / seen
                val row = rememberLazyListState()
                val sheets = (count + seen - 1) / seen
                SideEffect { scrolls = sheets > 1 }
                val sheet by remember(count, seen) { derivedStateOf { if (!row.canScrollForward) sheets - 1 else ((row.firstVisibleItemIndex + seen / 2) / seen).coerceIn(0, sheets - 1) } }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LazyRow(state = row, flingBehavior = rememberSnapFlingBehavior(row), userScrollEnabled = sheets > 1) {
                        items(list.size, key = { list[it].key }) { i -> val e = list[i]; Entry157(e, itemTag(e.key), Modifier.width(w)) } }
                    if (sheets > 1) Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        repeat(sheets) { i -> Box(Modifier.size(5.dp).clip(CircleShape).background(if (i == sheet) Champagne.Soft else Color(0xFF4A4A4E))) } }
                }
            }
            Line157()
            Entry157(BarItem157("hide", if (bar.left) Icons.Outlined.KeyboardDoubleArrowLeft else Icons.Outlined.KeyboardDoubleArrowRight, stringResource(R.string.sr_hide)) { bar.hide() }, hideTag, Modifier.width(52.dp).align(Alignment.Top))
            Entry157(BarItem157("close", Icons.Outlined.Close, stringResource(R.string.close), run = onClose), closeTag, Modifier.width(54.dp).align(Alignment.Top))
        }
    }
}

private fun size157(a: Int, b: Int) = if (a > 0) a else b

@Composable
internal fun Line157() { Box(Modifier.width(1.dp).height(40.dp).background(Color(0xFF33333A))) }

@Composable
internal fun Entry157(e: BarItem157, tag: String, modifier: Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.heightIn(min = 68.dp).padding(horizontal = 1.dp, vertical = 5.dp).clip(shape)
        .then(if (e.on) Modifier.background(Champagne.Chosen).border(1.dp, Champagne.Soft, shape) else Modifier)
        .clickable(role = Role.Button, onClick = e.run).semantics { selected = e.on }.padding(vertical = 6.dp).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.height(28.dp), contentAlignment = Alignment.Center) {
            when { e.draw != null -> e.draw.invoke()
                e.icon != null -> Icon(e.icon, null, tint = Champagne.Soft, modifier = Modifier.size(26.dp))
                else -> Box(Modifier.size(26.dp).clip(CircleShape).background(e.colour ?: Champagne.Soft).border(1.5.dp, Champagne.Soft, CircleShape)) } }
        AdaptiveLabel(e.label, if (e.on) Champagne.Soft else Color.White, Modifier.fillMaxWidth().padding(horizontal = 1.dp), maxSp = 13f, minSp = 8f)
    }
}
