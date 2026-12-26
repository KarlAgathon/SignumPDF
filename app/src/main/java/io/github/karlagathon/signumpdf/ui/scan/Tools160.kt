package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.material.icons.outlined.Outbox
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.CropOriginal
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Margin
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tonality
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.outlined.MoreHoriz
import io.github.karlagathon.signumpdf.ui.components.Grid165
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.scan.ScanWhy153
import io.github.karlagathon.signumpdf.sign.SignatureVault
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.Place157
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/**
 * 1.6.0 (owner 23.12.2026, mockups "SIGNUM_Korak" 4 … 6b): the tools of a scan stand free below the page, without a frame, all in
 * ONE row with every name in one line. A tool opens its choices in the same row. The place it takes is always the same, so the
 * page never becomes smaller or larger.
 */
internal class Row160(val key: String, val icon: ImageVector?, val label: String, val on: Boolean = false, val enabled: Boolean = true, val tag: String = "scan149_tool_$key",
                      val draw: (@Composable () -> Unit)? = null, val run: () -> Unit)

/** Pure (tested): the widths of the entries. All fit = the room is shared out; otherwise one entry is always seen by half, so everybody sees that there is more. */
internal object Fit160 {
    const val LEAST = 54f
    fun widths(words: List<Float>, room: Float): List<Float> {
        val need = words.map { maxOf(it, LEAST) }
        if (need.isEmpty()) return need
        val sum = need.sum()
        if (sum <= room) { val more = ((room - sum) / need.size).coerceAtMost(34f); return need.map { it + more } }
        var k = 0; var full = 0f
        while (k < need.size - 1 && full + need[k] + need[k + 1] / 2 <= room) { full += need[k]; k++ }
        if (k == 0) return need
        val f = room / (full + need[k] / 2)
        return need.map { it * f }
    }
    /** which tool a choice belongs to: Back leads there */
    fun parent(tool: String): String? = when (tool) { "adjust" -> "filter"; "margin" -> "format"; "remove" -> "pages"; else -> null }
}

private val Gold160: Color @Composable get() = LocalSignum.current.homeIcon
private val Text160: Color @Composable get() = LocalSignum.current.text
private val Soft160: Color @Composable get() = LocalSignum.current.let { if (it.dark) Color(0xFF3A3222) else it.homeIcon.copy(alpha = .16f) }

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Entry160(e: Row160, width: Dp) {
    Column(Modifier.width(width).clip(RoundedCornerShape(14.dp)).combinedClickable(enabled = e.enabled, role = Role.Button, onLongClick = { io.github.karlagathon.signumpdf.ui.App.toast(e.label) }, onClick = e.run)
        .semantics { contentDescription = e.label; selected = e.on }.testTag(e.tag).padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(50.dp, 42.dp).clip(RoundedCornerShape(13.dp)).background(if (e.on && e.draw == null) Soft160 else Color.Transparent), contentAlignment = Alignment.Center) {
            if (e.draw != null) e.draw.invoke()
            else if (e.icon != null) Icon(e.icon, null, tint = if (!e.enabled) LocalSignum.current.muted else if (e.key in io.github.karlagathon.signumpdf.ui.components.Menu165.RED) io.github.karlagathon.signumpdf.ui.components.Menu165.Red else Gold160, modifier = Modifier.size(28.dp))
        }
        AdaptiveLabel(e.label, if (!e.enabled) LocalSignum.current.muted else if (e.on) Gold160 else Text160, Modifier.fillMaxWidth().padding(horizontal = 1.dp).padding(top = 3.dp), maxSp = 14f, minSp = 10f, lines = 1)
    }
}

/** choices that are one sideways row on an upright preview */
private val SLIDING169 = setOf("filter", "format", "margin")

