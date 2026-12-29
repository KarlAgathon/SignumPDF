package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ai.ExtractiveSummary
import io.github.karlagathon.signumpdf.ai.NanoSummary
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.V2
import io.github.karlagathon.signumpdf.ui.components.V2Action
import io.github.karlagathon.signumpdf.ui.components.V2ActionRow
import io.github.karlagathon.signumpdf.ui.components.V2Card
import io.github.karlagathon.signumpdf.ui.components.V2Chip
import io.github.karlagathon.signumpdf.ui.components.V2Go
import io.github.karlagathon.signumpdf.ui.components.V2Header
import io.github.karlagathon.signumpdf.ui.components.V2Label
import io.github.karlagathon.signumpdf.ui.components.V2Tile
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** Shared "Ova / Cijeli / Od–do" page scope row (Summary, OCR, Translate). Returns the chosen 0-based range. */
@Composable
internal fun PageScope(pages: Int, current: Int, initialAll: Boolean, onRange: (IntRange?) -> Unit) {
    var mode by remember { mutableIntStateOf(if (initialAll) 1 else 0) }
    var from by remember { mutableStateOf("1") }
    var to by remember { mutableStateOf(pages.toString()) }
    fun publish() {
        onRange(when (mode) {
            0 -> current..current
            1 -> 0 until pages
            else -> {
                val a = (from.toIntOrNull() ?: 0) - 1; val b = (to.toIntOrNull() ?: 0) - 1
                if (a in 0 until pages && b in a until pages) a..b else null
            }
        })
    }
    LaunchedEffect(mode, from, to) { publish() }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        V2Tile(stringResource(R.string.scope_this), stringResource(R.string.scope_this_sub, current + 1), mode == 0, Modifier.weight(1f).testTag("scope_this")) { mode = 0 }
        V2Tile(stringResource(R.string.scope_all), androidx.compose.ui.res.pluralStringResource(R.plurals.p159_pages, pages, pages), mode == 1, Modifier.weight(1f).testTag("scope_all")) { mode = 1 }
        V2Tile(stringResource(R.string.scope_range), stringResource(R.string.scope_range_sub), mode == 2, Modifier.weight(1f).testTag("scope_range")) { mode = 2 }
    }
    if (mode == 2) Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        STextField(from, { from = it.filter(Char::isDigit).take(4) }, stringResource(R.string.scope_from), Modifier.weight(1f),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
        STextField(to, { to = it.filter(Char::isDigit).take(4) }, stringResource(R.string.scope_to), Modifier.weight(1f),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
    }
}

