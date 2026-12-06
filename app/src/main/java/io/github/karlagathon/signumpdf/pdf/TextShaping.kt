package io.github.karlagathon.signumpdf.pdf

import android.icu.text.ArabicShaping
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
        val shaped = runCatching {
            ArabicShaping(ArabicShaping.LETTERS_SHAPE or ArabicShaping.TEXT_DIRECTION_LOGICAL or ArabicShaping.LENGTH_GROW_SHRINK).shape(line)
        }.getOrDefault(line)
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
