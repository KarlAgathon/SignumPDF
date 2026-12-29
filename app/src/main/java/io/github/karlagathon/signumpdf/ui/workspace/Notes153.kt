package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.AnnotHit
import io.github.karlagathon.signumpdf.pdf.CharBox
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.GoldRound153
import io.github.karlagathon.signumpdf.ui.components.Icons153
import io.github.karlagathon.signumpdf.ui.components.goldTopLine
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** what a note is; the tabs and the icons follow this order */
enum class NoteKind153 { BOOKMARK, COMMENT, MARK, DRAWING, TEXT, SHAPE, STAMP }

/** one entry of "My notes": a note of the PDF ([hit]) or something added in Signum and not yet written ([mark]) */
data class Note153(val page: Int, val kind: NoteKind153, val bounds: RectF2, val text: String, val date: Long?, val hit: AnnotHit?, val mark: String?)

/** Pure (tested) rules of the list. */
internal object Notes153 {
    fun kindOf(subtype: String): NoteKind153 = when (subtype) {
        "Highlight", "Underline", "StrikeOut", "Squiggly" -> NoteKind153.MARK
        "Ink" -> NoteKind153.DRAWING
        "FreeText" -> NoteKind153.TEXT
        "Square", "Circle", "Line", "Polygon", "PolyLine" -> NoteKind153.SHAPE
        "Stamp" -> NoteKind153.STAMP
        else -> NoteKind153.COMMENT
    }

    fun kindOf(k: OverlayKind): NoteKind153? = when (k) {
        OverlayKind.TEXT -> NoteKind153.TEXT
        OverlayKind.INK -> NoteKind153.DRAWING
        OverlayKind.RECT, OverlayKind.ELLIPSE, OverlayKind.LINE, OverlayKind.ARROW, OverlayKind.TRIANGLE -> NoteKind153.SHAPE
        else -> null
    }

    /** the words under the marked lines (a character counts when its middle is inside) */
    fun wordsUnder(chars: List<CharBox>, lines: List<RectF2>): String {
        val sb = StringBuilder(); var lastRun = Int.MIN_VALUE
        for (c in chars) {
            val x = (c.box.left + c.box.right) / 2; val y = (c.box.top + c.box.bottom) / 2
            if (lines.none { x >= it.left && x <= it.right && y >= it.top && y <= it.bottom }) continue
            if (sb.isNotEmpty() && (c.spaceBefore || c.run != lastRun) && !sb.last().isWhitespace()) sb.append(' ')
            sb.append(c.text); lastRun = c.run
        }
        return sb.toString().trim()
    }

    /** everything on the pages, from top to bottom; [under] = page → characters for marks without their own words */
    fun list(native: List<Pair<Int, AnnotHit>>, overlays: List<Overlay>, under: Map<Int, List<CharBox>>): List<Note153> =
        (native.map { (p, h) ->
            val kind = kindOf(h.subtype)
            val words = if (kind == NoteKind153.MARK && h.lines.isNotEmpty()) under[p]?.let { wordsUnder(it, h.lines) }.orEmpty() else ""
            val text = listOf(words.takeIf { it.isNotEmpty() }?.let { "“$it”" }.orEmpty(), h.contents.trim()).filter { it.isNotEmpty() }.joinToString("\n")
            Note153(p, kind, h.bounds, text, h.date, h, null)
        } + overlays.mapNotNull { o -> kindOf(o.kind)?.let { k ->
            Note153(o.page, k, RectF2(o.cx - o.w / 2, o.cy - o.h / 2, o.cx + o.w / 2, o.cy + o.h / 2), o.text.trim(), null, null, o.id) } })
            .sortedWith(compareBy({ it.page }, { it.bounds.top }, { it.bounds.left }))

    /** the plain-text export: every listed note, one per line */
    fun export(notes: List<Note153>, page: (Int) -> String, kind: (NoteKind153) -> String): String =
        notes.joinToString("\n") { n -> listOf(page(n.page + 1), kind(n.kind), n.text.replace('\n', ' ')).filter { it.isNotBlank() }.joinToString(" · ") }
}

