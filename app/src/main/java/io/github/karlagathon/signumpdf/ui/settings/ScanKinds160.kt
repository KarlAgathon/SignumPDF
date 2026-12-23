package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TipsAndUpdates
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VolumeUp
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.scan.ScannerSelection
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.scan.AFTER160
import io.github.karlagathon.signumpdf.ui.scan.Line160s
import io.github.karlagathon.signumpdf.ui.scan.ScanKind
import io.github.karlagathon.signumpdf.ui.scan.Switch160
import io.github.karlagathon.signumpdf.ui.scan.afterKey160
import io.github.karlagathon.signumpdf.ui.scan.carefulPicture158
import io.github.karlagathon.signumpdf.ui.scan.fastPicture158
import io.github.karlagathon.signumpdf.ui.scan.idDocument
import io.github.karlagathon.signumpdf.ui.scan.kindPicture158
import io.github.karlagathon.signumpdf.ui.scan.scanFilterLabels
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.theme.champagne

/** a card that is chosen or not: warm and gold, or quiet; in the light theme on white */
@Composable
private fun Modifier.pick160(on: Boolean, r: Dp = 22.dp): Modifier { val c = LocalSignum.current; val s = RoundedCornerShape(r)
    return clip(s).background(if (on) (if (c.dark) Color(0xFF26211A) else c.homeIcon.copy(alpha = .12f)) else c.surface).border(if (on) 2.4.dp else 1.2.dp, if (on) c.homeIcon else c.cardOutline, s) }

@Composable private fun Tick160(m: Modifier) = Box(m.size(24.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Check, null, tint = Champagne.Ink, modifier = Modifier.size(16.dp)) }
@Composable private fun Head160s(t: String) = Text(t, color = LocalSignum.current.text2, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 3.dp, top = 16.dp, bottom = 9.dp))
private fun filterOf(kind: ScanKind) = Prefs.scanStartFilter(kind.name).let { n -> ScanFilter.entries.firstOrNull { it.name == n } ?: ScanFilter.AUTO }
@Composable private fun seconds(s: Int): String = when (s) { 0 -> stringResource(R.string.d160_after_off); -1 -> stringResource(R.string.d160_after_wait); else -> stringResource(R.string.d160_sec, s) }

@Composable
internal fun ScanHome160(onPage: (ScanPage158) -> Unit) {
    val fit = fit157()
    val tiles: @Composable (Modifier, Int) -> Unit = { m, n ->
        Column(m, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ScanPage158.entries.filter { it.kind != null }.chunked(n).forEach { row ->
                Even160(row.size, 10.dp) { i, m -> KindTile160(row[i], m) { onPage(row[i]) } } }
        }
    }
    val all: @Composable () -> Unit = {
        val c = LocalSignum.current; val s = RoundedCornerShape(20.dp)
        Column(Modifier.fillMaxWidth().clip(s).background(c.surface).border(1.dp, c.cardOutline, s)) {
            Row160s(Icons.Outlined.PanTool, stringResource(R.string.scan_shake_title), Prefs.scanShakeLevel.toString(), "shake") { onPage(ScanPage158.SHAKE) }
            Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(c.separator))
            Row160s(Icons.Outlined.VolumeUp, stringResource(R.string.d158_sound), null, "sound") { onPage(ScanPage158.SOUND) }
        }
    }
    if (fit.lying) Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        tiles(Modifier.weight(1.8f), 3); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { MainScanner160(); all() }
    } else Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { MainScanner160(); tiles(Modifier.fillMaxWidth(), if (fit.tablet) 3 else 2); all() }
}

@Composable
private fun Row160s(icon: ImageVector, title: String, value: String?, tag: String, onClick: () -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 54.dp).padding(horizontal = 14.dp, vertical = 8.dp).testTag("scan_page_$tag"), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = c.homeIcon, modifier = Modifier.size(25.dp)); Text(title, color = c.text, fontSize = 17.sp, modifier = Modifier.weight(1f).padding(start = 13.dp, end = 8.dp))
        if (value != null) Text(value, color = c.homeIcon, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("scan_value_$tag"))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = c.muted, modifier = Modifier.size(24.dp))
    }
}

