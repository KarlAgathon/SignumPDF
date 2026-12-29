package io.github.karlagathon.signumpdf.ui

import io.github.karlagathon.signumpdf.diagnostics.Diagnostics
import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.DocumentSession
import io.github.karlagathon.signumpdf.data.OpenResult
import io.github.karlagathon.signumpdf.data.PendingOpen
import io.github.karlagathon.signumpdf.data.Sessions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

enum class WsMode { VIEW, EDIT, ANNOTATE, SIGN, REDACT }
enum class StartAction { NONE, SIGN, OCR, FORMS, WATERMARK, CERT_SIGN, VERIFY, STAMP, REPEAT_MONTH, PAGE_NUMBERS, READ_ALOUD, SUMMARY, SAVE_FORMAT, SAVE_COPY, EXPORT, TRANSLATE, EDIT, MARK, TOOLS, LENS, DIAL_PLUS, DIAL_TOOLS, DIAL_SAVE, DIAL_SHARE, DIAL_PRINT, DIAL_VERSIONS, DIAL_TEXT, DIAL_SHAPES, DIAL_MOVE }
enum class ToolKind { MERGE, COMPARE, PROTECT, UNLOCK, COMPRESS, EXTRACT_PAGES, SPLIT, SANITIZE }

sealed interface Screen {
    data object Home : Screen
    data object Tools : Screen
    data object Settings : Screen
    data object Signatures : Screen
    data object Create : Screen
    data object Convert : Screen
    data object Scan : Screen
    data class Workspace(val sessionId: String, val mode: WsMode, val action: StartAction = StartAction.NONE) : Screen
    data class Pages(val sessionId: String) : Screen
    data class SmartRead(val sessionId: String, val autoPlay: Boolean = false) : Screen
    /** next update: reading mode (book) */
    data class Reader(val sessionId: String) : Screen
    data class Tool(val kind: ToolKind) : Screen
    data class ImagesToPdf(val uris: List<Uri>) : Screen
    data class Batch(val uris: List<Uri>, val preset: String? = null) : Screen
    data class ProfileSection(val title: Int) : Screen
    data object Profile : Screen
    data object MyData : Screen
    /** 1.6.0: a scan was saved: the document, its exact place, Send · Done · Open */
    data object Saved : Screen
    /** 1.6.2: the diagnostic report on its own screen */
    data object Report : Screen
}

data class Busy(val text: String, val fraction: Float? = null,
                /** 1.4.0: last recognised line (OCR progress card) and when the job started (time left) */
                val preview: String? = null, val startedAt: Long = android.os.SystemClock.elapsedRealtime(),
                /** 1.5.1: what is being worked on (e.g. the file name), shown in the waiting card */
                val subject: String? = null,
                /** 1.8.3: opening and saving show how far they really are */
                val progress: io.github.karlagathon.signumpdf.data.Progress183? = null,
                val cancel: (() -> Unit)? = null)

/** App-wide UI state: navigation stack, progress, messages and the document-open flow (incl. passwords). */
object App {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val snack = SnackbarHostState()
    /** 1.5.9: how far above the bottom a short message stands (dp); an open floating bar lifts it, so it never covers the bar */
    var snackLift159 by androidx.compose.runtime.mutableFloatStateOf(80f)
    val stack = mutableStateListOf<Screen>(Screen.Home)
    var busy by mutableStateOf<Busy?>(null)
    /** 1.15: a long job that runs in the background (OCR) — a small pill instead of a blocking dialog */
    var background by mutableStateOf<Busy?>(null)
    var backgroundHidden by mutableStateOf(false)
    /** 1.5.1: open "My notes" when this document's workspace shows again (from the reader menu) */
    var pendingNotes151 by mutableStateOf<String?>(null)
    var passwordRequest by mutableStateOf<PasswordRequest?>(null)
    var info by mutableStateOf<String?>(null)
    /** 1.2.3: an optional tool help (key, text) shown once unless the user chose "Don't show again" */
    var tip by mutableStateOf<Pair<String, String>?>(null)
    fun helpTip(key: String, text: String) {
        if (key in io.github.karlagathon.signumpdf.data.Prefs.hiddenTips) return
        tip = key to text
    }
    /** privacy mode: app content hidden until biometric / PIN unlock */
    var locked by mutableStateOf(false)
    /** sensitive action waiting for the user to unlock again (app lock) */
    var reauth by mutableStateOf<(() -> Unit)?>(null)
    var activity: Activity? = null
    lateinit var appCtx: Context

