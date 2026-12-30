package io.github.karlagathon.signumpdf.ui.scan

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.DocumentSession
import io.github.karlagathon.signumpdf.data.HistoryLabel
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.diagnostics.Diagnostics
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.scan.PageGap159
import io.github.karlagathon.signumpdf.scan.ScanSession
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.v159.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 1.5.9: what happens between scanning and saving. Apart from ScanScreen on purpose: one function of that size is refused by Android (VerifyError). */
@Stable
internal class Flow159 {
    /** the pages that were unticked — they stay in the scan and are only not saved or shared */
    var off by mutableStateOf(setOf<String>())
    var open by mutableStateOf(false)
    var where by mutableStateOf(false)
    var last by mutableStateOf<Target159?>(null)
    var place by mutableStateOf<DocumentSession?>(null)
    /** a page number that is printed on the papers but was not scanned, the one the user does not want to hear of, and the one that is taken now */
    var gap by mutableStateOf<PageGap159.Gap?>(null)
    var gapOff by mutableStateOf("")
    var wanted by mutableStateOf<Int?>(null)
    /** the reader for QR codes; closing it leads back to the pictures */
    var qr by mutableStateOf(false)
    var qrLast by mutableStateOf(false)
    val read = HashMap<String, PageGap159.No?>()
    val gapNow get() = gap?.takeIf { it.missing.toString() != gapOff }
    private fun files(pages: List<ScanPage>) = pages.map { it.file.absolutePath }
    fun keys(pages: List<ScanPage>) = Left159.keys(files(pages))
    fun taken(pages: List<ScanPage>) = Left159.taken(files(pages), off)
    /** null = all of them */
    fun part(pages: List<ScanPage>): Set<Int>? = taken(pages).takeIf { it.size < pages.size }
    fun screen(pages: List<ScanPage>, card: Boolean) = place != null || where || (open && pages.size > 1 && !card)
    companion object { val Saver = listSaver<Flow159, Any>({ listOf(ArrayList(it.off), it.open, it.gapOff, it.wanted ?: 0, it.gap?.of ?: 0, ArrayList(it.gap?.seen.orEmpty())) }, { l -> Flow159().apply {
        @Suppress("UNCHECKED_CAST") run { off = (l[0] as List<String>).toSet(); open = l[1] as Boolean; gapOff = l[2] as String
            // the camera is open for one missing page while the phone is turned: it still belongs to its own place
            val n = l[3] as Int; val seen = l[5] as List<Int>; if (n > 0 && seen.isNotEmpty()) { wanted = n; gap = PageGap159.Gap(listOf(n), l[4] as Int, seen) } } } }) }
}

/** a document in SIGNUM's own folder can be written as well, although no other app says so */
private fun own159(u: Uri) = u.scheme == "file" && u.path?.let { File(it).canWrite() } == true

/** the document that was used last, and the printed page numbers: both looked for in the background */
@Composable
internal fun Flow159Work(f: Flow159, pages: List<ScanPage>, busy: Int, adding: Boolean) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        f.last = withContext(Dispatchers.IO) { Prefs.recents.filter { it.mime == "application/pdf" }.take(6).firstNotNullOfOrNull { r -> runCatching {
            val u = Uri.parse(r.uri); val m = FileIO.meta(ctx, u)
            if (!(m.writable || own159(u)) || ctx.contentResolver.openInputStream(u)?.use { it.read() } != '%'.code) null else Target159(r.uri, r.name.removeSuffix(".pdf"), Prefs.pageCount151(r.uri)) }.getOrNull() } }
    }
    // only until the first page without a number: then nobody can know what is missing
    LaunchedEffect(pages, busy) {
        if (busy > 0 || pages.size !in 2..80 || adding || pages.any { it.kind != ScanKind.DOCUMENT }) { f.gap = null; return@LaunchedEffect }
        kotlinx.coroutines.delay(700)
        val list = ArrayList<PageGap159.No?>()
        for (p in pages) {
            val key = p.file.absolutePath + "|" + p.crop.contentHashCode() + "|" + p.rotation + "|" + p.own
            if (key !in f.read) f.read[key] = withContext(Dispatchers.Default) { runCatching { number159(p) }.getOrNull() }
            val n = f.read[key]; if (n == null) { f.gap = null; return@LaunchedEffect }
            list += n
        }
        f.gap = PageGap159.of(list)
    }
}

/** the page number printed at the top or the bottom of a scanned paper; null = none, or not certain */
private suspend fun number159(page: ScanPage): PageGap159.No? {
    val b = renderScanPage(page, 1700)?.bitmap ?: return null
    try {
        val h = b.height; val lines = io.github.karlagathon.signumpdf.ocr.OcrEngine.recognize(b, 1f).lines
        return PageGap159.read(lines.filter { val y = (it.box.top + it.box.bottom) / 2; y < h * .14f || y > h * .84f }.map { it.text })
    } finally { b.recycle() }
}

@Composable
internal fun BoxScope.Wanted159(f: Flow159) {
    val n = f.wanted ?: return
    Numbers159(f.gap?.of ?: n, n, Modifier.align(Alignment.TopCenter)
        .then(if (io.github.karlagathon.signumpdf.ui.components.fit157().low) Modifier.padding(top = 8.dp) else Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(top = 100.dp)))
}

