package io.github.karlagathon.signumpdf.ui.workspace

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.FlipToFront
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.HighlightAlt
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Pages
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Square
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.MarkupType
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageScan
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.StartAction
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.MenuEntry
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SMenu
import io.github.karlagathon.signumpdf.ui.components.ToolButton
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

fun newId() = UUID.randomUUID().toString().take(10)

fun hitOverlay(o: Overlay, x: Float, y: Float): Boolean {
    if (o.kind == OverlayKind.INK) {
        var i = 0
        while (i + 1 < o.points.size) { if (abs(o.points[i] - x) < 8 && abs(o.points[i + 1] - y) < 8) return true; i += 2 }
        return false
    }
    val r = Math.toRadians(-o.rotation.toDouble()); val dx = x - o.cx; val dy = y - o.cy
    val lx = dx * cos(r) - dy * sin(r); val ly = dx * sin(r) + dy * cos(r)
    return abs(lx) <= o.w / 2 + 6 && abs(ly) <= o.h / 2 + 6
}

@Composable
fun WorkspaceScreen(scr: Screen.Workspace) {
    val s = Sessions.get(scr.sessionId)
    if (s == null) { LaunchedEffect(Unit) { App.back() }; return }
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val st = remember(s) { WsState(s, scr.mode) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = s.lastPage.coerceAtMost((s.geoms.size - 1).coerceAtLeast(0)))
    var overflow by remember { mutableStateOf(false) }
    var shapeMenu by remember { mutableStateOf(false) }

    val actions = remember(st) { DocActions(st, ctx) }
    val saveAs = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { u -> u?.let { actions.saveTo(it, newCopy = true) } }
    val exportZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { u -> u?.let { actions.pendingZip?.invoke(it) } }
    val exportTxt = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { u -> u?.let { actions.pendingTxt?.invoke(it) } }
    val exportPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { u -> u?.let { actions.pendingPdf?.invoke(it) } }
    actions.saveAsLauncher = { saveAs.launch(it) }
    actions.zipLauncher = { exportZip.launch(it) }
    actions.txtLauncher = { exportTxt.launch(it) }
    actions.pdfLauncher = { exportPdf.launch(it) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u -> u?.let { actions.prepareImage(it) } }

    // start actions / safety notices
    LaunchedEffect(s) {
        when (scr.action) {
            StartAction.SIGN -> st.dialog = Dlg.SigChooser
            StartAction.OCR -> st.dialog = Dlg.Ocr
            StartAction.FORMS -> st.dialog = Dlg.Forms
            StartAction.WATERMARK -> st.dialog = Dlg.Watermark
            StartAction.NONE -> Unit
        }
    }
    LaunchedEffect(st.mode, s.info) {
        val inf = s.info ?: return@LaunchedEffect
        if (st.mode != WsMode.VIEW && !inf.canModify) { st.mode = WsMode.VIEW; st.dialog = Dlg.Restricted }
        else if (st.mode != WsMode.VIEW && inf.hasSignatures && !st.sigWarned) { st.sigWarned = true; st.dialog = Dlg.SigWarn }
        if (inf.hasXfa && st.mode != WsMode.VIEW) App.toast(App.str(R.string.xfa_warning))
    }
    LaunchedEffect(listState) { snapshotFlow { listState.firstVisibleItemIndex }.collect { s.lastPage = it } }

    fun loadScan(page: Int, then: (PageScan) -> Unit = {}) {
        val key = st.scanKey(page)
        st.scans[key]?.let { then(it); return }
        val rev = s.current.rev
        scope.launch {
            val sc = runCatching { withContext(Dispatchers.IO) { PdfEngine.scanPage(rev, page) } }.getOrNull()
            if (sc != null) { st.scans[key] = sc; if (rev == s.current.rev) then(sc) }
        }
    }
    // in edit mode show editable lines/images of visible pages
    LaunchedEffect(st.mode, s.current.rev, listState.firstVisibleItemIndex) {
        if (st.mode == WsMode.EDIT || st.mode == WsMode.ANNOTATE || st.mode == WsMode.REDACT) {
            val f = listState.firstVisibleItemIndex
            (f..(f + 2)).filter { it < s.geoms.size }.forEach { loadScan(it) }
        }
    }

    fun place(o: Overlay, page: Int, x: Float, y: Float) {
        val g = s.geoms[page]
        st.add(o.copy(page = page, cx = x.coerceIn(0f, g.width), cy = y.coerceIn(0f, g.height)))
        st.pendingPlace = null; st.tool = Tool.SELECT
    }

    fun onTap(page: Int, x: Float, y: Float) {
        st.pendingPlace?.let { place(it, page, x, y); return }
        st.pendingField?.let { t -> st.pendingField = null; actions.addField(page, x, y, t); return }
        if (st.nativeSel != null) return
        val hit = st.overlays.lastOrNull { it.page == page && hitOverlay(it, x, y) }
        when (st.mode) {
            WsMode.VIEW -> {
                st.selected = null
                loadScan(page) { sc ->
                    val l = sc.links.firstOrNull { it.bounds.contains(x, y, 2f) } ?: return@loadScan
                    if (l.pageIndex != null) scope.launch { listState.animateScrollToItem(l.pageIndex.coerceIn(0, s.geoms.size - 1)) }
                    else if (l.uri != null) st.dialog = Dlg.Link(l.uri)
                }
            }
            WsMode.EDIT, WsMode.SIGN, WsMode.ANNOTATE -> when (st.tool) {
                Tool.SELECT -> {
                    if (hit != null) { st.selected = hit.id; return }
                    st.selected = null
                    if (st.mode == WsMode.EDIT) loadScan(page) { sc ->
                        val img = sc.images.lastOrNull { it.bounds.contains(x, y) }
                        val run = sc.runs.firstOrNull { it.bounds.contains(x, y, 2f) }
                        when {
                            run != null -> st.dialog = Dlg.EditRun(page, run)
                            img != null -> st.nativeSel = NativeSel(page, img, img.bounds)
                        }
                    }
                }
                Tool.TEXT -> st.dialog = Dlg.NewText(page, x, y, null)
                Tool.RECT, Tool.ELLIPSE, Tool.LINE -> {
                    val k = when (st.tool) { Tool.RECT -> OverlayKind.RECT; Tool.ELLIPSE -> OverlayKind.ELLIPSE; else -> OverlayKind.LINE }
                    place(Overlay(newId(), k, page, x, y, 140f, if (k == OverlayKind.LINE) 16f else 90f, color = 0xFF1A237E.toInt(), strokeWidth = 2f, lockAspect = false), page, x, y)
                }
                Tool.HIGHLIGHT, Tool.UNDERLINE, Tool.STRIKE -> loadScan(page) { sc ->
                    val run = sc.runs.firstOrNull { it.bounds.contains(x, y, 2f) }
                    if (run == null) { App.toast(App.str(R.string.tap_on_text)); return@loadScan }
                    val type = when (st.tool) { Tool.HIGHLIGHT -> MarkupType.HIGHLIGHT; Tool.UNDERLINE -> MarkupType.UNDERLINE; else -> MarkupType.STRIKEOUT }
                    val color = if (type == MarkupType.HIGHLIGHT) st.markColor else 0xFFD32F2F.toInt()
                    App.launchBusy(App.str(R.string.applying)) { s.commitNative { a, b -> PdfTools.addMarkup(a, b, page, run.bounds, type, color) } }
                }
                Tool.NOTE -> st.dialog = Dlg.Note(page, x, y)
                else -> if (hit != null) st.selected = hit.id
            }
            WsMode.REDACT -> {
                if (hit != null) { st.selected = hit.id; return }
                st.selected = null
                loadScan(page) { sc ->
                    val run = sc.runs.firstOrNull { it.bounds.contains(x, y, 2f) }
                    val r = run?.bounds?.let { io.github.karlagathon.signumpdf.pdf.RectF2(it.left - 1f, it.top - 1f, it.right + 1f, it.bottom + 1f) }
                        ?: io.github.karlagathon.signumpdf.pdf.RectF2(x - 60f, y - 12f, x + 60f, y + 12f)
                    st.add(Overlay(newId(), OverlayKind.REDACT, page, (r.left + r.right) / 2, (r.top + r.bottom) / 2, r.width, r.height, color = 0xFF000000.toInt(), lockAspect = false))
                }
            }
        }
    }

    fun onLongPress(page: Int, x: Float, y: Float) {
        loadScan(page) { sc ->
            val run = sc.runs.firstOrNull { it.bounds.contains(x, y, 2f) } ?: return@loadScan
            val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
            cm?.setPrimaryClip(android.content.ClipData.newPlainText("text", run.text))
            App.toast(App.str(R.string.line_copied))
        }
    }

    val cb = PageCallbacks(
        onTap = ::onTap,
        onLongPress = ::onLongPress,
        onDoubleTap = { st.zoom = if (st.zoom > 1.2f) 1f else 2.2f },
        onInk = { page, pts ->
            if (pts.size >= 4) {
                val xs = pts.filterIndexed { i, _ -> i % 2 == 0 }; val ys = pts.filterIndexed { i, _ -> i % 2 == 1 }
                st.add(Overlay(newId(), OverlayKind.INK, page, (xs.min() + xs.max()) / 2, (ys.min() + ys.max()) / 2,
                    (xs.max() - xs.min()).coerceAtLeast(1f), (ys.max() - ys.min()).coerceAtLeast(1f), color = st.inkColor, strokeWidth = st.inkWidth, points = pts))
                st.selected = null
            }
        },
        onSelect = { st.selected = it },
        onLive = { st.live = it },
        onCommit = { st.update(it) },
        onNativeLive = { r -> st.nativeSel = st.nativeSel?.copy(bounds = r) },
    )

    BackHandler {
        when {
            st.sheet -> st.sheet = false
            st.pendingPlace != null -> { st.pendingPlace = null; st.tool = Tool.SELECT }
            st.pendingField != null -> st.pendingField = null
            st.nativeSel != null -> st.nativeSel = null
            st.selected != null -> st.selected = null
            st.tool != Tool.SELECT -> st.tool = Tool.SELECT
            else -> actions.close()
        }
    }

    Column(Modifier.fillMaxSize().background(c.background)) {
        // ---------------- top bar
        io.github.karlagathon.signumpdf.ui.components.SignumTopBar(
            title = (if (s.dirty) "• " else "") + s.name,
            onBack = { actions.close() },
        ) {
            IconButton(onClick = { scope.launch { st.selected = null; s.undo() } }, enabled = s.canUndo) {
                Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), tint = if (s.canUndo) c.text else c.muted)
            }
            IconButton(onClick = { scope.launch { st.selected = null; s.redo() } }, enabled = s.canRedo) {
                Icon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo), tint = if (s.canRedo) c.text else c.muted)
            }
            Box {
                IconButton(onClick = { overflow = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_actions), tint = c.text) }
                SMenu(overflow, { overflow = false }, listOf(
                    MenuEntry(App.str(R.string.search)) { st.dialog = Dlg.Search },
                    MenuEntry(App.str(R.string.outline)) { actions.showOutline() },
                    MenuEntry(App.str(R.string.go_to_page)) { st.dialog = Dlg.GoTo },
                    MenuEntry(App.str(R.string.doc_info)) { st.dialog = Dlg.Info },
                    MenuEntry(App.str(R.string.close_document)) { actions.close() },
                ))
            }
        }
        // ---------------- mode switch
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(WsMode.VIEW to R.string.mode_view, WsMode.EDIT to R.string.mode_edit, WsMode.ANNOTATE to R.string.annotate, WsMode.SIGN to R.string.mode_fill_sign).forEach { (m, l) ->
                SButton(stringResource(l), {
                    st.mode = m; st.tool = Tool.SELECT; st.selected = null; st.nativeSel = null; st.pendingPlace = null
                }, selected = st.mode == m, outlined = st.mode == m)
            }
        }
        HorizontalDivider(color = c.separator)

        // ---------------- document
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().background(c.surface2)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            if (ev.changes.count { it.pressed } >= 2) {
                                val z = ev.calculateZoom()
                                if (z != 1f) { st.zoom = (st.zoom * z).coerceIn(0.5f, 5f); ev.changes.forEach { it.consume() } }
                            }
                        } while (ev.changes.any { it.pressed })
                    }
                }
        ) {
            val boxW = maxWidth
            val pageW = (boxW - 16.dp) * st.zoom
            val hScroll = rememberScrollState()
            Box(Modifier.fillMaxSize().horizontalScroll(hScroll, enabled = st.zoom > 1.01f)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.width(maxOf(boxW, pageW + 16.dp)).fillMaxSize(),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    itemsIndexed(s.geoms, key = { i, _ -> s.current.rev.name + i }) { i, g ->
                        val pageOverlays = st.overlays.filter { it.page == i }
                        val ns = st.nativeSel?.takeIf { it.page == i }
                        PageView(
                            index = i, geom = g, renderer = s.renderer, widthDp = pageW, overlays = pageOverlays,
                            selectedId = st.selected, scan = st.scans[st.scanKey(i)],
                            showRuns = (st.mode == WsMode.EDIT || st.mode == WsMode.REDACT) && st.tool == Tool.SELECT,
                            inkMode = st.tool == Tool.INK, inkColor = st.inkColor, inkWidth = st.inkWidth,
                            nativeSel = ns?.let { it.img to it.bounds }, cb = cb,
                        )
                    }
                }
            }
            // page indicator
            Text(
                "${listState.firstVisibleItemIndex + 1} / ${s.geoms.size}",
                color = c.text, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(RoundedCornerShape(8.dp)).background(c.background.copy(alpha = 0.75f)).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        // ---------------- bottom panel (handle: swipe up or tap → document actions)
        Column(Modifier.fillMaxWidth().background(c.background).windowInsetsPadding(WindowInsets.navigationBars)) {
            HorizontalDivider(color = c.separator)
            Box(
                Modifier.fillMaxWidth().height(18.dp).clickable(onClickLabel = stringResource(R.string.document_actions)) { st.sheet = true }
                    .pointerInput(Unit) { detectVerticalDragGestures { ch, d -> if (d < -12f) { ch.consume(); st.sheet = true } } },
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(width = 40.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(c.muted)) }

            val sel = st.selectedOverlay()
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 4.dp).heightIn(min = 60.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    st.pendingField != null -> {
                        Text(stringResource(R.string.tap_to_place_field), color = c.text, modifier = Modifier.padding(horizontal = 12.dp))
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.pendingField = null })
                    }
                    st.pendingPlace != null -> {
                        Text(stringResource(R.string.tap_to_place), color = c.text, modifier = Modifier.padding(horizontal = 12.dp))
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.pendingPlace = null; st.tool = Tool.SELECT })
                    }
                    st.nativeSel != null -> {
                        val n = st.nativeSel!!
                        ToolButton(Icons.Outlined.Check, stringResource(R.string.apply), { actions.applyNativeImage(n, delete = false) })
                        ToolButton(Icons.Outlined.Delete, stringResource(R.string.delete), { actions.applyNativeImage(n, delete = true) })
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.nativeSel = null })
                        Text(stringResource(R.string.native_image_hint), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp))
                    }
                    sel != null -> {
                        if (sel.kind != OverlayKind.INK && sel.kind != OverlayKind.REDACT) ToolButton(Icons.Outlined.Tune, stringResource(R.string.properties), { st.dialog = Dlg.Props(sel) })
                        ToolButton(Icons.Outlined.FilterNone, stringResource(R.string.duplicate), {
                            st.add(sel.copy(id = newId(), cx = sel.cx + 12, cy = sel.cy + 12, points = sel.points.mapIndexed { i, v -> v + 12f }))
                        })
                        if (sel.kind != OverlayKind.REDACT) ToolButton(Icons.Outlined.Pages, stringResource(R.string.copy_to_pages), { st.dialog = Dlg.CopyPages(sel) })
                        ToolButton(Icons.Outlined.ContentCopy, stringResource(R.string.copy), { OverlayClipboard.item = sel; App.toast(App.str(R.string.copied)) })
                        ToolButton(Icons.Outlined.FlipToFront, stringResource(R.string.bring_front), {
                            s.setOverlays(s.current.overlays.filter { it.id != sel.id } + sel)
                        })
                        ToolButton(Icons.Outlined.FlipToBack, stringResource(R.string.send_back), {
                            s.setOverlays(listOf(sel) + s.current.overlays.filter { it.id != sel.id })
                        })
                        ToolButton(Icons.Outlined.Delete, stringResource(R.string.delete), { st.remove(sel.id) })
                        ToolButton(Icons.Outlined.Check, stringResource(R.string.done), { st.selected = null })
                    }
                    st.tool == Tool.INK -> {
                        listOf(0xFF1A237E.toInt(), 0xFF000000.toInt(), 0xFFD32F2F.toInt(), 0xFF2E7D32.toInt()).forEach { col ->
                            Box(
                                Modifier.padding(6.dp).size(36.dp).clip(RoundedCornerShape(18.dp)).background(androidx.compose.ui.graphics.Color(col))
                                    .then(if (st.inkColor == col) Modifier.padding(3.dp).background(c.background, RoundedCornerShape(18.dp)).padding(3.dp).background(androidx.compose.ui.graphics.Color(col), RoundedCornerShape(15.dp)) else Modifier)
                                    .clickable { st.inkColor = col },
                            )
                        }
                        listOf(1f, 1.6f, 3f).forEach { w ->
                            SButton("${w}pt", { st.inkWidth = w }, selected = st.inkWidth == w)
                            Spacer(Modifier.width(4.dp))
                        }
                        ToolButton(Icons.Outlined.Check, stringResource(R.string.done), { st.tool = Tool.SELECT })
                    }
                    else -> {
                        val more = @Composable { ToolButton(Icons.Outlined.MoreHoriz, stringResource(R.string.more), { st.sheet = true }) }
                        val paste = @Composable {
                            OverlayClipboard.item?.let { clip ->
                                ToolButton(Icons.Outlined.ContentPaste, stringResource(R.string.paste), {
                                    val page = listState.firstVisibleItemIndex.coerceIn(0, s.geoms.size - 1)
                                    val g = s.geoms[page]
                                    val copy = clip.copy(id = newId(), page = page, cx = g.width / 2, cy = g.height / 2, points = emptyList())
                                    if (clip.kind != OverlayKind.INK) st.add(copy)
                                })
                            }
                        }
                        when (st.mode) {
                            WsMode.VIEW -> {
                                ToolButton(Icons.Outlined.Search, stringResource(R.string.search), { st.dialog = Dlg.Search })
                                ToolButton(Icons.Outlined.NearMe, stringResource(R.string.go_to_page), { st.dialog = Dlg.GoTo })
                                ToolButton(Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.t_smart_read), { App.go(Screen.SmartRead(s.id)) })
                                ToolButton(Icons.Outlined.Print, stringResource(R.string.t_print), { actions.print() })
                                more()
                            }
                            WsMode.EDIT -> {
                                ToolButton(Icons.Outlined.TextFields, stringResource(R.string.text), { st.tool = Tool.TEXT; App.toast(App.str(R.string.tap_to_add_text)) }, selected = st.tool == Tool.TEXT)
                                ToolButton(Icons.Outlined.Image, stringResource(R.string.image), { pickImage.launch("image/*") })
                                ToolButton(Icons.Outlined.Draw, stringResource(R.string.signature), { st.dialog = Dlg.SigChooser })
                                Box {
                                    ToolButton(Icons.Outlined.Square, stringResource(R.string.shape), { shapeMenu = true }, selected = st.tool in setOf(Tool.RECT, Tool.ELLIPSE, Tool.LINE))
                                    SMenu(shapeMenu, { shapeMenu = false }, listOf(
                                        MenuEntry(App.str(R.string.rectangle)) { st.tool = Tool.RECT; App.toast(App.str(R.string.tap_to_place)) },
                                        MenuEntry(App.str(R.string.ellipse)) { st.tool = Tool.ELLIPSE; App.toast(App.str(R.string.tap_to_place)) },
                                        MenuEntry(App.str(R.string.line)) { st.tool = Tool.LINE; App.toast(App.str(R.string.tap_to_place)) },
                                    ))
                                }
                                ToolButton(Icons.Outlined.Gesture, stringResource(R.string.draw), { st.tool = Tool.INK })
                                paste(); more()
                            }
                            WsMode.ANNOTATE -> {
                                ToolButton(Icons.Outlined.HighlightAlt, stringResource(R.string.highlight), { st.tool = Tool.HIGHLIGHT }, selected = st.tool == Tool.HIGHLIGHT)
                                ToolButton(Icons.Outlined.FormatUnderlined, stringResource(R.string.underline), { st.tool = Tool.UNDERLINE }, selected = st.tool == Tool.UNDERLINE)
                                ToolButton(Icons.Outlined.FormatStrikethrough, stringResource(R.string.strikeout), { st.tool = Tool.STRIKE }, selected = st.tool == Tool.STRIKE)
                                ToolButton(Icons.Outlined.StickyNote2, stringResource(R.string.note), { st.tool = Tool.NOTE }, selected = st.tool == Tool.NOTE)
                                ToolButton(Icons.Outlined.Gesture, stringResource(R.string.draw), { st.tool = Tool.INK })
                                more()
                            }
                            WsMode.REDACT -> {
                                ToolButton(Icons.Outlined.Check, stringResource(R.string.redact_apply), { st.dialog = Dlg.RedactConfirm })
                                ToolButton(Icons.Outlined.Close, stringResource(R.string.redact_exit), { st.mode = WsMode.VIEW; st.selected = null })
                                Text(stringResource(R.string.redact_hint), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp))
                            }
                            WsMode.SIGN -> {
                                ToolButton(Icons.Outlined.Draw, stringResource(R.string.signature), { st.dialog = Dlg.SigChooser })
                                ToolButton(Icons.Outlined.TextFields, stringResource(R.string.text), { st.tool = Tool.TEXT; App.toast(App.str(R.string.tap_to_add_text)) }, selected = st.tool == Tool.TEXT)
                                ToolButton(Icons.Outlined.Event, stringResource(R.string.date), {
                                    val t = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date())
                                    val (w, h) = OverlayRender.measureText(ctx, t, 12f, false)
                                    st.pendingPlace = Overlay(newId(), OverlayKind.TEXT, 0, 0f, 0f, w, h, text = t, fontSize = 12f)
                                })
                                ToolButton(Icons.Outlined.FactCheck, stringResource(R.string.t_forms), { st.dialog = Dlg.Forms })
                                paste(); more()
                            }
                        }
                    }
                }
            }
            if (st.tool != Tool.SELECT && st.tool != Tool.INK && st.pendingPlace == null && st.selected == null) {
                Text(
                    stringResource(R.string.tool_active_hint), color = c.muted, style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = Dims.margin, vertical = 2.dp),
                )
            }
        }
    }

    if (st.sheet) ActionsSheet(st, actions)
    WorkspaceDialogs(st, actions, listState, scope)
}
