package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.clip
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

/** 1.6.9 (approved drawing "Reorder"): what stands on the bar and what waits under More, each part in its own order */
@Composable
internal fun Reorder169(layout: String, items: List<Pair<String, BarItem157>>, default: List<Pair<String, Boolean>>, close: () -> Unit) {
    val by = items.toMap()
    var order by remember(default, Prefs.barRevision145) { mutableStateOf(Bar169.merge(Prefs.savedBar169(layout), default)) }
    fun store(next: List<Pair<String, Boolean>>) { order = next; Prefs.setBarLayout145(layout, next) }
    Dialog(close, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0B0B0C)).windowInsetsPadding(WindowInsets.safeDrawing).testTag("reorder165")) {
            val wide = maxWidth >= 600.dp
            val part: @Composable (Boolean) -> Unit = { onBar ->
                Text(stringResource(if (onBar) R.string.dm169_on_bar else R.string.dm169_in_more, Bar169.MAX + 1), color = Color(0xFF9A9AA2), fontSize = 14.sp,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp))
                val rows = order.filter { it.second == onBar }.mapNotNull { (k, on) -> by[k]?.let { DragRow149(k, it.label, it.icon, on, locked = k == Bar169.LOCKED, danger = k == Bar169.LOCKED) } }
                DragList149(rows, onMove = { a, b ->
                    // the list shows only what exists here, so places are turned into places of the whole order
                    val whole = order.filter { it.second == onBar }.map { it.first }
                    store(Bar169.move(order, onBar, whole.indexOf(rows[a].id), whole.indexOf(rows[b].id)))
                }, onToggle = { k -> store(Bar169.toggle(order, k)) }, tagPrefix = "reorder165", surface = Color(0xFF151518))
            }
            Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(close, Modifier.testTag("reorder169_back")) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = Color.White) }
                    Text(stringResource(R.string.d159_bar_tune), color = Color.White, fontSize = 20.sp, modifier = Modifier.padding(start = 10.dp))
                }
                if (wide) Row(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f)) { part(true) }
                    Column(Modifier.weight(1f)) { part(false) }
                } else Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { part(true); part(false) }
                val shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
                Box(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp).clip(shape).border(1.dp, Champagne.Line, shape)
                    // back to how it came: what was chosen in an earlier version goes as well
                    .clickable { Prefs.setBarLayout145(layout.replace("sel169_", "sel165_"), null); Prefs.setBarLayout145(layout, null) }.testTag("reorder169_reset"), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.t145_reset), color = Champagne.Soft, fontSize = 16.sp)
                }
            }
        }
    }
}