/** the picture everybody knows from "What are you scanning?", the name, and what is chosen for it */
@Composable
private fun KindTile160(p: ScanPage158, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalSignum.current; val kind = p.kind!!; val f = filterOf(kind); val low = fit157().low
    val careful = Prefs.careful160(kind == ScanKind.PASSPORT); val sec = Prefs.after160(afterKey160(kind, careful))
    val clock = if (sec == 0) "" else " · " + if (sec < 0) stringResource(R.string.d160_after_wait_short) else stringResource(R.string.d160_sec, sec)
    val (icon, way) = when {
        kind.idDocument -> (if (careful) Icons.Outlined.CenterFocusStrong else Icons.Outlined.Bolt) to stringResource(if (careful) R.string.d158_careful else R.string.d158_fast) + clock
        kind == ScanKind.BOOK -> Icons.Outlined.MenuBook to stringResource(when (Prefs.scanBookChoice) { "both" -> R.string.book_two_pages; "whole" -> R.string.book_one_picture; "left" -> R.string.scan_book_left; "right" -> R.string.scan_book_right; else -> R.string.d160_book_ask }) + clock
        sec == 0 -> Icons.Outlined.VisibilityOff to stringResource(R.string.d160_no_preview)
        else -> Icons.Outlined.Timer to seconds(sec)
    }
    @Composable fun line(tag: String, text: String, mark: @Composable () -> Unit) = Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        mark(); Text(text, color = c.text2, fontSize = 14.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp).weight(1f, fill = false).testTag(tag)) }
    val s = RoundedCornerShape(22.dp)
    Column(modifier.clip(s).background(c.surface).then(if (c.dark) Modifier.background(Brush.verticalGradient(listOf(Color(0xFF242019), Color(0xFF121214)))) else Modifier).border(1.2.dp, c.cardOutline, s).clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 6.dp, vertical = 10.dp).testTag("scan_page_${p.name.lowercase()}"), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().height(if (low) 58.dp else 74.dp)) { kindPicture158(kind, Offset(size.width / 2, size.height / 2), size.height / 205f) }
        AdaptiveLabel(stringResource(p.title), c.text, Modifier.fillMaxWidth().padding(top = 5.dp), maxSp = 18f, minSp = 12f)
        line("scan_value_${p.name.lowercase()}", way) { Icon(icon, null, tint = c.homeIcon, modifier = Modifier.size(18.dp)) }
        line("scan_look_${p.name.lowercase()}", stringResource(scanFilterLabels[f] ?: R.string.scan_filter_auto)) { Box(Modifier.border(.8.dp, c.cardOutline, RoundedCornerShape(5.dp))) { FilterSwatch(f, 17.dp, small = true) } }
    }
}

