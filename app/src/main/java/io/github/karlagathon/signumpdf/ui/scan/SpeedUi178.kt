package io.github.karlagathon.signumpdf.ui.scan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.drawText
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.scan.Speed178
import io.github.karlagathon.signumpdf.ui.theme.champagne

internal val Speed178.title: Int get() = when (this) { Speed178.FAST -> R.string.speed178_fast; Speed178.NORMAL -> R.string.speed178_normal; Speed178.CALM -> R.string.speed178_calm; Speed178.SLOW -> R.string.speed178_slow }

/** 0.8 s, written as people write numbers in this language */
@Composable
internal fun Speed178.time(): String { val l = LocalConfiguration.current.locales[0]; return stringResource(R.string.speed178_sec, String.format(l, "%.1f", rest / 10f)) }

/** a small speedometer; its needle shows the step */
@Composable
internal fun Gauge178(speed: Speed178, color: Color, modifier: Modifier) = Canvas(modifier) {
    val line = size.minDimension * .085f; val r = size.minDimension * .40f; val m = Offset(size.width / 2, size.height * .60f)
    drawArc(color, 160f, 220f, false, Offset(m.x - r, m.y - r), Size(2 * r, 2 * r), style = Stroke(line, cap = StrokeCap.Round))
    val a = Math.toRadians(when (speed) { Speed178.FAST -> -15.0; Speed178.NORMAL -> -62.0; Speed178.CALM -> -118.0; Speed178.SLOW -> -165.0 })
    drawLine(color, m, Offset(m.x + (kotlin.math.cos(a) * r * .62).toFloat(), m.y + (kotlin.math.sin(a) * r * .62).toFloat()), line, StrokeCap.Round)
    drawCircle(color, line * .95f, m)
}

/**
 * 1.8.1 (mockup "Brzina", owner 27.12.2026): how long it lies still before the picture and how long the finished scan is shown after it, in one panel:
 * below each other upright, side by side where there is room. All boxes of a row have the same size. It stays open while choosing; a touch beside it closes it.
 */
@Composable
internal fun BoxScope.SpeedPanel178(now: Speed178, onClose: () -> Unit, after: Int = 0, onAfter: (Int) -> Unit = {}, onPick: (Speed178) -> Unit) {
    BackHandler { onClose() }
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = onClose))
    val s = RoundedCornerShape(26.dp); val grow = LocalDensity.current.fontScale.coerceIn(1f, 1.4f); val l = LocalConfiguration.current.locales[0]
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.align(Alignment.BottomCenter).padding(10.dp)) {
        val two = maxWidth >= 480.dp
        Column(Modifier.widthIn(max = if (two) 720.dp else 560.dp).fillMaxWidth().clip(s).background(Brush.verticalGradient(listOf(Color(0xFF1E1D1B), Color(0xFF121214)))).border(1.2.dp, Gold150, s)
            .clickable(remember { MutableInteractionSource() }, null) {}.verticalScroll(rememberScrollState()).padding(if (two) 12.dp else 14.dp).testTag("speed178_panel")) {
            val whatAfter = when (after) { 0 -> stringResource(R.string.d160_after_off); -1 -> stringResource(R.string.d160_after_wait_short); else -> stringResource(R.string.speed178_sec, String.format(l, "%d", after)) }
            // what happens, in one line: it lies still, the picture, the scan is shown
            Row(Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, bottom = if (two) 8.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Description, null, tint = Gold150, modifier = Modifier.size(20.dp)); FlowText181(now.time())
                FlowLine181(true, Modifier.weight(1f)); Box(Modifier.size(36.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.PhotoCamera, null, tint = Ink181, modifier = Modifier.size(20.dp)) }; FlowLine181(false, Modifier.weight(1f))
                Icon(Icons.Outlined.Visibility, null, tint = Gold150, modifier = Modifier.size(20.dp)); FlowText181(whatAfter)
            }
            val before: @Composable (Modifier) -> Unit = { m -> Half181(R.string.time181_before, R.string.speed178_sub, m) {
                Steps181(Speed178.entries.map { v -> Step181("speed178_${v.name.lowercase()}", String.format(l, "%.1f", v.rest / 10f), stringResource(v.title), v == now) { onPick(v) } }, grow) } }
            val later: @Composable (Modifier) -> Unit = { m -> Half181(R.string.time181_after, R.string.time181_after_sub, m) {
                Steps181(AFTER160.map { v -> Step181("after181_$v", if (v < 0) "\u221E" else String.format(l, "%d", v), stringResource(when (v) { 0 -> R.string.d160_after_off; -1 -> R.string.d160_after_wait_short; else -> R.string.time181_s }), v == after) { onAfter(v) } }, grow) } }
            if (two) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) { before(Modifier.weight(1f).fillMaxHeight()); later(Modifier.weight(1f).fillMaxHeight()) }
            else { before(Modifier.fillMaxWidth()); androidx.compose.foundation.layout.Spacer(Modifier.height(14.dp)); later(Modifier.fillMaxWidth()) }
        }
    }
}

