package io.github.karlagathon.signumpdf.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.goldTopLine
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** Pure (tested): a tap on an order — the same one again turns it round */
internal fun FilesFilter.sorted158(s: FSort) = if (sort == s) copy(reversed = !reversed) else copy(sort = s, reversed = false)
internal fun FilesFilter.source158(s: FSource?) = copy(sources = if (s == null) emptySet() else if (s in sources) sources - s else sources + s)
internal fun FilesFilter.kind158(k: FKind) = copy(kind = k, special = if (k == FKind.PDF) special else emptySet())
internal fun FilesFilter.special158(s: FSpecial?) = copy(special = if (s == null) emptySet() else if (s in special) special - s else special + s)

private class Pick158(val key: String, val icon: ImageVector, val label: String, val on: Boolean, val run: () -> Unit)

/**
 * 1.5.8 (owner 22.12.2026, mockup "Poredaj traka"): sorting and filtering in one low bar in the place of the tabs. A tap shows
 * the choices in the same row, the list changes at once and stays in view.
 */
@Composable
internal fun SortBar158(f: FilesFilter, onChange: (FilesFilter) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalSignum.current
    var page by rememberSaveable { mutableIntStateOf(0) }
    if (page == 5 && f.kind != FKind.PDF) page = 0
    androidx.activity.compose.BackHandler { if (page != 0) page = 0 else onClose() }
    val sorts = listOf(Triple(FSort.NEWEST, R.string.fs_newest, Icons.AutoMirrored.Outlined.Sort), Triple(FSort.OPENED, R.string.fs_opened, Icons.Outlined.History),
        Triple(FSort.NAME, R.string.fs_name, Icons.Outlined.SortByAlpha), Triple(FSort.LARGEST, R.string.fs_largest, Icons.Outlined.Storage))
    val sort = sorts.first { it.first == f.sort }
    val sortLabel = stringResource(sort.second)
    val all = stringResource(R.string.fs_any)
    val list: List<Pick158> = when (page) {
        1 -> sorts.map { (s, l, i) -> Pick158("sort_${s.name.lowercase()}", if (f.sort != s) i else if (f.reversed) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward, stringResource(l), f.sort == s) { onChange(f.sorted158(s)) } }
        2 -> listOf(Pick158("from_all", Icons.Outlined.GridView, all, f.sources.isEmpty()) { onChange(f.source158(null)) }) + FSource.entries.map { s ->
            Pick158("from_${s.name.lowercase()}", when (s) { FSource.WHATSAPP -> Icons.Outlined.Chat; FSource.DOWNLOAD -> Icons.Outlined.Download; FSource.SCANS -> Icons.Outlined.DocumentScanner
                FSource.VIBER -> Icons.Outlined.Phone; FSource.TELEGRAM -> Icons.AutoMirrored.Outlined.Send; FSource.MAIL -> Icons.Outlined.Mail }, sourceLabel(s), s in f.sources) { onChange(f.source158(s)) } }
        3 -> listOf(-1, 0, 7, 30).map { d -> Pick158("when_$d", if (d < 0) Icons.Outlined.GridView else if (d == 0) Icons.Outlined.Today else if (d == 7) Icons.Outlined.DateRange else Icons.Outlined.CalendarMonth,
            if (d < 0) all else daysLabel(d), f.days == d) { onChange(f.copy(days = d)) } }
        4 -> (listOf(FKind.ALL) + FKind.entries.filter { it != FKind.ALL }).map { k -> Pick158("kind_${k.name.lowercase()}", when (k) { FKind.ALL -> Icons.Outlined.GridView; FKind.PDF -> Icons.Outlined.PictureAsPdf
            FKind.IMAGES -> Icons.Outlined.Image; FKind.WORD -> Icons.Outlined.Description; FKind.EXCEL -> Icons.Outlined.TableChart; FKind.POWERPOINT -> Icons.Outlined.Slideshow
            FKind.TEXT -> Icons.AutoMirrored.Outlined.Article; FKind.WEB -> Icons.Outlined.Language }, kindLabel(k), f.kind == k) { onChange(f.kind158(k)) } }
        5 -> listOf(Pick158("special_all", Icons.Outlined.GridView, all, f.special.isEmpty()) { onChange(f.special158(null)) }) + FSpecial.entries.map { s ->
            Pick158("special_${s.name.lowercase()}", when (s) { FSpecial.SIGNED -> Icons.Outlined.Draw; FSpecial.FORMS -> Icons.Outlined.FactCheck; FSpecial.PASSWORD -> Icons.Outlined.Lock }, specialLabel(s), s in f.special) { onChange(f.special158(s)) } }
        else -> listOfNotNull(
            Pick158("sort", if (f.reversed) Icons.Outlined.ArrowUpward else sort.third, sortLabel, f.sort != FSort.NEWEST || f.reversed) { page = 1 },
            Pick158("from", Icons.Outlined.Download, if (f.sources.size == 1) sourceLabel(f.sources.first()) else if (f.sources.isEmpty()) stringResource(R.string.d158_from) else stringResource(R.string.d158_from) + " " + f.sources.size, f.sources.isNotEmpty()) { page = 2 },
            Pick158("when", Icons.Outlined.CalendarMonth, if (f.days >= 0) daysLabel(f.days) else stringResource(R.string.fs_when), f.days >= 0) { page = 3 },
            Pick158("kind", Icons.Outlined.FileCopy, if (f.kind != FKind.PDF) kindLabel(f.kind) else stringResource(R.string.fs_kind), f.kind != FKind.PDF) { page = 4 },
            if (f.kind != FKind.PDF) null else Pick158("special", Icons.Outlined.VerifiedUser, if (f.special.size == 1) specialLabel(f.special.first()) else if (f.special.isEmpty()) stringResource(R.string.d158_special) else stringResource(R.string.d158_special) + " " + f.special.size,
                f.special.isNotEmpty()) { page = 5 })
    }
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, if (c.dark) androidx.compose.ui.graphics.Color(0xFF5A5038) else c.homeOutline, shape).goldTopLine().testTag("sort_bar158"), verticalAlignment = Alignment.Top) {
            if (page != 0) { Item158(Icons.Outlined.ChevronLeft, stringResource(R.string.back), false, "sb_back", Modifier.width(56.dp)) { page = 0 }; Rule158() }
            BoxWithConstraints(Modifier.weight(1f)) {
                // whole fields only: what does not fit comes by swiping
                val fit = (maxWidth.value / 58f).toInt().coerceIn(2, 12); val seen = minOf(fit, list.size); val w = maxWidth / seen
                val row = rememberLazyListState()
                LaunchedEffect(page) { row.scrollToItem((list.indexOfFirst { it.on } - seen + 1).coerceAtLeast(0).takeIf { page != 0 } ?: 0) }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LazyRow(Modifier.testTag("sb_row"), state = row, flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(row)) {
                        items(list.size, key = { list[it].key }) { i -> val p = list[i]; Item158(p.icon, p.label, p.on, "sb_" + p.key, Modifier.width(w), page != 0, p.run) } }
                    if (list.size > seen) Row(Modifier.padding(bottom = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val sheets = (list.size + seen - 1) / seen; val at = if (!row.canScrollForward) sheets - 1 else ((row.firstVisibleItemIndex + seen / 2) / seen).coerceIn(0, sheets - 1)
                        repeat(sheets) { i -> Box(Modifier.size(5.dp).clip(CircleShape).background(if (i == at) c.homeIcon else c.separator)) } }
                }
            }
            if (page == 0) {
                Rule158()
                if (f != FilesFilter()) Item158(Icons.Outlined.RestartAlt, stringResource(R.string.fs_reset), false, "sb_reset", Modifier.width(56.dp)) { onChange(FilesFilter()) }
                Item158(Icons.Outlined.Close, stringResource(R.string.close), false, "sb_close", Modifier.width(56.dp), run = onClose)
            }
        }
        if (page == 4 && f.kind != FKind.PDF) Text(stringResource(R.string.fs_kind_note), color = c.text2, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
    }
}

