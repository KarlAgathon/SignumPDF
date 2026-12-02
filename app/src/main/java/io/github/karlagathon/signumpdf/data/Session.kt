package io.github.karlagathon.signumpdf.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.DocInfo
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageGeom
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfPasswordException
import io.github.karlagathon.signumpdf.sign.SignatureVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class HistoryLabel(val resource: Int, val page: Int? = null, val detail: String? = null)

class HistEntry(val rev: File, val overlays: List<Overlay>, val label: HistoryLabel = HistoryLabel(R.string.history_document_edit))

/**
 * One open document: the original (never touched), a chain of working revisions (real PDF files written by the
 * engine), placed-but-not-yet-written objects (overlays) and an undo/redo history over both.
 * Writes are serialized per document by [mutex]; edit, print and share never race.
 */
class DocumentSession(
    val id: String,
    val dir: File,
    val sourceUri: Uri?,
    name: String,
    var sourceWritable: Boolean,
    var password: String?,
) {
    /** Opened from Signum's private Recents copy because the original was no longer reachable. */
    var openedFromCopy = false

    var name by mutableStateOf(name)
    val history = mutableStateListOf<HistEntry>()
    var pointer by mutableIntStateOf(0)
        private set
    var savedPointer by mutableIntStateOf(0)
    var geoms by mutableStateOf<List<PageGeom>>(emptyList())
        private set
    var info by mutableStateOf<DocInfo?>(null)
    var renderer by mutableStateOf<PageRenderer?>(null)
        private set
    var lastPage by mutableIntStateOf(0)
    val mutex = Mutex()
    private var revCounter = 0

    val current: HistEntry get() = history[pointer]
    val dirty: Boolean get() = pointer != savedPointer
    val canUndo get() = pointer > 0
    val canRedo get() = pointer < history.size - 1

    fun newRevFile(): File { while (File(dir, "rev_$revCounter.pdf").exists()) revCounter++; return File(dir, "rev_${revCounter++}.pdf") }

    suspend fun reload(file: File) = withContext(Dispatchers.IO) {
        val g = PdfEngine.geoms(file)
        val inf = runCatching { PdfEngine.info(file) }.getOrNull()
        val r = PageRenderer(file)
        val old = renderer
        withContext(Dispatchers.Main) { geoms = g; info = inf ?: info; renderer = r }
        old?.close()
    }

    /** Runs a real engine operation on the current revision and pushes the result as a new revision. */
    suspend fun commitNative(
        removeOverlay: String? = null,
        label: HistoryLabel = HistoryLabel(R.string.history_document_edit),
        op: (src: File, out: File) -> Unit,
    ) = mutex.withLock {
        val out = newRevFile()
        val n = withContext(Dispatchers.IO) { op(current.rev, out); PdfEngine.geoms(out).size }
        val keep = current.overlays.filter { it.page < n && it.id != removeOverlay }
        push(HistEntry(out, keep, label))
        reload(out)
    }

    fun setOverlays(list: List<Overlay>) {
        val prior = current.overlays
        if (prior == list) return
        val added = list.firstOrNull { item -> prior.none { it.id == item.id } }
        val removed = prior.firstOrNull { item -> list.none { it.id == item.id } }
        val changed = list.firstOrNull { item -> prior.any { it.id == item.id && it != item } }
        val item = added ?: removed ?: changed
        val resource = when {
            added?.kind == OverlayKind.SIGNATURE -> R.string.history_signature_added
            added?.kind == OverlayKind.TEXT -> R.string.history_text_added
            removed != null -> R.string.object_removed
            added != null -> R.string.history_object_added
            else -> R.string.history_document_edit
        }
        push(HistEntry(current.rev, list, HistoryLabel(resource, item?.page, added?.text?.takeIf { it.isNotBlank() }?.take(40))))
    }

    private fun push(e: HistEntry) {
        while (history.size > pointer + 1) history.removeAt(history.size - 1)
        if (savedPointer > pointer) savedPointer = -1
        history.add(e)
        if (history.size > 31) {
            history.removeAt(0)
            if (savedPointer >= 0) savedPointer--
        }
        pointer = history.size - 1
        persistDraft()
    }

    fun undoSteps(): List<HistoryLabel> = history.subList(1, pointer + 1).asReversed().map { it.label }
    fun redoSteps(): List<HistoryLabel> = history.subList(pointer + 1, history.size).map { it.label }

    suspend fun undo(count: Int = 1) = moveHistory(-count)
    suspend fun redo(count: Int = 1) = moveHistory(count)

    private suspend fun moveHistory(delta: Int) = mutex.withLock {
        val target = (pointer + delta).coerceIn(0, history.lastIndex)
        if (target != pointer) {
            val next = history[target].rev
            if (next != current.rev) reload(next)
            pointer = target
            persistDraft()
        }
    }

    fun markSaved() { savedPointer = pointer; persistDraft() }

    fun persistDraft() {
        runCatching {
            val o = JSONObject()
                .put("uri", sourceUri?.toString() ?: "")
                .put("name", name)
                .put("w", sourceWritable)
                .put("rev", current.rev.name)
                .put("dirty", dirty)
                .put("t", System.currentTimeMillis())
                .put("ov", JSONArray().apply { current.overlays.forEach { put(it.toJson()) } })
            val tmp = File(dir, "draft.json.tmp")
            tmp.writeText(o.toString())
            tmp.renameTo(File(dir, "draft.json"))
        }
    }

    /** Builds the file that Save / Print / Share use: the current revision with all placed objects written in. */
    suspend fun exportCurrent(ctx: Context, stampSignatures: Boolean, encryptWith: String? = null): File = mutex.withLock {
        withContext(Dispatchers.IO) {
            val dirOut = File(ctx.cacheDir, "export").apply { mkdirs() }
            val out = File(dirOut, "${id}_${System.nanoTime()}.pdf")
            val e0 = current
            val e = HistEntry(e0.rev, e0.overlays.filter { it.kind != OverlayKind.REDACT })
            if (e.overlays.isEmpty() && encryptWith == null) {
                e.rev.copyTo(out, overwrite = true)
            } else {
                val bitmaps = HashMap<String, Bitmap?>()
                PdfEngine.export(e.rev, out, e.overlays, { o ->
                    bitmaps.getOrPut(o.id + o.ref) {
                        when (o.kind) {
                            OverlayKind.SIGNATURE -> SignatureVault.loadBitmap(o.ref)
                            OverlayKind.IMAGE -> PdfEngine.decodeBitmapFile(o.ref)
                            else -> null
                        }
                    }
                }, stampSignatures, encryptWith = encryptWith)
            }
            out
        }
    }

    fun close() {
        renderer?.close()
        dir.deleteRecursively()
    }
}

