package io.github.karlagathon.signumpdf

import androidx.compose.material.icons.outlined.Info
import io.github.karlagathon.signumpdf.ui.components.Full157
import io.github.karlagathon.signumpdf.diagnostics.Diagnostics
import io.github.karlagathon.signumpdf.ui.components.languageChoices
import io.github.karlagathon.signumpdf.ui.components.LanguageEmblem
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.outlined.Lock
import io.github.karlagathon.signumpdf.data.AppLang
import io.github.karlagathon.signumpdf.data.Prefs
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.ProgressDialog
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.home.HomeScreen
import io.github.karlagathon.signumpdf.ui.home.ToolsScreen
import io.github.karlagathon.signumpdf.ui.home.underTest
import io.github.karlagathon.signumpdf.ui.read.SmartReadScreen
import io.github.karlagathon.signumpdf.ui.scan.ScanScreen
import io.github.karlagathon.signumpdf.ui.settings.SettingsScreen
import io.github.karlagathon.signumpdf.ui.sign.SignatureLibraryScreen
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.theme.SignumTheme
import io.github.karlagathon.signumpdf.ui.theme.isDarkUi
import io.github.karlagathon.signumpdf.ui.tools.ConvertScreen
import io.github.karlagathon.signumpdf.ui.tools.CreateScreen
import io.github.karlagathon.signumpdf.ui.tools.ImagesToPdfScreen
import io.github.karlagathon.signumpdf.ui.tools.PagesScreen
import io.github.karlagathon.signumpdf.ui.tools.ToolScreen
import io.github.karlagathon.signumpdf.ui.workspace.WorkspaceScreen

class MainActivity : FragmentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) { super.attachBaseContext(io.github.karlagathon.signumpdf.data.AppLang.wrap(newBase)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        App.activity = this
        setSecure(Prefs.appLock)
        publishShortcuts()
        setContent {
            SignumTheme {
                val dark = isDarkUi()
                LaunchedEffect(dark) {
                    val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                // locked: NOTHING of the app is composed (no screen, no dialog) until the user unlocked
                if (App.locked) io.github.karlagathon.signumpdf.ui.lock.LockScreen(confirm = false, onUnlocked = { App.locked = false }, onCancel = {})
                else if (Prefs.languageSetupNeeded && !underTest()) LanguageSetup()
                else AppRoot()
                if (!App.locked) io.github.karlagathon.signumpdf.ui.scan.SignumDDialogs()
                App.reauth?.let { action ->
                    androidx.compose.ui.window.Dialog({ App.reauth = null }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
                        io.github.karlagathon.signumpdf.ui.lock.LockScreen(confirm = true, onUnlocked = { App.reauth = null; action() }, onCancel = { App.reauth = null })
                    }
                }
            }
        }
        if (savedInstanceState == null) handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        App.activity = this
        io.github.karlagathon.signumpdf.update.BackgroundUpdate.foreground = true
        Diagnostics.start(this)
        if (!underTest()) lifecycleScope.launch {
            io.github.karlagathon.signumpdf.update.SmartUpdate.startupCheck(applicationContext)
            io.github.karlagathon.signumpdf.update.BackgroundUpdate.goOn(applicationContext)
        }
    }

    /** 1.6.9: fingers are only counted (for "taps in one scan"), never where they were */
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (ev.actionMasked == android.view.MotionEvent.ACTION_UP) io.github.karlagathon.signumpdf.diagnostics.Resources169.tap()
        return super.dispatchTouchEvent(ev)
    }

