package io.github.karlagathon.signumpdf.ui.v159

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.Compare159
import io.github.karlagathon.signumpdf.pdf.PageGeom
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.BarItem157
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.tools.copyTemp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private val Ground159 = Color(0xFF0A0A0B)

private class Text159(val file: File, val name: String)
private class Both(val old: Text159, val new: Text159, val oldGeoms: List<PageGeom>, val newGeoms: List<PageGeom>, val changes: List<Compare159.Change>, val cut: Boolean)

/** 1.5.9 (mockup "Šta je promijenjeno"): two versions of a text; every difference is gold, two keys lead from one to the next */
@Composable
internal fun CompareScreen159(first: Pair<File, File>? = null) {
    var old by remember { mutableStateOf(first?.let { Text159(it.first, it.first.nameWithoutExtension) }) }; var new by remember { mutableStateOf(first?.let { Text159(it.second, it.second.nameWithoutExtension) }) }
    var both by remember { mutableStateOf<Both?>(null) }; var said by remember { mutableStateOf<Int?>(null) }
    fun take(u: Uri?, first: Boolean) { u ?: return
        App.launchBusy(App.str(R.string.loading)) {
            val (f, n) = copyTemp(u)
            if (withContext(Dispatchers.IO) { PdfEngine.needsPassword(f) || PdfEngine.info(f).encrypted }) { f.delete(); App.toast(App.str(R.string.unlock_first)); return@launchBusy }
            said = null; val s = Text159(f, n.removeSuffix(".pdf")); if (first) old = s else new = s
        } }
    val pickOld = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { take(it, true) }
    val pickNew = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { take(it, false) }
    fun go() { val a = old ?: return; val b = new ?: return
        App.launchBusy(App.str(R.string.comparing)) {
            val r = withContext(Dispatchers.IO) {
                fun words(f: File) = PdfEngine.geoms(f).indices.flatMap { p -> Compare159.words(PdfEngine.scanPage(f, p), p) }
                val wa = words(a.file); val wb = words(b.file)
                if (wa.isEmpty() || wb.isEmpty()) R.string.d159_cmp_none else {
                    val c = Compare159.compare(wa, wb)
                    if (c == null) R.string.d159_cmp_other else if (c.changes.isEmpty()) R.string.d159_cmp_same else Both(a, b, PdfEngine.geoms(a.file), PdfEngine.geoms(b.file), c.changes, c.cut) }
            }
            if (r is Both) { said = null; both = r } else said = r as Int
        } }
    val shown = both
    if (shown != null) { Changes159(shown) { both = null }; return }
    val fit = fit157(); val tap = stringResource(R.string.d159_cmp_pick); io.github.karlagathon.signumpdf.ui.components.LowBars158()
    Column(Modifier.fillMaxSize().background(Ground159).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).testTag("compare159")) {
        SignumTopBar(stringResource(R.string.d159_cmp), onBack = { App.back() })
        val one: @Composable (Modifier) -> Unit = { m -> Choice159(Art159.OLD, stringResource(R.string.d159_cmp_old), old?.name ?: tap, null, "compare159_old", m, if (fit.low) 104.dp else 138.dp) { pickOld.launch(arrayOf("application/pdf")) } }
        val two: @Composable (Modifier) -> Unit = { m -> Choice159(Art159.FRESH, stringResource(R.string.d159_cmp_new), new?.name ?: tap, null, "compare159_new", m, if (fit.low) 104.dp else 138.dp) { pickNew.launch(arrayOf("application/pdf")) } }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val wide = Modifier.widthIn(max = 860.dp).fillMaxWidth()
            said?.let { Plate159(if (it == R.string.d159_cmp_same) Icons.Outlined.Check else Icons.Outlined.Info, stringResource(it), null, "compare159_said", wide) }
            if (fit.one) Row(wide.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(14.dp)) { one(Modifier.weight(1f).fillMaxHeight()); two(Modifier.weight(1f).fillMaxHeight()) } else { one(wide); two(wide) }
        }
        Gold159(stringResource(R.string.compare), "compare159_go", Modifier.align(Alignment.CenterHorizontally).widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = if (fit.low) 6.dp else 14.dp), old != null && new != null) { go() }
    }
}