/** one line above, one row below; both keep their height whatever stands in them */
@Composable
internal fun ToolArea160(rowKey: String, items: List<Row160>, back: (() -> Unit)? = null, end: Row160? = null, quiet: Boolean = false, twoLines: Boolean = false, choices: Boolean = back != null, title: @Composable () -> Unit) {
    val scale = LocalDensity.current.fontScale
    val line = with(LocalDensity.current) { 22.sp.toDp() }
    val word = { l: String -> Place157.word(l) * scale.coerceIn(1f, 1.35f) }
    Column(Modifier.fillMaxWidth().testTag(if (back == null) "scan160_area" else "scan149_panel")) {
        // nothing to say: a phone lying down gives this line to the tools, everywhere else the place stays, so the page never moves
        if (!(quiet && io.github.karlagathon.signumpdf.ui.components.fit157().low)) Box(Modifier.fillMaxWidth().height(22.dp + if (twoLines && scale > 1.12f) line * 2 else line), contentAlignment = Alignment.Center) { title() }
        // 1.6.5: choices stand in two rows and scroll; a first row shows four tools and More
        val name = stringResource(R.string.back); val moreName = stringResource(R.string.more)
        var open by remember(rowKey) { mutableStateOf(false) }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            val whole = maxWidth.value
            val widest = maxOf(items.maxOfOrNull { word(it.label) } ?: 58f, 64f)
            val beside = (if (back != null) maxOf(word(name), 58f) else 0f) + (if (end != null) maxOf(word(end.label), 62f) else 0f)
            // 1.6.9: on the upright preview, looks and paper sizes slide sideways in one row. Several rows of them took the
            // page's room, and the page must keep its size while one is being chosen
            // 1.7.3 (owner 25.12.2026): lying down too: rows of choices above the bar pushed Back half out of the panel
            val slide = rowKey in SLIDING169
            val grid = !slide && choices && items.sumOf { maxOf(word(it.label), 54f).toDouble() } > whole - beside
            val split = if (choices) items to emptyList<Row160>() else io.github.karlagathon.signumpdf.ui.components.Menu165.split(items)
            val columns = (whole / widest).toInt().coerceIn(3, 8)
            Column {
                if (grid) Grid165(items.size, columns, 80, Modifier.testTag("scan149_tools")) { i, m -> Box(m, contentAlignment = Alignment.Center) { Entry160(items[i], (whole / columns).dp) } }
                else if (open && split.second.isNotEmpty()) Grid165(split.second.size, columns, 80, Modifier.testTag("scan165_more")) { i, m -> Box(m, contentAlignment = Alignment.Center) { Entry160(split.second[i], (whole / columns).dp) } }
                // 1.7.3 (owner's lying phone: Cancel, Done and Edges had their names cut off): no empty row under a grid with nothing beside it
                if (!grid || back != null || end != null) Row(Modifier.fillMaxWidth().heightIn(min = 56.dp + line), verticalAlignment = Alignment.CenterVertically) {
                    if (back != null) {
                        Entry160(Row160("back", Icons.AutoMirrored.Outlined.ArrowBack, name, tag = "scan149_panel_back", run = back), maxOf(word(name), 54f).dp)
                        Line160()
                    }
                    BoxWithConstraints(Modifier.weight(1f)) {
                        val front = if (grid) emptyList() else if (split.second.isEmpty()) split.first else split.first + Row160("more", Icons.Outlined.MoreHoriz, moreName, on = open, tag = "scan165_tool_more") { open = !open }
                        val widths = Fit160.widths(front.map { word(it.label) }, maxWidth.value)
                        val fits = widths.sum() <= maxWidth.value + .5f
                        key(rowKey) {
                            LazyRow(Modifier.fillMaxWidth().then(if (grid) Modifier else Modifier.testTag("scan149_tools")), state = rememberLazyListState(), userScrollEnabled = !fits, horizontalArrangement = if (fits) Arrangement.Center else Arrangement.Start) {
                                items(front.size, key = { front[it].key }) { i -> Entry160(front[i], widths[i].dp) }
                            }
                        }
                    }
                    if (end != null) { Line160(); Entry160(end, maxOf(word(end.label), 58f).dp) }
                }
            }
        }
    }
}

@Composable private fun Line160() = Box(Modifier.padding(horizontal = 2.dp).width(1.dp).height(46.dp).background(LocalSignum.current.separator))

