package io.github.karlagathon.signumpdf.pdf

import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.util.Matrix
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import kotlin.math.abs
import kotlin.math.hypot

/** the new letters do not fit into the free space of their line */
class NoRoom156 : UnsupportedEditException("no room in the line")

/** a chosen piece of a line: its operators, the chosen area, and new words (null = the words stay) */
class Piece156(val ops: List<Int>, val rect: RectF2, val text: String? = null)

/**
 * 1.5.6 (owner 22.12.2026): colour, font and size for text that is part of the PDF. A line may be written in many pieces
 * (Word does that) and only some of its words may be chosen. A new colour keeps the very same letters; a new font or
 * size writes the chosen words again and leaves everything beside them where it is.
 */
object Restyle156 {
    private class Atom(val bytes: ByteArray?, val num: COSBase?, var glyph: GlyphRec? = null)

    /** the letters of [p] in the order they are written, blanks between chosen letters included */
    private fun chosen(sc: ContentScanner, p: Piece156): Pair<List<GlyphRec>, List<GlyphRec>> {
        val run = sc.runs().firstOrNull { it.first.opIndices == p.ops } ?: throw UnsupportedEditException("text changed")
        if (run.first.invisible) throw UnsupportedEditException("scanned text")
        val g = run.second
        val hit = g.indices.filter { i -> p.rect.contains((g[i].x0 + g[i].x1) / 2, (g[i].y0 + g[i].y1) / 2, 1f) && g[i].unicode?.isBlank() != true }
        if (hit.isEmpty()) throw UnsupportedEditException("selection not on this line")
        return g to g.subList(hit.first(), hit.last() + 1)
    }

    private fun op(n: String): Operator = Operator.getOperator(n)
    private fun rgb(argb: Int): List<Any> = listOf(COSFloat(((argb shr 16) and 255) / 255f), COSFloat(((argb shr 8) and 255) / 255f), COSFloat((argb and 255) / 255f), op("rg"))

    /** the operators that bring back the fill colour that is valid just before token [end] */
    internal fun fillBefore(list: List<Any>, end: Int): List<Any> {
        val first = listOf<Any>(COSInteger.ZERO, op("g"))
        var now = first; var space = emptyList<Any>()
        val stack = ArrayDeque<Pair<List<Any>, List<Any>>>()
        var from = 0
        for (i in 0 until end) {
            val o = list[i] as? Operator ?: continue
            val whole = list.subList(from, i + 1).toList(); from = i + 1
            when (o.name) {
                "q" -> stack.addLast(now to space)
                "Q" -> stack.removeLastOrNull()?.let { now = it.first; space = it.second }
                "g", "rg", "k" -> { now = whole; space = emptyList() }
                "cs" -> { now = whole; space = whole }
                "sc", "scn" -> now = space + whole
            }
        }
        return now
    }

    private fun atoms(operand: Any, font: PDFont): List<Atom> {
        val out = ArrayList<Atom>()
        fun add(s: COSString) {
            val b = s.bytes; val ins = ByteArrayInputStream(b)
            while (ins.available() > 0) { val a = b.size - ins.available(); font.readCode(ins as InputStream); val z = b.size - ins.available()
                if (z <= a) throw UnsupportedEditException("unreadable text"); out += Atom(b.copyOfRange(a, z), null) }
        }
        when (operand) {
            is COSString -> add(operand)
            is COSArray -> for (e in operand) when (e) { is COSString -> add(e); is COSNumber -> out += Atom(null, e); else -> Unit }
            else -> throw UnsupportedEditException("not a text operator")
        }
        return out
    }

    private fun array(part: List<Atom>): COSArray = COSArray().apply {
        var buf = java.io.ByteArrayOutputStream()
        fun flush() { if (buf.size() > 0) { add(COSString(buf.toByteArray())); buf = java.io.ByteArrayOutputStream() } }
        part.forEach { a -> if (a.bytes != null) buf.write(a.bytes) else { flush(); add(a.num) } }
        flush()
    }

