package io.github.karlagathon.signumpdf.ui.read

import io.github.karlagathon.signumpdf.ui.theme.choice152
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.outlined.Pageview
import androidx.compose.material.icons.outlined.ChromeReaderMode
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R

private val G = Color(0xFFE2C98F)
private val T = Color(0xFF1E1E1E)
private val Gr = Color(0xFF9A9A9A)

/**
 * 1.5.0 (owner 21.12.2026, mockup "Izgled čitanja"): reading layout as a bottom sheet with drawn preview cards —
 * Way of reading, Size, Background, Brightness. Gold / black / white only; it scrolls, hides with "Hide" or a swipe down.
 */
@Composable
internal fun ReaderLookSheet150(
    layout: ReaderLayout, scale: ReaderScale, tone: ReaderTone, light: Float,
    onLayout: (ReaderLayout) -> Unit, onScale: (ReaderScale) -> Unit, onTone: (ReaderTone) -> Unit, onLight: (Float) -> Unit,
    onHide: () -> Unit, modifier: Modifier = Modifier, still: Boolean = false,
) {
    var drag by remember { mutableFloatStateOf(0f) }
    val low158 = io.github.karlagathon.signumpdf.ui.components.fit157().low
    Column(modifier.fillMaxWidth().heightIn(max = 560.dp)
        .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(Color(0xFF121212))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        // lying down the sheet reaches the top: its title and Hide stay below the clock
        .then(if (low158) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier).windowInsetsPadding(WindowInsets.navigationBars).testTag("reader_look150")) {
        Column(Modifier.fillMaxWidth().pointerInput(Unit) {
            detectVerticalDragGestures(onDragEnd = { if (drag > 60f) onHide(); drag = 0f }, onDragCancel = { drag = 0f }) { _, d -> drag += d }
        }.padding(horizontal = 18.dp, vertical = 8.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(56.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF5A5A5A)))
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.d150_look_title), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Row(Modifier.clip(RoundedCornerShape(14.dp)).border(1.5.dp, G, RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onHide)
                    .heightIn(min = 44.dp).padding(horizontal = 12.dp).testTag("reader_hide150"), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.KeyboardArrowDown, null, tint = G)
                    Text(stringResource(R.string.d150_hide), color = G, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 14.dp)) {
            Section(R.string.d150_look_way)
            Cards(listOf(ReaderLayout.VERTICAL to R.string.reader_vertical, ReaderLayout.SWIPE to R.string.reader_swipe,
                ReaderLayout.DOUBLE to R.string.reader_double, ReaderLayout.FLIP to R.string.reader_flip), layout, { "reader_layout_" + it.name.lowercase() }, onLayout) { l, c -> drawLayout(l, c) }
            if (still && layout == ReaderLayout.FLIP) Text(stringResource(R.string.reader_flip_reduced_motion), color = Gr, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            Section(R.string.d150_look_size)
            Cards(listOf(ReaderScale.AUTO to R.string.d150_smart, ReaderScale.WIDTH to R.string.reader_fit_width,
                ReaderScale.PAGE to R.string.reader_full_page, ReaderScale.MARGINLESS to R.string.d151_marginless), scale, { "reader_scale_" + it.name.lowercase() }, onScale) { s, c -> drawScale(s, c) }
            Section(R.string.d150_look_paper)
            Cards(listOf(ReaderTone.ORIGINAL to R.string.reader_original, ReaderTone.SEPIA to R.string.reader_sepia,
                ReaderTone.NIGHT to R.string.reader_night), tone, { "reader_tone_" + it.name.lowercase() }, onTone) { t, _ -> drawTone(t) }
            Section(R.string.reader_brightness)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.WbSunny, null, tint = Gr, modifier = Modifier.size(20.dp))
                Slider(light, onLight, valueRange = 0.05f..1f, modifier = Modifier.weight(1f).padding(horizontal = 8.dp).testTag("reader_brightness"),
                    colors = SliderDefaults.colors(thumbColor = G, activeTrackColor = G, inactiveTrackColor = Color(0xFF3A3A3A)))
                Icon(Icons.Outlined.WbSunny, null, tint = G, modifier = Modifier.size(28.dp))
            }
        }
    }
}

