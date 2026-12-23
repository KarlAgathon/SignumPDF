package io.github.karlagathon.signumpdf.ui.scan

import io.github.karlagathon.signumpdf.scan.ScanSideEdits
import io.github.karlagathon.signumpdf.scan.IdCardLayout
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.selected
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ExpandLess
import io.github.karlagathon.signumpdf.io.writeDurably
import io.github.karlagathon.signumpdf.diagnostics.Diagnostics
import io.github.karlagathon.signumpdf.scan.CropGeometry
import io.github.karlagathon.signumpdf.scan.OpenCvScanner
import io.github.karlagathon.signumpdf.scan.ScannerProvider
import io.github.karlagathon.signumpdf.scan.YoloDocumentModel
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.components.CategoryRow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Image
import android.graphics.Bitmap
import kotlinx.coroutines.ensureActive
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.magnifier
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.scan.ScanWhy153
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.scan.Perspective
import io.github.karlagathon.signumpdf.scan.QuadDetector
import io.github.karlagathon.signumpdf.scan.ScanEnhance
import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.scan.ScanSession
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.ActionTile
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import java.io.File
import kotlin.math.roundToInt

/** What is being scanned: a normal page, an ID / plastic card (front + back on one A4 page) or a book (two pages). */
enum class ScanKind { DOCUMENT, CARD, BOOK, WHITEBOARD, BUSINESS, PASSPORT,
    /** 1.5.9: only read, never a page of a scan */ QR }

/** Analyse the oriented photo independently of the live camera. The full JPEG is retained;
 * the best bounded analysis resolution is refined against its native-resolution edges. */
/**
 * beta.28 (Diagnostics): which look Auto picks for a new page, worked out once on a small copy in the background
 * (never on the camera's time); counts only, no pictures.
 */
/**
 * beta.28: a strip of blanket, carpet or wood left beside the page in the crop is cut off (PaperBounds: paper is
 * smooth, those backgrounds are textured). Documents only; the crop only gets smaller, never larger.
 */
private fun trimBackground(file: File, crop: FloatArray): FloatArray = runCatching {
    if (crop.contentEquals(Perspective.FULL)) return crop
    val small = PdfTools.loadBitmapOriented(file.path, 800) ?: return crop
    try {
        val flat = Perspective.warp(small, crop)
        try {
            val px = IntArray(flat.width * flat.height).also { flat.getPixels(it, 0, flat.width, 0, 0, flat.width, flat.height) }
            val f = io.github.karlagathon.signumpdf.scan.PaperBounds.find(px, flat.width, flat.height)
            if (!io.github.karlagathon.signumpdf.scan.PaperBounds.cuts(f)) crop else {
                val shrunk = io.github.karlagathon.signumpdf.scan.PaperBounds.shrink(crop, f).takeIf { CropGeometry.valid(it) } ?: crop
                // 1.4.3 (owner's diagnostics 16.12.2026: every strip cut was followed by CROP_CUTS_PRINT): a "strip"
                // whose removal makes the crop cut through print was print, not blanket — the crop stays as it was
                val sw = small.width; val sh = small.height
                val spx = IntArray(sw * sh).also { small.getPixels(it, 0, sw, 0, 0, sw, sh) }
                val cc = io.github.karlagathon.signumpdf.scan.CropCheck
                if (shrunk !== crop && cc.sidesCuttingPrint(spx, sw, sh, shrunk) > cc.sidesCuttingPrint(spx, sw, sh, crop)) {
                    Diagnostics.mark("STRIP_CUT_SKIPPED_PRINT")
                    crop
                } else {
                    Diagnostics.scanEvent(Diagnostics.ScanEvent.BACKGROUND_STRIP_CUT)
                    shrunk
                }
            }
        } finally { if (flat !== small) flat.recycle() }
    } finally { small.recycle() }
}.getOrDefault(crop)

/** a few millimetres more on every side that is paper; never onto the table (CropCheck.paperMargin) */
private fun withPaperMargin(file: File, crop: FloatArray): FloatArray = runCatching {
    if (crop.contentEquals(Perspective.FULL)) return crop
    val small = PdfTools.loadBitmapOriented(file.path, 900) ?: return crop
    try {
        val w = small.width; val h = small.height
        val px = IntArray(w * h).also { small.getPixels(it, 0, w, 0, 0, w, h) }
        io.github.karlagathon.signumpdf.scan.CropCheck.paperMargin(px, w, h, crop, 0.012f).takeIf { CropGeometry.valid(it) } ?: crop
    } finally { small.recycle() }
}.getOrDefault(crop)

/**
 * 15.12.2026 (owner, 2nd report: "Auto-detect edges finds it, the automatic crop does not"): when the photo's own
 * detection (the same one as the Auto-detect edges button) found a larger outline around the live one, the live
 * outline was kept (it could have been a table edge or a second sheet). Now the pixels decide: the photo's outline
 * is taken unless IT cuts through print while the live one does not.
 */
private fun preferDetected(file: File, choice: io.github.karlagathon.signumpdf.scan.CropDecision.Result, photo: FloatArray?,
                           live: FloatArray?): io.github.karlagathon.signumpdf.scan.CropDecision.Result = runCatching {
    if (photo == null || live == null || choice.source == "capture") return choice
    val cd = io.github.karlagathon.signumpdf.scan.CropDecision
    if (cd.area(photo) < cd.area(live) * 1.08f || cd.cornersInside(live, photo, 0.03f) < 3) return choice
    val small = PdfTools.loadBitmapOriented(file.path, 900) ?: return choice
    try {
        val w = small.width; val h = small.height
        val px = IntArray(w * h).also { small.getPixels(it, 0, w, 0, 0, w, h) }
        val cutPhoto = io.github.karlagathon.signumpdf.scan.CropCheck.sidesCuttingPrint(px, w, h, photo)
        val cutLive = io.github.karlagathon.signumpdf.scan.CropCheck.sidesCuttingPrint(px, w, h, live)
        if (cutPhoto > 0 && cutLive == 0) choice else {
            Diagnostics.mark("CROP_PHOTO_OUTLINE_PREFERRED")
            io.github.karlagathon.signumpdf.scan.CropDecision.Result(photo, false, "capture")
        }
    } finally { small.recycle() }
}.getOrDefault(choice)

/**
 * 1.4.3 (owner 16.12.2026, two sheets side by side: "if Auto-detect edges can find it, why doesn't the scan do it
 * itself?"): the automatic crop cut through the print of both sheets while the Auto-detect edges button found the
 * page at once. The button takes the photo's own outline even when a second sheet makes it "ambiguous"; the
 * automatic path dropped it and kept the wrong live outline. Now, for paper (never ID cards/passports/business
 * cards), when the automatic crop cuts print or is uncertain, the button's outline (same detection, same
 * refinement) is used if it cuts no print. Returns null to keep the automatic crop.
 */
internal fun sameAsAutoDetect(file: File, kind: ScanKind, photo: FloatArray?, crop: FloatArray, uncertain: Boolean): FloatArray? = runCatching {
    // 1.4.3 (owner, 2nd test 16.12.2026: dim light, grey table rows — the print check missed the narrow table box):
    // for paper the automatic crop IS the Auto-detect edges result (same detection, same refinement), always. The
    // only exception: that outline is a small box inside the automatic crop (a table or text block), then the larger
    // crop stays. [uncertain] is kept for the callers' logs only.
    if (kind.idDocument || kind == ScanKind.BUSINESS || photo == null) return null
    if (!CropGeometry.valid(photo) || io.github.karlagathon.signumpdf.scan.CropDecision.area(photo) < .04f) return null
    val started = android.os.SystemClock.elapsedRealtime()
    val edges = io.github.karlagathon.signumpdf.scan.CaptureEdges.refine(file, photo)
    if (!CropGeometry.valid(edges)) { Diagnostics.mark("CROP_AUTO_DETECT_REJECTED_INVALID"); return null }
    val cd = io.github.karlagathon.signumpdf.scan.CropDecision
    if (!crop.contentEquals(Perspective.FULL) && cd.cornerShift(crop, edges) < 0.012f) return null   // already the same
    if (!cd.preferAutoDetect(crop, edges, full = crop.contentEquals(Perspective.FULL))) {
        Diagnostics.mark("CROP_AUTO_DETECT_REJECTED_INNER_BOX")
        return null
    }
    Diagnostics.mark("CROP_SAME_AS_AUTO_DETECT")
    Diagnostics.mark("CROP_AUTO_DETECT_MS_" + ((android.os.SystemClock.elapsedRealtime() - started) / 100 * 100))
    Diagnostics.mark("CROP_LIVE_VS_PHOTO_SHIFT_" + (cd.cornerShift(crop, edges) * 100).toInt() + "PCT")
    edges
}.getOrNull()

/**
 * 15.12.2026 (owner: the camera showed the whole page, the preview cut into it): a crop whose sides run through
 * print lies inside the page. Then the larger outlines that were seen ([wider], e.g. the live outline) are tried —
 * the first that contains the crop and cuts no print wins; if none does, the whole photo trimmed by PaperBounds is
 * used. Returns the crop and whether the user should check it.
 */
private fun guardInsidePage(file: File, crop: FloatArray, wider: List<FloatArray?>): Pair<FloatArray, Boolean> = runCatching {
    if (crop.contentEquals(Perspective.FULL)) return crop to false
    val small = PdfTools.loadBitmapOriented(file.path, 900) ?: return crop to false
    try {
        val w = small.width; val h = small.height
        val px = IntArray(w * h).also { small.getPixels(it, 0, w, 0, 0, w, h) }
        if (io.github.karlagathon.signumpdf.scan.CropCheck.sidesCuttingPrint(px, w, h, crop) == 0) return crop to false
        Diagnostics.mark("CROP_CUTS_PRINT")
        val area = io.github.karlagathon.signumpdf.scan.CropDecision.area(crop)
        wider.filterNotNull().filter { CropGeometry.valid(it) && io.github.karlagathon.signumpdf.scan.CropDecision.area(it) > area * 1.1f &&
            io.github.karlagathon.signumpdf.scan.CropDecision.cornersInside(crop, it, 0.03f) >= 3 }
            .firstOrNull { io.github.karlagathon.signumpdf.scan.CropCheck.sidesCuttingPrint(px, w, h, it) == 0 }
            ?.let { Diagnostics.mark("CROP_WIDENED_TO_PAGE"); return it to false }
        val whole = trimBackground(file, Perspective.FULL.copyOf().let { CropGeometry.expand(it, 0.98f) })
        Diagnostics.mark("CROP_WHOLE_PHOTO")
        whole to true
    } finally { small.recycle() }
}.getOrDefault(crop to false)

private fun logAutoLook(scope: kotlinx.coroutines.CoroutineScope, page: ScanPage) {
    if (page.filter != ScanFilter.AUTO) return
    scope.launch(Dispatchers.Default) {
        runCatching {
            val small = PdfTools.loadBitmapOriented(page.file.path, 480) ?: return@runCatching
            val flat = Perspective.warp(small, page.crop)
            try {
                val px = IntArray(flat.width * flat.height).also { flat.getPixels(it, 0, flat.width, 0, 0, flat.width, flat.height) }
                val look = io.github.karlagathon.signumpdf.scan.ScanEnhance.resolveAuto(px, flat.width, flat.height, card = page.kind.idDocument)
                Diagnostics.scanEvent(when (look) {
                    ScanFilter.DOCUMENT_CLEAN -> Diagnostics.ScanEvent.AUTO_LOOK_CLEAN
                    ScanFilter.SHADOW_FREE -> Diagnostics.ScanEvent.AUTO_LOOK_SHADOW_FREE
                    ScanFilter.DOCUMENT_COLOR, ScanFilter.SMART_BW -> Diagnostics.ScanEvent.AUTO_LOOK_COLOUR
                    ScanFilter.PHOTO -> Diagnostics.ScanEvent.AUTO_LOOK_PHOTO
                    else -> Diagnostics.ScanEvent.AUTO_LOOK_OTHER
                })
            } finally { if (flat !== small) flat.recycle(); small.recycle() }
        }
    }
}

/**
 * beta.26: the work of a capture that may run after the camera has moved on — edges on the full photo (models
 * included), the final crop, the colour rule (a page with printed colour keeps colour) and the card-shape rule.
 * Returns the crop, the look and whether the crop should be checked by the user.
 */
private fun finishInBackground(source: File, kind: ScanKind, live: FloatArray, liveAspect: Float,
                               startFilter: ScanFilter): Triple<FloatArray, ScanFilter, Boolean> {
    val photo = io.github.karlagathon.signumpdf.scan.FairScanModel(App.appCtx).use { detectCapturedPage(source, kind, it) }
    val liveOk = io.github.karlagathon.signumpdf.scan.CaptureEdges.mapLive(source, live, liveAspect)
    val choice = preferDetected(source, io.github.karlagathon.signumpdf.scan.CropDecision.decide(photo.corners.takeUnless { photo.ambiguous }, liveOk),
        photo.corners, liveOk)
    val fit = choice.corners?.let { io.github.karlagathon.signumpdf.scan.CaptureEdges.fit(source, it) }
    val (guarded, guardCut) = guardInsidePage(source, trimBackground(source, fit?.corners ?: liveOk ?: live), listOf(liveOk, photo.corners))
    val doubtful = guardCut || choice.uncertain || (choice.source == "live" && (fit?.supportedSides ?: 0) < 3)
    // 1.4.3: when in doubt, the Auto-detect edges outline (if it cuts no print)
    val detected = sameAsAutoDetect(source, kind, photo.corners, guarded, doubtful)
    val crop0 = detected ?: guarded
    // 15.12.2026 (owner: "pomjeri par milimetara na svim uglovima, previše odsiječe"): a few millimetres of margin
    val crop = withPaperMargin(source, crop0)
    val uncertain = detected == null && doubtful
    val bwStart = startFilter == ScanFilter.DOCUMENT_BW || startFilter == ScanFilter.DOCUMENT_BW_EXPLICIT ||
        startFilter == ScanFilter.DOCUMENT_CLEAN || startFilter == ScanFilter.BW
    val small = PdfTools.loadBitmapOriented(source.path, 640) ?: return Triple(crop, startFilter, uncertain)
    try {
        val ratio = run {
            fun d(a: Int, b: Int) = kotlin.math.hypot(((crop[a * 2] - crop[b * 2]) * small.width).toDouble(),
                ((crop[a * 2 + 1] - crop[b * 2 + 1]) * small.height).toDouble())
            val w = (d(0, 1) + d(3, 2)) / 2; val h = (d(0, 3) + d(1, 2)) / 2
            maxOf(w, h) / minOf(w, h).coerceAtLeast(1.0)
        }
        if (ratio in 1.48..1.75) return Triple(crop, ScanFilter.AUTO, uncertain)
        // 1.4.7 (owner 21.12.2026): every paper document page gets the same paper-white look (photos stay photos)
        val paperDoc = kind == ScanKind.DOCUMENT && (startFilter == ScanFilter.AUTO || (bwStart && startFilter != ScanFilter.DOCUMENT_BW_EXPLICIT))
        if (!bwStart && !paperDoc) return Triple(crop, startFilter, uncertain)
        val flat = Perspective.warp(small, crop)
        try {
            val px = IntArray(flat.width * flat.height).also { flat.getPixels(it, 0, flat.width, 0, 0, flat.width, flat.height) }
            if (paperDoc) {
                val photo = io.github.karlagathon.signumpdf.scan.ScanEnhance.resolveAuto(px, flat.width, flat.height) == ScanFilter.PHOTO
                Diagnostics.mark(if (photo) "LOOK_PHOTO_KEPT" else "LOOK_PAPER_WHITE")
                return Triple(crop, if (photo) startFilter else ScanFilter.SMART_BW, uncertain)
            }
            val colour = (io.github.karlagathon.signumpdf.scan.ScanEnhance.hasPrintedColour(px) || io.github.karlagathon.signumpdf.scan.ScanEnhance.hasColouredInk(px))
            Diagnostics.scanEvent(if (colour) Diagnostics.ScanEvent.LOOK_COLOUR_KEPT else Diagnostics.ScanEvent.LOOK_BW)
            return Triple(crop, if (colour) ScanFilter.SMART_BW else startFilter, uncertain)
        } finally { if (flat !== small) flat.recycle() }
    } finally { small.recycle() }
}

internal fun detectCapturedPage(file: File, kind: ScanKind, fairScan: io.github.karlagathon.signumpdf.scan.FairScanModel? = null): OpenCvScanner.Detection =
    io.github.karlagathon.signumpdf.diagnostics.Diag2.span("final_corner_detection") { span ->
        detectCapturedPage0(file, kind, fairScan).also { d ->
            // 1.4.5 Diagnostics 2.0: the actual decision of the final corner pipeline (codes and numbers only)
            io.github.karlagathon.signumpdf.diagnostics.Diag2.decision("final_corners", if (d.corners != null) "pipeline" else null,
                d.quality.name, "profile" to kind.name, "corners" to d.corners, "span" to span.id)
        }
    }

private fun detectCapturedPage0(file: File, kind: ScanKind, fairScan: io.github.karlagathon.signumpdf.scan.FairScanModel? = null): OpenCvScanner.Detection {
    val profile = OpenCvScanner.Profile.valueOf(kind.name)
    if (!OpenCvScanner.initialize()) return OpenCvScanner.Detection(null, OpenCvScanner.Quality.NO_BOUNDARY, null)
    var last = OpenCvScanner.Detection(null, OpenCvScanner.Quality.NO_BOUNDARY, null)
    var attemptedYolo = false
    // 1.4.6 item 7 (owner 21.12.2026): FastViT SA24 first for paper documents — only with enough free memory, at most
    // 1.5 s. When it finds nothing, or clearly disagrees with DocAligner T8, the 1.4.5 chain below decides as before.
    if (kind == ScanKind.DOCUMENT && io.github.karlagathon.signumpdf.data.Prefs.atlasDetectors &&
        io.github.karlagathon.signumpdf.scan.Atlas146.Sa24.roomFor(App.appCtx)) run {
        val small = PdfTools.loadBitmapOriented(file.path, 1024) ?: return@run
        try {
            val sa = io.github.karlagathon.signumpdf.scan.Atlas146.Sa24.detect(App.appCtx, small)
            if (sa == null) {
                Diagnostics.mark("SA24_NO_RESULT")
                // 1.4.7: SA24 often finds nothing on white paper on a light table — LEAN (10 ms) is asked on the photo too
                val lean = io.github.karlagathon.signumpdf.scan.Atlas146.Lean.detect(App.appCtx, small)
                if (lean != null) {
                    val t8 = io.github.karlagathon.signumpdf.scan.DocAlignerModel.detect(App.appCtx, small)
                        ?.takeIf { it.confidence >= .55f && io.github.karlagathon.signumpdf.scan.CropGeometry.valid(it.corners) }
                    if (t8 == null || io.github.karlagathon.signumpdf.scan.Atlas146.maxShift(lean.corners, t8.corners) <= .06f) {
                        Diagnostics.mark("LEAN_PHOTO_USED"); return OpenCvScanner.Detection(lean.corners, OpenCvScanner.Quality.READY, null)
                    }
                    Diagnostics.mark("LEAN_PHOTO_DISAGREES_T8")
                }
                return@run
            }
            val t8 = io.github.karlagathon.signumpdf.scan.DocAlignerModel.detect(App.appCtx, small)
                ?.takeIf { it.confidence >= .55f && io.github.karlagathon.signumpdf.scan.CropGeometry.valid(it.corners) }
            if (t8 != null && io.github.karlagathon.signumpdf.scan.Atlas146.maxShift(sa.corners, t8.corners) > .06f) {
                Diagnostics.mark("SA24_DISAGREES_T8"); return@run
            }
            Diagnostics.mark("SA24_USED")
            return OpenCvScanner.Detection(sa.corners, OpenCvScanner.Quality.READY, null)
        } finally { small.recycle() }
    } else if (kind == ScanKind.DOCUMENT && io.github.karlagathon.signumpdf.data.Prefs.atlasDetectors) Diagnostics.mark("SA24_SKIPPED_MEMORY")
    // beta.23: DocAligner first — four corner heatmaps on a 1024 px picture; trusted when every corner is clear.
    // The corners are refined on the full photo afterwards (CaptureEdges.fit), like any other outline.
    run {
        val small = PdfTools.loadBitmapOriented(file.path, 1024) ?: return@run
        try {
            val found = io.github.karlagathon.signumpdf.scan.DocAlignerModel.detect(App.appCtx, small)
            when {
                found == null -> Diagnostics.scanEvent(Diagnostics.ScanEvent.DOCALIGNER_MISSING)
                found.confidence >= .55f && io.github.karlagathon.signumpdf.scan.CropGeometry.valid(found.corners) &&
                    io.github.karlagathon.signumpdf.scan.CropDecision.area(found.corners) > .02f -> {
                    Diagnostics.scanEvent(Diagnostics.ScanEvent.DOCALIGNER_USED)
                    return OpenCvScanner.Detection(found.corners, OpenCvScanner.Quality.READY, null)
                }
                else -> Diagnostics.scanEvent(Diagnostics.ScanEvent.DOCALIGNER_UNSURE)
            }
        } finally { small.recycle() }
    }
    // beta.21 (diagnostics 14.12.2026: 2.1 s per shot): start at 1600 px — CaptureEdges.fit refines the corners on the
    // full photo afterwards, so the first pass does not need 2400 px
    for (maxSide in intArrayOf(1600, 1000)) {
        val sample = PdfTools.loadBitmapOriented(file.path, maxSide)
            ?: throw IllegalArgumentException("Invalid capture image")
        try {
            if (minOf(sample.width, sample.height) <= 16) return last
            val pixels = IntArray(sample.width * sample.height)
            sample.getPixels(pixels, 0, sample.width, 0, 0, sample.width, sample.height)
            val mask = fairScan?.mask(pixels, sample.width, sample.height)
            if (maxSide == 1600) Diagnostics.scanEvent(if (mask != null) Diagnostics.ScanEvent.FAIRSCAN_MASK_USED else Diagnostics.ScanEvent.FAIRSCAN_MISSING)
            val detected = OpenCvScanner.analyze(QuadDetector.luminance(pixels), sample.width, sample.height, pixels, profile, mask)
            Diagnostics.scanEvent(when {
                detected.corners == null -> Diagnostics.ScanEvent.OPENCV_NOTHING
                detected.ambiguous -> Diagnostics.ScanEvent.OPENCV_AMBIGUOUS
                else -> Diagnostics.ScanEvent.OPENCV_FOUND
            })
            if (detected.corners != null && !detected.ambiguous && !detected.reviewOuterBoundary) return detected
            if (!attemptedYolo) {
                attemptedYolo = true
                Diagnostics.scanEvent(Diagnostics.ScanEvent.YOLO_TRIED)
                val yolo = YoloDocumentModel.refine(App.appCtx, sample, profile, fairScan)
                Diagnostics.scanEvent(if (yolo?.corners != null) Diagnostics.ScanEvent.YOLO_USED else Diagnostics.ScanEvent.YOLO_NO_RESULT)
                yolo
                    ?.takeIf { proposed ->
                        val initial = detected.corners
                        val outside = proposed.corners
                        !proposed.ambiguous && (initial == null || detected.ambiguous ||
                            (outside != null && CropGeometry.surroundsPartial(initial, outside)))
                    }?.let { return it }
            }
            // The shape hint requests one model check. Keep a well-supported still
            // candidate so it can also be compared with the camera outline.
            if (detected.goodQuality && !detected.ambiguous && detected.corners != null) return detected
            if (last.corners == null || detected.corners != null) last = detected
        } finally { sample.recycle() }
    }
    return last
}

