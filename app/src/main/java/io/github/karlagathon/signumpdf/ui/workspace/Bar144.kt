package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.foundation.combinedClickable
import io.github.karlagathon.signumpdf.pdf.DocumentFonts
import io.github.karlagathon.signumpdf.pdf.MarkupType
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/*
 * SIGNUM 1.4.4 "Smart Editing, Precision & Workspace" (owner's package 17.12.2026, phases 01–04).
 *
 * Main document bar, EXACT order: EDIT | INSERT | SHARE | SAVE | PRINT | MORE — all six at once, white outline icons,
 * one word each. EDIT is grey until something editable is selected. EDIT / INSERT replace the bar with ONE row
 * that scrolls endlessly in both directions (a swipe never triggers a tool); a tool's choices open ONE upward list.
 * Back closes the list, then the row. Only one menu is ever open.
 */

private val Gold144 = Color(0xFFE2C98F)
private val GoldLight144 = Color(0xFFE2C98F)
private val Panel144 = Color(0xFF17171A)
private val Disabled144 = Color(0xFF66666B)

/** one entry of a row or list */
internal class Item144(
    val key: String,
    val icon: ImageVector?,
    val label: String,
    val enabled: Boolean = true,
    val danger: Boolean = false,
    val glyph: (@Composable (Color) -> Unit)? = null,
    val onClick: () -> Unit,
)

/** when the new bar is the bar (nothing is being typed, placed, drawn or filled) */
internal fun bar144Visible(st: WsState): Boolean =
    !st.formEditMode && !st.fillSession && st.sfRun == null && st.fieldEdit == null && !st.smartTap &&
        st.pendingField == null && st.pendingPlace == null && st.mode != WsMode.REDACT &&
        st.newTextStyle == null && st.newTextDraft == null && st.nativeEdit == null && st.inlineEdit == null &&
        (st.tool == Tool.SELECT || st.tool == Tool.SELECT_TEXT)

/** something EDIT can work on */
internal fun editTarget144(st: WsState): Boolean =
    st.textSel != null || st.nativeSel != null || st.annotSel != null ||
        st.selectedOverlay()?.let { it.kind != OverlayKind.REDACT } == true

/** colour, line, save and order: the windows that belong to the bar, wherever the bar stands */
@Composable
internal fun BarDialogs144(st: WsState, actions: DocActions, h: BarHooks) {
    when (st.style145) {
        "colour" -> {
            val annot = st.annotSel
            val sel = st.selectedOverlay()
            val start = sel?.color ?: st.markColor
            val isHighlight = annot != null && annot.second.subtype == "Highlight"
            CustomColourDialog(start, { st.style145 = null }, opacity = if (isHighlight) Prefs.markOpacity145 else null,
                highlightPreview = isHighlight, onOpacity = { Prefs.putMarkOpacity145(it) }) { col ->
                st.style145 = null
                if (annot != null) actions.restyleAnnotation(annot.first, annot.second, col)
                else if (sel != null) st.update(sel.copy(color = col))
            }
        }
        "ink" -> st.selectedOverlay()?.let { o -> InkStyleDialog145(st, o) { st.style145 = null } } ?: run { st.style145 = null }
    }
    st.choice144?.let {
        when (it) {
            "save" -> SaveSheet145(st, actions) { st.choice144 = null }
            "customize" -> CustomizeBars145(editItems144(st, actions), insertItems144(st, h), st.orderTab153) { st.choice144 = null; st.orderTab153 = 0 }
            else -> ChoiceList144(st, actions, h, it)
        }
    }
}

