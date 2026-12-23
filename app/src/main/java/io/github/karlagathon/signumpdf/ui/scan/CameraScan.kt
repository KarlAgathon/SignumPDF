package io.github.karlagathon.signumpdf.ui.scan

import io.github.karlagathon.signumpdf.scan.LiveHints152
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clip
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.material.icons.outlined.PhotoCamera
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashAuto
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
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

/** beta.26 (Settings → Scanner): shutter sound and a short vibration when a page is taken */
private val shutterSound by lazy { runCatching { android.media.MediaActionSound().apply { load(android.media.MediaActionSound.SHUTTER_CLICK) } }.getOrNull() }
internal fun captureFeedback(ctx: android.content.Context) {
    // a phone set to silent or vibrate stays silent (MediaActionSound itself ignores the ringer on many phones)
    val ringerNormal = runCatching {
        (ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager).ringerMode == android.media.AudioManager.RINGER_MODE_NORMAL
    }.getOrDefault(true)
    if (Prefs.scanSound && ringerNormal) runCatching { shutterSound?.play(android.media.MediaActionSound.SHUTTER_CLICK) }
    if (Prefs.scanVibrate) runCatching {
        val v = if (android.os.Build.VERSION.SDK_INT >= 31)
            ctx.getSystemService(android.os.VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") ctx.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
        if (v?.hasVibrator() == true) {
            if (android.os.Build.VERSION.SDK_INT >= 26) v.vibrate(android.os.VibrationEffect.createOneShot(35, 120))
            else @Suppress("DEPRECATION") v.vibrate(35)
        }
    }
}

internal data class CaptureOutline(val corners: FloatArray, val aspect: Float, val kind: ScanKind, val time: Long)

/** beta.22 (owner: "zoom by itself like Adobe"): automatic card zoom is back; the card must still fill 55 % of the
 * (zoomed) frame, so the phone is also brought a little closer and the sensor delivers real detail */
private const val DIGITAL_CARD_ZOOM = true

/**
 * Signum's own scanner camera: live page-edge detection, auto capture when the picture is steady, modes
 * (whiteboard, book, document, ID card, business card), flash, gallery and a running page count.
 */
@Composable
internal fun CameraScan(
    kind: ScanKind,
    onKind: (ScanKind) -> Unit,
    pages: Int,
    cardBack: Boolean,
    continuous: Boolean,
    /** The staged picture, capture flags and the session model used for independent photo analysis. */
    onShot: suspend (File, ScanKind, Boolean, Boolean, io.github.karlagathon.signumpdf.scan.FairScanModel, CaptureOutline?) -> Boolean,
    onGallery: () -> Unit,
    onClose: () -> Unit,
    onNoCamera: () -> Unit,
    /** 1.2.7: ID card without a back side to scan */
    onSkipBack: () -> Unit = {},
    /** 1.5.2: a small picture of the front already taken (shown beside "turn the card over"; display only) */
    front152: android.graphics.Bitmap? = null,
    /** 1.5.8: a tap on the name above opens the choice of what is scanned */
    mayPick158: Boolean = false,
    onPickKind: () -> Unit = {},
    /** 1.6.0: the picture just taken is being looked at: nothing is taken behind it; [again160] counts pictures taken again */
    hold160: Boolean = false,
    again160: Int = 0,
    onSoft160: (Boolean) -> Unit = {},
) {
    val ctx = LocalContext.current
    val c = LocalSignum.current
    val owner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok; if (!ok) onNoCamera() }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }

    var trustedOutline by remember { mutableStateOf<CaptureOutline?>(null) }
    var quad by remember { mutableStateOf<FloatArray?>(null) }
    var frameAspect by remember { mutableFloatStateOf(3f / 4f) }
    var quality by remember { mutableStateOf(OpenCvScanner.Quality.NO_BOUNDARY) }
    var steady by remember { mutableFloatStateOf(0f) }
    var auto by remember { mutableStateOf(Prefs.scanAutoCapture) }
    var torch by remember { mutableStateOf(false) }
    val torchNow = rememberUpdatedState(torch)
    var capturing by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val attached = remember { java.util.concurrent.atomic.AtomicBoolean(true) }
    val accepted = rememberUpdatedState(onShot)
    val closeNow = rememberUpdatedState(onClose)
    var captureJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun exitCamera() {
        if (!attached.compareAndSet(true, false)) return
        captureJob?.cancel()
        closeNow.value()
    }
    fun finish() {
        finishing = true
        if (!capturing) exitCamera()
    }
    BackHandler { exitCamera() }
    val kindNow = rememberUpdatedState(kind)
    val autoNow = rememberUpdatedState(auto)
    val continuousNow = rememberUpdatedState(continuous)
    val capture = remember { mutableStateOf<ImageCapture?>(null) }
    val camera = remember { mutableStateOf<Camera?>(null) }
    val boundCamera = camera.value
    var flashMode by remember { mutableIntStateOf(Prefs.scanFlashMode) }
    val flashModeNow = rememberUpdatedState(flashMode)
    LaunchedEffect(boundCamera, flashMode) {
        boundCamera?.takeIf { it.cameraInfo.hasFlashUnit() }?.let { active ->
            if (android.os.Build.VERSION.SDK_INT >= 35) clearTorchStrength(active)
            active.cameraControl.enableTorch(flashMode == 1)
        }
    }
    DisposableEffect(boundCamera, owner) {
        val state = boundCamera?.cameraInfo?.torchState
        val observer = androidx.lifecycle.Observer<Int> { torch = it == androidx.camera.core.TorchState.ON }
        torch = false
        state?.observe(owner, observer)
        onDispose { state?.removeObserver(observer) }
    }
    val exec = remember { Executors.newSingleThreadExecutor() }
    val fairScan = remember { io.github.karlagathon.signumpdf.scan.FairScanModel(ctx.applicationContext) }
    LaunchedEffect(Unit) {
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            io.github.karlagathon.signumpdf.scan.FairScanModel.prepare(ctx.applicationContext)
            io.github.karlagathon.signumpdf.scan.DocAlignerModel.prepare(ctx.applicationContext)
            // 1.4.6 item 7: LEAN (1.8 MB) is ready before the first frame
            if (io.github.karlagathon.signumpdf.data.Prefs.atlasDetectors) io.github.karlagathon.signumpdf.scan.Atlas146.Lean.prepare(ctx.applicationContext)
        }
    }
    val providerRef = remember { mutableStateOf<ProcessCameraProvider?>(null) }
    // the camera and the edge analysis stop as soon as this screen closes (preview, review, app in background)
    DisposableEffect(Unit) { onDispose { attached.set(false); runCatching { providerRef.value?.unbindAll() }; exec.execute { fairScan.close() }; exec.shutdown() } }

    val pageTurn = remember { PageTurnCapture() }
    val rejectedTurn = remember { PageTurnCapture() }
    var autoPaused by remember { mutableStateOf(false) }
    fun clearAutoPause() {
        autoPaused = false
        rejectedTurn.retry()
    }
    fun pauseAuto(scene: IntArray?) {
        autoPaused = true
        rejectedTurn.retry()
        if (scene != null && scene.isNotEmpty()) rejectedTurn.captured(scene)
    }

    var nextPageInView by remember { mutableStateOf(false) }
    var duplicatePage by remember { mutableStateOf(0) }
    // 15.12.2026 (owner, vs Adobe Scan: "Signum okine prebrzo, prije nego uhvati uglove"): the outline must hold
    // still a little longer (~0.6 s, 4 frames) and within a tighter shift before the automatic shot
    val docGate = remember { io.github.karlagathon.signumpdf.scan.SteadyGate(
        tolerance = minOf(Prefs.scanShakeTolerance, 0.03f), holdMs = 600L, minFrames = 4) }
    val continuousGate = remember { io.github.karlagathon.signumpdf.scan.SteadyGate(.022f, 650L, 4) }
    val idGate = remember { io.github.karlagathon.signumpdf.scan.SteadyGate(.022f, 550L, 3) }
    fun gateFor(k: ScanKind) = if (k.idDocument) idGate else if (continuousNow.value && !Prefs.scanShakeTolerant) continuousGate else docGate
    var searchingSince by remember { mutableStateOf(0L) }
    // 1.3.7 beta.2 (owner 14.12.2026, scan speed): time since the outline became steady, and "card too small"
    var steadySince by remember { mutableStateOf(0L) }
    var cardTooSmall by remember { mutableStateOf(false) }
    // 1.5.2: display-only signs in the live picture of a document or passport (never an ID card)
    var live152 by remember { mutableStateOf(LiveHints152.Result()) }
    LaunchedEffect(kind) { live152 = LiveHints152.Result() }
    var latestScene by remember { mutableStateOf<IntArray?>(null) }
    // 1.2.8: fingerprint of the card's front — the back must look different
    var frontScene by remember { mutableStateOf<IntArray?>(null) }
    var backLooksDifferent by remember { mutableStateOf(false) }
    // 1.2.10 build 29: the back side, decided on the rectified card (see CardSides)
    val rearGate = remember { io.github.karlagathon.signumpdf.scan.RearSideGate(needFrames = if (Prefs.careful160(kind == ScanKind.PASSPORT)) 4 else 2) }
    var rearState by remember { mutableStateOf(io.github.karlagathon.signumpdf.scan.RearSideGate.State.TURN_CARD) }
    val cardBackNow = rememberUpdatedState(cardBack)
    var burstShot by remember { mutableIntStateOf(0) }
    // 1.3.7 beta (Master 26, item 11 / P0-B): white outline + blue dots = candidate (quality checks running);
    // green outline + green dots = confirmed — in Auto the capture request is issued in the same transition
    var confirmed by remember { mutableStateOf(false) }
    val guide150 = remember(kind) { if (kind == ScanKind.PASSPORT) Prefs.guidePass160 else Prefs.scanGuide150 }
    var idWaitTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(kind, pages, cardBack, hold160) { idWaitTick = 0; while (kind.idDocument && !hold160) { kotlinx.coroutines.delay(1000); idWaitTick++ } }
    val manual150 = kind.idDocument && idWaitTick >= 10 && !capturing && !finishing
    var readyAt by remember { mutableStateOf(0L) }
    // 1.5.8 "Pažljivo": the gold frame fills while the card is focused; the back waits until the card was really turned
    val careful158 = Prefs.careful160(kind == ScanKind.PASSPORT)
    var focusing158 by remember { mutableStateOf(false) }
    var focusPart158 by remember { mutableFloatStateOf(0f) }
    var frontDone158 by remember { mutableStateOf(0L) }
    var turned158 by remember { mutableStateOf(false) }
    val hold160Now = rememberUpdatedState(hold160)
    // the same side is taken once more: it must not count as "already scanned"
    LaunchedEffect(again160) { if (again160 > 0) { pageTurn.forget(); if (!cardBack) frontScene = null; rearGate.reset(); rearState = rearGate.state; backLooksDifferent = false } }
    DisposableEffect(owner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {

                docGate.reset()
                continuousGate.reset()
                idGate.reset()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    var capturedFlash by remember { mutableStateOf(0L) }
    LaunchedEffect(capturedFlash) {
        if (capturedFlash != 0L) {
            kotlinx.coroutines.delay(1000)
            capturedFlash = 0L
        }
    }
    var darkSince by remember { mutableStateOf(0L) }
    var cameraMoving by remember { mutableStateOf(false) }
    var focusPoint by remember { mutableStateOf<androidx.camera.core.MeteringPoint?>(null) }

    fun takeOne(cap: ImageCapture, into: File, done: (Boolean) -> Unit) {
        cap.takePicture(ImageCapture.OutputFileOptions.Builder(into).build(), ContextCompat.getMainExecutor(ctx), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) { done(true) }
            override fun onError(exception: ImageCaptureException) { into.delete(); done(false) }
        })
    }

    var wanted160 by remember { mutableStateOf(false) }
    val again160Now = remember { mutableStateOf({}) }
    fun shoot(manual: Boolean) {
        val cap = capture.value ?: return
        // 1.6.0 (owner 23.12.2026): the gold button takes a picture every time, also with "takes by itself" on. While the camera is just
        // busy with its own attempt the touch is remembered: that picture then counts as taken by hand, and when it is thrown away the next one comes at once
        if (capturing) { if (manual) wanted160 = true; Diagnostics.scanEvent(Diagnostics.ScanEvent.DUPLICATE_REQUEST_BLOCKED); return }
        if (finishing || !attached.get() || (!manual && autoPaused)) return
        capturing = true; wanted160 = false

        Diagnostics.scanEvent(if (manual) Diagnostics.ScanEvent.MANUAL_ATTEMPT else Diagnostics.ScanEvent.AUTOMATIC_ATTEMPT)
        Diagnostics.scanEvent(Diagnostics.ScanEvent.QUEUE_ONE)
        var capturedScene = latestScene
        var capturedCorners = quad
        val shotKind = kindNow.value
        fun outlineNow() = trustedOutline?.takeIf {
            it.kind == shotKind && android.os.SystemClock.elapsedRealtime() - it.time <= 500L
        }
        var liveOutline = outlineNow()
        val careful = careful158 && !manual && shotKind.idDocument
        val dir = File(ctx.cacheDir, "camera").apply { mkdirs() }
        val shots = mutableListOf<File>()
        val pendingFiles = mutableListOf<File>()
        var byHand = manual; var took = false
        fun hand() { if (wanted160) { byHand = true; wanted160 = false } }
        captureJob = scope.launch {
            try {
                if (careful) {
                    // focus on the card, wait for a sharp live picture (at most ~1 s), then take it
                    focusing158 = true; focusPart158 = 0f
                    val began = android.os.SystemClock.elapsedRealtime(); val start = capturedCorners
                    var focused = false
                    val focus = focusPoint?.let { pt -> runCatching {
                        camera.value?.cameraControl?.startFocusAndMetering(androidx.camera.core.FocusMeteringAction.Builder(pt, androidx.camera.core.FocusMeteringAction.FLAG_AF)
                            .setAutoCancelDuration(4, java.util.concurrent.TimeUnit.SECONDS).build()) }.getOrNull() }
                    if (focus == null) focused = true else focus.addListener({ focused = true }, ContextCompat.getMainExecutor(ctx))
                    var go = io.github.karlagathon.signumpdf.scan.CarefulCard158.Wait.AGAIN
                    while (go == io.github.karlagathon.signumpdf.scan.CarefulCard158.Wait.AGAIN) {
                        kotlinx.coroutines.delay(50)
                        val since = android.os.SystemClock.elapsedRealtime() - began
                        focusPart158 = (since / 900f).coerceAtMost(.96f)
                        go = io.github.karlagathon.signumpdf.scan.CarefulCard158.next(since, (focused && since >= 250) || since >= io.github.karlagathon.signumpdf.scan.CarefulCard158.FOCUS,
                            quality != OpenCvScanner.Quality.BLURRED, quad != null, io.github.karlagathon.signumpdf.scan.CarefulCard158.moved(start, quad))
                        hand(); if (byHand) go = io.github.karlagathon.signumpdf.scan.CarefulCard158.Wait.TAKE
                        if (!attached.get() || finishing) go = io.github.karlagathon.signumpdf.scan.CarefulCard158.Wait.STOP
                    }
                    Diagnostics.mark(if (go == io.github.karlagathon.signumpdf.scan.CarefulCard158.Wait.TAKE) "CARD_CAREFUL_TAKE" else "CARD_CAREFUL_MOVED")
                    if (go == io.github.karlagathon.signumpdf.scan.CarefulCard158.Wait.STOP) return@launch
                    focusPart158 = 1f
                    capturedScene = latestScene ?: capturedScene; capturedCorners = quad ?: capturedCorners; liveOutline = outlineNow() ?: quad?.let { CaptureOutline(it.copyOf(), frameAspect, shotKind, android.os.SystemClock.elapsedRealtime()) } ?: liveOutline
                }
                // 1.2.10: as in 1.2.4, no extra focus wait (continuous autofocus on the page is kept)
                if (BURST > 1) focusPoint?.let { pt ->
                    runCatching {
                        val f = camera.value?.cameraControl?.startFocusAndMetering(
                            androidx.camera.core.FocusMeteringAction.Builder(pt, androidx.camera.core.FocusMeteringAction.FLAG_AF).build())
                        if (f != null) kotlinx.coroutines.withTimeoutOrNull(700) {
                            kotlinx.coroutines.suspendCancellableCoroutine<Unit> { k -> f.addListener({ if (k.isActive) k.resumeWith(Result.success(Unit)) }, ContextCompat.getMainExecutor(ctx)) }
                        }
                    }
                }
                // 1.12 optional HDR: three shots at −1 / 0 / +1 EV, merged from real pixels only (HdrMerge)
                val exposure = camera.value?.cameraInfo?.exposureState
                val hdr = io.github.karlagathon.signumpdf.data.Prefs.scanHdr && exposure?.isExposureCompensationSupported == true
                val evSteps = if (hdr) {
                    val step = exposure!!.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: 1f
                    val k = kotlin.math.round(1f / step).toInt().coerceIn(1, exposure.exposureCompensationRange.upper)
                    listOf(-k.coerceAtMost(-exposure.exposureCompensationRange.lower), 0, k)
                } else emptyList()
                val count = if (hdr) 3 else BURST
                for (i in 0 until count) {
                    if (!attached.get() || finishing && shots.isNotEmpty()) break
                    if (hdr) runCatching {
                        val fut = camera.value?.cameraControl?.setExposureCompensationIndex(evSteps[i])
                        if (fut != null) kotlinx.coroutines.withTimeoutOrNull(800) {
                            kotlinx.coroutines.suspendCancellableCoroutine<Unit> { k -> fut.addListener({ if (k.isActive) k.resumeWith(Result.success(Unit)) }, ContextCompat.getMainExecutor(ctx)) }
                        }
                        kotlinx.coroutines.delay(180)
                    }
                    burstShot = i + 1
                    val f = File(dir, "cx_${System.nanoTime()}_$i.jpg")
                    pendingFiles += f
                    if (i == 0 && !manual && readyAt != 0L) {
                        // ready-to-request latency (no images, only the number)
                        val ms = android.os.SystemClock.elapsedRealtime() - readyAt
                        Diagnostics.captureLatency(ms)
                        android.util.Log.v("SignumCapture", "readyToRequestMs=$ms")
                    }
                    val ok = kotlinx.coroutines.suspendCancellableCoroutine<Boolean> { k ->
                        takeOne(cap, f) { saved ->
                            if (k.isActive && attached.get()) k.resumeWith(Result.success(saved))
                            else f.delete()
                        }
                    }
                    if (ok) shots += f
                }
                if (hdr) runCatching { camera.value?.cameraControl?.setExposureCompensationIndex(0) }
                if (hdr && shots.size == 3) {
                    val merged = File(dir, "hdr_${System.nanoTime()}.jpg")
                    pendingFiles += merged
                    val ok = withContext(kotlinx.coroutines.Dispatchers.Default) { io.github.karlagathon.signumpdf.scan.HdrMerge.merge(shots, merged) }
                    Diagnostics.mark(if (ok) "HDR_MERGED" else "HDR_KEPT_MIDDLE")
                    val keep = if (ok) merged else shots[1]
                    shots.clear(); shots += keep
                }
                burstShot = 0
                if (shots.isEmpty()) {
                    if (!manual && kindNow.value == shotKind) pauseAuto(capturedScene)
                    App.toast(App.str(R.string.camera_failed))
                    return@launch
                }
                if (!attached.get()) return@launch
                var scores = withContext(kotlinx.coroutines.Dispatchers.Default) { shots.map { sharpnessOf(it) } }
                // 1.5.8 "Pažljivo": a soft picture is taken once more; the sharper one stays, never the softer one
                // 1.5.9 (owner's report: the hand still moved, the lower half was blurred): the same for a paper that was taken by itself
                val soft159 = if (careful) io.github.karlagathon.signumpdf.scan.CarefulCard158.SOFT else if (!manual && shotKind == ScanKind.DOCUMENT) io.github.karlagathon.signumpdf.scan.Sharpness.SOFT * 1.5 else 0.0
                hand()
                if (!byHand && !hdr && shots.size == 1 && scores[0] < soft159 && !finishing &&
                    io.github.karlagathon.signumpdf.scan.CarefulCard158.moved(capturedCorners, quad) <= io.github.karlagathon.signumpdf.scan.CarefulCard158.MOVED) {
                    val f = File(dir, "cx_${System.nanoTime()}_again.jpg"); pendingFiles += f
                    val ok = kotlinx.coroutines.suspendCancellableCoroutine<Boolean> { k -> takeOne(cap, f) { saved -> if (k.isActive && attached.get()) k.resumeWith(Result.success(saved)) else f.delete() } }
                    val second = if (ok) withContext(kotlinx.coroutines.Dispatchers.Default) { sharpnessOf(f) } else 0.0
                    val scene = latestScene; val before = capturedScene
                    val same = scene == null || before == null || scene.size != before.size || (if (careful) io.github.karlagathon.signumpdf.scan.CardSides.similarity(scene, before) > io.github.karlagathon.signumpdf.scan.CardSides.SAME_ABOVE else (PageTurnCapture.correlation(scene, before) ?: 1.0) > .8)
                    val better = ok && io.github.karlagathon.signumpdf.scan.CarefulCard158.better(scores[0], second, same)
                    Diagnostics.mark(if (careful) { if (better) "CARD_SECOND_SHARPER" else "CARD_FIRST_KEPT" } else if (better) "PAGE_SECOND_SHARPER" else "PAGE_FIRST_KEPT")
                    if (better) { shots.clear(); shots += f; scores = listOf(second) }
                    if (!attached.get()) return@launch
                }
                val best = shots[io.github.karlagathon.signumpdf.scan.Sharpness.best(scores)]
                val blurry = scores.max() < io.github.karlagathon.signumpdf.scan.Sharpness.SOFT
                val wasBack = cardBackNow.value
                onSoft160(scores.max() < if (careful) io.github.karlagathon.signumpdf.scan.CarefulCard158.SOFT else io.github.karlagathon.signumpdf.scan.Sharpness.SOFT)
                hand()
                if (accepted.value(best, shotKind, byHand, blurry, fairScan, liveOutline)) {
                    took = true
                    clearAutoPause()
                    capturedFlash = android.os.SystemClock.elapsedRealtime()
                    captureFeedback(ctx)
                    if (shotKind.idDocument && !wasBack) { frontScene = capturedScene; backLooksDifferent = false
                        frontDone158 = android.os.SystemClock.elapsedRealtime(); turned158 = false }
                    if (shotKind.idDocument) { rearGate.reset(); rearState = rearGate.state }
                    if (shotKind.idDocument && wasBack) Diagnostics.scanEvent(Diagnostics.ScanEvent.REAR_CAPTURED)
                    capturedScene?.let {
                        pageTurn.captured(it, capturedCorners)
                        nextPageInView = false
                        Diagnostics.scanEvent(Diagnostics.ScanEvent.DUPLICATE_WAIT)
                    }
                } else if (!byHand && !wanted160 && attached.get() && kindNow.value == shotKind) {
                    pauseAuto(capturedScene)
                }
            } finally {
                pendingFiles.forEach { it.delete() }
                burstShot = 0
                focusing158 = false; focusPart158 = 0f
                capturing = false
                confirmed = false
                readyAt = 0L
                steady = 0f
                gateFor(shotKind).reset(keepTime = true)
                if (finishing) exitCamera()
                else if (wanted160 && !took && attached.get()) again160Now.value()
                wanted160 = wanted160 && capturing
            }
        }
    }
    val shootNow = rememberUpdatedState<() -> Unit> { shoot(false) }
    androidx.compose.runtime.SideEffect { again160Now.value = { shoot(true) } }

    // 1.3.7 beta.12 (owner 14.12.2026, landscape bug): in landscape the preview fills the left side and the
    // controls stand in a column on the right (redesign 1.7: "controls move to the sides"); portrait is unchanged.
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE
    io.github.karlagathon.signumpdf.ui.components.LowBars158()
    val mayPick = mayPick158 && !cardBack && !capturing && !finishing
    val pickKind = { if (attached.compareAndSet(true, false)) { captureJob?.cancel(); onPickKind() } }
    val turnAuto = { clearAutoPause(); auto = !auto; Prefs.scanAutoCapture = auto }
    val nextFlash = { flashMode = (flashMode + 1) % 3; Prefs.scanFlashMode = flashMode }
    val hasFlash = boundCamera?.cameraInfo?.hasFlashUnit() == true
    val previewArea: @Composable (Modifier) -> Unit = { previewModifier ->
            Box(previewModifier) {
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
                                // 15.12.2026: "Fast shutter" trades the phone's multi-frame processing for speed
                                val fast = io.github.karlagathon.signumpdf.data.Prefs.scanFast
                                val cap = ImageCapture.Builder().setCaptureMode(if (fast) ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY else ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                                    .setJpegQuality(if (fast) 95 else 100).setResolutionSelector(captureResolution).build()
                                val ana = ImageAnalysis.Builder()
                                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                                    .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                                        .setResolutionStrategy(ResolutionStrategy(Size(960, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build())
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                                var cooldown = 0L
                                var lastRun = 0L
                                var lastInference = 0L
                                var lastYolo = 0L
                                var lastAligner = 0L
                                var lastLean = 0L
                                var leanCorners: FloatArray? = null
                                var leanRotation = -1
                                var leanSeen = false
                                // 1.5.9: the outline that really lies on the edges of the paper, kept while the finders change their minds
                                val pick159 = io.github.karlagathon.signumpdf.scan.OutlinePick159()
                                var leanAt159 = 0L
                                var said159 = false
                                var alignerCorners: FloatArray? = null
                                var alignerAt = 0L
                                var alignerRotation = -1
                                var autoTorchStarted = 0L
                                var autoTorchSuppressed = false
                                var yoloBox: io.github.karlagathon.signumpdf.scan.YoloDocumentModel.Region? = null
                                var yoloRotation = -1
                                var missingFrames = 0
                                // beta.27 (owner 14.12.2026): while the phone is being moved quickly the user is still aiming —
                                // no search, no outline; the search starts once the picture is calm for two frames
                                var motionThumb: IntArray? = null
                                var calmFrames = 0
                                var noiseFloor = 0.0
                                var movingSince = 0L
                                var movingNow = false
                                var cameraMovingSeen = false
                                var liveWidenSeen = false
                                var lastHint152 = 0L
                                val calmHint152 = LiveHints152.Calm(LiveHints152.Hint.NONE)
                                val calmFormat152 = LiveHints152.Calm(false)
                                val calmMrz152 = LiveHints152.Calm(false, need = 2)
                                var recentMask: ByteArray? = null
                                var maskRotation = -1
                                var lastMetered = 0L
                                var cardZoomApplied = false
                                var meteredOutline: FloatArray? = null
                                var lastKind: ScanKind? = null
                                var lastReason = ""
                                var lastReasonAt = 0L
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
                                        run {
                                            // 15.12.2026 fix (owner: "jasno se vidi a i dalje ne može"): the single-pixel thumbnail
                                            // saw wood grain and low-light noise as movement and never calmed down. Now: each cell is
                                            // the average of 16 points, a change of the whole picture's brightness (exposure) is taken
                                            // out, the limits follow the noise of this scene, and the hold never lasts over 1 s
                                            val tw = 40; val th = 30
                                            val thumb = IntArray(tw * th) { i ->
                                                val cx0 = (i % tw) * uw / tw; val cy0 = (i / tw) * uh / th
                                                val cw = (uw / tw).coerceAtLeast(1); val ch = (uh / th).coerceAtLeast(1)
                                                var sum = 0
                                                for (sy in 0 until 4) for (sx in 0 until 4) {
                                                    val x = (cx0 + (sx * 2 + 1) * cw / 8).coerceIn(0, uw - 1)
                                                    val y = (cy0 + (sy * 2 + 1) * ch / 8).coerceIn(0, uh - 1)
                                                    sum += gray[y * uw + x]
                                                }
                                                sum / 16
                                            }
                                            val before = motionThumb
                                            motionThumb = thumb
                                            val diff = if (before == null || before.size != thumb.size) 0.0 else {
                                                val shift = (thumb.sum() - before.sum()).toDouble() / thumb.size
                                                thumb.indices.sumOf { kotlin.math.abs(thumb[it] - before[it] - shift) } / thumb.size
                                            }
                                            if (diff < maxOf(14.0, noiseFloor * 3.0)) noiseFloor = (if (noiseFloor <= 0.0) diff else noiseFloor * 0.85 + diff * 0.15).coerceAtMost(12.0)
                                            val moveLimit = maxOf(14.0, noiseFloor * 3.0)
                                            val calmLimit = maxOf(7.0, noiseFloor * 1.8 + 2.0)
                                            if (diff > moveLimit) { if (!movingNow) movingSince = now0; movingNow = true; calmFrames = 0 }
                                            else if (diff < calmLimit) { calmFrames++; if (calmFrames >= 2) movingNow = false }
                                            if (movingNow && now0 - movingSince > 1000) movingNow = false
                                        }
                                        if (movingNow) {
                                            pick159.reset()
                                            if (!cameraMovingSeen) { cameraMovingSeen = true; Diagnostics.scanEvent(Diagnostics.ScanEvent.CAMERA_MOVING_HOLD) }
                                            ContextCompat.getMainExecutor(vc).execute {
                                                if (!attached.get()) return@execute
                                                cameraMoving = true
                                                quad = null; steady = 0f; trustedOutline = null; confirmed = false
                                                gateFor(kindNow.value).reset()
                                            }
                                            return@setAnalyzer
                                        }
                                        cameraMovingSeen = false
                                        ContextCompat.getMainExecutor(vc).execute { cameraMoving = false }
                                        val frameKind = kindNow.value
                                        val profile = OpenCvScanner.Profile.valueOf(frameKind.name)
                                        if (rot != maskRotation || now0 - lastInference >= 400) {
                                            recentMask = fairScan.mask(upright, uw, uh)
                                            lastInference = now0
                                            maskRotation = rot
                                        }
                                        val checkGlare = torchNow.value
                                        val full = OpenCvScanner.analyze(gray, uw, uh, upright, profile, recentMask, checkGlare)
                                        // 1.4.6 item 7 (owner 21.12.2026): DocCornerNet LEAN first for paper documents (~8 ms);
                                        // when it is not sure, everything below decides exactly as in 1.4.5. Never for ID cards.
                                        if (frameKind == ScanKind.DOCUMENT && io.github.karlagathon.signumpdf.data.Prefs.atlasDetectors && now0 - lastLean >= 90) {
                                            lastLean = now0
                                            val frame = android.graphics.Bitmap.createBitmap(
                                                IntArray(upright.size) { upright[it] or (0xff shl 24) }, uw, uh, android.graphics.Bitmap.Config.ARGB_8888)
                                            leanCorners = try { io.github.karlagathon.signumpdf.scan.Atlas146.Lean.detect(vc.applicationContext, frame)?.corners } finally { frame.recycle() }
                                            leanRotation = rot
                                            if (leanCorners != null && !leanSeen) { leanSeen = true; Diagnostics.mark("LEAN_LIVE_USED") }
                                            if (leanCorners == null && leanSeen) { leanSeen = false; Diagnostics.mark("LEAN_LIVE_FALLBACK") }
                                        } else if (frameKind != ScanKind.DOCUMENT) leanCorners = null
                                        // 1.5.9: LEAN is not sure, or its outline does not lie on edges: the other finder is asked as well
                                        if (leanCorners != null) leanAt159 = now0
                                        val doubt159 = frameKind == ScanKind.DOCUMENT && (leanCorners?.let { io.github.karlagathon.signumpdf.scan.OutlinePick159.support(gray, uw, uh, it) < .35f } ?: (now0 - leanAt159 < 2_000))
                                        missingFrames = if (full.corners == null || full.ambiguous || full.reviewOuterBoundary) missingFrames + 1 else 0
                                        if (missingFrames == 0 || yoloRotation != rot) yoloBox = null
                                        if (missingFrames >= 2 && now0 - lastYolo >= 1800) {
                                            lastYolo = now0
                                            yoloRotation = rot
                                            val frame = android.graphics.Bitmap.createBitmap(
                                                IntArray(upright.size) { upright[it] or (0xff shl 24) },
                                                uw, uh, android.graphics.Bitmap.Config.ARGB_8888
                                            )
                                            try {
                                                yoloBox = io.github.karlagathon.signumpdf.scan.YoloDocumentModel.region(vc.applicationContext, frame)
                                            } finally { frame.recycle() }
                                        }
                                        // beta.23: DocAligner (corner heatmaps) when the edge finder has no clear page — it finds
                                        // pages and cards on carpet, in dim light and on similar backgrounds (owner photos)
                                        // beta.27 (owner 14.12.2026, white form on a white wall): the edge finder locked onto the
                                        // table inside the page. DocAligner also runs (less often) when the edge finder is sure,
                                        // and wins when it sees a clearly larger page around that outline.
                                        if (((missingFrames >= 1 || doubt159) && now0 - lastAligner >= 300) || (missingFrames == 0 && now0 - lastAligner >= 600)) {
                                            lastAligner = now0
                                            val frame = android.graphics.Bitmap.createBitmap(
                                                IntArray(upright.size) { upright[it] or (0xff shl 24) }, uw, uh, android.graphics.Bitmap.Config.ARGB_8888)
                                            val found = try { io.github.karlagathon.signumpdf.scan.DocAlignerModel.detect(vc.applicationContext, frame) } finally { frame.recycle() }
                                            if (found != null && found.confidence >= .5f && io.github.karlagathon.signumpdf.scan.CropGeometry.valid(found.corners) &&
                                                io.github.karlagathon.signumpdf.scan.CropDecision.area(found.corners) > .02f) {
                                                alignerCorners = found.corners; alignerAt = now0; alignerRotation = rot
                                                if (missingFrames > 0) Diagnostics.scanEvent(Diagnostics.ScanEvent.DOCALIGNER_LIVE_USED)
                                                else if (full.corners?.let { io.github.karlagathon.signumpdf.scan.CropGeometry.enclosesLarger(found.corners, it) } == true)
                                                    Diagnostics.scanEvent(Diagnostics.ScanEvent.DOCALIGNER_LIVE_OVER_INNER)
                                            } else alignerCorners = null
                                        }
                                        if (missingFrames == 0 && !doubt159) alignerCorners = alignerCorners?.takeIf { outer ->
                                            full.corners?.let { inner -> io.github.karlagathon.signumpdf.scan.CropGeometry.enclosesLarger(outer, inner) } == true
                                        }
                                        val aligned = alignerCorners?.takeIf { alignerRotation == rot && now0 - alignerAt < 700 }?.let { q ->
                                            full.copy(corners = q, ambiguous = false, reviewOuterBoundary = false,
                                                quality = if (full.quality == OpenCvScanner.Quality.NO_BOUNDARY) OpenCvScanner.Quality.READY else full.quality,
                                                scene = full.scene ?: OpenCvScanner.sceneOf(gray, uw, uh, q))
                                        }
                                        val leanFull = leanCorners?.takeIf { leanRotation == rot }?.let { q ->
                                            full.copy(corners = q, ambiguous = false, reviewOuterBoundary = false,
                                                quality = if (full.quality == OpenCvScanner.Quality.NO_BOUNDARY) OpenCvScanner.Quality.READY else full.quality,
                                                scene = full.scene ?: OpenCvScanner.sceneOf(gray, uw, uh, q))
                                        }
                                        val chosen159 = if (frameKind != ScanKind.DOCUMENT) null else pick159.pick(gray, uw, uh, listOf(leanFull?.corners, aligned?.corners, full.corners), now0)
                                        if (pick159.held && !said159) { said159 = true; Diagnostics.mark("OUTLINE_HELD") } else if (chosen159 != null && !pick159.held) said159 = false
                                        val held159 = if (chosen159 == -1) pick159.outline?.let { q -> full.copy(corners = q, ambiguous = false, reviewOuterBoundary = false,
                                            quality = if (full.quality == OpenCvScanner.Quality.NO_BOUNDARY) OpenCvScanner.Quality.READY else full.quality, scene = full.scene ?: OpenCvScanner.sceneOf(gray, uw, uh, q)) } else null
                                        // the edge finder overrules the others only with an outline that clearly lies on edges, so it is sure
                                        val edges159 = if (chosen159 == 2 && (leanFull ?: aligned) != null) full.copy(ambiguous = false, reviewOuterBoundary = false) else null
                                        val detection0 = held159 ?: edges159 ?: (if (chosen159 == 1) aligned else null) ?: leanFull ?: aligned ?: yoloBox?.takeIf { yoloRotation == rot && it.right <= uw && it.bottom <= uh }
                                            ?.let { box ->
                                                val region = IntArray(box.width * box.height) { i ->
                                                    upright[(box.top + i / box.width) * uw + box.left + i % box.width]
                                                }
                                                io.github.karlagathon.signumpdf.scan.YoloDocumentModel.refineRegion(
                                                    box, region, uw, uh, profile, fairScan, checkGlare
                                                )
                                            }?.takeIf { proposed ->
                                                val initial = full.corners
                                                val outside = proposed.corners
                                                initial == null || full.ambiguous ||
                                                    (outside != null && io.github.karlagathon.signumpdf.scan.CropGeometry.surroundsPartial(initial, outside))
                                            } ?: full
                                        // 1.4.3 (owner 16.12.2026, form with a coloured header on a sofa): a side of the
                                        // outline that runs through print is not the paper edge — it is moved out to it
                                        // 1.4.7 (owner's diagnostics 21.12.2026: LIVE_OUTLINE_PAST_PRINT 20+ times, auto capture never fired): LEAN finds
                                        // the paper edge itself — widening its corners every frame made the outline jump, so it is left as it is
                                        val widened = if (frameKind == ScanKind.DOCUMENT && !detection0.ambiguous && detection0 !== leanFull && held159 == null) detection0.corners?.let {
                                            io.github.karlagathon.signumpdf.scan.CropCheck.extendPastPrint(upright, uw, uh, it)
                                        } else null
                                        if (widened != null && !liveWidenSeen) { liveWidenSeen = true; Diagnostics.mark("LIVE_OUTLINE_PAST_PRINT") }
                                        if (widened == null) liveWidenSeen = false
                                        val detection = if (widened != null) detection0.copy(corners = widened) else detection0
                                        // 1.5.2: only shown, never part of the capture decision below; skipped for every other kind
                                        if ((frameKind == ScanKind.DOCUMENT || frameKind == ScanKind.PASSPORT) && now0 - lastHint152 >= 300) {
                                            lastHint152 = now0
                                            val hints = LiveHints152
                                            val seen = runCatching {
                                                val q8 = detection.corners?.takeIf { it.size == 8 && !detection.ambiguous }
                                                val doc = frameKind == ScanKind.DOCUMENT
                                                LiveHints152.Result(
                                                    calmHint152.feed(when {
                                                        q8 == null || !doc -> LiveHints152.Hint.NONE
                                                        hints.finger(upright, uw, uh, q8) -> LiveHints152.Hint.FINGER
                                                        hints.shadow(gray, uw, uh, q8) -> LiveHints152.Hint.SHADOW
                                                        else -> LiveHints152.Hint.NONE
                                                    }),
                                                    calmFormat152.feed(doc && q8 != null && hints.aFormat(q8, uw, uh)),
                                                    calmMrz152.feed(!doc && q8 != null && hints.mrz(gray, uw, uh, q8)))
                                            }.getOrDefault(LiveHints152.Result())
                                            ContextCompat.getMainExecutor(vc).execute { if (attached.get() && frameKind == kindNow.value) live152 = seen }
                                        }
                                        val meanLight = detection.meanLuminance ?: gray.indices.step(97)
                                            .map { gray[it] }.average()
                                        val now = android.os.SystemClock.elapsedRealtime()
                                        // 1.4.0: paper compares the text density per area (steady under hand shake); ID cards unchanged
                                        val scene = if (frameKind.idDocument) detection.scene else
                                            detection.corners?.takeIf { it.size == 8 }?.let { OpenCvScanner.layoutOf(gray, uw, uh, it) } ?: detection.scene
                                        ContextCompat.getMainExecutor(vc).execute {
                                            if (!attached.get() || frameKind != kindNow.value ||
                                                !owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) return@execute
                                            if (android.os.SystemClock.elapsedRealtime() - now > 500) return@execute
                                            val gate = gateFor(frameKind)
                                            if (lastKind != frameKind) {
                                                gate.reset()

                                                if (!frameKind.idDocument) pageTurn.retry()
                                                if (lastKind?.idDocument == true && !frameKind.idDocument && cardZoomApplied) {
                                                    camera.value?.cameraControl?.setZoomRatio(1f)
                                                    cardZoomApplied = false
                                                }
                                                lastKind = frameKind
                                            }
                                            val q = detection.corners
                                            gate.feed(q, now)
                                            val sm = gate.outline
                                            val st = if (q == null) 0f else gate.progress
                                            var adjustingZoom = false
                                            val activeCamera = camera.value
                                            val zoom = activeCamera?.cameraInfo?.zoomState?.value
                                            // beta.21 (owner ID test vs Adobe 14.12.2026: soft, little resolution): no digital zoom
                                            // any more — it made people hold the phone far away, so fewer real sensor pixels
                                            // fell on the card. Instead the card has to be big in the frame ("move closer").
                                            if (DIGITAL_CARD_ZOOM && !careful158 && !cardZoomApplied && frameKind.idDocument && autoNow.value && !capturing &&
                                                !cardBackNow.value && gate.ready && q != null && !detection.ambiguous && zoom != null) {
                                                val left = (0..3).minOf { q[it * 2] }
                                                val right = (0..3).maxOf { q[it * 2] }
                                                val top = (0..3).minOf { q[it * 2 + 1] }
                                                val bottom = (0..3).maxOf { q[it * 2 + 1] }
                                                // 1.3.7 beta.2: zoom so the card fills ~62 % of the frame width (up to 2x),
                                                // the sensor then delivers more real detail on the card (Adobe-like sharpness)
                                                val target = minOf(2f, zoom.maxZoomRatio, .70f / (right - left).coerceAtLeast(.05f))
                                                if (right - left < .45f && left > .12f && right < .88f && top > .12f && bottom < .88f &&
                                                    zoom.zoomRatio < 1.05f && target >= 1.15f) {
                                                    cardZoomApplied = true
                                                    adjustingZoom = true
                                                    gate.reset()
                                                    activeCamera?.cameraControl?.setZoomRatio(target)
                                                }
                                            }
                                            // 1.3.7 beta.2 (owner: "mora da okine čim nađe uglove"): a steady outline is enough.
                                            // Soft focus or a second, inner outline only delay the capture by ~0.45 s instead of
                                            // blocking it (the picture is checked again, and the review offers a retake).
                                            steadySince = if (gate.ready && q != null) (if (steadySince == 0L) now else steadySince) else 0L
                                            val cardWidth = q?.let { (0..3).maxOf { i -> it[i * 2] } - (0..3).minOf { i -> it[i * 2] } } ?: 1f
                                            val tooSmall = frameKind.idDocument && q != null && cardWidth < .55f
                                            // beta.12 (owner screenshot 14.12.2026: an outline on the table, no card): an ID
                                            // card / passport outline must have the document's shape before it can be captured
                                            val wrongShape = (frameKind.idDocument || frameKind == ScanKind.DOCUMENT) && q != null && run {
                                                fun d(a: Int, b: Int) = kotlin.math.hypot(((q[a * 2] - q[b * 2]) * uw).toDouble(), ((q[a * 2 + 1] - q[b * 2 + 1]) * uh).toDouble())
                                                val wq = (d(0, 1) + d(3, 2)) / 2; val hq = (d(0, 3) + d(1, 2)) / 2
                                                val ratio = maxOf(wq, hq) / minOf(wq, hq).coerceAtLeast(1.0)
                                                // beta.16 (owner Zeitnachweis 14.12.2026): the white header band of a coloured form was
                                                // auto-captured as an extra "page" (6 : 1). A document page is never longer than ~2.2 : 1.
                                                if (frameKind == ScanKind.DOCUMENT) return@run ratio > 2.2
                                                val want = if (frameKind == ScanKind.PASSPORT) 125.0 / 88.0 else 85.6 / 54.0
                                                ratio < want * .8 || ratio > want * 1.25
                                            }
                                            cardTooSmall = tooSmall
                                            val softOnly = detection.quality == OpenCvScanner.Quality.BLURRED ||
                                                (detection.goodQuality && detection.ambiguous)
                                            val relaxed = softOnly && steadySince != 0L && now - steadySince >= 450L
                                            val stable = !adjustingZoom && !tooSmall && !wrongShape && now - autoTorchStarted >= 450L && gate.ready &&
                                                ((detection.goodQuality && !detection.ambiguous) || relaxed)
                                            latestScene = scene
                                            quality = detection.quality
                                            frameAspect = uw.toFloat() / uh; quad = sm; steady = st
                                            trustedOutline = if (stable && sm != null)
                                                CaptureOutline(sm.copyOf(), frameAspect, frameKind, now) else null
                                            if (sm != null && pv.width > 0 && pv.height > 0) {
                                                val imageWidth = minOf(pv.width.toFloat(), pv.height * frameAspect)
                                                val imageHeight = imageWidth / frameAspect
                                                val x = (pv.width - imageWidth) / 2 + (sm[0] + sm[2] + sm[4] + sm[6]) / 4 * imageWidth
                                                val y = (pv.height - imageHeight) / 2 + (sm[1] + sm[3] + sm[5] + sm[7]) / 4 * imageHeight
                                                val point = pv.meteringPointFactory.createPoint(x, y)
                                                focusPoint = point
                                                val previous = meteredOutline
                                                if (!capturing && now - lastMetered > 4_000 &&
                                                    (previous == null || sm.indices.any { kotlin.math.abs(sm[it] - previous[it]) > 0.08f })) {
                                                    meteredOutline = sm
                                                    lastMetered = now
                                                    camera.value?.cameraControl?.startFocusAndMetering(
                                                        androidx.camera.core.FocusMeteringAction.Builder(point, androidx.camera.core.FocusMeteringAction.FLAG_AF or androidx.camera.core.FocusMeteringAction.FLAG_AE).build()
                                                    )
                                                }
                                            }
                                            searchingSince = if (sm == null) (if (searchingSince == 0L) now else searchingSince) else 0L
                                            darkSince = if (meanLight < 62.0) darkSince.takeIf { it != 0L } ?: now else 0L
                                            if (flashModeNow.value != 0) autoTorchSuppressed = false
                                            if (!capturing && flashModeNow.value == 0 && torch &&
                                                detection.quality == OpenCvScanner.Quality.BRIGHT) {
                                                camera.value?.cameraControl?.enableTorch(false)
                                                autoTorchSuppressed = true
                                                autoTorchStarted = now
                                            } else if (!capturing && flashModeNow.value == 0 && !torch && !autoTorchSuppressed &&
                                                // 1.4.0: not while waiting for the next paper page (the hand turning it darkens the view)
                                                !(pageTurn.waiting && !frameKind.idDocument) &&
                                                darkSince != 0L && now - darkSince >= (if (frameKind.idDocument) 950L else 550L) &&
                                                camera.value?.cameraInfo?.hasFlashUnit() == true) {
                                                autoTorchStarted = now
                                                camera.value?.let { active ->
                                                    enableGentleTorch(active, ctx) {
                                                        attached.get() && camera.value === active && flashModeNow.value == 0
                                                    }
                                                }
                                            }
                                            val idDoc = kindNow.value.idDocument
                                            // an ID document is never captured twice: the next picture needs the card turned over
                                            // (clearly different) or taken away; hand shake never counts as "a new page"
                                            val ready = if (cardBackNow.value && idDoc && frontScene != null) {
                                                // 1.2.10 build 29: the back — only a really different side, steady, 3 frames in a row
                                                val before = rearState
                                                val st2 = rearGate.feed(scene, frontScene, stable, now)
                                                rearState = st2
                                                if (st2 != before) Diagnostics.scanEvent(when (st2) {
                                                    io.github.karlagathon.signumpdf.scan.RearSideGate.State.TURN_CARD -> Diagnostics.ScanEvent.REAR_SAME_SIDE
                                                    io.github.karlagathon.signumpdf.scan.RearSideGate.State.UNSURE -> Diagnostics.ScanEvent.REAR_UNSURE
                                                    else -> Diagnostics.ScanEvent.REAR_OTHER_SIDE
                                                })
                                                backLooksDifferent = st2 != io.github.karlagathon.signumpdf.scan.RearSideGate.State.TURN_CARD
                                                // 1.5.8 "Pažljivo": there is time to turn the card in peace
                                                if (q == null || (sm != null && st < .05f)) turned158 = true
                                                st2 == io.github.karlagathon.signumpdf.scan.RearSideGate.State.READY &&
                                                    (!careful158 || io.github.karlagathon.signumpdf.scan.CarefulCard158.backMayCome(now - frontDone158, turned158))
                                            } else if (continuousNow.value || idDoc) pageTurn.canCapture(scene, stable, stationaryChanges = !idDoc, corners = q) else stable
                                            nextPageInView = pageTurn.nextPageInView
                                            duplicatePage = pageTurn.duplicateOf
                                            if (autoPaused && !capturing && rejectedTurn.waiting && rejectedTurn.canCapture(scene, stable)) {
                                                clearAutoPause()
                                            }
                                            val armed = autoNow.value && !hold160Now.value && !autoPaused && ready && now > cooldown && sm != null && !capturing && !finishing
                                            val reason = when {
                                                !autoNow.value -> "manual"
                                                capturing || finishing -> "busy"
                                                hold160Now.value -> "looked_at"
                                                autoPaused -> "awaiting_manual_or_new_frame"
                                                now <= cooldown -> "cooldown"
                                                q == null -> "geometry"
                                                detection.ambiguous -> "ambiguous"
                                                !detection.goodQuality -> detection.quality.name
                                                !gate.ready -> "stability"
                                                !ready -> "duplicate_or_card_side"
                                                else -> "ready"
                                            }
                                            if (reason != lastReason || now - lastReasonAt >= 2000) {
                                                lastReason = reason
                                                lastReasonAt = now
                                                android.util.Log.v("SignumCapture", "gate=$reason progress=$st " +
                                                    "luma=${detection.meanLuminance} detail=${detection.detail} analysisMs=${now - now0}")
                                            }
                                            if (!capturing) confirmed = if (autoNow.value) armed else
                                                (stable && sm != null && !autoPaused)
                                            if (armed) {
                                                cooldown = now + 800
                                                readyAt = android.os.SystemClock.elapsedRealtime()
                                                shootNow.value()
                                            }
                                        }
                                    } catch (_: Exception) {
                                        ContextCompat.getMainExecutor(vc).execute {
                                            gateFor(kindNow.value).reset(keepTime = true)

                                            if (attached.get()) { quad = null; trustedOutline = null; steady = 0f; latestScene = null; quality = OpenCvScanner.Quality.NO_BOUNDARY; if (!capturing) confirmed = false }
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
                    Canvas(Modifier.fillMaxSize().testTag("cam_overlay")) {
                        val vw = size.width; val vh = size.height
                        val cw: Float; val ch: Float
                        if (vw / vh > frameAspect) { ch = vh; cw = vh * frameAspect } else { cw = vw; ch = vw / frameAspect }
                        val ox = (vw - cw) / 2; val oy = (vh - ch) / 2
                        // 1.2.7: ID card / passport — a transparent card-shaped guide, the rest gently darkened
                        guideQuad(kind, frameAspect)?.let { g ->
                            val l = ox + g[0] * cw; val t = oy + g[1] * ch; val r = ox + g[2] * cw; val b = oy + g[5] * ch
                            val radius = androidx.compose.ui.geometry.CornerRadius((r - l) * 0.045f)
                            val hole = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(l, t, r, b, radius)) }
                            val dim = if (quad == null) 0.42f else 0.18f
                            clipPath(hole, androidx.compose.ui.graphics.ClipOp.Difference) {
                                drawRect(Color.Black.copy(alpha = dim))
                            }
                            // 1.5.0 (owner 21.12.2026, "Lična vodič"): four rounded corners, gold once the card sits right;
                            // the dashed frame stays when the guide is turned off in ⋮
                            if (guide150) {
                                if (quad == null || !kind.idDocument) guideCorners150(l, t, r, b, Color.White)
                                if (quad == null && kind == ScanKind.CARD) ghost158(l, t, r, b, cardBack)
                                if (quad != null && cardTooSmall && !capturing) closerArrows150(l, t, r, b)
                            } else drawRoundRect(Color.White.copy(alpha = if (quad == null) 0.95f else 0.45f), Offset(l, t), androidx.compose.ui.geometry.Size(r - l, b - t), radius,
                                style = Stroke(2.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(18f, 12f))))
                            // beta.26 (mockup 1.7 passport): an open booklet — the upper page faintly above the fold, the
                            // data page in the guide with the place of the photo, so it is clear which page goes where
                            if (kind == ScanKind.PASSPORT && quad == null) {
                                val pageH = b - t
                                val top = (t - pageH * 0.55f).coerceAtLeast(oy)
                                drawRoundRect(Color.White.copy(alpha = 0.28f), Offset(l, top), androidx.compose.ui.geometry.Size(r - l, t - top), radius,
                                    style = Stroke(1.5.dp.toPx()))
                                drawLine(Color.White.copy(alpha = 0.7f), Offset(l, t), Offset(r, t), 1.5.dp.toPx(),
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
                                val pw = (r - l) * 0.27f; val ph = pw * 1.28f
                                drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(l + (r - l) * 0.05f, t + pageH * 0.24f),
                                    androidx.compose.ui.geometry.Size(pw, ph), androidx.compose.ui.geometry.CornerRadius(6f), style = Stroke(1.5.dp.toPx()))
                                for (k in 0..1) drawLine(Color.White.copy(alpha = 0.45f),
                                    Offset(l + (r - l) * 0.05f, b - pageH * (0.16f - k * 0.08f)), Offset(r - (r - l) * 0.05f, b - pageH * (0.16f - k * 0.08f)),
                                    1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4f, 6f)))
                            }
                        }
                        val q = quad ?: return@Canvas
                        // 1.5.2 passport: the place of the two "<<<" lines turns gold when the camera sees both of them
                        if (kind == ScanKind.PASSPORT && guide150 && q.size == 8 && live152.mrz) {
                            fun p(u: Float, v: Float) = LiveHints152.at(q, u, v).let { (x, y) -> Offset(ox + x * cw, oy + y * ch) }
                            val band = Path().apply { p(.03f, .74f).let { moveTo(it.x, it.y) }; for ((u, v) in listOf(.97f to .74f, .97f to .98f, .03f to .98f)) p(u, v).let { lineTo(it.x, it.y) }; close() }
                            drawPath(band, Gold150.copy(alpha = .22f)); drawPath(band, Gold150, style = Stroke(2.dp.toPx()))
                        }
                        val pts = (0 until 4).map { Offset(ox + q[it * 2] * cw, oy + q[it * 2 + 1] * ch) }
                        // 1.5.8: the frame lies round the card itself and fills with gold until the picture is taken
                        if (guide150 && kind.idDocument) {
                            val c = Offset(pts.sumOf { it.x.toDouble() }.toFloat() / 4, pts.sumOf { it.y.toDouble() }.toFloat() / 4)
                            val part = if (focusing158) .45f + .55f * focusPart158 else if (capturing) 1f else if (auto) steady * (if (careful158) .45f else 1f) else 0f
                            path158(pts.map { c + (it - c) * 1.03f }, (pts[1] - pts[0]).getDistance() * .045f, part, 4.5.dp.toPx(), 3.dp.toPx())
                            return@Canvas
                        }
                        val outline = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1..3) lineTo(pts[i].x, pts[i].y); close() }
                        // 1.3.7 beta: thin white outline + blue dots while checking; green outline + green dots when
                        // confirmed (no white line under the green one); thin white rings; no glow, no pulse
                        val green = Gold150; val blue = Color(0xFF2196F3)   // 1.5.0: confirmed = gold (gold / black / white)
                        val ok = confirmed
                        drawPath(outline, if (ok) green else Color.White.copy(alpha = 0.9f), style = Stroke((if (ok) 1.8f else 1.5f).dp.toPx()))
                        val dot = 4.dp.toPx(); val ring = 1.dp.toPx()
                        for (p in pts) {
                            drawCircle(if (ok) green else blue, dot, p)
                            drawCircle(Color.White, dot + ring / 2, p, style = Stroke(ring))
                        }
                    }
                }
                val hint = when {
                    capturing -> R.string.cam_capturing
                    cameraMoving -> R.string.cam_moving
                    autoPaused -> R.string.cam_tap
                    auto && !capturing && quality == OpenCvScanner.Quality.BRIGHT -> R.string.cam_bright
                    // next update: the back of an ID card — a clear "turn the card over"; it is captured by itself
                    // 1.2.10 build 29: one status for the back — turn it / found, hold still / unsure, take it by hand
                    cardBack && !capturing && rearState == io.github.karlagathon.signumpdf.scan.RearSideGate.State.UNSURE -> R.string.cam_tap
                    cardBack && !capturing && quad != null && backLooksDifferent -> R.string.cam_blurred
                    cardBack && !capturing -> R.string.scan_card_turn
                    !capturing && pageTurn.waiting && auto && duplicatePage > 0 && quad != null -> R.string.scan_already_scanned
                    !capturing && pageTurn.waiting && auto && !nextPageInView && quad != null && quality == OpenCvScanner.Quality.READY -> R.string.scan_next_page
                    !auto -> R.string.cam_tap
                    // 1.2.6: after ~6 s without a page, a concrete hint instead of endless searching
                    quad == null && searchingSince != 0L && android.os.SystemClock.elapsedRealtime() - searchingSince > 6000 -> R.string.cam_search_hint
                    quad != null && cardTooSmall && kind.idDocument -> R.string.scan_card_closer
                    quad == null && kind == ScanKind.PASSPORT -> R.string.scan_passport_fit
                    quad == null && kind == ScanKind.CARD -> R.string.scan_card_fit
                    quad == null -> R.string.cam_looking
                    quality == OpenCvScanner.Quality.DARK -> R.string.cam_dark
                    // 1.5.2: only in the place of the ordinary "hold still", so nothing more important is covered
                    kind == ScanKind.DOCUMENT && live152.hint == LiveHints152.Hint.FINGER -> R.string.d152_finger
                    kind == ScanKind.DOCUMENT && live152.hint == LiveHints152.Hint.SHADOW -> R.string.d152_shadow
                    kind == ScanKind.PASSPORT && guide150 && !live152.mrz && steadySince != 0L &&
                        android.os.SystemClock.elapsedRealtime() - steadySince > 1500 -> R.string.d152_mrz
                    else -> R.string.cam_blurred
                }
                val plain = if (hint == R.string.scan_already_scanned) stringResource(hint, duplicatePage) else stringResource(hint)
                val taken = pages > 0 && !kind.idDocument
                val tip = when {
                    focusing158 -> Tip158(Icons.Outlined.CenterFocusStrong, stringResource(R.string.d158_focusing), stringResource(R.string.d158_hold))
                    hint == R.string.cam_capturing || (hint == R.string.cam_blurred && auto) -> Tip158(Icons.Outlined.Check, stringResource(R.string.d158_still), stringResource(R.string.d158_i_shoot))
                    hint == R.string.scan_card_turn -> Tip158(Icons.Outlined.Flip, stringResource(R.string.scan_card_turn), stringResource(R.string.d158_now_back))
                    hint == R.string.scan_card_closer -> Tip158(Icons.Outlined.CenterFocusStrong, stringResource(R.string.d158_closer), stringResource(R.string.d158_fill))
                    hint == R.string.scan_card_fit && !cardBack -> Tip158(Icons.Outlined.CenterFocusStrong, stringResource(R.string.d158_front), stringResource(R.string.d158_place))
                    hint == R.string.scan_next_page || (taken && capturedFlash != 0L) -> Tip158(Icons.Outlined.Check, stringResource(R.string.d158_taken), stringResource(R.string.d158_more))
                    hint == R.string.cam_tap -> Tip158(Icons.Outlined.PhotoCamera, stringResource(R.string.d158_ready), stringResource(R.string.d158_tap_gold))
                    hint == R.string.cam_dark || hint == R.string.cam_bright -> Tip158(Icons.Outlined.Lightbulb, plain)
                    else -> Tip158(Icons.Outlined.CenterFocusStrong, plain)
                }
                val steps150 = guide150 && kind.idDocument
                if (steps150) Column(Modifier.align(Alignment.TopCenter).padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    StepChips150(kind, cardBack, Modifier)
                    // 1.5.2: the front that was taken and a drawing of the turn; gone as soon as the back is in the picture
                    if (kind == ScanKind.CARD && cardBack && !capturing && !backLooksDifferent && !landscape) TurnCard152(front152)
                }
                TipPlate158(tip, Modifier.align(Alignment.BottomCenter).padding(start = 14.dp, end = 14.dp, bottom = if (manual150 || cardBack && !capturing) 78.dp else 10.dp))
                // 1.2.10 build 29: the big central "turn the card over" box covered the card; the instruction is now the
                // compact status above the frame (with the flip icon), so the card and its corners stay visible
                // 1.2.7: an ID card without a back side to scan
                if (cardBack && !capturing) io.github.karlagathon.signumpdf.ui.components.SButton(stringResource(R.string.scan_card_skip_back), onSkipBack,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp).testTag("cam_skip_back"))
                // 1.5.0: an ID card or passport the camera has not taken after 10 s — "Snimi ručno", nobody stays stuck
                else if (manual150) io.github.karlagathon.signumpdf.ui.components.SButton(stringResource(R.string.d150_manual), { shoot(true) },
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp).testTag("cam_manual150"))
            }
    }
    Box(Modifier.fillMaxSize().background(Color.Black).testTag("cameraScan")) {
        if (!landscape) Column(Modifier.fillMaxSize()) {
            CamTop158(stringResource(kindLabel150(kind)), mayPick, { exitCamera() }, pickKind, auto, turnAuto, flashMode, torch, hasFlash, nextFlash)
            previewArea(Modifier.weight(1f).fillMaxWidth())
            // 1.5.8: what is scanned is chosen before; below the picture only what is needed now
            CamBottom150(pages, steady, auto, shutterEnabled = capture.value != null && !finishing,
                sideEnabled = !cardBack && !capturing && !finishing, doneEnabled = pages > 0 || capturing,
                onPages = { finish() }, onGallery = onGallery, onShoot = { shoot(true) }, onDone = { finish() })
        } else Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal))) {
            CamSide158(stringResource(kindLabel150(kind)), mayPick, { exitCamera() }, pickKind, auto, turnAuto, flashMode, torch, hasFlash, nextFlash,
                Modifier.width(108.dp).fillMaxHeight().windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars.only(androidx.compose.foundation.layout.WindowInsetsSides.Bottom)).padding(horizontal = 6.dp, vertical = 8.dp))
            previewArea(Modifier.weight(1f).fillMaxHeight().windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars.only(androidx.compose.foundation.layout.WindowInsetsSides.Bottom)))
            // 15.12.2026 (owner: "orijentacija modernije i preglednije", mockup "Kamera položeno v2"): one calm dark rail —
            // the document kinds in a card (the chosen one a gold pill), gallery + big shutter, gold Done with the page count;
            // the rail keeps clear of the status bar and the navigation bar
            Column(Modifier.width(120.dp).fillMaxHeight().background(Color.Black)
                .windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 10.dp, vertical = 10.dp)
                .testTag("cam_rail"), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.fillMaxHeight().fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                    CamDone158(pages, pages > 0 || capturing) { finish() }
                    CamShutter158(steady, auto, capture.value != null && !finishing) { shoot(true) }
                    CamPages158(pages, !cardBack && !capturing && !finishing, { finish() }, onGallery)
                }
            }
        }
    }
}

