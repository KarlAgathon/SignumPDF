package io.github.karlagathon.signumpdf.ui.workspace

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LineWeight
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Pageview
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.MarkupType
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.components.BarItem157
import io.github.karlagathon.signumpdf.ui.components.DragList149
import io.github.karlagathon.signumpdf.ui.components.DragOrder149
import io.github.karlagathon.signumpdf.ui.components.DragRow149
import io.github.karlagathon.signumpdf.ui.components.Entry157
import io.github.karlagathon.signumpdf.ui.components.FloatBar157
import io.github.karlagathon.signumpdf.ui.components.Menu165
import io.github.karlagathon.signumpdf.ui.components.Icons153
import io.github.karlagathon.signumpdf.ui.components.Line157
import io.github.karlagathon.signumpdf.ui.components.MarkExtra154
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlinx.coroutines.launch

/*
 * 1.5.9 (owner 23.12.2026, mockups "Jedna traka"): ONE bar, always the same one. Text chosen on the page: everything for text in one
 * row that is swiped left and right. Nothing chosen: the three dots open the same bar for the whole document. A command with choices
 * of its own (Insert, shapes, Save) shows them in the same bar with "Back" in front. Order and on / off are the user's choice.
 */

/** an entry that can be put in another place or switched off */
internal class Opt159(val key: String, val icon: ImageVector, val label: Int)

internal object One159 {
    val TEXT = listOf(
        Opt159("HIGHLIGHT", Icons.Outlined.BorderColor, R.string.highlight), Opt159("UNDERLINE", Icons.Outlined.FormatUnderlined, R.string.underline),
        Opt159("x_move", Icons.Outlined.OpenWith, R.string.dp_move), Opt159("x_change", Icons153.Pen, R.string.d153_change), Opt159("x_copy", Icons.Outlined.ContentCopy, R.string.sel_copy_short), Opt159("x_lens", Icons.Outlined.ZoomIn, R.string.d159_lens),
        Opt159("NOTE", Icons153.Note, R.string.note), Opt159("colour", Icons.Outlined.Palette, R.string.sel_colour), Opt159("STRIKE", Icons.Outlined.FormatStrikethrough, R.string.strikeout),
        Opt159("x_all", Icons.Outlined.SelectAll, R.string.w160_all), Opt159("x_erase", Icons.Outlined.Backspace, R.string.sel_erase_short), Opt159("x_translate", Icons.Outlined.Translate, R.string.translate),
        Opt159("x_aloud", Icons.AutoMirrored.Outlined.VolumeUp, R.string.d154_aloud), Opt159("opacity", Icons.Outlined.Opacity, R.string.opacity), Opt159("width", Icons.Outlined.LineWeight, R.string.i145_thickness),
        Opt159("x_case", Icons.Outlined.TextFields, R.string.d159_bar_case), Opt159("x_dashed", Icons.Outlined.MoreHoriz, R.string.d159_bar_dashed), Opt159("x_print", Icons.Outlined.Print, R.string.t_print))
    /** 1.6.1: what is used most stands in front; what does not belong to the first eight waits under "More" */
    val DOC = listOf(
        Opt159("edit", Icons153.Pen, R.string.document_edit), Opt159("insert", Icons.Outlined.AddCircleOutline, R.string.insert), Opt159("sign", Icons.Outlined.Draw, R.string.t_sign), Opt159("lens", Icons.Outlined.ZoomIn, R.string.d159_lens),
        Opt159("star", Icons.Outlined.StarBorder, R.string.w161_star), Opt159("search", Icons.Outlined.Search, R.string.search), Opt159("save", Icons.Outlined.Save, R.string.save), Opt159("share", Icons.Outlined.Share, R.string.share),
        Opt159("undo", Icons.AutoMirrored.Outlined.Undo, R.string.undo), Opt159("print", Icons.Outlined.Print, R.string.t_print), Opt159("notes", Icons153.Note, R.string.d153_fan_notes), Opt159("read", Icons153.Book, R.string.d153_fan_read),
        Opt159("mark", Icons.Outlined.BorderColor, R.string.d154_mark), Opt159("contents", Icons.AutoMirrored.Outlined.List, R.string.d154_contents), Opt159("goto", io.github.karlagathon.signumpdf.ui.components.Icons183.Page, R.string.w160_page), Opt159("aloud", Icons.AutoMirrored.Outlined.VolumeUp, R.string.d154_aloud),
        Opt159("look", Icons.Outlined.FormatSize, R.string.sr_look), Opt159("smart", Icons.Outlined.AutoStories, R.string.w160_smart), Opt159("night", Icons.Outlined.DarkMode, R.string.reader_night),
        Opt159("redo", Icons.AutoMirrored.Outlined.Redo, R.string.redo), Opt159("tools", Icons153.Bars, R.string.d153_fan_tools))
    const val FRONT = 8
    val PICTURE = listOf(
        Opt159("move", Icons.Outlined.OpenWith, R.string.dp_move), Opt159("size", Icons.Outlined.PhotoSizeSelectLarge, R.string.d150_look_size), Opt159("turn", Icons.AutoMirrored.Outlined.RotateRight, R.string.scan_rotate),
        Opt159("swap", Icons.Outlined.FindReplace, R.string.replace_image), Opt159("colour", Icons.Outlined.Palette, R.string.sel_colour), Opt159("remove", Icons.Outlined.Delete, R.string.remove))

