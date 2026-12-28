package io.github.karlagathon.signumpdf

import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 1.8.3: a real finger and the real clock, without the test clock of Compose (it moves lists on a thread of its own, which no phone does). A book of 200
 * pages is flung, pinched, turned and read for minutes; every crash ends the process and with it this test.
 */
@RunWith(AndroidJUnit4::class)
class Real183Test {
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private val ctx get() = instr.targetContext
    private fun say(t: String) { android.util.Log.i("SIGNUMTEST", t); File(File(ctx.filesDir, "screens").apply { mkdirs() }, "real183.txt").appendText("$t\n") }
    private fun shot(n: String) { instr.uiAutomation.takeScreenshot()?.let { b -> File(File(ctx.filesDir, "screens").apply { mkdirs() }, "$n.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } } }
    private fun <T> on(run: () -> T): T { var r: T? = null; instr.runOnMainSync { r = run() }; @Suppress("UNCHECKED_CAST") return r as T }
    private fun until(what: String, ms: Long = 120_000, ok: () -> Boolean) { val end = SystemClock.uptimeMillis() + ms; while (!on(ok)) { assertTrue("$what, top=${App.top}", SystemClock.uptimeMillis() < end); Thread.sleep(40) } }

    private fun send(t0: Long, what: Int, p: List<Offset>) {
        val props = Array(p.size) { i -> MotionEvent.PointerProperties().apply { id = i; toolType = MotionEvent.TOOL_TYPE_FINGER } }; val at = Array(p.size) { i -> MotionEvent.PointerCoords().apply { x = p[i].x; y = p[i].y; pressure = 1f; size = 1f } }
        MotionEvent.obtain(t0, SystemClock.uptimeMillis(), what, p.size, props, at, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0).also { instr.uiAutomation.injectInputEvent(it, true); it.recycle() } }
    private fun swipe(a: Offset, b: Offset, steps: Int = 6) { val t = SystemClock.uptimeMillis(); send(t, MotionEvent.ACTION_DOWN, listOf(a)); for (i in 1..steps) { Thread.sleep(8); send(t, MotionEvent.ACTION_MOVE, listOf(a + (b - a) * (i / steps.toFloat()))) }; send(t, MotionEvent.ACTION_UP, listOf(b)) }
    private fun pinch(m: Offset, from: Float, to: Float) { val t = SystemClock.uptimeMillis(); fun p(d: Float) = listOf(m - Offset(d, d * .3f), m + Offset(d, d * .3f)); send(t, MotionEvent.ACTION_DOWN, p(from).take(1)); send(t, MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), p(from))
        for (i in 1..10) { Thread.sleep(8); send(t, MotionEvent.ACTION_MOVE, p(from + (to - from) * i / 10)) }; send(t, MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), p(to)); send(t, MotionEvent.ACTION_UP, p(to).take(1)) }

    private fun book(): File { val f = File(ctx.cacheDir, "real_200.pdf"); if (f.length() > 0) return f
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
        com.tom_roush.pdfbox.pdmodel.PDDocument().use { d -> for (p in 1..200) { val page = com.tom_roush.pdfbox.pdmodel.PDPage(com.tom_roush.pdfbox.pdmodel.common.PDRectangle.A4); d.addPage(page)
            com.tom_roush.pdfbox.pdmodel.PDPageContentStream(d, page).use { c -> val font = com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA; c.beginText(); c.setFont(font, 20f); c.newLineAtOffset(50f, 780f); c.showText("Kapitel $p"); c.setFont(font, 11f); c.setLeading(16f)
                for (l in 1..42) { c.newLine(); c.showText("Seite $p Zeile $l: der Mieter zahlt die Miete im Voraus und haelt die Ruhezeiten ein.") }; c.endText() } }; d.save(f) }; return f }

    private fun play(name: String, seconds: Int, up: Boolean) {
        val end = SystemClock.uptimeMillis() + seconds * 1000L; val r = java.util.Random(name.hashCode().toLong()); var n = 0
        while (SystemClock.uptimeMillis() < end) { val w = ctx.resources.displayMetrics.widthPixels.toFloat(); val h = ctx.resources.displayMetrics.heightPixels.toFloat(); n++
            val x = w * (.35f + .3f * r.nextFloat())
            when { n % 23 == 0 -> { pinch(Offset(w / 2, h / 2), 60f, w * .3f); Thread.sleep(120); swipe(Offset(w * .6f, h * .5f), Offset(w * .4f, h * .4f)); pinch(Offset(w / 2, h / 2), w * .3f, 50f) }
                n % 41 == 0 -> on { App.activity?.requestedOrientation = if (n % 82 == 0) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
                up -> { val back = n % 40 > 28; swipe(Offset(x, h * if (back) .25f else .75f), Offset(x, h * if (back) .8f else .15f), 3 + r.nextInt(5)); if (n % 3 == 0) Thread.sleep(60L + r.nextInt(300)) }
                else -> { val back = n % 40 > 28; swipe(Offset(w * if (back) .15f else .85f, h * .5f), Offset(w * if (back) .85f else .15f, h * .5f), 5); Thread.sleep(120L + r.nextInt(300)) } } }
        say("$name: $n pulls in $seconds s, top=${on { App.top }}, heap ${Runtime.getRuntime().let { (it.totalMemory() - it.freeMemory()) / 1048576 }} MB")
    }

    @Test fun a_realFinger() {
        ActivityScenario.launch(MainActivity::class.java).use {
            Thread.sleep(4000); val f = book(); var id = ""
            repeat(2) { round -> id = ""
                on { App.home(); App.openFile(f, "Buch.pdf") { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }; until("opened") { id.isNotEmpty() && App.busy == null }; Thread.sleep(1500)
                assertEquals(200, on { Sessions.get(id)!!.geoms.size }); play("document $round", 150, true); shot("r${round}_document"); assertTrue("still in the document or a view of it: ${App.top}", on { App.stack.any { it is Screen.Workspace } })
                on { while (App.top !is Screen.Workspace) App.back(); App.go(Screen.SmartRead(id)) }; until("smart") { Sessions.get(id)?.smart183() != null }; Thread.sleep(1500); play("smart $round", 90, true); shot("r${round}_smart")
                on { while (App.top !is Screen.Workspace && App.stack.size > 1) App.back(); App.go(Screen.Reader(id)) }; Thread.sleep(1500); play("reading $round", 60, false); shot("r${round}_reading")
                on { App.activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT; App.closeWorkspace(id); Sessions.close(id); App.home() }; Thread.sleep(1500) } }
    }
}
