package io.github.karlagathon.signumpdf.pdf

import com.tom_roush.pdfbox.multipdf.LayerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import kotlin.math.min

/**
 * 1.3.7 beta.3 (redesign 1.20, agreed 14.12.2026): which pages go to the printer and how many on one sheet.
 * The pages stay vector (each page is placed as a form), nothing is rasterized.
 */
object PrintLayout {
    enum class Pick { ALL, CURRENT, ODD, EVEN, RANGE }

    /** 0-based page indices for a choice; null when a typed range is not valid. */
    fun pages(pick: Pick, pageCount: Int, current: Int, range: String): List<Int>? = when (pick) {
        Pick.ALL -> (0 until pageCount).toList()
        Pick.CURRENT -> listOf(current.coerceIn(0, (pageCount - 1).coerceAtLeast(0)))
        Pick.ODD -> (0 until pageCount step 2).toList()
        Pick.EVEN -> (1 until pageCount step 2).toList()
        Pick.RANGE -> PdfTools.parseRanges(range, pageCount)?.flatten()?.distinct()
    }?.takeIf { it.isNotEmpty() }

    /** Sheets of paper used (before duplex). */
    fun sheets(pages: Int, perSheet: Int): Int = if (pages <= 0) 0 else (pages + perSheet - 1) / perSheet

    /** Puts [perSheet] (1, 2 or 4) pages of [src] on each A4 sheet of [out] (2 = landscape, side by side). */
    fun nUp(src: File, out: File, perSheet: Int) {
        require(perSheet == 1 || perSheet == 2 || perSheet == 4)
        PDDocument.load(src).use { source ->
            PDDocument().use { doc ->
                val layer = LayerUtility(doc)
                val a4 = PDRectangle.A4
                val sheet = if (perSheet == 2) PDRectangle(a4.height, a4.width) else a4
                val cols = if (perSheet == 1) 1 else 2
                val rows = if (perSheet == 4) 2 else 1
                val margin = 18f
                val gap = 10f
                val cellW = (sheet.width - 2 * margin - (cols - 1) * gap) / cols
                val cellH = (sheet.height - 2 * margin - (rows - 1) * gap) / rows
                var index = 0
                while (index < source.numberOfPages) {
                    val page = PDPage(sheet)
                    doc.addPage(page)
                    PDPageContentStream(doc, page).use { cs ->
                        for (k in 0 until perSheet) {
                            val i = index + k
                            if (i >= source.numberOfPages) break
                            val form = layer.importPageAsForm(source, i)
                            val box = form.bBox
                            val scale = min(cellW / box.width, cellH / box.height)
                            val col = k % cols
                            val row = k / cols
                            val x = margin + col * (cellW + gap) + (cellW - box.width * scale) / 2
                            val y = sheet.height - margin - (row + 1) * cellH - row * gap + (cellH - box.height * scale) / 2
                            cs.saveGraphicsState()
                            cs.transform(Matrix(scale, 0f, 0f, scale, x - box.lowerLeftX * scale, y - box.lowerLeftY * scale))
                            cs.drawForm(form)
                            cs.restoreGraphicsState()
                        }
                    }
                    index += perSheet
                }
                doc.save(out)
            }
        }
    }
}
