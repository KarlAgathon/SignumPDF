package io.github.karlagathon.signumpdf.ui.read

import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChromeReaderMode
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.only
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
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.AnnotatedString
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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VisibilityOff

/** Reflowed reading view. Appearance only — the PDF itself is never changed by Smart Read. */
@Composable
fun SmartReadScreen(sessionId: String, autoPlay: Boolean = false) {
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
    var collapsed by remember { mutableStateOf(setOf<Int>()) }
    var sectionMenu by remember { mutableStateOf(false) }
    val posKey = s.name.hashCode().toString() + "_" + s.geoms.size

    LaunchedEffect(s.current.rev) {
        blocks = runCatching {
            withContext(Dispatchers.IO) {
                val dir = java.io.File(ctx.cacheDir, "smartread/" + Integer.toHexString((s.current.rev.absolutePath + s.current.rev.length()).hashCode()))
                Reflow.extract(s.current.rev, null, dir) { p, n -> progress = p.toFloat() / n }
            }
        }.getOrElse { App.fail(it); emptyList() }
        val pos = Prefs.readingPosition(posKey)
        if (pos > 0 && pos < (blocks?.size ?: 0)) list.scrollToItem(pos)
    }
    LaunchedEffect(list) { snapshotFlow { list.firstVisibleItemIndex }.collect { if (blocks != null) Prefs.setReadingPosition(posKey, it) } }

    // ------- text to speech (installed Android voices; nothing is sent anywhere by this app)
    var shownNow by remember { mutableStateOf(listOf<Int>()) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) { onDispose { tts?.stop(); tts?.shutdown() } }
    // 1.5.1 (owner 21.12.2026): Back always leaves Smart Read — first it stops the voice, then it closes, never a choice
    androidx.activity.compose.BackHandler {
        if (speaking) { tts?.stop(); speaking = false } else leaveTo151(s.id, StartAction.NONE)
    }
    fun speakFrom(i: Int) {
        val b = blocks ?: return
        val order = shownNow.filter { it >= i }
        val idx = order.firstOrNull { b[it].text.isNotBlank() && b[it].type != BlockType.NO_TEXT && b[it].type != BlockType.IMAGE } ?: run { speaking = false; return }
        ttsIndex = idx
        tts?.setSpeechRate(rate)
        tts?.speak(b[idx].text.replace('\t', ' '), TextToSpeech.QUEUE_FLUSH, null, "b$idx")
        val pos = shownNow.indexOf(idx)
        if (pos >= 0) scope.launch { list.animateScrollToItem(pos) }
    }
    fun firstShown() = shownNow.getOrElse(list.firstVisibleItemIndex) { 0 }
    fun toggleSpeech() {
        if (speaking) { tts?.stop(); speaking = false; return }
        val existing = tts
        if (existing == null) {
            var engine: TextToSpeech? = null
            engine = TextToSpeech(ctx) { status ->
                if (status != TextToSpeech.SUCCESS) { App.toast(App.str(R.string.tts_unavailable)); return@TextToSpeech }
                // voice in the document's language (German, English or Bosnian/Croatian)
                val sample = blocks.orEmpty().take(40).joinToString(" ") { it.text }
                val docLoc = when (io.github.karlagathon.signumpdf.ai.Translate.guess(sample)) {
                    io.github.karlagathon.signumpdf.ai.Translate.Lang.DE -> Locale.GERMAN
                    io.github.karlagathon.signumpdf.ai.Translate.Lang.EN -> Locale.ENGLISH
                    else -> Locale("hr")
                }
                val r = engine?.setLanguage(docLoc).let { if (it == TextToSpeech.LANG_MISSING_DATA || it == TextToSpeech.LANG_NOT_SUPPORTED) engine?.setLanguage(Locale.getDefault()) else it }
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
                speakFrom(firstShown())
            }
        } else { speaking = true; speakFrom(firstShown()) }
    }

    var autoStarted by remember { mutableStateOf(false) }
    LaunchedEffect(blocks, shownNow.size) {
        if (autoPlay && !autoStarted && blocks != null && shownNow.isNotEmpty()) { autoStarted = true; toggleSpeech() }
    }

    val (bg, fg, fg2) = when (Prefs.readTheme) {
        ReadTheme.DARK -> Triple(Color(0xFF000000), Color(0xFFF2F2F2), Color(0xFF9A9A9A))
        ReadTheme.LIGHT -> Triple(Color(0xFFFFFFFF), Color(0xFF151515), Color(0xFF5F6B7A))
        ReadTheme.SEPIA -> Triple(Color(0xFFF4ECD8), Color(0xFF3B2F22), Color(0xFF7A6A55))
        ReadTheme.NIGHT -> Triple(Color(0xFF000000), Color(0xFFE2B36A), Color(0xFF8C6D3F))
    }
    val family = when (Prefs.readFont) { "SANS" -> androidx.compose.ui.text.font.FontFamily.SansSerif
        "MONO" -> androidx.compose.ui.text.font.FontFamily.Monospace; else -> androidx.compose.ui.text.font.FontFamily.Serif }
    // 1.4.0 item 20 (owner: "the top bar must hide so the user can just read"): bars hide while scrolling down,
    // a tap in the middle of the text brings them back
    var bars by remember { mutableStateOf(true) }
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(Prefs.readKeepOn) { view.keepScreenOn = Prefs.readKeepOn; onDispose { view.keepScreenOn = false } }
    LaunchedEffect(list) {
        var last = 0L
        snapshotFlow { list.firstVisibleItemIndex.toLong() * 100_000 + list.firstVisibleItemScrollOffset }.collect { now ->
            if (false && now > last + 400) bars = false   // 16.12.2026: only a tap shows / hides the commands
            last = now
        }
    }

    fun toPage(p: Int) {
        s.lastPage = p
        val below = App.stack.getOrNull(App.stack.size - 2)
        if (below is Screen.Workspace && below.sessionId == s.id) App.back() else App.replace(Screen.Workspace(s.id, WsMode.VIEW))
    }

    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    Box(Modifier.fillMaxSize().background(bg)) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal))) {
        val bl0 = blocks.orEmpty()
        val atPct = if (bl0.isEmpty()) 0f else ((shownNow.getOrElse(list.firstVisibleItemIndex) { 0 } + 1).toFloat() / bl0.size).coerceIn(0f, 1f)
        androidx.compose.material3.LinearProgressIndicator(progress = { atPct }, color = io.github.karlagathon.signumpdf.ui.components.V2.Gold,
            trackColor = Color.Transparent, modifier = Modifier.fillMaxWidth().height(3.dp))
        // mockup "SIGNUM Pametno citanje": document name, chapter · page, switch Pametno čitanje / Original with icons
        if (bars) Row(Modifier.fillMaxWidth().background(c.background).windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { toPage(s.lastPage) }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = io.github.karlagathon.signumpdf.ui.components.V2.Gold) }
            val bl = blocks.orEmpty()
            val at = firstShown()
            val chapter = (at downTo 0).firstOrNull { bl.getOrNull(it)?.type == BlockType.HEADING && (bl[it].level <= 2) }?.let { bl[it].text.take(40) }
            val pages = (bl.maxOfOrNull { it.page } ?: 0) + 1
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(s.name.removeSuffix(".pdf"), color = c.text, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(listOfNotNull(chapter, stringResource(R.string.sr_page_of, (bl.getOrNull(at)?.page ?: 0) + 1, pages)).joinToString(" · "),
                    color = c.text2, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Row(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(c.surface2).padding(3.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(11.dp)).background(io.github.karlagathon.signumpdf.ui.components.V2.Gold).padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.ChromeReaderMode, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.t_smart_read), color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        modifier = Modifier.padding(start = 5.dp))
                }
                Row(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(11.dp))
                    .clickable { toPage(firstShown().let { blocks?.getOrNull(it)?.page } ?: s.lastPage) }.padding(horizontal = 10.dp, vertical = 7.dp).testTag("sr_original"),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.PictureAsPdf, null, tint = c.text2, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.sr_original), color = c.text, fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(start = 5.dp))
                }
            }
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
            val shown = if (query.isBlank()) b.indices.filter { isVisible(b, collapsed, it) } else b.indices.filter { b[it].text.contains(query, true) }
            shownNow = shown
            val percent = if (b.isEmpty()) 0 else ((shown.getOrElse(list.firstVisibleItemIndex) { 0 } + 1) * 100 / b.size).coerceAtMost(100)
            if (bars || query.isNotBlank()) Text(stringResource(R.string.read_progress, percent) + if (query.isNotBlank()) " · " + stringResource(R.string.hits_n, shown.size) else "",
                color = fg2, fontSize = 12.sp, modifier = Modifier.padding(horizontal = Prefs.readMargin.dp, vertical = 4.dp))
            val dark = Prefs.readTheme == ReadTheme.DARK
            androidx.compose.material3.ProvideTextStyle(androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = family)) {
            SelectionContainer(Modifier.weight(1f).pointerInput(Unit) {
                // a short tap in the middle third toggles the bars; observed only (selection keeps working)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    val up = waitForUpOrCancellation(pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    // owner 16.12.2026: one tap anywhere shows the commands, the next tap hides them
                    if (up != null && up.uptimeMillis - down.uptimeMillis < 300 && (up.position - down.position).getDistance() < 24f) {
                        bars = !bars; if (!bars) panel = false
                    }
                }
            }) {
                LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Prefs.readMargin.dp, vertical = 8.dp)) {
                    itemsIndexed(shown, key = { _, idx -> idx }) { i, idx ->
                        val blk = b[idx]
                        val prev = shown.getOrNull(i - 1)?.let { b[it] }
                        if (prev == null || prev.page != blk.page) {
                            Text(
                                stringResource(R.string.page_link, blk.page + 1), color = fg2.copy(alpha = 0.7f), fontSize = 11.sp,
                                modifier = Modifier.clickable { toPage(blk.page) }.padding(top = 12.dp, bottom = 4.dp),
                            )
                        }
                        val size = Prefs.readFontSize
                        val lh = (size * Prefs.readLineSpacing).sp
                        val isTts = ttsIndex == idx && speaking
                        when (blk.type) {
                            BlockType.HEADING -> {
                                val f = when (blk.level) { 1 -> 1.55f; 2 -> 1.3f; else -> 1.12f }
                                val section = blk.level <= 2
                                val open = idx !in collapsed
                                Row(
                                    Modifier.fillMaxWidth()
                                        .then(if (section && query.isBlank()) Modifier.clickable { collapsed = if (open) collapsed + idx else collapsed - idx } else Modifier)
                                        .padding(top = (if (blk.level == 1) 18 else 12).dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        styled(blk, fg, dark, query, fg2, headingColor = true), color = fg, fontSize = (size * f).sp, lineHeight = (size * f * 1.25f).sp,
                                        fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                                    )
                                    if (section && query.isBlank()) Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = fg2, modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                            BlockType.TOC_ENTRY -> Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Bottom,
                            ) {
                                val parts = blk.text.split('\t')
                                Text(parts[0], color = fg, fontSize = size.sp, lineHeight = lh, modifier = Modifier.weight(1f))
                                Text(parts.getOrElse(1) { "" }, color = fg2, fontSize = size.sp, modifier = Modifier.padding(start = 12.dp))
                            }
                            BlockType.IMAGE -> ReadImage(blk)
                            BlockType.NO_TEXT -> Panel(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                Text(stringResource(R.string.page_no_text, blk.page + 1), color = c.text2)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                                    SButton(stringResource(R.string.view_page), { toPage(blk.page) })
                                    // 1.5.1: never a second workspace on top of the first (its exit asked to choose); while
                                    // OCR already runs, no second OCR — the text appears here by itself when it is done
                                    if (App.background != null) Text(stringResource(R.string.ocr_running), color = c.text2,
                                        modifier = Modifier.align(Alignment.CenterVertically).testTag("smartread_ocr_running151"))
                                    else SButton(stringResource(R.string.t_ocr), { leaveTo151(s.id, StartAction.OCR) })
                                }
                            }
                            else -> {
                                val bulletPad = if (blk.type == BlockType.LIST_ITEM) 14.dp else 0.dp
                                val bs = (blk.scale.coerceIn(0.8f, 1.15f))
                                Text(
                                    styled(blk, fg, dark, query, fg2), color = fg, fontSize = (size * bs).sp, lineHeight = lh,
                                    modifier = Modifier.fillMaxWidth().then(if (isTts) Modifier.background(fg2.copy(alpha = 0.18f)) else Modifier)
                                        .padding(start = bulletPad, bottom = (size * 0.8f).dp),
                                )
                                if (blk.uncertain) Text(stringResource(R.string.layout_uncertain), color = fg2, fontSize = 11.sp, modifier = Modifier.clickable { toPage(blk.page) }.padding(bottom = 8.dp))
                            }
                        }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
            }
        }
        if (panel && bars && !landscape) ReadLook(rate, { rate = it }) { panel = false }
        if (bars) Column(Modifier.fillMaxWidth().background(c.background).windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 10.dp, vertical = 6.dp)) {
            val bl = blocks.orEmpty()
            val pages = (bl.maxOfOrNull { it.page } ?: 0) + 1
            val pageNow = bl.getOrNull(firstShown())?.page ?: 0
            if (pages > 1) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.sr_page_of, pageNow + 1, pages), color = c.text2, fontSize = 12.sp, modifier = Modifier.width(96.dp))
                androidx.compose.material3.Slider(pageNow.toFloat(), { v ->
                    val target = v.toInt(); val pos = shownNow.indexOfFirst { bl[it].page >= target }
                    if (pos >= 0) scope.launch { list.scrollToItem(pos) }
                }, valueRange = 0f..(pages - 1).toFloat(), colors = sliderColors(), modifier = Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).then(if (landscape) Modifier.height(58.dp) else Modifier), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.width(80.dp)) {
                    io.github.karlagathon.signumpdf.ui.components.V2Action(Icons.AutoMirrored.Outlined.List, stringResource(R.string.sections),
                        io.github.karlagathon.signumpdf.ui.components.V2.Gold, Modifier.fillMaxWidth()) { sectionMenu = true }
                val bl = blocks.orEmpty()
                DropdownMenu(sectionMenu, { sectionMenu = false }, modifier = Modifier.background(c.surface)) {
                    DropdownMenuItem({ Text(stringResource(R.string.expand_all), color = c.text) }, { collapsed = emptySet(); sectionMenu = false })
                    DropdownMenuItem({ Text(stringResource(R.string.collapse_all), color = c.text) }, {
                        collapsed = bl.indices.filter { bl[it].type == BlockType.HEADING && bl[it].level <= 2 }.toSet(); sectionMenu = false
                    })
                    HorizontalDivider(color = c.separator)
                    bl.forEachIndexed { i, h ->
                        if (h.type == BlockType.HEADING && h.level <= 2) DropdownMenuItem(
                            { Text(h.text.take(70), color = c.text, fontWeight = if (h.level == 1) FontWeight.SemiBold else FontWeight.Normal, maxLines = 2) },
                            {
                                sectionMenu = false; query = ""
                                collapsed = collapsed - i - sectionParents(bl, i)
                                scope.launch { kotlinx.coroutines.delay(60); visibleIndex(bl, collapsed, i)?.let { list.animateScrollToItem(it) } }
                            },
                            modifier = Modifier.padding(start = if (h.level == 2) 14.dp else 0.dp),
                        )
                    }
                }
                }
                io.github.karlagathon.signumpdf.ui.components.V2Action(Icons.Outlined.Search, stringResource(R.string.search),
                    io.github.karlagathon.signumpdf.ui.components.V2.Gold, Modifier.width(80.dp)) { searching = !searching }
                io.github.karlagathon.signumpdf.ui.components.V2Action(if (speaking) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, stringResource(R.string.read_aloud),
                    io.github.karlagathon.signumpdf.ui.components.V2.Gold, Modifier.width(80.dp)) { toggleSpeech() }
                io.github.karlagathon.signumpdf.ui.components.V2Action(Icons.Outlined.Translate, stringResource(R.string.translate),
                    io.github.karlagathon.signumpdf.ui.components.V2.Gold, Modifier.width(80.dp)) { App.replace(Screen.Workspace(s.id, WsMode.VIEW, StartAction.TRANSLATE)) }
                io.github.karlagathon.signumpdf.ui.components.V2Action(Icons.Outlined.FormatSize, stringResource(R.string.sr_look),
                    io.github.karlagathon.signumpdf.ui.components.V2.Gold, Modifier.width(80.dp)) { panel = !panel }
                io.github.karlagathon.signumpdf.ui.components.V2Action(Icons.Outlined.Fullscreen, stringResource(R.string.sr_hide),
                    io.github.karlagathon.signumpdf.ui.components.V2.Gold, Modifier.width(80.dp)) { bars = false; panel = false }
            }
        }
    }
    if (panel && bars && landscape) Box(Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.5f)
        .windowInsetsPadding(WindowInsets.navigationBars.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal))) {
        ReadLook(rate, { rate = it }) { panel = false }
    }
    // first few times: how to call the menu
    var tapHint by remember { mutableStateOf(Prefs.showHint("sr_tap")) }
    LaunchedEffect(Unit) { if (tapHint) Prefs.bumpHint("sr_tap") }
    LaunchedEffect(bars) { if (!bars && tapHint) { kotlinx.coroutines.delay(4000); tapHint = false } }
    if (tapHint && !bars) Row(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 24.dp)
        .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).background(Color(0xFF2A2A2D))
        .border(1.dp, io.github.karlagathon.signumpdf.ui.components.V2.Gold, androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
        .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.TouchApp, null, tint = io.github.karlagathon.signumpdf.ui.components.V2.Gold, modifier = Modifier.size(22.dp))
        Text(stringResource(R.string.sr_tap_hint), color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(start = 10.dp))
    }
    // commands hidden: a small gold handle at the top right calls them back (a tap on the text does the same)
    if (!bars) Box(Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.statusBars)
        .windowInsetsPadding(WindowInsets.navigationBars.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal))
        .padding(10.dp).size(44.dp).clip(androidx.compose.foundation.shape.CircleShape)
        .background(c.surface.copy(alpha = .9f)).border(1.5.dp, io.github.karlagathon.signumpdf.ui.components.V2.Gold, androidx.compose.foundation.shape.CircleShape)
        .clickable { bars = true }.testTag("sr_menu_handle"), contentAlignment = Alignment.Center) {
        Icon(Icons.AutoMirrored.Outlined.List, stringResource(R.string.sections), tint = io.github.karlagathon.signumpdf.ui.components.V2.Gold)
    }
    }
}

