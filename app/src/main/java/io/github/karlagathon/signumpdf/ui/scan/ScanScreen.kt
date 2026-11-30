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

/** One scanned page: original photo stays untouched; edits are applied only when the PDF is made. */
data class ScanPage(val file: File, val rotation: Int = 0, val crop: FloatArray = floatArrayOf(0f, 0f, 1f, 1f), val gray: Boolean = false)

private fun processed(p: ScanPage, maxSide: Int): Bitmap? {
    val src = PdfTools.loadBitmapOriented(p.file.absolutePath, maxSide) ?: return null
    val l = (p.crop[0] * src.width).toInt().coerceIn(0, src.width - 1); val t = (p.crop[1] * src.height).toInt().coerceIn(0, src.height - 1)
    val r = (p.crop[2] * src.width).toInt().coerceIn(l + 1, src.width); val b = (p.crop[3] * src.height).toInt().coerceIn(t + 1, src.height)
    var bmp = Bitmap.createBitmap(src, l, t, r - l, b - t)
    if (p.rotation != 0) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(p.rotation.toFloat()) }, true)
    if (p.gray) {
        val out = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
        val cm = ColorMatrix().apply { setSaturation(0f) }
        // mild contrast boost for paper documents
        val contrast = 1.25f; val shift = (-0.5f * contrast + 0.5f) * 255f
        cm.postConcat(ColorMatrix(floatArrayOf(contrast, 0f, 0f, 0f, shift, 0f, contrast, 0f, 0f, shift, 0f, 0f, contrast, 0f, shift, 0f, 0f, 0f, 1f, 0f)))
        android.graphics.Canvas(out).drawBitmap(bmp, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(cm) })
        bmp = out
    }
    return bmp
}

@Composable
fun ScanScreen() {
    val c = LocalSignum.current
    val ctx = App.appCtx
    val pages = remember { mutableStateListOf<ScanPage>() }
    var pendingShot by remember { mutableStateOf<File?>(null) }
    var cropIndex by remember { mutableStateOf<Int?>(null) }
    var ocrAfter by remember { mutableStateOf(false) }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = pendingShot; pendingShot = null
        if (ok && f != null && f.length() > 0) pages += ScanPage(f) else f?.delete()
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { list ->
        App.launchBusy(App.str(R.string.loading)) {
            list.forEach { u: Uri ->
                val f = File(ctx.cacheDir, "camera/g_${System.nanoTime()}.jpg").apply { parentFile?.mkdirs() }
                withContext(Dispatchers.IO) { FileIO.copyToFile(ctx, u, f, 40L shl 20) }
                pages += ScanPage(f)
            }
        }
    }
    fun shoot() {
        val f = File(ctx.cacheDir, "camera/scan_${System.nanoTime()}.jpg").apply { parentFile?.mkdirs() }
        pendingShot = f
        runCatching { takePicture.launch(FileIO.shareUri(ctx, f)) }.onFailure { App.toast(App.str(R.string.no_camera_app)) }
    }

    ScreenColumn {
        SignumTopBar(stringResource(R.string.t_scan), onBack = { App.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SButton(stringResource(R.string.camera), { shoot() }, Modifier.weight(1f), icon = Icons.Outlined.CameraAlt)
                SButton(stringResource(R.string.gallery), { gallery.launch("image/*") }, Modifier.weight(1f), icon = Icons.Outlined.PhotoLibrary)
            }
            Hint(stringResource(R.string.scan_hint))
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
                        SwitchRow(stringResource(R.string.gray_contrast), null, p.gray) { pages[i] = p.copy(gray = it) }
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
                                val bmp = processed(p, 3000) ?: error("image")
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
    val crop = remember { mutableStateListOf(*p.crop.toTypedArray()) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    SignumDialog(stringResource(R.string.crop), onCancel, stringResource(R.string.apply), { onDone(crop.toFloatArray()) },
        extraLabel = stringResource(R.string.reset), onExtra = { crop[0] = 0f; crop[1] = 0f; crop[2] = 1f; crop[3] = 1f }) {
        val b = bmp
        if (b == null) Text(stringResource(R.string.loading), color = c.text2) else {
            Box(Modifier.fillMaxWidth().aspectRatio(b.width.toFloat() / b.height).onSizeChanged { box = it }) {
                Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                if (box.width > 0) {
                    val l = crop[0] * box.width; val t = crop[1] * box.height; val r = crop[2] * box.width; val bt = crop[3] * box.height
                    Box(Modifier.offset { IntOffset(l.roundToInt(), t.roundToInt()) }.size(with(density) { (r - l).toDp() }, with(density) { (bt - t).toDp() }).border(2.dp, c.handle))
                    listOf(0 to 1, 2 to 3, 2 to 1, 0 to 3).forEach { (xi, yi) ->
                        val x = crop[xi] * box.width; val y = crop[yi] * box.height
                        Box(
                            Modifier.offset { IntOffset((x - with(density) { 16.dp.toPx() }).roundToInt(), (y - with(density) { 16.dp.toPx() }).roundToInt()) }
                                .size(32.dp).background(c.handle.copy(alpha = 0.85f), CircleShape)
                                .pointerInput(xi, yi) {
                                    detectDragGestures { ch, d ->
                                        ch.consume()
                                        val nx = (crop[xi] + d.x / box.width).coerceIn(0f, 1f); val ny = (crop[yi] + d.y / box.height).coerceIn(0f, 1f)
                                        if (xi == 0 && nx < crop[2] - 0.05f || xi == 2 && nx > crop[0] + 0.05f) crop[xi] = nx
                                        if (yi == 1 && ny < crop[3] - 0.05f || yi == 3 && ny > crop[1] + 0.05f) crop[yi] = ny
                                    }
                                }
                        )
                    }
                }
            }
            Hint(stringResource(R.string.crop_hint))
        }
    }
}
