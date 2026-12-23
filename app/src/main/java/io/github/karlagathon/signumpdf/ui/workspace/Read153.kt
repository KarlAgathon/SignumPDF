package io.github.karlagathon.signumpdf.ui.workspace

import io.github.karlagathon.signumpdf.ui.read.LookBar157
import io.github.karlagathon.signumpdf.ui.read.OptionsRow154
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.Pageview
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.TouchApp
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.Icons153
import io.github.karlagathon.signumpdf.ui.components.MarkBar154
import io.github.karlagathon.signumpdf.ui.components.MarkExtra154
import io.github.karlagathon.signumpdf.ui.components.MarkTool154
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.champagne

/*
 * 1.5.3 (owner 22.12.2026, mockups "Čitanje tačkice", "Uredi koraci" and menu idea B "Lepeza"):
 * reading = the page alone with small dots; the dots fan out into My notes, Reading, Edit and Tools.
 * editing = tap what you want to change, then only the tools for that thing.
 */

private val Dark153 = Color(0xFF22201C)
private val Off153 = Color(0xFF66666B)

private class Fan153(val icon: ImageVector, val label: Int, val tag: String, val run: () -> Unit)

/** the dots at the bottom right and the fan of round buttons that comes out of them */
@Composable
internal fun BoxScope.FanMenu153(open: Boolean, onOpen: (Boolean) -> Unit, visible: Boolean, busy: Boolean,
                                 onNotes: () -> Unit, onRead: () -> Unit, onLens: () -> Unit, onEdit: () -> Unit, onTools: () -> Unit) {
    if (!visible && !open) return
    val items = listOf(Fan153(Icons153.Note, R.string.d153_fan_notes, "read_notes151", onNotes), Fan153(Icons153.Book, R.string.d153_fan_read, "read_reader151", onRead),
        Fan153(Icons.Outlined.ZoomIn, R.string.d159_lens, "read_lens159", onLens),
        Fan153(Icons153.Pen, R.string.document_edit, "read_edit153", onEdit), Fan153(Icons153.Bars, R.string.d153_fan_tools, "read_tools153", onTools))
    if (open) Box(Modifier.fillMaxSize().background(Color(0x52000000)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpen(false) }
        .testTag("fan_scrim153"))
    val flat = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    @Composable fun round(it: Fan153, order: Int) {
        // they fly out of the dots one after the other
        var out by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { out = true }
        val t by animateFloatAsState(if (out) 1f else 0f, tween(180, delayMillis = order * 35), label = "fan")
        val label = stringResource(it.label)
        val fly = Modifier.graphicsLayer { alpha = t; scaleX = .6f + .4f * t; scaleY = .6f + .4f * t
            if (flat) translationX = (1f - t) * 60.dp.toPx() else translationY = (1f - t) * 60.dp.toPx() }
        @Composable fun word() = Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Dark153).border(1.dp, Color(0xFF4A4334), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp)) { Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        @Composable fun circle() = Box(Modifier.size(56.dp).clip(CircleShape).background(Dark153).border(1.dp, Color(0xFF786848), CircleShape), contentAlignment = Alignment.Center) {
            Icon(it.icon, null, tint = Champagne.Soft, modifier = Modifier.size(28.dp)) }
        val tap = fly.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) { onOpen(false); it.run() }
            .semantics { contentDescription = label }.testTag(it.tag)
        if (flat) Column(tap, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) { word(); circle() }
        else Row(tap, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { word(); circle() }
    }
    @Composable fun dots() {
        val label = stringResource(if (open) R.string.close else R.string.d153_menu)
        Box(Modifier.size(56.dp).clip(CircleShape).clickable(role = Role.Button) { onOpen(!open) }.semantics { contentDescription = label }
            .testTag("viewer_restore_controls"), contentAlignment = Alignment.Center) {
            if (open) Box(Modifier.size(56.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Close, null, tint = Champagne.Ink, modifier = Modifier.size(28.dp)) }
            else Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0xE6222120)).border(1.dp, Color(0xFF786848), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.MoreHoriz, null, tint = Champagne.Soft, modifier = Modifier.size(28.dp)) }
            // something works in the background (OCR …)
            if (busy && !open) Box(Modifier.align(Alignment.TopEnd).offset((-2).dp, 2.dp).size(15.dp).clip(CircleShape).background(Champagne.Soft)
                .border(2.dp, Color.Black, CircleShape).testTag("read_busy151"))
        }
    }
    val place = Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 12.dp).testTag("fan153")
    if (flat) Row(place, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
        if (open) items.forEachIndexed { i, f -> round(f, items.size - 1 - i) }
        dots()
    } else Column(place, verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.End) {
        if (open) items.forEachIndexed { i, f -> round(f, items.size - 1 - i) }
        dots()
    }
}

