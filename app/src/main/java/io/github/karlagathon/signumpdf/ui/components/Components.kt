package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.layout.ime
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Bitmap
import androidx.compose.material.icons.outlined.Check
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.HistoryToggleOff
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.foundation.border
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.Close
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

@Composable
fun SignumTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    /** 1.4.4: a small gold dot before the title while the document has unsaved changes */
    dirty: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().background(c.background).windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.fillMaxWidth().heightIn(min = if (fit157().low) 48.dp else 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.text)
                }
            } else Spacer(Modifier.width(12.dp))
            if (dirty) androidx.compose.foundation.layout.Box(Modifier.padding(start = 4.dp).size(9.dp)
                .background(androidx.compose.ui.graphics.Color(0xFFE2C98F), androidx.compose.foundation.shape.CircleShape)
                .testTag("dirty_dot144"))
            Text(
                title, color = c.text, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            )
            actions()
        }
        HorizontalDivider(color = c.separator, thickness = Dims.border)
    }
}

/**
 * Brand mark for the home bar: "Signum" + outlined red PDF box, and under it one thin gold line with PREMIUM centred.
 * The second line is exactly as wide as the first (IntrinsicSize.Max): it starts under "S" and ends at the PDF box.
 * PREMIUM is a visual label only (no tier, no purchase).
 */
/**
 * Style v2 (owner 13.12.2026): the thin gold gradient line on top of cards and dialogs — gold is an accent,
 * not a frame. [inset] keeps the line clear of the rounded corners.
 */
fun Modifier.goldTopLine(inset: androidx.compose.ui.unit.Dp = 22.dp, thickness: androidx.compose.ui.unit.Dp = 2.dp): Modifier =
    this.drawWithContent {
        drawContent()
        val i = inset.toPx()
        if (size.width > 2 * i) drawRect(
            androidx.compose.ui.graphics.Brush.horizontalGradient(
                listOf(Color(0x00C7AA72), Color(0xFFC7AA72), Color(0xFFE8D3A3), Color(0xFFC7AA72), Color(0x00C7AA72)),
                startX = i, endX = size.width - i),
            topLeft = androidx.compose.ui.geometry.Offset(i, 0f),
            size = androidx.compose.ui.geometry.Size(size.width - 2 * i, thickness.toPx()))
    }

val GoldGradient = io.github.karlagathon.signumpdf.ui.theme.Champagne.Fill // 1.5.2: one gold for every main button