internal fun noteName153(k: NoteKind153): Int = when (k) {
    NoteKind153.BOOKMARK -> R.string.m180_bookmark
    NoteKind153.COMMENT -> R.string.comment
    NoteKind153.MARK -> R.string.d153_marked
    NoteKind153.DRAWING -> R.string.d153_drawing
    NoteKind153.TEXT -> R.string.text
    NoteKind153.SHAPE -> R.string.d153_shape
    NoteKind153.STAMP -> R.string.mk_stamp
}

private fun noteTab153(k: NoteKind153): Int = when (k) {
    NoteKind153.BOOKMARK -> R.string.outline
    NoteKind153.COMMENT -> R.string.dm145_comments
    NoteKind153.DRAWING -> R.string.d153_drawings
    NoteKind153.SHAPE -> R.string.mk_shapes
    NoteKind153.STAMP -> R.string.d153_stamps
    else -> noteName153(k)
}

private fun noteIcon153(k: NoteKind153): ImageVector = when (k) {
    NoteKind153.BOOKMARK -> Icons.Outlined.BookmarkBorder
    NoteKind153.COMMENT -> Icons153.Note
    NoteKind153.MARK -> Icons.Outlined.BorderColor
    NoteKind153.DRAWING -> Icons.Outlined.Gesture
    NoteKind153.TEXT -> Icons.Outlined.TextFields
    NoteKind153.SHAPE -> Icons.Outlined.Category
    NoteKind153.STAMP -> Icons.Outlined.Verified
}

private val Grey153 = Color(0xFFA0A0A0)

private fun shareText153(ctx: android.content.Context, subject: String, text: String) {
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
        .putExtra(android.content.Intent.EXTRA_SUBJECT, subject).putExtra(android.content.Intent.EXTRA_TEXT, text)
    runCatching { ctx.startActivity(android.content.Intent.createChooser(send, null)) }
}

/** "My notes": grouped by page, with tabs for the kinds that exist; a tap jumps to the place in the document */
@Composable
internal fun NotesSheet153(st: WsState, onDismiss: () -> Unit) = NotesSheet154(st.s, onDismiss,
    onAdd = {
        // the next tap on the page places the note
        st.selected = null; st.textSel = null; st.tool = Tool.NOTE
        if (st.mode == io.github.karlagathon.signumpdf.ui.WsMode.VIEW) st.mode = io.github.karlagathon.signumpdf.ui.WsMode.ANNOTATE
        App.toast(App.str(R.string.tap_to_place))
    }, onPick = { n -> st.selected = null; st.annotSel = null; st.textSel = null; st.dialog = null; if (n.kind == NoteKind153.BOOKMARK) st.goPage180 = n.page else st.note153 = n })

