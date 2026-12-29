package io.github.karlagathon.signumpdf

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pinch
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.outlined.Check
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.ui.scan.*
import io.github.karlagathon.signumpdf.scan.ScanSession
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.theme.SignumTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File
import io.github.karlagathon.signumpdf.ui.read.Kind182
import io.github.karlagathon.signumpdf.ui.read.View182
import io.github.karlagathon.signumpdf.ui.read.ViewSheet182
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import androidx.compose.ui.test.onAllNodesWithContentDescription

/** a tour through every menu and window: pictures, what each entry does, and how large what can be touched is. 1.8.3: golden opening and saving, Smart Read that keeps its text, Page and Arrange, words under the scan, and the new crop; with a book of 200 pages, little memory and every kind of screen. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Tour185Test {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private val ctx get() = instr.targetContext
    private fun ui(block: () -> Unit) { instr.runOnMainSync(block); rule.waitForIdle() }

    @org.junit.After fun closeAll() {
        runCatching { ui { App.activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            App.stack.filterIsInstance<Screen.Workspace>().map { it.sessionId }.distinct().forEach { App.closeWorkspace(it) } } }
    }

    /** what was on the screen when a test failed */
    @get:Rule val onFail = object : org.junit.rules.TestWatcher() {
        override fun failed(e: Throwable?, description: org.junit.runner.Description?) { runCatching { raw("FAIL_" + description?.methodName) } }
    }
    private fun raw(name: String) {
        val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
        instr.uiAutomation.takeScreenshot()?.let { b -> File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    private fun shot(name: String) {
        android.util.Log.i("S154", "shot $name")
        rule.waitForIdle(); Thread.sleep(900)
        val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
        instr.uiAutomation.takeScreenshot()?.let { b -> File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    private fun has(tag: String) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun wait(tag: String, ms: Long = 40_000) = try { rule.waitUntil(ms) { rule.openMoreFor(tag); has(tag) } } catch (e: Throwable) { raw("FAIL_wait_$tag"); throw AssertionError("$tag not shown, top=${App.top}", e) }
    private fun tap(tag: String) { wait(tag); rule.bring(tag); if (tag.startsWith("sb_") || tag.startsWith("scan_page_") || tag.startsWith("settings_section_") || tag.startsWith("way_")) runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }; rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.waitForIdle() }
    /** a real finger through the whole system, not a simulated Compose event */
    private fun finger(a: Offset, b: Offset? = null, hold: Long = 0, steps: Int = 12) {
        // lying, the window can begin beside the camera: what is known in the window is touched on the screen
        val from = origin(); val pts = listOfNotNull(a, b).map { it + from }
        val t0 = android.os.SystemClock.uptimeMillis()
        fun send(what: Int, o: Offset) = android.view.MotionEvent.obtain(t0, android.os.SystemClock.uptimeMillis(), what, o.x, o.y, 0)
            .also { it.source = android.view.InputDevice.SOURCE_TOUCHSCREEN; instr.uiAutomation.injectInputEvent(it, true); it.recycle() }
        send(android.view.MotionEvent.ACTION_DOWN, pts.first())
        // a long press runs on the clock of the Compose test
        if (hold > 0) { rule.mainClock.advanceTimeBy(hold); Thread.sleep(hold); rule.waitForIdle() }
        for (k in 1 until pts.size) for (i in 1..steps) { Thread.sleep(12); send(android.view.MotionEvent.ACTION_MOVE, pts[k - 1] + (pts[k] - pts[k - 1]) * (i / steps.toFloat())) }
        send(android.view.MotionEvent.ACTION_UP, pts.last()); rule.waitForIdle(); Thread.sleep(400)
    }
    private fun origin(): Offset { val at = IntArray(2); instr.runOnMainSync { App.activity?.window?.decorView?.getLocationOnScreen(at) }; return Offset(at[0].toFloat(), at[1].toFloat()) }
    private fun back() { instr.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK); Thread.sleep(700); rule.waitForIdle() }
    private val w get() = ctx.resources.displayMetrics.widthPixels.toFloat()
    private val h get() = ctx.resources.displayMetrics.heightPixels.toFloat()
    private fun turn(land: Boolean) { ui { App.activity?.requestedOrientation = if (land) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }; Thread.sleep(3000); rule.waitForIdle() }
    private fun box(tag: String, n: Int = 0) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()[n].boundsInWindow
    private val name get() = if (ctx.resources.configuration.smallestScreenWidthDp >= 600) "tab" else if (ctx.resources.configuration.fontScale > 1.2f) "big" else "phone"
    private fun view() = App.activity!!.window.decorView


    private fun e(land: Boolean) = name + (if (land) "_land" else "") + "_" + ctx.resources.configuration.locales[0].language
    private fun nodes(tag: String) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
    private fun inside(tag: String) { wait(tag); val v = view(); nodes(tag).forEach { n -> val b = n.boundsInWindow; assertTrue("$tag is cut: $b of ${n.size}", (tag == "move_pad" || tag == "dock144_panel" || b.width >= n.size.width - 2 && b.height >= n.size.height - 2) && b.left >= -1 && b.right <= v.width + 1 && b.bottom <= v.height + 1) } }
    private fun gone(tag: String) = rule.waitUntil(15_000) { nodes(tag).isEmpty() }

    private val folder get() = File(ctx.filesDir, "documents/Papers").apply { mkdirs() }
    @org.junit.After fun clean() { runCatching { ui { Prefs.recents.filter { it.uri.startsWith("file") }.forEach { Prefs.removeRecent(it.uri) }; Prefs.padAway179 = false; Prefs.dial179 = true; View182.forget(); for (l in listOf(false, true)) for (k in KEYS) Prefs.putSheet180(k, l, Float.NaN, Float.NaN) }; folder.deleteRecursively() } }
    private fun state(id: String) = io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)!!
    private fun ses(id: String) = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!
    private fun <T> on(run: () -> T): T = rule.runOnUiThread { run() }
    private val letter = "Stadtwerke Musterstadt\nMusterweg 12, 24500 Musterstadt\nTelefon 04321 123456\nservice@example.de\n\nSehr geehrte Damen und Herren,\nbitte zahlen Sie den offenen Betrag bis zum 15.01.2027.\nIBAN DE89 3704 0044 0532 0130 00\n\nDer Mieter zahlt kleine Reparaturen bis zu einem Betrag von 80 Euro im Einzelfall. Die Ruhezeiten von 22 Uhr bis 6 Uhr sind einzuhalten.\nMit freundlichen Gruessen"
    private fun open(name: String, text: String): String {
        val f = File(folder, "$name.pdf"); PdfTools.textToPdf(text, f, 13f); var id = ""
        ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle(); return id
    }


    private fun waitDots() = rule.waitUntil(20_000) { has("viewer_restore_controls") || has("sr_menu_handle") }
    private val dots get() = if (has("viewer_restore_controls")) "viewer_restore_controls" else "sr_menu_handle"
    @org.junit.Before fun calm() { ui { for (k in listOf("sheet180_doc180", "sheet180_view182", "sheet180_insert180", "dots180", "again180", "sr_dots154")) Prefs.retireHint(k); View182.forget(); Prefs.dial179 = true
        for (l in listOf(false, true)) for (k in KEYS) Prefs.putSheet180(k, l, Float.NaN, Float.NaN); for (k in listOf("doc180_find", "doc180_save", "doc180_read")) Prefs.putOrder180(k, null) } }
    private val long = (1..150).joinToString("\n") { "Absatz $it: Der Mieter zahlt die Miete im Voraus." }
    private val KINDS = listOf("scroll", "one", "flip", "smart")
    /** three dots, Document, View */
    private fun look() { waitDots(); tap(dots); val t = if (App.top is Screen.Workspace) "one159_view" else "sr_opt_view"; wait("doc180"); rule.bring(t); wait(t); inside(t); tap(t); wait("view182"); Thread.sleep(600); rule.waitForIdle(); inside("view182") }
    private fun choose(k: String) { look(); tap("view182_$k"); Thread.sleep(1200); rule.waitForIdle() }
    private fun again(name: String): String { val f = File(folder, "$name.pdf"); var id = ""; ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }; rule.waitUntil(30_000) { id.isNotEmpty() }; Thread.sleep(2500); rule.waitForIdle(); return id }
    private fun open3(name: String): String { val f = File(folder, "$name.pdf"); PdfTools.textToPdf(long, f, 14f); ui { Prefs.setPagePosition(android.net.Uri.fromFile(f).toString(), 0) }; return again(name) }
    private fun lit(k: String) = rule.onNodeWithTag("view182_$k", useUnmergedTree = true).fetchSemanticsNode().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Selected) == true


    private val out = StringBuilder()
    private fun note(t: String) { out.append(t).append('\n'); android.util.Log.i("S154", t); File(ctx.filesDir, "screens").apply { mkdirs() }; File(ctx.filesDir, "screens/tour_$name.txt").writeText(out.toString()) }
    /** everything that can be touched and is smaller than 44 dp, and the smallest letters cannot be known here: they are read from the pictures */
    private fun small(where: String) { val d = ctx.resources.displayMetrics.density; runCatching {
        val roots = rule.onAllNodes(androidx.compose.ui.test.hasClickAction(), useUnmergedTree = false).fetchSemanticsNodes()
        roots.forEach { n -> val b = n.touchBoundsInRoot; val w0 = b.width / d; val h0 = b.height / d; val r = n.boundsInRoot
            if (r.width > 0 && r.height > 0 && (r.width / d < 40 || r.height / d < 40)) note("SMALL $where ${r.width.div(d).toInt()}x${r.height.div(d).toInt()} touch ${w0.toInt()}x${h0.toInt()} " + said(n)) } } }
    private fun said(x: androidx.compose.ui.semantics.SemanticsNode): String { val t = x.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty() + " " + x.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription)?.joinToString(" ").orEmpty() + " #" + x.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag).orEmpty(); return t.trim().take(90) }
    private fun step(what: String, run: () -> Unit) { try { run() } catch (e: Throwable) { note("PROBLEM $what: ${e.message?.lineSequence()?.firstOrNull()?.take(200)}"); raw("Z_$what") } }
    private fun look(name: String) { Thread.sleep(700); rule.waitForIdle(); shot(name); small(name) }
    private fun doc(): String { val f = File(folder, "Rundgang.pdf"); val a = File(folder, "a.pdf"); val b = File(folder, "b.pdf"); PdfTools.textToPdf(long, a, 14f)
        PdfTools.addMarkup(a, b, 0, io.github.karlagathon.signumpdf.pdf.RectF2(60f, 60f, 320f, 78f), io.github.karlagathon.signumpdf.pdf.MarkupType.HIGHLIGHT, 0xFFFFEB3B.toInt())
        PdfTools.addNote(b, a, 1, 120f, 200f, "Fuer die Pruefung lernen"); PdfTools.addMarkup(a, f, 1, io.github.karlagathon.signumpdf.pdf.RectF2(60f, 100f, 320f, 118f), io.github.karlagathon.signumpdf.pdf.MarkupType.UNDERLINE, 0xFF1565C0.toInt()); a.delete(); b.delete()
        return again("Rundgang") }
    private fun quiet() { runCatching { rule.waitUntil(25_000) { App.busy == null } } }

    @Test fun a_windows() { val id = doc(); val st = state(id)
        val all: List<Pair<String, io.github.karlagathon.signumpdf.ui.workspace.Dlg>> = with(io.github.karlagathon.signumpdf.ui.workspace.Dlg::class) { listOf(
            "Versions" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Versions, "ShareSize" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.ShareSize(9_000_000), "PageCrop" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.PageCrop(0),
            "Note" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Note(0, 100f, 100f), "HistoryUndo" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.History(false), "Notes" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Annotations,
            "GoTo" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.GoTo, "Save" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Save, "Close" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Close, "PrintChoice" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.PrintChoice,
            "PrintSheet" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.PrintSheet, "ShareSheet" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.ShareSheet, "ImagePicker" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.ImagePicker, "Ocr" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Ocr,
            "Forms" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Forms, "SmartFill" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.SmartFill, "Watermark" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Watermark, "Protect" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Protect,
            "Compress" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Compress, "Export" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Export, "Info" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Info, "SigWarn" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.SigWarn,
            "SigChooser" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.SigChooser, "Restricted" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Restricted, "Toolbar" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Toolbar, "SaveFormat" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.SaveFormat,
            "SaveLocal" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.SaveLocal, "DateTime" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.DateTime, "RedactConfirm" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.RedactConfirm, "CertSign" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.CertSign,
            "RedactPending" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.RedactPending, "Verify" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Verify(emptyList()), "Stamp" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Stamp, "RepeatMonth" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.RepeatMonth,
            "PageNumbers" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.PageNumbers, "Thumbs" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Thumbs, "Bookmark" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Bookmark(0), "CloudConfirm" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.CloudConfirm,
            "SummaryStart" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.SummaryStart, "Translated" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Translated("Guten Tag", "Good day", "de", "en"), "TranslatePick" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.TranslatePick("Guten Tag"),
            "FormData" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.FormData, "MyDataPick" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.MyDataPick, "Link" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Link("https://example.org")) }
        for ((n, d) in all) step(n) { ui { st.dialog = d }; Thread.sleep(900); quiet(); if (st.dialog == null) note("WINDOW $n closed itself, top=${App.top}"); look("d_${n}_$name")
            ui { st.dialog = null; App.info = null }; rule.waitForIdle(); if (App.top !is Screen.Workspace) ui { App.back() } }
        note("windows done") }

    /** every entry of All tools is really touched: what came of it */
    @Test fun b_tools() { val id = doc(); val st = state(id)
        step("sheet") { ui { st.sheet = true }; wait("document_actions_sheet"); look("t_sheet_$name") }
        for (g in 0..5) { step("group$g") { ui { st.sheet = false }; rule.waitForIdle(); ui { st.sheet = true }; tap("document_category_$g"); look("t_group${g}_$name"); val n = nodes("menu_tile").size; note("GROUP $g entries $n")
            for (i in 0 until n) step("g${g}_$i") { ui { st.sheet = false; st.dialog = null; st.mode = WsMode.VIEW; st.editing153 = false }; if (App.top !is Screen.Workspace) ui { while (App.top !is Screen.Workspace && App.stack.size > 1) App.back() }; rule.waitForIdle()
                ui { st.sheet = true }; tap("document_category_$g"); val all = rule.onAllNodesWithTag("menu_tile", useUnmergedTree = false); runCatching { all[i].performScrollTo() }; val t = said(all.fetchSemanticsNodes()[i]); val before = ses(id).current
                all[i].performClick(); rule.waitForIdle(); Thread.sleep(1500); quiet(); val what = when { App.top !is Screen.Workspace -> "screen ${App.top::class.simpleName}"; st.dialog != null -> "window ${st.dialog!!::class.simpleName}"; App.info != null -> "message ${App.info?.take(60)}"; ses(id).current !== before -> "document changed"; st.mode == WsMode.REDACT -> "redact mode"; else -> "NOTHING SEEN" }
                note("CLICK $g.$i [$t] -> $what"); look("c_${g}_${i}_$name"); ui { App.info = null } } } }
        for (t in listOf("document_edit_bars", "document_versions")) step(t) { ui { st.sheet = false; st.dialog = null; st.mode = WsMode.VIEW }; if (App.top !is Screen.Workspace) ui { while (App.top !is Screen.Workspace && App.stack.size > 1) App.back() }; ui { st.sheet = true }; tap("document_category_5"); tap(t); Thread.sleep(1200); note("CLICK [$t] -> ${st.dialog?.let { it::class.simpleName } ?: "NOTHING SEEN"}"); look("c_${t}_$name") } }

    /** the three dots of the document, and the way to the notes */
    @Test fun c_document() { val id = doc(); val st = state(id)
        val keys = listOf("save", "share", "print", "star", "search", "goto", "pages", "view", "contents", "notes", "versions", "read", "aloud", "night", "lens", "smart")
        for (k in keys) step("doc_$k") { ui { st.dialog = null; st.sheet = false; st.one159 = null; App.info = null }; if (App.top !is Screen.Workspace) ui { while (App.top !is Screen.Workspace && App.stack.size > 1) App.back() }; if (st.search156.open) back(); if (st.lens159) back(); Thread.sleep(600); waitDots(); tap(dots); wait("doc180")
            if (k == "save") look("m_doc_$name"); if (!has("one159_$k")) { rule.bring("one159_$k"); note("HIDDEN $k: only after scrolling") }; tap("one159_$k"); Thread.sleep(1500); quiet()
            note("DOC [$k] -> " + when { App.top !is Screen.Workspace -> "screen ${App.top::class.simpleName}"; st.dialog != null -> "window ${st.dialog!!::class.simpleName}"; st.one159 != null -> "menu ${st.one159}"; App.info != null -> "message ${App.info?.take(60)}"; st.search156.open -> "search"; else -> "seen on the page" }); look("m_${k}_$name") } }

    /** all screens that are not a document */
    @Test fun d_screens() { val list: List<Pair<String, Screen>> = listOf("Home" to Screen.Home, "Tools" to Screen.Tools, "Settings" to Screen.Settings, "Signatures" to Screen.Signatures, "Create" to Screen.Create, "Convert" to Screen.Convert, "ImagesToPdf" to Screen.ImagesToPdf(emptyList()), "Batch" to Screen.Batch(emptyList()),
            "Profile" to Screen.Profile, "MyData" to Screen.MyData, "Saved" to Screen.Saved, "Report" to Screen.Report, "Certs" to Screen.ProfileSection(R.string.certs), "Backup" to Screen.ProfileSection(R.string.backup)) + io.github.karlagathon.signumpdf.ui.ToolKind.entries.map { "Tool_$it" to Screen.Tool(it) }
        for ((n, s) in list) step(n) { ui { App.home(); if (s != Screen.Home) App.go(s) }; Thread.sleep(1200); quiet(); look("s_${n}_$name"); ui { App.info = null } } }
}

private val KEYS = listOf("insert180", "doc180", "view182")
