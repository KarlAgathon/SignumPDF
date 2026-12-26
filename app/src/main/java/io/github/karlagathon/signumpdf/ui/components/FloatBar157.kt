package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowRight
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.toSize
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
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
    /** how far a bar was pushed on beyond the edge it already stands at */
    fun push(sum: Float, x: Float, room: Int): Float = if (x < 0f) minOf(sum, 0f) + x else if (x > room) maxOf(sum, 0f) + (x - room) else 0f
    /** how many entries of a long row are seen: always a half one at the end */
    fun seen(width: Float): Float = ((width / 62f).toInt().coerceAtLeast(3)) - .5f
    /** where a short message stands: 80 dp above the bottom, or above a bar that is in its way ([top] = its upper edge above the bottom) */
    fun lift(top: Float, height: Float): Float = if (top > 72f && top - height < 150f) top + 16f else 80f
    /** the width in dp that a label needs in one line: every entry has one line, so the bar never changes its height */
    fun word(label: String): Float = (label.length * 6.2f + 6f).coerceAtMost(140f)
    /** where the bar goes when the chosen thing ([top]..[bottom]) lies below it: just above it, else just below; null = it stays */
    fun dodge(y: Int, h: Int, area: Int, top: Int, bottom: Int): Int? = when {
        y + h <= top || y >= bottom -> null
        top - h >= 0 && top <= area -> top - h
        bottom >= 0 && bottom + h <= area -> bottom
        else -> null
    }
    /** 1.6.1: the least room a word needs in letters that are still easy to read */
    fun word161(label: String): Float = (label.length * 5.5f + 2f).coerceAtMost(120f)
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
    /** 1.5.9: upper and lower edge in the window of what was chosen; the bar steps aside for it and comes back afterwards */
    var clear159 by mutableStateOf<Pair<Float, Float>?>(null)
    private var aside by mutableStateOf<Int?>(null)
    /** its upper edge in the window while it is open, -1 = not there: other panels stand above it */
    var top159 by mutableFloatStateOf(-1f)
    /** 1.7.9: its lower edge: the icons on the left stand above or below it */
    var bottom179 by mutableFloatStateOf(-1f)
    internal fun step159(aw: Int, ah: Int, w: Int, h: Int, freeW: Int, freeH: Int, keys: Int, areaTop: Float) {
        val c = clear159; aside = null
        aside = if (c == null || h == 0 || ah == 0) null else Place157.dodge(place(aw, ah, w, h, freeW, freeH, keys).y, h, ah, (c.first - areaTop).roundToInt(), (c.second - areaTop).roundToInt())
    }
    internal fun turned(lying: Boolean) { if (flat != lying) { flat = lying; fx = Prefs.barX157(key, lying); fy = Prefs.barY157(key, lying) } }
    internal fun place(aw: Int, ah: Int, w: Int, h: Int, freeW: Int, freeH: Int, keys: Int) = Place157.at(fx, fy, aw, ah, w, h, freeW, freeH, keys).let { p -> aside?.takeIf { keys == 0 }?.let { IntOffset(p.x, it) } ?: p }
    internal fun drag(dx: Float, dy: Float, now: IntOffset, aw: Int, ah: Int, w: Int, h: Int) {
        fx = Place157.share(now.x + dx, aw - w); fy = Place157.share(now.y + dy, ah - h); aside = null }
    internal fun dragTab(dy: Float, y: Int, ah: Int, h: Int) { fy = Place157.share(y + dy, ah - h) }
    internal fun keep() { flat?.let { Prefs.putBar157(key, it, fx, fy) } }
    /** the place is read again: another bar of the same place was moved meanwhile */
    fun again() { side = 0; flat = null }
    /** to the edge the bar is nearer to */
    fun hide() { side = if (fx < .5f) -1 else 1 }
    fun hide(to: Int) { side = if (to < 0) -1 else 1 }
    val left: Boolean get() = fx < .5f
    /** 1.6.1: a part of the bar that is dragged itself (the knob), in the window */
    var still161: androidx.compose.ui.geometry.Rect? = null
    /** 1.6.5: the panel above the bar scrolls itself, a finger on it never moves the bar */
    var panel165: androidx.compose.ui.geometry.Rect? = null
    /** 1.7.2: how wide the first row of this menu is; a row opened out of it is never narrower, so Done stays where it is */
    var columns172 = 0
    /** 1.7.2: the room around Done at the end of a row drawn by its owner (the joystick), so it stands where the grid has it */
    var slot172 = 56f
}

