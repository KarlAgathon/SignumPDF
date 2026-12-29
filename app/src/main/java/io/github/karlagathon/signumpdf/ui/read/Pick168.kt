package io.github.karlagathon.signumpdf.ui.read

import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.pdf.PageGeom
import io.github.karlagathon.signumpdf.pdf.PageScan
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.v159.LensMath159
import io.github.karlagathon.signumpdf.ui.workspace.TextSel
import io.github.karlagathon.signumpdf.ui.workspace.selectionLines
import io.github.karlagathon.signumpdf.ui.workspace.wordAt
import kotlin.math.roundToInt

/**
 * 1.6.8 (owner 25.12.2026): a reading view hands a place over to the document — for the magnifier or for Edit. Points of the
 * page; [x2]/[y2] = the other end of chosen text. [back] = where closing the magnifier leads again.
 */
internal class Jump168(val sessionId: String, val page: Int, val x: Float, val y: Float, val x2: Float = x, val y2: Float = y, val chosen: Boolean = false, val back: Screen? = null)

/** 1.8.5: a signature, picture or text that was added in Signum was touched while reading: it is chosen as soon as the document is there */
internal object Hand185 { private var next: Pair<String, String>? = null
    fun give(session: String, id: String) { next = session to id }
    fun take(session: String): String? = next?.takeIf { it.first == session }?.second.also { next = null } }

internal object Hand168 {
    var next: Jump168? = null
    fun take(sessionId: String): Jump168? = next?.takeIf { it.sessionId == sessionId }.also { next = null }
}

/**
 * Choosing text on a page that is only shown: hold a word, draw on, or pull one of the two gold ends. The box is the shown
 * part of the page ([crop] as fractions, null = all of it). Nothing in the document is changed here.
 */