@androidx.annotation.OptIn(androidx.camera.camera2.interop.ExperimentalCamera2Interop::class)
private fun clearTorchStrength(camera: Camera) {
    runCatching { androidx.camera.camera2.interop.Camera2CameraControl.from(camera.cameraControl).clearCaptureRequestOptions() }
}

@androidx.annotation.OptIn(androidx.camera.camera2.interop.ExperimentalCamera2Interop::class)
private fun enableGentleTorch(camera: Camera, context: android.content.Context, stillAutomatic: () -> Boolean) {
    if (android.os.Build.VERSION.SDK_INT >= 35) {
        val request = runCatching {
            val info = androidx.camera.camera2.interop.Camera2CameraInfo.from(camera.cameraInfo)
            val maximum = info.getCameraCharacteristic(android.hardware.camera2.CameraCharacteristics.FLASH_TORCH_STRENGTH_MAX_LEVEL) ?: 1
            if (maximum < 2) null else {
                val options = androidx.camera.camera2.interop.CaptureRequestOptions.Builder()
                    .setCaptureRequestOption(android.hardware.camera2.CaptureRequest.FLASH_STRENGTH_LEVEL, 1)
                    .build()
                androidx.camera.camera2.interop.Camera2CameraControl.from(camera.cameraControl).addCaptureRequestOptions(options)
            }
        }.getOrNull()
        if (request != null) {
            request.addListener({ if (stillAutomatic()) camera.cameraControl.enableTorch(true) },
                ContextCompat.getMainExecutor(context))
            return
        }
    }
    if (stillAutomatic()) camera.cameraControl.enableTorch(true)
}

