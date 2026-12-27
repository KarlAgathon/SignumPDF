package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.GoldRing
import io.github.karlagathon.signumpdf.ui.components.TileGroup
import io.github.karlagathon.signumpdf.ui.components.TilePages
import io.github.karlagathon.signumpdf.ui.components.goldTile
import io.github.karlagathon.signumpdf.ui.components.tileScale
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
    // 1.8.0 (owner 27.12.2026: "I open Saving and it shows things that have nothing to do with saving"): two tiles, each with its own page
    Entry170(R.string.t_edit, R.string.t_edit, R.string.ed_format, Icons.Outlined.Edit),
    Entry170(R.string.s170_saving, R.string.s170_saving, R.string.s170_h_saving, Icons.Outlined.SaveAlt),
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
    val groups = listOf(R.string.s170_me to ME, R.string.settings_group_app to APP, R.string.security to SECURITY, R.string.s170_system to SYSTEM)
        .map { (title, entries) -> TileGroup(stringResource(title), entries) }
    val font = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // 1.7.2 (approved 25.12.2026): the same big tile everywhere; how many stand in a row depends on the screen
        val land = maxWidth > maxHeight
        val columns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            maxWidth / font < 250.dp -> 1
            land -> 3
            else -> 2
        }
        val grow = 1f + (font - 1f).coerceAtLeast(0f) * .5f
        TilePages(groups, columns, { room, cell ->
            val wanted = if (land && maxHeight < 520.dp) ((room - 70.dp) / 2).coerceIn(108.dp, 160.dp) else (cell * .9f).coerceIn(140.dp, 190.dp)
            wanted * grow
        }, scroll) { e, height, m -> Tile170(e, height, update, m) { open(e.section) } }
    }
}

/** picture, name (one line), what it is for; the last is left out rather than cut where there is no room */
@Composable
private fun Tile170(e: Entry170, height: Dp, update: Boolean, modifier: Modifier, run: () -> Unit) {
    val c = LocalSignum.current
    val s = tileScale(height)
    val font = LocalDensity.current.fontScale
    // on a low tile (phone lying down) the ring gives way to the words
    val ring = minOf(62f * s, height.value * .44f)
    val hintLines = when {
        height.value >= ring + (24f * s + 36f * s) * font + 18f -> 2
        height.value >= ring + (24f * s + 18f * s) * font + 14f -> 1
        else -> 0
    }
    Column(modifier.goldTile(run).testTag("settings_section_${e.section}").padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box {
            GoldRing(e.icon, ring.dp)
            if (update && e.section == R.string.updates_title) Box(Modifier.align(Alignment.TopEnd)) { UpdateBadge() }
        }
        Spacer(Modifier.height((6f * s).dp))
        AdaptiveLabel(stringResource(e.name), c.text, Modifier.fillMaxWidth(), maxSp = 19f * s, minSp = 12f, lines = 1)
        if (hintLines > 0) Text(stringResource(e.hint), color = c.text2, fontSize = (15f * s).sp, lineHeight = (18f * s).sp, textAlign = TextAlign.Center,
            maxLines = hintLines, overflow = TextOverflow.Ellipsis)
    }
}
