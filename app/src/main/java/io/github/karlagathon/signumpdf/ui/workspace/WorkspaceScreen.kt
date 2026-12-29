package io.github.karlagathon.signumpdf.ui.workspace

import io.github.karlagathon.signumpdf.ui.read.PageTag180
import io.github.karlagathon.signumpdf.ui.read.QuickMarks180
import io.github.karlagathon.signumpdf.ui.v159.Lens159
import io.github.karlagathon.signumpdf.ui.v159.Touched159
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import io.github.karlagathon.signumpdf.ui.theme.champagne
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import kotlin.math.roundToInt
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.filled.Star
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Description
import androidx.compose.ui.semantics.selected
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
import io.github.karlagathon.signumpdf.ui.components.SearchBar156
import kotlinx.coroutines.flow.first
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.read.Gap182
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

/** 1.6.1: from [a] to [b]; in a table only the column of [anchor], with the whole of its first and last cell */
fun span161(sc: PageScan, page: Int, a: Int, b: Int, anchor: Int): TextSel {
    val c = io.github.karlagathon.signumpdf.pdf.Column161
    val band = c.band(sc.chars, anchor, if (anchor == a) b else a) ?: return TextSel(page, a, b)
    return TextSel(page, c.cell(sc.chars, a).first, c.cell(sc.chars, b).last, band)
}

fun selectionText(sc: PageScan, sel: TextSel): String {
    val n = sel.norm(); val sb = StringBuilder(); var before: io.github.karlagathon.signumpdf.pdf.CharBox? = null
    for (c in io.github.karlagathon.signumpdf.pdf.Column161.pick(sc.chars, n.a, n.b, n.band)) {
        before?.let { if (c.run != it.run) sb.append('\n') else if (c.spaceBefore) sb.append(' ') }
        sb.append(c.text); before = c
    }
    return sb.toString()
}