@Composable
fun Wordmark(modifier: Modifier = Modifier, showVersion: Boolean = false) {
    val c = LocalSignum.current
    Box(modifier) {
        androidx.compose.ui.layout.Layout(content = {
            Column(Modifier.width(IntrinsicSize.Max).semantics(mergeDescendants = true) {}) {
                Row(Modifier.testTag("wordmark_line1"), verticalAlignment = Alignment.CenterVertically) {
                    Text("Signum", color = c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.border(1.5.dp, c.brandRed, RoundedCornerShape(5.dp)).padding(horizontal = 5.dp, vertical = 1.dp)
                    ) { Text("PDF", color = c.brandRed, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
                }
                // 1.5.5 (owner 22.12.2026): PREMIUM between two thin gold lines; the version number is in Settings
                if (showVersion) Row(Modifier.fillMaxWidth().testTag("premium_line"), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(1.dp).background(c.accent.copy(alpha = .7f)))
                    Text("PREMIUM", color = c.accent, fontSize = 10.sp, fontWeight = FontWeight.Medium,
                        letterSpacing = 2.sp, maxLines = 1, softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp).testTag("wordmark_version"))
                    Box(Modifier.weight(1f).height(1.dp).background(c.accent.copy(alpha = .7f)))
                }
            }
        }) { children, constraints ->
            val brand = children[0].measure(constraints)
            val gap = 6.dp.roundToPx()
            val remaining = constraints.maxWidth - brand.width - gap
            val version = children.getOrNull(1)?.takeIf { remaining > 0 }?.measure(
                constraints.copy(minWidth = 0, maxWidth = remaining, minHeight = 0, maxHeight = brand.height)
            )
            layout(brand.width + if (version == null) 0 else gap + version.width, brand.height) {
                brand.placeRelative(0, 0)
                if (version != null) {
                    val baseline = brand[androidx.compose.ui.layout.LastBaseline]
                    val labelBaseline = version[androidx.compose.ui.layout.LastBaseline]
                    val top = if (baseline == androidx.compose.ui.layout.AlignmentLine.Unspecified ||
                        labelBaseline == androidx.compose.ui.layout.AlignmentLine.Unspecified) {
                        brand.height - version.height
                    } else (baseline - labelBaseline).coerceIn(0, brand.height - version.height)
                    version.placeRelative(brand.width + gap, top)
                }
            }
        }
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, outlined: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalSignum.current
    Column(
        modifier
            .clip(RoundedCornerShape(Dims.panelRadius))
            .background(c.surface)
            .then(if (outlined) Modifier.border(Dims.border, c.cardOutline, RoundedCornerShape(Dims.panelRadius)).goldTopLine() else Modifier)
            .padding(Dims.pad),
        content = content,
    )
}

@Composable
fun ActionTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, selected: Boolean = false, thumbnail: Bitmap? = null, home: Boolean = false, subtitle: String? = null, low: Boolean = false, onLong: (() -> Unit)? = null) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(Dims.tileRadius)
    // 1.5.8: a phone lying down — the word beside the icon, half the height
    if (home && low) {
        Row(modifier.clip(shape).background(c.surface).border(Dims.border, c.homeOutline, shape).goldTopLine(inset = 18.dp, thickness = 3.dp)
            .tap158(enabled, label, onLong, onClick).height(64.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = c.homeIcon, modifier = Modifier.size(30.dp))
            AdaptiveLabel(label, c.text, Modifier.padding(start = 12.dp).weight(1f, fill = false), maxSp = 19f, minSp = 11f)
        }
        return
    }
    Column(
        modifier
            .clip(shape)
            .background(if (selected) c.selectedFill else c.surface)
            .border(if (selected) 2.dp else Dims.border, if (selected) c.accent else if (enabled && home) c.homeOutline else if (enabled) c.cardOutline else c.separator, shape)
            .then(if (home && enabled) Modifier.goldTopLine(inset = 18.dp, thickness = 3.dp) else Modifier)
            .semantics { this.selected = selected }
            .tap158(enabled, label, onLong, onClick)
            .heightIn(min = if (home) 112.dp else 92.dp)
            .padding(horizontal = 6.dp, vertical = if (low) 8.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (thumbnail != null) androidx.compose.foundation.Image(thumbnail.asImageBitmap(), null, Modifier.size(56.dp))
        else Icon(icon, null, tint = if (!enabled) c.muted else if (home) c.homeIcon else c.text, modifier = Modifier.size(if (home && low) 32.dp else if (home) 44.dp else 28.dp))
        if (thumbnail != null) Box(Modifier.size(16.dp)) {
            if (selected) Icon(Icons.Outlined.Check, null, tint = c.accent, modifier = Modifier.fillMaxSize())
        }
        Spacer(Modifier.size(if (low) 3.dp else 8.dp))
        Text(label, color = if (enabled) c.text else c.muted, style = if (home) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = if (home) 2 else Int.MAX_VALUE)
        if (subtitle != null) Text(subtitle, color = c.text2, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            maxLines = 2, modifier = Modifier.padding(top = 2.dp))
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun Modifier.tap158(enabled: Boolean, label: String, onLong: (() -> Unit)?, onClick: () -> Unit): Modifier =
    if (onLong == null) clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
    else this.combinedClickable(enabled = enabled, role = Role.Button, onClickLabel = label, onLongClick = onLong, onClick = onClick)

@Composable
fun CategoryRow(icon: ImageVector, title: String, description: String? = null, modifier: Modifier = Modifier, enabled: Boolean = true, highlighted: Boolean = false, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(Dims.tileRadius)
    Row(modifier.graphicsLayer { alpha = if (enabled) 1f else .38f }.fillMaxWidth().heightIn(min = 60.dp).clip(shape).background(c.surface)
        .border(Dims.border, if (highlighted) c.accent else c.cardOutline, shape).clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(c.accent.copy(alpha = if (c.dark) .13f else .12f)),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (c.dark) c.homeIcon else c.accent, modifier = Modifier.size(23.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, style = MaterialTheme.typography.titleMedium, fontSize = 17.sp)
            if (description != null) Text(description, color = c.muted, style = MaterialTheme.typography.bodyMedium, fontSize = 14.sp)
        }
        trailing?.invoke()
        Icon(Icons.Outlined.KeyboardArrowRight, null, tint = c.muted)
    }
}

/** Outlined text button. Selected = subtle neutral fill + accent outline, never a gold fill. */
@Composable
fun SButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    outlined: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    /** 1.2.6 U01: the one main action of a screen — filled matte gold, dark text */
    primary: Boolean = false,
    /** style v2: a destructive action (discard, delete) — red, never gold */
    danger: Boolean = false,
) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(12.dp)
    val gold = c.accent
    Row(
        modifier
            .heightIn(min = Dims.touch)
            .clip(shape)
            .then(if (danger && enabled) Modifier.background(Color(0xFFB4232A)) else if (primary && enabled) Modifier.background(GoldGradient)
                else Modifier.background(if (selected) c.selectedFill else c.surface))
            // style v2: an ordinary button has a quiet outline; gold marks only the chosen one
            .then(if (!primary && !danger && (outlined || selected)) Modifier.border(if (selected) 1.5.dp else Dims.border,
                if (!enabled) c.separator else if (selected) gold else c.text.copy(alpha = .16f), shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val tint = when { !enabled -> c.muted; danger -> Color.White; primary -> Color(0xFF141414); else -> c.text }
        val iconTint = when { !enabled -> c.muted; danger -> Color.White; primary -> Color(0xFF141414); else -> gold }
        leading?.let { it(); Spacer(Modifier.size(12.dp)) }
        // a selected choice also shows a check (not only a colour)
        val shown = if (selected && icon == null) Icons.Outlined.Check else icon
        if (shown != null) {
            Icon(shown, null, tint = iconTint, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
        }
        // 1.2.7: with large system text a word never breaks in the middle ("Prov-idna"): it gets a little smaller
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.labelLarge) {
            // beta.28 (owner screenshots: buttons in a scrolling row showed only the check, no text): no weight here —
            // in a horizontally scrolling row the width is unbounded and a weighted label got zero width. A Row gives
            // an unweighted child the space that is left anyway.
            AdaptiveLabel(text, tint, Modifier.widthIn(max = 360.dp), maxSp = MaterialTheme.typography.labelLarge.fontSize.value, minSp = 10f)
        }
    }
}

/**
 * A short label in a fixed-width slot (bottom toolbar). Words are never broken in the middle (1.2.4: Croatian
 * "Uređivanje" broke as "Uređivanj-e"): the text keeps its size when its longest word fits, otherwise it becomes
 * slightly smaller, down to [minSp]; only below that may it wrap between words (never inside one) on up to two
 * lines. The full label stays the accessible name. Scales with the user's font size setting.
 */
@Composable
fun AdaptiveLabel(text: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier, maxSp: Float = 14f, minSp: Float = 10f, lines: Int = 2) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        // measured with exactly the style the label is drawn with (app font, letter spacing)
        val base = androidx.compose.material3.LocalTextStyle.current
        val density = LocalDensity.current
        val avail = constraints.maxWidth
        val size = androidx.compose.runtime.remember(text, avail, density.fontScale, base) {
            val words = if (lines == 1) listOf(text) else text.split(' ', '\u00A0').filter { it.isNotEmpty() }
            var sp = maxSp
            fun widest(s: Float) = words.maxOfOrNull {
                measurer.measure(it, base.copy(fontSize = s.sp), softWrap = false, maxLines = 1).size.width
            } ?: 0
            if (avail != androidx.compose.ui.unit.Constraints.Infinity) while (sp > minSp && widest(sp) > avail) sp -= 0.5f
            // next update (5-button bar): on very narrow screens with large system text a word may still not fit at
            // minSp; it then gets a little smaller rather than being split in the middle
            if (avail != androidx.compose.ui.unit.Constraints.Infinity) while (sp > 7f && widest(sp) > avail) sp -= 0.5f
            sp
        }
        Text(text, color = color, textAlign = TextAlign.Center, maxLines = lines, softWrap = lines > 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            style = base.copy(fontSize = size.sp, lineBreak = androidx.compose.ui.text.style.LineBreak.Heading,
                hyphens = androidx.compose.ui.text.style.Hyphens.None))
    }
}

