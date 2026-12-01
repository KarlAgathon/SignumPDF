package io.github.karlagathon.signumpdf.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.scan.QuadDetector
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Signum's own scanner camera: live page-edge detection, auto capture when the picture is steady, modes
 * (whiteboard, book, document, ID card, business card), flash, gallery and a running page count.
 */
@Composable
fun CameraScan(
    kind: ScanKind,
    onKind: (ScanKind) -> Unit,
    pages: Int,
    lastThumb: Bitmap?,
    onShot: (File, FloatArray?) -> Unit,
    onGallery: () -> Unit,
    onDone: () -> Unit,
    onNoCamera: () -> Unit,
) {
    val ctx = LocalContext.current
    val c = LocalSignum.current
    val owner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok; if (!ok) onNoCamera() }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }

    var quad by remember { mutableStateOf<FloatArray?>(null) }
    var frameAspect by remember { mutableFloatStateOf(3f / 4f) }
    var steady by remember { mutableFloatStateOf(0f) }
    var auto by remember { mutableStateOf(Prefs.scanAutoCapture) }
    var torch by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    val kindNow = rememberUpdatedState(kind)
    val autoNow = rememberUpdatedState(auto)
    val capture = remember { mutableStateOf<ImageCapture?>(null) }
    val camera = remember { mutableStateOf<Camera?>(null) }
    val exec = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { exec.shutdown() } }

    fun shoot(q: FloatArray?) {
        val cap = capture.value ?: return
        if (capturing) return
        capturing = true
        val f = File(ctx.cacheDir, "camera/cx_${System.nanoTime()}.jpg").apply { parentFile?.mkdirs() }
        cap.takePicture(ImageCapture.OutputFileOptions.Builder(f).build(), ContextCompat.getMainExecutor(ctx), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) { capturing = false; steady = 0f; onShot(f, q) }
            override fun onError(exception: ImageCaptureException) { capturing = false; f.delete(); App.toast(App.str(R.string.camera_failed)) }
        })
    }
    val shootNow = rememberUpdatedState<(FloatArray?) -> Unit> { q -> shoot(q) }

    Box(Modifier.fillMaxSize().background(Color.Black).testTag("cameraScan")) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDone) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White) }
                Spacer(Modifier.weight(1f))
                Row(Modifier.clickable { auto = !auto; Prefs.scanAutoCapture = auto }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint = if (auto) c.accent else Color.White)
                    Text(stringResource(if (auto) R.string.cam_auto_on else R.string.cam_auto_off), color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
                }
                IconButton(onClick = { torch = !torch; camera.value?.cameraControl?.enableTorch(torch) }) {
                    Icon(if (torch) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff, stringResource(R.string.cam_flash), tint = if (torch) c.accent else Color.White)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (granted) {
                    AndroidView(factory = { vc ->
                        val pv = PreviewView(vc).apply { scaleType = PreviewView.ScaleType.FIT_CENTER; implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
                        val future = ProcessCameraProvider.getInstance(vc)
                        future.addListener({
                            runCatching {
                                val provider = future.get()
                                val r43 = ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build()
                                val preview = Preview.Builder().setResolutionSelector(r43).build().also { it.surfaceProvider = pv.surfaceProvider }
                                val cap = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).setResolutionSelector(r43).build()
                                val ana = ImageAnalysis.Builder()
                                    .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                                        .setResolutionStrategy(ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build())
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                                var last: FloatArray? = null; var stableSince = 0L; var cooldown = 0L
                                var lastRun = 0L
                                ana.setAnalyzer(exec) { img ->
                                    // battery: edge detection ~6 times per second is enough for a steady frame
                                    val now0 = android.os.SystemClock.elapsedRealtime()
                                    if (now0 - lastRun < 160) { img.close(); return@setAnalyzer }
                                    lastRun = now0
                                    try {
                                        val rot = img.imageInfo.rotationDegrees
                                        val y = img.planes[0]; val buf = y.buffer; val rs = y.rowStride
                                        val step = max(1, max(img.width, img.height) / 280)
                                        val w = img.width / step; val h = img.height / step
                                        val g = IntArray(w * h)
                                        for (yy in 0 until h) for (xx in 0 until w) g[yy * w + xx] = buf.get(yy * step * rs + xx * step).toInt() and 255
                                        val (gu, uw, uh) = rotate(g, w, h, rot)
                                        val k = when (kindNow.value) { ScanKind.CARD, ScanKind.BUSINESS -> QuadDetector.Kind.CARD; else -> QuadDetector.Kind.DOCUMENT }
                                        val q = QuadDetector.detect(gu, uw, uh, k)
                                        val now = System.currentTimeMillis()
                                        val sm = if (q != null && last != null) FloatArray(8) { i -> last!![i] * 0.5f + q[i] * 0.5f } else q
                                        val moved = if (q == null || last == null) 1f else (0 until 8).maxOf { abs(q[it] - last!![it]) }
                                        if (q == null || moved > 0.02f) stableSince = now
                                        last = sm
                                        val st = if (q == null) 0f else ((now - stableSince) / 1100f).coerceIn(0f, 1f)
                                        ContextCompat.getMainExecutor(vc).execute {
                                            frameAspect = uw.toFloat() / uh; quad = sm; steady = st
                                            if (autoNow.value && st >= 1f && now > cooldown && sm != null) { cooldown = now + 2600; shootNow.value(sm) }
                                        }
                                    } catch (_: Throwable) {
                                    } finally { img.close() }
                                }
                                provider.unbindAll()
                                camera.value = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, cap, ana)
                                capture.value = cap
                            }.onFailure { onNoCamera() }
                        }, ContextCompat.getMainExecutor(vc))
                        pv
                    }, modifier = Modifier.fillMaxSize())
                    // detected page outline over the picture (preview is fitted, same aspect as the analysed frame)
                    Canvas(Modifier.fillMaxSize()) {
                        val q = quad ?: return@Canvas
                        val vw = size.width; val vh = size.height
                        val cw: Float; val ch: Float
                        if (vw / vh > frameAspect) { ch = vh; cw = vh * frameAspect } else { cw = vw; ch = vw / frameAspect }
                        val ox = (vw - cw) / 2; val oy = (vh - ch) / 2
                        val pts = (0 until 4).map { Offset(ox + q[it * 2] * cw, oy + q[it * 2 + 1] * ch) }
                        val path = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) }; close() }
                        drawPath(path, Color(0x332196F3))
                        drawPath(path, Color(0xFF2196F3), style = Stroke(3.dp.toPx()))
                        pts.forEach { drawCircle(Color(0xFF2196F3), 9.dp.toPx(), it) }
                    }
                }
                val hint = when { capturing -> R.string.cam_capturing; quad == null -> R.string.cam_looking; auto -> R.string.cam_hold; else -> R.string.cam_tap }
                Text(stringResource(hint), color = Color.White, fontSize = 15.sp,
                    modifier = Modifier.align(Alignment.Center).background(Color(0x99000000), RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 10.dp))
            }
            // modes
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 10.dp, horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                listOf(ScanKind.WHITEBOARD to R.string.scan_kind_whiteboard, ScanKind.BOOK to R.string.scan_kind_book, ScanKind.DOCUMENT to R.string.scan_kind_doc,
                    ScanKind.CARD to R.string.scan_kind_card, ScanKind.BUSINESS to R.string.scan_kind_business).forEach { (k, l) ->
                    Text(stringResource(l), color = if (k == kind) c.accent else Color.White, fontSize = 16.sp, fontWeight = if (k == kind) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.clickable { onKind(k) }.padding(4.dp))
                }
            }
            Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onGallery) { Icon(Icons.Outlined.PhotoLibrary, stringResource(R.string.gallery), tint = Color.White, modifier = Modifier.size(30.dp)) }
                // shutter with the "steady" progress ring for auto capture
                Box(Modifier.size(78.dp).clickable(enabled = !capturing) { shoot(quad) }.testTag("shutter"), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(Color.White, size.minDimension / 2 - 3.dp.toPx(), style = Stroke(4.dp.toPx()))
                        drawCircle(Color(0xFFDDDDDD), size.minDimension / 2 - 10.dp.toPx())
                        if (auto && steady > 0f) drawArc(Color(0xFF2196F3), -90f, 360f * steady, false, style = Stroke(5.dp.toPx()))
                    }
                }
                Box(Modifier.size(56.dp).clickable(enabled = pages > 0) { onDone() }.border(1.dp, Color.White, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                    lastThumb?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Crop) }
                    if (pages > 0) Text("$pages", color = Color.White, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopEnd).background(Color(0xFF2196F3), CircleShape).padding(horizontal = 6.dp, vertical = 1.dp))
                }
            }
        }
    }
}

/** Rotates an 8-bit gray frame so it is upright (0/90/180/270 degrees). */
internal fun rotate(g: IntArray, w: Int, h: Int, deg: Int): Triple<IntArray, Int, Int> = when ((deg % 360 + 360) % 360) {
    90 -> Triple(IntArray(w * h).also { o -> for (y in 0 until h) for (x in 0 until w) o[x * h + (h - 1 - y)] = g[y * w + x] }, h, w)
    180 -> Triple(IntArray(w * h).also { o -> for (i in g.indices) o[w * h - 1 - i] = g[i] }, w, h)
    270 -> Triple(IntArray(w * h).also { o -> for (y in 0 until h) for (x in 0 until w) o[(w - 1 - x) * h + y] = g[y * w + x] }, h, w)
    else -> Triple(g, w, h)
}

@Suppress("unused") private fun clamp(v: Float) = min(1f, max(0f, v))
