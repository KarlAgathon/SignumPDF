package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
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
import androidx.compose.material.icons.outlined.Check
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
import androidx.compose.material.icons.outlined.Badge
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
import androidx.compose.foundation.layout.heightIn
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
    var scanPage by rememberSaveable { mutableStateOf<ScanPage158?>(null) }
    val categoryScroll = rememberScrollState()
    val sectionScroll = rememberScrollState()
    val available = SmartUpdate.info != null
    LaunchedEffect(section, scanPage) {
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
        Triple(R.string.t_my_data, androidx.compose.material.icons.Icons.Outlined.Badge, R.string.d_my_data),
        Triple(R.string.appearance, Icons.Outlined.DarkMode, R.string.language),
        Triple(R.string.nav_scan, Icons.Outlined.DocumentScanner, R.string.d158_scan_sub),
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
    fun up() { if (section == R.string.nav_scan && scanPage != null) scanPage = null else section = if (section in setOf(R.string.updates_title, R.string.default_pdf_title, R.string.diag_title, R.string.t_print)) R.string.about else null }
    BackHandler(enabled = section != null) { up() }
    ScreenColumn {
        SignumTopBar(stringResource((if (section == R.string.nav_scan) scanPage?.title else null) ?: section?.let { if (it == R.string.nav_scan) R.string.d158_scanning else it } ?: R.string.settings), onBack = { if (section != null) up() else App.back() })
        Column(Modifier.weight(1f).windowInsetsPadding(WindowInsets.navigationBars).verticalScroll(if (section == null) categoryScroll else sectionScroll).padding(horizontal = Dims.margin, vertical = 8.dp)) {
            if (section == null) Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sections.forEach { (title, icon, subtitle) ->
                    groupBefore[title]?.let { g ->
                        Text(stringResource(g).uppercase(), color = c.text2, style = MaterialTheme.typography.labelMedium,
                            letterSpacing = .8.sp, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
                    }
                    val isUpdate = title == R.string.about
                    val highlight = isUpdate && available
                    CategoryRow(icon, stringResource(if (title == R.string.nav_scan) R.string.d158_scanning else title),
                        stringResource(if (highlight) R.string.update_dialog_title else subtitle),
                        Modifier.testTag("settings_section_$title"),
                        highlighted = highlight, trailing = if (highlight) ({ UpdateBadge() }) else null) {
                        // 1.2.3 item 04: Profile and Backup open their screen directly (no in-between "Profile" button)
                        if (title == R.string.profile || title == R.string.backup) App.go(Screen.ProfileSection(title)) else if (title == R.string.t_my_data) App.go(Screen.MyData) else section = title
                    }
                }
            }
            if (section == R.string.diag_title) io.github.karlagathon.signumpdf.diagnostics.DiagnosticsScreen()
            if (section == R.string.default_pdf_title) DefaultPdfSection()
            if (section == R.string.t_print) PrintSettings()   // beta.18: 1.4.9 Printing
            if (section == R.string.updates_title) io.github.karlagathon.signumpdf.update.UpdateSection()
            if (section == R.string.nav_scan) {
                // redesign 1.4.3: coloured scanner cards, shaking-hand slider, start filter per kind, open book
                ScannerSettings(scanPage) { scanPage = it }
                if (scanPage == ScanPage158.SOUND && !remember(ctx) { FairScanModel.bundled(ctx) }) {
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

            // beta.26 (1.4.2): dark pages Off / With theme / Always, and text size in four steps
            Text(stringResource(R.string.night_view), color = LocalSignum.current.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            Text(stringResource(R.string.night_view_sub), color = LocalSignum.current.text2, style = MaterialTheme.typography.bodySmall)
            Segmented(listOf(R.string.dp_off, R.string.dp_theme, R.string.dp_always), Prefs.darkPagesMode, "dark_pages") { Prefs.putDarkPagesMode(it) }
            Text(stringResource(R.string.text_size_title), color = LocalSignum.current.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            Segmented(listOf(R.string.ts_small, R.string.ts_normal, R.string.ts_large, R.string.ts_largest), Prefs.textSize, "text_size") { Prefs.putTextSize(it) }
            // next update: one switch for older users — larger text and buttons, stronger contrast
            // 1.5.9
            SwitchRow(stringResource(R.string.d159_touch), stringResource(R.string.d159_touch_sub), Prefs.touch159) { Prefs.touch159 = it }
            SwitchRow(stringResource(R.string.easy_view), stringResource(R.string.easy_view_sub), Prefs.easyView) { Prefs.putEasyView(it) }

            // 1.2.3 item 06: optional help tips that were hidden with "Don't show again" come back here
            SectionTitle(stringResource(R.string.help_tips))
            Hint(stringResource(R.string.help_tips_sub))
            Text(stringResource(R.string.help_tips_hidden, Prefs.hiddenTips.size), color = LocalSignum.current.text2,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("help_tips_count"))
            SButton(stringResource(R.string.help_tips_reset), { Prefs.resetTips(); App.toast(App.str(R.string.help_tips_reset_done)) },
                Modifier.fillMaxWidth().testTag("help_tips_reset"), enabled = Prefs.hiddenTips.isNotEmpty())

            SectionTitle(stringResource(R.string.language))
            run {
                val current = io.github.karlagathon.signumpdf.data.AppLang.current(ctx)
                val now = languageChoices.firstOrNull { it.tag == current } ?: languageChoices.first()
                // beta.17 (1.4.2): the language opens its own list — search, phone language first, round flags, gold ring
                var pick by remember { mutableStateOf(false) }
                val lc = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current
                Row(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).background(lc.surface2)
                    .border(1.dp, lc.cardOutline, androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                    .clickable { pick = true }.padding(horizontal = 16.dp, vertical = 14.dp).testTag("lang_select"),
                    verticalAlignment = Alignment.CenterVertically) {
                    LanguageEmblem(now, 30.dp)
                    Text(stringResource(now.label), color = lc.text, style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f).padding(start = 14.dp))
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = lc.text2)
                }
                if (pick) {
                    var chosen by remember { mutableStateOf(current) }
                    io.github.karlagathon.signumpdf.ui.components.SignumDialog(stringResource(R.string.language), { pick = false },
                        confirmLabel = stringResource(R.string.done), onConfirm = {
                            pick = false
                            if (chosen != current) io.github.karlagathon.signumpdf.data.AppLang.set(ctx, chosen)
                        }) {
                        io.github.karlagathon.signumpdf.ui.components.LanguageList(chosen) { chosen = it }
                    }
                }
            }

            }
            if (section == R.string.t_edit) {
            EditingSettings()   // beta.26: redesign 1.4.4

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
                SecuritySettings()   // beta.17: redesign 1.4.6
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
                                        section = t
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
                // 1.4.0: licences as a list right here; technical details in one small card
                LicencesList()
                TechCard(packageInfo.versionName ?: BuildConfig.VERSION_NAME, packageInfo.packageName,
                    stringResource(if (BuildConfig.OWNER_SIGNED) R.string.build_owner_signed else R.string.build_test_signed))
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

/** 1.4.0: one PDF app on the phone, with its real icon */
private class PdfApp(val pkg: String, val label: String, val icon: androidx.compose.ui.graphics.ImageBitmap?)

private fun pdfApps(ctx: android.content.Context): List<PdfApp> {
    val probe = Intent(Intent.ACTION_VIEW).setDataAndType(android.net.Uri.parse("content://io.github.karlagathon.signumpdf.probe/doc.pdf"), "application/pdf")
    val pm = ctx.packageManager
    val list = runCatching {
        if (Build.VERSION.SDK_INT >= 33) pm.queryIntentActivities(probe, android.content.pm.PackageManager.ResolveInfoFlags.of(0L))
        else @Suppress("DEPRECATION") pm.queryIntentActivities(probe, 0)
    }.getOrDefault(emptyList())
    return list.map { it.activityInfo }.distinctBy { it.packageName }.map { ai ->
        PdfApp(ai.packageName, ai.loadLabel(pm).toString(),
            runCatching { ai.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull())
    }.sortedWith(compareBy({ it.pkg != ctx.packageName }, { it.label.lowercase() }))
}

/**
 * Default PDF app — 1.4.0 (owner 15.12.2026, mockup "SIGNUM Zadana PDF aplikacija"): the phone's PDF apps with their
 * real icons, a gold check at the current default. Android lets only the user choose the default; "Postavi" guides
 * through the two system steps (clear the old default, then "Always" in Android's own Open-with).
 */
@Composable
private fun DefaultPdfSection() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var state by remember { mutableStateOf(pdfDefault(ctx)) }
    var apps by remember { mutableStateOf(pdfApps(ctx)) }
    var guide by remember { mutableStateOf<PdfApp?>(null) }
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) { state = pdfDefault(ctx); apps = pdfApps(ctx) } }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val defaultPkg = when (val st = state) { PdfDefault.Signum -> ctx.packageName; is PdfDefault.Other -> st.pkg; PdfDefault.None -> null }
    Text(when (val st = state) {
        PdfDefault.Signum -> stringResource(R.string.default_pdf_is_signum)
        PdfDefault.None -> stringResource(R.string.default_pdf_none)
        is PdfDefault.Other -> stringResource(R.string.default_pdf_other, st.label)
    }, color = c.text2, modifier = Modifier.padding(vertical = 8.dp).testTag("default_pdf_state"))
    io.github.karlagathon.signumpdf.ui.components.V2Label(stringResource(R.string.default_pdf_apps))
    io.github.karlagathon.signumpdf.ui.components.V2Group {
        apps.forEachIndexed { i, app ->
            if (i > 0) androidx.compose.material3.HorizontalDivider(color = c.separator)
            val isDefault = app.pkg == defaultPkg
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).testTag("pdf_app_${app.pkg}"), verticalAlignment = Alignment.CenterVertically) {
                if (app.icon != null) Image(app.icon, null, Modifier.size(42.dp).clip(RoundedCornerShape(11.dp)))
                else Icon(Icons.Outlined.PictureAsPdf, null, tint = c.accent, modifier = Modifier.size(42.dp))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(app.label, color = c.text, style = MaterialTheme.typography.bodyLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    if (isDefault) Text(stringResource(R.string.default_pdf_current), color = io.github.karlagathon.signumpdf.ui.components.V2.Gold, style = MaterialTheme.typography.bodySmall)
                }
                if (isDefault) Box(Modifier.size(30.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Check, stringResource(R.string.default_pdf_current), tint = androidx.compose.ui.graphics.Color(0xFF111111), modifier = Modifier.size(18.dp))
                } else SButton(stringResource(R.string.default_pdf_set_short), { guide = app }, Modifier.testTag("pdf_set_${app.pkg}"))
            }
        }
    }
    io.github.karlagathon.signumpdf.ui.components.V2Note(stringResource(R.string.default_pdf_android_note))
    guide?.let { app ->
        val other = state as? PdfDefault.Other
        SignumDialog(stringResource(R.string.default_pdf_guide_title, app.label), { guide = null }, dismissLabel = stringResource(R.string.close)) {
            if (other != null) {
                io.github.karlagathon.signumpdf.ui.components.V2Step(1, stringResource(R.string.default_pdf_step1, other.label))
                SButton(stringResource(R.string.default_pdf_clear_other, other.label), {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + other.pkg))) }
                        .onFailure { App.toast(App.str(R.string.default_pdf_unavailable)) }
                }, Modifier.fillMaxWidth().testTag("default_pdf_clear_other"))
            }
            io.github.karlagathon.signumpdf.ui.components.V2Step(if (other != null) 2 else 1, stringResource(R.string.default_pdf_step2, app.label))
            SButton(stringResource(R.string.default_pdf_open_test), {
                // a tiny local PDF offered to Android's own "Open with": pick the app and "Always"
                runCatching {
                    val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
                    val f = File(dir, "signum-default-test.pdf")
                    if (!f.exists()) io.github.karlagathon.signumpdf.pdf.PdfTools.textToPdf(ctx.getString(R.string.default_pdf_test_text), f)
                    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                    ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
                }.onFailure { App.toast(App.str(R.string.default_pdf_unavailable)) }
                guide = null
            }, Modifier.fillMaxWidth().testTag("default_pdf_try"), primary = true)
        }
    }
}


/** beta.26: a small segmented control (white = chosen), as in the redesign mockups */
@Composable
private fun Segmented(labels: List<Int>, selected: Int, tag: String, onPick: (Int) -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
        .background(c.surface2).padding(4.dp)) {
        labels.forEachIndexed { i, l ->
            val on = i == selected
            Box(Modifier.weight(1f).heightIn(min = 42.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                .background(if (on) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color.Transparent)
                .clickable { onPick(i) }.testTag("${tag}_$i"), contentAlignment = Alignment.Center) {
                Text(stringResource(l), color = if (on) androidx.compose.ui.graphics.Color(0xFF111111) else c.text2,
                    style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
}
