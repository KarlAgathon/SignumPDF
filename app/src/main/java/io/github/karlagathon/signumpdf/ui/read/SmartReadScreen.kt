package io.github.karlagathon.signumpdf.ui.read

import kotlinx.coroutines.async
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Pageview
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import io.github.karlagathon.signumpdf.data.DocumentAccess
import io.github.karlagathon.signumpdf.pdf.AnnotHit
import io.github.karlagathon.signumpdf.pdf.CharBox
import io.github.karlagathon.signumpdf.pdf.MarkupType
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.read.Match154
import io.github.karlagathon.signumpdf.ui.components.Icons153
import io.github.karlagathon.signumpdf.ui.components.MarkBar154
import io.github.karlagathon.signumpdf.ui.components.MarkBarState154
import io.github.karlagathon.signumpdf.ui.components.MarkExtra154
import io.github.karlagathon.signumpdf.ui.components.MarkTool154
import io.github.karlagathon.signumpdf.ui.components.MarkStyle156
import io.github.karlagathon.signumpdf.ui.components.MarkStyles156
import io.github.karlagathon.signumpdf.ui.components.SearchBar156
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.draw.drawWithContent
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.champagne
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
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
import androidx.compose.material.icons.outlined.Translate

/** a place in the shown text: block and character */
private data class Spot154(val block: Int, val at: Int) : Comparable<Spot154> {
    override fun compareTo(other: Spot154): Int = compareValuesBy(this, other, { it.block }, { it.at })
}

/** chosen text, both ends included */
private data class Chosen154(val a: Spot154, val b: Spot154) {
    val from: Spot154 get() = minOf(a, b)
    val to: Spot154 get() = maxOf(a, b)
    fun inBlock(i: Int, length: Int): IntRange? = if (length == 0 || i < from.block || i > to.block) null
        else ((if (i == from.block) from.at else 0)..(if (i == to.block) to.at else length - 1)).takeIf { it.first <= it.last }
}

/** a mark as it is drawn in the text; [hit] = null while it is still being written into the PDF */
private class Mark154(val block: Int, val range: IntRange, val type: MarkupType, val argb: Int, val page: Int, val hit: AnnotHit?, val width: Float = 1f, val opacity: Float = .5f)

/** where a block is on the screen right now */
private class Placed154 { var layout: TextLayoutResult? = null; var at: LayoutCoordinates? = null; var lead = 0 }

/**
 * Reflowed reading view. The text itself is never changed here; marks (highlight, underline, strikethrough, note) are
 * written into the real page, so they are there in the document and in My notes too.
 */
