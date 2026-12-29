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

/** 1.8.5: one look for every menu and window, the list beside the frame, redaction of chosen words, bookmarks in the PDF, the crop of a page, stepwise Back */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Update185Test {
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
    private fun roll(id: String, y: Float) { for (n in 0 until 24) { val p = at(id, 300f, y).y; if (p > h * .25f && p < h * .6f) return; val up = p >= h * .6f; finger(Offset(w * .3f, h * if (up) .7f else .35f), Offset(w * .3f, h * if (up) .4f else .65f)); Thread.sleep(900); rule.waitForIdle() } }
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

    private val visible get() = view().height
    private fun hold(id: String, x: Float, y: Float) { val p = at(id, x, y); finger(p, hold = 900); rule.waitUntil(20_000) { on { state(id).textSel } != null }; Thread.sleep(800); rule.waitForIdle() }
    private fun low(tag: String, share: Float = .56f) { val b = box(tag); assertTrue("$tag takes ${b.height} of $visible", b.height <= visible * share || b.height < 250 * ctx.resources.displayMetrics.density) }
    private fun pick(id: String) { val o = on { ses(id).current.overlays.first { it.id == "sig" } }; roll(id, o.cy); finger(at(id, o.cx, o.cy)); rule.waitUntil(15_000) { on { state(id).selected } == "sig" }; Thread.sleep(900); rule.waitForIdle() }
    private fun toward(tag: String) = runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }

    /** chosen words of the PDF: the three dots say what can be done, Tt how they look; the two are never the same and never take more than half */
    @Test fun a_words() = words(false)
    @Test fun a_wordsLand() = words(true)
    private fun words(land: Boolean) { val id = open("Words", letter); turn(land); wait("dock180_plus"); val x = e(land); hold(id, 90f, if (land) 60f else 120f); shot("500_chosen_$x")
        tap("viewer_restore_controls"); sheet("text180"); shot("501_dots_$x"); if (!land) low("text180")
        for (k in listOf("change", "copy", "translate")) assertTrue("$k", has("tool153_$k")); assertTrue("the look is not here", !has("tool153_bold")); inside("text180_hide"); inside("editing_done151")
        toward("tool153_redact"); assertTrue("redact", has("tool153_redact")); shot("502_dots_below_$x"); toward("tool153_alltools"); shot("503_dots_end_$x")
        tap("dock144_text"); Thread.sleep(700); shot("504_look_$x"); assertTrue(has("tool153_bold") && !has("tool153_change")); if (!land) low("text180"); toward("tool153_all"); shot("505_look_end_$x")
        tap("tool153_colour"); Thread.sleep(500); shot("506_colour_$x"); inside("text180_back"); tap("text180_back"); wait("tool153_bold"); back(); gone("text180"); assertTrue("the document is still open", App.top is Screen.Workspace) }

    /** the same menu for an added text, in the same places */
    @Test fun b_added() = added(false)
    @Test fun b_addedLand() = added(true)
    private fun added(land: Boolean) { val id = start(land, "Added"); val x = e(land); roll(id, 380f); finger(at(id, 330f, 380f)); rule.waitUntil(10_000) { on { state(id).selected } == "t" }; Thread.sleep(700); tap("dock144_text"); sheet("text180"); shot("510_added_$x")
        toward("tool153_bullets"); tap("tool153_bullets"); rule.waitUntil(10_000) { on { state(id).selectedOverlay()!!.text.contains("•") } }; shot("511_bullets_$x"); tap("tool153_bullets"); rule.waitUntil(10_000) { on { !state(id).selectedOverlay()!!.text.contains("•") } }
        tap("text180_hide"); gone("text180"); tap(dots); sheet("text180"); shot("512_added_dots_$x"); assertTrue(has("tool153_copy")) }

    /** a menu stays where the finger left it, also on the words; the page steps aside instead */
    @Test fun c_stays() { val id = start(false, "Stay"); val x = e(false); roll(id, 380f); finger(at(id, 330f, 380f)); rule.waitUntil(10_000) { on { state(id).selected } == "t" }; Thread.sleep(700); tap("dock144_text"); sheet("text180")
        for (to in listOf(.2f, .75f, .45f)) { val g = box("text180_grip"); finger(Offset(g.center.x, g.top + 14), Offset(g.center.x, h * to), steps = 24); Thread.sleep(300); rule.waitForIdle(); val was = box("text180").top; repeat(30) { rule.mainClock.advanceTimeBy(100); Thread.sleep(40) }; rule.waitForIdle(); val now = box("text180").top; shot("520_stay_${(to * 100).toInt()}_$x"); assertTrue("it jumped from $was to $now", kotlin.math.abs(now - was) < 6f); inside("text180")
            val t = on { state(id).selectedOverlay()!! }; val a = at(id, t.cx, t.cy).y; val m = box("text180"); assertTrue("the text is seen beside the menu: $a in $m", a < m.top + 4 || a > m.bottom - 4 || m.height > visible * .5f) } }

    /** Redact right at the chosen words: marked at once, taken back with Cancel, removed only after the question */
    @Test fun d_redact() { val id = open("Redact", letter); wait("dock180_plus"); val x = e(false); hold(id, 90f, 120f); tap("viewer_restore_controls"); sheet("text180"); toward("tool153_redact"); tap("tool153_redact"); wait("redact185"); Thread.sleep(700); shot("530_redact_$x"); inside("redact185"); inside("redact185_apply")
        fun marks() = on { ses(id).current.overlays.count { it.kind == io.github.karlagathon.signumpdf.pdf.OverlayKind.REDACT } }
        assertEquals(1, marks())
        finger(at(id, 150f, 160f)); rule.waitUntil(10_000) { marks() == 2 }; shot("531_two_$x"); tap("redact185_apply"); wait("redact_go185"); Thread.sleep(500); shot("532_question_$x"); inside("redact_go185"); back(); gone("redact_go185"); tap("redact185_cancel"); rule.waitUntil(10_000) { marks() == 0 }; gone("redact185"); Thread.sleep(700); shot("533_back_$x"); assertTrue("nothing was changed", on { ses(id).current.overlays.isEmpty() }) }

    /** the three dots of a chosen thing: a list in the free room; Duplicate is seen at once and never lies on the original */
    @Test fun e_frame() = frame(false)
    @Test fun e_frameLand() = frame(true)
    private fun frame(land: Boolean) { val id = start(land, "Frame"); val x = e(land); ui { io.github.karlagathon.signumpdf.ui.workspace.OverlayClipboard.item = null; Prefs.padAway179 = true }
        try { for ((n, y) in listOf(700f, 90f, 420f).withIndex()) { ui { state(id).selected = null; ses(id).setOverlays(listOf(o1.copy(cx = 300f, cy = y))) }; Thread.sleep(600); pick(id); inside("object_menu_dots"); shot("540_frame_${n}_$x"); tap("object_menu_dots"); wait("ctx144"); Thread.sleep(500); shot("541_list_${n}_$x"); for (k in listOf("copy", "cut", "paste", "duplicate", "delete")) inside("ctx144_$k"); apart("ctx144")
            val m = box("ctx144"); assertTrue("as wide as its words: ${m.width} of $w", m.width < w * (if (name == "big") .8f else .66f)); finger(Offset(w * .97f, h * .5f)); gone("ctx144"); assertEquals("still chosen", "sig", on { state(id).selected })
            tap("object_menu_dots"); wait("ctx144"); tap("ctx144_duplicate"); rule.waitUntil(10_000) { on { ses(id).current.overlays.size } == 2 }; Thread.sleep(300); raw("542_glow_${n}_$x"); Thread.sleep(1500); val (a, b) = on { ses(id).current.overlays }.let { it[0] to it[1] }; assertEquals("the copy is chosen", b.id, on { state(id).selected }); val p = at(id, b.cx, b.cy); shot("543_copy_${n}_$x")
            assertTrue("the copy is seen: $p", p.y > 0 && p.y < h && p.x > 0 && p.x < w); assertTrue("not on the original", kotlin.math.abs(a.cx - b.cx) >= (a.w + b.w) / 2 - 1 || kotlin.math.abs(a.cy - b.cy) >= (a.h + b.h) / 2 - 1) }
            tap("object_menu_dots"); wait("ctx144"); tap("ctx144_delete"); rule.waitUntil(10_000) { on { ses(id).current.overlays.size } == 1 } } finally { ui { Prefs.padAway179 = false } } }

    /** one window for the order of all menus, from All tools and from the slider in a menu */
    @Test fun f_reorder() = order(false)
    @Test fun f_reorderLand() = order(true)
    private fun order(land: Boolean) { val id = open("Order", letter); turn(land); waitDots(); val x = e(land); val keys = listOf("doc180_save", "doc180_find", "doc180_read", "insert180_add", "insert180_sign", "text180_style", "text180_para", "text180_edit", "text180_read", "text180_safe"); ui { keys.forEach { Prefs.putOrder180(it, null) } }
        try { ui { state(id).category185 = 5; state(id).sheet = true }; wait("document_actions_sheet"); Thread.sleep(500); shot("550_advanced_$x"); toward("document_edit_bars"); tap("document_edit_bars"); wait("order185"); for (n in 0..3) { tap("order185_tab$n"); Thread.sleep(500); shot("551_order_${n}_$x"); inside("order185_tab$n"); inside("order185_preview") }
            tap("order185_tab0"); wait("order180_share"); toward("order180_eye_share"); tap("order180_eye_share"); rule.waitUntil(5000) { on { Prefs.order180("doc180_save") }?.any { it.first == "share" && !it.second } == true }
            val g = box("order180_drag_save"); finger(g.center, g.center + Offset(0f, 120f * ctx.resources.displayMetrics.density), steps = 30); shot("552_dragged_$x"); assertTrue("dragged: ${on { Prefs.order180("doc180_save") }} from $g", on { Prefs.order180("doc180_save") }!!.first().first != "save"); tap("order180_reset"); rule.waitUntil(5000) { on { Prefs.order180("doc180_save") } == null }; tap("order185_back"); gone("order185"); assertTrue("back in All tools", has("document_actions_sheet"))
            repeat(3) { if (has("document_actions_sheet")) back() }; gone("document_actions_sheet"); tap(dots); sheet("doc180"); tap("doc180_order"); wait("order185"); Thread.sleep(400); back(); gone("order185"); assertTrue(has("doc180")) } finally { ui { keys.forEach { Prefs.putOrder180(it, null) } } } }

    /** Back goes step by step: tool, group, all tools, document; Close closes all of it */
    @Test fun g_back() { val id = open("Back", letter); waitDots(); val x = e(false); val at = { on { state(id).category185 } }
        for ((group, tag) in listOf(0 to "Watermark", 1 to "Compress", 4 to "Protect")) { ui { state(id).category185 = group; state(id).sheet = true }; wait("document_actions_sheet"); Thread.sleep(400); shot("560_group${group}_$x")
            val label = when (tag) { "Watermark" -> R.string.watermark; "Compress" -> R.string.compress; else -> R.string.t_protect }; val n = rule.onAllNodesWithTag("menu_tile", useUnmergedTree = false).fetchSemanticsNodes().indexOfFirst { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.any { t -> t.text == ctx.getString(label) || t.text == App.str(label) } == true }; assertTrue("$tag is in its group", n >= 0)
            runCatching { rule.onAllNodesWithTag("menu_tile")[n].performScrollTo() }; rule.onAllNodesWithTag("menu_tile")[n].performClick(); rule.waitUntil(15_000) { on { state(id).dialog } != null && !has("document_actions_sheet") }; Thread.sleep(700); back(); rule.waitUntil(10_000) { has("document_actions_sheet") }; assertEquals("the same group again", group, at())
            back(); Thread.sleep(400); assertEquals(-1, at()); assertTrue(has("document_actions_sheet")); back(); gone("document_actions_sheet"); assertTrue(App.top is Screen.Workspace) }
        ui { state(id).category185 = 1; state(id).sheet = true }; wait("document_actions_close"); tap("document_actions_close"); gone("document_actions_sheet"); ui { state(id).dialog = io.github.karlagathon.signumpdf.ui.workspace.Dlg.GoTo }; Thread.sleep(600); back(); Thread.sleep(900); assertTrue("a window that did not come from the tools leads nowhere else", !has("document_actions_sheet")) }

    /** the ribbon beside the page number in every way of reading; the bookmarks are in the file that is written, and there again after opening */
    @Test fun h_bookmarks() { val id = open("Marks", (1..5).joinToString("\n\n") { letter + "\n\n" + letter }); val x = e(false); val n = on { ses(id).geoms.size }; assertTrue(n >= 3); ui { ses(id).setMarks185(emptyList()) }
        for ((k, sc) in listOf("doc" to Screen.Workspace(id, WsMode.VIEW), "reader" to Screen.Reader(id), "smart" to Screen.SmartRead(id))) { ui { App.home(); App.go(Screen.Workspace(id, WsMode.VIEW)); if (sc !is Screen.Workspace) App.go(sc) }; Thread.sleep(2500); waitDots(); wait("page185_mark"); inside("page185_mark"); shot("570_ribbon_${k}_$x"); val was = on { ses(id).marks185.size }; tap("page185_mark"); rule.waitUntil(8000) { on { ses(id).marks185.size } != was }; shot("571_marked_${k}_$x"); tap("page185_mark"); rule.waitUntil(8000) { on { ses(id).marks185.size } == was } }
        ui { ses(id).setMarks185(listOf(0, 2)); App.home(); App.go(Screen.Workspace(id, WsMode.VIEW)) }; Thread.sleep(1500); val out = kotlinx.coroutines.runBlocking { ses(id).exportCurrent(ctx, true) }; assertEquals("in the PDF", listOf(0, 2), io.github.karlagathon.signumpdf.pdf.PdfExtra.marks(out))
        ui { state(id).dialog = io.github.karlagathon.signumpdf.ui.workspace.Dlg.Annotations }; wait("notes_page185"); Thread.sleep(600); shot("572_notes_$x"); inside("notes_page185"); inside("notes_add153"); back(); gone("notes_page185")
        // a page is taken away and brought back: the bookmark goes along with its page
        kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.Main) { ses(id).commitPages(ctx) { a, b -> PdfTools.delete(a, b, listOf(0)) } }; assertEquals(listOf(1), on { ses(id).marks185 }); kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.Main) { ses(id).undo() }; assertEquals(listOf(0, 2), on { ses(id).marks185 })
        val copy = File(folder, "Marked again.pdf"); out.copyTo(copy, overwrite = true); var again = ""; ui { App.closeWorkspace(id); App.home(); Prefs.putBookmarks180(android.net.Uri.fromFile(copy).toString(), emptyList()) }; Prefs.javaClass.getDeclaredField("sp").apply { isAccessible = true }.get(Prefs).let { it as android.content.SharedPreferences }.edit().remove("marks180_" + android.net.Uri.fromFile(copy)).commit()
        ui { App.openDocument(android.net.Uri.fromFile(copy)) { s -> again = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }; rule.waitUntil(30_000) { again.isNotEmpty() }; Thread.sleep(1500); assertEquals("there again on another phone", listOf(0, 2), on { ses(again).marks185 }) }

    /** every window: photographed, inside the screen, its golden button can be reached */
    @Test fun i_windows() = windows(false)
    @Test fun i_windowsLand() = windows(true)
    private fun windows(land: Boolean) { val id = open("Windows", (1..4).joinToString("\n\n") { letter + "\n\n" + letter }); turn(land); waitDots(); val x = e(land)
        val d = run { listOf<Pair<String, io.github.karlagathon.signumpdf.ui.workspace.Dlg>>("Compress" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Compress, "Protect" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Protect, "Print" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.PrintSheet, "Watermark" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Watermark,
            "DateTime" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.DateTime, "Forms" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Forms, "PageCrop" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.PageCrop(0), "ShareSize" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.ShareSize(9_000_000), "Link" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Link("https://example.com/invoice"),
            "SigWarn" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.SigWarn, "Restricted" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Restricted, "RedactPending" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.RedactPending, "RedactConfirm" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.RedactConfirm, "PageNumbers" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.PageNumbers,
            "Ocr" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Ocr, "GoTo" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.GoTo, "Versions" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Versions, "SaveLocal" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.SaveLocal, "RepeatMonth" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.RepeatMonth, "CertSign" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.CertSign,
            "Verify" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Verify(emptyList()), "Stamp" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Stamp, "Note" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Note(0, 90f, 90f), "PrintChoice" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.PrintChoice, "Save" to io.github.karlagathon.signumpdf.ui.workspace.Dlg.Save) }
        for ((k, w) in d) { ui { state(id).dialog = w }; Thread.sleep(900); rule.waitForIdle(); shot("580_${k}_$x"); val cut = clipped(); assertTrue("$k: words are cut: $cut", cut.isEmpty()); back(); Thread.sleep(300); if (on { state(id).dialog } != null) { back(); Thread.sleep(300) }; assertTrue("$k closes with Back", on { state(id).dialog } == null); ui { state(id).sheet = false } } }

    /** buttons that stand partly outside of the screen */
    private fun clipped(): List<String> { val v = view(); return rule.onAllNodes(androidx.compose.ui.test.hasClickAction(), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { n -> val b = n.boundsInWindow; if (b.width > 0 && b.height > 0 && (b.left < -2 || b.right > v.width + 2)) "$b" else null } }

    /** the crop of a page: a corner is pulled with a real finger, a step back, then for all pages */
    @Test fun j_pageCrop() = pageCrop(false)
    @Test fun j_pageCropLand() = pageCrop(true)
    private fun pageCrop(land: Boolean) { val id = open("PageCrop", (1..3).joinToString("\n\n") { letter + "\n\n" + letter }); turn(land); waitDots(); val x = e(land); val g = on { ses(id).geoms[0] }; ui { state(id).dialog = io.github.karlagathon.signumpdf.ui.workspace.Dlg.PageCrop(0) }; wait("pagecrop_page"); Thread.sleep(800); shot("590_crop_$x")
        for (t in listOf("pagecrop_auto", "pagecrop_full", "pagecrop_this", "pagecrop_all", "pagecrop_done", "pagecrop_cancel")) inside(t)
        val b = box("pagecrop_page"); finger(Offset(b.left + 3, b.top + 3), Offset(b.left + b.width * .2f, b.top + b.height * .15f), steps = 25); shot("591_pulled_$x"); tap("pagecrop_undo"); finger(Offset(b.left + 3, b.top + 3), Offset(b.left + b.width * .2f, b.top + b.height * .15f), steps = 25); finger(Offset(b.right - 3, b.center.y), Offset(b.right - b.width * .1f, b.center.y), steps = 20); shot("592_side_$x")
        tap("pagecrop_all"); tap("pagecrop_done"); rule.waitUntil(60_000) { on { state(id).dialog } == null && on { App.busy } == null }; Thread.sleep(900); val now = on { ses(id).geoms }; shot("593_done_$x"); assertTrue("cut on every page: ${g.width} ${now.map { it.width }}", now.all { kotlin.math.abs(it.width / g.width - .7f) < .05f && kotlin.math.abs(it.height / g.height - .85f) < .05f }); assertTrue(on { ses(id).canUndo }) }

    /** a signature is picked in Reading (single pages, turning, double) with a tap; after the tick he is back where he read */
    @Test fun k_reader() { val id = open("Reader", letter); ui { ses(id).setOverlays(listOf(o1.copy(cx = 300f, cy = 300f))) }; val x = e(false)
        for (l in listOf(io.github.karlagathon.signumpdf.ui.read.ReaderLayout.SWIPE, io.github.karlagathon.signumpdf.ui.read.ReaderLayout.FLIP, io.github.karlagathon.signumpdf.ui.read.ReaderLayout.VERTICAL)) { ui { io.github.karlagathon.signumpdf.ui.read.ReaderPrefs.setLayout(ses(id).sourceUri.toString(), l); App.go(Screen.Reader(id)) }; Thread.sleep(3500); wait("pick168_0"); val b = box("pick168_0"); val g = on { ses(id).geoms[0] }; shot("600_reader_${l}_$x")
            finger(Offset(b.left + 300f / g.width * b.width, b.top + 300f / g.height * b.height)); Thread.sleep(6000); shot("601_picked_${l}_$x"); assertTrue("picked: ${App.top} ${on { state(id).selected }} edit ${on { state(id).editing153 }}", App.top is Screen.Workspace && on { state(id).selected } == "sig"); inside("object_menu_dots"); ui { state(id).does159?.leave?.invoke() }; rule.waitUntil(20_000) { App.top is Screen.Reader }; ui { App.back() }; Thread.sleep(800) } }

    /** tools without a document: what they do, one gold button, the last documents */
    @Test fun l_starts() { val x = e(false); open("Start", letter); ui { App.home() }; for (k in listOf("COMPRESS", "MERGE", "SPLIT", "EXTRACT_PAGES", "PROTECT", "UNLOCK", "SANITIZE")) { ui { App.go(Screen.Tool(io.github.karlagathon.signumpdf.ui.ToolKind.valueOf(k))) }; wait("tool_start185"); Thread.sleep(500); shot("610_${k}_$x"); inside("tool_choose185"); if (k == "COMPRESS" && has("tool_recent185")) { rule.onAllNodesWithTag("tool_recent185", useUnmergedTree = true)[0].performClick(); Thread.sleep(4000); shot("611_picked_$x"); gone("tool_start185") }; back() }
        ui { App.go(Screen.ProfileSection(R.string.certs)) }; Thread.sleep(1200); shot("612_certs_$x"); back() }

    /** the wheel of the size: turned with a real finger, one step back, typed by hand, and the look of words that stand in the PDF */
    @Test fun n_wheel() = wheel(false)
    @Test fun n_wheelLand() = wheel(true)
    private fun wheel(land: Boolean) { val id = start(land, "Wheel"); val x = e(land); val of = { on { state(id).selectedOverlay()!!.fontSize } }; roll(id, 380f); finger(at(id, 330f, 380f)); rule.waitUntil(10_000) { on { state(id).selected } == "t" }; Thread.sleep(700); tap("dock144_text"); sheet("text180")
        tap("tool153_size"); wait("size185_wheel"); Thread.sleep(600); shot("650_wheel_$x"); on { state(id).pagePlacement[0]!!.let { (o, k) -> val m = App.activity!!.resources.displayMetrics.density; val top = o.y + 372f * k; val end = o.y + 388f * k; val b = state(id).oneBar159; assertTrue("the menu does not lie on the text: $top..$end, menu ${b.top159}..${b.bottom179} $m", b.bottom179 <= top || b.top159 >= end) } }; for (t in listOf("size185_wheel", "size185_number", "tool153_smaller", "tool153_larger")) inside(t); val was = of(); val steps = on { ses(id).undoSteps().size }; val b = box("size185_wheel")
        finger(b.center, b.center - Offset(0f, b.height * .45f), steps = 30); repeat(20) { rule.mainClock.advanceTimeBy(100); Thread.sleep(30) }; rule.waitForIdle(); val now = of(); shot("651_turned_$x"); assertTrue("larger: $was $now", now > was && now % 1f == 0f); assertEquals("one step back", steps + 1, on { ses(id).undoSteps().size })
        tap("size185_number"); wait("size185_key_1"); Thread.sleep(400); for (k in 0..9) inside("size185_key_$k"); for (k in listOf("1", "0", "comma", "5")) tap("size185_key_$k"); shot("652_typed_$x"); assertEquals(10.5f, of(), .01f); tap("size185_ok"); wait("size185_wheel"); Thread.sleep(300); shot("653_half_$x"); tap("tool153_larger"); assertEquals(11f, of(), .01f)
        back(); wait("tool153_bold"); assertTrue(!has("size185_wheel")) }
    @Test fun n_wordsOfPdf() { val id = open("Words2", letter); wait("dock180_plus"); hold(id, 90f, 120f); tap("dock144_text"); sheet("text180"); Thread.sleep(500); shot("654_pdf_${e(false)}"); val l = on { io.github.karlagathon.signumpdf.ui.workspace.words185(state(id), state(id).textSel!!) }!!; assertTrue("a real size: ${l.size}", l.size in 6f..20f); tap("tool153_size"); wait("size185_wheel"); shot("655_pdf_wheel_${e(false)}") }

    /** one heavy sheet, a lying page, a plan and a book: opened on this screen, turned once while it is open */
    @Test fun o_open() { com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx); val k = Kinds185(folder); val l = listOf(k.big(), k.make("quer", 2, com.tom_roush.pdfbox.pdmodel.common.PDRectangle(842f, 595f)), k.make("Plan", 1, com.tom_roush.pdfbox.pdmodel.common.PDRectangle.A0), k.book(200, "Buch"))
        l.forEachIndexed { n, f -> turn(false); var id = ""; ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }; rule.waitUntil(60_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle(); assertTrue(App.top is Screen.Workspace); waitDots(); shot("67${n}_open_${e(false)}"); turn(true); assertTrue("still open lying", App.top is Screen.Workspace); assertEquals(id, (App.top as Screen.Workspace).sessionId); waitDots(); shot("67${n}_open_${e(true)}"); turn(false); waitDots(); on { App.closeWorkspace(id) } } }

    /** much of everything, quickly: menus, turning, undo, windows; the app is alive and nothing is lost */
    @Test fun m_stress() { val id = start(false, "Stress"); val r = java.util.Random(185)
        repeat(60) { n -> ui { val st = state(id); when (r.nextInt(9)) { 0 -> { st.selected = "sig"; st.startEditing153(); st.selected = "sig"; st.ctxMenu144 = true }; 1 -> { st.startEditing153(); st.selected = "t"; st.tab180 = r.nextInt(3); st.bar179 = true }; 2 -> { st.sheet = true; st.category185 = r.nextInt(7) - 1 }; 3 -> st.dialog = io.github.karlagathon.signumpdf.ui.workspace.Dlg.PageCrop(0)
            4 -> { st.dialog = null; st.sheet = false }; 5 -> st.selectedOverlay()?.let { o -> io.github.karlagathon.signumpdf.ui.workspace.Clip161.duplicate(st, o) }; 6 -> { st.dialog = null; st.mode = WsMode.REDACT }; 7 -> { st.mode = WsMode.EDIT; st.does159?.leave?.invoke() }; else -> { st.group161 = listOf("colour", "align", "list", "text/size", null)[r.nextInt(5)] } } }
            if (n % 10 == 5) turn((n / 10) % 2 == 0) else Thread.sleep(120) }
        ui { state(id).dialog = null; state(id).sheet = false; state(id).mode = WsMode.EDIT; state(id).does159?.leave?.invoke() }; turn(false); waitDots(); shot("620_after_${e(false)}"); assertTrue("the signature is still there", on { ses(id).current.overlays.any { it.id == "sig" } }) }
}
