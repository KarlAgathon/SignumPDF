package io.github.karlagathon.signumpdf.ui.workspace

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.diagnostics.Diagnostics
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.PrintLayout
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.components.V2Label
import io.github.karlagathon.signumpdf.ui.components.V2Tile
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.components.frame185
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/* 1.8.5 (approved 29.12.2026, "Signum: pregled menija" B-F): the pieces the windows of the tools are made of */

/** which pages: large tiles with a picture instead of small words in a row that is cut off */
@Composable
internal fun Pages185(count: Int, current: Int, pick: PrintLayout.Pick, onPick: (PrintLayout.Pick) -> Unit, range: String, onRange: (String) -> Unit, wrong: Boolean, tag: String, extra: List<PrintLayout.Pick>) {
    V2Label(stringResource(R.string.print_pages))
    @Composable fun one(p: PrintLayout.Pick, icon: ImageVector, name: String, sub: String?, m: Modifier) = V2Tile(name, sub, pick == p, m.testTag("$tag${p.name.lowercase()}"), icon) { onPick(p) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        one(PrintLayout.Pick.ALL, Icons.Outlined.LibraryBooks, stringResource(R.string.cat_all), "$count", Modifier.weight(1f))
        one(PrintLayout.Pick.CURRENT, Icons.Outlined.Description, stringResource(R.string.scope_this), "${current + 1}", Modifier.weight(1f))
        one(PrintLayout.Pick.RANGE, Icons.Outlined.Tag, stringResource(R.string.scope_range), if (count > 9) "3–10" else "1–${count.coerceAtLeast(2)}", Modifier.weight(1f))
    }
    if (extra.isNotEmpty() && count > 1) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        extra.forEach { p -> one(p, Icons.Outlined.FilterNone, stringResource(if (p == PrintLayout.Pick.ODD) R.string.print_odd else R.string.print_even), if (p == PrintLayout.Pick.ODD) "1, 3, 5" else "2, 4, 6", Modifier.weight(1f)) } }
    if (pick == PrintLayout.Pick.RANGE) STextField(range, onRange, stringResource(R.string.print_range_hint), Modifier.padding(top = 6.dp), isError = wrong)
}

/** a name, its value and a gold slider */
@Composable
internal fun Slide185(name: String, value: String, now: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) { Text(name, color = c.text2, fontSize = 15.sp, modifier = Modifier.weight(1f)); Text(value, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
    Slider(now, onChange, valueRange = range, colors = sliderColors(), modifier = Modifier.semantics { contentDescription = name })
}

/** the password twice and what others may do; the same in the document and as a tool */
@Composable
internal fun Protect185(p1: String, on1: (String) -> Unit, p2: String, on2: (String) -> Unit, print: Boolean, onPrint: (Boolean) -> Unit, copy: Boolean, onCopy: (Boolean) -> Unit, change: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalSignum.current
    STextField(p1, on1, stringResource(R.string.password), password = true)
    STextField(p2, on2, stringResource(R.string.password_repeat), password = true)
    if (p2.isNotEmpty() && p1 != p2) Text(stringResource(R.string.password_mismatch), color = c.error, fontSize = 14.sp)
    V2Label(stringResource(R.string.x185_others))
    @Composable fun line(icon: ImageVector, name: Int, on: Boolean, set: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.padding(end = 14.dp).size(25.dp)); Box(Modifier.weight(1f)) { SwitchRow(stringResource(name), null, on, set) } }
    line(Icons.Outlined.Print, R.string.allow_print, print, onPrint); line(Icons.Outlined.ContentCopy, R.string.allow_copy, copy, onCopy); line(Icons.Outlined.Edit, R.string.allow_modify, change, onChange)
}

