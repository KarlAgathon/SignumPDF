package io.github.karlagathon.signumpdf.diagnostics

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Description
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.BuildConfig
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.ui.App
import androidx.compose.foundation.horizontalScroll
import io.github.karlagathon.signumpdf.ui.components.*
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Instant
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun DiagnosticsScreen() {
    val context = LocalContext.current
    val colors = LocalSignum.current
    var status by remember { mutableStateOf<Diagnostics.Status?>(null) }
    var coverage by remember { mutableStateOf(Diagnostics.Coverage.DAY) }
    var preview by remember { mutableStateOf<String?>(null) }
    var clear by remember { mutableStateOf(false) }
    var export2 by remember { mutableStateOf(false) }
    val version = Diagnostics.revision
    LaunchedEffect(version, Diagnostics.enabled, coverage) { status = null; status = Diagnostics.status(coverage) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val report = preview ?: return@rememberLauncherForActivityResult
        if (uri != null) App.launchBusy(App.str(R.string.saving)) {
            withContext(Dispatchers.IO) {
                val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException()
                stream.use { it.write(report.encodeToByteArray()) }
            }
            App.toast(App.str(R.string.saved))
        }
    }

    fun create(crashOnly: Boolean) {
        App.launchBusy(App.str(R.string.loading)) { preview = Diagnostics.report(coverage, crashOnly) }
    }

    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // beta.28 (owner 14.12.2026 "modernise", mockup "Dijagnostika"): one status card, period chips, metric cards
        // with a short coloured verdict
        val good = androidx.compose.ui.graphics.Color(0xFF4ADE80); val warn = androidx.compose.ui.graphics.Color(0xFFF5B544)
        val bad = androidx.compose.ui.graphics.Color(0xFFFF6B6F); val gold = androidx.compose.ui.graphics.Color(0xFFC7AA72)
        DCard {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                DIcon(androidx.compose.material.icons.Icons.Outlined.MonitorHeart)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(stringResource(R.string.diag_recording), color = colors.text, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                    status?.let {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            if (Diagnostics.enabled) androidx.compose.foundation.layout.Box(Modifier.padding(end = 6.dp).size(7.dp)
                                .background(good, androidx.compose.foundation.shape.CircleShape))
                            Text(stringResource(if (Diagnostics.enabled) R.string.diag_on else R.string.diag_off) + " · " +
                                stringResource(R.string.diag_sessions_short, it.sessions, FileIO.human(it.bytes)),
                                color = colors.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                androidx.compose.material3.Switch(Diagnostics.enabled, { enabled -> App.activity?.let { Diagnostics.setEnabled(it, enabled) } },
                    colors = androidx.compose.material3.SwitchDefaults.colors(checkedThumbColor = androidx.compose.ui.graphics.Color.White, checkedTrackColor = gold),
                    modifier = Modifier.testTag("diag_switch"))
            }
            Text(stringResource(R.string.diag_local_notice), color = colors.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp))
        }
        // 1.4.5 Advanced Diagnostics 2.0: recording level OFF / BASIC / ADVANCED / LAB
        Diag2LevelCard()
        val labels = mapOf(Diagnostics.Coverage.CURRENT to R.string.diag_current, Diagnostics.Coverage.DAY to R.string.diag_day,
            Diagnostics.Coverage.WEEK to R.string.diag_week)
        // 1.4.5: the chips scroll instead of being cut off ("Last 7")
        Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Diagnostics.Coverage.entries.forEach { cv ->
                val on = coverage == cv
                Text(stringResource(labels.getValue(cv)), color = if (on) androidx.compose.ui.graphics.Color(0xFF111111) else colors.text,
                    style = androidx.compose.material3.MaterialTheme.typography.labelLarge, maxLines = 1,
                    modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                        .background(if (on) androidx.compose.ui.graphics.Color.White else colors.surface)
                        .clickable { coverage = cv }.testTag("diag_period_${cv.name.lowercase()}").padding(horizontal = 16.dp, vertical = 10.dp))
            }
        }
        status?.let { metrics ->
            val missing = stringResource(R.string.diag_no_samples)
            fun percent(value: Double?) = value?.let { String.format(Locale.getDefault(), "%.0f %%", it) } ?: missing
            data class M(val icon: androidx.compose.ui.graphics.vector.ImageVector, val label: Int, val value: String,
                         val verdict: Int?, val tone: androidx.compose.ui.graphics.Color, val strong: Boolean = false, val sub: String? = null)
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            val ok = R.string.diag_v_ok; val high = R.string.diag_v_high; val low = R.string.diag_v_low
            val ram = metrics.ramMiB; val cpu = metrics.cpu; val frames = metrics.framesOnTime; val crashes = metrics.crashes ?: 0
            val cards = listOf(
                // 1.4.5: under a minute is shown in seconds (it used to say "0 min")
                M(androidx.compose.material.icons.Icons.Outlined.Schedule, R.string.diag_active,
                    metrics.activeMs?.let { if (it < 60_000) stringResource(R.string.d145_seconds, it / 1000) else stringResource(R.string.diag_minutes, it / 60_000) } ?: missing, null, colors.text2),
                M(androidx.compose.material.icons.Icons.Outlined.Memory, R.string.diag_ram, ram?.let { stringResource(R.string.diag_mib, it) } ?: missing,
                    ram?.let { if (it < 350L) ok else high }, if ((ram ?: 0L) < 350L) good else warn),
                // 1.4.5 item 27: the share of the whole phone (all cores = 100 %), with the same load in cores below —
                // the old figure was "one core = 100 %", so 117 % only meant a little more than one core
                M(androidx.compose.material.icons.Icons.Outlined.Speed, R.string.diag_cpu,
                    cpu?.let { String.format(Locale.getDefault(), "%.0f %%", it / cores) } ?: missing, null,
                    if ((cpu ?: 0.0) / cores < 25.0) good else warn,
                    sub = cpu?.let { stringResource(R.string.d145_cores, String.format(Locale.getDefault(), "%.1f", it / 100.0), cores) + " · " +
                        stringResource(if (it / cores < 25.0) ok else high) }),
                M(androidx.compose.material.icons.Icons.Outlined.Animation, R.string.diag_rendering, percent(frames),
                    frames?.let { if (it >= 90.0) ok else low }, if ((frames ?: 100.0) >= 90.0) good else warn),
                M(androidx.compose.material.icons.Icons.Outlined.BugReport, R.string.diag_crashes, metrics.crashes?.toString() ?: missing,
                    if (crashes > 0) R.string.diag_v_see_report else null, bad, strong = crashes > 0),
                M(androidx.compose.material.icons.Icons.Outlined.ReportProblem, R.string.diag_errors, metrics.errors?.toString() ?: missing, null, colors.text2),
            )
            for (pair in cards.chunked(2)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (m in pair) Column(Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).background(colors.surface)
                    .border(1.dp, colors.cardOutline, androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).padding(12.dp)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(m.icon, null, tint = colors.text2, modifier = Modifier.size(16.dp))
                        Text(stringResource(m.label), color = colors.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 6.dp), maxLines = 1)
                    }
                    Text(m.value, color = if (m.strong) bad else colors.text, style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 2.dp))
                    m.verdict?.let { Text(stringResource(it), color = m.tone, style = androidx.compose.material3.MaterialTheme.typography.bodySmall) }
                    m.sub?.let { Text(it, color = m.tone, style = androidx.compose.material3.MaterialTheme.typography.bodySmall) }
                }
            }
        }
        // beta.19 (owner 14.12.2026): which detector worked, which was unsure and which failed — this session
        run {
            val n = remember(version) { Diagnostics.scanCounts() }
            fun v(e: Diagnostics.ScanEvent) = n[e] ?: 0L
            DCard {
                Text(stringResource(R.string.diag_sc_title), color = colors.text, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.diag_sc_legend), color = colors.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                @Composable fun row(label: Int, ok: Long, unsure: Long, fail: Long) {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(stringResource(label), color = colors.text, modifier = Modifier.weight(1f))
                        @Composable fun pill(t: String, tone: androidx.compose.ui.graphics.Color) = Text(t, color = tone,
                            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(start = 6.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(9.dp))
                                .background(tone.copy(alpha = .14f)).padding(horizontal = 8.dp, vertical = 2.dp))
                        if (ok > 0) pill("✓ $ok", good)
                        if (unsure > 0) pill("? $unsure", warn)
                        if (fail > 0) pill("✗ $fail", bad)
                        if (ok == 0L && unsure == 0L && fail == 0L) Text("—", color = colors.muted)
                    }
                }
                if (n.isEmpty()) Text(stringResource(R.string.diag_sc_empty), color = colors.muted, modifier = Modifier.padding(top = 8.dp))
                else {
                    row(R.string.diag_sc_docaligner, v(Diagnostics.ScanEvent.DOCALIGNER_USED), v(Diagnostics.ScanEvent.DOCALIGNER_UNSURE), v(Diagnostics.ScanEvent.DOCALIGNER_MISSING))
                    row(R.string.diag_sc_fairscan, v(Diagnostics.ScanEvent.FAIRSCAN_MASK_USED), 0, v(Diagnostics.ScanEvent.FAIRSCAN_MISSING))
                    row(R.string.diag_sc_opencv, v(Diagnostics.ScanEvent.OPENCV_FOUND), v(Diagnostics.ScanEvent.OPENCV_AMBIGUOUS), v(Diagnostics.ScanEvent.OPENCV_NOTHING))
                    row(R.string.diag_sc_yolo, v(Diagnostics.ScanEvent.YOLO_USED), v(Diagnostics.ScanEvent.YOLO_TRIED) - v(Diagnostics.ScanEvent.YOLO_USED) - v(Diagnostics.ScanEvent.YOLO_NO_RESULT), v(Diagnostics.ScanEvent.YOLO_NO_RESULT))
                    row(R.string.diag_sc_crop, v(Diagnostics.ScanEvent.CROP_FROM_PHOTO) + v(Diagnostics.ScanEvent.CROP_FROM_LIVE_OUTLINE), v(Diagnostics.ScanEvent.CROP_UNCERTAIN), v(Diagnostics.ScanEvent.CROP_NONE))
                    Text(stringResource(R.string.diag_sc_detail, v(Diagnostics.ScanEvent.CROP_FROM_PHOTO), v(Diagnostics.ScanEvent.CROP_FROM_LIVE_OUTLINE), v(Diagnostics.ScanEvent.AUTOMATIC_ATTEMPT),
                        v(Diagnostics.ScanEvent.MANUAL_ATTEMPT), v(Diagnostics.ScanEvent.QUALITY_REJECTED), v(Diagnostics.ScanEvent.LOOK_COLOUR_KEPT), v(Diagnostics.ScanEvent.LOOK_BW)),
                        color = colors.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp))
                    // beta.28: which look Auto picked, live DocAligner and waiting while the phone moved
                    Text(stringResource(R.string.diag_sc_looks, v(Diagnostics.ScanEvent.AUTO_LOOK_CLEAN), v(Diagnostics.ScanEvent.AUTO_LOOK_SHADOW_FREE),
                        v(Diagnostics.ScanEvent.AUTO_LOOK_COLOUR), v(Diagnostics.ScanEvent.AUTO_LOOK_PHOTO), v(Diagnostics.ScanEvent.NO_EDGE_NATURAL_LOOK)),
                        color = colors.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                    Text(stringResource(R.string.diag_sc_live, v(Diagnostics.ScanEvent.DOCALIGNER_LIVE_USED), v(Diagnostics.ScanEvent.DOCALIGNER_LIVE_OVER_INNER),
                        v(Diagnostics.ScanEvent.CAMERA_MOVING_HOLD), v(Diagnostics.ScanEvent.BACKGROUND_PAGE)),
                        color = colors.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        // 1.5: what happened last, in order (fixed codes with their time)
        val timeline = remember(version) { Diagnostics.timeline(6).reversed() }
        if (timeline.isNotEmpty()) DCard {
            Text(stringResource(R.string.diag_timeline), color = colors.text, style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
            timeline.forEach { line ->
                Text(line, color = colors.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
        }
        // 1.4.5: the four detail groups (models & decisions, device, operations, LAB benchmark) and one export
        Diag2Sections()
        SButton(stringResource(R.string.d145_export), { export2 = true }, Modifier.fillMaxWidth().testTag("diag2_export"), primary = true,
            icon = androidx.compose.material.icons.Icons.Outlined.Summarize)
        SButton(stringResource(R.string.diag_full), { create(false) }, Modifier.fillMaxWidth(),
            icon = androidx.compose.material.icons.Icons.Outlined.Summarize)
        SButton(stringResource(R.string.diag_crash), { create(true) }, Modifier.fillMaxWidth(), enabled = status?.hasCrash == true,
            icon = androidx.compose.material.icons.Icons.Outlined.BugReport)
        if (status?.hasCrash != true) Hint(stringResource(R.string.diag_no_crash))
        SButton(stringResource(R.string.diag_clear), { clear = true }, Modifier.fillMaxWidth(), danger = true,
            icon = androidx.compose.material.icons.Icons.Outlined.Delete)
    }
    if (export2) Diag2ExportSheet({ runCatching { Diagnostics.report(coverage, false) }.getOrNull() }) { export2 = false }
    if (clear) SignumDialog(stringResource(R.string.diag_clear), { clear = false }, stringResource(R.string.delete), {
        preview = null
        Diag2.clear()
        App.activity?.let(Diagnostics::clear)
        clear = false
    }) { Hint(stringResource(R.string.diag_clear_confirm)) }

    preview?.let { report ->
        SignumDialog(stringResource(R.string.diag_preview), { preview = null }, dismissLabel = stringResource(R.string.close)) {
            // 1.4.0 (owner: "not modern"): header, three colour actions with icons, the report in a calm mono card
            // 1.4.5: the title is shown once (the dialog has it); only the notice stays
            Text(stringResource(R.string.diag_export_notice), color = colors.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            Spacer(Modifier.size(6.dp))
            // 1.4.6 item 8: summary + folded sections, then the export in gold / black / white
            ReportPreview146(report)
            Text(stringResource(R.string.d146_export_label).uppercase(), color = androidx.compose.ui.graphics.Color(0xFFD4AF37), fontSize = 12.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
            androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                io.github.karlagathon.signumpdf.ui.home.GoldAction145(androidx.compose.material.icons.Icons.Outlined.SaveAlt, stringResource(R.string.save_as), false, Modifier.weight(1f)) {
                    val stamp = Instant.now().toString().replace(':', '-')
                    save.launch("SIGNUM-DIAGNOSTICS_${BuildConfig.VERSION_NAME}_$stamp.txt")
                }
                io.github.karlagathon.signumpdf.ui.home.GoldAction145(androidx.compose.material.icons.Icons.Outlined.Share, stringResource(R.string.share), true, Modifier.weight(1f)) {
                    App.launchBusy(App.str(R.string.loading)) {
                        val file = Diagnostics.stageReport(report)
                        App.activity?.startActivity(FileIO.shareIntent(context, listOf(file), "text/plain"))
                    }
                }
                io.github.karlagathon.signumpdf.ui.home.GoldAction145(androidx.compose.material.icons.Icons.Outlined.FolderZip, stringResource(R.string.d145_zip_short), false, Modifier.weight(1f).testTag("diag_zip")) {
                    App.launchBusy(App.str(R.string.loading)) {
                        val file = Diagnostics.stageZip(report)
                        App.activity?.startActivity(FileIO.shareIntent(context, listOf(file), "application/zip"))
                    }
                }
            }
        }
    }
}


@Composable
private fun DCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).background(c.surface)
        .border(1.dp, c.cardOutline, androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
        .goldTopLine().padding(14.dp), content = content)
}

@Composable
private fun DIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    androidx.compose.foundation.layout.Box(Modifier.size(44.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(13.dp))
        .background(androidx.compose.ui.graphics.Color(0xFFC7AA72).copy(alpha = .16f)), contentAlignment = androidx.compose.ui.Alignment.Center) {
        androidx.compose.material3.Icon(icon, null, tint = androidx.compose.ui.graphics.Color(0xFFE2C98F), modifier = Modifier.size(24.dp))
    }
}
