package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Check
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/*
 * 1.8.0 (owner 27.12.2026, mockups "Insert polozaj", "Savjet", "Hide", "Prilagodi"): one menu for the whole app. It opens on the side of the
 * page where nothing is being done, can be put anywhere, is hidden with one clear button, and is only as large as what is in it.
 */

val Blue180 = Color(0xFF58B4FF)
private val Ground180 = Color(0xFF101012); private val Tile180 = Color(0xFF1B1B1E)

/** Pure (tested): where a menu stands and how its icons are shared out */
object Place180 {
    /** upper edge of a menu [h] high in a place [room] high. [saved] = share chosen by hand (NaN = none), [from]..[to] = what is being worked on */
    fun y(room: Int, h: Int, saved: Float, from: Int?, to: Int?): Int {
        val low = (room - h).coerceAtLeast(0)
        val upper = from != null && to != null && (from + to) / 2 > room / 2
        val self = if (upper) 0 else low
        if (saved.isNaN()) return self
        // 1.8.5 (owner 29.12.2026: "the menu jumps back up"): it stays where the finger left it; what it covers is shown by moving the page ([aside])
        return (saved * low).roundToInt().coerceIn(0, low)
    }
    /** how far the page has to be moved (up = positive) so that [from]..[to] is seen beside a menu that stands at [y] and is [h] high; 0 = nothing is covered */
    fun aside(room: Int, y: Int, h: Int, from: Int, to: Int): Int {
        if (h <= 0 || y + h <= from || y >= to) return 0
        val up = to - y; val down = y + h - from
        val above = y >= to - from; val below = room - (y + h) >= to - from
        return when { above && (!below || up <= down) -> up; below -> -down; y >= room - (y + h) -> up.coerceAtMost(from.coerceAtLeast(0)); else -> -down.coerceAtMost((room - to).coerceAtLeast(0)) }
    }
    /** 1.8.5 (owner 29.12.2026: "never more than half of the screen"): the most a menu of icons may take; [row] = one row with its name, [head] = its head */
    fun most(room: Int, row: Int, head: Int, foot: Int): Int = maxOf(minOf(room, head + row + foot), minOf(room / 2, head + row * 3 + foot))
    /** how many icons stand beside each other; a row that has more is moved sideways and the next one looks in */
    fun columns(widthDp: Float): Int = (widthDp / 84f).toInt().coerceIn(4, 9)
    /** groups that have only a few icons share one row: never an empty black place */
    fun rows(counts: List<Int>, columns: Int): List<List<Int>> {
        val out = ArrayList<MutableList<Int>>(); var sum = 0
        counts.forEachIndexed { i, n ->
            if (n == 0) return@forEachIndexed
            val last = out.lastOrNull()
            val small = columns > 4 || (n <= 2 && last != null && last.all { counts[it] <= 2 })
            if (last != null && small && sum + n <= columns) { last += i; sum += n } else { out += mutableListOf(i); sum = n }
        }
        return out
    }
    /** lying there is little height: the parts share two strips that are moved sideways, as equally long as possible */
    fun strips(counts: List<Int>, columns: Int): List<List<Int>> {
        val some = counts.indices.filter { counts[it] > 0 }
        if (some.size < 2 || some.sumOf { counts[it] } <= columns) return if (some.isEmpty()) emptyList() else listOf(some)
        val cut = (1 until some.size).minBy { c -> maxOf(some.take(c).sumOf { counts[it] }, some.drop(c).sumOf { counts[it] }) }
        return listOf(some.take(cut), some.drop(cut))
    }
    /** the user's order; something new stands at the end, what does not exist any more is forgotten */
    fun <T> arrange(all: List<T>, saved: List<Pair<String, Boolean>>?, key: (T) -> String): List<T> {
        if (saved == null) return all
        val by = all.associateBy(key); val known = saved.map { it.first }.toSet()
        return saved.filter { it.second }.mapNotNull { by[it.first] } + all.filter { key(it) !in known }
    }
}

