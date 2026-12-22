package io.github.karlagathon.signumpdf.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/** Pure (tested): the horizontal bands of a page of [height] pixels that are on the screen (one more above and below) */
internal object Bands157 {
    const val H = 900
    fun visible(top: Float, height: Int, screen: Int): IntRange {
        val last = (height - 1).coerceAtLeast(0) / H
        val a = ((-top) / H).toInt().coerceAtLeast(0); val b = ((screen - top) / H).toInt().coerceAtMost(last)
        return if (top > screen || top + height < 0) IntRange.EMPTY else a..b
    }
}

/**
 * 1.5.7: letters stay sharp when a page is shown larger than its picture can be: the part on the screen is drawn at the real
 * size of the screen, in bands, and lies over the picture. [w] x [h] = the whole page in pixels, [dx], [dy] = where the page
 * begins inside this box, [from]..[to] = the columns that are shown.
 */
@Composable
internal fun Sharp157(renderer: PageRenderer?, index: Int, w: Int, h: Int, dx: Float, dy: Float, from: Int, to: Int, filter: ColorFilter?) {
    if (renderer == null || w <= 0 || h <= 0 || to <= from) return
    val bands = remember(renderer, index, w, from, to) { mutableStateMapOf<Int, Bitmap>() }
    var top by remember { mutableFloatStateOf(Float.NaN) }
    val screen = LocalView.current.rootView.height
    LaunchedEffect(bands, screen) {
        // a pinch changes the size many times a second
        delay(160)
        snapshotFlow { if (top.isNaN()) IntRange.EMPTY else Bands157.visible(top + dy, h, screen) }.distinctUntilChanged().collectLatest { see ->
            bands.keys.filter { it < see.first - 1 || it > see.last + 1 }.forEach { bands.remove(it) }
            for (k in see) if (k !in bands) renderer.renderPart(index, w, h, from, k * Bands157.H, to - from, minOf(Bands157.H, h - k * Bands157.H))?.let { bands[k] = it }
        }
    }
    Canvas(Modifier.fillMaxSize().clipToBounds().onGloballyPositioned { top = it.positionInRoot().y }) {
        bands.forEach { (k, b) -> if (!b.isRecycled) drawImage(b.asImageBitmap(), Offset(dx + from, dy + k * Bands157.H), colorFilter = filter) }
    }
}
