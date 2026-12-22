package io.github.karlagathon.signumpdf

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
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
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.RecentDoc
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 1.5.5: the start screen with generated documents (nothing personal in them). */
@RunWith(AndroidJUnit4::class)
class Home155Test {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private val ctx get() = instr.targetContext
    private fun ui(block: () -> Unit) { instr.runOnMainSync(block); rule.waitForIdle() }
    private fun shot(name: String) {
        rule.waitForIdle(); Thread.sleep(1500)
        val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
        val scale = if (ctx.resources.configuration.fontScale > 1.1f) "_big" else ""
        instr.uiAutomation.takeScreenshot()?.let { b -> File(dir, "$name$scale.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    private fun doc(name: String, pages: Int): RecentDoc {
        val f = File(ctx.filesDir, name)
        PDDocument().use { d ->
            repeat(pages) { n -> val p = PDPage(PDRectangle.A4); d.addPage(p)
                PDPageContentStream(d, p).use { c ->
                    c.beginText(); c.setFont(PDType1Font.HELVETICA_BOLD, 26f); c.newLineAtOffset(60f, 770f); c.showText(name.removeSuffix(".pdf")); c.endText()
                    repeat(28) { l -> c.beginText(); c.setFont(PDType1Font.HELVETICA, 12f); c.newLineAtOffset(60f, 735f - l * 18f); c.showText("Line ${l + 1} of page ${n + 1} with some ordinary words in it"); c.endText() }
                } }
            d.save(f)
        }
        return RecentDoc(Uri.fromFile(f).toString(), name, f.length(), "application/pdf", System.currentTimeMillis(), f.absolutePath)
    }

    @Test fun a_startScreen() {
        val read = doc("RIVER HANDBOOK.pdf", 92); val fav = listOf(doc("BLANK FORM TRAVEL.pdf", 1), doc("Bill.pdf", 1), doc("Minutes of the meeting.pdf", 2))
        ui {
            App.home()
            Prefs.addRecent(read); Prefs.setPagePosition(read.uri, 34); Prefs.setPageCount151(read.uri, 92)
            fav.take(1).forEach { Prefs.setFavoriteDoc(it, true) }
        }
        rule.waitUntil(20_000) { rule.onAllNodesWithTag("home_fav_0", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        fun b(tag: String) = rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        shot("50_home")
        assertEquals("a favourite is as wide as a big button", b("home_open").width, b("home_fav_0").width, 2f)
        assertEquals("in one line with the buttons", b("home_open").left, b("home_fav_0").left, 2f)
        assertTrue("the card is low", b("home_continue151").height < b("home_open").height * .75f)
        ui { fav.drop(1).forEach { Prefs.setFavoriteDoc(it, true) } }
        shot("51_home_three")
        ui { App.activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }; Thread.sleep(2500); shot("52_home_landscape")
        ui { App.activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }; Thread.sleep(2500)
        rule.onNodeWithTag("home_continue151", useUnmergedTree = true).performClick()
        rule.waitUntil(30_000) { App.top is Screen.Workspace }
        ui { App.home(); fav.forEach { Prefs.setFavoriteDoc(it, false) } }
    }
}
