package io.github.karlagathon.signumpdf.diagnostics

import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.choice152
import io.github.karlagathon.signumpdf.ui.theme.champagne
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.BuildConfig
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/** 1.5.2: champagne on dark, its deep variant on the light theme (readable text) */
private val Gd: Color @androidx.compose.runtime.Composable get() = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.homeIcon
/** 1.5.2: champagne on dark, its deep variant on the light theme (readable text) */
private val GdL: Color @androidx.compose.runtime.Composable get() = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.homeIcon

/** 1.4.5 Diagnostics 2.0 — exports (JSON primary, NDJSON events, TXT summary, CSV statistics, ZIP of all) */
object Diag2Export {
    enum class Period(val hours: Int) { LAST_SCAN(-2), SESSION(-1), DAY(24), WEEK(168), MONTH(720), ALL(0) }
    enum class Format(val ext: String, val mime: String) {
        TXT("txt", "text/plain"), JSON("json", "application/json"), CSV("csv", "text/csv"), ZIP("zip", "application/zip")
    }

    private fun since(p: Period): Long = when {
        p.hours > 0 -> System.currentTimeMillis() - p.hours * 3_600_000L
        else -> 0L
    }

    fun select(p: Period): List<JSONObject> {
        val all = Diag2.events(since(p))
        return when (p) {
            Period.SESSION -> all.filter { it.optString("session") == Diag2.sessionId }
            Period.LAST_SCAN -> {
                // from the last final-corner detection of this session back to the scan's start event
                val i = all.indexOfLast { it.optString("code") == "final_corner_detection" }
                if (i < 0) emptyList() else all.subList((all.subList(0, i + 1).indexOfLast { it.optString("code").startsWith("SCAN") }
                    .takeIf { it >= 0 } ?: 0), i + 1).toList()
            }
            else -> all
        }
    }

    fun json(p: Period, legacy: String?): JSONObject {
        val events = select(p)
        val opStats = events.filter { it.optString("kind") == "span" }.groupBy { it.optString("code") }
            .mapValues { (_, l) -> Stats.summary(l.map { it.optDouble("ms") })!!.json() }
        val execStats = events.filter { it.optString("kind") == "exec" }.groupBy { it.optString("code") }
            .mapValues { (_, l) -> Stats.summary(l.map { it.optDouble("ms") })!!.json().put("failures", l.count { !it.optBoolean("ok") }) }
        return JSONObject().apply {
            put("schema_version", Diag2.SCHEMA); put("app", "SIGNUM PDF"); put("app_version", BuildConfig.VERSION_NAME)
            put("build", BuildConfig.VERSION_CODE); put("build_type", BuildConfig.BUILD_TYPE)
            put("export_utc", java.time.Instant.now().toString()); put("level", Diag2.level.name); put("period", p.name)
            put("session", Diag2.sessionId); put("units", JSONObject().put("time", "ms").put("size", "bytes").put("memory", "MB"))
            put("device", Diag2.device())
            put("models", JSONArray(Models.all().map { it.json(withChecksum = true) }))
            put("operation_stats", JSONObject(opStats as Map<*, *>)); put("model_stats", JSONObject(execStats as Map<*, *>))
            put("decisions", JSONArray(events.filter { it.optString("kind") == "decision" }.takeLast(300)))
            put("event_count", events.size); put("dropped_events", Diag2.dropped.get())
            put("completeness", if (Diag2.dropped.get() == 0L) "complete" else "some events dropped (ring buffer full)")
            put("availability", JSONObject()
                .put("camera_metadata", "partial — requested settings only where the camera API exposes them")
                .put("google_scanner_internals", "NOT_AVAILABLE — external black box; only time and result are measured")
                .put("ground_truth_accuracy", "NOT_AVAILABLE — needs annotated benchmark images")
                .put("gpu_npu", "NOT_AVAILABLE — all models run on the CPU"))
            if (legacy != null) put("summary_report", Privacy.clean(legacy))
        }
    }

    fun csv(p: Period): String = buildString {
        appendLine("kind,id,n,min_ms,p50_ms,p90_ms,p95_ms,p99_ms,max_ms,mean_ms,sd_ms")
        val events = select(p)
        listOf("span", "exec").forEach { kind ->
            events.filter { it.optString("kind") == kind }.groupBy { it.optString("code") }.forEach { (id, l) ->
                Stats.summary(l.map { it.optDouble("ms") })?.let { s ->
                    appendLine(listOf(kind, id, s.n, s.min, s.p50, s.p90, s.p95, s.p99, s.max, s.mean, s.sd)
                        .joinToString(",") { v -> if (v is Double) "%.2f".format(Locale.ROOT, v) else v.toString() })
                }
            }
        }
    }