/** Icon + label button used in editor toolbars and action sheets. */
@Composable
fun ToolButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    outlined: Boolean = false,
    enabled: Boolean = true,
) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier
            .widthIn(min = 56.dp)
            .heightIn(min = 56.dp)
            .clip(shape)
            .then(if (selected) Modifier.background(c.selectedFill) else Modifier)
            .then(if (outlined || selected) Modifier.border(Dims.border, c.accent, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val tint = if (enabled) c.text else c.muted
        Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
        Spacer(Modifier.size(3.dp))
        Text(label, color = tint, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

/** 1.4.0 (owner rule 16.12.2026: every menu has an icon beside its word): [icon] may be given; otherwise a known action
 *  label gets its icon and colour from [MenuIcons]. [danger] shows the row red (delete). */
data class MenuEntry(val label: String, val icon: ImageVector? = null, val tint: Color? = null, val danger: Boolean = false, val onClick: () -> Unit)

object MenuIcons {
    private val map: Map<String, Pair<ImageVector, Color>> by lazy {
        val a = io.github.karlagathon.signumpdf.ui.App
        val gold = Color(0xFFE2C98F); val blue = Color(0xFF3B82F6); val green = Color(0xFF22A06B); val red = Color(0xFFE5484D)
        val purple = Color(0xFFA855F7); val orange = Color(0xFFF97316); val gray = Color(0xFF9CA3AF)
        listOf(
            R.string.t_open to (Icons.Outlined.FileOpen to gold), R.string.t_sign to (Icons.Outlined.Draw to blue),
            R.string.t_print to (Icons.Outlined.Print to purple), R.string.share to (Icons.Outlined.Share to green),
            R.string.rename to (Icons.Outlined.DriveFileRenameOutline to orange), R.string.delete to (Icons.Outlined.Delete to red),
            R.string.trash_delete_doc to (Icons.Outlined.Delete to red), R.string.fav_add to (Icons.Outlined.StarBorder to gold),
            R.string.fav_remove to (Icons.Outlined.StarOutline to gray), R.string.remove_from_recents to (Icons.Outlined.HistoryToggleOff to gray),
            R.string.files_move to (Icons.Outlined.DriveFileMove to blue), R.string.files_browse to (Icons.Outlined.FolderOpen to purple),
            R.string.files_photos to (Icons.Outlined.PhotoLibrary to green), R.string.perm_allow to (Icons.Outlined.Lock to orange),
            R.string.duplicate to (Icons.Outlined.ContentCopy to blue), R.string.sig_edit to (Icons.Outlined.Edit to orange),
            R.string.set_default to (Icons.Outlined.CheckCircle to green), R.string.use to (Icons.Outlined.TouchApp to gold),
        ).associate { (res, v) -> runCatching { a.str(res) }.getOrDefault("#$res") to v }
    }
    fun of(e: MenuEntry): Pair<ImageVector, Color>? = e.icon?.let { it to (e.tint ?: Color(0xFFE2C98F)) } ?: map[e.label]
}

@Composable
fun DocRow(name: String, meta: String, onClick: () -> Unit, menu: List<MenuEntry>, starred: Boolean? = null, onStar: () -> Unit = {}) {
    val c = LocalSignum.current
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 60.dp).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.PictureAsPdf, null, tint = c.text, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = c.text, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (meta.isNotEmpty()) Text(meta, color = c.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
        // next update: star pins the document to "Omiljeni" on Home (never deletes anything)
        if (starred != null) IconButton(onClick = onStar, modifier = Modifier.testTag("doc_star")) {
            Icon(if (starred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                stringResource(if (starred) R.string.fav_remove else R.string.fav_add), tint = if (starred) c.accent else c.muted)
        }
        Box {
            IconButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = name }) {
                Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_actions), tint = c.text)
            }
            SMenu(open, { open = false }, menu)
        }
    }
}

