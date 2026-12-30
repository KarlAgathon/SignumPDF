package io.github.karlagathon.signumpdf.ui.scan

import io.github.karlagathon.signumpdf.scan.ScanSideEdits
import io.github.karlagathon.signumpdf.scan.IdCardLayout
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.selected
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ExpandLess
import io.github.karlagathon.signumpdf.io.writeDurably
import io.github.karlagathon.signumpdf.diagnostics.Diagnostics
import io.github.karlagathon.signumpdf.scan.CropGeometry
import io.github.karlagathon.signumpdf.scan.Fit183
import io.github.karlagathon.signumpdf.scan.Look183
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
import kotlinx.coroutines.asCoroutineDispatcher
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.systemGestureExclusion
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
import kotlinx.coroutines.flow.first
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

/**
 * 1.7.6 test (owner 26.12.2026): the outline lost a printed foot of a cover. For paper documents that start with
 * Whiteboard, Signum D or Signum D2 the decided outline is looked at once more (Stripe176); it only ever grows.
 */
private fun wholeStripe176(file: File, crop: FloatArray, kind: ScanKind, filter: ScanFilter): FloatArray = runCatching {
    if (kind != ScanKind.DOCUMENT || (filter != ScanFilter.WHITEBOARD && !filter.paperOnly) ||
        crop.contentEquals(Perspective.FULL)) return crop
    val small = PdfTools.loadBitmapOriented(file.path, 1024) ?: return crop
    try {
        val px = IntArray(small.width * small.height).also { small.getPixels(it, 0, small.width, 0, 0, small.width, small.height) }
        val wider = io.github.karlagathon.signumpdf.scan.Stripe176.extend(px, small.width, small.height, crop)
        val shift = io.github.karlagathon.signumpdf.scan.CropDecision.cornerShift(crop, wider)
        if (shift < 0.004f || !CropGeometry.valid(wider)) crop else { Diagnostics.mark("STRIPE_ADDED_" + (shift * 100).toInt() + "PCT"); wider }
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

/** 1.6.3: the crop is turned to the printed lines when they are slanted (a corner turned over, a sheet below): only when it is really better, see [TextLevel163] */
internal fun levelText163(file: File, crop: FloatArray): FloatArray = runCatching {
    if (crop.contentEquals(Perspective.FULL)) return crop
    val t = io.github.karlagathon.signumpdf.scan.TextLevel163
    val small = PdfTools.loadBitmapOriented(file.path, 1800) ?: return crop
    try {
        fun page(q: FloatArray): Triple<IntArray, Int, Int> {
            val flat = Perspective.warp(small, q); val h = (flat.height * 900f / flat.width).roundToInt().coerceIn(200, 2400); val even = Bitmap.createScaledBitmap(flat, 900, h, true)
            try { return Triple(IntArray(900 * h).also { even.getPixels(it, 0, 900, 0, 0, 900, h) }, 900, h) } finally { if (even !== flat && even !== small) even.recycle(); if (flat !== small) flat.recycle() }
        }
        val (px, w, h) = page(crop); val ink = t.ink(px, w, h); val before = t.level(ink, w, h) ?: return crop
        val next = t.crop(crop, before, w, h, small.width, small.height)?.takeIf { CropGeometry.valid(it) } ?: return crop
        val (px2, w2, h2) = page(next); val ink2 = t.ink(px2, w2, h2)
        // the page keeps its size apart from the turn, so the letters can be compared by their number of dots
        val same = ink2.sumOf { it.toInt() }.toFloat() * h / h2
        if (t.better(before, t.level(ink2, w2, h2), ink.sumOf { it.toInt() }, same.toInt())) { Diagnostics.mark("CROP_LEVELLED"); next } else { Diagnostics.mark("CROP_LEVEL_NOT_BETTER"); crop }
    } finally { small.recycle() }
}.getOrDefault(crop)

/** 1.7.8 (owner's letter on a white table, 26.12.2026): one corner lay on the corner of the table; see FourthCorner178. Paper only, and only when the outline cannot be a sheet */
private fun mendCorner178(file: File, crop: FloatArray): FloatArray = runCatching {
    if (crop.contentEquals(Perspective.FULL)) return crop
    val small = PdfTools.loadBitmapOriented(file.path, 1200) ?: return crop
    try {
        val w = small.width; val h = small.height; val f = io.github.karlagathon.signumpdf.scan.FourthCorner178
        if (!f.odd(crop, w.toFloat() / h)) return crop
        val px = IntArray(w * h).also { small.getPixels(it, 0, w, 0, 0, w, h) }
        for (i in px.indices) { val c = px[i]; px[i] = ((c shr 16 and 255) * 77 + (c shr 8 and 255) * 150 + (c and 255) * 29) shr 8 }
        val next = f.mend(px, w, h, crop)?.takeIf { CropGeometry.valid(it) }
        Diagnostics.mark(if (next != null) "CROP_FOURTH_CORNER_MENDED" else "CROP_ODD_SHAPE_KEPT")
        next ?: crop
    } finally { small.recycle() }
}.getOrDefault(crop)

/**
 * A bank or health card scanned as a document keeps its natural look. 1.6.4 (owner's comparison 24.12.2026: one page of a letter stayed grey):
 * a page seen from the side is as slender as a card in the photo, so now the cut-out itself is measured, and what has lines of print
 * from top to bottom is paper.
 */
internal fun cardInDocument164(file: File, crop: FloatArray): Boolean = runCatching {
    if (crop.contentEquals(Perspective.FULL) || io.github.karlagathon.signumpdf.scan.CropDecision.area(crop) > .5f) return false
    val small = PdfTools.loadBitmapOriented(file.path, 1800) ?: return false
    try {
        val flat = Perspective.warp(small, crop)
        try {
            if (maxOf(flat.width, flat.height).toDouble() / minOf(flat.width, flat.height) !in 1.48..1.75) return false
            // 1.7.8 (owner's poster on a wall, 26.12.2026): seen from an angle a sheet is as slender as a card; its real proportions tell them apart (card 1.59, A4 1.41)
            io.github.karlagathon.signumpdf.scan.PageShape178.ratio(crop, small.width, small.height)?.let { r -> if (maxOf(r, 1 / r) !in 1.49..1.72) return false }
            val h = (flat.height * 900f / flat.width).roundToInt().coerceIn(200, 2400); val even = Bitmap.createScaledBitmap(flat, 900, h, true)
            val px = try { IntArray(900 * h).also { even.getPixels(it, 0, 900, 0, 0, 900, h) } } finally { if (even !== flat) even.recycle() }
            val t = io.github.karlagathon.signumpdf.scan.TextLevel163
            flat.width > flat.height || t.level(t.ink(px, 900, h), 900, h) == null
        } finally { if (flat !== small) flat.recycle() }
    } finally { small.recycle() }
}.getOrDefault(false)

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

/** a label or receipt ([LongPaper181]): the finders on the photo easily take the box it sticks on, so the outline that rested in the camera counts, moved to the edges of the photo */
private fun longPaper181(file: File, kind: ScanKind, live: FloatArray?): FloatArray? = runCatching {
    if (kind != ScanKind.DOCUMENT || live == null || !CropGeometry.valid(live)) return null
    val small = PdfTools.loadBitmapOriented(file.path, 320) ?: return null
    val w = small.width.toFloat(); val h = small.height.toFloat(); small.recycle()
    val l = io.github.karlagathon.signumpdf.scan.LongPaper181
    if (!l.long(l.ratio(live, w, h))) return null
    val fit = io.github.karlagathon.signumpdf.scan.CaptureEdges.fit(file, live)
    val good = fit.supportedSides >= 3 && CropGeometry.valid(fit.corners) && io.github.karlagathon.signumpdf.scan.CropDecision.cornerShift(fit.corners, live) < .05f
    Diagnostics.mark(if (good) "LONG_PAPER_KEPT" else "LONG_PAPER_LIVE_KEPT")
    withPaperMargin(file, if (good) fit.corners else live)
}.getOrNull()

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
    val long181 = longPaper181(source, kind, liveOk)
    val crop0 = (detected ?: guarded).let { if (kind == ScanKind.DOCUMENT) mendCorner178(source, it) else it }
    // 15.12.2026 (owner: "pomjeri par milimetara na svim uglovima, previše odsiječe"): a few millimetres of margin
    val crop = long181 ?: wholeStripe176(source, withPaperMargin(source, crop0).let { if (kind == ScanKind.DOCUMENT) levelText163(source, it) else it },
        kind, startFilter)
    val uncertain = long181 == null && detected == null && doubtful
    val bwStart = startFilter == ScanFilter.DOCUMENT_BW || startFilter == ScanFilter.DOCUMENT_BW_EXPLICIT ||
        startFilter == ScanFilter.DOCUMENT_CLEAN || startFilter == ScanFilter.BW
    val small = PdfTools.loadBitmapOriented(source.path, 640) ?: return Triple(crop, startFilter, uncertain)
    try {
        if (kind == ScanKind.DOCUMENT && cardInDocument164(source, crop)) return Triple(crop, ScanFilter.AUTO, uncertain)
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
    /** 1.7.4: the owner asked for this bent page to be laid flat */
    val flat: Boolean = false,
    /** 1.8.6 (owner 30.12.2026, "the user's crop is prime"): the edge was set by hand, nothing is cut or painted there afterwards */
    val own: Boolean = false,
    val backOwn: Boolean = false,
)

private fun ScanPage.toStore() = ScanSession.Page(file.absolutePath, rotation, crop, filter.name, back?.absolutePath, backCrop, kind.name, high, recipe,
    brightness = brightness, contrast = contrast, strength = strength, cardScale = cardScale, backEdits = backEdits, sign = sign, flat = flat, own = own, backOwn = backOwn)
private fun ScanSession.Page.toPage() = ScanPage(File(file), rotation, crop, ScanFilter.restore(filter),
    back?.let { File(it) }, backCrop, runCatching { ScanKind.valueOf(kind) }.getOrDefault(ScanKind.DOCUMENT), high, recipe = recipe,
    brightness = brightness, contrast = contrast, strength = strength, cardScale = cardScale, backEdits = backEdits, sign = sign, flat = flat, own = own, backOwn = backOwn)

private fun ScanPage.edits() = ScanSideEdits(rotation, filter.name, recipe, brightness, contrast, strength)

private fun ScanPage.withEdits(edits: ScanSideEdits) = copy(rotation = edits.rotation,
    filter = ScanFilter.restore(edits.filter), recipe = edits.recipe, brightness = edits.brightness,
    contrast = edits.contrast, strength = edits.strength)

internal fun ScanPage.cardSide(rear: Boolean): ScanPage =
    if (rear && back != null) copy(file = back, crop = backCrop, back = null, backEdits = null, own = backOwn, backOwn = false)
        .withEdits(backEdits ?: edits())
    else copy(back = null, backEdits = null, backOwn = false)

internal fun ScanPage.replaceCardSide(rear: Boolean, side: ScanPage): ScanPage =
    if (rear) copy(back = side.file, backCrop = side.crop, backEdits = side.edits(), backOwn = side.own)
    else side.copy(back = back, backCrop = backCrop, backEdits = backEdits ?: edits().takeIf { back != null },
        cardScale = cardScale, backOwn = backOwn)

private fun ScanPage.retakeCardSide(rear: Boolean, shot: ScanPage): ScanPage {
    val old = cardSide(rear).edits()
    val updated = if (rear && back == null) shot else shot.withEdits(old.copy(recipe = shot.recipe))
    return replaceCardSide(rear, updated)
}

/** [sheet]: a paper document gets its real proportions (1.7.8, PageShape178); cards, books and boards stay as they were */
private fun straight(f: File, crop: FloatArray, rotation: Int, maxSide: Int, internal: Boolean, sheet: Boolean): Bitmap? {
    val src = PdfTools.loadBitmapOriented(f.absolutePath, maxSide) ?: return null
    var bmp = if (internal) OpenCvScanner.rectify(src, crop, trueShape = sheet) else Perspective.warp(src, crop)
    if (bmp !== src) src.recycle()
    if (rotation != 0) {
        val upright = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }, true)
        if (upright !== bmp) bmp.recycle()
        bmp = upright
    }
    return bmp
}