    /**
     * Rewrites the operators that hold a glyph of [marked]; [build] gets the atoms of one operator (each knows its glyph)
     * and gives the tokens that stand in their place.
     */
    private fun rewrite(t: PdfEngine.Tokens, sc: ContentScanner, marked: Set<GlyphRec>, build: (List<Atom>, Int) -> List<Any>) {
        val touched = marked.map { it.opIndex }.distinct().sortedDescending()
        for (index in touched) {
            val p = t.pos(index)
            val o = t.list.getOrNull(p) as? Operator ?: throw UnsupportedEditException("operator not found")
            val glyphs = sc.glyphs.filter { it.opIndex == index }
            val a = atoms(t.list[p - 1], glyphs.first().font)
            val codes = a.filter { it.bytes != null }
            if (codes.size != glyphs.size) throw UnsupportedEditException("text cannot be separated")
            codes.forEachIndexed { i, x -> x.glyph = glyphs[i] }
            val before = ArrayList<Any>(); var start = p - 1
            when (o.name) {
                "Tj", "TJ" -> Unit
                "'" -> before.add(op("T*"))
                "\"" -> { start = p - 3; before.addAll(listOf(t.list[p - 3], op("Tw"), t.list[p - 2], op("Tc"), op("T*"))) }
                else -> throw UnsupportedEditException("not a text operator: ${o.name}")
            }
            val fresh = before + build(a, start)
            for (k in p downTo start) t.list.removeAt(k)
            t.list.addAll(start, fresh)
        }
    }

