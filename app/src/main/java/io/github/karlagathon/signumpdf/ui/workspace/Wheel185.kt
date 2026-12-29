package io.github.karlagathon.signumpdf.ui.workspace

import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Pure (tested): what the wheel and the number keys do with a size */
internal object Size185 {
    const val LOW = 5f
    const val HIGH = 150f
    /** a finished number, or null while it is none yet ("1" on the way to "15") */
    fun typed(s: String): Float? = s.replace(',', '.').toFloatOrNull()?.takeIf { it in LOW..HIGH }?.let { (it * 10).roundToInt() / 10f }
    /** one key after the other: at most three figures, one comma, one figure behind it, never above the largest size */
    fun press(s: String, key: String): String = when {
        key == "<" -> s.dropLast(1)
        key == "," -> if (s.isEmpty() || ',' in s) s else "$s,"
        ',' in s -> if (s.substringAfter(',').isEmpty() && s.substringBefore(',').toFloat() < HIGH) s + key else s
        else -> (if (s == "0") key else s + key).let { n -> if (n.length > 3 || n.toFloat() > HIGH) s else n }
    }
    /** the wheel is a drum: the numbers above and below the middle lean away. [d] = how far a number is from the middle, in numbers */
    const val LEAN = .38f
    fun angle(d: Float): Float = d * LEAN
}

/** the small click at every number; no sound while the phone is silent */
private class Tick185(ctx: android.content.Context) {
    private val audio = ctx.getSystemService(AudioManager::class.java); private var last = 0L
    private val pool = runCatching { SoundPool.Builder().setMaxStreams(3).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build() }.getOrNull()
    private val sound = runCatching { pool?.load(ctx, R.raw.tick185, 1) }.getOrNull() ?: 0
    fun play(view: android.view.View) { val now = android.os.SystemClock.uptimeMillis(); if (now - last < 30) return; last = now
        view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
        if (sound != 0 && audio?.ringerMode == AudioManager.RINGER_MODE_NORMAL) runCatching { pool?.play(sound, .4f, .4f, 1, 0, 1f) } }
    fun close() { runCatching { pool?.release() } }
}

/**
 * 1.8.5 (approved 29.12.2026, "Velicina teksta B"): the size of a text like the wheel of a camera, moved up and down; a touch on the number and it is typed by hand.
 * [live] = while it turns, [done] = it stands still; [step] = one smaller or larger.
 */
@Composable
internal fun Wheel185(now: Float?, enabled: Boolean, itemTag: (String) -> String, step: (Boolean) -> Unit, live: (Float) -> Unit, done: (Float) -> Unit) {
    val low = fit157().low; val high: Dp = if (low) 116.dp else 158.dp; val ctx = LocalContext.current
    var typing by remember { mutableStateOf<String?>(null) }; val tick = remember { Tick185(ctx.applicationContext) }; DisposableEffect(tick) { onDispose { tick.close() } }
    val size = with(LocalDensity.current) { 26.dp.toSp() }; val shape = RoundedCornerShape(15.dp); val name = stringResource(R.string.sort_size)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp).graphicsLayer { alpha = if (enabled) 1f else .4f }, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (low) 8.dp else 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().height(if (low) 50.dp else 58.dp).clip(shape).background(Color(0xFF1B1B1E)).border(if (typing != null) 2.dp else 1.dp, if (typing != null) Champagne.Soft else Color(0xFFA88F5B), shape)
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = name) { typing = if (typing == null) "" else null }.testTag("size185_number"), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                val shown = typing?.ifEmpty { null } ?.replace(',', '.') ?: now?.let(::formatPt) ?: "–"
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Row(verticalAlignment = Alignment.CenterVertically) {
                Text(shown, color = if (typing == "") Color(0xFF8E897D) else Color.White, fontSize = size, fontWeight = FontWeight.Bold, maxLines = 1)
                if (typing != null) Box(Modifier.padding(start = 2.dp).size(2.dp, 28.dp).background(Champagne.Soft)) else Icon(Icons.Outlined.Keyboard, null, tint = Champagne.Soft, modifier = Modifier.padding(start = 10.dp).size(22.dp)) } }
            }
            if (typing == null) Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                for ((up, icon) in listOf(false to Icons.Outlined.Remove, true to Icons.Outlined.Add)) { val word = stringResource(if (up) R.string.larger else R.string.smaller)
                    Box(Modifier.size(50.dp).clip(CircleShape).background(Color(0xFF1B1B1E)).clickable(enabled = enabled, role = Role.Button, onClickLabel = word) { step(up) }.semantics { contentDescription = word }.testTag(itemTag(if (up) "larger" else "smaller")), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = Champagne.Soft, modifier = Modifier.size(26.dp)) } } }
            else { val ok = stringResource(R.string.ok)
                Box(Modifier.fillMaxWidth().height(50.dp).clip(shape).background(Champagne.Fill).clickable(role = Role.Button, onClickLabel = ok) { typing = null }.semantics { contentDescription = ok }.testTag("size185_ok"), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Check, null, tint = Champagne.Ink, modifier = Modifier.size(28.dp)) } }
        }
        if (typing == null) Drum185(now ?: 12f, enabled, Modifier.width(if (low) 150.dp else 140.dp).height(high), name, tick, live, done) { typing = "" }
        else Keys185(low, Modifier.weight(if (low) 1.9f else 1.35f)) { k -> val n = Size185.press(typing.orEmpty(), k); if (n != typing) { typing = n; Size185.typed(n)?.let(done) } }
    }
}