@Composable
fun SMenu(expanded: Boolean, onDismiss: () -> Unit, entries: List<MenuEntry>) {
    val c = LocalSignum.current
    DropdownMenu(
        expanded = expanded, onDismissRequest = onDismiss,
        containerColor = c.surface2, border = BorderStroke(Dims.border, c.accent), shape = RoundedCornerShape(12.dp),
        modifier = Modifier.widthIn(min = 220.dp),
    ) {
        entries.forEach { e ->
            val ic = MenuIcons.of(e)
            val red = e.danger || ic?.second == Color(0xFFE5484D)
            DropdownMenuItem(
                text = { Text(e.label, color = if (red) Color(0xFFFF6B6B) else c.text, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium) },
                leadingIcon = {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background((ic?.second ?: c.accent).copy(alpha = .16f)),
                        contentAlignment = Alignment.Center) {
                        Icon(ic?.first ?: Icons.Outlined.ChevronRight, null, tint = ic?.second ?: c.accent, modifier = Modifier.size(20.dp))
                    }
                },
                onClick = { onDismiss(); e.onClick() }, modifier = Modifier.heightIn(min = 52.dp))
        }
    }
}

data class SelectEntry(
    val label: String,
    val selected: Boolean,
    val leading: (@Composable () -> Unit)? = null,
    val labelContent: (@Composable () -> Unit)? = null,
    val onClick: () -> Unit,
)

