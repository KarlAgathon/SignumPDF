package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Pages
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.ZoomIn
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * 1.8.5 (owner 29.12.2026, mockup "Reorder"): one window for the order of every menu. Four buttons on top, the menu as it will look, and below
 * the lines that are dragged; the eye hides an icon. The small slider in a menu opens the same window at that menu.
 */
internal class Part185(val key: String, val name: Int, val items: List<Triple<String, Any, Int>>)
internal class Menu185(val id: String, val icon: ImageVector, val name: Int, val parts: List<Part185>)

internal object Order185 {
    private fun i(key: String, icon: Any, name: Int) = Triple(key, icon, name)
    val MENUS = listOf(
        Menu185("doc180", Icons.Outlined.MoreHoriz, R.string.m180_document, listOf(
            Part185("save", R.string.m180_save_share, listOf(i("save", Icons.Outlined.Save, R.string.save), i("share", Icons.Outlined.Share, R.string.share), i("print", Icons.Outlined.Print, R.string.t_print), i("star", Icons.Outlined.StarBorder, R.string.m180_favourite))),
            Part185("find", R.string.m180_find_pages, listOf(i("search", Icons.Outlined.Search, R.string.search), i("goto", Icons183.Page, R.string.w160_page), i("notes", Icons153.Note, R.string.d153_fan_notes), i("pages", Icons183.Arrange, R.string.v183_arrange),
                i("view", Icons.Outlined.ViewDay, R.string.v182_view), i("contents", Icons.AutoMirrored.Outlined.List, R.string.d154_contents), i("versions", Icons.Outlined.History, R.string.versions_title))),
            Part185("read", R.string.m180_read, listOf(i("read", Icons153.Book, R.string.d153_fan_read), i("aloud", Icons.AutoMirrored.Outlined.VolumeUp, R.string.d154_aloud), i("night", Icons.Outlined.DarkMode, R.string.reader_night), i("lens", Icons.Outlined.ZoomIn, R.string.d159_lens),
                i("smart", Icons.Outlined.AutoStories, R.string.w160_smart))))),
        Menu185("insert180", Icons.Outlined.Add, R.string.insert, listOf(
            Part185("add", R.string.m180_add, listOf(i("text", Icons.Outlined.TextFields, R.string.text), i("shapes", Icons.Outlined.Category, R.string.mk_shapes), i("photo", Icons.Outlined.Image, R.string.b144_photo), i("draw", Icons.Outlined.Gesture, R.string.draw),
                i("comment", Icons.Outlined.ChatBubbleOutline, R.string.comment), i("paste", Icons.Outlined.ContentPaste, R.string.paste))),
            Part185("sign", R.string.m180_sign_fill, listOf(i("signature", Icons.Outlined.Draw, R.string.signature), i("stamp", Icons.Outlined.Verified, R.string.mk_stamp), i("date", Icons.Outlined.Event, R.string.b144_date), i("time", Icons.Outlined.Schedule, R.string.b144_time),
                i("smartfill", Icons.Outlined.AutoFixHigh, R.string.b144_smartfill), i("watermark", Icons.Outlined.WaterDrop, R.string.b144_watermark))))),
        Menu185("text180", Icons.Outlined.TextFields, R.string.text, listOf(
            Part185("style", R.string.m180_style, listOf(i("bold", Icons.Outlined.FormatBold, R.string.bold), i("italic", Icons.Outlined.FormatItalic, R.string.italic), i("underline", Icons.Outlined.FormatUnderlined, R.string.underline), i("strike", Icons.Outlined.FormatStrikethrough, R.string.strikeout),
                i("marker", Icons.Outlined.BorderColor, R.string.highlight), i("colour", Icons.Outlined.Palette, R.string.sel_colour), i("case", "Aa", R.string.d159_bar_case), i("dashed", Icons.Outlined.MoreHoriz, R.string.d159_bar_dashed))),
            Part185("para", R.string.x185_paragraph, listOf(i("align", Icons.AutoMirrored.Outlined.FormatAlignLeft, R.string.x185_align), i("bullets", Icons.AutoMirrored.Outlined.FormatListBulleted, R.string.l145_bullets), i("list", Icons.Outlined.FormatListNumbered, R.string.l145_list), i("all", Icons.Outlined.SelectAll, R.string.w160_all))))),
        Menu185("text180", Icons.Outlined.SelectAll, R.string.x185_selected, listOf(
            Part185("edit", R.string.m180_edit, listOf(i("change", Icons153.Pen, R.string.d153_change), i("copy", Icons.Outlined.ContentCopy, R.string.sel_copy_short), i("cut", Icons.Outlined.ContentCut, R.string.b144_cut), i("note", Icons153.Note, R.string.note), i("paste", Icons.Outlined.ContentPaste, R.string.paste),
                i("duplicate", Icons.Outlined.FilterNone, R.string.duplicate), i("arrange", Icons.Outlined.Layers, R.string.n165_layers), i("pages", Icons.Outlined.Pages, R.string.n165_repeat), i("undo", Icons.AutoMirrored.Outlined.Undo, R.string.undo))),
            Part185("read", R.string.m180_read, listOf(i("translate", Icons.Outlined.Translate, R.string.translate), i("aloud", Icons.AutoMirrored.Outlined.VolumeUp, R.string.d154_aloud), i("lens", Icons.Outlined.ZoomIn, R.string.d159_lens), i("print", Icons.Outlined.Print, R.string.t_print), i("find", Icons.Outlined.Search, R.string.search))),
            Part185("safe", R.string.g_security, listOf(i("redact", Icons.Outlined.Block, R.string.x185_redact), i("cover", Icons.Outlined.CropSquare, R.string.b144_cover), i("lock", Icons.Outlined.Lock, R.string.x185_lock), i("clean", Icons.Outlined.CleaningServices, R.string.x185_clean), i("sign", Icons.Outlined.Draw, R.string.t_sign))))))
    /** which of the four a menu is: the text menu is two of them, told apart by its lines */
    fun of(id: String, keys: List<String>): Int = if (id == "text180") (if ("safe" in keys) 3 else 2) else MENUS.indexOfFirst { it.id == id }
    /** the saved order together with everything that is new; what does not exist any more is forgotten */
    fun now(saved: List<Pair<String, Boolean>>?, keys: List<String>): List<Pair<String, Boolean>> =
        if (saved == null) keys.map { it to true } else saved.filter { it.first in keys } + keys.filter { k -> saved.none { it.first == k } }.map { it to true }
}