@Composable
internal fun Bar144(st: WsState, actions: DocActions, h: BarHooks) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().background(c.background)) {
        BarDialogs144(st, actions, h)
        if (!st.editing153 || st.bar144 != null || editTarget144(st) || st.selectedOverlay() != null) HorizontalDivider(color = c.separator)
        when (st.bar144) {
            "edit" -> SubRow144("edit", arrange145("edit", editItems144(st, actions)).let { all -> if (st.editing153) all.filter { it.enabled } else all },
                onOrder = { st.orderTab153 = 1; st.choice144 = "customize" }) { st.bar144 = null; st.choice144 = null }
            "insert" -> SubRow144("insert", arrange145("insert", insertItems144(st, h)), onOrder = { st.orderTab153 = 2; st.choice144 = "customize" }) { st.bar144 = null; st.choice144 = null }
            else -> if (st.editing153 || h.showEditingTools) EditTools153(st, actions, h) else MainRow144(st, actions)
        }
    }
}

/** 1.4.5 item 17: the six main buttons in the order and with the on/off the user chose */
internal val MAIN145 = listOf("edit", "insert", "share", "save", "print", "more")

/** the user's order / on-off applied to a list of items (unknown items keep their place at the end) */
@Composable
internal fun arrange145(key: String, items: List<Item144>): List<Item144> {
    @Suppress("UNUSED_VARIABLE") val rev = Prefs.barRevision145
    val layout = Prefs.barLayout145(key, items.map { it.key })
    return layout.filter { it.second }.mapNotNull { (id, _) -> items.firstOrNull { it.key == id } }
}

@Composable
private fun MainRow144(st: WsState, actions: DocActions) {
    val s = st.s
    @Suppress("UNUSED_VARIABLE") val rev = Prefs.barRevision145
    val shown = Prefs.barLayout145("main", MAIN145).filter { it.second || it.first == "more" }.map { it.first }
    val customize = { st.closeMenus144(); st.orderTab153 = 0; st.choice144 = "customize" }
    if (shown.isEmpty()) {
        // everything was switched off: one small button brings the choice back (owner: never get stuck)
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { customize() }.testTag("bar145_customize_only"),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Tune, null, tint = Gold144)
            Text(stringResource(R.string.t145_customize), color = Gold144, modifier = Modifier.padding(start = 8.dp))
        }
        return
    }
    Row(Modifier.fillMaxWidth().testTag("document_speed_dial").padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
        val m = Modifier.weight(1f)
        shown.forEach { id ->
            when (id) {
                "edit" -> BarButton144(io.github.karlagathon.signumpdf.ui.components.Icons153.Pen, stringResource(R.string.document_edit), m.testTag("doc_bar_edit"), onLong = customize) {
                    // 1.5.3: always works — editing starts, and a tap picks what to change
                    st.startEditing153()
                }
                "insert" -> BarButton144(Icons.Outlined.AddCircleOutline, stringResource(R.string.insert), m.testTag("doc_bar_insert"), true, st.bar144 == "insert", customize) {
                    st.choice144 = null; st.dock144 = null; st.ctxMenu144 = false; st.bar144 = "insert"
                }
                "share" -> BarButton144(Icons.Outlined.Share, stringResource(R.string.share), m.testTag("doc_bar_share"), onLong = customize) {
                    st.closeMenus144(); actions.shareChecked()
                }
                // SAVE is always enabled, also for an unchanged document
                "save" -> BarButton144(Icons.Outlined.Save, stringResource(R.string.save), m.testTag("doc_bar_save"), true, st.choice144 == "save", customize) {
                    st.bar144 = null; st.choice144 = if (st.choice144 == "save") null else "save"
                }
                "print" -> BarButton144(Icons.Outlined.Print, stringResource(R.string.t_print), m.testTag("doc_bar_print"), onLong = customize) {
                    st.closeMenus144(); actions.print()
                }
                "more" -> BarButton144(Icons.Outlined.MoreHoriz, stringResource(R.string.more), m.testTag("viewer_document_options"), onLong = customize) {
                    st.closeMenus144(); st.sheet = true
                }
            }
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun BarButton144(icon: ImageVector, label: String, modifier: Modifier, enabled: Boolean = true, active: Boolean = false,
                         onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    val tint = when { !enabled -> Disabled144; active -> GoldLight144; else -> Color.White }
    Column(
        // 1.4.5 item 17: a long press on the bar opens "Customize toolbar" (also on a greyed button)
        modifier.heightIn(min = 60.dp).combinedClickable(role = Role.Button, onClickLabel = label,
            onLongClick = onLong, onClick = { if (enabled) onClick() })
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = if (enabled) GoldLight144 else tint, modifier = Modifier.size(28.dp))
        // one word, never wrapped or cut: AdaptiveLabel shrinks only when the system font is huge
        io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(label, tint, Modifier.fillMaxWidth().padding(horizontal = 1.dp))
    }
}

/**
 * One horizontal row of a submenu with a fixed Back at the left. The items repeat endlessly in both directions
 * (last → first and first → last); about four are seen on a phone, more on wide screens.
 */
@Composable
private fun SubRow144(name: String, items: List<Item144>, onOrder: () -> Unit, onBack: () -> Unit) {
    val c = LocalSignum.current
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("bar144_$name")) {
        val backW = 58.dp
        val avail = maxWidth - backW * 2
        val count = if (avail < 420.dp) 4 else (avail.value / 96f).toInt().coerceAtLeast(4)
        val itemW = avail / count
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(backW).heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onBack).testTag("bar144_back").padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = Gold144, modifier = Modifier.size(28.dp))
                Text(stringResource(R.string.back), color = Gold144, fontSize = 12.sp, maxLines = 1, softWrap = false)
            }
            Box(Modifier.width(1.dp).height(44.dp).background(c.separator))
            if (items.isEmpty()) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            else {
            val n = items.size
            val start = remember(name, n) { (Int.MAX_VALUE / 2).let { it - it % n } }
            val state = rememberLazyListState(start)
            LazyRow(state = state, modifier = Modifier.weight(1f)) {
                items(Int.MAX_VALUE, key = null) { i ->
                    val it = items[i % n]
                    RowItem144(it, Modifier.width(itemW))
                }
            }
            }
            // 1.5.3: order and on / off always at hand at the right end
            Box(Modifier.width(1.dp).height(44.dp).background(c.separator))
            Column(Modifier.width(backW).heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onOrder).testTag("bar144_order153").padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Outlined.Tune, null, tint = Gold144, modifier = Modifier.size(28.dp))
                io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(stringResource(R.string.d153_order), Gold144, Modifier.fillMaxWidth().padding(horizontal = 1.dp), maxSp = 12f, minSp = 8f)
            }
        }
    }
}

