package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.MarkupType
import io.github.karlagathon.signumpdf.ui.read.SlimSlider154
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.champagne

/*
 * 1.5.6 (owner 22.12.2026, mockups "Traka boje" and "Vlastita boja"): colour, line strength and opacity in the same
 * small bar as the tools — never a big window over the page.
 */

/** how a mark looks: colour, strength of the line (1 = thin) and opacity 0.1 … 1 */
data class MarkStyle156(val argb: Int, val width: Float = 1f, val opacity: Float = 1f) {
    fun text(): String = "$argb;$width;$opacity"
    companion object {
        fun parse(v: String?): MarkStyle156? {
            val p = v?.split(';') ?: return null
            return MarkStyle156(p.getOrNull(0)?.toIntOrNull() ?: return null, p.getOrNull(1)?.toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(.5f, 4f) ?: 1f,
                p.getOrNull(2)?.toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(.1f, 1f) ?: 1f)
        }
    }
}

/** the remembered look of every marking tool */
object MarkStyles156 {
    private val now = mutableStateMapOf<MarkupType, MarkStyle156>()
    private fun first(type: MarkupType) = if (type == MarkupType.HIGHLIGHT) MarkStyle156(0xFFFFEB3B.toInt(), 1f, Prefs.markOpacity145) else MarkStyle156(0xFFD32F2F.toInt())
    fun of(type: MarkupType): MarkStyle156 = now[type] ?: MarkStyle156.parse(Prefs.markStyle156(type.name)) ?: first(type)
    fun put(type: MarkupType, s: MarkStyle156) { now[type] = s; Prefs.putMarkStyle156(type.name, s.text()) }
}

/** Pure (tested) colour arithmetic of the own-colour strips. */
internal object Colour156 {
    val LIGHT = listOf(0xFFFFEB3B, 0xFF9BE08A, 0xFF8CC9F5, 0xFFF5A6C8, 0xFFF7B267, 0xFFC9B3F5, 0xFF7FE0D4, 0xFFF2D0A4, 0xFFD8E26B, 0xFFFF9E8A, 0xFFC8CDD6).map { it.toInt() }
    val STRONG = listOf(0xFF111111, 0xFF1554B8, 0xFFD32F2F, 0xFF2E7D32, 0xFFE2A93B, 0xFF6A1B9A, 0xFF00838F, 0xFFD81B60, 0xFF6D4C41, 0xFF607D8B, 0xFFF57C00).map { it.toInt() }

    /** hue 0 … 1, saturation 0 … 1, lightness 0 … 1 */
    fun hsl(argb: Int): FloatArray {
        val r = ((argb shr 16) and 255) / 255f; val g = ((argb shr 8) and 255) / 255f; val b = (argb and 255) / 255f
        val hi = maxOf(r, g, b); val lo = minOf(r, g, b); val l = (hi + lo) / 2; val d = hi - lo
        if (d < .002f) return floatArrayOf(0f, 0f, l)
        val s = if (l > .5f) d / (2 - hi - lo) else d / (hi + lo)
        val h = when (hi) { r -> (g - b) / d + (if (g < b) 6 else 0); g -> (b - r) / d + 2; else -> (r - g) / d + 4 } / 6f
        return floatArrayOf(h, s.coerceIn(0f, 1f), l)
    }
    fun argb(h: Float, s: Float, l: Float): Int {
        val q = if (l < .5f) l * (1 + s) else l + s - l * s; val p = 2 * l - q
        fun part(t0: Float): Int { val t = ((t0 % 1f) + 1f) % 1f
            val v = when { t < 1 / 6f -> p + (q - p) * 6 * t; t < .5f -> q; t < 2 / 3f -> p + (q - p) * (2 / 3f - t) * 6; else -> p }
            return (v * 255 + .5f).toInt().coerceIn(0, 255) }
        return (0xFF shl 24) or (part(h + 1 / 3f) shl 16) or (part(h) shl 8) or part(h - 1 / 3f)
    }
    fun hex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)
    /** "#8C2BB9", "8c2bb9" or "#8CB"; null while it is not a whole colour yet */
    fun parse(v: String): Int? {
        val t = v.trim().removePrefix("#")
        if (t.any { it.digitToIntOrNull(16) == null }) return null
        val six = when (t.length) { 6 -> t; 3 -> t.map { "$it$it" }.joinToString(""); else -> return null }
        return six.toInt(16) or (0xFF shl 24)
    }
}

/**
 * The bar's inside while a look is chosen: colours (own ones first), "+" for an own colour, and one swipe further the
 * line strength and the opacity. [type] = null: a text colour only.
 */
