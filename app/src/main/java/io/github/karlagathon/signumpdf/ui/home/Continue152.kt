package io.github.karlagathon.signumpdf.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import io.github.karlagathon.signumpdf.ui.components.Icons153
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PlaylistRemove
import androidx.compose.material.icons.outlined.Remove
import io.github.karlagathon.signumpdf.ui.components.CameraRow153
import io.github.karlagathon.signumpdf.ui.components.Round153
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.RecentDoc
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.goldTopLine
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.theme.champagne

/** 1.5.5: file names on the start screen */
internal object HomeNames155 {
    fun bare(name: String): String = (if (name.endsWith(".pdf", true)) name.dropLast(4) else name).trim().ifEmpty { name }
    /** at most [max] characters, then the dots; never half of a character */
    fun short(name: String, max: Int = 8): String {
        val b = bare(name)
        return if (b.codePointCount(0, b.length) <= max) b else b.substring(0, b.offsetByCodePoints(0, max)).trimEnd() + "…"
    }
}

/** takes documents off "Continue reading" (nothing is deleted) and offers to put them back */
private fun removeFromContinue152(uris: Set<String>) {
    val before = Prefs.continueHidden152
    Prefs.hideContinue152(before + uris)
    App.toastAction(App.str(R.string.d152_removed), App.str(R.string.d152_put_back)) { Prefs.hideContinue152(Prefs.continueHidden152 - (uris - before)) }
}

/**
 * 1.5.2 (owner 22.12.2026, mockup "Nastavi čitati ukloni"): the last document read; a long press opens a small menu
 * with "Remove from Continue reading", and "Remove" above the card opens the list to remove several or all of them.
 * Documents stay on the phone and in Recents, and the page they were left on stays remembered.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ContinueSection152(docs: List<RecentDoc>, onOpen: (RecentDoc) -> Unit) {
    val c = LocalSignum.current
    val r = docs.first()
    val pages = Prefs.pageCount151(r.uri).coerceAtLeast(1)
    val page = (Prefs.pagePosition(r.uri) + 1).coerceIn(1, pages)
    var menu by remember(r.uri) { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        // 1.5.8: a phone lying down — the heading stands in the card itself; "remove" comes with a long press
        val low = io.github.karlagathon.signumpdf.ui.components.fit157().low
        if (!low) Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.d151_continue), color = c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            // 1.5.5 (mockup "Početni ekran A2"): the icon alone, without a frame
            ClearKey180("continue_remove152") { picking = true }
        }
        Box {
            val shape = RoundedCornerShape(20.dp)
            Row(Modifier.fillMaxWidth().clip(shape).background(c.surface).border(if (menu) 1.5.dp else 1.dp, if (menu) c.homeIcon else c.homeOutline, shape)
                .goldTopLine().combinedClickable(role = Role.Button, onLongClickLabel = stringResource(R.string.more_actions), onLongClick = { menu = true }) { onOpen(r) }
                .padding(horizontal = 12.dp, vertical = if (low) 5.dp else 8.dp).testTag("home_continue151"), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons153.Book, null, tint = c.homeIcon, modifier = Modifier.size(30.dp))
                // 1.5.5: a low card — the name in one line, below it the bar and "35 of 92" in one line
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(if (low) stringResource(R.string.d151_continue) + ": " + HomeNames155.bare(r.name) else HomeNames155.bare(r.name), color = c.text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { ReadBar152(page.toFloat() / pages) }
                        Text(stringResource(R.string.d155_of, page, pages), color = c.text2, fontSize = 14.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 10.dp))
                    }
                }
                Box(Modifier.size(42.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.PlayArrow, stringResource(R.string.d151_continue_btn), tint = Champagne.Ink, modifier = Modifier.size(26.dp))
                }
            }
            DropdownMenu(menu, { menu = false }, offset = DpOffset(40.dp, 6.dp), shape = RoundedCornerShape(22.dp), containerColor = Color(0xFF1A1A1D),
                border = androidx.compose.foundation.BorderStroke(1.dp, Champagne.Edge), modifier = Modifier.widthIn(min = 260.dp, max = 340.dp).testTag("continue_menu152")) {
                MenuRow152(Icons153.Book, stringResource(R.string.d151_continue), stringResource(R.string.d152_opens_page, page), "continue_open152") { menu = false; onOpen(r) }
                HorizontalDivider(color = Champagne.Edge, modifier = Modifier.padding(start = 70.dp, end = 16.dp))
                MenuRow152(Icons.Outlined.Remove, stringResource(R.string.d152_remove_from), stringResource(R.string.d152_stays), "continue_remove_one152") {
                    menu = false; removeFromContinue152(setOf(r.uri)) }
            }
        }
    }
    if (picking) RemoveSheet152(docs) { picking = false }
}

@Composable
private fun where152(page: Int, pages: Int): String = stringResource(R.string.d151_page_of, page, pages) + " · ${page * 100 / pages} %"

/** what is read, drawn without the stray end dot of the stock indicator */
@Composable
private fun ReadBar152(part: Float) {
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(LocalSignum.current.separator)) {
        Box(Modifier.fillMaxWidth(part.coerceIn(.02f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(LocalSignum.current.homeIcon))
    }
}

@Composable
private fun MenuRow152(icon: ImageVector, title: String, sub: String, tag: String, run: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = run).padding(horizontal = 14.dp, vertical = 10.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Champagne.Chosen).border(1.dp, Champagne.Line, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Champagne.Soft, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = Color(0xFFA0A0A0), fontSize = 13.sp)
        }
    }
}