/**
 * Full-width select (BUG 07): anchor button with chevron; the popup has exactly the anchor's width, full-width rows,
 * dividers and a check mark at the selected row. Material positions it above or below depending on space.
 */
@Composable
fun SSelect(current: String, entries: List<SelectEntry>, modifier: Modifier = Modifier, testTag: String? = null, leading: (@Composable () -> Unit)? = null) {
    val c = LocalSignum.current
    var open by remember { mutableStateOf(false) }
    var w by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val shape = RoundedCornerShape(12.dp)
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).onSizeChanged { w = it.width }.clip(shape)
                .background(c.surface).border(Dims.border, c.accent, shape)
                .clickable(role = Role.DropdownList) { open = !open }
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.let { it(); Spacer(Modifier.size(12.dp)) }
            Text(current, color = c.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown, null, tint = c.text2)
        }
        DropdownMenu(
            expanded = open, onDismissRequest = { open = false },
            modifier = Modifier.width(with(density) { w.toDp() }),
            containerColor = c.surface2, border = BorderStroke(Dims.border, c.accent), shape = shape,
        ) {
            entries.forEachIndexed { i, e ->
                if (i > 0) HorizontalDivider(color = c.separator, thickness = Dims.border)
                val reveal = if (e.selected && e.labelContent != null) {
                    val requester = remember { BringIntoViewRequester() }
                    val scope = rememberCoroutineScope()
                    var positioned by remember { mutableStateOf(false) }
                    Modifier.bringIntoViewRequester(requester).onGloballyPositioned {
                        if (!positioned) {
                            positioned = true
                            scope.launch { requester.bringIntoView() }
                        }
                    }
                } else Modifier
                DropdownMenuItem(
                    text = {
                        if (e.labelContent != null) e.labelContent.invoke()
                        else Text(e.label, color = c.text, fontWeight = if (e.selected) FontWeight.SemiBold else FontWeight.Normal)
                    },
                    leadingIcon = e.leading,
                    trailingIcon = if (e.selected) ({ Icon(Icons.Outlined.Check, null, tint = c.accent) }) else null,
                    onClick = { open = false; e.onClick() },
                    modifier = reveal.fillMaxWidth().heightIn(min = 52.dp).semantics { selected = e.selected }.testTag("select_item"),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SignumDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    dismissLabel: String? = stringResource(R.string.cancel),
    extraLabel: String? = null,
    onExtra: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    /** 1.2.3 item 06: optional matte-gold icon left of the title (information, warning, help) */
    icon: ImageVector? = null,
    /** style v2: the confirm action deletes or discards — shown red instead of gold */
    destructive: Boolean = false,
    /** 1.8.5: false = the window has its own head with a picture (V2Header), the name is not written twice */
    titled: Boolean = true,
    confirmIcon: ImageVector? = null,
    /** 1.8.5: stands below the part that is moved with the finger and is always seen */
    foot: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val c = LocalSignum.current
    BasicAlertDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Panel(Modifier.padding(20.dp).widthIn(max = 560.dp).fillMaxWidth().semantics { paneTitle = title }) {
            if (titled) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val head = icon ?: head185(title)
                    if (head != null) Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(c.accent.copy(alpha = .16f)), contentAlignment = Alignment.Center) { Icon(head, null, tint = c.accent, modifier = Modifier.size(26.dp)) }
                    Text(title, color = c.text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.size(12.dp))
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { content() }
            if (foot != null) { Spacer(Modifier.size(12.dp)); foot() }
            // 1.8.5 (owner 29.12.2026: "one constant look"): large buttons one below the other, the golden one first; beside each other where the height is short
            val low = fit157().low || androidx.compose.foundation.layout.WindowInsets.ime.getBottom(LocalDensity.current) > 0
            val red = confirmLabel != null && (destructive || confirmLabel in setOf(stringResource(R.string.delete), stringResource(R.string.discard),
                stringResource(R.string.clear), stringResource(R.string.scan_discard_session), stringResource(R.string.scan_discard_and_exit),
                stringResource(R.string.recents_clear_all), stringResource(R.string.remove)))
            val buttons = listOfNotNull<@Composable (Modifier) -> Unit>(
                if (confirmLabel != null && onConfirm != null) { m -> SButton(confirmLabel, onConfirm, m.heightIn(min = if (low) 48.dp else 54.dp), icon = confirmIcon, enabled = confirmEnabled, primary = !red, danger = red) } else null,
                if (extraLabel != null && onExtra != null) { m -> SButton(extraLabel, onExtra, m.heightIn(min = 48.dp)) } else null,
                if (dismissLabel != null) { m -> SButton(dismissLabel, onDismiss, m.heightIn(min = 48.dp), outlined = false) } else null)
            if (buttons.isNotEmpty()) {
                Spacer(Modifier.size(if (low) 10.dp else 14.dp))
                if (low) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { buttons.asReversed().forEach { it(Modifier.weight(1f)) } }
                else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) { buttons.forEach { it(Modifier.fillMaxWidth()) } }
            }
        }
    }
}