sealed class OpenResult {
    data class Ok(val session: DocumentSession) : OpenResult()
    data class NeedPassword(val pending: PendingOpen) : OpenResult()
    data class Error(val reason: String) : OpenResult()
}

class PendingOpen(val dir: File, val uri: Uri?, val name: String, val writable: Boolean, val source: File, val fromCopy: Boolean = false)

object Sessions {
    private val map = HashMap<String, DocumentSession>()
    fun get(id: String) = map[id]
    private fun root(ctx: Context) = File(ctx.filesDir, "drafts").apply { mkdirs() }

    suspend fun open(ctx: Context, uri: Uri): OpenResult = withContext(Dispatchers.IO) {
        val m = FileIO.meta(ctx, uri)
        val id = UUID.randomUUID().toString().take(12)
        val dir = File(root(ctx), id).apply { mkdirs() }
        val src = File(dir, "source.pdf")
        RecentCopies.init(ctx)
        var fromCopy = false
        val knownPath = Prefs.recents.firstOrNull { it.uri == uri.toString() }?.path
        try {
            FileIO.copyToFile(ctx, uri, src)
        } catch (e: Exception) {
            // the sharing app's temporary permission has expired: the real file (with all-files access), else
            // Signum's private copy
            val real = knownPath?.let { File(it) }?.takeIf { FileIO.allFiles() && it.canRead() && it.length() > 0 }
            val copy = RecentCopies.fileFor(uri.toString())
            when {
                real != null -> real.copyTo(src, overwrite = true)
                copy != null && copy.exists() && copy.length() > 0 -> { copy.copyTo(src, overwrite = true); fromCopy = true }
                else -> { dir.deleteRecursively(); return@withContext OpenResult.Error("read") }
            }
        }
        if (!FileIO.looksLikePdf(src)) { dir.deleteRecursively(); return@withContext OpenResult.Error("notpdf") }
        if (!fromCopy) { FileIO.persist(ctx, uri); RecentCopies.remember(ctx, uri, src) }
        val recentName = Prefs.recents.firstOrNull { it.uri == uri.toString() }?.name
        val pending = PendingOpen(dir, uri, (if (fromCopy && recentName != null) recentName else m.name).let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }, m.writable && !fromCopy, src, fromCopy)
        if (PdfEngine.needsPassword(src)) return@withContext OpenResult.NeedPassword(pending)
        Prefs.addRecent(RecentDoc(uri.toString(), pending.name, m.size, "application/pdf", System.currentTimeMillis(), FileIO.realPath(ctx, uri) ?: knownPath))
        finish(pending, null)
    }

    suspend fun openFile(ctx: Context, file: File, name: String): OpenResult = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString().take(12)
        val dir = File(root(ctx), id).apply { mkdirs() }
        val src = File(dir, "source.pdf"); file.copyTo(src, overwrite = true)
        val p = PendingOpen(dir, null, name, false, src)
        if (PdfEngine.needsPassword(src)) return@withContext OpenResult.NeedPassword(p)
        finish(p, null)
    }

    suspend fun unlock(p: PendingOpen, password: String): OpenResult = withContext(Dispatchers.IO) {
        try { finish(p, password) } catch (e: PdfPasswordException) { OpenResult.NeedPassword(p) }
    }

    private suspend fun finish(p: PendingOpen, password: String?): OpenResult {
        val rev0 = File(p.dir, "rev_0.pdf")
        try {
            if (password != null) PdfEngine.decryptTo(p.source, password, rev0) else {
                // also validates that the engine can parse it
                PdfEngine.withDoc(p.source) { require(it.numberOfPages > 0) }
                p.source.copyTo(rev0, overwrite = true)
            }
        } catch (e: PdfPasswordException) {
            throw e
        } catch (e: Throwable) {
            p.dir.deleteRecursively(); return OpenResult.Error("damaged")
        }
        val s = DocumentSession(p.dir.name, p.dir, p.uri, p.name, p.writable, password)
        s.openedFromCopy = p.fromCopy
        s.history.add(HistEntry(rev0, emptyList()))
        try { s.reload(rev0) } catch (e: Throwable) { p.dir.deleteRecursively(); return OpenResult.Error("render") }
        s.persistDraft()
        map[s.id] = s
        return OpenResult.Ok(s)
    }

    fun close(id: String) { map.remove(id)?.close() }

    data class DraftInfo(val id: String, val name: String, val time: Long)

    fun recoverable(ctx: Context): List<DraftInfo> = root(ctx).listFiles().orEmpty().mapNotNull { d ->
        if (map.containsKey(d.name)) return@mapNotNull null
        val f = File(d, "draft.json")
        if (!f.exists()) { d.deleteRecursively(); return@mapNotNull null }
        runCatching {
            val o = JSONObject(f.readText())
            if (!o.optBoolean("dirty")) { d.deleteRecursively(); null } else DraftInfo(d.name, o.optString("name"), o.optLong("t"))
        }.getOrNull()
    }

    suspend fun recover(ctx: Context, id: String): DocumentSession? = withContext(Dispatchers.IO) {
        val d = File(root(ctx), id)
        runCatching {
            val o = JSONObject(File(d, "draft.json").readText())
            val rev = File(d, o.getString("rev"))
            val uri = o.optString("uri").takeIf { it.isNotEmpty() }?.let { Uri.parse(it) }
            val s = DocumentSession(id, d, uri, o.optString("name", "document.pdf"), o.optBoolean("w"), null)
            val ov = o.optJSONArray("ov") ?: JSONArray()
            s.history.add(HistEntry(rev, (0 until ov.length()).map { Overlay.fromJson(ov.getJSONObject(it)) }))
            s.savedPointer = -1
            s.reload(rev)
            map[id] = s
            s
        }.getOrNull()
    }

    fun discard(ctx: Context, id: String) { File(root(ctx), id).deleteRecursively() }
}