    /** Pure (tested): the entries that are offered now, in the user's order and without what was switched off */
    fun <T> pick(layout: List<Pair<String, Boolean>>, now: List<T>, key: (T) -> String): List<T> {
        val by = now.associateBy(key); val known = layout.map { it.first }.toSet()
        return layout.filter { it.second }.mapNotNull { by[it.first] } + now.filter { key(it) !in known }
    }
    /** Pure (tested): one step back inside the bar; null = the bar closes */
    fun back(row: String): String? = when (row) { "doc" -> null; "shapes", "date", "time" -> "insert"; else -> "doc" }
}

@Composable
internal fun <T> pick159(name: String, all: List<Opt159>, now: List<T>, key: (T) -> String): List<T> {
    @Suppress("UNUSED_VARIABLE") val rev = Prefs.barRevision145
    return One159.pick(Prefs.barLayout145(name, all.map { it.key }), now, key)
}

/** what the bar needs from the document screen */
internal class Does159(
    val bars: BarHooks, val flat: Boolean, val speaking: Boolean, val speak: (TextSel) -> Unit, val translate: (TextSel) -> Unit, val page: () -> Int,
    val edit: () -> Unit, val leave: () -> Unit, val look: () -> Unit, val mark: () -> Unit, val lens: () -> Unit,
)

internal fun speakText159(st: WsState, actions: DocActions, speaker: Lazy<Speaker>, speaking: Boolean, ts: TextSel) {
    if (!actions.redactionGate() || st.s.info?.canCopy != true) return
    if (speaking) { speaker.value.stop(); return }
    val t = st.scans[st.scanKey(ts.page)]?.let { sc -> selectionText(sc, ts) }.orEmpty()
    if (t.isBlank()) App.toast(App.str(R.string.tts_nothing)) else { App.toast(App.str(R.string.tts_starting)); speaker.value.speak(t) }
}

internal fun translateText159(st: WsState, actions: DocActions, ts: TextSel) {
    if (!actions.redactionGate() || st.s.info?.canCopy != true) return
    val t = st.scans[st.scanKey(ts.page)]?.let { sc -> selectionText(sc, ts) }.orEmpty()
    if (t.isBlank()) App.toast(App.str(R.string.tts_nothing)) else { st.textSel = null; st.dialog = Dlg.TranslatePick(t) }
}

/** word → whole line → whole page */
internal fun widen159(st: WsState, ts: TextSel) {
    val chars = st.scans[st.scanKey(ts.page)]?.chars.orEmpty()
    if (chars.isEmpty()) return
    val tops = FloatArray(chars.size) { chars[it].box.top }; val bottoms = FloatArray(chars.size) { chars[it].box.bottom }
    val (a, b) = SelectAll147.widen(ts.a, ts.b, chars.size) { SelectAll147.lineOf(tops, bottoms, it) }
    st.textSel = TextSel(ts.page, a, b)
}

