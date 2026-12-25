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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val Blue163 = Color(0xFF2196F3)
internal val Green163 = Color(0xFF22C55E)

/** what somebody who never scanned a card has to do now */
internal enum class Step164 { PLACE, CLOSER, STILL, SURE, TAKEN, TURN }

/** Pure (tested). */
internal object GuideMath164 {
    fun step(seen: Boolean, turn: Boolean, small: Boolean, sure: Boolean, taken: Boolean): Step164 = when {
        taken -> Step164.TAKEN
        sure -> Step164.SURE
        turn -> Step164.TURN
        !seen -> Step164.PLACE
        small -> Step164.CLOSER
        else -> Step164.STILL
    }

    /**
     * A nearer card has more dots for its small print. Under 40 % of the width it is not taken; up to 55 % the person is asked for a moment
     * to come closer and gets the sharper picture, but is never kept waiting by it. [seen] = for how long the card has been in sight.
     */
    fun closer(width: Float, seen: Long): Boolean = width < CARD_LEAST163 || (width < GOOD && seen < ASK)
    const val GOOD = .55f
    const val ASK = 1_200L

    /** the corners so that the long side of the card is the first one, however the card lies: the drawing turns with it */
    fun along(p: List<Offset>): List<Offset> {
        val a = (p[1] - p[0]).getDistance() + (p[2] - p[3]).getDistance(); val b = (p[3] - p[0]).getDistance() + (p[2] - p[1]).getDistance()
        return if (a >= b) p else listOf(p[3], p[0], p[1], p[2])
    }

    /** a place on the card, 0..1 from its left and from its top, seen as askew as the card lies there */
    fun at(p: List<Offset>, u: Float, v: Float): Offset = (p[0] * (1 - u) + p[1] * u) * (1 - v) + (p[3] * (1 - u) + p[2] * u) * v
}

/**
 * The outline that is shown follows the card at once. The one that decides about the picture is calmer and comes a little later
 * (owner's video 24.12.2026: the line lay beside the card while the telephone moved); that one stays as it is. Pure (tested).
 */
internal class Follow164 {
    private var last: FloatArray? = null
    private var at = 0L
    fun feed(q: FloatArray?, now: Long): FloatArray? {
        val before = last
        if (q == null || q.size != 8) { if (now - at > HOLD) last = null; return last }
        at = now
        if (before == null) { last = q.copyOf(); return last }
        val far = q.indices.maxOf { kotlin.math.abs(q[it] - before[it]) }
        // a hand that trembles does not make the line tremble; a movement is followed quite
        val part = if (far >= MOVES) 1f else .35f + .65f * (far / MOVES)
        last = FloatArray(8) { before[it] + (q[it] - before[it]) * part }
        return last
    }
    fun reset() { last = null; at = 0L }
    companion object { const val HOLD = 260L; const val MOVES = .015f }
}

/**
 * The card that turns is only drawn while the front still lies there. As soon as the hand takes the card, the drawing is gone and never
 * covers the back; only when the same side lies there again for a while it is shown once more. Pure (tested).
 */
internal class TurnShown164 {
    private var first: FloatArray? = null
    private var lifted = false
    private var back = 0L
    fun feed(turn: Boolean, q: FloatArray?, now: Long): Boolean {
        if (!turn) { first = null; lifted = false; back = 0L; return false }
        if (q == null) { if (first != null) lifted = true; back = 0L; return false }
        val f = first ?: q.copyOf().also { first = it }
        if (!lifted && q.indices.maxOf { kotlin.math.abs(q[it] - f[it]) } > .16f) { lifted = true; back = 0L }
        if (!lifted) return true
        if (back == 0L) back = now
        if (now - back >= AGAIN) { lifted = false; first = q.copyOf(); return true }
        return false
    }
    companion object { const val AGAIN = 2_600L }
}

/**
 * "Turn the card" is said calmly: while the hand turns the card, the camera sees now the one side and now the other (his report 24.12.2026:
 * eight times in three seconds). Only what stays for a moment counts, and with no card in sight nothing changes. Pure (tested).
 */
