package io.github.karlagathon.signumpdf.ui.workspace

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.isSpecified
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.TextIncrease
import androidx.compose.material.icons.outlined.TextDecrease
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.FindReplace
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.MarkupType
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageScan
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.DocumentFonts
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.BarItem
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

/** Colour palette for pens, shapes, text and markup. */
val PALETTE = listOf(0xFF000000, 0xFF1A237E, 0xFF1565C0, 0xFF00838F, 0xFF2E7D32, 0xFFF9A825, 0xFFFFEB3B, 0xFFEF6C00, 0xFFD32F2F, 0xFFAD1457, 0xFF6A1B9A, 0xFF795548, 0xFF757575, 0xFFFFFFFF).map { it.toInt() }

/** Character under or nearest to a page point (within 30 pt), for text selection. */
fun charAt(sc: PageScan, x: Float, y: Float): Int? {
    val ch = sc.chars
    if (ch.isEmpty()) return null
    ch.indexOfFirst { it.box.contains(x, y, 1.5f) }.takeIf { it >= 0 }?.let { return it }
    // snap only along the line the finger is on: never jump to a line above or below
    var best = -1; var bd = Float.MAX_VALUE
    ch.forEachIndexed { i, c ->
        val dx = maxOf(c.box.left - x, 0f, x - c.box.right); val dy = maxOf(c.box.top - y, 0f, y - c.box.bottom)
        if (dy > (c.box.bottom - c.box.top) * 0.35f + 1f) return@forEachIndexed
        val d = dx * dx + dy * dy * 4f
        if (d < bd) { bd = d; best = i }
    }
    return if (best >= 0 && bd < 900f) best else null
}

/** Word around a character: same line, up to the word gaps. */
fun wordAt(sc: PageScan, i: Int): Pair<Int, Int> {
    val ch = sc.chars
    var a = i; var b = i
    while (a > 0 && ch[a - 1].run == ch[i].run && !ch[a].spaceBefore) a--
    while (b < ch.size - 1 && ch[b + 1].run == ch[i].run && !ch[b + 1].spaceBefore) b++
    return a to b
}

fun selectionText(sc: PageScan, sel: TextSel): String {
    val n = sel.norm(); val sb = StringBuilder()
    for (i in n.a..n.b.coerceAtMost(sc.chars.size - 1)) {
        val c = sc.chars[i]
        if (i > n.a) { if (c.run != sc.chars[i - 1].run) sb.append('\n') else if (c.spaceBefore) sb.append(' ') }
        sb.append(c.text)
    }
    return sb.toString()
}

fun selectionLines(sc: PageScan, sel: TextSel): List<io.github.karlagathon.signumpdf.pdf.RectF2> {
    val n = sel.norm()
    return sc.chars.subList(n.a, n.b.coerceAtMost(sc.chars.size - 1) + 1).groupBy { it.run }.values.map { l ->
        io.github.karlagathon.signumpdf.pdf.RectF2(l.minOf { it.box.left }, l.minOf { it.box.top }, l.maxOf { it.box.right }, l.maxOf { it.box.bottom })
    }
}

fun hitOverlay(o: Overlay, x: Float, y: Float): Boolean {
    if (o.kind == OverlayKind.INK) {
        val p = o.inkPoints(withRotation = true)
        var i = 0
        while (i + 1 < p.size) { if (abs(p[i] - x) < 10 && abs(p[i + 1] - y) < 10) return true; i += 2 }
        return false
    }
    val r = Math.toRadians(-o.rotation.toDouble()); val dx = x - o.cx; val dy = y - o.cy
    val lx = dx * cos(r) - dy * sin(r); val ly = dx * sin(r) + dy * cos(r)
    return abs(lx) <= o.w / 2 + 6 && abs(ly) <= o.h / 2 + 6
}