/**
 * 1.7.4: the page laid flat, in the shape the four corners give it (so the paper keeps its proportions). null = it could
 * not be done; the page is then shown as it was, and the owner is told.
 */
private fun flattened(f: File, crop: FloatArray, rotation: Int, maxSide: Int, internal: Boolean, sheet: Boolean): Bitmap? = try {
    val shape = straight(f, crop, rotation, maxSide, internal, sheet)
    if (shape == null) null else {
        val w = shape.width; val h = shape.height; shape.recycle()
        fun around(side: Int): Bitmap {
            val whole = checkNotNull(PdfTools.loadBitmapOriented(f.absolutePath, side))
            val r = io.github.karlagathon.signumpdf.scan.Flatten174.frame(crop)
            val left = (r[0] * whole.width).toInt().coerceIn(0, whole.width - 2); val top = (r[1] * whole.height).toInt().coerceIn(0, whole.height - 2)
            val part = Bitmap.createBitmap(whole, left, top, ((r[2] * whole.width).roundToInt() - left).coerceIn(1, whole.width - left),
                ((r[3] * whole.height).roundToInt() - top).coerceIn(1, whole.height - top))
            if (part !== whole) whole.recycle()
            if (rotation == 0) return part
            val turned = Bitmap.createBitmap(part, 0, 0, part.width, part.height, android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }, true)
            if (turned !== part) part.recycle()
            return turned
        }
        val key = "${f.absolutePath}|${f.length()}|${f.lastModified()}|${crop.joinToString()}|$rotation"
        val net = io.github.karlagathon.signumpdf.scan.Flatten174.net(io.github.karlagathon.signumpdf.ui.App.appCtx, key) { around(1600) }
        val photo = around(maxSide)
        try { io.github.karlagathon.signumpdf.scan.Flatten174.apply(photo, net, w, h) } finally { photo.recycle() }
    }
} catch (failure: Throwable) {
    Diagnostics.mark("FLATTEN_FAILED_${failure.javaClass.simpleName}")
    android.os.Handler(android.os.Looper.getMainLooper()).post { App.toast(App.str(R.string.d174_flat_fail)) }
    null
}

/** longest side of the review image (1.3.7 beta.2) */
private const val PREVIEW_MAX = 4096

internal data class ScanRender(val bitmap: Bitmap, val fallback: Boolean, val binary: Boolean)

/** applies a 1.2.4 look to a rendered page (new bitmap; the input is recycled when it is not reused) */
private fun finishLook(b: Bitmap, filter: ScanFilter, whiteboardCurve: Boolean, sharpen: Boolean, original: Bitmap?): Bitmap {
    val w = b.width; val h = b.height
    val px = IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h) }
    // 1.7.4 (owner's samples 25.12.2026: thin letters of a form broke apart): the board look sees how much darker
    // every spot is than the paper round it
    if (filter == ScanFilter.WHITEBOARD && whiteboardCurve) io.github.karlagathon.signumpdf.scan.ScanLooks.whiteboard(px, darkerThanRound(px, w, h))
    else io.github.karlagathon.signumpdf.scan.ScanLooks.finish(px, filter, whiteboardCurve)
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

private fun darkerThanRound(px: IntArray, w: Int, h: Int): ByteArray {
    check(OpenCvScanner.initialize())
    val gray = ByteArray(w * h) { i -> val p = px[i]; (((p shr 16 and 255) * 77 + (p shr 8 and 255) * 150 + (p and 255) * 29) shr 8).toByte() }
    val source = org.opencv.core.Mat(h, w, org.opencv.core.CvType.CV_8UC1).also { it.put(0, 0, gray) }
    val reach = 2.0 * (minOf(w, h) / 250).coerceAtLeast(2) + 1
    val kernel = org.opencv.imgproc.Imgproc.getStructuringElement(org.opencv.imgproc.Imgproc.MORPH_RECT, org.opencv.core.Size(reach, reach))
    val dark = org.opencv.core.Mat()
    try {
        org.opencv.imgproc.Imgproc.morphologyEx(source, dark, org.opencv.imgproc.Imgproc.MORPH_BLACKHAT, kernel)
        return ByteArray(w * h).also { dark.get(0, 0, it) }
    } finally { source.release(); kernel.release(); dark.release() }
}

private object Early174 {
    val lane by lazy {
        java.util.concurrent.Executors.newSingleThreadExecutor { job ->
            Thread({ // 1.7.5: not the slow background class any more: the page on the screen may be waiting for what runs here
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT + 2); job.run() }, "signum-early")
        }.asCoroutineDispatcher()
    }
}

/** Filtered page plus the optional brightness / contrast adjustment (applied once, on the rendered copy). */
internal fun renderScanPage(page: ScanPage, maxSide: Int = Int.MAX_VALUE, composeCard: Boolean = true): ScanRender? {
    val began173 = android.os.SystemClock.elapsedRealtime()
    val r = renderScanPage0(page, maxSide, composeCard) ?: return null
    // 1.7.3: which look and how long, only for pictures that are kept (not for thumbnails)
    if (maxSide >= 2400) Diagnostics.mark("PAGE_${page.filter.name}_${android.os.SystemClock.elapsedRealtime() - began173}ms_${r.bitmap.width}x${r.bitmap.height}")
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
internal fun renderCardSide(side: ScanPage, maxSide: Int): ScanRender? {
    val result = renderScanPage(side, maxSide, composeCard = false) ?: return null
    val bitmap = result.bitmap
    val turned = if (side.rotation == 0 && bitmap.height > bitmap.width) {
        val rotated = try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height,
                android.graphics.Matrix().apply { postRotate(90f) }, true)
        } finally { bitmap.recycle() }
        result.copy(bitmap = rotated)
    } else result
    return result.copy(bitmap = finishCard(turned.bitmap, side.own), binary = turned.binary)
}

/** 1.8.6: what lies outside the paper is only cleaned where Signum found the edge itself */
private fun outside186(source: Bitmap, page: ScanPage, card: Boolean): Bitmap = if (page.own) source else OpenCvScanner.cleanExterior(source, card = card)

/**
 * beta.16 (owner test 14.12.2026, driving licence on a black laptop): a thin black strip stayed on one side of the
 * back, the back came out 3.5 % too wide (tilted shot) and the round card corners showed the black background.
 * Now every card side: (1) loses a dark outside strip, also with the Original look, (2) gets the real ID-1 shape
 * 85.6 x 54 mm when it is within 10 % of it, (3) has its round corners (r = 3.18 mm) made transparent.
 */