@Composable
private fun Changes159(b: Both, onClose: () -> Unit) {
    val fit = fit157(); var at by remember { mutableIntStateOf(0) }; var list by remember { mutableStateOf(false) }
    BackHandler { if (list) list = false else onClose() }
    val left = rememberLazyListState(); val right = rememberLazyListState(); val now = b.changes[at]
    var room by remember { mutableIntStateOf(0) }
    val ra = remember(b) { PageRenderer(b.old.file) }; val rb = remember(b) { PageRenderer(b.new.file) }
    DisposableEffect(b) { onDispose { ra.close(); rb.close() } }
    // two pages side by side need width
    val two = fit.lying || fit.tablet
    fun boxes(old: Boolean, page: Int) = b.changes.withIndex().flatMap { (i, c) -> (if (old) c.oldAt else c.newAt).filter { it.first == page }.map { it.second to (i == at) } }
    io.github.karlagathon.signumpdf.ui.components.LowBars158()
    if (list) { ChangeList159(b, at, { at = it; list = false }) { list = false }; return }
    Column(Modifier.fillMaxSize().background(Ground159).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).testTag("changes159")) {
        if (!fit.low) SignumTopBar(if (two) stringResource(R.string.d159_cmp) else b.new.name, onBack = onClose)
        Box(Modifier.fillMaxWidth().weight(1f)) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // the two columns move together
                fun with(o: LazyListState) = object : NestedScrollConnection {
                    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset { if (consumed.y != 0f) o.dispatchRawDelta(-consumed.y); return Offset.Zero } }
                if (two) Pages(ra, b.oldGeoms, left, stringResource(R.string.d159_cmp_old), false, Modifier.weight(1f).nestedScroll(remember { with(right) }), { room = it }) { boxes(true, it) }
                Pages(rb, b.newGeoms, right, if (two) stringResource(R.string.d159_cmp_new) else null, true, Modifier.weight(1f).then(if (two) Modifier.nestedScroll(remember { with(left) }) else Modifier), { room = it }) { boxes(false, it) }
            }
            LaunchedEffect(at, room) {
                if (room <= 0) return@LaunchedEffect
                suspend fun show(s: LazyListState, g: List<PageGeom>, page: Int, box: RectF2?) { val p = page.coerceIn(0, g.lastIndex); val k = room / g[p].width.coerceAtLeast(1f)
                    s.scrollToItem(p, (((box?.top ?: 0f) * k) - s.layoutInfo.viewportSize.height * .3f).roundToInt().coerceAtLeast(0)) }
                if (two) show(left, b.oldGeoms, now.oldPage, now.oldAt.firstOrNull()?.second)
                show(right, b.newGeoms, now.newPage, now.newAt.firstOrNull()?.second)
            }
            val bar = listOf(BarItem157("back", Icons.Outlined.KeyboardArrowUp, stringResource(R.string.previous)) { at = (at - 1 + b.changes.size) % b.changes.size },
                BarItem157("count", null, stringResource(R.string.d159_cmp_change), draw = { Text("${at + 1} / ${b.changes.size}" + if (b.cut) "+" else "", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }) { list = true },
                BarItem157("next", Icons.Outlined.KeyboardArrowDown, stringResource(R.string.next)) { at = (at + 1) % b.changes.size }, BarItem157("list", Icons.Outlined.FormatListBulleted, stringResource(R.string.d159_cmp_list)) { list = true })
            Bar159(bar, BarItem157("close", Icons.Outlined.Close, stringResource(R.string.close), run = onClose), "changes159_bar", Modifier.align(Alignment.BottomCenter).padding(horizontal = 14.dp, vertical = if (fit.low) 6.dp else 14.dp).widthIn(max = 600.dp).fillMaxWidth(),
                head = { Words(now, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (fit.low) 5.dp else 10.dp).testTag("changes159_now"), if (fit.low) 1 else 3) })
        }
    }
}

