package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/**
 * Floating draw panel (1.2.3 item 07): opens upwards above the bottom bar, inset from the screen edges, scrolls when
 * the screen is short. Pen / Marker / Brush, width, colour, opacity and a live preview stroke; Reset and Done.
 * The choices are remembered for the next drawing; closing the panel keeps the pen active for drawing.
 */
@Composable
internal fun DrawPanel(st: WsState, onHide: () -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalSignum.current
    fun changed() = st.rememberPen()
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, MatteGoldWs, RoundedCornerShape(16.dp))
            .verticalScroll(rememberScrollState()).padding(12.dp).testTag("draw_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.draw), color = c.text, style = MaterialTheme.typography.titleSmall)
        // preview of the stroke exactly as it will be drawn (style, width, colour, opacity)
        val preview = Color(st.penColor())
        val width = st.inkWidth
        Canvas(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).testTag("draw_preview")) {
            val p = Path(); val h = size.height; val w = size.width
            p.moveTo(w * 0.06f, h * 0.65f)
            p.cubicTo(w * 0.3f, h * 0.1f, w * 0.55f, h * 0.95f, w * 0.94f, h * 0.35f)
            drawPath(p, preview, style = Stroke((width * 2.2f).coerceAtLeast(1.5f), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PenStyle.entries.forEach { p ->
                SButton(stringResource(when (p) { PenStyle.PEN -> R.string.pen_pen; PenStyle.MARKER -> R.string.pen_marker; PenStyle.BRUSH -> R.string.pen_brush }), {
                    st.penStyle = p
                    if (p == PenStyle.MARKER && st.inkWidth < 6f) st.inkWidth = 10f
                    if (p == PenStyle.PEN && st.inkWidth > 6f) st.inkWidth = 1.6f
                    changed()
                }, selected = st.penStyle == p)
            }
        }
        Text(stringResource(R.string.draw_width), color = c.text2, style = MaterialTheme.typography.labelMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0.8f, 1.6f, 3f, 6f, 12f).forEach { w ->
                val widthLabel = stringResource(R.string.draw_width) + " " + java.text.NumberFormat.getNumberInstance().format(w)
                val selectedWidth = st.inkWidth == w
                val shape = RoundedCornerShape(10.dp)
                Canvas(Modifier.width(56.dp).height(48.dp).clip(shape)
                    .background(if (selectedWidth) c.selectedFill else c.surface)
                    .border(1.dp, if (selectedWidth) c.accent else c.separator, shape)
                    .clickable(role = Role.Button) { st.inkWidth = w; changed() }
                    .semantics { contentDescription = widthLabel; selected = selectedWidth }) {
                    drawLine(c.text, androidx.compose.ui.geometry.Offset(size.width * .25f, center.y),
                        androidx.compose.ui.geometry.Offset(size.width * .75f, center.y),
                        strokeWidth = (w * 0.65f).dp.toPx().coerceAtLeast(1f), cap = StrokeCap.Round)
                }
            }
        }
        Text(stringResource(R.string.draw_color), color = c.text2, style = MaterialTheme.typography.labelMedium)
        Row(Modifier.horizontalScroll(rememberScrollState())) { PaletteRow(st.inkColor) { st.inkColor = it; changed() } }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.opacity) + " ${(st.inkOpacity * 100).toInt()} %", color = c.text2,
                style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(end = 8.dp))
        }
        Slider(st.inkOpacity, { st.inkOpacity = it }, valueRange = 0.1f..1f, onValueChangeFinished = { changed() },
            colors = SliderDefaults.colors(thumbColor = MatteGoldWs, activeTrackColor = MatteGoldWs), modifier = Modifier.testTag("draw_opacity"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            SButton(stringResource(R.string.reset), {
                st.penStyle = PenStyle.PEN; st.inkWidth = 1.6f; st.inkColor = 0xFF1A237E.toInt(); st.inkOpacity = 1f; changed()
            }, outlined = false)
            SButton(stringResource(R.string.draw_hide_panel), onHide, outlined = false, modifier = Modifier.testTag("draw_hide"))
            SButton(stringResource(R.string.done), onDone, modifier = Modifier.testTag("draw_done"), primary = true)
        }
    }
}
