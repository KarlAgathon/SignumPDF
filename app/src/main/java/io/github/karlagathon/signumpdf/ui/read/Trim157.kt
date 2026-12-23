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

/**
 * The white edges of one document (1.5.7, owner 22.12.2026: "tekst od ivice do ivice"); the PDF is not changed.
 * 1.5.9 (owner 23.12.2026, "pomjeri se pola stranice"): the frames belong to the document, not to one version of its file. They
 * used to be thrown away with every mark or edit; the pages were other heights for a moment and the place on the screen was lost.
 */
@Stable
internal class Trim157(private val geoms: List<PageGeom>) {
    private val seen = mutableStateMapOf<Int, FloatArray>()
    /** the version of the file a page was looked at in */
    private val from = HashMap<Int, PageRenderer>()
    var renderer by mutableStateOf<PageRenderer?>(null)
    private var frames by mutableStateOf<Frames157?>(null)
    val ready: Boolean get() = frames != null

    private suspend fun look(i: Int) {
        val r = renderer ?: return
        if (from[i] === r) return
        val g = geoms.getOrNull(i) ?: return
        val w = 320; val h = (w * g.height / g.width.coerceAtLeast(1f)).roundToInt().coerceIn(50, 2000)
        val bmp = r.render(i, w, h) ?: return
        val now = withContext(Dispatchers.Default) { runCatching { val px = IntArray(bmp.width * bmp.height); bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height); contentBounds151(px, bmp.width, bmp.height) }.getOrNull() } ?: floatArrayOf(0f, 0f, 0f, 1f)
        from[i] = r
        val next = grown157(seen[i], now)
        if (next !== seen[i]) seen[i] = next
    }
    suspend fun prepare(page: Int) { if (frames != null || renderer == null) return; Frames157.sample(page, geoms.size).forEach { look(it) }; frames = Frames157.from(seen) ?: Frames157(floatArrayOf(0f, 0f), 1f) }
    /** the pages around are known before they come into sight, so nothing changes its height while it is being read */
    suspend fun ahead(page: Int) { if (frames != null) for (k in intArrayOf(0, 1, -1, 2, -2, 3)) look(page + k) }

    /** the shown part of page [i]; the whole page until it is known */
    fun of(i: Int): FloatArray {
        val f = frames ?: return WHOLE
        return f.of(i, seen[i]?.takeIf { it[2] - it[0] > .02f })
    }

    @Composable fun Page(i: Int) { LaunchedEffect(this, i, ready, renderer) { if (ready) look(i) } }

    companion object { val WHOLE = floatArrayOf(0f, 0f, 1f, 1f) }
}

/** Pure (tested): after a change a page keeps its frame; it only becomes larger when something now stands outside of it */
internal fun grown157(old: FloatArray?, now: FloatArray): FloatArray {
    if (old == null || old[2] - old[0] <= .02f) return now
    if (now[2] - now[0] <= .02f) return old
    val e = .006f
    if (now[0] >= old[0] - e && now[1] >= old[1] - e && now[2] <= old[2] + e && now[3] <= old[3] + e) return old
    return floatArrayOf(minOf(old[0], now[0]), minOf(old[1], now[1]), maxOf(old[2], now[2]), maxOf(old[3], now[3]))
}

/**
 * Pure (tested). 1.5.9: what was placed on the page belongs to the shown part as well — a signature below the last line was cut off.
 * [open]: while editing the empty rest of the page below can be used too.
 */
internal fun with159(frame: FloatArray, placed: List<io.github.karlagathon.signumpdf.pdf.Overlay>, g: PageGeom?, open: Boolean): FloatArray {
    if (g == null || g.width <= 0f || g.height <= 0f || (placed.isEmpty() && !open)) return frame
    var l = frame[0]; var t = frame[1]; var r = frame[2]; var b = if (open) 1f else frame[3]
    for (o in placed) {
        val a = Math.toRadians(o.rotation.toDouble()); val c = kotlin.math.abs(kotlin.math.cos(a)).toFloat(); val s = kotlin.math.abs(kotlin.math.sin(a)).toFloat()
        val w = (kotlin.math.abs(o.w) * c + kotlin.math.abs(o.h) * s) / 2; val h = (kotlin.math.abs(o.w) * s + kotlin.math.abs(o.h) * c) / 2
        val x0 = (o.cx - w) / g.width; val x1 = (o.cx + w) / g.width; val y0 = (o.cy - h) / g.height
        // a hair outside is no reason to change the size of everything
        if (x0 < l - .008f) l = x0; if (x1 > r + .008f) r = x1; if (y0 < t - .008f) t = y0; b = maxOf(b, (o.cy + h) / g.height + .01f)
    }
    return floatArrayOf(l.coerceIn(0f, 1f), t.coerceIn(0f, 1f), r.coerceIn(0f, 1f), b.coerceIn(0f, 1f))
}

@Composable
internal fun rememberTrim157(renderer: PageRenderer?, geoms: List<PageGeom>, on: Boolean, page: Int): Trim157 {
    // other pages or other sizes = another document; a mark, a moved line or Undo is not
    val trim = remember(geoms) { Trim157(geoms) }
    androidx.compose.runtime.SideEffect { if (trim.renderer !== renderer) trim.renderer = renderer }
    LaunchedEffect(trim, on, trim.renderer) { if (on) trim.prepare(page) }
    LaunchedEffect(trim, on, page, trim.ready) { if (on) trim.ahead(page) }
    return trim
}

/** Pure (tested): a place on a page as a share of the whole page, whatever part of it is shown */
internal object Spot159 {
    fun share(offset: Int, frame: FloatArray, size: Int): Float = frame[1] + offset.toFloat() / size.coerceAtLeast(1) * (frame[3] - frame[1])
    fun offset(share: Float, frame: FloatArray, size: Int): Int = ((share - frame[1]) / (frame[3] - frame[1]).coerceAtLeast(.02f) * size).roundToInt().coerceIn(0, (size - 1).coerceAtLeast(0))
}
