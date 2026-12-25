package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.karlagathon.signumpdf.scan.Flatten174
import android.content.pm.ActivityInfo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.karlagathon.signumpdf.scan.ScanSession
import io.github.karlagathon.signumpdf.scan.ScannerProvider
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 1.7.4: the flattening model really runs on the device and gives a page of the asked size. */
@RunWith(AndroidJUnit4::class)
class Flat174Test {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val ctx get() = instr.targetContext
    private val instr get() = InstrumentationRegistry.getInstrumentation()

    /** a sheet with bent top and bottom edges on a dark table */
    private fun bent(): Bitmap {
        val b = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888); val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.rgb(60, 45, 30))
        p.color = Color.rgb(235, 233, 228)
        c.drawPath(Path().apply { moveTo(100f, 150f); quadTo(450f, 60f, 800f, 150f); lineTo(800f, 1050f); quadTo(450f, 960f, 100f, 1050f); close() }, p)
        p.color = Color.rgb(25, 25, 25); p.style = Paint.Style.STROKE; p.strokeWidth = 12f
        for (line in 0 until 10) { val y = 260f + line * 65; c.drawPath(Path().apply { moveTo(170f, y); quadTo(450f, y - 80, 730f, y) }, p) }
        return b
    }

    @Test fun a_bent_page_goes_through_the_model() {
        val f = File(instr.targetContext.cacheDir, "uvdoc-test.onnx")
        instr.context.assets.open("models/uvdoc.onnx").use { input -> f.outputStream().use { input.copyTo(it) } }
        Flatten174.testModel = f.path
        try {
            val photo = bent()
            val net = Flatten174.net(instr.targetContext, "test-bent") { photo.copy(Bitmap.Config.ARGB_8888, false) }
            assertEquals(2 * Flatten174.GRID_W * Flatten174.GRID_H, net.size)
            val flat = Flatten174.apply(photo, net, 700, 900)
            assertEquals(700, flat.width); assertEquals(900, flat.height)
            // the middle of the flat page is paper, not table
            assertTrue(Color.red(flat.getPixel(350, 30)) > 180)
        } finally { Flatten174.testModel = null }
    }

    private fun ui(block: () -> Unit) { instr.runOnMainSync(block); rule.waitForIdle() }
    private fun has(tag: String) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        rule.waitUntil(40_000) { rule.openMoreFor(tag); has(tag) }
        runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }
        rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.waitForIdle()
    }
    /** waits for the new picture, keeps a screenshot and gives back the part with the page */
    private fun shot(name: String): Bitmap {
        rule.waitUntil(90_000) { !has("scan160_wait") }; rule.waitForIdle(); Thread.sleep(1500)
        val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
        val all = checkNotNull(instr.uiAutomation.takeScreenshot())
        File(dir, "$name.png").outputStream().use { all.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val r = rule.onAllNodesWithTag("scan_expand_preview", useUnmergedTree = true).fetchSemanticsNodes()[0].boundsInWindow
        return Bitmap.createBitmap(all, r.left.toInt().coerceAtLeast(0), r.top.toInt().coerceAtLeast(0), r.width.toInt().coerceAtMost(all.width - r.left.toInt()), r.height.toInt().coerceAtMost(all.height - r.top.toInt()))
    }
    private fun turn(land: Boolean) { ui { App.activity?.requestedOrientation = if (land) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }; Thread.sleep(3000); rule.waitForIdle() }

    @Test fun b_the_button_under_more_flattens_and_undoes() {
        val model = File(ctx.cacheDir, "uvdoc-test.onnx")
        instr.context.assets.open("models/uvdoc.onnx").use { input -> model.outputStream().use { input.copyTo(it) } }
        Flatten174.testModel = model.path
        try {
            ui { ScanSession.clear(ctx) }
            val page = ScanSession.newFile(ctx, "paper")
            bent().let { b -> page.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) } }
            ScanSession.save(ctx, listOf(ScanSession.Page(page.absolutePath, filter = "ORIGINAL")), ScannerProvider.SIGNUM)
            ui { App.home(); App.go(Screen.Scan) }
            rule.waitUntil(40_000) { has("scan_expand_preview") }; Thread.sleep(1500)
            for (land in listOf(false, true)) {
                turn(land)
                tap("scan149_tool_flat")
                tap("scan149_tool_flat_on")
                rule.waitUntil(20_000) { ScanSession.load(ctx)[0].flat }
                val flat = shot("900_flat_" + if (land) "land" else "port")
                tap("scan149_tool_flat_off")
                rule.waitUntil(20_000) { !ScanSession.load(ctx)[0].flat }
                val bent = shot("901_bent_" + if (land) "land" else "port")
                assertTrue("the picture did not change", !flat.sameAs(bent))
                tap("scan149_panel_back")
            }
        } finally {
            Flatten174.testModel = null
            turn(false)
            ui { App.home(); ScanSession.clear(ctx) }
        }
    }
}
