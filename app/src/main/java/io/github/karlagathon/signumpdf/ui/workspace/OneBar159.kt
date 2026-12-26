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
        Opt159("mark", Icons.Outlined.BorderColor, R.string.d154_mark), Opt159("contents", Icons.AutoMirrored.Outlined.List, R.string.d154_contents), Opt159("goto", Icons.Outlined.Pageview, R.string.w160_page), Opt159("aloud", Icons.AutoMirrored.Outlined.VolumeUp, R.string.d154_aloud),
        Opt159("way", io.github.karlagathon.signumpdf.ui.read.WayIcon157, R.string.d157_way), Opt159("look", Icons.Outlined.FormatSize, R.string.sr_look), Opt159("smart", Icons.Outlined.AutoStories, R.string.w160_smart), Opt159("night", Icons.Outlined.DarkMode, R.string.reader_night),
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
    val edit: () -> Unit, val leave: () -> Unit, val way: () -> Unit, val look: () -> Unit, val mark: () -> Unit, val lens: () -> Unit,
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
        if (d != null && !st.editing153) e("x_lens") { val n = ts.norm(); st.lensAt159 = st.scans[st.scanKey(ts.page)]?.chars?.getOrNull(n.a)?.box?.let { b -> Triple(ts.page, (b.left + b.right) / 2, (b.top + b.bottom) / 2) }
            st.lensSel173 = n; st.textSel = null; d.lens() } else null,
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

/** the bar of the whole document and, inside it, Insert, shapes, date, time and Save */
@Composable
internal fun BoxScope.OneBar159(st: WsState, actions: DocActions) {
    val row = st.one159 ?: return; val d = st.does159 ?: return
    val s = st.s; val info = s.info; val scope = rememberCoroutineScope(); val may = info?.canModify == true
    BackHandler { st.one159 = One159.back(row) }
    fun close(run: () -> Unit) { st.one159 = null; run() }
    /** the thing is placed while editing, where it can be moved, resized and removed */
    fun into(watch: Boolean = true, run: () -> Unit) { st.one159 = null; if (!may) { st.dialog = Dlg.Restricted; return }; d.edit(); st.quick179 = true; st.bar179 = false; if (watch) st.inserting159 = s.current; run() }
    val starred = doc161(s)?.let { Prefs.isFavoriteDoc(it) } == true;
    val night = darkPagesNow(); val back = stringResource(R.string.back); val tune = stringResource(R.string.d159_bar_tune); val original = stringResource(R.string.reader_original)
    val names = (One159.DOC).associate { it.key to stringResource(it.label) }
    fun leave(sc: Screen) { s.lastPage = d.page(); s.sourceUri?.let { Prefs.setPagePosition(it.toString(), d.page()) }; st.one159 = null; App.go(sc) }
    fun of(i: Item144, sub: Boolean = false) = BarItem157(i.key, i.icon, i.label, draw = i.glyph?.let { g -> { g(Champagne.Soft) } }) { if (sub) st.one159 = i.key else into(i.key != "photo") { i.onClick() } }
    val entries: List<BarItem157> = when (row) {
        "insert" -> arrange145("insert", insertItems144(st, d.bars)).filter { it.enabled }.map { of(it, it.key in setOf("shapes", "date", "time")) }
        "shapes" -> shapeItems144(st).map { of(it) }
        "date", "time" -> timeItems159(st, row).map { i -> BarItem157(i.key, if (row == "date") Icons.Outlined.Event else Icons.Outlined.Schedule, i.label) { into { i.onClick() } } }
        "save" -> {
            val nothing = stringResource(R.string.b144_no_changes)
            listOf(BarItem157("save", Icons.Outlined.Save, stringResource(R.string.save)) { close { if (s.dirty || s.current.overlays.isNotEmpty()) actions.saveChecked() else App.toast(nothing) } },
                BarItem157("save_as", Icons.Outlined.SaveAs, stringResource(R.string.save_as)) { close { actions.saveAs() } },
                BarItem157("convert", Icons.Outlined.SwapHoriz, stringResource(R.string.t_convert)) { close { st.dialog = Dlg.SaveFormat } },
                BarItem157("export", Icons.Outlined.FileUpload, stringResource(R.string.export)) { close { st.dialog = Dlg.Export } })
        }
        else -> pick159("doc159", One159.DOC, One159.DOC.filter { o -> when (o.key) {
            "edit", "insert", "sign" -> may; "undo" -> s.canUndo; "redo" -> s.canRedo; "way", "look" -> d.flat; "mark" -> info?.canAnnotate == true; "print" -> info?.canPrint != false; "star" -> doc161(s) != null; else -> true } }) { it.key }.map { o ->
            BarItem157(o.key, if (o.key == "star" && starred) Icons.Outlined.Star else o.icon, if (o.key == "night" && night) original else names.getValue(o.key), on = o.key == "star" && starred, calm = o.key == "star", group = o.key == "insert" || o.key == "save") { when (o.key) {
                "star" -> star161(s, !starred)
                "edit" -> close(d.edit); "insert" -> st.one159 = "insert"; "save" -> st.one159 = "save"
                "undo" -> scope.launch { st.selected = null; s.undo() }; "redo" -> scope.launch { st.selected = null; s.redo() }
                "sign" -> into { st.dialog = Dlg.SigChooser }
                "share" -> close { actions.shareChecked() }; "print" -> close { actions.print() }
                "search" -> close { st.search156.start(d.page()) }; "notes" -> close { st.dialog = Dlg.Annotations }
                "read" -> leave(Screen.Reader(s.id)); "smart" -> leave(Screen.SmartRead(s.id)); "aloud" -> leave(Screen.SmartRead(s.id, autoPlay = true))
                "lens" -> close(d.lens); "mark" -> close(d.mark); "way" -> close(d.way); "look" -> close(d.look)
                "contents" -> close { actions.contents157() }; "goto" -> close { st.dialog = Dlg.GoTo }
                "night" -> Prefs.putDarkPagesMode(if (night) 0 else 2)
                "tools" -> close { st.sheet = true }
            } }
        }
    }
    // 1.6.5: four on the bar, the others under More (the bar itself does that); a row opened out of it shows all
    val order = when (row) { "doc" -> 3; "insert" -> 1; else -> -1 }
    val all = if (order < 0) entries else entries + BarItem157("tune", Icons.Outlined.Tune, tune) { st.editBar159 = order }
    FloatBar157(st.oneBar159, "one159", Icons.Outlined.MoreHoriz, { all }, { st.one159 = null }, long = true, rowKey = row to Prefs.barRevision145, top = row == "doc",
        lead = if (row == "doc") null else { _ ->
            Entry157(BarItem157("back", Icons.AutoMirrored.Outlined.ArrowBack, back) { st.one159 = One159.back(row) }, "one159_back", Modifier.width(56.dp).align(Alignment.Top), 1); Line157() })
}

