package io.github.karlagathon.signumpdf.ui.home

import android.net.Uri
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.DocumentSession
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.RecentDoc
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.print.Printing
import io.github.karlagathon.signumpdf.ui.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Home > Print: pick a file, prepare real printable PDF bytes, hand straight to Android's print dialog. */
object QuickPrint {
    fun printUri(uri: Uri) {
        val ctx = App.appCtx
        App.launchBusy(App.str(R.string.preparing_print)) {
            val meta = withContext(Dispatchers.IO) { FileIO.meta(ctx, uri) }
            val dir = File(ctx.cacheDir, "print").apply { mkdirs() }
            val raw = File(dir, "in_${System.nanoTime()}")
            withContext(Dispatchers.IO) { FileIO.copyToFile(ctx, uri, raw) }
            val name = FileIO.baseName(meta.name)
            val office = withContext(Dispatchers.IO) { io.github.karlagathon.signumpdf.office.OfficeConvert.detect(raw) }
            when {
                FileIO.looksLikePdf(raw) -> {
                    FileIO.persist(ctx, uri)
                    Prefs.addRecent(RecentDoc(uri.toString(), meta.name, meta.size, "application/pdf", System.currentTimeMillis()))
                    if (withContext(Dispatchers.IO) { PdfEngine.needsPassword(raw) || PdfEngine.info(raw).encrypted }) {
                        App.openFile(raw, meta.name) { s -> printSession(s, closeAfter = true) }
                    } else send(raw, name)
                }
                meta.mime.startsWith("image/") -> {
                    val pdf = File(dir, "img_${System.nanoTime()}.pdf")
                    val img = File(dir, "img_${System.nanoTime()}." + (if (meta.mime.contains("png")) "png" else "jpg"))
                    raw.renameTo(img)
                    withContext(Dispatchers.IO) { PdfTools.imagesToPdf(listOf(img), pdf, a4 = true, quality = 0.92f) }
                    send(pdf, name)
                }
                meta.mime.startsWith("text/plain") || meta.name.endsWith(".txt", true) -> {
                    val pdf = File(dir, "txt_${System.nanoTime()}.pdf")
                    val text = withContext(Dispatchers.IO) { raw.readText(Charsets.UTF_8) }
                    withContext(Dispatchers.IO) { PdfTools.textToPdf(text, pdf) }
                    send(pdf, name)
                }
                office == io.github.karlagathon.signumpdf.office.OfficeConvert.Kind.LEGACY_BINARY -> App.info = App.str(R.string.cv_legacy_office)
                office != io.github.karlagathon.signumpdf.office.OfficeConvert.Kind.UNKNOWN -> {
                    val pdf = File(dir, "office_${System.nanoTime()}.pdf")
                    val rep = withContext(Dispatchers.IO) { runCatching { io.github.karlagathon.signumpdf.office.OfficeConvert.toPdf(raw, pdf) } }
                        .getOrElse { App.info = App.str(R.string.err_convert); return@launchBusy }
                    App.info = io.github.karlagathon.signumpdf.ui.tools.officeReport(rep)
                    send(pdf, name)
                }
                else -> App.toast(App.str(R.string.print_unsupported_type))
            }
        }
    }

    private fun send(file: File, jobName: String) {
        val act = App.activity ?: return
        if (Printing.print(act, file, jobName) == null) App.toast(App.str(R.string.print_unavailable))
    }

    /**
     * 1.3.7 beta.3 (redesign 1.20): prints only [pages] (0-based, null = all) with [perSheet] pages on each sheet;
     * [original] = without the user's changes, signatures and notes. The printer is picked in Android's dialog.
     */
    fun printSessionWith(s: DocumentSession, original: Boolean, pages: List<Int>?, perSheet: Int) {
        App.launchBusy(App.str(R.string.preparing_print)) {
            s.requireReadableOutput()
            check(s.info?.canPrint == true)
            val dir = File(App.appCtx.cacheDir, "print").apply { mkdirs() }
            val base = if (original) withContext(Dispatchers.IO) {
                File(s.dir, "rev_0.pdf").copyTo(File.createTempFile("original_", ".pdf", dir), overwrite = true)
            } else s.authorizedWorkingCopy(App.appCtx, io.github.karlagathon.signumpdf.data.DocumentAccess.PRINT)
            val out = withContext(Dispatchers.IO) {
                var f = base
                val count = io.github.karlagathon.signumpdf.pdf.PdfEngine.withDoc(f) { it.numberOfPages }
                if (pages != null && pages.size < count) {
                    val part = File.createTempFile("pages_", ".pdf", dir)
                    io.github.karlagathon.signumpdf.pdf.PdfTools.extract(f, part, pages)
                    f = part
                }
                if (perSheet > 1) {
                    val sheet = File.createTempFile("nup_", ".pdf", dir)
                    io.github.karlagathon.signumpdf.pdf.PrintLayout.nUp(f, sheet, perSheet)
                    f = sheet
                }
                f
            }
            send(out, FileIO.baseName(s.name))
        }
    }

    /** Prints the current revision of an open document (placed objects included). */
    fun printSession(s: DocumentSession, closeAfter: Boolean = false, original: Boolean = false) {
        App.launchBusy(App.str(R.string.preparing_print)) {
            s.requireReadableOutput()
            check(s.info?.canPrint == true)
            val f = if (original) withContext(Dispatchers.IO) {
                val snapshot = File.createTempFile("original_", ".pdf", File(App.appCtx.cacheDir, "print").apply { mkdirs() })
                File(s.dir, "rev_0.pdf").copyTo(snapshot, overwrite = true)
            } else s.authorizedWorkingCopy(App.appCtx, io.github.karlagathon.signumpdf.data.DocumentAccess.PRINT)
            send(f, FileIO.baseName(s.name))
            if (closeAfter) Sessions.close(s.id)
        }
    }
}
