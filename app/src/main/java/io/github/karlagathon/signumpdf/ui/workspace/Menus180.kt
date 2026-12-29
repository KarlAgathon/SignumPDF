package io.github.karlagathon.signumpdf.ui.workspace

import io.github.karlagathon.signumpdf.pdf.OverlayKind
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.remember
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.DocumentFonts
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.components.BarItem157
import io.github.karlagathon.signumpdf.ui.read.Kind182
import io.github.karlagathon.signumpdf.ui.read.View182
import io.github.karlagathon.signumpdf.ui.read.ViewSheet182
import io.github.karlagathon.signumpdf.ui.components.Group180
import io.github.karlagathon.signumpdf.ui.components.Round180
import io.github.karlagathon.signumpdf.ui.components.Sheet180
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlinx.coroutines.launch

/*
 * 1.8.0 (owner 27.12.2026): what stands where. The icons on the left are for the page: + puts something new on it, Text, Shapes and Move change
 * what is chosen. The three dots are for the whole document. Nothing stands in two places.
 */
internal object Where180 {
    /** Insert: only what can be put on the page */
    val ADD = listOf("text", "shapes", "photo", "draw", "comment", "paste")
    val SIGN = listOf("signature", "stamp", "date", "time", "smartfill", "watermark")
    val SAVE = listOf("save", "share", "print", "star")
    val FIND = listOf("search", "goto", "notes", "pages", "view", "contents", "versions")
    val READ = listOf("read", "aloud", "night", "lens", "smart", "look")
    /** what opened out of what; null = the menu closes */
    fun back(row: String): String? = when (row) { "date", "time" -> "insert"; "save" -> "doc"; "format" -> "save"; "fmt_word", "fmt_ppt", "fmt_jpg", "fmt_png" -> "format"; else -> null }
    /** the menu a place belongs to: each menu remembers its own place */
    fun sheet(row: String) = if (row == "insert" || row == "date" || row == "time") "insert180" else if (row == "view") "view182" else "doc180"
    fun <T> pick(keys: List<String>, all: List<T>, key: (T) -> String): List<T> { val by = all.associateBy(key); return keys.mapNotNull { by[it] } }
}

