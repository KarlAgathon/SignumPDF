package io.github.karlagathon.signumpdf.print

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintJob
import android.print.PrintManager
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import java.io.File
import java.io.FileOutputStream
import kotlin.concurrent.thread

/**
 * Quick Print through the Android Print Framework. Printer discovery, the printer list and final options belong
 * to the installed print services (Default Print Service, Mopria, manufacturer plug-ins). The actual PDF bytes
 * of the chosen revision are sent (vector, no screenshots); page ranges are cut with the PDF engine.
 */
object Printing {
    /** beta.18 (1.4.9): paper, colour and two-sided from Settings › About › Print as the dialog's starting values */
    fun defaults(): PrintAttributes {
        val P = io.github.karlagathon.signumpdf.data.Prefs
        val b = PrintAttributes.Builder()
            .setMediaSize(when (P.printPaper) { "LETTER" -> PrintAttributes.MediaSize.NA_LETTER; "A5" -> PrintAttributes.MediaSize.ISO_A5
                "LEGAL" -> PrintAttributes.MediaSize.NA_LEGAL; else -> PrintAttributes.MediaSize.ISO_A4 })
            .setColorMode(if (P.printMono) PrintAttributes.COLOR_MODE_MONOCHROME else PrintAttributes.COLOR_MODE_COLOR)
        if (android.os.Build.VERSION.SDK_INT >= 23)
            b.setDuplexMode(if (P.printDuplex) PrintAttributes.DUPLEX_MODE_LONG_EDGE else PrintAttributes.DUPLEX_MODE_NONE)
        return b.build()
    }

    fun print(activity: Activity, file: File, jobName: String): PrintJob? {
        val pm = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return null
        val pages = runCatching { PdfEngine.withDoc(file) { it.numberOfPages } }.getOrDefault(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
        return pm.print(jobName, PdfFileAdapter(activity.cacheDir, file, jobName, pages), defaults())
    }
}

class PdfFileAdapter(
    private val cacheDir: File,
    private val file: File,
    private val name: String,
    private val pageCount: Int,
) : PrintDocumentAdapter() {

    override fun onLayout(
        oldAttributes: PrintAttributes?, newAttributes: PrintAttributes, cancellationSignal: CancellationSignal,
        callback: LayoutResultCallback, extras: Bundle?,
    ) {
        if (cancellationSignal.isCanceled) { callback.onLayoutCancelled(); return }
        val info = PrintDocumentInfo.Builder(name)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(pageCount)
            .build()
        // The PDF has fixed page sizes; the print service scales to the chosen paper without clipping.
        callback.onLayoutFinished(info, oldAttributes == null)
    }

    override fun onWrite(
        pages: Array<out PageRange>, destination: ParcelFileDescriptor, cancellationSignal: CancellationSignal,
        callback: WriteResultCallback,
    ) {
        thread(name = "signum-print-write") {
            var tmp: File? = null
            try {
                val all = pages.any { it == PageRange.ALL_PAGES } || pageCount <= 0 ||
                    (pages.size == 1 && pages[0].start == 0 && pages[0].end >= pageCount - 1)
                val source = if (all) file else {
                    val wanted = pages.flatMap { (it.start..minOf(it.end, pageCount - 1)).toList() }.distinct().sorted()
                    File(cacheDir, "print").mkdirs()
                    tmp = File(cacheDir, "print/range_${System.nanoTime()}.pdf")
                    PdfTools.extract(file, tmp!!, wanted)
                    tmp!!
                }
                if (cancellationSignal.isCanceled) { callback.onWriteCancelled(); return@thread }
                FileOutputStream(destination.fileDescriptor).use { out ->
                    source.inputStream().use { ins ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            if (cancellationSignal.isCanceled) { callback.onWriteCancelled(); return@thread }
                            val n = ins.read(buf); if (n < 0) break
                            out.write(buf, 0, n)
                        }
                    }
                }
                callback.onWriteFinished(if (all) arrayOf(PageRange.ALL_PAGES) else pages.toList().toTypedArray())
            } catch (e: Throwable) {
                callback.onWriteFailed(e.javaClass.simpleName)
            } finally {
                tmp?.delete()
            }
        }
    }
}