/** Theme text for black (and white-on-colour) text; the PDF's own colour for coloured text, kept readable on dark paper. */
private fun readable(col: Int, fg: Color, dark: Boolean): Color {
    val c = Color(col)
    val l = c.luminance()
    return when {
        l < 0.06f || l > 0.85f -> fg
        dark && l < 0.3f -> lerp(c, Color.White, 0.45f)
        else -> c
    }
}

private fun styled(b: ReadBlock, fg: Color, dark: Boolean, query: String, mark: Color, headingColor: Boolean = false): AnnotatedString = buildAnnotatedString {
    if (b.type == BlockType.LIST_ITEM && !b.text.trimStart().startsWith("•") && !Regex("^(\\d{1,3}[.)]|[a-z][.)]|[-*\u25CF\u25AA\u25A0])\\s").containsMatchIn(b.text)) append("• ")
    val off = length
    append(b.text)
    for (sp in b.spans) {
        val e = sp.end.coerceAtMost(b.text.length); if (sp.start >= e) continue
        addStyle(SpanStyle(
            fontWeight = if (sp.bold) FontWeight.Bold else null,
            fontStyle = if (sp.italic) FontStyle.Italic else null,
            color = readable(sp.color, fg, dark).takeIf { it != fg || headingColor } ?: Color.Unspecified,
        ), off + sp.start, off + e)
    }
    if (query.isNotBlank()) {
        var k = 0
        while (true) {
            val f = b.text.indexOf(query, k, ignoreCase = true); if (f < 0) break
            addStyle(SpanStyle(background = mark.copy(alpha = 0.35f), fontWeight = FontWeight.SemiBold), off + f, off + f + query.length)
            k = f + query.length
        }
    }
}

