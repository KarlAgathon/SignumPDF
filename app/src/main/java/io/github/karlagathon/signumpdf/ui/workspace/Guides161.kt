package io.github.karlagathon.signumpdf.ui.workspace

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.Column161
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageScan
import kotlin.math.abs

/** 1.6.1 (owner 24.12.2026): more to line up with — also the text of the page and the rows of a printed or scanned table. Pure (tested). */
internal object Lines161 {
    /** the texts of the page around [o] as boxes that [o] can stand level with: same beginning, same end, same line of writing */
    fun texts(scan: PageScan?, o: Overlay): List<Overlay> {
        val c = scan?.chars ?: return emptyList(); if (c.isEmpty()) return emptyList()
        val out = ArrayList<Overlay>(); var i = 0
        while (i <= c.lastIndex && out.size < 400) {
            val r = Column161.cell(c, i); i = r.last + 1
            val l = r.minOf { c[it].box.left }; val rr = r.maxOf { c[it].box.right }; val t = r.minOf { c[it].box.top }; val b = r.maxOf { c[it].box.bottom }
            if (abs((t + b) / 2 - o.cy) > 14f * o.h.coerceAtMost(40f)) continue
            // a letter box is .9 of its size above the line of writing and .22 below; an added text begins 2 pt inside its frame
            val writing = t + (b - t) * (.9f / 1.12f)
            val h = if (o.kind == OverlayKind.TEXT) o.h else b - t
            val top = if (o.kind == OverlayKind.TEXT) writing - o.fontSize else t
            out += Overlay("line161_$i", OverlayKind.RECT, o.page, (l + rr) / 2, top + h / 2, rr - l + 4f, h)
        }
        return out
    }

    /**
     * Ruled lines in a picture of the page: [ink] says whether a dot is dark. A row counts when nearly all of it is dark between [from] and
     * [to], so letters never count. Returns the middle of every line, in dots.
     */
    fun rules(size: Int, from: Int, to: Int, share: Float = .82f, ink: (across: Int, along: Int) -> Boolean): List<Float> {
        val n = to - from; if (n < 8) return emptyList()
        val out = ArrayList<Float>(); var start = -1
        for (p in 0..size) {
            // a line that is not perfectly level goes through a few rows: the best third-wise match counts
            val dark = p < size && (0 until 3).all { k -> val a = from + n * k / 3; val b = from + n * (k + 1) / 3
                (a until b).count { x -> ink(p, x) || (p > 0 && ink(p - 1, x)) || (p + 1 < size && ink(p + 1, x)) } >= share * (b - a) }
            if (dark && start < 0) start = p
            if (!dark && start >= 0) { if (p - start <= 14) out += (start + p - 1) / 2f; start = -1 }
        }
        return out
    }

    /** the middles of the rows between the lines that are as high as a line of writing of height [h] */
    fun rows(lines: List<Float>, h: Float): List<Float> = lines.zipWithNext().filter { (a, b) -> b - a > h * .75f && b - a < h * 4f }.map { (a, b) -> (a + b) / 2 }
}

/** the ruled lines of one page, read once from its picture */
internal class Grid161(val key: String, private val dark: BooleanArray, private val w: Int, private val h: Int, private val scale: Float) {
    fun horizontal(left: Float, right: Float): List<Float> = Lines161.rules(h, (left * scale).toInt().coerceIn(0, w), (right * scale).toInt().coerceIn(0, w)) { y, x -> dark[y * w + x] }.map { it / scale }

    companion object {
        fun of(key: String, b: Bitmap, scale: Float): Grid161 {
            val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
            return Grid161(key, BooleanArray(px.size) { i -> val p = px[i]; ((p shr 16) and 255) * 3 + ((p shr 8) and 255) * 6 + (p and 255) < 1500 }, b.width, b.height, scale)
        }
    }
}

/** the middles of the table rows at the place of [o] */
internal fun rows161(st: WsState, o: Overlay): List<Float> {
    if (o.kind == OverlayKind.INK || o.h > 60f) return emptyList()
    val g = st.grid161?.takeIf { it.key == st.scanKey(o.page).toString() } ?: return emptyList()
    val half = maxOf(o.w / 2, 18f)
    return Lines161.rows(g.horizontal(o.cx - half, o.cx + half), o.h)
}