/** one row of icon + word tools on a dark bar; about five are seen, the rest by swiping */
@Composable
internal fun ToolStrip153(items: List<Item144>, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val all = if (onBack == null) items else listOf(Item144("strip_back", Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), onClick = onBack)) + items
        val seen = (maxWidth.value / 84f).toInt().coerceIn(4, 12)
        val w = maxWidth / (if (all.size > seen) seen + .3f else all.size.coerceAtLeast(4).toFloat())
        LazyRow(Modifier.fillMaxWidth()) {
            items(all, key = { it.key }) { t ->
                val tint = when { !t.enabled -> Off153; t.key == "strip_back" -> Champagne.Soft; else -> Color.White }
                Column(Modifier.width(w).heightIn(min = 68.dp).clickable(enabled = t.enabled, role = Role.Button, onClick = t.onClick).padding(vertical = 8.dp)
                    .testTag("tool153_" + t.key), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    t.icon?.let { Icon(it, null, tint = tint, modifier = Modifier.size(28.dp)) }
                    AdaptiveLabel(t.label, tint, Modifier.fillMaxWidth().padding(horizontal = 2.dp))
                }
            }
        }
    }
}

/** 1.5.4: the floating marking bar while reading; Copy, Edit and More only while text is chosen */
@Composable
internal fun BoxScope.MarkLayer154(st: WsState, actions: DocActions, onEdit: () -> Unit, onMore: () -> Unit) {
    val s = st.s
    val ts = st.textSel
    if (ts != null && st.selDragging) return
    val may = s.info?.canAnnotate == true
    val copy = stringResource(R.string.sel_copy_short); val edit = stringResource(R.string.document_edit); val more = stringResource(R.string.more)
    val extras = if (ts == null) emptyList() else listOfNotNull(
        if (s.info?.canCopy == true) MarkExtra154("copy", Icons.Outlined.ContentCopy, copy) { actions.copySelection(ts) } else null,
        if (s.info?.canModify == true) MarkExtra154("edit", Icons153.Pen, edit, onEdit) else null,
        MarkExtra154("more", Icons.Outlined.MoreHoriz, more, onMore))
    MarkBar154(st.markBar154, st.markTool154, extras, { st.marking154 = false; st.markTool154 = null; st.textSel = null }) { t ->
        when {
            !may -> st.dialog = Dlg.Restricted
            ts != null -> { st.markTool154 = t; if (t == MarkTool154.NOTE) st.dialog = Dlg.Comment(ts) else actions.markSelection(ts, t.type, null, io.github.karlagathon.signumpdf.ui.components.MarkStyles156.of(t.type)) }
            else -> st.markTool154 = if (st.markTool154 == t) null else t
        }
    }
}

/** "Tap what you want to change" */
@Composable
internal fun BoxScope.EditHint153() {
    Row(Modifier.align(Alignment.BottomCenter).padding(14.dp).widthIn(max = 560.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF101012))
        .border(1.dp, Color(0xFF786848), RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 14.dp).testTag("edit_hint153"),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.TouchApp, null, tint = Champagne.Soft, modifier = Modifier.size(26.dp))
        Text(stringResource(R.string.d153_tap_to_edit), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
    }
}

/** Pure (tested) geometry of the Size and Move steps. */
internal object Step153 {
    /** the same thing [f] times as big around its middle; never too small to catch */
    fun scale(o: Overlay, f: Float): Overlay = if (o.w * f < 8f || o.h * f < 6f) o
        else o.copy(w = o.w * f, h = o.h * f, fontSize = if (o.kind == OverlayKind.TEXT) o.fontSize * f else o.fontSize)