    override fun onPause() {
        io.github.karlagathon.signumpdf.update.BackgroundUpdate.foreground = false
        Diagnostics.stop()
        super.onPause()
    }
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) io.github.karlagathon.signumpdf.ui.lock.AppLock.enteredBackground(android.os.SystemClock.elapsedRealtime())
    }

    override fun onStart() {
        super.onStart()
        if (io.github.karlagathon.signumpdf.ui.lock.AppLock.shouldRelockOnReturn(android.os.SystemClock.elapsedRealtime())) {
            io.github.karlagathon.signumpdf.sign.SignatureVault.clearCache()
            io.github.karlagathon.signumpdf.ui.workspace.OverlayRender.forget()
            App.locked = true
        }
    }
    override fun onDestroy() { if (App.activity === this) App.activity = null; super.onDestroy() }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    fun setSecure(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    /** next update: long press on the app icon — Scan, Sign, Last document (dynamic, so they also work in test builds) */
    private fun publishShortcuts() = runCatching {
        fun shortcut(id: String, label: Int, icon: Int, action: String) = androidx.core.content.pm.ShortcutInfoCompat.Builder(this, id)
            .setShortLabel(getString(label)).setLongLabel(getString(label))
            .setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(this, icon))
            .setIntent(Intent(this, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)).build()
        androidx.core.content.pm.ShortcutManagerCompat.setDynamicShortcuts(this, listOf(
            shortcut("scan", R.string.shortcut_scan, R.drawable.ic_shortcut_scan, ACTION_SCAN),
            shortcut("sign", R.string.shortcut_sign, R.drawable.ic_shortcut_sign, ACTION_SIGN),
            shortcut("last", R.string.shortcut_last, R.drawable.ic_shortcut_last, ACTION_LAST),
        ))
    }

    private fun handleIntent(i: Intent?) {
        i ?: return
        // 1.4.5 item 30: the update notification opens Settings › Updates (install is confirmed there by the user);
        // 1.7.8: also when the app was closed in the meantime
        if (i.getBooleanExtra("open_updates", false)) {
            io.github.karlagathon.signumpdf.update.SmartUpdate.revealSettingsUpdate = true
            App.go(io.github.karlagathon.signumpdf.ui.Screen.Settings)
            return
        }
        when (i.action) {
            ACTION_SCAN -> { App.home(); App.go(Screen.Scan) }
            ACTION_SIGN -> { App.home(); App.homeRequest = io.github.karlagathon.signumpdf.ui.home.HomeAction.SIGN }
            ACTION_LAST -> {
                val last = Prefs.recents.firstOrNull()
                if (last == null) App.home() else App.openDocument(Uri.parse(last.uri)) { App.go(Screen.Workspace(it.id, WsMode.VIEW)) }
            }
            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> i.data?.let { u -> App.openDocument(u) { App.go(Screen.Workspace(it.id, if (i.action == Intent.ACTION_EDIT) WsMode.EDIT else WsMode.VIEW)) } }
            Intent.ACTION_SEND -> {
                val u = IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java) ?: return
                if ((i.type ?: "").startsWith("image/")) App.go(Screen.ImagesToPdf(listOf(u)))
                else App.openDocument(u) { App.go(Screen.Workspace(it.id, WsMode.VIEW)) }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = IntentCompat.getParcelableArrayListExtra(i, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                if (list.isEmpty()) return
                if ((i.type ?: "").startsWith("image/")) App.go(Screen.ImagesToPdf(list))
                else App.go(Screen.Tool(io.github.karlagathon.signumpdf.ui.ToolKind.MERGE))
            }
        }
    }
}

@Composable
private fun LanguageSetup() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val current = AppLang.current(context)
    var selected by rememberSaveable { mutableStateOf(current) }
    SignumDialog(
        title = stringResource(R.string.language),
        onDismiss = {},
        confirmLabel = stringResource(R.string.lock_continue),
        onConfirm = {
            Prefs.finishLanguageSetup()
            if (selected != current) AppLang.set(context, selected)
        },
        dismissLabel = null,
    ) {
        io.github.karlagathon.signumpdf.ui.components.LanguageList(selected) { selected = it }
    }
}