private fun finishCard(input: Bitmap, own: Boolean = false): Bitmap {
    var bmp = input
    if (!own) runCatching { OpenCvScanner.cleanExterior(bmp, card = true) }.getOrNull()?.let { if (it !== bmp) { bmp.recycle(); bmp = it } }
    // 1.5.7: a strip of the table around the card, whatever colours they have
    if (!own) runCatching {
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

private fun renderScanPageBase(page: ScanPage, maxSide: Int = Int.MAX_VALUE): ScanRender? =
    io.github.karlagathon.signumpdf.scan.Turn175.pages.take { renderScanPageBase0(page, maxSide) }

private fun renderScanPageBase0(page: ScanPage, maxSide: Int): ScanRender? {
    // Signum D never touches identity documents; switched off after a failure it gives way to the filter from before
    if (page.filter == ScanFilter.SIGNUM_D && (page.kind.idDocument || io.github.karlagathon.signumpdf.scan.SignumD.blocked))
        return renderScanPageBase(page.copy(filter = if (page.kind.idDocument) ScanFilter.AUTO else io.github.karlagathon.signumpdf.scan.SignumD.previous()), maxSide)
    if ((page.filter == ScanFilter.SIGNUM_D2 || page.filter == ScanFilter.SIGNUM_D3) && page.kind.idDocument) return renderScanPageBase(page.copy(filter = ScanFilter.AUTO), maxSide)
    fun filter(file: File, crop: FloatArray): ScanRender? {
        val internal = page.recipe == 1
        if (internal) check(OpenCvScanner.initialize())
        var source = (if (page.flat && !page.kind.idDocument) flattened(file, crop, page.rotation, maxSide, internal, page.kind == ScanKind.DOCUMENT) else null)
            ?: straight(file, crop, page.rotation, maxSide, internal, page.kind == ScanKind.DOCUMENT) ?: return null
        if (page.filter == ScanFilter.SIGNUM_D) {
            check(OpenCvScanner.initialize())
            if (!crop.contentEquals(Perspective.FULL)) {
                val trimmed = outside186(source, page, card = false)
                if (trimmed !== source) { source.recycle(); source = trimmed }
            }
            val cleaned = io.github.karlagathon.signumpdf.scan.SignumD.run(source, "${file.absolutePath}|${file.length()}|${file.lastModified()}|${crop.joinToString()}|${page.rotation}|${page.recipe}|${page.flat}${if (page.own) "|own" else ""}")
            source.recycle()
            return if (cleaned != null) ScanRender(cleaned, false, false)
                else renderScanPageBase(page.copy(filter = io.github.karlagathon.signumpdf.scan.SignumD.previous()), maxSide)
        }
        if (page.filter == ScanFilter.SIGNUM_D2 || page.filter == ScanFilter.SIGNUM_D3) {
            val began = android.os.SystemClock.elapsedRealtime()
            if (!crop.contentEquals(Perspective.FULL)) {
                check(OpenCvScanner.initialize())
                // a page in one strong colour has no paper colour to paint its rim with (owner's green card, 26.12.2026)
                val coloured = IntArray(source.width * source.height).let { source.getPixels(it, 0, source.width, 0, 0, source.width, source.height)
                    io.github.karlagathon.signumpdf.scan.SignumD2.colouredPage(it, source.width, source.height) }
                val trimmed = outside186(source, page, card = coloured)
                if (trimmed !== source) { source.recycle(); source = trimmed }
            }
            val w = source.width; val h = source.height
            val px = try { IntArray(w * h).also { source.getPixels(it, 0, w, 0, 0, w, h) } } finally { source.recycle() }
            // a page in one strong colour has no white paper: there SD3 is the same as SD2
            val more = page.filter == ScanFilter.SIGNUM_D3 && !io.github.karlagathon.signumpdf.scan.SignumD2.colouredPage(px, w, h)
            io.github.karlagathon.signumpdf.scan.SignumD2.clean(px, w, h)
            if (more) io.github.karlagathon.signumpdf.scan.SignumD3.clean(px, w, h)
            Diagnostics.mark((if (more) "SIGNUMD3_" else "SIGNUMD2_") + (android.os.SystemClock.elapsedRealtime() - began) + "ms")
            return ScanRender(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888), false, false)
        }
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
                    val cleaned = outside186(source, page, card = cardLook)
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
    var cardDone173 by remember { mutableStateOf<ScanPage?>(null) }
    var sample173 by remember { mutableStateOf<ScanPage?>(null) }
    val sampleScope173 = rememberCoroutineScope()
    sample173?.let { chosen ->
        androidx.compose.material3.AlertDialog(onDismissRequest = { sample173 = null }, modifier = Modifier.testTag("sample173"),
            title = { Text(stringResource(R.string.k173_sample_title)) }, text = { Text(stringResource(R.string.k173_sample_warn)) },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { sample173 = null }) { Text(stringResource(R.string.cancel)) } },
            confirmButton = { androidx.compose.material3.TextButton(onClick = {
                sample173 = null
                sampleScope173.launch {
                    runCatching { Sample173.share(ctx, withContext(Dispatchers.IO) { Sample173.write(ctx, chosen) }) }
                        .onFailure { App.toast(App.str(R.string.k173_sample_fail)) }
                }
            }, modifier = Modifier.testTag("sample173_go")) { Text(stringResource(R.string.k173_sample_send)) } })
    }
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
    LaunchedEffect(Unit) { if (pages.isEmpty()) io.github.karlagathon.signumpdf.data.Prefs.layoutToStart160() }
    // beta.26 (1.12): pages of a continuous scan are finished in the background, one after another
    val backgroundScope = rememberCoroutineScope()
    val backgroundLane = remember { Dispatchers.IO.limitedParallelism(1) }
    var backgroundBusy by remember { mutableIntStateOf(0) }
    // 1.7.4 (owner: "scanning is fast, the processing takes long"): Signum D pages are worked out while he goes on,
    // the newest first, on one quiet thread and only while the phone has memory to spare
    val early174 = remember { HashSet<String>() }
    LaunchedEffect(pages, backgroundBusy) {
        if (backgroundBusy > 0 || !io.github.karlagathon.signumpdf.scan.SignumD.early) return@LaunchedEffect
        val wanted = pages.filter { it.filter == ScanFilter.SIGNUM_D && !it.kind.idDocument }
            .map { it to "${it.file.absolutePath}|${it.crop.joinToString()}|${it.rotation}|${it.own}" }.filter { it.second !in early174 }
        if (wanted.isEmpty()) return@LaunchedEffect
        kotlinx.coroutines.delay(250)
        // 1.7.5: the page he stands on first, then the newest
        val shown = pages.getOrNull(index.coerceIn(0, (pages.size - 1).coerceAtLeast(0)))?.file
        for ((page, key) in wanted.asReversed().sortedByDescending { it.first.file == shown }) {
            val memory = android.app.ActivityManager.MemoryInfo().also {
                (ctx.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(it) }
            if (memory.lowMemory || memory.availMem < 1_500_000_000L) break
            withContext(Early174.lane) {
                io.github.karlagathon.signumpdf.scan.SignumD.ahead.set(true)
                try { runCatching { io.github.karlagathon.signumpdf.scan.Turn175.pages.at(io.github.karlagathon.signumpdf.scan.Turn175.AHEAD) { renderScanPage(page)?.bitmap?.recycle() } } } finally { io.github.karlagathon.signumpdf.scan.SignumD.ahead.set(false) }
            }
            early174.add(key)
        }
    }
    var doneDialog by remember { mutableStateOf(false) }
    // 1.4.5 items 01–06: the Pages screen (grid with ticks) and "save only the ticked pages"
    /** 1.5.3: the page that was just cut out cleanly ("Papir je izrezan", gone after a moment) */
    var cutNote153 by remember { mutableStateOf<String?>(null) }
    /** 1.5.9: what happens after scanning (page choice, missing page, where to save); on its own, this function is long enough */
    val f159 = rememberSaveable(saver = Flow159.Saver) { Flow159() }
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
    // Signum D switched itself off: its pages get the filter from before
    val signumDOff = io.github.karlagathon.signumpdf.scan.SignumD.notice
    LaunchedEffect(signumDOff) {
        if (!signumDOff) return@LaunchedEffect
        val back = io.github.karlagathon.signumpdf.scan.SignumD.previous()
        if (filterDraft == ScanFilter.SIGNUM_D) filterDraft = back
        val next = pages.map { if (it.filter == ScanFilter.SIGNUM_D) it.copy(filter = back) else it }
        if (next != pages) commit(next, selected)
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
                        else imported.single().copy(back = before[target].back, backCrop = before[target].backCrop, backOwn = before[target].backOwn)) }, target)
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
        Part160 {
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
    if (f159.qr) { io.github.karlagathon.signumpdf.ui.v159.QrScreen159 { f159.qr = false }; return }
    if (kinds158 != 0 && !internalCamera) {
        Kinds158(if (f159.qrLast) ScanKind.QR else scanKind, onOpen = { k -> if (k == ScanKind.QR) { f159.qr = true; f159.qrLast = true; return@Kinds158 }; f159.qrLast = false; Prefs.lastKind158 = k.name; kinds158 = 0; scanKind = k; continuous = true; capture(askMode = false) }, onClose = {
            val from = kinds158; kinds158 = 0
            if (from == 2) { continuous = true; capture(askMode = false) }
            else if (pages.isEmpty()) { ScanSession.clear(ctx); App.back() }
        })
        return
    }
    if (internalCamera) {
        Part160 {
        var qualityDecision by remember { mutableStateOf<kotlinx.coroutines.CompletableDeferred<Boolean>?>(null) }
        var bookChoice by remember { mutableStateOf<kotlinx.coroutines.CompletableDeferred<String>?>(null) }
        var cropReview by remember {
            mutableStateOf<Pair<ScanPage, kotlinx.coroutines.CompletableDeferred<FloatArray?>>?>(null)
        }
        var reviewOwn186 by remember { mutableStateOf(false) }
        cropReview?.let { (candidate, decision) ->
            Dialog({ decision.complete(null) }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
                CropScreen(candidate, onDone = { quad, own -> reviewOwn186 = own; decision.complete(quad) }, onCancel = { decision.complete(null) })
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
        val after160 = remember { After160() }
    LaunchedEffect(cardDone173) {
        val done = cardDone173 ?: return@LaunchedEffect
        kotlinx.coroutines.delay(1000)
        cardDone173 = null
        if (internalCamera && !after160.show(done, Next160.LAST, back = true)) internalCamera = false
    }
        Box(Modifier.fillMaxSize()) {
        CameraScan(scanKind, { scanKind = it }, pages.size, backOf != null, done173 = cardDone173 != null, continuous = continuous && replacement == null,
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
                        io.github.karlagathon.signumpdf.scan.Settled178.open(source.absolutePath)
                        commit(pages + provisional, pages.size); after160.show(provisional, Next160.MORE)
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
                            finally { io.github.karlagathon.signumpdf.scan.Settled178.done(source.absolutePath); backgroundBusy-- }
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
                    val startKind = kind
                    val captureFilter = target?.let { pages[it].filter }
                        ?: io.github.karlagathon.signumpdf.data.Prefs.scanStartFilter(startKind.name).takeIf { it != "AUTO" }
                            ?.let { ScanFilter.entries.firstOrNull { f -> f.name == it } }
                        ?: ScanFilter.AUTO
                    val accepted = withContext(Dispatchers.IO) {
                        val refined = reviewedCrop ?: cropChoice.corners?.let { edges ->
                            if (kind.idDocument || kind == ScanKind.BUSINESS) cardCut159(jpeg, kind, edges) ?: CropGeometry.expand(edges, 1.025f)   // beta.22: card edges were cut by a hair
                            else if (kind == ScanKind.DOCUMENT) longPaper181(jpeg, kind, liveOutline?.let { io.github.karlagathon.signumpdf.scan.CaptureEdges.mapLive(jpeg, it.corners, it.aspect) })?.also { autoDetected = true } ?: run {
                                val (guarded, cut) = guardInsidePage(jpeg, trimBackground(jpeg, edges),
                                    listOfNotNull(liveOutline?.let { io.github.karlagathon.signumpdf.scan.CaptureEdges.mapLive(jpeg, it.corners, it.aspect) },
                                        detection.corners))
                                // 1.4.3: when in doubt, the Auto-detect edges outline (if it cuts no print)
                                val same = sameAsAutoDetect(jpeg, kind, detection.corners, guarded, cut || cropChoice.uncertain)
                                if (same != null) autoDetected = true
                                wholeStripe176(jpeg, levelText163(jpeg, withPaperMargin(jpeg, mendCorner178(jpeg, same ?: guarded))), kind, captureFilter)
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
                        val cardShaped = kind == ScanKind.DOCUMENT && target == null && cardInDocument164(source, refined)
                        // beta.27 (owner 14.12.2026, Targobank letter with grey blotches): when no page edge was found the
                        // whole photo is kept — a document look would treat wall and table as paper and paint blotches,
                        // so the photo keeps its natural look until the user crops it
                        val wholePhoto = refined.contentEquals(Perspective.FULL) && kind == ScanKind.DOCUMENT
                        ScanPage(source, crop = refined, filter = when { wholePhoto -> ScanFilter.PHOTO; cardShaped -> ScanFilter.AUTO; else -> look },
                            kind = kind, recipe = 1, noEdges = wholePhoto, own = reviewedCrop != null && reviewOwn186)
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
                        // the camera stays for a second and says in gold that both sides are there
                        cardDone173 = paired
                    } else if (target != null) {
                        require(target in pages.indices)
                        val previous = pages[target]
                        commit(pages.toMutableList().apply { set(target, if (previous.kind == ScanKind.CARD) previous.retakeCardSide(false, accepted)
                            else accepted.copy(back = previous.back, backCrop = previous.backCrop, backOwn = previous.backOwn)) }, target)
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
                        commit(pages + added, pages.size + added.size - 1); after160.show(accepted, Next160.MORE)
                        if (!continuous) internalCamera = false
                    } else if (f159.wanted != null) {
                        // 1.5.9: the missing page goes to its own place
                        val put = io.github.karlagathon.signumpdf.scan.PageGap159.place(f159.gap?.seen.orEmpty(), f159.wanted!!).coerceIn(0, pages.size)
                        commit(pages.toMutableList().apply { add(put, accepted) }, put)
                        f159.wanted = null; f159.gap = null; continuous = true; internalCamera = false
                    } else {
                        commit(pages + accepted, pages.size)
                        if (kind == ScanKind.CARD) { backOf = accepted.file.absolutePath; after160.show(accepted, Next160.TURN) }
                        else if (!after160.show(accepted, if (continuous) Next160.MORE else Next160.LAST) && !continuous) internalCamera = false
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
                cardDone173 = null
                if (f159.wanted != null) { f159.wanted = null; continuous = true }
                replacement = null
                backOf = null
                if (pages.isEmpty()) { ScanSession.clear(ctx); App.back() }
            }, onGallery = { cardDone173 = null; internalCamera = false; importImages.launch(arrayOf("image/*")) },
            onNoCamera = { Diagnostics.scanEvent(Diagnostics.ScanEvent.CAMERA_DENIED_OR_UNAVAILABLE); internalCamera = false; googleError = R.string.scanner_internal_failed },
            mayPick158 = replacement == null && f159.wanted == null, onPickKind = { cardDone173 = null; internalCamera = false; kinds158 = 2 },
            hold160 = after160.now != null || cardDone173 != null, again160 = after160.again, onSoft160 = { after160.soft = it })
        AfterHost160(after160, pages, onRetake = { shot -> if (shot.back) backOf = shot.path else { backOf = null; val rest = pages.filter { it.file.absolutePath != shot.path }; commit(rest, (rest.size - 1).coerceAtLeast(0)) } },
            onNext = { shot -> if (shot.next == Next160.LAST) internalCamera = false },
            onDone = { shot -> if (shot.next == Next160.TURN) Diagnostics.scanEvent(Diagnostics.ScanEvent.REAR_SKIPPED); backOf = null; internalCamera = false })
        Wanted159(f159)
        }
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
    // 1.6.6: the screen stays after saving; [savedKey166] = exactly what was saved, [savedUri166] = the file
    var savedKey166 by remember { mutableStateOf<String?>(null) }
    var savedUri166 by remember { mutableStateOf<String?>(null) }
    // 1.7.8: the place of the settings for every scan; a place chosen here counts for this scan only and is taken as it is
    var saveTree166 by remember { mutableStateOf(Prefs.saveTree166) }
    var saveSort178 by remember { mutableStateOf(Prefs.saveSort178) }
    var once178 by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(documentReady) { if (documentReady) {
        saveSort178 = Prefs.saveSort178
        saveTree166 = Prefs.saveTree166
    } }
    val place178 = once178 ?: saveTree166; val sorted178 = once178 == null && saveSort178
    fun key166(): String = listOf(readyName, saveFormat, saveSmaller, savePwOn, savePw.hashCode(), place178, sorted178, pages.hashCode(), scanLayout().hashCode()).joinToString("|")
    /** [direct] = the file name when it goes straight into Documents/Signum (1.6.0); else [target] tells where */
    fun runSave(target: (Int) -> android.net.Uri?, count: Int, direct: String? = null, folders: List<String> = emptyList()) {
        val snapshot = saveOnly?.let { o -> pages.filterIndexed { i, _ -> i in o } }?.takeIf { it.isNotEmpty() } ?: pages
        val layout = scanLayout()
        val format = saveFormat
        val pw = savePw.takeIf { savePwOn && format == ScanSaveFormat.PDF }
        val key = key166()
        App.launchBusy(App.str(R.string.saving), Diagnostics.Operation.SCAN_SAVE) {
            var first: android.net.Uri? = null
            withContext(Dispatchers.IO) {
                repeat(count) { n ->
                    val chosen = if (direct == null) target(n) ?: throw java.io.IOException("no target") else null
                    val temp = File.createTempFile("scan_out_", "." + format.ext, ctx.cacheDir)
                    try {
                        writeScanAs(snapshot, layout, format, temp, ctx.cacheDir, saveSmaller, pw, page = n)
                        // 1.4.9 idea 1 (owner: OCR only when he asks): "Text (OCR)" in the scan tools makes the PDF searchable
                        if (ocrOnSave149 && format == ScanSaveFormat.PDF) ocrScanPdf149(temp, pw)
                        val uri = if (chosen != null) chosen.also { try { FileIO.writeToUri(ctx, temp, it) } catch (e: Throwable) { runCatching { android.provider.DocumentsContract.deleteDocument(ctx.contentResolver, it) }; throw e } }
                            else io.github.karlagathon.signumpdf.io.SaveHere160.put(ctx, temp, numbered160(direct!!, n, count), format.mime, folders)
                        if (first == null) first = uri
                    } finally { temp.delete() }
                }
            }
            savedPages = snapshot
            savedLayout = layout
            // 1.5.9: only a part was saved — the rest of the scan is still there
            if (saveOnly != null && snapshot.size < pages.size) {
                val (partName, partSize) = withContext(Dispatchers.IO) { runCatching { FileIO.meta(ctx, first!!).let { it.name to it.size } }.getOrDefault("" to -1L) }
                if (partSize == 0L) throw java.io.IOException("saved file is empty")
                val done = first ?: return@launchBusy; val mime = format.mime
                if (format == ScanSaveFormat.PDF) runCatching { Prefs.addRecent(io.github.karlagathon.signumpdf.data.RecentDoc(done.toString(), partName.ifEmpty { filenameOf(done) }, partSize.coerceAtLeast(0), mime, System.currentTimeMillis())) }
                savedPages = null; saveOnly = null; documentReady = false; f159.open = false
                App.toastAction(App.str(R.string.s146_saved_home, partName.ifEmpty { filenameOf(done) }), App.str(R.string.open)) { openSaved(done, mime) }
                return@launchBusy
            }
            // 1.4.6 item 6 (owner 21.12.2026): after a REAL, checked save the scanner closes and Home shows the file
            // first in Recents with a short "Saved · Open" bar. A cancelled folder picker or a failed write never gets
            // here (the user stays on this screen and nothing is lost).
            val done = first ?: return@launchBusy
            // 1.6.6: the screen stays; Save is gone until something is changed, leaving it goes Home
            record166(ctx, done, format, filenameOf(done))
            savedUri166 = done.toString(); savedKey166 = key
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
    /** 1.6.6: Share from the save screen gives away the file as it would be saved */
    fun share166(filename: String, count: Int) {
        val snapshot = saveOnly?.let { o -> pages.filterIndexed { i, _ -> i in o } }?.takeIf { it.isNotEmpty() } ?: pages
        val layout = scanLayout()
        val format = saveFormat
        val pw = savePw.takeIf { savePwOn && format == ScanSaveFormat.PDF }
        App.launchBusy(App.str(R.string.saving), Diagnostics.Operation.SCAN_SHARE) {
            val files = withContext(Dispatchers.IO) {
                val root = File(ctx.cacheDir, "share/scans").apply { mkdirs() }
                val cutoff = System.currentTimeMillis() - 3L * 24 * 60 * 60 * 1000
                root.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
                val folder = java.nio.file.Files.createTempDirectory(root.toPath(), "share_").toFile()
                try {
                    List(if (format.image) count else 1) { n ->
                        File(folder, numbered160(filename, n, if (format.image) count else 1)).also { out ->
                            writeScanAs(snapshot, layout, format, out, ctx.cacheDir, saveSmaller, pw, page = n)
                            if (ocrOnSave149 && format == ScanSaveFormat.PDF) ocrScanPdf149(out, pw)
                        }
                    }
                } catch (failure: Throwable) { folder.deleteRecursively(); throw failure }
            }
            App.activity?.startActivity(FileIO.shareIntent(ctx, files, format.mime))
        }
    }
    if (documentReady && pages.isNotEmpty()) {
        Part160 {
        // beta.28: pages still being finished in the background are not saved half-done
        val idle = App.busy == null && !pendingSave && backgroundBusy == 0
        val filename = scanFileName(readyName, saveFormat)
        val going159 = saveOnly?.count { it in pages.indices }?.takeIf { it > 0 } ?: pages.size
        val saved = savedKey166 == key166()
        val kind178 = pages.getOrNull(saveOnly?.minOrNull() ?: 0)?.kind?.name
        val way178 = remember(place178, sorted178, kind178, saved) { io.github.karlagathon.signumpdf.io.SavePlace178.way(ctx, place178, sorted178, kind178) }
        fun backToReview() {
            if (!idle) return
            // saved as it stands: the scan is done, the file waits on Home
            if (saved) { App.fresh160 = savedUri166; completeScan() } else { documentReady = false; saveOnly = null }
        }
        // beta.26 (1.10): the expected file size, measured by really writing the first page this way
        var estimate by remember { mutableStateOf<Long?>(null) }
        LaunchedEffect(saveFormat, saveSmaller, pages.size) { estimate = null; pages.firstOrNull()?.let { estimate = estimate160(ctx, it, scanLayout(), saveFormat, saveSmaller, going159) } }
        SaveScreen160(Saving160(idle, going159, pages.getOrNull(saveOnly?.minOrNull() ?: 0), readyName, filename, { readyName = it }, saveFormat, { saveFormat = it }, saveSmaller, { saveSmaller = it }, estimate,
            savePwOn, { savePwOn = it }, savePw, { savePw = it }, idle && filename != null && (!savePwOn || saveFormat != ScanSaveFormat.PDF || savePw.isNotEmpty()), onSave = {
                if (filename != null) {
                    val count = if (saveFormat.image) going159 else 1
                    val tree = place178; val places = io.github.karlagathon.signumpdf.io.SavePlace178
                    // asked again at this very moment: the folder may have been deleted while the scan was open
                    val way = places.way(ctx, tree, sorted178, kind178)
                    when {
                        way.folders == null -> {
                            val root = android.net.Uri.parse(tree)
                            val mime = saveFormat.mime
                            val below = places.below(io.github.karlagathon.signumpdf.io.Place166.of(ctx, root).folders, sorted178, kind178)
                            var into: android.net.Uri? = null
                            runSave({ n -> val parent = into ?: places.parent(ctx, root, below).also { into = it }
                                android.provider.DocumentsContract.createDocument(ctx.contentResolver, parent, mime, numbered160(filename, n, count)) }, count)
                        }
                        io.github.karlagathon.signumpdf.io.SaveHere160.possible(ctx) -> runSave({ null }, count, filename, way.folders)
                        // no folder of its own here: Android asks where
                        else -> { pendingSave = true
                            runCatching { if (count > 1) saveTree.launch(null) else saveAny.launch(filename to saveFormat.mime) }.onFailure { pendingSave = false; App.fail(it) } }
                    }
                } }, onBack = { backToReview() }, saved = saved, onShare = { if (filename != null) share166(filename, going159) }, tree = place178, onTree = { once178 = it }, sorted = sorted178, kind = kind178, once = once178 != null, way = way178,
            onAdd = if (addTo == null && pages.none { it.kind.idDocument }) ({ documentReady = false; f159.where = true }) else null, addSub = f159.last?.name))
        if (doneDialog) SignumDialog(stringResource(R.string.scan_finish_without_saving), { doneDialog = false },
            stringResource(R.string.scan_discard_and_exit), { doneDialog = false; completeScan() },
            dismissLabel = stringResource(R.string.cancel)) {
            Hint(stringResource(R.string.scan_shared_copies_remain))
        }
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
    // 1.6.2: while the signature is being placed it lies on the page itself, so the picture below is drawn without it
    val placing162 = tool149 == "sign" && page?.sign != null && !editingSide
    val reviewPage = if (editingSide) editPage else if (placing162) page?.copy(sign = null) else page
    var drawnSign162 by remember(page?.file?.absolutePath) { mutableStateOf(page?.sign) }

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
        io.github.karlagathon.signumpdf.diagnostics.Resources169.retake()
        if (showingOtherSide && page != null) capture(cardFront = page.file.absolutePath)
        else capture(selected)
    }
    // 1.6.0 (owner's video 23.12.2026: the page went black after every change): the picture stays until the new one is there,
    // and a page that is shown for the first time comes in a small size first
    var rendered by remember(reviewPage?.file?.absolutePath, editingSide) { mutableStateOf<ScanRender?>(null) }
    var fresh160 by remember(reviewPage, editingSide) { mutableStateOf(false) }
    var previewFailed by remember(reviewPage) { mutableStateOf(false) }
    LaunchedEffect(reviewPage, editingSide) {
        if (reviewPage != null) {
            try {
                if (rendered == null) rendered = withContext(Dispatchers.Default) { runCatching { renderScanPage(reviewPage, 1100, composeCard = !editingSide) }.getOrNull() }
                // 1.7.8: the full picture waits until the outline is final, or every page would be worked out twice
                io.github.karlagathon.signumpdf.scan.Settled178.await(reviewPage.file.absolutePath)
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
                fresh160 = true; drawnSign162 = reviewPage.sign
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                previewFailed = true
            } catch (_: OutOfMemoryError) {
                previewFailed = true
            }
        }
    }
    val preview = rendered
    if (preview != null) androidx.compose.runtime.SideEffect { io.github.karlagathon.signumpdf.diagnostics.Resources169.pageShown() }
    val enabled = preview != null && fresh160 && !capturing && App.busy == null && !pendingSave && imageExport == null

    val pageActs = PageActs153(
            filter = { set, f ->
                val look = if (f.isDocumentBw) ScanFilter.DOCUMENT_BW_EXPLICIT else f
                userCommit(pages.mapIndexed { i, p -> if (i in set) p.copy(filter = look) else p }, selected)
            },
            autoEdges = { set ->
                val snapshot = pages
                App.launchBusy(App.str(R.string.p145_auto_edges)) {
                    var missed = 0
                    val found = withContext(Dispatchers.IO) {
                        io.github.karlagathon.signumpdf.scan.FairScanModel(App.appCtx).use { model ->
                            set.filter { it in snapshot.indices }.associateWith { i ->
                                val p = snapshot[i]
                                runCatching { detectCapturedPage(p.file, p.kind, model).corners }.getOrNull()?.let {
                                    val edges = io.github.karlagathon.signumpdf.scan.CaptureEdges.refine(p.file, it)
                                    if (p.kind.idDocument || p.kind == ScanKind.BUSINESS) CropGeometry.expand(edges, 1.04f)
                                    else wholeStripe176(p.file, if (p.kind == ScanKind.DOCUMENT) mendCorner178(p.file, edges) else edges, p.kind, p.filter)
                                }
                            }
                        }
                    }
                    // a page without confident edges keeps its crop — nothing is cut blindly
                    val next = pages.mapIndexed { i, p ->
                        val e = found[i]
                        if (i in found && e == null) missed++
                        if (e != null && pages[i].file == snapshot.getOrNull(i)?.file) p.copy(crop = e, noEdges = false, own = false) else p
                    }
                    userCommit(next, selected)
                    found.forEach { (i, e) -> if (e != null) next.getOrNull(i)?.file?.absolutePath?.let { path ->
                        if (ScanWhy153.find(softPages, path) in setOf(ScanWhy153.NO_EDGES, ScanWhy153.CHECK_EDGES)) softPages = ScanWhy153.put(softPages, path, null) } }
                    if (missed > 0) App.toast(App.str(R.string.p145_edges_missed, missed))
                }
            },
            rotate = { set, deg -> userCommit(pages.mapIndexed { i, p -> if (i in set) p.copy(rotation = (p.rotation + deg) % 360) else p }, selected) },
            flat = { set, on -> userCommit(pages.mapIndexed { i, p -> if (i in set && !p.kind.idDocument) p.copy(flat = on) else p }, selected) },
            adjust = { set, b, k, st -> userCommit(pages.mapIndexed { i, p -> if (i in set) p.copy(brightness = b, contrast = k, strength = st) else p }, selected) },
            move = { from, to -> if (from in pages.indices && to in pages.indices)
                userCommit(pages.toMutableList().apply { add(to, removeAt(from)) }, if (selected == from) to else selected) },
            delete = { set ->
                val next = pages.filterIndexed { i, _ -> i !in set }
                userCommit(next, selected.coerceAtMost((next.size - 1).coerceAtLeast(0)))
                if (next.isEmpty()) App.back()
            },
        )
    fun cutBook160(p: ScanPage) {
        val (left, right) = QuadDetector.splitBook(p.crop)
        userCommit(pages.toMutableList().apply { set(selected, p.copy(crop = left)); add(selected + 1, p.copy(crop = right)) }, selected)
    }
    fun openSave153(only: Set<Int>?) { saveOnly = only; if (readyName.isBlank()) readyName = name(); documentReady = true }
    fun startShare153() { if (f159.taken(pages).isEmpty()) f159.open = true else share(only = f159.part(pages)) }
    fun startSave153() { if (f159.taken(pages).isEmpty()) f159.open = true else openSave153(f159.part(pages)) }
    fun take159(n: Int) { f159.gapOff = ""; f159.wanted = n; continuous = false; scanKind = ScanKind.DOCUMENT; provider = ScannerProvider.SIGNUM; capture(askMode = false) }
    Flow159Work(f159, pages, backgroundBusy, addTo != null)
    if (f159.screen(pages, isCard)) {
        Flow159Screens(f159, pages, !capturing && App.busy == null && !pendingSave && backgroundBusy == 0, onNew = { openSave153(f159.part(pages)) }, onKeep = { next -> userCommit(next, 0) }, onUndo = { undo149() },
            onShare = { startShare153() }, onSave = { startSave153() }, onContinue = { continue158() })
        return
    }
    if (fullPreview && page != null) {
        Part160 {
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
        }
        return
    }

    // 1.6.0: this function became longer than Android accepts (VerifyError); its large pieces are functions of their own now
    Part160 {
    if (!isCard && addTo == null && page != null) {
        val idle = !capturing && App.busy == null && !pendingSave && imageExport == null && backgroundBusy == 0
        fun targets149(): Set<Int> = Scope149.targets(scope149, selected, picked149, pages.size)
        fun openTool(k: String?) { if (k != null && Fit160.parent(k) == tool149 || k != null && tool149?.let(Fit160::parent) == k) { tool149 = k; return }; tool149 = k; scope149 = Scope149.THIS; picked149 = emptySet() }
        BackHandler(enabled = tool149 != null) { openTool(tool149?.let(Fit160::parent)) }
        var removeAll153 by remember { mutableStateOf(false) }
        if (removeAll153) SignumDialog(stringResource(R.string.remove), { removeAll153 = false }, stringResource(R.string.remove), {
            removeAll153 = false
            pageActs.delete(pages.indices.toSet())
        }, dismissLabel = stringResource(R.string.cancel)) { Hint(stringResource(R.string.p145_delete_n, pages.size)) }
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
            // one page: the corners at once; several: first which pages
            "crop" to { if (pages.size > 1) openTool("crop") else crop = true },
            "free" to { crop = true },
            "rotate" to { openTool("rotate") },
            "flat" to { openTool("flat") },
            "retake" to { retakeCurrent() },
            "format" to { openTool("format") },
            "pages" to { openTool("pages") },
            "sign" to { if (io.github.karlagathon.signumpdf.ui.sign.VaultGate.open) openTool("sign")
                else io.github.karlagathon.signumpdf.ui.sign.VaultGate.authenticate({ openTool("sign") }, {}) },
            "blank" to { detectBlank() },
            // 1.6.2: the lit icon says it; only the first time a sentence explains what it does
            "ocr" to { ocrOnSave149 = !ocrOnSave149; if (ocrOnSave149 && io.github.karlagathon.signumpdf.data.Prefs.firstOcr162) { io.github.karlagathon.signumpdf.data.Prefs.firstOcr162 = false; App.toast(App.str(R.string.d149_ocr_on)) } },
            "cut" to { cutBook160(page) },
            "gallery" to { importImages.launch(arrayOf("image/*")) },
            "sample" to { sample173 = page },
            "duplicate" to { userCommit(pages.toMutableList().apply { add(selected + 1, page) }, selected + 1) },
            // 1.5.3: with several pages Remove asks which — this one, picked ones or all
            "remove" to { if (pages.size > 1) openTool("remove") else discardDialog = true },
        )
        Column(Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.navigationBars).testTag("scan_preview")) {
            SignumTopBar(stringResource(R.string.scan_preview_header), onBack = { if (tool149 != null) openTool(tool149?.let(Fit160::parent)) else exit() }) {
                // idea 6: Undo beside the title
                Box(Modifier.size(48.dp).clip(CircleShape).background(if (history149.isNotEmpty()) Color(0xFF3A3122) else Color.Transparent)
                    .clickable(enabled = history149.isNotEmpty() && idle, role = androidx.compose.ui.semantics.Role.Button) { undo149() }
                    .testTag("scan149_undo"), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), tint = if (history149.isNotEmpty()) Gold149 else colors.muted)
                }
                if (tool149 == "sign") io.github.karlagathon.signumpdf.ui.components.End161(io.github.karlagathon.signumpdf.ui.components.BarItem157("done", Icons.Outlined.Check, stringResource(R.string.done)) { openTool(null) }, "scan162_sign_done")
            }
            // 1.6.0: a tablet lying down as well: below each other the page was left with nearly no height
            val low158 = io.github.karlagathon.signumpdf.ui.components.fit157().lying; val flat160 = io.github.karlagathon.signumpdf.ui.components.fit157().low
            // the page; tap = whole screen (idea 7), hold = the original photo (idea 3)
            val why160 = ScanWhy153.find(softPages, page.file.absolutePath)
            val sheet158: @Composable (Modifier) -> Unit = { where -> Box(where.clipToBounds()) {
                val original = if (holdOriginal149) originalPreview(page.file, 1600) else null
                val shown = original ?: preview?.bitmap
                // 1.6.2: the pages stand beside the small pictures, so the page gets that room; while a size is chosen the real paper is shown
                val paper162 = (tool149 == "format" || tool149 == "margin") && original == null
                if (shown != null) Box(Modifier.fillMaxSize().testTag("scan_expand_preview")) {
                    val spec162 = page.sign?.let(SignSpec149::parse)?.takeIf { original == null }
                    if (paper162) { @Suppress("UNUSED_VARIABLE") val rev = PaperRev162.value; Paper162(shown, scanLayout()) }
                    else if (placing162 && drawnSign162 == null && spec162 != null)
                        SignOnPage162(spec162, shown, io.github.karlagathon.signumpdf.sign.SignatureVault.loadBitmap(spec162.id), true) { next -> userCommit(pages.mapIndexed { i, p -> if (i == selected) p.copy(sign = next.encode()) else p }, selected) }
                    else {
                        ZoomImage(shown, reviewPage ?: page, onHold = { holdOriginal149 = it }) { if (tool149 != "sign") fullPreview = true }
                        // until the finished page is drawn the signature stays where it was put
                        if (spec162 != null && drawnSign162 == null) SignOnPage162(spec162, shown, io.github.karlagathon.signumpdf.sign.SignatureVault.loadBitmap(spec162.id), false) {}
                    }
                } else Text(stringResource(if (previewFailed) R.string.scan_preview_failed else R.string.loading),
                    color = colors.text, modifier = Modifier.align(Alignment.Center).padding(12.dp))
                // 1.8.3: the paper stays clean; what is going on stands under it
                if (shown != null) Polish183(!fresh160 && !previewFailed, reviewPage ?: page, shown.width.toFloat() / shown.height.coerceAtLeast(1), undoBar149 == null)
                if (holdOriginal149) Box(Modifier.align(Alignment.TopCenter).padding(top = 10.dp).clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF26241F)).border(1.dp, Gold149, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("scan149_original_label")) {
                    Text(stringResource(R.string.d149_original_hint), color = Color(0xFFE2C98F), fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                }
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
            if (pages.size > 1 && tool149 != "sign" && !(flat160 && tool149 != null)) ScanThumbs149(pages.size, selected, idle, { i -> pageThumb(pages[i]) },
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
                }, gap = f159.gapNow, onTake = { n -> take159(n) },
                stack = { m -> io.github.karlagathon.signumpdf.ui.v159.Stack162(f159.taken(pages).size, pages.size, idle && tool149 == null, m) { f159.open = true } })
            if (f159.gapNow != null) GapPlate159(f159, idle) { take159(it) }
            ScanTools160(Do160(idle, page, pages.size, pageActs, { targets149() }, scope149, { k -> if (k == Scope149.PICKED) pick149 = true else scope149 = k }, tool149, { openTool(it) }, why160,
                cutNote153 == page.file.absolutePath, ocrOnSave149, run,
                onWhole = { val t = targets149(); userCommit(pages.mapIndexed { i, p -> if (i in t) p.copy(crop = Perspective.FULL.copyOf(), noEdges = false) else p }, selected) },
                onSign = { id -> val old = page.sign?.let(SignSpec149::parse)
                    userCommit(pages.mapIndexed { i, p -> if (i == selected) p.copy(sign = id?.let { SignSpec149(it, old?.x ?: .55f, old?.y ?: .78f, old?.w ?: .32f).encode() }) else p }, selected) },
                onNewSign = { App.go(io.github.karlagathon.signumpdf.ui.Screen.Signatures) }, removeCount = targets149().size,
                onRemove = { val t = targets149()
                    if (t.size >= pages.size) removeAll153 = true else { pageActs.delete(t); openTool(null); undoBar149 = App.str(R.string.d153_pages_removed, t.size) } },
                onOrder = { editor149 = true }))
            }
            // 1.6.2: while signing the page gets this room as well; the gold circle above ends it
            val bottom158: @Composable () -> Unit = { if (tool149 != "sign") ScanBottom149(idle, onShare = { startShare153() }, onSave = { startSave153() }, onContinue = { val g = f159.gapNow; if (g != null) take159(g.missing.first()) else continue158() },
                taken = if (pages.size > 1) f159.taken(pages).size else 0, take = f159.gapNow?.missing?.first()) }
            // 1.5.8: a phone lying down — the page at the left with the whole height, everything else beside it
            if (low158) Row(Modifier.fillMaxWidth().weight(1f)) {
                sheet158(Modifier.weight(1f).fillMaxHeight())
                // Share, Save and Continue always stay in sight; only the tools above them scroll when there is no room
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) { below158() }
                    bottom158()
                }
            } else { sheet158(Modifier.fillMaxWidth().weight(1f)); below158(); bottom158() }
        }
        if (pick149) PickPages149(pages.size, picked149, { i -> pageThumb(pages[i]) },
            onDone = { picked149 = it; scope149 = Scope149.PICKED; pick149 = false }, onCancel = { pick149 = false })
        if (editor149) ScanToolsEditor149(tools160()) { editor149 = false }
    } else Column(Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.navigationBars).testTag("scan_preview")) {
        SignumTopBar(stringResource(R.string.scan_preview_header), onBack = { exit() }) {
            if (page != null) {
                Text(stringResource(R.string.scan_page_counter, selected + 1, pages.size), color = colors.text, modifier = Modifier.padding(end = 14.dp))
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
            // 1.6.0: a phone lying down — the sheet at the left with the whole height, everything else beside it (there was no room left for it)
            val low160 = io.github.karlagathon.signumpdf.ui.components.fit157().low
            val sheet160: @Composable (Modifier) -> Unit = { where -> Box(where.clipToBounds()) {
                if (preview != null) Box(Modifier.fillMaxSize().testTag("scan_expand_preview")) {
                    ZoomImage(preview.bitmap, reviewPage ?: page) { if (toolsOpen) toolsOpen = false else fullPreview = true }
                } else Text(stringResource(if (previewFailed) R.string.scan_preview_failed else R.string.loading),
                    color = colors.text, modifier = Modifier.align(Alignment.Center).padding(12.dp))
                // the rest of the page tools (order, cut, gallery, blank pages…) stay one tap away
                ScanFloatingTools(false, { toolsPanel = true }, emptyList(), Modifier.align(Alignment.TopEnd).padding(8.dp))
            } }
            val below160: @Composable () -> Unit = {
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
            if (addTo == null && pages.size > 1) ScanThumbStrip(pages.size, selected, idle, { i -> pageThumb(pages[i]) },
                onSelect = { index = it }, onAdd = { capture(askMode = false) })
            if (isCard && page.back == null) {
                SButton(stringResource(R.string.scan_card_back_btn), { capture(cardFront = page.file.absolutePath) },
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), enabled = idle)
            }
            // 1.6.0: the same free row as for a document; what is wrong stands in one sentence above it, and what helps lights up
            CardTools160(ScanWhy153.find(softPages, page.file.absolutePath), idle, editingSide || !isCard, "A4 · " + java.text.NumberFormat.getPercentInstance().format(page.cardScale / 100.0), mapOf(
                "filters" to { filterDraft = editPage?.filter; if (!filtersSeen) { filtersSeen = true; io.github.karlagathon.signumpdf.data.Prefs.scanFiltersSeen = true } }, "crop" to { crop = true }, "rotate" to { rotateSide(90) },
                "retake" to { softPages = ScanWhy153.put(softPages, page.file.absolutePath, null); retakeCurrent() }, "size" to { layoutDialog = true }, "remove" to { discardDialog = true }))
            }
            val bottom160: @Composable () -> Unit = {
            if (addTo != null) SButton(stringResource(R.string.scan_add_to_document, pages.size), { addToDocument() },
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp).testTag("scan_add_to_document"), enabled = idle, primary = true)
            else ScanBottom149(idle, onShare = { share() }, onSave = { openSave153(null) }, onContinue = { capture(askMode = false) })
            }
            if (low160) Row(Modifier.fillMaxWidth().weight(1f)) {
                sheet160(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.weight(1f).fillMaxHeight()) { Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) { below160() }; bottom160() }
            } else { sheet160(Modifier.fillMaxWidth().weight(1f)); below160(); bottom160() }
        }
    }
    }
    Part160 {
    if (googleError != null) SignumDialog(stringResource(R.string.t_scan), { googleError = null },
        stringResource(R.string.ok), {
            googleError = null
            if (pages.isEmpty()) { ScanSession.clear(ctx); App.back() }
        }) {
        Hint(stringResource(googleError ?: R.string.scan_capture_unavailable))
    }
    if (leaveDialog) io.github.karlagathon.signumpdf.ui.components.Question162(Icons.Outlined.DocumentScanner, stringResource(R.string.w162_scan_open), stringResource(R.string.w162_scan_what), listOfNotNull(
        // 1.3.7 beta.3 (redesign 1.8): Save first — leaving should not cost the pages
        if (pages.isEmpty() || addTo != null) null else io.github.karlagathon.signumpdf.ui.components.Answer162(Icons.Outlined.Save, stringResource(R.string.save), stringResource(R.string.w162_as_pdf), "scan_leave_save", io.github.karlagathon.signumpdf.ui.components.Kind162.MAIN) {
            leaveDialog = false
            if (readyName.isBlank()) readyName = name()
            documentReady = true
        },
        io.github.karlagathon.signumpdf.ui.components.Answer162(Icons.Outlined.PhotoCamera, stringResource(R.string.w162_go_on), stringResource(R.string.w162_scan_stays), "scan_leave_stay") { leaveDialog = false },
        io.github.karlagathon.signumpdf.ui.components.Answer162(Icons.Outlined.Delete, stringResource(R.string.w162_discard), stringResource(R.string.w162_pages_gone), "scan_leave_discard", io.github.karlagathon.signumpdf.ui.components.Kind162.DANGER) { ScanSession.clear(ctx); App.back() }),
        "scan_leave162") { leaveDialog = false }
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
                    ScanFilter.documentOrder.filter { it != ScanFilter.SIGNUM_D }.associateWith { filter ->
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
                try { straight(editable.file, editable.crop, editable.rotation, 900, editable.recipe == 1, editable.kind == ScanKind.DOCUMENT) }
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
                            if (f == ScanFilter.SIGNUM_D && draft != f) SignumDAsk.ask(editable.filter) { filterDraft = f }
                            else { if (f == ScanFilter.SIGNUM_D2) Sd2Info178.chosen(draft == f); filterDraft = f }
                            if (f == ScanFilter.ORIGINAL) { brightness = 0; contrast = 0; strength = 100 }
                        }
                        .semantics { this.selected = tileSelected(f) }
                        .padding(6.dp).testTag("scan_look_" + f.name.lowercase()), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(if (f in ScanFilter.main) 120.dp else 72.dp).background(Color.White), contentAlignment = Alignment.Center) {
                            val t = thumbnails[f]
                            if (t != null) Image(t.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            else if (f == ScanFilter.SIGNUM_D) SignumDBadge(30.dp)
                            if (f == ScanFilter.SIGNUM_D2) Sd2Mark178(Modifier.align(Alignment.TopEnd)) { filterDraft = f }
                        }
                        Text(stringResource(scanFilterLabels.getValue(f)), color = if (tileSelected(f)) colors.accent else colors.text,
                            style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                ScanFilter.main.filter { !it.paperOnly || (!isCard && !editable.kind.idDocument) }.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { pair.forEach { LookTile(it, Modifier.weight(1f)) }; repeat(2 - pair.size) { Spacer(Modifier.weight(1f)) } }
                }
                Row(Modifier.fillMaxWidth().clickable { showOthers = !showOthers }.padding(vertical = 8.dp).testTag("scan_filters_other"),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.scan_filters_other), color = colors.accent, modifier = Modifier.weight(1f))
                    Icon(if (showOthers) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = colors.accent)
                }
                if (showOthers) ScanFilter.others.filter { !it.paperOnly || (!isCard && !editable.kind.idDocument) }.chunked(3).forEach { row ->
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
        CropScreen(editPage, onDone = { quad, own ->
            replaceEditedSide(editPage.copy(crop = quad, noEdges = false, own = own))
            // 1.5.3: the corners were set by hand — "edges not found" is no longer true
            if (ScanWhy153.find(softPages, page.file.absolutePath) in setOf(ScanWhy153.NO_EDGES, ScanWhy153.CHECK_EDGES))
                softPages = ScanWhy153.put(softPages, page.file.absolutePath, null)
            crop = false
        }, onCancel = { crop = false })
    }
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