/** what is being changed; with several pages also which ones */
@Composable
internal fun Which160(title: String, scope: Int?, count: Int, onScope: (Int) -> Unit, lead: (@Composable () -> Unit)? = null) {
    val chips = scope != null && count > 1
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (lead != null) lead() else Text(title, color = Text160, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(end = if (chips) 6.dp else 0.dp).testTag("scan160_title"))
        if (chips) listOf(Scope149.THIS to stringResource(R.string.d149_scope_this), Scope149.PICKED to stringResource(R.string.d149_scope_picked), Scope149.ALL to stringResource(R.string.d149_scope_all, count)).forEach { (k, label) ->
            val on = scope == k
            Box(Modifier.heightIn(min = 38.dp).clip(RoundedCornerShape(12.dp)).background(if (on) Soft160 else Color.Transparent).border(1.dp, if (on) Gold160 else LocalSignum.current.separator, RoundedCornerShape(12.dp))
                .clickable(role = Role.Tab) { onScope(k) }.padding(horizontal = 11.dp).testTag("scan149_scope_$k"), contentAlignment = Alignment.Center) {
                Text(label, color = if (on) Gold160 else Text160, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        }
    }
}

/** one sentence about the page: cut out, or what is wrong with it */
@Composable
internal fun Note160(why: ScanWhy153?, cut: Boolean) {
    if (why == null && !cut) return
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).testTag(if (why != null) "scan_soft_hint" else "scan_cut153"), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(if (why != null) Icons.Outlined.Info else Icons.Outlined.CheckCircle, null, tint = Gold160, modifier = Modifier.size(22.dp))
        AdaptiveLabel(stringResource(if (why != null) whyText153(why) else R.string.d153_cut_out), Text160, Modifier.weight(1f, fill = false).padding(start = 8.dp), maxSp = 16f, minSp = 11f, lines = 1)
    }
}

/** the tools that help with [why] light up in the row, so they are not there twice */
internal fun helps160(why: ScanWhy153?): Set<String> = when (why) {
    null -> emptySet()
    ScanWhy153.NO_EDGES, ScanWhy153.CHECK_EDGES -> setOf("crop", "retake")
    else -> setOf("retake")
}

/** everything the row needs to know; the scanner does the work */
internal class Do160(val idle: Boolean, val page: ScanPage, val count: Int, val acts: PageActs153, val targets: () -> Set<Int>, val scope: Int, val onScope: (Int) -> Unit,
                     val tool: String?, val open: (String?) -> Unit, val why: ScanWhy153?, val cut: Boolean, val ocr: Boolean, val run: Map<String, () -> Unit>,
                     val onWhole: () -> Unit, val onSign: (String?) -> Unit, val onNewSign: () -> Unit, val removeCount: Int, val onRemove: () -> Unit, val onOrder: () -> Unit)

/** name and picture of the eight tools, for the row and for the editor of its order */
@Composable
internal fun tools160(): Map<String, Pair<String, ImageVector>> = mapOf(
    "filter" to (stringResource(R.string.d149_tool_filter) to Icons.Outlined.Tune),
    "crop" to (stringResource(R.string.crop) to Icons.Outlined.Crop),
    "rotate" to (stringResource(R.string.scan_rotate) to Icons.AutoMirrored.Outlined.RotateRight),
    "retake" to (stringResource(R.string.scan_retake) to Icons.Outlined.PhotoCamera),
    "format" to (stringResource(R.string.d149_tool_format) to Icons.Outlined.Description),
    "pages" to (stringResource(R.string.d150_pages) to Icons.Outlined.AutoAwesomeMotion),
    "sign" to (stringResource(R.string.d149_tool_sign) to Icons.Outlined.Draw),
    "ocr" to (stringResource(R.string.d160_text) to Icons.Outlined.TextFields),
)

