package io.github.karlagathon.signumpdf.ui.scan

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.magnifier
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FilterBAndW
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.scan.Perspective
import io.github.karlagathon.signumpdf.scan.QuadDetector
import io.github.karlagathon.signumpdf.scan.ScanEnhance
import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.scan.ScanSession
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.StartAction
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.ScreenColumn
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** What is being scanned: a normal page, an ID / plastic card (front + back on one A4 page) or a book (two pages). */
enum class ScanKind { DOCUMENT, CARD, BOOK, WHITEBOARD, BUSINESS }

/**
 * One scanned page. The original photo stays untouched; corners (TL, TR, BR, BL normalized), rotation and the
 * look ([filter]) are applied when the PDF is made. A card page also carries the back side.
 */
data class ScanPage(
    val file: File,
    val rotation: Int = 0,
    val crop: FloatArray = Perspective.FULL.copyOf(),
    val filter: ScanFilter = ScanFilter.DOCUMENT_BW,
    val back: File? = null,
    val backCrop: FloatArray = Perspective.FULL.copyOf(),
    val kind: ScanKind = ScanKind.DOCUMENT,
    /** high quality: larger image in the PDF (bigger file) */
    val high: Boolean = false,
    /** the corners were not found automatically */
    val noEdges: Boolean = false,
)

private fun ScanPage.toStore() = ScanSession.Page(file.absolutePath, rotation, crop, filter.name, back?.absolutePath, backCrop, kind.name, high)
private fun ScanSession.Page.toPage() = ScanPage(File(file), rotation, crop, ScanFilter.restore(filter),
    back?.let { File(it) }, backCrop, runCatching { ScanKind.valueOf(kind) }.getOrDefault(ScanKind.DOCUMENT), high)

private fun straight(f: File, crop: FloatArray, rotation: Int, maxSide: Int): Bitmap? {
    val src = PdfTools.loadBitmapOriented(f.absolutePath, maxSide) ?: return null
    var bmp = Perspective.warp(src, crop)
    if (bmp !== src) src.recycle()
    if (rotation != 0) {
        val upright = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }, true)
        if (upright !== bmp) bmp.recycle()
        bmp = upright
    }
    return bmp
}

internal fun processed(p: ScanPage, maxSide: Int): Bitmap? {
    fun filtered(file: File, crop: FloatArray) = straight(file, crop, p.rotation, maxSide)?.let { original ->
        Perspective.filter(original, p.filter).also { if (it !== original) original.recycle() }
    }
    val front = filtered(p.file, p.crop) ?: return null
    if (p.back == null) return front
    val back = filtered(p.back, p.backCrop)
    fun px(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) } to intArrayOf(b.width, b.height)
    val (out, w, h) = ScanEnhance.idCardPage(px(front), back?.let { px(it) })
    front.recycle()
    back?.recycle()
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

private enum class Scanner { SIGNUM, GOOGLE }
private enum class Phase { CHOOSE, CAMERA, PREVIEW, REVIEW }

private fun googleAvailable(): Boolean =
    runCatching { GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(App.appCtx) == ConnectionResult.SUCCESS }.getOrDefault(false)

/**
 * Scanning (1.1.1): choose the scanner → capture → full-screen preview of the processed page → adjust or retake →
 * "Continue scanning" (next page) or "Finish scanning" → review of all pages → "Create PDF". Nothing is turned into
 * a PDF before "Create PDF". Accepted pages are kept in private storage until then.
 */