/** The level-1 and level-2 section heads block [i] sits under (-1 = none). */
private fun parents(b: List<ReadBlock>, i: Int): Pair<Int, Int> {
    var p1 = -1; var p2 = -1
    for (k in 0 until i) {
        val h = b[k]
        if (h.type != BlockType.HEADING) continue
        if (h.level == 1) { p1 = k; p2 = -1 } else if (h.level == 2) p2 = k
    }
    return p1 to p2
}

private fun sectionParents(b: List<ReadBlock>, i: Int): Set<Int> = parents(b, i).toList().filter { it >= 0 }.toSet()

private fun isVisible(b: List<ReadBlock>, collapsed: Set<Int>, i: Int): Boolean {
    if (collapsed.isEmpty()) return true
    val h = b[i]
    val (p1, p2) = parents(b, i)
    return when {
        h.type == BlockType.HEADING && h.level == 1 -> true
        h.type == BlockType.HEADING && h.level == 2 -> p1 !in collapsed
        else -> p1 !in collapsed && p2 !in collapsed
    }
}

private fun visibleIndex(b: List<ReadBlock>, collapsed: Set<Int>, i: Int): Int? {
    var n = 0
    for (k in b.indices) { if (k == i) return n; if (isVisible(b, collapsed, k)) n++ }
    return null
}