/** [id] = the menu it was opened from ("" = from All tools); a menu that is none of the four (picture, shape) stands in front with its [title] */
@Composable
fun Reorder185(id: String, title: String, groups: List<Group180>, onClose: () -> Unit) {
    val start = remember { if (id.isEmpty()) 0 else Order185.of(id, groups.map { it.key }) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(start) }
    val rev = Prefs.orderRevision180
    @Composable fun menu(n: Int): Triple<String, String, List<Group180>> = if (n < 0) Triple(id, title, groups.filter { it.body == null && it.items.isNotEmpty() })
        else Order185.MENUS[n].let { m -> Triple(m.id, stringResource(m.name), m.parts.map { p -> Group180(p.key, stringResource(p.name), p.items.map { (k, icon, name) ->
            BarItem157(k, icon as? ImageVector, stringResource(name).removePrefix("•").trim(), draw = (icon as? String)?.let { t -> { Text(t, color = Champagne.Soft, fontSize = with(LocalDensity.current) { 19.dp.toSp() }, fontWeight = FontWeight.Bold, maxLines = 1) } }) { } }) }) }
    val (mid, _, list) = menu(tab)
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val lying = fit157().lying
        val tabs: @Composable (Modifier) -> Unit = { m -> Row(m, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            (if (start < 0) listOf(-1) else emptyList<Int>()).plus(Order185.MENUS.indices).forEach { n -> val on = n == tab; val shape = RoundedCornerShape(14.dp); val name = menu(n).second
                Column(Modifier.weight(1f).height(66.dp).clip(shape).background(if (on) Champagne.Chosen else Color.Transparent).border(if (on) 2.dp else 1.dp, if (on) Champagne.Soft else Color(0xFF34343A), shape).clickable(role = Role.Tab) { tab = n }.semantics { selected = on }.testTag("order185_tab$n").padding(horizontal = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(if (n < 0) Icons.Outlined.Category else Order185.MENUS[n].icon, null, tint = if (on) Champagne.Soft else Color(0xFFA9A497), modifier = Modifier.size(24.dp))
                    AdaptiveLabel(name, if (on) Champagne.Soft else Color(0xFFC9C5BC), Modifier.fillMaxWidth().padding(top = 3.dp), maxSp = 14.5f, minSp = 9f, lines = 1) } } } }
        val preview: @Composable (Modifier) -> Unit = { m -> val shape = RoundedCornerShape(18.dp)
            Column(m.fillMaxWidth().clip(shape).background(Ground180).border(1.dp, Color(0xFFA88F5B), shape).padding(start = 12.dp, end = 12.dp, top = 9.dp, bottom = 12.dp).testTag("order185_preview")) {
                Text(stringResource(R.string.x185_look), color = Color(0xFFA9A497), fontSize = 13.5.sp, lineHeight = 17.sp)
                rev.let { _ -> list.take(if (lying) 1 else 2).forEach { g -> val shown = Place180.arrange(g.items, Prefs.order180("${mid}_${g.key}")) { it.key }.take(4)
                    g.name?.let { Caption180(it) }
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { shown.forEach { e -> Column(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(13.dp)).background(Tile180), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        if (e.draw != null) e.draw.invoke() else if (e.icon != null) Icon(e.icon, null, tint = Champagne.Soft, modifier = Modifier.size(22.dp))
                        AdaptiveLabel(e.label, Color.White, Modifier.fillMaxWidth().padding(horizontal = 2.dp), maxSp = 12f, minSp = 8.5f, lines = 1) } }; repeat(4 - shown.size) { Spacer(Modifier.weight(1f)) } } } }
            } }
        val lines: @Composable () -> Unit = { Text(stringResource(R.string.m180_order_sub), color = Color(0xFFB5B0A3), fontSize = 14.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
            key(tab) { list.forEach { g -> key(g.key) { Lines185("${mid}_${g.key}", g) } } }; Spacer(Modifier.height(16.dp)) }
        Column(Modifier.fillMaxSize().background(Color(0xFF0A0A0B)).windowInsetsPadding(WindowInsets.safeDrawing).testTag("order185")) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Round180(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), Modifier.size(48.dp).testTag("order185_back"), plain = true, run = onClose)
                Text(stringResource(R.string.d159_bar_tune), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 6.dp))
                Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button) { list.forEach { Prefs.putOrder180("${mid}_${it.key}", null) } }.testTag("order180_reset").padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.reset), color = Champagne.Soft, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
            }
            if (lying) Row(Modifier.weight(1f).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { tabs(Modifier.fillMaxWidth()); preview(Modifier.padding(vertical = 12.dp)) }
                key(tab) { Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { lines() } }
            } else Column(Modifier.weight(1f).align(Alignment.CenterHorizontally).widthIn(max = 640.dp).padding(horizontal = 14.dp)) {
                tabs(Modifier.fillMaxWidth()); preview(Modifier.padding(top = 12.dp)); key(tab) { Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).testTag("order185_lines")) { lines() } } }
        }
    }
}

