package io.github.karlagathon.signumpdf.ui.read

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.BarItem157
import io.github.karlagathon.signumpdf.ui.components.BarSpot157
import io.github.karlagathon.signumpdf.ui.components.Entry157
import io.github.karlagathon.signumpdf.ui.components.FloatBar157
import io.github.karlagathon.signumpdf.ui.components.Line157
import io.github.karlagathon.signumpdf.ui.theme.Champagne

/*
 * 1.5.7 (owner 22.12.2026, mockups "Izgled Smart Read", "Smart Read način", "Način na tačkama"): how pages are read and how
 * they look, as low bars that can be put anywhere. The same bars in a document, in Reading and in Smart Read.
 */

internal class Paper157(val key: String, val label: Int, val back: Color, val ink: Color)

/** what a bar for the look can change; null = not here (the page of a PDF has no other font) */
internal class Looks157(
    val papers: List<Paper157>, val paper: String, val onPaper: (String) -> Unit,
    val size: Float, val sizes: ClosedFloatingPointRange<Float>, val step: Float, val sizeText: String, val onSize: (Float) -> Unit,
    val spacing: Float? = null, val onSpacing: (Float) -> Unit = {},
    val font: String? = null, val onFont: (String) -> Unit = {},
    val keepOn: Boolean? = null, val onKeepOn: (Boolean) -> Unit = {},
    val rate: Float? = null, val onRate: (Float) -> Unit = {},
)

@Stable
internal class LookSpot157 : BarSpot157("look") { var open by mutableStateOf<String?>(null) }

/** letters that only show a look; the same in every language */
private val SAMPLE157 = "Aa" to "Ag"