fun selectionLines(sc: PageScan, sel: TextSel): List<io.github.karlagathon.signumpdf.pdf.RectF2> {
    val n = sel.norm()
    return io.github.karlagathon.signumpdf.pdf.Column161.pick(sc.chars, n.a, n.b, n.band).groupBy { it.run }.values.map { l ->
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

/** 1.5.9: a small drawing (a signature) is also hit between its strokes, not only on the line */
internal fun hitInk159(o: Overlay, x: Float, y: Float): Boolean = o.kind == OverlayKind.INK && o.w * o.h < 60_000f && hitOverlay(o.copy(kind = OverlayKind.RECT), x, y)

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
    // 1.5.1 (owner 21.12.2026): a document opens where it was left (remembered per file), with a short note
    val resume151 = remember(s.id) {
        if (s.lastPage > 0) 0 else (s.sourceUri?.let { Prefs.pagePosition(it.toString()) } ?: 0).coerceIn(0, (s.geoms.size - 1).coerceAtLeast(0))
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (if (resume151 > 0) resume151 else s.lastPage).coerceAtMost((s.geoms.size - 1).coerceAtLeast(0)))
    // 1.5.6: back from Reading or Smart Read the document is on the page that was read there
    val wanted156 = remember(s.id) { if (resume151 > 0) resume151 else s.lastPage }
    LaunchedEffect(s.id) { if (wanted156 != listState.firstVisibleItemIndex && wanted156 in s.geoms.indices) listState.scrollToItem(wanted156) }
    LaunchedEffect(s.id) { if (resume151 > 0) App.toast(App.str(R.string.d151_resumed, resume151 + 1)) }
    // 1.8.2: opened as the document itself is a choice too, so nothing else opens by itself; and what Back in another view asked for
    androidx.compose.runtime.SideEffect { s.seen182 = true }
    LaunchedEffect(s.id) { if (!s.wayOpened157 && io.github.karlagathon.signumpdf.ui.read.View182.chosen(s)?.kind == io.github.karlagathon.signumpdf.ui.read.Kind182.SCROLL) s.wayOpened157 = true }
    LaunchedEffect(App.pendingNotes151) { if (App.pendingNotes151 == s.id) { App.pendingNotes151 = null; st.dialog = Dlg.Annotations } }
    var docSize157 by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val hScroll = rememberScrollState()
    val zoomGeo = remember(listState, hScroll) { ZoomGeo(listState, hScroll, scope) }
    var overflow by remember { mutableStateOf(false) }
    // the bottom bar always starts at its first button when what it shows changes (e.g. Remove after a tap)
    val barScroll = rememberScrollState()
    LaunchedEffect(st.annotSel, st.nativeSel, st.selected, st.pendingPlace, st.tool) { barScroll.scrollTo(0) }
    var showEditingTools by rememberSaveable(s.id) {
        mutableStateOf(scr.mode in setOf(WsMode.EDIT, WsMode.SIGN, WsMode.ANNOTATE))
    }
    // 1.5.1 (owner 21.12.2026, "Čitanje i Uređivanje"): a document opened just to read starts as clean reading —
    // only the three icons on the right; their three dots bring the bars back
    var fullScreen by rememberSaveable(s.id) { mutableStateOf(scr.mode == WsMode.VIEW && scr.action == StartAction.NONE) }
    // 1.5.3 (mockups "Čitanje tačkice" / "Lepeza"): the small dots, their fan, and whether the bars came from Tools
    var dots153 by rememberSaveable(s.id) { mutableStateOf(true) }
    var bars153 by rememberSaveable(s.id) { mutableStateOf(false) }
    // 1.5.7 (owner 22.12.2026, mockup "Položeno čitanje"): lying down every document is ready to read at once — the text from
    // edge to edge on the whole screen, and the three dots offer everything for reading
    val flat157 = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val reading157 = flat157 && (fullScreen || st.editing153)
    val trimOn157 = reading157 && !st.whole157
    val trim157 = io.github.karlagathon.signumpdf.ui.read.rememberTrim157(s.renderer, s.geoms, trimOn157, listState.firstVisibleItemIndex)
    var looking157 by remember(s.id) { mutableStateOf(false) }
    val lookBar157 = remember { io.github.karlagathon.signumpdf.ui.read.LookSpot157() }
    val readKey157 = s.sourceUri?.toString() ?: s.id
    LaunchedEffect(reading157) { if (!reading157) { looking157 = false } }
    // the way of reading that was chosen last (page turn, two pages …) opens by itself, once for a document
    val tablet158 = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp >= 600
    LaunchedEffect(s.id, reading157) {
        // 1.5.8 (owner 23.12.2026): on a phone the first turn always shows the large text from edge to edge; two pages or a whole
        // page would be tiny there and open only when they are chosen. A tablet keeps its last way.
        if (reading157 && !st.editing153 && tablet158 && !s.wayOpened157 && scr.mode == WsMode.VIEW && scr.action == StartAction.NONE && App.top == scr) {
            s.wayOpened157 = true
            if (io.github.karlagathon.signumpdf.ui.read.ReaderPrefs.layout(readKey157, true) != io.github.karlagathon.signumpdf.ui.read.ReaderLayout.VERTICAL) App.go(Screen.Reader(s.id))
        }
    }
    val window157 = androidx.activity.compose.LocalActivity.current?.window
    androidx.compose.runtime.DisposableEffect(window157, reading157) {
        val ctl = if (reading157) window157?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView) } else null
        ctl?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        onDispose { ctl?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
    }
    // the same place on the page when the white edges go or come back
    val place157 = remember(s.id) { floatArrayOf(0f, 0f) }
    val trimmed157 = trimOn157 && trim157.ready
    // 1.5.9: placed objects are never cut off; while editing the empty rest of a page can be used, but no page in sight is pushed away
    val held159 = heldPages159(st, listState)
    fun frame159(i: Int) = io.github.karlagathon.signumpdf.ui.read.with159(trim157.of(i), st.overlays.filter { it.page == i }, s.geoms.getOrNull(i), st.editing153 && i !in held159)
    // 1.5.9: kept as a share of the whole page, so it is the same line with and without the white edges
    LaunchedEffect(listState, trimmed157, flat157) {
        val page = place157[0].toInt(); val part = place157[1]
        fun frame(i: Int) = if (trimmed157) frame159(i) else io.github.karlagathon.signumpdf.ui.read.Trim157.WHOLE
        androidx.compose.runtime.withFrameNanos { }
        if (part > 0f) listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == page }?.let { listState.scrollToItem(page, io.github.karlagathon.signumpdf.ui.read.Spot159.offset(part, frame(page), it.size)) }
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }.collect { (i, o) ->
            listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == i }?.let { place157[0] = i.toFloat(); place157[1] = io.github.karlagathon.signumpdf.ui.read.Spot159.share(o, frame(i), it.size) } }
    }
    fun loadScan(page: Int, then: (PageScan) -> Unit = {}) {
        val key = st.scanKey(page)
        st.scans[key]?.let { then(it); return }
        val rev = s.current.rev
        scope.launch {
            val sc = runCatching { withContext(Dispatchers.IO) { PdfEngine.scanPage(rev, page) } }.getOrNull()
            if (sc != null) { st.scans[key] = sc; if (rev == s.current.rev) then(sc) }
        }
    }
    // 1.6.8: closing a magnifier that a reading view opened leads back to that view
    // 1.8.0: from a reading view for one thing; when it is done he is back there
    var back180 by remember(s.id) { mutableStateOf<Screen?>(null) }
    var lensBack168 by remember(s.id) { mutableStateOf<Screen?>(null) }
    fun closeLens168() {
        st.lens159 = false
        val back = lensBack168
        if (back != null) { lensBack168 = null; st.textSel = null; App.go(back) }
    }
    fun cleanPage153() { fullScreen = true; dots153 = true; bars153 = false }
    val readerIdle = st.mode != WsMode.REDACT && st.tool == Tool.SELECT && !showEditingTools && !st.editing153 &&
        st.textSel == null && st.inlineEdit == null && !st.placingText && st.pendingPlace == null &&
        st.pendingField == null && st.selected == null && st.annotSel == null && st.nativeSel == null && st.nativeEdit == null &&
        !st.fillSession && st.sfRun == null && !st.formEditMode
    /** page layout: a fill session keeps the layout that was active when it started (no jumps) */
    // 1.4.4: selecting / placing objects no longer changes the page layout (no jump when an object is tapped);
    // only typing, drawing, filling and Edit Form use the full-width layout
    val fitWholePage = (st.mode != WsMode.REDACT && st.tool == Tool.SELECT && !showEditingTools && st.newTextDraft == null &&
        st.nativeEdit == null && st.inlineEdit == null && !st.fillSession && st.sfRun == null && !st.formEditMode) ||
        (st.fillSession && st.fillFit)
    /** id of the shape / mark whose properties panel is open (1.2.2) */
    var symbolPanel by remember { mutableStateOf<String?>(null) }
    // Uredi v2: the watermark being set up in Insert › Watermark, and where the document area starts on screen
    val wmDraft = remember { WmDraft() }
    var docOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var speaking by remember { mutableStateOf(false) }
    val speaker = remember { lazy { Speaker(ctx).also { sp -> sp.onState = { speaking = it } } } }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { if (speaker.isInitialized()) speaker.value.shutdown() } }

    LaunchedEffect(s.draftWriteFailed, s.partialHistory) {
        if (s.draftWriteFailed) App.info = App.str(R.string.draft_write_failed)
        else if (s.partialHistory) App.info = App.str(R.string.draft_history_partial)
    }
    val actions = remember(st) { DocActions(st, ctx) }

    /** Smart edit zoom (1.2.2): only when the text is too small to edit comfortably; anchored at the text. */
    /** 1.4.2 (owner 16.12.2026): the object's centre is over the next / previous page → the same object on that page */
    /**
     * 1.4.4 Smart Snap: only a pure move (same size and angle as before the gesture) is pulled lightly onto the
     * edges / centres of the other objects and the page centre; guides show only while dragging (Settings › Smart
     * Editing). Resizing, turning and the joystick are never snapped.
     */
    fun snap144(o: io.github.karlagathon.signumpdf.pdf.Overlay, live: Boolean): io.github.karlagathon.signumpdf.pdf.Overlay {
        val before = s.current.overlays.firstOrNull { it.id == o.id }
        val g = s.geoms.getOrNull(o.page)
        if (before == null || g == null || before.w != o.w || before.h != o.h || before.rotation != o.rotation ||
            (!Prefs.snap144 && !Prefs.guides144 && !Prefs.feedback144)) { if (live) st.guides144 = null; return o }
        val scale = st.pagePlacement[o.page]?.second ?: 1f
        val r = Snap144.snap(o, s.current.overlays + Lines161.texts(st.scans[st.scanKey(o.page)], o), g.width, g.height, threshold = 10f / scale.coerceAtLeast(0.1f), pull = Prefs.snap144, rows = rows161(st, o))
        if (live) st.guides144 = if (r.aligned) Triple(o.page, r.xs, r.ys) else null
        return r.overlay
    }

    fun crossPage(o: io.github.karlagathon.signumpdf.pdf.Overlay): io.github.karlagathon.signumpdf.pdf.Overlay? {
        val g = s.geoms.getOrNull(o.page) ?: return null
        val seen = st.frame162(o.page); if (o.cy in g.height * seen[1]..g.height * seen[3]) return null
        val (origin, scale) = st.pagePlacement[o.page] ?: return null
        val sx = origin.x + o.cx * scale; val sy = origin.y + o.cy * scale
        for (p in listOf(o.page + 1, o.page - 1)) {
            val g2 = s.geoms.getOrNull(p) ?: continue
            val (o2, sc2) = st.pagePlacement[p] ?: continue
            val x2 = (sx - o2.x) / sc2; val y2 = (sy - o2.y) / sc2
            val seen2 = st.frame162(p)
            if (y2 in g2.height * seen2[1]..g2.height * seen2[3] && x2 in -o.w..(g2.width + o.w)) {
                val moved = o.copy(page = p, cx = x2, cy = y2, w = o.w * scale / sc2, h = o.h * scale / sc2,
                    fontSize = if (o.kind == io.github.karlagathon.signumpdf.pdf.OverlayKind.TEXT) o.fontSize * scale / sc2 else o.fontSize)
                return PageBounds.keepInside(moved, null, g2)
            }
        }
        return null
    }
    fun leavingPage(o: io.github.karlagathon.signumpdf.pdf.Overlay, g: io.github.karlagathon.signumpdf.pdf.PageGeom) =
        st.frame162(o.page).let { (o.cy > g.height * it[3] && o.page + 1 < s.geoms.size) || (o.cy < g.height * it[1] && o.page > 0) }

    fun autoZoomFor(page: Int, xPt: Float, yPt: Float, fontPt: Float) {
        val g = s.geoms.getOrNull(page) ?: return
        val z0 = st.zoom
        val dp = zoomGeo.glyphPx(page, fontPt, g.width, z0) / ctx.resources.displayMetrics.density
        val z1 = TextEditMath.editZoom(dp, z0, 4f)
        if (z1 > z0 + 0.01f && zoomGeo.focus(page, xPt, yPt, g.width, z0, z1)) { st.zoom = z1; st.autoZoom = z0 to z1 }
        // 1.4.2 (owner 16.12.2026: "the zoom pulls what I edit out of focus"): once the keyboard and the menu have
        // settled, bring the text back to a third from the top, horizontally in the middle
        scope.launch {
            kotlinx.coroutines.delay(420)
            zoomGeo.center(page, xPt, yPt, g.width, st.zoom)
        }
    }

    /** back to the zoom before editing – only if the user did not zoom by hand meanwhile */
    fun restoreAutoZoom(page: Int, xPt: Float, yPt: Float) {
        val a = st.autoZoom ?: return
        st.autoZoom = null
        if (kotlin.math.abs(st.zoom - a.second) > 0.01f) return
        val g = s.geoms.getOrNull(page) ?: return
        if (zoomGeo.focus(page, xPt, yPt, g.width, a.second, a.first)) st.zoom = a.first
    }
    // 1.8.0 (owner 27.12.2026: "the page may come 20-30 % nearer"): a menu that was called brings the chosen thing a little
    // nearer and the old view comes back afterwards; not when the user had zoomed himself. The joystick comes by itself, it never moves the page
    androidx.compose.runtime.DisposableEffect(listState) { st.move185 = { by -> val went = listState.animateScrollBy(by); val rest = by - went
        // the document ends here: the paper itself is lifted for as long as the menu is open
        if (kotlin.math.abs(rest) > 1f && st.editing153 && st.bar179) { val from = st.lift185; val most = listState.layoutInfo.viewportSize.height * .8f; val to = (from - rest).coerceIn(-most, most)
            androidx.compose.animation.core.animate(from, to) { v, _ -> st.lift185 = v }; went + from - to } else went }; onDispose { st.move185 = null } }
    LaunchedEffect(st.glow185) { if (st.glow185 != null) { kotlinx.coroutines.delay(1500); st.glow185 = null } }
    val menu180 = st.editing153 && st.bar179 && st.newTextDraft == null && st.nativeEdit == null
    LaunchedEffect(menu180, st.lift185 != 0f) { if (!menu180 && st.lift185 != 0f) { kotlinx.coroutines.delay(260); androidx.compose.animation.core.animate(st.lift185, 0f) { v, _ -> st.lift185 = v }; st.lift185 = 0f } }
    LaunchedEffect(menu180) {
        if (menu180) {
            val at = st.near180() ?: return@LaunchedEffect; val g = s.geoms.getOrNull(at.first) ?: return@LaunchedEffect
            // lying there is only a strip left: the chosen thing comes up into it
            if (flat157) { zoomGeo.reveal(at.first, at.second, at.third, g.width, st.zoom, .19f)
                // 1.8.5: the menu asks again where it stands now, otherwise it lay on it (found on a small phone lying)
                androidx.compose.runtime.withFrameNanos { }; st.look185?.invoke(); return@LaunchedEffect }
            val z0 = st.zoom; if (st.autoZoom != null || z0 !in .98f..1.02f) return@LaunchedEffect
            var z = z0
            for (i in 1..NEAR180_STEPS) { androidx.compose.runtime.withFrameNanos { }; if (kotlin.math.abs(st.zoom - z) > .001f) return@LaunchedEffect
                val n = z0 + (NEAR180 - 1f) * z0 * i / NEAR180_STEPS; if (!zoomGeo.focus(at.first, at.second, at.third, g.width, z, n)) break; st.zoom = n; z = n }
            if (z > z0) st.menuZoom180 = NearZoom180(at.first, at.second, at.third, z0, z)
        } else {
            val m = st.menuZoom180 ?: return@LaunchedEffect
            // typing or the other menu may follow at once: then the page stays where it is
            kotlinx.coroutines.delay(260); st.menuZoom180 = null
            if (st.autoZoom != null || kotlin.math.abs(st.zoom - m.to) > .01f) return@LaunchedEffect
            val g = s.geoms.getOrNull(m.page) ?: return@LaunchedEffect; var z = m.to
            for (i in 1..NEAR180_STEPS) { androidx.compose.runtime.withFrameNanos { }; if (kotlin.math.abs(st.zoom - z) > .001f) return@LaunchedEffect
                val n = m.to + (m.from - m.to) * i / NEAR180_STEPS; if (!zoomGeo.focus(m.page, m.x, m.y, g.width, z, n)) { st.zoom = m.from; break }; st.zoom = n; z = n }
        }
    }
    actions.onEditZoom = { page, x, y, pt -> autoZoomFor(page, x, y, pt) }
    // 1.4.2: tapping an object shows its handles at once; the menu waits behind the ⋯
    LaunchedEffect(st.selected) { st.objectMenuClosed = st.selected != null && st.selected != st.keepMenuFor; if (st.selected == null) st.keepMenuFor = null }

    // ---------------- 1.2.3 one interaction controller for real form fields (items 19, 20, 22, 23)
    LaunchedEffect(s.current.rev) {
        val rev = s.current.rev
        if (st.formWidgets[rev.name] == null) {
            val list = withContext(Dispatchers.IO) { runCatching { io.github.karlagathon.signumpdf.pdf.FormEngine.widgets(rev) }.getOrDefault(emptyList()) }
            st.formWidgets[rev.name] = list
            st.lastWidgets = list
        } else st.lastWidgets = st.formWidgets[rev.name].orEmpty()
        // keep the Edit Form selection on the same widget after an edit (or drop it when it is gone)
        val want = st.formSelectKey ?: st.formSel?.key
        st.formSel = want?.let { k -> st.widgetsNow()?.firstOrNull { it.key == k } }
        if (io.github.karlagathon.signumpdf.BuildConfig.DEBUG) android.util.Log.d("SIGNUM_TAP", "rev ${rev.name} want=$want sel=${st.formSel?.key} keys=${st.widgetsNow()?.joinToString { it.key }}")
        st.formSelectKey = null
        st.formLive = null
    }

    fun fieldFailed(e: Throwable) {
        when (e) {
            is io.github.karlagathon.signumpdf.pdf.UnsupportedEditException -> App.toast(App.str(R.string.err_unsupported_edit))
            is SecurityException -> st.dialog = Dlg.Restricted
            else -> App.fail(e)
        }
    }

    /** writes one real field value (/V, /AS, appearance) as its own undo step; never an overlay */
    fun commitField(w: io.github.karlagathon.signumpdf.pdf.FormWidget, change: io.github.karlagathon.signumpdf.pdf.FieldChange) {
        if (s.info?.canFill == false) { st.dialog = Dlg.Restricted; return }
        scope.launch {
            try {
                s.commitNative(label = io.github.karlagathon.signumpdf.data.HistoryLabel(R.string.history_field_filled, w.page, w.label.take(40)),
                    access = io.github.karlagathon.signumpdf.data.DocumentAccess.FILL) { a, b ->
                    io.github.karlagathon.signumpdf.pdf.FormEngine.fill(a, b, mapOf(w.field to change))
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) { fieldFailed(e) }
        }
    }

    /** the typed value is accepted when the user moves on (next field, other tool, Done, Back) – item 22 */
    fun commitFieldEdit(): Boolean {
        val e = st.fieldEdit ?: return false
        st.fieldEdit = null
        if (e.text != e.w.value || e.align != e.w.align)
            commitField(e.w, io.github.karlagathon.signumpdf.pdf.FieldChange.Text(e.text, e.align.takeIf { it != e.w.align }))
        return true
    }

    fun revealField(w: io.github.karlagathon.signumpdf.pdf.FormWidget) {
        val g = s.geoms.getOrNull(w.page) ?: return
        scope.launch { zoomGeo.reveal(w.page, w.bounds.left, w.bounds.top, g.width, st.zoom) }
    }

    fun beginFill() {
        if (!st.fillSession) { st.fillSession = true; st.fillFit = readerIdle }
        st.selected = null; st.textSel = null; st.annotSel = null; st.nativeSel = null; st.choicePick = null; st.region146 = null
    }

    /** a tap on a real form field in neutral mode: keyboard, toggle, choice list or signature – at once */
    fun openField(w: io.github.karlagathon.signumpdf.pdf.FormWidget) {
        if (s.info?.canFill == false) { st.dialog = Dlg.Restricted; return }
        if (w.readOnly) { App.toast(App.str(R.string.field_read_only)); return }
        beginFill()
        when (w.kind) {
            io.github.karlagathon.signumpdf.pdf.WidgetKind.TEXT -> st.fieldEdit = FieldEdit(w, w.value, s.current.rev)
            io.github.karlagathon.signumpdf.pdf.WidgetKind.CHECKBOX -> commitField(w, io.github.karlagathon.signumpdf.pdf.FieldChange.Check(w.export ?: w.onValue ?: "Yes", !w.checked))
            io.github.karlagathon.signumpdf.pdf.WidgetKind.RADIO -> (w.export ?: w.onValue)?.let { v -> if (!w.checked) commitField(w, io.github.karlagathon.signumpdf.pdf.FieldChange.Radio(v)) }
            io.github.karlagathon.signumpdf.pdf.WidgetKind.COMBO, io.github.karlagathon.signumpdf.pdf.WidgetKind.LIST ->
                if (w.options.isEmpty()) App.toast(App.str(R.string.err_unsupported_edit)) else st.choicePick = w
            io.github.karlagathon.signumpdf.pdf.WidgetKind.SIGNATURE ->
                if (w.value.isNotEmpty()) App.toast(App.str(R.string.field_signed)) else st.dialog = Dlg.SignatureSpot(w.page, w.bounds)
            else -> App.toast(App.str(R.string.err_unsupported_edit))
        }
    }

    /** fill order without repeating a radio group for each of its buttons */
    fun fillOrderKeys(): List<String> = io.github.karlagathon.signumpdf.pdf.FormEngine.fillOrder(st.widgetsNow() ?: st.lastWidgets)
        .distinctBy { if (it.kind == io.github.karlagathon.signumpdf.pdf.WidgetKind.RADIO) it.field else it.key }.map { it.key }

    fun widgetByKey(k: String?): io.github.karlagathon.signumpdf.pdf.FormWidget? = k?.let { key ->
        (st.widgetsNow() ?: st.lastWidgets).firstOrNull { it.key == key } ?: st.lastWidgets.firstOrNull { it.key == key }
    }

    // next update: "Go back" from the empty-field check lands on the field itself (text fields open the keyboard)
    st.goToMissing = { m ->
        val w = widgetByKey(m.key)
        if (w == null) scope.launch { listState.animateScrollToItem(m.page.coerceIn(0, (s.geoms.size - 1).coerceAtLeast(0))) }
        else {
            revealField(w)
            when (w.kind) {
                io.github.karlagathon.signumpdf.pdf.WidgetKind.CHECKBOX, io.github.karlagathon.signumpdf.pdf.WidgetKind.RADIO -> beginFill()
                else -> openField(w)
            }
        }
    }

    /** keyboard Next: accept this field and continue with the next one (also on the next page) */
    fun nextField() {
        val e = st.fieldEdit ?: return
        val active = st.sfRun
        commitFieldEdit()
        if (active != null) {
            val next = active.copy(index = active.index + 1, applied = active.applied + 1)
            if (next.current == null) {
                st.sfRun = null
                App.toast(App.str(R.string.sf_run_done, next.applied, next.skipped))
            } else { st.sfRun = next; widgetByKey(next.current)?.let { revealField(it) } }
            textKeyboard?.hide()
            return
        }
        val order = fillOrderKeys()
        val i = order.indexOf(e.w.key)
        val next = order.getOrNull(i + 1)?.let { widgetByKey(it) }
        if (next == null) { textKeyboard?.hide(); return }
        revealField(next)
        if (next.kind == io.github.karlagathon.signumpdf.pdf.WidgetKind.TEXT) st.fieldEdit = FieldEdit(next, next.value, s.current.rev)
        else textKeyboard?.hide()
    }

    /** Done: one tap ends the whole fill session; required fields left empty are named, nothing is discarded */
    fun endFill() {
        commitFieldEdit()
        st.choicePick = null
        st.sfRun = null
        st.smartTap = false
        st.fillSession = false
        textKeyboard?.hide()
        val empty = (st.widgetsNow() ?: st.lastWidgets).filter { it.required && !it.readOnly && it.value.isBlank() &&
            it.kind != io.github.karlagathon.signumpdf.pdf.WidgetKind.SIGNATURE }.distinctBy { it.field }
        if (empty.isNotEmpty()) App.toast(App.str(R.string.fill_required_left, empty.size))
    }

    /** Continuous Smart Fill (item 19): activated once, then field after field until Done */
    fun startSmartRun(from: io.github.karlagathon.signumpdf.pdf.FormWidget?) {
        if (s.info?.canFill == false) { st.dialog = Dlg.Restricted; return }
        val order = fillOrderKeys()
        if (order.isEmpty()) { App.toast(App.str(R.string.sf_no_form_fields)); return }
        commitFieldEdit()
        st.smartTap = false; st.smartPick = null
        beginFill()
        val start = from?.let { f -> order.indexOfFirst { k -> k == f.key || (f.kind == io.github.karlagathon.signumpdf.pdf.WidgetKind.RADIO && k.substringBefore('#') == f.field) } }
            ?.takeIf { it >= 0 } ?: 0
        st.sfRun = SmartFillRun(order, start); st.sfHidden = false
        widgetByKey(order[start])?.let { revealField(it) }
    }

    fun runStep(applied: Boolean) {
        val run = st.sfRun ?: return
        val next = run.copy(index = run.index + 1, applied = run.applied + if (applied) 1 else 0, skipped = run.skipped + if (applied) 0 else 1)
        if (next.current == null) {
            st.sfRun = null
            App.toast(App.str(R.string.sf_run_done, next.applied, next.skipped))
        } else { st.sfRun = next; widgetByKey(next.current)?.let { revealField(it) } }
    }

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
        // 1.3.7 beta: the field gets the user's last confirmed font, style and colour; the size is the remembered one
        // when the user ever chose one, otherwise fitted to the field's line
        fun custom() = st.startNewText(pick.page, t.left, t.top,
            NewTextStyle.decode(io.github.karlagathon.signumpdf.data.Prefs.lastTextStyle)
                ?.takeIf { s0 -> DocumentFonts.catalog.any { it.id == s0.familyId } }
                ?: NewTextStyle(DocumentFonts.DEFAULT_ID, fontPt, false, false, 0xFF000000.toInt()))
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

    // A tab can be composed again after switching documents or returning from a reader. 1.5.6: an order is taken off the
    // screen once it is carried out — before, a document that had been opened already skipped every later one (Edit,
    // Translate and OCR from Smart Read did nothing)
    LaunchedEffect(s, scr.action) {
        if (scr.action == StartAction.NONE) return@LaunchedEffect
        if (App.top == scr) App.replace(scr.copy(action = StartAction.NONE))
        // 1.8.5: taking the order off the screen starts this effect anew; what was begun is finished all the same
        scope.launch {
        back180 = io.github.karlagathon.signumpdf.ui.read.Back180.take(s.id)
        // 1.6.8: a reading view asked for the magnifier or for Edit at one place of one page
        val jump = if (scr.action == StartAction.EDIT || scr.action == StartAction.LENS) io.github.karlagathon.signumpdf.ui.read.Hand168.take(s.id) else null
        if (jump != null && jump.page in s.geoms.indices) {
            listState.scrollToItem(jump.page)
            repeat(3) { androidx.compose.runtime.withFrameNanos { } }
            st.pagePlacement[jump.page]?.let { (o, k) -> listState.scrollBy(o.y + jump.y * k - docOrigin.y - listState.layoutInfo.viewportSize.height * .3f) }
            repeat(2) { androidx.compose.runtime.withFrameNanos { } }
        }
        fun choose(sc: PageScan, page: Int, j: io.github.karlagathon.signumpdf.ui.read.Jump168) {
            val a = io.github.karlagathon.signumpdf.ui.v159.LensMath159.near(sc, j.x, j.y) ?: return
            val b = io.github.karlagathon.signumpdf.ui.v159.LensMath159.near(sc, j.x2, j.y2) ?: a
            st.textSel = TextSel(page, minOf(wordAt(sc, a).first, wordAt(sc, b).first), maxOf(wordAt(sc, a).second, wordAt(sc, b).second))
        }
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
            StartAction.TRANSLATE -> App.launchBusy(App.str(R.string.loading)) { actions.pageTexts().let { t -> st.dialog = Dlg.TranslatePick(t.joinToString("\n\n").take(20000), t) } }
            StartAction.EDIT -> if (st.startEditing153(quick = back180 != null)) { fullScreen = false; st.one159 = null; val move = io.github.karlagathon.signumpdf.ui.read.Hand180.take()
                io.github.karlagathon.signumpdf.ui.read.Hand185.take(s.id)?.let { id -> if (st.overlays.any { it.id == id }) st.selected = id }
                if (jump != null && jump.chosen) loadScan(jump.page) { choose(it, jump.page, jump); if (back180 != null) { val ts = st.textSel; if (move && ts != null) { st.wantMove179 = true; actions.liftSelection(ts) } else st.bar179 = true } } }
            StartAction.MARK -> { cleanPage153(); if (s.info?.canAnnotate == true) { st.markBar154.side = 0; st.marking154 = true; st.markTool154 = io.github.karlagathon.signumpdf.ui.components.MarkTool154.HIGHLIGHT } else st.dialog = Dlg.Restricted }
            StartAction.TOOLS -> { fullScreen = false; bars153 = true }
            StartAction.DIAL_TOOLS -> { cleanPage153(); st.sheet = true }
            // 1.7.9: the icons of Reading and Smart Read
            StartAction.DIAL_SAVE -> { cleanPage153(); st.one159 = "save" }
            StartAction.DIAL_SHARE -> { cleanPage153(); actions.shareChecked() }
            StartAction.DIAL_PRINT -> { cleanPage153(); actions.print() }
            StartAction.DIAL_VERSIONS -> { cleanPage153(); st.dialog = Dlg.Versions }
            StartAction.DIAL_PLUS -> { cleanPage153(); st.one159 = "insert" }
            StartAction.DIAL_TEXT -> cleanPage153()
            StartAction.DIAL_SHAPES -> { cleanPage153(); st.dock144 = "shapes" }
            StartAction.DIAL_MOVE -> if (st.startEditing153(quick = true)) { fullScreen = false; dots153 = true; st.one159 = null; st.dock144 = "move" }
            StartAction.LENS -> { cleanPage153()
                if (jump != null) { st.lensAt159 = Triple(jump.page, jump.x, jump.y); lensBack168 = jump.back
                    if (jump.chosen) loadScan(jump.page) { choose(it, jump.page, jump) } }
                st.lens159 = true }
            StartAction.NONE -> Unit
        }
        }
    }
    // periodic autosave of the working state (crash / battery-death recovery); cheap: only a small JSON is written
    // 1.4.4 Settings › Document Protection: Automatic Recovery (on) every N seconds (10) while there are changes;
    // the copy is private, local, never listed in Favourites / Recents / Files
    LaunchedEffect(s) {
        while (true) {
            kotlinx.coroutines.delay(Prefs.recoverySeconds144.coerceIn(5, 300) * 1000L)
            if (Prefs.autoRecovery144 && (s.dirty || s.current.overlays.isNotEmpty())) s.persistDraft()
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
    LaunchedEffect(listState) { snapshotFlow { listState.firstVisibleItemIndex }.collect { s.lastPage = it; s.sourceUri?.let { u -> Prefs.setPagePosition(u.toString(), it); Prefs.setPageCount151(u.toString(), s.geoms.size) } } }

    // in edit mode show editable lines/images of visible pages
    LaunchedEffect(st.mode, s.current.rev, listState.firstVisibleItemIndex, st.marking154) {
        if (!readerIdle || st.marking154) {
            val f = listState.firstVisibleItemIndex
            (f..(f + 2)).filter { it < s.geoms.size }.forEach { loadScan(it) }
        }
    }

    // 1.5.9: numbers, dates, addresses … of the pages in view, looked for once the page rests. Only the text of the PDF itself, on the phone.
    val touch159 = io.github.karlagathon.signumpdf.data.Prefs.touch159 && readerIdle && !st.marking154 && !st.lens159 && !s.pendingRedaction && !st.search156.open && s.info?.canCopy != false
    LaunchedEffect(s.current.rev, listState.firstVisibleItemIndex, listState.isScrollInProgress, touch159, s.geoms.size) {
        if (!touch159 || listState.isScrollInProgress) return@LaunchedEffect
        // on a busy phone the page may not stand there yet: looked again a few times; every page is read once
        val asked = HashSet<String>()
        for (turn in 0..4) {
            kotlinx.coroutines.delay(if (turn == 0) 350L else 1500L)
            val pages = listState.layoutInfo.visibleItemsInfo.map { it.index }.filter { it in s.geoms.indices }
            val open = pages.filter { !st.spots159.containsKey(st.scanKey(it)) }
            if (pages.isNotEmpty() && open.isEmpty()) return@LaunchedEffect
            for (page in open) {
                val key = st.scanKey(page)
                if (asked.add(key)) loadScan(page) { sc -> scope.launch {
                    val monthFirst = java.util.Locale.getDefault().country == "US"
                    st.spots159[key] = withContext(Dispatchers.Default) { runCatching { io.github.karlagathon.signumpdf.pdf.Touch159.spots(sc, monthFirst) }.getOrDefault(emptyList()) } } }
            }
        }
    }
    LaunchedEffect(s.current) { st.touched159 = null }
    LaunchedEffect(readerIdle, st.dialog) { if (!readerIdle || st.dialog != null) st.touched159 = null }

    fun place(o: Overlay, page: Int, x: Float, y: Float) {
        val g = s.geoms[page]
        st.add(o.copy(page = page, cx = x.coerceIn(0f, g.width), cy = y.coerceIn(0f, g.height)))
        st.pendingPlace = null; st.copied161 = false; st.tool = Tool.SELECT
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
            NewTextStyle.remember(st2)
            val (w, h) = OverlayRender.measureText(ctx, draft.text, st2.size, st2.bold, st2.familyId, st2.italic)
            st.update(existing.copy(align = if (draft.align >= 0) draft.align else existing.align, text = draft.text, fontSize = st2.size, bold = st2.bold, italic = st2.italic, color = st2.color,
                fontFamilyId = st2.familyId, underline = st2.underline, strike = st2.strike, highlight = st2.highlight, w = w, h = h, cx = draft.x + w / 2, cy = draft.y + h / 2,
                rotation = existing.rotation))
            st.selected = id
            cancelNewText()
            // 1.4.3 (owner 16.12.2026): the tap beside the text only saves it — no new empty box; a new text only
            // when the user picks Text again
            st.textChain = false; st.newTextStyle = null; if (st.tool == Tool.TEXT) st.tool = Tool.SELECT
            scope.launch {
                val supported = withContext(Dispatchers.IO) { PdfEngine.supportsDocumentText(draft.text, st2.familyId, st2.bold, st2.italic) }
                if (!supported) App.toast(App.str(R.string.text_font_missing_glyph))
            }
            return
        }
        if (draft.text.isBlank()) { cancelNewText(); return }
        if (s.info?.canModify != true || s.current.rev != draft.revision || !actions.redactionGate()) return
        val style = draft.style
        NewTextStyle.remember(style)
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
                fontFamilyId=style.familyId,italic=style.italic,underline=style.underline,strike=style.strike,highlight=style.highlight,
                align=if (draft.align >= 0) draft.align else if (draft.text.contains('\n')) io.github.karlagathon.signumpdf.data.Prefs.textAlign145 else 0))
            if (s.current.overlays.any { it.id == draft.id }) {
                st.cancelNewText()
                // 1.4.0: a tap beside the text saves it and leaves it selected — move, size and turn work at once
                st.keepMenuFor = draft.id
                st.selected = draft.id
                // 1.4.3 (owner 16.12.2026): saving never opens a new empty box — the text stays selected to move
                st.textChain = false; st.newTextStyle = null; if (st.tool == Tool.TEXT) st.tool = Tool.SELECT
                textKeyboard?.hide()
            }
        }
    }

    /** Uredi v2: the one way an edit ends — keep what was typed or changed (a tap beside it, ✕, Back) */
    fun finishEditing() {
        st.paletteSub = null
        when {
            st.newTextDraft != null -> finishNewText()
            st.nativeEdit != null -> st.nativeEdit?.let { e ->
                if (e.text == e.original && e.family == null && e.size == null && e.color == null) actions.cancelNativeEdit() else actions.saveNativeEdit()
            }
            st.inlineEdit != null -> actions.applyInline()
        }
    }

    // ---------------- Edit Form (item 23): structure changes are deliberate, one undo step each
    fun formOp(label: Int, selectAfter: ((String) -> String?)? = null, op: (File, File) -> String) {
        if (s.info?.canModify != true) { st.dialog = Dlg.Restricted; return }
        App.launchBusy(App.str(R.string.applying)) {
            try {
                var pending: String? = null
                // the selection target is known before the new revision is published, so the revision effect picks it up
                s.commitNative(label = io.github.karlagathon.signumpdf.data.HistoryLabel(label)) { a, b ->
                    pending = selectAfter?.invoke(op(a, b)); st.formSelectKey = pending
                }
                val want = pending
                if (io.github.karlagathon.signumpdf.BuildConfig.DEBUG) android.util.Log.d("SIGNUM_TAP", "formOp pending=$pending now=${st.widgetsNow()?.size}")
                if (want == null) { st.formSel = null; st.formSelectKey = null }
                else {
                    // until the new revision's fields are loaded nothing is selected, so Delete / Properties can never
                    // act on the previous widget (e.g. the original right after Duplicate)
                    val now = st.widgetsNow()?.firstOrNull { it.key == want }
                    st.formSel = now
                    if (now != null) st.formSelectKey = null
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) { st.formLive = null; fieldFailed(e) }
        }
    }

    fun formMove(w: io.github.karlagathon.signumpdf.pdf.FormWidget, to: io.github.karlagathon.signumpdf.pdf.RectF2) {
        val g = s.geoms.getOrNull(w.page) ?: return
        val box = io.github.karlagathon.signumpdf.pdf.FormEngine.clampToPage(to, g)
        st.formLive = box
        formOp(R.string.history_field_moved, { w.key }) { a, b -> io.github.karlagathon.signumpdf.pdf.FormEngine.moveWidget(a, b, w.field, w.widget, box); "" }
    }

    fun formAddAt(page: Int, x: Float, y: Float, type: io.github.karlagathon.signumpdf.pdf.NewFormField) {
        val g = s.geoms.getOrNull(page) ?: return
        val (w, h) = when (type) {
            io.github.karlagathon.signumpdf.pdf.NewFormField.TEXT -> 180f to 22f
            io.github.karlagathon.signumpdf.pdf.NewFormField.MULTILINE -> 240f to 64f
            io.github.karlagathon.signumpdf.pdf.NewFormField.CHECKBOX -> 14f to 14f
            io.github.karlagathon.signumpdf.pdf.NewFormField.RADIO_GROUP -> 70f to 14f
            io.github.karlagathon.signumpdf.pdf.NewFormField.DROPDOWN -> 160f to 22f
            io.github.karlagathon.signumpdf.pdf.NewFormField.LIST -> 160f to 64f
            io.github.karlagathon.signumpdf.pdf.NewFormField.DATE, io.github.karlagathon.signumpdf.pdf.NewFormField.NUMBER -> 110f to 22f
        }
        val rect = io.github.karlagathon.signumpdf.pdf.FormEngine.clampToPage(io.github.karlagathon.signumpdf.pdf.RectF2(x, y, x + w, y + h), g)
        val base = when (type) {
            io.github.karlagathon.signumpdf.pdf.NewFormField.CHECKBOX -> "checkbox"
            io.github.karlagathon.signumpdf.pdf.NewFormField.RADIO_GROUP -> "choice_group"
            io.github.karlagathon.signumpdf.pdf.NewFormField.DROPDOWN -> "dropdown"
            io.github.karlagathon.signumpdf.pdf.NewFormField.LIST -> "list"
            io.github.karlagathon.signumpdf.pdf.NewFormField.DATE -> "date"
            io.github.karlagathon.signumpdf.pdf.NewFormField.NUMBER -> "number"
            io.github.karlagathon.signumpdf.pdf.NewFormField.MULTILINE -> "notes"
            io.github.karlagathon.signumpdf.pdf.NewFormField.TEXT -> "text"
        }
        val options = st.formAddOptions
        st.formAdd = null
        formOp(R.string.history_field_added, { name -> "$name#0" }) { a, b ->
            io.github.karlagathon.signumpdf.pdf.FormEngine.add(a, b, page, rect, type, base, options = options, count = 3)
        }
    }

    fun spotAt159(page: Int, x: Float, y: Float) = st.spots159[st.scanKey(page)]?.firstOrNull { p -> p.boxes.any { it.contains(x, y, 3f) } }

    fun onTap(page: Int, x: Float, y: Float) {
        val token = ++tapSequence
        if (io.github.karlagathon.signumpdf.BuildConfig.DEBUG) android.util.Log.d("SIGNUM_TAP", "route page=$page x=$x y=$y formEdit=${st.formEditMode} edit=${st.fieldEdit != null} widgets=${st.widgetsNow()?.size} hit=${st.widgetAt(page, x, y)?.key} tool=${st.tool} mode=${st.mode} readerIdle=$readerIdle")
        if (st.formEditMode) {
            // Edit Form: a tap places a new field, or clears the selection (widgets are picked by their own frames)
            st.formAdd?.let { t -> formAddAt(page, x, y, t); return }
            st.formSel = null; st.formLive = null
            return
        }
        if (st.choicePick != null) { st.choicePick = null; return }
        st.fieldEdit?.let { editing ->
            // item 22: a tap elsewhere accepts the typed value; a tap on another field opens it right away
            commitFieldEdit()
            st.widgetAt(page, x, y)?.takeIf { it.key != editing.w.key && st.sfRun == null }?.let { openField(it); return }
            if (st.sfRun == null) textKeyboard?.hide()
            return
        }
        // 1.3.7 beta: while text is typed a tap on the page collapses the floating menu — it never saves or discards;
        // Done / Cancel in the menu end the edit
        // Uredi v2 (owner 15.12.2026): no Done button — a tap beside the text finishes it (empty text simply goes away);
        // with the Text tool still chosen, the next tap on an empty spot starts the next text
        if (st.newTextDraft != null || st.nativeEdit != null || st.inlineEdit != null) { finishEditing(); return }
        if (st.smartPick != null) { st.smartPick = null; return }
        if (st.smartTap) {
            // a real form field starts the continuous run; any other place gets ONE offer — 1.4.0 (owner, VIKING CARE):
            // afterwards Smart Fill is off, so a tap on a free spot never opens a second list on top of the first
            val w = st.widgetAt(page, x, y)
            if (w != null && w.fillable) { startSmartRun(w); return }
            st.smartTap = false
            smartFillAt(page, x, y); return
        }
        if (st.sfRun != null) {
            st.widgetAt(page, x, y)?.takeIf { it.fillable }?.let { w -> startSmartRun(w); return }
            // 1.4.0: a tap on a free part of the page means done — the run ends, nothing filled is lost
            endFill(); st.selected = null
            return
        }
        st.newTextStyle?.let { style ->
            // 15.12.2026 (owner): a tap on a text already added SELECTS it (move, size, turn); a second tap edits it
            st.overlays.lastOrNull { it.page == page && it.kind == OverlayKind.TEXT && hitOverlay(it, x, y) }?.let { t ->
                if (st.selected == t.id) st.startEditOverlay(t, t.text.length) else { st.newTextStyle = null; st.selected = t.id }
                return
            }
            val hint = st.scans[st.scanKey(page)]?.let { sc -> io.github.karlagathon.signumpdf.pdf.DateHint.near(sc.chars,x,y) }
            st.startNewText(page,x,y,style,hint)
            return
        }
        // 1.5.3: while editing, a tap on something else picks it at once
        if (st.textSel != null) {
            val again = st.textSel?.takeIf { it.page == page && st.editing153 && s.info?.canModify == true }?.let { t -> st.scans[st.scanKey(page)]?.let { sc -> selectionLines(sc, t).any { it.contains(x, y, 2f) } } } == true
            if (again) { actions.editSelection(st.textSel!!); return }
            st.textSel = null; if (!st.editing153) return
        }
        st.pasteAt161 = null
        if (st.inlineEdit != null) { actions.applyInline(); return }
        st.pendingPlace?.let { place(it, page, x, y); return }
        st.pendingField?.let { t -> st.pendingField = null; actions.addField(page, x, y, t); return }
        if (st.note153 != null) { if (st.noteLook156 != null) st.applyNoteLook156(actions) else st.note153 = null; return }
        if (st.nativeSel != null) {
            // 1.5.3: while editing, a tap beside the picture keeps what was moved or resized and lets go of it
            if (st.editing153) { st.sub153 = null; st.closeMenus144(); st.dock144 = null; st.nativeSel?.let { actions.applyNativeImage(it, delete = false) } }
            return
        }
        val hit = st.overlays.lastOrNull { it.page == page && hitOverlay(it, x, y) } ?: st.overlays.lastOrNull { it.page == page && hitInk159(it, x, y) }
        // item 20: in neutral mode (no explicit tool) a real form field is filled directly
        if (hit == null && (st.tool == Tool.SELECT || st.tool == Tool.SELECT_TEXT) && st.mode != WsMode.REDACT) {
            st.widgetAt(page, x, y)?.let { w -> openField(w); return }
        }
        // 1.4.4: a tap on an added object selects it (handles at once), also while just reading
        if (readerIdle && hit != null && s.info?.canModify == true && st.dialog == null && !st.marking154) {
            // 1.5.9 (owner 23.12.2026): also on the clean page, after the gold check — it could not be picked again there
            if (fullScreen) { if (st.startEditing153(quick = true)) { fullScreen = false; st.one159 = null; st.selected = hit.id }; return }
            st.mode = WsMode.EDIT; st.closeMenus144(); st.selected = hit.id; return
        }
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
                    // 1.5.9: what is underlined in gold; a mark or a note on the same place stays first
                    touch159 && hit == null && annotation == null && spotAt159(page, x, y) != null -> st.touched159 = page to spotAt159(page, x, y)!!
                    st.touched159 != null -> st.touched159 = null
                    // 1.5.3: a tap never opens the bars — on the clean page it hides / shows the dots, with the bars open it hides them
                    fullScreen && annotation != null && (annotation.subtype in setOf("Text", "FreeText") || annotation.contents.isNotBlank() ||
                        // 1.5.6: a tapped mark can get another colour, also without a note
                        (st.markTool154 == null && annotation.subtype in setOf("Highlight", "Underline", "StrikeOut"))) ->
                        st.note153 = Note153(page, Notes153.kindOf(annotation.subtype), annotation.bounds, annotation.contents.trim(), annotation.date, annotation, null)
                    // 1.7.9: an open panel is closed first; the three icons on the left go and come with the dots
                    fullScreen -> if (st.dock144 != null) st.dock144 = null else dots153 = !dots153
                    hit != null -> Unit
                    annotation == null -> cleanPage153()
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
                            autoZoomFor(hit.page, hit.cx, hit.cy, hit.fontSize)
                            return
                        }
                        st.selected = hit.id; return
                    }
                    // Text tool still chosen (Uredi v2): this tap only ends the selection, the next one starts a new text
                    // 1.4.3 (owner 16.12.2026): a tap on an empty spot never starts a new text by itself
                    if (st.textChain && st.selected != null) {
                        st.selected = null; st.textChain = false; st.newTextStyle = null; if (st.tool == Tool.TEXT) st.tool = Tool.SELECT; return
                    }
                    val calm179 = st.selected == null && st.annotSel == null && st.bar144 == null && st.choice144 == null && !st.ctxMenu144 && st.group161 == null
                    // 1.4.4 Smart Commit: a tap on an empty spot confirms what was done, deselects, closes the menus and
                    // panels — and does nothing else (no word gets picked, no new text starts)
                    if (st.selected != null || st.annotSel != null || st.bar144 != null || st.choice144 != null || st.ctxMenu144) {
                        st.selected = null; st.annotSel = null; st.closeMenus144(); st.dock144 = null
                        if (!st.editing153 || st.quick179) return
                    }
                    st.selected = null
                    // a plain tap follows links, or picks an object that is already in the PDF (old signature, drawing,
                    // comment, picture) so it can be removed; text is changed via selection -> Edit
                    st.annotSel = null
                    loadScan(page) { sc ->
                        val l = if (st.editing153) null else sc.links.firstOrNull { it.bounds.contains(x, y, 2f) }
                        if (l != null) {
                            if (l.pageIndex != null) scope.launch { listState.animateScrollToItem(l.pageIndex.coerceIn(0, s.geoms.size - 1)) }
                            else if (l.uri != null) st.dialog = Dlg.Link(l.uri)
                            return@loadScan
                        }
                        // 1.4.5 item 25: an address written as plain text (no link in the PDF) — Open / Copy is offered
                        if (!st.editing153) sc.runs.firstOrNull { !it.invisible && it.bounds.contains(x, y, 2f) }?.let { run ->
                            val frac = if (run.bounds.width > 0f) (x - run.bounds.left) / run.bounds.width else 0f
                            io.github.karlagathon.signumpdf.pdf.TextLinks145.at(run.text, frac)?.let { uri ->
                                st.dialog = Dlg.Link(uri)
                                return@loadScan
                            }
                        }
                        if (s.info?.canModify == false) return@loadScan
                        scope.launch {
                            val ann = withContext(Dispatchers.IO) { runCatching { PdfTools.annotations(s.current.rev, page) }.getOrDefault(emptyList()) }
                                .lastOrNull { it.bounds.contains(x, y, 3f) }
                            if (ann != null) {
                                st.annotSel = page to ann
                                // notes and comments open with their text, ready to read or change
                                if (!st.editing153 && (ann.subtype in setOf("Text", "FreeText") || ann.contents.isNotBlank())) st.dialog = Dlg.NoteView(page, ann)
                                return@launch
                            }
                            if (st.tool == Tool.SELECT && !st.editing153 && io.github.karlagathon.signumpdf.data.Prefs.offerSignature) {
                                val spot = withContext(Dispatchers.IO) {
                                    runCatching { PdfTools.signatureSpot(s.current.rev, page, x, y, sc.chars) }.getOrNull()
                                }
                                if (spot != null) {
                                    st.dialog = Dlg.SignatureSpot(page, spot)
                                    return@launch
                                }
                            }
                            val index = sc.chars.indexOfFirst { it.box.contains(x, y) }
                            st.region146 = null
                            if (index >= 0) {
                                // 1.5.3: while editing the whole line is taken, not one word
                                val (start, end) = if (!st.editing153) wordAt(sc, index) else {
                                    // 1.6.1: in a table only this cell, not the whole row
                                    val c = io.github.karlagathon.signumpdf.pdf.Column161.cell(sc.chars, index); c.first to c.last
                                }
                                // 1.4.6 item 4: on a scan, the word may sit inside a logo or stamp — when the part around
                                // it is clearly bigger than the word, the user chooses what is meant
                                val wb = sc.chars[start].box; val we = sc.chars[end].box
                                val wordArea = (we.right - wb.left).coerceAtLeast(1f) * (maxOf(wb.bottom, we.bottom) - minOf(wb.top, we.top)).coerceAtLeast(1f)
                                val region = if (st.tool == Tool.SELECT) withContext(Dispatchers.IO) { runCatching { actions.findRegion(page, x, y) }.getOrNull() } else null
                                if (region != null && region.width * region.height > wordArea * 2.5f && sc.images.isNotEmpty())
                                    st.regionAsk146 = RegionAsk(page, region, start to end)
                                else st.textSel = TextSel(page, start, end)
                            } else if (st.tool == Tool.SELECT) {
                                actions.pickGraphic(page, x, y) {
                                    // 1.7.9: nothing here and nothing was chosen: the icons go or come back
                                    if (st.editing153 && calm179) { if (st.dock144 != null) st.dock144 = null else dots153 = !dots153 }
                                    io.github.karlagathon.signumpdf.pdf.DateHint.near(sc.chars, x, y)?.takeIf { !st.editing153 && io.github.karlagathon.signumpdf.data.Prefs.offerDate }?.let {
                                        st.dialog = Dlg.NewText(page, x, y, null, dateHint = it)
                                    }
                                }
                            }
                        }
                    }
                }
                Tool.TEXT -> loadScan(page) { sc ->
                    st.dialog = Dlg.NewText(page, x, y, null, dateHint = io.github.karlagathon.signumpdf.pdf.DateHint.near(sc.chars, x, y)
                        .takeIf { io.github.karlagathon.signumpdf.data.Prefs.offerDate })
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
                    // 1.8.5: marked, and on to the next one: no frame in the way; a touch on a mark chooses it
                    st.selected = null
                }
            }
        }
    }

    /** 1.5.4: a marking tool is on — what was just drawn over is marked at once, and the tool stays on */
    fun mark154() {
        val ts = st.textSel; val t = st.markTool154
        if (!fullScreen || ts == null) return
        // 1.8.0: without a tool nothing is switched on: the marks stand beside the words and the icons on the left stay
        if (t == null) { dots153 = true; return }
        st.marking154 = true
        when (t) {
            null -> Unit
            io.github.karlagathon.signumpdf.ui.components.MarkTool154.NOTE -> st.dialog = Dlg.Comment(ts)
            else -> actions.markSelection(ts, t.type, null, io.github.karlagathon.signumpdf.ui.components.MarkStyles156.of(t.type))
        }
    }

    val cb = PageCallbacks(
        onTap = ::onTap, glow = st.glow185,
        onDoubleTap = PageCallbacks157@{ page, x, y, pagePx ->
            // 1.5.7: lying down two taps show the whole page, and two more the text from edge to edge again
            if (reading157 && st.zoom < 1.2f) { st.whole157 = !st.whole157; return@PageCallbacks157 }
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
        // 1.7.9: another object is touched while a text is being written: the text is finished first, only one thing is open
        onSelect = { id -> if (st.newTextDraft != null && st.newTextDraft?.editing != id) finishEditing(); st.selected = id },
        // 1.4.4: the ⋯ beside the rotation handle opens the object's own context menu (Copy … Delete)
        onObjectMenu = { st.ctxArrange144 = false; st.ctxMenu144 = !st.ctxMenu144; st.bar179 = false; st.group161 = null; st.one159 = null; st.dock144 = null; st.bar144 = null; st.choice144 = null },
        onLive = { o ->
            // live drag / pinch stays on the visible page (item 21); 1.4.2: dragged past the top or bottom edge toward
            // the neighbouring page it may leave the page — on release it moves onto that page
            val g = s.geoms.getOrNull(o.page)
            val inside = if (g == null || crossPage(o) != null || leavingPage(o, g)) o else PageBounds.keepInside(o, s.current.overlays.firstOrNull { it.id == o.id }, g)
            st.live = snap144(inside, live = true)
        },
        onLiveDropped = { st.guides144 = null; st.live = null },
        onCommit = { o -> st.guides144 = null; st.update(crossPage(o) ?: snap144(o, live = false)) },
        onNativeLive = { r -> st.nativeSel = st.nativeSel?.copy(bounds = r) },
        onSelEnd = { st.selDragging = false; mark154() },
        onSelStart = sel@{ page, x, y ->
            // item 20: a long press on an added object selects the object (handled by the object), never page text
            if (io.github.karlagathon.signumpdf.BuildConfig.DEBUG) android.util.Log.d("SIGNUM_TAP", "hold $page $x,$y object ${st.objectGesture} field ${st.fieldEdit != null}")
            if (st.objectGesture || st.fieldEdit != null || st.formEditMode) return@sel
            if (fullScreen && !st.marking154 && s.info?.canModify == true) st.overlays.lastOrNull { it.page == page && (hitOverlay(it, x, y) || hitInk159(it, x, y)) }?.let { o ->
                if (st.startEditing153(quick = true)) { fullScreen = false; st.one159 = null; st.selected = o.id }; return@sel }
            st.selected = null; st.selDragging = true
            // 1.13 smart focus: a long press also brings the pressed spot ~30 % closer, the spot stays
            // under the finger
            if (st.markTool154 == null) s.geoms.getOrNull(page)?.let { g ->
                val z0 = st.zoom
                // 1.6.0: once, not again with every word that is chosen (it grew 30 % each time until the lines did not fit any more)
                if (z0 < 1.25f) { val z1 = 1.3f; if (zoomGeo.focus(page, x, y, g.width, z0, z1)) st.zoom = z1 }
            }
            loadScan(page) { sc ->
                val i = charAt(sc, x, y)
                if (io.github.karlagathon.signumpdf.BuildConfig.DEBUG) android.util.Log.d("SIGNUM_TAP", "held $page $x,$y zoom ${st.zoom} char $i of ${sc.chars.size}")
                // a long press beside text picks the picture or signature there; on an empty place nothing opens (1.5.9, owner:
                // "ne vidim njegovu funkciju ni smisao") — Paste stands in Insert, the page image in the bar of Edit
                if (i == null) { st.textSel = null; st.selDragging = false
                    // 1.6.1: held on an empty place while something was copied: Paste, right there
                    actions.pickGraphic(page, x, y) { if (Clip161.any(ctx) && st.tool == Tool.SELECT && s.info?.canModify == true && begin179(st)) st.pasteAt161 = Triple(page, x, y) }; return@loadScan }
                val (a, b) = wordAt(sc, i); st.textSel = TextSel(page, a, b); st.selAnchor = a; st.selAnchorEnd = b
            }
        },
        onSelMove = { page, x, y ->
            val sc = st.scans[st.scanKey(page)]
            val cur = st.textSel
            // the long-pressed word always stays selected; dragging extends from it like in other apps
            if (sc != null && cur != null && cur.page == page) charAt(sc, x, y)?.let { i ->
                val a = st.selAnchor; val e = st.selAnchorEnd
                st.textSel = when { i < a -> span161(sc, page, i, e, e); i > e -> span161(sc, page, a, i, a); else -> TextSel(page, a, e) }
            }
        },
        onSelHandle = { page, start, x, y ->
            val sc = st.scans[st.scanKey(page)]
            val cur = st.textSel?.norm()
            if (sc != null && cur != null && cur.page == page) charAt(sc, x, y)?.let { i ->
                st.textSel = if (start) span161(sc, page, minOf(i, cur.b), cur.b, cur.b) else span161(sc, page, cur.a, maxOf(i, cur.a), cur.a)
            }
        },
        onInlineText = { t -> st.inlineEdit = st.inlineEdit?.copy(text = t) },
        onInlineDone = { actions.applyInline() },
        onNewText = { t -> st.newTextDraft = st.newTextDraft?.copy(text = t) },
        onNewTextDone = { finishNewText() },
        onNativeText = { t -> st.nativeEdit = st.nativeEdit?.copy(text = t) },
        onNativeDone = { actions.saveNativeEdit() },
        onObjectGesture = { st.objectGesture = it },
        onOverlayTap = tap@{ id, x, y ->
            val o = st.overlays.firstOrNull { it.id == id } ?: return@tap
            // 15.12.2026 (owner): first tap selects the text box (move, resize, rotate); a second tap opens it for editing
            if (st.selectObjects || s.info?.canModify != true || o.kind != OverlayKind.TEXT || st.selected != id ||
                (st.tool != Tool.SELECT && st.tool != Tool.SELECT_TEXT)) { st.newTextStyle = null; st.selected = id; return@tap }
            commitFieldEdit()
            val left = o.cx - o.w / 2; val top = o.cy - o.h / 2
            st.startEditOverlay(o, TextEditMath.caretAt(o.text, o.fontSize, left, top, o.w, x, y))
            autoZoomFor(o.page, o.cx, o.cy, o.fontSize)
        },
        onFieldText = { t -> st.fieldEdit = st.fieldEdit?.copy(text = t) },
        onFieldAlign = { q -> st.fieldEdit = st.fieldEdit?.copy(align = q) },
        onFieldNext = { nextField() },
        onChoice = { w, values ->
            st.choicePick = null
            if (values != null && values != w.value.split('\n').filter { it.isNotEmpty() }) {
                commitField(w, io.github.karlagathon.signumpdf.pdf.FieldChange.Choice(values))
                if (st.sfRun?.current == w.key) runStep(true)
            }
        },
        onFormSelect = { w -> st.formSel = w; st.formLive = null },
        onFormLive = { r -> st.formLive = r },
        onFormCommit = { r -> st.formSel?.let { w -> formMove(w, r) } },
    )


    // 1.4.4: deselecting minimizes the dock and closes the object menu; EDIT turns grey again
    var hadTarget144 by remember { mutableStateOf(false) }
    val target144 = editTarget144(st) || st.newTextDraft != null || st.nativeEdit != null || st.inlineEdit != null
    LaunchedEffect(st.selected, target144) {
        st.ctxMenu144 = false; st.ctxArrange144 = false
        if (hadTarget144 && !target144) { st.dock144 = null; if (st.bar144 == "edit") { st.bar144 = null; st.choice144 = null } }
        if (!target144 && st.dock144 == "move") st.dock144 = null
        hadTarget144 = target144
    }

    /** 1.5.3: the round gold check — everything stays, and it is the clean page again */
    fun leaveEditing153() {
        if (st.newTextDraft != null || st.nativeEdit != null || st.inlineEdit != null) finishEditing()
        st.nativeSel?.let { actions.applyNativeImage(it, delete = false) }
        st.selected = null; st.textSel = null; st.annotSel = null; st.dock144 = null; st.sub153 = null; st.want153 = null
        st.closeMenus144(); st.tool = Tool.SELECT; st.precisionOpen = false
        showEditingTools = false; st.editing153 = false
        if (st.mode == WsMode.EDIT) st.mode = WsMode.VIEW
        cleanPage153()
    }
    /** Edit from the fan or from marked text */
    fun edit153() { if (st.startEditing153()) { fullScreen = false; st.one159 = null } }

    // the text chosen with Font or Colour is open for typing: its list opens at once
    LaunchedEffect(st.nativeEdit != null, st.newTextDraft != null) {
        val want = st.want153 ?: return@LaunchedEffect
        val e = st.nativeEdit
        if (e == null && st.newTextDraft == null) return@LaunchedEffect
        st.want153 = null
        if (e != null && !e.canStyle) { st.dock144 = "text"; return@LaunchedEffect }
        kotlinx.coroutines.delay(30)
        st.dock144 = "text"; st.paletteSub = want
    }
    LaunchedEffect(st.goPage180) { val p = st.goPage180; if (p >= 0) { st.goPage180 = -1; listState.scrollToItem(p.coerceIn(0, s.geoms.lastIndex)) } }
    // a note picked in My notes: go there; a changed document makes it stale
    LaunchedEffect(st.note153) {
        val n = st.note153 ?: return@LaunchedEffect
        s.geoms.getOrNull(n.page)?.let { g -> zoomGeo.reveal(n.page, n.bounds.left, (n.bounds.top + n.bounds.bottom) / 2, g.width, st.zoom) }
    }
    LaunchedEffect(s.current) { if (st.note153 != null) st.note153 = null }
    LaunchedEffect(st.note153) { if (st.note153 == null) st.noteLook156 = null }
    // a picture or object picked by a long press on the clean page is there to be changed
    LaunchedEffect(fullScreen, st.nativeSel != null, st.selected != null) {
        if (fullScreen && st.mode != WsMode.REDACT && (st.nativeSel != null || st.selected != null) && s.info?.canModify == true) edit153()
    }

    LaunchedEffect(s.id) { if (s.askClose182) { s.askClose182 = false; actions.close() } }

    BackHandler {
        val palette = paletteKind(st)
        when {
            // 1.4.4: Back closes the open choice list, then the object menu / Arrange, the dock panel, the submenu row
            st.lensOn160 -> closeLens168()
            looking157 && lookBar157.open != null -> lookBar157.open = null
            looking157 -> looking157 = false
            st.noteLook156 != null -> st.applyNoteLook156(actions)
            fullScreen && st.marking154 && st.markBar154.styling != 0 -> st.markBar154.styling = 0
            st.search156.list -> st.search156.list = false
            st.search156.open -> st.search156.close()
            fullScreen && st.marking154 -> { if (st.textSel != null) st.textSel = null else { st.marking154 = false; st.markTool154 = null } }
            fullScreen && st.textSel != null && st.dialog == null -> st.textSel = null
            st.note153 != null -> st.note153 = null
            st.touched159 != null -> st.touched159 = null
            st.choice144 != null -> { st.choice144 = null; st.orderTab153 = 0 }
            st.sub153 != null -> { st.sub153 = null; st.nativeSel?.let { n -> if (n.bounds != (n.graphic?.bounds ?: n.img.bounds)) actions.applyNativeImage(n, delete = false) } }
            st.ctxArrange144 -> st.ctxArrange144 = false
            st.ctxMenu144 -> st.ctxMenu144 = false
            st.dock144 != null -> st.dock144 = null
            st.bar144 != null -> st.bar144 = null
            // 1.3.7 beta: Back first closes a submenu of the floating menu, then collapses it while text is typed
            palette != null && st.paletteSub != null -> st.paletteSub = null
            palette != null && palette.editing -> finishEditing()
            st.choicePick != null -> st.choicePick = null
            // 1.4.0 (owner): Back goes back step by step — the menu opened last closes first
            st.smartPick != null -> st.smartPick = null
            // Back first closes the keyboard of a form field: the typed value is kept (item 22)
            st.fieldEdit != null -> { commitFieldEdit(); textKeyboard?.hide() }
            st.precisionOpen -> st.precisionOpen = false
            st.formEditMode -> if (st.formSel != null || st.formAdd != null) { st.formSel = null; st.formAdd = null; st.formLive = null } else st.formEditMode = false
            st.sfRun != null || st.fillSession -> endFill()
            st.newTextDraft != null -> cancelNewText()
            st.smartTap -> st.smartTap = false
            st.pendingPlace != null -> { st.pendingPlace = null; st.copied161 = false; st.tool = Tool.SELECT }
            st.selected != null -> st.selected = null
            st.dockPath.isNotEmpty() -> {
                val leaving = st.dockPath.last()
                st.dockPath = st.dockPath.dropLast(1)
                if (leaving == "draw" || leaving == "shapes") st.tool = Tool.SELECT
            }
            st.newTextStyle != null || st.textChain -> { cancelNewText(); st.textChain = false; st.newTextStyle = null; st.tool = Tool.SELECT }
            st.nativeEdit != null -> st.nativeEdit?.let { e ->
                // never lose a change by accident: Back only closes an unchanged edit
                if (e.text == e.original && e.family == null) actions.cancelNativeEdit() else App.toast(App.str(R.string.te_keep_hint))
            }
            st.sheet -> st.sheet = false
            st.textSel != null -> st.textSel = null
            // 1.5.3: from the clean page Back closes the document — it never opens the bars first
            fullScreen && st.tool == Tool.SELECT && st.pendingPlace == null && st.pendingField == null -> actions.close()
            st.pendingPlace != null -> { st.pendingPlace = null; st.copied161 = false; st.tool = Tool.SELECT }
            st.pendingField != null -> st.pendingField = null
            st.annotSel != null -> st.annotSel = null
            st.nativeSel != null -> st.nativeSel = null
            st.region146 != null -> st.region146 = null
            st.selected != null -> st.selected = null
            st.tool != Tool.SELECT -> st.tool = Tool.SELECT
            st.editing153 -> leaveEditing153()
            showEditingTools -> showEditingTools = false
            bars153 -> cleanPage153()
            else -> actions.close()
        }
    }

    val bars159 = BarHooks(
        showEditingTools = showEditingTools, setShowEditingTools = { showEditingTools = it },
        finishNewText = ::finishNewText, cancelNewText = ::cancelNewText, endFill = ::endFill, nextField = ::nextField,
        startSmartRun = { startSmartRun(it) }, formOp = { l, sel, op -> formOp(l, sel, op) },
        pickImage = { pickImage.launch("image/*") }, replaceImage = { replacePick.launch("image/*") }, openSymbolPanel = { symbolPanel = it },
    )
    // 1.5.9: what the one bar needs from this screen
    fun quiet159() { looking157 = false; st.marking154 = false; st.markTool154 = null }
    st.does159 = Does159(bars159, flat157, speaking, { speakText159(st, actions, speaker, speaking, it) }, { translateText159(st, actions, it) }, { listState.firstVisibleItemIndex },
        edit = { edit153() }, leave = { leaveEditing153() }, look = { quiet159(); lookBar157.side = 0; lookBar157.open = null; looking157 = true },
        mark = { quiet159(); st.markBar154.again(); st.marking154 = true; st.markTool154 = io.github.karlagathon.signumpdf.ui.components.MarkTool154.HIGHLIGHT }, lens = { quiet159(); st.lens159 = true })

    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
        if (!fullScreen && !st.editing153) {
            // ---------------- top bar
            io.github.karlagathon.signumpdf.ui.components.SignumTopBar(
                title = s.name, dirty = s.dirty,
                onBack = {
                    if (st.newTextDraft != null) cancelNewText()
                    else if (st.newTextStyle != null) cancelNewText() else actions.close()
                },
            ) {
                // 1.4.4 (owner's package): Undo / Redo — one tap is one step (no dialog, no zoom change), gold when
                // available, grey when not; a long press still opens the numbered history
                UndoRedo144(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), s.canUndo && !st.placingText, "doc_undo",
                    onTap = { scope.launch { st.selected = null; s.undo() } },
                    onLong = { if (s.undoSteps().isNotEmpty()) st.dialog = Dlg.History(redo = false) })
                UndoRedo144(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo), s.canRedo && !st.placingText, "doc_redo",
                    onTap = { scope.launch { st.selected = null; s.redo() } },
                    onLong = { if (s.redoSteps().isNotEmpty()) st.dialog = Dlg.History(redo = true) })
                // next update: reading mode (book icon)
                IconButton(onClick = { App.go(Screen.Reader(s.id)) }, enabled = !st.placingText && !s.pendingRedaction,
                    modifier = Modifier.testTag("doc_reader")) {
                    Icon(io.github.karlagathon.signumpdf.ui.components.Icons153.Book, stringResource(R.string.reader_mode), tint = c.text)
                }
                // next update: star pins this document to "Favourites" on Home
                s.sourceUri?.toString()?.let { u ->
                    val rec = Prefs.recents.firstOrNull { it.uri == u }
                    if (rec != null) {
                        val fav = Prefs.isFavoriteDoc(rec)
                        IconButton(onClick = { Prefs.setFavoriteDoc(rec, !fav) }, modifier = Modifier.testTag("doc_favorite")) {
                            Icon(if (fav) Icons.Filled.Star else Icons.Outlined.StarBorder, stringResource(if (fav) R.string.fav_remove else R.string.fav_add),
                                tint = if (fav) c.accent else c.text)
                        }
                    }
                }
                Box {
                    IconButton(onClick = { overflow = true }, enabled = !st.placingText) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_actions), tint = c.text) }
                    if (overflow) DocumentMenuPanel(listOf(
                        App.str(R.string.dm_group_document) to listOfNotNull(
                            if (s.dirty && s.sourceWritable && s.sourceUri != null) DocAction(Icons.Outlined.Save, App.str(R.string.save), "save") { actions.saveChecked() } else null,
                            DocAction(Icons.Outlined.SaveAs, App.str(R.string.save_as_format), "save_as") { st.dialog = Dlg.SaveFormat },
                            DocAction(Icons.Outlined.Print, App.str(R.string.t_print), "print") { actions.print() },
                            DocAction(Icons.Outlined.Share, App.str(R.string.share), "share") { actions.shareChecked() },
                            if (s.info?.canModify == true) DocAction(Icons.Outlined.Draw, App.str(R.string.t_sign), "sign") { st.dialog = Dlg.SigChooser } else null,
                            if (Prefs.smartFill && s.info?.canFill != false) DocAction(Icons.Outlined.FactCheck, App.str(R.string.sf_title), "smart_fill") { st.dialog = Dlg.SmartFill } else null,
                        ),
                        App.str(R.string.dm_group_tools) to listOfNotNull(
                            if (canSwitch && !s.pendingRedaction) DocAction(io.github.karlagathon.signumpdf.ui.components.Icons153.Note, App.str(R.string.d153_my_notes), "annotations") { st.dialog = Dlg.Annotations } else null,
                            DocAction(Icons.Outlined.Search, App.str(R.string.search), "search") { st.search156.start(listState.firstVisibleItemIndex) },
                            DocAction(Icons.AutoMirrored.Outlined.MenuBook, App.str(R.string.outline), "outline") { actions.showOutline() },
                            DocAction(io.github.karlagathon.signumpdf.ui.components.Icons183.Page, App.str(R.string.w160_page), "go_to") { st.dialog = Dlg.GoTo },
                        ),
                        App.str(R.string.dm_group_view) to listOfNotNull(
                            if (canSwitch) DocAction(Icons.Outlined.FilterNone, App.str(R.string.dm145_open_other), "open_another") { openTab.launch(arrayOf("application/pdf")) } else null,
                            DocAction(Icons.Outlined.Info, App.str(R.string.dm145_info), "info") { st.dialog = Dlg.Info },
                            if (readerIdle) DocAction(Icons.Outlined.Square, App.str(R.string.viewer_full_screen), "full_screen") { cleanPage153() } else null,
                            DocAction(Icons.Outlined.Close, App.str(R.string.close_document), "close") { actions.close() },
                        ),
                    ), subtitle = s.name + " · " + androidx.compose.ui.res.pluralStringResource(R.plurals.p159_pages, s.geoms.size, s.geoms.size)) { overflow = false }
                }
            }
            HorizontalDivider(color = c.separator)

            // beta.28 (owner: "the redacted copy looks so outdated" — the tabs showed only a check): open documents as
            // slim pills with a file icon and the name; the open one is white, "+" opens another document
            if (tabs.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEach { tab ->
                    Sessions.get(tab.sessionId)?.let { document ->
                        val sameName = tabs.filter { Sessions.get(it.sessionId)?.name == document.name }.sortedBy { it.sessionId }
                        val suffix = if (sameName.size > 1) " (${sameName.indexOf(tab) + 1})" else ""
                        val on = document.id == s.id
                        Row(Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp))
                            .background(if (on) Color.White else c.surface)
                            .clickable(enabled = canSwitch) { App.focusWorkspace(document.id) }
                            .semantics { selected = on }.testTag("doc_tab").padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Description, null, tint = if (on) Color(0xFFB4232A) else c.text2, modifier = Modifier.size(18.dp))
                            Text(document.name + suffix, color = if (on) Color(0xFF111111) else c.text, fontSize = 14.sp, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 6.dp).widthIn(max = 180.dp))
                            if (document.dirty) Box(Modifier.padding(start = 6.dp).size(7.dp).clip(CircleShape).background(c.accent))
                        }
                    }
                }
                Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface).clickable(enabled = canSwitch) { openTab.launch(arrayOf("application/pdf")) }
                    .semantics { contentDescription = App.str(R.string.open_another_document) }.testTag("doc_tab_add"), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Add, null, tint = c.accent)
                }
            }
        }
        // 1.5.1 / 1.5.2: while editing, a dark "Uređivanje" strip with a gold line and a gold Gotovo — always clear which way you are working
        if (!fullScreen && showEditingTools && !st.editing153) Row(Modifier.fillMaxWidth().background(Color(0xFF181612)).drawWithContent {
                drawContent()
                drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Champagne.Line.copy(alpha = 0f), Champagne.Soft, Champagne.Light, Champagne.Soft, Champagne.Line.copy(alpha = 0f))),
                    topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 2.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()))
            }
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp).testTag("editing_strip151"), verticalAlignment = Alignment.CenterVertically) {
            Icon(io.github.karlagathon.signumpdf.ui.components.Icons153.Pen, null, tint = Champagne.Soft, modifier = Modifier.size(24.dp))
            Text(stringResource(R.string.d151_editing), color = Champagne.Soft, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                fontSize = 17.sp, modifier = Modifier.weight(1f).padding(start = 10.dp))
            if (st.editing153) {
                UndoRedo144(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), s.canUndo && !st.placingText, "edit_undo153",
                    onTap = { scope.launch { st.selected = null; s.undo() } }, onLong = { if (s.undoSteps().isNotEmpty()) st.dialog = Dlg.History(redo = false) })
                UndoRedo144(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo), s.canRedo && !st.placingText, "edit_redo153",
                    onTap = { scope.launch { st.selected = null; s.redo() } }, onLong = { if (s.redoSteps().isNotEmpty()) st.dialog = Dlg.History(redo = true) })
            }
            // 1.5.3: no pill — a round gold check
            Box(Modifier.padding(start = 8.dp).size(48.dp).clip(RoundedCornerShape(24.dp)).champagne().clickable(role = androidx.compose.ui.semantics.Role.Button) { leaveEditing153() }
                .testTag("editing_done151"), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Check, stringResource(R.string.done), tint = Champagne.Ink, modifier = Modifier.size(28.dp))
            }
        }

        // ---------------- document
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().background(c.surface2)
                .onGloballyPositioned { docOrigin = it.positionInRoot(); docSize157 = it.size; st.view185 = androidx.compose.ui.geometry.Rect(docOrigin, androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) }
                // 1.5.8: every new touch starts clean — nothing left over from an earlier one can block zoom or marking
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        st.objectGesture = false
                        if (st.selDragging) st.selDragging = false
                    }
                }
                .pointerInput(Unit) {
                    // Pinch zoom anchored at the finger midpoint (see ZoomAnchor): the page point under the fingers
                    // is captured in zoom-1 units and kept under the (moving) midpoint; re-captured when the
                    // number of fingers changes. Two-finger pan is contained in the midpoint movement.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        // 1.4.9: a touch on the page closes Android's Copy / Paste / Cut bubble of an open text field
                        SelectAll147.collapse()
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
            // next update: in landscape the page fills the screen width (scroll down to read) instead of staying a
            // narrow strip fitted to the low screen height; portrait keeps the whole page visible
            val landscape = boxW > maxHeight
            fun baseWidth(g: io.github.karlagathon.signumpdf.pdf.PageGeom) =
                if (fitWholePage && !landscape) minOf(widthLimit, heightLimit * (g.width / g.height.coerceAtLeast(1f))) else widthLimit
            // 1.5.7: with the white edges left out a page is wider than the screen; only its printed part is shown
            fun frame157(i: Int) = if (trimmed157) frame159(i) else io.github.karlagathon.signumpdf.ui.read.Trim157.WHOLE
            st.frame162 = { frame157(it) }
            fun base157(i: Int, g: io.github.karlagathon.signumpdf.pdf.PageGeom) = if (trimmed157) frame157(i).let { boxW / (it[2] - it[0]).coerceAtLeast(.05f) } else baseWidth(g)
            fun pageWidth(i: Int, g: io.github.karlagathon.signumpdf.pdf.PageGeom) = base157(i, g) * st.zoom
            val pageW = if (trimmed157) boxW * st.zoom else (s.geoms.maxOfOrNull { baseWidth(it) } ?: widthLimit) * st.zoom
            val side157 = if (trimmed157) 0.dp else 16.dp
            val zoomDensity = androidx.compose.ui.platform.LocalDensity.current
            with(zoomDensity) {
                zoomGeo.viewportPx = boxW.toPx()
                zoomGeo.basePagePx = (if (trimmed157) boxW else s.geoms.maxOfOrNull { baseWidth(it) } ?: widthLimit).toPx()
                zoomGeo.paddingPx = side157.toPx()
                zoomGeo.frameOf = { i -> frame157(i) }
                zoomGeo.ratioOf = { i -> s.geoms.getOrNull(i)?.let { it.height / it.width.coerceAtLeast(1f) } ?: 1f }
                val pxPerDp = 1.dp.toPx()
                zoomGeo.pageBaseOf = { i -> s.geoms.getOrNull(i)?.let { base157(i, it).value * pxPerDp } ?: zoomGeo.basePagePx }
            }
            var corner180 by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
            Box(Modifier.fillMaxSize().onGloballyPositioned { corner180 = it.positionInWindow() }
                // 1.8.0: a tap on the dark place beside or below the page also lets go of the chosen words
                .pointerInput(st) { detectTapGestures { p -> val at = p + corner180
                    val onPage = st.pagePlacement.any { (n, v) -> s.geoms.getOrNull(n)?.let { g -> at.x in v.first.x..(v.first.x + g.width * v.second) && at.y in v.first.y..(v.first.y + g.height * v.second) } == true }
                    if (!onPage && st.textSel != null) { st.textSel = null; st.selDragging = false } } }
                .horizontalScroll(hScroll, enabled = st.zoom > 1.01f)) {
                // 1.8.2 (Leo: "it looks like one long paper"): the pages stand clearly apart, with the number of the next one between them
                val gapOn182 = io.github.karlagathon.signumpdf.ui.read.View182.gap; val gap182 = io.github.karlagathon.signumpdf.ui.read.room182(gapOn182, s.geoms.size)
                LazyColumn(
                    state = listState,
                    modifier = Modifier.offset { androidx.compose.ui.unit.IntOffset(0, st.lift185.toInt()) }.width(maxOf(boxW, pageW + side157)).fillMaxSize()
                        // never the page with its edges first and then without them
                        .graphicsLayer { alpha = if (trimOn157 && !trim157.ready && s.renderer != null) 0f else 1f },
                    contentPadding = io.github.karlagathon.signumpdf.ui.v159.lensRoom161(st, if (trimmed157) PaddingValues(vertical = 4.dp) else PaddingValues(8.dp)),
                    verticalArrangement = if (s.geoms.size == 1 && fitWholePage && !landscape && st.zoom <= 1f)
                        Arrangement.Center else Arrangement.spacedBy(gap182),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    itemsIndexed(s.geoms, key = { i, _ -> s.current.rev.name + i }) { i, g ->
                        val editingId = st.newTextDraft?.editing
                        val pageOverlays = st.overlays.filter { it.page == i && it.id != editingId }
                        val ns = st.nativeSel?.takeIf { it.page == i }
                        if (trimOn157) trim157.Page(i)
                        val part157 = frame157(i); val wide157 = pageWidth(i, g); val tall157 = wide157 * (g.height / g.width.coerceAtLeast(1f))
                        // the page and all that lies on it is never mirrored, also in Arabic: a signature stood somewhere else than in the file
                        io.github.karlagathon.signumpdf.ui.components.LeftToRight180 { Box {
                        if (gapOn182 && i + 1 < s.geoms.size) Gap182(i + 2, s.geoms.size, gap182)
                        Box(if (!trimmed157) Modifier else Modifier.size(boxW * st.zoom, tall157 * (part157[3] - part157[1])).graphicsLayer { clip = true }) {
                        Box(if (!trimmed157) Modifier else Modifier.offset(-wide157 * part157[0], -tall157 * part157[1]).wrapContentSize(Alignment.TopStart, unbounded = true)) {
                        PageView(
                            columns = if (trimmed157) part157[0] to part157[2] else null,
                            index = i, geom = g, renderer = s.renderer, widthDp = wide157, overlays = pageOverlays,
                            selectedId = if (st.tool == Tool.INK) null else st.selected, scan = st.scans[st.scanKey(i)],
                            searchHighlights = st.search156.marks(i), lastBitmaps = st.lastBitmaps156,
                            locked = fullScreen,
                            lines159 = if (touch159) st.spots159[st.scanKey(i)].orEmpty().flatMap { it.boxes } else emptyList(),
                            touched159 = st.touched159?.takeIf { it.first == i }?.second?.boxes.orEmpty(),
                            ring = st.note153?.takeIf { it.page == i }?.bounds,
                            mark = st.annotSel?.takeIf { it.first == i }?.second?.bounds ?: st.region146?.takeIf { it.page == i }?.bounds,
                            showRuns = st.mode == WsMode.REDACT,
                            inkMode = st.tool == Tool.INK, inkColor = st.penColor(), inkWidth = st.inkWidth,
                            nativeSel = ns?.let { it.img to it.bounds }, cb = cb,
                            textSel = st.textSel, inline = st.inlineEdit, newText = st.newTextDraft, nativeEdit = st.nativeEdit,
                            fieldEdit = st.fieldEdit,
                            formOutlines = if (st.formEditMode) (st.widgetsNow() ?: st.lastWidgets).filter { it.page == i } else null,
                            formSel = st.formSel?.takeIf { st.formEditMode && it.page == i },
                            formLive = st.formLive,
                            choicePick = st.choicePick,
                            focusField = (st.sfRun?.current?.let { k -> widgetByKey(k) }?.takeIf { it.page == i }?.bounds)
                                ?: st.smartPick?.takeIf { it.page == i }?.spot?.target,
                            placingNewText = st.newTextStyle != null,
                            selectEnabled = !st.placingText && (st.tool == Tool.SELECT || st.tool == Tool.SELECT_TEXT) && st.mode != WsMode.REDACT && st.pendingPlace == null,
                            dragSelect = st.tool == Tool.SELECT_TEXT,
                            markDrag = fullScreen && st.markTool154 != null,
                            // 1.3.7 beta: the text-selection commands live in the floating menu (FloatingPalette)
                            selMenu = null,
                            onPlaced = { page, origin, scale -> st.pagePlacement[page] = origin to scale },
                        )
                        }
                        } } }
                    }
                }
            }
            if (st.region146 != null && st.newTextDraft == null && st.newTextStyle == null && st.nativeEdit == null) Region146Bar(st, actions)
            WorkspaceFloatingPanels(st, maxHeight, PanelHooks(
                widgetByKey = { widgetByKey(it) }, commitField = { w, ch -> commitField(w, ch) }, runStep = { runStep(it) },
                revealField = { revealField(it) }, endFill = { endFill() }, smartChoice = { p, ch -> smartChoice(p, ch) },
                formMove = { w, r -> formMove(w, r) },
            ))
            if (!fullScreen) FloatingPalette(st, actions, PaletteHooks(
                speaking = speaking,
                speakSelection = { speakText159(st, actions, speaker, speaking, it) }, translateSelection = { translateText159(st, actions, it) },
                finishNewText = ::finishNewText, cancelNewText = ::cancelNewText,
                replaceImage = { replacePick.launch("image/*") },
                openSymbolPanel = { symbolPanel = it },
                closeObject = { st.selected = null; st.tool = Tool.SELECT; showEditingTools = false; st.precisionOpen = false },
            ))
            // 1.4.4 (owner's package): left dock TEXT / SHAPES / MOVE, the object's ⋯ menu, alignment guides,
            // and the keyboard chip while a text is being typed
            if (!fullScreen) {
                // 1.5.3: while editing, the bar already has the tools of the tapped thing; the left side is for typing and More
                if (!st.editing153)
                    LeftDock144(st, showEditingTools || st.mode != WsMode.VIEW) { symbolPanel = it }
                ContextMenu144(st, actions)
                Guides161(st); PasteHere161(st) { o, p, x, y -> place(o, p, x, y) }
                if (st.nativeEdit != null) {
                    val open156 = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
                    NativeMenu180(st, actions, open156 to { if (open156) textKeyboard?.hide() else textKeyboard?.show() })
                } else if (st.inlineEdit != null || (st.newTextDraft != null && !st.editing153)) {
                    val imeOpen = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
                    KeyboardChip144(imeOpen) { if (imeOpen) textKeyboard?.hide() else textKeyboard?.show() }
                }
            }
            // Uredi v2 (15.12.2026): Edit's tools in one floating card at the bottom; the watermark shows live on the page
            if (!fullScreen && st.dockPath.lastOrNull() in setOf("wm", "colour", "opacity", "pages") && "wm" in st.dockPath)
                WatermarkPreview(st, wmDraft, docOrigin)
            if (!fullScreen && dockVisible(st, showEditingTools)) EditDock(st, actions, listState, bars159, wmDraft)
            // page indicator
            if (fullScreen && !st.lensOn160 && st.touched159 == null) {
                val chosen = st.textSel?.takeIf { !st.selDragging && st.dialog == null }
                // 1.8.0: the marks stand right beside the chosen words
                val beside180 = chosen != null && st.markTool154 == null
                if (beside180) { KeepClear159(st, st.markBar154)
                    val box = chosen?.let { ts -> st.scans[st.scanKey(ts.page)]?.let { sc -> selectionLines(sc, ts.norm()) }?.takeIf { it.isNotEmpty() }?.let { l -> st.pagePlacement[ts.page]?.let { (o, k) ->
                        androidx.compose.ui.geometry.Rect(o.x + l.minOf { it.left } * k, o.y + l.minOf { it.top } * k, o.x + l.maxOf { it.right } * k, o.y + l.maxOf { it.bottom } * k) } } }
                    if (st.note153 == null) QuickMarks180(box, chosen, onCopy = { chosen?.let { actions.copySelection(it) }; st.textSel = null }) { t -> val ts = chosen ?: return@QuickMarks180
                        if (s.info?.canAnnotate != true) st.dialog = Dlg.Restricted else if (t == io.github.karlagathon.signumpdf.ui.components.MarkTool154.NOTE) st.dialog = Dlg.Comment(ts)
                        else actions.markSelection(ts, t.type, null, io.github.karlagathon.signumpdf.ui.components.MarkStyles156.of(t.type)) } }
                if (chosen != null && st.one159 != null) LaunchedEffect(Unit) { st.one159 = null }
                // 1.8.5: what can be done with the chosen words is behind the same three dots as while editing
                if (beside180 && chosen != null && st.note153 == null && s.info?.canModify == true) Dots153(App.background != null) { if (begin179(st)) { fullScreen = false; st.textSel = chosen; st.tab180 = 2; st.group161 = null; st.bar179 = true } }
                val quiet = !looking157 && st.note153 == null && !panel179(st)
                val open159: () -> Unit = { quiet159(); st.dock144 = null; st.oneBar159.again(); st.one159 = "doc" }
                if (dots153 && !panel179(st) && chosen == null && st.region146 == null && st.note153 == null && st.tool == Tool.SELECT && (st.one159 == null || st.oneBar159.side != 0) && (!st.marking154 || st.markBar154.side != 0)) {
                    // 1.8.0: said once, beside the dots
                    if (st.one159 == null) { var told by remember { mutableStateOf(!Prefs.showHint("dots180", 1)) }
                        if (!told) { LaunchedEffect(Unit) { kotlinx.coroutines.delay(5000); Prefs.bumpHint("dots180"); told = true }
                            io.github.karlagathon.signumpdf.ui.components.SaidHere180(stringResource(R.string.m180_dots), Modifier.align(Alignment.BottomEnd).padding(end = 76.dp, bottom = 14.dp)) { Prefs.bumpHint("dots180"); told = true } } }
                    if (!flat157) Dots153(App.background != null, open159)
                    else Box(Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 12.dp)) {
                        io.github.karlagathon.signumpdf.ui.read.Dots154(if (s.geoms.size <= 1) 1f else (listState.firstVisibleItemIndex + 1f) / s.geoms.size, open159)
                        if (App.background != null) Box(Modifier.align(Alignment.TopEnd).size(15.dp).clip(CircleShape).background(Champagne.Soft).border(2.dp, Color.Black, CircleShape).testTag("read_busy151"))
                    }
                }
                // 1.6.1: the page number also while reading, beside the three dots; above the bar while that is open
                if (dots153 && chosen == null && st.region146 == null && st.note153 == null && st.tool == Tool.SELECT && !st.marking154 && st.dialog == null && !st.search156.open && !looking157 && !panel179(st))
                    io.github.karlagathon.signumpdf.ui.read.PageNo185(s, (pageNo161(listState) - 1).coerceAtLeast(0), s.geoms.size, if (st.one159 == null || st.oneBar159.side != 0) Modifier.align(Alignment.BottomEnd).padding(end = 74.dp, bottom = 14.dp) else Modifier.align(Alignment.TopEnd).padding(horizontal = 10.dp, vertical = 4.dp)) { st.dialog = Dlg.GoTo }
                if (flat157 && chosen == null) {
                    if (looking157) PageLook157(st, lookBar157, zoomGeo, docSize157) { looking157 = false; lookBar157.open = null }
                }
                if (quiet && chosen == null && !st.marking154 && st.dialog == null) DocMenu180(st, actions)
                if (st.marking154 && !beside180 && st.dialog == null && quiet) MarkLayer154(st, actions)
                PageTag180((pageNo161(listState) - 1).coerceAtLeast(0), s.geoms.size, s, !dots153 && chosen == null && st.dialog == null && !st.search156.open && st.one159 == null, listState.isScrollInProgress) { st.dialog = Dlg.GoTo }
            } else if (!fullScreen && !st.search156.open) PageNo161(pageNo161(listState), s.geoms.size, Modifier.align(Alignment.TopEnd).padding(horizontal = 10.dp, vertical = 4.dp)) { st.dialog = Dlg.GoTo }
            Insert159(st); Lifted159(st)
            if (st.mode == WsMode.REDACT && st.dialog == null && !st.sheet && App.busy == null) Redact185(st)
            // 1.7.9: Text, Shapes and the joystick on the left, while reading and while editing
            Quick179(st)
            if (fullScreen || st.editing153) LeftDock179(st, actions, dots153 && st.dialog == null && !st.sheet && !st.search156.open && !st.lensOn160 && st.touched159 == null && st.note153 == null && !st.marking154 &&
                !looking157 && st.pendingPlace == null && st.pendingField == null && st.newTextStyle == null && !st.smartTap && st.smartPick == null && st.nativeEdit == null &&
                st.tool != Tool.INK)
            val doing180 = st.one159 != null || st.dock144 != null || st.editing153 || st.dialog != null || App.busy != null || st.pendingPlace != null || st.pendingField != null || st.newTextStyle != null || st.tool != Tool.SELECT || st.smartTap || st.sfRun != null || st.textSel != null || st.sheet
            LaunchedEffect(back180, doing180) { val b = back180; if (b != null && !doing180) { kotlinx.coroutines.delay(900); back180 = null; App.go(b) } }
            // 1.5.9: while editing nothing takes room from the page; the tools stand on it in the one bar
            if (st.editing153 && !fullScreen && !st.search156.open) {
                val keys161 = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
                when {
                    panel179(st) -> Unit
                    st.region146 != null && st.newTextDraft == null && st.newTextStyle == null -> Unit
                    st.newTextDraft != null && !st.bar179 -> { QuickDots179(st, flat157, s.geoms.size, listState.firstVisibleItemIndex)
                        // 1.8.0: the keyboard is always one touch away, right beside the dots
                        Keys180(keys161) { if (keys161) textKeyboard?.hide() else textKeyboard?.show() }; KeepClear159(st, st.oneBar159) }
                    st.newTextDraft != null -> EditMenu180(st, actions, bars159, keys161 to { if (keys161) textKeyboard?.hide() else textKeyboard?.show() })
                    st.newTextStyle != null || st.pendingPlace != null || st.pendingField != null -> Ask161(st, actions, bars159)
                    !st.bar179 && bar144Visible(st) && st.bar144 == null -> { QuickDots179(st, flat157, s.geoms.size, listState.firstVisibleItemIndex); KeepClear159(st, st.oneBar159) }
                    bar144Visible(st) && st.bar144 == null -> if (st.inserting159 == null || editTarget144(st) || st.selectedOverlay() != null) EditMenu180(st, actions, bars159)
                    st.nativeEdit != null -> Unit
                    else -> EditCard159 { WorkspaceBottomBar(st, actions, listState, barScroll, bars159) }
                }
            }
            if (st.editing153 && !panel179(st) && !fullScreen && (!st.quick179 || st.dock144 == "move") && st.inserting159 == null && st.pendingPlace == null && st.newTextStyle == null && st.tool == Tool.SELECT && !st.smartTap && !editTarget144(st) && st.selectedOverlay() == null && st.newTextDraft == null && st.nativeEdit == null && st.inlineEdit == null &&
                st.region146 == null && st.dialog == null && App.busy == null) EditHint153(flat157)
            // 1.5.6: the search bar over the page, the same as in Reading and Smart Read
            val find = st.search156
            if (find.open) {
                find.Work(s.current.rev, s.geoms.size, remember(st.overlays) { st.overlays.filter { it.kind == OverlayKind.TEXT && it.text.isNotBlank() }.map {
                    io.github.karlagathon.signumpdf.pdf.Extra156(it.page, it.text, io.github.karlagathon.signumpdf.pdf.RectF2(it.cx - it.w / 2, it.cy - it.h / 2, it.cx + it.w / 2, it.cy + it.h / 2), io.github.karlagathon.signumpdf.pdf.SearchSource.ADDED_TEXT) } }) {
                    listState.firstVisibleItemIndex..(listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: listState.firstVisibleItemIndex) }
                LaunchedEffect(find.jump) {
                    val h = find.current ?: return@LaunchedEffect
                    if (find.jump == 0) return@LaunchedEffect
                    // the page at once, the exact line as soon as its place is known
                    if (find.place(h) == null) listState.scrollToItem(h.page)
                    val box = kotlinx.coroutines.withTimeoutOrNull(6000) { snapshotFlow { find.place(h) }.first { it != null } } ?: return@LaunchedEffect
                    s.geoms.getOrNull(h.page)?.let { g -> zoomGeo.reveal(h.page, box.left, (box.top + box.bottom) / 2, g.width, st.zoom) }
                }
                SearchBar156(find.query, find.at, find.total, { find.query = it }, { find.step(it) }, { find.list = true }) { find.close() }
                if (find.list) io.github.karlagathon.signumpdf.ui.components.SearchSheet156(find.query, find.hits, find.at, find.options, { find.options = it }, onPick = { find.pick(it); find.list = false }, onDismiss = { find.list = false },
                    onReplace = if (s.info?.canModify == true && !s.pendingRedaction) ({ find.list = false; st.dialog = Dlg.Search }) else null)
            }
            st.touched159?.let { (page, spot) -> if (!st.lens159 && st.dialog == null) Touched159(spot.found, s.name.removeSuffix(".pdf"),
                onMark = { st.touched159 = null; st.textSel = TextSel(page, spot.first, spot.last) }, onClose = { st.touched159 = null },
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 14.dp).fillMaxWidth()) }
            if (st.lensOn160) Lens159(st, listState, hScroll, docOrigin, { loadScan(it) }, onEdit = { page, a, b ->
                lensBack168 = null
                if (st.startEditing153()) { fullScreen = false; st.one159 = null; st.textSel = TextSel(page, a, b) }
            }) { closeLens168() }
            NotePanel153(st, actions) { id ->
                if (st.startEditing153()) {
                    fullScreen = false; st.selected = id
                    st.overlays.firstOrNull { it.id == id }?.takeIf { it.kind == OverlayKind.TEXT }?.let { o ->
                        st.startEditOverlay(o, o.text.length); autoZoomFor(o.page, o.cx, o.cy, o.fontSize) }
                }
            }
        }

        // next update: walking through the empty fields the check found
        if (!fullScreen && st.missingQueue.isNotEmpty()) Row(Modifier.fillMaxWidth().background(c.surface).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            val q = st.missingQueue
            SButton(stringResource(R.string.unfilled_next, (st.missingIndex + 2).coerceAtMost(q.size), q.size), {
                commitFieldEdit()
                val next = st.missingIndex + 1
                if (next >= q.size) { st.missingQueue = emptyList(); App.toast(App.str(R.string.done)) }
                else { st.missingIndex = next; st.goToMissing(q[next]) }
            }, Modifier.weight(1f).testTag("unfilled_next"), outlined = false)
            IconButton(onClick = { st.missingQueue = emptyList() }) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text) }
        }
        if (!fullScreen && !st.editing153 && st.mode != WsMode.REDACT) WorkspaceBottomBar(st, actions, listState, barScroll, bars159)
    }

    // 1.8.5: back from a tool that is a screen of its own; and what was done is done, the way back is forgotten
    LaunchedEffect(s.id) { if (Back185.screen) st.left185() }
    LaunchedEffect(st.sheet, st.dialog == null, App.busy == null, App.top == scr) { if (!st.sheet && st.dialog == null && App.busy == null && !Back185.screen) { kotlinx.coroutines.delay(1200); if (!Back185.screen) Back185.clear() } }
    if (st.sheet) ActionsSheet(st, actions)
    EditBar159(st)
    WorkspaceDialogs(st, actions, listState, scope)
    Region146Ask(st, actions)
    symbolPanel?.let { id ->
        val start = s.current.overlays.firstOrNull { it.id == id }
        if (start == null || start.kind !in SYMBOL_KINDS) symbolPanel = null
        else {
        // 1.5.2: the page is not covered — when the shape would sit under the small panel, the page moves up a little
        val panelPx = with(androidx.compose.ui.platform.LocalDensity.current) { 190.dp.toPx() }
        LaunchedEffect(id) {
            val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == start.page } ?: return@LaunchedEffect
            val g = s.geoms.getOrNull(start.page) ?: return@LaunchedEffect
            val bottom = item.offset + item.size * ((start.cy + start.h / 2f) / g.height.coerceAtLeast(1f))
            val by = Symbol152.lift(bottom, listState.layoutInfo.viewportEndOffset.toFloat(), panelPx)
            if (by > 0f) listState.animateScrollBy(by)
        }
        SymbolPanel(start,
            onLive = { st.live = it },
            onDone = { done -> symbolPanel = null; st.live = null; if (done != start) st.update(done); st.selected = done.id },
            onAdvanced = { cur -> symbolPanel = null; st.live = null; if (cur != start) st.update(cur); st.dialog = Dlg.Props(cur) })
        }
    }
}