@Composable
fun SmartReadScreen(sessionId: String, autoPlay: Boolean = false) {
    val s = Sessions.get(sessionId)
    if (s == null) { LaunchedEffect(Unit) { App.back() }; return }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var blocks by remember { mutableStateOf<List<ReadBlock>?>(null) }
    var done by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var left by remember { mutableStateOf<Int?>(null) }
    var ringOn by remember { mutableStateOf(false) }
    var readyNow by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    // 1.5.6: search jumps from place to place, the text stays whole
    var searchAt by remember { mutableIntStateOf(0) }
    var searchFrom by remember { mutableIntStateOf(0) }
    var searchLook by remember { mutableStateOf(io.github.karlagathon.signumpdf.pdf.SearchOptions()) }
    var searchList by remember { mutableStateOf(false) }
    var searchJump by remember { mutableIntStateOf(0) }
    var outline by remember { mutableStateOf<List<io.github.karlagathon.signumpdf.ui.components.Chapter156>>(emptyList()) }
    // the look of a tapped mark while it is being changed
    var restyle by remember { mutableStateOf<MarkStyle156?>(null) }
    var speaking by remember { mutableStateOf(false) }
    var rate by remember { mutableFloatStateOf(1f) }
    var ttsIndex by remember { mutableIntStateOf(-1) }
    val list = rememberLazyListState()
    var collapsed by remember { mutableStateOf(setOf<Int>()) }
    val posKey = s.name.hashCode().toString() + "_" + s.geoms.size
    // what is open around the text
    var dots by rememberSaveable { mutableStateOf(true) }
    var options by remember { mutableStateOf(false) }
    var contents by remember { mutableStateOf(false) }
    var goTo by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf(false) }
    // marking
    var chosen by remember { mutableStateOf<Chosen154?>(null) }
    var choosing by remember { mutableStateOf(false) }
    var tool by remember { mutableStateOf<MarkTool154?>(null) }
    var marking by remember { mutableStateOf(false) }
    var marks by remember { mutableStateOf<List<Mark154>>(emptyList()) }
    var waiting by remember { mutableStateOf<List<Mark154>>(emptyList()) }
    var openMark by remember { mutableStateOf<Mark154?>(null) }
    var noteFor by remember { mutableStateOf<Chosen154?>(null) }
    val bar = remember { MarkBarState154() }
    val placed = remember { HashMap<Int, Placed154>() }
    val pageChars = remember { HashMap<Int, List<CharBox>>() }
    val maps = remember { HashMap<Int, IntArray>() }
    val writing = remember { java.util.concurrent.atomic.AtomicInteger() }
    val lock = remember { Mutex() }
    val ours = remember { HashSet<String>() }
    var root by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val mayMark = s.info?.canAnnotate == true

    suspend fun charsOf(page: Int): List<CharBox> = pageChars[page] ?: withContext(Dispatchers.IO) {
        runCatching { PdfEngine.scanPage(s.current.rev, page).chars }.getOrDefault(emptyList()) }.also { pageChars[page] = it }
    suspend fun mapOf(block: Int, b: ReadBlock): IntArray = maps[block] ?: charsOf(b.page).let { ch ->
        withContext(Dispatchers.Default) { Match154.align(b.text, ch, b.y) } }.also { maps[block] = it }
    suspend fun loadMarks() {
        val b = blocks ?: return
        val found = withContext(Dispatchers.IO) { runCatching { PdfTools.annotationIndex(s.current.rev) }.getOrDefault(emptyList()) }.filter { it.second.lines.isNotEmpty() }
        val byPage = found.groupBy({ it.first }, { it.second })
        val out = ArrayList<Mark154>()
        b.forEachIndexed { i, blk ->
            val hits = byPage[blk.page] ?: return@forEachIndexed
            if (blk.text.isBlank()) return@forEachIndexed
            val map = mapOf(i, blk); val ch = charsOf(blk.page)
            for (h in hits) Match154.ranges(blk.text, map, h.lines, ch).forEach { rg ->
                val type = when (h.subtype) { "Underline", "Squiggly" -> MarkupType.UNDERLINE; "StrikeOut" -> MarkupType.STRIKEOUT; else -> MarkupType.HIGHLIGHT }
                out += Mark154(i, rg, type, h.argb ?: 0xFFFFEB3B.toInt(), blk.page, h, h.width, h.opacity ?: if (type == MarkupType.HIGHLIGHT) .5f else 1f)
            }
        }
        marks = out
    }

    LaunchedEffect(s.current.rev) {
        // our own mark was written: the words are the same, only the marks are read again
        if ((writing.get() > 0 || s.current.rev.name in ours) && blocks != null) return@LaunchedEffect
        val began = android.os.SystemClock.elapsedRealtime()
        blocks = null; pageChars.clear(); maps.clear(); done = 0; total = 0; left = null; readyNow = false; ringOn = false
        chosen = null; marks = emptyList(); openMark = null
        // a short document opens without the ring flashing by
        val ring = launch { kotlinx.coroutines.delay(500); ringOn = true }
        val job = coroutineContext
        val fresh = try {
            withContext(Dispatchers.IO) {
                val dir = java.io.File(ctx.cacheDir, "smartread/" + Integer.toHexString((s.current.rev.absolutePath + s.current.rev.length()).hashCode()))
                Reflow.extract(s.current.rev, null, dir, clean = true) { p, n ->
                    job.ensureActive()
                    done = p; total = n; left = Match154.left(p, n, android.os.SystemClock.elapsedRealtime() - began)
                }
            }
        } catch (stop: kotlinx.coroutines.CancellationException) { throw stop }
        catch (failure: Exception) { App.fail(failure); emptyList() }
        ring.cancel()
        if (ringOn) { readyNow = true; kotlinx.coroutines.delay(450) }
        blocks = fresh
        // the text opens on the page the document is on; the exact place is kept when it belongs to that page
        val kept = Prefs.readingPosition(posKey)
        val pos = if (fresh.getOrNull(kept)?.page.let { it == s.lastPage || it == s.lastPage + 1 }) kept else fresh.indexOfFirst { it.page >= s.lastPage }
        if (pos > 0 && pos < fresh.size) list.scrollToItem(pos)
        loadMarks()
    }
    LaunchedEffect(s.id) { outline = withContext(Dispatchers.IO) { runCatching { io.github.karlagathon.signumpdf.ui.components.Chapters156.of(PdfTools.outline(s.current.rev)) }.getOrDefault(emptyList()) } }
    LaunchedEffect(list) { snapshotFlow { list.firstVisibleItemIndex }.collect { if (blocks != null) Prefs.setReadingPosition(posKey, it) } }

    // ------- text to speech (installed Android voices; nothing is sent anywhere by this app)
    var shownNow by remember { mutableStateOf(listOf<Int>()) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) { onDispose { tts?.stop(); tts?.shutdown() } }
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
    val darkPaper = Prefs.readTheme == ReadTheme.DARK || Prefs.readTheme == ReadTheme.NIGHT
    val family = when (Prefs.readFont) { "SANS" -> androidx.compose.ui.text.font.FontFamily.SansSerif
        "MONO" -> androidx.compose.ui.text.font.FontFamily.Monospace; else -> androidx.compose.ui.text.font.FontFamily.Serif }
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(Prefs.readKeepOn) { view.keepScreenOn = Prefs.readKeepOn; onDispose { view.keepScreenOn = false } }
    // the whole screen: no clock, battery or phone buttons while Smart Read is open (a swipe from the edge shows them)
    val window = App.activity?.window
    DisposableEffect(window) {
        val ctl = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView) }
        ctl?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        // the paper goes up to the edge beside the camera too; the text itself keeps away from the camera (see [cut])
        val before = window?.attributes?.let { if (android.os.Build.VERSION.SDK_INT >= 28) it.layoutInDisplayCutoutMode else 0 } ?: 0
        fun edge(mode: Int) { if (android.os.Build.VERSION.SDK_INT >= 28) window?.let { w -> w.attributes = w.attributes.also { it.layoutInDisplayCutoutMode = mode } } }
        edge(android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES)
        onDispose { edge(before); ctl?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
    }

    fun toPage(p: Int, action: StartAction = StartAction.NONE) {
        // page 1 counts too: without the stored place the document would open at an older one
        s.lastPage = p; s.sourceUri?.let { Prefs.setPagePosition(it.toString(), p) }; leaveTo151(s.id, action)
    }
    fun pageNow(): Int = blocks?.getOrNull(firstShown())?.page ?: 0
    /** shows block [i]; folded sections above it open */
    fun showBlock(i: Int, then: suspend () -> Unit = {}) {
        val b = blocks ?: return
        if (i !in b.indices) return
        val open = collapsed - i - sectionParents(b, i)
        collapsed = open
        scope.launch { androidx.compose.runtime.withFrameNanos { }; visibleIndex(b, open, i)?.let { list.scrollToItem(it) }; then() }
    }
    fun jump(page: Int) { val b = blocks ?: return; showBlock(b.indexOfFirst { it.page >= page }.let { if (it < 0) b.lastIndex else it }) }
    fun closeMarking() { marking = false; tool = null; chosen = null; bar.styling = 0 }
    fun openSearch() { searchFrom = firstShown(); searching = true }
    fun closeSearch() { searching = false; searchList = false; query = "" }

    /** writes the marks into the real pages; the text shows them at once */
    fun write(c: Chosen154, t: MarkTool154, comment: String?) {
        val b = blocks ?: return
        val look = MarkStyles156.of(t.type); val color = look.argb
        val parts = (c.from.block..c.to.block).filter { it in shownNow && b[it].type != BlockType.IMAGE && b[it].type != BlockType.NO_TEXT }
            .mapNotNull { i -> c.inBlock(i, b[i].text.length)?.takeIf { rg -> b[i].text.substring(rg.first, rg.last + 1).isNotBlank() }?.let { i to it } }
        if (parts.isEmpty()) return
        val batch = parts.map { (i, rg) -> Mark154(i, rg, t.type, color, b[i].page, null, look.width, look.opacity) }
        waiting = waiting + batch
        // the app's own scope: leaving Smart Read right after a mark must not lose it
        App.scope.launch {
            lock.withLock {
                writing.incrementAndGet()
                try {
                    val lines = LinkedHashMap<Int, MutableList<RectF2>>()
                    var lost = false
                    for ((i, rg) in parts) {
                        val found = Match154.lines(b[i].text, mapOf(i, b[i]), rg.first, rg.last + 1, charsOf(b[i].page))
                        if (found == null) lost = true else lines.getOrPut(b[i].page) { ArrayList() } += found
                    }
                    // never a mark in the wrong place: when the words are not found for sure, nothing is written
                    if (lost || lines.isEmpty()) App.toastAction(App.str(R.string.d154_not_found), App.str(R.string.sr_original)) { toPage(b[parts.first().first].page) }
                    else {
                        s.commitNative(access = DocumentAccess.ANNOTATE) { src, out ->
                            var cur = src
                            lines.entries.forEachIndexed { k, (page, rects) ->
                                val next = if (k == lines.size - 1) out else java.io.File(out.parentFile, out.nameWithoutExtension + "_m$k.pdf")
                                PdfTools.addMarkup(cur, next, page, rects, t.type, color, if (k == 0) comment else null, width = look.width, opacity = look.opacity)
                                if (cur != src) cur.delete()
                                cur = next
                            }
                        }
                        ours += s.current.rev.name
                        loadMarks()
                    }
                } catch (stop: kotlinx.coroutines.CancellationException) { throw stop }
                catch (failure: Exception) { App.fail(failure) }
                finally { waiting = waiting - batch.toSet(); writing.decrementAndGet() }
            }
        }
    }
    fun removeMark(m: Mark154) {
        val hit = m.hit ?: return
        openMark = null
        App.scope.launch {
            lock.withLock {
                writing.incrementAndGet()
                try {
                    s.commitNative(access = DocumentAccess.ANNOTATE) { a, o ->
                        check(PdfTools.annotations(a, m.page).any { it == hit }); PdfTools.deleteAnnotation(a, o, m.page, hit.index) }
                    ours += s.current.rev.name
                    loadMarks()
                } catch (stop: kotlinx.coroutines.CancellationException) { throw stop }
                catch (failure: Exception) { App.fail(failure) }
                finally { writing.decrementAndGet() }
            }
        }
    }
    /** the tapped mark gets the look that was chosen for it, in the real page */
    fun applyRestyle(m: Mark154) {
        val hit = m.hit; val look = restyle
        restyle = null; openMark = null
        if (hit == null || look == null || (look.argb == m.argb && look.width == m.width && look.opacity == m.opacity)) return
        App.scope.launch {
            lock.withLock {
                writing.incrementAndGet()
                try {
                    s.commitNative(access = DocumentAccess.ANNOTATE) { a, o ->
                        check(PdfTools.annotations(a, m.page).any { it == hit }); check(PdfTools.restyleMarkup(a, o, m.page, hit.index, look.argb, width = look.width, opacity = look.opacity)) }
                    ours += s.current.rev.name
                    loadMarks()
                } catch (stop: kotlinx.coroutines.CancellationException) { throw stop }
                catch (failure: Exception) { App.fail(failure) }
                finally { writing.decrementAndGet() }
            }
        }
    }
    fun use(t: MarkTool154) {
        val c = chosen
        if (!mayMark) { App.toast(App.str(R.string.restricted_text)); return }
        if (c != null) { tool = t; if (t == MarkTool154.NOTE) noteFor = c else { write(c, t, null); chosen = null } }
        else tool = if (tool == t) null else t
    }

    /** the character under a finger, in screen coordinates of the text area */
    fun spotAt(p: Offset): Spot154? {
        val r = root?.takeIf { it.isAttached } ?: return null
        val b = blocks ?: return null
        var best: Spot154? = null; var far = Float.MAX_VALUE
        for ((i, pl) in placed) {
            val at = pl.at?.takeIf { it.isAttached } ?: continue; val lay = pl.layout ?: continue
            val o = r.localPositionOf(at, Offset.Zero); val h = at.size.height
            val d = if (p.y < o.y) o.y - p.y else if (p.y > o.y + h) p.y - o.y - h else 0f
            if (d < far && b[i].text.isNotEmpty()) {
                far = d
                val raw = lay.getOffsetForPosition(Offset((p.x - o.x).coerceIn(0f, at.size.width.toFloat()), (p.y - o.y).coerceIn(0f, h.toFloat())))
                best = Spot154(i, (raw - pl.lead).coerceIn(0, b[i].text.lastIndex))
            }
        }
        return best.takeIf { far < 200f }
    }
    fun wordAt(sp: Spot154): Chosen154? = blocks?.getOrNull(sp.block)?.let { b -> Match154.word(b.text, sp.at).let { Chosen154(Spot154(sp.block, it.first), Spot154(sp.block, it.last)) } }
    /** from [first] to the finger, always whole words */
    fun grow(first: Chosen154, finger: Spot154): Chosen154 = (wordAt(finger) ?: Chosen154(finger, finger)).let { if (finger < first.from) it.from else it.to }.let { to -> if (to < first.from) Chosen154(to, first.to) else if (to > first.to) Chosen154(first.from, to) else first }
    fun finished() {
        choosing = false
        val c = chosen ?: return
        marking = true
        val t = tool ?: return
        if (t == MarkTool154.NOTE) noteFor = c else { write(c, t, null); chosen = null }
    }
    fun tapped(p: Offset) {
        if (chosen != null) { chosen = null; return }
        openMark?.let { m -> if (restyle != null) applyRestyle(m) else openMark = null; return }
        if (bar.styling != 0) { bar.styling = 0; return }
        if (options) { options = false; return }
        if (panel) { panel = false; return }
        val sp = spotAt(p)
        val pl = sp?.let { placed[it.block] }; val at = pl?.at?.takeIf { it.isAttached }; val r = root
        if (sp != null && at != null && r != null) {
            val o = r.localPositionOf(at, Offset.Zero)
            val inside = p.y >= o.y && p.y <= o.y + at.size.height
            val m = if (inside && tool == null) marks.lastOrNull { it.block == sp.block && sp.at in it.range } else null
            if (m != null) { openMark = m; return }
        }
        dots = !dots
    }
    val tapNow by rememberUpdatedState<(Offset) -> Unit> { tapped(it) }

    androidx.activity.compose.BackHandler {
        when {
            blocks == null -> leaveTo151(s.id, StartAction.NONE)
            options -> options = false
            panel -> panel = false
            restyle != null -> openMark?.let { applyRestyle(it) } ?: run { restyle = null }
            openMark != null -> openMark = null
            bar.styling != 0 -> bar.styling = 0
            chosen != null -> chosen = null
            marking -> closeMarking()
            searching -> closeSearch()
            // 1.5.1 (owner 21.12.2026): Back always leaves Smart Read — first it stops the voice, then it closes, never a choice
            speaking -> { tts?.stop(); speaking = false }
            else -> toPage(pageNow())
        }
    }

    val b = blocks
    if (b == null) {
        if (ringOn) Preparing154(s.name.removeSuffix(".pdf"), done, total, left, readyNow) { leaveTo151(s.id, StartAction.NONE) }
        else Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0D)))
        return
    }
    val cut = WindowInsets.displayCutout.asPaddingValues()
    val shown = remember(b, collapsed) { b.indices.filter { isVisible(b, collapsed, it) } }
    // every place of the searched word: block and first letter
    val places = remember(b, query, searchLook, searching) { if (!searching || query.isBlank()) emptyList() else b.flatMapIndexed { i, x ->
        if (x.type == BlockType.IMAGE || x.type == BlockType.NO_TEXT) emptyList() else searchLook.matches(x.text, query.trim()).map { i to it }.toList() } }
    LaunchedEffect(places) { if (places.isNotEmpty()) { searchAt = places.indexOfFirst { it.first >= searchFrom }.coerceAtLeast(0); searchJump++ } else searchAt = 0 }
    LaunchedEffect(searchJump) {
        val (i, r) = places.getOrNull(searchAt) ?: return@LaunchedEffect
        showBlock(i) {
            // a long paragraph: the line with the word stands in the upper third
            repeat(3) { androidx.compose.runtime.withFrameNanos { } }
            val pl = placed[i]; val at = pl?.at?.takeIf { it.isAttached }; val lay = pl?.layout; val r0 = root?.takeIf { it.isAttached }
            if (pl != null && at != null && lay != null && r0 != null) runCatching {
                val y = r0.localPositionOf(at, Offset(0f, lay.getBoundingBox((r.first + pl.lead).coerceIn(0, lay.layoutInput.text.length - 1)).top)).y
                list.scrollBy(y - r0.size.height * .3f) }
        }
    }
    shownNow = shown
    val first = shown.getOrElse(list.firstVisibleItemIndex) { 0 }
    val read = if (b.isEmpty()) 0f else if (list.firstVisibleItemIndex > 0 && !list.canScrollForward) 1f else ((first + 1).toFloat() / b.size).coerceIn(0f, 1f)
    val pages = (b.maxOfOrNull { it.page } ?: 0) + 1
    val follow = remember { object : NestedScrollConnection {
        // the marking bar goes along with the text and stops at the edges
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset { bar.follow(consumed.y); return Offset.Zero }
    } }
    // 1.5.6: a swipe to the side turns the page like in a book
    val turn = remember { Turn156() }
    val sheetLayer = androidx.compose.ui.graphics.rememberGraphicsLayer()
    val sheetPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG) }
    val still = rememberReducedMotion(panel)
    val density156 = androidx.compose.ui.platform.LocalDensity.current
    val pageTop by rememberUpdatedState(with(density156) { (16.dp + cut.calculateTopPadding() + if (searching) 64.dp else 0.dp).toPx() })
    val calm by rememberUpdatedState(still)
    val paperNow by rememberUpdatedState(bg)
    fun rows156(): List<Turn156.Row> {
        val r = root?.takeIf { it.isAttached } ?: return emptyList()
        val before = list.layoutInfo.beforeContentPadding
        return list.layoutInfo.visibleItemsInfo.flatMap { item ->
            val pl = (item.key as? Int)?.let { placed[it] }; val lay = pl?.layout; val at = pl?.at?.takeIf { it.isAttached }
            if (lay != null && at != null) { val y = r.localPositionOf(at, Offset.Zero).y; (0 until lay.lineCount).map { Turn156.Row(y + lay.getLineTop(it), y + lay.getLineBottom(it)) } }
            else { val y = (item.offset + before).toFloat(); listOf(Turn156.Row(y, y + item.size)) }
        }
    }
    // scrolling up or down shows the hidden line again
    LaunchedEffect(list) { snapshotFlow { list.isScrollInProgress }.collect { if (it && !turn.busy) turn.open() } }
    Box(Modifier.fillMaxSize().background(bg).onGloballyPositioned { root = it }) {
        androidx.compose.material3.ProvideTextStyle(androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = family)) {
        LazyColumn(state = list, modifier = Modifier.fillMaxSize().testTag("sr_text156").drawWithContent {
            sheetLayer.record { drawRect(paperNow); this@drawWithContent.drawContent()
                if (turn.roof > 0f) drawRect(paperNow, size = androidx.compose.ui.geometry.Size(size.width, turn.roof))
                if (!turn.cover.isNaN()) drawRect(paperNow, Offset(0f, turn.cover), androidx.compose.ui.geometry.Size(size.width, (size.height - turn.cover).coerceAtLeast(0f))) }
            drawLayer(sheetLayer)
        }.nestedScroll(follow).pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                // 0 = a tap, 1 = scrolling or something else, 2 = drawn along a line with a tool on; null = held still
                val kind = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.changes.count { it.pressed } > 1) return@withTimeoutOrNull 1
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull 1
                        if (!ch.pressed) return@withTimeoutOrNull 0
                        val d = ch.position - down.position
                        if (d.getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull if (tool != null && kotlin.math.abs(d.x) > kotlin.math.abs(d.y)) { ch.consume(); 2 } else if (tool == null && kotlin.math.abs(d.x) > kotlin.math.abs(d.y) * 1.5f) { ch.consume(); 3 } else 1
                    }
                    @Suppress("UNREACHABLE_CODE") 1
                }
                if (kind == 1) return@awaitEachGesture
                if (kind == 3) {
                    if (turn.busy) return@awaitEachGesture
                    openMark = null
                    var dx = 0f; val speed = androidx.compose.ui.input.pointer.util.VelocityTracker(); var up = false
                    val width = size.width.toFloat(); val start = currentEvent.changes.firstOrNull { it.id == down.id }?.position?.x ?: down.position.x
                    val way = if (start < down.position.x) -1 else 1
                    val opened = scope.async { turn.begin(way, list, sheetLayer, calm, pageTop, size.height - 20.dp.toPx(), ::rows156) { bar.follow(it) } }
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        ev.changes.forEach { it.consume() }
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        speed.addPosition(ch.uptimeMillis, ch.position)
                        dx = ch.position.x - start; turn.drag(dx, width)
                        if (!ch.pressed) { up = true; break }
                    }
                    val v = speed.calculateVelocity().x
                    val yes = up && dx * way > 0 && (kotlin.math.abs(dx) > width * .22f || v * way > 500.dp.toPx())
                    scope.launch { if (opened.await()) turn.end(yes, list) { bar.follow(it) } }
                    return@awaitEachGesture
                }
                if (kind == 0) { tapNow(down.position); return@awaitEachGesture }
                val start = spotAt(down.position)?.let { wordAt(it) } ?: return@awaitEachGesture
                options = false; openMark = null
                choosing = true; chosen = start
                if (kind == null) view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    ev.changes.forEach { it.consume() }
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) break
                    if ((ch.position - down.position).getDistance() > viewConfiguration.touchSlop) spotAt(ch.position)?.let { chosen = grow(start, it) }
                }
                finished()
            }
        }, contentPadding = PaddingValues(start = Prefs.readMargin.dp + cut.calculateStartPadding(LayoutDirection.Ltr), end = Prefs.readMargin.dp + cut.calculateEndPadding(LayoutDirection.Ltr),
            top = 16.dp + cut.calculateTopPadding() + if (searching) 64.dp else 0.dp, bottom = 96.dp)) {
            itemsIndexed(shown, key = { _, idx -> idx }) { i, idx ->
                val blk = b[idx]
                val prev = shown.getOrNull(i - 1)?.let { b[it] }
                if (prev == null || prev.page != blk.page) Text(stringResource(R.string.page_link, blk.page + 1), color = fg2.copy(alpha = 0.7f), fontSize = 11.sp,
                    modifier = Modifier.clickable { toPage(blk.page) }.padding(top = 12.dp, bottom = 4.dp))
                val size = Prefs.readFontSize
                val lh = (size * Prefs.readLineSpacing).sp
                val isTts = ttsIndex == idx && speaking
                val lead = leadOf(blk)
                val place = remember(idx) { Placed154() }
                DisposableEffect(idx) { placed[idx] = place; onDispose { if (placed[idx] === place) placed.remove(idx) } }
                place.lead = lead
                val here = remember(marks, waiting, idx) { (marks + waiting).filter { it.block == idx } }
                val pick = chosen?.inBlock(idx, blk.text.length)
                val follows = Modifier.onGloballyPositioned { place.at = it }
                val found = if (places.isEmpty()) emptyList() else places.filter { it.first == idx }.map { it.second }
                val nowAt = places.getOrNull(searchAt)?.takeIf { it.first == idx }?.second
                // a tapped mark shows its new look at once; chosen text shows the look that is being picked
                val seen = here.map { m -> val l = restyle; if (l != null && m.hit != null && m.hit == openMark?.hit) Mark154(m.block, m.range, m.type, l.argb, m.page, m.hit, l.width, l.opacity) else m } +
                    listOfNotNull(pick?.takeIf { bar.styling != 0 }?.let { val t = (tool ?: MarkTool154.HIGHLIGHT).type; val l = MarkStyles156.of(t); Mark154(idx, it, t, l.argb, blk.page, null, l.width, l.opacity) })
                fun look(heading: Boolean) = styled(blk, fg, darkPaper, found, nowAt, heading).let { base -> if (seen.isEmpty() && pick == null) base else marked154(base, lead, seen, pick.takeIf { bar.styling == 0 }, darkPaper) }
                val ruled = Modifier.drawWithContent { drawContent(); rules156(place, seen) }
                when (blk.type) {
                    BlockType.HEADING -> {
                        val f = when (blk.level) { 1 -> 1.55f; 2 -> 1.3f; else -> 1.12f }
                        val section = blk.level <= 2
                        val open = idx !in collapsed
                        Row(Modifier.fillMaxWidth().padding(top = (if (blk.level == 1) 18 else 12).dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            blk.icon?.let { Sign156(it, size * f * 1.25f) }
                            Text(look(true), color = fg, fontSize = (size * f).sp, lineHeight = (size * f * 1.25f).sp, fontWeight = FontWeight.Bold,
                                onTextLayout = { place.layout = it }, modifier = Modifier.weight(1f).then(follows).then(ruled))
                            // only the small arrow folds a section: a tap on the text is for the dots
                            if (section) Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, stringResource(if (open) R.string.collapse_all else R.string.expand_all),
                                tint = fg2.copy(alpha = .7f), modifier = Modifier.padding(start = 4.dp).size(40.dp).clip(CircleShape).clickable { collapsed = if (open) collapsed + idx else collapsed - idx }.padding(9.dp))
                        }
                    }
                    BlockType.TOC_ENTRY -> Row(Modifier.fillMaxWidth().then(if (nowAt != null) Modifier.background(Champagne.Soft.copy(alpha = .5f)) else Modifier).padding(vertical = 4.dp), verticalAlignment = Alignment.Bottom) {
                        val parts = blk.text.split('\t')
                        Text(parts[0], color = fg, fontSize = size.sp, lineHeight = lh, modifier = Modifier.weight(1f))
                        Text(parts.getOrElse(1) { "" }, color = fg2, fontSize = size.sp, modifier = Modifier.padding(start = 12.dp))
                    }
                    BlockType.IMAGE -> ReadImage(blk, fg2)
                    BlockType.NO_TEXT -> Panel(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        val c = LocalSignum.current
                        Text(stringResource(R.string.page_no_text, blk.page + 1), color = c.text2)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            SButton(stringResource(R.string.view_page), { toPage(blk.page) })
                            // 1.5.1: while OCR already runs, no second OCR — the text appears here by itself when it is done
                            if (App.background != null) Text(stringResource(R.string.ocr_running), color = c.text2, modifier = Modifier.align(Alignment.CenterVertically).testTag("smartread_ocr_running151"))
                            else SButton(stringResource(R.string.t_ocr), { leaveTo151(s.id, StartAction.OCR) })
                        }
                    }
                    else -> {
                        val bulletPad = if (blk.type == BlockType.LIST_ITEM) 14.dp else 0.dp
                        val bs = blk.scale.coerceIn(0.8f, 1.15f)
                        Row(Modifier.fillMaxWidth()) {
                        blk.icon?.let { Sign156(it, size * Prefs.readLineSpacing) }
                        Text(look(false), color = fg, fontSize = (size * bs).sp, lineHeight = lh, onTextLayout = { place.layout = it },
                            modifier = Modifier.fillMaxWidth().then(if (isTts) Modifier.background(fg2.copy(alpha = 0.18f)) else Modifier).padding(start = bulletPad, bottom = (size * 0.8f).dp).then(follows).then(ruled))
                        }
                        if (blk.uncertain) Text(stringResource(R.string.layout_uncertain), color = fg2, fontSize = 11.sp, modifier = Modifier.clickable { toPage(blk.page) }.padding(bottom = 8.dp))
                    }
                }
            }
        }
        }
        turn.sheet?.let { bmp -> androidx.compose.foundation.Canvas(Modifier.fillMaxSize().testTag("sr_turning156")) { if (turn.fold != 0f) foldedSheet156(bmp, -turn.fold, sheetPaint) else drawIntoCanvas { it.nativeCanvas.drawBitmap(bmp, 0f, 0f, sheetPaint) } } }
        // the two ends of the chosen text
        if (chosen != null && !choosing) {
            val c = chosen!!
            listOf(true, false).forEach { start ->
                val end = if (start) c.from else c.to
                Handle154(list, { root }, placed[end.block], end.at, start, onMove = { p ->
                    spotAt(p)?.let { sp -> chosen = if (start) Chosen154(if (sp > c.to) c.to else sp, chosen?.to ?: c.to) else Chosen154(chosen?.from ?: c.from, if (sp < c.from) c.from else sp) } })
            }
        }
        if (searching) SearchBar156(query, searchAt, if (query.isBlank()) null else places.size, { query = it },
            onStep = { d -> if (places.isNotEmpty()) { searchAt = (searchAt + d).mod(places.size); searchJump++ } }, onList = { searchList = true }) { closeSearch() }
        val sheetOpen = options || contents || goTo || notes || panel || searchList
        if (marking && !choosing && !sheetOpen && noteFor == null && openMark == null) MarkBar154(bar, tool,
            chosen?.let { c -> listOf(MarkExtra154("copy", Icons.Outlined.ContentCopy, stringResource(R.string.sel_copy_short)) {
                if (s.info?.canCopy == false) App.toast(App.str(R.string.restricted_text)) else {
                    val text = (c.from.block..c.to.block).filter { it in shown }.mapNotNull { k -> c.inBlock(k, b[k].text.length)?.let { b[k].text.substring(it.first, it.last + 1) } }.joinToString("\n")
                    ctx.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("text", text))
                    App.toast(App.str(R.string.copied)); chosen = null
                }
            }) } ?: emptyList()) { use(it) }
        if (dots && !options && !panel && openMark == null && chosen == null) Row(Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.displayCutout).padding(end = 10.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (speaking) Box(Modifier.size(56.dp).clip(CircleShape).clickable(role = Role.Button) { toggleSpeech() }.testTag("sr_pause154"), contentAlignment = Alignment.Center) {
                Box(Modifier.size(44.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Pause, stringResource(R.string.read_aloud), tint = Champagne.Ink, modifier = Modifier.size(26.dp)) }
            }
            Dots154(read, { options = true })
        }
        openMark?.let { m -> MarkPanel154(m.hit?.contents.orEmpty(), mayMark && m.hit != null, { removeMark(m) }, m.type, MarkStyle156(m.argb, m.width, m.opacity), restyle, { restyle = it }, { applyRestyle(m) }) { openMark = null } }
        if (options) {
            fun opt(key: String, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, run: () -> Unit) = Option154(key, icon, label) { options = false; run() }
            OptionsRow154(listOf(
                opt("goto", Icons.Outlined.Pageview, stringResource(R.string.d154_goto)) { goTo = true },
                opt("contents", Icons.AutoMirrored.Outlined.List, stringResource(R.string.d154_contents)) { contents = true },
                opt("notes", Icons153.Note, stringResource(R.string.d153_fan_notes)) { notes = true },
                opt("search", Icons.Outlined.Search, stringResource(R.string.search)) { openSearch() },
                opt("aloud", if (speaking) Icons.Outlined.Pause else Icons.AutoMirrored.Outlined.VolumeUp, stringResource(R.string.d154_aloud)) { toggleSpeech() },
                opt("look", Icons.Outlined.FormatSize, stringResource(R.string.sr_look)) { panel = true },
                opt("translate", Icons.Outlined.Translate, stringResource(R.string.translate)) { toPage(pageNow(), StartAction.TRANSLATE) },
                opt("mark", Icons.Outlined.BorderColor, stringResource(R.string.d154_mark)) { bar.side = 0; bar.styling = 0; marking = true; if (mayMark && tool == null) tool = MarkTool154.HIGHLIGHT },
                opt("edit", Icons153.Pen, stringResource(R.string.document_edit)) { toPage(pageNow(), StartAction.EDIT) },
                opt("original", Icons.Outlined.PictureAsPdf, stringResource(R.string.sr_original)) { toPage(pageNow()) })) { options = false }
        }
        if (panel) Box(Modifier.align(Alignment.BottomEnd).fillMaxWidth(if (LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) .5f else 1f)
            .windowInsetsPadding(WindowInsets.displayCutout).padding(bottom = 6.dp)) { ReadLook(rate, { rate = it }) { panel = false } }
        // first few times: how to call the options
        var tapHint by remember { mutableStateOf(Prefs.showHint("sr_dots154")) }
        LaunchedEffect(Unit) { if (tapHint) { Prefs.bumpHint("sr_dots154"); kotlinx.coroutines.delay(4000); tapHint = false } }
        LaunchedEffect(dots, options) { if (!dots || options) tapHint = false }
        if (tapHint && !sheetOpen && !marking) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 76.dp, start = 16.dp, end = 16.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF101012))
            .border(1.dp, Color(0xFF786848), RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.TouchApp, null, tint = Champagne.Soft, modifier = Modifier.size(24.dp))
            Text(stringResource(R.string.d154_hint), color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 10.dp))
        }
    }

    // the document's own contents; without them the headings that were found in the text
    val heads = remember(b, outline) { if (outline.isNotEmpty()) placed156(outline, b) else b.mapIndexedNotNull { i, h ->
        if (h.type == BlockType.HEADING && h.level <= 2) io.github.karlagathon.signumpdf.ui.components.Chapter156(h.text.take(90).replace('\n', ' '), h.page, h.level - 1, i) else null } }
    if (contents) io.github.karlagathon.signumpdf.ui.components.ContentsSheet156(heads, pageNow(), s.geoms.size.coerceAtLeast(pages), first, onPage = { jump(it) },
        onChapter = { ch -> contents = false; closeSearch(); if (ch.block >= 0) showBlock(ch.block) else jump(ch.page) },
        onSearch = { contents = false; openSearch() }) { contents = false }
    if (searchList) {
        val rows = remember(places) { places.map { (i, r) -> val (a, z) = io.github.karlagathon.signumpdf.pdf.Find156.around(b[i].text.replace('\t', ' '), r)
            io.github.karlagathon.signumpdf.pdf.Hit156(b[i].page, i, a, b[i].text.substring(r.first, r.last + 1), z) } }
        io.github.karlagathon.signumpdf.ui.components.SearchSheet156(query, rows, searchAt, searchLook, { searchLook = it }, onPick = { searchAt = it; searchJump++; searchList = false }, onDismiss = { searchList = false })
    }
    if (goTo) io.github.karlagathon.signumpdf.ui.workspace.GoToSheet150(pageNow() + 1, s.geoms.size.coerceAtLeast(1), thumb = { i, m ->
        s.geoms.getOrNull(i)?.let { g -> io.github.karlagathon.signumpdf.ui.tools.PageThumb(s.renderer, i, g, 220, m.then(Modifier.aspectRatio((g.width / g.height).coerceIn(.3f, 3f)))) }
    }, onGo = { p -> s.sourceUri?.let { Prefs.setLastRead152(it.toString(), pageNow() + 1) }; goTo = false; closeSearch(); jump(p - 1) },
        onOverview = null, onBookmarks = null, lastRead = s.sourceUri?.let { Prefs.lastRead152(it.toString()) }, onDismiss = { goTo = false })
    if (notes) io.github.karlagathon.signumpdf.ui.workspace.NotesSheet154(s, { notes = false }, onAdd = { bar.side = 0; marking = true; tool = MarkTool154.NOTE }, onPick = { n ->
        notes = false; closeSearch()
        val m = marks.firstOrNull { it.hit == n.hit && n.hit != null }
        if (m != null) { showBlock(m.block); openMark = m } else jump(n.page)
    })
    noteFor?.let { c ->
        var text by remember(c) { mutableStateOf("") }
        io.github.karlagathon.signumpdf.ui.components.SignumDialog(stringResource(R.string.note), { noteFor = null; chosen = null }, stringResource(R.string.save), {
            noteFor = null; chosen = null; write(c, MarkTool154.NOTE, text.trim()) }, confirmEnabled = text.isNotBlank()) {
            STextField(text, { text = it }, stringResource(R.string.note_text), singleLine = false) }
    }
}

