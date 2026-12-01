package io.github.karlagathon.signumpdf.ai

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await

/**
 * On-device translation DE ↔ BS ↔ EN (ML Kit). Each language pack (~30 MB) is downloaded once, then works offline.
 * ML Kit has no Bosnian model; Croatian is used for Bosnian (same Latin standard language, very close).
 */
object Translate {
    enum class Lang(val code: String, val flag: String) { DE(TranslateLanguage.GERMAN, "🇩🇪"), BS(TranslateLanguage.CROATIAN, "🇧🇦"), EN(TranslateLanguage.ENGLISH, "🇬🇧") }

    fun guess(text: String): Lang {
        val t = " " + text.lowercase() + " "
        val de = listOf(" der ", " die ", " und ", " ist ", " nicht ", " das ", " mit ", "ß", "ü", "ä", "ö").count { it in t }
        val en = listOf(" the ", " and ", " is ", " of ", " to ", " with ", " not ").count { it in t }
        val bs = listOf(" je ", " i ", " su ", " da ", " za ", " na ", " se ", "č", "ć", "š", "ž", "đ").count { it in t }
        return listOf(Lang.DE to de, Lang.EN to en, Lang.BS to bs).maxBy { it.second }.first
    }

    suspend fun translate(text: String, from: Lang, to: Lang): String {
        if (from == to) return text
        val tr = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(from.code).setTargetLanguage(to.code).build())
        try {
            tr.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            // translate paragraph by paragraph (long inputs are cut by the model)
            val sb = StringBuilder()
            for ((i, line) in text.split("\n").withIndex()) {
                if (i > 0) sb.append('\n')
                sb.append(if (line.isBlank()) line else tr.translate(line).await())
            }
            return sb.toString()
        } finally { tr.close() }
    }
}
