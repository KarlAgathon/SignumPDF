package io.github.karlagathon.signumpdf

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.test.platform.app.InstrumentationRegistry
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry

/**
 * 1.8.0: the tests of the older versions check what the functions do; only the way to them is new. This walks the new way like a person:
 * + for what is put on the page, the icon Text for words, the three dots for the document, the marks beside the chosen words.
 */
private typealias Nodes180 = SemanticsNodeInteractionsProvider
private val INSERT = setOf("text", "shapes", "photo", "draw", "comment", "paste", "signature", "stamp", "date", "time", "smartfill", "watermark", "insert")

private fun Nodes180.there(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
private fun state180() = (App.top as? Screen.Workspace)?.let { WsStateRegistry.find(it.sessionId) }
private fun main180(run: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(run)
private fun Nodes180.press(tag: String) { runCatching { onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }; runCatching { onNodeWithTag(tag, useUnmergedTree = true).performClick() } }

/** what the older name is called now */
fun Nodes180.real180(tag: String): String {
    val names = when (tag) {
        "one159", "one159_row" -> listOf("doc180", "insert180")
        "one159_back" -> listOf("insert180_back", "doc180_back")
        "one159_close157" -> listOf("insert180_hide", "doc180_hide")
        "one159_insert" -> listOf("dock180_plus")
        "mark_bar154", "mark_bar154_row" -> listOf("mark_bar154", "marks180")
        "mark_x_move", "tool153_move" -> listOf("dock144_move")
        "mark_x_lens" -> listOf("tool153_lens")
        "edit_tools153", "edit_tools153_row", "edit_tools153_row_panel" -> listOf("text180", "object180")
        "tool153_delete" -> listOf("dock180_trash")
        "tool153_strip_back" -> listOf("text180_back", "object180_back")
        "tool153_keyboard" -> listOf("tool153_keyboard", "keys180")
        "sr_options154" -> listOf("doc180")
        "sr_opt_close" -> listOf("doc180_hide")
        "sr_opt_mark" -> listOf("dock180_mark_HIGHLIGHT")
        else -> if (tag.startsWith("mark_")) listOf(tag, "marks180_" + tag.removePrefix("mark_"), "dock180_$tag") else listOf(tag)
    }
    return names.firstOrNull { there(it) } ?: names.first()
}
fun Nodes180.has180(tag: String) = there(real180(tag))

/** moves the rows of the open menu until [key] is seen */
fun Nodes180.scroll180(key: String) {
    val rows = onAllNodes(SemanticsMatcher("rows of a menu") { n -> (n.config.getOrNull(SemanticsProperties.TestTag) ?: "").contains("180_row_") && n.config.contains(SemanticsActions.ScrollToIndex) }, useUnmergedTree = true)
    for (i in rows.fetchSemanticsNodes().indices) runCatching { rows[i].performScrollToKey(key) }
    for (t in listOf("one159_$key", "sr_opt_$key", "tool153_$key")) if (there(t)) runCatching { bring(t) }
}

/** one step towards [tag]; true when it is there */
fun Nodes180.bring180(tag: String): Boolean {
    val real = real180(tag); if (there(real)) return true
    val dots = listOf("viewer_restore_controls", "sr_menu_handle").firstOrNull { there(it) }
    when {
        real.startsWith("tool153_") || tag == "editing_done151" || tag.startsWith("edit_tools153") -> {
            val st = state180() ?: return false; val key = real.removePrefix("tool153_")
            if (!there("text180") && !there("object180")) {
                val words = st.textSel != null || st.newTextDraft != null || st.selectedOverlay()?.kind == io.github.karlagathon.signumpdf.pdf.OverlayKind.TEXT
                if (words && there("dock144_text")) press("dock144_text") else if (dots != null && (st.selected != null || st.nativeSel != null || st.annotSel != null)) press(dots)
            } else { scroll180(key); if (!there(real)) { if (there("text180_back")) press("text180_back") else if (there("object180_back")) press("object180_back") else if (there("text180")) main180 {
                // 1.8.5: Tt and the three dots are two menus, the colours a page of the first
                if (key.startsWith("colour_") || key == "rainbow") { st.tab180 = 0; st.group161 = "colour" } else st.tab180 = if (st.tab180 == 2) 0 else 2 } } }
        }
        real.startsWith("one159_") || real.startsWith("sr_opt_") || real == "doc180" -> {
            val key = real.removePrefix("one159_").removePrefix("sr_opt_")
            if (key in INSERT) { if (!there("insert180")) { if (there("doc180_hide")) press("doc180_hide") else press("dock180_plus") } else { scroll180(key); if (!there(real) && there("insert180_back")) press("insert180_back") } }
            else if (there("insert180_hide")) press("insert180_hide")
            else if (!there("doc180")) { if (dots != null) press(dots) }
            else if (real != "doc180") { scroll180(key); if (!there(real) && there("doc180_back") && !key.startsWith("save_") && !key.startsWith("fmt_")) press("doc180_back") }
        }
        else -> openMoreFor(tag)
    }
    return there(real180(tag))
}

/** what has no button of its own any more: editing begins with a touch and ends beside the thing */
fun Nodes180.did180(tag: String): Boolean {
    when (tag) {
        "one159_edit" -> { val st = state180() ?: return false; main180 { st.one159 = null; st.does159?.edit?.invoke() }; return true }
        "editing_done151" -> { if (there(tag)) return false; val st = state180() ?: return false; main180 { st.does159?.leave?.invoke() }; return true }
        "one159_tune" -> return false
    }
    bring180(tag); runCatching { onNodeWithTag(real180(tag), useUnmergedTree = true).performScrollTo() }; runCatching { bring(real180(tag)) }
    return false
}
