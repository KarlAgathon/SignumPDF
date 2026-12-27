package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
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
        st.nativeSel != null && s.info?.canModify == true -> "native"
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
        // 1.7.9: never over the three icons on the left
        val padRoomX = (with(density) { screenW.toPx() - (if (padFor == "field") 0 else Dock179.BESIDE).dp.toPx() } - padSize.width - margin / 2).coerceAtLeast(0f)
        val rtl179 = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
        val mover179 = androidx.compose.runtime.remember(st.nativeSel?.img, st.nativeSel?.page) { Mover161(st, null, null, st.nativeSel) }
        // 1.5.9: the pad stands above the bar, never below it
        var floor159 by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0f) }
        Box(Modifier.align(Alignment.BottomStart).size(1.dp).onGloballyPositioned { floor159 = it.positionInWindow().y + it.size.height })
        val barTop = st.oneBar159.top159
        // 1.7.9: also above the three dots, but never out of the screen
        val dots179 = padFor != "field" && st.editing153 && !st.bar179
        val lift159 = (if (padFor == "field") 0f else if (dots179) with(density) { 64.dp.toPx() } else if (barTop < floor159 / 2) 0f else (floor159 - barTop).coerceAtLeast(0f))
            .coerceAtMost((with(density) { maxH.toPx() } - padSize.height - margin).coerceAtLeast(0f))
        val padRoomY = (with(density) { maxH.toPx() } - padSize.height - margin - lift159).coerceAtLeast(0f)
        androidx.compose.runtime.LaunchedEffect(padSize, padRoomX, padRoomY) {
            st.padOffset = androidx.compose.ui.geometry.Offset(st.padOffset.x.coerceIn(-padRoomX, 0f), st.padOffset.y.coerceIn(-padRoomY, 0f))
        }
        androidx.compose.runtime.LaunchedEffect(selO?.id, padFor, padSize, padRoomY, padRoomX) {
            if (padFor != "object" || selO == null || padSize.height == 0 || floor159 == 0f || st.live != null) return@LaunchedEffect
            val (o, k) = st.pagePlacement[selO.page] ?: return@LaunchedEffect; val grip = with(density) { 48.dp.toPx() }; val gap = with(density) { 12.dp.toPx() }
            val t = o.y + (selO.cy - selO.h / 2) * k - grip; val b = o.y + (selO.cy + selO.h / 2) * k + grip; val l = o.x + (selO.cx - selO.w / 2) * k; val r = o.x + (selO.cx + selO.w / 2) * k + grip
            val home = (st.padHome180 ?: androidx.compose.ui.geometry.Offset.Zero).let { androidx.compose.ui.geometry.Offset(it.x.coerceIn(-padRoomX, 0f), it.y.coerceIn(-padRoomY, 0f)) }
            st.padOffset = home.copy(y = Pad180.y(floor159 - lift159 - gap, padSize.height.toFloat(), home.y, padRoomY, t, b, with(density) { screenW.toPx() }.let { sw -> val right = sw - gap + home.x; if (rtl179) sw - right < r && sw - right + padSize.width > l else right - padSize.width < r && right > l }))
        }
        val dragPad: (androidx.compose.ui.geometry.Offset) -> Unit = { d ->
            val n = st.padOffset + if (rtl179) androidx.compose.ui.geometry.Offset(-d.x, d.y) else d
            st.padOffset = androidx.compose.ui.geometry.Offset(n.x.coerceIn(-padRoomX, 0f), n.y.coerceIn(-padRoomY, 0f))
            st.padHome180 = st.padOffset
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(12.dp)
        .offset { androidx.compose.ui.unit.IntOffset(st.padOffset.x.roundToInt(), (st.padOffset.y - lift159).roundToInt()) }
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
                if (padFor == "native") mover179.by(dx, dy)
                else if (padFor == "draft") st.newTextDraft?.let { d -> s.geoms.getOrNull(d.page)?.let { g ->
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
                if (padFor == "native") mover179.back()
                else if (padFor == "draft") st.newTextDraft?.let { d -> st.padDraftStart?.takeIf { it.first == d.id }?.let { o ->
                    st.newTextDraft = d.copy(x = o.second, y = o.third) } }
                else st.padStart?.let { o -> st.live = o; st.update(o) }
            },
            onCenter = { if (padFor == "native") mover179.centre() else if (padFor == "draft") st.newTextDraft?.let { d -> s.geoms.getOrNull(d.page)?.let { g ->
                val w = draftBox(d).width; st.newTextDraft = d.copy(x = ((g.width - w) / 2f).coerceAtLeast(0f)) } }
                else st.selectedOverlay()?.let { o -> s.geoms.getOrNull(o.page)?.let { g ->
                val c = PageBounds.nudge(o, (g.width / 2 - o.cx) / PageBounds.mmToPt(1f), 0f, g); st.live = c; st.update(c) } } },
            onHide = { if (padFor == "field") st.padHidden = true else { io.github.karlagathon.signumpdf.data.Prefs.padAway179 = true; st.dock144 = null } },
            onDragPad = dragPad) }
    }
    }
}


/** Pure (tested): the joystick stands where the user has it; when it would cover the chosen thing ([top]..[bottom]) it goes above or below it */
internal object Pad180 {
    fun y(floor: Float, h: Float, home: Float, room: Float, top: Float, bottom: Float, beside: Boolean): Float {
        fun free(y: Float) = floor + y <= top || floor + y - h >= bottom
        if (!beside || free(home)) return home
        val above = top - floor; if (above in -room..0f) return above
        val below = bottom + h - floor; if (below in -room..0f) return below
        // no room on either side: as far away as possible
        return if ((top + bottom) / 2 > floor - (room + h) / 2) -room else 0f
    }
}