/** an entry of a bar */
class BarItem157(val key: String, val icon: ImageVector?, val label: String, val on: Boolean = false, val colour: Color? = null,
                 val draw: (@Composable () -> Unit)? = null, val long: (() -> Unit)? = null, val dim: Boolean = false,
                 /** 1.6.1: opens more of the same kind in the same row (small gold triangle) */
                 val group: Boolean = false,
                 /** 1.6.2: switched on without a frame round it (the filled star says it) */
                 val calm: Boolean = false, val run: () -> Unit)

/** [inside] replaces the entries while something is being chosen; [wide] entries stand only where there is much room */
@Composable
fun BoxScope.FloatBar157(bar: BarSpot157, tag: String, tab: ImageVector, items: (wide: Boolean) -> List<BarItem157>, onClose: () -> Unit, maxWidth: Dp = 700.dp,
                         closeTag: String = "${tag}_close157", hideTag: String = "${tag}_hide157", moveTag: String = "${tag}_move157", tabTag: String = "${tag}_tab157", itemTag: (String) -> String = { "${tag}_$it" },
                         inside: (@Composable RowScope.() -> Unit)? = null, lead: (@Composable RowScope.(Dp) -> Unit)? = null,
                         /** 1.5.9: many entries in one row that is swiped; [rowKey] = another row starts at its beginning */
                         long: Boolean = true, rowKey: Any? = null,
                         /** 1.5.9: while editing the last entry is Done instead of Close */
                         end: BarItem157? = null,
                         /** 1.6.1: a row that opened out of another one has only icons (held = its name), and it is lower; [hide] = Hide stands at the end of the row */
                         words: Boolean = true, hide: Boolean = true,
                         /** 1.6.5: the first row of a menu shows some entries and More; a row opened out of it shows all of them */
                         top: Boolean = true,
                         /** 1.6.6: how many stand in front of More; 0 = four upright, eight where there is much room */
                         front: Int = 0,
                         /** 1.7.2: the three dots stand on this screen too, so even a long bar stops above them */
                         dots: Boolean = false) {
    var areaH by remember { mutableIntStateOf(0) }; var areaW by remember { mutableIntStateOf(0) }
    var ownH by remember { mutableIntStateOf(0) }; var ownW by remember { mutableIntStateOf(0) }
    var areaTop by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val lying = areaW > areaH
    LaunchedEffect(lying, areaW > 0) { if (areaW > 0) bar.turned(lying) }
    val freeH = with(density) { 91.dp.roundToPx() }; val freeW = with(density) { 78.dp.roundToPx() }
    // 1.6.1: only what the keyboard still covers of this place: where the screen already became smaller for it the bar went up twice
    val under161 = LocalView.current.rootView.height - (areaTop + areaH)
    val keys = (WindowInsets.ime.getBottom(density) - under161).toInt().let { if (areaH == 0 || WindowInsets.ime.getBottom(density) == 0) 0 else it.coerceAtLeast(0) }
    Box(Modifier.matchParentSize().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).padding(vertical = 8.dp).onSizeChanged { areaH = it.height; areaW = it.width }.onGloballyPositioned { areaTop = it.positionInWindow().y }) {
        if (areaW == 0) return@Box
        // 1.6.1: upright on a phone the bar always stands in the middle
        val middle = long && bar.side == 0 && with(density) { areaW.toDp() } < 600.dp
        fun at(w: Int, h: Int) = bar.place(areaW, areaH, w, h, if (long && !dots && bar.side == 0) 0 else freeW, freeH, keys).let { if (middle) IntOffset((areaW - w) / 2, it.y) else it }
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
        LaunchedEffect(bar, bar.clear159, ownH, areaH, areaW, keys) { bar.step159(areaW, areaH, ownW, ownH, if (long && !dots) 0 else freeW, freeH, keys, areaTop) }
        // a short message stands above an open bar, never on it
        LaunchedEffect(bar, long, keys, density) {
            androidx.compose.runtime.snapshotFlow { if (ownH == 0) 80f else with(density) { Place157.lift((areaH - at(ownW, ownH).y).toDp().value, ownH.toDp().value) } }
                .collect { io.github.karlagathon.signumpdf.ui.App.snackLift159 = it } }
        DisposableEffect(bar) { onDispose { io.github.karlagathon.signumpdf.ui.App.snackLift159 = 80f; bar.top159 = -1f; bar.bottom179 = -1f } }
        val shape = RoundedCornerShape(20.dp)
        // upright on a phone it is a little narrower than the screen, so it can be moved to the sides too
        val small = long && with(density) { areaW.toDp() } < 600.dp
        // 1.7.2: what is drawn in place of the entries is as wide as the grid of the menu, so Done does not move
        val cell172 = if (long && bar.columns172 > 0) Grid166.cell(with(density) { areaW.toDp() }.value, bar.columns172) else 0f
        if (cell172 > 0f) bar.slot172 = cell172 + 8f
        val barW = if (inside != null && cell172 > 0f) (cell172 * bar.columns172 + 8f).dp else with(density) { val a = areaW.toDp(); if (long) minOf(maxOf(maxWidth, 760.dp), a - 16.dp) else minOf(maxWidth, if (a < 600.dp) (a * .9f).coerceAtLeast(minOf(a, 320.dp)) else a - 20.dp) }
        // pushed on against the edge it goes behind it, like with Hide
        var push by remember { mutableFloatStateOf(0f) }
        val moveNow by rememberUpdatedState<(Offset) -> Unit> { d -> val now = at(ownW, ownH); push = if (middle) push + d.x else Place157.push(push, now.x + d.x, areaW - ownW)
            bar.drag(if (middle) 0f else d.x, d.y, now, areaW, areaH, ownW, ownH) }
        val away by rememberUpdatedState<() -> Unit> { if (long && abs(push) > with(density) { (if (middle) 110.dp else 56.dp).toPx() }) bar.hide(if (push < 0) -1 else 1); push = 0f }
        var scrolls by remember { mutableStateOf(false) }
        var stands by remember { mutableStateOf(Offset.Zero) }
        val slides by rememberUpdatedState(inside != null || scrolls)
        Row(Modifier.align(Alignment.TopStart).offset { if (ownH == 0) IntOffset(areaW * 2, 0) else at(ownW, ownH) }.then(if (long && inside == null) Modifier else Modifier.width(barW)).onGloballyPositioned { stands = it.positionInWindow(); if (ownH > 0) { bar.top159 = stands.y; bar.bottom179 = stands.y + it.size.height } }
            .onSizeChanged { ownH = it.height; ownW = it.width }.shadow(10.dp, shape).clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFF5A5038), shape).goldTopLine()
            // any part of the bar moves it; where the icons can scroll, a movement along the row scrolls them
            .pointerInput(bar, small) {
                val grip = if (small) 0f else 36.dp.toPx(); val top = if (small) 16.dp.toPx() else 0f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (bar.still161?.contains(down.position + stands) == true || bar.panel165?.contains(down.position + stands) == true) return@awaitEachGesture
                    var sum = Offset.Zero; var mine = false
                    while (true) {
                        val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        val d = ch.positionChange()
                        if (!mine) {
                            sum += d
                            if (sum.getDistance() <= viewConfiguration.touchSlop) continue
                            // along the row: the icons (or the slider) may move; everywhere else and in every other direction the bar
                            if (slides && down.position.x > grip && down.position.y > top && abs(sum.x) > abs(sum.y) * 1.4f) break
                            mine = true; ch.consume(); moveNow(sum)
                        } else { ch.consume(); moveNow(d) }
                    }
                    if (mine) { away(); bar.keep() }
                }
            }
            .testTag(tag), verticalAlignment = Alignment.CenterVertically) {
            if (inside != null) { inside(); return@Row }
            if (long) { LongRow159("${tag}_row", items(barW > 540.dp), rowKey, lead, with(density) { areaW.toDp() }, front, bar, itemTag, moveTag, hideTag, closeTag, onClose, end, words, hide, top) { scrolls = it }; return@Row }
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

/** 1.6.6: the entries of a long bar, in one grid: what is in front stands in the bottom row, the rest centred above it */
@Composable
private fun RowScope.LongRow159(rowTag: String, list: List<BarItem157>, rowKey: Any?, lead: (@Composable RowScope.(Dp) -> Unit)?, area: Dp, front: Int, bar: BarSpot157, itemTag: (String) -> String,
                                moveTag: String, hideTag: String, closeTag: String, onClose: () -> Unit, last: BarItem157?, words: Boolean, hide: Boolean, top: Boolean, onScrolls: (Boolean) -> Unit) {
    val moveLabel = stringResource(R.string.dp_move)
    val hideName = stringResource(R.string.n165_minimize); val moreName = stringResource(R.string.more)
    val all = if (!hide) list else list + BarItem157("hide", if (bar.left) Icons.Outlined.KeyboardDoubleArrowLeft else Icons.Outlined.KeyboardDoubleArrowRight, hideName) { bar.hide() }
    var open by remember(rowKey) { mutableStateOf(false) }
    val leads = if (lead == null) 0 else 1
    val most = Grid166.most(area.value)
    // a row that was opened out of another one shows everything at once, and is never wider than the row it came from, so Done stays
    val limit = if (!top && bar.columns172 > 0) minOf(most, bar.columns172) else most
    val grid = !top && all.size + leads + 1 > limit
    val parts = if (top) Menu165.split(all, if (front > 0) front else Grid166.front(area.value)) else all to emptyList()
    val shown = when {
        grid -> emptyList()
        parts.second.isEmpty() -> parts.first
        else -> parts.first + BarItem157("more", Icons.Outlined.MoreHoriz, moreName, on = open) { open = !open }
    }
    val panel = if (grid) all else if (open) parts.second else emptyList()
    val natural = if (grid) minOf(all.size, limit).coerceAtLeast(3) else shown.size + leads + 1
    // lying down and on a tablet the first row is as wide as the widest short group (the text one, nine cells): that group
    // stays one low row above the keyboard and Done stays where it is
    if (top) bar.columns172 = if (Grid166.roomy(area.value)) maxOf(natural, minOf(most, 9)) else natural
    val columns = if (top) bar.columns172 else maxOf(natural, bar.columns172)
    // 1.7.2: Back closes More before it does anything else
    androidx.activity.compose.BackHandler(enabled = open) { open = false }
    val cell = Grid166.cell(area.value, columns).dp
    val end = last ?: BarItem157("close", Icons.Outlined.Close, stringResource(R.string.close), run = onClose)
    SideEffect { onScrolls(false) }
    DisposableEffect(bar) { onDispose { bar.panel165 = null } }
    Column(Modifier.width(cell * columns + 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(14.dp).semantics { contentDescription = moveLabel }.testTag(moveTag), contentAlignment = Alignment.Center) { Box(Modifier.size(38.dp, 4.dp).clip(CircleShape).background(Color(0xFF6A665E))) }
        if (panel.isEmpty()) SideEffect { bar.panel165 = null }
        else Box(Modifier.onGloballyPositioned { bar.panel165 = Rect(it.positionInWindow(), it.size.toSize()) }.testTag("${rowTag}_panel")) {
            Centred166(panel.size, columns, cell, 70) { i, m -> val e = panel[i]; Entry157(e, if (e.key == "hide") hideTag else itemTag(e.key), m, 1) }
        }
        Row(Modifier.testTag(rowTag), verticalAlignment = Alignment.CenterVertically) {
            if (lead != null) Box(Modifier.width(cell), contentAlignment = Alignment.Center) { Row { lead.invoke(this, area) } }
            // what is free is shared, so the entries of a wide first row stand in its middle
            val free = (columns - leads - shown.size - 1).coerceAtLeast(0); val ahead = if (top) free / 2 else 0
            Spacer(Modifier.width(cell * ahead))
            shown.forEach { e -> Entry157(e, if (e.key == "hide") hideTag else itemTag(e.key), Modifier.width(cell), 1, words) }
            Spacer(Modifier.width(cell * (free - ahead)))
            End166(end, closeTag, Modifier.width(cell), words)
        }
        Spacer(Modifier.height(2.dp))
    }
}

/** 1.6.6: Done or Close as a cell of the grid: the gold circle and its name under it, like every other entry */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun End166(e: BarItem157, tag: String, modifier: Modifier, words: Boolean = true) {
    val density = LocalDensity.current
    Column(modifier.heightIn(min = if (words) 68.dp else 54.dp).combinedClickable(enabled = !e.dim, interactionSource = null, indication = null, role = Role.Button, onLongClick = e.long, onClick = e.run)
        .semantics(mergeDescendants = true) { contentDescription = e.label }.testTag(tag).padding(vertical = if (words) 9.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(Champagne.Fill), contentAlignment = Alignment.Center) {
            Icon(e.icon ?: Icons.Outlined.Close, null, tint = Champagne.Ink, modifier = Modifier.size(23.dp)) }
        if (words) CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
            AdaptiveLabel(e.label, Champagne.Soft, Modifier.fillMaxWidth().padding(horizontal = 1.dp), maxSp = 13f, minSp = 9f, lines = 1) }
    }
}

