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
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.PictureAsPdf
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
import androidx.compose.ui.draw.alpha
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.sp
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

data class HomeTile(val action: HomeAction, val icon: ImageVector, val label: Int, val sub: Int = 0)

val homeTiles = listOf(
    HomeTile(HomeAction.OPEN, Icons.Outlined.FolderOpen, R.string.t_open, R.string.home_open_sub),
    HomeTile(HomeAction.SCAN, Icons.Outlined.DocumentScanner, R.string.nav_scan, R.string.home_scan_sub),
    HomeTile(HomeAction.SIGN, Icons.Outlined.Draw, R.string.t_sign, R.string.home_sign_sub),
    HomeTile(HomeAction.PRINT, Icons.Outlined.Print, R.string.home_print, R.string.home_print_sub),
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
    var discardDraft by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var clearRecentDialog by rememberSaveable { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<RecentDoc?>(null) }
    var trashTarget by remember { mutableStateOf<RecentDoc?>(null) }
    var drafts by remember { mutableStateOf(Sessions.recoverable(ctx)) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
    // 1.4.6 item 3: "Open location" from Document info lands on Files
    androidx.compose.runtime.LaunchedEffect(App.filesReveal) { if (App.filesReveal != null) tab = 2 }
    var toolQuery by rememberSaveable { mutableStateOf("") }
    // first start (and once after the update to 1.1.1): "Protect your Signum", then the permissions
    // next update: a short introduction on the very first start only (an update from an older version skips it)
    var showIntro by remember { mutableStateOf(!Prefs.introDone && !underTest() && !io.github.karlagathon.signumpdf.ui.lock.AppLock.onboardingDone && Prefs.recents.isEmpty()) }
    if (!showIntro && !Prefs.introDone) Prefs.introDone = true
    if (showIntro) { IntroScreens { Prefs.introDone = true; showIntro = false }; return }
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
            HomeAction.PRINT -> pickPrintable.launch(arrayOf("application/pdf", "image/*", "text/plain") + io.github.karlagathon.signumpdf.ui.tools.OFFICE_MIMES)
            HomeAction.PROTECT -> App.go(Screen.Tool(ToolKind.PROTECT))
            else -> { pending = a; pickPdf.launch(arrayOf("application/pdf")) }
        }
    }

    LaunchedEffect(App.homeRequest) { App.homeRequest?.let { App.homeRequest = null; run(it) } }

    fun openRecent(r: RecentDoc, a: HomeAction) {
        val parsed = Uri.parse(r.uri)
        val uri = if (parsed.scheme == "file") FileIO.openUri(ctx, java.io.File(parsed.path ?: r.path.orEmpty())) else parsed
        if (a == HomeAction.PRINT) QuickPrint.printUri(uri) else afterPick(a, uri)
    }

    // 1.4.4: Favourites and Recents are independent lists (Prefs.favoriteDocs)
    fun isFav(r: RecentDoc) = Prefs.isFavoriteDoc(r)
    fun setFav(r: RecentDoc, on: Boolean) = Prefs.setFavoriteDoc(r, on)
    fun shareRecent(r: RecentDoc) {
        runCatching {
            val parsed = Uri.parse(r.uri)
            val u = if (parsed.scheme == "file") FileIO.openUri(ctx, java.io.File(parsed.path ?: r.path.orEmpty())) else parsed
            val i = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, u)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            ctx.startActivity(Intent.createChooser(i, null))
        }.onFailure { App.toast(App.str(R.string.err_read)) }
    }
    /** 1.4.0: one menu for a document everywhere on Home — long press on a favourite and ⋮ in Recents */
    @Composable
    fun docMenu(r: RecentDoc, inRecents: Boolean = true): List<MenuEntry> = listOfNotNull(
        MenuEntry(stringResource(R.string.t_open)) { openRecent(r, HomeAction.OPEN) },
        MenuEntry(stringResource(R.string.t_sign)) { openRecent(r, HomeAction.SIGN) },
        MenuEntry(stringResource(R.string.t_print)) { openRecent(r, HomeAction.PRINT) },
        MenuEntry(stringResource(R.string.share)) { shareRecent(r) },
        if (isFav(r)) MenuEntry(stringResource(R.string.fav_remove)) { setFav(r, false) } else MenuEntry(stringResource(R.string.fav_add)) { setFav(r, true) },
        MenuEntry(stringResource(R.string.rename)) { renameTarget = r },
        // 1.4.4: only a history row offers "remove from recents" — and it never touches Favourites or the file
        if (inRecents) MenuEntry(stringResource(R.string.remove_from_recents)) { Prefs.removeRecent(r.uri) } else null,
    ) + listOfNotNull(
        // 1.3.8: only a real file on the device can go to the trash; documents lent by other apps stay untouched
        if (trashable(r)) MenuEntry(stringResource(R.string.trash_delete_doc)) { trashTarget = r } else null,
    )

    @Composable
    fun RecentRows(q: String, limit: Int = Int.MAX_VALUE) {
        HorizontalDivider(color = c.separator, modifier = Modifier.padding(top = 6.dp))
        val recents = (if (q.isEmpty()) Prefs.recents else Prefs.recents.filter { it.name.contains(q, true) }).take(limit)
        if (recents.isEmpty()) {
            Text(stringResource(if (Prefs.keepHistory) R.string.no_recents else R.string.history_off), color = c.muted)
        }
        recents.forEach { r ->
            val meta = listOf(
                DateFormat.getDateInstance(DateFormat.SHORT).format(Date(r.lastOpened)), FileIO.human(r.size)
            ).filter { it.isNotEmpty() }.joinToString(" · ")
            DocRow(
                r.name, meta, onClick = { openRecent(r, HomeAction.OPEN) },
                menu = docMenu(r),
                starred = isFav(r), onStar = { setFav(r, !isFav(r)) },
            )
            HorizontalDivider(color = c.separator)
        }
    }

    ScreenColumn {
        if (tab == 1) Column(Modifier.weight(1f)) { ToolsBody(embedded = true, initialQuery = toolQuery) }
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
                    Wordmark(Modifier.weight(1f), showVersion = true)
                    IconButton(onClick = { searching = !searching; query = "" }) {
                        Icon(if (searching) Icons.Outlined.Close else Icons.Outlined.Search, stringResource(R.string.search), tint = c.text)
                    }
                }
                HorizontalDivider(color = c.separator)
            }
            Box(Modifier.weight(1f)) {
                val homeScroll = rememberScrollState()
                var recentHint by remember { mutableStateOf(Prefs.showHint("home_recents")) }
                LaunchedEffect(Unit) { if (recentHint) Prefs.bumpHint("home_recents") }
                LaunchedEffect(homeScroll.value > 200) { if (homeScroll.value > 200 && recentHint) { Prefs.retireHint("home_recents"); recentHint = false } }
                Column(
                    Modifier.fillMaxSize().verticalScroll(homeScroll).padding(horizontal = Dims.margin)
                ) {
                    Spacer(Modifier.height(Dims.margin))
                    // beta.26 (1.4.7): the backup reminder — only when there is something to lose and the last copy is old
                    run {
                        val sp = App.appCtx.getSharedPreferences("signum", android.content.Context.MODE_PRIVATE)
                        val last = sp.getLong("bk_last_time", 0L)
                        val worth = io.github.karlagathon.signumpdf.sign.SignatureVault.items.isNotEmpty() ||
                            io.github.karlagathon.signumpdf.data.MyData.items.isNotEmpty()
                        // beta.28 (owner: "it keeps saying No backup yet"): X hides the note for 30 days, not until
                        // the next start; it comes back only when a backup is really overdue again
                        var hidden by remember { mutableStateOf(System.currentTimeMillis() - sp.getLong("bk_reminder_hidden", 0L) < 30L * 86_400_000L) }
                        if (!hidden && worth && io.github.karlagathon.signumpdf.data.Prefs.backupReminder &&
                            System.currentTimeMillis() - last > 30L * 86_400_000L) {
                            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                .background(androidx.compose.ui.graphics.Color(0xFFE0A33B).copy(alpha = .14f))
                                .clickable { App.go(Screen.ProfileSection(R.string.backup)) }.testTag("home_backup_reminder").padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(if (last == 0L) R.string.bk_none else R.string.bk_overdue), color = c.text,
                                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { hidden = true; sp.edit().putLong("bk_reminder_hidden", System.currentTimeMillis()).apply() }) {
                                    Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.text2) }
                            }
                        }
                    }
                    if (searching) {
                        STextField(query, { query = it }, stringResource(R.string.search_hint))
                        Spacer(Modifier.height(10.dp))
                        // next update: the same search also finds tools
                        if (query.isNotBlank()) SButton(stringResource(R.string.home_search_tools, query.trim()), { toolQuery = query.trim(); tab = 1 },
                            Modifier.fillMaxWidth().testTag("home_search_tools"), outlined = false)
                    }
                    val q = query.trim()
                    val tiles = if (q.isEmpty()) homeTiles else emptyList()
                    // starred in Recents or in Files (same star everywhere)
                    // 1.4.4: Favourites come from their own list, never from the history
                    val favorites = remember(Prefs.favoriteDocs, Prefs.favorites) {
                        val own = Prefs.favoriteDocs
                        val fromFiles = Prefs.favorites.filter { p -> own.none { it.path == p } }.map { java.io.File(it) }.filter { it.isFile }
                            .map { RecentDoc(Uri.fromFile(it).toString(), it.name, it.length(), "application/pdf", it.lastModified(), it.absolutePath, true) }
                        own + fromFiles
                    }
                    // next update: big 2 x 2 buttons while there are no favourites; one compact row once there are
                    // 15.12.2026 (owner): in landscape all four big buttons stand in one row, so all of them are seen at once
                    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
                        android.content.res.Configuration.ORIENTATION_LANDSCAPE
                    // 1.4.0 (owner 15.12.2026): the four buttons always stay big (2 x 2, one row in landscape) — favourites
                    // scroll left/right below them and recents up/down, so the buttons never shrink
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dims.gap)) {
                        tiles.chunked(if (landscape) 4 else 2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(Dims.gap)) {
                                row.forEach { tile ->
                                    ActionTile(tile.icon, stringResource(tile.label), { run(tile.action) }, Modifier.weight(1f).testTag("home_" + tile.action.name.lowercase()), home = true,
                                        subtitle = if (tile.sub != 0) stringResource(tile.sub) else null)
                                }
                            }
                        }
                    }
                    // 1.5.1 (owner 21.12.2026, mockup "Čitanje ideje" 1): "Nastavi čitati" — the last document read, with
                    // where you are and a gold bar of what is read; only real, stored positions are shown
                    val cont151 = if (q.isEmpty()) Prefs.recents.firstOrNull { Prefs.pageCount151(it.uri) > 1 } else null
                    if (cont151 != null) {
                        Spacer(Modifier.height(18.dp))
                        ContinueCard151(cont151, Prefs.pagePosition(cont151.uri), Prefs.pageCount151(cont151.uri)) { openRecent(cont151, HomeAction.OPEN) }
                    }
                    if (favorites.isNotEmpty() && q.isEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        FavoritesStrip(favorites, onOpen = { openRecent(it, HomeAction.OPEN) }, menu = { r -> docMenu(r, inRecents = false) })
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
                                            val result = Sessions.recoverDraft(ctx, d.id)
                                            drafts = Sessions.recoverable(ctx)
                                            App.handle(result) { App.go(Screen.Workspace(it.id, WsMode.EDIT)) }
                                        }
                                    })
                                    SButton(stringResource(R.string.discard), { discardDraft = d.id }, outlined = false)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.recent_documents), color = c.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (Prefs.recents.size > 3 && q.isEmpty() && recentHint) HintChip(stringResource(R.string.home_hint_recents), "home_hint_recents")
                    }
                    if (Prefs.recents.isNotEmpty()) SButton(stringResource(R.string.recents_clear), { clearRecentDialog = true }, outlined = false)
                    // 1.4.0: recents scroll up/down without a limit (no separate "view all" page needed)
                    RecentRows(q)
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
        BottomNav(tab, { if (it != 1) toolQuery = ""; tab = it }, onSettings = {
            io.github.karlagathon.signumpdf.update.SmartUpdate.apply { revealSettingsUpdate = info != null }
            App.go(Screen.Settings)
        })
    }

    if (clearRecentDialog) SignumDialog(
        stringResource(R.string.recents_clear_title), { clearRecentDialog = false },
        stringResource(R.string.recents_clear_all), {
            Prefs.clearRecents()
            clearRecentDialog = false
        },
    ) { Text(stringResource(R.string.recents_clear_body), color = c.text) }

    discardDraft?.let { id ->
        SignumDialog(stringResource(R.string.discard), { discardDraft = null }, stringResource(R.string.discard), {
            Sessions.discard(ctx, id)
            drafts = Sessions.recoverable(ctx)
            discardDraft = null
        }, dismissLabel = stringResource(R.string.cancel)) { Text(stringResource(R.string.home_discard_draft), color = c.text) }
    }
    trashTarget?.let { r ->
        TrashConfirmDialog(listOf(r.name), { trashTarget = null }) {
            trashTarget = null
            r.path?.let { TrashUi.moveToTrash(listOf(it)) }
        }
    }
    renameTarget?.let { r ->
        var name by remember(r) { mutableStateOf(r.name) }
        SignumDialog(stringResource(R.string.rename), { renameTarget = null }, stringResource(R.string.ok), {
            val newName = FileIO.sanitize(name)
            runCatching {
                val nu = DocumentsContract.renameDocument(ctx.contentResolver, Uri.parse(r.uri), newName)
                if (nu != null && nu.toString() != r.uri) { Prefs.removeRecent(r.uri); Prefs.addRecent(r.copy(uri = nu.toString(), name = newName))
                    Prefs.replaceFavoriteDoc(r, r.copy(uri = nu.toString(), name = newName)) }
                else Prefs.renameRecent(r.uri, newName)
            }.onFailure { App.toast(App.str(R.string.rename_unsupported)) }
            renameTarget = null
        }) { STextField(name, { name = it }, stringResource(R.string.file_name)) }
    }
}

