package io.github.karlagathon.signumpdf.ui.read

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A sheet of a book that is being turned: [fold] 0..1 = to the left (next page), -1..0 = to the right (page before).
 * The same sheet is used in Reading and in Smart Read.
 */
internal fun DrawScope.foldedSheet156(bitmap: Bitmap, fold: Float, paint: Paint) {
    val columns = 24
    val amount = abs(fold).coerceIn(0f, 1f)
    val fromLeft = fold > 0
    val foldWidth = (.28f + .72f * amount)
    val sheetWidth = (1f - amount).coerceAtLeast(.001f)
    val vertices = FloatArray((columns + 1) * 4)
    val shade = IntArray((columns + 1) * 2)
    var edge = 0f
    for (row in 0..1) for (col in 0..columns) {
        val fraction = col.toFloat() / columns
        val u = if (fromLeft) fraction else 1 - fraction
        val bend = ((u - (1 - foldWidth)) / foldWidth).coerceIn(0f, 1f)
        val curve = sin(bend * 1.57f)
        val x = u * sheetWidth - .18f * 4 * amount * (1 - amount) * curve * curve
        val lift = .055f * 4 * amount * (1 - amount) * curve
        val at = row * (columns + 1) + col
        // the sheet stays at its spine: left when it goes on, right when it goes back
        vertices[at * 2] = size.width * if (fromLeft) x else 1 - x
        vertices[at * 2 + 1] = size.height * if (row == 0) lift else 1 - lift
        edge = maxOf(edge, x)
        val light = (255 - 105 * curve * sin(amount * 3.14f)).roundToInt().coerceIn(0, 255)
        shade[at] = 0xff000000.toInt() or (light * 0x010101)
    }
    // its soft shadow on the page below
    val wide = 22.dp.toPx() * sin(amount * 3.14f)
    if (wide > 1f) {
        val e = size.width * if (fromLeft) edge else 1 - edge
        val dark = Color.Black.copy(alpha = .28f)
        if (!fromLeft) drawRect(Brush.horizontalGradient(listOf(Color.Transparent, dark), e - wide, e), Offset(e - wide, 0f), Size(wide, size.height))
        else drawRect(Brush.horizontalGradient(listOf(dark, Color.Transparent), e, e + wide), Offset(e, 0f), Size(wide, size.height))
    }
    drawIntoCanvas { it.nativeCanvas.drawBitmapMesh(bitmap, columns, 1, vertices, 0, shade, 0, paint) }
}

/**
 * 1.5.6 (owner 22.12.2026: "u normal readu i u smart readu … efekat listanja knjige"): in Smart Read a swipe to the side
 * turns one screen of text like a sheet of a book. The text still scrolls up and down as before.
 */
@Stable
internal class Turn156 {
    /** the sheet that is being turned, or null */
    var sheet by mutableStateOf<Bitmap?>(null); private set
    var fold by mutableFloatStateOf(0f); private set
    /** a line that does not fit whole on the turned page is hidden from here on; the next page begins with it */
    var cover by mutableFloatStateOf(Float.NaN)
    /** what is left of the page before above the first line is hidden too (0 = nothing) */
    var roof by mutableFloatStateOf(0f)
    var busy = false; private set
    private var roofBefore = 0f
    private var moved = 0f
    private var before = Float.NaN
    private var dir = -1
    private var finger = 0f

    /** where one line (or picture) begins and ends on the screen */
    class Row(val top: Float, val bottom: Float)

    companion object {
        /** the top of the first row that is not whole above [bottom]; without one, [bottom] itself */
        fun next(rows: List<Row>, top: Float, bottom: Float): Float =
            rows.filter { it.bottom > bottom && it.top > top + (bottom - top) * .3f }.minOfOrNull { it.top }?.coerceAtMost(bottom) ?: bottom
        /** the top of the first row that is whole below [top] */
        fun first(rows: List<Row>, top: Float, limit: Float): Float = rows.filter { it.top >= top - 1f && it.top < limit }.minOfOrNull { it.top } ?: top
    }

    /** scrolling by hand: everything is seen again */
    fun open() { cover = Float.NaN; roof = 0f }

    fun drag(dx: Float, width: Float) { finger = (dx / width.coerceAtLeast(1f)).coerceIn(-1f, 1f); if (sheet != null) fold = if (dir < 0) finger.coerceAtMost(0f) else finger.coerceAtLeast(0f) }

    /** [to] -1 = next page, 1 = the page before; false when there is none */
    suspend fun begin(to: Int, list: LazyListState, layer: GraphicsLayer, plain: Boolean, top: Float, bottom: Float, rows: () -> List<Row>, onMoved: (Float) -> Unit): Boolean {
        if (busy) return false
        if (if (to < 0) !list.canScrollForward else !list.canScrollBackward) return false
        busy = true; dir = to; finger = 0f; before = cover; roofBefore = roof
        try {
            // the whole line that is hidden or cut is where the next page begins
            val goal = if (to < 0) (cover.takeIf { !it.isNaN() } ?: next(rows(), top, bottom)) - top else -(bottom - top)
            val picture = if (plain) null else runCatching { layer.toImageBitmap().asAndroidBitmap().let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, false) } }.getOrNull()
            fold = 0f; sheet = picture; cover = Float.NaN; roof = 0f
            moved = list.scrollBy(goal)
            withFrameNanos { }; withFrameNanos { }
            if (to > 0 && list.canScrollBackward) {
                // going back: the page begins with a whole line and ends where the last one began
                val d = first(rows(), top, top + (bottom - top) * .3f) - top
                if (d > 1f) { moved += list.scrollBy(d); withFrameNanos { } }
            }
            cover = if (to < 0) { if (list.canScrollForward) next(rows(), top, bottom) else Float.NaN } else (top - moved).coerceIn(top, bottom)
            // at the very end or beginning of the text the page may begin in the middle of a line that was seen before
            roof = if (list.canScrollBackward && (to > 0 || moved > goal - 2f)) top else 0f
            onMoved(-moved)
            drag(finger * 1000f, 1000f)
            return true
        } catch (e: Throwable) { busy = false; sheet = null; throw e }
    }

    suspend fun end(turn: Boolean, list: LazyListState, onMoved: (Float) -> Unit) {
        if (!busy) return
        try {
            val a = Animatable(fold)
            if (turn) { if (sheet != null) a.animateTo(dir.toFloat(), tween((360 * (1 - abs(fold))).roundToInt().coerceAtLeast(120))) { fold = value } }
            else {
                if (sheet != null) a.animateTo(0f, tween(180)) { fold = value }
                val back = list.scrollBy(-moved); onMoved(-back); cover = before; roof = roofBefore
                withFrameNanos { }
            }
        } finally { sheet = null; fold = 0f; busy = false }
    }
}
