package io.github.karlagathon.signumpdf.ui.tools

import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NoteAdd
import io.github.karlagathon.signumpdf.ui.components.goldTopLine
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.CropFree
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.IconButton
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Image
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.background
import io.github.karlagathon.signumpdf.office.ConversionReport
import io.github.karlagathon.signumpdf.office.OfficeConvert
import io.github.karlagathon.signumpdf.office.PdfToOffice

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.asImageBitmap
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.StartAction
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.ScreenColumn
import io.github.karlagathon.signumpdf.ui.components.SectionTitle
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.math.roundToInt

private class Direction(val title: Int, val available: Boolean, val note: Int, val run: () -> Unit)

@Composable
fun ConvertScreen() {
    val c = LocalSignum.current
    var htmlUri by remember { mutableStateOf<Uri?>(null) }
    var info by remember { mutableStateOf<Int?>(null) }
    var pdfImg by remember { mutableStateOf<Pair<File, String>?>(null) }
    var pendingOut by remember { mutableStateOf<File?>(null) }

    val saveZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { u ->
        val f = pendingOut; pendingOut = null
        if (u != null && f != null) App.launchBusy(App.str(R.string.saving)) { withContext(Dispatchers.IO) { FileIO.writeToUri(App.appCtx, f, u); f.delete() }; App.toast(App.str(R.string.saved)) }
    }
    val saveTxt = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { u ->
        val f = pendingOut; pendingOut = null
        if (u != null && f != null) App.launchBusy(App.str(R.string.saving)) { withContext(Dispatchers.IO) { FileIO.writeToUri(App.appCtx, f, u); f.delete() }; App.toast(App.str(R.string.saved)) }
    }
    val pickTxt = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u ?: return@rememberLauncherForActivityResult
        App.launchBusy(App.str(R.string.converting)) {
            val (f, name) = copyTemp(u)
            if (f.length() > 8L shl 20) { App.toast(App.str(R.string.err_too_large)); return@launchBusy }
            val out = File(App.appCtx.cacheDir, "tmp/txt_${System.nanoTime()}.pdf")
            withContext(Dispatchers.IO) { PdfTools.textToPdf(f.readText(Charsets.UTF_8), out); f.delete() }
            App.openFile(out, FileIO.baseName(name) + ".pdf") { App.go(Screen.Workspace(it.id, WsMode.VIEW)) }
        }
    }
    val pickHtml = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> htmlUri = u }
    val pickPdfTxt = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u ?: return@rememberLauncherForActivityResult
        App.launchBusy(App.str(R.string.converting)) {
            val (f, name) = copyTemp(u)
            if (withContext(Dispatchers.IO) { (PdfEngine.needsPassword(f) || PdfEngine.info(f).canCopy.not()) }) { App.toast(App.str(R.string.unlock_first)); return@launchBusy }
            val out = File(App.appCtx.cacheDir, "tmp/text_${System.nanoTime()}.txt")
            withContext(Dispatchers.IO) { out.writeText(PdfTools.extractText(f), Charsets.UTF_8); f.delete() }
            pendingOut = out; saveTxt.launch(FileIO.baseName(name) + ".txt")
        }
    }
    val pickPdfImg = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u ?: return@rememberLauncherForActivityResult
        App.launchBusy(App.str(R.string.loading)) {
            val p = copyTemp(u)
            if (withContext(Dispatchers.IO) { (PdfEngine.needsPassword(p.first) || PdfEngine.info(p.first).canCopy.not()) }) { App.toast(App.str(R.string.unlock_first)); return@launchBusy }
            pdfImg = p
        }
    }
    val saveDocx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(OFFICE_MIMES[0])) { u ->
        val f = pendingOut; pendingOut = null
        if (u != null && f != null) App.launchBusy(App.str(R.string.saving)) { withContext(Dispatchers.IO) { FileIO.writeToUri(App.appCtx, f, u); f.delete() }; App.toast(App.str(R.string.saved)) }
    }
    val saveXlsx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(OFFICE_MIMES[1])) { u ->
        val f = pendingOut; pendingOut = null
        if (u != null && f != null) App.launchBusy(App.str(R.string.saving)) { withContext(Dispatchers.IO) { FileIO.writeToUri(App.appCtx, f, u); f.delete() }; App.toast(App.str(R.string.saved)) }
    }
    val pickOffice = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u ?: return@rememberLauncherForActivityResult
        App.launchBusy(App.str(R.string.converting)) {
            val (f, name) = copyTemp(u)
            val out = File(App.appCtx.cacheDir, "tmp/office_${System.nanoTime()}.pdf")
            val res = withContext(Dispatchers.IO) { runCatching { OfficeConvert.toPdf(f, out) }.also { f.delete() } }
            val rep = res.getOrElse { e ->
                out.delete()
                App.info = App.str(if (e.message == "legacy") R.string.cv_legacy_office else if (e.message == "unknown") R.string.cv_unknown_office else R.string.err_convert)
                return@launchBusy
            }
            App.openFile(out, FileIO.baseName(name) + ".pdf") { App.go(Screen.Workspace(it.id, WsMode.VIEW)) }
            App.info = officeReport(rep)
        }
    }
    fun pdfToOffice(xlsx: Boolean): (Uri?) -> Unit = { u: Uri? ->
        if (u != null) App.launchBusy(App.str(R.string.converting)) {
            val (f, name) = copyTemp(u)
            if (withContext(Dispatchers.IO) { (PdfEngine.needsPassword(f) || PdfEngine.info(f).canCopy.not()) }) { f.delete(); App.toast(App.str(R.string.unlock_first)); return@launchBusy }
            val out = File(App.appCtx.cacheDir, "tmp/recon_${System.nanoTime()}." + if (xlsx) "xlsx" else "docx")
            val r = withContext(Dispatchers.IO) { runCatching { if (xlsx) PdfToOffice.toXlsx(f, out) else PdfToOffice.toDocx(f, out) }.also { f.delete() } }
                .getOrElse { out.delete(); App.info = App.str(R.string.err_convert); return@launchBusy }
            App.info = (if (xlsx) App.str(R.string.cv_xlsx_done, r.paragraphs, r.pages) else App.str(R.string.cv_recon_done, r.paragraphs, r.images, r.pages)) +
                (if (r.emptyPages > 0) "\n" + App.str(R.string.cv_recon_empty, r.emptyPages) else "")
            pendingOut = out
            if (xlsx) saveXlsx.launch(FileIO.baseName(name) + ".xlsx") else saveDocx.launch(FileIO.baseName(name) + ".docx")
        }
    }
    val pickPdfDocx = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), pdfToOffice(false))
    val pickPdfXlsx = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), pdfToOffice(true))
    val pickScanned = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u?.let { App.openDocument(it) { s -> App.go(Screen.Workspace(s.id, WsMode.VIEW, StartAction.OCR)) } }
    }

    val directions = listOf(
        R.string.g_to_pdf to listOf(
            Direction(R.string.cv_images_pdf, true, R.string.cv_images_pdf_note) { App.go(Screen.ImagesToPdf(emptyList())) },
            Direction(R.string.cv_txt_pdf, true, R.string.cv_txt_pdf_note) { pickTxt.launch(arrayOf("text/plain")) },
            Direction(R.string.cv_html_pdf, true, R.string.cv_html_pdf_note) { pickHtml.launch(arrayOf("text/html")) },
            Direction(R.string.cv_scan_searchable, true, R.string.cv_scan_searchable_note) { pickScanned.launch(arrayOf("application/pdf")) },
            Direction(R.string.cv_docx_pdf, true, R.string.cv_office_to_pdf_note) { pickOffice.launch(OFFICE_PICK) },
            Direction(R.string.cv_xlsx_pdf, true, R.string.cv_office_to_pdf_note) { pickOffice.launch(OFFICE_PICK) },
            Direction(R.string.cv_pptx_pdf, true, R.string.cv_office_to_pdf_note) { pickOffice.launch(OFFICE_PICK) },
        ),
        R.string.g_from_pdf to listOf(
            Direction(R.string.cv_pdf_images, true, R.string.cv_pdf_images_note) { pickPdfImg.launch(arrayOf("application/pdf")) },
            Direction(R.string.cv_pdf_txt, true, R.string.cv_pdf_txt_note) { pickPdfTxt.launch(arrayOf("application/pdf")) },
            Direction(R.string.cv_pdf_docx, true, R.string.cv_pdf_docx_note) { pickPdfDocx.launch(arrayOf("application/pdf")) },
            Direction(R.string.cv_pdf_xlsx, true, R.string.cv_pdf_xlsx_note) { pickPdfXlsx.launch(arrayOf("application/pdf")) },
        ),
    )

    ScreenColumn {
        SignumTopBar(stringResource(R.string.t_convert), onBack = { App.back() })
        val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 350 ||
            androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f
        Column(Modifier.weight(1f).windowInsetsPadding(WindowInsets.navigationBars).verticalScroll(rememberScrollState())
            .padding(horizontal = Dims.margin, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            directions.forEach { (g, list) ->
                SectionTitle(stringResource(g))
                val columns = if (compact) 1 else 2
                list.chunked(columns).forEach { line ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        line.forEach { d ->
                            // 1.4.0 (owner: "not modern"): each direction shows its formats as colour badges, e.g. JPG → PDF
                                                    val pdf = "PDF" to androidx.compose.ui.graphics.Color(0xFFE5484D)
                            val other = when (d.title) {
                                R.string.cv_images_pdf, R.string.cv_pdf_images -> "JPG" to androidx.compose.ui.graphics.Color(0xFFA855F7)
                                R.string.cv_txt_pdf, R.string.cv_pdf_txt -> "TXT" to androidx.compose.ui.graphics.Color(0xFF9CA3AF)
                                R.string.cv_html_pdf -> "WEB" to androidx.compose.ui.graphics.Color(0xFF14B8A6)
                                R.string.cv_scan_searchable -> "OCR" to androidx.compose.ui.graphics.Color(0xFF3B82F6)
                                R.string.cv_xlsx_pdf, R.string.cv_pdf_xlsx -> "XLS" to androidx.compose.ui.graphics.Color(0xFF22A06B)
                                R.string.cv_pptx_pdf -> "PPT" to androidx.compose.ui.graphics.Color(0xFFF97316)
                                else -> "DOC" to androidx.compose.ui.graphics.Color(0xFF2563EB)
                            }
                            val toPdf = d.title in setOf(R.string.cv_images_pdf, R.string.cv_txt_pdf, R.string.cv_html_pdf, R.string.cv_scan_searchable,
                                R.string.cv_docx_pdf, R.string.cv_xlsx_pdf, R.string.cv_pptx_pdf)
                            val (from, to) = if (toPdf) other to pdf else pdf to other
                            Column(Modifier.weight(1f).fillMaxHeight().heightIn(min = 104.dp)
                                .clip(RoundedCornerShape(18.dp)).background(c.surface).border(1.dp, c.cardOutline, RoundedCornerShape(18.dp))
                                .clickable(enabled = d.available, role = Role.Button, onClick = d.run).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    listOf(from, to).forEachIndexed { k, (label, col) ->
                                        if (k == 1) Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = c.muted, modifier = Modifier.padding(horizontal = 6.dp).size(18.dp))
                                        Box(Modifier.size(width = 46.dp, height = 40.dp).clip(RoundedCornerShape(10.dp)).background(col), contentAlignment = Alignment.Center) {
                                            Text(label, color = androidx.compose.ui.graphics.Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1)
                                        }
                                    }
                                }
                                Text(stringResource(d.title), color = c.text, style = MaterialTheme.typography.titleSmall)
                                Text(stringResource(d.note), color = c.muted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (line.size < columns) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Text(stringResource(R.string.cv_office_to_pdf_detail), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp))
            Text(stringResource(R.string.cv_pdf_office_detail), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(24.dp))
        }
    }

    info?.let { SignumDialog(stringResource(R.string.not_available), { info = null }, dismissLabel = stringResource(R.string.close)) { Text(stringResource(it), color = c.text) } }
    htmlUri?.let { HtmlPrintDialog(it) { htmlUri = null } }
    pdfImg?.let { (file, name) ->
        var png by remember { mutableStateOf(true) }
        var dpi by remember { mutableIntStateOf(150) }
        var range by remember { mutableStateOf("") }
        SignumDialog(stringResource(R.string.cv_pdf_images), { pdfImg = null; file.delete() }, stringResource(R.string.start), {
            pdfImg = null
            App.launchBusy(App.str(R.string.converting)) {
                val out = File(App.appCtx.cacheDir, "tmp/img_${System.nanoTime()}.zip")
                val ok = withContext(Dispatchers.IO) {
                    val geoms = PdfEngine.geoms(file)
                    val pages = if (range.isBlank()) geoms.indices.toList() else PdfTools.parseRanges(range, geoms.size)?.flatten()?.distinct() ?: return@withContext false
                    PageRenderer(file).use { r ->
                        PdfTools.renderPagesToZip(file, out, pages, png, dpi) { p, d ->
                            val g = geoms[p]; val k = d / 72f
                            val b = r.renderBlocking(p, (g.width * k).roundToInt(), (g.height * k).roundToInt(), print = true)
                            if (!png && b != null) android.graphics.Bitmap.createBitmap(b.width, b.height, android.graphics.Bitmap.Config.RGB_565).also {
                                android.graphics.Canvas(it).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(b, 0f, 0f, null) }
                            } else b
                        }
                    }
                    file.delete(); true
                }
                if (!ok) { App.toast(App.str(R.string.bad_range)); return@launchBusy }
                pendingOut = out; saveZip.launch(FileIO.baseName(name) + "-pages.zip")
            }
        }) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SButton("PNG", { png = true }, selected = png); SButton("JPEG", { png = false }, selected = !png)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(96, 150, 300).forEach { v -> SButton("$v dpi", { dpi = v }, selected = dpi == v) }
            }
            STextField(range, { range = it }, stringResource(R.string.pages_range_optional))
            Hint(stringResource(if (png) R.string.png_note else R.string.jpeg_note))
        }
    }
}

