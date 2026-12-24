package io.github.karlagathon.signumpdf.ui.scan

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlin.math.roundToInt

/** Where a signature may stand on a scanned page: always whole, never beside the paper. Everything in shares of the page. Pure (tested). */
internal object SignMath162 {
    const val LEAST = .06f

    /** [tall] = height of the signature for the width 1, already in shares of the page height */
    fun keep(s: SignSpec149, tall: Float): SignSpec149 {
        val most = minOf(1f, if (tall > 0f) 1f / tall else 1f); val w = s.w.coerceIn(minOf(LEAST, most), most); val h = w * tall
        return s.copy(x = s.x.coerceIn(0f, (1f - w).coerceAtLeast(0f)), y = s.y.coerceIn(0f, (1f - h).coerceAtLeast(0f)), w = w)
    }
    fun move(s: SignSpec149, dx: Float, dy: Float, tall: Float) = keep(s.copy(x = s.x + dx, y = s.y + dy), tall)
    /** its middle comes to this place */
    fun put(s: SignSpec149, x: Float, y: Float, tall: Float) = keep(s.copy(x = x - s.w / 2, y = y - s.w * tall / 2), tall)
    /** larger or smaller around its middle */
    fun grow(s: SignSpec149, by: Float, tall: Float): SignSpec149 { val w = keep(s.copy(w = s.w * by), tall).w; return keep(s.copy(x = s.x + (s.w - w) / 2, y = s.y + (s.w - w) * tall / 2, w = w), tall) }
    /** the corner is drawn: the upper left corner stays */
    fun corner(s: SignSpec149, dx: Float, tall: Float): SignSpec149 { val most = minOf(1f - s.x, if (tall > 0f) (1f - s.y) / tall else 1f); return s.copy(w = (s.w + dx).coerceIn(minOf(LEAST, most), most)) }
}

/**
 * 1.6.2 (owner's video 24.12.2026: the frame stood below the signature, and the signature only followed when it was let go): the signature
 * itself lies on the page and moves with the finger, in the same picture that is measured. One finger anywhere moves it, a touch puts it
 * there, two fingers or the gold corner change its size. [live] = false: only shown, until the finished page is drawn.
 */
@Composable
internal fun SignOnPage162(spec: SignSpec149, page: Bitmap, sig: Bitmap?, live: Boolean, onChange: (SignSpec149) -> Unit) {
    if (sig == null || page.isRecycled) return
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp)) {
        val boxW = with(density) { maxWidth.toPx() }; val boxH = with(density) { maxHeight.toPx() }
        val k = minOf(boxW / page.width, boxH / page.height); val imgW = page.width * k; val imgH = page.height * k
        val ox = (boxW - imgW) / 2f; val oy = (boxH - imgH) / 2f
        val tall = (sig.height.toFloat() / sig.width.coerceAtLeast(1)) * imgW / imgH.coerceAtLeast(1f)
        var cur by remember(spec, tall) { mutableStateOf(SignMath162.keep(spec, tall)) }
        val latest by rememberUpdatedState(onChange)
        val x = ox + cur.x * imgW; val y = oy + cur.y * imgH; val w = cur.w * imgW; val h = cur.w * tall * imgH
        if (live) {
            Image(page.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            val reach = with(density) { 30.dp.toPx() }
            Box(Modifier.fillMaxSize().pointerInput(spec.id, imgW, imgH, tall) {
                awaitEachGesture {
                    val first = awaitFirstDown(); first.consume(); val before = cur
                    val end = Offset(ox + (cur.x + cur.w) * imgW, oy + (cur.y + cur.w * tall) * imgH)
                    val corner = (first.position - end).getDistance() < reach
                    var moved = false; var gap = 0f; var two = false
                    while (true) {
                        val e = awaitPointerEvent(); val on = e.changes.filter { it.pressed }
                        if (on.size > 1) { val g = (on[0].position - on[1].position).getDistance(); if (gap > 0f && g > 0f) cur = SignMath162.grow(cur, g / gap, tall); gap = g; two = true; moved = true }
                        else if (on.size == 1) { gap = 0f; val c = on[0]; val by = c.position - c.previousPosition
                            if (!moved && (c.position - first.position).getDistance() > viewConfiguration.touchSlop) moved = true
                            // after two fingers the last one lifting does not push the signature away
                            if (moved && !two) cur = if (corner) SignMath162.corner(cur, by.x / imgW, tall) else SignMath162.move(cur, by.x / imgW, by.y / imgH, tall) }
                        e.changes.forEach { it.consume() }
                        if (on.isEmpty()) break
                    }
                    if (!moved && !corner) { val px = (first.position.x - ox) / imgW; val py = (first.position.y - oy) / imgH; if (px in 0f..1f && py in 0f..1f) cur = SignMath162.put(cur, px, py, tall) }
                    if (cur != before) latest(cur)
                }
            }.testTag("scan162_sign_pad"))
        }
        Box(Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.size(with(density) { w.toDp() }, with(density) { h.toDp() }).testTag("scan149_sign_box")) {
            Image(sig.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        }
        if (live) {
            val air = with(density) { 5.dp.toPx() }
            Box(Modifier.offset { IntOffset((x - air).roundToInt(), (y - air).roundToInt()) }.size(with(density) { (w + 2 * air).toDp() }, with(density) { (h + 2 * air).toDp() }).border(1.5.dp, Champagne.Line, RoundedCornerShape(6.dp)))
            Box(Modifier.offset { IntOffset((x + w - 13.dp.toPx()).roundToInt(), (y + h - 13.dp.toPx()).roundToInt()) }.size(26.dp).clip(CircleShape).background(Champagne.Fill).border(2.dp, Color.White, CircleShape).testTag("scan149_sign_resize"), contentAlignment = Alignment.Center) {}
        }
    }
}
