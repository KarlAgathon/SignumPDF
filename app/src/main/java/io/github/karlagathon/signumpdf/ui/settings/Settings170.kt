package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.update.UpdateBadge

/** one setting: [section] is what SettingsScreen opens (and the test tag), [name] one word, [hint] what it is for */
private class Entry170(val section: Int, val name: Int, val hint: Int, val icon: ImageVector)

private val ME = listOf(
    Entry170(R.string.profile, R.string.profile, R.string.s170_h_profile, Icons.Outlined.Person),
    Entry170(R.string.t_my_data, R.string.s170_data, R.string.s170_h_data, Icons.Outlined.Badge),
    Entry170(R.string.my_signatures, R.string.s170_signatures, R.string.certs, Icons.Outlined.Draw))
private val APP = listOf(
    Entry170(R.string.appearance, R.string.appearance, R.string.s170_h_appearance, Icons.Outlined.Palette),
    Entry170(R.string.nav_scan, R.string.d158_scanning, R.string.s170_h_scanning, Icons.Outlined.DocumentScanner),
    Entry170(R.string.t_edit, R.string.s170_saving, R.string.s170_h_saving, Icons.Outlined.SaveAlt),
    Entry170(R.string.ai_summary, R.string.s170_summary, R.string.translate, Icons.Outlined.Translate),
    Entry170(R.string.t_print, R.string.s170_printing, R.string.s170_h_printing, Icons.Outlined.Print),
    Entry170(R.string.default_pdf_title, R.string.s170_default, R.string.s170_h_default, Icons.Outlined.PictureAsPdf))
private val SECURITY = listOf(
    Entry170(R.string.security, R.string.security, R.string.privacy, Icons.Outlined.Lock),
    Entry170(R.string.backup, R.string.backup, R.string.s170_h_backup, Icons.Outlined.Unarchive))
private val SYSTEM = listOf(
    Entry170(R.string.updates_title, R.string.updates_title, R.string.s170_h_updates, Icons.Outlined.Sync),
    Entry170(R.string.diag_title, R.string.s170_diagnostics, R.string.s170_h_diagnostics, Icons.Outlined.MonitorHeart),
    Entry170(R.string.about, R.string.about, R.string.s170_h_about, Icons.Outlined.Info))

@Composable
internal fun Settings170(modifier: Modifier, scroll: ScrollState, update: Boolean, open: (Int) -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val font = LocalDensity.current.fontScale
        // lying down (and enough room for it): columns of three up to the bottom edge, the group of two last
        if (maxWidth > maxHeight && maxWidth >= 640.dp && maxHeight >= 270.dp && font <= 1.15f) {
            val big = maxHeight >= 520.dp
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(if (big) 14.dp else 8.dp)) {
                listOf(Triple(R.string.s170_me, listOf(ME), big), Triple(R.string.settings_group_app, APP.chunked(3), big),
                    Triple(R.string.s170_system, listOf(SYSTEM), big), Triple(R.string.security, listOf(SECURITY), big)).forEach { (title, columns, _) ->
                    Column(Modifier.weight(columns.size.toFloat()).fillMaxHeight()) {
                        Header170(stringResource(title))
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (big) 14.dp else 8.dp)) {
                            columns.forEach { column ->
                                Card170(Modifier.weight(1f).fillMaxHeight()) {
                                    column.forEachIndexed { i, e ->
                                        if (i > 0) HorizontalDivider(color = LocalSignum.current.separator)
                                        Tall170(e, big, update, Modifier.weight(1f)) { open(e.section) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val two = font <= 1.2f && maxWidth >= 340.dp
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = Dims.margin, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(R.string.s170_me to ME, R.string.settings_group_app to APP, R.string.security to SECURITY, R.string.s170_system to SYSTEM).forEach { (title, entries) ->
                    Header170(stringResource(title))
                    Card170(Modifier.fillMaxWidth()) {
                        entries.chunked(if (two) 2 else 1).forEachIndexed { i, line ->
                            if (i > 0) HorizontalDivider(color = LocalSignum.current.separator)
                            Row(Modifier.fillMaxWidth()) {
                                line.forEach { e -> Wide170(e, update, Modifier.weight(1f)) { open(e.section) } }
                                if (two && line.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun Header170(title: String) {
    val c = LocalSignum.current
    Text(title.uppercase(), color = c.accent, fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, maxLines = 1,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp))
}

@Composable
private fun Card170(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.clip(shape).background(c.surface).border(1.dp, c.cardOutline, shape), content = content)
}

@Composable
private fun Icon170(e: Entry170, size: Dp, update: Boolean) {
    val c = LocalSignum.current
    Box {
        Icon(e.icon, null, tint = c.accent, modifier = Modifier.size(size))
        if (update && e.section == R.string.updates_title) Box(Modifier.align(Alignment.TopEnd)) { UpdateBadge() }
    }
}

/** standing: picture, then the name and what it is for */
@Composable
private fun Wide170(e: Entry170, update: Boolean, modifier: Modifier, run: () -> Unit) {
    val c = LocalSignum.current
    Row(modifier.clickable(role = Role.Button, onClick = run).testTag("settings_section_${e.section}").heightIn(min = 58.dp).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon170(e, 26.dp, update)
        Column(Modifier.weight(1f)) {
            AdaptiveLabel(stringResource(e.name), c.text, Modifier.align(Alignment.Start), maxSp = 14f, minSp = 10f, lines = 2)
            Text(stringResource(e.hint), color = c.muted, fontSize = 11.5.sp, lineHeight = 14.sp)
        }
    }
}

/** lying down: a tall field, the picture grows with the room there is */
@Composable
private fun Tall170(e: Entry170, big: Boolean, update: Boolean, modifier: Modifier, run: () -> Unit) {
    val c = LocalSignum.current
    BoxWithConstraints(modifier.fillMaxWidth().clickable(role = Role.Button, onClick = run).testTag("settings_section_${e.section}").padding(4.dp), contentAlignment = Alignment.Center) {
        val icon = if (big) (maxHeight * .34f).coerceIn(48.dp, 84.dp) else (maxHeight * .36f).coerceIn(22.dp, 40.dp)
        val hint = maxHeight >= 78.dp
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (big) 8.dp else 2.dp)) {
            Icon170(e, icon, update)
            AdaptiveLabel(stringResource(e.name), c.text, Modifier.fillMaxWidth(), maxSp = if (big) 21f else 14f, minSp = 9f, lines = 2)
            if (hint) Text(stringResource(e.hint), color = c.muted, fontSize = if (big) 16.sp else 11.sp, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}