/** SIGNUM or Google (owner 23.12.2026: "Google stays"), one for everything, at the top */
@Composable
private fun MainScanner160() {
    val c = LocalSignum.current
    var now by remember { mutableStateOf(Prefs.scannerSelection.let { if (it == ScannerSelection.SMART) ScannerSelection.SIGNUM else it }) }
    var open by remember { mutableStateOf(false) }
    val google = remember { runCatching { com.google.android.gms.common.GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(io.github.karlagathon.signumpdf.ui.App.appCtx) == com.google.android.gms.common.ConnectionResult.SUCCESS }.getOrDefault(false) }
    fun name(s: ScannerSelection) = if (s == ScannerSelection.GOOGLE) R.string.s145_google_scanner else R.string.s145_signum_scanner
    val s = RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().clip(s).background(if (c.dark) Color(0xFF1B1813) else c.surface).border(1.8.dp, c.homeIcon, s)) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open }.padding(horizontal = 15.dp, vertical = 11.dp).testTag("scanner_dropdown"), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.DocumentScanner, null, tint = c.homeIcon, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f).padding(horizontal = 13.dp)) { Text(stringResource(R.string.d160_main_scanner), color = c.text2, fontSize = 14.sp)
                AdaptiveLabelStart160(stringResource(name(now))) }
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = c.homeIcon, modifier = Modifier.size(28.dp))
        }
        if (open) listOf(ScannerSelection.SIGNUM to R.string.s145_signum_scanner_sub, ScannerSelection.GOOGLE to R.string.s145_google_scanner_sub).forEach { (o, sub) -> val on = o == now; val may = o != ScannerSelection.GOOGLE || google
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.separator))
            Row(Modifier.fillMaxWidth().background(if (on) c.homeIcon.copy(alpha = .14f) else Color.Transparent).clickable(enabled = may, role = Role.RadioButton) { now = o; Prefs.scannerSelection = o; open = false }.semantics { selected = on }
                .padding(horizontal = 15.dp, vertical = 12.dp).testTag("scanner_option_${o.name.lowercase()}"), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (o == ScannerSelection.GOOGLE) Icons.Outlined.CenterFocusWeak else Icons.Outlined.PhotoCamera, null, tint = if (may) c.homeIcon else c.muted, modifier = Modifier.size(26.dp))
                Column(Modifier.weight(1f).padding(horizontal = 13.dp)) { Text(stringResource(name(o)), color = if (!may) c.muted else if (on) c.homeIcon else c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(if (may) sub else R.string.s145_google_unavailable), color = c.text2, fontSize = 14.sp, lineHeight = 18.sp) }
                if (on) Icon(Icons.Outlined.Check, null, tint = c.homeIcon, modifier = Modifier.size(24.dp))
            } }
    }
}

@Composable private fun AdaptiveLabelStart160(t: String) = Text(t, color = LocalSignum.current.text, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)

/** one kind: its own things first, then the picture afterwards, then the starting filter. The same order everywhere. */
@Composable
internal fun KindPage160(kind: ScanKind) {
    val pass = kind == ScanKind.PASSPORT
    var careful by remember(kind) { mutableStateOf(Prefs.careful160(pass)) }
    val own: @Composable () -> Unit = {
        if (kind.idDocument) {
            fun choose(v: Boolean) { careful = v; if (pass) Prefs.carefulPass160 = v else Prefs.carefulCard158 = v }
            Box(Modifier.testTag("card_way158")) { Even160(2, 10.dp) { i, m -> Way160(careful == (i == 1), i == 1, m) { choose(i == 1) } } } }
        if (kind == ScanKind.BOOK) { Head160s(stringResource(R.string.open_book_sub)); Book160() }
    }
    val key = afterKey160(kind, careful)
    val after: @Composable () -> Unit = { AfterPick160(key) }
    val look: @Composable () -> Unit = { Head160s(stringResource(R.string.start_filter_title)); Looks160(kind) }
    val guide: @Composable () -> Unit = { if (kind.idDocument) { var on by remember(kind) { mutableStateOf(if (pass) Prefs.guidePass160 else Prefs.scanGuide150) }
        Box(Modifier.padding(top = 14.dp)) { Line160s(Icons.Outlined.TipsAndUpdates, stringResource(R.string.d160_guide), stringResource(R.string.d158_guide_sub), "scan_guide158", onClick = { on = !on; if (pass) Prefs.guidePass160 = on else Prefs.scanGuide150 = on }) { Switch160(on) } } } }
    if (fit157().lying) Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (kind.idDocument || kind == ScanKind.BOOK) { Column(Modifier.weight(1f)) { own(); guide() }; Column(Modifier.weight(1f)) { after(); look() } }
        else { Column(Modifier.weight(1f)) { after() }; Column(Modifier.weight(1f)) { look(); if (kind == ScanKind.DOCUMENT) Paper160() } }
    } else Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { own(); if (kind.idDocument || kind == ScanKind.BOOK) Box(Modifier.height(14.dp)); after(); look(); if (kind == ScanKind.DOCUMENT) Paper160(); guide() }
}

