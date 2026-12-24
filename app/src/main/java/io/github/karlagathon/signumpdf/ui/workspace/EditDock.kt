package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.material.icons.outlined.Close
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.HighlightAlt
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LineWeight
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Pages
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.DocumentFonts
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageGeom
import io.github.karlagathon.signumpdf.pdf.PrintLayout
import io.github.karlagathon.signumpdf.sign.SignatureVault
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Uredi v2 (mockups 1, 7–13, owner 15.12.2026): Edit's tools in one floating card at the bottom instead of the
 * rail on the left. Each choice opens its own menu in place of the tools (Draw → Shapes → Colour …); the gold ‹
 * with the breadcrumb goes back one step, ✕ leaves editing. Insert holds Signature, Stamp, Watermark, Image, Date.
 */
internal fun dockVisible(st: WsState, showEditingTools: Boolean): Boolean =
    showEditingTools && st.mode in setOf(WsMode.EDIT, WsMode.ANNOTATE, WsMode.SIGN) && paletteKind(st) == null &&
        !st.formEditMode && !st.fillSession && st.sfRun == null && !st.smartTap && st.fieldEdit == null &&
        st.pendingField == null && st.dialog == null

private val SHAPE_TOOLS = setOf(Tool.RECT, Tool.ELLIPSE, Tool.LINE, Tool.ARROW, Tool.TRIANGLE)

/** watermark being set up in the Insert › Watermark menu (shown live on the page) */
internal class WmDraft {
    var text by mutableStateOf("")
    var color by mutableStateOf(0xFFDC2626.toInt())
    var opacity by mutableStateOf(0.25f)
    var tiled by mutableStateOf(false)
    var pick by mutableStateOf(PrintLayout.Pick.ALL)
    var image by mutableStateOf<java.io.File?>(null)
}

