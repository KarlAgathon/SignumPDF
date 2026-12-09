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
