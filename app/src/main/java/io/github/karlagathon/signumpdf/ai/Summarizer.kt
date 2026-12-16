package io.github.karlagathon.signumpdf.ai

import kotlin.math.ln

/**
 * A: offline extractive summary. Picks the most informative sentences (word frequency, position, length)
 * and returns them in document order. Works in any language, no network, no model.
 */
object ExtractiveSummary {
    private val STOP = """
        der die das und oder aber den dem des ein eine einer eines einem einen ist sind war waren wird werden wurde mit von zu zum zur im in an auf aus bei für fuer nicht auch als wie so dass daß es er sie wir ihr ich du man sich noch nur schon sehr mehr hat haben hatte kann können muss müssen soll sollen bis nach über ueber unter vor durch gegen ohne um am
        the a an and or but of to in on at for with by from is are was were be been being it this that these those as not no yes can could should would will has have had do does did you he she we they i his her its their our your than then there here which who what when where how all any some
        i u na je su se da za od do iz sa ili ali kao što sto to taj ta te ovaj ova ovo koji koja koje nije biti bio bila bilo smo ste sam si ga mu joj im nas vas već vec samo još jos pa ni
    """.trim().split(Regex("\\s+")).toSet()

    fun sentences(text: String): List<String> =
        text.replace(Regex("[ \t]+"), " ").split(Regex("(?<=[.!?…])\\s+|\\n{2,}|\\n(?=[-•*\\d])"))
            .map { it.replace('\n', ' ').trim() }.filter { it.length in 25..600 && it.count { c -> c.isLetter() } > 15 }

    fun summarize(text: String, maxSentences: Int = 6): List<String> {
        val sents = sentences(text)
        if (sents.size <= maxSentences) return sents
        val words = sents.map { s -> s.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 2 && it !in STOP } }
        val df = HashMap<String, Int>(); val tf = HashMap<String, Int>()
        words.forEach { ws -> ws.forEach { tf[it] = (tf[it] ?: 0) + 1 }; ws.toSet().forEach { df[it] = (df[it] ?: 0) + 1 } }
        val n = sents.size.toDouble()
        val score = sents.indices.map { i ->
            val ws = words[i]; if (ws.isEmpty()) return@map 0.0
            val base = ws.sumOf { w -> (tf[w] ?: 0) * ln(1 + n / (df[w] ?: 1)) } / (ws.size + 4)
            val pos = if (i < sents.size * 0.15) 1.25 else 1.0
            val digits = if (sents[i].any { it.isDigit() }) 1.1 else 1.0
            base * pos * digits
        }
        val picked = score.indices.sortedByDescending { score[it] }.take(maxSentences).sorted()
        return picked.map { sents[it] }
    }

    /** one key sentence with the page it comes from (0-based) and whether it is a warning */
    data class Point(val text: String, val page: Int, val warning: Boolean)
    data class Result(val points: List<Point>, val chapters: List<String>)

    private val TOC = Regex("""(\.\s*){4,}|…{2,}|_{4,}""")
    private val WARN = Regex("""\b(warning|caution|danger|important|warnung|achtung|vorsicht|gefahr|wichtig|upozorenje|oprez|pažnja|paznja|važno|vazno|опрез|упозорење|важно|avertissement|attention|avvertenza|attenzione|advertencia|precaución|uwaga|ostrzeżenie|atenție|avertizare|внимание|предупреждение|opozorilo|varning|varoitus|advarsel|uyarı|dikkat)\b""", RegexOption.IGNORE_CASE)

    /**
     * 1.4.0 (owner: "the summary is terrible" — table-of-contents lines with dot leaders, repeated headings): only real
     * sentences that stand in the document, never a contents line or a running header; warnings first in importance.
     * Chapters are the short lines that repeat on several pages (running headers) or stand alone as headings.
     */
    fun summarizePages(pages: List<String>, maxSentences: Int): Result {
        val lineCount = HashMap<String, Int>()
        pages.forEach { p -> p.lines().map { it.trim() }.filter { it.length in 4..48 }.toSet().forEach { lineCount[it] = (lineCount[it] ?: 0) + 1 } }
        val running = lineCount.filterValues { it >= 3 && pages.size >= 3 }.keys
        val chapters = LinkedHashSet<String>()
        val all = ArrayList<Point>()
        pages.forEachIndexed { pi, raw ->
            val lines = raw.lines().map { it.trim() }
            lines.forEach { l ->
                if (l in running && !TOC.containsMatchIn(l) && l.any { it.isLetter() } && !l.last().isDigit()) chapters += l
            }
            val clean = lines.filter { l -> l.isNotEmpty() && !TOC.containsMatchIn(l) && l !in running && !l.matches(Regex("""[\d\s./-]+""")) }
                .joinToString("\n")
            sentences(clean).forEach { all += Point(it, pi, WARN.containsMatchIn(it)) }
        }
        // the same sentence on many pages (footer, disclaimer) counts once
        val seen = HashSet<String>()
        val unique = all.filter { seen.add(it.text.lowercase().replace(Regex("\\s+"), " ")) }
        if (unique.size <= maxSentences) return Result(unique, chapters.take(8))
        val words = unique.map { s -> s.text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 2 && it !in STOP } }
        val df = HashMap<String, Int>(); val tf = HashMap<String, Int>()
        words.forEach { ws -> ws.forEach { tf[it] = (tf[it] ?: 0) + 1 }; ws.toSet().forEach { df[it] = (df[it] ?: 0) + 1 } }
        val n = unique.size.toDouble()
        val score = unique.indices.map { i ->
            val ws = words[i]; if (ws.isEmpty()) return@map 0.0
            val base = ws.sumOf { w -> (tf[w] ?: 0) * ln(1 + n / (df[w] ?: 1)) } / (ws.size + 4)
            base * (if (unique[i].warning) 1.6 else 1.0) * (if (unique[i].text.any { it.isDigit() }) 1.1 else 1.0)
        }
        val picked = score.indices.sortedByDescending { score[it] }.take(maxSentences).sorted()
        return Result(picked.map { unique[it] }, chapters.take(8))
    }
}
