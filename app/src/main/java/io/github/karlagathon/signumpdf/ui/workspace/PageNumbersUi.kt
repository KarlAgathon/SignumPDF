package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.PdfExtra
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.components.V2
import io.github.karlagathon.signumpdf.ui.components.V2Chip
import io.github.karlagathon.signumpdf.ui.components.V2Go
import io.github.karlagathon.signumpdf.ui.components.V2Header
import io.github.karlagathon.signumpdf.ui.components.V2Label
import io.github.karlagathon.signumpdf.ui.components.V2Tile
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** 1.4.0 item 13 (owner 15.12.2026: "very confusing"): live page preview, position by tapping a circle on the page */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PageNumbersSheet(
    total: Int, docName: String, onDismiss: () -> Unit,
    onApply: (format: Int, pos: Int, start: Int, skip: Boolean, header: String, footer: String, size: Float, only: ((Int) -> Boolean)?) -> Unit,
) {
    val c = LocalSignum.current
    var fmt by remember { mutableIntStateOf(Prefs.pageNumFormat.coerceIn(0, 3)) }
    var pos by remember { mutableIntStateOf(Prefs.pageNumPos.coerceIn(0, 5)) }
    var sizeStep by remember { mutableIntStateOf(1) }
    var more by remember { mutableStateOf(false) }
    var start by remember { mutableIntStateOf(1) }
    var skip by remember { mutableStateOf(false) }
    var which by remember { mutableIntStateOf(0) }   // 0 all, 1 even, 2 odd, 3 from–to
    var from by remember { mutableStateOf("1") }
    var to by remember { mutableStateOf(total.toString()) }
    var header by remember { mutableStateOf("") }
    var footer by remember { mutableStateOf("") }
    val pageWord = stringResource(R.string.pn_page); val ofWord = stringResource(R.string.pn_of)
    val today = remember { java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date()) }
    val a = (from.toIntOrNull() ?: 1) - 1; val b = (to.toIntOrNull() ?: total) - 1
    val only: ((Int) -> Boolean)? = when (which) {
        1 -> { i -> (i + 1) % 2 == 0 }
        2 -> { i -> (i + 1) % 2 == 1 }
        3 -> { i -> i in a..b }
        else -> null
    }
    val numbered = (0 until total).count { i -> (only?.invoke(i) ?: true) && !(skip && i == 0) }
    val size = listOf(8f, 10f, 13f)[sizeStep]
    val sample = PdfExtra.pageLabel(fmt, start, total + start - 1 - (if (skip) 1 else 0), pageWord, ofWord)

    SignumDialog(stringResource(R.string.t_page_numbers), onDismiss, dismissLabel = null, titled = false, foot = {
        V2Go(if (numbered == 1) stringResource(R.string.t_page_numbers) + " · " + androidx.compose.ui.res.pluralStringResource(R.plurals.p159_pages, 1, 1) else stringResource(R.string.pn_go, numbered), Icons.Outlined.FormatListNumbered, Modifier.testTag("pn_go"), enabled = numbered > 0) {
            onApply(fmt, pos, start, skip, header, footer, size, only)
        }
    }) {
        V2Header(Icons.Outlined.FormatListNumbered, stringResource(R.string.t_page_numbers), stringResource(R.string.pn_explain))
        // the drawn page: header text, sample lines, 6 position circles — the chosen one shows the real number
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(170.dp).aspectRatio(0.707f).clip(RoundedCornerShape(8.dp)).background(Color.White)
                .border(1.5.dp, V2.Gold.copy(alpha = .6f), RoundedCornerShape(8.dp)).testTag("pn_page")) {
                Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 34.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (header.isNotBlank()) Text(header, color = Color(0xFF555555), fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterHorizontally))
                    repeat(7) { r -> Box(Modifier.fillMaxWidth(if (r % 3 == 2) .6f else 1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFDDDDDD))) }
                    if (footer.isNotBlank()) { Spacer(Modifier.weight(1f)); Text(footer, color = Color(0xFF555555), fontSize = 8.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.CenterHorizontally)) }
                }
                (0..5).forEach { p ->
                    val align = listOf(Alignment.TopStart, Alignment.TopCenter, Alignment.TopEnd, Alignment.BottomStart, Alignment.BottomCenter, Alignment.BottomEnd)[p]
                    val chosen = p == pos
                    Box(Modifier.align(align).padding(6.dp).clip(RoundedCornerShape(50)).clickable { pos = p }.testTag("pn_pos_$p")
                        .then(if (chosen) Modifier.background(V2.Gold).padding(horizontal = 7.dp, vertical = 3.dp)
                              else Modifier.size(24.dp).border(2.dp, V2.Gold.copy(alpha = .7f), CircleShape)),
                        contentAlignment = Alignment.Center) {
                        if (chosen) Text(sample, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = (7 + sizeStep * 2).sp, maxLines = 1)
                    }
                }
            }
        }
        Text(stringResource(listOf(R.string.pn_pos_0, R.string.pn_pos_1, R.string.pn_pos_2, R.string.pn_pos_3, R.string.pn_pos_4, R.string.pn_pos_5)[pos]),
            color = V2.Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.align(Alignment.CenterHorizontally))

        V2Label(stringResource(R.string.palette_format))
        val subs = listOf(R.string.pn_fmt_num, R.string.pn_fmt_total, R.string.pn_fmt_words, R.string.pn_fmt_dash)
        listOf(0..1, 2..3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { f -> V2Tile(PdfExtra.pageLabel(f, 1, total, pageWord, ofWord), stringResource(subs[f]), fmt == f, Modifier.weight(1f).testTag("pn_fmt_$f")) { fmt = f } }
            }
        }
        V2Label(stringResource(R.string.pn_size))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(R.string.pn_size_s, R.string.pn_size_m, R.string.pn_size_l).forEachIndexed { i, l ->
                V2Tile(stringResource(l), null, sizeStep == i, Modifier.weight(1f)) { sizeStep = i }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2).clickable { more = !more }
            .padding(horizontal = 14.dp, vertical = 12.dp).testTag("pn_more"), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.pn_more), color = c.text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(if (more) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = V2.Gold)
        }
        if (more) {
            SwitchRow(stringResource(R.string.pn_skip_first), null, skip) { skip = it }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.pn_start), color = c.text, modifier = Modifier.weight(1f))
                Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface2).clickable { if (start > 1) start-- }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Remove, null, tint = V2.Gold) }
                Text(start.toString(), color = c.text, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 14.dp))
                Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface2).clickable { if (start < 9999) start++ }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Add, null, tint = V2.Gold) }
            }
            V2Label(stringResource(R.string.pn_which))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                V2Chip(stringResource(R.string.scope_all), which == 0) { which = 0 }
                V2Chip(stringResource(R.string.print_even), which == 1) { which = 1 }
                V2Chip(stringResource(R.string.print_odd), which == 2) { which = 2 }
                V2Chip(stringResource(R.string.scope_range), which == 3) { which = 3 }
            }
            if (which == 3) Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                STextField(from, { from = it.filter(Char::isDigit).take(4) }, stringResource(R.string.scope_from), Modifier.weight(1f))
                STextField(to, { to = it.filter(Char::isDigit).take(4) }, stringResource(R.string.scope_to), Modifier.weight(1f))
            }
            val quick = listOfNotNull(docName.takeIf { it.isNotBlank() } to R.string.pn_quick_name, today to R.string.pn_quick_date,
                Prefs.profileName.takeIf { it.isNotBlank() }?.let { it to R.string.pn_quick_me })
                .filter { it.first != null }.map { it.first!! to it.second }
            listOf(true, false).forEach { top ->
                STextField(if (top) header else footer, { if (top) header = it else footer = it },
                    stringResource(if (top) R.string.pn_header else R.string.pn_footer), Modifier.fillMaxWidth().padding(top = 8.dp))
                FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quick.forEach { (value, label) -> V2Chip(stringResource(label), false) { if (top) header = value else footer = value } }
                }
            }
        }
    }
}