internal class Settle164 {
    private var on = false
    private var since = 0L
    /** [back] = the back side is wanted, [front] = this looks like the front, null = no card is seen */
    fun feed(back: Boolean, front: Boolean?, now: Long): Boolean {
        if (!back) { on = false; since = 0L; begun = false; return false }
        if (!begun) { begun = true; on = true; since = 0L; return true }
        if (front == null || front == on) { since = 0L; return on }
        if (since == 0L) since = now
        if (now - since >= (if (on) 350L else 1_200L)) { on = front; since = 0L }
        return on
    }
    private var begun = false
}

@Composable
private fun still164(): Boolean = remember { runCatching { android.provider.Settings.Global.getFloat(io.github.karlagathon.signumpdf.ui.App.appCtx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }

/**
 * 1.6.4 (owner and his wife 24.12.2026: "too much information", "the guide has to be on the card itself"): there is one outline only and it
 * lies on the card, however askew the card lies. An empty place is shown only until a card is seen. What to do stands below the picture
 * (Say164), never over it. [hidden] = how much of the height is not seen, half above and half below.
 */
@Composable
internal fun CardGuide164(kind: ScanKind, aspect: Float, quad: FloatArray?, step: Step164, turning: Boolean = step == Step164.TURN, hidden: Float = 0f, modifier: Modifier = Modifier) {
    val ratio = if (kind == ScanKind.PASSPORT) 125f / 88f else 85.6f / 54f
    val still = still164()
    val empty by animateFloatAsState(if (step == Step164.PLACE && quad == null) 1f else 0f, tween(260), label = "empty164")
    val dark by animateFloatAsState(if (quad != null) 1f else 0f, tween(260), label = "dark164")
    // only while it is needed, so nothing is drawn sixty times a second for no reason
    val turn = if (turning && quad != null && !still) rememberInfiniteTransition(label = "turn164").animateFloat(0f, 1f, infiniteRepeatable(tween(2600, 700, FastOutSlowInEasing), RepeatMode.Restart), label = "turn164") else null
    Canvas(modifier.fillMaxSize().testTag("card_guide164")) {
        val cw: Float; val ch: Float
        if (size.width / size.height > aspect) { ch = size.height; cw = ch * aspect } else { cw = size.width; ch = cw / aspect }
        val o = Offset((size.width - cw) / 2, (size.height - ch) / 2)
        if (empty > .01f) {
            val high = minOf(ch, size.height - hidden); val w = minOf(cw * .82f, high * .82f * ratio); val h = w / ratio; val at = Offset(size.width / 2 - w / 2, size.height / 2 - h / 2); val r = CornerRadius(w * .045f)
            drawRoundRect(Color.White.copy(alpha = .08f * empty), at, Size(w, h), r)
            drawRoundRect(Color.Black.copy(alpha = .35f * empty), at, Size(w, h), r, style = Stroke(4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(11.dp.toPx(), 8.dp.toPx()))))
            drawRoundRect(Color.White.copy(alpha = empty), at, Size(w, h), r, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(11.dp.toPx(), 8.dp.toPx()))))
        }
        val p = quad?.takeIf { it.size == 8 }?.let { q -> (0 until 4).map { Offset(o.x + q[it * 2] * cw, o.y + q[it * 2 + 1] * ch) } } ?: return@Canvas
        val card = Path().apply { moveTo(p[0].x, p[0].y); for (i in 1..3) lineTo(p[i].x, p[i].y); close() }
        clipPath(card, ClipOp.Difference) { drawRect(Color.Black.copy(alpha = .34f * dark)) }
        when {
            turning -> turning164(GuideMath164.along(p), turn?.value ?: .28f)
            step == Step164.TURN -> Unit   // the hand has the card: nothing is drawn over it
            else -> outline163(p, step == Step164.SURE || step == Step164.TAKEN)
        }
    }
}