@Composable
private fun Section(label: Int) {
    Text(stringResource(label).uppercase(), color = G, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp,
        modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
}

@Composable
private fun <V> Cards(items: List<Pair<V, Int>>, chosen: V, tag: (V) -> String, onPick: (V) -> Unit, draw: DrawScope.(V, Color) -> Unit) {
    // lying down the four cards share the whole width
    val low158 = io.github.karlagathon.signumpdf.ui.components.fit157().low
    Row(if (low158) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { (v, label) ->
            val on = v == chosen
            Column((if (low158) Modifier.weight(1f) else Modifier.width(92.dp)).clip(RoundedCornerShape(16.dp)).background(T)
                .border(2.dp, if (on) G else T, RoundedCornerShape(16.dp)).clickable(role = Role.RadioButton) { onPick(v) }
                .semantics { selected = on }.padding(8.dp).testTag(tag(v)), horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.fillMaxWidth().height(64.dp)) { draw(v, if (on) G else Color.White) }
                Text(stringResource(label), color = if (on) G else Color.White, fontSize = 14.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (low158) repeat(4 - items.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
    }
}

private fun DrawScope.page(l: Float, t: Float, w: Float, h: Float, c: Color, lines: Boolean = true) {
    drawRoundRect(c, Offset(l, t), Size(w, h), CornerRadius(4f), style = Stroke(2.dp.toPx()))
    if (lines) for (k in 1..3) drawLine(c.copy(alpha = .6f), Offset(l + w * .2f, t + h * k / 4.5f), Offset(l + w * .8f, t + h * k / 4.5f), 1.5.dp.toPx())
}

private fun DrawScope.drawLayout(l: ReaderLayout, c: Color) {
    val w = size.width; val h = size.height
    when (l) {
        ReaderLayout.VERTICAL -> {
            page(w * .3f, -h * .35f, w * .4f, h * .6f, c.copy(alpha = .5f)); page(w * .3f, h * .32f, w * .4f, h * .6f, c)
            drawLine(c, Offset(w * .85f, h * .25f), Offset(w * .85f, h * .75f), 2.dp.toPx(), StrokeCap.Round)
            drawLine(c, Offset(w * .85f, h * .75f), Offset(w * .8f, h * .65f), 2.dp.toPx(), StrokeCap.Round)
            drawLine(c, Offset(w * .85f, h * .75f), Offset(w * .9f, h * .65f), 2.dp.toPx(), StrokeCap.Round)
        }
        ReaderLayout.SWIPE -> {
            page(w * .3f, h * .05f, w * .4f, h * .9f, c)
            for (s in listOf(-1f, 1f)) {
                val x = w * .5f + s * w * .38f
                drawLine(c, Offset(x, h * .5f), Offset(x - s * w * .07f, h * .38f), 2.dp.toPx(), StrokeCap.Round)
                drawLine(c, Offset(x, h * .5f), Offset(x - s * w * .07f, h * .62f), 2.dp.toPx(), StrokeCap.Round)
            }
        }
        ReaderLayout.DOUBLE -> { page(w * .12f, h * .1f, w * .37f, h * .8f, c); page(w * .51f, h * .1f, w * .37f, h * .8f, c) }
        ReaderLayout.FLIP -> {
            page(w * .25f, h * .08f, w * .5f, h * .84f, c, lines = false)
            drawPath(Path().apply {
                moveTo(w * .75f, h * .58f); quadraticTo(w * .55f, h * .62f, w * .52f, h * .92f)
                lineTo(w * .75f, h * .92f); close()
            }, c.copy(alpha = .35f))
            drawLine(c, Offset(w * .75f, h * .58f), Offset(w * .52f, h * .92f), 2.dp.toPx())
        }
    }
}

private fun DrawScope.drawScale(s: ReaderScale, c: Color) {
    val w = size.width; val h = size.height
    drawRoundRect(c.copy(alpha = .45f), Offset(w * .2f, h * .02f), Size(w * .6f, h * .96f), CornerRadius(8f), style = Stroke(1.5.dp.toPx()))
    when (s) {
        ReaderScale.AUTO -> {
            page(w * .22f, h * .12f, w * .56f, h * .76f, c)
            listOf(Offset(w * .25f, h * .15f), Offset(w * .75f, h * .15f), Offset(w * .25f, h * .85f), Offset(w * .75f, h * .85f)).forEach {
                drawCircle(G, 3.dp.toPx(), it)
            }
        }
        ReaderScale.WIDTH -> page(w * .2f, h * .02f, w * .6f, h * .96f, c)
        ReaderScale.PAGE -> page(w * .32f, h * .14f, w * .36f, h * .72f, c)
        ReaderScale.MARGINLESS -> {
            drawRoundRect(c.copy(alpha = .3f), Offset(w * .2f, h * .02f), Size(w * .6f, h * .96f), CornerRadius(8f), style = Stroke(1.dp.toPx()))
            for (k in 0..4) drawLine(c, Offset(w * .22f, h * (.15f + .17f * k)), Offset(w * .78f, h * (.15f + .17f * k)), 2.5.dp.toPx())
        }
    }
}

private fun DrawScope.drawTone(t: ReaderTone) {
    val w = size.width; val h = size.height
    val (bg, fg) = when (t) {
        ReaderTone.ORIGINAL -> Color.White to Color(0xFF151515)
        ReaderTone.SEPIA -> Color(0xFFF4ECD8) to Color(0xFF3B2F22)
        ReaderTone.NIGHT -> Color.Black to Color(0xFFE2B36A)
    }
    drawRoundRect(bg, Offset(w * .2f, h * .05f), Size(w * .6f, h * .9f), CornerRadius(8f))
    drawRoundRect(Color(0xFF5A5A5A), Offset(w * .2f, h * .05f), Size(w * .6f, h * .9f), CornerRadius(8f), style = Stroke(1.dp.toPx()))
    for (k in 1..4) drawLine(fg, Offset(w * .3f, h * (.05f + .18f * k)), Offset(w * (if (k == 4) .55f else .7f), h * (.05f + .18f * k)), 2.dp.toPx())
}


/** 1.5.1: the chapter a page belongs to — the last table-of-contents entry that starts on or before it. */
internal fun chapterAt151(outline: List<io.github.karlagathon.signumpdf.pdf.OutlineEntry>, page: Int): String? =
    outline.filter { it.page in 0..page && it.title.isNotBlank() }.maxByOrNull { it.page * 16 + it.level }?.title?.trim()
