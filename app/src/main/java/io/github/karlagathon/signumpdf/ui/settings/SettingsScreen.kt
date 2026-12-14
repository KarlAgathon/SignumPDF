package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Print
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.CheckCircle
import io.github.karlagathon.signumpdf.ui.components.languageChoices
import io.github.karlagathon.signumpdf.ui.components.LanguageEmblem
import androidx.compose.ui.platform.testTag
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import io.github.karlagathon.signumpdf.scan.FairScanModel
import io.github.karlagathon.signumpdf.scan.ScannerSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.karlagathon.signumpdf.ui.components.CategoryRow
import io.github.karlagathon.signumpdf.ui.components.SelectEntry
import io.github.karlagathon.signumpdf.ui.components.SSelect
import io.github.karlagathon.signumpdf.ui.lock.RelockTimeout
import android.app.LocaleManager
import android.content.Intent
import android.os.Build
import android.os.LocaleList
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.BuildConfig
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.MainActivity
import androidx.compose.foundation.layout.Box
import io.github.karlagathon.signumpdf.ui.components.MenuEntry
import io.github.karlagathon.signumpdf.ui.components.SMenu
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.data.ThemeMode
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.Panel
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.ScreenColumn
import io.github.karlagathon.signumpdf.ui.components.SectionTitle
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import androidx.compose.runtime.LaunchedEffect
import io.github.karlagathon.signumpdf.update.SmartUpdate
import io.github.karlagathon.signumpdf.update.UpdateBadge
import java.io.File