@Composable
private fun RowItem144(it: Item144, modifier: Modifier) {
    val tint = when { !it.enabled -> Disabled144; it.danger -> Color(0xFFFF6B6B); else -> Color.White }
    Column(
        modifier.heightIn(min = 64.dp).clickable(enabled = it.enabled, role = Role.Button, onClickLabel = it.label, onClick = it.onClick)
            .testTag("bar144_item_" + it.key).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
            val gold = if (it.enabled && !it.danger) GoldLight144 else tint
            if (it.glyph != null) it.glyph.invoke(gold) else if (it.icon != null) Icon(it.icon, null, tint = gold, modifier = Modifier.size(30.dp))
        }
        OneLine145(it.label, tint)
    }
}

// ------------------------------------------------------------------------------------------------ EDIT

@Composable
internal fun editItems144(st: WsState, actions: DocActions): List<Item144> {
    val s = st.s
    val canModify = s.info?.canModify == true
    val canAnnotate = s.info?.canAnnotate == true
    val ts = st.textSel
    val sel = st.selectedOverlay()?.takeIf { it.kind != OverlayKind.REDACT }
    val native = st.nativeSel
    val annot = st.annotSel
    fun done() { st.bar144 = null; st.choice144 = null }
    fun textStyle(change: (Overlay) -> Overlay) { sel?.let { st.update(change(it)) } }
    val textObj = sel?.takeIf { it.kind == OverlayKind.TEXT }
    return listOf(
        Item144("text", Icons.Outlined.TextFields, stringResource(R.string.text),
            enabled = canModify && (ts != null || textObj != null)) {
            done()
            when {
                ts != null -> actions.editSelection(ts)
                textObj != null -> st.startEditOverlay(textObj, textObj.text.length)
            }
        },
        Item144("erase", Icons.Outlined.Backspace, stringResource(R.string.sel_erase_short),
            enabled = canModify && (ts != null || sel?.kind == OverlayKind.WHITEOUT)) {
            done()
            when {
                ts != null -> actions.eraseSelection(ts)
                sel?.kind == OverlayKind.WHITEOUT -> actions.eraseArea(sel)
            }
        },
        // visual concealment only — never called a secure redaction
        Item144("cover", Icons.Outlined.CropSquare, stringResource(R.string.b144_cover),
            enabled = canModify && (ts != null || native != null)) {
            done()
            val target = when {
                ts != null -> paletteTarget(st, PaletteKind.TEXT_SELECTION)
                native != null -> native.page to native.bounds
                else -> null
            }
            target?.let { (page, b) ->
                st.textSel = null; st.nativeSel = null
                st.add(Overlay(newId(), OverlayKind.WHITEOUT, page, (b.left + b.right) / 2, (b.top + b.bottom) / 2, b.width + 2f, b.height + 2f,
                    color = 0xFFFFFFFF.toInt(), lockAspect = false))
            }
        },
        Item144("remove", Icons.Outlined.Delete, stringResource(R.string.remove),
            enabled = (canModify && (sel != null || native != null)) || (canAnnotate && annot != null)) {
            done()
            when {
                sel != null -> st.remove(sel.id)
                native != null -> actions.applyNativeImage(native, delete = true)
                annot != null -> actions.deleteAnnotation(annot.first, annot.second)
            }
        },
        Item144("highlight", Icons.Outlined.BorderColor, stringResource(R.string.highlight),
            enabled = (canAnnotate && ts != null) || (canModify && textObj != null)) {
            done()
            if (ts != null) actions.markSelection(ts, MarkupType.HIGHLIGHT, null)
            else textStyle { it.copy(highlight = if (it.highlight == 0) st.markupColor(MarkupType.HIGHLIGHT) else 0) }
        },
        Item144("underline", Icons.Outlined.FormatUnderlined, stringResource(R.string.underline),
            enabled = (canAnnotate && ts != null) || (canModify && textObj != null)) {
            done()
            if (ts != null) actions.markSelection(ts, MarkupType.UNDERLINE, null) else textStyle { it.copy(underline = !it.underline) }
        },
        Item144("strike", Icons.Outlined.FormatStrikethrough, stringResource(R.string.strikeout),
            enabled = (canAnnotate && ts != null) || (canModify && textObj != null)) {
            done()
            if (ts != null) actions.markSelection(ts, MarkupType.STRIKEOUT, null) else textStyle { it.copy(strike = !it.strike) }
        },
        // 1.4.5 items 18 / 19: colour of a highlight / underline (with see-through) or of a text, shape or drawing
        Item144("colour", Icons.Outlined.Palette, stringResource(R.string.i145_colour),
            enabled = (canAnnotate && annot != null && annot.second.subtype in setOf("Highlight", "Underline", "StrikeOut")) ||
                (canModify && sel != null && sel.kind !in setOf(OverlayKind.SIGNATURE, OverlayKind.IMAGE))) {
            done(); st.style145 = "colour"
        },
        // 1.4.5 item 21: signature / stamp / picture — colour, brightness, contrast, thickness
        Item144("ink", Icons.Outlined.Tune, stringResource(R.string.i145_ink_short),
            enabled = canModify && sel != null && sel.kind in setOf(OverlayKind.SIGNATURE, OverlayKind.IMAGE)) {
            done(); st.style145 = "ink"
        },
        Item144("comment", Icons.Outlined.ChatBubbleOutline, stringResource(R.string.comment),
            enabled = canAnnotate && (ts != null || sel != null || native != null || annot != null)) {
            done()
            when {
                ts != null -> st.dialog = Dlg.Comment(ts)
                annot != null -> st.dialog = Dlg.NoteView(annot.first, annot.second)
                sel != null -> { st.selected = null; st.dialog = Dlg.Note(sel.page, sel.cx, sel.cy - sel.h / 2) }
                native != null -> { st.nativeSel = null; st.dialog = Dlg.Note(native.page, native.bounds.left, native.bounds.top) }
            }
        },
    )
}