@Composable
internal fun BoxScope.DocMenu180(st: WsState, actions: DocActions) {
    val row = st.one159 ?: return; val d = st.does159 ?: return
    val s = st.s; val info = s.info; val scope = rememberCoroutineScope(); val may = info?.canModify == true
    fun step() { st.one159 = Where180.back(row) }
    BackHandler { step() }
    fun close(run: () -> Unit) { st.one159 = null; run() }
    /** the thing is placed while editing, where it can be moved, resized and removed */
    fun into(watch: Boolean = true, run: () -> Unit) { st.one159 = null; if (!may) { st.dialog = Dlg.Restricted; return }; d.edit(); st.quick179 = true; st.bar179 = false; if (watch) st.inserting159 = s.current; run() }
    fun leave(sc: Screen) { s.lastPage = d.page(); s.sourceUri?.let { Prefs.setPagePosition(it.toString(), d.page()) }; st.one159 = null; App.go(sc) }
    val id = Where180.sheet(row); val hide = { st.one159 = null }; val tag = { k: String -> "one159_$k" }
    val back: (() -> Unit)? = if (Where180.back(row) == null) null else ::step
    when (row) {
        "insert" -> {
            val all = insertItems144(st, d.bars).filter { it.enabled }.map { i ->
                BarItem157(i.key, i.icon, i.label, draw = i.glyph?.let { g -> { g(Champagne.Soft) } }, group = i.key == "date" || i.key == "time") { when (i.key) {
                    "date", "time" -> st.one159 = i.key
                    "shapes" -> { st.one159 = null; st.dock144 = "shapes" }
                    else -> into(i.key != "photo") { i.onClick() } } } }
            Sheet180(id, st.oneBar159, stringResource(R.string.insert), Icons.Outlined.Add, listOf(
                Group180("add", stringResource(R.string.m180_add), Where180.pick(Where180.ADD, all) { it.key }), Group180("sign", stringResource(R.string.m180_sign_fill), Where180.pick(Where180.SIGN, all) { it.key })), hide, work = st.work180, itemTag = tag)
        }
        "date", "time" -> Sheet180(id, st.oneBar159, stringResource(if (row == "date") R.string.b144_date else R.string.b144_time), null, listOf(Group180(row, null, timeItems159(st, row).map { i ->
            BarItem157(i.key, if (row == "date") Icons.Outlined.Event else Icons.Outlined.Schedule, i.label) { into { i.onClick() } } }, grid = 3)), hide, back, order = false, aside = st::aside185, work = st.work180, itemTag = tag)
        "save" -> Sheet180(id, st.oneBar159, stringResource(R.string.save), null, listOf(Group180("save", null, emptyList(), body = { SaveChoice180(st, actions) { st.one159 = it } })), hide, back, order = false, itemTag = tag)
        "format" -> {
            fun f(key: String, ext: String, color: Long, name: Int, sub: String?, run: () -> Unit = {}) = BarItem157(key, null, App.str(name), draw = { Ext180(ext, color) }, group = sub != null) { if (sub != null) st.one159 = sub else close(run) }
            Sheet180(id, st.oneBar159, stringResource(R.string.m180_format), null, listOf(
                Group180("docs", stringResource(R.string.fmt_group_docs), listOf(f("word", "DOC", 0xFF2B6CE0, R.string.fmtt_word, "fmt_word"), f("excel", "XLS", 0xFF168C50, R.string.fmtt_excel, null) { actions.saveAsFormat("xlsx") },
                    f("ppt", "PPT", 0xFFD9622B, R.string.fmtt_ppt, "fmt_ppt"), f("txt", "TXT", 0xFF6B6B70, R.string.fmtt_text, null) { actions.saveAsFormat("txt") })),
                Group180("images", stringResource(R.string.fmt_group_images), listOf(f("jpg", "JPG", 0xFFC98A22, R.string.fmtt_jpg1, "fmt_jpg"), f("png", "PNG", 0xFF2F9E60, R.string.fmtt_png1, "fmt_png"),
                    f("img", "IMG", 0xFF7C5CE0, R.string.fmtt_pictures, null) { actions.extractImages() }))), hide, back, order = false, itemTag = tag)
        }
        "fmt_word", "fmt_ppt", "fmt_jpg", "fmt_png" -> {
            val (name, list) = when (row) {
                "fmt_word" -> R.string.fmtt_word to listOf(Triple(R.string.fmtt_word, R.string.fmtt_word_sub) { actions.saveAsFormat("docx") }, Triple(R.string.fmtt_word_look, R.string.fmtt_word_look_sub) { actions.saveAsFormat("docx_exact") })
                "fmt_ppt" -> R.string.fmtt_ppt to listOf(Triple(R.string.fmtt_ppt, R.string.fmtt_ppt_sub) { actions.saveAsFormat("pptx") }, Triple(R.string.fmtt_ppt_look, R.string.fmtt_ppt_look_sub) { actions.saveAsFormat("pptx_exact") })
                "fmt_jpg" -> R.string.fmtt_jpg1 to listOf(Triple(R.string.fmtt_jpg1, R.string.fmtt_jpg1_sub) { actions.saveAsFormat("jpg") }, Triple(R.string.fmtt_jpg, R.string.fmtt_jpg_sub) { actions.saveAsFormat("zip_jpg") })
                else -> R.string.fmtt_png1 to listOf(Triple(R.string.fmtt_png1, R.string.fmtt_png1_sub) { actions.saveAsFormat("png") }, Triple(R.string.fmtt_png, R.string.fmtt_png_sub) { actions.saveAsFormat("zip_png") },
                    Triple(R.string.fmtt_png_hi, R.string.fmtt_png_hi_sub) { actions.exportImages(true, 300) })
            }
            Sheet180(id, st.oneBar159, stringResource(name), null, listOf(Group180(row, null, emptyList(), body = { Column { list.forEachIndexed { n, (a, b, run) -> Line180(Icons.Outlined.SaveAs, stringResource(a), stringResource(b), "one159_${row}_$n") { close(run) } } } })), hide, back, order = false, itemTag = tag)
        }
        "view" -> { val lying = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
            ViewSheet182(s, Kind182.SCROLL, { k -> View182.pick(s, k, lying)
                // the document itself is the one that scrolls: the window stays for its space between the pages
                val to = View182.screen(s, k); View182.opened(s, to); if (to != null) leave(to) }, hide, st.oneBar159) }
        else -> {
            val starred = doc161(s)?.let { Prefs.isFavoriteDoc(it) } == true; val night = darkPagesNow(); val original = stringResource(R.string.reader_original)
            val names = One159.DOC.associate { it.key to stringResource(it.label) }
            val items = (One159.DOC.filter { o -> when (o.key) { "look" -> d.flat; "print" -> info?.canPrint != false; "star" -> doc161(s) != null; else -> true } }.map { o ->
                BarItem157(o.key, if (o.key == "star" && starred) Icons.Outlined.Star else o.icon, if (o.key == "night" && night) original else if (o.key == "star") App.str(R.string.m180_favourite) else names.getValue(o.key), on = o.key == "star" && starred, calm = false, group = o.key == "save") { when (o.key) {
                    "star" -> star161(s, !starred); "save" -> st.one159 = "save"
                    "share" -> close { actions.shareChecked() }; "print" -> close { actions.print() }
                    "search" -> close { st.search156.start(d.page()) }; "notes" -> close { st.dialog = Dlg.Annotations }
                    "read" -> leave(Screen.Reader(s.id)); "smart" -> leave(Screen.SmartRead(s.id)); "aloud" -> leave(Screen.SmartRead(s.id, autoPlay = true))
                    "lens" -> close(d.lens); "look" -> close(d.look)
                    "contents" -> close { actions.contents157() }; "goto" -> close { st.dialog = Dlg.GoTo }
                    "night" -> Prefs.putDarkPagesMode(if (night) 0 else 2) } } }) + listOfNotNull(
                if (may) BarItem157("pages", io.github.karlagathon.signumpdf.ui.components.Icons183.Arrange, stringResource(R.string.v183_arrange)) { leave(Screen.Pages(s.id)) } else null,
                BarItem157("view", Icons.Outlined.ViewDay, stringResource(R.string.v182_view)) { st.one159 = "view" },
                if (s.sourceUri != null) BarItem157("versions", Icons.Outlined.History, stringResource(R.string.versions_title)) { close { st.dialog = Dlg.Versions } } else null)
            fun g(keys: List<String>) = Where180.pick(keys, items) { it.key }
            Sheet180(id, st.oneBar159, stringResource(R.string.m180_document), Icons.Outlined.MoreHoriz, listOf(Group180("save", stringResource(R.string.m180_save_share), g(Where180.SAVE)),
                Group180("find", stringResource(R.string.m180_find_pages), g(Where180.FIND)), Group180("read", stringResource(R.string.m180_read), g(Where180.READ))), hide, itemTag = tag,
                head = {
                    Round180(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), Modifier.testTag("one159_undo"), enabled = s.canUndo, long = { if (s.undoSteps().isNotEmpty()) st.dialog = Dlg.History(redo = false) }) { scope.launch { st.selected = null; s.undo() } }
                    Round180(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo), Modifier.padding(start = 7.dp).testTag("one159_redo"), enabled = s.canRedo, long = { if (s.redoSteps().isNotEmpty()) st.dialog = Dlg.History(redo = true) }) { scope.launch { st.selected = null; s.redo() } } },
                foot = { Line180(Icons.Outlined.Apps, stringResource(R.string.m180_all_tools), stringResource(R.string.m180_all_tools_sub), "one159_tools", more = true) { close { st.sheet = true } } })
        }
    }
}