@Composable
fun ScanScreen() {
    val c = LocalSignum.current
    val ctx = App.appCtx
    val pages = remember { mutableStateListOf<ScanPage>() }
    var phase by remember { mutableStateOf(Phase.CHOOSE) }
    val google = remember { googleAvailable() }
    var scanner by remember { mutableStateOf(if (google) Scanner.GOOGLE else Scanner.SIGNUM) }
    var kind by remember { mutableStateOf(ScanKind.DOCUMENT) }
    var pending by remember { mutableStateOf<List<ScanPage>>(emptyList()) }
    var pendingIdx by remember { mutableIntStateOf(0) }
    /** retake of an accepted page from the review: its index */
    var replaceAt by remember { mutableStateOf<Int?>(null) }
    /** editing an accepted page from the review (full-screen preview) */
    var editAt by remember { mutableStateOf<Int?>(null) }
    var cardFront by remember { mutableStateOf<ScanPage?>(null) }
    var cutTarget by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    var cropTarget by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }   // (pending?, index)
    var docName by remember { mutableStateOf("") }
    var confirmLeave by remember { mutableStateOf(false) }
    var resumeOffer by remember { mutableStateOf(ScanSession.load(ctx)) }
    var googleProblem by remember { mutableStateOf<String?>(null) }
    var saveChoices by remember { mutableStateOf(false) }
    var exportChoices by remember { mutableStateOf(false) }
    var pendingImage by remember { mutableStateOf<Pair<ScanPage, Boolean>?>(null) }
    var imagePageChoice by remember { mutableStateOf<Boolean?>(null) }
    var continuous by remember { mutableStateOf(false) }
    var qualityIssue by remember { mutableStateOf(false) }

    fun persist() { ScanSession.save(ctx, pages.map { it.toStore() }) }
    fun pruneFiles() {
        val keep = (pages + pending + listOfNotNull(cardFront)).flatMap { listOfNotNull(it.file.absolutePath, it.back?.absolutePath) }
        ScanSession.prune(ctx, keep)
    }

    /** a captured photo: corners found and straightened; it waits in the preview until accepted */
    suspend fun captured(f0: File, hint: FloatArray?) {
        val f = ScanSession.newFile(ctx).also { withContext(Dispatchers.IO) { if (!f0.renameTo(it)) { f0.copyTo(it, true); f0.delete() } } }
        val k = kind
        val qk = if (k == ScanKind.CARD || k == ScanKind.BUSINESS) QuadDetector.Kind.CARD else QuadDetector.Kind.DOCUMENT
        val (detected, poorQuality) = withContext(Dispatchers.Default) {
            val b = PdfTools.loadBitmapOriented(f.absolutePath, 1400) ?: return@withContext null to false
            try {
                val quality = Bitmap.createScaledBitmap(b, 256, (256f * b.height / b.width).toInt().coerceIn(16, 512), true)
                val px = IntArray(quality.width * quality.height)
                quality.getPixels(px, 0, quality.width, 0, 0, quality.width, quality.height)
                val poor = ScanEnhance.isDarkOrBlurry(QuadDetector.luminance(px), quality.width, quality.height)
                if (quality !== b) quality.recycle()
                Perspective.detect(b, qk) to poor
            } finally {
                b.recycle()
            }
        }
        val quad = detected ?: hint
        val q = quad ?: Perspective.FULL.copyOf()
        val noEdges = quad == null
        val replacementFilter = replaceAt?.let { pages.getOrNull(it)?.filter } ?: ScanFilter.DOCUMENT_BW
        val fr = cardFront
        pending = when {
            k == ScanKind.BOOK -> QuadDetector.splitBook(q).let { (l, r) -> listOf(ScanPage(f, crop = l, filter = replacementFilter, kind = k, noEdges = noEdges), ScanPage(f, crop = r, filter = replacementFilter, kind = k, noEdges = noEdges)) }
            k == ScanKind.CARD && fr != null -> listOf(fr.copy(back = f, backCrop = q))
            else -> listOf(ScanPage(f, crop = q, filter = replacementFilter, kind = k, noEdges = noEdges))
        }
        if (continuous && !poorQuality) {
            pages.addAll(pending)
            pending = emptyList()
            persist()
            return
        }
        if (k == ScanKind.CARD && fr != null) cardFront = null
        pendingIdx = 0
        phase = Phase.PREVIEW
        // corners not found: the four corners can be set right away
        qualityIssue = poorQuality
        if (noEdges && !poorQuality && k != ScanKind.BOOK) cropTarget = true to 0
    }

    fun accept() {
        val ra = replaceAt
        if (ra != null && pending.isNotEmpty()) { pages[ra] = pending[0]; if (pending.size > 1) pages.addAll(ra + 1, pending.drop(1)) }
        else pages.addAll(pending)
        pending = emptyList(); replaceAt = null
        persist(); pruneFiles()
    }

    val docScanner = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val r = GmsDocumentScanningResult.fromActivityResultIntent(res.data)
        val uris = r?.pages?.map { it.imageUri }.orEmpty()
        if (uris.isEmpty()) { if (pages.isEmpty()) phase = Phase.CHOOSE; return@rememberLauncherForActivityResult }
        App.launchBusy(App.str(R.string.loading)) {
            val replacement = replaceAt
            uris.forEachIndexed { index, u ->
                val f = ScanSession.newFile(ctx, "g")
                withContext(Dispatchers.IO) { FileIO.copyToFile(ctx, u, f, 40L shl 20) }
                if (replacement != null && index == 0 && replacement in pages.indices) {
                    pages[replacement] = ScanPage(f, filter = pages[replacement].filter)
                } else pages += ScanPage(f)
            }
            replaceAt = null
            persist(); pruneFiles(); phase = Phase.REVIEW
        }
    }
    fun startGoogle() {
        val act = App.activity
        if (!googleAvailable() || act == null) {
            scanner = Scanner.SIGNUM
            App.toast(App.str(R.string.scanner_google_missing))
            phase = Phase.CAMERA
            return
        }
        val opts = GmsDocumentScannerOptions.Builder().setGalleryImportAllowed(true)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG).setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL).build()
        runCatching {
            GmsDocumentScanning.getClient(opts).getStartScanIntent(act)
                .addOnSuccessListener { docScanner.launch(IntentSenderRequest.Builder(it).build()) }
                .addOnFailureListener { googleProblem = App.str(R.string.scanner_google_failed) }
        }.onFailure { googleProblem = App.str(R.string.scanner_google_failed) }
    }
    fun startScan() { if (scanner == Scanner.GOOGLE) startGoogle() else phase = Phase.CAMERA }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { list ->
        if (list.isEmpty()) return@rememberLauncherForActivityResult
        App.launchBusy(App.str(R.string.scan_detecting)) {
            val got = ArrayList<ScanPage>()
            list.forEach { u: Uri ->
                val f = ScanSession.newFile(ctx, "i")
                withContext(Dispatchers.IO) { FileIO.copyToFile(ctx, u, f, 40L shl 20) }
                val q = withContext(Dispatchers.Default) { PdfTools.loadBitmapOriented(f.absolutePath, 1400)?.let { b -> Perspective.detect(b).also { b.recycle() } } }
                got += ScanPage(f, crop = q ?: Perspective.FULL.copyOf(), noEdges = q == null)
            }
            pending = got; pendingIdx = 0; phase = Phase.PREVIEW
        }
    }

    fun scanName() = FileIO.sanitize(docName.trim().ifEmpty { App.str(R.string.scan_name) })

    fun createScanPdf(list: List<ScanPage>): File {
        val out = File(ctx.cacheDir, "tmp/scan_${System.nanoTime()}.pdf").apply { parentFile?.mkdirs() }
        try {
            PdfTools.scanPagesToPdf(list.size, out, a4 = !list.all { it.kind == ScanKind.BUSINESS }) { index ->
                val page = list[index]
                val bitmap = processed(page, Int.MAX_VALUE) ?: error("image")
                Triple(bitmap, page.filter == ScanFilter.DOCUMENT_BW, if (page.high) 0.93f else 0.88f)
            }
            return out
        } catch (failure: Exception) {
            out.delete()
            throw failure
        }
    }

    val saveScanAs = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val list = pages.toList()
        App.launchBusy(App.str(R.string.saving)) {
            withContext(Dispatchers.IO) {
                val file = createScanPdf(list)
                try { FileIO.writeToUri(ctx, file, uri) } finally { file.delete() }
            }
            App.toast(App.str(R.string.saved))
        }
    }

    val saveImage = rememberLauncherForActivityResult(io.github.karlagathon.signumpdf.ui.workspace.CreateAnyDocument()) { uri ->
        val (page, png) = pendingImage ?: return@rememberLauncherForActivityResult
        pendingImage = null
        if (uri == null) return@rememberLauncherForActivityResult
        App.launchBusy(App.str(R.string.saving)) {
            withContext(Dispatchers.IO) {
                val bitmap = processed(page, Int.MAX_VALUE) ?: error("image")
                try {
                    val stream = ctx.contentResolver.openOutputStream(uri, "wt") ?: throw java.io.IOException()
                    stream.use { check(bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, it)) }
                } finally {
                    bitmap.recycle()
                }
            }
            App.toast(App.str(R.string.saved))
        }
    }

    fun savePageImage(index: Int, png: Boolean) {
        val page = pages.getOrNull(index) ?: return
        pendingImage = page to png
        val extension = if (png) "png" else "jpg"
        saveImage.launch("${scanName()}-${index + 1}.$extension" to if (png) "image/png" else "image/jpeg")
    }

    fun leave() { ScanSession.clear(ctx); App.back() }
    BackHandler(enabled = phase == Phase.REVIEW || phase == Phase.CHOOSE) { if (pages.isNotEmpty()) confirmLeave = true else leave() }

    // ------------------------------------------------------------------ screens
    when (phase) {
        Phase.CHOOSE -> ScannerChooser(
            google = google, selected = scanner,
            onSignum = { scanner = Scanner.SIGNUM; phase = Phase.CAMERA },
            onGoogle = { scanner = Scanner.GOOGLE; startGoogle() },
            onBack = { if (pages.isNotEmpty()) phase = Phase.REVIEW else leave() },
        )
        Phase.REVIEW -> Review(
            pages = pages, docName = docName, onName = { docName = it },
            onOpen = { editAt = it },
            onMove = { from, to -> if (to in pages.indices) { val p = pages.removeAt(from); pages.add(to, p); persist() } },
            onRemove = { pages.removeAt(it); persist(); pruneFiles() },
            onAdd = { continuous = false; startScan() },
            onMultiple = {
                scanner = Scanner.SIGNUM
                continuous = true
                kind = ScanKind.DOCUMENT
                phase = Phase.CAMERA
            },
            onSwitch = { scanner = if (scanner == Scanner.GOOGLE) Scanner.SIGNUM else Scanner.GOOGLE; startScan() },
            otherScanner = if (scanner == Scanner.GOOGLE) R.string.scanner_signum else R.string.scanner_google,
            onBack = { if (pages.isNotEmpty()) confirmLeave = true else leave() },
            onShare = {
                val list = pages.toList()
                val name = scanName()
                App.launchBusy(App.str(R.string.preparing)) {
                    val shared = withContext(Dispatchers.IO) {
                        createScanPdf(list).let { temp ->
                            try { FileIO.stageForShare(ctx, temp, "$name.pdf") } finally { temp.delete() }
                        }
                    }
                    App.activity?.startActivity(FileIO.shareIntent(ctx, listOf(shared), "application/pdf"))
                }
            },
            onSaveAs = { saveChoices = true },
            onExport = { exportChoices = true },
            onDiscard = { confirmLeave = true },
            onCancel = { phase = Phase.CHOOSE },
            onCreate = {
                val list = pages.toList()
                val name = scanName()
                App.launchBusy(App.str(R.string.creating)) {
                    val out = withContext(Dispatchers.IO) { createScanPdf(list) }
                    App.openFile(out, "$name.pdf") {
                        ScanSession.clear(ctx)
                        App.replace(Screen.Workspace(it.id, WsMode.VIEW, StartAction.NONE))
                    }
                }
            },
        )
        else -> ScreenColumn { SignumTopBar(stringResource(R.string.t_scan), onBack = { phase = Phase.REVIEW }) }
    }

    if (phase == Phase.CAMERA) Dialog({ phase = if (pages.isNotEmpty()) Phase.REVIEW else Phase.CHOOSE; replaceAt = null },
        DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        CameraScan(kind, { k -> if (continuous && k !in setOf(ScanKind.DOCUMENT, ScanKind.BOOK)) return@CameraScan; if (cardFront != null && k != ScanKind.CARD) { pages += cardFront!!; cardFront = null; persist() }; kind = k },
            pages.size + (if (cardFront != null) 1 else 0), cardFront != null, continuous,
            onShot = { f, q -> App.launchBusy(App.str(R.string.scan_detecting)) { captured(f, q) } },
            onGallery = { gallery.launch("image/*") },
            onClose = { phase = if (pages.isNotEmpty()) Phase.REVIEW else Phase.CHOOSE; replaceAt = null },
            onNoCamera = { phase = if (pages.isNotEmpty()) Phase.REVIEW else Phase.CHOOSE; App.info = App.str(R.string.no_camera_app) })
    }

    if (phase == Phase.PREVIEW && pending.isNotEmpty()) Dialog({ }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnBackPress = false)) {
        val i = pendingIdx.coerceIn(0, pending.size - 1)
        val p = pending[i]
        val cardWaitingForBack = p.kind == ScanKind.CARD && p.back == null && kind == ScanKind.CARD
        PagePreview(
            page = p,
            title = if (replaceAt != null) stringResource(R.string.page_n, replaceAt!! + 1)
            else stringResource(R.string.scan_page_preview, pages.size + i + 1) + if (pending.size > 1) "  (${i + 1}/${pending.size})" else "",
            pager = pending.size,
            index = i, onIndex = { pendingIdx = it },
            onChange = { np -> pending = pending.toMutableList().also { it[i] = np } },
            onCrop = { cropTarget = true to i },
            onCut = if (p.back == null) ({ cutTarget = true to i }) else null,
            primary = if (cardWaitingForBack) R.string.scan_card_back_btn else R.string.scan_continue,
            onRetake = {
                // only this page is thrown away; earlier pages stay
                pending.forEach { pp -> if (pages.none { it.file == pp.file }) pp.file.delete() }
                pending = emptyList(); phase = Phase.CAMERA
            },
            onContinue = {
                if (cardWaitingForBack) { cardFront = pending[0]; pending = emptyList(); phase = Phase.CAMERA; App.toast(App.str(R.string.scan_card_back)) }
                else { val replacing = replaceAt != null; accept(); phase = if (replacing) Phase.REVIEW else Phase.CAMERA }
            },
            onFinish = { accept(); phase = Phase.REVIEW },
            finishLabel = if (cardWaitingForBack) R.string.scan_front_only else R.string.scan_finish,
            onBack = { /* back on the preview = retake question avoided: keep the page in view */ App.toast(App.str(R.string.scan_preview_back_hint)) },
        )
    }

    editAt?.let { idx ->
        pages.getOrNull(idx)?.let { p ->
            Dialog({ editAt = null }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
                PagePreview(
                    page = p, title = stringResource(R.string.page_n, idx + 1), pager = 1, index = 0, onIndex = {},
                    onChange = { np -> pages[idx] = np; persist() },
                    onCrop = { cropTarget = false to idx },
                    onCut = if (p.back == null) ({ cutTarget = false to idx }) else null,
                    primary = R.string.done,
                    onRetake = { continuous = false; editAt = null; replaceAt = idx; kind = p.kind; phase = if (scanner == Scanner.GOOGLE) { startGoogle(); Phase.REVIEW } else Phase.CAMERA },
                    onContinue = { editAt = null },
                    onFinish = { pages.removeAt(idx); persist(); pruneFiles(); editAt = null },
                    finishLabel = R.string.scan_remove_page,
                    onBack = { editAt = null },
                )
            }
        }
    }

    cropTarget?.let { (isPending, i) ->
        val p = if (isPending) pending.getOrNull(i) else pages.getOrNull(i)
        if (p == null) cropTarget = null
        else Dialog({ cropTarget = null }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            CropScreen(p, onDone = { q ->
                val np = p.copy(crop = q, noEdges = false)
                if (isPending) pending = pending.toMutableList().also { it[i] = np } else { pages[i] = np; persist() }
                cropTarget = null
            }, onCancel = { cropTarget = null })
        }
    }

    cutTarget?.let { (isPending, index) ->
        val page = if (isPending) pending.getOrNull(index) else pages.getOrNull(index)
        if (page != null) SignumDialog(stringResource(R.string.scan_cut), { cutTarget = null }, stringResource(R.string.apply), {
            val (left, right) = QuadDetector.splitBook(page.crop)
            val split = listOf(page.copy(crop = left), page.copy(crop = right))
            if (isPending) {
                pending = pending.toMutableList().apply { removeAt(index); addAll(index, split) }
            } else {
                pages.removeAt(index)
                pages.addAll(index, split)
                persist()
            }
            cutTarget = null
        }) { Hint(stringResource(R.string.scan_cut_in_half)) }
    }

    resumeOffer.takeIf { it.isNotEmpty() && pages.isEmpty() }?.let { saved ->
        SignumDialog(stringResource(R.string.scan_resume_title), { resumeOffer = emptyList() }, stringResource(R.string.scan_resume), {
            pages.addAll(saved.map { it.toPage() }); resumeOffer = emptyList(); scanner = Scanner.SIGNUM; phase = Phase.REVIEW
        }, extraLabel = stringResource(R.string.scan_discard), onExtra = { ScanSession.clear(ctx); resumeOffer = emptyList() }) {
            Text(stringResource(R.string.scan_resume_text, saved.size), color = c.text)
        }
    }
    if (saveChoices || exportChoices) SignumDialog(stringResource(if (saveChoices) R.string.save_as else R.string.export), {
        saveChoices = false
        exportChoices = false
    }) {
        if (saveChoices) SButton(stringResource(R.string.fmt_pdf), { saveChoices = false; saveScanAs.launch("${scanName()}.pdf") }, Modifier.fillMaxWidth())
        for ((png, label) in listOf(false to R.string.scan_format_jpg, true to R.string.scan_format_png)) {
            SButton(stringResource(label), {
                saveChoices = false
                exportChoices = false
                if (pages.size == 1) savePageImage(0, png) else imagePageChoice = png
            }, Modifier.fillMaxWidth())
        }
        val local = remember { io.github.karlagathon.signumpdf.io.LocalDocuments(File(ctx.filesDir, "documents")) }
        val folders = remember { local.folders() }
        if (saveChoices && folders.isNotEmpty()) Hint(stringResource(R.string.save_to_local_folder))
        if (saveChoices) folders.forEach { folder ->
            SButton(folder.name, {
                saveChoices = false
                val list = pages.toList()
                val name = scanName()
                App.launchBusy(App.str(R.string.saving)) {
                    withContext(Dispatchers.IO) {
                        val temp = createScanPdf(list)
                        try { local.save(folder, "$name.pdf", temp) } finally { temp.delete() }
                    }
                    App.toast(App.str(R.string.saved))
                }
            }, Modifier.fillMaxWidth())
        }
    }
    imagePageChoice?.let { png ->
        SignumDialog(stringResource(R.string.export), { imagePageChoice = null }) {
            pages.indices.forEach { index ->
                SButton(stringResource(R.string.page_n, index + 1), { imagePageChoice = null; savePageImage(index, png) }, Modifier.fillMaxWidth())
            }
        }
    }
    if (confirmLeave) SignumDialog(stringResource(R.string.scan_leave_title), { confirmLeave = false }, stringResource(R.string.scan_keep_scanning), {
        confirmLeave = false
    }, extraLabel = stringResource(R.string.scan_discard), onExtra = { confirmLeave = false; leave() }) {
        Text(stringResource(R.string.scan_leave_text, pages.size), color = c.text)
    }
    if (qualityIssue && phase == Phase.PREVIEW) {
        SignumDialog(stringResource(R.string.scan_quality_warning), { qualityIssue = false }, stringResource(R.string.scan_retake), {
            qualityIssue = false
            pending = emptyList()
            pruneFiles()
            phase = Phase.CAMERA
        }, dismissLabel = stringResource(R.string.cancel)) {}
    }
    googleProblem?.let { msg ->
        SignumDialog(stringResource(R.string.scanner_google), { googleProblem = null }, stringResource(R.string.scanner_use_signum), {
            googleProblem = null; scanner = Scanner.SIGNUM; phase = Phase.CAMERA
        }) { Text(msg, color = c.text) }
    }
}

