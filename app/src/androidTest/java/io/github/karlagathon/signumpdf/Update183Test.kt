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

/** 1.8.3: golden opening and saving, Smart Read that keeps its text, Page and Arrange, words under the scan, and the new crop; with a book of 200 pages, little memory and every kind of screen. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Update183Test {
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

    private var shows = 0
    private fun show(lang: String?, content: @androidx.compose.runtime.Composable () -> Unit) { val n = ++shows; ui { (App.activity as androidx.activity.ComponentActivity).setContent { val base = androidx.compose.ui.platform.LocalContext.current
        val conf = android.content.res.Configuration(base.resources.configuration).apply { if (lang != null) setLocale(java.util.Locale.forLanguageTag(lang)) }
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides object : android.view.ContextThemeWrapper(base, 0) { private val r = base.createConfigurationContext(conf).resources; override fun getResources() = r }, androidx.compose.ui.platform.LocalConfiguration provides conf,
            androidx.compose.ui.platform.LocalLayoutDirection provides if (lang == "ar") androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr) {
            SignumTheme { androidx.compose.runtime.key(n) { content() } } } } }; Thread.sleep(700); rule.waitForIdle() }


    private fun say(t: String) { android.util.Log.i("SIGNUMTEST", t); File(File(ctx.filesDir, "screens").apply { mkdirs() }, "times183.txt").appendText("$name $t\n") }
    /** 200 pages with text and a picture on each: about the size of a real manual */
    private fun book(pages: Int, kb: Int): File { val f = File(ctx.cacheDir, "book_${pages}_$kb.pdf"); if (f.length() > 0) return f
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
        com.tom_roush.pdfbox.pdmodel.PDDocument(com.tom_roush.pdfbox.io.MemoryUsageSetting.setupTempFileOnly().setTempDir(ctx.cacheDir)).use { d ->
            val rnd = java.util.Random(7); val side = kotlin.math.sqrt(kb * 1024.0 / 1.1).toInt().coerceIn(60, 900)
            for (p in 1..pages) { val page = com.tom_roush.pdfbox.pdmodel.PDPage(com.tom_roush.pdfbox.pdmodel.common.PDRectangle.A4); d.addPage(page)
                val b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888); val px = IntArray(side * side) { 0xFF000000.toInt() or rnd.nextInt(0xFFFFFF) }; b.setPixels(px, 0, side, 0, 0, side, side)
                val im = com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory.createFromImage(d, b, .8f); b.recycle()
                com.tom_roush.pdfbox.pdmodel.PDPageContentStream(d, page).use { c -> c.drawImage(im, 380f, 640f, 150f, 150f); val font = com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA
                    c.beginText(); c.setFont(font, 20f); c.newLineAtOffset(50f, 770f); c.showText("Kapitel $p"); c.setFont(font, 11f); c.setLeading(15f); c.newLineAtOffset(0f, -160f)
                    for (l in 1..36) { c.showText("Seite $p Zeile $l: der Mieter zahlt die Miete im Voraus und haelt die Ruhezeiten ein."); c.newLine() }; c.endText() } }
            d.save(f) }
        return f }
    private fun put(src: File, as_: String) = File(folder, as_).also { src.copyTo(it, overwrite = true) }
    private fun used() = Runtime.getRuntime().let { (it.totalMemory() - it.freeMemory()) / 1048576 }
    private fun memory() = "heap ${used()} MB of ${Runtime.getRuntime().maxMemory() / 1048576}, native ${android.os.Debug.getNativeHeapAllocatedSize() / 1048576} MB"
    private fun rest() { repeat(3) { Runtime.getRuntime().gc(); Thread.sleep(250) } }
    private fun closeAll2() { ui { App.stack.filterIsInstance<Screen.Workspace>().map { it.sessionId }.distinct().forEach { App.closeWorkspace(it); io.github.karlagathon.signumpdf.data.Sessions.close(it) }; App.home() } }
    private fun raw2(n: String) = raw(n)

    /** opens it and looks all the time how far it says it is */
    private fun openWatched(f: File, picture: String?): Pair<String, List<Float>> {
        var id = ""; val seen = ArrayList<Float>(); var taken = 0; val t0 = android.os.SystemClock.uptimeMillis()
        ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(240_000) { App.busy?.progress?.part?.let { seen += it }; if (picture != null && taken < 3 && has("open183") && (seen.lastOrNull() ?: 0f) > listOf(.05f, .45f, .8f)[taken]) { raw2("${picture}_$taken"); taken++ }; id.isNotEmpty() && App.busy == null }
        say("open ${f.length() / 1048576} MB: ${android.os.SystemClock.uptimeMillis() - t0} ms, steps ${seen.distinct().size}, pictures $taken, ${memory()}")
        for (i in 1 until seen.size) assertTrue("never back: ${seen[i - 1]} ${seen[i]}", seen[i] >= seen[i - 1])
        return id to seen }

    /** a book of 200 pages opens under the golden line; Smart Read prepares it once and has it at once the next time */
    @Test fun a_book() {
        val f = put(book(200, 110), "Buch.pdf"); Thread.sleep(1500); val (id, seen) = openWatched(f, "a0_open_$name"); assertTrue("more than a few steps: ${seen.distinct()}", seen.distinct().size >= 4); assertEquals(200, ses(id).geoms.size)
        Thread.sleep(1500); shot("a1_opened_$name"); assertTrue(on { ses(id).smart183() } == null)
        val t0 = android.os.SystemClock.uptimeMillis(); ui { App.go(Screen.SmartRead(id)) }; var n = 0; rule.waitUntil(300_000) { if (n < 2 && has("sr_ring154")) { Thread.sleep(700); raw2("a2_smart_${name}_$n"); n++ }; has("sr_menu_handle") }; val first = android.os.SystemClock.uptimeMillis() - t0; assertTrue("the picture was there", n > 0)
        val kept = on { ses(id).smart183() }; assertTrue("kept", kept != null && kept.last().page == 199); shot("a3_smart_ready_$name"); back(); rule.waitUntil(15_000) { App.top is Screen.Workspace }; Thread.sleep(800)
        val t1 = android.os.SystemClock.uptimeMillis(); ui { App.go(Screen.SmartRead(id)) }; rule.waitUntil(20_000) { assertTrue("no waiting the second time", !has("sr_ring154")); has("sr_menu_handle") }; val again = android.os.SystemClock.uptimeMillis() - t1; say("smart 200 pages: first $first ms, again $again ms, ${memory()}")
        assertTrue("the same text", on { ses(id).smart183() } === kept)
        // turned, and back: it stays
        turn(true); wait("sr_menu_handle"); shot("a4_smart_land_$name"); turn(false); back()
        // another order of the pages is another text
        runBlocking { ses(id).commitNative(label = io.github.karlagathon.signumpdf.data.HistoryLabel(R.string.history_scan_added)) { a, b -> PdfTools.reorder(a, b, listOf(1, 0) + (2 until 200)) } }; assertTrue("changed, so it is prepared anew", on { ses(id).smart183() } == null)
        runBlocking { ses(id).undo() }; assertTrue("undone, so it fits again", on { ses(id).smart183() } != null)
        val s = ses(id); closeAll2(); assertTrue("closed, so it is gone", runCatching { s.smart183() }.getOrNull() == null)
    }

    /** when Smart Read is the way he reads: one golden line from the beginning to the end, upright and lying */
    @Test fun b_straightToSmart() {
        val f = put(book(200, 110), "Direkt.pdf"); ui { View182.forget() }; var (id, _) = openWatched(f, null); on { View182.pick(ses(id), Kind182.SMART, false) }; closeAll2()
        for (land in listOf(false, true)) { turn(land); val seen = ArrayList<Float>(); val tops = ArrayList<Float>(); id = ""; var n = 0
            ui { App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
            rule.waitUntil(300_000) { for (t in listOf("open183_sheet", "sr_ring154")) if (has(t)) runCatching { tops += nodes(t).first().boundsInRoot.top; nodes(t).first().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription)?.first()?.removeSuffix(" %")?.toFloat()?.let { seen += it } }
                // since 1.8.5 opening can be over before anybody sees it: then only the second part is there
                if (n == 0 && has("open183") || n < 2 && has("sr_ring154")) { val ring = has("sr_ring154"); Thread.sleep(400); raw2("b${if (ring) 1 else 0}_line_${e(land)}"); n = if (ring) 2 else 1 }; App.top is Screen.SmartRead && has("sr_menu_handle") }
            say("straight to smart ${e(land)}: ${seen.distinct().size} steps"); assertEquals("the line was seen", 2, n); assertTrue("the page does not jump: ${tops.distinct()}", tops.max() - tops.min() < 6f); for (i in 1 until seen.size) assertTrue("one line, never back: ${seen[i - 1]} ${seen[i]}", seen[i] >= seen[i - 1] - .01f)
            back(); rule.waitUntil(8_000) { App.top == Screen.Home } }
        turn(false); ui { View182.forget() }
    }

    /** a large document is saved: the line closes only when the file is written and right; an error never closes it */
    @Test fun c_save() {
        val f = put(book(200, 260), "Gross.pdf"); val out = File(folder, "Kopie.pdf")
        for (land in listOf(false, true)) { turn(land); val (id, _) = openWatched(f, null); wait("dock180_plus"); out.delete(); out.createNewFile()
            val seen = ArrayList<Float>(); var done = false; var n = 0; val t0 = android.os.SystemClock.uptimeMillis()
            ui { App.launchBusy(App.str(R.string.saving)) { val c = ses(id).protectedCopy(ctx, true); try { for (i in 0..3) { io.github.karlagathon.signumpdf.data.Progress183.window(.35f + .16f * i, .51f + .16f * i); kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { io.github.karlagathon.signumpdf.io.FileIO.writeToUri(ctx, c, android.net.Uri.fromFile(out)) }; kotlinx.coroutines.delay(900) } } finally { c.delete() } } }
            rule.waitUntil(240_000) { App.busy?.progress?.let { p -> seen += p.part; if (p.done) { done = true; assertEquals("written before it closes", f.length(), out.length()) } }; if (n == 0 && has("save183") && (seen.lastOrNull() ?: 0f) > .4f) { raw2("c0_saving_${e(land)}"); n = 1 }; if (n <= 1 && has("save183_done")) { Thread.sleep(150); raw2("c1_saved_${e(land)}"); n = 2 }; App.busy == null }
            say("save ${f.length() / 1048576} MB: ${android.os.SystemClock.uptimeMillis() - t0} ms, ${seen.distinct().size} steps, seen $n, done $done"); assertTrue("the card was seen, and closed at the end: $n $done", n == 2 && done); assertTrue(f.readBytes().contentEquals(out.readBytes())); for (i in 1 until seen.size) assertTrue(seen[i] >= seen[i - 1])
            // nowhere to write: no closed line, no "Saved"
            var closed = false; ui { App.launchBusy(App.str(R.string.saving)) { kotlinx.coroutines.delay(1200); kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { io.github.karlagathon.signumpdf.io.FileIO.writeToUri(ctx, f, android.net.Uri.fromFile(File("/system/nowhere/x.pdf"))) } } }
            rule.waitUntil(60_000) { if (App.busy?.progress?.done == true) closed = true; App.busy == null }; assertTrue("an error is no success", !closed); closeAll2() }
        turn(false)
    }

    /** again and again, turned and stopped in the middle: nothing breaks and the memory comes back */
    @Test fun d_stress() {
        val f = put(book(200, 110), "Stress.pdf"); var (id, _) = openWatched(f, null); closeAll2(); rest(); val m0 = used(); val n0 = android.os.Debug.getNativeHeapAllocatedSize() / 1048576; say("before ${memory()}")
        repeat(8) { k -> id = ""
            ui { App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
            if (k % 4 == 1) ui { App.activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }; if (k % 4 == 2) ui { App.activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
            if (k % 4 == 3) { Thread.sleep(300L + 400 * (k % 3)); ui { App.busy?.cancel?.invoke() } }
            rule.waitUntil(120_000) { App.busy == null }; if (id.isEmpty()) { say("stopped in the middle, round $k"); ui { App.home() }; return@repeat }
            ui { App.go(Screen.SmartRead(id)) }; if (k % 2 == 0) { Thread.sleep(900); rule.waitForIdle(); ui { App.back() } } else rule.waitUntil(120_000) { has("sr_menu_handle") }
            if (k == 4) ui { App.activity?.moveTaskToBack(true) }; if (k == 4) { Thread.sleep(1500); ctx.startActivity(ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)!!.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)); Thread.sleep(2500) }
            closeAll2(); rule.waitForIdle() }
        turn(false); rest(); say("after ${memory()}"); assertTrue("the heap comes back: $m0 → ${used()}", used() < m0 + 40); assertTrue("native memory comes back: $n0 → ${android.os.Debug.getNativeHeapAllocatedSize() / 1048576}", android.os.Debug.getNativeHeapAllocatedSize() / 1048576 < n0 + 90)
    }

    /** a weak phone: only little memory is left free; it works, or it says so, but it never ends */
    @Test fun e_littleMemory() {
        val f = put(book(200, 110), "Wenig.pdf"); val hold = ArrayList<ByteArray>(); val max = Runtime.getRuntime().maxMemory() / 1048576
        try { for (left in listOf(96L, 64L, 40L)) { Runtime.getRuntime().gc(); while (max - used() > left) hold += ByteArray(2 * 1048576); say("free $left MB of $max")
                val (id, _) = openWatched(f, null); assertEquals(200, ses(id).geoms.size); ui { App.go(Screen.SmartRead(id)) }; rule.waitUntil(300_000) { has("sr_menu_handle") }; say("smart with $left MB left: kept ${on { ses(id).smart183() } != null}, ${memory()}"); closeAll2() }
        } finally { hold.clear(); Runtime.getRuntime().gc() }
    }

    private fun paper(): File { val b = Bitmap.createBitmap(1500, 2000, Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b); c.drawColor(0xFF6B5A48.toInt()); val p = android.graphics.Paint(3).apply { color = android.graphics.Color.WHITE }
        c.drawPath(android.graphics.Path().apply { moveTo(330f, 420f); lineTo(1180f, 460f); lineTo(1120f, 1620f); lineTo(300f, 1560f); close() }, p); p.color = android.graphics.Color.BLACK; p.textSize = 44f; for (k in 0 until 18) c.drawText("Der Mieter zahlt die Miete.  $k", 390f, 560f + k * 54f, p)
        return ScanSession.newFile(ctx, "paper").also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }; b.recycle() } }
    private val quad = floatArrayOf(330f / 1500, 420f / 2000, 1180f / 1500, 460f / 2000, 1120f / 1500, 1620f / 2000, 300f / 1500, 1560f / 2000)
    private var result: FloatArray? = null; private var left183 = false
    private var warm = false
    private fun crop(q: FloatArray = quad) { if (!warm) { rule.waitForIdle(); Thread.sleep(5000); rule.waitForIdle(); warm = true }; result = null; left183 = false; val f = paper(); show(null) { CropScreen(ScanPage(f, crop = q.copyOf()), onDone = { quad186, _ -> result = quad186 }, onCancel = { left183 = true }) }; Thread.sleep(600); if (!has("corner_0")) show(null) { CropScreen(ScanPage(f, crop = q.copyOf()), onDone = { quad186, _ -> result = quad186 }, onCancel = { left183 = true }) }; wait("corner_0"); Thread.sleep(700); rule.waitForIdle() }
    private fun drag(tag: String, dx: Float, dy: Float, held: () -> Unit = {}) { val n = rule.onNodeWithTag(tag, useUnmergedTree = true); n.performTouchInput { down(center); moveBy(Offset(dx / 2, dy / 2)); moveBy(Offset(dx / 2, dy / 2)) }; rule.waitForIdle(); held(); rule.onNodeWithTag(tag, useUnmergedTree = true); rule.onNodeWithTag("scan_crop", useUnmergedTree = true).performTouchInput { up() }; rule.waitForIdle(); Thread.sleep(500); rule.waitForIdle() }
    private fun done(): FloatArray { result = null; tap("crop_apply"); rule.waitUntil(8_000) { result != null }; return result!! }
    private fun lit183(t: String) = rule.onNodeWithTag(t, useUnmergedTree = true).fetchSemanticsNode().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Selected) == true
    private fun allFree() { val v = view(); for (k in 0..3) { val c = mid("corner_$k"); assertTrue("corner $k can be held: $c in ${v.width} x ${v.height}", c.x > 8 && c.x < v.width - 8 && c.y > box(if (has("crop_top")) "crop_top" else "scan_crop").top && c.y < v.height) } }

    /** the middle of what can be held, also where a part of it lies behind the edge of the room */
    private fun mid(tag: String) = nodes(tag).first().let { n -> on { val c = n.layoutInfo.coordinates; c.localToWindow(Offset(c.size.width / 2f, c.size.height / 2f)) } }
    /** the paper is near, a corner stays under the finger, Free moves one side and Ratio all of it, and pulled outwards the photo gives way */
    @Test fun f_crop() {
        for (land in listOf(false, true)) { turn(land); crop(); shot("f0_near_${e(land)}"); allFree(); assertTrue("it begins free", lit183("crop_free") && !lit183("crop_ratio"))
            val wide = mid("corner_1").x - mid("corner_0").x; val high = mid("corner_3").y - mid("corner_0").y; assertTrue("it fills the width or the height: $wide x $high of ${view().width} x ${view().height}", wide > view().width * .7f || high > (view().height) * .5f)
            // nothing touched, nothing changed
            done().forEachIndexed { i, v -> assertEquals(quad[i], v, .0005f) }
            val u = ctx.resources.displayMetrics.density; val c0 = mid("corner_0")
            drag("corner_0", 24 * u, 20 * u) { val now = mid("corner_0"); assertEquals("under the finger", c0.x + 24 * u, now.x, 3f); assertEquals(c0.y + 20 * u, now.y, 3f); assertTrue(has("crop_loupe")); shot("f1_corner_${e(land)}") }
            var q = done(); assertTrue("one corner alone", q[0] > quad[0] && q[1] > quad[1]); for (i in 2..7) assertEquals(quad[i], q[i], .0005f)
            tap2("undo"); q = done(); for (i in 0..7) assertEquals("undone", quad[i], q[i], .0005f)
            drag("side_1", -30 * u, 0f) { assertTrue("the loupe for a side", has("crop_loupe")); shot("f2_side_${e(land)}") }; q = done(); assertTrue("two corners went", q[2] < quad[2] - .005f && q[4] < quad[4] - .005f); assertEquals(quad[0], q[0], .0005f); assertEquals(quad[6], q[6], .0005f); assertTrue("still free", lit183("crop_free")); tap2("undo")
            tap("crop_ratio"); assertTrue(lit183("crop_ratio") && !lit183("crop_free")); val shape = shape(done()); drag("side_1", -26 * u, 0f) { shot("f3_ratio_side_${e(land)}") }; q = done(); assertTrue("everything smaller", q[0] > quad[0] && q[2] < quad[2] && q[1] > quad[1] && q[5] < quad[5]); assertEquals("the same shape", shape, shape(q), .01f); assertTrue("Ratio stays on", lit183("crop_ratio"))
            drag("corner_2", 14 * u, 14 * u); assertEquals("the same shape", shape, shape(done()), .01f); allFree()
            // to the edge of the photo and held there: more of the photo comes
            tap("crop_free"); val a = mid("corner_1"); val z = mid("corner_0"); val room = view().width - a.x
            drag("corner_1", (if (land) 60 * u else room - 4 * u), -10 * u) { rule.mainClock.advanceTimeBy(2500); rule.waitForIdle(); shot("f4_outwards_${e(land)}") }; q = done(); assertTrue("further than the screen showed: ${q[2]}", q[2] > quad[2] + .03f); allFree(); assertTrue(z.x >= 0)
            cropTool("crop_whole"); Thread.sleep(400); allFree(); q = done(); assertEquals(0f, q[0], 0f); assertEquals(1f, q[4], 0f); shot("f5_whole_${e(land)}"); cropTool("crop_a4"); allFree(); assertTrue("a shape keeps its ratio", lit183("crop_ratio")); shot("f6_a4_${e(land)}")
            tap("crop_more"); wait("crop_tools"); Thread.sleep(500); rule.waitForIdle(); shot("f7_more_${e(land)}"); val panel = box("crop_tools"); for (k in 0..3) assertTrue("corner $k under the panel", !panel.contains(mid("corner_$k"))); allFree()
            tap("crop_zoom"); rule.onNodeWithTag("scan_crop", useUnmergedTree = true).performTouchInput { val m = Offset(width * if (land) .3f else .5f, height * .35f); pinch(m - Offset(20f, 0f), m - Offset(160f, 0f), m + Offset(20f, 0f), m + Offset(160f, 0f)) }; rule.waitForIdle(); shot("f8_zoom_${e(land)}"); tap("crop_hide"); q = done(); assertTrue(q.all { it in 0f..1f })
            tap("crop_cancel"); rule.waitUntil(5_000) { left183 } }
        turn(false)
        // a tiny card in a corner of the photo, and one along its edge
        for ((i, small) in listOf(floatArrayOf(.02f, .02f, .2f, .02f, .2f, .1f, .02f, .1f), floatArrayOf(0f, .9f, 1f, .9f, 1f, 1f, 0f, 1f), floatArrayOf(.7f, .1f, 1f, .1f, 1f, .9f, .7f, .9f)).withIndex()) { crop(small); allFree(); shot("f9_small${i}_$name"); drag("corner_0", 10f, 8f); done() }
    }
    private fun shape(q: FloatArray) = kotlin.math.hypot((q[2] - q[0]) * 1500, (q[3] - q[1]) * 2000) / kotlin.math.hypot((q[6] - q[0]) * 1500, (q[7] - q[1]) * 2000)
    private fun tap2(what: String) { val t = App.str(R.string.undo); check(what == "undo"); rule.onAllNodesWithContentDescription(t, useUnmergedTree = true)[0].performClick(); rule.waitForIdle(); Thread.sleep(300) }
    private fun cropTool(tag: String) { if (!has("crop_tools")) tap("crop_more"); wait("crop_tools"); runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }; tap(tag); Thread.sleep(400); rule.waitForIdle() }

    /** a hundred quick pulls in every direction: always a frame that can be used */
    @Test fun g_cropStress() { crop(); val r = java.util.Random(5); val u = ctx.resources.displayMetrics.density
        repeat(60) { k -> if (k % 7 == 0) tap(if (k % 2 == 0) "crop_ratio" else "crop_free"); val t = if (r.nextBoolean()) "corner_${r.nextInt(4)}" else "side_${r.nextInt(4)}"; if (!has(t)) return@repeat
            val b = mid(t); val v = view(); if (b.x < 2 || b.y < 2 || b.x > v.width - 2 || b.y > v.height - 2) return@repeat
            rule.onNodeWithTag(t, useUnmergedTree = true).performTouchInput { down(center); repeat(4) { moveBy(Offset((r.nextFloat() - .5f) * 120 * u, (r.nextFloat() - .5f) * 120 * u)) } }; if (k % 9 == 0) rule.mainClock.advanceTimeBy(900); rule.onNodeWithTag("scan_crop", useUnmergedTree = true).performTouchInput { if (k % 5 == 0) cancel() else up() }; rule.waitForIdle()
            if (k % 10 == 9) { val q = done(); assertTrue("usable: ${q.toList()}", io.github.karlagathon.signumpdf.scan.CropGeometry.valid(q)); if (k == 29) turn(true); if (k == 49) turn(false) } }
        allFree() }

    /** 1.8.4: photos of every kind and size, opened and left again and again, at once and in the middle of a pull; the frame lies on the same place of the photo, however fine it is shown */
    @Test fun l_photos184() {
        fun photo(w0: Int, h0: Int, turn: Int, png: Boolean = false): File { val b = Bitmap.createBitmap(w0, h0, Bitmap.Config.RGB_565); val c = android.graphics.Canvas(b); c.drawColor(0xFF6B5A48.toInt()); val p = android.graphics.Paint(3).apply { color = android.graphics.Color.WHITE }; c.drawRect(w0 * .2f, h0 * .2f, w0 * .8f, h0 * .8f, p); p.color = android.graphics.Color.BLACK; p.textSize = h0 / 60f; for (k in 0 until 20) c.drawText("Der Mieter zahlt die Miete im Voraus $k", w0 * .23f, h0 * (.25f + k * .025f), p)
            val f = ScanSession.newFile(ctx, "photo"); f.outputStream().use { b.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 90, it) }; b.recycle()
            if (turn != 0) androidx.exifinterface.media.ExifInterface(f).apply { setAttribute(androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, turn.toString()); saveAttributes() }; return f }
        val kinds = listOf(photo(3000, 4000, 0), photo(4000, 3000, 6), photo(4000, 3000, 0), photo(6000, 8000, 0), photo(640, 480, 0), photo(1000, 6000, 0), photo(5000, 900, 0), photo(2400, 2400, 3), photo(2000, 2600, 0, true)); val q = floatArrayOf(.2f, .2f, .8f, .2f, .8f, .8f, .2f, .8f)
        crop(); fun put(f: File) { result = null; left183 = false; show(null) { CropScreen(ScanPage(f, crop = q.copyOf()), onDone = { quad186, _ -> result = quad186 }, onCancel = { left183 = true }) } }
        for (land in listOf(false, true)) { turn(land); for ((i, f) in kinds.withIndex()) { put(f); wait("corner_0"); Thread.sleep(1800); rule.waitForIdle(); allFree(); if (i != 4) shot("l_photo${i}_${e(land)}")
            drag("corner_0", 24f, 24f) { assertTrue(has("crop_loupe")) }; tap2("undo"); done().forEachIndexed { k, v -> assertEquals("photo $i", q[k], v, .0005f) } } }
        turn(false); for (k in 0 until 40) { put(kinds[k % kinds.size]); if (k % 3 == 0 && has("corner_2")) runCatching { rule.onNodeWithTag("corner_2", useUnmergedTree = true).performTouchInput { down(center); moveBy(Offset(-40f, -40f)) } }; if (k % 8 == 5) Thread.sleep(900) }
        rest(); say("crop 9 kinds of photos, 40 times in a row: ${memory()}"); put(kinds[0]); wait("corner_0"); allFree() }
    /** 1.8.4: the row is larger, in one line, and nothing touches */
    @Test fun m_row184() { crop(); for (land in listOf(false, true)) { turn(land); val u = ctx.resources.displayMetrics.density; val row = listOf("crop_find", "crop_ratio", "crop_free", "crop_more", "crop_apply"); for (t in row) { inside(t); assertTrue("$t can be hit: ${box(t)}", box(t).width >= 48 * u && box(t).height >= 47 * u) }
        for (i in row.indices) for (k in i + 1 until row.size) assertTrue("${row[i]} lies on ${row[k]}", !box(row[i]).deflate(1f).overlaps(box(row[k]).deflate(1f))); tap("crop_ratio"); shot("m_row_${e(land)}"); tap("crop_more"); wait("crop_tools"); Thread.sleep(500); allFree(); for (t in listOf("crop_whole", "crop_a4", "crop_card", "crop_square")) inside(t); shot("m_more_${e(land)}"); tap("crop_hide"); tap("crop_free") }; turn(false) }

    /** Page and Arrange have the same names everywhere, and lead where they say */
    @Test fun h_names() {
        val id = open3("Namen"); val page = App.str(R.string.w160_page); val arrange = App.str(R.string.v183_arrange)
        tap(dots); wait("doc180"); rule.bring("one159_goto"); assertTrue(word("one159_goto").contains(page)); assertTrue(word("one159_pages").contains(arrange)); shot("h0_document_$name"); tap("one159_pages"); rule.waitUntil(10_000) { App.top is Screen.Pages }; Thread.sleep(1200); shot("h1_arrange_$name"); back()
        ui { App.go(Screen.Reader(id)) }; waitDots(); Thread.sleep(800); tap(dots); wait("doc180"); rule.bring("sr_opt_goto"); assertTrue(word("sr_opt_goto").contains(page)); assertTrue(word("sr_opt_pages").contains(arrange)); shot("h2_reading_$name"); back(); back()
        rule.waitUntil(8_000) { App.top is Screen.Workspace }; ui { App.go(Screen.SmartRead(id)) }; wait("sr_menu_handle"); tap("sr_menu_handle"); wait("doc180"); rule.bring("sr_opt_goto"); assertTrue(word("sr_opt_goto").contains(page)); assertTrue(word("sr_opt_pages").contains(arrange)); shot("h3_smart_$name"); back()
    }
    private fun word(tag: String): String { val n = nodes(tag).first(); return rule.runOnIdle { textOf(n) }.trim() }
    private fun textOf(x: androidx.compose.ui.semantics.SemanticsNode): String = x.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty() + " " + x.children.joinToString(" ") { textOf(it) }

    /** the words under the scan: below a low page, over the edge of one that fills the room, and Done goes by itself */
    @Test fun i_polish() {
        for (land in listOf(false, true)) { turn(land); for ((i, ratio) in listOf(1.6f, .707f, .3f).withIndex()) { val working = androidx.compose.runtime.mutableStateOf(true)
            show(null) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().padding(vertical = 60.dp)) { androidx.compose.foundation.Canvas(androidx.compose.ui.Modifier.fillMaxSize().padding(8.dp)) { val h2 = minOf(size.height, size.width / ratio); drawRect(androidx.compose.ui.graphics.Color.White, Offset((size.width - h2 * ratio) / 2, (size.height - h2) / 2), androidx.compose.ui.geometry.Size(h2 * ratio, h2)) }
                Polish183(working.value, "a", ratio, true) } }
            rule.mainClock.advanceTimeBy(400); wait("scan160_wait"); inside("scan160_wait"); shot("i${i}_polish_${e(land)}"); rule.mainClock.autoAdvance = false; try { instr.runOnMainSync { working.value = false }; repeat(20) { rule.mainClock.advanceTimeByFrame(); Thread.sleep(16) }; assertTrue("Done is shown", has("scan183_done")); raw("i${i}_done_${e(land)}") } finally { rule.mainClock.autoAdvance = true }
            rule.mainClock.advanceTimeBy(2000); gone("scan183_done") } }
        turn(false)
    }

    /** opening, saving and the names in all 18 languages, on every kind of screen */
    private fun languages(what: String) {
        val b = Bitmap.createBitmap(420, 594, Bitmap.Config.ARGB_8888).also { it.eraseColor(0xFF2F6A8F.toInt()) }; val long = "Mietvertrag mit einem sehr langen Namen und Anlagen 2026 bis 2027 unterschrieben"
        for (land in listOf(false, true)) { turn(land); for (l in listOf(null, "de", "bs", "hr", "sr-Cyrl", "ar", "bg", "da", "es", "fi", "fr", "it", "pl", "ro", "ru", "sl", "sv", "tr")) { val e = "${l ?: "en"}_$what" + if (land) "_land" else ""; val pic = l == null || l in listOf("de", "bs", "ru", "ar")
            show(l) { io.github.karlagathon.signumpdf.ui.read.Preparing154(long, 124, 200, 75, false, 0f, b) {} }; wait("sr_ring154"); for (t in listOf("sr_ring154", "sr_cancel154")) inside(t); assertTrue("$e the page lies on Cancel", !box("sr_ring154").deflate(1f).overlaps(box("sr_cancel154").deflate(1f))); if (pic) shot("j0_opening_$e")
            show(l) { val p = androidx.compose.runtime.remember { io.github.karlagathon.signumpdf.data.Progress183(io.github.karlagathon.signumpdf.data.Kind183.SAVE).apply { reach(.62f) } }; io.github.karlagathon.signumpdf.ui.components.Wait183(p, androidx.compose.ui.res.stringResource(R.string.saving), null, null, null) {} }
            rule.mainClock.advanceTimeBy(800); wait("save183"); Thread.sleep(300); val v = nodes("save183").first(); assertTrue("$e saving is cut", v.boundsInWindow.height >= v.size.height - 2 && v.boundsInWindow.width >= v.size.width - 2); assertTrue("$e Cancel is there", box("busy_cancel151").height > 40); if (pic) shot("j1_saving_$e") } }
        show(null) {}; turn(false)
    }
    @Test fun j_languages() = languages(name)
    private fun shell(c: String) { instr.uiAutomation.executeShellCommand(c).use { java.io.FileInputStream(it.fileDescriptor).readBytes() } }
    /** a small phone, one with a very fine screen, one with large letters, and a folded one that is nearly square */
    @Test fun k_density() {
        val font = ctx.resources.configuration.fontScale
        try { for ((n, size, dpi, letters) in listOf(listOf("small", "720x1280", "320", "1.0"), listOf("fine", "1440x3088", "560", "1.0"), listOf("letters", "1080x2400", "480", "1.5"), listOf("square", "1812x2176", "420", "1.0"))) { shell("wm size $size"); shell("wm density $dpi"); shell("settings put system font_scale $letters"); Thread.sleep(4000); languages(n); crop(); allFree(); shot("k_crop_$n"); tap("crop_more"); wait("crop_tools"); for (t in listOf("crop_whole", "crop_a4", "crop_hide", "crop_ratio", "crop_free", "crop_apply", "crop_top")) inside(t); Thread.sleep(400); allFree(); shot("k_crop_more_$n"); closeAll() }
        } finally { shell("settings put system font_scale $font"); shell("wm size reset"); shell("wm density reset"); Thread.sleep(3000) }
    }
}
private val KEYS = listOf("insert180", "doc180", "view182")