/** a coloured file ending instead of an icon */
@Composable
private fun Ext180(text: String, color: Long) = Text(text, color = Color.White, fontSize = with(LocalDensity.current) { 11.dp.toSp() }, fontWeight = FontWeight.Black, maxLines = 1,
    modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(Color(color)).padding(horizontal = 7.dp, vertical = 2.dp))

internal enum class Look180 { PLAIN, GOLD, WARN }

/** one choice with a word about what it does */
@Composable
internal fun Line180(icon: ImageVector, title: String, sub: String, tag: String, look: Look180 = Look180.PLAIN, more: Boolean = false, enabled: Boolean = true, run: () -> Unit) {
    val shape = RoundedCornerShape(15.dp); val gold = look == Look180.GOLD; val red = Color(0xFFE58B84)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 56.dp).clip(shape).then(if (gold) Modifier.background(Champagne.Fill) else Modifier.background(Color(0xFF1B1B1E)).border(1.dp, if (look == Look180.WARN) Color(0xFF7A3F3B) else Color(0xFF38352C), shape))
        .clickable(enabled = enabled, role = Role.Button, onClick = run).testTag(tag).graphicsLayer { alpha = if (enabled) 1f else .4f }.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (gold) Champagne.Ink else if (look == Look180.WARN) red else Champagne.Soft, modifier = Modifier.size(25.dp))
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
            Text(title, color = if (gold) Champagne.Ink else Color.White, fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = if (gold) Color(0xFF3C3214) else if (look == Look180.WARN) Color(0xFFE9A7A1) else Color(0xFFB5B0A3), fontSize = 12.5.sp, lineHeight = 16.sp)
        }
        if (more) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Champagne.Soft, modifier = Modifier.size(24.dp))
    }
}

/** 1.8.0 (owner: "always ask, one hundred percent"): the copy is the golden one, so a quick tap never writes over the original */
@Composable
internal fun SaveChoice180(st: WsState, actions: DocActions, go: (String?) -> Unit) {
    val s = st.s; val changed = s.dirty || s.current.overlays.isNotEmpty() || s.marksChanged185
    Column(Modifier.testTag("save180")) {
        Line180(Icons.Outlined.SaveAs, stringResource(R.string.m180_copy), stringResource(R.string.m180_copy_sub), "one159_save_as", Look180.GOLD) { go(null); actions.checkFields { actions.saveAs() } }
        if (s.sourceUri != null && s.sourceWritable) Line180(Icons.Outlined.Save, stringResource(R.string.m180_replace), stringResource(if (changed) R.string.m180_replace_sub else R.string.b144_no_changes), "one159_save_replace", Look180.WARN, enabled = changed) { go(null); actions.checkFields { actions.replaceOriginal180() } }
        Line180(Icons.Outlined.SwapHoriz, stringResource(R.string.m180_format), stringResource(R.string.m180_format_sub), "one159_format", more = true) { go("format") }
        Line180(Icons.Outlined.Lock, stringResource(R.string.s145_save_locked), stringResource(R.string.s145_save_locked_sub), "one159_locked") { go(null); actions.saveLocked() }
    }
}

