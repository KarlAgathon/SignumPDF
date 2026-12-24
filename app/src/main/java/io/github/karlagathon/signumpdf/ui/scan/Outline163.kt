package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 1.6.3 (owner 24.12.2026: "our old system"): a thin white outline with four blue points while the camera looks; outline and points turn
 * green when it is sure, and in the same moment the picture is taken. For papers and cards alike, as until 1.4.9.
 */
internal fun DrawScope.outline163(points: List<Offset>, sure: Boolean) {
    val green = Color(0xFF22C55E); val blue = Color(0xFF2196F3)
    val outline = Path().apply { moveTo(points[0].x, points[0].y); for (i in 1..3) lineTo(points[i].x, points[i].y); close() }
    drawPath(outline, if (sure) green else Color.White.copy(alpha = .9f), style = Stroke((if (sure) 2.5f else 1.5f).dp.toPx()))
    val dot = 5.dp.toPx(); val ring = 1.2.dp.toPx()
    for (p in points) { drawCircle(if (sure) green else blue, dot, p); drawCircle(Color.White, dot + ring / 2, p, style = Stroke(ring)) }
}

/** one short line at the lower edge of the picture; a long word is never broken */
@Composable
internal fun Hint163(line: String, modifier: Modifier) {
    Text(line, color = Color.White, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        style = TextStyle(lineBreak = LineBreak.Heading, hyphens = Hyphens.None),
        modifier = modifier.background(Color(0xB0000000), RoundedCornerShape(22.dp)).padding(horizontal = 20.dp, vertical = 11.dp).testTag("cam_hint"))
}