/**
 * One scanned page. The original photo stays untouched; corners (TL, TR, BR, BL normalized), rotation and the
 * look ([filter]) are applied when the PDF is made. A card page also carries the back side.
 */
data class ScanPage(
    val file: File,
    val rotation: Int = 0,
    val crop: FloatArray = Perspective.FULL.copyOf(),
    val filter: ScanFilter = ScanFilter.AUTO,
    val back: File? = null,
    val backCrop: FloatArray = Perspective.FULL.copyOf(),
    val kind: ScanKind = ScanKind.DOCUMENT,
    /** high quality: larger image in the PDF (bigger file) */
    val high: Boolean = false,
    /** the corners were not found automatically */
    val noEdges: Boolean = false,
    val recipe: Int = 0,
    /** brightness / contrast after the filter, -100..100 (0 = neutral); the original photo is never changed */
    val brightness: Int = 0,
    val contrast: Int = 0,
    /** 1.2.4: strength of the look, 0..100 (blend with the photo) */
    val strength: Int = 100,
    val cardScale: Int = 100,
    val backEdits: ScanSideEdits? = null,
    /** 1.4.9 idea 2: a saved signature placed on the page ("id|x|y|w", fractions of the finished page) */
    val sign: String? = null,
)

private fun ScanPage.toStore() = ScanSession.Page(file.absolutePath, rotation, crop, filter.name, back?.absolutePath, backCrop, kind.name, high, recipe,
    brightness = brightness, contrast = contrast, strength = strength, cardScale = cardScale, backEdits = backEdits, sign = sign)
private fun ScanSession.Page.toPage() = ScanPage(File(file), rotation, crop, ScanFilter.restore(filter),
    back?.let { File(it) }, backCrop, runCatching { ScanKind.valueOf(kind) }.getOrDefault(ScanKind.DOCUMENT), high, recipe = recipe,
    brightness = brightness, contrast = contrast, strength = strength, cardScale = cardScale, backEdits = backEdits, sign = sign)

private fun ScanPage.edits() = ScanSideEdits(rotation, filter.name, recipe, brightness, contrast, strength)

private fun ScanPage.withEdits(edits: ScanSideEdits) = copy(rotation = edits.rotation,
    filter = ScanFilter.restore(edits.filter), recipe = edits.recipe, brightness = edits.brightness,
    contrast = edits.contrast, strength = edits.strength)

internal fun ScanPage.cardSide(rear: Boolean): ScanPage =
    if (rear && back != null) copy(file = back, crop = backCrop, back = null, backEdits = null)
        .withEdits(backEdits ?: edits())
    else copy(back = null, backEdits = null)

internal fun ScanPage.replaceCardSide(rear: Boolean, side: ScanPage): ScanPage =
    if (rear) copy(back = side.file, backCrop = side.crop, backEdits = side.edits())
    else side.copy(back = back, backCrop = backCrop, backEdits = backEdits ?: edits().takeIf { back != null },
        cardScale = cardScale)

private fun ScanPage.retakeCardSide(rear: Boolean, shot: ScanPage): ScanPage {
    val old = cardSide(rear).edits()
    val updated = if (rear && back == null) shot else shot.withEdits(old.copy(recipe = shot.recipe))
    return replaceCardSide(rear, updated)
}

private fun straight(f: File, crop: FloatArray, rotation: Int, maxSide: Int, internal: Boolean): Bitmap? {
    val src = PdfTools.loadBitmapOriented(f.absolutePath, maxSide) ?: return null
    var bmp = if (internal) OpenCvScanner.rectify(src, crop) else Perspective.warp(src, crop)
    if (bmp !== src) src.recycle()
    if (rotation != 0) {
        val upright = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }, true)
        if (upright !== bmp) bmp.recycle()
        bmp = upright
    }
    return bmp
}

/** longest side of the review image (1.3.7 beta.2) */
private const val PREVIEW_MAX = 4096

internal data class ScanRender(val bitmap: Bitmap, val fallback: Boolean, val binary: Boolean)

/** applies a 1.2.4 look to a rendered page (new bitmap; the input is recycled when it is not reused) */
private fun finishLook(b: Bitmap, filter: ScanFilter, whiteboardCurve: Boolean, sharpen: Boolean, original: Bitmap?): Bitmap {
    val w = b.width; val h = b.height
    val px = IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h) }
    io.github.karlagathon.signumpdf.scan.ScanLooks.finish(px, filter, whiteboardCurve)
    if (original != null && (filter == ScanFilter.DOCUMENT_COLOR || filter == ScanFilter.SHADOW_FREE)) {
        val row = IntArray(w)
        for (y in 0 until h) {
            original.getPixels(row, 0, w, 0, y, w, 1)
            io.github.karlagathon.signumpdf.scan.ScanLooks.preserveColourInk(px, row, y * w)
        }
    }
    if (sharpen) io.github.karlagathon.signumpdf.scan.ScanLooks.sharpenColor(px, w, h)
    val out = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    b.recycle()
    return out
}

/** Filtered page plus the optional brightness / contrast adjustment (applied once, on the rendered copy). */
internal fun renderScanPage(page: ScanPage, maxSide: Int = Int.MAX_VALUE, composeCard: Boolean = true): ScanRender? {
    val r = renderScanPage0(page, maxSide, composeCard) ?: return null
    val spec = page.sign?.let(SignSpec149::parse) ?: return r
    // 1.4.9 idea 2: the signature is drawn on the finished page (the original photo is never changed)
    val sig = io.github.karlagathon.signumpdf.sign.SignatureVault.loadBitmap(spec.id) ?: return r
    val out = if (r.bitmap.isMutable) r.bitmap else r.bitmap.copy(Bitmap.Config.ARGB_8888, true).also { r.bitmap.recycle() }
    val w = spec.w * out.width
    val h = w * sig.height / sig.width.coerceAtLeast(1)
    val left = spec.x * out.width; val top = spec.y * out.height
    android.graphics.Canvas(out).drawBitmap(sig, null, android.graphics.RectF(left, top, left + w, top + h),
        android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG or android.graphics.Paint.ANTI_ALIAS_FLAG))
    return ScanRender(out, r.fallback, false)
}

/** 1.4.9: "id|x|y|w" — where a signature sits on a scanned page, as fractions of the page */
internal data class SignSpec149(val id: String, val x: Float, val y: Float, val w: Float) {
    fun encode() = "$id|$x|$y|$w"
    companion object {
        fun parse(v: String): SignSpec149? = runCatching {
            val p = v.split('|'); require(p.size == 4)
            SignSpec149(p[0], p[1].toFloat().coerceIn(0f, 1f), p[2].toFloat().coerceIn(0f, 1f), p[3].toFloat().coerceIn(.03f, 1f))
        }.getOrNull()
    }
}

private fun renderScanPage0(page: ScanPage, maxSide: Int, composeCard: Boolean): ScanRender? {
    if (composeCard && page.kind == ScanKind.CARD) return renderIdSheet(page, maxSide)

    var base = renderScanPageBase(page, maxSide) ?: return null
    if (page.strength < 100 && page.filter != ScanFilter.ORIGINAL) {
        // 1.2.4: weaker look = blend with the plain photo (same geometry, rendered from the kept original)
        val plain = renderScanPageBase(page.copy(filter = ScanFilter.ORIGINAL), maxSide)
        if (plain != null && plain.bitmap.width == base.bitmap.width && plain.bitmap.height == base.bitmap.height) {
            val w = base.bitmap.width; val h = base.bitmap.height
            val look = IntArray(w * h).also { base.bitmap.getPixels(it, 0, w, 0, 0, w, h) }
            val orig = IntArray(w * h).also { plain.bitmap.getPixels(it, 0, w, 0, 0, w, h) }
            io.github.karlagathon.signumpdf.scan.ScanLooks.blend(look, orig, page.strength)
            base.bitmap.recycle(); plain.bitmap.recycle()
            base = ScanRender(Bitmap.createBitmap(look, w, h, Bitmap.Config.ARGB_8888), base.fallback, false)
        } else plain?.bitmap?.recycle()
    }
    if (page.brightness == 0 && page.contrast == 0) return base
    val source = base.bitmap
    val w = source.width; val h = source.height
    val pixels = IntArray(w * h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)
    source.recycle()
    io.github.karlagathon.signumpdf.scan.ScanAdjust.apply(pixels, page.brightness, page.contrast)
    return ScanRender(Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888), base.fallback,
        base.binary && io.github.karlagathon.signumpdf.scan.ScanAdjust.isBinary(pixels))
}

/** a card side, full resolution, landscape (a portrait crop is turned like on the A4 preview) */
private fun renderCardSide(side: ScanPage, maxSide: Int): ScanRender? {
    val result = renderScanPage(side, maxSide, composeCard = false) ?: return null
    val bitmap = result.bitmap
    val turned = if (side.rotation == 0 && bitmap.height > bitmap.width) {
        val rotated = try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height,
                android.graphics.Matrix().apply { postRotate(90f) }, true)
        } finally { bitmap.recycle() }
        result.copy(bitmap = rotated)
    } else result
    return result.copy(bitmap = finishCard(turned.bitmap), binary = turned.binary)
}

/**
 * beta.16 (owner test 14.12.2026, driving licence on a black laptop): a thin black strip stayed on one side of the
 * back, the back came out 3.5 % too wide (tilted shot) and the round card corners showed the black background.
 * Now every card side: (1) loses a dark outside strip, also with the Original look, (2) gets the real ID-1 shape
 * 85.6 x 54 mm when it is within 10 % of it, (3) has its round corners (r = 3.18 mm) made transparent.
 */
private fun finishCard(input: Bitmap): Bitmap {
    var bmp = input
    runCatching { OpenCvScanner.cleanExterior(bmp, card = true) }.getOrNull()?.let { if (it !== bmp) { bmp.recycle(); bmp = it } }
    // 1.5.7: a strip of the table around the card, whatever colours they have
    runCatching {
        val k = minOf(1f, 900f / maxOf(bmp.width, bmp.height)); val sw = (bmp.width * k).roundToInt(); val sh = (bmp.height * k).roundToInt()
        val small = Bitmap.createScaledBitmap(bmp, sw, sh, true)
        val px = IntArray(sw * sh).also { small.getPixels(it, 0, sw, 0, 0, sw, sh) }
        if (small !== bmp) small.recycle()
        val r = io.github.karlagathon.signumpdf.scan.CardRim157.of(px, sw, sh).map { (it / k).roundToInt() }
        if (r.any { it > 0 }) Bitmap.createBitmap(bmp, r[0], r[1], bmp.width - r[0] - r[2], bmp.height - r[1] - r[3]) else bmp
    }.getOrNull()?.let { if (it !== bmp) { bmp.recycle(); bmp = it } }
    val card = 85.6f / 53.98f
    val ratio = bmp.width.toFloat() / bmp.height
    val target = if (ratio >= 1f) card else 1f / card
    if (kotlin.math.abs(ratio / target - 1f) in 0.004f..0.10f) {
        val w = bmp.width; val h = (w / target).roundToInt().coerceAtLeast(2)
        val fixed = Bitmap.createScaledBitmap(bmp, w, h, true)
        if (fixed !== bmp) { bmp.recycle(); bmp = fixed }
    }
    val out = if (bmp.isMutable && bmp.config == Bitmap.Config.ARGB_8888) bmp
        else bmp.copy(Bitmap.Config.ARGB_8888, true).also { bmp.recycle() }
    // beta.22 (owner ID test 14.12.2026, dim yellow room light): auto levels per colour channel — the darkest 1 %
    // goes to near black and the brightest 1 % to near white in each channel. This brightens a dim photo and removes
    // the yellow / teal cast of the light in one step, like a print-ready scan. Gains are limited (max 2.2x).
    runCatching {
        val sw = 200; val sh = (sw * out.height / out.width.toFloat()).toInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(out, sw, sh, true)
        val px = IntArray(sw * sh).also { small.getPixels(it, 0, sw, 0, 0, sw, sh) }
        if (small !== out) small.recycle()
        fun level(shift: Int): Pair<Float, Float> {
            val v = px.map { it shr shift and 255 }.sorted()
            return v[(v.size * .01).toInt()].toFloat() to v[(v.size * .99).toInt().coerceAtMost(v.size - 1)].toFloat()
        }
        val ch = listOf(level(16), level(8), level(0))
        val scale = FloatArray(3); val offset = FloatArray(3)
        for (i in 0..2) {
            val (lo, hi) = ch[i]
            val k = (242f / (hi - lo).coerceAtLeast(40f)).coerceIn(.9f, 2.2f)
            scale[i] = k; offset[i] = 8f - lo * k
        }
        if (scale.any { it > 1.03f }) {
            val paint = android.graphics.Paint().apply { colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(floatArrayOf(
                scale[0], 0f, 0f, 0f, offset[0], 0f, scale[1], 0f, 0f, offset[1], 0f, 0f, scale[2], 0f, offset[2], 0f, 0f, 0f, 1f, 0f))) }
            val copy = out.copy(Bitmap.Config.ARGB_8888, false)
            android.graphics.Canvas(out).drawBitmap(copy, 0f, 0f, paint)
            copy.recycle()
        }
    }
    out.setHasAlpha(true)
    val r = 3.18f / 85.6f * maxOf(out.width, out.height)
    val clear = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
    }
    val outside = android.graphics.Path().apply {
        fillType = android.graphics.Path.FillType.INVERSE_WINDING
        addRoundRect(android.graphics.RectF(0f, 0f, out.width.toFloat(), out.height.toFloat()), r, r, android.graphics.Path.Direction.CW)
    }
    android.graphics.Canvas(out).drawPath(outside, clear)
    return out
}

/**
 * 1.3.7 beta (Master 26, item 02): the PDF of an ID card — front and back as two independent full-resolution images
 * on a portrait A4 sheet, at the same places as the preview ([IdCardLayout], 100 / 125 / 150 %). Until 1.3.6 both
 * sides were first painted onto one A4 bitmap of at most 2339 px height, so a card was only about 670 px wide.
 */
internal fun idSheetImages(page: ScanPage): List<PdfTools.SheetImage>? {
    val sides = (if (page.back == null) listOf(false) else listOf(false, true)).map(page::cardSide)
    val renders = mutableListOf<Pair<ScanPage, ScanRender>>()
    try {
        for (side in sides) renders += side to (renderCardSide(side, Int.MAX_VALUE) ?: return null)
        val boxes = IdCardLayout.place(renders.map { it.second.bitmap.width.toFloat() / it.second.bitmap.height }, page.cardScale)
        val out = boxes.zip(renders).map { (box, r) ->
            val (side, render) = r
            PdfTools.SheetImage(render.bitmap, render.binary,
                lossless = side.filter.isDocumentBw || side.filter in setOf(ScanFilter.GRAY, ScanFilter.HIGH_CONTRAST),
                quality = 0.95f, xMm = box.x, yMm = box.y, wMm = box.w, hMm = box.h)
        }
        renders.clear()
        return out
    } finally { renders.forEach { it.second.bitmap.recycle() } }
}

private fun renderIdSheet(page: ScanPage, maxSide: Int): ScanRender? {
    val sides = (if (page.back == null) listOf(false) else listOf(false, true)).map(page::cardSide)
    val renders = mutableListOf<ScanRender>()
    try {
        // 1.3.7 beta.2: the A4 preview of an ID card at 300 dpi (3508 px), sides up to 3000 px (was 2339 / 2000)
        for (side in sides) renders += renderCardSide(side, minOf(maxSide, 3000)) ?: return null
        val h = minOf(3508, maxSide).coerceAtLeast(2)
        val w = (h * IdCardLayout.WIDTH / IdCardLayout.HEIGHT).roundToInt()
        val sheet = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(sheet)
        canvas.drawColor(android.graphics.Color.WHITE)
        val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
        val boxes = IdCardLayout.place(renders.map { it.bitmap.width.toFloat() / it.bitmap.height }, page.cardScale)
        for ((box, render) in boxes.zip(renders)) {
            val x = w / IdCardLayout.WIDTH
            val y = h / IdCardLayout.HEIGHT
            canvas.drawBitmap(render.bitmap, null, android.graphics.RectF(box.x * x, box.y * y,
                (box.x + box.w) * x, (box.y + box.h) * y), paint)
        }
        return ScanRender(sheet, renders.any { it.fallback }, false)
    } finally { renders.forEach { it.bitmap.recycle() } }
}

@Synchronized private fun renderScanPageBase(page: ScanPage, maxSide: Int = Int.MAX_VALUE): ScanRender? {
    fun filter(file: File, crop: FloatArray): ScanRender? {
        val internal = page.recipe == 1
        if (internal) check(OpenCvScanner.initialize())
        var source = straight(file, crop, page.rotation, maxSide, internal) ?: return null
        // 1.2.6 S04: open book pages — straighten the bend, clean a finger from the margin (original untouched)
        if (page.kind == ScanKind.BOOK && page.filter != ScanFilter.ORIGINAL) {
            val w0 = source.width; val h0 = source.height
            val px0 = IntArray(w0 * h0).also { source.getPixels(it, 0, w0, 0, 0, w0, h0) }
            val fixed = io.github.karlagathon.signumpdf.scan.BookFlatten.cleanFingers(io.github.karlagathon.signumpdf.scan.BookFlatten.flatten(px0, w0, h0), w0, h0)
            if (fixed !== px0) {
                val nb = Bitmap.createBitmap(fixed, w0, h0, Bitmap.Config.ARGB_8888)
                source.recycle(); source = nb
            }
        }
        val ratio = maxOf(source.width, source.height).toFloat() / minOf(source.width, source.height)
        val cardLook = page.kind.idDocument || page.kind == ScanKind.BUSINESS ||
            (page.kind == ScanKind.DOCUMENT && ratio in 1.49f..1.74f &&
                !crop.contentEquals(Perspective.FULL) && (0..3).maxOf { crop[it * 2] } -
                    (0..3).minOf { crop[it * 2] } < .92f)   // beta.16: a bank card filling 73 % of the width became B&W
        if (internal) {
            val result = try {
                if (page.filter != ScanFilter.ORIGINAL && !crop.contentEquals(Perspective.FULL)) {
                    val cleaned = OpenCvScanner.cleanExterior(source, card = cardLook)
                    if (cleaned !== source) { source.recycle(); source = cleaned }
                }
                OpenCvScanner.enhance(source, page.filter, card = cardLook)
            } catch (failure: Throwable) { source.recycle(); throw failure }
            val look = if (page.filter == ScanFilter.AUTO) result.look else page.filter
            // 1.4.7: the colour-normalised page of Smart B/W gets the paper-white tone (no grey haze round text)
            if (look == ScanFilter.SMART_BW && !result.binary) {
                val b = result.bitmap; val w = b.width; val h = b.height
                val px = IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h) }
                b.setPixels(io.github.karlagathon.signumpdf.scan.ScanEnhance.paperTone(px, w, h), 0, w, 0, 0, w, h)
            }
            val separateSource = source.takeIf { it !== result.bitmap }
            try {
                if (look.isLook || look == ScanFilter.PHOTO || look == ScanFilter.WHITEBOARD) {
                    return ScanRender(finishLook(result.bitmap, look, whiteboardCurve = true,
                        // beta.22: documents were already clarified on their edges (OpenCvScanner.crisp); only
                        // photo-like looks still get the general colour sharpening
                        sharpen = page.filter == ScanFilter.AUTO && (look == ScanFilter.PHOTO || look == ScanFilter.WHITEBOARD),
                        original = separateSource), false, false)
                }
                return ScanRender(result.bitmap, result.fallback, result.binary)
            } finally { separateSource?.recycle() }
        }
        if (page.filter == ScanFilter.ORIGINAL) return ScanRender(source, false, false)
        val width = source.width
        val height = source.height
        val pixels = try {
            IntArray(width * height).also { source.getPixels(it, 0, width, 0, 0, width, height) }
        } finally {
            source.recycle()
        }
        var fallback = false
        val look = if (page.filter == ScanFilter.AUTO) ScanEnhance.resolveAuto(pixels, width, height, cardLook) else page.filter
        val result = ScanEnhance.apply(pixels, width, height, look) { fallback = true }
        if (look.isLook || look == ScanFilter.PHOTO) io.github.karlagathon.signumpdf.scan.ScanLooks.finish(result, look)
        if (look == ScanFilter.DOCUMENT_COLOR || look == ScanFilter.SHADOW_FREE) {
            io.github.karlagathon.signumpdf.scan.ScanLooks.preserveColourInk(result, pixels)
        }
        if (page.filter == ScanFilter.AUTO && look != ScanFilter.DOCUMENT_CLEAN) {
            io.github.karlagathon.signumpdf.scan.ScanLooks.sharpenColor(result, width, height)
        }
        val binary = look.isDocumentBw && result.all { it == -1 || it == 0xff000000.toInt() }
        return ScanRender(Bitmap.createBitmap(result, width, height, Bitmap.Config.ARGB_8888), fallback, binary)
    }
    return filter(page.file, page.crop)
}