// ------------------------------------------------------------------------------------------------ what is chosen: text, picture, shape

/** the menu of the chosen thing or of the text being typed; it is open only while [WsState.bar179] says so */
@Composable
internal fun BoxScope.EditMenu180(st: WsState, actions: DocActions, h: BarHooks, keyboard: Pair<Boolean, () -> Unit>? = null) {
    BarDialogs144(st, actions, h)
    val d = st.does159 ?: return; val typing = st.newTextDraft != null
    val nothing = !typing && !editTarget144(st) && st.selectedOverlay() == null
    LaunchedEffect(nothing, App.busy == null) { if (nothing && App.busy == null) { kotlinx.coroutines.delay(500); st.group161 = null; st.bar179 = false } }
    KeepClear159(st, st.oneBar159)
    if (!st.bar179 || (st.dock144 == "object" && paletteKind(st) != null) || st.dock144 == "shapes") return
    val all = All180(); val sub = row161(st, actions, h, keyboard, all)
    if (all.rows.isEmpty()) return
    val hide = { st.group161 = null; st.bar179 = false }
    val tag = { k: String -> "tool153_$k" }; val still = (st.live != null || st.selDragging) && !st.knob161; val work = st.oneBar159.clear159
    val id = if (all.isText) "text180" else "object180"
    BackHandler { if (st.group161 != null) st.group161 = Path161.back(st.group161!!).takeIf { it != "text" && it != "colour" && it != "picture" } else hide() }
    // out of the way while something is moved over the page with the finger
    Box(Modifier.matchParentSize().graphicsLayer { alpha = if (still) .12f else 1f }) {
        val path = st.group161
        if (path != null && sub != null) {
            val name = when (path) { "text/fonts" -> R.string.d153_font; "text/size" -> R.string.sort_size; "text/case" -> R.string.d159_bar_case; "colour/mark" -> R.string.highlight; "align" -> R.string.a145_alignment; "list" -> R.string.l145_list
                "arrange" -> R.string.n165_layers; "copy" -> R.string.sel_copy_short; "picture/strength" -> R.string.w161_strength; "picture/fill" -> R.string.vec_fill; "picture/line" -> R.string.vec_line; "colour" -> R.string.sel_colour; else -> all.title }
            if (path == "colour" && all.isText) { Sheet180(id, st.oneBar159, stringResource(name), null, listOfNotNull(Group180("colours", null, sub.items.filter { it.key !in setOf("marker", "strength") }, grid = 5), all.strength?.let { Group180("strength", stringResource(R.string.w161_strength), emptyList(), body = it) }),
                hide, { st.group161 = null }, order = false, aside = st::aside185, work = work, still = still, itemTag = tag, done = { st.group161 = null; d.leave() }, keyboard = keyboard); return@Box }
            Sheet180(id, st.oneBar159, stringResource(name), null, listOf(if (path == "text/size") Group180("size", null, emptyList(), body = { Wheel185(all.look?.size, st.s.info?.canModify == true, tag, { up -> all.size?.invoke(up) }, { v -> all.resize?.invoke(v, false) }, { v -> all.resize?.invoke(v, true) }) }) else Group180(path, null, sub.items, grid = if (sub.items.size == 5) 5 else 4)), hide, { st.group161 = null }, order = false, aside = st::aside185, work = work, still = still, itemTag = tag, done = { st.group161 = null; d.leave() }, keyboard = if (all.isText) keyboard else null)
            return@Box
        }
        fun items(row: String) = all.rows[row]?.invoke().orEmpty()
        val more = items("more").filter { it.key != "hide" && (all.isText || it.key != "cover") }; val by = more.associateBy { it.key }
        val edit = listOfNotNull(all.undo, by["change"] ?: items("annot").firstOrNull()) + items("copy").filter { it.key != "delete" && !(it.key == "all" && all.isText) } + listOfNotNull(by["note"])
        val arrange = listOfNotNull(by["arrange"], by["pages"])
        val tools = listOfNotNull(by["date"], by["time"], by["translate"], by["aloud"], by["lens"], by["png"], by["front"], by["behind"], by["print"], by["ways"])
        val rest = listOf(Group180("edit", stringResource(R.string.m180_edit), edit), Group180("arrange", stringResource(R.string.b144_arrange), arrange), Group180("tools", stringResource(R.string.m180_tools), tools))
        val colours = items("colour").filter { it.key !in setOf("marker", "strength") }
        val strength = all.strength?.let { Group180("strength", stringResource(R.string.w161_strength), emptyList(), body = it) }
        if (!all.isText) {
            val look = if (all.picture) items("picture") else items("shape")
            Sheet180(id, st.oneBar159, stringResource(all.title), null, listOfNotNull(if (look.isEmpty()) null else Group180("look", stringResource(R.string.sr_look), look),
                if (colours.isEmpty()) null else Group180("colours", stringResource(R.string.m180_colours), colours, grid = 6), strength) + rest, hide, aside = st::aside185, work = work, still = still, itemTag = tag, done = { d.leave() })
            return@Box
        }
        val leave = { st.group161 = null; d.leave() }; val order = remember { androidx.compose.runtime.mutableStateOf(false) }
        // 1.8.5 (owner 29.12.2026): Tt = how the text looks, the three dots = what is done with it. Nothing stands in both, and the places never change
        if (st.tab180 != 2) {
            Sheet180(id, st.oneBar159, stringResource(R.string.text), Icons.Outlined.TextFields, look185(st, all, ::items, by), hide, aside = st::aside185, work = work, still = still, itemTag = tag, done = leave, keyboard = keyboard, sort = order)
            return@Box
        }
        val ts = if (typing) null else st.textSel; val may = st.s.info?.canModify == true
        val sign = insertItems144(st, h).firstOrNull { it.key == "signature" && it.enabled }
        val read = listOfNotNull(by["date"], by["time"], by["translate"], by["aloud"], by["lens"], by["print"],
            ts?.let { c -> BarItem157("find", Icons.Outlined.Search, stringResource(R.string.search)) { val w = st.scans[st.scanKey(c.page)]?.let { selectionText(it, c) }.orEmpty().replace('\n', ' ').trim().take(80)
                st.textSel = null; hide(); st.search156.start(c.page); st.search156.query = w } })
        val safe = listOfNotNull(
            if (ts != null) BarItem157("redact", Icons.Outlined.Block, stringResource(R.string.x185_redact), dim = !may) { hide(); redact185(st, ts) } else null, by["cover"],
            BarItem157("lock", Icons.Outlined.Lock, stringResource(R.string.x185_lock), dim = st.s.info?.owner != true) { hide(); st.dialog = Dlg.Protect },
            BarItem157("clean", Icons.Outlined.CleaningServices, stringResource(R.string.x185_clean), dim = !may) { hide(); actions.sanitize() },
            sign?.let { i -> BarItem157("sign", Icons.Outlined.Draw, stringResource(R.string.t_sign), dim = !may) { st.textSel = null; st.selected = null; hide(); i.onClick() } })
        val copies = items("copy").filter { it.key != "delete" && it.key != "all" }
        val first = listOfNotNull(by["change"]) + copies.take(2) + listOfNotNull(by["note"]) + copies.drop(2) + listOfNotNull(by["arrange"], by["pages"], all.undo)
        Sheet180(id, st.oneBar159, stringResource(if (typing) R.string.text else R.string.x185_selected), Icons.Outlined.MoreHoriz, listOf(Group180("edit", stringResource(R.string.m180_edit), first), Group180("read", stringResource(R.string.m180_read), read), Group180("safe", stringResource(R.string.g_security), safe)),
            hide, aside = st::aside185, work = work, still = still, itemTag = tag, done = leave, keyboard = keyboard, sort = order,
            foot = { Line180(Icons.Outlined.Apps, stringResource(R.string.m180_all_tools), stringResource(R.string.m180_all_tools_sub), "tool153_alltools", more = true) { hide(); st.sheet = true } })
    }
}

