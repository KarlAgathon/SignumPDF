package io.github.karlagathon.signumpdf.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.StartAction
import io.github.karlagathon.signumpdf.ui.ToolKind
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.ScreenColumn
import io.github.karlagathon.signumpdf.ui.components.SectionTitle
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

private class ToolEntry(val icon: ImageVector, val title: Int, val sub: Int, val enabled: Boolean = true, val run: () -> Unit)

@Composable
fun ToolsScreen() {
    val c = LocalSignum.current
    var query by remember { mutableStateOf("") }
    var after by remember { mutableStateOf<(android.net.Uri) -> Unit>({}) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(after) }
    fun withPdf(block: (android.net.Uri) -> Unit) { after = block; pick.launch(arrayOf("application/pdf")) }
    fun ws(mode: WsMode, act: StartAction = StartAction.NONE) = withPdf { u -> App.openDocument(u) { App.go(Screen.Workspace(it.id, mode, act)) } }

    val groups: List<Pair<Int, List<ToolEntry>>> = listOf(
        R.string.g_create to listOf(
            ToolEntry(Icons.Outlined.NoteAdd, R.string.t_create, R.string.d_create) { App.go(Screen.Create) },
            ToolEntry(Icons.Outlined.DocumentScanner, R.string.t_scan, R.string.d_scan) { App.go(Screen.Scan) },
            ToolEntry(Icons.Outlined.Image, R.string.tool_images_pdf, R.string.d_images_pdf) { App.go(Screen.ImagesToPdf(emptyList())) },
        ),
        R.string.g_edit to listOf(
            ToolEntry(Icons.Outlined.Edit, R.string.t_edit, R.string.d_edit) { ws(WsMode.EDIT) },
            ToolEntry(Icons.Outlined.Draw, R.string.t_sign, R.string.d_sign) { ws(WsMode.SIGN, StartAction.SIGN) },
            ToolEntry(Icons.Outlined.Gesture, R.string.my_signatures, R.string.d_signatures) { App.go(Screen.Signatures) },
            ToolEntry(Icons.Outlined.BorderColor, R.string.annotate, R.string.d_annotate) { ws(WsMode.ANNOTATE) },
            ToolEntry(Icons.Outlined.FactCheck, R.string.t_forms, R.string.d_forms) { ws(WsMode.SIGN, StartAction.FORMS) },
            ToolEntry(Icons.Outlined.WaterDrop, R.string.watermark, R.string.d_watermark) { ws(WsMode.VIEW, StartAction.WATERMARK) },
        ),
        R.string.g_pages to listOf(
            ToolEntry(Icons.Outlined.Layers, R.string.t_pages, R.string.d_pages) { withPdf { u -> App.openDocument(u) { App.go(Screen.Pages(it.id)) } } },
            ToolEntry(Icons.Outlined.CallMerge, R.string.merge, R.string.d_merge) { App.go(Screen.Tool(ToolKind.MERGE)) },
            ToolEntry(Icons.Outlined.CallSplit, R.string.split, R.string.d_split) { App.go(Screen.Tool(ToolKind.SPLIT)) },
            ToolEntry(Icons.Outlined.ContentCut, R.string.extract_pages, R.string.d_extract_pages) { App.go(Screen.Tool(ToolKind.EXTRACT_PAGES)) },
            ToolEntry(Icons.Outlined.Compress, R.string.compress, R.string.d_compress) { App.go(Screen.Tool(ToolKind.COMPRESS)) },
            ToolEntry(Icons.Outlined.Compare, R.string.compare, R.string.d_compare) { App.go(Screen.Tool(ToolKind.COMPARE)) },
        ),
        R.string.g_convert to listOf(
            ToolEntry(Icons.Outlined.SwapHoriz, R.string.t_convert, R.string.d_convert) { App.go(Screen.Convert) },
            ToolEntry(Icons.Outlined.TextFields, R.string.t_ocr, R.string.d_ocr) { ws(WsMode.VIEW, StartAction.OCR) },
        ),
        R.string.g_read to listOf(
            ToolEntry(Icons.AutoMirrored.Outlined.MenuBook, R.string.t_smart_read, R.string.d_smart_read) { withPdf { u -> App.openDocument(u) { App.go(Screen.SmartRead(it.id)) } } },
            ToolEntry(Icons.Outlined.Print, R.string.t_print, R.string.d_print) { withPdf { QuickPrint.printUri(it) } },
        ),
        R.string.g_security to listOf(
            ToolEntry(Icons.Outlined.Shield, R.string.t_protect, R.string.d_protect) { App.go(Screen.Tool(ToolKind.PROTECT)) },
            ToolEntry(Icons.Outlined.LockOpen, R.string.unlock, R.string.d_unlock) { App.go(Screen.Tool(ToolKind.UNLOCK)) },
            ToolEntry(Icons.Outlined.Block, R.string.redact, R.string.d_redact_unavailable, enabled = false) { },
        ),
    )

    ScreenColumn {
        SignumTopBar(stringResource(R.string.all_tools), onBack = { App.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Spacer(Modifier.size(12.dp))
            STextField(query, { query = it }, stringResource(R.string.search_tools))
            groups.forEach { (title, entries) ->
                val shown = entries.filter { query.isBlank() || stringResource(it.title).contains(query, true) || stringResource(it.sub).contains(query, true) }
                if (shown.isEmpty()) return@forEach
                SectionTitle(stringResource(title))
                shown.forEach { e ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(enabled = e.enabled, onClick = e.run).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(e.icon, null, tint = if (e.enabled) c.text else c.muted, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(e.title), color = if (e.enabled) c.text else c.muted, style = MaterialTheme.typography.bodyLarge)
                            Text(stringResource(e.sub), color = c.muted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    HorizontalDivider(color = c.separator)
                }
            }
            Spacer(Modifier.size(24.dp))
        }
    }
}
