package io.github.karlagathon.signumpdf.diagnostics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val MemoryLine = Color(0xFFD9B266)
private val CpuLine = Color(0xFF6EA8FF)
private val Good = Color(0xFF7FD18C)
private val Warm = Color(0xFFF5B544)

@Composable
private fun Part(title: String, side: String?, tag: String, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalSignum.current
    Card162(tag) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(title, color = c.text, fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (side != null) Text(side, color = c.text2, fontSize = 13.sp)
            }
            content()
        }
    }
}

@Composable
private fun None169() = Text(stringResource(R.string.r_none), color = LocalSignum.current.muted, fontSize = 14.sp)

@Composable
private fun Bar(label: String, share: Float, value: String, tone: Color) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, color = c.text, fontSize = 14.sp, modifier = Modifier.weight(1.1f))
        Box(Modifier.weight(1.4f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(c.surface2)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(share.coerceIn(0f, 1f)).background(tone))
        }
        Text(value, color = c.text, fontSize = 14.sp, maxLines = 1, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.weight(.9f))
    }
}

private fun size(kib: Long) = FileIO.human(kib * 1024)
private fun seconds(ms: Long) = String.format(Locale.getDefault(), "%.1f s", ms / 1000.0)

@Composable
private fun screenName(route: Diagnostics.Route): String = stringResource(when (route) {
    Diagnostics.Route.HOME -> R.string.nav_home
    Diagnostics.Route.TOOLS -> R.string.nav_tools
    Diagnostics.Route.SETTINGS -> R.string.settings
    Diagnostics.Route.SCAN -> R.string.t_scan
    Diagnostics.Route.WORKSPACE -> R.string.r_editor
    Diagnostics.Route.PAGES -> R.string.t_pages
    Diagnostics.Route.READ -> R.string.r_reading
    Diagnostics.Route.CONVERT -> R.string.t_convert
    Diagnostics.Route.FILE_TOOL, Diagnostics.Route.OTHER -> R.string.r_other
})