@Composable
internal fun ScanTools160(d: Do160) {
    val back = { d.open(d.tool?.let(Fit160::parent)) }
    val all = tools160()
    fun item(key: String, icon: ImageVector, label: String, enabled: Boolean = d.idle, on: Boolean = false, run: () -> Unit) = Row160(key, icon, label, on, enabled, run = run)
    when (d.tool) {
        "filter" -> ToolArea160("filter", filters160(d) + item("adjust", Icons.Outlined.WbSunny, stringResource(R.string.d149_tool_light)) { d.open("adjust") }, back) { Which160(stringResource(R.string.d149_tool_filter), d.scope, d.count, d.onScope) }
        "adjust" -> Light160(d, back)
        "crop" -> ToolArea160("crop", listOf(
            item("free", Icons.Outlined.Crop, stringResource(R.string.w160_free), run = d.run.getValue("free")),
            item("auto", Icons.Outlined.AutoFixHigh, stringResource(R.string.w160_edges)) { d.acts.autoEdges(d.targets()) },
            item("whole", Icons.Outlined.Fullscreen, stringResource(R.string.w160_whole), run = d.onWhole),
            item("cut", Icons.Outlined.ContentCut, stringResource(R.string.scan_cut), run = d.run.getValue("cut"))), back) { Which160(stringResource(R.string.crop), d.scope, d.count, d.onScope) }
        "rotate" -> ToolArea160("rotate", listOf(
            item("r90", Icons.AutoMirrored.Outlined.RotateRight, stringResource(R.string.w160_right)) { d.acts.rotate(d.targets(), 90) },
            item("l90", RotateLeftIcon149, stringResource(R.string.w160_left)) { d.acts.rotate(d.targets(), 270) },
            item("r180", Icons.Outlined.Sync, "180°") { d.acts.rotate(d.targets(), 180) }), back) { Which160(stringResource(R.string.scan_rotate), d.scope, d.count, d.onScope) }
        // 1.7.4: the two pictures to compare; Back keeps what is chosen
        "flat" -> ToolArea160("flat", listOf(
            item("flat_off", Icons.Outlined.CropOriginal, stringResource(R.string.d174_flat_off), on = !d.page.flat) { d.acts.flat(d.targets(), false) },
            item("flat_on", Icons.Outlined.Straighten, stringResource(R.string.d174_flat_on), on = d.page.flat) { d.acts.flat(d.targets(), true) }), back) { Which160(stringResource(R.string.d174_flat), d.scope, d.count, d.onScope) }
        "format", "margin" -> Format160(d.tool, d.open, back)
        "pages" -> ToolArea160("pages", listOf(
            item("gallery", Icons.Outlined.PhotoLibrary, stringResource(R.string.gallery), run = d.run.getValue("gallery")),
            item("duplicate", Icons.Outlined.ContentCopy, stringResource(R.string.duplicate), run = d.run.getValue("duplicate")),
            item("blank", Icons.Outlined.Block, stringResource(R.string.w160_blank), run = d.run.getValue("blank")),
            item("remove", Icons.Outlined.Delete, stringResource(R.string.remove), run = d.run.getValue("remove"))), back) { Which160(stringResource(R.string.d150_pages), null, d.count, d.onScope) }
        "remove" -> ToolArea160("remove", listOf(item("remove_now", Icons.Outlined.Delete, stringResource(R.string.d153_remove_n, d.removeCount), run = d.onRemove)), back) { Which160(stringResource(R.string.remove), d.scope, d.count, d.onScope) }
        "sign" -> Signs160(d, back)
        else -> {
            val help = helps160(d.why)
            @Suppress("UNUSED_VARIABLE") val changed = Prefs.barRevision145
            val row = Prefs.barLayout145("scan160", SCAN_TOOLS160).filter { it.second }.mapNotNull { (k, _) -> all[k]?.let { (l, ic) ->
                Row160(k, ic, l, on = k in help || (k == "ocr" && d.ocr), enabled = d.idle || k == "ocr", run = d.run.getValue(k)) } }
            // 1.7.4: its own button, waiting under More; never for an identity document
            val flat = if (d.page.kind.idDocument) emptyList()
                else listOf(Row160("flat", Icons.Outlined.Straighten, stringResource(R.string.d174_flat), on = d.page.flat, enabled = d.idle, run = d.run.getValue("flat")))
            // only with diagnostics switched on by hand (or in the beta), and never for an identity document
            val sample = if (io.github.karlagathon.signumpdf.diagnostics.Diagnostics.samples && Sample173.allowed(d.page))
                listOf(Row160("sample", Icons.Outlined.Outbox, stringResource(R.string.k173_sample), run = d.run.getValue("sample"))) else emptyList()
            ToolArea160("tools", row + flat + sample + Row160("edit", Icons.Outlined.Tonality, stringResource(R.string.d159_bar_tune), tag = "scan149_tool_edit", draw = { Icon(EditIcon149, null, tint = Gold160, modifier = Modifier.size(26.dp)) }, run = d.onOrder), quiet = d.why == null && !d.cut) { Note160(d.why, d.cut) }
        }
    }
}

