package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

/*
 * 1.5.8 (owner 22.12.2026, mockups "Šta skeniraš" and "Postavke lična"): the document kinds as small drawings in white and gold.
 * All sizes are in units of one drawing (a card is 196 wide); [unit] = pixels for one unit.
 */
private val Paper158 = listOf(Color.White, Color(0xFFD9D6CD))
private val Card158 = listOf(Color(0xFFF5E6BF), Color(0xFFB99B62))
private val Cover158 = listOf(Color(0xFF3A3428), Color(0xFF17140E))
private val Ink158 = Color(0xFF3A372F)
private val Faint158 = Color(0xFFB7B2A6)
private val Deep158 = Color(0xFF8F7440)
private val Darker158 = Color(0xFF6B5530)
private val Sign158 = Color(0xFFA5813F)

private fun DrawScope.sheet(l: Float, t: Float, w: Float, h: Float, r: Float, colours: List<Color>) =
    drawRoundRect(Brush.linearGradient(colours, Offset(l, t), Offset(l + w, t + h)), Offset(l, t), Size(w, h), CornerRadius(r))
private fun DrawScope.shade(l: Float, t: Float, w: Float, h: Float, r: Float) {
    for (k in floatArrayOf(2f, 6f, 10f, 15f)) drawRoundRect(Color.Black.copy(alpha = .09f), Offset(l - k, t + 8 - k), Size(w + 2 * k, h + 2 * k), CornerRadius(r + k))
}
private fun DrawScope.bar(l: Float, t: Float, w: Float, c: Color = Faint158, h: Float = 6f) = drawRoundRect(c, Offset(l, t), Size(w, h), CornerRadius(h / 2))
private fun round(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)

