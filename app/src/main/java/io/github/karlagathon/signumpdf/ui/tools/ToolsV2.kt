package io.github.karlagathon.signumpdf.ui.tools

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ShieldMoon
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.CompressLevel
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.V2
import io.github.karlagathon.signumpdf.ui.components.V2Action
import io.github.karlagathon.signumpdf.ui.components.V2ActionRow
import io.github.karlagathon.signumpdf.ui.components.V2Card
import io.github.karlagathon.signumpdf.ui.components.V2Chip
import io.github.karlagathon.signumpdf.ui.components.V2Go
import io.github.karlagathon.signumpdf.ui.components.V2Label
import io.github.karlagathon.signumpdf.ui.components.V2Note
import io.github.karlagathon.signumpdf.ui.components.V2Result
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 1.4.0: "Razdvoji PDF" — three colour cards, the result named before the tap, the gold button says what happens. */
@Composable
internal fun SplitV2(file: File, name: String, pages: Int) {
    var mode by remember { mutableIntStateOf(0) }
    var every by remember { mutableStateOf("3") }
    var custom by remember { mutableStateOf("") }
    val groups: List<List<Int>>? = when (mode) {
        0 -> (0 until pages).map { listOf(it) }
        1 -> every.toIntOrNull()?.takeIf { it in 1..pages }?.let { n -> (0 until pages).chunked(n) }
        else -> PdfTools.parseRanges(custom, pages)
    }
    val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { t ->
        val g = groups ?: return@rememberLauncherForActivityResult
        t ?: return@rememberLauncherForActivityResult
        App.launchBusy(App.str(R.string.splitting)) {
            var ok = 0
            g.forEachIndexed { i, part ->
                App.busy = App.busy?.copy(fraction = i.toFloat() / g.size)
                withContext(Dispatchers.IO) {
                    val out = File(App.appCtx.cacheDir, "tmp/split_${System.nanoTime()}.pdf").apply { parentFile?.mkdirs() }
                    PdfTools.extract(file, out, part)
                    val label = if (part.size == 1) "${part[0] + 1}" else "${part.first() + 1}-${part.last() + 1}"
                    if (writeIntoTree(t, FileIO.baseName(name) + "-p$label.pdf", out)) ok++
                    out.delete()
                }
            }
            App.toast(App.str(R.string.split_done, ok, g.size))
        }
    }
    V2Label(stringResource(R.string.split_how))
    V2Card(Icons.Outlined.ViewColumn, stringResource(R.string.split_each_v2), stringResource(R.string.split_each_sub), V2.Blue, mode == 0,
        Modifier.padding(bottom = 8.dp).testTag("split_each")) { mode = 0 }
    V2Card(Icons.Outlined.Layers, stringResource(R.string.split_every), stringResource(R.string.split_every_sub), V2.Green, mode == 1,
        Modifier.padding(bottom = 8.dp).testTag("split_every")) { mode = 1 }
    if (mode == 1) STextField(every, { every = it.filter(Char::isDigit).take(4) }, stringResource(R.string.split_every_n),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
    V2Card(Icons.Outlined.ContentCut, stringResource(R.string.split_custom), stringResource(R.string.split_custom_sub), V2.Purple, mode == 2,
        Modifier.padding(vertical = 8.dp).testTag("split_custom")) { mode = 2 }
    if (mode == 2) STextField(custom, { custom = it }, stringResource(R.string.pages_range))
    if (groups != null) V2Result(Icons.Outlined.FilterNone, stringResource(R.string.split_you_get_v2, groups.size))
    else V2Note(stringResource(R.string.bad_range))
    V2Note(stringResource(R.string.split_folder_note))
    Spacer(Modifier.size(12.dp))
    V2Go(stringResource(R.string.split_go, groups?.size ?: 0), Icons.Outlined.ContentCut, Modifier.testTag("split_go"), enabled = groups != null && groups.isNotEmpty()) { tree.launch(null) }
}

/** 1.4.0: "Izdvoji stranice" — tap the pages, quick picks, or type; one PDF or one per part. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExtractV2(file: File, name: String, pages: Int, onSave: (File, String) -> Unit) {
    val c = LocalSignum.current
    val picked = remember(file) { mutableStateListOf<Int>() }
    var typed by remember { mutableStateOf("") }
    var separate by remember { mutableStateOf(false) }
    val thumbs = remember(file) { mutableStateListOf<Bitmap?>().apply { repeat(pages) { add(null) } } }
    var shown by remember(file) { mutableIntStateOf(minOf(pages, 24)) }
    LaunchedEffect(file, shown) {
        withContext(Dispatchers.IO) {
            runCatching {
                val geoms = PdfEngine.geoms(file)
                io.github.karlagathon.signumpdf.pdf.PageRenderer(file).use { r ->
                    for (i in 0 until shown) if (thumbs.getOrNull(i) == null) {
                        val g = geoms[i]; val w = 160; val h = (w * g.height / g.width).toInt().coerceIn(60, 320)
                        thumbs[i] = r.renderBlocking(i, w, h)
                    }
                }
            }
        }
    }
    fun setPicked(list: List<Int>) { picked.clear(); picked.addAll(list.distinct().sorted()) }
    V2Label(stringResource(R.string.extract_tap), trailing = stringResource(R.string.extract_n_chosen, picked.size))
    (0 until shown).chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { i ->
                val on = i in picked
                Box(Modifier.weight(1f).aspectRatio(0.72f).clip(RoundedCornerShape(8.dp)).background(Color.White)
                    .border(if (on) 3.dp else 1.dp, if (on) c.accent else c.cardOutline, RoundedCornerShape(8.dp))
                    .clickable { if (on) picked.remove(i) else setPicked(picked + i) }.testTag("extract_page_$i")) {
                    thumbs.getOrNull(i)?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    Text("${i + 1}", color = Color(0xFF555555), fontWeight = FontWeight.Bold, fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = .85f)).padding(horizontal = 5.dp))
                    if (on) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Check, null, tint = Color(0xFF111111), modifier = Modifier.size(15.dp))
                    }
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    if (shown < pages) io.github.karlagathon.signumpdf.ui.components.SButton(stringResource(R.string.extract_more_pages, pages - shown), { shown = minOf(pages, shown + 24) }, Modifier.fillMaxWidth())
    V2Label(stringResource(R.string.extract_quick))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        V2Chip(stringResource(R.string.extract_first), false, V2.Blue) { setPicked(picked + 0) }
        V2Chip(stringResource(R.string.extract_last), false, V2.Blue) { setPicked(picked + (pages - 1)) }
        V2Chip(stringResource(R.string.extract_all), false, V2.Green, Icons.Outlined.DoneAll) { setPicked((0 until pages).toList()) }
        V2Chip(stringResource(R.string.extract_even), false, V2.Purple) { setPicked((1 until pages step 2).toList()) }
        V2Chip(stringResource(R.string.extract_odd), false, V2.Purple) { setPicked((0 until pages step 2).toList()) }
        V2Chip(stringResource(R.string.extract_clear), false, V2.Red, Icons.Outlined.Close) { picked.clear() }
    }
    V2Label(stringResource(R.string.extract_or_type))
    STextField(typed, { t -> typed = t; PdfTools.parseRanges(t, pages)?.flatten()?.let { setPicked(it) } }, stringResource(R.string.pages_range))
    io.github.karlagathon.signumpdf.ui.components.SwitchRow(stringResource(R.string.extract_separate), stringResource(R.string.extract_separate_sub), separate) { separate = it }
    V2Result(Icons.Outlined.FileOpen, if (separate) stringResource(R.string.extract_get_many, picked.size) else stringResource(R.string.extract_get_one, picked.size))
    Spacer(Modifier.size(12.dp))
    val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { t ->
        t ?: return@rememberLauncherForActivityResult
        val list = picked.toList()
        App.launchBusy(App.str(R.string.applying)) {
            var ok = 0
            list.forEach { p ->
                withContext(Dispatchers.IO) {
                    val out = File(App.appCtx.cacheDir, "tmp/extract_${System.nanoTime()}.pdf").apply { parentFile?.mkdirs() }
                    PdfTools.extract(file, out, listOf(p))
                    if (writeIntoTree(t, FileIO.baseName(name) + "-p${p + 1}.pdf", out)) ok++
                    out.delete()
                }
            }
            App.toast(App.str(R.string.split_done, ok, list.size))
        }
    }
    V2Go(stringResource(R.string.extract_pages) + " · " + androidx.compose.ui.res.pluralStringResource(R.plurals.p159_pages, picked.size, picked.size), Icons.Outlined.FileOpen, Modifier.testTag("extract_go"), enabled = picked.isNotEmpty()) {
        if (separate) tree.launch(null)
        else App.launchBusy(App.str(R.string.applying)) {
            val out = File(App.appCtx.cacheDir, "tmp/extract_${System.nanoTime()}.pdf").apply { parentFile?.mkdirs() }
            withContext(Dispatchers.IO) { PdfTools.extract(file, out, picked.toList()) }
            onSave(out, FileIO.baseName(name) + "-extract.pdf")
        }
    }
}

/**
 * 1.4.0: "Smanji PDF" — three levels as colour cards with the real size measured on this file (computed in the
 * background, never guessed), a target-size row, what always stays, and a result screen with before/after.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompressV2(file: File, name: String, onSave: (File, String) -> Unit) {
    val c = LocalSignum.current
    val scope = rememberCoroutineScope()
    var level by remember { mutableStateOf(CompressLevel.BALANCED) }
    val sizes = remember(file) { mutableStateOf(mapOf<CompressLevel, Long>()) }
    val outs = remember(file) { mutableMapOf<CompressLevel, File>() }
    var target by remember { mutableStateOf<Long?>(null) }
    var typed by remember { mutableStateOf("") }
    var done by remember { mutableStateOf<File?>(null) }
    val before = file.length()
    LaunchedEffect(file) {
        // measure the three levels on the real file, one after another (biggest saving first is shown when ready)
        for (l in listOf(CompressLevel.BALANCED, CompressLevel.STRONG, CompressLevel.LOSSLESS)) {
            val f = File(App.appCtx.cacheDir, "tmp/cmp_${l.name}_${System.nanoTime()}.pdf").apply { parentFile?.mkdirs() }
            val ok = withContext(Dispatchers.IO) { runCatching { PdfTools.compress(file, f, l); true }.getOrDefault(false) }
            if (ok) { outs[l] = f; sizes.value = sizes.value + (l to f.length()) }
        }
    }
    fun mb(b: Long) = FileIO.human(b)
    @Composable fun est(l: CompressLevel) {
        val v = sizes.value[l]
        Column(horizontalAlignment = Alignment.End) {
            if (v == null) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = c.accent)
            else Text("~" + mb(minOf(v, before)), color = c.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        }
    }
    val d = done
    if (d != null) {
        val after = d.length()
        val pct = if (before > 0) ((before - after) * 100 / before).toInt() else 0
        Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(22.dp)).background(c.surface).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(V2.Green.copy(alpha = .2f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.CheckCircle, null, tint = V2.Green, modifier = Modifier.size(40.dp))
            }
            Text(stringResource(R.string.cmp_done), color = c.text, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, modifier = Modifier.padding(top = 10.dp))
            Text("−$pct %", color = V2.Green, fontWeight = FontWeight.Black, fontSize = 30.sp)
            listOf(stringResource(R.string.cmp_before) to before, stringResource(R.string.cmp_now) to after).forEachIndexed { i, (label, v) ->
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = c.text2, modifier = Modifier.size(width = 64.dp, height = 22.dp))
                    Box(Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(8.dp)).background(c.surface2)) {
                        Box(Modifier.fillMaxWidth(if (before > 0) (v.toFloat() / before).coerceIn(0.02f, 1f) else 1f).height(16.dp)
                            .clip(RoundedCornerShape(8.dp)).background(if (i == 0) c.muted else V2.Green))
                    }
                    Text(mb(v), color = if (i == 0) c.text else V2.Green, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
        Spacer(Modifier.size(12.dp))
        V2ActionRow {
            V2Action(Icons.Outlined.Visibility, stringResource(R.string.t_open), V2.Blue, Modifier.weight(1f)) {
                App.openFile(d, FileIO.baseName(name) + "-compressed.pdf") { App.go(Screen.Workspace(it.id, WsMode.VIEW)) }
            }
            V2Action(Icons.Outlined.Save, stringResource(R.string.save_as), V2.Gold, Modifier.weight(1f)) { onSave(d, FileIO.baseName(name) + "-compressed.pdf") }
            V2Action(Icons.Outlined.Share, stringResource(R.string.share), V2.Green, Modifier.weight(1f)) {
                runCatching {
                    val u = FileIO.shareUri(App.appCtx, d)
                    App.activity?.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND)
                        .setType("application/pdf").putExtra(android.content.Intent.EXTRA_STREAM, u).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
                }
            }
        }
        V2Note(stringResource(R.string.cmp_original_kept))
        if (level != CompressLevel.STRONG) V2Note(stringResource(R.string.cmp_not_enough), tint = V2.Orange)
        return
    }
    V2Label(stringResource(R.string.cmp_how))
    V2Card(Icons.Outlined.Diamond, stringResource(R.string.cmp_lossless), stringResource(R.string.cmp_lossless_sub), V2.Green,
        target == null && level == CompressLevel.LOSSLESS, Modifier.padding(bottom = 8.dp).testTag("cmp_lossless"), right = { est(CompressLevel.LOSSLESS) }, radio = false) { target = null; level = CompressLevel.LOSSLESS }
    V2Card(Icons.Outlined.Balance, stringResource(R.string.cmp_balanced), stringResource(R.string.cmp_balanced_sub), V2.Blue,
        target == null && level == CompressLevel.BALANCED, Modifier.padding(bottom = 8.dp).testTag("cmp_balanced"), badge = stringResource(R.string.cmp_recommended),
        right = { est(CompressLevel.BALANCED) }, radio = false) { target = null; level = CompressLevel.BALANCED }
    V2Card(Icons.Outlined.Compress, stringResource(R.string.cmp_strong), stringResource(R.string.cmp_strong_sub), V2.Orange,
        target == null && level == CompressLevel.STRONG, Modifier.testTag("cmp_strong"), right = { est(CompressLevel.STRONG) }, radio = false) { target = null; level = CompressLevel.STRONG }
    V2Label(stringResource(R.string.cmp_under))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(1, 2, 5).forEach { n ->
            io.github.karlagathon.signumpdf.ui.components.V2Tile("$n MB", null, target == n * 1_000_000L, Modifier.weight(1f), tint = V2.Purple) { target = n * 1_000_000L }
        }
    }
    STextField(typed, { t -> typed = t; t.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { target = (it * 1_000_000).toLong() } },
        stringResource(R.string.cmp_type_mb), Modifier.padding(top = 6.dp),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
    V2Label(stringResource(R.string.cmp_always))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        V2Chip(stringResource(R.string.cmp_keep_text), false, V2.Green, Icons.Outlined.TextFields) {}
        V2Chip(stringResource(R.string.cmp_keep_signatures), false, V2.Green, Icons.Outlined.Draw) {}
        V2Chip(stringResource(R.string.cmp_keep_links), false, V2.Green, Icons.Outlined.Link) {}
        V2Chip(stringResource(R.string.cmp_keep_original), false, V2.Green, Icons.Outlined.ShieldMoon) {}
    }
    Spacer(Modifier.size(14.dp))
    val est = target?.let { "≤ " + mb(it) } ?: sizes.value[level]?.let { "~" + mb(minOf(it, before)) }
    V2Go(if (est != null) stringResource(R.string.cmp_go_to, est) else stringResource(R.string.compress), Icons.Outlined.Compress, Modifier.testTag("cmp_go")) {
        val t = target
        App.launchBusy(App.str(R.string.compressing)) {
            val out = if (t != null) {
                val dir = File(App.appCtx.cacheDir, "tmp/target_${System.nanoTime()}").apply { mkdirs() }
                val r = PdfTools.compressToTarget(file, dir, t)
                if (r.file == null) { App.toast(App.str(if (r.bytes <= t) R.string.target_already else R.string.target_missed)); null } else r.file
            } else outs[level] ?: File(App.appCtx.cacheDir, "tmp/cmp_${System.nanoTime()}.pdf").also { f ->
                withContext(Dispatchers.IO) { f.parentFile?.mkdirs(); PdfTools.compress(file, f, level) }
            }
            if (out != null) {
                if (out.length() >= before) App.toast(App.str(R.string.compress_no_gain, mb(before), mb(out.length())))
                else done = out
            }
        }
    }
}
