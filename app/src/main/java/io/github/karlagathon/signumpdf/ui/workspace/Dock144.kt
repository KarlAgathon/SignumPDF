package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.FlipToFront
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.TextDecrease
import androidx.compose.material.icons.outlined.TextIncrease
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.DocumentFonts
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.ui.App
import kotlin.math.roundToInt

/*
 * SIGNUM 1.4.4 phase 05: three minimized controls along the left edge — TEXT, SHAPES, JOYSTICK (MOVE). They open
 * only when tapped (never by themselves on a selection or an insert), one expanded at a time; deselecting
 * minimizes them. With something selected TEXT opens that thing's existing menu (FloatingPalette); with nothing
 * selected it sets the defaults for the next text. SHAPES with a selected shape opens its existing properties;
 * otherwise the shape library with the remembered colour / thickness / fill. MOVE needs a movable selection.
 */

private val G144 = Color(0xFFD4AF37)
private val GL144 = Color(0xFFE2C98F)
private val Dark144 = Color(0xFF17171A)
private val Grey144 = Color(0xFF66666B)

/** something the joystick can move */
internal fun movable144(st: WsState): Boolean =
    st.newTextDraft != null || st.selectedOverlay()?.let { it.kind != OverlayKind.REDACT } == true

/** the dock is offered while the document can be changed and nothing modal (form editing / filling) runs */
internal fun dockAvailable144(st: WsState): Boolean =
    st.s.info?.canModify == true && !st.formEditMode && !st.fillSession && st.sfRun == null && st.fieldEdit == null &&
        st.mode != io.github.karlagathon.signumpdf.ui.WsMode.REDACT

@Composable
internal fun BoxScope.LeftDock144(st: WsState, openSymbolPanel: (String) -> Unit) {
    if (!dockAvailable144(st)) return
    val sel = st.selectedOverlay()
    Column(Modifier.align(Alignment.CenterStart).padding(start = 4.dp).testTag("dock144"),
        verticalArrangement = Arrangement.spacedBy(44.dp)) {   // gap ≈ one icon height
        // 1.4.5 item 37: a hidden object panel waits in its own category (gold dot) — Text for text, Shapes for the rest
        DockButton144(Icons.Outlined.TextFields, stringResource(R.string.text), "dock144_text", st.dock144 == "text", true,
            waiting = sel?.kind == OverlayKind.TEXT && st.dock144 != "text") {
            st.choice144 = null; st.ctxMenu144 = false
            st.dock144 = if (st.dock144 == "text") null else "text"
        }
        DockButton144(Icons.Outlined.Category, stringResource(R.string.mk_shapes), "dock144_shapes", st.dock144 == "shapes" || st.dock144 == "object", true,
            waiting = sel != null && sel.kind != OverlayKind.TEXT && st.dock144 != "object") {
            st.choice144 = null; st.ctxMenu144 = false
            if (sel != null && sel.kind in SYMBOL_KINDS) { st.dock144 = null; openSymbolPanel(sel.id) }
            else if (sel != null && sel.kind != OverlayKind.TEXT) st.dock144 = if (st.dock144 == "object") null else "object"
            else st.dock144 = if (st.dock144 == "shapes") null else "shapes"
        }
        DockButton144(Icons.Outlined.OpenWith, stringResource(R.string.dp_move), "dock144_move", st.dock144 == "move", movable144(st)) {
            st.choice144 = null; st.ctxMenu144 = false
            st.dock144 = if (st.dock144 == "move") null else "move"
        }
    }
    when (st.dock144) {
        "text" -> if (paletteKind(st) == null) DockPanel144(stringResource(R.string.b144_text_defaults), { st.dock144 = null }) { TextDefaults144() }
        "shapes" -> DockPanel144(stringResource(R.string.mk_shapes), { st.dock144 = null }) { ShapesDefaults144(st) }
    }
}

@Composable
private fun DockButton144(icon: ImageVector, label: String, tag: String, on: Boolean, enabled: Boolean, waiting: Boolean = false, onClick: () -> Unit) {
    val tint = when { !enabled -> Grey144; on -> Color(0xFF141414); else -> GL144 }
    Box {
    Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
        .background(if (on) G144 else Dark144.copy(alpha = .92f))
        .border(1.dp, if (enabled) G144.copy(alpha = .7f) else Grey144.copy(alpha = .5f), RoundedCornerShape(14.dp))
        .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
        .semantics { contentDescription = label }.testTag(tag), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
    }
    if (waiting) Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(12.dp).clip(androidx.compose.foundation.shape.CircleShape)
        .background(G144).testTag("${tag}_waiting"))
    }
}

