package io.github.karlagathon.signumpdf

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File

/** 1.5.7: ways of reading, bars that stay where they are, documents lying down and menus on the whole screen — real touches, generated document. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Update157Test {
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

    private fun document(pages: Int): File {
        val f = File(ctx.cacheDir, "signum_156_$pages.pdf")
        val words = "The river keeps its own calendar and the people along the bank have learned to read it slowly over many years".split(" ")
        PDDocument().use { d ->
            val pic = Bitmap.createBitmap(600, 300, Bitmap.Config.ARGB_8888).also { b -> Canvas(b).apply { drawColor(Color.rgb(60, 90, 120)); drawCircle(300f, 150f, 110f, Paint().apply { color = Color.rgb(230, 200, 120) }) } }
            val img = LosslessFactory.createFromImage(d, pic)
            val mark = Bitmap.createBitmap(40, 35, Bitmap.Config.ARGB_8888).also { b -> Canvas(b).apply { drawColor(Color.WHITE); val p = Paint().apply { color = Color.BLACK; strokeWidth = 3f }; drawLine(20f, 2f, 2f, 33f, p); drawLine(20f, 2f, 38f, 33f, p); drawLine(2f, 33f, 38f, 33f, p); drawLine(20f, 12f, 20f, 26f, p) } }
            val sign = LosslessFactory.createFromImage(d, mark)
            repeat(pages) { n ->
                val p = PDPage(PDRectangle.A4); d.addPage(p)
                PDPageContentStream(d, p).use { c ->
                    c.beginText(); c.setFont(PDType1Font.HELVETICA_BOLD, 22f); c.newLineAtOffset(60f, 770f); c.showText("Chapter ${n + 1} By the water"); c.endText()
                    var y = 735f
                    repeat(3) { par ->
                        repeat(5) { l ->
                            c.beginText(); c.setFont(PDType1Font.HELVETICA, 11f); c.newLineAtOffset(60f, y)
                            c.showText((0 until 14).joinToString(" ") { words[(it + l * 5 + par * 3 + n) % words.size] } + if (l == 4) "." else ""); c.endText(); y -= 15f
                        }
                        y -= 14f
                    }
                    fun line(x: Float, y0: Float, s: Float, t: String) { c.beginText(); c.setFont(PDType1Font.HELVETICA, s); c.newLineAtOffset(x, y0); c.showText(t); c.endText() }
                    line(60f, 815f, 8f, "River handbook"); line(520f, 25f, 8f, "${n + 1}")
                    c.drawImage(sign, 60f, 250f, 19f, 16f); line(86f, 253f, 14f, "WARNING"); line(60f, 230f, 11f, "Keep the boat away from the weir when the water is high.")
                    c.beginText(); c.setFont(PDType1Font.HELVETICA_BOLD, 16f); c.newLineAtOffset(60f, 190f); c.showText("Opening the "); c.showText("river "); c.showText("gate"); c.showText(" "); c.endText()
                    if (n % 3 == 2) c.drawImage(img, 60f, 50f, 250f, 120f)
                }
            }
            d.save(f)
        }
        return f
    }

    private fun open(pages: Int): String {
        var id: String? = null
        val f = document(pages)
        ui { App.openFile(f, "River notes.pdf") { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(40_000) { id != null && App.top is Screen.Workspace }
        return id!!
    }
    private fun has(tag: String) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun wait(tag: String, ms: Long = 40_000) = try { rule.waitUntil(ms) { rule.openMoreFor(tag); has(tag) } } catch (e: Throwable) { raw("FAIL_wait_$tag"); throw AssertionError("$tag not shown, top=${App.top}", e) }
    private fun tap(tag: String) { Thread.sleep(300); if (!has(tag) && tag == "mark_hide154" && has("mark_more")) rule.onNodeWithTag("mark_more", useUnmergedTree = true).performClick(); wait(tag); rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.waitForIdle() }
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
    private fun hits(id: String) = PdfTools.annotationIndex(Sessions.get(id)!!.current.rev).filter { it.second.lines.isNotEmpty() }
    private fun waitHits(id: String, n: Int) {
        val end = android.os.SystemClock.uptimeMillis() + 25_000
        while (android.os.SystemClock.uptimeMillis() < end) { if (hits(id).size == n) return; rule.mainClock.advanceTimeBy(200); rule.waitForIdle(); Thread.sleep(200) }
        shot("fail_hits_$n"); assertEquals("marks in the PDF", n, hits(id).size)
    }

    private fun turn(land: Boolean) { ui { App.activity?.requestedOrientation = if (land) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }; Thread.sleep(3000); rule.waitForIdle() }
    private fun box(tag: String, n: Int = 0) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()[n].boundsInWindow
    /** 1.5.9: in a document everything stands in the one bar */
    private fun one(key: String) { if (!has("one159")) tap(if (has("viewer_restore_controls")) "viewer_restore_controls" else "sr_menu_handle"); wait("one159_row"); reach(key); tap("one159_$key") }
    /** 1.6.1: what is not among the first eight waits under More */
    private fun reach(key: String) { fun roll(k: String) = runCatching { rule.onNodeWithTag("one159_row", useUnmergedTree = true).performScrollToKey(k) }
        if (has("one159_back") && key != "tune") { roll(key); rule.waitForIdle(); if (!has("one159_$key")) { tap("one159_back"); Thread.sleep(400) } }
        roll(key); rule.waitForIdle(); if (!has("one159_$key") && has("one159_row")) { roll("more"); rule.waitForIdle(); tap("one159_more"); Thread.sleep(400); roll(key); rule.waitForIdle() } }
    private fun option(key: String) {
        if (App.top is Screen.Workspace) { one(key); return }
        if (!has("sr_options154")) tap("sr_menu_handle")
        wait("sr_opt_close"); val y = box("sr_opt_close").center.y; val vw = App.activity!!.window.decorView.width.toFloat()
        fun inside() = has("sr_opt_$key") && box("sr_opt_$key").let { it.left >= 0f && it.right <= vw && it.width > 40f }
        rule.openMoreFor("sr_opt_$key"); rule.waitForIdle()
        assertTrue("$key can be reached", inside()); tap("sr_opt_$key")
    }
    /** down, half way, a picture, on and up */
    private fun half(a: Offset, b: Offset, name: String) {
        val t0 = android.os.SystemClock.uptimeMillis()
        fun send(what: Int, o: Offset) = android.view.MotionEvent.obtain(t0, android.os.SystemClock.uptimeMillis(), what, o.x, o.y, 0).also { it.source = android.view.InputDevice.SOURCE_TOUCHSCREEN; instr.uiAutomation.injectInputEvent(it, true); it.recycle() }
        send(android.view.MotionEvent.ACTION_DOWN, a)
        for (i in 1..14) { Thread.sleep(25); send(android.view.MotionEvent.ACTION_MOVE, a + (b - a) * (i / 14f)); rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        Thread.sleep(500); rule.waitForIdle(); raw(name)
        send(android.view.MotionEvent.ACTION_UP, b); rule.waitForIdle(); Thread.sleep(900); rule.waitForIdle()
    }

    private fun fits(tag: String) { val b = box(tag); val v = App.activity!!.window.decorView
        assertTrue("$tag is on the screen $b in ${v.width}x${v.height}", b.left >= 0f && b.top >= 0f && b.right <= v.width + 1f && b.bottom <= v.height + 1f && b.width > 60f && b.height > 60f) }
    private val name get() = if (ctx.resources.configuration.smallestScreenWidthDp >= 600) "tab" else "phone"
    private fun view() = App.activity!!.window.decorView

    @Test fun a_menus() {
        // six documents on the phone, one of them half read
        val p = io.github.karlagathon.signumpdf.data.Prefs
        listOf("Invoice", "Request", "Contract", "Letter", "Report", "Astral handbook").forEachIndexed { k, name -> val f = document(k + 2); val own = File(ctx.filesDir, "$name.pdf"); f.copyTo(own, true)
            val doc = io.github.karlagathon.signumpdf.data.RecentDoc(android.net.Uri.fromFile(own).toString(), "$name.pdf", own.length(), "application/pdf", System.currentTimeMillis(), own.absolutePath, false)
            ui { p.addRecent(doc); p.setFavoriteDoc(doc, true); if (k == 5) { p.setPageCount151(doc.uri, 7); p.setPagePosition(doc.uri, 2) } } }
        for (land in listOf(false, true)) {
            turn(land); val e = name + if (land) "_wide" else ""
            wait("nav_home"); for (k in listOf("home", "tools", "files", "settings")) fits("nav_$k")
            for (k in listOf("open", "scan", "sign", "print")) if (has("home_$k")) fits("home_$k")
            if (land || name == "tab") { assertEquals("one row", box("home_open").top, box("home_scan").top, 2f); assertEquals("as wide as above", box("nav_home").width, box("home_open").width, 6f) }
            shot("200_home_$e"); val v = view(); finger(Offset(v.width * .5f, v.height * .7f), Offset(v.width * .5f, v.height * .2f)); shot("201_home_down_$e"); finger(Offset(v.width * .5f, v.height * .3f), Offset(v.width * .5f, v.height * .8f))
            tap("nav_tools"); shot("202_tools_$e"); rule.onAllNodes(androidx.compose.ui.test.hasTestTag("tools_category_1"), useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.let { tap("tools_category_1"); shot("203_group_$e"); back() }
            tap("nav_files"); shot("204_files_$e"); tap("nav_home")
            for ((k, s) in listOf("settings" to Screen.Settings, "convert" to Screen.Convert, "signatures" to Screen.Signatures, "profile" to Screen.Profile)) { ui { App.go(s) }; shot("205_${k}_$e"); ui { App.back() } }
        }
    }

    @Test fun b_documentLyingDown() {
        for (n in listOf(1, 7)) {
            val id = open(n); Thread.sleep(1500); turn(true); Thread.sleep(2500); rule.waitForIdle()
            wait("sr_menu_handle"); shot("210_flat_${n}_$name")
            val v = view()
            fun ink(): Pair<Int, Int> { val b = instr.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false); var l = b.width; var r = 0
                for (y in b.height / 4 until b.height * 3 / 4 step 2) for (x in 0 until b.width) { val c = b.getPixel(x, y); if (Color.red(c) < 90 && Color.green(c) < 90 && Color.blue(c) < 90) { if (x < l) l = x; if (x > r) r = x } }
                return l to r }
            val (l, r) = ink(); assertTrue("the text goes from edge to edge ($l..$r of ${v.width})", l < v.width * .12f && r > v.width * .78f)
            finger(Offset(v.width * .4f, v.height * .8f), Offset(v.width * .4f, v.height * .3f)); shot("211_flat_down_${n}_$name")
            tap("sr_menu_handle"); wait("one159"); shot("212_flat_options_${n}_$name"); back()
            if (n == 7) {
                option("goto"); shot("213_flat_goto_$name"); back()
                option("contents"); wait("contents156"); shot("213_flat_contents_$name"); back()
                option("search"); wait("search156"); shot("213_flat_search_$name"); tap("search_close156")
                option("look"); wait("look157"); shot("214_flat_look_$name")
                val more = if (has("look157_size_more")) "look157_size_more" else { tap("look157_size"); "size_more157" }; tap(more); tap(more); shot("215_flat_bigger_$name")
                if (has("look_back157")) tap("look_back157"); tap("look157_close157")
                assertTrue(!has("look157") && !has("look157_tab157"))
                option("mark"); wait("mark_bar154"); shot("216_flat_mark_$name"); tap("mark_close157"); assertTrue(!has("mark_bar154") && !has("mark_tab154"))
                option("way"); wait("way157"); shot("217_flat_way_$name"); tap("way157_double"); rule.waitUntil(10_000) { App.top is Screen.Reader }; Thread.sleep(2000); shot("218_flat_double_$name")
                assertTrue("a choice closes the bar", !has("way157"))
                option("way"); tap("way157_vertical"); Thread.sleep(1200); shot("219_reader_scroll_$name"); back(); rule.waitUntil(10_000) { App.top is Screen.Workspace }; Thread.sleep(1500); wait("sr_menu_handle"); shot("220_flat_again_$name")
                option("edit"); Thread.sleep(2500); shot("221_flat_edit_$name")
            }
            turn(false); Thread.sleep(1500); shot("222_upright_${n}_$name"); ui { App.closeWorkspace(id) }
        }
    }

    /** 1.5.8 (owner 23.12.2026): whatever way was used last, the first turn shows the large text at once */
    @Test fun b2_firstTurnIsLarge() {
        if (name == "tab") return
        fun ink(what: String) { val b = instr.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false); var l = b.width; var r = 0
            for (y in b.height / 4 until b.height * 3 / 4 step 2) for (x in 0 until b.width) { val c = b.getPixel(x, y); if (Color.red(c) < 90 && Color.green(c) < 90 && Color.blue(c) < 90) { if (x < l) l = x; if (x > r) r = x } }
            assertTrue("$what goes from edge to edge ($l..$r of ${b.width})", l < b.width * .14f && r > b.width * .76f) }
        for (last in listOf(io.github.karlagathon.signumpdf.ui.read.ReaderLayout.DOUBLE, io.github.karlagathon.signumpdf.ui.read.ReaderLayout.SWIPE)) {
            ui { io.github.karlagathon.signumpdf.ui.read.ReaderPrefs.setLayout("another document", last, true) }
            val id = open(7); Thread.sleep(1500); turn(true); Thread.sleep(2500); rule.waitForIdle(); wait("sr_menu_handle"); shot("225_first_turn_$last")
            assertTrue("no small page by itself", App.top is Screen.Workspace); ink("the first turn after $last")
            turn(false); ui { App.go(Screen.Reader(id)) }; Thread.sleep(1500); turn(true); Thread.sleep(2500); shot("226_reader_turned_$last"); ink("Reading, turned after $last")
            if (last == io.github.karlagathon.signumpdf.ui.read.ReaderLayout.SWIPE) {
                option("way"); tap("way157_swipe"); wait("reader_tall158"); Thread.sleep(2000); shot("227_page_by_page"); ink("page by page"); val v = view()
                finger(Offset(v.width * .4f, v.height * .8f), Offset(v.width * .4f, v.height * .3f)); shot("228_page_down"); ink("page by page, further down")
                finger(Offset(v.width * .85f, v.height * .5f), Offset(v.width * .15f, v.height * .5f)); Thread.sleep(1500); shot("229_next_page"); ink("the next page")
                option("look"); wait("reader_look150"); shot("229b_look"); assertTrue("the cards use the whole width", box("reader_scale_marginless").right > v.width * .8f); back()
            }
            turn(false); ui { App.closeWorkspace(id) }
        }
        ui { io.github.karlagathon.signumpdf.ui.read.ReaderPrefs.setLayout("another document", io.github.karlagathon.signumpdf.ui.read.ReaderLayout.VERTICAL, true) }
    }

    @Test fun c_waysInSmartRead() {
        val id = open(8); ui { App.go(Screen.SmartRead(id)) }; wait("sr_menu_handle")
        for (land in listOf(false, true)) {
            turn(land); wait("sr_menu_handle"); val e = name + if (land) "_wide" else ""
            for (k in listOf("double", "flip", "swipe", "vertical")) {
                option("way"); wait("way157"); if (k == "double") shot("230_way_$e")
                if (!has("way157_$k")) { assertTrue("two pages are missing only on an upright phone", k == "double" && !land && name == "phone"); tap("way157_close157"); continue }
                tap("way157_$k"); assertTrue("a choice closes the bar", !has("way157") && !has("way157_tab157")); Thread.sleep(1000)
                shot("231_${k}_$e"); val v = view()
                if (k == "vertical") finger(Offset(v.width * .5f, v.height * .8f), Offset(v.width * .5f, v.height * .3f)) else finger(Offset(v.width * .85f, v.height * .5f), Offset(v.width * .2f, v.height * .5f))
                Thread.sleep(1200); rule.waitForIdle(); shot("232_${k}_next_$e")
                if (k != "vertical") { finger(Offset(v.width * .15f, v.height * .5f), Offset(v.width * .8f, v.height * .5f)); Thread.sleep(1200); shot("233_${k}_back_$e") }
            }
        }
    }

    @Test fun d_barsStayWhereTheyAre() {
        val id = open(8); ui { App.go(Screen.SmartRead(id)) }; wait("sr_menu_handle")
        for (land in listOf(false, true)) {
            turn(land); wait("sr_menu_handle"); val e = name + if (land) "_wide" else ""; val v = view()
            option("way"); tap("way157_vertical"); option("mark"); wait("mark_bar154")
            for ((n, to) in listOf("left_top" to Offset(0f, 0f), "right_top" to Offset(v.width.toFloat(), 0f), "left_low" to Offset(0f, v.height.toFloat()), "right_low" to Offset(v.width - 5f, v.height - 5f), "middle" to Offset(v.width * .5f, v.height * .4f))) {
                // a corner by the grip, the middle by any icon
                val b = box("mark_bar154"); val from = if (n == "middle") b.center else box("mark_move154").center
                finger(from + origin(), to + (from - b.center).let { if (n.startsWith("left")) Offset(20f, it.y) else if (n == "middle") Offset.Zero else Offset(from.x - b.right, it.y) } + origin(), steps = 25); if (has("mark_tab154")) tap("mark_tab154"); val at = box("mark_bar154")
                fits("mark_bar154"); assertTrue("off the dots", !at.overlaps(box("sr_menu_handle")))
                if (n.startsWith("left")) assertTrue("at the left $at", at.left < v.width * .14f); if (n.startsWith("right")) assertTrue("at the right $at", at.right > v.width * .86f)
                if (n.endsWith("top")) assertTrue("at the top $at", at.top < v.height * .22f)
                shot("240_${n}_$e")
                val x = v.width * .3f; val a = if (at.center.y < v.height / 2) v.height * .9f to v.height * .65f else v.height * .4f to v.height * .1f
                finger(Offset(x, a.first), Offset(x, a.second), steps = 30); assertEquals("the bar stays", at.top, box("mark_bar154").top, 1f); assertEquals(at.left, box("mark_bar154").left, 1f)
            }
            tap("mark_hide154"); wait("mark_tab154"); val tab = box("mark_tab154"); finger(Offset(v.width * .4f, v.height * .8f), Offset(v.width * .4f, v.height * .4f)); assertEquals("the tab stays", tab.top, box("mark_tab154").top, 1f); shot("241_tab_$e"); tap("mark_tab154"); wait("mark_bar154")
            tap("mark_close157"); assertTrue("nothing is left", !has("mark_bar154") && !has("mark_tab154"))
            option("look"); wait("look157"); fits("look157"); assertTrue("one bar only", !has("mark_bar154")); shot("242_look_$e")
            for (k in listOf("paper", "size", "spacing", "font", "voice")) if (k in listOf("spacing", "font", "voice") || has("look157_$k")) {
                val r = box("look157"); repeat(3) { if (!has("look157_$k") || box("look157_$k").let { it.width < 40f || it.right > box("look157_hide157").left + 2f || it.left < r.left }) finger(Offset(r.left + r.width * .6f, r.center.y) + origin(), Offset(r.left + r.width * .15f, r.center.y) + origin()) }
                tap("look157_$k"); wait("look_back157"); shot("243_look_${k}_$e"); tap("look_back157") }
            tap("look157_close157"); assertTrue(!has("look157"))
        }
        assertEquals("nothing was marked by scrolling", 0, hits(id).size)
    }
}
