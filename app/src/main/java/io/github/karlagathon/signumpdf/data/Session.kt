package io.github.karlagathon.signumpdf.data

import io.github.karlagathon.signumpdf.io.replaceDurably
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
import io.github.karlagathon.signumpdf.pdf.PdfExtra
import io.github.karlagathon.signumpdf.pdf.PdfPasswordException
import io.github.karlagathon.signumpdf.sign.SignatureVault
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class ProtectionUnavailable : Exception()
enum class DocumentAccess { MODIFY, ANNOTATE, FILL, PRINT, COPY, OWNER }

fun DocInfo.allows(action: DocumentAccess) = when (action) {
    DocumentAccess.MODIFY -> canModify
    DocumentAccess.ANNOTATE -> canAnnotate
    DocumentAccess.FILL -> canFill
    DocumentAccess.PRINT -> canPrint
    DocumentAccess.COPY -> canCopy
    DocumentAccess.OWNER -> owner
}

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
    var interruptedWriteRecovered = false
    val originalFile get() = File(dir, "source.pdf")
    internal var originalInfo: DocInfo? = null
    val pendingRedaction get() = current.overlays.any { it.kind == OverlayKind.REDACT }
    var partialHistory by mutableStateOf(false)
    // ---- 1.8.5: bookmarks. They live on the phone at once and are written into the PDF with the next Save, Share or Print
    private var inPdf185 by mutableStateOf<List<Int>>(emptyList())
    private var loose185 by mutableStateOf<List<Int>?>(null)
    /** the marks of every revision whose pages were moved: Undo brings them back too */
    private val moved185 = HashMap<String, List<Int>>()
    val marks185: List<Int> get() = ((if (sourceUri != null) Prefs.marks185(sourceUri.toString()) else loose185) ?: inPdf185).let { l -> if (geoms.isEmpty()) l else l.filter { it < geoms.size } }
    /** a certificate signature must not be broken: there the bookmarks stay on the phone */
    val marksStay185: Boolean get() = (originalInfo ?: info)?.let { it.hasSignatures || !it.canModify } ?: true
    val marksChanged185: Boolean get() = !marksStay185 && marks185 != inPdf185
    fun setMarks185(l: List<Int>) { if (sourceUri != null) Prefs.putBookmarks180(sourceUri.toString(), l) else loose185 = l }
    internal fun readMarks185(rev: File, known: List<Int>? = null) { inPdf185 = known ?: runCatching { io.github.karlagathon.signumpdf.pdf.PdfExtra.marks(rev) }.getOrDefault(emptyList()) }
    /** [src] with the bookmarks as they are now, or null when they are in it already */
    private fun withMarks185(src: File): File? {
        if (marksStay185 || (marks185.isEmpty() && inPdf185.isEmpty())) return null
        val out = File(src.parentFile, "marks_${System.nanoTime()}.pdf")
        return try { if (io.github.karlagathon.signumpdf.pdf.PdfExtra.marks(src) == marks185) null else { val ctx = io.github.karlagathon.signumpdf.ui.App
            io.github.karlagathon.signumpdf.pdf.PdfExtra.writeMarks(src, out, marks185, ctx.str(R.string.outline)) { n -> ctx.str(R.string.page_n, n) }; out } } catch (e: Exception) { out.delete(); null }
    }
    val originalRevision get() = current.rev.name == "rev_0.pdf" && current.overlays.isEmpty()

    fun requireAccess(access: DocumentAccess) {
        if ((originalInfo ?: info)?.allows(access) != true) throw SecurityException()
    }

    fun requireReadableOutput() {
        check(!pendingRedaction) { "Pending redaction" }
    }


    var name by mutableStateOf(name)
    val history = mutableStateListOf<HistEntry>()
    var pointer by mutableIntStateOf(0)
        internal set
    var savedPointer by mutableIntStateOf(0)
    var geoms by mutableStateOf<List<PageGeom>>(emptyList())
        private set
    var info by mutableStateOf<DocInfo?>(null)
    var renderer by mutableStateOf<PageRenderer?>(null)
        private set
    var lastPage by mutableIntStateOf(0)
    /** 1.5.7: the remembered way of reading was already opened by itself for this document */
    var wayOpened157 = false
    /** 1.8.2: the view this document lives in (chosen under View); there Back closes the document. null = the document itself */
    var home182: io.github.karlagathon.signumpdf.ui.Screen? = null
    /** 1.8.2: the document was on the screen once; from then on no view opens by itself (never away from signing or editing) */
    var seen182 = false
    /** 1.8.2: Back in that view with unsaved changes: the document asks whether they are kept */
    var askClose182 = false
    /** 1.8.3: how far the golden line was when the document was open; Smart Read, which follows by itself, goes on from there (read once) */
    var lead183 = 0f
    /**
     * 1.8.3 (approved 28.12.2026): the text Smart Read prepared stays as long as the document is open, and only for the same words: every version it
     * belongs to is named here (a mark of Smart Read itself changes no word). A phone that runs short of memory may take it at any time.
     */
    private var smartText183: java.lang.ref.SoftReference<List<io.github.karlagathon.signumpdf.read.ReadBlock>>? = null
    private val smartOf183 = HashSet<String>()
    private fun smartKey183() = current.rev.let { it.name + ":" + it.length() }
    @Synchronized fun keepSmart183(text: List<io.github.karlagathon.signumpdf.read.ReadBlock>) { smartOf183.clear(); smartOf183 += smartKey183(); smartText183 = java.lang.ref.SoftReference(text) }
    @Synchronized fun sameWords183() { if (smartText183 != null) smartOf183 += smartKey183() }
    /** null = it has to be prepared; its pictures lie in the cache, which Android may empty */
    @Synchronized fun smart183(): List<io.github.karlagathon.signumpdf.read.ReadBlock>? = if (smartKey183() !in smartOf183) null
        else smartText183?.get()?.takeIf { t -> t.all { (it.image?.isFile ?: true) && (it.icon?.isFile ?: true) } }
    @Synchronized fun forgetSmart183() { smartOf183.clear(); smartText183 = null }
    val mutex = Mutex()
    private var revCounter = 0

    val current: HistEntry get() = history[pointer]
    val dirty: Boolean get() = pointer != savedPointer
    val canUndo get() = pointer > 0
    val canRedo get() = pointer < history.size - 1

    /** 1.4.6 item 2: Signum's objects written into [file] are taken out again as live objects (file updated in place) */
    internal fun liftLive(file: File): List<Overlay> = runCatching {
        val clean = File(dir, "lift_${System.nanoTime()}.pdf")
        PdfEngine.liftSignumObjects(file, clean, File(dir, "lifted")) { id ->
            runCatching { io.github.karlagathon.signumpdf.sign.SignatureVault.loadBitmap(id) != null }.getOrDefault(false) }
            .also { if (it.isNotEmpty()) clean.copyTo(file, overwrite = true); clean.delete() }
    }.getOrDefault(emptyList())

    fun newRevFile(): File { while (File(dir, "rev_$revCounter.pdf").exists()) revCounter++; return File(dir, "rev_${revCounter++}.pdf") }

    /** only while a document opens; the same step inside a saving job says nothing about it */
    private fun step183(v: Float) { Progress183.here?.takeIf { it.kind == Kind183.OPEN }?.reach(v) }
    /** what is known of one file after it was read once; [view] = the copy that is only drawn, or null when none is needed */
    internal class Read185(val pages: List<PageGeom>, val facts: DocInfo?, val view: File?)
    /** 1.8.5: everything the screen needs in one go; each of these questions read the whole file for itself before */
    private fun readOnce185(file: File): Read185 = PdfEngine.withDoc(file) { d ->
        val g = PdfEngine.geoms(d); step183(.88f); val i = runCatching { PdfEngine.info(d) }.getOrNull(); step183(.91f)
        // it changes what was read, so it comes last
        Read185(g, i, runCatching { io.github.karlagathon.signumpdf.pdf.PdfTools.displayCopy(d, file) }.getOrNull()) }
    /** [known]: exactly this file, read a moment ago */
    internal suspend fun reload(file: File, known: Read185? = null) = withContext(Dispatchers.IO) {
        val k = known ?: readOnce185(file); val g = k.pages; val inf = k.facts; step183(.98f)
        val r = PageRenderer(file) { k.view }
        val old = renderer
        withContext(Dispatchers.Main) { geoms = g; info = originalInfo?.let { policy -> inf?.copy(encrypted = policy.encrypted, canModify = policy.canModify, canCopy = policy.canCopy, canAnnotate = policy.canAnnotate, canFill = policy.canFill, canPrint = policy.canPrint, owner = policy.owner) ?: policy } ?: inf; renderer = r }
        old?.close()
    }

    /** Runs a real engine operation on the current revision and pushes the result as a new revision. */
    suspend fun commitNative(
        removeOverlay: String? = null,
        label: HistoryLabel = HistoryLabel(R.string.history_document_edit),
        access: DocumentAccess = DocumentAccess.MODIFY,
        op: (src: File, out: File) -> Unit,
    ) = mutex.withLock {
        requireAccess(access)
        val out = newRevFile()
        val n = try { withContext(Dispatchers.IO) { op(current.rev, out); PdfEngine.geoms(out).size } }
        catch (failure: Throwable) { out.delete(); throw failure }
        val keep = current.overlays.filter { it.page < n && it.id != removeOverlay }
        push(HistEntry(out, keep, label))
        reload(out)
    }

    /** 1.5.9: a picture leaves the page and is there again as an object, in one step; null = nothing was changed */
    suspend fun commitLift159(label: HistoryLabel, op: (src: File, out: File) -> Overlay?): Pair<HistEntry, Overlay>? = mutex.withLock {
        requireAccess(DocumentAccess.MODIFY)
        val out = newRevFile()
        val o = withContext(Dispatchers.IO) { runCatching { op(current.rev, out)?.takeIf { PdfEngine.geoms(out).size == geoms.size } }.getOrNull() }
        if (o == null) { out.delete(); return@withLock null }
        val e = HistEntry(out, current.overlays + o, label)
        push(e); reload(out); e to o
    }

    /** it was only looked at, nothing moved: the document is what it was, without a step in Undo and without "unsaved changes" */
    suspend fun takeBack159(e: HistEntry) = mutex.withLock {
        if (history.lastOrNull() !== e || current !== e || pointer < 1) return@withLock
        reload(history[pointer - 1].rev); pointer -= 1; history.removeAt(history.size - 1); persistDraft()
    }

    /** Page reordering uses the visible revision so placed objects move with their original page. */
    suspend fun commitPages(ctx: Context, op: (File, File) -> Unit) = mutex.withLock {
        requireAccess(DocumentAccess.MODIFY)
        requireReadableOutput()
        val out = newRevFile()
        withContext(Dispatchers.IO) {
            val source = renderRevision(ctx, current, true, null)
            try {
                op(source, out)
                PdfEngine.withDoc(out) { require(it.numberOfPages > 0) }
            } catch (failure: Throwable) {
                out.delete()
                throw failure
            } finally { source.delete() }
        }
        // 1.4.6 item 2: page operations no longer swallow the placed objects — they come back as live objects
        val before = current.rev.name; val had = marks185
        val lifted = withContext(Dispatchers.IO) { liftLive(out) }
        val now = if (had.isEmpty() || marksStay185) had else withContext(Dispatchers.IO) { runCatching { io.github.karlagathon.signumpdf.pdf.PdfExtra.marks(out) }.getOrDefault(had) }
        push(HistEntry(out, lifted))
        // a bookmark goes along with its page, also back again with Undo
        if (now != had) { moved185[before] = had; moved185[out.name] = now }
        reload(out)
        if (now != had) setMarks185(now)
    }

    fun setOverlays(list: List<Overlay>) {
        val prior = current.overlays
        if (prior == list) return
        requireAccess(DocumentAccess.MODIFY)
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
        // 1.4.4 (owner's package): at least 100 undoable steps per open document
        if (history.size > MAX_HISTORY + 1) {
            history.removeAt(0)
            if (savedPointer >= 0) savedPointer--
        }
        pointer = history.size - 1
        persistDraft()
    }

    companion object { const val MAX_HISTORY = 100 }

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
            moved185[next.name]?.let { if (it != marks185) setMarks185(it) }
            persistDraft()
        }
    }

    fun markSaved() { savedPointer = pointer; if (!marksStay185) inPdf185 = marks185; persistDraft() }

    var draftWriteFailed by mutableStateOf(false)
        private set

    private val draftScope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO + kotlinx.coroutines.SupervisorJob())
    private val writes = kotlinx.coroutines.channels.Channel<DraftSnapshot>(kotlinx.coroutines.channels.Channel.CONFLATED)
    private val draftLock = Any()
    @Volatile private var closed = false

    private data class DraftSnapshot(val uri: String, val name: String, val writable: Boolean,
        val fromCopy: Boolean, val history: List<HistEntry>, val index: Int, val saved: Int, val time: Long)

    private val writer = draftScope.launch {
        for (snapshot in writes) synchronized(draftLock) {
            if (!closed) try {
                fun encode(entry: HistEntry) = JSONObject().put("rev", entry.rev.name)
                    .put("ov", JSONArray().apply { entry.overlays.forEach { put(it.toJson()) } })
                val data = encode(snapshot.history[snapshot.index]).put("uri", snapshot.uri)
                    .put("name", snapshot.name).put("w", snapshot.writable).put("fromCopy", snapshot.fromCopy)
                    .put("dirty", snapshot.index != snapshot.saved).put("t", snapshot.time)
                    .put("version", 2).put("pointer", snapshot.index).put("saved", snapshot.saved)
                    .put("history", JSONArray().apply { snapshot.history.forEach { put(encode(it)) } })
                val current = File(dir, "draft.json")
                val bytes = data.toString().toByteArray()
                if (current.isFile) {
                    val previous = current.readBytes()
                    if (runCatching { JSONObject(Sealed.readSmall(current).decodeToString()).has("rev") }.getOrDefault(false))
                        File(dir, "previous.json").replaceDurably(previous)
                }
                // 1.5.2: names, texts and places of objects are encrypted at once
                Sealed.writeSmall(current, bytes)
                draftWriteFailed = false
            } catch (_: Exception) { draftWriteFailed = true }
        }
    }

    /** Snapshot immutable history on the caller, serialize and sync it on the single session writer. */
    fun persistDraft() {
        if (closed) return
        val snapshot = DraftSnapshot(sourceUri?.toString().orEmpty(), name, sourceWritable,
            openedFromCopy, history.toList(), pointer, savedPointer, System.currentTimeMillis())
        writes.trySend(snapshot)
    }

    /** Builds the file that Save / Print / Share use: the current revision with all placed objects written in. */
    /**
     * 1.4.5 item 14 (owner): ordinary Save keeps Signum's objects editable for the next open (the PDF looks the same
     * everywhere else); only "Save as locked" — a conscious choice that always makes a new copy — flattens them.
     */
    @Volatile var lockedExport = false

    suspend fun protectedCopy(ctx: Context, stamp: Boolean): File = mutex.withLock {
        requireReadableOutput()
        if (originalInfo?.encrypted == true) {
            withContext(Dispatchers.IO) {
                val out = File.createTempFile("protected_", ".pdf", ctx.cacheDir)
                try {
                    if (originalRevision && !marksChanged185) originalFile.copyTo(out, overwrite = true) else {
                        val clear = renderRevision(ctx, current, stamp, null, keep = !lockedExport)
                        try {
                            io.github.karlagathon.signumpdf.pdf.ProtectedOutput.write(originalFile, clear, out, password)
                        } finally { clear.delete() }
                    }
                    out
                } catch (failure: Throwable) {
                    out.delete()
                    throw failure
                }
            }
        } else renderRevision(ctx, current, stamp, null, keep = !lockedExport)
    }

    suspend fun exportCurrent(ctx: Context, stampSignatures: Boolean, encryptWith: String? = null): File = mutex.withLock {
        requireReadableOutput()
        if (originalInfo?.encrypted == true) throw ProtectionUnavailable()
        renderRevision(ctx, current, stampSignatures, encryptWith)
    }

    /**
     * 1.2.6 P0 (reader sync): what the reading mode shows — the current revision WITH every placed object that is
     * not saved yet (text, signatures, drawings, shapes, stamps, images, marks). A private, view-only file in the
     * cache: nothing is saved, the original is untouched, undo / redo and the "unsaved" state stay as they are.
     * Returns null when there is nothing pending (the revision file itself is then current).
     */
    suspend fun readerSnapshot(ctx: Context): Pair<HistEntry, File>? = mutex.withLock {
        val e = current
        if (e.overlays.none { it.kind != OverlayKind.REDACT }) return@withLock null
        e to renderRevision(ctx, HistEntry(e.rev, e.overlays.filter { it.kind != OverlayKind.REDACT }), true, null, marks = false)
    }

    suspend fun authorizedWorkingCopy(ctx: Context, access: DocumentAccess, stamp: Boolean = false): File = mutex.withLock {
        requireReadableOutput()
        requireAccess(access)
        renderRevision(ctx, current, stamp, null)
    }

    /** Only the verified redactor consumes this private working file. */
    suspend fun applyMarkedRedactions(ctx: Context): Pair<File, Int> = mutex.withLock {
        requireAccess(DocumentAccess.MODIFY)
        if (originalInfo?.encrypted == true) throw ProtectionUnavailable()
        val entry = current
        val marks = entry.overlays.filter { it.kind == OverlayKind.REDACT }
        require(marks.isNotEmpty())
        val source = renderRevision(ctx, HistEntry(entry.rev, entry.overlays - marks.toSet()), false, null, keep = false, marks = false)
        withContext(Dispatchers.IO) {
            val output = File.createTempFile("redacted_", ".pdf", source.parentFile)
            try {
                val areas = marks.groupBy { it.page }.mapValues { (_, overlays) ->
                    overlays.map { io.github.karlagathon.signumpdf.pdf.RectF2(it.cx-it.w/2, it.cy-it.h/2, it.cx+it.w/2, it.cy+it.h/2) }
                }
                PageRenderer(source).use { renderer ->
                    val report = io.github.karlagathon.signumpdf.pdf.Redactor.redact(source, output, areas, 200,
                        { p, w, h -> renderer.renderBlocking(p, w, h, print = true) })
                    check(report.verified)
                    output to report.pages
                }
            } catch (failure: Throwable) {
                output.delete()
                throw failure
            } finally { source.delete() }
        }
    }

    /**
     * 1.4.6 item 2 (owner 21.12.2026, VIKING CARE form: a saved signature could not be moved again): every file Signum
     * writes keeps its objects editable — Save, Save as, Share, Compress, Protect, Print… Before, every path except
     * plain Save took `keep` from the "stamp signatures" switch, so with the default setting the signature was burned
     * into the page with no way back. Only "Save locked" (lockedExport) and applying redactions write flat pages.
     */
    private suspend fun renderRevision(ctx: Context, e: HistEntry, stampSignatures: Boolean, encryptWith: String?,
                                       keep: Boolean = !lockedExport, marks: Boolean = true): File =

        withContext(Dispatchers.IO) {
            Progress183.at(.04f)
            val dirOut = File(ctx.cacheDir, "export").apply { mkdirs() }
            val out = File(dirOut, "${id}_${System.nanoTime()}.pdf")

            val marked = if (marks) withMarks185(e.rev) else null; val from = marked ?: e.rev
            try {
            if (e.overlays.isEmpty() && encryptWith == null) {
                from.copyTo(out, overwrite = true)
            } else {

                PdfEngine.export(from, out, e.overlays, { o ->
                    when (o.kind) {
                            OverlayKind.SIGNATURE -> SignatureVault.loadBitmap(o.ref)
                            // 1.6.1: a picture taken out of the page keeps every pixel it had
                            OverlayKind.IMAGE -> PdfEngine.decodeBitmapFile(o.ref, 8000)
                            else -> null
                    }
                }, stampSignatures, encryptWith = encryptWith, keepEditable = keep && encryptWith == null)
            }
            } finally { marked?.delete() }
            Progress183.at(.34f); Progress183.picture(out)
            out
        }

    fun close() {
        forgetSmart183()
        synchronized(draftLock) { closed = true }
        writes.close()
        writer.cancel()
        renderer?.close()
        SignatureVault.clearCache()
        io.github.karlagathon.signumpdf.ui.workspace.OverlayRender.forget()
        dir.deleteRecursively()
    }
}