/** a piece of a long screen as a function of its own */
@Composable
private fun Part160(content: @Composable () -> Unit) = content()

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
    ScanFilter.SIGNUM_D to R.string.scan_look_signum_d,
    ScanFilter.SIGNUM_D2 to R.string.scan_look_signum_d2,
    ScanFilter.SIGNUM_D3 to R.string.scan_look_signum_d3,
)


/**
 * 1.6.3 (owner's video 24.12.2026: yellow stains and pale letters in the small pictures, none in the page itself): a look worked out on
 * 200 dots takes a shadow for colour. So the look is made on a page of a proper size, and only then made small.
 */
internal fun smallPicture163(page: ScanPage, side: Int): Bitmap? = runCatching {
    // 1.7.5: a small picture never goes before the page on the screen
    val turn = io.github.karlagathon.signumpdf.scan.Turn175
    val b = turn.pages.at(turn.SMALL) { renderScanPage(page, maxOf(side, 1100)) }?.bitmap ?: return null
    val k = side.toFloat() / maxOf(b.width, b.height); if (k >= 1f) return b
    // halved step by step, so thin letters stay
    var now = b
    while (maxOf(now.width, now.height) > side) {
        val f = maxOf(.5f, side.toFloat() / maxOf(now.width, now.height))
        val next = Bitmap.createScaledBitmap(now, (now.width * f).roundToInt().coerceAtLeast(1), (now.height * f).roundToInt().coerceAtLeast(1), true)
        if (next === now) break
        now.recycle(); now = next
    }
    now
}.getOrNull()