@Composable
private fun BoxScope.DockPanel144(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.align(Alignment.CenterStart).padding(start = 58.dp, end = 12.dp).widthIn(max = 330.dp)) {
        MkCard(Modifier.fillMaxWidth().heightIn(max = 460.dp).testTag("dock144_panel")) {
            MkHeader(title, onClose = onClose, closeTag = "dock144_close")
            Column(Modifier.verticalScroll(rememberScrollState())) { content() }
        }
    }
}

/** the next text's font, size, colour and styles — kept across documents and restarts until changed */
@Composable
private fun TextDefaults144() {
    var style by remember { mutableStateOf(NewTextStyle.remembered(DocumentFonts.DEFAULT_ID)) }
    fun set(s: NewTextStyle) { style = s; NewTextStyle.remember(s) }
    Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) { DocumentFontSelect(style.familyId) { f -> f?.let { set(style.copy(familyId = it)) } } }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        SmallTool144(Icons.Outlined.TextDecrease, stringResource(R.string.smaller), false) { set(style.copy(size = (style.size - 1f).coerceAtLeast(6f))) }
        Text(stringResource(R.string.te_pt, formatPt(style.size)), color = Color.White, fontSize = 15.sp,
            modifier = Modifier.padding(horizontal = 10.dp).testTag("dock144_size"))
        SmallTool144(Icons.Outlined.TextIncrease, stringResource(R.string.larger), false) { set(style.copy(size = (style.size + 1f).coerceAtMost(72f))) }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SmallTool144(Icons.Outlined.FormatBold, stringResource(R.string.bold), style.bold) { set(style.copy(bold = !style.bold)) }
        SmallTool144(Icons.Outlined.FormatItalic, stringResource(R.string.text_italic), style.italic) { set(style.copy(italic = !style.italic)) }
        SmallTool144(Icons.Outlined.FormatUnderlined, stringResource(R.string.underline), style.underline) { set(style.copy(underline = !style.underline)) }
        SmallTool144(Icons.Outlined.BorderColor, stringResource(R.string.highlight), style.highlight != 0) {
            set(style.copy(highlight = if (style.highlight == 0) 0xFFFFEB3B.toInt() else 0))
        }
        SmallTool144(Icons.Outlined.FormatStrikethrough, stringResource(R.string.strikeout), style.strike) { set(style.copy(strike = !style.strike)) }
    }
    MkColours(style.color) { set(style.copy(color = it)) }
    MkHint(stringResource(R.string.b144_text_defaults_hint))
}

@Composable
private fun SmallTool144(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(if (on) G144 else Color(0xFF222225))
        .clickable(role = Role.Button, onClickLabel = label, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (on) Color(0xFF141414) else GL144, modifier = Modifier.size(24.dp))
    }
}