/** Instrumented tests drive the app themselves; the first-run permission sheet would only get in their way. */
internal fun underTest(): Boolean = runCatching { Class.forName("androidx.test.platform.app.InstrumentationRegistry"); true }.getOrDefault(false)

@Composable
private fun BottomNav(tab: Int, onTab: (Int) -> Unit, onSettings: () -> Unit) {
    val c = LocalSignum.current
    Column(Modifier.fillMaxWidth().background(c.surface)) {
        HorizontalDivider(color = c.separator)
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).height(76.dp), verticalAlignment = Alignment.CenterVertically) {
            NavItem(Icons.Outlined.Home, stringResource(R.string.nav_home), tab == 0, Modifier.weight(1f).testTag("nav_home")) { onTab(0) }
            NavItem(Icons.Outlined.GridView, stringResource(R.string.nav_tools), tab == 1, Modifier.weight(1f).testTag("nav_tools")) { onTab(1) }
            NavItem(Icons.Outlined.Folder, stringResource(R.string.nav_files), tab == 2, Modifier.weight(1f).testTag("nav_files")) { onTab(2) }
            NavItem(Icons.Outlined.Settings, stringResource(R.string.settings), false, Modifier.weight(1f).testTag("nav_settings"),
                update = io.github.karlagathon.signumpdf.update.SmartUpdate.info != null, onClick = onSettings)
        }
    }
}

