package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.GoldRound153
import io.github.karlagathon.signumpdf.ui.components.Hide180
import io.github.karlagathon.signumpdf.ui.components.Icons183
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlin.math.atan2
import kotlin.math.hypot

/*
 * 1.8.2 (approved 28.12.2026, "Kropanje B"): one low row at the bottom, so the paper gets the room; the other tools come with More and go with Hide.
 * Lying down the same buttons stand in a column at the right. How edges are found is not touched here.
 * 1.8.4 (approved 29.12.2026, "A+"): icons and words of the row a good size larger; lying down, where the column has no room for that, half of it.
 * 1.8.3 (approved 28.12.2026): Ratio and Free stand in the row and the one that is on is lit; Cancel is the cross at the top left; the bars are lower.
 */
internal class Crop182(
    val ready: Boolean, val may: Boolean, val more: Boolean, val free: Boolean, val ratio: Boolean, val straighten: Boolean, val zoom: Boolean, val tilt: Float,
    val onTilt: (Float) -> Unit, val onTiltDone: () -> Unit, val onFree: () -> Unit, val onRatio: () -> Unit, val onShape: (Float) -> Unit, val onStraighten: () -> Unit, val onZoom: () -> Unit,
    val onCancel: () -> Unit, val onFind: () -> Unit, val onWhole: () -> Unit, val onMore: () -> Unit, val onDone: () -> Unit)

/** a side can be held only where its middle stands clear of both corners; [dp] = one dp in pixels of the picture as it is shown */
internal fun sideRoom182(q: List<Float>, side: Int, box: IntSize, dp: Float): Boolean { val n = (side + 1) % 4
    return hypot((q[n * 2] - q[side * 2]) * box.width, (q[n * 2 + 1] - q[side * 2 + 1]) * box.height) >= 84f * dp }

/** a gold bar in the middle of every side; [held] = the one under the finger, or -1 */
internal fun DrawScope.cropSides182(q: List<Float>, held: Int, zoom: Float) {
    val k = 1.dp.toPx() / zoom; val box = IntSize(size.width.toInt(), size.height.toInt())
    for (i in 0..3) { if (!sideRoom182(q, i, box, k)) continue
        val n = (i + 1) % 4; val a = Offset(q[i * 2] * size.width, q[i * 2 + 1] * size.height); val b = Offset(q[n * 2] * size.width, q[n * 2 + 1] * size.height)
        val m = (a + b) / 2f; val big = if (i == held) 1.25f else 1f; val l = 30f * k * big; val h = 9f * k * big
        rotate(Math.toDegrees(atan2(b.y - a.y, b.x - a.x).toDouble()).toFloat(), m) {
            drawRoundRect(Color(0xCC000000), Offset(m.x - l / 2 - 1.6f * k, m.y - h / 2 - 1.6f * k), Size(l + 3.2f * k, h + 3.2f * k), CornerRadius(h))
            drawRoundRect(Gold149, Offset(m.x - l / 2, m.y - h / 2), Size(l, h), CornerRadius(h / 2))
        }
    }
}

@Composable
private fun Small182(content: @Composable () -> Unit) { val d = LocalDensity.current; CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(1.3f)), content = content) }

/** how much larger than in 1.8.3 icons and words are. Pure (tested): lying down five buttons share the height; the other tools give way on a low screen, there the page needs the room */
internal object Size184 {
    const val ROW = 1.24f
    fun row(beside: Boolean, high: Int) = if (!beside) ROW else if (high >= 480) 1.2f else 1.1f
    fun tools(beside: Boolean, high: Int) = if (beside) row(true, high) else if (high >= 700) 1.16f else 1f
}
private val LocalSize184 = androidx.compose.runtime.compositionLocalOf { 1f }
@Composable
private fun Sized184(k: Float, content: @Composable () -> Unit) = CompositionLocalProvider(LocalSize184 provides k, content = content)