/** the bullet that is drawn before a list entry without its own */
private fun leadOf(b: ReadBlock): Int =
    if (b.type == BlockType.LIST_ITEM && !b.text.trimStart().startsWith("•") && !Regex("^(\\d{1,3}[.)]|[a-z][.)]|[-*\u25CF\u25AA\u25A0])\\s").containsMatchIn(b.text)) 2 else 0

private fun marked154(base: AnnotatedString, lead: Int, marks: List<Mark154>, pick: IntRange?, dark: Boolean): AnnotatedString = buildAnnotatedString {
    append(base)
    fun put(st: SpanStyle, r: IntRange) { val a = (lead + r.first).coerceIn(0, length); val z = (lead + r.last + 1).coerceIn(a, length); if (z > a) addStyle(st, a, z) }
    marks.filter { it.type == MarkupType.HIGHLIGHT }.forEach { put(SpanStyle(background = Color(it.argb).copy(alpha = (if (dark) it.opacity * .85f else it.opacity).coerceIn(.08f, 1f))), it.range) }
    if (pick != null) put(SpanStyle(background = Champagne.Soft.copy(alpha = if (dark) .45f else .6f)), pick)
}

/** 1.5.6: underlines and strike-outs in their own colour, strength and opacity */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.rules156(place: Placed154, marks: List<Mark154>) {
    val lay = place.layout ?: return
    val len = lay.layoutInput.text.length
    if (len == 0) return
    val fs = lay.layoutInput.style.fontSize.let { if (it.isSp) it.toPx() else 16.sp.toPx() }
    for (m in marks) {
        if (m.type == MarkupType.HIGHLIGHT) continue
        val a = (m.range.first + place.lead).coerceIn(0, len - 1); val z = (m.range.last + place.lead).coerceIn(a, len - 1)
        for (ln in lay.getLineForOffset(a)..lay.getLineForOffset(z)) {
            val s = maxOf(a, lay.getLineStart(ln)); val e = minOf(z, lay.getLineEnd(ln, visibleEnd = true) - 1)
            if (e < s) continue
            val p = lay.getBoundingBox(s); val q = lay.getBoundingBox(e)
            val base = lay.getLineBaseline(ln)
            val y = if (m.type == MarkupType.STRIKEOUT) base - fs * .27f else base + fs * .13f
            drawLine(Color(m.argb).copy(alpha = m.opacity), Offset(minOf(p.left, q.left), y), Offset(maxOf(p.right, q.right), y), (fs * .065f).coerceAtLeast(1.5f) * m.width)
        }
    }
}