/** the list of started documents: tick some and remove them, or remove all */
@Composable
private fun RemoveSheet152(docs: List<RecentDoc>, onClose: () -> Unit) {
    var ticked by remember { mutableStateOf(emptySet<String>()) }
    val chosen = ticked.filter { u -> docs.any { it.uri == u } }.toSet()
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0x99000000)).windowInsetsPadding(WindowInsets.statusBars)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose), contentAlignment = Alignment.BottomCenter) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Color(0xFF101012)).goldTopLine()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 16.dp, vertical = 14.dp).testTag("continue_sheet152")) {
                Text(stringResource(R.string.d152_remove_from), color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.d152_stay_many), color = Color(0xFFA0A0A0), fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
                LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(docs, key = { it.uri }) { r ->
                        val on = r.uri in ticked
                        val pages = Prefs.pageCount151(r.uri).coerceAtLeast(1)
                        val page = (Prefs.pagePosition(r.uri) + 1).coerceIn(1, pages)
                        val shape = RoundedCornerShape(18.dp)
                        Row(Modifier.fillMaxWidth().clip(shape).background(Champagne.Card).border(if (on) 2.dp else 1.dp, if (on) Champagne.Soft else Champagne.Edge, shape)
                            .clickable(role = Role.Checkbox) { ticked = if (on) ticked - r.uri else ticked + r.uri }.padding(14.dp).testTag("continue_pick152"),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(if (on) Champagne.Soft else Champagne.Card)
                                .border(1.5.dp, if (on) Champagne.Soft else Color(0xFF6A6A6E), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                                if (on) Icon(Icons.Outlined.Check, null, tint = Champagne.Ink, modifier = Modifier.size(22.dp))
                            }
                            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Text(r.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(where152(page, pages), color = Color(0xFFA0A0A0), fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp))
                                ReadBar152(page.toFloat() / pages)
                            }
                        }
                    }
                }
                // 1.8.0: three clear choices; both act at once, Undo stays for a moment
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    @Composable fun key(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, tag: String, ground: Color, edge: Color, tone: Color, on: Boolean = true, run: () -> Unit) {
                        val shape = RoundedCornerShape(17.dp)
                        Column(Modifier.weight(1f).heightIn(min = 64.dp).clip(shape).background(ground).border(1.dp, edge, shape).clickable(enabled = on, role = Role.Button, onClick = run).testTag(tag).then(if (on) Modifier else Modifier.alpha(.4f)).padding(horizontal = 4.dp, vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(icon, null, tint = tone, modifier = Modifier.size(24.dp)); io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(text, tone, Modifier.fillMaxWidth().padding(top = 3.dp), maxSp = 13.5f, minSp = 9f, lines = 1) } }
                    key(Icons.Outlined.Close, stringResource(R.string.cancel), "continue_close152", Color(0xFF17171A), Color(0xFF4D4330), Champagne.Soft, run = onClose)
                    key(Icons.Outlined.Check, stringResource(R.string.m180_selected_n, chosen.size), "continue_remove_picked152", Color(0xFF211413), Color(0xFF5B2A27), Soft180, chosen.isNotEmpty()) { removeFromContinue152(chosen); onClose() }
                    key(Broom180, stringResource(R.string.recents_clear_all), "continue_remove_all152", Color(0xFF3A1A18), Color(0xFF8D3C36), Color(0xFFFFB1A9)) { removeFromContinue152(docs.map { it.uri }.toSet()); onClose() }
                }
            }
        }
    }
}
