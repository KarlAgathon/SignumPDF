package io.github.karlagathon.signumpdf.ui.settings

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
            if (Build.VERSION.SDK_INT >= 33) {
                val lm = ctx.getSystemService(LocaleManager::class.java)
                val cur = lm?.applicationLocales?.toLanguageTags().orEmpty()
                val langs = listOf(Triple("", "🌐", R.string.lang_system), Triple("bs", "🇧🇦", R.string.lang_bs), Triple("de", "🇩🇪", R.string.lang_de), Triple("en", "🇬🇧", R.string.lang_en))
                var langOpen by remember { mutableStateOf(false) }
                val now = langs.firstOrNull { cur.startsWith(it.first) && it.first.isNotEmpty() } ?: langs[0]
                Box {
                    SButton("${now.second}  ${stringResource(now.third)}  ▾", { langOpen = true }, Modifier.fillMaxWidth())
                    SMenu(langOpen, { langOpen = false }, langs.map { (tag, flag, l) ->
                        MenuEntry("$flag  ${ctx.getString(l)}") { lm?.applicationLocales = if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag) }
                    })
                }
            } else Hint(stringResource(R.string.lang_follows_system))

            SectionTitle(stringResource(R.string.saving))
            SwitchRow(stringResource(R.string.keep_signatures_editable), stringResource(R.string.keep_signatures_editable_sub), !Prefs.flattenOnSave) { Prefs.setFlatten(!it) }

            SectionTitle(stringResource(R.string.my_signatures))
            SButton(stringResource(R.string.manage_signatures), { App.go(Screen.Signatures) }, Modifier.fillMaxWidth())
            SwitchRow(stringResource(R.string.protect_signatures), stringResource(R.string.protect_signatures_sub), Prefs.signatureLock) { Prefs.setSignatureLock(it) }

            SectionTitle(stringResource(R.string.printing))
            Hint(stringResource(R.string.printing_help))
            SButton(stringResource(R.string.open_print_settings), {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_PRINT_SETTINGS)) }.onFailure { App.toast(App.str(R.string.print_settings_unavailable)) }
            }, Modifier.fillMaxWidth())

            SectionTitle(stringResource(R.string.privacy))
            SwitchRow(stringResource(R.string.app_lock), stringResource(R.string.app_lock_sub), Prefs.appLock) { on ->
                // confirm with the screen lock first, so nobody locks the owner out
                io.github.karlagathon.signumpdf.ui.sign.VaultGate.authenticate({ Prefs.putAppLock(on); (App.activity as? MainActivity)?.setSecure(on) }, {}, R.string.unlock_app)
            }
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
