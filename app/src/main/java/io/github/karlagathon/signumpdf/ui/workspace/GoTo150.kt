package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.FirstPage
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LastPage
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.platform.LocalConfiguration
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.champagne
import androidx.compose.foundation.horizontalScroll

private class Quick150(val icon: ImageVector, val label: String, val tag: String, val run: () -> Unit)
private val G150 = Champagne.Soft
private val T150 = Champagne.Card
private val Gr150 = Color(0xFF9A9A9A)

/** Pure (tested): the page a typed text and a step lead to, kept inside 1..total; null when the text is not a page. */
internal object GoTo150 {
    fun parse(text: String, total: Int): Int? = text.toIntOrNull()?.takeIf { total > 0 && it in 1..total }
    fun step(page: Int, by: Int, total: Int): Int = (page + by).coerceIn(1, total.coerceAtLeast(1))
    /** 1.5.2: what may stand in the field after typing — digits only; an EMPTY field stays empty */
    fun clean(text: String): String = text.filter { it in '0'..'9' }.take(6)
    /** 1.5.2: the "last read" page is offered only when it is a real page of this document and not the one shown now */
    fun lastRead(stored: Int, current: Int, total: Int): Int? = stored.takeIf { it in 1..total && it != current }
}

/**
 * 1.5.0 (mockup "Idi na stranicu"), 1.5.2 (owner 22.12.2026: "the first digit always stays, I can't delete the
 * number"): the field holds exactly what was typed. Before, an empty field was filled again with the last page.
 * A tap on the number selects it whole, an empty field shows the current page only as a shadow and the button waits.
 * On a phone lying flat the number, the page picture, −1 / +1 and the gold button are one row above the keyboard.
 */