    fun scale(r: RectF2, f: Float, pageW: Float, pageH: Float): RectF2 {
        val cx = (r.left + r.right) / 2; val cy = (r.top + r.bottom) / 2
        val w = r.width * f; val h = r.height * f
        if (w < 8f || h < 8f || w > pageW * 1.02f || h > pageH * 1.02f) return r
        return RectF2(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
    }

    /** moved, with the middle kept on the page */
    fun move(r: RectF2, dx: Float, dy: Float, pageW: Float, pageH: Float): RectF2 {
        val cx = (r.left + r.right) / 2; val cy = (r.top + r.bottom) / 2
        val x = (cx + dx).coerceIn(0f, pageW) - cx; val y = (cy + dy).coerceIn(0f, pageH) - cy
        return RectF2(r.left + x, r.top + y, r.right + x, r.bottom + y)
    }

    fun turn(o: Overlay): Overlay = o.copy(rotation = (o.rotation + 90f) % 360f)
}

/** the tools for the tapped thing only: text, picture, shape or note — "More" opens the full Edit row */
@Composable
internal fun EditTools153(st: WsState, actions: DocActions, h: BarHooks) {
    val s = st.s
    val canModify = s.info?.canModify == true
    val ts = st.textSel; val sel = st.selectedOverlay(); val native = st.nativeSel; val annot = st.annotSel
    if (ts == null && sel == null && native == null && annot == null) { LaunchedEffect(Unit) { st.sub153 = null }; return }
    val page = s.geoms.getOrNull(sel?.page ?: native?.page ?: 0)
    fun nativeBounds(f: (RectF2, Float, Float) -> RectF2) { val n = st.nativeSel; if (n != null && page != null) st.nativeSel = n.copy(bounds = f(n.bounds, page.width, page.height)) }
    fun closeSub() { st.sub153 = null; st.nativeSel?.let { n -> if (n.bounds != (n.graphic?.bounds ?: n.img.bounds)) actions.applyNativeImage(n, delete = false) } }

    if (st.sub153 == "size" && (sel != null || native != null)) {
        fun by(f: Float) { st.selectedOverlay()?.let { st.update(Step153.scale(it, f)) } ?: nativeBounds { r, w, hh -> Step153.scale(r, f, w, hh) } }
        ToolStrip153(listOf(Item144("smaller", Icons.Outlined.Remove, stringResource(R.string.smaller)) { by(1 / 1.1f) },
            Item144("larger", Icons.Outlined.Add, stringResource(R.string.larger)) { by(1.1f) }), onBack = { closeSub() })
        return
    }
    if (st.sub153 == "move" && native != null) {
        val step = 72f / 25.4f   // 1 mm
        fun by(x: Float, y: Float) = nativeBounds { r, w, hh -> Step153.move(r, x * step, y * step, w, hh) }
        ToolStrip153(listOf(Item144("left", Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.move_left)) { by(-1f, 0f) },
            Item144("up", Icons.Outlined.ArrowUpward, stringResource(R.string.move_up)) { by(0f, -1f) },
            Item144("down", Icons.Outlined.ArrowDownward, stringResource(R.string.move_down)) { by(0f, 1f) },
            Item144("right", Icons.AutoMirrored.Outlined.ArrowForward, stringResource(R.string.move_right)) { by(1f, 0f) }), onBack = { closeSub() })
        return
    }

