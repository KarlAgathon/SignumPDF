package io.github.karlagathon.signumpdf.ui.read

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
internal fun BoxScope.PageTag180(page: Int, pages: Int, key: String?, clean: Boolean, moving: Boolean, onGo: () -> Unit) {
    if (pages <= 1) return
    var seen by remember { mutableStateOf(false) }; var last by remember { mutableIntStateOf(page) }; var touched by remember { mutableIntStateOf(0) }
    LaunchedEffect(page, moving, clean, touched) {
        if (!clean) { seen = false; last = page; return@LaunchedEffect }
        if (moving || page != last || touched > 0) { last = page; seen = true }
        if (seen && !moving) { kotlinx.coroutines.delay(3000); seen = false; touched = 0 }
    }
    val a by animateFloatAsState(if (seen && clean) 1f else 0f, tween(if (seen) 120 else 450), label = "page180")
    if (a < .02f) return
    val marked = key != null && page in Prefs.bookmarks180(key)
    val go = stringResource(R.string.go_to_page); val mark = stringResource(if (marked) R.string.m180_unmark else R.string.bookmark_add); val edge = Color(0xFFA88F5B); val ground = Color(0xF2222120)
    Row(Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.displayCutout).padding(top = 6.dp, end = 10.dp).alpha(a).testTag("page180"), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        if (key != null) Box(Modifier.size(46.dp).clickable(MutableInteractionSource(), null, role = Role.Switch, onClickLabel = mark) { Prefs.putBookmarks180(key, Marks180.toggle(Prefs.bookmarks180(key), page)); touched++ }
            .semantics { contentDescription = mark; selected = marked }.testTag("page180_mark"), contentAlignment = Alignment.Center) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(ground).border(1.dp, edge, CircleShape), contentAlignment = Alignment.Center) { Icon(if (marked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, null, tint = Champagne.Soft, modifier = Modifier.size(21.dp)) } }
        Box(Modifier.heightIn(min = 46.dp).clickable(MutableInteractionSource(), null, role = Role.Button, onClickLabel = go, onClick = onGo).testTag("page180_go"), contentAlignment = Alignment.Center) {
            Text("${page + 1} / $pages", color = Color.White, fontSize = with(LocalDensity.current) { 15.dp.toSp() }, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(ground).border(1.dp, edge, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) }
    }
}

/** Pure (tested): below the chosen words, above them when there is no room, else in the middle */
internal object Near180 { fun y(top: Float, bottom: Float, h: Int, room: Int, air: Float): Int = when { bottom + air + h <= room - air / 2 -> (bottom + air).roundToInt(); top - air / 2 - h >= 0 -> (top - air / 2 - h).roundToInt(); else -> ((room - h) / 2).coerceAtLeast(0) } }

/** the marks right beside the chosen words: one touch and it is done. [at] = the words in the window */
@Composable
internal fun BoxScope.QuickMarks180(at: Rect?, onCopy: () -> Unit, more: (() -> Unit)? = null, onTool: (MarkTool154) -> Unit) {
    if (at == null) return
    var room by remember { mutableIntStateOf(0) }; var wide by remember { mutableIntStateOf(0) }; var top by remember { mutableFloatStateOf(0f) }; var left by remember { mutableFloatStateOf(0f) }
    var h by remember { mutableIntStateOf(0) }; var w by remember { mutableIntStateOf(0) }; val d = LocalDensity.current
    Box(Modifier.matchParentSize().onSizeChanged { room = it.height; wide = it.width }.onGloballyPositioned { val p = it.positionInWindow(); top = p.y; left = p.x }) {
        if (room == 0) return@Box
        val shape = RoundedCornerShape(16.dp); val cell = with(d) { ((wide.toDp() - 24.dp) / (if (more == null) 5 else 6)).coerceAtMost(72.dp) }
        Row(Modifier.align(androidx.compose.ui.BiasAbsoluteAlignment(-1f, -1f)).absoluteOffset { if (h == 0) IntOffset(-9999, 0) else IntOffset((at.center.x - left - w / 2).roundToInt().coerceIn(8.dp.roundToPx(), (wide - w - 8.dp.roundToPx()).coerceAtLeast(8.dp.roundToPx())), Near180.y(at.top - top, at.bottom - top, h, room, 26.dp.toPx())) }
            .onSizeChanged { h = it.height; w = it.width }.shadow(10.dp, shape).clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFFA88F5B), shape).padding(horizontal = 4.dp).testTag("marks180")) {
            @Composable fun one(icon: ImageVector, label: Int, tag: String, run: () -> Unit) { val name = stringResource(label)
                Column(Modifier.width(cell).heightIn(min = 60.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = name, onClick = run).testTag(tag).padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(icon, null, tint = Champagne.Soft, modifier = Modifier.size(24.dp)); AdaptiveLabel(name, Color.White, Modifier.padding(horizontal = 2.dp, vertical = 2.dp), maxSp = 12f, minSp = 8f, lines = 1) } }
            MarkTool154.entries.forEach { t -> one(t.icon, t.label, "marks180_${t.name}") { onTool(t) } }
            one(Icons.Outlined.ContentCopy, R.string.sel_copy_short, "marks180_copy", onCopy)
            if (more != null) one(Icons.Outlined.MoreHoriz, R.string.more, "marks180_more", more)
        }
    }
}