// ------------------------------------------------------------------------------------------------ INSERT

@Composable
internal fun insertItems144(st: WsState, h: BarHooks): List<Item144> {
    val s = st.s
    val canModify = s.info?.canModify == true
    val canAnnotate = s.info?.canAnnotate == true
    val ctx = LocalContext.current; val board = ctx.getSystemService(android.content.ClipboardManager::class.java)
    /** the menu closes; the chosen thing waits for a tap on the page */
    fun start() {
        st.closeMenus144(); st.dock144 = null
        st.selected = null; st.textSel = null; st.nativeSel = null; st.annotSel = null
        st.textChain = false
        if (st.mode == WsMode.VIEW && canModify) st.mode = WsMode.EDIT
    }
    return listOf(
        Item144("text", Icons.Outlined.TextFields, stringResource(R.string.text), enabled = canModify) {
            start(); st.newTextStyle = NewTextStyle.remembered(DocumentFonts.DEFAULT_ID)
        },
        // Shapes stays second (package rule)
        Item144("shapes", Icons.Outlined.Category, stringResource(R.string.mk_shapes), enabled = canModify) {
            st.choice144 = if (st.choice144 == "shapes") null else "shapes"
        },
        Item144("signature", Icons.Outlined.Draw, stringResource(R.string.signature), enabled = canModify) {
            start(); st.dialog = Dlg.SigChooser
        },
        Item144("stamp", Icons.Outlined.Verified, stringResource(R.string.mk_stamp), enabled = canModify) {
            start(); st.dialog = Dlg.Stamp
        },
        Item144("watermark", Icons.Outlined.WaterDrop, stringResource(R.string.b144_watermark), enabled = canModify) {
            start(); st.dialog = Dlg.Watermark
        },
        Item144("date", Icons.Outlined.Event, stringResource(R.string.b144_date), enabled = canModify) {
            st.choice144 = if (st.choice144 == "date") null else "date"
        },
        Item144("time", Icons.Outlined.Schedule, stringResource(R.string.b144_time), enabled = canModify) {
            st.choice144 = if (st.choice144 == "time") null else "time"
        },
        Item144("photo", Icons.Outlined.Image, stringResource(R.string.b144_photo), enabled = canModify) {
            start(); h.pickImage()
        },
        Item144("comment", Icons.Outlined.ChatBubbleOutline, stringResource(R.string.comment), enabled = canAnnotate || canModify) {
            start(); st.tool = Tool.NOTE; App.toast(App.str(R.string.tap_to_place))
        },
        Item144("smartfill", Icons.Outlined.AutoFixHigh, stringResource(R.string.b144_smartfill), enabled = s.info?.canFill != false) {
            start()
            if (Prefs.smartFill) st.smartTap = true else st.dialog = Dlg.SmartFill
        },
        // 1.5.9: what was copied — an object of Signum as it is, or text from anywhere in the remembered text style
        Item144("paste", Icons.Outlined.ContentPaste, stringResource(R.string.paste), enabled = canModify && (OverlayClipboard.item != null || board?.primaryClipDescription?.hasMimeType("text/*") == true)) {
            start()
            val o = OverlayClipboard.item?.takeIf { it.kind != OverlayKind.INK }
            if (o != null) { st.pendingPlace = o.copy(id = newId()); placeHint159(st) }
            else board?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { placeText144(st, ctx, it.take(4000)) }
        },
        // owner 17.12.2026: Draw stays in INSERT as well
        Item144("draw", Icons.Outlined.Gesture, stringResource(R.string.draw), enabled = canModify) {
            start(); st.tool = Tool.INK; st.drawPanel = true
        },
    )
}

