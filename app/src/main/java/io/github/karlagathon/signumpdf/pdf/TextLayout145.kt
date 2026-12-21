package io.github.karlagathon.signumpdf.pdf

/**
 * 1.4.5 items 35 / 36 (owner): lists and alignment of added text. Pure functions shared by the screen and the PDF
 * writer, so what you see is what is saved.
 */
object TextLayout145 {
    /**
     * 1.4.9 (owner 21.12.2026: "Left moved only some lines, the 2nd and 3rd stayed indented"): before an alignment
     * every line loses the spaces at its start and end, so all lines really line up; list markers stay.
     */
    fun trimLines(text: String): String = text.split('\n').joinToString("\n") { it.trim(' ', '\t', '\u00A0') }

    const val LEFT = 0; const val CENTER = 1; const val RIGHT = 2; const val JUSTIFY = 3

    /** x offset of a line inside a box of [boxW] (2 pt padding as before) */
    fun lineX(align: Int, lineW: Float, boxW: Float, pad: Float = 2f): Float = when (align) {
        CENTER -> ((boxW - lineW) / 2f).coerceAtLeast(pad)
        RIGHT -> (boxW - pad - lineW).coerceAtLeast(pad)
        else -> pad
    }

    /**
     * Justified: the extra width is spread over the gaps between words. The last line of a paragraph (and a line with
     * one word) stays left, like in Word — words are never stretched apart oddly.
     */
    fun justifyGap(line: String, lineW: Float, boxW: Float, isLast: Boolean, pad: Float = 2f): Float {
        if (isLast) return 0f
        val gaps = line.trim().count { it == ' ' }
        if (gaps == 0) return 0f
        return ((boxW - 2 * pad - lineW) / gaps).coerceIn(0f, boxW)
    }

    enum class ListKind { NONE, BULLET, NUMBER }

    private val numberPrefix = Regex("""^(\s*)((\d+|[a-zA-Z]|[IVXLCivxlc]+)[.)])\s""")
    private val bulletPrefix = Regex("""^(\s*)([•◦▪–✓☐])\s""")

    /** the line without a list marker, and its indent level (4 spaces = one level) */
    fun strip(line: String): Pair<Int, String> {
        val m = numberPrefix.find(line) ?: bulletPrefix.find(line)
        val lead = line.takeWhile { it == ' ' }.length
        val body = if (m != null) line.substring(m.range.last + 1) else line.trimStart(' ')
        return (lead / 4) to body
    }

    fun kindOf(text: String): ListKind {
        val first = text.lines().firstOrNull { it.isNotBlank() } ?: return ListKind.NONE
        return when {
            numberPrefix.containsMatchIn(first) -> ListKind.NUMBER
            bulletPrefix.containsMatchIn(first) -> ListKind.BULLET
            else -> ListKind.NONE
        }
    }

    private fun roman(n: Int): String {
        val v = listOf(10 to "x", 9 to "ix", 5 to "v", 4 to "iv", 1 to "i")
        var k = n; val sb = StringBuilder()
        for ((a, s) in v) while (k >= a) { sb.append(s); k -= a }
        return sb.toString()
    }

    private fun marker(style: String, level: Int, n: Int): String {
        // level 0 uses the chosen style; deeper levels follow 1 → a → i (numbers) or • → ◦ → ▪ (bullets)
        return when (style) {
            "•", "–", "✓", "☐" -> if (level == 0) style else listOf("◦", "▪")[(level - 1) % 2]
            else -> when (if (level == 0) style else listOf("a.", "i.")[(level - 1) % 2]) {
                "1." -> "$n."; "1)" -> "$n)"
                "a)" -> "${('a' + (n - 1) % 26)})"; "a." -> "${('a' + (n - 1) % 26)}."
                "A." -> "${('A' + (n - 1) % 26)}."
                "I." -> roman(n).uppercase() + "."; "i." -> roman(n) + "."
                else -> "$n."
            }
        }
    }

    /** the whole text as a list of [style] ("1.", "1)", "a)", "A.", "I.", "•", "–", "✓", "☐"), or plain text for NONE */
    fun apply(text: String, kind: ListKind, style: String = if (kind == ListKind.BULLET) "•" else "1."): String {
        val counters = IntArray(8)
        return text.split('\n').joinToString("\n") { raw ->
            val (level, body) = strip(raw)
            if (kind == ListKind.NONE || raw.isBlank()) return@joinToString " ".repeat(level * 4) + body
            val l = level.coerceIn(0, 7)
            counters[l]++
            for (d in l + 1 until counters.size) counters[d] = 0
            " ".repeat(l * 4) + marker(style, l, counters[l]) + " " + body
        }
    }

    /** one level deeper / shallower for the last line (where one is typing); the numbers are redone */
    fun indentLast(text: String, deeper: Boolean, style: String): String {
        val lines = text.split('\n').toMutableList()
        if (lines.isEmpty()) return text
        val (level, body) = strip(lines.last())
        val next = (level + if (deeper) 1 else -1).coerceIn(0, 7)
        lines[lines.lastIndex] = " ".repeat(next * 4) + body
        val kind = kindOf(text)
        return if (kind == ListKind.NONE) lines.joinToString("\n") else apply(lines.joinToString("\n"), kind, style)
    }
}