@Composable
fun WorkspaceScreen(scr: Screen.Workspace, st: WsState) {
    val s = Sessions.get(scr.sessionId)
    if (s == null) { LaunchedEffect(Unit) { App.back() }; return }
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val textKeyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val tabs = App.stack.filterIsInstance<Screen.Workspace>().distinctBy { it.sessionId }
    val canSwitch = !st.placingText && st.pendingPlace == null && st.pendingField == null && st.inlineEdit == null &&
        st.live == null && !st.selDragging && !st.objectGesture && App.busy == null
    val openTab = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && App.top == scr) {
            val existing = tabs.firstOrNull { Sessions.get(it.sessionId)?.sourceUri == uri }
            if (existing != null) App.focusWorkspace(existing.sessionId)
            else App.openDocument(uri) { opened -> App.go(Screen.Workspace(opened.id, WsMode.VIEW)) }
        }
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = s.lastPage.coerceAtMost((s.geoms.size - 1).coerceAtLeast(0)))
    val hScroll = rememberScrollState()
    val zoomGeo = remember(listState, hScroll) { ZoomGeo(listState, hScroll, scope) }
    var overflow by remember { mutableStateOf(false) }
    // the bottom bar always starts at its first button when what it shows changes (e.g. Remove after a tap)
    val barScroll = rememberScrollState()
    LaunchedEffect(st.annotSel, st.nativeSel, st.selected, st.pendingPlace, st.tool) { barScroll.scrollTo(0) }
    var showEditingTools by rememberSaveable(s.id) {
        mutableStateOf(scr.mode in setOf(WsMode.EDIT, WsMode.SIGN, WsMode.ANNOTATE))
    }
    var fullScreen by rememberSaveable(s.id) { mutableStateOf(false) }
    val readerIdle = st.mode != WsMode.REDACT && st.tool == Tool.SELECT && !showEditingTools &&
        st.textSel == null && st.inlineEdit == null && !st.placingText && st.pendingPlace == null &&
        st.pendingField == null && st.selected == null && st.annotSel == null && st.nativeSel == null && st.nativeEdit == null
    var shapeMenu by remember { mutableStateOf(false) }
    var opacityMenu by remember { mutableStateOf(false) }
    /** id of the shape / mark whose properties panel is open (1.2.2) */
    var symbolPanel by remember { mutableStateOf<String?>(null) }
    var speaking by remember { mutableStateOf(false) }
    val speaker = remember { lazy { Speaker(ctx).also { sp -> sp.onState = { speaking = it } } } }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { if (speaker.isInitialized()) speaker.value.shutdown() } }

    LaunchedEffect(s.draftWriteFailed, s.partialHistory) {
        if (s.draftWriteFailed) App.info = App.str(R.string.draft_write_failed)
        else if (s.partialHistory) App.info = App.str(R.string.draft_history_partial)
    }
    val actions = remember(st) { DocActions(st, ctx) }

    /** Smart edit zoom (1.2.2): only when the text is too small to edit comfortably; anchored at the text. */
    fun autoZoomFor(page: Int, xPt: Float, yPt: Float, fontPt: Float) {
        val g = s.geoms.getOrNull(page) ?: return
        val z0 = st.zoom
        val dp = zoomGeo.glyphPx(page, fontPt, g.width, z0) / ctx.resources.displayMetrics.density
        val z1 = TextEditMath.editZoom(dp, z0, 4f)
        if (z1 > z0 + 0.01f && zoomGeo.focus(page, xPt, yPt, g.width, z0, z1)) { st.zoom = z1; st.autoZoom = z0 to z1 }
    }

    /** back to the zoom before editing – only if the user did not zoom by hand meanwhile */
    fun restoreAutoZoom(page: Int, xPt: Float, yPt: Float) {
        val a = st.autoZoom ?: return
        st.autoZoom = null
        if (kotlin.math.abs(st.zoom - a.second) > 0.01f) return
        val g = s.geoms.getOrNull(page) ?: return
        if (zoomGeo.focus(page, xPt, yPt, g.width, a.second, a.first)) st.zoom = a.first
    }
    actions.onEditZoom = { page, x, y, pt -> autoZoomFor(page, x, y, pt) }

    // ---------------- Smart Fill on tap (1.2.2): only after the Smart Fill icon, never during normal editing
    val sfLines = remember(s.current.rev) { java.util.concurrent.ConcurrentHashMap<Int, List<io.github.karlagathon.signumpdf.pdf.SfLine>>() }
    fun smartFillAt(page: Int, x: Float, y: Float) {
        st.smartPick = SmartPick(page, x, y, null)
        val rev = s.current.rev
        scope.launch {
            val g = s.geoms.getOrNull(page)
            if (g == null) { st.smartPick = null; return@launch }
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val field = runCatching { PdfTools.readFields(rev) }.getOrDefault(emptyList()).firstOrNull {
                        it.page == page && !it.readOnly && it.bounds?.contains(x, y, 2f) == true &&
                            (it.type == io.github.karlagathon.signumpdf.pdf.FieldType.TEXT || it.type == io.github.karlagathon.signumpdf.pdf.FieldType.CHECK ||
                                it.type == io.github.karlagathon.signumpdf.pdf.FieldType.SIGNATURE)
                    }
                    if (field != null) {
                        val b = field.bounds!!
                        val type = if (field.type == io.github.karlagathon.signumpdf.pdf.FieldType.SIGNATURE) io.github.karlagathon.signumpdf.pdf.SfType.SIGNATURE
                            else io.github.karlagathon.signumpdf.pdf.SmartFill.classify(field.name.substringAfterLast('.').replace(Regex("([a-z])([A-Z])"), "$1 $2"))
                        return@withContext io.github.karlagathon.signumpdf.pdf.SfSpot(type, null, b,
                            field.type == io.github.karlagathon.signumpdf.pdf.FieldType.CHECK, b.height) to
                            (if (field.type == io.github.karlagathon.signumpdf.pdf.FieldType.TEXT) field.name else null)
                    }
                    val lines = sfLines[page] ?: run {
                        val sc = runCatching { PdfEngine.scanPage(rev, page) }.getOrNull()
                        val found = if (sc != null && sc.hasText) joinRuns(sc.runs.map { io.github.karlagathon.signumpdf.pdf.SfLine(it.text, it.bounds) })
                        else {
                            // scanned page: local OCR only
                            val k = 2000f / maxOf(g.width, g.height)
                            val bmp = io.github.karlagathon.signumpdf.pdf.PageRenderer(rev).use { r ->
                                r.renderBlocking(page, (g.width * k).toInt(), (g.height * k).toInt(), print = true)
                            }
                            if (bmp == null) emptyList() else try {
                                io.github.karlagathon.signumpdf.ocr.OcrEngine.recognize(bmp, 1f / k).lines.map { io.github.karlagathon.signumpdf.pdf.SfLine(it.text, it.box) }
                            } finally { bmp.recycle() }
                        }
                        sfLines[page] = found
                        found
                    }
                    io.github.karlagathon.signumpdf.pdf.SmartFill.spotAt(io.github.karlagathon.signumpdf.pdf.SfPage(page, g.width, g.height, lines, false), x, y) to null
                }
            }
            val now = st.smartPick
            if (now == null || now.page != page || now.x != x || now.y != y || rev != s.current.rev) return@launch
            st.smartPick = result.map { (spot, field) -> SmartPick(page, x, y, spot, field) }.getOrElse {
                SmartPick(page, x, y, io.github.karlagathon.signumpdf.pdf.SfSpot(io.github.karlagathon.signumpdf.pdf.SfType.UNKNOWN, null,
                    io.github.karlagathon.signumpdf.pdf.RectF2(x, y - 9f, x + 200f, y + 3f), false, 12f))
            }
        }
    }

    /** the user's choice in the Smart Fill menu – the only moment anything is inserted */
    fun smartChoice(pick: SmartPick, ch: SfChoice) {
        st.smartPick = null
        val spot = pick.spot ?: return
        val t = spot.target
        val fontPt = (spot.lineHeight * 0.85f).coerceIn(7f, 14f)
        fun custom() = st.startNewText(pick.page, t.left, t.top, NewTextStyle(DocumentFonts.DEFAULT_ID, fontPt, false, false, 0xFF000000.toInt()))
        fun insert(value: String) {
            if (value.isBlank()) { custom(); return }
            val field = pick.fieldName
            if (field != null) {
                App.launchBusy(App.str(R.string.applying)) {
                    s.commitNative(access = io.github.karlagathon.signumpdf.data.DocumentAccess.FILL) { a, b -> PdfTools.fillFields(a, b, mapOf(field to value), false) }
                }
                return
            }
            val (w, h) = OverlayRender.measureText(ctx, value, fontPt, false)
            st.add(Overlay(newId(), OverlayKind.TEXT, pick.page, t.left + w / 2, (t.top + t.bottom) / 2, w, h,
                text = value, fontSize = fontPt, lockAspect = false))
        }
        when (ch) {
            is SfChoice.Value -> insert(ch.value)
            is SfChoice.Saved -> insert(ch.value)
            SfChoice.Custom -> custom()
            SfChoice.Signature -> st.dialog = Dlg.SignatureSpot(pick.page, io.github.karlagathon.signumpdf.pdf.RectF2(
                t.left, t.top - spot.lineHeight * 1.5f, minOf(t.right, t.left + 180f), t.bottom + spot.lineHeight * 0.5f))
            SfChoice.Stamp -> st.dialog = Dlg.Stamp
            is SfChoice.Mark -> {
                val size = (spot.lineHeight * 0.9f).coerceIn(8f, 20f)
                val cx = if (spot.checkbox) (t.left + t.right) / 2 else pick.x
                val cy = if (spot.checkbox) (t.top + t.bottom) / 2 else pick.y
                val o = when (ch.kind) {
                    ShapeChoice.TICK -> Overlay(newId(), OverlayKind.INK, pick.page, cx, cy, size, size, color = 0xFF000000.toInt(),
                        strokeWidth = 1.6f, points = listOf(0f, 9f, 6f, 16f, 16f, 0f), lockAspect = true)
                    ShapeChoice.CROSS -> Overlay(newId(), OverlayKind.INK, pick.page, cx, cy, size, size, color = 0xFF000000.toInt(),
                        strokeWidth = 1.6f, points = listOf(0f, 0f, 16f, 16f, 8f, 8f, 16f, 0f, 0f, 16f), lockAspect = true)
                    else -> Overlay(newId(), OverlayKind.ELLIPSE, pick.page, cx, cy, size * 0.6f, size * 0.6f, color = 0xFF000000.toInt(),
                        filled = true, lockAspect = true)
                }
                st.add(o)
            }
        }
    }
    actions.onEditZoomEnd = { page, x, y -> restoreAutoZoom(page, x, y) }
    val saveAs = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { u -> if (u != null) actions.saveTo(u, newCopy = true) else actions.closeAfterSave = false }
    val exportZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { u -> val handle = actions.pendingZip; actions.pendingZip = null; if (u != null && actions.redactionGate()) handle?.invoke(u) }
    val exportTxt = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { u -> val handle = actions.pendingTxt; actions.pendingTxt = null; if (u != null && actions.redactionGate()) handle?.invoke(u) }
    val exportPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { u -> val handle = actions.pendingPdf; actions.pendingPdf = null; if (u != null && actions.redactionGate()) handle?.invoke(u) }
    actions.saveAsLauncher = { saveAs.launch(it) }
    actions.zipLauncher = { exportZip.launch(it) }
    actions.txtLauncher = { exportTxt.launch(it) }
    actions.pdfLauncher = { exportPdf.launch(it) }
    val exportAny = rememberLauncherForActivityResult(CreateAnyDocument()) { u -> val handle = actions.pendingAny; actions.pendingAny = null; if (u != null && actions.redactionGate()) handle?.invoke(u) }
    actions.anyLauncher = { name, mime -> exportAny.launch(name to mime) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u -> u?.let { actions.prepareImage(it) } }
    val replacePick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) actions.replaceImage(u) else { actions.replaceTarget = null; actions.replaceNative = null }
    }

    // A tab can be composed again after switching documents or returning from a reader.
    var startActionHandled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(s) {
        if (startActionHandled) return@LaunchedEffect
        startActionHandled = true
        when (scr.action) {
            StartAction.SIGN -> st.dialog = Dlg.SigChooser
            StartAction.OCR -> st.dialog = Dlg.Ocr
            StartAction.FORMS -> st.dialog = Dlg.Forms
            StartAction.WATERMARK -> st.dialog = Dlg.Watermark
            StartAction.CERT_SIGN -> st.dialog = Dlg.CertSign
            StartAction.VERIFY -> actions.verifySignatures()
            StartAction.STAMP -> st.dialog = Dlg.Stamp
            StartAction.REPEAT_MONTH -> st.dialog = Dlg.RepeatMonth
            StartAction.PAGE_NUMBERS -> st.dialog = Dlg.PageNumbers
            StartAction.READ_ALOUD -> App.go(Screen.SmartRead(s.id, autoPlay = true))
            StartAction.SUMMARY -> actions.summary()
            StartAction.SAVE_COPY -> actions.saveAs()
            StartAction.EXPORT -> st.dialog = Dlg.Export
            StartAction.SAVE_FORMAT -> st.dialog = Dlg.SaveFormat
            StartAction.TRANSLATE -> App.launchBusy(App.str(R.string.loading)) { st.dialog = Dlg.TranslatePick(actions.pageTexts().joinToString("\n\n").take(20000)) }
            StartAction.NONE -> Unit
        }
    }
    // periodic autosave of the working state (crash / battery-death recovery); cheap: only a small JSON is written
    LaunchedEffect(s) {
        while (true) {
            kotlinx.coroutines.delay(10_000)
            if (s.dirty || s.current.overlays.isNotEmpty()) s.persistDraft()
        }
    }
    // No separate View/Edit/Annotate/Sign modes any more: the document is always shown for reading and the tools
    // appear where they are used. Internally one working state (EDIT); REDACT stays its own step.
    LaunchedEffect(s.info) {
        val inf = s.info ?: return@LaunchedEffect
        if (st.mode != WsMode.REDACT) st.mode = if (inf.canModify) WsMode.EDIT else WsMode.VIEW
        if (!inf.canModify) showEditingTools = false
        if (inf.hasSignatures && inf.canModify && !st.sigWarned) { st.sigWarned = true; st.dialog = Dlg.SigWarn }
        if (inf.hasXfa) App.toast(App.str(R.string.xfa_warning))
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
        if (!readerIdle) {
            val f = listState.firstVisibleItemIndex
            (f..(f + 2)).filter { it < s.geoms.size }.forEach { loadScan(it) }
        }
    }

    fun place(o: Overlay, page: Int, x: Float, y: Float) {
        val g = s.geoms[page]
        st.add(o.copy(page = page, cx = x.coerceIn(0f, g.width), cy = y.coerceIn(0f, g.height)))
        st.pendingPlace = null; st.tool = Tool.SELECT
    }

    val hitJobs = remember(s.current.rev) { android.util.LruCache<Int, Pair<List<io.github.karlagathon.signumpdf.pdf.LinkObj>, List<io.github.karlagathon.signumpdf.pdf.AnnotHit>>>(12) }
    var tapSequence by remember { mutableIntStateOf(0) }
    LaunchedEffect(s.current.rev, listState.firstVisibleItemIndex, listState.isScrollInProgress, readerIdle) {
        ++tapSequence
        if (!readerIdle || listState.isScrollInProgress) return@LaunchedEffect
        val rev = s.current.rev
        for (page in listState.layoutInfo.visibleItemsInfo.map { it.index }) {
            if (page !in s.geoms.indices || hitJobs.get(page) != null) continue
            val targets = withContext(Dispatchers.IO) { runCatching { PdfTools.readerTargets(rev, page) }.getOrNull() }
            if (targets != null && rev == s.current.rev) hitJobs.put(page, targets)
        }
    }
    fun cancelNewText() {
        textKeyboard?.hide()
        st.newTextDraft?.let { d -> if (d.editing != null) restoreAutoZoom(d.page, d.x, d.y) }
        st.cancelNewText()
    }

    fun finishNewText() {
        val draft = st.newTextDraft ?: return
        if (App.busy != null) return
        draft.editing?.let { id ->
            // editing an existing text object in place: one history step, same object (position, id) kept
            val existing = s.current.overlays.firstOrNull { it.id == id }
            if (existing == null || s.info?.canModify != true) { cancelNewText(); return }
            if (draft.text.isBlank()) { st.remove(id); cancelNewText(); return }
            val st2 = draft.style
            val (w, h) = OverlayRender.measureText(ctx, draft.text, st2.size, st2.bold, st2.familyId, st2.italic)
            st.update(existing.copy(text = draft.text, fontSize = st2.size, bold = st2.bold, italic = st2.italic, color = st2.color,
                fontFamilyId = st2.familyId, underline = st2.underline, w = w, h = h, cx = draft.x + w / 2, cy = draft.y + h / 2,
                rotation = existing.rotation))
            st.selected = id
            cancelNewText()
            scope.launch {
                val supported = withContext(Dispatchers.IO) { PdfEngine.supportsDocumentText(draft.text, st2.familyId, st2.bold, st2.italic) }
                if (!supported) App.toast(App.str(R.string.text_font_missing_glyph))
            }
            return
        }
        if (draft.text.isBlank()) { cancelNewText(); return }
        if (s.info?.canModify != true || s.current.rev != draft.revision || !actions.redactionGate()) return
        val style = draft.style
        val g = s.geoms.getOrNull(draft.page) ?: return
        val (w,h) = OverlayRender.measureText(ctx,draft.text,style.size,style.bold,style.familyId,style.italic)
        if (w > g.width-draft.x || h > g.height-draft.y) {
            App.toast(App.str(R.string.new_text_does_not_fit))
            return
        }
        App.launchBusy(App.str(R.string.applying)) {
            val supported = withContext(Dispatchers.IO) {
                PdfEngine.supportsDocumentText(draft.text,style.familyId,style.bold,style.italic)
            }
            if (!supported) {
                App.toast(App.str(R.string.text_font_missing_glyph))
                App.stopOperation(io.github.karlagathon.signumpdf.diagnostics.Diagnostics.Outcome.UNSUPPORTED)
            }
            if (st.newTextDraft != draft || s.current.rev != draft.revision || s.info?.canModify != true || s.pendingRedaction)
                return@launchBusy
            st.add(Overlay(draft.id,OverlayKind.TEXT,draft.page,draft.x+w/2,draft.y+h/2,w,h,
                text=draft.text,fontSize=style.size,bold=style.bold,color=style.color,
                fontFamilyId=style.familyId,italic=style.italic,underline=style.underline))
            if (s.current.overlays.any { it.id == draft.id }) {
                st.cancelNewText()
                textKeyboard?.hide()
            }
        }
    }

    fun onTap(page: Int, x: Float, y: Float) {
        val token = ++tapSequence
        if (st.newTextDraft != null || st.nativeEdit != null) return
        if (st.smartPick != null) { st.smartPick = null; return }
        if (st.smartTap) { st.smartTap = false; smartFillAt(page, x, y); return }
        st.newTextStyle?.let { style ->
            val hint = st.scans[st.scanKey(page)]?.let { sc -> io.github.karlagathon.signumpdf.pdf.DateHint.near(sc.chars,x,y) }
            st.startNewText(page,x,y,style,hint)
            return
        }
        if (st.textSel != null) { st.textSel = null; return }
        if (st.inlineEdit != null) { actions.applyInline(); return }
        st.pendingPlace?.let { place(it, page, x, y); return }
        st.pendingField?.let { t -> st.pendingField = null; actions.addField(page, x, y, t); return }
        if (st.nativeSel != null) return
        val hit = st.overlays.lastOrNull { it.page == page && hitOverlay(it, x, y) }
        if (readerIdle && st.dialog == null) {
            val rev = s.current.rev
            scope.launch {
                val targets = hitJobs.get(page) ?: withContext(Dispatchers.IO) {
                    runCatching { PdfTools.readerTargets(rev, page) }.getOrNull()
                }?.also { hitJobs.put(page, it) } ?: return@launch
                if (token != tapSequence || rev != s.current.rev || listState.isScrollInProgress ||
                    st.dialog != null || st.sheet || st.tool != Tool.SELECT || st.textSel != null ||
                    st.pendingPlace != null || st.pendingField != null || showEditingTools || st.mode == WsMode.REDACT) return@launch
                val link = targets.first.firstOrNull { it.bounds.contains(x, y, 2f) }
                val annotation = targets.second.lastOrNull { it.bounds.contains(x, y, 3f) }
                when {
                    link?.pageIndex != null -> listState.animateScrollToItem(link.pageIndex.coerceIn(0, s.geoms.lastIndex))
                    link?.uri != null -> st.dialog = Dlg.Link(link.uri)
                    hit != null -> Unit
                    annotation == null -> fullScreen = !fullScreen
                    !fullScreen && s.info?.canAnnotate == true -> {
                        st.annotSel = page to annotation
                        if (annotation.subtype in setOf("Text", "FreeText") || annotation.contents.isNotBlank())
                            st.dialog = Dlg.NoteView(page, annotation)
                    }
                }
            }
            return
        }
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
                Tool.SELECT, Tool.SELECT_TEXT -> {
                    if (hit != null) {
                        // second tap on a selected text object: edit it right there (1.2.2), caret at the tap
                        if (hit.kind == OverlayKind.TEXT && st.selected == hit.id && s.info?.canModify == true) {
                            val left = hit.cx - hit.w / 2; val top = hit.cy - hit.h / 2
                            st.startEditOverlay(hit, TextEditMath.caretAt(hit.text, hit.fontSize, left, top, hit.w, x, y))
                            autoZoomFor(hit.page, left, top, hit.fontSize)
                            return
                        }
                        st.selected = hit.id; return
                    }
                    st.selected = null
                    // a plain tap follows links, or picks an object that is already in the PDF (old signature, drawing,
                    // comment, picture) so it can be removed; text is changed via selection -> Edit
                    st.annotSel = null
                    loadScan(page) { sc ->
                        val l = sc.links.firstOrNull { it.bounds.contains(x, y, 2f) }
                        if (l != null) {
                            if (l.pageIndex != null) scope.launch { listState.animateScrollToItem(l.pageIndex.coerceIn(0, s.geoms.size - 1)) }
                            else if (l.uri != null) st.dialog = Dlg.Link(l.uri)
                            return@loadScan
                        }
                        if (s.info?.canModify == false) return@loadScan
                        scope.launch {
                            val ann = withContext(Dispatchers.IO) { runCatching { PdfTools.annotations(s.current.rev, page) }.getOrDefault(emptyList()) }
                                .lastOrNull { it.bounds.contains(x, y, 3f) }
                            if (ann != null) {
                                st.annotSel = page to ann
                                // notes and comments open with their text, ready to read or change
                                if (ann.subtype in setOf("Text", "FreeText") || ann.contents.isNotBlank()) st.dialog = Dlg.NoteView(page, ann)
                                return@launch
                            }
                            if (st.tool == Tool.SELECT) {
                                val spot = withContext(Dispatchers.IO) {
                                    runCatching { PdfTools.signatureSpot(s.current.rev, page, x, y, sc.chars) }.getOrNull()
                                }
                                if (spot != null) {
                                    st.dialog = Dlg.SignatureSpot(page, spot)
                                    return@launch
                                }
                            }
                            val index = sc.chars.indexOfFirst { it.box.contains(x, y) }
                            if (index >= 0) {
                                val (start, end) = wordAt(sc, index)
                                st.textSel = TextSel(page, start, end)
                            } else if (st.tool == Tool.SELECT) {
                                actions.pickGraphic(page, x, y) {
                                    io.github.karlagathon.signumpdf.pdf.DateHint.near(sc.chars, x, y)?.let {
                                        st.dialog = Dlg.NewText(page, x, y, null, dateHint = it)
                                    }
                                }
                            }
                        }
                    }
                }
                Tool.TEXT -> loadScan(page) { sc ->
                    st.dialog = Dlg.NewText(page, x, y, null, dateHint = io.github.karlagathon.signumpdf.pdf.DateHint.near(sc.chars, x, y))
                }
                Tool.ERASER -> place(Overlay(newId(), OverlayKind.WHITEOUT, page, x, y, 140f, 40f, color = 0xFFFFFFFF.toInt(), lockAspect = false), page, x, y)
                Tool.RECT, Tool.ELLIPSE, Tool.LINE, Tool.ARROW, Tool.TRIANGLE -> {
                    val k = when (st.tool) { Tool.RECT -> OverlayKind.RECT; Tool.ELLIPSE -> OverlayKind.ELLIPSE; Tool.ARROW -> OverlayKind.ARROW; Tool.TRIANGLE -> OverlayKind.TRIANGLE; else -> OverlayKind.LINE }
                    val flat = k == OverlayKind.LINE || k == OverlayKind.ARROW
                    place(Overlay(newId(), k, page, x, y, 140f, if (flat) 24f else 90f, color = st.shapeColor, strokeWidth = st.shapeWidth, lockAspect = false), page, x, y)
                }
                Tool.HIGHLIGHT, Tool.UNDERLINE, Tool.STRIKE -> loadScan(page) { sc ->
                    // the whole line under the finger, from all readable text (also nested and OCR text)
                    val hitChar = charAt(sc, x, y)?.takeIf { sc.chars[it].box.contains(x, y, 6f) }
                    if (hitChar == null) { App.toast(App.str(R.string.tap_on_text)); return@loadScan }
                    val lineChars = sc.chars.filter { it.run == sc.chars[hitChar].run }
                    val run = io.github.karlagathon.signumpdf.pdf.TextRun(emptyList(), "", io.github.karlagathon.signumpdf.pdf.RectF2(lineChars.minOf { it.box.left }, lineChars.minOf { it.box.top }, lineChars.maxOf { it.box.right }, lineChars.maxOf { it.box.bottom }), "", 0f, true)
                    val type = when (st.tool) { Tool.HIGHLIGHT -> MarkupType.HIGHLIGHT; Tool.UNDERLINE -> MarkupType.UNDERLINE; else -> MarkupType.STRIKEOUT }
                    val color = st.markupColor(type)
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
        if (s.info?.canCopy != true) { st.dialog = Dlg.Restricted; return }
        if (!actions.redactionGate()) return
        val revision = s.current
        loadScan(page) { sc ->
            if (s.current !== revision || !actions.redactionGate() || s.info?.canCopy != true) return@loadScan
            val run = sc.runs.firstOrNull { it.bounds.contains(x, y, 2f) } ?: return@loadScan
            val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
            cm?.setPrimaryClip(android.content.ClipData.newPlainText("text", run.text))
            App.toast(App.str(R.string.line_copied))
        }
    }

    val cb = PageCallbacks(
        onTap = ::onTap,
        onLongPress = ::onLongPress,
        onDoubleTap = { page, x, y, pagePx ->
            // zoom at the tapped point (1.2.2): the point under the finger stays under it
            val z0 = st.zoom
            val z1 = if (z0 > 1.2f) 1f else 2.2f
            zoomGeo.doubleTap(page, x, y, pagePx, z0, z1)
            st.zoom = z1
        },
        onInk = { page, pts ->
            if (pts.size >= 4) {
                val xs = pts.filterIndexed { i, _ -> i % 2 == 0 }; val ys = pts.filterIndexed { i, _ -> i % 2 == 1 }
                st.add(Overlay(newId(), OverlayKind.INK, page, (xs.min() + xs.max()) / 2, (ys.min() + ys.max()) / 2,
                    (xs.max() - xs.min()).coerceAtLeast(1f), (ys.max() - ys.min()).coerceAtLeast(1f), color = st.penColor(), strokeWidth = st.inkWidth, points = pts, lockAspect = false))
                st.selected = null
            }
        },
        onSelect = { st.selected = it },
        onLive = { st.live = it },
        onCommit = { st.update(it) },
        onNativeLive = { r -> st.nativeSel = st.nativeSel?.copy(bounds = r) },
        onSelEnd = { st.selDragging = false },
        onSelStart = { page, x, y ->
            st.selected = null; st.selDragging = true
            loadScan(page) { sc ->
                val i = charAt(sc, x, y)
                if (i == null) { st.textSel = null; st.selDragging = false; actions.pickGraphic(page, x, y) {}; return@loadScan }
                val (a, b) = wordAt(sc, i); st.textSel = TextSel(page, a, b); st.selAnchor = a; st.selAnchorEnd = b
            }
        },
        onSelMove = { page, x, y ->
            val sc = st.scans[st.scanKey(page)]
            val cur = st.textSel
            // the long-pressed word always stays selected; dragging extends from it like in other apps
            if (sc != null && cur != null && cur.page == page) charAt(sc, x, y)?.let { i ->
                val a = st.selAnchor; val e = st.selAnchorEnd
                st.textSel = when { i < a -> TextSel(page, i, e); i > e -> TextSel(page, a, i); else -> TextSel(page, a, e) }
            }
        },
        onSelHandle = { page, start, x, y ->
            val sc = st.scans[st.scanKey(page)]
            val cur = st.textSel?.norm()
            if (sc != null && cur != null && cur.page == page) charAt(sc, x, y)?.let { i ->
                st.textSel = if (start) TextSel(page, minOf(i, cur.b), cur.b) else TextSel(page, cur.a, maxOf(i, cur.a))
            }
        },
        onInlineText = { t -> st.inlineEdit = st.inlineEdit?.copy(text = t) },
        onInlineDone = { actions.applyInline() },
        onNewText = { t -> st.newTextDraft = st.newTextDraft?.copy(text = t) },
        onNewTextDone = { finishNewText() },
        onNativeText = { t -> st.nativeEdit = st.nativeEdit?.copy(text = t) },
        onNativeDone = { actions.saveNativeEdit() },
        onObjectGesture = { st.objectGesture = it },
    )


    BackHandler {
        when {
            st.newTextDraft != null -> cancelNewText()
            st.newTextStyle != null -> cancelNewText()
            st.smartPick != null -> st.smartPick = null
            st.smartTap -> st.smartTap = false
            st.nativeEdit != null -> st.nativeEdit?.let { e ->
                // never lose a change by accident: Back only closes an unchanged edit
                if (e.text == e.original && e.family == null) actions.cancelNativeEdit() else App.toast(App.str(R.string.te_keep_hint))
            }
            st.sheet -> st.sheet = false
            fullScreen -> fullScreen = false
            st.textSel != null -> st.textSel = null
            st.pendingPlace != null -> { st.pendingPlace = null; st.tool = Tool.SELECT }
            st.pendingField != null -> st.pendingField = null
            st.annotSel != null -> st.annotSel = null
            st.nativeSel != null -> st.nativeSel = null
            st.selected != null -> st.selected = null
            st.tool != Tool.SELECT -> st.tool = Tool.SELECT
            showEditingTools -> showEditingTools = false
            else -> actions.close()
        }
    }

    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
        if (!fullScreen) {
            // ---------------- top bar
            io.github.karlagathon.signumpdf.ui.components.SignumTopBar(
                title = (if (s.dirty) "• " else "") + s.name,
                onBack = {
                    if (st.newTextDraft != null) cancelNewText()
                    else if (st.newTextStyle != null) cancelNewText() else actions.close()
                },
            ) {
                IconButton(onClick = {
                    if (s.undoSteps().size > 1) st.dialog = Dlg.History(redo = false)
                    else scope.launch { st.selected = null; s.undo() }
                }, enabled = s.canUndo && !st.placingText) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), tint = if (s.canUndo) c.text else c.muted)
                }
                IconButton(onClick = {
                    if (s.redoSteps().size > 1) st.dialog = Dlg.History(redo = true)
                    else scope.launch { st.selected = null; s.redo() }
                }, enabled = s.canRedo && !st.placingText) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo), tint = if (s.canRedo) c.text else c.muted)
                }
                Box {
                    IconButton(onClick = { overflow = true }, enabled = !st.placingText) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_actions), tint = c.text) }
                    if (overflow) DocumentMenuPanel(listOf(
                        App.str(R.string.dm_group_document) to listOfNotNull(
                            if (s.dirty && s.sourceWritable && s.sourceUri != null) DocAction(Icons.Outlined.Save, App.str(R.string.save), "save") { actions.requestSave() } else null,
                            DocAction(Icons.Outlined.SaveAs, App.str(R.string.save_as_format), "save_as") { st.dialog = Dlg.SaveFormat },
                            DocAction(Icons.Outlined.Print, App.str(R.string.t_print), "print") { actions.print() },
                            DocAction(Icons.Outlined.Share, App.str(R.string.share), "share") { actions.share() },
                            if (s.info?.canModify == true) DocAction(Icons.Outlined.Draw, App.str(R.string.t_sign), "sign") { st.dialog = Dlg.SigChooser } else null,
                            if (Prefs.smartFill && s.info?.canFill != false) DocAction(Icons.Outlined.FactCheck, App.str(R.string.sf_title), "smart_fill") { st.dialog = Dlg.SmartFill } else null,
                        ),
                        App.str(R.string.dm_group_tools) to listOfNotNull(
                            if (canSwitch && !s.pendingRedaction) DocAction(Icons.Outlined.StickyNote2, App.str(R.string.manage_annotations), "annotations") { st.dialog = Dlg.Annotations } else null,
                            DocAction(Icons.Outlined.Search, App.str(R.string.search), "search") { st.dialog = Dlg.Search },
                            DocAction(Icons.AutoMirrored.Outlined.MenuBook, App.str(R.string.outline), "outline") { actions.showOutline() },
                            DocAction(Icons.Outlined.Pages, App.str(R.string.go_to_page), "go_to") { st.dialog = Dlg.GoTo },
                        ),
                        App.str(R.string.dm_group_view) to listOfNotNull(
                            if (canSwitch) DocAction(Icons.Outlined.FilterNone, App.str(R.string.open_another_document), "open_another") { openTab.launch(arrayOf("application/pdf")) } else null,
                            DocAction(Icons.Outlined.FactCheck, App.str(R.string.doc_info), "info") { st.dialog = Dlg.Info },
                            if (readerIdle) DocAction(Icons.Outlined.Square, App.str(R.string.viewer_full_screen), "full_screen") { fullScreen = true } else null,
                            DocAction(Icons.Outlined.Close, App.str(R.string.close_document), "close") { actions.close() },
                        ),
                    )) { overflow = false }
                }
            }
            HorizontalDivider(color = c.separator)

            if (tabs.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                tabs.forEach { tab ->
                    Sessions.get(tab.sessionId)?.let { document ->
                        val sameName = tabs.filter { Sessions.get(it.sessionId)?.name == document.name }.sortedBy { it.sessionId }
                        val suffix = if (sameName.size > 1) " (${sameName.indexOf(tab) + 1})" else ""
                        SButton(document.name + suffix + if (document.dirty) " •" else "",
                            { App.focusWorkspace(document.id) }, enabled = canSwitch, selected = document.id == s.id)
                    }
                }
                SButton(stringResource(R.string.open_another_document), { openTab.launch(arrayOf("application/pdf")) }, enabled = canSwitch)
            }
            if (st.searchHits.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    fun move(step: Int) {
                        st.searchIndex = (st.searchIndex + step).mod(st.searchHits.size)
                        val target = st.searchHits[st.searchIndex].page
                        scope.launch { listState.animateScrollToItem(target) }
                    }
                    ToolButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.previous), { move(-1) })
                    Text(stringResource(R.string.page_of_current, st.searchIndex + 1, st.searchHits.size), color = c.text, modifier = Modifier.weight(1f))
                    ToolButton(Icons.AutoMirrored.Outlined.ArrowForward, stringResource(R.string.next), { move(1) })
                    ToolButton(Icons.Outlined.Close, stringResource(R.string.close), { st.searchHits = emptyList() })
                }
            }

        }

        // ---------------- document
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().background(c.surface2)
                .pointerInput(Unit) {
                    // Pinch zoom anchored at the finger midpoint (see ZoomAnchor): the page point under the fingers
                    // is captured in zoom-1 units and kept under the (moving) midpoint; re-captured when the
                    // number of fingers changes. Two-finger pan is contained in the midpoint movement.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var multiSeen = false
                        var anchor: PinchAnchor? = null
                        var fingers = 0
                        do {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            // first two-finger event is skipped so a pinch that starts on an object goes to the object
                            val pressed = ev.changes.count { it.pressed }
                            val two = pressed >= 2
                            if (two && !multiSeen) { multiSeen = true; continue }
                            if (!st.objectGesture && two) {
                                val centroid = ev.calculateCentroid(useCurrent = true)
                                if (centroid.isSpecified) {
                                    if (anchor == null || pressed != fingers) { anchor = zoomGeo.capture(centroid, st.zoom); fingers = pressed }
                                    val z1 = ZoomAnchor.clampScale(st.zoom * ev.calculateZoom())
                                    anchor?.let { a -> zoomGeo.applyAnchor(a, centroid, z1) }
                                    if (z1 != st.zoom) st.zoom = z1
                                    ev.changes.forEach { it.consume() }
                                }
                            } else if (!two) { anchor = null; fingers = pressed }
                        } while (ev.changes.any { it.pressed })
                    }
                }
        ) {
            val boxW = maxWidth
            val widthLimit = (boxW - 16.dp).coerceAtLeast(1.dp)
            val heightLimit = (maxHeight - 16.dp).coerceAtLeast(1.dp)
            fun baseWidth(g: io.github.karlagathon.signumpdf.pdf.PageGeom) =
                if (readerIdle) minOf(widthLimit, heightLimit * (g.width / g.height.coerceAtLeast(1f))) else widthLimit
            fun pageWidth(g: io.github.karlagathon.signumpdf.pdf.PageGeom) = baseWidth(g) * st.zoom
            val pageW = s.geoms.maxOfOrNull { pageWidth(it) } ?: widthLimit
            val zoomDensity = androidx.compose.ui.platform.LocalDensity.current
            with(zoomDensity) {
                zoomGeo.viewportPx = boxW.toPx()
                zoomGeo.basePagePx = (s.geoms.maxOfOrNull { baseWidth(it) } ?: widthLimit).toPx()
                zoomGeo.paddingPx = 16.dp.toPx()
                val pxPerDp = 1.dp.toPx()
                zoomGeo.pageBaseOf = { i -> s.geoms.getOrNull(i)?.let { baseWidth(it).value * pxPerDp } ?: zoomGeo.basePagePx }
            }
            Box(Modifier.fillMaxSize().horizontalScroll(hScroll, enabled = st.zoom > 1.01f)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.width(maxOf(boxW, pageW + 16.dp)).fillMaxSize(),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = if (s.geoms.size == 1 && readerIdle && st.zoom <= 1f)
                        Arrangement.Center else Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    itemsIndexed(s.geoms, key = { i, _ -> s.current.rev.name + i }) { i, g ->
                        val editingId = st.newTextDraft?.editing
                        val pageOverlays = st.overlays.filter { it.page == i && it.id != editingId }
                        val ns = st.nativeSel?.takeIf { it.page == i }
                        PageView(
                            index = i, geom = g, renderer = s.renderer, widthDp = pageWidth(g), overlays = pageOverlays,
                            selectedId = st.selected, scan = st.scans[st.scanKey(i)],
                            searchHighlights = st.searchHits.flatMapIndexed { index, hit ->
                                if (hit.page == i) hit.boxes.map { it to (index == st.searchIndex) } else emptyList()
                            },
                            mark = st.annotSel?.takeIf { it.first == i }?.second?.bounds,
                            showRuns = st.mode == WsMode.REDACT,
                            inkMode = st.tool == Tool.INK, inkColor = st.penColor(), inkWidth = st.inkWidth,
                            nativeSel = ns?.let { it.img to it.bounds }, cb = cb,
                            textSel = st.textSel, inline = st.inlineEdit, newText = st.newTextDraft, nativeEdit = st.nativeEdit,
                            smartMenuAt = st.smartPick?.takeIf { it.page == i }?.let { p ->
                                androidx.compose.ui.geometry.Offset(p.spot?.target?.left ?: p.x, p.spot?.target?.bottom ?: p.y)
                            },
                            smartMenu = st.smartPick?.takeIf { it.page == i }?.let { p ->
                                @Composable { SmartFillMenu(p, { ch -> smartChoice(p, ch) }, { st.smartPick = null }) }
                            },
                            placingNewText = st.newTextStyle != null,
                            selectEnabled = !st.placingText && (st.tool == Tool.SELECT || st.tool == Tool.SELECT_TEXT) && st.mode != WsMode.REDACT && st.pendingPlace == null,
                            dragSelect = st.tool == Tool.SELECT_TEXT,
                            selMenu = st.textSel?.takeIf { it.page == i && !st.selDragging && st.dialog == null && !st.sheet }?.let { ts ->
                                {
                                    SelectionMenu(
                                        color = st.markColor, colorFor = { t -> st.markupColor(t) }, canEdit = s.info?.canModify == true,
                                        canAnnotate = s.info?.canAnnotate == true,
                                        canCopy = s.info?.canCopy == true, canPrint = s.info?.canPrint == true, speaking = speaking,
                                        onComment = { st.dialog = Dlg.Comment(ts) },
                                        onHighlight = { actions.markSelection(ts, MarkupType.HIGHLIGHT, null) },
                                        onUnderline = { actions.markSelection(ts, MarkupType.UNDERLINE, null) },
                                        onDashedUnderline = { actions.markSelection(ts, MarkupType.DASHED_UNDERLINE, null) },
                                        onPrint = { actions.printSelection(ts) },
                                        onStrike = { actions.markSelection(ts, MarkupType.STRIKEOUT, null) },
                                        onColor = { st.markColor = it; st.markColorChosen = true },
                                        onEdit = { actions.editSelection(ts) },
                                        onCase = { actions.editSelection(ts, caseOnly = true) },
                                        onErase = { actions.eraseSelection(ts) },
                                        onCopy = { actions.copySelection(ts) },
                                        onSpeak = speak@{
                                            if (!actions.redactionGate() || s.info?.canCopy != true) return@speak
                                            if (speaking) speaker.value.stop()
                                            else {
                                                val t = st.scans[st.scanKey(ts.page)]?.let { sc -> selectionText(sc, ts) }.orEmpty()
                                                if (t.isBlank()) App.toast(App.str(R.string.tts_nothing)) else { App.toast(App.str(R.string.tts_starting)); speaker.value.speak(t) }
                                            }
                                        },
                                        onTranslate = translate@{
                                            if (!actions.redactionGate() || s.info?.canCopy != true) return@translate
                                            val t = st.scans[st.scanKey(ts.page)]?.let { sc -> selectionText(sc, ts) }.orEmpty()
                                            if (t.isBlank()) App.toast(App.str(R.string.tts_nothing)) else { st.textSel = null; st.dialog = Dlg.TranslatePick(t) }
                                        },
                                    )
                                }
                            },
                        )
                    }
                }
            }
            // page indicator
            if (fullScreen) {
                IconButton(
                    onClick = { fullScreen = false },
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)
                        .size(48.dp).clip(RoundedCornerShape(24.dp)).background(c.surface)
                        .testTag("viewer_restore_controls"),
                ) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.viewer_show_controls), tint = c.text) }
            } else Text(
                "${listState.firstVisibleItemIndex + 1} / ${s.geoms.size}",
                color = c.text, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(RoundedCornerShape(8.dp)).background(c.background.copy(alpha = 0.75f)).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        fun placeShapeVariant(kind: OverlayKind, width: Float, height: Float, filled: Boolean = false, rounded: Boolean = false) {
            st.pendingPlace = Overlay(newId(), kind, 0, 0f, 0f, width, height, color = st.shapeColor,
                strokeWidth = st.shapeWidth, lockAspect = true, filled = filled, rounded = rounded)
        }
        /** graphical tick / cross for forms (1.2.2): a drawn mark, not a typed X; movable, resizable, colour, delete */
        fun placeMark(points: List<Float>) {
            st.pendingPlace = Overlay(newId(), OverlayKind.INK, 0, 0f, 0f, 16f, 16f, color = 0xFF000000.toInt(),
                strokeWidth = 2f, points = points, lockAspect = true)
            App.toast(App.str(R.string.tap_to_place))
        }

        if (!fullScreen) Column(Modifier.fillMaxWidth().background(c.background)) {
            val sel = st.selectedOverlay()
            val primaryBar = !showEditingTools && st.tool == Tool.SELECT && st.mode != WsMode.REDACT &&
                st.inlineEdit == null && !st.placingText && st.pendingField == null && st.pendingPlace == null &&
                st.nativeSel == null && st.annotSel == null && st.textSel == null && sel == null && st.nativeEdit == null
            if (primaryBar) {
                SButton(stringResource(R.string.viewer_more_options), { st.sheet = true },
                    Modifier.align(Alignment.CenterHorizontally).padding(vertical = 4.dp, horizontal = 8.dp)
                        .widthIn(min = 200.dp, max = 280.dp).heightIn(min = 52.dp)
                        .testTag("viewer_document_options"),
                    icon = Icons.Outlined.KeyboardArrowUp)
                HorizontalDivider(color = c.separator)
                val editable = s.info?.canModify == true
                Row(Modifier.fillMaxWidth().testTag("document_speed_dial"), verticalAlignment = Alignment.Top) {
                    SpeedDialButton(Icons.Outlined.SaveAs, stringResource(R.string.save_as), Modifier.weight(1f)) {
                        st.dialog = Dlg.SaveFormat
                    }
                    SpeedDialButton(Icons.Outlined.Edit, stringResource(R.string.document_edit), Modifier.weight(1f), editable) {
                        st.mode = WsMode.EDIT
                        showEditingTools = true
                    }
                    SpeedDialButton(Icons.Outlined.Draw, stringResource(R.string.signature), Modifier.weight(1f), editable) { st.dialog = Dlg.SigChooser }
                    SpeedDialButton(Icons.Outlined.Share, stringResource(R.string.share), Modifier.weight(1f)) { actions.share() }
                }
            } else Row(verticalAlignment = Alignment.CenterVertically) {
                if (st.newTextDraft != null) {
                    ToolButton(Icons.Outlined.Check, stringResource(R.string.done), { finishNewText() }, selected = true)
                } else if (st.nativeEdit != null) {
                    ToolButton(Icons.Outlined.Check, stringResource(R.string.done), { actions.saveNativeEdit() }, selected = true)
                } else if (st.inlineEdit != null) {
                    ToolButton(Icons.Outlined.Check, stringResource(R.string.done), { actions.applyInline() }, selected = true)
                } else if (st.nativeSel != null) {
                    ToolButton(Icons.Outlined.Check, stringResource(R.string.done), {
                        st.nativeSel?.let { actions.applyNativeImage(it, delete = false) }
                    }, selected = true)
                } else if (sel != null && sel.kind != OverlayKind.REDACT && st.pendingPlace == null && st.inlineEdit == null) {
                    ToolButton(Icons.Outlined.Check, stringResource(R.string.done), {
                        if (sel.kind == OverlayKind.WHITEOUT) actions.flattenCover(sel) else {
                            st.selected = null
                            st.tool = Tool.SELECT
                            showEditingTools = false
                        }
                    }, selected = true)
                }
                Row(
                Modifier.weight(1f).horizontalScroll(barScroll).padding(horizontal = 6.dp, vertical = 4.dp).heightIn(min = 60.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    st.smartTap -> {
                        Text(stringResource(R.string.sf_tap_hint), color = c.text, modifier = Modifier.padding(horizontal = 12.dp))
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.smartTap = false })
                    }
                    st.nativeEdit != null -> {
                        val e = st.nativeEdit!!
                        // font status: Original (engine keeps the document font; a similar one only if glyphs are missing –
                        // reported after saving) or the chosen font
                        Text(stringResource(if (e.family == null) R.string.te_font_original else R.string.te_font_custom),
                            color = MatteGoldWs, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 6.dp))
                        if (e.canStyle) {
                            SButton(stringResource(R.string.te_match_original), {
                                st.nativeEdit = if (e.family == null) e.copy(family = DocumentFonts.DEFAULT_ID) else e.copy(family = null, size = null, color = null)
                            }, selected = e.family == null, modifier = Modifier.testTag("te_match_original"))
                            if (e.family != null) {
                                Box(Modifier.width(170.dp)) { DocumentFontSelect(e.family) { f -> f?.let { st.nativeEdit = e.copy(family = it) } } }
                                ToolButton(Icons.Outlined.FormatBold, stringResource(R.string.bold), { st.nativeEdit = e.copy(bold = !e.bold) }, selected = e.bold)
                                SButton(stringResource(R.string.text_italic), { st.nativeEdit = e.copy(italic = !e.italic) }, selected = e.italic)
                                val size = e.size ?: e.baseSize ?: 12f
                                ToolButton(Icons.Outlined.TextDecrease, stringResource(R.string.smaller), { st.nativeEdit = e.copy(size = (size - 1f).coerceAtLeast(4f)) })
                                Text(stringResource(R.string.te_pt, formatPt(size)), color = c.text, modifier = Modifier.padding(horizontal = 4.dp))
                                ToolButton(Icons.Outlined.TextIncrease, stringResource(R.string.larger), { st.nativeEdit = e.copy(size = (size + 1f).coerceAtMost(200f)) })
                                PaletteRow(e.color ?: 0xFF000000.toInt()) { st.nativeEdit = e.copy(color = it) }
                            }
                        } else Text(stringResource(R.string.native_style_limited), color = c.muted, style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 6.dp))
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { actions.cancelNativeEdit() })
                    }
                    st.newTextDraft != null -> {
                        val draft = st.newTextDraft!!
                        val style = draft.style
                        ToolButton(Icons.Outlined.FormatUnderlined, stringResource(R.string.underline), {
                            st.newTextDraft = draft.copy(style = style.copy(underline = !style.underline))
                        }, selected = style.underline)
                        Text(stringResource(R.string.te_pt, formatPt(style.size)), color = c.text, modifier = Modifier.padding(horizontal = 4.dp))
                        Box(Modifier.width(170.dp)) {
                            DocumentFontSelect(style.familyId) { f -> f?.let { st.newTextDraft = draft.copy(style = style.copy(familyId = it)) } }
                        }
                        ToolButton(Icons.Outlined.FormatBold, stringResource(R.string.bold), {
                            st.newTextDraft = draft.copy(style = style.copy(bold = !style.bold))
                        }, selected = style.bold)
                        SButton(stringResource(R.string.text_italic), {
                            st.newTextDraft = draft.copy(style = style.copy(italic = !style.italic))
                        }, selected = style.italic)
                        ToolButton(Icons.Outlined.TextDecrease, stringResource(R.string.smaller), {
                            st.newTextDraft = draft.copy(style = style.copy(size = (style.size-1f).coerceAtLeast(6f)))
                        })
                        ToolButton(Icons.Outlined.TextIncrease, stringResource(R.string.larger), {
                            st.newTextDraft = draft.copy(style = style.copy(size = (style.size+1f).coerceAtMost(48f)))
                        })
                        PaletteRow(style.color) { st.newTextDraft = draft.copy(style = style.copy(color = it)) }
                        CasePicker(androidx.compose.ui.text.input.TextFieldValue(draft.text), {
                            st.newTextDraft = draft.copy(text = it.text)
                        })
                        draft.dateHint?.let { hint ->
                            val (date,time,both) = hint.suggestions(java.util.Date(), ctx.resources.configuration.locales[0].language)
                            SButton(date, { st.newTextDraft = draft.copy(text = date) })
                            SButton(time, { st.newTextDraft = draft.copy(text = time) })
                            SButton(both, { st.newTextDraft = draft.copy(text = both) })
                        }
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { cancelNewText() })
                    }
                    st.newTextStyle != null -> {
                        Text(stringResource(R.string.tap_to_add_text), color = c.text, modifier = Modifier.padding(horizontal = 12.dp))
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { cancelNewText() })
                    }
                    st.inlineEdit != null -> {
                        val e = st.inlineEdit!!
                        ToolButton(Icons.Outlined.FormatBold, stringResource(R.string.bold), { st.inlineEdit = e.copy(bold = !e.bold) }, selected = e.bold)
                        ToolButton(Icons.Outlined.TextDecrease, stringResource(R.string.smaller), { st.inlineEdit = e.copy(sizeFactor = (e.sizeFactor - 0.1f).coerceAtLeast(0.4f)) })
                        ToolButton(Icons.Outlined.TextIncrease, stringResource(R.string.larger), { st.inlineEdit = e.copy(sizeFactor = (e.sizeFactor + 0.1f).coerceAtMost(4f)) })
                        PaletteRow(e.color ?: 0xFF000000.toInt()) { st.inlineEdit = e.copy(color = it) }
                        ToolButton(Icons.Outlined.Delete, stringResource(R.string.delete), { st.inlineEdit = e.copy(text = ""); actions.applyInline() })
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.inlineEdit = null })
                    }
                    st.pendingField != null -> {
                        Text(stringResource(R.string.tap_to_place_field), color = c.text, modifier = Modifier.padding(horizontal = 12.dp))
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.pendingField = null })
                    }
                    st.pendingPlace != null -> {
                        Text(stringResource(R.string.tap_to_place), color = c.text, modifier = Modifier.padding(horizontal = 12.dp))
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.pendingPlace = null; st.tool = Tool.SELECT })
                    }
                    st.annotSel != null -> {
                        val (pg, an) = st.annotSel!!
                        if (s.info?.canAnnotate == true) ToolButton(Icons.Outlined.Delete, stringResource(R.string.remove), { actions.deleteAnnotation(pg, an) })
                        if (s.info?.canAnnotate == true && an.subtype in setOf("Text", "FreeText", "Highlight", "Underline", "StrikeOut", "Squiggly", "Square", "Circle", "Ink", "Stamp"))
                            ToolButton(Icons.Outlined.Edit, stringResource(R.string.note_edit), { st.dialog = Dlg.NoteView(pg, an) })
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.annotSel = null })
                        Text(stringResource(R.string.annot_selected, annotName(an.subtype)), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp))
                    }
                    st.nativeSel != null -> {
                        val n = st.nativeSel!!
                        ToolButton(Icons.Outlined.Print, stringResource(R.string.print_selection), { actions.printSelection(n.page, n.bounds) })
                        ToolButton(Icons.Outlined.Delete, stringResource(R.string.delete), { actions.applyNativeImage(n, delete = true) })
                        if (n.graphic == null && s.info?.canModify == true) ToolButton(Icons.Outlined.FindReplace, stringResource(R.string.replace_image), {
                            actions.replaceNative = n; actions.replaceTarget = null; replacePick.launch("image/*")
                        })
                        if (n.graphic == null && s.info?.canModify == true) {
                            ToolButton(Icons.Outlined.Flip, stringResource(R.string.flip_horizontal), { actions.editNativeImage(n, flipH = true) })
                            ToolButton(Icons.Outlined.SwapVert, stringResource(R.string.flip_vertical), { actions.editNativeImage(n, flipV = true) })
                            Box {
                                ToolButton(Icons.Outlined.Opacity, stringResource(R.string.opacity), { opacityMenu = true })
                                SMenu(opacityMenu, { opacityMenu = false }, listOf(75, 50, 25).map { pct ->
                                    MenuEntry("$pct %") { opacityMenu = false; actions.editNativeImage(n, opacity = pct / 100f) }
                                })
                            }
                        }
                        ToolButton(Icons.Outlined.AutoFixNormal, stringResource(R.string.cover_white), {
                            val b = n.bounds; st.nativeSel = null
                            st.add(Overlay(newId(), OverlayKind.WHITEOUT, n.page, (b.left + b.right) / 2, (b.top + b.bottom) / 2, b.width + 2f, b.height + 2f, color = 0xFFFFFFFF.toInt(), lockAspect = false))
                        })
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.nativeSel = null })
                        Text(stringResource(R.string.native_image_hint), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp))
                    }
                    sel != null -> {
                        if (sel.kind in SYMBOL_KINDS) ToolButton(Icons.Outlined.Tune, stringResource(R.string.properties), { symbolPanel = sel.id })
                        else if (sel.kind != OverlayKind.REDACT) ToolButton(Icons.Outlined.Tune, stringResource(R.string.properties), { st.dialog = Dlg.Props(sel) })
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
                        if (sel.kind == OverlayKind.IMAGE) {
                            ToolButton(Icons.Outlined.FindReplace, stringResource(R.string.replace_image), {
                                actions.replaceTarget = sel; actions.replaceNative = null; replacePick.launch("image/*")
                            })
                            ToolButton(Icons.Outlined.Flip, stringResource(R.string.flip_horizontal), { actions.flipImage(sel, true) })
                            ToolButton(Icons.Outlined.SwapVert, stringResource(R.string.flip_vertical), { actions.flipImage(sel, false) })
                        }
                        if (sel.kind == OverlayKind.WHITEOUT) ToolButton(Icons.Outlined.DeleteForever, stringResource(R.string.erase_real), { actions.eraseArea(sel) })
                        ToolButton(Icons.Outlined.Delete, stringResource(R.string.delete), { st.remove(sel.id) })

                        if (sel.kind in setOf(OverlayKind.RECT, OverlayKind.ELLIPSE, OverlayKind.LINE, OverlayKind.ARROW, OverlayKind.TRIANGLE, OverlayKind.INK, OverlayKind.TEXT)) {
                            PaletteRow((sel.color and 0x00FFFFFF) or (0xFF shl 24)) { col ->
                                val keepAlpha = sel.color and 0xFF000000.toInt()
                                st.update(sel.copy(color = (col and 0x00FFFFFF) or keepAlpha))
                            }
                            if (sel.kind != OverlayKind.TEXT) listOf(1f, 2f, 4f, 8f).forEach { w ->
                                SButton("${w.toInt()}", { st.update(sel.copy(strokeWidth = w)) }, selected = sel.strokeWidth == w); Spacer(Modifier.width(4.dp))
                            }
                        }
                    }
                    st.tool == Tool.INK -> {
                        PenStyle.entries.forEach { p ->
                            SButton(stringResource(when (p) { PenStyle.PEN -> R.string.pen_pen; PenStyle.MARKER -> R.string.pen_marker; PenStyle.BRUSH -> R.string.pen_brush }),
                                { st.penStyle = p; if (p == PenStyle.MARKER && st.inkWidth < 6f) st.inkWidth = 10f; if (p == PenStyle.PEN && st.inkWidth > 6f) st.inkWidth = 1.6f },
                                selected = st.penStyle == p)
                            Spacer(Modifier.width(4.dp))
                        }
                        listOf(0.8f, 1.6f, 3f, 6f, 12f).forEach { w ->
                            SButton(if (w < 1f) "${w}" else "${w.toInt()}", { st.inkWidth = w }, selected = st.inkWidth == w)
                            Spacer(Modifier.width(4.dp))
                        }
                        PaletteRow(st.inkColor) { st.inkColor = it }
                        ToolButton(Icons.Outlined.Check, stringResource(R.string.done), { st.tool = Tool.SELECT })
                    }
                    st.tool in setOf(Tool.RECT, Tool.ELLIPSE, Tool.LINE, Tool.ARROW, Tool.TRIANGLE) -> {
                        Text(stringResource(R.string.tap_to_place), color = c.text, modifier = Modifier.padding(horizontal = 8.dp))
                        listOf(1f, 2f, 4f, 8f).forEach { w -> SButton("${w.toInt()}", { st.shapeWidth = w }, selected = st.shapeWidth == w); Spacer(Modifier.width(4.dp)) }
                        PaletteRow(st.shapeColor) { st.shapeColor = it }
                        ToolButton(Icons.Outlined.Close, stringResource(R.string.cancel), { st.tool = Tool.SELECT })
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
                                // file does not allow changes
                                ToolButton(Icons.Outlined.Search, stringResource(R.string.search), { st.dialog = Dlg.Search })
                                ToolButton(Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.t_smart_read), { App.go(Screen.SmartRead(s.id)) })
                                ToolButton(Icons.Outlined.Print, stringResource(R.string.t_print), { actions.print() })
                                more()
                            }
                            WsMode.EDIT, WsMode.ANNOTATE, WsMode.SIGN -> {
                                // Smart Fill only on request: this icon, then one tap on the field
                                if (Prefs.smartFill && s.info?.canModify == true) ToolButton(Icons.Outlined.AutoFixHigh, stringResource(R.string.sf_menu_title), {
                                    st.selected = null; st.textSel = null; st.smartTap = true
                                }, selected = st.smartTap, modifier = Modifier.testTag("smart_fill_tool"))
                                Prefs.toolbar.filter { it.second }.forEach { (item, _) ->
                                    when (item) {
                                        BarItem.SIGNATURE -> ToolButton(Icons.Outlined.Draw, stringResource(R.string.signature), { st.dialog = Dlg.SigChooser })
                                        BarItem.TEXT -> ToolButton(Icons.Outlined.TextFields, stringResource(R.string.text), {
                                            if (s.info?.canModify == true && actions.redactionGate()) st.dialog = Dlg.NewText(-1,0f,0f,null)
                                        }, selected = st.tool == Tool.TEXT)
                                        BarItem.DRAW -> ToolButton(Icons.Outlined.Gesture, stringResource(R.string.draw), { st.tool = Tool.INK })
                                        BarItem.SHAPE -> {
                                            ToolButton(Icons.Outlined.Square, stringResource(R.string.shape), { shapeMenu = true }, selected = st.tool in setOf(Tool.RECT, Tool.ELLIPSE, Tool.LINE, Tool.ARROW, Tool.TRIANGLE))
                                            if (shapeMenu) ShapesPanel({ choice ->
                                                when (choice) {
                                                    ShapeChoice.TICK -> placeMark(listOf(0f, 9f, 6f, 16f, 16f, 0f))
                                                    ShapeChoice.CROSS -> placeMark(listOf(0f, 0f, 16f, 16f, 8f, 8f, 16f, 0f, 0f, 16f))
                                                    ShapeChoice.DOT_SMALL -> placeShapeVariant(OverlayKind.ELLIPSE, 6f, 6f, filled = true)
                                                    ShapeChoice.DOT_MEDIUM -> placeShapeVariant(OverlayKind.ELLIPSE, 10f, 10f, filled = true)
                                                    ShapeChoice.DOT_LARGE -> placeShapeVariant(OverlayKind.ELLIPSE, 16f, 16f, filled = true)
                                                    ShapeChoice.RECTANGLE -> st.tool = Tool.RECT
                                                    ShapeChoice.ROUNDED -> placeShapeVariant(OverlayKind.RECT, 140f, 80f, rounded = true)
                                                    ShapeChoice.ELLIPSE -> st.tool = Tool.ELLIPSE
                                                    ShapeChoice.CIRCLE -> placeShapeVariant(OverlayKind.ELLIPSE, 80f, 80f)
                                                    ShapeChoice.TRIANGLE -> st.tool = Tool.TRIANGLE
                                                    ShapeChoice.LINE -> st.tool = Tool.LINE
                                                    ShapeChoice.ARROW -> st.tool = Tool.ARROW
                                                }
                                            }, { shapeMenu = false })
                                        }
                                        BarItem.NOTE -> ToolButton(Icons.Outlined.StickyNote2, stringResource(R.string.note), { st.tool = Tool.NOTE; App.toast(App.str(R.string.tap_to_place)) }, selected = st.tool == Tool.NOTE)
                                        BarItem.IMAGE -> ToolButton(Icons.Outlined.Image, stringResource(R.string.image), { pickImage.launch("image/*") })
                                        BarItem.DATE -> ToolButton(Icons.Outlined.Event, stringResource(R.string.date_time), { st.dialog = Dlg.DateTime })
                                        BarItem.ERASER -> ToolButton(Icons.Outlined.AutoFixNormal, stringResource(R.string.eraser), { st.tool = Tool.ERASER; App.toast(App.str(R.string.eraser_hint)) }, selected = st.tool == Tool.ERASER)
                                        BarItem.FORMS -> ToolButton(Icons.Outlined.FactCheck, stringResource(R.string.t_forms), { st.dialog = Dlg.Forms })
                                        BarItem.SEARCH -> ToolButton(Icons.Outlined.Search, stringResource(R.string.search), { st.dialog = Dlg.Search })
                                        BarItem.SMART_READ -> ToolButton(Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.t_smart_read), { App.go(Screen.SmartRead(s.id)) })
                                        BarItem.PRINT -> ToolButton(Icons.Outlined.Print, stringResource(R.string.t_print), { actions.print() })
                                        BarItem.SHARE -> ToolButton(Icons.Outlined.Share, stringResource(R.string.share), { actions.share() })
                                        BarItem.SAVE -> ToolButton(Icons.Outlined.Save, stringResource(R.string.save), { actions.requestSave() })
                                    }
                                }
                                if (s.info?.canModify == true) ToolButton(Icons.Outlined.Crop, stringResource(R.string.crop), {
                                    if (actions.redactionGate()) st.dialog = Dlg.PageCrop(listState.firstVisibleItemIndex.coerceIn(0,s.geoms.lastIndex))
                                })
                                ToolButton(Icons.Outlined.Tune, stringResource(R.string.bar_edit), { st.dialog = Dlg.Toolbar })
                                paste(); more()
                                ToolButton(Icons.Outlined.Check, stringResource(R.string.done), {
                                    st.tool = Tool.SELECT
                                    showEditingTools = false
                                })
                            }
                            WsMode.REDACT -> {
                                ToolButton(Icons.Outlined.Check, stringResource(R.string.redact_apply), { st.dialog = Dlg.RedactConfirm })
                                ToolButton(Icons.Outlined.Close, stringResource(R.string.redact_exit), { st.mode = if (s.info?.canModify == true) WsMode.EDIT else WsMode.VIEW; st.selected = null })
                                Text(stringResource(R.string.redact_hint), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp))
                            }
                        }
                    }
                }
            }
            }
            if (st.tool != Tool.SELECT && st.tool != Tool.INK && st.pendingPlace == null && st.selected == null && st.textSel == null) {
                Text(
                    stringResource(if (st.tool == Tool.SELECT_TEXT) R.string.select_text_hint else R.string.tool_active_hint), color = c.muted, style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = Dims.margin, vertical = 2.dp),
                )
            }
        }
    }

    if (st.sheet) ActionsSheet(st, actions)
    WorkspaceDialogs(st, actions, listState, scope)
    symbolPanel?.let { id ->
        val start = s.current.overlays.firstOrNull { it.id == id }
        if (start == null || start.kind !in SYMBOL_KINDS) symbolPanel = null
        else SymbolPanel(start,
            onLive = { st.live = it },
            onDone = { done -> symbolPanel = null; st.live = null; if (done != start) st.update(done); st.selected = done.id },
            onCancel = { symbolPanel = null; st.live = null },
            onAdvanced = { cur -> symbolPanel = null; st.live = null; if (cur != start) st.update(cur); st.dialog = Dlg.Props(cur) })
    }
}

