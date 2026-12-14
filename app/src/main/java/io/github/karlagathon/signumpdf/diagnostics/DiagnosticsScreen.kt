package io.github.karlagathon.signumpdf.diagnostics

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.BuildConfig
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.ui.App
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
        Panel(Modifier.fillMaxWidth()) {
            SwitchRow(stringResource(R.string.diag_recording), stringResource(R.string.diag_local_notice), Diagnostics.enabled) { enabled ->
                App.activity?.let { Diagnostics.setEnabled(it, enabled) }
            }
            Text(stringResource(if (Diagnostics.enabled) R.string.diag_on else R.string.diag_off), color = colors.text2)
            status?.let {
                val latest = it.latest?.let { time -> DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(time)) }
                    ?: stringResource(R.string.diag_no_samples)
                Text(stringResource(R.string.diag_status, it.sessions, FileIO.human(it.bytes), latest), color = colors.text2)
            }
        }
        val labels = mapOf(Diagnostics.Coverage.CURRENT to R.string.diag_current, Diagnostics.Coverage.DAY to R.string.diag_day,
            Diagnostics.Coverage.WEEK to R.string.diag_week)
        SSelect(stringResource(labels.getValue(coverage)), Diagnostics.Coverage.entries.map {
            SelectEntry(context.getString(labels.getValue(it)), coverage == it) { coverage = it }
        }, Modifier.fillMaxWidth())
        status?.let { metrics ->
            val missing = stringResource(R.string.diag_no_samples)
            fun percent(value: Double?) = value?.let { String.format(Locale.getDefault(), "%.1f%%", it) } ?: missing
            val cards = listOf(
                R.string.diag_active to (metrics.activeMs?.let { stringResource(R.string.diag_minutes, it / 60_000) } ?: missing),
                R.string.diag_ram to (metrics.ramMiB?.let { stringResource(R.string.diag_mib, it) } ?: missing),
                R.string.diag_cpu to percent(metrics.cpu),
                R.string.diag_rendering to percent(metrics.framesOnTime),
                R.string.diag_crashes to (metrics.crashes?.toString() ?: missing),
                R.string.diag_errors to (metrics.errors?.toString() ?: missing),
            )
            for (pair in cards.chunked(2)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((label, value) in pair) Panel(Modifier.weight(1f)) {
                    Text(stringResource(label), color = colors.text2)
                    Text(value, color = colors.text, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                }
            }
        }
        // beta.19 (owner 14.12.2026): which detector worked, which was unsure and which failed — this session
        run {
            val n = remember(version) { Diagnostics.scanCounts() }
            fun v(e: Diagnostics.ScanEvent) = n[e] ?: 0L
            val good = androidx.compose.ui.graphics.Color(0xFF2FA866); val warn = androidx.compose.ui.graphics.Color(0xFFE0A33B)
            val bad = androidx.compose.ui.graphics.Color(0xFFE5484D)
            Panel(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.diag_sc_title), color = colors.text, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.diag_sc_legend), color = colors.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                @Composable fun row(label: Int, ok: Long, unsure: Long, fail: Long) {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(stringResource(label), color = colors.text, modifier = Modifier.weight(1f))
                        Text("✓ $ok", color = good, modifier = Modifier.padding(start = 8.dp))
                        Text("? $unsure", color = warn, modifier = Modifier.padding(start = 8.dp))
                        Text("✗ $fail", color = bad, modifier = Modifier.padding(start = 8.dp))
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
        SButton(stringResource(R.string.diag_full), { create(false) }, Modifier.fillMaxWidth())
        SButton(stringResource(R.string.diag_crash), { create(true) }, Modifier.fillMaxWidth(), enabled = status?.hasCrash == true)
        if (status?.hasCrash != true) Hint(stringResource(R.string.diag_no_crash))
        SButton(stringResource(R.string.diag_clear), { clear = true }, Modifier.fillMaxWidth())
    }
    if (clear) SignumDialog(stringResource(R.string.diag_clear), { clear = false }, stringResource(R.string.delete), {
        preview = null
        App.activity?.let(Diagnostics::clear)
        clear = false
    }) { Hint(stringResource(R.string.diag_clear_confirm)) }

    preview?.let { report ->
        SignumDialog(stringResource(R.string.diag_preview), { preview = null }, dismissLabel = stringResource(R.string.close)) {
            Hint(stringResource(R.string.diag_export_notice))
            SButton(stringResource(R.string.save_as), {
                val stamp = Instant.now().toString().replace(':', '-')
                save.launch("SIGNUM-DIAGNOSTICS_${BuildConfig.VERSION_NAME}_$stamp.txt")
            }, Modifier.fillMaxWidth())
            SButton(stringResource(R.string.share), {
                App.launchBusy(App.str(R.string.loading)) {
                    val file = Diagnostics.stageReport(report)
                    App.activity?.startActivity(FileIO.shareIntent(context, listOf(file), "text/plain"))
                }
            }, Modifier.fillMaxWidth().padding(vertical = 8.dp))
            Text(report, color = colors.text, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
        }
    }
}
