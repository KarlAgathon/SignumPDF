package io.github.karlagathon.signumpdf.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.data.Trash
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/**
 * 1.3.8 Trash ("Kanta", mockup 15.12.2026): one question before a PDF goes to the trash, an UNDO right after, and the
 * Trash tab in Files with Restore / Delete forever per file and Empty trash. Files stay 30 days, then go by themselves.
 */
object TrashUi {
    /** moves the files (device paths) to the trash off the main thread, then offers UNDO; [changed] refreshes lists */
    fun moveToTrash(paths: List<String>, changed: () -> Unit = {}) {
        App.scope.launch(Dispatchers.Main) {
            val moved = withContext(Dispatchers.IO) { paths.mapNotNull { Trash.moveIn(it) } }
            changed()
            if (moved.isEmpty()) { App.toast(App.str(R.string.err_io)); return@launch }
            if (moved.size < paths.size) App.toast(App.str(R.string.err_io))
            App.toastAction(App.str(R.string.trash_moved), App.str(R.string.trash_undo)) {
                App.scope.launch(Dispatchers.Main) {
                    withContext(Dispatchers.IO) { moved.forEach { Trash.restore(it) } }
                    changed()
                }
            }
        }
    }
}

/** "Move to trash?" — [names] are the file names that will go */
@Composable
fun TrashConfirmDialog(names: List<String>, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val c = LocalSignum.current
    SignumDialog(stringResource(R.string.trash_confirm_title), onDismiss, stringResource(R.string.trash_confirm_ok), onConfirm) {
        Text(
            if (names.size == 1) stringResource(R.string.trash_confirm_one, names.first())
            else stringResource(R.string.trash_confirm_many, names.size),
            color = c.text, modifier = Modifier.testTag("trash_confirm_text"),
        )
    }
}

/** the Trash tab of Files */
@Composable
fun TrashList(modifier: Modifier = Modifier, onChanged: () -> Unit = {}) {
    val c = LocalSignum.current
    var reload by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<Trash.Item>>(emptyList()) }
    var confirmEmpty by remember { mutableStateOf(false) }
    var forever by remember { mutableStateOf<Trash.Item?>(null) }
    LaunchedEffect(reload) { items = withContext(Dispatchers.IO) { Trash.purge(); Trash.items() } }
    fun refresh() { reload++; onChanged() }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(14.dp))
            .background(c.surface).border(1.dp, c.separator, RoundedCornerShape(14.dp)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Schedule, null, tint = c.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.trash_info, Trash.KEEP_DAYS), color = c.text2, style = MaterialTheme.typography.bodySmall)
        }
        if (items.isEmpty()) {
            Text(stringResource(R.string.trash_empty_state), color = c.muted, modifier = Modifier.padding(16.dp).testTag("trash_empty_state"))
            return@Column
        }
        LazyColumn(Modifier.weight(1f, fill = false).testTag("trash_list")) {
            items(items, key = { it.id }) { item ->
                val left = item.daysLeft()
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp).clip(RoundedCornerShape(16.dp))
                    .background(c.surface).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name.removeSuffix(".pdf"), color = c.text, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.trash_deleted_on, DateFormat.getDateInstance(DateFormat.SHORT).format(Date(item.deletedAt))) +
                            " · " + FileIO.human(item.size), color = c.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        Box(Modifier.padding(top = 4.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (left <= 5) Color(0x33E5484D) else c.accent.copy(alpha = .16f)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                            Text(stringResource(R.string.trash_days_left, left), color = if (left <= 5) Color(0xFFFF8A8E) else c.accent,
                                style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    val restoreLabel = stringResource(R.string.trash_restore)
                    val foreverLabel = stringResource(R.string.trash_delete_forever)
                    Box(Modifier.size(48.dp).clickable(role = Role.Button) {
                        App.scope.launch(Dispatchers.Main) {
                            val p = withContext(Dispatchers.IO) { Trash.restore(item) }
                            App.toast(if (p != null) App.str(R.string.trash_restored) else App.str(R.string.err_io))
                            refresh()
                        }
                    }.semantics { contentDescription = restoreLabel }.testTag("trash_restore"), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(38.dp).clip(CircleShape).border(1.5.dp, c.accent, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Outlined.Undo, null, tint = c.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                    Box(Modifier.size(48.dp).clickable(role = Role.Button) { forever = item }
                        .semantics { contentDescription = foreverLabel }.testTag("trash_forever"), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(38.dp).clip(CircleShape).border(1.5.dp, Color(0x66E5484D), CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.DeleteForever, null, tint = Color(0xFFFF8A8E), modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(22.dp))
            .border(1.5.dp, Color(0x66E5484D), RoundedCornerShape(22.dp)).clickable(role = Role.Button) { confirmEmpty = true }
            .padding(12.dp).semantics { role = Role.Button }.testTag("trash_empty"),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.DeleteOutline, null, tint = Color(0xFFFF8A8E), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.trash_empty_all, items.size), color = Color(0xFFFF8A8E), fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
    }
    if (confirmEmpty) SignumDialog(stringResource(R.string.trash_empty_title), { confirmEmpty = false }, stringResource(R.string.trash_delete_forever), {
        confirmEmpty = false
        App.scope.launch(Dispatchers.Main) { withContext(Dispatchers.IO) { Trash.empty() }; refresh() }
    }) { Text(stringResource(R.string.trash_empty_text, items.size), color = c.text) }
    forever?.let { item ->
        SignumDialog(stringResource(R.string.trash_delete_forever), { forever = null }, stringResource(R.string.trash_delete_forever), {
            forever = null
            App.scope.launch(Dispatchers.Main) { withContext(Dispatchers.IO) { Trash.deleteForever(item) }; refresh() }
        }) { Text(stringResource(R.string.trash_forever_text, item.name), color = c.text) }
    }
}