@Composable
private fun NavItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, modifier: Modifier, enabled: Boolean = true, update: Boolean = false, onClick: () -> Unit) {
    val c = LocalSignum.current
    val updateLabel = if (update) label + ", " + stringResource(R.string.update_dialog_title) else null
    Column(modifier.fillMaxHeight().alpha(if (enabled) 1f else 0.38f).clickable(enabled = enabled, onClick = onClick).semantics {
        selected = on
        if (updateLabel != null) contentDescription = updateLabel
    }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        // 1.2.3: navigation icons 30 % larger than the 24 dp baseline; labels unchanged
        Box(Modifier.size(31.dp)) {
            Icon(icon, null, Modifier.fillMaxSize(), tint = if (on) c.accent else c.text)
            if (update) io.github.karlagathon.signumpdf.update.UpdateBadge(
                Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-3).dp))
        }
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

/** "Omiljeni": starred documents as first-page cards, scrolled left/right; a long press opens the document menu (1.4.0). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FavoritesStrip(favorites: List<RecentDoc>, onOpen: (RecentDoc) -> Unit, menu: @Composable (RecentDoc) -> List<MenuEntry>) {
    val c = LocalSignum.current
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    var hint by remember { mutableStateOf(favorites.size > 3 && Prefs.showHint("home_favs")) }
    LaunchedEffect(Unit) { if (hint) Prefs.bumpHint("home_favs") }
    LaunchedEffect(state.firstVisibleItemIndex) { if (state.firstVisibleItemIndex > 0 && hint) { Prefs.retireHint("home_favs"); hint = false } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(androidx.compose.material.icons.Icons.Outlined.Star, null, tint = c.accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(6.dp))
        Text(stringResource(R.string.home_favorites) + " (" + favorites.size + ")", color = c.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (hint) HintChip(stringResource(R.string.home_hint_favs), "home_hint_favs")
    }
    Spacer(Modifier.height(8.dp))
    androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxWidth().testTag("home_favorites"), state = state, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(favorites.size, key = { favorites[it].uri }) { i ->
            val r = favorites[i]
            var open by remember { mutableStateOf(false) }
            val entries = menu(r)
            Box {
                Column(Modifier.width(78.dp).combinedClickable(onClickLabel = r.name, onLongClickLabel = stringResource(R.string.more_actions),
                    onLongClick = { open = true }) { onOpen(r) }.testTag("home_fav_$i"), horizontalAlignment = Alignment.CenterHorizontally) {
                    FavThumb(r, Modifier.size(width = 78.dp, height = 104.dp))
                    Text(r.name.removeSuffix(".pdf").removeSuffix(".PDF"), color = c.text, style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
                io.github.karlagathon.signumpdf.ui.components.SMenu(open, { open = false }, entries)
            }
        }
    }
}

/** Small gold hint chip ("← → listaj omiljene"); shown a few times until the user has scrolled. */
@Composable
private fun HintChip(text: String, tag: String) {
    val c = LocalSignum.current
    Text(text, color = io.github.karlagathon.signumpdf.ui.components.V2.Gold, style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.testTag(tag).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
            .background(c.accent.copy(alpha = .14f)).padding(horizontal = 9.dp, vertical = 4.dp))
}

