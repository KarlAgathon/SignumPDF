package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowRight
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.goldTopLine

/**
 * Uredi v2 (owner 15.12.2026, "zapamti za sve menije"): the one look of every edit menu.
 * A floating card with a gold top line; a header with a gold ‹ back and a breadcrumb ("Crtanje › Oblici") or a plain
 * title, and ✕; under it one row of dark tiles with gold icons (the active one a full gold tile with a black icon)
 * that scrolls left/right when there are more — a gold › at the right edge and small dots show that there is more.
 * Choosing an option opens its submenu in place of the old one; ‹ goes back one step; there is no Done button.
 */
internal val MkGold = Color(0xFFC7AA72)
internal val MkGoldLight = Color(0xFFE2C98F)
private val MkSurfaceTop = Color(0xFF1D1C1A)
private val MkSurface = Color(0xFF141416)
private val MkTile = Color(0xFF222225)
internal val MkRed = Color(0xFFFF8A8E)
internal val MkGoldBrush = Brush.linearGradient(listOf(MkGold, Color(0xFFE8D3A3)))

@Composable
internal fun MkCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(MkSurfaceTop, MkSurface)))
        .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(22.dp)).goldTopLine()
        .padding(top = 8.dp, bottom = 8.dp), content = content)
}

/** header: ‹ (when [onBack]) + "parent › title" or the title alone, optional extra content, ✕ */
@Composable
internal fun MkHeader(title: String, parent: String? = null, onBack: (() -> Unit)? = null, onClose: (() -> Unit)?,
                      handle: Modifier = Modifier, closeTag: String = "mk_close", extra: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 8.dp, bottom = 2.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(MkGold.copy(alpha = .16f)).clickable(role = Role.Button, onClick = onBack)
                .semantics { contentDescription = io.github.karlagathon.signumpdf.ui.App.str(R.string.back) }.testTag("mk_back"),
                contentAlignment = Alignment.Center) { Icon(Icons.Outlined.ChevronLeft, null, tint = MkGoldLight, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(8.dp))
        }
        Row(Modifier.weight(1f).fillMaxHeight().then(handle), verticalAlignment = Alignment.CenterVertically) {
            if (parent != null) {
                Text(parent, color = Color(0xFF9A9A9F), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 110.dp))
                Text("  ›  ", color = MkGold, fontSize = 12.sp)
            }
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).testTag("mk_title"))
        }
        extra()
        if (onClose != null) Box(Modifier.size(32.dp).clip(CircleShape).background(Color.White.copy(alpha = .06f))
            .clickable(role = Role.Button, onClick = onClose)
            .semantics { contentDescription = io.github.karlagathon.signumpdf.ui.App.str(R.string.close) }.testTag(closeTag),
            contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(17.dp)) }
    }
}

/** one row of tiles; scrolls left/right; gold › at the edge and dots while there is more to see */
@Composable
internal fun MkRow(state: ScrollState = rememberScrollState(), content: @Composable RowScope.() -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(state).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Top, content = content)
        if (state.maxValue > 0 && state.value < state.maxValue) Box(Modifier.align(Alignment.CenterEnd).width(44.dp).height(68.dp)
            .background(Brush.horizontalGradient(listOf(Color.Transparent, MkSurface))), contentAlignment = Alignment.CenterEnd) {
            Icon(Icons.Outlined.ChevronRight, null, tint = MkGold, modifier = Modifier.padding(end = 4.dp).size(20.dp))
        }
    }
    if (state.maxValue > 0) {
        val pages = 2
        val at = if (state.value >= state.maxValue - 4) 1 else 0
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.Center) {
            repeat(pages) { i ->
                Box(Modifier.padding(horizontal = 2.dp).size(width = if (i == at) 14.dp else 5.dp, height = 5.dp).clip(CircleShape)
                    .background(if (i == at) MkGold else Color(0xFF3A3A3E)))
            }
        }
    }
}

/**
 * A tile: dark square with a gold icon (or a short [glyph] such as "B"), the label under it.
 * [active] = full gold tile with a black icon; [danger] = red; [swatch] = a colour dot instead of the icon.
 */
