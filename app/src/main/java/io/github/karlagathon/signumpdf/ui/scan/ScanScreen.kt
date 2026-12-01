package io.github.karlagathon.signumpdf.ui.scan

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.scan.Perspective
import io.github.karlagathon.signumpdf.scan.QuadDetector
import io.github.karlagathon.signumpdf.scan.ScanEnhance
import io.github.karlagathon.signumpdf.scan.ScanFilter
import androidx.activity.result.IntentSenderRequest
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.StartAction
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.EmptyState
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.ScreenColumn
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/** What is being scanned: a normal page, an ID / plastic card (front + back on one A4 page) or a book (two pages). */
enum class ScanKind { DOCUMENT, CARD, BOOK }

/**
 * One scanned page. The original photo stays untouched; corners (TL, TR, BR, BL normalized), rotation and the
 * look ([filter]) are applied when the PDF is made. A card page also carries the back side.
 */
data class ScanPage(
    val file: File,
    val rotation: Int = 0,
    val crop: FloatArray = Perspective.FULL.copyOf(),
    val filter: ScanFilter = ScanFilter.SCAN,
    val back: File? = null,
    val backCrop: FloatArray = Perspective.FULL.copyOf(),
)

private fun straight(f: File, crop: FloatArray, rotation: Int, maxSide: Int): Bitmap? {
    val src = PdfTools.loadBitmapOriented(f.absolutePath, maxSide) ?: return null
    var bmp = Perspective.warp(src, crop)
    if (rotation != 0) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }, true)
    return bmp
}

private fun processed(p: ScanPage, maxSide: Int): Bitmap? {
    val front = straight(p.file, p.crop, p.rotation, maxSide)?.let { Perspective.filter(it, p.filter) } ?: return null
    if (p.back == null) return front
    val back = straight(p.back, p.backCrop, p.rotation, maxSide)?.let { Perspective.filter(it, p.filter) }
    fun px(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) } to intArrayOf(b.width, b.height)
    val (out, w, h) = ScanEnhance.idCardPage(px(front), back?.let { px(it) })
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

