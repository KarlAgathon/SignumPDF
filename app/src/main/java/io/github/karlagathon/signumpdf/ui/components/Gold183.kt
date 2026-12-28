package io.github.karlagathon.signumpdf.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Kind183
import io.github.karlagathon.signumpdf.data.Progress183
import io.github.karlagathon.signumpdf.ui.home.underTest
import kotlin.math.roundToInt

/*
 * 1.8.3 (approved 28.12.2026, animations C and D): opening a document — a golden line uncovers its first page; saving one that takes a while — a golden
 * line goes round it and closes only when the file is written and checked. Both show what is really done.
 */

private val Light = Color(0xFFFFF3D6)
private val Soft = Color(0xFFE2C98F)
private val Grey = Color(0xFFA0A0A0)
private val Ground = Color(0xFF0B0B0D)

/** Pure (tested): the sheet inside a room of [w] to [h], with the proportions of the page; very long and very wide pages stay readable */
internal object Sheet183 {
    fun size(ratio: Float, w: Float, h: Float): Pair<Float, Float> {
        val r = ratio.takeIf { it.isFinite() && it > 0f }?.coerceIn(.4f, 2.6f) ?: .7071f
        return if (w / h > r) h * r to h else w to w / r
    }
}

/** the light breathes by its own clock, so a long step does not look like a stopped phone; a test must not wait for it */
@Composable
private fun breath(on: Boolean): Float {
    var t by remember { mutableFloatStateOf(.6f) }
    if (on && !underTest()) LaunchedEffect(Unit) { val from = android.os.SystemClock.uptimeMillis(); while (true) { kotlinx.coroutines.delay(50)
        t = (.6f + .4f * kotlin.math.sin((android.os.SystemClock.uptimeMillis() - from) / 300f)) } }
    return t
}

private fun DrawScope.sheet(img: ImageBitmap?, at: Rect, strength: Float) {
    val r = CornerRadius(6.dp.toPx())
    if (img != null) clipPath(Path().apply { addRoundRect(RoundRect(at, r)) }) {
        drawImage(img, dstOffset = IntOffset(at.left.roundToInt(), at.top.roundToInt()), dstSize = IntSize(at.width.roundToInt().coerceAtLeast(1), at.height.roundToInt().coerceAtLeast(1)), alpha = strength, filterQuality = FilterQuality.Medium) }
    else {
        // no picture (yet, or a protected file): an empty sheet with lines
        drawRoundRect(Color(0xFFF4EEDF), at.topLeft, at.size, r, alpha = strength)
        val u = at.width / 14f
        for (i in 0..11) { val y = at.top + at.height * .1f + i * at.height * .07f
            drawRoundRect(Color(0xFFAEA692), Offset(at.left + u * 1.6f, y), Size(u * (if (i == 0) 6f else if (i % 4 == 3) 6.5f else 10.8f), at.height * .02f), CornerRadius(u * .2f), alpha = strength) }
    }
}

/** C: the line of light goes down over the page; above it the page is there */
@Composable
internal fun Reveal183(first: Bitmap?, part: Float, modifier: Modifier) {
    val img = remember(first) { first?.asImageBitmap() }; val p by animateFloatAsState(part.coerceIn(0f, 1f), tween(260, easing = LinearEasing), label = "reveal183"); val glow = breath(part < 1f)
    Canvas(modifier) {
        val over = 14.dp.toPx(); val (w, h) = Sheet183.size(if (img != null) img.width.toFloat() / img.height else 0f, size.width - 2 * over, size.height - 2.dp.toPx())
        val at = Rect(Offset((size.width - w) / 2, (size.height - h) / 2), Size(w, h)); val y = at.top + h * p
        sheet(img, at, .14f)
        drawRoundRect(Soft.copy(alpha = .4f), at.topLeft, at.size, CornerRadius(6.dp.toPx()), style = Stroke(1.dp.toPx()))
        if (p > 0f) clipRect(0f, 0f, size.width, y) { sheet(img, at, 1f) }
        if (p < 1f) {
            val tail = minOf(40.dp.toPx(), y - at.top)
            if (tail > 1f) drawRect(Brush.verticalGradient(listOf(Light.copy(alpha = 0f), Light.copy(alpha = .5f * glow)), y - tail, y), Offset(at.left, y - tail), Size(w, tail))
            val a = Offset(at.left - over + 2.dp.toPx(), y); val b = Offset(at.right + over - 2.dp.toPx(), y)
            for ((wide, strong) in listOf(11f to .10f, 6f to .22f, 2.2f to 1f)) drawLine(Light, a, b, wide.dp.toPx(), StrokeCap.Round, alpha = strong * if (wide > 3f) glow else 1f)
        }
    }
}