    fun txt(p: Period, legacy: String?): String = buildString {
        val j = json(p, null)
        appendLine("SIGNUM PDF — ADVANCED DIAGNOSTICS ${Diag2.SCHEMA}")
        appendLine("app ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · level ${Diag2.level} · period ${p.name}")
        appendLine("events ${j.optInt("event_count")} · dropped ${Diag2.dropped.get()} · nothing is sent automatically")
        appendLine(); appendLine("[MODELS]")
        Models.all().forEach { m ->
            val s = m.summary()
            appendLine("${m.id}: ${m.name} · ${m.kind} · ${m.runtime} · runs ${m.executions.get()} · failed ${m.failures.get()}" +
                (s?.let { " · p50 %.1f ms (n=%d)".format(Locale.ROOT, it.p50, it.n) } ?: ""))
        }
        appendLine(); appendLine("[OPERATIONS] (milliseconds, n = samples)")
        csv(p).lines().drop(1).filter { it.isNotBlank() }.forEach { appendLine(it) }
        if (legacy != null) { appendLine(); appendLine(Privacy.clean(legacy)) }
    }

    /** writes the chosen format into the cache (share / save from there) */
    suspend fun stage(p: Period, f: Format, legacy: String?): File = withContext(Dispatchers.IO) {
        val dir = File(App.appCtx.cacheDir, "diagnostic-reports").apply { mkdirs() }
        val stamp = java.time.Instant.now().toString().replace(':', '-').take(19)
        val out = File(dir, "SIGNUM-DIAG2_${BuildConfig.VERSION_NAME}_$stamp.${f.ext}")
        when (f) {
            Format.TXT -> out.writeText(txt(p, legacy))
            Format.JSON -> out.writeText(json(p, legacy).toString(2))
            Format.CSV -> out.writeText(csv(p))
            Format.ZIP -> java.util.zip.ZipOutputStream(out.outputStream()).use { z ->
                fun add(name: String, text: String) { z.putNextEntry(java.util.zip.ZipEntry(name)); z.write(text.toByteArray()); z.closeEntry() }
                add("report.txt", txt(p, legacy)); add("report.json", json(p, legacy).toString(2)); add("stats.csv", csv(p))
                add("events.ndjson", select(p).joinToString("\n") { Privacy.clean(it.toString()) })
            }
        }
        out
    }
}

/** level selector card (OFF / BASIC / ADVANCED / LAB) */
@Composable
internal fun Diag2LevelCard() {
    val c = LocalSignum.current
    var level by remember { mutableStateOf(Diag2.level) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.dp, Color(0xFF3C3624), RoundedCornerShape(22.dp))
        .padding(14.dp).testTag("diag2_level")) {
        Text(stringResource(R.string.d145_level), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.d145_level_sub), color = c.text2, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(Diag2.Level.OFF to R.string.d145_off, Diag2.Level.BASIC to R.string.d145_basic,
                Diag2.Level.ADVANCED to R.string.d145_advanced, Diag2.Level.LAB to R.string.d145_lab).forEach { (l, sub) ->
                val on = level == l
                Column(Modifier.weight(1f).heightIn(min = 64.dp).clip(RoundedCornerShape(16.dp)).choice152(on, RoundedCornerShape(16.dp), c.surface2, c.separator)
                    .clickable(role = Role.RadioButton) { level = l; Diag2.setLevel(l) }.padding(vertical = 8.dp).testTag("diag2_level_${l.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(l.name, color = if (on) Champagne.Soft else c.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(stringResource(sub), color = if (on) Color(0xFFBDB49E) else c.text2, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
}

/** the four detail groups of the master directive, folded */
@Composable
internal fun Diag2Sections() {
    val c = LocalSignum.current
    var open by remember { mutableIntStateOf(-1) }
    val groups: List<Triple<ImageVector, Int, Int>> = listOf(
        Triple(Icons.Outlined.Memory, R.string.d145_g_models, R.string.d145_g_models_sub),
        Triple(Icons.Outlined.CameraAlt, R.string.d145_g_camera, R.string.d145_g_camera_sub),
        Triple(Icons.Outlined.Memory, R.string.d145_g_pdf, R.string.d145_g_pdf_sub),
        Triple(Icons.Outlined.Science, R.string.d145_g_lab, R.string.d145_g_lab_sub),
    )
    groups.forEachIndexed { i, (icon, title, sub) ->
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface)) {
            Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open = if (open == i) -1 else i }.padding(12.dp)
                .testTag("diag2_group_$i"), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF3A3219)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = GdL)
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(stringResource(title), color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(sub), color = c.text2, fontSize = 12.sp, maxLines = 2)
                }
                Icon(if (open == i) Icons.Outlined.ExpandMore else Icons.Outlined.ChevronRight, null, tint = c.text2)
            }
            if (open == i) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                when (i) {
                    0 -> ModelsDetail()
                    1 -> DeviceDetail()
                    2 -> OpsDetail()
                    else -> LabDetail()
                }
            }
        }
    }
}