/** the shape library (same engine and defaults as INSERT › Shapes) with the kept colour / thickness / fill */
@Composable
private fun ShapesDefaults144(st: WsState) {
    val items = shapeItems144(st)
    Column(Modifier.padding(horizontal = 8.dp)) {
        items.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { it ->
                    Column(Modifier.weight(1f).heightIn(min = 64.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { st.dock144 = null; it.onClick() }.testTag("dock144_" + it.key).padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                            if (it.glyph != null) it.glyph.invoke(GL144) else if (it.icon != null) Icon(it.icon, null, tint = GL144, modifier = Modifier.size(26.dp))
                        }
                        Text(it.label, color = Color(0xFFD6D6D8), fontSize = 10.5.sp, maxLines = 1, softWrap = false)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    MkColours(st.shapeColor) { st.shapeColor = it; Prefs.shapeColor144 = it }
    MkWidths(listOf(1f, 2f, 4f, 6f, 9f), st.shapeWidth) { st.shapeWidth = it; Prefs.shapeWidth144 = it }
}

// ------------------------------------------------------------------------------------------- context menu (⋯)

/**
 * The selected object's own menu, opened by the ⋯ beside the rotation handle — EXACT order: Copy, Cut, Duplicate,
 * Rotate, Arrange, Print, Delete (red, separated). Arrange replaces the menu (Back returns). Placed beside the
 * object where there is room, clamped to the screen.
 */
@Composable
internal fun BoxScope.ContextMenu144(st: WsState, actions: DocActions) {
    val s = st.s
    val sel = st.selectedOverlay()
    if (!st.ctxMenu144 || sel == null) return
    val density = LocalDensity.current
    var host by remember { mutableStateOf(Offset.Zero to IntSize.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { host = it.positionInRoot() to it.size })
    var menuSize by remember { mutableStateOf(IntSize.Zero) }
    val (origin, area) = host
    if (area == IntSize.Zero) return
    val place = st.pagePlacement[sel.page]
    val margin = with(density) { 10.dp.toPx() }
    val pos = if (place == null) Offset(margin, margin) else {
        val (o, scale) = place
        val left = o.x - origin.x + (sel.cx - sel.w / 2) * scale
        val right = o.x - origin.x + (sel.cx + sel.w / 2) * scale
        val top = o.y - origin.y + (sel.cy - sel.h / 2) * scale
        val roomRight = area.width - right - margin
        val x = if (roomRight >= menuSize.width) right + margin else (left - menuSize.width - margin)
        Offset(x.coerceIn(margin, (area.width - menuSize.width - margin).coerceAtLeast(margin)),
            top.coerceIn(margin, (area.height - menuSize.height - margin).coerceAtLeast(margin)))
    }
    val canModify = s.info?.canModify == true
    val samePage = s.current.overlays.filter { it.page == sel.page }
    val index = samePage.indexOfFirst { it.id == sel.id }
    fun reorder(to: Int) {
        // move inside the full list while keeping the other pages' order untouched
        val list = s.current.overlays.toMutableList()
        val pageIds = samePage.map { it.id }.toMutableList()
        pageIds.remove(sel.id); pageIds.add(to.coerceIn(0, pageIds.size), sel.id)
        val slots = list.indices.filter { list[it].page == sel.page }
        val byId = samePage.associateBy { it.id }
        slots.forEachIndexed { i, slot -> list[slot] = byId.getValue(pageIds[i]) }
        s.setOverlays(list)
    }
    Column(Modifier.offset { IntOffset(pos.x.roundToInt(), pos.y.roundToInt()) }.widthIn(min = 210.dp, max = 260.dp)
        .onSizeChanged { menuSize = it }.clip(RoundedCornerShape(18.dp)).background(Dark144)
        .border(1.dp, G144.copy(alpha = .55f), RoundedCornerShape(18.dp)).heightIn(max = with(density) { (area.height - 2 * margin).coerceAtLeast(1f).toDp() })
        .verticalScroll(rememberScrollState()).padding(vertical = 6.dp).testTag("ctx144")) {
        if (st.ctxArrange144) {
            CtxRow144(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), "ctx144_back") { st.ctxArrange144 = false }
            HorizontalDivider(color = Color.White.copy(alpha = .08f))
            CtxRow144(Icons.Outlined.FlipToFront, stringResource(R.string.b144_front), "ctx144_front", enabled = canModify && index < samePage.lastIndex) { reorder(samePage.size) }
            CtxRow144(Icons.Outlined.ArrowUpward, stringResource(R.string.b144_forward), "ctx144_forward", enabled = canModify && index < samePage.lastIndex) { reorder(index + 1) }
            CtxRow144(Icons.Outlined.ArrowDownward, stringResource(R.string.b144_backward), "ctx144_backward", enabled = canModify && index > 0) { reorder(index - 1) }
            CtxRow144(Icons.Outlined.FlipToBack, stringResource(R.string.b144_to_back), "ctx144_to_back", enabled = canModify && index > 0) { reorder(0) }
            return@Column
        }
        CtxRow144(Icons.Outlined.ContentCopy, stringResource(R.string.copy), "ctx144_copy") {
            OverlayClipboard.item = sel; st.ctxMenu144 = false; App.toast(App.str(R.string.copied))
        }
        CtxRow144(Icons.Outlined.ContentCut, stringResource(R.string.b144_cut), "ctx144_cut", enabled = canModify) {
            OverlayClipboard.item = sel; st.ctxMenu144 = false; st.remove(sel.id)
        }
        CtxRow144(Icons.Outlined.FilterNone, stringResource(R.string.duplicate), "ctx144_duplicate", enabled = canModify) {
            st.ctxMenu144 = false
            val g = s.geoms.getOrNull(sel.page)
            val copy = sel.copy(id = newId(), cx = sel.cx + 12, cy = sel.cy + 12)
            st.add(if (g == null) copy else PageBounds.keepInside(copy, null, g))
        }
        CtxRow144(Icons.Outlined.RotateRight, stringResource(R.string.b144_rotate), "ctx144_rotate",
            enabled = canModify && sel.kind != OverlayKind.REDACT) {
            // the same rotation as the handle: a quarter turn clockwise per tap
            st.update(sel.copy(rotation = (sel.rotation + 90f) % 360f))
        }
        CtxRow144(Icons.Outlined.Layers, stringResource(R.string.b144_arrange), "ctx144_arrange", enabled = canModify && samePage.size > 1) {
            st.ctxArrange144 = true
        }
        CtxRow144(Icons.Outlined.Print, stringResource(R.string.t_print), "ctx144_print", enabled = s.info?.canPrint != false) {
            // only the selected object's area is printed — never the whole document as a silent fallback
            st.ctxMenu144 = false
            actions.printSelection(sel.page, io.github.karlagathon.signumpdf.pdf.RectF2(sel.cx - sel.w / 2, sel.cy - sel.h / 2, sel.cx + sel.w / 2, sel.cy + sel.h / 2))
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp), color = Color.White.copy(alpha = .10f))
        CtxRow144(Icons.Outlined.Delete, stringResource(R.string.delete), "ctx144_delete", enabled = canModify, danger = true) {
            st.ctxMenu144 = false; st.remove(sel.id)
        }
    }
}

@Composable
private fun CtxRow144(icon: ImageVector, label: String, tag: String, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit) {
    val iconTint = when { !enabled -> Grey144; danger -> Color(0xFFFF6B6B); else -> G144 }
    val textTint = when { !enabled -> Grey144; danger -> Color(0xFFFF6B6B); else -> Color.White }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .testTag(tag).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = textTint, fontSize = 15.sp)
    }
}

