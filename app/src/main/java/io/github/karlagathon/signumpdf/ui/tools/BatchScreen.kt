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

private enum class BatchOp(val label: Int, val suffix: String) {
    COMPRESS(R.string.compress, "compressed"), PROTECT(R.string.t_protect, "protected"), OCR(R.string.t_ocr, "ocr"),
    PAGE_NUMBERS(R.string.t_page_numbers, "numbered"), WATERMARK(R.string.watermark, "watermark"), SANITIZE(R.string.t_sanitize, "clean"),
}

/** Batch processing: one action over many PDFs; each file is processed on its own, errors are listed per file. */
@Composable
fun BatchScreen(initial: List<Uri>) {
    val c = LocalSignum.current
    val files = remember { mutableStateListOf<Pair<String, File>>() }
    var op by remember { mutableStateOf(BatchOp.COMPRESS) }
    var pw by remember { mutableStateOf("") }
    var wm by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Batch.Result>?>(null) }
    LaunchedEffect(initial) {
        if (initial.isNotEmpty() && files.isEmpty()) App.launchBusy(App.str(R.string.loading)) { initial.forEach { u -> runCatching { copyTemp(u, "batch") }.onSuccess { (f, n) -> files += n to f } } }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { list ->
        if (list.isNotEmpty()) App.launchBusy(App.str(R.string.loading)) { list.forEach { u -> runCatching { copyTemp(u, "batch") }.onSuccess { (f, n) -> files += n to f } } }
    }
    val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { t ->
        t ?: return@rememberLauncherForActivityResult
        val items = files.map { Batch.Item(it.first, it.second) }
        val chosen = op; val pass = pw; val text = wm
        App.launchBusy(App.str(R.string.batch_running)) {
            val outDir = File(App.appCtx.cacheDir, "tmp/batch_${System.nanoTime()}")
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
            outDir.deleteRecursively()
            results = written
        }
    }

    ScreenColumn {
        SignumTopBar(stringResource(R.string.batch_title), onBack = { App.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Spacer(Modifier.height(10.dp))
            SButton(stringResource(R.string.add_pdfs), { pick.launch(arrayOf("application/pdf")) }, Modifier.fillMaxWidth())
            files.forEachIndexed { i, (n, _) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}. $n", color = c.text, maxLines = 1, modifier = Modifier.weight(1f))
                    SButton("✕", { files.removeAt(i); results = null }, outlined = false)
                }
                HorizontalDivider(color = c.separator)
            }
            SectionTitle(stringResource(R.string.batch_action))
            BatchOp.entries.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { o -> SButton(stringResource(o.label), { op = o }, Modifier.weight(1f).padding(vertical = 3.dp), selected = op == o) }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            when (op) {
                BatchOp.PROTECT -> STextField(pw, { pw = it }, stringResource(R.string.password), password = true)
                BatchOp.WATERMARK -> STextField(wm, { wm = it }, stringResource(R.string.text))
                else -> Unit
            }
            Hint(stringResource(R.string.batch_hint))
            SButton(stringResource(R.string.batch_start, files.size), { results = null; tree.launch(null) }, Modifier.fillMaxWidth(),
                enabled = files.isNotEmpty() && (op != BatchOp.PROTECT || pw.length >= 4) && (op != BatchOp.WATERMARK || wm.isNotBlank()), outlined = false)
            results?.let { r ->
                SectionTitle(stringResource(R.string.batch_result, r.count { it.ok }, r.size))
                r.forEach { x ->
                    Text((if (x.ok) "✓ " else "✗ ") + x.name, color = if (x.ok) c.text else c.error)
                    if (!x.ok) Text(if (x.error == "password") stringResource(R.string.protected_file) else (x.error ?: ""), color = c.muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Suppress("unused") private fun human(f: File) = FileIO.human(f.length())
