package io.github.karlagathon.signumpdf.ui.tools

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BrandingWatermark
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.ui.components.V2
import io.github.karlagathon.signumpdf.ui.components.V2Action
import io.github.karlagathon.signumpdf.ui.components.V2ActionRow
import io.github.karlagathon.signumpdf.ui.components.V2Card
import io.github.karlagathon.signumpdf.ui.components.V2Go
import io.github.karlagathon.signumpdf.ui.components.V2Note
import io.github.karlagathon.signumpdf.ui.components.V2Step
import io.github.karlagathon.signumpdf.ui.components.V2Tile
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.ocr.OcrEngine
import io.github.karlagathon.signumpdf.pdf.Batch
import io.github.karlagathon.signumpdf.pdf.CompressLevel
import io.github.karlagathon.signumpdf.pdf.OcrLine
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfExtra
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.ScreenColumn
import io.github.karlagathon.signumpdf.ui.components.SectionTitle
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

private enum class BatchOp(val label: Int, val suffix: String, val desc: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    COMPRESS(R.string.compress, "compressed", R.string.b2_d_compress, androidx.compose.material.icons.Icons.Outlined.Compress),
    PROTECT(R.string.t_protect, "protected", R.string.b2_d_protect, androidx.compose.material.icons.Icons.Outlined.Lock),
    OCR(R.string.t_ocr, "ocr", R.string.b2_d_ocr, androidx.compose.material.icons.Icons.Outlined.TextFields),
    PAGE_NUMBERS(R.string.t_page_numbers, "numbered", R.string.b2_d_numbers, androidx.compose.material.icons.Icons.Outlined.FormatListNumbered),
    WATERMARK(R.string.watermark, "watermark", R.string.b2_d_watermark, androidx.compose.material.icons.Icons.Outlined.BrandingWatermark),
    SANITIZE(R.string.t_sanitize, "clean", R.string.b2_d_clean, androidx.compose.material.icons.Icons.Outlined.CleaningServices),
}