/** everything for chosen text that is not a mark; the same entries while reading and while editing */
@Composable
internal fun textExtras159(st: WsState, actions: DocActions, ts: TextSel): List<MarkExtra154> {
    val s = st.s; val d = st.does159
    val may = s.info?.canModify == true; val copy = s.info?.canCopy == true
    val label = One159.TEXT.associate { it.key to stringResource(it.label) }; val stop = stringResource(R.string.sel_stop_short)
    fun e(key: String, run: () -> Unit) = MarkExtra154(key.removePrefix("x_"), One159.TEXT.first { it.key == key }.icon, label.getValue(key), run)
    return listOfNotNull(
        // the text is taken by the finger at once, the pad with the arrows is one touch away
        if (may) e("x_move") { d?.edit?.invoke(); st.quick179 = true; st.bar179 = false; st.group161 = "move"; actions.liftSelection(ts) } else null,
        if (may) e("x_change") { d?.edit?.invoke(); actions.editSelection(ts) } else null,
        if (copy) e("x_copy") { actions.copySelection(ts) } else null,
        // the magnifier opens right at the chosen words
        if (d != null) e("x_lens") { val n = ts.norm(); val at = st.scans[st.scanKey(ts.page)]?.chars?.getOrNull(n.a)?.box?.let { b -> Triple(ts.page, (b.left + b.right) / 2, (b.top + b.bottom) / 2) }
            st.textSel = null; if (st.editing153) d.leave(); st.lensAt159 = at; st.lensSel173 = n; d.lens() } else null,
        e("x_all") { widen159(st, ts) },
        if (may) e("x_erase") { actions.eraseSelection(ts) } else null,
        if (copy && d != null) e("x_translate") { d.translate(ts) } else null,
        if (copy && d != null) MarkExtra154("aloud", Icons.AutoMirrored.Outlined.VolumeUp, if (d.speaking) stop else label.getValue("x_aloud")) { d.speak(ts) } else null,
        if (may) e("x_case") { actions.editSelection(ts, caseOnly = true) } else null,
        if (s.info?.canAnnotate == true) e("x_dashed") { actions.markSelection(ts, MarkupType.DASHED_UNDERLINE, null) } else null,
        if (s.info?.canPrint == true) e("x_print") { actions.printSelection(ts) } else null)
}

/** today and now, ready to be placed */
@Composable
internal fun timeItems159(st: WsState, which: String): List<Item144> {
    val ctx = LocalContext.current; val locale = LocalConfiguration.current.locales[0]
    val now = remember(which) { java.util.Date() }
    return (if (which == "date") listOf("dd.MM.yyyy", "dd/MMMM/yyyy", "dd/MMM/yyyy") else listOf("HH:mm", "HH:mm:ss", "h:mm a", "h:mm:ss a")).map { p ->
        // 01.01.2026 · 01/Januar/2026 · 01/Jan/2026 (month names in the app language, short ones without a dot)
        val raw = java.text.SimpleDateFormat(p, locale).format(now); val text = if ("MMM" in p) raw.replace(".", "") else raw
        Item144("fmt_$p", null, text) { st.closeMenus144(); placeText144(st, ctx, text) }
    }
}

/** the document that is open, as Favourites and Recents know it */
internal fun doc161(s: io.github.karlagathon.signumpdf.data.DocumentSession): io.github.karlagathon.signumpdf.data.RecentDoc? {
    val uri = s.sourceUri?.toString() ?: return null
    return (Prefs.recents + Prefs.favoriteDocs).firstOrNull { it.uri == uri } ?: io.github.karlagathon.signumpdf.data.RecentDoc(uri, s.name, -1L, "application/pdf", System.currentTimeMillis())
}
internal fun star161(s: io.github.karlagathon.signumpdf.data.DocumentSession, on: Boolean) { doc161(s)?.let { Prefs.setFavoriteDoc(it, on) } }

/** 1.6.1: one short line that says what the next touch does, and a gold X; it covers as little as possible */
@Composable
internal fun BoxScope.Ask161(st: WsState, actions: DocActions, h: BarHooks) {
    val text = when { st.newTextStyle != null -> R.string.w161_place_text; st.pendingField != null -> R.string.w161_place_field; st.copied161 -> R.string.w161_copied; else -> R.string.w161_place_it }
    val shape = RoundedCornerShape(20.dp)
    Row(Modifier.align(Alignment.BottomCenter).padding(horizontal = 8.dp, vertical = 8.dp).widthIn(max = 460.dp).fillMaxWidth().clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFF5A5038), shape)
        .padding(start = 14.dp).testTag("ask161"), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.TouchApp, null, tint = Champagne.Soft, modifier = Modifier.size(24.dp))
        Text(stringResource(text), color = Color.White, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp))
        io.github.karlagathon.signumpdf.ui.components.End161(BarItem157("cancel", Icons.Outlined.Close, stringResource(R.string.cancel)) {
            if (st.newTextStyle != null) { h.cancelNewText(); st.textChain = false }; st.pendingField = null; st.pendingPlace = null; st.copied161 = false; st.tool = Tool.SELECT }, "ask161_cancel")
    }
}

