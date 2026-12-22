package io.github.karlagathon.signumpdf.office

import android.graphics.Bitmap
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.read.BlockType
import io.github.karlagathon.signumpdf.read.Reflow
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * PDF -> editable Office files by RECONSTRUCTION (not a layout-faithful conversion):
 *  - DOCX: the Smart Read text model (reading order, headings, paragraphs, list items) plus the page's embedded
 *    images, one section per PDF page. Positions, columns, fonts and vector drawings are not kept.
 *  - XLSX: table extraction – text is clustered into rows and columns by position, one worksheet per page;
 *    numbers (also German "1.234,56") become numeric cells.
 * Scanned pages without a text layer produce no text (run OCR first).
 */
object PdfToOffice {
    data class Result(val pages: Int, val paragraphs: Int, val images: Int, val emptyPages: Int)

    private fun zipText(z: ZipOutputStream, name: String, text: String) {
        z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray(Charsets.UTF_8)); z.closeEntry()
    }

    // ------------------------------------------------------------------ DOCX

    fun toDocx(src: File, out: File, password: String? = null): Result {
        val blocks = Reflow.extract(src, password)
        val imagesByPage = HashMap<Int, MutableList<Triple<ByteArray, String, Pair<Float, Float>>>>()
        PdfEngine.withDoc(src, password) { d ->
            d.pages.forEachIndexed { pi, page ->
                val seen = HashSet<Any>()
                fun walk(res: PDResources?, depth: Int) {
                    if (res == null || depth > 3) return
                    for (n in res.xObjectNames) {
                        val x = runCatching { res.getXObject(n) }.getOrNull() ?: continue
                        if (!seen.add(x.cosObject)) continue
                        when (x) {
                            is PDImageXObject -> {
                                if (x.width < 24 || x.height < 24) continue
                                val jpeg = x.cosObject.filters?.toString()?.contains("DCTDecode") == true && x.cosObject.getDictionaryObject(com.tom_roush.pdfbox.cos.COSName.SMASK) == null
                                val bytes: ByteArray; val ext: String
                                if (jpeg) { bytes = x.cosObject.createRawInputStream().use { it.readBytes() }; ext = "jpeg" }
                                else {
                                    val bmp = runCatching { io.github.karlagathon.signumpdf.pdf.Pictures156.bitmap(x) }.getOrNull() ?: continue
                                    val bo = ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.PNG, 100, bo); bytes = bo.toByteArray(); ext = "png"
                                }
                                // display size: scale pixel size to fit the text width (6 in), keep aspect
                                val wIn = min(6f, x.width / 150f); val hIn = wIn * x.height / max(1, x.width)
                                imagesByPage.getOrPut(pi) { ArrayList() } += Triple(bytes, ext, wIn to hIn)
                            }
                            is PDFormXObject -> walk(x.resources, depth + 1)
                            else -> Unit
                        }
                    }
                }
                walk(page.resources, 0)
            }
        }
        val body = StringBuilder()
        val rels = StringBuilder()
        var imgN = 0; var paras = 0; var empty = 0
        val pages = (blocks.maxOfOrNull { it.page } ?: -1) + 1
        val media = ArrayList<Triple<String, ByteArray, String>>()
        for (p in 0 until pages) {
            if (p > 0) body.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>")
            val pb = blocks.filter { it.page == p }
            if (pb.all { it.type == BlockType.NO_TEXT }) empty++
            for (b in pb) {
                val style = when (b.type) { BlockType.HEADING -> "Heading1"; BlockType.LIST_ITEM -> "ListParagraph"; else -> null }
                val text = when {
                    b.type == BlockType.LIST_ITEM && !b.text.trimStart().startsWith("•") -> "• " + b.text
                    b.type == BlockType.TOC_ENTRY -> b.text.replace('\t', ' ').let { t -> t.substringBeforeLast(' ') + " … " + t.substringAfterLast(' ') }
                    else -> b.text
                }
                if (b.type == BlockType.NO_TEXT) continue
                body.append("<w:p>")
                if (style != null) body.append("<w:pPr><w:pStyle w:val=\"$style\"/></w:pPr>")
                body.append("<w:r><w:t xml:space=\"preserve\">").append(xmlEsc(text)).append("</w:t></w:r></w:p>")
                paras++
            }
            for ((bytes, ext, size) in imagesByPage[p].orEmpty()) {
                imgN++
                val rid = "rIdImg$imgN"; val name = "image$imgN.$ext"
                media += Triple(name, bytes, ext)
                rels.append("<Relationship Id=\"$rid\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" Target=\"media/$name\"/>")
                val cx = (size.first * 914400).toLong(); val cy = (size.second * 914400).toLong()
                body.append("<w:p><w:r><w:drawing><wp:inline distT=\"0\" distB=\"0\" distL=\"0\" distR=\"0\"><wp:extent cx=\"$cx\" cy=\"$cy\"/>")
                    .append("<wp:docPr id=\"$imgN\" name=\"Picture $imgN\"/><wp:cNvGraphicFramePr/>")
                    .append("<a:graphic xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\"><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">")
                    .append("<pic:pic xmlns:pic=\"http://schemas.openxmlformats.org/drawingml/2006/picture\"><pic:nvPicPr><pic:cNvPr id=\"$imgN\" name=\"$name\"/><pic:cNvPicPr/></pic:nvPicPr>")
                    .append("<pic:blipFill><a:blip r:embed=\"$rid\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>")
                    .append("<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"$cx\" cy=\"$cy\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr></pic:pic>")
                    .append("</a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>")
            }
        }
        val doc = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" " +
            "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" " +
            "xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\"><w:body>" + body +
            "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/><w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1134\" w:header=\"709\" w:footer=\"709\" w:gutter=\"0\"/></w:sectPr></w:body></w:document>"
        val styles = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">" +
            "<w:docDefaults><w:rPrDefault><w:rPr><w:sz w:val=\"22\"/></w:rPr></w:rPrDefault><w:pPrDefault><w:pPr><w:spacing w:after=\"120\"/></w:pPr></w:pPrDefault></w:docDefaults>" +
            "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/></w:style>" +
            "<w:style w:type=\"paragraph\" w:styleId=\"Heading1\"><w:name w:val=\"heading 1\"/><w:basedOn w:val=\"Normal\"/><w:next w:val=\"Normal\"/><w:pPr><w:keepNext/><w:spacing w:before=\"240\" w:after=\"120\"/><w:outlineLvl w:val=\"0\"/></w:pPr><w:rPr><w:b/><w:sz w:val=\"30\"/></w:rPr></w:style>" +
            "<w:style w:type=\"paragraph\" w:styleId=\"ListParagraph\"><w:name w:val=\"List Paragraph\"/><w:basedOn w:val=\"Normal\"/><w:pPr><w:ind w:left=\"360\"/></w:pPr></w:style>" +
            "</w:styles>"
        val exts = media.map { it.third }.toSet()
        val ct = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
            "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
            exts.joinToString("") { "<Default Extension=\"$it\" ContentType=\"image/$it\"/>" } +
            "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>" +
            "<Override PartName=\"/word/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/></Types>"
        val rootRels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/></Relationships>"
        val docRels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rIdStyles\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" + rels + "</Relationships>"
        out.parentFile?.mkdirs()
        val tmp = File(out.parentFile, out.name + ".part")
        ZipOutputStream(tmp.outputStream().buffered()).use { z ->
            zipText(z, "[Content_Types].xml", ct); zipText(z, "_rels/.rels", rootRels)
            zipText(z, "word/document.xml", doc); zipText(z, "word/styles.xml", styles); zipText(z, "word/_rels/document.xml.rels", docRels)
            for ((name, bytes, _) in media) { z.putNextEntry(ZipEntry("word/media/$name")); z.write(bytes); z.closeEntry() }
        }
        // validate: the package parses and contains the paragraphs
        val check = OoxmlPackage.open(tmp).xml("word/document.xml")?.find("p")?.size ?: -1
        if (check < paras) { tmp.delete(); error("DOCX validation failed") }
        if (out.exists()) out.delete(); tmp.renameTo(out)
        return Result(pages, paras, imgN, empty)
    }

    // ------------------------------------------------------------------ XLSX

    private class Seg(val text: String, val x0: Float, val x1: Float, val y: Float, val h: Float)

    /**
     * [ocr]: text lines of scanned pages (display space, points) from local OCR; used for pages without a text layer.
     */
    fun toXlsx(src: File, out: File, password: String? = null, ocr: Map<Int, List<io.github.karlagathon.signumpdf.pdf.OcrLine>> = emptyMap()): Result {
        val sheets = ArrayList<List<List<String>>>()
        var empty = 0
        PdfEngine.withDoc(src, password) { d ->
            for (p in 0 until d.numberOfPages) {
                val segs = ArrayList<Seg>()
                val st = object : PDFTextStripper() {
                    override fun writeString(text: String, tp: MutableList<TextPosition>) {
                        // split the stripper's chunk at large gaps so separate columns stay separate cells
                        var start = 0
                        for (i in 1..tp.size) {
                            val gapBreak = i < tp.size && tp[i].xDirAdj - (tp[i - 1].xDirAdj + tp[i - 1].widthDirAdj) > max(tp[i - 1].widthOfSpace * 2.5f, tp[i - 1].fontSizeInPt * 0.9f)
                            if (i == tp.size || gapBreak) {
                                val part = tp.subList(start, i)
                                val s = part.joinToString("") { it.unicode ?: "" }
                                if (s.isNotBlank()) segs += Seg(s.trim(), part.first().xDirAdj, part.last().xDirAdj + part.last().widthDirAdj, part.first().yDirAdj, max(1f, part.first().heightDir))
                                start = i
                            }
                        }
                    }
                }
                st.sortByPosition = true; st.startPage = p + 1; st.endPage = p + 1
                st.getText(d)
                if (segs.isEmpty()) ocr[p]?.forEach { l ->
                    // OCR lines: split at wide gaps (estimated from character width) so columns stay apart
                    val words = l.text.split(Regex("\\s{2,}")).filter { it.isNotBlank() }
                    val cw = (l.box.right - l.box.left) / l.text.length.coerceAtLeast(1)
                    var x = l.box.left
                    var idx = 0
                    for (w in words) {
                        val at = l.text.indexOf(w, idx).coerceAtLeast(idx); idx = at + w.length
                        x = l.box.left + at * cw
                        segs += Seg(w.trim(), x, x + w.length * cw, l.box.bottom, max(1f, l.box.bottom - l.box.top))
                    }
                }
                if (segs.isEmpty()) { empty++; sheets.add(emptyList()); continue }
                // rows by baseline
                val rows = ArrayList<MutableList<Seg>>()
                for (s in segs.sortedWith(compareBy({ it.y }, { it.x0 }))) {
                    val r = rows.lastOrNull()
                    if (r != null && abs(r.first().y - s.y) < max(2f, s.h * 0.5f)) r += s else rows += arrayListOf(s)
                }
                // column anchors from left edges, clustered
                val starts = segs.map { it.x0 }.sorted()
                val anchors = ArrayList<Float>()
                for (x in starts) if (anchors.isEmpty() || x - anchors.last() > 8f) anchors += x
                val grid = rows.map { r ->
                    val cells = MutableList(anchors.size) { "" }
                    for (s in r.sortedBy { it.x0 }) {
                        var ci = anchors.indexOfLast { it <= s.x0 + 3f }.coerceAtLeast(0)
                        while (ci < cells.size - 1 && cells[ci].isNotEmpty() && anchors[ci + 1] <= s.x1) ci++
                        cells[ci] = if (cells[ci].isEmpty()) s.text else cells[ci] + " " + s.text
                    }
                    cells
                }
                // drop columns that are empty everywhere
                val used = anchors.indices.filter { ci -> grid.any { it[ci].isNotEmpty() } }
                sheets += grid.map { row -> used.map { row[it] } }
            }
        }
        var cellsTotal = 0
        out.parentFile?.mkdirs()
        val tmp = File(out.parentFile, out.name + ".part")
        ZipOutputStream(tmp.outputStream().buffered()).use { z ->
            val n = max(1, sheets.size)
            zipText(z, "[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
                "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
                (1..n).joinToString("") { "<Override PartName=\"/xl/worksheets/sheet$it.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" } + "</Types>")
            zipText(z, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>")
            zipText(z, "xl/workbook.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>" +
                (1..n).joinToString("") { "<sheet name=\"Page $it\" sheetId=\"$it\" r:id=\"rId$it\"/>" } + "</sheets></workbook>")
            zipText(z, "xl/_rels/workbook.xml.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                (1..n).joinToString("") { "<Relationship Id=\"rId$it\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet$it.xml\"/>" } +
                "<Relationship Id=\"rIdS\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>")
            zipText(z, "xl/styles.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
                "<numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"dd.mm.yyyy\"/></numFmts>" +
                "<fonts count=\"1\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts><fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills>" +
                "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
                "<cellXfs count=\"4\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
                "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
                "<xf numFmtId=\"10\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
                "<xf numFmtId=\"4\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/></cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>")
            for (i in 0 until n) {
                val rows = sheets.getOrElse(i) { emptyList() }
                val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
                val maxCols = rows.maxOfOrNull { it.size } ?: 0
                if (maxCols > 0) {
                    sb.append("<cols>")
                    for (c in 0 until maxCols) {
                        val len = rows.maxOf { it.getOrElse(c) { "" }.length }.coerceIn(6, 60)
                        sb.append("<col min=\"${c + 1}\" max=\"${c + 1}\" width=\"${len + 2}\" customWidth=\"1\"/>")
                    }
                    sb.append("</cols>")
                }
                sb.append("<sheetData>")
                rows.forEachIndexed { ri, row ->
                    sb.append("<row r=\"${ri + 1}\">")
                    row.forEachIndexed { ci, v ->
                        if (v.isEmpty()) return@forEachIndexed
                        cellsTotal++
                        val ref = colName(ci) + (ri + 1)
                        val num = parseNumber(v)
                        val date = if (num == null) excelDate(v) else null
                        val pct = if (num == null && date == null) parsePercent(v) else null
                        val money = if (num == null && date == null && pct == null) parseMoney(v) else null
                        if (num != null) sb.append("<c r=\"$ref\"><v>$num</v></c>")
                        else if (date != null) sb.append("<c r=\"$ref\" s=\"1\"><v>$date</v></c>")
                        else if (pct != null) sb.append("<c r=\"$ref\" s=\"2\"><v>$pct</v></c>")
                        else if (money != null) sb.append("<c r=\"$ref\" s=\"3\"><v>$money</v></c>")
                        else sb.append("<c r=\"$ref\" t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(xmlEsc(v)).append("</t></is></c>")
                    }
                    sb.append("</row>")
                }
                sb.append("</sheetData></worksheet>")
                zipText(z, "xl/worksheets/sheet${i + 1}.xml", sb.toString())
            }
        }
        OoxmlPackage.open(tmp).xml("xl/workbook.xml") ?: run { tmp.delete(); error("XLSX validation failed") }
        if (out.exists()) out.delete(); tmp.renameTo(out)
        return Result(sheets.size, cellsTotal, 0, empty)
    }

    /** dd.mm.yyyy, dd/mm/yyyy, yyyy-mm-dd, dd.mm.yy → Excel serial day number */
    fun excelDate(s0: String): Long? {
        val s = s0.trim()
        val (d, m, y) = Regex("^(\\d{1,2})[./](\\d{1,2})[./](\\d{4}|\\d{2})$").find(s)?.destructured?.let { (a, b, c) -> Triple(a.toInt(), b.toInt(), if (c.length == 2) 2000 + c.toInt() else c.toInt()) }
            ?: Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").find(s)?.destructured?.let { (a, b, c) -> Triple(c.toInt(), b.toInt(), a.toInt()) } ?: return null
        if (m !in 1..12 || d !in 1..31 || y !in 1900..2200) return null
        val date = runCatching { java.time.LocalDate.of(y, m, d) }.getOrNull() ?: return null
        return java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.of(1899, 12, 30), date)
    }

    fun parsePercent(s: String): String? {
        val t = s.trim(); if (!t.endsWith("%")) return null
        return parseNumber(t.removeSuffix("%").trim())?.toBigDecimalOrNull()?.movePointLeft(2)?.toPlainString()
    }

    fun parseMoney(s: String): String? {
        val t = s.trim().replace(Regex("^(€|EUR|\\$|USD|KM|BAM|CHF|£)\\s*|\\s*(€|EUR|\\$|USD|KM|BAM|CHF|£)$"), "")
        return if (t == s.trim()) null else parseNumber(t)
    }

    fun colName(i0: Int): String { var i = i0 + 1; val sb = StringBuilder(); while (i > 0) { val r = (i - 1) % 26; sb.insert(0, 'A' + r); i = (i - 1) / 26 }; return sb.toString() }

    /** "1234.5", "1,234.50", "1.234,50", "-12", "45 %" -> canonical number string; null if not a plain number. */
    fun parseNumber(s0: String): String? {
        val s = s0.trim().replace(" ", "").replace(" ", "")
        if (!Regex("^[-+]?[0-9][0-9.,]*$").matches(s)) return null
        val lastDot = s.lastIndexOf('.'); val lastComma = s.lastIndexOf(',')
        val norm = when {
            lastDot >= 0 && lastComma >= 0 -> if (lastComma > lastDot) s.replace(".", "").replace(',', '.') else s.replace(",", "")
            lastComma >= 0 -> if (s.count { it == ',' } == 1 && s.length - lastComma - 1 != 3) s.replace(',', '.') else if (s.count { it == ',' } >= 1 && s.length - lastComma - 1 == 3) s.replace(",", "") else return null
            lastDot >= 0 -> if (s.count { it == '.' } > 1) { if (s.split('.').drop(1).all { it.length == 3 }) s.replace(".", "") else return null } else s
            else -> s
        }
        if (norm.length > 1 && norm.trimStart('-', '+').startsWith("0") && !norm.trimStart('-', '+').startsWith("0.")) return null // keep IDs like 00123 as text
        return norm.toBigDecimalOrNull()?.toPlainString()
    }
}