@Composable
private fun Rule158() { Box(Modifier.padding(top = 11.dp).width(1.dp).height(38.dp).background(LocalSignum.current.separator)) }

@Composable
private fun Item158(icon: ImageVector, label: String, on: Boolean, tag: String, modifier: Modifier, framed: Boolean = false, run: () -> Unit) {
    val c = LocalSignum.current; val shape = RoundedCornerShape(14.dp)
    Column(modifier.heightIn(min = 58.dp).padding(horizontal = 2.dp, vertical = 4.dp).clip(shape)
        .then(if (on && framed) Modifier.background(c.accent.copy(alpha = .16f)).border(1.5.dp, c.homeIcon, shape) else Modifier)
        .clickable(role = Role.Button, onClick = run).semantics { selected = on }.padding(vertical = 5.dp).testTag(tag), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
        Icon(icon, null, tint = c.homeIcon, modifier = Modifier.size(24.dp))
        AdaptiveLabel(label, if (on) c.homeIcon else c.text, Modifier.fillMaxWidth().padding(horizontal = 2.dp), maxSp = 13.5f, minSp = 9f)
    }
}

/** a low button for a phone lying down: icon and word side by side */
@Composable
internal fun Low158(icon: ImageVector, label: String, on: Boolean, modifier: Modifier, dot: Boolean = false, run: () -> Unit) {
    val c = LocalSignum.current; val shape = RoundedCornerShape(13.dp)
    Box(modifier) {
        Row(Modifier.fillMaxWidth().height(42.dp).clip(shape).background(if (on) c.accent.copy(alpha = .18f) else c.surface).border(if (on) 1.5.dp else 1.dp, if (on) c.homeIcon else c.homeOutline, shape)
            .clickable(role = Role.Button, onClick = run).padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = c.homeIcon, modifier = Modifier.size(20.dp))
            AdaptiveLabel(label, if (on) c.homeIcon else c.text, Modifier.padding(start = 6.dp).weight(1f, fill = false), maxSp = 15f, minSp = 9f)
        }
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(9.dp).clip(CircleShape).background(c.homeIcon).testTag("sort_dot158"))
    }
}

/** a low search field with the word inside */
@Composable
internal fun Search158(query: String, onQuery: (String) -> Unit, hint: String, modifier: Modifier) {
    val c = LocalSignum.current; val shape = RoundedCornerShape(13.dp)
    BasicTextField(query, onQuery, modifier.height(42.dp).semantics { contentDescription = hint }.testTag("search158"), singleLine = true, textStyle = TextStyle(color = c.text, fontSize = 16.sp), cursorBrush = SolidColor(c.homeIcon),
        decorationBox = { inner ->
            Row(Modifier.clip(shape).background(c.surface).border(1.dp, c.homeOutline, shape).padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Search, null, tint = c.text2, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f).padding(start = 8.dp)) { if (query.isEmpty()) Text(hint, color = c.muted, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); inner() }
                if (query.isNotEmpty()) Box(Modifier.size(40.dp).clickable(role = Role.Button) { onQuery("") }, contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text, modifier = Modifier.size(20.dp)) }
            }
        })
}