/** D: the line goes round the page and closes */
@Composable
internal fun Rim183(first: Bitmap?, part: Float, done: Boolean, modifier: Modifier) {
    val img = remember(first) { first?.asImageBitmap() }; val p by animateFloatAsState(part.coerceIn(0f, 1f), tween(260, easing = LinearEasing), label = "rim183"); val glow = breath(!done)
    // it shines once when it has closed
    val shine by animateFloatAsState(if (done) 1f else 0f, tween(420, delayMillis = if (done) 200 else 0), label = "shine183")
    val way = remember { Path() }; val lit = remember { Path() }; val measure = remember { PathMeasure() }
    Canvas(modifier) {
        val gap = 9.dp.toPx(); val pad = gap + 9.dp.toPx(); val (w, h) = Sheet183.size(if (img != null) img.width.toFloat() / img.height else 0f, size.width - 2 * pad, size.height - 2 * pad)
        val at = Rect(Offset((size.width - w) / 2, (size.height - h) / 2), Size(w, h)); val o = at.inflate(gap); val r = minOf(14.dp.toPx(), o.width / 3, o.height / 3)
        sheet(img, at, .4f + .6f * p)
        way.reset(); way.apply { moveTo(o.center.x, o.top); lineTo(o.right - r, o.top); arcTo(Rect(o.right - 2 * r, o.top, o.right, o.top + 2 * r), -90f, 90f, false); lineTo(o.right, o.bottom - r)
            arcTo(Rect(o.right - 2 * r, o.bottom - 2 * r, o.right, o.bottom), 0f, 90f, false); lineTo(o.left + r, o.bottom); arcTo(Rect(o.left, o.bottom - 2 * r, o.left + 2 * r, o.bottom), 90f, 90f, false); lineTo(o.left, o.top + r)
            arcTo(Rect(o.left, o.top, o.left + 2 * r, o.top + 2 * r), 180f, 90f, false); close() }
        val line = 3.6.dp.toPx(); drawPath(way, Color(0xFF2B2923), style = Stroke(line))
        measure.setPath(way, false); val all = measure.length
        if (p > 0f && all > 0f) {
            lit.reset(); measure.getSegment(0f, all * p, lit, true); if (p >= 1f) lit.close()
            val gold = Brush.linearGradient(listOf(Color(0xFFFBE9C0), Color(0xFFC4A25E)), o.topLeft, o.bottomRight)
            drawPath(lit, Soft, alpha = .16f + .3f * kotlin.math.sin(shine * Math.PI).toFloat(), style = Stroke(line * 3.4f, cap = StrokeCap.Round))
            drawPath(lit, gold, style = Stroke(line, cap = StrokeCap.Round))
            if (p < 1f) { val end = measure.getPosition(all * p); if (end.x.isFinite() && end.y.isFinite()) { drawCircle(Light, 9.dp.toPx(), end, alpha = .28f * glow); drawCircle(Light, 3.6.dp.toPx(), end) } }
        }
    }
}

/** letters may be made larger on the phone, but the page and Cancel have to stay on the screen */
@Composable
private fun Calm183(content: @Composable () -> Unit) { val d = LocalDensity.current; androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(1.3f)), content = content) }

@Composable
private fun Cancel183(tag: String, run: () -> Unit) = Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = run).padding(8.dp).testTag(tag), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF22201C)).border(1.dp, Color(0xFF786848), CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, null, tint = Soft, modifier = Modifier.size(24.dp)) }
    Text(stringResource(R.string.cancel), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 5.dp))
}

