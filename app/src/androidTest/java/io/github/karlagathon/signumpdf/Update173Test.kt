package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.scan.SignumD
import io.github.karlagathon.signumpdf.ui.scan.SignumDAsk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.unit.dp
import java.io.File

/** 1.7.3 test: Signum D really runs in its own process, and when that process dies the app lives and switches the filter off. */
@RunWith(AndroidJUnit4::class)
class Update173Test {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private fun has(tag: String) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** a grey sheet with a shadow on one side and black bars for text */
    private fun page(): Bitmap {
        val b = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888); val c = Canvas(b); val p = Paint()
        for (x in 0 until 900) { val v = 130 + x * 70 / 900; p.color = Color.rgb(v, v, v - 8); c.drawRect(x.toFloat(), 0f, x + 1f, 1200f, p) }
        p.color = Color.rgb(30, 30, 30)
        for (line in 0 until 14) c.drawRect(120f, 150f + line * 60, 700f, 172f + line * 60, p)
        return b
    }

    private fun giveModel() {
        val f = File(instr.targetContext.cacheDir, "signumd-test.onnx")
        instr.context.assets.open("models/signumd.onnx").use { input -> f.outputStream().use { input.copyTo(it) } }
        SignumD.testModel = f.path
    }

    @Test fun a_model_cleans_the_page() {
        giveModel()
        SignumD.enable(ScanFilter.WHITEBOARD)
        val source = page()
        val out = SignumD.run(source)
        assertNotNull("model process gave no picture", out)
        assertEquals(source.width, out!!.width); assertEquals(source.height, out.height)
        assertTrue("paper did not get lighter", Color.red(out.getPixel(60, 80)) > Color.red(source.getPixel(60, 80)) + 40)
        assertTrue("text got lost", Color.red(out.getPixel(400, 160)) < 110)
        // 1.7.4: the shadowed side and the light side are the same white
        for (x in listOf(60, 840)) assertTrue("paper is not white at $x: ${Color.red(out.getPixel(x, 80))}", Color.red(out.getPixel(x, 80)) > 244)
        android.util.Log.i("SIGNUMD", SignumD.report())
    }

    @Test fun b_dead_model_process_switches_the_filter_off() {
        giveModel()
        Prefs.setScanStartFilter("DOCUMENT", ScanFilter.SIGNUM_D.name)
        SignumD.enable(ScanFilter.WHITEBOARD)
        SignumD.dieNextRun = true
        assertNull(SignumD.run(page()))
        assertTrue(SignumD.blocked)
        assertEquals("WHITEBOARD", Prefs.scanStartFilter("DOCUMENT"))
        rule.waitUntil(20_000) { has("signumd_off") }
        instr.runOnMainSync { SignumD.seen() }; rule.waitForIdle()
        assertFalse(has("signumd_off"))
        // switched on again by the user it works again
        SignumD.enable(ScanFilter.WHITEBOARD)
        assertNotNull(SignumD.run(page()))
    }

    /** 1.7.4: a page is computed once; asked again it is taken from the memory, also without a living model process */
    @Test fun f_a_page_is_computed_once() {
        giveModel()
        SignumD.enable(ScanFilter.WHITEBOARD)
        val name = "test-page-${System.nanoTime()}"
        val first = SignumD.run(page(), name)!!
        SignumD.dieNextRun = true
        val again = SignumD.run(page(), name)
        assertNotNull("computed a second time", again)
        assertTrue("another picture came back", first.sameAs(again))
        assertFalse(SignumD.blocked)
        // another size of the same page uses what the model already said and stays close to the first
        SignumD.dieNextRun = false
        val small = SignumD.run(Bitmap.createScaledBitmap(page(), 450, 600, true), name)!!
        assertTrue(kotlin.math.abs(Color.red(small.getPixel(30, 40)) - Color.red(first.getPixel(60, 80))) < 14)
    }

    @Test fun d_printed_band_stays_dark() {
        val b = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888); val c = Canvas(b); val p = Paint()
        c.drawColor(Color.rgb(195, 190, 185))
        p.color = Color.rgb(25, 25, 25); c.drawRect(0f, 1080f, 900f, 1200f, p)
        c.drawRect(200f, 400f, 700f, 440f, p)
        p.color = Color.WHITE; c.drawRect(300f, 1125f, 600f, 1150f, p)
        check(io.github.karlagathon.signumpdf.scan.OpenCvScanner.initialize())
        val out = io.github.karlagathon.signumpdf.scan.OpenCvScanner.enhance(b, ScanFilter.WHITEBOARD).bitmap
        assertTrue("paper is not white", Color.red(out.getPixel(100, 200)) > 235)
        for (x in listOf(40, 200, 850)) assertTrue("the band was bleached at $x", Color.red(out.getPixel(x, 1100)) < 110)
        assertTrue("the white writing on the band is gone", Color.red(out.getPixel(450, 1137)) > 200)
    }

    @Test fun e_coloured_header_and_side_band_stay() {
        check(io.github.karlagathon.signumpdf.scan.OpenCvScanner.initialize())
        for (side in listOf(false, true)) {
            val b = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888); val c = Canvas(b); val p = Paint()
            c.drawColor(Color.rgb(195, 190, 185))
            p.color = if (side) Color.rgb(20, 30, 60) else Color.rgb(190, 40, 40)
            if (side) c.drawRect(0f, 0f, 90f, 1200f, p) else c.drawRect(0f, 0f, 900f, 110f, p)
            val out = io.github.karlagathon.signumpdf.scan.OpenCvScanner.enhance(b, ScanFilter.WHITEBOARD).bitmap
            val at = if (side) out.getPixel(45, 600) else out.getPixel(700, 55)
            assertTrue("band was washed out (side=$side)", if (side) Color.red(at) < 90 else Color.green(at) < 90)
            assertTrue("paper is not white", Color.red(out.getPixel(500, 700)) > 235)
        }
    }

    @Test fun c_warning_before_it_is_chosen() {
        var chosen = false
        instr.runOnMainSync { SignumDAsk.ask(ScanFilter.WHITEBOARD) { chosen = true } }
        rule.waitUntil(20_000) { has("signumd_warning") }
        instr.runOnMainSync { SignumDAsk.close() }; rule.waitForIdle()
        assertFalse(chosen)
        assertFalse(has("signumd_warning"))
    }

    /** the panel under a card in every state, upright and lying: nothing cut; the pictures are looked at */
    @Test fun f_card_panel() {
        val ctx = instr.targetContext
        for (land in listOf(false, true)) {
            instr.runOnMainSync { rule.activity.requestedOrientation = if (land) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
            Thread.sleep(3000); rule.waitForIdle()
            for ((n, state) in io.github.karlagathon.signumpdf.ui.scan.Panel173.entries.withIndex()) {
                instr.runOnMainSync { rule.activity.setContent { io.github.karlagathon.signumpdf.ui.theme.SignumTheme { androidx.compose.runtime.key(n, land) {
                    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.DarkGray).systemBarsPadding()) {
                        androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.weight(1f))
                        io.github.karlagathon.signumpdf.ui.scan.IdPanel173(state, io.github.karlagathon.signumpdf.ui.scan.ScanKind.CARD, false, .5f, "Tap the button to take the picture", {},
                            androidx.compose.ui.Modifier.fillMaxWidth().height(if (land) 92.dp else 144.dp))
                    } } } } }
                Thread.sleep(900); rule.waitForIdle()
                assertTrue("no line in $state", has("cam_hint"))
                val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
                instr.uiAutomation.takeScreenshot()?.let { b -> File(dir, "960_panel_${state.name}${if (land) "_land" else ""}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            }
        }
    }
}