private val favCache = android.util.LruCache<String, android.graphics.Bitmap>(24)

@Composable
private fun FavThumb(r: RecentDoc, modifier: Modifier) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var bmp by remember(r.uri) { mutableStateOf(favCache.get(r.uri)) }
    LaunchedEffect(r.uri) {
        if (bmp == null) bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val pfd = r.path?.let { java.io.File(it) }?.takeIf { it.canRead() }
                    ?.let { android.os.ParcelFileDescriptor.open(it, android.os.ParcelFileDescriptor.MODE_READ_ONLY) }
                    ?: ctx.contentResolver.openFileDescriptor(Uri.parse(r.uri), "r")!!
                pfd.use { fd ->
                    android.graphics.pdf.PdfRenderer(fd).use { pr ->
                        pr.openPage(0).use { pg ->
                            val w = 180; val h = (w * pg.height / pg.width.coerceAtLeast(1)).coerceIn(60, 360)
                            android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
                                b.eraseColor(android.graphics.Color.WHITE)
                                pg.render(b, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            }
                        }
                    }
                }
            }.getOrNull()?.also { favCache.put(r.uri, it) }
        }
    }
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)
    Box(modifier.clip(shape).background(androidx.compose.ui.graphics.Color.White).border(1.dp, c.accent, shape), contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
        else Icon(androidx.compose.material.icons.Icons.Outlined.PictureAsPdf, null, tint = androidx.compose.ui.graphics.Color.Gray, modifier = Modifier.size(30.dp))
    }
}

