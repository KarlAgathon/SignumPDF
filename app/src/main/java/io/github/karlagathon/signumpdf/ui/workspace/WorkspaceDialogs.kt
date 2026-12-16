package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Search
import io.github.karlagathon.signumpdf.ui.components.SelectEntry
import io.github.karlagathon.signumpdf.ui.components.SSelect
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import io.github.karlagathon.signumpdf.pdf.DocumentFonts
import io.github.karlagathon.signumpdf.pdf.TextCase
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.drawBehind
import io.github.karlagathon.signumpdf.diagnostics.Diagnostics
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.activity.compose.BackHandler
import io.github.karlagathon.signumpdf.ui.components.CategoryRow
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LayersClear
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.ui.components.SMenu
import io.github.karlagathon.signumpdf.ui.components.MenuEntry
import io.github.karlagathon.signumpdf.pdf.CompressLevel
import io.github.karlagathon.signumpdf.pdf.EditMode
import io.github.karlagathon.signumpdf.pdf.FieldInfo
import io.github.karlagathon.signumpdf.pdf.FieldType
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.LocatedSearchHit
import io.github.karlagathon.signumpdf.pdf.SearchSource
import io.github.karlagathon.signumpdf.sign.SignatureVault
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.components.ToolButton
import io.github.karlagathon.signumpdf.ui.home.QuickPrint
import io.github.karlagathon.signumpdf.ui.sign.SignatureLibraryScreen
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ActionsSheet(st: WsState, a: DocActions) {
    val c = LocalSignum.current
    val s = st.s
    fun act(f: () -> Unit) { st.sheet = false; f() }
    var category by remember { mutableIntStateOf(-1) }
    val titles = listOf(R.string.g_edit, R.string.t_pages, R.string.g_convert,
        R.string.cat_read_translate, R.string.g_security, R.string.cat_document_management)
    val rootScroll = rememberScrollState()
    val categoryScroll = remember(category) { androidx.compose.foundation.ScrollState(0) }
    fun back() {
        if (category >= 0) category = -1 else st.sheet = false
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = ::back,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val maxSheetHeight = maxHeight * .94f
            Box(Modifier.matchParentSize().pointerInput(Unit) {
                detectTapGestures { st.sheet = false }
            })
            androidx.compose.material3.Surface(
                modifier = Modifier.fillMaxWidth().heightIn(max = maxSheetHeight).testTag("document_actions_sheet"),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                color = c.surface,
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (category >= 0) SButton(stringResource(R.string.back), { category = -1 },
                            Modifier.testTag("document_actions_back"), outlined = false)
                        Text(stringResource(if (category >= 0) titles[category] else R.string.viewer_document_options),
                            color = c.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        SButton(stringResource(R.string.close), { st.sheet = false },
                            Modifier.testTag("document_actions_close"), outlined = false)
                    }
                    Column(Modifier.weight(1f, fill = false)
                        .verticalScroll(if (category < 0) rootScroll else categoryScroll)
                        .testTag("document_actions_scroll"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.name, color = c.text2, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                            modifier = Modifier.testTag("action_sheet_filename"))
                        val items: List<Triple<androidx.compose.ui.graphics.vector.ImageVector, Int, () -> Unit>> = listOf<Triple<androidx.compose.ui.graphics.vector.ImageVector, Int, () -> Unit>>(
                            Triple(Icons.Outlined.SwapHoriz, R.string.t_convert) { st.dialog = Dlg.SaveFormat },
                            Triple(Icons.Outlined.TextFields, R.string.t_ocr) { st.dialog = Dlg.Ocr },
                            Triple(Icons.AutoMirrored.Outlined.MenuBook, R.string.t_smart_read) { App.go(Screen.SmartRead(s.id)) },
                            Triple(Icons.Outlined.Layers, R.string.t_pages) { App.go(Screen.Pages(s.id)) },
                            Triple(Icons.Outlined.FactCheck, R.string.t_forms) { st.dialog = Dlg.Forms },
                            Triple(Icons.Outlined.Shield, R.string.t_protect) { st.dialog = Dlg.Protect },
                            Triple(Icons.Outlined.Compress, R.string.compress) { st.dialog = Dlg.Compress },
                            Triple(Icons.Outlined.WaterDrop, R.string.watermark) { st.dialog = Dlg.Watermark },
                            Triple(Icons.Outlined.Collections, R.string.extract_images) { a.extractImages() },
                            Triple(Icons.Outlined.Block, R.string.redact) { st.mode = WsMode.REDACT; App.toast(App.str(R.string.redact_hint)) },
                            Triple(Icons.Outlined.LayersClear, R.string.flatten_annotations) { a.flattenAnnotations() },
                            Triple(Icons.Outlined.GridView, R.string.page_thumbs) { st.dialog = Dlg.Thumbs },
                            Triple(Icons.Outlined.BookmarkAdd, R.string.bookmark_add) { st.dialog = Dlg.Bookmark(s.lastPage.coerceIn(0, s.geoms.size - 1)) },
                            Triple(Icons.Outlined.FormatListNumbered, R.string.t_page_numbers) { st.dialog = Dlg.PageNumbers },
                            Triple(Icons.Outlined.Approval, R.string.t_stamps) { st.dialog = Dlg.Stamp },
                            Triple(Icons.Outlined.EventRepeat, R.string.t_repeat_month) { st.dialog = Dlg.RepeatMonth },
                            Triple(Icons.Outlined.WorkspacePremium, R.string.t_cert_sign) { st.dialog = Dlg.CertSign },
                            Triple(Icons.Outlined.VerifiedUser, R.string.t_verify) { a.verifySignatures() },
                            Triple(Icons.Outlined.Summarize, R.string.t_summary) { a.summaryStart() },
                            Triple(Icons.Outlined.RecordVoiceOver, R.string.read_aloud) { App.go(Screen.SmartRead(s.id, autoPlay = true)) },
                            Triple(Icons.Outlined.Translate, R.string.translate) { App.launchBusy(App.str(R.string.loading)) { st.dialog = Dlg.TranslatePick(a.pageTexts().joinToString("\n\n").take(20000)) } },
                            Triple(Icons.Outlined.CleaningServices, R.string.t_sanitize) { a.sanitize() },
                            Triple(Icons.Outlined.Compress, R.string.share_small) { a.shareSmall() },
                            Triple(Icons.Outlined.DarkMode, R.string.night_view) { Prefs.putNightView(!Prefs.nightView) },
                            Triple(Icons.Outlined.Info, R.string.doc_info) { st.dialog = Dlg.Info },
                        ).filter { Prefs.aiSummary || it.second != R.string.t_summary }   // 1.4.0: off = not offered
                        val groups = listOf(
                            setOf(R.string.t_forms, R.string.watermark, R.string.flatten_annotations, R.string.t_stamps, R.string.t_repeat_month),
                            setOf(R.string.t_pages, R.string.page_thumbs, R.string.bookmark_add, R.string.t_page_numbers),
                            setOf(R.string.t_convert, R.string.extract_images),
                            setOf(R.string.t_ocr, R.string.t_smart_read, R.string.t_summary, R.string.read_aloud, R.string.translate),
                            setOf(R.string.t_protect, R.string.redact, R.string.t_cert_sign, R.string.t_verify, R.string.t_sanitize),
                        )
                        val icons = listOf(Icons.Outlined.Draw, Icons.Outlined.Layers, Icons.Outlined.SwapHoriz,
                            Icons.AutoMirrored.Outlined.MenuBook, Icons.Outlined.Shield, Icons.Outlined.Info)
                        fun permitted(label: Int): Boolean {
                            val info = s.info ?: return false
                            return when (label) {
                                R.string.doc_info, R.string.night_view, R.string.page_thumbs, R.string.t_verify, R.string.share_small -> true
                                R.string.t_print -> info.canPrint
                                R.string.t_forms -> info.canFill || info.canModify
                                R.string.t_protect -> info.owner
                                R.string.t_convert, R.string.export, R.string.extract_images, R.string.t_smart_read,
                                R.string.t_summary, R.string.read_aloud, R.string.translate, R.string.t_ocr -> info.canCopy
                                else -> info.canModify
                            }
                        }
                        fun group(title: Int) = groups.indexOfFirst { title in it }.let { if (it < 0) 5 else it }
                        if (category < 0) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SButton(stringResource(R.string.t_print), { act { a.print() } },
                                    Modifier.weight(1f).testTag("document_print"), enabled = permitted(R.string.t_print), icon = Icons.Outlined.Print)
                                SButton(stringResource(R.string.export), { act { st.dialog = Dlg.Export } },
                                    Modifier.weight(1f).testTag("document_export"), enabled = permitted(R.string.export), icon = Icons.Outlined.FileDownload)
                                SButton(stringResource(R.string.search), { act { st.dialog = Dlg.Search } },
                                    Modifier.weight(1f).testTag("document_search"), icon = Icons.Outlined.Search)
                            }
                            CategoryRow(Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.reader_mode),
                                modifier = Modifier.testTag("document_reader")) { act { App.go(Screen.Reader(s.id)) } }
                            if (s.sourceUri != null) CategoryRow(Icons.Outlined.History, stringResource(R.string.versions_title), modifier = Modifier.testTag("document_versions")) { act { st.dialog = Dlg.Versions } }
                            CategoryRow(Icons.Outlined.DocumentScanner, stringResource(R.string.scan_add_page), modifier = Modifier.testTag("document_scan_add"),
                                enabled = permitted(R.string.t_pages)) { act { App.scanTarget = s.id; App.go(Screen.Scan) } }
                            // 1.3.8: Delete — the file goes to the trash (30 days to restore); only a real file on the device
                            val trashPath = remember(s.id) {
                                io.github.karlagathon.signumpdf.data.Prefs.recents.firstOrNull { it.uri == s.sourceUri?.toString() }
                                    ?.takeIf { io.github.karlagathon.signumpdf.ui.home.trashable(it) }?.path
                            }
                            titles.forEachIndexed { index, title ->
                                val summary = items.filter { group(it.second) == index }.take(3).map { stringResource(it.second) }.joinToString(" · ")
                                CategoryRow(icons[index], stringResource(title), summary, Modifier.testTag("document_category_$index")) { category = index }
                            }
                            if (trashPath != null) CategoryRow(Icons.Outlined.DeleteOutline, stringResource(R.string.trash_delete_doc),
                                modifier = Modifier.testTag("document_trash")) { act { st.dialog = Dlg.TrashDoc(trashPath) } }
                        } else items.filter { group(it.second) == category }.forEach { (icon, label, action) ->
                            CategoryRow(icon, stringResource(label), modifier = Modifier.testTag("menu_tile"), enabled = permitted(label)) { act(action) }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun WorkspaceDialogs(st: WsState, a: DocActions, list: LazyListState, scope: CoroutineScope) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val s = st.s
    val dismiss = { a.closeAfterSave = false; st.dialog = null }
    when (val d = st.dialog) {
        null -> Unit

        // next update: empty fields before Save / Share — go back to them, or carry on
        is Dlg.Unfilled -> SignumDialog(stringResource(R.string.unfilled_title), dismiss, stringResource(R.string.unfilled_go_back), {
            st.dialog = null; a.closeAfterSave = false
            st.missingQueue = d.missing; st.missingIndex = 0
            st.goToMissing(d.missing.first())
        }, dismissLabel = null, extraLabel = stringResource(R.string.unfilled_continue), onExtra = {
            st.dialog = null; st.missingAccepted = s.current; d.then()
        }, icon = Icons.Outlined.Info) {
            Text(stringResource(R.string.unfilled_body, d.missing.size), color = c.text)
            val shown = d.missing.take(8)
            shown.forEach { m ->
                Text("• " + m.label.ifBlank { stringResource(R.string.unfilled_unnamed) } + "  ·  " + stringResource(R.string.page_n, m.page + 1),
                    color = if (m.required) c.accent else c.text2, style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("unfilled_item"))
            }
            if (d.missing.size > shown.size) Text(stringResource(R.string.unfilled_more, d.missing.size - shown.size), color = c.muted)
        }

        Dlg.Versions -> {
            val key = s.sourceUri?.toString()
            var versions by remember { mutableStateOf(key?.let { io.github.karlagathon.signumpdf.data.Versions.list(ctx, it) }.orEmpty()) }
            SignumDialog(stringResource(R.string.versions_title), dismiss, dismissLabel = stringResource(R.string.close)) {
                if (versions.isEmpty()) Text(stringResource(R.string.versions_none), color = c.text2)
                versions.forEach { v ->
                    val label = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(v.time)) +
                        "  ·  " + io.github.karlagathon.signumpdf.io.FileIO.human(v.size)
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("version_row"), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = c.text, modifier = Modifier.weight(1f))
                        SButton(stringResource(R.string.versions_open_copy), {
                            st.dialog = null
                            App.openFile(v.file, s.name.removeSuffix(".pdf") + " (" + label.substringBefore("  ·").replace(':', '.') + ").pdf") { o ->
                                App.go(io.github.karlagathon.signumpdf.ui.Screen.Workspace(o.id, io.github.karlagathon.signumpdf.ui.WsMode.VIEW))
                            }
                        }, outlined = false)
                        IconButton(onClick = { io.github.karlagathon.signumpdf.data.Versions.delete(v); versions = io.github.karlagathon.signumpdf.data.Versions.list(ctx, key!!) }) {
                            Icon(Icons.Outlined.Delete, stringResource(R.string.delete), tint = c.text2)
                        }
                    }
                }
                Hint(stringResource(R.string.versions_hint, io.github.karlagathon.signumpdf.data.Versions.KEEP))
            }
        }

        is Dlg.ShareSize -> SignumDialog(stringResource(R.string.share_large_title), dismiss, stringResource(R.string.share_large_small), {
            st.dialog = null; a.shareSmall()
        }, extraLabel = stringResource(R.string.share_large_original), onExtra = { st.dialog = null; a.share() }) {
            Text(stringResource(R.string.share_large_body, io.github.karlagathon.signumpdf.io.FileIO.human(d.bytes)), color = c.text)
        }

        is Dlg.EditSel, is Dlg.EditRun -> {
            val selection = d as? Dlg.EditSel
            val direct = d as? Dlg.EditRun
            val run = direct?.run ?: selection?.run
            val original = selection?.text ?: run!!.text
            val originalRevision = remember(d) { s.current.rev }
            val baseSize = run?.fontSize?.takeIf { it.isFinite() && it > 0f }
            val wasBold = run?.fontName?.contains("Bold", true) == true
            val canStyle = run != null && !run.invisible && run.unicodeComplete && run.opIndices.size == 1 &&
                selection?.caseOnly != true && selection?.scanned != true &&
                (selection == null || selection.text.trim() == run.text.trim())
            var field by rememberSaveable(d, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(original)) }
            var family by rememberSaveable(d) { mutableStateOf<String?>(null) }
            var bold by rememberSaveable(d) { mutableStateOf(wasBold) }
            var italic by rememberSaveable(d) { mutableStateOf(run?.fontName?.contains("Italic", true) == true) }
            var color by rememberSaveable(d) { mutableStateOf<Int?>(null) }
            var sizeInput by rememberSaveable(d) { mutableStateOf(baseSize?.toString().orEmpty()) }
            val exact = parseDocumentFontSize(sizeInput)
            val specified = canStyle && family != null
            val format = if (specified) io.github.karlagathon.signumpdf.pdf.TextFormat(
                bold, (exact ?: baseSize ?: 12f) / (baseSize ?: 12f), color, family, italic) else null
            fun save(value: String) {
                if (value == original && format == null) { dismiss(); return }
                if (selection != null) { a.saveSelectionEdit(selection, value, format); return }
                val target = direct ?: return
                App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
                    var mode = EditMode.NATIVE
                    s.commitNative { src, out ->
                        if (src != originalRevision) throw io.github.karlagathon.signumpdf.pdf.UnsupportedEditException("stale revision")
                        val result = PdfEngine.replaceText(src, out, target.page, target.run.opIndices, value, format = format)
                        if (!result.verified) throw io.github.karlagathon.signumpdf.pdf.UnsupportedEditException("unverified text")
                        mode = result.mode
                    }
                    if (st.dialog == d) st.dialog = null
                    if (mode == EditMode.SCAN_COVERED) App.info = App.str(R.string.edit_scan_covered)
                    else App.toast(App.str(if (mode == EditMode.SUBSTITUTED && format == null) R.string.edit_substituted_short else R.string.edit_saved_short))
                }
            }
            SignumDialog(stringResource(R.string.edit_text), dismiss, stringResource(R.string.save), {
                save(field.text)
            }, confirmEnabled = !specified || exact != null,
                extraLabel = if (direct == null) null else stringResource(R.string.delete), onExtra = { save("") }) {
                STextField(field, { field = it }, stringResource(R.string.text), singleLine = false)
                CasePicker(field, { field = it }, initiallyOpen = selection?.caseOnly == true)
                if (canStyle) {
                    DocumentFontSelect(family, allowOriginal = true) { family = it }
                    family?.let { chosen ->
                        STextField(sizeInput, { sizeInput = it }, stringResource(R.string.text_size_input),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = exact == null)
                        SwitchRow(stringResource(R.string.bold), null, bold) { bold = it }
                        SwitchRow(stringResource(R.string.text_italic), null, italic) { italic = it }
                        ColorRow(color ?: android.graphics.Color.BLACK) { color = it }
                        DocumentTextPreview(field.text, chosen, exact ?: 12f, bold, italic, color ?: android.graphics.Color.BLACK)
                    }
                } else if (selection?.caseOnly != true) Hint(stringResource(R.string.native_style_limited))
                if (run?.unicodeComplete == false) Hint(stringResource(R.string.edit_no_unicode))
                if (run?.invisible == true || selection?.scanned == true) Hint(stringResource(R.string.edit_scan_hint))
            }
        }

        is Dlg.NewText -> {
            val ex = d.existing
            var field by rememberSaveable(d, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(ex?.text.orEmpty())) }
            val text = field.text
            // 1.3.7 beta: a new text starts with the user's last confirmed formatting (kept across fields and restarts)
            val last = remember(d) { NewTextStyle.remembered(DocumentFonts.DEFAULT_ID) }
            var familyId by rememberSaveable(d) { mutableStateOf(ex?.fontFamilyId ?: last.familyId) }
            var italic by rememberSaveable(d) { mutableStateOf(ex?.italic ?: last.italic) }
            var size by rememberSaveable(d) { mutableFloatStateOf(ex?.fontSize ?: last.size) }
            var bold by rememberSaveable(d) { mutableStateOf(ex?.bold ?: last.bold) }
            var color by rememberSaveable(d) { mutableStateOf(ex?.color ?: last.color) }
            val locale = LocalConfiguration.current.locales[0]
            val points = remember(locale) {
                java.text.NumberFormat.getNumberInstance(locale).apply {
                    isGroupingUsed = false
                    maximumFractionDigits = 3
                }
            }
            var sizeInput by rememberSaveable(d) { mutableStateOf(points.format(size.toDouble())) }
            val validSize = parseDocumentFontSize(sizeInput) != null
            val face = remember(ctx, familyId, bold, italic) { documentTypeface(ctx, familyId, bold, italic) }
            // 1.3.7 beta.14 (owner 14.12.2026: "nije moderno, da vidimo na dokumentu odmah"): new text no longer opens a
            // full-screen form — it starts at once with the remembered format; the text is typed on the page and
            // formatted live in the floating text menu (font, size, colour, B / I / U).
            if (ex == null) {
                LaunchedEffect(d) {
                    if (s.info?.canModify != true) { st.dialog = Dlg.Restricted; return@LaunchedEffect }
                    if (!a.redactionGate()) { st.dialog = null; return@LaunchedEffect }
                    val style = last
                    st.dialog = null
                    st.mode = WsMode.EDIT
                    st.tool = Tool.TEXT
                    st.selected = null
                    if (d.page >= 0) st.startNewText(d.page, d.x, d.y, style, d.dateHint)
                    else {
                        st.newTextStyle = style
                        App.toast(App.str(R.string.tap_to_place))
                    }
                }
                return
            }
            SignumDialog(stringResource(if (ex == null) R.string.add_text else R.string.edit_text), dismiss,
                stringResource(if (ex == null) R.string.lock_continue else R.string.ok), {
                if (!validSize || face == null) return@SignumDialog
                if (ex == null) {
                    if (s.info?.canModify != true) { st.dialog = Dlg.Restricted; return@SignumDialog }
                    if (!a.redactionGate()) return@SignumDialog
                    val style = NewTextStyle(familyId, size, bold, italic, color, underline = ex?.underline ?: last.underline)
                    st.dialog = null
                    st.mode = WsMode.EDIT
                    st.tool = Tool.TEXT
                    st.selected = null
                    if (d.page >= 0) st.startNewText(d.page, d.x, d.y, style, d.dateHint)
                    else {
                        st.newTextStyle = style
                        // The persistent toolbar already gives the placement instruction.
                        // A global snackbar would obscure controls even after leaving this document.
                        App.snack.currentSnackbarData?.dismiss()
                    }
                    return@SignumDialog
                }
                if (text.isBlank()) return@SignumDialog
                App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
                    val supported = withContext(Dispatchers.IO) { PdfEngine.supportsDocumentText(text, familyId, bold, italic) }
                    if (!supported) {
                        App.toast(App.str(R.string.text_font_missing_glyph))
                        App.stopOperation(Diagnostics.Outcome.UNSUPPORTED)
                    }
                    val (w, h) = OverlayRender.measureText(ctx, text, size, bold, familyId, italic)
                    st.update(ex.copy(text = text, fontSize = size, bold = bold, color = color,
                        fontFamilyId = familyId, italic = italic, w = w, h = h))
                    st.tool = Tool.SELECT
                    st.dialog = null
                }
            }, confirmEnabled = (ex == null || text.isNotBlank()) && validSize && face != null) {
                val requester = remember { FocusRequester() }
                val keyboard = LocalSoftwareKeyboardController.current
                STextField(field, { field = it },
                    stringResource(if (ex == null) R.string.text_preview_label else R.string.text),
                    Modifier.focusRequester(requester).testTag("text_format_sample"), singleLine = false)
                DocumentFontSelect(familyId) { it?.let { familyId = it } }
                Text(stringResource(R.string.text_size_value, points.format(size.toDouble())),
                    color = c.text2, modifier = Modifier.padding(top = 8.dp))
                STextField(sizeInput, { value ->
                    sizeInput = value
                    parseDocumentFontSize(value)?.let { size = it }
                }, stringResource(R.string.text_size_input), Modifier.testTag("document_font_size_input"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = !validSize,
                    supportingText = { Text(stringResource(R.string.text_size_range)) })
                Slider(size.coerceIn(documentFontSizeRange), {
                    size = kotlin.math.round(it)
                    sizeInput = points.format(size.toDouble())
                }, valueRange = documentFontSizeRange, steps = 41, colors = sliderColors(), modifier = Modifier.testTag("document_font_size_slider"))
                SwitchRow(stringResource(R.string.bold), null, bold) { bold = it }
                SwitchRow(stringResource(R.string.text_italic), null, italic) { italic = it }
                CasePicker(field, { field = it })
                ColorRow(color) { color = it }
                DocumentTextPreview(text, familyId, size, bold, italic, color)
            }
        }

        is Dlg.PageCrop -> {
            val page = d.page
            val geom = s.geoms.getOrNull(page)
            if (geom == null) {
                LaunchedEffect(d) { st.dialog = null }
            } else {
                val revision = s.current.rev
                var preview by remember(d,revision) { mutableStateOf<android.graphics.Bitmap?>(null) }
                var margins by remember(d,revision) { mutableStateOf(listOf(0f,0f,0f,0f)) }
                var finding by remember(d) { mutableStateOf(false) }
                LaunchedEffect(d,revision) {
                    val width=900
                    preview=s.renderer?.render(page,width,(width*geom.height/geom.width).toInt().coerceIn(1,1800))
                }
                SignumDialog(stringResource(R.string.crop),dismiss,stringResource(R.string.apply),{
                    if(s.info?.canModify!=true || s.current.rev!=revision || !a.redactionGate()) return@SignumDialog
                    val (l,t,r,b)=margins
                    if(l+r>=1f-10f/geom.width || t+b>=1f-10f/geom.height) {
                        App.toast(App.str(R.string.crop_invalid)); return@SignumDialog
                    }
                    if(margins.all{it==0f}) { st.dialog=null; return@SignumDialog }
                    App.launchBusy(App.str(R.string.applying),Diagnostics.Operation.PDF_EDIT) {
                        s.commitPages(ctx) { src,out ->
                            PdfTools.crop(src,out,listOf(page),l*geom.width,t*geom.height,r*geom.width,b*geom.height)
                        }
                        st.selected=null; st.nativeSel=null; st.annotSel=null; st.textSel=null
                        st.scans.clear(); st.tool=Tool.SELECT; st.dialog=null
                    }
                },confirmEnabled=preview!=null && !finding && s.info?.canModify==true) {
                    Hint(stringResource(R.string.pages_crop_hint,1))
                    preview?.let { bitmap ->
                        Box(Modifier.fillMaxWidth().height(300.dp),contentAlignment=Alignment.Center) {
                            Box(Modifier.aspectRatio(bitmap.width.toFloat()/bitmap.height)
                                .fillMaxHeight().border(1.dp,c.separator)) {
                                Image(bitmap.asImageBitmap(),null,Modifier.matchParentSize(),contentScale=ContentScale.FillBounds)
                                androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                                    val l=margins[0]*size.width; val t=margins[1]*size.height
                                    val r=(1f-margins[2])*size.width; val b=(1f-margins[3])*size.height
                                    drawRect(Color.Black.copy(alpha=.55f),size=androidx.compose.ui.geometry.Size(l,size.height))
                                    drawRect(Color.Black.copy(alpha=.55f),topLeft=androidx.compose.ui.geometry.Offset(r,0f),
                                        size=androidx.compose.ui.geometry.Size(size.width-r,size.height))
                                    drawRect(Color.Black.copy(alpha=.55f),topLeft=androidx.compose.ui.geometry.Offset(l,0f),
                                        size=androidx.compose.ui.geometry.Size(r-l,t))
                                    drawRect(Color.Black.copy(alpha=.55f),topLeft=androidx.compose.ui.geometry.Offset(l,b),
                                        size=androidx.compose.ui.geometry.Size(r-l,size.height-b))
                                    drawRect(c.accent,topLeft=androidx.compose.ui.geometry.Offset(l,t),
                                        size=androidx.compose.ui.geometry.Size(r-l,b-t),
                                        style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            SButton(stringResource(R.string.scan_auto_edges),{
                                finding=true
                                scope.launch {
                                    try {
                                        // beta.28: first the textured strips (blanket, carpet, wood) beside the paper
                                        val strips=withContext(Dispatchers.IO) {
                                            val px=IntArray(bitmap.width*bitmap.height)
                                            bitmap.getPixels(px,0,bitmap.width,0,0,bitmap.width,bitmap.height)
                                            io.github.karlagathon.signumpdf.scan.PaperBounds.find(px,bitmap.width,bitmap.height)
                                        }
                                        if(io.github.karlagathon.signumpdf.scan.PaperBounds.cuts(strips) && st.dialog==d && s.current.rev==revision) {
                                            margins=listOf(strips[0],strips[1],1f-strips[2],1f-strips[3])
                                            return@launch
                                        }
                                        val q=withContext(Dispatchers.IO) {
                                            // beta.28 (owner 14.12.2026: scanned form with a blanket on both sides): the corner
                                            // model tells paper from fabric, wood or carpet; the edge finder is the fallback
                                            io.github.karlagathon.signumpdf.scan.DocAlignerModel.detect(ctx, bitmap)
                                                ?.takeIf { it.confidence >= .35f && io.github.karlagathon.signumpdf.scan.CropGeometry.valid(it.corners) &&
                                                    io.github.karlagathon.signumpdf.scan.CropDecision.area(it.corners) in .15f..0.98f }?.corners
                                                ?: run {
                                                    val engine=io.github.karlagathon.signumpdf.scan.OpenCvScanner
                                                    if(!engine.initialize()) null else {
                                                        val px=IntArray(bitmap.width*bitmap.height)
                                                        bitmap.getPixels(px,0,bitmap.width,0,0,bitmap.width,bitmap.height)
                                                        engine.analyze(io.github.karlagathon.signumpdf.scan.QuadDetector.luminance(px),bitmap.width,bitmap.height,px).corners
                                                    }
                                                }
                                        }
                                        if(st.dialog==d && s.current.rev==revision) {
                                            if(q==null) App.toast(App.str(R.string.scan_no_edges))
                                            else {
                                                // inner rectangle of the found page: a slightly tilted page keeps no strip of background
                                                margins=listOf(maxOf(q[0],q[6]),maxOf(q[1],q[3]),1f-minOf(q[2],q[4]),1f-minOf(q[5],q[7]))
                                            }
                                        }
                                    } catch(cancel:kotlinx.coroutines.CancellationException){throw cancel}
                                    catch(failure:Exception){App.fail(failure)}
                                    finally{finding=false}
                                }
                            },Modifier.weight(1f),enabled=!finding)
                            SButton(stringResource(R.string.scan_whole_photo),{margins=listOf(0f,0f,0f,0f)},Modifier.weight(1f),enabled=!finding)
                        }
                    }
                    listOf(R.string.crop_left,R.string.crop_top,R.string.crop_right,R.string.crop_bottom).forEachIndexed { i,label ->
                        val extent=if(i%2==0)geom.width else geom.height
                        val maxMargin=(1f-margins[(i+2)%4]-12f/extent).coerceIn(.001f, .95f)
                        Text(stringResource(label)+": "+java.text.NumberFormat.getNumberInstance().apply{maximumFractionDigits=1}.format(margins[i]*extent*25.4f/72f),color=c.text)
                        Slider(margins[i].coerceIn(0f,maxMargin),{ value ->
                            margins=margins.toMutableList().also{it[i]=value}
                        },valueRange=0f..maxMargin,enabled=!finding,colors=sliderColors())
                    }
                }
            }
        }

        is Dlg.ImageCrop -> {
            val n = d.sel
            var picture by remember(d) { mutableStateOf<android.graphics.Bitmap?>(null) }
            var cut by remember(d) { mutableStateOf(listOf(0f, 0f, 0f, 0f)) }
            LaunchedEffect(d) {
                picture = runCatching {
                    val pdf = s.authorizedWorkingCopy(ctx, io.github.karlagathon.signumpdf.data.DocumentAccess.MODIFY)
                    withContext(Dispatchers.IO) {
                        try {
                            val full = io.github.karlagathon.signumpdf.pdf.PdfEngine.imageBitmap(pdf, n.page, n.img.opIndex)
                            val scale = minOf(1f, 1200f / maxOf(full.width, full.height))
                            if (scale < 1f) android.graphics.Bitmap.createScaledBitmap(full, (full.width * scale).toInt().coerceAtLeast(1),
                                (full.height * scale).toInt().coerceAtLeast(1), true).also { if (it !== full) full.recycle() } else full
                        } finally { pdf.delete() }
                    }
                }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; App.fail(it); st.dialog = null }.getOrNull()
            }
            SignumDialog(stringResource(R.string.crop), dismiss, stringResource(R.string.apply), {
                val (l, t, r, b) = cut
                if (l + r >= .97f || t + b >= .97f) { App.toast(App.str(R.string.crop_invalid)); return@SignumDialog }
                st.dialog = null
                if (cut.any { it > 0f }) a.cropImage(n, l, t, r, b)
            }, confirmEnabled = picture != null && cut.any { it > 0f }) {
                picture?.let { bitmap ->
                    Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.aspectRatio(bitmap.width.toFloat() / bitmap.height).fillMaxHeight().border(1.dp, c.separator)
                            .testTag("image_crop_preview")) {
                            Image(bitmap.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
                            androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                                val l = cut[0] * size.width; val t = cut[1] * size.height
                                val r = (1f - cut[2]) * size.width; val b = (1f - cut[3]) * size.height
                                val shade = Color.Black.copy(alpha = .55f)
                                drawRect(shade, size = androidx.compose.ui.geometry.Size(l, size.height))
                                drawRect(shade, topLeft = androidx.compose.ui.geometry.Offset(r, 0f), size = androidx.compose.ui.geometry.Size(size.width - r, size.height))
                                drawRect(shade, topLeft = androidx.compose.ui.geometry.Offset(l, 0f), size = androidx.compose.ui.geometry.Size(r - l, t))
                                drawRect(shade, topLeft = androidx.compose.ui.geometry.Offset(l, b), size = androidx.compose.ui.geometry.Size(r - l, size.height - b))
                                drawRect(c.accent, topLeft = androidx.compose.ui.geometry.Offset(l, t), size = androidx.compose.ui.geometry.Size(r - l, b - t),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                            }
                        }
                    }
                } ?: Text(stringResource(R.string.loading), color = c.text2)
                listOf(R.string.crop_left, R.string.crop_top, R.string.crop_right, R.string.crop_bottom).forEachIndexed { i, label ->
                    val max = (0.95f - cut[(i + 2) % 4]).coerceIn(.01f, .95f)
                    Text(stringResource(label) + ": " + (cut[i] * 100).toInt() + " %", color = c.text)
                    Slider(cut[i].coerceIn(0f, max), { v -> cut = cut.toMutableList().also { it[i] = v } },
                        valueRange = 0f..max, colors = sliderColors(), enabled = picture != null)
                }
            }
        }

        is Dlg.Note -> {
            var text by remember(d) { mutableStateOf("") }
            SignumDialog(stringResource(R.string.note), dismiss, stringResource(R.string.ok), {
                val note = text
                App.launchBusy(App.str(R.string.applying), Diagnostics.Operation.PDF_EDIT) {
                    s.commitNative(access = io.github.karlagathon.signumpdf.data.DocumentAccess.ANNOTATE) { src, out ->
                        PdfTools.addNote(src, out, d.page, d.x, d.y, note)
                    }
                    st.tool = Tool.SELECT
                    st.annotSel = null
                    st.dialog = null
                }
            }, confirmEnabled = text.isNotBlank()) { STextField(text, { text = it }, stringResource(R.string.note), singleLine = false) }
        }

        is Dlg.Props -> {
            val o = d.overlay
            if (o.kind == OverlayKind.TEXT) {
                LaunchedEffect(d) { st.dialog = Dlg.NewText(o.page, o.cx - o.w / 2, o.cy - o.h / 2, o) }
                return
            }
            var w by remember(d) { mutableStateOf("%.1f".format(o.w)) }
            var h by remember(d) { mutableStateOf("%.1f".format(o.h)) }
            var x by remember(d) { mutableStateOf("%.1f".format(o.cx - o.w / 2)) }
            var y by remember(d) { mutableStateOf("%.1f".format(o.cy - o.h / 2)) }
            var r by remember(d) { mutableStateOf("%.0f".format(o.rotation)) }
            var lock by remember(d) { mutableStateOf(o.lockAspect) }
            var color by remember(d) { mutableStateOf(o.color) }
            var sw by remember(d) { mutableFloatStateOf(o.strokeWidth) }
            var filled by remember(d) { mutableStateOf(o.filled) }
            fun num(v: String) = v.replace(',', '.').toFloatOrNull()
            SignumDialog(stringResource(R.string.properties), dismiss, stringResource(R.string.apply), {
                val nw = num(w) ?: o.w; var nh = num(h) ?: o.h
                if (lock && nw != o.w && (num(h) ?: o.h) == o.h) nh = o.h * nw / o.w
                val nx = num(x) ?: (o.cx - o.w / 2); val ny = num(y) ?: (o.cy - o.h / 2)
                st.update(o.copy(w = nw.coerceAtLeast(2f), h = nh.coerceAtLeast(2f), cx = nx + nw / 2, cy = ny + nh / 2,
                    rotation = num(r) ?: o.rotation, lockAspect = lock, color = color, strokeWidth = sw, filled = filled))
                st.dialog = null
            }) {
                Hint(stringResource(R.string.units_points))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { STextField(x, { x = it }, "X") }; Box(Modifier.weight(1f)) { STextField(y, { y = it }, "Y") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { STextField(w, { w = it }, stringResource(R.string.width)) }; Box(Modifier.weight(1f)) { STextField(h, { h = it }, stringResource(R.string.height)) }
                }
                STextField(r, { r = it }, stringResource(R.string.rotation_deg))
                SwitchRow(stringResource(R.string.lock_aspect), null, lock) { lock = it }
                if (o.kind == OverlayKind.RECT || o.kind == OverlayKind.ELLIPSE)
                    SwitchRow(stringResource(R.string.shape_filled), null, filled) { filled = it }
                if (o.kind == OverlayKind.IMAGE) {
                    // picture opacity (1.2.2), stored in the alpha of the object's colour
                    val op = ((color ushr 24) and 255).let { if (it == 0) 1f else it / 255f }
                    Text(stringResource(R.string.opacity_pct, (op * 100).toInt()), color = c.text2)
                    Slider(op, { v -> color = (color and 0x00FFFFFF) or (kotlin.math.round(v * 255f).toInt().coerceIn(13, 255) shl 24) },
                        valueRange = 0.05f..1f, colors = sliderColors(), modifier = Modifier.testTag("image_opacity"))
                }
                if (o.kind in setOf(OverlayKind.RECT, OverlayKind.ELLIPSE, OverlayKind.LINE)) {
                    ColorRow(color) { color = it }
                    Text(stringResource(R.string.stroke_width, sw), color = c.text2)
                    Slider(sw, { sw = it }, valueRange = 0.5f..8f, colors = sliderColors())
                }
            }
        }

        is Dlg.CopyPages -> {
            var spec by remember(d) { mutableStateOf("1-${s.geoms.size}") }
            // item 21: pages of another size are checked; what does not fit is never cut off silently
            var noFit by remember(d) { mutableStateOf<List<Int>?>(null) }
            var fitting by remember(d) { mutableStateOf<List<Int>>(emptyList()) }
            fun copyTo(pages: List<Int>, shrink: List<Int>) {
                val made = pages.mapNotNull { p -> s.geoms.getOrNull(p)?.let { g -> PageBounds.placeOnPage(d.overlay, p, g)?.copy(id = newId()) } } +
                    shrink.mapNotNull { p -> s.geoms.getOrNull(p)?.let { g -> PageBounds.shrinkToFit(d.overlay.copy(page = p), g).copy(id = newId()) } }
                if (made.isNotEmpty()) s.setOverlays(s.current.overlays + made)
                App.toast(App.str(R.string.copied_to_pages, made.size)); st.dialog = null
            }
            val missing = noFit
            if (missing != null) SignumDialog(stringResource(R.string.copy_to_pages), dismiss, stringResource(R.string.shrink_to_fit), {
                copyTo(fitting, missing)
            }, extraLabel = stringResource(R.string.skip_these_pages), onExtra = { copyTo(fitting, emptyList()) }) {
                Text(stringResource(R.string.object_does_not_fit_pages, missing.joinToString(", ") { (it + 1).toString() }), color = c.text)
            } else SignumDialog(stringResource(R.string.copy_to_pages), dismiss, stringResource(R.string.apply), {
                val groups = PdfTools.parseRanges(spec, s.geoms.size)
                if (groups == null) App.toast(App.str(R.string.bad_range)) else {
                    val pages = groups.flatten().distinct().filter { it != d.overlay.page }
                    val bad = pages.filter { p -> s.geoms.getOrNull(p)?.let { g -> PageBounds.placeOnPage(d.overlay, p, g) } == null }
                    fitting = pages - bad.toSet()
                    if (bad.isEmpty()) copyTo(pages, emptyList()) else noFit = bad
                }
            }) {
                Hint(stringResource(R.string.copy_to_pages_hint))
                STextField(spec, { spec = it }, stringResource(R.string.pages_range))
            }
        }

        is Dlg.NoFit -> SignumDialog(stringResource(R.string.paste), dismiss, stringResource(R.string.shrink_to_fit), {
            st.dialog = null
            s.geoms.getOrNull(d.overlay.page)?.let { g -> st.add(PageBounds.shrinkToFit(d.overlay, g)) }
        }) { Text(stringResource(R.string.object_does_not_fit), color = c.text) }

        is Dlg.FieldRemove -> SignumDialog(stringResource(R.string.field_remove_title), dismiss, stringResource(R.string.delete), {
            st.dialog = null
            val w = d.w
            App.launchBusy(App.str(R.string.applying)) {
                try {
                    s.commitNative(label = io.github.karlagathon.signumpdf.data.HistoryLabel(R.string.history_field_removed, w.page, w.label.take(40))) { a, b ->
                        io.github.karlagathon.signumpdf.pdf.FormEngine.removeWidget(a, b, w.field, w.widget)
                    }
                    st.formSel = null
                } catch (e: io.github.karlagathon.signumpdf.pdf.UnsupportedEditException) { App.toast(App.str(R.string.err_unsupported_edit)) }
            }
        }) {
            Text(stringResource(if (d.w.kind == io.github.karlagathon.signumpdf.pdf.WidgetKind.RADIO && d.w.widgetCount > 1)
                R.string.field_remove_radio_option else R.string.field_remove_text, d.w.label.ifBlank { d.w.field }), color = c.text)
            Hint(stringResource(R.string.field_remove_graphics_hint))
        }

        is Dlg.FieldProps -> FieldPropsDialog(st, d.w, dismiss)

        is Dlg.Link -> SignumDialog(stringResource(R.string.open_link), dismiss, stringResource(R.string.open), {
            st.dialog = null
            val u = Uri.parse(d.uri)
            if (u.scheme in setOf("http", "https", "mailto", "tel")) runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, u)) }
            else App.toast(App.str(R.string.link_blocked))
        }) { Text(d.uri, color = c.text2); Hint(stringResource(R.string.link_warning)) }

        is Dlg.Outline -> SignumDialog(stringResource(R.string.outline), dismiss, dismissLabel = stringResource(R.string.close)) {
            d.items.forEach { o ->
                Text(o.title, color = if (o.page >= 0) c.text else c.muted, modifier = Modifier.fillMaxWidth().clickable(enabled = o.page >= 0) {
                    st.dialog = null; scope.launch { list.animateScrollToItem(o.page) }
                }.padding(start = (o.level * 14).dp, top = 10.dp, bottom = 10.dp))
            }
        }

        is Dlg.History -> {
            val steps = if (d.redo) s.redoSteps() else s.undoSteps()
            var count by remember(d) { mutableIntStateOf(1) }
            val action = stringResource(if (d.redo) R.string.redo else R.string.undo)
            SignumDialog(action, dismiss, action, {
                st.dialog = null
                st.selected = null
                st.nativeSel = null
                st.textSel = null
                scope.launch { if (d.redo) s.redo(count) else s.undo(count) }
            }, confirmEnabled = steps.isNotEmpty()) {
                for ((index, entry) in steps.withIndex()) {
                    val detail = entry.detail?.let { " · $it" }.orEmpty()
                    val page = entry.page?.let { " · " + stringResource(R.string.page_n, it + 1) }.orEmpty()
                    SButton("${index + 1} · ${stringResource(entry.resource)}$detail$page", { count = index + 1 },
                        Modifier.fillMaxWidth().heightIn(min = 48.dp), selected = index < count, outlined = false)
                }
            }
        }

        Dlg.Annotations -> {
            val revision = s.current
            var native by remember(revision) { mutableStateOf<List<Pair<Int, io.github.karlagathon.signumpdf.pdf.AnnotHit>>?>(null) }
            var query by remember { mutableStateOf("") }
            LaunchedEffect(revision) {
                try { native = withContext(Dispatchers.IO) { PdfTools.annotationIndex(revision.rev) } }
                catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                catch (error: Exception) { st.dialog = null; App.fail(error) }
            }
            SignumDialog(stringResource(R.string.manage_annotations), dismiss, dismissLabel = stringResource(R.string.close)) {
                STextField(query, { query = it }, stringResource(R.string.search))
                if (native == null) Hint(stringResource(R.string.loading))
                val marks = revision.overlays.filter { it.kind in setOf(OverlayKind.TEXT, OverlayKind.INK,
                    OverlayKind.RECT, OverlayKind.ELLIPSE, OverlayKind.LINE, OverlayKind.ARROW, OverlayKind.TRIANGLE) }
                val pages = (native.orEmpty().map { it.first } + marks.map { it.page }).distinct().sorted()
                val nativeByPage = native.orEmpty().groupBy { it.first }
                val marksByPage = marks.groupBy { it.page }
                if (native != null && pages.isEmpty()) Hint(stringResource(R.string.hits_n, 0))
                androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth().heightIn(max = 440.dp)) {
                    items(pages.size) { position ->
                        val page = pages[position]
                        val pageLabel = stringResource(R.string.page_n, page + 1)
                        for ((_, hit) in nativeByPage[page].orEmpty()) {
                            val label = listOf(pageLabel, annotName(hit.subtype), hit.contents.take(160)).joinToString(" · ")
                            if (label.contains(query, true) || hit.contents.contains(query, true)) SButton(label, {
                                if (s.current === revision) {
                                    st.selected = null
                                    st.annotSel = page to hit
                                    st.dialog = null
                                    scope.launch { list.scrollToItem(page) }
                                }
                            }, Modifier.fillMaxWidth())
                        }
                        for (mark in marksByPage[page].orEmpty()) {
                            val typeLabel = stringResource(when (mark.kind) {
                                OverlayKind.TEXT -> R.string.text
                                OverlayKind.INK -> R.string.draw
                                OverlayKind.RECT -> R.string.rectangle
                                OverlayKind.ELLIPSE -> R.string.ellipse
                                OverlayKind.LINE -> R.string.line
                                OverlayKind.ARROW -> R.string.arrow
                                OverlayKind.TRIANGLE -> R.string.triangle
                                else -> R.string.an_other
                            })
                            val label = pageLabel + " · " + typeLabel + " " + mark.text.take(160)
                            if (label.contains(query, true) || mark.text.contains(query, true)) SButton(label, {
                                if (s.current === revision) {
                                    st.annotSel = null
                                    st.selected = mark.id
                                    st.dialog = null
                                    scope.launch { list.scrollToItem(page) }
                                }
                            }, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }

        Dlg.Search -> {
            var q by remember { mutableStateOf("") }
            var matchCase by remember { mutableStateOf(false) }
            var wholeWords by remember { mutableStateOf(false) }
            var onlyCurrent by remember { mutableStateOf(false) }
            var hits by remember(q, matchCase, wholeWords, onlyCurrent, s.pointer) { mutableStateOf<List<LocatedSearchHit>?>(null) }
            SignumDialog(stringResource(R.string.search), dismiss, stringResource(R.string.search), {
                val term = q
                val revision = s.current.rev
                val overlays = st.overlays.toList()
                val options = io.github.karlagathon.signumpdf.pdf.SearchOptions(matchCase, wholeWords)
                val page = if (onlyCurrent) list.firstVisibleItemIndex else null
                scope.launch {
                    try {
                        hits = withContext(Dispatchers.IO) { PdfTools.locateMatches(revision, term, overlays, options, page) }
                    } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                    catch (error: Exception) { App.fail(error) }
                }
            }, dismissLabel = stringResource(R.string.close), confirmEnabled = q.isNotBlank()) {
                STextField(q, { q = it }, stringResource(R.string.search_in_document))
                SButton(stringResource(R.string.search_match_case), { matchCase = !matchCase }, selected = matchCase)
                SButton(stringResource(R.string.search_whole_words), { wholeWords = !wholeWords }, selected = wholeWords)
                SButton(stringResource(R.string.search_current_page), { onlyCurrent = !onlyCurrent }, selected = onlyCurrent)
                if (s.info?.canModify == true && !s.pendingRedaction) {
                    var replacing by remember { mutableStateOf(false) }
                    SButton(stringResource(R.string.replace), { replacing = !replacing }, selected = replacing)
                    if (replacing) {
                        var replacement by remember { mutableStateOf("") }
                        val revision = s.current
                        val page = if (onlyCurrent) list.firstVisibleItemIndex else null
                        var plan by remember(q, replacement, matchCase, wholeWords, page, revision) {
                            mutableStateOf<List<PdfEngine.Replacement>?>(null)
                        }
                        val selected = remember(plan) { androidx.compose.runtime.mutableStateListOf<PdfEngine.Replacement>().apply {
                            addAll(plan.orEmpty().filter { it.eligible })
                        } }
                        STextField(replacement, { replacement = it }, stringResource(R.string.replace_with))
                        SButton(stringResource(R.string.review_replacements), {
                            val term = q
                            val value = replacement
                            val options = io.github.karlagathon.signumpdf.pdf.SearchOptions(matchCase, wholeWords)
                            App.launchBusy(App.str(R.string.loading)) {
                                plan = withContext(Dispatchers.IO) {
                                    PdfEngine.planReplacements(revision.rev, term, value, options, page?.let { setOf(it) })
                                }
                            }
                        }, enabled = q.isNotBlank())
                        plan?.let { changes ->
                            if (changes.isEmpty()) Hint(stringResource(R.string.hits_n, 0))
                            changes.forEach { change ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    androidx.compose.material3.Checkbox(change in selected, { checked ->
                                        if (checked) selected.add(change) else selected.remove(change)
                                    }, enabled = change.eligible)
                                    Text(stringResource(R.string.page_n, change.page + 1) + " · " +
                                        change.before + " → " + change.after, color = c.text)
                                }
                            }
                            if (selected.isNotEmpty() && s.info?.hasSignatures == true) Hint(stringResource(R.string.signed_doc_changed))
                            if (selected.isNotEmpty()) SButton(stringResource(
                                if (replacement.isEmpty()) R.string.confirm_text_deletion else R.string.apply
                            ), {
                                val confirmed = selected.toList()
                                if (a.redactionGate()) App.launchBusy(App.str(R.string.applying)) {
                                    s.commitNative { source, out ->
                                        check(s.current === revision && !s.pendingRedaction)
                                        PdfEngine.applyReplacements(source, out, confirmed)
                                    }
                                    st.searchHits = emptyList()
                                    st.dialog = null
                                }
                            })
                        }
                    }
                }
                hits?.let { h ->
                    Text(stringResource(R.string.hits_n, h.size), color = c.text2, modifier = Modifier.padding(vertical = 6.dp))
                    if (h.isEmpty()) Hint(stringResource(R.string.search_none_hint))
                    h.take(200).forEachIndexed { index, hit ->
                        val kind = stringResource(when (hit.source) {
                            SearchSource.PAGE_TEXT -> R.string.search_page_text
                            SearchSource.NOTE -> R.string.note
                            SearchSource.ADDED_TEXT -> R.string.search_added_text
                        })
                        Text(stringResource(R.string.page_n, hit.page + 1) + " · " + kind + " · " + hit.text, color = c.text, maxLines = 2,
                            modifier = Modifier.fillMaxWidth().clickable {
                                st.searchHits = h
                                st.searchIndex = index
                                st.dialog = null
                                scope.launch { list.animateScrollToItem(hit.page) }
                            }.heightIn(min = 48.dp).padding(vertical = 8.dp))
                    }
                }
            }
        }

        Dlg.GoTo -> {
            var n by remember { mutableStateOf("") }
            SignumDialog(stringResource(R.string.go_to_page), dismiss, stringResource(R.string.ok), {
                val p = n.toIntOrNull()
                if (p == null || p < 1 || p > s.geoms.size) App.toast(App.str(R.string.bad_page)) else { st.dialog = null; scope.launch { list.scrollToItem(p - 1) } }
            }) { STextField(n, { n = it.filter { ch -> ch.isDigit() } }, stringResource(R.string.page_of, s.geoms.size)) }
        }

        // next update: Smart Save — Save changes (original) or Save as new copy
        Dlg.Save -> SignumDialog(stringResource(R.string.save), dismiss, stringResource(R.string.save_changes), {
            st.dialog = null; s.sourceUri?.let { a.saveTo(it, newCopy = false) }
        }, extraLabel = stringResource(R.string.save_new_copy), onExtra = { st.dialog = null; a.saveAs() }) {
            Text(stringResource(R.string.save_choice_body), color = c.text)
            SwitchRow(stringResource(R.string.keep_signatures_editable), stringResource(R.string.keep_signatures_editable_sub), !Prefs.flattenOnSave) { Prefs.setFlatten(!it) }

        }

        Dlg.Close -> SignumDialog(stringResource(R.string.unsaved_title), dismiss, stringResource(R.string.save), {
            st.dialog = null; a.closeAfterSave = true; a.requestSave()
        }, extraLabel = stringResource(R.string.discard), onExtra = { st.dialog = null; a.finishClose() }) {
            Text(stringResource(R.string.unsaved_text), color = c.text)
        }

        Dlg.PrintChoice -> SignumDialog(stringResource(R.string.t_print), dismiss, stringResource(R.string.print_current), {
            st.dialog = null; QuickPrint.printSession(s)
        }, extraLabel = stringResource(R.string.print_original), onExtra = { st.dialog = null; QuickPrint.printSession(s, original = true) }) {
            Text(stringResource(R.string.print_choice_text), color = c.text)
        }

        Dlg.ImagePicker -> {
            var found by remember { mutableStateOf<List<io.github.karlagathon.signumpdf.pdf.ImageExport.Found>?>(null) }
            var source by remember { mutableStateOf<java.io.File?>(null) }
            val chosen = remember { androidx.compose.runtime.mutableStateListOf<Int>() }
            LaunchedEffect(Unit) {
                runCatching {
                    s.requireReadableOutput()
                    val src = s.authorizedWorkingCopy(ctx, io.github.karlagathon.signumpdf.data.DocumentAccess.COPY)
                    source = src
                    found = withContext(Dispatchers.IO) { io.github.karlagathon.signumpdf.pdf.ImageExport.list(src) }
                }.onFailure { App.fail(it); st.dialog = null }
            }
            androidx.compose.runtime.DisposableEffect(Unit) { onDispose { source?.delete(); found?.forEach { it.thumb?.recycle() } } }
            val tree = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { uri ->
                val src = source
                if (uri != null && src != null) {
                    val picked = chosen.toSet()
                    App.launchBusy(App.str(R.string.exporting)) {
                        val n = withContext(Dispatchers.IO) {
                            val parent = android.provider.DocumentsContract.buildDocumentUriUsingTree(uri,
                                android.provider.DocumentsContract.getTreeDocumentId(uri))
                            io.github.karlagathon.signumpdf.pdf.ImageExport.exportPng(src, picked) { name ->
                                android.provider.DocumentsContract.createDocument(ctx.contentResolver, parent, "image/png", name)
                                    ?.let { ctx.contentResolver.openOutputStream(it) }
                            }
                        }
                        st.dialog = null
                        App.toast(App.str(R.string.images_extracted, n))
                    }
                }
            }
            val list0 = found
            SignumDialog(stringResource(R.string.images_pick_title), dismiss,
                stringResource(R.string.images_save_png, chosen.size), { if (chosen.isNotEmpty()) tree.launch(null) },
                confirmEnabled = chosen.isNotEmpty()) {
                when {
                    list0 == null -> Text(stringResource(R.string.loading), color = c.text2)
                    list0.isEmpty() -> Text(stringResource(R.string.images_none), color = c.text2)
                    else -> {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.n_selected, chosen.size), color = c.text, modifier = Modifier.weight(1f))
                            io.github.karlagathon.signumpdf.ui.scan.SaveChip(stringResource(R.string.select_all), chosen.size == list0.size,
                                tag = "images_all") { chosen.clear(); chosen.addAll(list0.indices) }
                        }
                        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(androidx.compose.foundation.lazy.grid.GridCells.Adaptive(92.dp),
                            Modifier.fillMaxWidth().heightIn(max = 360.dp).padding(top = 8.dp).testTag("images_grid"),
                            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(list0.size) { i ->
                                val f = list0[i]
                                val on = i in chosen
                                Column(Modifier.clip(RoundedCornerShape(10.dp))
                                    .border(if (on) 2.dp else 1.dp, if (on) androidx.compose.ui.graphics.Color(0xFFC7AA72) else c.separator, RoundedCornerShape(10.dp))
                                    .clickable { if (on) chosen.remove(i) else chosen.add(i) }.padding(4.dp).testTag("image_$i"),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.fillMaxWidth().aspectRatio(1f).background(androidx.compose.ui.graphics.Color(0xFFEDEBE6)),
                                        contentAlignment = Alignment.Center) {
                                        f.thumb?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize(),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
                                    }
                                    Text("${stringResource(R.string.page_n, f.page + 1)} · ${f.width}×${f.height}", color = c.text2,
                                        style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        Dlg.ShareSheet -> {
            val count = s.geoms.size
            var format by remember { mutableStateOf(ShareFormat.PDF) }
            var pick by remember { mutableStateOf(io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.ALL) }
            var range by remember { mutableStateOf("1-$count") }
            var pwOn by remember { mutableStateOf(false) }
            var pw by remember { mutableStateOf("") }
            var lock by remember { mutableStateOf(io.github.karlagathon.signumpdf.data.Prefs.flattenOnSave) }
            var strip by remember { mutableStateOf(false) }
            val current = list.firstVisibleItemIndex
            val chosen = io.github.karlagathon.signumpdf.pdf.PrintLayout.pages(pick, count, current, range)
            val pdf = format == ShareFormat.PDF || format == ShareFormat.SMALL_PDF
            SignumDialog(stringResource(R.string.share), dismiss, stringResource(R.string.share), {
                val pages = chosen ?: return@SignumDialog
                if (pdf && pwOn && pw.isEmpty()) return@SignumDialog
                st.dialog = null
                a.shareWith(format, pages.takeIf { it.size < count }, pw.takeIf { pdf && pwOn }, lock, strip)
            }) {
                Text(stringResource(R.string.share_as), color = c.text2, style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ShareFormat.PDF to R.string.scan_fmt_pdf, ShareFormat.SMALL_PDF to R.string.share_small_pdf,
                        ShareFormat.JPG to R.string.scan_fmt_jpg, ShareFormat.PNG to R.string.scan_fmt_png,
                        ShareFormat.DOCX to R.string.scan_fmt_word).forEach { (f, l) ->
                        io.github.karlagathon.signumpdf.ui.scan.SaveChip(stringResource(l), format == f, tag = "share_fmt_${f.name.lowercase()}") { format = f }
                    }
                }
                if (format == ShareFormat.DOCX) Text(stringResource(R.string.share_word_note), color = c.text2,
                    style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.print_pages), color = c.text2, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 6.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.ALL to stringResource(R.string.print_all_n, count),
                        io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.CURRENT to stringResource(R.string.print_this_page, current + 1),
                        io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.RANGE to stringResource(R.string.print_range)).forEach { (p, l) ->
                        io.github.karlagathon.signumpdf.ui.scan.SaveChip(l, pick == p, tag = "share_pick_${p.name.lowercase()}") { pick = p }
                    }
                }
                if (pick == io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.RANGE)
                    io.github.karlagathon.signumpdf.ui.components.STextField(range, { range = it }, stringResource(R.string.print_range_hint),
                        isError = chosen == null)
                if (pdf) {
                    io.github.karlagathon.signumpdf.ui.scan.SaveSwitchRow(stringResource(R.string.scan_save_pw),
                        stringResource(R.string.scan_save_pw_sub), pwOn, true, "share_pw") { pwOn = it }
                    if (pwOn) io.github.karlagathon.signumpdf.ui.components.STextField(pw, { pw = it },
                        stringResource(R.string.password), password = true)
                }
                io.github.karlagathon.signumpdf.ui.scan.SaveSwitchRow(stringResource(R.string.share_lock),
                    stringResource(R.string.share_lock_sub), lock, true, "share_lock") { lock = it }
                io.github.karlagathon.signumpdf.ui.scan.SaveSwitchRow(stringResource(R.string.share_strip),
                    stringResource(R.string.share_strip_sub), strip, true, "share_strip") { strip = it }
            }
        }

        Dlg.PrintSheet -> {
            val count = s.geoms.size
            var pick by remember { mutableStateOf(io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.ALL) }
            var range by remember { mutableStateOf("1-$count") }
            var perSheet by remember { mutableStateOf(1) }
            val changed = s.dirty || s.current.overlays.isNotEmpty() || s.pointer > 0
            var withChanges by remember { mutableStateOf(true) }
            val current = list.firstVisibleItemIndex
            val chosen = io.github.karlagathon.signumpdf.pdf.PrintLayout.pages(pick, count, current, range)
            SignumDialog(stringResource(R.string.t_print), dismiss, stringResource(R.string.t_print), {
                val pages = chosen ?: return@SignumDialog
                st.dialog = null
                QuickPrint.printSessionWith(s, original = changed && !withChanges,
                    pages = pages.takeIf { it.size < count }, perSheet = perSheet)
            }) {
                Text(stringResource(R.string.print_pages), color = c.text2, style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.ALL to stringResource(R.string.print_all_n, count),
                        io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.CURRENT to stringResource(R.string.print_this_page, current + 1),
                        io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.ODD to stringResource(R.string.print_odd),
                        io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.EVEN to stringResource(R.string.print_even),
                        io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.RANGE to stringResource(R.string.print_range)).forEach { (p, l) ->
                        io.github.karlagathon.signumpdf.ui.scan.SaveChip(l, pick == p, tag = "print_pick_${p.name.lowercase()}") { pick = p }
                    }
                }
                if (pick == io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.RANGE)
                    io.github.karlagathon.signumpdf.ui.components.STextField(range, { range = it }, stringResource(R.string.print_range_hint),
                        isError = chosen == null)
                Text(stringResource(R.string.print_layout), color = c.text2, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 4).forEach { n ->
                        io.github.karlagathon.signumpdf.ui.scan.SaveChip(stringResource(R.string.print_per_sheet, n), perSheet == n,
                            tag = "print_per_$n") { perSheet = n }
                    }
                }
                if (changed) io.github.karlagathon.signumpdf.ui.scan.SaveSwitchRow(stringResource(R.string.print_marks),
                    stringResource(R.string.print_choice_text), withChanges, true, "print_marks") { withChanges = it }
                Text(stringResource(R.string.print_sheets, io.github.karlagathon.signumpdf.pdf.PrintLayout.sheets(chosen?.size ?: 0, perSheet)),
                    color = c.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp).testTag("print_sheets"))
                Text(stringResource(R.string.print_printer_note), color = c.text2, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp))
            }
        }

        Dlg.Ocr -> {
            var scope2 by remember { mutableStateOf(0) } // 0 = this page, 1 = all, 2 = range
            var range by remember { mutableStateOf("1-${s.geoms.size}") }
            var out by remember { mutableStateOf(OcrOutput.SEARCHABLE) }
            var force by remember { mutableStateOf(false) }
            var cyrillic by remember { mutableStateOf(Prefs.cyrillicOcr) }
            SignumDialog(stringResource(R.string.t_ocr), dismiss, stringResource(R.string.start), {
                val pages = when (scope2) {
                    0 -> listOf(list.firstVisibleItemIndex)
                    1 -> s.geoms.indices.toList()
                    else -> PdfTools.parseRanges(range, s.geoms.size)?.flatten()?.distinct()
                }
                if (pages == null) App.toast(App.str(R.string.bad_range)) else { st.dialog = null; a.runOcr(pages, out, force) }
            }) {
                SwitchRow(stringResource(R.string.ocr_serbian), null, cyrillic) {
                    cyrillic = it
                    Prefs.cyrillicOcr = it
                }
                Hint(stringResource(R.string.ocr_info))
                Text(stringResource(R.string.pages), color = c.text2)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(R.string.this_page, R.string.all_pages, R.string.range).forEachIndexed { i, l -> SButton(stringResource(l), { scope2 = i }, selected = scope2 == i) }
                }
                if (scope2 == 2) STextField(range, { range = it }, stringResource(R.string.pages_range))
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.output), color = c.text2)
                listOf(OcrOutput.SEARCHABLE to R.string.ocr_out_searchable, OcrOutput.RECONSTRUCT to R.string.ocr_out_reconstruct, OcrOutput.TEXT to R.string.ocr_out_text).forEach { (o, l) ->
                    SButton(stringResource(l), { out = o }, Modifier.fillMaxWidth().padding(vertical = 3.dp), selected = out == o)
                }
                if (out == OcrOutput.SEARCHABLE) SwitchRow(stringResource(R.string.ocr_force), stringResource(R.string.ocr_force_sub), force) { force = it }
            }
        }

        Dlg.Forms -> FormsDialog(st, a, dismiss)
        Dlg.SmartFill -> SmartFillDialog(st, a, list, scope, dismiss)

        Dlg.Watermark -> {
            var text by remember { mutableStateOf("") }
            var op by remember { mutableFloatStateOf(0.25f) }
            var size by remember { mutableFloatStateOf(54f) }
            var angle by remember { mutableFloatStateOf(45f) }
            var color by remember { mutableIntStateOf(0xFF757575.toInt()) }
            var font by remember { mutableStateOf("DejaVuSans-Bold") }
            var image by remember { mutableStateOf<java.io.File?>(null) }
            var imgFrac by remember { mutableFloatStateOf(0.5f) }
            var tiled by remember { mutableStateOf(false) }
            val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { u ->
                if (u != null) App.launchBusy(App.str(R.string.loading)) {
                    val f = java.io.File(s.dir, "wm_${newId()}.img")
                    withContext(Dispatchers.IO) { io.github.karlagathon.signumpdf.io.FileIO.copyToFile(ctx, u, f, 40L shl 20) }
                    image = f
                }
            }
            // 1.3.7 beta.8 (redesign 1.18): live preview on a page and which pages get the watermark
            val count = s.geoms.size
            var wmPick by remember { mutableStateOf(io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.ALL) }
            var range by remember { mutableStateOf("1-$count") }
            val chosen = io.github.karlagathon.signumpdf.pdf.PrintLayout.pages(wmPick, count, list.firstVisibleItemIndex, range)
            val previewImg = remember(image) { image?.let { runCatching { PdfTools.loadBitmapOriented(it.absolutePath, 600) }.getOrNull() } }
            SignumDialog(stringResource(R.string.watermark), dismiss, stringResource(R.string.apply), {
                val pages = chosen ?: return@SignumDialog
                st.dialog = null; a.watermark(text, op, size, angle, color, font, image, imgFrac, pages.takeIf { it.size < count }?.toSet(), tiled)
            }, confirmEnabled = (text.isNotBlank() || image != null) && chosen != null) {
                val g = s.geoms.getOrNull(list.firstVisibleItemIndex) ?: s.geoms.first()
                Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.Canvas(Modifier.width(150.dp).aspectRatio(g.width / g.height)
                        .border(1.dp, c.separator).background(androidx.compose.ui.graphics.Color.White).testTag("wm_preview")) {
                        val k = this.size.width / g.width
                        // a few grey lines stand for the page's text
                        for (y in 1..9) drawLine(androidx.compose.ui.graphics.Color(0xFFD5D2CB),
                            androidx.compose.ui.geometry.Offset(this.size.width * .1f, this.size.height * y / 10.5f),
                            androidx.compose.ui.geometry.Offset(this.size.width * (if (y % 3 == 0) .6f else .9f), this.size.height * y / 10.5f), 2f)
                        rotate(-angle) {
                            previewImg?.let { bmp ->
                                val w = this.size.width * imgFrac
                                val h = w * bmp.height / bmp.width
                                drawImage(bmp.asImageBitmap(), dstOffset = androidx.compose.ui.unit.IntOffset(((this.size.width - w) / 2).toInt(), ((this.size.height - h) / 2).toInt()),
                                    dstSize = androidx.compose.ui.unit.IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1)), alpha = op)
                            }
                            if (text.isNotBlank()) drawContext.canvas.nativeCanvas.apply {
                                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                    this.color = color; alpha = (op * 255).toInt(); textSize = size * k
                                    textAlign = android.graphics.Paint.Align.CENTER
                                    isFakeBoldText = font.endsWith("Bold")
                                }
                                if (!tiled) drawText(text, this@Canvas.size.width / 2, this@Canvas.size.height / 2 + paint.textSize / 3, paint)
                                else {
                                    val step = paint.measureText(text) + paint.textSize * 2.5f; val stepV = paint.textSize * 4f
                                    val reach = kotlin.math.hypot(this@Canvas.size.width, this@Canvas.size.height)
                                    var j = -((reach / stepV).toInt() + 1)
                                    while (j * stepV < reach) {
                                        var i = -((reach / step).toInt() + 1)
                                        while (i * step < reach) {
                                            drawText(text, this@Canvas.size.width / 2 + i * step + (if (j % 2 == 0) 0f else step / 2),
                                                this@Canvas.size.height / 2 + j * stepV + paint.textSize / 3, paint)
                                            i++
                                        }
                                        j++
                                    }
                                }
                            }
                        }
                    }
                }
                STextField(text, { text = it }, stringResource(R.string.text))
                // beta.26 (1.18): ready texts with one tap, and "repeat over the page"
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(R.string.stamp_copy, R.string.stamp_original, R.string.stamp_confidential, R.string.stamp_draft, R.string.stamp_true_copy).forEach { id ->
                        val t = stringResource(id)
                        io.github.karlagathon.signumpdf.ui.scan.SaveChip(t, text == t, tag = "wm_text_$id") { text = t }
                    }
                }
                SwitchRow(stringResource(R.string.wm_tiled), null, tiled) { tiled = it }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.ALL to stringResource(R.string.print_all_n, count),
                        io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.CURRENT to stringResource(R.string.print_this_page, list.firstVisibleItemIndex + 1),
                        io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.ODD to stringResource(R.string.print_odd),
                        io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.EVEN to stringResource(R.string.print_even),
                        io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.RANGE to stringResource(R.string.print_range)).forEach { (p, l) ->
                        io.github.karlagathon.signumpdf.ui.scan.SaveChip(l, wmPick == p, tag = "wm_pick_${p.name.lowercase()}") { wmPick = p }
                    }
                }
                if (wmPick == io.github.karlagathon.signumpdf.pdf.PrintLayout.Pick.RANGE)
                    STextField(range, { range = it }, stringResource(R.string.print_range_hint), isError = chosen == null)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("DejaVuSans" to "Sans", "DejaVuSans-Bold" to "Sans Bold", "DejaVuSerif" to "Serif", "DejaVuSerif-Bold" to "Serif Bold", "DejaVuSansMono" to "Mono")
                        .forEach { (f, l) -> SButton(l, { font = f }, selected = font == f) }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) { PaletteRow(color) { color = it } }
                Text(stringResource(R.string.font_size, size.toInt()), color = c.text2); Slider(size, { size = it }, valueRange = 12f..160f, colors = sliderColors())
                Text(stringResource(R.string.opacity_pct, (op * 100).toInt()), color = c.text2); Slider(op, { op = it }, valueRange = 0.05f..1f, colors = sliderColors())
                Text(stringResource(R.string.rotation_deg), color = c.text2)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(0f, 30f, 45f, 90f).forEach { v -> SButton("${v.toInt()}°", { angle = v }, selected = angle == v) } }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SButton(stringResource(if (image == null) R.string.wm_add_image else R.string.wm_change_image), { pick.launch("image/*") })
                    if (image != null) SButton(stringResource(R.string.delete), { image = null })
                }
                if (image != null) { Text(stringResource(R.string.wm_image_size, (imgFrac * 100).toInt()), color = c.text2); Slider(imgFrac, { imgFrac = it }, valueRange = 0.1f..1.2f, colors = sliderColors()) }
                Hint(stringResource(R.string.watermark_note))
            }
        }

        Dlg.Protect -> {
            var p1 by remember { mutableStateOf("") }
            var p2 by remember { mutableStateOf("") }
            var owner by remember { mutableStateOf("") }
            var pr by remember { mutableStateOf(true) }
            var cp by remember { mutableStateOf(true) }
            var md by remember { mutableStateOf(false) }
            val hasPw = s.password != null
            SignumDialog(stringResource(if (hasPw) R.string.change_password else R.string.t_protect), dismiss, stringResource(R.string.protect_save_as), {
                st.dialog = null; a.protect(p1, owner, pr, cp, md)
            }, confirmEnabled = p1.length >= 4 && p1 == p2,
                extraLabel = if (hasPw) stringResource(R.string.remove_password) else null, onExtra = { st.dialog = null; a.removePassword() }) {
                if (hasPw) Hint(stringResource(R.string.change_password_hint))
                STextField(p1, { p1 = it }, stringResource(R.string.password), password = true)
                STextField(p2, { p2 = it }, stringResource(R.string.password_repeat), password = true)
                if (p2.isNotEmpty() && p1 != p2) Text(stringResource(R.string.password_mismatch), color = c.error)
                STextField(owner, { owner = it }, stringResource(R.string.owner_password_optional), password = true)
                SwitchRow(stringResource(R.string.allow_print), null, pr) { pr = it }
                SwitchRow(stringResource(R.string.allow_copy), null, cp) { cp = it }
                SwitchRow(stringResource(R.string.allow_modify), null, md) { md = it }
                Hint(stringResource(R.string.protect_hint))
            }
        }

        Dlg.Compress -> {
            var level by remember { mutableStateOf(CompressLevel.BALANCED) }
            SignumDialog(stringResource(R.string.compress), dismiss, stringResource(R.string.start), { st.dialog = null; a.compress(level) }) {
                if (!s.pendingRedaction && s.info?.canCopy == true && s.info?.canModify == true) {
                    io.github.karlagathon.signumpdf.ui.tools.TargetSizeControl(s.name, s.current.rev.length()) { directory, limit ->
                        val snapshot = s.exportCurrent(App.appCtx, stampSignatures = !Prefs.flattenOnSave)
                        try { PdfTools.compressToTarget(snapshot, directory, limit) } finally { snapshot.delete() }
                    }
                }
                listOf(CompressLevel.LOSSLESS to R.string.compress_lossless, CompressLevel.BALANCED to R.string.compress_balanced, CompressLevel.STRONG to R.string.compress_strong).forEach { (l, t) ->
                    SButton(stringResource(t), { level = l }, Modifier.fillMaxWidth().padding(vertical = 3.dp), selected = level == l)
                }
                Hint(stringResource(R.string.compress_hint))
            }
        }

        Dlg.Export -> SignumDialog(stringResource(R.string.export), dismiss, dismissLabel = stringResource(R.string.close)) {
            fun go(f: () -> Unit) = { st.dialog = null; f() }
            FormatPicker(
                docs = listOf(
                    OutFormat("docx", "DOC", 0xFF2B6CE0, R.string.fmtt_word, R.string.fmtt_word_sub, go { a.saveAsFormat("docx") }),
                    OutFormat("docx_exact", "DOC", 0xFF1E4FA8, R.string.fmtt_word_look, R.string.fmtt_word_look_sub, go { a.saveAsFormat("docx_exact") }),
                    OutFormat("xlsx", "XLS", 0xFF168C50, R.string.fmtt_excel, R.string.fmtt_excel_sub, go { a.saveAsFormat("xlsx") }),
                    OutFormat("pptx", "PPT", 0xFFD9622B, R.string.fmtt_ppt, R.string.fmtt_ppt_sub, go { a.saveAsFormat("pptx") }),
                    OutFormat("pptx_exact", "PPT", 0xFFB24A1C, R.string.fmtt_ppt_look, R.string.fmtt_ppt_look_sub, go { a.saveAsFormat("pptx_exact") }),
                    OutFormat("txt", "TXT", 0xFF6B6B70, R.string.fmtt_text, R.string.fmtt_text_sub, go { a.exportText() }),
                ),
                images = listOf(
                    OutFormat("jpg", "JPG", 0xFFE0A13A, R.string.fmtt_jpg, R.string.fmtt_jpg_sub, go { a.exportImages(false, 150) }),
                    OutFormat("png", "PNG", 0xFF2F9E60, R.string.fmtt_png, R.string.fmtt_png_sub, go { a.exportImages(true, 150) }),
                    OutFormat("png_hi", "PNG", 0xFF1F7A48, R.string.fmtt_png_hi, R.string.fmtt_png_hi_sub, go { a.exportImages(true, 300) }),
                    OutFormat("img", "IMG", 0xFF7C5CE0, R.string.fmtt_pictures, R.string.fmtt_pictures_sub, go { a.extractImages() }),
                ),
            )
        }

        is Dlg.TrashDoc -> io.github.karlagathon.signumpdf.ui.home.TrashConfirmDialog(listOf(java.io.File(d.path).name), dismiss) {
            st.dialog = null
            // the open copy is closed first (unsaved changes go with the document), then the file moves to the trash
            a.finishClose()
            io.github.karlagathon.signumpdf.ui.home.TrashUi.moveToTrash(listOf(d.path))
        }
        Dlg.Info -> {
            val inf = s.info
            SignumDialog(stringResource(R.string.doc_info), dismiss, dismissLabel = stringResource(R.string.close)) {
                Text(s.name, color = c.text)
                Text(stringResource(R.string.info_pages, s.geoms.size), color = c.text2)
                Text(stringResource(R.string.info_size, FileIO.human(s.current.rev.length())), color = c.text2)
                // 1.2.3: metadata stored in the file; missing values are shown as unknown, never guessed
                val unknown = stringResource(R.string.info_unknown)
                val dateFormat = remember { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT) }
                @Composable fun row(label: Int, value: String?) {
                    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Text(stringResource(label), color = c.text2, modifier = Modifier.weight(0.42f),
                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                        Text(value ?: unknown, color = if (value == null) c.text2 else c.text, modifier = Modifier.weight(0.58f),
                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                    }
                }
                if (inf != null) {
                    row(R.string.info_title, inf.title)
                    row(R.string.info_author, inf.author)
                    row(R.string.info_subject, inf.subject)
                    if (inf.keywords != null) row(R.string.info_keywords, inf.keywords)
                    row(R.string.info_creator, inf.creator)
                    row(R.string.info_producer, inf.producer)
                    row(R.string.info_created, inf.created?.let { dateFormat.format(java.util.Date(it)) })
                    row(R.string.info_modified, inf.modified?.let { dateFormat.format(java.util.Date(it)) })
                    row(R.string.info_version, inf.version?.let { "PDF $it" })
                    row(R.string.info_page_size, if (inf.pageWidthPt != null && inf.pageHeightPt != null)
                        "%.0f × %.0f mm".format(inf.pageWidthPt * 25.4f / 72f, inf.pageHeightPt * 25.4f / 72f) else null)
                    row(R.string.info_security, stringResource(if (inf.encrypted || s.password != null) R.string.info_security_protected else R.string.info_security_none))
                    row(R.string.info_fields, inf.fieldCount.toString())
                    row(R.string.info_signatures, inf.signatureCount.toString())
                    // 1.2.3 item 05: the real location as far as Android reveals it; nothing invented
                    val loc = remember(s.sourceUri) { io.github.karlagathon.signumpdf.io.DocLocations.of(ctx, s.sourceUri, ctx.getString(R.string.info_internal_storage)) }
                    row(R.string.info_location, when {
                        s.openedFromCopy -> stringResource(R.string.info_location_copy)
                        loc.path != null -> loc.path
                        loc.provider != null -> stringResource(R.string.info_location_provider, loc.provider)
                        else -> null
                    })
                    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        loc.parent?.let { folder ->
                            SButton(stringResource(R.string.info_open_location), {
                                if (!io.github.karlagathon.signumpdf.io.DocLocations.openFolder(ctx, folder)) App.toast(App.str(R.string.info_open_location_unavailable))
                            }, Modifier.weight(1f).testTag("info_open_location"))
                        }
                        if (loc.path != null || loc.uri != null) SButton(stringResource(R.string.info_copy_location), {
                            ctx.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(
                                android.content.ClipData.newPlainText("location", loc.path ?: loc.uri))
                            App.toast(App.str(R.string.copied))
                        }, Modifier.weight(1f).testTag("info_copy_location"), outlined = loc.parent == null)
                    }
                    if (loc.parent == null && loc.uri != null && !s.openedFromCopy) Hint(stringResource(R.string.info_location_fallback))
                    androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
                    if (s.password != null) Text(stringResource(R.string.info_was_protected), color = c.text2)
                    if (inf.hasForm) Text(stringResource(R.string.info_form), color = c.text2)
                    if (inf.hasXfa) Text(stringResource(R.string.xfa_warning), color = c.error)
                    if (inf.hasSignatures) Text(stringResource(R.string.info_signed), color = c.error)
                    if (!inf.canModify) Text(stringResource(R.string.info_restricted), color = c.error)
                }
                if (!s.sourceWritable) Hint(stringResource(R.string.info_read_only))
            }
        }

        Dlg.SigWarn -> SignumDialog(stringResource(R.string.notice), dismiss, stringResource(R.string.ok), dismiss) {
            Text(stringResource(R.string.sig_warning), color = c.text)
        }

        is Dlg.Comment -> {
            var text by remember(d) { mutableStateOf("") }
            SignumDialog(stringResource(R.string.comment), dismiss, stringResource(R.string.apply), {
                a.markSelection(d.sel, io.github.karlagathon.signumpdf.pdf.MarkupType.HIGHLIGHT, text)
            }, confirmEnabled = text.isNotBlank()) {
                STextField(text, { text = it }, stringResource(R.string.comment), singleLine = false)
                Hint(stringResource(R.string.comment_hint))
            }
        }

        Dlg.RedactConfirm -> SignumDialog(stringResource(R.string.redact_apply), dismiss, stringResource(R.string.redact_create_copy), {
            st.dialog = null; a.applyRedaction()
        }) {
            val n = st.overlays.count { it.kind == io.github.karlagathon.signumpdf.pdf.OverlayKind.REDACT }
            Text(if (n == 0) stringResource(R.string.redact_none) else stringResource(R.string.redact_confirm, n), color = c.text)
        }

        is Dlg.NoteView -> {
            var t by remember(d) { mutableStateOf(d.hit.contents) }
            SignumDialog(stringResource(R.string.note_title), { st.dialog = null; st.annotSel = null }, stringResource(R.string.save), {
                a.setNoteText(d.page, d.hit, t)
            }, extraLabel = stringResource(R.string.remove), onExtra = { st.dialog = null; a.deleteAnnotation(d.page, d.hit) }) {
                if (d.hit.contents.isBlank()) Text(stringResource(R.string.note_empty), color = c.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                STextField(t, { t = it }, stringResource(R.string.note_text), Modifier.fillMaxWidth().heightIn(min = 120.dp), singleLine = false)
            }
        }

        Dlg.DateTime -> {
            var kind by remember { mutableStateOf(Prefs.dtKind) }
            var pat by remember { mutableStateOf(Prefs.dtPattern.coerceIn(0, DATE_PATTERNS.size - 1)) }
            var h24 by remember { mutableStateOf(Prefs.dt24) }
            val text = formatDateTime(java.util.Date(), kind, pat, h24)
            SignumDialog(stringResource(R.string.date_time), dismiss, stringResource(R.string.insert), {
                Prefs.dtKind = kind; Prefs.dtPattern = pat; Prefs.dt24 = h24
                st.dialog = null
                val (w, h) = OverlayRender.measureText(ctx, text, 12f, false)
                st.pendingPlace = Overlay(newId(), OverlayKind.TEXT, 0, 0f, 0f, w, h, text = text, fontSize = 12f)
            }) {
                Text(text, color = c.accent, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, modifier = Modifier.padding(vertical = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(R.string.dt_date, R.string.dt_time, R.string.dt_both).forEachIndexed { i, l -> SButton(stringResource(l), { kind = i }, Modifier.weight(1f), selected = kind == i, outlined = false) }
                }
                if (kind != 1) Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
                    DATE_PATTERNS.indices.forEach { i ->
                        val sample = formatDateTime(java.util.Date(), 0, i, h24)
                        Row(Modifier.fillMaxWidth().clickable { pat = i }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.RadioButton(pat == i, { pat = i })
                            Text(sample, color = c.text)
                        }
                    }
                }
                if (kind != 0) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                    SButton("24h · 23:10", { h24 = true }, Modifier.weight(1f), selected = h24, outlined = false)
                    SButton("12h · 11:10 PM", { h24 = false }, Modifier.weight(1f), selected = !h24, outlined = false)
                }
            }
        }

        Dlg.SaveFormat -> SignumDialog(stringResource(R.string.save_as_format), dismiss) {
            val folders = remember { io.github.karlagathon.signumpdf.io.LocalDocuments(File(ctx.filesDir, "documents")).folders() }
            if (folders.isNotEmpty()) SButton(stringResource(R.string.save_to_local_folder), { st.dialog = Dlg.SaveLocal }, Modifier.fillMaxWidth())
            // 1.4.0 (owner 15.12.2026, mockup "SIGNUM Spremi kao formati"): formats as coloured tiles in two groups
            fun go(f: String) = { st.dialog = null; a.saveAsFormat(f) }
            FormatPicker(
                docs = listOf(
                    OutFormat("pdf", "PDF", 0xFFD9443C, R.string.fmtt_pdf, R.string.fmtt_pdf_sub, go("pdf")),
                    OutFormat("docx", "DOC", 0xFF2B6CE0, R.string.fmtt_word, R.string.fmtt_word_sub, go("docx")),
                    OutFormat("docx_exact", "DOC", 0xFF1E4FA8, R.string.fmtt_word_look, R.string.fmtt_word_look_sub, go("docx_exact")),
                    OutFormat("xlsx", "XLS", 0xFF168C50, R.string.fmtt_excel, R.string.fmtt_excel_sub, go("xlsx")),
                    OutFormat("pptx", "PPT", 0xFFD9622B, R.string.fmtt_ppt, R.string.fmtt_ppt_sub, go("pptx")),
                    OutFormat("pptx_exact", "PPT", 0xFFB24A1C, R.string.fmtt_ppt_look, R.string.fmtt_ppt_look_sub, go("pptx_exact")),
                    OutFormat("txt", "TXT", 0xFF6B6B70, R.string.fmtt_text, R.string.fmtt_text_sub, go("txt")),
                ),
                images = listOf(
                    OutFormat("jpg", "JPG", 0xFFE0A13A, R.string.fmtt_jpg1, R.string.fmtt_jpg1_sub, go("jpg")),
                    OutFormat("png", "PNG", 0xFF2F9E60, R.string.fmtt_png1, R.string.fmtt_png1_sub, go("png")),
                    OutFormat("zip_jpg", "ZIP", 0xFFB8862A, R.string.fmtt_jpg, R.string.fmtt_jpg_sub, go("zip_jpg")),
                    OutFormat("zip_png", "ZIP", 0xFF1F7A48, R.string.fmtt_png, R.string.fmtt_png_sub, go("zip_png")),
                ),
            )
        }

        Dlg.SaveLocal -> {
            val folders = remember { io.github.karlagathon.signumpdf.io.LocalDocuments(File(ctx.filesDir, "documents")).folders() }
            var name by remember { mutableStateOf(s.name.substringBeforeLast('.')) }
            SignumDialog(stringResource(R.string.save_to_local_folder), dismiss) {
                STextField(name, { name = it }, stringResource(R.string.file_name))
                folders.forEach { folder ->
                    SButton(folder.name, { st.dialog = null; a.saveToLocal(folder, name) }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
                }
            }
        }

        Dlg.Toolbar -> SignumDialog(stringResource(R.string.bar_edit), dismiss, stringResource(R.string.done), dismiss,
            extraLabel = stringResource(R.string.bar_reset), onExtra = { Prefs.putToolbar(io.github.karlagathon.signumpdf.data.BarItem.entries.map { it to (it !in setOf(io.github.karlagathon.signumpdf.data.BarItem.PRINT, io.github.karlagathon.signumpdf.data.BarItem.SHARE, io.github.karlagathon.signumpdf.data.BarItem.SAVE)) }) }) {
            Text(stringResource(R.string.bar_hint), color = c.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            val list = Prefs.toolbar
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                list.forEachIndexed { i, (item, on) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(on, { v -> Prefs.putToolbar(list.toMutableList().also { it[i] = item to v }) })
                        Text(stringResource(barLabel(item)), color = c.text, modifier = Modifier.weight(1f))
                        IconButton(onClick = { if (i > 0) Prefs.putToolbar(list.toMutableList().also { val t = it[i - 1]; it[i - 1] = it[i]; it[i] = t }) }, enabled = i > 0) {
                            Icon(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.move_up), tint = if (i > 0) c.text else c.muted)
                        }
                        IconButton(onClick = { if (i < list.size - 1) Prefs.putToolbar(list.toMutableList().also { val t = it[i + 1]; it[i + 1] = it[i]; it[i] = t }) }, enabled = i < list.size - 1) {
                            Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.move_down), tint = if (i < list.size - 1) c.text else c.muted)
                        }
                    }
                }
            }
        }

        Dlg.Restricted -> SignumDialog(stringResource(R.string.notice), dismiss, stringResource(R.string.ok), dismiss) {
            Text(stringResource(R.string.restricted_text), color = c.text)
        }

        is Dlg.SignatureSpot -> {
            if (d.picking) SignumDialogFull(dismiss) {
                SignatureLibraryScreen(pickMode = true, onPicked = { sig ->
                    val rect = PdfTools.fitSignatureSpot(d.bounds, sig.w, sig.h)
                    st.add(Overlay(newId(), OverlayKind.SIGNATURE, d.page,
                        (rect.left + rect.right) / 2, (rect.top + rect.bottom) / 2,
                        rect.width, rect.height, ref = sig.id, lockAspect = true))
                    st.dialog = null
                }, onClose = dismiss)
            } else SignumDialog(stringResource(R.string.signature), dismiss) {
                SButton(stringResource(R.string.my_signatures), { st.dialog = d.copy(picking = true) }, Modifier.fillMaxWidth())
                SButton(stringResource(R.string.text), {
                    st.dialog = Dlg.NewText(d.page, d.bounds.left, d.bounds.top, null)
                }, Modifier.fillMaxWidth())
            }
        }

        Dlg.SigChooser -> SignumDialogFull(dismiss) {
            SignatureLibraryScreen(pickMode = true, onPicked = { sig ->
                st.dialog = null
                val w = 150f; val h = w * sig.h / maxOf(1, sig.w)
                st.pendingPlace = Overlay(newId(), OverlayKind.SIGNATURE, 0, 0f, 0f, w, h, ref = sig.id, lockAspect = true)
                Unit
            }, onClose = dismiss)
        }
        else -> ExtraDialogs(st, a, list, scope)
    }
}

