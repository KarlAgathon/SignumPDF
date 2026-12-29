package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ManageSearch
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.components.V2
import io.github.karlagathon.signumpdf.ui.components.V2Card
import io.github.karlagathon.signumpdf.ui.components.V2Go
import io.github.karlagathon.signumpdf.ui.components.V2Header
import io.github.karlagathon.signumpdf.ui.components.V2Label
import io.github.karlagathon.signumpdf.ui.components.V2Tile

/** 1.4.0 item 18 (owner: "OCR is really ugly"): script tiles, page scope, output cards, one gold button. */
@Composable
internal fun OcrSheet(pages: Int, current: Int, onDismiss: () -> Unit, onRun: (List<Int>, OcrOutput, Boolean) -> Unit) {
    var cyrillic by remember { mutableStateOf(Prefs.cyrillicOcr) }
    var range by remember { mutableStateOf<IntRange?>(current..current) }
    var out by remember { mutableStateOf(OcrOutput.SEARCHABLE) }
    var force by remember { mutableStateOf(false) }
    SignumDialog(stringResource(R.string.t_ocr), onDismiss, dismissLabel = null, titled = false, foot = {
        val n = range?.let { it.last - it.first + 1 } ?: 0
        V2Go(if (n == 1) stringResource(R.string.t_ocr) + " · " + androidx.compose.ui.res.pluralStringResource(R.plurals.p159_pages, 1, 1) else stringResource(R.string.ocr2_go, n), Icons.Outlined.TextFields, Modifier.testTag("ocr_go"), enabled = range != null) {
            range?.let { onRun(it.toList(), out, force) }
        }
    }) {
        V2Header(Icons.Outlined.TextFields, stringResource(R.string.t_ocr), stringResource(R.string.ocr2_explain), V2.Blue)
        V2Label(stringResource(R.string.ocr2_script))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            V2Tile(stringResource(R.string.ocr2_latin), "A B C Č Ć", !cyrillic, Modifier.weight(1f).testTag("ocr_latin")) { cyrillic = false; Prefs.cyrillicOcr = false }
            V2Tile(stringResource(R.string.ocr2_cyrillic), "А Б В Ђ Ћ", cyrillic, Modifier.weight(1f).testTag("ocr_cyrillic")) { cyrillic = true; Prefs.cyrillicOcr = true }
        }
        V2Label(stringResource(R.string.pages))
        PageScope(pages, current, initialAll = false) { range = it }
        V2Label(stringResource(R.string.ocr2_output))
        V2Card(Icons.Outlined.ManageSearch, stringResource(R.string.ocr2_searchable), stringResource(R.string.ocr2_searchable_sub), V2.Blue,
            out == OcrOutput.SEARCHABLE, Modifier.padding(bottom = 8.dp), badge = stringResource(R.string.ocr2_best)) { out = OcrOutput.SEARCHABLE }
        V2Card(Icons.Outlined.EditNote, stringResource(R.string.ocr2_reconstruct), stringResource(R.string.ocr2_reconstruct_sub), V2.Purple,
            out == OcrOutput.RECONSTRUCT, Modifier.padding(bottom = 8.dp)) { out = OcrOutput.RECONSTRUCT }
        V2Card(Icons.Outlined.Description, stringResource(R.string.ocr2_text), stringResource(R.string.ocr2_text_sub), V2.Gray,
            out == OcrOutput.TEXT) { out = OcrOutput.TEXT }
        if (out == OcrOutput.SEARCHABLE) SwitchRow(stringResource(R.string.ocr_force), stringResource(R.string.ocr_force_sub), force) { force = it }
    }
}
