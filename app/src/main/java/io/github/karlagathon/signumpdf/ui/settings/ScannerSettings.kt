package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.ContactPage
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.scan.ScannerSelection
import io.github.karlagathon.signumpdf.ui.components.goldTopLine
import io.github.karlagathon.signumpdf.ui.scan.ScanKind
import io.github.karlagathon.signumpdf.ui.scan.scanFilterLabels
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlin.math.roundToInt

private val Gold = Color(0xFFC7AA72)

/** 1.6.0 (mockups "SIGNUM_Postavke_skenera" 1c … 4): the main scanner, six kinds of the same size, then what counts for all of them */
internal enum class ScanPage158(val title: Int, val kind: ScanKind? = null) {
    CARD(R.string.scan_kind_card, ScanKind.CARD), PASSPORT(R.string.scan_kind_passport, ScanKind.PASSPORT), DOCUMENT(R.string.scan_kind_doc, ScanKind.DOCUMENT), BOOK(R.string.scan_kind_book, ScanKind.BOOK),
    BUSINESS(R.string.scan_kind_business, ScanKind.BUSINESS), WHITEBOARD(R.string.scan_kind_whiteboard, ScanKind.WHITEBOARD), SHAKE(R.string.scan_shake_title), SOUND(R.string.d158_sound),
    /** 1.7.8: where every scan is saved */
    FOLDER(R.string.save178_title),
    /** 1.7.8: how calmly a picture is taken */
    SPEED(R.string.speed178_title),
}

@Composable
internal fun ScannerSettings(page: ScanPage158?, onPage: (ScanPage158) -> Unit) {
    when (page) {
        null -> ScanHome160(onPage)
        ScanPage158.SHAKE -> ShakePage158()
        ScanPage158.SOUND -> SoundPage158()
        ScanPage158.FOLDER -> SaveFolder178()
        ScanPage158.SPEED -> SpeedPage178()
        else -> KindPage160(page.kind ?: return)
    }
}

@Composable
private fun ShakePage158() {
    val c = LocalSignum.current
    // shaking hand 0 … 10
    var level by remember { mutableFloatStateOf(Prefs.scanShakeLevel.toFloat()) }
    Card {
        CardHead(Icons.Outlined.PanTool, stringResource(R.string.scan_shake_title), stringResource(R.string.scan_shake_level_sub),
            trailing = "${level.roundToInt()}")
        Slider(level, { level = it }, valueRange = 0f..10f, steps = 9,
            onValueChangeFinished = { Prefs.scanShakeLevel = level.roundToInt() },
            colors = SliderDefaults.colors(thumbColor = Color.White,
                activeTrackColor = androidx.compose.ui.graphics.lerp(Color(0xFF22C55E), Color(0xFFE0A13A), level / 10f),
                inactiveTrackColor = c.separator, activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("scan_shake_slider"))
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.shake_steady), color = Color(0xFF5FD08F), fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.shake_strong), color = Color(0xFFE0A13A), fontSize = 13.sp)
        }
        InfoBox(stringResource(R.string.shake_info))
    }
}