@Composable
private fun Way160(on: Boolean, careful: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalSignum.current
    Box(modifier.pick160(on).clickable(role = Role.RadioButton, onClick = onClick).semantics { selected = on }.testTag(if (careful) "way_careful158" else "way_fast158")) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.fillMaxWidth().height(92.dp)) { val o = Offset(size.width / 2 + if (careful) 0f else 8.dp.toPx(), size.height / 2); val u = minOf(size.height / 205f, size.width / 330f); if (careful) carefulPicture158(o, u, .8f) else fastPicture158(o, u, .6f) }
            AdaptiveLabel(stringResource(if (careful) R.string.d158_careful else R.string.d158_fast), if (on) c.homeIcon else c.text, Modifier.fillMaxWidth().padding(top = 6.dp), maxSp = 19f, minSp = 12f, lines = 1)
            Text(stringResource(if (careful) R.string.d160_way_careful else R.string.d160_way_fast), color = c.text2, fontSize = 14.sp, lineHeight = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
        }
        if (on) Tick160(Modifier.align(Alignment.TopEnd).padding(9.dp))
    }
}

/** the gold clock with a slider that stops at five places; drawn, dragged or simply touched */
@Composable
internal fun AfterPick160(key: String) {
    val c = LocalSignum.current; val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var now by remember(key) { mutableStateOf(Prefs.after160(key)) }
    fun set(i: Int) { val v = AFTER160[i.coerceIn(0, AFTER160.size - 1)]; if (v != now) { now = v; Prefs.setAfter160(key, v) } }
    val at = AFTER160.indexOf(now).coerceAtLeast(0); val s = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().clip(s).background(c.surface).then(if (c.dark) Modifier.background(Brush.linearGradient(listOf(Color(0xFF29241A), Color(0xFF121213)))) else Modifier).border(1.2.dp, c.homeIcon.copy(alpha = .4f), s).padding(vertical = 15.dp).testTag("after160_pick")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(94.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) { val w = 7.dp.toPx(); val o = Offset(w / 2, w / 2); val z = Size(size.width - w, size.height - w)
                    drawCircle(Color(0xFF0E0D0C), size.minDimension / 2 - w / 2); drawArc(Color(0xFF453B27), 0f, 360f, false, o, z, style = Stroke(w))
                    val part = when (now) { 0 -> 0f; 2 -> .4f; 3 -> .6f; else -> 1f }
                    if (part > 0f) drawArc(Champagne.Soft, -90f, 360f * part, false, o, z, style = Stroke(w, cap = StrokeCap.Round))
                    for (k in 0 until 12) rotate(k * 30f) { drawLine(Color(0xFF80704E), Offset(size.width / 2, w + 5.dp.toPx()), Offset(size.width / 2, w + 9.dp.toPx()), 2.dp.toPx(), StrokeCap.Round) } }
                if (now > 0) Text(stringResource(R.string.d160_sec, now), color = Color(0xFFF6E3B8), fontSize = (27f / androidx.compose.ui.platform.LocalDensity.current.fontScale).sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                else Icon(if (now == 0) Icons.Outlined.VisibilityOff else Icons.Outlined.TouchApp, null, tint = Champagne.Soft, modifier = Modifier.size(36.dp))
            }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(stringResource(R.string.d160_after), color = c.text, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold)
                Text(when (now) { 0 -> stringResource(R.string.d160_after_0); -1 -> stringResource(R.string.d160_after_1); else -> stringResource(R.string.d160_after_n, now) }, color = c.text2, fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp).testTag("after160_text"))
            }
        }
        Box(Modifier.fillMaxWidth().padding(top = 12.dp, start = 4.dp, end = 4.dp).pointerInput(key, rtl) {
            detectHorizontalDragGestures { ch, _ -> ch.consume(); val x = (ch.position.x / size.width * AFTER160.size).toInt(); set(if (rtl) AFTER160.size - 1 - x else x) } }) {
            Canvas(Modifier.fillMaxWidth().height(44.dp)) { val w = size.width / AFTER160.size; val y = size.height / 2; fun x(i: Int) = (if (rtl) AFTER160.size - 1 - i else i) * w + w / 2
                drawLine(if (c.dark) Color(0xFF35322C) else Color(0xFFD9D4C8), Offset(x(0), y), Offset(x(AFTER160.size - 1), y), 7.dp.toPx(), StrokeCap.Round)
                if (at > 0) drawLine(Champagne.Line, Offset(x(0), y), Offset(x(at), y), 7.dp.toPx(), StrokeCap.Round)
                AFTER160.indices.forEach { i -> if (i != at) drawCircle(if (i < at) Champagne.Line else if (c.dark) Color(0xFF5B564B) else Color(0xFFB8B1A2), 7.dp.toPx(), Offset(x(i), y)) }
                drawCircle(Champagne.Soft, 20.dp.toPx(), Offset(x(at), y)); drawCircle(if (c.dark) Color(0xFF121213) else Color.White, 17.5.dp.toPx(), Offset(x(at), y)); drawCircle(Champagne.Fill, 14.5.dp.toPx(), Offset(x(at), y)) }
            Row(Modifier.fillMaxWidth()) { AFTER160.forEachIndexed { i, v -> val on = i == at; val label = seconds(v)
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(role = Role.RadioButton) { set(i) }.semantics { selected = on; contentDescription = label }.testTag("after160_$i"), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.height(44.dp))
                    Box(Modifier.fillMaxWidth().heightIn(min = 28.dp).padding(horizontal = 1.dp), contentAlignment = Alignment.Center) {
                        if (v < 0) Icon(Icons.Outlined.TouchApp, null, tint = if (on) c.homeIcon else c.text2, modifier = Modifier.size(22.dp)) else AdaptiveLabel(label, if (on) c.homeIcon else c.text2, Modifier.fillMaxWidth(), maxSp = 15.5f, minSp = 10f, lines = 1) }
                } } }
        }
    }
}