/** the lines of one part: dragged with the handle, hidden with the eye */
@Composable
private fun Lines185(pref: String, g: Group180) {
    val keys = g.items.map { it.key }
    var now by remember { mutableStateOf(Order185.now(Prefs.order180(pref), keys)) }
    val saved = Prefs.order180(pref); LaunchedEffect(saved) { if (saved == null) now = keys.map { it to true } }
    fun put(l: List<Pair<String, Boolean>>, save: Boolean) { now = l; if (save) Prefs.putOrder180(pref, l + Prefs.order180(pref).orEmpty().filter { o -> o.first !in keys }) }
    if (g.name != null) Caption180(g.name)
    var held by remember { mutableStateOf<String?>(null) }; var off by remember { mutableFloatStateOf(0f) }
    val high = with(LocalDensity.current) { 52.dp.toPx() }; val grip = with(LocalDensity.current) { 54.dp.toPx() }; val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val latest by rememberUpdatedState(now); val store by rememberUpdatedState<(List<Pair<String, Boolean>>, Boolean) -> Unit>({ l, save -> put(l, save) })
    // the whole part listens, not the single line: a line changes its place while it is dragged
    Column(Modifier.fillMaxWidth().pointerInput(pref, rtl) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false); val x = if (rtl) size.width - down.position.x else down.position.x
            val k = latest.getOrNull((down.position.y / high).toInt())?.first
            if (x > grip || k == null) return@awaitEachGesture
            down.consume(); held = k; off = 0f; var list = latest
            while (true) {
                val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!ch.pressed) break
                off += ch.positionChange().y; ch.consume()
                val i = list.indexOfFirst { it.first == k }; val to = if (off > high * .55f) i + 1 else if (off < -high * .55f) i - 1 else i
                if (to != i && to in list.indices) { off += if (to > i) -high else high; list = list.toMutableList().apply { add(to, removeAt(i)) }; store(list, true) }
            }
            held = null; off = 0f
        }
    }.testTag("order185_part_$pref")) {
    now.forEach { (k, on) -> val e = g.items.first { it.key == k }
        key(k) { val mine = held == k
            Box(Modifier.fillMaxWidth().zIndex(if (mine) 1f else 0f).height(52.dp).graphicsLayer { translationY = if (held == k) off else 0f }.padding(vertical = 2.5.dp)) { Row(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).then(if (mine) Modifier.background(Champagne.Fill) else Modifier.background(Tile180)).testTag("order180_$k"), verticalAlignment = Alignment.CenterVertically) {
                val ink = if (mine) Champagne.Ink else Champagne.Line
                Box(Modifier.size(48.dp).systemGestureExclusion().testTag("order180_drag_$k"), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.DragHandle, stringResource(R.string.dp_move), tint = ink, modifier = Modifier.size(25.dp)) }
                Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { if (e.draw != null) e.draw.invoke() else if (e.icon != null) Icon(e.icon, null, tint = ink, modifier = Modifier.size(24.dp)) }
                Text(e.label, color = if (mine) Champagne.Ink else Color.White.copy(alpha = if (on) 1f else .45f), fontSize = 17.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                val see = stringResource(if (on) R.string.sr_hide else R.string.m180_show)
                Box(Modifier.size(52.dp, 47.dp).clip(CircleShape).clickable(role = Role.Switch, onClickLabel = see) { put(now.map { if (it.first == k) k to !on else it }, true) }.semantics { contentDescription = see; selected = on }.testTag("order180_eye_$k"), contentAlignment = Alignment.Center) {
                    Icon(if (on) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff, null, tint = if (mine) Champagne.Ink else if (on) Champagne.Line else Color(0xFF8A8A8F), modifier = Modifier.size(24.dp)) }
            } }
        }
    }
    }
}