private val Ink181 = Color(0xFF18140C)
private class Step181(val tag: String, val number: String, val word: String, val on: Boolean, val run: () -> Unit)

@Composable private fun FlowText181(t: String) = Text(t, color = Gold150, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 6.dp))

/** a thin gold line that grows brighter towards the picture */
@Composable
private fun FlowLine181(toPicture: Boolean, modifier: Modifier) { val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val c = listOf(Gold150.copy(alpha = .2f), Gold150); Box(modifier.padding(horizontal = 9.dp).height(2.dp).background(Brush.horizontalGradient(if (toPicture != rtl) c else c.reversed()), CircleShape)) }

@Composable
private fun Half181(title: Int, sub: Int, modifier: Modifier, steps: @Composable () -> Unit) = Column(modifier, verticalArrangement = Arrangement.SpaceBetween) {
    Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 7.dp)) {
        Text(stringResource(title), color = Color.White, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
        Text(stringResource(sub), color = Color(0xFFBDB9B0), fontSize = 13.sp, lineHeight = 16.sp) }
    steps()
}

@Composable
private fun Steps181(steps: List<Step181>, grow: Float) {
    val s = RoundedCornerShape(18.dp); val b = RoundedCornerShape(14.dp)
    // whole pixels: with a share of the width one box could be a pixel wider than its neighbour. The width is asked in a layout, because [Half181] is measured beside its neighbour first
    androidx.compose.ui.layout.Layout({ steps.forEach { v ->
        Column(Modifier.clip(b).then(if (v.on) Modifier.champagne() else Modifier).clickable(role = Role.RadioButton, onClick = v.run).semantics(mergeDescendants = true) { selected = v.on }.testTag(v.tag),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Word181(v.number, if (v.on) Ink181 else Color.White, 20f, 13f, FontWeight.SemiBold)
            Word181(v.word, if (v.on) Color(0xFF40351D) else Color(0xFFB4B0A7), 12f, 7f, FontWeight.Normal)
        } } }, Modifier.fillMaxWidth().background(Color(0xFF0A0A0B), s).border(1.dp, Color(0xFF322F28), s).padding(4.dp)) { m, c ->
        val wide = c.maxWidth / m.size; val high = (56.dp * grow).roundToPx(); val rest = c.maxWidth - wide * m.size
        val p = m.map { it.measure(androidx.compose.ui.unit.Constraints.fixed(wide, high)) }
        layout(c.maxWidth, high) { p.forEachIndexed { i, x -> x.placeRelative(rest / 2 + i * wide, 0) } }
    }
}

/** one line that gets smaller until it fits; without subcomposition, so its height can be asked for */
@Composable
private fun Word181(t: String, color: Color, wish: Float, least: Float, weight: FontWeight) {
    val most = wish * minOf(1f, 1.4f / LocalDensity.current.fontScale) // the box grows with the letters only so far
    val measurer = androidx.compose.ui.text.rememberTextMeasurer(); val base = androidx.compose.material3.LocalTextStyle.current.copy(fontWeight = weight, color = color, letterSpacing = 0.sp)
    androidx.compose.foundation.layout.Spacer(Modifier.fillMaxWidth().semantics { this.text = androidx.compose.ui.text.AnnotatedString(t) }.layout { m, c ->
        val h = measurer.measure(t, base.copy(fontSize = most.sp), maxLines = 1).size.height; val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(c.maxWidth, h)); layout(c.maxWidth, h) { p.place(0, 0) }
    }.drawBehind {
        var sp = most; var r = measurer.measure(t, base.copy(fontSize = sp.sp), softWrap = false, maxLines = 1); val room = size.width - 4.dp.toPx()
        while (r.size.width > room && sp > least) { sp -= .5f; r = measurer.measure(t, base.copy(fontSize = sp.sp), softWrap = false, maxLines = 1) }
        drawText(r, topLeft = Offset((size.width - r.size.width) / 2, (size.height - r.size.height) / 2))
    })
}
