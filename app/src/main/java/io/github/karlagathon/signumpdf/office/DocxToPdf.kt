package io.github.karlagathon.signumpdf.office

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import java.io.File
import kotlin.math.max

/** What a conversion could not reproduce; shown to the user with the result. */
data class ConversionReport(
    val pages: Int,
    val notRendered: List<String> = emptyList(),
    val replacedChars: Int = 0,
) {
    val faithfulNote get() = notRendered.isEmpty() && replacedChars == 0
}

/**
 * DOCX -> PDF with Signum's own basic layout engine (offline, no third-party service).
 * Reproduced: page size and margins, paragraphs, headings/title styles, bold/italic/underline, font size,
 * text colour, alignment, bullet and numbered lists, explicit page and line breaks, tables (grid, cell text),
 * inline images (PNG/JPEG/GIF/BMP/WebP). Not reproduced (reported): headers/footers, footnotes, text boxes,
 * floating/anchored shapes, charts, SmartArt, EMF/WMF images, columns, exact fonts (DejaVu Sans is used),
 * tracked changes and comments. Line breaks therefore differ from Microsoft Word.
 */
object DocxToPdf {
    private class PStyle(val size: Float?, val bold: Boolean?, val italic: Boolean?, val color: Int?, val heading: Int?, val basedOn: String?, val align: Align?, val numId: String?, val ilvl: String?)

    private class Ctx(val pkg: OoxmlPackage, val docPath: String, val c: PdfComposer) {
        val rels = pkg.rels(docPath)
        val styles = HashMap<String, PStyle>()
        var defSize = 11f
        val numFmt = HashMap<String, String>() // "numId:ilvl" -> fmt
        val counters = HashMap<String, Int>()
        val skipped = LinkedHashMap<String, Int>()
        fun skip(what: String) { skipped[what] = (skipped[what] ?: 0) + 1 }
    }

    fun convert(src: File, out: File): ConversionReport {
        val pkg = OoxmlPackage.open(src)
        val docPath = pkg.mainPart()?.takeIf { it.endsWith(".xml") && pkg.has(it) } ?: "word/document.xml"
        val root = pkg.xml(docPath) ?: throw OfficeFormatException("no word/document.xml – not a DOCX file")
        val body = root.child("body") ?: throw OfficeFormatException("document has no body")
        PDDocument().use { d ->
            val c = PdfComposer(d)
            val ctx = Ctx(pkg, docPath, c)
            readStyles(ctx); readNumbering(ctx)
            if (pkg.has("word/header1.xml") || pkg.has("word/footer1.xml")) ctx.skip("headers/footers")
            if (pkg.has("word/footnotes.xml") && (pkg.xml("word/footnotes.xml")?.all("footnote")?.size ?: 0) > 2) ctx.skip("footnotes")

            val sect = body.child("sectPr")
            val pg = sect?.child("pgSz"); val mar = sect?.child("pgMar")
            fun tw(n: XNode?, k: String, def: Float) = n?.attr(k)?.toFloatOrNull()?.div(20f) ?: def
            var pw = tw(pg, "w", 595.3f); var ph = tw(pg, "h", 841.9f)
            if (pg?.attr("orient") == "landscape" && pw < ph) { val t = pw; pw = ph; ph = t }
            val flow = Flow(c, PDRectangle(pw, ph), tw(mar, "top", 72f), tw(mar, "bottom", 72f), tw(mar, "left", 72f), tw(mar, "right", 72f))
            flow.newPage()
            for (el in body.children) when (el.name) {
                "p" -> paragraph(ctx, flow, el, flow.mLeft, flow.contentW)
                "tbl" -> table(ctx, flow, el)
                "sdt" -> el.child("sdtContent")?.children?.forEach { if (it.name == "p") paragraph(ctx, flow, it, flow.mLeft, flow.contentW) else if (it.name == "tbl") table(ctx, flow, it) }
                "sectPr" -> Unit
                else -> Unit
            }
            flow.close()
            PdfEngine.saveVerified(d, out)
            val notes = ctx.skipped.map { (k, v) -> if (v > 1) "$k ($v)" else k } + (if (c.skippedImages > 0) listOf("images in unsupported formats (${c.skippedImages})") else emptyList())
            return ConversionReport(flow.pages, notes, c.replacedChars)
        }
    }

    private fun color(hex: String?): Int? = hex?.takeIf { it.length == 6 && it != "auto" }?.toIntOrNull(16)?.let { it or 0xFF000000.toInt() }

