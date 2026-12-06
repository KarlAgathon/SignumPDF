package io.github.karlagathon.signumpdf.office

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import java.io.File
import java.math.BigDecimal
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min

/**
 * XLSX -> PDF: every worksheet is printed as a grid of its cells (cached values; formulas are not recalculated),
 * column widths from the sheet, bold cells, dates for date-formatted cells, number formats General/0/0.00/
 * thousands/percent. Wide sheets are scaled down to fit (to 60 %) and then split into column bands.
 * Not reproduced (reported): merged cells, cell fills/borders, charts, images, conditional formatting,
 * custom number formats beyond dates, print areas/headers/footers.
 */
object XlsxToPdf {
    class Cell(val col: Int, val text: String, val bold: Boolean, val right: Boolean)

    fun convert(src: File, out: File): ConversionReport {
        val pkg = OoxmlPackage.open(src)
        val wbPath = pkg.mainPart()?.takeIf { pkg.has(it) } ?: "xl/workbook.xml"
        val wb = pkg.xml(wbPath) ?: throw OfficeFormatException("no xl/workbook.xml – not an XLSX file")
        val rels = pkg.rels(wbPath)
        val shared = pkg.xml("xl/sharedStrings.xml")?.all("si")?.map { si ->
            si.child("t")?.text?.toString() ?: si.all("r").joinToString("") { it.child("t")?.text?.toString() ?: "" }
        }.orEmpty()
        val styles = pkg.xml("xl/styles.xml")
        val customFmt = styles?.child("numFmts")?.all("numFmt")?.associate { (it.attr("numFmtId") ?: "") to (it.attr("formatCode") ?: "") }.orEmpty()
        val fontsBold = styles?.child("fonts")?.all("font")?.map { it.child("b") != null && it.child("b")?.attr("val") != "0" }.orEmpty()
        val xfs = styles?.child("cellXfs")?.all("xf").orEmpty()
        val date1904 = wb.child("workbookPr")?.attr("date1904").let { it == "1" || it == "true" }
        val notes = LinkedHashSet<String>()
        var noCache = 0

        PDDocument().use { d ->
            val c = PdfComposer(d)
            var pages = 0
            for (sh in wb.child("sheets")?.all("sheet").orEmpty()) {
                if (sh.attr("state") == "hidden" || sh.attr("state") == "veryHidden") continue
                val path = rels[sh.attr("r:id") ?: continue] ?: continue
                val x = pkg.xml(path) ?: continue
                if (x.child("mergeCells") != null) notes += "merged cells"
                if (x.child("drawing") != null) notes += "charts/images on sheets"
                if (x.child("conditionalFormatting") != null) notes += "conditional formatting"
                val colW = HashMap<Int, Float>()
                for (cdef in x.child("cols")?.all("col").orEmpty()) {
                    val a = cdef.attr("min")?.toIntOrNull() ?: continue; val b = cdef.attr("max")?.toIntOrNull() ?: a
                    val w = cdef.attr("width")?.toFloatOrNull() ?: continue
                    if (cdef.attr("hidden") == "1") for (i in a..min(b, a + 16384)) colW[i - 1] = 0f
                    else for (i in a..min(b, a + 200)) colW[i - 1] = w * 5.6f
                }
                val defW = (x.child("sheetFormatPr")?.attr("defaultColWidth")?.toFloatOrNull() ?: 9.14f) * 5.6f
                val rows = ArrayList<Pair<Int, List<Cell>>>()
                var maxCol = 0
                for (r in x.child("sheetData")?.all("row").orEmpty()) {
                    if (r.attr("hidden") == "1") continue
                    val rn = r.attr("r")?.toIntOrNull() ?: (rows.lastOrNull()?.first?.plus(1) ?: 1)
                    val cells = ArrayList<Cell>()
                    var next = 0
                    for (cell in r.all("c")) {
                        val col = cell.attr("r")?.let { colIndex(it) } ?: next
                        next = col + 1
                        val t = cell.attr("t")
                        val v = cell.child("v")?.text?.toString()
                        if (cell.child("f") != null && v.isNullOrEmpty()) noCache++
                        val xf = cell.attr("s")?.toIntOrNull()?.let { xfs.getOrNull(it) }
                        val fmtId = xf?.attr("numFmtId") ?: "0"
                        val bold = xf?.attr("fontId")?.toIntOrNull()?.let { fontsBold.getOrNull(it) } ?: false
                        val (text, num) = when (t) {
                            "s" -> (v?.toIntOrNull()?.let { shared.getOrNull(it) } ?: "") to false
                            "inlineStr" -> (cell.child("is")?.let { it.child("t")?.text?.toString() ?: it.all("r").joinToString("") { r2 -> r2.child("t")?.text?.toString() ?: "" } } ?: "") to false
                            "b" -> (if (v == "1") "TRUE" else "FALSE") to false
                            "str", "e" -> (v ?: "") to false
                            else -> if (v == null) "" to false else formatNumber(v, fmtId, customFmt[fmtId], date1904) to true
                        }
                        if (text.isEmpty()) continue
                        cells += Cell(col, text, bold, num)
                        maxCol = max(maxCol, col)
                    }
                    if (cells.isNotEmpty()) rows += rn to cells
                }
                if (rows.isEmpty()) continue
                // columns without an explicit width grow to fit their content (like Excel's display of dates/numbers)
                val need = HashMap<Int, Float>()
                for ((_, cells) in rows) for (cl in cells) {
                    val tw = c.width(cl.text, TStyle(bold = cl.bold, size = 9f)) + 6f
                    if (tw > (need[cl.col] ?: 0f)) need[cl.col] = tw
                }
                val widths = (0..maxCol).map { i -> colW[i] ?: maxOf(defW, minOf(need[i] ?: 0f, 280f)) }
                pages += drawSheet(c, sh.attr("name") ?: "", rows, widths)
            }
            if (pages == 0) { d.addPage(PDPage(PDRectangle.A4)); pages = 1; notes += "workbook has no visible cell values" }
            if (noCache > 0) notes += "formulas without stored results ($noCache) are shown empty"
            PdfEngine.saveVerified(d, out)
            return ConversionReport(pages, notes.toList(), c.replacedChars)
        }
    }