/**
 * 1.5.1 (owner 21.12.2026, mockup "Otvaranje"; rule: every wait in the app looks like this): a calm card — what is
 * worked on (file name), a gold bar that slides while the end is unknown and fills with the real progress once it
 * is known (never an invented percentage), the action in words and Cancel. Short waits (< 0.4 s) show nothing.
 */
@Composable
fun ProgressDialog(text: String, fraction: Float?, onCancel: (() -> Unit)?, subject: String? = null,
                   pages: Int? = null, first: android.graphics.Bitmap? = null) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(400); shown = true }
    if (!shown) return
    val gold = Color(0xFFE2C98F)
    androidx.compose.ui.window.Dialog(onDismissRequest = { onCancel?.invoke() },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(horizontal = 28.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color(0xFF141414))
            .border(1.dp, Color(0xFF4A4020), RoundedCornerShape(26.dp)).padding(22.dp).testTag("busy_card151"),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (subject != null) {
                Box(Modifier.size(84.dp, 112.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF262626)).border(1.dp, Color(0xFF4A4020), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center) {
                    if (first != null) androidx.compose.foundation.Image(first.asImageBitmap(), null,
                        Modifier.fillMaxWidth().testTag("busy_first152"), contentScale = androidx.compose.ui.layout.ContentScale.FillWidth)
                    else Icon(Icons.Outlined.Description, null, tint = gold, modifier = Modifier.size(36.dp))
                }
                Spacer(Modifier.size(12.dp))
                Text(subject, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                if (pages != null) Text(stringResource(R.string.d152_pages, pages), color = Color(0xFFA0A0A0), fontSize = 14.sp,
                    modifier = Modifier.padding(top = 4.dp).testTag("busy_pages152"))
                Spacer(Modifier.size(16.dp))
            }
            if (fraction != null) LinearProgressIndicator(progress = { fraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = gold, trackColor = Color(0xFF3A3A3A))
            else LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), color = gold, trackColor = Color(0xFF3A3A3A))
            Spacer(Modifier.size(12.dp))
            Text(if (fraction != null) "$text  ${(fraction * 100).toInt()} %" else text, color = Color.White, fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            if (onCancel != null) {
                Spacer(Modifier.size(16.dp))
                Box(Modifier.clip(RoundedCornerShape(14.dp)).border(1.5.dp, Color(0xFF5A5A5A), RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) { onCancel() }.heightIn(min = 48.dp).padding(horizontal = 28.dp).testTag("busy_cancel151"),
                    contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.cancel), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun STextField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    singleLine: Boolean = true, password: Boolean = false,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    isError: Boolean = false, supportingText: (@Composable () -> Unit)? = null,
) {
    val c = LocalSignum.current; var seen by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = singleLine,
        keyboardOptions = keyboardOptions, isError = isError, supportingText = supportingText,
        modifier = modifier.fillMaxWidth(),
        trailingIcon = if (password) ({ IconButton(onClick = { seen = !seen }, modifier = Modifier.testTag("password_eye185")) { Icon(if (seen) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, stringResource(if (seen) R.string.sr_hide else R.string.m180_show), tint = c.accent) } }) else null,
        visualTransformation = if (password && !seen) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent, unfocusedBorderColor = c.separator, focusedTextColor = c.text,
            unfocusedTextColor = c.text, cursorColor = c.text, focusedLabelColor = c.text2, unfocusedLabelColor = c.muted,
        ),
    )
}

