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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.ui.scan.Taken158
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
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File

/** 1.5.9: touch and do, magnifier, QR codes, missing page, page choice, where to save, comparing, locked sharing, same documents — real touches, made-up papers. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Update159Test {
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
    private fun wait(tag: String, ms: Long = 40_000) = try { rule.waitUntil(ms) { has(tag) } } catch (e: Throwable) { raw("FAIL_wait_$tag"); throw AssertionError("$tag not shown, top=${App.top}", e) }
    private fun tap(tag: String) { wait(tag); if (tag.startsWith("sb_") || tag.startsWith("scan_page_") || tag.startsWith("settings_section_") || tag.startsWith("way_")) runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }; rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.waitForIdle() }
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
    private fun one(key: String) { if (!has("one159")) tap(if (has("viewer_restore_controls")) "viewer_restore_controls" else "sr_menu_handle"); wait("one159_row")
        rule.onNodeWithTag("one159_row", useUnmergedTree = true).performScrollToKey(key); rule.waitForIdle(); tap("one159_$key") }
    private fun state(id: String) = io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)!!
    private var shows = 0
    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) { val n = ++shows; ui { (App.activity as androidx.activity.ComponentActivity).setContent { SignumTheme { androidx.compose.runtime.key(n) { content() } } } }; Thread.sleep(800); rule.waitForIdle() }

    private val letter = "Stadtwerke Musterstadt\nMusterweg 12, 24500 Musterstadt\nTelefon 04321 123456\nservice@example.de\n\nSehr geehrte Damen und Herren,\nbitte zahlen Sie den offenen Betrag bis zum 15.01.2027.\nIBAN DE89 3704 0044 0532 0130 00\n\nDer Mieter zahlt kleine Reparaturen bis zu einem Betrag von 80 Euro im Einzelfall. Die Ruhezeiten von 22 Uhr bis 6 Uhr sind einzuhalten.\nMit freundlichen Gruessen"
    private fun open(name: String, text: String): String {
        val f = File(folder, "$name.pdf"); PdfTools.textToPdf(text, f, 13f); var id = ""
        ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle(); return id
    }
    private fun spots(id: String) = state(id).let { st -> rule.waitUntil(20_000) { rule.runOnUiThread { st.spots159[st.scanKey(0)] != null } }; rule.runOnUiThread { st.spots159[st.scanKey(0)]!! } }
    private fun touchSpot(id: String, k: Touch159.Kind) { val sp = spots(id).first { it.found.kind == k }; val b = sp.boxes.first(); val (o, s) = rule.runOnUiThread { state(id).pagePlacement[0]!! }
        finger(o + Offset((b.left + b.right) / 2 * s, (b.top + b.bottom) / 2 * s)); Thread.sleep(500) }

    @Test fun a_touchAndDo() {
        val id = open("Power", letter)
        assertEquals(Touch159.Kind.entries.toSet() - Touch159.Kind.WEB, spots(id).map { it.found.kind }.toSet()); shot("400_lines_$name")
        for (k in listOf(Touch159.Kind.IBAN, Touch159.Kind.PHONE, Touch159.Kind.DATE, Touch159.Kind.MAIL, Touch159.Kind.ADDRESS)) {
            touchSpot(id, k); whole("touched159"); shot("401_${k.name.lowercase()}_$name"); tap("touched159_close"); gone("touched159") }
        touchSpot(id, Touch159.Kind.IBAN); wait("touched159_value"); assertTrue(words("touched159_value"), "DE89 3704 0044 0532 0130 00" in words("touched159_value")); tap("touched159_copy"); gone("touched159")
        val clip = ctx.getSystemService(android.content.ClipboardManager::class.java); ui { assertEquals("DE89370400440532013000", clip.primaryClip?.getItemAt(0)?.text?.toString()) }
        touchSpot(id, Touch159.Kind.DATE); wait("touched159"); tap("touched159_mark"); rule.waitUntil(8000) { rule.runOnUiThread { state(id).textSel != null } }; shot("402_marked_$name"); back(); back()
        turn(true); Thread.sleep(2500); shot("403_lines_${name}_land"); ui { state(id).textSel = null; state(id).marking154 = false; state(id).markTool154 = null }
        runCatching { touchSpot(id, Touch159.Kind.PHONE); whole("touched159"); for (t in listOf("call", "sms", "contact", "copy", "close")) whole("touched159_$t") }.onFailure { shot("FAIL_touch_land"); throw it }; shot("404_phone_${name}_land"); back(); gone("touched159")
        ui { Prefs.touch159 = false }; Thread.sleep(600); assertTrue("switched off", !has("touch_lines159"))
    }

    @Test fun b_magnifier() {
        val id = open("Lease", "Die Haltung von Kleintieren ist erlaubt. ".repeat(24) + "\n\n" + letter); spots(id); one("lens"); wait("lens159")
        val v = App.activity!!.window.decorView; val (o, s) = rule.runOnUiThread { state(id).pagePlacement[0]!! }; val b = spots(id).first { it.found.kind == Touch159.Kind.DATE }.boxes.first()
        val at = o + Offset(b.left * s, (b.top + b.bottom) / 2 * s); finger(Offset(v.width * .2f, at.y), at); Thread.sleep(900); shot("410_lens_$name"); whole("lens159_page")
        assertTrue("the lens is as wide as the screen", box("lens159_page").width > v.width * .9f); assertTrue("the finger stays free", box("lens159_page").bottom < at.y)
        repeat(3) { tap("lens159_bar_more") }; Thread.sleep(700); shot("411_lens_large_$name"); repeat(3) { tap("lens159_bar_less") }
        tap("lens159_bar_words"); wait("lens159_sentence"); assertTrue(words("lens159_sentence"), "15.01.2027" in words("lens159_sentence")); shot("412_sentence_$name")
        tap("lens159_bar_paper"); shot("413_cream_$name"); tap("lens159_bar_paper"); shot("414_black_$name"); turn(true); Thread.sleep(2000)
        finger(Offset(v.height * .3f, v.width * .7f), Offset(v.height * .4f, v.width * .7f)); Thread.sleep(900); for (t in listOf("more", "less", "words", "paper", "close")) whole("lens159_bar_$t"); shot("415_sentence_${name}_land"); tap("lens159_bar_words"); tap("lens159_bar_paper"); Thread.sleep(900); shot("416_lens_${name}_land")
        assertTrue("remembered", !Prefs.lensWords159); tap("lens159_bar_close"); gone("lens159"); ui { Prefs.lensZoom159 = 1 }
    }

    @Test fun c_codes() {
        runCatching { instr.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.CAMERA) }
        val pay = "BCD\n002\n1\nSCT\n\nMusterfirma GmbH\nDE89370400440532013000\nEUR42.90\n\n\nRechnung 0001"
        for (t in listOf("https://example.de/rechnung/0001", pay, "WIFI:T:WPA;S:Zu Hause;P:geheim;;", "Grüße aus Köln")) {
            val m = com.google.zxing.qrcode.QRCodeWriter().encode(t, com.google.zxing.BarcodeFormat.QR_CODE, 420, 420, mapOf(com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8"))
            // turned, as a paper lies on the table, light on dark as well
            for (inv in listOf(false, true)) { val g = ByteArray(480 * 480) { val x = it % 480 - 30; val y = it / 480 - 30; val on = x in 0 until 420 && y in 0 until 420 && m.get(y, 419 - x); (if (on != inv) 30 else 225).toByte() }; assertEquals(t, QrRead159.grey(g, 480, 480, 480)) } }
        ui { ScanSession.clear(ctx); Prefs.lastKind158 = "DOCUMENT"; App.home(); App.go(Screen.Scan) }; wait("kinds158")
        val k = box("kind_now158"); finger(Offset(k.left + 30, k.center.y), Offset(k.right - 20, k.center.y)); Thread.sleep(600); shot("420_kind_$name"); tap("kinds_scan158"); wait("qr159"); Thread.sleep(3000); whole("qr159_hint"); shot("421_reader_$name")
        assertEquals("the last kind is not changed", "DOCUMENT", Prefs.lastKind158); turn(true); shot("422_reader_${name}_land"); back(); wait("kinds158"); shot("423_kind_${name}_land"); turn(false)
        for ((n, t) in listOf("web" to "https://example.de/rechnung/0001?kunde=12", "pay" to pay, "wifi" to "WIFI:T:WPA;S:Zu Hause;P:geheim123;;", "text" to "Ein kurzer Text.")) {
            show { QrScreen159(Qr159.of(t)) {} }; for (land in listOf(false, true)) { turn(land); Thread.sleep(600); whole("qr159_bar"); whole("qr159_bar_close"); shot("424_${n}_${e(land)}") }; turn(false) }
        show { QrScreen159(Qr159.of(pay)) {} }; tap("qr159_row_1"); ui { assertEquals("DE89 3704 0044 0532 0130 00", ctx.getSystemService(android.content.ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString()) }
    }

    private fun paper(n: Int, of: Int?): File {
        val b = Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b); c.drawColor(android.graphics.Color.WHITE)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 60f }; c.drawText("Mietvertrag, Teil $n", 110f, 260f, p); p.textSize = 34f
        for (k in 0 until 22) c.drawText("Der Mieter zahlt die Miete im Voraus. Absatz ${n * 30 + k}", 110f, 380f + k * 52f, p)
        if (of != null) c.drawText("Seite $n von $of", 900f, 1680f, p)
        return ScanSession.newFile(ctx, "paper").also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }; b.recycle() }
    }
    private fun scan(numbers: List<Int>, of: Int?) { ui { ScanSession.clear(ctx) }; val f = numbers.map { paper(it, of) }; ScanSession.save(ctx, f.map { ScanSession.Page(it.absolutePath, filter = "ORIGINAL") }, io.github.karlagathon.signumpdf.scan.ScannerProvider.SIGNUM)
        ui { App.home(); App.go(Screen.Scan) }; wait("scan_thumb_1"); Thread.sleep(1500); rule.waitForIdle() }

    @Test fun d_missingPage() {
        runCatching { instr.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.CAMERA) }
        scan(listOf(1, 2, 4, 5), 5); wait("gap159", 90_000); whole("gap159"); whole("gap159_3"); assertTrue(box("gap159_3").left > box("scan_thumb_1").left && box("gap159_3").left < box("scan_thumb_2").left); shot("430_missing_$name")
        turn(true); wait("gap159"); shot("431_missing_${name}_land"); turn(false); wait("gap159_3"); tap("gap159_3"); wait("numbers159"); Thread.sleep(3500); shot("432_camera_$name"); turn(true); shot("433_camera_${name}_land"); turn(false)
        // really taken with the camera of the emulator
        rule.waitUntil(60_000) { val s = all("shutter").firstOrNull(); s != null && rule.runOnUiThread { !s.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled) } }; Thread.sleep(1500); val before = ScanSession.load(ctx).map { it.file }; tap("shutter")
        val end = android.os.SystemClock.uptimeMillis() + 180_000; while (ScanSession.load(ctx).size < 5 && android.os.SystemClock.uptimeMillis() < end) { rule.mainClock.advanceTimeBy(100); rule.waitForIdle(); Thread.sleep(300) }
        val now = ScanSession.load(ctx).map { it.file }; assertEquals("five pages", 5, now.size); assertEquals("the new one is the third", before, now.filterIndexed { i, _ -> i != 2 }); gone("cameraScan"); Thread.sleep(2500); shot("434_in_its_place_$name")
        // nothing is claimed without printed numbers
        scan(listOf(1, 2, 4), null); Thread.sleep(9000); rule.waitForIdle(); assertTrue(!has("gap159")); scan(listOf(1, 3), 3); wait("gap159", 90_000); tap("gap159_close"); gone("gap159"); assertTrue(!has("gap159_2"))
    }

    @Test fun e_choosePages() {
        scan((1..8).toList(), null); whole("scan159_stack"); shot("440_stack_$name"); assertTrue(words("scan_finish"), "8" in words("scan_finish")); tap("scan159_stack"); wait("pages159"); Thread.sleep(2500); shot("441_all_$name")
        tap("page159_2"); tap("page159_5"); shot("442_six_$name"); for (t in listOf("pages159_share", "pages159_save", "pages159_continue", "pages159_all", "pages159_none", "pages159_big", "pages159_throw")) whole(t); assertTrue(words("pages159_save"), "6" in words("pages159_save"))
        turn(true); wait("pages159"); Thread.sleep(1200); for (t in listOf("pages159_share", "pages159_save", "pages159_continue", "pages159_all", "pages159_throw")) whole(t); shot("443_six_${name}_land"); turn(false)
        tap("pages159_none"); assertTrue(words("pages159_save"), "0" in words("pages159_save")); tap("page159_0"); tap("page159_1"); tap("pages159_big"); tap("page159_3"); wait("page159_big"); Thread.sleep(2500); shot("444_big_$name"); back(); gone("page159_big"); tap("pages159_big")
        back(); gone("pages159"); wait("scan159_stack"); assertTrue("2 of 8 is remembered: ${words("scan159_stack")}", "2" in words("scan159_stack")); shot("445_two_$name")
        tap("scan_finish"); if (has("where159")) tap("where159_new"); wait("scan_save_sheet"); shot("446_save_$name"); back(); wait("scan159_stack"); tap("scan159_stack"); tap("pages159_throw"); Thread.sleep(1200); rule.waitForIdle(); assertEquals(2, ScanSession.load(ctx).size); shot("447_thrown_$name")
    }

    @Test fun f_intoADocument() {
        val id = open("Contract of the flat", "Page one of the contract\n" + "Some lines. ".repeat(900)); val n = rule.runOnUiThread { io.github.karlagathon.signumpdf.data.Sessions.get(id)!!.geoms.size }; assertTrue("several pages: $n", n >= 3); val f = File(folder, "Contract of the flat.pdf")
        ui { App.closeWorkspace(id); App.home() }; scan(listOf(1, 2), null); Thread.sleep(1500); tap("scan_finish"); wait("where159"); Thread.sleep(600); shot("450_where_$name"); assertTrue(words("where159_last"), "$n" in words("where159_last"))
        turn(true); wait("where159"); shot("451_where_${name}_land"); whole("where159_new"); turn(false)
        tap("where159_last"); wait("place159"); Thread.sleep(2500); shot("452_end_$name"); turn(true); Thread.sleep(1500); whole("place159_add"); whole("place159_cancel"); shot("453_end_${name}_land"); turn(false); tap("place159_first"); Thread.sleep(700); shot("454_start_$name"); tap("place159_after"); Thread.sleep(700); shot("455_after_$name")
        tap("place159_add"); rule.waitUntil(60_000) { App.top is Screen.Workspace }; Thread.sleep(3000); shot("456_added_$name")
        assertEquals("written into the file", n + 2, PdfEngine.withDoc(f) { it.numberOfPages }); assertTrue("the first page stays the first", "Page one" in PdfTools.pageTexts(f)[0]); assertTrue("new pages are pictures", PdfTools.pageTexts(f)[1].isBlank() && PdfTools.pageTexts(f)[3].isNotBlank())
        val s = io.github.karlagathon.signumpdf.data.Sessions.get((App.top as Screen.Workspace).sessionId)!!; assertTrue(!s.dirty && s.canUndo); kotlinx.coroutines.runBlocking { s.undo() }; assertEquals("the step can be undone", n, s.geoms.size); assertTrue("the scan is done", ScanSession.load(ctx).isEmpty())
    }

    @Test fun g_whatHasChanged() {
        val filler = (1..70).joinToString("\n") { "Paragraph $it of the contract stays as it is." }
        val a = File(folder, "Lease.pdf"); val b = File(folder, "Lease new.pdf"); PdfTools.textToPdf("Lease\nThe rent is 650 Euro a month.\n$filler\nDogs need consent.\nThe notice period is three months.", a, 13f); PdfTools.textToPdf("Lease\nThe rent is 690 Euro a month.\n$filler\nThe notice period is six months.", b, 13f)
        show { CompareScreen159(a to b) }; for (land in listOf(false, true)) { turn(land); wait("compare159"); whole("compare159_go"); shot("460_choose_${e(land)}") }; turn(false)
        tap("compare159_go"); wait("changes159"); Thread.sleep(2500); assertTrue(words("changes159_now"), "650" in words("changes159_now") && "690" in words("changes159_now")); shot("461_one_$name"); assertTrue(words("changes159_bar_count"), "1 / 3" in words("changes159_bar_count"))
        tap("changes159_bar_next"); Thread.sleep(1500); shot("462_two_$name"); tap("changes159_bar_list"); wait("changes159_list"); assertEquals(3, (0..9).count { has("change159_$it") }); shot("463_list_$name"); tap("change159_2"); Thread.sleep(1500); assertTrue("six" in words("changes159_now")); shot("464_three_$name")
        turn(true); Thread.sleep(2500); if (!has("changes159")) { tap("compare159_go"); wait("changes159"); Thread.sleep(2000) }; for (t in listOf("back", "count", "next", "list", "close")) whole("changes159_bar_$t"); shot("465_beside_${name}_land"); turn(false)
        show { CompareScreen159(a to a) }; tap("compare159_go"); wait("compare159_said"); shot("466_same_$name")
    }

    @Test fun h_sendLocked() {
        val id = open("Payslip", letter); ui { state(id).dialog = io.github.karlagathon.signumpdf.ui.workspace.Dlg.ShareSheet }; wait("share159"); shot("470_how_$name"); whole("share159_go"); tap("share159_more"); Thread.sleep(700); shot("471_more_$name"); tap("share159_more")
        turn(true); wait("share159"); whole("share159_go"); shot("472_how_${name}_land"); turn(false); tap("share159_lock"); shot("473_locked_$name"); tap("share159_go"); wait("share159_send"); val p = words("share159_pass"); assertTrue(p, Regex("[A-Z][a-z]{3}-[A-Z][a-z]{3}-[A-Z][a-z]{3}-\\d{3}").containsMatchIn(p)); shot("474_password_$name")
        tap("share159_bar_other"); assertTrue(words("share159_pass") != p); turn(true); wait("share159_send"); shot("475_password_${name}_land"); turn(false)
        val word = words("share159_pass"); tap("share159_send"); Thread.sleep(6000)
        val out = File(ctx.cacheDir, "share").walkTopDown().filter { it.extension == "pdf" }.maxByOrNull { it.lastModified() }!!; assertTrue("locked", PdfEngine.needsPassword(out)); assertEquals(1, PdfEngine.withDoc(out, Regex("[A-Z][a-z]{3}(-[A-Z][a-z]{3}){2}-\\d{3}").find(word)!!.value) { it.numberOfPages }); raw("476_sent_$name"); back()
    }

    @Test fun i_sameDocuments() {
        for ((k, n) in listOf("Lease of the flat", "Manual", "Power bill").withIndex()) PdfTools.textToPdf(n + " text ".repeat(40 + k * 60), File(folder, "$n.pdf")); val now = System.currentTimeMillis()
        File(folder, "Lease of the flat.pdf").let { it.setLastModified(now - 5 * 86_400_000L); it.copyTo(File(folder, "Lease of the flat (1).pdf")); it.copyTo(File(folder, "Copy 2.pdf")) }; File(folder, "Manual.pdf").let { it.setLastModified(now - 86_400_000L); it.copyTo(File(folder, "Manual copy.pdf")) }
        for (land in listOf(false, true)) { ui { App.home() }; turn(land); tap("nav_files"); wait("files_twins159"); whole("files_twins159"); shot("480_files_${e(land)}"); tap("files_twins159"); wait("twins159"); Thread.sleep(1500); whole("twins159_go"); shot("481_pairs_${e(land)}"); assertEquals(5, all("twin159").size); assertTrue(words("twins159_go"), "3" in words("twins159_go")); back(); gone("twins159"); tap("nav_home") }
        turn(false); tap("nav_files"); tap("files_twins159"); wait("twins159")
        // the one that stays cannot be ticked while it is the only one; another one can stay instead
        rule.onAllNodesWithTag("twin159", useUnmergedTree = true)[0].performClick(); rule.waitForIdle(); assertTrue("3" in words("twins159_go")); rule.onAllNodesWithTag("twin159", useUnmergedTree = true)[1].performClick(); rule.waitForIdle(); assertTrue("2" in words("twins159_go")); shot("482_two_$name")
        tap("twins159_go"); rule.waitUntil(30_000) { folder.listFiles()!!.size == 4 }; Thread.sleep(1500); shot("483_after_$name"); assertTrue(File(folder, "Lease of the flat.pdf").exists() && File(folder, "Power bill.pdf").exists())
        runCatching { io.github.karlagathon.signumpdf.data.Trash.items().forEach { io.github.karlagathon.signumpdf.data.Trash.deleteForever(it) } }
    }

    /** the new words in the language of the app (set from outside) */
    /** the front of a card, shown for a moment after it was taken: as sharp as the scan, and nothing lies on it */
    @Test fun j_takenCard() {
        val w = 2000; val h = 1500; val photo = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(photo); val p = android.graphics.Paint(3)
        c.drawColor(0xFF201A16.toInt()); p.color = 0xFFDCE8EE.toInt(); c.drawRoundRect(200f, 246f, 1800f, 1255f, 60f, 60f, p); p.color = 0xFF9AA7B0.toInt(); c.drawRect(290f, 420f, 700f, 950f, p)
        p.color = 0xFF16202A.toInt(); p.textSize = 78f; c.drawText("MUSTERKARTE", 780f, 400f, p); p.textSize = 46f
        listOf("Name  Mustermann", "Vorname  Erika", "Nummer  0000 0000 0000", "Nur ein Muster").forEachIndexed { k, s -> c.drawText(s, 780f, 540f + k * 110f, p) }
        val f = File(folder, "card159.jpg"); f.outputStream().use { photo.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it) }
        val page = io.github.karlagathon.signumpdf.ui.scan.ScanPage(f, crop = floatArrayOf(.1f, .164f, .9f, .164f, .9f, .8367f, .1f, .8367f), kind = io.github.karlagathon.signumpdf.ui.scan.ScanKind.CARD, recipe = 1)
        val before = Prefs.carefulCard158
        try {
            ui { Prefs.carefulCard158 = true }; val t0 = android.os.SystemClock.elapsedRealtime(); val pic = io.github.karlagathon.signumpdf.ui.scan.takenPicture158(page)!!
            android.util.Log.i("SIGNUMTEST", "taken picture ${pic.width}x${pic.height} in ${android.os.SystemClock.elapsedRealtime() - t0} ms")
            assertTrue("as sharp as the screen: ${pic.width}", pic.width >= 1200)
            for (land in listOf(false, true)) { turn(land)
                show { androidx.compose.foundation.layout.Box(with(androidx.compose.ui.Modifier) { fillMaxSize() }) {
                    Taken158(pic, true)
                    io.github.karlagathon.signumpdf.ui.scan.StepChips150(io.github.karlagathon.signumpdf.ui.scan.ScanKind.CARD, true, with(androidx.compose.ui.Modifier) { align(androidx.compose.ui.Alignment.TopCenter).padding(top = 12.dp) })
                    io.github.karlagathon.signumpdf.ui.scan.TipPlate158(io.github.karlagathon.signumpdf.ui.scan.Tip158(androidx.compose.material.icons.Icons.Outlined.Check, App.str(R.string.d158_sharp), App.str(R.string.d158_now_turn)),
                        with(androidx.compose.ui.Modifier) { align(androidx.compose.ui.Alignment.BottomCenter).padding(bottom = 10.dp) }) } }
                Thread.sleep(1200); wait("cam_taken_picture158"); shot("500_taken_${e(land)}")
                val card = all("cam_taken_picture158").first().boundsInWindow; val tip = all("cam_hint").first().boundsInWindow
                assertTrue("the sentence stands below the card: $card $tip", tip.top >= card.bottom - 2) }
            ui { Prefs.carefulCard158 = false }; assertTrue("Fast stays quick", io.github.karlagathon.signumpdf.ui.scan.takenPicture158(page)!!.width <= 260)
        } finally { ui { Prefs.carefulCard158 = before }; turn(false) }
    }

    private fun choose(id: String, page: Int, word: String): TextSel159 {
        val rev = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!.current.rev; val sc = PdfEngine.scanPage(rev, page); val all = sc.chars.joinToString("") { it.text }; val w = if (word in all) word else word.replace(" ", ""); val from = all.indexOf(w); assertTrue("$word in $all", from >= 0)
        val sel = TextSel159(page, from, from + w.length - 1); ui { state(id).scans[state(id).scanKey(page)] = sc; state(id).textSel = sel }; wait("mark_bar154"); return sel
    }
    private fun entry(row: String, key: String) { wait("${row}_row"); val r = rule.onNodeWithTag("${row}_row", useUnmergedTree = true)
        // a row that fits as a whole cannot be scrolled
        if (r.fetchSemanticsNode().config.contains(androidx.compose.ui.semantics.SemanticsActions.ScrollToIndex)) r.performScrollToKey(key); rule.waitForIdle() }
    private fun spot(id: String, page: Int) = rule.runOnUiThread { state(id).pagePlacement[page]!! }

    /** owner 23.12.2026: "on pomjeri se pola stranice" — a mark must not move the page, lying down least of all */
    @Test fun k_staysWhereItWas() {
        val text = (1..9).joinToString("\n") { p -> (1..60).joinToString("\n") { "Part $p line $it of the long text that goes on" } }
        val id = open("Long", text); for (land in listOf(true, false)) {
            turn(land); Thread.sleep(2000); val v = App.activity!!.window.decorView
            repeat(4) { finger(Offset(v.width * .5f, v.height * .8f), Offset(v.width * .5f, v.height * .25f)) }; Thread.sleep(1500); rule.waitForIdle()
            val page = rule.runOnUiThread { state(id).pagePlacement.entries.filter { (_, o) -> o.first.y < v.height * .4f }.maxOf { it.key } }
            val word = PdfEngine.scanPage(io.github.karlagathon.signumpdf.data.Sessions.get(id)!!.current.rev, page).chars.joinToString("") { it.text }.let { a -> Regex("line ?[0-9]+").find(a)!!.value }
            choose(id, page, word); val before = spot(id, page); shot("505_before_${e(land)}")
            val rev = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!.current.rev
            entry("mark_bar154", "STRIKE"); tap("mark_STRIKE"); val worst = floatArrayOf(0f); val end = android.os.SystemClock.uptimeMillis() + 6000
            while (android.os.SystemClock.uptimeMillis() < end) { rule.mainClock.advanceTimeBy(50); rule.waitForIdle(); val now = spot(id, page); worst[0] = maxOf(worst[0], kotlin.math.abs(now.first.y - before.first.y)); Thread.sleep(40) }
            assertTrue("the mark is in the PDF", io.github.karlagathon.signumpdf.data.Sessions.get(id)!!.current.rev != rev); shot("506_after_${e(land)}")
            assertTrue("the page moved by ${worst[0]} px (land=$land)", worst[0] < 3f); ui { state(id).textSel = null; state(id).marking154 = false; state(id).markTool154 = null }
        }
        ui { App.closeWorkspace(id) }
    }

    /** every way out is on the screen when the phone lies down */
    @Test fun l_unsavedLyingDown() {
        for (land in listOf(false, true)) { turn(land); show { io.github.karlagathon.signumpdf.ui.workspace.UnsavedDialog145("A long name of a document with many words.pdf", {}, {}, {}, {}) }
            wait("unsaved145"); shot("507_unsaved_${e(land)}"); for (k in listOf("save", "save_as", "discard", "continue")) if (!(land && name == "big")) whole("unsaved145_$k") }
    }

    /** one bar for chosen text and for the document, with the choices of Insert inside; never a second menu */
    @Test fun m_oneBar() {
        val id = open("Trip", letter + "\n\nPack the papers"); fun none() { for (t in listOf("document_speed_dial", "floating_palette", "bar144_edit", "bar144_insert", "fan153")) assertTrue("$t is a second menu", !has(t)) }
        for (land in listOf(false, true)) {
            turn(land); val x = e(land); choose(id, 0, "Musterstadt"); shot("510_text_$x"); none(); whole("mark_x_move"); entry("mark_bar154", "x_tune"); shot("511_text_end_$x"); whole("mark_x_tune")
            ui { state(id).textSel = null; state(id).marking154 = false; state(id).markTool154 = null }; Thread.sleep(500)
            tap(if (has("viewer_restore_controls")) "viewer_restore_controls" else "sr_menu_handle"); wait("one159"); shot("512_doc_$x"); none(); whole("one159_edit"); entry("one159", "tune"); shot("513_doc_end_$x")
            entry("one159", "insert"); tap("one159_insert"); wait("one159_back"); shot("514_insert_$x"); entry("one159", "tune"); shot("515_insert_end_$x"); none()
            entry("one159", "shapes"); tap("one159_shapes"); Thread.sleep(500); shot("516_shapes_$x"); back(); wait("one159_signature"); entry("one159", "date"); tap("one159_date"); Thread.sleep(500); shot("517_date_$x"); back(); back(); wait("one159_edit")
            entry("one159", "save"); tap("one159_save"); wait("one159_save_as"); shot("518_save_$x"); tap("one159_close157"); Thread.sleep(400); assertTrue("closed", !has("one159"))
        }
        turn(false)
        // the order is the user's: Print leaves the bar, and comes back
        one("tune"); wait("editbar159"); shot("520_order_doc"); tap("editbar159_0"); Thread.sleep(500); shot("521_order_text"); turn(true); wait("editbar159"); shot("522_order_land"); turn(false); wait("editbar159"); back()
        ui { Prefs.setBarLayout145("doc159", listOf("share" to true, "print" to false)) }; rule.waitForIdle(); Thread.sleep(500); if (!has("one159")) tap("viewer_restore_controls"); wait("one159_share")
        assertTrue("Share is the first", box("one159_share").left < box("one159_edit").left); assertTrue("Print is off", !has("one159_print")); ui { Prefs.setBarLayout145("doc159", null) }
        // a shape is put on the page from the bar
        one("insert"); entry("one159", "shapes"); tap("one159_shapes"); wait("one159_back"); Thread.sleep(500); entry("one159", "shape_rectangle"); tap("one159_shape_rectangle"); rule.waitUntil(10_000) { state(id).pendingPlace != null }; shot("523_place")
        val (o, s) = spot(id, 0); finger(o + Offset(300 * s, 500 * s)); rule.waitUntil(10_000) { state(id).selectedOverlay() != null }; Thread.sleep(700); shot("524_placed"); none()
        tap("tool153_move"); Thread.sleep(700); shot("525_moving"); back(); ui { state(id).dock144 = null }; Thread.sleep(500); entryStrip("more"); tap("tool153_more"); Thread.sleep(700); shot("526_more"); assertTrue("one menu at a time", has("floating_palette") && !has("edit_tools153"))
        back(); Thread.sleep(500); tap("editing_done151"); Thread.sleep(900); shot("527_clean"); none()
        // Move takes the chosen text at once
        choose(id, 0, "Pack the papers"); entry("mark_bar154", "x_move"); tap("mark_x_move"); try { rule.waitUntil(30_000) { state(id).selectedOverlay()?.text?.contains("Pack") == true } } catch (e: Throwable) { raw("FAIL_lift"); throw AssertionError("not lifted: ${state(id).overlays.map { it.kind to it.text }}, selected ${state(id).selected}, busy ${App.busy}", e) }; Thread.sleep(800); shot("528_lifted")
        ui { App.closeWorkspace(id) }
    }
    /** owner 23.12.2026: a signature that was placed and accepted could not be picked again */
    @Test fun n_pickedAgain() {
        val id = open("Sign", letter)
        val ink = io.github.karlagathon.signumpdf.pdf.Overlay("sig", io.github.karlagathon.signumpdf.pdf.OverlayKind.INK, 0, 300f, 520f, 160f, 60f, color = 0xFF1A1466.toInt(), strokeWidth = 2f, points = listOf(0f, 60f, 20f, 0f, 40f, 60f, 120f, 5f, 160f, 60f))
        val box = io.github.karlagathon.signumpdf.pdf.Overlay("box", io.github.karlagathon.signumpdf.pdf.OverlayKind.RECT, 0, 300f, 640f, 120f, 50f)
        ui { val s = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!; s.setOverlays(s.current.overlays + ink + box) }; Thread.sleep(800); rule.waitForIdle()
        for (land in listOf(false, true)) { turn(land); if (land) { val v = App.activity!!.window.decorView; finger(Offset(v.width * .5f, v.height * .8f), Offset(v.width * .5f, v.height * .2f)); Thread.sleep(1200); rule.waitForIdle() }
            for ((key, hold) in listOf("sig" to 0L, "box" to 0L, "sig" to 900L)) {
                val o = if (key == "sig") ink else box; val v = App.activity!!.window.decorView
                fun where(): Offset { val (p, k) = spot(id, 0); return p + Offset((o.cx + 12f) * k, (o.cy + 10f) * k) }
                for (t in 0 until 5) { if (where().y < v.height * .7f && where().y > v.height * .1f) break; finger(Offset(v.width * .5f, v.height * .6f), Offset(v.width * .5f, v.height * .35f)); Thread.sleep(900); rule.waitForIdle() }
                finger(where(), hold = hold); try { rule.waitUntil(10_000) { state(id).selected == key && state(id).editing153 } } catch (e: Throwable) { raw("FAIL_pick"); throw AssertionError("$key hold=$hold land=$land: selected ${state(id).selected}, editing ${state(id).editing153}", e) }
                Thread.sleep(700); shot("530_${key}_${hold}_${e(land)}"); wait("tool153_move")
                val bar = box("edit_tools153"); val (p, k) = spot(id, 0); val top = p.y + (o.cy - o.h / 2) * k; val end = p.y + (o.cy + o.h / 2) * k; assertTrue("$key is below the bar: $bar $top $end", end <= bar.top || top >= bar.bottom)
                ; if (key == "sig" && hold == 0L) { tap("tool153_move"); wait("move_pad"); Thread.sleep(600); shot("531_pad_${e(land)}"); val pad = box("move_pad"); val b2 = box("edit_tools153"); assertTrue("the pad and the bar: $pad $b2", !pad.overlaps(b2)); back() }
                tap("editing_done151"); Thread.sleep(700); rule.waitForIdle(); assertTrue("clean again", !state(id).editing153 && state(id).selected == null) }
        }
        ui { App.closeWorkspace(id) }
    }
    /** owner 23.12.2026: a signature inside a saved PDF had a plain frame and jumped after the finger was lifted */
    @Test fun o_signatureOfThePdf() {
        val a = File(folder, "Plain.pdf"); PdfTools.textToPdf(letter, a, 13f); val f = File(folder, "Signed.pdf")
        val bmp = Bitmap.createBitmap(600, 200, Bitmap.Config.ARGB_8888); android.graphics.Canvas(bmp).drawPath(android.graphics.Path().apply { moveTo(20f, 180f); lineTo(80f, 20f); lineTo(140f, 180f); lineTo(400f, 40f); lineTo(580f, 170f) },
            android.graphics.Paint().apply { color = 0xFF1A3C9C.toInt(); strokeWidth = 9f; style = android.graphics.Paint.Style.STROKE; isAntiAlias = true })
        val o = io.github.karlagathon.signumpdf.pdf.Overlay("x", io.github.karlagathon.signumpdf.pdf.OverlayKind.IMAGE, 0, 300f, 520f, 180f, 60f, rotation = 8f, ref = "x")
        PdfEngine.export(a, f, listOf(o), { bmp }, false)
        var id = ""; ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle()
        fun ses() = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!
        fun at(x: Float, y: Float): Offset { val (p, k) = spot(id, 0); return p + Offset(x * k, y * k) }
        assertTrue("it is part of the page", ses().current.overlays.isEmpty()); one("edit"); wait("editing_done151"); Thread.sleep(700)
        finger(at(300f, 520f)); rule.waitUntil(20_000) { state(id).selectedOverlay() != null }; Thread.sleep(900); shot("540_picked_$name")
        val got = state(id).selectedOverlay()!!; assertEquals("same place", 300f, got.cx, 1f); assertEquals(520f, got.cy, 1f); assertEquals(180f, got.w, 1f); assertEquals(60f, got.h, 1f); assertEquals("same turn", 8f, got.rotation, .5f)
        // nothing was done with it: the document is what it was
        finger(at(300f, 700f)); rule.waitUntil(15_000) { ses().current.overlays.isEmpty() }; assertTrue("no unsaved change", !ses().dirty && ses().history.size == 1)
        finger(at(300f, 520f)); rule.waitUntil(20_000) { state(id).selectedOverlay() != null }; Thread.sleep(900)
        finger(at(300f, 520f), at(360f, 620f), steps = 30); rule.waitUntil(10_000) { (state(id).selectedOverlay()?.cy ?: 0f) > 600f }; Thread.sleep(700); shot("541_moved_$name"); assertTrue("it is there once", ses().current.overlays.size == 1)
        tap("editing_done151"); Thread.sleep(900); shot("542_done_$name")
        val page = ses().renderer!!.renderBlocking(0, 595, 842)!!; var ink = 0; for (y in 490..550) for (x in 220..380) { val c = page.getPixel(x, y); if (android.graphics.Color.blue(c) - android.graphics.Color.red(c) > 60) ink++ }; assertEquals("the old place is empty", 0, ink)
        ui { App.closeWorkspace(id) }
    }
    private fun entryStrip(key: String) = entry("edit_tools153", key)

    /** owner 23.12.2026: Move opened two more bars and the page became smaller; the rest of the line slid below the moved words */
    @Test fun p_moveKeepsEverythingElse() {
        val id = open("Line", letter); fun chars() = PdfEngine.scanPage(io.github.karlagathon.signumpdf.data.Sessions.get(id)!!.current.rev, 0).chars
        for (land in listOf(false, true)) { turn(land); val x = e(land); val before = chars(); val word = if (land) "service" else "Stadtwerke"
            choose(id, 0, word); Thread.sleep(500); val place = spot(id, 0); entry("mark_bar154", "x_move"); tap("mark_x_move")
            rule.waitUntil(30_000) { state(id).selectedOverlay()?.text?.contains(word) == true }; Thread.sleep(1200); rule.waitForIdle(); shot("550_moving_$x")
            val now = spot(id, 0); assertTrue("the page stays as it was: $place $now", kotlin.math.abs(place.second - now.second) < .01f && (place.first - now.first).getDistance() < 3f)
            assertTrue("one bar only", !has("editing_strip151") && !has("bar144_edit") && !has("document_speed_dial")); whole("editing_done151"); whole("edit_undo153"); whole("tool153_change")
            val after = chars(); assertEquals("only the word is gone", before.size - word.length, after.size)
            val rest = before.toMutableList(); for (c in after) { val k = rest.indexOfFirst { it.text == c.text && kotlin.math.abs(it.box.left - c.box.left) < .5f && kotlin.math.abs(it.box.top - c.box.top) < .5f }; assertTrue("${c.text} at ${c.box} was somewhere else", k >= 0); rest.removeAt(k) }
            tap("editing_done151"); Thread.sleep(900); assertTrue("reading again", !state(id).editing153); val end = spot(id, 0); assertTrue("still the same place", (place.first - end.first).getDistance() < 3f) }
        // an empty place: nothing opens
        turn(false); val (o, k) = spot(id, 0); finger(o + Offset(300f * k, 700f * k), hold = 900); Thread.sleep(900); assertTrue("no window", state(id).dialog == null)
        ui { App.closeWorkspace(id) }
    }

    /** the magnifier opens at the chosen words */
    @Test fun q_magnifierForChosenText() {
        val id = open("Lens", letter); choose(id, 0, "Musterstadt"); entry("mark_bar154", "x_lens"); tap("mark_x_lens"); wait("lens159"); Thread.sleep(900); shot("551_lens_$name"); whole("lens159_page"); tap("lens159_bar_close"); gone("lens159")
        ui { App.closeWorkspace(id) }
    }

    @Test fun w_words() {
        val l = App.activity!!.resources.configuration.locales[0].language; val f = File(folder, "A.pdf"); PdfTools.textToPdf(letter, f, 13f); val g = File(folder, "B.pdf"); PdfTools.textToPdf(letter.replace("80", "90"), g, 13f)
        val id = open("Power", letter); touchSpot(id, Touch159.Kind.PHONE); wait("touched159"); shot("490_${l}_touch"); ui { state(id).touched159 = null; state(id).lens159 = true }; wait("lens159"); shot("491_${l}_lens"); ui { state(id).lens159 = false; state(id).dialog = io.github.karlagathon.signumpdf.ui.workspace.Dlg.ShareSheet }
        wait("share159"); tap("share159_lock"); shot("492_${l}_share"); tap("share159_go"); wait("share159_send"); shot("493_${l}_password"); ui { state(id).dialog = null }; choose(id, 0, "Musterstadt"); shot("501_${l}_textbar"); entry("mark_bar154", "x_tune"); shot("502_${l}_textbar_end"); ui { state(id).textSel = null; state(id).marking154 = false; state(id).markTool154 = null }; Thread.sleep(400)
        tap("viewer_restore_controls"); wait("one159"); shot("503_${l}_docbar"); ui { state(id).one159 = null; state(id).editBar159 = 3 }; wait("editbar159"); shot("504_${l}_order"); ui { state(id).editBar159 = -1; App.closeWorkspace(id) }
        scan(listOf(1, 3), 3); wait("gap159", 90_000); shot("494_${l}_missing"); tap("scan159_stack"); tap("page159_1"); Thread.sleep(1200); shot("495_${l}_pages"); tap("pages159_save"); if (has("where159")) { shot("496_${l}_where"); tap("where159_last"); wait("place159"); Thread.sleep(1500); shot("497_${l}_place") }
        ui { App.home(); ScanSession.clear(ctx) }; show { QrScreen159(Qr159.of("BCD\n002\n1\nSCT\n\nMusterfirma GmbH\nDE89370400440532013000\nEUR42.90\n\n\nRechnung 0001")) {} }; shot("498_${l}_pay"); show { CompareScreen159(f to g) }; shot("499_${l}_compare")
        val d = { n: String -> io.github.karlagathon.signumpdf.ui.home.DevFile(android.net.Uri.fromFile(f), f.path + n, n, 9000, 1_780_000_000_000L) }; show { Twins159Screen(listOf(listOf(d("A.pdf"), d("B.pdf"))), {}) {} }; shot("499b_${l}_twins")
    }
}