@Composable
fun SettingsScreen() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var licenses by remember { mutableStateOf(false) }
    var section by rememberSaveable { mutableStateOf<Int?>(null) }
    val categoryScroll = rememberScrollState()
    val sectionScroll = rememberScrollState()
    val available = SmartUpdate.info != null
    LaunchedEffect(section) {
        if (section != null) sectionScroll.scrollTo(0)
        if (section == null && SmartUpdate.revealSettingsUpdate) {
            SmartUpdate.revealSettingsUpdate = false
            if (available) {
                val end = androidx.compose.runtime.snapshotFlow { categoryScroll.maxValue }
                    .first { it < Int.MAX_VALUE }
                categoryScroll.animateScrollTo(end)
            }
        }
    }
    val sections = listOf(
        Triple(R.string.profile, Icons.Outlined.Person, R.string.profile_backup_certs),
        Triple(R.string.appearance, Icons.Outlined.DarkMode, R.string.language),
        Triple(R.string.nav_scan, Icons.Outlined.DocumentScanner, R.string.scanner_internal),
        Triple(R.string.t_edit, Icons.Outlined.Edit, R.string.settings_saving_section),
        Triple(R.string.my_signatures, Icons.Outlined.Draw, R.string.certs),
        Triple(R.string.security, Icons.Outlined.Shield, R.string.privacy),
        Triple(R.string.backup, Icons.Outlined.Save, R.string.backup_restore),
        Triple(R.string.ai_summary, Icons.Outlined.Translate, R.string.translate),
        // redesign 1.4.9: Updates, Default PDF app, Printing and Diagnostics live under About (colour tiles)
        Triple(R.string.about, Icons.Outlined.Info, R.string.about_hub_sub),
    )
    // redesign 1.4 (S1): grouped list — headers before these entries
    val groupBefore = mapOf(R.string.appearance to R.string.settings_group_app, R.string.my_signatures to R.string.settings_group_sign,
        R.string.backup to R.string.settings_group_data, R.string.about to R.string.about)
    // the sections opened from the About tiles go back to About
    fun up() { section = if (section in setOf(R.string.updates_title, R.string.default_pdf_title, R.string.diag_title)) R.string.about else null }
    BackHandler(enabled = section != null) { up() }
    ScreenColumn {
        SignumTopBar(stringResource(section ?: R.string.settings), onBack = { if (section != null) up() else App.back() })
        Column(Modifier.weight(1f).windowInsetsPadding(WindowInsets.navigationBars).verticalScroll(if (section == null) categoryScroll else sectionScroll).padding(horizontal = Dims.margin, vertical = 8.dp)) {
            if (section == null) Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sections.forEach { (title, icon, subtitle) ->
                    groupBefore[title]?.let { g ->
                        Text(stringResource(g).uppercase(), color = c.text2, style = MaterialTheme.typography.labelMedium,
                            letterSpacing = .8.sp, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
                    }
                    val isUpdate = title == R.string.about
                    val highlight = isUpdate && available
                    CategoryRow(icon, stringResource(title),
                        stringResource(if (highlight) R.string.update_dialog_title else subtitle),
                        Modifier.testTag("settings_section_$title"),
                        highlighted = highlight, trailing = if (highlight) ({ UpdateBadge() }) else null) {
                        // 1.2.3 item 04: Profile and Backup open their screen directly (no in-between "Profile" button)
                        if (title == R.string.profile || title == R.string.backup) App.go(Screen.ProfileSection(title)) else section = title
                    }
                }
            }
            if (section == R.string.diag_title) io.github.karlagathon.signumpdf.diagnostics.DiagnosticsScreen()
            if (section == R.string.default_pdf_title) DefaultPdfSection()
            if (section == R.string.updates_title) io.github.karlagathon.signumpdf.update.UpdateSection()
            if (section == R.string.nav_scan) {
                // redesign 1.4.3: coloured scanner cards, shaking-hand slider, start filter per kind, open book
                ScannerSettings()
                if (!remember(ctx) { FairScanModel.bundled(ctx) }) {
                    var fairScanInstalled by remember { mutableStateOf(FairScanModel.installed(ctx)) }
                    var loadingModel by remember { mutableStateOf(false) }
                    val scope = rememberCoroutineScope()
                    val pickModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                        if (uri != null && !loadingModel) scope.launch {
                            loadingModel = true
                            try {
                                withContext(Dispatchers.IO) { FairScanModel.provision(ctx, uri) }
                                fairScanInstalled = true
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                App.toast(App.str(R.string.fairscan_model_invalid))
                            } finally {
                                loadingModel = false
                            }
                        }
                    }
                    SButton(stringResource(if (fairScanInstalled) R.string.fairscan_model_replace else R.string.fairscan_model_import),
                        { pickModel.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), enabled = !loadingModel)
                }
            }
            if (section == R.string.appearance) {
            SectionTitle(stringResource(R.string.appearance))
            // redesign 1.4.2: three preview cards
            ThemeCards(Prefs.themeMode) { Prefs.setTheme(it) }

            SwitchRow(stringResource(R.string.night_view), stringResource(R.string.night_view_sub), Prefs.nightView) { Prefs.putNightView(it) }
            // next update: one switch for older users — larger text and buttons, stronger contrast
            SwitchRow(stringResource(R.string.easy_view), stringResource(R.string.easy_view_sub), Prefs.easyView) { Prefs.putEasyView(it) }

            // 1.2.3 item 06: optional help tips that were hidden with "Don't show again" come back here
            SectionTitle(stringResource(R.string.help_tips))
            Hint(stringResource(R.string.help_tips_sub))
            SButton(stringResource(R.string.help_tips_reset), { Prefs.resetTips(); App.toast(App.str(R.string.help_tips_reset_done)) },
                Modifier.fillMaxWidth().testTag("help_tips_reset"), enabled = Prefs.hiddenTips.isNotEmpty())

            SectionTitle(stringResource(R.string.language))
            run {
                val current = io.github.karlagathon.signumpdf.data.AppLang.current(ctx)
                val now = languageChoices.firstOrNull { it.tag == current } ?: languageChoices.first()
                SSelect(stringResource(now.label), languageChoices.map { option ->
                    SelectEntry(ctx.getString(option.label), option == now, leading = { LanguageEmblem(option) }) {
                        io.github.karlagathon.signumpdf.data.AppLang.set(ctx, option.tag)
                    }
                }, Modifier.fillMaxWidth(), testTag = "lang_select", leading = { LanguageEmblem(now) })
            }

            }
            if (section == R.string.t_edit) {
            SectionTitle(stringResource(R.string.settings_saving_section))
            SwitchRow(stringResource(R.string.keep_signatures_editable), stringResource(R.string.keep_signatures_editable_sub), !Prefs.flattenOnSave) { Prefs.setFlatten(!it) }
            SwitchRow(stringResource(R.string.sf_setting), stringResource(R.string.sf_setting_sub), Prefs.smartFill) { Prefs.putSmartFill(it) }

            SectionTitle(stringResource(R.string.printing))
            Hint(stringResource(R.string.printing_help))
            SButton(stringResource(R.string.open_print_settings), {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_PRINT_SETTINGS)) }.onFailure { App.toast(App.str(R.string.print_settings_unavailable)) }
            }, Modifier.fillMaxWidth())

            }
            if (section == R.string.my_signatures) {
                CategoryRow(Icons.Outlined.Draw, stringResource(R.string.manage_signatures)) { App.go(Screen.Signatures) }
                SwitchRow(stringResource(R.string.protect_signatures), stringResource(R.string.protect_signatures_sub),
                    Prefs.signatureLock, Prefs::setSignatureLock)
                CategoryRow(Icons.Outlined.VerifiedUser, stringResource(R.string.certs)) { App.go(Screen.ProfileSection(R.string.certs)) }
            }
            if (section == R.string.security) {
            var showPerms by remember { mutableStateOf(false) }
            CategoryRow(Icons.Outlined.Shield, stringResource(R.string.perm_settings)) { showPerms = true }
            if (showPerms) io.github.karlagathon.signumpdf.ui.home.PermissionsDialog { showPerms = false }

            run {
                val L = io.github.karlagathon.signumpdf.ui.lock.AppLock
                var protect by remember { mutableStateOf(false) }
                val status = when {
                    L.bio && L.pin -> stringResource(R.string.lock_status_bio_pin)
                    L.bio -> stringResource(R.string.lock_status_bio)
                    L.pin -> stringResource(R.string.lock_status_pin)
                    else -> stringResource(R.string.lock_status_off)
                }
                Text(stringResource(R.string.app_lock_title) + ": " + status, color = c.text, modifier = Modifier.padding(vertical = 6.dp).testTag("lock_status"))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SButton(stringResource(if (L.enabled) R.string.lock_change else R.string.lock_setup), { L.confirmIfLocked { protect = true } }, Modifier.weight(1f))
                    if (L.enabled) SButton(stringResource(R.string.lock_turn_off), { L.confirmIfLocked { L.disable(); App.toast(App.str(R.string.lock_off_done)) } }, Modifier.weight(1f), outlined = false)
                }
                val timeoutOptions = RelockTimeout.entries.zip(listOf(
                    R.string.lock_immediately, R.string.lock_30_seconds, R.string.lock_2_minutes,
                    R.string.lock_5_minutes, R.string.lock_10_minutes, R.string.lock_15_minutes,
                    R.string.lock_30_minutes, R.string.lock_1_hour, R.string.lock_cold_start,
                ))
                Text(stringResource(R.string.lock_again_after), color = c.text, modifier = Modifier.padding(top = 12.dp))
                if (L.enabled) SSelect(
                    stringResource(timeoutOptions.first { it.first == L.relockTimeout }.second),
                    timeoutOptions.map { (timeout, label) ->
                        SelectEntry(stringResource(label), L.relockTimeout == timeout) {
                            if (L.relockTimeout != timeout) L.putRelockTimeout(timeout)
                        }
                    },
                    Modifier.fillMaxWidth(),
                    testTag = "relock_timeout",
                ) else Hint(stringResource(R.string.lock_status_off))
                if (protect) androidx.compose.ui.window.Dialog({ protect = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
                    io.github.karlagathon.signumpdf.ui.lock.ProtectScreen(onboarding = false) { protect = false }
                }
            }
            SwitchRow(stringResource(R.string.app_lock), stringResource(R.string.app_lock_sub), Prefs.appLock) { on ->
                val apply: () -> Unit = { Prefs.putAppLock(on); (App.activity as? MainActivity)?.setSecure(on); Unit }
                if (on) apply() else io.github.karlagathon.signumpdf.ui.lock.AppLock.confirmIfLocked(apply)
            }

            SectionTitle(stringResource(R.string.privacy))
            SwitchRow(stringResource(R.string.keep_history), stringResource(R.string.keep_history_sub), Prefs.keepHistory) { Prefs.setKeepHistory(it) }
            var confirmCleanup by remember { mutableStateOf(false) }
            var privacyDetails by rememberSaveable { mutableStateOf(false) }
            CategoryRow(Icons.Outlined.DeleteOutline, stringResource(R.string.clear_temp)) { confirmCleanup = true }
            if (confirmCleanup) SignumDialog(stringResource(R.string.clear_temp), { confirmCleanup = false },
                stringResource(R.string.delete), {
                confirmCleanup = false
                listOf("print", "export", "camera", "tmp").forEach { File(ctx.cacheDir, it).deleteRecursively() }
                val cutoff = System.currentTimeMillis() - 3L * 24L * 60L * 60L * 1000L
                File(ctx.cacheDir, "share").listFiles()?.filter { it.name != "scans" && it.lastModified() < cutoff }
                    ?.forEach { it.deleteRecursively() }
                App.toast(App.str(R.string.cleared))
            }) { Hint(stringResource(R.string.clear_temp_scope)) }
            CategoryRow(Icons.Outlined.Info, stringResource(R.string.privacy)) { privacyDetails = !privacyDetails }
            if (privacyDetails) Hint(stringResource(R.string.privacy_connections))

            }
            if (section == R.string.ai_summary) {
            SectionTitle(stringResource(R.string.ai_summary))
            AiSettings()

            }
            if (section == R.string.about) {
                var technical by rememberSaveable { mutableStateOf(false) }
                val icon = remember(ctx) { ctx.applicationInfo.loadIcon(ctx.packageManager).toBitmap(144, 144).asImageBitmap() }
                val packageInfo = remember(ctx) { ctx.packageManager.getPackageInfo(ctx.packageName, 0) }
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(icon, null, Modifier.size(64.dp))
                    Text(stringResource(R.string.app_name), color = c.text, style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.update_installed, packageInfo.versionName ?: BuildConfig.VERSION_NAME,
                        io.github.karlagathon.signumpdf.update.UpdateRules.installedCode(ctx)), color = c.text2)
                }
                // redesign 1.4.9: four colour tiles
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        listOf(Triple(R.string.updates_title, Icons.Outlined.SystemUpdate, 0xFF3B82F6), Triple(R.string.default_pdf_title, Icons.Outlined.PictureAsPdf, 0xFFE5484D)),
                        listOf(Triple(R.string.t_print, Icons.Outlined.Print, 0xFF22A05A), Triple(R.string.diag_title, Icons.Outlined.MonitorHeart, 0xFF8B5CF6)),
                    ).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { (t, ic, col) ->
                                val colr = androidx.compose.ui.graphics.Color(col)
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(c.surface)
                                    .border(1.dp, c.cardOutline, RoundedCornerShape(18.dp))
                                    .clickable {
                                        if (t == R.string.t_print) runCatching { ctx.startActivity(Intent(Settings.ACTION_PRINT_SETTINGS)) }
                                            .onFailure { App.toast(App.str(R.string.print_settings_unavailable)) }
                                        else section = t
                                    }.padding(14.dp).testTag("about_tile_$t")) {
                                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp))
                                        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(colr, colr.copy(alpha = .7f)))),
                                        contentAlignment = Alignment.Center) {
                                        Icon(ic, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(26.dp))
                                    }
                                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(stringResource(t), color = c.text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                                        if (t == R.string.updates_title && available) Box(Modifier.padding(start = 6.dp)) { UpdateBadge() }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.size(10.dp))
                CategoryRow(Icons.Outlined.Info, stringResource(R.string.licenses)) { licenses = true }
                CategoryRow(Icons.Outlined.Info, stringResource(R.string.about_technical)) { technical = !technical }
                if (technical) Panel(Modifier.fillMaxWidth()) {
                    Text(packageInfo.packageName, color = c.muted)
                    Text(stringResource(if (BuildConfig.OWNER_SIGNED) R.string.build_owner_signed else R.string.build_test_signed), color = c.text2)
                    Hint(stringResource(R.string.about_note))
                }
            }
            Spacer(Modifier.size(24.dp))
        }
    }
    if (licenses) SignumDialog(stringResource(R.string.licenses), { licenses = false }, dismissLabel = stringResource(R.string.close)) {
        Text(stringResource(R.string.licenses_text), color = c.text2)
        var showOpenCv by rememberSaveable { mutableStateOf(false) }
        var notice by rememberSaveable { mutableStateOf<String?>(null) }
        SButton(stringResource(R.string.scan_internal_license), { showOpenCv = !showOpenCv }, Modifier.fillMaxWidth())
        if (showOpenCv) {
            val paths = remember(ctx) {
                listOf("OpenCV-LICENSE.txt") + ctx.assets.list("opencv-notices").orEmpty().sorted().map { "opencv-notices/$it" }
            }
            paths.forEach { path ->
                SButton(path.substringAfterLast('/'), { notice = if (notice == path) null else path }, Modifier.fillMaxWidth())
                if (notice == path) {
                    val content = remember(ctx, path) { ctx.assets.open(path).bufferedReader().use { it.readText() } }
                    Text(content, color = c.text2)
                }
            }
        }
        val modelNotices = remember(ctx) { ctx.assets.list("licenses/models").orEmpty().sorted() }
        modelNotices.forEach { name ->
            SButton(name, { notice = if (notice == name) null else name }, Modifier.fillMaxWidth())
            if (notice == name) {
                Text(remember(ctx, name) { ctx.assets.open("licenses/models/$name").bufferedReader().use { it.readText() } },
                    color = c.text2)
            }
        }
        val fontNotices = remember(ctx) {
            io.github.karlagathon.signumpdf.pdf.DocumentFonts.licenseAssets.map { path ->
                ctx.assets.open(path).bufferedReader().use { it.readText() }
            }
        }
        fontNotices.forEach { Text(it, color = c.text2, modifier = Modifier.padding(vertical = 8.dp)) }
    }
}

