package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.material.icons.outlined.TextFields
import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.HighlightAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.ui.App
import kotlinx.coroutines.launch
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import java.util.Locale

/**
 * Floating menu shown next to a text selection: quick markup icons on top, then
 * Edit text (only the selection), Copy text and Read aloud. Everything runs on the device.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelectionMenu(
    color: Int,
    colorFor: (io.github.karlagathon.signumpdf.pdf.MarkupType) -> Int = { color },
    canEdit: Boolean,
    canAnnotate: Boolean,
    canCopy: Boolean,
    canPrint: Boolean,
    speaking: Boolean,
    onComment: () -> Unit,
    onHighlight: () -> Unit,
    onUnderline: () -> Unit,
    onDashedUnderline: () -> Unit,
    onPrint: () -> Unit,
    onStrike: () -> Unit,
    onColor: (Int) -> Unit,
    onEdit: () -> Unit,
    onCase: () -> Unit,
    onErase: () -> Unit,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onTranslate: () -> Unit = {},
) {
    val c = LocalSignum.current
    var palette by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.testTag("selMenu")
            .widthIn(max = minOf(340.dp, LocalConfiguration.current.screenWidthDp.dp - 16.dp))
            .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.6f)
            .clip(shape).background(c.surface).border(BorderStroke(1.dp, c.accent), shape)
            .verticalScroll(rememberScrollState()),
    ) {
        if (canAnnotate) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            run {
                MenuIcon(Icons.Outlined.ChatBubbleOutline, stringResource(R.string.comment), onComment)
                // each markup button shows the colour it will really use (colour bar under the icon)
                MenuIcon(Icons.Outlined.HighlightAlt, stringResource(R.string.highlight), onHighlight, colorFor(io.github.karlagathon.signumpdf.pdf.MarkupType.HIGHLIGHT))
                MenuIcon(Icons.Outlined.FormatUnderlined, stringResource(R.string.underline), onUnderline, colorFor(io.github.karlagathon.signumpdf.pdf.MarkupType.UNDERLINE))
                MenuIcon(Icons.Outlined.MoreHoriz, stringResource(R.string.dashed_underline), onDashedUnderline, colorFor(io.github.karlagathon.signumpdf.pdf.MarkupType.DASHED_UNDERLINE))
                MenuIcon(Icons.Outlined.FormatStrikethrough, stringResource(R.string.strikeout), onStrike, colorFor(io.github.karlagathon.signumpdf.pdf.MarkupType.STRIKEOUT))
                val cd = stringResource(R.string.sel_colour)
                Box(
                    Modifier.size(48.dp).clickable { palette = !palette }.padding(10.dp).clip(CircleShape).background(Color(color)).border(1.dp, c.text2, CircleShape)
                        .semantics { contentDescription = cd },
                )
            }
        }
        if (palette) {
            Text(stringResource(R.string.sel_colour_scope), color = c.text2, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PALETTE.forEach { p ->
                    DocumentSwatch(p, color) { onColor(it); palette = false }
                }
            }
        }
        if (canEdit) HorizontalDivider(color = c.separator)
        // Wrap labelled commands so their full hit targets remain inside the popup.
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
            if (canCopy) MenuRow(Icons.Outlined.ContentCopy, stringResource(R.string.sel_copy_short), onCopy)
            if (canEdit) MenuRow(Icons.Outlined.Edit, stringResource(R.string.sel_edit_short), onEdit)
            if (canEdit) MenuRow(Icons.Outlined.TextFields, stringResource(R.string.text_change_case), onCase)
            if (canEdit) MenuRow(Icons.Outlined.Backspace, stringResource(R.string.sel_erase_short), onErase)
            if (canPrint) MenuRow(Icons.Outlined.Print, stringResource(R.string.print_selection), onPrint)
            if (canCopy) MenuRow(Icons.AutoMirrored.Outlined.VolumeUp, stringResource(if (speaking) R.string.sel_stop_short else R.string.sel_read_short), onSpeak)
            if (canCopy) MenuRow(Icons.Outlined.Translate, stringResource(R.string.translate), onTranslate)
        }
    }
}

@Composable
private fun MenuIcon(icon: ImageVector, label: String, onClick: () -> Unit, swatch: Int? = null) {
    val c = LocalSignum.current
    Column(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, label, tint = c.text, modifier = Modifier.size(28.dp))
        if (swatch != null) Box(Modifier.padding(top = 3.dp).size(18.dp, 3.dp).clip(RoundedCornerShape(2.dp)).background(Color(swatch)).testTag("swatch_$label"))
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = LocalSignum.current
    Row(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.text, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = c.text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Offline read-aloud using the system text-to-speech engine (no network voices are requested). */
class Speaker(ctx: Context) {
    private var ready = false
    private var pending: String? = null
    var onState: (Boolean) -> Unit = {}
    private val tts: TextToSpeech = TextToSpeech(ctx.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
        if (!ready) { App.toast(App.str(R.string.tts_unavailable)); pending = null; return@TextToSpeech }
        pending?.let { speak(it) }; pending = null
    }

    init {
        tts.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(id: String?) { App.scope.launch { onState(true) } }
            override fun onDone(id: String?) { App.scope.launch { onState(false) } }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { App.scope.launch { onState(false); App.toast(App.str(R.string.tts_unavailable)) } }
            override fun onError(id: String?, code: Int) { App.scope.launch { onState(false); App.toast(App.str(R.string.tts_unavailable)) } }
        })
    }

    val speaking get() = runCatching { tts.isSpeaking }.getOrDefault(false)

    fun speak(text: String) {
        if (text.isBlank()) return
        if (!ready) { pending = text; return }
        // voice language: the text's own language when it looks German or English, else the phone's language
        val de = Regex("\\b(der|die|das|und|nicht|ist|mit|für|ein|eine|sie)\\b", RegexOption.IGNORE_CASE).findAll(text).count()
        val en = Regex("\\b(the|and|is|are|not|with|for|this|you|your|of)\\b", RegexOption.IGNORE_CASE).findAll(text).count()
        val want = when { en > de && en >= 1 -> Locale.ENGLISH; de > en -> Locale.GERMAN; else -> Locale.getDefault() }
        val loc = listOf(want, Locale.getDefault(), Locale.ENGLISH).firstOrNull { runCatching { tts.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE }.getOrDefault(false) }
        if (loc != null) runCatching { tts.language = loc }
        val chunks = text.chunked((TextToSpeech.getMaxSpeechInputLength() - 10).coerceAtLeast(500))
        var failed = false
        chunks.forEachIndexed { i, ch -> if (tts.speak(ch, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "signum$i") != TextToSpeech.SUCCESS) failed = true }
        if (failed || loc == null) App.toast(App.str(R.string.tts_unavailable))
    }

    fun stop() { runCatching { tts.stop() }; onState(false) }
    fun shutdown() { runCatching { tts.stop(); tts.shutdown() } }
}
