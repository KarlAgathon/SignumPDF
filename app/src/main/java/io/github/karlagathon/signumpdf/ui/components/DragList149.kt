package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.Icons
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** where a dragged row lands: pure, so it is tested without a screen */
object DragOrder149 {
    fun target(from: Int, dragPx: Float, rowPx: Float, size: Int): Int {
        if (rowPx <= 0f || size <= 0) return from
        return (from + (dragPx / rowPx).roundToInt()).coerceIn(0, size - 1)
    }
    fun <T> move(list: List<T>, from: Int, to: Int): List<T> {
        if (from == to || from !in list.indices || to !in list.indices) return list
        return list.toMutableList().apply { add(to, removeAt(from)) }
    }
}

class DragRow149(val id: String, val label: String, val icon: ImageVector?, val on: Boolean, val locked: Boolean = false, val danger: Boolean = false)

private val Gold = Color(0xFFE2C98F)
private val Danger169 = Color(0xFFE5484D)

/**
 * 1.4.9 item 9 (owner 21.12.2026: "hold the dots and drag up/down — not arrows; a small switch to turn off"):
 * each row has a ⋮⋮ handle on the left (drag up/down, the others make room) and a gold switch on the right.
 * A [DragRow149.locked] row (e.g. More) cannot be switched off so the editor is always reachable again.
 */
@Composable
fun DragList149(rows: List<DragRow149>, onMove: (Int, Int) -> Unit, onToggle: (String) -> Unit, tagPrefix: String = "drag149",
                surface: Color = Color(0xFF1E1D1B), text: Color = Color.White, muted: Color = Color(0xFF8A8A8F)) {
    val density = LocalDensity.current
    val rowH = 64.dp
    val rowPx = with(density) { (rowH + 8.dp).toPx() }
    var dragging by remember { mutableIntStateOf(-1) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val latestRows by rememberUpdatedState(rows)
    val latestMove by rememberUpdatedState(onMove)
    Column {
        rows.forEachIndexed { i, r ->
            val target = if (dragging >= 0) DragOrder149.target(dragging, dragY, rowPx, rows.size) else -1
            // the others make room while a row is dragged
            val shift = when {
                dragging < 0 || i == dragging -> 0f
                dragging < i && i <= target -> -rowPx
                dragging > i && i >= target -> rowPx
                else -> 0f
            }
            val lifted = i == dragging
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)
                .offset { IntOffset(0, (if (lifted) dragY else shift).roundToInt()) }
                .then(if (lifted) Modifier.shadow(10.dp, RoundedCornerShape(16.dp)) else Modifier)
                .height(rowH).clip(RoundedCornerShape(16.dp))
                .background(if (lifted) Color(0xFF332C1F) else surface)
                .border(if (lifted) 2.dp else 1.dp, if (lifted) Gold else Color(0xFF34322E), RoundedCornerShape(16.dp))
                .testTag("${tagPrefix}_row_${r.id}"), verticalAlignment = Alignment.CenterVertically) {
                // handle
                Box(Modifier.width(52.dp).height(rowH).pointerInput(r.id) {
                    detectDragGestures(
                        onDragStart = { dragging = latestRows.indexOfFirst { it.id == r.id }; dragY = 0f },
                        onDragEnd = {
                            val from = dragging
                            val to = DragOrder149.target(from, dragY, rowPx, latestRows.size)
                            dragging = -1; dragY = 0f
                            if (from >= 0) latestMove(from, to)
                        },
                        onDragCancel = { dragging = -1; dragY = 0f },
                    ) { ch, d -> ch.consume(); dragY += d.y }
                }.semantics { contentDescription = r.label }.testTag("${tagPrefix}_handle_${r.id}"), contentAlignment = Alignment.Center) {
                    Column {
                        repeat(3) {
                            Row(Modifier.padding(vertical = 2.dp)) {
                                repeat(2) { Box(Modifier.padding(horizontal = 2.dp).size(5.dp).clip(CircleShape).background(if (lifted) Gold else Color(0xFF9A9A9F))) }
                            }
                        }
                    }
                }
                if (r.icon != null) Icon(r.icon, null, tint = if (r.danger) Danger169 else if (r.on) Gold else muted, modifier = Modifier.size(28.dp))
                Text(r.label, color = if (r.danger) Danger169 else if (r.on) text else muted, fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 14.dp))
                // switch; what may not be taken away carries a lock instead
                if (r.danger) Icon(Icons.Outlined.Lock, null, tint = muted, modifier = Modifier.padding(end = 26.dp).size(24.dp))
                else Box(Modifier.padding(end = 14.dp).size(width = 50.dp, height = 28.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (r.on) Color(0xFF3A3324) else Color(0xFF242427))
                    .border(1.dp, if (r.on) Champagne.Line else Color(0xFF4A4A4F), RoundedCornerShape(14.dp))
                    .clickable(enabled = !r.locked, role = Role.Switch) { onToggle(r.id) }
                    .semantics { stateDescription = if (r.on) "on" else "off" }.testTag("${tagPrefix}_on_${r.id}")) {
                    Box(Modifier.align(if (r.on) Alignment.CenterEnd else Alignment.CenterStart).padding(3.dp).size(22.dp).clip(CircleShape)
                        .background(if (r.on) Gold else Color(0xFF8A8A8F)))
                }
            }
        }
    }
}
