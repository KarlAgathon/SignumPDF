package io.github.karlagathon.signumpdf.diagnostics

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.components.ScreenColumn
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.theme.champagne
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.home.GoldAction145
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale

/** 1.6.2: which report the screen shows */
internal object Report162 {
    var coverage = Diagnostics.Coverage.DAY
    var crashOnly = false

    private val EXTRA = Regex("[^0-9.\\-]")
    private fun num(report: String, key: String): Double? = ReportParse.value(report, key)?.replace(EXTRA, "")?.toDoubleOrNull()

    /** true = nothing went wrong, false = something did, null = the report does not say (never guessed). Pure (tested). */
    fun well(report: String): Boolean? {
        val all = listOf("observed_crashes", "observed_anrs", "handled_failures").map { num(report, it) }
        return if (all.any { (it ?: 0.0) > 0.0 }) false else if (all.any { it == null }) null else true
    }

    /** the share of the whole phone, like on the Diagnostics screen (the report itself counts one core as 100 %) */
    fun processor(report: String): Double? = num(report, "average_core_equivalent_percent")?.let { it / (num(report, "cpu_cores") ?: return null).coerceAtLeast(1.0) }
    fun memory(report: String): Double? = num(report, "pss_avg_mib")
    fun onTime(report: String): Double? = num(report, "missed_deadline_percent")?.let { 100.0 - it }

    /** how many jobs went well and how many did not */
    fun jobs(lines: List<String>): Pair<Int, Int>? {
        fun sum(key: String) = lines.mapNotNull { Regex("\\b$key=(\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() }.takeIf { it.isNotEmpty() }?.sum()
        return (sum("success") ?: return null) to (sum("failure") ?: 0)
    }
}

private val Round162 = RoundedCornerShape(20.dp)

/** 1.6.2: rows of one card, each with a gold picture; touching a row opens it */
@Composable
internal fun Card162(tag: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().clip(Round162).background(c.surface).border(1.dp, c.cardOutline, Round162).then(if (tag != null) Modifier.testTag(tag) else Modifier), content = content)
}

@Composable
internal fun Row162(icon: ImageVector, title: String, sub: String?, tag: String, first: Boolean = false, count: Int? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalSignum.current
    var open by remember(title) { mutableStateOf(false) }
    if (!first) HorizontalDivider(color = c.separator)
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open }.heightIn(min = 58.dp).testTag(tag).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(25.dp))
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
            Text(title, color = c.text, fontSize = 16.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
            if (sub != null) Text(sub, color = c.text2, fontSize = 13.5.sp, lineHeight = 18.sp)
        }
        if (count != null) Text("$count", color = c.text2, fontSize = 13.sp, modifier = Modifier.padding(end = 6.dp))
        Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = c.accent, modifier = Modifier.size(25.dp))
    }
    if (open) Column(Modifier.fillMaxWidth().background(c.background).padding(horizontal = 14.dp, vertical = 12.dp), content = content)
}

/** 1.6.2 (owner 24.12.2026: "ne mora dole do kraja scrollati"): the report on its own screen, with Send, Save and ZIP always at the top */
@Composable
internal fun ReportScreen162() {
    val ctx = LocalContext.current; val fit = fit157()
    var report by remember { mutableStateOf<String?>(null) }
    var formats by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { report = runCatching { Diagnostics.report(Report162.coverage, Report162.crashOnly) }.onFailure { App.fail(it) }.getOrNull() }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val text = report ?: return@rememberLauncherForActivityResult
        if (uri != null) App.launchBusy(App.str(R.string.saving)) {
            withContext(Dispatchers.IO) { (ctx.contentResolver.openOutputStream(uri, "wt") ?: throw IOException()).use { it.write(text.encodeToByteArray()) } }
            App.toast(App.str(R.string.saved))
        }
    }
    fun send(zip: Boolean) { val text = report ?: return
        App.launchBusy(App.str(R.string.loading)) {
            val file = if (zip) Diagnostics.stageZip(text) else Diagnostics.stageReport(text)
            App.activity?.startActivity(FileIO.shareIntent(ctx, listOf(file), if (zip) "application/zip" else "text/plain"))
        } }
    val actions: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).testTag("report162_actions"), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GoldAction145(Icons.Outlined.Share, stringResource(R.string.d160_send), true, Modifier.weight(1f).testTag("report162_send")) { send(false) }
            GoldAction145(Icons.Outlined.SaveAlt, stringResource(R.string.save), false, Modifier.weight(1f).testTag("report162_save")) {
                if (report != null) save.launch("SIGNUM-DIAGNOSTICS_${BuildConfig.VERSION_NAME}_${java.time.Instant.now().toString().replace(':', '-')}.txt") }
            GoldAction145(Icons.Outlined.FolderZip, stringResource(R.string.d145_zip_short), false, Modifier.weight(1f).testTag("report162_zip")) { send(true) }
        }
        val c = LocalSignum.current
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lock, null, tint = c.accent, modifier = Modifier.size(19.dp))
            Text(stringResource(R.string.w162_never), color = c.text2, fontSize = 13.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(start = 9.dp))
        }
    }
    ScreenColumn {
        SignumTopBar(stringResource(R.string.w162_report), onBack = { App.back() })
        val text = report
        val low = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
        if (fit.low || (fit.tablet && fit.lying)) Row(Modifier.weight(1f).then(low).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.weight(.9f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) { actions(); if (text != null) Health162(text) }
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) { if (text != null) Parts162(text) { formats = true } }
        } else {
            Column(Modifier.padding(horizontal = 16.dp)) { actions() }
            Column(Modifier.weight(1f).then(low).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 20.dp)) {
                if (text != null) { Health162(text); Parts162(text) { formats = true } } }
        }
    }
    if (formats) Diag2ExportSheet({ report }) { formats = false }
}

