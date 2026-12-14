package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.getValue
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Share
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** Matte gold of the 1.2.2 scan preview (flat, no glow). */
internal val MatteGold = Color(0xFFC6A66B)

/** One action of the scan preview. Every tool calls an existing operation of ScanScreen; nothing is duplicated. */
internal data class ScanAction(
    val icon: ImageVector,
    val label: String,
    val tag: String,
    val enabled: Boolean = true,
    val run: () -> Unit,
)

/**
 * Floating three-dot control on the right edge. Collapsed by default so the page stays unobstructed;
 * expanded it shows the quick tools as a compact vertical column of 48 dp icon buttons.
 */
@Composable
internal fun ScanFloatingTools(expanded: Boolean, onToggle: () -> Unit, tools: List<ScanAction>, modifier: Modifier = Modifier) {
    val c = LocalSignum.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FloatingIcon(if (expanded) Icons.Outlined.Close else Icons.Outlined.MoreHoriz,
            stringResource(if (expanded) R.string.close else R.string.scan_more_tools), "scan_more_tools", true, onToggle)
        if (expanded) tools.forEach { t -> FloatingIcon(t.icon, t.label, t.tag, t.enabled, t.run) }
    }
}

@Composable
private fun FloatingIcon(icon: ImageVector, label: String, tag: String, enabled: Boolean, onClick: () -> Unit) {
    val c = LocalSignum.current
    Box(
        Modifier.size(52.dp).clip(CircleShape).background(c.surface.copy(alpha = 0.92f))
            .border(1.dp, if (enabled) MatteGold.copy(alpha = 0.7f) else c.separator, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = if (enabled) c.text else c.muted, modifier = Modifier.size(24.dp))
    }
}

