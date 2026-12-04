package io.github.karlagathon.signumpdf.ui.tools

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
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
    var splitEach by remember { mutableStateOf(true) }
    val n = s.geoms.size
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
        val groups = if (splitEach) (0 until n).map { listOf(it) } else PdfTools.parseRanges(splitSpec, n)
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
        SignumTopBar(stringResource(R.string.t_pages) + " · " + s.name, onBack = { leave() }) {
            IconButton(onClick = { scope.launch { sel.clear(); s.undo() } }, enabled = s.canUndo) { Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), tint = if (s.canUndo) c.text else c.muted) }
            IconButton(onClick = { scope.launch { sel.clear(); s.redo() } }, enabled = s.canRedo) { Icon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo), tint = if (s.canRedo) c.text else c.muted) }
        }
        Text(
            if (sel.isEmpty()) stringResource(R.string.pages_select_hint) else stringResource(R.string.n_selected, sel.size),
            color = c.text2, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyVerticalGrid(GridCells.Adaptive(118.dp), Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(s.geoms, key = { i, _ -> s.current.rev.name + i }) { i, g ->
                val on = i in sel
                Column(
                    Modifier.clip(RoundedCornerShape(10.dp)).border(if (on) 2.dp else 1.dp, if (on) c.accent else c.separator, RoundedCornerShape(10.dp))
                        .clickable { if (on) sel.remove(i) else sel.add(i) }.semantics { selected = on }.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PageThumb(s.renderer, i, g, thumbPx, Modifier.fillMaxWidth().aspectRatio(g.width / g.height))
                    Text("${i + 1}" + if (g.rotation != 0) " · ${g.rotation}°" else "", color = if (on) c.text else c.text2, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        HorizontalDivider(color = c.separator)
        val any = sel.isNotEmpty()
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.navigationBars).padding(6.dp)) {
            ToolButton(Icons.Outlined.SelectAll, stringResource(if (sel.size == n) R.string.select_none else R.string.select_all), {
                if (sel.size == n) sel.clear() else { sel.clear(); sel.addAll(0 until n) }
            })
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
            ToolButton(Icons.Outlined.RotateLeft, stringResource(R.string.rotate_left), { val t = sel.toList(); op({ a, b -> PdfTools.rotate(a, b, t, -90) }) }, enabled = any)
            ToolButton(Icons.Outlined.RotateRight, stringResource(R.string.rotate_right), { val t = sel.toList(); op({ a, b -> PdfTools.rotate(a, b, t, 90) }) }, enabled = any)
            ToolButton(Icons.Outlined.ArrowBack, stringResource(R.string.move_earlier), {
                val order = (0 until n).toMutableList()
                for (i in sel.sorted()) { val p = order.indexOf(i); if (p > 0 && order[p - 1] !in sel) { order[p] = order[p - 1]; order[p - 1] = i } }
                val newSel = sel.map { order.indexOf(it) }
                op({ a, b -> PdfTools.reorder(a, b, order) }) { sel.clear(); sel.addAll(newSel) }
            }, enabled = any)
            ToolButton(Icons.Outlined.ArrowForward, stringResource(R.string.move_later), {
                val order = (0 until n).toMutableList()
                for (i in sel.sortedDescending()) { val p = order.indexOf(i); if (p < n - 1 && order[p + 1] !in sel) { order[p] = order[p + 1]; order[p + 1] = i } }
                val newSel = sel.map { order.indexOf(it) }
                op({ a, b -> PdfTools.reorder(a, b, order) }) { sel.clear(); sel.addAll(newSel) }
            }, enabled = any)
            ToolButton(Icons.Outlined.FilterNone, stringResource(R.string.duplicate), {
                val order = (0 until n).flatMap { if (it in sel) listOf(it, it) else listOf(it) }
                op({ a, b -> PdfTools.reorder(a, b, order) }) { sel.clear() }
            }, enabled = any)
            ToolButton(Icons.Outlined.Delete, stringResource(R.string.delete), { confirmDelete = true }, enabled = any && sel.size < n)
            ToolButton(Icons.Outlined.AddBox, stringResource(R.string.insert_blank), {
                val at = (sel.maxOrNull() ?: (n - 1)) + 1
                val g = s.geoms.getOrNull(at - 1) ?: s.geoms.first()
                op({ a, b -> PdfTools.insertBlank(a, b, at, PDRectangle(g.width, g.height)) }) { sel.clear() }
            })
            ToolButton(Icons.Outlined.NoteAdd, stringResource(R.string.insert_pdf), { insertPdf.launch(arrayOf("application/pdf")) })
            ToolButton(Icons.Outlined.ContentCut, stringResource(R.string.extract), {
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
            }, enabled = any)
            ToolButton(Icons.Outlined.CallSplit, stringResource(R.string.split), { splitDialog = true })
            ToolButton(Icons.Outlined.Crop, stringResource(R.string.crop), { cropDialog = true }, enabled = any)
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

    if (splitDialog) SignumDialog(stringResource(R.string.split), { splitDialog = false }, stringResource(R.string.choose_folder), {
        splitDialog = false; splitTree.launch(null)
    }) {
        SwitchRow(stringResource(R.string.split_each), null, splitEach) { splitEach = it }
        if (!splitEach) { STextField(splitSpec, { splitSpec = it }, stringResource(R.string.pages_range)); Hint(stringResource(R.string.range_hint)) }
        Box {}
    }
}
