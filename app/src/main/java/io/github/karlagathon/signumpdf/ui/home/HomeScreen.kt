package io.github.karlagathon.signumpdf.ui.home

import androidx.compose.foundation.layout.Box
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Folder
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.RecentDoc
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.StartAction
import io.github.karlagathon.signumpdf.ui.ToolKind
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.ActionTile
import io.github.karlagathon.signumpdf.ui.components.DocRow
import io.github.karlagathon.signumpdf.ui.components.EmptyState
import io.github.karlagathon.signumpdf.ui.components.MenuEntry
import io.github.karlagathon.signumpdf.ui.components.Panel
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.ScreenColumn
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.Wordmark
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import java.text.DateFormat
import java.util.Date

enum class HomeAction { OPEN, EDIT, SIGN, PRINT, CREATE, CONVERT, OCR, SCAN, SMART_READ, PAGES, FORMS, PROTECT, MORE, SAVE_COPY, EXPORT }

data class HomeTile(val action: HomeAction, val icon: ImageVector, val label: Int)

val homeTiles = listOf(
    HomeTile(HomeAction.OPEN, Icons.Outlined.FolderOpen, R.string.home_open_pdf),
    HomeTile(HomeAction.SCAN, Icons.Outlined.DocumentScanner, R.string.nav_scan),
    HomeTile(HomeAction.EDIT, Icons.Outlined.Edit, R.string.home_edit_pdf),
    HomeTile(HomeAction.SIGN, Icons.Outlined.Draw, R.string.home_sign_pdf),
    HomeTile(HomeAction.PRINT, Icons.Outlined.Print, R.string.home_print_pdf),
    HomeTile(HomeAction.MORE, Icons.Outlined.GridView, R.string.more),
)

/** What happens after a PDF is chosen for a home action. */
fun afterPick(action: HomeAction, uri: Uri) {
    when (action) {
        HomeAction.PRINT -> QuickPrint.printUri(uri)
        HomeAction.PROTECT -> App.openDocument(uri) { App.go(Screen.Workspace(it.id, WsMode.VIEW)); App.info = App.str(R.string.protect_from_sheet) }
        else -> App.openDocument(uri) { s ->
            App.go(
                when (action) {
                    HomeAction.EDIT -> Screen.Workspace(s.id, WsMode.EDIT)
                    HomeAction.SIGN -> Screen.Workspace(s.id, WsMode.SIGN, StartAction.SIGN)
                    HomeAction.OCR -> Screen.Workspace(s.id, WsMode.VIEW, StartAction.OCR)
                    HomeAction.FORMS -> Screen.Workspace(s.id, WsMode.SIGN, StartAction.FORMS)
                    HomeAction.SMART_READ -> Screen.SmartRead(s.id)
                    HomeAction.SAVE_COPY -> Screen.Workspace(s.id, WsMode.VIEW, StartAction.SAVE_COPY)
                    HomeAction.EXPORT -> Screen.Workspace(s.id, WsMode.VIEW, StartAction.EXPORT)
                    HomeAction.PAGES -> Screen.Pages(s.id)
                    else -> Screen.Workspace(s.id, WsMode.VIEW)
                }
            )
        }
    }
}

