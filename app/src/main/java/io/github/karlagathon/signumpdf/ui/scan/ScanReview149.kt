package io.github.karlagathon.signumpdf.ui.scan

import io.github.karlagathon.signumpdf.ui.theme.champagne
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.DragList149
import io.github.karlagathon.signumpdf.ui.components.DragOrder149
import io.github.karlagathon.signumpdf.ui.components.DragRow149
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlin.math.roundToInt

/*
 * 1.4.9 — the scan preview as approved by the owner 21.12.2026 (mockups SIGNUM_1.4.9_Pregled_C / _D / C2 / E and
 * Ideja 1–7): the page, at most 5 big page thumbnails (the rest by swiping), at most 5 big tool icons (the rest by
 * swiping, "Edit" at the end), three equal gold buttons Share · Save as · Continue. A tool replaces the tool row with
 * its own options (one menu at a time); Back returns. Everything large, for people with weak eyesight.
 */

internal val Gold149 = Color(0xFFE2C98F)
private val GoldSoft149 = Color(0xFFE2C98F)
private val Ink149 = Color(0xFF141414)
private val Bubble149 = Color(0xFF26241F)

/** a tool of the scan preview */
internal class ScanTool149(val key: String, val icon: ImageVector, val label: String, val enabled: Boolean = true,
                           val active: Boolean = false, val danger: Boolean = false, val run: () -> Unit)

/** which pages an action changes */
internal object Scope149 {
    const val THIS = 0; const val PICKED = 1; const val ALL = 2
    fun targets(scope: Int, current: Int, picked: Set<Int>, count: Int): Set<Int> = when (scope) {
        ALL -> (0 until count).toSet()
        PICKED -> picked.filter { it in 0 until count }.toSet().ifEmpty { setOf(current) }
        else -> setOf(current.coerceIn(0, (count - 1).coerceAtLeast(0)))
    }
}

/** the default order of the tools; the user can reorder and hide them (Prefs key "scan149") */
internal val SCAN_TOOLS149 = listOf("filter", "crop", "rotate", "retake", "format", "adjust", "sign", "edges", "blank",
    "ocr", "cut", "gallery", "export", "duplicate", "remove")

// ------------------------------------------------------------------------------------------------ thumbnails

/**
 * Page thumbnails: exactly ~5 fit the width (big enough for weak eyes), the rest by swiping. A long press lifts a
 * page: drag it sideways to move it; let go without moving for Duplicate · Rotate · Remove. An orange "!" marks a
 * page whose picture is blurry — a tap on it offers Retake.
 */
