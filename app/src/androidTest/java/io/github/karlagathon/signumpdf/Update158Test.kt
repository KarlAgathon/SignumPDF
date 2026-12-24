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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File

/** 1.5.8: a phone lying down, the sort bar, "What are you scanning?", the clean camera and the scanner settings — real touches, made-up files. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Update158Test {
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
    private fun files() {
        val names = listOf("Contract of employment", "December invoice", "Letter to the city", "Travel costs", "Insurance", "Lease of the flat", "Application", "School report", "Car papers", "Power bill", "Recipe book", "Guarantee")
        names.forEachIndexed { i, n -> val f = File(folder, "$n.pdf"); PdfTools.textToPdf(n + "\n" + "Some lines of text for the first page. ".repeat(20 + i * 30), f); f.setLastModified(System.currentTimeMillis() - i * 86_400_000L * 3) }
        ui { names.take(5).forEach { n -> val p = File(folder, "$n.pdf").absolutePath; if (p !in Prefs.favorites) Prefs.toggleFavorite(p) } }
    }
    @org.junit.After fun thread() { android.util.Log.i("SIGNUMTEST", "test thread id=" + Thread.currentThread().id) }
    @org.junit.After fun clean() { runCatching { ui { folder.listFiles().orEmpty().forEach { if (it.absolutePath in Prefs.favorites) Prefs.toggleFavorite(it.absolutePath) }; Prefs.carefulCard158 = false }; folder.deleteRecursively() } }
    private fun all(tag: String) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
    /** nothing is cut: what is drawn is as big as what was measured */
    private fun whole(tag: String) = all(tag).forEach { n -> val b = n.boundsInWindow; assertTrue("$tag is cut: $b of ${n.size}", b.width >= n.size.width - 2 && b.height >= n.size.height - 2) }
    private fun rows(): List<androidx.compose.ui.semantics.SemanticsNode> { val end = box("nav_home").top; return all("files_row158").filter { val b = it.boundsInWindow; b.height >= it.size.height - 2 && b.bottom <= end + 1 } }
    private fun ways() = listOf(false, true)
    private fun e(land: Boolean) = name + if (land) "_land" else ""

    @Test fun a_menusLyingDown() {
        files()
        for (land in ways()) {
            ui { App.home() }; turn(land); tap("nav_home"); val e = e(land); val low = land && name != "tab"
            for (t in listOf("home_open", "home_scan", "home_sign", "home_print", "nav_home", "nav_tools", "nav_files", "nav_settings")) whole(t)
            shot("300_home_$e")
            if (low) assertTrue("favourites are seen without scrolling", box("home_fav_0").bottom <= box("nav_home").top + 1)
            tap("nav_tools"); rule.waitForIdle(); shot("301_tools_$e")
            if (low) { val g = (1..12).map { "tools_category_$it" }.filter { has(it) }; assertEquals(6, g.size); g.forEach { whole(it); assertTrue("$it above the menu", box(it).bottom <= box("nav_home").top + 1) } }
            val v = view()
            tap("nav_files"); wait("files_row158"); shot("302_files_$e")
            for (t in listOf("files_select", "files_new158", "files_sort", "files_sources158")) whole(t)
            if (low) {
                assertTrue("documents are seen: ${rows().size}", rows().size >= 3); assertTrue(has("files_tab_device"))
                finger(Offset(v.width * .5f, v.height * .72f), Offset(v.width * .5f, v.height * .42f)); rule.waitForIdle(); Thread.sleep(500)
                assertTrue("the tabs make room while scrolling", !has("files_tab_device")); shot("303_files_down_$e")
                repeat(3) { finger(Offset(v.width * .5f, v.height * .35f), Offset(v.width * .5f, v.height * .75f)) }; Thread.sleep(500); assertTrue("the tabs are back", has("files_tab_device"))
            }
            tap("files_select"); shot("304_files_mark_$e"); rule.onAllNodesWithTag("files_row158", useUnmergedTree = true)[0].performClick(); shot("305_files_marked_$e"); back()
            for (t in listOf("folders", "favorites", "trash")) { tap("files_tab_$t"); shot("306_files_${t}_$e") }
            tap("files_tab_device"); tap("nav_home")
            for ((k, s) in listOf("settings" to Screen.Settings, "convert" to Screen.Convert, "signatures" to Screen.Signatures, "profile" to Screen.Profile, "create" to Screen.Create, "mydata" to Screen.MyData)) {
                ui { App.go(s) }; Thread.sleep(500); shot("307_${k}_$e")
                finger(Offset(v.width * .5f, v.height * .8f), Offset(v.width * .5f, v.height * .25f)); shot("308_${k}_down_$e"); ui { App.back() } }
        }
    }

    @Test fun b_sortBar() {
        files()
        // semantics are read on the main thread: read from the test thread they can collide with a frame being drawn
        fun names(): List<String> { val rows = rule.onAllNodesWithTag("files_row158", useUnmergedTree = true).fetchSemanticsNodes(); return rule.runOnIdle { rows.sortedBy { it.boundsInWindow.top }.map { n -> n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.firstOrNull()?.text
            ?: n.children.flatMap { c -> listOf(c) + c.children }.firstNotNullOfOrNull { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.firstOrNull()?.text }.orEmpty() } } }
        for (land in ways()) {
            ui { App.home() }; turn(land); val e = e(land); tap("nav_files"); wait("files_row158")
            tap("files_sort"); wait("sort_bar158"); assertTrue(!has("files_tab_device")); assertTrue("the list stays in view", rows().size >= 2); shot("310_sort_$e")
            tap("sb_sort"); shot("311_sort_order_$e"); tap("sb_sort_name"); rule.waitForIdle(); val n = names(); assertEquals("by name", "Application", n.first()); shot("312_by_name_$e")
            tap("sb_sort_name"); assertTrue("turned round", names().first() > "S"); tap("sb_back"); wait("sb_reset"); whole("sb_reset"); whole("sb_close"); assertTrue(!has("sort_dot158") || land); shot("313_chosen_$e")
            tap("sb_kind"); shot("314_kinds_$e"); tap("sb_kind_all"); tap("sb_back"); tap("sb_when"); tap("sb_when_7"); Thread.sleep(300); assertEquals(3, all("files_row158").size); shot("315_when_$e"); tap("sb_back")
            tap("sb_from"); shot("316_from_$e"); back(); assertTrue(has("sb_close")); tap("sb_close"); wait("files_tab_device"); wait("sort_dot158"); shot("317_dot_$e")
            tap("files_sort"); tap("sb_reset"); tap("sb_close"); assertTrue(!has("sort_dot158")); assertTrue(names().first().startsWith("Contract"))
            tap("nav_home")
        }
    }

    @Test fun c_scannerSettings() {
        for (land in ways()) {
            ui { App.home(); App.go(Screen.Settings) }; turn(land); val e = e(land)
            tap("settings_section_${R.string.nav_scan}"); wait("scan_page_card"); shot("320_scan_settings_$e")
            for (p in listOf("card", "book", "document", "shake", "sound")) {
                tap("scan_page_$p"); assertTrue(!has("scan_page_card")); shot("321_${p}_$e")
                if (p == "card") { tap("way_fast158"); assertTrue(!Prefs.carefulCard158); shot("322_fast_$e"); tap("way_careful158"); assertTrue(Prefs.carefulCard158)
                    // written down, so it is still there after the app was closed; and a new read gives the same
                    ui { Prefs.init(ctx) }; assertTrue("remembered", Prefs.carefulCard158); shot("323_careful_$e"); ui { Prefs.carefulCard158 = false } }
                back(); wait("scan_page_card")
            }
            back(); wait("settings_section_${R.string.nav_scan}"); ui { App.back() }
        }
    }

    @Test fun d_whatAreYouScanning() {
        runCatching { instr.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.CAMERA) }
        for (land in ways()) {
            ui { io.github.karlagathon.signumpdf.scan.ScanSession.clear(ctx); Prefs.lastKind158 = "DOCUMENT"; App.home(); App.go(Screen.Scan) }; turn(land); val e = e(land)
            wait("kinds158"); val seen = mutableSetOf<String>(); val v = view()
            for (k in 0 until 7) {
                whole("kinds_scan158"); whole("kinds_close158"); whole("kind_now158"); shot("330_kind_${k}_$e")
                val now = all("kind_now158").first(); seen += rule.runOnIdle { now.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription).toString() }
                if (has("kind_way158")) { tap("kind_way158"); wait("card_way158"); shot("331_way_$e"); tap("way_careful158"); back(); assertTrue(Prefs.carefulCard158); ui { Prefs.carefulCard158 = false } }
                val b = box("kind_now158"); finger(Offset(b.right - 20, b.center.y), Offset(b.left + 30, b.center.y)); Thread.sleep(500); rule.waitForIdle()
            }
            assertEquals("every kind comes by swiping: $seen", 7, seen.size)
            // round once: the document is in the middle again; the next one is the ID card
            val b = box("kind_now158"); finger(Offset(b.right - 20, b.center.y), Offset(b.left + 30, b.center.y)); Thread.sleep(400); wait("kind_way158")
            tap("kinds_scan158"); assertEquals("CARD", Prefs.lastKind158); Thread.sleep(6000); rule.waitForIdle(); shot("332_camera_card_$e")
            if (has("cameraScan")) {
                for (t in listOf("cam_close158", "cam_auto", "cam_flash158", "shutter", "cam_gallery150")) whole(t)
                tap("cam_auto"); Thread.sleep(300); shot("333_camera_hand_$e"); tap("cam_auto")
                tap("cam_title150"); wait("kinds158"); shot("334_change_$e"); tap("kinds_close158"); wait("cameraScan"); Thread.sleep(1500); tap("cam_title150"); wait("kinds158")
                val d = box("kind_now158"); finger(Offset(d.left + 30, d.center.y), Offset(d.right - 20, d.center.y)); Thread.sleep(400); tap("kinds_scan158"); Thread.sleep(4000); shot("335_camera_doc_$e")
                tap("cam_close158")
            } else android.util.Log.i("S154", "no camera here")
            ui { App.home(); io.github.karlagathon.signumpdf.scan.ScanSession.clear(ctx) }
        }
        // held down: the camera at once
        turn(false); wait("home_scan"); val s = box("home_scan"); ui { App.scanDirect158 = false }
        finger(s.center, hold = 900); Thread.sleep(1500); assertTrue("no choice in between", App.top is Screen.Scan && !has("kinds158")); shot("336_direct_$name"); ui { App.home() }
        assertTrue(v0(s))
    }

    /** by hand, really taken with the camera of the emulator: pages stay in the camera, Done leads to the preview, the next page is chosen again */
    @Test fun e_takePictures() {
        runCatching { instr.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.CAMERA) }
        val auto = Prefs.scanAutoCapture
        try {
            fun taken() = io.github.karlagathon.signumpdf.scan.ScanSession.load(ctx).size
            fun take(want: Int) { rule.waitUntil(30_000) { has("shutter") }
                // the camera of the emulator needs a while: the button is only alive once it is there
                rule.waitUntil(60_000) { val s = all("shutter").firstOrNull(); s != null && rule.runOnUiThread { !s.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled) } }; Thread.sleep(1500); tap("shutter"); Thread.sleep(1500); raw("339_after_shot_$want")
                val end = android.os.SystemClock.uptimeMillis() + 180_000; while (taken() < want && android.os.SystemClock.uptimeMillis() < end) { rule.mainClock.advanceTimeBy(100); rule.waitForIdle(); Thread.sleep(300) }
                if (taken() != want) raw("FAIL_taken_$want"); assertEquals("pages taken", want, taken()) }
            ui { io.github.karlagathon.signumpdf.scan.ScanSession.clear(ctx); Prefs.scanAutoCapture = false; Prefs.lastKind158 = "DOCUMENT"; App.home(); App.go(Screen.Scan) }
            wait("kinds158"); tap("kind_now158"); wait("cameraScan"); take(1); assertTrue("the camera stays", has("cameraScan")); whole("cam_pages"); shot("340_one_$name"); take(2); shot("341_two_$name")
            tap("cam_pages"); rule.waitUntil(30_000) { !has("cameraScan") }; Thread.sleep(3000); shot("342_preview_$name")
            turn(true); Thread.sleep(2500); for (b in listOf("scan_review_share", "scan_finish", "scan_continue")) whole(b); shot("342_preview_${name}_land"); tap("scan149_tool_filter"); shot("342_filter_${name}_land"); turn(false)
            ui { App.home(); io.github.karlagathon.signumpdf.scan.ScanSession.clear(ctx); Prefs.lastKind158 = "BOOK"; App.go(Screen.Scan) }
            wait("kinds158"); tap("kinds_scan158"); take(2); shot("343_book_$name"); tap("cam_pages"); Thread.sleep(3000); shot("344_book_preview_$name")
            ui { App.home(); io.github.karlagathon.signumpdf.scan.ScanSession.clear(ctx); Prefs.lastKind158 = "WHITEBOARD"; App.go(Screen.Scan) }
            wait("kinds158"); tap("kinds_scan158"); take(1); tap("cam_close158"); Thread.sleep(2500); shot("345_board_$name")
            // both ways of the card open, wait and close without trouble
            for (careful in listOf(true, false)) { ui { App.home(); io.github.karlagathon.signumpdf.scan.ScanSession.clear(ctx); Prefs.scanAutoCapture = true; Prefs.carefulCard158 = careful; Prefs.lastKind158 = "CARD"; App.go(Screen.Scan) }
                wait("kinds158"); tap("kinds_scan158"); wait("cameraScan"); Thread.sleep(12_000); rule.waitForIdle(); shot("346_card_${careful}_$name") }
        } finally { ui { Prefs.scanAutoCapture = auto; Prefs.carefulCard158 = false; App.home(); io.github.karlagathon.signumpdf.scan.ScanSession.clear(ctx) } }
    }

    /** the new words in the language of the app (set from outside) */
    @Test fun f_words() {
        files(); runCatching { instr.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.CAMERA) }
        val l = App.activity!!.resources.configuration.locales[0].language
        ui { Prefs.lastKind158 = "CARD"; App.home() }; turn(true); tap("nav_files"); wait("files_row158"); tap("files_sort"); shot("350_${l}_files_land"); tap("sb_close"); turn(false)
        tap("files_sort"); shot("351_${l}_files"); tap("sb_close"); tap("nav_home")
        ui { App.go(Screen.Settings) }; tap("settings_section_${R.string.nav_scan}"); wait("scan_page_card"); shot("352_${l}_settings"); tap("scan_page_card"); shot("353_${l}_way"); ui { App.home(); App.go(Screen.Scan) }
        wait("kinds158"); shot("354_${l}_kinds"); tap("kinds_scan158"); wait("cameraScan"); Thread.sleep(4000); whole("cam_auto"); whole("cam_flash158"); shot("355_${l}_camera"); ui { App.home() }
    }
    // ------------------------------------------------ 1.5.8, found by the owner on 23.12.2026
    private fun state(id: String) = io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)!!
    private fun sheet() = rule.onNode(androidx.compose.ui.test.hasContentDescription("Page 1"))
    private fun pt(): Float = sheet().fetchSemanticsNode().size.width / 595.28f
    private fun bullets(): File {
        val f = File(ctx.cacheDir, "bullets158.pdf")
        com.tom_roush.pdfbox.pdmodel.PDDocument().use { d ->
            val p = com.tom_roush.pdfbox.pdmodel.PDPage(com.tom_roush.pdfbox.pdmodel.common.PDRectangle.A4); d.addPage(p)
            val font = io.github.karlagathon.signumpdf.pdf.PdfEngine.loadFont(d); val bold = io.github.karlagathon.signumpdf.pdf.PdfEngine.loadFont(d, true)
            com.tom_roush.pdfbox.pdmodel.PDPageContentStream(d, p).use { cs ->
                fun put(x: Float, y: Float, s: String, b: Boolean = false) { cs.beginText(); cs.setFont(if (b) bold else font, 14f); cs.newLineAtOffset(x, y); cs.showText(s); cs.endText() }
                put(60f, 700f, "Keep this heading"); put(60f, 640f, "The device can be used with these sources:")
                put(60f, 615f, "\u2022", true); put(82f, 615f, "Mains power"); put(60f, 590f, "\u2022", true); put(82f, 590f, "External battery")
            }
            d.save(f)
        }
        return f
    }

    /** text is moved, a drag is cut off, editing ends: the page can be zoomed and marked afterwards, and the bullet went along */
    @Test fun g_zoomAndMarkAfterMovingText() {
        var id = ""
        ui { App.openFile(bullets(), "Bullets.pdf") { s -> id = s.id; App.go(Screen.Workspace(s.id, io.github.karlagathon.signumpdf.ui.WsMode.VIEW)) } }
        rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle()
        val st = state(id); tap("viewer_restore_controls"); tap("one159_edit"); rule.waitUntil(15_000) { st.editing153 }
        val session = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!
        val sc = io.github.karlagathon.signumpdf.pdf.PdfEngine.scanPage(session.current.rev, 0)
        val all = sc.chars.joinToString("") { it.text }; val from = all.indexOf("\u2022"); assertTrue(all, from > 0)
        ui { st.scans[st.scanKey(0)] = sc; st.textSel = io.github.karlagathon.signumpdf.ui.workspace.TextSel(0, from, all.indexOf("power") + 4) }
        tap("tool153_move")
        rule.waitUntil(30_000) { session.current.overlays.isNotEmpty() }; shot("360_lifted")
        val o = session.current.overlays.first(); assertTrue(o.text, o.text.startsWith("\u2022") && o.text.endsWith("Mains power"))
        val moved = session.current.rev
        // not chosen, then dragged with one finger: choosing it cuts the touch off
        ui { st.selected = null; st.dock144 = null; st.group161 = null }
        val k = pt(); fun at(x: Float, y: Float) = Offset(x * k, y * k)
        sheet().performTouchInput { down(at(o.cx, o.cy)); for (i in 1..10) { moveBy(Offset(0f, 14f)); advanceEventTime(16) }; up() }
        rule.waitForIdle(); Thread.sleep(500); shot("361_dragged")
        assertTrue("a touch that is over still blocks the page", !st.objectGesture)
        assertEquals("nothing half moved stays", null, st.live)
        tap("editing_done151"); Thread.sleep(800); shot("362_clean_page")
        val z = st.zoom; val c = at(300f, 420f)
        sheet().performTouchInput { pinch(c - Offset(60f, 0f), c - Offset(220f, 0f), c + Offset(60f, 0f), c + Offset(220f, 0f), 400) }
        rule.waitForIdle(); Thread.sleep(700); shot("363_zoomed"); assertTrue("the page can be zoomed: $z -> ${st.zoom}", st.zoom > z * 1.3f)
        ui { st.zoom = 1f }; Thread.sleep(700)
        val kk = pt(); sheet().performTouchInput { down(Offset(110f * kk, (842f - 704f) * kk)) }; rule.mainClock.advanceTimeBy(1200); Thread.sleep(1200); sheet().performTouchInput { up() }
        rule.waitForIdle(); Thread.sleep(900); shot("364_marked"); assertTrue("text can be chosen again", st.textSel != null)
        val left = io.github.karlagathon.signumpdf.pdf.PdfEngine.scanPage(moved, 0).chars.joinToString("") { it.text }
        assertEquals("only the other bullet stays: $left", 1, left.count { it == '\u2022' }); assertTrue(left, "heading" in left && "battery" in left && "Mains" !in left)
    }

    private fun v0(r: androidx.compose.ui.geometry.Rect) = r.width > 0
}
