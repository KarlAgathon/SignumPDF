package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.ui.home.underTest

/**
 * 1.7.8 (Leo, 26.12.2026: "a small golden dot in the middle of the page"): the usual waiting ring stands still where the phone has its animations switched
 * off, and what is left of it is a dot that looks like dirt. This one is a whole ring in every moment, with a brighter part that turns by its own
 * clock. Only the picture is drawn again, nothing round it is measured.
 */
@Composable
internal fun Wait178(modifier: Modifier, color: Color, width: Dp = 3.dp) {
    val turn = remember { mutableFloatStateOf(0f) }
    // an endless clock would keep a test waiting for ever
    if (!underTest()) LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(33); turn.floatValue = (turn.floatValue + 12f) % 360f } }
    Canvas(modifier) {
        val line = width.toPx(); val side = size.minDimension - line
        val at = Offset((size.width - side) / 2, (size.height - side) / 2); val box = Size(side, side)
        drawArc(color.copy(alpha = .30f), 0f, 360f, false, at, box, style = Stroke(line))
        drawArc(color, turn.floatValue - 90f, 100f, false, at, box, style = Stroke(line, cap = StrokeCap.Round))
    }
}