@Composable
internal fun StylePanel156(type: MarkupType?, style: MarkStyle156, onStyle: (MarkStyle156) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier, part: Int = 0) {
    var own by remember { mutableStateOf(false) }
    var mine by remember { mutableStateOf(Prefs.ownColours156) }
    val put by rememberUpdatedState(onStyle)
    val now by rememberUpdatedState(style)
    Row(modifier.fillMaxWidth().testTag("style156"), verticalAlignment = Alignment.CenterVertically) {
        val back = stringResource(R.string.back)
        Box(Modifier.size(48.dp, 72.dp).clickable(role = Role.Button) { if (own) own = false else onBack() }.semantics { contentDescription = back }.testTag("style_back156"), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, null, tint = Champagne.Soft, modifier = Modifier.size(30.dp)) }
        Box(Modifier.width(1.dp).height(40.dp).background(Color(0xFF33333A)))
        if (own) OwnColour156(style.argb, { put(now.copy(argb = it)) }) { mine = (listOf(now.argb) + mine).distinct().take(5); Prefs.ownColours156 = mine; own = false }
        else BoxWithConstraints(Modifier.weight(1f)) {
            val fixed = if (type == MarkupType.HIGHLIGHT) Colour156.LIGHT else Colour156.STRONG
            val list = remember(mine, type) { (mine + fixed).distinct() }
            val seen = (maxWidth.value / 52f).toInt().coerceIn(4, 14)
            val w = maxWidth / seen
            // a line of colours, "+" as the last one of the first view, so it is always at hand
            val at = minOf(seen - 1, list.size)
            val sheets = (list.size + 1 + seen - 1) / seen + if (type != null) 1 else 0
            val row = rememberLazyListState(if (part > 0 && type != null) list.size + 1 else ((list.indexOf(style.argb).coerceAtLeast(0)) / seen) * seen)
            val sheet by remember(list.size, seen) { derivedStateOf { if (!row.canScrollForward) sheets - 1 else ((row.firstVisibleItemIndex + seen / 2) / seen).coerceIn(0, sheets - 1) } }
            val full = maxWidth
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LazyRow(state = row, flingBehavior = rememberSnapFlingBehavior(row), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(66.dp).testTag("style_row156")) {
                    val dots = list.take(at) + listOf(null) + list.drop(at)
                    items(dots, key = { it ?: "own" }) { c -> if (c == null) Plus156(w) { own = true } else Dot156(c, c == style.argb, w) { put(now.copy(argb = c)) } }
                    if (type != null) item(key = "more") { More156(type, style, full) { put(it) } }
                }
                if (sheets > 1) Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(sheets) { i -> Box(Modifier.size(5.dp).clip(CircleShape).background(if (i == sheet) Champagne.Soft else Color(0xFF4A4A4E))) } }
            }
        }
    }
}

@Composable
private fun Dot156(c: Int, on: Boolean, w: Dp, run: () -> Unit) {
    val name = Colour156.hex(c)
    Box(Modifier.width(w).height(60.dp).clickable(role = Role.Button, onClick = run).semantics { contentDescription = name; selected = on }.testTag("colour156_${name.drop(1)}"), contentAlignment = Alignment.Center) {
        if (on) Box(Modifier.size(44.dp).border(2.dp, Champagne.Soft, CircleShape))
        Box(Modifier.size(33.dp).clip(CircleShape).background(Color(c)).border(1.dp, Color(0xFF55534C), CircleShape))
    }
}

@Composable
private fun Plus156(w: Dp, run: () -> Unit) {
    val label = stringResource(R.string.colour_custom)
    Box(Modifier.width(w).height(60.dp).clickable(role = Role.Button, onClick = run).semantics { contentDescription = label }.testTag("colour_own156"), contentAlignment = Alignment.Center) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF22201C))
            .border(3.dp, Brush.linearGradient(listOf(Color(0xFFE05555), Color(0xFFE2C04A), Color(0xFF4FB37A), Color(0xFF5A7BE0))), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Add, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
    }
}