@Composable
private fun Paper157Draw(p: Paper157, on: Boolean) {
    Box(Modifier.size(28.dp).then(if (on) Modifier.border(2.dp, Champagne.Soft, RoundedCornerShape(9.dp)).padding(3.dp) else Modifier.padding(1.dp)).clip(RoundedCornerShape(7.dp)).background(p.back)
        .border(1.dp, Color(0xFF6A665C), RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) { Text(SAMPLE157.first, color = p.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

@Composable
private fun Gap157(d: Dp) { Canvas(Modifier.size(28.dp)) { for (k in -1..1) drawLine(Champagne.Soft, Offset(3.dp.toPx(), center.y + k * d.toPx()), Offset(size.width - (if (k == 1) 10 else 3).dp.toPx(), center.y + k * d.toPx()), 2.4.dp.toPx(), StrokeCap.Round) } }

@Composable
private fun Ag157(f: FontFamily) { Text(SAMPLE157.second, color = Champagne.Soft, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = f, maxLines = 1) }

@Composable
private fun RowScope.Steps157(v: Float, range: ClosedFloatingPointRange<Float>, step: Float, text: String, tag: String, minus: String, plus: String, on: (Float) -> Unit) {
    @Composable fun b(i: ImageVector, l: String, d: Float, t: String) = Box(Modifier.size(46.dp).clip(CircleShape).clickable(role = Role.Button) { on((v + d).coerceIn(range)) }.semantics { contentDescription = l }.testTag(t), contentAlignment = Alignment.Center) {
        Icon(i, null, tint = Champagne.Soft, modifier = Modifier.size(24.dp)) }
    b(Icons.Outlined.Remove, minus, -step, "${tag}_less157")
    Box(Modifier.weight(1f).padding(horizontal = 4.dp)) { SlimSlider154(v.coerceIn(range), range, "${tag}_slider157", {}) { on(it) } }
    b(Icons.Outlined.Add, plus, step, "${tag}_more157")
    Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, modifier = Modifier.padding(end = 14.dp))
}

@Composable
internal fun BoxScope.LookBar157(bar: LookSpot157, l: Looks157, onClose: () -> Unit) {
    val nPaper = stringResource(R.string.d157_paper); val nSize = stringResource(R.string.d150_look_size); val nGap = stringResource(R.string.d157_spacing)
    val nFont = stringResource(R.string.d153_font); val nScreen = stringResource(R.string.d157_screen); val nVoice = stringResource(R.string.d157_voice)
    val fonts = listOf(Triple("SERIF", FontFamily.Serif, stringResource(R.string.d157_font_book)), Triple("SANS", FontFamily.SansSerif, stringResource(R.string.d157_font_modern)), Triple("MONO", FontFamily.Monospace, stringResource(R.string.d157_font_type)))
    val gaps = listOf(Triple(1.25f, 5.dp, stringResource(R.string.sr_tight)), Triple(1.45f, 7.dp, stringResource(R.string.sr_medium)), Triple(1.7f, 9.5.dp, stringResource(R.string.sr_wide)))
    val papers = l.papers.map { it to stringResource(it.label) }
    val less = stringResource(R.string.smaller); val more = stringResource(R.string.larger)
    fun paperItems() = papers.map { (p, n) -> BarItem157("paper_" + p.key, null, n, false, draw = { Paper157Draw(p, p.key == l.paper) }) { l.onPaper(p.key) } }
    val open = bar.open
    FloatBar157(bar, "look157", Icons.Outlined.FormatSize, { wide ->
        listOfNotNull(
            BarItem157("paper", null, nPaper, draw = { Paper157Draw(l.papers.first { it.key == l.paper }, false) }) { bar.open = "paper" }.takeIf { !wide },
            BarItem157("size", Icons.Outlined.FormatSize, nSize) { bar.open = "size" }.takeIf { !wide },
            // much room: smaller and larger at once
            BarItem157("size_less", Icons.Outlined.Remove, less) { l.onSize((l.size - l.step).coerceIn(l.sizes)) }.takeIf { wide },
            BarItem157("size_more", Icons.Outlined.Add, more) { l.onSize((l.size + l.step).coerceIn(l.sizes)) }.takeIf { wide },
            l.spacing?.let { BarItem157("spacing", null, nGap, draw = { Gap157(7.dp) }) { bar.open = "spacing" } },
            l.font?.let { f -> BarItem157("font", null, nFont, draw = { Ag157(fonts.firstOrNull { it.first == f }?.second ?: FontFamily.Serif) }) { bar.open = "font" } },
            l.keepOn?.let { BarItem157("screen", Icons.Outlined.Lightbulb, nScreen, on = it) { l.onKeepOn(!it) } },
            l.rate?.let { BarItem157("voice", Icons.AutoMirrored.Outlined.VolumeUp, nVoice) { bar.open = "voice" } }).let { if (wide) paperItems() + it else it }
    }, onClose, inside = if (open == null) null else { {
        val back = stringResource(R.string.back)
        Box(Modifier.size(46.dp, 72.dp).clickable(role = Role.Button) { bar.open = null }.semantics { contentDescription = back }.testTag("look_back157"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.KeyboardArrowLeft, null, tint = Champagne.Soft, modifier = Modifier.size(28.dp)) }
        Line157()
        when (open) {
            "size" -> Steps157(l.size, l.sizes, l.step, l.sizeText, "size", less, more, l.onSize)
            "voice" -> Steps157(l.rate ?: 1f, .5f..2f, .1f, "%.1f×".format(l.rate ?: 1f), "voice", less, more, l.onRate)
            else -> {
                val items = when (open) {
                    "paper" -> paperItems()
                    "spacing" -> gaps.map { (v, d, n) -> BarItem157("gap_$v", null, n, l.spacing == v, draw = { Gap157(d) }) { l.onSpacing(v) } }
                    else -> fonts.map { (k, f, n) -> BarItem157("font_$k", null, n, l.font == k, draw = { Ag157(f) }) { l.onFont(k) } } }
                Row(Modifier.weight(1f).padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) { items.forEach { Entry157(it, "look157_" + it.key, Modifier.weight(1f)) } }
            }
        }
    } })
}
