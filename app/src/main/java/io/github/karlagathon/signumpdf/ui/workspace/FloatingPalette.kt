package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Image
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.horizontalScroll
import io.github.karlagathon.signumpdf.ui.components.goldTopLine
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.FlipToFront
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.HighlightAlt
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Pages
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.MarkupType
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlin.math.roundToInt

/**
 * 1.3.7 beta (Master 26 items 04 / 07 / 09 and the floating interface): ONE contextual edit menu that floats over the
 * document instead of a bar at the bottom. It shows only what makes sense for the current selection — text, text being
 * edited, a new text, an added object (image, signature, shape), an image of the PDF, an annotation.
 *
 * - placed next to the selection until the user moves it; the six-dot handle moves it anywhere (only the handle — the
 *   document still pans everywhere else); dropped near an edge it docks there; the position is kept per orientation;
 * - the chevron, a tap on the page while editing, or Back collapse it into a small round button at the left edge
 *   (draggable); a tap on that button restores the same submenu, selection and draft — collapsing never saves or
 *   discards anything;
 * - Back: first closes a submenu, then collapses, then the document's usual Back;
 * - never covers the keyboard; long translations wrap into more rows instead of being cut.
 */
internal enum class PaletteKind { TEXT_SELECTION, TEXT_EDIT, NEW_TEXT, INLINE_TEXT, OBJECT, PDF_IMAGE, ANNOTATION }

/** while text is being typed a tap on the page only collapses the menu (it never commits or discards) */
internal val PaletteKind.editing get() = this == PaletteKind.TEXT_EDIT || this == PaletteKind.NEW_TEXT || this == PaletteKind.INLINE_TEXT

internal fun paletteKind(st: WsState): PaletteKind? = when {
    st.formEditMode || st.fillSession || st.sfRun != null || st.fieldEdit != null -> null
    st.nativeEdit != null -> PaletteKind.TEXT_EDIT
    st.newTextDraft != null -> PaletteKind.NEW_TEXT
    st.inlineEdit != null -> PaletteKind.INLINE_TEXT
    st.textSel != null -> if (st.selDragging || st.dialog != null || st.sheet) null else PaletteKind.TEXT_SELECTION
    st.nativeSel != null -> PaletteKind.PDF_IMAGE
    st.annotSel != null -> PaletteKind.ANNOTATION
    st.pendingPlace == null && st.selectedOverlay()?.let { it.kind != OverlayKind.REDACT } == true -> PaletteKind.OBJECT
    else -> null
}

/** the thing the menu belongs to, in page points */
internal fun paletteTarget(st: WsState, kind: PaletteKind): Pair<Int, RectF2>? = when (kind) {
    PaletteKind.TEXT_EDIT -> st.nativeEdit?.let { it.page to it.rect }
    PaletteKind.NEW_TEXT -> st.newTextDraft?.let { d -> d.page to RectF2(d.x, d.y, d.x + d.style.size * 6f, d.y + d.style.size * 1.4f) }
    PaletteKind.INLINE_TEXT -> st.inlineEdit?.let { it.page to it.run.bounds }
    PaletteKind.TEXT_SELECTION -> st.textSel?.norm()?.let { ts ->
        val chars = st.scans[st.scanKey(ts.page)]?.chars.orEmpty()
        if (chars.isEmpty()) null else {
            val part = chars.subList(ts.a.coerceIn(0, chars.size - 1), ts.b.coerceIn(0, chars.size - 1) + 1)
            ts.page to RectF2(part.minOf { it.box.left }, part.minOf { it.box.top }, part.maxOf { it.box.right }, part.maxOf { it.box.bottom })
        }
    }
    PaletteKind.PDF_IMAGE -> st.nativeSel?.let { it.page to it.bounds }
    PaletteKind.ANNOTATION -> st.annotSel?.let { (p, a) -> p to a.bounds }
    PaletteKind.OBJECT -> st.selectedOverlay()?.let { o -> o.page to RectF2(o.cx - o.w / 2, o.cy - o.h / 2, o.cx + o.w / 2, o.cy + o.h / 2) }
}

/** what the menu needs from the workspace beyond [WsState] and [DocActions] */
internal class PaletteHooks(
    val speaking: Boolean,
    val speakSelection: (TextSel) -> Unit,
    val translateSelection: (TextSel) -> Unit,
    val finishNewText: () -> Unit,
    val cancelNewText: () -> Unit,
    val replaceImage: () -> Unit,
    val openSymbolPanel: (String) -> Unit,
    val closeObject: () -> Unit,
)