/** the card turns round in its own place: from the front, narrow, from the back */
private fun DrawScope.turning164(p: List<Offset>, t: Float) {
    val c = kotlin.math.cos(t * Math.PI).toFloat(); val front = c >= 0f; val k = kotlin.math.abs(c).coerceAtLeast(.02f)
    fun shape(k: Float, u0: Float, v0: Float, u1: Float, v1: Float, r: Float = 0f): Path { val a = 85.6f / 54f
        fun m(u: Float, v: Float) = GuideMath164.at(p, .5f + (u - .5f) * k, v)
        return Path().apply {
            fun to(o: Offset) { lineTo(o.x, o.y) }
            fun bend(x: Offset, y: Offset) { quadraticTo(x.x, x.y, y.x, y.y) }
            val rv = r * a
            m(u0 + r, v0).let { moveTo(it.x, it.y) }; to(m(u1 - r, v0)); bend(m(u1, v0), m(u1, v0 + rv)); to(m(u1, v1 - rv)); bend(m(u1, v1), m(u1 - r, v1)); to(m(u0 + r, v1)); bend(m(u0, v1), m(u0, v1 - rv)); to(m(u0, v0 + rv)); bend(m(u0, v0), m(u0 + r, v0)); close() } }
    drawPath(shape(1f, 0f, 0f, 1f, 1f, .045f), Color.Black.copy(alpha = .62f))
    val whole = shape(k, 0f, 0f, 1f, 1f, .045f)
    if (front) {
        drawPath(whole, Color(0xFFCFDBE2)); drawPath(shape(k, .06f, .1f, .56f, .18f), Color(0xFF5B7382)); drawPath(shape(k, .06f, .28f, .33f, .84f, .015f), Color(0xFF93A4AE))
        val head = Path().apply { for (i in 0..24) { val w = i / 24f * 2 * Math.PI; val q = GuideMath164.at(p, .5f + (.195f + .055f * kotlin.math.cos(w).toFloat() - .5f) * k, .47f + .087f * kotlin.math.sin(w).toFloat()); if (i == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) }; close() }
        val body = Path().apply { for (i in 0..16) { val w = Math.PI * (1 - i / 16.0); val q = GuideMath164.at(p, .5f + (.195f + .1f * kotlin.math.cos(w).toFloat() - .5f) * k, .84f - .19f * kotlin.math.sin(w).toFloat()); if (i == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) }; close() }
        drawPath(head, Color(0xFF6D828E)); drawPath(body, Color(0xFF6D828E))
        for ((i, e) in listOf(.72f, .9f, .9f, .72f).withIndex()) (.3f + .15f * i).let { drawPath(shape(k, .4f, it, e, it + .055f), Color(0xFF6B6B6B)) }
    } else {
        drawPath(whole, Color(0xFF5D7590)); drawPath(shape(k, .25f, .13f, .75f, .33f), Color(0xFFE6E0D0))
        for (i in 0..3) (.45f + .13f * i).let { drawPath(shape(k, .07f, it, .93f, it + .075f), Color(0xFFE6E0D0)) }
    }
    drawPath(whole, Color.White, style = Stroke(2.2.dp.toPx(), join = StrokeJoin.Round))
}

