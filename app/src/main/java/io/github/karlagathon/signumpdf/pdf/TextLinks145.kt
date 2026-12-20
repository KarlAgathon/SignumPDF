package io.github.karlagathon.signumpdf.pdf

/**
 * 1.4.5 item 25 (owner): web and e-mail addresses written as plain text in a PDF (no link annotation) are recognised
 * offline. Nothing is opened by itself — the tap only offers Open / Copy. Scanned pages have no text, so no links.
 */
object TextLinks145 {
    data class Found(val start: Int, val end: Int, val uri: String)

    private val email = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,24}""")
    private val web = Regex("""(?i)\b((https?://|www\.)[^\s<>"'()]+|[a-z0-9-]+(\.[a-z0-9-]+)*\.(com|org|net|de|ba|hr|rs|at|ch|eu|io|info|gov|edu|co|uk|me|app|si|it|fr|es)(/[^\s<>"'()]*)?)""")

    fun find(text: String): List<Found> {
        val out = ArrayList<Found>()
        email.findAll(text).forEach { m -> out += Found(m.range.first, m.range.last + 1, "mailto:" + m.value) }
        web.findAll(text).forEach { m ->
            if (out.any { m.range.first < it.end && m.range.last + 1 > it.start }) return@forEach   // part of an e-mail
            val v = m.value.trimEnd('.', ',', ';', ':', '!', '?')
            if (v.length < 5) return@forEach
            val uri = if (v.startsWith("http", ignoreCase = true)) v else "https://$v"
            out += Found(m.range.first, m.range.first + v.length, uri)
        }
        return out.sortedBy { it.start }
    }

    /** the address under a tap at [fraction] (0…1) of the run's width, or the only one in the run */
    fun at(text: String, fraction: Float): String? {
        val all = find(text)
        if (all.isEmpty()) return null
        if (all.size == 1) return all[0].uri
        val i = (fraction.coerceIn(0f, 1f) * text.length).toInt()
        return (all.firstOrNull { i in it.start..it.end } ?: all.minByOrNull { minOf(kotlin.math.abs(it.start - i), kotlin.math.abs(it.end - i)) })?.uri
    }
}
