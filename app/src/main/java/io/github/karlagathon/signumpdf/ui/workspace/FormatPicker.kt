package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.V2Go
import io.github.karlagathon.signumpdf.ui.components.V2Label
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** One output format: a coloured file badge, a name and what it is good for. */
internal data class OutFormat(val id: String, val badge: String, val color: Long, val label: Int, val sub: Int, val action: () -> Unit)

/**
 * 1.4.0 (owner 15.12.2026, mockup "SIGNUM Spremi kao formati"): the save-as / convert list is no longer a column of
 * text buttons — formats are coloured tiles in two groups, the gold button names the choice.
 */
@Composable
internal fun FormatPicker(docs: List<OutFormat>, images: List<OutFormat>) {
    var chosen by rememberSaveable { mutableStateOf(docs.firstOrNull()?.id ?: images.firstOrNull()?.id ?: "") }
    val all = docs + images
    val pick = all.firstOrNull { it.id == chosen } ?: all.firstOrNull() ?: return
    if (docs.isNotEmpty()) { V2Label(stringResource(R.string.fmt_group_docs)); FormatGrid(docs, chosen) { chosen = it } }
    if (images.isNotEmpty()) { V2Label(stringResource(R.string.fmt_group_images)); FormatGrid(images, chosen) { chosen = it } }
    Spacer(Modifier.size(14.dp))
    V2Go(stringResource(R.string.fmt_save_as, stringResource(pick.label)), Icons.Outlined.FileDownload, Modifier.testTag("fmt_go")) { pick.action() }
}

@Composable
private fun FormatGrid(list: List<OutFormat>, chosen: String, onPick: (String) -> Unit) {
    list.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { f -> FormatTile(f, f.id == chosen, Modifier.weight(1f)) { onPick(f.id) } }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun FormatTile(f: OutFormat, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(16.dp)
    val col = Color(f.color)
    Column(modifier.clip(shape).background(if (on) c.accent.copy(alpha = .12f) else col.copy(alpha = .10f))
        .border(1.5.dp, if (on) c.accent else Color.Transparent, shape).semantics { selected = on }
        .clickable(role = Role.RadioButton, onClick = onClick).testTag("fmt_${f.id}").heightIn(min = 96.dp).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(width = 40.dp, height = 48.dp).clip(RoundedCornerShape(6.dp)).background(Color.White), contentAlignment = Alignment.BottomCenter) {
            Text(f.badge, color = Color.White, fontWeight = FontWeight.Black, fontSize = 10.sp,
                modifier = Modifier.padding(bottom = 5.dp).clip(RoundedCornerShape(3.dp)).background(col).padding(horizontal = 3.dp, vertical = 1.dp))
        }
        Spacer(Modifier.size(6.dp))
        AdaptiveLabel(stringResource(f.label), if (on) io.github.karlagathon.signumpdf.ui.components.V2.Gold else c.text, maxSp = 13.5f, minSp = 10f)
        Text(stringResource(f.sub), color = c.muted, fontSize = 10.5.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** a row of formats (1.4.5 item 26) */
internal data class FormatGroup(val title: Int, val formats: List<OutFormat>)

/**
 * 1.4.5 item 26 (owner 20.12.2026, mockup "SIGNUM_1.4.5_Spremi_kao_footer"): the Save / Convert / Export sheet.
 * The formats sit in category rows that scroll left / right without an end; the chosen format and the gold button
 * are pinned at the bottom and always visible — nothing has to be scrolled to reach Save.
 */
@Composable
internal fun FormatSheet145(title: String, groups: List<FormatGroup>, memoryKey: String, onDismiss: () -> Unit,
                            extra: (@Composable () -> Unit)? = null) {
    val c = LocalSignum.current
    val all = groups.flatMap { it.formats }
    if (all.isEmpty()) return
    var chosen by rememberSaveable { mutableStateOf(io.github.karlagathon.signumpdf.data.Prefs.lastFormat(memoryKey)
        ?.takeIf { id -> all.any { it.id == id } } ?: all.first().id) }
    val pick = all.firstOrNull { it.id == chosen } ?: all.first()
    androidx.compose.ui.window.Dialog(onDismiss, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).clip(RoundedCornerShape(28.dp))
            .background(c.surface).border(1.dp, Color(0xFF3C3624), RoundedCornerShape(28.dp)).testTag("fmt_sheet145")) {
            Text(title, color = c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 18.dp, end = 20.dp))
            Text(stringResource(R.string.f145_pick_hint), color = c.text2, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp))
            Column(Modifier.weight(1f, fill = false).androidxVerticalScroll()) {
                groups.forEach { g ->
                    if (g.formats.isEmpty()) return@forEach
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(g.title).uppercase(), color = Color(0xFFD4AF37), fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                        if (g.formats.size > 2) Text("← " + stringResource(R.string.f145_scroll) + " →", color = c.text2, fontSize = 12.sp)
                    }
                    InfiniteFormatRow(g.formats, chosen) { chosen = it }
                }
                extra?.let { Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { it() } }
            }
            // pinned footer
            Box(Modifier.fillMaxWidth().size(1.dp).background(Color(0xFF3C3C42)))
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(stringResource(R.string.f145_chosen) + " " + stringResource(pick.label) + " · " + stringResource(pick.sub),
                    color = c.text, fontSize = 14.sp, maxLines = 2)
                Spacer(Modifier.size(10.dp))
                V2Go(stringResource(R.string.fmt_save_as, stringResource(pick.label)), Icons.Outlined.FileDownload, Modifier.testTag("fmt_go")) {
                    io.github.karlagathon.signumpdf.data.Prefs.setLastFormat(memoryKey, pick.id)
                    pick.action()
                }
                Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { onDismiss() }
                    .testTag("fmt_cancel"), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.cancel), color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun Modifier.androidxVerticalScroll(): Modifier =
    this.verticalScroll(androidx.compose.foundation.rememberScrollState())

/** endless left / right: the list repeats, starting on a multiple of its size so the first tile is the first format */
@Composable
private fun InfiniteFormatRow(list: List<OutFormat>, chosen: String, onPick: (String) -> Unit) {
    val n = list.size
    val loop = n > 2
    val start = if (loop) (Int.MAX_VALUE / 2).let { it - it % n } else 0
    val state = androidx.compose.foundation.lazy.rememberLazyListState(start)
    androidx.compose.foundation.lazy.LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp)) {
        items(if (loop) Int.MAX_VALUE else n) { i ->
            val f = list[i % n]
            FormatTile(f, f.id == chosen, Modifier.width(132.dp)) { onPick(f.id) }
        }
    }
}
