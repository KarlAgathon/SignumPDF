package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().background(c.background).windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.text)
                }
            } else Spacer(Modifier.width(12.dp))
            Text(
                title, color = c.text, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            )
            actions()
        }
        HorizontalDivider(color = c.separator, thickness = Dims.border)
    }
}

/** Brand mark for the home bar: "Signum" + outlined red PDF box. Compact on purpose. */
@Composable
fun Wordmark(modifier: Modifier = Modifier) {
    val c = LocalSignum.current
    Row(modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Text("Signum", color = c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier.border(1.5.dp, c.brandRed, RoundedCornerShape(5.dp)).padding(horizontal = 5.dp, vertical = 1.dp)
        ) { Text("PDF", color = c.brandRed, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, outlined: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalSignum.current
    Column(
        modifier
            .clip(RoundedCornerShape(Dims.panelRadius))
            .background(c.surface)
            .then(if (outlined) Modifier.border(Dims.border, c.accent, RoundedCornerShape(Dims.panelRadius)) else Modifier)
            .padding(Dims.pad),
        content = content,
    )
}

@Composable
fun ActionTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(Dims.tileRadius)
    Column(
        modifier
            .clip(shape)
            .background(c.surface)
            .border(Dims.border, c.accent, shape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .heightIn(min = 92.dp)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = c.text, modifier = Modifier.size(28.dp))
        Spacer(Modifier.size(8.dp))
        Text(label, color = c.text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 2)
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
) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier
            .heightIn(min = Dims.touch)
            .clip(shape)
            .background(if (selected) c.selectedFill else c.surface)
            .then(if (outlined || selected) Modifier.border(if (selected) 1.5.dp else Dims.border, if (enabled) c.accent else c.separator, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val tint = if (enabled) c.text else c.muted
        if (icon != null) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
        }
        Text(text, color = tint, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.size(3.dp))
        Text(label, color = tint, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

data class MenuEntry(val label: String, val onClick: () -> Unit)

@Composable
fun DocRow(name: String, meta: String, onClick: () -> Unit, menu: List<MenuEntry>) {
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
    ) {
        entries.forEach { e ->
            DropdownMenuItem(text = { Text(e.label, color = c.text) }, onClick = { onDismiss(); e.onClick() })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val c = LocalSignum.current
    BasicAlertDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Panel(Modifier.padding(20.dp).widthIn(max = 560.dp).fillMaxWidth()) {
            Text(title, color = c.text, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { content() }
            Spacer(Modifier.size(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (extraLabel != null && onExtra != null) SButton(extraLabel, onExtra)
                if (dismissLabel != null) SButton(dismissLabel, onDismiss, outlined = false)
                if (confirmLabel != null && onConfirm != null) SButton(confirmLabel, onConfirm, enabled = confirmEnabled)
            }
        }
    }
}

@Composable
fun ProgressDialog(text: String, fraction: Float?, onCancel: (() -> Unit)?) {
    val c = LocalSignum.current
    SignumDialog(title = text, onDismiss = { onCancel?.invoke() }, dismissLabel = if (onCancel != null) stringResource(R.string.cancel) else null) {
        if (fraction != null) {
            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth(), color = c.text, trackColor = c.separator)
            Spacer(Modifier.size(6.dp))
            Text("${(fraction * 100).toInt()} %", color = c.text2, style = MaterialTheme.typography.bodySmall)
        } else {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.text) }
        }
    }
}

@Composable
fun STextField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, singleLine: Boolean = true, password: Boolean = false) {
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
                checkedThumbColor = c.background, checkedTrackColor = c.text, checkedBorderColor = c.accent,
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
