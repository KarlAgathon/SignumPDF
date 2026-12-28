package io.github.karlagathon.signumpdf.ui.workspace

import kotlinx.coroutines.launch
import io.github.karlagathon.signumpdf.diagnostics.Diagnostics
import io.github.karlagathon.signumpdf.data.DocumentAccess
import android.content.Context
import android.net.Uri
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.RecentDoc
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.ocr.OcrEngine
import io.github.karlagathon.signumpdf.pdf.CompressLevel
import io.github.karlagathon.signumpdf.pdf.OcrLine
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Busy
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.home.QuickPrint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

enum class OcrOutput { SEARCHABLE, RECONSTRUCT, TEXT }

/** Save / Save As / Share / Print / Export / OCR actions of an open document. */
class DocActions(val st: WsState, val ctx: Context) {
    private val s get() = st.s
    var saveAsLauncher: (String) -> Unit = {}
    var zipLauncher: (String) -> Unit = {}
    var txtLauncher: (String) -> Unit = {}
    var pdfLauncher: (String) -> Unit = {}
    var pendingZip: ((Uri) -> Unit)? = null
    var pendingTxt: ((Uri) -> Unit)? = null
    var pendingPdf: ((Uri) -> Unit)? = null
    var anyLauncher: (String, String) -> Unit = { _, _ -> }
    var pendingAny: ((Uri) -> Unit)? = null
    var closeAfterSave = false


    private val base get() = FileIO.baseName(s.name)

    /**
     * BUG 02: redaction marks are only marks until "Apply redaction" removes the content into a new file.
     * Save, Save as, export, share and print with marks pending would put out the UNredacted content, so they stop
     * here and ask: apply the redaction now, or go back. Returns true when the action may continue.
     */
    internal fun redactionGate(): Boolean {
        if (!s.pendingRedaction) return true
        closeAfterSave = false
        st.dialog = Dlg.RedactPending
        return false
    }

    /** a certificate-signed document that was changed: the signature will show the change (never claim "unchanged") */
    private fun warnSignedEdit() {
        val changed = s.pointer > 0 || s.current.overlays.isNotEmpty()
        if (!changed || signedWarned) return
        val orig = File(s.dir, "rev_0.pdf").takeIf { it.exists() } ?: return
        val signed = runCatching { PdfTools.readFields(orig).any { it.type == io.github.karlagathon.signumpdf.pdf.FieldType.SIGNATURE && it.value.isNotEmpty() } }.getOrDefault(false)
        if (signed) { signedWarned = true; App.info = App.str(R.string.signed_doc_changed) }
    }
    private var signedWarned = false

    fun requestSave() {
        if (!redactionGate()) return
        if (closeAfterSave && (!s.sourceWritable || s.sourceUri == null)) { saveAs(); return }
        warnSignedEdit()
        // 1.8.0: always asked (the setting "same file without asking" is gone); from "unsaved changes" the user has just answered
        if (s.dirty && s.sourceUri != null && s.sourceWritable) { if (closeAfterSave) replaceOriginal180() else st.dialog = Dlg.Save }
        else st.dialog = Dlg.SaveFormat
    }

    /** 1.8.0: writes over the original; what was there before is kept, and one tap opens it again as a copy */
    fun replaceOriginal180() {
        val uri = s.sourceUri ?: return saveAs()
        if (!redactionGate()) return
        warnSignedEdit(); saveTo(uri, newCopy = false)
    }

    fun saveAs() { if (redactionGate()) { warnSignedEdit(); saveAsLauncher("$base.pdf") } }

    /** 1.4.5 item 14: "Save as locked" — a new copy whose objects can no longer be edited; the open document stays editable */
    var lockNext = false
    fun saveLocked() {
        if (!redactionGate()) return
        warnSignedEdit()
        lockNext = true
        saveAsLauncher("$base (${App.str(R.string.s145_locked_suffix)}).pdf")
    }

    /** next update: before Save / Share list the form fields that are still empty; the user decides. */
    fun checkFields(then: () -> Unit) {
        val widgets = st.widgetsNow() ?: st.lastWidgets
        if (!Prefs.checkEmptyFields) { then(); return }   // beta.26: Settings → Editing
        val missing = io.github.karlagathon.signumpdf.pdf.FormCheck.unfilled(widgets, s.current.overlays)
        if (st.missingAccepted == s.current) { then(); return }
        if (missing.isNotEmpty()) { st.dialog = Dlg.Unfilled(missing, then); return }
        if (widgets.isNotEmpty()) { then(); return }
        // 1.2.6 C02: no real fields — an advisory look at the page text for empty labelled lines
        App.scope.launch {
            val texts = runCatching { kotlinx.coroutines.withTimeout(4000) { pageTexts() } }.getOrDefault(emptyList())
            val written = s.current.overlays.map { it.page }.toSet()
            val blanks = io.github.karlagathon.signumpdf.pdf.FormCheck.scannedBlanks(texts, written)
            if (blanks.isEmpty()) then() else st.dialog = Dlg.Unfilled(blanks, then)
        }
    }

    /** Save from the document bar: empty-field check, then Save changes / Save as new copy. */
    fun saveChecked() = checkFields { requestSave() }

    /** Share from the document bar: empty-field check, then a smaller copy is offered for large files (~10 MB+). */
    fun shareChecked() = checkFields {
        val size = runCatching { s.current.rev.length() }.getOrDefault(0L)
        if (size >= SHARE_LARGE && s.info?.encrypted != true) st.dialog = Dlg.ShareSize(size) else share()
    }

    fun saveToLocal(folder: File, name: String) {
        if (!redactionGate()) return
        val shouldClose = closeAfterSave
        closeAfterSave = false
        val intended = s.current
        App.launchBusy(App.str(R.string.saving), Diagnostics.Operation.PDF_SAVE) {
            val out = s.protectedCopy(ctx, !Prefs.flattenOnSave)
            try {
                withContext(Dispatchers.IO) {
                    io.github.karlagathon.signumpdf.io.LocalDocuments(File(ctx.filesDir, "documents")).save(folder, FileIO.baseName(name) + ".pdf", out)
                }
                s.sourceWritable = false
                if (s.current === intended) s.markSaved()
                App.toast(App.str(R.string.saved))
                if (shouldClose && s.current === intended) finishClose()
            } finally {
                out.delete()
            }
        }
    }

