package io.github.karlagathon.signumpdf.scan

import java.text.Normalizer
import java.util.Locale

/** Conservative suggestions derived from on-device OCR. Only the class leaves the classifier. */
internal enum class RecognizedDocument { PASSPORT, ID_CARD, DRIVING_LICENCE }

internal object DocumentRecognition {
    private val marks = Regex("\\p{M}+")
    private val titleSeparators = Regex("[^A-Z0-9]+")
    private val mrzWhitespace = Regex("\\s+")
    private val licenceTitles = setOf("DRIVING LICENCE", "DRIVING LICENSE", "DRIVER LICENSE", "FUHRERSCHEIN",
        "VOZACKA DOZVOLA", "PERMIS DE CONDUIRE", "PERMISO DE CONDUCCION", "PATENTE DI GUIDA")
    private val identityTitles = setOf("IDENTITY CARD", "NATIONAL IDENTITY CARD", "PERSONALAUSWEIS",
        "LICNA KARTA", "OSOBNA ISKAZNICA", "CARTE NATIONALE D IDENTITE")
    private val fields = setOf("SURNAME", "DATE OF BIRTH", "GIVEN NAMES", "GEBURTSDATUM", "VORNAMEN",
        "DATUM RODENJA", "PREZIME", "NOM", "NACIONALIDAD", "NATIONALITY", "VALID UNTIL")
    private val licenceFields = Regex("^[1-9](?:[A-C])?\\s*[.]\\s*[A-Z0-9]")
    private val td3Header = Regex("P[A-Z<][A-Z<]{3}[A-Z<]{39}")
    private val td3Data = Regex("[A-Z0-9<]{44}")

    fun classify(lines: List<String>, aspect: Float): RecognizedDocument? {
        if (!aspect.isFinite() || aspect !in 1.22f..1.92f) return null
        val upper = lines.map { it.uppercase(Locale.ROOT).trim() }
        val mrz = upper.map { it.replace(mrzWhitespace, "") }
        if (mrz.zipWithNext().any { (header, data) ->
                td3Header.matches(header) && "<<" in header && td3Data.matches(data) &&
                    checkDigit(data.substring(0, 9), data[9]) &&
                    data.substring(13, 19).all(Char::isDigit) && checkDigit(data.substring(13, 19), data[19]) &&
                    data.substring(21, 27).all(Char::isDigit) && checkDigit(data.substring(21, 27), data[27])
            }) return RecognizedDocument.PASSPORT
        val titles = upper.map { Normalizer.normalize(it, Normalizer.Form.NFD).replace(marks, "")
            .replace("Đ", "D").replace(titleSeparators, " ").trim() }
        val banner = titles.take(5)
        val fieldCount = fields.count { field -> titles.any { " $field " in " $it " } }
        if (banner.any { line -> licenceTitles.any { " $it " in " $line " } } &&
            (fieldCount >= 2 || upper.count { licenceFields.containsMatchIn(it) } >= 3)) {
            return RecognizedDocument.DRIVING_LICENCE
        }
        if (banner.any { line -> identityTitles.any { " $it " in " $line " } } && fieldCount >= 2) {
            return RecognizedDocument.ID_CARD
        }
        return null
    }

    private fun checkDigit(text: String, digit: Char): Boolean {
        val weights = intArrayOf(7, 3, 1)
        return digit in '0'..'9' && text.mapIndexed { i, c ->
            val value = when (c) {
                in '0'..'9' -> c - '0'
                in 'A'..'Z' -> c - 'A' + 10
                else -> 0
            }
            value * weights[i % weights.size]
        }.sum() % 10 == digit - '0'
    }
}