/** what the report says in one look */
@Composable
private fun Health162(report: String) {
    val c = LocalSignum.current; val well = remember(report) { Report162.well(report) }
    fun whole(v: Double?, unit: String) = v?.let { String.format(Locale.getDefault(), "%.0f", it) + unit } ?: "—"
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(Round162).background(c.surface).border(1.dp, c.cardOutline, Round162).testTag("report162_health").padding(horizontal = 12.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (well == true) Icons.Outlined.Verified else if (well == false) Icons.Outlined.ReportProblem else Icons.Outlined.Info, null, tint = c.accent, modifier = Modifier.padding(horizontal = 4.dp).size(28.dp))
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                val name = "SIGNUM ${ReportParse.value(report, "app_version") ?: "—"}"
                Text(if (well == true) stringResource(R.string.w162_good) else if (well == false) stringResource(R.string.w162_bad) else name, color = c.text, fontSize = 17.5.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                val span = stringResource(when (Report162.coverage) { Diagnostics.Coverage.CURRENT -> R.string.diag_current; Diagnostics.Coverage.DAY -> R.string.diag_day; Diagnostics.Coverage.WEEK -> R.string.diag_week })
                Text(if (well == null) span else "$name · $span", color = c.text2, fontSize = 13.5.sp, lineHeight = 18.sp)
            }
        }
        HorizontalDivider(Modifier.padding(top = 12.dp, bottom = 12.dp), color = c.separator)
        Row(Modifier.fillMaxWidth()) {
            listOf(Triple(ReportParse.value(report, "observed_crashes") ?: "—", R.string.d146_crashes, true), Triple(ReportParse.value(report, "observed_anrs") ?: "—", R.string.d146_freezes, true),
                Triple(whole(Report162.memory(report), " MB"), R.string.w162_memory, false), Triple(whole(Report162.processor(report), " %"), R.string.w162_processor, false)).forEach { (value, label, gold) ->
                Column(Modifier.weight(1f).padding(horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AdaptiveLabel(value, if (gold) c.accent else c.text, Modifier.fillMaxWidth(), maxSp = 21f, minSp = 12f, lines = 1)
                    AdaptiveLabel(stringResource(label), c.text2, Modifier.fillMaxWidth().padding(top = 3.dp), maxSp = 13f, minSp = 9f, lines = 1)
                }
            }
        }
    }
}