/** HTML -> PDF through Android's print system ("Save as PDF"), with scripts and network loads disabled. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun HtmlPrintDialog(uri: Uri, close: () -> Unit) {
    var web by remember { mutableStateOf<WebView?>(null) }
    var ready by remember { mutableStateOf(false) }
    SignumDialog(stringResource(R.string.cv_html_pdf), close, stringResource(R.string.t_print), {
        val w = web ?: return@SignumDialog
        val pm = App.activity?.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return@SignumDialog
        pm.print("HTML", w.createPrintDocumentAdapter("HTML"), PrintAttributes.Builder().build())
        close()
    }, confirmEnabled = ready) {
        Hint(stringResource(R.string.cv_html_hint))
        AndroidView(factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = true
                settings.blockNetworkLoads = true
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                        val s = request.url.scheme
                        return if (s == "http" || s == "https") WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0))) else null
                    }
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
                    override fun onPageFinished(view: WebView, url: String?) { ready = true }
                }
                val html = runCatching { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().take(8 shl 20).toByteArray().toString(Charsets.UTF_8) } }.getOrDefault("")
                loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
                web = this
            }
        }, modifier = Modifier.fillMaxWidth().height(320.dp))
    }
}

@Composable
fun CreateScreen() {
    val c = LocalSignum.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // beta.28 (owner 15.12.2026 "not intuitive", mockup "Napravi PDF"): first WHAT is made (four tiles), then only
    // what that needs
    var source by remember { mutableIntStateOf(0) }   // 0 blank, 3 text (1 images and 2 scan open their own screen)
    var sizeIdx by remember { mutableIntStateOf(0) }
    var landscape by remember { mutableStateOf(false) }
    var pages by remember { mutableIntStateOf(1) }
    var text by remember { mutableStateOf("") }
    var fontSize by remember { mutableIntStateOf(12) }
    val sizes = listOf("A4" to PDRectangle.A4, "A5" to PDRectangle.A5, "Letter" to PDRectangle.LETTER, "Legal" to PDRectangle.LEGAL)
    val gold = Color(0xFFC7AA72)
    ScreenColumn {
        SignumTopBar(stringResource(R.string.t_create), onBack = { App.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Spacer(Modifier.height(8.dp))
            data class Src(val icon: androidx.compose.ui.graphics.vector.ImageVector, val title: Int, val sub: Int, val a: Color, val b: Color, val go: () -> Unit)
            val sources = listOf(
                Src(Icons.Outlined.NoteAdd, R.string.blank_pdf, R.string.cr_blank_sub, Color(0xFFC9A464), Color(0xFF8E6E33)) { source = 0 },
                Src(Icons.Outlined.Image, R.string.from_images, R.string.cr_images_sub, Color(0xFFA855F7), Color(0xFF6D28D9)) { App.go(Screen.ImagesToPdf(emptyList())) },
                Src(Icons.Outlined.DocumentScanner, R.string.t_scan, R.string.cr_scan_sub, Color(0xFF22C55E), Color(0xFF15803D)) { App.go(Screen.Scan) },
                Src(Icons.Outlined.TextFields, R.string.from_text, R.string.cr_text_sub, Color(0xFF3B82F6), Color(0xFF1E40AF)) { source = 3 },
            )
            sources.chunked(2).forEachIndexed { row, pair ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEachIndexed { k, src ->
                        val on = source == row * 2 + k
                        Column(Modifier.weight(1f).heightIn(min = 120.dp).clip(RoundedCornerShape(18.dp))
                            .background(if (on) gold.copy(alpha = .10f) else c.surface)
                            .border(if (on) 1.5.dp else 1.dp, if (on) gold else c.cardOutline, RoundedCornerShape(18.dp))
                            .clickable(role = Role.Button, onClick = src.go).testTag("create_src_${row * 2 + k}").padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(src.a, src.b))),
                                contentAlignment = Alignment.Center) { Icon(src.icon, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
                            Text(stringResource(src.title), color = c.text, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                            Text(stringResource(src.sub), color = c.text2, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            @Composable fun paperRow() {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                    sizes.forEachIndexed { i, (name, _) ->
                        val on = sizeIdx == i
                        val (sw, sh) = when (i) { 1 -> 15 to 21; 2 -> 22 to 28; 3 -> 22 to 36; else -> 21 to 30 }
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (on) gold.copy(alpha = .10f) else Color.White.copy(alpha = .04f))
                            .border(if (on) 1.5.dp else 1.dp, if (on) gold else Color.White.copy(alpha = .08f), RoundedCornerShape(14.dp))
                            .clickable(role = Role.RadioButton) { sizeIdx = i }.testTag("create_paper_$i").padding(vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.height(38.dp), contentAlignment = Alignment.BottomCenter) {
                                Box(Modifier.size(sw.dp, sh.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFF4F2ED)))
                            }
                            Text(name, color = c.text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp), maxLines = 1)
                        }
                    }
                }
            }
            @Composable fun stepper(label: String, value: Int, tag: String, onChange: (Int) -> Unit) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = c.text, modifier = Modifier.weight(1f))
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2).clickable { onChange(-1) }.testTag("${tag}_minus"),
                        contentAlignment = Alignment.Center) { Text("−", color = c.text, style = MaterialTheme.typography.titleLarge) }
                    Text("$value", color = c.text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.width(52.dp))
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2).clickable { onChange(1) }.testTag("${tag}_plus"),
                        contentAlignment = Alignment.Center) { Text("+", color = c.text, style = MaterialTheme.typography.titleLarge) }
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(22.dp)).background(c.surface)
                .border(1.dp, c.cardOutline, RoundedCornerShape(22.dp)).goldTopLine().padding(16.dp)) {
                if (source == 0) {
                    Text(stringResource(R.string.pset_paper), color = c.text, style = MaterialTheme.typography.titleMedium)
                    paperRow()
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(false to R.string.portrait, true to R.string.landscape).forEach { (land, label) ->
                            val on = landscape == land
                            Row(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (on) gold.copy(alpha = .10f) else Color.White.copy(alpha = .04f))
                                .border(if (on) 1.5.dp else 1.dp, if (on) gold else Color.White.copy(alpha = .08f), RoundedCornerShape(14.dp))
                                .clickable(role = Role.RadioButton) { landscape = land }.testTag(if (land) "create_landscape" else "create_portrait")
                                .padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(if (land) 20.dp else 14.dp, if (land) 14.dp else 20.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFF4F2ED)))
                                Text(stringResource(label), color = c.text, modifier = Modifier.padding(start = 10.dp), maxLines = 1)
                            }
                        }
                    }
                    stepper(stringResource(R.string.page_count), pages, "create_pages") { pages = (pages + it).coerceIn(1, 200) }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.text), color = c.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(stringResource(R.string.paste), color = gold, style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                ctx.getSystemService(android.content.ClipboardManager::class.java)?.primaryClip?.getItemAt(0)
                                    ?.coerceToText(ctx)?.toString()?.let { text = if (text.isBlank()) it else text + "\n" + it }
                            }.testTag("create_paste").padding(8.dp))
                    }
                    STextField(text, { text = it }, stringResource(R.string.text), singleLine = false, modifier = Modifier.heightIn(min = 150.dp).padding(top = 6.dp))
                    paperRow()
                    stepper(stringResource(R.string.cr_font_size), fontSize, "create_font") { fontSize = (fontSize + it).coerceIn(8, 28) }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (source == 0) SButton(stringResource(R.string.create_and_edit), {
                val r = sizes[sizeIdx].second
                val size = if (landscape) PDRectangle(r.height, r.width) else r
                App.launchBusy(App.str(R.string.creating)) {
                    val out = File(App.appCtx.cacheDir, "tmp/blank_${System.nanoTime()}.pdf").apply { parentFile?.mkdirs() }
                    withContext(Dispatchers.IO) { PDDocument().use { d -> repeat(pages) { d.addPage(PDPage(size)) }; PdfEngine.saveVerified(d, out, pages) } }
                    App.openFile(out, App.str(R.string.new_document) + ".pdf") { App.go(Screen.Workspace(it.id, WsMode.EDIT)) }
                }
            }, Modifier.fillMaxWidth().testTag("create_blank_go"), icon = Icons.Outlined.Edit, primary = true)
            else SButton(stringResource(R.string.create_pdf), {
                val paper = sizes[sizeIdx].second; val fs = fontSize.toFloat()
                App.launchBusy(App.str(R.string.creating)) {
                    val out = File(App.appCtx.cacheDir, "tmp/text_${System.nanoTime()}.pdf").apply { parentFile?.mkdirs() }
                    withContext(Dispatchers.IO) { PdfTools.textToPdf(text, out, fs, paper) }
                    App.openFile(out, App.str(R.string.new_document) + ".pdf") { App.go(Screen.Workspace(it.id, WsMode.VIEW)) }
                }
            }, Modifier.fillMaxWidth().testTag("create_text_go"), enabled = text.isNotBlank(), icon = Icons.Outlined.Description, primary = true)
            Text(stringResource(R.string.no_watermark_note), color = c.text2, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 24.dp))
        }
    }
}

/**
 * 1.3.9 (owner, like Adobe Scan): every picture is prepared on arrival — the document's corners are looked for
 * (same detectors as the scanner) and only the document goes into the PDF, straightened. A tap on a picture opens the
 * scanner's Crop screen to mark the corners by hand. Full-resolution sizes are kept for "Real size".
 */