@Composable
internal fun BoxScope.EditDock(st: WsState, actions: DocActions, listState: LazyListState, h: BarHooks, wm: WmDraft) {
    val s = st.s
    val path = st.dockPath
    val at = path.lastOrNull()
    val editable = s.info?.canModify == true
    fun go(step: String) { st.dockPath = path + step }
    fun back() {
        val leaving = path.lastOrNull()
        st.dockPath = path.dropLast(1)
        // leaving Draw or Shapes ends that tool; the other menus keep nothing running
        if (leaving == "draw" || (leaving == "shapes" && path.size == 1)) st.tool = Tool.SELECT
        if (leaving == "shapes" && st.tool in SHAPE_TOOLS) st.tool = if (path.firstOrNull() == "draw") Tool.INK else Tool.SELECT
        if (leaving == "wm") wm.text = ""
    }
    fun closeAll() {
        st.dockPath = emptyList(); st.tool = Tool.SELECT; st.textChain = false; st.newTextStyle = null
        st.pendingPlace = null; wm.text = ""
        st.dockHidden = false
        h.setShowEditingTools(false)
    }
    fun page() = listState.firstVisibleItemIndex.coerceIn(0, (s.geoms.size - 1).coerceAtLeast(0))
    fun placeShape(kind: OverlayKind, w: Float, hgt: Float, filled: Boolean = false, rounded: Boolean = false) {
        st.pendingPlace = Overlay(newId(), kind, 0, 0f, 0f, w, hgt, color = st.shapeColor, strokeWidth = st.shapeWidth,
            lockAspect = true, filled = filled, rounded = rounded)
        App.toast(App.str(R.string.tap_to_place))
    }
    fun placeMark(points: List<Float>) {
        st.pendingPlace = Overlay(newId(), OverlayKind.INK, 0, 0f, 0f, 16f, 16f, color = st.shapeColor,
            strokeWidth = 2f, points = points, lockAspect = true)
        App.toast(App.str(R.string.tap_to_place))
    }
    val titles = mapOf(
        "draw" to stringResource(R.string.draw), "shapes" to stringResource(R.string.mk_shapes),
        "colour" to stringResource(R.string.sel_colour), "width" to stringResource(R.string.draw_width),
        "insert" to stringResource(R.string.insert), "sig" to stringResource(R.string.signature),
        "stamp" to stringResource(R.string.mk_stamp), "wm" to stringResource(R.string.watermark),
        "opacity" to stringResource(R.string.opacity), "pages" to stringResource(R.string.mk_pages),
    )
    val root = stringResource(R.string.document_edit)
    val title = at?.let { titles[it] ?: it } ?: root
    val parent = if (at == null) null else path.getOrNull(path.size - 2)?.let { titles[it] ?: it } ?: root

    // 1.4.0 smart tap: while a tool is on, a gold chip says so — the next tap does that tool and never selects anything
    val toolLabel = when {
        st.textChain -> stringResource(R.string.tool_chip_text)
        st.tool == Tool.INK -> stringResource(R.string.tool_chip_draw)
        st.tool in SHAPE_TOOLS -> stringResource(R.string.tool_chip_shape)
        st.tool == Tool.ERASER -> stringResource(R.string.tool_chip_eraser)
        st.tool == Tool.NOTE || st.pendingPlace != null -> stringResource(R.string.tool_chip_place)
        else -> null
    }
    if (toolLabel != null) ActiveToolChip(toolLabel, Modifier.align(Alignment.TopCenter)) {
        st.textChain = false; st.newTextStyle = null; st.pendingPlace = null; st.tool = Tool.SELECT
    }
    // 1.3.8: "Sakrij" tucks the tool card into a tab at the left edge; the chosen tool keeps working (draw, shapes …)
    if (st.dockHidden) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val hPx = with(density) { maxHeight.toPx() }
            val tabH = with(density) { 110.dp.toPx() }
            val icon = when (path.firstOrNull()) {
                "draw" -> Icons.Outlined.Edit
                "shapes" -> Icons.Outlined.Category
                "insert" -> Icons.Outlined.AddBox
                else -> Icons.Outlined.Tune
            }
            MkHiddenTab("dock_restore", icon = icon, swatch = if (path.firstOrNull() in setOf("draw", "shapes")) st.shapeColor else null,
                top = hPx * 0.55f - tabH / 2, minY = with(density) { 12.dp.toPx() }, maxY = hPx - tabH - with(density) { 12.dp.toPx() }) {
                st.dockHidden = false
            }
        }
        return
    }
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)
        .padding(horizontal = 8.dp, vertical = 10.dp), contentAlignment = Alignment.BottomCenter) {
        MkCard(Modifier.widthIn(max = 560.dp).fillMaxWidth().testTag("edit_dock")) {
            MkHeader(title, parent, onBack = if (at != null) ({ back() }) else null, onClose = { closeAll() },
                extra = { MkHidePill("dock_hide") { st.dockHidden = true } })
            when (at) {
                null -> RootTiles(st, actions, listState, h, editable, ::go, ::page)
                "draw" -> {
                    LaunchedEffect(Unit) { if (st.tool != Tool.INK && st.tool != Tool.ERASER) st.tool = Tool.INK; st.drawPanel = false }
                    MkRow {
                        listOf(PenStyle.PEN to (Icons.Outlined.Edit to R.string.pen_pen), PenStyle.BRUSH to (Icons.Outlined.Brush to R.string.pen_brush),
                            PenStyle.MARKER to (Icons.Outlined.HighlightAlt to R.string.pen_marker)).forEach { (p, ic) ->
                            MkTile(ic.first, stringResource(ic.second), active = st.tool == Tool.INK && st.penStyle == p, tag = "dock_pen_${p.name.lowercase()}") {
                                st.penStyle = p
                                if (p == PenStyle.MARKER && st.inkWidth < 6f) st.inkWidth = 10f
                                if (p == PenStyle.PEN && st.inkWidth > 6f) st.inkWidth = 1.6f
                                st.tool = Tool.INK; st.rememberPen()
                            }
                        }
                        MkTile(Icons.Outlined.Category, stringResource(R.string.mk_shapes), tag = "dock_shapes") { go("shapes") }
                        MkTile(Icons.Outlined.AutoFixNormal, stringResource(R.string.eraser), active = st.tool == Tool.ERASER, tag = "dock_eraser") {
                            st.tool = if (st.tool == Tool.ERASER) Tool.INK else Tool.ERASER
                        }
                        MkTile(null, stringResource(R.string.sel_colour), swatch = st.inkColor, tag = "dock_colour") { go("colour") }
                        MkTile(Icons.Outlined.LineWeight, stringResource(R.string.draw_width), tag = "dock_width") { go("width") }
                    }
                }
                "shapes" -> {
                    MkRow {
                        ShapeChoice.entries.forEach { ch ->
                            val active = when (ch) {
                                ShapeChoice.RECTANGLE -> st.tool == Tool.RECT; ShapeChoice.ELLIPSE -> st.tool == Tool.ELLIPSE
                                ShapeChoice.TRIANGLE -> st.tool == Tool.TRIANGLE; ShapeChoice.LINE -> st.tool == Tool.LINE
                                ShapeChoice.ARROW -> st.tool == Tool.ARROW; else -> false
                            }
                            ShapeTile(ch, active) {
                                when (ch) {
                                    ShapeChoice.TICK -> placeMark(listOf(0f, 9f, 6f, 16f, 16f, 0f))
                                    ShapeChoice.CROSS -> placeMark(listOf(0f, 0f, 16f, 16f, 8f, 8f, 16f, 0f, 0f, 16f))
                                    ShapeChoice.DOT_SMALL -> placeShape(OverlayKind.ELLIPSE, 6f, 6f, filled = true)
                                    ShapeChoice.DOT_MEDIUM -> placeShape(OverlayKind.ELLIPSE, 10f, 10f, filled = true)
                                    ShapeChoice.DOT_LARGE -> placeShape(OverlayKind.ELLIPSE, 16f, 16f, filled = true)
                                    ShapeChoice.RECTANGLE -> st.tool = Tool.RECT
                                    ShapeChoice.ROUNDED -> placeShape(OverlayKind.RECT, 140f, 80f, rounded = true)
                                    ShapeChoice.ELLIPSE -> st.tool = Tool.ELLIPSE
                                    ShapeChoice.CIRCLE -> placeShape(OverlayKind.ELLIPSE, 80f, 80f)
                                    ShapeChoice.TRIANGLE -> st.tool = Tool.TRIANGLE
                                    ShapeChoice.LINE -> st.tool = Tool.LINE
                                    ShapeChoice.ARROW -> st.tool = Tool.ARROW
                                }
                            }
                        }
                        MkTile(null, stringResource(R.string.sel_colour), swatch = st.shapeColor, tag = "dock_shape_colour") { go("colour") }
                        MkTile(Icons.Outlined.LineWeight, stringResource(R.string.draw_width), tag = "dock_shape_width") { go("width") }
                    }
                    if (st.tool in SHAPE_TOOLS) MkHint(stringResource(R.string.mk_drag_shape))
                }
                "colour" -> {
                    val shapes = path.getOrNull(path.size - 2) == "shapes"
                    val wmColour = path.getOrNull(path.size - 2) == "wm"
                    MkColours(when { wmColour -> wm.color; shapes -> st.shapeColor; else -> st.inkColor }) { col ->
                        when { wmColour -> wm.color = col; shapes -> st.shapeColor = col; else -> { st.inkColor = col; st.rememberPen() } }
                        back()
                    }
                }
                "width" -> {
                    val shapes = path.getOrNull(path.size - 2) == "shapes"
                    MkWidths(listOf(1f, 2f, 4f, 6f, 9f), if (shapes) st.shapeWidth else st.inkWidth) { w ->
                        if (shapes) st.shapeWidth = w else { st.inkWidth = w; st.rememberPen() }
                    }
                    if (!shapes) GoldSlider(stringResource(R.string.opacity), st.inkOpacity, 0.1f..1f, { st.inkOpacity = it }) { st.rememberPen() }
                }
                "insert" -> MkRow {
                    MkTile(Icons.Outlined.Draw, stringResource(R.string.signature), enabled = editable, tag = "dock_ins_sig") { go("sig") }
                    MkTile(Icons.Outlined.Verified, stringResource(R.string.mk_stamp), enabled = editable, tag = "dock_ins_stamp") { go("stamp") }
                    MkTile(Icons.Outlined.WaterDrop, stringResource(R.string.watermark), enabled = editable, tag = "dock_ins_wm") { go("wm") }
                    MkTile(Icons.Outlined.Image, stringResource(R.string.image), enabled = editable, tag = "dock_ins_image") { h.pickImage() }
                    MkTile(Icons.Outlined.Event, stringResource(R.string.date), enabled = editable, tag = "dock_ins_date") { st.dialog = Dlg.DateTime }
                    MkTile(Icons.AutoMirrored.Outlined.StickyNote2, stringResource(R.string.note), active = st.tool == Tool.NOTE, tag = "dock_ins_note") {
                        st.tool = Tool.NOTE; App.toast(App.str(R.string.tap_to_place))
                    }
                }
                "sig" -> SignatureChoice(st)
                "stamp" -> StampChoice(st, actions)
                "wm" -> WatermarkMenu(st, wm, ::go) {
                    applyWatermark(st, actions, wm, page())
                    wm.text = ""; wm.image = null; st.dockPath = emptyList()
                }
                "opacity" -> GoldSlider(stringResource(R.string.opacity), wm.opacity, 0.05f..0.8f, { wm.opacity = it }) {}
                "pages" -> {
                    val count = s.geoms.size
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PrintLayout.Pick.ALL to stringResource(R.string.print_all_n, count),
                            PrintLayout.Pick.CURRENT to stringResource(R.string.print_this_page, page() + 1),
                            PrintLayout.Pick.ODD to stringResource(R.string.print_odd),
                            PrintLayout.Pick.EVEN to stringResource(R.string.print_even)).forEach { (p, l) ->
                            io.github.karlagathon.signumpdf.ui.scan.SaveChip(l, wm.pick == p, tag = "dock_wm_pick_${p.name.lowercase()}") { wm.pick = p; back() }
                        }
                    }
                }
            }
            if (at == null && st.newTextStyle != null) MkHint(stringResource(R.string.mk_text_hint))
            if (st.pendingPlace != null || st.tool == Tool.NOTE) MkHint(stringResource(R.string.tap_to_place))
        }
    }
}

