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
    if (SmartUpdate.phase == UpdatePhase.AVAILABLE || SmartUpdate.phase == UpdatePhase.READY) {
        SButton(stringResource(R.string.update_check_now), { job = scope.launch { SmartUpdate.check(ctx) } },
            Modifier.fillMaxWidth().testTag("update_check"))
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

private fun noteIcon(t: String): androidx.compose.ui.graphics.vector.ImageVector {
    val s = t.lowercase()
    return when {
        listOf("potpis", "signat", "unterschrift").any { it in s } -> androidx.compose.material.icons.Icons.Outlined.Draw
        listOf("kartic", "card", "karte", "pasoš", "passport", "pass", "ausweis", "lična", "osobn").any { it in s } -> androidx.compose.material.icons.Icons.Outlined.Badge
        listOf("ivic", "edge", "kant", "rub", "corner", "ugl", "eck", "model").any { it in s } -> androidx.compose.material.icons.Icons.Outlined.CropFree
        listOf("sken", "scan", "kamera", "camera").any { it in s } -> androidx.compose.material.icons.Icons.Outlined.DocumentScanner
        listOf("tekst", "text", "font", "riječ", "word", "wort").any { it in s } -> androidx.compose.material.icons.Icons.Outlined.TextFields
        listOf("sigurn", "safe", "sicher", "provjer", "check").any { it in s } -> androidx.compose.material.icons.Icons.Outlined.VerifiedUser
        else -> androidx.compose.material.icons.Icons.Outlined.AutoAwesome
    }
}

/** Shown once after the start-up check found an approved Stable update (1.2.8: the owner's design). */
@Composable
fun UpdateOfferDialog() {
    if (!SmartUpdate.offer) return
    val i = SmartUpdate.info ?: return
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val gold = c.accent
    val lang = notesLanguage(androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language)
    val items = noteItems(i.notesFor(lang))
    androidx.compose.ui.window.Dialog({ SmartUpdate.offer = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth(0.94f)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
            .background(androidx.compose.ui.graphics.Color.Black)
            .border(1.5.dp, gold, androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
            .padding(horizontal = 22.dp, vertical = 22.dp).testTag("update_offer"),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
            androidx.compose.foundation.layout.Box(Modifier.size(76.dp)
                .border(2.dp, gold, androidx.compose.foundation.shape.RoundedCornerShape(20.dp)),
                contentAlignment = androidx.compose.ui.Alignment.Center) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Download, null, tint = gold, modifier = Modifier.size(40.dp))
            }
            Text(stringResource(R.string.update_dialog_title), color = c.text, style = MaterialTheme.typography.headlineSmall,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
            Text("SIGNUM ${i.versionName}", color = gold, style = MaterialTheme.typography.headlineMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            Text(stringResource(R.string.update_current_version, BuildConfig.VERSION_NAME), color = c.text2)
            androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 12.dp), color = c.separator)
            if (items.isNotEmpty()) {
                Text(stringResource(R.string.update_notes), color = c.text, style = MaterialTheme.typography.titleLarge)
                androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().heightIn(max = 300.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(top = 8.dp)) {
                    items.forEach { n ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            androidx.compose.material3.Icon(noteIcon(n.title + " " + n.text), null, tint = gold, modifier = Modifier.size(30.dp))
                            androidx.compose.foundation.layout.Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Text(n.title, color = c.text, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                                if (n.text.isNotBlank()) Text(n.text, color = c.text2)
                            }
                        }
                    }
                }
                androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 12.dp), color = c.separator)
            }
            SButton(stringResource(R.string.update_download_install), {
                SmartUpdate.offer = false
                scope.launch { downloadAndInstall(ctx) }
                io.github.karlagathon.signumpdf.ui.App.go(io.github.karlagathon.signumpdf.ui.Screen.Settings)
            }, Modifier.fillMaxWidth().testTag("update_offer_install"), icon = androidx.compose.material.icons.Icons.Outlined.Download, primary = true)
            Spacer(Modifier.size(10.dp))
            SButton(stringResource(R.string.later), { SmartUpdate.offer = false }, Modifier.fillMaxWidth().testTag("update_offer_later"))
            Row(Modifier.padding(top = 14.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Info, null, tint = c.text2, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.update_data_kept), color = c.text2, modifier = Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