private data class ImgItem(val id: Long, val uri: Uri, val file: File? = null, val crop: FloatArray? = null,
                           val thumb: android.graphics.Bitmap? = null, val pxW: Int = 0, val pxH: Int = 0, val dpi: Float = 300f,
                           val failed: Boolean = false)

/** loads the picture small, applies [crop] and gives the thumbnail plus the size the full picture will have */
private fun prepareImage(item: ImgItem, file: File, crop: FloatArray?): ImgItem {
    val small = PdfTools.loadBitmapOriented(file.absolutePath, 900) ?: return item.copy(file = file, failed = true)
    val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(file.absolutePath, o)
    val factor = maxOf(o.outWidth, o.outHeight).toFloat().coerceAtLeast(1f) / maxOf(small.width, small.height)
    val shown = if (crop != null) io.github.karlagathon.signumpdf.scan.Perspective.warp(small, crop) else small
    return item.copy(file = file, crop = crop, thumb = shown, pxW = (shown.width * factor).roundToInt(), pxH = (shown.height * factor).roundToInt(),
        dpi = PdfTools.imageDpi(file))
}

@Composable
fun ImagesToPdfScreen(initial: List<Uri>) {
    val c = LocalSignum.current
    val items = remember { androidx.compose.runtime.mutableStateListOf<ImgItem>() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // 1.3.9 (owner): defaults = A4 portrait, picture fitted edge to edge (a payment slip is then 210 mm wide)
    var paper by remember { mutableStateOf(PdfTools.Paper.A4) }
    var orient by remember { mutableStateOf(PdfTools.Orientation.PORTRAIT) }
    var scaleMode by remember { mutableStateOf(PdfTools.ImageScale.FIT) }
    var quality by remember { mutableStateOf(0.9f) }
    var cropping by remember { mutableStateOf<Long?>(null) }
    fun update(id: Long, f: (ImgItem) -> ImgItem) { val i = items.indexOfFirst { it.id == id }; if (i >= 0) items[i] = f(items[i]) }
    fun add(uris: List<Uri>) {
        uris.forEach { u ->
            val item = ImgItem(System.nanoTime() + items.size, u)
            items.add(item)
            scope.launch {
                val (f0, name) = copyTemp(u, "img")
                val ext = if (name.endsWith(".png", true) || FileIO.meta(App.appCtx, u).mime.contains("png")) "png" else "jpg"
                val file = File(f0.parentFile, f0.name + "." + ext).also { f0.renameTo(it) }
                val crop = withContext(Dispatchers.IO) {
                    runCatching {
                        io.github.karlagathon.signumpdf.scan.FairScanModel(App.appCtx).use { model ->
                            io.github.karlagathon.signumpdf.ui.scan.detectCapturedPage(file, io.github.karlagathon.signumpdf.ui.scan.ScanKind.DOCUMENT, model).corners
                        }?.let { io.github.karlagathon.signumpdf.scan.CaptureEdges.refine(file, it) }
                    }.getOrNull()
                }
                val ready = withContext(Dispatchers.IO) { prepareImage(item, file, crop) }
                update(item.id) { ready }
            }
        }
    }
    LaunchedEffect(Unit) { if (items.isEmpty() && initial.isNotEmpty()) add(initial) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { add(it) }
    val photo = paper == PdfTools.Paper.FIT
    val editing = cropping?.let { id -> items.firstOrNull { it.id == id } }
    if (editing?.file != null) {
        io.github.karlagathon.signumpdf.ui.scan.CropScreen(
            io.github.karlagathon.signumpdf.ui.scan.ScanPage(editing.file, crop = editing.crop ?: io.github.karlagathon.signumpdf.scan.Perspective.FULL.copyOf()),
            onDone = { q, _ ->
                cropping = null
                val full = q.contentEquals(io.github.karlagathon.signumpdf.scan.Perspective.FULL)
                scope.launch { val r = withContext(Dispatchers.IO) { prepareImage(editing, editing.file, if (full) null else q) }; update(editing.id) { r } }
            },
            onCancel = { cropping = null })
        return
    }
    ScreenColumn {
        SignumTopBar(stringResource(R.string.tool_images_pdf), onBack = { App.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin)) {
            Spacer(Modifier.height(8.dp))
            OptCard(Icons.Outlined.Image, stringResource(R.string.img_pictures, items.size)) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top) {
                    items.forEachIndexed { i, it ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val cropLabel = stringResource(R.string.crop)
                            androidx.compose.foundation.layout.Box(Modifier.padding(top = 6.dp, end = 6.dp)) {
                                androidx.compose.foundation.layout.Box(Modifier.size(width = 96.dp, height = 72.dp).clip(RoundedCornerShape(6.dp))
                                    .border(1.dp, c.separator, RoundedCornerShape(6.dp)).background(androidx.compose.ui.graphics.Color.White)
                                    .clickable(enabled = it.file != null, role = androidx.compose.ui.semantics.Role.Button) { cropping = it.id }
                                    .semantics { contentDescription = cropLabel }.testTag("img_thumb_$i"), contentAlignment = Alignment.Center) {
                                    val t = it.thumb
                                    if (t != null) androidx.compose.foundation.Image(t.asImageBitmap(), null, Modifier.fillMaxSize(),
                                        contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                                    else androidx.compose.material3.CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp,
                                        color = io.github.karlagathon.signumpdf.ui.workspace.MkGold)
                                }
                                androidx.compose.foundation.layout.Box(Modifier.align(Alignment.TopStart).offset((-6).dp, (-6).dp).clip(CircleShape)
                                    .background(io.github.karlagathon.signumpdf.ui.workspace.MkGold).padding(horizontal = 6.dp, vertical = 1.dp)) {
                                    Text("${i + 1}", color = androidx.compose.ui.graphics.Color(0xFF111111), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                val rm = stringResource(R.string.remove)
                                androidx.compose.foundation.layout.Box(Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp).size(24.dp).clip(CircleShape)
                                    .background(c.surface2).clickable(role = androidx.compose.ui.semantics.Role.Button) { items.removeAt(i); it.file?.delete() }
                                    .semantics { contentDescription = rm }.testTag("img_remove_$i"), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.Close, null, tint = c.text, modifier = Modifier.size(14.dp))
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { val t = items[i - 1]; items[i - 1] = it; items[i] = t }, enabled = i > 0, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.ChevronLeft, stringResource(R.string.move_up), tint = if (i > 0) io.github.karlagathon.signumpdf.ui.workspace.MkGold else c.separator)
                                }
                                IconButton(onClick = { cropping = it.id }, enabled = it.file != null, modifier = Modifier.size(36.dp).testTag("img_crop_$i")) {
                                    Icon(Icons.Outlined.ContentCut, cropLabel, tint = io.github.karlagathon.signumpdf.ui.workspace.MkGold)
                                }
                                IconButton(onClick = { val t = items[i + 1]; items[i + 1] = it; items[i] = t }, enabled = i < items.size - 1, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.ChevronRight, stringResource(R.string.move_down), tint = if (i < items.size - 1) io.github.karlagathon.signumpdf.ui.workspace.MkGold else c.separator)
                                }
                            }
                        }
                    }
                    Column(Modifier.padding(top = 6.dp).size(width = 80.dp, height = 72.dp).clip(RoundedCornerShape(10.dp))
                        .border(1.5.dp, io.github.karlagathon.signumpdf.ui.workspace.MkGold, RoundedCornerShape(10.dp))
                        .clickable(role = androidx.compose.ui.semantics.Role.Button) { pick.launch("image/*") }.testTag("img_add"),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Outlined.Add, null, tint = io.github.karlagathon.signumpdf.ui.workspace.MkGold)
                        Text(stringResource(R.string.add_images), color = c.text2, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (items.isNotEmpty()) Hint(stringResource(R.string.img_crop_hint))
            }
            OptCard(Icons.Outlined.Description, stringResource(R.string.img_paper)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(Triple(PdfTools.Paper.A4, "A4", "210×297"), Triple(PdfTools.Paper.A5, "A5", "148×210"),
                        Triple(PdfTools.Paper.A3, "A3", "297×420"), Triple(PdfTools.Paper.LETTER, "Letter", "216×279")).forEach { (p, l, mm) ->
                        OptTile(l, mm, paper == p, "img_paper_${p.name.lowercase()}", { paper = p }) { tint -> PaperIcon(p.w / 841.89f * 30f, p.h / 841.89f * 30f, tint) }
                    }
                    OptTile(stringResource(R.string.img_paper_photo_short), stringResource(R.string.img_paper_photo_sub), photo, "img_paper_fit", { paper = PdfTools.Paper.FIT }) { tint ->
                        Icon(Icons.Outlined.Image, null, tint = tint, modifier = Modifier.size(24.dp))
                    }
                }
                if (photo) Hint(stringResource(R.string.img_paper_photo_hint))
            }
            if (!photo) {
                OptCard(Icons.Outlined.ScreenRotation, stringResource(R.string.scan_layout_orientation)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OptTile(stringResource(R.string.img_orient_auto_short), stringResource(R.string.img_orient_auto_sub), orient == PdfTools.Orientation.AUTO,
                            "img_orient_auto", { orient = PdfTools.Orientation.AUTO }) { tint -> Icon(Icons.Outlined.ScreenRotation, null, tint = tint, modifier = Modifier.size(24.dp)) }
                        OptTile(stringResource(R.string.scan_orient_portrait), null, orient == PdfTools.Orientation.PORTRAIT,
                            "img_orient_portrait", { orient = PdfTools.Orientation.PORTRAIT }) { tint -> PaperIcon(16f, 23f, tint) }
                        OptTile(stringResource(R.string.scan_orient_landscape), null, orient == PdfTools.Orientation.LANDSCAPE,
                            "img_orient_landscape", { orient = PdfTools.Orientation.LANDSCAPE }) { tint -> PaperIcon(23f, 16f, tint) }
                    }
                }
                OptCard(Icons.Outlined.AspectRatio, stringResource(R.string.img_scale)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OptTile(stringResource(R.string.img_scale_real), stringResource(R.string.img_scale_real_sub), scaleMode == PdfTools.ImageScale.REAL,
                            "img_scale_real", { scaleMode = PdfTools.ImageScale.REAL }) { tint -> Icon(Icons.Outlined.Straighten, null, tint = tint, modifier = Modifier.size(24.dp)) }
                        OptTile(stringResource(R.string.img_scale_fit_short), stringResource(R.string.img_recommended), scaleMode == PdfTools.ImageScale.FIT,
                            "img_scale_fit", { scaleMode = PdfTools.ImageScale.FIT }) { tint -> Icon(Icons.Outlined.Fullscreen, null, tint = tint, modifier = Modifier.size(24.dp)) }
                        OptTile(stringResource(R.string.img_scale_margin), stringResource(R.string.img_scale_margin_sub), scaleMode == PdfTools.ImageScale.MARGIN,
                            "img_scale_margin", { scaleMode = PdfTools.ImageScale.MARGIN }) { tint -> Icon(Icons.Outlined.CropFree, null, tint = tint, modifier = Modifier.size(24.dp)) }
                    }
                    Hint(stringResource(when (scaleMode) {
                        PdfTools.ImageScale.REAL -> R.string.img_scale_real_hint
                        PdfTools.ImageScale.FIT -> R.string.img_scale_fit_hint
                        PdfTools.ImageScale.MARGIN -> R.string.img_scale_margin_hint
                    }))
                }
            }
            OptCard(Icons.Outlined.Visibility, stringResource(R.string.img_preview_title)) {
                ImagePagePreview(items.firstOrNull(), paper, orient, scaleMode)
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Image, null, tint = io.github.karlagathon.signumpdf.ui.workspace.MkGold, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.jpeg_quality, (quality * 100).roundToInt()), color = c.text2, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 6.dp))
                    androidx.compose.material3.Slider(quality, { quality = it }, valueRange = 0.5f..1f, modifier = Modifier.weight(1f).padding(start = 8.dp),
                        colors = io.github.karlagathon.signumpdf.ui.workspace.sliderColors())
                }
                Hint(stringResource(R.string.png_alpha_note))
            }
            Spacer(Modifier.height(8.dp))
        }
        SButton(stringResource(R.string.create_pdf), {
            val list = items.toList()
            App.launchBusy(App.str(R.string.creating)) {
                val files = list.mapNotNull { it.file }
                val crops = list.filter { it.file != null }.map { it.crop }
                val out = File(App.appCtx.cacheDir, "tmp/images_${System.nanoTime()}.pdf")
                withContext(Dispatchers.IO) {
                    PdfTools.imagesToPdf(files, out, PdfTools.PageLayout(paper, orient, 24f),
                        if (photo) PdfTools.ImageScale.FIT else scaleMode, quality, crops) { n -> App.busy = App.busy?.copy(fraction = n.toFloat() / files.size) }
                    files.forEach { it.delete() }
                }
                App.openFile(out, App.str(R.string.images_document) + ".pdf") { App.replace(Screen.Workspace(it.id, WsMode.VIEW)) }
            }
        }, Modifier.fillMaxWidth().padding(horizontal = Dims.margin, vertical = 10.dp).windowInsetsPadding(WindowInsets.navigationBars).testTag("img_create"),
            enabled = items.isNotEmpty() && items.all { it.file != null && !it.failed }, icon = Icons.Outlined.PictureAsPdf, primary = true)
    }
}