/** the blocks the entries of the contents begin at */
internal fun placed156(list: List<io.github.karlagathon.signumpdf.ui.components.Chapter156>, b: List<ReadBlock>): List<io.github.karlagathon.signumpdf.ui.components.Chapter156> {
    fun plain(v: String) = v.lowercase().filter { it.isLetterOrDigit() }
    var last = 0
    return list.map { c ->
        val want = plain(c.title)
        val onPage = b.indices.filter { b[it].page == c.page && b[it].type != BlockType.IMAGE && b[it].type != BlockType.NO_TEXT }
        val hit = onPage.firstOrNull { it >= last && plain(b[it].text) == want } ?: onPage.firstOrNull { plain(b[it].text) == want }
            ?: onPage.firstOrNull { it >= last && b[it].text.length < 200 && want.length > 5 && plain(b[it].text).startsWith(want) } ?: b.indices.firstOrNull { b[it].page >= c.page } ?: -1
        if (hit > last) last = hit
        c.copy(block = hit)
    }
}

/** a round gold handle at one end of the chosen text */
@Composable
private fun Handle154(list: androidx.compose.foundation.lazy.LazyListState, root: () -> LayoutCoordinates?, place: Placed154?, at: Int, start: Boolean, onMove: (Offset) -> Unit) {
    val move by rememberUpdatedState(onMove)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val half = with(density) { 22.dp.toPx() }
    fun spot(): Offset? {
        val r = root()?.takeIf { it.isAttached } ?: return null
        val co = place?.at?.takeIf { it.isAttached } ?: return null; val lay = place.layout ?: return null
        val i = (at + place.lead).coerceIn(0, (lay.layoutInput.text.length - 1).coerceAtLeast(0))
        val box = runCatching { lay.getBoundingBox(i) }.getOrNull() ?: return null
        return r.localPositionOf(co, Offset(if (start) box.left else box.right, box.bottom))
    }
    // read while placing, so it stays at its letter when the text scrolls
    var last by remember { mutableStateOf(Offset(-1000f, -1000f)) }
    Box(Modifier.offset {
        list.firstVisibleItemScrollOffset; list.firstVisibleItemIndex
        val p = spot() ?: Offset(-1000f, -1000f); last = p
        IntOffset((p.x - half).toInt(), (p.y - half * .45f).toInt())
    }.size(44.dp).pointerInput(start) {
        var p = Offset.Zero
        detectDragGestures(onDragStart = { p = last }) { ch, d -> ch.consume(); p += d; move(Offset(p.x, p.y - 14.dp.toPx())) }
    }.testTag(if (start) "sr_handle_start154" else "sr_handle_end154"), contentAlignment = Alignment.Center) {
        Box(Modifier.size(16.dp).clip(CircleShape).background(Champagne.Soft).border(1.dp, Color(0xFF7A6434), CircleShape))
    }
}

