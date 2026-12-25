package io.github.karlagathon.signumpdf.ui.v159

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.DocumentSession
import io.github.karlagathon.signumpdf.ui.components.BarItem157
import io.github.karlagathon.signumpdf.ui.components.CameraRow153
import io.github.karlagathon.signumpdf.ui.components.Round153
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.theme.Champagne

private val Night159 = Color(0xFF0A0A0B)

/** Pure (tested): which scanned pages are left out. A page is known by its picture and, for a doubled page, by which one of them it is — so order and turning do not matter. */
internal object Left159 {
    fun keys(files: List<String>): List<String> { val seen = HashMap<String, Int>(); return files.map { f -> val n = seen.getOrDefault(f, 0); seen[f] = n + 1; "$f#$n" } }
    fun taken(files: List<String>, off: Set<String>): Set<Int> = keys(files).withIndex().filter { it.value !in off }.map { it.index }.toSet()
}

/** 1.5.9 (his idea 23.12.2026): the number of pages under the scan; a touch opens all of them */
@Composable
internal fun Stack162(taken: Int, count: Int, enabled: Boolean, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val label = if (taken == count) pluralStringResource(R.plurals.p159_pages, count, count) else stringResource(R.string.d159_n_of, taken, count)
    Column(modifier.clip(shape).background(Color(0xFF1C1A15)).border(1.5.dp, if (enabled) Champagne.Soft else Champagne.Soft.copy(alpha = .4f), shape).clickable(enabled = enabled, role = Role.Button, onClick = onOpen).testTag("scan159_stack").padding(horizontal = 2.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.weight(1f, fill = false).size(38.dp, 36.dp)) {
            for (k in listOf(0, 2, 1)) Box(Modifier.offset((2 + k * 6).dp, 2.dp).size(22.dp, 31.dp).rotate((k - 1) * 13f).clip(RoundedCornerShape(3.dp)).background(if (k == 1) Color.White else Color(0xFFCFCABD)).border(.7.dp, Color(0xFF888888), RoundedCornerShape(3.dp))) }
        io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(label, Color.White, Modifier.fillMaxWidth(), maxSp = 13.5f, minSp = 9f, lines = 2)
    }
}