/** 1.3.8: a Recents entry that is a real file Signum may move (not a copy lent by another app, not app storage) */
internal fun trashable(r: RecentDoc): Boolean {
    val p = r.path ?: return false
    if ("/Android/" in p) return false
    return runCatching { java.io.File(p).isFile }.getOrDefault(false)
}


@Composable
private fun ContinueCard151(r: RecentDoc, page: Int, pages: Int, onOpen: () -> Unit) {
    val gold = androidx.compose.ui.graphics.Color(0xFFD4AF37)
    val p = (page + 1).coerceIn(1, pages)
    val frac = p.toFloat() / pages
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.d151_continue), color = androidx.compose.ui.graphics.Color.White, fontSize = 20.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        Row(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .background(androidx.compose.ui.graphics.Color(0xFF1C1C1C))
            .border(1.dp, androidx.compose.ui.graphics.Color(0xFF4A4020), androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onOpen).padding(14.dp).testTag("home_continue151"),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp, 84.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                .background(androidx.compose.ui.graphics.Color(0xFF2E2E2E)), contentAlignment = Alignment.Center) {
                Icon(androidx.compose.material.icons.Icons.AutoMirrored.Outlined.MenuBook, null, tint = gold, modifier = Modifier.size(34.dp))
            }
            androidx.compose.foundation.layout.Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(r.name, color = androidx.compose.ui.graphics.Color.White, fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(stringResource(R.string.d151_page_of, p, pages) + " · ${(frac * 100).toInt()}%", color = androidx.compose.ui.graphics.Color(0xFF9A9A9A),
                    fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                androidx.compose.material3.LinearProgressIndicator(progress = { frac }, color = gold, trackColor = androidx.compose.ui.graphics.Color(0xFF3A3A3A),
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp)))
            }
            Box(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).background(gold).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(stringResource(R.string.d151_continue_btn), color = androidx.compose.ui.graphics.Color.Black, fontSize = 15.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            }
        }
    }
}
