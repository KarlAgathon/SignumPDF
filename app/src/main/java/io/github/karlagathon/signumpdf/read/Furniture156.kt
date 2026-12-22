package io.github.karlagathon.signumpdf.read

import kotlin.math.abs

/**
 * 1.5.6 (owner 22.12.2026: "34" and "Accessories" stood in the middle of the text): page numbers and lines that repeat at
 * the same height at the very top or bottom of many pages belong to the paper, not to the text. Nothing is dropped on a
 * guess: at least three pages must agree, and words that are nowhere else in the document stay once.
 */
object Furniture156 {
    /** one piece of text: page, distance from the top, page height */
    data class Bit(val page: Int, val text: String, val y: Float, val height: Float)

    private const val ZONE = .068f
    private val number = Regex("\\d{1,4}")

    private fun bare(t: String) = t.trim().replace(Regex("\\s+"), " ")

    /** the indices in [bits] that are not part of the text */
    fun of(bits: List<Bit>): Set<Int> {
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