@Composable
private fun Mono(text: String) {
    val c = LocalSignum.current
    Text(text, color = c.text2, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(10.dp))
}

@Composable
private fun ModelsDetail() {
    val c = LocalSignum.current
    Models.all().forEach { m ->
        val s = m.summary()
        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(m.name, color = c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("${m.kind.name.lowercase().replace('_', ' ')} · ${m.runtime} · ${m.purpose}", color = c.text2, fontSize = 12.sp)
            Text(stringResource(R.string.d145_runs, m.executions.get(), m.failures.get()) +
                (s?.let { " · p50 %.1f ms · p95 %.1f ms (n=%d)".format(Locale.ROOT, it.p50, it.p95, it.n) } ?: ""), color = c.text2, fontSize = 12.sp)
        }
    }
    var decisions by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    LaunchedEffect(Unit) {
        decisions = withContext(Dispatchers.IO) { Diag2.events(System.currentTimeMillis() - 86_400_000L).filter { it.optString("kind") == "decision" }.takeLast(8) }
    }
    if (decisions.isNotEmpty()) {
        Text(stringResource(R.string.d145_decisions), color = Gd, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        Mono(decisions.reversed().joinToString("\n") { "${it.optString("code")} · ${it.optString("selected", "-")} · ${it.optString("reason")}" })
    }
}

@Composable
private fun DeviceDetail() {
    val d = remember { Diag2.device() }
    Mono(d.keys().asSequence().joinToString("\n") { k -> "$k = ${d.opt(k).let { v -> (v as? JSONObject)?.optString("value") ?: v }}" })
    Text(stringResource(R.string.d145_camera_note), color = LocalSignum.current.text2, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun OpsDetail() {
    var text by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { text = withContext(Dispatchers.IO) { Diag2Export.csv(Diag2Export.Period.DAY) } }
    Mono(text ?: "…")
}

/**
 * LAB: the benchmark runs the models SIGNUM has on the same picture (the one chosen), cold then warm, sequentially,
 * and shows the timings with the number of runs; the calibration snapshot can be exported. Nothing changes the scanner.
 */
@Composable
private fun LabDetail() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var result by remember { mutableStateOf<String?>(null) }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        App.launchBusy(App.str(R.string.loading)) {
            result = withContext(Dispatchers.Default) { Bench.run(ctx, uri, runs = 5) }
        }
    }
    if (Diag2.level != Diag2.Level.LAB) {
        Text(stringResource(R.string.d145_lab_needs), color = c.text2, fontSize = 13.sp)
        return
    }
    Text(stringResource(R.string.d145_bench_sub), color = c.text2, fontSize = 13.sp)
    Box(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).champagne()
        .clickable(role = Role.Button) { pick.launch("image/*") }.testTag("diag2_bench"), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.d145_bench_run), color = Color(0xFF141414), fontWeight = FontWeight.Bold)
    }
    result?.let { Mono(it) }
}