@Composable
internal fun SummaryStartSheet(pages: Int, current: Int, onDismiss: () -> Unit, onRun: (IntRange, Int, Boolean) -> Unit) {
    val ctx = LocalContext.current
    var range by remember { mutableStateOf<IntRange?>(0 until pages) }
    var length by remember { mutableIntStateOf(1) }
    var nano by remember { mutableStateOf(false) }
    var nanoAvailable by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { nanoAvailable = NanoSummary.status(ctx) != NanoSummary.Status.Unsupported }
    SignumDialog(stringResource(R.string.t_summary), onDismiss, dismissLabel = null, titled = false, foot = {
        V2Go(stringResource(R.string.sum_go), Icons.Outlined.AutoAwesome, Modifier.testTag("sum_go"), enabled = range != null) {
            range?.let { onRun(it, listOf(5, 10, 20)[length], nano) }
        }
    }) {
        V2Header(Icons.Outlined.AutoAwesome, stringResource(R.string.t_summary), stringResource(R.string.sum_explain), V2.Purple)
        V2Label(stringResource(R.string.sum_what))
        PageScope(pages, current, initialAll = true) { range = it }
        V2Label(stringResource(R.string.sum_length))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            V2Tile(stringResource(R.string.sum_short), stringResource(R.string.sum_points, 5), length == 0, Modifier.weight(1f)) { length = 0 }
            V2Tile(stringResource(R.string.sum_medium), stringResource(R.string.sum_points, 10), length == 1, Modifier.weight(1f)) { length = 1 }
            V2Tile(stringResource(R.string.sum_long), stringResource(R.string.sum_points, 20), length == 2, Modifier.weight(1f)) { length = 2 }
        }
        V2Label(stringResource(R.string.sum_model))
        V2Card(Icons.Outlined.Bolt, stringResource(R.string.ai_model_fast), stringResource(R.string.ai_model_fast_sub), V2.Blue, !nano, Modifier.padding(bottom = 8.dp)) { nano = false }
        if (nanoAvailable) V2Card(Icons.Outlined.AutoAwesome, stringResource(R.string.ai_model_nano), stringResource(R.string.ai_model_nano_sub), V2.Green, nano) { nano = true }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SummaryResultSheet(d: Dlg.SummaryResult, docName: String, onDismiss: () -> Unit, onJump: (Int) -> Unit,
                                onCopy: (String) -> Unit, onTranslate: (String) -> Unit, onShare: (String) -> Unit) {
    val c = LocalSignum.current
    val plain = d.result.points.joinToString("\n") { "• " + it.text + (if (it.page >= 0) " (" + (it.page + 1) + ")" else "") }
    SignumDialog(stringResource(R.string.t_summary), onDismiss, dismissLabel = stringResource(R.string.close)) {
        Text(docName + " · " + androidx.compose.ui.res.pluralStringResource(R.plurals.p159_pages, d.pages, d.pages) + " · " +
            stringResource(if (d.nano) R.string.ai_model_nano else R.string.ai_model_fast), color = c.muted, fontSize = 12.5.sp)
        if (d.result.chapters.isNotEmpty()) {
            V2Label(stringResource(R.string.sum_chapters))
            val tints = listOf(V2.Blue, V2.Green, V2.Orange, V2.Purple, V2.Red, V2.Gold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                d.result.chapters.forEachIndexed { i, ch -> V2Chip(ch, false, tints[i % tints.size]) {} }
            }
        }
        V2Label(stringResource(R.string.sum_key))
        d.result.points.forEachIndexed { i, p ->
            Row(Modifier.fillMaxWidth().padding(bottom = 7.dp).clip(RoundedCornerShape(15.dp)).background(c.surface2)
                .then(if (p.page >= 0) Modifier.clickable { onJump(p.page) } else Modifier).padding(11.dp), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background((if (p.warning) V2.Red else c.accent).copy(alpha = .18f)), contentAlignment = Alignment.Center) {
                    if (p.warning) Icon(Icons.Outlined.WarningAmber, null, tint = V2.Red, modifier = Modifier.size(17.dp))
                    else Text((i + 1).toString(), color = V2.Gold, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text(p.text, color = c.text, fontSize = 14.5.sp)
                    if (p.page >= 0) Text(stringResource(R.string.sum_page_link, p.page + 1), color = V2.Blue, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 5.dp).clip(RoundedCornerShape(8.dp)).background(V2.Blue.copy(alpha = .12f)).padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.FormatQuote, null, tint = c.accent, modifier = Modifier.size(16.dp))
            Text(stringResource(if (d.nano) R.string.sum_note_nano else R.string.sum_note_verbatim), color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
        }
        Spacer(Modifier.size(12.dp))
        V2ActionRow {
            V2Action(Icons.Outlined.ContentCopy, stringResource(R.string.copy), V2.Gold, Modifier.weight(1f)) { onCopy(plain) }
            V2Action(Icons.Outlined.Translate, stringResource(R.string.translate), V2.Purple, Modifier.weight(1f)) { onTranslate(plain) }
            V2Action(Icons.Outlined.Share, stringResource(R.string.share), V2.Green, Modifier.weight(1f)) { onShare(plain) }
        }
    }
}