@Composable
internal fun Resources169Cards() {
    val c = LocalSignum.current
    val rev = Resources169.revision
    class View(val last: List<Resources169.Sample>, val versions: List<Pair<String, Map<Diagnostics.Route, Long>>>, val scans: List<Measure169.Scan>,
               val before: Long?, val after: Long?, val heat: Int?, val batteryMs: Long, val batteryDrop: Int)
    val v = remember(rev) { Resources169.read { d -> View(d.last.toList(), d.peaks.map { it.key to it.value.toMap() }, d.scans.toList(),
        d.beforeScanner, d.afterScanner, d.heat, d.batteryMs, d.batteryDrop) } }

    // ---- what uses it, over time
    Part(stringResource(R.string.r_use), stringResource(R.string.r_last), "res_chart") {
        if (v.last.size < 2) None169() else {
            val top = v.last.maxOf { it.kib }.coerceAtLeast(1)
            val busiest = v.last.mapNotNull { it.cpu }.maxOrNull()
            Canvas(Modifier.fillMaxWidth().height(130.dp)) {
                val step = size.width / (v.last.size - 1)
                // the time in the scanner is shaded
                v.last.forEachIndexed { i, s -> if (s.route == Diagnostics.Route.SCAN) drawRect(Color(0x22D9B266), Offset(i * step - step / 2, 0f), Size(step, size.height)) }
                fun line(of: (Resources169.Sample) -> Float?, tone: Color, width: Float) {
                    val path = Path(); var down = false
                    v.last.forEachIndexed { i, s ->
                        val y = of(s)?.let { size.height - it * (size.height - 4) - 2 }
                        if (y == null) down = false else { if (down) path.lineTo(i * step, y) else path.moveTo(i * step, y); down = true }
                    }
                    drawPath(path, tone, style = Stroke(width.dp.toPx()))
                }
                line({ it.kib.toFloat() / top }, MemoryLine, 2.5f)
                line({ s -> s.cpu?.let { it / 100f } }, CpuLine, 1.8f)
            }
            Text("● " + stringResource(R.string.r_mem, size(top)), color = MemoryLine, fontSize = 13.sp)
            if (busiest != null) Text("● " + stringResource(R.string.r_cpu, "$busiest %"), color = CpuLine, fontSize = 13.sp)
        }
    }

    // ---- by screen, and whether the scanner gives it back
    val mine = v.versions.lastOrNull { it.first == io.github.karlagathon.signumpdf.BuildConfig.VERSION_NAME }?.second.orEmpty()
    Part(stringResource(R.string.r_screens), stringResource(R.string.r_peak), "res_screens") {
        if (mine.isEmpty()) None169() else {
            val top = mine.values.max()
            mine.entries.sortedByDescending { it.value }.take(6).forEach { (route, kib) -> Bar(screenName(route), kib.toFloat() / top, size(kib), MemoryLine) }
        }
        val b = v.before; val a = v.after
        if (b != null && a != null) {
            val back = Measure169.cameBack(b, a)
            Text((if (back) "✓ " else "! ") + stringResource(if (back) R.string.r_after_ok else R.string.r_after_no), color = if (back) Good else Warm, fontSize = 14.sp)
            Text(stringResource(R.string.r_after, size(b), size(a)), color = c.text2, fontSize = 13.sp)
        }
    }

    // ---- one scan
    val avg = Measure169.average(v.scans)
    Part(stringResource(R.string.r_scan), if (avg == null) null else stringResource(R.string.r_avg, v.scans.size), "res_scan") {
        if (avg == null) None169() else {
            val steps = listOf(R.string.r_open to avg.opening, R.string.r_frame to avg.framing, R.string.r_proc to avg.processing, R.string.r_save to avg.saving)
            val longest = steps.maxOf { it.second }
            for (pair in steps.chunked(2)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (name, ms) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (ms == longest) Color(0x33D9B266) else c.surface2).padding(10.dp)) {
                        Text(stringResource(name), color = c.text2, fontSize = 13.sp)
                        Text(seconds(ms), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(stringResource(R.string.r_total, seconds(avg.total), avg.taps, avg.retakes), color = c.text2, fontSize = 13.sp)
        }
    }

    // ---- heat and battery
    Part(stringResource(R.string.r_heat), null, "res_heat") {
        val per = Measure169.perTenMinutes(v.batteryDrop, v.batteryMs)
        if (v.heat == null && per == null) None169() else {
            v.heat?.let { h -> Text(stringResource(R.string.r_h_max, stringResource(listOf(R.string.r_h0, R.string.r_h1, R.string.r_h2)[h.coerceIn(0, 2)])),
                color = if (h == 0) Good else Warm, fontSize = 15.sp) }
            if (per != null) Text(stringResource(R.string.r_batt, String.format(Locale.getDefault(), "%.0f %%", per)), color = c.text, fontSize = 15.sp)
        }
    }

    // ---- storage
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var cleaned by remember { mutableStateOf<Long?>(null) }
    var storage by remember { mutableStateOf<Resources169.Storage?>(null) }
    LaunchedEffect(cleaned) { storage = withContext(Dispatchers.IO) { Resources169.storage(ctx) } }
    Part(stringResource(R.string.r_storage), storage?.let { FileIO.human(it.total) }, "res_storage") {
        val s = storage
        if (s != null) {
            val parts = listOf(Triple(R.string.r_app, s.app, MemoryLine), Triple(R.string.r_docs, s.documents, Color(0xFF8A7442)),
                Triple(R.string.r_temp, s.temporary, CpuLine), Triple(R.string.r_rest, s.other, Color(0xFF55555C)))
            Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp))) {
                parts.forEach { (_, bytes, tone) -> if (bytes > 0) Box(Modifier.weight((bytes.toFloat() / s.total).coerceAtLeast(.01f)).fillMaxHeight().background(tone)) }
            }
            parts.forEach { (name, bytes, tone) ->
                Row(Modifier.fillMaxWidth()) {
                    Text("● ", color = tone, fontSize = 13.sp)
                    Text(stringResource(name), color = c.text2, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(FileIO.human(bytes), color = c.text2, fontSize = 13.sp)
                }
            }
            SButton(stringResource(R.string.r_clean), { scope.launch { cleaned = withContext(Dispatchers.IO) { Resources169.cleanTemporary(ctx) } } },
                Modifier.fillMaxWidth().testTag("res_clean"))
            cleaned?.let { Text(stringResource(R.string.r_cleaned, FileIO.human(it)), color = Good, fontSize = 13.sp) }
        }
    }

    // ---- versions
    Part(stringResource(R.string.r_versions), stringResource(R.string.r_peak), "res_versions") {
        val rows = v.versions.mapNotNull { (name, screens) -> screens.values.maxOrNull()?.let { name to it } }
        if (rows.isEmpty()) None169() else {
            val top = rows.maxOf { it.second }
            rows.forEach { (name, kib) -> Bar(name, kib.toFloat() / top, size(kib), MemoryLine) }
        }
    }
}