/** this very page in every look, small; the chosen one has a gold edge */
@Composable
private fun filters160(d: Do160): List<Row160> = ScanFilter.documentOrder.filter { !it.paperOnly || !d.page.kind.idDocument }.map { f ->
    val page = d.page
    val on = page.filter == f || (f == ScanFilter.DOCUMENT_BW && page.filter == ScanFilter.DOCUMENT_BW_EXPLICIT)
    Row160("filter_" + f.name, null, stringResource(scanFilterLabels.getValue(f)), on, tag = "scan149_filter_${f.name.lowercase()}", draw = {
        var img by remember(page.file, page.crop.contentHashCode(), page.rotation, page.flat, f) { mutableStateOf<android.graphics.Bitmap?>(null) }
        LaunchedEffect(page.file, page.crop.contentHashCode(), page.rotation, page.flat, f) {
            if (f != ScanFilter.SIGNUM_D) img = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { smallPicture163(page.copy(filter = f, brightness = 0, contrast = 0, strength = 100, sign = null), 220) }
        }
        Box(Modifier.size(48.dp, 40.dp).clip(RoundedCornerShape(9.dp)).background(Color.White).border(if (on) 2.5.dp else 1.dp, if (on) Gold160 else Color(0x55FFFFFF), RoundedCornerShape(9.dp))) {
            img?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().padding(if (on) 2.5.dp else 0.dp), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter) }
            if (f == ScanFilter.SIGNUM_D) SignumDBadge(22.dp, Modifier.align(Alignment.Center))
            if (f == ScanFilter.SIGNUM_D2) Sd2Dot178(17.dp, Modifier.align(Alignment.TopEnd)) }
    }) { if (f == ScanFilter.SIGNUM_D && !on) { val set = d.targets(); SignumDAsk.ask(page.filter) { d.acts.filter(set, f) } } else { if (f == ScanFilter.SIGNUM_D2) Sd2Info178.chosen(on); d.acts.filter(d.targets(), f) } }
}

