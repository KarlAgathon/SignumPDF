package io.github.karlagathon.signumpdf

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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

/** 1.5.4: Smart Read and the marking bar with real touches on a generated document (nothing personal in it). */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class SmartRead154Test {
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
        val f = File(ctx.cacheDir, "signum_154_$pages.pdf")
        val words = "The river keeps its own calendar and the people along the bank have learned to read it slowly over many years".split(" ")
        PDDocument().use { d ->
            val pic = Bitmap.createBitmap(600, 300, Bitmap.Config.ARGB_8888).also { b -> Canvas(b).apply { drawColor(Color.rgb(60, 90, 120)); drawCircle(300f, 150f, 110f, Paint().apply { color = Color.rgb(230, 200, 120) }) } }
            val img = LosslessFactory.createFromImage(d, pic)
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
                    if (n % 3 == 0) c.drawImage(img, 60f, y - 200f, 400f, 200f)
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

    @Test fun a_readingOptionsAndMarks() {
        val id = open(12)
        ui { App.go(Screen.SmartRead(id)) }
        wait("sr_menu_handle"); shot("01_reading")
        finger(Offset(w / 2, h * .45f)); assertTrue("a tap on the text hides the dots", !has("sr_menu_handle")); shot("02_dots_hidden")
        finger(Offset(w / 2, h * .45f)); wait("sr_menu_handle")
        tap("sr_menu_handle"); rule.onNodeWithTag("sr_opt_close", useUnmergedTree = true).assertIsDisplayed(); shot("03_options")
        val row = rule.onNodeWithTag("sr_opt_close", useUnmergedTree = true).fetchSemanticsNode().boundsInWindow.center + origin()
        finger(Offset(w * .9f, row.y), Offset(w * .1f, row.y)); shot("04_options_scrolled")
        back(); rule.waitForIdle(); if (has("sr_options154")) raw("FAIL_options_after_back"); assertTrue("Back closes the options, top=${App.top}", !has("sr_options154"))
        tap("sr_menu_handle"); tap("sr_opt_contents"); wait("contents156"); shot("05_contents")
        rule.onAllNodesWithTag("chapter156", useUnmergedTree = true)[2].performClick(); rule.waitForIdle(); shot("06_after_chapter")
        wait("sr_menu_handle"); tap("sr_menu_handle")
        val again = rule.onNodeWithTag("sr_opt_close", useUnmergedTree = true).fetchSemanticsNode().boundsInWindow.center + origin()
        repeat(5) { if (!has("sr_opt_mark") || rule.onNodeWithTag("sr_opt_mark", useUnmergedTree = true).fetchSemanticsNode().boundsInWindow.let { it.width < 40f || it.right > w }) finger(Offset(w * .8f, again.y), Offset(w * .35f, again.y)) }
        tap("sr_opt_mark"); wait("mark_bar154"); shot("07_mark_bar")
        // Mark opens with the highlighter already on
        finger(Offset(w * .2f, h * .35f), Offset(w * .75f, h * .35f)); waitHits(id, 1); shot("08_highlighted")
        tap("mark_UNDERLINE")
        finger(Offset(w * .2f, h * .55f), Offset(w * .75f, h * .55f)); waitHits(id, 2); shot("09_underlined")
        assertTrue("the tool stays on and the bar stays", has("mark_bar154"))
        val barY = { rule.onNodeWithTag("mark_bar154", useUnmergedTree = true).fetchSemanticsNode().boundsInWindow.top }
        val was = barY()
        finger(Offset(w / 2, h * .92f), Offset(w / 2, h * .80f), steps = 30)
        assertEquals("the bar stays where it is", was, barY(), 1f)
        assertEquals("up and down only scrolls", 2, hits(id).size); shot("10_bar_after_scroll")
        val at = rule.onNodeWithTag("mark_move154", useUnmergedTree = true).fetchSemanticsNode().boundsInWindow.center + origin()
        finger(at, Offset(at.x, h * .25f)); shot("11_bar_moved"); assertTrue("the bar was moved (${barY()})", barY() < h * .35f)
        tap("mark_hide154"); wait("mark_tab154"); shot("12_bar_hidden")
        tap("mark_tab154"); wait("mark_bar154")
        back(); rule.waitForIdle(); assertTrue(!has("mark_bar154"))
        finger(Offset(w * .4f, h * .45f), hold = 900); wait("mark_bar154"); shot("13_word_chosen")
        back(); back(); rule.waitForIdle()
        back(); rule.waitUntil(10_000) { App.top is Screen.Workspace }
        shot("14_back_in_document"); assertTrue("the document is on the page that was read (${Sessions.get(id)!!.lastPage})", Sessions.get(id)!!.lastPage >= 1); assertEquals(2, hits(id).size)
    }

    @Test fun b_landscapeAndLook() {
        val id = open(6)
        ui { App.go(Screen.SmartRead(id)) }
        wait("sr_menu_handle")
        ui { App.activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        Thread.sleep(3000); wait("sr_menu_handle"); tap("sr_menu_handle"); shot("20_landscape_options")
        tap("sr_opt_look"); wait("look157"); shot("21_landscape_look")
        back(); rule.waitForIdle()
        ui { App.activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        Thread.sleep(3000); wait("sr_menu_handle"); tap("sr_menu_handle")
        for (k in listOf("goto")) { tap("sr_opt_$k"); shot("22_$k"); back(); rule.waitForIdle() }
        shot("23_end")
    }

    @Test fun c_openingRing() {
        val id = open(120)
        android.util.Log.i("S154", "document open")
        rule.mainClock.autoAdvance = false
        instr.runOnMainSync { App.go(Screen.SmartRead(id)) }
        repeat(14) { k -> rule.mainClock.advanceTimeBy(400); Thread.sleep(400); android.util.Log.i("S154", "ring $k"); raw("30_ring_%02d".format(k)) }
        rule.mainClock.autoAdvance = true
        wait("sr_menu_handle", 120_000); shot("31_ring_done")
    }

    @Test fun d_markingInTheDocument() {
        val id = open(3); Thread.sleep(2500); shot("40_document")
        finger(Offset(w * .35f, h * .3f), hold = 900); shot("41_document_chosen")
        assertTrue("the marking bar comes with chosen text", has("mark_bar154"))
        tap("mark_HIGHLIGHT"); waitHits(id, 1); shot("42_document_marked")
        shot("43_bar_with_copy")
        // along a line of the second page with the tool on
        finger(Offset(w * .1f, h * .93f), Offset(w * .6f, h * .93f)); waitHits(id, 2); raw("44_right_after"); shot("44_document_line")
        val b = instr.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false)
        var inked = 0; for (x in 0 until b.width step 4) for (y in b.height / 3 until b.height * 9 / 10 step 4) if (b.getPixel(x, y).let { Color.red(it) < 200 && Color.blue(it) > 90 }) inked++
        assertTrue("the page is drawn after the mark ($inked)", inked > 1000)
    }
}