/** thin blue lines as on a drawing (owner 24.12.2026) — only while something is moved, never saved or printed */
@Composable
internal fun BoxScope.Guides161(st: WsState) {
    val chosen = st.selectedOverlay(); val rev = st.s.current.rev
    LaunchedEffect(chosen?.page, rev) {
        val page = chosen?.page ?: return@LaunchedEffect; val key = st.scanKey(page).toString(); val g = st.s.geoms.getOrNull(page) ?: return@LaunchedEffect
        if (st.grid161?.key == key) return@LaunchedEffect
        val k = 1100f / g.width.coerceAtLeast(1f)
        val b = st.s.renderer?.renderPart(page, 1100, (g.height * k).toInt(), 0, 0, 1100, (g.height * k).toInt()) ?: return@LaunchedEffect
        st.grid161 = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { Grid161.of(key, b, k) }.getOrNull() }; b.recycle()
    }
    val (page, xs, ys) = st.guides144 ?: return
    val o = st.live?.takeIf { it.page == page } ?: return
    if (Prefs.feedback144) androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(io.github.karlagathon.signumpdf.R.string.b144_aligned), color = Color.White, fontSize = 13.sp,
        modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter).padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).background(Blue161).padding(horizontal = 12.dp, vertical = 5.dp).testTag("aligned144"))
    if (!Prefs.guides144) return
    val (from, scale) = st.pagePlacement[page] ?: return
    var origin by remember { mutableStateOf(Offset.Zero) }
    Canvas(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }.testTag("guides161")) {
        val at = from - origin
        // 1.6.2 (owner 24.12.2026: "tanje, suptilnije, previše je linija"): one hair line each way, only from the object to what it is level with
        val near = st.s.current.overlays.filter { it.id != o.id && it.page == page } + Lines161.texts(st.scans[st.scanKey(page)], o)
        fun hair(a: Offset, b: Offset) = drawLine(Blue161.copy(alpha = .8f), a, b, 1.dp.toPx().coerceAtLeast(1f))
        val span = Guide162.of(o, near, xs.firstOrNull(), ys.firstOrNull())
        span.up?.let { (v, a, b) -> hair(Offset(at.x + v * scale, at.y + a * scale), Offset(at.x + v * scale, at.y + b * scale)) }
        span.across?.let { (v, a, b) -> hair(Offset(at.x + a * scale, at.y + v * scale), Offset(at.x + b * scale, at.y + v * scale)) }
    }
}

/** how long the two lines are: (place, from, to). Pure (tested). */
internal object Guide162 {
    class Span(val up: Triple<Float, Float, Float>?, val across: Triple<Float, Float, Float>?)
    private const val AIR = 5f

    fun of(o: Overlay, others: List<Overlay>, x: Float?, y: Float?): Span {
        val l = o.cx - o.w / 2; val r = o.cx + o.w / 2; val t = o.cy - o.h / 2; val b = o.cy + o.h / 2
        val up = x?.let { v ->
            val mate = others.filter { k -> listOf(k.cx - k.w / 2, k.cx, k.cx + k.w / 2).any { abs(it - v) < .8f } }.minByOrNull { abs(it.cy - o.cy) }
            Triple(v, minOf(t, mate?.let { it.cy - it.h / 2 } ?: (t - 14f)) - AIR, maxOf(b, mate?.let { it.cy + it.h / 2 } ?: (b + 14f)) + AIR) }
        val across = y?.let { v ->
            val mate = others.filter { k -> listOf(k.cy - k.h / 2, k.cy, k.cy + k.h / 2).any { abs(it - v) < .8f } }.minByOrNull { abs(it.cx - o.cx) }
            // through the middle a line would cross the letters, so it lies under them
            Triple(if (abs(v - o.cy) < .8f) b else v, minOf(l, mate?.let { it.cx - it.w / 2 } ?: (l - 14f)) - AIR, maxOf(r, mate?.let { it.cx + it.w / 2 } ?: (r + 14f)) + AIR) }
        return Span(up, across)
    }
}

private val Blue161 = Color(0xFF1E88FF)
