package io.github.karlagathon.signumpdf.update

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.BuildConfig
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.components.CategoryRow
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.Panel
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private fun mb(bytes: Long, locale: java.util.Locale) = "%.1f".format(locale, bytes / 1048576.0)

@Composable
fun UpdateSection() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    var notesOpen by remember { mutableStateOf(false) }
    var securityOpen by remember { mutableStateOf(false) }
    val versionCode = remember(ctx) { UpdateRules.installedCode(ctx) }
    val version = remember(ctx) {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: BuildConfig.VERSION_NAME
    }
    val phase = SmartUpdate.phase
    val offer = SmartUpdate.info
    val active = phase in setOf(UpdatePhase.DOWNLOADING, UpdatePhase.VERIFYING, UpdatePhase.STAGING,
        UpdatePhase.INSTALLING, UpdatePhase.CONFIRMATION)
    val status = when (phase) {
        UpdatePhase.NOT_CONFIGURED -> stringResource(R.string.update_not_configured)
        UpdatePhase.CHECKING -> stringResource(R.string.update_checking)
        UpdatePhase.UP_TO_DATE -> stringResource(R.string.update_up_to_date)
        UpdatePhase.AVAILABLE -> stringResource(R.string.update_ready_to_download)
        UpdatePhase.DOWNLOADING -> if (SmartUpdate.total > 0) {
            stringResource(R.string.update_downloading, mb(SmartUpdate.bytes, locale), mb(SmartUpdate.total, locale))
        } else stringResource(R.string.update_download_bytes, mb(SmartUpdate.bytes, locale))
        UpdatePhase.VERIFYING -> stringResource(R.string.update_verifying)
        UpdatePhase.READY -> stringResource(R.string.update_verified)
        UpdatePhase.STAGING -> stringResource(R.string.update_verified)
        UpdatePhase.INSTALLING -> stringResource(R.string.update_wait_android)
        UpdatePhase.CONFIRMATION -> stringResource(R.string.update_installing)
        UpdatePhase.UNRESOLVED -> stringResource(R.string.update_unknown)
        UpdatePhase.COMPLETED -> stringResource(R.string.update_completed)
        UpdatePhase.FAILED -> stringResource(R.string.update_check_failed)
        UpdatePhase.IDLE -> stringResource(if (SmartUpdate.configured) R.string.update_idle else R.string.update_not_configured)
    }
    // 1.4.5 item 38 (owner): the SIGNUM logo in the middle, under it the installed and the coming version
    UpdateHero145(version, versionCode, offer)
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(when {
                phase == UpdatePhase.UP_TO_DATE || phase == UpdatePhase.COMPLETED -> Icons.Outlined.CheckCircle
                offer != null && !active -> Icons.Outlined.Download
                else -> Icons.Outlined.SystemUpdate
            }, null, tint = c.accent, modifier = Modifier.size(36.dp))
            if (offer != null && !active) {
                Text(stringResource(R.string.update_dialog_title), color = c.text,
                    style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text(stringResource(R.string.update_available_version, offer.versionName, offer.versionCode), color = c.accent,
                    textAlign = TextAlign.Center, modifier = Modifier.testTag("update_available"))
            }
            Text(status, color = c.text, style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center, modifier = Modifier.testTag("update_status"))
            // 1.8.0: the real reason, in words
            SmartUpdate.why?.takeIf { !active }?.let { Text(stringResource(it.text), color = c.accent, textAlign = TextAlign.Center, modifier = Modifier.testTag("update_why180")) }
            Text(stringResource(R.string.update_installed, version, versionCode), color = c.text2, textAlign = TextAlign.Center)
            if (SmartUpdate.lastSuccess > 0L) {
                val time = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, locale)
                    .format(java.util.Date(SmartUpdate.lastSuccess))
                Text(stringResource(R.string.update_last_checked, time), color = c.text2, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }
        // beta.18 (1.4.9): steps check → download → security → install, and %, speed and time left while downloading
        if (active || phase == UpdatePhase.READY || phase == UpdatePhase.COMPLETED) {
            val step = when (phase) {
                UpdatePhase.DOWNLOADING -> 1; UpdatePhase.VERIFYING, UpdatePhase.STAGING, UpdatePhase.READY -> 2
                UpdatePhase.INSTALLING, UpdatePhase.CONFIRMATION -> 3; UpdatePhase.COMPLETED -> 4; else -> 0
            }
            androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(R.string.upd_step_check, R.string.upd_step_download, R.string.upd_step_security, R.string.upd_step_install)
                    .forEachIndexed { i, label ->
                        val done = i < step; val now = i == step
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(4.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp)).background(if (done) androidx.compose.ui.graphics.Color(0xFF2FA866) else if (now) c.accent else c.separator))
                            Text(stringResource(label), color = if (now) c.accent else if (done) c.text else c.muted,
                                style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
            }
        }
        if (phase == UpdatePhase.DOWNLOADING && SmartUpdate.total > 0) {
            val progress = (SmartUpdate.bytes.toFloat() / SmartUpdate.total).coerceIn(0f, 1f)
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = c.accent, trackColor = c.separator)
            val start = remember { System.currentTimeMillis() to SmartUpdate.bytes }
            val secs = ((System.currentTimeMillis() - start.first) / 1000.0).coerceAtLeast(.5)
            val speed = ((SmartUpdate.bytes - start.second) / secs).coerceAtLeast(0.0)
            val left = if (speed > 1) ((SmartUpdate.total - SmartUpdate.bytes) / speed).toLong() else -1L
            Text(stringResource(R.string.upd_speed, (progress * 100).toInt(), mb(speed.toLong(), locale) + " MB",
                    if (left < 0) "…" else if (left < 60) "${left} s" else "${left / 60} min ${left % 60} s"),
                color = c.text2, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp).testTag("update_speed"))
        } else if (active && phase !in setOf(UpdatePhase.INSTALLING, UpdatePhase.CONFIRMATION)) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = c.accent, trackColor = c.separator)
        }
        if (SmartUpdate.stale) Hint(stringResource(R.string.update_cached))
    }
    androidx.compose.foundation.layout.Spacer(Modifier.height(14.dp))
    // 1.4.5 item 30: the download belongs to the app, not to this screen — it continues when you leave
    fun beginDownload() {
        if (phase == UpdatePhase.READY) { if (job?.isActive != true) job = scope.launch { downloadAndInstall(ctx) } }
        else {
            if (android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(ctx,
                    android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                (ctx as? android.app.Activity)?.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 4501)
            BackgroundUpdate.start(ctx)
        }
    }
    if (phase == UpdatePhase.DOWNLOADING) Hint(stringResource(R.string.u145_continues))
    when (phase) {
        UpdatePhase.DOWNLOADING, UpdatePhase.VERIFYING, UpdatePhase.STAGING ->
            SButton(stringResource(R.string.u145_pause), { BackgroundUpdate.pause(ctx); job?.cancel() }, Modifier.fillMaxWidth().testTag("update_pause"))
        UpdatePhase.AVAILABLE, UpdatePhase.READY -> if (!SmartUpdate.stale) {
            SButton(stringResource(if (phase == UpdatePhase.READY) R.string.update_install else R.string.update_now),
                { beginDownload() }, Modifier.fillMaxWidth().testTag("update_now"), primary = true)
        }
        else -> Unit
    }
    if (phase == UpdatePhase.CONFIRMATION) {
        // left without an answer: only after half a minute and only by the user's own tap (see SmartUpdate.askAgain)
        var may by remember { mutableStateOf(false) }
        androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { may = SmartUpdate.mayShowAgain(ctx); kotlinx.coroutines.delay(3000) } }
        if (may) SButton(stringResource(R.string.u180_show_again), { SmartUpdate.showAgain(ctx); may = false }, Modifier.fillMaxWidth().testTag("update_show_again180"))
    }
    if (!active && phase != UpdatePhase.CHECKING && phase != UpdatePhase.NOT_CONFIGURED) {
        SButton(stringResource(if (phase == UpdatePhase.FAILED || phase == UpdatePhase.UNRESOLVED) R.string.retry else R.string.update_check_now),
            { if (job?.isActive != true) job = scope.launch { SmartUpdate.check(ctx) } },
            Modifier.fillMaxWidth().testTag("update_check"), primary = offer == null || SmartUpdate.stale)
    }
    // 1.4.6 item 11 (owner 21.12.2026: "everything squeezed together"): spaced cards, the switch in its own card,
    // "What's new" opens over the whole screen (scrollable, Back, Export)
    androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
    Panel(Modifier.fillMaxWidth()) {
        SwitchRow(stringResource(R.string.update_check_start), stringResource(R.string.update_check_start_sub), Prefs.updateCheck) { Prefs.putUpdateCheck(it) }
    }
    val lang = notesLanguage(locale.language)
    val notesInfo = offer ?: SmartUpdate.installedNotes
    val notes = notesInfo?.notesFor(lang).orEmpty()
    Text(stringResource(R.string.w146_more).uppercase(), color = c.homeIcon, fontSize = 12.sp,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
    @Composable fun moreRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, tag: String, onClick: () -> Unit) {
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .background(c.surface).clickable(onClick = onClick).padding(14.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.layout.Box(Modifier.size(44.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                .background(c.homeIcon.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = c.homeIcon)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(title, color = c.text, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                Text(sub, color = c.text2, fontSize = 13.sp)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = c.text2)
        }
    }
    if (!active && notes.isNotBlank() && notesInfo != null)
        moreRow(Icons.Outlined.NewReleases, stringResource(R.string.update_notes), stringResource(R.string.w146_notes_sub, notesInfo.versionName), "update_notes146") { notesOpen = true }
    moreRow(Icons.Outlined.VerifiedUser, stringResource(R.string.update_security), stringResource(R.string.w146_security_sub), "update_security146") { securityOpen = !securityOpen }
    if (securityOpen) Text(stringResource(R.string.update_help), color = c.text2, fontSize = 13.sp,
        modifier = Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).background(c.surface).padding(14.dp))
    if (notesOpen && notesInfo != null) WhatsNewScreen146(notesInfo, lang) { notesOpen = false }
}

