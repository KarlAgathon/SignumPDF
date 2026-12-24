package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LineWeight
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.choice152
import kotlin.math.round

/** Pure (tested): the tools a shape has — a filled dot has no line, only boxes and circles can be filled. */
internal object Symbol152 {
    val STROKES = floatArrayOf(1f, 2f, 4f, 8f)
    fun tools(o: Overlay): List<String> = listOfNotNull("color", "stroke".takeIf { !(o.filled && o.kind == OverlayKind.ELLIPSE) },
        "size", "rotate", "opacity", "mirror", "fill".takeIf { o.kind == OverlayKind.RECT || o.kind == OverlayKind.ELLIPSE })
    /** how far the page has to move up so a shape that ends at [bottom] stays above the panel; 0 = nothing hidden */
    fun lift(bottom: Float, viewportEnd: Float, panel: Float): Float = (bottom - (viewportEnd - panel)).coerceAtLeast(0f)
}

/**
 * 1.5.2 (owner 22.12.2026, mockup "Izgled oblika"; before: a big dialog with the colours stacked in a column over a
 * darkened page): a small panel at the bottom, the page stays bright and shows every change live. One row of tools
 * (swipe left / right); above it only the options of the chosen tool — colours in ONE scrolling row. The arrow (or a
 * tap on the page) keeps the changes as one undoable step; "Back to start" returns to the values at opening.
 */
@Composable
fun SymbolPanel(start: Overlay, onLive: (Overlay) -> Unit, onDone: (Overlay) -> Unit, onAdvanced: ((Overlay) -> Unit)?) {
    var cur by remember(start.id) { mutableStateOf(start) }
    var tool by remember(start.id) { mutableStateOf("color") }
    fun set(o: Overlay) { cur = o; onLive(o) }
    val alpha = ((cur.color ushr 24) and 255).let { if (it == 0) 255 else it }
    val tools = Symbol152.tools(cur)
    val shown = if (tool in tools) tool else "color"
    val scale = cur.w / start.w.coerceAtLeast(0.01f)
    Dialog({ onDone(cur) }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // the page is not darkened: the change is seen where it happens
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDone(cur) },
            contentAlignment = Alignment.BottomCenter) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Color(0xFF101012)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .windowInsetsPadding(WindowInsets.navigationBars).heightIn(max = 340.dp).verticalScroll(rememberScrollState())
                .padding(top = 8.dp, bottom = 6.dp).testTag("symbol_panel")) {
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(title152(shown)), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    val value = when (shown) {
                        "stroke" -> stringResource(R.string.te_pt, formatPt(round(cur.strokeWidth * 2f) / 2f))
                        "size" -> "${round(scale * 100).toInt()} %"
                        "rotate" -> "${round(ShapeMath.norm(cur.rotation)).toInt() % 360}°"
                        "opacity" -> "${alpha * 100 / 255} %"
                        else -> null
                    }
                    if (value != null) Text(value, color = Champagne.Soft, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("sym_value"))
                    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { onDone(cur) }.testTag("sym_done"), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.done), tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }
                Box(Modifier.fillMaxWidth().heightIn(min = 76.dp), contentAlignment = Alignment.Center) {
                    when (shown) {
                        "color" -> Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp).testTag("sym_colours"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            PaletteRow((cur.color and 0x00FFFFFF) or (0xFF shl 24)) { col -> set(cur.copy(color = (col and 0x00FFFFFF) or (alpha shl 24))) }
                        }
                        "stroke" -> Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Symbol152.STROKES.forEachIndexed { i, w ->
                                val on = cur.strokeWidth == w
                                val shape = RoundedCornerShape(14.dp)
                                Column(Modifier.width(82.dp).heightIn(min = 68.dp).clip(shape).choice152(on, shape)
                                    .clickable(role = Role.RadioButton) { set(cur.copy(strokeWidth = w)) }.semantics { selected = on }
                                    .padding(6.dp).testTag("sym_stroke_$i"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Canvas(Modifier.width(46.dp).height(18.dp)) {
                                        drawLine(if (on) Champagne.Soft else Color.White, Offset(4.dp.toPx(), size.height / 2), Offset(size.width - 4.dp.toPx(), size.height / 2),
                                            (w * 1.3f).dp.toPx(), StrokeCap.Round)
                                    }
                                    Text(stringResource(listOf(R.string.sym_thin, R.string.sym_normal, R.string.sym_thick, R.string.bold)[i]), color = Color.White,
                                        fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Slider(cur.strokeWidth, { set(cur.copy(strokeWidth = ShapeMath.clampStroke(round(it * 2f) / 2f))) },
                                Modifier.width(220.dp).testTag("sym_stroke"), valueRange = ShapeMath.STROKE_MIN..ShapeMath.STROKE_MAX, colors = slider152())
                        }
                        "size" -> Stepped("−10 %", "+10 %", "sym_size", scale, 0.25f..4f, 0.1f) { f ->
                            set(cur.copy(w = (start.w * f).coerceAtLeast(2f), h = (start.h * f).coerceAtLeast(2f))) }
                        "rotate" -> Stepped("−15°", "+15°", "sym_rotate", ShapeMath.norm(cur.rotation), 0f..359f, 15f, wrap = true) { set(cur.copy(rotation = round(it))) }
                        "opacity" -> Stepped("−10 %", "+10 %", "sym_opacity", alpha / 255f, 0.1f..1f, 0.1f) { v ->
                            set(cur.copy(color = (cur.color and 0x00FFFFFF) or (round(v * 255f).toInt().coerceIn(26, 255) shl 24))) }
                        "mirror" -> Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill(stringResource(R.string.flip_horizontal), "sym_flip_h", Modifier.weight(1f)) { set(flipOverlay(cur, true)) }
                            Pill(stringResource(R.string.flip_vertical), "sym_flip_v", Modifier.weight(1f)) { set(flipOverlay(cur, false)) }
                        }
                        else -> Pill(stringResource(R.string.shape_filled), "sym_filled", Modifier.padding(horizontal = 14.dp).fillMaxWidth(), on = cur.filled) {
                            set(cur.copy(filled = !cur.filled)) }
                    }
                }
                var more165 by remember { mutableStateOf(false) }
                val lines165 = if (tools.size <= 5) listOf(tools) else listOf(tools.take(4) + "more165") + if (more165) tools.drop(4).chunked(5) else emptyList()
                Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp).testTag("sym_tools")) { lines165.forEach { line165 -> Row(Modifier.fillMaxWidth()) {
                    line165.forEach { k ->
                        val on = if (k == "more165") more165 else k == shown
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Tab) { if (k == "more165") more165 = !more165 else tool = k }
                            .semantics { selected = on }.padding(vertical = 4.dp).testTag("sym_tool_$k"), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(50.dp).clip(CircleShape).choice152(on, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(if (k == "more165") Icons.Outlined.MoreHoriz else icon152(k), null, tint = Champagne.Soft, modifier = Modifier.size(25.dp))
                            }
                            io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(stringResource(if (k == "more165") R.string.more else title152(k)), if (on) Champagne.Soft else Color.White,
                                Modifier.fillMaxWidth().padding(top = 4.dp, start = 2.dp, end = 2.dp), maxSp = 12.5f, minSp = 9f)
                        }
                    }
                } } }
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                    Text(stringResource(R.string.d152_back_to_start), color = if (cur != start) Color.White else Color(0xFF6A6A6E), fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = cur != start, role = Role.Button) { set(start) }.heightIn(min = 48.dp).padding(12.dp).testTag("sym_reset"))
                    if (onAdvanced != null && cur.kind != OverlayKind.INK) Text(stringResource(R.string.d152_more_options), color = Color.White, fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button) { onAdvanced(cur) }.heightIn(min = 48.dp).padding(12.dp).testTag("sym_advanced"))
                }
            }
        }
    }
}