@Composable
internal fun BoxScope.Pick168(page: Int, geom: PageGeom, crop: FloatArray?, scan: PageScan?, sel: TextSel?, load: () -> Unit, onPick: (TextSel?) -> Unit, onBusy: (Boolean) -> Unit, onPlace: (androidx.compose.ui.geometry.Rect?) -> Unit = {}, added: (Float, Float) -> String? = { _, _ -> null }, onAdded: (String) -> Unit = {}, onNoText: () -> Unit) {
    val hitAdded by rememberUpdatedState(added); val openAdded by rememberUpdatedState(onAdded)
    LaunchedEffect(page, scan == null) { if (scan == null) load() }
    val view = LocalView.current
    val sc by rememberUpdatedState(scan); val chosen by rememberUpdatedState(sel); val part by rememberUpdatedState(crop)
    val pick by rememberUpdatedState(onPick); val busy by rememberUpdatedState(onBusy); val none by rememberUpdatedState(onNoText)
    fun at(p: Offset, w: Float, h: Float): Offset {
        val c = part; val l = c?.get(0) ?: 0f; val t = c?.get(1) ?: 0f; val r = c?.get(2) ?: 1f; val b = c?.get(3) ?: 1f
        return Offset((l + p.x / w.coerceAtLeast(1f) * (r - l)) * geom.width, (t + p.y / h.coerceAtLeast(1f) * (b - t)) * geom.height)
    }
    /** the word under or next to a point; [far] = how far away it may be, in points */
    fun word(p: Offset, far: Float): Pair<Int, Int>? {
        val s = sc ?: return null; val i = LensMath159.near(s, p.x, p.y) ?: return null; val b = s.chars[i].box
        return if (p.x > b.left - far && p.x < b.right + far && p.y > b.top - far && p.y < b.bottom + far) wordAt(s, i) else null
    }
    Box(Modifier.fillMaxSize().pointerInput(page) {
        // 1.8.5 (owner 29.12.2026): a quick touch on something added picks it, in every way of reading; everything else goes on to the page
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false); val p = at(down.position, size.width.toFloat(), size.height.toFloat())
            val id = hitAdded(p.x, p.y) ?: return@awaitEachGesture
            val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis - 20) { waitForUpOrCancellation() } ?: return@awaitEachGesture
            up.consume(); openAdded(id)
        }
    }.pointerInput(page) {
        var first: Pair<Int, Int>? = null
        detectDragGesturesAfterLongPress(
            onDragStart = { p ->
                val o = at(p, size.width.toFloat(), size.height.toFloat()); val id = hitAdded(o.x, o.y)
                if (id != null) { first = null; view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); openAdded(id); return@detectDragGesturesAfterLongPress }
                first = word(o, 14f)
                val w = first
                if (w != null) { busy(true); view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); pick(TextSel(page, w.first, w.second)) }
                else if (sc?.chars?.isEmpty() == true) none()
            },
            onDrag = { change, _ ->
                change.consume()
                val w = first; if (w != null) word(at(change.position, size.width.toFloat(), size.height.toFloat()), 60f)?.let { (a, b) -> pick(TextSel(page, minOf(a, w.first), maxOf(b, w.second))) }
            },
            onDragEnd = { busy(false) }, onDragCancel = { busy(false) })
    }.testTag("pick168_$page"))
    val s = scan ?: return; val t = sel?.takeIf { it.page == page }?.norm() ?: return
    if (t.a !in s.chars.indices || t.b !in s.chars.indices) return
    val lines = selectionLines(s, t)
    if (lines.isEmpty()) return
    val density = LocalDensity.current
    var spot by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(Offset.Zero) }
    BoxWithConstraints(Modifier.matchParentSize().onGloballyPositioned { spot = it.positionInWindow() }) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val l = crop?.get(0) ?: 0f; val top = crop?.get(1) ?: 0f
        val kx = w / (((crop?.get(2) ?: 1f) - l) * geom.width).coerceAtLeast(1f); val ky = h / (((crop?.get(3) ?: 1f) - top) * geom.height).coerceAtLeast(1f)
        fun px(x: Float) = (x - l * geom.width) * kx
        fun py(y: Float) = (y - top * geom.height) * ky
        Canvas(Modifier.fillMaxSize().testTag("picked168")) {
            lines.forEach { r -> drawRect(Color(0x553B82F6), Offset(px(r.left), py(r.top)), Size(r.width * kx, r.height * ky)) }
        }
        val place = androidx.compose.ui.geometry.Rect(px(lines.minOf { it.left }) + spot.x, py(lines.minOf { it.top }) + spot.y, px(lines.maxOf { it.right }) + spot.x, py(lines.maxOf { it.bottom }) + spot.y)
        LaunchedEffect(place) { onPlace(place) }
        val grip = with(density) { 36.dp.toPx() }
        val ends = listOf(Offset(px(lines.first().left), py(lines.first().bottom)), Offset(px(lines.last().right), py(lines.last().bottom)))
        ends.forEachIndexed { k, end ->
            val here by rememberUpdatedState(end)
            Box(Modifier.offset { IntOffset((here.x - grip / 2).roundToInt(), (here.y - grip / 4).roundToInt()) }.size(36.dp).pointerInput(page, k) {
                var finger = Offset.Zero
                detectDragGestures(
                    // the finger holds the dot below the line: the letter meant is the one above it
                    onDragStart = { busy(true); finger = Offset(here.x, here.y - 10.dp.toPx()) },
                    onDrag = { change, by ->
                        change.consume(); finger += by
                        val now = chosen?.norm(); val w2 = word(at(finger, w, h), 60f)
                        if (now != null && w2 != null) pick(if (k == 0) TextSel(page, minOf(w2.first, now.b), now.b) else TextSel(page, now.a, maxOf(w2.second, now.a)))
                    },
                    onDragEnd = { busy(false) }, onDragCancel = { busy(false) })
            }.testTag("pick168_end_$k"), contentAlignment = Alignment.Center) {
                Box(Modifier.size(16.dp).clip(CircleShape).background(Champagne.Soft).border(1.5.dp, Champagne.Line, CircleShape)) }
        }
    }
}
