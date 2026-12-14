package io.github.karlagathon.signumpdf.ui.workspace

import android.graphics.Bitmap
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import io.github.karlagathon.signumpdf.pdf.CompressLevel
import io.github.karlagathon.signumpdf.pdf.PdfTools
import java.io.File

/**
 * 1.3.7 beta.4 (redesign 1.19, agreed 14.12.2026): what "Share" sends. Every option really changes the file:
 * format, pages, a PDF password and removing hidden information (author, program, dates, XMP).
 */
internal enum class ShareFormat(val ext: String, val mime: String) {
    PDF("pdf", "application/pdf"), SMALL_PDF("pdf", "application/pdf"), JPG("jpg", "image/jpeg"),
    PNG("png", "image/png"), DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
}

internal object SharePrep {
    /**
     * Turns [src] (an unencrypted working copy) into the files to share inside [dir]. [pages] are 0-based (null = all).
     * Returns the files (images: one per page).
     */
    fun prepare(src: File, dir: File, base: String, format: ShareFormat, pages: List<Int>?, password: String?,
                stripHidden: Boolean): List<File> {
        dir.mkdirs()
        var current = src
        val temps = mutableListOf<File>()
        fun temp(tag: String) = File.createTempFile("share_${tag}_", ".pdf", dir).also { temps += it }
        try {
            if (pages != null) { val t = temp("pages"); PdfTools.extract(current, t, pages); current = t }
            if (stripHidden) { val t = temp("clean"); stripHiddenInfo(current, t); current = t }
            if (format == ShareFormat.SMALL_PDF) { val t = temp("small"); PdfTools.compress(current, t, CompressLevel.BALANCED); current = t }
            return when (format) {
                ShareFormat.PDF, ShareFormat.SMALL_PDF -> {
                    val out = File(dir, "$base.pdf")
                    if (!password.isNullOrEmpty())
                        PdfTools.protect(current, out, password, password, allowPrint = true, allowCopy = true, allowModify = false)
                    else current.copyTo(out, overwrite = true)
                    listOf(out)
                }
                ShareFormat.DOCX -> {
                    val out = File(dir, "$base.docx")
                    io.github.karlagathon.signumpdf.office.PdfToOffice.toDocx(current, out)
                    listOf(out)
                }
                ShareFormat.JPG, ShareFormat.PNG -> io.github.karlagathon.signumpdf.pdf.PageRenderer(current).use { r ->
                    val count = io.github.karlagathon.signumpdf.pdf.PdfEngine.withDoc(current) { it.numberOfPages }
                    val sizes = io.github.karlagathon.signumpdf.pdf.PdfEngine.withDoc(current) { d ->
                        (0 until count).map { d.getPage(it).mediaBox.let { b -> b.width to b.height } } }
                    (0 until count).map { i ->
                        val (w, h) = sizes[i]
                        val k = 200f / 72f
                        val bmp = r.renderBlocking(i, (w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1), print = true)
                            ?: throw java.io.IOException("render")
                        val out = File(dir, if (count == 1) "$base.${format.ext}" else "$base-${i + 1}.${format.ext}")
                        try {
                            out.outputStream().use { check(bmp.compress(
                                if (format == ShareFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 92, it)) }
                        } finally { bmp.recycle() }
                        out
                    }
                }
            }
        } finally { temps.forEach { it.delete() } }
    }

    /** Removes author, program, dates and XMP metadata; the pages are not touched. */
    fun stripHiddenInfo(src: File, out: File) {
        PDDocument.load(src).use { d ->
            d.documentInformation = PDDocumentInformation()
            d.documentCatalog.metadata = null
            d.save(out)
        }
    }
}