/** an icon and its word; what is on has a golden ground behind its icon only, so nothing touches its neighbour */
@Composable
private fun Key182(icon: ImageVector?, label: String, tag: String, modifier: Modifier, on: Boolean = false, enabled: Boolean = true, says: String = label, open: Boolean = false, draw: (@Composable () -> Unit)? = null, run: () -> Unit) {
    val c = LocalSignum.current; val gold = Color(0xFFE2C98F); val k = LocalSize184.current
    Column(modifier.clip(RoundedCornerShape(14.dp)).clickable(enabled = enabled, role = Role.Button, onClick = run).semantics { contentDescription = says; selected = on || open }.testTag(tag).padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(46.dp * k, 29.dp * k).clip(RoundedCornerShape(15.dp * k)).background(if (on) gold else if (open) Color(0xFF3A3222) else Color.Transparent), contentAlignment = Alignment.Center) { if (draw != null) Box(Modifier.graphicsLayer { scaleX = k; scaleY = k }) { draw() } else if (icon != null) Icon(icon, null, tint = if (on) Color(0xFF1A1408) else if (enabled) gold else c.muted, modifier = Modifier.size(25.dp * k)) }
        AdaptiveLabel(label, if (!enabled) c.muted else if (on) gold else Color.White, Modifier.fillMaxWidth().padding(top = 2.dp), maxSp = 13f * k, minSp = 9.5f, lines = 1)
    }
}

/** Auto, Ratio, Free, More and the gold check */
@Composable
internal fun ColumnOrRow182(beside: Boolean, content: @Composable (Modifier) -> Unit) {
    if (beside) Column(Modifier.width(92.dp).fillMaxHeight().padding(end = 6.dp, top = 4.dp, bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { content(Modifier.weight(1f).fillMaxWidth()) }
    else Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 6.dp).height(72.dp).testTag("crop_bar"), verticalAlignment = Alignment.CenterVertically) { content(Modifier.weight(1f).fillMaxHeight()) } }
}

@Composable
internal fun CropBar182(a: Crop182, beside: Boolean) = Small182 { val high = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    Sized184(Size184.row(beside, high)) { ColumnOrRow182(beside) { m ->
        Key182(Icons.Outlined.AutoFixHigh, stringResource(R.string.c183_auto), "crop_find", m, enabled = a.ready, says = stringResource(R.string.c182_auto), run = a.onFind)
        Key182(Icons183.Ratio, stringResource(R.string.crop_ratio), "crop_ratio", m, a.ratio, a.ready, run = a.onRatio)
        Key182(Icons183.Free, stringResource(R.string.w160_free), "crop_free", m, a.free, a.ready, run = a.onFree)
        Key182(Icons.Outlined.MoreHoriz, stringResource(R.string.more), "crop_more", m, open = a.more, run = a.onMore)
        val done = stringResource(R.string.done)
        Box(m, contentAlignment = Alignment.Center) { Box(Modifier.clip(CircleShape).clickable(enabled = a.may, role = Role.Button, onClick = a.onDone).semantics { contentDescription = done }.testTag("crop_apply")) { GoldRound153(Icons.Outlined.Check, if (beside) 54.dp else 59.dp, a.may) } }
    } }
}