/** a tapped mark: its note, its colour and Remove */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.MarkPanel154(note: String, may: Boolean, onRemove: () -> Unit, type: MarkupType, style: MarkStyle156, look: MarkStyle156?, onLook: (MarkStyle156) -> Unit, onLookDone: () -> Unit, onClose: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.displayCutout).imePadding().padding(12.dp).widthIn(max = 600.dp).fillMaxWidth().clip(shape).background(Color(0xFF101012))
        .border(1.dp, Color(0xFF5A5038), shape).testTag("sr_mark_panel154")) {
        if (look != null) { io.github.karlagathon.signumpdf.ui.components.StylePanel156(type, look, onLook, onLookDone); return@Box }
        Row(Modifier.padding(start = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(note.ifBlank { stringResource(R.string.d153_marked) }, color = Color.White, fontSize = 16.sp, maxLines = 6, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (may) {
                Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button) { onLook(style) }.padding(horizontal = 14.dp, vertical = 8.dp).testTag("sr_mark_colour156"), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(26.dp).clip(CircleShape).background(Color(style.argb)).border(1.5.dp, Champagne.Soft, CircleShape))
                    Text(stringResource(R.string.sel_colour), color = Color.White, fontSize = 13.sp)
                }
                Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onRemove).padding(horizontal = 14.dp, vertical = 8.dp).testTag("sr_mark_remove154"), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Delete, null, tint = Champagne.Soft, modifier = Modifier.size(26.dp))
                    Text(stringResource(R.string.remove), color = Color.White, fontSize = 13.sp)
                }
            }
            Box(Modifier.size(52.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White, modifier = Modifier.size(24.dp)) }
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