    fun colIndex(ref: String): Int {
        var n = 0
        for (ch in ref) { if (ch in 'A'..'Z') n = n * 26 + (ch - 'A' + 1) else if (ch in 'a'..'z') n = n * 26 + (ch - 'a' + 1) else break }
        return max(0, n - 1)
    }

    private val builtinDate = setOf("14", "15", "16", "17", "22", "45", "46", "47")

    fun formatNumber(v: String, fmtId: String, custom: String?, date1904: Boolean): String {
        val d = v.toDoubleOrNull() ?: return v
        val isDate = fmtId in builtinDate || (custom != null && custom.replace(Regex("\"[^\"]*\"|\\[[^]]*]"), "").lowercase().let { f -> (f.contains('d') || f.contains('y')) && !f.contains('0') })
        if (isDate) return serialToDate(d, date1904, fmtId == "22" || custom?.contains('h') == true)
        return when (fmtId) {
            "1" -> String.format(java.util.Locale.ROOT, "%.0f", d)
            "2" -> String.format(java.util.Locale.ROOT, "%.2f", d)
            "3" -> String.format(java.util.Locale.US, "%,.0f", d)
            "4" -> String.format(java.util.Locale.US, "%,.2f", d)
            "9" -> String.format(java.util.Locale.ROOT, "%.0f%%", d * 100)
            "10" -> String.format(java.util.Locale.ROOT, "%.2f%%", d * 100)
            else -> runCatching { BigDecimal(v).stripTrailingZeros().toPlainString() }.getOrDefault(v).let { if (it.length > 15) String.format(java.util.Locale.ROOT, "%.10g", d) else it }
        }
    }

