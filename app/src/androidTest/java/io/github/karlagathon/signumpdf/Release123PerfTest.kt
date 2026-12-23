package io.github.karlagathon.signumpdf

import android.os.Bundle
import android.os.Debug
import android.os.SystemClock
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 1.2.3 item 13: a synthetic 120-page document on the emulator – open time, first page drawn, fast scrolling through
 * many pages, memory (PSS) before / after. Numbers are measured and reported, not targets; they go to the test log
 * as INSTRUMENTATION_STATUS perf_* lines.
 */
@RunWith(AndroidJUnit4::class)
class Release123PerfTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @org.junit.After fun thread() {
        // a rare "multithreaded access" message names a thread only by its number: here are the names and what they do
        val all = Thread.getAllStackTraces().entries.sortedBy { it.key.id }.joinToString("\n") { (t, s) -> "thread ${t.id} ${t.name} · ${s.take(6).joinToString(" < ") { it.className.substringAfterLast('.') + "." + it.methodName }}" }
        File(ctx.filesDir, "screens").apply { mkdirs() }.let { File(it, "threads.txt").writeText("test thread ${Thread.currentThread().id}\n$all") }
        all.lines().forEach { android.util.Log.i("SIGNUMTEST", it) }
    }
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private val ctx get() = instr.targetContext

    private fun report(key: String, value: String) {
        instr.sendStatus(0, Bundle().apply { putString("perf_$key", value) })
        File(ctx.filesDir, "screens").apply { mkdirs() }.let { File(it, "perf.txt").appendText("$key=$value\n") }
    }

    private fun bigPdf(pages: Int): File {
        val f = File(ctx.cacheDir, "perf-$pages.pdf")
        PDDocument().use { d ->
            val font = PdfEngine.fontStream().use { PDType0Font.load(d, it) }
            repeat(pages) { i ->
                val p = PDPage(PDRectangle.A4); d.addPage(p)
                PDPageContentStream(d, p).use { cs ->
                    for (line in 0 until 40) {
                        cs.beginText(); cs.setFont(font, 10f); cs.newLineAtOffset(50f, 800f - line * 19f)
                        cs.showText("Page ${i + 1} · line ${line + 1} · synthetic performance text Ćč Šš Žž Đđ"); cs.endText()
                    }
                    cs.addRect(50f, 40f, 495f, 2f); cs.fill()
                }
            }
            d.save(f)
        }
        return f
    }

    @Test fun largeDocumentOpenScrollMemory() {
        val file = bigPdf(120)
        report("test_thread", Thread.currentThread().let { "${it.id} ${it.name}" })
        report("pages", "120")
        report("file_kb", (file.length() / 1024).toString())
        System.gc(); SystemClock.sleep(500)
        report("pss_before_kb", Debug.getPss().toString())
        var id: String? = null
        val t0 = SystemClock.elapsedRealtime()
        instr.runOnMainSync { App.openFile(file, "Perf120.pdf") { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(60_000) { id != null && App.top is Screen.Workspace }
        val tOpen = SystemClock.elapsedRealtime() - t0
        rule.waitUntil(30_000) { rule.onAllNodesWithContentDescription("Page 1").fetchSemanticsNodes().isNotEmpty() }
        // first page bitmap: the renderer has the page cached
        rule.waitUntil(30_000) { Sessions.get(id!!)?.renderer?.cachedClosest(0, 640) != null }
        val tFirst = SystemClock.elapsedRealtime() - t0
        report("open_ms", tOpen.toString())
        report("first_page_ms", tFirst.toString())
        // finger scrolling (10 swipes) and jumping through the whole document in steps of 10 pages
        val ts = SystemClock.elapsedRealtime()
        repeat(10) { rule.onAllNodes(androidx.compose.ui.test.isRoot()).onFirst().performTouchInput { swipeUp(durationMillis = 200) }; rule.waitForIdle() }
        report("scroll_10_swipes_ms", (SystemClock.elapsedRealtime() - ts).toString())
        val tj = SystemClock.elapsedRealtime()
        for (p in 10..119 step 10) { rule.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToIndex(p); rule.waitForIdle() }
        rule.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToIndex(119); rule.waitForIdle()
        val tScroll = SystemClock.elapsedRealtime() - tj
        SystemClock.sleep(800)
        val reached = Sessions.get(id!!)?.lastPage ?: 0
        report("jump_through_120_pages_ms", tScroll.toString())
        report("scroll_reached_page", (reached + 1).toString())
        SystemClock.sleep(1500)
        report("pss_after_scroll_kb", Debug.getPss().toString())
        val rt = Runtime.getRuntime()
        report("java_heap_used_kb", ((rt.totalMemory() - rt.freeMemory()) / 1024).toString())
        report("java_heap_max_kb", (rt.maxMemory() / 1024).toString())
        assertTrue("reached the last pages (page ${reached + 1})", reached >= 100)
        instr.runOnMainSync { Sessions.close(id!!); App.home() }
        SystemClock.sleep(1500); System.gc(); SystemClock.sleep(500)
        report("pss_after_close_kb", Debug.getPss().toString())
    }
}