    val top: Screen get() = stack.last()

    /** 1.5.8: a long press on "Skeniraj" — the camera at once, with the kind that was used last */
    var scanDirect158 = false
    var scanEntry by mutableStateOf(0L)
        private set
    /** next update: "Scan and add a page" — the open document the scanned pages are added to (read once by the scanner) */
    var scanTarget: String? = null
    /** next update: a Home action asked for from outside (app-icon shortcut "Sign"); Home runs it once */
    var homeRequest by mutableStateOf<io.github.karlagathon.signumpdf.ui.home.HomeAction?>(null)

    fun go(s: Screen) {
        if (s == Screen.Scan) scanEntry++
        if (s is Screen.Pages || s is Screen.SmartRead) {
            val session = Sessions.get(if (s is Screen.Pages) s.sessionId else (s as Screen.SmartRead).sessionId) ?: return
            if (session.pendingRedaction) { info = str(R.string.redact_pending_text); return }
            if ((if (s is Screen.Pages) session.info?.canModify else session.info?.canCopy) != true) {
                info = str(R.string.info_restricted)
                return
            }
        }
        stack.add(s)
    }
    fun focusWorkspace(id: String) {
        if (top !is Screen.Workspace || busy != null) return
        val route = stack.filterIsInstance<Screen.Workspace>().lastOrNull { it.sessionId == id } ?: return
        if (top == route) return
        stack.remove(route)
        stack.add(route)
    }

    /** A delayed save completion can close only the workspace that initiated it. */
    fun closeWorkspace(sessionId: String) {
        stack.removeAll { route ->
            when (route) {
                is Screen.Workspace -> route.sessionId == sessionId
                is Screen.Pages -> route.sessionId == sessionId
                is Screen.SmartRead -> route.sessionId == sessionId
                is Screen.Reader -> route.sessionId == sessionId
                else -> false
            }
        }
        if (stack.isEmpty()) stack.add(Screen.Home)
    }

    /** 1.4.6 item 3: Files opens the folder of this file and highlights it (read once by Home / Files) */
    var filesReveal by mutableStateOf<String?>(null)
    fun revealInFiles(path: String) { filesReveal = path; if (top != Screen.Home) stack.add(Screen.Home) }   // Back returns to the document

    /** 1.6.0: what the screen "Saved" shows; and the document Home marks gold for a moment */
    var saved160 by mutableStateOf<io.github.karlagathon.signumpdf.ui.scan.Saved160?>(null)
    var fresh160 by mutableStateOf<String?>(null)

    fun replace(s: Screen) { stack[stack.size - 1] = s }
    fun back(): Boolean { if (stack.size <= 1) return false; stack.removeAt(stack.size - 1); return true }
    fun home() { while (stack.size > 1) stack.removeAt(stack.size - 1) }

    fun str(id: Int, vararg args: Any): String = (activity ?: appCtx).getString(id, *args)

    /** 1.6.5 (owner 25.12.2026: "max 1 2 sekunde"): a message leaves after two seconds; errors stay the usual time */
    private const val SHOWN_MS = 2000L

    fun toast(msg: String) {
        scope.launch {
            snack.currentSnackbarData?.dismiss()
            kotlinx.coroutines.withTimeoutOrNull(SHOWN_MS) { snack.showSnackbar(msg, duration = androidx.compose.material3.SnackbarDuration.Indefinite) }
        }
    }

    private fun errorToast(msg: String) { scope.launch { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(msg) } }

