package io.github.karlagathon.signumpdf.ui.read

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.karlagathon.signumpdf.pdf.PageGeom
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Pure (tested): which part of a page is shown when its white edges are left out. The letters have the same size on every
 * page: all pages of one side (left, right) share one frame. A page with more on it than the frame is shown whole.
 */
internal class Frames157(private val left: FloatArray, private val width: Float) {
    /** left, top, right, bottom as shares of the page; [own] = what is printed on this page (null = not known yet) */
    fun of(index: Int, own: FloatArray?): FloatArray {
        val l = left[index % 2]; val r = l + width
        if (own == null) return floatArrayOf(l, 0f, r, 1f)
        var a = l; var b = r
        if (own[0] < a - .004f || own[2] > b + .004f) {
            // the same letter size when it only stands further to one side
            if (own[2] - own[0] <= width) { a = if (own[0] < l) own[0] else own[2] - width; b = a + width }
            else { a = minOf(own[0], l); b = maxOf(own[2], r) }
        }
        a = a.coerceIn(0f, 1f); b = b.coerceIn(a + .05f, 1f)
        return floatArrayOf(a, own[1], b, own[3])
    }

    companion object {
        /** never more than twice as large: a page with three words on it is still a page */
        const val LEAST = .5f
        fun from(seen: Map<Int, FloatArray>): Frames157? {
            val real = seen.filterValues { it[2] - it[0] > .02f }
            if (real.isEmpty()) return null
            val widths = real.values.map { it[2] - it[0] }.sorted()
            val w = widths[((widths.size - 1) * .8f).roundToInt()].coerceIn(LEAST, 1f)
            fun side(k: Int): Float {
                val own = real.filterKeys { it % 2 == k }.values.ifEmpty { real.values }
                // the pages that are full of text say where the text begins
                val full = own.filter { it[2] - it[0] > w * .85f }.ifEmpty { own }
                val m = full.map { it[0] }.sorted()[full.size / 2]
                return m.coerceIn(0f, (1f - w).coerceAtLeast(0f))
            }
            return Frames157(floatArrayOf(side(0), side(1)), w)
        }
        /** the pages that are looked at first: around the open one, and a few spread over the document */
        fun sample(page: Int, count: Int): List<Int> = (listOf(page, page + 1, page - 1, page + 2, page - 2, page + 3, page + 4) + (1..6).map { it * count / 7 }).filter { it in 0 until count }.distinct()
    }
}

/** the white edges of one document (1.5.7, owner 22.12.2026: "tekst od ivice do ivice"); the PDF is not changed */
@Stable
internal class Trim157(private val renderer: PageRenderer?, private val geoms: List<PageGeom>) {
    private val seen = mutableStateMapOf<Int, FloatArray>()
    private var frames by mutableStateOf<Frames157?>(null)
    val ready: Boolean get() = frames != null

    private suspend fun look(i: Int) {
        if (i in seen || renderer == null) return
        val g = geoms.getOrNull(i) ?: return
        val w = 320; val h = (w * g.height / g.width.coerceAtLeast(1f)).roundToInt().coerceIn(50, 2000)
        val bmp = renderer.render(i, w, h) ?: return
        seen[i] = withContext(Dispatchers.Default) { runCatching { val px = IntArray(bmp.width * bmp.height); bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height); contentBounds151(px, bmp.width, bmp.height) }.getOrNull() } ?: floatArrayOf(0f, 0f, 0f, 1f)
    }
    suspend fun prepare(page: Int) { if (frames != null) return; Frames157.sample(page, geoms.size).forEach { look(it) }; frames = Frames157.from(seen) ?: Frames157(floatArrayOf(0f, 0f), 1f) }

    /** the shown part of page [i]; the whole page until it is known */
    fun of(i: Int): FloatArray {
        val f = frames ?: return WHOLE
        return f.of(i, seen[i]?.takeIf { it[2] - it[0] > .02f })
    }

    @Composable fun Page(i: Int) { LaunchedEffect(this, i, ready) { if (ready) look(i) } }

    companion object { val WHOLE = floatArrayOf(0f, 0f, 1f, 1f) }
}

@Composable
internal fun rememberTrim157(renderer: PageRenderer?, geoms: List<PageGeom>, on: Boolean, page: Int): Trim157 {
    val trim = remember(renderer, geoms.size) { Trim157(renderer, geoms) }
    LaunchedEffect(trim, on) { if (on) trim.prepare(page) }
    return trim
}