/** one line of a menu with its name above; [body] replaces the icons; [grid] = all at once in several rows (colours) */
class Group180(val key: String, val name: String?, val items: List<BarItem157>, val grid: Int = 0, val body: (@Composable () -> Unit)? = null)

/**
 * [work] = upper and lower edge in the window of what is being edited; [still] = it is being moved right now, the menu waits.
 * [head] stands beside the title, [top] replaces title and head; [order] = the icons can be put in another order here.
 */
@Composable
fun BoxScope.Sheet180(id: String, bar: BarSpot157, title: String, icon: ImageVector?, groups: List<Group180>, onHide: () -> Unit, back: (() -> Unit)? = null, order: Boolean = true,
                      work: Pair<Float, Float>? = null, still: Boolean = false, head: @Composable RowScope.() -> Unit = {}, top: (@Composable () -> Unit)? = null, foot: (@Composable () -> Unit)? = null,
                      itemTag: (String) -> String = { "${id}_$it" },
                      /** an entry of the menu itself opens the order; [sortable] = everything that can be ordered there */
                      sort: androidx.compose.runtime.MutableState<Boolean>? = null, sortable: List<Group180> = groups,
                      /** 1.8.5: moves the page by so many pixels when the menu lies on what is being edited */
                      aside: (suspend (Float) -> Unit)? = null,
                      /** 1.8.5: the gold tick and the keyboard stand at the same place in every menu */
                      done: (() -> Unit)? = null, keyboard: Pair<Boolean, () -> Unit>? = null) {
    var areaH by remember { mutableIntStateOf(0) }; var areaW by remember { mutableIntStateOf(0) }; var areaTop by remember { mutableFloatStateOf(0f) }
    var ownH by remember { mutableIntStateOf(0) }; var ownW by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current; val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val lying = areaW > areaH
    var sorting by remember { mutableStateOf(false) }
    // only what the keyboard still covers of this place
    val under = LocalView.current.rootView.height - (areaTop + areaH)
    val keys = WindowInsets.ime.getBottom(density).let { if (areaH == 0 || it == 0) 0 else (it - under).toInt().coerceAtLeast(0) }
    Box(Modifier.matchParentSize().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).padding(vertical = 8.dp)
        .onSizeChanged { areaH = it.height; areaW = it.width }.onGloballyPositioned { areaTop = it.positionInWindow().y }) {
        if (areaW == 0) return@Box
        val wide = with(density) { areaW.toDp() }; val phone = wide < 600.dp
        // beside the icons on the left where there is room, over the whole width on an upright phone
        val beside = if (phone) 8.dp else 62.dp
        val w = if (phone) wide - 16.dp else minOf(wide - beside - 8.dp, if (lying) 640.dp else 560.dp)
        val wPx = with(density) { w.roundToPx() }; val x0 = with(density) { beside.roundToPx() }; val roomX = (areaW - x0 - wPx - with(density) { 8.dp.roundToPx() }).coerceAtLeast(0)
        val room = areaH - keys
        // 1.8.0: which menu came and went (its name only)
        DisposableEffect(id) { io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("MENU_OPEN_$id"); onDispose { io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("MENU_CLOSE_$id") } }
        var hand by remember(id, lying) { mutableStateOf(Prefs.sheet180(id, lying)) }
        var drag by remember { mutableStateOf<IntOffset?>(null) }; var began by remember { mutableStateOf<IntOffset?>(null) }
        // the side is chosen again only when the finger is up
        var held by remember { mutableStateOf(work) }
        LaunchedEffect(work, still) { if (!still) { delay(60); held = work } }
        val own = held
        val y = Place180.y(room, ownH, hand.second, own?.let { (it.first - areaTop).roundToInt() }, own?.let { (it.second - areaTop).roundToInt() })
        val x = x0 + ((if (hand.first.isNaN()) .5f else hand.first) * roomX).roundToInt()
        val smooth by animateIntAsState(y, if (ownH == 0 || drag != null) snap() else tween(220), label = "sheet180")
        val at = drag ?: IntOffset(x, smooth)
        DisposableEffect(bar) { onDispose { bar.top159 = -1f; bar.bottom179 = -1f; io.github.karlagathon.signumpdf.ui.App.snackLift159 = 80f } }
        LaunchedEffect(at.y, ownH, room) { io.github.karlagathon.signumpdf.ui.App.snackLift159 = if (ownH == 0) 80f else with(density) { Place157.lift((areaH - at.y).toDp().value, ownH.toDp().value) } }

        // ---- the hint: right at the menu, with blue lines that show where it can go
        var hint by remember { mutableIntStateOf(0) }
        LaunchedEffect(id, ownH > 0) { if (ownH > 0 && Prefs.showHint("sheet180_$id", 1)) { delay(500); Prefs.bumpHint("sheet180_$id"); hint++ } }
        val ghost = remember { Animatable(0f) }
        LaunchedEffect(hint) { if (hint > 0) { ghost.snapTo(0f)
            // also there for its time when the phone has its animations switched off
            kotlinx.coroutines.coroutineScope { launch { ghost.animateTo(1f, tween(3000, easing = LinearEasing)) }; delay(3200) }; hint = 0 } }
        val lift = with(density) { 90.dp.toPx() }.coerceAtMost((room - ownH).coerceAtLeast(0).toFloat())
        val wave = if (hint > 0) (1f - kotlin.math.cos(2f * Math.PI.toFloat() * ((ghost.value - .1f) / .75f).coerceIn(0f, 1f))) / 2f * lift else 0f
        val ghostAt = began ?: if (hint > 0) IntOffset(at.x, (at.y + if (at.y > (room - ownH) / 2) -wave else wave).roundToInt()) else null
        if (ghostAt != null && ownH > 0) Box(Modifier.offset { IntOffset(ghostAt.x - 5.dp.roundToPx(), ghostAt.y - 5.dp.roundToPx()) }.size(w + 10.dp, with(density) { ownH.toDp() } + 10.dp).testTag("sheet180_ghost")
            .drawBehind { drawRoundRect(Blue180, cornerRadius = CornerRadius(26.dp.toPx()), style = Stroke(2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 6.dp.toPx())))) })

        // it was put here by hand and lies on the work: the page makes room, the menu stays
        val away by rememberUpdatedState(aside)
        LaunchedEffect(own, hand, ownH, room, drag != null) {
            if (own == null || hand.second.isNaN() || drag != null || ownH == 0) return@LaunchedEffect
            delay(140)
            val by = Place180.aside(room, y, ownH, (own.first - areaTop).roundToInt(), (own.second - areaTop).roundToInt())
            if (by != 0) away?.invoke(by.toFloat())
        }
        val now by rememberUpdatedState(at); val free by rememberUpdatedState(room - ownH); val roomNow by rememberUpdatedState(roomX)
        val shape = RoundedCornerShape(22.dp)
        // owner 27.12.2026: "that it does not cover the whole document": two rows are seen, the others are reached with the finger
        val slim = top == null && groups.all { it.body == null && it.grid == 0 }; val tile = if (lying && phone.not() && with(density) { areaH.toDp() } < 480.dp) 50.dp else 60.dp
        val cap = with(density) { if (slim) Place180.most(room, (tile + 27.dp).roundToPx(), 46.dp.roundToPx(), 14.dp.roundToPx()) else if (lying && held != null && keys == 0) (room * .62f).roundToInt() else minOf(room, maxOf(room / 2, 236.dp.roundToPx())) }
        Column(Modifier.offset { if (ownH == 0) IntOffset(areaW * 2, 0) else at }.width(w).heightIn(max = with(density) { cap.toDp() })
            .onGloballyPositioned { val p = it.positionInWindow(); if (ownH > 0) { bar.top159 = p.y; bar.bottom179 = p.y + it.size.height } }
            .onSizeChanged { ownH = it.height; ownW = it.width }.shadow(12.dp, shape).clip(shape).background(Ground180).border(1.dp, Color(0xFFA88F5B), shape)
            // nothing goes through to the page
            .clickable(remember { MutableInteractionSource() }, null) {}.testTag(id).padding(start = 11.dp, end = 11.dp)) {
            val moveName = stringResource(R.string.dp_move)
            Column(Modifier.fillMaxWidth().systemGestureExclusion().pointerInput(id, phone) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false); var sum = Offset.Zero; var mine = false
                    while (true) {
                        val e = awaitPointerEvent(); val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) { if (!mine && !ch.isConsumed && down.position.y < 34.dp.toPx()) { hint++ }; break }
                        if (!mine && ch.isConsumed) break
                        val d = ch.positionChange()
                        if (!mine) { sum += d; if (sum.getDistance() > viewConfiguration.touchSlop) { mine = true; hint = 0; began = now; drag = now } }
                        if (mine) { ch.consume(); val p = drag ?: now
                            drag = IntOffset(if (phone) p.x else (p.x + (if (rtl) -d.x else d.x).roundToInt()).coerceIn(x0, x0 + roomNow), (p.y + d.y.roundToInt()).coerceIn(0, free.coerceAtLeast(0))) }
                    }
                    if (mine) { drag?.let { p -> hand = Place157.share((p.x - x0).toFloat(), roomNow) to Place157.share(p.y.toFloat(), free); Prefs.putSheet180(id, lying, hand.first, hand.second) } }
                    drag = null; began = null
                }
            }) {
                val one = top == null || !phone
                Box(Modifier.fillMaxWidth().semantics { contentDescription = moveName }.testTag("${id}_grip")) {
                    Box(Modifier.align(Alignment.TopCenter).padding(top = if (one) 4.dp else 9.dp).size(46.dp, if (one) 4.dp else 5.dp).clip(CircleShape).background(Color(0xFFA39A86)))
                    // everything of the head stands in one line
                    if (!one) Hide180(Modifier.align(Alignment.CenterEnd).testTag("${id}_hide"), onHide)
                    else Row(Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (top != null) Box(Modifier.weight(1f)) { top() } else {
                            if (back != null) Round180(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), Modifier.testTag("${id}_back"), plain = true, run = back)
                            else if (icon != null && !phone) Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Champagne.Soft, modifier = Modifier.size(24.dp)) }
                            with(density) { androidx.compose.foundation.text.BasicText(title, Modifier.weight(1f).padding(start = 4.dp), androidx.compose.ui.text.TextStyle(color = Color.White, fontWeight = FontWeight.Bold), maxLines = 1, softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(11.dp.toSp(), 17.dp.toSp(), 1.dp.toSp())) }
                            if (keyboard != null) Round180(if (keyboard.first) Icons.Outlined.KeyboardHide else Icons.Outlined.Keyboard, stringResource(if (keyboard.first) R.string.b144_kbd_hide else R.string.b144_kbd_show), Modifier.padding(start = 6.dp).testTag("tool153_keyboard"), run = keyboard.second)
                            head()
                            if (order) Round180(Icons.Outlined.Tune, stringResource(R.string.d159_bar_tune), Modifier.padding(start = 6.dp).testTag("${id}_order")) { sorting = true }
                        }
                        Hide180(Modifier.padding(start = 7.dp).testTag("${id}_hide"), onHide)
                        if (done != null) { val name = stringResource(R.string.done)
                            Box(Modifier.padding(start = 7.dp).size(42.dp).clip(CircleShape).background(Champagne.Fill).clickable(role = Role.Button, onClickLabel = name, onClick = done).semantics { contentDescription = name }.testTag("editing_done151"), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Check, null, tint = Champagne.Ink, modifier = Modifier.size(25.dp)) } }
                    }
                }
                if (!one) top?.invoke()
            }
            val down = rememberScrollState()
            Column(Modifier.weight(1f, fill = false).verticalScroll(down)) { Groups180(id, groups, w - 22.dp, itemTag, tile, lying); foot?.invoke() }
            // more stands below
            Box(Modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.Center) { if (down.canScrollForward) Icon(Icons.Outlined.ExpandMore, null, tint = Champagne.Soft, modifier = Modifier.requiredSize(21.dp).testTag("${id}_below")) }
        }
        if (hint > 0 && ownH > 0) {
            val above = at.y > with(density) { 74.dp.roundToPx() }
            Hint180(stringResource(if (phone) R.string.m180_hint else R.string.m180_hint_all), if (phone) Icons.Outlined.SwapVert else Icons.Outlined.OpenWith, Modifier.align(Alignment.TopStart), at.x, wPx) { h -> if (above) at.y - h - 6 else at.y + ownH + 6 }
        }
    }
    if (sorting || sort?.value == true) Order180(id, title.ifEmpty { stringResource(R.string.d159_bar_tune) }, sortable) { sorting = false; sort?.value = false }
}

