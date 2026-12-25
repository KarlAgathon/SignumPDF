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

/** 1.5.9: touch and do, magnifier, QR codes, missing page, page choice, where to save, comparing, locked sharing, same documents — real touches, made-up papers. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Update161Test {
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
    private fun tap(tag: String) { Thread.sleep(300); if (tag.startsWith("tool153_") && tag != "tool153_more" && !has(tag) && has("tool153_more")) rule.onNodeWithTag("tool153_more", useUnmergedTree = true).performClick(); wait(tag); if (tag.startsWith("sb_") || tag.startsWith("scan_page_") || tag.startsWith("settings_section_") || tag.startsWith("way_")) runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }; rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.waitForIdle() }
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
    private fun spots(id: String) = state(id).let { st -> rule.waitUntil(20_000) { rule.runOnUiThread { st.spots159[st.scanKey(0)] != null } }; rule.runOnUiThread { st.spots159[st.scanKey(0)]!! } }
    private fun touchSpot(id: String, k: Touch159.Kind) { val sp = spots(id).first { it.found.kind == k }; val b = sp.boxes.first(); val (o, s) = rule.runOnUiThread { state(id).pagePlacement[0]!! }
        finger(o + Offset((b.left + b.right) / 2 * s, (b.top + b.bottom) / 2 * s)); Thread.sleep(500) }

    private fun ways() = listOf(false, true)
    private fun keys() = ui { ctx.getSystemService(android.view.inputmethod.InputMethodManager::class.java).hideSoftInputFromWindow(view().windowToken, 0) }
    private fun choose(id: String, page: Int, word: String): TextSel159 {
        val rev = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!.current.rev; val sc = PdfEngine.scanPage(rev, page); val all = sc.chars.joinToString("") { it.text }; val w = if (word in all) word else word.replace(" ", ""); val from = all.indexOf(w); assertTrue("$word in $all", from >= 0)
        val sel = TextSel159(page, from, from + w.length - 1); ui { state(id).scans[state(id).scanKey(page)] = sc; state(id).textSel = sel }; wait("mark_bar154"); return sel
    }
    private fun entry(row: String, key: String) {
        // the move menu is a large joystick with its choices beside it, not a row
        if (row == "edit_tools153" && has("pad_knob")) { if (key != "knob") { wait("tool153_$key"); rule.onNodeWithTag("tool153_$key", useUnmergedTree = true).performScrollTo(); rule.waitForIdle() }; return }
        wait("${row}_row"); val r = rule.onNodeWithTag("${row}_row", useUnmergedTree = true)
        // a row that fits as a whole cannot be scrolled
        if (r.fetchSemanticsNode().config.contains(androidx.compose.ui.semantics.SemanticsActions.ScrollToIndex)) r.performScrollToKey(key); rule.waitForIdle() }
    private fun spot(id: String, page: Int) = rule.runOnUiThread { state(id).pagePlacement[page]!! }


    private val rows = listOf(100f, 124f, 148f, 172f, 196f, 220f)
    /** an invented form with a ruled table, as a picture inside a PDF (a scan) */
    private fun table(): String {
        val b = Bitmap.createBitmap(1190, 1684, Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b); c.drawColor(android.graphics.Color.WHITE)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 40f }; c.drawText("Trips", 100f, 130f, p); p.strokeWidth = 3f
        for (k in 0..12) c.drawLine(100f, 176f + k * 48f, 1090f, 176f + k * 48f + 4f, p); for (x in listOf(100f, 300f, 820f, 1090f)) c.drawLine(x, 176f, x, 176f + 12 * 48f, p)
        val img = File(folder, "t.jpg"); img.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }; val a = File(folder, "Blank.pdf"); PdfTools.textToPdf(" ", a, 13f); val f = File(folder, "Trips.pdf")
        PdfEngine.export(a, f, listOf(over("x", OverlayKind.IMAGE, 297.5f, 421f, 595f, 842f).copy(ref = "x")), { b }, false)
        var id = ""; ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle(); return id
    }
    private fun over(id: String, k: OverlayKind, x: Float, y: Float, w: Float, h: Float, text: String = "") = Overlay(id, k, 0, x, y, w, h, text = text, fontSize = 11f)
    private fun say(id: String, text: String, left: Float, y: Float): Overlay { val (w, h) = io.github.karlagathon.signumpdf.ui.workspace.OverlayRender.measureText(ctx, text, 11f, false); return over(id, OverlayKind.TEXT, left + w / 2, y, w, h, text) }
    private fun ses(id: String) = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!
    private fun put(id: String, vararg o: Overlay) { ui { state(id).startEditing153(); ses(id).setOverlays(ses(id).current.overlays + o) }; one161(id) }
    private fun one161(id: String) { if (!rule.runOnUiThread { state(id).editing153 }) one("edit"); rule.waitUntil(15_000) { rule.runOnUiThread { state(id).editing153 } }; Thread.sleep(600); rule.waitForIdle() }
    private fun pick(id: String, o: String) { ui { state(id).group161 = null; state(id).selected = o }; wait("tool153_more"); Thread.sleep(500) }
    private fun sel(id: String) = rule.runOnUiThread { state(id).selectedOverlay()!! }
    private fun group(key: String) { tap("tool153_$key"); wait(if (key == "more") "edit_tools153_row_panel" else "tool153_strip_back"); Thread.sleep(400) }
    private fun tool(key: String) { entry("edit_tools153", key); tap("tool153_$key"); Thread.sleep(350) }
    private fun step() { tap("tool153_strip_back"); Thread.sleep(350) }
    private fun only() { for (t in listOf("move_pad", "floating_palette", "ctx144", "kbd144", "object_menu_dots", "dock144_panel")) assertTrue("$t is a second menu", !has(t)) }

    /** six icons, one row, everything whole; every group opens in the same row and goes back */
    @Test fun a_oneRow() {
        val id = open("Bar", letter); one("edit"); one161(id); put(id, say("t", "Dom Breza", 120f, 420f), over("r", OverlayKind.RECT, 300f, 520f, 120f, 50f))
        for (land in ways()) { turn(land); val x = e(land); pick(id, "t"); shot("700_root_$x"); only(); val bar = box("edit_tools153"); val dp = ctx.resources.displayMetrics.density
            assertTrue("one low row: $bar", bar.height < (if (name == "big") 118 else 100) * dp); assertTrue("in the middle: $bar", land || name == "tab" || kotlin.math.abs(bar.center.x - view().width / 2f) < 3 * dp)
            if (name != "big") for (t in listOf("undo", "text", "colour", "copy", "move", "more")) whole("tool153_$t"); whole("editing_done151"); val done = box("editing_done151").center
            for (g in listOf("text", "colour", "copy", "move", "more")) { entry("edit_tools153", g); group(g); shot("701_${g}_$x"); only(); val b = box("edit_tools153"); assertTrue("$g stays in the lower part: $b", b.height < view().height * .7f && b.bottom <= view().height); assertEquals("Done stays", done.x, box("editing_done151").center.x, 3 * dp); back(); Thread.sleep(400); assertTrue("back is one step", has("tool153_text")) }
            group("text"); for (g in listOf("font", "size", "case")) { entry("edit_tools153", g); tap("tool153_$g"); Thread.sleep(500); shot("702_${g}_$x"); step(); assertTrue(has("tool153_bold")) }; step()
            group("colour"); for (g in listOf("marker", "strength")) { entry("edit_tools153", g); tap("tool153_$g"); Thread.sleep(500); shot("703_${g}_$x"); tap("tool153_strip_back"); wait("tool153_rainbow") }; step()
            pick(id, "r"); shot("704_shape_$x"); only() }
        turn(false); ui { App.closeWorkspace(id) }
    }

    /** what the icons do is really done, and one step back takes it away */
    @Test fun b_everyIconWorks() {
        val id = open("Do", letter); one("edit"); one161(id); put(id, say("t", "dom breza kiel", 120f, 420f)); pick(id, "t"); val left = sel(id).let { it.cx - it.w / 2 }
        group("text"); tool("bold"); assertTrue(sel(id).bold); tool("italic"); assertTrue(sel(id).italic); tool("underline"); assertTrue(sel(id).underline); shot("710_styles_$name")
        tool("case"); for ((k, t) in listOf("UPPER" to "DOM BREZA KIEL", "LOWER" to "dom breza kiel", "TITLE" to "Dom Breza Kiel", "SENTENCE" to "Dom breza kiel")) { tool("case_$k"); assertEquals(t, sel(id).text) }; shot("711_case_$name"); step()
        tool("size"); tool("larger"); assertEquals(12f, sel(id).fontSize, .01f); tool("size_16"); assertEquals(16f, sel(id).fontSize, .01f); tool("smaller"); assertEquals(15f, sel(id).fontSize, .01f); shot("712_size_$name"); step()
        assertEquals("the left edge stays", left, sel(id).let { it.cx - it.w / 2 }, .6f); assertTrue("no keyboard, no typing", state(id).newTextDraft == null)
        tool("font"); val fam = sel(id).fontFamilyId; shot("713_fonts_$name"); val other = io.github.karlagathon.signumpdf.pdf.DocumentFonts.catalog.first { it.id != fam }.id; tool("font_$other"); assertEquals(other, sel(id).fontFamilyId); assertTrue("fonts do not open typing", state(id).newTextDraft == null); step(); step()
        group("colour"); tool("colour_8"); assertEquals(io.github.karlagathon.signumpdf.ui.workspace.PALETTE[8] and 0xFFFFFF, sel(id).color and 0xFFFFFF); tool("marker"); tool("mark_1"); assertTrue(sel(id).highlight != 0); tool("mark_none"); assertEquals(0, sel(id).highlight); step()
        tool("strength"); wait("strength161"); val s = box("strength161"); finger(Offset(s.right - 40, s.center.y), Offset(s.center.x, s.center.y)); Thread.sleep(500); val a = (sel(id).color ushr 24) and 255; assertTrue("half as strong: $a", a in 90..190); shot("714_strength_$name"); tap("tool153_strip_back"); wait("tool153_rainbow")
        tool("rainbow"); wait("custom_hue"); shot("715_rainbow_$name"); rule.onNodeWithTag("custom_hue", useUnmergedTree = true).performTouchInput { down(Offset(width * .1f, height / 2f)); for (i in 1..20) { moveTo(Offset(width * (.1f + .56f * i / 20f), height / 2f)); advanceEventTime(16) }; up() }; Thread.sleep(500); shot("716_blue_$name")
        rule.onNodeWithText(App.str(R.string.apply), useUnmergedTree = true).performClick(); Thread.sleep(700); assertTrue("blue now: %06x".format(sel(id).color), android.graphics.Color.blue(sel(id).color) > 150 && android.graphics.Color.red(sel(id).color) < 120); step()
        group("move"); val at = sel(id); tool("right"); tool("down"); assertEquals("1 mm", at.cx + 72f / 25.4f, sel(id).cx, .1f); assertEquals(at.cy + 72f / 25.4f, sel(id).cy, .1f)
        entry("edit_tools153", "knob"); val k = box("pad_knob"); val before = sel(id); val bar = box("edit_tools153"); slow(k.center, k.center + Offset(60f, 0f)) { for (n in 1..12) { rule.mainClock.advanceTimeBy(60); Thread.sleep(20) } }; assertTrue("the knob moves the text: ${before.cx} ${sel(id).cx}", sel(id).cx > before.cx + 1f); shot("717_knob_$name"); assertEquals("the bar stays", bar.left, box("edit_tools153").left, 2f)
        tool("start"); assertEquals(at.cx, sel(id).cx, .1f); tool("turn_right"); assertEquals(1f, sel(id).rotation, .01f); step(); group("more"); tool("align"); tool("align_2"); assertEquals(2, sel(id).align); step(); shot("718_more_$name"); if (has("tool153_strip_back")) step()
        val steps = ses(id).undoSteps().size; tap("tool153_undo"); rule.waitUntil(10_000) { rule.runOnUiThread { ses(id).undoSteps().size } == steps - 1 }
        ui { App.closeWorkspace(id) }
    }

    /** owner 24.12.2026: a copy stands level with the date of the next row; copied last is pasted; a touch puts it there */
    @Test fun c_copiesInLine() {
        val id = table(); one("edit"); one161(id); val mid = { k: Int -> 101f + k * 24f }
        put(id, say("d1", "13.12.26", 58f, mid(0)), say("d2", "19.12.26", 58f, mid(1)), say("d3", "20.12.26", 58f, mid(2) + 2f), say("p1", "Dom Lipa", 170f, mid(0)), say("p2", "Dom Breza", 170f, mid(1)))
        pick(id, "p2"); Thread.sleep(2500); shot("720_table_$name"); group("copy"); shot("721_copy_$name"); tool("duplicate"); rule.waitUntil(8000) { rule.runOnUiThread { ses(id).current.overlays.size } == 6 }
        val c1 = ses(id).current.overlays.last(); shot("722_doubled_$name"); assertEquals("same column", ses(id).current.overlays.first { it.id == "p2" }.cx, c1.cx, .01f); assertEquals("level with the date", mid(2) + 2f, c1.cy, .6f)
        // no date in the next row: the ruled table says where it is
        pick(id, c1.id); group("copy"); tool("duplicate"); rule.waitUntil(8000) { rule.runOnUiThread { ses(id).current.overlays.size } == 7 }; val c2 = ses(id).current.overlays.last(); shot("723_doubled_again_$name"); assertEquals("in the middle of the next row", mid(3), c2.cy, 3f)
        // the blue lines while it is moved, and it is pulled level
        val (p, k) = spot(id, 0); pick(id, c2.id); val from = p + Offset(c2.cx * k, c2.cy * k); slow(from, from + Offset(30f * k, 27f * k)) { raw("724_guides_$name") }; Thread.sleep(500)
        // copied: the next touch puts it there
        pick(id, "p1"); group("copy"); tool("copy"); wait("ask161"); shot("725_copied_$name"); whole("ask161"); whole("ask161_cancel"); val n = ses(id).current.overlays.size; finger(spot(id, 0).let { (o, z) -> o + Offset(420f * z, 330f * z) }); rule.waitUntil(8000) { rule.runOnUiThread { ses(id).current.overlays.size } == n + 1 }
        assertEquals("Dom Lipa", ses(id).current.overlays.last().text); assertEquals(420f, ses(id).current.overlays.last().cx, 3f)
        // another app copied something afterwards: that is what Paste means now
        Thread.sleep(1100); ui { ctx.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("x", "From elsewhere")) }; ui { state(id).selected = null; state(id).group161 = null }; Thread.sleep(900)
        shot("726_nothing_$name"); entry("edit_tools153", "paste"); tap("tool153_paste"); wait("ask161"); finger(spot(id, 0).let { (o, z) -> o + Offset(300f * z, 450f * z) }); rule.waitUntil(8000) { rule.runOnUiThread { ses(id).current.overlays.size } == n + 2 }; assertEquals("From elsewhere", ses(id).current.overlays.last().text)
        // held on an empty place
        ui { state(id).selected = null }; Thread.sleep(500); finger(spot(id, 0).let { (o, z) -> o + Offset(200f * z, 500f * z) }, hold = 900); wait("paste161"); shot("727_held_$name"); tap("paste161"); rule.waitUntil(8000) { rule.runOnUiThread { ses(id).current.overlays.size } == n + 3 }
        ui { App.closeWorkspace(id) }
    }
    private fun slow(a: Offset, b: Offset, during: () -> Unit) {
        val t0 = android.os.SystemClock.uptimeMillis(); fun send(what: Int, o: Offset) = android.view.MotionEvent.obtain(t0, android.os.SystemClock.uptimeMillis(), what, o.x, o.y, 0).also { it.source = android.view.InputDevice.SOURCE_TOUCHSCREEN; instr.uiAutomation.injectInputEvent(it, true); it.recycle() }
        send(android.view.MotionEvent.ACTION_DOWN, a); for (i in 1..40) { Thread.sleep(16); send(android.view.MotionEvent.ACTION_MOVE, a + (b - a) * (i / 40f)) }; rule.waitForIdle(); Thread.sleep(500); during(); send(android.view.MotionEvent.ACTION_UP, b); rule.waitForIdle(); Thread.sleep(400)
    }

    /** a cell of the table, not the whole row; Move takes only the column */
    @Test fun d_columns() {
        val f = File(folder, "Cols.pdf"); val a = File(folder, "Blank2.pdf"); PdfTools.textToPdf(" ", a, 13f); val cells = listOf(listOf("Ana", "Kiel", "88"), listOf("Ivo", "Bonn", "12"))
        PdfEngine.export(a, f, cells.flatMapIndexed { r, l -> l.mapIndexed { c, t -> say("c$r$c", t, 80f + c * 150f, 200f + r * 20f) } }, { null }, true)
        var id = ""; ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }; rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle()
        one("edit"); one161(id); val (p, k) = spot(id, 0); finger(p + Offset(240f * k, 200f * k)); rule.waitUntil(10_000) { rule.runOnUiThread { state(id).textSel != null || state(id).selected != null } }; shot("730_cell_$name")
        val ts = rule.runOnUiThread { state(id).textSel }; if (ts != null) { val sc = state(id).scans[state(id).scanKey(0)]!!; assertEquals("only the cell", "Kiel", io.github.karlagathon.signumpdf.ui.workspace.selectionText(sc, ts))
            tap("tool153_move"); rule.waitUntil(30_000) { state(id).selectedOverlay()?.text == "Kiel" }; Thread.sleep(700); shot("731_moved_$name"); wait("pad_knob")
            val rest = PdfEngine.scanPage(ses(id).current.rev, 0).chars.joinToString("") { it.text }; assertTrue(rest, "88" in rest && "Ana" in rest && "Kiel" !in rest) }
        ui { App.closeWorkspace(id) }
    }

    /** typing: one bar above the keyboard, a touch beside it ends typing and chooses nothing */
    @Test fun e_typing() {
        val id = table(); one("edit"); one161(id)
        for (land in ways()) { turn(land); ui { state(id).selected = null; state(id).newTextStyle = io.github.karlagathon.signumpdf.ui.workspace.NewTextStyle("dejavu-sans", 12f, false, false, 0xFF000000.toInt()) }; wait("ask161"); shot("740_ask_${e(land)}"); whole("ask161_cancel")
            val y = if (land) 122f else 330f; finger(spot(id, 0).let { (o, z) -> o + Offset(170f * z, y * z) }); wait("tool153_keyboard"); Thread.sleep(1500); instr.sendStringSync("Dom Lipa"); Thread.sleep(1500); shot("741_typing_${e(land)}"); only()
            group("text"); tool("bold"); shot("742_typing_text_${e(land)}"); assertTrue(rule.runOnUiThread { state(id).newTextDraft!!.style.bold }); step(); keys(); Thread.sleep(900); shot("743_no_keys_${e(land)}")
            val bar = box("edit_tools153"); val v = view(); finger(Offset(v.width * .85f, if (bar.top > v.height * .5f) v.height * .3f else (bar.bottom + v.height) / 2)); rule.waitUntil(10_000) { rule.runOnUiThread { state(id).newTextDraft == null } }; Thread.sleep(900); shot("744_ended_${e(land)}"); assertTrue("nothing else was chosen", rule.runOnUiThread { state(id).region146 == null && state(id).nativeSel == null && state(id).dialog == null }) }
        turn(false); ui { App.closeWorkspace(id) }
    }

    /** the page number while reading, the star, the magnifier that stands still, the row of a chosen part */
    @Test fun f_reading() {
        ui { Prefs.lensWords159 = false }
        val id = open("Pages", (1..5).joinToString("\n") { p -> (1..60).joinToString("\n") { "Page $p line $it" } }); shot("750_number_$name"); whole("page_counter145"); assertTrue(words("page_counter145"), words("page_counter145").trim().startsWith("1 / "))
        for (land in ways()) { turn(land); tap(if (has("viewer_restore_controls")) "viewer_restore_controls" else "sr_menu_handle"); wait("one159"); Thread.sleep(500); shot("751_doc_${e(land)}"); reach("star"); val on = Prefs.favoriteDocs.size; tap("one159_star"); Thread.sleep(500); assertEquals(on + if (land) -1 else 1, Prefs.favoriteDocs.size); shot("752_star_${e(land)}")
            reach("notes"); shot("753_rest_${e(land)}"); tap("one159_close157"); gone("one159") }
        turn(false); tap("page_counter145"); rule.waitUntil(8000) { state(id).dialog is io.github.karlagathon.signumpdf.ui.workspace.Dlg.GoTo }; shot("754_goto_$name"); ui { state(id).dialog = null }
        for (land in ways()) { turn(land); ui { state(id).lens159 = true }; wait("lens159_page"); Thread.sleep(1200); shot("755_lens_${e(land)}"); whole("lens159_page"); whole("lens159_bar_close"); val a = box("lens159_page"); val v = view(); finger(Offset(v.width * .3f, v.height * .2f), Offset(v.width * .6f, v.height * .45f)); Thread.sleep(700); shot("756_lens_moved_${e(land)}"); assertEquals("it stands still", a.top, box("lens159_page").top, 2f); tap("lens159_bar_close"); gone("lens159") }
        turn(false); ui { App.closeWorkspace(id) }
        val one = open("Single", letter); assertTrue("one page has no number", !has("page_counter145")); ui { state(one).startEditing153() }; one161(one)
        ui { state(one).region146 = io.github.karlagathon.signumpdf.ui.workspace.RegionSel(0, io.github.karlagathon.signumpdf.pdf.RectF2(100f, 300f, 300f, 380f)) }; for (land in ways()) { turn(land); wait("region146_bar"); Thread.sleep(500); shot("757_part_${e(land)}"); for (t in listOf("edit", "move", "cover", "png", "close")) whole("region146_$t"); assertTrue("one menu", !has("edit_tools153")) }
        turn(false); tap("region146_move"); rule.waitUntil(30_000) { state(one).selectedOverlay() != null }; Thread.sleep(700); shot("758_part_moved_$name"); wait("pad_knob"); ui { App.closeWorkspace(one) }
    }

    @Test fun g_profile() {
        val had = io.github.karlagathon.signumpdf.data.MyData.fields(); val own = io.github.karlagathon.signumpdf.data.MyData.custom()
        try { ui { Prefs.hideTip("profile_smart_fill") }; for (land in ways()) { ui { Prefs.putProfile("", "", null); App.home() }; turn(land); ui { App.go(Screen.Profile) }; tap("profile_create"); wait("profile_save"); shot("760_new_${e(land)}"); whole("profile_photo161")
            rule.onNodeWithTag("profile_name", useUnmergedTree = true).performTextReplacement("Ana Anic"); rule.onNodeWithTag("profile_email", useUnmergedTree = true).performTextReplacement("ana@example.org"); keys(); Thread.sleep(900); shot("761_filled_${e(land)}"); runCatching { rule.onNodeWithTag("profile_save", useUnmergedTree = true).performScrollTo() }; tap("profile_save"); wait("profile_card161"); shot("762_saved_${e(land)}")
            val hs = listOf("tile_signatures161", "tile_data161", "tile_certs161").map { box(it).height }; assertTrue("$hs", hs.max() - hs.min() < 2f); repeat(30) { rule.mainClock.advanceTimeBy(300); Thread.sleep(100) }; tap("profile_edit161"); wait("profile_save"); back(); wait("profile_card161")
            ui { App.go(Screen.MyData) }; wait("pd_save"); shot("763_data_${e(land)}"); whole("pd_save"); rule.onNodeWithTag("pd_city", useUnmergedTree = true).performScrollTo(); rule.onNodeWithTag("pd_city", useUnmergedTree = true).performTextReplacement(if (land) "Mostar" else "Zenica"); Thread.sleep(900); shot("764_data_typed_${e(land)}"); whole("pd_save"); tap("pd_save"); rule.waitUntil(8000) { io.github.karlagathon.signumpdf.data.MyData.fields()[io.github.karlagathon.signumpdf.data.PersonalField.CITY] == if (land) "Mostar" else "Zenica" } }
        } finally { ui { Prefs.putProfile("", "", null); runCatching { io.github.karlagathon.signumpdf.data.MyData.save(had, own) }; App.home() }; turn(false) }
    }

    /** the new words in the language of the app (set from outside) */
    @Test fun w_words() {
        val l = App.activity!!.resources.configuration.locales[0].language; val id = open("Bar", letter); tap("viewer_restore_controls"); wait("one159"); Thread.sleep(500); shot("770_${l}_doc"); tap("one159_close157"); gone("one159"); ui { state(id).startEditing153() }; one161(id); put(id, say("t", "Dom Breza", 120f, 420f), over("r", OverlayKind.RECT, 300f, 520f, 120f, 50f))
        pick(id, "t"); shot("771_${l}_text"); if (name == "phone") for (t in listOf("undo", "text", "colour", "copy", "move", "more")) whole("tool153_$t"); pick(id, "r"); shot("772_${l}_shape"); ui { state(id).selected = null }; Thread.sleep(700); shot("773_${l}_none"); ui { state(id).copied161 = true; state(id).pendingPlace = say("q", "x", 1f, 1f) }; wait("ask161"); shot("774_${l}_copied"); whole("ask161"); ui { state(id).copied161 = false }; Thread.sleep(400); shot("775_${l}_place"); ui { state(id).pendingPlace = null; state(id).region146 = io.github.karlagathon.signumpdf.ui.workspace.RegionSel(0, io.github.karlagathon.signumpdf.pdf.RectF2(100f, 300f, 300f, 380f)) }; wait("region146_bar"); shot("776_${l}_part"); ui { App.closeWorkspace(id) }
        ui { Prefs.putProfile("Ana Anic", "ana@example.org", null); App.go(Screen.Profile) }; wait("profile_card161"); shot("777_${l}_profile"); tap("profile_edit161"); wait("profile_save"); shot("778_${l}_edit"); ui { App.go(Screen.MyData) }; wait("pd_save"); shot("779_${l}_data"); ui { Prefs.putProfile("", "", null); App.home() }
    }
}