@Composable
fun STextField(value: androidx.compose.ui.text.input.TextFieldValue, onChange: (androidx.compose.ui.text.input.TextFieldValue) -> Unit, label: String, modifier: Modifier = Modifier, singleLine: Boolean = true, password: Boolean = false) {
    val c = LocalSignum.current
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = singleLine,
        modifier = modifier.fillMaxWidth(),
        visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent, unfocusedBorderColor = c.separator, focusedTextColor = c.text,
            unfocusedTextColor = c.text, cursorColor = c.text, focusedLabelColor = c.text2, unfocusedLabelColor = c.muted,
        ),
    )
}

@Composable
fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalSignum.current
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!checked) }.heightIn(min = 56.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, color = c.muted, style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.background, checkedTrackColor = c.accent, checkedBorderColor = c.accent,
                uncheckedThumbColor = c.text2, uncheckedTrackColor = c.surface2, uncheckedBorderColor = c.separator,
            ),
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    val c = LocalSignum.current
    Text(text, color = c.text2, style = MaterialTheme.typography.labelLarge, modifier = modifier.padding(top = 18.dp, bottom = 6.dp))
}

@Composable
fun EmptyState(text: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = c.muted, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
        if (actionLabel != null && onAction != null) { Spacer(Modifier.size(12.dp)); SButton(actionLabel, onAction) }
    }
}

@Composable
fun ScreenColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalSignum.current
    Column(modifier.fillMaxSize().background(c.background), content = content)
}

@Composable
fun Hint(text: String) {
    val c = LocalSignum.current
    Text(text, color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 4.dp))
}

/**
 * Optional help for a tool (1.2.3 item 06): a short SignumDialog with "Don't show again". Hidden tips come back via
 * Settings → Appearance → Help tips. Never used for safety or destructive warnings.
 */
@Composable
fun HelpTipHost() {
    val tip = io.github.karlagathon.signumpdf.ui.App.tip ?: return
    val c = LocalSignum.current
    SignumDialog(stringResource(R.string.help_tip_title), { io.github.karlagathon.signumpdf.ui.App.tip = null }, stringResource(R.string.ok),
        { io.github.karlagathon.signumpdf.ui.App.tip = null }, dismissLabel = null,
        extraLabel = stringResource(R.string.dont_show_again), onExtra = {
            io.github.karlagathon.signumpdf.data.Prefs.hideTip(tip.first); io.github.karlagathon.signumpdf.ui.App.tip = null
        }, icon = Icons.Outlined.Info) {
        Text(tip.second, color = c.text)
    }
}

/**
 * 1.15 (owner 14.12.2026): a long job (OCR) running in the background — a small floating pill with its progress
 * and ✕; the arrow tucks it into a round % button at the left edge, a tap brings it back. The app stays usable.
 */