@Composable
private fun RootTiles(st: WsState, actions: DocActions, listState: LazyListState, h: BarHooks, editable: Boolean,
                      go: (String) -> Unit, page: () -> Int) {
    val s = st.s
    var open by remember { mutableStateOf(false) }
        val textOn = st.newTextStyle != null || st.textChain
    val textTile: @Composable () -> Unit = {
        MkTile(Icons.Outlined.TextFields, stringResource(R.string.text), active = textOn, enabled = editable, tag = "dock_text") {
            // 1.4.0 (owner, VIKING CARE form): choosing Text again must never switch it off — a tap would then pick
            // the scanned page as an image. Text stays on until ✕ on the "Text · tap where you write" chip.
            if (textOn) { st.selected = null; st.tool = Tool.TEXT; st.newTextStyle = st.newTextStyle ?: NewTextStyle.remembered(DocumentFonts.DEFAULT_ID) }
            else if (actions.redactionGate()) {
                st.textChain = true; st.selected = null; st.tool = Tool.TEXT; st.mode = WsMode.EDIT
                st.newTextStyle = NewTextStyle.remembered(DocumentFonts.DEFAULT_ID)
            }
        }
    }
    val insertTile: @Composable () -> Unit = {
        MkTile(Icons.Outlined.Add, stringResource(R.string.insert), tag = "dock_insert") { go("insert") }
    }
    val fillTile: @Composable () -> Unit = {
        if (Prefs.smartFill && editable) MkTile(Icons.Outlined.AutoFixHigh, stringResource(R.string.w160_fill), tag = "smart_fill_tool") {
            st.selected = null; st.textSel = null; st.smartTap = true
        }
    }
    val drawTile: @Composable () -> Unit = {
        MkTile(Icons.Outlined.Draw, stringResource(R.string.draw), active = st.tool == Tool.INK, tag = "dock_draw") { go("draw") }
    }
    val shapesTile: @Composable () -> Unit = {
        MkTile(Icons.Outlined.Category, stringResource(R.string.mk_shapes), active = st.tool in SHAPE_TOOLS, tag = "dock_shapes_root") { go("shapes") }
    }
    val eraserTile: @Composable () -> Unit = {
        MkTile(Icons.Outlined.AutoFixNormal, stringResource(R.string.eraser), active = st.tool == Tool.ERASER, tag = "dock_eraser_root") {
            st.tool = if (st.tool == Tool.ERASER) Tool.SELECT else Tool.ERASER
            if (st.tool == Tool.ERASER) App.helpTip("tool_eraser", App.str(R.string.eraser_hint))
        }
    }
    val pasteTile: @Composable () -> Unit = {
        OverlayClipboard.item?.let { clip ->
            MkTile(Icons.Outlined.ContentPaste, stringResource(R.string.paste), tag = "dock_paste") {
                val p = page(); val g = s.geoms[p]
                val copy = clip.copy(id = newId(), page = p, cx = g.width / 2, cy = g.height / 2, points = emptyList())
                if (clip.kind != OverlayKind.INK) {
                    if (PageBounds.fits(copy, g)) st.add(PageBounds.keepInside(copy, null, g)) else st.dialog = Dlg.NoFit(copy)
                }
            }
        }
    }
    val objectTile: @Composable () -> Unit = {
        MkTile(Icons.Outlined.HighlightAlt, stringResource(R.string.w160_object), active = st.selectObjects, tag = "select_object_tool") {
            st.selectObjects = !st.selectObjects
        }
    }
    val cropTile: @Composable () -> Unit = {
        if (editable) MkTile(Icons.Outlined.Crop, stringResource(R.string.crop), tag = "dock_crop") {
            if (actions.redactionGate()) st.dialog = Dlg.PageCrop(page())
        }
    }
    val formsTile: @Composable () -> Unit = {
        MkTile(Icons.Outlined.FactCheck, stringResource(R.string.t_forms), tag = "dock_forms") { st.dialog = Dlg.Forms }
    }
    val searchTile: @Composable () -> Unit = {
        MkTile(Icons.Outlined.Search, stringResource(R.string.search), tag = "dock_search") { st.search156.start(s.lastPage) }
    }
    val readTile: @Composable () -> Unit = {
        MkTile(Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.w160_smart), tag = "dock_read") { App.go(Screen.SmartRead(s.id)) }
    }
    val allTile: @Composable () -> Unit = {
        MkTile(Icons.Outlined.MoreHoriz, stringResource(R.string.all_tools), tag = "dock_more") { st.sheet = true }
    }
    MkRow {
        textTile(); insertTile(); drawTile(); shapesTile()
        MkTile(Icons.Outlined.MoreHoriz, stringResource(R.string.more), active = open, tag = "dock_expand") { open = !open }
        if (open) { fillTile(); eraserTile(); pasteTile(); objectTile(); cropTile(); formsTile(); searchTile(); readTile(); allTile() }
    }
}

