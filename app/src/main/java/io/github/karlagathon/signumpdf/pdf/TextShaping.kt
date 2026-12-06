package io.github.karlagathon.signumpdf.pdf

import java.text.Bidi

/**
 * P0 Unicode (1.2.4): PDF text operators draw glyphs strictly left to right, one glyph per character; they do not
 * join Arabic letters or reverse right-to-left runs. Text written into a PDF (Add Text, form-field appearances,
 * replaced lines, stamps, OCR layer) is therefore converted to its visual form first: Arabic letters are shaped
 * into their joined presentation forms and every line is put in visual (display) order with the Unicode
 * bidirectional algorithm. Left-to-right text is returned unchanged (same String instance).
 *
 * The stored value (form field /V, the app's own overlay text) stays in logical order; only the drawn glyphs
 * change. Text extractors (PDFBox, PDFium, Acrobat) map presentation forms back to letters and reorder RTL runs.
 */
object TextShaping {
    fun hasRtl(s: CharSequence): Boolean {
        for (ch in s) {
            val d = Character.getDirectionality(ch)
            if (d == Character.DIRECTIONALITY_RIGHT_TO_LEFT || d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC) return true
        }
        return false
    }

    /** The paragraph is right-to-left (its first strong character is RTL): used for alignment. */
    fun isRtlParagraph(s: CharSequence): Boolean {
        for (ch in s) {
            when (Character.getDirectionality(ch)) {
                Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return true
                Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return false
            }
        }
        return false
    }

    private val mirror = mapOf('(' to ')', ')' to '(', '[' to ']', ']' to '[', '{' to '}', '}' to '{', '<' to '>', '>' to '<', '«' to '»', '»' to '«')

    /** One line in visual order with Arabic shaping. Multi-line text: see [visualLines]. */
    fun visual(line: String): String {
        if (!hasRtl(line)) return line
        val shaped = shapeArabic(line)
        val bidi = Bidi(shaped, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT)
        if (bidi.isLeftToRight) return shaped
        val n = bidi.runCount
        val levels = ByteArray(n)
        val runs = arrayOfNulls<Any>(n)
        for (i in 0 until n) {
            val level = bidi.getRunLevel(i)
            levels[i] = level.toByte()
            val part = shaped.substring(bidi.getRunStart(i), bidi.getRunLimit(i))
            runs[i] = if (level % 2 == 1) reverseRtl(part) else part
        }
        Bidi.reorderVisually(levels, 0, runs, 0, n)
        return runs.joinToString("") { it as String }
    }

    // Arabic letters → Presentation Forms-B: isolated, final, initial, medial (0 = form does not exist)
    private val forms: Map<Char, IntArray> = buildMap {
        fun r(c: Int, iso: Int) = put(c.toChar(), intArrayOf(iso, iso + 1, 0, 0))           // right-joining
        fun d(c: Int, iso: Int) = put(c.toChar(), intArrayOf(iso, iso + 1, iso + 2, iso + 3)) // dual-joining
        put('\u0621', intArrayOf(0xFE80, 0, 0, 0))
        r(0x0622, 0xFE81); r(0x0623, 0xFE83); r(0x0624, 0xFE85); r(0x0625, 0xFE87); d(0x0626, 0xFE89)
        r(0x0627, 0xFE8D); d(0x0628, 0xFE8F); r(0x0629, 0xFE93); d(0x062A, 0xFE95); d(0x062B, 0xFE99)
        d(0x062C, 0xFE9D); d(0x062D, 0xFEA1); d(0x062E, 0xFEA5); r(0x062F, 0xFEA9); r(0x0630, 0xFEAB)
        r(0x0631, 0xFEAD); r(0x0632, 0xFEAF); d(0x0633, 0xFEB1); d(0x0634, 0xFEB5); d(0x0635, 0xFEB9)
        d(0x0636, 0xFEBD); d(0x0637, 0xFEC1); d(0x0638, 0xFEC5); d(0x0639, 0xFEC9); d(0x063A, 0xFECD)
        d(0x0641, 0xFED1); d(0x0642, 0xFED5); d(0x0643, 0xFED9); d(0x0644, 0xFEDD); d(0x0645, 0xFEE1)
        d(0x0646, 0xFEE5); d(0x0647, 0xFEE9); r(0x0648, 0xFEED); r(0x0649, 0xFEEF); d(0x064A, 0xFEF1)
    }
    private val lamAlef = mapOf('\u0622' to 0xFEF5, '\u0623' to 0xFEF7, '\u0625' to 0xFEF9, '\u0627' to 0xFEFB)
    private const val TATWEEL = '\u0640'

    private fun transparent(c: Char) = Character.getType(c) == Character.NON_SPACING_MARK.toInt() || c in '\u064B'..'\u065F' || c == '\u0670'
    private fun joinsLeft(c: Char) = c == TATWEEL || (forms[c]?.get(2) ?: 0) != 0   // can connect to the following letter
    private fun joinsRight(c: Char) = c == TATWEEL || (forms[c]?.get(1) ?: 0) != 0  // can connect to the preceding letter

    /** Contextual Arabic shaping (logical order in, logical order out) incl. the lam-alef ligatures. */
    internal fun shapeArabic(s: String): String {
        if (s.none { it in '\u0600'..'\u06FF' }) return s
        val out = StringBuilder(s.length)
        var i = 0
        fun prevLetter(at: Int): Char? { var k = at - 1; while (k >= 0 && transparent(s[k])) k--; return if (k >= 0) s[k] else null }
        fun nextIndex(at: Int): Int { var k = at + 1; while (k < s.length && transparent(s[k])) k++; return k }
        while (i < s.length) {
            val c = s[i]
            val f = forms[c]
            if (f == null) { out.append(c); i++; continue }
            val p = prevLetter(i)
            val joinPrev = p != null && joinsLeft(p) && joinsRight(c)
            val ni = nextIndex(i)
            val n = if (ni < s.length) s[ni] else null
            if (c == '\u0644' && n != null && lamAlef.containsKey(n)) {
                val lig = lamAlef.getValue(n)
                out.append((if (joinPrev) lig + 1 else lig).toChar())
                // marks between lam and alef are kept after the ligature
                for (k in i + 1 until ni) out.append(s[k])
                i = ni + 1; continue
            }
            val joinNext = n != null && joinsLeft(c) && joinsRight(n)
            val form = when {
                joinPrev && joinNext -> f[3]
                joinPrev -> f[1]
                joinNext -> f[2]
                else -> f[0]
            }
            out.append((if (form != 0) form else f[0]).toChar())
            i++
        }
        return out.toString()
    }

    fun visualLines(text: String): String =
        if (!hasRtl(text)) text else text.split('\n').joinToString("\n") { visual(it) }

    /** reverses an RTL run by code point (surrogate pairs and combining marks stay after their base) */
    private fun reverseRtl(s: String): String {
        val clusters = ArrayList<String>()
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            var end = i + Character.charCount(cp)
            while (end < s.length) {
                val t = Character.getType(s.codePointAt(end))
                if (t == Character.NON_SPACING_MARK.toInt() || t == Character.ENCLOSING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt()) end += Character.charCount(s.codePointAt(end)) else break
            }
            val c = s.substring(i, end)
            clusters += if (c.length == 1) (mirror[c[0]]?.toString() ?: c) else c
            i = end
        }
        clusters.reverse()
        return clusters.joinToString("")
    }
}
