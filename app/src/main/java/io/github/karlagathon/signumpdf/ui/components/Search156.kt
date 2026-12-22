package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.Extra156
import io.github.karlagathon.signumpdf.pdf.Find156
import io.github.karlagathon.signumpdf.pdf.Hit156
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.SearchOptions
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** the search of a document or of the reader: what is typed, every place found and the one that is shown */
@Stable
internal class Search156 {
    var open by mutableStateOf(false)
        private set
    var query by mutableStateOf("")
    var hits by mutableStateOf<List<Hit156>>(emptyList())
        private set
    var at by mutableIntStateOf(0)
        private set
    /** pages are still being read */
    var reading by mutableStateOf(false)
        private set
    var options by mutableStateOf(SearchOptions())
    var list by mutableStateOf(false)
    /** goes up whenever the page of [current] is to be shown */
    var jump by mutableIntStateOf(0)
        private set
    private var from = 0
    private var asked by mutableStateOf("")
    private var moved = false
    private var texts = arrayOfNulls<String>(0)
    private var notes = emptyList<Extra156>()
    private var read by mutableIntStateOf(0)
    private var source: Any? = null
    private val boxes = mutableStateMapOf<Int, List<List<RectF2>>>()

    /** how many places, or null while nothing can be said yet */
    val total: Int? get() = if (query.isBlank() || (hits.isEmpty() && (reading || asked != "$query|$options"))) null else hits.size
    val current: Hit156? get() = hits.getOrNull(at)
    fun start(page: Int) { open = true; from = page; moved = false }
    fun close() { open = false; list = false; query = ""; hits = emptyList(); at = 0; boxes.clear(); asked = "" }
    fun step(d: Int) { if (hits.isNotEmpty()) { at = (at + d).mod(hits.size); moved = true; jump++ } }
    fun pick(i: Int) { if (i in hits.indices) { at = i; moved = true; jump++ } }

    /** every box to draw on [page], and whether it belongs to the place that is shown */
    fun marks(page: Int): List<Pair<RectF2, Boolean>> {
        if (!open || hits.isEmpty()) return emptyList()
        val c = current
        val own = boxes[page]?.flatMapIndexed { n, b -> b.map { it to (c != null && c.page == page && c.nth == n) } }.orEmpty()
        val extra = hits.filter { it.page == page && it.box != null }.map { it.box!! to (it === c) }
        return own + extra
    }

    /** where on its page the shown place is, once that is known */
    fun place(h: Hit156): RectF2? = h.box ?: boxes[h.page]?.getOrNull(h.nth)?.firstOrNull()

    /** [revision] = what the text belongs to; [added] = text that is on the page but not in the file yet */
    @Composable
    fun Work(revision: java.io.File, pages: Int, added: List<Extra156>, visible: () -> IntRange) {
        LaunchedEffect(open, revision) {
            if (!open || source == revision) return@LaunchedEffect
            texts = arrayOfNulls(pages); notes = emptyList(); boxes.clear(); read = 0; reading = true
            val job = coroutineContext
            val found = ArrayList<Extra156>()
            try {
                withContext(Dispatchers.IO) { Find156.read(revision) { i, t, e ->
                    job.ensureActive()
                    if (i < texts.size) texts[i] = t
                    if (e.isNotEmpty()) { found += e; notes = found.toList() }
                    // the first places are there before a long document is read to its end
                    if (i % 12 == 11) read = i + 1
                } }
                source = revision
            } finally { read = pages + 1; reading = false }
        }
        LaunchedEffect(open, query, options, read, added) {
            if (!open) return@LaunchedEffect
            delay(120)
            val q = query; val o = options; val t = texts.toList(); val n = notes + added
            val fresh = withContext(Dispatchers.Default) { Find156.hits(t, n, q, o) }
            val key = "$q|$o"
            if (key != asked) { asked = key; moved = false; boxes.clear(); hits = fresh; at = Find156.startAt(fresh, from); if (fresh.isNotEmpty()) jump++ }
            else {
                // more pages were read: the place that is shown stays the same one
                val c = current; hits = fresh
                val same = if (c == null) -1 else fresh.indexOfFirst { it.page == c.page && it.nth == c.nth && it.source == c.source }
                val first = Find156.startAt(fresh, from)
                if (!moved && fresh.isNotEmpty() && (same < 0 || (fresh[same].page < from && fresh[first].page >= from))) { at = first; jump++ } else at = same.coerceAtLeast(0)
            }
        }
        val near = visible()
        LaunchedEffect(open, asked, hits, near, current?.page) {
            if (!open || hits.isEmpty()) return@LaunchedEffect
            val want = (near.toSet() + setOfNotNull(current?.page)).filter { p -> p !in boxes && hits.any { it.page == p && it.nth >= 0 } }
            for (p in want) { val q = query; val o = options
                val b = withContext(Dispatchers.IO) { runCatching { Find156.boxes(revision, p, q, o) }.getOrDefault(emptyList()) }
                if (q == query && o == options) boxes[p] = b }
        }
    }
}

/**
 * 1.5.6 (owner 22.12.2026, mockup "Pretraga"): the same search bar in a document, in Reading and in Smart Read —
 * arrows go from place to place, the number opens the list of all places.
 */