/** the clear way to put a menu away, the same in every menu */
@Composable
fun Hide180(modifier: Modifier, onHide: () -> Unit, again: Boolean = true) {
    val name = stringResource(R.string.sr_hide); val d = LocalDensity.current; val back = stringResource(R.string.m180_again)
    // the first time it is said how to get the menu back
    val away = { if (again && Prefs.showHint("again180", 1)) { Prefs.bumpHint("again180"); io.github.karlagathon.signumpdf.ui.App.toast(back) }; onHide() }
    Box(modifier.heightIn(min = 34.dp).clip(RoundedCornerShape(17.dp)).clickable(role = Role.Button, onClickLabel = name, onClick = away), contentAlignment = Alignment.Center) {
        Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF26241D)).border(1.dp, Color(0xFFA88F5B), RoundedCornerShape(14.dp)).padding(start = 11.dp, end = 6.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, color = Color(0xFFF0DDAE), fontSize = with(d) { 13.dp.toSp() }, lineHeight = with(d) { 17.dp.toSp() }, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            Icon(Icons.Outlined.ExpandMore, null, tint = Color(0xFFF0DDAE), modifier = Modifier.size(20.dp)) } }
}

@Composable
fun Round180(icon: ImageVector, name: String, modifier: Modifier = Modifier, plain: Boolean = false, enabled: Boolean = true, long: (() -> Unit)? = null, run: () -> Unit) {
    @OptIn(ExperimentalFoundationApi::class)
    Box(modifier.size(40.dp).clip(CircleShape).then(if (plain) Modifier else Modifier.background(Tile180)).combinedClickable(enabled = enabled, role = Role.Button, onClickLabel = name, onLongClick = long, onClick = run)
        .semantics { contentDescription = name }.then(if (enabled) Modifier else Modifier.alpha(.38f)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Champagne.Soft, modifier = Modifier.size(22.dp)) }
}