// ------------------------------------------------------------------------------------------------ choice lists

@Composable
private fun ChoiceList144(st: WsState, actions: DocActions, h: BarHooks, which: String) {
    val title: String
    val items: List<Item144>
    when (which) {
        "save" -> {
            title = stringResource(R.string.save)
            val noChanges = stringResource(R.string.b144_no_changes)
            items = listOf(
                Item144("save", Icons.Outlined.Save, stringResource(R.string.save)) {
                    st.choice144 = null
                    if (st.s.dirty || st.s.current.overlays.isNotEmpty()) actions.saveChecked() else App.toast(noChanges)
                },
                Item144("save_as", Icons.Outlined.SaveAs, stringResource(R.string.save_as)) { st.choice144 = null; actions.saveAs() },
                Item144("convert", Icons.Outlined.SwapHoriz, stringResource(R.string.t_convert)) { st.choice144 = null; st.dialog = Dlg.SaveFormat },
                Item144("export", Icons.Outlined.FileUpload, stringResource(R.string.export)) { st.choice144 = null; st.dialog = Dlg.Export },
            )
        }
        "shapes" -> {
            title = stringResource(R.string.mk_shapes)
            items = shapeItems144(st)
        }
        "date", "time" -> {
            title = stringResource(if (which == "date") R.string.b144_date else R.string.b144_time)
            items = timeItems159(st, which)
        }
        else -> { st.choice144 = null; return }
    }
    val c = LocalSignum.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).clip(RoundedCornerShape(18.dp))
            .background(Panel144).border(1.dp, Gold144.copy(alpha = .45f), RoundedCornerShape(18.dp)).testTag("choice144_$which"),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = GoldLight144, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).clickable(role = Role.Button) { st.choice144 = null }.testTag("choice144_close"),
                contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text2) }
        }
        Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()).padding(bottom = 6.dp)) {
            items.forEach { it ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(enabled = it.enabled, role = Role.Button, onClick = it.onClick)
                    .testTag("choice144_item_" + it.key).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                        val tint = if (it.enabled) Gold144 else Disabled144
                        if (it.glyph != null) it.glyph.invoke(tint) else if (it.icon != null) Icon(it.icon, null, tint = tint, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(it.label, color = if (it.enabled) Color.White else Disabled144, fontSize = 16.sp)
                }
            }
        }
    }
}

