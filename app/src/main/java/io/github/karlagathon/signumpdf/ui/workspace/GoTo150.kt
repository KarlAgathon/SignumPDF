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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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

private val G150 = Color(0xFFD4AF37)
private val T150 = Color(0xFF1E1E1E)
private val Gr150 = Color(0xFF9A9A9A)

/** Pure (tested): the page a typed text and a step lead to, kept inside 1..total; null when the text is not a page. */
internal object GoTo150 {
    fun parse(text: String, total: Int): Int? = text.toIntOrNull()?.takeIf { total > 0 && it in 1..total }
    fun step(page: Int, by: Int, total: Int): Int = (page + by).coerceIn(1, total.coerceAtLeast(1))
}

/**
 * 1.5.0 (owner 21.12.2026, mockup "Idi na stranicu"): a bottom sheet — where you are now, a big page number with the
 * target page shown beside it, −10 / −1 / +1 / +10, a thick gold slider with the page number, First / Last /
 * Page overview / Bookmarks and one gold "Go to page N".
 */
@Composable
internal fun GoToSheet150(
    current: Int, total: Int, thumb: @Composable (Int, Modifier) -> Unit,
    onGo: (Int) -> Unit, onOverview: () -> Unit, onBookmarks: () -> Unit, onDismiss: () -> Unit,
) {
    var target by remember { mutableStateOf(current.coerceIn(1, total.coerceAtLeast(1))) }
    var text by remember { mutableStateOf("") }
    val typed = text.isNotEmpty()
    val valid = !typed || GoTo150.parse(text, total) != null
    fun set(p: Int) { target = p.coerceIn(1, total.coerceAtLeast(1)); text = "" }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0x99000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss).testTag("goto_sheet150")) {
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Color(0xFF121212))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .windowInsetsPadding(WindowInsets.navigationBars).windowInsetsPadding(WindowInsets.ime)
                .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(56.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF5A5A5A)))
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.go_to_page), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.d150_goto_now, current, total), color = Gr150, fontSize = 16.sp, modifier = Modifier.padding(bottom = 12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(T150)
                            .border(2.dp, if (valid) G150 else Color(0xFFE5484D), RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            BasicTextField(if (typed) text else target.toString(), { v ->
                                text = v.filter { it.isDigit() }.take(6)
                                GoTo150.parse(text, total)?.let { target = it }
                            }, Modifier.weight(1f).testTag("goto_number"), singleLine = true, cursorBrush = SolidColor(G150),
                                textStyle = TextStyle(color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(onGo = { if (valid) onGo(target) }))
                            Text("/ $total", color = Gr150, fontSize = 22.sp, maxLines = 1)
                        }
                        if (!valid) Text("1–$total", color = Color(0xFFE5484D), fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Box(Modifier.width(86.dp).heightIn(min = 110.dp).clip(RoundedCornerShape(10.dp)).background(Color.White)
                        .border(2.dp, G150, RoundedCornerShape(10.dp)).testTag("goto_preview150"), contentAlignment = Alignment.Center) {
                        thumb(target - 1, Modifier.fillMaxWidth())
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(-10, -1, 1, 10).forEach { by ->
                        Box(Modifier.weight(1f).heightIn(min = 54.dp).clip(RoundedCornerShape(14.dp)).background(T150)
                            .clickable(role = Role.Button) { set(GoTo150.step(target, by, total)) }.testTag("goto_step$by"), contentAlignment = Alignment.Center) {
                            Text(if (by > 0) "+$by" else "−${-by}", color = G150, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (total > 1) {
                    Box(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                        Slider(target.toFloat(), { set(it.toInt()) }, valueRange = 1f..total.toFloat(),
                            colors = SliderDefaults.colors(thumbColor = G150, activeTrackColor = G150, inactiveTrackColor = Color(0xFF3A3A3A),
                                activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("goto_slider"))
                    }
                    Row(Modifier.fillMaxWidth()) {
                        Text("1", color = Gr150, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("$total", color = Gr150, fontSize = 13.sp)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    @Composable fun quick(icon: ImageVector, label: Int, tag: String, run: () -> Unit) {
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(T150).clickable(role = Role.Button, onClick = run)
                            .heightIn(min = 72.dp).padding(6.dp).testTag(tag), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center) {
                            Icon(icon, null, tint = G150, modifier = Modifier.size(26.dp))
                            Text(stringResource(label), color = Color.White, fontSize = 13.sp, maxLines = 2, textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis)
                        }
                    }
                    quick(Icons.Outlined.FirstPage, R.string.g145_first, "goto_first") { onGo(1) }
                    quick(Icons.Outlined.LastPage, R.string.g145_last, "goto_last") { onGo(total) }
                    quick(Icons.Outlined.GridView, R.string.page_thumbs, "goto_overview150", onOverview)
                    quick(Icons.Outlined.Bookmarks, R.string.outline, "goto_bookmarks150", onBookmarks)
                }
                Box(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp).heightIn(min = 60.dp).clip(RoundedCornerShape(18.dp))
                    .background(if (valid) G150 else Color(0xFF3A3A3A)).clickable(enabled = valid, role = Role.Button) { onGo(target) }
                    .testTag("goto_go150"), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.d150_goto_go, target), color = if (valid) Color.Black else Gr150, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