    private fun serialToDate(serial: Double, date1904: Boolean, withTime: Boolean): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")); cal.clear()
        if (date1904) cal.set(1904, 0, 1) else cal.set(1899, 11, 30)
        val days = serial.toLong()
        cal.add(Calendar.DAY_OF_MONTH, days.toInt())
        val secs = ((serial - days) * 86400).toLong()
        cal.add(Calendar.SECOND, secs.toInt())
        val date = String.format(java.util.Locale.ROOT, "%04d-%02d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
        return if (withTime) date + String.format(java.util.Locale.ROOT, " %02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)) else date
    }

    /** Returns the number of pages written. */
    private fun drawSheet(c: PdfComposer, name: String, rows: List<Pair<Int, List<Cell>>>, widths: List<Float>): Int {
        val margin = 36f
        val total = widths.sum()
        val portrait = PDRectangle.A4
        val land = PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
        val size = if (total > portrait.width - 2 * margin) land else portrait
        val avail = size.width - 2 * margin
        val scale = if (total > avail) max(0.6f, avail / total) else 1f
        val fontSize = 9f * scale
        val rowH = 15f * scale
        val pad = 2.5f * scale
        // column bands that fit the page width at this scale
        val bands = ArrayList<IntRange>()
        var start = 0; var acc = 0f
        widths.forEachIndexed { i, w -> if (acc + w * scale > avail && i > start) { bands += start until i; start = i; acc = 0f }; acc += w * scale }
        bands += start until widths.size
        val perPage = ((size.height - 2 * margin - 14f) / rowH).toInt().coerceAtLeast(1)
        var pages = 0
        for (band in bands) {
            for (chunk in rows.chunked(perPage)) {
                val page = PDPage(size); c.doc.addPage(page); pages++
                PDPageContentStream(c.doc, page).use { cs ->
                    // sheet name caption
                    val cap = c.layout(listOf(Piece.Txt(name + if (bands.size > 1) "  (${band.first + 1}–${band.last + 1})" else "", TStyle(size = 8f, color = 0xFF666666.toInt()))), avail)
                    cap.firstOrNull()?.let { c.drawLine(cs, size.height, it, margin, margin - 4f, avail, Align.LEFT) }
                    var y = margin + 10f
                    val xs = ArrayList<Float>(); var x = margin
                    for (ci in band) { xs += x; x += widths[ci] * scale }
                    val right = x
                    cs.setStrokingColor(0.78f, 0.78f, 0.78f); cs.setLineWidth(0.4f)
                    for ((_, cells) in chunk) {
                        cs.moveTo(margin, size.height - y); cs.lineTo(right, size.height - y); cs.stroke()
                        for (cell in cells) {
                            if (cell.col !in band) continue
                            val i = cell.col - band.first
                            val cw = widths[cell.col] * scale
                            if (cw <= 0f) continue
                            val st = TStyle(bold = cell.bold, size = fontSize)
                            var txt = cell.text.replace('\n', ' ')
                            while (txt.length > 1 && c.width(txt, st) > cw - 2 * pad) txt = txt.dropLast(if (txt.length > 40) txt.length / 4 else 1)
                            if (txt != cell.text.replace('\n', ' ') && txt.length > 1) txt = txt.dropLast(1) + "…"
                            val tw = c.width(txt, st)
                            val tx = if (cell.right) xs[i] + cw - pad - tw else xs[i] + pad
                            cs.beginText(); cs.setFont(c.font(st), fontSize); cs.setNonStrokingColor(0f, 0f, 0f)
                            cs.newLineAtOffset(tx, size.height - y - rowH + pad + fontSize * 0.25f)
                            cs.showText(io.github.karlagathon.signumpdf.pdf.TextShaping.visual(c.safe(txt))); cs.endText()
                        }
                        y += rowH
                    }
                    cs.moveTo(margin, size.height - y); cs.lineTo(right, size.height - y); cs.stroke()
                    for (xx in xs + right) { cs.moveTo(xx, size.height - margin - 10f); cs.lineTo(xx, size.height - y); cs.stroke() }
                }
            }
        }
        return pages
    }
}
