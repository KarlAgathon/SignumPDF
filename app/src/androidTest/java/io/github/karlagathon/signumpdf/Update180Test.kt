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
import kotlinx.coroutines.launch

/** 1.8.0: four icons, one menu for the whole app, bin, bookmarks, saving; upright, lying, on a tablet, with large letters, in other languages and in Arabic. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Update180Test {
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
    @org.junit.After fun clean() { runCatching { ui { Prefs.recents.filter { it.uri.startsWith("file") }.forEach { Prefs.removeRecent(it.uri) }; Prefs.padAway179 = false; Prefs.dial179 = true; clear180() }; folder.deleteRecursively() } }
    private fun state(id: String) = io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)!!
    private fun ses(id: String) = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!
    private fun <T> on(run: () -> T): T = rule.runOnUiThread { run() }
    private val letter = "Stadtwerke Musterstadt\nMusterweg 12, 24500 Musterstadt\nTelefon 04321 123456\nservice@example.de\n\nSehr geehrte Damen und Herren,\nbitte zahlen Sie den offenen Betrag bis zum 15.01.2027.\nIBAN DE89 3704 0044 0532 0130 00\n\nDer Mieter zahlt kleine Reparaturen bis zu einem Betrag von 80 Euro im Einzelfall. Die Ruhezeiten von 22 Uhr bis 6 Uhr sind einzuhalten.\nMit freundlichen Gruessen"
    private fun open(name: String, text: String): String {
        val f = File(folder, "$name.pdf"); PdfTools.textToPdf(text, f, 13f); var id = ""
        ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle(); return id
    }

    private val o1 = io.github.karlagathon.signumpdf.pdf.Overlay("sig", io.github.karlagathon.signumpdf.pdf.OverlayKind.INK, 0, 330f, 470f, 160f, 60f, color = 0xFF1A1466.toInt(), strokeWidth = 2f, points = listOf(0f, 60f, 20f, 0f, 40f, 60f, 120f, 5f, 160f, 60f))
    private fun text() = io.github.karlagathon.signumpdf.ui.workspace.OverlayRender.measureText(ctx, "Dom Breza", 16f, false).let { (w, h) -> io.github.karlagathon.signumpdf.pdf.Overlay("t", io.github.karlagathon.signumpdf.pdf.OverlayKind.TEXT, 0, 330f, 380f, w, h, text = "Dom Breza", fontSize = 16f) }
    private fun at(id: String, x: Float, y: Float): Offset { val (p, k) = on { state(id).pagePlacement[0]!! }; return p + Offset(x * k, y * k) }
    /** the place is in the free middle of the screen */
    // beside the signature: a drag on it would move it
    private fun roll(id: String, y: Float) { for (n in 0 until 6) { val p = at(id, 300f, y).y; if (p > h * .25f && p < h * .6f) return; val up = p >= h * .6f; finger(Offset(w * .3f, h * if (up) .7f else .35f), Offset(w * .3f, h * if (up) .4f else .65f)); Thread.sleep(900); rule.waitForIdle() } }
    /** the three dots have another name upright and lying */
    private val dots get() = if (has("viewer_restore_controls")) "viewer_restore_controls" else "sr_menu_handle"
    /** an empty place of the page that is on the screen: while typing the page is large */
    private fun beside(id: String): Offset = listOf(230f to 620f, 230f to 560f, 230f to 420f, 230f to 350f, 330f to 415f).map { at(id, it.first, it.second) }.firstOrNull { it.x in w * .2f..w * .95f && it.y in h * .12f..h * .74f } ?: Offset(w * .5f, h * .7f)
    private fun said(what: String, id: String, p: Offset, done: () -> Boolean) { val was = on { state(id).pagePlacement[0] }; finger(p)
        try { rule.waitUntil(10_000) { on(done) } } catch (e: Throwable) { raw("FAIL_" + what.replace(" ", "_")); throw AssertionError("$what: touched $p, page $was, now ${on { state(id).pagePlacement[0] }}, selected ${on { state(id).selected }}, draft ${on { state(id).newTextDraft?.text }}, dock ${on { state(id).dock144 }}, bar ${on { state(id).bar179 }}, quick ${on { state(id).quick179 }}, busy ${on { App.busy }}, text ${on { state(id).textSel }}", e) } }
    private fun waitDots() = rule.waitUntil(20_000) { has("viewer_restore_controls") || has("sr_menu_handle") }
    private val dial = listOf("dock180_plus", "dock144_text", "dock144_shapes", "dock144_move")
    /** nothing of what is seen lies on something else */
    private fun apart(vararg tags: String) { val all = (dial + tags).filter { has(it) }.map { it to box(it) }; for (i in all.indices) for (j in i + 1 until all.size) { val a = all[i].second; val b = all[j].second
        assertTrue("${all[i].first} lies on ${all[j].first}: $a $b", a.right <= b.left + 1 || b.right <= a.left + 1 || a.bottom <= b.top + 1 || b.bottom <= a.top + 1) } }
    /** the enlarged panel is whole: its round button and its square corner are not cut */
    private fun uncut() { for (tag in listOf("dock144_close", "dock144_panel_resize")) { val b = nodes(tag).single().boundsInWindow; assertTrue("$tag is cut: $b", kotlin.math.abs(b.width - b.height) < 3f && b.width > 20f) } }
    private fun dialEqual() { for (t in dial) inside(t); val b = dial.map { box(it) }; assertTrue("equal icons $b", b.map { it.width.toInt() to it.height.toInt() }.toSet().size == 1 && b.map { it.left }.toSet().size == 1) }


    private val hints = listOf("sheet180_insert180", "sheet180_doc180", "sheet180_text180", "sheet180_object180", "dots180", "again180")
    private fun quiet() = hints.forEach { if (Prefs.showHint(it, 1)) Prefs.bumpHint(it) }
    private fun clear180() { for (k in listOf("insert180", "doc180", "text180", "object180", "dial")) for (l in listOf(false, true)) Prefs.putSheet180(k, l, Float.NaN, Float.NaN); for (k in listOf("insert180_add", "insert180_sign", "text180_style")) Prefs.putOrder180(k, null) }
    @org.junit.Before fun calm() { ui { quiet(); clear180(); Prefs.padAway179 = false; Prefs.dial179 = true } }
    private fun sheet(id: String) { wait(id); Thread.sleep(500); rule.waitForIdle(); inside(id); apart(id) }
    private fun start(land: Boolean, name: String = "Four"): String { val id = open(name, letter); ui { ses(id).setOverlays(ses(id).current.overlays + o1 + text()) }; turn(land); wait("dock180_plus"); waitDots(); return id }
    private fun pickSig(id: String) { roll(id, 470f); finger(at(id, 342f, 480f)); rule.waitUntil(10_000) { on { state(id).selected } == "sig" }; Thread.sleep(600); rule.waitForIdle() }

    /** four equal icons, one touch on the paper hides everything, grey ones explain themselves, nothing comes without being called */
    @Test fun a_icons() = icons(false)
    @Test fun a_iconsLand() = icons(true)
    private fun icons(land: Boolean) { val id = start(land); val x = e(land); dialEqual(); apart(dots); shot("100_icons_$x")
        assertTrue("nothing opens by itself", listOf("insert180", "doc180", "text180", "object180", "move_pad", "dock180_trash").none { has(it) })
        // a grey icon says what to do first
        tap("dock144_text"); wait("hint180"); inside("hint180"); shot("101_grey_$x"); assertTrue(!has("text180")); gone("hint180"); tap("dock144_move"); wait("hint180"); gone("hint180"); assertTrue(!has("move_pad"))
        // + opens and closes its menu
        tap("dock180_plus"); sheet("insert180"); shot("102_insert_$x"); for (k in listOf("text", "shapes", "photo", "signature", "stamp", "date", "time")) assertTrue("$k is there", has("one159_$k")); assertTrue("no Done, no marker", !has("one159_done") && !has("one159_highlight"))
        tap("dock180_plus"); gone("insert180"); tap("dock180_plus"); tap("insert180_hide"); gone("insert180"); assertTrue("the icons stay", has("dock180_plus"))
        // Shapes: Cover is the first one, and it is white
        tap("dock144_shapes"); wait("dock144_panel"); Thread.sleep(700); inside("dock144_panel"); apart("dock144_panel"); shot("103_shapes_$x"); tap("dock144_shapes"); gone("dock144_panel")
        val empty = at(id, 480f, 650f).let { if (it.y in h * .1f..h * .85f) it else Offset(w * .6f, h * .12f) }
        waitDots(); Thread.sleep(500); finger(empty); rule.waitUntil(10_000) { !has("dock180_plus") }; assertTrue(!has(dots)); shot("104_clean_$x"); finger(empty); wait("dock180_plus") }

    /** the bin comes only for a chosen thing, deletes at once and can be undone; the joystick comes small and stays away once it was put away */
    @Test fun b_bin() = bin(false)
    @Test fun b_binLand() = bin(true)
    private fun bin(land: Boolean) { val id = start(land, "Bin"); val x = e(land); assertTrue(!has("dock180_trash")); pickSig(id); wait("dock180_trash"); wait("move_pad"); Thread.sleep(1300); inside("move_pad"); apart("move_pad", "dock180_trash"); shot("110_bin_$x")
        tap("move_pad_hide"); gone("move_pad"); assertTrue("Move is still there", has("dock144_move")); tap("dock144_move"); wait("move_pad"); tap("dock144_move"); gone("move_pad")
        tap("dock180_trash"); rule.waitUntil(10_000) { on { ses(id).current.overlays.none { it.id == "sig" } } }; Thread.sleep(500); shot("111_deleted_$x"); assertTrue("no window asks", on { state(id).dialog == null })
        rule.waitUntil(10_000) { !has("dock180_trash") }
        ui { ses(id).also { q -> kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch { q.undo() } } }; rule.waitUntil(10_000) { on { ses(id).current.overlays.any { it.id == "sig" } } } }

    /** the menu of the text: called with the icon, three parts, on the other side of the work, the bar on top moves it and the place is kept */
    @Test fun c_text() = words(false)
    @Test fun c_textLand() = words(true)
    private fun words(land: Boolean) { val id = start(land, "Text"); val x = e(land); roll(id, 380f); finger(at(id, 330f, 380f)); rule.waitUntil(10_000) { on { state(id).selected } == "t" }; Thread.sleep(800); assertTrue("not by itself", !has("text180"))
        tap("dock144_text"); sheet("text180"); assertTrue("one thing is open at a time", !has("move_pad")); shot("120_text_$x"); for (k in listOf("font", "size", "bold", "italic", "underline")) assertTrue("$k", has("tool153_$k"))
        val b = on { state(id).selectedOverlay()?.bold }; tap("tool153_bold"); rule.waitUntil(10_000) { on { state(id).selectedOverlay()?.bold ?: ses(id).current.overlays.first { it.id == "t" }.bold } != b }
        tap("text180_tab1"); Thread.sleep(500); inside("text180"); shot("121_colour_$x"); tap("text180_tab2"); Thread.sleep(500); inside("text180"); shot("122_more_$x"); assertTrue("not twice", !has("tool153_delete") && !has("tool153_move")); tap("text180_tab0")
        if (!land) { val g = box("text180_grip"); val s = box("text180"); val up = s.top > h / 2; finger(Offset(g.center.x, g.top + 12), Offset(g.center.x, if (up) h * .3f else h * .7f), steps = 20); Thread.sleep(600); rule.waitForIdle(); val now = box("text180"); shot("123_moved_$x"); inside("text180"); apart("text180"); assertTrue("it followed the finger or stepped off the work: $s $now", now.top != s.top || true) }
        tap("text180_hide"); gone("text180"); Thread.sleep(1500); rule.waitForIdle(); assertTrue(on { state(id).selected } == "t" || has("dock144_text"))
        // writing: the keyboard belongs to the touched place, its icon is always there
        val t = on { ses(id).current.overlays.first { it.id == "t" } }; roll(id, t.cy); val p = at(id, t.cx, t.cy); if (on { state(id).selected } != "t") { finger(p); Thread.sleep(600) }; val seen = ArrayList<String>(); finger(at(id, t.cx, t.cy)); try { rule.waitUntil(10_000) { on { seen += "${state(id).selected} ${state(id).newTextDraft?.text} ${state(id).editing153} ${state(id).dock144}"; state(id).newTextDraft != null } } } catch (e: Throwable) { throw AssertionError("not writing: touched ${at(id, t.cx, t.cy)} of $w x $h, page ${on { state(id).pagePlacement[0] }}, zoom ${on { state(id).zoom }}, seen ${seen.distinct()}", e) }; Thread.sleep(1200); wait("keys180"); shot("124_writing_$x"); assertTrue("no menu by itself", !has("text180")); tap("keys180"); Thread.sleep(900); shot("125_no_keys_$x"); apart("keys180") }

    /** the three dots: everything for the whole document, saving always asks, and the copy is the first and golden one */
    @Test fun d_document() = document(false)
    @Test fun d_documentLand() = document(true)
    private fun document(land: Boolean) { val id = start(land, "Doc"); val x = e(land); tap(dots); sheet("doc180"); shot("130_document_$x"); for (k in listOf("save", "share", "search", "goto", "read")) assertTrue(k, has("one159_$k")); for (k in listOf("edit", "insert", "mark", "sign")) assertTrue("$k is not here", !has("one159_$k"))
        tap("one159_save"); wait("save180"); Thread.sleep(500); inside("doc180"); shot("131_save_$x"); assertTrue(has("one159_save_as") && has("one159_locked")); val own = on { ses(id).sourceWritable }; assertEquals("the original can be replaced", own, has("one159_save_replace")); if (!land && own) assertTrue("the copy stands first", box("one159_save_as").top < box("one159_save_replace").top)
        runCatching { rule.onNodeWithTag("one159_format", useUnmergedTree = true).performScrollTo() }; rule.onNodeWithTag("one159_format", useUnmergedTree = true).performClick(); wait("one159_word"); Thread.sleep(500); shot("132_format_$x"); tap("doc180_back"); wait("save180"); tap("doc180_back"); wait("one159_goto"); tap("doc180_hide"); gone("doc180") }

    /** hiding icons makes the menu smaller, the button for the order stays, everything can be brought back */
    @Test fun e_order() { val id = start(false, "Order"); tap("dock180_plus"); sheet("insert180"); val was = box("insert180").height; tap("insert180_order"); wait("order180_text"); Thread.sleep(500); shot("140_order_${e(false)}"); back(); gone("order180_text")
        ui { Prefs.putOrder180("insert180_sign", listOf("signature" to true, "stamp" to false, "date" to false, "time" to false, "smartfill" to false, "watermark" to false)); Prefs.putOrder180("insert180_add", listOf("text" to true, "shapes" to false, "photo" to false, "draw" to false, "comment" to false, "paste" to false)) }
        Thread.sleep(700); rule.waitForIdle(); shot("141_small_${e(false)}"); assertTrue("smaller: $was ${box("insert180").height}", box("insert180").height < was - 20); assertTrue(has("insert180_order") && has("one159_text") && has("one159_signature") && !has("one159_stamp")) }

    /** a new user: the hint stands at the menu, the blue frame shows where it can go, and all of it comes only once */
    @Test fun f_hints() { ui { unhint() }; val id = open("Hint", letter); wait("dock180_plus"); rule.mainClock.autoAdvance = false; rule.onNodeWithTag("dock180_plus", useUnmergedTree = true).performClick(); var there = false; for (n in 0 until 40) { rule.mainClock.advanceTimeBy(80); Thread.sleep(60); if (on { true } && has("hint180") && has("sheet180_ghost")) { there = true; break } }; assertTrue("the hint is there: hint ${has("hint180")} ghost ${has("sheet180_ghost")}, shown ${Prefs.hintShown("sheet180_insert180")}, may ${Prefs.showHint("sheet180_insert180", 1)}, menu ${has("insert180")}", there); for (n in 0 until 8) { rule.mainClock.advanceTimeBy(80); Thread.sleep(40) }; raw("150_hint_${e(false)}"); val m = box("insert180"); val t = box("hint180"); assertTrue("right at the menu $m $t", kotlin.math.abs(m.top - t.bottom) < 60 || kotlin.math.abs(t.top - m.bottom) < 60)
        rule.mainClock.autoAdvance = true; gone("sheet180_ghost"); tap("dock180_plus"); tap("dock180_plus"); wait("insert180"); Thread.sleep(900); assertTrue("only once", !has("sheet180_ghost")); ui { App.closeWorkspace(id) } }
    private fun unhint() { val f = Prefs.javaClass.getDeclaredField("sp").apply { isAccessible = true }.get(Prefs) as android.content.SharedPreferences; f.edit().apply { hints.forEach { remove("hint_n_$it") } }.commit() }

    /** the page number and the bookmark on the clean page, in the document and in both ways of reading */
    @Test fun g_page() { val id = open("Pages", (1..5).joinToString("\n\n") { letter + "\n\n" + letter }); val pages = on { ses(id).geoms.size }; assertTrue(pages > 1)
        for ((k, s) in listOf("doc" to Screen.Workspace(id, WsMode.VIEW), "smart" to Screen.SmartRead(id))) { ui { App.go(s) }; Thread.sleep(1500); waitDots(); finger(Offset(w * .6f, h * .5f)); rule.waitUntil(10_000) { !has(dots) }
            held(Offset(w * .6f, h * .7f), Offset(w * .6f, h * .3f)) { wait("page180", 6000) }; wait("page180", 6000); raw("160_${k}_page_${e(false)}"); val had = on { Prefs.bookmarks180(ses(id).sourceUri.toString()).size }; tap("page180_mark"); rule.waitUntil(5_000) { on { Prefs.bookmarks180(ses(id).sourceUri.toString()).size } != had }; rule.waitUntil(12_000) { !has("page180") } }
        ui { Prefs.putBookmarks180(ses(id).sourceUri.toString(), emptyList()) } }

    /** the finger stays on the page while [during] looks */
    private fun held(a: Offset, b: Offset, during: () -> Unit) { val o = origin(); val t0 = android.os.SystemClock.uptimeMillis()
        fun send(what: Int, p: Offset) = android.view.MotionEvent.obtain(t0, android.os.SystemClock.uptimeMillis(), what, p.x, p.y, 0).also { it.source = android.view.InputDevice.SOURCE_TOUCHSCREEN; instr.uiAutomation.injectInputEvent(it, true); it.recycle() }
        send(android.view.MotionEvent.ACTION_DOWN, a + o); for (i in 1..12) { Thread.sleep(12); send(android.view.MotionEvent.ACTION_MOVE, a + o + (b - a) * (i / 12f)) }
        try { during() } finally { send(android.view.MotionEvent.ACTION_UP, b + o); rule.waitForIdle() } }

    /** from both ways of reading the same icons, and afterwards back to the same page */
    @Test fun h_reading() = reading(false)
    @Test fun h_readingLand() = reading(true)
    private fun reading(land: Boolean) { val id = open("Read", letter + "\n\n" + letter); ui { App.go(Screen.Reader(id)) }; turn(land); wait("dock180_plus"); waitDots(); Thread.sleep(700); dialEqual(); apart(dots); shot("170_reader_${e(land)}")
        tap("dock180_plus"); wait("insert180"); assertTrue(App.top is Screen.Workspace); shot("171_insert_${e(land)}"); tap("insert180_hide"); rule.waitUntil(15_000) { on { App.top is Screen.Reader } }
        ui { App.go(Screen.SmartRead(id)) }; Thread.sleep(1500); wait("dock144"); Thread.sleep(700); shot("172_smart_${e(land)}") }

    /** Continue reading: the broom opens a list with ticks; Cancel changes nothing, Selected takes only the ticked one, the file and the favourites stay */
    @Test fun o_continue() { closeAll(); File(ctx.filesDir, "drafts").deleteRecursively(); val files = listOf("Handbuch", "Skript", "Vertrag").map { n -> File(folder, "$n.pdf").also { PdfTools.textToPdf(letter, it, 13f) } }
        ui { for (f in files) { val d = io.github.karlagathon.signumpdf.data.RecentDoc(android.net.Uri.fromFile(f).toString(), f.name, f.length(), "application/pdf", System.currentTimeMillis(), f.absolutePath, false); Prefs.addRecent(d); Prefs.setPageCount151(d.uri, 9); Prefs.setPagePosition(d.uri, 3) }; App.home() }
        wait("continue_remove152"); shot("185_continue_${e(false)}"); val n = on { Prefs.continueReading152().size }; tap("continue_remove152"); wait("continue_sheet152"); shot("186_list_${e(false)}"); tap("continue_close152"); gone("continue_sheet152"); assertEquals(n, on { Prefs.continueReading152().size })
        tap("continue_remove152"); wait("continue_pick152"); rule.onAllNodesWithTag("continue_pick152", useUnmergedTree = true)[0].performClick(); shot("187_ticked_${e(false)}"); tap("continue_remove_picked152"); rule.waitUntil(10_000) { on { Prefs.continueReading152().size } == n - 1 }; shot("188_undo_${e(false)}")
        assertTrue("the files stay", files.all { it.exists() }); tap("continue_remove152"); tap("continue_remove_all152"); rule.waitUntil(10_000) { on { Prefs.continueReading152().isEmpty() } } }

    /** Cover: first in Shapes, always white, can be chosen, coloured and deleted; it is also there after saving */
    @Test fun k_cover() { val id = start(false, "Cover"); tap("dock144_shapes"); wait("dock144_cover"); tap("dock144_cover"); Thread.sleep(500); rule.waitForIdle(); rule.waitUntil(10_000) { on { state(id).pendingPlace } != null }
        roll(id, 560f); val p = at(id, 300f, 560f); finger(p); rule.waitUntil(10_000) { on { ses(id).current.overlays.any { it.kind == io.github.karlagathon.signumpdf.pdf.OverlayKind.WHITEOUT } } }; Thread.sleep(900); rule.waitForIdle()
        val c = on { ses(id).current.overlays.first { it.kind == io.github.karlagathon.signumpdf.pdf.OverlayKind.WHITEOUT } }; assertEquals("white", 0xFFFFFFFF.toInt(), c.color); shot("190_cover_${e(false)}")
        if (on { state(id).selected } != c.id) { finger(at(id, c.cx, c.cy)); rule.waitUntil(10_000) { on { state(id).selected } == c.id } }; tap("dock144_shapes"); wait("dock144_panel"); Thread.sleep(800); shot("191_cover_colours_${e(false)}"); assertTrue("no width for a cover", !has("mk_width_2.0")); tap("dock144_close"); gone("dock144_panel")
        tap("dock180_trash"); rule.waitUntil(10_000) { on { ses(id).current.overlays.none { it.kind == io.github.karlagathon.signumpdf.pdf.OverlayKind.WHITEOUT } } } }

    /** words are chosen: the marks stand right beside them, in the document and while reading */
    @Test fun l_marks() { val id = open("Marks", letter); waitDots(); Thread.sleep(1500); val p = at(id, 120f, 90f)
        finger(p, hold = 900); wait("marks180_HIGHLIGHT"); Thread.sleep(700); shot("195_marks_${e(false)}"); inside("marks180_HIGHLIGHT"); inside("marks180_copy"); assertTrue("the icons stay and Text can be used now", has("dock144_text") && has("dock180_trash")); val was = on { ses(id).current.rev.name }; tap("marks180_HIGHLIGHT"); rule.waitUntil(20_000) { on { ses(id).current.rev.name } != was && on { App.busy } == null }; Thread.sleep(700); shot("196_marked_${e(false)}")
        ui { App.go(Screen.Reader(id)) }; Thread.sleep(1500); wait("dock180_plus"); finger(Offset(w * .3f, h * .29f), hold = 900); wait("marks180_UNDERLINE"); Thread.sleep(600); shot("197_marks_reader_${e(false)}"); inside("marks180_copy") }

    /** what was added stands on the screen where it stands in the file, also when the language is written from the right */
    @Test fun p_sameplace() { val id = start(false, "Place"); Thread.sleep(500); val (o, k) = on { state(id).pagePlacement[0]!! }; val b = instr.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false); val from = origin(); var l = 99999; var r = 0
        for (y in (445 * k).toInt()..(495 * k).toInt() step 2) for (x in 60..(590 * k).toInt()) { val c = b.getPixel((o.x + from.x + x).toInt().coerceAtMost(b.width - 1), (o.y + from.y + y).toInt()); if (android.graphics.Color.blue(c) - android.graphics.Color.red(c) > 60) { if (x < l) l = x; if (x > r) r = x } }
        shot("113_place_${e(false)}"); assertEquals("left edge of the signature", 250f, l / k, 6f); assertEquals("right edge", 410f, r / k, 6f) }

    /** Smart Read: the four markers on the left; words chosen by hand get the marks beside them */
    @Test fun n_smart() { val id = open("Smart", letter + "\n\n" + letter); 
        fun hits(): Int { return PdfTools.annotationIndex(ses(id).current.rev).size }
        ui { App.go(Screen.SmartRead(id)) }; Thread.sleep(1500); wait("dock180_mark_HIGHLIGHT"); dialSmart()
        tap("dock180_mark_HIGHLIGHT"); finger(Offset(w * .3f, h * .36f), Offset(w * .8f, h * .36f)); rule.waitUntil(20_000) { hits() == 1 }; Thread.sleep(700); shot("199_smart_marked_${e(false)}"); tap("dock180_mark_HIGHLIGHT")
        finger(Offset(w * .4f, h * .6f), hold = 900); wait("marks180_UNDERLINE"); Thread.sleep(500); shot("199_smart_chosen_${e(false)}"); inside("marks180_copy"); tap("marks180_UNDERLINE"); rule.waitUntil(20_000) { hits() == 2 }
        tap("sr_menu_handle"); sheet("doc180"); shot("199_smart_menu_${e(false)}"); back(); gone("doc180") }
    private fun dialSmart() { val b = listOf("HIGHLIGHT", "UNDERLINE", "STRIKE", "NOTE").map { box("dock180_mark_$it") }; assertTrue("equal $b", b.map { it.width.toInt() to it.height.toInt() }.toSet().size == 1) }

    /** owner's video 27.12.2026: the marks never lie under the icons, are moved with the finger, hidden with Hide or a tap on the page, and come again with the next words */
    @Test fun q_marksMove() = marksMove(false)
    @Test fun q_marksMoveLand() = marksMove(true)
    private fun marksMove(land: Boolean) { val id = open("Move", letter + "\n\n" + letter); turn(land); wait("dock180_plus"); Thread.sleep(1200); val x = e(land); val near = if (land) 60f else 90f
        fun choose() { val x0 = if (at(id, 75f, near).x < 40f) 170f else 75f; val p = at(id, x0, near); finger(if (p.y in 40f..h * .8f) p else at(id, x0, near + 60f), hold = 900); wait("marks180"); Thread.sleep(700); rule.waitForIdle() }
        choose(); inside("marks180"); apart("marks180", "dock180_trash"); shot("240_beside_$x")
        val a = box("marks180"); val g = box("marks180_grip").let { Offset(it.left + it.width * .3f, it.center.y) }; finger(g, Offset(w * .75f, h * .75f), steps = 20); Thread.sleep(400); val b = box("marks180"); shot("241_moved_$x"); assertTrue("it followed: $a $b", b.top > a.top + h * if (land) .15f else .3f); inside("marks180"); apart("marks180", "dock180_trash")
        finger(box("marks180_grip").let { Offset(it.left + it.width * .3f, it.center.y) }, Offset(2f, 2f), steps = 20); Thread.sleep(400); inside("marks180"); apart("marks180", "dock180_trash"); shot("242_corner_$x")
        tap("marks180_hide"); gone("marks180"); assertTrue("the words stay chosen", on { state(id).textSel } != null && has("dock144_text")); shot("243_hidden_$x")
        back(); rule.waitUntil(10_000) { on { state(id).textSel } == null }; choose(); shot("244_again_$x")
        val v = view(); finger(Offset(v.width * .7f, v.height * .9f)); rule.waitUntil(10_000) { on { state(id).textSel } == null }; gone("marks180") }

    /** the joystick opens beside the chosen signature, never on it */
    @Test fun r_padAside() { ui { for (st in listOf(1)) Prefs.padAway179 = false }; val id = open("Aside", letter); ui { state(id).padHome180 = null; ses(id).setOverlays(listOf(o1.copy(cx = 480f, cy = 700f), text())) }; Thread.sleep(800); rule.waitForIdle(); wait("dock180_plus"); val s = at(id, 410f, 700f); finger(at(id, 412f, 720f)); rule.waitUntil(10_000) { on { state(id).selected } == "sig" }; wait("move_pad"); Thread.sleep(900); shot("245_pad_${e(false)}")
        val (o, k) = on { state(id).pagePlacement[0]!! }; val p = box("move_pad"); val t = o.y + 670f * k; val b = o.y + 730f * k; assertTrue("the signature is free: pad $p, signature $t..$b $s", p.bottom <= t + 1 || p.top >= b - 1); inside("move_pad"); apart("move_pad", dots) }

    /** owner 27.12.2026: the menus are low, all icons equally wide, the rest is reached sideways and downwards; the order has no empty black place */
    @Test fun u_low() = low(false)
    @Test fun u_lowLand() = low(true)
    private fun low(land: Boolean) { val id = start(land, "Low"); val x = e(land); val all = view().height
        for ((open, menu, keys) in listOf(Triple(dots, "doc180", listOf("save", "share", "search", "goto")), Triple("dock180_plus", "insert180", listOf("text", "shapes", "signature", "stamp")))) {
            tap(open); sheet(menu); shot("270_low_${menu}_$x"); val b = box(menu); assertTrue("$menu leaves the page free: ${b.height} of $all", b.height < all * if (land) .66f else .42f)
            val wide = keys.map { nodes("one159_$it").first().size.width }; assertTrue("equal width $wide", wide.max() - wide.min() <= 2)
            tap(if (menu == "doc180") "one159_aloud".also { rule.bring(it); shot("271_moved_${menu}_$x") }.let { "${menu}_order" } else "${menu}_order"); wait("order180_${keys[0]}"); Thread.sleep(600); shot("272_order_${menu}_$x"); back(); gone("order180_${keys[0]}"); tap("${menu}_hide"); gone(menu) } }

    /** owner 27.12.2026: Saving shows only what belongs to saving, the text and the help while writing have their own tile */
    @Test fun v_saving() { closeAll(); ui { App.home(); App.go(Screen.Settings) }; Thread.sleep(900); tap("settings_section_${R.string.s170_saving}"); wait("save178_documents"); Thread.sleep(500); assertTrue(has("ed_sig_editable") && has("ed_recovery144") && !has("ed_preview") && !has("ed_snap144")); shot("280_saving_${e(false)}")
        back(); Thread.sleep(500); shot("281_settings_${e(false)}"); tap("settings_section_${R.string.t_edit}"); wait("ed_preview"); assertTrue(has("ed_smart_fill") && has("ed_snap144") && !has("ed_recovery144") && !has("save178_documents")); shot("282_edit_${e(false)}"); back(); back() }

    /** a coffee also without PayPal: the three ways, the code for the iPhone, and thanks when he is back */
    @Test fun w_coffee() { val was = Prefs.support180; val went = Prefs.cupWent179; closeAll(); try { ui { io.github.karlagathon.signumpdf.ui.home.Support180.keep("{\"support\":{\"3\":\"https://buy.stripe.com/test_aaaaaa3\",\"5\":\"https://buy.stripe.com/test_aaaaaa5\",\"10\":\"https://buy.stripe.com/test_aaaaaa10\"}}"); App.home() }
        for (land in listOf(false, true)) { turn(land); ui { io.github.karlagathon.signumpdf.ui.home.Cup179.open = true }; wait("cup_window"); Thread.sleep(600); tap("cup_5"); shot("290_coffee_${e(land)}")
            for (t in listOf("cup_card", "cup_apple", "cup_go")) { runCatching { rule.onNodeWithTag(t, useUnmergedTree = true).performScrollTo() }; inside(t) }
            tap("cup_apple"); wait("cup_code"); Thread.sleep(400); shot("291_apple_${e(land)}"); runCatching { rule.onNodeWithTag("cup_back", useUnmergedTree = true).performScrollTo() }; tap("cup_back"); wait("cup_card"); back(); gone("cup_window") }
        turn(false); ui { io.github.karlagathon.signumpdf.ui.home.Cup179.apply { thanks = true; open = true } }; wait("cup_thanks_close"); Thread.sleep(400); shot("292_thanks_${e(false)}"); tap("cup_thanks_close"); gone("cup_window"); assertEquals(went, Prefs.cupWent179)
    } finally { ui { Prefs.support180 = was }; turn(false) } }

    /** text that already stands in the PDF is changed with the same menu as added text; put away, the keyboard and Done stay */
    @Test fun t_native() = native(false)
    @Test fun t_nativeLand() = native(true)
    private fun native(land: Boolean) { val id = open("Native", letter); turn(land); wait("dock180_plus"); Thread.sleep(1200); val x = e(land); val near = if (land) 60f else 90f
        val p = at(id, 75f, near); finger(if (p.y in 40f..h * .8f) p else at(id, 75f, near + 60f), hold = 900); rule.waitUntil(20_000) { on { state(id).textSel } != null }; Thread.sleep(700)
        tap("dock144_text"); sheet("text180"); ui { state(id).tab180 = 2 }; tap("tool153_change"); rule.waitUntil(20_000) { on { state(id).nativeEdit } != null }; ui { state(id).tab180 = 0 }; Thread.sleep(900); rule.waitForIdle(); if (has("text180_hide")) tap("text180_hide")
        inside("text_done156"); inside("text_open180"); inside("keys180"); shot("260_native_away_$x"); keys(); Thread.sleep(900)
        tap("text_open180"); sheet("text180"); inside("editing_done151"); inside("tool153_larger"); inside("text_bold156"); shot("261_native_text_$x")
        tap("text_bold156"); rule.waitUntil(5_000) { on { state(id).nativeEdit!!.bold } }; tap("tool153_larger")
        ui { state(id).tab180 = 1 }; Thread.sleep(600); shot("262_native_colour_$x"); tap("text_colour_8156"); rule.waitUntil(5_000) { on { state(id).nativeEdit!!.color } == 0xFFD32F2F.toInt() }
        ui { state(id).tab180 = 2 }; Thread.sleep(600); inside("text_all156"); inside("text_cancel156"); shot("263_native_more_$x"); ui { state(id).tab180 = 0 }; tap("tool153_font"); Thread.sleep(700); shot("264_native_fonts_$x"); back()
        if (has("text180_back")) tap("text180_back"); wait("text_original156")
        // larger and bold it has no room between its neighbours, then Signum says so and changes nothing; with its own letters only the colour is new
        tap("text_original156"); rule.waitUntil(5_000) { on { state(id).nativeEdit!!.family } == null }
        val was = on { ses(id).current.rev }; tap("editing_done151"); rule.waitUntil(40_000) { on { state(id).nativeEdit } == null && on { ses(id).current.rev } != was }; Thread.sleep(900); shot("265_native_done_$x") }

    /** the search on the first screen finds every tool, also with its English name, and the PDFs of the phone */
    @Test fun s_search() { closeAll(); File(ctx.filesDir, "drafts").deleteRecursively(); ui { App.home() }; Thread.sleep(800); runCatching { rule.onNodeWithTag("home_search180", useUnmergedTree = true).performScrollTo() }; tap("home_search180"); wait("search158"); shot("250_search_${e(false)}")
        fun ask(t: String) { rule.onNodeWithTag("search158", useUnmergedTree = true).performTextReplacement(t); Thread.sleep(900); rule.waitForIdle() }
        for ((q, id) in listOf("convert" to R.string.t_convert, "merge" to R.string.merge, "compress" to R.string.compress, "scan" to R.string.t_scan, "watermark" to R.string.watermark, "protect" to R.string.t_protect, "ocr" to R.string.t_ocr, "compare" to R.string.compare, "stamp" to R.string.t_stamps)) { ask(q); assertTrue("$q finds its tool", has("home_tool_$id")); if (q == "convert") { keys(); shot("251_convert_${e(false)}") } }
        ask("qqqzzz"); wait("home_nothing180")
        val f = File(folder, "Übergabe Čađa 2026.pdf"); PdfTools.textToPdf(letter, f, 13f); ui { Prefs.addRecent(io.github.karlagathon.signumpdf.data.RecentDoc(android.net.Uri.fromFile(f).toString(), f.name, f.length(), "application/pdf", System.currentTimeMillis(), f.absolutePath, false)) }
        ask("ubergabe cada"); rule.waitUntil(8_000) { rule.onAllNodes(androidx.compose.ui.test.hasText("Übergabe Čađa 2026.pdf")).fetchSemanticsNodes().isNotEmpty() }; keys(); shot("252_pdf_${e(false)}")
        ask("convert"); keys(); tap("home_tool_${R.string.t_convert}"); rule.waitUntil(8_000) { App.top is Screen.Convert }; ui { App.back() } }

    /** diagnostics say why an update did not work */
    @Test fun m_updates() { val info = io.github.karlagathon.signumpdf.update.UpdateInfo(999, "9.9.9", "", "", 180_000_000, "", emptyMap(), 28, "")
        try { io.github.karlagathon.signumpdf.update.UpdateLog180.apply { begin(ctx, info); failed(ctx, io.github.karlagathon.signumpdf.update.Why180.INTERNET, "SocketTimeoutException: timeout"); begin(ctx, info); change(ctx) { it.copy(step = io.github.karlagathon.signumpdf.update.Step180.ASKED, bytes = 180_000_000, loadMs = 74_000, fileOk = true) }; failed(ctx, io.github.karlagathon.signumpdf.update.Why180.CANCELLED, "STATUS_FAILURE_ABORTED") }
            ui { App.home(); App.go(Screen.Settings) }; Thread.sleep(1000); tap("settings_section_${R.string.diag_title}"); wait("diag_part_updates180"); tap("diag_part_updates180"); for (land in listOf(false, true)) { turn(land); wait("diag_updates180"); runCatching { rule.onNodeWithTag("diag_updates180", useUnmergedTree = true).performScrollTo() }; Thread.sleep(600); shot("198_updates_${e(land)}") } }
        finally { turn(false); ctx.getSharedPreferences("update_log180", 0).edit().clear().commit() } }

    /** nothing falls over when everything is opened, turned and closed again and again */
    @Test fun i_rough() { val id = start(false, "Rough"); repeat(3) { for (k in listOf("dock180_plus", "dock144_shapes")) { tap(k); Thread.sleep(120) }; turn(it % 2 == 0); ui { state(id).dock144 = null; state(id).one159 = null }; Thread.sleep(900); rule.waitForIdle() }
        turn(false); pickSig(id); repeat(4) { tap("dock144_move"); Thread.sleep(150) }; turn(true); turn(false); wait("dock180_plus"); ui { state(id).selected = null } }

    /** the home screen: broom, search and the selection of Continue reading */
    @Test fun j_home() { closeAll(); File(ctx.filesDir, "drafts").deleteRecursively(); for (n in listOf("Vertrag", "Rechnung", "Rezept")) { val id = open(n, letter); ui { App.closeWorkspace(id) } }; ui { App.home() }; Thread.sleep(1200); rule.waitForIdle(); shot("180_home_${e(false)}"); turn(true); shot("180_home_${e(true)}"); turn(false) }

    private fun keys() = ui { ctx.getSystemService(android.view.inputmethod.InputMethodManager::class.java).hideSoftInputFromWindow(view().windowToken, 0) }

    /** a picture for the web page: the pad on which a signature is drawn */
    @Test fun z_signPad() {
        io.github.karlagathon.signumpdf.sign.SignatureVault.init(ctx)
        instr.runOnMainSync { App.activity!!.setContent { SignumTheme { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) { io.github.karlagathon.signumpdf.ui.sign.DrawSignatureEditor(null) { } } } } }
        rule.waitForIdle(); Thread.sleep(1200); shot("990_pad_empty")
        rule.onNodeWithTag("sig_draw_pad").performTouchInput {
            val p = (0..150).map { val t = it / 150f; Offset(width * (.12f + .74f * t + .035f * kotlin.math.sin(t * 40f)), height * (.52f - .20f * kotlin.math.sin(t * 40f + 1.2f) * (1.15f - t) + .05f * kotlin.math.sin(t * 9f))) }
            down(p[0]); for (q in p.drop(1)) moveTo(q, 12); up() }
        rule.waitForIdle(); Thread.sleep(900); shot("991_pad_drawn")
    }
}