@Composable
internal fun BoxScope.FloatingPalette(st: WsState, actions: DocActions, hooks: PaletteHooks) {
    val kind = paletteKind(st)
    // 1.3.8: once hidden, the menu stays hidden for the next text / object until the user taps its tab
    LaunchedEffect(kind) { if (kind == null) st.paletteSub = null }
    // the free document area: this box, minus the keyboard when it is open
    var hostOrigin by remember { mutableStateOf(Offset.Zero) }
    var hostSize by remember { mutableStateOf(IntSize.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { hostOrigin = it.positionInRoot(); hostSize = it.size })
    if (kind == null || hostSize == IntSize.Zero) return
    // 1.4.4 (owner's package): no menu opens by itself — it opens from the left dock's TEXT control only
    if (st.dock144 != "text" && st.dock144 != "object") return
    val density = LocalDensity.current
    val rootHeight = LocalView.current.rootView.height
    val ime = WindowInsets.ime.getBottom(density)
    val areaW = hostSize.width.toFloat()
    val areaH = (if (ime > 0) minOf(hostSize.height.toFloat(), rootHeight - ime - hostOrigin.y) else hostSize.height.toFloat()).coerceAtLeast(1f)
    val margin = with(density) { 12.dp.toPx() }
    val landscape = hostSize.width > hostSize.height
    val c = LocalSignum.current

    // hidden by the user, or out of the way while an object is being moved / resized / turned on the page
    // out of the way while an object is being moved / resized / turned on the page (the dock stays reachable)
    if (kind == PaletteKind.OBJECT && st.live != null) return

    var size by remember(kind) { mutableStateOf(IntSize.Zero) }
    // beta.17: Cancel / Done sit in the header row next to the grab bar (no separate empty row under the actions)
    val endSlot = remember(kind) { mutableStateOf<EndSpec?>(null) }
    var dragging by remember { mutableStateOf<PalettePlacement.Pos?>(null) }
    val w = size.width.toFloat(); val h = size.height.toFloat()
    val target = paletteTarget(st, kind)?.let { (page, r) ->
        st.pagePlacement[page]?.let { (origin, scale) ->
            val ox = origin.x - hostOrigin.x; val oy = origin.y - hostOrigin.y
            PalettePlacement.Box(ox + r.left * scale, oy + r.top * scale, ox + r.right * scale, oy + r.bottom * scale)
        }
    }
    val stored = if (landscape) Prefs.paletteLandscape else Prefs.palettePortrait
    val manual = if (stored.isEmpty() || size == IntSize.Zero) null else PalettePlacement.decode(stored, w, h, areaW, areaH, margin)
    val pos = dragging ?: manual ?: PalettePlacement.auto(target, w, h, areaW, areaH, margin, with(density) { 10.dp.toPx() })
    val current = rememberUpdatedState(pos)
    val area = rememberUpdatedState(Triple(areaW, areaH, w to h))
    fun save(p: PalettePlacement.Pos) {
        val (aw, ah, wh) = area.value
        Prefs.putPalettePosition(landscape, PalettePlacement.encode(p, wh.first, wh.second, aw, ah))
    }
    val moveLabel = stringResource(R.string.palette_handle)
    val edgeLabels = listOf(R.string.palette_dock_left, R.string.palette_dock_right, R.string.palette_dock_top, R.string.palette_dock_bottom)
        .map { stringResource(it) }
    val resetLabel = stringResource(R.string.palette_reset)
    val doneLabel = stringResource(R.string.done)
    val maxW = with(density) { minOf(areaW - 2 * margin, 340.dp.toPx()).toDp() }

    val (title, parent) = paletteTitle(st, kind)
    val handle = Modifier.testTag("palette_handle")
        .semantics {
            contentDescription = moveLabel
            customActions = PalettePlacement.Edge.entries.mapIndexed { i, edge ->
                CustomAccessibilityAction(edgeLabels[i]) {
                    val (aw, ah, wh) = area.value
                    save(PalettePlacement.toEdge(edge, current.value, wh.first, wh.second, aw, ah, margin)); true
                }
            } + CustomAccessibilityAction(resetLabel) { Prefs.putPalettePosition(landscape, ""); true }
        }
        .pointerInput(landscape) { detectTapGestures(onDoubleTap = { Prefs.putPalettePosition(landscape, "") }) }
        .pointerInput(landscape) {
            detectDragGestures(
                onDragStart = { dragging = current.value },
                onDrag = { change, d ->
                    change.consume()
                    val (aw, ah, wh) = area.value
                    val p = dragging ?: current.value
                    dragging = PalettePlacement.clamp(PalettePlacement.Pos(p.x + d.x, p.y + d.y), wh.first, wh.second, aw, ah, margin)
                },
                onDragEnd = {
                    val (aw, ah, wh) = area.value
                    dragging?.let { save(PalettePlacement.dock(it, wh.first, wh.second, aw, ah, margin, margin * 2)) }
                    dragging = null
                },
                onDragCancel = { dragging = null },
            )
        }
    // Uredi v2 (15.12.2026): ‹ goes back one submenu; ✕ ends the edit and keeps what was done (no Done button)
    MkCard(
        Modifier.offset { IntOffset(pos.x.roundToInt(), pos.y.roundToInt()) }
            .onSizeChanged { size = it }
            .graphicsLayer { alpha = if (size == IntSize.Zero) 0f else 1f }
            .widthIn(max = maxW)
            .heightIn(max = with(density) { (areaH - 2 * margin).coerceAtLeast(1f).toDp() })
            .testTag("floating_palette").semantics {
                contentDescription = kind.name
                customActions = listOf(CustomAccessibilityAction(doneLabel) {
                    endSlot.value?.let { e -> if (e.done) e.onDone() else e.onCancel() } ?: hooks.closeObject(); true })
            },
    ) {
        MkHeader(title, parent, onBack = if (st.paletteSub != null) ({ st.paletteSub = null }) else null,
            onClose = null, handle = handle,
            extra = { MkHidePill("palette_hide") { st.paletteSub = null; st.dock144 = null } })
        Column(Modifier.verticalScroll(rememberScrollState())) {
          androidx.compose.runtime.CompositionLocalProvider(LocalEnd provides endSlot) {
            when (kind) {
                PaletteKind.TEXT_SELECTION -> SelectionPalette(st, actions, hooks)
                PaletteKind.TEXT_EDIT -> NativeTextPalette(st, actions)
                PaletteKind.NEW_TEXT -> NewTextPalette(st, hooks)
                PaletteKind.INLINE_TEXT -> InlinePalette(st, actions)
                PaletteKind.OBJECT -> ObjectPalette(st, actions, hooks)
                PaletteKind.PDF_IMAGE -> PdfImagePalette(st, actions, hooks)
                PaletteKind.ANNOTATION -> AnnotationPalette(st, actions)
            }
          }
        }
    }
}

/** the menu's name, and the name of the step before it when a submenu is open (breadcrumb) */
@Composable
private fun paletteTitle(st: WsState, kind: PaletteKind): Pair<String, String?> {
    val base = when (kind) {
        PaletteKind.PDF_IMAGE -> stringResource(R.string.image)
        PaletteKind.ANNOTATION -> stringResource(R.string.note)
        PaletteKind.OBJECT -> when (st.selectedOverlay()?.kind) {
            OverlayKind.IMAGE -> stringResource(R.string.image)
            OverlayKind.SIGNATURE -> stringResource(R.string.signature)
            OverlayKind.TEXT -> stringResource(R.string.text)
            OverlayKind.WHITEOUT, OverlayKind.REDACT -> stringResource(R.string.rm_title)
            else -> stringResource(R.string.shape)
        }
        else -> stringResource(R.string.text)
    }
    val sub = when (st.paletteSub) {
        null -> null
        "colour" -> stringResource(R.string.sel_colour)
        "fonts" -> stringResource(R.string.mk_font)
        "more" -> stringResource(R.string.more)
        "marker" -> stringResource(R.string.mk_marker)
        "fill" -> stringResource(R.string.vec_fill)
        "stroke" -> stringResource(R.string.vec_line)
        "opacity" -> stringResource(R.string.opacity)
        "width" -> stringResource(R.string.draw_width)
        else -> st.paletteSub
    }
    return if (sub == null) base to null else sub to base
}

/** the hidden menu: the left-edge tab showing what is chosen; a tap restores the same submenu, selection and draft */
@Composable
private fun CollapsedPalette(st: WsState, kind: PaletteKind, areaH: Float, margin: Float) {
    val density = LocalDensity.current
    val tabH = with(density) { 132.dp.toPx() }
    val o = st.selectedOverlay()
    val textStyle = st.newTextStyle
    val texty = kind.editing || (kind == PaletteKind.OBJECT && o?.kind == OverlayKind.TEXT)
    val icon = when {
        texty -> null
        kind == PaletteKind.TEXT_SELECTION -> Icons.Outlined.HighlightAlt
        kind == PaletteKind.ANNOTATION -> Icons.Outlined.ChatBubbleOutline
        kind == PaletteKind.PDF_IMAGE || o?.kind == OverlayKind.IMAGE -> Icons.Outlined.Image
        o?.kind == OverlayKind.SIGNATURE -> Icons.Outlined.Edit
        else -> Icons.Outlined.Tune
    }
    val colour = when {
        kind == PaletteKind.OBJECT && o?.kind == OverlayKind.TEXT -> o.color
        texty -> textStyle?.color
        else -> null
    }
    val size = when {
        kind == PaletteKind.OBJECT && o?.kind == OverlayKind.TEXT -> formatPt(o.fontSize)
        texty -> textStyle?.size?.let { formatPt(it) }
        else -> null
    }
    MkHiddenTab("palette_restore", glyph = if (texty) "Aa" else null, icon = icon, swatch = colour, size = size,
        top = (areaH - tabH) / 2, minY = margin, maxY = areaH - tabH - margin) {
        // while an object is being dragged the tab is only a placeholder; afterwards the menu comes back by itself
        st.paletteCollapsed = false
    }
}

private val PaletteSurface = Color(0xFF18181B)

/**
 * Uredi v2 (mockup 5/6, 15.12.2026): the text format as one row of tiles — Font, Size, Colour, Bold, Italic first,
 * swipe left for Underline, Strike-through and Marker. Only what really works for this kind of text is shown.
 */
@Composable
private fun TextFormatRow(fontLabel: String, fontId: String?, size: Float, color: Int, bold: Boolean, italic: Boolean, underline: Boolean?,
                          onFont: () -> Unit, onSize: (Float) -> Unit, onColour: () -> Unit, onBold: () -> Unit, onItalic: () -> Unit,
                          onUnderline: (() -> Unit)?, strike: Boolean? = null, onStrike: (() -> Unit)? = null,
                          highlight: Int? = null, onMarker: (() -> Unit)? = null,
                          extraFirst: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null,
                          extra: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null) {
    // 1.4.9 (owner 21.12.2026: "no second row — one row I can scroll left and right"): everything in this one row
    Actions {
        extraFirst?.invoke(this)
        MkTile(null, fontLabel.take(14), glyph = "Aa", tag = "te_font_chip", onClick = onFont)
        MkStepper(formatPt(size), stringResource(R.string.mk_size), { onSize(-1f) }, { onSize(1f) }, tag = "te_size")
        MkTile(null, stringResource(R.string.sel_colour), swatch = color, tag = "te_colour", onClick = onColour)
        MkTile(null, stringResource(R.string.bold), glyph = "B", active = bold, tag = "palette_bold", onClick = onBold)
        MkTile(Icons.Outlined.FormatItalic, stringResource(R.string.text_italic), active = italic, tag = "palette_italic", onClick = onItalic)
        if (onUnderline != null) MkTile(Icons.Outlined.FormatUnderlined, stringResource(R.string.underline), active = underline == true,
            tag = "palette_underline", onClick = onUnderline)
        if (onStrike != null) MkTile(Icons.Outlined.FormatStrikethrough, stringResource(R.string.strikeout), active = strike == true,
            tag = "palette_strike", onClick = onStrike)
        if (onMarker != null) MkTile(Icons.Outlined.HighlightAlt, stringResource(R.string.mk_marker), active = (highlight ?: 0) != 0,
            tag = "palette_marker", onClick = onMarker)
        extra?.invoke(this)
    }
}

@Composable
private fun CompactIcon(icon: ImageVector, label: String, active: Boolean = false, tag: String? = null, onClick: () -> Unit) {
    val c = LocalSignum.current
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).then(if (active) Modifier.background(c.accent.copy(alpha = .2f)) else Modifier)
        .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label; selected = active }
        .then(if (tag != null) Modifier.testTag(tag) else Modifier), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (active) c.accent else c.text, modifier = Modifier.size(21.dp))
    }
}

