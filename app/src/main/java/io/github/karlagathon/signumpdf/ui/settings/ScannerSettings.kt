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

/** 1.5.8 (mockup "Put do lične"): Settings → Scan is a short list; each entry opens its own page, what is chosen stands at the right */
internal enum class ScanPage158(val title: Int, val sub: Int, val icon: ImageVector) {
    WHICH(R.string.scanner_which, R.string.d158_sub_which, Icons.Outlined.DocumentScanner),
    CARD(R.string.scan_kind_card, R.string.d158_sub_card, Icons.Outlined.Badge),
    BOOK(R.string.scan_kind_book, R.string.d158_sub_book, Icons.Outlined.MenuBook),
    FILTER(R.string.start_filter_title, R.string.d158_sub_filter, Icons.Outlined.Tune),
    SHAKE(R.string.scan_shake_title, R.string.d158_sub_shake, Icons.Outlined.PanTool),
    SOUND(R.string.d158_sound, R.string.d158_sub_sound, Icons.Outlined.PhotoCamera),
}

@Composable
internal fun ScannerSettings(page: ScanPage158?, onPage: (ScanPage158) -> Unit) {
    when (page) {
        null -> Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ScanPage158.entries.forEach { p ->
                val value = when (p) {
                    ScanPage158.WHICH -> if (Prefs.scannerSelection == ScannerSelection.GOOGLE) "Google" else "SIGNUM"
                    ScanPage158.CARD -> stringResource(if (Prefs.carefulCard158) R.string.d158_careful else R.string.d158_fast)
                    ScanPage158.BOOK -> stringResource(when (Prefs.scanBookChoice) { "both" -> R.string.book_two_pages; "whole" -> R.string.book_one_picture; "left" -> R.string.scan_book_left; "right" -> R.string.scan_book_right; else -> R.string.book_ask })
                    ScanPage158.SHAKE -> Prefs.scanShakeLevel.toString()
                    else -> null
                }
                io.github.karlagathon.signumpdf.ui.components.CategoryRow(p.icon, stringResource(p.title), stringResource(p.sub), Modifier.testTag("scan_page_${p.name.lowercase()}"),
                    trailing = value?.let { v -> { Text(v, color = LocalSignum.current.homeIcon, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.widthIn(max = 116.dp).testTag("scan_value_${p.name.lowercase()}")) } }) { onPage(p) }
            }
        }
        ScanPage158.WHICH -> WhichPage158()
        ScanPage158.CARD -> { io.github.karlagathon.signumpdf.ui.scan.CardWay158()
            Card { var guide by remember { mutableStateOf(Prefs.scanGuide150) }
                ScanSwitch(stringResource(R.string.d150_guide), guide, "scan_guide158", stringResource(R.string.d158_guide_sub)) { guide = it; Prefs.scanGuide150 = it } } }
        ScanPage158.BOOK -> BookPage158()
        ScanPage158.FILTER -> FilterPage158()
        ScanPage158.SHAKE -> ShakePage158()
        ScanPage158.SOUND -> SoundPage158()
    }
}