sealed class OpenResult {
    data class Ok(val session: DocumentSession) : OpenResult()
    data class NeedPassword(val pending: PendingOpen) : OpenResult()
    data class Error(val reason: String) : OpenResult()
}

class PendingOpen(val dir: File, val uri: Uri?, val name: String, val writable: Boolean, val source: File, val fromCopy: Boolean = false, val recovery: Boolean = false)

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
        val recoveredWrite = FileIO.recoverInterrupted(ctx, uri, src)
        var fromCopy = recoveredWrite
        val knownPath = Prefs.recents.firstOrNull { it.uri == uri.toString() }?.path
        try {
            if (!recoveredWrite) FileIO.copyToFile(ctx, uri, src, meter = Progress183.meter(m.size, .34f))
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
        OpenPreview152.look(src)
        if (!fromCopy) { FileIO.persist(ctx, uri); RecentCopies.remember(ctx, uri, src) }
        Progress183.at(.40f)
        val recentName = Prefs.recents.firstOrNull { it.uri == uri.toString() }?.name
        if (recoveredWrite) File(dir, "restored-write").createNewFile()
        val pending = PendingOpen(dir, uri, (if (fromCopy && recentName != null) recentName else m.name).let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }, m.writable && !fromCopy, src, fromCopy)
        Progress183.at(.47f)
        // it says itself when it asks for a password: no reading before the reading
        val result = try { finish(pending, null) } catch (e: PdfPasswordException) { return@withContext OpenResult.NeedPassword(pending) }
        if (result is OpenResult.Ok) Prefs.addRecent(RecentDoc(uri.toString(), pending.name, m.size, "application/pdf", System.currentTimeMillis(), FileIO.realPath(ctx, uri) ?: knownPath))
        result
    }

    suspend fun openFile(ctx: Context, file: File, name: String): OpenResult = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString().take(12)
        val dir = File(root(ctx), id).apply { mkdirs() }
        val src = File(dir, "source.pdf"); file.copyTo(src, overwrite = true)
        OpenPreview152.look(src)
        val p = PendingOpen(dir, null, name, false, src)
        try { finish(p, null) } catch (e: PdfPasswordException) { OpenResult.NeedPassword(p) }
    }

    suspend fun unlock(p: PendingOpen, password: String): OpenResult = withContext(Dispatchers.IO) {
        try { if (p.recovery) restoreDraft(p.dir, password) else finish(p, password) } catch (e: PdfPasswordException) { OpenResult.NeedPassword(p) }
    }

    private suspend fun finish(p: PendingOpen, password: String?): OpenResult {
        val rev0 = File(p.dir, "rev_0.pdf"); var marks: List<Int>? = null; var ready: DocumentSession.Read185? = null; var lift = true; val facts: DocInfo; val t0 = android.os.SystemClock.elapsedRealtime()
        try {
            // 1.8.5 (owner 29.12.2026: opening became slower): everything that is asked is read in one go. The whole file was read ten times before, a long document waited for each of them
            facts = PdfEngine.withDoc(p.source, password) { d -> val i = PdfEngine.info(d)
                // the pages also prove that the engine can read it
                if (!i.encrypted) { require(i.pageCount > 0); marks = runCatching { PdfExtra.marks(d) }.getOrDefault(emptyList()); val pages = runCatching { PdfEngine.geoms(d) }.getOrNull(); lift = PdfEngine.hasSignumObjects(d); Progress183.at(.54f)
                    // nothing of Signum is in it: what is read now is what is shown. The copy for the screen changes [d], so it comes last
                    if (!lift && pages != null) ready = DocumentSession.Read185(pages, i, runCatching { io.github.karlagathon.signumpdf.pdf.PdfTools.displayCopy(d, rev0) }.getOrNull()) }; i }
            val locked = facts.encrypted; Progress183.at(.54f)
            if (locked) PdfEngine.decryptTo(p.source, password.orEmpty(), rev0) else {
                Progress183.at(.61f)
                p.source.copyTo(rev0, overwrite = true)
            }
        } catch (e: PdfPasswordException) {
            throw e
        } catch (e: Throwable) {
            p.dir.deleteRecursively(); return OpenResult.Error("damaged")
        }
        val s = DocumentSession(p.dir.name, p.dir, p.uri, p.name, p.writable, password)
        Progress183.at(.64f)
        s.originalInfo = facts; Progress183.at(.70f)
        s.openedFromCopy = p.fromCopy
        s.interruptedWriteRecovered = File(p.dir, "restored-write").isFile
        // 1.4.2 (owner 16.12.2026): objects Signum added earlier come back as live, editable objects (not "unsaved")
        val t1 = android.os.SystemClock.elapsedRealtime()
        val lifted = if (!lift || if (facts.encrypted) PdfEngine.info(rev0).hasSignatures else facts.hasSignatures) emptyList() else runCatching {
            val clean = File(p.dir, "rev_0_live.pdf")
            PdfEngine.liftSignumObjects(rev0, clean, File(p.dir, "lifted")) { id -> runCatching { io.github.karlagathon.signumpdf.sign.SignatureVault.loadBitmap(id) != null }.getOrDefault(false) }
                .also { if (it.isNotEmpty()) clean.copyTo(rev0, overwrite = true); clean.delete() }
        }.getOrDefault(emptyList())
        Progress183.at(.84f)
        s.history.add(HistEntry(rev0, lifted)); s.readMarks185(rev0, marks)
        val t2 = android.os.SystemClock.elapsedRealtime()
        try { s.reload(rev0, ready) } catch (e: Throwable) { p.dir.deleteRecursively(); return OpenResult.Error("render") }
        // next update: Recents resume — reopen on the page the document was left on
        p.uri?.let { u -> s.lastPage = Prefs.pagePosition(u.toString()).coerceIn(0, (s.geoms.size - 1).coerceAtLeast(0)) }
        s.persistDraft()
        map[s.id] = s
        // times only: where a slow phone or a slow document loses them
        io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("OPEN_READ${t1 - t0}_LIFT${t2 - t1}_SHOW${android.os.SystemClock.elapsedRealtime() - t2}_PAGES${s.geoms.size}")
        return OpenResult.Ok(s)
    }

    fun close(id: String) { map.remove(id)?.close() }

    private val sealLock = Any()
    private val opening = java.util.Collections.synchronizedSet(HashSet<String>())

    /**
     * 1.5.2: working folders left over from an earlier run (the app was closed or stopped with unsaved changes) are
     * encrypted at the next start. The folder of a document that is open right now must stay readable for Android's
     * PDF renderer; it lies in Signum's private storage and is deleted when the document is closed. Folders without
     * unsaved changes cannot be recovered by anybody, so after a day they are removed instead of kept.
     */
    fun sealLeftovers(ctx: Context) {
        val r = root(ctx)
        // the names are taken now, before any document can be opened in this run
        val names = r.list().orEmpty().toList()
        if (names.isEmpty()) return
        Thread {
            for (name in names) synchronized(sealLock) {
                val d = File(r, name)
                if (!d.isDirectory || name in opening || map.containsKey(name)) return@synchronized
                val draft = File(d, "draft.json"); val previous = File(d, "previous.json")
                val clean = when {
                    draft.isFile -> runCatching { !JSONObject(Sealed.readSmall(draft).decodeToString()).optBoolean("dirty") }.getOrDefault(false)
                    else -> !previous.isFile
                }
                val stamp = (if (draft.isFile) draft else d).lastModified()
                if (clean && System.currentTimeMillis() - stamp > 86_400_000L) d.deleteRecursively()
                else runCatching { Sealed.sealDir(d) }
            }
        }.apply { priority = Thread.MIN_PRIORITY }.start()
    }

    data class DraftInfo(val id: String, val name: String, val time: Long)

    /**
     * 1.4.4 Settings › Document Protection › Recovery Retention (7 days): a recovery copy older than that is removed.
     * Only Signum's own private working folders are touched — never the user's original file.
     */
    private fun pruneRecovery(ctx: Context, list: List<DraftInfo>): List<DraftInfo> {
        val cutoff = System.currentTimeMillis() - Prefs.recoveryDays144.coerceIn(1, 30) * 86_400_000L
        val (old, keep) = list.partition { it.time in 1 until cutoff }
        old.forEach { d -> runCatching { File(root(ctx), d.id).deleteRecursively() } }
        return keep
    }

    fun recoverable(ctx: Context): List<DraftInfo> = pruneRecovery(ctx, recoverableAll(ctx))

    private fun recoverableAll(ctx: Context): List<DraftInfo> = root(ctx).listFiles().orEmpty().mapNotNull { d ->
        if (map.containsKey(d.name)) return@mapNotNull null
        val f = File(d, "draft.json")
        if (!f.exists()) {
            val previous = File(d, "previous.json")
            return@mapNotNull if (previous.isFile) DraftInfo(d.name, ctx.getString(R.string.recover_title), previous.lastModified()) else null
        }
        runCatching {
            val o = JSONObject(Sealed.readSmall(f).decodeToString())
            if (!o.optBoolean("dirty")) null else DraftInfo(d.name, o.optString("name"), o.optLong("t"))
        }.getOrElse { DraftInfo(d.name, ctx.getString(R.string.recover_title), f.lastModified()) }
    }

    suspend fun recoverDraft(ctx: Context, id: String): OpenResult = withContext(Dispatchers.IO) {
        val dir = File(root(ctx), id)
        try { restoreDraft(dir, null) } catch (_: PdfPasswordException) {
            OpenResult.NeedPassword(PendingOpen(dir, null, "", false, File(dir, "source.pdf"), recovery = true))
        } catch (_: Exception) { OpenResult.Error("damaged") }
    }

    private suspend fun restoreDraft(dir: File, password: String?): OpenResult {
        synchronized(sealLock) { opening += dir.name; Sealed.openDir(dir) }
        val policy = PdfEngine.info(File(dir, "source.pdf"), password)
        fun entry(record: JSONObject): HistEntry {
            val file = File(dir, record.getString("rev")).canonicalFile
            require(file.parentFile == dir.canonicalFile && file.isFile)
            PdfEngine.withDoc(file) { require(it.numberOfPages > 0) }
            val objects = record.getJSONArray("ov")
            return HistEntry(file, List(objects.length()) {
                val item = Overlay.fromJson(objects.getJSONObject(it))
                if (item.kind == OverlayKind.SIGNATURE && !item.ref.startsWith("placed:")) {
                    // Legacy drafts may still refer to the vault. If missing, keep the mark so output fails visibly.
                    runCatching { item.copy(ref = SignatureVault.place(item.ref, dir)) }.getOrDefault(item)
                } else item
            })
        }
        fun read(file: File): Pair<JSONObject, HistEntry> {
            val obj = JSONObject(Sealed.readSmall(file).decodeToString())
            require(obj.optInt("version", 1) in 1..2)
            return obj to entry(obj)
        }
        var previousUsed = false
        val (data, current) = try { read(File(dir, "draft.json")) } catch (failure: Exception) {
            previousUsed = true
            read(File(dir, "previous.json"))
        }
        val uri = data.optString("uri").takeIf { it.isNotEmpty() }?.let(Uri::parse)
        val session = DocumentSession(dir.name, dir, uri, data.getString("name"), data.optBoolean("w"), password)
        session.originalInfo = policy
        session.openedFromCopy = data.optBoolean("fromCopy")
        session.partialHistory = previousUsed
        val restored = runCatching {
            val entries = data.getJSONArray("history")
            require(entries.length() in 1..31)
            val history = List(entries.length()) { entry(entries.getJSONObject(it)) }
            val pointer = data.getInt("pointer")
            require(history[pointer].rev == current.rev && history[pointer].overlays == current.overlays)
            val saved = data.getInt("saved")
            require(saved in -1..history.lastIndex)
            session.history.addAll(history)
            session.pointer = pointer
            session.savedPointer = saved
        }
        if (restored.isFailure) {
            session.history.add(current)
            session.savedPointer = -1
            session.partialHistory = true
        }
        session.reload(current.rev)
        map[session.id] = session
        return OpenResult.Ok(session)
    }

    fun discard(ctx: Context, id: String) { File(root(ctx), id).deleteRecursively() }
}