@Composable
private fun Leaf159(picture: Bitmap?, number: String, gold: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(9.dp)
    Box(modifier.aspectRatio(.72f).clip(shape).background(Color.White).border(if (gold) 3.dp else 1.dp, if (gold) Champagne.Soft else Color(0xFF3A3A3F), shape)) {
        picture?.takeIf { !it.isRecycled }?.let { Image(it.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xC4000000)).padding(horizontal = 9.dp, vertical = 2.dp)) {
            Text(number, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
    }
}

/**
 * 1.5.9: all pages of the scan side by side, every one ticked. What is not wanted is touched and becomes pale: it stays in the scan
 * and is only not saved or shared. The buttons always say how many it will be.
 */
@Composable
internal fun Pages159(count: Int, taken: Set<Int>, enabled: Boolean, thumb: @Composable (Int) -> Bitmap?, big: @Composable (Int, () -> Unit) -> Unit, onToggle: (Int) -> Unit, onAll: () -> Unit, onNone: () -> Unit,
                      onThrow: () -> Unit, onShare: () -> Unit, onSave: () -> Unit, onContinue: () -> Unit, onClose: () -> Unit) {
    val fit = fit157(); io.github.karlagathon.signumpdf.ui.components.LowBars158()
    var looking by remember { mutableStateOf(false) }
    var open by remember { mutableIntStateOf(-1) }
    BackHandler { if (open >= 0) open = -1 else onClose() }
    val grid: @Composable (Modifier) -> Unit = { m ->
        LazyVerticalGrid(GridCells.Fixed(if (fit.low) 4 else if (fit.tablet) (if (fit.lying) 7 else 5) else 3), m.testTag("pages159_grid"), state = rememberLazyGridState(), contentPadding = PaddingValues(18.dp),
            horizontalArrangement = Arrangement.spacedBy(if (fit.low) 14.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            items(count, key = { it }) { i ->
                val on = i in taken
                Box(Modifier.fillMaxWidth().clickable(enabled = enabled, role = if (looking) Role.Button else Role.Checkbox) { if (looking) open = i else onToggle(i) }
                    .semantics { if (!looking) toggleableState = if (on) ToggleableState.On else ToggleableState.Off; contentDescription = "${i + 1}" }.testTag("page159_$i")) {
                    Leaf159(thumb(i), "${i + 1}", on, Modifier.fillMaxWidth().alpha(if (on) 1f else .4f))
                    Tick159(on, Modifier.align(Alignment.TopEnd).offset(8.dp, (-8).dp), 30.dp)
                }
            }
        }
    }
    val tools = listOf(BarItem157("all", Icons.Outlined.DoneAll, stringResource(R.string.d159_all), run = onAll), BarItem157("none", Icons.Outlined.RemoveDone, stringResource(R.string.d159_none), run = onNone),
        BarItem157("big", Icons.Outlined.OpenInFull, stringResource(R.string.d159_enlarge), looking) { looking = !looking }) + (if (taken.size in 1 until count) listOf(BarItem157("throw", Icons.Outlined.Delete, stringResource(R.string.d159_throw), run = onThrow)) else emptyList())
    val some = enabled && taken.isNotEmpty()
    val buttons: @Composable (Modifier, Boolean) -> Unit = { m, small ->
        CameraRow153(Round153(Icons.Outlined.Share, stringResource(R.string.d153_share_n, taken.size), "pages159_share", some, onShare), Round153(Icons.Outlined.Save, stringResource(R.string.d153_save_n, taken.size), "pages159_save", some, onSave),
            Round153(Icons.Outlined.AddAPhoto, stringResource(R.string.d149_continue), "pages159_continue", enabled, onContinue), m, mainSize = if (small) 64.dp else 80.dp, sideSize = if (small) 50.dp else 60.dp) }
    Box(Modifier.fillMaxSize().background(Night159).testTag("pages159")) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
            SignumTopBar(if (taken.size == count) pluralStringResource(R.plurals.p159_pages, count, count) else stringResource(R.string.d159_n_of, taken.size, count), onBack = onClose)
            if (fit.low) Row(Modifier.fillMaxWidth().weight(1f)) {
                grid(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(264.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(end = 8.dp), verticalArrangement = Arrangement.Center) {
                    for (two in tools.chunked(2)) Row(Modifier.fillMaxWidth()) { two.forEach { io.github.karlagathon.signumpdf.ui.components.Entry157(it, "pages159_${it.key}", Modifier.weight(1f)) } }
                    buttons(Modifier, true)
                }
            } else {
                grid(Modifier.fillMaxWidth().weight(1f))
                Bar159(tools, null, "pages159", Modifier.padding(horizontal = 14.dp, vertical = 6.dp).widthIn(max = 620.dp).fillMaxWidth().align(Alignment.CenterHorizontally))
                buttons(Modifier.padding(bottom = 6.dp).widthIn(max = 620.dp).align(Alignment.CenterHorizontally), false)
            }
        }
        if (open in 0 until count) Box(Modifier.matchParentSize().background(Color.Black).testTag("page159_big")) { big(open) { open = -1 } }
    }
}

/** 1.5.9: which page is missing — a dashed place among the small pages; a touch takes its picture */
@Composable
internal fun Gap159(n: Int, enabled: Boolean, modifier: Modifier, onTake: () -> Unit) {
    val label = stringResource(R.string.d159_missing, n)
    Box(modifier.aspectRatio(.72f).clip(RoundedCornerShape(10.dp)).background(Color(0xFF25211A)).clickable(enabled = enabled, role = Role.Button, onClick = onTake).semantics { contentDescription = label }.testTag("gap159_$n"), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            drawRoundRect(Champagne.Soft, androidx.compose.ui.geometry.Offset(1.5.dp.toPx(), 1.5.dp.toPx()), androidx.compose.ui.geometry.Size(size.width - 3.dp.toPx(), size.height - 3.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(9.dp.toPx()),
                style = androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())))) }
        Text("$n", color = Champagne.Soft, fontSize = 23.sp, fontWeight = FontWeight.Bold)
    }
}

/** the numbers above the camera while one missing page is taken */
@Composable
internal fun Numbers159(of: Int, want: Int, modifier: Modifier = Modifier) {
    // a long document: only the neighbours
    val shown = if (of <= 6) (1..of).toList() else ((want - 2)..(want + 2)).filter { it in 1..of }
    Column(modifier.testTag("numbers159"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { shown.forEach { k -> val on = k == want; val s = RoundedCornerShape(13.dp)
            Box(Modifier.clip(s).background(if (on) Color(0xFF2A251A) else Color(0xE01C1C1F)).border(1.5.dp, if (on) Champagne.Soft else Color(0xFF4A4A4F), s).padding(horizontal = 14.dp, vertical = 7.dp)) {
                Text("$k", color = if (on) Champagne.Soft else Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) } } }
        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xE0151515)).padding(horizontal = 14.dp, vertical = 6.dp)) { Text(stringResource(R.string.d159_page, want), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
    }
}

internal class Target159(val uri: String, val name: String, val pages: Int)

