package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.sp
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

/** One action of the document menu. Every entry calls the same function the old dropdown called. */
data class DocAction(val icon: ImageVector, val label: String, val tag: String, val enabled: Boolean = true, val run: () -> Unit)

/**
 * Document options (1.2.2): compact panel with three groups and an adaptive icon grid (two columns where the
 * labels fit, one on narrow screens / large text). Closes on X, outside tap and Back; the document position is
 * untouched because the panel only floats above it.
 */
@Composable
fun DocumentMenuPanel(groups: List<Pair<String, List<DocAction>>>, subtitle: String? = null, onDismiss: () -> Unit) {
    val c = LocalSignum.current
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp), contentAlignment = Alignment.TopEnd) {
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface)
                    .border(1.dp, c.separator, RoundedCornerShape(18.dp)).testTag("document_menu").padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.dm_title), color = c.text, fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        if (subtitle != null) Text(subtitle, color = c.text2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onDismiss), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text)
                    }
                }
                BoxWithConstraints {
                    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                    val columns = if (maxWidth / scale >= 300.dp) 2 else 1
                    Column(Modifier.heightIn(max = 640.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // 1.4.5 item 39: "Close document" is red and apart at the bottom
                        val close = groups.flatMap { it.second }.firstOrNull { it.tag == "close" }
                        groups.map { (t, l) -> t to l.filter { it.tag != "close" } }.filter { it.second.isNotEmpty() }.forEach { (title, items) ->
                            Text(title.uppercase(), color = MatteGoldWs, style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(top = 6.dp))
                            items.chunked(columns).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { a -> MenuTile(a, Modifier.weight(1f)) { onDismiss(); a.run() } }
                                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                        if (close != null) Row(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 60.dp).clip(RoundedCornerShape(18.dp))
                            .background(androidx.compose.ui.graphics.Color(0xFF2E1A1C))
                            .border(1.dp, androidx.compose.ui.graphics.Color(0xFF6E282C), RoundedCornerShape(18.dp))
                            .clickable(role = Role.Button) { onDismiss(); close.run() }.testTag("dm_close").padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(close.icon, null, tint = androidx.compose.ui.graphics.Color(0xFFE5484D))
                            Text(close.label, color = androidx.compose.ui.graphics.Color(0xFFE5484D), fontSize = 17.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** 1.4.5 item 39: tint and short description per action (mockup "SIGNUM_1.4.5_Opcije_dokumenta") */
private val tileLook: Map<String, Pair<Long, Long>> = mapOf(
    "save" to (0xFFE2C98F to 0xFF3A3219), "save_as" to (0xFFE2C98F to 0xFF3A3219), "print" to (0xFF8CBEFF to 0xFF1C2840),
    "share" to (0xFF6EDC96 to 0xFF1A3426), "sign" to (0xFFF08CB4 to 0xFF3C1E2C), "smart_fill" to (0xFFC8AAFF to 0xFF2C2240),
    "info" to (0xFFB4B4BE to 0xFF303036), "search" to (0xFF8CBEFF to 0xFF1C2840), "go_to" to (0xFFE2C98F to 0xFF3A3219),
    "outline" to (0xFF6EDC96 to 0xFF1A3426), "annotations" to (0xFFF0AA64 to 0xFF3C2A1A), "full_screen" to (0xFFB4B4BE to 0xFF303036),
    "open_another" to (0xFFE2C98F to 0xFF3A3219),
)
private val tileSub: Map<String, Int> = mapOf(
    "save" to R.string.s145_save_sub, "save_as" to R.string.dm145_sub_save_as, "print" to R.string.dm145_sub_print,
    "share" to R.string.dm145_sub_share, "sign" to R.string.dm145_sub_sign, "smart_fill" to R.string.dm145_sub_fill,
    "info" to R.string.dm145_sub_info, "search" to R.string.dm145_sub_search, "go_to" to R.string.dm145_sub_goto,
    "outline" to R.string.dm145_sub_outline, "annotations" to R.string.dm145_sub_comments, "full_screen" to R.string.dm145_sub_full,
    "open_another" to R.string.dm145_sub_open,
)

@Composable
private fun MenuTile(a: DocAction, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(18.dp)
    val look = tileLook[a.tag]
    Row(
        modifier.heightIn(min = 72.dp).clip(shape).background(c.surface2)
            .clickable(enabled = a.enabled, role = Role.Button, onClick = onClick).testTag("dm_" + a.tag)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
            .background(androidx.compose.ui.graphics.Color(look?.second ?: 0xFF303036)), contentAlignment = Alignment.Center) {
            Icon(a.icon, null, tint = if (a.enabled) androidx.compose.ui.graphics.Color(look?.first ?: 0xFFE2C98F) else c.muted, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(a.label, color = if (a.enabled) c.text else c.muted, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            tileSub[a.tag]?.let { Text(stringResource(it), color = c.text2, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}
