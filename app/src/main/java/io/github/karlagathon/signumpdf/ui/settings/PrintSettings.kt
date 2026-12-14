package io.github.karlagathon.signumpdf.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.ui.components.goldTopLine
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

    // beta.28 (owner 14.12.2026 "modernise a little", mockup "Printanje"): paper as sheets in their real shape,
    // colour as two small page previews, two-sided and printers as cards
    PCard {
        PHead(Icons.Outlined.Description, stringResource(R.string.pset_paper))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            listOf(Triple("A4", "A4", "210×297"), Triple("A5", "A5", "148×210"), Triple("LETTER", "Letter", "US"), Triple("LEGAL", "Legal", "US")).forEach { (id, name, sub) ->
                val on = paper == id
                val (sw, sh) = when (id) { "A5" -> 15 to 21; "LETTER" -> 22 to 28; "LEGAL" -> 22 to 36; else -> 21 to 30 }
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (on) Gold.copy(alpha = .10f) else Color.White.copy(alpha = .04f))
                    .border(if (on) 1.5.dp else 1.dp, if (on) Gold else Color.White.copy(alpha = .08f), RoundedCornerShape(14.dp))
                    .clickable(role = Role.RadioButton) { paper = id; Prefs.printPaper = id }.testTag("pset_$id").padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.height(38.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.size(sw.dp, sh.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFF4F2ED)))
                    }
                    Text(name, color = c.text, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp), maxLines = 1)
                    Text(sub, color = c.text2, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
    PCard {
        PHead(Icons.Outlined.Palette, stringResource(R.string.pset_colour_title))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to stringResource(R.string.pset_colour), true to stringResource(R.string.pset_bw)).forEach { (bw, label) ->
                val on = mono == bw
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (on) Gold.copy(alpha = .10f) else Color.White.copy(alpha = .04f))
                    .border(if (on) 1.5.dp else 1.dp, if (on) Gold else Color.White.copy(alpha = .08f), RoundedCornerShape(14.dp))
                    .clickable(role = Role.RadioButton) { mono = bw; Prefs.printMono = bw }.testTag(if (bw) "pset_M" else "pset_C").padding(9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFF4F2ED)).padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.fillMaxWidth(.55f).height(7.dp).clip(RoundedCornerShape(3.dp)).background(if (bw) Color(0xFF333333) else Color(0xFFD33A3A)))
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (bw) Color(0xFF777777) else Color(0xFF5B8FD9)))
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFBDBAB3)))
                        Box(Modifier.fillMaxWidth(.7f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFBDBAB3)))
                    }
                    Text(label, color = c.text, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp), textAlign = TextAlign.Center)
                }
            }
        }
    }
    PCard {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Switch) { duplex = !duplex; Prefs.printDuplex = duplex }.testTag("pset_duplex"),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(c.surface2), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ContentCopy, null, tint = c.text, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(stringResource(R.string.pset_two_sided), color = c.text, fontSize = 16.sp)
                Text(stringResource(R.string.pset_two_sided_sub), color = c.text2, fontSize = 13.sp)
            }
            Switch(duplex, { duplex = it; Prefs.printDuplex = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Gold))
        }
    }
    Hint(stringResource(R.string.pset_hint))
    Row(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(18.dp)).background(c.surface).border(1.dp, c.cardOutline, RoundedCornerShape(18.dp))
        .clickable(role = Role.Button) {
            runCatching { ctx.startActivity(Intent(Settings.ACTION_PRINT_SETTINGS)) }.onFailure { App.toast(App.str(R.string.print_settings_unavailable)) }
        }.testTag("pset_printers").padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(Gold.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Print, null, tint = Color(0xFFE2C98F), modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(stringResource(R.string.pset_printers), color = c.text, fontSize = 16.sp)
            Text(stringResource(R.string.pset_add_wifi), color = c.text2, fontSize = 13.sp)
        }
        Text("›", color = c.text2, fontSize = 22.sp)
    }
}

private val Gold = Color(0xFFC7AA72)

@Composable
private fun PCard(content: @Composable () -> Unit) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(22.dp)).background(c.surface)
        .border(1.dp, c.cardOutline, RoundedCornerShape(22.dp)).goldTopLine().padding(16.dp)) { content() }
}

@Composable
private fun PHead(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    val c = LocalSignum.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(Gold.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color(0xFFE2C98F), modifier = Modifier.size(24.dp))
        }
        Text(title, color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
    }
}