/** 1.5.9: where the scan goes — a document of its own (first), the one used last, or any other */
@Composable
internal fun Where159(pages: Int, last: Target159?, onNew: () -> Unit, onLast: () -> Unit, onOther: () -> Unit, onClose: () -> Unit) {
    val fit = fit157(); io.github.karlagathon.signumpdf.ui.components.LowBars158(); BackHandler { onClose() }
    val new: @Composable (Modifier) -> Unit = { m -> Choice159(Art159.NEW, stringResource(R.string.d159_new_doc), stringResource(R.string.d159_new_doc_sub), true, "where159_new", m, if (fit.low) 120.dp else 138.dp, onNew) }
    val old: @Composable (Modifier) -> Unit = { m -> if (last != null) Choice159(Art159.ADD, last.name, if (last.pages > 0) stringResource(R.string.d159_add_sub, last.pages) else stringResource(R.string.d159_add_sub0), null, "where159_last", m, if (fit.low) 120.dp else 138.dp, onLast) }
    val other: @Composable (Modifier) -> Unit = { m -> val s = RoundedCornerShape(20.dp)
        Row(m.clip(s).background(Color(0xFF151518)).border(1.dp, Color(0xFF34343A), s).clickable(role = Role.Button, onClick = onOther).heightIn(min = 56.dp).padding(horizontal = 16.dp).testTag("where159_other"), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.FolderOpen, null, tint = Champagne.Soft, modifier = Modifier.size(26.dp))
            Text(stringResource(R.string.d159_other_doc), color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f).padding(horizontal = 14.dp)); Icon(Icons.Outlined.ChevronRight, null, tint = Champagne.Soft) } }
    Column(Modifier.fillMaxSize().background(Night159).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).testTag("where159")) {
        SignumTopBar(stringResource(R.string.d159_where), onBack = onClose)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val wide = Modifier.widthIn(max = 860.dp).fillMaxWidth()
            Text(pluralStringResource(R.plurals.p159_pages, pages, pages), color = Color(0xFFC9C5BC), fontSize = 16.sp, modifier = wide)
            if (fit.one && last != null) Row(wide.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(14.dp)) { new(Modifier.weight(1f).fillMaxHeight()); old(Modifier.weight(1f).fillMaxHeight()) } else { new(wide); old(wide) }
            other(wide)
        }
    }
}

/** 1.5.9: where in the document — the new pages are gold; a touch on a page puts them behind it */
@Composable
internal fun Place159(s: DocumentSession, fresh: Int, thumb: @Composable (Int) -> Bitmap?, onAdd: (Int) -> Unit, onClose: () -> Unit) {
    val n = s.geoms.size; var at by remember { mutableIntStateOf(n) }; val fit = fit157(); io.github.karlagathon.signumpdf.ui.components.LowBars158(); BackHandler { onClose() }
    var behind by remember { mutableStateOf(false) }
    val state = rememberLazyGridState(initialFirstVisibleItemIndex = (n - 3).coerceAtLeast(0))
    LaunchedEffect(at) { if (at == 0) state.animateScrollToItem(0) else if (at == n) state.animateScrollToItem((n + fresh - 1).coerceAtLeast(0)) }
    val bar = listOf(BarItem157("first", Icons.Outlined.FirstPage, stringResource(R.string.d159_at_start), at == 0) { at = 0; behind = false },
        BarItem157("after", Icons.Outlined.VerticalAlignCenter, if (behind && at in 1 until n) stringResource(R.string.d159_after_n, at) else stringResource(R.string.d159_after), behind) { behind = true; if (at == 0 || at == n) at = 1.coerceAtMost(n) },
        BarItem157("last", Icons.Outlined.LastPage, stringResource(R.string.d159_at_end), at == n && !behind) { at = n; behind = false })
    val cancel = BarItem157("cancel", Icons.Outlined.Close, stringResource(R.string.cancel), run = onClose)
    val grid: @Composable (Modifier) -> Unit = { m ->
        LazyVerticalGrid(GridCells.Fixed(if (fit.low) 5 else if (fit.tablet) (if (fit.lying) 7 else 5) else 3), m.testTag("place159_grid"), state = state, contentPadding = PaddingValues(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(n + fresh) { k ->
                val gold = k in at until at + fresh; val i = if (k < at) k else k - fresh
                if (gold) Leaf159(thumb(k - at), "\u200E+${k - at + 1}", true, Modifier.fillMaxWidth().testTag("place159_new_${k - at}"))
                else { var b by remember(i, s.renderer) { mutableStateOf<Bitmap?>(null) }; LaunchedEffect(i, s.renderer) { val g = s.geoms.getOrNull(i); if (g != null) b = s.renderer?.render(i, 240, (240 * g.height / g.width.coerceAtLeast(1f)).toInt().coerceIn(40, 900)) }
                    Leaf159(b, "${i + 1}", false, Modifier.fillMaxWidth().clickable(role = Role.Button) { at = i + 1; behind = true }.testTag("place159_$i")) }
            }
        }
    }
    val go: @Composable (Modifier) -> Unit = { m -> Gold159(stringResource(R.string.d159_add_n, fresh), "place159_add", m) { onAdd(at) } }
    Column(Modifier.fillMaxSize().background(Night159).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).testTag("place159")) {
        SignumTopBar(s.name.removeSuffix(".pdf"), onBack = onClose)
        grid(Modifier.fillMaxWidth().weight(1f))
        if (fit.low) Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Bar159(bar, cancel, "place159", Modifier.weight(1.7f)); go(Modifier.weight(1f)) }
        else Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { Bar159(bar, cancel, "place159", Modifier.fillMaxWidth()); go(Modifier.fillMaxWidth()) }
    }
}
