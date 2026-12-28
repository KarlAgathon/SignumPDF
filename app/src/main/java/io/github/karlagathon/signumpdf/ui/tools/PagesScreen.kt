package io.github.karlagathon.signumpdf.ui.tools

import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.ScreenColumn
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.components.ToolButton
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PagesScreen(sessionId: String) {
    val s = Sessions.get(sessionId)
    if (s == null) { LaunchedEffect(Unit) { App.back() }; return }
    val c = LocalSignum.current
    val scope = rememberCoroutineScope()
    val sel = remember { mutableStateListOf<Int>() }
    var confirmDelete by remember { mutableStateOf(false) }
    var splitDialog by remember { mutableStateOf(false) }
    var cropDialog by remember { mutableStateOf(false) }
    var cropMm by remember { mutableStateOf(listOf("10", "10", "10", "10")) }
    var splitSpec by remember { mutableStateOf("") }
    // 1.3.7 beta.5 (redesign 1.11): split by ranges / every N / selected, drag to reorder
    var splitMode by remember { mutableStateOf(0) } // 0 each, 1 ranges, 2 every N, 3 selected
    var splitEvery by remember { mutableStateOf("2") }
    var addMenu by remember { mutableStateOf(false) }
    val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    var dragFrom by remember { mutableStateOf(-1) }
    var dragOffset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var dragStart by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var dragTarget by remember { mutableStateOf(-1) }
    val n = s.geoms.size
    fun splitGroups(): List<List<Int>>? = when (splitMode) {
        0 -> (0 until n).map { listOf(it) }
        1 -> PdfTools.parseRanges(splitSpec, n)?.let { flat -> splitSpec.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
            .map { part -> PdfTools.parseRanges(part, n) ?: return@let null }.map { it.flatten() } }
        2 -> splitEvery.trim().toIntOrNull()?.takeIf { it in 1..n }?.let { k -> (0 until n).chunked(k) }
        else -> sel.sorted().takeIf { it.isNotEmpty() }?.let { listOf(it) }
    }
    val thumbPx = with(LocalDensity.current) { 140.dp.toPx().toInt() }
    var pendingExtract by remember { mutableStateOf<File?>(null) }

    fun leave() {
        val below = App.stack.getOrNull(App.stack.size - 2)
        if (below is Screen.Workspace && below.sessionId == s.id) App.back() else App.replace(Screen.Workspace(s.id, WsMode.VIEW))
    }
    BackHandler { leave() }

    fun op(block: (File, File) -> Unit, after: () -> Unit = {}) {
        App.launchBusy(App.str(R.string.applying)) { s.commitPages(App.appCtx, block); after() }
    }

    val insertPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        App.launchBusy(App.str(R.string.applying)) {
            val (f, _) = copyTemp(uri)
            val at = (sel.maxOrNull() ?: (n - 1)) + 1
            try {
                withContext(Dispatchers.IO) {
                    if (PdfEngine.info(f).encrypted) throw io.github.karlagathon.signumpdf.data.ProtectionUnavailable()
                }
                s.commitPages(App.appCtx) { a, b -> PdfTools.insertFrom(a, f, b, at) } } finally { f.delete() }
            sel.clear()
        }
    }
    val saveExtract = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val f = pendingExtract ?: return@rememberLauncherForActivityResult
        if (uri != null) App.launchBusy(App.str(R.string.saving)) {
            try {
                s.requireReadableOutput()
                s.requireAccess(io.github.karlagathon.signumpdf.data.DocumentAccess.COPY)
                withContext(Dispatchers.IO) { FileIO.writeToUri(App.appCtx, f, uri) }
                App.toast(App.str(R.string.saved))
            } finally { f.delete() }
        } else f.delete()
        pendingExtract = null
    }
    val splitTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        tree ?: return@rememberLauncherForActivityResult
        val groups = splitGroups()
        if (groups == null) { App.toast(App.str(R.string.bad_range)); return@rememberLauncherForActivityResult }
        App.launchBusy(App.str(R.string.splitting)) {
            var ok = 0
            val base = FileIO.baseName(s.name)
            s.requireAccess(io.github.karlagathon.signumpdf.data.DocumentAccess.COPY)
            val snapshot = s.exportCurrent(App.appCtx, true)
            try { groups.forEachIndexed { i, g ->
                App.busy = App.busy?.copy(fraction = i.toFloat() / groups.size)
                val f = File(App.appCtx.cacheDir, "tmp/split_${System.nanoTime()}.pdf").apply { parentFile?.mkdirs() }
                withContext(Dispatchers.IO) {
                    PdfTools.extract(snapshot, f, g)
                    val label = if (g.size == 1) "${g[0] + 1}" else "${g.first() + 1}-${g.last() + 1}"
                    if (writeIntoTree(tree, "$base-p$label.pdf", f)) ok++
                    f.delete()
                }
            }
            } finally { snapshot.delete() }
            App.toast(App.str(R.string.split_done, ok, groups.size))
        }
    }

    ScreenColumn {
        SignumTopBar(stringResource(R.string.v183_arrange) + " · " + s.name, onBack = { leave() }) {
            IconButton(onClick = { scope.launch { sel.clear(); s.undo() } }, enabled = s.canUndo) { Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), tint = if (s.canUndo) c.text else c.muted) }
            IconButton(onClick = { scope.launch { sel.clear(); s.redo() } }, enabled = s.canRedo) { Icon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo), tint = if (s.canRedo) c.text else c.muted) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (sel.isEmpty()) stringResource(R.string.pages_drag_hint) else stringResource(R.string.n_selected, sel.size),
                color = if (sel.isEmpty()) c.text2 else c.text, modifier = Modifier.weight(1f))
            io.github.karlagathon.signumpdf.ui.scan.SaveChip(stringResource(R.string.select_all), sel.size == n, tag = "pages_all") {
                sel.clear(); sel.addAll(0 until n) }
            if (sel.isNotEmpty()) io.github.karlagathon.signumpdf.ui.scan.SaveChip(stringResource(R.string.select_none), false, tag = "pages_clear") { sel.clear() }
        }
        val gold = androidx.compose.ui.graphics.Color(0xFFC7AA72)
        fun itemAt(p: androidx.compose.ui.geometry.Offset): Int = grid.layoutInfo.visibleItemsInfo.firstOrNull { it2 ->
            p.x >= it2.offset.x && p.x <= it2.offset.x + it2.size.width && p.y >= it2.offset.y && p.y <= it2.offset.y + it2.size.height
        }?.index ?: -1
        LazyVerticalGrid(GridCells.Adaptive(108.dp), Modifier.weight(1f).padding(horizontal = 10.dp).testTag("pages_grid"), state = grid,
            verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(s.geoms, key = { i, _ -> s.current.rev.name + i }) { i, g ->
                val on = i in sel
                val dragging = dragFrom == i
                val target = dragTarget == i && dragFrom >= 0 && dragFrom != i
                Column(
                    Modifier
                        .then(if (dragging) Modifier.zIndex(2f).graphicsLayer {
                            translationX = dragOffset.x; translationY = dragOffset.y; alpha = .85f; scaleX = 1.05f; scaleY = 1.05f
                        } else Modifier)
                        .clip(RoundedCornerShape(12.dp))
                        .border(if (on || target) 2.dp else 1.dp, if (on || target) gold else c.separator, RoundedCornerShape(12.dp))
                        .pointerInput(i, n) {
                            detectDragGesturesAfterLongPress(onDragStart = {
                                val info = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.index == i }
                                dragFrom = i; dragOffset = androidx.compose.ui.geometry.Offset.Zero
                                dragStart = info?.let { androidx.compose.ui.geometry.Offset(it.offset.x + it.size.width / 2f, it.offset.y + it.size.height / 2f) }
                                    ?: androidx.compose.ui.geometry.Offset.Zero
                                dragTarget = i
                            }, onDrag = { change, amount ->
                                change.consume()
                                dragOffset += amount
                                dragTarget = itemAt(dragStart + dragOffset).takeIf { it >= 0 } ?: dragTarget
                            }, onDragEnd = {
                                val from = dragFrom; val to = dragTarget
                                dragFrom = -1; dragTarget = -1; dragOffset = androidx.compose.ui.geometry.Offset.Zero
                                if (from >= 0 && to >= 0 && to != from) {
                                    val moving = if (from in sel) sel.sorted() else listOf(from)
                                    val rest = (0 until n).filter { it !in moving }
                                    val at = (rest.count { it < to } + if (to > from) 1 else 0).coerceIn(0, rest.size)
                                    val order = rest.toMutableList().apply { addAll(at, moving) }
                                    val newSel = sel.map { order.indexOf(it) }
                                    op({ a, b -> PdfTools.reorder(a, b, order) }) { sel.clear(); sel.addAll(newSel) }
                                }
                            }, onDragCancel = { dragFrom = -1; dragTarget = -1; dragOffset = androidx.compose.ui.geometry.Offset.Zero })
                        }
                        .clickable { if (on) sel.remove(i) else sel.add(i) }.semantics { selected = on }.padding(6.dp).testTag("page_$i"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        PageThumb(s.renderer, i, g, thumbPx, Modifier.fillMaxWidth().aspectRatio(g.width / g.height))
                        // select circle: gold check when chosen
                        Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(androidx.compose.foundation.shape.CircleShape)
                            .background(if (on) gold else androidx.compose.ui.graphics.Color.Black.copy(alpha = .35f))
                            .border(1.5.dp, if (on) gold else androidx.compose.ui.graphics.Color.White, androidx.compose.foundation.shape.CircleShape),
                            contentAlignment = Alignment.Center) {
                            if (on) Icon(Icons.Outlined.Check, null, tint = androidx.compose.ui.graphics.Color(0xFF1A1408), modifier = Modifier.size(15.dp))
                        }
                    }
                    Text("${i + 1}" + if (g.rotation != 0) " · ${g.rotation}°" else "", color = if (on) c.text else c.text2, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        val any = sel.isNotEmpty()
        fun rotate(deg: Int) { val t = sel.toList(); op({ a, b -> PdfTools.rotate(a, b, t, deg) }) }
        fun duplicate() {
            val order = (0 until n).flatMap { if (it in sel) listOf(it, it) else listOf(it) }
            op({ a, b -> PdfTools.reorder(a, b, order) }) { sel.clear() }
        }
        fun extract() {
            val pages = sel.sorted()
            App.launchBusy(App.str(R.string.applying)) {
                val f = File(App.appCtx.cacheDir, "tmp/extract_${System.nanoTime()}.pdf").apply { parentFile?.mkdirs() }
                s.requireAccess(io.github.karlagathon.signumpdf.data.DocumentAccess.COPY)
                val snapshot = s.exportCurrent(App.appCtx, true)
                try { withContext(Dispatchers.IO) { PdfTools.extract(snapshot, f, pages) } }
                finally { snapshot.delete() }
                pendingExtract = f
                saveExtract.launch(FileIO.baseName(s.name) + "-extract.pdf")
            }
        }
        fun shareSelected() {
            val pages = sel.sorted()
            App.launchBusy(App.str(R.string.preparing)) {
                if (s.originalInfo?.encrypted == true) { App.toast(App.str(R.string.share_encrypted_whole)); return@launchBusy }
                val copy = s.protectedCopy(App.appCtx, !io.github.karlagathon.signumpdf.data.Prefs.flattenOnSave)
                val files = withContext(Dispatchers.IO) {
                    try {
                        io.github.karlagathon.signumpdf.ui.workspace.SharePrep.prepare(copy,
                            File(App.appCtx.cacheDir, "share/${java.util.UUID.randomUUID()}"),
                            FileIO.sanitize(FileIO.baseName(s.name)).ifBlank { "document" },
                            io.github.karlagathon.signumpdf.ui.workspace.ShareFormat.PDF, pages, null, false)
                    } finally { copy.delete() }
                }
                App.activity?.startActivity(FileIO.shareIntent(App.appCtx, files, "application/pdf"))
            }
        }
        // 1.3.7 beta.5 (redesign 1.11): a floating bar for the chosen pages, otherwise the page tools
        var more165 by remember { mutableStateOf(false) }
        fun act(key: String, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, dim: Boolean = false, run: () -> Unit) =
            io.github.karlagathon.signumpdf.ui.components.BarItem157(key, icon, label, dim = dim, run = run)
        val front165 = listOf(
            act("rotate_right", Icons.Outlined.RotateRight, stringResource(R.string.rotate_right)) { rotate(90) },
            act("share", Icons.Outlined.Share, stringResource(R.string.share)) { shareSelected() },
            act("duplicate", Icons.Outlined.FilterNone, stringResource(R.string.duplicate)) { duplicate() },
            act("delete", Icons.Outlined.Delete, stringResource(R.string.delete), sel.size >= n) { confirmDelete = true },
        )
        val rest165 = listOf(
            act("rotate_left", Icons.Outlined.RotateLeft, stringResource(R.string.rotate_left)) { rotate(-90) },
            act("extract", Icons.Outlined.ContentCut, stringResource(R.string.extract)) { extract() },
            act("print", Icons.Outlined.Print, stringResource(R.string.t_print)) {
                io.github.karlagathon.signumpdf.ui.home.QuickPrint.printSessionWith(s, false, sel.sorted().takeIf { it.size < n }, 1) },
            act("crop", Icons.Outlined.Crop, stringResource(R.string.crop)) { cropDialog = true },
        )
        Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 10.dp, vertical = 8.dp)) {
            if (any && more165) Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface).testTag("pages_more165")) {
                io.github.karlagathon.signumpdf.ui.components.Grid165(rest165.size, 4, 80) { i, m ->
                    io.github.karlagathon.signumpdf.ui.components.Entry157(rest165[i], "pages_" + rest165[i].key, m, 1) }
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface)
                .border(1.dp, if (any) androidx.compose.ui.graphics.Color(0xFFC7AA72).copy(alpha = .6f) else c.separator, RoundedCornerShape(22.dp))
                .padding(4.dp).testTag(if (any) "pages_selection_bar" else "pages_tools")) {
                if (any) {
                    (front165 + act("more", Icons.Outlined.MoreHoriz, stringResource(R.string.more)) { more165 = !more165 }).forEach {
                        io.github.karlagathon.signumpdf.ui.components.Entry157(it, "pages_" + it.key, Modifier.weight(1f), 1) }
                } else {
                    ToolButton(Icons.Outlined.AddBox, stringResource(R.string.pages_add), { addMenu = true })
                    ToolButton(Icons.Outlined.CallSplit, stringResource(R.string.split), { splitMode = 0; splitDialog = true })
                    ToolButton(Icons.Outlined.FilterNone, stringResource(R.string.detect_blank_pages), {
                        val snapshot = s.current
                        App.launchBusy(App.str(R.string.loading)) {
                            val candidates = withContext(Dispatchers.IO) {
                                PdfTools.emptyPages(snapshot.rev, snapshot.overlays.map { it.page }.toSet())
                            }
                            if (s.current === snapshot) {
                                sel.clear()
                                sel.addAll(candidates)
                                App.toast(App.str(R.string.blank_candidates_count, candidates.size))
                            }
                        }
                    })
                }
            }
        }
    }

    if (confirmDelete) SignumDialog(stringResource(R.string.delete_pages), { confirmDelete = false }, stringResource(R.string.delete), {
        confirmDelete = false
        val t = sel.toList(); op({ a, b -> PdfTools.delete(a, b, t) }) { sel.clear() }
    }) { Text(stringResource(R.string.delete_pages_text, sel.size), color = c.text); Hint(stringResource(R.string.undo_available)) }

    if (cropDialog) SignumDialog(stringResource(R.string.crop), { cropDialog = false }, stringResource(R.string.apply), {
        val mm = cropMm.map { it.replace(',', '.').toFloatOrNull() }
        if (mm.any { it == null || it < 0f }) App.toast(App.str(R.string.crop_invalid))
        else {
            cropDialog = false
            val pt = mm.map { it!! * 72f / 25.4f }
            val t = sel.toList()
            op({ a, b -> PdfTools.crop(a, b, t, pt[0], pt[1], pt[2], pt[3]) })
        }
    }) {
        listOf(R.string.crop_left, R.string.crop_top, R.string.crop_right, R.string.crop_bottom).forEachIndexed { i, lab ->
            STextField(cropMm[i], { v -> cropMm = cropMm.toMutableList().also { it[i] = v } }, stringResource(lab))
        }
        Hint(stringResource(R.string.pages_crop_hint, sel.size))
    }

    if (addMenu) SignumDialog(stringResource(R.string.pages_add), { addMenu = false }) {
        io.github.karlagathon.signumpdf.ui.components.SButton(stringResource(R.string.insert_blank), {
            addMenu = false
            val at = (sel.maxOrNull() ?: (n - 1)) + 1
            val g = s.geoms.getOrNull(at - 1) ?: s.geoms.first()
            op({ a, b -> PdfTools.insertBlank(a, b, at, PDRectangle(g.width, g.height)) }) { sel.clear() }
        }, Modifier.fillMaxWidth().padding(vertical = 3.dp), icon = Icons.Outlined.AddBox)
        io.github.karlagathon.signumpdf.ui.components.SButton(stringResource(R.string.insert_pdf), {
            addMenu = false; insertPdf.launch(arrayOf("application/pdf"))
        }, Modifier.fillMaxWidth().padding(vertical = 3.dp), icon = Icons.Outlined.NoteAdd)
    }

    // 1.3.7 beta.5 (redesign 1.11): four ways to split and a preview of the files you get
    if (splitDialog) {
        val groups = splitGroups()
        SignumDialog(stringResource(R.string.split), { splitDialog = false },
            if (groups != null) stringResource(R.string.split_into, groups.size) else stringResource(R.string.choose_folder), {
            if (groups == null) App.toast(App.str(R.string.bad_range)) else { splitDialog = false; splitTree.launch(null) }
        }) {
            listOf(0 to R.string.split_each, 1 to R.string.split_ranges, 2 to R.string.split_every_n, 3 to R.string.split_selected)
                .forEach { (m, l) ->
                    io.github.karlagathon.signumpdf.ui.scan.SaveChip(stringResource(l), splitMode == m, enabled = m != 3 || sel.isNotEmpty(),
                        tag = "split_mode_$m") { splitMode = m }
                    androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
                }
            if (splitMode == 1) { STextField(splitSpec, { splitSpec = it }, stringResource(R.string.pages_range), isError = groups == null && splitSpec.isNotBlank())
                Hint(stringResource(R.string.range_hint)) }
            if (splitMode == 2) STextField(splitEvery, { splitEvery = it.filter(Char::isDigit).take(4) }, stringResource(R.string.split_n_label),
                isError = groups == null)
            if (groups != null) {
                Text(stringResource(R.string.split_you_get), color = c.text2, modifier = Modifier.padding(top = 8.dp))
                val base = FileIO.baseName(s.name)
                groups.take(6).forEach { g ->
                    val label = if (g.size == 1) "${g[0] + 1}" else "${g.first() + 1}-${g.last() + 1}"
                    Text("• $base-p$label.pdf · ${g.size}", color = c.text, modifier = Modifier.padding(top = 2.dp).testTag("split_result"))
                }
                if (groups.size > 6) Text("…", color = c.text2)
            }
        }
    }
}