/** how a text looks: the same three groups for a text of the PDF, an added one and one that is being typed; what does not fit it is grey */
@Composable
private fun look185(st: WsState, all: All180, items: (String) -> List<BarItem157>, by: Map<String, BarItem157>): List<Group180> {
    val t = items("text").associateBy { it.key }; val lists = items("list").associateBy { it.key }; val colours = items("colour")
    fun off(key: String, icon: ImageVector, name: String) = BarItem157(key, icon, name, dim = true) { }
    val align = stringResource(R.string.x185_align); val bullets = stringResource(R.string.l145_bullets).removePrefix("•").trim(); val dashed = stringResource(R.string.d159_bar_dashed); val every = stringResource(R.string.w160_all)
    val now = lists["list_bullets"]?.on == true
    return listOf(Group180("font", stringResource(R.string.d153_font), emptyList(), body = { Font180(all, t["font"], t["size"]) }),
        Group180("style", stringResource(R.string.m180_style), listOfNotNull(t["bold"], t["italic"], t["underline"], t["strike"], colours.firstOrNull { it.key == "marker" },
            BarItem157("colour", Icons.Outlined.Palette, stringResource(R.string.sel_colour), group = true) { st.group161 = "colour" }, t["case"], by["dashed"] ?: off("dashed", Icons.Outlined.MoreHoriz, dashed)), grid = 4),
        Group180("para", stringResource(R.string.x185_paragraph), listOf(
            if (items("align").isEmpty()) off("align", Icons.AutoMirrored.Outlined.FormatAlignLeft, align) else BarItem157("align", Icons.AutoMirrored.Outlined.FormatAlignLeft, align, group = true) { st.group161 = "align" },
            if (lists.isEmpty()) off("bullets", Icons.AutoMirrored.Outlined.FormatListBulleted, bullets) else BarItem157("bullets", Icons.AutoMirrored.Outlined.FormatListBulleted, bullets, on = now) { (if (now) lists["list_none"] else lists["list_bullets"])?.run?.invoke() },
            if (lists.isEmpty()) off("list", Icons.Outlined.FormatListNumbered, "1 2 3") else BarItem157("list", Icons.Outlined.FormatListNumbered, "1 2 3", on = !now && lists["list_none"]?.on == false, group = true) { st.group161 = "list" },
            (by["all"] ?: items("copy").firstOrNull { it.key == "all" })?.let { BarItem157("all", Icons.Outlined.SelectAll, every, dim = it.dim, run = it.run) } ?: off("all", Icons.Outlined.SelectAll, every))))
}

