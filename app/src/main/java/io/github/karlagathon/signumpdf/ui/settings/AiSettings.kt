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
    // beta.17 (owner 14.12.2026): the cloud option with an own API key is gone; a stored choice of it becomes A
    var mode by remember { mutableStateOf(Prefs.aiMode.let { if (it == 2) { Prefs.aiMode = 0; 0 } else it }) }
    var open by remember { mutableStateOf(false) }
    val modes = listOf(R.string.ai_mode_a, R.string.ai_mode_b)
    Column {
        io.github.karlagathon.signumpdf.ui.components.SSelect(stringResource(modes[mode]), modes.mapIndexed { i, l ->
            io.github.karlagathon.signumpdf.ui.components.SelectEntry(ctx.getString(l), i == mode) { mode = i; Prefs.aiMode = i } }, Modifier.fillMaxWidth())
        Hint(stringResource(listOf(R.string.ai_mode_a_sub, R.string.ai_mode_b_sub)[mode]))
        // beta.28 (owner 15.12.2026): show the state and offer the download (internet, once) right here
        var nano by remember { mutableStateOf<NanoSummary.Status?>(null) }
        var pct by remember { mutableStateOf<Int?>(null) }
        if (mode == 1) {
            androidx.compose.runtime.LaunchedEffect(Unit) { nano = NanoSummary.status(ctx) }
            nano?.let { Hint(stringResource(when (it) {
                NanoSummary.Status.Ready -> R.string.ai_nano_ready
                NanoSummary.Status.Download -> R.string.ai_nano_dl_text
                else -> R.string.ai_nano_unsupported_a
            })) }
            if (nano == NanoSummary.Status.Download) SButton(
                pct?.let { if (it < 0) App.str(R.string.ai_nano_downloading) else App.str(R.string.ai_nano_dl_pct, it) } ?: stringResource(R.string.ai_nano_dl_go), {
                    if (pct == null) scope.launch {
                        pct = -1
                        runCatching { NanoSummary.download(ctx) { p -> pct = p } }
                            .onFailure { App.toast(App.str(R.string.ai_nano_dl_failed)) }
                        pct = null; nano = NanoSummary.status(ctx)
                    }
                }, Modifier.fillMaxWidth(), primary = true, enabled = pct == null)
            else SButton(stringResource(R.string.ai_check_device), { scope.launch { nano = NanoSummary.status(ctx); App.toast(App.str(when (nano) {
                NanoSummary.Status.Ready -> R.string.ai_nano_ready; NanoSummary.Status.Download -> R.string.ai_nano_download; else -> R.string.ai_nano_unsupported_a })) } }, Modifier.fillMaxWidth())
        }
    }
}
