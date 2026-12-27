package io.github.karlagathon.signumpdf.ui.workspace

import io.github.karlagathon.signumpdf.ui.theme.champagne
import io.github.karlagathon.signumpdf.ui.theme.Champagne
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
import androidx.compose.material.icons.outlined.OpenInFull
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
import androidx.compose.foundation.systemGestureExclusion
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

private val G144 = Color(0xFFE2C98F)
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
internal fun BoxScope.LeftDock144(st: WsState, editing: Boolean, openSymbolPanel: (String) -> Unit) {
    if (!dockAvailable144(st)) return
    val sel = st.selectedOverlay()
    // 1.5.1 (owner 21.12.2026): the left tools belong to editing only, and only those tied to what is selected or
    // being made appear — one under the other, never on top of each other; reading keeps the left side empty
    val textOn = editing && (sel?.kind == OverlayKind.TEXT || st.dock144 == "text" || st.newTextDraft != null ||
        st.inlineEdit != null) && st.nativeEdit == null
    val shapesOn = editing && ((sel != null && sel.kind != OverlayKind.TEXT) || st.dock144 == "shapes" || st.dock144 == "object")
    val moveOn = editing && movable144(st)
    if (textOn || shapesOn || moveOn) Column(Modifier.align(Alignment.CenterStart).padding(start = 4.dp).testTag("dock144"),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1.4.5 item 37: a hidden object panel waits in its own category (gold dot) — Text for text, Shapes for the rest
        if (textOn) DockButton144(Icons.Outlined.TextFields, stringResource(R.string.text), "dock144_text", st.dock144 == "text", true,
            waiting = sel?.kind == OverlayKind.TEXT && st.dock144 != "text") {
            st.choice144 = null; st.ctxMenu144 = false
            st.dock144 = if (st.dock144 == "text") null else "text"
        }
        if (shapesOn) DockButton144(Icons.Outlined.Category, stringResource(R.string.mk_shapes), "dock144_shapes", st.dock144 == "shapes" || st.dock144 == "object", true,
            waiting = sel != null && sel.kind != OverlayKind.TEXT && st.dock144 != "object") {
            st.choice144 = null; st.ctxMenu144 = false
            if (sel != null && sel.kind in SYMBOL_KINDS) { st.dock144 = null; openSymbolPanel(sel.id) }
            else if (sel != null && sel.kind != OverlayKind.TEXT) st.dock144 = if (st.dock144 == "object") null else "object"
            else st.dock144 = if (st.dock144 == "shapes") null else "shapes"
        }
        if (moveOn) DockButton144(Icons.Outlined.OpenWith, stringResource(R.string.dp_move), "dock144_move", st.dock144 == "move", movable144(st)) {
            st.choice144 = null; st.ctxMenu144 = false
            st.dock144 = if (st.dock144 == "move") null else "move"
        }
    }
    when (st.dock144) {
        "text" -> if (paletteKind(st) == null) DockPanel144(stringResource(R.string.b144_text_defaults), { st.dock144 = null }, key = "text") { TextDefaults144(st) }
        "shapes" -> DockPanel144(stringResource(R.string.mk_shapes), { st.dock144 = null }, key = "shapes") { ShapesDefaults144(st) }
    }
}

@Composable
private fun DockButton144(icon: ImageVector, label: String, tag: String, on: Boolean, enabled: Boolean, waiting: Boolean = false, onClick: () -> Unit) {
    val tint = when { !enabled -> Grey144; else -> GL144 }
    Box {
    Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
        .background(if (on) Champagne.Chosen else Dark144.copy(alpha = .92f))
        .border(if (on) 2.dp else 1.dp, if (enabled) G144.copy(alpha = .7f) else Grey144.copy(alpha = .5f), RoundedCornerShape(14.dp))
        .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
        .semantics { contentDescription = label }.testTag(tag), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
    }
    if (waiting) Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(12.dp).clip(androidx.compose.foundation.shape.CircleShape)
        .background(G144).testTag("${tag}_waiting"))
    }
}

/**
 * 1.4.9 (owner 21.12.2026: "the Text and Shapes panels must move, get smaller and bigger like the joystick — and still
 * move after resizing"): the header is the handle (drag anywhere on the page), the gold corner bottom-right resizes
 * (70–140 %). The panel is always kept fully on screen; place and size are remembered per panel.
 */
