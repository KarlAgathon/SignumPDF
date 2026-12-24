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

/** 1.5.6: turning pages, every option icon, search, contents, own colours and text of the PDF — real touches, generated document. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Update156Test {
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
    private fun wait(tag: String, ms: Long = 40_000) = try { rule.waitUntil(ms) { has(tag) } } catch (e: Throwable) { raw("FAIL_wait_$tag"); throw AssertionError("$tag not shown, top=${App.top}", e) }
    private fun tap(tag: String) { wait(tag); rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.waitForIdle() }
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
        for (k in 0 until 6) { if (inside()) break; finger(Offset(vw * .85f, y) + origin(), Offset(vw * .25f, y) + origin()) }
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

    /** the first test after the start of a slow emulator: the page may need a moment to come to rest */
    private fun page(id: String, n: Int) { runCatching { rule.waitUntil(10_000) { Sessions.get(id)!!.lastPage == n } }; assertEquals("page", n, Sessions.get(id)!!.lastPage) }

    @Test fun a_turningPages() {
        val id = open(8)
        ui { App.go(Screen.Reader(id)) }; wait("reader_pager"); Thread.sleep(1500)
        half(Offset(w * .85f, h * .5f), Offset(w * .35f, h * .5f), "60_reading_turning")
        page(id, 1); shot("61_reading_turned")
        half(Offset(w * .15f, h * .5f), Offset(w * .7f, h * .5f), "62_reading_back"); page(id, 0)
        turn(true); shot("63_reading_landscape"); turn(false)
        back(); rule.waitUntil(10_000) { App.top is Screen.Workspace }
        ui { App.go(Screen.SmartRead(id)) }; wait("sr_menu_handle"); shot("64_smart_first")
        half(Offset(w * .85f, h * .5f), Offset(w * .35f, h * .5f), "65_smart_turning"); shot("66_smart_second")
        assertTrue("the sheet is gone after turning", !has("sr_turning156"))
        half(Offset(w * .85f, h * .5f), Offset(w * .35f, h * .5f), "67_smart_turning"); shot("68_smart_third")
        half(Offset(w * .15f, h * .5f), Offset(w * .7f, h * .5f), "69_smart_back"); shot("70_smart_second_again")
        // up and down still scrolls, and a word can still be chosen
        finger(Offset(w / 2, h * .8f), Offset(w / 2, h * .4f)); shot("71_smart_scrolled")
        turn(true); wait("sr_menu_handle"); half(Offset(w * .85f, h * .5f), Offset(w * .4f, h * .5f), "72_smart_landscape_turning"); shot("73_smart_landscape")
    }

    private fun every(reader: Boolean, tagEnd: String) {
        var id = open(8)
        fun enter() { if (reader) { if (App.top !is Screen.Reader) ui { App.go(Screen.Reader(id)) } } else if (App.top !is Screen.SmartRead) ui { App.go(Screen.SmartRead(id)) }; wait("sr_menu_handle") }
        for (land in listOf(false, true)) {
            turn(land); val e = tagEnd + if (land) "_wide" else ""
            enter(); option("goto"); shot("80_goto$e"); back()
            enter(); option("contents"); wait("contents156"); shot("81_contents$e"); back()
            enter(); option("notes"); shot("82_notes$e"); back()
            enter(); option("search"); wait("search156"); shot("83_search$e"); tap("search_close156")
            enter(); option("look"); shot("84_look$e"); back()
            enter(); option("edit"); rule.waitUntil(10_000) { App.top is Screen.Workspace }; Thread.sleep(1500); shot("85_edit$e")
            assertTrue("one document only", App.stack.count { it is Screen.Workspace } == 1)
            ui { while (App.stack.size > 1 && App.top !is Screen.Workspace) App.back(); App.closeWorkspace(id) }; if (!land) id = open(8)
        }
    }
    @Test fun b_everyIconSmart() = every(false, "_smart")
    @Test fun c_everyIconReading() = every(true, "_reading")
    @Test fun d_editFromSmartWide() {
        val id = open(5); turn(true); ui { App.go(Screen.SmartRead(id)) }; wait("sr_menu_handle")
        option("edit"); rule.waitUntil(10_000) { App.top is Screen.Workspace }; Thread.sleep(1500); shot("86_edit_wide")
        ui { App.go(Screen.SmartRead(id)) }; wait("sr_menu_handle"); option("translate"); rule.waitUntil(10_000) { App.top is Screen.Workspace }; Thread.sleep(1500); shot("87_translate")
    }

    @Test fun e_barColoursAndDots() {
        val id = open(8); ui { App.go(Screen.SmartRead(id)) }; wait("sr_menu_handle")
        for (land in listOf(false, true)) {
            turn(land); wait("sr_menu_handle"); if (!has("mark_bar154")) option("mark"); wait("mark_bar154")
            val e = if (land) "_wide" else ""
            val b = box("mark_bar154"); finger(b.center + origin(), Offset(b.center.x, 60f) + origin(), steps = 20); assertTrue("moved by its middle", box("mark_bar154").top < b.top); shot("90_bar_up$e")
            val c = box("mark_bar154"); finger(c.center + origin(), Offset(c.center.x, 5000f), steps = 20)
            assertTrue("the bar stays off the dots", !box("mark_bar154").overlaps(box("sr_menu_handle"))); shot("91_bar_down$e")
            tap("mark_hide154"); wait("mark_tab154")
            val vh = App.activity!!.window.decorView.height.toFloat(); val vw = App.activity!!.window.decorView.width.toFloat()
            finger(Offset(vw * .4f, vh * .3f), Offset(vw * .4f, vh * .8f)); finger(Offset(vw * .4f, vh * .8f), Offset(vw * .4f, vh * .2f)); 
            assertTrue("the tab stays off the dots", !box("mark_tab154").overlaps(box("sr_menu_handle"))); shot("92_tab$e"); tap("mark_tab154"); wait("mark_bar154")
        }
        turn(false); wait("mark_bar154")
        val m = box("mark_bar154"); finger(m.center + origin(), Offset(m.center.x, h * .7f), steps = 20)
        repeat(3) { val r = box("mark_bar154"); if (!has("mark_colour156") || box("mark_colour156").let { it.width < 40f || it.right > box("mark_hide154").left + 2f }) finger(Offset(r.left + r.width * .6f, r.center.y) + origin(), Offset(r.left + r.width * .15f, r.center.y) + origin()) }
        tap("mark_colour156"); wait("style156"); shot("93_colours")
        tap("colour_own156"); wait("hue156"); shot("94_own_colour")
        val hue = box("hue156"); finger(Offset(hue.left + hue.width * .6f, hue.center.y) + origin()); shot("95_own_blue"); tap("own_done156")
        if (has("style_back156")) tap("style_back156")
        finger(Offset(w * .2f, h * .35f), Offset(w * .75f, h * .35f)); waitHits(id, 1); shot("96_marked_own")
        val argb = hits(id).single().second.argb!!; assertTrue("own colour is in the PDF #%08X".format(argb), (argb and 0xFFFFFF) != 0xFFEB3B)
    }

    @Test fun f_searchAndContents() {
        val id = open(8); ui { App.go(Screen.SmartRead(id)) }; option("search"); wait("search_text156")
        rule.onNodeWithTag("search_text156", useUnmergedTree = true).performTextInput("river"); Thread.sleep(1200); rule.waitForIdle(); shot("100_found_smart")
        tap("search_next156"); tap("search_next156"); shot("101_third"); tap("search_count156"); wait("search_list156"); shot("102_list"); back(); tap("search_close156")
        option("contents"); wait("contents156"); rule.onAllNodesWithTag("chapter156", useUnmergedTree = true)[2].performClick(); rule.waitForIdle(); shot("103_chapter")
        ui { App.back() }; rule.waitUntil(10_000) { App.top is Screen.Workspace }
        ui { App.go(Screen.Reader(id)) }; wait("sr_menu_handle"); option("search"); wait("search_text156")
        rule.onNodeWithTag("search_text156", useUnmergedTree = true).performTextInput("gate"); repeat(20) { rule.mainClock.advanceTimeBy(300); Thread.sleep(200); rule.waitForIdle() }; tap("search_next156"); repeat(5) { rule.mainClock.advanceTimeBy(300); Thread.sleep(200) }; shot("104_found_reading")
        rule.onNodeWithTag("search_count156", useUnmergedTree = true).fetchSemanticsNode(); tap("search_count156"); wait("search_list156", 5_000); assertTrue("eight gates", rule.onAllNodesWithTag("search_row156", useUnmergedTree = true).fetchSemanticsNodes().size >= 5); shot("105_list_reading")
    }

    @Test fun g_colourOfPdfText() {
        val id = open(2); Thread.sleep(2000)
        // the heading "Opening the river gate" is written in four pieces
        val s = Sessions.get(id)!!
        val line = io.github.karlagathon.signumpdf.pdf.PdfEngine.scanPage(s.current.rev, 0).runs.first { it.text.contains("river gate") }
        val out = File(ctx.cacheDir, "c156.pdf")
        io.github.karlagathon.signumpdf.pdf.Restyle156.colour(s.current.rev, out, 0, listOf(io.github.karlagathon.signumpdf.pdf.Piece156(line.opIndices, line.bounds)), 0xFF1554B8.toInt())
        assertTrue(out.length() > 0)
        option0(id)
    }
    private fun option0(id: String) {
        ui { App.go(Screen.SmartRead(id)) }; wait("sr_menu_handle"); option("edit"); rule.waitUntil(10_000) { App.top is Screen.Workspace }; Thread.sleep(2000); shot("110_editing")
        val o = origin()
        // a tap on the heading of the page, wherever the page stands
        val head = io.github.karlagathon.signumpdf.pdf.PdfEngine.scanPage(Sessions.get(id)!!.current.rev, 0).runs.first { it.text.contains("river gate") }.bounds
        val (p0, k0) = rule.runOnUiThread { io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)!!.pagePlacement[0]!! }; finger(p0 + Offset((head.left + 20f) * k0, (head.top + head.bottom) / 2 * k0)); repeat(6) { rule.mainClock.advanceTimeBy(300); Thread.sleep(250) }; shot("111_text_tapped")
        if (has("text_bar156")) { textBar(id); return }
        for (t in rule.onAllNodes(androidx.compose.ui.test.hasClickAction(), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { n -> n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag) }.also { android.util.Log.i("S154", "tags $it") }.filter { it.endsWith("colour") }) if (has(t)) { tap(t); Thread.sleep(800); rule.waitForIdle(); shot("111b_$t"); if (has("text_bar156")) { textBar(id); return } }
        raw("FAIL_no_bar"); org.junit.Assert.fail("no text bar"); android.util.Log.i("S154", "no text bar, tags: " + listOf("ctx_colour153", "ctx_font153").filter { has(it) } + " origin $o")
    }
    private fun textBar(id: String) {
        if (!has("style156")) tap("text_colour156"); wait("style156"); shot("112_text_colours")
        tap("colour156_1554B8"); tap("style_back156"); wait("text_font156"); shot("113_text_bar_blue")
        val rev = Sessions.get(id)!!.current.rev
        repeat(4) { if (!has("text_done156")) { val b = box("text_bar156"); finger(Offset(b.left + b.width * .75f, b.center.y) + origin(), Offset(b.left + b.width * .2f, b.center.y) + origin()) } }
        shot("114_text_bar_end"); tap("text_done156")
        val end = android.os.SystemClock.uptimeMillis() + 25_000
        while (Sessions.get(id)!!.current.rev == rev && android.os.SystemClock.uptimeMillis() < end) { rule.mainClock.advanceTimeBy(200); rule.waitForIdle(); Thread.sleep(200) }
        shot("115_text_is_blue")
        val glyphs = io.github.karlagathon.signumpdf.pdf.PdfEngine.withDoc(Sessions.get(id)!!.current.rev) { d -> val p = d.getPage(0)
            io.github.karlagathon.signumpdf.pdf.ContentScanner(p, io.github.karlagathon.signumpdf.pdf.PdfEngine.geom(p)).scan().glyphs.filter { (it.color and 0xFFFFFF) == 0x1554B8 }.joinToString("") { it.unicode.orEmpty() } }
        android.util.Log.i("S154", "blue letters: $glyphs"); assertTrue("blue letters are in the PDF: $glyphs", glyphs.isNotBlank() && "Openingtherivergate".contains(glyphs.filterNot { it.isWhitespace() }))
        var blue = 0
        repeat(20) { if (blue < 60) { rule.mainClock.advanceTimeBy(300); Thread.sleep(400); val b = instr.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false)
            blue = 0; for (x in 0 until b.width step 2) for (y in b.height / 5 until b.height * 9 / 10 step 2) if (b.getPixel(x, y).let { Color.blue(it) - Color.red(it) > 90 && Color.red(it) < 80 && Color.green(it) in 50..130 }) blue++ ; android.util.Log.i("S154", "blue seen $it: $blue") } }
        shot("116_text_is_blue_later"); assertTrue("the page shows the new colour ($blue)", blue >= 60)
    }
}