/** the other tools, above the row (or beside the column): it stands in the room of the page, so no corner lies under it */
@Composable
internal fun CropTools182(a: Crop182, beside: Boolean) = Small182 { val size = Size184.tools(beside, androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp); Sized184(size) {
    val shape = RoundedCornerShape(22.dp)
    val keys: List<@Composable (Modifier) -> Unit> = listOf(
        { m -> Key182(Icons.Outlined.Fullscreen, stringResource(R.string.w160_whole), "crop_whole", m, enabled = a.ready, run = a.onWhole) },
        { m -> Shape182("A4", "crop_a4", m, a, 1.4142f, .71f) }, { m -> Shape182(stringResource(R.string.crop_card), "crop_card", m, a, 85.6f / 53.98f, 1.5f) }, { m -> Shape182("1:1", "crop_square", m, a, 1f, 1f) }, { m -> Shape182("Letter", "crop_letter", m, a, 11f / 8.5f, .78f) },
        { m -> Key182(Icons.AutoMirrored.Outlined.RotateRight, stringResource(R.string.d153_straighten), "crop_straighten", m, a.straighten, a.ready, run = a.onStraighten) },
        { m -> Key182(Icons.Outlined.ZoomIn, stringResource(R.string.d153_zoom_in), "crop_zoom", m, a.zoom, a.ready, run = a.onZoom) })
    val inside: @Composable ColumnScope.() -> Unit = {
        // the slider and the word about zooming stand in the place of the title, so the page never changes its size while a tool is used
        Row(Modifier.fillMaxWidth().height(50.dp), verticalAlignment = Alignment.CenterVertically) {
            if (a.straighten) {
                Text("%+.1f°".format(java.util.Locale.ROOT, a.tilt), color = Gold149, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 2.dp).width(if (beside) 46.dp else 58.dp))
                androidx.compose.material3.Slider(a.tilt, a.onTilt, valueRange = -15f..15f, onValueChangeFinished = a.onTiltDone, colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Gold149, activeTrackColor = Gold149, inactiveTrackColor = LocalSignum.current.separator),
                    modifier = Modifier.weight(1f).padding(end = 6.dp).testTag("crop_tilt"))
            } else Text(stringResource(if (a.zoom) R.string.d153_crop_zoom_hint else R.string.c182_tools), color = if (a.zoom) Color(0xFFD8D3C6) else Color.White, fontSize = if (a.zoom) 12.sp else 16.sp, lineHeight = if (a.zoom) 15.sp else 20.sp,
                fontWeight = if (a.zoom) FontWeight.Normal else FontWeight.Bold, maxLines = if (a.zoom) 3 else 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 6.dp, end = 6.dp))
            Hide180(Modifier.testTag("crop_hide"), a.onMore, again = false)
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            keys.chunked(if (beside) 2 else 4).forEach { line -> Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) { line.forEach { it(Modifier.weight(1f).height((if (beside) 52.dp else 56.dp) * size + (if (LocalDensity.current.fontScale > 1.1f) 8.dp else 0.dp))) }; repeat((if (beside) 2 else 4) - line.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) } } }
        }
    }
    val face = Modifier.clip(shape).background(Color(0xFF15140F)).border(1.dp, Color(0xFFA88F5B), shape).testTag("crop_tools").padding(horizontal = 10.dp, vertical = 8.dp)
    if (beside) Column(Modifier.fillMaxHeight().padding(vertical = 6.dp), verticalArrangement = Arrangement.Center) { Column(Modifier.width(248.dp).then(face), content = inside) }
    else Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp), contentAlignment = Alignment.Center) { Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().then(face), content = inside) }
} }

@Composable
private fun Shape182(label: String, tag: String, modifier: Modifier, a: Crop182, ratio: Float, drawn: Float) = Key182(null, label, tag, modifier, enabled = a.ready, draw = { Sheet160(drawn) }) { a.onShape(ratio) }

/** 1.8.3: the cross = Cancel, what this screen is and what to do, and one step back / forward */
@Composable
internal fun CropTop183(onCancel: () -> Unit, steps: @Composable () -> Unit) = Small182 {
    Row(Modifier.fillMaxWidth().background(Color(0xFF0B0B0B)).padding(horizontal = 4.dp).heightIn(min = 48.dp).testTag("crop_top"), verticalAlignment = Alignment.CenterVertically) {
        CropCross183(onCancel)
        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(stringResource(R.string.c183_title), color = Color.White, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.c183_hint), color = Color(0xFFA8A39A), fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("crop_hint"))
        }
        steps()
    }
}
@Composable
internal fun CropCross183(onCancel: () -> Unit) { val name = stringResource(R.string.cancel)
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onCancel).semantics { contentDescription = name }.testTag("crop_cancel"), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(26.dp)) } }

/** what the finger holds: a corner, a whole side or the frame itself */
internal class Hold183(val corner: Int, val side: Int)

/**
 * 1.8.3: one hand for the whole room (it neither moves nor grows, unlike the photo in it), so the corner stays under the finger while the photo gives
 * way. [hit] = what lies under the first touch, or null.
 */
internal fun Modifier.cropHand183(key: Any?, off: Boolean, hit: (Offset) -> Hold183?, start: (Hold183, Offset) -> Unit, move: (Offset) -> Unit, end: (Boolean) -> Unit): Modifier = pointerInput(key, off) {
    if (off) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false); val what = hit(down.position) ?: return@awaitEachGesture
        start(what, down.position); down.consume(); var good = false
        try {
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed) { good = !c.isConsumed; break }
                if (c.positionChanged()) { move(c.position); c.consume() }
            }
        } finally { end(good) }
    }
}