@Composable
internal fun BoxScope.SearchBar156(query: String, at: Int, total: Int?, onQuery: (String) -> Unit, onStep: (Int) -> Unit, onList: () -> Unit, onClose: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val focus = remember { FocusRequester() }
    val keys = LocalFocusManager.current
    LaunchedEffect(Unit) { if (query.isEmpty()) runCatching { focus.requestFocus() } }
    Row(Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.displayCutout).padding(10.dp).widthIn(max = 620.dp).fillMaxWidth().shadow(8.dp, shape).clip(shape).background(Color(0xFF101012))
        .border(1.dp, Color(0xFF5A5038), shape).goldTopLine().padding(start = 14.dp).testTag("search156"), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Search, null, tint = Champagne.Soft, modifier = Modifier.size(24.dp))
        BasicTextField(query, onQuery, Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 17.dp).focusRequester(focus).testTag("search_text156"), singleLine = true, cursorBrush = SolidColor(Champagne.Soft),
            textStyle = TextStyle(color = Color.White, fontSize = 17.sp), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keys.clearFocus() }),
            decorationBox = { inner -> Box { if (query.isEmpty()) Text(stringResource(R.string.search_in_document), color = Color(0xFFA0A0A0), fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); inner() } })
        if (total != null) {
            val label = stringResource(R.string.d156_places, total)
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF22201C)).border(1.dp, Color(0xFF786848), RoundedCornerShape(12.dp))
                .clickable(enabled = total > 0, role = Role.Button) { keys.clearFocus(); onList() }.semantics { contentDescription = label }.padding(horizontal = 9.dp, vertical = 7.dp).testTag("search_count156")) {
                Text(if (total == 0) "0" else "${at + 1} / $total", color = Champagne.Soft, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
            Arrow156(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.previous), "search_prev156", total > 0) { keys.clearFocus(); onStep(-1) }
            Arrow156(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.next), "search_next156", total > 0) { keys.clearFocus(); onStep(1) }
        }
        Box(Modifier.size(46.dp, 52.dp).clickable(role = Role.Button, onClick = onClose).testTag("search_close156"), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White, modifier = Modifier.size(24.dp)) }
    }
}

@Composable
private fun Arrow156(icon: ImageVector, label: String, tag: String, on: Boolean, run: () -> Unit) {
    Box(Modifier.size(44.dp, 52.dp).clickable(enabled = on, role = Role.Button, onClick = run).semantics { contentDescription = label }.testTag(tag), contentAlignment = Alignment.Center) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF22201C)).border(1.dp, Color(0xFF786848), CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (on) Champagne.Soft else Color(0xFF66666B), modifier = Modifier.size(26.dp)) }
    }
}

/** every place with its page and the words around it; [onReplace] only where the text can be changed */
@Composable
internal fun SearchSheet156(query: String, hits: List<Hit156>, at: Int, options: SearchOptions, onOptions: (SearchOptions) -> Unit, onPick: (Int) -> Unit, onDismiss: () -> Unit, onReplace: (() -> Unit)? = null) {
    val row = rememberLazyListState((at - 2).coerceAtLeast(0))
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0x99000000)).windowInsetsPadding(WindowInsets.statusBars)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(top = 32.dp).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Color(0xFF101012)).goldTopLine()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 14.dp, vertical = 14.dp).testTag("search_list156")) {
                Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(query.trim(), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.d156_places, hits.size), color = Champagne.Soft, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pick156(stringResource(R.string.search_match_case), options.matchCase, "search_case156", Modifier.weight(1f)) { onOptions(options.copy(matchCase = !options.matchCase)) }
                    Pick156(stringResource(R.string.search_whole_words), options.wholeWords, "search_words156", Modifier.weight(1f)) { onOptions(options.copy(wholeWords = !options.wholeWords)) }
                    if (onReplace != null) Pick156(stringResource(R.string.replace), false, "search_replace156", Modifier.weight(1f), onReplace)
                }
                if (hits.isEmpty()) Text(stringResource(R.string.search_none_hint), color = Color(0xFFA0A0A0), fontSize = 15.sp, modifier = Modifier.padding(8.dp))
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 480.dp), state = row) {
                    itemsIndexed(hits) { i, h ->
                        val on = i == at; val shape = RoundedCornerShape(14.dp)
                        Row(Modifier.fillMaxWidth().clip(shape).then(if (on) Modifier.background(Champagne.Chosen).border(1.dp, Champagne.Soft, shape) else Modifier)
                            .clickable(role = Role.Button) { onPick(i) }.heightIn(min = 54.dp).padding(end = 10.dp, top = 6.dp, bottom = 6.dp).testTag("search_row156"), verticalAlignment = Alignment.CenterVertically) {
                            Text("${h.page + 1}", color = Champagne.Soft, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(52.dp))
                            Text(buildAnnotatedString { append(h.before); withStyle(SpanStyle(color = Champagne.Soft, fontWeight = FontWeight.Bold)) { append(h.word) }; append(h.after) },
                                color = Color(0xFFD8D8D8), fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Pick156(label: String, on: Boolean, tag: String, modifier: Modifier, run: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(modifier.heightIn(min = 44.dp).clip(shape).background(if (on) Champagne.Chosen else Color(0xFF1A1A1D)).border(1.dp, if (on) Champagne.Soft else Champagne.Edge, shape)
        .clickable(role = Role.Button, onClick = run).semantics { selected = on }.padding(horizontal = 6.dp, vertical = 8.dp).testTag(tag), contentAlignment = Alignment.Center) {
        AdaptiveLabel(label, if (on) Champagne.Soft else Color.White, Modifier.fillMaxWidth(), maxSp = 14f, minSp = 9f) }
}