/** line strength (underline, strike-out) and opacity */
@Composable
private fun More156(type: MarkupType, style: MarkStyle156, full: Dp, onStyle: (MarkStyle156) -> Unit) {
    Row(Modifier.width(full).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (type != MarkupType.HIGHLIGHT) {
            val name = stringResource(R.string.i145_thickness)
            listOf(1f, 1.9f, 3f).forEachIndexed { i, v ->
                val on = kotlin.math.abs(style.width - v) < .3f
                Box(Modifier.size(42.dp, 48.dp).clip(RoundedCornerShape(12.dp)).then(if (on) Modifier.background(Champagne.Chosen).border(1.dp, Champagne.Soft, RoundedCornerShape(12.dp)) else Modifier)
                    .clickable(role = Role.Button) { onStyle(style.copy(width = v)) }.semantics { contentDescription = "$name ${i + 1}"; selected = on }.testTag("width156_$i"), contentAlignment = Alignment.Center) {
                    Box(Modifier.width(24.dp).height((2 + i * 2.5f).dp).clip(CircleShape).background(Champagne.Soft)) }
            }
            Box(Modifier.padding(horizontal = 8.dp).width(1.dp).height(40.dp).background(Color(0xFF33333A)))
        }
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.opacity), color = Color.White, fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f))
                Text("${(style.opacity * 100 + .5f).toInt()} %", color = Champagne.Soft, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.height(36.dp), contentAlignment = Alignment.Center) { SlimSlider154(style.opacity, .1f..1f, "opacity156") { onStyle(style.copy(opacity = it)) } }
        }
    }
}

/** two thin strips (colour, lightness), the colour itself with its number, and the gold check */
@Composable
private fun androidx.compose.foundation.layout.RowScope.OwnColour156(start: Int, onColour: (Int) -> Unit, onDone: () -> Unit) {
    val first = remember { Colour156.hsl(start) }
    var h by remember { mutableFloatStateOf(first[0]) }; var s by remember { mutableFloatStateOf(first[1]) }; var l by remember { mutableFloatStateOf(first[2]) }
    var typed by remember { mutableStateOf(Colour156.hex(start)) }
    var exact by remember { mutableStateOf<Int?>(start) }
    val now = exact ?: Colour156.argb(h, s, l)
    fun moved() { exact = null; val c = Colour156.argb(h, s, l); typed = Colour156.hex(c); onColour(c) }
    val focus = LocalFocusManager.current
    val hue = remember { List(13) { Color(Colour156.argb(it / 12f, .85f, .5f)) } }
    Column(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Strip156(hue, h, Color(Colour156.argb(h, .85f, .5f)), "hue156", stringResource(R.string.sel_colour)) { h = it; if (s < .15f) s = .75f; if (l < .12f || l > .9f) l = .45f; moved() }
        // light at the left, dark at the right
        Strip156(List(9) { Color(Colour156.argb(h, s, .95f - it / 8f * .9f)) }, ((.95f - l) / .9f).coerceIn(0f, 1f), Color(now), "shade156", stringResource(R.string.reader_brightness)) { l = .95f - it * .9f; moved() }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(70.dp, 24.dp).clip(RoundedCornerShape(8.dp)).background(Color(now)).border(1.dp, Color(0xFF55534C), RoundedCornerShape(8.dp)))
        BasicTextField(typed, { v ->
            typed = ("#" + v.filter { it.digitToIntOrNull(16) != null }.take(6)).uppercase()
            if (typed.length == 7) Colour156.parse(typed)?.let { c -> exact = c; Colour156.hsl(c).let { h = it[0]; s = it[1]; l = it[2] }; onColour(c) }
        }, singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center), cursorBrush = SolidColor(Champagne.Soft),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.width(76.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF22201C)).border(1.dp, Color(0xFF4A4334), RoundedCornerShape(8.dp)).padding(vertical = 6.dp).testTag("hex156"))
    }
    val ok = stringResource(R.string.done)
    Box(Modifier.padding(horizontal = 6.dp).size(48.dp).clip(CircleShape).clickable(role = Role.Button) { focus.clearFocus(); onDone() }.semantics { contentDescription = ok }.testTag("own_done156"), contentAlignment = Alignment.Center) {
        Box(Modifier.size(38.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Check, null, tint = Champagne.Ink, modifier = Modifier.size(24.dp)) } }
}

@Composable
private fun Strip156(colours: List<Color>, at: Float, knob: Color, tag: String, label: String, onAt: (Float) -> Unit) {
    val put by rememberUpdatedState(onAt)
    Canvas(Modifier.fillMaxWidth().height(34.dp).semantics { contentDescription = label }.testTag(tag)
        .pointerInput(Unit) { detectTapGestures { put((it.x / size.width).coerceIn(0f, 1f)) } }
        .pointerInput(Unit) { detectHorizontalDragGestures { ch, _ -> ch.consume(); put((ch.position.x / size.width).coerceIn(0f, 1f)) } }) {
        val hh = 12.dp.toPx(); val r = 10.dp.toPx()
        drawRoundRect(Brush.horizontalGradient(colours), Offset(0f, (size.height - hh) / 2), Size(size.width, hh), CornerRadius(hh / 2))
        val c = Offset(r + (size.width - 2 * r) * at.coerceIn(0f, 1f), size.height / 2)
        drawCircle(knob, r, c); drawCircle(Color.White, r, c, style = Stroke(2.dp.toPx()))
    }
}