/** a shape tile: the shape itself drawn in gold */
@Composable
private fun ShapeTile(ch: ShapeChoice, active: Boolean, onClick: () -> Unit) {
    Column(Modifier.widthIn(min = 56.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick)
        .testTag("dock_shape_${ch.name.lowercase()}").padding(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp))
            .then(if (active) Modifier.background(MkGoldBrush) else Modifier.background(Color(0xFF222225)).border(1.dp, MkGold.copy(alpha = .22f), RoundedCornerShape(15.dp))),
            contentAlignment = Alignment.Center) {
            ShapeIcon(ch, if (active) Color(0xFF141414) else MkGoldLight, Modifier.size(26.dp))
        }
        Text(stringResource(ch.label), color = if (active) MkGoldLight else Color(0xFFD6D6D8), fontSize = 10.5.sp, maxLines = 1, softWrap = false,
            modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun GoldSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color(0xFF9A9A9F), fontSize = 11.sp)
            Text("${(value * 100).roundToInt()} %", color = MkGoldLight, fontSize = 11.sp)
        }
        Slider(value, onChange, valueRange = range, onValueChangeFinished = onDone,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = MkGold, inactiveTrackColor = Color(0xFF2A2A2D)),
            modifier = Modifier.testTag("dock_slider"))
    }
}

