package io.github.karlagathon.signumpdf.ui.read

import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.ReadTheme
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.read.BlockType
import io.github.karlagathon.signumpdf.read.ReadBlock
import io.github.karlagathon.signumpdf.read.Reflow
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.StartAction
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.Panel
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.workspace.sliderColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Reflowed reading view. Appearance only — the PDF itself is never changed by Smart Read. */
@Composable
fun SmartReadScreen(sessionId: String) {
    val s = Sessions.get(sessionId)
    if (s == null) { LaunchedEffect(Unit) { App.back() }; return }
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var blocks by remember { mutableStateOf<List<ReadBlock>?>(null) }
    var progress by remember { mutableStateOf(0f) }
    var panel by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var speaking by remember { mutableStateOf(false) }
    var rate by remember { mutableFloatStateOf(1f) }
    var ttsIndex by remember { mutableIntStateOf(-1) }
    val list = rememberLazyListState()
    val posKey = s.name.hashCode().toString() + "_" + s.geoms.size

    LaunchedEffect(s.current.rev) {
        blocks = runCatching {
            withContext(Dispatchers.IO) { Reflow.extract(s.current.rev) { p, n -> progress = p.toFloat() / n } }
        }.getOrElse { App.fail(it); emptyList() }
        val pos = Prefs.readingPosition(posKey)
        if (pos > 0 && pos < (blocks?.size ?: 0)) list.scrollToItem(pos)
    }
    LaunchedEffect(list) { snapshotFlow { list.firstVisibleItemIndex }.collect { if (blocks != null) Prefs.setReadingPosition(posKey, it) } }

    // ------- text to speech (installed Android voices; nothing is sent anywhere by this app)
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) { onDispose { tts?.stop(); tts?.shutdown() } }
    fun speakFrom(i: Int) {
        val b = blocks ?: return
        val idx = (i until b.size).firstOrNull { b[it].type != BlockType.NO_TEXT } ?: run { speaking = false; return }
        ttsIndex = idx
        tts?.setSpeechRate(rate)
        tts?.speak(b[idx].text, TextToSpeech.QUEUE_FLUSH, null, "b$idx")
        scope.launch { list.animateScrollToItem(idx) }
    }
    fun toggleSpeech() {
        if (speaking) { tts?.stop(); speaking = false; return }
        val existing = tts
        if (existing == null) {
            var engine: TextToSpeech? = null
            engine = TextToSpeech(ctx) { status ->
                if (status != TextToSpeech.SUCCESS) { App.toast(App.str(R.string.tts_unavailable)); return@TextToSpeech }
                val r = engine?.setLanguage(Locale.getDefault())
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    App.toast(App.str(R.string.tts_missing_voice))
                    runCatching { ctx.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
                    return@TextToSpeech
                }
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { scope.launch { if (speaking) speakFrom(ttsIndex + 1) } }
                    @Deprecated("Deprecated in Java") override fun onError(utteranceId: String?) { scope.launch { speaking = false } }
                })
                tts = engine
                speaking = true
                speakFrom(list.firstVisibleItemIndex)
            }
        } else { speaking = true; speakFrom(list.firstVisibleItemIndex) }
    }

    val (bg, fg, fg2) = when (Prefs.readTheme) {
        ReadTheme.DARK -> Triple(Color(0xFF000000), Color(0xFFF2F2F2), Color(0xFF9A9A9A))
        ReadTheme.LIGHT -> Triple(Color(0xFFFFFFFF), Color(0xFF151515), Color(0xFF5F6B7A))
        ReadTheme.SEPIA -> Triple(Color(0xFFF4ECD8), Color(0xFF3B2F22), Color(0xFF7A6A55))
    }

    fun toPage(p: Int) {
        s.lastPage = p
        val below = App.stack.getOrNull(App.stack.size - 2)
        if (below is Screen.Workspace && below.sessionId == s.id) App.back() else App.replace(Screen.Workspace(s.id, WsMode.VIEW))
    }

    Column(Modifier.fillMaxSize().background(bg)) {
        SignumTopBar(stringResource(R.string.t_smart_read), onBack = { toPage(s.lastPage) }) {
            IconButton(onClick = { searching = !searching }) { Icon(Icons.Outlined.Search, stringResource(R.string.search), tint = c.text) }
            IconButton(onClick = { toggleSpeech() }) { Icon(if (speaking) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, stringResource(R.string.read_aloud), tint = c.text) }
            IconButton(onClick = { panel = !panel }) { Icon(Icons.Outlined.FormatSize, stringResource(R.string.reading_settings), tint = c.text) }
        }
        if (searching) Box(Modifier.background(c.background).padding(horizontal = 12.dp, vertical = 6.dp)) {
            STextField(query, { query = it }, stringResource(R.string.search_in_document))
        }
        val b = blocks
        if (b == null) {
            Column(Modifier.fillMaxWidth().padding(24.dp)) {
                Text(stringResource(R.string.smart_read_preparing, (progress * 100).toInt()), color = fg2)
            }
        } else {
            val shown = if (query.isBlank()) b.indices.toList() else b.indices.filter { b[it].text.contains(query, true) }
            val percent = if (b.isEmpty()) 0 else ((list.firstVisibleItemIndex + 1) * 100 / b.size)
            Text(stringResource(R.string.read_progress, percent) + if (query.isNotBlank()) " · " + stringResource(R.string.hits_n, shown.size) else "",
                color = fg2, fontSize = 12.sp, modifier = Modifier.padding(horizontal = Prefs.readMargin.dp, vertical = 4.dp))
            SelectionContainer(Modifier.weight(1f)) {
                LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Prefs.readMargin.dp, vertical = 8.dp)) {
                    itemsIndexed(shown.map { b[it] }) { i, blk ->
                        val prev = shown.getOrNull(i - 1)?.let { b[it] }
                        if (prev == null || prev.page != blk.page) {
                            Text(
                                stringResource(R.string.page_link, blk.page + 1), color = fg2, fontSize = 12.sp,
                                modifier = Modifier.clickable { toPage(blk.page) }.padding(top = 14.dp, bottom = 6.dp),
                            )
                        }
                        val size = Prefs.readFontSize
                        val lh = (size * Prefs.readLineSpacing).sp
                        val isTts = ttsIndex >= 0 && b.getOrNull(ttsIndex) === blk && speaking
                        when (blk.type) {
                            BlockType.HEADING -> Text(blk.text, color = fg, fontSize = (size * 1.3f).sp, lineHeight = (size * 1.3f * 1.25f).sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
                            BlockType.TOC_ENTRY -> Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Bottom,
                            ) {
                                val parts = blk.text.split('\t')
                                Text(parts[0], color = fg, fontSize = size.sp, lineHeight = lh, modifier = Modifier.weight(1f))
                                Text(parts.getOrElse(1) { "" }, color = fg2, fontSize = size.sp, modifier = Modifier.padding(start = 12.dp))
                            }
                            BlockType.NO_TEXT -> Panel(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                Text(stringResource(R.string.page_no_text, blk.page + 1), color = c.text2)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                                    SButton(stringResource(R.string.view_page), { toPage(blk.page) })
                                    SButton(stringResource(R.string.t_ocr), { App.replace(Screen.Workspace(s.id, WsMode.VIEW, StartAction.OCR)) })
                                }
                            }
                            else -> {
                                val text = buildAnnotatedString {
                                    if (blk.type == BlockType.LIST_ITEM) append("  ")
                                    if (query.isBlank()) append(blk.text) else {
                                        var k = 0
                                        while (k < blk.text.length) {
                                            val f = blk.text.indexOf(query, k, ignoreCase = true)
                                            if (f < 0) { append(blk.text.substring(k)); break }
                                            append(blk.text.substring(k, f))
                                            withStyle(SpanStyle(background = fg2.copy(alpha = 0.35f), fontWeight = FontWeight.SemiBold)) { append(blk.text.substring(f, f + query.length)) }
                                            k = f + query.length
                                        }
                                    }
                                }
                                Text(
                                    text, color = fg, fontSize = size.sp, lineHeight = lh,
                                    modifier = Modifier.fillMaxWidth().then(if (isTts) Modifier.background(fg2.copy(alpha = 0.18f)) else Modifier).padding(bottom = (size * 0.8f).dp),
                                )
                                if (blk.uncertain) Text(stringResource(R.string.layout_uncertain), color = fg2, fontSize = 11.sp, modifier = Modifier.clickable { toPage(blk.page) }.padding(bottom = 8.dp))
                            }
                        }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
        if (panel) {
            Panel(Modifier.fillMaxWidth().padding(10.dp).windowInsetsPadding(WindowInsets.navigationBars)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.reading_mode), color = c.text, modifier = Modifier.weight(1f))
                    SButton(stringResource(R.string.mode_page), { toPage(s.lastPage) })
                    Spacer(Modifier.width(6.dp))
                    SButton(stringResource(R.string.mode_reflow), {}, selected = true)
                }
                HorizontalDivider(color = c.separator, modifier = Modifier.padding(vertical = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.text_size), color = c.text, modifier = Modifier.weight(1f))
                    SButton("−", { Prefs.readFontSize = (Prefs.readFontSize - 1).coerceAtLeast(12f); Prefs.saveReader() })
                    Text("${(Prefs.readFontSize / 19f * 100).toInt()} %", color = c.text, modifier = Modifier.padding(horizontal = 10.dp))
                    SButton("+", { Prefs.readFontSize = (Prefs.readFontSize + 1).coerceAtMost(36f); Prefs.saveReader() })
                }
                HorizontalDivider(color = c.separator, modifier = Modifier.padding(vertical = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.theme), color = c.text, modifier = Modifier.weight(1f))
                    listOf(ReadTheme.LIGHT to R.string.theme_light, ReadTheme.DARK to R.string.theme_dark, ReadTheme.SEPIA to R.string.sepia).forEach { (t, l) ->
                        SButton(stringResource(l), { Prefs.readTheme = t; Prefs.saveReader() }, selected = Prefs.readTheme == t); Spacer(Modifier.width(4.dp))
                    }
                }
                HorizontalDivider(color = c.separator, modifier = Modifier.padding(vertical = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.line_spacing), color = c.text, modifier = Modifier.weight(1f))
                    listOf(1.25f to "1.25", 1.45f to "1.45", 1.7f to "1.7").forEach { (v, l) -> SButton(l, { Prefs.readLineSpacing = v; Prefs.saveReader() }, selected = Prefs.readLineSpacing == v); Spacer(Modifier.width(4.dp)) }
                }
                HorizontalDivider(color = c.separator, modifier = Modifier.padding(vertical = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.margins), color = c.text, modifier = Modifier.weight(1f))
                    listOf(12f to "S", 20f to "M", 32f to "L").forEach { (v, l) -> SButton(l, { Prefs.readMargin = v; Prefs.saveReader() }, selected = Prefs.readMargin == v); Spacer(Modifier.width(4.dp)) }
                }
                HorizontalDivider(color = c.separator, modifier = Modifier.padding(vertical = 6.dp))
                Text(stringResource(R.string.speech_rate, "%.1f".format(rate)), color = c.text)
                androidx.compose.material3.Slider(rate, { rate = it }, valueRange = 0.5f..2f, colors = sliderColors())
            }
        }
    }
}
