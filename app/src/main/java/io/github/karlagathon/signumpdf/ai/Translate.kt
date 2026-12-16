package io.github.karlagathon.signumpdf.ai

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel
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

    // ---------------------------------------------------------------- 1.4.0: any ML Kit language, by code

    /** quick tiles on the translate sheet; Bosnian uses the Croatian model */
    val quick = listOf("bs", "de", "hr", "en", "it", "tr")

    fun model(code: String): String = if (code == "bs") TranslateLanguage.CROATIAN else code

    /** every language ML Kit translates, plus Bosnian */
    fun all(): List<String> = (TranslateLanguage.getAllLanguages() + "bs").distinct()

    val flags = mapOf("bs" to "🇧🇦", "de" to "🇩🇪", "hr" to "🇭🇷", "en" to "🇬🇧", "it" to "🇮🇹", "tr" to "🇹🇷", "sr" to "🇷🇸", "fr" to "🇫🇷",
        "es" to "🇪🇸", "pl" to "🇵🇱", "ro" to "🇷🇴", "ru" to "🇷🇺", "sl" to "🇸🇮", "sv" to "🇸🇪", "da" to "🇩🇰", "fi" to "🇫🇮", "bg" to "🇧🇬",
        "ar" to "🇸🇦", "nl" to "🇳🇱", "pt" to "🇵🇹", "el" to "🇬🇷", "hu" to "🇭🇺", "cs" to "🇨🇿", "uk" to "🇺🇦", "sq" to "🇦🇱", "mk" to "🇲🇰")
    fun flag(code: String) = flags[code] ?: "🌐"

    /** models already on the phone (English needs none) */
    suspend fun downloaded(): Set<String> = runCatching {
        RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel::class.java).await().map { it.language }.toSet()
    }.getOrDefault(emptySet()) + TranslateLanguage.ENGLISH

    fun ready(code: String, have: Set<String>) = model(code) in have

    /** a simple word count guess; the user can always change it */
    fun guessCode(text: String): String {
        val t = " " + text.lowercase().take(4000) + " "
        val words = mapOf(
            "de" to listOf(" der ", " die ", " und ", " ist ", " nicht ", " das ", " mit ", "ß", " für "),
            "en" to listOf(" the ", " and ", " is ", " of ", " to ", " with ", " not "),
            "bs" to listOf(" je ", " su ", " da ", " za ", " na ", " se ", "č", "ć", "đ", " što ", " šta "),
            "it" to listOf(" il ", " della ", " che ", " per ", " non ", " sono ", " gli "),
            "tr" to listOf(" ve ", " bir ", " bu ", " için ", "ı", "ş", "ğ"),
            "fr" to listOf(" le ", " les ", " des ", " est ", " pour ", " pas ", " une "),
            "es" to listOf(" el ", " los ", " que ", " para ", " una ", " por ", "ñ"),
            "sr" to listOf(" је ", " и ", " да ", " за ", " на ", " се "),
        )
        return words.maxBy { (_, w) -> w.count { it in t } }.key
    }

    suspend fun translateCode(text: String, from: String, to: String): String {
        val a = model(from); val b = model(to)
        if (a == b) return text
        val tr = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(a).setTargetLanguage(b).build())
        try {
            tr.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            val sb = StringBuilder()
            for ((i, line) in text.split("\n").withIndex()) {
                if (i > 0) sb.append('\n')
                sb.append(if (line.isBlank()) line else tr.translate(line).await())
            }
            return sb.toString()
        } finally { tr.close() }
    }
}