// ======================================================================================================

@Composable
private fun ScannerChooser(google: Boolean, selected: Scanner, onSignum: () -> Unit, onGoogle: () -> Unit, onBack: () -> Unit) {
    val c = LocalSignum.current
    ScreenColumn {
        SignumTopBar(stringResource(R.string.t_scan), onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Text(stringResource(R.string.scanner_choose), color = c.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 14.dp))
            ChoiceCard(Icons.Outlined.PhotoCamera, stringResource(R.string.scanner_google), stringResource(if (google) R.string.scanner_google_sub else R.string.scanner_google_missing), google, selected == Scanner.GOOGLE, "choose_google", onGoogle)
            ChoiceCard(Icons.Outlined.DocumentScanner, stringResource(R.string.scanner_signum), stringResource(R.string.scanner_signum_sub), true, selected == Scanner.SIGNUM, "choose_signum", onSignum)
            Hint(stringResource(R.string.scanner_choice_hint))
        }
    }
}

@Composable
private fun ChoiceCard(icon: ImageVector, title: String, sub: String, enabled: Boolean, selected: Boolean, tag: String, onClick: () -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).heightIn(min = 76.dp).clip(shape).border(1.dp, c.accent, shape).background(c.surface)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick).testTag(tag).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(32.dp))
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text(sub, color = c.text2, style = MaterialTheme.typography.bodySmall)
        }
        Icon(if (selected) Icons.Outlined.Check else Icons.AutoMirrored.Outlined.ArrowForward, null, tint = c.text2)
    }
}