    val change = stringResource(R.string.d153_change); val font = stringResource(R.string.d153_font); val colour = stringResource(R.string.sel_colour)
    val move = stringResource(R.string.dp_move); val size = stringResource(R.string.d150_look_size); val turn = stringResource(R.string.scan_rotate)
    val swap = stringResource(R.string.replace_image); val remove = stringResource(R.string.remove)
    /** opens the text for typing and, once it is open, its font or colour list */
    fun write(want: String?) {
        st.want153 = want
        if (ts != null) actions.editSelection(ts) else if (sel != null) st.startEditOverlay(sel, sel.text.length)
    }
    val tools: List<Item144> = when {
        ts != null -> listOf(
            Item144("change", Icons153.Pen, change, canModify) { write(null) }, Item144("font", Icons.Outlined.TextFields, font, canModify) { write("fonts") },
            Item144("colour", Icons.Outlined.Palette, colour, canModify) { write("colour") }, Item144("move", Icons.Outlined.OpenWith, move, canModify) { actions.liftSelection(ts) },
            Item144("remove", Icons.Outlined.Delete, remove, canModify) { actions.eraseSelection(ts) })
        sel?.kind == OverlayKind.TEXT -> listOf(
            Item144("change", Icons153.Pen, change) { write(null) }, Item144("font", Icons.Outlined.TextFields, font) { write("fonts") },
            Item144("colour", Icons.Outlined.Palette, colour) { st.style145 = "colour" }, Item144("move", Icons.Outlined.OpenWith, move) { st.dock144 = if (st.dock144 == "move") null else "move" },
            Item144("remove", Icons.Outlined.Delete, remove) { st.remove(sel.id) })
        sel != null -> listOfNotNull(
            Item144("move", Icons.Outlined.OpenWith, move) { st.dock144 = if (st.dock144 == "move") null else "move" },
            Item144("size", Icons.Outlined.PhotoSizeSelectLarge, size) { st.sub153 = "size" },
            if (sel.kind != OverlayKind.REDACT) Item144("turn", Icons.AutoMirrored.Outlined.RotateRight, turn) { st.update(Step153.turn(sel)) } else null,
            when (sel.kind) {
                OverlayKind.IMAGE -> Item144("swap", Icons.Outlined.FindReplace, swap) { actions.replaceTarget = sel; actions.replaceNative = null; h.replaceImage() }
                OverlayKind.SIGNATURE, OverlayKind.REDACT -> null
                else -> Item144("colour", Icons.Outlined.Palette, colour) { st.style145 = "colour" }
            },
            Item144("remove", Icons.Outlined.Delete, remove) { st.remove(sel.id) })
        native != null -> listOfNotNull(
            Item144("move", Icons.Outlined.OpenWith, move, canModify) { st.sub153 = "move" },
            Item144("size", Icons.Outlined.PhotoSizeSelectLarge, size, canModify) { st.sub153 = "size" },
            // a vector logo has no picture to turn or replace, so these two are not offered for it
            if (native.graphic == null) Item144("turn", Icons.AutoMirrored.Outlined.RotateRight, turn, canModify) { actions.turnNativeImage(native) } else null,
            if (native.graphic == null) Item144("swap", Icons.Outlined.FindReplace, swap, canModify) { actions.replaceNative = native; actions.replaceTarget = null; h.replaceImage() } else null,
            Item144("remove", Icons.Outlined.Delete, remove, canModify) { actions.applyNativeImage(native, delete = true) })
        annot != null -> listOfNotNull(
            Item144("change", Icons153.Pen, change) { st.dialog = Dlg.NoteView(annot.first, annot.second) },
            if (annot.second.subtype in setOf("Highlight", "Underline", "StrikeOut")) Item144("colour", Icons.Outlined.Palette, colour) { st.style145 = "colour" } else null,
            Item144("remove", Icons.Outlined.Delete, remove) { actions.deleteAnnotation(annot.first, annot.second) })
        else -> emptyList()
    }
    Box(Modifier.testTag("edit_tools153")) {
        ToolStrip153(tools + Item144("more", Icons.Outlined.MoreHoriz, stringResource(R.string.more)) {
            st.bar144 = "edit"
            // the full menu of the thing opens with it, like before
            st.dock144 = if (ts != null || sel?.kind == OverlayKind.TEXT) "text" else "object"
        })
    }
}

internal class ReadHooks157(val page: Int, val close: () -> Unit, val contents: () -> Unit, val way: () -> Unit, val look: () -> Unit, val mark: () -> Unit, val edit: () -> Unit, val tools: () -> Unit, val lens: () -> Unit)