@Composable
fun SignumDialogFull(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().heightIn(max = 2000.dp).background(LocalSignum.current.background)) { content() }
    }
}

@Composable
fun sliderColors() = LocalSignum.current.let { c ->
    SliderDefaults.colors(thumbColor = c.text, activeTrackColor = c.text, inactiveTrackColor = c.separator)
}

@Composable
fun ColorRow(selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.padding(vertical = 6.dp).horizontalScroll(rememberScrollState())) { PaletteRow(selected, onPick) }
}

@Composable
private fun FormsDialog(st: WsState, a: DocActions, dismiss: () -> Unit) {
    val c = LocalSignum.current
    val s = st.s
    var fields by remember { mutableStateOf<List<FieldInfo>?>(null) }
    val values = remember { mutableStateMapOf<String, String>() }
    var flatten by remember { mutableStateOf(false) }
    var manage by remember { mutableStateOf(false) }
    val renames = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(s.current.rev) {
        fields = runCatching { withContext(Dispatchers.IO) { PdfTools.readFields(s.current.rev) } }.getOrDefault(emptyList())
        fields?.forEach { values[it.name] = it.value }
    }
    val editable = fields.orEmpty().filter { it.type != FieldType.SIGNATURE }
    SignumDialog(stringResource(R.string.t_forms), dismiss, if (editable.isNotEmpty()) stringResource(R.string.apply) else null, {
        val changed = editable.filter { values[it.name] != it.value && !it.readOnly }.associate { it.name to (values[it.name] ?: "") }
        st.dialog = null
        if (changed.isEmpty() && !flatten) return@SignumDialog
        App.launchBusy(App.str(R.string.applying)) {
            var failed = emptyList<String>()
            s.commitNative(access = if (flatten) io.github.karlagathon.signumpdf.data.DocumentAccess.MODIFY else io.github.karlagathon.signumpdf.data.DocumentAccess.FILL) { a, b -> failed = PdfTools.fillFields(a, b, changed, flatten) }
            App.toast(if (failed.isEmpty()) App.str(R.string.forms_saved) else App.str(R.string.forms_partial, failed.size))
        }
    }) {
        val f = fields
        val ctx = LocalContext.current
        var addOpen by remember { mutableStateOf(false) }
        var dataOpen by remember { mutableStateOf(false) }
        var tplOpen by remember { mutableStateOf(false) }
        var askOptions by remember { mutableStateOf(false) }
        var saveTpl by remember { mutableStateOf<String?>(null) }
        val importer = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { u -> if (u != null) { st.dialog = null; a.importFormData(u) } }
        fun place(t: io.github.karlagathon.signumpdf.pdf.PdfTools.NewField) { st.dialog = null; st.pendingField = t; App.toast(App.str(R.string.tap_to_place_field)) }
        // 1.2.3 item 23: Fill Form (values, below) and Edit Form (structure) are separate
        if (s.info?.canModify == true) SButton(stringResource(R.string.form_edit_mode), {
            st.dialog = null; st.formEditMode = true; st.formSel = null; st.formAdd = null
            App.helpTip("form_edit", App.str(R.string.form_edit_intro))
        }, Modifier.fillMaxWidth().testTag("forms_edit_mode"))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box {
                SButton(stringResource(R.string.add_field) + " ▾", { addOpen = true })
                SMenu(addOpen, { addOpen = false }, listOf(
                    MenuEntry(ctx.getString(R.string.add_text_field)) { place(io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.TEXT) },
                    MenuEntry(ctx.getString(R.string.add_checkbox)) { place(io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.CHECKBOX) },
                    MenuEntry(ctx.getString(R.string.add_dropdown)) { askOptions = true },
                    MenuEntry(ctx.getString(R.string.add_date_field)) { place(io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.DATE) },
                    MenuEntry(ctx.getString(R.string.add_number_field)) { place(io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.NUMBER) },
                ))
            }
            Box {
                SButton(stringResource(R.string.form_data) + " ▾", { dataOpen = true })
                SMenu(dataOpen, { dataOpen = false }, listOf(
                    MenuEntry(ctx.getString(R.string.formdata_import)) { importer.launch(arrayOf("*/*")) },
                    MenuEntry(ctx.getString(R.string.formdata_export_xfdf)) { st.dialog = null; a.exportFormData("xfdf") },
                    MenuEntry(ctx.getString(R.string.formdata_export_fdf)) { st.dialog = null; a.exportFormData("fdf") },
                    MenuEntry(ctx.getString(R.string.formdata_export_xml)) { st.dialog = null; a.exportFormData("xml") },
                ))
            }
            if (!f.isNullOrEmpty()) Box {
                SButton(stringResource(R.string.form_templates) + " ▾", { tplOpen = true })
                SMenu(tplOpen, { tplOpen = false }, listOf(MenuEntry(ctx.getString(R.string.tpl_save)) { saveTpl = FileIO.baseName(s.name) }) +
                    io.github.karlagathon.signumpdf.data.FormTemplates.list(ctx).map { n ->
                        MenuEntry("↺ $n") {
                            val m = io.github.karlagathon.signumpdf.pdf.FormData.match(io.github.karlagathon.signumpdf.data.FormTemplates.load(ctx, n), f.map { it.name })
                            m.forEach { (k, v) -> values[k] = v }; App.toast(App.str(R.string.tpl_loaded, m.size))
                        }
                    })
            }
            if (Prefs.smartFill) SButton(stringResource(R.string.sf_title), { st.dialog = Dlg.SmartFill }, Modifier.testTag("forms_smart_fill"))
            if (Prefs.smartFill && !f.isNullOrEmpty() && io.github.karlagathon.signumpdf.data.MyData.items.isNotEmpty()) SButton(stringResource(R.string.fill_my_data), {
                val m = io.github.karlagathon.signumpdf.data.MyDataMatch.fill(f.filter { it.type == FieldType.TEXT && !it.readOnly }.map { it.name }, io.github.karlagathon.signumpdf.data.MyData.displayItems { App.str(it) })
                m.forEach { (k, v) -> values[k] = v }
                App.toast(App.str(R.string.my_data_filled, m.size))
            })
        }
        if (askOptions) {
            var opts by remember { mutableStateOf("") }
            SignumDialog(stringResource(R.string.add_dropdown), { askOptions = false }, stringResource(R.string.ok), {
                askOptions = false; st.pendingFieldOptions = opts.split('\n', ';').map { it.trim() }.filter { it.isNotEmpty() }; place(io.github.karlagathon.signumpdf.pdf.PdfTools.NewField.DROPDOWN)
            }, confirmEnabled = opts.isNotBlank()) {
                STextField(opts, { opts = it }, stringResource(R.string.dropdown_options), singleLine = false)
            }
        }
        saveTpl?.let { nm ->
            var name by remember { mutableStateOf(nm) }
            SignumDialog(stringResource(R.string.tpl_save), { saveTpl = null }, stringResource(R.string.save), {
                io.github.karlagathon.signumpdf.data.FormTemplates.save(ctx, name, values.toMap()); saveTpl = null; App.toast(App.str(R.string.saved))
            }, confirmEnabled = name.isNotBlank()) {
                STextField(name, { name = it }, stringResource(R.string.name))
                Hint(stringResource(R.string.tpl_hint))
            }
        }
        if (!f.isNullOrEmpty()) SwitchRow(stringResource(R.string.manage_fields), stringResource(R.string.manage_fields_sub), manage) { manage = it }
        if (manage && f != null) {
            f.forEach { fi ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    STextField(renames[fi.name] ?: fi.name.substringAfterLast('.'), { renames[fi.name] = it }, stringResource(R.string.field_name), Modifier.weight(1f))
                    val nn = renames[fi.name]
                    if (nn != null && nn.isNotBlank() && nn != fi.name.substringAfterLast('.')) SButton(stringResource(R.string.rename), { st.dialog = null; a.renameField(fi.name, nn.trim()) })
                    SButton(stringResource(R.string.delete), { st.dialog = null; a.deleteField(fi.name) })
                }
            }
            Hint(stringResource(R.string.field_move_hint))
        } else when {
            f == null -> Text(stringResource(R.string.loading), color = c.text2)
            s.info?.hasXfa == true && f.isEmpty() -> { Text(stringResource(R.string.xfa_dynamic), color = c.error); SButton(stringResource(R.string.formdata_export_xml), { st.dialog = null; a.exportFormData("xml") }, Modifier.fillMaxWidth()) }
            f.isEmpty() -> Text(stringResource(R.string.no_form_fields), color = c.text2)
            else -> {
                if (s.info?.hasXfa == true) Text(stringResource(R.string.xfa_warning), color = c.error)
                f.forEach { fi ->
                    val label = fi.name + if (fi.page >= 0) " · " + stringResource(R.string.page_n, fi.page + 1) else ""
                    when (fi.type) {
                        FieldType.TEXT -> {
                            if (!fi.readOnly) io.github.karlagathon.signumpdf.pdf.DateHint.field(fi.name, fi.dateFormatAction)?.let {
                                DateSuggestionRow(it) { value -> values[fi.name] = value }
                            }
                            STextField(values[fi.name] ?: "", { if (!fi.readOnly) values[fi.name] = it }, label)
                        }
                        FieldType.CHECK -> SwitchRow(label, null, (values[fi.name] ?: "").let { it.isNotEmpty() && it != "Off" && it != "false" }) { values[fi.name] = it.toString() }
                        FieldType.RADIO, FieldType.CHOICE -> {
                            Text(label, color = c.text2, modifier = Modifier.padding(top = 8.dp))
                            if (fi.options.size <= 4) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                fi.options.forEach { o -> SButton(o, { values[fi.name] = o }, selected = values[fi.name] == o) }
                            } else {
                                io.github.karlagathon.signumpdf.ui.components.SSelect(values[fi.name]?.ifEmpty { null } ?: "—", fi.options.map { o ->
                                    io.github.karlagathon.signumpdf.ui.components.SelectEntry(o, values[fi.name] == o) { values[fi.name] = o } }, Modifier.fillMaxWidth())
                            }
                        }
                        FieldType.SIGNATURE -> Hint(stringResource(R.string.cert_sig_field, fi.name))
                        FieldType.OTHER -> Unit
                    }
                }
                SwitchRow(stringResource(R.string.flatten_form), stringResource(R.string.flatten_form_sub), flatten) { flatten = it }
            }
        }
    }
}