@Composable
fun ScanScreen() {
    val c = LocalSignum.current
    val ctx = App.appCtx
    val pages = remember { mutableStateListOf<ScanPage>() }
    var pendingShot by remember { mutableStateOf<File?>(null) }
    var cropIndex by remember { mutableStateOf<Int?>(null) }
    var ocrAfter by remember { mutableStateOf(true) }
    var kind by remember { mutableStateOf(ScanKind.DOCUMENT) }
    var cardFront by remember { mutableStateOf<Pair<File, FloatArray>?>(null) }

    var autoEdges by remember { mutableStateOf(io.github.karlagathon.signumpdf.data.Prefs.scanAutoEdges) }
    /** Adds a page; with automatic edge detection the document corners are found and straightened right away. */
    /** Adds a shot. [cropped] = it already comes straightened from the document scanner. */
    suspend fun addPage(f: File, cropped: Boolean = false) {
        val k = kind
        val quad = if (cropped || !autoEdges) null else withContext(Dispatchers.IO) {
            PdfTools.loadBitmapOriented(f.absolutePath, 1200)?.let { b ->
                Perspective.detect(b, if (k == ScanKind.CARD) QuadDetector.Kind.CARD else QuadDetector.Kind.DOCUMENT).also { b.recycle() }
            }
        }
        if (!cropped && autoEdges && quad == null) App.toast(App.str(R.string.scan_no_edges))
        val q = quad ?: Perspective.FULL.copyOf()
        when (k) {
            ScanKind.DOCUMENT -> pages += ScanPage(f, crop = q)
            ScanKind.BOOK -> { val (l, r) = QuadDetector.splitBook(q); pages += ScanPage(f, crop = l); pages += ScanPage(f, crop = r) }
            ScanKind.CARD -> {
                val fr = cardFront
                if (fr == null) { cardFront = f to q; App.toast(App.str(R.string.scan_card_back)) }
                else { pages += ScanPage(fr.first, crop = fr.second, back = f, backCrop = q); cardFront = null }
            }
        }
    }
    /** a card with only the front side scanned is still kept */
    fun flushCard() { cardFront?.let { pages += ScanPage(it.first, crop = it.second, back = null) }; cardFront = null }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = pendingShot; pendingShot = null
        if (ok && f != null && f.length() > 0) App.launchBusy(App.str(R.string.scan_detecting)) { addPage(f) } else f?.delete()
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { list ->
        App.launchBusy(App.str(R.string.loading)) {
            list.forEach { u: Uri ->
                val f = File(ctx.cacheDir, "camera/g_${System.nanoTime()}.jpg").apply { parentFile?.mkdirs() }
                withContext(Dispatchers.IO) { FileIO.copyToFile(ctx, u, f, 40L shl 20) }
                addPage(f)
            }
        }
    }
    val docScanner = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val r = GmsDocumentScanningResult.fromActivityResultIntent(res.data)
        val uris = r?.pages?.map { it.imageUri }.orEmpty()
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        App.launchBusy(App.str(R.string.loading)) {
            uris.forEach { u ->
                val f = File(ctx.cacheDir, "camera/d_${System.nanoTime()}.jpg").apply { parentFile?.mkdirs() }
                withContext(Dispatchers.IO) { FileIO.copyToFile(ctx, u, f, 40L shl 20) }
                addPage(f, cropped = true)
            }
            flushCard()
        }
    }
    fun shoot() {
        val f = File(ctx.cacheDir, "camera/scan_${System.nanoTime()}.jpg").apply { parentFile?.mkdirs() }
        pendingShot = f
        runCatching { takePicture.launch(FileIO.shareUri(ctx, f)) }.onFailure { App.toast(App.str(R.string.no_camera_app)) }
    }
    /** Smart scanner (live edge detection, auto-capture) from Google Play services on the phone; own camera flow otherwise. */
    fun scan() {
        val act = App.activity
        if (act == null || !io.github.karlagathon.signumpdf.data.Prefs.scanSmart) { shoot(); return }
        val opts = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .apply { if (kind == ScanKind.CARD) setPageLimit(2) }
            .build()
        runCatching {
            GmsDocumentScanning.getClient(opts).getStartScanIntent(act)
                .addOnSuccessListener { docScanner.launch(IntentSenderRequest.Builder(it).build()) }
                .addOnFailureListener { App.toast(App.str(R.string.scan_smart_unavailable)); shoot() }
        }.onFailure { shoot() }
    }
    // the scanner opens right away, like a scanner app
    var autoStarted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!autoStarted && pages.isEmpty()) { autoStarted = true; scan() } }

    ScreenColumn {
        SignumTopBar(stringResource(R.string.t_scan), onBack = { App.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(ScanKind.DOCUMENT to R.string.scan_kind_doc, ScanKind.CARD to R.string.scan_kind_card, ScanKind.BOOK to R.string.scan_kind_book).forEach { (k, l) ->
                    SButton(stringResource(l), { flushCard(); kind = k }, Modifier.weight(1f), selected = kind == k, outlined = false)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SButton(stringResource(if (cardFront != null) R.string.scan_card_back_btn else if (pages.isEmpty()) R.string.scan_start else R.string.scan_more), { scan() }, Modifier.weight(1f), icon = Icons.Outlined.CameraAlt)
                SButton(stringResource(R.string.gallery), { gallery.launch("image/*") }, Modifier.weight(1f), icon = Icons.Outlined.PhotoLibrary)
            }
            SwitchRow(stringResource(R.string.scan_smart), stringResource(R.string.scan_smart_sub), io.github.karlagathon.signumpdf.data.Prefs.scanSmart) {
                io.github.karlagathon.signumpdf.data.Prefs.putScanSmart(it)
            }
            SwitchRow(stringResource(R.string.scan_auto_edges), stringResource(R.string.scan_auto_edges_sub), autoEdges) {
                autoEdges = it; io.github.karlagathon.signumpdf.data.Prefs.putScanAutoEdges(it)
            }
            Hint(stringResource(R.string.scan_hint2))
            if (pages.isEmpty()) EmptyState(stringResource(R.string.scan_empty))
            pages.forEachIndexed { i, p ->
                var preview by remember(p) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(p) { preview = withContext(Dispatchers.IO) { processed(p, 600) } }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Box(Modifier.size(96.dp).background(c.surface2)) { preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) } }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.page_n, i + 1), color = c.text)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            SButton("↻", { pages[i] = p.copy(rotation = (p.rotation + 90) % 360) }, outlined = false)
                            SButton(stringResource(R.string.crop), { cropIndex = i }, outlined = false)
                            SButton("↑", { if (i > 0) { val t = pages[i - 1]; pages[i - 1] = p; pages[i] = t } }, enabled = i > 0, outlined = false)
                            SButton("✕", { pages.removeAt(i) }, outlined = false)
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(ScanFilter.SCAN to R.string.f_scan, ScanFilter.GRAY to R.string.f_gray, ScanFilter.BW to R.string.f_bw, ScanFilter.ORIGINAL to R.string.f_original).forEach { (f, l) ->
                                SButton(stringResource(l), { pages[i] = p.copy(filter = f) }, selected = p.filter == f, outlined = false)
                            }
                        }
                        if (p.back != null) Text(stringResource(R.string.scan_card_both), color = c.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                    }
                }
                HorizontalDivider(color = c.separator)
            }
            if (pages.isNotEmpty()) {
                SwitchRow(stringResource(R.string.ocr_after_scan), stringResource(R.string.ocr_after_scan_sub), ocrAfter) { ocrAfter = it }
                SButton(stringResource(R.string.create_pdf), {
                    val list = pages.toList()
                    App.launchBusy(App.str(R.string.creating)) {
                        val files = withContext(Dispatchers.IO) {
                            list.mapIndexed { i, p ->
                                val bmp = processed(p, 2600) ?: error("image")
                                File(ctx.cacheDir, "camera/proc_${i}_${System.nanoTime()}.jpg").also { f -> FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }; bmp.recycle() }
                            }
                        }
                        val out = File(ctx.cacheDir, "tmp/scan_${System.nanoTime()}.pdf").apply { parentFile?.mkdirs() }
                        withContext(Dispatchers.IO) { PdfTools.imagesToPdf(files, out, a4 = true, quality = 0.9f); files.forEach { it.delete() } }
                        App.openFile(out, App.str(R.string.scan_name) + ".pdf") {
                            App.replace(Screen.Workspace(it.id, WsMode.VIEW, if (ocrAfter) StartAction.OCR else StartAction.NONE))
                        }
                    }
                }, Modifier.fillMaxWidth().padding(vertical = 10.dp))
            }
        }
    }

    cropIndex?.let { i -> pages.getOrNull(i)?.let { p -> CropDialog(p, { pages[i] = p.copy(crop = it); cropIndex = null }, { cropIndex = null }) } }
}

