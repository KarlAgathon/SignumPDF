package io.github.karlagathon.signumpdf.ui.read

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.MarkTool154
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlin.math.roundToInt

/** a reading view sent the user into the document for one thing; when that is done he comes back to where he read */
internal object Back180 { var next: Pair<String, Screen>? = null
    fun take(session: String): Screen? = next?.takeIf { it.first == session }?.second.also { next = null } }

/** the chosen words go straight to the joystick instead of the text menu */
internal object Hand180 { var move = false; fun take(): Boolean = move.also { move = false } }

/** Pure (tested): the user's own bookmarks of one document, as page numbers from 0 */
internal object Marks180 {
    fun toggle(now: List<Int>, page: Int): List<Int> = (if (page in now) now - page else now + page).sorted()
    fun read(text: String?): List<Int> = text.orEmpty().split(',').mapNotNull { it.toIntOrNull() }.filter { it >= 0 }.distinct().sorted()
}

/**
 * 1.8.0 (owner 27.12.2026, "it must be in every mode"): on the clean page, as soon as it moves, the page number and a bookmark come at the upper right;
 * three seconds after the page stands still they are gone. The number opens "Go to page".
 */
@Composable
internal fun BoxScope.PageTag180(page: Int, pages: Int, s: io.github.karlagathon.signumpdf.data.DocumentSession, clean: Boolean, moving: Boolean, onGo: () -> Unit) {
    if (pages <= 1) return
    var seen by remember { mutableStateOf(false) }; var last by remember { mutableIntStateOf(page) }; var touched by remember { mutableIntStateOf(0) }
    LaunchedEffect(page, moving, clean, touched) {
        if (!clean) { seen = false; last = page; return@LaunchedEffect }
        if (moving || page != last || touched > 0) { last = page; seen = true }
        if (seen && !moving) { kotlinx.coroutines.delay(3000); seen = false; touched = 0 }
    }
    val a by animateFloatAsState(if (seen && clean) 1f else 0f, tween(if (seen) 120 else 450), label = "page180")
    if (a < .02f) return
    PageNo185(s, page, pages, Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.displayCutout).padding(top = 6.dp, end = 10.dp).alpha(a), "page180", { touched++ }, onGo)
}

/** 1.8.5 (owner 29.12.2026): the ribbon always stands beside the page number, in every way of reading; gold = this page is marked, one touch sets it and takes it away */
@Composable
internal fun PageNo185(s: io.github.karlagathon.signumpdf.data.DocumentSession, page: Int, pages: Int, modifier: Modifier, tag: String = "page185", onTouch: () -> Unit = {}, onGo: () -> Unit) {
    if (pages <= 1) return
    val marked = page in s.marks185; val go = stringResource(R.string.go_to_page); val mark = stringResource(if (marked) R.string.m180_unmark else R.string.bookmark_add); val edge = Color(0xFFA88F5B); val ground = Color(0xF2222120)
    Row(modifier.testTag(tag), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Switch, onClickLabel = mark) { toggleMark185(s, page); onTouch() }
            .semantics { contentDescription = mark; selected = marked }.testTag("${tag}_mark"), contentAlignment = Alignment.Center) {
            Box(Modifier.size(38.dp).clip(CircleShape).then(if (marked) Modifier.background(Champagne.Fill) else Modifier.background(ground).border(1.dp, edge, CircleShape)), contentAlignment = Alignment.Center) { Icon(if (marked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, null, tint = if (marked) Champagne.Ink else Champagne.Soft, modifier = Modifier.size(22.dp)) } }
        Box(Modifier.heightIn(min = 48.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClickLabel = go, onClick = onGo).testTag(if (tag == "page185") "page_counter145" else "${tag}_go"), contentAlignment = Alignment.Center) {
            Text("${page + 1} / $pages", color = Color.White, fontSize = with(LocalDensity.current) { 15.dp.toSp() }, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(ground).border(1.dp, edge, RoundedCornerShape(18.dp)).padding(horizontal = 13.dp, vertical = 8.dp)) }
    }
}

/** sets or takes away the bookmark of a page; in a signed document it is said once that the PDF itself is not touched */
internal fun toggleMark185(s: io.github.karlagathon.signumpdf.data.DocumentSession, page: Int) {
    val on = page !in s.marks185; s.setMarks185(Marks180.toggle(s.marks185, page))
    if (on && s.marksStay185 && Prefs.showHint("marks185", 3)) { Prefs.bumpHint("marks185"); io.github.karlagathon.signumpdf.ui.App.toast(io.github.karlagathon.signumpdf.ui.App.str(R.string.x185_marks_stay)) }
}