private fun barLabel(b: io.github.karlagathon.signumpdf.data.BarItem): Int = when (b) {
    io.github.karlagathon.signumpdf.data.BarItem.SIGNATURE -> R.string.signature
    io.github.karlagathon.signumpdf.data.BarItem.TEXT -> R.string.text
    io.github.karlagathon.signumpdf.data.BarItem.DRAW -> R.string.draw
    io.github.karlagathon.signumpdf.data.BarItem.SHAPE -> R.string.shape
    io.github.karlagathon.signumpdf.data.BarItem.NOTE -> R.string.note
    io.github.karlagathon.signumpdf.data.BarItem.IMAGE -> R.string.image
    io.github.karlagathon.signumpdf.data.BarItem.DATE -> R.string.date
    io.github.karlagathon.signumpdf.data.BarItem.ERASER -> R.string.eraser
    io.github.karlagathon.signumpdf.data.BarItem.FORMS -> R.string.t_forms
    io.github.karlagathon.signumpdf.data.BarItem.SEARCH -> R.string.search
    io.github.karlagathon.signumpdf.data.BarItem.SMART_READ -> R.string.t_smart_read
    io.github.karlagathon.signumpdf.data.BarItem.PRINT -> R.string.t_print
    io.github.karlagathon.signumpdf.data.BarItem.SHARE -> R.string.share
    io.github.karlagathon.signumpdf.data.BarItem.SAVE -> R.string.save
}