@Composable
private fun SoundPage158() {
    val c = LocalSignum.current
    // beta.26 (1.4.3 rest): taking pictures — sound, vibration, background processing, picture quality
    Card {
        CardHead(Icons.Outlined.PhotoCamera, stringResource(R.string.scan_capture_title), stringResource(R.string.scan_capture_sub))
        var sound by remember { mutableStateOf(Prefs.scanSound) }
        var vibrate by remember { mutableStateOf(Prefs.scanVibrate) }
        var background by remember { mutableStateOf(Prefs.scanBackground) }
        ScanSwitch(stringResource(R.string.scan_sound), sound, "scan_sound") { sound = it; Prefs.scanSound = it }
        ScanSwitch(stringResource(R.string.scan_vibrate), vibrate, "scan_vibrate") { vibrate = it; Prefs.scanVibrate = it }
        ScanSwitch(stringResource(R.string.scan_background), background, "scan_background",
            stringResource(R.string.scan_background_sub)) { background = it; Prefs.scanBackground = it }
        // 15.12.2026: fast shutter and HDR (both apply the next time the camera opens)
        var fast by remember { mutableStateOf(Prefs.scanFast) }
        var hdr by remember { mutableStateOf(Prefs.scanHdr) }
        ScanSwitch(stringResource(R.string.scan_fast), fast, "scan_fast", stringResource(R.string.scan_fast_sub)) { fast = it; Prefs.scanFast = it }
        ScanSwitch(stringResource(R.string.scan_hdr), hdr, "scan_hdr", stringResource(R.string.scan_hdr_sub)) { hdr = it; Prefs.scanHdr = it }
        // 1.4.6 item 7: the two corner detectors (on by default); off = exactly the 1.4.5 chain
        if (Prefs.scannerSelection != ScannerSelection.GOOGLE) { var atlas by remember { mutableStateOf(Prefs.atlasDetectors) }
            ScanSwitch(stringResource(R.string.s146_atlas), atlas, "scan_atlas146", stringResource(R.string.s146_atlas_sub)) { atlas = it; Prefs.atlasDetectors = it } }
        Text(stringResource(R.string.scan_quality_title), color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 12.dp))
        var quality by remember { mutableStateOf(Prefs.scanQuality) }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(c.surface2).padding(4.dp)) {
            listOf(R.string.scan_quality_small, R.string.scan_quality_standard, R.string.scan_quality_print).forEachIndexed { i, l ->
                val on = quality == i
                Box(Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(11.dp))
                    .background(if (on) Color.White else Color.Transparent)
                    .clickable { quality = i; Prefs.scanQuality = i }.testTag("scan_quality_$i").padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center) {
                    Text(stringResource(l), color = if (on) Color(0xFF111111) else c.text2, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
}

@Composable
internal fun ScanSwitch(label: String, on: Boolean, tag: String, sub: String? = null, onChange: (Boolean) -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp))
        .clickable(role = Role.Switch) { onChange(!on) }.testTag(tag).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = c.text, fontSize = 15.sp)
            if (sub != null) Text(sub, color = c.text2, fontSize = 12.sp)
        }
        androidx.compose.material3.Switch(on, onChange, colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedThumbColor = Color.White, checkedTrackColor = Gold))
    }
}

@Composable
internal fun Card(content: @Composable () -> Unit) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(20.dp)).background(c.surface)
        .border(1.dp, c.cardOutline, RoundedCornerShape(20.dp)).goldTopLine().padding(16.dp)) { content() }
}

@Composable
private fun CardHead(icon: ImageVector, title: String, sub: String, trailing: String? = null) {
    val c = LocalSignum.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(Gold.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color(0xFFE2C98F), modifier = Modifier.size(25.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = c.text2, fontSize = 13.sp)
        }
        if (trailing != null) Text(trailing, color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun InfoBox(text: String) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(c.surface2).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Info, null, tint = Gold, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = c.text, fontSize = 13.sp)
    }
}

