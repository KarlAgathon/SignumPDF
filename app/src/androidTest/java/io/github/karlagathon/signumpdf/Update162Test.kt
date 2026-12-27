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
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Check
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.ui.workspace.TextSel as TextSel159
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.Touch159
import io.github.karlagathon.signumpdf.scan.Qr159
import io.github.karlagathon.signumpdf.scan.ScanSession
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.theme.SignumTheme
import io.github.karlagathon.signumpdf.ui.v159.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextReplacement
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File

/** 1.6.2: the magnifier moves with the finger, the report has its buttons at the top. Based on 1.5.9: touch and do, magnifier, QR codes, missing page, page choice, where to save, comparing, locked sharing, same documents — real touches, made-up papers. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Update162Test {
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
    private fun wait(tag: String, ms: Long = 40_000) = try { rule.waitUntil(ms) { rule.openMoreFor(tag); has(tag) } } catch (e: Throwable) { android.util.Log.i("SIGNUMTEST", "wait $tag: " + android.util.Log.getStackTraceString(e).take(3000).replace("\n", " | ")); raw("FAIL_wait_$tag"); throw AssertionError("$tag not shown, top=${App.top}", e) }
    private fun tap(tag: String) { wait(tag); rule.bring(tag); if (tag.startsWith("sb_") || tag.startsWith("scan_page_") || tag.startsWith("settings_section_") || tag.startsWith("way_")) runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }; rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.waitForIdle() }
    /** a real finger through the whole system, not a simulated Compose event */
    private fun finger(a: Offset, b: Offset? = null, hold: Long = 0, steps: Int = 12) {
        val pts = listOfNotNull(a, b)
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

    private val folder get() = File(ctx.filesDir, "documents/Papers").apply { mkdirs() }
    @org.junit.After fun clean() { runCatching { ui { ScanSession.clear(ctx); Prefs.recents.filter { it.uri.startsWith("file") }.forEach { Prefs.removeRecent(it.uri) }; Prefs.touch159 = true }; folder.deleteRecursively() } }
    private fun all(tag: String) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
    /** nothing is cut, and nothing hangs out of the screen */
    private fun whole(tag: String) { wait(tag); val v = App.activity!!.window.decorView; all(tag).forEach { n -> val b = n.boundsInWindow; assertTrue("$tag is cut: $b of ${n.size}", b.width >= n.size.width - 2 && b.height >= n.size.height - 2 && b.right <= v.width + 1 && b.bottom <= v.height + 1) } }
    private fun gone(tag: String) = rule.waitUntil(15_000) { !has(tag) }
    private fun e(land: Boolean) = name + if (land) "_land" else ""
    private fun textOf(x: androidx.compose.ui.semantics.SemanticsNode): String {
        val own = x.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty()
        return own + " " + x.children.joinToString(" ") { textOf(it) }
    }
    private fun words(tag: String): String { val n = all(tag).first(); return rule.runOnIdle { textOf(n) } }
    /** 1.5.9: in a document everything stands in the one bar */
    private fun one(key: String) { if (!has("one159")) tap(if (has("viewer_restore_controls")) "viewer_restore_controls" else "sr_menu_handle"); wait("one159_row"); reach(key); tap("one159_$key") }
    /** 1.6.1: what is not among the first eight waits under More */
    private fun reach(key: String) { fun roll(k: String) = runCatching { rule.onNodeWithTag("one159_row", useUnmergedTree = true).performScrollToKey(k) }
        if (has("one159_back") && key != "tune") { roll(key); rule.waitForIdle(); if (!has("one159_$key")) { tap("one159_back"); Thread.sleep(400) } }
        roll(key); rule.waitForIdle(); if (!has("one159_$key") && has("one159_row")) { roll("more"); rule.waitForIdle(); tap("one159_more"); Thread.sleep(400); roll(key); rule.waitForIdle() } }
    private fun state(id: String) = io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)!!
    private var shows = 0
    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) { val n = ++shows; ui { (App.activity as androidx.activity.ComponentActivity).setContent { SignumTheme { androidx.compose.runtime.key(n) { content() } } } }; Thread.sleep(800); rule.waitForIdle() }

    private val letter = "Stadtwerke Musterstadt\nMusterweg 12, 24500 Musterstadt\nTelefon 04321 123456\nservice@example.de\n\nSehr geehrte Damen und Herren,\nbitte zahlen Sie den offenen Betrag bis zum 15.01.2027.\nIBAN DE89 3704 0044 0532 0130 00\n\nDer Mieter zahlt kleine Reparaturen bis zu einem Betrag von 80 Euro im Einzelfall. Die Ruhezeiten von 22 Uhr bis 6 Uhr sind einzuhalten.\nMit freundlichen Gruessen"
    private fun open(name: String, text: String): String {
        val f = File(folder, "$name.pdf"); PdfTools.textToPdf(text, f, 13f); var id = ""
        ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle(); return id
    }
    private fun ways() = listOf(false, true)
    /** a finger with the given time for its way; [rest] = how long it then stays before it is lifted */
    private fun stroke(a: Offset, b: Offset, ms: Long, rest: Long = 0, during: () -> Unit = {}) {
        val t0 = android.os.SystemClock.uptimeMillis(); fun send(what: Int, o: Offset) = android.view.MotionEvent.obtain(t0, android.os.SystemClock.uptimeMillis(), what, o.x, o.y, 0).also { it.source = android.view.InputDevice.SOURCE_TOUCHSCREEN; instr.uiAutomation.injectInputEvent(it, true); it.recycle() }
        send(android.view.MotionEvent.ACTION_DOWN, a); val n = (if (ms < 200) ms / 25 else ms / 12).toInt().coerceAtLeast(3); for (i in 1..n) { Thread.sleep(12); send(android.view.MotionEvent.ACTION_MOVE, a + (b - a) * (i / n.toFloat())) }
        if (rest > 0) { for (k in 1..(rest / 50)) { Thread.sleep(50); send(android.view.MotionEvent.ACTION_MOVE, b + Offset(k % 2f, 0f)) }; during() }
        send(android.view.MotionEvent.ACTION_UP, b); rule.waitForIdle(); Thread.sleep(900); rule.waitForIdle()
    }
    private fun book() = (1..6).joinToString("\n") { p -> (1..60).joinToString("\n") { "Part $p line $it with some more words to read" } }

    @Test fun a_strokes() {
        ui { Prefs.lensWords159 = false; Prefs.lensHow160 = 9 }; val id = open("Strokes", book())
        for (land in ways()) { turn(land); ui { state(id).lens159 = true }; wait("lens159_page"); Thread.sleep(900); val v = view(); val x = v.width * .5f; val low = v.height * (if (land) .5f else .55f); val high = v.height * (if (land) .2f else .25f)
            fun top(): Pair<Int, Float> = rule.runOnUiThread { state(id).pagePlacement.minByOrNull { kotlin.math.abs(it.value.first.y) }!!.let { it.key to it.value.first.y } }
            shot("801_lens_${e(land)}"); whole("lens159_page"); whole("lens159_bar_close"); whole("lens159_bar_more"); whole("lens159_bar_paper")
            val page0 = rule.runOnUiThread { state(id).pagePlacement[0]!!.first.y }
            // slowly: the page stands, the magnifier reads
            stroke(Offset(x * .5f, high), Offset(x * 1.4f, high + 30f), 1200); assertEquals("a slow finger does not move the page", page0, rule.runOnUiThread { state(id).pagePlacement[0]!!.first.y }, 2f)
            // quickly: the page goes with the finger and glides on
            stroke(Offset(x, low), Offset(x, high), 110); shot("802_moved_${e(land)}"); val after = rule.runOnUiThread { state(id).pagePlacement[0]!!.first.y }
            assertTrue("a quick finger moves the page: $page0 to $after", after < page0 - (low - high) * .5f || top().first > 0); assertTrue("it is still on", has("lens159"))
            // back down, then the finger rests and reads again without being lifted
            stroke(Offset(x, high), Offset(x, low), 160, 900) { shot("803_rest_${e(land)}") }; assertTrue(has("lens159")); assertTrue(rule.runOnUiThread { state(id).textSel } == null)
            // held still on a word: chosen
            tap("lens159_bar_close"); gone("lens159")
            stroke(Offset(x, high), Offset(x, low), 120); stroke(Offset(x, high), Offset(x, low), 120); stroke(Offset(x, high), Offset(x, low), 120) }
        turn(false); ui { App.closeWorkspace(id) }
    }
    /** owner's video: at the beginning of a page the magnifier showed the hidden rest of the page before it */
    @Test fun b_edgeOfPages() {
        ui { Prefs.lensWords159 = false; Prefs.lensHow160 = 9 }; val id = open("Edges", book()); turn(true); ui { state(id).lens159 = true }; wait("lens159_page"); Thread.sleep(900); val v = view(); val x = v.width * .5f
        var found: Pair<Int, Float>? = null
        // a quick finger glides on, so the beginning can be run past: then the finger goes back, always by a short way
        for (k in 1..60) { val seen = rule.runOnUiThread { val st = state(id); st.pagePlacement.entries.filter { it.key > 0 }.map { (p, o) -> p to o.first.y + io.github.karlagathon.signumpdf.data.Sessions.get(id)!!.geoms[p].height * st.frame162(p)[1] * o.second } }
            found = seen.firstOrNull { it.second > v.height * .12f && it.second < v.height * .42f }
            if (found != null) break
            val near = seen.minByOrNull { kotlin.math.abs(it.second - v.height * .27f) }
            val way = if (near == null || near.second > v.height * .27f) -1f else 1f
            stroke(Offset(x, v.height * .45f), Offset(x, v.height * (.45f + way * .12f)), 90) }
        assertTrue("a beginning of a page is seen", found != null); val (p, y) = found!!; val cut = rule.runOnUiThread { state(id).frame162(p) }; assertTrue("the margins are cut: ${cut.toList()}", cut[1] > .01f)
        stroke(Offset(x * .4f, y + 26f), Offset(x * .7f, y + 30f), 700); Thread.sleep(900); shot("805_edge_$name"); assertEquals("the page under the finger", p, rule.runOnUiThread { state(id).lensPage162 })
        turn(false); ui { App.closeWorkspace(id) }
    }
    @Test fun c_report() {
        ui { io.github.karlagathon.signumpdf.diagnostics.Diagnostics.setEnabled(App.activity!!, true); App.home(); App.go(Screen.Settings) }; tap("settings_section_${R.string.about}"); Thread.sleep(500)
        ui { App.home() }
        for (land in ways()) { turn(land); ui { App.home(); App.go(Screen.Report) }; wait("report162_send"); wait("report162_health"); Thread.sleep(700); shot("812_report_${e(land)}"); for (t in listOf("send", "save", "zip")) whole("report162_$t"); val v = view(); assertTrue("the buttons are at the top", box("report162_send").top < v.height * .3f)
            tap("report162_part_1"); Thread.sleep(400); shot("813_open_${e(land)}"); runCatching { rule.onNodeWithTag("report162_formats", useUnmergedTree = true).performScrollTo() }; Thread.sleep(400); shot("814_end_${e(land)}"); whole("report162_send"); tap("report162_formats"); wait("diag2_share"); shot("815_formats_${e(land)}"); back(); rule.waitUntil(8000) { !has("diag2_share") }; Thread.sleep(1200); back(); Thread.sleep(800); assertTrue("back leaves the report", App.top != Screen.Report) }
        for (land in ways()) { turn(land); show { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().padding(16.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) { io.github.karlagathon.signumpdf.diagnostics.DiagnosticsScreen() } }; wait("diag2_export"); Thread.sleep(700); shot("810_diag_${e(land)}"); whole("diag2_export"); for (t in listOf("current", "day", "week")) whole("diag_period_$t")
            runCatching { rule.onNodeWithTag("diag2_group_4", useUnmergedTree = true).performScrollTo() }; tap("diag2_group_4"); wait("diag2_level"); Thread.sleep(400); shot("811_diag_rows_${e(land)}") }
        turn(false)
    }
    private fun paper(n: Int, of: Int?): File {
        val b = Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b); c.drawColor(android.graphics.Color.WHITE)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 60f }; c.drawText("Mietvertrag, Teil $n", 110f, 260f, p); p.textSize = 34f
        for (k in 0 until 22) c.drawText("Der Mieter zahlt die Miete im Voraus. Absatz ${n * 30 + k}", 110f, 380f + k * 52f, p)
        if (of != null) c.drawText("Seite $n von $of", 900f, 1680f, p)
        return ScanSession.newFile(ctx, "paper").also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }; b.recycle() }
    }
    private fun scan(numbers: List<Int>, of: Int?) { ui { ScanSession.clear(ctx) }; val f = numbers.map { paper(it, of) }; ScanSession.save(ctx, f.map { ScanSession.Page(it.absolutePath, filter = "ORIGINAL") }, io.github.karlagathon.signumpdf.scan.ScannerProvider.SIGNUM)
        ui { App.home(); App.go(Screen.Scan) }; wait("scan_expand_preview"); Thread.sleep(1500); rule.waitForIdle() }
    /** owner's video: the signature lies in its frame, moves with the finger, and the finished page has it at the same place */
    @Test fun d_signOnScan() {
        val vault = io.github.karlagathon.signumpdf.sign.SignatureVault; val b = Bitmap.createBitmap(600, 200, Bitmap.Config.ARGB_8888); android.graphics.Canvas(b).drawLine(20f, 180f, 580f, 20f, android.graphics.Paint().apply { color = android.graphics.Color.BLUE; strokeWidth = 14f }); val sig = vault.addBitmap("Test", b)
        try { scan(listOf(1, 2, 3), 3); for (land in ways()) { turn(land)
            ui { App.home(); App.go(Screen.Scan) }; wait("scan_preview"); wait("scan_expand_preview"); Thread.sleep(3000); val before = box("scan_expand_preview")
            runCatching { rule.onNodeWithTag("scan149_tools", useUnmergedTree = true).performScrollToKey("sign") }; rule.waitForIdle(); rule.openMoreFor("scan149_tool_sign"); rule.waitForIdle(); val tool = listOf("scan149_tool_sign", "scan160_sign", "scan_tool_sign").first { has(it) }; tap(tool); val n = vault.items.indexOfFirst { it.id == sig.id }; wait("scan149_sig_$n")
            if (!has("scan162_sign_pad")) tap("scan149_sig_$n"); wait("scan162_sign_pad"); Thread.sleep(700); shot("830_sign_${e(land)}"); whole("scan162_sign_done"); if (!land) assertTrue("the page is larger while signing", box("scan_expand_preview").height > before.height * 1.25f)
            val a = box("scan149_sign_box"); val o = origin(); stroke(o + a.center, o + a.center + Offset(-120f, -200f), 300); val c = box("scan149_sign_box"); shot("831_sign_moved_${e(land)}"); assertEquals("it follows the finger", a.center.x - 120f, c.center.x, 45f); assertTrue("up: ${a.center} ${c.center}", c.center.y < a.center.y - 120f)
            // the gold corner makes it larger
            stroke(o + c.bottomRight, o + c.bottomRight + Offset(90f, 30f), 300); val g = box("scan149_sign_box"); assertTrue("larger", g.width > c.width + 40f); assertEquals(c.left, g.left, 3f)
            // touched somewhere else: it goes there
            val p = box("scan_expand_preview"); finger(o + p.center + Offset(0f, -p.height * .15f)); val h = box("scan149_sign_box"); assertEquals(p.center.y - p.height * .15f, h.center.y, 12f); shot("832_sign_put_${e(land)}")
            tap("scan162_sign_done"); gone("scan162_sign_pad"); Thread.sleep(4000); shot("833_signed_${e(land)}") } }
        finally { turn(false); ui { ScanSession.clear(ctx); App.home() }; vault.delete(sig.id) }
    }
    /** owner's video: nobody could leave the QR screen while the code was before the camera */
    @Test fun e_leaveQr() {
        instr.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.CAMERA)
        val card = io.github.karlagathon.signumpdf.scan.Qr159.of("WIFI:T:WPA;S:Gast;P:Beispiel1;;")
        for (land in ways()) { turn(land); var left = 0; show { QrScreen159(card) { left++ } }; wait("qr159_said"); shot("840_qr_${e(land)}"); tap("qr159_close"); assertEquals("the X at the top leaves at once", 1, left)
            show { QrScreen159(card) { left++ } }; wait("qr159_said"); tap("qr159_bar_close"); gone("qr159_said"); assertEquals(1, left); back(); rule.waitForIdle(); assertEquals("back leaves", 2, left) }
        turn(false)
    }
    @Test fun h_scanPreview() {
        scan(listOf(1, 2, 3), 3); for (land in ways()) { turn(land); ui { App.home(); App.go(Screen.Scan) }; wait("scan_preview"); wait("scan159_stack"); Thread.sleep(3000); shot("850_preview_${e(land)}"); whole("scan159_stack"); whole("scan_thumb_0")
            runCatching { rule.onNodeWithTag("scan149_tools", useUnmergedTree = true).performScrollToKey("format") }; rule.waitForIdle(); tap("scan149_tool_format"); wait("scan149_paper_A4"); tap("scan149_paper_A4"); wait("paper162"); shot("851_a4_${e(land)}"); tap("scan149_paper_A5"); shot("852_a5_${e(land)}")
            runCatching { rule.onNodeWithTag("scan149_tools", useUnmergedTree = true).performScrollToKey("paper_ID_CARD") }; rule.waitForIdle(); tap("scan149_paper_ID_CARD"); shot("853_card_${e(land)}"); runCatching { rule.onNodeWithTag("scan149_tools", useUnmergedTree = true).performScrollToKey("paper_FIT") }; rule.waitForIdle(); tap("scan149_paper_FIT"); tap("scan149_panel_back"); gone("paper162")
            back(); wait("scan_leave162"); shot("854_leave_${e(land)}"); for (k in listOf("save", "stay", "discard")) whole("scan_leave_$k"); tap("scan_leave_stay"); gone("scan_leave162"); assertTrue(has("scan_preview")) }
        turn(false); ui { ScanSession.clear(ctx); App.home() }
    }
    @Test fun i_unsaved() {
        var last = ""; for (land in ways()) { turn(land); show { io.github.karlagathon.signumpdf.ui.workspace.UnsavedDialog145("Racun.pdf", { last = "go" }, { last = "save" }, { last = "as" }, { last = "no" }) }; wait("unsaved145"); shot("856_unsaved_${e(land)}")
            for ((k, v) in listOf("save" to "save", "save_as" to "as", "continue" to "go", "discard" to "no")) { runCatching { rule.onNodeWithTag("unsaved145_$k", useUnmergedTree = true).performScrollTo() }; tap("unsaved145_$k"); assertEquals(v, last) } }
        turn(false)
    }
    /** owner's video: his own text was on the page but not in the magnifier */
    @Test fun g_lensSeesAdded() {
        ui { Prefs.lensWords159 = true; Prefs.lensHow160 = 9 }; val id = open("Added", "Datum      Fahrtstrecke      KM"); val o = Overlay("t162", OverlayKind.TEXT, 0, 260f, 300f, 220f, 20f, text = "Haus am Hafen Kiel", fontSize = 14f)
        ui { val s = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!; s.setOverlays(s.current.overlays + o) }; Thread.sleep(700); ui { state(id).lens159 = true }; wait("lens159_bar"); Thread.sleep(700)
        val (from, k) = rule.runOnUiThread { state(id).pagePlacement[0]!! }; stroke(from + Offset(200f * k, 300f * k), from + Offset(240f * k, 300f * k), 700); wait("lens159_sentence"); assertTrue(words("lens159_sentence"), "Haus am Hafen Kiel" in words("lens159_sentence")); shot("845_typed_$name")
        tap("lens159_bar_words"); wait("lens159_page"); Thread.sleep(1200); shot("846_picture_$name")
        // dark dots where the added text is: the page itself is empty there
        val b = box("lens159_page"); val p = instr.uiAutomation.takeScreenshot()!!; var dark = 0; for (y in (b.top + b.height * .3f).toInt()..(b.top + b.height * .7f).toInt() step 2) for (x in (b.left + 40).toInt()..(b.right - 40).toInt() step 2) { val c = p.getPixel(x, y); if (android.graphics.Color.red(c) < 90) dark++ }
        assertTrue("the text is in the magnifier: $dark", dark > 60); tap("lens159_bar_close"); ui { App.closeWorkspace(id) }
    }
    @Test fun w_words() {
        val l = App.activity!!.resources.configuration.locales[0].language; ui { App.home(); App.go(Screen.Report) }; wait("report162_health"); Thread.sleep(700); shot("820_${l}_report"); ui { App.home() }
        ui { Prefs.lensHow160 = 9 }; val id = open("Lens", letter); turn(true); ui { state(id).lens159 = true }; wait("lens159_bar"); Thread.sleep(800); shot("821_${l}_lens"); turn(false); ui { App.closeWorkspace(id) }
        scan(listOf(1, 2), null); back(); wait("scan_leave162"); shot("824_${l}_leave"); ui { ScanSession.clear(ctx); App.home() }
        show { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().padding(16.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) { io.github.karlagathon.signumpdf.diagnostics.DiagnosticsScreen() } }; wait("diag2_export"); Thread.sleep(700); shot("822_${l}_diag")
        show { io.github.karlagathon.signumpdf.ui.workspace.UnsavedDialog145("Racun.pdf", {}, {}, {}, {}) }; wait("unsaved145"); shot("823_${l}_unsaved");
    }
}