/** Date patterns offered when inserting a date (the month and day names follow the app language). */
val DATE_PATTERNS = listOf("dd.MM.yyyy", "d.M.yyyy", "dd/MM/yyyy", "MM/dd/yyyy", "yyyy-MM-dd", "d. MMMM yyyy", "EEEE, d. MMMM yyyy", "d MMM yyyy", "MMMM yyyy", "dd.MM.yy")

@Composable
internal fun DateSuggestionRow(hint: io.github.karlagathon.signumpdf.pdf.DateHint, onChoose: (String) -> Unit) {
    val language = LocalConfiguration.current.locales[0].language
    val (date, time, both) = hint.suggestions(java.util.Date(), language)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SButton(stringResource(R.string.date_today_suggestion, date), { onChoose(date) }, outlined = false)
        SButton(stringResource(R.string.time_now_suggestion, time), { onChoose(time) }, outlined = false)
        SButton(stringResource(R.string.date_time), { onChoose(both) }, outlined = false)
    }
}

fun formatDateTime(d: java.util.Date, kind: Int, pattern: Int, h24: Boolean): String {
    val loc = java.util.Locale.getDefault()
    val date = java.text.SimpleDateFormat(DATE_PATTERNS[pattern.coerceIn(0, DATE_PATTERNS.size - 1)], loc).format(d)
    val time = java.text.SimpleDateFormat(if (h24) "HH:mm" else "h:mm a", loc).format(d)
    return when (kind) { 1 -> time; 2 -> "$date $time"; else -> date }
}


