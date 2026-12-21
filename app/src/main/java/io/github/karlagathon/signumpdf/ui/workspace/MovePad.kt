package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.V2
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 1.4.0 item 24 (owner: a joystick beside the floating menu to move the text box): analog gold knob + arrows,
 * Fino 0.5 / Normal 1 / Brzo 5 mm, Vrati (back to where it started), Centar, and how far it moved. It hides to its
 * own left tab and never changes the text menu.
 */
@Composable
internal fun MovePad(
    stepMm: Float, onStepMm: (Float) -> Unit, offsetMm: Pair<Float, Float>, rotate: Boolean,
    onMove: (Float, Float) -> Unit, onRotate: (Float) -> Unit, onRelease: () -> Unit,
    onUndo: () -> Unit, onCenter: () -> Unit, onHide: () -> Unit,
    /** 1.4.0 (owner 16.12.2026): the pad itself can be dragged by its title bar */
    onDragPad: (Offset) -> Unit = {},
) {
    val c = LocalSignum.current
    val step = rememberUpdatedState(stepMm)
    val move = rememberUpdatedState(onMove)
    val release = rememberUpdatedState(onRelease)
    val scope = rememberCoroutineScope()
    Column(Modifier.width(190.dp).clip(RoundedCornerShape(22.dp))
        .background(Brush.verticalGradient(listOf(c.surface2, c.surface))).border(1.5.dp, V2.Gold.copy(alpha = .7f), RoundedCornerShape(22.dp))
        .padding(10.dp).testTag("move_pad"), horizontalAlignment = Alignment.CenterHorizontally) {
        // 1.4.6 item 9: the pad is dragged by its holder (ScaledPad144) in screen pixels, from the title or any free
        // part — a scaled-down title row was too small a target and its deltas were in the unscaled layer's units
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).testTag("move_pad_drag"),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.DragIndicator, null, tint = c.text2, modifier = Modifier.size(20.dp))
            Text("✥ " + stringResource(R.string.dp_move), color = V2.Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Box(Modifier.size(34.dp).clip(CircleShape).clickable(onClick = onHide).testTag("move_pad_hide"), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ChevronLeft, stringResource(R.string.sr_hide), tint = c.text2)
            }
        }
        // arrows around the analog knob
        Box(Modifier.size(128.dp), contentAlignment = Alignment.Center) {
            PadKey(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.move_up), Modifier.align(Alignment.TopCenter), { onMove(0f, -step.value) }, onRelease, "pad_up")
            PadKey(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.move_down), Modifier.align(Alignment.BottomCenter), { onMove(0f, step.value) }, onRelease, "pad_down")
            PadKey(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.move_left), Modifier.align(Alignment.CenterStart), { onMove(-step.value, 0f) }, onRelease, "pad_left")
            PadKey(Icons.AutoMirrored.Outlined.ArrowForward, stringResource(R.string.move_right), Modifier.align(Alignment.CenterEnd), { onMove(step.value, 0f) }, onRelease, "pad_right")
            // the knob: drag it, the object glides; further out = faster; let go = it springs back
            var knob by remember { mutableStateOf(Offset.Zero) }
            val radius = with(LocalDensity.current) { 22.dp.toPx() }
            Box(Modifier.size(54.dp).clip(CircleShape).background(V2.Gold.copy(alpha = .12f)).border(1.dp, V2.Gold.copy(alpha = .4f), CircleShape)
                .pointerInput(Unit) {
                    var job: Job? = null
                    detectDragGestures(
                        onDragStart = {
                            job = scope.launch {
                                while (true) {
                                    val v = knob / radius
                                    if (hypot(v.x, v.y) > 0.15f) move.value(v.x * step.value, v.y * step.value)
                                    delay(60)
                                }
                            }
                        },
                        onDragEnd = { job?.cancel(); knob = Offset.Zero; release.value() },
                        onDragCancel = { job?.cancel(); knob = Offset.Zero; release.value() },
                    ) { change, d ->
                        change.consume()
                        val n = knob + d
                        val len = hypot(n.x, n.y)
                        knob = if (len > radius) n * (radius / len) else n
                    }
                }.testTag("pad_knob"), contentAlignment = Alignment.Center) {
                Box(Modifier.offset { IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }.size(30.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFFF3DDA5), V2.Gold))))
            }
        }
        val moved = String.format(java.util.Locale.ROOT, "↔ %+.1f   ↕ %+.1f", offsetMm.first, offsetMm.second) + " mm"
        Text(moved, color = c.text2, fontSize = 12.sp)
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(0.5f to R.string.dp_fine, 1f to R.string.dp_normal, 5f to R.string.dp_fast).forEach { (mm, l) ->
                val on = stepMm == mm
                Column(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if (on) V2.Gold else c.surface2).clickable { onStepMm(mm) }
                    .padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(l), color = if (on) Color.Black else c.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text((if (mm < 1f) "0.5" else mm.toInt().toString()) + " mm", color = if (on) Color.Black else c.muted, fontSize = 10.sp)
                }
            }
        }
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallIcon(Icons.Outlined.Undo, stringResource(R.string.dp_undo), onUndo)
            SmallIcon(Icons.Outlined.CenterFocusStrong, stringResource(R.string.dp_center), onCenter)
            if (rotate) {
                PadKey(Icons.Outlined.RotateLeft, stringResource(R.string.rotate_left_1), Modifier, { onRotate(-1f) }, onRelease)
                PadKey(Icons.Outlined.RotateRight, stringResource(R.string.rotate_right_1), Modifier, { onRotate(1f) }, onRelease)
            }
        }
    }
}

@Composable
private fun SmallIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = LocalSignum.current
    Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface2).clickable(onClick = onClick)
        .semantics { contentDescription = label; role = Role.Button }, contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = V2.Gold, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SmallAct(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalSignum.current
    Row(modifier.clip(RoundedCornerShape(11.dp)).background(c.surface2).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = V2.Gold, modifier = Modifier.size(16.dp))
        Text(label, color = c.text, fontSize = 11.5.sp, maxLines = 1, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun PadKey(icon: ImageVector, label: String, modifier: Modifier, onStep: () -> Unit, onRelease: () -> Unit, tag: String? = null) {
    val c = LocalSignum.current
    val scope = rememberCoroutineScope()
    val stepNow = rememberUpdatedState(onStep)
    val releaseNow = rememberUpdatedState(onRelease)
    Box(modifier.size(40.dp).clip(CircleShape).background(c.surface2)
        .semantics { contentDescription = label; role = Role.Button }
        .pointerInput(Unit) {
            detectTapGestures(onPress = {
                stepNow.value()
                val job = scope.launch { delay(420); while (true) { stepNow.value(); delay(70) } }
                tryAwaitRelease(); job.cancel(); releaseNow.value()
            })
        }.then(if (tag != null) Modifier.testTag(tag) else Modifier), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = V2.Gold, modifier = Modifier.size(26.dp))
    }
}