// ---------------------------------------------------------------- Insert › Signature (mockup 11)

@Composable
private fun SignatureChoice(st: WsState) {
    val me = stringResource(R.string.sig_me)
    val people = remember { listOf("") + Prefs.signaturePeople }
    var who by remember { mutableStateOf(SignatureVault.owner) }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp).padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        people.forEach { p ->
            val on = p == who
            Text(if (p.isEmpty()) me else p, color = if (on) Color(0xFF111111) else Color(0xFFD6D6D8), fontSize = 12.sp,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) Color.White else Color.White.copy(alpha = .06f))
                    .clickable(role = Role.RadioButton) { who = p }.testTag("dock_sig_person").padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
    val mine = SignatureVault.items.filter { it.owner == who }.sortedByDescending { it.isDefault }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        mine.forEach { sig ->
            var bmp by remember(sig.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
            LaunchedEffect(sig.id) { bmp = withContext(Dispatchers.IO) { SignatureVault.loadBitmap(sig.id) } }
            Box(Modifier.size(width = 84.dp, height = 56.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFFF4F2ED))
                .then(if (sig.isDefault) Modifier.border(2.dp, MkGold, RoundedCornerShape(13.dp)) else Modifier)
                .clickable(role = Role.Button) {
                    val w = 150f; val hh = w * sig.h / maxOf(1, sig.w)
                    st.pendingPlace = Overlay(newId(), OverlayKind.SIGNATURE, 0, 0f, 0f, w, hh, ref = sig.id, lockAspect = true)
                    App.toast(App.str(R.string.tap_to_place))
                }.testTag("dock_sig_item").padding(6.dp), contentAlignment = Alignment.Center) {
                bmp?.let { Image(it.asImageBitmap(), sig.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            }
        }
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(13.dp)).border(1.5.dp, MkGold, RoundedCornerShape(13.dp))
            .clickable(role = Role.Button) { SignatureVault.owner = who; st.dialog = Dlg.SigChooser }.testTag("dock_sig_add"),
            contentAlignment = Alignment.Center) { androidx.compose.material3.Icon(Icons.Outlined.Add, stringResource(R.string.mk_new), tint = MkGoldLight) }
    }
    MkHint(stringResource(if (mine.isEmpty()) R.string.mk_sig_none else R.string.mk_sig_hint))
}

