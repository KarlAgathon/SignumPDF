package io.github.karlagathon.signumpdf.ui.tools

import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.Add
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
    if (kind == ToolKind.COMPARE) { io.github.karlagathon.signumpdf.ui.v159.CompareScreen159(); return }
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
    val multi = kind == ToolKind.MERGE
    val pickMany = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { list ->
        App.launchBusy(App.str(R.string.loading)) { list.forEach { files += pickedOf(it) } }
    }
    val pickOne = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u ?: return@rememberLauncherForActivityResult
        App.launchBusy(App.str(R.string.loading)) { val p = pickedOf(u); if (!multi) files.clear(); files += p; result = null }
    }

    ScreenColumn {
        SignumTopBar(stringResource(title), onBack = { App.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Spacer(Modifier.height(10.dp))
            when (kind) {
                ToolKind.MERGE -> if (files.isNotEmpty()) SButton(stringResource(R.string.add_pdfs), { pickMany.launch(arrayOf("application/pdf")) }, Modifier.fillMaxWidth(), icon = androidx.compose.material.icons.Icons.Outlined.Add)
                else -> Unit
            }
            // 1.8.5: before a file is there: what the tool does, one gold button, and the documents that were open lately
            if (files.isEmpty()) Start185(kind, stringResource(title), { if (multi) pickMany.launch(arrayOf("application/pdf")) else pickOne.launch(arrayOf("application/pdf")) }) { u ->
                App.launchBusy(App.str(R.string.loading)) { val p = pickedOf(u); if (!multi) files.clear(); files += p; result = null } }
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
                        Text(if (p.encrypted) stringResource(R.string.protected_file) else androidx.compose.ui.res.pluralStringResource(R.plurals.p159_pages, p.pages, p.pages),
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
                        androidx.compose.ui.graphics.Color(0xFFFF6B6B)) { files.removeAt(i) }
                }
            }
            if (kind == ToolKind.MERGE && files.size >= 2) Text(files.sumOf { it.pages }.let { n -> androidx.compose.ui.res.pluralStringResource(R.plurals.p159_pages, n, n) },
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
                // 1.4.0 (owner 15./16.12.2026): Split, Extract and Compress as clear colour cards (mockups v2)
                ToolKind.SPLIT -> if (one != null && !one.encrypted) androidx.compose.runtime.key(one.file) { SplitV2(one.file, one.name, one.pages) }
                ToolKind.EXTRACT_PAGES -> if (one != null && !one.encrypted) androidx.compose.runtime.key(one.file) {
                    ExtractV2(one.file, one.name, one.pages) { out, fileName -> pendingOut = out; save.launch(fileName) }
                }
                ToolKind.COMPRESS -> if (one != null && !one.encrypted) androidx.compose.runtime.key(one.file) {
                    CompressV2(one.file, one.name) { out, fileName -> pendingOut = out; save.launch(fileName) }
                }
                ToolKind.PROTECT -> if (one != null) {
                    if (one.encrypted) Text(stringResource(R.string.already_protected), color = c.error)
                    else {
                        io.github.karlagathon.signumpdf.ui.workspace.Protect185(pw, { pw = it }, pw2, { pw2 = it }, allowPrint, { allowPrint = it }, allowCopy, { allowCopy = it }, allowModify, { allowModify = it })
                        Hint(stringResource(R.string.protect_hint))
                        SButton(stringResource(R.string.protect_save_as), {
                            App.launchBusy(App.str(R.string.protecting)) {
                                val out = File(App.appCtx.cacheDir, "tmp/protected_${System.nanoTime()}.pdf")
                                withContext(Dispatchers.IO) { PdfTools.protect(one.file, out, pw, "", allowPrint, allowCopy, allowModify) }
                                pendingOut = out; save.launch(FileIO.baseName(one.name) + "-protected.pdf")
                                result = App.str(R.string.protect_note)
                            }
                        }, Modifier.fillMaxWidth(), enabled = pw.length >= 4 && pw == pw2, primary = true, icon = androidx.compose.material.icons.Icons.Outlined.Lock)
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
                        }, Modifier.fillMaxWidth(), enabled = pw.isNotEmpty(), primary = true, icon = androidx.compose.material.icons.Icons.Outlined.LockOpen)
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
                    }, Modifier.fillMaxWidth(), primary = true, icon = androidx.compose.material.icons.Icons.Outlined.CleaningServices)
                }
                ToolKind.COMPARE -> Unit
            }
            result?.let { Spacer(Modifier.height(10.dp)); Text(it, color = c.text) }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {}
        }
    }
}


@Composable
internal fun TargetSizeControl(name: String, currentBytes: Long,
                              open: Boolean = false, compress: suspend (File, Long) -> PdfTools.TargetResult) {
    var expanded by remember { mutableStateOf(open) }
    if (!open) SButton(stringResource(R.string.target_size), { expanded = !expanded }, selected = expanded)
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

/** 1.8.5: a tool that has no file yet */
@Composable
private fun Start185(kind: ToolKind, title: String, onChoose: () -> Unit, onRecent: (Uri) -> Unit) {
    val c = LocalSignum.current; val shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp); val low = io.github.karlagathon.signumpdf.ui.components.fit157().low
    val O = androidx.compose.material.icons.Icons.Outlined
    val (icon, says) = when (kind) { ToolKind.MERGE -> O.CallMerge to R.string.d_merge; ToolKind.PROTECT -> O.Lock to R.string.d_protect; ToolKind.UNLOCK -> O.LockOpen to R.string.d_unlock; ToolKind.COMPRESS -> O.Compress to R.string.d_compress
        ToolKind.EXTRACT_PAGES -> O.ContentCut to R.string.d_extract_pages; ToolKind.SPLIT -> O.CallSplit to R.string.d_split; ToolKind.SANITIZE -> O.CleaningServices to R.string.d_sanitize; ToolKind.COMPARE -> O.Compare to R.string.d_compare }
    Column(Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.cardOutline, shape).padding(horizontal = 18.dp, vertical = if (low) 12.dp else 26.dp).testTag("tool_start185"), horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.material3.Icon(icon, null, tint = c.accent, modifier = Modifier.size(if (low) 40.dp else 68.dp))
        Text(title, color = c.text, style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        Text(stringResource(says), color = c.text2, style = MaterialTheme.typography.bodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    }
    SButton(stringResource(if (kind == ToolKind.MERGE) R.string.add_pdfs else R.string.choose_pdf), onChoose, Modifier.fillMaxWidth().padding(top = 14.dp).testTag("tool_choose185"), icon = O.FolderOpen, primary = true)
    val recent = io.github.karlagathon.signumpdf.data.Prefs.recents.filter { it.mime == "application/pdf" || it.name.endsWith(".pdf", true) }.take(8)
    if (recent.isNotEmpty()) io.github.karlagathon.signumpdf.ui.components.V2Label(stringResource(R.string.recent_documents), Modifier.padding(top = 8.dp))
    recent.forEach { d -> Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(17.dp)).background(c.surface).border(1.dp, c.cardOutline, androidx.compose.foundation.shape.RoundedCornerShape(17.dp))
        .clickable { onRecent(Uri.parse(d.uri)) }.testTag("tool_recent185").padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Icon(O.PictureAsPdf, null, tint = androidx.compose.ui.graphics.Color(0xFFE5665D), modifier = Modifier.size(30.dp))
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) { Text(d.name, color = c.text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            if (d.size > 0) Text(FileIO.human(d.size), color = c.muted, style = MaterialTheme.typography.bodyMedium) }
        androidx.compose.material3.Icon(O.KeyboardArrowRight, null, tint = c.accent) } }
}
