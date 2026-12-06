package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

internal data class LanguageChoice(val tag: String, val label: Int, val flag: Int? = null)

internal val languageChoices = listOf(
    LanguageChoice("", R.string.lang_system),
    LanguageChoice("bs", R.string.lang_bs, R.drawable.language_bs),
    LanguageChoice("de", R.string.lang_de, R.drawable.language_de),
    LanguageChoice("en", R.string.lang_en, R.drawable.language_en),
    LanguageChoice("hr", R.string.lang_hr, R.drawable.language_hr),
    LanguageChoice("sr-Cyrl", R.string.lang_sr, R.drawable.language_rs),
    // 1.2.3: 13 more UI languages, alphabetical by their own name; national flags (Arabic: Saudi Arabia, chosen by the owner)
    LanguageChoice("bg", R.string.lang_bg, R.drawable.language_bg),
    LanguageChoice("da", R.string.lang_da, R.drawable.language_da),
    LanguageChoice("es", R.string.lang_es, R.drawable.language_es),
    LanguageChoice("fr", R.string.lang_fr, R.drawable.language_fr),
    LanguageChoice("it", R.string.lang_it, R.drawable.language_it),
    LanguageChoice("pl", R.string.lang_pl, R.drawable.language_pl),
    LanguageChoice("ro", R.string.lang_ro, R.drawable.language_ro),
    LanguageChoice("ru", R.string.lang_ru, R.drawable.language_ru),
    LanguageChoice("sl", R.string.lang_sl, R.drawable.language_sl),
    LanguageChoice("fi", R.string.lang_fi, R.drawable.language_fi),
    LanguageChoice("sv", R.string.lang_sv, R.drawable.language_sv),
    LanguageChoice("tr", R.string.lang_tr, R.drawable.language_tr),
    LanguageChoice("ar", R.string.lang_ar, R.drawable.language_sa),
)

@Composable
internal fun LanguageEmblem(choice: LanguageChoice) {
    val flag = choice.flag
    if (flag == null) Icon(Icons.Outlined.Language, null, Modifier.size(24.dp), tint = LocalSignum.current.accent)
    else Image(painterResource(flag), null, Modifier.size(24.dp, 16.dp))
}
