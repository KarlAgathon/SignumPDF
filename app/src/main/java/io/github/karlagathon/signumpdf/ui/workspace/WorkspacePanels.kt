package io.github.karlagathon.signumpdf.ui.workspace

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
    // precision D-pad (item 21) for the selected object or form field
    val selO = st.selectedOverlay()
    val padFor = when {
        !st.precisionOpen -> null
        st.formEditMode && st.formSel != null -> "field"
        selO != null && selO.kind != OverlayKind.REDACT && st.newTextDraft == null -> "object"
        else -> null
    }
    if (padFor != null) Box(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
        PrecisionPad(stepMm = st.precisionMm, onStepMm = { st.precisionMm = it }, rotate = padFor == "object",
            onMove = { dx, dy ->
                if (padFor == "field") st.formSel?.let { w -> s.geoms.getOrNull(w.page)?.let { g -> st.formLive = PageBounds.nudge(st.formLive ?: w.bounds, dx, dy, g) } }
                else st.selectedOverlay()?.let { o -> s.geoms.getOrNull(o.page)?.let { g -> st.live = PageBounds.nudge(o, dx, dy, g) } }
            },
            onRotate = { deg -> st.selectedOverlay()?.let { o -> s.geoms.getOrNull(o.page)?.let { g -> st.live = PageBounds.rotate(o, deg, g) } } },
            onRelease = {
                if (padFor == "field") { val w = st.formSel; val r = st.formLive; if (w != null && r != null && r != w.bounds) h.formMove(w, r) }
                else st.live?.let { st.update(it) }
            },
            onClose = { st.precisionOpen = false })
    }
}

/** 1.4.0: long press on the page — the things a plain tap deliberately never does. */
@androidx.compose.runtime.Composable
internal fun PressMenuSheet(d: Dlg.PressMenu, onDismiss: () -> Unit, onImage: () -> Unit, onText: () -> Unit, onCopy: (() -> Unit)?) {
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
        if (onCopy != null) io.github.karlagathon.signumpdf.ui.components.V2Card(androidx.compose.material.icons.Icons.Outlined.ContentCopy,
            androidx.compose.ui.res.stringResource(io.github.karlagathon.signumpdf.R.string.press_copy_line), d.line?.take(60),
            V.Gold, false, androidx.compose.ui.Modifier.testTag("press_copy"), radio = false, onClick = onCopy)
    }
}
