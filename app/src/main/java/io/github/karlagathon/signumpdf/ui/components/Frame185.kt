package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.atan2
import kotlin.math.hypot

/** the blue of the scanner: what the finger holds */
internal val Held185 = Color(0xFF2196F3)

/**
 * 1.8.5 (approved 29.12.2026, "Kropanje D"): one thin white line, see-through rings at the corners, two small arrows at every side; only what the finger holds is
 * blue. A soft shadow keeps the white seen on white paper. [p] = the four corners in order, [held] / [side] = under the finger or -1, [k] = one dp on this picture,
 * [arrows] = the sides that can be held.
 */
internal fun DrawScope.frame185(p: List<Offset>, held: Int, side: Int, k: Float, arrows: (Int) -> Boolean) {
    fun r(i: Int) = (if (i == held) 14.5f else 12f) * k
    for (i in 0..3) { val a = p[i]; val b = p[(i + 1) % 4]; val far = hypot(b.x - a.x, b.y - a.y); val ra = r(i); val rb = r((i + 1) % 4); if (far <= ra + rb) continue
        val u = (b - a) / far; val on = i == side
        drawLine(Color.Black, a + u * ra, b - u * rb, (if (on) 4f else 2.8f) * k, alpha = .28f); drawLine(if (on) Held185 else Color.White, a + u * ra, b - u * rb, (if (on) 2.2f else 1.25f) * k) }
    for (i in 0..3) { val a = p[i]; val b = p[(i + 1) % 4]; if (!arrows(i)) continue; val m = (a + b) / 2f; val on = i == side
        val head = Path().apply { moveTo(m.x - 4f * k, m.y - 6.2f * k); lineTo(m.x, m.y - 10.4f * k); lineTo(m.x + 4f * k, m.y - 6.2f * k); moveTo(m.x - 4f * k, m.y + 6.2f * k); lineTo(m.x, m.y + 10.4f * k); lineTo(m.x + 4f * k, m.y + 6.2f * k) }
        rotate(Math.toDegrees(atan2(b.y - a.y, b.x - a.x).toDouble()).toFloat(), m) {
            drawPath(head, Color.Black, alpha = .42f, style = Stroke(3.6f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(head, if (on) Held185 else Color.White, style = Stroke((if (on) 2.3f else 1.6f) * k, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
    for (i in 0..3) { val on = i == held; drawCircle(Color.Black, r(i), p[i], alpha = .3f, style = Stroke((if (on) 4.6f else 3f) * k)); drawCircle(if (on) Held185 else Color.White, r(i), p[i], style = Stroke((if (on) 2.9f else 1.5f) * k)) }
}