// ---------------------------------------------------------------- Insert › Stamp (mockup 12)

@Composable
private fun StampChoice(st: WsState, actions: DocActions) {
    val presets = Stamps.PRESET_IDS.map { it to stringResource(it) }
    val ini = Stamps.initials(Prefs.profileName)
    var withDate by remember { mutableStateOf(Prefs.stampDate) }
    val date = remember { java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date()) }
    val choices: List<Stamps.Spec> = buildList {
        addAll(Stamps.saved())
        presets.forEach { (id, p) -> add(Stamps.Spec(p, Stamps.presetColor(id))) }
        if (ini.isNotEmpty()) add(Stamps.Spec(ini, Stamps.COLORS[1]))
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { sp ->
            var img by remember(sp) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
            LaunchedEffect(sp) { img = withContext(Dispatchers.Default) { runCatching { Stamps.bitmap(sp).asImageBitmap() }.getOrNull() } }
            Box(Modifier.size(width = 88.dp, height = 56.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF4F2ED))
                .clickable(role = Role.Button) {
                    val spec = if (withDate && !sp.round && !sp.text.contains('\n')) sp.copy(text = sp.text + "\n" + date) else sp
                    actions.placeStamp(spec)
                }.testTag("dock_stamp_item").padding(6.dp), contentAlignment = Alignment.Center) {
                img?.let { Image(it, sp.text, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DockChip(Icons.Outlined.Event, stringResource(R.string.mk_plus_date), on = withDate, tag = "dock_stamp_date") {
            withDate = !withDate; Prefs.stampDate = withDate
        }
        DockChip(Icons.Outlined.Add, stringResource(R.string.stamp_own), on = false, tag = "dock_stamp_own") { st.dialog = Dlg.Stamp }
    }
}

@Composable
private fun DockChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, tag: String, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) MkGold.copy(alpha = .16f) else Color.White.copy(alpha = .06f))
        .then(if (on) Modifier.border(1.dp, MkGold, RoundedCornerShape(12.dp)) else Modifier)
        .clickable(role = Role.Button, onClick = onClick).testTag(tag).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Icon(icon, null, tint = MkGoldLight, modifier = Modifier.size(16.dp))
        Text(label, color = if (on) MkGoldLight else Color(0xFFD6D6D8), fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
    }
}

