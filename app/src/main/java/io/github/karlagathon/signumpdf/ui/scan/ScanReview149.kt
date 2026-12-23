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
import androidx.compose.material.icons.automirrored.outlined.Send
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

/** 1.6.0: eight tools instead of fifteen, nothing is gone: Brightness is in Filter, Cut and Auto edges in Crop, the rest in Pages; pictures are a file type of Save */
internal val SCAN_TOOLS160 = listOf("filter", "crop", "rotate", "retake", "format", "pages", "sign", "ocr")

// ------------------------------------------------------------------------------------------------ thumbnails

/**
 * Page thumbnails: exactly ~5 fit the width (big enough for weak eyes), the rest by swiping. A long press lifts a
 * page: drag it sideways to move it; let go without moving for Duplicate · Rotate · Remove. An orange "!" marks a
 * page whose picture is blurry — a tap on it offers Retake.
 */
@Composable
internal fun ScanThumbs149(count: Int, selected: Int, enabled: Boolean, thumb: @Composable (Int) -> android.graphics.Bitmap?,
                           warn: (Int) -> Boolean, onSelect: (Int) -> Unit, onWarn: (Int) -> Unit, onMove: (Int, Int) -> Unit,
                           onDuplicate: (Int) -> Unit, onRotate: (Int) -> Unit, onRemove: (Int) -> Unit,
                           gap: io.github.karlagathon.signumpdf.scan.PageGap159.Gap? = null, onTake: (Int) -> Unit = {}) {
    // 1.5.9: a missing page has its own dashed place between the others (negative = its number)
    val cells = remember(count, gap) { val by = gap?.missing.orEmpty().groupBy { io.github.karlagathon.signumpdf.scan.PageGap159.place(gap!!.seen, it) }
        (0..count).flatMap { k -> by[k].orEmpty().map { -it } + (if (k < count) listOf(k) else emptyList()) } }
    val c = LocalSignum.current
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        // lying down the row of tools needs the height more
        val w = io.github.karlagathon.signumpdf.ui.components.fit157().let { if (it.low) 48.dp else if (it.tablet) minOf((maxWidth - 24.dp - 8.dp * 4) / 5.25f, 130.dp) else (maxWidth - 24.dp - 8.dp * 4) / 5.25f }
        val stepPx = with(density) { (w + 8.dp).toPx() }
        var lifted by remember { mutableIntStateOf(-1) }
        var dx by remember { mutableFloatStateOf(0f) }
        var menuFor by remember { mutableIntStateOf(-1) }
        val move by rememberUpdatedState(onMove)
        LazyRow(Modifier.fillMaxWidth().testTag("scan149_thumbs"), horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp)) {
            items(cells.size) { cell ->
                val i = cells[cell]
                if (i < 0) { io.github.karlagathon.signumpdf.ui.v159.Gap159(-i, enabled, Modifier.width(w)) { onTake(-i) }; return@items }
                val on = i == selected
                val up = i == lifted
                Box(Modifier.width(w)
                    .offset { IntOffset(if (up) dx.roundToInt() else 0, if (up) with(density) { (-8).dp.roundToPx() } else 0) }) {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.72f).then(if (up) Modifier.shadow(12.dp, RoundedCornerShape(10.dp)) else Modifier)
                        .clip(RoundedCornerShape(10.dp)).background(Color.White)
                        .border(if (on || up) 3.dp else 1.dp, if (on || up) Gold149 else c.text.copy(alpha = .18f), RoundedCornerShape(10.dp))
                        .clickable(enabled = enabled, role = Role.Button) { onSelect(i) }
                        .pointerInput(i, cells, enabled) {
                            if (!enabled) return@pointerInput
                            detectDragGesturesAfterLongPress(
                                onDragStart = { lifted = i; dx = 0f },
                                onDragEnd = {
                                    val from = lifted
                                    val to = cells.take(DragOrder149.target(cells.indexOf(from), dx, stepPx, cells.size) + (if (dx > 0) 1 else 0)).count { it >= 0 }.let { if (dx > 0) it - 1 else it }.coerceIn(0, count - 1)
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

// ------------------------------------------------------------------------------------------------ bottom

/** 1.6.0 (mockup "SIGNUM_Korak_4"): Send · big gold Save · More pages; the two at the sides are nearly as large as Save */
@Composable
internal fun ScanBottom149(enabled: Boolean, onShare: () -> Unit, onSave: () -> Unit, onContinue: () -> Unit, taken: Int = 0, take: Int? = null) {
    val low = io.github.karlagathon.signumpdf.ui.components.fit157().low
    io.github.karlagathon.signumpdf.ui.components.CameraRow153(
        io.github.karlagathon.signumpdf.ui.components.Round153(Icons.AutoMirrored.Outlined.Send, if (taken > 0) stringResource(R.string.d160_send_n, taken) else stringResource(R.string.d160_send), "scan_review_share", enabled, onShare),
        io.github.karlagathon.signumpdf.ui.components.Round153(Icons.Outlined.Save, if (taken > 0) stringResource(R.string.d153_save_n, taken) else stringResource(R.string.save), "scan_finish", enabled, onSave),
        io.github.karlagathon.signumpdf.ui.components.Round153(Icons.Outlined.AddAPhoto, if (take != null) stringResource(R.string.d159_take_n, take) else stringResource(R.string.w160_add), "scan_continue", enabled, onContinue),
        mainSize = if (low) 76.dp else 90.dp, sideSize = if (low) 64.dp else 76.dp)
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
            LazyVerticalGrid(GridCells.Adaptive(96.dp), Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 420.dp).padding(vertical = 10.dp),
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
    var layout by remember { mutableStateOf(io.github.karlagathon.signumpdf.data.Prefs.barLayout145("scan160", SCAN_TOOLS160)) }
    fun store(next: List<Pair<String, Boolean>>) { layout = next; io.github.karlagathon.signumpdf.data.Prefs.setBarLayout145("scan160", next) }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth(.96f).clip(RoundedCornerShape(24.dp)).background(c.surface).padding(14.dp).testTag("scan149_editor")) {
            Text(stringResource(R.string.d149_edit_tools), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.d149_edit_hint), color = c.text2, fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
            Column(Modifier.weight(1f, fill = false).heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                DragList149(layout.mapNotNull { (id, on) -> labels[id]?.let { DragRow149(id, it.first, it.second, on) } },
                    onMove = { from, to -> store(DragOrder149.move(layout.filter { it.first in labels }, from, to)) },
                    onToggle = { id -> store(layout.map { if (it.first == id) id to !it.second else it }) },
                    tagPrefix = "scan149_editor", surface = c.surface2, text = c.text, muted = c.text2)
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).border(2.dp, Gold149, RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button) { io.github.karlagathon.signumpdf.data.Prefs.setBarLayout145("scan160", null)
                        layout = io.github.karlagathon.signumpdf.data.Prefs.barLayout145("scan160", SCAN_TOOLS160) }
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