@Composable
private fun CropDialog(p: ScanPage, onDone: (FloatArray) -> Unit, onCancel: () -> Unit) {
    val c = LocalSignum.current
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(p.file) { bmp = withContext(Dispatchers.IO) { PdfTools.loadBitmapOriented(p.file.absolutePath, 1200) } }
    val q = remember { mutableStateListOf(*p.crop.toTypedArray()) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    SignumDialog(stringResource(R.string.crop), onCancel, stringResource(R.string.apply), { onDone(q.toFloatArray()) }) {
        val b = bmp
        if (b == null) Text(stringResource(R.string.loading), color = c.text2) else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SButton(stringResource(R.string.scan_auto_edges), {
                    val d = Perspective.detect(b)
                    if (d == null) App.toast(App.str(R.string.scan_no_edges)) else d.forEachIndexed { i, v -> q[i] = v }
                })
                SButton(stringResource(R.string.reset), { Perspective.FULL.forEachIndexed { i, v -> q[i] = v } })
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().aspectRatio(b.width.toFloat() / b.height).onSizeChanged { box = it }) {
                Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                if (box.width > 0) {
                    val handle = c.handle
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val pts = (0 until 4).map { androidx.compose.ui.geometry.Offset(q[it * 2] * size.width, q[it * 2 + 1] * size.height) }
                        for (i in 0 until 4) drawLine(handle, pts[i], pts[(i + 1) % 4], 2.dp.toPx())
                    }
                    for (k in 0 until 4) {
                        val x = q[k * 2] * box.width; val y = q[k * 2 + 1] * box.height
                        Box(
                            Modifier.offset { IntOffset((x - with(density) { 18.dp.toPx() }).roundToInt(), (y - with(density) { 18.dp.toPx() }).roundToInt()) }
                                .size(36.dp).background(c.handle.copy(alpha = 0.85f), CircleShape)
                                .pointerInput(k) {
                                    detectDragGestures { ch, d ->
                                        ch.consume()
                                        q[k * 2] = (q[k * 2] + d.x / box.width).coerceIn(0f, 1f)
                                        q[k * 2 + 1] = (q[k * 2 + 1] + d.y / box.height).coerceIn(0f, 1f)
                                    }
                                }
                        )
                    }
                }
            }
            Hint(stringResource(R.string.scan_perspective_hint))
        }
    }
}
