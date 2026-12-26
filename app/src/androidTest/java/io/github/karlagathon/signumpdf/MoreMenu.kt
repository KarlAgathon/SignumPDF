package io.github.karlagathon.signumpdf

import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick

/**
 * 1.6.5: a bar shows four entries and More. A test that looks for an entry opens More the way a person does.
 * It never hides a missing entry: if the entry is not behind More either, the wait of the test still fails.
 */
private val MORE = listOf(
    Triple("tool153_", "tool153_more", "edit_tools153_row_panel"),
    Triple("mark_", "mark_more", "mark_bar154_row_panel"),
    Triple("look157_", "look157_more", "look157_row_panel"),
    Triple("scan149_tool_", "scan165_tool_more", "scan165_more"),
    Triple("sr_opt_", "sr_opt_more", "sr_more165"),
)

fun SemanticsNodeInteractionsProvider.openMoreFor(tag: String) {
    fun has(t: String) = onAllNodesWithTag(t, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    if (tag.startsWith("mark_bar") || has(tag)) return
    // 1.7.9: after a quick touch the bar of editing waits in the three dots
    if (tag.startsWith("tool153_") || tag == "editing_done151" || tag == "edit_tools153") {
        val st = (io.github.karlagathon.signumpdf.ui.App.top as? io.github.karlagathon.signumpdf.ui.Screen.Workspace)?.let { io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(it.sessionId) }
        val dots = listOf("viewer_restore_controls", "sr_menu_handle").firstOrNull { has(it) }
        if (st != null && st.editing153 && !st.bar179 && dots != null) { runCatching { onNodeWithTag(dots, useUnmergedTree = true).performClick() }; return }
    }
    val (_, more, panel) = MORE.firstOrNull { tag.startsWith(it.first) } ?: return
    if (tag != more && has(more) && !has(panel)) runCatching { onNodeWithTag(more, useUnmergedTree = true).performClick() }
}
