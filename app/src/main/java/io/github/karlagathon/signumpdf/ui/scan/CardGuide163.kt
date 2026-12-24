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

    /**
     * Where the frame stands and where the drawing stands. The frame lies in what the camera sees ([seen]), as near to its middle as it
     * can, because there the card is enlarged; the drawing gets at least [need] below it, or beside it when the phone lies down, and may
     * stand beside the picture. Never one over the other, both free of the sentence ([top]) and of a button ([bottom]).
     */
    fun places(w: Float, h: Float, seen: Rect, ratio: Float, top: Float, bottom: Float, gap: Float, need: Float): Pair<Rect, Rect> {
        val low = h - bottom; val upper = maxOf(top, seen.top + gap / 2)
        if (h > w) {
            val fw = minOf(seen.width * .88f, (low - upper - gap - need).coerceAtLeast(h * .2f) * ratio); val fh = fw / ratio
            val y = minOf(seen.center.y - fh / 2, low - need - gap - fh).coerceAtLeast(upper); val x = seen.center.x - fw / 2
            return Rect(x, y, x + fw, y + fh) to Rect(w * .05f, y + fh + gap, w * .95f, low)
        }
        val side = minOf(need * 1.22f, w * .36f); val left = seen.left + gap / 2; val right = minOf(seen.right - gap / 2, w - side - gap)
        val room = low - top; val fw = minOf(right - left, room * ratio); val fh = fw / ratio; val y = (seen.center.y - fh / 2).coerceIn(top, maxOf(top, low - fh)); val x = right - fw
        return Rect(x, y, x + fw, y + fh) to Rect(right + gap, top, minOf(w - gap / 4, right + gap + side * 1.25f), low)
    }
}

/**
 * 1.6.3 (owner 24.12.2026, after people who had never used it tried it: "whoever never used it has to know at once"): white = here goes the card,
 * blue fills the frame while the phone comes nearer and a drawing beside it shows how, green = the picture is taken. Nothing ever covers the card.
 */
