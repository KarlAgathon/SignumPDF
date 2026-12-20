package io.github.karlagathon.signumpdf.ui.workspace

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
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

private val G = Color(0xFFD4AF37)

/**
 * 1.4.5 item 17 (owner, mockup "Customize Toolbar"; "sve neka budu moguće mijenjati"): the main bar and the Edit /
 * Insert lists — each entry on / off and moved up / down; remembered for good; "Back to default" per list.
 */
@Composable
internal fun CustomizeBars145(edit: List<Item144>, insert: List<Item144>, onClose: () -> Unit) {
    val c = LocalSignum.current
    var tab by remember { mutableIntStateOf(0) }
    BackHandler { onClose() }
    val mainLabels: Map<String, Pair<Int, ImageVector>> = mapOf(
        "edit" to (R.string.document_edit to Icons.Outlined.Edit), "insert" to (R.string.insert to Icons.Outlined.AddCircleOutline),
        "share" to (R.string.share to Icons.Outlined.Share), "save" to (R.string.save to Icons.Outlined.Save),
        "print" to (R.string.t_print to Icons.Outlined.Print), "more" to (R.string.more to Icons.Outlined.MoreHoriz),
    )
    val key = listOf("main", "edit", "insert")[tab]
    val defaults = when (tab) { 0 -> MAIN145; 1 -> edit.map { it.key }; else -> insert.map { it.key } }
    @Suppress("UNUSED_VARIABLE") val rev = Prefs.barRevision145
    var layout by remember(key, rev) { mutableStateOf(Prefs.barLayout145(key, defaults)) }
    fun store(next: List<Pair<String, Boolean>>) { layout = next; Prefs.setBarLayout145(key, next) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(c.surface)
        .border(1.dp, Color(0xFF3C3624), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).padding(16.dp).testTag("customize145")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.t145_customize), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Box(Modifier.size(48.dp).clip(CircleShape).background(c.surface2).clickable(role = Role.Button) { onClose() },
                contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text) }
        }
        // tabs: selected = full gold, black text (owner, item 40)
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(24.dp)).background(c.surface2).padding(4.dp)) {
            listOf(R.string.t145_tab_main, R.string.document_edit, R.string.insert).forEachIndexed { i, l ->
                Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(20.dp)).background(if (tab == i) G else Color.Transparent)
                    .clickable(role = Role.Tab) { tab = i }.testTag("customize145_tab_$i"), contentAlignment = Alignment.Center) {
                    Text(stringResource(l), color = if (tab == i) Color(0xFF141414) else c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        Column(Modifier.weight(1f, fill = false).heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            layout.forEachIndexed { i, (id, on) ->
                val item = (if (tab == 1) edit else insert).firstOrNull { it.key == id }
                val label = if (tab == 0) mainLabels[id]?.let { stringResource(it.first) } ?: id else item?.label ?: id
                val icon = if (tab == 0) mainLabels[id]?.second else item?.icon
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).background(c.surface2)
                    .padding(horizontal = 10.dp).testTag("customize145_row_$id"), verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) Icon(icon, null, tint = if (on) G else c.text2, modifier = Modifier.size(24.dp))
                    Text(label, color = if (on) c.text else c.text2, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 12.dp))
                    Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = i > 0, role = Role.Button) {
                        store(layout.toMutableList().apply { add(i - 1, removeAt(i)) }) }.testTag("customize145_up_$id"), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.move_up), tint = if (i > 0) c.text else c.muted)
                    }
                    Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = i < layout.lastIndex, role = Role.Button) {
                        store(layout.toMutableList().apply { add(i + 1, removeAt(i)) }) }.testTag("customize145_down_$id"), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.move_down), tint = if (i < layout.lastIndex) c.text else c.muted)
                    }
                    Box(Modifier.size(34.dp).clip(CircleShape).background(if (on) G else Color.Transparent)
                        .border(2.dp, if (on) G else c.text2, CircleShape)
                        .clickable(role = Role.Checkbox) { store(layout.map { if (it.first == id) id to !on else it }) }
                        .testTag("customize145_on_$id"), contentAlignment = Alignment.Center) {
                        if (on) Icon(Icons.Outlined.Check, null, tint = Color(0xFF141414), modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        Text(stringResource(R.string.t145_hint), color = c.text2, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, Color(0xFF3C3624), RoundedCornerShape(16.dp))
                .clickable(role = Role.Button) { Prefs.setBarLayout145(key, null); layout = Prefs.barLayout145(key, defaults) }
                .testTag("customize145_reset"), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.t145_reset), color = c.text, fontSize = 15.sp, maxLines = 1)
            }
            Box(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(G)
                .clickable(role = Role.Button) { onClose() }.testTag("customize145_done"), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.done), color = Color(0xFF141414), fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}