@Composable
fun HomeScreen() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var pending by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(HomeAction.OPEN) }
    var speedDial by remember { mutableStateOf(false) }
    var exportOptions by remember { mutableStateOf(false) }
    var discardDraft by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var clearRecentDialog by rememberSaveable { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<RecentDoc?>(null) }
    var drafts by remember { mutableStateOf(Sessions.recoverable(ctx)) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
    // first start (and once after the update to 1.1.1): "Protect your Signum", then the permissions
    var askLock by remember { mutableStateOf(!io.github.karlagathon.signumpdf.ui.lock.AppLock.onboardingDone && !underTest()) }
    var askPerms by remember { mutableStateOf(!io.github.karlagathon.signumpdf.data.Prefs.permsAsked && !underTest()) }
    if (askLock) androidx.compose.ui.window.Dialog({ }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false)) {
        io.github.karlagathon.signumpdf.ui.lock.ProtectScreen(onboarding = true) { if (!io.github.karlagathon.signumpdf.ui.lock.AppLock.onboardingDone) io.github.karlagathon.signumpdf.ui.lock.AppLock.skipSetup(); askLock = false }
    }
    else if (askPerms) PermissionsDialog { io.github.karlagathon.signumpdf.data.Prefs.permsAsked = true; askPerms = false }

    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { afterPick(pending, it) } }
    val pickPrintable = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { QuickPrint.printUri(it) } }

    fun run(a: HomeAction) {
        when (a) {
            HomeAction.CREATE -> App.go(Screen.Create)
            HomeAction.CONVERT -> App.go(Screen.Convert)
            HomeAction.SCAN -> App.go(Screen.Scan)
            HomeAction.MORE -> { App.snack.currentSnackbarData?.dismiss(); speedDial = true }
            HomeAction.PRINT -> pickPrintable.launch(arrayOf("application/pdf", "image/*", "text/plain") + io.github.karlagathon.signumpdf.ui.tools.OFFICE_MIMES)
            HomeAction.PROTECT -> App.go(Screen.Tool(ToolKind.PROTECT))
            else -> { pending = a; pickPdf.launch(arrayOf("application/pdf")) }
        }
    }

    fun openRecent(r: RecentDoc, a: HomeAction) {
        val uri = Uri.parse(r.uri)
        if (a == HomeAction.PRINT) QuickPrint.printUri(uri) else afterPick(a, uri)
    }

    @Composable
    fun RecentRows(q: String) {
        HorizontalDivider(color = c.separator, modifier = Modifier.padding(top = 6.dp))
        val recents = if (q.isEmpty()) Prefs.recents else Prefs.recents.filter { it.name.contains(q, true) }
        if (recents.isEmpty()) {
            Text(stringResource(if (Prefs.keepHistory) R.string.no_recents else R.string.history_off), color = c.muted)
        }
        recents.forEach { r ->
            val meta = listOf(
                DateFormat.getDateInstance(DateFormat.SHORT).format(Date(r.lastOpened)), FileIO.human(r.size)
            ).filter { it.isNotEmpty() }.joinToString(" · ")
            DocRow(
                r.name, meta, onClick = { openRecent(r, HomeAction.OPEN) },
                menu = listOf(
                    MenuEntry(stringResource(R.string.t_open)) { openRecent(r, HomeAction.OPEN) },
                    MenuEntry(stringResource(R.string.t_edit)) { openRecent(r, HomeAction.EDIT) },
                    MenuEntry(stringResource(R.string.t_sign)) { openRecent(r, HomeAction.SIGN) },
                    MenuEntry(stringResource(R.string.t_print)) { openRecent(r, HomeAction.PRINT) },
                    MenuEntry(stringResource(R.string.share)) {
                        runCatching {
                            val i = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, Uri.parse(r.uri))
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            ctx.startActivity(Intent.createChooser(i, null))
                        }.onFailure { App.toast(App.str(R.string.err_read)) }
                    },
                    MenuEntry(stringResource(R.string.rename)) { renameTarget = r },
                    MenuEntry(stringResource(R.string.remove_from_recents)) { Prefs.removeRecent(r.uri) },
                ),
            )
            HorizontalDivider(color = c.separator)
        }
    }

    ScreenColumn {
        if (tab == 1) Column(Modifier.weight(1f)) { SignumTopBar(stringResource(R.string.nav_tools)); ToolsBody(embedded = true) }
        if (tab == 2) Column(Modifier.weight(1f)) { SignumTopBar(stringResource(R.string.nav_files)); FilesScreen() }
        if (tab == 3) Column(Modifier.weight(1f)) {
            SignumTopBar(stringResource(R.string.recent_documents), onBack = { tab = 0 })
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(Dims.margin)) {
                if (Prefs.recents.isNotEmpty()) SButton(stringResource(R.string.recents_clear_all), { clearRecentDialog = true })
                RecentRows("")
            }
        }
        BackHandler(enabled = tab != 0) { tab = 0 }
        if (tab == 0) Column(Modifier.weight(1f)) {
            Column(Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                Row(Modifier.fillMaxWidth().height(60.dp).padding(start = Dims.margin, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Wordmark(Modifier.weight(1f))
                    IconButton(onClick = { searching = !searching; query = "" }) {
                        Icon(if (searching) Icons.Outlined.Close else Icons.Outlined.Search, stringResource(R.string.search), tint = c.text)
                    }
                }
                HorizontalDivider(color = c.separator)
            }
            Box(Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin)
                ) {
                    Spacer(Modifier.height(Dims.margin))
                    if (searching) {
                        STextField(query, { query = it }, stringResource(R.string.search_hint))
                        Spacer(Modifier.height(10.dp))
                    }
                    val q = query.trim()
                    val tiles = if (q.isEmpty()) homeTiles else emptyList()
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dims.gap)) {
                        tiles.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(Dims.gap)) {
                                row.forEach { tile ->
                                    ActionTile(tile.icon, stringResource(tile.label), { run(tile.action) }, Modifier.weight(1f), home = true)
                                }
                            }
                        }
                    }

                    if (drafts.isNotEmpty() && q.isEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Panel(Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.recover_title), color = c.text, style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.recover_hint), color = c.muted, style = MaterialTheme.typography.bodySmall)
                            drafts.forEach { d ->
                                Text(d.name + " · " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(d.time)), color = c.text2, modifier = Modifier.padding(top = 8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                                    SButton(stringResource(R.string.restore), {
                                        App.launchBusy(App.str(R.string.opening)) {
                                            val s = Sessions.recover(ctx, d.id)
                                            drafts = Sessions.recoverable(ctx)
                                            if (s != null) App.go(Screen.Workspace(s.id, WsMode.EDIT)) else App.toast(App.str(R.string.err_damaged))
                                        }
                                    })
                                    SButton(stringResource(R.string.discard), { discardDraft = d.id }, outlined = false)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    Text(stringResource(R.string.recent_documents), color = c.text, style = MaterialTheme.typography.titleMedium)
                    if (Prefs.recents.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SButton(stringResource(R.string.recents_clear), { clearRecentDialog = true }, Modifier.weight(1f), outlined = false)
                        SButton(stringResource(R.string.home_view_all), { tab = 3 }, Modifier.weight(1f), outlined = false)
                    }
                    RecentRows(q)
                    Spacer(Modifier.height(16.dp))
                }
                val closeDial = { speedDial = false }
                BackHandler(enabled = speedDial) { closeDial() }
                if (speedDial) Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.62f))
                    .clickable(onClickLabel = stringResource(R.string.close), onClick = closeDial))
                if (speedDial) Column(Modifier.align(Alignment.BottomEnd).padding(12.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (speedDial) {
                        val actions: List<Triple<ImageVector, Int, () -> Unit>> = listOf(
                            Triple(Icons.Outlined.NoteAdd, R.string.quick_new_pdf) { App.go(Screen.Create) },
                            Triple(Icons.Outlined.PhotoLibrary, R.string.quick_gallery) { App.go(Screen.ImagesToPdf(emptyList())) },
                            Triple(Icons.Outlined.CallMerge, R.string.quick_merge) { App.go(Screen.Tool(ToolKind.MERGE)) },
                            Triple(Icons.Outlined.Folder, R.string.nav_files) { tab = 2 },
                        )
                        actions.forEach { (icon, label, action) ->
                            SButton(stringResource(label), { closeDial(); action() }, icon = icon, outlined = false)
                        }
                    }
                    Box(Modifier.size(54.dp).clip(androidx.compose.foundation.shape.CircleShape)
                        .background(c.accent).clickable {
                            closeDial()
                        }.testTag("home_speed_dial"), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.background)
                    }
                }
            }
        }
        BottomNav(tab, { speedDial = false; tab = it },
            onSave = { speedDial = false; run(HomeAction.SAVE_COPY) },
            onExport = { speedDial = false; exportOptions = true },
            onSettings = { speedDial = false; App.go(Screen.Settings) })
    }

    if (clearRecentDialog) SignumDialog(
        stringResource(R.string.recents_clear_title), { clearRecentDialog = false },
        stringResource(R.string.recents_clear_all), {
            Prefs.clearRecents()
            clearRecentDialog = false
        },
    ) { Text(stringResource(R.string.recents_clear_body), color = c.text) }

    if (exportOptions) SignumDialog(stringResource(R.string.export), { exportOptions = false }) {
        SButton(stringResource(R.string.home_open_pdf), { exportOptions = false; run(HomeAction.EXPORT) },
            Modifier.fillMaxWidth(), icon = Icons.Outlined.FolderOpen)
        SButton(stringResource(R.string.quick_convert), { exportOptions = false; run(HomeAction.CONVERT) },
            Modifier.fillMaxWidth().padding(top = 8.dp), icon = Icons.Outlined.FileDownload)
    }

    discardDraft?.let { id ->
        SignumDialog(stringResource(R.string.discard), { discardDraft = null }, stringResource(R.string.discard), {
            Sessions.discard(ctx, id)
            drafts = Sessions.recoverable(ctx)
            discardDraft = null
        }, dismissLabel = stringResource(R.string.cancel)) { Text(stringResource(R.string.home_discard_draft), color = c.text) }
    }
    renameTarget?.let { r ->
        var name by remember(r) { mutableStateOf(r.name) }
        SignumDialog(stringResource(R.string.rename), { renameTarget = null }, stringResource(R.string.ok), {
            val newName = FileIO.sanitize(name)
            runCatching {
                val nu = DocumentsContract.renameDocument(ctx.contentResolver, Uri.parse(r.uri), newName)
                if (nu != null && nu.toString() != r.uri) { Prefs.removeRecent(r.uri); Prefs.addRecent(r.copy(uri = nu.toString(), name = newName)) }
                else Prefs.renameRecent(r.uri, newName)
            }.onFailure { App.toast(App.str(R.string.rename_unsupported)) }
            renameTarget = null
        }) { STextField(name, { name = it }, stringResource(R.string.file_name)) }
    }
}