@Composable
internal fun ScanThumbs149(count: Int, selected: Int, enabled: Boolean, thumb: @Composable (Int) -> android.graphics.Bitmap?,
                           warn: (Int) -> Boolean, onSelect: (Int) -> Unit, onWarn: (Int) -> Unit, onMove: (Int, Int) -> Unit,
                           onDuplicate: (Int) -> Unit, onRotate: (Int) -> Unit, onRemove: (Int) -> Unit) {
    val c = LocalSignum.current
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        val w = (maxWidth - 24.dp - 8.dp * 4) / 5.25f
        val stepPx = with(density) { (w + 8.dp).toPx() }
        var lifted by remember { mutableIntStateOf(-1) }
        var dx by remember { mutableFloatStateOf(0f) }
        var menuFor by remember { mutableIntStateOf(-1) }
        val move by rememberUpdatedState(onMove)
        LazyRow(Modifier.fillMaxWidth().testTag("scan149_thumbs"), horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp)) {
            items(count) { i ->
                val on = i == selected
                val up = i == lifted
                Box(Modifier.width(w)
                    .offset { IntOffset(if (up) dx.roundToInt() else 0, if (up) with(density) { (-8).dp.roundToPx() } else 0) }) {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.72f).then(if (up) Modifier.shadow(12.dp, RoundedCornerShape(10.dp)) else Modifier)
                        .clip(RoundedCornerShape(10.dp)).background(Color.White)
                        .border(if (on || up) 3.dp else 1.dp, if (on || up) Gold149 else c.text.copy(alpha = .18f), RoundedCornerShape(10.dp))
                        .clickable(enabled = enabled, role = Role.Button) { onSelect(i) }
                        .pointerInput(i, count, enabled) {
                            if (!enabled) return@pointerInput
                            detectDragGesturesAfterLongPress(
                                onDragStart = { lifted = i; dx = 0f },
                                onDragEnd = {
                                    val from = lifted
                                    val to = DragOrder149.target(from, dx, stepPx, count)
                                    val moved = kotlin.math.abs(dx) > stepPx * .35f
                                    lifted = -1; dx = 0f
                                    if (from >= 0) { if (moved && to != from) move(from, to) else menuFor = from }
                                },
                                onDragCancel = { lifted = -1; dx = 0f },
                            ) { ch, d -> ch.consume(); dx += d.x }
                        }
                        .semantics { contentDescription = "${i + 1}" }.testTag("scan_thumb_$i"), contentAlignment = Alignment.Center) {
                        thumb(i)?.let { Image(it.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = .62f)).padding(horizontal = 8.dp, vertical = 1.dp)) {
                            Text("${i + 1}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (warn(i)) Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(26.dp).clip(CircleShape)
                        .background(Color(0xFFF08C28)).border(2.dp, c.background, CircleShape)
                        .clickable(role = Role.Button) { onWarn(i) }.testTag("scan_thumb_warn_$i"), contentAlignment = Alignment.Center) {
                        Text("!", color = Ink149, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    DropdownMenu(menuFor == i, { menuFor = -1 }, modifier = Modifier.background(Bubble149).testTag("scan_thumb_menu")) {
                        DropdownMenuItem({ Text(stringResource(R.string.duplicate), color = Color.White, fontSize = 17.sp) },
                            { menuFor = -1; onDuplicate(i) }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, tint = Gold149) },
                            modifier = Modifier.testTag("scan_thumb_duplicate"))
                        DropdownMenuItem({ Text(stringResource(R.string.scan_rot_right), color = Color.White, fontSize = 17.sp) },
                            { menuFor = -1; onRotate(i) }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.RotateRight, null, tint = Gold149) },
                            modifier = Modifier.testTag("scan_thumb_rotate"))
                        DropdownMenuItem({ Text(stringResource(R.string.remove), color = Color.White, fontSize = 17.sp) },
                            { menuFor = -1; onRemove(i) }, leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = Gold149) },
                            modifier = Modifier.testTag("scan_thumb_remove"))
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ tool row

/** one tool: a plain gold icon and the word under it, no circle (1.5.3) */
@Composable
private fun ToolBubble149(t: ScanTool149, width: androidx.compose.ui.unit.Dp) {
    val c = LocalSignum.current
    Column(Modifier.width(width).clip(RoundedCornerShape(16.dp)).background(if (t.active) Champagne.Chosen else Color.Transparent)
        .clickable(enabled = t.enabled, role = Role.Button, onClick = t.run).padding(vertical = 8.dp)
        .semantics { contentDescription = t.label }.testTag("scan149_tool_${t.key}"),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(t.icon, null, tint = if (t.enabled) c.homeIcon else c.muted, modifier = Modifier.size(30.dp))
        // the whole word always shows: it gets a little smaller instead of being cut ("From gallery")
        io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(t.label, when { !t.enabled -> c.muted; t.active -> c.homeIcon; else -> c.text },
            Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, top = 6.dp), maxSp = 14f, minSp = 9f)
    }
}

/** the tools in one row (5 visible, swipe for more); [edit] at the end opens the order / hide editor */
@Composable
internal fun ScanToolRow149(tools: List<ScanTool149>, edit: ScanTool149?, visible: Int = 5) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = (maxWidth - 16.dp) / (if (tools.size + (if (edit != null) 1 else 0) > visible) visible + .2f else visible.toFloat())
        LazyRow(Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("scan149_tools"),
            contentPadding = PaddingValues(horizontal = 8.dp)) {
            items(tools.size) { i -> ToolBubble149(tools[i], w) }
            if (edit != null) item {
                Box(Modifier.testTag("scan149_tool_edit")) { ToolBubble149(ScanTool149("edit_order", edit.icon, edit.label, run = edit.run), w) }
            }
        }
    }
}

