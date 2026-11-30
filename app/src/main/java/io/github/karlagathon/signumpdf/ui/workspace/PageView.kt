package io.github.karlagathon.signumpdf.ui.workspace

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.ImageObj
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageGeom
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import io.github.karlagathon.signumpdf.pdf.PageScan
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class PageCallbacks(
    val onTap: (page: Int, x: Float, y: Float) -> Unit,
    val onLongPress: (page: Int, x: Float, y: Float) -> Unit,
    val onDoubleTap: () -> Unit,
    val onInk: (page: Int, pts: List<Float>) -> Unit,
    val onSelect: (String) -> Unit,
    val onLive: (Overlay) -> Unit,
    val onCommit: (Overlay) -> Unit,
    val onNativeLive: (RectF2) -> Unit,
)

/** One page: rendered bitmap (derived data) + editable layers positioned in page points × scale. */
@Composable
fun PageView(
    index: Int,
    geom: PageGeom,
    renderer: PageRenderer?,
    widthDp: Dp,
    overlays: List<Overlay>,
    selectedId: String?,
    scan: PageScan?,
    showRuns: Boolean,
    inkMode: Boolean,
    inkColor: Int,
    inkWidth: Float,
    nativeSel: Pair<ImageObj, RectF2>?,
    cb: PageCallbacks,
) {
    val c = LocalSignum.current
    val density = LocalDensity.current
    val pxW = with(density) { widthDp.toPx() }
    val scale = pxW / geom.width                 // px per pt
    val heightDp = widthDp * (geom.height / geom.width)
    val bucket = ((pxW.coerceAtMost(2600f) / 320f).roundToInt().coerceAtLeast(1) * 320)
    var bmp by remember(renderer, index) { mutableStateOf<Bitmap?>(renderer?.cached(index, bucket)) }
    LaunchedEffect(renderer, index, bucket) {
        val r = renderer ?: return@LaunchedEffect
        val h = (bucket * geom.height / geom.width).roundToInt()
        r.render(index, bucket, h)?.let { bmp = it }
    }
    val cbState = rememberUpdatedState(cb)
    val desc = stringResource(R.string.page_n, index + 1)

    Box(
        Modifier.requiredSize(widthDp, heightDp).background(Color.White).clipToBounds()
            .semantics { contentDescription = desc }
            .pointerInput(index, inkMode) {
                if (!inkMode) detectTapGestures(
                    onTap = { o -> cbState.value.onTap(index, o.x / scale, o.y / scale) },
                    onLongPress = { o -> cbState.value.onLongPress(index, o.x / scale, o.y / scale) },
                    onDoubleTap = { cbState.value.onDoubleTap() },
                )
            }
    ) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.requiredSize(widthDp, heightDp), contentScale = ContentScale.FillBounds) }

        if (showRuns && scan != null) {
            Canvas(Modifier.requiredSize(widthDp, heightDp)) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                scan.runs.forEach { r ->
                    drawRect(c.handle.copy(alpha = 0.55f), Offset(r.bounds.left * scale, r.bounds.top * scale),
                        androidx.compose.ui.geometry.Size(r.bounds.width * scale, r.bounds.height * scale), style = Stroke(1f, pathEffect = dash))
                }
                scan.images.forEach { im ->
                    drawRect(c.handle.copy(alpha = 0.45f), Offset(im.bounds.left * scale, im.bounds.top * scale),
                        androidx.compose.ui.geometry.Size(im.bounds.width * scale, im.bounds.height * scale), style = Stroke(1f, pathEffect = dash))
                }
            }
        }

        // freehand drawings of this page
        val inks = overlays.filter { it.kind == OverlayKind.INK }
        val current = remember(index) { mutableStateListOf<Float>() }
        Canvas(Modifier.requiredSize(widthDp, heightDp)) {
            fun strokePath(pts: List<Float>, color: Int, w: Float, sel: Boolean) {
                if (pts.size < 4) return
                val p = Path(); p.moveTo(pts[0] * scale, pts[1] * scale)
                var i = 2; while (i + 1 < pts.size) { p.lineTo(pts[i] * scale, pts[i + 1] * scale); i += 2 }
                drawPath(p, Color(color), style = Stroke(w * scale, cap = StrokeCap.Round, join = StrokeJoin.Round))
                if (sel) drawPath(p, c.handle.copy(alpha = 0.35f), style = Stroke(w * scale + 8f, cap = StrokeCap.Round))
            }
            inks.forEach { strokePath(it.points, it.color, it.strokeWidth, it.id == selectedId) }
            strokePath(current.toList(), inkColor, inkWidth, false)
        }
        if (inkMode) {
            Box(Modifier.requiredSize(widthDp, heightDp).pointerInput(index) {
                detectDragGestures(
                    onDragStart = { o -> current.clear(); current.add(o.x / scale); current.add(o.y / scale) },
                    onDrag = { ch, _ -> ch.consume(); current.add(ch.position.x / scale); current.add(ch.position.y / scale) },
                    onDragEnd = { cbState.value.onInk(index, current.toList()); current.clear() },
                    onDragCancel = { current.clear() },
                )
            })
        }

        overlays.filter { it.kind != OverlayKind.INK }.forEach { o ->
            OverlayBox(o, scale, o.id == selectedId, cbState)
        }

        nativeSel?.let { (img, b) -> NativeImageBox(img, b, scale, cbState) }
    }
}

