package io.github.karlagathon.signumpdf.ui.home

import androidx.compose.material.icons.outlined.Handyman
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.activity.compose.BackHandler
import io.github.karlagathon.signumpdf.ui.components.CategoryRow
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.ToolKind
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.MenuEntry
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SMenu
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Share
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.ui.components.V2
import io.github.karlagathon.signumpdf.ui.components.V2Action
import io.github.karlagathon.signumpdf.ui.components.V2Chip
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

/** A PDF on the device. */
data class DevFile(val uri: Uri, val path: String, val name: String, val size: Long, val modified: Long, val mime: String = "application/pdf") {
    val folder: String get() = File(path).parentFile?.name.orEmpty()
}

object DeviceFiles {
    /** All PDFs Android's media index knows (every file with "All files" access). */
    fun pdfs(ctx: Context): List<DevFile> = runCatching {
        val base = MediaStore.Files.getContentUri("external")
        val proj = arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.DATA, MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE, MediaStore.Files.FileColumns.DATE_MODIFIED)
        val out = ArrayList<DevFile>()
        ctx.contentResolver.query(base, proj, "${MediaStore.Files.FileColumns.MIME_TYPE}=?", arrayOf("application/pdf"), null)?.use { c ->
            while (c.moveToNext()) {
                val path = c.getString(1) ?: continue
                if (!File(path).exists()) continue
                out += DevFile(ContentUris.withAppendedId(base, c.getLong(0)), path, c.getString(2) ?: File(path).name, c.getLong(3), c.getLong(4) * 1000)
            }
        }
        out
    }.getOrDefault(emptyList())

    fun images(ctx: Context): List<Uri> = runCatching {
        val base = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val out = ArrayList<Uri>()
        ctx.contentResolver.query(base, arrayOf(MediaStore.Images.Media._ID), null, null, "${MediaStore.Images.Media.DATE_ADDED} DESC")?.use { c ->
            while (c.moveToNext() && out.size < 600) out += ContentUris.withAppendedId(base, c.getLong(0))
        }
        out
    }.getOrDefault(emptyList())

    /** Signum's own folder for scans and new folders: Documents/Signum. */
    fun home(): File = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "Signum")

    fun rescan(ctx: Context, vararg paths: String) = MediaScannerConnection.scanFile(ctx, paths, null, null)

    private val thumbs = LruCache<String, Bitmap>(60)
    fun thumb(path: String, w: Int): Bitmap? {
        thumbs.get(path)?.let { return it }
        val b = runCatching {
            PageRenderer(File(path)).use { r ->
                val g = io.github.karlagathon.signumpdf.pdf.PdfEngine.geoms(File(path)).firstOrNull() ?: return@use null
                r.renderBlocking(0, w, (w * g.height / g.width).toInt().coerceAtLeast(1))
            }
        }.getOrNull() ?: return null
        thumbs.put(path, b); return b
    }
}