/** Tile of the document action menu: 32 dp icon, up to 3 lines of label, the whole tile is the touch target. */
@Composable
fun MenuTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier.heightIn(min = 84.dp).clip(shape).testTag("menu_tile")
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        Icon(icon, null, tint = c.text, modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, color = c.text, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 3, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            style = MaterialTheme.typography.bodySmall.copy(hyphens = androidx.compose.ui.text.style.Hyphens.Auto))
    }
}


private val documentFontSizeRange = 6f..48f
private val documentFontSizePattern = Regex("""[0-9]+(?:[.,][0-9]+)?""")

internal fun parseDocumentFontSize(raw: String): Float? {
    val value = raw.trim()
    if (!documentFontSizePattern.matches(value)) return null
    return value.replace(',', '.').toDoubleOrNull()
        ?.takeIf { it.isFinite() && it >= documentFontSizeRange.start && it <= documentFontSizeRange.endInclusive }
        ?.toFloat()
}

internal fun documentTypeface(context: android.content.Context, familyId: String, bold: Boolean, italic: Boolean) =
    runCatching { OverlayRender.typeface(context, bold, familyId, italic) }.getOrNull()

@Composable
internal fun DocumentFontSelect(selected: String?, allowOriginal: Boolean = false, onChange: (String?) -> Unit) {
    val context = LocalContext.current
    val c = LocalSignum.current
    val original = stringResource(R.string.document_original_font)
    val existing = if (allowOriginal) listOf(SelectEntry(original, selected == null) { onChange(null) }) else emptyList()
    SSelect(selected?.let { DocumentFonts.family(it).name } ?: original,
        existing + DocumentFonts.catalog.map { family ->
            SelectEntry(family.name, family.id == selected, labelContent = {
                val face = remember(context, family.id) { documentTypeface(context, family.id, false, false) }
                if (face != null) Text(family.name, color = c.text, fontFamily = FontFamily(face))
                else Text(stringResource(R.string.text_font_unavailable_named, family.name), color = c.error)
            }) { onChange(family.id) }
        }, Modifier.fillMaxWidth(), testTag = "document_font_select")
}