/** beta.23: fonts right in the palette, each shown in itself (no dropdown over the page) */
@Composable
private fun FontList(selected: String?, allowOriginal: Boolean, onPick: (String?) -> Unit) {
    val c = LocalSignum.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
        @Composable fun item(id: String?, name: String) {
            val face = remember(id) { id?.let { documentTypeface(ctx, it, false, false) } }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                // recently used fonts are remembered from the document too (not only from Settings › Fonts)
                if (id != null) Prefs.recentFonts = (listOf(id) + Prefs.recentFonts).distinct().take(8)
                onPick(id) }
                .background(if (id == selected) c.accent.copy(alpha = .14f) else Color.Transparent)
                .padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = c.text, fontFamily = face?.let { androidx.compose.ui.text.font.FontFamily(it) },
                    style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1)
                Text("Aa Čć Шш", color = c.text2, fontFamily = face?.let { androidx.compose.ui.text.font.FontFamily(it) })
                if (id == selected) Icon(Icons.Outlined.Check, null, tint = c.accent, modifier = Modifier.padding(start = 8.dp).size(18.dp))
            }
        }
        if (allowOriginal) item(null, stringResource(R.string.te_font_original))
        // favourites (★) and the recently used fonts first, then all the others
        val all = io.github.karlagathon.signumpdf.pdf.DocumentFonts.catalog
        val first = (Prefs.favouriteFonts.toList() + Prefs.recentFonts).mapNotNull { id -> all.firstOrNull { it.id == id } }.distinct()
        (first + all.filter { it !in first }).forEach { item(it.id, it.name) }
    }
}

/** an action: a v2 tile (gold icon in a dark square, name under it; red for removing) */
@Composable
private fun PaletteAction(icon: ImageVector, label: String, tag: String? = null, active: Boolean = false, enabled: Boolean = true,
                          swatch: Int? = null, onClick: () -> Unit) {
    MkTile(icon, label, active = active, danger = tag == "palette_delete", enabled = enabled, swatch = swatch, tag = tag, onClick = onClick)
}

/** a format toggle as a v2 tile */
@Composable
private fun PaletteIcon(icon: ImageVector, label: String, active: Boolean = false, tag: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    MkTile(icon, label, active = active, enabled = enabled, tag = tag, onClick = onClick)
}

@Composable
private fun ColourDot(color: Int, label: String, onClick: () -> Unit) {
    MkTile(null, label, swatch = color or (0xFF shl 24), tag = "palette_colour", onClick = onClick)
}