@Composable
internal fun BoxScope.DockPanel144(title: String, onClose: () -> Unit, key: String = "panel", content: @Composable () -> Unit) {
    val density = LocalDensity.current
    var parent by remember { mutableStateOf(IntSize.Zero) }
    var own by remember { mutableStateOf(IntSize.Zero) }
    // 1.8.0: upright and lying each have their own place and size
    val lying180 = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
    val saved = remember(key, lying180) { Prefs.panel149(if (lying180) "${key}_flat" else key) }
    var pos by remember(key, lying180) { mutableStateOf(Offset(saved.first, saved.second)) }
    var scale by remember(key, lying180) { mutableStateOf((if (saved.first.isNaN()) .72f else saved.third).coerceIn(.6f, 1.4f)) }
    // 1.7.9: the icons beside it stay free at every place and size, upright and lying
    val startX = with(density) { Dock179.BESIDE.dp.toPx() }
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val wide179 = with(density) { 330.dp.toPx() }
    val most = if (parent.width == 0) 1.4f else ((parent.width - startX) / wide179).coerceIn(.5f, 1.4f)
    scale = scale.coerceIn(minOf(.6f, most), most)
    fun clamp(p: Offset): Offset {
        if (parent == IntSize.Zero || own == IntSize.Zero) return p
        val w = own.width * scale; val h = own.height * scale
        return Offset(p.x.coerceIn(startX, (parent.width - w).coerceAtLeast(startX)), p.y.coerceIn(0f, (parent.height - h).coerceAtLeast(0f)))
    }
    fun save() { Prefs.putPanel149(if (lying180) "${key}_flat" else key, pos.x, pos.y, scale) }
    Box(Modifier.fillMaxSize().onSizeChanged { parent = it }) {
        val start = if (pos.x.isNaN() || pos.y.isNaN())
            Offset(parent.width - own.width * scale - 12f * density.density, parent.height - own.height * scale - 76f * density.density) else pos
        val at = clamp(start)
        Box(Modifier.offset { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }
            .layout { m, c ->
                val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
                layout((p.width * scale).roundToInt(), (p.height * scale).roundToInt()) {
                    // [own] is the size before it is scaled (1.7.9: an enlarged panel was cut at the edge)
                    p.placeWithLayer(0, 0) { scaleX = scale; scaleY = scale
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) }
                }
            }
            .widthIn(max = 330.dp).onSizeChanged { own = it }
            .testTag("dock144_panel_holder")) {
            MkCard(Modifier.fillMaxWidth().heightIn(max = if (parent.height == 0) 460.dp else minOf(460.dp, with(density) { (parent.height / scale).toDp() })).testTag("dock144_panel")) {
                MkHeader(title, onClose = null, extra = { io.github.karlagathon.signumpdf.ui.components.Hide180(Modifier.testTag("dock144_close"), onClose) },
                    handle = Modifier.pointerInput(key) {
                        detectDragGestures(onDragEnd = { save() }) { ch, d ->
                            ch.consume()
                            val base = if (pos.x.isNaN() || pos.y.isNaN()) at else pos
                            pos = clamp(base + if (rtl) Offset(-d.x, d.y) else d)
                        }
                    }.testTag("dock144_panel_handle"))
                Column(Modifier.verticalScroll(rememberScrollState())) { content() }
            }
            // resize corner
            Box(Modifier.align(Alignment.BottomEnd).size(30.dp).clip(RoundedCornerShape(topStart = 12.dp, bottomEnd = 18.dp))
                .background(G144.copy(alpha = .85f)).systemGestureExclusion()
                .pointerInput(key) {
                    detectDragGestures(onDragEnd = { save() }) { ch, d ->
                        ch.consume()
                        val w = own.width.coerceAtLeast(1)
                        scale = (scale + (if (rtl) -d.x else d.x) / w).coerceIn(minOf(.6f, most), most)
                        if (!pos.x.isNaN()) pos = clamp(pos)
                    }
                }.semantics { contentDescription = App.str(R.string.d149_resize) }.testTag("dock144_panel_resize"),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.OpenInFull, null, tint = Color(0xFF141414), modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** the next text's font, size, colour and styles — kept across documents and restarts until changed */
@Composable
internal fun TextDefaults144(st: WsState) {
    var style by remember { mutableStateOf(NewTextStyle.remembered(DocumentFonts.DEFAULT_ID)) }
    fun set(s: NewTextStyle) { style = s; NewTextStyle.remember(s) }
    // 1.4.9 (owner 21.12.2026: "the text panel opens, but I can't insert text from it"): one gold button —
    // the panel closes and the next tap on the page starts a text in these settings
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).height(52.dp).clip(RoundedCornerShape(16.dp))
        .champagne().clickable(role = Role.Button) {
            if (st.s.info?.canModify == true && begin179(st)) {
                st.dock144 = null; st.selected = null; st.textChain = true; st.tool = Tool.TEXT
                st.mode = io.github.karlagathon.signumpdf.ui.WsMode.EDIT; st.newTextStyle = style
            }
        }.testTag("dock144_insert_text"), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.TextFields, null, tint = Color(0xFF141414), modifier = Modifier.size(24.dp))
            Text(stringResource(R.string.d149_insert_text), color = Color(0xFF141414), fontSize = 17.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp))
        }
    }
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
    Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(if (on) Champagne.Chosen else Color(0xFF222225)).then(if (on) Modifier.border(1.5.dp, G144, RoundedCornerShape(12.dp)) else Modifier)
        .clickable(role = Role.Button, onClickLabel = label, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = GL144, modifier = Modifier.size(24.dp))
    }
}