/**
 * 1.5.9 (owner 23.12.2026: "zar to ne bi trebalo biti sve dio jedne trake?"): while editing the page keeps its size and its place; the same
 * bar stands on it with what can be done with the chosen thing. Undo in front, Done at the end. No strip above, no row below.
 */
@Composable
internal fun BoxScope.EditOne159(st: WsState, actions: DocActions, h: BarHooks, keyboard: Pair<Boolean, () -> Unit>? = null) {
    BarDialogs144(st, actions, h)
    val s = st.s; val d = st.does159 ?: return; val scope = rememberCoroutineScope()
    val typing = st.newTextDraft != null
    val nothing = !typing && !editTarget144(st) && st.selectedOverlay() == null
    // what cannot be done here any more is closed; a group stays open when the next thing is touched
    LaunchedEffect(nothing, App.busy == null) { if (nothing && App.busy == null) { kotlinx.coroutines.delay(500); st.group161 = null } }
    // the panel for covering and blacking out stands alone, never two menus
    if (st.dock144 == "object" && paletteKind(st) != null) return
    val row = row161(st, actions, h, keyboard)
    if (row == null && !nothing) return
    val undo = stringResource(R.string.undo); val redo = stringResource(R.string.redo); val back = stringResource(R.string.back); val insert = stringResource(R.string.insert); val save = stringResource(R.string.save); val paste = stringResource(R.string.paste)
    // a scan is one big picture: it is taken as a whole only from here, never by a touch on the page
    val at = d.page(); val g = s.geoms.getOrNull(at); val image = stringResource(R.string.image); val ctx = LocalContext.current
    val inserts = insertItems144(st, d.bars)
    fun from(key: String, icon: ImageVector) = inserts.firstOrNull { it.key == key && it.enabled }?.let { i -> BarItem157(key, icon, i.label) { i.onClick() } }
    val items = row?.items ?: listOfNotNull(
        from("text", Icons.Outlined.TextFields), from("signature", Icons.Outlined.Draw),
        inserts.firstOrNull { it.key == "date" && it.enabled }?.let { i -> BarItem157("date", Icons.Outlined.Event, i.label, group = true) { d.leave(); st.oneBar159.again(); st.one159 = "date" } },
        from("draw", Icons.Outlined.Gesture),
        BarItem157("undo", Icons.AutoMirrored.Outlined.Undo, undo, dim = !s.canUndo, long = { if (s.undoSteps().isNotEmpty()) st.dialog = Dlg.History(redo = false) }) { scope.launch { st.selected = null; s.undo() } },
        BarItem157("redo", Icons.AutoMirrored.Outlined.Redo, redo, dim = !s.canRedo, long = { if (s.redoSteps().isNotEmpty()) st.dialog = Dlg.History(redo = true) }) { scope.launch { st.selected = null; s.redo() } },
        BarItem157("insert", Icons.Outlined.AddCircleOutline, insert, group = true) { d.leave(); st.oneBar159.again(); st.one159 = "insert" },
        if (s.info?.canModify == true && Clip161.any(ctx)) BarItem157("paste", Icons.Outlined.ContentPaste, paste) { Clip161.paste(st, ctx) } else null,
        if (g != null && st.scans[st.scanKey(at)]?.images?.any { it.bounds.width * it.bounds.height > .7f * g.width * g.height } == true)
            BarItem157("page_image", Icons.Outlined.Image, image) { actions.pickGraphic(at, g.width / 2, g.height / 2, allowPageImage = true) { } } else null,
        BarItem157("save", Icons.Outlined.Save, save, group = true) { d.leave(); st.oneBar159.again(); st.one159 = "save" })
    val done = BarItem157("done", Icons.Outlined.Check, stringResource(R.string.done)) { d.leave() }
    KeepClear159(st, st.oneBar159)
    // Back goes one step inside the bar first
    BackHandler(row?.back != null) { row?.back?.invoke() }
    // out of the way while something is moved over the page with the finger; it stays while its own knob is held
    Box(Modifier.matchParentSize().graphicsLayer { alpha = if ((st.live != null || st.selDragging) && !st.knob161) .12f else 1f }) {
        val lead: (@Composable androidx.compose.foundation.layout.RowScope.(androidx.compose.ui.unit.Dp) -> Unit)? = row?.back?.let { b -> { _ ->
            Entry157(BarItem157("back", Icons.AutoMirrored.Outlined.ArrowBack, back) { b() }, "tool153_strip_back", Modifier.width(44.dp), 1, false) } }
        FloatBar157(st.oneBar159, "edit_tools153", Icons153.Pen, { items }, { d.leave() }, closeTag = "editing_done151", itemTag = { "tool153_$it" }, long = true, rowKey = row?.key ?: "none", end = done,
            words = row?.words != false, hide = row == null, lead = lead, top = row?.back == null, front = Menu165.FRONT,
            inside = row?.inside?.let { body -> { lead?.invoke(this, 0.dp); body()
                androidx.compose.foundation.layout.Box(Modifier.width(st.oneBar159.slot172.dp), contentAlignment = Alignment.Center) { io.github.karlagathon.signumpdf.ui.components.End161(done, "editing_done151") } } })
    }
}

