package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.components.MarkStyle156
import io.github.karlagathon.signumpdf.ui.components.StylePanel156
import io.github.karlagathon.signumpdf.ui.components.goldTopLine
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlin.math.roundToInt

/**
 * 1.5.6 (owner 22.12.2026, mockup "Uredi tekst boja"): text of the PDF is being changed — colour, font, size and style in
 * one row above the keyboard, instead of the big panel with the side button and the keyboard chip over it.
 */
@Composable
internal fun BoxScope.TextBar156(st: WsState, actions: DocActions, keyboardOpen: Boolean, onKeyboard: () -> Unit) {
    val e = st.nativeEdit ?: return
    val shape = RoundedCornerShape(20.dp)
    var up by remember { mutableFloatStateOf(0f) }
    var areaH by remember { mutableIntStateOf(0) }; var ownH by remember { mutableIntStateOf(0) }
    val lift = up.coerceIn(0f, (areaH - ownH).coerceAtLeast(0).toFloat())
    Box(Modifier.matchParentSize().padding(8.dp).onSizeChanged { areaH = it.height }) {
        Box(Modifier.align(Alignment.BottomCenter).offset { IntOffset(0, -lift.roundToInt()) }.widthIn(max = 640.dp).fillMaxWidth().onSizeChanged { ownH = it.height }
            .shadow(10.dp, shape).clip(shape).background(Color(0xFF101012)).border(1.dp, Color(0xFF5A5038), shape).goldTopLine()
            .pointerInput(Unit) { detectVerticalDragGestures { ch, d -> ch.consume(); up = (up.coerceIn(0f, (areaH - ownH).coerceAtLeast(0).toFloat()) - d) } }.testTag("text_bar156")) {
            when {
                st.paletteSub == "colour" && e.canStyle -> StylePanel156(null, MarkStyle156(e.color ?: 0xFF111111.toInt()), { st.nativeEdit = st.nativeEdit?.copy(color = it.argb) }, { st.paletteSub = null })
                st.paletteSub == "fonts" && e.canStyle -> Box(Modifier.padding(8.dp)) { FontList(e.family, allowOriginal = true) { f ->
                    st.paletteSub = null
                    st.nativeEdit = if (f == null) e.copy(family = null, size = null, bold = false, italic = false) else customFont153(e).copy(family = f) } }
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp, 72.dp), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.DragIndicator, null, tint = Color(0xFFA0A0A0), modifier = Modifier.size(24.dp)) }
                    Box(Modifier.width(1.dp).height(40.dp).background(Color(0xFF33333A)))
                    BoxWithConstraints(Modifier.weight(1f)) {
                        val row = rememberLazyListState()
                        val seen = (maxWidth.value / 62f).toInt().coerceIn(4, 11); val w = maxWidth / seen
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (!e.canStyle) Text(stringResource(R.string.d156_scan_text), color = Color(0xFFB0B0B0), fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp))
                            LazyRow(state = row, flingBehavior = rememberSnapFlingBehavior(row), verticalAlignment = Alignment.CenterVertically) {
                                if (e.canStyle) {
                                    item("colour") { Tool156(null, stringResource(R.string.sel_colour), "text_colour156", Modifier.width(w), colour = Color(e.color ?: 0xFF111111.toInt())) { st.paletteSub = "colour" } }
                                    item("font") { Tool156(Icons.Outlined.FontDownload, stringResource(R.string.d153_font), "text_font156", Modifier.width(w), on = e.family != null) { st.paletteSub = "fonts" } }
                                    item("size") {
                                        val size = e.size ?: e.baseSize ?: 12f
                                        fun by(d: Float) { val n = customFont153(e); st.nativeEdit = n.copy(size = (size + d).coerceIn(4f, 200f)) }
                                        Column(Modifier.width(w * 2).heightIn(min = 68.dp).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Step156(Icons.Outlined.Remove, stringResource(R.string.smaller), "text_smaller156") { by(-1f) }
                                                Text(formatPt(size), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                                Step156(Icons.Outlined.Add, stringResource(R.string.larger), "text_larger156") { by(1f) }
                                            }
                                            Text(stringResource(R.string.d150_look_size), color = Color.White, fontSize = 13.sp, maxLines = 1)
                                        }
                                    }
                                    item("bold") { Tool156(Icons.Outlined.FormatBold, stringResource(R.string.bold), "text_bold156", Modifier.width(w), on = e.bold && e.family != null) { val n = customFont153(e); st.nativeEdit = n.copy(bold = !n.bold) } }
                                    item("italic") { Tool156(Icons.Outlined.FormatItalic, stringResource(R.string.text_italic), "text_italic156", Modifier.width(w), on = e.italic && e.family != null) { val n = customFont153(e); st.nativeEdit = n.copy(italic = !n.italic) } }
                                }
                                item("all") { Tool156(Icons.Outlined.SelectAll, stringResource(R.string.s147_select_all), "text_all156", Modifier.width(w)) { SelectAll147.request() } }
                                item("cancel") { Tool156(Icons.Outlined.Close, stringResource(R.string.cancel), "text_cancel156", Modifier.width(w)) { actions.cancelNativeEdit() } }
                                item("done") { Tool156(Icons.Outlined.Check, stringResource(R.string.done), "text_done156", Modifier.width(w)) {
                                    if (e.text == e.original && e.family == null && e.color == null) actions.cancelNativeEdit() else actions.saveNativeEdit() } }
                            }
                            Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (row.canScrollForward || row.canScrollBackward) repeat(2) { i -> Box(Modifier.size(5.dp).clip(CircleShape).background(if ((i == 0) == row.canScrollForward) Champagne.Soft else Color(0xFF4A4A4E))) } }
                        }
                    }
                    Box(Modifier.width(1.dp).height(40.dp).background(Color(0xFF33333A)))
                    Tool156(if (keyboardOpen) Icons.Outlined.KeyboardHide else Icons.Outlined.Keyboard, stringResource(R.string.d156_keyboard), "text_keyboard156", Modifier.width(64.dp), run = onKeyboard)
                }
            }
        }
    }
}

@Composable
private fun Step156(icon: ImageVector, label: String, tag: String, run: () -> Unit) {
    Box(Modifier.size(42.dp, 34.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = run).semantics { contentDescription = label }.testTag(tag), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Champagne.Soft, modifier = Modifier.size(22.dp)) }
}

@Composable
private fun Tool156(icon: ImageVector?, label: String, tag: String, modifier: Modifier, on: Boolean = false, colour: Color? = null, run: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.heightIn(min = 68.dp).padding(horizontal = 1.dp, vertical = 5.dp).clip(shape).then(if (on) Modifier.background(Champagne.Chosen).border(1.dp, Champagne.Soft, shape) else Modifier)
        .clickable(role = Role.Button, onClick = run).semantics { selected = on }.padding(vertical = 6.dp).testTag(tag), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (icon != null) Icon(icon, null, tint = Champagne.Soft, modifier = Modifier.size(26.dp))
        else Box(Modifier.size(26.dp).clip(CircleShape).background(colour ?: Champagne.Soft).border(1.5.dp, Champagne.Soft, CircleShape))
        AdaptiveLabel(label, if (on) Champagne.Soft else Color.White, Modifier.fillMaxWidth().padding(horizontal = 4.dp), maxSp = 13f, minSp = 8f)
    }
}