@Composable
fun BackgroundPill(b: io.github.karlagathon.signumpdf.ui.Busy) {
    val c = LocalSignum.current
    val gold = androidx.compose.ui.graphics.Color(0xFFC7AA72)
    val pct = ((b.fraction ?: 0f) * 100).toInt().coerceIn(0, 100)
    val density = androidx.compose.ui.platform.LocalDensity.current
    if (io.github.karlagathon.signumpdf.ui.App.backgroundHidden) {
        // 1.5.1 (owner 21.12.2026, mockup "Skriveni panel v2"): hidden, the job is one icon low on the left — below
        // the editing tools, never on top of them — with a gold dot while it runs (no number); a tap opens the card
        androidx.compose.ui.window.Popup(alignment = Alignment.BottomStart, offset = with(density) { androidx.compose.ui.unit.IntOffset(6.dp.roundToPx(), (-150).dp.roundToPx()) },
            properties = androidx.compose.ui.window.PopupProperties(focusable = false)) {
            Box(Modifier.size(56.dp)) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(androidx.compose.ui.graphics.Color(0xFF16140F))
                    .border(1.5.dp, androidx.compose.ui.graphics.Color(0xFFE2C98F), RoundedCornerShape(16.dp))
                    .clickable { io.github.karlagathon.signumpdf.ui.App.backgroundHidden = false }.testTag("bg_restore"),
                    contentAlignment = Alignment.Center) {
                    Icon(androidx.compose.material.icons.Icons.Outlined.DocumentScanner, b.text, tint = androidx.compose.ui.graphics.Color(0xFFE2C98F),
                        modifier = Modifier.size(28.dp))
                }
                Box(Modifier.align(Alignment.TopEnd).size(16.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color(0xFFE2C98F))
                    .border(2.dp, androidx.compose.ui.graphics.Color.Black, CircleShape).testTag("bg_dot151"))
            }
        }
        return
    }
    // 1.4.0 item 18: a progress card — % ring, what is happening, time left, the last recognised line, Stop / Hide left
    val elapsed = android.os.SystemClock.elapsedRealtime() - b.startedAt
    val left = (b.fraction ?: 0f).takeIf { it in 0.05f..0.99f && elapsed > 3_000 }?.let { f -> ((elapsed / f - elapsed) / 1000).toLong() }
    androidx.compose.ui.window.Popup(alignment = Alignment.TopCenter, offset = with(density) { androidx.compose.ui.unit.IntOffset(0, 96.dp.roundToPx()) },
        properties = androidx.compose.ui.window.PopupProperties(focusable = false)) {
        Column(Modifier.padding(horizontal = 16.dp).widthIn(max = 440.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface)
            .border(1.dp, gold.copy(alpha = .6f), RoundedCornerShape(20.dp)).goldTopLine().padding(14.dp).testTag("bg_pill")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator(progress = { pct / 100f }, color = gold, strokeWidth = 5.dp,
                        trackColor = c.separator, modifier = Modifier.size(58.dp))
                    Text("$pct%", color = c.text, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(b.text, color = c.text, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 15.sp, maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    if (left != null) Text(stringResource(R.string.bg_time_left,
                        if (left >= 60) "${left / 60} min" else "${left.coerceAtLeast(1)} s"), color = c.text2, fontSize = 13.sp)
                }
            }
            b.preview?.let { p ->
                Text(stringResource(R.string.bg_last_text), color = c.muted, fontSize = 11.5.sp, modifier = Modifier.padding(top = 10.dp))
                Text("„$p“", color = c.text2, fontSize = 13.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp).clip(RoundedCornerShape(10.dp)).background(c.surface2).padding(8.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                b.cancel?.let { cancel ->
                    SButton(stringResource(R.string.bg_stop), cancel, Modifier.weight(1f).testTag("bg_cancel"), icon = Icons.Outlined.Close, outlined = true)
                }
                SButton(stringResource(R.string.bg_hide_left), { io.github.karlagathon.signumpdf.ui.App.backgroundHidden = true },
                    Modifier.weight(1f).testTag("bg_hide"), icon = Icons.Outlined.ChevronLeft, outlined = true)
            }
        }
    }
}