@Composable
internal fun SpeedDialButton(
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
        io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(label, tint, Modifier.fillMaxWidth().padding(horizontal = 2.dp))
    }
}

/** Row of colour dots; the chosen one shows a ring. */
@Composable
fun PaletteRow(selected: Int, onPick: (Int) -> Unit) {
    PALETTE.forEach { DocumentSwatch(it, selected, onPick) }
    // beta.26 (redesign 1.6): the last own colour and "+" for any colour (hue, strength, brightness or #code)
    val c = LocalSignum.current
    var custom by remember { androidx.compose.runtime.mutableIntStateOf(io.github.karlagathon.signumpdf.data.Prefs.customColour) }
    var picking by remember { mutableStateOf(false) }
    if (custom != 0 && PALETTE.none { (it and 0xffffff) == (custom and 0xffffff) }) {
        val on = (custom and 0xffffff) == (selected and 0xffffff)
        Box(Modifier.size(48.dp).clickable(role = androidx.compose.ui.semantics.Role.RadioButton) { onPick(custom) }
            .semantics { contentDescription = "#%06X".format(custom and 0xffffff) }.testTag("palette_custom_last")
            .padding(8.dp).clip(CircleShape).background(if (on) c.accent else c.separator)
            .padding(if (on) 3.dp else 1.dp).clip(CircleShape).background(Color(custom)))
    }
    Box(Modifier.size(48.dp).clickable(role = androidx.compose.ui.semantics.Role.Button) { picking = true }
        .semantics { contentDescription = App.str(R.string.colour_custom) }.testTag("palette_custom")
        .padding(8.dp).clip(CircleShape)
        .background(androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red))),
        contentAlignment = Alignment.Center) {
        Text("+", color = Color.White, fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
    }
    if (picking) CustomColourDialog(if (custom != 0) custom else selected, { picking = false }) { col ->
        picking = false
        custom = col
        io.github.karlagathon.signumpdf.data.Prefs.customColour = col
        onPick(col)
    }
}