private fun rot(dx: Float, dy: Float, deg: Float): Pair<Float, Float> {
    val r = Math.toRadians(deg.toDouble()); val cs = cos(r).toFloat(); val sn = sin(r).toFloat()
    return (dx * cs - dy * sn) to (dx * sn + dy * cs)
}

@Composable
private fun OverlayBox(o: Overlay, scale: Float, selected: Boolean, cb: androidx.compose.runtime.State<PageCallbacks>) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val cur = rememberUpdatedState(o)
    var work by remember { mutableStateOf<Overlay?>(null) }
    val wDp = with(density) { (o.w * scale).toDp() }
    val hDp = with(density) { (o.h * scale).toDp() }
    // Handles live inside a padding ring so they are hit-testable (Compose does not hit-test outside a parent's bounds).
    val pad = if (selected) 44.dp else 0.dp
    val padPx = with(density) { pad.toPx() }
    var bitmap by remember(o.ref, o.kind) { mutableStateOf<Bitmap?>(null) }
    if (o.kind == OverlayKind.SIGNATURE || o.kind == OverlayKind.IMAGE) {
        LaunchedEffect(o.ref) { bitmap = withContext(Dispatchers.IO) { OverlayRender.bitmap(o) } }
    }
    fun drag(dxPx: Float, dyPx: Float) {
        val base = work ?: cur.value
        val (dx, dy) = rot(dxPx / scale, dyPx / scale, base.rotation)
        work = base.copy(cx = base.cx + dx, cy = base.cy + dy); cb.value.onLive(work!!)
    }
    Box(
        Modifier
            .offset { IntOffset(((o.cx - o.w / 2) * scale - padPx).roundToInt(), ((o.cy - o.h / 2) * scale - padPx).roundToInt()) }
            .requiredSize(wDp + pad * 2, hDp + pad * 2)
            .graphicsLayer { rotationZ = o.rotation }
    ) {
        Box(
            Modifier
                .offset(pad, pad)
                .requiredSize(wDp, hDp)
                .then(if (selected) Modifier.border(1.dp, c.handle) else Modifier)
                .pointerInput(o.id) { detectTapGestures(onTap = { cb.value.onSelect(cur.value.id) }) }
                .pointerInput(o.id) {
                    detectDragGestures(
                        onDragStart = { work = cur.value; cb.value.onSelect(cur.value.id) },
                        onDrag = { ch, d -> ch.consume(); drag(d.x, d.y) },
                        onDragEnd = { work?.let { cb.value.onCommit(it) }; work = null },
                        onDragCancel = { work?.let { cb.value.onCommit(it) }; work = null },
                    )
                }
        ) {
            when (o.kind) {
                OverlayKind.SIGNATURE, OverlayKind.IMAGE -> bitmap?.let {
                    Image(it.asImageBitmap(), null, Modifier.requiredSize(wDp, hDp), contentScale = ContentScale.FillBounds)
                }
                OverlayKind.TEXT -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    val p = OverlayRender.paint(ctx, o, scale)
                    drawIntoCanvas { cv ->
                        o.text.split('\n').forEachIndexed { i, line ->
                            cv.nativeCanvas.drawText(line, 2f * scale, (o.fontSize + i * o.fontSize * 1.25f) * scale, p)
                        }
                    }
                }
                OverlayKind.RECT -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    val sw = o.strokeWidth * scale
                    drawRect(Color(o.color), Offset(sw / 2, sw / 2), androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw), style = Stroke(sw))
                }
                OverlayKind.ELLIPSE -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    val sw = o.strokeWidth * scale
                    drawOval(Color(o.color), Offset(sw / 2, sw / 2), androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw), style = Stroke(sw))
                }
                OverlayKind.LINE -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    drawLine(Color(o.color), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), o.strokeWidth * scale, cap = StrokeCap.Round)
                }
                OverlayKind.REDACT -> Canvas(Modifier.requiredSize(wDp, hDp)) {
                    drawRect(Color.Black.copy(alpha = 0.55f))
                    drawRect(Color(0xFFD32F2F), style = Stroke(1.5f * density))
                }
                OverlayKind.INK -> Unit
            }
        }
        if (selected) {
            // resize handle at the bottom-right corner; the top-left corner stays anchored
            Box(
                Modifier.offset(pad + wDp - 15.dp, pad + hDp - 15.dp).size(30.dp).background(c.handle, CircleShape)
                    .semantics { contentDescription = "resize" }
                    .pointerInput(o.id) {
                        detectDragGestures(
                            onDragStart = { work = cur.value },
                            onDrag = { ch, d ->
                                ch.consume()
                                val b = work ?: cur.value
                                var nw = (b.w + d.x / scale).coerceAtLeast(8f)
                                var nh = (b.h + d.y / scale).coerceAtLeast(6f)
                                if (b.lockAspect || b.kind == OverlayKind.TEXT) { val f = nw / b.w; nw = b.w * f; nh = b.h * f }
                                val (sx, sy) = rot((nw - b.w) / 2, (nh - b.h) / 2, b.rotation)
                                val fs = if (b.kind == OverlayKind.TEXT) b.fontSize * (nw / b.w) else b.fontSize
                                work = b.copy(w = nw, h = nh, cx = b.cx + sx, cy = b.cy + sy, fontSize = fs)
                                cb.value.onLive(work!!)
                            },
                            onDragEnd = { work?.let { cb.value.onCommit(it) }; work = null },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.OpenInFull, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
            // rotation handle above the top edge
            Box(
                Modifier.offset(pad + wDp / 2 - 15.dp, 4.dp).size(30.dp).background(c.handle, CircleShape)
                    .semantics { contentDescription = "rotate" }
                    .pointerInput(o.id) {
                        detectDragGestures(
                            onDragStart = { work = cur.value },
                            onDrag = { ch, d ->
                                ch.consume()
                                val b = work ?: cur.value
                                var r = (b.rotation + d.x * 0.35f) % 360f
                                listOf(0f, 90f, 180f, 270f, -90f, -180f, -270f).firstOrNull { abs(it - r) < 2.5f }?.let { r = it }
                                work = b.copy(rotation = r); cb.value.onLive(work!!)
                            },
                            onDragEnd = { work?.let { cb.value.onCommit(it) }; work = null },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.RotateRight, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
        }
    }
}

/** Selection for an image that already exists in the PDF content: move / resize, written back to its matrix. */
@Composable
private fun NativeImageBox(img: ImageObj, b: RectF2, scale: Float, cb: androidx.compose.runtime.State<PageCallbacks>) {
    val c = LocalSignum.current
    val density = LocalDensity.current
    val cur = rememberUpdatedState(b)
    val pad = 24.dp
    val padPx = with(density) { pad.toPx() }
    val wDp = with(density) { (b.width * scale).toDp() }
    val hDp = with(density) { (b.height * scale).toDp() }
    Box(
        Modifier.offset { IntOffset((b.left * scale - padPx).roundToInt(), (b.top * scale - padPx).roundToInt()) }
            .requiredSize(wDp + pad * 2, hDp + pad * 2)
    ) {
        Box(
            Modifier.offset(pad, pad).requiredSize(wDp, hDp).border(1.5.dp, c.handle)
                .pointerInput(img.opIndex) {
                    detectDragGestures { ch, d ->
                        ch.consume(); val r = cur.value
                        cb.value.onNativeLive(RectF2(r.left + d.x / scale, r.top + d.y / scale, r.right + d.x / scale, r.bottom + d.y / scale))
                    }
                }
        )
        Box(
            Modifier.offset(pad + wDp - 15.dp, pad + hDp - 15.dp).size(30.dp).background(c.handle, CircleShape)
                .pointerInput(img.opIndex) {
                    detectDragGestures { ch, d ->
                        ch.consume(); val r = cur.value
                        val nw = (r.width + d.x / scale).coerceAtLeast(8f); val nh = r.height * nw / r.width
                        cb.value.onNativeLive(RectF2(r.left, r.top, r.left + nw, r.top + nh))
                    }
                },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.OpenInFull, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
    }
}