/** Full-screen view of the processed page with zoom, and the page controls. */
@Composable
private fun PagePreview(
    page: ScanPage, title: String, pager: Int, index: Int, onIndex: (Int) -> Unit,
    onChange: (ScanPage) -> Unit, onCrop: () -> Unit, onCut: (() -> Unit)?, primary: Int,
    onRetake: () -> Unit, onContinue: () -> Unit, onFinish: () -> Unit, finishLabel: Int, onBack: () -> Unit,
) {
    val c = LocalSignum.current
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var filters by remember { mutableStateOf(false) }
    LaunchedEffect(page) { bmp = null; bmp = withContext(Dispatchers.IO) { processed(page, 2000) } }
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing).testTag("scan_preview")) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = Modifier.weight(1f))
            if (pager > 1) {
                Bigicon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.previous), index > 0) { onIndex(index - 1) }
                Bigicon(Icons.AutoMirrored.Outlined.ArrowForward, stringResource(R.string.next), index < pager - 1) { onIndex(index + 1) }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val b = bmp
            if (b == null) Text(stringResource(R.string.loading), color = Color.White)
            else ZoomImage(b, page)
            if (page.noEdges) Text(stringResource(R.string.scan_no_edges_adjust), color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopCenter).padding(8.dp).background(Color(0xCC000000), RoundedCornerShape(10.dp)).padding(10.dp))
        }
        if (filters) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ScanFilter.documentOrder.zip(listOf(R.string.f_document_bw, R.string.f_original, R.string.f_gray, R.string.f_enhanced_colour)).forEach { (f, l) ->
                SButton(stringResource(l), { onChange(page.copy(filter = f)) }, selected = page.filter == f, outlined = false)
            }
            SButton(stringResource(if (page.high) R.string.scan_quality_high else R.string.scan_quality_std), { onChange(page.copy(high = !page.high)) }, icon = Icons.Outlined.HighQuality, selected = page.high, outlined = false)
        }
        // tool row: big icons with labels
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            ToolTile(Icons.AutoMirrored.Outlined.RotateLeft, stringResource(R.string.scan_rot_left)) { onChange(page.copy(rotation = (page.rotation + 270) % 360)) }
            ToolTile(Icons.AutoMirrored.Outlined.RotateRight, stringResource(R.string.scan_rot_right)) { onChange(page.copy(rotation = (page.rotation + 90) % 360)) }
            ToolTile(Icons.Outlined.Crop, stringResource(R.string.crop), onClick = onCrop)
            if (onCut != null) ToolTile(Icons.Outlined.ContentCut, stringResource(R.string.scan_cut), onClick = onCut)
            ToolTile(Icons.Outlined.FilterBAndW, stringResource(R.string.scan_filters), selected = filters) { filters = !filters }
            ToolTile(Icons.Outlined.Replay, stringResource(R.string.scan_retake), onClick = onRetake)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SButton(stringResource(primary), onContinue, Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("scan_continue"), icon = if (primary == R.string.done) Icons.Outlined.Check else Icons.Outlined.CameraAlt, outlined = false)
            SButton(stringResource(finishLabel), onFinish, Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("scan_finish"), icon = if (finishLabel == R.string.scan_remove_page) Icons.Outlined.Delete else Icons.Outlined.Check)
        }
    }
}

