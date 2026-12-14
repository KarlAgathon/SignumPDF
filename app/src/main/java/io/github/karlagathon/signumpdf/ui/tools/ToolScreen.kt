package io.github.karlagathon.signumpdf.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.asImageBitmap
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
import io.github.karlagathon.signumpdf.pdf.CompressLevel
import io.github.karlagathon.signumpdf.pdf.DiffLine
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfPasswordException
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.ToolKind
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.ScreenColumn
import io.github.karlagathon.signumpdf.ui.components.SectionTitle
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private class Picked(val file: File, val name: String, val pages: Int, val encrypted: Boolean)

private suspend fun pickedOf(u: Uri): Picked {
    val (f, n) = copyTemp(u)
    val enc = withContext(Dispatchers.IO) { PdfEngine.needsPassword(f) || PdfEngine.info(f).encrypted }
    val pages = if (enc) 0 else withContext(Dispatchers.IO) { runCatching { PdfEngine.withDoc(f) { it.numberOfPages } }.getOrDefault(0) }
    return Picked(f, n, pages, enc)
}

@Composable
fun ToolScreen(kind: ToolKind) {
    val c = LocalSignum.current
    val title = when (kind) {
        ToolKind.MERGE -> R.string.merge; ToolKind.COMPARE -> R.string.compare; ToolKind.PROTECT -> R.string.t_protect
        ToolKind.UNLOCK -> R.string.unlock; ToolKind.COMPRESS -> R.string.compress; ToolKind.EXTRACT_PAGES -> R.string.extract_pages
        ToolKind.SPLIT -> R.string.split; ToolKind.SANITIZE -> R.string.t_sanitize
    }
    val files = remember { mutableStateListOf<Picked>() }
    var range by remember { mutableStateOf("") }
    var each by remember { mutableStateOf(true) }
    var pw by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    var level by remember { mutableStateOf(CompressLevel.BALANCED) }
    var allowPrint by remember { mutableStateOf(true) }
    var allowCopy by remember { mutableStateOf(true) }
    var allowModify by remember { mutableStateOf(false) }
    var diff by remember { mutableStateOf<List<DiffLine>?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    var pendingOut by remember { mutableStateOf<File?>(null) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { u ->
        val f = pendingOut; pendingOut = null
        if (u != null && f != null) App.launchBusy(App.str(R.string.saving)) {
            withContext(Dispatchers.IO) { FileIO.writeToUri(App.appCtx, f, u) }
            App.toast(App.str(R.string.saved))
        }
    }
    val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { t ->
        val p = files.firstOrNull() ?: return@rememberLauncherForActivityResult
        t ?: return@rememberLauncherForActivityResult
        val groups = if (each) (0 until p.pages).map { listOf(it) } else PdfTools.parseRanges(range, p.pages)
        if (groups == null) { App.toast(App.str(R.string.bad_range)); return@rememberLauncherForActivityResult }
        App.launchBusy(App.str(R.string.splitting)) {
            var ok = 0
            groups.forEachIndexed { i, g ->
                App.busy = App.busy?.copy(fraction = i.toFloat() / groups.size)
                withContext(Dispatchers.IO) {
                    val out = File(App.appCtx.cacheDir, "tmp/split_${System.nanoTime()}.pdf")
                    PdfTools.extract(p.file, out, g)
                    val label = if (g.size == 1) "${g[0] + 1}" else "${g.first() + 1}-${g.last() + 1}"
                    if (writeIntoTree(t, FileIO.baseName(p.name) + "-p$label.pdf", out)) ok++
                    out.delete()
                }
            }
            result = App.str(R.string.split_done, ok, groups.size)
        }
    }
    val multi = kind == ToolKind.MERGE || kind == ToolKind.COMPARE
    val pickMany = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { list ->
        App.launchBusy(App.str(R.string.loading)) { list.forEach { files += pickedOf(it) } }
    }
    val pickOne = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u ?: return@rememberLauncherForActivityResult
        App.launchBusy(App.str(R.string.loading)) { val p = pickedOf(u); if (!multi) files.clear(); files += p; diff = null; result = null }
    }

    ScreenColumn {
        SignumTopBar(stringResource(title), onBack = { App.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Spacer(Modifier.height(10.dp))
            when (kind) {
                ToolKind.MERGE -> SButton(stringResource(R.string.add_pdfs), { pickMany.launch(arrayOf("application/pdf")) }, Modifier.fillMaxWidth())
                ToolKind.COMPARE -> SButton(stringResource(if (files.isEmpty()) R.string.pick_first else R.string.pick_second), { pickOne.launch(arrayOf("application/pdf")) }, Modifier.fillMaxWidth(), enabled = files.size < 2)
                else -> SButton(stringResource(R.string.choose_pdf), { pickOne.launch(arrayOf("application/pdf")) }, Modifier.fillMaxWidth())
            }
            // beta.18: picked files as cards — red PDF tile, name, pages, move up / down, red remove
            files.forEachIndexed { i, p ->
                val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(shape).background(c.surface)
                    .border(1.dp, c.cardOutline, shape).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(width = 40.dp, height = 48.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                        .background(androidx.compose.ui.graphics.Color(0xFFD0453E)), contentAlignment = Alignment.Center) {
                        Text(if (kind == ToolKind.MERGE) "${i + 1}" else "PDF", color = androidx.compose.ui.graphics.Color.White,
                            style = MaterialTheme.typography.labelLarge)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(p.name, color = c.text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(if (p.encrypted) stringResource(R.string.protected_file) else stringResource(R.string.info_pages, p.pages),
                            color = if (p.encrypted && kind != ToolKind.UNLOCK) c.error else c.muted, style = MaterialTheme.typography.bodySmall)
                    }
                    @Composable fun small(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, tint: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
                        Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).clickable(enabled = enabled, onClick = onClick)
                            .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                            androidx.compose.material3.Icon(icon, null, tint = if (enabled) tint else c.muted, modifier = Modifier.size(22.dp))
                        }
                    }
                    if (kind == ToolKind.MERGE) {
                        small(androidx.compose.material.icons.Icons.Outlined.KeyboardArrowUp, "↑", i > 0, c.text) {
                            val t = files[i - 1]; files[i - 1] = p; files[i] = t }
                        small(androidx.compose.material.icons.Icons.Outlined.KeyboardArrowDown, "↓", i < files.size - 1, c.text) {
                            val t = files[i + 1]; files[i + 1] = p; files[i] = t }
                    }
                    small(androidx.compose.material.icons.Icons.Outlined.Close, stringResource(R.string.remove), true,
                        androidx.compose.ui.graphics.Color(0xFFFF6B6B)) { files.removeAt(i); diff = null }
                }
            }
            if (kind == ToolKind.MERGE && files.size >= 2) Text(stringResource(R.string.info_pages, files.sumOf { it.pages }),
                color = c.text2, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
            val one = files.firstOrNull()
            Spacer(Modifier.height(12.dp))
            when (kind) {
                ToolKind.MERGE -> {
                    Hint(stringResource(R.string.merge_hint))
                    SButton(stringResource(R.string.merge), {
                        if (files.any { it.encrypted }) { App.toast(App.str(R.string.unlock_first)); return@SButton }
                        val list = files.map { it.file }
                        App.launchBusy(App.str(R.string.merging)) {
                            val out = File(App.appCtx.cacheDir, "tmp/merged_${System.nanoTime()}.pdf")
                            withContext(Dispatchers.IO) { PdfTools.merge(list, out) }
                            App.openFile(out, App.str(R.string.merged_name) + ".pdf") { App.replace(Screen.Workspace(it.id, WsMode.VIEW)) }
                        }
                    }, Modifier.fillMaxWidth(), enabled = files.size >= 2, primary = true)
                }
                ToolKind.SPLIT -> if (one != null && !one.encrypted) {
                    SwitchRow(stringResource(R.string.split_each), null, each) { each = it }
                    if (!each) { STextField(range, { range = it }, stringResource(R.string.pages_range)); Hint(stringResource(R.string.range_hint)) }
                    SButton(stringResource(R.string.choose_folder), { tree.launch(null) }, Modifier.fillMaxWidth())
                }
                ToolKind.EXTRACT_PAGES -> if (one != null && !one.encrypted) {
                    STextField(range, { range = it }, stringResource(R.string.pages_range)); Hint(stringResource(R.string.range_hint))
                    SButton(stringResource(R.string.extract), {
                        val g = PdfTools.parseRanges(range, one.pages)?.flatten()?.distinct()
                        if (g == null) { App.toast(App.str(R.string.bad_range)); return@SButton }
                        App.launchBusy(App.str(R.string.applying)) {
                            val out = File(App.appCtx.cacheDir, "tmp/extract_${System.nanoTime()}.pdf")
                            withContext(Dispatchers.IO) { PdfTools.extract(one.file, out, g) }
                            pendingOut = out; save.launch(FileIO.baseName(one.name) + "-extract.pdf")
                        }
                    }, Modifier.fillMaxWidth())
                }
                ToolKind.COMPRESS -> if (one != null && !one.encrypted) {
                    androidx.compose.runtime.key(one.file) {
                        TargetSizeControl(one.name, one.file.length()) { directory, limit ->
                            PdfTools.compressToTarget(one.file, directory, limit)
                        }
                    }
                    listOf(CompressLevel.LOSSLESS to R.string.compress_lossless, CompressLevel.BALANCED to R.string.compress_balanced, CompressLevel.STRONG to R.string.compress_strong).forEach { (l, t) ->
                        SButton(stringResource(t), { level = l }, Modifier.fillMaxWidth().padding(vertical = 3.dp), selected = level == l)
                    }
                    Hint(stringResource(R.string.compress_hint))
                    SButton(stringResource(R.string.start), {
                        App.launchBusy(App.str(R.string.compressing)) {
                            val out = File(App.appCtx.cacheDir, "tmp/compressed_${System.nanoTime()}.pdf")
                            val n = withContext(Dispatchers.IO) { PdfTools.compress(one.file, out, level) }
                            val before = one.file.length(); val after = out.length()
                            if (after >= before) { result = App.str(R.string.compress_no_gain, FileIO.human(before), FileIO.human(after)); out.delete() }
                            else {
                                result = App.str(R.string.compress_result, FileIO.human(before), FileIO.human(after), n)
                                pendingOut = out; save.launch(FileIO.baseName(one.name) + "-compressed.pdf")
                            }
                        }
                    }, Modifier.fillMaxWidth())
                }
                ToolKind.PROTECT -> if (one != null) {
                    if (one.encrypted) Text(stringResource(R.string.already_protected), color = c.error)
                    else {
                        STextField(pw, { pw = it }, stringResource(R.string.password), password = true)
                        STextField(pw2, { pw2 = it }, stringResource(R.string.password_repeat), password = true)
                        if (pw2.isNotEmpty() && pw != pw2) Text(stringResource(R.string.password_mismatch), color = c.error)
                        SwitchRow(stringResource(R.string.allow_print), null, allowPrint) { allowPrint = it }
                        SwitchRow(stringResource(R.string.allow_copy), null, allowCopy) { allowCopy = it }
                        SwitchRow(stringResource(R.string.allow_modify), null, allowModify) { allowModify = it }
                        Hint(stringResource(R.string.protect_hint))
                        SButton(stringResource(R.string.protect_save_as), {
                            App.launchBusy(App.str(R.string.protecting)) {
                                val out = File(App.appCtx.cacheDir, "tmp/protected_${System.nanoTime()}.pdf")
                                withContext(Dispatchers.IO) { PdfTools.protect(one.file, out, pw, "", allowPrint, allowCopy, allowModify) }
                                pendingOut = out; save.launch(FileIO.baseName(one.name) + "-protected.pdf")
                                result = App.str(R.string.protect_note)
                            }
                        }, Modifier.fillMaxWidth(), enabled = pw.length >= 4 && pw == pw2)
                    }
                }
                ToolKind.UNLOCK -> if (one != null) {
                    if (!one.encrypted) Text(stringResource(R.string.not_protected), color = c.text2)
                    else {
                        STextField(pw, { pw = it }, stringResource(R.string.password), password = true)
                        Hint(stringResource(R.string.unlock_hint))
                        SButton(stringResource(R.string.unlock), {
                            App.launchBusy(App.str(R.string.unlocking)) {
                                val out = File(App.appCtx.cacheDir, "tmp/unlocked_${System.nanoTime()}.pdf")
                                val ok = try { withContext(Dispatchers.IO) { PdfTools.unlock(one.file, out, pw) } } catch (e: PdfPasswordException) { App.toast(App.str(R.string.password_wrong)); return@launchBusy }
                                if (!ok) { result = App.str(R.string.unlock_no_permission); return@launchBusy }
                                pendingOut = out; save.launch(FileIO.baseName(one.name) + "-unlocked.pdf")
                            }
                        }, Modifier.fillMaxWidth(), enabled = pw.isNotEmpty())
                    }
                }
                ToolKind.SANITIZE -> if (one != null && !one.encrypted) {
                    Hint(stringResource(R.string.sanitize_hint))
                    SButton(stringResource(R.string.t_sanitize), {
                        App.launchBusy(App.str(R.string.sanitizing)) {
                            val out = File(App.appCtx.cacheDir, "tmp/clean_${System.nanoTime()}.pdf")
                            val r = withContext(Dispatchers.IO) { io.github.karlagathon.signumpdf.pdf.PdfExtra.sanitize(one.file, out) }
                            result = if (r.total == 0) App.str(R.string.sanitize_nothing) else App.str(R.string.sanitize_done, r.javascript, r.attachments, r.actions, r.thumbnails + r.privateData, r.hiddenLayers) +
                                (if (r.metadata) "\n" + App.str(R.string.sanitize_meta) else "")
                            pendingOut = out; save.launch(FileIO.baseName(one.name) + "-clean.pdf")
                        }
                    }, Modifier.fillMaxWidth())
                }
                ToolKind.COMPARE -> if (files.size == 2) {
                    SButton(stringResource(R.string.compare), {
                        if (files.any { it.encrypted }) { App.toast(App.str(R.string.unlock_first)); return@SButton }
                        val a = files[0].file; val b = files[1].file
                        App.launchBusy(App.str(R.string.comparing)) {
                            diff = withContext(Dispatchers.IO) { PdfTools.compare(PdfTools.pageTexts(a), PdfTools.pageTexts(b)) }
                        }
                    }, Modifier.fillMaxWidth())
                    Hint(stringResource(R.string.compare_hint))
                }
            }
            result?.let { Spacer(Modifier.height(10.dp)); Text(it, color = c.text) }
            if (kind == ToolKind.COMPARE && files.size == 2 && diff != null && files.none { it.encrypted }) {
                SectionTitle(stringResource(R.string.compare_visual))
                VisualCompare(files[0].file, files[1].file)
            }
            diff?.let { d ->
                SectionTitle(stringResource(R.string.compare_result, d.count { it.kind == '+' }, d.count { it.kind == '-' }))
                if (d.isEmpty()) Text(stringResource(R.string.compare_same_text), color = c.text2)
                d.groupBy { it.page }.forEach { (page, lines) ->
                    Text(stringResource(R.string.page_n, page + 1), color = c.text2, modifier = Modifier.padding(top = 10.dp))
                    lines.take(300).forEach { l ->
                        Text(
                            (when (l.kind) { '+' -> "+ "; '-' -> "− "; else -> "? " }) + l.text,
                            color = when (l.kind) { '-' -> c.error; '?' -> c.muted; else -> c.text },
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {}
        }
    }
}


/** Side-by-side page comparison; differences are marked red on the second document. */
@Composable
private fun VisualCompare(a: File, b: File) {
    val c = LocalSignum.current
    var page by remember { mutableStateOf(0) }
    val pagesA = remember(a) { runCatching { PdfEngine.withDoc(a) { it.numberOfPages } }.getOrDefault(0) }
    val pagesB = remember(b) { runCatching { PdfEngine.withDoc(b) { it.numberOfPages } }.getOrDefault(0) }
    val n = maxOf(pagesA, pagesB)
    var imgs by remember { mutableStateOf<Triple<android.graphics.Bitmap?, android.graphics.Bitmap?, Int>?>(null) }
    LaunchedEffect(a, b, page) {
        imgs = withContext(Dispatchers.IO) {
            val w = 700
            fun rend(f: File, p: Int, h: Int): android.graphics.Bitmap? = if (p >= runCatching { PdfEngine.withDoc(f) { it.numberOfPages } }.getOrDefault(0)) null
                else io.github.karlagathon.signumpdf.pdf.PageRenderer(f).use { it.renderBlocking(p, w, h, print = true) }
            val g = runCatching { PdfEngine.geoms(if (page < pagesA) a else b)[page] }.getOrNull() ?: return@withContext null
            val h = (w * g.height / g.width).toInt()
            val ba = rend(a, page, h); val bb = rend(b, page, h)
            var changed = 0
            val marked = bb?.copy(android.graphics.Bitmap.Config.ARGB_8888, true)
            if (ba != null && marked != null) {
                val pa = IntArray(w * h); val pb = IntArray(w * h)
                ba.getPixels(pa, 0, w, 0, 0, w, h); marked.getPixels(pb, 0, w, 0, 0, w, h)
                for (i in pa.indices) {
                    fun lum(p: Int) = ((p shr 16 and 255) * 3 + (p shr 8 and 255) * 6 + (p and 255)) / 10
                    if (kotlin.math.abs(lum(pa[i]) - lum(pb[i])) > 48) { pb[i] = (0xFFE53935).toInt(); changed++ }
                }
                marked.setPixels(pb, 0, w, 0, 0, w, h)
            }
            Triple(ba, marked, changed)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SButton("‹", { if (page > 0) page-- }, enabled = page > 0, outlined = false)
        Text(stringResource(R.string.page_n, page + 1) + " / $n", color = c.text, modifier = Modifier.weight(1f))
        SButton("›", { if (page < n - 1) page++ }, enabled = page < n - 1, outlined = false)
    }
    val t = imgs
    if (t == null) Text(stringResource(R.string.loading), color = c.text2) else {
        Text(if (t.third == 0) stringResource(R.string.compare_page_same) else stringResource(R.string.compare_page_diff), color = if (t.third == 0) c.text2 else c.error, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(t.first, t.second).forEach { bmp ->
                if (bmp != null) androidx.compose.foundation.Image(bmp.asImageBitmap(), null, Modifier.weight(1f).aspectRatio(bmp.width.toFloat() / bmp.height))
                else Box(Modifier.weight(1f).aspectRatio(0.7f), contentAlignment = Alignment.Center) { Text("—", color = c.muted) }
            }
        }
    }
}

@Composable
internal fun TargetSizeControl(name: String, currentBytes: Long,
                              compress: suspend (File, Long) -> PdfTools.TargetResult) {
    var expanded by remember { mutableStateOf(false) }
    SButton(stringResource(R.string.target_size), { expanded = !expanded }, selected = expanded)
    if (!expanded) return
    var value by remember { mutableStateOf("5") }
    val limit = remember(value) {
        runCatching {
            require(value.matches(Regex("""[0-9]{1,10}([.,][0-9]{1,6})?""")))
            value.replace(',', '.').toBigDecimal().movePointRight(6).longValueExact()
        }
            .getOrNull()?.takeIf { it > 0 }
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PdfTools.TargetResult?>(null) }
    val folder = remember { java.nio.file.Files.createTempDirectory(App.appCtx.cacheDir.toPath(), "target-").toFile() }
    androidx.compose.runtime.DisposableEffect(folder) { onDispose { folder.deleteRecursively() } }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val file = result?.file
        if (uri != null && file != null) scope.launch {
            working = true
            try {
                withContext(Dispatchers.IO) { FileIO.writeToUri(App.appCtx, file, uri) }
                App.toast(App.str(R.string.saved))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { App.fail(e) }
            finally { working = false }
        }
    }
    fun change(text: String) {
        if (working) return
        result?.file?.delete()
        result = null
        value = text
    }
    Row(Modifier.fillMaxWidth()) {
        listOf(1, 2, 5, 10).forEach { mb ->
            SButton("$mb MB", { change(mb.toString()) }, Modifier.weight(1f), enabled = !working)
        }
    }
    STextField(value, ::change, stringResource(R.string.target_size))
    Hint(FileIO.human(currentBytes))
    SButton(stringResource(if (working) R.string.compressing else R.string.target_measure), {
        val target = limit ?: return@SButton
        working = true
        result?.file?.delete()
        result = null
        scope.launch {
            try { result = withContext(Dispatchers.IO) { compress(folder, target) } }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { App.fail(e) }
            finally { working = false }
        }
    }, enabled = !working && limit != null)
    result?.let { measured ->
        Hint(stringResource(R.string.target_result, measured.bytes, requireNotNull(limit)))
        if (measured.file == null) {
            Hint(stringResource(if (measured.bytes <= (limit ?: 0)) R.string.target_already else R.string.target_missed))
        } else {
            if (measured.bytes > requireNotNull(limit)) Hint(stringResource(R.string.target_missed))
            if (measured.level != CompressLevel.LOSSLESS) Hint(stringResource(R.string.compress_quality_note))
            var preview by remember(measured.file) { mutableStateOf<android.graphics.Bitmap?>(null) }
            LaunchedEffect(measured.file) {
                try {
                    preview = withContext(Dispatchers.IO) {
                        val geometry = PdfEngine.geoms(measured.file).first()
                        val scale = 720f / maxOf(geometry.width, geometry.height)
                        io.github.karlagathon.signumpdf.pdf.PageRenderer(measured.file).use { renderer ->
                            renderer.renderBlocking(0, (geometry.width * scale).toInt().coerceAtLeast(1),
                                (geometry.height * scale).toInt().coerceAtLeast(1))
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { App.fail(e) }
            }
            preview?.let { bitmap ->
                androidx.compose.foundation.Image(bitmap.asImageBitmap(), stringResource(R.string.page_n, 1),
                    Modifier.fillMaxWidth().height(180.dp))
            }
            SButton(stringResource(R.string.save_as), { save.launch(FileIO.baseName(name) + "-compressed.pdf") }, enabled = !working)
        }
    }
}
