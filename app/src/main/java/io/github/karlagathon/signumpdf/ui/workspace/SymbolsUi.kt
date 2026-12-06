package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** Everything the Shapes & symbols panel offers (1.2.2). Quick marks first, then the shapes – no option was removed. */
enum class ShapeChoice(val label: Int, val quick: Boolean) {
    TICK(R.string.shape_tick, true), CROSS(R.string.shape_cross, true),
    DOT_SMALL(R.string.shape_dot_small, true), DOT_MEDIUM(R.string.shape_dot_medium, true), DOT_LARGE(R.string.shape_dot_large, true),
    RECTANGLE(R.string.rectangle, false), ROUNDED(R.string.shape_rounded_rectangle, false), ELLIPSE(R.string.ellipse, false),
    CIRCLE(R.string.shape_circle, false), TRIANGLE(R.string.triangle, false), LINE(R.string.line, false), ARROW(R.string.arrow, false),
}

/** Compact icon + label grid replacing the long text menu; closes on choice, X, outside tap or Back. */
@Composable
fun ShapesPanel(onPick: (ShapeChoice) -> Unit, onDismiss: () -> Unit) {
    val c = LocalSignum.current
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(10.dp), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface)
                    .border(1.dp, c.separator, RoundedCornerShape(18.dp)).testTag("shapes_panel").padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.sym_title), color = c.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onDismiss), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text)
                    }
                }
                BoxWithConstraints {
                    val columns = if (maxWidth >= 420.dp) 5 else if (maxWidth >= 300.dp) 4 else 3
                    Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(true to R.string.sym_quick, false to R.string.sym_shapes).forEach { (quick, title) ->
                            Text(stringResource(title), color = MatteGoldWs, style = MaterialTheme.typography.labelLarge)
                            ShapeChoice.entries.filter { it.quick == quick }.chunked(columns).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { choice -> ShapeTile(choice, Modifier.weight(1f)) { onDismiss(); onPick(choice) } }
                                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShapeTile(choice: ShapeChoice, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(12.dp)
    val label = stringResource(choice.label)
    Column(
        modifier.heightIn(min = 76.dp).clip(shape).background(c.background).border(1.dp, c.separator, shape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick).testTag("shape_" + choice.name.lowercase())
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        ShapeIcon(choice, c.text, Modifier.size(30.dp))
        Spacer(Modifier.size(6.dp))
        Text(label, color = c.text, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Vector icon of a choice, drawn like the mark itself (no font glyphs). */
@Composable
fun ShapeIcon(choice: ShapeChoice, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val st = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * w, y * h)
        when (choice) {
            ShapeChoice.TICK -> drawPath(Path().apply { moveTo(0.15f * w, 0.55f * h); lineTo(0.4f * w, 0.8f * h); lineTo(0.88f * w, 0.2f * h) }, color, style = st)
            ShapeChoice.CROSS -> { drawLine(color, p(0.2f, 0.2f), p(0.8f, 0.8f), st.width, StrokeCap.Round); drawLine(color, p(0.8f, 0.2f), p(0.2f, 0.8f), st.width, StrokeCap.Round) }
            ShapeChoice.DOT_SMALL -> drawCircle(color, w * 0.12f)
            ShapeChoice.DOT_MEDIUM -> drawCircle(color, w * 0.2f)
            ShapeChoice.DOT_LARGE -> drawCircle(color, w * 0.3f)
            ShapeChoice.RECTANGLE -> drawRect(color, p(0.12f, 0.22f), Size(0.76f * w, 0.56f * h), style = st)
            ShapeChoice.ROUNDED -> drawRoundRect(color, p(0.12f, 0.22f), Size(0.76f * w, 0.56f * h), CornerRadius(0.16f * w), style = st)
            ShapeChoice.ELLIPSE -> drawOval(color, p(0.08f, 0.25f), Size(0.84f * w, 0.5f * h), style = st)
            ShapeChoice.CIRCLE -> drawCircle(color, w * 0.38f, style = st)
            ShapeChoice.TRIANGLE -> drawPath(Path().apply { moveTo(0.5f * w, 0.15f * h); lineTo(0.88f * w, 0.82f * h); lineTo(0.12f * w, 0.82f * h); close() }, color, style = st)
            ShapeChoice.LINE -> drawLine(color, p(0.15f, 0.85f), p(0.85f, 0.15f), st.width, StrokeCap.Round)
            ShapeChoice.ARROW -> {
                drawLine(color, p(0.1f, 0.5f), p(0.88f, 0.5f), st.width, StrokeCap.Round)
                drawPath(Path().apply { moveTo(0.62f * w, 0.28f * h); lineTo(0.88f * w, 0.5f * h); lineTo(0.62f * w, 0.72f * h) }, color, style = st)
            }
        }
    }
}

/** kinds the symbol panel handles: drawn shapes and drawn marks */
val SYMBOL_KINDS = setOf(OverlayKind.RECT, OverlayKind.ELLIPSE, OverlayKind.LINE, OverlayKind.ARROW, OverlayKind.TRIANGLE, OverlayKind.INK)

/** Mirror a shape or mark (1.2.2); geometry stays in page points so saving keeps it. */
fun flipOverlay(o: Overlay, horizontal: Boolean): Overlay = when (o.kind) {
    OverlayKind.INK -> o.copy(points = ShapeMath.mirrorPoints(o.points, horizontal),
        rotation = ShapeMath.flipRotation(o.rotation, horizontal, symmetric = true))
    OverlayKind.TRIANGLE -> o.copy(rotation = ShapeMath.flipRotation(o.rotation, horizontal, apexUp = true))
    OverlayKind.ARROW -> o.copy(rotation = ShapeMath.flipRotation(o.rotation, horizontal))
    else -> o.copy(rotation = ShapeMath.flipRotation(o.rotation, horizontal, symmetric = true))
}

/**
 * Symbol / shape properties (1.2.2): live on the page while changing; Done = one undoable change, Cancel discards,
 * Reset returns to the values at opening. Thickness is independent of size; bold = thicker line; filled dots show
 * size, colour and opacity only.
 */
@Composable
fun SymbolPanel(start: Overlay, onLive: (Overlay) -> Unit, onDone: (Overlay) -> Unit, onCancel: () -> Unit, onAdvanced: ((Overlay) -> Unit)?) {
    val c = LocalSignum.current
    var cur by remember(start.id) { mutableStateOf(start) }
    fun set(o: Overlay) { cur = o; onLive(o) }
    val filledDot = cur.filled && cur.kind == OverlayKind.ELLIPSE
    val alpha = ((cur.color ushr 24) and 255).let { if (it == 0) 255 else it }
    Dialog(onCancel, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(10.dp), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface)
                    .border(1.dp, c.separator, RoundedCornerShape(18.dp)).testTag("symbol_panel").padding(12.dp)
                    .heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.sym_props), color = c.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onCancel), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.cancel), tint = c.text)
                    }
                }
                if (!filledDot) {
                    ValueSlider(stringResource(R.string.sym_stroke), cur.strokeWidth, ShapeMath.STROKE_MIN..ShapeMath.STROKE_MAX,
                        formatPt(kotlin.math.round(cur.strokeWidth * 2f) / 2f) + " pt", "sym_stroke") {
                        set(cur.copy(strokeWidth = ShapeMath.clampStroke(kotlin.math.round(it * 2f) / 2f)))
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(R.string.sym_thin, R.string.sym_normal, R.string.sym_thick).forEachIndexed { i, l ->
                            val w = ShapeMath.STROKE_PRESETS[i]
                            SButton(stringResource(l), { set(cur.copy(strokeWidth = w)) }, selected = cur.strokeWidth == w)
                        }
                        SButton(stringResource(R.string.bold), {
                            set(cur.copy(strokeWidth = ShapeMath.bolder(cur.strokeWidth, cur.strokeWidth <= start.strokeWidth)))
                        }, selected = cur.strokeWidth > start.strokeWidth)
                    }
                }
                val scale = cur.w / start.w.coerceAtLeast(0.01f)
                ValueSlider(stringResource(R.string.sym_size), scale, 0.25f..4f, "${(scale * 100).toInt()} %", "sym_size") { f ->
                    set(cur.copy(w = (start.w * f).coerceAtLeast(2f), h = (start.h * f).coerceAtLeast(2f)))
                }
                ValueSlider(stringResource(R.string.sym_rotate), ShapeMath.norm(cur.rotation), 0f..359f,
                    "${kotlin.math.round(ShapeMath.norm(cur.rotation)).toInt()}°", "sym_rotate") { set(cur.copy(rotation = kotlin.math.round(it))) }
                ValueSlider(stringResource(R.string.opacity), alpha / 255f, 0.1f..1f, "${alpha * 100 / 255} %", "sym_opacity") { v ->
                    set(cur.copy(color = (cur.color and 0x00FFFFFF) or (kotlin.math.round(v * 255f).toInt().coerceIn(26, 255) shl 24)))
                }
                PaletteRow((cur.color and 0x00FFFFFF) or (0xFF shl 24)) { col -> set(cur.copy(color = (col and 0x00FFFFFF) or (alpha shl 24))) }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SButton(stringResource(R.string.flip_horizontal), { set(flipOverlay(cur, true)) })
                    SButton(stringResource(R.string.flip_vertical), { set(flipOverlay(cur, false)) })
                    if (cur.kind == OverlayKind.RECT || cur.kind == OverlayKind.ELLIPSE)
                        SButton(stringResource(R.string.shape_filled), { set(cur.copy(filled = !cur.filled)) }, selected = cur.filled)
                    if (onAdvanced != null && cur.kind != OverlayKind.INK) SButton(stringResource(R.string.properties), { onAdvanced(cur) }, outlined = false)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SButton(stringResource(R.string.reset), { set(start) }, Modifier.weight(1f), outlined = false)
                    SButton(stringResource(R.string.done), { onDone(cur) }, Modifier.weight(1f).testTag("sym_done"))
                }
            }
        }
    }
}

@Composable
private fun ValueSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, shown: String, tag: String, onChange: (Float) -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.text, modifier = Modifier.weight(0.32f), maxLines = 2)
        Slider(value.coerceIn(range.start, range.endInclusive), onChange, Modifier.weight(0.48f).testTag(tag), valueRange = range,
            colors = SliderDefaults.colors(thumbColor = MatteGoldWs, activeTrackColor = MatteGoldWs))
        Text(shown, color = c.text, textAlign = TextAlign.End, modifier = Modifier.weight(0.2f))
    }
}