@Composable
private fun ReadImage(b: ReadBlock) {
    val f = b.image ?: return
    var bmp by remember(f) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(f) {
        bmp = withContext(Dispatchers.IO) { runCatching { android.graphics.BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull() }
    }
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        val img = bmp
        if (img != null) Image(
            img, null, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth((b.widthFrac * 1.25f).coerceIn(0.12f, 1f)).aspectRatio(b.aspect),
        )
        else Spacer(Modifier.fillMaxWidth((b.widthFrac * 1.25f).coerceIn(0.12f, 1f)).aspectRatio(b.aspect))
    }
}

/** 1.4.0 item 20 (mockup "SIGNUM Pametno citanje", panel 3): Izgled — background, letter size, line spacing, font,
 *  keep the screen on, reading speed. All remembered. */
@Composable
private fun ReadLook(rate: Float, onRate: (Float) -> Unit, onClose: () -> Unit) {
    val c = LocalSignum.current
    val gold = io.github.karlagathon.signumpdf.ui.components.V2.Gold
    @Composable fun label(t: String) = Text(t.uppercase(), color = gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp,
        modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
    Panel(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp).heightIn(max = 520.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.FormatSize, null, tint = gold, modifier = Modifier.size(22.dp))
            Text(stringResource(R.string.sr_look), color = c.text, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text2) }
        }
        label(stringResource(R.string.sr_background))
        val sample = "Aa"
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(Triple(ReadTheme.LIGHT, R.string.theme_light, Color.White to Color(0xFF151515)),
                Triple(ReadTheme.SEPIA, R.string.sepia, Color(0xFFF4ECD8) to Color(0xFF3B2F22)),
                Triple(ReadTheme.DARK, R.string.theme_dark, Color(0xFF26262A) to Color(0xFFF2F2F2)),
                Triple(ReadTheme.NIGHT, R.string.sr_night, Color.Black to Color(0xFFE2B36A))).forEach { (t, l, cols) ->
                val on = Prefs.readTheme == t
                Column(Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(cols.first)
                    .border(if (on) 2.dp else 1.dp, if (on) gold else c.cardOutline, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                    .clickable { Prefs.readTheme = t; Prefs.saveReader() }.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(sample, color = cols.second, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(l), color = cols.second, fontSize = 11.5.sp, maxLines = 1)
                }
            }
        }
        label(stringResource(R.string.text_size))
        Row(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(c.surface2).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.TextFields, null, tint = c.text2, modifier = Modifier.size(14.dp))
            androidx.compose.material3.Slider(Prefs.readFontSize, { Prefs.readFontSize = it; Prefs.saveReader() }, valueRange = 12f..36f,
                colors = sliderColors(), modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
            Icon(Icons.Outlined.TextFields, null, tint = c.text, modifier = Modifier.size(26.dp))
        }
        label(stringResource(R.string.sr_spacing_font))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1.25f to R.string.sr_tight, 1.45f to R.string.sr_medium, 1.7f to R.string.sr_wide).forEach { (v, l) ->
                io.github.karlagathon.signumpdf.ui.components.V2Tile(stringResource(l), null, Prefs.readLineSpacing == v, Modifier.weight(1f)) {
                    Prefs.readLineSpacing = v; Prefs.saveReader() }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(Triple("SERIF", "Serif", androidx.compose.ui.text.font.FontFamily.Serif), Triple("SANS", "Sans", androidx.compose.ui.text.font.FontFamily.SansSerif),
                Triple("MONO", "Mono", androidx.compose.ui.text.font.FontFamily.Monospace)).forEach { (k, l, fam) ->
                val on = Prefs.readFont == k
                Box(Modifier.weight(1f).height(52.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(15.dp))
                    .background(if (on) gold.copy(alpha = .12f) else c.surface)
                    .border(1.5.dp, if (on) gold else c.cardOutline, androidx.compose.foundation.shape.RoundedCornerShape(15.dp))
                    .clickable { Prefs.readFont = k; Prefs.saveReader() }, contentAlignment = Alignment.Center) {
                    Text(l, color = if (on) gold else c.text, fontFamily = fam, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lightbulb, null, tint = gold, modifier = Modifier.size(20.dp))
            Box(Modifier.weight(1f).padding(start = 6.dp)) {
                io.github.karlagathon.signumpdf.ui.components.SwitchRow(stringResource(R.string.sr_keep_on), null, Prefs.readKeepOn) { Prefs.readKeepOn = it; Prefs.saveReader() }
            }
        }
        Text(stringResource(R.string.speech_rate, "%.1f".format(rate)), color = c.text2, fontSize = 13.sp)
        androidx.compose.material3.Slider(rate, onRate, valueRange = 0.5f..2f, colors = sliderColors())
    }
}


/** 1.5.1: leave Smart Read to the document underneath (or open it when Smart Read was the first screen). */
internal fun leaveTo151(sessionId: String, action: StartAction) {
    val below = App.stack.getOrNull(App.stack.size - 2)
    if (below is Screen.Workspace && below.sessionId == sessionId) {
        App.back()
        if (action != StartAction.NONE) App.replace(below.copy(action = action))
    } else App.replace(Screen.Workspace(sessionId, WsMode.VIEW, action))
}