@Composable
fun AppRoot() {
    val c = LocalSignum.current
    val top = App.top
    val tabState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val editors = androidx.compose.runtime.remember { mutableMapOf<String, io.github.karlagathon.signumpdf.ui.workspace.WsState>() }
    val openIds = App.stack.filterIsInstance<Screen.Workspace>().map { it.sessionId }.toSet()
    androidx.compose.runtime.SideEffect {
        for (closed in editors.keys - openIds) {
            editors.remove(closed)
            tabState.removeState(closed)
        }
    }
    // 1.2.10: the crash recorder knows the screen at once (the visit counter is saved only now and then)
    androidx.compose.runtime.SideEffect { io.github.karlagathon.signumpdf.diagnostics.CrashRecorder.screen = top::class.simpleName ?: "?" }
    if (Diagnostics.enabled) LaunchedEffect(top) {
        Diagnostics.navigate(when (top) {
            Screen.Home -> Diagnostics.Route.HOME
            Screen.Tools -> Diagnostics.Route.TOOLS
            Screen.Settings -> Diagnostics.Route.SETTINGS
            Screen.Scan -> Diagnostics.Route.SCAN
            is Screen.Workspace -> Diagnostics.Route.WORKSPACE
            is Screen.Pages -> Diagnostics.Route.PAGES
            is Screen.SmartRead, is Screen.Reader -> Diagnostics.Route.READ
            Screen.Convert -> Diagnostics.Route.CONVERT
            is Screen.Tool -> Diagnostics.Route.FILE_TOOL
            else -> Diagnostics.Route.OTHER
        })
    }
    BackHandler(enabled = App.stack.size > 1 && top !is Screen.Workspace) { App.back() }
    Box(Modifier.fillMaxSize().background(c.background)) {
        when (top) {
            Screen.Home -> {
                // 1.4.0 (owner): Back from a tool returns to the same Tools group, not to the Home tiles —
                // the Home tabs keep their state while another screen is on top
                tabState.SaveableStateProvider("home") { Full157 { HomeScreen() } }
                if (Diagnostics.enabled) LaunchedEffect(Unit) { androidx.compose.runtime.withFrameNanos { Diagnostics.firstHomeFrame() } }
            }
            Screen.Tools -> Full157 { ToolsScreen() }
            Screen.Settings -> Full157 { SettingsScreen() }
            Screen.Signatures -> Full157 { SignatureLibraryScreen(pickMode = false, onPicked = {}) }
            Screen.Create -> Full157 { CreateScreen() }
            Screen.Convert -> Full157 { ConvertScreen() }
            Screen.Scan -> androidx.compose.runtime.key(App.scanEntry) { ScanScreen() }
            // 1.8.2: a view that was chosen once opens at once, without the document flashing up before it
            is Screen.Workspace -> if (io.github.karlagathon.signumpdf.ui.read.View182.opens(top) != null) LaunchedEffect(top) {
                val to = io.github.karlagathon.signumpdf.ui.read.View182.opens(top); val s = io.github.karlagathon.signumpdf.data.Sessions.get(top.sessionId)
                if (to != null && s != null && App.top == top) { io.github.karlagathon.signumpdf.ui.read.View182.opened(s, to); App.go(to) }
            } else tabState.SaveableStateProvider(top.sessionId) {
                val session = io.github.karlagathon.signumpdf.data.Sessions.get(top.sessionId)
                if (session != null) WorkspaceScreen(top, editors.getOrPut(session.id) {
                    io.github.karlagathon.signumpdf.ui.workspace.WsState(session, top.mode)
                }) else LaunchedEffect(top) { App.closeWorkspace(top.sessionId) }
            }
            is Screen.Pages -> PagesScreen(top.sessionId)
            // 1.8.2: every document has its own; closing one may lead straight to another that is read
            is Screen.SmartRead -> androidx.compose.runtime.key(top.sessionId) { SmartReadScreen(top.sessionId, top.autoPlay) }
            is Screen.Reader -> androidx.compose.runtime.key(top.sessionId) { io.github.karlagathon.signumpdf.ui.read.ReaderScreen(top.sessionId) }
            is Screen.Tool -> Full157 { ToolScreen(top.kind) }
            is Screen.ImagesToPdf -> Full157 { ImagesToPdfScreen(top.uris) }
            is Screen.Batch -> Full157 { io.github.karlagathon.signumpdf.ui.tools.BatchScreen(top.uris, top.preset) }
            is Screen.ProfileSection -> Full157 { io.github.karlagathon.signumpdf.ui.settings.ProfileScreen(top.title) }
            Screen.Profile -> Full157 { io.github.karlagathon.signumpdf.ui.settings.ProfileScreen() }
            Screen.Saved -> io.github.karlagathon.signumpdf.ui.scan.SavedScreen160()
            Screen.Report -> Full157 { io.github.karlagathon.signumpdf.diagnostics.ReportScreen162() }
            Screen.MyData -> Full157 { io.github.karlagathon.signumpdf.ui.settings.MyDataScreen() }
        }
        SnackbarHost(
            App.snack,
            Modifier.align(if (top == Screen.Scan) Alignment.TopCenter else Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars)
                .then(if (top == Screen.Scan) Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top = 56.dp) else Modifier)
                .padding(bottom = if (top == Screen.Scan) 0.dp else if (top == Screen.Profile && androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480) 2.dp else App.snackLift159.dp, start = 12.dp, end = if (top == Screen.Home) 78.dp else 12.dp),
        ) { data ->
            Snackbar(containerColor = c.surface2, contentColor = c.text, action = data.visuals.actionLabel?.let { label ->
                { androidx.compose.material3.TextButton(onClick = { data.performAction() }) {
                    Text(label.uppercase(), color = c.accent, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) } }
            }) { Text(data.visuals.message) }
        }

        if (top == Screen.Home && Diagnostics.invitationPending && !underTest() &&
            io.github.karlagathon.signumpdf.ui.lock.AppLock.onboardingDone && Prefs.permsAsked) {
            SignumDialog(stringResource(R.string.diag_recording), Diagnostics::dismissInvitation,
                stringResource(R.string.diag_enable), { App.activity?.let { Diagnostics.setEnabled(it, true) } },
                dismissLabel = stringResource(R.string.diag_not_now)) {
                Text(stringResource(R.string.diag_local_notice), color = c.text)
            }
        }
        // 1.2.3 Smart Update: one background check per start (default on, only with an owner-set HTTPS channel)

        io.github.karlagathon.signumpdf.ui.components.HelpTipHost()
        App.busy?.let { b -> val way = b.progress
            if (way != null && b.fraction == null) { val seen = io.github.karlagathon.signumpdf.data.OpenPreview152.seen.takeIf { b.subject != null }
                io.github.karlagathon.signumpdf.ui.components.Wait183(way, b.text, b.subject, seen?.pages, seen?.first, b.cancel) }
            else ProgressDialog(b.text, b.fraction, b.cancel, b.subject,
            // 1.5.2: only the opening of a document has a subject; its page count and first page appear when known
            pages = if (b.subject != null) io.github.karlagathon.signumpdf.data.OpenPreview152.seen?.pages else null,
            first = if (b.subject != null) io.github.karlagathon.signumpdf.data.OpenPreview152.seen?.first else null) }
        App.background?.let { b -> io.github.karlagathon.signumpdf.ui.components.BackgroundPill(b) }
        App.info?.let { msg ->
            io.github.karlagathon.signumpdf.ui.components.Say185(androidx.compose.material.icons.Icons.Outlined.Info, stringResource(R.string.notice), msg, { App.info = null }, "notice185", back = R.string.ok)
        }
        App.passwordRequest?.let { req ->
            var pw by remember(req) { mutableStateOf("") }
            SignumDialog(
                title = stringResource(R.string.password_required),
                onDismiss = { App.passwordRequest = null; if (!req.pending.recovery) req.pending.dir.deleteRecursively() },
                confirmLabel = stringResource(R.string.unlock), onConfirm = { App.submitPassword(req, pw) }, confirmEnabled = pw.isNotEmpty(),
            ) {
                Text(stringResource(if (req.wrong) R.string.password_wrong else R.string.password_hint), color = if (req.wrong) c.error else c.text2)
                STextField(pw, { pw = it }, stringResource(R.string.password), password = true)
            }
        }
    }
}

/** next update: app-icon shortcuts */
private const val ACTION_SCAN = "io.github.karlagathon.signumpdf.action.SCAN"
private const val ACTION_SIGN = "io.github.karlagathon.signumpdf.action.SIGN"
private const val ACTION_LAST = "io.github.karlagathon.signumpdf.action.LAST"
