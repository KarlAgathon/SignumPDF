package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.foundation.layout.offset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.ContentCopy
import io.github.karlagathon.signumpdf.pdf.FieldChange
import io.github.karlagathon.signumpdf.pdf.FormWidget
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.RectF2

/** What the floating panels need from the workspace's interaction controller. */
internal class PanelHooks(
    val widgetByKey: (String?) -> FormWidget?,
    val commitField: (FormWidget, FieldChange) -> Unit,
    val runStep: (Boolean) -> Unit,
    val revealField: (FormWidget) -> Unit,
    val endFill: () -> Unit,
    val smartChoice: (SmartPick, SfChoice) -> Unit,
    val formMove: (FormWidget, RectF2) -> Unit,
)

/** Smart Fill panel, draw panel and precision pad over the document (items 07, 08, 19, 21). */
@Composable
internal fun BoxScope.WorkspaceFloatingPanels(st: WsState, maxH: Dp, h: PanelHooks) {
    val s = st.s
    // Smart Fill panel (items 08, 19): floating, inset from the edges, on the side away from the field
    val panelMaxH = maxH - 32.dp
    val runW = st.sfRun?.current?.let { k -> h.widgetByKey(k) }
    val pick = st.smartPick
    // 1.3.8: the Smart Fill card can be hidden to the left-edge tab; the fill keeps going from the tab
    if (st.fieldEdit == null && runW != null && st.sfHidden) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val hPx = with(density) { maxH.toPx() }
        val tabH = with(density) { 110.dp.toPx() }
        MkHiddenTab("sf_run_restore", icon = androidx.compose.material.icons.Icons.Outlined.AutoAwesome,
            top = hPx * 0.55f - tabH / 2, minY = with(density) { 12.dp.toPx() }, maxY = hPx - tabH - with(density) { 12.dp.toPx() }) {
            st.sfHidden = false
        }
    } else if (st.fieldEdit == null && (runW != null || pick != null)) {
        val target = runW?.bounds ?: pick?.spot?.target
        val g = s.geoms.getOrNull(runW?.page ?: pick?.page ?: 0)
        val onRight = target == null || g == null || (target.left + target.right) / 2f < g.width * 0.55f
        // 15.12.2026: the run card sits low at the bottom (the form stays visible); the field menu keeps its side
        Box(Modifier.align(if (runW != null) Alignment.BottomCenter else if (onRight) Alignment.CenterEnd else Alignment.CenterStart)
            .padding(if (runW != null) 8.dp else 16.dp)
            .widthIn(max = if (runW != null) 560.dp else 330.dp).fillMaxWidth(if (runW != null) 1f else 0.84f).heightIn(max = panelMaxH)) {
            if (runW != null) SmartFillRunPanel(runW, st.sfRun!!,
                onApply = { change -> h.commitField(runW, change); h.runStep(true) },
                onCustom = {
                    if (runW.kind == io.github.karlagathon.signumpdf.pdf.WidgetKind.TEXT) st.fieldEdit = FieldEdit(runW, runW.value, s.current.rev)
                    else if (runW.kind == io.github.karlagathon.signumpdf.pdf.WidgetKind.COMBO || runW.kind == io.github.karlagathon.signumpdf.pdf.WidgetKind.LIST) st.choicePick = runW
                },
                onSkip = { h.runStep(false) },
                onBack = { st.sfRun?.let { r -> if (r.index > 0) { st.sfRun = r.copy(index = r.index - 1); h.widgetByKey(r.order[r.index - 1])?.let { h.revealField(it) } } } },
                onDone = { st.sfHidden = false; h.endFill() },
                onHide = { st.sfHidden = true })
            else if (pick != null) SmartFillMenu(pick, { ch -> h.smartChoice(pick, ch) }, { st.smartPick = null })
        }
    }
    if (st.tool == Tool.INK && st.drawPanel) Box(Modifier.align(Alignment.BottomCenter).padding(16.dp)
        .widthIn(max = 440.dp).heightIn(max = maxH * 0.62f)) {
        DrawPanel(st, onHide = { st.drawPanel = false }, onDone = { st.drawPanel = false })
    }
    // precision D-pad for the selected object or form field; 1.4.0 item 24: opens by itself for a text box,
    // hides to its own left tab (lower than the menu's tab) and never covers the text menu
    val selO = st.selectedOverlay()
    // 1.4.3 (owner 16.12.2026): one tap on a text shows the pad at once, whatever the menu does; hidden, it waits
    // on its own left tab (✥), never merged with the menu's tab
    val autoPad = selO != null && selO.kind == OverlayKind.TEXT && st.newTextDraft == null
    // 1.4.3 (user feedback 16.12.2026): while a text is being typed the pad is there at once — no tap beside it,
    // no "More" first; it moves the text box being written
    val draftNow = st.newTextDraft
    // 1.4.4 (owner's package, phase 07): the joystick opens ONLY from the left dock's MOVE control, never by itself
    val padFor = when {
        st.formEditMode && st.formSel != null && st.precisionOpen -> "field"
        st.dock144 != "move" -> null
        draftNow != null -> "draft"
        selO != null && selO.kind != OverlayKind.REDACT -> "object"
        else -> null
    }
    if (padFor == "object" && selO != null && st.padStart?.id != selO.id) st.padStart = selO
    if (padFor == "draft" && draftNow != null && st.padDraftStart?.first != draftNow.id)
        st.padDraftStart = Triple(draftNow.id, draftNow.x, draftNow.y)
    // 1.4.5 item 15: the box of the text being typed is measured (every line, real font), not estimated from the number
    // of letters — the estimate made a long text "wider than the page" and pinned it, so it would not move freely
    fun draftBox(d: NewTextDraft): RectF2 {
        val (w, h) = runCatching { OverlayRender.measureText(io.github.karlagathon.signumpdf.ui.App.appCtx, d.text.ifEmpty { " " }, d.style.size,
            d.style.bold, d.style.familyId, d.style.italic) }.getOrDefault(d.style.size * 2f to d.style.size * 1.4f)
        return RectF2(d.x, d.y, d.x + maxOf(w, d.style.size * 2f), d.y + maxOf(h, d.style.size * 1.2f))
    }
    if (padFor != null && st.padHidden && padFor == "field") {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val hPx = with(density) { maxH.toPx() }
        val tabH = with(density) { 90.dp.toPx() }
        MkHiddenTab("move_pad_restore", glyph = "✥", top = hPx * 0.86f - tabH / 2, minY = with(density) { 12.dp.toPx() },
            maxY = hPx - tabH - with(density) { 12.dp.toPx() }) { st.padHidden = false }
    } else if (padFor != null) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val screenW = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
        // 1.4.6 items 1 / 9 (owner 21.12.2026): the room is computed from the pad's REAL measured size (small or big),
        // not from fixed 214 x 400 dp — so it reaches the top bar and every edge at any size
        var padSize by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
        val margin = with(density) { 24.dp.toPx() }
        val padRoomX = (with(density) { screenW.toPx() } - padSize.width - margin).coerceAtLeast(0f)
        val padRoomY = (with(density) { maxH.toPx() } - padSize.height - margin).coerceAtLeast(0f)
        androidx.compose.runtime.LaunchedEffect(padSize, padRoomX, padRoomY) {
            st.padOffset = androidx.compose.ui.geometry.Offset(st.padOffset.x.coerceIn(-padRoomX, 0f), st.padOffset.y.coerceIn(-padRoomY, 0f))
        }
        val dragPad: (androidx.compose.ui.geometry.Offset) -> Unit = { d ->
            val n = st.padOffset + d
            st.padOffset = androidx.compose.ui.geometry.Offset(n.x.coerceIn(-padRoomX, 0f), n.y.coerceIn(-padRoomY, 0f))
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(12.dp)
        .offset { androidx.compose.ui.unit.IntOffset(st.padOffset.x.roundToInt(), st.padOffset.y.roundToInt()) }
        .onSizeChanged { padSize = it }) {
        val cur = st.live?.takeIf { it.id == selO?.id } ?: selO
        val start = st.padStart
        val ds = st.padDraftStart
        val off = if (padFor == "object" && cur != null && start != null)
            ((cur.cx - start.cx) / PageBounds.mmToPt(1f)) to ((cur.cy - start.cy) / PageBounds.mmToPt(1f))
            else if (padFor == "draft" && draftNow != null && ds != null)
            ((draftNow.x - ds.second) / PageBounds.mmToPt(1f)) to ((draftNow.y - ds.third) / PageBounds.mmToPt(1f)) else 0f to 0f
        // 1.4.4: 70 % of the old size by default; its bottom-right corner resizes it (double tap = default, kept)
        ScaledPad144(onDrag = dragPad) { MovePad(stepMm = st.precisionMm, onStepMm = { st.precisionMm = it }, offsetMm = off, rotate = padFor == "object",
            onMove = { dx, dy ->
                if (padFor == "draft") st.newTextDraft?.let { d -> s.geoms.getOrNull(d.page)?.let { g ->
                    val r = PageBounds.nudge(draftBox(d), dx, dy, g); st.newTextDraft = d.copy(x = r.left, y = r.top) } }
                else if (padFor == "field") st.formSel?.let { w -> s.geoms.getOrNull(w.page)?.let { g -> st.formLive = PageBounds.nudge(st.formLive ?: w.bounds, dx, dy, g) } }
                else st.selectedOverlay()?.let { o -> s.geoms.getOrNull(o.page)?.let { g -> st.live = PageBounds.nudge(st.live?.takeIf { it.id == o.id } ?: o, dx, dy, g) } }
            },
            onRotate = { deg -> st.selectedOverlay()?.let { o -> s.geoms.getOrNull(o.page)?.let { g -> st.live = PageBounds.rotate(st.live?.takeIf { it.id == o.id } ?: o, deg, g) } } },
            onRelease = {
                if (padFor == "field") { val w = st.formSel; val r = st.formLive; if (w != null && r != null && r != w.bounds) h.formMove(w, r) }
                else if (padFor == "object") st.live?.let { st.update(it) }
            },
            onUndo = {
                if (padFor == "draft") st.newTextDraft?.let { d -> st.padDraftStart?.takeIf { it.first == d.id }?.let { o ->
                    st.newTextDraft = d.copy(x = o.second, y = o.third) } }
                else st.padStart?.let { o -> st.live = o; st.update(o) }
            },
            onCenter = { if (padFor == "draft") st.newTextDraft?.let { d -> s.geoms.getOrNull(d.page)?.let { g ->
                val w = draftBox(d).width; st.newTextDraft = d.copy(x = ((g.width - w) / 2f).coerceAtLeast(0f)) } }
                else st.selectedOverlay()?.let { o -> s.geoms.getOrNull(o.page)?.let { g ->
                val c = PageBounds.nudge(o, (g.width / 2 - o.cx) / PageBounds.mmToPt(1f), 0f, g); st.live = c; st.update(c) } } },
            onHide = { if (padFor == "field") st.padHidden = true else st.dock144 = null },
            onDragPad = dragPad) }
    }
    }
}

