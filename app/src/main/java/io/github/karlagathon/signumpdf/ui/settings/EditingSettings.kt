package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.DocumentFonts
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.components.goldTopLine
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.workspace.NewTextStyle
import io.github.karlagathon.signumpdf.ui.workspace.PaletteRow
import io.github.karlagathon.signumpdf.ui.workspace.documentTypeface
import kotlin.math.roundToInt

private val Gold = Color(0xFFC7AA72)

/** font groups for the Fonts screen (sketch 1.4.4 "Fontovi") */
internal enum class FontGroup(val label: Int) { ALL(R.string.fg_all), SANS(R.string.fg_sans), SERIF(R.string.fg_serif), MONO(R.string.fg_mono) }

internal fun fontGroupOf(id: String): FontGroup = when {
    "mono" in id -> FontGroup.MONO
    "serif" in id -> FontGroup.SERIF
    else -> FontGroup.SANS
}

@Composable
private fun ECard(content: @Composable () -> Unit) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(22.dp)).background(c.surface)
        .border(1.dp, c.cardOutline, RoundedCornerShape(22.dp)).goldTopLine().padding(16.dp)) { content() }
}

@Composable
private fun Label(text: String, trailing: (@Composable () -> Unit)? = null) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), color = c.text2, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
private fun ToggleLine(icon: ImageVector, title: String, sub: String, on: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!on) }.testTag(tag).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(c.surface2), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.text, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, color = c.text, fontSize = 16.sp)
            Text(sub, color = c.text2, fontSize = 13.sp)
        }
        Switch(on, onChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Gold))
    }
}

/**
 * Redesign 1.4.4 (sketch "Uređivanje"): the text format every new text starts with (remembered for good), the
 * Smart Fill helpers and how saving works.
 */