// ------------------------------------------------------------------------------------------- guides, keyboard chip

/** thin dashed gold guides on the page while an object is aligned; a small "Aligned" note — never saved / printed */
@Composable
internal fun BoxScope.Guides144(st: WsState) {
    val g = st.guides144 ?: return
    val (page, xs, ys) = g
    val place = st.pagePlacement[page] ?: return
    val geom = st.s.geoms.getOrNull(page) ?: return
    var origin by remember { mutableStateOf(Offset.Zero) }
    if (Prefs.guides144) Canvas(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        val (o, scale) = place
        val ox = o.x - origin.x; val oy = o.y - origin.y
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
        xs.forEach { x -> drawLine(G144, Offset(ox + x * scale, oy), Offset(ox + x * scale, oy + geom.height * scale), 2f, pathEffect = dash) }
        ys.forEach { y -> drawLine(G144, Offset(ox, oy + y * scale), Offset(ox + geom.width * scale, oy + y * scale), 2f, pathEffect = dash) }
    }
    if (Prefs.feedback144) Box(Modifier.align(Alignment.TopCenter).padding(top = 10.dp).clip(RoundedCornerShape(12.dp))
        .background(Dark144).border(1.dp, G144, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 5.dp).testTag("aligned144")) {
        Text(stringResource(R.string.b144_aligned), color = GL144, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** while a text is being typed: a small gold keyboard chip hides / shows the keyboard; the text stays open */
@Composable
internal fun BoxScope.KeyboardChip144(open: Boolean, onToggle: () -> Unit) {
    val label = stringResource(if (open) R.string.b144_kbd_hide else R.string.b144_kbd_show)
    Row(Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(RoundedCornerShape(20.dp)).background(Dark144)
        .border(1.dp, G144, RoundedCornerShape(20.dp)).clickable(role = Role.Button, onClickLabel = label, onClick = onToggle)
        .semantics { contentDescription = label }.testTag("kbd144").padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Keyboard, null, tint = G144, modifier = Modifier.size(22.dp))
        Icon(if (open) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowUp, null, tint = G144, modifier = Modifier.size(20.dp))
    }
}

/** the joystick drawn at the kept scale (70 % at first); dragging its bottom-right corner resizes it live */
@Composable
internal fun ScaledPad144(onDrag: (androidx.compose.ui.geometry.Offset) -> Unit = {}, content: @Composable () -> Unit) {
    var scale by remember { androidx.compose.runtime.mutableFloatStateOf(Prefs.padScale144.coerceIn(0.5f, 1.3f)) }
    val density = LocalDensity.current
    val basePx = with(density) { 190.dp.toPx() }
    // 1.4.6 item 9: drag anywhere on the pad (not on the knob or a button, which use the touch themselves); the
    // deltas here are real screen pixels at every size, so a small pad moves as freely as a big one
    val drag = androidx.compose.runtime.rememberUpdatedState(onDrag)
    Box(Modifier.pointerInput(Unit) { detectDragGestures { ch, d -> ch.consume(); drag.value(d) } }.testTag("pad146_holder")) {
        Box(Modifier.layout { m, _ ->
            val p = m.measure(androidx.compose.ui.unit.Constraints())
            layout((p.width * scale).roundToInt(), (p.height * scale).roundToInt()) {
                p.placeWithLayer(0, 0) { scaleX = scale; scaleY = scale; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) }
            }
        }) { content() }
        Box(Modifier.align(Alignment.BottomEnd).size(30.dp)
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { scale = 0.7f; Prefs.padScale144 = 0.7f }) }
            .pointerInput(Unit) {
                detectDragGestures(onDragEnd = { Prefs.padScale144 = scale }) { ch, d ->
                    ch.consume()
                    scale = (scale + (d.x + d.y) / 2f / basePx).coerceIn(0.5f, 1.3f)
                }
            }.semantics { contentDescription = "resize" }.testTag("pad144_resize"), contentAlignment = Alignment.BottomEnd) {
            Canvas(Modifier.size(18.dp).padding(2.dp)) {
                val path = androidx.compose.ui.graphics.Path().apply { moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
                drawPath(path, G144)
            }
        }
    }
}
