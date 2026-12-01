package io.github.karlagathon.signumpdf.ui.workspace

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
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
@Composable
fun SelectionMenu(
    color: Int,
    canEdit: Boolean,
    speaking: Boolean,
    onComment: () -> Unit,
    onHighlight: () -> Unit,
    onUnderline: () -> Unit,
    onStrike: () -> Unit,
    onColor: (Int) -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
) {
    val c = LocalSignum.current
    var palette by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.testTag("selMenu").widthIn(max = 300.dp).clip(shape).background(c.surface).border(BorderStroke(1.dp, c.accent), shape),
    ) {
        if (canEdit) Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (canEdit) {
                MenuIcon(Icons.Outlined.ChatBubbleOutline, stringResource(R.string.comment), onComment)
                MenuIcon(Icons.Outlined.HighlightAlt, stringResource(R.string.highlight), onHighlight)
                MenuIcon(Icons.Outlined.FormatUnderlined, stringResource(R.string.underline), onUnderline)
                MenuIcon(Icons.Outlined.FormatStrikethrough, stringResource(R.string.strikeout), onStrike)
                val cd = stringResource(R.string.sel_colour)
                Box(
                    Modifier.padding(8.dp).size(24.dp).clip(CircleShape).background(Color(color)).border(1.dp, c.text2, CircleShape)
                        .semantics { contentDescription = cd }.clickable { palette = !palette },
                )
            }
        }
        if (palette) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PALETTE.forEach { p ->
                    Box(
                        Modifier.size(26.dp).clip(CircleShape).background(Color(p))
                            .border(if (p == color) 2.dp else 1.dp, if (p == color) c.accent else c.separator, CircleShape)
                            .clickable { onColor(p); palette = false },
                    )
                }
            }
        }
        if (canEdit) HorizontalDivider(color = c.separator)
        if (canEdit) MenuRow(Icons.Outlined.Edit, stringResource(R.string.sel_edit_text), onEdit)
        MenuRow(Icons.Outlined.ContentCopy, stringResource(R.string.sel_copy_text), onCopy)
        MenuRow(Icons.AutoMirrored.Outlined.VolumeUp, stringResource(if (speaking) R.string.sel_stop_reading else R.string.sel_read_aloud), onSpeak)
    }
}

@Composable
private fun MenuIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = LocalSignum.current
    Box(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(10.dp)) {
        Icon(icon, label, tint = c.text, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = LocalSignum.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.text, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = c.text, style = MaterialTheme.typography.bodyMedium)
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
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { App.scope.launch { onState(false) } }
        })
    }

    val speaking get() = runCatching { tts.isSpeaking }.getOrDefault(false)

    fun speak(text: String) {
        if (!ready) { pending = text; return }
        val loc = Locale.getDefault()
        if (tts.isLanguageAvailable(loc) >= TextToSpeech.LANG_AVAILABLE) tts.language = loc
        val params = android.os.Bundle().apply { putBoolean(TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS, false) }
        val chunks = text.chunked((TextToSpeech.getMaxSpeechInputLength() - 10).coerceAtLeast(500))
        chunks.forEachIndexed { i, ch -> tts.speak(ch, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, params, "signum$i") }
    }

    fun stop() { runCatching { tts.stop() }; onState(false) }
    fun shutdown() { runCatching { tts.stop(); tts.shutdown() } }
}