/**
 * 1.4.5 items 18 / 19 (mockup "Color & Opacity"): any colour — a saturation / brightness field, a hue bar, a #RRGGBB
 * code that only applies when valid (a wrong code turns the field red), optionally the see-through amount, and a
 * live preview (a highlighted line when [highlightPreview], else a plain swatch).
 */
@Composable
internal fun CustomColourDialog(start: Int, onDismiss: () -> Unit, opacity: Float? = null, highlightPreview: Boolean = false,
                                onOpacity: (Float) -> Unit = {}, onPick: (Int) -> Unit) {
    val c = LocalSignum.current
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(start, it) } }
    var h by remember { androidx.compose.runtime.mutableFloatStateOf(hsv[0]) }
    var sat by remember { androidx.compose.runtime.mutableFloatStateOf(hsv[1]) }
    var v by remember { androidx.compose.runtime.mutableFloatStateOf(hsv[2]) }
    var alpha by remember { androidx.compose.runtime.mutableFloatStateOf(opacity ?: 1f) }
    val colour = android.graphics.Color.HSVToColor(floatArrayOf(h, sat, v))
    var hex by remember { mutableStateOf("%06X".format(start and 0xffffff)) }
    var hexBad by remember { mutableStateOf(false) }
    fun syncHex() { hex = "%06X".format(android.graphics.Color.HSVToColor(floatArrayOf(h, sat, v)) and 0xffffff); hexBad = false }
    io.github.karlagathon.signumpdf.ui.components.SignumDialog(stringResource(if (opacity != null) R.string.c145_colour_opacity else R.string.colour_custom), onDismiss,
        stringResource(R.string.apply), { if (opacity != null) onOpacity(alpha); onPick(colour or (0xFF shl 24)) }) {
        // saturation (left → right) × brightness (top → bottom) for the current hue
        Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(14.dp))
            .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.White, Color(android.graphics.Color.HSVToColor(floatArrayOf(h, 1f, 1f))))))
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            .pointerInput(Unit) {
                fun at(p: androidx.compose.ui.geometry.Offset) {
                    sat = (p.x / size.width).coerceIn(0f, 1f); v = 1f - (p.y / size.height).coerceIn(0f, 1f); syncHex()
                }
                detectTapGestures { at(it) }
            }
            .pointerInput(Unit) {
                detectDragGestures { ch, _ -> ch.consume()
                    sat = (ch.position.x / size.width).coerceIn(0f, 1f); v = 1f - (ch.position.y / size.height).coerceIn(0f, 1f); syncHex() }
            }.testTag("custom_sv")) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val p = androidx.compose.ui.geometry.Offset(sat * size.width, (1f - v) * size.height)
                drawCircle(Color.White, 13.dp.toPx(), p, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
                drawCircle(Color.Black, 15.dp.toPx(), p, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
        }
        // 1.6.1: the rainbow itself is touched and drawn along; from black, white or grey it gives the full colour at once
        fun hue(x: Float, w: Int) { h = (x / w.coerceAtLeast(1)).coerceIn(0f, 1f) * 359.9f; if (sat < .08f || v < .08f) { sat = 1f; v = 1f }; syncHex() }
        Box(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp).height(40.dp).pointerInput(Unit) { detectTapGestures { hue(it.x, size.width) } }
            .pointerInput(Unit) { detectDragGestures({ hue(it.x, size.width) }) { ch, _ -> ch.consume(); hue(ch.position.x, size.width) } }.testTag("custom_hue"), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.fillMaxWidth().height(24.dp).clip(RoundedCornerShape(12.dp)).background(androidx.compose.ui.graphics.Brush.horizontalGradient((0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f, 1f, 1f))) })))
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val r = 15.dp.toPx(); val p = androidx.compose.ui.geometry.Offset((h / 360f * size.width).coerceIn(r, size.width - r), size.height / 2)
                drawCircle(Color(android.graphics.Color.HSVToColor(floatArrayOf(h, 1f, 1f))), r, p); drawCircle(Color.White, r, p, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx())); drawCircle(Color.Black.copy(alpha = .5f), r + 2.dp.toPx(), p, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(HEX_LABEL, color = c.text2, modifier = Modifier.padding(end = 10.dp))
            io.github.karlagathon.signumpdf.ui.components.STextField(hex, { t ->
                hex = t.removePrefix("#").uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                val full = when (hex.length) { 3 -> hex.map { "$it$it" }.joinToString(""); 6 -> hex; else -> null }
                hexBad = full == null && hex.isNotEmpty()
                full?.toIntOrNull(16)?.let { rgb ->
                    val out = FloatArray(3); android.graphics.Color.colorToHSV(rgb or (0xFF shl 24), out); h = out[0]; sat = out[1]; v = out[2]
                }
            }, "#RRGGBB", Modifier.weight(1f).testTag("custom_hex"), isError = hexBad)
        }
        if (hexBad) Text(stringResource(R.string.c145_hex_bad), color = Color(0xFFE5484D), fontSize = 12.sp)
        if (opacity != null) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.c145_opacity), color = c.text, modifier = Modifier.weight(1f))
                Text("${(alpha * 100).roundToInt()} %", color = c.text, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            }
            androidx.compose.material3.Slider(alpha, { alpha = it }, valueRange = 0.1f..0.9f, modifier = Modifier.fillMaxWidth().testTag("custom_opacity"))
        }
        // live preview
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(56.dp).clip(RoundedCornerShape(14.dp)).background(Color.White)
            .border(1.dp, c.separator, RoundedCornerShape(14.dp)).testTag("custom_colour_preview"), contentAlignment = Alignment.Center) {
            if (highlightPreview) Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(32.dp).background(Color(colour).copy(alpha = alpha)),
                contentAlignment = Alignment.Center) { Text(stringResource(R.string.c145_preview_text), color = Color(0xFF1A1A1A)) }
            else Box(Modifier.fillMaxSize().background(Color(colour).copy(alpha = alpha)))
        }
    }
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
/** the page that takes most of the screen */
private fun pageNo161(list: androidx.compose.foundation.lazy.LazyListState): Int {
    val v = list.layoutInfo; val from = v.viewportStartOffset; val to = v.viewportEndOffset
    return (v.visibleItemsInfo.maxByOrNull { minOf(it.offset + it.size, to) - maxOf(it.offset, from) }?.index ?: list.firstVisibleItemIndex) + 1
}

internal fun formatPt(v: Float): String = if (v % 1f == 0f) v.toInt().toString() else "%.1f".format(java.util.Locale.ROOT, v)

/** 1.4.4: undo / redo in the top bar — tap = one step, long press = history; gold enabled, grey disabled */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun UndoRedo144(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, tag: String,
                        onTap: () -> Unit, onLong: () -> Unit) {
    Box(Modifier.size(48.dp).clip(RoundedCornerShape(24.dp))
        .combinedClickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClickLabel = label,
            onClick = onTap, onLongClick = onLong).testTag(tag), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = if (enabled) Color(0xFFE2C98F) else Color(0xFF66666B))
    }
}
private const val HEX_LABEL = "HEX"