/** 1.2.7: ID card and passport (not business cards — those keep the free outline) */
internal val ScanKind.idDocument get() = this == ScanKind.CARD || this == ScanKind.PASSPORT

/**
 * 1.2.7: the card- or passport-shaped guide in the middle of the camera picture, normalized (TL, TR, BR, BL) like a
 * detected outline; [frameAspect] = width / height of the upright picture. Null for other kinds.
 */
internal fun guideQuad(kind: ScanKind, frameAspect: Float): FloatArray? {
    val ratio = when (kind) { ScanKind.CARD -> 85.6f / 54f; ScanKind.PASSPORT -> 125f / 88f; else -> return null }
    // beta.12: in landscape the guide is bigger (the preview is wide now)
    var gw = if (frameAspect < 1f) 0.86f else 0.70f
    var gh = gw * frameAspect / ratio
    if (gh > 0.8f) { gw *= 0.8f / gh; gh = 0.8f }
    val l = 0.5f - gw / 2; val t = 0.5f - gh / 2; val r = 0.5f + gw / 2; val b = 0.5f + gh / 2
    return floatArrayOf(l, t, r, t, r, b, l, b)
}

/** Pictures taken per capture; the sharpest is kept (next update: shaking hands). */
/** 1.2.10: one picture per capture, as in 1.2.4 (the 1.2.5 burst of 3 is off) */
private const val BURST = 1

