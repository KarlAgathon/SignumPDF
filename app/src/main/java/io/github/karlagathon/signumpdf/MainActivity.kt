package io.github.karlagathon.signumpdf

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.outlined.Lock
import io.github.karlagathon.signumpdf.data.Prefs
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.components.ProgressDialog
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.home.HomeScreen
import io.github.karlagathon.signumpdf.ui.home.ToolsScreen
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        App.activity = this
        setSecure(Prefs.appLock)
        if (savedInstanceState == null && Prefs.appLock) App.locked = true
        setContent {
            SignumTheme {
                val dark = isDarkUi()
                LaunchedEffect(dark) {
                    val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                AppRoot()
            }
        }
        if (savedInstanceState == null) handleIntent(intent)
    }

    override fun onResume() { super.onResume(); App.activity = this }
    private var stoppedAt = 0L
    override fun onStop() { super.onStop(); stoppedAt = System.currentTimeMillis() }
    override fun onStart() {
        super.onStart()
        // privacy mode: lock again after 30 s in the background
        if (Prefs.appLock && stoppedAt > 0 && System.currentTimeMillis() - stoppedAt > 30_000) App.locked = true
    }
    override fun onDestroy() { if (App.activity === this) App.activity = null; super.onDestroy() }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handleIntent(intent) }

    fun setSecure(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun handleIntent(i: Intent?) {
        i ?: return
        when (i.action) {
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
fun AppRoot() {
    val c = LocalSignum.current
    val top = App.top
    BackHandler(enabled = App.stack.size > 1 && top !is Screen.Workspace) { App.back() }
    Box(Modifier.fillMaxSize().background(c.background)) {
        when (top) {
            Screen.Home -> HomeScreen()
            Screen.Tools -> ToolsScreen()
            Screen.Settings -> SettingsScreen()
            Screen.Signatures -> SignatureLibraryScreen(pickMode = false, onPicked = {})
            Screen.Create -> CreateScreen()
            Screen.Convert -> ConvertScreen()
            Screen.Scan -> ScanScreen()
            is Screen.Workspace -> WorkspaceScreen(top)
            is Screen.Pages -> PagesScreen(top.sessionId)
            is Screen.SmartRead -> SmartReadScreen(top.sessionId, top.autoPlay)
            is Screen.Tool -> ToolScreen(top.kind)
            is Screen.ImagesToPdf -> ImagesToPdfScreen(top.uris)
            is Screen.Batch -> io.github.karlagathon.signumpdf.ui.tools.BatchScreen(top.uris)
            Screen.Profile -> io.github.karlagathon.signumpdf.ui.settings.ProfileScreen()
            Screen.MyData -> io.github.karlagathon.signumpdf.ui.settings.MyDataScreen()
        }
        SnackbarHost(
            App.snack,
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 72.dp, start = 12.dp, end = 12.dp),
        ) { data -> Snackbar(containerColor = c.surface2, contentColor = c.text) { Text(data.visuals.message) } }

        App.busy?.let { b -> ProgressDialog(b.text, b.fraction, b.cancel) }
        if (App.locked) LockScreen()
        App.info?.let { msg ->
            SignumDialog(title = stringResource(R.string.notice), onDismiss = { App.info = null }, confirmLabel = stringResource(R.string.ok), onConfirm = { App.info = null }, dismissLabel = null) {
                Text(msg, color = c.text)
            }
        }
        App.passwordRequest?.let { req ->
            var pw by remember(req) { mutableStateOf("") }
            SignumDialog(
                title = stringResource(R.string.password_required),
                onDismiss = { App.passwordRequest = null; req.pending.dir.deleteRecursively() },
                confirmLabel = stringResource(R.string.unlock), onConfirm = { App.submitPassword(req, pw) }, confirmEnabled = pw.isNotEmpty(),
            ) {
                Text(stringResource(if (req.wrong) R.string.password_wrong else R.string.password_hint), color = if (req.wrong) c.error else c.text2)
                STextField(pw, { pw = it }, stringResource(R.string.password), password = true)
            }
        }
    }
}

/** Privacy mode lock: nothing of the app is visible until the user unlocks with fingerprint / face / PIN. */
@Composable
private fun LockScreen() {
    val c = LocalSignum.current
    val unlock = { io.github.karlagathon.signumpdf.ui.sign.VaultGate.authenticate({ App.locked = false }, {}, R.string.unlock_app) }
    LaunchedEffect(Unit) { unlock() }
    Box(Modifier.fillMaxSize().background(c.background).pointerInput(Unit) { detectTapGestures { } }, contentAlignment = Alignment.Center) {
        androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Lock, null, tint = c.accent, modifier = Modifier.padding(16.dp).size(56.dp))
            Text(stringResource(R.string.app_locked), color = c.text, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            androidx.compose.foundation.layout.Spacer(Modifier.size(20.dp))
            io.github.karlagathon.signumpdf.ui.components.SButton(stringResource(R.string.unlock), { unlock() }, outlined = false)
        }
    }
}