@Composable
fun ScanScreen() {
    val ctx = App.appCtx
    // 1.4.6 item 7: the 83 MB SA24 session lives only while the scanner is open
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { io.github.karlagathon.signumpdf.scan.Atlas146.Sa24.release() } }
    val colors = LocalSignum.current
    val restored = remember { ScanSession.restore(ctx) }
    var pages by remember { mutableStateOf(restored.pages.map { it.toPage() }) }
    var provider by rememberSaveable { mutableStateOf(restored.provider.takeIf { restored.pages.isNotEmpty() }) }
    var chooser by rememberSaveable { mutableStateOf(restored.pages.isEmpty() && !restored.needsReview) }
    var internalCamera by rememberSaveable { mutableStateOf(false) }
    var continuous by rememberSaveable { mutableStateOf(false) }
    // 1.5.8: "Šta skeniraš?" — opened at the start, from the name in the camera and by "continue"
    // 0 = closed, 1 = at the start, 2 = from the camera, 3 = "continue"
    var kinds158 by rememberSaveable { mutableIntStateOf(0) }
    var scanKind by rememberSaveable { mutableStateOf(ScanKind.DOCUMENT) }
    var reviewRecovery by rememberSaveable { mutableStateOf(restored.needsReview) }
    var selectingTarget by rememberSaveable { mutableStateOf<Int?>(null) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var backOf by rememberSaveable { mutableStateOf<String?>(null) }
    var replacement by rememberSaveable { mutableStateOf<Int?>(null) }
    var capturing by rememberSaveable { mutableStateOf(false) }
    var googlePrompt by rememberSaveable { mutableStateOf(false) }
    var googleKind by rememberSaveable { mutableStateOf(ScanKind.DOCUMENT) }
    var googleBack by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSave by rememberSaveable { mutableStateOf(false) }
    var googleError by remember { mutableStateOf<Int?>(null) }
    var leaveDialog by remember { mutableStateOf(false) }
    var filterDraft by rememberSaveable { mutableStateOf<ScanFilter?>(null) }
    var savedPages by remember { mutableStateOf<List<ScanPage>?>(null) }
    var savedLayout by remember { mutableStateOf<PdfTools.PageLayout?>(null) }
    var documentReady by rememberSaveable { mutableStateOf(false) }
    var readyName by rememberSaveable { mutableStateOf("") }
    var blankCandidates by remember { mutableStateOf<List<Int>?>(null) }
    var removedBlanks by remember { mutableStateOf<List<ScanPage>?>(null) }
    var discardDialog by remember { mutableStateOf(false) }
    var layoutDialog by remember { mutableStateOf(false) }
    var crop by remember { mutableStateOf(false) }
    var fullPreview by rememberSaveable { mutableStateOf(false) }
    var imageExport by remember { mutableStateOf<Boolean?>(null) }
    /** next update: pages whose best picture is still a bit blurry — the review offers a retake, nothing is blocked */
    var softPages by rememberSaveable { mutableStateOf(setOf<String>()) }
    // beta.26 (1.12): pages of a continuous scan are finished in the background, one after another
    val backgroundScope = rememberCoroutineScope()
    val backgroundLane = remember { Dispatchers.IO.limitedParallelism(1) }
    var backgroundBusy by remember { mutableIntStateOf(0) }
    var doneDialog by remember { mutableStateOf(false) }
    // 1.4.5 items 01–06: the Pages screen (grid with ticks) and "save only the ticked pages"
    /** 1.5.3: the page that was just cut out cleanly ("Papir je izrezan", gone after a moment) */
    var cutNote153 by remember { mutableStateOf<String?>(null) }
    /** 1.5.9 (his idea): the pages that were unticked — they stay in the scan and are only not saved or shared */
    var off159 by rememberSaveable { mutableStateOf(setOf<String>()) }
    var pagesOpen159 by rememberSaveable { mutableStateOf(false) }
    /** "Where should I save it?" and the document the scan is put into */
    var where159 by remember { mutableStateOf(false) }
    var last159 by remember { mutableStateOf<io.github.karlagathon.signumpdf.ui.v159.Target159?>(null) }
    var place159 by remember { mutableStateOf<io.github.karlagathon.signumpdf.data.DocumentSession?>(null) }
    /** a page number that is printed on the papers but was not scanned, and the one that is being taken now */
    var gap159 by remember { mutableStateOf<io.github.karlagathon.signumpdf.scan.PageGap159.Gap?>(null) }
    var gapOff159 by rememberSaveable { mutableStateOf("") }
    var wanted159 by remember { mutableStateOf<Int?>(null) }
    val read159 = remember { HashMap<String, io.github.karlagathon.signumpdf.scan.PageGap159.No?>() }
    var saveOnly by remember { mutableStateOf<Set<Int>?>(null) }
    /** next update: scanning from inside a document adds the pages to it ("Scan and add a page") */
    val addTo = remember { App.scanTarget.also { App.scanTarget = null } }
    // 1.2.7: instead of the "Not happy with the scan?" card, a small dot on the Filter button until filters are opened once
    var filtersSeen by remember { mutableStateOf(io.github.karlagathon.signumpdf.data.Prefs.scanFiltersSeen) }
    val selected = index.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val page = pages.getOrNull(selected)
    // 1.4.9 scan preview (owner's mockups 21.12.2026): one tool open at a time, page choice, undo, hold = original
    var tool149 by remember { mutableStateOf<String?>(null) }
    var scope149 by remember { mutableIntStateOf(Scope149.THIS) }
    var picked149 by remember { mutableStateOf(setOf<Int>()) }
    var pick149 by remember { mutableStateOf(false) }
    var editor149 by remember { mutableStateOf(false) }
    var holdOriginal149 by remember { mutableStateOf(false) }
    var history149 by remember { mutableStateOf(listOf<Pair<List<ScanPage>, Int>>()) }
    var undoBar149 by remember { mutableStateOf<String?>(null) }
    var ocrOnSave149 by rememberSaveable { mutableStateOf(false) }
    var signPick149 by remember { mutableStateOf(false) }

    fun commit(next: List<ScanPage>, at: Int) {
        ScanSession.save(ctx, next.map { it.toStore() }, provider)
        removedBlanks = null
        pages = next
        index = at
        ScanSession.prune(ctx, (next + history149.flatMap { it.first }).flatMap { listOfNotNull(it.file.absolutePath, it.back?.absolutePath) })
    }

    /** 1.4.9 idea 6: a change the user made — kept for Undo (up to 20 steps) */
    fun userCommit(next: List<ScanPage>, at: Int) {
        if (pages.isNotEmpty()) history149 = (history149 + (pages to selected)).takeLast(20)
        commit(next, at)
    }
    fun undo149() {
        val last = history149.lastOrNull() ?: return
        history149 = history149.dropLast(1)
        commit(last.first, last.second.coerceIn(0, (last.first.size - 1).coerceAtLeast(0)))
        undoBar149 = null
    }

    fun importPages(
        uris: List<android.net.Uri>, target: Int? = null, googleCapture: Boolean = false,
        kind: ScanKind = ScanKind.DOCUMENT, cardFront: String? = null,
    ) {
        App.launchBusy(App.str(R.string.loading), Diagnostics.Operation.SCAN_IMPORT) {
            val files = mutableListOf<File>()
            val before = pages
            try {
                withContext(Dispatchers.IO) {
                    for (uri in if (target == null && cardFront == null && kind == ScanKind.DOCUMENT) uris else uris.take(1)) {
                        val file = ScanSession.newFile(ctx, "g")
                        files += file
                        FileIO.copyToFile(ctx, uri, file, 40L shl 20)
                        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        android.graphics.BitmapFactory.decodeFile(file.path, bounds)
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw java.io.IOException()
                    }
                }
                val imported = withContext(Dispatchers.IO) {
                    io.github.karlagathon.signumpdf.scan.FairScanModel(ctx.applicationContext).use { model ->
                        files.map { file ->
                            val crop = if (googleCapture) null else detectCapturedPage(file, kind, model)
                                .takeUnless { it.ambiguous }?.corners
                            ScanPage(file, crop = crop ?: Perspective.FULL.copyOf(), filter = ScanFilter.AUTO, kind = kind)
                        }
                    }
                }
                if (cardFront != null) {
                    val position = before.indexOfFirst { it.file.absolutePath == cardFront }
                    require(position >= 0)
                    commit(before.toMutableList().apply {
                        set(position, before[position].retakeCardSide(true, imported.single()))
                    }, position)
                } else if (target != null && target in before.indices) {
                    withContext(Dispatchers.Default) {
                        val validated = renderScanPage(imported.single()) ?: throw java.io.IOException()
                        validated.bitmap.recycle()
                    }
                    commit(before.toMutableList().apply { set(target, if (before[target].kind == ScanKind.CARD) before[target].retakeCardSide(false, imported.single())
                        else imported.single().copy(back = before[target].back, backCrop = before[target].backCrop)) }, target)
                } else {
                    commit(before + imported, before.size)
                    if (googleCapture && kind == ScanKind.CARD) {
                        googleBack = imported.single().file.absolutePath
                        googleKind = ScanKind.CARD
                        googlePrompt = true
                    }
                }
            } finally {
                val retained = pages.flatMap { listOfNotNull(it.file, it.back) }.toSet()
                files.filterNot(retained::contains).forEach { it.delete() }
            }
        }
    }

    val importImages = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val target = replacement
        replacement = null
        val cardFront = backOf
        backOf = null
        if (uris.isNotEmpty()) {
            val kind = if (cardFront != null) ScanKind.CARD else target?.let { pages.getOrNull(it)?.kind }
                ?: ScanKind.DOCUMENT
            importPages(uris, target, kind = kind, cardFront = cardFront)
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (!capturing) return@rememberLauncherForActivityResult
        val target = replacement
        replacement = null
        capturing = false
        val cardFront = googleBack
        googleBack = null
        Diagnostics.externalScanReturned(result.resultCode == android.app.Activity.RESULT_OK)
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val uris = GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pages?.map { it.imageUri }.orEmpty()
            if (uris.isEmpty()) googleError = R.string.scan_capture_unavailable
            else importPages(uris, target, googleCapture = true, kind = googleKind, cardFront = cardFront)
        }
    }

    fun scanFormatKind() = when (scanLayout().paper) {
        PdfTools.Paper.ID_CARD -> ScanKind.CARD
        PdfTools.Paper.PASSPORT -> ScanKind.PASSPORT
        else -> ScanKind.DOCUMENT
    }

    fun capture(target: Int? = null, cardFront: String? = null, askMode: Boolean = true, confirmedGoogle: Boolean = false) {
        if (capturing || internalCamera) return
        if (provider == null) {
            // 1.3.7 beta.3 (redesign 1.7, like Adobe Scan): no "choose a scanner" screen — the scanner chosen in
            // Settings → Scanner is used, Smart = the SIGNUM scanner
            val chosen = Prefs.scannerSelection.preferred ?: ScannerProvider.SIGNUM
            try { ScanSession.save(ctx, pages.map { it.toStore() }, chosen) } catch (failure: Exception) { App.fail(failure); return }
            provider = chosen
            chooser = false
        }
        if (provider == ScannerProvider.SIGNUM) {
            if (askMode && target == null && cardFront == null) {
                // 1.3.7 beta.3 (redesign 1.7): no single / continuous question — every scan continues until "Done";
                // the document type is picked in the camera's bottom carousel
                // 1.5.8 (owner 22.12.2026): no question any more — the camera stays until "Done", an ID card ends by itself
                continuous = true
                scanKind = when (scanLayout().paper) {
                    PdfTools.Paper.ID_CARD -> ScanKind.CARD
                    PdfTools.Paper.PASSPORT -> ScanKind.PASSPORT
                    else -> if (scanKind == ScanKind.CARD || scanKind == ScanKind.PASSPORT) ScanKind.DOCUMENT else scanKind
                }
            }
            backOf = cardFront
            if (cardFront != null) scanKind = ScanKind.CARD
            if (target != null) scanKind = pages[target].kind
            replacement = target
            App.launchBusy(App.str(R.string.loading), Diagnostics.Operation.OPENCV_INIT) {
                if (withContext(Dispatchers.IO) { OpenCvScanner.initialize() }) internalCamera = true
                else {
                    googleError = R.string.scanner_internal_failed
                    App.stopOperation(Diagnostics.Outcome.UNSUPPORTED)
                }
            }
            return
        }
        val activity = App.activity
        if (activity == null || GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(ctx) != ConnectionResult.SUCCESS) {
            Diagnostics.scanEvent(Diagnostics.ScanEvent.GOOGLE_UNAVAILABLE)
            googleError = R.string.scan_capture_unavailable
            return
        }
        googleKind = if (cardFront != null) ScanKind.CARD else target?.let { pages.getOrNull(it)?.kind }
            ?: scanFormatKind()
        googleBack = cardFront
        replacement = target
        if (!confirmedGoogle && (googleKind == ScanKind.CARD || googleKind == ScanKind.PASSPORT)) {
            googlePrompt = true
            return
        }
        capturing = true
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
        if (target != null || googleKind == ScanKind.CARD || googleKind == ScanKind.PASSPORT) options.setPageLimit(1)
        GmsDocumentScanning.getClient(options.build()).getStartScanIntent(activity)
            .addOnSuccessListener {
                runCatching { launcher.launch(IntentSenderRequest.Builder(it).build()) }
                    .onSuccess { Diagnostics.externalScanOpened() }.onFailure {
                    capturing = false
                    replacement = null
                    googleError = R.string.scan_capture_unavailable
                }
            }.addOnFailureListener {
                capturing = false
                replacement = null
                googleError = R.string.scan_capture_unavailable
            }
    }

    /** 1.5.9: the reader for QR codes; closing it leads back to the pictures */
    var qr159 by remember { mutableStateOf(false) }
    var qrLast159 by remember { mutableStateOf(false) }

    /** 1.5.8: the next page — first what it is (the scanner of Google asks by itself) */
    fun continue158() { if (provider == ScannerProvider.GOOGLE) { continuous = true; capture(askMode = false) } else { scanKind = pages.lastOrNull()?.kind ?: scanKind; kinds158 = 3 } }
    LaunchedEffect(chooser) {
        // 1.3.7 beta.3: tapping Scan opens the camera at once (the chooser screen is gone)
        if (chooser && !reviewRecovery) {
            chooser = false
            val direct = App.scanDirect158; App.scanDirect158 = false
            val own = (provider ?: Prefs.scannerSelection.preferred ?: ScannerProvider.SIGNUM) == ScannerProvider.SIGNUM
            if (selectingTarget != null || !own) capture(selectingTarget)
            else {
                scanKind = ScanKind.entries.firstOrNull { it.name == Prefs.lastKind158 } ?: ScanKind.DOCUMENT
                if (direct) { continuous = true; capture(askMode = false) } else kinds158 = 1
            }
        }
    }

    if (googlePrompt) {
        val title = when {
            googleBack != null -> R.string.scan_card_turn
            googleKind == ScanKind.PASSPORT -> R.string.scan_kind_passport
            else -> R.string.scan_kind_card
        }
        SignumDialog(stringResource(title), {
            googlePrompt = false
            googleBack = null
            replacement = null
        }, stringResource(R.string.scanner_google), {
            googlePrompt = false
            capture(replacement, googleBack, confirmedGoogle = true)
        }, extraLabel = stringResource(R.string.scanner_internal), onExtra = {
            val target = replacement
            val firstSide = googleBack
            googlePrompt = false
            googleBack = null
            provider = ScannerProvider.SIGNUM
            scanKind = googleKind
            capture(target, firstSide, askMode = false)
        }) {
            Hint(stringResource(when {
                googleBack != null -> R.string.scan_card_back
                googleKind == ScanKind.PASSPORT -> R.string.scan_passport_fit
                else -> R.string.scan_card_fit
            }))
        }
    }

    if (reviewRecovery) {
        SignumDialog(stringResource(R.string.recover_title), { App.back() }, stringResource(R.string.ok), {
            try {
                ScanSession.save(ctx, pages.map { it.toStore() }, provider)
                reviewRecovery = false
                if (pages.isEmpty()) chooser = true
            } catch (failure: Exception) { App.fail(failure) }
        }, extraLabel = stringResource(R.string.discard), onExtra = { leaveDialog = true }) {
            Hint(stringResource(R.string.scan_review_recovery))
        }
        if (!leaveDialog) return
    }

    if (chooser) {
        // 1.3.7 beta.3: only for the moment until the camera opens (see LaunchedEffect(chooser))
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }
    if (qr159) { io.github.karlagathon.signumpdf.ui.v159.QrScreen159 { qr159 = false }; return }
    if (kinds158 != 0 && !internalCamera) {
        Kinds158(if (qrLast159) ScanKind.QR else scanKind, onOpen = { k -> if (k == ScanKind.QR) { qr159 = true; qrLast159 = true; return@Kinds158 }; qrLast159 = false; Prefs.lastKind158 = k.name; kinds158 = 0; scanKind = k; continuous = true; capture(askMode = false) }, onClose = {
            val from = kinds158; kinds158 = 0
            if (from == 2) { continuous = true; capture(askMode = false) }
            else if (pages.isEmpty()) { ScanSession.clear(ctx); App.back() }
        })
        return
    }
    if (internalCamera) {
        var qualityDecision by remember { mutableStateOf<kotlinx.coroutines.CompletableDeferred<Boolean>?>(null) }
        var bookChoice by remember { mutableStateOf<kotlinx.coroutines.CompletableDeferred<String>?>(null) }
        var cropReview by remember {
            mutableStateOf<Pair<ScanPage, kotlinx.coroutines.CompletableDeferred<FloatArray?>>?>(null)
        }
        cropReview?.let { (candidate, decision) ->
            Dialog({ decision.complete(null) }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
                CropScreen(candidate, onDone = { decision.complete(it) }, onCancel = { decision.complete(null) })
            }
        }
        bookChoice?.let { decision ->
            var keepChoice by remember { mutableStateOf(false) }
            fun pick(v: String) { if (keepChoice) io.github.karlagathon.signumpdf.data.Prefs.scanBookChoice = v; decision.complete(v) }
            SignumDialog(stringResource(R.string.scan_book_title), { pick("whole") }, dismissLabel = null) {
                listOf("left" to R.string.scan_book_left, "right" to R.string.scan_book_right, "both" to R.string.scan_book_both,
                    "whole" to R.string.scan_book_whole).forEach { (v, l) ->
                    SButton(stringResource(l), { pick(v) }, Modifier.fillMaxWidth().padding(vertical = 3.dp).testTag("scan_book_$v"), outlined = v != "both")
                }
                Row(Modifier.fillMaxWidth().clickable { keepChoice = !keepChoice }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(keepChoice, { keepChoice = it })
                    Text(stringResource(R.string.scan_book_remember), color = colors.text)
                }
            }
        }
        qualityDecision?.let { decision ->
            SignumDialog(stringResource(R.string.scan_quality_warning), { decision.complete(false) },
                stringResource(R.string.scan_keep_capture), { decision.complete(true) }) {}
        }
        // 1.5.2: a small picture of the card's front for the "turn it over" help; the pages themselves are only read
        var front152 by remember { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(backOf) {
            front152 = null
            val page = pages.firstOrNull { it.file.absolutePath == backOf } ?: return@LaunchedEffect
            front152 = withContext(Dispatchers.IO) { runCatching { renderScanPage(page, 260, composeCard = false)?.bitmap }.getOrNull() }
        }
        Box(Modifier.fillMaxSize()) {
        CameraScan(scanKind, { scanKind = it }, pages.size, backOf != null, continuous && replacement == null,
            onShot = { jpeg, kind, manual, blurry, fairScan, liveOutline ->
                val target = replacement
                val ticket = Diagnostics.begin(Diagnostics.Operation.SIGNUM_CAPTURE)
                // beta.26 (owner: the camera must not wait): an automatic page of a continuous document scan that the
                // camera already outlined is added at once with that outline; edges, colour and the final crop are
                // worked out in the background and replace the outline a moment later (unless the user changed it)
                if (!manual && !blurry && continuous && target == null && backOf == null && kind == ScanKind.DOCUMENT &&
                    liveOutline != null && io.github.karlagathon.signumpdf.data.Prefs.scanBackground) {
                    val quick = runCatching {
                        val startFilter = io.github.karlagathon.signumpdf.data.Prefs.scanStartFilter(kind.name).takeIf { it != "AUTO" }
                            ?.let { ScanFilter.entries.firstOrNull { f -> f.name == it } } ?: ScanFilter.AUTO
                        val source = withContext(Dispatchers.IO) {
                            ScanSession.newFile(ctx, "internal").also { f ->
                                f.writeDurably { out -> jpeg.inputStream().use { input -> input.copyTo(out) } }
                            }
                        }
                        val mapped = withContext(Dispatchers.IO) {
                            io.github.karlagathon.signumpdf.scan.CaptureEdges.mapLive(source, liveOutline.corners, liveOutline.aspect)
                        } ?: liveOutline.corners.copyOf()
                        val provisional = ScanPage(source, crop = mapped, filter = startFilter, kind = kind, recipe = 1)
                        commit(pages + provisional, pages.size)
                        Diagnostics.scanEvent(Diagnostics.ScanEvent.CROP_FROM_LIVE_OUTLINE)
                        Diagnostics.scanEvent(Diagnostics.ScanEvent.BACKGROUND_PAGE)
                        backgroundBusy++
                        backgroundScope.launch {
                            try {
                                val (crop, look, uncertain) = withContext(backgroundLane) {
                                    finishInBackground(source, kind, liveOutline.corners, liveOutline.aspect, startFilter)
                                }
                                val now = pages
                                val i = now.indexOfFirst { it.file == source }
                                if (i >= 0) {
                                    val old = now[i]
                                    val next = now.toMutableList().apply {
                                        set(i, old.copy(
                                            crop = if (old.crop.contentEquals(provisional.crop)) crop else old.crop,
                                            filter = if (old.filter == provisional.filter) look else old.filter))
                                    }
                                    ScanSession.save(ctx, next.map { it.toStore() }, provider)
                                    pages = next
                                    if (uncertain) softPages = ScanWhy153.put(softPages, source.absolutePath, ScanWhy153.CHECK_EDGES)
                                    logAutoLook(backgroundScope, next[i])
                                }
                            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                            catch (failure: Exception) { android.util.Log.w("SignumScan", "background page failed", failure) }
                            finally { backgroundBusy-- }
                        }
                        true
                    }
                    if (quick.isSuccess) {
                        Diagnostics.finish(ticket, Diagnostics.Outcome.SUCCESS)
                        return@CameraScan true
                    }
                }
                var stagedFile: File? = null
                val result = runCatching {
                    // 1.2.10: the capture decisions of 1.2.4 (owner's decision 08.12.2026)
                    val (detection, cropChoice) = withContext(Dispatchers.IO) {
                        val photo = detectCapturedPage(jpeg, kind, fairScan)
                        val live = liveOutline?.let {
                            io.github.karlagathon.signumpdf.scan.CaptureEdges.mapLive(jpeg, it.corners, it.aspect)
                        }
                        val photoCorners = photo.corners.takeUnless { photo.ambiguous }
                        val choice = preferDetected(jpeg, io.github.karlagathon.signumpdf.scan.CropDecision.decide(photoCorners, live), photo.corners, live)
                        val refined = choice.corners?.let {
                            io.github.karlagathon.signumpdf.scan.CaptureEdges.fit(jpeg, it)
                        }
                        val supportedSides = refined?.supportedSides ?: 0
                        val uncertain = choice.uncertain || (choice.source == "live" && supportedSides < 3) ||
                            (photo.reviewOuterBoundary &&
                                !io.github.karlagathon.signumpdf.scan.CropDecision.confirmedOuterBoundary(choice, live, supportedSides))
                        Diagnostics.scanEvent(when {
                            refined?.corners == null -> Diagnostics.ScanEvent.CROP_NONE
                            choice.source == "live" -> Diagnostics.ScanEvent.CROP_FROM_LIVE_OUTLINE
                            else -> Diagnostics.ScanEvent.CROP_FROM_PHOTO
                        })
                        if (uncertain) Diagnostics.scanEvent(Diagnostics.ScanEvent.CROP_UNCERTAIN)
                        photo to choice.copy(corners = refined?.corners, uncertain = uncertain)
                    }
                    val usableLive = cropChoice.source == "live" && !cropChoice.uncertain &&
                        detection.quality == OpenCvScanner.Quality.NO_BOUNDARY && !blurry
                    val goodCapture = detection.goodQuality || usableLive
                    var reviewedCrop: FloatArray? = null
                    var autoDetected = false   // 1.4.3: crop taken from the Auto-detect edges outline
                    // 1.5.3 (owner 22.12.2026): Crop never opens by itself — the page goes straight to the scan preview,
                    // which says what is wrong and offers Crop and Retake. ID cards and passports keep their own way.
                    val straight = manual && !kind.idDocument
                    if (manual && !straight && (cropChoice.corners == null || cropChoice.uncertain)) {
                        if (detection.ambiguous) Diagnostics.scanEvent(Diagnostics.ScanEvent.AMBIGUOUS_BOUNDARY)
                        val decision = kotlinx.coroutines.CompletableDeferred<FloatArray?>()
                        cropReview = ScanPage(jpeg, kind = kind, recipe = 1, filter = ScanFilter.AUTO,
                            // 1.3.7 beta.2: never open the crop on the whole photo when the camera saw the page
                            crop = cropChoice.corners ?: detection.corners ?: liveOutline?.corners?.copyOf()
                                ?: Perspective.FULL.copyOf()) to decision
                        reviewedCrop = try { decision.await() } finally { cropReview = null }
                        if (reviewedCrop == null) {
                            Diagnostics.finish(ticket, Diagnostics.Outcome.CANCELLED)
                            return@CameraScan false
                        }
                        Diagnostics.scanEvent(Diagnostics.ScanEvent.MANUAL_QUALITY_OVERRIDE)
                    } else if (!straight && (!goodCapture || cropChoice.uncertain) && !(!manual && cropChoice.corners != null)) {
                        // 1.3.7 beta.2 (owner 14.12.2026): an automatic picture with a page outline is kept (marked
                        // for a retake in the review) instead of being dropped, which paused the camera and made
                        // the user tap the shutter. Only a picture without any outline is rejected.
                        if (!manual) {
                            Diagnostics.scanEvent(Diagnostics.ScanEvent.QUALITY_REJECTED)
                            Diagnostics.finish(ticket, Diagnostics.Outcome.FAILURE)
                            return@CameraScan false
                        }
                        val decision = kotlinx.coroutines.CompletableDeferred<Boolean>()
                        qualityDecision = decision
                        val keep = try { decision.await() } finally { qualityDecision = null }
                        if (!keep) {
                            Diagnostics.finish(ticket, Diagnostics.Outcome.CANCELLED)
                            return@CameraScan false
                        }
                        Diagnostics.scanEvent(Diagnostics.ScanEvent.MANUAL_QUALITY_OVERRIDE)
                    }
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(jpeg.path, bounds) }
                    val pixels = bounds.outWidth.toLong() * bounds.outHeight
                    Diagnostics.scanEvent(when {
                        pixels < 4_000_000 -> Diagnostics.ScanEvent.UNDER_4_MP
                        pixels < 12_000_000 -> Diagnostics.ScanEvent.FROM_4_TO_12_MP
                        else -> Diagnostics.ScanEvent.AT_LEAST_12_MP
                    })
                    // next update: new pages start on Auto (Document or Colour, chosen per page)
                    // redesign 1.4.3: a new page starts with the filter chosen for its kind in Settings → Scanner
                    val startKind = if (kind == ScanKind.PASSPORT) ScanKind.CARD else kind
                    val captureFilter = target?.let { pages[it].filter }
                        ?: io.github.karlagathon.signumpdf.data.Prefs.scanStartFilter(startKind.name).takeIf { it != "AUTO" }
                            ?.let { ScanFilter.entries.firstOrNull { f -> f.name == it } }
                        ?: ScanFilter.AUTO
                    val accepted = withContext(Dispatchers.IO) {
                        val refined = reviewedCrop ?: cropChoice.corners?.let { edges ->
                            if (kind.idDocument || kind == ScanKind.BUSINESS) CropGeometry.expand(edges, 1.025f)   // beta.22: card edges were cut by a hair
                            else if (kind == ScanKind.DOCUMENT) {
                                val (guarded, cut) = guardInsidePage(jpeg, trimBackground(jpeg, edges),
                                    listOfNotNull(liveOutline?.let { io.github.karlagathon.signumpdf.scan.CaptureEdges.mapLive(jpeg, it.corners, it.aspect) },
                                        detection.corners))
                                // 1.4.3: when in doubt, the Auto-detect edges outline (if it cuts no print)
                                val same = sameAsAutoDetect(jpeg, kind, detection.corners, guarded, cut || cropChoice.uncertain)
                                if (same != null) autoDetected = true
                                withPaperMargin(jpeg, same ?: guarded)
                            }
                            else edges
                        } ?: Perspective.FULL.copyOf()
                        val source = ScanSession.newFile(ctx, "internal")
                        stagedFile = source
                        source.writeDurably { out -> jpeg.inputStream().use { input -> input.copyTo(out) } }
                        // beta.19, owner rule 14.12.2026: a page with printed colour is always started in colour, even
                        // when the start filter for its kind is a black-and-white look; only B&W pages get B&W
                        val bwStart = captureFilter == ScanFilter.DOCUMENT_BW || captureFilter == ScanFilter.DOCUMENT_BW_EXPLICIT || captureFilter == ScanFilter.DOCUMENT_CLEAN || captureFilter == ScanFilter.BW
                        // 1.4.7: a paper document page — manual or automatic — gets the same paper-white look
                        val paperDoc = target == null && kind == ScanKind.DOCUMENT && (captureFilter == ScanFilter.AUTO || (bwStart && captureFilter != ScanFilter.DOCUMENT_BW_EXPLICIT)) && runCatching {
                            val small = PdfTools.loadBitmapOriented(source.path, 640) ?: return@runCatching false
                            val flat = Perspective.warp(small, refined)
                            try {
                                val px = IntArray(flat.width * flat.height).also { flat.getPixels(it, 0, flat.width, 0, 0, flat.width, flat.height) }
                                io.github.karlagathon.signumpdf.scan.ScanEnhance.resolveAuto(px, flat.width, flat.height) != ScanFilter.PHOTO
                            } finally { if (flat !== small) flat.recycle(); small.recycle() }
                        }.getOrDefault(false)
                        if (paperDoc) Diagnostics.mark("LOOK_PAPER_WHITE")
                        val look = if (paperDoc) ScanFilter.SMART_BW else if (target == null && bwStart && runCatching {
                                val small = PdfTools.loadBitmapOriented(source.path, 640) ?: return@runCatching false
                                val flat = Perspective.warp(small, refined)
                                try {
                                    val px = IntArray(flat.width * flat.height).also { flat.getPixels(it, 0, flat.width, 0, 0, flat.width, flat.height) }
                                    (io.github.karlagathon.signumpdf.scan.ScanEnhance.hasPrintedColour(px) || io.github.karlagathon.signumpdf.scan.ScanEnhance.hasColouredInk(px))
                                } finally { if (flat !== small) flat.recycle(); small.recycle() }
                            }.getOrDefault(false)) ScanFilter.SMART_BW else captureFilter
                        if (bwStart) Diagnostics.scanEvent(if (look == ScanFilter.SMART_BW) Diagnostics.ScanEvent.LOOK_COLOUR_KEPT else Diagnostics.ScanEvent.LOOK_BW)
                        // beta.22 (owner 14.12.2026, health card scanned in Document mode came out posterised): a card-shaped
                        // outline (ID-1 ratio) in Document mode is a card, not paper — it keeps the natural Auto look
                        // (photo-like, auto levels) instead of a document filter
                        val cardShaped = kind == ScanKind.DOCUMENT && target == null && !refined.contentEquals(Perspective.FULL) && runCatching {
                            val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            android.graphics.BitmapFactory.decodeFile(source.path, o)
                            val exif = runCatching { androidx.exifinterface.media.ExifInterface(source.path).rotationDegrees }.getOrDefault(0)
                            val iw = if (exif % 180 == 0) o.outWidth else o.outHeight; val ih = if (exif % 180 == 0) o.outHeight else o.outWidth
                            fun d(a: Int, b: Int) = kotlin.math.hypot(((refined[a * 2] - refined[b * 2]) * iw).toDouble(), ((refined[a * 2 + 1] - refined[b * 2 + 1]) * ih).toDouble())
                            val wq = (d(0, 1) + d(3, 2)) / 2; val hq = (d(0, 3) + d(1, 2)) / 2
                            val ratio = maxOf(wq, hq) / minOf(wq, hq).coerceAtLeast(1.0)
                            ratio in 1.48..1.75
                        }.getOrDefault(false)
                        // beta.27 (owner 14.12.2026, Targobank letter with grey blotches): when no page edge was found the
                        // whole photo is kept — a document look would treat wall and table as paper and paint blotches,
                        // so the photo keeps its natural look until the user crops it
                        val wholePhoto = refined.contentEquals(Perspective.FULL) && kind == ScanKind.DOCUMENT
                        ScanPage(source, crop = refined, filter = when { wholePhoto -> ScanFilter.PHOTO; cardShaped -> ScanFilter.AUTO; else -> look },
                            kind = kind, recipe = 1, noEdges = wholePhoto)
                    }
                    val why = ScanWhy153.of(reviewedCrop != null || cropChoice.corners != null, detection.quality, blurry,
                        cropChoice.uncertain && !autoDetected && reviewedCrop == null)
                    softPages = ScanWhy153.put(softPages, accepted.file.absolutePath, why)
                    cutNote153 = accepted.file.absolutePath.takeIf { why == null && !accepted.noEdges }
                    if (accepted.noEdges) Diagnostics.scanEvent(Diagnostics.ScanEvent.NO_EDGE_NATURAL_LOOK)
                    logAutoLook(backgroundScope, accepted)
                    val frontPath = backOf
                    if (frontPath != null) {
                        val position = pages.indexOfFirst { it.file.absolutePath == frontPath }
                        require(position >= 0)
                        val paired = pages[position].retakeCardSide(true, accepted)
                        commit(pages.toMutableList().apply { set(position, paired) }, position)
                        backOf = null
                        internalCamera = false
                    } else if (target != null) {
                        require(target in pages.indices)
                        val previous = pages[target]
                        commit(pages.toMutableList().apply { set(target, if (previous.kind == ScanKind.CARD) previous.retakeCardSide(false, accepted)
                            else accepted.copy(back = previous.back, backCrop = previous.backCrop)) }, target)
                        replacement = null
                        internalCamera = false
                    } else if (kind == ScanKind.BOOK) {
                        // 1.2.6 S04: open book — left page, right page, both as two pages, or the whole spread
                        val choice = io.github.karlagathon.signumpdf.data.Prefs.scanBookChoice.takeIf { it.isNotEmpty() } ?: run {
                            val decision = kotlinx.coroutines.CompletableDeferred<String>()
                            bookChoice = decision
                            try { decision.await() } finally { bookChoice = null }
                        }
                        val (left, right) = QuadDetector.splitBook(accepted.crop)
                        val added = when (choice) {
                            "left" -> listOf(accepted.copy(crop = left))
                            "right" -> listOf(accepted.copy(crop = right))
                            "both" -> listOf(accepted.copy(crop = left), accepted.copy(crop = right))
                            else -> listOf(accepted)
                        }
                        commit(pages + added, pages.size + added.size - 1)
                        if (!continuous) internalCamera = false
                    } else if (wanted159 != null) {
                        // 1.5.9: the missing page goes to its own place
                        val put = io.github.karlagathon.signumpdf.scan.PageGap159.place(gap159?.seen.orEmpty(), wanted159!!).coerceIn(0, pages.size)
                        commit(pages.toMutableList().apply { add(put, accepted) }, put)
                        wanted159 = null; continuous = true; internalCamera = false
                    } else {
                        commit(pages + accepted, pages.size)
                        if (kind == ScanKind.CARD) backOf = accepted.file.absolutePath
                        else if (!continuous) internalCamera = false
                    }
                }
                stagedFile?.takeUnless { file -> pages.any { it.file == file || it.back == file } }?.delete()
                Diagnostics.finish(ticket, when {
                    result.isSuccess -> Diagnostics.Outcome.SUCCESS
                    result.exceptionOrNull() is kotlinx.coroutines.CancellationException -> Diagnostics.Outcome.INTERRUPTED
                    else -> Diagnostics.Outcome.FAILURE
                })
                result.exceptionOrNull()?.let { if (it is kotlinx.coroutines.CancellationException) throw it else App.fail(it) }
                result.isSuccess
            }, onClose = {
                internalCamera = false
                if (wanted159 != null) { wanted159 = null; continuous = true }
                replacement = null
                backOf = null
                if (pages.isEmpty()) { ScanSession.clear(ctx); App.back() }
            }, onGallery = { internalCamera = false; importImages.launch(arrayOf("image/*")) },
            onNoCamera = { Diagnostics.scanEvent(Diagnostics.ScanEvent.CAMERA_DENIED_OR_UNAVAILABLE); internalCamera = false; googleError = R.string.scanner_internal_failed },
            onSkipBack = { Diagnostics.scanEvent(Diagnostics.ScanEvent.REAR_SKIPPED); backOf = null; internalCamera = false }, front152 = front152,
            mayPick158 = replacement == null && wanted159 == null, onPickKind = { internalCamera = false; kinds158 = 2 })
        wanted159?.let { n -> io.github.karlagathon.signumpdf.ui.v159.Numbers159(gap159?.of ?: n, n, Modifier.align(Alignment.TopCenter)
            .then(if (io.github.karlagathon.signumpdf.ui.components.fit157().low) Modifier.padding(top = 8.dp) else Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(androidx.compose.foundation.layout.WindowInsetsSides.Top)).padding(top = 100.dp))) }
        }
        return
    }

    // next update: a readable name from what was scanned and the date, e.g. "Lična karta 07.12.2026" (editable when saving)
    fun name(): String {
        val kindLabel = when (pages.firstOrNull()?.kind) {
            ScanKind.CARD -> R.string.scan_kind_card
            ScanKind.PASSPORT -> R.string.scan_kind_passport
            ScanKind.BOOK -> R.string.scan_kind_book
            ScanKind.WHITEBOARD -> R.string.scan_kind_whiteboard
            ScanKind.BUSINESS -> R.string.scan_kind_business
            else -> R.string.scan_kind_doc
        }
        val date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date())
        return io.github.karlagathon.signumpdf.scan.ScanNames.fileName(App.str(kindLabel), date, java.util.Date())
    }

    fun addToDocument() {
        val target = addTo?.let { io.github.karlagathon.signumpdf.data.Sessions.get(it) } ?: return
        val snapshot = pages
        App.launchBusy(App.str(R.string.saving)) {
            val temp = File.createTempFile("scan_add_", ".pdf", ctx.cacheDir)
            try {
                withContext(Dispatchers.IO) { writeScanPdf(snapshot, temp, scanLayout()) }
                target.commitNative(label = io.github.karlagathon.signumpdf.data.HistoryLabel(R.string.history_scan_added)) { a, b ->
                    PdfTools.merge(listOf(a, temp), b)
                }
            } finally { temp.delete() }
            ScanSession.clear(ctx)
            App.toast(App.str(R.string.scan_pages_added, snapshot.size))
            App.back()
        }
    }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        pendingSave = false
        if (uri != null && pages.isNotEmpty()) {
            val snapshot = pages
            val layout = scanLayout()
            App.launchBusy(App.str(R.string.saving), Diagnostics.Operation.SCAN_SAVE) {
                withContext(Dispatchers.IO) {
                    val temp = File.createTempFile("scan_", ".pdf", ctx.cacheDir)
                    try {
                        writeScanPdf(snapshot, temp, layout)
                        FileIO.writeToUri(ctx, temp, uri)
                    } finally {
                        temp.delete()
                    }
                }
                savedPages = snapshot
                savedLayout = layout
                App.toast(App.str(R.string.saved))
            }
        }
    }

    val exportImage = rememberLauncherForActivityResult(io.github.karlagathon.signumpdf.ui.workspace.CreateAnyDocument()) { uri ->
        val png = imageExport
        imageExport = null
        if (png != null && uri != null && page != null) App.launchBusy(App.str(R.string.saving)) {
            withContext(Dispatchers.IO) {
                val image = renderScanPage(page)?.bitmap ?: throw java.io.IOException()
                try {
                    val staged = File.createTempFile("scan-page-", ".tmp", ctx.cacheDir)
                    try {
                        staged.outputStream().use { check(image.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 96, it)) }
                        FileIO.writeToUri(ctx, staged, uri)
                    } finally { staged.delete() }
                } finally {
                    image.recycle()
                }
            }
            App.toast(App.str(R.string.saved))
        }
    }

    fun share(filename: String = name(), only: Set<Int>? = null) {
        val snapshot = only?.let { o -> pages.filterIndexed { i, _ -> i in o } }?.takeIf { it.isNotEmpty() } ?: pages
        val layout = scanLayout()
        App.launchBusy(App.str(R.string.saving), Diagnostics.Operation.SCAN_SHARE) {
            val file = withContext(Dispatchers.IO) {
                val root = File(ctx.cacheDir, "share/scans").apply { mkdirs() }
                val cutoff = System.currentTimeMillis() - 3L * 24 * 60 * 60 * 1000
                root.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
                val folder = java.nio.file.Files.createTempDirectory(root.toPath(), "share_").toFile()
                val output = File(folder, filename)
                try {
                    writeScanPdf(snapshot, output, layout)
                    output
                } catch (failure: Throwable) {
                    folder.deleteRecursively()
                    throw failure
                }
            }
            App.activity?.startActivity(FileIO.shareIntent(ctx, listOf(file), "application/pdf"))
        }
    }

    fun saveTo(filename: String) {
        pendingSave = true
        runCatching { save.launch(filename) }.onFailure { pendingSave = false; App.fail(it) }
    }
    fun filenameOf(u: android.net.Uri): String = u.lastPathSegment?.substringAfterLast('/') ?: ""
    fun completeScan() {
        ScanSession.clear(ctx)
        App.home()
    }
    val savedRevision = pages == savedPages && scanLayout() == savedLayout
    // 1.3.7 beta.3 (redesign 1.10): the save sheet — name, format strip, size, password, gold Save, then "Saved"
    var saveFormat by rememberSaveable { mutableStateOf(ScanSaveFormat.PDF) }
    var saveSmaller by rememberSaveable { mutableStateOf(false) }
    var savePwOn by rememberSaveable { mutableStateOf(false) }
    var savePw by remember { mutableStateOf("") }
    var savedUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var savedMime by remember { mutableStateOf("application/pdf") }
    fun runSave(target: (Int) -> android.net.Uri?, count: Int) {
        val snapshot = saveOnly?.let { o -> pages.filterIndexed { i, _ -> i in o } }?.takeIf { it.isNotEmpty() } ?: pages
        val layout = scanLayout()
        val format = saveFormat
        val pw = savePw.takeIf { savePwOn && format == ScanSaveFormat.PDF }
        App.launchBusy(App.str(R.string.saving), Diagnostics.Operation.SCAN_SAVE) {
            var first: android.net.Uri? = null
            withContext(Dispatchers.IO) {
                repeat(count) { n ->
                    val uri = target(n) ?: throw java.io.IOException("no target")
                    val temp = File.createTempFile("scan_out_", "." + format.ext, ctx.cacheDir)
                    try {
                        writeScanAs(snapshot, layout, format, temp, ctx.cacheDir, saveSmaller, pw, page = n)
                        // 1.4.9 idea 1 (owner: OCR only when he asks): "Text (OCR)" in the scan tools makes the PDF searchable
                        if (ocrOnSave149 && format == ScanSaveFormat.PDF) ocrScanPdf149(temp, pw)
                        FileIO.writeToUri(ctx, temp, uri)
                    } finally { temp.delete() }
                    if (first == null) first = uri
                }
            }
            savedPages = snapshot
            savedLayout = layout
            savedUri = first
            savedMime = format.mime
            // 1.5.9: only a part was saved — the rest of the scan is still there
            if (saveOnly != null && snapshot.size < pages.size) {
                val (partName, partSize) = withContext(Dispatchers.IO) { runCatching { FileIO.meta(ctx, first!!).let { it.name to it.size } }.getOrDefault("" to -1L) }
                if (partSize == 0L) throw java.io.IOException("saved file is empty")
                val done = first ?: return@launchBusy; val mime = format.mime
                if (format == ScanSaveFormat.PDF) runCatching { Prefs.addRecent(io.github.karlagathon.signumpdf.data.RecentDoc(done.toString(), partName.ifEmpty { filenameOf(done) }, partSize.coerceAtLeast(0), mime, System.currentTimeMillis())) }
                savedPages = null; savedUri = null; saveOnly = null; documentReady = false; pagesOpen159 = false
                App.toastAction(App.str(R.string.s146_saved_home, partName.ifEmpty { filenameOf(done) }), App.str(R.string.open)) { openSaved(done, mime) }
                return@launchBusy
            }
            // 1.4.6 item 6 (owner 21.12.2026): after a REAL, checked save the scanner closes and Home shows the file
            // first in Recents with a short "Saved · Open" bar. A cancelled folder picker or a failed write never gets
            // here (the user stays on this screen and nothing is lost).
            val done = first ?: return@launchBusy
            val (name, size) = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.query(done, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
                        if (c.moveToFirst()) (c.getString(0) ?: "") to (if (c.isNull(1)) -1L else c.getLong(1)) else null
                    }
                }.getOrNull() ?: ("" to -1L)
            }
            if (size == 0L) throw java.io.IOException("saved file is empty")
            if (format == ScanSaveFormat.PDF) runCatching {
                Prefs.addRecent(io.github.karlagathon.signumpdf.data.RecentDoc(done.toString(), name.ifEmpty { filenameOf(done) }, size.coerceAtLeast(0), format.mime, System.currentTimeMillis()))
            }
            val mime = format.mime
            completeScan()
            App.toastAction(App.str(R.string.s146_saved_home, name.ifEmpty { filenameOf(done) }), App.str(R.string.open)) { openSaved(done, mime) }
        }
    }
    val saveAny = rememberLauncherForActivityResult(io.github.karlagathon.signumpdf.ui.workspace.CreateAnyDocument()) { uri ->
        pendingSave = false
        if (uri != null && pages.isNotEmpty()) runSave({ uri }, 1)
    }
    val saveTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        pendingSave = false
        if (tree != null && pages.isNotEmpty()) {
            val stem = (scanFileName(readyName, saveFormat) ?: "scan." + saveFormat.ext).substringBeforeLast('.')
            val parent = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,
                android.provider.DocumentsContract.getTreeDocumentId(tree))
            val format = saveFormat
            runSave({ n -> android.provider.DocumentsContract.createDocument(ctx.contentResolver, parent, format.mime,
                "$stem-${n + 1}.${format.ext}") }, saveOnly?.count { it in pages.indices }?.takeIf { it > 0 } ?: pages.size)
        }
    }
    if (documentReady && pages.isNotEmpty()) {
        // beta.28: pages still being finished in the background are not saved half-done
        val idle = App.busy == null && !pendingSave && backgroundBusy == 0
        val filename = scanFileName(readyName, saveFormat)
        val going159 = saveOnly?.count { it in pages.indices }?.takeIf { it > 0 } ?: pages.size
        fun backToReview() { if (idle) { documentReady = false; savedUri = null; saveOnly = null } }
        BackHandler { backToReview() }
        val gold = Color(0xFFC7AA72)
        Column(Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("scan_save_sheet")) {
            SignumTopBar(stringResource(R.string.scan_save_as), onBack = { backToReview() })
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val done = savedUri
                if (done != null) {
                    // after saving: a clear "Saved" card with the next steps
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.surface)
                        .border(1.dp, Color(0xFF2F9E60).copy(alpha = .6f), RoundedCornerShape(18.dp)).padding(14.dp)
                        .testTag("scan_saved_card")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CheckCircle, null, tint = Color(0xFF5FD08F), modifier = Modifier.size(26.dp))
                            Text(stringResource(R.string.scan_saved_title), color = colors.text, fontSize = 18.sp,
                                modifier = Modifier.padding(start = 10.dp))
                        }
                        Text(filename ?: "", color = colors.text2, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SButton(stringResource(R.string.open), { ScanSession.clear(ctx); openSaved(done, savedMime) },
                                Modifier.weight(1f).testTag("scan_saved_open"), icon = Icons.Outlined.FileOpen)
                            SButton(stringResource(R.string.share), { shareSaved(done, savedMime) },
                                Modifier.weight(1f).testTag("scan_saved_share"), icon = Icons.Outlined.Share)
                        }
                    }
                }
                Text(androidx.compose.ui.res.pluralStringResource(R.plurals.p146_pages_pdf, going159, going159), color = colors.text2, fontSize = 13.sp)
                io.github.karlagathon.signumpdf.ui.components.STextField(
                    readyName, { readyName = it; savedUri = null }, stringResource(R.string.file_name), isError = filename == null)
                // smart name chips: what was scanned + today's date
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date())
                    listOf(R.string.scan_kind_doc, R.string.scan_kind_card, R.string.scan_kind_passport, R.string.scan_kind_book,
                        R.string.scan_kind_whiteboard).forEach { l ->
                        val label = stringResource(l)
                        SaveChip(label, readyName.startsWith(label), idle) { readyName = "$label $date"; savedUri = null }
                    }
                }
                Text(stringResource(R.string.scan_save_as), color = colors.text2, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                FormatStrip(saveFormat, idle) { saveFormat = it; savedUri = null }
                if (saveFormat.image && going159 > 1) Hint(stringResource(R.string.scan_save_images_note))
                if (saveFormat == ScanSaveFormat.DOCX || saveFormat == ScanSaveFormat.PPTX) Hint(stringResource(R.string.scan_save_office_note))
                Text(stringResource(R.string.scan_save_size), color = colors.text2, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SaveChip(stringResource(R.string.scan_size_full), !saveSmaller, idle, "scan_size_full") { saveSmaller = false; savedUri = null }
                    SaveChip(stringResource(R.string.scan_size_small), saveSmaller, idle, "scan_size_small") { saveSmaller = true; savedUri = null }
                }
                // beta.26 (1.10): the expected file size, measured by really writing the first page this way
                var estimate by remember { mutableStateOf<Long?>(null) }
                LaunchedEffect(saveFormat, saveSmaller, pages.size) {
                    estimate = null
                    val snapshot = pages
                    if (snapshot.isEmpty()) return@LaunchedEffect
                    estimate = withContext(Dispatchers.IO) {
                        runCatching {
                            val probe = File.createTempFile("size_", "." + saveFormat.ext, ctx.cacheDir)
                            try {
                                writeScanAs(listOf(snapshot[0]), scanLayout(), saveFormat, probe, ctx.cacheDir, saveSmaller, null)
                                probe.length() * (if (saveFormat.image) 1 else going159)
                            } finally { probe.delete() }
                        }.getOrNull()
                    }
                }
                estimate?.let { bytes ->
                    Text(stringResource(R.string.scan_size_estimate, io.github.karlagathon.signumpdf.io.FileIO.human(bytes)),
                        color = colors.text2, fontSize = 12.sp, modifier = Modifier.testTag("scan_size_estimate"))
                }
                if (saveFormat == ScanSaveFormat.PDF) {
                    SaveSwitchRow(stringResource(R.string.scan_save_pw), stringResource(R.string.scan_save_pw_sub), savePwOn, idle,
                        "scan_save_pw") { savePwOn = it; savedUri = null }
                    if (savePwOn) io.github.karlagathon.signumpdf.ui.components.STextField(savePw, { savePw = it },
                        stringResource(R.string.password), password = true)
                }
                // the scan stays when the user goes back to edit it
                SButton(stringResource(R.string.scan_back_to_editing), { backToReview() }, Modifier.fillMaxWidth(), enabled = idle)
            }
            val canSave = idle && filename != null && (!savePwOn || saveFormat != ScanSaveFormat.PDF || savePw.isNotEmpty())
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (savedUri != null) SButton(stringResource(R.string.done), { completeScan() },
                    Modifier.weight(1f).testTag("scan_ready_done"), enabled = idle)
                Row(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (canSave) androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(gold, Color(0xFFE8D3A3)))
                        else androidx.compose.ui.graphics.SolidColor(colors.muted.copy(alpha = .35f)))
                    .clickable(enabled = canSave) {
                        pendingSave = true
                        val name = filename ?: return@clickable
                        runCatching {
                            if (saveFormat.image && going159 > 1) saveTree.launch(null)
                            else saveAny.launch(name to saveFormat.mime)
                        }.onFailure { pendingSave = false; App.fail(it) }
                    }.testTag("scan_ready_save"), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Check, null, tint = Color(0xFF1A1408))
                    Text(stringResource(R.string.scan_save_btn), color = Color(0xFF1A1408), fontSize = 16.sp,
                        modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        if (doneDialog) SignumDialog(stringResource(R.string.scan_finish_without_saving), { doneDialog = false },
            stringResource(R.string.scan_discard_and_exit), { doneDialog = false; completeScan() },
            dismissLabel = stringResource(R.string.cancel)) {
            Hint(stringResource(R.string.scan_shared_copies_remain))
        }
        return
    }

    fun exit() {
        if (capturing || pendingSave || App.busy != null) return
        if (pages.isEmpty() || savedRevision) {
            ScanSession.clear(ctx)
            App.back()
        } else leaveDialog = true
    }
    var toolsOpen by rememberSaveable { mutableStateOf(false) }
    var toolsPanel by rememberSaveable { mutableStateOf(false) }
    var toolsCategory by rememberSaveable { mutableIntStateOf(0) }
    BackHandler {
        when {
            fullPreview -> fullPreview = false
            toolsOpen -> toolsOpen = false
            else -> exit()
        }
    }
    var cardTab by rememberSaveable(page?.file?.absolutePath, page?.back?.absolutePath) { mutableIntStateOf(0) }
    val isCard = page?.kind == ScanKind.CARD
    val showingOtherSide = isCard && page?.back != null && cardTab == 2
    val editingSide = isCard && cardTab != 0
    val editPage = if (isCard) page?.cardSide(showingOtherSide) else page
    val reviewPage = if (editingSide) editPage else page

    fun replaceEditedSide(edited: ScanPage) {
        requireNotNull(page)
        val updated = if (isCard) page.replaceCardSide(showingOtherSide, edited) else edited
        commit(pages.toMutableList().apply { set(selected, updated) }, selected)
        if (isCard) cardTab = 0
    }

    fun rotateSide(degrees: Int) {
        val editable = editPage ?: return
        replaceEditedSide(editable.copy(rotation = (editable.rotation + degrees) % 360))
    }
    fun retakeCurrent() {
        if (showingOtherSide && page != null) capture(cardFront = page.file.absolutePath)
        else capture(selected)
    }
    var rendered by remember(reviewPage, editingSide) { mutableStateOf<ScanRender?>(null) }
    var previewFailed by remember(reviewPage) { mutableStateOf(false) }
    LaunchedEffect(reviewPage, editingSide) {
        if (reviewPage != null) {
            try {
                rendered = withContext(Dispatchers.Default) {
                    val result = renderScanPage(reviewPage, if (isCard) 3508 else Int.MAX_VALUE, composeCard = !editingSide) ?: throw java.io.IOException()
                    val bitmap = result.bitmap
                    val side = maxOf(bitmap.width, bitmap.height)
                    // 1.3.7 beta.2 (owner: zoomed scans fall apart): the review keeps up to 4096 px (was 2000),
                    // so zooming in shows the real detail of the picture (an A4 page at ~350 dpi)
                    if (side > PREVIEW_MAX) {
                        val previewBitmap = Bitmap.createScaledBitmap(bitmap,
                            (bitmap.width * PREVIEW_MAX.toLong() / side).toInt().coerceAtLeast(1),
                            (bitmap.height * PREVIEW_MAX.toLong() / side).toInt().coerceAtLeast(1), true)
                        bitmap.recycle()
                        result.copy(bitmap = previewBitmap)
                    } else result
                }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                previewFailed = true
            } catch (_: OutOfMemoryError) {
                previewFailed = true
            }
        }
    }
    val preview = rendered
    val enabled = preview != null && !capturing && App.busy == null && !pendingSave && imageExport == null

    val pageActs = PageActs153(
            filter = { set, f ->
                val look = if (f.isDocumentBw) ScanFilter.DOCUMENT_BW_EXPLICIT else f
                userCommit(pages.mapIndexed { i, p -> if (i in set) p.copy(filter = look) else p }, selected)
            },
            autoEdges = { set ->
                val snapshot = pages
                App.launchBusy(App.str(R.string.p145_auto_edges), Diagnostics.Operation.SCAN_SAVE) {
                    var missed = 0
                    val found = withContext(Dispatchers.IO) {
                        io.github.karlagathon.signumpdf.scan.FairScanModel(App.appCtx).use { model ->
                            set.filter { it in snapshot.indices }.associateWith { i ->
                                val p = snapshot[i]
                                runCatching { detectCapturedPage(p.file, p.kind, model).corners }.getOrNull()?.let {
                                    val edges = io.github.karlagathon.signumpdf.scan.CaptureEdges.refine(p.file, it)
                                    if (p.kind.idDocument || p.kind == ScanKind.BUSINESS) CropGeometry.expand(edges, 1.04f) else edges
                                }
                            }
                        }
                    }
                    // a page without confident edges keeps its crop — nothing is cut blindly
                    val next = pages.mapIndexed { i, p ->
                        val e = found[i]
                        if (i in found && e == null) missed++
                        if (e != null && pages[i].file == snapshot.getOrNull(i)?.file) p.copy(crop = e, noEdges = false) else p
                    }
                    userCommit(next, selected)
                    found.forEach { (i, e) -> if (e != null) next.getOrNull(i)?.file?.absolutePath?.let { path ->
                        if (ScanWhy153.find(softPages, path) in setOf(ScanWhy153.NO_EDGES, ScanWhy153.CHECK_EDGES)) softPages = ScanWhy153.put(softPages, path, null) } }
                    if (missed > 0) App.toast(App.str(R.string.p145_edges_missed, missed))
                }
            },
            rotate = { set, deg -> userCommit(pages.mapIndexed { i, p -> if (i in set) p.copy(rotation = (p.rotation + deg) % 360) else p }, selected) },
            adjust = { set, b, k, st -> userCommit(pages.mapIndexed { i, p -> if (i in set) p.copy(brightness = b, contrast = k, strength = st) else p }, selected) },
            move = { from, to -> if (from in pages.indices && to in pages.indices)
                userCommit(pages.toMutableList().apply { add(to, removeAt(from)) }, if (selected == from) to else selected) },
            delete = { set ->
                val next = pages.filterIndexed { i, _ -> i !in set }
                userCommit(next, selected.coerceAtMost((next.size - 1).coerceAtLeast(0)))
                if (next.isEmpty()) App.back()
            },
        )
    fun taken159() = io.github.karlagathon.signumpdf.ui.v159.Left159.taken(pages.map { it.file.absolutePath }, off159)
    /** null = all of them */
    fun part159(): Set<Int>? = taken159().takeIf { it.size < pages.size }
    fun openSave153(only: Set<Int>?) { saveOnly = only; if (readyName.isBlank()) readyName = name(); documentReady = true }
    fun startShare153() { if (taken159().isEmpty()) pagesOpen159 = true else share(only = part159()) }
    fun startSave153() { if (taken159().isEmpty()) pagesOpen159 = true else if (last159 != null && addTo == null && pages.none { it.kind.idDocument }) where159 = true else openSave153(part159()) }
    // the document that was used last and can be written to
    LaunchedEffect(Unit) {
        last159 = withContext(Dispatchers.IO) { Prefs.recents.filter { it.mime == "application/pdf" }.take(6).firstNotNullOfOrNull { r -> runCatching {
            val u = android.net.Uri.parse(r.uri); val m = FileIO.meta(ctx, u)
            if (!(m.writable || own159(u)) || ctx.contentResolver.openInputStream(u)?.use { it.read() } != '%'.code) null else io.github.karlagathon.signumpdf.ui.v159.Target159(r.uri, r.name.removeSuffix(".pdf"), Prefs.pageCount151(r.uri)) }.getOrNull() } }
    }
    fun openTarget159(u: android.net.Uri) = App.openDocument(u) { s ->
        if (s.info?.canModify != true || s.info?.encrypted == true) { App.toast(App.str(R.string.d159_locked_doc)); io.github.karlagathon.signumpdf.data.Sessions.close(s.id) } else { where159 = false; place159 = s } }
    val pickTarget159 = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) openTarget159(u) }
    /** the pages go into [target] before page [at]; the document is saved, and the step can be undone in it */
    fun addAt159(target: io.github.karlagathon.signumpdf.data.DocumentSession, at: Int) {
        val part = part159(); val snapshot = part?.let { o -> pages.filterIndexed { i, _ -> i in o } } ?: pages
        App.launchBusy(App.str(R.string.saving), Diagnostics.Operation.SCAN_SAVE) {
            val temp = File.createTempFile("scan_add_", ".pdf", ctx.cacheDir); val joined = File.createTempFile("scan_join_", ".pdf", ctx.cacheDir)
            try {
                withContext(Dispatchers.IO) { writeScanPdf(snapshot, temp, scanLayout()) }
                val n = target.geoms.size
                if (at >= n) target.commitNative(label = io.github.karlagathon.signumpdf.data.HistoryLabel(R.string.history_scan_added)) { a, b -> PdfTools.merge(listOf(a, temp), b) }
                else target.commitPages(ctx) { a, b ->
                    PdfTools.merge(listOf(a, temp), joined)
                    val all = io.github.karlagathon.signumpdf.pdf.PdfEngine.withDoc(joined) { it.numberOfPages }
                    PdfTools.reorder(joined, b, (0 until at) + (n until all) + (at until n))
                }
            } finally { temp.delete(); joined.delete() }
            target.lastPage = at
            // the document on the phone is written at once; what it was before is kept as a version
            val u = target.sourceUri
            if (u != null && (target.sourceWritable || own159(u))) runCatching {
                val out = target.protectedCopy(ctx, !Prefs.flattenOnSave)
                try { withContext(Dispatchers.IO) {
                    io.github.karlagathon.signumpdf.pdf.PdfEngine.withDoc(out) { require(it.numberOfPages == target.geoms.size) }
                    io.github.karlagathon.signumpdf.data.Versions.keep(ctx, u); FileIO.writeToUri(ctx, out, u) } } finally { out.delete() }
                target.markSaved()
            }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; App.fail(it) }
            place159 = null
            App.toast(App.str(R.string.scan_pages_added, snapshot.size))
            val to = io.github.karlagathon.signumpdf.ui.Screen.Workspace(target.id, io.github.karlagathon.signumpdf.ui.WsMode.VIEW)
            if (part == null) { ScanSession.clear(ctx); App.home(); App.go(to) } else { pagesOpen159 = false; App.go(to) }
        }
    }
    // 1.5.9 "Fali li stranica?": the printed page numbers are read on the phone, only until the first page without one
    LaunchedEffect(pages, backgroundBusy) {
        if (backgroundBusy > 0 || pages.size !in 2..80 || addTo != null || pages.any { it.kind != ScanKind.DOCUMENT }) { gap159 = null; return@LaunchedEffect }
        kotlinx.coroutines.delay(700)
        val list = pages.map { p ->
            val key = p.file.absolutePath + "|" + p.crop.contentHashCode() + "|" + p.rotation
            if (key !in read159) read159[key] = withContext(Dispatchers.Default) { runCatching { number159(p) }.getOrNull() }
            read159[key] ?: run { gap159 = null; return@LaunchedEffect }
        }
        gap159 = io.github.karlagathon.signumpdf.scan.PageGap159.of(list)
    }
    val gapNow159 = gap159?.takeIf { it.missing.toString() != gapOff159 }
    fun take159(n: Int) { gapOff159 = ""; wanted159 = n; continuous = false; scanKind = ScanKind.DOCUMENT; provider = ScannerProvider.SIGNUM; capture(askMode = false) }
    place159?.let { s -> io.github.karlagathon.signumpdf.ui.v159.Place159(s, taken159().size, { k -> taken159().sorted().getOrNull(k)?.let { pageThumb(pages[it]) } }, { addAt159(s, it) }) {
        place159 = null; io.github.karlagathon.signumpdf.data.Sessions.close(s.id); where159 = true }; return }
    if (where159) last159?.let { l -> io.github.karlagathon.signumpdf.ui.v159.Where159(taken159().size, l, { where159 = false; openSave153(part159()) }, { openTarget159(android.net.Uri.parse(l.uri)) }, { pickTarget159.launch(arrayOf("application/pdf")) }) { where159 = false }; return }
    if (pagesOpen159 && pages.size > 1 && !isCard) {
        val keys = io.github.karlagathon.signumpdf.ui.v159.Left159.keys(pages.map { it.file.absolutePath })
        io.github.karlagathon.signumpdf.ui.v159.Pages159(pages.size, taken159(), !capturing && App.busy == null && !pendingSave && backgroundBusy == 0, { i -> pages.getOrNull(i)?.let { pageThumb(it, 320) } },
            big = { i, close -> val b = pages.getOrNull(i)?.let { pageThumb(it, 2000) }; if (b != null) ZoomImage(b, i) { close() } },
            onToggle = { i -> off159 = if (keys[i] in off159) off159 - keys[i] else off159 + keys[i] }, onAll = { off159 = emptySet() }, onNone = { off159 = keys.toSet() },
            onThrow = {
                val t = taken159(); val gone = pages.size - t.size
                userCommit(pages.filterIndexed { i, _ -> i in t }, 0); off159 = emptySet()
                App.toastAction(App.str(R.string.d153_pages_removed, gone), App.str(R.string.undo)) { undo149() }
            }, onShare = { startShare153() }, onSave = { startSave153() }, onContinue = { pagesOpen159 = false; continue158() }) { pagesOpen159 = false }
        return
    }
    if (fullPreview && page != null) {
        Column(Modifier.fillMaxSize().background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing).testTag("scan_full_preview")) {
            Box(Modifier.fillMaxWidth().weight(1f).clipToBounds(), contentAlignment = Alignment.Center) {
                if (preview != null) ZoomImage(preview.bitmap, reviewPage ?: page) { fullPreview = false }
                else Text(stringResource(if (previewFailed) R.string.scan_preview_failed else R.string.loading), color = colors.text)
                Box(Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)
                    .clip(CircleShape).background(colors.surface)) {
                    Bigicon(Icons.Outlined.MoreVert, stringResource(R.string.viewer_show_controls), true) { fullPreview = false }
                }
            }
            if (pages.size > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically) {
                Bigicon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.previous), selected > 0) { index = selected - 1 }
                Text(stringResource(R.string.scan_page_counter, selected + 1, pages.size), color = colors.text)
                Bigicon(Icons.AutoMirrored.Outlined.ArrowForward, stringResource(R.string.next), selected < pages.lastIndex) { index = selected + 1 }
            }
        }
        return
    }

    if (!isCard && addTo == null && page != null) {
        val idle = !capturing && App.busy == null && !pendingSave && imageExport == null && backgroundBusy == 0
        fun targets149(): Set<Int> = Scope149.targets(scope149, selected, picked149, pages.size)
        fun openTool(k: String?) { tool149 = k; scope149 = Scope149.THIS; picked149 = emptySet() }
        BackHandler(enabled = tool149 != null) { openTool(null) }
        var removeAll153 by remember { mutableStateOf(false) }
        if (removeAll153) SignumDialog(stringResource(R.string.remove), { removeAll153 = false }, stringResource(R.string.remove), {
            removeAll153 = false
            pageActs.delete(pages.indices.toSet())
        }, dismissLabel = stringResource(R.string.cancel)) { Hint(stringResource(R.string.p145_delete_n, pages.size)) }
        val toolLabels: Map<String, Pair<String, androidx.compose.ui.graphics.vector.ImageVector>> = mapOf(
            "filter" to (stringResource(R.string.d149_tool_filter) to Icons.Outlined.Tune),
            "crop" to (stringResource(R.string.crop) to Icons.Outlined.Crop),
            "rotate" to (stringResource(R.string.scan_rotate) to Icons.AutoMirrored.Outlined.RotateRight),
            "retake" to (stringResource(R.string.scan_retake) to Icons.Outlined.PhotoCamera),
            "format" to (stringResource(R.string.d149_tool_format) to Icons.Outlined.Description),
            "adjust" to (stringResource(R.string.d149_tool_light) to androidx.compose.material.icons.Icons.Outlined.WbSunny),
            "sign" to (stringResource(R.string.d149_tool_sign) to androidx.compose.material.icons.Icons.Outlined.Draw),
            "edges" to (stringResource(R.string.d149_tool_edges_all) to androidx.compose.material.icons.Icons.Outlined.AutoFixHigh),
            "blank" to (stringResource(R.string.d149_tool_blank) to androidx.compose.material.icons.Icons.Outlined.Block),
            "ocr" to (stringResource(R.string.d149_tool_ocr) to androidx.compose.material.icons.Icons.Outlined.TextFields),
            "cut" to (stringResource(R.string.scan_cut) to Icons.Outlined.ContentCut),
            "gallery" to (stringResource(R.string.quick_gallery) to Icons.Outlined.PhotoLibrary),
            "export" to (stringResource(R.string.d149_tool_images) to Icons.Outlined.Image),
            "duplicate" to (stringResource(R.string.duplicate) to Icons.Outlined.ContentCopy),
            "remove" to (stringResource(R.string.remove) to Icons.Outlined.Delete),
        )
        fun detectBlank() {
            val snapshot = pages
            App.launchBusy(App.str(R.string.loading)) {
                val candidates = withContext(Dispatchers.IO) {
                    snapshot.indices.filter { i ->
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        snapshot[i].back == null && io.github.karlagathon.signumpdf.scan.BlankScan.candidate(snapshot[i].file)
                    }
                }
                if (pages === snapshot) { if (candidates.isEmpty()) App.toast(App.str(R.string.d149_no_blank)) else blankCandidates = candidates }
            }
        }
        val run: Map<String, () -> Unit> = mapOf(
            "filter" to { openTool("filter"); if (!filtersSeen) { filtersSeen = true; io.github.karlagathon.signumpdf.data.Prefs.scanFiltersSeen = true } },
            "crop" to { openTool("crop") },
            "rotate" to { openTool("rotate") },
            "retake" to { retakeCurrent() },
            "format" to { openTool("format") },
            "adjust" to { openTool("adjust") },
            "sign" to { if (io.github.karlagathon.signumpdf.ui.sign.VaultGate.open) openTool("sign")
                else io.github.karlagathon.signumpdf.ui.sign.VaultGate.authenticate({ openTool("sign") }, {}) },
            "edges" to { pageActs.autoEdges(pages.indices.toSet()) },
            "blank" to { detectBlank() },
            "ocr" to { ocrOnSave149 = !ocrOnSave149; App.toast(App.str(if (ocrOnSave149) R.string.d149_ocr_on else R.string.d149_ocr_off)) },
            "cut" to {
                val (left, right) = QuadDetector.splitBook(page.crop)
                userCommit(pages.toMutableList().apply { set(selected, page.copy(crop = left)); add(selected + 1, page.copy(crop = right)) }, selected)
            },
            "gallery" to { importImages.launch(arrayOf("image/*")) },
            "export" to { openTool("export") },
            "duplicate" to { userCommit(pages.toMutableList().apply { add(selected + 1, page) }, selected + 1) },
            // 1.5.3: with several pages Remove asks which — this one, picked ones or all
            "remove" to { if (pages.size > 1) openTool("remove") else discardDialog = true },
        )
        @Suppress("UNUSED_VARIABLE") val rev149 = io.github.karlagathon.signumpdf.data.Prefs.barRevision145
        val shownTools = io.github.karlagathon.signumpdf.data.Prefs.barLayout145("scan149", SCAN_TOOLS149).filter { it.second }
            .mapNotNull { (k, _) -> toolLabels[k]?.let { (l, ic) -> ScanTool149(k, ic, l, enabled = idle || k == "ocr",
                active = (k == "ocr" && ocrOnSave149), danger = k == "remove", run = run.getValue(k)) } }
        Column(Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.navigationBars).testTag("scan_preview")) {
            SignumTopBar(stringResource(R.string.scan_preview_header), onBack = { if (tool149 != null) openTool(null) else exit() }) {
                // idea 6: Undo beside the title
                Box(Modifier.size(48.dp).clip(CircleShape).background(if (history149.isNotEmpty()) Color(0xFF3A3122) else Color.Transparent)
                    .clickable(enabled = history149.isNotEmpty() && idle, role = androidx.compose.ui.semantics.Role.Button) { undo149() }
                    .testTag("scan149_undo"), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), tint = if (history149.isNotEmpty()) Gold149 else colors.muted)
                }
            }
            val low158 = io.github.karlagathon.signumpdf.ui.components.fit157().low
            // the page; tap = whole screen (idea 7), hold = the original photo (idea 3)
            // 1.5.3: the real reason when something is not right, else a short "cut out" that goes away by itself
            val note158: @Composable () -> Unit = {
            val why153 = ScanWhy153.find(softPages, page.file.absolutePath)
            if (why153 != null) ScanWhyRow153(why153, idle, onCrop = { crop = true }, onRetake = { retakeCurrent() },
                onClose = { softPages = ScanWhy153.put(softPages, page.file.absolutePath, null) })
            else if (gapNow159 != null) io.github.karlagathon.signumpdf.ui.v159.Plate159(androidx.compose.material.icons.Icons.Outlined.FindInPage, stringResource(R.string.d159_missing, gapNow159.missing.first()), stringResource(R.string.d159_missing_sub), "gap159",
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), onClick = { if (idle) take159(gapNow159.missing.first()) }) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = androidx.compose.ui.semantics.Role.Button) { gapOff159 = gapNow159.missing.toString() }.testTag("gap159_close"), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color(0xFFC9C5BC), modifier = Modifier.size(22.dp)) } }
            else if (cutNote153 == page.file.absolutePath) CutNote153 { cutNote153 = null }
            }
            val sheet158: @Composable (Modifier) -> Unit = { where -> Box(where.clipToBounds()) {
                val original = if (holdOriginal149) originalPreview(page.file, 1600) else null
                val shown = original ?: preview?.bitmap
                if (shown != null) Box(Modifier.fillMaxSize().testTag("scan_expand_preview")) {
                    ZoomImage(shown, reviewPage ?: page, onHold = { holdOriginal149 = it }) { fullPreview = true }
                } else Text(stringResource(if (previewFailed) R.string.scan_preview_failed else R.string.loading),
                    color = colors.text, modifier = Modifier.align(Alignment.Center).padding(12.dp))
                if (holdOriginal149) Box(Modifier.align(Alignment.TopCenter).padding(top = 10.dp).clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF26241F)).border(1.dp, Gold149, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("scan149_original_label")) {
                    Text(stringResource(R.string.d149_original_hint), color = Color(0xFFE2C98F), fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                }
                // idea 2: the placed signature is moved with a finger right on the page
                if (tool149 == "sign") page.sign?.let(SignSpec149::parse)?.let { spec ->
                    SignOnPage149(spec, preview?.bitmap, io.github.karlagathon.signumpdf.sign.SignatureVault.loadBitmap(spec.id)) { next ->
                        commit(pages.mapIndexed { i, p -> if (i == selected) p.copy(sign = next.encode()) else p }, selected)
                    }
                }
                if (pages.size > 1 && tool149 == null && undoBar149 == null && !holdOriginal149)
                    io.github.karlagathon.signumpdf.ui.v159.Stack159(taken159().size, pages.size, idle, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)) { pagesOpen159 = true }
                undoBar149?.let { msg ->
                    Row(Modifier.align(Alignment.BottomCenter).padding(10.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF26241F)).border(1.dp, Gold149, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("scan149_undo_bar"), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, color = colors.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text(stringResource(R.string.undo), color = Gold149, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { undo149() }.padding(10.dp).testTag("scan149_undo_bar_btn"))
                    }
                    LaunchedEffect(msg) { kotlinx.coroutines.delay(4000); if (undoBar149 == msg) undoBar149 = null }
                }
            } }
            val below158: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
            if (preview?.fallback == true) Text(stringResource(R.string.scan_gray_fallback), color = colors.text2,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp))
            // at most ~5 big thumbnails, the rest by swiping (owner: for weak eyes); 1.5.3: none for a single page
            if (pages.size > 1 && !(low158 && tool149 != null)) ScanThumbs149(pages.size, selected, idle, { i -> pageThumb(pages[i]) },
                warn = { i -> pages.getOrNull(i)?.let { ScanWhy153.find(softPages, it.file.absolutePath) } != null },
                onSelect = { index = it },
                onWarn = { i -> index = i },
                onMove = { from, to -> pageActs.move(from, to) },
                onDuplicate = { i -> userCommit(pages.toMutableList().apply { add(i + 1, pages[i]) }, i + 1) },
                onRotate = { i -> pageActs.rotate(setOf(i), 90) },
                onRemove = { i ->
                    val next = pages.filterIndexed { k, _ -> k != i }
                    if (next.isEmpty()) discardDialog = true
                    else { userCommit(next, selected.coerceAtMost(next.lastIndex)); undoBar149 = App.str(R.string.d149_page_removed, i + 1) }
                }, gap = gapNow159, onTake = { n -> take159(n) })
            if (!low158) note158()
            if (!low158 || (tool149 == null && pages.size > 1)) HorizontalDivider149()
            when (tool149) {
                null -> ScanToolRow149(shownTools, ScanTool149("edit", EditIcon149, stringResource(R.string.d149_tool_edit)) { editor149 = true })
                "filter" -> ScanToolPanel149(stringResource(R.string.d149_tool_filter), { openTool(null) }, scope149, pages.size,
                    { k -> if (k == Scope149.PICKED) pick149 = true else scope149 = k }) {
                    FilterStrip149(page, ScanFilter.documentOrder) { f -> pageActs.filter(targets149(), f) }
                }
                "crop" -> ScanToolPanel149(stringResource(R.string.crop), { openTool(null) }, scope149, pages.size,
                    { k -> if (k == Scope149.PICKED) pick149 = true else scope149 = k }) {
                    ScanOptionRow149(listOf(
                        ScanTool149("auto", androidx.compose.material.icons.Icons.Outlined.AutoFixHigh, stringResource(R.string.d149_crop_auto), idle) { pageActs.autoEdges(targets149()) },
                        ScanTool149("whole", Icons.Outlined.Fullscreen, stringResource(R.string.d149_crop_whole), idle) {
                            val t = targets149(); userCommit(pages.mapIndexed { i, p -> if (i in t) p.copy(crop = Perspective.FULL.copyOf(), noEdges = false) else p }, selected) },
                        ScanTool149("free", Icons.Outlined.Crop, stringResource(R.string.d149_crop_free), idle) { crop = true },
                    ))
                }
                "rotate" -> ScanToolPanel149(stringResource(R.string.scan_rotate), { openTool(null) }, scope149, pages.size,
                    { k -> if (k == Scope149.PICKED) pick149 = true else scope149 = k }) {
                    ScanOptionRow149(listOf(
                        ScanTool149("r90", Icons.AutoMirrored.Outlined.RotateRight, stringResource(R.string.scan_rot_right), idle) { pageActs.rotate(targets149(), 90) },
                        ScanTool149("l90", RotateLeftIcon149, stringResource(R.string.scan_rot_left), idle) { pageActs.rotate(targets149(), 270) },
                        ScanTool149("r180", androidx.compose.material.icons.Icons.Outlined.Sync, "180°", idle) { pageActs.rotate(targets149(), 180) },
                    ))
                }
                "format" -> ScanToolPanel149(stringResource(R.string.d149_tool_format), { openTool(null) }, null, pages.size, {}) {
                    FormatRows149()
                }
                "adjust" -> ScanToolPanel149(stringResource(R.string.d149_tool_light), { openTool(null) }, scope149, pages.size,
                    { k -> if (k == Scope149.PICKED) pick149 = true else scope149 = k }) {
                    LightRows149(page.brightness, page.contrast, page.strength) { b, k, st -> pageActs.adjust(targets149(), b, k, st) }
                }
                "sign" -> ScanToolPanel149(stringResource(R.string.d149_tool_sign), { openTool(null) }, null, pages.size, {}) {
                    SignRow149(current = page.sign?.let(SignSpec149::parse)?.id, onPick = { id ->
                        val old = page.sign?.let(SignSpec149::parse)
                        userCommit(pages.mapIndexed { i, p -> if (i == selected) p.copy(sign = SignSpec149(id, old?.x ?: .55f, old?.y ?: .78f, old?.w ?: .32f).encode()) else p }, selected)
                    }, onRemove = {
                        userCommit(pages.mapIndexed { i, p -> if (i == selected) p.copy(sign = null) else p }, selected)
                    }, onNew = { App.go(io.github.karlagathon.signumpdf.ui.Screen.Signatures) })
                }
                "export" -> ScanToolPanel149(stringResource(R.string.d149_tool_images), { openTool(null) }, null, pages.size, {}) {
                    ScanOptionRow149(listOf(false to R.string.scan_format_jpg, true to R.string.scan_format_png).map { (png, label) ->
                        ScanTool149(if (png) "png" else "jpg", Icons.Outlined.Image, stringResource(label), idle) {
                            imageExport = png
                            val extension = if (png) "png" else "jpg"
                            exportImage.launch(name().substringBeforeLast('.') + ".$extension" to if (png) "image/png" else "image/jpeg")
                        }
                    })
                }
                "remove" -> ScanToolPanel149(stringResource(R.string.remove), { openTool(null) }, scope149, pages.size,
                    { k -> if (k == Scope149.PICKED) pick149 = true else scope149 = k }) {
                    ScanOptionRow149(listOf(ScanTool149("remove_now", Icons.Outlined.Delete, stringResource(R.string.d153_remove_n, targets149().size), idle) {
                        val t = targets149()
                        if (t.size >= pages.size) removeAll153 = true
                        else {
                            pageActs.delete(t); openTool(null)
                            undoBar149 = App.str(R.string.d153_pages_removed, t.size)
                        }
                    }))
                }
                else -> Unit
            }
            }
            val bottom158: @Composable () -> Unit = { ScanBottom149(idle, onShare = { startShare153() }, onSave = { startSave153() }, onContinue = { if (gapNow159 != null) take159(gapNow159.missing.first()) else continue158() },
                taken = if (pages.size > 1) taken159().size else 0, take = gapNow159?.missing?.first()) }
            // 1.5.8: a phone lying down — the page at the left with the whole height, everything else beside it
            if (low158) Row(Modifier.fillMaxWidth().weight(1f)) {
                // what there is to say about the page stands under the page, so the tools keep their names
                Column(Modifier.weight(1f).fillMaxHeight()) { sheet158(Modifier.fillMaxWidth().weight(1f)); note158() }
                // Share, Save and Continue always stay in sight; only the tools above them scroll when there is no room
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) { below158() }
                    bottom158()
                }
            } else { sheet158(Modifier.fillMaxWidth().weight(1f)); below158(); bottom158() }
        }
        if (pick149) PickPages149(pages.size, picked149, { i -> pageThumb(pages[i]) },
            onDone = { picked149 = it; scope149 = Scope149.PICKED; pick149 = false }, onCancel = { pick149 = false })
        if (editor149) ScanToolsEditor149(toolLabels) { editor149 = false }
    } else Column(Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.navigationBars).testTag("scan_preview")) {
        SignumTopBar(stringResource(R.string.scan_preview_header), onBack = { exit() }) {
            if (page != null) {
                Text(stringResource(R.string.scan_page_counter, selected + 1, pages.size), color = colors.text)
            }
        }
        if (page == null) {
            Column(Modifier.padding(16.dp)) {
                if (capturing) Text(stringResource(R.string.loading), color = colors.text)
                else {
                    SButton(stringResource(R.string.t_scan), { capture() }, outlined = false)
                    SButton(stringResource(R.string.quick_gallery), { importImages.launch(arrayOf("image/*")) }, outlined = false)
                }
            }
        } else {
            val idle = !capturing && App.busy == null && !pendingSave && imageExport == null && backgroundBusy == 0
            // document first: the whole page fits the viewport; pinch zoom is anchored at the fingers
            Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
                if (preview != null) Box(Modifier.fillMaxSize().testTag("scan_expand_preview")) {
                    ZoomImage(preview.bitmap, reviewPage ?: page) { if (toolsOpen) toolsOpen = false else fullPreview = true }
                } else Text(stringResource(if (previewFailed) R.string.scan_preview_failed else R.string.loading),
                    color = colors.text, modifier = Modifier.align(Alignment.Center).padding(12.dp))
                // the rest of the page tools (order, cut, gallery, blank pages…) stay one tap away
                ScanFloatingTools(false, { toolsPanel = true }, emptyList(), Modifier.align(Alignment.TopEnd).padding(8.dp))
            }
            // beta.12: A4 / Front / Back as one segmented control (was three big gold-framed buttons)
            if (isCard) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clip(RoundedCornerShape(16.dp))
                .background(colors.surface).padding(4.dp)) {
                listOf(0 to R.string.scan_id_a4, 1 to R.string.scan_id_front, 2 to R.string.scan_id_rear).forEach { (tab, text) ->
                    val on = cardTab == tab
                    val ok = idle && (tab != 2 || page.back != null)
                    Box(Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (on) Color.White else Color.Transparent)
                        .selectable(selected = on, enabled = ok, role = androidx.compose.ui.semantics.Role.Tab) { cardTab = tab }.testTag("scan_id_tab_$tab"), contentAlignment = Alignment.Center) {
                        Text(stringResource(text), color = if (on) Color(0xFF111111) else if (ok) colors.text else colors.muted,
                            fontSize = 14.sp, fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.SemiBold else null, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
            if (preview?.fallback == true) Text(stringResource(R.string.scan_gray_fallback), color = colors.text2,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp))
            // 1.3.7 beta.3 (redesign 1.8): page thumbnails + camera tile instead of the previous / next arrows
            if (addTo == null) ScanThumbStrip(pages.size, selected, idle, { i -> pageThumb(pages[i]) },
                onSelect = { index = it }, onAdd = { capture(askMode = false) })
            // 1.5.3: the real reason, with Crop and Retake — never blocked
            ScanWhy153.find(softPages, page.file.absolutePath)?.let { why ->
                ScanWhyRow153(why, idle, onCrop = { crop = true }.takeIf { !isCard || editingSide }, onRetake = { softPages = ScanWhy153.put(softPages, page.file.absolutePath, null); capture(selected) },
                    onClose = { softPages = ScanWhy153.put(softPages, page.file.absolutePath, null) })
            }
            if (isCard && page.back == null) {
                SButton(stringResource(R.string.scan_card_back_btn), { capture(cardFront = page.file.absolutePath) },
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), enabled = idle)
            }
            // 1.2.4: page format always visible before saving / sharing (one tap to change)
            if (isCard) Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(18.dp)).background(colors.surface)
                .border(1.dp, colors.cardOutline, RoundedCornerShape(18.dp)).clickable(enabled = idle) { layoutDialog = true }
                .padding(horizontal = 12.dp, vertical = 7.dp).testTag("scan_id_size"), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Description, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.scan_id_a4) + " · " + java.text.NumberFormat.getPercentInstance().format(page.cardScale / 100.0),
                    color = colors.text, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
            }
            else ScanLayoutChip(idle) { layoutDialog = true }
            // next update: four page tools (Filter shows the current look), then the actions, then Done
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(22.dp))
                .background(colors.surface).border(1.dp, colors.cardOutline, RoundedCornerShape(22.dp)).padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly) {
                ScanToolButton(Icons.Outlined.Tune, stringResource(R.string.scan_cat_enhance), "scan_filters", enabled && (!isCard || editingSide), accent = true,
                    badge = !filtersSeen) {
                    filterDraft = editPage?.filter
                    if (!filtersSeen) { filtersSeen = true; io.github.karlagathon.signumpdf.data.Prefs.scanFiltersSeen = true }
                }
                ScanToolButton(Icons.Outlined.Crop, stringResource(R.string.crop), "scan_quick_crop", enabled && (!isCard || editingSide)) { crop = true }
                ScanToolButton(Icons.AutoMirrored.Outlined.RotateRight, stringResource(R.string.scan_rotate), "scan_quick_rotate", enabled && (!isCard || editingSide)) { rotateSide(90) }
                ScanToolButton(Icons.Outlined.PhotoCamera, stringResource(R.string.scan_retake), "scan_quick_retake", idle && (!isCard || editingSide)) { retakeCurrent() }
                ScanToolButton(Icons.Outlined.Delete, stringResource(R.string.remove), "scan_quick_remove", idle, danger = true) { discardDialog = true }
            }
            if (addTo != null) SButton(stringResource(R.string.scan_add_to_document, pages.size), { addToDocument() },
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp).testTag("scan_add_to_document"), enabled = idle, primary = true)
            else ScanBottom149(idle, onShare = { share() }, onSave = { openSave153(null) }, onContinue = { capture(askMode = false) })
        }
    }
    if (googleError != null) SignumDialog(stringResource(R.string.t_scan), { googleError = null },
        stringResource(R.string.ok), {
            googleError = null
            if (pages.isEmpty()) { ScanSession.clear(ctx); App.back() }
        }) {
        Hint(stringResource(googleError ?: R.string.scan_capture_unavailable))
    }
    if (leaveDialog) SignumDialog(stringResource(R.string.scan_leave_title), { leaveDialog = false },
        stringResource(R.string.scan_discard_session), { ScanSession.clear(ctx); App.back() },
        dismissLabel = stringResource(R.string.scan_cancel_keep)) {
        Hint(stringResource(R.string.scan_leave_text, pages.size))
        // 1.3.7 beta.3 (redesign 1.8): "Save and exit" first — leaving should not cost the pages
        if (pages.isNotEmpty() && addTo == null) SButton(stringResource(R.string.save), {
            leaveDialog = false
            if (readyName.isBlank()) readyName = name()
            documentReady = true
        }, Modifier.fillMaxWidth().padding(top = 8.dp).testTag("scan_leave_save"), primary = true, icon = Icons.Outlined.Check)
    }
    if (layoutDialog && isCard && page != null) IdSizeDialog(page, { layoutDialog = false }) { percent ->
        commit(pages.toMutableList().apply { set(selected, page.copy(cardScale = percent)) }, selected)
        cardTab = 0
        layoutDialog = false
    } else if (layoutDialog) ScanLayoutDialog { layoutDialog = false }
    if (discardDialog) SignumDialog(stringResource(R.string.scan_remove_page), { discardDialog = false }, stringResource(R.string.discard), {
        discardDialog = false
        val next = pages.toMutableList().apply { removeAt(selected) }
        commit(next, selected.coerceAtMost((next.size - 1).coerceAtLeast(0)))
        if (next.isEmpty()) App.back()
    }, dismissLabel = stringResource(R.string.cancel)) { Hint(stringResource(R.string.scan_discard_current, selected + 1)) }

    editPage?.let { editable -> filterDraft?.let { draft ->
        var thumbnails by remember(editable) { mutableStateOf<Map<ScanFilter, Bitmap>>(emptyMap()) }
        LaunchedEffect(editable) {
            try {
                thumbnails = withContext(Dispatchers.Default) {
                    ScanFilter.documentOrder.associateWith { filter ->
                        val choice = if (filter.isDocumentBw) ScanFilter.DOCUMENT_BW_EXPLICIT else filter
                        renderScanPage(editable.copy(filter = choice), 256, composeCard = false)?.bitmap ?: throw java.io.IOException()
                    }
                }
            } catch (failure: kotlinx.coroutines.CancellationException) { throw failure }
            catch (failure: Exception) { App.fail(failure) }
            catch (failure: OutOfMemoryError) { App.fail(failure) }
        }
        // large live preview of the selected (not yet applied) filter and adjustment; obsolete renders are cancelled
        var draftPreview by remember(editable) { mutableStateOf<Bitmap?>(null) }
        var brightness by remember(editable) { mutableIntStateOf(editable.brightness) }
        var contrast by remember(editable) { mutableIntStateOf(editable.contrast) }
        var strength by remember(editable) { mutableIntStateOf(editable.strength) }
        var allPages by remember(editable) { mutableStateOf(false) }
        var comparing by remember(editable) { mutableStateOf(false) }
        var discardDraft by remember(editable) { mutableStateOf(false) }
        var original by remember(editable) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(editable, comparing) {
            original = if (comparing) withContext(Dispatchers.Default) {
                try { straight(editable.file, editable.crop, editable.rotation, 900, editable.recipe == 1) }
                catch (_: Exception) { null } catch (_: OutOfMemoryError) { null }
            } else null
        }
        val compatible = pages.count { it.kind == editable.kind && it.recipe == editable.recipe }
        val dirty = draft != editable.filter || brightness != editable.brightness || contrast != editable.contrast ||
            strength != editable.strength
        fun closeEnhance() { if (dirty) discardDraft = true else filterDraft = null }
        LaunchedEffect(editable, draft, brightness, contrast, strength) {
            val choice = if (draft.isDocumentBw) ScanFilter.DOCUMENT_BW_EXPLICIT else draft
            kotlinx.coroutines.delay(120)
            draftPreview = try {
                withContext(Dispatchers.Default) {
                    renderScanPage(editable.copy(filter = choice, brightness = brightness, contrast = contrast, strength = strength), 900, composeCard = false)?.bitmap
                }
            } catch (failure: kotlinx.coroutines.CancellationException) { throw failure }
            catch (_: Exception) { null } catch (_: OutOfMemoryError) { null }
        }
        // next update: tap a look to apply it at once; four big previews first, the rest under "Other filters"
        fun applyLook(look: ScanFilter, close: Boolean) {
            val filter = if (look.isDocumentBw) ScanFilter.DOCUMENT_BW_EXPLICIT else look
            if (isCard) {
                replaceEditedSide(editable.copy(filter = filter, brightness = brightness, contrast = contrast, strength = strength))
                filterDraft = null
                return
            }
            val next = pages.mapIndexed { i, p ->
                if (i == selected || (allPages && p.kind == editable.kind && p.recipe == editable.recipe))
                    p.copy(filter = filter, brightness = brightness, contrast = contrast, strength = strength)
                else p
            }
            if (next != pages) commit(next, selected)
            if (close) filterDraft = null
        }
        var showOthers by remember(editable) { mutableStateOf(draft in ScanFilter.others) }
        var showAdjust by remember(editable) { mutableStateOf(brightness != 0 || contrast != 0 || strength != 100) }
        SignumDialog(stringResource(R.string.scan_filters_enhance), ::closeEnhance,
            confirmLabel = stringResource(R.string.apply), onConfirm = { applyLook(draft, true) },
            extraLabel = stringResource(R.string.reset), onExtra = {
                filterDraft = editable.filter; brightness = editable.brightness; contrast = editable.contrast; strength = editable.strength
                allPages = false
            }) {
            Column(Modifier.testTag("scan_filter_sheet"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    @Composable fun PreviewSample(bitmap: Bitmap?, label: Int, modifier: Modifier) {
                        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(label), color = colors.text2, style = MaterialTheme.typography.labelMedium)
                            Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(8.dp)).background(colors.background),
                                contentAlignment = Alignment.Center) {
                                if (bitmap != null) Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
                                else Text(stringResource(R.string.loading), color = colors.text2)
                            }
                        }
                    }
                    if (comparing) PreviewSample(original, R.string.scan_filter_original, Modifier.weight(1f))
                    PreviewSample(draftPreview, scanFilterLabels.getValue(draft), Modifier.weight(1f))
                }
                SButton(stringResource(R.string.compare), { comparing = !comparing }, Modifier.fillMaxWidth(),
                    selected = comparing, outlined = false)
                fun tileSelected(f: ScanFilter) = draft == f || (draft.isDocumentBw && f.isDocumentBw)
                @Composable fun LookTile(f: ScanFilter, modifier: Modifier) {
                    val shape = RoundedCornerShape(10.dp)
                    Column(modifier.clip(shape).border(if (tileSelected(f)) 2.dp else 1.dp, if (tileSelected(f)) colors.accent else colors.separator, shape)
                        .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                            filterDraft = f
                            if (f == ScanFilter.ORIGINAL) { brightness = 0; contrast = 0; strength = 100 }
                        }
                        .semantics { this.selected = tileSelected(f) }
                        .padding(6.dp).testTag("scan_look_" + f.name.lowercase()), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(if (f in ScanFilter.main) 120.dp else 72.dp).background(Color.White), contentAlignment = Alignment.Center) {
                            val t = thumbnails[f]
                            if (t != null) Image(t.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        }
                        Text(stringResource(scanFilterLabels.getValue(f)), color = if (tileSelected(f)) colors.accent else colors.text,
                            style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                ScanFilter.main.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { pair.forEach { LookTile(it, Modifier.weight(1f)) } }
                }
                Row(Modifier.fillMaxWidth().clickable { showOthers = !showOthers }.padding(vertical = 8.dp).testTag("scan_filters_other"),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.scan_filters_other), color = colors.accent, modifier = Modifier.weight(1f))
                    Icon(if (showOthers) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = colors.accent)
                }
                if (showOthers) ScanFilter.others.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { LookTile(it, Modifier.weight(1f)) }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (!isCard && pages.size > 1) Row(Modifier.fillMaxWidth().clickable { allPages = !allPages }.padding(vertical = 4.dp).testTag("scan_apply_all"),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.scan_apply_all_pages), color = colors.text)
                        Text(stringResource(R.string.scan_recipes_compatible, compatible, pages.size), color = colors.text2)
                    }
                    androidx.compose.material3.Switch(allPages, { allPages = it }, enabled = compatible > 1)
                }
                Row(Modifier.fillMaxWidth().clickable { showAdjust = !showAdjust }.padding(vertical = 8.dp).testTag("scan_adjust_toggle"),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.scan_adjust), color = colors.text2, modifier = Modifier.weight(1f))
                    Icon(if (showAdjust) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = colors.text2)
                }
                if (showAdjust) {
                    if (draft != ScanFilter.ORIGINAL) {
                        Text(stringResource(R.string.scan_look_strength, strength), color = colors.text2)
                        androidx.compose.material3.Slider(strength.toFloat(), { strength = it.toInt() }, valueRange = 0f..100f,
                            colors = io.github.karlagathon.signumpdf.ui.workspace.sliderColors(), modifier = Modifier.testTag("scan_strength"))
                    }
                    AdjustSlider(stringResource(R.string.scan_brightness), brightness, "scan_brightness") { brightness = it }
                    AdjustSlider(stringResource(R.string.scan_contrast), contrast, "scan_contrast") { contrast = it }
                }
            }
        }
        if (discardDraft) SignumDialog(stringResource(R.string.profile_discard_title), { discardDraft = false },
            stringResource(R.string.discard), { filterDraft = null }, dismissLabel = stringResource(R.string.cancel)) {}

    } }

    blankCandidates?.let { candidates ->
        val checked = remember(candidates) { androidx.compose.runtime.mutableStateListOf<Int>() }
        var inspecting by remember { mutableStateOf<Int?>(null) }
        SignumDialog(stringResource(R.string.detect_blank_pages), { blankCandidates = null },
            stringResource(R.string.delete), {
                val before = pages
                val next = before.filterIndexed { i, _ -> i !in checked }
                if (checked.isNotEmpty() && next.isNotEmpty()) {
                    commit(next, (selected - checked.count { it < selected }).coerceIn(0, next.lastIndex))
                    removedBlanks = before
                }
                blankCandidates = null
            }, confirmEnabled = checked.isNotEmpty() && checked.size < pages.size) {
            Hint(stringResource(R.string.blank_candidates_count, candidates.size))
            androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                items(candidates.size) { item ->
                    val position = candidates[item]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val thumb = originalPreview(pages[position].file, 160)
                        if (thumb != null) Image(thumb.asImageBitmap(), stringResource(R.string.page_n, position + 1),
                            Modifier.size(64.dp).clickable { inspecting = position })
                        SButton(stringResource(R.string.page_n, position + 1), {
                            if (!checked.remove(position)) checked.add(position)
                        }, selected = position in checked)
                    }
                }
            }
        }
        inspecting?.let { i ->
            Dialog({ inspecting = null }, DialogProperties(usePlatformDefaultWidth = false)) {
                Column(Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        val image = originalPreview(pages[i].file, 2000)
                        if (image != null) ZoomImage(image, i) { inspecting = null }
                    }
                    SButton(stringResource(R.string.close), { inspecting = null })
                }
            }
        }

    }

    if (page != null && toolsPanel) {
        val idle = !capturing && App.busy == null && !pendingSave && imageExport == null && backgroundBusy == 0
        fun done() { toolsPanel = false }
        fun move(to: Int) { commit(pages.toMutableList().apply { add(to, removeAt(selected)) }, to); done() }
        val edit = buildList {
            add(ScanAction(Icons.Outlined.Crop, stringResource(R.string.crop), "scan_edit_crop", !isCard || editingSide) { done(); crop = true })
            add(ScanAction(Icons.AutoMirrored.Outlined.RotateRight, stringResource(R.string.scan_rot_right), "scan_rotate_right", !isCard || editingSide) { rotateSide(90); done() })
            add(ScanAction(Icons.AutoMirrored.Outlined.RotateLeft, stringResource(R.string.scan_rot_left), "scan_rotate_left", !isCard || editingSide) { rotateSide(270); done() })
            if (!isCard && page.back == null) add(ScanAction(Icons.Outlined.ContentCut, stringResource(R.string.scan_cut), "scan_cut") {
                val (left, right) = QuadDetector.splitBook(page.crop)
                commit(pages.toMutableList().apply {
                    set(selected, page.copy(crop = left))
                    add(selected + 1, page.copy(crop = right))
                }, selected)
                done()
            })
        }
        val enhance = listOf(
            ScanAction(Icons.Outlined.Tune, stringResource(R.string.scan_filters), "scan_panel_filters", !isCard || editingSide) { done(); filterDraft = editPage?.filter },
        )
        val manage = buildList {
            add(ScanAction(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.move_earlier), "scan_move_earlier", selected > 0) { move(selected - 1) })
            add(ScanAction(Icons.AutoMirrored.Outlined.ArrowForward, stringResource(R.string.move_later), "scan_move_later", selected < pages.lastIndex) { move(selected + 1) })
            add(ScanAction(Icons.Outlined.PhotoCamera, stringResource(R.string.scan_rescan), "scan_rescan", idle && (!isCard || editingSide)) { done(); retakeCurrent() })
            add(ScanAction(Icons.Outlined.Delete, stringResource(R.string.scan_remove_page), "scan_remove") { done(); discardDialog = true })
            add(ScanAction(Icons.Outlined.NoteAdd, stringResource(R.string.scan_continue), "scan_panel_continue", idle) { done(); continue158() })
            add(ScanAction(Icons.Outlined.PhotoLibrary, stringResource(R.string.quick_gallery), "scan_insert_gallery", idle) { done(); importImages.launch(arrayOf("image/*")) })
            if (provider == ScannerProvider.GOOGLE) add(ScanAction(Icons.Outlined.DocumentScanner,
                stringResource(R.string.scanner_internal), "scan_change_scanner", idle) {
                done()
                selectingTarget = null
                chooser = true
            })
            if (isCard && page.back == null)
                add(ScanAction(Icons.Outlined.PhotoCamera, stringResource(R.string.scan_card_back_btn), "scan_card_back", idle) { done(); capture(cardFront = page.file.absolutePath) })
            add(ScanAction(Icons.Outlined.Description, stringResource(R.string.detect_blank_pages), "scan_detect_blank") {
                done()
                val snapshot = pages
                App.launchBusy(App.str(R.string.loading)) {
                    val candidates = withContext(Dispatchers.IO) {
                        snapshot.indices.filter { i ->
                            kotlinx.coroutines.currentCoroutineContext().ensureActive()
                            val item = snapshot[i]
                            item.back == null && io.github.karlagathon.signumpdf.scan.BlankScan.candidate(item.file)
                        }
                    }
                    if (pages === snapshot) blankCandidates = candidates
                }
            })
            removedBlanks?.let { previous -> add(ScanAction(Icons.AutoMirrored.Outlined.RotateLeft, stringResource(R.string.undo), "scan_undo_blank") { commit(previous, selected); done() }) }
        }
        val format = listOf(ScanAction(Icons.Outlined.Description, stringResource(R.string.scan_layout_title), "scan_layout", idle) {
            done()
            layoutDialog = true
        })
        val export = buildList {
            for ((png, label) in listOf(false to R.string.scan_format_jpg, true to R.string.scan_format_png)) {
                add(ScanAction(Icons.Outlined.Image, if (isCard) "A4 · " + stringResource(label) else stringResource(label), if (png) "scan_export_png" else "scan_export_jpg", idle) {
                    done()
                    imageExport = png
                    val extension = if (png) "png" else "jpg"
                    exportImage.launch(name().substringBeforeLast('.') + ".$extension" to if (png) "image/png" else "image/jpeg")
                })
            }
        }
        ScanToolsPanel(toolsCategory, { toolsCategory = it }, listOf(
            stringResource(R.string.scan_edit_enhance) to (edit + enhance),
            stringResource(R.string.scan_cat_manage) to manage,
            stringResource(R.string.scan_layout_title) to format,
            stringResource(R.string.scan_cat_export) to export,
        ), onClose = { done() })
    }
    if (page != null && editPage != null && crop) Dialog({ crop = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        CropScreen(editPage, onDone = { quad ->
            replaceEditedSide(editPage.copy(crop = quad, noEdges = false))
            // 1.5.3: the corners were set by hand — "edges not found" is no longer true
            if (ScanWhy153.find(softPages, page.file.absolutePath) in setOf(ScanWhy153.NO_EDGES, ScanWhy153.CHECK_EDGES))
                softPages = ScanWhy153.put(softPages, page.file.absolutePath, null)
            crop = false
        }, onCancel = { crop = false })
    }
}