@Composable
internal fun GoToSheet150(
    current: Int, total: Int, thumb: @Composable (Int, Modifier) -> Unit,
    onGo: (Int) -> Unit, onOverview: (() -> Unit)?, onBookmarks: (() -> Unit)?, lastRead: Int? = null, onDismiss: () -> Unit,
) {
    var target by remember { mutableStateOf(current.coerceIn(1, total.coerceAtLeast(1))) }
    var field by remember { mutableStateOf(TextFieldValue(current.coerceIn(1, total.coerceAtLeast(1)).toString())) }
    var focused by remember { mutableStateOf(false) }
    val valid = GoTo150.parse(field.text, total) != null
    val wrong = field.text.isNotEmpty() && !valid
    fun set(p: Int) {
        target = p.coerceIn(1, total.coerceAtLeast(1))
        val t = target.toString()
        field = TextFieldValue(t, TextRange(t.length))
    }
    // the tap that gives focus also places the cursor; the whole number is selected right after it
    LaunchedEffect(focused) {
        if (focused) { kotlinx.coroutines.delay(60); field = field.copy(selection = TextRange(0, field.text.length)) }
    }
    val flat = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    @Composable fun numberField(m: Modifier) {
        Column(m) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(T150)
                .border(2.dp, if (wrong) Color(0xFFE5484D) else G150, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = if (flat) 4.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                val style = TextStyle(color = Color.White, fontSize = if (flat) 32.sp else 40.sp, fontWeight = FontWeight.Bold)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (field.text.isEmpty()) Text(current.toString(), style = style.copy(color = Color(0xFF55555A)), maxLines = 1,
                        modifier = Modifier.testTag("goto_shadow152"))
                    BasicTextField(field, { v ->
                        val t = GoTo150.clean(v.text)
                        field = if (t == v.text) v else TextFieldValue(t, TextRange(t.length))
                        GoTo150.parse(t, total)?.let { target = it }
                    }, Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.testTag("goto_number"), singleLine = true,
                        cursorBrush = SolidColor(G150), textStyle = style,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { if (valid) onGo(target) }))
                }
                Text("/ $total", color = Gr150, fontSize = if (flat) 18.sp else 22.sp, maxLines = 1)
            }
            if (wrong) Text("1–$total", color = Color(0xFFE5484D), fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
    @Composable fun preview(w: Int, h: Int) {
        Box(Modifier.width(w.dp).heightIn(min = h.dp, max = (h * 3 / 2).dp).clip(RoundedCornerShape(10.dp)).background(Color.White)
            .border(2.dp, G150, RoundedCornerShape(10.dp)).testTag("goto_preview150"), contentAlignment = Alignment.Center) {
            thumb(target - 1, Modifier.fillMaxWidth())
        }
    }
    @Composable fun step(by: Int, m: Modifier) {
        Box(m.heightIn(min = 54.dp).clip(RoundedCornerShape(16.dp)).background(T150).border(1.dp, Champagne.Edge, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button) { set(GoTo150.step(target, by, total)) }.testTag("goto_step$by"), contentAlignment = Alignment.Center) {
            Text(if (by > 0) "+$by" else "−${-by}", color = G150, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
    // 1.5.3: no pill — the round gold button of the camera, the page it goes to under it
    @Composable fun go(m: Modifier, size: Int = 80) {
        Column(m.clip(RoundedCornerShape(18.dp)).clickable(enabled = valid, role = Role.Button) { onGo(target) }.padding(horizontal = 8.dp, vertical = 4.dp).testTag("goto_go150"),
            horizontalAlignment = Alignment.CenterHorizontally) {
            io.github.karlagathon.signumpdf.ui.components.GoldRound153(Icons.AutoMirrored.Outlined.ArrowForward, size.dp, valid)
            Text(if (valid) stringResource(R.string.d150_goto_go, target) else stringResource(R.string.go_to_page),
                color = if (valid) G150 else Color(0xFF7A7A7F), fontSize = if (flat) 13.sp else 17.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
    }

    @Composable fun quicks(m: Modifier, share: Boolean) {
        run {
            // 1.5.2: back to the page that was being read before the last jump (stored per document)
            val last = lastRead?.let { GoTo150.lastRead(it, current, total) }
            val list = listOfNotNull(
                last?.let { p -> Quick150(Icons.Outlined.History, stringResource(R.string.d152_last_read, p), "goto_last_read152") { onGo(p) } },
                Quick150(Icons.Outlined.FirstPage, stringResource(R.string.g145_first), "goto_first") { onGo(1) },
                Quick150(Icons.Outlined.LastPage, stringResource(R.string.g145_last), "goto_last") { onGo(total) },
                onOverview?.let { Quick150(Icons.Outlined.GridView, stringResource(R.string.page_thumbs), "goto_overview150", it) },
                onBookmarks?.let { Quick150(Icons.Outlined.Bookmarks, stringResource(R.string.outline), "goto_bookmarks150", it) })
            // 1.8.5: with large letters two beside each other, so that no word is broken
            val large = !share && androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
            @Composable fun one(q: Quick150, m: Modifier) {
                Column(m.clip(RoundedCornerShape(16.dp)).background(T150).border(1.dp, Champagne.Edge, RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button, onClick = q.run)
                    .heightIn(min = if (share) 64.dp else 76.dp).padding(6.dp).testTag(q.tag), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    Icon(q.icon, null, tint = G150, modifier = Modifier.size(24.dp))
                    Text(q.label, color = Color.White, fontSize = 13.sp, lineHeight = 16.sp, maxLines = if (large) 1 else 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                }
            }
            if (large) Column(m, verticalArrangement = Arrangement.spacedBy(8.dp)) { list.chunked(2).forEach { l -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { l.forEach { one(it, Modifier.weight(1f)) }; if (l.size == 1) Spacer(Modifier.weight(1f)) } } }
            else Row(m.fillMaxWidth().then(if (share || list.size <= 4) Modifier else Modifier.horizontalScroll(rememberScrollState())), horizontalArrangement = Arrangement.spacedBy(8.dp)) { list.forEach { one(it, if (share || list.size <= 4) Modifier.weight(1f) else Modifier.width(84.dp)) } }
        }
    }
    @Composable fun slider(m: Modifier) {
        Slider(target.toFloat(), { set(it.toInt()) }, valueRange = 1f..total.toFloat(),
            colors = SliderDefaults.colors(thumbColor = G150, activeTrackColor = G150, inactiveTrackColor = Color(0xFF3A3A3A),
                activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
            modifier = m.testTag("goto_slider"))
    }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0x99000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss).testTag("goto_sheet150")) {
            // 1.6.6 (owner 25.12.2026): lying down it is a window in the middle, the document stays visible around it
            if (flat) Column(Modifier.align(Alignment.Center).windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars).windowInsetsPadding(WindowInsets.ime)
                .padding(8.dp).widthIn(max = 660.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF101012)).border(1.dp, Color(0xFF5A5038), RoundedCornerShape(24.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp).testTag("goto_flat152")) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.go_to_page), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(stringResource(R.string.d150_goto_now, current, total), color = Gr150, fontSize = 14.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).clickable(role = Role.Button, onClick = onDismiss).testTag("goto_close152"),
                        contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White) }
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    preview(120, 160)
                    Column(Modifier.weight(1f)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            step(-10, Modifier.weight(1f)); step(-1, Modifier.weight(1f)); numberField(Modifier.weight(2.2f)); step(1, Modifier.weight(1f)); step(10, Modifier.weight(1f))
                        }
                        if (total > 1) slider(Modifier.fillMaxWidth().height(44.dp))
                        quicks(Modifier.padding(top = 4.dp), true)
                        Row(Modifier.align(Alignment.End).padding(top = 8.dp).width(180.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp))
                            .champagne(valid, Color(0xFF3A3A3E)).clickable(enabled = valid, role = Role.Button) { onGo(target) }.testTag("goto_go150"),
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = Champagne.Ink, modifier = Modifier.size(24.dp))
                            Text(if (valid) stringResource(R.string.d150_goto_go, target) else stringResource(R.string.go_to_page), color = Champagne.Ink, fontSize = 16.sp,
                                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            } else Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Color(0xFF101012))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .windowInsetsPadding(WindowInsets.navigationBars).windowInsetsPadding(WindowInsets.ime)
                .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp)) {
                    Box(Modifier.align(Alignment.CenterHorizontally).size(56.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF5A5A5A)))
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.go_to_page), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.d150_goto_now, current, total), color = Gr150, fontSize = 16.sp, modifier = Modifier.padding(bottom = 12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        numberField(Modifier.weight(1f)); Spacer(Modifier.width(14.dp)); preview(86, 110)
                    }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(-10, -1, 1, 10).forEach { by -> step(by, Modifier.weight(1f)) }
                }
                if (total > 1) {
                    Box(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        slider(Modifier.fillMaxWidth().height(48.dp))
                    }
                    Row(Modifier.fillMaxWidth()) {
                        Text("1", color = Gr150, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("$total", color = Gr150, fontSize = 13.sp)
                    }
                }
                quicks(Modifier.padding(top = 12.dp), false)
                go(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp))
            }
        }
    }
}