@Composable
private fun Looks160(kind: ScanKind) {
    val c = LocalSignum.current; val tag = kind.name.lowercase()
    var now by remember(kind) { mutableStateOf(filterOf(kind)) }
    val all = remember { listOf(ScanFilter.AUTO) + ScanFilter.documentOrder.filter { it != ScanFilter.AUTO } }
    // the chosen one is in view from the start, with the one before it
    val step = with(androidx.compose.ui.platform.LocalDensity.current) { 86.dp.toPx() }; val scroll = rememberScrollState(((all.indexOf(now) - 1.4f) * step).toInt().coerceAtLeast(0))
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll).testTag("start_filter_$tag"), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        all.forEach { f -> val on = f == now
            Column(Modifier.width(80.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.RadioButton) { now = f; Prefs.setScanStartFilter(kind.name, f.name) }.semantics { selected = on }.padding(vertical = 4.dp).testTag("start_filter_${tag}_${f.name.lowercase()}"), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.border(if (on) 2.5.dp else 1.dp, if (on) c.homeIcon else c.cardOutline, RoundedCornerShape(14.dp)).padding(4.dp)) { FilterSwatch(f, 56.dp) }
                AdaptiveLabel(stringResource(scanFilterLabels[f] ?: R.string.scan_filter_auto), if (on) c.homeIcon else c.text2, Modifier.fillMaxWidth().padding(top = 5.dp, start = 1.dp, end = 1.dp), maxSp = 14f, minSp = 9f)
            } }
    }
}