internal fun writeScanPdf(snapshot: List<ScanPage>, output: File, layout: PdfTools.PageLayout) =
    io.github.karlagathon.signumpdf.diagnostics.Diag2.span("pdf_export") { span ->
        writeScanPdf0(snapshot, output, layout)
        // 1.4.5 Diagnostics 2.0 (11): what was really written — pages, size, per-page bytes (no content)
        io.github.karlagathon.signumpdf.diagnostics.Diag2.event("pdf_export", "scan_pdf", "pages" to snapshot.size,
            "bytes" to output.length(), "bytes_per_page" to (output.length() / snapshot.size.coerceAtLeast(1)),
            "paper" to layout.paper.name, "margin_pt" to layout.marginPt, "span" to span.id)
    }

private fun writeScanPdf0(snapshot: List<ScanPage>, output: File, layout: PdfTools.PageLayout) {
    PdfTools.scanPagesToPdf(snapshot.size, output, a4 = !snapshot.all { it.kind == ScanKind.BUSINESS },
        lossless = { index ->
            val page = snapshot[index]
            page.kind == ScanKind.CARD || page.filter.isDocumentBw ||
                page.filter in setOf(ScanFilter.DOCUMENT_CLEAN, ScanFilter.GRAY, ScanFilter.HIGH_CONTRAST, ScanFilter.RECEIPT)
        },
        layout = if (snapshot.all { it.kind == ScanKind.BUSINESS } && layout == PdfTools.PageLayout()) null else layout,
        actualSize = snapshot.any { it.kind == ScanKind.CARD },
        pageLayout = { if (snapshot[it].kind == ScanKind.CARD) PdfTools.PageLayout(
            paper = PdfTools.Paper.A4, orientation = PdfTools.Orientation.PORTRAIT, marginPt = 0f) else null },
        sheet = { position -> snapshot[position].takeIf { it.kind == ScanKind.CARD }?.let(::idSheetImages) }) { position ->
        val rendered = renderScanPage(snapshot[position]) ?: throw java.io.IOException()
        // 1.4.5 Diagnostics 2.0 (10 / item 41): the filter asked for and what the page really became
        io.github.karlagathon.signumpdf.diagnostics.Diag2.event("filter", "page_render", "requested" to snapshot[position].filter.name,
            "actual" to if (rendered.binary) "BINARY_1BIT" else if (rendered.fallback) "GRAY_FALLBACK" else "RGB",
            "w" to rendered.bitmap.width, "h" to rendered.bitmap.height, min = io.github.karlagathon.signumpdf.diagnostics.Diag2.Level.ADVANCED)
        // beta.26 Settings → Scanner → Picture quality: smaller file / standard (as before) / best for printing
        Triple(rendered.bitmap, rendered.binary, when (io.github.karlagathon.signumpdf.data.Prefs.scanQuality) { 0 -> 0.82f; 2 -> 0.99f; else -> 0.96f })
    }
}

