package io.github.karlagathon.signumpdf.ui.home

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.v159.Go159
import kotlinx.coroutines.delay
import kotlin.math.exp

/** 1.7.9 (owner 26.12.2026, mockups "Kafa 1-6"): a coffee for the author. It is only a gift: nothing is locked and nothing is unlocked by it. */
object Cup179 {
    /** whole euros, small to large */
    val EUROS = listOf(3, 5, 10)
    const val QUIET = 30L * 86_400_000L
    const val EVERY = 10_000L
    const val BEAT = 1_100

    fun link(euro: Int): String { require(euro in EUROS); return "https://paypal.me/svire/${euro}EUR" }
    /** who has gone to PayPal is left in peace for 30 days; a clock that was put back does not silence it for ever */
    fun beats(now: Long, went: Long): Boolean = went <= 0L || now < went || now - went >= QUIET
    /** two soft beats like a heart; [t] in seconds, the answer 0..1 */
    fun beat(t: Float): Float = if (t <= 0f || t >= BEAT / 1000f) 0f else maxOf(bump(t, .25f, .13f), .7f * bump(t, .65f, .15f))
    private fun bump(t: Float, at: Float, w: Float): Float { val x = (t - at) / w; return exp(-x * x) }

    internal var open by mutableStateOf(false)
    /** a test looks at the beat itself */
    internal var beatInTest = false
}

private val GOLD = listOf(Color(0xFFF5E6BF), Color(0xFFE2C98F), Color(0xFFB08D4F))

/** the cup of the mockup on a field of 132; [steam] 0..1 */
@Composable
internal fun CupPicture179(modifier: Modifier, glow: () -> Float = { 0f }, steam: () -> Float) {
    val letter = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF17130A.toInt(); textAlign = Paint.Align.CENTER; textSize = 42f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) } }
    Canvas(modifier) {
        val g = glow(); if (g > 0f) drawCircle(Brush.radialGradient(listOf(Color(0xFFF0D79A).copy(alpha = .42f * g), Color.Transparent), center, size.minDimension * .82f), size.minDimension * .82f)
        val k = size.minDimension / 132f
        scale(k, k, Offset.Zero) {
            val gold = Brush.linearGradient(GOLD, Offset(24f, 40f), Offset(104f, 112f))
            val s = steam(); if (s > 0f) for (x in listOf(50f, 70f)) drawPath(Path().apply { moveTo(x, 32f); relativeCubicTo(-7f, -7f, 6f, -11f, 0f, -20f) }, Color(0xFFE2C98F).copy(alpha = .85f * s), style = Stroke(4f, cap = StrokeCap.Round))
            drawPath(Path().apply { moveTo(88f, 52f); lineTo(97f, 52f); cubicTo(105.3f, 52f, 112f, 58.7f, 112f, 67f); cubicTo(112f, 75.3f, 105.3f, 82f, 97f, 82f); lineTo(86f, 82f) }, gold, style = Stroke(7f))
            drawPath(Path().apply { moveTo(27f, 42f); lineTo(93f, 42f); lineTo(93f, 72f); cubicTo(93f, 86.9f, 80.9f, 99f, 66f, 99f); lineTo(54f, 99f); cubicTo(39.1f, 99f, 27f, 86.9f, 27f, 72f); close() }, gold)
            drawRoundRect(gold, Offset(22f, 104f), Size(76f, 7f), CornerRadius(3.5f))
            drawIntoCanvas { it.nativeCanvas.drawText("S", 60f, 85f, letter) }
        }
    }
}

/** top right of the home screen */
@Composable
internal fun CupKey179(low: Boolean) {
    val c = LocalSignum.current; val about = stringResource(R.string.cup179_title); val t = remember { Animatable(0f) }; val life = LocalLifecycleOwner.current; val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        val still = runCatching { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
        if (still || (underTest() && !Cup179.beatInTest)) return@LaunchedEffect
        life.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) { delay(Cup179.EVERY); if (Cup179.open || !Cup179.beats(System.currentTimeMillis(), Prefs.cupWent179)) continue
                t.snapTo(0f); t.animateTo(Cup179.BEAT / 1000f, tween(Cup179.BEAT, easing = LinearEasing)); t.snapTo(0f) }
        }
    }
    Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable(remember { MutableInteractionSource() }, androidx.compose.material3.ripple(), role = Role.Button) { Cup179.open = true }
        .semantics { contentDescription = about }.widthIn(min = 48.dp).heightIn(min = if (low) 44.dp else 54.dp).testTag("home_cup"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CupPicture179(Modifier.size(if (low) 38.dp else 40.dp).graphicsLayer { val b = Cup179.beat(t.value); scaleX = 1f + .13f * b; scaleY = scaleX }, { Cup179.beat(t.value) }) { Cup179.beat(t.value) }
        if (!low) Text(stringResource(R.string.cup179_label), color = c.text2, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 64.dp))
    }
}