/** a ready text (date / time) that the next tap places, in the remembered text style */
internal fun placeText144(st: WsState, ctx: android.content.Context, text: String) {
    val style = NewTextStyle.remembered(DocumentFonts.DEFAULT_ID)
    val (w, h) = OverlayRender.measureText(ctx, text, style.size, style.bold, style.familyId, style.italic)
    st.selected = null; st.textSel = null
    if (st.mode == WsMode.VIEW && st.s.info?.canModify == true) st.mode = WsMode.EDIT
    st.pendingPlace = Overlay(newId(), OverlayKind.TEXT, 0, 0f, 0f, w, h, text = text, fontSize = style.size, bold = style.bold,
        color = style.color, fontFamilyId = style.familyId, italic = style.italic, underline = style.underline,
        strike = style.strike, highlight = style.highlight, lockAspect = true)
    placeHint159(st)
}

/** 1.5.9: while editing the row at the bottom already says it, so no second message on top of it */
internal fun placeHint159(st: WsState) { if (!st.editing153) App.toast(App.str(R.string.tap_to_place)) }

/** every existing shape (ShapeChoice) plus square and quotation marks; the next tap places it at a visible size */
@Composable
internal fun shapeItems144(st: WsState): List<Item144> {
    val ctx = LocalContext.current
    fun place(kind: OverlayKind, w: Float, h: Float, filled: Boolean = false, rounded: Boolean = false, lock: Boolean = true) {
        st.closeMenus144(); st.selected = null
        if (st.mode == WsMode.VIEW && st.s.info?.canModify == true) st.mode = WsMode.EDIT
        st.pendingPlace = Overlay(newId(), kind, 0, 0f, 0f, w, h, color = st.shapeColor, strokeWidth = st.shapeWidth,
            lockAspect = lock, filled = filled, rounded = rounded)
        placeHint159(st)
    }
    fun mark(points: List<Float>, size: Float = 22f) {
        st.closeMenus144(); st.selected = null
        if (st.mode == WsMode.VIEW && st.s.info?.canModify == true) st.mode = WsMode.EDIT
        val f = size / 16f
        st.pendingPlace = Overlay(newId(), OverlayKind.INK, 0, 0f, 0f, size, size, color = st.shapeColor,
            strokeWidth = (st.shapeWidth).coerceAtLeast(1.5f), points = points.map { it * f }, lockAspect = true)
        placeHint159(st)
    }
    val base = ShapeChoice.entries.map { ch ->
        Item144("shape_" + ch.name.lowercase(), null, stringResource(ch.label), glyph = { t -> ShapeIcon(ch, t, Modifier.size(26.dp)) }) {
            when (ch) {
                ShapeChoice.TICK -> mark(listOf(0f, 9f, 6f, 16f, 16f, 0f))
                ShapeChoice.CROSS -> mark(listOf(0f, 0f, 16f, 16f, 8f, 8f, 16f, 0f, 0f, 16f))
                ShapeChoice.DOT_SMALL -> place(OverlayKind.ELLIPSE, 6f, 6f, filled = true)
                ShapeChoice.DOT_MEDIUM -> place(OverlayKind.ELLIPSE, 10f, 10f, filled = true)
                ShapeChoice.DOT_LARGE -> place(OverlayKind.ELLIPSE, 16f, 16f, filled = true)
                ShapeChoice.RECTANGLE -> place(OverlayKind.RECT, 120f, 80f, lock = false)
                ShapeChoice.ROUNDED -> place(OverlayKind.RECT, 140f, 80f, rounded = true, lock = false)
                ShapeChoice.ELLIPSE -> place(OverlayKind.ELLIPSE, 120f, 80f, lock = false)
                ShapeChoice.CIRCLE -> place(OverlayKind.ELLIPSE, 80f, 80f)
                ShapeChoice.TRIANGLE -> place(OverlayKind.TRIANGLE, 90f, 80f, lock = false)
                ShapeChoice.LINE -> place(OverlayKind.LINE, 120f, 14f, lock = false)
                ShapeChoice.ARROW -> place(OverlayKind.ARROW, 120f, 20f, lock = false)
            }
        }
    }
    val square = Item144("shape_square", Icons.Outlined.CropSquare, stringResource(R.string.b144_square)) { place(OverlayKind.RECT, 80f, 80f) }
    val quotes = Item144("shape_quotes", null, stringResource(R.string.b144_quotes),
        glyph = { t -> Text(QUOTE_GLYPH144, color = t, fontSize = 24.sp, fontWeight = FontWeight.Bold) }) {
        st.closeMenus144()
        placeText144(st, ctx, "\u201E \u201C")
    }
    // existing order kept; square after the rectangle, quotation marks at the end
    val i = base.indexOfFirst { it.key == "shape_rectangle" }.coerceAtLeast(0)
    return base.take(i + 1) + square + base.drop(i + 1) + quotes
}
private const val QUOTE_GLYPH144 = "\u201C\u201D"


/**
 * 1.4.5 item 22: a label that always stays on one line (e.g. "Wasserzeichen", "Filigrana"): it shrinks a little when
 * needed, down to a readable minimum; a word is never broken.
 */
@Composable
internal fun OneLine145(text: String, color: Color, maxSp: Float = 12.5f, minSp: Float = 9f) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val base = androidx.compose.material3.LocalTextStyle.current
        val avail = constraints.maxWidth
        val size = remember(text, avail, base) {
            var sp = maxSp
            while (sp > minSp && measurer.measure(text, base.copy(fontSize = sp.sp), softWrap = false, maxLines = 1).size.width > avail) sp -= 0.5f
            sp
        }
        Text(text, color = color, fontSize = size.sp, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}