/** 1.5.7 (mockup "Položeno čitanje"): lying down the three dots of a document offer everything for reading at once */
@Composable
internal fun BoxScope.Read157(st: WsState, h: ReadHooks157) {
    val s = st.s
    val night = darkPagesNow()
    fun opt(key: String, icon: ImageVector, label: String, run: () -> Unit) = io.github.karlagathon.signumpdf.ui.read.Option154(key, icon, label) { h.close(); run() }
    fun leave(sc: io.github.karlagathon.signumpdf.ui.Screen) { s.lastPage = h.page; s.sourceUri?.let { io.github.karlagathon.signumpdf.data.Prefs.setPagePosition(it.toString(), h.page) }; io.github.karlagathon.signumpdf.ui.App.go(sc) }
    OptionsRow154(listOf(
        opt("goto", Icons.Outlined.Pageview, stringResource(R.string.d154_goto)) { st.dialog = Dlg.GoTo },
        opt("contents", Icons.AutoMirrored.Outlined.List, stringResource(R.string.d154_contents), h.contents),
        opt("notes", Icons153.Note, stringResource(R.string.d153_fan_notes)) { st.dialog = Dlg.Annotations },
        opt("search", Icons.Outlined.Search, stringResource(R.string.search)) { st.search156.start(h.page) },
        opt("way", io.github.karlagathon.signumpdf.ui.read.WayIcon157, stringResource(R.string.d157_way), h.way),
        opt("look", Icons.Outlined.FormatSize, stringResource(R.string.sr_look), h.look),
        opt("lens", Icons.Outlined.ZoomIn, stringResource(R.string.d159_lens), h.lens),
        opt("aloud", Icons.AutoMirrored.Outlined.VolumeUp, stringResource(R.string.d154_aloud)) { leave(io.github.karlagathon.signumpdf.ui.Screen.SmartRead(s.id, autoPlay = true)) },
        opt("mark", Icons.Outlined.BorderColor, stringResource(R.string.d154_mark), h.mark),
        opt("edit", Icons153.Pen, stringResource(R.string.document_edit), h.edit),
        opt("night", if (night) Icons.Outlined.LightMode else Icons.Outlined.DarkMode, stringResource(if (night) R.string.reader_original else R.string.reader_night)) { io.github.karlagathon.signumpdf.data.Prefs.putDarkPagesMode(if (night) 0 else 2) },
        opt("smart", Icons.Outlined.AutoStories, stringResource(R.string.t_smart_read)) { leave(io.github.karlagathon.signumpdf.ui.Screen.SmartRead(s.id)) },
        opt("tools", Icons153.Bars, stringResource(R.string.d153_fan_tools), h.tools))) { h.close() }
}

/** paper and size of the pages of a document (their letters are the letters of the PDF) */
@Composable
internal fun BoxScope.PageLook157(st: WsState, bar: io.github.karlagathon.signumpdf.ui.read.LookSpot157, geo: ZoomGeo, size: androidx.compose.ui.unit.IntSize, onClose: () -> Unit) {
    val p = io.github.karlagathon.signumpdf.data.Prefs
    val now = if (darkPagesNow()) "NIGHT" else if (p.sepia157) "SEPIA" else "ORIGINAL"
    LookBar157(bar, io.github.karlagathon.signumpdf.ui.read.Looks157(listOf(
        io.github.karlagathon.signumpdf.ui.read.Paper157("ORIGINAL", R.string.reader_original, Color.White, Color(0xFF151515)),
        io.github.karlagathon.signumpdf.ui.read.Paper157("SEPIA", R.string.reader_sepia, Color(0xFFF4ECD8), Color(0xFF3B2F22)),
        io.github.karlagathon.signumpdf.ui.read.Paper157("NIGHT", R.string.reader_night, Color.Black, Color(0xFFE2E2E2))), now,
        { k -> p.putDarkPagesMode(if (k == "NIGHT") 2 else 0); p.putSepia157(k == "SEPIA") },
        st.zoom, 1f..3f, .1f, "${kotlin.math.round(st.zoom * 100).toInt()} %", { z ->
            val c = androidx.compose.ui.geometry.Offset(0f, size.height / 3f)
            geo.capture(c, st.zoom)?.let { geo.applyAnchor(it, c, z) }; st.zoom = z })) { onClose() }
}