/** brightness, contrast and strength: chosen in the row, changed with − and + above it */
@Composable
private fun Light160(d: Do160, back: () -> Unit) {
    var what by remember { mutableStateOf("brightness") }
    val p = d.page
    val now = when (what) { "brightness" -> p.brightness; "contrast" -> p.contrast; else -> p.strength }
    fun change(by: Int) {
        val v = (now + by).coerceIn(if (what == "strength") 0 else -100, 100)
        d.acts.adjust(d.targets(), if (what == "brightness") v else p.brightness, if (what == "contrast") v else p.contrast, if (what == "strength") v else p.strength)
    }
    @Composable fun step(sign: String, by: Int, tag: String) = Box(Modifier.size(42.dp).clip(CircleShape).border(1.5.dp, Gold160, CircleShape).clickable(enabled = d.idle, role = Role.Button) { change(by) }
        .testTag("scan149_${what}_$tag"), contentAlignment = Alignment.Center) { Text(sign, color = Gold160, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
    val rows = listOf(Triple("brightness", Icons.Outlined.WbSunny, R.string.scan_brightness), Triple("contrast", Icons.Outlined.Contrast, R.string.scan_contrast), Triple("strength", Icons.Outlined.Tonality, R.string.p145_quality))
    ToolArea160("adjust", rows.map { (k, i, l) -> Row160("adjust_$k", i, stringResource(l), on = what == k) { what = k } }, back) {
        Which160("", d.scope, d.count, d.onScope) {
            step("−", -10, "minus")
            Text(if (what == "strength") "$now %" else if (now > 0) "+$now" else "$now", color = Gold160, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(66.dp).testTag("scan149_${what}_value"))
            step("+", 10, "plus")
        }
    }
}

/** a sheet of this shape, drawn like the other gold pictures */
@Composable
internal fun Sheet160(ratio: Float, inset: Float = 0f) {
    val h = 27.dp
    Box(Modifier.size(h * ratio.coerceAtMost(1.55f), if (ratio > 1.1f) h * .8f else h).border(2.dp, Gold160, RoundedCornerShape(3.dp)), contentAlignment = Alignment.Center) {
        if (inset > 0f) Box(Modifier.fillMaxSize().padding(2.dp + (inset * 14).dp).border(1.dp, Gold160.copy(alpha = .6f), RoundedCornerShape(1.dp)))
    }
}

/** the size of the paper; Margin is the last button and opens in the same row */
@Composable
private fun Format160(tool: String, open: (String?) -> Unit, back: () -> Unit) {
    val now = scanLayout()
    var paper by remember { mutableStateOf(now.paper) }
    var margin by remember { mutableStateOf(now.marginPt) }
    fun store(p: PdfTools.Paper, m: Float) {
        paper = p; margin = m
        val real = when (p) { PdfTools.Paper.ID_CARD -> PdfTools.RealSize.ID_CARD; PdfTools.Paper.PASSPORT -> PdfTools.RealSize.PASSPORT; else -> PdfTools.RealSize.FIT }
        Prefs.putScanLayout(p.name, now.orientation.name, m, real.name); PaperRev162.intValue++
    }
    if (tool == "margin") {
        val margins = listOf(Triple(0f, R.string.scan_margin_none, 0f), Triple(12f, R.string.scan_margin_small, .1f), Triple(24f, R.string.scan_margin_normal, .2f), Triple(48f, R.string.scan_margin_large, .32f))
        ToolArea160("margin", margins.map { (m, l, i) -> Row160("margin_${m.toInt()}", null, stringResource(l), on = margin == m, tag = "scan149_margin_${m.toInt()}", draw = { On160(margin == m) { Sheet160(.72f, i) } }) { store(paper, m) } }, back) {
            Which160(stringResource(R.string.scan_layout_margin), null, 1, {}) }
        return
    }
    val papers = listOf(Triple(PdfTools.Paper.FIT, stringResource(R.string.d160_auto), 0f), Triple(PdfTools.Paper.A4, "A4", .71f), Triple(PdfTools.Paper.A5, "A5", .62f), Triple(PdfTools.Paper.LETTER, "Letter", .78f),
        Triple(PdfTools.Paper.ID_CARD, stringResource(R.string.scan_kind_card), 1.5f), Triple(PdfTools.Paper.PASSPORT, stringResource(R.string.scan_kind_passport), 1.35f), Triple(PdfTools.Paper.A3, "A3", .82f), Triple(PdfTools.Paper.LEGAL, stringResource(R.string.scan_paper_legal), .58f))
    ToolArea160("format", papers.map { (p, l, r) -> Row160("paper_" + p.name, Icons.Outlined.AutoAwesome, l, on = paper == p, tag = "scan149_paper_${p.name}", draw = if (r == 0f) null else ({ On160(paper == p) { Sheet160(r) } })) { store(p, margin) } }, back,
        Row160("margin", Icons.Outlined.Margin, stringResource(R.string.scan_layout_margin), on = margin != 0f && margin != 24f) { open("margin") }) { Which160(stringResource(R.string.scan_layout_paper), null, 1, {}) }
}

@Composable private fun On160(on: Boolean, what: @Composable () -> Unit) = Box(Modifier.fillMaxSize().background(if (on) Soft160 else Color.Transparent), contentAlignment = Alignment.Center) { what() }

/** the saved signatures; a touch puts one on this page */
@Composable
private fun Signs160(d: Do160, back: () -> Unit) {
    val current = d.page.sign?.let(SignSpec149::parse)?.id
    val saved = SignatureVault.items
    val rows = saved.mapIndexed { i, s -> Row160("sig_" + s.id, null, s.name.ifBlank { "—" }, on = s.id == current, tag = "scan149_sig_$i", draw = {
        val b = remember(s.id) { SignatureVault.loadBitmap(s.id) }
        Box(Modifier.size(50.dp, 40.dp).clip(RoundedCornerShape(9.dp)).background(Color.White).border(if (s.id == current) 2.5.dp else 1.dp, if (s.id == current) Gold160 else Color(0x55FFFFFF), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
            b?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().padding(5.dp), contentScale = ContentScale.Fit) } }
    }) { d.onSign(s.id) } } +
        listOfNotNull(if (current == null) null else Row160("sig_remove", Icons.Outlined.Delete, stringResource(R.string.remove), tag = "scan149_sig_remove") { d.onSign(null) }) +
        Row160("sig_new", Icons.Outlined.Add, stringResource(R.string.w160_new), tag = "scan149_sig_new", run = d.onNewSign)
    ToolArea160("sign", rows, back) { Which160(stringResource(if (saved.isEmpty()) R.string.d149_no_signatures else if (current != null) R.string.w162_sign_hint else R.string.d149_tool_sign), null, d.count, d.onScope) }
}

/** the ID card: Filter, Crop, Rotate, Retake, size on the A4 sheet, Remove. On the sheet itself only what concerns both sides can be touched. */
@Composable
internal fun CardTools160(why: ScanWhy153?, idle: Boolean, side: Boolean, size: String, run: Map<String, () -> Unit>) {
    val help = helps160(why)
    ToolArea160("card", listOf(
        Row160("filters", Icons.Outlined.Tune, stringResource(R.string.d149_tool_filter), enabled = idle && side, tag = "scan_filters", run = run.getValue("filters")),
        Row160("crop", Icons.Outlined.Crop, stringResource(R.string.crop), on = "crop" in help, enabled = idle && (side || "crop" in help), tag = "scan_quick_crop", run = run.getValue("crop")),
        Row160("rotate", Icons.AutoMirrored.Outlined.RotateRight, stringResource(R.string.scan_rotate), enabled = idle && side, tag = "scan_quick_rotate", run = run.getValue("rotate")),
        Row160("retake", Icons.Outlined.PhotoCamera, stringResource(R.string.scan_retake), on = "retake" in help, enabled = idle, tag = "scan_quick_retake", run = run.getValue("retake")),
        Row160("size", Icons.Outlined.Description, size, enabled = idle, tag = "scan_id_size", run = run.getValue("size")),
        Row160("remove", Icons.Outlined.Delete, stringResource(R.string.remove), enabled = idle, tag = "scan_quick_remove", run = run.getValue("remove"))), quiet = why == null) { Note160(why, false) }
}

/** everything of Crop in one row; the slider of Straighten stands where the sentence was */
@Composable
internal fun CropRow160(ready: Boolean, free: Boolean, ratio: Boolean, straighten: Boolean, zoom: Boolean, tilt: Float, onTilt: (Float) -> Unit, onTiltDone: () -> Unit, onFree: () -> Unit, onRatio: () -> Unit,
                        onShape: (Float) -> Unit, onWhole: () -> Unit, onStraighten: () -> Unit, onZoom: () -> Unit) {
    fun shape(key: String, label: String, r: Float, drawn: Float) = Row160(key, null, label, enabled = ready, tag = "crop_$key", draw = { Sheet160(drawn) }) { onShape(r) }
    ToolArea160("crop_screen", listOf(
        Row160("free", Icons.Outlined.Crop, stringResource(R.string.w160_free), on = free, enabled = ready, tag = "crop_free", run = onFree),
        Row160("ratio", Icons.Outlined.AspectRatio, stringResource(R.string.crop_ratio), on = ratio, enabled = ready, tag = "crop_ratio", run = onRatio),
        shape("a4", "A4", 1.4142f, .71f), shape("card", stringResource(R.string.crop_card), 85.6f / 53.98f, 1.5f), shape("letter", "Letter", 11f / 8.5f, .78f), shape("square", "1:1", 1f, 1f),
        Row160("straighten", Icons.AutoMirrored.Outlined.RotateRight, stringResource(R.string.d153_straighten), on = straighten, enabled = ready, tag = "crop_straighten", run = onStraighten),
        Row160("whole", Icons.Outlined.Fullscreen, stringResource(R.string.w160_whole), enabled = ready, tag = "crop_whole", run = onWhole),
        Row160("zoom", Icons.Outlined.ZoomIn, stringResource(R.string.d153_zoom_in), on = zoom, enabled = ready, tag = "crop_zoom", run = onZoom)), twoLines = true, choices = true) {
        if (straighten) Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("%+.1f°".format(java.util.Locale.ROOT, tilt), color = Gold160, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.width(66.dp))
            androidx.compose.material3.Slider(tilt, onTilt, valueRange = -15f..15f, onValueChangeFinished = onTiltDone, colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Gold160, activeTrackColor = Gold160, inactiveTrackColor = LocalSignum.current.separator),
                modifier = Modifier.weight(1f).testTag("crop_tilt"))
        } else AdaptiveLabel(stringResource(if (zoom) R.string.d153_crop_zoom_hint else R.string.d153_crop_hint), Text160, Modifier.fillMaxWidth().padding(horizontal = 16.dp), maxSp = 16f, minSp = 11f)
    }
}