/** a short message right beside what it explains */
@Composable
fun Hint180(text: String, icon: ImageVector, modifier: Modifier, x: Int, w: Int, y: (Int) -> Int) {
    var h by remember { mutableIntStateOf(0) }; var own by remember { mutableIntStateOf(0) }
    val shape = RoundedCornerShape(14.dp)
    Row(modifier.offset { IntOffset(if (h == 0) -9999 else if (w < 0) x else x + (w - own) / 2, y(h)) }.onSizeChanged { h = it.height; own = it.width }.widthIn(max = 280.dp).shadow(8.dp, shape).clip(shape).background(Color(0xFF1B1B1E)).border(1.dp, Color(0xFFA88F5B), shape)
        .padding(horizontal = 13.dp, vertical = 10.dp).testTag("hint180"), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Champagne.Soft, modifier = Modifier.size(22.dp))
        Text(text, color = Color.White, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
    }
}

/** the same message at a fixed place; a tap takes it away */
@Composable
fun SaidHere180(text: String, modifier: Modifier, onTap: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(modifier.widthIn(max = 250.dp).shadow(8.dp, shape).clip(shape).background(Color(0xFF1B1B1E)).border(1.dp, Color(0xFFA88F5B), shape).clickable(onClick = onTap).padding(horizontal = 13.dp, vertical = 10.dp).testTag("said180")) {
        Text(text, color = Color.White, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun Caption180(text: String) = Text(text.uppercase(), color = Color(0xFFC4A768), fontSize = with(LocalDensity.current) { 12.dp.toSp() }, fontWeight = FontWeight.Bold, letterSpacing = .6.sp, maxLines = 1,
    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, lineHeight = with(LocalDensity.current) { 16.dp.toSp() }, modifier = Modifier.padding(start = 2.dp, top = 7.dp, bottom = 4.dp))

@Composable
private fun Groups180(id: String, groups: List<Group180>, width: Dp, itemTag: (String) -> String, tile: Dp, lying: Boolean) {
    val columns = Place180.columns(width.value)
    val shown = groups.map { g -> if (g.body != null) g else Group180(g.key, g.name, Place180.arrange(g.items, Prefs.order180("${id}_${g.key}")) { it.key }, g.grid) }
    // what has its own drawing or is a grid never shares its row
    val counts = shown.map { if (it.body != null || it.grid > 0) columns else it.items.size }
    val cell = (width - 7.dp * (columns - 1)) / columns
    val rows = Place180.rows(counts, columns)
    // 1.8.5: when every line is longer than the menu, the last icon looks in by half: one sees that the line can be moved
    val strip = if (rows.isNotEmpty() && rows.all { l -> l.sumOf { counts[it] } > columns }) (width - 7.dp * columns) / (columns + .45f) else cell
    // lines of nearly the same length get equally wide icons that stand exactly below each other
    val most = shown.indices.filter { shown[it].body == null && shown[it].grid == 0 && counts[it] <= columns }.maxOfOrNull { counts[it] } ?: 0
    (if (lying && rows.size > 2 && shown.all { it.body == null && it.grid == 0 }) Place180.strips(counts, columns) else rows).forEach { line ->
        if (line.sumOf { counts[it] } > columns) { Strip180(id, line.map { shown[it] }, strip, itemTag, tile); return@forEach }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            line.forEach { i -> val g = shown[i]
                Column(Modifier.weight(if (line.size == 1) 1f else counts[i].toFloat())) {
                    if (g.name != null) Caption180(g.name) else Spacer(Modifier.height(8.dp))
                    when {
                        g.body != null -> g.body.invoke()
                        // lying there is no height for a second row of colours: one row that is moved sideways
                        g.grid > 0 && tile < 56.dp && g.items.size > g.grid * 2 -> { val n = g.grid * 2; val row = rememberScrollState()
                            Row(Modifier.fillMaxWidth().horizontalScroll(row).testTag("${id}_row_${g.key}"), horizontalArrangement = Arrangement.spacedBy(7.dp)) { g.items.forEach { Cell180(it, itemTag(it.key), Modifier.width((width - 7.dp * n) / (n + .4f)), tile) } } }
                        g.grid > 0 -> { val n = if (width > 520.dp) g.items.size.coerceAtMost(g.grid * 2) else g.grid
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) { g.items.chunked(n).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                r.forEach { Cell180(it, itemTag(it.key), Modifier.weight(1f), tile) }; repeat(n - r.size) { Spacer(Modifier.weight(1f)) } } } } }
                        else -> Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { g.items.forEach { Cell180(it, itemTag(it.key), Modifier.weight(1f), tile) }
                            if (line.size == 1 && g.items.size >= 3 && g.items.size == most - 1) Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** one line that is moved sideways: every icon exactly as wide as in the lines above and below, and gold arrows that say there is more */
@Composable
private fun Strip180(id: String, parts: List<Group180>, cell: Dp, itemTag: (String) -> String, tile: Dp) {
    val state = rememberScrollState(); val scope = androidx.compose.runtime.rememberCoroutineScope(); val key = parts.first().key
    val by = with(LocalDensity.current) { ((cell + 7.dp) * 3).toPx() }
    // the name of a single part stays where it is while its icons move
    val alone = parts.size == 1
    Box(Modifier.fillMaxWidth()) {
        Column { if (alone) { parts[0].name.let { if (it != null) Caption180(it) else Spacer(Modifier.height(8.dp)) } }
        Row(Modifier.fillMaxWidth().horizontalScroll(state).testTag("${id}_row_$key"), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            parts.forEach { g -> Column {
                if (!alone) { if (g.name != null) Caption180(g.name) else Spacer(Modifier.height(8.dp)) }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { g.items.forEach { Cell180(it, itemTag(it.key), Modifier.width(cell), tile) } } } }
        } }
        if (parts.first().name != null) Row(Modifier.align(Alignment.TopEnd).background(Ground180).padding(start = 6.dp)) {
            for (on in listOf(false, true)) { val can = if (on) state.canScrollForward else state.canScrollBackward
                Box(Modifier.size(34.dp, 26.dp).clickable(enabled = can) { scope.launch { state.animateScrollBy(if (on) by else -by) } }.testTag("${id}_${if (on) "next" else "before"}_$key"), contentAlignment = Alignment.Center) {
                    Icon(if (on) Icons.AutoMirrored.Outlined.KeyboardArrowRight else Icons.AutoMirrored.Outlined.KeyboardArrowLeft, null, tint = Champagne.Soft.copy(alpha = if (can) 1f else .28f), modifier = Modifier.size(22.dp)) } }
        }
    }
}

/** an icon with its word on a tile; the same size in every menu */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Cell180(e: BarItem157, tag: String, modifier: Modifier, high: Dp = 60.dp) {
    val shape = RoundedCornerShape(14.dp); val density = LocalDensity.current
    val tint = if (e.key in Menu165.RED) Menu165.Red else Champagne.Soft
    val says = Menu165.explain(e.key)?.let { stringResource(it) } ?: e.label
    val lit = e.on && !e.calm
    val run = { io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("DO_$tag"); e.run() }
    Box(modifier.height(high).clip(shape).background(if (lit) Champagne.Chosen else Tile180).then(if (lit) Modifier.border(1.5.dp, Color(0xFFA88F5B), shape) else Modifier)
        .combinedClickable(enabled = !e.dim, role = Role.Button, onLongClick = e.long ?: { io.github.karlagathon.signumpdf.ui.App.toast(says) }, onClick = run)
        .semantics(mergeDescendants = true) { selected = e.on }.testTag(tag).then(if (e.dim) Modifier.alpha(.38f) else Modifier)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.height(if (high < 56.dp) 25.dp else 27.dp), contentAlignment = Alignment.Center) {
                when { e.draw != null -> e.draw.invoke()
                    e.icon != null -> Icon(e.icon, null, tint = tint, modifier = Modifier.size(25.dp))
                    else -> Box(Modifier.size(24.dp).clip(CircleShape).background(e.colour ?: Champagne.Soft).border(1.5.dp, Champagne.Soft, CircleShape)) } }
            CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
                AdaptiveLabel(e.label, if (e.key in Menu165.RED) Menu165.Red else Color.White, Modifier.fillMaxWidth().padding(horizontal = 1.dp, vertical = 2.dp), maxSp = 12.5f, minSp = 8.5f, lines = 1) }
        }
        // more choices behind it
        if (e.group) Box(Modifier.align(Alignment.BottomEnd).padding(5.dp).size(8.dp).drawBehind {
            val p = androidx.compose.ui.graphics.Path().apply { if (layoutDirection == LayoutDirection.Rtl) { moveTo(0f, 0f); lineTo(0f, size.height); lineTo(size.width, size.height) } else { moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height) }; close() }
            drawPath(p, Champagne.Soft) })
    }
}

/** other order, hidden icons, and everything back as it was. The button that opens this can not be hidden itself. */
@Composable
private fun Order180(id: String, title: String, groups: List<Group180>, onClose: () -> Unit) {
    val list = groups.filter { it.body == null && it.items.isNotEmpty() }
    SignumDialog(title, onClose, stringResource(R.string.done), onClose) {
        Text(stringResource(R.string.m180_order_sub), color = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.text2, fontSize = 13.5.sp, lineHeight = 18.sp)
        val lines: @Composable (Group180) -> Unit = { g -> key(g.key) {
            val pref = "${id}_${g.key}"
            var now by remember { mutableStateOf(run { val saved = Prefs.order180(pref); val keys = g.items.map { it.key }
                if (saved == null) keys.map { it to true } else saved.filter { it.first in keys } + keys.filter { k -> saved.none { it.first == k } }.map { it to true } }) }
            val revision = Prefs.order180(pref); LaunchedEffect(revision) { if (revision == null) now = g.items.map { it.key to true } }
            fun put(l: List<Pair<String, Boolean>>, save: Boolean) { now = l; if (save) Prefs.putOrder180(pref, l + Prefs.order180(pref).orEmpty().filter { o -> g.items.none { it.key == o.first } }) }
            if (g.name != null) Caption180(g.name)
            var held by remember { mutableStateOf<String?>(null) }; var off by remember { mutableFloatStateOf(0f) }
            val high = with(LocalDensity.current) { 44.dp.toPx() }
            now.forEach { (k, on) -> val e = g.items.first { it.key == k }
                key(k) { Row(Modifier.fillMaxWidth().height(44.dp).graphicsLayer { translationY = if (held == k) off else 0f }.padding(vertical = 2.dp).clip(RoundedCornerShape(11.dp)).background(Tile180).testTag("order180_$k"), verticalAlignment = Alignment.CenterVertically) {
                    val latest by rememberUpdatedState(now)
                    Box(Modifier.size(40.dp, 44.dp).systemGestureExclusion().pointerInput(k) {
                        detectDragGestures(onDragStart = { held = k; off = 0f }, onDragEnd = { held = null; put(latest, true) }, onDragCancel = { held = null; put(latest, true) }) { ch, d -> ch.consume(); off += d.y
                            val i = latest.indexOfFirst { it.first == k }; val to = if (off > high * .55f) i + 1 else if (off < -high * .55f) i - 1 else i
                            if (to != i && to in latest.indices) { off += if (to > i) -high else high; put(latest.toMutableList().apply { add(to, removeAt(i)) }, false) } }
                    }.testTag("order180_drag_$k"), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.DragHandle, stringResource(R.string.dp_move), tint = Champagne.Line, modifier = Modifier.size(24.dp)) }
                    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { if (e.draw != null) e.draw.invoke() else if (e.icon != null) Icon(e.icon, null, tint = Champagne.Line, modifier = Modifier.size(24.dp)) }
                    Text(e.label, color = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.text.copy(alpha = if (on) 1f else .45f), fontSize = 15.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                    val see = stringResource(if (on) R.string.sr_hide else R.string.m180_show)
                    Box(Modifier.size(44.dp, 40.dp).clip(CircleShape).clickable(role = Role.Switch, onClickLabel = see) { put(now.map { if (it.first == k) k to !on else it }, true) }.semantics { contentDescription = see; selected = on }.testTag("order180_eye_$k"), contentAlignment = Alignment.Center) {
                        Icon(if (on) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff, null, tint = if (on) Champagne.Line else Color(0xFF8A8A8F), modifier = Modifier.size(23.dp)) }
                } }
            }
        } }
        // with room two parts stand beside each other instead of an empty black place
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val halves = if (maxWidth >= 430.dp) Place180.strips(list.map { it.items.size }, 1) else listOf(list.indices.toList())
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { halves.forEach { h -> Column(Modifier.weight(1f)) { h.forEach { lines(list[it]) } } } }
        }
        SButton(stringResource(R.string.m180_all_back), { list.forEach { Prefs.putOrder180("${id}_${it.key}", null) } }, Modifier.fillMaxWidth().padding(top = 10.dp).testTag("order180_reset"), icon = Icons.Outlined.RestartAlt)
    }
}

/** what lies on a page keeps its place in every language: x is counted from the left edge of the paper */
@Composable
fun LeftToRight180(content: @Composable () -> Unit) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)