    private fun readStyles(ctx: Ctx) {
        val x = ctx.pkg.xml("word/styles.xml") ?: return
        x.path("docDefaults", "rPrDefault", "rPr", "sz")?.attr("val")?.toFloatOrNull()?.let { ctx.defSize = it / 2f }
        for (s in x.all("style")) {
            val id = s.attr("styleId") ?: continue
            val name = s.child("name")?.attr("val")?.lowercase() ?: ""
            val rpr = s.child("rPr"); val ppr = s.child("pPr")
            val heading = when {
                name == "title" -> 0
                name.startsWith("heading ") -> name.removePrefix("heading ").trim().toIntOrNull()
                else -> ppr?.child("outlineLvl")?.attr("val")?.toIntOrNull()?.plus(1)
            }
            ctx.styles[id] = PStyle(
                rpr?.child("sz")?.attr("val")?.toFloatOrNull()?.div(2f),
                rpr?.child("b")?.let { it.attr("val") != "0" && it.attr("val") != "false" },
                rpr?.child("i")?.let { it.attr("val") != "0" && it.attr("val") != "false" },
                color(rpr?.child("color")?.attr("val")),
                heading, s.child("basedOn")?.attr("val"),
                align(ppr?.child("jc")?.attr("val")),
                ppr?.path("numPr", "numId")?.attr("val"), ppr?.path("numPr", "ilvl")?.attr("val"),
            )
        }
    }

    private fun readNumbering(ctx: Ctx) {
        val x = ctx.pkg.xml("word/numbering.xml") ?: return
        val abs = HashMap<String, Map<String, String>>()
        for (a in x.all("abstractNum")) {
            val id = a.attr("abstractNumId") ?: continue
            abs[id] = a.all("lvl").associate { (it.attr("ilvl") ?: "0") to (it.child("numFmt")?.attr("val") ?: "bullet") }
        }
        for (n in x.all("num")) {
            val id = n.attr("numId") ?: continue
            val a = n.child("abstractNumId")?.attr("val") ?: continue
            abs[a]?.forEach { (lvl, fmt) -> ctx.numFmt["$id:$lvl"] = fmt }
        }
    }

    private fun align(v: String?) = when (v) { "center" -> Align.CENTER; "right", "end" -> Align.RIGHT; null -> null; else -> Align.LEFT }

    private fun styleChain(ctx: Ctx, id: String?): List<PStyle> {
        val out = ArrayList<PStyle>(); var cur = id; var guard = 0
        while (cur != null && guard++ < 10) { val s = ctx.styles[cur] ?: break; out += s; cur = s.basedOn }
        return out
    }

    private fun bool(n: XNode?): Boolean? = n?.let { it.attr("val") != "0" && it.attr("val") != "false" }

