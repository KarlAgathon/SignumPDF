package io.github.karlagathon.signumpdf.ui.scan

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import io.github.karlagathon.signumpdf.scan.OpenCvScanner
import io.github.karlagathon.signumpdf.diagnostics.Diagnostics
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.sizeIn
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
import androidx.core.view.doOnLayout
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.scan.PageTurnCapture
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
    cardBack: Boolean,
    continuous: Boolean,
    onShot: suspend (File, ScanKind, Boolean) -> Boolean,
    onGallery: () -> Unit,
    onClose: () -> Unit,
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
    var quality by remember { mutableStateOf(OpenCvScanner.Quality.NO_BOUNDARY) }
    var steady by remember { mutableFloatStateOf(0f) }
    var auto by remember { mutableStateOf(Prefs.scanAutoCapture) }
    var torch by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val attached = remember { java.util.concurrent.atomic.AtomicBoolean(true) }
    val accepted = rememberUpdatedState(onShot)
    val closeNow = rememberUpdatedState(onClose)
    fun finish() {
        finishing = true
        if (!capturing) closeNow.value()
    }
    BackHandler { finish() }
    val kindNow = rememberUpdatedState(kind)
    val autoNow = rememberUpdatedState(auto)
    val continuousNow = rememberUpdatedState(continuous)
    val capture = remember { mutableStateOf<ImageCapture?>(null) }
    val camera = remember { mutableStateOf<Camera?>(null) }
    val boundCamera = camera.value
    var torchPending by remember(boundCamera) { mutableStateOf(false) }
    DisposableEffect(boundCamera, owner) {
        val state = boundCamera?.cameraInfo?.torchState
        val observer = androidx.lifecycle.Observer<Int> { torch = it == androidx.camera.core.TorchState.ON }
        torch = false
        state?.observe(owner, observer)
        onDispose { state?.removeObserver(observer) }
    }
    val exec = remember { Executors.newSingleThreadExecutor() }
    val providerRef = remember { mutableStateOf<ProcessCameraProvider?>(null) }
    // the camera and the edge analysis stop as soon as this screen closes (preview, review, app in background)
    DisposableEffect(Unit) { onDispose { attached.set(false); runCatching { providerRef.value?.unbindAll() }; exec.shutdown() } }

    val pageTurn = remember { PageTurnCapture() }
    // 1.2.3 item 01: visible 3-2-1 before every automatic capture; movement resets it
    val countdown = remember { io.github.karlagathon.signumpdf.scan.CaptureCountdown() }
    var countdownN by remember { mutableStateOf<Int?>(null) }
    var latestScene by remember { mutableStateOf<IntArray?>(null) }

    fun shoot(manual: Boolean) {
        val cap = capture.value ?: return
        if (capturing || finishing || !attached.get()) return
        capturing = true
        Diagnostics.scanEvent(if (manual) Diagnostics.ScanEvent.MANUAL_ATTEMPT else Diagnostics.ScanEvent.AUTOMATIC_ATTEMPT)
        Diagnostics.scanEvent(Diagnostics.ScanEvent.QUEUE_ONE)
        val capturedScene = latestScene
        val shotKind = kindNow.value
        val f = File(ctx.cacheDir, "camera/cx_${System.nanoTime()}.jpg").apply { parentFile?.mkdirs() }
        cap.takePicture(ImageCapture.OutputFileOptions.Builder(f).build(), ContextCompat.getMainExecutor(ctx), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                if (!attached.get()) { f.delete(); return }
                scope.launch {
                    try {
                        if (accepted.value(f, shotKind, manual)) {
                            capturedScene?.let {
                                pageTurn.captured(it)
                                Diagnostics.scanEvent(Diagnostics.ScanEvent.DUPLICATE_WAIT)
                            }
                        }
                    } finally {
                        f.delete()
                        capturing = false
                        steady = 0f
                        if (finishing) closeNow.value()
                    }
                }
            }
            override fun onError(exception: ImageCaptureException) { capturing = false; f.delete(); App.toast(App.str(R.string.camera_failed)); if (finishing) closeNow.value() }
        })
    }
    val shootNow = rememberUpdatedState<() -> Unit> { shoot(false) }

    Box(Modifier.fillMaxSize().background(Color.Black).testTag("cameraScan")) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { finish() }, modifier = Modifier.size(52.dp)) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White, modifier = Modifier.size(28.dp)) }
                Text(if (cardBack) stringResource(R.string.scan_card_back) else stringResource(R.string.scan_page_n_cam, pages), color = Color.White, fontSize = 15.sp,
                    modifier = Modifier.weight(1f).padding(start = 4.dp))
                Row(Modifier.clickable { auto = !auto; Prefs.scanAutoCapture = auto }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint = if (auto) c.accent else Color.White)
                    Text(stringResource(if (auto) R.string.cam_auto_on else R.string.cam_auto_off), color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
                }
                IconButton(enabled = boundCamera?.cameraInfo?.hasFlashUnit() == true && !torchPending, onClick = {
                    boundCamera?.let { active ->
                        torchPending = true
                        val request = active.cameraControl.enableTorch(!torch)
                        request.addListener({
                            torchPending = false
                            if (attached.get() && camera.value === active && runCatching { request.get() }.isFailure) {
                                App.toast(App.str(R.string.camera_failed))
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                    }
                }) {
                    Icon(if (torch) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff, stringResource(R.string.cam_flash), tint = if (torch) c.accent else Color.White)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (granted) {
                    AndroidView(factory = { vc ->
                        val pv = PreviewView(vc).apply { keepScreenOn = true; scaleType = PreviewView.ScaleType.FIT_CENTER; implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
                        // tap to focus and expose on that spot (continuous autofocus otherwise)
                        @Suppress("ClickableViewAccessibility")
                        pv.setOnTouchListener { v, ev ->
                            if (ev.action == android.view.MotionEvent.ACTION_UP) {
                                runCatching {
                                    val pt = pv.meteringPointFactory.createPoint(ev.x, ev.y)
                                    camera.value?.cameraControl?.startFocusAndMetering(
                                        androidx.camera.core.FocusMeteringAction.Builder(pt, androidx.camera.core.FocusMeteringAction.FLAG_AF or androidx.camera.core.FocusMeteringAction.FLAG_AE)
                                            .setAutoCancelDuration(4, java.util.concurrent.TimeUnit.SECONDS).build())
                                }
                                v.performClick()
                            }
                            true
                        }
                        val future = ProcessCameraProvider.getInstance(vc)
                        future.addListener({
                            runCatching {
                                if (!attached.get()) return@addListener
                                val provider = future.get(); providerRef.value = provider
                                val r43 = ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build()
                                val preview = Preview.Builder().setResolutionSelector(r43).build().also { it.surfaceProvider = pv.surfaceProvider }
                                val captureResolution = ResolutionSelector.Builder()
                                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                                    .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                                    .setAllowedResolutionMode(ResolutionSelector.PREFER_HIGHER_RESOLUTION_OVER_CAPTURE_RATE)
                                    .build()
                                val cap = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                                    .setJpegQuality(100).setResolutionSelector(captureResolution).build()
                                val ana = ImageAnalysis.Builder()
                                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                                    .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                                        .setResolutionStrategy(ResolutionStrategy(Size(960, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build())
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                                var last: FloatArray? = null; var stableSince = 0L; var cooldown = 0L; var goodFrames = 0
                                var lastRun = 0L
                                var lastMetered = 0L
                                ana.setAnalyzer(exec) { img ->
                                    // battery: edge detection ~6 times per second is enough for a steady frame
                                    val now0 = android.os.SystemClock.elapsedRealtime()
                                    if (now0 - lastRun < 160) { img.close(); return@setAnalyzer }
                                    lastRun = now0
                                    try {
                                        val rot = img.imageInfo.rotationDegrees
                                        val plane = img.planes[0]; val buf = plane.buffer; val rs = plane.rowStride
                                        val crop = img.cropRect
                                        val w = crop.width()
                                        val h = crop.height()
                                        val offset = buf.position() + crop.top * rs + crop.left * plane.pixelStride
                                        val rgb = IntArray(w*h)
                                        for (yy in 0 until h) for (xx in 0 until w) {
                                            val i = offset + yy*rs + xx*plane.pixelStride
                                            val r = buf.get(i).toInt() and 255
                                            val g = buf.get(i+1).toInt() and 255
                                            val b = buf.get(i+2).toInt() and 255
                                            rgb[yy*w+xx] = (r shl 16) or (g shl 8) or b
                                        }
                                        val (upright, uw, uh) = rotate(rgb, w, h, rot)
                                        val gray = QuadDetector.luminance(upright)
                                        val profile = OpenCvScanner.Profile.valueOf(kindNow.value.name)
                                        val detection = OpenCvScanner.analyze(gray, uw, uh, upright, profile)
                                        val q = detection.corners
                                        val now = android.os.SystemClock.elapsedRealtime()
                                        val sm = if (q != null && last != null) FloatArray(8) { i -> last!![i] * 0.5f + q[i] * 0.5f } else q
                                        val moved = if (q == null || last == null) 1f else (0 until 8).maxOf { abs(q[it] - last!![it]) }
                                        if (q == null || moved > 0.015f) { stableSince = now; goodFrames = 0 } else goodFrames++
                                        last = sm
                                        // auto capture: steady for ~0.8 s and at least 4 analysed frames in a row
                                        val st = if (q == null) 0f else ((now - stableSince) / 800f).coerceIn(0f, 1f)
                                        val scene = detection.scene
                                        val stable = st >= 1f && goodFrames >= 4 && detection.goodQuality
                                        ContextCompat.getMainExecutor(vc).execute {
                                            if (!attached.get()) return@execute
                                            latestScene = scene
                                            quality = detection.quality
                                            frameAspect = uw.toFloat() / uh; quad = sm; steady = st
                                            if (sm != null && goodFrames >= 2 && now - lastMetered > 4_000 && pv.width > 0 && pv.height > 0) {
                                                lastMetered = now
                                                val imageWidth = minOf(pv.width.toFloat(), pv.height * frameAspect)
                                                val imageHeight = imageWidth / frameAspect
                                                val x = (pv.width - imageWidth) / 2 + (sm[0] + sm[2] + sm[4] + sm[6]) / 4 * imageWidth
                                                val y = (pv.height - imageHeight) / 2 + (sm[1] + sm[3] + sm[5] + sm[7]) / 4 * imageHeight
                                                val point = pv.meteringPointFactory.createPoint(x, y)
                                                camera.value?.cameraControl?.startFocusAndMetering(
                                                    androidx.camera.core.FocusMeteringAction.Builder(point, androidx.camera.core.FocusMeteringAction.FLAG_AF or androidx.camera.core.FocusMeteringAction.FLAG_AE).build()
                                                )
                                            }
                                            val ready = if (continuousNow.value || kindNow.value == ScanKind.CARD) pageTurn.canCapture(scene, stable, moved > 0.035f) else stable
                                            val armed = autoNow.value && ready && now > cooldown && sm != null && !capturing && !finishing
                                            val (n, fire) = countdown.update(now, armed)
                                            countdownN = n
                                            if (fire) {
                                                cooldown = now + 2600
                                                countdownN = null
                                                shootNow.value()
                                            }
                                        }
                                    } catch (_: Exception) {
                                        last = null; stableSince = 0L; goodFrames = 0
                                        ContextCompat.getMainExecutor(vc).execute {
                                            countdown.reset(); countdownN = null
                                            if (attached.get()) { quad = null; steady = 0f; latestScene = null; quality = OpenCvScanner.Quality.NO_BOUNDARY }
                                        }
                                    } finally { img.close() }
                                }
                                pv.doOnLayout {
                                    if (!attached.get()) return@doOnLayout
                                    try {
                                        val rotation = pv.display.rotation
                                        preview.targetRotation = rotation
                                        cap.targetRotation = rotation
                                        ana.targetRotation = rotation
                                        val group = androidx.camera.core.UseCaseGroup.Builder()
                                            .setViewPort(requireNotNull(pv.viewPort))
                                            .addUseCase(preview).addUseCase(cap).addUseCase(ana).build()
                                        provider.unbindAll()
                                        camera.value = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, group)
                                        capture.value = cap
                                    } catch (failure: Exception) { onNoCamera() }
                                }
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
                        drawPath(path, c.accent.copy(alpha = 0.1f))
                        drawPath(path, c.accent, style = Stroke(3.dp.toPx()))
                        pts.forEach { drawCircle(c.accent, 9.dp.toPx(), it) }
                    }
                }
                val hint = when { !capturing && pageTurn.waiting && auto -> R.string.scan_turn_page; capturing -> R.string.cam_capturing; !auto -> R.string.cam_tap; quad == null -> R.string.cam_looking; quality == OpenCvScanner.Quality.DARK -> R.string.cam_dark; quality == OpenCvScanner.Quality.BRIGHT -> R.string.cam_bright; quality == OpenCvScanner.Quality.BLURRED -> R.string.cam_blurred; auto -> R.string.cam_hold; else -> R.string.cam_tap }
                val shownCount = countdownN?.takeIf { auto && !capturing }
                if (shownCount != null) Box(Modifier.align(Alignment.Center).size(120.dp).background(Color(0xAA000000), androidx.compose.foundation.shape.CircleShape)
                    .border(3.dp, c.accent, androidx.compose.foundation.shape.CircleShape).semantics { contentDescription = shownCount.toString() }
                    .testTag("scan_countdown"), contentAlignment = Alignment.Center) {
                    Text(shownCount.toString(), color = c.accent, fontSize = 64.sp, fontWeight = FontWeight.Bold)
                } else Text(stringResource(hint), color = Color.White, fontSize = 15.sp,
                    modifier = Modifier.align(Alignment.Center).background(Color(0x99000000), RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 10.dp))
            }
            // modes
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 10.dp, horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                listOf(ScanKind.WHITEBOARD to R.string.scan_kind_whiteboard, ScanKind.BOOK to R.string.scan_kind_book, ScanKind.DOCUMENT to R.string.scan_kind_doc,
                    ScanKind.CARD to R.string.scan_kind_card, ScanKind.BUSINESS to R.string.scan_kind_business).forEach { (k, l) ->
                    Text(stringResource(l), color = if (k == kind) c.accent else Color.White, fontSize = 16.sp, fontWeight = if (k == kind) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.clickable(role = Role.Button, enabled = !cardBack && !capturing && !finishing) { onKind(k) }.sizeIn(minWidth = 48.dp, minHeight = 48.dp).wrapContentSize().padding(4.dp))
                }
            }
            Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onGallery, enabled = !cardBack && !capturing && !finishing) { Icon(Icons.Outlined.PhotoLibrary, stringResource(R.string.gallery), tint = Color.White, modifier = Modifier.size(30.dp)) }
                // shutter with the "steady" progress ring for auto capture
                val shutterLabel = stringResource(R.string.nav_scan)
                Box(Modifier.size(78.dp).semantics { contentDescription = shutterLabel }.clickable(role = Role.Button, enabled = !capturing && !finishing) { shoot(true) }.testTag("shutter"), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(Color.White, size.minDimension / 2 - 3.dp.toPx(), style = Stroke(4.dp.toPx()))
                        drawCircle(Color(0xFFDDDDDD), size.minDimension / 2 - 10.dp.toPx())
                        if (auto && steady > 0f) drawArc(c.accent, -90f, 360f * steady, false, style = Stroke(5.dp.toPx()))
                    }
                }
                Box(Modifier.size(56.dp).clickable(enabled = pages > 0 || capturing) { finish() }.border(1.dp, Color.White, RoundedCornerShape(6.dp)).testTag("cam_pages"), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.done), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