/** the same list for the document and for Smart Read (1.5.4) */
@Composable
internal fun NotesSheet154(s: io.github.karlagathon.signumpdf.data.DocumentSession, onDismiss: () -> Unit, onAdd: () -> Unit, onPick: (Note153) -> Unit) {
    val ctx = LocalContext.current
    val revision = s.current
    var native by remember(revision) { mutableStateOf<List<Pair<Int, AnnotHit>>?>(null) }
    var under by remember(revision) { mutableStateOf<Map<Int, List<CharBox>>>(emptyMap()) }
    LaunchedEffect(revision) {
        try {
            val found = withContext(Dispatchers.IO) { PdfTools.annotationIndex(revision.rev) }
            native = found
            // the marked words of highlights and underlines, page by page (the list is already there)
            found.filter { it.second.lines.isNotEmpty() }.map { it.first }.distinct().forEach { p ->
                val chars = withContext(Dispatchers.IO) { runCatching { PdfEngine.scanPage(revision.rev, p).chars }.getOrDefault(emptyList()) }
                under = under + (p to chars)
            }
        } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch (error: Exception) { onDismiss(); App.fail(error) }
    }
    // 1.8.0 (owner: "bookmarks, notes, marks, how is that organised?"): everything the user left in this document stands in one list
    val pages = s.marks185
    val all = remember(native, under, revision, pages) { native?.let { l -> (pages.map { Note153(it, NoteKind153.BOOKMARK, RectF2(0f, 0f, 0f, 0f), "", null, null, null) } + Notes153.list(l, revision.overlays, under)).sortedBy { it.page } } }
    var tab by remember { mutableStateOf<NoteKind153?>(null) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0x99000000)).windowInsetsPadding(WindowInsets.statusBars)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
            Column(Modifier.fillMaxWidth().padding(top = 48.dp).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Color(0xFF101012)).goldTopLine()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .windowInsetsPadding(WindowInsets.navigationBars).windowInsetsPadding(WindowInsets.ime).padding(horizontal = 16.dp, vertical = 10.dp).testTag("notes153")) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.m180_notes_marks), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (!all.isNullOrEmpty()) {
                        RoundIcon153(if (searching) Icons.Outlined.Close else Icons.Outlined.Search, stringResource(if (searching) R.string.close else R.string.search), "notes_search153") {
                            searching = !searching; query = "" }
                        RoundIcon153(Icons.Outlined.Share, stringResource(R.string.d151_export_notes), "notes_export151") {
                            shareText153(ctx, s.name, s.name + "\n\n" + Notes153.export(all, { ctx.getString(R.string.page_n, it) }, { ctx.getString(noteName153(it)) })) }
                    } else RoundIcon153(Icons.Outlined.Close, stringResource(R.string.close), "notes_close153", onDismiss)
                }
                when {
                    all == null -> Text(stringResource(R.string.loading), color = Grey153, fontSize = 16.sp, modifier = Modifier.padding(vertical = 40.dp).align(Alignment.CenterHorizontally))
                    all.isEmpty() -> Empty153(canAdd = false) { }
                    else -> {
                        if (searching) BasicTextField(query, { query = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(14.dp)).background(Champagne.Card)
                            .border(1.dp, Champagne.Line, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 14.dp).testTag("notes_query153"),
                            singleLine = true, cursorBrush = SolidColor(Champagne.Soft), textStyle = TextStyle(color = Color.White, fontSize = 17.sp),
                            decorationBox = { inner -> Box { if (query.isEmpty()) Text(stringResource(R.string.search), color = Grey153, fontSize = 17.sp); inner() } })
                        val kinds = NoteKind153.entries.filter { k -> all.any { it.kind == k } }
                        if (tab !in kinds) tab = null
                        if (kinds.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            (listOf<NoteKind153?>(null) + kinds).forEach { k ->
                                val on = k == tab
                                val n = if (k == null) all.size else all.count { it.kind == k }
                                Column(Modifier.width(IntrinsicSize.Max).clickable(role = Role.Tab) { tab = k }.padding(top = 10.dp).testTag("notes_tab153_${k?.name ?: "ALL"}")) {
                                    Text(stringResource(if (k == null) R.string.p145_select_all else noteTab153(k)) + " $n", color = if (on) Champagne.Soft else Grey153, fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(bottom = 6.dp))
                                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (on) Champagne.Soft else Color.Transparent, RoundedCornerShape(2.dp)))
                                }
                            }
                        }
                        val names = kinds.associateWith { stringResource(noteName153(it)) }
                        val shown = all.filter { (tab == null || it.kind == tab) && (query.isBlank() || it.text.contains(query.trim(), true) || names.getValue(it.kind).contains(query.trim(), true)) }
                        val locale = LocalConfiguration.current.locales[0]
                        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 220.dp).padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (shown.isEmpty()) item { Text(stringResource(R.string.hits_n, 0), color = Grey153, fontSize = 16.sp, modifier = Modifier.padding(vertical = 24.dp)) }
                            shown.groupBy { it.page }.forEach { (page, list) ->
                                item(key = "p$page") { Text(stringResource(R.string.page_n, page + 1), color = Grey153, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp)) }
                                items(list.size) { i ->
                                    val n = list[i]
                                    NoteCard153(n, names.getValue(n.kind), n.date?.let { noteDate153(it, locale) }) {
                                        if (s.current === revision) onPick(n)
                                    }
                                }
                            }
                        }
                    }
                }
                if (all != null) { val p = s.lastPage.coerceIn(0, (s.geoms.size - 1).coerceAtLeast(0)); val on = p in s.marks185; val shape = RoundedCornerShape(18.dp)
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        @Composable fun one(icon: ImageVector, label: String, tag: String, gold: Boolean, run: () -> Unit) = Row(Modifier.weight(1f).heightIn(min = 58.dp).clip(shape).then(if (gold) Modifier.background(Champagne.Fill) else Modifier.border(1.dp, Champagne.Line, shape)).clickable(role = Role.Button, onClick = run).testTag(tag).padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) { Icon(icon, null, tint = if (gold) Champagne.Ink else Champagne.Soft, modifier = Modifier.size(25.dp))
                            io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(label, if (gold) Champagne.Ink else Champagne.Soft, Modifier.weight(1f, fill = false).padding(start = 8.dp), maxSp = 17f, minSp = 12f, lines = 2) }
                        one(if (on) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, stringResource(R.string.this_page), "notes_page185", false) { io.github.karlagathon.signumpdf.ui.read.toggleMark185(s, p) }
                        if (s.info?.canAnnotate == true) one(Icons153.Note, stringResource(R.string.x185_new_note), "notes_add153", true) { onDismiss(); onAdd() }
                    } }
            }
        }
    }
}