@Composable
private fun DocumentTextPreview(text: String, familyId: String, size: Float, bold: Boolean, italic: Boolean, color: Int) {
    val context = LocalContext.current
    val c = LocalSignum.current
    val ink = Color(color)
    val face = remember(context, familyId, bold, italic) { documentTypeface(context, familyId, bold, italic) }
    Text(stringResource(R.string.text_preview_label), color = c.text2, modifier = Modifier.padding(top = 8.dp))
    if (face == null) {
        Text(stringResource(R.string.text_font_unavailable_named, DocumentFonts.family(familyId).name), color = c.error)
        return
    }
    Text(text.ifBlank { stringResource(R.string.text_preview_sample) }, color = ink, fontSize = size.sp,
        fontFamily = FontFamily(face),
        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp).background(Color.White)
            .padding(10.dp).testTag("document_text_preview"))
    if (ink.luminance() > 0.18f) Hint(stringResource(R.string.text_preview_low_contrast))
}

@Composable
internal fun CasePicker(value: TextFieldValue, onChange: (TextFieldValue) -> Unit, initiallyOpen: Boolean = false) {
    var open by remember { mutableStateOf(initiallyOpen) }
    SButton(stringResource(R.string.text_change_case), { open = true }, outlined = false)
    if (open) SignumDialog(stringResource(R.string.text_change_case), { open = false }) {
        val start = value.selection.min
        val end = value.selection.max
        val range = if (start == end) 0 until value.text.length else start until end
        for ((mode, label) in listOf(
            TextCase.UPPER to R.string.text_case_upper, TextCase.LOWER to R.string.text_case_lower,
            TextCase.SENTENCE to R.string.text_case_sentence, TextCase.TITLE to R.string.text_case_title,
        )) {
            val result = mode.convert(value.text.substring(range.first, range.last + 1))
            SButton(stringResource(label), {
                val changed = value.text.replaceRange(range.first, range.last + 1, result)
                onChange(TextFieldValue(changed, TextRange(range.first, range.first + result.length)))
                open = false
            }, Modifier.fillMaxWidth(), outlined = false)
        }
    }
}