/** Icon with its label underneath (bigger, easy to hit); [accent] marks the current look. */
@Composable
internal fun ScanToolButton(icon: ImageVector, label: String, tag: String, enabled: Boolean, accent: Boolean = false, danger: Boolean = false,
                            /** 1.2.7: a small notification dot (e.g. "the filters were never tried") instead of a message card */
                            badge: Boolean = false, onClick: () -> Unit) {
    val c = LocalSignum.current
    val tint = when { !enabled -> c.muted; accent -> MatteGold; else -> c.text }
    Column(Modifier.widthIn(min = 72.dp).heightIn(min = 58.dp).clip(RoundedCornerShape(10.dp))
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick).testTag(tag).padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.layout.Box {
            Icon(icon, null, tint = if (!enabled) c.muted else if (danger) Color(0xFFE5484D) else MatteGold, modifier = Modifier.size(28.dp))
            if (badge) {
                // a gentle pulse draws the eye without a pop-up
                val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "dot")
                val a by pulse.animateFloat(0.55f, 1f, androidx.compose.animation.core.infiniteRepeatable(
                    androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "dotAlpha")
                androidx.compose.foundation.layout.Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-2).dp).size(10.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape).background(MatteGold.copy(alpha = a)).testTag("${tag}_dot"))
            }
        }
        Text(label, color = tint, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun BarButton(icon: ImageVector, label: String, tag: String, enabled: Boolean, primary: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(12.dp)
    val content = when {
        !enabled -> c.muted
        primary -> Color.Black
        else -> c.text
    }
    Row(
        modifier.heightIn(min = 52.dp).clip(shape)
            .background(if (primary && enabled) MatteGold else c.surface)
            .border(1.dp, if (primary && enabled) MatteGold else c.separator, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(tag).padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = content, modifier = Modifier.size(22.dp))
        Spacer(Modifier.size(6.dp))
        Text(label, color = content, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Categorized tools panel (Edit, Enhance, Manage, Export): one category at a time, compact 3-column grid,
 * the document and its state stay underneath. Internal scrolling only when the screen is too small.
 */
@Composable
internal fun ScanToolsPanel(category: Int, onCategory: (Int) -> Unit, categories: List<Pair<String, List<ScanAction>>>, onClose: () -> Unit) {
    val c = LocalSignum.current
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(10.dp), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface)
                    .border(1.dp, c.separator, RoundedCornerShape(18.dp)).testTag("scan_tools_panel").padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                categories.chunked(2).forEachIndexed { rowIndex, entries ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        entries.forEachIndexed { column, (title, items) ->
                            val index = rowIndex * 2 + column
                            val selected = index == category
                            Column(Modifier.weight(1f).heightIn(min = 60.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (selected) c.selectedFill else c.background)
                                .clickable(role = Role.Tab) { onCategory(index) }
                                .padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items.firstOrNull()?.let { Icon(it.icon, null, tint = MatteGold) }
                                Text(title, color = c.text, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text)
                }
                val tools = categories.getOrNull(category)?.second.orEmpty()
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tools.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { t -> PanelTile(t, Modifier.weight(1f)) }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelTile(t: ScanAction, modifier: Modifier) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier.heightIn(min = 76.dp).clip(shape).background(c.background)
            .border(1.dp, c.separator, shape)
            .clickable(enabled = t.enabled, role = Role.Button, onClick = t.run)
            .testTag(t.tag).padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(t.icon, null, tint = if (t.enabled) c.text else c.muted, modifier = Modifier.size(24.dp))
        Spacer(Modifier.size(6.dp))
        Text(t.label, color = if (t.enabled) c.text else c.muted, style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Scanner chooser card (1.2.2): whole card tappable, original-style outline icon in a square, plain-language
 * text. No third-party logo; icons are tinted with the theme.
 */
@Composable
internal fun ScannerCard(icon: Int, title: String, text: String, tag: String, badge: String? = null, onClick: () -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 112.dp).clip(shape).background(c.surface)
            .border(1.dp, MatteGold.copy(alpha = 0.75f), shape)
            .clickable(role = Role.Button, onClick = onClick).testTag(tag).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(72.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, c.separator, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center) {
            Icon(androidx.compose.ui.res.painterResource(icon), null, tint = MatteGold, modifier = Modifier.size(46.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, color = c.text, style = MaterialTheme.typography.titleMedium)
                if (badge != null) Text(badge, color = Color.Black, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(MatteGold).padding(horizontal = 6.dp, vertical = 1.dp))
            }
            Text(text, color = c.text2, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MatteGold)
    }
}

/**
 * 1.3.7 beta.3 (redesign 1.8, owner 14.12.2026): the bottom of the scan review — two round icon buttons
 * ("More" = scan another page, "Share") and one big gold "✓ Save". Tags stay as before for the device tests.
 */
@Composable
internal fun ScanReviewBottom(enabled: Boolean, onMore: () -> Unit, onShare: () -> Unit, onSave: () -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RoundAction(Icons.Outlined.AddAPhoto, stringResource(R.string.scan_btn_more), "scan_continue", enabled, onMore)
        RoundAction(Icons.Outlined.Share, stringResource(R.string.share), "scan_review_share", enabled, onShare)
        Row(Modifier.weight(1f).heightIn(min = 54.dp).clip(RoundedCornerShape(27.dp))
            .background(if (enabled) androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFFC7AA72), Color(0xFFE8D3A3)))
                else androidx.compose.ui.graphics.SolidColor(c.muted.copy(alpha = .35f)))
            .clickable(enabled = enabled, role = Role.Button, onClick = onSave).testTag("scan_finish")
            .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Check, null, tint = Color(0xFF1A1408), modifier = Modifier.size(24.dp))
            Text(stringResource(R.string.save), color = Color(0xFF1A1408), style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, tag: String, enabled: Boolean, onClick: () -> Unit) {
    val c = LocalSignum.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = 60.dp)) {
        Box(Modifier.size(50.dp).clip(CircleShape).background(c.surface)
            .border(1.dp, c.text.copy(alpha = .14f), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).testTag(tag),
            contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = if (enabled) c.text else c.muted, modifier = Modifier.size(23.dp))
        }
        Text(label, color = if (enabled) c.text2 else c.muted, style = MaterialTheme.typography.labelSmall, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
    }
}

/** 1.3.7 beta.3: thumbnails of all scanned pages (tap = show) and a camera tile that adds a page. */
@Composable
internal fun ScanThumbStrip(count: Int, selected: Int, enabled: Boolean, thumb: @Composable (Int) -> android.graphics.Bitmap?,
                            onSelect: (Int) -> Unit, onAdd: () -> Unit) {
    val c = LocalSignum.current
    androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("scan_thumbs"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) {
        items(count) { i ->
            val on = i == selected
            Box(Modifier.size(width = 46.dp, height = 62.dp).clip(RoundedCornerShape(7.dp)).background(Color.White)
                .border(if (on) 2.dp else 1.dp, if (on) Color(0xFFC7AA72) else c.text.copy(alpha = .15f), RoundedCornerShape(7.dp))
                .clickable(enabled = enabled, role = Role.Button) { onSelect(i) }.testTag("scan_thumb_$i"),
                contentAlignment = Alignment.Center) {
                val b = thumb(i)
                if (b != null) androidx.compose.foundation.Image(b.asImageBitmap(), null,
                    Modifier.matchParentSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = .55f)).padding(horizontal = 5.dp)) {
                    Text("${i + 1}", color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        item {
            Box(Modifier.size(width = 46.dp, height = 62.dp).clip(RoundedCornerShape(7.dp))
                .border(1.dp, Color(0xFFC7AA72).copy(alpha = .7f), RoundedCornerShape(7.dp))
                .clickable(enabled = enabled, role = Role.Button, onClick = onAdd).testTag("scan_thumb_add"),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.AddAPhoto, stringResource(R.string.scan_add_page),
                    tint = Color(0xFFC7AA72), modifier = Modifier.size(22.dp))
            }
        }
    }
}