/** page layout of the scanned PDF, as last chosen (1.2.4) */
internal fun scanLayout(): PdfTools.PageLayout = PdfTools.PageLayout(
    runCatching { PdfTools.Paper.valueOf(io.github.karlagathon.signumpdf.data.Prefs.scanPaper) }.getOrDefault(PdfTools.Paper.FIT),
    runCatching { PdfTools.Orientation.valueOf(io.github.karlagathon.signumpdf.data.Prefs.scanOrientation) }.getOrDefault(PdfTools.Orientation.AUTO),
    io.github.karlagathon.signumpdf.data.Prefs.scanMargin.coerceIn(0f, 72f),
    runCatching { PdfTools.RealSize.valueOf(io.github.karlagathon.signumpdf.data.Prefs.scanRealSize) }.getOrDefault(PdfTools.RealSize.FIT),
)

/** e.g. "Format: A4 · Automatic" – tap opens the page layout dialog */
@Composable
private fun ScanLayoutChip(enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalSignum.current
    val l = scanLayout()
    val paper = when (l.paper) {
        PdfTools.Paper.FIT -> stringResource(R.string.scan_fmt_auto)
        PdfTools.Paper.LETTER -> stringResource(R.string.scan_paper_letter)
        PdfTools.Paper.LEGAL -> stringResource(R.string.scan_paper_legal)
        PdfTools.Paper.ID_CARD -> stringResource(R.string.scan_kind_card)
        PdfTools.Paper.PASSPORT -> stringResource(R.string.scan_kind_passport)
        else -> l.paper.name
    }
    val orient = stringResource(when (l.orientation) {
        PdfTools.Orientation.AUTO -> R.string.scan_orient_auto
        PdfTools.Orientation.PORTRAIT -> R.string.scan_orient_portrait
        PdfTools.Orientation.LANDSCAPE -> R.string.scan_orient_landscape
    })
    val real = if (l.realSize == PdfTools.RealSize.FIT) "" else " · 1:1"
    // beta.12 (owner: "moraju modernije"): a small pill instead of a full-width gold box
    Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).background(colors.surface)
        .border(1.dp, colors.cardOutline, androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp).testTag("scan_layout_chip"),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Description, null, tint = colors.accent)
        val summary = if (l.orientation == PdfTools.Orientation.AUTO) "$paper$real" else "$paper · $orient$real"
        Text(stringResource(R.string.scan_layout_chip, summary), color = colors.text, fontSize = 13.sp,
            modifier = Modifier.weight(1f, fill = false).padding(start = 8.dp), maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Text(stringResource(R.string.scan_layout_change), color = colors.accent)
    }
}