/** 1.8.5 (owner 29.12.2026: "I look for Redact and can not find it"): the chosen words are marked at once; nothing is removed before it is confirmed */
internal fun redact185(st: WsState, ts: TextSel) {
    val lines = st.scans[st.scanKey(ts.page)]?.let { selectionLines(it, ts) }.orEmpty()
    st.textSel = null; st.selected = null; st.dock144 = null; st.closeMenus144()
    if (st.editing153) st.does159?.leave?.invoke()
    st.s.setOverlays(st.s.current.overlays + lines.map { b -> io.github.karlagathon.signumpdf.pdf.Overlay(newId(), OverlayKind.REDACT, ts.page, (b.left + b.right) / 2, (b.top + b.bottom) / 2, b.width + 2f, b.height + 2f, color = 0xFF000000.toInt(), lockAspect = false) })
    st.mode = io.github.karlagathon.signumpdf.ui.WsMode.REDACT
}

/** what is marked, Cancel, and one gold button */
@Composable
internal fun BoxScope.Redact185(st: WsState) {
    val marks = st.overlays.count { it.kind == OverlayKind.REDACT }; val red = Color(0xFFF0A39C); val shape = RoundedCornerShape(22.dp)
    fun away() { if (marks > 0) st.s.setOverlays(st.s.current.overlays.filter { it.kind != OverlayKind.REDACT }); st.selected = null; st.mode = if (st.s.info?.canModify == true) io.github.karlagathon.signumpdf.ui.WsMode.EDIT else io.github.karlagathon.signumpdf.ui.WsMode.VIEW }
    BackHandler { away() }
    Column(Modifier.align(Alignment.BottomCenter).padding(8.dp).widthIn(max = 560.dp).fillMaxWidth().clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFFA88F5B), shape).clickable(enabled = false) { }.testTag("redact185").padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Block, null, tint = red, modifier = Modifier.size(24.dp))
            Text(stringResource(R.string.x185_redact) + " · " + stringResource(R.string.x185_marked, marks), color = Color.White, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(horizontal = 9.dp).testTag("redact185_count"))
            val mark = st.selectedOverlay()?.takeIf { it.kind == OverlayKind.REDACT }
            if (mark != null) io.github.karlagathon.signumpdf.ui.components.Round180(Icons.Outlined.DeleteOutline, stringResource(R.string.remove), Modifier.padding(end = 7.dp).testTag("redact185_remove")) { st.remove(mark.id) }
            Box(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, Color(0xFFA88F5B), RoundedCornerShape(22.dp)).clickable(role = Role.Button) { away() }.testTag("redact185_cancel").padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.cancel), color = Champagne.Soft, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
        }
        Text(stringResource(R.string.x185_redact_note), color = Color(0xFFCFC9BB), fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.padding(horizontal = 3.dp, vertical = 7.dp))
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).graphicsLayer { alpha = if (marks > 0) 1f else .4f }.background(Champagne.Fill).clickable(enabled = marks > 0, role = Role.Button) { st.selected = null; st.dialog = Dlg.RedactConfirm }.testTag("redact185_apply").padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(Icons.Outlined.Check, null, tint = Champagne.Ink, modifier = Modifier.size(24.dp))
            Text(stringResource(R.string.redact_apply), color = Champagne.Ink, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 9.dp)) }
    }
}