@Composable
internal fun CardGuide163(kind: ScanKind, aspect: Float, quad: FloatArray?, step: Step163, button: Boolean = false, modifier: Modifier = Modifier) {
    val ratio = if (kind == ScanKind.PASSPORT) 125f / 88f else 85.6f / 54f
    val width = quad?.let { q -> (0..3).maxOf { q[it * 2] } - (0..3).minOf { q[it * 2] } } ?: 0f
    val part by animateFloatAsState(GuideMath163.part(width, step), tween(220), label = "part163")
    val still = remember { runCatching { android.provider.Settings.Global.getFloat(io.github.karlagathon.signumpdf.ui.App.appCtx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
    val near by animateFloatAsState(when (step) { Step163.CLOSER -> ((width - .1f) / (CARD_LEAST163 - .1f)).coerceIn(0f, 1f) * .8f; Step163.STILL, Step163.SURE -> 1f; else -> 0f }, tween(260), label = "near163")
    // only while it is needed, so nothing is drawn sixty times a second for no reason
    val move = if (step == Step163.CLOSER && !still) rememberInfiniteTransition(label = "nearer163").animateFloat(0f, 1f, infiniteRepeatable(tween(1250, easing = LinearEasing), RepeatMode.Restart), label = "nearer163") else null
    val turn = if (step == Step163.TURN && !still) rememberInfiniteTransition(label = "turn163").animateFloat(0f, 1f, infiniteRepeatable(tween(1500, 350, FastOutSlowInEasing), RepeatMode.Restart), label = "turn163") else null
    Canvas(modifier.fillMaxSize().testTag("card_guide163")) {
        val cw: Float; val ch: Float
        if (size.width / size.height > aspect) { ch = size.height; cw = ch * aspect } else { cw = size.width; ch = cw / aspect }
        val o = Offset((size.width - cw) / 2, (size.height - ch) / 2)
        val (f, d) = GuideMath163.places(size.width, size.height, Rect(o, Size(cw, ch)), ratio, 72.dp.toPx(), (if (size.height > size.width) 72 else if (button) 70 else 14).dp.toPx(), 16.dp.toPx(), 168.dp.toPx())
        val r = f.width * .05f; val round = RoundRect(f, CornerRadius(r * .8f)); val color = if (step == Step163.SURE) Green163 else Blue163
        clipPath(Path().apply { addRoundRect(round) }, ClipOp.Difference) { drawRect(Color.Black.copy(alpha = .4f)) }
        val empty = step == Step163.PLACE
val edge = Path().apply { moveTo(f.left + r, f.top); lineTo(f.right - r, f.top); quadraticTo(f.right, f.top, f.right, f.top + r); lineTo(f.right, f.bottom - r); quadraticTo(f.right, f.bottom, f.right - r, f.bottom)
            lineTo(f.left + r, f.bottom); quadraticTo(f.left, f.bottom, f.left, f.bottom - r); lineTo(f.left, f.top + r); quadraticTo(f.left, f.top, f.left + r, f.top); close() }
        drawPath(edge, Color.White, style = Stroke(1.8.dp.toPx(), pathEffect = if (empty) PathEffect.dashPathEffect(floatArrayOf(11.dp.toPx(), 8.dp.toPx())) else null))
        if (empty) person163(f)
        // it grows from the middle below to both sides and closes above
        if (part > .01f) for (side in listOf(-1f, 1f)) {
            val whole = Path().apply {
                moveTo(f.center.x, f.bottom); val x = if (side < 0) f.left else f.right
                lineTo(x - side * r, f.bottom); quadraticTo(x, f.bottom, x, f.bottom - r); lineTo(x, f.top + r); quadraticTo(x, f.top, x - side * r, f.top); lineTo(f.center.x, f.top)
            }
            val m = PathMeasure().apply { setPath(whole, false) }; val some = Path()
            if (m.getSegment(0f, m.length * part, some, true)) drawPath(some, color, style = Stroke(3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val points = quad?.takeIf { it.size == 8 && step != Step163.TURN }?.let { q -> (0 until 4).map { Offset(o.x + q[it * 2] * cw, o.y + q[it * 2 + 1] * ch) } }
        if (points != null) {
            outline163(points, step == Step163.SURE)
        }
        // the real card is never covered: when it lies where the drawing stands, the drawing is not there
        val free = points == null || points.maxOf { it.y } < d.top + 16.dp.toPx() || points.minOf { it.y } > d.bottom || points.maxOf { it.x } < d.left + 16.dp.toPx() || points.minOf { it.x } > d.right
        if (free) when (step) {
            Step163.CLOSER, Step163.STILL, Step163.SURE -> scene163(d, near, move?.value ?: 0f, step)
            Step163.TURN -> turning163(d, turn?.value ?: .3f)
            Step163.PLACE -> scene163(d, 0f, 0f, step)
        }
        if (step == Step163.SURE) {
            val at = Offset(f.center.x, f.bottom); drawCircle(Green163, 17.dp.toPx(), at); drawCircle(Color.White, 17.dp.toPx(), at, style = Stroke(2.dp.toPx())); val k = 6.dp.toPx()
            drawPath(Path().apply { moveTo(at.x - k * 1.15f, at.y); lineTo(at.x - k * .25f, at.y + k * .85f); lineTo(at.x + k * 1.25f, at.y - k * .8f) }, Color.White, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** the card that turns round: seen from the front, narrow, from the back */
private fun DrawScope.turning163(d: Rect, t: Float) {
    val h = minOf(d.height * .62f, d.width * .34f); val w = h * 1.585f; val half = (kotlin.math.abs(kotlin.math.cos(t * Math.PI)).toFloat() * w / 2).coerceAtLeast(2.dp.toPx())
    val f = Rect(d.center.x - half, d.center.y - h / 2, d.center.x + half, d.center.y + h / 2); val r = CornerRadius(h * .08f)
    drawRoundRect(if (t < .5f) Color(0xFFDFE9EF) else Color(0xFF5D7590), f.topLeft, f.size, r); drawRoundRect(Color.White, f.topLeft, f.size, r, style = Stroke(2.dp.toPx()))
    if (half > w * .16f) { val c = if (t < .5f) Color(0xFF6D7D87) else Color(0xFFE6E0D0); val x = f.left; val k = f.width
        if (t < .5f) drawRect(Color(0xFF8FA3AF), Offset(x + k * .09f, f.top + h * .28f), Size(k * .24f, h * .48f))
        for (j in 0..2) drawLine(c, Offset(x + k * (if (t < .5f) .42f else .1f), f.top + h * (.36f + .17f * j)), Offset(x + k * .9f, f.top + h * (.36f + .17f * j)), h * .06f, StrokeCap.Round) }
    // round it goes
    val a = h * .2f; for (side in listOf(-1f, 1f)) { val x = d.center.x + side * (w / 2 + a * 1.7f); val y = d.center.y - side * h * .02f
        drawPath(Path().apply { moveTo(x - side * a * .5f, y + side * a * 1.5f); quadraticTo(x + side * a * 1.1f, y, x - side * a * .5f, y - side * a * 1.5f) }, Color.White, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        val e = Offset(x - side * a * .5f, y - side * a * 1.5f); drawPath(Path().apply { moveTo(e.x + side * a * .75f, e.y - side * a * .05f); lineTo(e.x, e.y); lineTo(e.x + side * a * .22f, e.y + side * a * .8f) }, Color.White, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)) }
}

/**
 * What the hand has to do (owner 24.12.2026, chosen "A", with the ruler: "A2"): the telephone, held flat, comes down to the card on the table. [near] 0 = far .. 1 = right,
 * [t] = the little push downwards that is repeated.
 */
private fun DrawScope.scene163(d: Rect, near: Float, t: Float, step: Step163) {
    val k = minOf(d.height / 196f, d.width / 240f); if (k <= 0f) return
    val cx = d.center.x; val col = when (step) { Step163.SURE -> Green163; Step163.PLACE -> Color.White; else -> Blue163 }
    val push = if (step == Step163.CLOSER) kotlin.math.sin(t * Math.PI).toFloat() else 0f
    val low = d.top + (d.height + 196f * k) / 2 - 22f * k; val high = low - 146f * k; val right = low - 50f * k; val y = high + (right - high) * near + push * 9f * k
    /** a flat thing seen a little from above: [a] half its width, [b] half its depth */
    fun plane(o: Offset, a: Float, b: Float, x0: Float = -1f, x1: Float = 1f, y0: Float = -1f, y1: Float = 1f) = Path().apply { fun p(u: Float, v: Float) = Offset(o.x + a * u - b * 1.29f * v, o.y + b * v)
        p(x0, y0).let { moveTo(it.x, it.y) }; p(x1, y0).let { lineTo(it.x, it.y) }; p(x1, y1).let { lineTo(it.x, it.y) }; p(x0, y1).let { lineTo(it.x, it.y) }; close() }
    fun line(w: Float) = Stroke(w * k, join = StrokeJoin.Round, cap = StrokeCap.Round)
    fun card(o: Offset, a: Float, b: Float, w: Float) { val p = plane(o, a, b); drawPath(p, Color(0xFFDFE9EF)); drawPath(plane(o, a, b, -.82f, -.32f, -.55f, .55f), Color(0xFF8FA3AF)); drawPath(p, col, style = line(w)) }
    val table = Offset(cx, low); val phone = Offset(cx, y)
    // what the camera sees
    drawPath(Path().apply { moveTo(cx - 50f * k, y + 18f * k); lineTo(cx + 48f * k, y + 18f * k); lineTo(cx + 62f * k, low - 8f * k); lineTo(cx - 62f * k, low - 8f * k); close() }, col.copy(alpha = .17f))
    card(table, 64f * k, 15f * k, 2.6f)
    for ((j, e) in listOf(.86f, .62f, .84f).withIndex()) { val v = -.5f + .5f * j; val b = 15f * k; drawLine(Color(0xFF6D7D87), Offset(cx + 64f * k * -.12f - b * 1.29f * v, low + b * v), Offset(cx + 64f * k * e - b * 1.29f * v, low + b * v), 2.6f * k, StrokeCap.Round) }
    // the telephone: a dark plate with an edge, and the card on its screen, larger the nearer it is
    val a = 60f * k; val b = 17f * k; val thick = 6f * k
    drawPath(Path().apply { moveTo(phone.x - a - b * 1.29f, y + b); lineTo(phone.x + a - b * 1.29f, y + b); lineTo(phone.x + a + b * 1.29f, y - b); lineTo(phone.x + a + b * 1.29f, y - b + thick); lineTo(phone.x + a - b * 1.29f, y + b + thick); lineTo(phone.x - a - b * 1.29f, y + b + thick); close() }.also { drawPath(it, Color(0xFF3B3B42)) }, Color.White, style = line(2f))
    plane(phone, a, b).let { drawPath(it, Color(0xFF0D0D0F)); drawPath(it, Color.White, style = line(2.8f)) }; drawPath(plane(phone, a * .87f, b * .72f), Color(0xFF4A3A2C))
    if (step != Step163.PLACE) (.32f + .46f * near).let { card(phone, a * it, b * it * .84f, 2.2f) }
    if (step == Step163.CLOSER) { val x = cx - 100f * k; val m = (high + right) / 2 + 12f * k + push * 7f * k
        drawPath(Path().apply { moveTo(x, m - 24f * k); lineTo(x, m + 22f * k); moveTo(x - 14f * k, m + 9f * k); lineTo(x, m + 24f * k); lineTo(x + 14f * k, m + 9f * k) }, Blue163, style = line(7f)) }
    // the ruler beside it (chosen by somebody who sees the app for the first time): the point goes down with the telephone, green = here it is right
    if (step != Step163.PLACE) { val x = cx + 104f * k; val w = 8f * k; val from = right - 16f * k
        drawLine(Color.White.copy(alpha = .4f), Offset(x, high), Offset(x, from), w, StrokeCap.Round); drawLine(Green163, Offset(x, from), Offset(x, low), w, StrokeCap.Round)
        val p = Offset(x, y + 4f * k); drawCircle(col, 11f * k, p); drawCircle(Color.White, 11f * k, p, style = line(2.6f)) }
    if (step == Step163.SURE) { val p = Offset(cx + 66f * k, y - 20f * k); drawCircle(Green163, 16f * k, p); drawCircle(Color.White, 16f * k, p, style = line(2.2f))
        drawPath(Path().apply { moveTo(p.x - 7.5f * k, p.y); lineTo(p.x - 2f * k, p.y + 5.5f * k); lineTo(p.x + 8f * k, p.y - 5.5f * k) }, Color.White, style = line(3.4f)) }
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
