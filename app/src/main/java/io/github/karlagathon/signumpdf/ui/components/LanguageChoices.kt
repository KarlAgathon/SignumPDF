package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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

/** Redesign 1.4.2 (agreed 13.12.2026): round flags. */
@Composable
internal fun LanguageEmblem(choice: LanguageChoice, size: androidx.compose.ui.unit.Dp = 26.dp) {
    val flag = choice.flag
    if (flag == null) Icon(Icons.Outlined.Language, null, Modifier.size(size), tint = LocalSignum.current.accent)
    else Image(painterResource(flag), null, Modifier.size(size).clip(CircleShape)
        .border(1.dp, Color.White.copy(alpha = .25f), CircleShape), contentScale = ContentScale.Crop)
}

/**
 * Redesign 1.4.2: the language list — search, phone language first, round flags, a gold ring on the chosen one.
 * Names are shown in their own language, so search matches both that name and the tag.
 */
@Composable
internal fun LanguageList(selected: String, onSelect: (String) -> Unit) {
    val c = LocalSignum.current
    var q by remember { mutableStateOf("") }
    val phone = java.util.Locale.getDefault().language
    val names = languageChoices.associateWith { stringResource(it.label) }
    val ordered = languageChoices.sortedBy { if (it.tag.isEmpty()) 0 else if (it.tag.substringBefore('-') == phone) 1 else 2 }
        .filter { q.isBlank() || names.getValue(it).contains(q.trim(), ignoreCase = true) || it.tag.startsWith(q.trim(), ignoreCase = true) }
    STextField(q, { q = it }, stringResource(R.string.search), Modifier.fillMaxWidth().padding(bottom = 6.dp))
    ordered.forEach { option ->
        val on = option.tag == selected
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(14.dp))
            .background(if (on) c.selectedFill else c.surface2)
            .border(if (on) 1.5.dp else 1.dp, if (on) c.accent else c.cardOutline, RoundedCornerShape(14.dp))
            .clickable(role = Role.RadioButton) { onSelect(option.tag) }
            .padding(horizontal = 14.dp, vertical = 11.dp).testTag("lang_${option.tag.ifEmpty { "system" }}"),
            verticalAlignment = Alignment.CenterVertically) {
            LanguageEmblem(option, 28.dp)
            Text(names.getValue(option), color = c.text, style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f).padding(start = 14.dp))
            Box(Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (on) c.accent else c.text2, CircleShape),
                contentAlignment = Alignment.Center) {
                if (on) Box(Modifier.size(11.dp).clip(CircleShape).background(c.accent))
            }
        }
    }
}