/** the date the way the phone writes it: the time for today, else day and month (with the year when it is another one) */
internal fun noteDate153(at: Long, locale: java.util.Locale, now: Long = System.currentTimeMillis()): String {
    val a = java.util.Calendar.getInstance().apply { timeInMillis = at }; val b = java.util.Calendar.getInstance().apply { timeInMillis = now }
    val sameYear = a.get(java.util.Calendar.YEAR) == b.get(java.util.Calendar.YEAR)
    return if (sameYear && a.get(java.util.Calendar.DAY_OF_YEAR) == b.get(java.util.Calendar.DAY_OF_YEAR))
        java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, locale).format(java.util.Date(at))
    else java.text.DateFormat.getDateInstance(if (sameYear) java.text.DateFormat.SHORT else java.text.DateFormat.MEDIUM, locale).format(java.util.Date(at))
}

@Composable
private fun RoundIcon153(icon: ImageVector, label: String, tag: String, run: () -> Unit) {
    Box(Modifier.size(50.dp).clip(CircleShape).clickable(role = Role.Button, onClick = run).testTag(tag), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = Champagne.Soft, modifier = Modifier.size(28.dp)) }
}

@Composable
private fun NoteCard153(n: Note153, name: String, date: String?, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth().clip(shape).background(Champagne.Card).border(1.dp, Champagne.Edge, shape).clickable(role = Role.Button, onClick = onOpen)
        .padding(12.dp).testTag("notes_item153"), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF202023)), contentAlignment = Alignment.Center) {
            Icon(noteIcon153(n.kind), null, tint = Champagne.Soft, modifier = Modifier.size(28.dp)) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = Champagne.Soft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (date != null) Text(date, color = Grey153, fontSize = 13.sp, maxLines = 1)
            }
            val text = n.text.ifEmpty { if (n.kind == NoteKind153.DRAWING) stringResource(R.string.d153_by_hand) else "" }
            if (text.isNotEmpty()) Text(text, color = if (n.text.isEmpty()) Grey153 else Color.White, fontSize = 17.sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
private fun Empty153(canAdd: Boolean, onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 18.dp).testTag("notes_empty153"), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons153.Note, null, tint = Champagne.Soft, modifier = Modifier.size(64.dp))
        Text(stringResource(R.string.d153_no_notes), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
        Text(stringResource(R.string.d153_no_notes_how), color = Grey153, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        if (canAdd) Column(Modifier.padding(top = 10.dp).clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onAdd).padding(horizontal = 16.dp, vertical = 6.dp).testTag("notes_add153"),
            horizontalAlignment = Alignment.CenterHorizontally) {
            GoldRound153(Icons.Outlined.Add, 76.dp)
            Text(stringResource(R.string.d153_add_note), color = Champagne.Soft, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** the note that is circled on the page: what it says and what can be done with it */
@Composable
internal fun BoxScope.NotePanel153(st: WsState, actions: DocActions, onEditObject: (String) -> Unit) {
    val n = st.note153 ?: return
    if (st.dialog != null) return
    val s = st.s; val ctx = LocalContext.current
    val shape = RoundedCornerShape(22.dp)
    val name = stringResource(noteName153(n.kind))
    val may = if (n.hit != null) s.info?.canAnnotate == true else s.info?.canModify == true
    Column(Modifier.align(Alignment.BottomCenter).padding(10.dp).widthIn(max = 560.dp).fillMaxWidth().clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFF4A4334), shape).goldTopLine()
        .testTag("note_panel153")) {
        val look = st.noteLook156
        if (look != null && n.hit != null) {
            io.github.karlagathon.signumpdf.ui.components.StylePanel156(kindType156(n.hit.subtype), look, { st.noteLook156 = it }, { st.applyNoteLook156(actions) })
            return@Column
        }
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name + " · " + stringResource(R.string.page_n, n.page + 1), color = Champagne.Soft, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            RoundIcon153(Icons.Outlined.Close, stringResource(R.string.close), "note_panel_close153") { st.note153 = null }
        }
        if (n.text.isNotEmpty()) Text(n.text, color = Color.White, fontSize = 18.sp, modifier = Modifier.heightIn(max = 140.dp).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 10.dp))
        else if (n.kind == NoteKind153.DRAWING) Text(stringResource(R.string.d153_by_hand), color = Grey153, fontSize = 17.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp))
        HorizontalDivider(color = Champagne.Edge, modifier = Modifier.padding(horizontal = 16.dp))
        val copied = stringResource(R.string.copied); val gone = stringResource(R.string.d153_note_removed); val undo = stringResource(R.string.undo)
        ToolStrip153(listOfNotNull(
            if (may) Item144("edit", Icons153.Pen, stringResource(R.string.document_edit)) {
                if (n.hit != null) st.dialog = Dlg.NoteView(n.page, n.hit) else n.mark?.let(onEditObject) } else null,
            // 1.5.6: colour, line strength and opacity of a mark
            if (may && n.hit != null && kindType156(n.hit.subtype) != null) Item144("colour", Icons.Outlined.Palette, stringResource(R.string.sel_colour)) {
                val h = n.hit; st.noteLook156 = io.github.karlagathon.signumpdf.ui.components.MarkStyle156(h.argb ?: 0xFFFFEB3B.toInt(), h.width, h.opacity ?: if (h.subtype == "Highlight") .42f else 1f) } else null,
            if (n.text.isNotEmpty() && s.info?.canCopy != false) Item144("copy", Icons.Outlined.ContentCopy, stringResource(R.string.sel_copy_short)) {
                ctx.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("note", n.text)); App.toast(copied) } else null,
            Item144("share", Icons.Outlined.Share, stringResource(R.string.share)) {
                shareText153(ctx, s.name, s.name + "\n" + Notes153.export(listOf(n), { ctx.getString(R.string.page_n, it) }, { name })) },
            if (may) Item144("remove", Icons.Outlined.Delete, stringResource(R.string.remove)) {
                st.note153 = null
                if (n.hit != null) actions.deleteAnnotation(n.page, n.hit, offerUndo = true)
                else n.mark?.let { id -> st.remove(id); App.toastAction(gone, undo) { App.scope.launch { s.undo() } } } } else null))
    }
}

/** the kinds of marks that have a colour of their own */
private fun kindType156(subtype: String): io.github.karlagathon.signumpdf.pdf.MarkupType? = when (subtype) {
    "Highlight" -> io.github.karlagathon.signumpdf.pdf.MarkupType.HIGHLIGHT
    "Underline" -> io.github.karlagathon.signumpdf.pdf.MarkupType.UNDERLINE
    "StrikeOut" -> io.github.karlagathon.signumpdf.pdf.MarkupType.STRIKEOUT
    else -> null
}
