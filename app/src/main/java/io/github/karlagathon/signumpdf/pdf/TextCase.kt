package io.github.karlagathon.signumpdf.pdf

import java.text.BreakIterator
import java.util.Locale

enum class TextCase {
    UPPER, LOWER, SENTENCE, TITLE;

    fun convert(text: String, locale: Locale = Locale.ROOT): String = when (this) {
        UPPER -> text.uppercase(locale)
        LOWER -> text.lowercase(locale)
        SENTENCE -> capitalizeSentences(text, locale)
        TITLE -> capitalizeBoundaries(text, locale, BreakIterator.getWordInstance(locale))
    }

    /** A period followed by whitespace, or an exclamation/question mark, starts a new sentence. */
    private fun capitalizeSentences(text: String, locale: Locale): String {
        val lower = text.lowercase(locale)
        var capitalize = true
        var position = 0
        return buildString {
            while (position < lower.length) {
                val point = lower.codePointAt(position)
                val end = position + Character.charCount(point)
                val cased = Character.isLowerCase(point) || Character.isUpperCase(point) || Character.isTitleCase(point)
                if (capitalize && cased) {
                    append(lower.substring(position, end).uppercase(locale))
                    capitalize = false
                } else appendCodePoint(point)
                if (point == '!'.code || point == '?'.code ||
                    (point == '.'.code && end < lower.length && Character.isWhitespace(lower.codePointAt(end)))) {
                    capitalize = true
                }
                position = end
            }
        }
    }

    /** Title case follows Java's locale-aware word iterator and keeps the original separators. */
    private fun capitalizeBoundaries(text: String, locale: Locale, iterator: BreakIterator): String {
        val lower = text.lowercase(locale)
        iterator.setText(lower)
        return buildString {
            var start = iterator.first()
            var end = iterator.next()
            while (end != BreakIterator.DONE) {
                var index = start
                while (index < end) {
                    val point = lower.codePointAt(index)
                    if (Character.isLowerCase(point) || Character.isUpperCase(point) || Character.isTitleCase(point)) break
                    index += Character.charCount(point)
                }
                append(lower, start, index)
                if (index < end) {
                    val next = index + Character.charCount(lower.codePointAt(index))
                    append(lower.substring(index, next).uppercase(locale))
                    append(lower, next, end)
                }
                start = end
                end = iterator.next()
            }
        }
    }
}