@Composable
private fun SpeedDialButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val c = LocalSignum.current
    val tint = if (enabled) c.text else c.muted
    Column(
        modifier.heightIn(min = 56.dp).clickable(enabled = enabled, onClick = onClick).padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(28.dp))
        Text(label, color = tint, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** Row of colour dots; the chosen one shows a ring. */
@Composable
fun PaletteRow(selected: Int, onPick: (Int) -> Unit) {
    PALETTE.forEach { DocumentSwatch(it, selected, onPick) }
}

@Composable
internal fun DocumentSwatch(color: Int, selectedColor: Int, onPick: (Int) -> Unit) {
    val c = LocalSignum.current
    val isSelected = (color and 0xffffff) == (selectedColor and 0xffffff)
    val names = androidx.compose.ui.res.stringArrayResource(R.array.document_colors)
    val label = names[PALETTE.indexOf(color)]
    Box(Modifier.size(48.dp)
        .selectable(selected = isSelected, role = androidx.compose.ui.semantics.Role.RadioButton) { onPick(color) }
        .semantics { contentDescription = label }
        .padding(8.dp).clip(CircleShape).background(if (isSelected) c.accent else c.separator)
        .padding(if (isSelected) 3.dp else 1.dp).clip(CircleShape).background(Color(color)))
}

/** Readable name of a PDF annotation type for the "selected" hint. */
@Composable
internal fun annotName(subtype: String): String = stringResource(when (subtype) {
    "Stamp" -> R.string.an_stamp; "Ink" -> R.string.an_ink; "FreeText" -> R.string.an_text
    "Square", "Circle", "Line", "Polygon", "PolyLine" -> R.string.an_shape
    "Highlight" -> R.string.highlight; "Underline" -> R.string.underline; "StrikeOut" -> R.string.strikeout
    "Squiggly" -> R.string.an_markup
    "Text" -> R.string.an_note; else -> R.string.an_other
})

/** "Save as" for any type: the file name and MIME type are given per call. */
class CreateAnyDocument : androidx.activity.result.contract.ActivityResultContract<Pair<String, String>, android.net.Uri?>() {
    override fun createIntent(context: android.content.Context, input: Pair<String, String>) =
        android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).addCategory(android.content.Intent.CATEGORY_OPENABLE)
            .setType(input.second).putExtra(android.content.Intent.EXTRA_TITLE, input.first)
    override fun parseResult(resultCode: Int, intent: android.content.Intent?) = if (resultCode == android.app.Activity.RESULT_OK) intent?.data else null
}

/** "12" or "12.5" – a PDF point size for the edit toolbar */
internal fun formatPt(v: Float): String = if (v % 1f == 0f) v.toInt().toString() else "%.1f".format(java.util.Locale.ROOT, v)
