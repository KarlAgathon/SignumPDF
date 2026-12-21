package io.github.karlagathon.signumpdf.ui.workspace

import io.github.karlagathon.signumpdf.ui.theme.Champagne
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
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.Palette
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
    // 1.5.1 (owner 21.12.2026, "Bilješke"): one row of big labelled buttons that scrolls left / right — the study
    // marks first, then Copy · Translate · Read aloud · Print, and the gold Edit at the end of the reading part
    val gold = Color(0xFFE2C98F)
    Column(Modifier.testTag("selMenu").widthIn(max = minOf(420.dp, LocalConfiguration.current.screenWidthDp.dp - 16.dp))
        .clip(shape).background(Color(0xFF141414)).border(BorderStroke(1.dp, Color(0xFF4A4020)), shape)) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            @Composable fun tile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tag: String, bar: Int? = null,
                                 strong: Boolean = false, run: () -> Unit) {
                Column(Modifier.width(76.dp).clip(RoundedCornerShape(12.dp)).background(if (strong) Champagne.Chosen else Color(0xFF1C1C1F)).then(if (strong) Modifier.border(1.5.dp, gold, RoundedCornerShape(12.dp)) else Modifier)
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = run).heightIn(min = 68.dp).padding(4.dp).testTag(tag),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(icon, null, tint = gold, modifier = Modifier.size(24.dp))
                    if (bar != null) Box(Modifier.padding(top = 2.dp).size(22.dp, 3.dp).background(Color(bar)))
                    Text(label, color = if (strong) gold else Color.White, fontSize = 12.sp, maxLines = 2,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
                }
            }
            if (canAnnotate) {
                tile(Icons.Outlined.HighlightAlt, stringResource(R.string.highlight), "sel_hl151", colorFor(io.github.karlagathon.signumpdf.pdf.MarkupType.HIGHLIGHT), run = onHighlight)
                tile(Icons.Outlined.FormatUnderlined, stringResource(R.string.underline), "sel_ul151", colorFor(io.github.karlagathon.signumpdf.pdf.MarkupType.UNDERLINE), run = onUnderline)
                tile(Icons.Outlined.FormatStrikethrough, stringResource(R.string.strikeout), "sel_st151", colorFor(io.github.karlagathon.signumpdf.pdf.MarkupType.STRIKEOUT), run = onStrike)
                tile(Icons.Outlined.ChatBubbleOutline, stringResource(R.string.comment), "sel_note151", run = onComment)
                tile(Icons.Outlined.MoreHoriz, stringResource(R.string.dashed_underline), "sel_dash151", colorFor(io.github.karlagathon.signumpdf.pdf.MarkupType.DASHED_UNDERLINE), run = onDashedUnderline)
                tile(Icons.Outlined.Palette, stringResource(R.string.sel_colour), "sel_colour151", color) { palette = !palette }
            }
            if (canCopy) tile(Icons.Outlined.ContentCopy, stringResource(R.string.sel_copy_short), "sel_copy151", run = onCopy)
            if (canCopy) tile(Icons.Outlined.Translate, stringResource(R.string.translate), "sel_tr151", run = onTranslate)
            if (canCopy) tile(Icons.AutoMirrored.Outlined.VolumeUp, stringResource(if (speaking) R.string.sel_stop_short else R.string.sel_read_short), "sel_speak151", run = onSpeak)
            if (canPrint) tile(Icons.Outlined.Print, stringResource(R.string.print_selection), "sel_print151", run = onPrint)
            if (canEdit) tile(Icons.Outlined.Edit, stringResource(R.string.sel_edit_short), "sel_edit151", strong = true, run = onEdit)
            if (canEdit) tile(Icons.Outlined.TextFields, stringResource(R.string.text_change_case), "sel_case151", run = onCase)
            if (canEdit) tile(Icons.Outlined.Backspace, stringResource(R.string.sel_erase_short), "sel_erase151", run = onErase)
        }
        if (palette) {
            Text(stringResource(R.string.sel_colour_scope), color = Color(0xFF9A9A9A), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PALETTE.forEach { p ->
                    DocumentSwatch(p, color) { onColor(it); palette = false }
                }
            }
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