/** the paper of the PDF and the white margin round the page (owner 23.12.2026, mockup 3b): every new scan begins with them */
@Composable
private fun Paper160() {
    val c = LocalSignum.current
    var paper by remember { mutableStateOf(Prefs.startPaper160) }; var margin by remember { mutableStateOf(Prefs.startMargin160) }
    @Composable fun one(on: Boolean, label: String, tag: String, m: Modifier, pick: () -> Unit, draw: @Composable () -> Unit) = Column(m.clip(RoundedCornerShape(16.dp)).clickable(role = Role.RadioButton, onClick = pick).semantics { selected = on }.padding(vertical = 3.dp).testTag(tag), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(60.dp).pick160(on, 15.dp), contentAlignment = Alignment.Center) { draw() }
        AdaptiveLabel(label, if (on) c.homeIcon else c.text2, Modifier.fillMaxWidth().padding(top = 5.dp), maxSp = 14.5f, minSp = 9f, lines = 1) }
    Head160s(stringResource(R.string.scan_layout_paper))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        listOf(Triple("FIT", stringResource(R.string.d160_auto), 0f), Triple("A4", "A4", .71f), Triple("A5", "A5", .62f), Triple("LETTER", stringResource(R.string.scan_paper_letter), .78f), Triple("LEGAL", stringResource(R.string.scan_paper_legal), .6f)).forEach { (k, l, r) ->
            one(paper == k, l, "start_paper_$k", Modifier.weight(1f), { paper = k; Prefs.startPaper160 = k }) { if (r == 0f) Icon(Icons.Outlined.AutoAwesome, null, tint = c.homeIcon, modifier = Modifier.size(27.dp)) else io.github.karlagathon.signumpdf.ui.scan.Sheet160(r) } } }
    Head160s(stringResource(R.string.scan_layout_margin))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        listOf(Triple(0f, R.string.scan_margin_none, 0f), Triple(12f, R.string.scan_margin_small, 3f), Triple(24f, R.string.scan_margin_normal, 6f), Triple(48f, R.string.scan_margin_large, 9.5f)).forEach { (m, l, i) ->
            one(margin == m, stringResource(l), "start_margin_${m.toInt()}", Modifier.weight(1f), { margin = m; Prefs.startMargin160 = m }) {
                Canvas(Modifier.size(30.dp, 41.dp)) { drawRoundRect(Color.White, cornerRadius = CornerRadius(3.dp.toPx())); if (!c.dark) drawRoundRect(Color(0xFFB8B1A2), cornerRadius = CornerRadius(3.dp.toPx()), style = Stroke(1.dp.toPx()))
                    val e = i.dp.toPx(); var y = e + 1.5.dp.toPx(); while (y < size.height - e) { drawLine(Color(0xFF8A857A), Offset(e, y), Offset(size.width - e, y), 2.4.dp.toPx()); y += 5.5.dp.toPx() } } } } }
}

@Composable
private fun Book160() {
    val c = LocalSignum.current
    var book by remember { mutableStateOf(Prefs.scanBookChoice) }
    val ways = listOf(Triple("both", R.string.book_two_pages, R.string.d160_book_two), Triple("whole", R.string.book_one_picture, R.string.d160_book_one), Triple("", R.string.d160_book_ask, R.string.d160_book_ask_sub))
    Even160(3, 9.dp) { i, m -> val (v, t, sub) = ways[i]
            val on = book == v || (v == "" && book !in setOf("both", "whole"))
            Box(m.pick160(on, 20.dp).clickable(role = Role.RadioButton) { book = v; Prefs.scanBookChoice = v }.semantics { selected = on }.testTag("book_choice_${v.ifEmpty { "ask" }}")) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 13.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.widthIn(max = 130.dp).fillMaxWidth().padding(horizontal = 5.dp).height(74.dp)) { bookPicture160(v) }
                    AdaptiveLabel(stringResource(t), if (on) c.homeIcon else c.text, Modifier.fillMaxWidth().padding(top = 7.dp), maxSp = 17f, minSp = 10f)
                    Text(stringResource(sub), color = c.text2, fontSize = 13.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
                }
                if (on) Tick160(Modifier.align(Alignment.TopEnd).padding(5.dp))
            }
    }
}