/** A small paper that shows what a filter does (lines in the look's colours). */
@Composable
internal fun FilterSwatch(f: ScanFilter, size: androidx.compose.ui.unit.Dp, small: Boolean = false) {
    val paper = when (f) { ScanFilter.ORIGINAL, ScanFilter.PHOTO -> Color(0xFFE6DFD0); ScanFilter.GRAY, ScanFilter.RECEIPT -> Color(0xFFEDEDED)
        ScanFilter.WHITEBOARD -> Color(0xFFF4F6F2); ScanFilter.DOCUMENT_COLOR, ScanFilter.SCAN -> Color(0xFFFFFDF6); else -> Color.White }
    if (f == ScanFilter.SIGNUM_D) { io.github.karlagathon.signumpdf.ui.scan.SignumDBadge(size); return }
    val ink: List<Color> = when (f) {
        ScanFilter.SIGNUM_D2, ScanFilter.SIGNUM_D3 -> listOf(Color(0xFF2447C9), Color(0xFF333333), Color(0xFFC8325A), Color(0xFF2447C9))
        ScanFilter.DOCUMENT_COLOR, ScanFilter.SCAN, ScanFilter.HIGH_CONTRAST -> listOf(Color(0xFF2350D8), Color(0xFF2350D8), Color(0xFFD83A3A), Color(0xFF2350D8))
        ScanFilter.WHITEBOARD -> listOf(Color(0xFF1FAE5B), Color(0xFFD83A3A), Color(0xFF1FAE5B), Color(0xFF2350D8))
        ScanFilter.GRAY, ScanFilter.RECEIPT -> List(4) { Color(0xFF7A7A7A) }
        ScanFilter.ORIGINAL, ScanFilter.PHOTO -> List(4) { Color(0xFF6B6255) }
        ScanFilter.DOCUMENT_BW, ScanFilter.DOCUMENT_BW_EXPLICIT, ScanFilter.INK -> List(4) { Color.Black }
        else -> List(4) { Color(0xFF333333) }
    }
    Box(Modifier.size(size, size * 1.1f).clip(RoundedCornerShape(8.dp)).background(paper).padding(size * .14f)) {
        Column(verticalArrangement = Arrangement.spacedBy(size * .09f)) {
            ink.forEachIndexed { i, col ->
                Box(Modifier.fillMaxWidth(if (i % 2 == 0) .95f else .7f).height(size * .06f).clip(RoundedCornerShape(2.dp)).background(col))
            }
        }
        if (f == ScanFilter.AUTO && !small) Box(Modifier.align(Alignment.TopEnd).size(size * .3f).clip(RoundedCornerShape(5.dp)).background(Gold),
            contentAlignment = Alignment.Center) { Text("A", color = Color(0xFF1A1408), fontSize = (size.value * .18f).sp, fontWeight = FontWeight.Bold) }
    }
}

/** Redesign 1.4.2 (agreed 13.12.2026): theme as three preview cards — dark, light, like the phone. */
@Composable
internal fun ThemeCards(current: io.github.karlagathon.signumpdf.data.ThemeMode, onPick: (io.github.karlagathon.signumpdf.data.ThemeMode) -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(io.github.karlagathon.signumpdf.data.ThemeMode.DARK to R.string.theme_dark,
            io.github.karlagathon.signumpdf.data.ThemeMode.LIGHT to R.string.theme_light,
            io.github.karlagathon.signumpdf.data.ThemeMode.SYSTEM to R.string.theme_system).forEach { (m, l) ->
            val on = current == m
            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(c.surface)
                .border(if (on) 2.dp else 1.dp, if (on) Gold else c.cardOutline, RoundedCornerShape(16.dp))
                .clickable(role = Role.RadioButton) { onPick(m) }.padding(8.dp).testTag("theme_card_${m.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(10.dp))) {
                    Row(Modifier.matchParentSizeCompat()) {
                        val halves = when (m) {
                            io.github.karlagathon.signumpdf.data.ThemeMode.DARK -> listOf(true)
                            io.github.karlagathon.signumpdf.data.ThemeMode.LIGHT -> listOf(false)
                            else -> listOf(false, true)
                        }
                        halves.forEach { dark -> MiniScreen(dark, Modifier.weight(1f)) }
                    }
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(16.dp).clip(CircleShape).border(2.dp, if (on) Gold else c.text2, CircleShape), contentAlignment = Alignment.Center) {
                        if (on) Box(Modifier.size(8.dp).clip(CircleShape).background(Gold))
                    }
                    Text(stringResource(l), color = c.text, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp), maxLines = 1)
                }
            }
        }
    }
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.fillMaxWidth().height(96.dp)

@Composable
private fun MiniScreen(dark: Boolean, modifier: Modifier) {
    val bg = if (dark) Color(0xFF0B0B0C) else Color(0xFFF7F7F5)
    val card = if (dark) Color(0xFF1C1C1F) else Color.White
    val line = if (dark) Color(0xFF3A3A3E) else Color(0xFFDADADA)
    Column(modifier.height(96.dp).background(bg).padding(7.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.fillMaxWidth(.6f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(line))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(2) { Box(Modifier.weight(1f).height(24.dp).clip(RoundedCornerShape(5.dp)).background(card).goldTopLine(4.dp, 1.5.dp)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(2) { Box(Modifier.weight(1f).height(24.dp).clip(RoundedCornerShape(5.dp)).background(card).goldTopLine(4.dp, 1.5.dp)) }
        }
        Box(Modifier.fillMaxWidth(.8f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(line))
    }
}