/** 1.4.0: long press on the page — the things a plain tap deliberately never does. */
@androidx.compose.runtime.Composable
internal fun PressMenuSheet(d: Dlg.PressMenu, onDismiss: () -> Unit, onImage: () -> Unit, onText: () -> Unit, onCopy: (() -> Unit)?,
                            onPaste: (() -> Unit)? = null, onPasteText: (() -> Unit)? = null) {
    io.github.karlagathon.signumpdf.ui.components.SignumDialog(androidx.compose.ui.res.stringResource(io.github.karlagathon.signumpdf.R.string.press_title), onDismiss,
        dismissLabel = androidx.compose.ui.res.stringResource(io.github.karlagathon.signumpdf.R.string.cancel)) {
        val V = io.github.karlagathon.signumpdf.ui.components.V2
        io.github.karlagathon.signumpdf.ui.components.V2Card(androidx.compose.material.icons.Icons.Outlined.Image,
            androidx.compose.ui.res.stringResource(io.github.karlagathon.signumpdf.R.string.press_select_image),
            androidx.compose.ui.res.stringResource(io.github.karlagathon.signumpdf.R.string.press_select_image_sub), V.Blue, false,
            androidx.compose.ui.Modifier.padding(bottom = 8.dp).testTag("press_image"), radio = false, onClick = onImage)
        io.github.karlagathon.signumpdf.ui.components.V2Card(androidx.compose.material.icons.Icons.Outlined.TextFields,
            androidx.compose.ui.res.stringResource(io.github.karlagathon.signumpdf.R.string.press_mark_text),
            androidx.compose.ui.res.stringResource(io.github.karlagathon.signumpdf.R.string.press_mark_text_sub), V.Green, false,
            androidx.compose.ui.Modifier.padding(bottom = 8.dp).testTag("press_text"), radio = false, onClick = onText)
        // 1.4.4 Smart Clipboard: a long press on the page offers Paste (the copied object, at the pressed spot) and
        // Paste as text (only the words, in the remembered text style)
        if (onPaste != null) io.github.karlagathon.signumpdf.ui.components.V2Card(androidx.compose.material.icons.Icons.Outlined.ContentPaste,
            androidx.compose.ui.res.stringResource(io.github.karlagathon.signumpdf.R.string.paste), null,
            V.Gold, false, androidx.compose.ui.Modifier.padding(bottom = 8.dp).testTag("press_paste"), radio = false, onClick = onPaste)
        if (onPasteText != null) io.github.karlagathon.signumpdf.ui.components.V2Card(androidx.compose.material.icons.Icons.Outlined.TextFields,
            androidx.compose.ui.res.stringResource(io.github.karlagathon.signumpdf.R.string.b144_paste_text), null,
            V.Gold, false, androidx.compose.ui.Modifier.padding(bottom = 8.dp).testTag("press_paste_text"), radio = false, onClick = onPasteText)
        if (onCopy != null) io.github.karlagathon.signumpdf.ui.components.V2Card(androidx.compose.material.icons.Icons.Outlined.ContentCopy,
            androidx.compose.ui.res.stringResource(io.github.karlagathon.signumpdf.R.string.press_copy_line), d.line?.take(60),
            V.Gold, false, androidx.compose.ui.Modifier.testTag("press_copy"), radio = false, onClick = onCopy)
    }
}
