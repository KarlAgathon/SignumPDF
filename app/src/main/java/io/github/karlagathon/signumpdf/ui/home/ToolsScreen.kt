package io.github.karlagathon.signumpdf.ui.home

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.ui.text.style.TextOverflow
import io.github.karlagathon.signumpdf.ui.components.SButton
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
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Slideshow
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

private class ToolEntry(val icon: ImageVector, val title: Int, val sub: Int, val cat: Int, val run: () -> Unit)

private const val C_CREATE = 1; private const val C_EDIT = 2; private const val C_PAGES = 3; private const val C_CONVERT = 4; private const val C_READ = 5; private const val C_SECURE = 6

@Composable
fun ToolsScreen() {
    ScreenColumn {
        SignumTopBar(stringResource(R.string.all_tools), onBack = { App.back() })
        Box(Modifier.weight(1f).windowInsetsPadding(WindowInsets.navigationBars)) { ToolsBody(embedded = false) }
    }
}

/** All tools as cards, filtered by category tabs (Sve · Napravi · Uredi · Stranice · Pretvori · Čitaj · Zaštita). */
@Composable
fun ToolsBody(embedded: Boolean) {
    val c = LocalSignum.current
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf(0) }
    var after by remember { mutableStateOf<(android.net.Uri) -> Unit>({}) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(after) }
    fun withPdf(block: (android.net.Uri) -> Unit) { after = block; pick.launch(arrayOf("application/pdf")) }
    fun ws(mode: WsMode, act: StartAction = StartAction.NONE) = withPdf { u -> App.openDocument(u) { App.go(Screen.Workspace(it.id, mode, act)) } }

    val tools = listOf(
        ToolEntry(Icons.Outlined.DocumentScanner, R.string.t_scan, R.string.d_scan, C_CREATE) { App.go(Screen.Scan) },
        ToolEntry(Icons.Outlined.NoteAdd, R.string.t_create, R.string.d_create, C_CREATE) { App.go(Screen.Create) },
        ToolEntry(Icons.Outlined.Image, R.string.tool_images_pdf, R.string.d_images_pdf, C_CREATE) { App.go(Screen.ImagesToPdf(emptyList())) },
        ToolEntry(Icons.Outlined.Edit, R.string.t_edit, R.string.d_edit, C_EDIT) { ws(WsMode.EDIT) },
        ToolEntry(Icons.Outlined.Draw, R.string.t_sign, R.string.d_sign, C_EDIT) { ws(WsMode.SIGN, StartAction.SIGN) },
        ToolEntry(Icons.Outlined.WorkspacePremium, R.string.t_cert_sign, R.string.d_cert_sign, C_SECURE) { ws(WsMode.EDIT, StartAction.CERT_SIGN) },
        ToolEntry(Icons.Outlined.VerifiedUser, R.string.t_verify, R.string.d_verify, C_SECURE) { ws(WsMode.VIEW, StartAction.VERIFY) },
        ToolEntry(Icons.Outlined.Gesture, R.string.my_signatures, R.string.d_signatures, C_EDIT) { App.go(Screen.Signatures) },
        ToolEntry(Icons.Outlined.Approval, R.string.t_stamps, R.string.d_stamps, C_EDIT) { ws(WsMode.EDIT, StartAction.STAMP) },
        ToolEntry(Icons.Outlined.Badge, R.string.t_my_data, R.string.d_my_data, C_EDIT) { App.go(Screen.MyData) },
        ToolEntry(Icons.Outlined.FactCheck, R.string.t_forms, R.string.d_forms, C_EDIT) { ws(WsMode.SIGN, StartAction.FORMS) },
        ToolEntry(Icons.Outlined.EventRepeat, R.string.t_repeat_month, R.string.d_repeat_month, C_EDIT) { ws(WsMode.EDIT, StartAction.REPEAT_MONTH) },
        ToolEntry(Icons.Outlined.BorderColor, R.string.annotate, R.string.d_annotate, C_EDIT) { ws(WsMode.EDIT) },
        ToolEntry(Icons.Outlined.WaterDrop, R.string.watermark, R.string.d_watermark, C_EDIT) { ws(WsMode.VIEW, StartAction.WATERMARK) },
        ToolEntry(Icons.Outlined.FormatListNumbered, R.string.t_page_numbers, R.string.d_page_numbers, C_PAGES) { ws(WsMode.EDIT, StartAction.PAGE_NUMBERS) },
        ToolEntry(Icons.Outlined.Layers, R.string.t_pages, R.string.d_pages, C_PAGES) { withPdf { u -> App.openDocument(u) { App.go(Screen.Pages(it.id)) } } },
        ToolEntry(Icons.Outlined.CallMerge, R.string.merge, R.string.d_merge, C_PAGES) { App.go(Screen.Tool(ToolKind.MERGE)) },
        ToolEntry(Icons.Outlined.CallSplit, R.string.split, R.string.d_split, C_PAGES) { App.go(Screen.Tool(ToolKind.SPLIT)) },
        ToolEntry(Icons.Outlined.ContentCut, R.string.extract_pages, R.string.d_extract_pages, C_PAGES) { App.go(Screen.Tool(ToolKind.EXTRACT_PAGES)) },
        ToolEntry(Icons.Outlined.Compress, R.string.compress, R.string.d_compress, C_PAGES) { App.go(Screen.Tool(ToolKind.COMPRESS)) },
        ToolEntry(Icons.Outlined.DynamicFeed, R.string.batch_title, R.string.d_batch, C_PAGES) { App.go(Screen.Batch(emptyList())) },
        ToolEntry(Icons.Outlined.Compare, R.string.compare, R.string.d_compare, C_READ) { App.go(Screen.Tool(ToolKind.COMPARE)) },
        ToolEntry(Icons.Outlined.SwapHoriz, R.string.t_convert, R.string.d_convert, C_CONVERT) { App.go(Screen.Convert) },
        ToolEntry(Icons.Outlined.TextFields, R.string.t_ocr, R.string.d_ocr, C_CONVERT) { ws(WsMode.VIEW, StartAction.OCR) },
        ToolEntry(Icons.Outlined.Slideshow, R.string.t_export_office, R.string.d_export_office, C_CONVERT) { ws(WsMode.VIEW, StartAction.SAVE_FORMAT) },
        ToolEntry(Icons.Outlined.Translate, R.string.translate, R.string.d_translate, C_READ) { ws(WsMode.VIEW, StartAction.TRANSLATE) },
        ToolEntry(Icons.AutoMirrored.Outlined.MenuBook, R.string.t_smart_read, R.string.d_smart_read, C_READ) { withPdf { u -> App.openDocument(u) { App.go(Screen.SmartRead(it.id)) } } },
        ToolEntry(Icons.Outlined.RecordVoiceOver, R.string.read_aloud, R.string.d_read_aloud, C_READ) { ws(WsMode.VIEW, StartAction.READ_ALOUD) },
        ToolEntry(Icons.Outlined.Summarize, R.string.t_summary, R.string.d_summary, C_READ) { ws(WsMode.VIEW, StartAction.SUMMARY) },
        ToolEntry(Icons.Outlined.Print, R.string.t_print, R.string.d_print, C_READ) { withPdf { QuickPrint.printUri(it) } },
        ToolEntry(Icons.Outlined.Shield, R.string.t_protect, R.string.d_protect, C_SECURE) { App.go(Screen.Tool(ToolKind.PROTECT)) },
        ToolEntry(Icons.Outlined.LockOpen, R.string.unlock, R.string.d_unlock, C_SECURE) { App.go(Screen.Tool(ToolKind.UNLOCK)) },
        ToolEntry(Icons.Outlined.CleaningServices, R.string.t_sanitize, R.string.d_sanitize, C_SECURE) { App.go(Screen.Tool(ToolKind.SANITIZE)) },
        ToolEntry(Icons.Outlined.Block, R.string.redact, R.string.d_redact, C_SECURE) { ws(WsMode.REDACT) },
    )
    val cats = listOf(0 to R.string.cat_all, C_CREATE to R.string.g_create, C_EDIT to R.string.g_edit, C_PAGES to R.string.g_pages, C_CONVERT to R.string.g_convert, C_READ to R.string.g_read, C_SECURE to R.string.g_security)
    Column(Modifier.fillMaxSize()) {
        if (!embedded) Spacer(Modifier.size(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Dims.margin, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            cats.forEach { (k, l) ->
                Column(Modifier.clickable { cat = k }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(l), color = if (cat == k) c.text else c.muted, style = MaterialTheme.typography.titleMedium)
                    Box(Modifier.padding(top = 4.dp).size(28.dp, 2.dp).background(if (cat == k) c.accent else androidx.compose.ui.graphics.Color.Transparent))
                }
            }
        }
        STextField(query, { query = it }, stringResource(R.string.search_tools), Modifier.padding(horizontal = Dims.margin))
        val shown = tools.filter { (cat == 0 || it.cat == cat) && (query.isBlank() || stringResource(it.title).contains(query, true) || stringResource(it.sub).contains(query, true)) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(Dims.gap)) {
            shown.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Dims.gap)) {
                    row.forEach { e ->
                        Column(Modifier.weight(1f).heightIn(min = 132.dp).border(Dims.border, c.accent, RoundedCornerShape(Dims.tileRadius))
                            .clickable(onClick = e.run).padding(14.dp)) {
                            Box(Modifier.size(44.dp).background(c.surface2, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                Icon(e.icon, null, tint = c.accent, modifier = Modifier.size(26.dp))
                            }
                            Spacer(Modifier.size(10.dp))
                            Text(stringResource(e.title), color = c.text, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(stringResource(e.sub), color = c.muted, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.size(16.dp))
        }
    }
}