/** Edit Form properties of one real field (1.2.3 item 23): name, read-only, required, multi-line, max length, font size, options. */
@Composable
private fun FieldPropsDialog(st: WsState, w: io.github.karlagathon.signumpdf.pdf.FormWidget, dismiss: () -> Unit) {
    val s = st.s
    val partial = w.field.substringAfterLast('.')
    var name by remember(w.key) { mutableStateOf(partial) }
    var readOnly by remember(w.key) { mutableStateOf(w.readOnly) }
    var required by remember(w.key) { mutableStateOf(w.required) }
    var multiline by remember(w.key) { mutableStateOf(w.multiline) }
    var maxLen by remember(w.key) { mutableStateOf(if (w.maxLen > 0) w.maxLen.toString() else "") }
    var font by remember(w.key) { mutableStateOf(if (w.fontSize > 0f) formatPt(w.fontSize) else "") }
    var options by remember(w.key) { mutableStateOf(w.options.joinToString("\n")) }
    val text = w.kind == io.github.karlagathon.signumpdf.pdf.WidgetKind.TEXT
    val choice = w.kind == io.github.karlagathon.signumpdf.pdf.WidgetKind.COMBO || w.kind == io.github.karlagathon.signumpdf.pdf.WidgetKind.LIST
    SignumDialog(stringResource(R.string.field_properties), dismiss, stringResource(R.string.apply), {
        st.dialog = null
        val props = io.github.karlagathon.signumpdf.pdf.FieldProps(
            name = name.trim().takeIf { it != partial },
            readOnly = readOnly.takeIf { it != w.readOnly },
            required = required.takeIf { it != w.required },
            multiline = if (text) multiline.takeIf { it != w.multiline } else null,
            maxLen = if (text) (maxLen.trim().toIntOrNull() ?: 0).takeIf { it != maxOf(w.maxLen, 0) } else null,
            fontSize = font.trim().replace(',', '.').toFloatOrNull()?.coerceIn(0f, 72f)?.takeIf { it != w.fontSize },
            options = if (choice) options.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.takeIf { it != w.options } else null,
        )
        App.launchBusy(App.str(R.string.applying)) {
            try {
                var newName = w.field
                s.commitNative(label = io.github.karlagathon.signumpdf.data.HistoryLabel(R.string.history_field_changed, w.page, w.label.take(40))) { a, b ->
                    newName = io.github.karlagathon.signumpdf.pdf.FormEngine.setProps(a, b, w.field, props)
                }
                st.formSelectKey = "$newName#${w.widget}"
            } catch (e: io.github.karlagathon.signumpdf.pdf.UnsupportedEditException) { App.toast(App.str(R.string.field_props_refused)) }
        }
    }, confirmEnabled = name.isNotBlank() && !name.contains('.')) {
        STextField(name, { name = it }, stringResource(R.string.field_name))
        SwitchRow(stringResource(R.string.field_read_only_switch), null, readOnly) { readOnly = it }
        SwitchRow(stringResource(R.string.field_required), null, required) { required = it }
        if (text) {
            SwitchRow(stringResource(R.string.field_multiline), null, multiline) { multiline = it }
            STextField(maxLen, { v -> maxLen = v.filter { it.isDigit() }.take(5) }, stringResource(R.string.field_max_length))
        }
        if (text || choice) STextField(font, { v -> font = v.filter { it.isDigit() || it == '.' || it == ',' }.take(5) }, stringResource(R.string.field_font_size))
        if (choice) STextField(options, { options = it }, stringResource(R.string.dropdown_options), singleLine = false)
        Hint(stringResource(R.string.field_props_hint))
    }
}