/** 1.2.7: one format choice — icon, name and a short explanation; the selected one carries a check */
@Composable
private fun FormatRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(12.dp)
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(shape)
        .background(if (selected) c.selectedFill else c.surface)
        .border(if (selected) 1.5.dp else 1.dp, if (selected) c.accent else c.separator, shape)
        .clickable(role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
        .semantics { this.selected = selected }
        .padding(horizontal = 12.dp, vertical = 10.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, color = c.text, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(sub, color = c.text2, fontSize = 13.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        if (selected) Icon(Icons.Outlined.Check, null, tint = c.accent, modifier = Modifier.padding(start = 8.dp).size(22.dp))
    }
}

@Composable
private fun IdSizeDialog(page: ScanPage, close: () -> Unit, apply: (Int) -> Unit) {
    var choice by rememberSaveable(page.cardScale) { mutableIntStateOf(page.cardScale) }
    var preview by remember(page) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(page, choice) {
        preview = withContext(Dispatchers.Default) {
            try { renderScanPage(page.copy(cardScale = choice), 360)?.bitmap }
            catch (_: Exception) { null } catch (_: OutOfMemoryError) { null }
        }
    }
    val numbers = java.text.NumberFormat.getNumberInstance()
    val percentages = java.text.NumberFormat.getPercentInstance()
    SignumDialog(stringResource(R.string.scan_layout_title), close, stringResource(R.string.apply), { apply(choice) }) {
        preview?.let { Image(it.asImageBitmap(), stringResource(R.string.scan_id_a4),
            Modifier.fillMaxWidth().height(132.dp), contentScale = ContentScale.Fit) }
        for (percent in IdCardLayout.scales) {
            FormatRow(Icons.Outlined.Badge, percentages.format(percent / 100.0),
                "${numbers.format(IdCardLayout.cardWidth(percent))} × ${numbers.format(IdCardLayout.cardHeight(percent))} mm",
                percent == choice, "scan_id_scale_$percent") { choice = percent }
        }
        Hint(stringResource(R.string.scan_id_print_size))
    }
}

@Composable
private fun ScanLayoutDialog(close: () -> Unit) {
    val colors = LocalSignum.current
    val now = scanLayout()
    var paper by remember { mutableStateOf(now.paper) }
    var orientation by remember { mutableStateOf(now.orientation) }
    var margin by remember { mutableStateOf(now.marginPt) }
    var real by remember { mutableStateOf(now.realSize) }
    val rare = listOf(PdfTools.Paper.A3, PdfTools.Paper.A5, PdfTools.Paper.LETTER, PdfTools.Paper.LEGAL)
    var more by remember { mutableStateOf(now.paper in rare) }
    SignumDialog(stringResource(R.string.scan_layout_title), close, stringResource(R.string.apply), {
        io.github.karlagathon.signumpdf.data.Prefs.putScanLayout(paper.name, orientation.name, margin, real.name); close()
    }) {
        // 1.2.7: Automatic first, then the everyday choices; rare paper sizes behind "More sizes"
        fun page(p: PdfTools.Paper) { paper = p; real = PdfTools.RealSize.FIT }
        FormatRow(Icons.Outlined.AutoAwesome, stringResource(R.string.scan_fmt_auto), stringResource(R.string.scan_fmt_auto_sub),
            paper == PdfTools.Paper.FIT, "scan_paper_FIT") { page(PdfTools.Paper.FIT) }
        FormatRow(Icons.Outlined.Description, "A4", stringResource(R.string.scan_fmt_a4_sub), paper == PdfTools.Paper.A4, "scan_paper_A4") { page(PdfTools.Paper.A4) }
        FormatRow(Icons.Outlined.Badge, stringResource(R.string.scan_kind_card), stringResource(R.string.scan_fmt_id_sub), paper == PdfTools.Paper.ID_CARD, "scan_paper_ID_CARD") {
            paper = PdfTools.Paper.ID_CARD; real = PdfTools.RealSize.ID_CARD; orientation = PdfTools.Orientation.AUTO
        }
        FormatRow(Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.scan_kind_passport), stringResource(R.string.scan_fmt_passport_sub), paper == PdfTools.Paper.PASSPORT, "scan_paper_PASSPORT") {
            paper = PdfTools.Paper.PASSPORT; real = PdfTools.RealSize.PASSPORT; orientation = PdfTools.Orientation.AUTO
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { more = !more }.padding(vertical = 8.dp, horizontal = 4.dp).testTag("scan_paper_more"),
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.scan_fmt_more), color = colors.accent, modifier = Modifier.weight(1f))
            Icon(if (more) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = colors.accent)
        }
        if (more) listOf(PdfTools.Paper.A3 to ("A3" to R.string.scan_fmt_a3_sub), PdfTools.Paper.A5 to ("A5" to R.string.scan_fmt_a5_sub),
            PdfTools.Paper.LETTER to (stringResource(R.string.scan_paper_letter) to R.string.scan_fmt_letter_sub),
            PdfTools.Paper.LEGAL to (stringResource(R.string.scan_paper_legal) to R.string.scan_fmt_legal_sub)).forEach { (p, t) ->
            FormatRow(Icons.Outlined.Description, t.first, stringResource(t.second), paper == p, "scan_paper_${p.name}") { page(p) }
        }
        if (paper == PdfTools.Paper.ID_CARD || paper == PdfTools.Paper.PASSPORT)
            io.github.karlagathon.signumpdf.ui.components.Hint(stringResource(R.string.scan_real_size_hint))
        if (paper != PdfTools.Paper.FIT && paper != PdfTools.Paper.ID_CARD && paper != PdfTools.Paper.PASSPORT) {
            Text(stringResource(R.string.scan_layout_orientation), color = colors.text2, modifier = Modifier.padding(top = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                listOf(PdfTools.Orientation.AUTO to R.string.scan_orient_auto, PdfTools.Orientation.PORTRAIT to R.string.scan_orient_portrait,
                    PdfTools.Orientation.LANDSCAPE to R.string.scan_orient_landscape).forEach { (o, l) ->
                    io.github.karlagathon.signumpdf.ui.components.SButton(stringResource(l), { orientation = o }, Modifier.weight(1f).testTag("scan_orient_${o.name}"), selected = orientation == o)
                }
            }
        }
        Text(stringResource(R.string.scan_layout_margin), color = colors.text2, modifier = Modifier.padding(top = 6.dp))
        listOf(0f to R.string.scan_margin_none, 12f to R.string.scan_margin_small, 24f to R.string.scan_margin_normal, 48f to R.string.scan_margin_large).chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                row.forEach { (m, l) ->
                    io.github.karlagathon.signumpdf.ui.components.SButton(stringResource(l), { margin = m }, Modifier.weight(1f).testTag("scan_margin_${m.toInt()}"), selected = margin == m)
                }
            }
        }
        io.github.karlagathon.signumpdf.ui.components.Hint(stringResource(R.string.scan_layout_hint))
    }
}