internal fun DrawScope.kindPicture158(kind: ScanKind, centre: Offset, unit: Float) = translate(centre.x, centre.y) { scale(unit, unit, Offset.Zero) {
    when (kind) {
        ScanKind.DOCUMENT -> {
            rotate(6f, Offset.Zero) { shade(-58f, -78f, 116f, 156f, 8f); drawRoundRect(Color(0xFFCFCABD), Offset(-58f, -78f), Size(116f, 156f), CornerRadius(8f)) }
            shade(-62f, -82f, 124f, 164f, 8f); sheet(-62f, -82f, 124f, 164f, 8f, Paper158)
            bar(-42f, -58f, 56f, Ink158, 9f); for (j in 0 until 6) bar(-42f, -34f + j * 17, 84f - (j * 23) % 34)
            drawPath(Path().apply { moveTo(4f, 66f); cubicTo(12f, 48f, 20f, 50f, 18f, 62f); cubicTo(26f, 50f, 34f, 56f, 44f, 58f) }, Sign158, style = round(5f))
        }
        ScanKind.CARD -> cardPicture158()
        ScanKind.QR -> {
            shade(-66f, -66f, 132f, 132f, 14f); sheet(-66f, -66f, 132f, 132f, 14f, Card158)
            // drawn, not a real code
            val dots = listOf("1111111010101", "1000001011101", "1011101001001", "1011101011111", "1011101000101", "1000001010110", "1111111010101", "0000000011010", "1101011100111", "0110100011001", "1011011110101", "0100110010110", "1110101101011")
            dots.forEachIndexed { y, l -> l.forEachIndexed { x, ch -> if (ch == '1') drawRoundRect(Color(0xFF4D3A18), Offset(-52f + x * 8f, -52f + y * 8f), Size(8.2f, 8.2f), CornerRadius(1f)) } }
            for (k in 0..3) rotate(90f * k, Offset.Zero) { drawPath(Path().apply { moveTo(-84f, -46f); lineTo(-84f, -70f); quadraticTo(-84f, -84f, -70f, -84f); lineTo(-46f, -84f) }, Gold150, style = round(6f)) }
        }
        ScanKind.PASSPORT -> {
            shade(-60f, -82f, 120f, 164f, 12f); sheet(-60f, -82f, 120f, 164f, 12f, Cover158)
            drawRoundRect(Gold150, Offset(-60f, -82f), Size(120f, 164f), CornerRadius(12f), style = Stroke(3f))
            drawCircle(Gold150, 32f, Offset(0f, -10f), style = Stroke(4.5f)); drawOval(Gold150, Offset(-13f, -42f), Size(26f, 64f), style = Stroke(3.5f))
            drawLine(Gold150, Offset(-32f, -10f), Offset(32f, -10f), 3.5f); bar(-30f, -62f, 60f, Gold150, 7f); bar(-24f, 48f, 48f, Gold150, 7f)
        }
        ScanKind.BOOK -> {
            shade(-104f, -58f, 208f, 120f, 8f); drawRect(Color(0xFF8A6C39), Offset(-104f, -56f), Size(208f, 118f))
            for (d in floatArrayOf(-1f, 1f)) {
                drawPath(Path().apply { moveTo(0f, -50f); cubicTo(d * 28, -70f, d * 70, -68f, d * 98, -60f); lineTo(d * 98, 50f); cubicTo(d * 70, 42f, d * 28, 42f, 0f, 58f); close() },
                    if (d < 0) Brush.linearGradient(Paper158, Offset(-98f, -60f), Offset(0f, 58f)) else androidx.compose.ui.graphics.SolidColor(Color(0xFFE6E2D8)))
                for (j in 0 until 5) drawPath(Path().apply { moveTo(d * 82, -40f + j * 18); cubicTo(d * 60, -45f + j * 18, d * 34, -44f + j * 18, d * 16, -34f + j * 18) }, Faint158, style = round(5f))
            }
            drawLine(Color(0xFFAAA392), Offset(0f, -50f), Offset(0f, 58f), 4f)
        }
        ScanKind.BUSINESS -> {
            translate(12f, -14f) { rotate(7f, Offset.Zero) { shade(-88f, -50f, 176f, 100f, 10f); sheet(-88f, -50f, 176f, 100f, 10f, Card158) } }
            shade(-92f, -50f, 184f, 108f, 10f); sheet(-92f, -50f, 184f, 108f, 10f, Paper158)
            drawCircle(Sign158, 18f, Offset(-56f, -14f), style = Stroke(5f)); bar(-24f, -26f, 88f, Ink158, 9f); bar(-24f, -8f, 60f); bar(-74f, 24f, 70f); bar(-74f, 38f, 96f)
        }
        ScanKind.WHITEBOARD -> {
            shade(-100f, -70f, 200f, 126f, 10f)
            for (d in floatArrayOf(-1f, 1f)) drawLine(Color(0xFFA89463), Offset(d * 46, 56f), Offset(d * 60, 88f), 7f, StrokeCap.Round)
            sheet(-100f, -70f, 200f, 126f, 10f, Paper158); drawRoundRect(Color(0xFFA89463), Offset(-100f, -70f), Size(200f, 126f), CornerRadius(10f), style = Stroke(6f))
            drawPath(Path().apply { moveTo(-74f, 28f); lineTo(-36f, -10f); lineTo(-6f, 12f); lineTo(40f, -34f) }, Sign158, style = round(7f))
            drawPath(Path().apply { moveTo(22f, -38f); lineTo(44f, -38f); lineTo(44f, -16f) }, Sign158, style = round(7f)); bar(-76f, -48f, 60f, Ink158, 8f)
        }
    }
} }

private fun DrawScope.cardPicture158() {
    shade(-98f, -62f, 196f, 124f, 16f); sheet(-98f, -62f, 196f, 124f, 16f, Card158)
    drawRoundRect(Color(0xFFFFF7E2), Offset(-80f, -34f), Size(56f, 70f), CornerRadius(7f)); drawCircle(Deep158, 13f, Offset(-52f, -10f))
    drawPath(Path().apply { moveTo(-74f, 34f); cubicTo(-72f, 10f, -32f, 10f, -30f, 34f); close() }, Deep158)
    bar(-80f, -50f, 74f, Darker158, 8f); bar(-6f, -28f, 82f, Darker158, 8f); bar(-6f, -8f, 62f, Deep158, 7f); bar(-6f, 10f, 82f, Deep158, 7f); bar(-6f, 28f, 48f, Deep158, 7f)
}

/** "Pažljivo": the gold frame closes round the card; [part] 0..1 */
internal fun DrawScope.carefulPicture158(centre: Offset, unit: Float, part: Float) {
    drawCircle(Brush.radialGradient(listOf(Gold150.copy(alpha = .42f), Color.Transparent), centre, 135f * unit), 135f * unit, centre)
    val w = 230f * unit; val h = 158f * unit
    frame158(Offset(centre.x - w / 2, centre.y - h / 2), Size(w, h), 30f * unit, part, 9f * unit, 7f * unit)
    translate(centre.x, centre.y) { scale(unit, unit, Offset.Zero) { cardPicture158() } }
}

