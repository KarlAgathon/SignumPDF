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
)

@Composable
internal fun LanguageEmblem(choice: LanguageChoice) {
    val flag = choice.flag
    if (flag == null) Icon(Icons.Outlined.Language, null, Modifier.size(24.dp), tint = LocalSignum.current.accent)
    else Image(painterResource(flag), null, Modifier.size(24.dp, 16.dp))
}
