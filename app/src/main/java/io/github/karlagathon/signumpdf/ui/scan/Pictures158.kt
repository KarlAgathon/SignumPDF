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

