package io.github.karlagathon.signumpdf.ui.workspace

import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.champagne
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** 1.5.2: champagne on dark, its deep variant on the light theme (readable text) */
private val G145: Color @androidx.compose.runtime.Composable get() = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.homeIcon
private val Line145 = Color(0xFF3C3624)

/** label of a format id for the "last used" chips */
private val formatLabels = mapOf(
    "pdf" to R.string.fmtt_pdf, "docx" to R.string.fmtt_word, "docx_exact" to R.string.fmtt_word_look, "xlsx" to R.string.fmtt_excel,
    "pptx" to R.string.fmtt_ppt, "pptx_exact" to R.string.fmtt_ppt_look, "txt" to R.string.fmtt_text,
    "jpg" to R.string.fmtt_jpg1, "png" to R.string.fmtt_png1, "zip_jpg" to R.string.fmtt_jpg, "zip_png" to R.string.fmtt_png,
)

/**
 * 1.4.5 item 42 (mockup "SIGNUM_1.4.5_Spremi_meni"): the Save button opens one calm sheet — a big gold Save, then
 * Save as, Convert, Export and Save as locked (item 14), then the last used formats as one-tap chips.
 */
@Composable
internal fun SaveSheet145(st: WsState, actions: DocActions, onClose: () -> Unit) {
    val c = LocalSignum.current
    val dirty = st.s.dirty || st.s.current.overlays.isNotEmpty()
    val noChanges = stringResource(R.string.b144_no_changes)
    BackHandler { onClose() }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(c.surface)
        .border(1.dp, Line145, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).padding(18.dp).testTag("save_sheet145")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.save), color = c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(if (st.s.dirty) R.string.s145_unsaved else R.string.s145_all_saved), color = c.text2, fontSize = 13.sp)
            }
            Box(Modifier.size(48.dp).clip(CircleShape).background(c.surface2).clickable(role = Role.Button) { onClose() }
                .testTag("save145_close"), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text) }
        }
        // the main action: save into this document
        Row(Modifier.fillMaxWidth().padding(top = 14.dp).heightIn(min = 76.dp).clip(RoundedCornerShape(22.dp))
            .champagne(dirty, c.surface2)
            .clickable(role = Role.Button) { onClose(); if (dirty) actions.saveChecked() else io.github.karlagathon.signumpdf.ui.App.toast(noChanges) }
            .padding(horizontal = 18.dp, vertical = 12.dp).testTag("save145_save"), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Save, null, tint = if (dirty) Color(0xFF18160E) else c.text2, modifier = Modifier.size(32.dp))
            Column(Modifier.padding(start = 14.dp)) {
                Text(stringResource(R.string.save), color = if (dirty) Color(0xFF18160E) else c.text2, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(if (dirty) R.string.s145_save_sub else R.string.b144_no_changes), color = if (dirty) Color(0xFF3C3214) else c.text2, fontSize = 13.sp)
            }
        }
        val tiles: List<Triple<ImageVector, Pair<Int, Int>, () -> Unit>> = listOf(
            Triple(Icons.Outlined.SaveAs, R.string.save_as to R.string.s145_save_as_sub) { onClose(); actions.saveAs() },
            Triple(Icons.Outlined.SwapHoriz, R.string.t_convert to R.string.s145_convert_sub) { onClose(); st.dialog = Dlg.SaveFormat },
            Triple(Icons.Outlined.FileUpload, R.string.export to R.string.s145_export_sub) { onClose(); st.dialog = Dlg.Export },
            Triple(Icons.Outlined.Lock, R.string.s145_save_locked to R.string.s145_save_locked_sub) { onClose(); actions.saveLocked() },
        )
        tiles.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (icon, text, run) ->
                    Column(Modifier.weight(1f).heightIn(min = 96.dp).clip(RoundedCornerShape(20.dp)).background(c.surface2)
                        .border(1.dp, Line145, RoundedCornerShape(20.dp)).clickable(role = Role.Button, onClick = run)
                        .padding(14.dp).testTag("save145_${text.first}")) {
                        Icon(icon, null, tint = G145, modifier = Modifier.size(28.dp))
                        Text(stringResource(text.first), color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        Text(stringResource(text.second), color = c.text2, fontSize = 12.sp, maxLines = 2)
                    }
                }
            }
        }
        val recent = listOfNotNull(Prefs.lastFormat("save_as"), Prefs.lastFormat("export")).distinct().filter { it in formatLabels }
        if (recent.isNotEmpty()) {
            Text(stringResource(R.string.s145_last_used).uppercase(), color = G145, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(recent) { id ->
                    Box(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2)
                        .clickable(role = Role.Button) { onClose(); actions.saveAsFormat(id) }.padding(horizontal = 16.dp)
                        .testTag("save145_recent_$id"), contentAlignment = Alignment.Center) {
                        Text(stringResource(formatLabels.getValue(id)), color = c.text, fontSize = 14.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** 1.4.5 item 23 — the unsaved-changes question in SIGNUM's style */
@Composable
internal fun UnsavedDialog145(name: String, onContinue: () -> Unit, onSave: () -> Unit, onSaveAs: () -> Unit, onDiscard: () -> Unit) {
    val c = LocalSignum.current
    // 1.5.9 (owner 23.12.2026): lying down the lower buttons were outside of the screen; there it is wide and low, and it always scrolls
    val low = io.github.karlagathon.signumpdf.ui.components.fit157().low
    androidx.compose.ui.window.Dialog(onContinue, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = !low)) {
        @Composable fun choice(icon: ImageVector, title: Int, sub: Int, bg: Color, fg: Color, subFg: Color, border: Color?, tag: String, modifier: Modifier, run: () -> Unit) {
            Row(modifier.padding(vertical = 5.dp).heightIn(min = 72.dp).clip(RoundedCornerShape(20.dp)).background(bg)
                .then(if (border != null) Modifier.border(1.dp, border, RoundedCornerShape(20.dp)) else Modifier)
                .clickable(role = Role.Button, onClick = run).padding(horizontal = 16.dp, vertical = 10.dp).testTag(tag),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = fg, modifier = Modifier.size(30.dp))
                Column(Modifier.padding(start = 14.dp)) {
                    Text(stringResource(title), color = fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(sub), color = subFg, fontSize = 13.sp)
                }
            }
        }
        val save: @Composable (Modifier) -> Unit = { choice(Icons.Outlined.Save, R.string.save, R.string.s145_save_sub, Champagne.Soft, Color(0xFF18160E), Color(0xFF3C3214), null, "unsaved145_save", it, onSave) }
        val saveAs: @Composable (Modifier) -> Unit = { choice(Icons.Outlined.SaveAs, R.string.save_as, R.string.s145_save_as_sub, c.surface2, c.text, c.text2, null, "unsaved145_save_as", it, onSaveAs) }
        val discard: @Composable (Modifier) -> Unit = { choice(Icons.Outlined.Delete, R.string.b144_discard_changes, R.string.u145_discard_sub, Color(0xFF2E1A1C), Color(0xFFE5484D),
            Color(0xFFC8787C), Color(0xFF6E282C), "unsaved145_discard", it, onDiscard) }
        val goOn: @Composable (Modifier) -> Unit = { Box(it.heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onContinue)
            .testTag("unsaved145_continue"), contentAlignment = Alignment.Center) { Text(stringResource(R.string.u145_continue), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center) } }
        val sign: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { Box(Modifier.size(it).clip(CircleShape).background(Color(0xFF3A3219)), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.EditNote, null, tint = Color(0xFFE2C98F), modifier = Modifier.size(it * .56f)) } }
        val shape = RoundedCornerShape(30.dp); val full = Modifier.fillMaxWidth()
        Column((if (low) Modifier.fillMaxWidth(.86f).padding(vertical = 8.dp) else full).clip(shape).background(c.surface).border(1.dp, Line145, shape)
            .verticalScroll(rememberScrollState()).padding(if (low) 16.dp else 20.dp).testTag("unsaved145"), horizontalAlignment = Alignment.CenterHorizontally) {
            if (low) {
                Row(full.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    sign(52.dp)
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(stringResource(R.string.unsaved_title), color = c.text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.u145_text, name), color = c.text2, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(full, horizontalArrangement = Arrangement.spacedBy(12.dp)) { save(Modifier.weight(1f)); saveAs(Modifier.weight(1f)) }
                Row(full, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { discard(Modifier.weight(1f)); goOn(Modifier.weight(1f)) }
            } else {
                sign(64.dp)
                Text(stringResource(R.string.unsaved_title), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                Text(stringResource(R.string.u145_text, name), color = c.text2, fontSize = 15.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
                save(full); saveAs(full)
                Box(full.padding(vertical = 8.dp).size(1.dp).background(Color(0xFF38383E)))
                discard(full); goOn(full)
            }
        }
    }
}
