package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.GoldRing
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.update.UpdateBadge
import kotlinx.coroutines.launch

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

/** Pure (tested) */
internal object More182 {
    /** how many settings are not wholly seen yet: [ends] = where each one ends in the list, [seen] = how far down the screen reaches */
    fun below(ends: Collection<Float>, seen: Float): Int = ends.count { it > seen + 1f }
    /** two columns only where a name still has room beside its picture */
    fun columns(width: Float, font: Float): Int = if (width >= 560f && width / font.coerceAtLeast(1f) >= 440f) 2 else 1
}

/** 1.8.2 (approved 28.12.2026, version B): one gold panel for each group, every setting a row that is touched over its whole width; what is still below is said in words */
@Composable
internal fun Settings170(modifier: Modifier, scroll: ScrollState, update: Boolean, open: (Int) -> Unit) {
    val c = LocalSignum.current; val scope = rememberCoroutineScope(); val font = LocalDensity.current.fontScale
    val me = R.string.s170_me to ME; val app = R.string.settings_group_app to APP; val safe = R.string.security to SECURITY; val system = R.string.s170_system to SYSTEM
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val two = More182.columns(maxWidth.value, font) == 2
        val sides = if (two) listOf(listOf(me, safe, system), listOf(app)) else listOf(listOf(me, app, safe, system))
        val whole = constraints.maxHeight; val low = maxHeight < 420.dp
        val ends = remember(two) { mutableStateMapOf<Int, Float>() }; val list = remember { arrayOfNulls<LayoutCoordinates>(1) }
        Column(Modifier.fillMaxSize()) {
            var room by remember { mutableIntStateOf(whole) }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val high = constraints.maxHeight; SideEffect { room = high }
                Row(Modifier.fillMaxSize().verticalScroll(scroll).onPlaced { list[0] = it }.padding(horizontal = Dims.margin).padding(bottom = 10.dp).testTag("settings182"), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    sides.forEach { groups -> Column(Modifier.weight(1f)) { groups.forEach { (title, entries) ->
                        Text(stringResource(title).uppercase(), color = if (c.dark) Color(0xFFC4A768) else c.accent, fontSize = 13.5.sp, lineHeight = 18.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 6.dp, top = 13.dp, bottom = 7.dp).semantics { heading() })
                        val shape = RoundedCornerShape(22.dp)
                        Column(Modifier.fillMaxWidth().clip(shape).background(if (c.dark) Brush.verticalGradient(listOf(Color(0xFF1B1A17), Color(0xFF141413))) else SolidColor(c.surface))
                            .border(1.5.dp, if (c.dark) Brush.linearGradient(0f to Color(0xFFF7DFA0), .35f to Color(0xFF8A6A2C), .65f to Color(0xFF3B3220), 1f to Color(0xFFC9A464)) else SolidColor(c.accent), shape)) {
                            entries.forEachIndexed { i, e ->
                                // the thin line begins at the words, not at the picture
                                if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 74.dp, end = 14.dp).height(1.dp).background(if (c.dark) Color(0xFF2E2B23) else c.separator))
                                Line182(e, update, Modifier.onGloballyPositioned { at -> list[0]?.takeIf { it.isAttached && at.isAttached }?.let { l ->
                                    val y = l.localPositionOf(at, Offset(0f, at.size.height.toFloat())).y; if (ends[e.section] != y) ends[e.section] = y } }) { open(e.section) }
                            }
                        }
                    } } }
                }
                // what goes on below fades out
                if (scroll.canScrollForward) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(30.dp).background(Brush.verticalGradient(listOf(c.background.copy(alpha = 0f), c.background))))
            }
            // the button has a strip of its own, so it never lies on a row; no strip where everything is seen at once
            val strip by remember(whole) { derivedStateOf { scroll.maxValue in 1 until Int.MAX_VALUE && scroll.maxValue + room > whole } }
            val left by remember(ends) { derivedStateOf { if (scroll.canScrollForward) More182.below(ends.values, (scroll.value + room).toFloat()) else 0 } }
            if (strip) Box(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = if (low) 4.dp else 10.dp), contentAlignment = Alignment.Center) {
                val shape = RoundedCornerShape(24.dp); val gold = if (c.dark) Color(0xFFF0DDAE) else c.accent
                Row(Modifier.heightIn(min = if (low) 38.dp else 46.dp).clip(shape).background(if (c.dark) Color(0xFF26241D) else c.surface).border(1.dp, if (c.dark) Color(0xFFA88F5B) else c.accent, shape)
                    .clickable(role = Role.Button) { scope.launch { if (left > 0) scroll.animateScrollBy(room * .8f) else scroll.animateScrollTo(0) } }.testTag("settings182_more").padding(start = 20.dp, end = 13.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (left > 0) pluralStringResource(R.plurals.s182_more, left, left) else stringResource(R.string.s182_top), color = gold, fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Icon(if (left > 0) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess, null, tint = gold, modifier = Modifier.padding(start = 5.dp).size(24.dp))
                }
            }
        }
    }
}

/** picture, name, what it is for, and an arrow */
@Composable
private fun Line182(e: Entry170, update: Boolean, modifier: Modifier, run: () -> Unit) {
    val c = LocalSignum.current
    Row(modifier.fillMaxWidth().clickable(role = Role.Button, onClick = run).testTag("settings_section_${e.section}").heightIn(min = 67.dp).padding(start = 14.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box { GoldRing(e.icon, 46.dp); if (update && e.section == R.string.updates_title) Box(Modifier.align(Alignment.TopEnd)) { UpdateBadge() } }
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
            Text(stringResource(e.name), color = c.text, fontSize = 18.5.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(stringResource(e.hint), color = c.text2, fontSize = 14.5.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = if (c.dark) Color(0xFFC9A464) else c.accent, modifier = Modifier.size(26.dp))
    }
}