/** Pure (tested): below the chosen words, above them when there is no room, else in the middle; never out of the screen */
internal object Near180 {
    fun y(top: Float, bottom: Float, h: Int, room: Int, air: Float): Int = when { bottom + air + h <= room - air / 2 -> (bottom + air).roundToInt(); top - air / 2 - h >= 0 -> (top - air / 2 - h).roundToInt(); else -> ((room - h) / 2).coerceAtLeast(0) }.coerceIn(0, (room - h).coerceAtLeast(0))
    /** the words were rolled out of the screen: the menu goes with them and comes back with them */
    fun seen(top: Float, bottom: Float, room: Int): Boolean = bottom > 0f && top < room
    /** left edge: under the middle of the words, but beside the icons of the document ([from]..[to] is free) */
    fun x(middle: Float, w: Int, from: Int, to: Int): Int = (middle - w / 2).roundToInt().coerceIn(from, (to - w).coerceAtLeast(from))
}

/**
 * The marks right beside the chosen words: one touch and it is done. [at] = the words in the window, [who] = which words.
 * Owner 27.12.2026 (video): it never lies under the icons, the finger can put it anywhere, Hide puts it away; with the next chosen words it is there again.
 */
@Composable
internal fun BoxScope.QuickMarks180(at: Rect?, who: Any?, onCopy: () -> Unit, dial: Boolean = Prefs.dial179, more: (() -> Unit)? = null, onTool: (MarkTool154) -> Unit) {
    if (at == null) return
    var room by remember { mutableIntStateOf(0) }; var wide by remember { mutableIntStateOf(0) }; var top by remember { mutableFloatStateOf(0f) }; var left by remember { mutableFloatStateOf(0f) }
    var h by remember { mutableIntStateOf(0) }; var w by remember { mutableIntStateOf(0) }; val d = LocalDensity.current
    var away by remember(who) { mutableStateOf(false) }; var hand by remember(who) { mutableStateOf<IntOffset?>(null) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    if (away) return
    Box(Modifier.matchParentSize().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).onSizeChanged { room = it.height; wide = it.width }.onGloballyPositioned { val p = it.positionInWindow(); top = p.y; left = p.x }) {
        if (room == 0 || (hand == null && !Near180.seen(at.top - top, at.bottom - top, room))) return@Box
        val edge = with(d) { 8.dp.roundToPx() }; val icons = if (dial) with(d) { 58.dp.roundToPx() } else edge
        val from = if (rtl) edge else icons; val to = wide - (if (rtl) icons else edge)
        val shape = RoundedCornerShape(16.dp); val cell = with(d) { (((to - from).toDp() - 10.dp) / (if (more == null) 5 else 6)).coerceAtMost(72.dp) }
        val place = hand ?: IntOffset(Near180.x(at.center.x - left, w, from, to), Near180.y(at.top - top, at.bottom - top, h, room, with(d) { 26.dp.toPx() }))
        val now by rememberUpdatedState(place)
        Column(Modifier.align(androidx.compose.ui.BiasAbsoluteAlignment(-1f, -1f)).absoluteOffset { if (h == 0) IntOffset(-9999, 0) else place }
            .onSizeChanged { h = it.height; w = it.width }.shadow(10.dp, shape).clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFFA88F5B), shape)
            // the whole menu can be taken with the finger; a tap still belongs to the icon under it
            // (the way is added up here: several movements come between two pictures of the screen, none of them may be lost)
            .pointerInput(who, from, to, room) { var x = 0f; var y = 0f
                detectDragGestures(onDragStart = { x = now.x.toFloat(); y = now.y.toFloat() }) { ch, by -> ch.consume()
                    x = (x + by.x).coerceIn(from.toFloat(), (to - w).coerceAtLeast(from).toFloat()); y = (y + by.y).coerceIn(0f, (room - h).coerceAtLeast(0).toFloat()); hand = IntOffset(x.roundToInt(), y.roundToInt()) } }
            .clickable(remember { MutableInteractionSource() }, null) {}.padding(horizontal = 4.dp).testTag("marks180")) {
            val moveName = stringResource(R.string.dp_move)
            Box(Modifier.width(cell * (if (more == null) 5 else 6)).heightIn(min = 34.dp).semantics { contentDescription = moveName }.testTag("marks180_grip")) {
                Box(Modifier.align(Alignment.Center).size(46.dp, 5.dp).clip(CircleShape).background(Color(0xFFA39A86)))
                io.github.karlagathon.signumpdf.ui.components.Hide180(Modifier.align(Alignment.CenterEnd).testTag("marks180_hide"), onHide = { away = true }, again = false)
            }
            Row {
                @Composable fun one(icon: ImageVector, label: Int, tag: String, run: () -> Unit) { val name = stringResource(label)
                    Column(Modifier.width(cell).heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = name, onClick = run).testTag(tag).padding(top = 3.dp, bottom = 7.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(icon, null, tint = Champagne.Soft, modifier = Modifier.size(24.dp)); AdaptiveLabel(name, Color.White, Modifier.padding(horizontal = 2.dp, vertical = 2.dp), maxSp = 12f, minSp = 8f, lines = 1) } }
                MarkTool154.entries.forEach { t -> one(t.icon, t.label, "marks180_${t.name}") { io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("MARK_${t.name}"); onTool(t) } }
                one(Icons.Outlined.ContentCopy, R.string.sel_copy_short, "marks180_copy", onCopy)
                if (more != null) one(Icons.Outlined.MoreHoriz, R.string.more, "marks180_more", more)
            }
        }
    }
}