/** "Brzo": the card flies in; [part] 0..1 = how far it has come */
internal fun DrawScope.fastPicture158(centre: Offset, unit: Float, part: Float) = translate(centre.x, centre.y) { scale(unit, unit, Offset.Zero) {
    val x = 22f - 26f * (1 - part)
    for ((y, a, o) in listOf(Triple(-44f, 46f, .5f), Triple(-15f, 86f, .95f), Triple(15f, 60f, .75f), Triple(44f, 30f, .4f)))
        drawLine(Gold150.copy(alpha = o), Offset(x - 150f - a * part, y), Offset(x - 134f, y), 8f, StrokeCap.Round)
    translate(x, 0f) { scale(.96f, .96f, Offset.Zero) { cardPicture158() } }
    translate(x + 94f, 56f) {
        drawCircle(Color(0xFF141311), 34f, Offset.Zero); drawCircle(Gold150, 34f, Offset.Zero, style = Stroke(4f))
        drawPath(Path().apply { moveTo(4f, -20f); lineTo(-12f, 4f); lineTo(-1f, 4f); lineTo(-5f, 20f); lineTo(12f, -5f); lineTo(1f, -5f); close() }, Gold150)
    }
} }

/** a rounded frame that fills with gold, beginning in the middle of the upper edge */
internal fun DrawScope.frame158(at: Offset, size: Size, r: Float, part: Float, gold: Float, base: Float) =
    path158(listOf(at, Offset(at.x + size.width, at.y), Offset(at.x + size.width, at.y + size.height), Offset(at.x, at.y + size.height)), r, part, gold, base)

/** the same round any four corners (a card is seen a little askew) */
internal fun DrawScope.path158(p: List<Offset>, r: Float, part: Float, gold: Float, base: Float) {
    fun between(a: Offset, b: Offset, d: Float): Offset { val l = (b - a).getDistance().coerceAtLeast(1f); return a + (b - a) * (d / l).coerceAtMost(.5f) }
    val path = Path().apply {
        val start = (p[0] + p[1]) / 2f; moveTo(start.x, start.y)
        for (k in 1..4) { val c = p[k % 4]; val a = between(c, p[(k + 3) % 4], r); val b = between(c, p[(k + 1) % 4], r)
            lineTo(a.x, a.y); quadraticTo(c.x, c.y, b.x, b.y) }
        close()
    }
    drawPath(path, Color.White.copy(alpha = .4f), style = round(base))
    if (part <= 0f) return
    if (part >= .995f) { drawPath(path, Gold150, style = round(gold)); return }
    val m = PathMeasure().apply { setPath(path, false) }; val some = Path()
    if (m.getSegment(0f, m.length * part, some, true)) drawPath(some, Gold150, style = round(gold))
}

/** what belongs where on the card, seen through (1.5.8, mockup "Lična vodič"); gone as soon as a card is found */
internal fun DrawScope.ghost158(l: Float, t: Float, r: Float, b: Float, back: Boolean) {
    val w = r - l; val h = b - t; val c = Color.White.copy(alpha = .55f); val st = round(2.dp158(this))
    fun line(x0: Float, y: Float, x1: Float) = drawLine(c, Offset(l + w * x0, t + h * y), Offset(l + w * x1, t + h * y), 2.dp158(this), StrokeCap.Round)
    if (back) {
        drawRoundRect(c, Offset(l + w * .075f, t + h * .135f), Size(w * .85f, h * .135f), CornerRadius(w * .015f), style = st)
        line(.075f, .405f, .6f); line(.075f, .506f, .47f)
        for (y in floatArrayOf(.675f, .77f)) drawLine(c, Offset(l + w * .075f, t + h * y), Offset(l + w * .925f, t + h * y), 2.dp158(this), StrokeCap.Round,
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(w * .028f, w * .022f)))
    } else {
        drawRoundRect(c, Offset(l + w * .066f, t + h * .236f), Size(w * .262f, h * .55f), CornerRadius(w * .02f), style = st)
        drawCircle(c, w * .06f, Offset(l + w * .197f, t + h * .442f), style = st)
        drawPath(Path().apply { moveTo(l + w * .098f, t + h * .742f); cubicTo(l + w * .11f, t + h * .59f, l + w * .283f, t + h * .59f, l + w * .296f, t + h * .742f) }, c, style = st)
        line(.388f, .32f, .83f); line(.388f, .455f, .745f); line(.388f, .59f, .83f); line(.388f, .725f, .638f)
    }
}
private fun Int.dp158(s: DrawScope): Float = with(s) { androidx.compose.ui.unit.Dp(toFloat()).toPx() }
