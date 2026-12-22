package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.OutlineEntry
import io.github.karlagathon.signumpdf.ui.read.SlimSlider154
import io.github.karlagathon.signumpdf.ui.theme.Champagne

/** an entry of the contents; [block] = its place in Smart Read (-1 elsewhere) */
data class Chapter156(val title: String, val page: Int, val level: Int, val block: Int = -1)

/** Pure (tested) order of the contents. */
internal object Chapters156 {
    class Main(val head: Chapter156, val subs: List<Chapter156>)

    /** the document's own table of contents; entries without a page cannot be opened and are left out */
    fun of(outline: List<OutlineEntry>): List<Chapter156> {
        val known = outline.filter { it.page >= 0 && it.title.isNotBlank() }
        val top = known.minOfOrNull { it.level } ?: return emptyList()
        // one single head over everything (the title of the book) is no chapter
        val one = known.count { it.level == top } == 1 && known.first().level == top && known.size > 2
        val base = if (one) known.drop(1).minOf { it.level } else top
        return known.map { Chapter156(it.title.trim().replace(Regex("\\s+"), " "), it.page, (it.level - base).coerceAtLeast(0)) }
    }

    fun tree(list: List<Chapter156>): List<Main> {
        val out = ArrayList<Main>(); var head: Chapter156? = null; var subs = ArrayList<Chapter156>()
        for (c in list) if (c.level <= 0 || head == null) { head?.let { out += Main(it, subs) }; head = c; subs = ArrayList() } else subs += c
        head?.let { out += Main(it, subs) }
        return out
    }

    /** own numbers only when the titles have none */
    fun numbered(tree: List<Main>): Boolean = tree.count { it.head.title.firstOrNull()?.isDigit() == true } * 2 < tree.size

    /** the entry that is being read: the last one that starts at or before this place */
    fun now(list: List<Chapter156>, page: Int, block: Int = -1): Chapter156? =
        if (block >= 0 && list.any { it.block >= 0 }) list.filter { it.block in 0..block }.maxByOrNull { it.block * 16L + it.level }
            // before the first chapter of this very page: the page counts
            ?: list.filter { it.page == page }.minByOrNull { it.block }
        else list.filter { it.page <= page }.let { l -> val p = l.maxOfOrNull { it.page } ?: return null; if (p == page) l.first { it.page == p } else l.last { it.page == p } }
}

/**
 * 1.5.6 (owner 22.12.2026, mockup "Sadržaj"): where you are, a slider over the pages, and the real chapters — only the
 * chapter being read is open. The same in a document, in Reading and in Smart Read.
 */
@Composable
internal fun ContentsSheet156(list: List<Chapter156>, page: Int, pages: Int, block: Int = -1, onPage: (Int) -> Unit, onChapter: (Chapter156) -> Unit, onSearch: () -> Unit, onDismiss: () -> Unit) {
    val tree = remember(list) { Chapters156.tree(list) }
    val numbers = remember(tree) { Chapters156.numbered(tree) }
    var at by remember(page) { mutableFloatStateOf(page.toFloat()) }
    val shown = at.toInt().coerceIn(0, (pages - 1).coerceAtLeast(0))
    val now = remember(list, page, block) { Chapters156.now(list, page, block) }
    val mine = tree.indexOfFirst { it.head === now || it.subs.any { s -> s === now } }
    var open by remember(list) { mutableStateOf(if (mine >= 0) setOf(mine) else emptySet()) }
    val row = rememberLazyListState((mine - 1).coerceAtLeast(0))
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0x99000000)).windowInsetsPadding(WindowInsets.statusBars)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(top = 32.dp).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Color(0xFF101012)).goldTopLine()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 12.dp, vertical = 12.dp).testTag("contents156")) {
                Row(Modifier.padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.d154_contents), color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    val label = stringResource(R.string.search)
                    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onSearch).semantics { contentDescription = label }.testTag("contents_search156"), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF22201C)).border(1.dp, Color(0xFF786848), CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Search, null, tint = Champagne.Soft, modifier = Modifier.size(22.dp)) } }
                }
                val card = RoundedCornerShape(18.dp)
                Column(Modifier.padding(vertical = 8.dp).fillMaxWidth().clip(card).background(Color(0xFF1A1A1D)).border(1.dp, Champagne.Edge, card).padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.d156_reading_now), color = Color(0xFFA0A0A0), fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(stringResource(R.string.d151_page_of, shown + 1, pages), color = Champagne.Soft, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("contents_page156"))
                    }
                    val name = if (shown == page) now else Chapters156.now(list, shown)
                    if (name != null) Text(name.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                    // the slider follows the finger; the document goes there when it is let go
                    if (pages > 1) SlimSlider154(at, 0f..(pages - 1).toFloat(), "contents_slider156", onDone = { onPage(at.toInt()) }) { at = it }
                }
                if (tree.isEmpty()) Text(stringResource(R.string.no_outline), color = Color(0xFFA0A0A0), fontSize = 15.sp, modifier = Modifier.padding(10.dp))
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 520.dp), state = row) {
                    itemsIndexed(tree) { i, m ->
                        val isOpen = i in open; val here = i == mine
                        val shape = RoundedCornerShape(18.dp)
                        Column(Modifier.fillMaxWidth().clip(shape).then(if (here) Modifier.background(Champagne.Chosen).border(1.dp, Champagne.Soft, shape) else if (isOpen) Modifier.background(Color(0xFF17171A)) else Modifier)) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).clickable(role = Role.Button) { onChapter(m.head) }.padding(start = 8.dp).testTag("chapter156"), verticalAlignment = Alignment.CenterVertically) {
                                if (numbers) Text("${i + 1}", color = if (here) Champagne.Soft else Color(0xFF8A8A8A), fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(32.dp))
                                Text(m.head.title, color = if (here) Champagne.Soft else Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 8.dp))
                                Text("${m.head.page + 1}", color = if (here) Champagne.Soft else Color(0xFFA0A0A0), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                if (m.subs.isEmpty()) Box(Modifier.width(44.dp))
                                else { val l = stringResource(if (isOpen) R.string.collapse_all else R.string.expand_all)
                                    Box(Modifier.size(44.dp, 50.dp).clickable(role = Role.Button) { open = if (isOpen) open - i else open + i }.semantics { contentDescription = l }.testTag("chapter_open156"), contentAlignment = Alignment.Center) {
                                        Icon(if (isOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = if (here) Champagne.Soft else Color(0xFF8A8A8A), modifier = Modifier.size(24.dp)) } }
                            }
                            if (isOpen) m.subs.forEach { s ->
                                val on = s === now
                                Row(Modifier.fillMaxWidth().heightIn(min = 42.dp).clickable(role = Role.Button) { onChapter(s) }.drawBehind {
                                    val x = 24.dp.toPx(); drawLine(Color(0xFF786848), Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx())
                                    if (on) drawCircle(Champagne.Soft, 5.dp.toPx(), Offset(x, size.height / 2)) }.padding(start = (46 + (s.level - 1).coerceIn(0, 3) * 14).dp, end = 44.dp).testTag("section156"), verticalAlignment = Alignment.CenterVertically) {
                                    Text(s.title, color = if (on) Champagne.Soft else Color(0xFFE0E0E0), fontSize = 15.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(vertical = 6.dp, horizontal = 0.dp))
                                    Text("${s.page + 1}", color = if (on) Champagne.Soft else Color(0xFFA0A0A0), fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                            if (isOpen && m.subs.isNotEmpty()) Box(Modifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}
