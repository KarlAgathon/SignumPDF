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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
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
    var notesOpen by remember { mutableStateOf(false) }
    SectionTitle(stringResource(R.string.updates_title))
    Panel(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.update_installed, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), color = c.text)
        val i = SmartUpdate.info
        if (i != null) {
            Text(stringResource(R.string.update_dialog_title), color = c.text, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.update_available_version, i.versionName, i.versionCode), color = c.accent,
                modifier = Modifier.testTag("update_available"))
        }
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
        if (SmartUpdate.stale) Hint(stringResource(R.string.update_cached))
        if (i != null) {
            val notes = i.notesFor(notesLanguage(androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language))
            Text(notes.ifBlank { stringResource(R.string.update_no_notes) },
                color = c.text2, style = MaterialTheme.typography.bodySmall,
                maxLines = if (notesOpen) Int.MAX_VALUE else 5,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (notes.isNotBlank()) SButton(stringResource(R.string.update_notes), { notesOpen = !notesOpen },
                Modifier.fillMaxWidth(), icon = androidx.compose.material.icons.Icons.Outlined.Info)
        }
    }
    SwitchRow(stringResource(R.string.update_check_start), stringResource(R.string.update_check_start_sub), Prefs.updateCheck) { Prefs.putUpdateCheck(it) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        when (SmartUpdate.phase) {
            UpdatePhase.DOWNLOADING, UpdatePhase.VERIFYING -> SButton(stringResource(R.string.cancel), { job?.cancel() }, Modifier.weight(1f))
            UpdatePhase.AVAILABLE -> SButton(stringResource(R.string.update_now), { job = scope.launch { downloadAndInstall(ctx) } }, Modifier.weight(1f).testTag("update_now"), primary = true)
            UpdatePhase.READY -> SButton(stringResource(R.string.update_install), { job = scope.launch { downloadAndInstall(ctx) } }, Modifier.weight(1f))
            UpdatePhase.FAILED -> SButton(stringResource(R.string.retry), { SmartUpdate.reset(); job = scope.launch { if (SmartUpdate.info != null) downloadAndInstall(ctx) else SmartUpdate.check(ctx) } }, Modifier.weight(1f))
            else -> SButton(stringResource(R.string.update_check_now), { job = scope.launch { SmartUpdate.check(ctx) } }, Modifier.weight(1f).testTag("update_check"),
                enabled = SmartUpdate.phase != UpdatePhase.CHECKING && SmartUpdate.phase != UpdatePhase.INSTALLING)
        }
    }
    if (SmartUpdate.phase == UpdatePhase.AVAILABLE || SmartUpdate.phase == UpdatePhase.READY) {
        SButton(stringResource(R.string.update_check_now), { job = scope.launch { SmartUpdate.check(ctx) } },
            Modifier.fillMaxWidth().testTag("update_check"))
    }
    Hint(stringResource(R.string.update_help))
}

/** download (if needed), verify, then Android's own install confirmation; asks for "unknown apps" permission first */
internal suspend fun downloadAndInstall(ctx: android.content.Context) {
    if (!SmartUpdate.canInstall(ctx)) {
        io.github.karlagathon.signumpdf.ui.App.toast(ctx.getString(R.string.update_allow_install))
        runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        return
    }
    val apk = SmartUpdate.download(ctx)
    if (apk != null) runCatching { SmartUpdate.install(ctx, apk) }.onFailure { SmartUpdate.installResult(-1, it.message) }
}

/**
 * 1.2.8 — one "what's new" item from the manifest notes: "• Title: description" (a line without ":" is all title).
 * Icons follow the topic of the line so the list reads at a glance.
 */
internal data class NoteItem(val title: String, val text: String)

internal fun noteItems(notes: String): List<NoteItem> = notes.lines().map { it.trim() }
    .filter { it.startsWith("•") || it.startsWith("-") }
    .map { it.trimStart('•', '-', ' ') }
    .map { line ->
        val cut = line.indexOf(':').takeIf { it in 3..70 }
        if (cut == null) NoteItem(line, "") else NoteItem(line.substring(0, cut).trim(), line.substring(cut + 1).trim())
    }

/** notes in the app language; Croatian / Serbian / Bosnian read the Bosnian text, unknown languages English */
internal fun notesLanguage(lang: String) = when (lang) { "hr", "sr", "bs" -> "bs"; else -> lang }

@Composable
internal fun UpdateBadge(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier.size(16.dp).background(androidx.compose.ui.graphics.Color(0xffb5212d),
            androidx.compose.foundation.shape.CircleShape),
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        Text("1", color = androidx.compose.ui.graphics.Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            modifier = Modifier.clearAndSetSemantics {}.testTag("update_badge"))
    }
}
