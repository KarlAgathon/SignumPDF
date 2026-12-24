package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val Blue163 = Color(0xFF2196F3)
internal val Green163 = Color(0xFF22C55E)

/** what somebody who never scanned a card has to do now */
internal enum class Step163 { PLACE, TURN, CLOSER, STILL, SURE }

/** Pure (tested). */
internal object GuideMath163 {
    fun step(seen: Boolean, turn: Boolean, small: Boolean, sure: Boolean): Step163 = when {
        sure -> Step163.SURE
        turn -> Step163.TURN
        !seen -> Step163.PLACE
        small -> Step163.CLOSER
        else -> Step163.STILL
    }

    /** how full the frame is: it grows with the card and is only quite full when the picture is taken */
    fun part(width: Float, step: Step163): Float = when (step) {
        Step163.SURE -> 1f
        Step163.PLACE, Step163.TURN -> 0f
        Step163.CLOSER -> (.12f + .7f * ((width - .1f) / (CARD_LEAST163 - .1f)).coerceIn(0f, 1f))
        Step163.STILL -> .92f
    }

    /** the frame in the picture area: room for the sentence above and, lying down, for a button below */
    fun frame(w: Float, h: Float, ratio: Float, top: Float, bottom: Float): Rect {
        val room = (h - top - bottom).coerceAtLeast(h * .4f)
        val fw = minOf(w * .86f, room * ratio); val fh = fw / ratio; val y = if (h > w) h / 2 else top + room / 2
        return Rect(w / 2 - fw / 2, y - fh / 2, w / 2 + fw / 2, y + fh / 2)
    }
}

/**
 * 1.6.3 (owner 24.12.2026, after his wife and his son tried it: "whoever never used it has to know at once"): white = here goes the card,
 * blue fills the frame while the phone comes nearer and a see-through card grows to show it, green = the picture is taken.
 */