/** Instrumented tests drive the app themselves; the first-run permission sheet would only get in their way. */
internal fun underTest(): Boolean = runCatching { Class.forName("androidx.test.platform.app.InstrumentationRegistry"); true }.getOrDefault(false)

@Composable
private fun BottomNav(tab: Int, onTab: (Int) -> Unit, onSave: () -> Unit, onExport: () -> Unit, onSettings: () -> Unit) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().background(c.surface)) {
        HorizontalDivider(color = c.separator)
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).height(68.dp), verticalAlignment = Alignment.CenterVertically) {
            NavItem(Icons.Outlined.Home, stringResource(R.string.nav_home), tab == 0, Modifier.weight(1f)) { onTab(0) }
            NavItem(Icons.Outlined.SaveAs, stringResource(R.string.save_as), false, Modifier.weight(1f), onSave)
            NavItem(Icons.Outlined.FileDownload, stringResource(R.string.export), false, Modifier.weight(1f), onExport)
            NavItem(Icons.Outlined.GridView, stringResource(R.string.nav_tools), tab == 1, Modifier.weight(1f)) { onTab(1) }
            NavItem(Icons.Outlined.Settings, stringResource(R.string.settings), false, Modifier.weight(1f), onSettings)
        }
    }
}

@Composable
private fun NavItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalSignum.current
    Column(modifier.fillMaxHeight().clickable(onClick = onClick).semantics { selected = on }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = if (on) c.accent else c.text)
        Text(label, color = if (on) c.accent else c.text, style = MaterialTheme.typography.labelSmall,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
    }
}

/** Round avatar from the profile (photo or initials); opens the profile. */
@Composable
fun ProfileAvatar(onClick: () -> Unit) {
    val c = LocalSignum.current
    val photo = Prefs.profilePhoto
    val bmp = remember(photo) { photo?.let { runCatching { android.graphics.BitmapFactory.decodeFile(it) }.getOrNull() } }
    Box(Modifier.padding(horizontal = 6.dp).size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).border(1.5.dp, c.accent, androidx.compose.foundation.shape.CircleShape)
        .clickable(onClick = onClick).semantics { contentDescription = "profile" }, contentAlignment = Alignment.Center) {
        if (bmp != null) Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(Prefs.profileName.split(" ").filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1).uppercase() }.ifEmpty { "👤" }, color = c.text, style = MaterialTheme.typography.labelLarge)
    }
}