/** marker colours behind text: yellow, green, blue, pink, orange, and none */
@Composable
private fun MarkerChoices(selected: Int, onPick: (Int) -> Unit) {
    val marks = listOf(0x80FFEB3B, 0x8066BB6A, 0x8064B5F6, 0x80F48FB1, 0x80FFB74D).map { it.toInt() }
    Actions {
        MkTile(Icons.Outlined.Block, stringResource(R.string.mk_none), active = selected == 0, tag = "marker_none") { onPick(0) }
        marks.forEachIndexed { i, m ->
            MkTile(null, " ", swatch = m or (0xFF shl 24), active = selected == m, tag = "marker_$i") { onPick(m) }
        }
    }
}

/** Uredi v2: one row of tiles, swipe left/right for more */
@Composable
private fun Actions(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    MkRow(content = content)
}

@Composable
private fun ColourChoices(selected: Int, onPick: (Int) -> Unit) {
    MkColours(selected, onPick)
}

private class EndSpec(val done: Boolean, val onCancel: () -> Unit, val onDone: () -> Unit)
private val LocalEnd = androidx.compose.runtime.staticCompositionLocalOf<androidx.compose.runtime.MutableState<EndSpec?>> { mutableStateOf(null) }

/** Cancel / Done of an editing state: registered here, drawn in the palette's header row ([EndChips]). */
@Composable
private fun EndButtons(done: Boolean, onCancel: () -> Unit, onDone: () -> Unit) {
    val slot = LocalEnd.current
    androidx.compose.runtime.SideEffect { slot.value = EndSpec(done, onCancel, onDone) }
}

@Composable
private fun EndChips(e: EndSpec) {
    val c = LocalSignum.current
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = e.onCancel)
        .semantics { contentDescription = App.str(R.string.cancel) }.testTag("palette_cancel"), contentAlignment = Alignment.Center) {
        Icon(Icons.Outlined.Close, null, tint = c.text, modifier = Modifier.size(20.dp))
    }
    Spacer(Modifier.width(4.dp))
    Box(Modifier.size(width = 56.dp, height = 36.dp).clip(RoundedCornerShape(18.dp))
        .then(if (e.done) Modifier.background(io.github.karlagathon.signumpdf.ui.components.GoldGradient) else Modifier.background(c.separator))
        .clickable(enabled = e.done, role = Role.Button, onClick = e.onDone)
        .semantics { contentDescription = App.str(R.string.done) }.testTag("palette_done"), contentAlignment = Alignment.Center) {
        Icon(Icons.Outlined.Check, null, tint = if (e.done) Color(0xFF090909) else c.muted, modifier = Modifier.size(20.dp))
    }
    Spacer(Modifier.width(2.dp))
}

// ---------------------------------------------------------------- text selection (01, 04, 05, 06, 11 of the map)