@Composable
internal fun CardGuide163(kind: ScanKind, aspect: Float, quad: FloatArray?, step: Step163, modifier: Modifier = Modifier) {
    val ratio = if (kind == ScanKind.PASSPORT) 125f / 88f else 85.6f / 54f
    val width = quad?.let { q -> (0..3).maxOf { q[it * 2] } - (0..3).minOf { q[it * 2] } } ?: 0f
    val part by animateFloatAsState(GuideMath163.part(width, step), tween(220), label = "part163")
    val still = remember { runCatching { android.provider.Settings.Global.getFloat(io.github.karlagathon.signumpdf.ui.App.appCtx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
    // only while it is needed, so nothing is drawn sixty times a second for no reason
    val move = if (step == Step163.CLOSER && !still) rememberInfiniteTransition(label = "nearer163").animateFloat(0f, 1f, infiniteRepeatable(tween(1250, easing = LinearEasing), RepeatMode.Restart), label = "nearer163") else null
    Canvas(modifier.fillMaxSize().testTag("card_guide163")) {
        val cw: Float; val ch: Float
        if (size.width / size.height > aspect) { ch = size.height; cw = ch * aspect } else { cw = size.width; ch = cw / aspect }
        val o = Offset((size.width - cw) / 2, (size.height - ch) / 2); val lying = size.width > size.height
        val f = GuideMath163.frame(size.width.coerceAtMost(maxOf(cw, size.height * 1.5f)), size.height, ratio, if (lying) 66.dp.toPx() else 0f, if (lying) 68.dp.toPx() else 0f)
            .let { it.translate(Offset(size.width / 2 - it.center.x, 0f)) }
        val r = f.width * .05f; val round = RoundRect(f, CornerRadius(r)); val color = if (step == Step163.SURE) Green163 else Blue163
        clipPath(Path().apply { addRoundRect(round) }, ClipOp.Difference) { drawRect(Color.Black.copy(alpha = .4f)) }
        val empty = step == Step163.PLACE
        drawRoundRect(Color.White, f.topLeft, f.size, CornerRadius(r), style = Stroke(2.5.dp.toPx(), pathEffect = if (empty) PathEffect.dashPathEffect(floatArrayOf(11.dp.toPx(), 8.dp.toPx())) else null))
        if (empty) person163(f)
        // it grows from the middle below to both sides and closes above
        if (part > .01f) for (side in listOf(-1f, 1f)) {
            val whole = Path().apply {
                moveTo(f.center.x, f.bottom); val x = if (side < 0) f.left else f.right
                lineTo(x - side * r, f.bottom); quadraticTo(x, f.bottom, x, f.bottom - r); lineTo(x, f.top + r); quadraticTo(x, f.top, x - side * r, f.top); lineTo(f.center.x, f.top)
            }
            val m = PathMeasure().apply { setPath(whole, false) }; val some = Path()
            if (m.getSegment(0f, m.length * part, some, true)) drawPath(some, color, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val points = quad?.takeIf { it.size == 8 && step != Step163.TURN }?.let { q -> (0 until 4).map { Offset(o.x + q[it * 2] * cw, o.y + q[it * 2 + 1] * ch) } }
        if (points != null) {
            if (step == Step163.CLOSER) nearer163(points, f, move?.value ?: .45f)
            outline163(points, step == Step163.SURE)
        }
        if (step == Step163.SURE) {
            val at = Offset(f.center.x, f.bottom); drawCircle(Green163, 17.dp.toPx(), at); drawCircle(Color.White, 17.dp.toPx(), at, style = Stroke(2.dp.toPx())); val k = 6.dp.toPx()
            drawPath(Path().apply { moveTo(at.x - k * 1.15f, at.y); lineTo(at.x - k * .25f, at.y + k * .85f); lineTo(at.x + k * 1.25f, at.y - k * .8f) }, Color.White, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
    if (step == Step163.TURN) Turn163(modifier)
}

/** the card that turns round: seen from the front, narrow, from the back */
@Composable
private fun Turn163(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "turn163").animateFloat(0f, 1f, infiniteRepeatable(tween(1500, 350, FastOutSlowInEasing), RepeatMode.Restart), label = "turn163")
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(132.dp, 84.dp).testTag("card_turn163")) {
            val a = t.value * Math.PI; val half = (kotlin.math.abs(kotlin.math.cos(a)).toFloat() * size.width / 2).coerceAtLeast(2.dp.toPx()); val c = size.width / 2
            val f = Rect(c - half, 0f, c + half, size.height)
            drawRoundRect(Color.White.copy(alpha = .22f), f.topLeft, f.size, CornerRadius(7.dp.toPx())); drawRoundRect(Color.White, f.topLeft, f.size, CornerRadius(7.dp.toPx()), style = Stroke(2.5.dp.toPx()))
            if (half > size.width * .16f) { if (t.value < .5f) person163(f) else for (k in 0..2) drawLine(Color.White, Offset(f.left + f.width * .1f, size.height * (.3f + .2f * k)), Offset(f.right - f.width * .1f, size.height * (.3f + .2f * k)), 2.5.dp.toPx(), StrokeCap.Round) }
        }
    }
}

/** the place of the photo and of the lines, thin and see-through */
private fun DrawScope.person163(f: Rect) {
    val c = Color.White.copy(alpha = .62f); val w = 2.dp.toPx(); val line = Stroke(w, cap = StrokeCap.Round)
    fun x(k: Float) = f.left + f.width * k
    fun y(k: Float) = f.top + f.height * k
    drawRoundRect(c, Offset(x(.07f), y(.24f)), Size(f.width * .26f, f.height * .54f), CornerRadius(f.width * .02f), style = line)
    drawOval(c, Offset(x(.15f), y(.44f) - f.width * .05f), Size(f.width * .1f, f.width * .1f), style = line)
    drawPath(Path().apply { moveTo(x(.11f), y(.72f)); quadraticTo(x(.2f), y(.52f), x(.29f), y(.72f)) }, c, style = line)
    for ((k, e) in listOf(.32f to .86f, .47f to .74f, .62f to .86f)) drawLine(c, Offset(x(.41f), y(k)), Offset(x(e), y(k)), w, StrokeCap.Round)
}

/** a see-through card that grows out of the real one to the size of the frame: come nearer; [t] 0..1 */
private fun DrawScope.nearer163(card: List<Offset>, f: Rect, t: Float) {
    val l = card.minOf { it.x }; val top = card.minOf { it.y }; val rr = card.maxOf { it.x }; val b = card.maxOf { it.y }; val e = t * t * (3 - 2 * t); val a = minOf(1f, t * 5) * minOf(1f, (1 - t) * 3.2f)
    fun mix(p: Float, q: Float) = p + (q - p) * e
    val g = Rect(mix(l, f.left), mix(top, f.top), mix(rr, f.right), mix(b, f.bottom))
    drawRoundRect(Color.White.copy(alpha = .15f * a), g.topLeft, g.size, CornerRadius(g.width * .05f)); drawRoundRect(Color.White.copy(alpha = .85f * a), g.topLeft, g.size, CornerRadius(g.width * .05f), style = Stroke(2.dp.toPx()))
    val out = (5 + 6 * e).dp.toPx(); val arm = 10.dp.toPx()
    for ((x, y, sx, sy) in listOf(floatArrayOf(g.left, g.top, -1f, -1f), floatArrayOf(g.right, g.top, 1f, -1f), floatArrayOf(g.right, g.bottom, 1f, 1f), floatArrayOf(g.left, g.bottom, -1f, 1f))) {
        val p = Offset(x + sx * out, y + sy * out); if (p.x < f.left - out || p.x > f.right + out) continue
        drawPath(Path().apply { moveTo(p.x - sx * arm, p.y); lineTo(p.x, p.y); lineTo(p.x, p.y - sy * arm) }, Color.White.copy(alpha = a), style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** the sentence for a card: a round sign in the colour of the step, and two or three words */
@Composable
internal fun Say163(step: Step163, line: String, warn: Boolean, tap: Boolean, modifier: Modifier) {
    val (icon: ImageVector, color) = when {
        warn -> Icons.Outlined.Lightbulb to Color.White
        step == Step163.SURE -> Icons.Outlined.Check to Green163
        tap -> Icons.Outlined.TouchApp to Color.White
        step == Step163.TURN -> Icons.Outlined.Flip to Color.White
        step == Step163.CLOSER -> Icons.Outlined.ZoomIn to Blue163
        step == Step163.STILL -> Icons.Outlined.CreditCard to Blue163
        else -> Icons.Outlined.CreditCard to Color.White
    }
    Row(modifier.background(Color(0xC2000000), RoundedCornerShape(26.dp)).padding(start = 8.dp, end = 18.dp, top = 7.dp, bottom = 7.dp).testTag("cam_hint"), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).background(color, CircleShape), contentAlignment = Alignment.Center) { Icon(icon, null, tint = if (color == Color.White) Color(0xFF141414) else Color.White, modifier = Modifier.size(23.dp)) }
        Text(line, color = Color.White, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, style = TextStyle(lineBreak = LineBreak.Heading, hyphens = Hyphens.None), modifier = Modifier.padding(start = 11.dp).weight(1f, fill = false))
    }
}
