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

    /** 1.7.2: all tiles one size, and wherever the list comes to rest none is cut */
    @Test fun c_tiles() {
        val tags = listOf(R.string.profile, R.string.t_my_data, R.string.my_signatures, R.string.appearance, R.string.nav_scan, R.string.t_edit, R.string.s170_saving, R.string.ai_summary,
            R.string.t_print, R.string.default_pdf_title, R.string.security, R.string.backup, R.string.updates_title, R.string.diag_title, R.string.about).map { "settings_section_$it" }
        fun nodes() = tags.map { rule.onNodeWithTag(it, useUnmergedTree = true).fetchSemanticsNode() }
        fun check(where: String) {
            val all = nodes()
            assertEquals("$where: one height", 1, all.map { it.size.height }.distinct().size)
            assertEquals("$where: one width", true, all.maxOf { it.size.width } - all.minOf { it.size.width } <= 1)
            all.forEach { n -> val seen = n.boundsInRoot.height; assertEquals("$where: cut tile, $seen of ${n.size.height}", true, seen <= 0f || seen >= n.size.height - 2) }
        }
        try {
            for (land in listOf(false, true)) {
                turn(land); val e = if (land) "land" else "port"
                ui { App.home(); App.go(Screen.Settings) }
                wait(tags[3]); Thread.sleep(1500)
                for (step in 0..3) {
                    check("$e $step"); shot("720_tiles_${e}_$step")
                    rule.onRoot().performTouchInput { swipeUp(startY = height * .8f, endY = height * .35f) }
                    rule.waitForIdle(); Thread.sleep(900)
                }
            }
        } finally { turn(false); ui { App.home() } }
    }
}
