package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.components.Blue180
import io.github.karlagathon.signumpdf.ui.components.Hint180
import io.github.karlagathon.signumpdf.ui.theme.Champagne

/** one icon on the left. [lit] = it can do something now; a grey one says with [why] what to do first; [red] = the bin */
internal class Key180(val id: String, val icon: ImageVector, val label: String, val on: Boolean = false, val lit: Boolean = true, val why: Int = 0, val red: Boolean = false, val tag: String = "dock180_$id")

/** Pure (tested): the icons get smaller before they would run out of the screen */
internal object Size180 {
    val STEPS = listOf(46 to 14, 46 to 9, 42 to 7, 38 to 6, 34 to 5)
    fun high(n: Int, s: Pair<Int, Int>) = n * s.first + (n - 1) * s.second
    fun fit(n: Int, roomDp: Float): Pair<Int, Int> = STEPS.firstOrNull { high(n, it) + 12 <= roomDp } ?: STEPS.last()
}

/**
 * 1.8.0 (owner 27.12.2026, mockups "Ikone", "Kanta boja A", "Polozeno"): the same icons in every mode, on the left, over the page. [barTop]..[barBottom] = an open
 * menu in the window; the icons step above or below it. [faint] = the finger works on the page right now, the icons let it through.
 */
@Composable
internal fun BoxScope.Dial180(keys: List<Key180>, barTop: Float = -1f, barBottom: Float = -1f, faint: Boolean = false, onPick: (String) -> Unit) {
    var room by remember { mutableIntStateOf(0) }; var wide by remember { mutableIntStateOf(0) }; var from by remember { mutableFloatStateOf(0f) }
    val d = LocalDensity.current
    var said by remember { mutableStateOf<Key180?>(null) }; var saidAt by remember { mutableIntStateOf(0) }
    LaunchedEffect(said, saidAt) { if (said != null) { kotlinx.coroutines.delay(3000); said = null } }
    Box(Modifier.matchParentSize().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).onSizeChanged { room = it.height; wide = it.width }.onGloballyPositioned { from = it.positionInWindow().y }) {
        if (room == 0) return@Box
        val lying = wide > room
        val top = if (barTop < 0f) null else barTop - from; val bottom = if (barTop < 0f) null else barBottom - from
        // a menu over the whole width takes the room above or below it away
        val beside = wide > with(d) { 600.dp.toPx() }
        val t = if (beside) null else top; val b = if (beside) null else bottom
        val free = if (t == null || b == null) room.toFloat() else maxOf(t, room - b)
        val (icon, gap) = Size180.fit(keys.size, with(d) { free.toDp() }.value)
        val high = with(d) { Size180.high(keys.size, icon to gap).dp.toPx() }
        var share by remember(lying) { mutableFloatStateOf(Prefs.sheet180("dial", lying).second) }
        val own = Dock179.place(room.toFloat(), high, t, b, with(d) { 6.dp.toPx() }) ?: return@Box
        val hand = if (share.isNaN()) own else share * (room - high)
        val y = if (t != null && b != null && hand + high > t && hand < b) own else hand
        Column(Modifier.offset { IntOffset(4.dp.roundToPx(), y.toInt()) }.alpha(if (faint) .13f else 1f).testTag("dock144").pointerInput(lying, room, high) {
            detectVerticalDragGestures(onDragEnd = { Prefs.putSheet180("dial", lying, 0f, share) }) { ch, dy -> ch.consume()
                val now = if (share.isNaN()) own / (room - high).coerceAtLeast(1f) else share; share = (now + dy / (room - high).coerceAtLeast(1f)).coerceIn(0f, 1f) }
        }, verticalArrangement = Arrangement.spacedBy(gap.dp)) {
            keys.forEach { k -> key(k.id) { if (k.red) Bin180(k, icon.dp, !faint) { onPick(k.id) } else Icon180(k, icon.dp, said?.id == k.id, !faint) { if (k.lit) { said = null; onPick(k.id) } else { said = k; saidAt++ } } } }
        }
        said?.let { k -> val n = keys.indexOfFirst { it.id == k.id }.coerceAtLeast(0)
            val left = with(d) { (4 + icon + 9).dp.roundToPx() }; val middle = y + with(d) { (n * (icon + gap) + icon / 2f).dp.toPx() }
            if (k.why != 0) Hint180(stringResource(k.why), Icons.Outlined.TouchApp, Modifier.align(Alignment.TopStart), left, -1) { h -> (middle - h / 2).toInt() } }
    }
}

@Composable
private fun Icon180(k: Key180, size: Dp, asked: Boolean, live: Boolean, run: () -> Unit) {
    val s = RoundedCornerShape(size * .31f); val gold = Color(0xFFE2C98F)
    Box(Modifier.size(size).clip(s).background(if (k.on) Champagne.Chosen else Color(0xFF242427)).border(if (k.on || asked) 2.dp else 1.dp, if (asked) Blue180 else if (k.on) Color(0xFFC8AA72) else if (k.lit) gold.copy(alpha = .7f) else Color(0xFF3D3D42), s)
        .clickable(enabled = live, role = Role.Button, onClickLabel = k.label, onClick = run).semantics { contentDescription = k.label; selected = k.on }.testTag(k.tag), contentAlignment = Alignment.Center) {
        Icon(k.icon, null, tint = if (k.lit) gold else Color(0xFF6A6A6F), modifier = Modifier.size(size * .57f)) }
}

/** the bin comes only when something is chosen; a thin red line runs round it once, then it is quiet */
@Composable
private fun Bin180(k: Key180, size: Dp, live: Boolean, run: () -> Unit) {
    val red = Color(0xFFE5484D); val s = RoundedCornerShape(size * .31f)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val still = remember { runCatching { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
    val come = remember { Animatable(if (still) 1f else .7f) }; val line = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) { come.animateTo(1f, tween(200)); line.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) } }
    Box(Modifier.size(size).scale(come.value).clip(s).background(Color(0xFF141416)).drawWithContent {
        drawContent()
        val w = 1.5.dp.toPx(); val r = size.toPx() * .31f; val p = w / 2
        // from the middle of the upper edge, clockwise
        val path = Path().apply { addRoundRect(RoundRect(Rect(Offset(p, p), Size(this@drawWithContent.size.width - w, this@drawWithContent.size.height - w)), CornerRadius(r - p))) }
        drawPath(path, Color(0xFF4A2326), style = Stroke(1.dp.toPx()))
        val m = PathMeasure().apply { setPath(path, true) }; val part = Path(); m.getSegment(0f, m.length * line.value, part, true); drawPath(part, red, style = Stroke(w))
    }.clickable(enabled = live, role = Role.Button, onClickLabel = k.label, onClick = run).semantics { contentDescription = k.label }.testTag(k.tag), contentAlignment = Alignment.Center) {
        Icon(k.icon, null, tint = Color.White, modifier = Modifier.size(size * .57f)) }
}