@Composable
internal fun MkTile(icon: ImageVector?, label: String, active: Boolean = false, danger: Boolean = false, enabled: Boolean = true,
                    swatch: Int? = null, glyph: String? = null, tag: String? = null, onClick: () -> Unit) {
    val tile = Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).then(
        when {
            danger -> Modifier.background(Color(0x33E5484D))
            active -> Modifier.background(MkGoldBrush)
            else -> Modifier.background(MkTile).border(1.dp, MkGold.copy(alpha = .22f), RoundedCornerShape(15.dp))
        })
    val tint = when { !enabled -> Color(0xFF6A6A6F); danger -> MkRed; active -> Color(0xFF141414); else -> MkGoldLight }
    Column(Modifier.widthIn(min = 56.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled, role = Role.Button,
            onClick = { SelectAll147.collapse(); onClick() })
        .semantics { selected = active; contentDescription = label }.then(if (tag != null) Modifier.testTag(tag) else Modifier)
        .padding(horizontal = 2.dp, vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(tile, contentAlignment = Alignment.Center) {
            when {
                swatch != null -> Box(Modifier.size(22.dp).clip(CircleShape).background(Color(swatch)).border(2.dp, Color.White, CircleShape))
                glyph != null -> Text(glyph, color = tint, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                icon != null -> Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
            }
        }
        Text(label, color = when { danger -> MkRed; active -> MkGoldLight; !enabled -> Color(0xFF6A6A6F); else -> Color(0xFFD6D6D8) },
            fontSize = 10.5.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, softWrap = false,
            overflow = TextOverflow.Visible, modifier = Modifier.padding(top = 4.dp))
    }
}

/** − value + inside one tile-high capsule (size, thickness) */
@Composable
internal fun MkStepper(value: String, label: String, onMinus: () -> Unit, onPlus: () -> Unit, tag: String? = null) {
    Column(Modifier.widthIn(min = 92.dp).padding(horizontal = 2.dp, vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.height(46.dp).clip(RoundedCornerShape(15.dp)).background(MkTile).border(1.dp, MkGold.copy(alpha = .22f), RoundedCornerShape(15.dp)),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp, 46.dp).clickable(role = Role.Button, onClick = onMinus).semantics { contentDescription = io.github.karlagathon.signumpdf.ui.App.str(R.string.smaller) }
                .then(if (tag != null) Modifier.testTag("${tag}_minus") else Modifier), contentAlignment = Alignment.Center) {
                Text("−", color = MkGoldLight, fontSize = 19.sp)
            }
            Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.widthIn(min = 22.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Box(Modifier.size(36.dp, 46.dp).clickable(role = Role.Button, onClick = onPlus).semantics { contentDescription = io.github.karlagathon.signumpdf.ui.App.str(R.string.larger) }
                .then(if (tag != null) Modifier.testTag("${tag}_plus") else Modifier), contentAlignment = Alignment.Center) {
                Text("+", color = MkGoldLight, fontSize = 19.sp)
            }
        }
        Text(label, color = Color(0xFFD6D6D8), fontSize = 10.5.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
    }
}

/** the colour choice of every menu: big round dots, the chosen one with a gold ring, then the user's own colour */
@Composable
internal fun MkColours(current: Int, onPick: (Int) -> Unit) {
    val colours = listOf(0xFF111111, 0xFF1E3A8A, 0xFF3B82F6, 0xFF0F766E, 0xFF15803D, 0xFFC2410C, 0xFFDC2626, 0xFFC7AA72,
        0xFFFFEB3B, 0xFFFFFFFF).map { it.toInt() }
    val rgb = current and 0x00FFFFFF
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        colours.forEach { col ->
            val on = (col and 0x00FFFFFF) == rgb
            Box(Modifier.size(34.dp).then(if (on) Modifier.border(2.dp, MkGold, CircleShape) else Modifier).padding(if (on) 4.dp else 2.dp)
                .clip(CircleShape).background(Color(col)).border(1.dp, Color.White.copy(alpha = .18f), CircleShape)
                .clickable(role = Role.Button) { onPick(col) }.semantics { selected = on; contentDescription = "#%06X".format(col and 0xFFFFFF) }
                .testTag("mk_colour_%06X".format(col and 0xFFFFFF)))
        }
        // the user's own colour (Settings › Editing remembers it)
        val own = io.github.karlagathon.signumpdf.data.Prefs.customColour
        if (own != 0 && colours.none { (it and 0xFFFFFF) == (own and 0xFFFFFF) }) {
            val on = (own and 0xFFFFFF) == rgb
            Box(Modifier.size(34.dp).then(if (on) Modifier.border(2.dp, MkGold, CircleShape) else Modifier).padding(if (on) 4.dp else 2.dp)
                .clip(CircleShape).background(Color(own or (0xFF shl 24))).clickable(role = Role.Button) { onPick(own or (0xFF shl 24)) })
        }
        // 1.4.5 item 19: "+" opens the full colour picker (field, hue, #code, preview)
        var picking by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        Box(Modifier.size(34.dp).clip(CircleShape)
            .background(androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
            .clickable(role = Role.Button) { picking = true }.testTag("mk_colour_custom"), contentAlignment = Alignment.Center) {
            Text("+", color = Color.White, fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        }
        if (picking) CustomColourDialog(current, { picking = false }) { col ->
            picking = false
            io.github.karlagathon.signumpdf.data.Prefs.customColour = col
            onPick(col)
        }
    }
}

/** thickness: each width drawn as it will look, label under it, the chosen one gold */
@Composable
internal fun MkWidths(values: List<Float>, current: Float, onPick: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { w ->
            val on = kotlin.math.abs(w - current) < 0.01f
            Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { onPick(w) }
                .semantics { selected = on }.testTag("mk_width_$w").padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.height(16.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.width(30.dp).height((w * 0.9f).coerceIn(1f, 12f).dp).clip(RoundedCornerShape(6.dp))
                        .background(if (on) MkGoldLight else Color(0xFFD6D6D8))
                        .then(if (on) Modifier.border(1.dp, MkGold, RoundedCornerShape(6.dp)) else Modifier))
                }
                Text(java.text.NumberFormat.getNumberInstance().format(w) + " pt", color = if (on) MkGoldLight else Color(0xFF9A9A9F),
                    fontSize = 10.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
internal fun MkHint(text: String) {
    Text(text, color = Color(0xFF9A9A9F), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
}

/** the breadcrumb word for a menu path step */
@Composable
internal fun mkTitle(res: Int) = stringResource(res)

/**
 * 1.3.8 (owner + user feedback 15.12.2026): every edit menu can be hidden. "Sakrij" tucks the menu into a small tab
 * at the left edge; the user keeps working with what was chosen (font, size, colour, tool) and a tap on the tab brings
 * the menu back exactly as it was. Hiding never saves or discards anything.
 */
@Composable
internal fun MkHidePill(tag: String, onHide: () -> Unit) {
    val label = stringResource(R.string.mk_hide)
    Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onHide)
        .semantics { contentDescription = label }.testTag(tag).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center) {
        Row(Modifier.clip(RoundedCornerShape(16.dp)).border(1.2.dp, MkGold, RoundedCornerShape(16.dp))
            .padding(start = 6.dp, end = 10.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.KeyboardDoubleArrowLeft, null, tint = MkGoldLight, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(3.dp))
            Text(label, color = MkGoldLight, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 96.dp))
        }
    }
}

/**
 * The hidden menu: a tab glued to the left edge showing what is chosen (Aa + colour + size for text, the tool's icon
 * otherwise). Drag it up or down; a tap restores the menu. [top] is the first position in pixels within the parent.
 */
@Composable
internal fun MkHiddenTab(tag: String, glyph: String? = null, icon: ImageVector? = null, swatch: Int? = null, size: String? = null,
                         top: Float, minY: Float, maxY: Float, onRestore: () -> Unit) {
    val label = stringResource(R.string.palette_restore)
    var y by remember { mutableStateOf(Float.NaN) }
    val shown = (if (y.isNaN()) top else y).coerceIn(minY, maxOf(minY, maxY))
    Column(Modifier.offset { IntOffset(0, shown.roundToInt()) }
        .clip(RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp))
        .background(Brush.verticalGradient(listOf(MkSurfaceTop, MkSurface)))
        .border(1.5.dp, MkGold, RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp))
        .pointerInput(Unit) {
            detectVerticalDragGestures { change, d -> change.consume(); y = ((if (y.isNaN()) top else y) + d).coerceIn(minY, maxOf(minY, maxY)) }
        }
        .clickable(role = Role.Button, onClick = onRestore)
        .semantics { contentDescription = label }.testTag(tag)
        .widthIn(min = 48.dp).padding(start = 8.dp, end = 10.dp, top = 10.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (glyph != null) Text(glyph, color = MkGoldLight, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (icon != null) Icon(icon, null, tint = MkGoldLight, modifier = Modifier.size(22.dp))
        if (swatch != null) Box(Modifier.size(16.dp).clip(CircleShape).background(Color(swatch)).border(1.5.dp, Color.White, CircleShape))
        if (size != null) Text(size, color = Color(0xFFDDDDDD), fontSize = 11.sp, maxLines = 1)
        Icon(Icons.Outlined.KeyboardDoubleArrowRight, null, tint = MkGold, modifier = Modifier.size(18.dp))
    }
}
