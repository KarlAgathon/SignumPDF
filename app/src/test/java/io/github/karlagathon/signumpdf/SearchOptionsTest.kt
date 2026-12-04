package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.pdf.SearchOptions
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchOptionsTest {
    @Test fun wholeWordsRespectLatinCyrillicAndCombiningMarks() {
        val options = SearchOptions(wholeWords = true)
        for (term in listOf("Ärger", "Član", "Ђак")) {
            val text = "${term}a ${term}_id ${term}\u0301 ($term)"
            assertEquals(listOf(text.lastIndexOf(term) until text.length - 1),
                options.matches(text, term.lowercase(java.util.Locale.ROOT)).toList())
        }
    }

    @Test fun punctuationIsLiteralAndCaseIsOptional() {
        val text = "Ab. ab. abx"
        assertEquals(listOf(0..2, 4..6), SearchOptions().matches(text, "ab.").toList())
        assertEquals(listOf(4..6), SearchOptions(matchCase = true).matches(text, "ab.").toList())
        assertEquals(emptyList<IntRange>(), SearchOptions().matches(text, "").toList())
    }
}
