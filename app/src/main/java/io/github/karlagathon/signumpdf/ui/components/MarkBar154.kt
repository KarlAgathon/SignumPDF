package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.outlined.LineWeight
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.MarkupType
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlin.math.abs
import kotlin.math.roundToInt

/** what the marking bar can stay switched on for */
enum class MarkTool154(val type: MarkupType, val label: Int) {
    HIGHLIGHT(MarkupType.HIGHLIGHT, R.string.highlight), UNDERLINE(MarkupType.UNDERLINE, R.string.underline),
    STRIKE(MarkupType.STRIKEOUT, R.string.strikeout), NOTE(MarkupType.HIGHLIGHT, R.string.note);

    val icon: ImageVector get() = when (this) {
        HIGHLIGHT -> Icons.Outlined.BorderColor; UNDERLINE -> Icons.Outlined.FormatUnderlined
        STRIKE -> Icons.Outlined.FormatStrikethrough; NOTE -> Icons153.Note
    }
}

/** an extra entry of the bar (Copy, Edit …), shown only while text is chosen */
class MarkExtra154(val key: String, val icon: ImageVector, val label: String, val run: () -> Unit)

/** The marking bar: its place (1.5.7: fixed on the screen, see [BarSpot157]) and what is being chosen in it. */
@Stable
class MarkBarState154 : BarSpot157("mark") {
    /** the look is being chosen: 0 = no, 1 = colour, 2 = line strength and opacity */
    var styling by mutableIntStateOf(0)
}

/**
 * 1.5.4 (owner 22.12.2026, mockup "Traka za označavanje"): the floating marking bar, the same in a document and in
 * Smart Read. A tool stays on until it is tapped again. 1.5.7: anywhere on the screen, Hide leaves a small tab, Close nothing.
 */
@Composable
fun BoxScope.MarkBar154(bar: MarkBarState154, tool: MarkTool154?, extras: List<MarkExtra154>, onClose: () -> Unit,
                       /** 1.5.9: one long row, in the order the user chose */
                       long: Boolean = false, arrange: (@Composable (List<BarItem157>) -> List<BarItem157>)? = null, onTool: (MarkTool154) -> Unit) {
    val type = tool?.type ?: MarkupType.HIGHLIGHT
    val style = MarkStyles156.of(type)
    val names = MarkTool154.entries.associateWith { stringResource(it.label) }
    val colour = stringResource(R.string.sel_colour); val width = stringResource(R.string.i145_thickness); val opacity = stringResource(R.string.opacity)
    val entries = { wide: Boolean ->
        MarkTool154.entries.map { t -> BarItem157(t.name, t.icon, names.getValue(t), t == tool) { onTool(t) } } +
            BarItem157("colour", null, colour, colour = Color(style.argb)) { bar.styling = 1 } +
            (if (wide && type != MarkupType.HIGHLIGHT) listOf(BarItem157("width", Icons.Outlined.LineWeight, width) { bar.styling = 2 }) else emptyList()) +
            (if (wide) listOf(BarItem157("opacity", Icons.Outlined.Opacity, opacity) { bar.styling = 2 }) else emptyList()) +
            extras.map { e -> BarItem157("x_" + e.key, e.icon, e.label) { e.run() } }
    }
    val all = entries(true); val row = arrange?.invoke(all) ?: all
    FloatBar157(bar, "mark_bar154", tool?.icon ?: Icons153.Pen, { wide -> if (long) row else entries(wide) }, onClose, long = long, rowKey = extras.isEmpty(), hideTag = "mark_hide154", moveTag = "mark_move154", tabTag = "mark_tab154", closeTag = "mark_close157",
        itemTag = { k -> when (k) { "colour", "width", "opacity" -> "mark_${k}156"; else -> "mark_$k" } },
        inside = if (bar.styling == 0) null else { { StylePanel156(type, MarkStyles156.of(type), { MarkStyles156.put(type, it) }, { bar.styling = 0 }, part = bar.styling - 1) } })
}