/** what comes out: two pages, one picture of the whole book, or a question */
private fun DrawScope.bookPicture160(way: String) {
    val k = minOf(size.width / 120f, size.height / 98f); val ox = (size.width - 120f * k) / 2; val oy = (size.height - 98f * k) / 2
    fun o(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)
    fun bar(x: Float, y: Float, w: Float, c: Color = Color(0xFFB9B5AB)) = drawRoundRect(c, o(x, y), Size(w * k, 4.5f * k), CornerRadius(2.2f * k))
    if (way == "both") {
        for (x in listOf(5f, 67f)) { drawRoundRect(Color.Black.copy(alpha = .16f), o(x + 1.5f, 13.5f), Size(48 * k, 74 * k), CornerRadius(4 * k)); drawRoundRect(Color(0xFFFDFBF6), o(x, 11f), Size(48 * k, 74 * k), CornerRadius(4 * k)); bar(x + 7, 20f, 22f, Color(0xFF33302A)); for (i in 0 until 5) bar(x + 7, 31f + i * 9.5f, 34f - (i % 3) * 7) }
        drawLine(Champagne.Line, o(60f, 4f), o(60f, 94f), 2.8f * k, StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(7 * k, 6 * k)))
        return
    }
    val a = if (way == "") .5f else 1f
    drawRect(Color(0xFF8D6C34).copy(alpha = a), o(8f, 20f), Size(104 * k, 64 * k))
    fun p(m: Float, x: Float): Float = ox + (60f + m * (60f - x)) * k
    fun leaf(m: Float, c: Color) = drawPath(Path().apply { moveTo(p(m, 60f), oy + 22 * k); quadraticTo(p(m, 34f), oy + 10 * k, p(m, 11f), oy + 19 * k); lineTo(p(m, 11f), oy + 79 * k); quadraticTo(p(m, 34f), oy + 71 * k, p(m, 60f), oy + 82 * k); close() }, c.copy(alpha = a))
    leaf(-1f, Color(0xFFFDFBF6)); leaf(1f, Color(0xFFECE8DF))
    for (m in listOf(-1f, 1f)) for (i in 0 until 5) { val y = oy + i * 10 * k
        drawPath(Path().apply { moveTo(p(m, 18f), y + 30 * k); quadraticTo(p(m, 36f), y + 23 * k, p(m, 53f), y + 32 * k) }, Color(0xFFB9B5AB).copy(alpha = a), style = Stroke(3.6f * k, cap = StrokeCap.Round)) }
    if (way == "whole") drawRoundRect(Champagne.Line, o(2f, 6f), Size(116 * k, 86 * k), CornerRadius(7 * k), style = Stroke(2.8f * k))
    else { drawCircle(Champagne.Ink, 21 * k, o(60f, 49f)); drawCircle(Champagne.Soft, 21 * k, o(60f, 49f), style = Stroke(3 * k))
        drawPath(Path().apply { moveTo(ox + 53 * k, oy + 43.5f * k); cubicTo(ox + 53 * k, oy + 33 * k, ox + 68 * k, oy + 33 * k, ox + 67.5f * k, oy + 43.5f * k); cubicTo(ox + 67 * k, oy + 49 * k, ox + 60 * k, oy + 49 * k, ox + 60 * k, oy + 55 * k) }, Champagne.Soft, style = Stroke(4 * k, cap = StrokeCap.Round)); drawCircle(Champagne.Soft, 2.7f * k, o(60f, 62f)) }
}

/** [n] cards beside each other, all as wide and as high as the highest one, whatever the letters of the phone need */
@Composable
internal fun Even160(n: Int, gap: Dp, item: @Composable (Int, Modifier) -> Unit) {
    val conf = androidx.compose.ui.platform.LocalConfiguration.current; val density = androidx.compose.ui.platform.LocalDensity.current
    var tall by remember(conf.screenWidthDp, density.fontScale, n) { mutableStateOf(0) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
        repeat(n) { i -> item(i, Modifier.weight(1f).heightIn(min = with(density) { tall.toDp() }).onSizeChanged { if (it.height > tall) tall = it.height }) }
    }
}