@Composable
private fun ZoomImage(b: Bitmap, key: Any) {
    var scale by remember(key) { mutableFloatStateOf(1f) }
    var offset by remember(key) { mutableStateOf(Offset.Zero) }
    Image(
        b.asImageBitmap(), null,
        Modifier.fillMaxSize().padding(8.dp)
            .pointerInput(key) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 6f)
                    offset = if (scale == 1f) Offset.Zero else offset + pan
                }
            }
            .pointerInput(key) { detectTapGestures(onDoubleTap = { if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f }) }
            .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
        contentScale = ContentScale.Fit,
    )
}

@Composable
private fun ToolTile(icon: ImageVector, label: String, selected: Boolean = false, onClick: () -> Unit) {
    val c = LocalSignum.current
    Column(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = if (selected) c.accent else Color.White, modifier = Modifier.size(30.dp))
        Text(label, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun Bigicon(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = if (enabled) Color.White else Color.Gray)
    }
}

/** All accepted pages: open, reorder, remove, add more, file name, OCR, then "Create PDF". */
@Composable
private fun Review(
    pages: List<ScanPage>, docName: String, onName: (String) -> Unit,
    onOpen: (Int) -> Unit, onMove: (Int, Int) -> Unit, onRemove: (Int) -> Unit, onAdd: () -> Unit, onMultiple: () -> Unit, onSwitch: () -> Unit, otherScanner: Int,
    onBack: () -> Unit, onShare: () -> Unit, onSaveAs: () -> Unit, onExport: () -> Unit, onDiscard: () -> Unit, onCancel: () -> Unit, onCreate: () -> Unit,
) {
    val c = LocalSignum.current
    ScreenColumn {
        SignumTopBar(stringResource(R.string.scan_review_title, pages.size), onBack = onBack)
        LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp).testTag("scan_review"),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(pages, key = { _, p -> p.file.absolutePath + p.back?.absolutePath + p.crop.contentHashCode() }) { i, p ->
                var thumb by remember(p) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(p) { thumb = withContext(Dispatchers.IO) { processed(p, 600) } }
                Column(Modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, c.separator, RoundedCornerShape(10.dp)).padding(6.dp)) {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.72f).background(c.surface2).clickable { onOpen(i) }, contentAlignment = Alignment.Center) {
                        thumb?.let { Image(it.asImageBitmap(), stringResource(R.string.page_n, i + 1), Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Bigicon2(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.move_earlier), i > 0, "scan_earlier_$i") { onMove(i, i - 1) }
                        Text("${i + 1}", color = c.text, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        Bigicon2(Icons.AutoMirrored.Outlined.ArrowForward, stringResource(R.string.move_later), i < pages.size - 1) { onMove(i, i + 1) }
                        Bigicon2(Icons.Outlined.Delete, stringResource(R.string.delete), true) { onRemove(i) }
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SButton(stringResource(R.string.scan_add_pages), onAdd, Modifier.weight(1f).heightIn(min = 50.dp), icon = Icons.Outlined.Add)
                SButton(stringResource(otherScanner), onSwitch, Modifier.weight(1f).heightIn(min = 50.dp), outlined = false)
            }
            SButton(stringResource(R.string.scan_multiple), onMultiple, Modifier.fillMaxWidth().heightIn(min = 48.dp), outlined = false)
            STextField(docName, onName, stringResource(R.string.file_name), Modifier.padding(top = 6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SButton(stringResource(R.string.share), onShare, Modifier.weight(1f).heightIn(min = 48.dp), enabled = pages.isNotEmpty())
                SButton(stringResource(R.string.save_as), onSaveAs, Modifier.weight(1f).heightIn(min = 48.dp), enabled = pages.isNotEmpty())
                SButton(stringResource(R.string.export), onExport, Modifier.weight(1f).heightIn(min = 48.dp), enabled = pages.isNotEmpty())
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SButton(stringResource(R.string.scan_discard), onDiscard, Modifier.weight(1f).heightIn(min = 48.dp), enabled = pages.isNotEmpty())
                SButton(stringResource(R.string.cancel), onCancel, Modifier.weight(1f).heightIn(min = 48.dp))
            }
            SButton(stringResource(R.string.create_pdf), onCreate, Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(bottom = 8.dp).testTag("scan_create"),
                enabled = pages.isNotEmpty(), outlined = false)
        }
    }
}

