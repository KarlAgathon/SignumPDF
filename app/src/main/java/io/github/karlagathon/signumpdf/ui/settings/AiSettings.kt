package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt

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

/**
 * 1.4.0 (owner 15.12.2026, mockup "SIGNUM AI sazetak v2"): AI summary can be switched off completely and is OFF by
 * default; models are cards — "Brzi" (built in, every phone) and Gemini Nano only where the phone really has it.
 * Qwen comes in 1.4.1 (decided 16.12.2026) — no card for something that does not work yet.
 */
@Composable
fun AiSettings() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current
    var mode by remember { mutableStateOf(Prefs.aiMode.let { if (it == 2) { Prefs.aiMode = 0; 0 } else it }) }
    var nano by remember { mutableStateOf<NanoSummary.Status?>(null) }
    var pct by remember { mutableStateOf<Int?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) { nano = NanoSummary.status(ctx) }
    Column {
        io.github.karlagathon.signumpdf.ui.components.V2Card(androidx.compose.material.icons.Icons.Outlined.AutoAwesome,
            stringResource(R.string.ai_onoff_title), stringResource(if (Prefs.aiSummary) R.string.ai_onoff_on else R.string.ai_onoff_off),
            io.github.karlagathon.signumpdf.ui.components.V2.Purple, Prefs.aiSummary, Modifier.testTag("ai_onoff"), radio = false,
            right = { androidx.compose.material3.Switch(Prefs.aiSummary, { Prefs.putAiSummary(it) }, colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = c.background, checkedTrackColor = c.accent, checkedBorderColor = c.accent,
                uncheckedThumbColor = c.text2, uncheckedTrackColor = c.surface2, uncheckedBorderColor = c.separator)) }) { Prefs.putAiSummary(!Prefs.aiSummary) }
        if (Prefs.aiSummary) {
            io.github.karlagathon.signumpdf.ui.components.V2Label(stringResource(R.string.sum_model))
            io.github.karlagathon.signumpdf.ui.components.V2Card(androidx.compose.material.icons.Icons.Outlined.Bolt,
                stringResource(R.string.ai_model_fast), stringResource(R.string.ai_model_fast_long), io.github.karlagathon.signumpdf.ui.components.V2.Blue,
                mode == 0, Modifier.padding(bottom = 8.dp).testTag("ai_model_fast"), badge = stringResource(R.string.ai_builtin)) { mode = 0; Prefs.aiMode = 0 }
            if (nano != null && nano != NanoSummary.Status.Unsupported) {
                io.github.karlagathon.signumpdf.ui.components.V2Card(androidx.compose.material.icons.Icons.Outlined.AutoAwesome,
                    stringResource(R.string.ai_model_nano), stringResource(if (nano == NanoSummary.Status.Ready) R.string.ai_nano_ready else R.string.ai_nano_dl_text),
                    io.github.karlagathon.signumpdf.ui.components.V2.Green, mode == 1, Modifier.testTag("ai_model_nano")) { mode = 1; Prefs.aiMode = 1 }
                if (nano == NanoSummary.Status.Download) SButton(
                    pct?.let { if (it < 0) App.str(R.string.ai_nano_downloading) else App.str(R.string.ai_nano_dl_pct, it) } ?: stringResource(R.string.ai_nano_dl_go), {
                        if (pct == null) scope.launch {
                            pct = -1
                            runCatching { NanoSummary.download(ctx) { p -> pct = p } }.onFailure { App.toast(App.str(R.string.ai_nano_dl_failed)) }
                            pct = null; nano = NanoSummary.status(ctx)
                        }
                    }, Modifier.fillMaxWidth().padding(top = 8.dp), primary = true, enabled = pct == null)
            }
            io.github.karlagathon.signumpdf.ui.components.V2Note(stringResource(R.string.ai_never_invent))
        } else io.github.karlagathon.signumpdf.ui.components.V2Note(stringResource(R.string.ai_off_note))
    }
}