/** the document that is open, as Favourites and Recents know it */
private fun doc161(s: io.github.karlagathon.signumpdf.data.DocumentSession): io.github.karlagathon.signumpdf.data.RecentDoc? {
    val uri = s.sourceUri?.toString() ?: return null
    return (Prefs.recents + Prefs.favoriteDocs).firstOrNull { it.uri == uri } ?: io.github.karlagathon.signumpdf.data.RecentDoc(uri, s.name, -1L, "application/pdf", System.currentTimeMillis())
}
private fun star161(s: io.github.karlagathon.signumpdf.data.DocumentSession, on: Boolean) { doc161(s)?.let { Prefs.setFavoriteDoc(it, on) } }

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
    LaunchedEffect(moving, sel, native, text) {
        if (moving || st.knob161) return@LaunchedEffect
        fun edges(page: Int, top: Float, bottom: Float, over: Float, under: Float): Pair<Float, Float>? = st.pagePlacement[page]?.let { (o, k) -> with(density) { o.y + top * k - over.dp.toPx() to o.y + bottom * k + under.dp.toPx() } }
        bar.clear159 = when {
            // with its handles: turning stands above it
            sel != null -> { val r = Math.toRadians(sel.rotation.toDouble()); val h = ((kotlin.math.abs(kotlin.math.sin(r)) * sel.w + kotlin.math.abs(kotlin.math.cos(r)) * sel.h) / 2).toFloat(); edges(sel.page, sel.cy - h, sel.cy + h, 46f, 20f) }
            native != null -> edges(native.page, native.bounds.top, native.bounds.bottom, 46f, 20f)
            text != null -> st.scans[st.scanKey(text.page)]?.let { sc -> selectionLines(sc, text.norm()) }?.takeIf { it.isNotEmpty() }?.let { l -> edges(text.page, l.minOf { it.top }, l.maxOf { it.bottom }, 6f, 28f) }
            else -> null
        }
    }
    androidx.compose.runtime.DisposableEffect(bar) { onDispose { bar.clear159 = null } }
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