@Composable
private fun WhichPage158() {
    val c = LocalSignum.current
    // 1.4.5 (owner 20.12.2026): only two scanners, chosen from a drop-down — SIGNUM SCANNER by default — and the
    // explanation of the chosen one right under it. An older "Smart" choice counts as SIGNUM.
    var selection by remember { mutableStateOf(Prefs.scannerSelection.let { if (it == ScannerSelection.SMART) ScannerSelection.SIGNUM else it }) }
    var pickerOpen by remember { mutableStateOf(false) }
    val googleOk = remember {
        runCatching { com.google.android.gms.common.GoogleApiAvailability.getInstance()
            .isGooglePlayServicesAvailable(io.github.karlagathon.signumpdf.ui.App.appCtx) == com.google.android.gms.common.ConnectionResult.SUCCESS }
            .getOrDefault(false)
    }
    val options = listOf(
        Triple(ScannerSelection.SIGNUM, R.string.s145_signum_scanner to R.string.s145_signum_scanner_sub, Icons.Outlined.PhotoCamera),
        Triple(ScannerSelection.GOOGLE, R.string.s145_google_scanner to R.string.s145_google_scanner_sub, Icons.Outlined.CenterFocusWeak),
    )
    val current = options.first { it.first == selection }
    Box {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(20.dp)).background(c.surface)
            .border(1.5.dp, Gold, RoundedCornerShape(20.dp)).clickable(role = Role.Button) { pickerOpen = true }
            .padding(horizontal = 16.dp, vertical = 14.dp).testTag("scanner_dropdown"), verticalAlignment = Alignment.CenterVertically) {
            Icon(current.third, null, tint = Gold, modifier = Modifier.size(28.dp))
            Text(stringResource(current.second.first), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 14.dp))
            Icon(Icons.Outlined.ExpandMore, null, tint = c.text)
        }
        androidx.compose.material3.DropdownMenu(pickerOpen, { pickerOpen = false }, Modifier.background(c.surface)) {
            options.forEach { (option, texts, icon) ->
                val enabled = option != ScannerSelection.GOOGLE || googleOk
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(texts.first), color = if (enabled) c.text else c.text2, fontSize = 17.sp,
                        fontWeight = if (option == selection) FontWeight.SemiBold else null) },
                    leadingIcon = { Icon(icon, null, tint = if (option == selection) Gold else c.text2) },
                    enabled = enabled,
                    onClick = { selection = option; Prefs.scannerSelection = option; pickerOpen = false },
                    modifier = Modifier.testTag("scanner_option_${option.name.lowercase()}"))
            }
        }
    }
    Card {
        Text(stringResource(current.second.second), color = c.text2, fontSize = 14.sp)
        if (selection == ScannerSelection.GOOGLE && !googleOk) Text(stringResource(R.string.s145_google_unavailable),
            color = Color(0xFFE0A13A), fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
    }
    // 1.4.6 item 7: the two new corner detectors (on by default); off = exactly the 1.4.5 chain
    if (selection == ScannerSelection.SIGNUM) Card {
        var atlas by remember { mutableStateOf(Prefs.atlasDetectors) }
        ScanSwitch(stringResource(R.string.s146_atlas), atlas, "scan_atlas146", stringResource(R.string.s146_atlas_sub)) { atlas = it; Prefs.atlasDetectors = it }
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
private fun FilterPage158() {
    val c = LocalSignum.current
    // starting filter per kind of document
    var open by remember { mutableStateOf<ScanKind?>(ScanKind.DOCUMENT) }
    Card {
        CardHead(Icons.Outlined.Tune, stringResource(R.string.start_filter_title), stringResource(R.string.start_filter_sub))
        listOf(
            Triple(ScanKind.DOCUMENT, Icons.Outlined.Description, R.string.scan_kind_doc to R.string.kind_doc_sub),
            Triple(ScanKind.CARD, Icons.Outlined.Badge, R.string.scan_kind_card to R.string.kind_card_sub),
            Triple(ScanKind.BOOK, Icons.Outlined.MenuBook, R.string.scan_kind_book to R.string.kind_book_sub),
            Triple(ScanKind.WHITEBOARD, Icons.Outlined.DeveloperBoard, R.string.scan_kind_whiteboard to R.string.kind_whiteboard_sub),
            Triple(ScanKind.BUSINESS, Icons.Outlined.ContactPage, R.string.scan_kind_business to R.string.kind_business_sub),
        ).forEach { (kind, icon, texts) ->
            var chosen by remember(kind) { mutableStateOf(Prefs.scanStartFilter(kind.name)) }
            val filter = ScanFilter.entries.firstOrNull { it.name == chosen } ?: ScanFilter.AUTO
            val expanded = open == kind
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp))
                .then(if (expanded) Modifier.border(1.dp, Gold.copy(alpha = .5f), RoundedCornerShape(16.dp)).background(c.surface2) else Modifier)) {
                Row(Modifier.fillMaxWidth().clickable { open = if (expanded) null else kind }.padding(10.dp)
                    .testTag("start_filter_${kind.name.lowercase()}"), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = c.text, modifier = Modifier.size(24.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(stringResource(texts.first), color = c.text, fontSize = 16.sp)
                        Text(stringResource(texts.second), color = c.text2, fontSize = 12.sp)
                    }
                    if (!expanded) {
                        FilterSwatch(filter, 30.dp)
                        Text(stringResource(scanFilterLabels[filter] ?: R.string.scan_filter_auto), color = Gold, fontSize = 14.sp,
                            modifier = Modifier.padding(start = 8.dp))
                    }
                }
                if (expanded) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 10.dp, end = 10.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    (listOf(ScanFilter.AUTO) + ScanFilter.documentOrder.filter { it != ScanFilter.AUTO }).forEach { f ->
                        val on = f == filter
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)
                            .clickable { chosen = f.name; Prefs.setScanStartFilter(kind.name, f.name) }
                            .testTag("start_filter_${kind.name.lowercase()}_${f.name.lowercase()}")) {
                            Box(Modifier.border(if (on) 2.5.dp else 0.dp, if (on) Gold else Color.Transparent, RoundedCornerShape(12.dp)).padding(2.dp)) {
                                FilterSwatch(f, 62.dp)
                            }
                            Text(stringResource(scanFilterLabels[f] ?: R.string.scan_filter_auto), color = if (on) c.text else c.text2,
                                fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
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
private fun BookPage158() {
    val c = LocalSignum.current
    // open book: two pages / one picture / ask
    var book by remember { mutableStateOf(Prefs.scanBookChoice) }
    Card {
        CardHead(Icons.Outlined.MenuBook, stringResource(R.string.open_book_title), stringResource(R.string.open_book_sub))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(c.surface2).padding(4.dp)) {
            listOf("both" to R.string.book_two_pages, "whole" to R.string.book_one_picture, "" to R.string.book_ask).forEach { (v, l) ->
                val on = book == v || (v == "" && book !in setOf("both", "whole"))
                Box(Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(11.dp))
                    .background(if (on) Color.White else Color.Transparent)
                    .clickable { book = v; Prefs.scanBookChoice = v }.testTag("book_choice_${v.ifEmpty { "ask" }}"),
                    contentAlignment = Alignment.Center) {
                    Text(stringResource(l), color = if (on) Color(0xFF111111) else c.text2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ScanSwitch(label: String, on: Boolean, tag: String, sub: String? = null, onChange: (Boolean) -> Unit) {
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
private fun Card(content: @Composable () -> Unit) {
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
private fun FilterSwatch(f: ScanFilter, size: androidx.compose.ui.unit.Dp) {
    val paper = when (f) { ScanFilter.ORIGINAL, ScanFilter.PHOTO -> Color(0xFFE6DFD0); ScanFilter.GRAY, ScanFilter.RECEIPT -> Color(0xFFEDEDED)
        ScanFilter.WHITEBOARD -> Color(0xFFF4F6F2); ScanFilter.DOCUMENT_COLOR, ScanFilter.SCAN -> Color(0xFFFFFDF6); else -> Color.White }
    val ink: List<Color> = when (f) {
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
        if (f == ScanFilter.AUTO) Box(Modifier.align(Alignment.TopEnd).size(size * .3f).clip(RoundedCornerShape(5.dp)).background(Gold),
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