// ---------------------------------------------------------------- Insert › Watermark (mockup 13)

@Composable
private fun WatermarkMenu(st: WsState, wm: WmDraft, go: (String) -> Unit, onApply: () -> Unit) {
    val s = st.s
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val pickImg = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { u ->
        if (u != null) App.launchBusy(App.str(R.string.loading)) {
            val f = java.io.File(s.dir, "wm_${newId()}.img")
            withContext(Dispatchers.IO) { io.github.karlagathon.signumpdf.io.FileIO.copyToFile(ctx, u, f, 40L shl 20) }
            wm.image = f
        }
    }
    val first = stringResource(R.string.stamp_copy)
    LaunchedEffect(Unit) { if (wm.text.isBlank() && wm.image == null) wm.text = first }
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(bottom = 8.dp).clip(RoundedCornerShape(12.dp))
        .background(Color.White.copy(alpha = .06f)).border(1.dp, MkGold.copy(alpha = .3f), RoundedCornerShape(12.dp))
        .padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(wm.text, { wm.text = it }, singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
            cursorBrush = SolidColor(MkGold), modifier = Modifier.weight(1f).testTag("dock_wm_text"))
        androidx.compose.material3.Icon(Icons.Outlined.Edit, null, tint = Color(0xFF9A9A9F), modifier = Modifier.size(16.dp))
    }
    MkRow {
        listOf(R.string.stamp_copy, R.string.stamp_original, R.string.stamp_confidential, R.string.stamp_draft).forEach { id ->
            val t = stringResource(id)
            MkTile(Icons.Outlined.TextFields, t.take(12), active = wm.text == t && wm.image == null, tag = "dock_wm_text_$id") { wm.text = t; wm.image = null }
        }
        MkTile(Icons.Outlined.Image, stringResource(R.string.image), active = wm.image != null, tag = "dock_wm_image") { pickImg.launch("image/*") }
        MkTile(null, stringResource(R.string.sel_colour), swatch = wm.color, tag = "dock_wm_colour") { go("colour") }
        MkTile(Icons.Outlined.Opacity, stringResource(R.string.opacity), tag = "dock_wm_opacity") { go("opacity") }
        MkTile(Icons.Outlined.GridOn, stringResource(R.string.wm_tiled), active = wm.tiled, tag = "dock_wm_tiled") { wm.tiled = !wm.tiled }
        MkTile(Icons.Outlined.Pages, stringResource(R.string.mk_pages), tag = "dock_wm_pages") { go("pages") }
    }
    // the only button: put it on the pages (one undo step); until then it is only a preview on the page
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 10.dp).height(44.dp).clip(RoundedCornerShape(14.dp))
        .background(if (wm.text.isNotBlank() || wm.image != null) MkGoldBrush else androidx.compose.ui.graphics.SolidColor(Color(0xFF2A2A2D)))
        .clickable(enabled = wm.text.isNotBlank() || wm.image != null, role = Role.Button, onClick = onApply).testTag("dock_wm_apply"),
        contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.mk_put_on), color = Color(0xFF141414), fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