/** download (if needed), verify, then Android's own install confirmation; asks for "unknown apps" permission first */
internal suspend fun downloadAndInstall(ctx: android.content.Context) {
    if (!SmartUpdate.canInstall(ctx)) {
        SmartUpdate.notAllowed(ctx)
        io.github.karlagathon.signumpdf.ui.App.toast(ctx.getString(R.string.update_allow_install))
        runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        return
    }
    val apk = SmartUpdate.download(ctx)
    if (apk != null) SmartUpdate.install(ctx.applicationContext, apk)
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
        modifier.testTag("update_badge").size(16.dp).background(androidx.compose.ui.graphics.Color(0xffb5212d),
            androidx.compose.foundation.shape.CircleShape),
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        Text("1", color = androidx.compose.ui.graphics.Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            modifier = Modifier.clearAndSetSemantics {})
    }
}


/**
 * 1.4.9 "what's new": one line per change with a coloured tag. The manifest marks a line with [NEW], [FIXED] or
 * [FASTER] (always these English keys); the app shows the tag in its own language. Lines without a tag are plain.
 */
internal enum class NoteTag(val key: String, val label: Int, val color: Long) {
    NEW("[NEW]", R.string.tag_new, 0xFF15803D), FIXED("[FIXED]", R.string.tag_fixed, 0xFF1E40AF), FASTER("[FASTER]", R.string.tag_faster, 0xFFC7AA72)
}