/** Batch processing: one action over many PDFs; each file is processed on its own, errors are listed per file. */
@Composable
fun BatchScreen(initial: List<Uri>, preset: String? = null) {
    val c = LocalSignum.current
    val files = remember { mutableStateListOf<Pair<String, File>>() }
    // 1.4.6 item 10: Files › Obradi opens with the action the user already chose
    var op by remember { mutableStateOf(BatchOp.entries.firstOrNull { it.name == preset } ?: BatchOp.COMPRESS) }
    var pw by remember { mutableStateOf("") }
    var wm by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Batch.Result>?>(null) }
    var lastTree by remember { mutableStateOf<Uri?>(null) }
    var only by remember { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(initial) {
        if (initial.isNotEmpty() && files.isEmpty()) App.launchBusy(App.str(R.string.loading)) { initial.forEach { u -> runCatching { copyTemp(u, "batch") }.onSuccess { (f, n) -> files += n to f } } }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { list ->
        if (list.isNotEmpty()) App.launchBusy(App.str(R.string.loading)) { list.forEach { u -> runCatching { copyTemp(u, "batch") }.onSuccess { (f, n) -> files += n to f } } }
    }
    val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { t ->
        t ?: return@rememberLauncherForActivityResult
        lastTree = t
        val keep = only; only = null
        val items = files.filter { keep == null || it.first in keep }.map { Batch.Item(it.first, it.second) }
        val earlier = results?.filter { r -> keep != null && r.ok && r.name !in keep }.orEmpty()
        val chosen = op; val pass = pw; val text = wm
        App.launchBusy(App.str(R.string.batch_running)) {
            val outDir = File(App.appCtx.cacheDir, "share/batch_done").also { if (keep == null) it.deleteRecursively() }
            val res = Batch.run(items, outDir, chosen.suffix, progress = { i, n, name ->
                App.busy = App.busy?.copy(text = App.str(R.string.batch_file, i + 1, n, name), fraction = i.toFloat() / n)
            }) { src, out ->
                withContext(Dispatchers.IO) {
                    if (PdfEngine.info(src).encrypted) throw io.github.karlagathon.signumpdf.data.ProtectionUnavailable()
                    when (chosen) {
                        BatchOp.COMPRESS -> PdfTools.compress(src, out, CompressLevel.BALANCED).let { if (out.length() >= src.length()) src.copyTo(out, true) }
                        BatchOp.PROTECT -> PdfTools.protect(src, out, pass, "", true, true, false)
                        BatchOp.PAGE_NUMBERS -> PdfExtra.addPageNumbers(src, out, 1, 4, pageWord = App.str(R.string.pn_page), ofWord = App.str(R.string.pn_of))
                        BatchOp.WATERMARK -> PdfTools.watermark(src, out, text, 0.25f, 54f, 45f, null)
                        BatchOp.SANITIZE -> PdfExtra.sanitize(src, out)
                        BatchOp.OCR -> {
                            val geoms = PdfEngine.geoms(src)
                            val lines = HashMap<Int, List<OcrLine>>()
                            PageRenderer(src).use { r ->
                                geoms.forEachIndexed { p, g ->
                                    if (PdfEngine.scanPage(src, p).hasText) return@forEachIndexed
                                    val k = 2200f / max(g.width, g.height)
                                    val bmp = r.renderBlocking(p, (g.width * k).roundToInt(), (g.height * k).roundToInt(), print = true) ?: return@forEachIndexed
                                    lines[p] = OcrEngine.recognize(bmp, 1f / k).lines; bmp.recycle()
                                }
                            }
                            if (lines.values.all { it.isEmpty() }) src.copyTo(out, true) else PdfTools.addOcrLayer(src, out, lines)
                        }
                    }
                }
            }
            // write the good ones into the chosen folder
            val written = res.map { r ->
                if (r.out == null) r
                else withContext(Dispatchers.IO) { if (writeIntoTree(t, r.out.name, r.out)) r else r.copy(out = null, error = App.str(R.string.err_io)) }
            }
            results = earlier + written
        }
    }

    // 1.4.0 item 22 (owner: "confusing"): three numbered steps, actions as cards with a short explanation,
    // a result list with sizes and the reason for every failure
    ScreenColumn {
        SignumTopBar(stringResource(R.string.batch_title), onBack = { App.back() })
        // 1.4.6 item 10: the scroll area ends above Android's navigation bar (content no longer runs under it)
        Column(Modifier.weight(1f).windowInsetsPadding(WindowInsets.navigationBars).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin)) {
            val r = results
            if (r != null) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    V2Tile(stringResource(R.string.b2_done_n, r.count { it.ok }), null, false, Modifier.weight(1f), tint = V2.Gold) {}
                    V2Tile(stringResource(R.string.b2_failed_n, r.count { !it.ok }), null, false, Modifier.weight(1f), tint = V2.Gold) {}
                }
                r.forEach { x ->
                    val before = files.firstOrNull { it.first == x.name }?.second?.length() ?: 0L
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(c.surface).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (x.ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline, null, tint = if (x.ok) V2.Green else V2.Red)
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(x.name, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (x.ok) Text(FileIO.human(before) + " → " + FileIO.human(x.out?.length() ?: 0L), color = c.text2, fontSize = 12.sp)
                            else Text(if (x.error == "password") stringResource(R.string.protected_file) else (x.error ?: ""), color = V2.Red, fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (r.any { !it.ok }) io.github.karlagathon.signumpdf.ui.home.GoldAction145(Icons.Outlined.Refresh, stringResource(R.string.b2_retry), false, Modifier.weight(1f)) {
                        only = r.filter { !it.ok }.map { it.name }.toSet(); tree.launch(lastTree)
                    }
                    if (r.any { it.ok }) io.github.karlagathon.signumpdf.ui.home.GoldAction145(Icons.Outlined.Share, stringResource(R.string.b2_share_all), true, Modifier.weight(1f)) {
                        runCatching {
                            val uris = ArrayList(r.mapNotNull { it.out }.map { FileIO.shareUri(App.appCtx, it) })
                            App.appCtx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE)
                                .setType("application/pdf").putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, uris)
                                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                    io.github.karlagathon.signumpdf.ui.home.GoldAction145(Icons.Outlined.Add, stringResource(R.string.batch_title), false, Modifier.weight(1f)) { results = null }
                }
                Spacer(Modifier.height(24.dp))
                return@Column
            }
            V2Step(1, stringResource(R.string.b2_step1), files.size.toString())
            files.forEachIndexed { i, (n, f) ->
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(14.dp)).background(c.surface).padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.PictureAsPdf, null, tint = V2.Red)
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(n, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(FileIO.human(f.length()), color = c.muted, fontSize = 12.sp)
                    }
                    IconButton(onClick = { files.removeAt(i) }) { Icon(Icons.Outlined.Close, stringResource(R.string.remove), tint = c.text2) }
                }
            }
            SButton(stringResource(R.string.add_pdfs), { pick.launch(arrayOf("application/pdf")) }, Modifier.fillMaxWidth(), icon = Icons.Outlined.Add)
            V2Step(2, stringResource(R.string.b2_step2))
            BatchOp.entries.forEach { o ->
                V2Card(o.icon, stringResource(o.label), stringResource(o.desc), V2.Gold, op == o, Modifier.padding(bottom = 8.dp)) { op = o }
            }
            when (op) {
                BatchOp.PROTECT -> STextField(pw, { pw = it }, stringResource(R.string.password), password = true)
                BatchOp.WATERMARK -> STextField(wm, { wm = it }, stringResource(R.string.text))
                else -> Unit
            }
            V2Step(3, stringResource(R.string.b2_step3))
            V2Note(stringResource(R.string.b2_folder_note), Icons.Outlined.FolderOpen)
            Spacer(Modifier.height(14.dp))
            V2Go(stringResource(R.string.b2_go, stringResource(op.label), files.size), op.icon,
                enabled = files.isNotEmpty() && (op != BatchOp.PROTECT || pw.length >= 4) && (op != BatchOp.WATERMARK || wm.isNotBlank())) {
                results = null; only = null; tree.launch(null)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Suppress("unused") private fun human(f: File) = FileIO.human(f.length())