/** the apply button of the watermark menu, placed by the workspace (needs the page list) */
internal fun applyWatermark(st: WsState, actions: DocActions, wm: WmDraft, current: Int) {
    val count = st.s.geoms.size
    val pages = PrintLayout.pages(wm.pick, count, current, "1-$count") ?: return
    actions.watermark(wm.text, wm.opacity, 54f, 45f, wm.color, "DejaVuSans-Bold", wm.image, 0.5f,
        pages.takeIf { it.size < count }?.toSet(), wm.tiled)
}

/** live preview of the watermark on the pages that are on screen (nothing is written until "Stavi") */
@Composable
internal fun BoxScope.WatermarkPreview(st: WsState, wm: WmDraft, origin: Offset) {
    if (wm.text.isBlank() && wm.image == null) return
    val density = LocalDensity.current
    val img = remember(wm.image) { wm.image?.let { runCatching { io.github.karlagathon.signumpdf.pdf.PdfTools.loadBitmapOriented(it.absolutePath, 600) }.getOrNull() } }
    st.pagePlacement.forEach { (page, placement) ->
        val g: PageGeom = st.s.geoms.getOrNull(page) ?: return@forEach
        val (o, scale) = placement
        val w = g.width * scale; val hh = g.height * scale
        if (o.y - origin.y + hh < 0f || o.y - origin.y > 6000f) return@forEach
        Canvas(Modifier.offset { IntOffset((o.x - origin.x).roundToInt(), (o.y - origin.y).roundToInt()) }
            .size(with(density) { w.toDp() }, with(density) { hh.toDp() })) {
            rotate(-45f) {
                img?.let { bmp ->
                    val iw = size.width * .5f; val ih = iw * bmp.height / bmp.width
                    drawImage(bmp.asImageBitmap(), dstOffset = IntOffset(((size.width - iw) / 2).toInt(), ((size.height - ih) / 2).toInt()),
                        dstSize = androidx.compose.ui.unit.IntSize(iw.toInt().coerceAtLeast(1), ih.toInt().coerceAtLeast(1)), alpha = wm.opacity)
                }
                if (wm.text.isNotBlank()) drawContext.canvas.nativeCanvas.apply {
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = wm.color; alpha = (wm.opacity * 255).toInt(); textSize = 54f * scale
                        textAlign = android.graphics.Paint.Align.CENTER; isFakeBoldText = true
                    }
                    if (!wm.tiled) drawText(wm.text, size.width / 2, size.height / 2 + paint.textSize / 3, paint)
                    else {
                        val step = paint.measureText(wm.text) + paint.textSize * 2.5f; val stepV = paint.textSize * 4f
                        val reach = kotlin.math.hypot(size.width, size.height)
                        var j = -((reach / stepV).toInt() + 1)
                        while (j * stepV < reach) {
                            var i = -((reach / step).toInt() + 1)
                            while (i * step < reach) {
                                drawText(wm.text, size.width / 2 + i * step + (if (j % 2 == 0) 0f else step / 2), size.height / 2 + j * stepV + paint.textSize / 3, paint)
                                i++
                            }
                            j++
                        }
                    }
                }
            }
        }
    }
}

/** 1.4.0: "Tekst · dodirni gdje pišeš ✕" — the active tool, always visible, ✕ ends it. */
@Composable
private fun ActiveToolChip(label: String, modifier: Modifier, onClose: () -> Unit) {
    val c = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current
    Row(modifier.padding(top = 8.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
        .background(androidx.compose.ui.graphics.Color(0xF0141416))
        .border(1.5.dp, c.accent, androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
        .testTag("active_tool_chip").padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Text(label, color = io.github.karlagathon.signumpdf.ui.components.V2.Gold,
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
        androidx.compose.material3.IconButton(onClick = onClose, modifier = Modifier.testTag("active_tool_close")) {
            androidx.compose.material3.Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text)
        }
    }
}
