package io.github.karlagathon.signumpdf.read

import kotlin.math.abs

/**
 * 1.5.6 (owner 22.12.2026: "34" and "Accessories" stood in the middle of the text): page numbers and lines that repeat at
 * the same height at the very top or bottom of many pages belong to the paper, not to the text. Nothing is dropped on a
 * guess: at least three pages must agree, and words that are nowhere else in the document stay once.
 */
object Furniture156 {
    /** one piece of text: page, distance from the top, page height */
    data class Bit(val page: Int, val text: String, val y: Float, val height: Float, val x: Float = 0f)

    private const val ZONE = .068f
    private val number = Regex("\\d{1,4}")

    private fun bare(t: String) = t.trim().replace(Regex("\\s+"), " ")

    /** the indices in [bits] that are not part of the text */
    fun of(bits: List<Bit>): Set<Int> = pieces(bits) + lines157(bits)

    // ---------------------------------------------------------------- 1.5.7: whole lines ("6 | Chapter 2: The Man Who was")
    private const val WIDE = .12f
    private val front = Regex("^(\\d{1,4}|[ivxlc]{1,7})(?=\\W|$)\\s*[|·•–—:/-]?\\s*(.*)$", RegexOption.IGNORE_CASE)
    private val back = Regex("^(.*?)\\s*[|·•–—:/-]?\\s*(?<=\\W|^)(\\d{1,4}|[ivxlc]{1,7})$", RegexOption.IGNORE_CASE)
    private fun plain(t: String) = t.lowercase().filter { it.isLetterOrDigit() }
    internal fun value(t: String): Int? {
        t.toIntOrNull()?.let { return it }
        val v = t.lowercase().map { when (it) { 'i' -> 1; 'v' -> 5; 'x' -> 10; 'l' -> 50; 'c' -> 100; else -> return null } }
        val sum = v.indices.sumOf { k -> if (k + 1 < v.size && v[k] < v[k + 1]) -v[k] else v[k] }
        return sum.takeIf { it > 0 }
    }

    private class Whole(val page: Int, val bits: List<Int>, val text: String, val y: Float, val h: Float) { val edge get() = y < h * WIDE || y > h * (1 - WIDE) }
    private class Mark(val line: Whole, val roman: Boolean, val shift: Int, val words: String)

    /**
     * A line at the edge with the page number before or after its words (a chapter's name, the book's name), also in a chapter
     * of one page and when the name goes on in a second line. The numbers of at least three pages must run along with the
     * pages, and the words must stand somewhere else too — nothing that is only there gets lost.
     */
    private fun lines157(bits: List<Bit>): Set<Int> {
        if (bits.map { it.page }.distinct().size < 3) return emptySet()
        val lines = ArrayList<Whole>()
        for ((page, on) in bits.indices.filter { bits[it].text.isNotBlank() }.groupBy { bits[it].page }) {
            val rows = ArrayList<MutableList<Int>>()
            for (i in on.sortedBy { bits[it].y }) { val r = rows.lastOrNull(); if (r != null && abs(bits[r[0]].y - bits[i].y) < 3f) r += i else rows += mutableListOf(i) }
            for (r in rows) { val s = r.sortedBy { bits[it].x }; lines += Whole(page, s, bare(s.joinToString(" ") { bits[it].text }), bits[s[0]].y, bits[s[0]].height) }
        }
        val marks = lines.filter { it.edge && it.text.length < 140 }.flatMap { l ->
            listOfNotNull(front.find(l.text)?.let { Triple(it.groupValues[1], it.groupValues[2], true) }, back.find(l.text)?.let { Triple(it.groupValues[2], it.groupValues[1], false) })
                .distinctBy { it.first + "|" + it.second }.mapNotNull { (n, w, _) -> value(n)?.let { Mark(l, n.toIntOrNull() == null, it - l.page, w) } } }
        // the numbers run along with the pages, in the same place of the paper
        val run = marks.groupBy { Triple(it.roman, it.shift, it.line.y < it.line.h / 2) }.values.flatMap { same ->
            same.filter { m -> same.filter { abs(it.line.y - m.line.y) < 18f }.map { it.line.page }.distinct().size >= 3 } }
        if (run.isEmpty()) return emptySet()
        val taken = run.map { it.line }.toSet()
        val whole = lines.filter { it !in taken }.joinToString("") { plain(it.text) }
        val often = run.groupingBy { plain(it.words) }.eachCount()
        val drop = HashSet<Int>()
        for (m in run) {
            val w = plain(m.words)
            if (w.isNotEmpty() && w !in whole && (often[w] ?: 0) < 2) continue
            drop += m.line.bits
            if (w.isEmpty()) continue
            // the name goes on in the next line, or began in the one before
            val near = lines.filter { it.page == m.line.page && it !== m.line && abs(it.y - m.line.y) < 22f && it.edge }
            near.firstOrNull { o -> val p = plain(o.text); p.isNotEmpty() && (if (o.y > m.line.y) w + p else p + w) in whole }?.let { drop += it.bits }
        }
        return drop
    }

    private fun pieces(bits: List<Bit>): Set<Int> {
        val pages = bits.map { it.page }.distinct().size
        if (pages < 3) return emptySet()
        val edge = bits.indices.filter { i -> val b = bits[i]; b.text.isNotBlank() && (b.y < b.height * ZONE || b.y > b.height * (1 - ZONE)) }
        if (edge.isEmpty()) return emptySet()
        val drop = HashSet<Int>()
        // page numbers: the number runs along with the pages
        data class Num(val i: Int, val shift: Int, val y: Float, val words: String)
        val nums = edge.flatMap { i -> val b = bits[i]; number.findAll(b.text).map { m -> Num(i, m.value.toInt() - b.page, b.y, bare(b.text.removeRange(m.range))) }.toList() }
        for ((_, same) in nums.groupBy { it.shift to it.words }) for (n in same) {
            if (same.filter { abs(it.y - n.y) < 3f }.map { bits[it.i].page }.distinct().size >= 3) drop += n.i
        }
        // running lines: the very same words at the very same height
        val rest = bits.indices.filter { it !in edge }
        val body = rest.groupingBy { bare(bits[it].text).lowercase() }.eachCount()
        for ((words, same) in edge.filter { it !in drop }.groupBy { bare(bits[it].text).lowercase() }) {
            if (words.isEmpty()) continue
            val often = same.filter { i -> same.filter { abs(bits[it].y - bits[i].y) < 3f }.map { bits[it].page }.distinct().size >= 3 }
            // a word that lives in the text (WARNING, Note) only happens to stand at the top of some pages
            if (often.isEmpty() || (body[words] ?: 0) >= often.size) continue
            val top = bits[often.first()].let { it.y < it.height / 2 }
            val elsewhere = rest.any { bare(bits[it].text).lowercase().contains(words) }
            drop += if (top && !elsewhere) often.sortedBy { bits[it].page }.drop(1) else often
        }
        return drop
    }
}
