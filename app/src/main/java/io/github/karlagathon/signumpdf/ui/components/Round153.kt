package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.theme.champagne

/**
 * 1.5.3 (owner 22.12.2026, mockups "Stil kamere" and "Bez pilula"): no pill buttons. The one main action is a round
 * gold button like the camera's shutter, everything beside it is a dark circle with a thin gold edge; the word is
 * always under the circle.
 */
class Round153(val icon: ImageVector, val label: String, val tag: String, val enabled: Boolean = true, val run: () -> Unit)

@Composable
fun GoldRound153(icon: ImageVector, size: Dp = 80.dp, enabled: Boolean = true, ring: Float? = null, badge: Int? = null) {
    val c = LocalSignum.current
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            if (ring == null) drawCircle(if (enabled) Champagne.Soft else c.muted.copy(alpha = .4f), this.size.minDimension / 2 - 1.5.dp.toPx(), style = Stroke(2.5.dp.toPx()))
            else { val w = 4.5.dp.toPx(); val o = androidx.compose.ui.geometry.Offset(w / 2, w / 2); val z = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w)
                // 1.6.0: the time that is left, running out clockwise
                drawArc(Color(0xFF574A2F), 0f, 360f, false, o, z, style = Stroke(w))
                if (ring > 0f) drawArc(Color(0xFFFBEFD2), -90f, 360f * ring.coerceAtMost(1f), false, o, z, style = Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round)) }
        }
        Box(Modifier.size(size * .81f).clip(CircleShape).champagne(enabled, Color(0xFF2A2A2D)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (enabled) Champagne.Ink else Color(0xFF7A7A7F), modifier = Modifier.size(size * .38f))
        }
        if (badge != null) Box(Modifier.align(Alignment.TopEnd).size(size * .3f).clip(CircleShape).background(Color(0xFF0A0A0B)).padding(2.5.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Text(badge.toString(), color = Champagne.Ink, fontSize = androidx.compose.ui.unit.TextUnit(size.value * .16f / androidx.compose.ui.platform.LocalDensity.current.fontScale, androidx.compose.ui.unit.TextUnitType.Sp),
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1) }
    }
}

@Composable
private fun DarkRound153(icon: ImageVector, size: Dp, enabled: Boolean) {
    val c = LocalSignum.current
    Box(Modifier.size(size).clip(CircleShape).background(Champagne.Card).border(1.5.dp, if (enabled) Champagne.Line else Champagne.Edge, CircleShape),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (enabled) Champagne.Soft else c.muted, modifier = Modifier.size(size * .44f))
    }
}

/** the bottom row in camera style: [left] and [right] dark, [main] big and gold in the middle */
@Composable
fun CameraRow153(left: Round153?, main: Round153, right: Round153?, modifier: Modifier = Modifier, mainSize: Dp = 80.dp, sideSize: Dp = 60.dp,
                 /** 1.6.0: a clock round the gold button, its number, and [night] = always white letters (over the camera) */
                 ring: Float? = null, badge: Int? = null, night: Boolean = false) {
    val c = LocalSignum.current
    Row(modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.Top) {
        listOf(left, main, right).forEachIndexed { i, b ->
            val gold = i == 1
            if (b == null) Box(Modifier.weight(1f))
            else Column(Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                .clickable(enabled = b.enabled, role = Role.Button, onClick = b.run).semantics { contentDescription = b.label }.testTag(b.tag),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.height(mainSize), contentAlignment = Alignment.Center) {
                    if (gold) GoldRound153(b.icon, mainSize, b.enabled, ring, badge) else DarkRound153(b.icon, sideSize, b.enabled)
                }
                AdaptiveLabel(b.label, if (!b.enabled) c.muted else if (gold) (if (night) Champagne.Soft else c.homeIcon) else if (night) Color.White else c.text,
                    Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp), maxSp = 15f, minSp = 10f)
            }
        }
    }
}

/**
 * 1.5.3 (owner: menu idea B): one family of thin line icons for My notes, Reading, Edit and Tools — the same drawing
 * wherever these four appear.
 */
