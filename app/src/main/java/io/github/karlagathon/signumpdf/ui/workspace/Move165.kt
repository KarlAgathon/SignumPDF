package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.TextButton
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.components.BarItem157
import io.github.karlagathon.signumpdf.ui.components.DragList149
import io.github.karlagathon.signumpdf.ui.components.DragOrder149
import io.github.karlagathon.signumpdf.ui.components.DragRow149
import io.github.karlagathon.signumpdf.ui.components.Entry157
import io.github.karlagathon.signumpdf.ui.components.Grid165
import io.github.karlagathon.signumpdf.ui.components.panel165
import io.github.karlagathon.signumpdf.ui.theme.Champagne

/** 1.6.5 (owner 25.12.2026, "ne vidim više joystick"): a large joystick, the arrows and the rest beside it in two rows */
@Composable
internal fun RowScope.MovePanel165(st: WsState, items: List<BarItem157>, modifier: Modifier) {
    DisposableEffect(Unit) { onDispose { st.oneBar159.panel165 = null } }
    Row(modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        items.firstOrNull { it.key == "knob" }?.let { k -> Box(Modifier.padding(horizontal = 4.dp).testTag("tool153_knob")) { k.draw?.invoke() } }
        val others = items.filter { it.key != "knob" }
        BoxWithConstraints(Modifier.weight(1f).onGloballyPositioned { st.oneBar159.panel165 = Rect(it.positionInWindow(), it.size.toSize()) }.panel165()) {
            val columns = (maxWidth.value / 58f).toInt().coerceIn(2, 8)
            Grid165(others.size, columns, 68) { i, m -> val e = others[i]; Entry157(e, "tool153_${e.key}", m, 1, true) }
        }
    }
}

/** which entries stand in front: drag the lines; a switched-off one is not lost, it waits at the end of More */
@Composable
internal fun Reorder165(layout: String, items: List<BarItem157>, close: () -> Unit) {
    val keys = items.map { it.key }; val by = items.associateBy { it.key }
    var order by remember { mutableStateOf(Prefs.barLayout145(layout, keys)) }
    fun store(next: List<Pair<String, Boolean>>) { order = next; Prefs.setBarLayout145(layout, next) }
    Dialog(close) {
        Column(Modifier.widthIn(max = 520.dp).background(Color(0xFF0F0F11), androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).padding(12.dp).testTag("reorder165")) {
            Text(stringResource(R.string.d159_bar_tune), color = Color.White, fontSize = 18.sp, modifier = Modifier.padding(8.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                DragList149(order.mapNotNull { (k, on) -> by[k]?.let { DragRow149(k, it.label, it.icon, on) } }, onMove = { a, b -> store(DragOrder149.move(order, a, b)) },
                    onToggle = { k -> store(order.map { if (it.first == k) k to !it.second else it }) }, tagPrefix = "reorder165", surface = Color(0xFF151518))
            }
            Row { TextButton({ Prefs.setBarLayout145(layout, null); order = Prefs.barLayout145(layout, keys) }, Modifier.weight(1f)) { Text(stringResource(R.string.t145_reset), color = Champagne.Soft) }
                TextButton(close) { Text(stringResource(R.string.done), color = Champagne.Soft) } }
        }
    }
}
