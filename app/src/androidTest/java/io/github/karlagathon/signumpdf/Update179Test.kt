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

/** 1.7.9: the cup on the home screen and its window; upright, lying, on a tablet, with large letters and in other languages. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Update179Test {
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
    private fun tap(tag: String) { wait(tag); if (tag.startsWith("sb_") || tag.startsWith("scan_page_") || tag.startsWith("settings_section_") || tag.startsWith("way_")) runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }; rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.waitForIdle() }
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

    @Test fun a_cup() { val went = Prefs.cupWent179; try { for (land in listOf(false, true)) { ui { App.home() }; turn(land); wait("home_cup"); inside("home_cup"); shot("900_home_${e(land)}")
        tap("home_cup"); wait("cup_window"); Thread.sleep(600); listOf(3, 5, 10).forEach { runCatching { rule.onNodeWithTag("cup_$it", useUnmergedTree = true).performScrollTo() }; inside("cup_$it") }
        val b = listOf(3, 5, 10).map { box("cup_$it") }; assertTrue("equal boxes $b", b.map { it.width to it.height }.toSet().size == 1 && b.map { it.top }.toSet().size == 1)
        // nothing is chosen for him, and without an amount there is no way to PayPal
        tap("cup_go"); assertTrue(nodes("cup_window").isNotEmpty()); assertEquals(went, Prefs.cupWent179); shot("901_open_${e(land)}")
        tap("cup_5"); inside("cup_go"); shot("902_chosen_${e(land)}"); back(); gone("cup_window"); assertEquals(went, Prefs.cupWent179) } } finally { turn(false) } }

    private val folder get() = File(ctx.filesDir, "documents/Papers").apply { mkdirs() }
    @org.junit.After fun clean() { runCatching { ui { Prefs.recents.filter { it.uri.startsWith("file") }.forEach { Prefs.removeRecent(it.uri) }; Prefs.padAway179 = false; Prefs.dial179 = true }; folder.deleteRecursively() } }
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
    private val dial = listOf("dock144_text", "dock144_shapes", "dock144_move")
    /** nothing of what is seen lies on something else */
    private fun apart(vararg tags: String) { val all = (dial + tags).filter { has(it) }.map { it to box(it) }; for (i in all.indices) for (j in i + 1 until all.size) { val a = all[i].second; val b = all[j].second
        assertTrue("${all[i].first} lies on ${all[j].first}: $a $b", a.right <= b.left + 1 || b.right <= a.left + 1 || a.bottom <= b.top + 1 || b.bottom <= a.top + 1) } }
    /** the enlarged panel is whole: its round button and its square corner are not cut */
    private fun uncut() { for (tag in listOf("dock144_close", "dock144_panel_resize")) { val b = nodes(tag).single().boundsInWindow; assertTrue("$tag is cut: $b", kotlin.math.abs(b.width - b.height) < 3f && b.width > 20f) } }
    private fun dialEqual() { for (t in dial) inside(t); val b = dial.map { box(it) }; assertTrue("equal icons $b", b.map { it.width.toInt() to it.height.toInt() }.toSet().size == 1 && b.map { it.left }.toSet().size == 1) }

    /** Leo's speed dial: there at once, one touch hides all, a touched thing gets only the joystick, the bar opens only when it is called */
    @Test fun b_dial() = dialRun(false)
    @Test fun b_dialLand() = dialRun(true)
    private fun dialRun(land: Boolean) { ui { Prefs.padAway179 = false; Prefs.dial179 = true }; val id = open("Dial", letter); ui { ses(id).setOverlays(ses(id).current.overlays + o1 + text()) }; Thread.sleep(900); rule.waitForIdle()
        run { turn(land); val x = e(land)
            wait("dock144_text"); dialEqual(); waitDots(); assertTrue("no bar by itself", !has("one159") && !has("edit_tools153")); apart(dots); shot("910_start_$x")
            val free = Offset(w * .6f, h * if (land) .12f else .1f)
            roll(id, 700f); val empty = at(id, 480f, 650f).let { if (it.y in h * .1f..h * .85f) it else free }
            finger(empty); rule.waitUntil(10_000) { !has("dock144_text") }; assertTrue(!has(dots)); shot("911_hidden_$x"); finger(empty); wait("dock144_text"); waitDots()
            // the three dots: the row opens, the icons stay and nothing lies on them
            tap(dots); wait("one159"); Thread.sleep(700); shot("912_row_$x"); apart("one159"); tap("one159_insert"); Thread.sleep(900); shot("913_insert_$x"); apart("one159"); back(); Thread.sleep(400); if (has("one159")) back(); waitDots()
            // Text and Shapes: one thing is open at a time; the panel can be moved and never comes onto the icons
            for (k in listOf("text", "shapes")) { tap("dock144_$k"); wait("dock144_panel"); Thread.sleep(700); shot("914_${k}_$x"); assertTrue("the dots wait", !has(dots) && !has("one159")); apart("dock144_panel"); inside("dock144_panel"); uncut()
                val g = box("dock144_panel_handle"); finger(g.center, Offset(2f, g.center.y)); apart("dock144_panel"); val r = box("dock144_panel_resize"); finger(r.center, Offset(if (g.center.x < r.center.x) w - 3f else 3f, h - 3f)); Thread.sleep(300); shot("915_${k}_large_$x"); apart("dock144_panel"); uncut(); tap("dock144_close"); gone("dock144_panel"); waitDots() }
            // the signature is touched: handles and joystick, no bar
            roll(id, 470f); finger(at(id, 342f, 480f)); rule.waitUntil(10_000) { on { state(id).selected } == "sig" }; wait("move_pad"); Thread.sleep(700); shot("916_joystick_$x"); assertTrue("no bar by itself", !has("edit_tools153")); apart("move_pad", dots); inside("move_pad"); inside("pad146_holder")
            val before = on { state(id).selectedOverlay()!! }; tap("pad_right"); Thread.sleep(500); assertTrue(on { state(id).selectedOverlay()!!.cx } > before.cx); val p = box("move_pad"); finger(Offset(p.left + 30, p.top + 30), Offset(5f, 5f)); Thread.sleep(500); shot("917_moved_$x"); apart("move_pad"); finger(Offset(box("move_pad").left + 30, box("move_pad").top + 30), Offset(p.left + 30, p.top + 30))
            // put away it stays away, the icon brings it back
            tap("move_pad_hide"); gone("move_pad"); shot("918_away_$x"); said("let go of the signature", id, beside(id)) { !state(id).editing153 }; waitDots(); Thread.sleep(900); roll(id, 470f); said("signature again", id, at(id, 342f, 480f)) { state(id).selected == "sig" }; Thread.sleep(900); assertTrue("stays away", !has("move_pad")); tap("dock144_move"); wait("move_pad")
            // the dots open what can be done with it; Hide puts it back into the dots
            tap(dots); wait("edit_tools153"); Thread.sleep(800); shot("919_called_$x"); apart("edit_tools153"); assertTrue("one is open at a time", !has("move_pad")); tap("tool153_move"); wait("move_pad"); rule.waitUntil(10_000) { !has("edit_tools153") }; Thread.sleep(500); shot("919b_move_$x"); apart("move_pad", dots); said("let go with the joystick", id, beside(id)) { !state(id).editing153 }; waitDots(); Thread.sleep(900)
            // a text: the second touch opens it with its options
            roll(id, 380f); finger(at(id, 330f, 380f)); rule.waitUntil(10_000) { on { state(id).selected } == "t" }; Thread.sleep(700); shot("920_text_$x"); assertTrue(!has("edit_tools153")); finger(at(id, 330f, 380f)); rule.waitUntil(10_000) { on { state(id).newTextDraft != null } }; wait("edit_tools153"); Thread.sleep(1200); shot("921_writing_$x"); apart("edit_tools153")
            keys(); Thread.sleep(900); shot("922_writing_no_keys_$x"); Thread.sleep(1200); rule.waitForIdle()
            // another object is touched while writing: the text is kept, the object is chosen, one thing is open
            val s1 = at(id, 342f, 480f); if (s1.x in w * .15f..w * .95f && s1.y in h * .12f..h * .72f) { said("the signature while writing", id, s1) { state(id).newTextDraft == null && state(id).selected == "sig" }; Thread.sleep(1500); shot("922b_other_$x") }
            else said("typing ends", id, beside(id)) { state(id).newTextDraft == null }; Thread.sleep(1800); rule.waitForIdle(); shot("923_written_$x")
            if (on { state(id).editing153 }) said("clean again", id, beside(id)) { !state(id).editing153 }; Thread.sleep(700); shot("924_clean_$x"); assertEquals("nothing moved by itself", 470f, on { ses(id).current.overlays.first { it.id == "sig" }.cy }, 1f); assertTrue("still there", on { ses(id).current.overlays.any { it.id == "sig" } && ses(id).current.overlays.any { it.text == "Dom Breza" } }) }
        turn(false); ui { App.closeWorkspace(id) } }

    /** from Reading and Smart Read the icons lead to the same place in the document; the switch takes them away */
    @Test fun c_reading() { val id = open("Read", letter + "\n\n" + letter)
        for ((k, s) in listOf("reader" to Screen.Reader(id), "smart" to Screen.SmartRead(id))) for (land in listOf(false, true)) { ui { App.go(s) }; turn(land); waitDots(); wait("dock144_text"); Thread.sleep(700); dialEqual(); apart(dots); shot("930_${k}_${e(land)}")
            tap("dock144_text"); wait("dock144_panel"); assertTrue(App.top is Screen.Workspace); tap("dock144_insert_text"); rule.waitUntil(10_000) { on { state(id).newTextStyle != null } }; val p = at(id, 300f, 600f); finger(if (p.y in h * .1f..h * .8f) p else Offset(w * .6f, h * .5f)); rule.waitUntil(10_000) { on { state(id).newTextDraft != null } }; back(); Thread.sleep(700); for (n in 0 until 4) if (on { state(id).editing153 }) { back(); Thread.sleep(700) } }
        turn(false); ui { Prefs.dial179 = false }; Thread.sleep(700); assertTrue("switched off", !has("dock144_text")); ui { Prefs.dial179 = true; App.closeWorkspace(id) } }

    /** the app comes back from the background and is turned while everything is open: nothing falls over */
    @Test fun d_rough() { val id = open("Rough", letter); ui { ses(id).setOverlays(ses(id).current.overlays + o1 + text()) }; Thread.sleep(800); rule.waitForIdle()
        for (k in listOf("text", "shapes", "move")) { wait("dock144_$k"); for (n in 0 until 5) { tap("dock144_$k"); Thread.sleep(150) }; turn(true); turn(false); ui { state(id).dock144 = null }; Thread.sleep(1200); rule.waitForIdle() }
        ui { state(id).selected = null; ses(id).setOverlays(emptyList()) }; Thread.sleep(800); wait("dock144_text"); ui { App.closeWorkspace(id) } }

    private fun keys() = ui { ctx.getSystemService(android.view.inputmethod.InputMethodManager::class.java).hideSoftInputFromWindow(view().windowToken, 0) }
}