private enum class FilesTab { DEVICE, FOLDERS, FAVORITES, TRASH, PHOTOS }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FilesScreen() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val local = remember { io.github.karlagathon.signumpdf.io.LocalDocuments(File(ctx.filesDir, "documents")) }
    var tab by remember { mutableStateOf(FilesTab.DEVICE) }
    // 1.4.0 item 17: one sort + filter state instead of the Date/Name/Size text menu
    var filter by remember { mutableStateOf(FilesFilter()) }
    var filterSheet by remember { mutableStateOf(false) }
    var others by remember { mutableStateOf<List<DevFile>>(emptyList()) }
    var flagTick by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf<String?>(null) }
    var files by remember { mutableStateOf<List<DevFile>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var allowed by remember { mutableStateOf(FileIO.allFiles()) }
    var selecting by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<DevFile>() }
    var newFolder by remember { mutableStateOf(false) }
    var processUris by remember { mutableStateOf<List<android.net.Uri>?>(null) }
    // 1.4.6 item 3: a file to show — its folder opens, the list scrolls to it and it glows gold for a few seconds
    var reveal by remember { mutableStateOf<String?>(null) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    var folderActions by remember { mutableStateOf<File?>(null) }
    var renameFolder by remember { mutableStateOf<File?>(null) }
    var deleteFolder by remember { mutableStateOf<File?>(null) }
    var privateFolders by remember { mutableStateOf<List<File>>(emptyList()) }
    var renameT by remember { mutableStateOf<DevFile?>(null) }
    var moveT by remember { mutableStateOf<List<DevFile>?>(null) }
    var deleteT by remember { mutableStateOf<List<DevFile>?>(null) }
    LifecycleResumeEffect(Unit) { allowed = FileIO.allFiles(); reload++; onPauseOrDispose { } }
    LaunchedEffect(reload, allowed) {
        val (folders, documents) = withContext(Dispatchers.IO) {
            val folders = local.folders()
            val private = folders.flatMap { it.listFiles().orEmpty().toList() }.filter { it.isFile && it.extension.equals("pdf", true) }
                .map { DevFile(Uri.fromFile(it), it.absolutePath, it.name, it.length(), it.lastModified()) }
            folders to (private + if (allowed) DeviceFiles.pdfs(ctx) else emptyList())
        }
        privateFolders = folders
        files = documents
    }
    LaunchedEffect(reload, allowed, filter.kind) {
        others = if (filter.kind == FKind.PDF) emptyList() else withContext(Dispatchers.IO) { mediaFiles(ctx, filter.kind) }
    }
    // the "special" PDF filters need each PDF opened once; done in the background, the list fills in as it goes
    LaunchedEffect(filter.special.isNotEmpty(), files) {
        if (filter.special.isEmpty()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            files.forEachIndexed { i, f -> if (PdfFlagCache.peek(f) == null) { PdfFlagCache.read(f); if (i % 8 == 7) flagTick++ } }
        }
        flagTick++
    }
    val browse = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> u?.let { App.openDocument(it) { s -> App.go(Screen.Workspace(s.id, WsMode.EDIT)) } } }

    var htmlOpen by remember { mutableStateOf<Uri?>(null) }
    fun open(f: DevFile) {
        val openWorkspace: (io.github.karlagathon.signumpdf.data.DocumentSession) -> Unit = { App.go(Screen.Workspace(it.id, WsMode.EDIT)) }
        when (kindOf(f.mime)) {
            FKind.IMAGES -> { App.go(Screen.ImagesToPdf(listOf(f.uri))); return }
            FKind.WEB -> { htmlOpen = f.uri; return }
            FKind.WORD, FKind.EXCEL, FKind.POWERPOINT, FKind.TEXT -> {
                App.launchBusy(App.str(R.string.converting)) {
                    val out = File(App.appCtx.cacheDir, "tmp/files_${System.nanoTime()}.pdf").also { it.parentFile?.mkdirs() }
                    val report = withContext(Dispatchers.IO) {
                        val src = File(App.appCtx.cacheDir, "tmp/files_src_${System.nanoTime()}_" + f.name)
                        runCatching {
                            ctx.contentResolver.openInputStream(f.uri)!!.use { input -> src.outputStream().use { input.copyTo(it) } }
                            if (kindOf(f.mime) == FKind.TEXT) { io.github.karlagathon.signumpdf.pdf.PdfTools.textToPdf(src.readText(), out); null }
                            else io.github.karlagathon.signumpdf.office.OfficeConvert.toPdf(src, out)
                        }.also { src.delete() }
                    }
                    report.onFailure { out.delete(); App.toast(App.str(R.string.err_convert)); return@launchBusy }
                    App.openFile(out, FileIO.baseName(f.name) + ".pdf", openWorkspace)
                    report.getOrNull()?.let { App.info = io.github.karlagathon.signumpdf.ui.tools.officeReport(it) }
                }
                return
            }
            else -> {}
        }
        if (f.uri.scheme == "file") App.openDocument(FileIO.openUri(ctx, File(f.path)), openWorkspace)
        else App.openDocument(f.uri, openWorkspace)
    }
    fun share(list: List<DevFile>) = runCatching {
        val uris = ArrayList(list.map { FileIO.shareUri(ctx, File(it.path)) })
        val i = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0]) else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        ctx.startActivity(Intent.createChooser(i.setType("application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
    }.onFailure { App.toast(App.str(R.string.err_read)) }
    fun isFav(f: DevFile) = Prefs.favorites.contains(f.path)

    fun changeTab(next: FilesTab) {
        tab = next
        folder = null
        selecting = false
        selected.clear()
    }
    BackHandler(enabled = selecting || folder != null || tab == FilesTab.PHOTOS || tab == FilesTab.TRASH) {
        if (selecting) { selecting = false; selected.clear() }
        else if (folder != null) folder = null
        else changeTab(FilesTab.DEVICE)
    }
    Column(Modifier.fillMaxSize().testTag("filesScreen")) {
        if (tab == FilesTab.PHOTOS) { PhotosGrid(); return@Column }
        // 1.4.0 item 16 (owner: "a bare checkbox icon is unclear"): search, then four labelled colour buttons
        STextField(query, { query = it }, stringResource(R.string.search), Modifier.fillMaxWidth().padding(horizontal = Dims.margin))
        Row(Modifier.fillMaxWidth().padding(horizontal = Dims.margin).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // 1.4.5 item 40 (owner: "no colours — gold, black, white"): every button the same calm style
            GoldAction145(Icons.Outlined.CheckBox, stringResource(R.string.files_select_many), selecting,
                Modifier.weight(1f).testTag("files_select")) { selecting = !selecting; if (!selecting) selected.clear() }
            GoldAction145(Icons.Outlined.CreateNewFolder, stringResource(R.string.files_new_folder), false, Modifier.weight(1f)) { newFolder = true }
            Box(Modifier.weight(1f)) {
                GoldAction145(Icons.Outlined.Sort, stringResource(R.string.files_sort), false, Modifier.fillMaxWidth().testTag("files_sort")) { filterSheet = true }
                if (filter.active > 0) Text(filter.active.toString(), color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).clip(androidx.compose.foundation.shape.CircleShape).background(V2.Gold)
                        .padding(horizontal = 6.dp, vertical = 1.dp))
            }
            Box(Modifier.weight(1f)) {
                var sources by remember { mutableStateOf(false) }
                GoldAction145(Icons.Outlined.FolderOpen, stringResource(R.string.files_sources), false, Modifier.fillMaxWidth()) { sources = true }
                SMenu(sources, { sources = false }, buildList {
                    add(MenuEntry(App.str(R.string.files_browse)) { browse.launch(arrayOf("application/pdf")) })
                    add(MenuEntry(App.str(R.string.files_photos)) { changeTab(FilesTab.PHOTOS) })
                    if (!allowed) add(MenuEntry(App.str(R.string.perm_allow)) { runCatching { ctx.startActivity(Perms.allFilesIntent(ctx)) } })
                })
            }
        }
        // beta.26 (redesign 1.3 F1): one segmented control instead of three buttons
        Row(Modifier.fillMaxWidth().padding(horizontal = Dims.margin, vertical = 8.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp))
            .background(c.surface).padding(4.dp)) {
            listOf(FilesTab.DEVICE to R.string.files_all_tabs, FilesTab.FOLDERS to R.string.files_folders_tab, FilesTab.FAVORITES to R.string.files_favorites,
                FilesTab.TRASH to R.string.trash_tab)
                .forEach { (t, l) ->
                    val on = tab == t
                    Box(Modifier.weight(1f).heightIn(min = 42.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                        .background(if (on) V2.Gold else Color.Transparent).selectable(selected = on, role = androidx.compose.ui.semantics.Role.Tab) { changeTab(t) }
                        .testTag("files_tab_${t.name.lowercase()}"), contentAlignment = Alignment.Center) {
                        Text(stringResource(l), color = if (on) Color(0xFF111111) else c.text, style = MaterialTheme.typography.titleSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
        }
        // 1.3.8: Trash — restore within 30 days, then removed by itself
        if (tab == FilesTab.TRASH) { TrashList(Modifier.weight(1f)) { reload++ }; return@Column }
        // folders
        val folders = (privateFolders.map { it.name } + files.map { it.folder }).filter { it.isNotEmpty() }.distinct()
        if (folder != null) Row(Modifier.fillMaxWidth().padding(horizontal = Dims.margin), verticalAlignment = Alignment.CenterVertically) {
            SButton(stringResource(R.string.back), { folder = null }, outlined = false)
            Text(folder.orEmpty(), color = c.text, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
            privateFolders.firstOrNull { it.name == folder }?.let { active ->
                SButton(stringResource(R.string.more), { folderActions = active }, outlined = false)
            }
        }
        if (selecting) Column(Modifier.fillMaxWidth().padding(horizontal = Dims.margin, vertical = 6.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
            .background(c.surface).padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.n_selected, selected.size), color = V2.Gold, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { selecting = false; selected.clear() }) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text) }
            }
            if (selected.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // 1.4.6 item 10: gold / black / white only; "Process all" → "Obradi" with its options right here
                GoldAction145(Icons.Outlined.Share, stringResource(R.string.share), false, Modifier.weight(1f)) { share(selected.toList()) }
                GoldAction145(Icons.Outlined.DriveFileMove, stringResource(R.string.files_move), false, Modifier.weight(1f)) { moveT = selected.toList() }
                GoldAction145(androidx.compose.material.icons.Icons.Outlined.Handyman, stringResource(R.string.f146_process), true, Modifier.weight(1f).testTag("files_process146")) {
                    processUris = selected.filter { it.mime == "application/pdf" }.map { it.uri } }
                GoldAction145(Icons.Outlined.Delete, stringResource(R.string.files_to_trash), false, Modifier.weight(1f)) { deleteT = selected.toList() }
            }
        }
        // active filters as removable chips above the list
        if (filter.active > 0) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Dims.margin, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (filter.kind != FKind.PDF) V2Chip(kindLabel(filter.kind) + "  ✕", true, filter.kind.tint) { filter = filter.copy(kind = FKind.PDF) }
            filter.sources.forEach { src -> V2Chip(sourceLabel(src) + "  ✕", true) { filter = filter.copy(sources = filter.sources - src) } }
            if (filter.days >= 0) V2Chip(daysLabel(filter.days) + "  ✕", true) { filter = filter.copy(days = -1) }
            filter.special.forEach { sp -> V2Chip(specialLabel(sp) + "  ✕", true, V2.Blue) { filter = filter.copy(special = filter.special - sp) } }
        }
        val now = System.currentTimeMillis()
        val ticked = flagTick   // re-filter as the background PDF check fills in
        val pool = when (filter.kind) { FKind.PDF -> files; FKind.ALL -> files + others; else -> others }
        val shown = filter.order(pool.filter { f -> (tab != FilesTab.FAVORITES || isFav(f)) && (folder == null || f.folder == folder) &&
            (query.isBlank() || f.name.contains(query, true)) && ticked >= 0 && filter.matches(f, now) { PdfFlagCache.peek(it) } })
        androidx.compose.runtime.LaunchedEffect(App.filesReveal, files) {
            val want = App.filesReveal ?: return@LaunchedEffect
            val hit = files.firstOrNull { it.path == want } ?: return@LaunchedEffect
            tab = FilesTab.FOLDERS; folder = hit.folder; query = ""; filter = FilesFilter()
            reveal = want; App.filesReveal = null
            kotlinx.coroutines.delay(150)
            val idx = filter.order(files.filter { it.folder == hit.folder }).indexOfFirst { it.path == want }
            if (idx >= 0) runCatching { listState.animateScrollToItem(idx) }
            kotlinx.coroutines.delay(4000); reveal = null
        }
        if (shown.isEmpty() && (tab != FilesTab.FOLDERS || folder != null)) Text(stringResource(R.string.files_empty), color = c.muted, modifier = Modifier.padding(Dims.margin))
        LazyColumn(Modifier.weight(1f), state = listState) {
            if (folder == null && tab == FilesTab.FOLDERS) {
                items(folders.filter { it.contains(query, true) }, key = { "folder_" + it }) { name ->
                    CategoryRow(Icons.Outlined.FolderOpen, name, modifier = Modifier.padding(horizontal = Dims.margin, vertical = 3.dp)) { folder = name }
                }
            }
            items(if (tab == FilesTab.FOLDERS && folder == null) emptyList() else shown, key = { it.path }) { f ->
                var menu by remember { mutableStateOf(false) }
                val sel = f in selected
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Dims.margin - 6.dp, vertical = 3.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                        .background(if (sel || reveal == f.path) c.accent.copy(alpha = 0.28f) else c.surface)
                        .border(if (sel || reveal == f.path) 2.dp else 0.dp, if (sel || reveal == f.path) V2.Gold else Color.Transparent, androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                        .combinedClickable(onClick = { if (selecting) { if (sel) selected.remove(f) else selected.add(f) } else open(f) },
                            onLongClick = { selecting = true; if (sel) selected.remove(f) else selected.add(f) })
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selecting) {
                        Box(Modifier.padding(end = 10.dp).size(30.dp).clip(androidx.compose.foundation.shape.CircleShape)
                            .background(if (sel) V2.Gold else Color.Transparent)
                            .border(2.5.dp, if (sel) V2.Gold else c.muted, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                            if (sel) Icon(Icons.Outlined.Check, null, tint = Color.Black, modifier = Modifier.size(20.dp))
                        }
                    }
                    var th by remember(f.path) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(f.path) { if (f.mime == "application/pdf") th = withContext(Dispatchers.IO) { DeviceFiles.thumb(f.path, 120) } }
                    Box(Modifier.width(52.dp).height(68.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                        .border(1.dp, c.separator, androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                        th?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                        if (f.mime != "application/pdf") kindOf(f.mime).let { k -> Text(kindLabel(k).take(4).uppercase(), color = Color.White, fontSize = 11.sp,
                            fontWeight = FontWeight.Bold, modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(5.dp)).background(k.tint).padding(horizontal = 5.dp, vertical = 2.dp)) }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (f.mime == "application/pdf") f.name.removeSuffix(".pdf") else f.name, color = c.text, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(DateFormat.getDateInstance(DateFormat.SHORT).format(Date(f.modified)),
                            FileIO.human(f.size), f.folder.takeIf { folder -> folder.isNotBlank() && folder.any { it.isLetter() } }).joinToString(" · "), color = c.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    IconButton(onClick = { Prefs.toggleFavorite(f.path) }) {
                        Icon(if (isFav(f)) Icons.Outlined.Star else Icons.Outlined.StarBorder, stringResource(R.string.favorite), tint = if (isFav(f)) c.accent else c.muted)
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_actions), tint = c.text) }
                        SMenu(menu, { menu = false }, listOf(
                            MenuEntry(App.str(R.string.t_open)) { open(f) },
                            MenuEntry(App.str(R.string.rename)) { renameT = f },
                            MenuEntry(App.str(R.string.share)) { share(listOf(f)) },
                            MenuEntry(App.str(R.string.t_print)) { QuickPrint.printUri(f.uri) },
                            MenuEntry(App.str(R.string.files_move)) { moveT = listOf(f) },
                            MenuEntry(App.str(R.string.delete)) { deleteT = listOf(f) },
                        ))
                    }
                }
            }
        }
    }

    processUris?.takeIf { it.isNotEmpty() }?.let { u -> ProcessSheet146(u) { processUris = null; selecting = false; selected.clear() } }
    if (newFolder) {
        var n by remember { mutableStateOf("") }
        SignumDialog(stringResource(R.string.files_new_folder), { newFolder = false }, stringResource(R.string.ok), {
            runCatching { local.createFolder(n) }.onSuccess {
                folder = it.name
                App.toast(App.str(R.string.files_folder_made, it.name))
                reload++
                newFolder = false
            }.onFailure { App.toast(App.str(R.string.err_io)) }
        }, confirmEnabled = n.isNotBlank()) { STextField(n, { n = it }, stringResource(R.string.name)) }
    }
    folderActions?.let { target ->
        SignumDialog(target.name, { folderActions = null }) {
            SButton(stringResource(R.string.rename), { folderActions = null; renameFolder = target }, Modifier.fillMaxWidth())
            SButton(stringResource(R.string.delete), { folderActions = null; deleteFolder = target }, Modifier.fillMaxWidth())
        }
    }
    renameFolder?.let { target ->
        var name by remember(target) { mutableStateOf(target.name) }
        SignumDialog(stringResource(R.string.rename), { renameFolder = null }, stringResource(R.string.ok), {
            runCatching { local.renameFolder(target, name) }.onSuccess { renamed ->
                renamed.listFiles().orEmpty().forEach { Prefs.moveFavorite(File(target, it.name).absolutePath, it.absolutePath) }
                folder = renamed.name
                renameFolder = null
                reload++
            }.onFailure { App.toast(App.str(R.string.err_io)) }
        }, confirmEnabled = name.isNotBlank() && name != target.name) { STextField(name, { name = it }, stringResource(R.string.name)) }
    }
    deleteFolder?.let { target ->
        SignumDialog(stringResource(R.string.delete), { deleteFolder = null }, stringResource(R.string.delete), {
            runCatching { local.deleteFolder(target) }.onSuccess {
                folder = null
                deleteFolder = null
                reload++
            }.onFailure { App.toast(App.str(R.string.err_io)) }
        }) { Text(stringResource(R.string.files_delete_empty_folder, target.name), color = c.text) }
    }
    renameT?.let { f ->
        var n by remember(f) { mutableStateOf(f.name.removeSuffix(".pdf")) }
        SignumDialog(stringResource(R.string.rename), { renameT = null }, stringResource(R.string.ok), {
            val src = File(f.path); val dst = File(src.parentFile, FileIO.sanitize(n).removeSuffix(".pdf") + ".pdf")
            if (!dst.exists() && runCatching { src.renameTo(dst) }.getOrDefault(false)) { DeviceFiles.rescan(ctx, src.absolutePath, dst.absolutePath); Prefs.moveFavorite(src.absolutePath, dst.absolutePath) } else App.toast(App.str(R.string.rename_unsupported))
            renameT = null; reload++
        }) { STextField(n, { n = it }, stringResource(R.string.file_name)) }
    }
    moveT?.let { list ->
        val targets = (privateFolders + listOf(DeviceFiles.home()) + (DeviceFiles.home().listFiles()?.filter { it.isDirectory }.orEmpty()) +
            listOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))).distinct()
        SignumDialog(stringResource(R.string.files_move), { moveT = null }) {
            targets.forEach { t ->
                Row(Modifier.fillMaxWidth().combinedClickable(onClick = {
                    t.mkdirs(); var fails = 0
                    list.forEach { f -> val src = File(f.path); val dst = File(t, src.name)
                        if (src.absolutePath != dst.absolutePath && !dst.exists() && runCatching { src.renameTo(dst) || (src.copyTo(dst, false).exists() && src.delete()) }.getOrDefault(false)) { DeviceFiles.rescan(ctx, src.absolutePath, dst.absolutePath); Prefs.moveFavorite(src.absolutePath, dst.absolutePath) } else fails++ }
                    if (fails > 0) App.toast(App.str(R.string.err_io))
                    moveT = null; selected.clear(); reload++
                }).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.FolderOpen, null, tint = c.text); Spacer(Modifier.width(10.dp))
                    Text(t.absolutePath.substringAfter("/0/"), color = c.text)
                }
            }
        }
    }
    if (filterSheet) FilesFilterSheet(filter, count = { cand ->
        val base = when (cand.kind) { FKind.PDF -> files; FKind.ALL -> files + others; else -> if (cand.kind == filter.kind) others else null }
        if (base == null) null else {
            if (cand.special.isNotEmpty() && base.any { PdfFlagCache.peek(it) == null }) null
            else base.count { cand.matches(it, System.currentTimeMillis()) { f -> PdfFlagCache.peek(f) } }
        }
    }, onDismiss = { filterSheet = false }) { filter = it; filterSheet = false }
    htmlOpen?.let { u -> io.github.karlagathon.signumpdf.ui.tools.HtmlPrintDialog(u) { htmlOpen = null } }
    deleteT?.let { list ->
        // 1.3.8: Delete moves to the trash (30 days to restore) instead of removing the file at once
        TrashConfirmDialog(list.map { it.name }, { deleteT = null }) {
            TrashUi.moveToTrash(list.map { it.path }) { reload++ }
            deleteT = null; selected.clear(); selecting = false
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotosGrid() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val photos by produceState(emptyList<Uri>()) { value = withContext(Dispatchers.IO) { DeviceFiles.images(ctx) } }
    val picked = remember { mutableStateListOf<Uri>() }
    Column(Modifier.fillMaxSize()) {
        if (!Perms.photos(ctx)) Text(stringResource(R.string.files_need_photos), color = c.text2, modifier = Modifier.padding(Dims.margin))
        if (picked.isNotEmpty()) SButton(stringResource(R.string.files_photos_to_pdf, picked.size), { App.go(Screen.ImagesToPdf(picked.toList())); picked.clear() }, Modifier.fillMaxWidth().padding(horizontal = Dims.margin))
        LazyVerticalGrid(GridCells.Adaptive(100.dp), Modifier.weight(1f).padding(4.dp)) {
            items(photos) { u ->
                var bmp by remember(u) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(u) {
                    bmp = withContext(Dispatchers.IO) { runCatching { if (android.os.Build.VERSION.SDK_INT >= 29) ctx.contentResolver.loadThumbnail(u, android.util.Size(240, 240), null) else ctx.contentResolver.openInputStream(u)?.use { android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = 8 }) } }.getOrNull() }
                }
                val sel = u in picked
                Box(Modifier.padding(2.dp).aspectRatio(1f).border(if (sel) 3.dp else 0.dp, c.accent, RoundedCornerShape(4.dp))
                    .combinedClickable(onClick = { if (sel) picked.remove(u) else picked.add(u) })) {
                    bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    if (sel) Text("${picked.indexOf(u) + 1}", color = Color.White, modifier = Modifier.align(Alignment.TopEnd).background(c.accent).padding(horizontal = 6.dp))
                }
            }
        }
    }
}


/** 1.4.5 item 40: dark tile, thin gold frame, gold icon, white word (gold fill when switched on) */
@androidx.compose.runtime.Composable
internal fun GoldAction145(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
    Column(modifier.clip(shape).background(if (on) V2.Gold else c.surface)
        .border(1.dp, if (on) V2.Gold else Color(0xFF3C3624), shape)
        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).heightIn(min = 74.dp).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = if (on) Color(0xFF141414) else V2.Gold, modifier = Modifier.size(26.dp))
        androidx.compose.foundation.layout.Spacer(Modifier.size(4.dp))
        io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(label, if (on) Color(0xFF141414) else c.text, maxSp = 13.5f, minSp = 10f)
    }
}