/** the font with its name, and the size with − and + */
@Composable
private fun Font180(all: All180, font: BarItem157?, size: BarItem157?) {
    val look = all.look; val shape = RoundedCornerShape(14.dp); val less = stringResource(R.string.smaller); val larger = stringResource(R.string.larger)
    val name = look?.family?.let { id -> DocumentFonts.catalog.firstOrNull { it.id == id }?.name } ?: stringResource(R.string.d153_font)
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1.5f).heightIn(min = 48.dp).clip(shape).background(Color(0xFF1B1B1E)).border(1.dp, Color(0xFF6B6048), shape).clickable(enabled = font?.dim == false, role = Role.Button) { font?.run?.invoke() }.testTag("tool153_font").padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Color(0xFFB5B0A3), modifier = Modifier.size(21.dp)) }
        Row(Modifier.weight(1f).heightIn(min = 48.dp).clip(shape).background(Color(0xFF1B1B1E)), verticalAlignment = Alignment.CenterVertically) {
            Round180(Icons.Outlined.Remove, less, Modifier.testTag("tool153_smaller"), plain = true, enabled = size?.dim == false) { all.size?.invoke(false) }
            Box(Modifier.weight(1f).heightIn(min = 48.dp).clickable(enabled = size?.dim == false, role = Role.Button) { size?.run?.invoke() }.testTag("tool153_size"), contentAlignment = Alignment.Center) {
                Text(look?.let { formatPt(it.size) } ?: "–", color = Color.White, fontSize = with(LocalDensity.current) { 16.dp.toSp() }, fontWeight = FontWeight.Bold, maxLines = 1) }
            Round180(Icons.Outlined.Add, larger, Modifier.testTag("tool153_larger"), plain = true, enabled = size?.dim == false) { all.size?.invoke(true) } }
    }
}

/** the keyboard comes and goes with one touch; it never takes away what was written */
@Composable
internal fun BoxScope.Keys180(open: Boolean, run: () -> Unit) {
    val name = stringResource(if (open) R.string.b144_kbd_hide else R.string.b144_kbd_show)
    Box(Modifier.align(Alignment.BottomEnd).padding(end = 72.dp, bottom = 17.dp).size(46.dp).clip(CircleShape).background(Color(0xFF202018)).border(1.dp, Color(0xFF7D6A42), CircleShape).clickable(role = Role.Button, onClickLabel = name, onClick = run).semantics { contentDescription = name }.testTag("keys180"), contentAlignment = Alignment.Center) {
        Icon(if (open) Icons.Outlined.KeyboardHide else Icons.Outlined.Keyboard, null, tint = Champagne.Soft, modifier = Modifier.size(24.dp)) }
}

/**
 * 1.8.0 (owner 27.12.2026: "so that menus are not there twice"): text that already stands in the PDF is changed with the same menu as added text.
 * It comes when Text is touched; put away, only Text, the keyboard and Done stay.
 */
