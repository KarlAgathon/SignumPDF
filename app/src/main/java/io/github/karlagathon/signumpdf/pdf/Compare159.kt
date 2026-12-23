package io.github.karlagathon.signumpdf.pdf

/** 1.5.9 (owner: "Šta je promijenjeno?"): two versions of a document compared word by word. Pure (tested). */
object Compare159 {
    class Word(val text: String, val page: Int, val box: RectF2, val line: Int)
    /** old and new words of one change (either can be empty); the places are pages and boxes, one box per line */
    class Change(val before: String, val after: String, val oldAt: List<Pair<Int, RectF2>>, val newAt: List<Pair<Int, RectF2>>, val oldPage: Int, val newPage: Int)
    class Result(val changes: List<Change>, val cut: Boolean)

    fun words(scan: PageScan, page: Int): List<Word> {
        val out = ArrayList<Word>(); var from = 0
        fun close(to: Int) {
            if (to <= from) return
            val c = scan.chars.subList(from, to); val t = c.joinToString("") { it.text }
            if (t.isNotBlank()) out += Word(t, page, RectF2(c.minOf { it.box.left }, c.minOf { it.box.top }, c.maxOf { it.box.right }, c.maxOf { it.box.bottom }), c[0].run)
            from = to
        }
        for (i in 1..scan.chars.size) if (i == scan.chars.size || scan.chars[i].spaceBefore || scan.chars[i].run != scan.chars[i - 1].run || scan.chars[i].text.isBlank()) close(i)
        return out
    }

    /** the same word for the eye: kinds of hyphens, quotes and spaces do not count */
    private fun key(w: String) = w.replace('\u00A0', ' ').replace(Regex("[\u2010-\u2015\u2212]"), "-").replace(Regex("[\u201C\u201D\u201E\u00AB\u00BB]"), "\"").replace(Regex("[\u2018\u2019\u201A]"), "'").replace("\u00AD", "").trim()

    /** Myers' difference; [limit] bounds the work for documents that have nothing in common */
    internal fun <T> diff(a: List<T>, b: List<T>, limit: Int = 6000): List<Triple<Char, Int, Int>>? {
        var head = 0; while (head < a.size && head < b.size && a[head] == b[head]) head++
        var tail = 0; while (tail < a.size - head && tail < b.size - head && a[a.size - 1 - tail] == b[b.size - 1 - tail]) tail++
        val n = a.size - head - tail; val m = b.size - head - tail; val max = minOf(n + m, limit)
        val v = IntArray(2 * max + 2); val trace = ArrayList<IntArray>(); var found = -1
        search@ for (d in 0..max) {
            trace += v.copyOfRange((max - d).coerceAtLeast(0), (max + d + 2).coerceAtMost(v.size))
            var k = -d
            while (k <= d) {
                var x = if (k == -d || (k != d && v[max + k - 1] < v[max + k + 1])) v[max + k + 1] else v[max + k - 1] + 1
                var y = x - k
                while (x < n && y < m && a[head + x] == b[head + y]) { x++; y++ }
                v[max + k] = x
                if (x >= n && y >= m) { found = d; break@search }
                k += 2
            }
        }
        if (found < 0) return null
        val back = ArrayList<Triple<Char, Int, Int>>(); var x = n; var y = m
        for (d in found downTo 1) {
            val t = trace[d]; val base = (max - d).coerceAtLeast(0); fun at(k: Int) = t[max + k - base]
            val k = x - y; val pk = if (k == -d || (k != d && at(k - 1) < at(k + 1))) k + 1 else k - 1
            val px = at(pk); val py = px - pk
            while (x > px && y > py) { x--; y-- }
            if (x == px) { y--; back += Triple('+', head + x, head + y) } else { x--; back += Triple('-', head + x, head + y) }
        }
        return back.asReversed()
    }

    fun compare(old: List<Word>, new: List<Word>): Result? {
        val steps = diff(old.map { key(it.text) }, new.map { key(it.text) }) ?: return null
        class Group(val i: Int, val j: Int) { val gone = ArrayList<Int>(); val come = ArrayList<Int>() }
        val groups = ArrayList<Group>(); var o = -9; var n = -9
        for ((c, i, j) in steps) {
            if (groups.isEmpty() || i != o || j != n) groups += Group(i, j)
            if (c == '-') { groups.last().gone += i; o = i + 1; n = j } else { groups.last().come += j; o = i; n = j + 1 }
        }
        fun near(list: List<Word>, i: Int) = list.getOrNull(i.coerceIn(0, (list.size - 1).coerceAtLeast(0)))?.page ?: 0
        val out = groups.mapNotNull { g ->
            val wa = g.gone.map { old[it] }; val wb = g.come.map { new[it] }
            val ta = wa.joinToString(" ") { it.text }; val tb = wb.joinToString(" ") { it.text }
            // a word that is only divided differently at the end of a line is the same word
            if (key(ta).replace(Regex("[- ]"), "") == key(tb).replace(Regex("[- ]"), "")) return@mapNotNull null
            fun boxes(w: List<Word>) = w.groupBy { it.page to it.line }.map { (k, l) -> k.first to RectF2(l.minOf { it.box.left }, l.minOf { it.box.top }, l.maxOf { it.box.right }, l.maxOf { it.box.bottom }) }
            Change(ta, tb, boxes(wa), boxes(wb), wa.firstOrNull()?.page ?: near(old, g.i), wb.firstOrNull()?.page ?: near(new, g.j))
        }
        return Result(out.take(500), out.size > 500)
    }
}