private fun title152(k: String): Int = when (k) {
    "stroke" -> R.string.sym_stroke; "size" -> R.string.sym_size; "rotate" -> R.string.sym_rotate; "opacity" -> R.string.opacity
    "mirror" -> R.string.d152_mirror; "fill" -> R.string.shape_filled; else -> R.string.ed_colour
}

@Suppress("DEPRECATION")
private fun icon152(k: String): ImageVector = when (k) {
    "stroke" -> Icons.Outlined.LineWeight; "size" -> Icons.Outlined.AspectRatio; "rotate" -> Icons.Outlined.RotateRight
    "opacity" -> Icons.Outlined.Opacity; "mirror" -> Icons.Outlined.Flip; "fill" -> Icons.Outlined.FormatColorFill; else -> Icons.Outlined.Palette
}

@Composable
private fun slider152() = SliderDefaults.colors(thumbColor = Champagne.Soft, activeTrackColor = Champagne.Soft, inactiveTrackColor = Color(0xFF3A3A3A))

@Composable
private fun Pill(label: String, tag: String, modifier: Modifier, on: Boolean = false, run: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.heightIn(min = 54.dp).clip(shape).choice152(on, shape).clickable(role = Role.Button, onClick = run)
        .semantics { selected = on }.padding(8.dp).testTag(tag), contentAlignment = Alignment.Center) {
        Text(label, color = if (on) Champagne.Soft else Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** one slider with a small step button on each side */
@Composable
private fun Stepped(less: String, more: String, tag: String, value: Float, range: ClosedFloatingPointRange<Float>, step: Float,
                    wrap: Boolean = false, onChange: (Float) -> Unit) {
    fun go(by: Float) = onChange(if (wrap) ShapeMath.norm(value + by) else (value + by).coerceIn(range.start, range.endInclusive))
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Pill(less, "${tag}_less", Modifier.width(76.dp)) { go(-step) }
        Slider(value.coerceIn(range.start, range.endInclusive), onChange, Modifier.weight(1f).padding(horizontal = 8.dp).testTag(tag), valueRange = range, colors = slider152())
        Pill(more, "${tag}_more", Modifier.width(76.dp)) { go(step) }
    }
}
