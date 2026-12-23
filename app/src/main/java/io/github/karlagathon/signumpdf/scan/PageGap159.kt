package io.github.karlagathon.signumpdf.scan

/** 1.5.9 (owner: "Fali li stranica?"): the page numbers that are printed on scanned papers. Pure (tested). */
object PageGap159 {
    data class No(val page: Int, val of: Int)
    /** [missing] numbers, and for every scanned page the number that is printed on it */
    data class Gap(val missing: List<Int>, val of: Int, val seen: List<Int>)

    private val between = """(?:von|of|od|из|de|sur|di|af|av|от|z|/|/ {0,1})"""
    private val full = Regex("""(?iu)(?<![\d.,/-])(?:(?:seite|page|stranica|strana|str\.?|s\.|p\.|страница|страна|стр\.?|página|pagina|pág\.|side|sida|sivu|strona|sayfa|blatt|stran)\s*:?\s*)(\d{1,3})\s*$between\s*(\d{1,3})(?![\d.,/-])""")
    private val bare = Regex("""(?iu)^\W{0,3}(\d{1,3})\s*(?:/|von|of|od|из|sur|de|di)\s*(\d{1,3})\W{0,3}$""")

    /** the lines at the top and the bottom of one page; null = nothing certain */
    fun read(lines: List<String>): No? {
        val found = lines.mapNotNull { l ->
            val m = full.find(l) ?: bare.find(l.trim()) ?: return@mapNotNull null
            No(m.groupValues[1].toInt(), m.groupValues[2].toInt()).takeIf { it.of in 2..400 && it.page in 1..it.of }
        }.distinct()
        // two different numbers on one page: nobody knows which one is right
        return found.singleOrNull()
    }

    /**
     * Only when every scanned page says its number, all say the same total and no number comes twice.
     * A guess would send people looking for a page that does not exist.
     */
    fun of(pages: List<No?>): Gap? {
        if (pages.size < 2 || pages.any { it == null }) return null
        val all = pages.filterNotNull(); val of = all.first().of
        if (all.any { it.of != of } || all.map { it.page }.distinct().size != all.size) return null
        val missing = (1..of).filter { n -> all.none { it.page == n } }
        // three of a contract of forty were wanted: that is no gap
        if (missing.isEmpty() || missing.size > maxOf(1, all.size / 2)) return null
        return Gap(missing, of, all.map { it.page })
    }

    /** where page [n] belongs among the scanned ones: before the first page with a higher number */
    fun place(seen: List<Int>, n: Int): Int = seen.indexOfFirst { it > n }.let { if (it < 0) seen.size else it }
}