/** the telephone comes down to the card: the only small picture, because nothing in the camera picture shows this */
@Composable
private fun Nearer164(modifier: Modifier) {
    val move = if (still164()) null else rememberInfiniteTransition(label = "nearer164").animateFloat(0f, 1f, infiniteRepeatable(tween(1250, easing = LinearEasing), RepeatMode.Restart), label = "nearer164")
    Canvas(modifier) {
        val k = minOf(size.width / 118f, size.height / 84f); val t = move?.value ?: .25f; val push = kotlin.math.sin(t * Math.PI).toFloat()
        withTransform({ translate((size.width - 118f * k) / 2, (size.height - 84f * k) / 2); scale(k, k, Offset.Zero) }) {
            fun plane(x: Float, y: Float, a: Float, b: Float, u0: Float = -1f, u1: Float = 1f, v0: Float = -1f, v1: Float = 1f) = Path().apply { fun q(u: Float, v: Float) = Offset(x + a * u - b * 1.3f * v, y + b * v)
                q(u0, v0).let { moveTo(it.x, it.y) }; q(u1, v0).let { lineTo(it.x, it.y) }; q(u1, v1).let { lineTo(it.x, it.y) }; q(u0, v1).let { lineTo(it.x, it.y) }; close() }
            fun line(w: Float) = Stroke(w, join = StrokeJoin.Round, cap = StrokeCap.Round)
            fun card(x: Float, y: Float, a: Float, b: Float, w: Float) { plane(x, y, a, b).let { drawPath(it, Color(0xFFDFE9EF)) }; drawPath(plane(x, y, a, b, -.8f, -.3f, -.5f, .5f), Color(0xFF8FA3AF)); drawPath(plane(x, y, a, b), Blue163, style = line(w)) }
            card(67f, 71f, 35f, 9f, 2.4f)
            for (v in listOf(-.4f, .05f, .5f)) drawLine(Color(0xFF6D7D87), Offset(67f - 3f - 9f * 1.3f * v, 71f + 9f * v), Offset(67f + 27f - 9f * 1.3f * v, 71f + 9f * v), 1.8f, StrokeCap.Round)
            val y = 20f + 20f * push
            drawPath(plane(67f, y + 5f, 34f, 10f), Color(0xFF3B3B42)); drawPath(plane(67f, y + 5f, 34f, 10f), Color.White, style = line(1.8f))
            drawPath(plane(67f, y, 34f, 10f), Color(0xFF0D0D0F)); drawPath(plane(67f, y, 34f, 10f), Color.White, style = line(2.2f)); drawPath(plane(67f, y, 29f, 7f), Color(0xFF4A3A2C)); card(67f, y, 13f + 8f * push, 3.4f + 2f * push, 1.6f)
            val m = 34f + 9f * push; drawPath(Path().apply { moveTo(9f, m - 17f); lineTo(9f, m + 15f); moveTo(1f, m + 7f); lineTo(9f, m + 16f); lineTo(17f, m + 7f) }, Blue163, style = line(4.6f))
        }
    }
}

/** what to do, large, in the one place below the picture; whatever the size of the letters is, no word is broken and nothing is cut */
@Composable
internal fun Say164(step: Step164, line: String, modifier: Modifier) {
    BoxWithConstraints(modifier.testTag("say164"), contentAlignment = Alignment.Center) {
        val closer = step == Step164.CLOSER && line == androidx.compose.ui.res.stringResource(io.github.karlagathon.signumpdf.R.string.d158_closer); val picture = if (closer) 98.dp else 0.dp; val measurer = rememberTextMeasurer(); val density = LocalDensity.current
        val wide = with(density) { (maxWidth - picture - 32.dp).roundToPx() }.coerceAtLeast(1); val high = with(density) { (maxHeight - 6.dp).roundToPx() }.coerceAtLeast(1)
        fun style(dp: Float) = with(density) { TextStyle(fontSize = dp.dp.toSp(), lineHeight = (dp * 1.18f).dp.toSp(), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineBreak = LineBreak.Heading, hyphens = Hyphens.None) }
        // the size of the letters the person has chosen counts, up to what fits
        val size = remember(line, wide, high, density.fontScale) { var s = (28f * density.fontScale).coerceAtMost(42f); while (s > 13f) { val st = style(s)
            val longest = line.split(' ').maxOf { measurer.measure(it, st).size.width }; val r = measurer.measure(line, st, constraints = Constraints(maxWidth = wide)); if (longest <= wide && r.size.height <= high && r.lineCount <= 2) break; s -= 1f }; s }
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (closer) Nearer164(Modifier.size(86.dp, 62.dp))
            Text(line, color = if (step == Step164.TAKEN) Green163 else Color.White, style = style(size), modifier = Modifier.padding(start = if (closer) 12.dp else 0.dp).testTag("cam_hint"))
        }
    }
}
