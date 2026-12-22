package io.github.karlagathon.signumpdf.pdf

import android.graphics.Bitmap
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.File
import java.io.OutputStream

/**
 * 1.3.7 beta.8 (redesign 1.17, owner 14.12.2026): "Export images" first shows every picture of the PDF;
 * the user picks one, several or all, and each is saved as its own PNG.
 */
object ImageExport {
    data class Found(val page: Int, val number: Int, val width: Int, val height: Int, val thumb: Bitmap?)

    private fun walk(d: PDDocument, visit: (page: Int, img: PDImageXObject) -> Unit) {
        val seen = HashSet<Any>()
        fun go(res: PDResources?, page: Int, depth: Int) {
            if (res == null || depth > 4) return
            for (name in res.xObjectNames) {
                val x = runCatching { res.getXObject(name) }.getOrNull() ?: continue
                if (!seen.add(x.cosObject)) continue
                when (x) {
                    is PDImageXObject -> visit(page, x)
                    is PDFormXObject -> go(x.resources, page, depth + 1)
                    else -> Unit
                }
            }
        }
        d.pages.forEachIndexed { i, p -> go(p.resources, i, 0) }
    }

    /** All pictures (each only once), with a small preview of at most [thumbSide] px. */
    fun list(src: File, thumbSide: Int = 220): List<Found> = PdfEngine.withDoc(src) { d ->
        val out = ArrayList<Found>()
        walk(d) { page, img ->
            val thumb = runCatching {
                val full = Pictures156.bitmap(img) ?: img.image
                val k = thumbSide.toFloat() / maxOf(full.width, full.height)
                if (k < 1f) Bitmap.createScaledBitmap(full, (full.width * k).toInt().coerceAtLeast(1), (full.height * k).toInt().coerceAtLeast(1), true)
                    .also { if (it !== full) full.recycle() } else full
            }.getOrNull()
            out += Found(page, out.size, img.width, img.height, thumb)
        }
        out
    }

    /** Writes the pictures [numbers] (as numbered by [list]) as PNG; [sink] gives the stream for each file name. */
    fun exportPng(src: File, numbers: Set<Int>, sink: (String) -> OutputStream?): Int = PdfEngine.withDoc(src) { d ->
        var n = 0
        var index = 0
        walk(d) { page, img ->
            val number = index++
            if (number !in numbers) return@walk
            val bmp = runCatching { Pictures156.bitmap(img) }.getOrNull() ?: return@walk
            try {
                sink("page${page + 1}_image${number + 1}.png")?.use { if (bmp.compress(Bitmap.CompressFormat.PNG, 100, it)) n++ }
            } finally { bmp.recycle() }
        }
        n
    }
}