@Composable
internal fun BoxScope.NativeMenu180(st: WsState, actions: DocActions, keyboard: Pair<Boolean, () -> Unit>) {
    val e = st.nativeEdit ?: return
    // the icons on the left rest while letters of the document are written, so Text stands here beside the keyboard
    var mine by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(st.bar179) }
    var sub by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var rainbow by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val done = { if (e.text == e.original && e.family == null && e.color == null) actions.cancelNativeEdit() else actions.saveNativeEdit() }
    fun change(f: (NativeTextEdit) -> NativeTextEdit) { st.nativeEdit?.let { st.nativeEdit = f(it) } }
    KeepClear159(st, st.oneBar159)
    if (rainbow) CustomColourDialog((e.color ?: 0xFF111111.toInt()) or (0xFF shl 24), { rainbow = false }) { c -> rainbow = false; change { it.copy(color = c or (0xFF shl 24)) } }
    if (!mine) {
        Keys180(keyboard.first, keyboard.second)
        val name = stringResource(R.string.done)
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 15.dp).size(50.dp).clip(CircleShape).background(Champagne.Fill).clickable(role = Role.Button, onClickLabel = name, onClick = done).semantics { contentDescription = name }.testTag("text_done156"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Check, null, tint = Champagne.Ink, modifier = Modifier.size(27.dp)) }
        run { val text = stringResource(R.string.text)
            Box(Modifier.align(Alignment.BottomEnd).padding(end = 126.dp, bottom = 17.dp).size(46.dp).clip(CircleShape).background(Color(0xFF202018)).border(1.dp, Color(0xFF7D6A42), CircleShape).clickable(role = Role.Button, onClickLabel = text) { mine = true }.semantics { contentDescription = text }.testTag("text_open180"), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.TextFields, null, tint = Champagne.Soft, modifier = Modifier.size(24.dp)) } }
        return
    }
    val hide = { sub = null; st.bar179 = false; mine = false }
    val size = e.size ?: e.baseSize ?: 12f; val may = e.canStyle
    BackHandler { if (sub != null) sub = null else hide() }
    val nFont = stringResource(R.string.d153_font); val nSize = stringResource(R.string.sort_size); val nBold = stringResource(R.string.bold); val nItalic = stringResource(R.string.text_italic); val nOriginal = stringResource(R.string.te_font_original)
    val nCancel = stringResource(R.string.cancel); val own = stringResource(R.string.colour_custom); val names = androidx.compose.ui.res.stringArrayResource(R.array.document_colors)
    val tag = { k: String -> "text_${k}156" }; val work = st.oneBar159.clear159
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    if (sub == "colour") {
        Sheet180("text180", st.oneBar159, stringResource(R.string.sel_colour), null, listOf(Group180("colours", null, PALETTE.mapIndexed { n, c -> val argb = c.toInt()
            BarItem157("colour_$n", null, names.getOrElse(n) { own }, ((e.color ?: 0xFF000000.toInt()) and 0xFFFFFF) == (argb and 0xFFFFFF), colour = Color(argb)) { change { it.copy(color = argb) } } } +
            BarItem157("rainbow", null, own, group = true, draw = { Rainbow161() }) { rainbow = true }, grid = 5)), hide, { sub = null }, order = false, aside = st::aside185, work = work, itemTag = tag, done = done, keyboard = keyboard)
        return
    }
    if (sub != null) {
        val body: @Composable () -> Unit = { FontList(e.family, allowOriginal = true) { f -> sub = null
            change { if (f == null) it.copy(family = null, size = null, bold = false, italic = false) else customFont153(it).copy(family = f) } } }
        val set = { v: Float -> change { customFont153(it).copy(size = v) } }
        Sheet180("text180", st.oneBar159, if (sub == "size") nSize else nFont, null, listOf(if (sub == "size") Group180("size", null, emptyList(), body = { Wheel185(size, may, tag, { up -> set(Path161.size(size, up)) }, set, set) }) else Group180("fonts", null, emptyList(), body = body)), hide, { sub = null }, order = false, aside = st::aside185, work = work, itemTag = tag, done = done, keyboard = keyboard)
        return
    }
    val all = All180().apply { isText = true; look = Look161(e.text, e.family.orEmpty(), size, e.bold, e.italic, false, false, e.color ?: 0, 0, 0)
        this.size = { up -> change { customFont153(it).copy(size = Path161.size(size, up)) } } }
    fun off(key: String, icon: ImageVector, name: String) = BarItem157(key, icon, name, dim = true) { }
    val every = BarItem157("all", Icons.Outlined.SelectAll, stringResource(R.string.w160_all)) { SelectAll147.request() }
    val back = Group180("edit", stringResource(R.string.m180_edit), listOf(BarItem157("original", Icons.Outlined.History, nOriginal, e.family == null, dim = !may) { change { it.copy(family = null, size = null, bold = false, italic = false) } }, BarItem157("cancel", Icons.Outlined.Close, nCancel) { actions.cancelNativeEdit() }))
    val groups = if (!may) listOf(Group180("scan", null, emptyList(), body = { Text(stringResource(R.string.d156_scan_text), color = Color(0xFFB5B0A3), fontSize = 13.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) }), Group180("para", null, listOf(every)), back)
        else listOf(Group180("font", nFont, emptyList(), body = { Font180(all, BarItem157("fonts", null, nFont) { sub = "fonts" }, BarItem157("size", null, nSize) { sub = "size" }) }),
            Group180("style", stringResource(R.string.m180_style), listOf(BarItem157("bold", Icons.Outlined.FormatBold, nBold, e.bold && e.family != null) { change { val n = customFont153(it); n.copy(bold = !n.bold) } },
                BarItem157("italic", Icons.Outlined.FormatItalic, nItalic, e.italic && e.family != null) { change { val n = customFont153(it); n.copy(italic = !n.italic) } },
                off("underline", Icons.Outlined.FormatUnderlined, stringResource(R.string.underline)), off("strike", Icons.Outlined.FormatStrikethrough, stringResource(R.string.strikeout)), off("marker", Icons.Outlined.BorderColor, stringResource(R.string.highlight)),
                BarItem157("colour", Icons.Outlined.Palette, stringResource(R.string.sel_colour), group = true) { sub = "colour" },
                BarItem157("case", null, stringResource(R.string.d159_bar_case), draw = { Letters161("Aa") }) { change { val up = it.text.uppercase(locale); it.copy(text = if (it.text == up) it.text.lowercase(locale) else up) } }, off("dashed", Icons.Outlined.MoreHoriz, stringResource(R.string.d159_bar_dashed))), grid = 4),
            Group180("para", stringResource(R.string.x185_paragraph), listOf(off("align", Icons.AutoMirrored.Outlined.FormatAlignLeft, stringResource(R.string.x185_align)), off("bullets", Icons.AutoMirrored.Outlined.FormatListBulleted, stringResource(R.string.l145_bullets).removePrefix("•").trim()), off("list", Icons.Outlined.FormatListNumbered, "1 2 3"), every)), back)
    Sheet180("text180", st.oneBar159, stringResource(R.string.text), Icons.Outlined.TextFields, groups, hide, order = false, aside = st::aside185, work = work, itemTag = tag, done = done, keyboard = keyboard)
}
