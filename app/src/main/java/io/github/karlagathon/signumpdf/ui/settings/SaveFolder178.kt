package io.github.karlagathon.signumpdf.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.io.Place166
import io.github.karlagathon.signumpdf.io.SavePlace178
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.scan.Switch160
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** the place that counts now; a folder that is gone and cannot be made again counts as Documents, exactly as when saving */
private fun placeNow178(ctx: android.content.Context) = Prefs.saveTree166.let { if (SavePlace178.way(ctx, it, false, null).lost) SavePlace178.DOCUMENTS else it }
private fun base178(ctx: android.content.Context, place: String): List<String> = when {
    !SavePlace178.chosen(place) -> SavePlace178.own(place, false, null)
    else -> Place166.of(ctx, Uri.parse(place)).let { a -> a.folders.ifEmpty { listOfNotNull(a.provider) } }
}

/** the line below "Save folder": Documents › Signum */
@Composable
internal fun placeName178(): String { val ctx = LocalContext.current; val place = placeNow178(ctx); val sorted = Prefs.saveSort178
    return remember(place, sorted) { val b = base178(ctx, place); (b + SavePlace178.below(b, sorted, null).dropLast(1)).joinToString(" › ") }.ifEmpty { stringResource(R.string.save178_other) } }

/** 1.7.8 (owner 26.12.2026, mockups "Save-folder" 2 and 3): the place, sorting on or off, and what comes out of it */
@Composable
internal fun SaveFolder178() {
    val c = LocalSignum.current; val ctx = LocalContext.current
    var place by remember { mutableStateOf(placeNow178(ctx)) }; var sorted by remember { mutableStateOf(Prefs.saveSort178) }
    // the switch stays as it is seen when only the place is changed
    fun set(p: String) { Prefs.saveSort178 = sorted; Prefs.saveTree166 = p; place = p }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) runCatching {
            ctx.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION); set(tree.toString())
        }.onFailure { App.fail(it) }
    }
    val base = remember(place) { base178(ctx, place) }; val own = SavePlace178.chosen(place)
    val where: @Composable () -> Unit = {
        Head178(stringResource(R.string.save178_where))
        Box178 {
            val phone = stringResource(R.string.n166_phone)
            Line178(Icons.Outlined.Folder, "Documents", phone, "save178_documents", place == SavePlace178.DOCUMENTS) { set(SavePlace178.DOCUMENTS) }
            Rule178(); Line178(Icons.Outlined.Download, "Downloads", phone, "save178_downloads", place == SavePlace178.DOWNLOADS) { set(SavePlace178.DOWNLOADS) }
            Rule178(); Line178(Icons.Outlined.CreateNewFolder, stringResource(R.string.save178_other), if (own) base.joinToString(" › ") else stringResource(R.string.save178_other_sub), "save178_other", own, more = true) { runCatching { pick.launch(SavePlace178.start(place)) }.onFailure { App.fail(it) } }
        }
        Head178(stringResource(R.string.save178_order))
        Box178 {
            Row(Modifier.fillMaxWidth().clickable(role = Role.Switch) { sorted = !sorted; Prefs.saveSort178 = sorted }.semantics { selected = sorted }.heightIn(min = 60.dp).padding(horizontal = 15.dp, vertical = 11.dp).testTag("save178_sort"), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.FilterList, null, tint = c.homeIcon, modifier = Modifier.size(25.dp))
                Column(Modifier.weight(1f).padding(horizontal = 13.dp)) { Text(stringResource(R.string.save178_sort), color = c.text, fontSize = 17.sp)
                    Text(stringResource(if (sorted) R.string.save178_sort_on else R.string.save178_sort_off), color = c.text2, fontSize = 14.sp, lineHeight = 18.sp) }
                Switch160(sorted)
            }
        }
    }
    val preview: @Composable () -> Unit = {
        Head178(stringResource(R.string.save178_preview))
        Box178 { Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("save178_preview")) {
            @Composable fun f(name: String, deep: Int, gold: Boolean = false, icon: ImageVector = Icons.Outlined.Folder) = Row(Modifier.fillMaxWidth().padding(start = (deep * 26).dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = c.homeIcon, modifier = Modifier.size(20.dp)); Text(name, color = if (gold) c.homeIcon else c.text, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = if (gold) FontWeight.SemiBold else FontWeight.Normal, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp)) }
            val top = base.lastOrNull() ?: stringResource(R.string.save178_other)
            f(top, 0, true)
            if (sorted) { val inside = !top.equals(SavePlace178.HOME, ignoreCase = true); if (inside) f(SavePlace178.HOME, 1, true); SavePlace178.KINDS.forEach { f(it, if (inside) 2 else 1) } }
            else f(java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date()) + ".pdf", 1, icon = Icons.Outlined.Description)
        } }
    }
    if (fit157().lying) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) { Column(Modifier.weight(1.15f)) { where() }; Column(Modifier.weight(1f)) { preview() } }
    else Column(Modifier.fillMaxWidth()) { where(); preview() }
}

@Composable private fun Head178(t: String) = Text(t, color = LocalSignum.current.text2, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 3.dp, top = 14.dp, bottom = 9.dp))
@Composable private fun Rule178() = Box(Modifier.fillMaxWidth().height(1.dp).background(LocalSignum.current.separator))
@Composable private fun Box178(content: @Composable () -> Unit) { val c = LocalSignum.current; val s = RoundedCornerShape(20.dp); Column(Modifier.fillMaxWidth().clip(s).background(c.surface).border(1.dp, c.cardOutline, s)) { content() } }

@Composable
private fun Line178(icon: ImageVector, title: String, sub: String, tag: String, on: Boolean, more: Boolean = false, onClick: () -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().background(if (on) c.homeIcon.copy(alpha = .14f) else Color.Transparent).clickable(role = Role.RadioButton, onClick = onClick).semantics { selected = on }.heightIn(min = 60.dp).padding(horizontal = 15.dp, vertical = 11.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = c.homeIcon, modifier = Modifier.size(25.dp))
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) { Text(title, color = if (on) c.homeIcon else c.text, fontSize = 17.sp); Text(sub, color = c.text2, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        if (on) Icon(Icons.Outlined.Check, null, tint = c.homeIcon, modifier = Modifier.size(23.dp)) else if (more) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = c.muted, modifier = Modifier.size(24.dp))
    }
}
