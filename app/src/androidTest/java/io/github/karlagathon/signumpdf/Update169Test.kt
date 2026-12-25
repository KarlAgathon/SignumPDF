package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.karlagathon.signumpdf.diagnostics.Diagnostics
import io.github.karlagathon.signumpdf.diagnostics.DiagnosticsScreen
import io.github.karlagathon.signumpdf.diagnostics.Resources169
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.BarItem157
import io.github.karlagathon.signumpdf.ui.theme.SignumTheme
import io.github.karlagathon.signumpdf.ui.workspace.Reorder169
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 1.6.9: the Reorder screen, and Diagnostics with what was really measured. */
@RunWith(AndroidJUnit4::class)
class Update169Test {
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
    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        ui { (App.activity as androidx.activity.ComponentActivity).setContent { SignumTheme { content() } } }; Thread.sleep(800); rule.waitForIdle()
    }

    @Test fun a_reorder() {
        val keys = listOf("undo", "move", "copy", "delete", "layers", "print")
        val items = keys.map { it to BarItem157(it, Icons.Outlined.ContentCopy, it) {} }
        val default = keys.map { it to (keys.indexOf(it) < 4) }
        show { Reorder169("sel169_test", items, default) {} }
        wait("reorder165"); shot("690_reorder")
        rule.onNodeWithTag("reorder165_on_print", useUnmergedTree = true).performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithTag("reorder165_on_move", useUnmergedTree = true).performScrollTo().performClick(); rule.waitForIdle()
        shot("691_reorder_changed")
        rule.onNodeWithTag("reorder169_reset", useUnmergedTree = true).performClick(); rule.waitForIdle()
        assertTrue(has("reorder165_row_delete"))
    }

    @Test fun b_diagnostics() {
        ui { Diagnostics.setEnabled(App.activity!!, true) }
        try {
            Thread.sleep(7_000)
            assertTrue("samples are taken", Resources169.read { it.last.size } >= 2)
            show { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { DiagnosticsScreen() } }
            for (tag in listOf("res_chart", "res_screens", "res_scan", "res_heat", "res_storage", "res_versions")) {
                wait(tag); rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo(); shot("692_$tag")
            }
            wait("res_clean"); rule.onNodeWithTag("res_clean", useUnmergedTree = true).performScrollTo().performClick(); Thread.sleep(1500); shot("693_cleaned")
        } finally { ui { Diagnostics.setEnabled(App.activity!!, false) } }
    }
}