/** the whole screen while a document opens and while Smart Read prepares its text: one picture for both, so one goes on where the other ends */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun Opening183(name: String, part: Float, lines: List<String>, first: Bitmap?, tag: String, sheetTag: String, cancelTag: String, onCancel: (() -> Unit)?) = Calm183 {
    val conf = LocalConfiguration.current; val flat = conf.screenHeightDp < 480 && conf.screenWidthDp > conf.screenHeightDp; val percent = (part.coerceIn(0f, 1f) * 100).toInt()
    val high: Dp = (conf.screenHeightDp * if (flat) .62f else .38f).coerceIn(120f, 300f).dp
    @Composable fun page() = Reveal183(first, part, Modifier.size(high * .86f + 28.dp, high).semantics { contentDescription = "$percent %" }.testTag(sheetTag))
    @Composable fun words(m: Modifier, start: Boolean) = Column(m, horizontalAlignment = if (start) Alignment.Start else Alignment.CenterHorizontally) {
        val ta = if (start) TextAlign.Start else TextAlign.Center
        Row(verticalAlignment = Alignment.Bottom) { Text("$percent", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold, maxLines = 1); Text("%", color = Soft, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)) }
        Text(name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = ta, modifier = Modifier.padding(top = 6.dp))
        (lines + List(3) { " " }).take(3).forEachIndexed { i, t -> Text(t, color = if (i == 0) Soft else Grey, fontSize = 15.sp, textAlign = ta, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = if (i == 0) 8.dp else 3.dp)) }
    }
    Box(Modifier.fillMaxSize().background(Ground)// the bars of the phone count also where they are hidden, and there are always three lines: the page never jumps from one screen to the next
        .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)).padding(horizontal = 20.dp, vertical = 12.dp).testTag(tag)) {
        if (flat) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally)) {
            page(); words(Modifier.weight(1f, fill = false).widthIn(max = 340.dp), true); if (onCancel != null) Cancel183(cancelTag, onCancel) }
        else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) { page(); words(Modifier.fillMaxWidth(), false) }
            // its place stays when it is gone, so nothing jumps at the end
            Box(Modifier.padding(bottom = 10.dp).size(140.dp, 92.dp), contentAlignment = Alignment.Center) { if (onCancel != null) Cancel183(cancelTag, onCancel) }
        }
    }
}

/** opening fills the screen, saving is a card over the document; short waits show nothing */
@Composable
internal fun Wait183(p: Progress183, text: String, subject: String?, pages: Int?, first: Bitmap?, onCancel: (() -> Unit)?) {
    var shown by remember(p) { mutableStateOf(false) }
    LaunchedEffect(p) { kotlinx.coroutines.delay(if (p.kind == Kind183.OPEN) 400 else 600); p.shown = true; shown = true }
    if (!shown) return
    val stop = onCancel.takeIf { !p.done }
    Dialog(onDismissRequest = { stop?.invoke() }, properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false, decorFitsSystemWindows = p.kind != Kind183.OPEN)) {
        if (p.kind == Kind183.OPEN) {
            val view = androidx.compose.ui.platform.LocalView.current
            androidx.compose.runtime.SideEffect { (view.parent as? DialogWindowProvider)?.window?.let { w -> w.setDimAmount(0f); androidx.core.view.WindowCompat.getInsetsController(w, view).run { isAppearanceLightStatusBars = false; isAppearanceLightNavigationBars = false } } }
            Opening183(subject.orEmpty().removeSuffix(".pdf"), p.part, listOf(if (pages != null) stringResource(R.string.d152_pages, pages) else " ", text), first, "open183", "open183_sheet", "busy_cancel151", stop)
        } else Saving183(p, text, stop)
    }
}

@Composable
private fun Saving183(p: Progress183, text: String, stop: (() -> Unit)?) = Calm183 {
    val conf = LocalConfiguration.current; val flat = conf.screenHeightDp < 480 && conf.screenWidthDp > conf.screenHeightDp; val percent = (p.part * 100).toInt().coerceAtMost(if (p.done) 100 else 99)
    val high: Dp = (conf.screenHeightDp * if (flat) .5f else .27f).coerceIn(120f, 220f).dp
    @Composable fun page() = Rim183(p.first, p.part, p.done, Modifier.size(high * .9f, high).semantics { contentDescription = "$percent %" }.testTag("save183_sheet"))
    @Composable fun words() = Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(150.dp, 46.dp), contentAlignment = Alignment.Center) {
            if (p.done) Icon(Icons.Outlined.Check, null, tint = Soft, modifier = Modifier.size(40.dp).testTag("save183_done")) else Text("$percent %", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
        Text(if (p.done) stringResource(R.string.saved) else text, color = if (p.done) Soft else Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Box(Modifier.padding(top = 8.dp).size(140.dp, 88.dp), contentAlignment = Alignment.Center) { if (stop != null) Cancel183("busy_cancel151", stop) }
    }
    val face = Modifier.padding(20.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xFF141414)).border(1.dp, Color(0xFF4A4020), RoundedCornerShape(26.dp)).testTag("save183").padding(horizontal = 24.dp, vertical = 18.dp)
    if (flat) Row(face, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) { page(); words() }
    else Column(face.widthIn(min = 200.dp, max = 340.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) { page(); words() }
}