/** the shape library (same engine and defaults as INSERT › Shapes) with the kept colour / thickness / fill */
@Composable
internal fun ShapesDefaults144(st: WsState) {
    // 1.4.9 (owner 21.12.2026: "row 1 all shapes, row 2 colours, row 3 thickness — each scrolls left/right"):
    // three rows instead of a big grid, so the panel is about half as tall
    // 1.8.0: Cover stands first; with a shape chosen its colour and thickness are changed right here
    val chosen = st.selectedOverlay()?.takeIf { it.kind in SYMBOL_KINDS || it.kind == OverlayKind.WHITEOUT }; val cover = chosen?.kind == OverlayKind.WHITEOUT
    val items = listOf(cover180(st)) + shapeItems144(st)
    LoopRow149(items, loop = false, tag = "dock144_shapes_row") { it ->
        Column(Modifier.width(76.dp).heightIn(min = 78.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF222225))
            .clickable(role = Role.Button) { if (begin179(st)) { st.dock144 = null; it.onClick() } }.testTag("dock144_" + it.key).padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                if (it.glyph != null) it.glyph.invoke(GL144) else if (it.icon != null) Icon(it.icon, null, tint = GL144, modifier = Modifier.size(32.dp))
            }
            Text(it.label, color = Color(0xFFD6D6D8), fontSize = 12.sp, maxLines = 1, softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
    }
    Spacer(Modifier.height(6.dp))
    if (cover) {
        var paper by remember(chosen?.id) { mutableStateOf<Int?>(null) }
        androidx.compose.runtime.LaunchedEffect(chosen?.id, chosen?.cx, chosen?.cy, chosen?.w, chosen?.h) { chosen?.let { paper = paper180(st, it) } }
        MkColours(chosen!!.color, first = listOfNotNull(0xFFFFFFFF.toInt(), paper)) { c -> st.selectedOverlay()?.let { st.update(it.copy(color = c or (0xFF shl 24))) } }
        MkHint(stringResource(R.string.m180_cover_hint)); return
    }
    MkColours(chosen?.color ?: st.shapeColor) { st.shapeColor = it; Prefs.shapeColor144 = it; chosen?.let { o -> st.update(o.copy(color = (it and 0xFFFFFF) or (o.color and 0xFF000000.toInt()))) } }
    LoopRow149(listOf(1f, 2f, 3f, 4f, 6f, 9f, 12f, 16f), tag = "dock144_width_row") { w ->
        val on = kotlin.math.abs(w - st.shapeWidth) < 0.01f
        Column(Modifier.width(70.dp).clip(RoundedCornerShape(12.dp)).background(if (on) Color(0xFF3A3122) else Color(0xFF222225))
            .border(1.dp, if (on) G144 else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { st.shapeWidth = w; Prefs.shapeWidth144 = w; chosen?.let { o -> st.update(o.copy(strokeWidth = w)) } }.testTag("mk_width_$w").padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(18.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(36.dp).height((w * 0.9f).coerceIn(1f, 14f).dp).clip(RoundedCornerShape(6.dp))
                    .background(if (on) GL144 else Color(0xFFD6D6D8)))
            }
            Text(java.text.NumberFormat.getNumberInstance().format(w) + " pt", color = if (on) GL144 else Color(0xFFBDBDC2),
                fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.padding(top = 4.dp))
        }
    }
    Spacer(Modifier.height(8.dp))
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
            st.ctxMenu144 = false; Clip161.copy(st, sel)
        }
        CtxRow144(Icons.Outlined.ContentCut, stringResource(R.string.b144_cut), "ctx144_cut", enabled = canModify) {
            OverlayClipboard.item = sel; st.ctxMenu144 = false; st.remove(sel.id)
        }
        CtxRow144(Icons.Outlined.FilterNone, stringResource(R.string.duplicate), "ctx144_duplicate", enabled = canModify) {
            st.ctxMenu144 = false
            Clip161.duplicate(st, sel)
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
    // 1.7.9: at the edge of the screen a drag on the joystick must not be taken for the phone's Back gesture
    Box(Modifier.systemGestureExclusion().pointerInput(Unit) { detectDragGestures { ch, d -> ch.consume(); drag.value(d) } }.testTag("pad146_holder")) {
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