/** 1.6.1: "7 / 10" beside the three dots, also while reading; a touch opens "Go to page". One page needs no number. */
@Composable
internal fun PageNo161(page: Int, pages: Int, modifier: Modifier, onOpen: () -> Unit) {
    if (pages <= 1) return
    val label = stringResource(R.string.w160_page)
    Box(modifier.heightIn(min = 44.dp).clickable(interactionSource = null, indication = null, role = Role.Button, onClickLabel = label, onClick = onOpen).testTag("page_counter145"), contentAlignment = Alignment.Center) {
        Text("$page / $pages", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
            modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xE6222120)).border(1.dp, Color(0xFF5A5038), RoundedCornerShape(14.dp)).padding(horizontal = 11.dp, vertical = 6.dp))
    }
}

/** the bar never lies on what was chosen: it steps just above it (or below), and back when it is no longer in the way */
@Composable
internal fun KeepClear159(st: WsState, bar: io.github.karlagathon.signumpdf.ui.components.BarSpot157) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val moving = st.live != null || st.selDragging
    val sel = if (moving) null else st.selectedOverlay(); val native = if (moving) null else st.nativeSel; val text = if (moving) null else st.textSel
    fun look() {
        fun edges(page: Int, top: Float, bottom: Float, over: Float, under: Float): Pair<Float, Float>? = st.pagePlacement[page]?.let { (o, k) -> with(density) { o.y + top * k - over.dp.toPx() to o.y + bottom * k + under.dp.toPx() } }
        bar.clear159 = when {
            // with its handles: turning stands above it
            sel != null -> { val r = Math.toRadians(sel.rotation.toDouble()); val h = ((kotlin.math.abs(kotlin.math.sin(r)) * sel.w + kotlin.math.abs(kotlin.math.cos(r)) * sel.h) / 2).toFloat(); edges(sel.page, sel.cy - h, sel.cy + h, 46f, 20f) }
            native != null -> edges(native.page, native.bounds.top, native.bounds.bottom, 46f, 20f)
            text != null -> st.scans[st.scanKey(text.page)]?.let { sc -> selectionLines(sc, text.norm()) }?.takeIf { it.isNotEmpty() }?.let { l -> edges(text.page, l.minOf { it.top }, l.maxOf { it.bottom }, 6f, 28f) }
            else -> null
        }
    }
    LaunchedEffect(moving, sel, native, text) { if (!moving && !st.knob161) look() }
    // 1.8.5: the page was moved or came nearer meanwhile: a menu put there by hand asks where the chosen thing stands now
    val again by androidx.compose.runtime.rememberUpdatedState { if (!moving) look() }
    androidx.compose.runtime.DisposableEffect(bar) { val mine = { again() }; st.look185 = mine; onDispose { bar.clear159 = null; if (st.look185 === mine) st.look185 = null } }
}

/** the few rows that are neither (typing, placing, drawing): on the page too, never beside it */
@Composable
internal fun BoxScope.EditCard159(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp); var high by remember { mutableStateOf(false) }
    Box(Modifier.align(Alignment.BottomCenter).padding(horizontal = 8.dp, vertical = 8.dp).widthIn(max = 760.dp).fillMaxWidth().onSizeChanged { high = it.height > 24 }
        .then(if (high) Modifier.clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFF5A5038), shape) else Modifier).testTag("edit_card159")) { content() }
}

@Composable
internal fun Lifted159(st: WsState) {
    val (entry, id) = st.lifted159 ?: return
    // not in this effect: it ends as soon as lifted159 is empty, and the page would never be put back
    LaunchedEffect(entry, st.selected) { if (st.selected != id) { st.lifted159 = null; App.scope.launch { st.s.takeBack159(entry) } } }
}

/** the pages that had another page in sight below them when editing began: they keep their height */
@Composable
internal fun heldPages159(st: WsState, list: androidx.compose.foundation.lazy.LazyListState): IntRange = remember(st.editing153) {
    val v = if (st.editing153) list.layoutInfo.visibleItemsInfo else emptyList()
    if (v.size < 2) IntRange.EMPTY else v.first().index until v.last().index
}

/** after Insert was left without choosing anything the page is clean again */
@Composable
internal fun Insert159(st: WsState) {
    val began = st.inserting159 ?: return
    val busy = panel179(st) || st.dialog != null || App.busy != null || st.pendingPlace != null || st.newTextStyle != null || st.newTextDraft != null || st.selected != null || st.tool != Tool.SELECT || st.smartTap || st.smartPick != null || st.sfRun != null || st.region146 != null
    LaunchedEffect(busy) { if (!busy) { kotlinx.coroutines.delay(700); st.inserting159 = null; if (st.editing153 && st.s.current === began) st.does159?.leave?.invoke() } }
}