/** the window itself: from below when the phone is upright, in the middle with two columns when it lies */
@Composable
internal fun CupWindow179() {
    if (!Cup179.open) return
    val close = { Cup179.open = false }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = close)) {
            val wide = maxWidth > maxHeight; val tablet = minOf(maxWidth, maxHeight) >= 600.dp
            CupPanel179(wide, Modifier.align(if (wide || tablet) Alignment.Center else Alignment.BottomCenter).padding(if (wide || tablet) 12.dp else 0.dp).widthIn(max = if (wide) 760.dp else 520.dp).fillMaxWidth(), !(wide || tablet), close)
        }
    }
}

@Composable
private fun CupPanel179(wide: Boolean, modifier: Modifier, below: Boolean, close: () -> Unit) {
    val c = LocalSignum.current; val name = stringResource(R.string.cup179_title); var chosen by rememberSaveable { mutableIntStateOf(0) }
    val shape = if (below) RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp) else RoundedCornerShape(26.dp)
    val about: @Composable ColumnScope.() -> Unit = {
        CupPicture179(Modifier.size(if (wide) 62.dp else 74.dp).align(Alignment.CenterHorizontally)) { .9f }
        Text(name, color = c.text, fontSize = 23.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        Text(stringResource(R.string.cup179_text), color = c.text2, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp))
        Column(Modifier.fillMaxWidth().border(1.dp, c.cardOutline, RoundedCornerShape(16.dp)).background(c.homeIcon.copy(alpha = .07f), RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) {
            listOf(R.string.cup179_all, R.string.cup179_ads, R.string.cup179_nothing).forEach { l -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.Check, null, tint = c.homeIcon, modifier = Modifier.size(20.dp)); Text(stringResource(l), color = c.text, fontSize = 15.sp, lineHeight = 20.sp) } }
        }
    }
    val pay: @Composable ColumnScope.() -> Unit = {
        // equal to the pixel: the width is shared in whole pixels
        BoxWithConstraints(Modifier.fillMaxWidth()) { val gap = 10.dp; val d = androidx.compose.ui.platform.LocalDensity.current
            val w = with(d) { ((constraints.maxWidth - 2 * gap.roundToPx()) / 3).toDp() }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Cup179.EUROS.forEachIndexed { i, e -> Note179(e, i, chosen == e, Modifier.size(w, 78.dp)) { chosen = e } } } }
        val on = chosen > 0; val b = RoundedCornerShape(16.dp)
        Box(Modifier.fillMaxWidth().padding(top = 18.dp).alpha(if (on) 1f else .4f).clip(b).background(Brush.verticalGradient(listOf(Color(0xFF1F7BE0), Color(0xFF0B52A8)))).heightIn(min = 54.dp)
            .clickable(enabled = on, role = Role.Button) { Prefs.cupWent179 = System.currentTimeMillis(); close(); Go159.web(Cup179.link(chosen)) }.padding(horizontal = 12.dp, vertical = 8.dp).testTag("cup_go"), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.cup179_go), color = Color.White, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
        Text(stringResource(R.string.cup179_free), color = c.text2, fontSize = 13.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
    }
    Box(modifier.clip(shape).background(c.surface).border(1.dp, c.cardOutline, shape).clickable(remember { MutableInteractionSource() }, null) {}.semantics { paneTitle = name }.testTag("cup_window")) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = if (wide) 16.dp else 22.dp)) {
            if (wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f), content = about); Column(Modifier.weight(1f), content = pay) }
            else { about(); Column(Modifier.fillMaxWidth().padding(top = 18.dp), content = pay) }
        }
    }
}

private val NOTES = listOf(listOf(Color(0xFF2FAE83), Color(0xFF14694D)), listOf(Color(0xFF3F8FE0), Color(0xFF1B4F94)), listOf(Color(0xFFE0705A), Color(0xFF96352A)))

/** an amount in the colour of a banknote, but clearly no banknote */
@Composable
private fun Note179(euro: Int, i: Int, on: Boolean, modifier: Modifier, pick: () -> Unit) {
    val s = RoundedCornerShape(16.dp)
    Box(modifier.border(if (on) 3.dp else 0.dp, if (on) Color(0xFFF0DFB4) else Color.Transparent, s).padding(if (on) 5.dp else 0.dp).clip(if (on) RoundedCornerShape(11.dp) else s).background(Brush.linearGradient(NOTES[i]))
        .clickable(role = Role.RadioButton, onClick = pick).semantics { selected = on }.testTag("cup_$euro")) {
        Canvas(Modifier.fillMaxSize()) { val at = Offset(size.width - 22.dp.toPx(), 21.dp.toPx())
            for (r in listOf(25, 33)) drawCircle(Color.White.copy(alpha = .2f), r.dp.toPx(), at, style = Stroke(1.6.dp.toPx()))
            drawCircle(Color(0xFFF0DFB4), 14.dp.toPx(), at); drawCircle(Color(0xFFB08D4F), 11.5.dp.toPx(), at, style = Stroke(1.2.dp.toPx()))
            drawIntoCanvas { it.nativeCanvas.drawText("€", at.x, at.y + 5.5.dp.toPx(), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF7A5A1E.toInt(); textAlign = Paint.Align.CENTER; textSize = 16.dp.toPx(); typeface = Typeface.DEFAULT_BOLD }) } }
        Text("$euro €", color = Color.White, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false, modifier = Modifier.align(Alignment.BottomStart).padding(start = 9.dp, bottom = 6.dp))
    }
}
