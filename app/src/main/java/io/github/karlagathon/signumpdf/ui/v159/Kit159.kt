package io.github.karlagathon.signumpdf.ui.v159

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.BarItem157
import io.github.karlagathon.signumpdf.ui.components.Entry157
import io.github.karlagathon.signumpdf.ui.components.Line157
import io.github.karlagathon.signumpdf.ui.components.goldTopLine
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.champagne

/*
 * 1.5.9 — the parts all new screens are made of, in the look of 1.5.8: big picture cards, one low bar with icon and word,
 * a see-through plate with one sentence, one wide gold button. Gold, black, white.
 */
enum class Art159 { NEW, ADD, PLAIN, LOCK, OLD, FRESH }

private val Paper159 = listOf(Color(0xFFF6E3B8), Color(0xFFBD9858))
private val Line159 = Color(0xFF6B5226)

/** drawn in units: the picture is 240 x 140 */
internal fun DrawScope.art159(kind: Art159, centre: Offset, unit: Float) = translate(centre.x, centre.y) { scale(unit, unit, Offset.Zero) { translate(-120f, -70f) {
    fun page(x: Float, y: Float, a: Float = 1f) {
        drawRoundRect(Brush.linearGradient(Paper159, Offset(x, y), Offset(x + 74, y + 98)), Offset(x, y), Size(74f, 98f), CornerRadius(9f), alpha = a)
        floatArrayOf(.6f, 1f, .85f, 1f, .5f).forEachIndexed { j, f -> drawRoundRect(Line159, Offset(x + 12, y + 16 + j * 15), Size(50 * f, 5f), CornerRadius(2.5f), alpha = a) }
    }
    fun mark(x: Float, y: Float, draw: Path.() -> Unit) {
        drawCircle(Color(0xFF121214), 24f, Offset(x, y)); drawCircle(Champagne.Soft, 24f, Offset(x, y), style = Stroke(3.5f))
        translate(x - 12, y - 12) { drawPath(Path().apply(draw), Champagne.Soft, style = Stroke(2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
    }
    when (kind) {
        Art159.NEW -> { page(83f, 18f); mark(158f, 106f) { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) } }
        Art159.ADD -> {
            page(110f, 18f, .45f); page(96f, 22f, .7f); page(82f, 26f)
            drawPath(Path().apply { moveTo(16f, 76f); lineTo(62f, 76f); moveTo(48f, 60f); lineTo(64f, 76f); lineTo(48f, 92f) }, Champagne.Soft, style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Art159.PLAIN -> { page(83f, 18f); mark(158f, 106f) { moveTo(4f, 12f); lineTo(21f, 4f); lineTo(15f, 20f); lineTo(11.5f, 13.5f); close() } }
        Art159.LOCK -> { page(83f, 18f); mark(158f, 106f) { moveTo(6.5f, 11f); lineTo(17.5f, 11f); lineTo(17.5f, 19.5f); lineTo(6.5f, 19.5f); close(); moveTo(8.5f, 11f); lineTo(8.5f, 8f); cubicTo(8.5f, 3.4f, 15.5f, 3.4f, 15.5f, 8f); lineTo(15.5f, 11f) } }
        Art159.OLD -> page(83f, 18f, .55f)
        Art159.FRESH -> { page(83f, 18f); mark(158f, 106f) { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f) } }
    }
} } }

@Composable
internal fun Picture159(kind: Art159, height: Dp, modifier: Modifier = Modifier) =
    Canvas(modifier.fillMaxWidth().height(height)) { art159(kind, Offset(size.width / 2, size.height / 2), minOf(size.height / 140f, size.width / 240f)) }

/** a big card with a picture; [on] null = nothing to tick, it is simply touched */
@Composable
internal fun Choice159(art: Art159, title: String, text: String, on: Boolean?, tag: String, modifier: Modifier = Modifier, picture: Dp = 138.dp, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp); val chosen = on == true
    Box(modifier.clip(shape).background(Brush.linearGradient(if (chosen) listOf(Color(0xFF2B261B), Color(0xFF141311)) else listOf(Color(0xFF1C1C1F), Color(0xFF121214))))
        .border(if (chosen) 2.5.dp else 1.dp, if (chosen) Champagne.Soft else Color(0xFF34343A), shape)
        .clickable(role = if (on == null) Role.Button else Role.RadioButton, onClick = onClick).semantics { if (on != null) selected = on }.testTag(tag)) {
        Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            Picture159(art, picture, Modifier.padding(top = 8.dp))
            Text(title, color = if (chosen) Champagne.Soft else Color.White, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 18.dp))
            Text(text, color = Color(0xFFE8E4DB), fontSize = 16.sp, lineHeight = 21.sp, modifier = Modifier.padding(horizontal = 18.dp).padding(top = 4.dp))
        }
        if (on != null) Tick159(on, Modifier.align(Alignment.TopEnd).padding(13.dp))
    }
}