/** a tool's own row: "← Name", the page choice (this / picked / all) and its options */
@Composable
internal fun ScanToolPanel149(title: String, onBack: () -> Unit, scope: Int?, count: Int, onScope: (Int) -> Unit,
                              content: @Composable () -> Unit) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().testTag("scan149_panel")) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clip(RoundedCornerShape(20.dp)).clickable(role = Role.Button, onClick = onBack)
                .heightIn(min = 48.dp).padding(horizontal = 8.dp).testTag("scan149_panel_back"), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.homeIcon, modifier = Modifier.size(26.dp))
                Text(title, color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp).widthIn(max = 150.dp))
            }
            if (scope != null && count > 1) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) {
                    listOf(Scope149.THIS to stringResource(R.string.d149_scope_this),
                        Scope149.PICKED to stringResource(R.string.d149_scope_picked),
                        Scope149.ALL to stringResource(R.string.d149_scope_all, count)).forEach { (k, label) ->
                        val on = scope == k
                        Box(Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (on) Color(0xFF3A3122) else Color(0xFF24221F))
                            .border(1.dp, if (on) Gold149 else Color(0xFF3A3834), RoundedCornerShape(12.dp))
                            .clickable(role = Role.Tab) { onScope(k) }.padding(horizontal = 12.dp).testTag("scan149_scope_$k"),
                            contentAlignment = Alignment.Center) {
                            Text(label, color = if (on) GoldSoft149 else c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }
        content()
    }
}


/** options of a tool as big round bubbles in one swipeable row */
@Composable
internal fun ScanOptionRow149(options: List<ScanTool149>, visible: Int = 5) = ScanToolRow149(options, null, visible)

// ------------------------------------------------------------------------------------------------ bottom

/** 1.5.3 (mockup "Stil kamere"): Share · big gold Save · Continue, like the camera's bottom row */
@Composable
internal fun ScanBottom149(enabled: Boolean, onShare: () -> Unit, onSave: () -> Unit, onContinue: () -> Unit) {
    io.github.karlagathon.signumpdf.ui.components.CameraRow153(
        io.github.karlagathon.signumpdf.ui.components.Round153(Icons.Outlined.Share, stringResource(R.string.share), "scan_review_share", enabled, onShare),
        io.github.karlagathon.signumpdf.ui.components.Round153(Icons.Outlined.Save, stringResource(R.string.save), "scan_finish", enabled, onSave),
        io.github.karlagathon.signumpdf.ui.components.Round153(Icons.Outlined.AddAPhoto, stringResource(R.string.d149_continue), "scan_continue", enabled, onContinue))
}

// ------------------------------------------------------------------------------------------------ dialogs

