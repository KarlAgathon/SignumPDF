package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
fun DocumentMenuPanel(groups: List<Pair<String, List<DocAction>>>, onDismiss: () -> Unit) {
    val c = LocalSignum.current
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp), contentAlignment = Alignment.TopEnd) {
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface)
                    .border(1.dp, c.separator, RoundedCornerShape(18.dp)).testTag("document_menu").padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.dm_title), color = c.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onDismiss), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text)
                    }
                }
                BoxWithConstraints {
                    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                    val columns = if (maxWidth / scale >= 300.dp) 2 else 1
                    Column(Modifier.heightIn(max = 640.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        groups.filter { it.second.isNotEmpty() }.forEach { (title, items) ->
                            Text(title.uppercase(), color = MatteGoldWs, style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(top = 6.dp))
                            items.chunked(columns).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { a -> MenuTile(a, Modifier.weight(1f)) { onDismiss(); a.run() } }
                                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuTile(a: DocAction, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.heightIn(min = 52.dp).clip(shape).background(c.background).border(1.dp, c.separator, shape)
            .clickable(enabled = a.enabled, role = Role.Button, onClick = onClick).testTag("dm_" + a.tag)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(a.icon, null, tint = if (a.enabled) MatteGoldWs else c.muted, modifier = Modifier.size(22.dp))
        Text(a.label, color = if (a.enabled) c.text else c.muted, style = MaterialTheme.typography.labelLarge,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start)
    }
}