/** the row goes on here */
@Composable
private fun More159(right: Boolean, modifier: Modifier) {
    Box(modifier.size(12.dp, 46.dp), contentAlignment = Alignment.Center) {
        Icon(if (right) Icons.AutoMirrored.Outlined.KeyboardArrowRight else Icons.AutoMirrored.Outlined.KeyboardArrowLeft, null, tint = Champagne.Soft, modifier = Modifier.requiredSize(18.dp)) }
}

private fun size157(a: Int, b: Int) = if (a > 0) a else b

@Composable
internal fun Line157() { Box(Modifier.width(1.dp).height(40.dp).background(Color(0xFF33333A))) }

/** 1.6.1 (owner 24.12.2026): the end of every row, always in the same place: a full gold circle with a check (Done) or an X (Close) */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun End161(e: BarItem157, tag: String, modifier: Modifier = Modifier) {
    Box(modifier.size(56.dp, 58.dp).combinedClickable(enabled = !e.dim, interactionSource = null, indication = null, role = Role.Button, onLongClick = e.long, onClick = e.run)
        .semantics(mergeDescendants = true) { contentDescription = e.label }.testTag(tag), contentAlignment = Alignment.Center) {
        Box(Modifier.size(42.dp).shadow(6.dp, CircleShape, ambientColor = Champagne.Line, spotColor = Champagne.Line).clip(CircleShape).background(Champagne.Fill), contentAlignment = Alignment.Center) {
            Icon(e.icon ?: Icons.Outlined.Close, null, tint = Champagne.Ink, modifier = Modifier.size(26.dp)) }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun Entry157(e: BarItem157, tag: String, modifier: Modifier, lines: Int = 2, words: Boolean = true) {
    val shape = RoundedCornerShape(14.dp); val name = e.label
    // 1.6.5: what is switched on is filled with gold; holding an entry explains it and does nothing
    val filled = e.on && !e.calm && e.draw == null && e.colour == null
    val tint = when { filled -> Champagne.Ink; e.key in Menu165.RED -> Menu165.Red; else -> Champagne.Soft }
    val says = Menu165.explain(e.key)?.let { stringResource(it) } ?: name
    val density = LocalDensity.current
    Column(modifier.heightIn(min = if (words) 68.dp else 54.dp).padding(horizontal = 1.dp, vertical = 5.dp).clip(shape)
        .then(if (filled) Modifier.background(Champagne.Fill) else if (e.on && !e.calm) Modifier.background(Champagne.Chosen).then(if (words) Modifier.border(1.dp, Champagne.Soft, shape) else Modifier) else Modifier)
        .combinedClickable(enabled = !e.dim, role = Role.Button, onLongClick = e.long ?: { io.github.karlagathon.signumpdf.ui.App.toast(says) }, onClick = e.run)
        .semantics { selected = e.on; if (!words) contentDescription = name }.padding(vertical = if (words) 6.dp else 8.dp).testTag(tag).then(if (e.dim) Modifier.alpha(.38f) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.height(28.dp), contentAlignment = Alignment.Center) {
            when { e.draw != null -> e.draw.invoke()
                e.icon != null -> Icon(e.icon, null, tint = tint, modifier = Modifier.size(26.dp))
                else -> Box(Modifier.size(26.dp).clip(CircleShape).background(e.colour ?: Champagne.Soft).border(1.5.dp, Champagne.Soft, CircleShape)) }
            if (e.group) androidx.compose.foundation.Canvas(Modifier.align(Alignment.BottomEnd).offset(6.dp, 1.dp).size(7.dp)) {
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }, Champagne.Soft) }
        }
        if (words) CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
            AdaptiveLabel(e.label, when { filled -> Champagne.Ink; e.key in Menu165.RED -> Menu165.Red; e.on && !e.calm -> Champagne.Soft; else -> Color.White },
                Modifier.fillMaxWidth().padding(horizontal = 1.dp), maxSp = 13f, minSp = if (lines == 1) 9f else 8f, lines = lines) }
    }
}