    /** Builds the pieces of one paragraph, then lays it out into the flow. */
    private fun paragraph(ctx: Ctx, flow: Flow, p: XNode, x: Float, width: Float, inCell: Boolean = false): List<LaidLine>? {
        val ppr = p.child("pPr")
        val chain = styleChain(ctx, ppr?.child("pStyle")?.attr("val"))
        val heading = chain.firstNotNullOfOrNull { it.heading }
        val baseSize = chain.firstNotNullOfOrNull { it.size } ?: when (heading) { 0 -> 26f; 1 -> 16f; 2 -> 13f; 3 -> 12f; null -> ctx.defSize; else -> ctx.defSize }
        val baseBold = chain.firstNotNullOfOrNull { it.bold } ?: (heading != null)
        val baseItalic = chain.firstNotNullOfOrNull { it.italic } ?: false
        val baseColor = chain.firstNotNullOfOrNull { it.color } ?: if (heading != null && heading > 0) 0xFF1F3864.toInt() else 0xFF000000.toInt()
        val al = align(ppr?.child("jc")?.attr("val")) ?: chain.firstNotNullOfOrNull { it.align } ?: Align.LEFT

        val pieces = ArrayList<Piece>()
        var pageBreakBefore = bool(ppr?.child("pageBreakBefore")) == true
        // list prefix
        val numPr = ppr?.child("numPr")
        val styleNum = chain.firstNotNullOfOrNull { it.numId }
        var indent = (ppr?.child("ind")?.attr("left") ?: ppr?.child("ind")?.attr("start"))?.toFloatOrNull()?.div(20f) ?: 0f
        if (numPr != null || styleNum != null) {
            val numId = numPr?.child("numId")?.attr("val") ?: styleNum ?: "0"
            val lvl = numPr?.child("ilvl")?.attr("val") ?: chain.firstNotNullOfOrNull { it.ilvl } ?: "0"
            if (numId != "0") {
                val fmt = ctx.numFmt["$numId:$lvl"] ?: "bullet"
                val key = "$numId:$lvl"
                val prefix = if (fmt == "bullet" || fmt == "none") "•" else {
                    val n = (ctx.counters[key] ?: 0) + 1; ctx.counters[key] = n
                    when (fmt) { "lowerLetter" -> ('a' + (n - 1) % 26) + "."; "upperLetter" -> ('A' + (n - 1) % 26) + "."; "lowerRoman" -> roman(n).lowercase() + "."; "upperRoman" -> roman(n) + "."; else -> "$n." }
                }
                pieces += Piece.Txt("$prefix  ", TStyle(baseBold, baseItalic, baseSize, baseColor))
                if (indent < 18f) indent = 18f * ((lvl.toIntOrNull() ?: 0) + 1)
            }
        }

        fun runs(container: XNode) {
            for (el in container.children) when (el.name) {
                "r" -> {
                    val rpr = el.child("rPr")
                    val rchain = styleChain(ctx, rpr?.child("rStyle")?.attr("val"))
                    val st = TStyle(
                        bold = bool(rpr?.child("b")) ?: rchain.firstNotNullOfOrNull { it.bold } ?: baseBold,
                        italic = bool(rpr?.child("i")) ?: rchain.firstNotNullOfOrNull { it.italic } ?: baseItalic,
                        size = rpr?.child("sz")?.attr("val")?.toFloatOrNull()?.div(2f) ?: rchain.firstNotNullOfOrNull { it.size } ?: baseSize,
                        color = color(rpr?.child("color")?.attr("val")) ?: rchain.firstNotNullOfOrNull { it.color } ?: baseColor,
                        underline = rpr?.child("u")?.attr("val")?.let { it != "none" } ?: false,
                    )
                    if (rpr?.child("vanish") != null) continue
                    for (t in el.children) when (t.name) {
                        "t" -> pieces += Piece.Txt(t.text.toString(), st)
                        "tab" -> pieces += Piece.Txt("\t", st)
                        "br" -> if (t.attr("type") == "page") { if (!inCell) { pieces += Piece.Txt("\u000C", st) } } else pieces += Piece.Txt("\n", st)
                        "cr" -> pieces += Piece.Txt("\n", st)
                        "noBreakHyphen" -> pieces += Piece.Txt("-", st)
                        "drawing" -> drawing(ctx, t)?.let { pieces += it }
                        "pict", "object" -> ctx.skip("legacy embedded objects")
                        "AlternateContent" -> {
                            val fb = t.child("Fallback")?.first("drawing") ?: t.child("Choice")?.first("drawing")
                            if (fb != null) drawing(ctx, fb)?.let { pieces += it } else ctx.skip("text boxes / shapes")
                        }
                        else -> Unit
                    }
                }
                "hyperlink", "ins", "smartTag", "fldSimple", "customXml" -> runs(el)
                "sdt" -> el.child("sdtContent")?.let { runs(it) }
                "del" -> ctx.skip("tracked changes")
                else -> Unit
            }
        }
        runs(p)

        val spacingBefore = ppr?.child("spacing")?.attr("before")?.toFloatOrNull()?.div(20f) ?: if (heading != null) baseSize * 0.6f else 0f
        val spacingAfter = ppr?.child("spacing")?.attr("after")?.toFloatOrNull()?.div(20f) ?: if (inCell) 0f else baseSize * 0.5f

        // split at explicit page breaks (form feed marker)
        val segments = ArrayList<ArrayList<Piece>>().apply { add(ArrayList()) }
        for (pc in pieces) {
            if (pc is Piece.Txt && pc.text.contains('\u000C')) {
                val parts = pc.text.split('\u000C')
                parts.forEachIndexed { i, s -> if (s.isNotEmpty()) segments.last() += Piece.Txt(s, pc.st); if (i < parts.size - 1) segments.add(ArrayList()) }
            } else segments.last() += pc
        }
        val w = width - indent
        if (inCell) return flow.c.layout(pieces.filterNot { it is Piece.Txt && it.text == "\u000C" }, w, emptySize = baseSize)
        if (pageBreakBefore) { flow.newPage(); pageBreakBefore = false }
        segments.forEachIndexed { i, seg ->
            if (i > 0) flow.newPage()
            val lines = flow.c.layout(seg, w, emptySize = baseSize)
            if (i == 0 && flow.y > flow.mTop + 1f) flow.y += spacingBefore
            if (heading != null && lines.isNotEmpty()) flow.ensure(lines.first().height * 3) // keep heading with next lines
            flow.lines(lines, x + indent, w, al)
        }
        flow.y += spacingAfter
        return null
    }