@Composable
private fun SelectionPalette(st: WsState, actions: DocActions, hooks: PaletteHooks) {
    val s = st.s
    val ts = st.textSel ?: return
    val canEdit = s.info?.canModify == true; val canAnnotate = s.info?.canAnnotate == true
    val canCopy = s.info?.canCopy == true; val canPrint = s.info?.canPrint == true
    when (st.paletteSub) {
        "colour" -> {
            Text(stringResource(R.string.sel_colour_scope), color = LocalSignum.current.text2, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
            ColourChoices(st.markColor) { st.markColor = it; st.markColorChosen = true; st.paletteSub = null }
        }
        "more" -> Actions {
            if (canAnnotate) PaletteAction(Icons.Outlined.ChatBubbleOutline, stringResource(R.string.comment)) { st.dialog = Dlg.Comment(ts) }
            if (canAnnotate) PaletteAction(Icons.Outlined.MoreHoriz, stringResource(R.string.dashed_underline),
                swatch = st.markupColor(MarkupType.DASHED_UNDERLINE)) { actions.markSelection(ts, MarkupType.DASHED_UNDERLINE, null) }
            if (canEdit) PaletteAction(Icons.Outlined.TextFields, stringResource(R.string.text_change_case)) { actions.editSelection(ts, caseOnly = true) }
            if (canEdit) PaletteAction(Icons.Outlined.Backspace, stringResource(R.string.sel_erase_short)) { actions.eraseSelection(ts) }
            if (canPrint) PaletteAction(Icons.Outlined.Print, stringResource(R.string.print_selection)) { actions.printSelection(ts) }
            if (canCopy) PaletteAction(Icons.AutoMirrored.Outlined.VolumeUp,
                stringResource(if (hooks.speaking) R.string.sel_stop_short else R.string.sel_read_short)) { hooks.speakSelection(ts) }
            if (canCopy) PaletteAction(Icons.Outlined.Translate, stringResource(R.string.translate)) { hooks.translateSelection(ts) }
        }
        else -> Actions {
            if (canEdit) PaletteAction(Icons.Outlined.Edit, stringResource(R.string.sel_edit_short), tag = "palette_edit") { actions.editSelection(ts) }
            // 1.4.0: saved text becomes a movable / resizable / turnable box again
            if (canEdit) PaletteAction(Icons.Outlined.OpenWith, stringResource(R.string.dp_move), tag = "palette_lift") { actions.liftSelection(ts) }
            if (canCopy) PaletteAction(Icons.Outlined.ContentCopy, stringResource(R.string.sel_copy_short), tag = "palette_copy") { actions.copySelection(ts) }
            // 1.4.7: word → whole line → whole page
            PaletteAction(Icons.Outlined.SelectAll, stringResource(R.string.s147_select_all), tag = "palette_select_all") {
                val chars = st.scans[st.scanKey(ts.page)]?.chars.orEmpty()
                if (chars.isNotEmpty()) {
                    val tops = FloatArray(chars.size) { chars[it].box.top }; val bottoms = FloatArray(chars.size) { chars[it].box.bottom }
                    val (a, b) = SelectAll147.widen(ts.a, ts.b, chars.size) { SelectAll147.lineOf(tops, bottoms, it) }
                    st.textSel = TextSel(ts.page, a, b)
                }
            }
            if (canAnnotate) {
                PaletteAction(Icons.Outlined.HighlightAlt, stringResource(R.string.highlight), tag = "palette_highlight",
                    swatch = st.markupColor(MarkupType.HIGHLIGHT)) { actions.markSelection(ts, MarkupType.HIGHLIGHT, null) }
                PaletteAction(Icons.Outlined.FormatUnderlined, stringResource(R.string.underline), tag = "palette_underline",
                    swatch = st.markupColor(MarkupType.UNDERLINE)) { actions.markSelection(ts, MarkupType.UNDERLINE, null) }
                PaletteAction(Icons.Outlined.FormatStrikethrough, stringResource(R.string.strikeout), tag = "palette_strike",
                    swatch = st.markupColor(MarkupType.STRIKEOUT)) { actions.markSelection(ts, MarkupType.STRIKEOUT, null) }
                ColourDot(st.markColor, stringResource(R.string.sel_colour)) { st.paletteSub = "colour" }
            }
            PaletteAction(Icons.Outlined.MoreHoriz, stringResource(R.string.more), tag = "palette_more") { st.paletteSub = "more" }
        }
    }
}

// ---------------------------------------------------------------- text of the PDF being edited (02, 03 of the map)

@Composable
private fun NativeTextPalette(st: WsState, actions: DocActions) {
    val e = st.nativeEdit ?: return
    val c = LocalSignum.current
    val changed = e.text != e.original || e.family != null
    if (st.paletteSub == "colour") {
        ColourChoices(e.color ?: 0xFF000000.toInt()) { st.nativeEdit = e.copy(color = it); st.paletteSub = null }
        return
    }
    if (e.canStyle) {
        // redesign 1.4.4 / 1.6 (toolbar C, agreed 13.12.2026): Font ▾ · size · colour "A" · B / I — always visible.
        // The document's own font cannot be restyled, so the first style change switches to the user's last font
        // (shown in the font chip; "Original" in the list brings the document font back).
        val original = e.family == null
        val size = e.size ?: e.baseSize ?: 12f
        fun custom(): NativeTextEdit = customFont153(e)
        if (st.paletteSub == "fonts") {
            FontList(e.family, allowOriginal = true) { f ->
                st.paletteSub = null
                st.nativeEdit = if (f == null) e.copy(family = null, size = null, color = null, bold = false, italic = false) else custom().copy(family = f)
            }
            return
        }
        // beta.23 (owner: "too many taps, too much space"): everything in ONE row — font, − pt +, colour, B, I
        TextFormatRow(
            fontLabel = if (original) stringResource(R.string.te_font_original) else io.github.karlagathon.signumpdf.pdf.DocumentFonts.family(e.family!!).name,
            fontId = e.family, size = size, color = e.color ?: 0xFF000000.toInt(), bold = !original && e.bold, italic = !original && e.italic, underline = null,
            onFont = { st.paletteSub = "fonts" },
            onSize = { d -> val n = custom(); st.nativeEdit = n.copy(size = (size + d).coerceIn(4f, 200f)) },
            onColour = { st.nativeEdit = custom(); st.paletteSub = "colour" },
            onBold = { val n = custom(); st.nativeEdit = n.copy(bold = !n.bold) },
            onItalic = { val n = custom(); st.nativeEdit = n.copy(italic = !n.italic) },
            onUnderline = null, extraFirst = { SelectAllAction147() })
    } else Text(stringResource(R.string.native_style_limited), color = c.muted, style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    if (!e.canStyle) Actions { SelectAllAction147() }
    EndButtons(done = changed, onCancel = { actions.cancelNativeEdit() }, onDone = { actions.saveNativeEdit() })
}

/** the document's own font cannot be restyled: the first change of colour or style takes the user's last font */
internal fun customFont153(e: NativeTextEdit): NativeTextEdit = if (e.family != null) e else {
    val last = NewTextStyle.remembered(io.github.karlagathon.signumpdf.pdf.DocumentFonts.DEFAULT_ID)
    e.copy(family = last.familyId, bold = last.bold, italic = last.italic, color = NewTextStyle.decode(Prefs.lastTextStyle)?.color)
}

@Composable
private fun SelectAllAction147() =
    PaletteAction(Icons.Outlined.SelectAll, stringResource(R.string.s147_select_all), tag = "palette_select_all_text") { SelectAll147.request() }

// ---------------------------------------------------------------- new text

@Composable
private fun NewTextPalette(st: WsState, hooks: PaletteHooks) {
    val draft = st.newTextDraft ?: return
    val style = draft.style
    val c = LocalSignum.current
    if (st.paletteSub == "colour") {
        ColourChoices(style.color) { st.newTextDraft = draft.copy(style = style.copy(color = it)); st.paletteSub = null }
        return
    }
    if (st.paletteSub == "marker") {
        // marker colours (light, see-through); "none" takes the marker away
        MarkerChoices(style.highlight) { st.newTextDraft = draft.copy(style = style.copy(highlight = it)); st.paletteSub = null }
        return
    }
    if (st.paletteSub == "fonts") {
        FontList(style.familyId, allowOriginal = false) { f -> st.paletteSub = null; f?.let { st.newTextDraft = draft.copy(style = style.copy(familyId = it)) } }
        return
    }
    // beta.23: one compact row like editing PDF text
    TextFormatRow(
        fontLabel = io.github.karlagathon.signumpdf.pdf.DocumentFonts.family(style.familyId).name, fontId = style.familyId,
        size = style.size, color = style.color, bold = style.bold, italic = style.italic, underline = style.underline,
        onFont = { st.paletteSub = "fonts" },
        onSize = { d -> st.newTextDraft = draft.copy(style = style.copy(size = (style.size + d).coerceIn(6f, 96f))) },
        onColour = { st.paletteSub = "colour" },
        onBold = { st.newTextDraft = draft.copy(style = style.copy(bold = !style.bold)) },
        onItalic = { st.newTextDraft = draft.copy(style = style.copy(italic = !style.italic)) },
        onUnderline = { st.newTextDraft = draft.copy(style = style.copy(underline = !style.underline)) },
        strike = style.strike, onStrike = { st.newTextDraft = draft.copy(style = style.copy(strike = !style.strike)) },
        highlight = style.highlight, onMarker = { st.paletteSub = "marker" },
        extraFirst = { SelectAllAction147() },
        extra = {
            // 1.4.9: alignment while typing — every line lines up (spaces at line starts/ends removed)
            val cur = if (draft.align >= 0) draft.align else io.github.karlagathon.signumpdf.data.Prefs.textAlign145
            listOf(Triple(Icons.AutoMirrored.Outlined.FormatAlignLeft, R.string.a145_left, 0),
                Triple(Icons.Outlined.FormatAlignCenter, R.string.a145_center, 1),
                Triple(Icons.AutoMirrored.Outlined.FormatAlignRight, R.string.a145_right, 2),
                Triple(Icons.Outlined.FormatAlignJustify, R.string.a145_justify, 3)).forEach { (icon, label, a) ->
                PaletteAction(icon, stringResource(label), tag = "palette_typing_align_$a", active = cur == a) {
                    st.newTextDraft = draft.copy(align = a, text = io.github.karlagathon.signumpdf.pdf.TextLayout145.trimLines(draft.text))
                    io.github.karlagathon.signumpdf.data.Prefs.putTextAlign145(a)
                }
            }
            // 1.4.10 (owner 21.12.2026: "lists too in this row — 1 2 3, bullets"): the same list choices as for a
            // finished text box, applied to the text being typed
            val TL = io.github.karlagathon.signumpdf.pdf.TextLayout145
            val kind = TL.kindOf(draft.text)
            fun setList(k: io.github.karlagathon.signumpdf.pdf.TextLayout145.ListKind, style: String) {
                st.newTextDraft = draft.copy(text = TL.apply(TL.trimLines(draft.text), k, style))
            }
            PaletteAction(Icons.Outlined.FormatClear, stringResource(R.string.l145_none), tag = "palette_typing_list_none",
                active = kind == io.github.karlagathon.signumpdf.pdf.TextLayout145.ListKind.NONE) { setList(io.github.karlagathon.signumpdf.pdf.TextLayout145.ListKind.NONE, "") }
            PaletteAction(Icons.AutoMirrored.Outlined.FormatListBulleted, stringResource(R.string.l145_bullets), tag = "palette_typing_list_bullets",
                active = kind == io.github.karlagathon.signumpdf.pdf.TextLayout145.ListKind.BULLET) { setList(io.github.karlagathon.signumpdf.pdf.TextLayout145.ListKind.BULLET, "•") }
            listOf("1.", "1)", "a)", "A.", "I.").forEach { styleL ->
                PaletteAction(Icons.Outlined.FormatListNumbered, styleL, tag = "palette_typing_list_$styleL") {
                    setList(io.github.karlagathon.signumpdf.pdf.TextLayout145.ListKind.NUMBER, styleL) }
            }
        })
    draft.dateHint?.let { hint ->
        val (date, time, both) = hint.suggestions(java.util.Date(), androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language)
        Actions {
            listOf(date, time, both).forEach { v ->
                Text(v, color = c.text, modifier = Modifier.sizeIn(minHeight = 48.dp).clip(RoundedCornerShape(10.dp))
                    .clickable { st.newTextDraft = draft.copy(text = v) }.padding(horizontal = 10.dp, vertical = 14.dp))
            }
        }
    }
    EndButtons(done = draft.text.isNotBlank(), onCancel = hooks.cancelNewText, onDone = hooks.finishNewText)
}

// ---------------------------------------------------------------- an existing line edited in place (older path)

@Composable
private fun InlinePalette(st: WsState, actions: DocActions) {
    val e = st.inlineEdit ?: return
    if (st.paletteSub == "colour") {
        ColourChoices(e.color ?: 0xFF000000.toInt()) { st.inlineEdit = e.copy(color = it); st.paletteSub = null }
        return
    }
    Actions {
        PaletteIcon(Icons.Outlined.FormatBold, stringResource(R.string.bold), active = e.bold, tag = "palette_bold") { st.inlineEdit = e.copy(bold = !e.bold) }
        PaletteIcon(Icons.Outlined.Remove, stringResource(R.string.smaller)) { st.inlineEdit = e.copy(sizeFactor = (e.sizeFactor - 0.1f).coerceAtLeast(0.4f)) }
        PaletteIcon(Icons.Outlined.Add, stringResource(R.string.larger)) { st.inlineEdit = e.copy(sizeFactor = (e.sizeFactor + 0.1f).coerceAtMost(4f)) }
        ColourDot(e.color ?: 0xFF000000.toInt(), stringResource(R.string.sel_colour)) { st.paletteSub = "colour" }
        PaletteIcon(Icons.Outlined.Delete, stringResource(R.string.delete)) { st.inlineEdit = e.copy(text = ""); actions.applyInline() }
        SelectAllAction147()
    }
    EndButtons(done = true, onCancel = { st.inlineEdit = null }, onDone = { actions.applyInline() })
}

// ---------------------------------------------------------------- added object: image / logo, signature, stamp, shape, text box

@Composable
private fun ObjectPalette(st: WsState, actions: DocActions, hooks: PaletteHooks) {
    val s = st.s
    val sel = st.selectedOverlay() ?: return
    val shape = sel.kind in setOf(OverlayKind.RECT, OverlayKind.ELLIPSE, OverlayKind.LINE, OverlayKind.ARROW, OverlayKind.TRIANGLE, OverlayKind.INK, OverlayKind.TEXT)
    when (st.paletteSub) {
        "colour" -> { ColourChoices((sel.color and 0x00FFFFFF) or (0xFF shl 24)) { col ->
            st.update(sel.copy(color = (col and 0x00FFFFFF) or (sel.color and 0xFF000000.toInt()))); st.paletteSub = null } }
        // 1.4.5 item 36: Left · Centre · Right · Justified (big icon + word, the chosen one gold)
        "align" -> Actions {
            listOf(Triple(Icons.AutoMirrored.Outlined.FormatAlignLeft, R.string.a145_left, 0),
                Triple(Icons.Outlined.FormatAlignCenter, R.string.a145_center, 1),
                Triple(Icons.AutoMirrored.Outlined.FormatAlignRight, R.string.a145_right, 2),
                Triple(Icons.Outlined.FormatAlignJustify, R.string.a145_justify, 3)).forEach { (icon, label, a) ->
                // justified needs at least two lines with spaces; otherwise it is greyed (owner rule: every option works)
                val usable = a != 3 || sel.text.split('\n').count { it.trim().contains(' ') } >= 2
                PaletteAction(icon, stringResource(label), tag = "palette_align_$a", active = sel.align == a, enabled = usable) {
                    val t = io.github.karlagathon.signumpdf.pdf.TextLayout145.trimLines(sel.text)
                    val (tw, th) = OverlayRender.measureText(App.appCtx, t, sel.fontSize, sel.bold, sel.fontFamilyId, sel.italic)
                    st.update(sel.copy(align = a, text = t, w = maxOf(tw, if (t == sel.text) sel.w else tw), h = maxOf(th, if (t == sel.text) sel.h else th)))
                    io.github.karlagathon.signumpdf.data.Prefs.putTextAlign145(a)
                }
            }
        }
        // 1.4.5 item 35: none · bullets · numbers, number style, one level deeper / back for the last line
        "list" -> Actions {
            val kind = io.github.karlagathon.signumpdf.pdf.TextLayout145.kindOf(sel.text)
            fun set(k: io.github.karlagathon.signumpdf.pdf.TextLayout145.ListKind, style: String) {
                val t = io.github.karlagathon.signumpdf.pdf.TextLayout145.apply(sel.text, k, style)
                val (w, h) = OverlayRender.measureText(App.appCtx, t, sel.fontSize, sel.bold, sel.fontFamilyId, sel.italic)
                st.update(sel.copy(text = t, w = maxOf(w, sel.w), h = maxOf(h, sel.h)))
            }
            PaletteAction(Icons.Outlined.FormatClear, stringResource(R.string.l145_none), active = kind == io.github.karlagathon.signumpdf.pdf.TextLayout145.ListKind.NONE) {
                set(io.github.karlagathon.signumpdf.pdf.TextLayout145.ListKind.NONE, "") }
            PaletteAction(Icons.AutoMirrored.Outlined.FormatListBulleted, stringResource(R.string.l145_bullets), active = kind == io.github.karlagathon.signumpdf.pdf.TextLayout145.ListKind.BULLET) {
                set(io.github.karlagathon.signumpdf.pdf.TextLayout145.ListKind.BULLET, "•") }
            listOf("1.", "1)", "a)", "A.", "I.").forEach { style ->
                PaletteAction(Icons.Outlined.FormatListNumbered, style, tag = "palette_list_$style") {
                    set(io.github.karlagathon.signumpdf.pdf.TextLayout145.ListKind.NUMBER, style) }
            }
            PaletteAction(Icons.AutoMirrored.Outlined.FormatIndentIncrease, stringResource(R.string.l145_indent)) {
                st.update(sel.copy(text = io.github.karlagathon.signumpdf.pdf.TextLayout145.indentLast(sel.text, true, "1."))) }
            PaletteAction(Icons.AutoMirrored.Outlined.FormatIndentDecrease, stringResource(R.string.l145_outdent)) {
                st.update(sel.copy(text = io.github.karlagathon.signumpdf.pdf.TextLayout145.indentLast(sel.text, false, "1."))) }
        }
        "more" -> Actions {
            if (sel.kind != OverlayKind.REDACT) PaletteAction(Icons.Outlined.Pages, stringResource(R.string.copy_to_pages)) { st.dialog = Dlg.CopyPages(sel) }
            PaletteAction(Icons.Outlined.FlipToFront, stringResource(R.string.bring_front)) { s.setOverlays(s.current.overlays.filter { it.id != sel.id } + sel) }
            PaletteAction(Icons.Outlined.FlipToBack, stringResource(R.string.send_back)) { s.setOverlays(listOf(sel) + s.current.overlays.filter { it.id != sel.id }) }
            PaletteAction(Icons.Outlined.OpenWith, stringResource(R.string.precision), active = st.precisionOpen, tag = "precision_toggle") { st.precisionOpen = !st.precisionOpen }
            if (sel.kind == OverlayKind.IMAGE) {
                PaletteAction(Icons.Outlined.Flip, stringResource(R.string.flip_horizontal)) { actions.flipImage(sel, true) }
                PaletteAction(Icons.Outlined.SwapVert, stringResource(R.string.flip_vertical)) { actions.flipImage(sel, false) }
            }
            if (sel.kind == OverlayKind.WHITEOUT) PaletteAction(Icons.Outlined.DeleteForever, stringResource(R.string.erase_real)) { actions.eraseArea(sel) }
            if (shape && sel.kind != OverlayKind.TEXT) listOf(1f, 2f, 4f, 8f).forEach { wd ->
                PaletteAction(Icons.Outlined.Remove, "${wd.toInt()} pt", active = sel.strokeWidth == wd) { st.update(sel.copy(strokeWidth = wd)) }
            }
        }
        else -> if ((sel.kind == OverlayKind.WHITEOUT || sel.kind == OverlayKind.REDACT) && s.info?.canModify == true) {
            RemoveBlock(st, actions, hooks, sel)
            return
        } else Actions {
            // Uredi v2 (mockup 3): a text is changed right on the page — Write opens it with the format tiles
            if (sel.kind == OverlayKind.TEXT && s.info?.canModify == true) {
                PaletteAction(Icons.Outlined.Edit, stringResource(R.string.mk_write), tag = "palette_write") { st.startEditOverlay(sel, sel.text.length) }
                PaletteAction(Icons.AutoMirrored.Outlined.FormatAlignLeft, stringResource(R.string.a145_alignment), tag = "palette_align") { st.paletteSub = "align" }
                PaletteAction(Icons.AutoMirrored.Outlined.FormatListBulleted, stringResource(R.string.l145_list), tag = "palette_list") { st.paletteSub = "list" }
            }
            else if (sel.kind in SYMBOL_KINDS) PaletteAction(Icons.Outlined.Tune, stringResource(R.string.properties)) { hooks.openSymbolPanel(sel.id) }
            else if (sel.kind != OverlayKind.TEXT) PaletteAction(Icons.Outlined.Tune, stringResource(R.string.properties)) { st.dialog = Dlg.Props(sel) }
            if (sel.kind == OverlayKind.IMAGE) PaletteAction(Icons.Outlined.FindReplace, stringResource(R.string.replace_image)) {
                actions.replaceTarget = sel; actions.replaceNative = null; hooks.replaceImage() }
            PaletteAction(Icons.Outlined.FilterNone, stringResource(R.string.duplicate)) {
                val g = s.geoms.getOrNull(sel.page)
                val copy = sel.copy(id = newId(), cx = sel.cx + 12, cy = sel.cy + 12, points = sel.points.map { it + 12f })
                st.add(if (g == null) copy else PageBounds.keepInside(copy, null, g))
            }
            PaletteAction(Icons.Outlined.ContentCopy, stringResource(R.string.copy)) { OverlayClipboard.item = sel; App.toast(App.str(R.string.copied)) }
            if (shape) ColourDot((sel.color and 0x00FFFFFF) or (0xFF shl 24), stringResource(R.string.sel_colour)) { st.paletteSub = "colour" }
            PaletteAction(Icons.Outlined.Delete, stringResource(R.string.delete), tag = "palette_delete") { st.remove(sel.id) }
            PaletteAction(Icons.Outlined.MoreHoriz, stringResource(R.string.more), tag = "palette_more") { st.paletteSub = "more" }
        }
    }
    EndButtons(done = true, onCancel = hooks.closeObject, onDone = {
        if (sel.kind == OverlayKind.WHITEOUT) actions.flattenCover(sel) else hooks.closeObject()
    })
}

// ---------------------------------------------------------------- beta.26 (redesign 1.6): the Remove block

/**
 * One marked area, four clearly different ways to get rid of what is under it:
 * Cover (a box in the paper colour, the content stays underneath), Delete (text, pictures and lines inside are
 * really removed from the page), Redact (black box, permanently removed in a verified copy) and Remove box.
 */
@Composable
private fun RemoveBlock(st: WsState, actions: DocActions, hooks: PaletteHooks, sel: Overlay) {
    val c = LocalSignum.current
    var mode by remember(sel.id) { mutableStateOf(if (sel.kind == OverlayKind.REDACT) 2 else 0) }
    val modes = listOf(
        Triple(Icons.Outlined.AutoFixNormal, R.string.rm_cover, R.string.rm_cover_sub),
        Triple(Icons.Outlined.DeleteForever, R.string.rm_erase, R.string.rm_erase_sub),
        Triple(Icons.Outlined.Block, R.string.redact, R.string.rm_redact_sub),
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        modes.forEachIndexed { i, (icon, label, _) ->
            val on = mode == i
            Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                .background(if (on) c.selectedFill else c.surface2)
                .border(1.dp, if (on) c.accent else c.separator, RoundedCornerShape(12.dp))
                .clickable(role = Role.RadioButton) {
                    mode = i
                    // the mark on the page shows the choice: white for cover / delete, black for redact
                    val kind = if (i == 2) OverlayKind.REDACT else OverlayKind.WHITEOUT
                    if (sel.kind != kind) st.update(sel.copy(kind = kind, color = if (i == 2) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()))
                }
                .semantics { selected = on }.testTag("remove_mode_$i").padding(vertical = 8.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, null, tint = if (on) c.accent else c.text, modifier = Modifier.size(20.dp))
                Text(stringResource(label), color = if (on) c.accent else c.text, fontSize = 12.sp, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(c.surface2)
            .border(1.dp, c.separator, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { st.remove(sel.id) }.testTag("remove_mode_box").padding(vertical = 8.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.Delete, null, tint = Color(0xFFE5484D), modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.rm_box), color = Color(0xFFE5484D), fontSize = 12.sp, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
    Text(stringResource(modes[mode].third), color = c.text2, fontSize = 12.sp,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    EndButtons(done = true, onCancel = hooks.closeObject, onDone = {
        when (mode) {
            0 -> actions.flattenCover(st.selectedOverlay() ?: sel)
            1 -> actions.eraseArea(st.selectedOverlay() ?: sel)
            else -> { hooks.closeObject(); st.dialog = Dlg.RedactConfirm }   // all marks together, in a verified copy
        }
    })
}

// ---------------------------------------------------------------- an image that is part of the PDF

@Composable
private fun PdfImagePalette(st: WsState, actions: DocActions, hooks: PaletteHooks) {
    val s = st.s
    val n = st.nativeSel ?: return
    val editable = n.graphic == null && s.info?.canModify == true
    if (st.paletteSub == "fill" || st.paletteSub == "stroke") {
        val fill = st.paletteSub == "fill"
        Text(stringResource(if (fill) R.string.vec_fill else R.string.vec_line), color = LocalSignum.current.text2,
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
        ColourChoices(0xFF000000.toInt()) { col ->
            st.paletteSub = null
            actions.recolorGraphic(n, if (fill) col else null, if (fill) null else col)
        }
        return
    }
    if (st.paletteSub == "opacity") {
        Actions { listOf(75, 50, 25).forEach { pct -> PaletteAction(Icons.Outlined.Opacity, "$pct %") { st.paletteSub = null; actions.editNativeImage(n, opacity = pct / 100f) } } }
        return
    }
    Actions {
        if (editable) PaletteAction(Icons.Outlined.FindReplace, stringResource(R.string.replace_image)) {
            actions.replaceNative = n; actions.replaceTarget = null; hooks.replaceImage() }
        if (editable) PaletteAction(Icons.Outlined.Flip, stringResource(R.string.flip_horizontal)) { actions.editNativeImage(n, flipH = true) }
        if (editable) PaletteAction(Icons.Outlined.SwapVert, stringResource(R.string.flip_vertical)) { actions.editNativeImage(n, flipV = true) }
        if (editable) PaletteAction(Icons.Outlined.Opacity, stringResource(R.string.opacity)) { st.paletteSub = "opacity" }
        // beta.15 (1.6): background, PNG, order, copy
        if (editable) PaletteAction(Icons.Outlined.Crop, stringResource(R.string.crop), tag = "palette_img_crop") { st.dialog = Dlg.ImageCrop(n) }
        // beta.26: a vector object (logo, shape, stamp drawn with lines) gets new fill and line colours
        if (n.graphic != null && n.graphic.items.any { !it.image } && s.info?.canModify == true) {
            PaletteAction(Icons.Outlined.FormatColorFill, stringResource(R.string.vec_fill), tag = "palette_vec_fill") { st.paletteSub = "fill" }
            PaletteAction(Icons.Outlined.BorderColor, stringResource(R.string.vec_line), tag = "palette_vec_line") { st.paletteSub = "stroke" }
        }
        if (editable) PaletteAction(Icons.Outlined.AutoAwesome, stringResource(R.string.img_no_background)) { actions.removeImageBackground(n) }
        if (n.graphic == null) PaletteAction(Icons.Outlined.Image, stringResource(R.string.img_save_png)) { actions.saveImagePng(n) }
        if (editable) PaletteAction(Icons.Outlined.FlipToFront, stringResource(R.string.img_to_front)) { actions.imageToFront(n, true) }
        if (editable) PaletteAction(Icons.Outlined.FlipToBack, stringResource(R.string.img_to_back)) { actions.imageToFront(n, false) }
        if (editable) PaletteAction(Icons.Outlined.ContentCopy, stringResource(R.string.img_duplicate)) { actions.duplicateImage(n) }
        PaletteAction(Icons.Outlined.Print, stringResource(R.string.print_selection)) { actions.printSelection(n.page, n.bounds) }
        // a white box only hides it visually; Delete removes the image from the PDF
        PaletteAction(Icons.Outlined.AutoFixNormal, stringResource(R.string.cover_white)) {
            val b = n.bounds; st.nativeSel = null
            st.add(Overlay(newId(), OverlayKind.WHITEOUT, n.page, (b.left + b.right) / 2, (b.top + b.bottom) / 2, b.width + 2f, b.height + 2f,
                color = 0xFFFFFFFF.toInt(), lockAspect = false))
        }
        PaletteAction(Icons.Outlined.Delete, stringResource(R.string.delete), tag = "palette_delete") { actions.applyNativeImage(n, delete = true) }
    }
    EndButtons(done = true, onCancel = { st.nativeSel = null }, onDone = { actions.applyNativeImage(n, delete = false) })
}

// ---------------------------------------------------------------- an annotation already in the PDF

@Composable
private fun AnnotationPalette(st: WsState, actions: DocActions) {
    val s = st.s
    val (pg, an) = st.annotSel ?: return
    Text(stringResource(R.string.annot_selected, annotName(an.subtype)), color = LocalSignum.current.text2,
        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    Actions {
        if (s.info?.canAnnotate == true && an.subtype in setOf("Text", "FreeText", "Highlight", "Underline", "StrikeOut", "Squiggly", "Square", "Circle", "Ink", "Stamp"))
            PaletteAction(Icons.Outlined.Edit, stringResource(R.string.note_edit)) { st.dialog = Dlg.NoteView(pg, an) }
        if (s.info?.canAnnotate == true) PaletteAction(Icons.Outlined.Delete, stringResource(R.string.remove), tag = "palette_delete") { actions.deleteAnnotation(pg, an) }
    }
    EndButtons(done = false, onCancel = { st.annotSel = null }, onDone = {})
}