private fun styled(b: ReadBlock, fg: Color, dark: Boolean, found: List<IntRange>, now: IntRange?, headingColor: Boolean = false): AnnotatedString = buildAnnotatedString {
    if (leadOf(b) > 0) append("• ")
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
    // gold = the place that is shown, pale = the other ones
    for (r in found) addStyle(if (r == now) SpanStyle(background = Champagne.Soft, color = Champagne.Ink, fontWeight = FontWeight.Bold)
        else SpanStyle(background = Champagne.Line.copy(alpha = if (dark) .42f else .34f), fontWeight = FontWeight.SemiBold), off + r.first, (off + r.last + 1).coerceAtMost(length))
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
private fun ReadImage(b: ReadBlock, tint: Color) {
    val f = b.image ?: return
    var bmp by remember(f) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(f) {
        bmp = withContext(Dispatchers.IO) { runCatching {
            // as sharp as the screen needs, not larger: big pictures appear sooner
            val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(f.absolutePath, o)
            var n = 1; while (o.outWidth / (n * 2) >= 1600) n *= 2
            android.graphics.BitmapFactory.decodeFile(f.absolutePath, android.graphics.BitmapFactory.Options().apply { inSampleSize = n })?.asImageBitmap()
        }.getOrNull() }
    }
    val shape = RoundedCornerShape(10.dp)
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        val img = bmp
        val m = Modifier.fillMaxWidth((b.widthFrac * 1.25f).coerceIn(0.12f, 1f)).aspectRatio(b.aspect)
        if (img != null) Image(img, null, contentScale = ContentScale.Fit, modifier = m)
        // 1.5.4: a calm frame while the picture is read, never an empty page
        else Box(m.clip(shape).background(tint.copy(alpha = .1f)).border(1.dp, tint.copy(alpha = .22f), shape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Image, null, tint = tint.copy(alpha = .5f), modifier = Modifier.size(34.dp)) }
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


/** 1.5.6: the small sign that belongs to a line, as high as the line */
@Composable
private fun Sign156(f: java.io.File, sp: Float) {
    val img = remember(f) { runCatching { android.graphics.BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull() } ?: return
    val h = with(androidx.compose.ui.platform.LocalDensity.current) { sp.sp.toDp() }
    Image(img, null, contentScale = ContentScale.Fit, modifier = Modifier.padding(end = 10.dp).height(h).aspectRatio((img.width.toFloat() / img.height).coerceIn(.3f, 4f)).testTag("sign156"))
}

/** 1.5.1: leave Smart Read to the document underneath (or open it when Smart Read was the first screen). */
internal fun leaveTo151(sessionId: String, action: StartAction) {
    val below = App.stack.getOrNull(App.stack.size - 2)
    if (below is Screen.Workspace && below.sessionId == sessionId) {
        App.back()
        if (action != StartAction.NONE) App.replace(below.copy(action = action))
    } else if (below is Screen.Reader && below.sessionId == sessionId && action == StartAction.NONE) App.back()
    // 1.5.6: opened from Reading — the document is further down; never a second one on top of it
    else if (App.stack.any { it is Screen.Workspace && it.sessionId == sessionId }) {
        while (App.stack.lastOrNull().let { !(it is Screen.Workspace && it.sessionId == sessionId) }) App.back()
        (App.stack.last() as? Screen.Workspace)?.let { if (action != StartAction.NONE) App.replace(it.copy(action = action)) }
    } else App.replace(Screen.Workspace(sessionId, WsMode.VIEW, action))
}