@Composable
internal fun Tick159(on: Boolean, modifier: Modifier = Modifier, side: Dp = 29.dp) {
    if (on) Box(modifier.size(side).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Check, null, tint = Champagne.Ink, modifier = Modifier.size(side * .66f)) }
    else Box(modifier.size(side).clip(CircleShape).background(Color(0xCC141414)).border(1.5.dp, Color(0xFF8B867A), CircleShape))
}

/** the one main step of a screen */
@Composable
internal fun Gold159(label: String, tag: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp)).champagne(enabled, Color(0xFF2A2A2D)).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 10.dp).testTag(tag), contentAlignment = Alignment.Center) {
        AdaptiveLabel(label, if (enabled) Champagne.Ink else Color(0xFF8A8A8F), Modifier.fillMaxWidth(), maxSp = 18f, minSp = 12f)
    }
}

/** the low bar: a few entries, a line, and the last one (Close) apart */
@Composable
internal fun Bar159(items: List<BarItem157>, last: BarItem157?, tag: String, modifier: Modifier = Modifier, lead: (@Composable RowScope.() -> Unit)? = null, head: (@Composable () -> Unit)? = null) {
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.shadow(10.dp, shape).clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFF5A5038), shape).goldTopLine().testTag(tag)) {
        if (head != null) { head(); Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF2B2B30))) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (lead != null) { lead(); Line157() }
            items.forEach { Entry157(it, "${tag}_${it.key}", Modifier.weight(1f).align(Alignment.Top)) }
            if (last != null) { Line157(); io.github.karlagathon.signumpdf.ui.components.End161(last, "${tag}_${last.key}") }
        }
    }
}

/** the same entries below one another at the side, for a phone lying down */
@Composable
internal fun Side159(items: List<BarItem157>, tag: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
    Column(modifier.width(84.dp).clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFF5A5038), shape).padding(vertical = 2.dp).testTag(tag),
        verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
        items.forEach { Entry157(it, "${tag}_${it.key}", Modifier.fillMaxWidth()) }
    }
}

@Composable
internal fun Seal159(icon: ImageVector, side: Dp = 44.dp) =
    Box(Modifier.size(side).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Champagne.Ink, modifier = Modifier.size(side * .56f)) }

/** one short sentence with a gold sign; touching it does something when [onClick] is given */
@Composable
internal fun Plate159(icon: ImageVector, title: String, sub: String?, tag: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, end: (@Composable () -> Unit)? = null) {
    val shape = RoundedCornerShape(20.dp)
    Row(modifier.clip(shape).background(Color(0xFF17171A)).border(1.dp, Color.White.copy(alpha = .2f), shape).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
        .padding(horizontal = 12.dp, vertical = 9.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Seal159(icon, 40.dp)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(title, color = Color.White, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
            if (sub != null) Text(sub, color = Color(0xFFDEDACF), fontSize = 15.sp, lineHeight = 19.sp)
        }
        end?.invoke()
    }
}
