package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.roundToInt

/** where the enlarged corner stands (mockup "Crop" C, owner 27.12.2026). Pure (tested) */
internal object LoupePlace181 {
    class Spot(val x: Float, val y: Float, val above: Boolean)

    /**
     * Just above the finger at [px], [py]; where there is no room above it stands beside it, on the side with more room. [r] = its radius, [gap] = from
     * the corner to its rim, [over] = how far it may reach over the edge of the room of [w] to [h].
     */
    fun of(px: Float, py: Float, w: Float, h: Float, r: Float, gap: Float, over: Float): Spot {
        fun inside(v: Float, all: Float) = if (all + 2 * over <= 2 * r) all / 2 else v.coerceIn(r - over, all - r + over)
        if (py - gap - 2 * r >= -over) return Spot(inside(px, w), py - gap - r, true)
        val left = px - gap - r; val right = px + gap + r
        val x = inside(if (px > w / 2) left else right, w); val y = inside(py, h)
        // a narrow room: no place beside the finger either, so it stands below
        return if (kotlin.math.hypot(x - px, y - py) >= r + gap * .6f) Spot(x, y, false) else Spot(inside(px, w), inside(py + gap + r, h), false)
    }
}

/** the page with what will be cut away a little darker, gold lines and see-through rings; [held] = the corner under the finger, or -1. [zoom]: rings and lines keep their size */
internal fun DrawScope.cropFrame181(q: List<Float>, held: Int, zoom: Float) {
    val p = List(4) { Offset(q[it * 2] * size.width, q[it * 2 + 1] * size.height) }; val k = 1.dp.toPx() / zoom; val dark = Color(0xAA000000)
    drawPath(Path().apply { fillType = PathFillType.EvenOdd; addRect(Rect(Offset.Zero, size)); moveTo(p[0].x, p[0].y); for (i in 1..3) lineTo(p[i].x, p[i].y); close() }, Color(0x6B000000))
    fun r(i: Int) = (if (i == held) 21f else 16f) * k
    for (i in 0..3) { val a = p[i]; val b = p[(i + 1) % 4]; val far = hypot(b.x - a.x, b.y - a.y); val ra = r(i); val rb = r((i + 1) % 4); if (far <= ra + rb) continue
        val u = (b - a) / far; for ((c, wide) in listOf(dark to 4.4f, Gold149 to 2f)) drawLine(c, a + u * ra, b - u * rb, wide * k) }
    for (i in 0..3) { drawCircle(dark, r(i), p[i], style = Stroke(5.2f * k)); drawCircle(Gold149, r(i), p[i], style = Stroke((if (i == held) 3f else 2.5f) * k)) }
}

/** the corner [held] enlarged, or (1.8.3) the middle of the whole [side] under the finger. [box] = size of the picture on the screen before [zoom] and [pan]; it lies in the middle of the room */
@Composable
internal fun BoxScope.CropLoupe181(image: ImageBitmap, q: List<Float>, held: Int, box: IntSize, zoom: Float, pan: Offset, side: Int = -1) {
    Canvas(Modifier.matchParentSize().testTag("crop_loupe")) {
        val middle = Offset(size.width / 2, size.height / 2); val shown = Size(box.width * zoom, box.height * zoom)
        fun place(i: Int) = middle + pan + Offset((q[i * 2] - .5f) * shown.width, (q[i * 2 + 1] - .5f) * shown.height)
        val ends = if (held >= 0) listOf((held + 1) % 4, (held + 3) % 4) else listOf(side, (side + 1) % 4)
        val sx = if (held >= 0) q[held * 2] else (q[ends[0] * 2] + q[ends[1] * 2]) / 2; val sy = if (held >= 0) q[held * 2 + 1] else (q[ends[0] * 2 + 1] + q[ends[1] * 2 + 1]) / 2
        val at = middle + pan + Offset((sx - .5f) * shown.width, (sy - .5f) * shown.height); val r = minOf(60.dp.toPx(), minOf(size.width, size.height) * .3f); val s = LoupePlace181.of(at.x, at.y, size.width, size.height, r, 42.dp.toPx(), 0f)
        val c = Offset(s.x, s.y); val more = 2.4f
        if (s.above) { val x = at.x.coerceIn(c.x - r * .5f, c.x + r * .5f); val y = c.y + kotlin.math.sqrt(r * r - (x - c.x) * (x - c.x)); val d = 8.dp.toPx()
            drawPath(Path().apply { moveTo(x - d, y); lineTo(x + d, y); lineTo(x, y + 13.dp.toPx()); close() }, Gold149) }
        clipPath(Path().apply { addOval(Rect(c, r)) }) {
            drawRect(Color.Black, c - Offset(r, r), Size(2 * r, 2 * r))
            val big = Size(shown.width * more, shown.height * more); val from = c - Offset(sx * big.width, sy * big.height)
            drawImage(image, dstOffset = IntOffset(from.x.roundToInt(), from.y.roundToInt()), dstSize = IntSize(big.width.roundToInt().coerceAtLeast(1), big.height.roundToInt().coerceAtLeast(1)), filterQuality = FilterQuality.Medium)
            for (n in ends) { val v = place(n) - at; val far = hypot(v.x, v.y); if (far < 1f) continue; val u = v / far
                for ((col, wide) in listOf(Color(0xAA000000) to 4.dp, Gold149 to 1.8.dp)) drawLine(col, c + u * 12.dp.toPx(), c + u * minOf(far * more, 2 * r), wide.toPx()) }
            drawCircle(Color.Black, 3.dp.toPx(), c); drawCircle(Gold149, 2.dp.toPx(), c)
        }
        drawCircle(Color(0x99000000), r + 1.5.dp.toPx(), c, style = Stroke(5.dp.toPx())); drawCircle(Gold149, r, c, style = Stroke(3.dp.toPx()))
    }
}
