package io.github.karlagathon.signumpdf.update

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.BuildConfig
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.Panel
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SectionTitle
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private fun mb(b: Long) = "%.1f".format(java.util.Locale.ROOT, b / 1048576.0)

/** Settings → Updates (1.2.3 item 03). */
@Composable
fun UpdateSection() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    SectionTitle(stringResource(R.string.updates_title))
    Panel(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.update_installed, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), color = c.text)
        val i = SmartUpdate.info
        if (i != null) Text(stringResource(R.string.update_available_version, i.versionName, i.versionCode), color = c.accent,
            modifier = Modifier.testTag("update_available"))
        Text(when (SmartUpdate.phase) {
            UpdatePhase.NOT_CONFIGURED -> stringResource(R.string.update_not_configured)
            UpdatePhase.CHECKING -> stringResource(R.string.update_checking)
            UpdatePhase.UP_TO_DATE -> stringResource(R.string.update_up_to_date)
            UpdatePhase.AVAILABLE -> stringResource(R.string.update_ready_to_download)
            UpdatePhase.DOWNLOADING -> stringResource(R.string.update_downloading, mb(SmartUpdate.bytes), mb(SmartUpdate.total))
            UpdatePhase.VERIFYING -> stringResource(R.string.update_verifying)
            UpdatePhase.READY -> stringResource(R.string.update_verified)
            UpdatePhase.INSTALLING -> stringResource(R.string.update_installing)
            UpdatePhase.FAILED -> stringResource(R.string.update_failed, SmartUpdate.error ?: "")
            UpdatePhase.IDLE -> if (SmartUpdate.configured) stringResource(R.string.update_idle) else stringResource(R.string.update_not_configured)
        }, color = c.text2, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("update_status"))
        if (SmartUpdate.phase == UpdatePhase.DOWNLOADING) {
            val f = if (SmartUpdate.total > 0) (SmartUpdate.bytes.toFloat() / SmartUpdate.total).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth(), color = c.accent, trackColor = c.separator)
            Text("${(f * 100).toInt()} %", color = c.text2, style = MaterialTheme.typography.bodySmall)
        }
        i?.notesFor(androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language)?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.size(6.dp)); Text(stringResource(R.string.update_notes), color = c.text, style = MaterialTheme.typography.labelLarge)
            Text(it, color = c.text2, style = MaterialTheme.typography.bodySmall)
        }
    }
    SwitchRow(stringResource(R.string.update_check_start), stringResource(R.string.update_check_start_sub), Prefs.updateCheck) { Prefs.putUpdateCheck(it) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        when (SmartUpdate.phase) {
            UpdatePhase.DOWNLOADING, UpdatePhase.VERIFYING -> SButton(stringResource(R.string.cancel), { job?.cancel() }, Modifier.weight(1f))
            UpdatePhase.AVAILABLE -> SButton(stringResource(R.string.update_now), { job = scope.launch { downloadAndInstall(ctx) } }, Modifier.weight(1f).testTag("update_now"))
            UpdatePhase.READY -> SButton(stringResource(R.string.update_install), { job = scope.launch { downloadAndInstall(ctx) } }, Modifier.weight(1f))
            UpdatePhase.FAILED -> SButton(stringResource(R.string.retry), { SmartUpdate.reset(); job = scope.launch { if (SmartUpdate.info != null) downloadAndInstall(ctx) else SmartUpdate.check(ctx) } }, Modifier.weight(1f))
            else -> SButton(stringResource(R.string.update_check_now), { job = scope.launch { SmartUpdate.check(ctx) } }, Modifier.weight(1f).testTag("update_check"),
                enabled = SmartUpdate.phase != UpdatePhase.CHECKING && SmartUpdate.phase != UpdatePhase.INSTALLING)
        }
    }
    Hint(stringResource(R.string.update_help))
}

private var verified: java.io.File? = null

/** download (if needed), verify, then Android's own install confirmation; asks for "unknown apps" permission first */
internal suspend fun downloadAndInstall(ctx: android.content.Context) {
    if (!SmartUpdate.canInstall(ctx)) {
        io.github.karlagathon.signumpdf.ui.App.toast(ctx.getString(R.string.update_allow_install))
        runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        return
    }
    val apk = verified?.takeIf { it.exists() && SmartUpdate.phase == UpdatePhase.READY } ?: SmartUpdate.download(ctx)
    verified = apk
    if (apk != null) runCatching { SmartUpdate.install(ctx, apk) }.onFailure { SmartUpdate.installResult(-1, it.message) }
}

/** Shown once after the start-up check found an approved Stable update: Update now / Later. */
@Composable
fun UpdateOfferDialog() {
    if (!SmartUpdate.offer) return
    val i = SmartUpdate.info ?: return
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    SignumDialog(stringResource(R.string.update_offer_title), { SmartUpdate.offer = false }, stringResource(R.string.update_now), {
        SmartUpdate.offer = false
        scope.launch { downloadAndInstall(ctx) }
        io.github.karlagathon.signumpdf.ui.App.go(io.github.karlagathon.signumpdf.ui.Screen.Settings)
    }, dismissLabel = stringResource(R.string.later)) {
        Text(stringResource(R.string.update_installed, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), color = c.text2)
        Text(stringResource(R.string.update_available_version, i.versionName, i.versionCode), color = c.text)
        i.notesFor(androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language).takeIf { it.isNotBlank() }?.let { Text(it, color = c.text2) }
        Hint(stringResource(R.string.update_offer_hint))
    }
}