/** Sharpness of a captured JPEG, measured on a ~800 px copy. */
internal fun sharpnessOf(f: File): Double = runCatching {
    val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(f.path, o)
    var sample = 1
    while (maxOf(o.outWidth, o.outHeight) / (sample * 2) >= 800) sample *= 2
    val b = android.graphics.BitmapFactory.decodeFile(f.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }) ?: return 0.0
    try {
        val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        val gray = IntArray(px.size) { val p = px[it]; (((p shr 16) and 255) * 299 + ((p shr 8) and 255) * 587 + (p and 255) * 114) / 1000 }
        io.github.karlagathon.signumpdf.scan.Sharpness.score(gray, b.width, b.height)
    } finally { b.recycle() }
}.getOrDefault(0.0)

/** Rotates an 8-bit gray frame so it is upright (0/90/180/270 degrees). */
internal fun rotate(g: IntArray, w: Int, h: Int, deg: Int): Triple<IntArray, Int, Int> = when ((deg % 360 + 360) % 360) {
    90 -> Triple(IntArray(w * h).also { o -> for (y in 0 until h) for (x in 0 until w) o[x * h + (h - 1 - y)] = g[y * w + x] }, h, w)
    180 -> Triple(IntArray(w * h).also { o -> for (i in g.indices) o[w * h - 1 - i] = g[i] }, w, h)
    270 -> Triple(IntArray(w * h).also { o -> for (y in 0 until h) for (x in 0 until w) o[(w - 1 - x) * h + y] = g[y * w + x] }, h, w)
    else -> Triple(g, w, h)
}

@Suppress("unused") private fun clamp(v: Float) = min(1f, max(0f, v))
