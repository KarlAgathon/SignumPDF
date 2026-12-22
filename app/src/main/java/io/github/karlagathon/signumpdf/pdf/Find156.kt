package io.github.karlagathon.signumpdf.pdf

import java.io.File

/** one found place: the page, which hit of that page it is, and the words around it */
data class Hit156(val page: Int, val nth: Int, val before: String, val word: String, val after: String, val source: SearchSource = SearchSource.PAGE_TEXT, val box: RectF2? = null)

/** a note or added text that is searched too, with its place */
data class Extra156(val page: Int, val text: String, val box: RectF2, val source: SearchSource)

/**
 * 1.5.6: search that jumps from place to place. The text of every page is read once; after that each typed letter is
 * answered at once. Boxes are only worked out for pages that are looked at. Nothing leaves the phone.
 */
internal object Find156 {
    /** the text of a page exactly as [glyphMatches] sees it, so the n-th hit is the n-th box */
    fun pageText(chars: List<CharBox>): String = buildString {
        chars.forEachIndexed { i, g -> if (i > 0 && (g.spaceBefore || g.run != chars[i - 1].run)) append(' '); append(g.text) }
    }

    /** reads the pages one after the other; [onPage] gets the text and may stop the reading by throwing */
    fun read(src: File, onPage: (Int, String, List<Extra156>) -> Unit) = PdfEngine.withDoc(src) { doc ->
        for (i in 0 until doc.numberOfPages) {
            val page = doc.getPage(i); val g = PdfEngine.geom(page)
            val text = runCatching { pageText(PdfEngine.selectableChars(doc, i, g)) }.getOrDefault("")
            val extras = runCatching { page.annotations.mapNotNull { a ->
                val content = a.contents?.takeIf { it.isNotBlank() } ?: return@mapNotNull null; val r = a.rectangle ?: return@mapNotNull null
                val p = g.toDisplay(r.lowerLeftX, r.lowerLeftY); val q = g.toDisplay(r.upperRightX, r.upperRightY)
                Extra156(i, content, RectF2(minOf(p[0], q[0]), minOf(p[1], q[1]), maxOf(p[0], q[0]), maxOf(p[1], q[1])),
                    if (a.subtype in setOf("FreeText", "Stamp")) SearchSource.ADDED_TEXT else SearchSource.NOTE)
            } }.getOrDefault(emptyList())
            onPage(i, text, extras)
        }
    }

    fun hits(texts: List<String?>, extras: List<Extra156>, query: String, options: SearchOptions = SearchOptions(), max: Int = 5000): List<Hit156> {
        val term = query.trim()
        if (term.isEmpty()) return emptyList()
        val out = ArrayList<Hit156>()
        val more = extras.filter { options.matches(it.text, term).any() }.groupBy { it.page }
        texts.forEachIndexed { p, t ->
            if (t != null) options.matches(t, term).forEachIndexed { n, r -> if (out.size < max) { val (b, a) = around(t, r); out += Hit156(p, n, b, t.substring(r.first, r.last + 1), a) } }
            more[p]?.forEach { e -> val r = options.matches(e.text, term).first(); val (b, a) = around(e.text, r)
                if (out.size < max) out += Hit156(p, -1, b, e.text.substring(r.first, r.last + 1), a, e.source, e.box) }
        }
        return out
    }

    /** a few whole words before and after */
    fun around(t: String, r: IntRange): Pair<String, String> {
        val a = maxOf(0, r.first - 24); val z = minOf(t.length, r.last + 1 + 40)
        var b = t.substring(a, r.first).replace('\n', ' '); var e = t.substring(r.last + 1, z).replace('\n', ' ')
        if (a > 0) b.indexOf(' ').let { if (it in 0 until b.length - 1) b = b.substring(it + 1) }
        if (z < t.length) e.lastIndexOf(' ').let { if (it > 0) e = e.substring(0, it) + "…" }
        return b to e
    }

    /** the boxes of every hit of one page, one box for each line it touches */
    fun boxes(src: File, page: Int, query: String, options: SearchOptions = SearchOptions()): List<List<RectF2>> = PdfEngine.withDoc(src) { doc ->
        val g = PdfEngine.geom(doc.getPage(page))
        glyphMatches(PdfEngine.selectableChars(doc, page, g), query, options).map(::joined)
    }

    fun joined(boxes: List<RectF2>): List<RectF2> {
        val out = ArrayList<RectF2>()
        for (b in boxes) {
            val l = out.lastOrNull()
            if (l != null && minOf(l.bottom, b.bottom) - maxOf(l.top, b.top) > .5f * minOf(l.height, b.height) && b.left - l.right < 2.5f * b.height && l.left - b.right < 2.5f * b.height)
                out[out.size - 1] = RectF2(minOf(l.left, b.left), minOf(l.top, b.top), maxOf(l.right, b.right), maxOf(l.bottom, b.bottom))
            else out += b
        }
        return out
    }

    /** the first place at or after [page]; the first of all when there is none after it */
    fun startAt(hits: List<Hit156>, page: Int): Int = hits.indexOfFirst { it.page >= page }.coerceAtLeast(0)
}
