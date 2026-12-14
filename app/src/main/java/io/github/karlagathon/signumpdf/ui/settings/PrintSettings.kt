package io.github.karlagathon.signumpdf.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.CategoryRow
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/**
 * 1.3.7 beta.18 — redesign 1.4.9 Printing: real defaults for Android's print dialog (paper, colour / black and white,
 * two-sided) and the way to Android's printers and print services. Margins are not offered: a PDF page prints as it is.
 */
@Composable
fun PrintSettings() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var paper by remember { mutableStateOf(Prefs.printPaper) }
    var mono by remember { mutableStateOf(Prefs.printMono) }
    var duplex by remember { mutableStateOf(Prefs.printDuplex) }

    Text(stringResource(R.string.pset_paper), color = c.text2, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
    Segmented(listOf("A4" to "A4", "A5" to "A5", "LETTER" to "Letter", "LEGAL" to "Legal"), paper) { paper = it; Prefs.printPaper = it }

    Text(stringResource(R.string.pset_colour_title), color = c.text2, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
    Segmented(listOf("C" to stringResource(R.string.pset_colour), "M" to stringResource(R.string.pset_bw)), if (mono) "M" else "C") {
        mono = it == "M"; Prefs.printMono = mono }

    SwitchRow(stringResource(R.string.pset_two_sided), stringResource(R.string.pset_two_sided_sub), duplex) { duplex = it; Prefs.printDuplex = it }
    Hint(stringResource(R.string.pset_hint))

    CategoryRow(Icons.Outlined.Print, stringResource(R.string.pset_printers)) {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_PRINT_SETTINGS)) }.onFailure { App.toast(App.str(R.string.print_settings_unavailable)) }
    }
}

@Composable
private fun Segmented(options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).border(1.dp, c.cardOutline, RoundedCornerShape(14.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { (id, label) ->
            val on = id == selected
            Text(label, color = if (on) Color(0xFF15120C) else c.text, textAlign = TextAlign.Center, maxLines = 1,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (on) Color(0xFFC6A66B) else Color.Transparent)
                    .clickable { onPick(id) }.padding(vertical = 11.dp).testTag("pset_$id"))
        }
    }
}