/** "Picked…": tick the pages an action is for (big tiles) */
@Composable
internal fun PickPages149(count: Int, initial: Set<Int>, thumb: @Composable (Int) -> android.graphics.Bitmap?,
                          onDone: (Set<Int>) -> Unit, onCancel: () -> Unit, label: Int = R.string.d149_pick_n) {
    val c = LocalSignum.current
    var ticked by remember { mutableStateOf(initial) }
    Dialog(onCancel, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth(.94f).clip(RoundedCornerShape(24.dp)).background(c.surface).padding(14.dp).testTag("scan149_pick")) {
            Text(stringResource(R.string.d149_pick_pages), color = c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxWidth().heightIn(max = 420.dp).padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(count) { i ->
                    val on = i in ticked
                    Box(Modifier.aspectRatio(.72f).clip(RoundedCornerShape(12.dp)).background(Color.White)
                        .border(if (on) 3.dp else 1.dp, if (on) Gold149 else c.separator, RoundedCornerShape(12.dp))
                        .clickable(role = Role.Checkbox) { ticked = if (on) ticked - i else ticked + i }.testTag("scan149_pick_$i")) {
                        thumb(i)?.let { Image(it.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
                        Icon(if (on) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank, null,
                            tint = if (on) Gold149 else Color(0xFF555555), modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(28.dp))
                        Text("${i + 1}", color = Ink149, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).border(2.dp, Gold149, RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button, onClick = onCancel), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.cancel), color = c.homeIcon, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).champagne(ticked.isNotEmpty(), c.muted)
                    .clickable(enabled = ticked.isNotEmpty(), role = Role.Button) { onDone(ticked) }.testTag("scan149_pick_done"),
                    contentAlignment = Alignment.Center) {
                    Text(stringResource(label, ticked.size), color = Ink149, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** the order / hide editor of the scan tools (drag the dots, gold switch) */
@Composable
internal fun ScanToolsEditor149(labels: Map<String, Pair<String, ImageVector>>, onClose: () -> Unit) {
    val c = LocalSignum.current
    var layout by remember { mutableStateOf(io.github.karlagathon.signumpdf.data.Prefs.barLayout145("scan149", SCAN_TOOLS149)) }
    fun store(next: List<Pair<String, Boolean>>) { layout = next; io.github.karlagathon.signumpdf.data.Prefs.setBarLayout145("scan149", next) }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth(.96f).clip(RoundedCornerShape(24.dp)).background(c.surface).padding(14.dp).testTag("scan149_editor")) {
            Text(stringResource(R.string.d149_edit_tools), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.d149_edit_hint), color = c.text2, fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                DragList149(layout.mapNotNull { (id, on) -> labels[id]?.let { DragRow149(id, it.first, it.second, on) } },
                    onMove = { from, to -> store(DragOrder149.move(layout.filter { it.first in labels }, from, to)) },
                    onToggle = { id -> store(layout.map { if (it.first == id) id to !it.second else it }) },
                    tagPrefix = "scan149_editor", surface = c.surface2, text = c.text, muted = c.text2)
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).border(2.dp, Gold149, RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button) { io.github.karlagathon.signumpdf.data.Prefs.setBarLayout145("scan149", null)
                        layout = io.github.karlagathon.signumpdf.data.Prefs.barLayout145("scan149", SCAN_TOOLS149) }
                    .testTag("scan149_editor_reset"), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.t145_reset), color = c.homeIcon, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                Box(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).champagne()
                    .clickable(role = Role.Button, onClick = onClose).testTag("scan149_editor_done"), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.done), color = Ink149, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

/** icon for the editor entry ("Edit") */
internal val EditIcon149: ImageVector get() = Icons.Outlined.Edit

/** rotate-left icon re-export so ScanScreen keeps its imports small */
internal val RotateLeftIcon149: ImageVector get() = Icons.AutoMirrored.Outlined.RotateLeft

// ------------------------------------------------------------------------------------------------ tool contents

@Composable
internal fun HorizontalDivider149() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp).height(1.dp).background(Color(0xFF2E2C28)))
}

/** filters as pictures of this very page, one swipeable row; the chosen one is gold */
@Composable
internal fun FilterStrip149(page: ScanPage, filters: List<io.github.karlagathon.signumpdf.scan.ScanFilter>,
                            onPick: (io.github.karlagathon.signumpdf.scan.ScanFilter) -> Unit) {
    val c = LocalSignum.current
    val low158 = io.github.karlagathon.signumpdf.ui.components.fit157().low // lying down: lower pictures, so the names stay in sight
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = (maxWidth - 16.dp) / 4.3f
        LazyRow(Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("scan149_filters"), contentPadding = PaddingValues(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filters.size) { i ->
                val f = filters[i]
                val on = page.filter == f || (f == io.github.karlagathon.signumpdf.scan.ScanFilter.DOCUMENT_BW &&
                    page.filter == io.github.karlagathon.signumpdf.scan.ScanFilter.DOCUMENT_BW_EXPLICIT)
                var img by remember(page.file, page.crop.contentHashCode(), page.rotation, f) { mutableStateOf<android.graphics.Bitmap?>(null) }
                androidx.compose.runtime.LaunchedEffect(page.file, page.crop.contentHashCode(), page.rotation, f) {
                    img = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { renderScanPage(page.copy(filter = f, brightness = 0, contrast = 0, strength = 100, sign = null), 220)?.bitmap }.getOrNull()
                    }
                }
                Column(Modifier.width(w).clip(RoundedCornerShape(14.dp)).background(if (on) Color(0xFF3A3122) else Color(0xFF24221F))
                    .border(if (on) 2.dp else 1.dp, if (on) Gold149 else Color(0xFF3A3834), RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) { onPick(f) }.padding(6.dp).testTag("scan149_filter_${f.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().aspectRatio(if (low158) 1f else .8f).clip(RoundedCornerShape(8.dp)).background(Color.White)) {
                        img?.let { Image(it.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
                    }
                    Text(stringResource(scanFilterLabels.getValue(f)), color = if (on) GoldSoft149 else c.text, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

/** paper size and margin of the scanned PDF, both as big chips (stored like the Scan format dialog) */
@Composable
internal fun FormatRows149() {
    val c = LocalSignum.current
    val now = scanLayout()
    var paper by remember { mutableStateOf(now.paper) }
    var margin by remember { mutableFloatStateOf(now.marginPt) }
    fun store(p: io.github.karlagathon.signumpdf.pdf.PdfTools.Paper, m: Float) {
        paper = p; margin = m
        val real = when (p) {
            io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.ID_CARD -> io.github.karlagathon.signumpdf.pdf.PdfTools.RealSize.ID_CARD
            io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.PASSPORT -> io.github.karlagathon.signumpdf.pdf.PdfTools.RealSize.PASSPORT
            else -> io.github.karlagathon.signumpdf.pdf.PdfTools.RealSize.FIT
        }
        io.github.karlagathon.signumpdf.data.Prefs.putScanLayout(p.name, now.orientation.name, m, real.name)
    }
    @Composable fun chip(label: String, on: Boolean, tag: String, click: () -> Unit) {
        Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).background(if (on) Color(0xFF3A3122) else Color(0xFF24221F))
            .border(if (on) 2.dp else 1.dp, if (on) Gold149 else Color(0xFF3A3834), RoundedCornerShape(14.dp))
            .clickable(role = Role.RadioButton, onClick = click).padding(horizontal = 16.dp).testTag(tag), contentAlignment = Alignment.Center) {
            Text(label, color = if (on) GoldSoft149 else c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
    val papers = listOf(io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.FIT to stringResource(R.string.scan_fmt_auto), io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.A4 to "A4", io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.A5 to "A5", io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.LETTER to stringResource(R.string.scan_paper_letter),
        io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.ID_CARD to stringResource(R.string.scan_kind_card), io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.PASSPORT to stringResource(R.string.scan_kind_passport), io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.A3 to "A3",
        io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.LEGAL to stringResource(R.string.scan_paper_legal))
    LazyRow(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(papers.size) { i -> val (p, l) = papers[i]; chip(l, paper == p, "scan149_paper_${p.name}") { store(p, margin) } }
    }
    val margins = listOf(0f to R.string.scan_margin_none, 12f to R.string.scan_margin_small, 24f to R.string.scan_margin_normal, 48f to R.string.scan_margin_large)
    LazyRow(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text(stringResource(R.string.scan_layout_margin), color = c.text2, fontSize = 15.sp, modifier = Modifier.padding(top = 12.dp, end = 4.dp)) }
        items(margins.size) { i -> val (m, l) = margins[i]; chip(stringResource(l), margin == m, "scan149_margin_${m.toInt()}") { store(paper, m) } }
    }
}

/** light: brightness and contrast as − value + steppers (big, no thin slider) */
@Composable
internal fun LightRows149(brightness: Int, contrast: Int, strength: Int, onChange: (Int, Int, Int) -> Unit) {
    val c = LocalSignum.current
    @Composable fun stepper(label: String, v: Int, tag: String, range: IntRange = -100..100, set: (Int) -> Unit) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = c.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
            listOf(-10 to "−", 10 to "+").forEachIndexed { k, (d, sym) ->
                if (k == 1) Text(if (range.first == 0) "$v %" else if (v > 0) "+$v" else "$v", color = GoldSoft149, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, modifier = Modifier.width(64.dp).testTag("${tag}_value"))
                Box(Modifier.size(52.dp).clip(CircleShape).background(Color(0xFF24221F)).border(1.dp, Gold149, CircleShape)
                    .clickable(role = Role.Button) { set((v + d).coerceIn(range)) }.testTag("${tag}_${if (d < 0) "minus" else "plus"}"),
                    contentAlignment = Alignment.Center) { Text(sym, color = Gold149, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
    stepper(stringResource(R.string.scan_brightness), brightness, "scan149_brightness") { onChange(it, contrast, strength) }
    stepper(stringResource(R.string.scan_contrast), contrast, "scan149_contrast") { onChange(brightness, it, strength) }
    // 1.5.3: how strong the look is — was only on the Pages screen that is gone now
    stepper(stringResource(R.string.p145_quality), strength, "scan149_strength", 0..100) { onChange(brightness, contrast, it) }
}

/** the user's saved signatures (and stamps) in one row; tap = put it on this page */
@Composable
internal fun SignRow149(current: String?, onPick: (String) -> Unit, onRemove: () -> Unit, onNew: () -> Unit) {
    val c = LocalSignum.current
    val items = io.github.karlagathon.signumpdf.sign.SignatureVault.items
    LazyRow(Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("scan149_signatures"), contentPadding = PaddingValues(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items.size) { i ->
            val sgn = items[i]
            val on = sgn.id == current
            val bmp = remember(sgn.id) { io.github.karlagathon.signumpdf.sign.SignatureVault.loadBitmap(sgn.id) }
            Column(Modifier.width(120.dp).clip(RoundedCornerShape(16.dp)).background(if (on) Color(0xFF3A3122) else Color(0xFF24221F))
                .border(if (on) 2.dp else 1.dp, if (on) Gold149 else Color(0xFF3A3834), RoundedCornerShape(16.dp))
                .clickable(role = Role.Button) { onPick(sgn.id) }.padding(8.dp).testTag("scan149_sig_$i"),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(8.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                    bmp?.let { Image(it.asImageBitmap(), sgn.name, Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit) }
                }
                Text(sgn.name.ifBlank { "—" }, color = if (on) GoldSoft149 else c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (current != null) item {
            Column(Modifier.width(96.dp).heightIn(min = 84.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF24221F))
                .clickable(role = Role.Button, onClick = onRemove).padding(8.dp).testTag("scan149_sig_remove"),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Outlined.Delete, null, tint = Gold149, modifier = Modifier.size(28.dp))
                Text(stringResource(R.string.remove), color = Gold149, fontSize = 14.sp, maxLines = 1)
            }
        }
        item {
            Column(Modifier.width(96.dp).heightIn(min = 84.dp).clip(RoundedCornerShape(16.dp)).border(2.dp, Gold149, RoundedCornerShape(16.dp))
                .clickable(role = Role.Button, onClick = onNew).padding(8.dp).testTag("scan149_sig_new"),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("+", color = Gold149, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.d149_new_signature), color = GoldSoft149, fontSize = 14.sp, maxLines = 1)
            }
        }
    }
    if (items.isEmpty()) Text(stringResource(R.string.d149_no_signatures), color = c.text2, fontSize = 15.sp,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
}

/**
 * the placed signature over the page picture: a gold frame that is moved with a finger; the gold corner makes it
 * bigger or smaller. Positions are fractions of the finished page, so the PDF gets exactly what is shown.
 */
@Composable
internal fun SignOnPage149(spec: SignSpec149, pageBitmap: android.graphics.Bitmap?, sig: android.graphics.Bitmap?, onChange: (SignSpec149) -> Unit) {
    if (pageBitmap == null || sig == null) return
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp)) {
        val boxW = with(density) { maxWidth.toPx() }; val boxH = with(density) { maxHeight.toPx() }
        val k = minOf(boxW / pageBitmap.width, boxH / pageBitmap.height)
        val imgW = pageBitmap.width * k; val imgH = pageBitmap.height * k
        val ox = (boxW - imgW) / 2f; val oy = (boxH - imgH) / 2f
        var cur by remember(spec) { mutableStateOf(spec) }
        val latest by rememberUpdatedState(onChange)
        val w = cur.w * imgW
        val h = w * sig.height / sig.width.coerceAtLeast(1)
        Box(Modifier.offset { IntOffset((ox + cur.x * imgW).roundToInt(), (oy + cur.y * imgH).roundToInt()) }
            .size(with(density) { w.toDp() }, with(density) { h.toDp() })
            .border(2.dp, Gold149)
            .pointerInput(spec) {
                detectDragGestures(onDragEnd = { latest(cur) }) { ch, d ->
                    ch.consume()
                    cur = cur.copy(x = (cur.x + d.x / imgW).coerceIn(0f, (1f - cur.w).coerceAtLeast(0f)),
                        y = (cur.y + d.y / imgH).coerceIn(0f, (1f - h / imgH).coerceAtLeast(0f)))
                }
            }.testTag("scan149_sign_box")) {
            Box(Modifier.align(Alignment.BottomEnd).offset(x = 12.dp, y = 12.dp).size(28.dp).clip(CircleShape).background(Gold149)
                .pointerInput(spec) {
                    detectDragGestures(onDragEnd = { latest(cur) }) { ch, d ->
                        ch.consume()
                        cur = cur.copy(w = (cur.w + d.x / imgW).coerceIn(.06f, (1f - cur.x).coerceAtLeast(.06f)))
                    }
                }.testTag("scan149_sign_resize"))
        }
    }
}

// ------------------------------------------------------------------------------------------------ 1.5.3

/** what can be done with a set of pages (0-based) */
internal class PageActs153(
    val filter: (Set<Int>, io.github.karlagathon.signumpdf.scan.ScanFilter) -> Unit,
    val autoEdges: (Set<Int>) -> Unit,
    val rotate: (Set<Int>, Int) -> Unit,
    val adjust: (Set<Int>, Int, Int, Int) -> Unit,
    val move: (Int, Int) -> Unit,
    val delete: (Set<Int>) -> Unit,
)

internal fun whyText153(w: io.github.karlagathon.signumpdf.scan.ScanWhy153): Int = when (w) {
    io.github.karlagathon.signumpdf.scan.ScanWhy153.NO_EDGES -> R.string.d153_no_edges
    io.github.karlagathon.signumpdf.scan.ScanWhy153.DARK -> R.string.d153_dark
    io.github.karlagathon.signumpdf.scan.ScanWhy153.BRIGHT -> R.string.d153_bright
    io.github.karlagathon.signumpdf.scan.ScanWhy153.BLURRED -> R.string.d153_blurred
    io.github.karlagathon.signumpdf.scan.ScanWhy153.CHECK_EDGES -> R.string.d153_check_edges
}

/** the real reason, with the two things that help: Crop and Retake */
@Composable
internal fun ScanWhyRow153(why: io.github.karlagathon.signumpdf.scan.ScanWhy153, enabled: Boolean, onCrop: (() -> Unit)?, onRetake: () -> Unit, onClose: () -> Unit) {
    val c = LocalSignum.current
    val edges = why == io.github.karlagathon.signumpdf.scan.ScanWhy153.NO_EDGES || why == io.github.karlagathon.signumpdf.scan.ScanWhy153.CHECK_EDGES
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).testTag("scan_soft_hint")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (edges) Icons.Outlined.Crop else Icons.Outlined.PhotoCamera, null, tint = c.homeIcon, modifier = Modifier.padding(start = 6.dp).size(24.dp))
            Text(stringResource(whyText153(why)), color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 10.dp))
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose).testTag("scan_why_close153"), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text2, modifier = Modifier.size(22.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOfNotNull(onCrop?.let { Triple(Icons.Outlined.Crop, R.string.crop, "scan_why_crop153") to it },
                Triple(Icons.Outlined.PhotoCamera, R.string.d153_shoot_again, "scan_why_retake153") to onRetake).forEach { (spec, run) ->
                Row(Modifier.weight(1f).heightIn(min = 50.dp).clip(RoundedCornerShape(12.dp)).background(c.surface)
                    .clickable(enabled = enabled, role = Role.Button, onClick = run).padding(horizontal = 10.dp).testTag(spec.third),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(spec.first, null, tint = c.homeIcon, modifier = Modifier.size(24.dp))
                    io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(stringResource(spec.second), c.text,
                        Modifier.weight(1f, fill = false).padding(start = 8.dp), maxSp = 16f, minSp = 11f)
                }
            }
        }
    }
}

/** "The paper is cut out" — shown for a moment after a good scan */
@Composable
internal fun CutNote153(onGone: () -> Unit) {
    val c = LocalSignum.current
    val gone by rememberUpdatedState(onGone)
    androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(2500); gone() }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("scan_cut153"), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.CheckCircle, null, tint = c.homeIcon, modifier = Modifier.size(22.dp))
        Text(stringResource(R.string.d153_cut_out), color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
    }
}

/** several pages: all of them, or only the ones that are ticked */
@Composable
internal fun AllOrPicked153(share: Boolean, count: Int, onAll: () -> Unit, onPick: () -> Unit, onClose: () -> Unit) {
    val c = LocalSignum.current
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth(.94f).widthIn(max = 520.dp).clip(RoundedCornerShape(24.dp)).background(c.surface).padding(16.dp).testTag("scan_which153")) {
            Text(stringResource(if (share) R.string.share else R.string.save), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.d149_pick_pages), color = c.text2, fontSize = 16.sp, modifier = Modifier.padding(bottom = 12.dp))
            io.github.karlagathon.signumpdf.ui.components.CameraRow153(
                io.github.karlagathon.signumpdf.ui.components.Round153(Icons.Outlined.Close, stringResource(R.string.cancel), "scan_which_cancel153", run = onClose),
                io.github.karlagathon.signumpdf.ui.components.Round153(if (share) Icons.Outlined.Share else Icons.Outlined.Save, stringResource(R.string.d149_scope_all, count), "scan_which_all153", run = onAll),
                io.github.karlagathon.signumpdf.ui.components.Round153(Icons.Outlined.CheckBox, stringResource(R.string.d149_scope_picked), "scan_which_pick153", run = onPick))
        }
    }
}
