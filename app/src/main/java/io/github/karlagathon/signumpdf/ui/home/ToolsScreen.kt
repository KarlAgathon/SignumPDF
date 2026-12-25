package io.github.karlagathon.signumpdf.ui.home

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.ui.components.TileGroup
import io.github.karlagathon.signumpdf.ui.components.TilePages
import io.github.karlagathon.signumpdf.ui.components.bigTile
import io.github.karlagathon.signumpdf.ui.components.tileScale
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.activity.compose.BackHandler
import io.github.karlagathon.signumpdf.ui.components.CategoryRow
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
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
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
import io.github.karlagathon.signumpdf.ui.components.Wordmark
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

private class ToolEntry(val icon: ImageVector, val title: Int, val sub: Int, val cat: Int, val run: () -> Unit)

// next update: 5 groups — Create & edit, Pages, Convert & read, Security, Advanced (rarely used tools)
private const val C_CREATE = 1; private const val C_EDIT = 1; private const val C_PAGES = 3; private const val C_CONVERT = 4; private const val C_READ = 5; private const val C_SECURE = 6; private const val C_ADV = 7

/** beta.26 (1.2 tiles): one colour pair per group, as in the mockup (gold create, blue pages, violet convert …) */
private fun groupColours(cat: Int): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> = when (cat) {
    C_CREATE -> androidx.compose.ui.graphics.Color(0xFFC9A464) to androidx.compose.ui.graphics.Color(0xFF8E6E33)
    C_PAGES -> androidx.compose.ui.graphics.Color(0xFF3B82F6) to androidx.compose.ui.graphics.Color(0xFF1E40AF)
    C_CONVERT -> androidx.compose.ui.graphics.Color(0xFFA855F7) to androidx.compose.ui.graphics.Color(0xFF6D28D9)
    C_SECURE -> androidx.compose.ui.graphics.Color(0xFFEF4444) to androidx.compose.ui.graphics.Color(0xFF991B1B)
    C_READ -> androidx.compose.ui.graphics.Color(0xFF22C55E) to androidx.compose.ui.graphics.Color(0xFF15803D)
    else -> androidx.compose.ui.graphics.Color(0xFF64748B) to androidx.compose.ui.graphics.Color(0xFF334155)
}

/** 1.4.0 (owner: the Advanced tools looked grey): every Advanced tool has its own colour, like the other groups */
private fun toolColours(e: ToolEntry): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
    if (e.cat != C_ADV) return groupColours(e.cat)
    return when (e.title) {
        R.string.t_cert_sign -> androidx.compose.ui.graphics.Color(0xFFC9A464) to androidx.compose.ui.graphics.Color(0xFF8E6E33)
        R.string.t_verify -> androidx.compose.ui.graphics.Color(0xFF22C55E) to androidx.compose.ui.graphics.Color(0xFF15803D)
        R.string.t_repeat_month -> androidx.compose.ui.graphics.Color(0xFFA855F7) to androidx.compose.ui.graphics.Color(0xFF6D28D9)
        R.string.batch_title -> androidx.compose.ui.graphics.Color(0xFFF97316) to androidx.compose.ui.graphics.Color(0xFFC2410C)
        R.string.compare -> androidx.compose.ui.graphics.Color(0xFF3B82F6) to androidx.compose.ui.graphics.Color(0xFF1E40AF)
        else -> androidx.compose.ui.graphics.Color(0xFF14B8A6) to androidx.compose.ui.graphics.Color(0xFF0F766E)
    }
}

@Composable
fun ToolsScreen() {
    ScreenColumn {
        SignumTopBar(stringResource(R.string.all_tools), onBack = { App.back() })
        Box(Modifier.weight(1f).windowInsetsPadding(WindowInsets.navigationBars)) { ToolsBody(embedded = false) }
    }
}