@Composable
private fun Bigicon2(icon: ImageVector, label: String, enabled: Boolean, tag: String = "", onClick: () -> Unit) {
    val c = LocalSignum.current
    Box(Modifier.testTag(tag).size(48.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = if (enabled) c.text else c.muted)
    }
}

/** Full-screen corner adjustment with a magnifier under the finger. */
@Composable
private fun CropScreen(p: ScanPage, onDone: (FloatArray) -> Unit, onCancel: () -> Unit) {
    val c = LocalSignum.current
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(p.file) { bmp = withContext(Dispatchers.IO) { PdfTools.loadBitmapOriented(p.file.absolutePath, 1600) } }
    val q = remember { mutableStateListOf(*p.crop.toTypedArray()) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    var loupe by remember { mutableStateOf(Offset.Unspecified) }
    val density = LocalDensity.current
    BackHandler { onCancel() }
    Column(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing).testTag("scan_crop")) {
        Text(stringResource(R.string.scan_crop_title), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = Modifier.padding(14.dp))
        Box(Modifier.weight(1f).fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
            val b = bmp
            if (b == null) Text(stringResource(R.string.loading), color = Color.White) else
                Box(Modifier.aspectRatio(b.width.toFloat() / b.height).onSizeChanged { box = it }
                    .then(if (android.os.Build.VERSION.SDK_INT >= 28) Modifier.magnifierCompat(loupe) else Modifier)) {
                    Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                    if (box.width > 0) {
                        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                            val pts = (0 until 4).map { Offset(q[it * 2] * size.width, q[it * 2 + 1] * size.height) }
                            for (i in 0 until 4) drawLine(c.accent, pts[i], pts[(i + 1) % 4], 2.dp.toPx())
                        }
                        for (k in 0 until 4) {
                            val x = q[k * 2] * box.width; val y = q[k * 2 + 1] * box.height
                            val r = with(density) { 24.dp.toPx() }
                            Box(
                                Modifier.offset { IntOffset((x - r).roundToInt(), (y - r).roundToInt()) }.size(48.dp)
                                    .background(c.accent.copy(alpha = 0.35f), CircleShape).border(2.dp, c.accent, CircleShape)
                                    .testTag("corner_$k")
                                    .pointerInput(k) {
                                        detectDragGestures(
                                            onDragStart = { loupe = Offset(q[k * 2] * box.width, q[k * 2 + 1] * box.height) },
                                            onDragEnd = { loupe = Offset.Unspecified }, onDragCancel = { loupe = Offset.Unspecified },
                                        ) { ch, d ->
                                            ch.consume()
                                            q[k * 2] = (q[k * 2] + d.x / box.width).coerceIn(0f, 1f)
                                            q[k * 2 + 1] = (q[k * 2 + 1] + d.y / box.height).coerceIn(0f, 1f)
                                            loupe = Offset(q[k * 2] * box.width, q[k * 2 + 1] * box.height)
                                        }
                                    }
                            )
                        }
                    }
                }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SButton(stringResource(R.string.scan_auto_edges), {
                val b = bmp ?: return@SButton
                val d = Perspective.detect(b)
                if (d == null) App.toast(App.str(R.string.scan_no_edges)) else d.forEachIndexed { i, v -> q[i] = v }
            }, Modifier.weight(1f))
            SButton(stringResource(R.string.scan_whole_photo), { Perspective.FULL.forEachIndexed { i, v -> q[i] = v } }, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SButton(stringResource(R.string.cancel), onCancel, Modifier.weight(1f).heightIn(min = 52.dp))
            SButton(stringResource(R.string.apply), { onDone(q.toFloatArray()) }, Modifier.weight(1f).heightIn(min = 52.dp).testTag("crop_apply"), outlined = false)
        }
    }
}