internal fun noteLines(notes: String): List<Pair<NoteTag?, String>> = notes.lines().map { it.trim().trimStart('•', '-', ' ') }
    .filter { it.isNotBlank() }
    .map { line -> NoteTag.entries.firstOrNull { line.startsWith(it.key, ignoreCase = true) }?.let { t -> t to line.substring(t.key.length).trim() } ?: (null to line) }

@Composable
internal fun WhatsNew(notes: String) {
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().heightIn(max = 420.dp)
        .verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(vertical = 4.dp).testTag("whats_new")) {
        noteLines(notes).forEach { (tag, text) ->
            androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(vertical = 5.dp),
                verticalAlignment = androidx.compose.ui.Alignment.Top) {
                if (tag != null) Text(stringResource(tag.label), color = androidx.compose.ui.graphics.Color.White,
                    style = MaterialTheme.typography.labelSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    modifier = Modifier.padding(end = 8.dp, top = 1.dp)
                        .background(androidx.compose.ui.graphics.Color(tag.color), androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp))
                Text(text, color = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.text, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f))
            }
        }
    }
}


@Composable
private fun UpdateHero145(version: String, code: Long, offer: UpdateInfo?) {
    val c = LocalSignum.current
    val gold = c.homeIcon
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp).testTag("update_hero145"), horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Signum", color = c.text, fontSize = 40.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            Text("PDF", color = androidx.compose.ui.graphics.Color.White, fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
                modifier = Modifier.padding(start = 10.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    .background(androidx.compose.ui.graphics.Color(0xFFD62828)).padding(horizontal = 8.dp, vertical = 3.dp))
        }
        Text("── ver. $version ──", color = gold, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        // 1.4.6 item 11: the installed / coming cards only when a new version is offered ("Installed" was shown twice)
        if (offer != null) androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            @Composable fun card(label: Int, value: String, coming: Boolean, m: Modifier) {
                Column(m.clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                    .background(if (coming) androidx.compose.ui.graphics.Color(0xFF3A3219) else c.surface)
                    .then(if (coming) Modifier.border(1.dp, gold, androidx.compose.foundation.shape.RoundedCornerShape(18.dp)) else Modifier)
                    .padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(label).uppercase(), color = if (coming) androidx.compose.ui.graphics.Color(0xFFE2C98F) else c.text2, fontSize = 11.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text(value, color = c.text, fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                }
            }
            card(R.string.u145_current, "$version ($code)", false, Modifier.weight(1f))
            if (offer != null) {
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = gold)
                card(R.string.u145_coming, "${offer.versionName} (${offer.versionCode})", true, Modifier.weight(1f))
            }
        }
    }
}