/** a section card: gold top line, small gold icon + title, content */
@Composable
private fun OptCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, content: @Composable () -> Unit) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(20.dp)).background(c.surface)
        .border(1.dp, c.separator, RoundedCornerShape(20.dp)).goldTopLine().padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
            Icon(icon, null, tint = io.github.karlagathon.signumpdf.ui.workspace.MkGold, modifier = Modifier.size(18.dp))
            Text(title, color = c.text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
        }
        content()
    }
}

/** an option tile: icon square (full gold when chosen), label and an optional small line under it */
@Composable
private fun androidx.compose.foundation.layout.RowScope.OptTile(label: String, sub: String?, on: Boolean, tag: String, onClick: () -> Unit,
                                                             icon: @Composable (androidx.compose.ui.graphics.Color) -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.weight(1f).clip(shape).selectable(on, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(56.dp).clip(shape).then(
            if (on) Modifier.background(io.github.karlagathon.signumpdf.ui.workspace.MkGoldBrush)
            else Modifier.background(c.surface2).border(1.dp, io.github.karlagathon.signumpdf.ui.workspace.MkGold.copy(alpha = .25f), shape)),
            contentAlignment = Alignment.Center) { icon(if (on) androidx.compose.ui.graphics.Color(0xFF111111) else io.github.karlagathon.signumpdf.ui.workspace.MkGold) }
        Text(label, color = if (on) c.accent else c.text, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        if (sub != null) Text(sub, color = c.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** a sheet of paper drawn to scale (width × height in dp) */
@Composable
private fun PaperIcon(w: Float, h: Float, tint: androidx.compose.ui.graphics.Color) {
    androidx.compose.foundation.layout.Box(Modifier.size(w.dp, h.dp).border(1.6.dp, tint, RoundedCornerShape(2.dp)))
}

/** live preview of page 1 with the same arithmetic as the PDF (the cropped picture), and the sizes in mm */
@Composable
private fun ImagePagePreview(first: ImgItem?, paper: PdfTools.Paper, orient: PdfTools.Orientation, scale: PdfTools.ImageScale) {
    val c = LocalSignum.current
    if (first?.thumb == null || first.pxW <= 0) { Text(stringResource(R.string.img_preview_empty), color = c.muted, style = MaterialTheme.typography.bodySmall); return }
    val photo = paper == PdfTools.Paper.FIT
    val layout = PdfTools.PageLayout(paper, orient, if (photo || scale == PdfTools.ImageScale.FIT) 0f else 24f)
    val box = PdfTools.pageBox(layout, first.pxW, first.pxH)
    val m = if (layout.paper == PdfTools.Paper.FIT) 0f else layout.marginPt.coerceIn(0f, minOf(box.width, box.height) / 4)
    var k = minOf((box.width - 2 * m) / first.pxW, (box.height - 2 * m) / first.pxH)
    if (!photo && scale == PdfTools.ImageScale.REAL) k = minOf(k, 72f / first.dpi)
    val fw = first.pxW * k / box.width; val fh = first.pxH * k / box.height
    val longSide = 170.dp
    val (pw, ph) = if (box.width >= box.height) longSide to longSide * (box.height / box.width) else longSide * (box.width / box.height) to longSide
    fun mm(pt: Float) = (pt / 72f * 25.4f).roundToInt()
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Box(Modifier.size(pw, ph).background(androidx.compose.ui.graphics.Color.White)
            .border(1.dp, c.separator).testTag("img_preview"), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.layout.Box(Modifier.size(pw * fw, ph * fh)) {
                androidx.compose.foundation.Image(first.thumb.asImageBitmap(), null, Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.FillBounds)
            }
        }
        Column(Modifier.padding(start = 12.dp)) {
            Text(stringResource(R.string.img_preview_picture), color = c.text2, style = MaterialTheme.typography.bodySmall)
            Text("${mm(first.pxW * k)} × ${mm(first.pxH * k)} mm", color = c.accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.img_preview_page), color = c.text2, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            Text("${mm(box.width)} × ${mm(box.height)} mm", color = c.accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun UriThumb(u: Uri, modifier: Modifier = Modifier.size(56.dp)) {
    var bmp by remember(u) { mutableStateOf<android.graphics.Bitmap?>(null) }
    androidx.compose.runtime.LaunchedEffect(u) {
        bmp = withContext(Dispatchers.IO) {
            runCatching {
                App.appCtx.contentResolver.openInputStream(u)!!.use {
                    android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = 8 })
                }
            }.getOrNull()
        }
    }
    androidx.compose.foundation.layout.Box(modifier.background(androidx.compose.ui.graphics.Color.White)) {
        bmp?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
    }
}

val OFFICE_MIMES = arrayOf(
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
)
/** Legacy types are accepted only to explain that they are not supported (detected by content). */
val OFFICE_PICK = OFFICE_MIMES + arrayOf("application/msword", "application/vnd.ms-excel", "application/vnd.ms-powerpoint")

fun officeReport(r: ConversionReport): String =
    App.str(R.string.cv_result_ok, r.pages) +
        (if (r.notRendered.isNotEmpty()) "\n\n" + App.str(R.string.cv_result_notes, r.notRendered.joinToString(", ")) else "") +
        (if (r.replacedChars > 0) "\n" + App.str(R.string.cv_chars_replaced, r.replacedChars) else "")