/** the order of the bar: drag the lines, the gold switch takes an entry away or brings it back */
@Composable
internal fun EditBar159(st: WsState) {
    val start = st.editBar159; if (start < 0) return
    val d = st.does159 ?: return
    var tab by remember { mutableStateOf(start) }
    fun close() { st.editBar159 = -1 }
    val insert = insertItems144(st, d.bars)
    Dialog(::close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val fit = fit157()
        val tabs = listOf(Icons.Outlined.TextFields to R.string.text, Icons.Outlined.AddCircleOutline to R.string.insert, Icons.Outlined.Image to R.string.image, Icons.Outlined.Description to R.string.dm_group_document)
        val name = listOf("text159", "insert", "image159", "doc159")[tab]
        val rows: List<Triple<String, ImageVector?, String>> = when (tab) { 1 -> insert.map { Triple(it.key, it.icon, it.label) }; else -> listOf(One159.TEXT, emptyList(), One159.PICTURE, One159.DOC)[tab].map { Triple(it.key, it.icon, stringResource(it.label)) } }
        val by = rows.associateBy { it.first }; val keys = rows.map { it.first }
        val rev = Prefs.barRevision145
        var layout by remember(name, rev) { mutableStateOf(Prefs.barLayout145(name, keys)) }
        fun store(next: List<Pair<String, Boolean>>) { layout = next; Prefs.setBarLayout145(name, next) }
        @Composable fun choice(i: Int, modifier: Modifier) {
            val on = i == tab; val shape = RoundedCornerShape(16.dp); val (icon, text) = tabs[i]
            Row(modifier.heightIn(min = 50.dp).clip(shape).then(if (on) Modifier.background(Champagne.Chosen).border(2.dp, Champagne.Soft, shape) else Modifier.border(1.dp, Color(0xFF34343A), shape))
                .clickable(role = Role.Tab) { tab = i }.testTag("editbar159_$i").padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, null, tint = if (on) Champagne.Soft else Color.White, modifier = Modifier.size(22.dp))
                io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(stringResource(text), if (on) Champagne.Soft else Color.White, Modifier.weight(1f), maxSp = 16f, minSp = 11f)
            }
        }
        @Composable fun reset(modifier: Modifier) = Row(modifier.heightIn(min = 50.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { Prefs.setBarLayout145(name, null); layout = Prefs.barLayout145(name, keys) }
            .testTag("editbar159_reset").padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            Icon(Icons.Outlined.RestartAlt, null, tint = Champagne.Soft, modifier = Modifier.size(22.dp)); Text(stringResource(R.string.t145_reset), color = Champagne.Soft, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        @Composable fun list(modifier: Modifier) = androidx.compose.runtime.key(name) { Column(modifier.verticalScroll(rememberScrollState()).testTag("editbar159_list")) {
            Text(stringResource(R.string.d159_bar_hint), color = Color(0xFFC9C5BC), fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp))
            DragList149(layout.mapNotNull { (k, on) -> by[k]?.let { DragRow149(k, it.third, it.second, on) } }, onMove = { a, b -> store(DragOrder149.move(layout, a, b)) },
                onToggle = { k -> store(layout.map { if (it.first == k) k to !it.second else it }) }, tagPrefix = "editbar159", surface = Color(0xFF151518))
        } }
        Column(Modifier.fillMaxSize().background(Color(0xFF0A0A0B)).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).testTag("editbar159")) {
            SignumTopBar(stringResource(R.string.t145_customize), onBack = ::close)
            if (fit.lying) Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.width(210.dp).verticalScroll(rememberScrollState()).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tabs.indices.forEach { choice(it, Modifier.fillMaxWidth()) }; reset(Modifier.fillMaxWidth()) }
                list(Modifier.weight(1f).widthIn(max = 720.dp).padding(vertical = 10.dp))
            } else Column(Modifier.weight(1f).align(Alignment.CenterHorizontally).widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 14.dp)) {
                Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tabs.indices.chunked(if (fit.tablet) 4 else 2).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { r.forEach { choice(it, Modifier.weight(1f)) } } } }
                list(Modifier.weight(1f).fillMaxWidth()); reset(Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}