internal val scanFilterLabels = mapOf(
    ScanFilter.AUTO to R.string.scan_filter_auto,
    ScanFilter.DOCUMENT_CLEAN to R.string.scan_filter_document,
    ScanFilter.DOCUMENT_BW to R.string.scan_filter_bw,
    ScanFilter.DOCUMENT_BW_EXPLICIT to R.string.scan_filter_bw,
    ScanFilter.ORIGINAL to R.string.scan_filter_original,
    ScanFilter.GRAY to R.string.scan_filter_gray,
    ScanFilter.SCAN to R.string.f_enhanced_colour,
    ScanFilter.DOCUMENT_COLOR to R.string.scan_filter_colour,
    ScanFilter.SHADOW_FREE to R.string.scan_look_shadow_free,
    ScanFilter.HIGH_CONTRAST to R.string.scan_look_high_contrast,
    ScanFilter.RECEIPT to R.string.scan_look_receipt,
    ScanFilter.INK to R.string.scan_look_ink,
    ScanFilter.WHITEBOARD to R.string.scan_look_whiteboard,
    ScanFilter.PHOTO to R.string.scan_look_photo,
    ScanFilter.SMART_BW to R.string.p145_smart_bw,
)


/** beta.12: the thumbnail shows the finished page (crop + filter), not the raw photo */
@Composable
private fun pageThumb(page: ScanPage, side: Int = 200): Bitmap? {
    var image by remember(page, side) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(page, side) { image = withContext(Dispatchers.IO) { runCatching { renderScanPage(page, side)?.bitmap }.getOrNull() } }
    return image
}