/** Pure (tested): the frame of a page, as shares of its width and height: left, top, right, bottom */
internal object PageFrame185 {
    const val LEAST = .08f
    /** what lies under the finger: 0-3 corners (left top, right top, right bottom, left bottom), 4-7 sides (left, top, right, bottom), 8 = the frame itself, -1 = nothing */
    fun hit(f: List<Float>, x: Float, y: Float, w: Float, h: Float, reach: Float): Int {
        val l = f[0] * w; val t = f[1] * h; val r = f[2] * w; val b = f[3] * h
        val c = listOf(l to t, r to t, r to b, l to b).map { (a, d) -> kotlin.math.hypot(a - x, d - y) }
        val near = c.indices.minBy { c[it] }; if (c[near] <= reach) return near
        val inY = y in t..b; val inX = x in l..r
        val sides = listOf(if (inY) kotlin.math.abs(x - l) else Float.MAX_VALUE, if (inX) kotlin.math.abs(y - t) else Float.MAX_VALUE, if (inY) kotlin.math.abs(x - r) else Float.MAX_VALUE, if (inX) kotlin.math.abs(y - b) else Float.MAX_VALUE)
        val s = sides.indices.minBy { sides[it] }; if (sides[s] <= reach * .8f) return 4 + s
        return if (inX && inY) 8 else -1
    }
    /** [part] moved by a share of the page; the frame never leaves the page and never gets smaller than [LEAST] */
    fun move(f: List<Float>, part: Int, dx: Float, dy: Float): List<Float> {
        if (part == 8) { val x = dx.coerceIn(-f[0], 1f - f[2]); val y = dy.coerceIn(-f[1], 1f - f[3]); return listOf(f[0] + x, f[1] + y, f[2] + x, f[3] + y) }
        val left = part == 0 || part == 3 || part == 4; val right = part == 1 || part == 2 || part == 6; val top = part == 0 || part == 1 || part == 5; val bottom = part == 2 || part == 3 || part == 7
        return listOf(if (left) (f[0] + dx).coerceIn(0f, f[2] - LEAST) else f[0], if (top) (f[1] + dy).coerceIn(0f, f[3] - LEAST) else f[1],
            if (right) (f[2] + dx).coerceIn(f[0] + LEAST, 1f) else f[2], if (bottom) (f[3] + dy).coerceIn(f[1] + LEAST, 1f) else f[3])
    }
    val FULL = listOf(0f, 0f, 1f, 1f)
}