/** Which app opens PDFs now: SIGNUM, another app (name), or none chosen yet. */
internal sealed interface PdfDefault {
    data object Signum : PdfDefault
    data object None : PdfDefault
    data class Other(val label: String, val pkg: String) : PdfDefault
}

internal fun pdfDefault(ctx: android.content.Context): PdfDefault {
    val probe = Intent(Intent.ACTION_VIEW).setDataAndType(android.net.Uri.parse("content://io.github.karlagathon.signumpdf.probe/doc.pdf"), "application/pdf")
    val r = runCatching {
        if (Build.VERSION.SDK_INT >= 33) ctx.packageManager.resolveActivity(probe, android.content.pm.PackageManager.ResolveInfoFlags.of(android.content.pm.PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        else @Suppress("DEPRECATION") ctx.packageManager.resolveActivity(probe, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
    }.getOrNull()?.activityInfo ?: return PdfDefault.None
    return when (r.packageName) {
        ctx.packageName -> PdfDefault.Signum
        "android", "com.android.internal.app", "com.google.android.permissioncontroller" -> PdfDefault.None
        else -> if (r.name.contains("Resolver", ignoreCase = true) || r.name.contains("Chooser", ignoreCase = true)) PdfDefault.None
            else PdfDefault.Other(r.loadLabel(ctx.packageManager).toString(), r.packageName)
    }
}

/**
 * Default PDF app (1.2.3 item 18). Android lets only the user choose the default; SIGNUM never sets it silently.
 * Shows the current state, opens a small test PDF through Android's own "Open with" (Always / Just once) and, when
 * another app is the default, that app's settings where its defaults can be cleared.
 */
@Composable
private fun DefaultPdfSection() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var state by remember { mutableStateOf(pdfDefault(ctx)) }
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) state = pdfDefault(ctx) }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    // 1.2.6 U02: one truthful status and one main action; nothing redundant when SIGNUM is already the default
    val isSignum = state == PdfDefault.Signum
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (isSignum) Icons.Outlined.CheckCircle else Icons.Outlined.PictureAsPdf, null, tint = c.accent, modifier = Modifier.size(28.dp))
        Text(when (val st = state) {
            PdfDefault.Signum -> stringResource(R.string.default_pdf_is_signum)
            PdfDefault.None -> stringResource(R.string.default_pdf_none)
            is PdfDefault.Other -> stringResource(R.string.default_pdf_other, st.label)
        }, color = c.text, modifier = Modifier.weight(1f).padding(start = 12.dp).testTag("default_pdf_state"))
    }
    if (!isSignum) {
        Hint(stringResource(R.string.default_pdf_help_short))
        SButton(stringResource(R.string.default_pdf_set), {
            // a tiny local PDF offered to Android's own "Open with": pick SIGNUM and "Always"
            runCatching {
                val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
                val f = File(dir, "signum-default-test.pdf")
                if (!f.exists()) io.github.karlagathon.signumpdf.pdf.PdfTools.textToPdf(ctx.getString(R.string.default_pdf_test_text), f)
                val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { App.toast(App.str(R.string.default_pdf_unavailable)) }
        }, Modifier.fillMaxWidth().testTag("default_pdf_try"), outlined = false, primary = true)
        (state as? PdfDefault.Other)?.let { other ->
            SButton(stringResource(R.string.default_pdf_clear_other, other.label), {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + other.pkg))) }
                    .onFailure { App.toast(App.str(R.string.default_pdf_unavailable)) }
            }, Modifier.fillMaxWidth().testTag("default_pdf_clear_other"))
        }
    }
}