@Composable
private fun Parts162(report: String, onFormats: () -> Unit) {
    val c = LocalSignum.current
    val parts = remember(report) { ReportParse.sections(report).filter { it.lines.isNotEmpty() } }
    fun v(k: String) = ReportParse.value(report, k)
    Box(Modifier.padding(top = 12.dp)) { Card162("report162_parts") {
        parts.forEachIndexed { i, p ->
            val (icon, title) = when (p.name) {
                "" -> Icons.Outlined.Description to R.string.d146_general
                "DEVICE_AND_ENVIRONMENT" -> Icons.Outlined.Smartphone to R.string.w162_device
                "SUMMARY" -> Icons.Outlined.Summarize to R.string.w162_summary
                "MEMORY" -> Icons.Outlined.Memory to R.string.w162_memory
                "CPU" -> Icons.Outlined.DeveloperBoard to R.string.w162_processor
                "RENDERING" -> Icons.Outlined.Speed to R.string.w162_speed
                "BATTERY_DEVICE_CONTEXT" -> Icons.Outlined.BatteryFull to R.string.w162_battery
                "NAVIGATION" -> Icons.Outlined.Layers to R.string.w162_screens
                "SCANNER" -> Icons.Outlined.DocumentScanner to R.string.w162_scanner
                "OPERATIONS" -> Icons.Outlined.PictureAsPdf to R.string.w162_documents
                "ERRORS_AND_EXIT_REASONS" -> Icons.Outlined.ReportProblem to R.string.w162_exits
                "TIMELINE" -> Icons.Outlined.Schedule to R.string.diag_timeline
                "UPDATES" -> Icons.Outlined.SystemUpdate to R.string.u180_title
                "LIMITATIONS" -> Icons.Outlined.Info to R.string.w162_notes
                else -> Icons.Outlined.Description to null }
            fun whole(d: Double?, unit: String) = d?.let { String.format(Locale.getDefault(), "%.0f", it) + unit }
            val sub = when (p.name) {
                "DEVICE_AND_ENVIRONMENT" -> listOfNotNull(v("manufacturer")?.replaceFirstChar { it.uppercase() }, v("model")).joinToString(" ") + " · Android " + Build.VERSION.RELEASE
                "MEMORY" -> whole(Report162.memory(report), " MB")
                "CPU" -> whole(Report162.processor(report), " %")
                "RENDERING" -> whole(Report162.onTime(report), " %")
                "BATTERY_DEVICE_CONTEXT" -> v("start_percent")?.let { a -> v("end_percent")?.let { b -> "$a % → $b %" } }
                "OPERATIONS" -> Report162.jobs(p.lines)?.let { (good, bad) -> "✓ $good · ✗ $bad" }
                else -> null }
            Row162(icon, title?.let { stringResource(it) } ?: p.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }, sub, "report162_part_$i", first = i == 0, count = p.lines.size) {
                p.lines.forEach { Text(it, color = c.text, fontSize = 12.sp, lineHeight = 17.sp, fontFamily = FontFamily.Monospace) } }
        }
        HorizontalDivider(color = c.separator)
        // JSON, CSV and longer periods for whoever analyses the numbers
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onFormats).heightIn(min = 58.dp).testTag("report162_formats").padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.TableChart, null, tint = c.accent, modifier = Modifier.size(25.dp))
            Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
                Text(stringResource(R.string.w162_formats), color = c.text, fontSize = 16.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
                Text(FORMATS162, color = c.text2, fontSize = 13.5.sp, lineHeight = 18.sp)
            }
        }
    } }
}

private const val FORMATS162 = "JSON · CSV · TXT · ZIP"

/** the one main thing of the Diagnostics screen, right at its top */
@Composable
internal fun ReportButton162(onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(Round162).champagne().clickable(role = Role.Button, onClick = onClick).testTag("diag2_export").padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Icon(Icons.Outlined.Description, null, tint = Champagne.Ink, modifier = Modifier.size(25.dp))
        Text(stringResource(R.string.w162_report), color = Champagne.Ink, fontSize = 18.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
    }
}

/** three periods in one frame, the chosen one with a gold line */
@Composable
internal fun Periods162(chosen: Diagnostics.Coverage, onChoose: (Diagnostics.Coverage) -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().clip(Round162).background(c.surface).border(1.dp, c.cardOutline, Round162).padding(5.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        listOf(Diagnostics.Coverage.CURRENT to R.string.w162_now, Diagnostics.Coverage.DAY to R.string.w162_day, Diagnostics.Coverage.WEEK to R.string.w162_week).forEach { (cv, name) ->
            val on = cv == chosen; val shape = RoundedCornerShape(15.dp)
            Box(Modifier.weight(1f).heightIn(min = 46.dp).clip(shape).then(if (on) Modifier.background(Champagne.Chosen).border(1.5.dp, Champagne.Soft, shape) else Modifier)
                .clickable(role = Role.RadioButton) { onChoose(cv) }.testTag("diag_period_${cv.name.lowercase()}").padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                AdaptiveLabel(stringResource(name), if (on) Champagne.Soft else c.text2, Modifier.fillMaxWidth(), maxSp = 15.5f, minSp = 10f, lines = 1)
            }
        }
    }
}
