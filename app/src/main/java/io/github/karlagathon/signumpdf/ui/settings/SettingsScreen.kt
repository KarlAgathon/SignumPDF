package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.ui.platform.testTag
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
import java.io.File

@Composable
fun SettingsScreen() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var licenses by remember { mutableStateOf(false) }
    ScreenColumn {
        SignumTopBar(stringResource(R.string.settings), onBack = { App.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            SectionTitle(stringResource(R.string.profile))
            SButton(stringResource(R.string.profile_backup_certs), { App.go(Screen.Profile) }, Modifier.fillMaxWidth())

            SectionTitle(stringResource(R.string.appearance))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(ThemeMode.DARK to R.string.theme_dark, ThemeMode.LIGHT to R.string.theme_light, ThemeMode.SYSTEM to R.string.theme_system).forEach { (m, l) ->
                    SButton(stringResource(l), { Prefs.setTheme(m) }, Modifier.weight(1f), selected = Prefs.themeMode == m)
                }
            }

            SwitchRow(stringResource(R.string.night_view), stringResource(R.string.night_view_sub), Prefs.nightView) { Prefs.putNightView(it) }

            SectionTitle(stringResource(R.string.perm_settings))
            var showPerms by remember { mutableStateOf(false) }
            SButton(stringResource(R.string.perm_settings), { showPerms = true }, Modifier.fillMaxWidth())
            if (showPerms) io.github.karlagathon.signumpdf.ui.home.PermissionsDialog { showPerms = false }

            SectionTitle(stringResource(R.string.language))
            run {
                val langs = listOf(Triple("", "🌐", R.string.lang_system), Triple("bs", "🇧🇦", R.string.lang_bs), Triple("de", "🇩🇪", R.string.lang_de), Triple("en", "🇬🇧", R.string.lang_en))
                val cur = io.github.karlagathon.signumpdf.data.AppLang.current(ctx)
                val now = langs.firstOrNull { it.first == cur } ?: langs[0]
                SSelect("${now.second}  ${stringResource(now.third)}", langs.map { (tag, flag, l) ->
                    // native names (Bosanski, Deutsch, English) on purpose; only "System" is translated
                    SelectEntry("$flag  ${ctx.getString(l)}", tag == now.first) { io.github.karlagathon.signumpdf.data.AppLang.set(ctx, tag) }
                }, Modifier.fillMaxWidth(), testTag = "lang_select")
            }

            SectionTitle(stringResource(R.string.settings_saving_section))
            SwitchRow(stringResource(R.string.keep_signatures_editable), stringResource(R.string.keep_signatures_editable_sub), !Prefs.flattenOnSave) { Prefs.setFlatten(!it) }

            SectionTitle(stringResource(R.string.my_signatures))
            SButton(stringResource(R.string.manage_signatures), { App.go(Screen.Signatures) }, Modifier.fillMaxWidth())
            SwitchRow(stringResource(R.string.protect_signatures), stringResource(R.string.protect_signatures_sub), Prefs.signatureLock) { Prefs.setSignatureLock(it) }

            SectionTitle(stringResource(R.string.printing))
            Hint(stringResource(R.string.printing_help))
            SButton(stringResource(R.string.open_print_settings), {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_PRINT_SETTINGS)) }.onFailure { App.toast(App.str(R.string.print_settings_unavailable)) }
            }, Modifier.fillMaxWidth())

            SectionTitle(stringResource(R.string.security))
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
                SSelect(
                    stringResource(timeoutOptions.first { it.first == L.relockTimeout }.second),
                    timeoutOptions.map { (timeout, label) ->
                        SelectEntry(stringResource(label), L.relockTimeout == timeout) {
                            if (L.relockTimeout != timeout) L.putRelockTimeout(timeout)
                        }
                    },
                    Modifier.fillMaxWidth(),
                    testTag = "relock_timeout",
                )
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
            SButton(stringResource(R.string.clear_temp), {
                listOf("share", "print", "export", "camera", "tmp").forEach { File(ctx.cacheDir, it).deleteRecursively() }
                Sessions.recoverable(ctx).forEach { Sessions.discard(ctx, it.id) }
                App.toast(App.str(R.string.cleared))
            }, Modifier.fillMaxWidth())
            Hint(stringResource(R.string.privacy_note))

            SectionTitle(stringResource(R.string.ai_summary))
            AiSettings()

            SectionTitle(stringResource(R.string.about))
            Panel(Modifier.fillMaxWidth()) {
                Text("Signum PDF ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = c.text)
                Text(BuildConfig.APPLICATION_ID, color = c.muted)
                Text(stringResource(if (BuildConfig.OWNER_SIGNED) R.string.build_owner_signed else R.string.build_test_signed), color = c.text2)
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.about_note), color = c.muted)
            }
            Spacer(Modifier.size(8.dp))
            SButton(stringResource(R.string.licenses), { licenses = true }, Modifier.fillMaxWidth())
            Spacer(Modifier.size(24.dp))
        }
    }
    if (licenses) SignumDialog(stringResource(R.string.licenses), { licenses = false }, dismissLabel = stringResource(R.string.close)) {
        Text(stringResource(R.string.licenses_text), color = c.text2)
    }
}