/** the keys stand in the menu itself: they look the same on every phone and take less room than its keyboard */
@Composable
private fun Keys185(low: Boolean, modifier: Modifier, press: (String) -> Unit) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { // figures stand the same way in Arabic
    val all = if (low) listOf("1", "2", "3", "4", "5", "<", "6", "7", "8", "9", "0", ",") else listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", ",", "0", "<")
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) { all.chunked(if (low) 6 else 3).forEach { line -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { line.forEach { k -> val word = if (k == "<") stringResource(R.string.delete) else k
        Box(Modifier.weight(1f).height(if (low) 50.dp else 46.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF2A2A2E)).clickable(role = Role.Button, onClickLabel = word) { press(k) }.semantics { contentDescription = word }.testTag("size185_key_" + when (k) { "<" -> "back"; "," -> "comma"; else -> k }), contentAlignment = Alignment.Center) {
            if (k == "<") Icon(Icons.AutoMirrored.Outlined.Backspace, null, tint = Color.White, modifier = Modifier.size(23.dp)) else Text(if (k == ",") "." else k, color = Color.White, fontSize = with(LocalDensity.current) { 22.dp.toSp() }, fontWeight = FontWeight.Medium, maxLines = 1) } } } } }
}

@Composable
private fun Drum185(now: Float, enabled: Boolean, modifier: Modifier, name: String, tick: Tick185, live: (Float) -> Unit, done: (Float) -> Unit, onNumber: () -> Unit) {
    var at by remember { mutableFloatStateOf(now) }; var turning by remember { mutableStateOf(false) }; var last by remember { mutableFloatStateOf(now) }; var changed by remember { mutableStateOf(false) }
    val view = LocalView.current; val scope = rememberCoroutineScope(); var job by remember { mutableStateOf<Job?>(null) }
    val onLive by rememberUpdatedState(live); val onDone by rememberUpdatedState(done); val touch by rememberUpdatedState(onNumber)
    LaunchedEffect(now, turning) { if (!turning) { at = now; last = now } }
    fun go(v: Float) { at = v.coerceIn(Size185.LOW, Size185.HIGH); val n = at.roundToInt().toFloat(); if (n != last) { last = n; changed = true; tick.play(view); onLive(n) } }
    fun finish() { if (changed) { changed = false; onDone(last) }; turning = false }
    // put away while it still turns: what was seen last stays
    DisposableEffect(Unit) { onDispose { if (changed) { changed = false; onDone(last) } } }
    val measurer = rememberTextMeasurer(); val fixed = LocalDensity.current
    Canvas(modifier.semantics { contentDescription = name; progressBarRangeInfo = ProgressBarRangeInfo(now, Size185.LOW..Size185.HIGH); setProgress { v -> onDone(v.coerceIn(Size185.LOW, Size185.HIGH).roundToInt().toFloat()); true } }
        .testTag("size185_wheel").pointerInput(enabled) {
            if (!enabled) return@pointerInput
            val one = size.height / 2f * Size185.LEAN
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false); job?.cancel(); down.consume(); turning = true
                val speed = VelocityTracker(); speed.addPosition(down.uptimeMillis, down.position); var way = 0f
                while (true) { val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    speed.addPosition(c.uptimeMillis, c.position); val dy = c.positionChange().y; way += abs(dy); if (dy != 0f) go(at - dy / one); c.consume(); if (!c.pressed) break }
                if (way < viewConfiguration.touchSlop && !changed) { val off = ((down.position.y - size.height / 2f) / one).roundToInt()
                    if (off == 0) { turning = false; touch() } else job = scope.launch { AnimationState(at).animateTo(at.roundToInt() + off.toFloat(), tween(220)) { go(value) }; finish() } }
                else { val v = -speed.calculateVelocity().y / one
                    job = scope.launch { if (abs(v) > 2f) AnimationState(at, v).animateDecay(exponentialDecay(frictionMultiplier = 1.7f)) { go(value); if (value != at) cancelAnimation() }
                        AnimationState(at).animateTo(at.roundToInt().toFloat(), tween(140)) { go(value) }; finish() } }
            }
        }) {
        val w = size.width; val h = size.height; val r = CornerRadius(17.dp.toPx()); val mid = h / 2; val half = h / 2 - 5.dp.toPx()
        drawRoundRect(Brush.verticalGradient(0f to Color(0xFF050506), .3f to Color(0xFF222226), .5f to Color(0xFF38383D), .7f to Color(0xFF222226), 1f to Color(0xFF050506)), cornerRadius = r)
        // white lines at both sides, five for every number, thinner where the drum turns away
        val first = ((at - 5f) * 5).toInt(); val end = ((at + 5f) * 5).toInt() + 1
        for (n in first..end) { val a = Size185.angle(n / 5f - at); if (abs(a) > 1.45f || n < Size185.LOW * 5 || n > Size185.HIGH * 5) continue
            val y = mid + sin(a) * half; val q = cos(a); val len = (if (n % 5 == 0) 24.dp else 14.dp).toPx(); val x = 7.dp.toPx(); val c = Color.White.copy(alpha = .12f + .88f * q)
            drawLine(c, Offset(x, y), Offset(x + len, y), (.4f + 1.3f * q).dp.toPx(), StrokeCap.Round); drawLine(c, Offset(w - x, y), Offset(w - x - len, y), (.4f + 1.3f * q).dp.toPx(), StrokeCap.Round) }
        val near = at.roundToInt()
        for (n in near - 4..near + 4) { if (n < Size185.LOW || n > Size185.HIGH || n == near) continue; val a = Size185.angle(n - at); if (abs(a) > 1.35f || abs(sin(a) * half) < 24.dp.toPx()) continue; val q = cos(a)
            val t = measurer.measure("$n", TextStyle(color = Color.White.copy(alpha = .2f + .55f * q), fontSize = with(fixed) { (5f + 14f * q).dp.toSp() }, fontWeight = FontWeight.SemiBold))
            drawText(t, topLeft = Offset((w - t.size.width) / 2f, mid + sin(a) * half - t.size.height / 2f)) }
        val box = Size(w - 62.dp.toPx(), 42.dp.toPx()); val from = Offset((w - box.width) / 2, mid - box.height / 2); val br = CornerRadius(10.dp.toPx())
        drawRoundRect(Color(0xFF2F2A1F), from, box, br); drawRoundRect(Color(0xFFE2C98F), from, box, br, style = Stroke(1.8.dp.toPx()))
        val t = measurer.measure(if (turning) "$near" else formatPt(now), TextStyle(color = Color.White, fontSize = with(fixed) { 24.dp.toSp() }, fontWeight = FontWeight.Bold)); drawText(t, topLeft = Offset((w - t.size.width) / 2f, mid - t.size.height / 2f))
        drawRoundRect(Color(0xFFA88F5B), cornerRadius = r, style = Stroke(1.2.dp.toPx()))
    }
}