    /** Save as in another format: the current version (with everything placed on it) converted and written. */
    fun saveAsFormat(fmt: String) {
        if (!redactionGate()) return
        if (fmt != "pdf") {
            closeAfterSave = false
            if (s.info?.canCopy != true) { st.dialog = Dlg.Restricted; return }
        }
        when (fmt) {
            "pdf" -> { saveAs(); return }
            "txt" -> { exportText(); return }
            "zip_png" -> { exportImages(true, 200); return }
            "zip_jpg" -> { exportImages(false, 200); return }
        }
        val (name, mime) = when (fmt) {
            "docx", "docx_exact" -> "$base.docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "pptx", "pptx_exact" -> "$base.pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "xlsx" -> "$base.xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "png" -> "$base.png" to "image/png"
            else -> "$base.jpg" to "image/jpeg"
        }
        pendingAny = { uri ->
            App.launchBusy(App.str(R.string.exporting), Diagnostics.Operation.EXPORT) {
                val pdf = s.authorizedWorkingCopy(ctx, DocumentAccess.COPY)
                val r = withContext(Dispatchers.IO) {
                    runCatching {
                        val out = File(ctx.cacheDir, "export/conv_${System.nanoTime()}_$name").apply { parentFile?.mkdirs() }
                        when (fmt) {
                            "docx" -> io.github.karlagathon.signumpdf.office.PdfToOffice.toDocx(pdf, out)
                            "docx_exact" -> io.github.karlagathon.signumpdf.office.PdfToLayout.toDocxExact(pdf, out, renderer(pdf))
                            "pptx" -> io.github.karlagathon.signumpdf.office.PdfToLayout.toPptx(pdf, out, exact = false, renderer(pdf))
                            "pptx_exact" -> io.github.karlagathon.signumpdf.office.PdfToLayout.toPptx(pdf, out, exact = true, renderer(pdf))
                            "xlsx" -> io.github.karlagathon.signumpdf.office.PdfToOffice.toXlsx(pdf, out, ocr = ocrForEmptyPages(pdf))
                            else -> {
                                // one page as one image (first page, or the page in view for multi-page files)
                                val p = s.lastPage.coerceIn(0, s.geoms.size - 1)
                                val g = s.geoms[p]; val k = 200 / 72f
                                val bmp = PageRenderer(pdf).use { it.renderBlocking(p, (g.width * k).roundToInt(), (g.height * k).roundToInt(), print = true) } ?: error("render")
                                val opaque = android.graphics.Bitmap.createBitmap(bmp.width, bmp.height, android.graphics.Bitmap.Config.ARGB_8888)
                                android.graphics.Canvas(opaque).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(bmp, 0f, 0f, null) }
                                out.outputStream().use { o -> opaque.compress(if (fmt == "png") android.graphics.Bitmap.CompressFormat.PNG else android.graphics.Bitmap.CompressFormat.JPEG, 92, o) }
                            }
                        }
                        FileIO.writeToUri(ctx, out, uri); out.delete()
                    }.also { pdf.delete() }
                }
                r.getOrThrow()
                App.toast(App.str(R.string.exported))
            }
        }
        anyLauncher(name, mime)
    }

    /** Writes the current version. Never reports success before the write and a re-open check succeeded. */
    fun saveTo(uri: Uri, newCopy: Boolean) {
        val shouldClose = closeAfterSave
        closeAfterSave = false
        val intended = s.current
        val locked = lockNext && newCopy
        lockNext = false
        App.launchBusy(App.str(R.string.saving), Diagnostics.Operation.PDF_SAVE) {
            val enc = s.password
            val out = if (locked) try { s.lockedExport = true; s.protectedCopy(ctx, false) } finally { s.lockedExport = false }
                else s.protectedCopy(ctx, !Prefs.flattenOnSave)
            withContext(Dispatchers.IO) {
                // validation: parse with the engine and open with the platform renderer
                PdfEngine.withDoc(out, enc) { require(it.numberOfPages == s.geoms.size) }
                if (enc == null) PageRenderer(out).close()
                io.github.karlagathon.signumpdf.data.Progress183.at(.42f)
                // 1.2.6 C01: the original's current state is kept as a version before it is overwritten
                if (!newCopy) io.github.karlagathon.signumpdf.data.Versions.keep(ctx, uri)
                io.github.karlagathon.signumpdf.data.Progress183.at(.50f)
                FileIO.writeToUri(ctx, out, uri)
                out.delete()
            }
            if (newCopy && uri != s.sourceUri && !locked) s.sourceWritable = false
            if (s.current === intended && !locked) s.markSaved()
            if (newCopy) FileIO.persist(ctx, uri)
            val recent = withContext(Dispatchers.IO) {
                val meta = runCatching { FileIO.meta(ctx, uri) }.getOrNull()
                RecentDoc(uri.toString(), meta?.name ?: s.name, meta?.size ?: -1L, "application/pdf",
                    System.currentTimeMillis(), FileIO.realPath(ctx, uri))
            }
            Prefs.addRecent(recent)
            val before = if (newCopy || shouldClose) null else withContext(Dispatchers.IO) { io.github.karlagathon.signumpdf.data.Versions.list(ctx, uri.toString()).firstOrNull() }
            if (before == null) App.toast(App.str(R.string.saved)) else App.toastAction(App.str(R.string.saved), App.str(R.string.m180_old_back)) { openVersion180(before) }
            if (shouldClose && s.current === intended) finishClose()
        }
    }

    fun openVersion180(v: io.github.karlagathon.signumpdf.data.Versions.Version) {
        val label = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(v.time))
        App.openFile(v.file, s.name.removeSuffix(".pdf") + " (" + label.replace(':', '.') + ").pdf") { o -> App.go(io.github.karlagathon.signumpdf.ui.Screen.Workspace(o.id, io.github.karlagathon.signumpdf.ui.WsMode.VIEW)) }
    }

    /** 1.3.7 beta.4 (redesign 1.19): Share opens the share sheet (format, pages, password, hidden info). */
    fun share() {
        if (!redactionGate()) return
        if (s.originalInfo?.encrypted == true) shareDirect() else st.dialog = Dlg.ShareSheet
    }

    internal fun shareWith(format: ShareFormat, pages: List<Int>?, password: String?, lock: Boolean, stripHidden: Boolean) {
        if (!redactionGate()) return
        App.launchBusy(App.str(R.string.preparing), Diagnostics.Operation.SHARE_PREPARE) {
            val copy = if (lock) try { s.lockedExport = true; s.protectedCopy(ctx, false) } finally { s.lockedExport = false }
                else s.protectedCopy(ctx, !lock)
            val files = withContext(Dispatchers.IO) {
                try {
                    SharePrep.prepare(copy, java.io.File(ctx.cacheDir, "share/${java.util.UUID.randomUUID()}"),
                        FileIO.sanitize(base).ifBlank { "document" }, format, pages, password, stripHidden)
                } finally { copy.delete() }
            }
            App.activity?.startActivity(FileIO.shareIntent(ctx, files, format.mime))
        }
    }

    fun shareDirect() {
        if (!redactionGate()) return
        App.launchBusy(App.str(R.string.preparing), Diagnostics.Operation.SHARE_PREPARE) {
            val out = s.protectedCopy(ctx, !Prefs.flattenOnSave)
            val staged = withContext(Dispatchers.IO) { FileIO.stageForShare(ctx, out, "$base.pdf").also { out.delete() } }
            App.activity?.startActivity(FileIO.shareIntent(ctx, listOf(staged), "application/pdf"))
        }
    }

    fun print() {
        if (!redactionGate()) return
        st.dialog = Dlg.PrintSheet
    }

    fun close() {
        // 1.4.4: Settings › Document Protection › Unsaved Changes Warning (on by default)
        if (s.dirty && Prefs.unsavedWarn144) st.dialog = Dlg.Close else finishClose()
    }

    fun finishClose() = closeDocument182(s)

    /** 1.5.7: also without chapters: the sheet has the page slider */
    fun contents157() { App.launchBusy(App.str(R.string.loading)) { st.dialog = Dlg.Outline(withContext(Dispatchers.IO) { PdfTools.outline(s.current.rev) }) } }

    fun showOutline() {
        App.launchBusy(App.str(R.string.loading)) {
            val items = withContext(Dispatchers.IO) { PdfTools.outline(s.current.rev) }
            if (items.isEmpty()) App.toast(App.str(R.string.no_outline)) else st.dialog = Dlg.Outline(items)
        }
    }

    suspend fun pageTexts(): List<String> {
        s.requireReadableOutput()
        check(s.info?.canCopy == true)
        val key = s.current.rev.name
        st.pageTexts?.takeIf { it.first == key }?.let { return it.second }
        val t = withContext(Dispatchers.IO) { PdfTools.pageTexts(s.current.rev) }
        st.pageTexts = key to t
        return t
    }

    fun prepareImage(uri: Uri) {
        App.launchBusy(App.str(R.string.loading)) {
            val m = withContext(Dispatchers.IO) { FileIO.meta(ctx, uri) }
            val ext = if (m.mime.contains("png")) "png" else if (m.mime.contains("webp")) "webp" else "jpg"
            val f = File(s.dir, "img_${newId()}.$ext")
            withContext(Dispatchers.IO) { FileIO.copyToFile(ctx, uri, f, 40L shl 20) }
            val bmp = withContext(Dispatchers.IO) { PdfEngine.decodeBitmapFile(f.absolutePath, 400) } ?: run { App.toast(App.str(R.string.err_image)); return@launchBusy }
            val w = 200f; val h = w * bmp.height / max(1, bmp.width)
            st.pendingPlace = Overlay(newId(), OverlayKind.IMAGE, 0, 0f, 0f, w, h, ref = f.absolutePath, lockAspect = true)
            if (st.mode == WsMode.VIEW) st.mode = WsMode.EDIT
        }
    }

    /** picture object chosen for "Replace" (an inserted picture or a picture of the PDF) */
    var replaceTarget: Overlay? = null
    var replaceNative: NativeSel? = null

    /** Flip an inserted picture (1.2.2): a flipped copy is stored next to the document; the original file stays. */
    fun flipImage(o: Overlay, horizontal: Boolean) {
        App.launchBusy(App.str(R.string.applying)) {
            val out = withContext(Dispatchers.IO) {
                val src = android.graphics.BitmapFactory.decodeFile(o.ref) ?: return@withContext null
                val m = android.graphics.Matrix().apply { if (horizontal) postScale(-1f, 1f) else postScale(1f, -1f) }
                val flipped = android.graphics.Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
                val f = File(s.dir, "img_${newId()}.png")
                f.outputStream().use { flipped.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                if (flipped !== src) flipped.recycle()
                src.recycle()
                f
            }
            if (out == null) { App.toast(App.str(R.string.err_image)); return@launchBusy }
            st.update(o.copy(ref = out.absolutePath))
        }
    }

    /** Replace the chosen picture with another one, keeping its place and size on the page. */
    fun replaceImage(uri: Uri) {
        val target = replaceTarget; val native = replaceNative
        replaceTarget = null; replaceNative = null
        App.launchBusy(App.str(R.string.loading)) {
            val m = withContext(Dispatchers.IO) { FileIO.meta(ctx, uri) }
            val ext = if (m.mime.contains("png")) "png" else if (m.mime.contains("webp")) "webp" else "jpg"
            val f = File(s.dir, "img_${newId()}.$ext")
            withContext(Dispatchers.IO) { FileIO.copyToFile(ctx, uri, f, 40L shl 20) }
            val bmp = withContext(Dispatchers.IO) { PdfEngine.decodeBitmapFile(f.absolutePath, 400) }
            if (bmp == null) { App.toast(App.str(R.string.err_image)); return@launchBusy }
            when {
                target != null -> st.update(target.copy(ref = f.absolutePath))
                native != null -> {
                    val b = native.bounds
                    // the old picture is removed from the page content; the new one is an editable object in its place
                    s.commitNative { a, out -> PdfEngine.transformImage(a, out, native.page, native.img.opIndex, null) }
                    st.nativeSel = null
                    st.add(Overlay(newId(), OverlayKind.IMAGE, native.page, (b.left + b.right) / 2, (b.top + b.bottom) / 2,
                        b.width, b.height, ref = f.absolutePath, lockAspect = true))
                }
            }
        }
    }

    /** Mirror or fade a picture that is part of the PDF content (1.2.2); its place and size stay. */
    fun editNativeImage(n: NativeSel, flipH: Boolean = false, flipV: Boolean = false, opacity: Float? = null) {
        if (n.graphic != null) return
        App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
            s.commitNative { a, b -> PdfEngine.transformImage(a, b, n.page, n.img.opIndex, n.img.bounds, flipH = flipH, flipV = flipV, opacity = opacity) }
            st.nativeSel = null
            st.tool = Tool.SELECT
        }
    }

    /** 1.5.3: a picture that is part of the PDF, turned by 90° clockwise */
    fun turnNativeImage(n: NativeSel) = imageOp(n) { a, b -> PdfEngine.transformImage(a, b, n.page, n.img.opIndex, n.bounds, turn = true) }

    // 1.3.7 beta.15 (redesign 1.6 image bar)
    private fun imageOp(n: NativeSel, block: (java.io.File, java.io.File) -> Unit) {
        if (n.graphic != null) return
        App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
            s.commitNative { a, b -> block(a, b) }
            st.nativeSel = null
            st.tool = Tool.SELECT
        }
    }
    fun imageToFront(n: NativeSel, front: Boolean) = imageOp(n) { a, b -> PdfEngine.arrangeImage(a, b, n.page, n.img.opIndex, front) }
    fun duplicateImage(n: NativeSel) = imageOp(n) { a, b -> PdfEngine.duplicateImage(a, b, n.page, n.img.opIndex) }
    fun cropImage(n: NativeSel, l: Float, t: Float, r: Float, b: Float) =
        imageOp(n) { a, out -> PdfEngine.cropImage(a, out, n.page, n.img.opIndex, l, t, r, b) }
    fun removeImageBackground(n: NativeSel) = imageOp(n) { a, b -> PdfEngine.removeImageBackground(a, b, n.page, n.img.opIndex) }

    /** The selected picture as a PNG file, at its own resolution. */
    fun saveImagePng(n: NativeSel) {
        if (n.graphic != null) return
        if (s.info?.canCopy != true) { st.dialog = Dlg.Restricted; return }
        if (!redactionGate()) return
        pendingAny = { uri ->
            App.launchBusy(App.str(R.string.exporting), Diagnostics.Operation.EXPORT) {
                val pdf = s.authorizedWorkingCopy(ctx, DocumentAccess.COPY)
                withContext(Dispatchers.IO) {
                    try {
                        val bmp = PdfEngine.imageBitmap(pdf, n.page, n.img.opIndex)
                        try { ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } ?: error("write") }
                        finally { bmp.recycle() }
                    } finally { pdf.delete() }
                }
                App.toast(App.str(R.string.exported))
            }
        }
        anyLauncher("$base-page${n.page + 1}-image.png", "image/png")
    }

    /** beta.26: new fill / line colour for a vector object of the PDF */
    fun recolorGraphic(n: NativeSel, fill: Int?, stroke: Int?) {
        val obj = n.graphic ?: return
        if (s.info?.canModify != true) { st.dialog = Dlg.Restricted; return }
        App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
            s.commitNative { a, b ->
                if (obj.requiresInlining) {
                    val expanded = File.createTempFile("graphic_", ".pdf", s.dir)
                    try {
                        check(PdfTools.inlineForms(a, expanded, n.page))
                        io.github.karlagathon.signumpdf.pdf.Graphics.recolor(expanded, b, obj, fill, stroke)
                    } finally { expanded.delete() }
                } else io.github.karlagathon.signumpdf.pdf.Graphics.recolor(a, b, obj, fill, stroke)
            }
            st.nativeSel = null
            st.tool = Tool.SELECT
        }
    }

    fun applyNativeImage(n: NativeSel, delete: Boolean) {
        if (!delete && n.bounds == (n.graphic?.bounds ?: n.img.bounds)) {
            st.nativeSel = null
            st.tool = Tool.SELECT
            return
        }
        App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {

                if (n.graphic != null) s.commitNative(label = io.github.karlagathon.signumpdf.data.HistoryLabel(if (delete) R.string.object_removed else R.string.object_moved, n.page)) { a, b ->
                    if (n.graphic.requiresInlining) {
                        val expanded = File.createTempFile("graphic_", ".pdf", s.dir)
                        try {
                            check(PdfTools.inlineForms(a, expanded, n.page))
                            io.github.karlagathon.signumpdf.pdf.Graphics.transform(expanded, b, n.graphic, if (delete) null else n.bounds)
                        } finally {
                            expanded.delete()
                        }
                    } else io.github.karlagathon.signumpdf.pdf.Graphics.transform(a, b, n.graphic, if (delete) null else n.bounds)
                }
                else s.commitNative { a, b -> PdfEngine.transformImage(a, b, n.page, n.img.opIndex, if (delete) null else n.bounds) }
            st.nativeSel = null
            st.tool = Tool.SELECT
            App.toast(App.str(if (n.graphic != null) (if (delete) R.string.object_removed else R.string.object_moved) else if (delete) R.string.image_removed else R.string.image_moved))
        }
    }

    fun exportImages(png: Boolean, dpi: Int) {
        if (s.info?.canCopy != true) { st.dialog = Dlg.Restricted; return }
        if (!redactionGate()) return
        pendingZip = { uri ->
            App.launchBusy(App.str(R.string.exporting)) {
                val pdf = s.authorizedWorkingCopy(ctx, DocumentAccess.COPY)
                withContext(Dispatchers.IO) {
                    val zip = File(ctx.cacheDir, "export/pages_${System.nanoTime()}.zip")
                    try {
                        PageRenderer(pdf).use { r ->
                            PdfTools.renderPagesToZip(pdf, zip, s.geoms.indices.toList(), png, dpi) { p, d ->
                                val g = s.geoms[p]; val k = d / 72f
                                val w = (g.width * k).roundToInt(); val h = (g.height * k).roundToInt()
                                val bmp = r.renderBlocking(p, w, h, print = true)
                                if (!png && bmp != null) {
                                    // JPEG has no alpha: flatten onto an intentional white background
                                    val opaque = android.graphics.Bitmap.createBitmap(bmp.width, bmp.height, android.graphics.Bitmap.Config.RGB_565)
                                    android.graphics.Canvas(opaque).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(bmp, 0f, 0f, null) }
                                    opaque
                                } else bmp
                            }
                        }
                        FileIO.writeToUri(ctx, zip, uri)
                    } finally { zip.delete(); pdf.delete() }
                }
                App.toast(App.str(R.string.exported))
            }
        }
        zipLauncher("$base-pages.zip")
    }

    fun exportText() {
        if (s.info?.canCopy != true) { st.dialog = Dlg.Restricted; return }
        if (!redactionGate()) return
        pendingTxt = { uri ->
            App.launchBusy(App.str(R.string.exporting)) {
                val written = withContext(Dispatchers.IO) {
                    val pdf = s.authorizedWorkingCopy(ctx, DocumentAccess.COPY)
                    val t = try { PdfTools.extractText(pdf) } finally { pdf.delete() }
                    if (t.isBlank()) return@withContext false
                    val f = File(ctx.cacheDir, "export/text_${System.nanoTime()}.txt").apply { parentFile?.mkdirs() }
                    f.writeText(t, Charsets.UTF_8); FileIO.writeToUri(ctx, f, uri); f.delete()
                    true
                }
                App.toast(App.str(if (written) R.string.exported else R.string.ocr_no_text))
            }
        }
        txtLauncher("$base.txt")
    }

    fun extractImages() {
        if (s.info?.canCopy != true) { st.dialog = Dlg.Restricted; return }
        if (!redactionGate()) return
        // 1.3.7 beta.8 (redesign 1.17): first show the pictures, the user picks which ones become PNG files
        st.dialog = Dlg.ImagePicker
    }

    fun extractImagesZip() {
        if (s.info?.canCopy != true) { st.dialog = Dlg.Restricted; return }
        if (!redactionGate()) return
        pendingZip = { uri ->
            App.launchBusy(App.str(R.string.exporting)) {
                val n = withContext(Dispatchers.IO) {
                    val zip = File(ctx.cacheDir, "export/images_${System.nanoTime()}.zip").apply { parentFile?.mkdirs() }
                    s.requireReadableOutput()
                    val source = s.authorizedWorkingCopy(ctx, DocumentAccess.COPY)
                    val n = try { PdfTools.extractImages(source, zip) } finally { source.delete() }
                    FileIO.writeToUri(ctx, zip, uri); zip.delete(); n
                }
                App.toast(App.str(R.string.images_extracted, n))
            }
        }
        zipLauncher("$base-images.zip")
    }

    /** Writes a separately produced PDF (protect/compress results) to a user-chosen place. */
    fun saveResultAs(file: File, suggested: String) {
        if (!redactionGate()) return
        pendingPdf = { uri ->
            App.launchBusy(App.str(R.string.saving)) {
                withContext(Dispatchers.IO) { FileIO.writeToUri(ctx, file, uri) }
                App.toast(App.str(R.string.saved))
            }
        }
        pdfLauncher(suggested)
    }

    /** true when less than a third of the OCR line is already covered by real text */
    private fun notCovered(b: RectF2, ex: List<RectF2>): Boolean {
        val area = ((b.right - b.left) * (b.bottom - b.top)).coerceAtLeast(1f)
        var cov = 0f
        for (e in ex) {
            val w = minOf(b.right, e.right) - maxOf(b.left, e.left); val h = minOf(b.bottom, e.bottom) - maxOf(b.top, e.top)
            if (w > 0 && h > 0) { cov += w * h; if (cov > area * 0.33f) return false }
        }
        return true
    }

    fun runOcr(pages: List<Int>, output: OcrOutput, force: Boolean) {
        if (s.info?.canCopy != true) { st.dialog = Dlg.Restricted; return }
        if (!redactionGate()) return
        // 1.15 (owner 14.12.2026): OCR runs in the background with its progress in a small pill; the document stays usable
        if (App.background != null) { App.toast(App.str(R.string.bg_already)); return }
        App.launchBackground(App.str(R.string.ocr_running), Diagnostics.Operation.OCR) {
            val pageCount = s.geoms.size
            val lines = HashMap<Int, List<OcrLine>>()
            var skipped = 0
            val confs = ArrayList<Float>()
            val rev = s.current.rev
            val r = s.renderer ?: throw java.io.IOException("No page renderer")
            pages.forEachIndexed { i, p ->
                ensureActive()
                App.background = App.background?.copy(text = App.str(R.string.ocr_page, i + 1, pages.size), fraction = i.toFloat() / pages.size)
                // pages that already have text: with "also logos and pictures" only the parts that are not text yet are added
                var existing: List<RectF2>? = null
                if (output == OcrOutput.SEARCHABLE) {
                    val sc = withContext(Dispatchers.IO) { runCatching { PdfEngine.scanPage(rev, p) }.getOrNull() }
                    val has = sc != null && (sc.hasText || sc.chars.isNotEmpty())
                    if (has && !force) { skipped++; return@forEachIndexed }
                    if (has) existing = sc!!.chars.map { it.box }
                }
                val g = s.geoms[p]
                val k = 2200f / max(g.width, g.height)
                val bmp = withContext(Dispatchers.IO) { r.renderBlocking(p, (g.width * k).roundToInt(), (g.height * k).roundToInt(), print = true) } ?: throw java.io.IOException("Page render failed")
                val res = OcrEngine.recognize(bmp, 1f / k)
                bmp.recycle()
                res.lines.lastOrNull { it.text.isNotBlank() }?.text?.let { t -> App.background = App.background?.copy(preview = t.take(120), fraction = (i + 1f) / pages.size) }
                val recognized = if (output == OcrOutput.SEARCHABLE) res.words.ifEmpty { res.lines } else res.lines
                lines[p] = existing?.let { ex -> recognized.filter { notCovered(it.box, ex) } } ?: recognized
                res.confidence?.let { confs += it }
            }
            App.background = App.background?.copy(text = App.str(R.string.ocr_writing), fraction = 1f)
            // pages added, removed or moved meanwhile: the recognised positions no longer fit — stop safely
            if (s.geoms.size != pageCount) { App.info = App.str(R.string.bg_pages_changed); App.stopOperation(Diagnostics.Outcome.CANCELLED) }
            val total = lines.values.sumOf { it.size }
            val lowConf = confs.isNotEmpty() && confs.average() < 0.6
            if (total == 0) { App.info = App.str(if (skipped > 0) R.string.ocr_nothing_skipped else R.string.ocr_no_text); App.stopOperation(Diagnostics.Outcome.UNSUPPORTED) }
            when (output) {
                OcrOutput.SEARCHABLE -> {
                    s.commitNative { a, b ->
                        PdfTools.addOcrLayer(a, b, lines)
                        check(PdfTools.pageTexts(b).filterIndexed { page, _ -> page in lines.keys }.any { it.isNotBlank() })
                    }
                    // verify the text layer is really extractable now
                    val ok = withContext(Dispatchers.IO) { PdfTools.pageTexts(s.current.rev).filterIndexed { i, _ -> i in lines.keys }.any { it.isNotBlank() } }
                    App.toast(App.str(R.string.ocr_done_searchable, lines.size, total) +
                        (if (skipped > 0) "\n" + App.str(R.string.ocr_skipped, skipped) else "") +
                        (if (lowConf) "\n" + App.str(R.string.ocr_low_conf) else "") +
                        (if (!ok) "\n" + App.str(R.string.ocr_verify_failed) else ""))
                }
                OcrOutput.RECONSTRUCT -> {
                    val out = File(ctx.cacheDir, "export/recon_${System.nanoTime()}.pdf").apply { parentFile?.mkdirs() }
                    withContext(Dispatchers.IO) { PdfTools.reconstruct(s.geoms, lines, out) }
                    App.openFile(out, "$base-reconstructed.pdf") { ns -> App.go(Screen.Workspace(ns.id, WsMode.EDIT)) }
                    App.info = App.str(R.string.ocr_reconstruct_note) + if (lowConf) "\n" + App.str(R.string.ocr_low_conf) else ""
                }
                OcrOutput.TEXT -> {
                    val text = lines.toSortedMap().values.joinToString("\n\n") { l -> l.joinToString("\n") { it.text } }
                    pendingTxt = { uri ->
                        App.launchBusy(App.str(R.string.saving)) {
                            withContext(Dispatchers.IO) {
                                val f = File(ctx.cacheDir, "export/ocr_${System.nanoTime()}.txt").apply { parentFile?.mkdirs() }
                                f.writeText(text, Charsets.UTF_8); FileIO.writeToUri(ctx, f, uri); f.delete()
                            }
                            App.toast(App.str(R.string.saved))
                        }
                    }
                    txtLauncher("$base-ocr.txt")
                }
            }
        }
    }

    fun compress(level: CompressLevel) {
        if (!redactionGate()) return
        App.launchBusy(App.str(R.string.compressing), Diagnostics.Operation.COMPRESS) {
            val src = s.exportCurrent(ctx, stampSignatures = !Prefs.flattenOnSave)
            val out = File(ctx.cacheDir, "export/compressed_${System.nanoTime()}.pdf")
            val changed = withContext(Dispatchers.IO) { PdfTools.compress(src, out, level) }
            val before = src.length(); val after = out.length()
            src.delete()
            if (after >= before) {
                App.info = App.str(R.string.compress_no_gain, FileIO.human(before), FileIO.human(after)); out.delete()
            } else {
                App.info = App.str(R.string.compress_result, FileIO.human(before), FileIO.human(after), changed) +
                    if (level != CompressLevel.LOSSLESS) "\n" + App.str(R.string.compress_quality_note) else ""
                saveResultAs(out, "$base-compressed.pdf")
            }
        }
    }

    fun protect(userPw: String, ownerPw: String, print: Boolean, copy: Boolean, modify: Boolean) {
        if (!redactionGate()) return
        App.launchBusy(App.str(R.string.protecting)) {
            val src = s.authorizedWorkingCopy(ctx, DocumentAccess.OWNER, !Prefs.flattenOnSave)
            val out = File(ctx.cacheDir, "export/protected_${System.nanoTime()}.pdf")
            withContext(Dispatchers.IO) {
                PdfTools.protect(src, out, userPw, ownerPw, print, copy, modify)
                PdfEngine.withDoc(out, userPw) { require(it.isEncrypted) }
                src.delete()
            }
            App.info = App.str(R.string.protect_note)
            saveResultAs(out, "$base-protected.pdf")
        }
    }

    fun watermark(text: String, opacity: Float, size: Float, angle: Float, color: Int, font: String, image: File?, imageFrac: Float,
                  pages: Collection<Int>? = null, tiled: Boolean = false) {
        App.launchBusy(App.str(R.string.applying)) {
            val bmp = image?.let { withContext(Dispatchers.IO) { PdfTools.loadBitmapOriented(it.absolutePath, 2000) } }
            s.commitNative { a, b -> PdfTools.watermark(a, b, text, opacity, size, angle, pages, color = color, fontName = font, image = bmp, imageWidthFrac = imageFrac, tiled = tiled) }
        }
    }

    fun flattenAnnotations() {
        App.launchBusy(App.str(R.string.applying)) { s.commitNative { a, b -> PdfTools.flattenAnnotations(a, b) } }
    }



    /** Applies all redaction marks into a NEW verified copy and opens it; the working document is unchanged. */
    fun applyRedaction() {
        val marks = s.current.overlays.filter { it.kind == io.github.karlagathon.signumpdf.pdf.OverlayKind.REDACT }
        if (marks.isEmpty()) { App.toast(App.str(R.string.redact_none)); return }
        App.launchBusy(App.str(R.string.redacting)) {
            val (output, pages) = s.applyMarkedRedactions(ctx)
            App.openFile(output, "$base-redacted.pdf") { ns ->
                App.go(Screen.Workspace(ns.id, WsMode.VIEW))
                App.info = App.str(R.string.redact_done, pages)
                output.delete()
            }
        }
    }

    /** Adds a new form field centred on the tapped point (display space), with a unique name. */
    fun addField(page: Int, x: Float, y: Float, type: io.github.karlagathon.signumpdf.pdf.PdfTools.NewField) {
        App.launchBusy(App.str(R.string.applying)) {
            val existing = withContext(Dispatchers.IO) { runCatching { PdfTools.readFields(s.current.rev) }.getOrDefault(emptyList()) }.map { it.name }.toSet()
            val base = when (type) { io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.TEXT -> "Text"; io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.CHECKBOX -> "Check"; io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.DROPDOWN -> "Choice"; io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.DATE -> "Date"; io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.NUMBER -> "Number" }
            var n = 1; while ("$base$n" in existing) n++
            val (preferredWidth, preferredHeight) = when (type) { io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.CHECKBOX -> 14f to 14f; io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.DATE, io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.NUMBER -> 110f to 22f; io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.DROPDOWN -> 150f to 22f; else -> 180f to 22f }
            val opts = st.pendingFieldOptions
            val g = s.geoms.getOrNull(page) ?: throw IllegalArgumentException()
            require(g.width.isFinite() && g.height.isFinite() && minOf(g.width, g.height) >= 8f && x.isFinite() && y.isFinite())
            val w = minOf(preferredWidth, g.width)
            val h = minOf(preferredHeight, g.height)
            val l = (x - w / 2).coerceIn(0f, g.width - w); val t = (y - h / 2).coerceIn(0f, g.height - h)
            s.commitNative { a, b -> PdfTools.addField(a, b, page, io.github.karlagathon.signumpdf.pdf.RectF2(l, t, l + w, t + h), type, "$base$n", options = opts) }
            App.toast(App.str(R.string.field_added, "$base$n"))
        }
    }

    fun deleteField(name: String) = App.launchBusy(App.str(R.string.applying)) { s.commitNative { a, b -> PdfTools.deleteField(a, b, name) } }
    fun renameField(name: String, to: String) = App.launchBusy(App.str(R.string.applying)) { s.commitNative { a, b -> PdfTools.renameField(a, b, name, to) } }

    // ------------------------------------------------------------------ text selection / inline editing

    fun copySelection(sel: TextSel) {
        if (s.info?.canCopy != true) { st.dialog = Dlg.Restricted; return }
        if (!redactionGate()) return
        val sc = st.scans[st.scanKey(sel.page)] ?: return
        val text = selectionText(sc, sel)
        ctx.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("text", text))
        App.toast(App.str(R.string.copied_chars, text.length))
        st.textSel = null
    }

    fun printSelection(page: Int, bounds: RectF2) {
        if (!redactionGate()) return
        val activity = App.activity ?: return
        if (s.info?.canPrint != true) { st.dialog = Dlg.Restricted; return }
        App.launchBusy(App.str(R.string.preparing)) {
            val current = s.authorizedWorkingCopy(ctx, DocumentAccess.PRINT, !Prefs.flattenOnSave)
            val clipped = File(ctx.cacheDir, "selection_${System.nanoTime()}.pdf")
            try {
                withContext(Dispatchers.IO) { PdfTools.cropSelection(current, clipped, page, bounds) }
                io.github.karlagathon.signumpdf.print.Printing.print(activity, clipped, base)
            } finally {
                current.delete()
            }
        }
    }

    fun printSelection(selection: TextSel) {
        val scan = st.scans[st.scanKey(selection.page)] ?: return
        val lines = selectionLines(scan, selection)
        if (lines.isEmpty()) return
        val bounds = RectF2(lines.minOf { it.left }, lines.minOf { it.top }, lines.maxOf { it.right }, lines.maxOf { it.bottom })
        printSelection(selection.page, bounds)
    }

    fun markSelection(sel: TextSel, type: io.github.karlagathon.signumpdf.pdf.MarkupType, comment: String?, style: io.github.karlagathon.signumpdf.ui.components.MarkStyle156? = null) {
        val sc = st.scans[st.scanKey(sel.page)] ?: return
        val lines = selectionLines(sc, sel)
        val color = style?.argb ?: st.markupColor(type)
        PdfTools.highlightOpacity = Prefs.markOpacity145
        App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
            s.commitNative(access = DocumentAccess.ANNOTATE) { a, b -> PdfTools.addMarkup(a, b, sel.page, lines, type, color, comment, width = style?.width ?: 1f, opacity = style?.opacity) }
            st.textSel = null
            if (st.dialog is Dlg.Comment) st.dialog = null
            st.tool = Tool.SELECT
        }
    }

    /** Opens the edit box with exactly the selected text (nested text is made editable first). */
    /** Removes the selected text itself (only the selection; scanned text is covered white). */
    fun eraseSelection(sel: TextSel) = editSelection(sel, erase = true)

    /**
     * 1.4.0 (owner 16.12.2026: "text I added and saved can't be moved, resized or turned after reopening"): after Save
     * the added text is part of the page. "Move" takes the selected text out of the page content (verified, like Erase)
     * and puts it back as a text box with every handle — move, size, rotate and the move pad.
     */
    /** the colour a text has on the page: the dot in its place that differs most from the paper around it (1.6.1; it always became black) */
    private suspend fun inkOf161(page: Int, r: RectF2): Int {
        val g = s.geoms.getOrNull(page) ?: return 0xFF000000.toInt()
        val k = (4f).coerceAtMost(3000f / g.width.coerceAtLeast(1f)); val w = (r.width * k).roundToInt().coerceIn(4, 1600); val h = (r.height * k).roundToInt().coerceIn(4, 1600)
        val b = s.renderer?.renderPart(page, (g.width * k).roundToInt(), (g.height * k).roundToInt(), (r.left * k).roundToInt(), (r.top * k).roundToInt(), w, h) ?: return 0xFF000000.toInt()
        return withContext(Dispatchers.Default) { val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height); b.recycle(); io.github.karlagathon.signumpdf.pdf.Ink161.of(px) }
    }

    /** [cut] = false: only the copy, the page stays as it is; [change] = what is different about the new object, before it is placed */
    fun liftSelection(sel: TextSel, cut: Boolean = true, change: (io.github.karlagathon.signumpdf.pdf.Overlay) -> io.github.karlagathon.signumpdf.pdf.Overlay = { it }) {
        val cached = st.scans[st.scanKey(sel.page)] ?: return
        val n = sel.norm()
        val text = selectionText(cached, n).trim()
        val lineRects = selectionLines(cached, n)
        if (text.isBlank() || lineRects.isEmpty()) return
        if (s.info?.canModify != true) { st.dialog = Dlg.Restricted; return }
        st.textSel = null
        App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
            fun overlap(a: io.github.karlagathon.signumpdf.pdf.RectF2, b: io.github.karlagathon.signumpdf.pdf.RectF2) =
                maxOf(0f, minOf(a.right, b.right) - maxOf(a.left, b.left)) * maxOf(0f, minOf(a.bottom, b.bottom) - maxOf(a.top, b.top))
            val sc = withContext(Dispatchers.IO) { PdfEngine.scanPage(s.current.rev, sel.page) }
            val parts = lineRects.mapNotNull { r -> sc.runs.maxByOrNull { overlap(it.bounds, r) }?.takeIf { overlap(it.bounds, r) > 0f && !it.invisible }?.let { it to r } }
            if (parts.isEmpty()) { App.toast(App.str(R.string.edit_not_here)); return@launchBusy }
            val run = parts.first().first
            // 1.5.8 (owner 23.12.2026): a line can be written in several pieces (a bullet and its text): every chosen
            // piece leaves the page, not only the longest one — the bullet used to stay behind and was there twice
            val chosen = io.github.karlagathon.signumpdf.pdf.Column161.pick(cached.chars, n.a, n.b, n.band).filter { it.text.isNotBlank() }
            val rest = lineRects.flatMap { r -> sc.runs.filter { q -> !q.invisible && parts.none { it.first === q && it.second === r } &&
                overlap(q.bounds, r) > 0f && chosen.any { ch -> ((ch.box.left + ch.box.right) / 2).let { x -> ((ch.box.top + ch.box.bottom) / 2).let { y -> r.contains(x, y) && q.bounds.contains(x, y) } } } &&
                parts.none { (p, pr) -> pr === r && p.bounds.contains((q.bounds.left + q.bounds.right) / 2, (q.bounds.top + q.bounds.bottom) / 2) } }.map { it to r } }
            // 1.8.0 (owner's video): white letters on a coloured picture were measured as "paper"; the document says itself which colour they have
            val ink = parts.maxByOrNull { it.second.width }?.first?.ink?.let { io.github.karlagathon.signumpdf.pdf.Ink161.exact(it) }
                ?: lineRects.maxByOrNull { it.width }?.let { inkOf161(sel.page, it) } ?: 0xFF000000.toInt()
            if (cut) s.commitNative { src, out ->
                // 1.5.9: only the chosen letters leave the line, the rest of it does not move
                if (runCatching { io.github.karlagathon.signumpdf.pdf.TextCut159.cut(src, out, sel.page, chosen) }.getOrDefault(false)) return@commitNative
                out.delete()
                var cur = src
                // the small pieces first; one that cannot be taken out safely stays, as it always did
                rest.forEachIndexed { i, (r, rect) ->
                    val next = File(out.parentFile, out.nameWithoutExtension + "_r$i.pdf")
                    if (runCatching { PdfEngine.replaceInRun(cur, next, sel.page, r.opIndices, rect, "", null).verified }.getOrDefault(false)) {
                        if (cur != src) cur.delete()
                        cur = next
                    } else next.delete()
                }
                parts.forEachIndexed { i, (r, rect) ->
                    val next = if (i == parts.size - 1) out else File(out.parentFile, out.nameWithoutExtension + "_l$i.pdf")
                    val res = PdfEngine.replaceInRun(cur, next, sel.page, r.opIndices, rect, "", null)
                    if (!res.verified) throw io.github.karlagathon.signumpdf.pdf.UnsupportedEditException("unverified lift")
                    if (cur != src) cur.delete()
                    cur = next
                }
            }
            val size = run.fontSize.takeIf { it.isFinite() && it > 1f } ?: (lineRects.first().height * 0.8f)
            val bold = run.fontName.contains("Bold", true); val italic = run.fontName.contains("Italic", true)
            val family = io.github.karlagathon.signumpdf.pdf.DocumentFonts.like(run.fontName).takeIf { PdfEngine.supportsDocumentText(text.replace('\n', ' '), it, bold, italic) }
                ?: io.github.karlagathon.signumpdf.pdf.DocumentFonts.DEFAULT_ID
            val (w, h) = OverlayRender.measureText(ctx, text, size, bold, family, italic)
            // 1.5.9: on the very same line as before (a letter box is .9 of its size above the line and .22 below; the object starts 2 pt in)
            val first = chosen.firstOrNull()?.box ?: lineRects.first()
            val l = lineRects.minOf { it.left } - 2f; val t = first.top + first.height * (.9f / 1.12f) - size
            val o = io.github.karlagathon.signumpdf.pdf.Overlay(newId(), io.github.karlagathon.signumpdf.pdf.OverlayKind.TEXT, sel.page,
                l + w / 2f, t + h / 2f, w, h, text = text, fontSize = size, bold = bold, italic = italic, fontFamilyId = family, color = ink)
            st.add(change(o))
            st.selected = o.id
        }
    }

    fun deleteAnnotation(page: Int, a: io.github.karlagathon.signumpdf.pdf.AnnotHit, offerUndo: Boolean = false) {
        App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
            s.commitNative(access = DocumentAccess.ANNOTATE) { x, y -> check(PdfTools.annotations(x, page).any { it == a })
                PdfTools.deleteAnnotation(x, y, page, a.index) }
            st.annotSel = null
            if (st.dialog is Dlg.NoteView) st.dialog = null
            // 1.5.3: the clean page has no Undo button, so it is offered right here
            if (offerUndo) App.toastAction(App.str(R.string.d153_note_removed), App.str(R.string.undo)) { App.scope.launch { s.undo() } }
        }
    }

    /** 1.4.5 item 18: new colour (and the chosen see-through) for an existing highlight / underline / strike-out */
    fun restyleAnnotation(page: Int, a: io.github.karlagathon.signumpdf.pdf.AnnotHit, argb: Int, style: io.github.karlagathon.signumpdf.ui.components.MarkStyle156? = null) {
        PdfTools.highlightOpacity = Prefs.markOpacity145
        App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
            s.commitNative(access = DocumentAccess.ANNOTATE) { x, y -> check(PdfTools.annotations(x, page).any { it == a })
                check(PdfTools.restyleMarkup(x, y, page, a.index, argb, width = style?.width, opacity = style?.opacity)) }
            st.annotSel = null
        }
    }

    fun setNoteText(page: Int, a: io.github.karlagathon.signumpdf.pdf.AnnotHit, text: String) {
        App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
            s.commitNative(access = DocumentAccess.ANNOTATE) { x, y -> check(PdfTools.annotations(x, page).any { it == a })
                PdfTools.setAnnotationText(x, y, page, a.index, text) }
            st.annotSel = null
            st.dialog = null
            st.tool = Tool.SELECT
        }
    }

    /**
     * Long-press where there is no text: find the drawn object there (logo, drawn signature, stamp, picture),
     * also inside nested page parts. Null -> nothing drawn there either.
     */
    /** local OCR for pages without a text layer (scanned tables → Excel) */
    private suspend fun ocrForEmptyPages(pdf: File): Map<Int, List<OcrLine>> {
        val texts = runCatching { PdfTools.pageTexts(pdf) }.getOrDefault(emptyList())
        val empty = texts.indices.filter { texts[it].isBlank() }
        if (empty.isEmpty()) return emptyMap()
        val geoms = PdfEngine.geoms(pdf)
        val out = HashMap<Int, List<OcrLine>>()
        PageRenderer(pdf).use { r ->
            for (p in empty) {
                val g = geoms[p]; val k = 2200f / max(g.width, g.height)
                val bmp = r.renderBlocking(p, (g.width * k).roundToInt(), (g.height * k).roundToInt(), print = true) ?: continue
                runCatching { out[p] = OcrEngine.recognize(bmp, 1f / k).lines }
                bmp.recycle()
            }
        }
        return out
    }

    fun sanitizeText(r: io.github.karlagathon.signumpdf.pdf.PdfExtra.SanitizeReport): String =
        if (r.total == 0) App.str(R.string.sanitize_nothing) else App.str(R.string.sanitize_done, r.javascript, r.attachments, r.actions, r.thumbnails + r.privateData, r.hiddenLayers) +
            (if (r.metadata) "\n" + App.str(R.string.sanitize_meta) else "")

    fun pickGraphic(page: Int, x: Float, y: Float, allowPageImage: Boolean = false, onNone: () -> Unit) {
        App.launchBusy(App.str(R.string.loading)) {
            val obj = withContext(Dispatchers.IO) {
                val revision = s.current.rev
                runCatching {
                    val direct = io.github.karlagathon.signumpdf.pdf.Graphics.objectAt(revision, page, x, y)
                    if (s.info?.canModify != true) return@runCatching direct
                    val expanded = File.createTempFile("graphic_", ".pdf", s.dir)
                    try {
                        if (!PdfTools.inlineForms(revision, expanded, page)) direct
                        else io.github.karlagathon.signumpdf.pdf.Graphics.objectAt(expanded, page, x, y)
                            ?.copy(requiresInlining = true) ?: direct
                    } finally {
                        expanded.delete()
                    }
                }.getOrNull()
            }
            // 1.4.0 (owner, VIKING CARE): the scanned image that fills the whole page is never picked by a simple tap —
            // only by a long press ("Select the page image"); a tap there does nothing
            val g = s.geoms.getOrNull(page)
            val pageImage = obj != null && g != null && obj.bounds.width * obj.bounds.height >= 0.7f * g.width * g.height
            // 1.4.6 item 4: on a scanned page a tap takes only the thing under the finger (logo, stamp, signature…)
            if (pageImage && !allowPageImage) {
                val region = withContext(Dispatchers.IO) { runCatching { findRegion(page, x, y) }.getOrNull() }
                if (region != null) st.region146 = RegionSel(page, region) else onNone()
            } else if (obj == null) onNone()
            // 1.5.9: a signature or a stamp out of the PDF becomes the same object as one that was just placed
            else if (!pageImage && obj.items.singleOrNull()?.image == true && s.info?.canModify == true && s.info?.hasSignatures != true && liftPicture159(obj)) Unit
            else st.nativeSel = NativeSel(page, io.github.karlagathon.signumpdf.pdf.ImageObj(-1, obj.bounds, 0, 0), obj.bounds, obj)
        }
    }

    private suspend fun liftPicture159(obj: io.github.karlagathon.signumpdf.pdf.GraphicObj): Boolean {
        val (entry, o) = s.commitLift159(io.github.karlagathon.signumpdf.data.HistoryLabel(R.string.object_moved, obj.page)) { a, b ->
            val dir = File(s.dir, "lifted")
            if (!obj.requiresInlining) io.github.karlagathon.signumpdf.pdf.LiftPicture159.lift(a, b, obj, dir)
            else { val expanded = File.createTempFile("graphic_", ".pdf", s.dir)
                try { if (PdfTools.inlineForms(a, expanded, obj.page)) io.github.karlagathon.signumpdf.pdf.LiftPicture159.lift(expanded, b, obj, dir) else null } finally { expanded.delete() } }
        } ?: return false
        st.lifted159 = entry to o.id; st.nativeSel = null; st.selected = o.id
        return true
    }

    fun flattenCover(cover: io.github.karlagathon.signumpdf.pdf.Overlay) {
        if (s.info?.canModify != true) { st.dialog = Dlg.Restricted; return }
        App.launchBusy(App.str(R.string.applying)) {
            val color = withContext(Dispatchers.IO) {
                val geom = s.geoms[cover.page]
                val width = 600
                val height = (width * geom.height / geom.width).roundToInt().coerceIn(1, 1500)
                val page = s.renderer?.renderBlocking(cover.page, width, height, print = true)
                    ?: return@withContext cover.color
                try {
                    val left = cover.cx - cover.w / 2 - 3f
                    val right = cover.cx + cover.w / 2 + 3f
                    val top = cover.cy - cover.h / 2 - 3f
                    val bottom = cover.cy + cover.h / 2 + 3f
                    val samples = listOf(left to top, right to top, left to bottom, right to bottom, cover.cx to top, cover.cx to bottom)
                        .mapNotNull { (x, y) ->
                            val px = (x / geom.width * width).toInt()
                            val py = (y / geom.height * height).toInt()
                            if (px in 0 until width && py in 0 until height) page.getPixel(px, py) else null
                        }.sortedBy { ((it shr 16) and 255) + ((it shr 8) and 255) + (it and 255) }
                    samples.getOrNull(samples.size / 2) ?: cover.color
                } finally {
                    page.recycle()
                }
            }
            s.commitNative(removeOverlay = cover.id, label = io.github.karlagathon.signumpdf.data.HistoryLabel(R.string.cover_white, cover.page)) { source, out ->
                PdfEngine.export(source, out, listOf(cover.copy(color = color)), { null }, stampSignatures = false)
            }
            st.selected = null
            val store = ctx.getSharedPreferences("signum", android.content.Context.MODE_PRIVATE)
            if (!store.getBoolean("cover_hint_v112", false)) {
                store.edit().putBoolean("cover_hint_v112", true).apply()
                App.info = App.str(R.string.cover_retains_content)
            }
        }
    }

    /** Eraser "delete for real": text, drawings and picture pixels under the white box are removed. */
    fun eraseArea(o: io.github.karlagathon.signumpdf.pdf.Overlay) {
        st.selected = null
        if (s.info?.canModify != true) { st.dialog = Dlg.Restricted; return }
        val area = RectF2(o.cx - o.w / 2, o.cy - o.h / 2, o.cx + o.w / 2, o.cy + o.h / 2)
        App.launchBusy(App.str(R.string.applying)) {
            var res: io.github.karlagathon.signumpdf.pdf.EraseResult? = null
            var textRuns = 0
            val ok = runCatching {
                s.commitNative { src, out ->
                    val dir = out.parentFile!!
                    val step0 = File(dir, out.nameWithoutExtension + "_e0.pdf")
                    if (!PdfTools.inlineForms(src, step0, o.page)) src.copyTo(step0, overwrite = true)
                    var cur = step0
                    // text: only the characters inside the box, run by run
                    val runs = PdfEngine.scanPage(cur, o.page).runs.filter { it.bounds.left < area.right && it.bounds.right > area.left && it.bounds.top < area.bottom && it.bounds.bottom > area.top }
                    // later runs first, so earlier operator indices stay valid
                    for (r in runs.sortedByDescending { it.opIndices.maxOrNull() ?: 0 }) {
                        val next = File(dir, out.nameWithoutExtension + "_t$textRuns.pdf")
                        runCatching { PdfEngine.replaceInRun(cur, next, o.page, r.opIndices, area, "") }.onSuccess { if (cur != step0) cur.delete(); cur = next; textRuns++ }
                    }
                    res = io.github.karlagathon.signumpdf.pdf.Graphics.eraseGraphics(cur, out, o.page, area)
                    if (cur != step0) cur.delete(); step0.delete()
                }
            }.isSuccess
            st.remove(o.id)
            val r = res
            when {
                !ok || r == null -> App.toast(App.str(R.string.m180_no_delete))
                textRuns == 0 && r.paths == 0 && r.images == 0 -> { App.toast(App.str(R.string.erase_nothing)) }
                r.covered -> App.toast(App.str(R.string.erase_done_partly, textRuns + r.paths + r.images))
                else -> { val rev = s.current.rev; App.toastAction(App.str(R.string.m180_deleted), App.str(R.string.undo)) { App.scope.launch { if (s.current.rev == rev) s.undo() } } }
            }
        }
    }

    fun editSelection(sel: TextSel, erase: Boolean = false, caseOnly: Boolean = false, case: io.github.karlagathon.signumpdf.pdf.TextCase? = null) {
        val cached = st.scans[st.scanKey(sel.page)] ?: return
        val n = sel.norm()
        val text = selectionText(cached, n)
        val lineRects = selectionLines(cached, n)
        if (!caseOnly) st.textSel = null
        if (s.info?.canModify != true) { st.dialog = Dlg.Restricted; return }
        App.launchBusy(App.str(R.string.loading)) {
            fun overlap(a: io.github.karlagathon.signumpdf.pdf.RectF2, b: io.github.karlagathon.signumpdf.pdf.RectF2) =
                maxOf(0f, minOf(a.right, b.right) - maxOf(a.left, b.left)) * maxOf(0f, minOf(a.bottom, b.bottom) - maxOf(a.top, b.top))
            fun map(sc: io.github.karlagathon.signumpdf.pdf.PageScan) = lineRects.map { r -> r to sc.runs.maxByOrNull { overlap(it.bounds, r) }?.takeIf { overlap(it.bounds, r) > 0f } }
            var sc = withContext(Dispatchers.IO) { PdfEngine.scanPage(s.current.rev, sel.page) }
            var parts = map(sc)
            if (!caseOnly && parts.any { it.second == null }) {
                App.busy = App.busy?.copy(text = App.str(R.string.preparing_edit))
                var changed = false
                s.commitNative { a, b -> changed = PdfTools.inlineForms(a, b, sel.page); if (!changed) a.copyTo(b, overwrite = true) }
                if (changed) { sc = withContext(Dispatchers.IO) { PdfEngine.scanPage(s.current.rev, sel.page) }; parts = map(sc) } else s.undo()
            }
            val ok = parts.filter { it.second != null }
            if (ok.isEmpty()) { App.toast(App.str(if (erase) R.string.m180_no_delete else R.string.edit_not_here)); return@launchBusy }
            if (caseOnly && (parts.size != 1 || ok.singleOrNull()?.second?.invisible != false ||
                    s.info?.hasSignatures == true)) {
                App.toast(App.str(R.string.edit_not_here))
                return@launchBusy
            }
            val d = Dlg.EditSel(sel.page, text, ok.map { it.second!!.opIndices to it.first }, ok.any { it.second!!.invisible },
                caseOnly, s.current.rev, ok.singleOrNull()?.second, first = ok.first().second, styled = ok.all { !it.second!!.invisible && it.second!!.unicodeComplete })
            if (erase) saveSelectionEdit(d, "", null, erase = true) else if (case != null) saveSelectionEdit(d, case.convert(text, java.util.Locale.getDefault()), null) else if (caseOnly) st.dialog = d else startNativeEdit(d)
        }
    }

    /** Writes the edited selection: new text replaces the selected part of the first line, other selected parts are removed. */
    fun saveSelectionEdit(d: Dlg.EditSel, newText: String, format: io.github.karlagathon.signumpdf.pdf.TextFormat?, erase: Boolean = false) {
        val clean = newText.replace('\n', ' ')
        App.launchBusy(App.str(R.string.applying), if (d.caseOnly) Diagnostics.Operation.TEXT_CASE else Diagnostics.Operation.PDF_EDIT) {
            var res: io.github.karlagathon.signumpdf.pdf.EditResult? = null
            // 1.8.0: what can not be deleted is said in one sentence, with the way that always works
            suspend fun careful(work: suspend () -> Unit): Boolean = if (!erase) { work(); true } else try { work(); true } catch (e: io.github.karlagathon.signumpdf.pdf.UnsupportedEditException) { io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("DELETE_NOT_POSSIBLE"); App.toast(App.str(R.string.m180_no_delete)); false }
            val went = careful { s.commitNative { src, out ->
                if (d.revision != null && src != d.revision) {
                    throw io.github.karlagathon.signumpdf.pdf.UnsupportedEditException("text changed")
                }
                var cur = src
                d.parts.forEachIndexed { i, (ops, rect) ->
                    val next = if (i == d.parts.size - 1) out else File(out.parentFile, out.nameWithoutExtension + "_p$i.pdf")
                    val r = PdfEngine.replaceInRun(cur, next, d.page, ops, rect, if (i == 0) clean else "", if (i == 0) format else null, strictNative = d.caseOnly)
                    if (!r.verified) throw io.github.karlagathon.signumpdf.pdf.UnsupportedEditException("unverified selection")
                    if (i == 0) res = r
                    if (cur != src) cur.delete()
                    cur = next
                }
            } }
            if (!went) return@launchBusy
            if (st.dialog == d) st.dialog = null
            if (d.caseOnly) st.textSel = null
            val r = res ?: return@launchBusy
            when {
                erase && r.verified -> { val rev = s.current.rev; App.toastAction(App.str(R.string.m180_deleted), App.str(R.string.undo)) { App.scope.launch { if (s.current.rev == rev) s.undo() } } }
                !r.verified -> App.info = App.str(R.string.edit_verify_warn)
                r.mode == io.github.karlagathon.signumpdf.pdf.EditMode.SCAN_COVERED -> App.info = App.str(R.string.edit_scan_covered)
                r.mode == io.github.karlagathon.signumpdf.pdf.EditMode.SUBSTITUTED && format == null -> App.toast(App.str(R.string.edit_substituted_short))
                else -> App.toast(App.str(R.string.edit_saved_short))
            }
        }
    }

    /**
     * Opens the edit box for the text line at a point. Text inside nested objects (form XObjects) is first moved
     * into the page content (same look) so that every line becomes editable.
     */
    fun editAt(page: Int, x: Float, y: Float) {
        App.launchBusy(App.str(R.string.loading)) {
            fun runAt(sc: io.github.karlagathon.signumpdf.pdf.PageScan) = sc.runs.firstOrNull { it.bounds.contains(x, y, 2f) }
                ?: sc.runs.minByOrNull { r -> val dy = maxOf(r.bounds.top - y, 0f, y - r.bounds.bottom); val dx = maxOf(r.bounds.left - x, 0f, x - r.bounds.right); dx + dy * 3 }
                    ?.takeIf { r -> r.bounds.contains(x, y, 6f) }
            var sc = withContext(Dispatchers.IO) { PdfEngine.scanPage(s.current.rev, page) }
            var run = runAt(sc)
            if (run == null && sc.chars.any { it.box.contains(x, y, 3f) }) {
                App.busy = App.busy?.copy(text = App.str(R.string.preparing_edit))
                var changed = false
                s.commitNative { a, b -> changed = PdfTools.inlineForms(a, b, page); if (!changed) a.copyTo(b, overwrite = true) }
                if (changed) { sc = withContext(Dispatchers.IO) { PdfEngine.scanPage(s.current.rev, page) }; run = runAt(sc) }
                else s.undo()
            }
            if (run != null) startNativeEdit(Dlg.EditRun(page, run)) else App.toast(App.str(R.string.edit_not_here))
        }
    }

    /** set by the screen: automatic edit zoom at a page point for a font size (1.2.2) */
    var onEditZoom: (page: Int, x: Float, y: Float, fontPt: Float) -> Unit = { _, _, _, _ -> }
    var onEditZoomEnd: (page: Int, x: Float, y: Float) -> Unit = { _, _, _ -> }

    /**
     * Opens the selected text (or line) for editing directly on the page (1.2.2): a real text field over the text,
     * Match original font on by default. Style changes need a single-run, Unicode-complete line (engine limit).
     */
    fun startNativeEdit(d: Dlg) {
        val (page, run, text, rect, scanned) = when (d) {
            is Dlg.EditSel -> NativeStart(d.page, d.run ?: d.first, d.text, d.parts.firstOrNull()?.second ?: d.run?.bounds, d.scanned)
            is Dlg.EditRun -> NativeStart(d.page, d.run, d.run.text, d.run.bounds, false)
            else -> return
        }
        if (rect == null) { App.toast(App.str(R.string.edit_not_here)); return }
        // 1.5.6: a line written in many pieces, and only some words of it, can be coloured and restyled too
        val canStyle = !scanned && (if (d is Dlg.EditSel) d.styled else run != null && !run.invisible && run.unicodeComplete)
        st.dialog = null
        st.nativeEdit = NativeTextEdit(d, page, rect, text, text, run?.fontSize?.takeIf { it.isFinite() && it > 0f }, canStyle,
            bold = run?.fontName?.contains("Bold", true) == true, italic = run?.fontName?.contains("Italic", true) == true,
            rev = (d as? Dlg.EditSel)?.revision ?: s.current.rev)
        onEditZoom(page, (rect.left + rect.right) / 2f, (rect.top + rect.bottom) / 2f, run?.fontSize?.takeIf { it.isFinite() && it > 0f } ?: rect.height * 0.8f)
        if (run?.unicodeComplete == false) App.toast(App.str(R.string.edit_no_unicode))
        else if (run?.invisible == true || scanned) App.toast(App.str(R.string.edit_scan_hint))
    }

    private data class NativeStart(val page: Int, val run: io.github.karlagathon.signumpdf.pdf.TextRun?, val text: String,
                                   val rect: io.github.karlagathon.signumpdf.pdf.RectF2?, val scanned: Boolean)

    fun cancelNativeEdit() {
        val e = st.nativeEdit ?: return
        st.nativeEdit = null
        onEditZoomEnd(e.page, e.rect.left, e.rect.top)
    }

    /** Done: writes the edited text with the engine (original font when possible, honest message when similar). */
    fun saveNativeEdit() {
        val e = st.nativeEdit ?: return
        val base = e.baseSize ?: 12f
        val format = if (e.canStyle && e.family != null) io.github.karlagathon.signumpdf.pdf.TextFormat(
            e.bold, (e.size ?: base) / base, e.color, e.family, e.italic) else null
        // 1.3.7 beta: a custom format the user confirmed becomes the remembered one (the original style is never stored)
        if (format != null && e.family != null) NewTextStyle.remember(NewTextStyle(e.family, e.size ?: base, e.bold, e.italic,
            e.color ?: 0xFF000000.toInt(), NewTextStyle.remembered(e.family).underline))
        st.nativeEdit = null
        onEditZoomEnd(e.page, e.rect.left, e.rect.top)
        if (e.text == e.original && format == null && e.color == null) return
        if (e.canStyle && (format != null || e.color != null)) { saveStyled156(e, format); return }
        when (val d = e.d) {
            is Dlg.EditSel -> saveSelectionEdit(d, e.text, format)
            is Dlg.EditRun -> App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
                var mode = io.github.karlagathon.signumpdf.pdf.EditMode.NATIVE
                s.commitNative { src, out ->
                    if (e.rev != null && src != e.rev) throw io.github.karlagathon.signumpdf.pdf.UnsupportedEditException("stale revision")
                    val result = PdfEngine.replaceText(src, out, d.page, d.run.opIndices, e.text.replace('\n', ' '), format = format)
                    if (!result.verified) throw io.github.karlagathon.signumpdf.pdf.UnsupportedEditException("unverified text")
                    mode = result.mode
                }
                if (mode == io.github.karlagathon.signumpdf.pdf.EditMode.SCAN_COVERED) App.info = App.str(R.string.edit_scan_covered)
                else App.toast(App.str(if (mode == io.github.karlagathon.signumpdf.pdf.EditMode.SUBSTITUTED && format == null)
                    R.string.edit_substituted_short else R.string.edit_saved_short))
            }
            else -> Unit
        }
    }

    /** 1.5.6: a new colour keeps the letters of the document; a new font or size writes the chosen words again */
    private fun saveStyled156(e: NativeTextEdit, format: io.github.karlagathon.signumpdf.pdf.TextFormat?) {
        val d = e.d; val clean = e.text.replace('\n', ' '); val same = e.text == e.original
        val parts = when (d) { is Dlg.EditSel -> d.parts; is Dlg.EditRun -> listOf(d.run.opIndices to d.run.bounds); else -> return }
        App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
            s.commitNative { src, out ->
                if (e.rev != null && src != e.rev) throw io.github.karlagathon.signumpdf.pdf.UnsupportedEditException("stale revision")
                val r = io.github.karlagathon.signumpdf.pdf.Restyle156
                if (format != null) r.font(src, out, e.page, parts.mapIndexed { i, (ops, rect) -> io.github.karlagathon.signumpdf.pdf.Piece156(ops, rect, if (same) null else if (i == 0) clean else "") }, format) { ctx.assets.open(it) }
                else if (same) r.colour(src, out, e.page, parts.map { (ops, rect) -> io.github.karlagathon.signumpdf.pdf.Piece156(ops, rect) }, e.color!!)
                else {
                    // new words first (in the font of the document where it has the letters), then their colour
                    val made = ArrayList<File>(); var cur = src
                    parts.forEachIndexed { i, (ops, rect) ->
                        val next = File(out.parentFile, out.nameWithoutExtension + "_c$i.pdf"); made += next
                        if (!PdfEngine.replaceInRun(cur, next, e.page, ops, rect, if (i == 0) clean else "", null).verified) throw io.github.karlagathon.signumpdf.pdf.UnsupportedEditException("unverified text")
                        cur = next
                    }
                    try {
                        val piece = r.find(cur, e.page, parts.first().second, clean)
                        if (piece != null) r.colour(cur, out, e.page, listOf(piece), e.color!!) else if (clean.isBlank()) cur.copyTo(out, overwrite = true)
                        else throw io.github.karlagathon.signumpdf.pdf.UnsupportedEditException("new words not found")
                    } finally { made.forEach { it.delete() } }
                }
            }
            App.toast(App.str(R.string.edit_saved_short))
        }
    }

    /** Writes the inline edit into the PDF (real content change, verified by re-extraction). */
    fun applyInline() {
        val e = st.inlineEdit ?: return
        val styled = e.bold != e.run.fontName.contains("Bold", true) || e.sizeFactor != 1f || e.color != null
        if (e.text == e.run.text && !styled) {
            st.inlineEdit = null
            return
        }
        App.launchBusy(App.str(R.string.applying)) {
            var res: io.github.karlagathon.signumpdf.pdf.EditResult? = null
            s.commitNative { src, out ->
                res = PdfEngine.replaceText(src, out, e.page, e.run.opIndices, e.text,
                    format = if (styled) io.github.karlagathon.signumpdf.pdf.TextFormat(e.bold, e.sizeFactor, e.color) else null)
                if (res?.verified != true) throw io.github.karlagathon.signumpdf.pdf.UnsupportedEditException("unverified text")
            }
            st.inlineEdit = null
            val r = res ?: return@launchBusy
            when {
                !r.verified -> App.info = App.str(R.string.edit_verify_warn)
                r.mode == io.github.karlagathon.signumpdf.pdf.EditMode.SUBSTITUTED && !styled -> App.toast(App.str(R.string.edit_substituted_short))
                else -> App.toast(App.str(R.string.edit_saved_short))
            }
        }
    }

    // ------------------------------------------------------------------ 1.1.0 document tools

    private fun renderer(pdf: File): (Int, Int, Int) -> android.graphics.Bitmap? {
        val r = PageRenderer(pdf)
        return { p, w, h -> r.renderBlocking(p, w, h, print = true) }
    }

    /** Digital certificate signature over the current version (with everything placed on it) → saved as a new file. */
    fun certSign(certId: String, reason: String, location: String) {
        if (!redactionGate()) return
        App.launchBusy(App.str(R.string.signing)) {
            val src = s.exportCurrent(ctx, stampSignatures = false)
            val out = File(ctx.cacheDir, "export/signed_${System.nanoTime()}.pdf")
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val id = io.github.karlagathon.signumpdf.sign.CertStore.identity(certId)
                    io.github.karlagathon.signumpdf.sign.PdfSigner.sign(src, out, id, reason.ifBlank { null }, location.ifBlank { null }, Prefs.profileEmail.ifBlank { null })
                    io.github.karlagathon.signumpdf.sign.PdfSigner.verify(out).lastOrNull()?.valid == true
                }.also { src.delete() }
            }
            if (ok.getOrDefault(false)) { App.info = App.str(R.string.cert_signed_note); saveResultAs(out, "$base-signed.pdf") }
            else App.fail(ok.exceptionOrNull())
        }
    }

    fun verifySignatures() {
        App.launchBusy(App.str(R.string.checking)) {
            val r = withContext(Dispatchers.IO) { io.github.karlagathon.signumpdf.sign.PdfSigner.verify(if (s.originalRevision) s.originalFile else s.current.rev, if (s.originalRevision) s.password else null) }
            st.dialog = Dlg.Verify(r)
        }
    }

    /** Stamp / initials as an image the user places and resizes like any other object. */
    fun placeStamp(text: String, color: Int, framed: Boolean) = placeStamp(Stamps.Spec(text, color, framed = framed))

    fun placeStamp(spec: Stamps.Spec) {
        App.launchBusy(App.str(R.string.loading)) {
            val f = File(s.dir, "stamp_${newId()}.png")
            val (w, h) = withContext(Dispatchers.IO) { Stamps.render(spec, f) }
            st.pendingPlace = Overlay(newId(), OverlayKind.IMAGE, 0, 0f, 0f, w, h, ref = f.absolutePath, lockAspect = true)
            if (st.mode == WsMode.VIEW) st.mode = WsMode.EDIT
            placeHint159(st)
        }
    }

    fun repeatMonth(months: Int) {
        if (!redactionGate()) return
        App.launchBusy(App.str(R.string.applying)) {
            val src = s.exportCurrent(ctx, stampSignatures = false)
            val out = File(ctx.cacheDir, "export/month_${System.nanoTime()}.pdf")
            val n = withContext(Dispatchers.IO) { io.github.karlagathon.signumpdf.pdf.PdfExtra.repeatMonth(src, out, months).also { src.delete() } }
            if (n == 0) { App.info = App.str(R.string.repeat_none); out.delete(); return@launchBusy }
            App.info = App.str(R.string.repeat_done, n)
            val name = io.github.karlagathon.signumpdf.pdf.PdfExtra.shiftDates(base, months).let { if (it == base) "$base-next" else it }
            saveResultAs(out, "$name.pdf")
        }
    }

    fun pageNumbers(format: Int, position: Int, start: Int, skipFirst: Boolean, header: String, footer: String, size: Float,
                    only: ((Int) -> Boolean)? = null) {
        Prefs.pageNumFormat = format; Prefs.pageNumPos = position
        App.launchBusy(App.str(R.string.applying)) {
            s.commitNative { a, b -> io.github.karlagathon.signumpdf.pdf.PdfExtra.addPageNumbers(a, b, format, position, start, skipFirst, header, footer, size, App.str(R.string.pn_page), App.str(R.string.pn_of), only = only) }
            App.toast(App.str(R.string.done))
        }
    }

    fun addBookmark(page: Int, title: String) {
        App.launchBusy(App.str(R.string.applying)) {
            s.commitNative { a, b -> io.github.karlagathon.signumpdf.pdf.PdfExtra.addBookmark(a, b, page, title) }
            App.toast(App.str(R.string.bookmark_added))
        }
    }

    fun sanitize() {
        if (!redactionGate()) return
        App.launchBusy(App.str(R.string.sanitizing)) {
            val src = s.exportCurrent(ctx, stampSignatures = false)
            val out = File(ctx.cacheDir, "export/clean_${System.nanoTime()}.pdf")
            val r = withContext(Dispatchers.IO) { io.github.karlagathon.signumpdf.pdf.PdfExtra.sanitize(src, out).also { src.delete() } }
            App.info = sanitizeText(r)
            saveResultAs(out, "$base-clean.pdf")
        }
    }

    /** Share as a smaller file: images recompressed when that makes the file smaller, otherwise the original. */
    fun shareSmall() {
        if (!redactionGate()) return
        if (s.info?.encrypted == true) {
            // Compressors reserialize the security dictionary. Deliver the protected current revision intact.
            share()
            return
        }
        App.launchBusy(App.str(R.string.preparing)) {
            val src = s.exportCurrent(ctx, stampSignatures = !Prefs.flattenOnSave)
            val small = File(ctx.cacheDir, "export/small_${System.nanoTime()}.pdf")
            val use = withContext(Dispatchers.IO) {
                runCatching { PdfTools.compress(src, small, CompressLevel.BALANCED) }
                if (small.length() in 1 until src.length() && runCatching { PdfEngine.geoms(small).size == s.geoms.size }.getOrDefault(false)) small else src
            }
            App.toast(App.str(R.string.share_small_info, FileIO.human(src.length()), FileIO.human(use.length())))
            val staged = withContext(Dispatchers.IO) { FileIO.stageForShare(ctx, use, "$base.pdf").also { src.delete(); small.delete() } }
            App.activity?.startActivity(FileIO.shareIntent(ctx, listOf(staged), "application/pdf"))
        }
    }

    /** removes the password: the working copy is already decrypted, so the current version is saved unprotected */
    fun removePassword() {
        if (!redactionGate()) return
        App.launchBusy(App.str(R.string.preparing)) {
            val out = s.authorizedWorkingCopy(ctx, DocumentAccess.OWNER, !Prefs.flattenOnSave)
            saveResultAs(out, "$base-unlocked.pdf")
        }
    }

    fun translateText(text: String, from: String, to: String) {
        if (s.info?.canCopy != true) { st.dialog = Dlg.Restricted; return }
        if (!redactionGate()) return
        App.launchBusy(App.str(R.string.translating)) {
            val r = runCatching { io.github.karlagathon.signumpdf.ai.Translate.translateCode(text, from, to) }
            r.onSuccess { st.dialog = Dlg.Translated(text, it, from, to) }.onFailure { App.info = App.str(R.string.translate_failed) }
        }
    }

    /** AI summary in the mode chosen in settings (A offline, B Gemini Nano, C cloud with own key after confirmation). */
    /** 1.4.0: the summary starts with a short choice sheet (what, how long, which model) */
    fun summaryStart() {
        if (s.info?.canCopy != true) { st.dialog = Dlg.Restricted; return }
        if (!redactionGate()) return
        st.dialog = Dlg.SummaryStart
    }

    /** 1.4.0: run the chosen summary. [from]..[to] are 0-based pages; [max] key sentences; Nano only when chosen. */
    fun summaryRun(from: Int, to: Int, max: Int, nano: Boolean) {
        App.launchBusy(App.str(R.string.summarizing)) {
            if (nano && io.github.karlagathon.signumpdf.ai.NanoSummary.status(ctx) == io.github.karlagathon.signumpdf.ai.NanoSummary.Status.Download) {
                st.dialog = Dlg.NanoDownload; return@launchBusy
            }
            val all = pageTexts()
            val lo = from.coerceIn(0, (all.size - 1).coerceAtLeast(0)); val hi = to.coerceIn(lo, (all.size - 1).coerceAtLeast(0))
            val part = all.subList(lo, hi + 1)
            if (part.joinToString("").isBlank()) { App.info = App.str(R.string.summary_no_text); return@launchBusy }
            s.requireReadableOutput()
            val extractive = withContext(Dispatchers.Default) { io.github.karlagathon.signumpdf.ai.ExtractiveSummary.summarizePages(part, max) }
                .let { r -> r.copy(points = r.points.map { it.copy(page = it.page + lo) }) }
            if (nano) {
                val res = runCatching { io.github.karlagathon.signumpdf.ai.NanoSummary.summarize(ctx, part.joinToString("\n\n")) }
                res.onSuccess { text ->
                    val pts = text.lines().map { it.trim().trimStart('•', '*', '-', ' ') }.filter { it.isNotBlank() }
                        .map { io.github.karlagathon.signumpdf.ai.ExtractiveSummary.Point(it, -1, false) }
                    st.dialog = Dlg.SummaryResult(extractive.copy(points = pts), hi - lo + 1, true); return@launchBusy
                }.onFailure { App.toast(App.str(R.string.ai_nano_failed)) }
            }
            st.dialog = Dlg.SummaryResult(extractive, hi - lo + 1, false)
        }
    }

    fun summary(confirmedCloud: Boolean = false) {
        if (s.info?.canCopy != true) { st.dialog = Dlg.Restricted; return }
        if (!confirmedCloud) { summaryStart(); return }
        if (!redactionGate()) return
        val mode = Prefs.aiMode.let { if (it == 2) 0 else it }   // beta.17: no cloud summary any more
        if (mode == 2 && Prefs.aiKey.isBlank()) { App.info = App.str(R.string.ai_no_key); return }
        if (mode == 2 && !confirmedCloud) { st.dialog = Dlg.CloudConfirm; return }
        App.launchBusy(App.str(R.string.summarizing)) {
            // beta.28: the Nano model is offered for download (internet, once) instead of being fetched silently
            if (mode == 1 && io.github.karlagathon.signumpdf.ai.NanoSummary.status(ctx) == io.github.karlagathon.signumpdf.ai.NanoSummary.Status.Download) {
                st.dialog = Dlg.NanoDownload; return@launchBusy
            }
            val text = pageTexts().joinToString("\n\n")
            if (text.isBlank()) { App.info = App.str(R.string.summary_no_text); return@launchBusy }
            s.requireReadableOutput()
            val res: Result<String> = when (mode) {
                1 -> runCatching { io.github.karlagathon.signumpdf.ai.NanoSummary.summarize(ctx, text) }
                2 -> runCatching {
                    val lang = when (ctx.resources.configuration.locales[0].language) { "de" -> "German"; "bs" -> "Bosnian"; "hr" -> "Croatian"; "sr" -> "Serbian Cyrillic"; else -> "English" }
                    io.github.karlagathon.signumpdf.ai.CloudAi.ask(io.github.karlagathon.signumpdf.ai.CloudAi.Provider.entries[Prefs.aiProvider], Prefs.aiKey, io.github.karlagathon.signumpdf.ai.CloudAi.summaryPrompt(text, lang))
                }
                else -> runCatching { withContext(Dispatchers.Default) { io.github.karlagathon.signumpdf.ai.ExtractiveSummary.summarize(text).joinToString("\n") { "• $it" } } }
            }
            res.onSuccess { st.dialog = Dlg.Summary(it, mode) }.onFailure { e ->
                val fallback = io.github.karlagathon.signumpdf.ai.ExtractiveSummary.summarize(text).joinToString("\n") { "• $it" }
                App.toast(App.str(if (mode == 1) R.string.ai_nano_failed else R.string.ai_cloud_failed) + (e.message?.let { " ($it)" } ?: ""))
                st.dialog = Dlg.Summary(fallback, 0)
            }
        }
    }

    /** The user agreed: download Gemini Nano once (Google AICore, internet), then summarize. */
    fun downloadNanoAndSummarize() {
        App.launchBusy(App.str(R.string.ai_nano_downloading)) {
            val r = runCatching { io.github.karlagathon.signumpdf.ai.NanoSummary.download(ctx) }
            r.onSuccess { App.toast(App.str(R.string.ai_nano_ready)); summaryStart() }
                .onFailure { App.info = App.str(R.string.ai_nano_dl_failed) }
        }
    }

    fun exportFormData(kind: String) {
        if (s.info?.canCopy != true) { st.dialog = Dlg.Restricted; return }
        if (!redactionGate()) return
        val (name, mime) = when (kind) { "fdf" -> "$base.fdf" to "application/vnd.fdf"; "xml" -> "$base.xml" to "text/xml"; else -> "$base.xfdf" to "application/vnd.adobe.xfdf" }
        pendingAny = { uri ->
            App.launchBusy(App.str(R.string.exporting), Diagnostics.Operation.EXPORT) {
                val pdf = s.authorizedWorkingCopy(ctx, DocumentAccess.COPY)
                val r = withContext(Dispatchers.IO) { runCatching {
                    val out = File(ctx.cacheDir, "export/fd_${System.nanoTime()}_$name")
                    io.github.karlagathon.signumpdf.pdf.FormData.export(pdf, out, kind, s.name)
                    FileIO.writeToUri(ctx, out, uri); out.delete()
                }.also { pdf.delete() } }
                r.getOrThrow()
                App.toast(App.str(R.string.exported))
            }
        }
        anyLauncher(name, mime)
    }

    fun importFormData(uri: Uri) {
        App.launchBusy(App.str(R.string.applying)) {
            val bytes = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } } ?: return@launchBusy
            val values = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = io.github.karlagathon.signumpdf.pdf.FormData.parse(bytes)
                    io.github.karlagathon.signumpdf.pdf.FormData.match(raw, PdfTools.readFields(s.current.rev).map { it.name })
                }.getOrDefault(emptyMap())
            }
            if (values.isEmpty()) { App.info = App.str(R.string.formdata_none); return@launchBusy }
            var missing = emptyList<String>()
            s.commitNative(access = DocumentAccess.FILL) { a, b -> missing = PdfTools.fillFields(a, b, values, flatten = false) }
            App.info = App.str(R.string.formdata_imported, values.size - missing.size, values.size)
        }
    }
}

/** Files at least this big get the "send a smaller copy" offer before sharing (e-mail limits). */
const val SHARE_LARGE = 10L * 1024 * 1024

/** 1.8.2: the same end also for a document that is read in another view */
internal fun closeDocument182(s: io.github.karlagathon.signumpdf.data.DocumentSession) {
    Sessions.close(s.id)
    OverlayRender.forget()
    App.closeWorkspace(s.id)
}