object Icons153 {
    private fun line(name: String, path: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
        PathParser().parsePathString(path).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = 1.6f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()

    val Note: ImageVector by lazy { line("note153", "M6 3 H18 A3 3 0 0 1 21 6 V14 A3 3 0 0 1 18 17 H11 L6.5 21 V17 H6 A3 3 0 0 1 3 14 V6 A3 3 0 0 1 6 3 Z M7.5 8 H16.5 M7.5 12 H13") }
    val Book: ImageVector by lazy { line("book153", "M12 6.5 V20.5 M12 6.5 C10 4.8 7.5 4 2.5 4 V18 C7.5 18 10 18.8 12 20.5 C14 18.8 16.5 18 21.5 18 V4 C16.5 4 14 4.8 12 6.5") }
    val Pen: ImageVector by lazy { line("pen153", "M4 20 L5.2 15.2 L16 4.4 A2 2 0 0 1 18.8 4.4 L19.6 5.2 A2 2 0 0 1 19.6 8 L8.8 18.8 Z M13.8 6.6 L17.4 10.2 M14 20.5 H21") }
    val Bars: ImageVector by lazy { line("bars153", "M6 3 H18 A3 3 0 0 1 21 6 V18 A3 3 0 0 1 18 21 H6 A3 3 0 0 1 3 18 V6 A3 3 0 0 1 6 3 Z M3 8 H21 M3 16 H21") }
}

/** 1.8.3 (approved 28.12.2026): one sheet with its number = go to a page; many sheets, one of them lifted = arrange them. And the two ways of cropping */
object Icons183 {
    private fun icon(name: String, line: String, full: String? = null, wide: Float = 1.7f): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(PathParser().parsePathString(line).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = wide, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        if (full != null) addPath(PathParser().parsePathString(full).toNodes(), fill = SolidColor(Color.Black), stroke = SolidColor(Color.Black), strokeLineWidth = 1f, strokeLineJoin = StrokeJoin.Round) }.build()

    val Page: ImageVector by lazy { icon("page183", "M7 2.8 H14 L18.5 7.3 V19.7 A1.5 1.5 0 0 1 17 21.2 H7 A1.5 1.5 0 0 1 5.5 19.7 V4.3 A1.5 1.5 0 0 1 7 2.8 Z M14 2.8 V7.3 H18.5 M10.6 12.3 L12.3 11 V17.4") }
    val Arrange: ImageVector by lazy { icon("arrange183", "M4 3 H9 A1 1 0 0 1 10 4 V10 A1 1 0 0 1 9 11 H4 A1 1 0 0 1 3 10 V4 A1 1 0 0 1 4 3 Z M4 13.8 H9 A1 1 0 0 1 10 14.8 V20.5 A1 1 0 0 1 9 21.5 H4 A1 1 0 0 1 3 20.5 V14.8 A1 1 0 0 1 4 13.8 Z M14.6 13.8 H19.6 A1 1 0 0 1 20.6 14.8 V20.5 A1 1 0 0 1 19.6 21.5 H14.6 A1 1 0 0 1 13.6 20.5 V14.8 A1 1 0 0 1 14.6 13.8 Z",
        "M16 2.2 L21.2 3.3 A.8 .8 0 0 1 21.9 4.2 L20.6 10.2 A.8 .8 0 0 1 19.7 10.8 L14.5 9.7 A.8 .8 0 0 1 13.8 8.8 L15.1 2.8 A.8 .8 0 0 1 16 2.2 Z") }
    val Ratio: ImageVector by lazy { icon("ratio183", "M8 7 H16 A1 1 0 0 1 17 8 V16 A1 1 0 0 1 16 17 H8 A1 1 0 0 1 7 16 V8 A1 1 0 0 1 8 7 Z M5.2 5.2 L2.2 2.2 M2.2 5 V2.2 H5 M18.8 5.2 L21.8 2.2 M19 2.2 H21.8 V5 M5.2 18.8 L2.2 21.8 M2.2 19 V21.8 H5 M18.8 18.8 L21.8 21.8 M19 21.8 H21.8 V19") }
    val Free: ImageVector by lazy { icon("free183", "M5 6 L17.5 3.6 L20 16.5 L4 20 Z", "M20 14.4 A2.4 2.4 0 0 1 20 19.2 A2.4 2.4 0 0 1 20 14.4 Z") }
}

/** the business card (two cards and a phone) for the camera's kind wheel; [h] = half of the icon's size */
object BusinessCard153 {
fun DrawScope.draw(color: Color, cx: Float, cy: Float, h: Float, w: Float) {
    fun l(x0: Float, y0: Float, x1: Float, y1: Float) = drawLine(color, Offset(cx + x0 * h, cy + y0 * h), Offset(cx + x1 * h, cy + y1 * h), w, StrokeCap.Round)
    // the card behind: only the edges that show
    l(-.66f, -.82f, .97f, -.82f); l(.97f, -.82f, .97f, .3f)
    drawRoundRect(color, Offset(cx - .97f * h, cy - .52f * h), androidx.compose.ui.geometry.Size(1.62f * h, 1.18f * h),
        androidx.compose.ui.geometry.CornerRadius(.14f * h), style = Stroke(w))
    l(-.68f, -.16f, -.18f, -.16f); l(-.68f, .22f, -.34f, .22f)
    // the receiver
    drawPath(androidx.compose.ui.graphics.Path().apply {
        moveTo(cx + .06f * h, cy - .24f * h)
        quadraticTo(cx + .08f * h, cy + .32f * h, cx + .4f * h, cy + .38f * h)
    }, color, style = Stroke(w * 1.7f, cap = StrokeCap.Round))
    l(.06f, -.24f, .16f, -.2f); l(.36f, .22f, .4f, .38f)
}
}