    private fun roman(n0: Int): String {
        var n = n0; val sb = StringBuilder()
        val v = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
        val s = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
        for (i in v.indices) while (n >= v[i]) { sb.append(s[i]); n -= v[i] }
        return sb.toString()
    }

    private fun drawing(ctx: Ctx, d: XNode): Piece? {
        val anchor = d.child("anchor")
        if (anchor != null) ctx.skip("floating images placed inline")
        val holder = d.child("inline") ?: anchor ?: return null
        val ext = holder.child("extent")
        val w = ext?.attr("cx")?.toFloatOrNull()?.div(12700f) ?: return null
        val h = ext?.attr("cy")?.toFloatOrNull()?.div(12700f) ?: return null
        val blip = holder.first("blip")
        if (blip == null) { ctx.skip("charts / shapes"); return null }
        val id = blip.attr("r:embed") ?: return null
        val path = ctx.rels[id] ?: return null
        val bytes = ctx.pkg.bytes(path) ?: return null
        if (path.endsWith(".emf", true) || path.endsWith(".wmf", true)) { ctx.skip("EMF/WMF images"); return null }
        return Piece.Img(bytes, max(1f, w), max(1f, h))
    }

    private fun table(ctx: Ctx, flow: Flow, tbl: XNode) {
        val grid = tbl.child("tblGrid")?.all("gridCol")?.mapNotNull { it.attr("w")?.toFloatOrNull()?.div(20f) }.orEmpty()
        val rows = tbl.all("tr")
        if (rows.isEmpty()) return
        val nCols = max(grid.size, rows.maxOf { r -> r.all("tc").sumOf { (it.path("tcPr", "gridSpan")?.attr("val")?.toIntOrNull() ?: 1) } })
        if (nCols == 0) return
        val total = flow.contentW
        val widths = if (grid.size == nCols && grid.sum() > 0) { val s = total / max(total, grid.sum()); grid.map { it * s } } else List(nCols) { total / nCols }
        val x0 = flow.mLeft
        val pad = 4f
        flow.ensure(20f)
        flow.hLine(x0, x0 + widths.sum(), flow.y)
        for (r in rows) {
            val cells = ArrayList<Triple<Float, Float, List<LaidLine>>>() // x, w, lines
            var cx = x0; var col = 0
            for (tc in r.all("tc")) {
                val span = tc.path("tcPr", "gridSpan")?.attr("val")?.toIntOrNull() ?: 1
                val cw = widths.subList(col.coerceAtMost(nCols), (col + span).coerceAtMost(nCols)).sum()
                val lines = ArrayList<LaidLine>()
                for (el in tc.children) when (el.name) {
                    "p" -> paragraph(ctx, flow, el, cx + pad, cw - 2 * pad, inCell = true)?.let { lines += it }
                    "tbl" -> ctx.skip("nested tables")
                    else -> Unit
                }
                cells += Triple(cx, cw, lines)
                cx += cw; col += span
            }
            val rowH = (cells.maxOfOrNull { c -> c.third.sumOf { it.height.toDouble() }.toFloat() } ?: 0f) + 2 * pad
            if (flow.y + rowH > flow.bottom && flow.y > flow.mTop + 1f) { flow.newPage(); flow.hLine(x0, x0 + widths.sum(), flow.y) }
            val top = flow.y
            for ((cx0, cw, lines) in cells) {
                var y = top + pad
                for (l in lines) { if (y + l.height > flow.bottom) break; y += flow.c.drawLine(flow.cs, flow.size.height, l, cx0 + pad, y, cw - 2 * pad, Align.LEFT) }
            }
            val bottom = minOf(top + rowH, flow.bottom)
            flow.vLine(x0, top, bottom)
            for ((cx0, cw, _) in cells) flow.vLine(cx0 + cw, top, bottom)
            flow.hLine(x0, x0 + widths.sum(), bottom)
            flow.y = bottom
        }
        flow.y += 6f
    }
}