/** All tools as cards in 5 groups (Napravi i uredi · Stranice · Pretvori i čitaj · Sigurnost · Napredno) with search. */
@Composable
fun ToolsBody(embedded: Boolean, initialQuery: String = "") {
    val c = LocalSignum.current
    val searchFocus = remember { FocusRequester() }
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var cat by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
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
        ToolEntry(Icons.Outlined.WorkspacePremium, R.string.t_cert_sign, R.string.d_cert_sign, C_ADV) { ws(WsMode.EDIT, StartAction.CERT_SIGN) },
        ToolEntry(Icons.Outlined.VerifiedUser, R.string.t_verify, R.string.d_verify, C_ADV) { ws(WsMode.VIEW, StartAction.VERIFY) },
        ToolEntry(Icons.Outlined.Gesture, R.string.my_signatures, R.string.d_signatures, C_EDIT) { App.go(Screen.Signatures) },
        ToolEntry(Icons.Outlined.Approval, R.string.t_stamps, R.string.d_stamps, C_EDIT) { ws(WsMode.EDIT, StartAction.STAMP) },
        ToolEntry(Icons.Outlined.Badge, R.string.t_my_data, R.string.d_my_data, C_EDIT) { App.go(Screen.MyData) },
        ToolEntry(Icons.Outlined.FactCheck, R.string.t_forms, R.string.d_forms, C_EDIT) { ws(WsMode.SIGN, StartAction.FORMS) },
        ToolEntry(Icons.Outlined.EventRepeat, R.string.t_repeat_month, R.string.d_repeat_month, C_ADV) { ws(WsMode.EDIT, StartAction.REPEAT_MONTH) },
        ToolEntry(Icons.Outlined.BorderColor, R.string.annotate, R.string.d_annotate, C_EDIT) { ws(WsMode.EDIT) },
        ToolEntry(Icons.Outlined.WaterDrop, R.string.watermark, R.string.d_watermark, C_EDIT) { ws(WsMode.VIEW, StartAction.WATERMARK) },
        ToolEntry(Icons.Outlined.FormatListNumbered, R.string.t_page_numbers, R.string.d_page_numbers, C_PAGES) { ws(WsMode.EDIT, StartAction.PAGE_NUMBERS) },
        ToolEntry(Icons.Outlined.Layers, R.string.t_pages, R.string.d_pages, C_PAGES) { withPdf { u -> App.openDocument(u) { App.go(Screen.Pages(it.id)) } } },
        ToolEntry(Icons.Outlined.CallMerge, R.string.merge, R.string.d_merge, C_PAGES) { App.go(Screen.Tool(ToolKind.MERGE)) },
        ToolEntry(Icons.Outlined.CallSplit, R.string.split, R.string.d_split, C_PAGES) { App.go(Screen.Tool(ToolKind.SPLIT)) },
        ToolEntry(Icons.Outlined.ContentCut, R.string.extract_pages, R.string.d_extract_pages, C_PAGES) { App.go(Screen.Tool(ToolKind.EXTRACT_PAGES)) },
        ToolEntry(Icons.Outlined.Compress, R.string.compress, R.string.d_compress, C_PAGES) { App.go(Screen.Tool(ToolKind.COMPRESS)) },
        ToolEntry(Icons.Outlined.DynamicFeed, R.string.batch_title, R.string.d_batch, C_ADV) { App.go(Screen.Batch(emptyList())) },
        ToolEntry(Icons.Outlined.Compare, R.string.compare, R.string.d_compare, C_ADV) { App.go(Screen.Tool(ToolKind.COMPARE)) },
        ToolEntry(Icons.Outlined.SwapHoriz, R.string.t_convert, R.string.d_convert, C_CONVERT) { App.go(Screen.Convert) },
        ToolEntry(Icons.Outlined.TextFields, R.string.t_ocr, R.string.d_ocr, C_READ) { ws(WsMode.VIEW, StartAction.OCR) },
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
    ).filter { io.github.karlagathon.signumpdf.data.Prefs.aiSummary || it.title != R.string.t_summary }   // 1.4.0: AI summary off = hidden
    val categories = listOf(
        Triple(C_CREATE, Icons.Outlined.NoteAdd, R.string.cat_create_edit),
        Triple(C_PAGES, Icons.Outlined.Layers, R.string.cat_pages_organise),
        Triple(C_CONVERT, Icons.Outlined.SwapHoriz, R.string.t_convert),
        Triple(C_SECURE, Icons.Outlined.Shield, R.string.g_security),
        Triple(C_READ, Icons.AutoMirrored.Outlined.MenuBook, R.string.cat_read_translate),
        Triple(C_ADV, Icons.Outlined.Tune, R.string.cat_advanced),
    )
    BackHandler(enabled = cat != 0 || query.isNotEmpty()) { if (query.isNotEmpty()) query = "" else cat = 0 }
    // every view (home, one group, search) keeps its own place
    val scroll = androidx.compose.runtime.key(cat, query) { rememberScrollState() }
    val home = cat == 0 && query.isBlank()
    val font = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val summaries = mapOf(
        C_CREATE to listOf(R.string.t_scan, R.string.t_sign, R.string.t_edit),
        C_PAGES to listOf(R.string.merge, R.string.split, R.string.compress),
        C_CONVERT to listOf(R.string.cv_pdf_docx),
        C_SECURE to listOf(R.string.t_protect, R.string.redact),
        C_READ to listOf(R.string.t_ocr, R.string.read_aloud),
        C_ADV to listOf(R.string.compare, R.string.batch_title),
    )
    // 1.6.5: the four that are used most stand on top; 1.7.0: they never scroll away
    val top = listOf(R.string.t_scan, R.string.t_sign, R.string.merge, R.string.compress).mapNotNull { id -> tools.firstOrNull { it.title == id } }
    val quickTile: @Composable (ToolEntry, Modifier, Float, Float) -> Unit = { e, modifier, picture, name ->
        Column(modifier.bigTile(e.run, edge = true).testTag("tools_top_${e.title}").padding(horizontal = 3.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(e.icon, null, tint = c.accent, modifier = Modifier.size(picture.dp))
            io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(stringResource(e.title), c.text, Modifier.fillMaxWidth().padding(top = 4.dp), maxSp = name, minSp = 9f, lines = 1)
        }
    }
    val groupTile: @Composable (Triple<Int, ImageVector, Int>, Dp, Modifier, Boolean) -> Unit = { (id, icon, title), height, modifier, sub ->
        BigTile172(icon, stringResource(title), if (sub) summaries.getValue(id).joinToString(" · ") { App.str(it) } else null,
            groupColours(id), height, modifier.bigTile({ cat = id }).testTag("tools_category_$id"))
    }
    Column(Modifier.fillMaxSize()) {
        val fit = io.github.karlagathon.signumpdf.ui.components.fit157()
        if (embedded) {
            Column(Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                if (fit.low) Row(Modifier.fillMaxWidth().padding(horizontal = Dims.margin, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) { Wordmark(Modifier.weight(1f), showVersion = false) }
                else Row(Modifier.fillMaxWidth().height(60.dp).padding(start = Dims.margin, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Wordmark(Modifier.weight(1f), showVersion = true)
                    IconButton(onClick = { searchFocus.requestFocus() }) {
                        Icon(Icons.Outlined.Search, stringResource(R.string.search_tools), tint = c.text)
                    }
                }
                HorizontalDivider(color = c.separator)
            }
        }
        Search158(query, { query = it }, stringResource(R.string.search_tools),
            Modifier.fillMaxWidth().padding(horizontal = Dims.margin, vertical = if (fit.low) 4.dp else 6.dp).height(if (fit.low) 42.dp else 52.dp).focusRequester(searchFocus))
        if (cat != 0 && query.isBlank()) {
            // beta.18: the open group is a heading with a back arrow, not a card that looks like a tool
            val (_, icon, title) = categories.first { it.first == cat }
            Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { cat = 0 }
                .padding(vertical = 8.dp, horizontal = Dims.margin).testTag("tools_group_back"), verticalAlignment = Alignment.CenterVertically) {
                Icon(androidx.compose.material.icons.Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.all_tools), tint = c.text, modifier = Modifier.size(28.dp))
                Icon(icon, null, tint = c.accent, modifier = Modifier.padding(start = 14.dp).size(28.dp))
                Text(stringResource(title), color = c.text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 10.dp))
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxWidth > maxHeight && maxWidth >= 600.dp
            val grow = 1f + (font - 1f).coerceAtLeast(0f) * .5f
            if (home && wide) {
                // lying down: five equal tiles in two rows, everything on one screen
                val order = listOf<Any>(R.string.t_scan, R.string.t_sign, C_CREATE, C_PAGES, C_CONVERT, R.string.merge, R.string.compress, C_SECURE, C_READ, C_ADV)
                val height = ((maxHeight - 26.dp) / 2).coerceIn(96.dp, 220.dp)
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = Dims.margin, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    order.chunked(5).forEachIndexed { line, row ->
                        Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEachIndexed { i, key ->
                                val m = Modifier.weight(1f).fillMaxHeight()
                                // the first two of each row are tools, the other three are groups
                                if (i < 2) top.firstOrNull { it.title == key }?.let { quickTile(it, m, 44f * tileScale(height), 18f) }
                                else groupTile(categories.first { it.first == key }, height, m, false)
                            }
                        }
                    }
                }
            } else if (home) {
                val across = maxWidth
                val s = (across.value / 384f).coerceIn(.85f, 1.4f)
                Column(Modifier.fillMaxSize()) {
                    val quickHeight = (88f * s * grow).dp
                    Row(Modifier.fillMaxWidth().padding(horizontal = Dims.margin, vertical = 4.dp).height(quickHeight), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        top.forEach { quickTile(it, Modifier.weight(1f).fillMaxHeight(), 34f * s, 15f * s) }
                    }
                    val columns = if (across >= 600.dp) 3 else if (across / font < 250.dp) 1 else 2
                    TilePages(listOf(TileGroup(null, categories)), columns, { room, cell ->
                        val rows = (categories.size + columns - 1) / columns
                        ((room - 10.dp * (rows - 1)) / rows).coerceIn(128.dp * grow, maxOf(128.dp * grow, cell * 1.3f))
                    }, scroll, Modifier.weight(1f)) { group, height, m -> groupTile(group, height, m, true) }
                }
            } else {
                // the tools of a group (or of a search) as equal tiles
                val shown = tools.filter { entry ->
                    val label = App.str(entry.title); val summary = App.str(entry.sub)
                    (query.isBlank() && entry.cat == cat) || (query.isNotBlank() &&
                        (label.contains(query.trim(), true) || summary.contains(query.trim(), true)))
                }
                val columns = when {
                    maxWidth >= 900.dp -> 4
                    maxWidth >= 600.dp -> 3
                    maxWidth / font < 250.dp -> 1
                    wide -> 3
                    else -> 2
                }
                TilePages(listOf(TileGroup(null, shown)), columns, { room, cell ->
                    val wanted = if (wide && room < 420.dp) ((room - 10.dp) / 2).coerceIn(120.dp, 170.dp) else (cell * .95f).coerceIn(150.dp, 200.dp)
                    wanted * grow
                }, scroll) { entry, height, m ->
                    BigTile172(entry.icon, stringResource(entry.title), stringResource(entry.sub), toolColours(entry), height,
                        m.bigTile(entry.run).testTag("tool_${entry.title}"))
                }
            }
        }
    }
}

/** 1.7.2: a picture in the colour of its group, the name, and what it does where the tile has room for it */
@Composable
private fun BigTile172(icon: ImageVector, name: String, sub: String?, colours: Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color>,
                       height: Dp, modifier: Modifier) {
    val c = LocalSignum.current
    val s = tileScale(height)
    val font = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val picture = 56f * s
    val left = height.value - picture - 24f - 23f * s * font
    val subLines = if (sub == null) 0 else (left / (18f * s * font)).toInt().coerceIn(0, 3)
    Column(modifier.padding(horizontal = 6.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(picture.dp).clip(RoundedCornerShape((15f * s).dp)).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(colours.first, colours.second))),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size((31f * s).dp))
        }
        Spacer(Modifier.height((6f * s).dp))
        io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(name, c.text, Modifier.fillMaxWidth(), maxSp = 18f * s, minSp = 12f, lines = 1)
        if (subLines > 0) Text(sub!!, color = c.text2, fontSize = (14.5f * s).sp, lineHeight = (18f * s).sp, textAlign = TextAlign.Center,
            maxLines = subLines, overflow = TextOverflow.Ellipsis)
    }
}