private fun Modifier.magnifierCompat(at: Offset): Modifier = this.magnifier(
    sourceCenter = { at }, magnifierCenter = { if (at.isSpecifiedCompat()) at - Offset(0f, 220f) else Offset.Unspecified },
    zoom = 2.2f, size = androidx.compose.ui.unit.DpSize(120.dp, 120.dp), cornerRadius = 60.dp,
)
private fun Offset.isSpecifiedCompat() = this != Offset.Unspecified && !x.isNaN()

@Composable
private fun ContactDialog(cc0: io.github.karlagathon.signumpdf.scan.CardContact, onClose: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var name by remember { mutableStateOf(cc0.name) }; var company by remember { mutableStateOf(cc0.company) }
    var phone by remember { mutableStateOf(cc0.phones.joinToString(", ")) }; var mail by remember { mutableStateOf(cc0.emails.joinToString(", ")) }
    var web by remember { mutableStateOf(cc0.website) }; var addr by remember { mutableStateOf(cc0.address) }
    SignumDialog(stringResource(R.string.card_contact), onClose, stringResource(R.string.card_save_contact), {
        val i = android.content.Intent(android.provider.ContactsContract.Intents.Insert.ACTION).apply {
            type = android.provider.ContactsContract.RawContacts.CONTENT_TYPE
            putExtra(android.provider.ContactsContract.Intents.Insert.NAME, name)
            putExtra(android.provider.ContactsContract.Intents.Insert.COMPANY, company)
            phone.split(',').map { it.trim() }.firstOrNull { it.isNotEmpty() }?.let { putExtra(android.provider.ContactsContract.Intents.Insert.PHONE, it) }
            phone.split(',').map { it.trim() }.getOrNull(1)?.let { putExtra(android.provider.ContactsContract.Intents.Insert.SECONDARY_PHONE, it) }
            mail.split(',').map { it.trim() }.firstOrNull { it.isNotEmpty() }?.let { putExtra(android.provider.ContactsContract.Intents.Insert.EMAIL, it) }
            putExtra(android.provider.ContactsContract.Intents.Insert.NOTES, listOf(web, addr).filter { it.isNotBlank() }.joinToString("\n"))
            if (addr.isNotBlank()) putExtra(android.provider.ContactsContract.Intents.Insert.POSTAL, addr)
        }
        runCatching { ctx.startActivity(i) }.onFailure { App.toast(App.str(R.string.no_contacts_app)) }
        onClose()
    }) {
        val f = Modifier.padding(vertical = 2.dp)
        STextField(name, { name = it }, stringResource(R.string.card_name), f)
        STextField(company, { company = it }, stringResource(R.string.card_company), f)
        STextField(phone, { phone = it }, stringResource(R.string.card_phone), f)
        STextField(mail, { mail = it }, stringResource(R.string.card_email), f)
        STextField(web, { web = it }, stringResource(R.string.card_web), f)
        STextField(addr, { addr = it }, stringResource(R.string.card_address), f)
    }
}