@Composable
internal fun EditingSettings() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var style by remember { mutableStateOf(NewTextStyle.remembered(DocumentFonts.DEFAULT_ID, 12f)) }
    fun set(next: NewTextStyle) { style = next; NewTextStyle.remember(next) }
    var allFonts by remember { mutableStateOf(false) }

    ECard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(Gold.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.TextFields, null, tint = Color(0xFFE2C98F))
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(stringResource(R.string.ed_format), color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.ed_format_sub), color = c.text2, fontSize = 13.sp)
            }
            Text("↺ " + stringResource(R.string.ed_default), color = Gold, fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                    set(NewTextStyle(DocumentFonts.DEFAULT_ID, 12f, false, false, 0xFF000000.toInt()))
                }.testTag("ed_reset").padding(8.dp))
        }
        val face = remember(style.familyId, style.bold, style.italic) { documentTypeface(ctx, style.familyId, style.bold, style.italic) }
        Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFFFAF8F3)).padding(16.dp)) {
            Text(stringResource(R.string.ed_preview_label), color = Color(0xFF6B6B6B), fontSize = 12.sp)
            Text(stringResource(R.string.ed_preview_sample), color = Color(style.color), fontSize = (style.size * 1.6f).coerceIn(12f, 40f).sp,
                fontFamily = face?.let { FontFamily(it) }, fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
                textDecoration = if (style.underline) TextDecoration.Underline else null, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("ed_preview"))
        }
        Label(stringResource(R.string.ed_font)) {
            Text(stringResource(R.string.ed_all_fonts) + " ›", color = Gold, fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { allFonts = true }.testTag("ed_all_fonts").padding(4.dp))
        }
        val quick = (Prefs.recentFonts + listOf("roboto", "noto-serif", "liberation-sans", "dejavu-mono"))
            .filter { id -> DocumentFonts.catalog.any { it.id == id } }.let { listOf(style.familyId) + it }.distinct().take(5)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            quick.forEach { id ->
                val on = id == style.familyId
                val f = remember(id) { documentTypeface(ctx, id, false, false) }
                Box(Modifier.heightIn(min = 46.dp).clip(RoundedCornerShape(16.dp)).background(if (on) Color.White else c.surface2)
                    .clickable { set(style.copy(familyId = id)) }.semantics { selected = on }.padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center) {
                    Text(DocumentFonts.family(id).name, color = if (on) Color(0xFF111111) else c.text, fontSize = 16.sp,
                        fontFamily = f?.let { FontFamily(it) }, maxLines = 1)
                }
            }
        }
        Label(stringResource(R.string.ed_size))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SquareButton(Icons.Outlined.Remove, "ed_size_minus") { set(style.copy(size = (style.size - 1f).coerceAtLeast(6f))) }
            Text("${style.size.roundToInt()} pt", color = c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.width(76.dp).padding(start = 12.dp))
            Slider(style.size, { set(style.copy(size = it.roundToInt().toFloat())) }, valueRange = 6f..48f,
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Gold), modifier = Modifier.weight(1f).testTag("ed_size"))
            SquareButton(Icons.Outlined.Add, "ed_size_plus") { set(style.copy(size = (style.size + 1f).coerceAtMost(48f))) }
        }
        Label(stringResource(R.string.ed_colour))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            PaletteRow(style.color) { set(style.copy(color = it)) }
        }
        Label(stringResource(R.string.ed_style))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple("B", R.string.bold, style.bold), Triple("I", R.string.italic, style.italic), Triple("U", R.string.underline, style.underline))
                .forEachIndexed { i, (glyph, label, on) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) Color.White else c.surface2)
                        .clickable(role = Role.Checkbox) {
                            set(when (i) { 0 -> style.copy(bold = !style.bold); 1 -> style.copy(italic = !style.italic); else -> style.copy(underline = !style.underline) })
                        }.semantics { selected = on }.testTag("ed_style_$i").padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(glyph, color = if (on) Color(0xFF111111) else c.text, fontSize = 22.sp,
                            fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal, fontStyle = if (i == 1) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = if (i == 2) TextDecoration.Underline else null, fontFamily = FontFamily.Serif)
                        Text(stringResource(label), color = if (on) Color(0xFF111111) else c.text2, fontSize = 13.sp, maxLines = 1)
                    }
                }
        }
    }

    ECard {
        var sf by remember { mutableStateOf(Prefs.smartFill) }
        var date by remember { mutableStateOf(Prefs.offerDate) }
        var sig by remember { mutableStateOf(Prefs.offerSignature) }
        var empty by remember { mutableStateOf(Prefs.checkEmptyFields) }
        ToggleLine(Icons.Outlined.AutoFixHigh, stringResource(R.string.sf_setting), stringResource(R.string.sf_setting_sub), sf, "ed_smart_fill") { sf = it; Prefs.putSmartFill(it) }
        ToggleLine(Icons.Outlined.CalendarMonth, stringResource(R.string.ed_offer_date), stringResource(R.string.ed_offer_date_sub), date, "ed_offer_date") { date = it; Prefs.offerDate = it }
        ToggleLine(Icons.Outlined.Draw, stringResource(R.string.ed_offer_sig), stringResource(R.string.ed_offer_sig_sub), sig, "ed_offer_sig") { sig = it; Prefs.offerSignature = it }
        ToggleLine(Icons.Outlined.ErrorOutline, stringResource(R.string.ed_check_empty), stringResource(R.string.ed_check_empty_sub), empty, "ed_check_empty") { empty = it; Prefs.checkEmptyFields = it }
    }

    // 1.4.4 Smart Editing: snapping, guide lines and the short "Aligned" feedback, each on its own switch
    ECard {
        CardTitle144(Icons.Outlined.GridOn, stringResource(R.string.b144_smart_editing))
        ToggleLine(Icons.Outlined.GridOn, stringResource(R.string.b144_snap), stringResource(R.string.b144_snap_sub), Prefs.snap144, "ed_snap144") { Prefs.putSnap144(it) }
        ToggleLine(Icons.Outlined.Straighten, stringResource(R.string.b144_guides), stringResource(R.string.b144_guides_sub), Prefs.guides144, "ed_guides144") { Prefs.putGuides144(it) }
        ToggleLine(Icons.Outlined.CheckCircle, stringResource(R.string.b144_feedback), stringResource(R.string.b144_feedback_sub), Prefs.feedback144, "ed_feedback144") { Prefs.putFeedback144(it) }
    }

    // 1.4.4 Document Protection: the unsaved-changes question, automatic recovery copies, how often and how long
    ECard {
        CardTitle144(Icons.Outlined.Shield, stringResource(R.string.b144_doc_protection))
        ToggleLine(Icons.Outlined.ErrorOutline, stringResource(R.string.b144_unsaved_warn), stringResource(R.string.b144_unsaved_warn_sub),
            Prefs.unsavedWarn144, "ed_unsaved144") { Prefs.putUnsavedWarn144(it) }
        ToggleLine(Icons.Outlined.Restore, stringResource(R.string.b144_auto_recovery), stringResource(R.string.b144_auto_recovery_sub),
            Prefs.autoRecovery144, "ed_recovery144") { Prefs.putAutoRecovery144(it) }
        Label(stringResource(R.string.b144_recovery_interval))
        Segments144(listOf(5, 10, 30, 60), Prefs.recoverySeconds144, { it.toString() }, "ed_rec_s",
            enabled = Prefs.autoRecovery144) { Prefs.putRecoverySeconds144(it) }
        Label(stringResource(R.string.b144_recovery_keep))
        Segments144(listOf(1, 3, 7, 14, 30), Prefs.recoveryDays144, { it.toString() }, "ed_rec_d",
            enabled = Prefs.autoRecovery144) { Prefs.putRecoveryDays144(it) }
    }

    ECard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(c.surface2), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Save, null, tint = c.text)
            }
            Text(stringResource(R.string.settings_saving_section), color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 12.dp))
        }
        var mode by remember { mutableStateOf(Prefs.saveMode) }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(c.surface2).padding(4.dp)) {
            listOf(R.string.ed_save_same, R.string.ed_save_copy, R.string.ed_save_ask).forEachIndexed { i, l ->
                val on = mode == i
                Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(if (on) Color.White else Color.Transparent)
                    .clickable(role = Role.RadioButton) { mode = i; Prefs.saveMode = i }.semantics { selected = on }.testTag("ed_save_$i"),
                    contentAlignment = Alignment.Center) {
                    Text(stringResource(l), color = if (on) Color(0xFF111111) else c.text2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Text(stringResource(when (mode) { 0 -> R.string.ed_save_same_sub; 1 -> R.string.ed_save_copy_sub; else -> R.string.ed_save_ask_sub }),
            color = c.text2, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        var editable by remember { mutableStateOf(!Prefs.flattenOnSave) }
        ToggleLine(Icons.Outlined.Edit, stringResource(R.string.keep_signatures_editable), stringResource(R.string.keep_signatures_editable_sub),
            editable, "ed_sig_editable") { editable = it; Prefs.setFlatten(!it) }
    }

    if (allFonts) FontsScreen(style.familyId, { allFonts = false }) { id ->
        set(style.copy(familyId = id))
        Prefs.recentFonts = listOf(id) + Prefs.recentFonts
        allFonts = false
    }
}

@Composable
private fun SquareButton(icon: ImageVector, tag: String, onClick: () -> Unit) {
    val c = LocalSignum.current
    Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(c.surface2).clickable(role = Role.Button, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center) { Icon(icon, null, tint = c.text) }
}

/** Sketch 1.4.4 "Fontovi": search, groups, recently used, favourites (star) and a sample with ČćŠšŽžĐđ and Cyrillic. */
@Composable
internal fun FontsScreen(current: String, onClose: () -> Unit, onPick: (String) -> Unit) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf(FontGroup.ALL) }
    var favs by remember { mutableStateOf(Prefs.favouriteFonts) }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing).testTag("fonts_screen")) {
            SignumTopBar(stringResource(R.string.ed_fonts_title), onBack = onClose)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                STextField(query, { query = it }, stringResource(R.string.ed_find_font))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FontGroup.entries.forEach { g ->
                        val on = g == group
                        Box(Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(if (on) Color.White else c.surface)
                            .clickable { group = g }.semantics { selected = on }.testTag("font_group_${g.name.lowercase()}").padding(horizontal = 16.dp, vertical = 9.dp)) {
                            Text(stringResource(g.label), color = if (on) Color(0xFF111111) else c.text, fontSize = 15.sp)
                        }
                    }
                }
                val recent = Prefs.recentFonts.filter { id -> DocumentFonts.catalog.any { it.id == id } }
                if (recent.isNotEmpty() && query.isBlank()) {
                    Text(stringResource(R.string.ed_recent_fonts).uppercase(), color = c.text2, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        recent.forEach { id ->
                            val f = remember(id) { documentTypeface(ctx, id, false, false) }
                            Box(Modifier.clip(RoundedCornerShape(16.dp)).border(1.dp, Gold.copy(alpha = .6f), RoundedCornerShape(16.dp))
                                .clickable { onPick(id) }.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text(DocumentFonts.family(id).name, color = c.text, fontSize = 17.sp, fontFamily = f?.let { FontFamily(it) })
                            }
                        }
                    }
                }
                val list = DocumentFonts.catalog
                    .filter { group == FontGroup.ALL || fontGroupOf(it.id) == group }
                    .filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
                    .sortedWith(compareByDescending<DocumentFonts.Family> { it.id in favs }.thenBy { it.name })
                Column(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(22.dp)).background(c.surface)
                    .border(1.dp, c.cardOutline, RoundedCornerShape(22.dp)).goldTopLine().padding(8.dp)) {
                    list.forEach { fam ->
                        val on = fam.id == current
                        val f = remember(fam.id) { documentTypeface(ctx, fam.id, false, false) }
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (on) Gold.copy(alpha = .12f) else Color.Transparent)
                            .clickable { onPick(fam.id) }.testTag("font_${fam.id}").padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(fam.name, color = c.text, fontSize = 22.sp, fontFamily = f?.let { FontFamily(it) }, maxLines = 1)
                                    if (fontGroupOf(fam.id) != FontGroup.SANS) Text(stringResource(fontGroupOf(fam.id).label), color = c.text2, fontSize = 11.sp,
                                        modifier = Modifier.padding(start = 8.dp).border(1.dp, c.separator, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 1.dp))
                                }
                                Text("Čć Šš Žž Đđ · Ђђ Љљ Џџ", color = c.text2, fontSize = 15.sp, fontFamily = f?.let { FontFamily(it) }, maxLines = 1)
                            }
                            if (on) Icon(Icons.Outlined.CheckCircle, null, tint = Gold, modifier = Modifier.size(28.dp))
                            else Box(Modifier.size(44.dp).clip(CircleShape).clickable {
                                favs = if (fam.id in favs) favs - fam.id else favs + fam.id; Prefs.favouriteFonts = favs
                            }.testTag("font_fav_${fam.id}"), contentAlignment = Alignment.Center) {
                                Icon(if (fam.id in favs) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                    stringResource(R.string.ed_favourite), tint = if (fam.id in favs) Gold else c.text2)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardTitle144(icon: ImageVector, title: String) {
    val c = LocalSignum.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(Gold.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color(0xFFE2C98F))
        }
        Text(title, color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
    }
}

/** a row of large choice chips (wraps on narrow screens and with large fonts) */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Segments144(values: List<Int>, current: Int, label: @Composable (Int) -> String, tag: String, enabled: Boolean, onPick: (Int) -> Unit) {
    val c = LocalSignum.current
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { v ->
            val on = v == current
            Box(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                .background(if (on) Color.White else c.surface2)
                .clickable(enabled = enabled, role = Role.RadioButton) { onPick(v) }.semantics { selected = on }.testTag("${tag}_$v")
                .padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text(label(v), color = if (on) Color(0xFF111111) else if (enabled) c.text else c.text2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