    /** a new colour for the chosen letters; the letters themselves are not touched */
    fun colour(src: File, out: File, page: Int, pieces: List<Piece156>, argb: Int) {
        PdfEngine.withDoc(src) { d ->
            val pg = d.getPage(page)
            val sc = ContentScanner(pg, PdfEngine.geom(pg)).scan(); val t = PdfEngine.tokens(pg)
            val marked = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<GlyphRec, Boolean>())
            pieces.forEach { marked += chosen(sc, it).second }
            rewrite(t, sc, marked) { a, at ->
                val back = fillBefore(t.list, at)
                val tokens = ArrayList<Any>(); var k = 0
                while (k < a.size) {
                    // numbers belong to the letters after them
                    fun on(i: Int): Boolean = (i until a.size).firstOrNull { a[it].glyph != null }?.let { a[it].glyph in marked } ?: false
                    val yes = on(k); var z = k + 1
                    while (z < a.size && on(z) == yes) z++
                    if (yes) tokens.addAll(rgb(argb))
                    tokens.add(array(a.subList(k, z))); tokens.add(op("TJ"))
                    if (yes) tokens.addAll(back)
                    k = z
                }
                tokens
            }
            val before = plain(d, page)
            PdfEngine.writeTokens(d, pg, t.list)
            PdfEngine.saveVerified(d, out)
            val same = PdfEngine.withDoc(out) { o -> plain(o, page) == before }
            if (!same) { out.delete(); throw UnsupportedEditException("colour could not be verified") }
        }
    }

    /** the chosen words in another font, size or style (and colour); the rest of the line does not move */
    fun font(src: File, out: File, page: Int, pieces: List<Piece156>, format: TextFormat, open: (String) -> InputStream) {
        val family = requireNotNull(format.fontFamilyId)
        PdfEngine.withDoc(src) { d ->
            val pg = d.getPage(page); val geom = PdfEngine.geom(pg)
            val sc = ContentScanner(pg, geom).scan(); val t = PdfEngine.tokens(pg)
            val face = open(DocumentFonts.family(family).path(format.bold, format.italic)).use { PDType0Font.load(d, it) }
            class Word(val text: String, val first: GlyphRec, val k: Float)
            val words = ArrayList<Word>()
            val gone = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<GlyphRec, Boolean>())
            for (p in pieces) {
                val (line, mine) = chosen(sc, p)
                val old = buildString { mine.forEachIndexed { i, g -> if (i > 0 && g.x0 - mine[i - 1].x1 > mine[i - 1].size * .18f && isNotEmpty() && last() != ' ' && g.unicode != " ") append(' '); append(g.unicode ?: throw UnsupportedEditException("unknown letters")) } }.trim()
                val text = (p.text ?: old).replace('\n', ' ')
                gone += mine
                if (text.isEmpty()) continue
                val f = mine.first(); val unit = hypot(f.trm[0].toDouble(), f.trm[1].toDouble()).toFloat()
                val need = runCatching { face.getStringWidth(TextShaping.visual(text)) }.getOrElse { throw UnsupportedEditException("letters missing in this font") } / 1000f * unit * format.sizeFactor
                val last = mine.last()
                val own = hypot((last.baseX - f.baseX).toDouble(), (last.baseY - f.baseY).toDouble()).toFloat() + last.adv
                // text that runs to the right on the screen may use the free space up to the next words or the page edge
                val end = line.dropWhile { it !== last }.drop(1).firstOrNull { it.unicode?.isBlank() == false }
                val level = abs(last.baseY - f.baseY) < 1f && last.baseX >= f.baseX
                val room = if (!level) own + 1f else {
                    val next = end?.baseX ?: sc.glyphs.filter { it.unicode?.isBlank() == false && abs(it.baseY - f.baseY) < f.size * .5f && it.baseX > last.baseX + .1f && it !in mine }.minOfOrNull { it.baseX }
                    (next?.let { it - f.size * .12f } ?: (geom.width - 8f)) - f.baseX
                }
                if (need > maxOf(room, own + 1f)) throw NoRoom156()
                words += Word(text, f, format.sizeFactor)
            }
            rewrite(t, sc, gone) { a, _ ->
                val keep = ArrayList<Atom>(); var k = 0
                while (k < a.size) {
                    val g = a[k].glyph
                    if (g == null || g !in gone) { keep += a[k]; k++; continue }
                    // the chosen letters leave a gap exactly as wide as they were
                    var z = k; var end: GlyphRec = g
                    while (z < a.size && (a[z].glyph == null || a[z].glyph in gone)) { a[z].glyph?.let { end = it }; z++ }
                    // numbers after the last chosen letter are kept
                    var cut = z; while (cut > k && a[cut - 1].glyph == null) cut--
                    val after = sc.glyphs.getOrNull(sc.glyphs.indexOfFirst { it === end } + 1)?.takeIf { it.opIndex == g.opIndex }
                    val unit = hypot(g.trm[0].toDouble(), g.trm[1].toDouble()).toFloat().coerceAtLeast(.001f)
                    val nums = a.subList(cut, z).sumOf { (it.num as? COSNumber)?.floatValue()?.toDouble() ?: 0.0 }.toFloat()
                    val gap = if (after != null) hypot((after.trm[4] - g.trm[4]).toDouble(), (after.trm[5] - g.trm[5]).toDouble()).toFloat() / unit * 1000f + nums
                        else (hypot((end.trm[4] - g.trm[4]).toDouble(), (end.trm[5] - g.trm[5]).toDouble()).toFloat() + end.adv) / unit * 1000f
                    keep += Atom(null, COSFloat(-gap)); k = cut
                }
                listOf(array(keep), op("TJ"))
            }
            PdfEngine.writeTokens(d, pg, t.list)
            if (words.isNotEmpty()) PDPageContentStream(d, pg, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                for (w in words) {
                    val m = w.first.trm; val c = format.color ?: w.first.color
                    cs.beginText(); cs.setFont(face, 1f)
                    cs.setNonStrokingColor(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f)
                    cs.setTextMatrix(Matrix(m[0] * w.k, m[1] * w.k, m[2] * w.k, m[3] * w.k, m[4], m[5]))
                    cs.showText(TextShaping.visual(w.text)); cs.endText()
                }
            }
            PdfEngine.saveVerified(d, out)
            val ok = PdfEngine.withDoc(out) { o -> val now = plain(o, page); words.all { w -> now.contains(w.text.filterNot { it.isWhitespace() }) } }
            if (!ok) { out.delete(); throw UnsupportedEditException("replacement could not be verified") }
        }
    }

    /** where [text] stands now on the line of [near] — after its words were changed */
    fun find(src: File, page: Int, near: RectF2, text: String): Piece156? = PdfEngine.withDoc(src) { d ->
        val pg = d.getPage(page); val want = text.filterNot { it.isWhitespace() }
        if (want.isEmpty()) return@withDoc null
        for ((run, g) in ContentScanner(pg, PdfEngine.geom(pg)).scan().runs()) {
            if (run.invisible || run.bounds.bottom < near.top || run.bounds.top > near.bottom) continue
            val ink = g.filter { it.unicode?.isBlank() == false }
            val flat = StringBuilder(); val who = ArrayList<GlyphRec>()
            ink.forEach { x -> flat.append(x.unicode); repeat(x.unicode!!.length) { who += x } }
            var best: Piece156? = null; var far = Float.MAX_VALUE; var at = flat.indexOf(want)
            while (at >= 0) {
                val a = who[at]; val z = who[at + want.length - 1]
                if (abs(a.x0 - near.left) < far) { far = abs(a.x0 - near.left); best = Piece156(run.opIndices, RectF2(minOf(a.x0, z.x0) - .5f, run.bounds.top - 1f, maxOf(a.x1, z.x1) + .5f, run.bounds.bottom + 1f)) }
                at = flat.indexOf(want, at + 1)
            }
            if (best != null && far < 12f) return@withDoc best
        }
        null
    }

    private fun plain(d: com.tom_roush.pdfbox.pdmodel.PDDocument, page: Int): String =
        com.tom_roush.pdfbox.text.PDFTextStripper().apply { startPage = page + 1; endPage = page + 1 }.getText(d).filterNot { it.isWhitespace() }
}