@Composable
internal fun GapPlate159(f: Flow159, idle: Boolean, onTake: (Int) -> Unit) {
    val gap = f.gapNow ?: return
    Plate159(Icons.Outlined.FindInPage, stringResource(R.string.d159_missing, gap.missing.first()), stringResource(R.string.d159_missing_sub), "gap159", Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), onClick = { if (idle) onTake(gap.missing.first()) }) {
        Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button) { f.gapOff = gap.missing.toString() }.testTag("gap159_close"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color(0xFFC9C5BC), modifier = Modifier.size(22.dp)) }
    }
}

/** the pages go into [target] before page [at]; the document is saved, and the step can be undone in it */
private fun addAt159(f: Flow159, pages: List<ScanPage>, target: DocumentSession, at: Int, ctx: android.content.Context) {
    val part = f.part(pages); val snapshot = part?.let { o -> pages.filterIndexed { i, _ -> i in o } } ?: pages
    App.launchBusy(App.str(R.string.saving), Diagnostics.Operation.SCAN_SAVE) {
        val temp = File.createTempFile("scan_add_", ".pdf", ctx.cacheDir); val joined = File.createTempFile("scan_join_", ".pdf", ctx.cacheDir)
        try {
            withContext(Dispatchers.IO) { writeScanPdf(snapshot, temp, scanLayout()) }
            val n = target.geoms.size
            if (at >= n) target.commitNative(label = HistoryLabel(R.string.history_scan_added)) { a, b -> PdfTools.merge(listOf(a, temp), b) }
            else target.commitPages(ctx) { a, b ->
                PdfTools.merge(listOf(a, temp), joined)
                val all = PdfEngine.withDoc(joined) { it.numberOfPages }
                PdfTools.reorder(joined, b, (0 until at) + (n until all) + (at until n))
            }
        } finally { temp.delete(); joined.delete() }
        target.lastPage = at
        // the document on the phone is written at once; what it was before is kept as a version
        val u = target.sourceUri
        if (u != null && (target.sourceWritable || own159(u))) runCatching {
            val out = target.protectedCopy(ctx, !Prefs.flattenOnSave)
            try { withContext(Dispatchers.IO) {
                PdfEngine.withDoc(out) { require(it.numberOfPages == target.geoms.size) }
                io.github.karlagathon.signumpdf.data.Versions.keep(ctx, u); FileIO.writeToUri(ctx, out, u) } } finally { out.delete() }
            target.markSaved()
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; App.fail(it) }
        f.place = null
        App.toast(App.str(R.string.scan_pages_added, snapshot.size))
        val to = Screen.Workspace(target.id, WsMode.VIEW)
        if (part == null) { ScanSession.clear(ctx); App.home(); App.go(to) } else { f.open = false; App.go(to) }
    }
}

/** the choice of pages, "Where should it be saved?" and the place in a document — each one fills the screen */
@Composable
internal fun Flow159Screens(f: Flow159, pages: List<ScanPage>, enabled: Boolean, onNew: () -> Unit, onKeep: (List<ScanPage>) -> Unit, onUndo: () -> Unit, onShare: () -> Unit, onSave: () -> Unit, onContinue: () -> Unit) {
    val ctx = LocalContext.current; val taken = f.taken(pages)
    fun target(u: Uri) = App.openDocument(u) { s ->
        if (s.info?.canModify != true || s.info?.encrypted == true) { App.toast(App.str(R.string.d159_locked_doc)); Sessions.close(s.id) } else { f.where = false; f.place = s } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) target(u) }
    val s = f.place; val l = f.last
    if (s != null) Place159(s, taken.size, { k -> taken.sorted().getOrNull(k)?.let { pageThumb(pages[it]) } }, { addAt159(f, pages, s, it, ctx) }) { f.place = null; Sessions.close(s.id); f.where = true }
    else if (f.where) Where159(taken.size, l, { f.where = false; onNew() }, { l?.let { target(Uri.parse(it.uri)) } }, { pick.launch(arrayOf("application/pdf")) }) { f.where = false; onNew() }
    else {
        val keys = f.keys(pages)
        Pages159(pages.size, taken, enabled, { i -> pages.getOrNull(i)?.let { pageThumb(it, 320) } }, big = { i, close -> val b = pages.getOrNull(i)?.let { pageThumb(it, 2000) }; if (b != null) ZoomImage(b, i) { close() } },
            onToggle = { i -> f.off = if (keys[i] in f.off) f.off - keys[i] else f.off + keys[i] }, onAll = { f.off = emptySet() }, onNone = { f.off = keys.toSet() },
            onThrow = { val gone = pages.size - taken.size; onKeep(pages.filterIndexed { i, _ -> i in taken }); f.off = emptySet(); App.toastAction(App.str(R.string.d153_pages_removed, gone), App.str(R.string.undo)) { onUndo() } },
            onShare = onShare, onSave = onSave, onContinue = { f.open = false; onContinue() }) { f.open = false }
    }
}
