package io.github.karlagathon.signumpdf.pdf

/**
 * 1.6.1: a table is chosen by its columns. The text of a row stands in one line of letters, so choosing two rows also took
 * what stands in the next columns ("Move" then pulled the kilometres along with the place). Pure (tested).
 */
object Column161 {
    /** first and last letter of the cell around [i]: a gap wider than a letter is high ends it */
    fun cell(chars: List<CharBox>, i: Int): IntRange {
        fun gap(l: CharBox, r: CharBox) = l.run != r.run || r.box.left - l.box.right > 1.3f * minOf(l.box.height, r.box.height)
        var a = i; var b = i
        while (a > 0 && !gap(chars[a - 1], chars[a])) a--
        while (b < chars.lastIndex && !gap(chars[b], chars[b + 1])) b++
        return a..b
    }

    /**
     * What is meant when the finger goes from letter [from] to letter [to]: null = the running text between them,
     * else the left and right edge of the column both of them stand in.
     */
    fun band(chars: List<CharBox>, from: Int, to: Int): Pair<Float, Float>? {
        if (from !in chars.indices || to !in chars.indices || chars[from].run == chars[to].run) return null
        val a = minOf(from, to); val b = maxOf(from, to)
        // a table only where at least one of the rows really has cells beside each other
        val runs = (a..b).groupBy { chars[it].run }
        val cells = runs.values.map { l -> val out = ArrayList<IntRange>(); var i = l.first(); val from0 = line(chars, i).first; i = from0
            while (i <= line(chars, l.first()).last) { val c = cell(chars, i); out += c; i = c.last + 1 }; out }
        if (cells.none { it.size > 1 }) return null
        fun edge(r: IntRange) = r.minOf { chars[it].box.left } to r.maxOf { chars[it].box.right }
        val one = edge(cell(chars, from)); val two = edge(cell(chars, to))
        // the finger went over into another column: everything between, as before
        if (minOf(one.second, two.second) <= maxOf(one.first, two.first)) return null
        var l = minOf(one.first, two.first); var r = maxOf(one.second, two.second)
        // longer texts of the rows between belong to it too, but never a cell that is more in another column
        cells.flatten().map(::edge).filter { minOf(it.second, r) - maxOf(it.first, l) > .5f * (it.second - it.first) }.forEach { l = minOf(l, it.first); r = maxOf(r, it.second) }
        return l to r
    }

    private fun line(chars: List<CharBox>, i: Int): IntRange {
        var a = i; var b = i
        while (a > 0 && chars[a - 1].run == chars[i].run) a--
        while (b < chars.lastIndex && chars[b + 1].run == chars[i].run) b++
        return a..b
    }

    /** the letters that are really chosen; with a column also the beginning of its first and the end of its last row */
    fun pick(chars: List<CharBox>, a: Int, b: Int, band: Pair<Float, Float>?): List<CharBox> {
        if (chars.isEmpty()) return emptyList()
        val from = a.coerceIn(0, chars.lastIndex); val to = b.coerceIn(from, chars.lastIndex)
        return chars.subList(from, to + 1).filter { c -> band == null || ((c.box.left + c.box.right) / 2).let { it >= band.first - .5f && it <= band.second + .5f } }
    }
}
