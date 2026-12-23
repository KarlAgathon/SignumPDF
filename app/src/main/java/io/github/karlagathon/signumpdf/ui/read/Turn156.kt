package io.github.karlagathon.signumpdf.ui.read

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
    /** the same for the right one of two pages */
    var coverRight by mutableFloatStateOf(Float.NaN)
    /** what is left of the page before above the first line is hidden too (0 = nothing) */
    var roof by mutableFloatStateOf(0f)
    var busy = false; private set
    var dir = -1; private set
    /** how to get back when the page is let go before it is turned */
    var undo: suspend () -> Unit = {}
    private var finger = 0f
    /** the last page could not be begun with the finger down: there is no picture to turn */
    var bare = false; private set

    /** where one line (or picture) begins and ends on the screen */
    class Row(val top: Float, val bottom: Float, val item: Int = -1, val itemTop: Float = 0f)

    companion object {
        /** the top of the first row that is not whole above [bottom]; without one, [bottom] itself */
        fun next(rows: List<Row>, top: Float, bottom: Float): Float =
            rows.filter { it.bottom > bottom && it.top > top + (bottom - top) * .3f }.minOfOrNull { it.top }?.coerceAtMost(bottom) ?: bottom
        /** the top of the first row that is whole below [top] */
        fun first(rows: List<Row>, top: Float, limit: Float): Float = rows.filter { it.top >= top - 1f && it.top < limit }.minOfOrNull { it.top } ?: top
    }

    /** scrolling by hand: everything is seen again */
    fun open() { cover = Float.NaN; coverRight = Float.NaN; roof = 0f }

    fun drag(dx: Float, width: Float) { finger = (dx / width.coerceAtLeast(1f)).coerceIn(-1f, 1f); if (sheet != null) fold = if (dir < 0) finger.coerceAtMost(0f) else finger.coerceAtLeast(0f) }

    /**
     * [to] -1 = next page, 1 = the page before. [move] puts the text to the other page and says whether there is one;
     * the picture of the old page lies on top until it is turned away. False when there is no such page.
     */
    suspend fun begin(to: Int, layer: GraphicsLayer, plain: Boolean, held: Boolean = false, move: suspend () -> Boolean): Boolean {
        bare = false
        if (busy) return false
        busy = true; dir = to; finger = 0f; val c = cover; val r = roof; val e = coverRight
        try {
            val picture = if (plain) null else runCatching { layer.toImageBitmap().asAndroidBitmap().let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, false) } }.getOrNull()
            // 1.6.0: without a picture of the page the text would jump under the finger; then it waits until the finger is lifted
            if (held && picture == null) { bare = true; busy = false; return false }
            fold = 0f; sheet = picture
            if (!move()) { cover = c; roof = r; coverRight = e; sheet = null; busy = false; return false }
            drag(finger * 1000f, 1000f)
            return true
        } catch (x: Throwable) { busy = false; sheet = null; throw x }
    }

    /** [undo] puts the text back to the page it came from */
    suspend fun end(turn: Boolean, undo: suspend () -> Unit) {
        if (!busy) return
        try {
            val a = Animatable(fold)
            if (turn) { if (sheet != null) a.animateTo(dir.toFloat(), tween((360 * (1 - abs(fold))).roundToInt().coerceAtLeast(120))) { fold = value } }
            else {
                if (sheet != null) a.animateTo(0f, tween(180)) { fold = value }
                undo(); withFrameNanos { }
            }
        } finally { sheet = null; fold = 0f; busy = false }
    }
}
