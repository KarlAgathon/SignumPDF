package io.github.karlagathon.signumpdf.diagnostics

import androidx.compose.ui.unit.sp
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
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ReportProblem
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
    val colors = LocalSignum.current
    var status by remember { mutableStateOf<Diagnostics.Status?>(null) }
    var coverage by remember { mutableStateOf(Diagnostics.Coverage.DAY) }
    var clear by remember { mutableStateOf(false) }
    val version = Diagnostics.revision
    LaunchedEffect(version, Diagnostics.enabled, coverage) { status = null; status = Diagnostics.status(coverage) }
    fun open(crashOnly: Boolean) { Report162.coverage = coverage; Report162.crashOnly = crashOnly; App.go(io.github.karlagathon.signumpdf.ui.Screen.Report) }

    // 1.6.2 (owner 24.12.2026, mockup "Dijagnostika"): the report first, then the numbers; details wait in rows with a gold picture
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val good = colors.accent; val warn = androidx.compose.ui.graphics.Color(0xFFF5B544)
        val bad = androidx.compose.ui.graphics.Color(0xFFFF6B6F)
        ReportButton162 { open(false) }
        Periods162(coverage) { coverage = it }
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
            for (pair in cards.chunked(if (fit157().lying) 3 else 2)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (m in pair) Column(Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).background(colors.surface)
                    .border(1.dp, colors.cardOutline, androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(m.icon, null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        Text(stringResource(m.label), color = colors.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 6.dp), maxLines = 2)
                    }
                    Text(m.value, color = if (m.strong) bad else colors.text, style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 2.dp))
                    m.verdict?.let { Text(stringResource(it), color = m.tone, style = androidx.compose.material3.MaterialTheme.typography.bodySmall) }
                    m.sub?.let { Text(it, color = m.tone, style = androidx.compose.material3.MaterialTheme.typography.bodySmall) }
                }
            }
        }
        Card162 {
            Row(Modifier.fillMaxWidth().clickable(role = androidx.compose.ui.semantics.Role.Switch) { App.activity?.let { Diagnostics.setEnabled(it, !Diagnostics.enabled) } }.testTag("diag_switch")
                .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.MonitorHeart, null, tint = colors.accent, modifier = Modifier.size(26.dp))
                Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
                    Text(stringResource(R.string.w162_diagnostics), color = colors.text, fontSize = 16.5.sp, lineHeight = 21.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Text(stringResource(if (Diagnostics.enabled) R.string.w162_on else R.string.w162_off) + (status?.let { " · " + FileIO.human(it.bytes) } ?: ""), color = colors.text2, fontSize = 13.5.sp, lineHeight = 18.sp)
                }
                io.github.karlagathon.signumpdf.ui.scan.Switch160(Diagnostics.enabled)
            }
        }
        Updates180 { open(false) }
        // 1.6.9: what the app uses, with pictures
        Resources169Cards()
        Card162("diag_parts") {
            val n = remember(version) { Diagnostics.scanCounts() }
            fun v(e: Diagnostics.ScanEvent) = n[e] ?: 0L
            Row162(androidx.compose.material.icons.Icons.Outlined.DocumentScanner, stringResource(R.string.w162_scanner), stringResource(R.string.w162_now), "diag_part_scanner", first = true) {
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
            // 1.5: what happened last, in order (fixed codes with their time)
            val timeline = remember(version) { Diagnostics.timeline(6).reversed() }
            if (timeline.isNotEmpty()) Row162(androidx.compose.material.icons.Icons.Outlined.Schedule, stringResource(R.string.diag_timeline), null, "diag_part_timeline") {
                timeline.forEach { line -> Text(line, color = colors.text2, fontSize = 12.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 3.dp)) }
            }
            // 1.4.5: models & decisions, device, operations, LAB benchmark, and how much is recorded
            Diag2Sections()
        }
        SButton(stringResource(R.string.diag_crash), { open(true) }, Modifier.fillMaxWidth(), enabled = status?.hasCrash == true,
            icon = androidx.compose.material.icons.Icons.Outlined.BugReport)
        if (status?.hasCrash != true) Hint(stringResource(R.string.diag_no_crash))
        SButton(stringResource(R.string.diag_clear), { clear = true }, Modifier.fillMaxWidth(), danger = true,
            icon = androidx.compose.material.icons.Icons.Outlined.Delete)
    }
    if (clear) SignumDialog(stringResource(R.string.diag_clear), { clear = false }, stringResource(R.string.delete), {
        Diag2.clear()
        App.activity?.let(Diagnostics::clear)
        clear = false
    }) { Hint(stringResource(R.string.diag_clear_confirm)) }
}