/** the edges of the paper on a page, found with the same finders as before; null = nothing was found */
private suspend fun edges185(ctx: android.content.Context, bitmap: Bitmap): List<Float>? = withContext(Dispatchers.IO) {
    // beta.28: first the textured strips (blanket, carpet, wood) beside the paper
    val px = IntArray(bitmap.width * bitmap.height); bitmap.getPixels(px, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    val strips = io.github.karlagathon.signumpdf.scan.PaperBounds.find(px, bitmap.width, bitmap.height)
    if (io.github.karlagathon.signumpdf.scan.PaperBounds.cuts(strips)) return@withContext listOf(strips[0], strips[1], strips[2], strips[3])
    // beta.28 (owner 14.12.2026: scanned form with a blanket on both sides): the corner model tells paper from fabric; the edge finder is the fallback
    val q = io.github.karlagathon.signumpdf.scan.DocAlignerModel.detect(ctx, bitmap)
        ?.takeIf { it.confidence >= .35f && io.github.karlagathon.signumpdf.scan.CropGeometry.valid(it.corners) && io.github.karlagathon.signumpdf.scan.CropDecision.area(it.corners) in .15f..0.98f }?.corners
        ?: run { val engine = io.github.karlagathon.signumpdf.scan.OpenCvScanner
            if (!engine.initialize()) null else engine.analyze(io.github.karlagathon.signumpdf.scan.QuadDetector.luminance(px), bitmap.width, bitmap.height, px).corners }
    // inner rectangle of the found page: a slightly tilted page keeps no strip of background
    q?.let { listOf(maxOf(it[0], it[6]), maxOf(it[1], it[3]), minOf(it[2], it[4]), minOf(it[5], it[7])) }
}?.map { it.coerceIn(0f, 1f) }?.takeIf { it[2] - it[0] >= PageFrame185.LEAST && it[3] - it[1] >= PageFrame185.LEAST }

/** 1.8.5 (F): the page is cut by pulling a corner or a side on the page itself; for this page or for all */
@Composable
internal fun PageCrop185(st: WsState, a: DocActions, d: Dlg.PageCrop, onDismiss: () -> Unit) {
    val s = st.s; val page = d.page; val geom = s.geoms.getOrNull(page); val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    if (geom == null) { LaunchedEffect(d) { st.dialog = null }; return }
    val revision = s.current.rev
    var picture by remember(d, revision) { mutableStateOf<Bitmap?>(null) }; var frame by remember(d, revision) { mutableStateOf(PageFrame185.FULL) }; val steps = remember(d, revision) { mutableStateListOf<List<Float>>() }
    var all by remember(d) { mutableStateOf(false) }; var finding by remember(d) { mutableStateOf(false) }; var held by remember { mutableIntStateOf(-1) }
    LaunchedEffect(d, revision) { val w = 900; picture = s.renderer?.render(page, w, (w * geom.height / geom.width).toInt().coerceIn(1, 1800)) }
    fun put(f: List<Float>) { if (f != frame) { steps += frame; frame = f } }
    fun apply() {
        if (s.info?.canModify != true || s.current.rev != revision || !a.redactionGate()) return
        val f = frame; if (f == PageFrame185.FULL) { st.dialog = null; return }
        val pages = if (all) s.geoms.indices.toList() else listOf(page)
        // the same share is cut from every page; pages of one size are done together
        val groups = pages.groupBy { s.geoms[it].width to s.geoms[it].height }.toList()
        if (groups.any { (g, _) -> (f[2] - f[0]) * g.first < 12f || (f[3] - f[1]) * g.second < 12f }) { App.toast(App.str(R.string.crop_invalid)); return }
        App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
            s.commitPages(ctx) { src, out ->
                var from = src; val temps = ArrayList<File>()
                try { groups.forEachIndexed { n, (g, list) ->
                    val to = if (n == groups.lastIndex) out else File(out.parentFile, "crop_${System.nanoTime()}.pdf").also { temps += it }
                    PdfTools.crop(from, to, list, f[0] * g.first, f[1] * g.second, (1f - f[2]) * g.first, (1f - f[3]) * g.second); from = to }
                } finally { temps.forEach { it.delete() } }
            }
            st.selected = null; st.nativeSel = null; st.annotSel = null; st.textSel = null
            st.scans.clear(); st.tool = Tool.SELECT; st.dialog = null
        }
    }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val lying = fit157().lying; val gold = Color(0xFFE2C98F)
        @Composable fun key(icon: ImageVector, name: String, tag: String, on: Boolean, enabled: Boolean, m: Modifier, run: () -> Unit) = Column(m.graphicsLayer { alpha = if (enabled) 1f else .4f }.clip(RoundedCornerShape(16.dp)).background(if (on) gold else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = run).semantics { selected = on }.testTag(tag).heightIn(min = 62.dp).padding(horizontal = 3.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = if (on) Champagne.Ink else Champagne.Soft, modifier = Modifier.size(28.dp)); AdaptiveLabel(name, if (on) Champagne.Ink else Color.White, Modifier.fillMaxWidth().padding(top = 2.dp), maxSp = 15f, minSp = 10f, lines = 1) }
        val keys: @Composable (Modifier) -> Unit = { m ->
            key(Icons.Outlined.AutoFixHigh, stringResource(R.string.c183_auto), "pagecrop_auto", false, picture != null && !finding, m) { val b = picture ?: return@key; finding = true
                scope.launch { try { val f = edges185(ctx, b); if (st.dialog == d && s.current.rev == revision) { if (f == null) App.toast(App.str(R.string.scan_no_edges)) else put(f) } }
                    catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel } catch (failure: Throwable) { App.fail(failure) } finally { finding = false } } }
            key(Icons.Outlined.Fullscreen, stringResource(R.string.w160_whole), "pagecrop_full", false, !finding, m) { put(PageFrame185.FULL) }
            key(Icons.Outlined.Description, stringResource(R.string.scope_this), "pagecrop_this", !all, true, m) { all = false }
            if (s.geoms.size > 1) key(Icons.Outlined.LibraryBooks, stringResource(R.string.cat_all) + " ${s.geoms.size}", "pagecrop_all", all, true, m) { all = true }
        }
        val done = stringResource(R.string.done); val may = picture != null && !finding && s.info?.canModify == true
        val check: @Composable () -> Unit = { Box(Modifier.size(60.dp).graphicsLayer { alpha = if (may) 1f else .4f }.clip(CircleShape).background(Champagne.Fill).clickable(enabled = may, role = Role.Button, onClickLabel = done) { apply() }.semantics { contentDescription = done }.testTag("pagecrop_done"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Check, null, tint = Champagne.Ink, modifier = Modifier.size(32.dp)) } }
        val paper: @Composable (Modifier) -> Unit = { m -> BoxWithConstraints(m.padding(24.dp), contentAlignment = Alignment.Center) {
            val b = picture; if (b == null) { CircularProgressIndicator(color = gold); return@BoxWithConstraints }
            val k = minOf(maxWidth.value / geom.width, maxHeight.value / geom.height)
            Box(Modifier.size((geom.width * k).dp, (geom.height * k).dp)) {
                Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                val now by rememberUpdatedState(frame); val off by rememberUpdatedState(finding)
                // the finger may begin a little outside of the page, so a corner at its very edge can be held too
                // a corner or side at the edge of the phone: dragging it is not Android's Back
                val reach = with(LocalDensity.current) { 28.dp.toPx() }
                fun Modifier.mine(x: () -> Float, y: () -> Float) = systemGestureExclusion { c -> val at = Offset(x() * c.size.width, y() * c.size.height); androidx.compose.ui.geometry.Rect(at - Offset(reach * 2, reach), at + Offset(reach * 2, reach)) }
                val held185 = Modifier.mine({ now[0] }, { now[1] }).mine({ now[2] }, { now[1] }).mine({ now[0] }, { now[3] }).mine({ now[2] }, { now[3] }).mine({ now[0] }, { (now[1] + now[3]) / 2 }).mine({ now[2] }, { (now[1] + now[3]) / 2 })
                Canvas(Modifier.fillMaxSize().then(held185).testTag("pagecrop_page").pointerInput(d, revision) { awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false); if (off) return@awaitEachGesture
                    val part = PageFrame185.hit(now, down.position.x, down.position.y, size.width.toFloat(), size.height.toFloat(), 40.dp.toPx()); if (part < 0) return@awaitEachGesture
                    val from = now; held = part; down.consume(); var moved = false
                    try { while (true) { val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break; if (!c.pressed) break
                        if (c.positionChanged()) { if (!moved) { moved = true; steps += from }; frame = PageFrame185.move(from, part, (c.position.x - down.position.x) / size.width, (c.position.y - down.position.y) / size.height); c.consume() } } } finally { held = -1 } } }) {
                    val l = frame[0] * size.width; val t = frame[1] * size.height; val r = frame[2] * size.width; val o = frame[3] * size.height; val shade = Color.Black.copy(alpha = .58f)
                    drawRect(shade, size = Size(l, size.height)); drawRect(shade, Offset(r, 0f), Size(size.width - r, size.height)); drawRect(shade, Offset(l, 0f), Size(r - l, t)); drawRect(shade, Offset(l, o), Size(r - l, size.height - o))
                    // the same frame as in the scanner; its sides are counted top, right, bottom, left
                    val bar = 84.dp.toPx()
                    frame185(listOf(Offset(l, t), Offset(r, t), Offset(r, o), Offset(l, o)), if (held in 0..3) held else -1, when (held) { 5 -> 0; 6 -> 1; 7 -> 2; 4 -> 3; else -> -1 }, 1.dp.toPx()) { (if (it % 2 == 0) r - l else o - t) >= bar }
                }
                if (finding) CircularProgressIndicator(Modifier.align(Alignment.Center), color = gold)
            }
        } }
        Column(Modifier.fillMaxSize().background(Color(0xFF0B0B0C)).windowInsetsPadding(WindowInsets.safeDrawing).testTag("pagecrop185")) {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                val cancel = stringResource(R.string.cancel); val undo = stringResource(R.string.undo)
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = cancel, onClick = onDismiss).semantics { contentDescription = cancel }.testTag("pagecrop_cancel"), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(stringResource(R.string.x185_crop_page), color = Color.White, fontSize = 18.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.c183_hint), color = Color(0xFFA8A39A), fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Box(Modifier.size(48.dp).graphicsLayer { alpha = if (steps.isEmpty()) .35f else 1f }.clip(CircleShape).clickable(enabled = steps.isNotEmpty(), role = Role.Button, onClickLabel = undo) { frame = steps.removeAt(steps.lastIndex) }.semantics { contentDescription = undo }.testTag("pagecrop_undo"), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, null, tint = Champagne.Soft, modifier = Modifier.size(25.dp)) }
            }
            if (lying) Row(Modifier.weight(1f)) { paper(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(104.dp).fillMaxHeight().padding(end = 8.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) { keys(Modifier.weight(1f).fillMaxWidth()); check() } }
            else { paper(Modifier.weight(1f).fillMaxWidth())
                Row(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) { keys(Modifier.weight(1f)); check() } }
        }
    }
}