/** beta.12: the thumbnail shows the finished page (crop + filter), not the raw photo */
@Composable
internal fun pageThumb(page: ScanPage, side: Int = 200): Bitmap? {
    // 1.6.2: the small picture stays until the new one is there (it went white after every change)
    var image by remember(page.file.absolutePath, side) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(page, side) { image = withContext(Dispatchers.IO) { smallPicture163(page, side) } }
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
internal fun ZoomImage(b: Bitmap, key: Any, onHold: ((Boolean) -> Unit)? = null, onTap: () -> Unit) {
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

/**
 * Pure (tested): whose edge is it after the check mark? What the user pulls or confirms is his. What Auto found and nobody moved stays
 * Signum's. A card that was only looked at too: its frame is a little wider on purpose and the strip around it is taken off afterwards.
 */
internal fun own186(p: ScanPage, now: FloatArray, found: FloatArray?): Boolean = when {
    found != null && now.contentEquals(found) -> false
    now.contentEquals(p.crop) -> p.own || !(p.kind.idDocument || p.kind == ScanKind.BUSINESS)
    else -> true
}

/** Full-screen corner adjustment with a magnifier under the finger. */
@Composable
internal fun CropScreen(p: ScanPage, onDone: (FloatArray, Boolean) -> Unit, onCancel: () -> Unit) {
    val c = LocalSignum.current
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    val edgeScope = rememberCoroutineScope()
    var detectingEdges by remember { mutableStateOf(false) }
    // 1.8.4 (approved 29.12.2026): the paper is nearer now, so small letters need more points. Only what is seen is finer: finding edges and every
    // calculation go on with [bmp], as before; a weak phone keeps that one
    var sharp by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(p.file) { bmp = withContext(Dispatchers.IO) { PdfTools.loadBitmapOriented(p.file.absolutePath, 1600) }; sharp = withContext(Dispatchers.IO) { Sharp184.of(App.appCtx, p.file, bmp) } }
    val q = remember(p.file) { mutableStateListOf(*p.crop.toTypedArray()) }
    // 1.8.6: the edge that Auto found just now; as long as nobody moves it, it is Signum's and not the user's
    var found186 by remember(p.file) { mutableStateOf<FloatArray?>(null) }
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
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    // 1.8.3: it always begins with Free, so one side can be pulled alone; Ratio is on when it is chosen, or a shape
    var proportional by remember { mutableStateOf(false) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    var held by remember { mutableIntStateOf(-1) }
    // 1.8.3 (approved 28.12.2026): the room the photo lies in, and the paper comes near by itself; a view chosen with Enlarge stays until something else is chosen
    var room by remember { mutableStateOf(IntSize.Zero) }
    var own183 by remember { mutableStateOf(false) }
    var fit183 by remember { mutableIntStateOf(0) }
    fun fitAgain183() { own183 = false; fit183++ }
    // 1.8.2 (approved 28.12.2026, version B): the side under the finger, and whether the other tools are open
    var side by remember { mutableIntStateOf(-1) }
    var more by rememberSaveable { mutableStateOf(false) }
    // 1.3.7 beta.26: locked page shapes and straightening of a tilted page
    var straighten by remember(p.file) { mutableStateOf(false) }
    var tilt by remember(p.file) { mutableFloatStateOf(0f) }
    var tiltBase by remember(p.file) { mutableStateOf<FloatArray?>(null) }
    val density = LocalDensity.current
    val edge183 = with(density) { 20.dp.toPx() }
    fun look183() = Look183(zoom, pan.x, pan.y)
    fun show183(l: Look183) { zoom = l.zoom; pan = Offset(l.x, l.y) }
    fun fitted183() = Fit183.of(q.toFloatArray(), box.width.toFloat(), box.height.toFloat(), room.width.toFloat(), room.height.toFloat(), edge183)
    fun whole183() = Fit183.whole(box.width.toFloat(), box.height.toFloat(), room.width.toFloat(), room.height.toFloat(), edge183)
    /** a place in the room as shares of the photo */
    fun share183(p: Offset) = Offset(Fit183.share(p.x, room.width.toFloat(), pan.x, zoom, box.width.toFloat()), Fit183.share(p.y, room.height.toFloat(), pan.y, zoom, box.height.toFloat()))
    fun place183(x: Float, y: Float) = Offset(Fit183.place(x, room.width.toFloat(), pan.x, zoom, box.width.toFloat()), Fit183.place(y, room.height.toFloat(), pan.y, zoom, box.height.toFloat()))
    fun middle183(k: Int): Offset { val n = (k + 1) % 4; return Offset((q[k * 2] + q[n * 2]) / 2, (q[k * 2 + 1] + q[n * 2 + 1]) / 2) }
    // the finger: where it is, where it touched, how far from the held place, and the place of the frame then
    var finger183 by remember { mutableStateOf(Offset.Zero) }
    var touched183 by remember { mutableStateOf(Offset.Zero) }
    var grab183 by remember { mutableStateOf(Offset.Zero) }
    var crowded183 by remember { mutableStateOf(false) }
    var glide183 by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    /** the held place goes where the finger is, whatever the photo did meanwhile */
    fun follow183() {
        val b = bmp ?: return; val before = dragStart ?: return
        if (box.width <= 0 || room.width <= 0) return
        val want = share183(finger183 - grab183)
        val now = q.toFloatArray()
        val next = when {
            held in 0..3 && proportional -> CropGeometry.resize(now, held, want.x - now[held * 2], want.y - now[held * 2 + 1], b.width, b.height)
            held in 0..3 -> now.copyOf().apply { this[held * 2] = want.x.coerceIn(0f, 1f); this[held * 2 + 1] = want.y.coerceIn(0f, 1f) }
            side in 0..3 -> { val m = middle183(side)
                if (proportional) CropGeometry.resizeSide(now, side, want.x - m.x, want.y - m.y, b.width, b.height) else CropGeometry.moveSide(now, side, want.x - m.x, want.y - m.y, b.width, b.height) }
            else -> { val from = share183(touched183); val to = share183(finger183); CropGeometry.translate(before, to.x - from.x, to.y - from.y) }
        }
        if (CropGeometry.valid(next)) displayCrop(next)
    }
    // the paper is fitted when the room changes (at once) and after every change (it glides)
    LaunchedEffect(room, box) { if (room.width > 0 && box.width > 0) { glide183?.cancel(); show183(if (own183) Fit183.hold(look183(), box.width.toFloat(), box.height.toFloat(), room.width.toFloat(), room.height.toFloat(), edge183) else fitted183()) } }
    LaunchedEffect(fit183) {
        if (fit183 == 0 || own183 || room.width <= 0 || box.width <= 0) return@LaunchedEffect
        glide183?.cancel(); val from = look183(); val to = fitted183()
        if (!from.near(to)) glide183 = launch { androidx.compose.animation.core.animate(0f, 1f, animationSpec = androidx.compose.animation.core.tween(240)) { v, _ -> show183(from.towards(to, v)) } }
    }
    // pulled outwards at the edge: the photo gives way until all of it is seen
    LaunchedEffect(crowded183) {
        var last = 0L
        while (crowded183 && dragStart != null) {
            val whole = whole183(); if (look183().near(whole) || zoom <= whole.zoom) break
            androidx.compose.runtime.withFrameNanos { n -> val dt = if (last == 0L) .016f else ((n - last) / 1e9f).coerceIn(0f, .05f); last = n; show183(look183().towards(whole, 1f - kotlin.math.exp(-2.6f * dt))) }
            follow183()
        }
    }
    fun hideMore() { more = false; straighten = false; zoomTool = false }
    BackHandler { if (more) hideMore() else onCancel() }
    // 1.6.0: this screen is always dark, so its letters are always light; lying down the picture stands at the left and keeps the whole height
    val steps: @Composable () -> Unit = {
            // 1.5.3: one step back / forward beside the title
            Bigicon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), !detectingEdges && undo.isNotEmpty()) {
                redo.add(q.toFloatArray())
                displayCrop(undo.removeAt(undo.lastIndex)); fitAgain183()
            }
            Bigicon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo), !detectingEdges && redo.isNotEmpty()) {
                undo.add(q.toFloatArray())
                displayCrop(redo.removeAt(redo.lastIndex)); fitAgain183()
            }
    }
    val picture: @Composable (Modifier) -> Unit = { place ->
        io.github.karlagathon.signumpdf.ui.components.LeftToRight180 { Box(place.clipToBounds().onSizeChanged { room = it }
            .pointerInput(zoomTool) {
                if (zoomTool) detectTransformGestures { at, delta, scale, _ ->
                    if (box.width <= 0) return@detectTransformGestures
                    val low = whole183().zoom.coerceAtMost(1f); val next = (zoom * scale).coerceIn(low, Fit183.MOST); val k = next / zoom; own183 = true; glide183?.cancel()
                    // what lies between the fingers stays between them
                    val from = at - Offset(room.width / 2f, room.height / 2f)
                    show183(Fit183.hold(Look183(next, from.x - (from.x - pan.x) * k + delta.x, from.y - (from.y - pan.y) * k + delta.y), box.width.toFloat(), box.height.toFloat(), room.width.toFloat(), room.height.toFloat(), edge183))
                }
            }
            .cropHand183(p.file to edge183, zoomTool,
                hit = { at ->
                    val unit = with(density) { 1.dp.toPx() }
                    if (bmp == null || box.width <= 0 || detectingEdges) null else {
                        val corner = (0..3).minByOrNull { (place183(q[it * 2], q[it * 2 + 1]) - at).getDistance() }!!
                        val side0 = (0..3).filter { sideRoom182(q, it, box, unit / zoom) }.minByOrNull { val m = middle183(it); (place183(m.x, m.y) - at).getDistance() }
                        val s = share183(at)
                        when {
                            (place183(q[corner * 2], q[corner * 2 + 1]) - at).getDistance() <= 30 * unit -> Hold183(corner, -1)
                            side0 != null && middle183(side0).let { place183(it.x, it.y) - at }.getDistance() <= 28 * unit -> Hold183(-1, side0)
                            proportional && CropGeometry.rectangular(q.toFloatArray()) && s.x in q[0]..q[4] && s.y in q[1]..q[5] -> Hold183(-1, -1)
                            else -> null
                        }
                    }
                },
                start = { what, at -> glide183?.cancel(); dragStart = q.toFloatArray(); touched183 = at; finger183 = at
                    val on = if (what.corner >= 0) place183(q[what.corner * 2], q[what.corner * 2 + 1]) else if (what.side >= 0) middle183(what.side).let { place183(it.x, it.y) } else at
                    grab183 = at - on; held = what.corner; side = what.side },
                move = { at -> finger183 = at; follow183()
                    if (held >= 0 || side >= 0) { val unit = with(density) { 1.dp.toPx() }; val h = at - grab183; val h0 = touched183 - grab183; val a0 = place183(0f, 0f); val a1 = place183(1f, 1f)
                        crowded183 = Fit183.wantsRoom(h.x, h0.x, room.width.toFloat(), 30 * unit, 5 * unit, a0.x, a1.x) || Fit183.wantsRoom(h.y, h0.y, room.height.toFloat(), 30 * unit, 5 * unit, a0.y, a1.y) } },
                end = { good -> crowded183 = false; val before = dragStart; dragStart = null; held = -1; side = -1
                    if (before != null) { if (good) recordCrop(before) else displayCrop(before) }; if (!own183) fit183++ }),
            contentAlignment = Alignment.Center) {
            val b = bmp
            if (b == null) Text(stringResource(R.string.loading), color = Color.White) else
                Box(Modifier.padding(8.dp).aspectRatio(b.width.toFloat() / b.height).onSizeChanged { box = it }
                    .graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }) {
                    val seen = sharp ?: b
                    Image(remember(seen) { seen.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                    if (box.width > 0) {
                        // Leo 27.12.2026: the corners are see-through, or nobody sees the corner of the paper under them
                        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) { cropFrame181(q, held, side, zoom) }
                        // where a finger can hold (the hand of the room does it); the phone's own Back gesture stays away from there
                        val reach = with(density) { 24.dp.toPx() } / zoom; val wide = 48.dp / zoom
                        for (k in 0 until 4) if (sideRoom182(q, k, box, with(density) { 1.dp.toPx() } / zoom)) { val m = middle183(k)
                            Box(Modifier.offset { IntOffset((m.x * box.width - reach).roundToInt(), (m.y * box.height - reach).roundToInt()) }.size(wide).systemGestureExclusion().testTag("side_$k")) }
                        for (k in 0 until 4) Box(Modifier.offset { IntOffset((q[k * 2] * box.width - reach).roundToInt(), (q[k * 2 + 1] * box.height - reach).roundToInt()) }.size(wide).systemGestureExclusion().testTag("corner_$k"))
                    }
                }
            if (b != null && (held in 0..3 || side in 0..3) && box.width > 0) CropLoupe181((sharp ?: b).let { x -> remember(x) { x.asImageBitmap() } }, q, held, box, zoom, pan, side)
        } }
    }
    val controls: @Composable (@Composable (Crop182) -> Unit) -> Unit = { show ->
        val shapeBmp = bmp
        fun shape(r: Float) {
            val b = shapeBmp ?: return
            straighten = false
            applyCrop(CropGeometry.withRatio(q.toFloatArray(), r, b.width, b.height))
            proportional = true; fitAgain183()
        }
        fun findEdges() {
        val b = bmp ?: return
        if (p.recipe != 1) {
            val d = Perspective.detect(b)
            if (d == null) App.toast(App.str(R.string.scan_no_edges)) else {
                proportional = false; applyCrop(d); found186 = q.toFloatArray(); fitAgain183()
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
                            if (p.kind.idDocument || p.kind == ScanKind.BUSINESS) CropGeometry.expand(edges, 1.04f)
                            else wholeStripe176(p.file, if (p.kind == ScanKind.DOCUMENT) mendCorner178(p.file, edges) else edges, p.kind, p.filter)
                        }
                    }
                    if (d == null) App.toast(App.str(R.string.scan_no_edges)) else {
                        proportional = false; applyCrop(d); found186 = q.toFloatArray(); fitAgain183()
                    }
                } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                catch (failure: Exception) { App.fail(failure) }
                finally { detectingEdges = false }
            }
        }
        }
        val ready = shapeBmp != null && !detectingEdges
        show(Crop182(ready, !detectingEdges, more, !proportional, proportional, straighten, zoomTool, tilt,
            onTilt = { v -> tilt = v; if (shapeBmp != null) tiltBase?.let { displayCrop(CropGeometry.rotate(it, v, shapeBmp.width, shapeBmp.height)) } }, onTiltDone = { tiltBase?.let(::recordCrop); fitAgain183() },
            // a shape is chosen: the page is seen again at once; Straighten and Zoom need the panel, so it stays
            onFree = { proportional = false; hideMore() }, onRatio = { proportional = true; hideMore() }, onShape = { shape(it); hideMore() },
            onStraighten = { straighten = !straighten; zoomTool = false; tilt = 0f; tiltBase = q.toFloatArray() }, onZoom = { zoomTool = !zoomTool; straighten = false },
            onCancel = onCancel, onFind = { findEdges() }, onWhole = { hideMore(); applyCrop(Perspective.FULL); fitAgain183() }, onMore = { if (more) hideMore() else more = true }, onDone = { val now = q.toFloatArray(); onDone(now, own186(p, now, found186)) }))
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalSignum provides io.github.karlagathon.signumpdf.ui.theme.DarkTokens) {
        val fit = io.github.karlagathon.signumpdf.ui.components.fit157()
        // 1.6.1: a tablet lying down as well: the page over the whole height, everything else at the right
        val beside = fit.low || (fit.tablet && fit.lying)
        Column(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing).testTag("scan_crop")) {
            if (!beside) CropTop183(onCancel, steps)
            controls { a ->
                if (beside) Row(Modifier.weight(1f).fillMaxWidth()) {
                    Column(Modifier.fillMaxHeight().padding(start = 4.dp, top = 4.dp)) { CropCross183(onCancel); steps() }
                    picture(Modifier.weight(1f).fillMaxHeight())
                    if (more) CropTools182(a, true)
                    CropBar182(a, true)
                } else {
                    picture(Modifier.weight(1f).fillMaxWidth())
                    if (more) CropTools182(a, false)
                    CropBar182(a, false)
                }
            }
        }
    }
}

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