    /** 1.3.8: a message with one action, e.g. "Moved to trash · UNDO" */
    fun toastAction(msg: String, action: String, onAction: () -> Unit) {
        scope.launch {
            snack.currentSnackbarData?.dismiss()
            val r = kotlinx.coroutines.withTimeoutOrNull(SHOWN_MS) { snack.showSnackbar(msg, actionLabel = action, duration = androidx.compose.material3.SnackbarDuration.Indefinite) }
            if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) onAction()
        }
    }

    /** Shows the real error kind without leaking file names or content. */
    fun fail(e: Throwable?, fallback: Int = R.string.err_generic) {
        Diagnostics.failure(e)
        val msg = when (e) {
            is SecurityException -> str(R.string.info_restricted)
            is io.github.karlagathon.signumpdf.data.ProtectionUnavailable -> str(R.string.protected_rewrite)
            is OutOfMemoryError -> str(R.string.err_memory)
            is io.github.karlagathon.signumpdf.pdf.NoRoom156 -> str(R.string.d156_no_room)
            is io.github.karlagathon.signumpdf.pdf.UnsupportedEditException -> str(R.string.err_unsupported_edit)
            is io.github.karlagathon.signumpdf.pdf.PdfPasswordException -> str(R.string.err_password)
            is java.io.IOException -> str(R.string.err_io)
            else -> str(fallback)
        }
        errorToast(msg)
    }

    fun launchBusy(text: String, block: suspend CoroutineScope.() -> Unit): Job =
        launchBusy(text, null, block)

    private class OperationStopped(val result: Diagnostics.Outcome) : RuntimeException()
    internal fun stopOperation(outcome: Diagnostics.Outcome): Nothing = throw OperationStopped(outcome)

    private val activeJobs = linkedMapOf<Job, Busy>()

    internal fun launchBusy(text: String, operation: Diagnostics.Operation?, block: suspend CoroutineScope.() -> Unit): Job =
        launchBusy(text, operation, null, block)

    internal fun launchBusy(text: String, operation: Diagnostics.Operation?, subject: String?, block: suspend CoroutineScope.() -> Unit): Job {
        lateinit var job: Job
        // 1.8.3: only opening has a subject; everything that writes a file says "Saving"
        val progress = if (subject != null) io.github.karlagathon.signumpdf.data.Progress183(io.github.karlagathon.signumpdf.data.Kind183.OPEN) else if (text == str(R.string.saving)) io.github.karlagathon.signumpdf.data.Progress183(io.github.karlagathon.signumpdf.data.Kind183.SAVE) else null
        val context = progress?.let(io.github.karlagathon.signumpdf.data.Progress183::element) ?: kotlin.coroutines.EmptyCoroutineContext
        job = scope.launch(context, start = kotlinx.coroutines.CoroutineStart.LAZY) {
            // a shared file is not a saved one
            if (operation == Diagnostics.Operation.SCAN_SHARE) progress?.good = false
            val ticket = operation?.let(Diagnostics::begin)
            val indicator = Busy(text, null, subject = subject, progress = progress) { job.cancel() }
            activeJobs[job] = indicator
            busy = indicator
            var outcome = Diagnostics.Outcome.SUCCESS
            try {
                block()
                if (progress != null && progress.shown && progress.good) settle183(progress)
            } catch (e: OperationStopped) {
                outcome = e.result
            } catch (e: kotlinx.coroutines.CancellationException) {
                outcome = Diagnostics.Outcome.CANCELLED
                toast(str(R.string.cancelled))
            } catch (e: Throwable) {
                outcome = if (e is io.github.karlagathon.signumpdf.pdf.UnsupportedEditException)
                    Diagnostics.Outcome.UNSUPPORTED else Diagnostics.Outcome.FAILURE
                fail(e)
            } finally {
                Diagnostics.finish(ticket, outcome)
                activeJobs.remove(job)
                busy = activeJobs.values.lastOrNull()
            }
        }
        job.start()
        return job
    }

    /** 1.8.3: the work is done: the golden line gets the moment it needs to arrive. What is done cannot be cancelled any more */
    private suspend fun settle183(p: io.github.karlagathon.signumpdf.data.Progress183) = kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
        val smart = if (p.kind != io.github.karlagathon.signumpdf.data.Kind183.OPEN) null else (top as? Screen.Workspace)?.let { w ->
            if (io.github.karlagathon.signumpdf.ui.read.View182.opens(w) is Screen.SmartRead) Sessions.get(w.sessionId) else null }
        // Smart Read follows: there it is one line from the beginning to the end
        if (smart != null) smart.lead183 = p.part
        else { p.finish(); kotlinx.coroutines.delay(if (p.kind == io.github.karlagathon.signumpdf.data.Kind183.OPEN) 120L else 750L) }
    }

    /** 1.15: like [launchBusy], but the app stays usable; progress in a small pill that can be tucked to the edge */
    internal fun launchBackground(text: String, operation: Diagnostics.Operation?, block: suspend CoroutineScope.() -> Unit): Job {
        lateinit var job: Job
        job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            val ticket = operation?.let(Diagnostics::begin)
            background = Busy(text, 0f) { job.cancel() }; backgroundHidden = false
            var outcome = Diagnostics.Outcome.SUCCESS
            try { block() }
            catch (e: OperationStopped) { outcome = e.result }
            catch (e: kotlinx.coroutines.CancellationException) { outcome = Diagnostics.Outcome.CANCELLED; toast(str(R.string.cancelled)) }
            catch (e: Throwable) {
                outcome = if (e is io.github.karlagathon.signumpdf.pdf.UnsupportedEditException) Diagnostics.Outcome.UNSUPPORTED else Diagnostics.Outcome.FAILURE
                fail(e)
            } finally { Diagnostics.finish(ticket, outcome); background = null }
        }
        job.start()
        return job
    }

    /** Opens a PDF into a working session, asking for a password if needed. */
    fun openDocument(uri: Uri, then: (DocumentSession) -> Unit) {
        io.github.karlagathon.signumpdf.data.OpenPreview152.reset()
        launchBusy(str(R.string.opening), null, displayName151(uri) ?: "PDF") {
            // where Smart Read follows by itself, opening is the first part of its way
            if (io.github.karlagathon.signumpdf.ui.read.View182.smart183(uri)) io.github.karlagathon.signumpdf.data.Progress183.window(0f, .4f)
            val ticket = Diagnostics.begin(Diagnostics.Operation.PDF_OPEN)
            val result = Sessions.open(appCtx, uri)
            Diagnostics.finish(ticket, when (result) {
                is OpenResult.Ok -> Diagnostics.Outcome.SUCCESS
                is OpenResult.NeedPassword -> Diagnostics.Outcome.INTERRUPTED
                is OpenResult.Error -> Diagnostics.Outcome.FAILURE
            })
            handle(result, then)
        }
    }

    fun openFile(file: java.io.File, name: String, then: (DocumentSession) -> Unit) {
        io.github.karlagathon.signumpdf.data.OpenPreview152.reset()
        launchBusy(str(R.string.opening), null, name) { handle(Sessions.openFile(appCtx, file, name), then) }
    }

    /** 1.5.1: the file's name for the waiting card; null when the provider does not tell it. */
    private fun displayName151(uri: Uri): String? = runCatching {
        appCtx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')?.takeIf { it.isNotBlank() }

    internal fun handle(r: OpenResult, then: (DocumentSession) -> Unit) {
        when (r) {
            is OpenResult.Ok -> { io.github.karlagathon.signumpdf.data.Progress183.here?.good = true; then(r.session); if (r.session.interruptedWriteRecovered) info = str(R.string.previous_write_recovered)
                else if (r.session.openedFromCopy) info = str(R.string.opened_recent_copy) }
            is OpenResult.NeedPassword -> passwordRequest = PasswordRequest(r.pending, false, then)
            is OpenResult.Error -> toast(
                when (r.reason) {
                    "notpdf" -> str(R.string.err_not_pdf)
                    "read" -> str(R.string.err_read)
                    else -> str(R.string.err_damaged)
                }
            )
        }
    }

    fun submitPassword(req: PasswordRequest, pw: String) {
        passwordRequest = null
        launchBusy(str(R.string.unlocking), null, req.pending.name.ifBlank { null }) {
            when (val r = Sessions.unlock(req.pending, pw)) {
                is OpenResult.NeedPassword -> passwordRequest = PasswordRequest(req.pending, true, req.then)
                else -> handle(r, req.then)
            }
        }
    }
}

class PasswordRequest(val pending: PendingOpen, val wrong: Boolean, val then: (DocumentSession) -> Unit)
