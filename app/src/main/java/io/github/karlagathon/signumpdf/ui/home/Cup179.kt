package io.github.karlagathon.signumpdf.ui.home

import androidx.compose.ui.graphics.drawscope.clipPath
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
    const val EVERY = 8_000L
    const val BEAT = 2_600

    fun link(euro: Int): String { require(euro in EUROS); return "https://paypal.me/svire/${euro}EUR" }
    internal var open by mutableStateOf(false)
    /** 1.8.0: the amount whose code for the iPhone is shown; 0 = none */
    internal var apple by mutableIntStateOf(0)
    /** when he went on to a payment page, and that he is back */
    internal var wentAt = 0L; internal var thanks by mutableStateOf(false)
    /** a test looks at the beat itself */
    internal var beatInTest = false
}


/** the cup of the mockup "Solica" on a field of 132; [t] 0..1 = steam and a golden light that runs over it, null = it stands still */
@Composable
internal fun CupPicture179(modifier: Modifier, t: () -> Float?) {
    val p = remember { fun q(d: String) = androidx.compose.ui.graphics.vector.PathParser().parsePathString(d).toPath()
        listOf(q("M98 57 H104 C114 57 119 63 119 71 C119 81 111 88 101 88 H94"), q("M20 48 H100 V68 C100 92 84 104 60 104 C36 104 20 92 20 68Z"), q("M60 52.6c-6 -2.4 -9 -4 -7 -5.8 1.8 -1.5 5 -1 7 .7 2 -1.7 5.2 -2.2 7 -.7 2 1.8 -1 3.4 -7 5.8Z"), q("M29 66 C30 82 38 92 48 96")) }
    Canvas(modifier) {
        val now = t(); val e = if (now == null) 0f else kotlin.math.sin(Math.PI.toFloat() * now).coerceAtLeast(0f); val k = size.minDimension / 132f
        if (e > 0f) drawCircle(Brush.radialGradient(listOf(Color(0xFFF0D79A).copy(alpha = .38f * e), Color.Transparent), center, size.minDimension * .62f), size.minDimension * .62f)
        scale(k, k, Offset.Zero) {
            val gold = Brush.linearGradient(listOf(Color(0xFFFBEDC8), Color(0xFFE4C684), Color(0xFFA9823F)), Offset(20f, 40f), Offset(112f, 112f))
            listOf(46f, 60f, 74f).forEachIndexed { i, x -> val w = if (now == null) .35f else (now * 1.6f - i * .14f).coerceIn(0f, 1f)
                val a = if (now == null) (if (i == 1) .55f else .35f) else kotlin.math.sin(Math.PI.toFloat() * w).coerceAtLeast(0f) * .95f
                drawPath(Path().apply { moveTo(x, 34f - w * 14f); relativeCubicTo(-7f, -6f, 7f, -10f, 0f, -17f); relativeCubicTo(-5f, -5f, 3f, -8f, 1f, -11f) }, Color(0xFFF3DFB0).copy(alpha = a), style = Stroke(3.6f, cap = StrokeCap.Round)) }
            drawPath(p[0], gold, style = Stroke(7.5f, cap = StrokeCap.Round)); drawPath(p[1], gold)
            drawOval(Color(0xFFF7E6BC), Offset(20f, 39.5f), Size(80f, 17f)); drawOval(Color(0xFF5A3516), Offset(25.5f, 42.6f), Size(69f, 12f)); drawPath(p[2], Color(0xFFF3DFB0))
            drawPath(p[3], Color.White.copy(alpha = .5f), style = Stroke(4f, cap = StrokeCap.Round))
            if (now != null) clipPath(p[1]) { val x = -40f + 190f * now
                drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = .75f * e), Color.Transparent), Offset(x, 40f), Offset(x + 26f, 48f)), Offset(x, 30f), Size(30f, 90f)) }
            drawRoundRect(gold, Offset(24f, 110f), Size(74f, 6.5f), CornerRadius(3.2f))
        }
    }
}

/** top right of the home screen: the cup with its words; now and then it steams and a light runs over it */
@Composable
internal fun CupKey179(low: Boolean) {
    val about = stringResource(R.string.cup179_title); val t = remember { Animatable(-1f) }; val life = LocalLifecycleOwner.current; val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        val still = runCatching { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
        if (still || (underTest() && !Cup179.beatInTest)) return@LaunchedEffect
        life.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(1500)
            while (true) { if (!Cup179.open) { t.snapTo(0f); t.animateTo(1f, tween(Cup179.BEAT, easing = LinearEasing)); t.snapTo(-1f) }; delay(Cup179.EVERY) }
        }
    }
    val now = { t.value.takeIf { it >= 0f } }
    Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable(remember { MutableInteractionSource() }, androidx.compose.material3.ripple(), role = Role.Button) { Cup179.open = true }
        .semantics { contentDescription = about }.widthIn(min = 48.dp).heightIn(min = if (low) 44.dp else 58.dp).padding(horizontal = 6.dp).testTag("home_cup"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CupPicture179(Modifier.size(if (low) 40.dp else 42.dp).graphicsLayer { val x = now() ?: 0f; rotationZ = 3.2f * kotlin.math.sin(2 * Math.PI.toFloat() * x); scaleX = 1f + .05f * kotlin.math.sin(Math.PI.toFloat() * x); scaleY = scaleX }, now)
        if (!low) io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(about, if (LocalSignum.current.dark) Color(0xFFF3DDA6) else LocalSignum.current.homeIcon, Modifier.widthIn(max = 116.dp), maxSp = 11.5f, minSp = 8f, lines = 1)
    }
}

/** the window itself: from below when the phone is upright, in the middle with two columns when it lies */
@Composable
internal fun CupWindow179() {
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) { owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { val at = Cup179.wentAt
        if (at > 0L && android.os.SystemClock.elapsedRealtime() - at > 6_000L) { Cup179.wentAt = 0L; Cup179.apple = 0; Cup179.thanks = true; Cup179.open = true } } }
    if (!Cup179.open) return
    val close = { if (Cup179.apple > 0) Cup179.apple = 0 else { Cup179.open = false; Cup179.thanks = false } }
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
        CupPicture179(Modifier.size(if (wide) 62.dp else 78.dp).align(Alignment.CenterHorizontally)) { null }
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
        Ways180(chosen) { Cup179.open = false }
        Text(stringResource(R.string.cup179_free), color = c.text2, fontSize = 13.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
    }
    Box(modifier.clip(shape).background(c.surface).border(1.dp, c.cardOutline, shape).clickable(remember { MutableInteractionSource() }, null) {}.semantics { paneTitle = name }.testTag("cup_window")) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = if (wide) 16.dp else 22.dp)) {
            if (Cup179.thanks) Thanks180(close) else if (Cup179.apple > 0) Apple180(Cup179.apple)
            else if (wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f), content = about); Column(Modifier.weight(1f), content = pay) }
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