@Composable
private fun originalPreview(file: File, maxSide: Int): Bitmap? {
    var image by remember(file, maxSide) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(file, maxSide) {
        image = withContext(Dispatchers.IO) { PdfTools.loadBitmapOriented(file.path, maxSide) }
    }
    return image
}

@Composable
private fun ZoomImage(b: Bitmap, key: Any, onHold: ((Boolean) -> Unit)? = null, onTap: () -> Unit) {
    var scale by remember(key) { mutableFloatStateOf(1f) }
    var offset by remember(key) { mutableStateOf(Offset.Zero) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    Image(
        b.asImageBitmap(), null,
        Modifier.fillMaxSize().padding(8.dp).onSizeChanged { area = it }
            .pointerInput(key) {
                // zoom stays anchored between the fingers (1.2.2): the point under the midpoint does not drift
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val s1 = (scale * zoom).coerceIn(1f, 6f)
                    offset = if (s1 <= 1f) Offset.Zero else Offset(
                        io.github.karlagathon.signumpdf.ui.workspace.ZoomAnchor.clampCentered(
                            io.github.karlagathon.signumpdf.ui.workspace.ZoomAnchor.centeredTranslation(offset.x, scale, s1, centroid.x, pan.x, area.width / 2f),
                            s1, area.width.toFloat()),
                        io.github.karlagathon.signumpdf.ui.workspace.ZoomAnchor.clampCentered(
                            io.github.karlagathon.signumpdf.ui.workspace.ZoomAnchor.centeredTranslation(offset.y, scale, s1, centroid.y, pan.y, area.height / 2f),
                            s1, area.height.toFloat()),
                    )
                    scale = s1
                }
            }
            .pointerInput(key) {
                detectTapGestures(onTap = { onTap() },
                    // 1.4.9 idea 3: hold a finger on the page = the original photo, let go = the filter again
                    onPress = { if (onHold != null) { tryAwaitRelease(); onHold(false) } },
                    onLongPress = { onHold?.invoke(true) }, onDoubleTap = {
                    if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f
                })
            }
            .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
        contentScale = ContentScale.Fit,
    )
}

/** Signed adjustment slider (-100..100, 0 = neutral) with its value. */
@Composable
private fun AdjustSlider(label: String, value: Int, tag: String, onChange: (Int) -> Unit) {
    val colors = LocalSignum.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = colors.text, modifier = Modifier.weight(0.34f))
        androidx.compose.material3.Slider(value.toFloat(), { onChange(kotlin.math.round(it / 5f).toInt() * 5) },
            Modifier.weight(0.5f).testTag(tag), valueRange = -100f..100f,
            colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = MatteGold, activeTrackColor = MatteGold))
        Text(if (value > 0) "+$value" else value.toString(), color = colors.text, textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.weight(0.16f))
    }
}

@Composable
private fun Bigicon(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = if (enabled) Color.White else Color.Gray)
    }
}

/** Full-screen corner adjustment with a magnifier under the finger. */
@Composable
internal fun CropScreen(p: ScanPage, onDone: (FloatArray) -> Unit, onCancel: () -> Unit) {
    val c = LocalSignum.current
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    val edgeScope = rememberCoroutineScope()
    var detectingEdges by remember { mutableStateOf(false) }
    LaunchedEffect(p.file) { bmp = withContext(Dispatchers.IO) { PdfTools.loadBitmapOriented(p.file.absolutePath, 1600) } }
    val q = remember(p.file) { mutableStateListOf(*p.crop.toTypedArray()) }
    val undo = remember(p.file) { mutableStateListOf<FloatArray>() }
    val redo = remember(p.file) { mutableStateListOf<FloatArray>() }
    var dragStart by remember(p.file) { mutableStateOf<FloatArray?>(null) }
    fun displayCrop(next: FloatArray) = next.forEachIndexed { i, value -> q[i] = value }
    fun recordCrop(previous: FloatArray) {
        if (previous.contentEquals(q.toFloatArray())) return
        if (undo.size == 32) undo.removeAt(0)
        undo.add(previous)
        redo.clear()
    }
    fun applyCrop(next: FloatArray) {
        val previous = q.toFloatArray()
        displayCrop(next)
        recordCrop(previous)
    }
    var zoomTool by remember { mutableStateOf(false) }
    var formats by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var proportional by remember { mutableStateOf(CropGeometry.rectangular(p.crop)) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    var loupe by remember { mutableStateOf(Offset.Unspecified) }
    // 1.3.7 beta.26: locked page shapes and straightening of a tilted page
    var straighten by remember(p.file) { mutableStateOf(false) }
    var tilt by remember(p.file) { mutableFloatStateOf(0f) }
    var tiltBase by remember(p.file) { mutableStateOf<FloatArray?>(null) }
    val density = LocalDensity.current
    BackHandler { onCancel() }
    Column(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing).testTag("scan_crop")) {
        // 1.3.7 beta.3 (redesign): no Signum / PREMIUM header inside the scanner, only the crop bar
        SignumTopBar(stringResource(R.string.crop), onBack = onCancel) {
            // 1.5.3: one step back / forward beside the title
            Bigicon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), !detectingEdges && undo.isNotEmpty()) {
                redo.add(q.toFloatArray())
                displayCrop(undo.removeAt(undo.lastIndex))
                proportional = CropGeometry.rectangular(q.toFloatArray())
            }
            Bigicon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo), !detectingEdges && redo.isNotEmpty()) {
                undo.add(q.toFloatArray())
                displayCrop(redo.removeAt(redo.lastIndex))
                proportional = CropGeometry.rectangular(q.toFloatArray())
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().padding(20.dp)
            .pointerInput(zoomTool) {
                if (zoomTool) detectTransformGestures { _, delta, scale, _ ->
                    zoom = (zoom * scale).coerceIn(1f, 5f)
                    val x = box.width * (zoom - 1f) / 2f
                    val y = box.height * (zoom - 1f) / 2f
                    pan = Offset((pan.x + delta.x).coerceIn(-x, x), (pan.y + delta.y).coerceIn(-y, y))
                }
            }, contentAlignment = Alignment.Center) {
            val b = bmp
            if (b == null) Text(stringResource(R.string.loading), color = Color.White) else
                Box(Modifier.aspectRatio(b.width.toFloat() / b.height).onSizeChanged { box = it }
                    .graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }
                    .then(if (android.os.Build.VERSION.SDK_INT >= 28) Modifier.magnifierCompat(loupe) else Modifier)) {
                    Image(b.asImageBitmap(), null, Modifier.fillMaxSize().pointerInput(proportional, box, zoomTool) {
                        if (zoomTool || !proportional || box.width == 0) return@pointerInput
                        var inside = false
                        detectDragGestures(onDragStart = { point ->
                            inside = CropGeometry.rectangular(q.toFloatArray()) && point.x / box.width in q[0]..q[4] && point.y / box.height in q[1]..q[5]
                        }) { change, delta ->
                            if (inside) {
                                change.consume()
                                CropGeometry.translate(q.toFloatArray(), delta.x / box.width, delta.y / box.height)
                                    .forEachIndexed { i, value -> q[i] = value }
                            }
                        }
                    }, contentScale = ContentScale.FillBounds)
                    if (box.width > 0) {
                        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                            val pts = (0 until 4).map { Offset(q[it * 2] * size.width, q[it * 2 + 1] * size.height) }
                            for (i in 0 until 4) drawLine(Gold149, pts[i], pts[(i + 1) % 4], 2.dp.toPx())
                            // 1.5.3: big corners, easy to see and to catch
                            pts.forEach { drawCircle(Color(0xFF111111), 11.dp.toPx(), it)
                                drawCircle(Gold149, 11.dp.toPx(), it, style = androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx())) }
                        }
                        for (k in 0 until 4) {
                            val x = q[k * 2] * box.width; val y = q[k * 2 + 1] * box.height
                            val r = with(density) { 24.dp.toPx() }
                            Box(
                                Modifier.offset { IntOffset((x - r).roundToInt(), (y - r).roundToInt()) }.size(48.dp)
                                    .testTag("corner_$k")
                                    .pointerInput(k, proportional, box, zoomTool) {
                                        if (zoomTool) return@pointerInput
                                        detectDragGestures(
                                            onDragStart = {
                                                dragStart = q.toFloatArray()
                                                loupe = Offset(q[k * 2] * box.width, q[k * 2 + 1] * box.height)
                                            },
                                            onDragEnd = {
                                                dragStart?.let(::recordCrop)
                                                dragStart = null
                                                loupe = Offset.Unspecified
                                            },
                                            onDragCancel = {
                                                dragStart?.let(::displayCrop)
                                                dragStart = null
                                                loupe = Offset.Unspecified
                                            },
                                        ) { ch, d ->
                                            ch.consume()
                                            val dx = d.x / box.width
                                            val dy = d.y / box.height
                                            val previous = q.toFloatArray()
                                            val next = if (proportional) {
                                                CropGeometry.resize(previous, k, dx, dy, b.width, b.height)
                                            } else previous.apply {
                                                this[k*2] = (this[k*2]+dx).coerceIn(0f,1f)
                                                this[k*2+1] = (this[k*2+1]+dy).coerceIn(0f,1f)
                                            }
                                            if (CropGeometry.valid(next)) next.forEachIndexed { i, value -> q[i] = value }
                                            loupe = Offset(q[k * 2] * box.width, q[k * 2 + 1] * box.height)
                                        }
                                    }
                            )
                        }
                    }
                }
        }
        Text(stringResource(if (zoomTool) R.string.d153_crop_zoom_hint else R.string.d153_crop_hint), color = Color.White, fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
        val shapeBmp = bmp
        fun shape(r: Float) {
            val b = shapeBmp ?: return
            straighten = false
            applyCrop(CropGeometry.withRatio(q.toFloatArray(), r, b.width, b.height))
            proportional = true
        }
        fun findEdges() {
        val b = bmp ?: return
        if (p.recipe != 1) {
            val d = Perspective.detect(b)
            if (d == null) App.toast(App.str(R.string.scan_no_edges)) else {
                proportional = CropGeometry.rectangular(d); applyCrop(d)
            }
        } else {
            detectingEdges = true
            edgeScope.launch {
                try {
                    val d = withContext(Dispatchers.IO) {
                        io.github.karlagathon.signumpdf.scan.FairScanModel(App.appCtx).use { model ->
                            detectCapturedPage(p.file, p.kind, model).corners
                        }?.let {
                            val edges = io.github.karlagathon.signumpdf.scan.CaptureEdges.refine(p.file, it)
                            if (p.kind.idDocument || p.kind == ScanKind.BUSINESS) CropGeometry.expand(edges, 1.04f) else edges
                        }
                    }
                    if (d == null) App.toast(App.str(R.string.scan_no_edges)) else {
                        proportional = CropGeometry.rectangular(d); applyCrop(d)
                    }
                } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                catch (failure: Exception) { App.fail(failure) }
                finally { detectingEdges = false }
            }
        }
        }
        // 1.5.3 (mockup "Stil kamere", 3): one row of tools; Format and Straighten open their own line above it
        if (formats) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CropChip(stringResource(R.string.crop_free), !proportional, "crop_free") { proportional = false }
            CropChip(stringResource(R.string.crop_ratio), proportional, "crop_ratio") { proportional = true }
            CropChip("A4", false, "crop_a4") { shape(1.4142f) }
            CropChip(stringResource(R.string.crop_card), false, "crop_card") { shape(85.6f / 53.98f) }
            CropChip("Letter", false, "crop_letter") { shape(11f / 8.5f) }
            CropChip("1:1", false, "crop_square") { shape(1f) }
        }
        if (straighten && shapeBmp != null) Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("%+.1f°".format(java.util.Locale.ROOT, tilt), color = Color.White, fontSize = 15.sp, modifier = Modifier.width(64.dp))
            androidx.compose.material3.Slider(value = tilt, valueRange = -15f..15f,
                onValueChange = { v ->
                    tilt = v
                    tiltBase?.let { displayCrop(CropGeometry.rotate(it, v, shapeBmp.width, shapeBmp.height)) }
                },
                onValueChangeFinished = { tiltBase?.let(::recordCrop) },
                colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Gold149, activeTrackColor = Gold149),
                modifier = Modifier.weight(1f).testTag("crop_tilt"))
        }
        ScanOptionRow149(listOf(
            ScanTool149("crop_whole", Icons.Outlined.Fullscreen, stringResource(R.string.scan_whole_photo), !detectingEdges) {
                straighten = false; applyCrop(Perspective.FULL) },
            ScanTool149("crop_format", Icons.Outlined.AspectRatio, stringResource(R.string.d149_tool_format), shapeBmp != null, active = formats) {
                formats = !formats; straighten = false; zoomTool = false },
            ScanTool149("crop_straighten", Icons.AutoMirrored.Outlined.RotateRight, stringResource(R.string.d153_straighten), shapeBmp != null, active = straighten) {
                straighten = !straighten; formats = false; zoomTool = false; tilt = 0f; tiltBase = q.toFloatArray() },
            ScanTool149("crop_zoom", Icons.Outlined.ZoomIn, stringResource(R.string.d153_zoom_in), shapeBmp != null, active = zoomTool) {
                zoomTool = !zoomTool; formats = false; straighten = false },
        ), visible = 4)
        io.github.karlagathon.signumpdf.ui.components.CameraRow153(
            io.github.karlagathon.signumpdf.ui.components.Round153(Icons.Outlined.Close, stringResource(R.string.cancel), "crop_cancel") { onCancel() },
            io.github.karlagathon.signumpdf.ui.components.Round153(Icons.Outlined.Check, stringResource(R.string.done), "crop_apply", !detectingEdges) { onDone(q.toFloatArray()) },
            io.github.karlagathon.signumpdf.ui.components.Round153(androidx.compose.material.icons.Icons.Outlined.AutoFixHigh, stringResource(R.string.d153_find_edges), "crop_find", !detectingEdges && shapeBmp != null) { findEdges() })
    }
}

@Composable
private fun CropChip(label: String, active: Boolean, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(Modifier.heightIn(min = 44.dp).clip(shape)
        .background(if (active) io.github.karlagathon.signumpdf.ui.theme.Champagne.Chosen else io.github.karlagathon.signumpdf.ui.theme.Champagne.Card)
        .border(1.dp, if (active) Gold149 else io.github.karlagathon.signumpdf.ui.theme.Champagne.Edge, shape)
        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
        .semantics { selected = active }.testTag(tag).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center) {
        Text(label, color = if (active) Gold149 else Color.White, fontSize = 15.sp, maxLines = 1)
    }
}

private fun Modifier.magnifierCompat(at: Offset): Modifier = this.magnifier(
    sourceCenter = { at }, magnifierCenter = { if (at.isSpecifiedCompat()) at - Offset(0f, 220f) else Offset.Unspecified },
    zoom = 2.2f, size = androidx.compose.ui.unit.DpSize(120.dp, 120.dp), cornerRadius = 60.dp,
)
private fun Offset.isSpecifiedCompat() = this != Offset.Unspecified && !x.isNaN()


@Composable
private fun DualScannerCard(icon: Int, title: String, description: String, tag: String, badge: String? = null, onClick: () -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().border(1.dp, c.accent.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
        .clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).testTag(tag).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Image(androidx.compose.ui.res.painterResource(icon), null, Modifier.size(56.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = c.text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            if (badge != null) Text(badge, color = c.accent, fontSize = 13.sp)
            Text(description, color = c.text2, fontSize = 14.sp)
        }
        Text("›", color = c.accent, fontSize = 28.sp)
    }
}


/**
 * 1.4.9: the scanned PDF gets an invisible, searchable text layer (the visible pages are not changed). Only when the
 * user switched on "Text (OCR)" in the scan tools. A page where nothing is recognised simply stays as it is.
 */
internal suspend fun ocrScanPdf149(pdf: File, password: String?) {
    val lines = mutableMapOf<Int, List<io.github.karlagathon.signumpdf.pdf.OcrLine>>()
    val fd = android.os.ParcelFileDescriptor.open(pdf, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
    val renderer = runCatching { android.graphics.pdf.PdfRenderer(fd) }.getOrElse { fd.close(); return }
    try {
        for (i in 0 until renderer.pageCount) {
            renderer.openPage(i).use { p ->
                val k = 2200f / maxOf(p.width, p.height).coerceAtLeast(1)
                val bmp = Bitmap.createBitmap((p.width * k).roundToInt().coerceAtLeast(1), (p.height * k).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                bmp.eraseColor(android.graphics.Color.WHITE)
                p.render(bmp, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                val res = runCatching { io.github.karlagathon.signumpdf.ocr.OcrEngine.recognize(bmp, 1f / k) }.getOrNull()
                bmp.recycle()
                res?.let { r -> r.words.ifEmpty { r.lines }.takeIf { it.isNotEmpty() }?.let { lines[i] = it } }
            }
        }
    } finally { renderer.close() }
    if (lines.isEmpty()) return
    val out = File(pdf.parentFile, pdf.name + ".ocr")
    try {
        io.github.karlagathon.signumpdf.pdf.PdfTools.addOcrLayer(pdf, out, lines, password)
        if (out.length() > 0) out.copyTo(pdf, overwrite = true)
    } finally { out.delete() }
}

/** a document in SIGNUM's own folder can be written as well, although no other app says so */
private fun own159(u: android.net.Uri) = u.scheme == "file" && u.path?.let { File(it).canWrite() } == true

/** 1.5.9: the page number printed at the top or the bottom of a scanned paper; null = none, or not certain */
private suspend fun number159(page: ScanPage): io.github.karlagathon.signumpdf.scan.PageGap159.No? {
    val b = renderScanPage(page, 1700)?.bitmap ?: return null
    try {
        val h = b.height; val lines = io.github.karlagathon.signumpdf.ocr.OcrEngine.recognize(b, 1f).lines
        return io.github.karlagathon.signumpdf.scan.PageGap159.read(lines.filter { val y = (it.box.top + it.box.bottom) / 2; y < h * .14f || y > h * .84f }.map { it.text })
    } finally { b.recycle() }
}
