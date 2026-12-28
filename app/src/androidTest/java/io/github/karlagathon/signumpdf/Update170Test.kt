package io.github.karlagathon.signumpdf

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import org.junit.Assert.assertEquals
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 1.7.0: every field of the new Settings opens and comes back; All tools keeps its four on top. */
@RunWith(AndroidJUnit4::class)
class Update170Test {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private val ctx get() = instr.targetContext
    private fun ui(block: () -> Unit) { instr.runOnMainSync(block); rule.waitForIdle() }
    private fun shot(name: String) {
        rule.waitForIdle(); Thread.sleep(900)
        val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
        instr.uiAutomation.takeScreenshot()?.let { b -> File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    private fun has(tag: String) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun wait(tag: String) = rule.waitUntil(40_000) { has(tag) }
    private fun turn(land: Boolean) {
        ui { App.activity!!.requestedOrientation = if (land) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        Thread.sleep(1800); rule.waitForIdle()
    }

    @Test fun a_settings() {
        val opened = listOf(R.string.appearance, R.string.nav_scan, R.string.t_edit, R.string.s170_saving, R.string.ai_summary, R.string.t_print,
            R.string.default_pdf_title, R.string.my_signatures, R.string.security, R.string.updates_title, R.string.diag_title, R.string.about)
        val elsewhere = listOf(R.string.profile, R.string.t_my_data, R.string.backup)
        try {
            for (land in listOf(false, true)) {
                turn(land); val e = if (land) "land" else "port"
                ui { App.home(); App.go(Screen.Settings) }
                wait("settings_section_${R.string.appearance}"); Thread.sleep(3000)
                rule.onNodeWithTag("settings_section_${R.string.appearance}", useUnmergedTree = true).assertIsDisplayed(); shot("700_settings_$e")
                for (section in opened + elsewhere) {
                    ui { App.home(); App.go(Screen.Settings) }
                    wait("settings_section_$section")
                    val node = rule.onNodeWithTag("settings_section_$section", useUnmergedTree = true)
                    runCatching { node.performScrollTo() }
                    node.performClick(); rule.waitForIdle(); Thread.sleep(500)
                    ui { App.back() }
                }
            }
        } finally { turn(false); ui { App.home() } }
    }

    @Test fun b_tools() {
        try {
            for (land in listOf(false, true)) {
                turn(land); val e = if (land) "land" else "port"
                ui { App.home(); App.go(Screen.Tools) }
                Thread.sleep(1500)
                // the group that was open stays open: go back to the start of All tools first
                if (has("tools_group_back")) { rule.onNodeWithTag("tools_group_back", useUnmergedTree = true).performClick(); rule.waitForIdle() }
                wait("tools_top_${R.string.t_scan}"); shot("701_tools_$e")
                runCatching { rule.onNodeWithTag("tools_category_7", useUnmergedTree = true).performScrollTo() }
                wait("tools_top_${R.string.compress}"); shot("702_tools_scrolled_$e")
                rule.onNodeWithTag("tools_category_7", useUnmergedTree = true).performClick(); rule.waitForIdle(); shot("703_tools_group_$e")
            }
        } finally { turn(false); ui { App.home() } }
    }

    /** 1.8.2: every setting is a row of the full width of its panel, and the button says how many are still below until there are none */
    @Test fun c_tiles() {
        val tags = listOf(R.string.profile, R.string.t_my_data, R.string.my_signatures, R.string.appearance, R.string.nav_scan, R.string.t_edit, R.string.s170_saving, R.string.ai_summary,
            R.string.t_print, R.string.default_pdf_title, R.string.security, R.string.backup, R.string.updates_title, R.string.diag_title, R.string.about).map { "settings_section_$it" }
        fun nodes() = tags.map { rule.onNodeWithTag(it, useUnmergedTree = true).fetchSemanticsNode() }
        val least = 60 * InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
        try {
            for (land in listOf(false, true)) {
                turn(land); val e = if (land) "land" else "port"
                ui { App.home(); App.go(Screen.Settings) }
                wait(tags[3]); Thread.sleep(1500); val all = nodes()
                assertEquals("one height", 1, all.map { it.size.height }.distinct().size); assertEquals("high enough for a finger", true, all.all { it.size.height >= least }); assertEquals("one width", true, all.maxOf { it.size.width } - all.minOf { it.size.width } <= 2)
                for (step in 0..6) { shot("720_rows_${e}_$step"); if (nodes().last().boundsInRoot.height >= all[0].size.height - 1) break
                    val strip = rule.onNodeWithTag("settings182_more", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot; nodes().forEach { n -> val b = n.boundsInRoot; assertEquals("the button lies on a row", false, b.height > 0f && b.bottom > strip.top + 1) }
                    rule.onNodeWithTag("settings182_more", useUnmergedTree = true).performClick(); rule.waitForIdle(); Thread.sleep(900) }
                assertEquals("the last one is reached", true, nodes().last().boundsInRoot.height >= all[0].size.height - 1)
                if (has("settings182_more")) { rule.onRoot().performTouchInput { swipeUp() }; rule.waitForIdle(); Thread.sleep(800); rule.onNodeWithTag("settings182_more", useUnmergedTree = true).performClick(); rule.waitForIdle(); Thread.sleep(1200); assertEquals("back at the top", true, nodes().first().boundsInRoot.height > 0f) }
            }
        } finally { turn(false); ui { App.home() } }
    }
}
