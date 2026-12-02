package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ai.CloudAi
import io.github.karlagathon.signumpdf.ai.NanoSummary
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.MenuEntry
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SMenu
import io.github.karlagathon.signumpdf.ui.components.STextField
import kotlinx.coroutines.launch

/** AI summary choice: A offline, B Gemini Nano on the phone, C cloud with the user's own key. */
@Composable
fun AiSettings() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(Prefs.aiMode) }
    var provider by remember { mutableStateOf(Prefs.aiProvider) }
    var key by remember { mutableStateOf(Prefs.aiKey) }
    var open by remember { mutableStateOf(false) }
    var popen by remember { mutableStateOf(false) }
    val modes = listOf(R.string.ai_mode_a, R.string.ai_mode_b, R.string.ai_mode_c)
    Column {
        io.github.karlagathon.signumpdf.ui.components.SSelect(stringResource(modes[mode]), modes.mapIndexed { i, l ->
            io.github.karlagathon.signumpdf.ui.components.SelectEntry(ctx.getString(l), i == mode) { mode = i; Prefs.aiMode = i } }, Modifier.fillMaxWidth())
        Hint(stringResource(listOf(R.string.ai_mode_a_sub, R.string.ai_mode_b_sub, R.string.ai_mode_c_sub)[mode]))
        if (mode == 1) SButton(stringResource(R.string.ai_check_device), {
            scope.launch {
                val st = NanoSummary.status(ctx)
                App.toast(App.str(when (st) { NanoSummary.Status.Ready -> R.string.ai_nano_ready; NanoSummary.Status.Download -> R.string.ai_nano_download; else -> R.string.ai_nano_unsupported }))
            }
        }, Modifier.fillMaxWidth())
        if (mode == 2) {
            val ps = CloudAi.Provider.entries
            io.github.karlagathon.signumpdf.ui.components.SSelect(ps[provider].label, ps.mapIndexed { i, p ->
                io.github.karlagathon.signumpdf.ui.components.SelectEntry(p.label, i == provider) { provider = i; Prefs.aiProvider = i } }, Modifier.fillMaxWidth())
            STextField(key, { key = it }, stringResource(R.string.ai_key), password = true)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SButton(stringResource(R.string.save), { Prefs.aiKey = key; App.toast(App.str(R.string.ai_key_saved)) }, Modifier.weight(1f))
                SButton(stringResource(R.string.ai_check_key), {
                    if (key.isBlank()) return@SButton
                    App.launchBusy(App.str(R.string.ai_checking)) {
                        val r = CloudAi.check(ps[provider], key.trim())
                        if (r.isSuccess) { Prefs.aiKey = key; App.toast(App.str(R.string.ai_key_ok)) }
                        else App.info = App.str(R.string.ai_key_bad, r.exceptionOrNull()?.message ?: "")
                    }
                }, Modifier.weight(1f), outlined = false)
            }
            Hint(stringResource(R.string.ai_key_hint))
        }
    }
}