/** the benchmark: identical input for every model, preprocessing included, sequential, cold + warm runs */
object Bench {
    fun run(ctx: android.content.Context, uri: android.net.Uri, runs: Int): String = buildString {
        val bmp = ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it) } ?: return "NOT_AVAILABLE: image could not be read"
        val img = if (maxOf(bmp.width, bmp.height) > 1600) android.graphics.Bitmap.createScaledBitmap(bmp,
            bmp.width * 1600 / maxOf(bmp.width, bmp.height), bmp.height * 1600 / maxOf(bmp.width, bmp.height), true) else bmp
        appendLine("input ${img.width}×${img.height} · runs $runs (+1 cold) · sequential")
        fun bench(id: String, block: () -> Any?) {
            val times = ArrayList<Double>(); var ok = 0
            repeat(runs + 1) {
                val t = System.nanoTime()
                val r = runCatching { Diag2.exec(id) { block() } }.getOrNull()
                if (r != null) ok++
                times += (System.nanoTime() - t) / 1e6
            }
            val warm = Stats.summary(times.drop(1))
            appendLine("%-12s cold %.1f ms · warm p50 %.1f · p95 %.1f · ok %d/%d".format(Locale.ROOT, id, times[0], warm?.p50 ?: 0.0, warm?.p95 ?: 0.0, ok, runs + 1))
        }
        bench("docaligner") { io.github.karlagathon.signumpdf.scan.DocAlignerModel.detect(ctx, img) }
        bench("yolo_doc") { io.github.karlagathon.signumpdf.scan.YoloDocumentModel.region(ctx, img) }
        io.github.karlagathon.signumpdf.scan.FairScanModel(ctx).use { m ->
            val px = IntArray(img.width * img.height).also { img.getPixels(it, 0, img.width, 0, 0, img.width, img.height) }
            bench("fairscan") { m.mask(px, img.width, img.height) }
        }
        appendLine("models that are not present answer NOT_AVAILABLE (ok 0) — no value is invented")
        appendLine("accuracy needs annotated images: NOT_AVAILABLE")
    }
}

/** export sheet: period, format, preview, save / share */
@Composable
internal fun Diag2ExportSheet(legacy: suspend () -> String?, onClose: () -> Unit) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var period by remember { mutableStateOf(Diag2Export.Period.SESSION) }
    var format by remember { mutableStateOf(Diag2Export.Format.JSON) }
    var preview by remember { mutableStateOf("") }
    LaunchedEffect(period) {
        preview = withContext(Dispatchers.IO) { Diag2Export.json(period, null).toString(2).lines().take(14).joinToString("\n") + "\n…" }
    }
    SignumDialog(stringResource(R.string.d145_export), onClose, dismissLabel = stringResource(R.string.close)) {
        Text(stringResource(R.string.d145_export_sub), color = c.text2, fontSize = 13.sp)
        Text(stringResource(R.string.d145_period).uppercase(), color = Gd, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Diag2Export.Period.LAST_SCAN to R.string.d145_p_scan, Diag2Export.Period.SESSION to R.string.diag_current,
                Diag2Export.Period.DAY to R.string.diag_day, Diag2Export.Period.WEEK to R.string.diag_week,
                Diag2Export.Period.MONTH to R.string.d145_p_month, Diag2Export.Period.ALL to R.string.d145_p_all).forEach { (p, l) ->
                val on = p == period
                Text(stringResource(l), color = if (on) Champagne.Soft else c.text, fontSize = 14.sp, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).choice152(on, RoundedCornerShape(20.dp), c.surface2, c.separator)
                        .clickable { period = p }.padding(horizontal = 14.dp, vertical = 10.dp).testTag("diag2_p_${p.name.lowercase()}"))
            }
        }
        Text(stringResource(R.string.d145_format).uppercase(), color = Gd, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        listOf(Diag2Export.Format.TXT to R.string.d145_f_txt, Diag2Export.Format.JSON to R.string.d145_f_json,
            Diag2Export.Format.CSV to R.string.d145_f_csv, Diag2Export.Format.ZIP to R.string.d145_f_zip).chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (f, l) ->
                    val on = f == format
                    Column(Modifier.weight(1f).heightIn(min = 64.dp).clip(RoundedCornerShape(16.dp)).background(c.surface2)
                        .border(if (on) 2.dp else 0.dp, if (on) Gd else Color.Transparent, RoundedCornerShape(16.dp))
                        .clickable(role = Role.RadioButton) { format = f }.padding(10.dp).testTag("diag2_f_${f.name.lowercase()}")) {
                        Text(f.name, color = if (on) GdL else c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(l), color = c.text2, fontSize = 12.sp, maxLines = 2)
                    }
                }
            }
        }
        Mono(preview)
        Text(stringResource(R.string.d145_no_images), color = c.text2, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).heightIn(min = 54.dp).clip(RoundedCornerShape(26.dp)).champagne()
                .clickable(role = Role.Button) {
                    App.launchBusy(App.str(R.string.loading)) {
                        val f = Diag2Export.stage(period, format, legacy())
                        App.activity?.startActivity(FileIO.shareIntent(ctx, listOf(f), format.mime))
                    }
                }.testTag("diag2_share"), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.share), color = Color(0xFF141414), fontWeight = FontWeight.Bold)
            }
        }
    }
}