@Composable
private fun ChangeList159(b: Both, at: Int, onPick: (Int) -> Unit, onClose: () -> Unit) = Column(Modifier.fillMaxSize().background(Ground159).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).testTag("changes159_list")) {
    SignumTopBar(stringResource(R.string.d159_cmp_list), onBack = onClose)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        itemsIndexed(b.changes) { i, c ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (i == at) Champagne.Chosen else Color(0xFF151518)).clickable(role = Role.Button) { onPick(i) }.padding(14.dp).testTag("change159_$i"), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", color = Champagne.Soft, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.widthIn(min = 34.dp))
                Column(Modifier.weight(1f)) { Words(c, Modifier, 6); Text(stringResource(R.string.d159_page, c.newPage + 1), color = Color(0xFFAAA69D), fontSize = 14.sp, modifier = Modifier.padding(top = 3.dp)) }
            }
        }
    }
}

/** before → after; what is gone is crossed out */
@Composable
private fun Words(c: Compare159.Change, modifier: Modifier, most: Int) = Text(buildAnnotatedString {
    if (c.before.isNotEmpty()) withStyle(SpanStyle(color = Color(0xFFB4B0A7), textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)) { append(c.before.take(260)) }
    if (c.before.isNotEmpty() && c.after.isNotEmpty()) append("  →  ")
    if (c.after.isNotEmpty()) withStyle(SpanStyle(color = Champagne.Soft, fontWeight = FontWeight.SemiBold)) { append(c.after.take(260)) }
}, color = Color.White, fontSize = 17.sp, lineHeight = 22.sp, maxLines = most, overflow = TextOverflow.Ellipsis, modifier = modifier)

@Composable
private fun Pages(r: PageRenderer, geoms: List<PageGeom>, state: LazyListState, label: String?, gold: Boolean, modifier: Modifier, onRoom: (Int) -> Unit, boxes: (Int) -> List<Pair<RectF2, Boolean>>) {
    BoxWithConstraints(modifier.fillMaxHeight()) {
        val w = constraints.maxWidth; val d = LocalDensity.current
        LaunchedEffect(w) { onRoom(w) }
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(bottom = 190.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(geoms) { i, g ->
                val k = w / g.width.coerceAtLeast(1f); val h = (g.height * k).roundToInt().coerceAtLeast(1)
                var b by remember(i, w) { mutableStateOf<Bitmap?>(null) }; LaunchedEffect(i, w) { b = r.render(i, w, h) }
                Box(Modifier.fillMaxWidth().height(with(d) { h.toDp() }).background(Color.White)) {
                    b?.takeIf { !it.isRecycled }?.let { Image(it.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds) }
                    Canvas(Modifier.matchParentSize()) { val s = 2.dp.toPx()
                        boxes(i).forEach { (q, on) -> val o = Offset(q.left * k - s, q.top * k - s); val z = Size((q.right - q.left) * k + 2 * s, (q.bottom - q.top) * k + 2 * s)
                            drawRoundRect(if (gold) Color(0x66E3BE6E) else Color(0x40808080), o, z, CornerRadius(2 * s)); if (on) drawRoundRect(if (gold) Color(0xFFB07F22) else Color(0xFF606060), o, z, CornerRadius(2 * s), style = Stroke(s)) } }
                }
            }
        }
        if (label != null) Box(Modifier.padding(10.dp).clip(RoundedCornerShape(10.dp)).background(if (gold) Champagne.Soft else Color(0xFF2A2A2E)).padding(horizontal = 12.dp, vertical = 4.dp)) {
            Text(label, color = if (gold) Champagne.Ink else Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
    }
}
