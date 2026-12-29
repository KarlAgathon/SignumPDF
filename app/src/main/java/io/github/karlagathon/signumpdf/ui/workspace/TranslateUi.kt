package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ai.Translate
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.components.V2
import io.github.karlagathon.signumpdf.ui.components.V2Action
import io.github.karlagathon.signumpdf.ui.components.V2ActionRow
import io.github.karlagathon.signumpdf.ui.components.V2Chip
import io.github.karlagathon.signumpdf.ui.components.V2Go
import io.github.karlagathon.signumpdf.ui.components.V2Header
import io.github.karlagathon.signumpdf.ui.components.V2Label
import io.github.karlagathon.signumpdf.ui.components.V2Note
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import java.util.Locale

@Composable
internal fun langName(code: String): String {
    val ui = LocalConfiguration.current.locales[0]
    return Locale.forLanguageTag(code).getDisplayLanguage(ui).replaceFirstChar { it.titlecase(ui) }.ifBlank { code }
}

/** 1.4.0 item 19 (owner: "thrown together"): scope, detected source, flag tiles with ready / download state. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TranslateSheet(text: String, pages: List<String>?, current: Int, onDismiss: () -> Unit, onRun: (String, String, String) -> Unit) {
    val c = LocalSignum.current
    var range by remember { mutableStateOf<IntRange?>(pages?.let { 0 until it.size }) }
    val chosenText = if (pages != null) range?.let { r -> r.filter { it in pages.indices }.joinToString("\n\n") { pages[it] }.take(40000) } else text
    var from by remember { mutableStateOf(Translate.guessCode(text)) }
    var to by remember { mutableStateOf(if (Translate.guessCode(text) == "bs") "de" else "bs") }
    var have by remember { mutableStateOf<Set<String>>(emptySet()) }
    var allLangs by remember { mutableStateOf(false) }
    var pickFrom by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { have = Translate.downloaded() }
    SignumDialog(stringResource(R.string.translate), onDismiss, dismissLabel = null, titled = false) {
        V2Header(Icons.Outlined.Translate, stringResource(R.string.translate), stringResource(R.string.tr2_explain), V2.Purple)
        if (pages != null && pages.size > 1) {
            V2Label(stringResource(R.string.tr2_what))
            PageScope(pages.size, current, initialAll = true) { range = it }
        } else Text(text.take(220), color = c.text2, fontSize = 13.sp, maxLines = 4,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(10.dp))
        V2Label(stringResource(R.string.tr2_from))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).clickable { pickFrom = !pickFrom }
            .padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(Translate.flag(from) + "  " + langName(from), color = c.text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.tr2_auto), color = V2.Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        if (pickFrom) FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Translate.quick.forEach { l -> V2Chip(Translate.flag(l) + " " + langName(l), l == from) { from = l; pickFrom = false } }
        }
        V2Label(stringResource(R.string.tr2_to))
        val tiles = Translate.quick.chunked(3)
        tiles.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { l -> LangTile(l, Translate.ready(l, have), l == to, Modifier.weight(1f)) { to = l } }
            }
        }
        V2Chip(stringResource(R.string.tr2_all) + if (to !in Translate.quick) " · " + langName(to) else "", allLangs || to !in Translate.quick,
            modifier = Modifier.testTag("tr_all")) { allLangs = !allLangs }
        if (allLangs) Column(Modifier.fillMaxWidth().heightIn(max = 220.dp).padding(top = 6.dp).verticalScroll(rememberScrollState())) {
            Translate.all().filter { it !in Translate.quick }.sortedBy { Locale.forLanguageTag(it).displayLanguage }.forEach { l ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (l == to) c.accent.copy(alpha = .14f) else c.surface)
                    .clickable { to = l; allLangs = false }.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(Translate.flag(l) + "  " + langName(l), color = c.text, modifier = Modifier.weight(1f))
                    Text(stringResource(if (Translate.ready(l, have)) R.string.tr2_ready else R.string.tr2_download),
                        color = if (Translate.ready(l, have)) V2.Green else c.muted, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.size(14.dp))
        V2Go(stringResource(R.string.tr2_go, langName(to)), Icons.Outlined.Translate, Modifier.testTag("tr_go"),
            enabled = !chosenText.isNullOrBlank() && from != to) { chosenText?.let { onRun(it, from, to) } }
    }
}

@Composable
private fun LangTile(code: String, ready: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(15.dp)
    Column(modifier.clip(shape).background(if (selected) c.accent.copy(alpha = .14f) else c.surface)
        .border(1.5.dp, if (selected) c.accent else c.cardOutline, shape).clickable(onClick = onClick).heightIn(min = 76.dp)
        .padding(6.dp).testTag("tr_to_$code"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(Translate.flag(code), fontSize = 24.sp)
        Text(langName(code), color = if (selected) V2.Gold else c.text, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
        Text(stringResource(if (ready) R.string.tr2_ready else R.string.tr2_download), color = if (ready) V2.Green else c.muted, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
internal fun TranslatedSheet(d: Dlg.Translated, onDismiss: () -> Unit, onCopy: (String) -> Unit, onSavePdf: (String) -> Unit, onShare: (String) -> Unit) {
    val c = LocalSignum.current
    var original by remember { mutableStateOf(false) }
    SignumDialog(Translate.flag(d.from) + " → " + Translate.flag(d.to), onDismiss, dismissLabel = stringResource(R.string.close)) {
        Text(langName(d.from) + " → " + langName(d.to), color = c.muted, fontSize = 12.5.sp)
        Text(if (original) d.src else d.text, color = c.text, fontSize = 15.sp,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(max = 380.dp).clip(RoundedCornerShape(14.dp)).background(c.surface2)
                .verticalScroll(rememberScrollState()).padding(12.dp))
        SwitchRow(stringResource(R.string.tr2_original), null, original) { original = it }
        V2Note(stringResource(R.string.tr2_note), Icons.Outlined.WarningAmber, V2.Orange)
        Spacer(Modifier.size(12.dp))
        V2ActionRow {
            V2Action(Icons.Outlined.ContentCopy, stringResource(R.string.copy), V2.Gold, Modifier.weight(1f)) { onCopy(d.text) }
            V2Action(Icons.Outlined.PictureAsPdf, stringResource(R.string.tr2_save_pdf), V2.Red, Modifier.weight(1f)) { onSavePdf(d.text) }
            V2Action(Icons.Outlined.Share, stringResource(R.string.share), V2.Green, Modifier.weight(1f)) { onShare(d.text) }
        }
    }
}
