package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.pdf.FormEngine
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File

/**
 * 1.2.3 items 19–23 on a device, with a copy of the owner's SIGNUM_Form_Test.pdf: a tap on a field opens the keyboard
 * (real /V, not an overlay), the next field accepts the previous value, check boxes / radio / dropdown work directly,
 * Done once, Edit Form moves and removes real fields, the precision pad moves an object in millimetre steps.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Release123FormTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private val ctx get() = instr.targetContext

    private fun ui(block: () -> Unit) { instr.runOnMainSync(block); rule.waitForIdle() }

    /** every test starts with no open document (a failed test must not leave tabs that move the page) */
    @org.junit.After fun closeAll() {
        runCatching { ui { App.stack.filterIsInstance<Screen.Workspace>().map { it.sessionId }.distinct().forEach { App.closeWorkspace(it) } } }
    }

    /** waits, and on timeout says what the document really contains */
    private fun waitFields(id: String, what: String, ms: Long = 20_000, ok: (Map<String, List<io.github.karlagathon.signumpdf.pdf.FormWidget>>) -> Boolean) {
        val end = android.os.SystemClock.uptimeMillis() + ms
        var last: Map<String, List<io.github.karlagathon.signumpdf.pdf.FormWidget>> = emptyMap()
        while (android.os.SystemClock.uptimeMillis() < end) {
            last = runCatching { values(id) }.getOrDefault(emptyMap())
            if (ok(last)) return
            // the test clock must run on, or a pending tap (double-tap timeout) never resolves
            rule.mainClock.advanceTimeBy(250); rule.waitForIdle(); Thread.sleep(150)
        }
        shot("fail_" + what.replace(Regex("[^A-Za-z0-9]+"), "_").take(40))
        val st = io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)
        val ses = Sessions.get(id)
        throw AssertionError("$what – fields now: " + last.mapValues { (_, w) -> w.map { it.value } } +
            " | dialog=${st?.dialog} fieldEdit=${st?.fieldEdit?.let { it.w.field + "='" + it.text + "'" }} fill=${st?.fillSession}" +
            " formEdit=${st?.formEditMode} widgets=${st?.widgetsNow()?.size} rev=${ses?.current?.rev?.name} history=${ses?.history?.size}" +
            " info=${ses?.info?.let { "fill=${it.canFill} modify=${it.canModify}" }} appInfo=${App.info} top=${App.top}")
    }
    private fun shot(name: String) {
        rule.waitForIdle(); Thread.sleep(1200)
        val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
        instr.uiAutomation.takeScreenshot()?.let { b -> File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    private fun fixture(): File {
        val f = File(ctx.cacheDir, "SIGNUM_Form_Test_copy.pdf")
        instr.context.assets.open("SIGNUM_Form_Test.pdf").use { i -> f.outputStream().use { i.copyTo(it) } }
        return f
    }

    private fun open(startPage: Int = 0): String {
        var id: String? = null
        ui { App.openFile(fixture(), "SIGNUM_Form_Test.pdf") { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(30_000) { id != null && App.top is Screen.Workspace }
        Thread.sleep(2500); rule.waitForIdle()
        // since 1.5.1 a document opens as a clean page: the dots, then Tools bring the bars
        run { rule.waitUntil(15_000) { rule.onAllNodesWithTag("viewer_restore_controls").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("viewer_restore_controls").performClick(); rule.waitForIdle(); rule.onNodeWithTag("read_tools153").performClick(); rule.waitForIdle() }
        // a tap is routed to a form field only once the fields of the current revision are known
        rule.waitUntil(20_000) { io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id!!)?.widgetsNow() != null }
        if (startPage > 0) {
            rule.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToIndex(startPage)
            rule.waitForIdle(); Thread.sleep(1500)
        }
        return id!!
    }

    private fun page(n: Int = 1) = rule.onNodeWithContentDescription("Page $n")
    /**
     * A point in display space of the fixture (PDF y up → display y down), tapped where the page really is on screen:
     * the fill session zooms the page out (fit whole page), so the visible scale and position are used, not the
     * unscaled layout size.
     */
    private fun tapPdf(x: Float, yPdf: Float, n: Int = 1) {
        rule.waitForIdle(); Thread.sleep(600) // zoom animation settles
        val node = page(n).fetchSemanticsNode()
        val s = node.boundsInRoot.width / 595.28f
        val p = node.positionInRoot
        val at = Offset(p.x + x * s, p.y + (841.89f - yPdf) * s)
        android.util.Log.d("SIGNUM_TAP", "test tap pdf=$x,$yPdf page=$n bounds=${node.boundsInRoot} pos=$p size=${node.size} -> $at")
        rule.onAllNodes(androidx.compose.ui.test.isRoot()).onFirst().performTouchInput { click(at) }
        // let the double-tap timeout pass on the test clock: the tap is delivered as a single tap, and the next one
        // is not taken as the second half of a double tap
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
    }
    private fun values(id: String) = FormEngine.widgets(Sessions.get(id)!!.current.rev).groupBy { it.field }
    private fun waitValue(id: String, field: String, v: String) = waitFields(id, "$field should be '$v'") { it[field]?.first()?.value == v }

    @Test fun a_tapFieldTypeNextAndDoneOnce() {
        val id = open()
        val original = Sessions.get(id)!!.current.overlays.size
        tapPdf(100f, 664f) // first_name
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("form_field_input").fetchSemanticsNodes().isNotEmpty() }
        shot("60_form_field_keyboard")
        rule.onNodeWithTag("form_field_input").performTextReplacement("Ana")
        // tapping the next field accepts the first value (no Done in between)
        tapPdf(400f, 664f) // last_name
        waitValue(id, "first_name", "Ana")
        rule.onNodeWithTag("form_field_input").performTextReplacement("Kovač")
        // keyboard Next on a single-line field goes on to the following field
        rule.onNodeWithTag("fill_next").performClick()
        waitValue(id, "last_name", "Kovač")
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("form_field_input").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("fill_done").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("fill_done").fetchSemanticsNodes().isEmpty() }
        assertEquals("a real field value, never an overlay", original, Sessions.get(id)!!.current.overlays.size)
        ui { Sessions.close(id); App.home() }
    }

    @Test fun b_checkboxRadioAndDropdownDirectly() {
        val id = open()
        tapPdf(195f, 288f) // radio "Phone"
        waitFields(id, "radio Phone selected") { it["contact"]?.map { w -> w.checked } == listOf(false, true, false) }
        tapPdf(100f, 359f) // country dropdown
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("form_choice_item").fetchSemanticsNodes().size >= 2 }
        shot("61_form_dropdown")
        rule.onAllNodesWithTag("form_choice_item")[1].performClick()
        waitFields(id, "country chosen") { it["country"]?.first()?.value?.isNotEmpty() == true }
        rule.onNodeWithTag("fill_done").performClick()
        val w = values(id)
        assertEquals(1, w["contact"]!!.count { it.checked })
        ui { Sessions.close(id); App.home() }
    }

    @Test fun c_readOnlyAndMaxLengthAreRespected() {
        val id = open(startPage = 1)
        val before = Sessions.get(id)!!.current.rev.name
        // page 2: a tap on the read-only field opens nothing and changes nothing
        rule.waitUntil(10_000) { runCatching { page(2).fetchSemanticsNode(); true }.getOrDefault(false) }
        tapPdf(400f, 379f, 2)
        Thread.sleep(800)
        assertTrue(rule.onAllNodesWithTag("form_field_input").fetchSemanticsNodes().isEmpty())
        assertEquals(before, Sessions.get(id)!!.current.rev.name)
        tapPdf(100f, 379f, 2) // short_code, max 6
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("form_field_input").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("form_field_input").performTextReplacement("123456789")
        rule.onNodeWithTag("fill_done").performClick()
        waitValue(id, "short_code", "123456")
        ui { Sessions.close(id); App.home() }
    }

    @Test fun d_editFormMovesAndRemovesRealFields() {
        val id = open()
        ui { val st = io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id); st?.formEditMode = true }
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("form_edit_widget").fetchSemanticsNodes().isNotEmpty() }
        tapPdf(100f, 604f) // email
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("form_edit_selected").fetchSemanticsNodes().isNotEmpty() }
        shot("62_edit_form_selected")
        rule.onNodeWithTag("form_duplicate").performClick()
        waitFields(id, "duplicate of email") { it.containsKey("email_2") }
        assertTrue(FormEngine.check(Sessions.get(id)!!.current.rev).isEmpty())
        // the selection follows the new copy once its revision is loaded
        rule.waitUntil(10_000) { io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)?.formSel?.field == "email_2" }
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("form_delete").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("form_delete").performClick()
        // destructive: confirmed in a dialog
        rule.onNode(hasText(ctx.getString(R.string.delete)) and hasAnyAncestor(isDialog())).performClick()
        waitFields(id, "email_2 removed, email kept") { !it.containsKey("email_2") && it.containsKey("email") }
        assertTrue(FormEngine.check(Sessions.get(id)!!.current.rev).isEmpty())
        rule.onNodeWithTag("form_edit_done").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("form_edit_widget").fetchSemanticsNodes().isEmpty() }
        ui { Sessions.close(id); App.home() }
    }

    @Test fun e_precisionPadMovesInMillimetres() {
        val id = open()
        val o = Overlay("pp1", OverlayKind.RECT, 0, 300f, 760f, 60f, 30f)
        ui { Sessions.get(id)!!.setOverlays(Sessions.get(id)!!.current.overlays + o); io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)?.let { it.selected = "pp1" } }
        // since 1.4.4 the menu opens from the control at the left
        rule.waitForIdle(); ui { io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)?.dock144 = "text" }
        // 1.3.7 beta: the precision pad moved into the floating palette's "More" group
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("palette_more").fetchSemanticsNodes().isNotEmpty() ||
            rule.onAllNodesWithTag("precision_toggle").fetchSemanticsNodes().isNotEmpty() }
        if (rule.onAllNodesWithTag("precision_toggle").fetchSemanticsNodes().isEmpty()) rule.onNodeWithTag("palette_more").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("precision_toggle").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("precision_toggle").performScrollTo().performClick()
        runCatching { rule.waitUntil(10_000) { rule.onAllNodesWithTag("move_pad").fetchSemanticsNodes().isNotEmpty() } }.onFailure { shot("FAIL_pad"); throw it }
        shot("63_precision_pad")
        rule.onNodeWithTag("pad_right").performClick()
        rule.waitUntil(10_000) { Sessions.get(id)!!.current.overlays.first { it.id == "pp1" }.cx > 300.5f }
        assertEquals(300f + 72f / 25.4f, Sessions.get(id)!!.current.overlays.first { it.id == "pp1" }.cx, 0.05f)
        // 5 mm steps towards the top edge: the object stops inside the page
        rule.onNodeWithText("5 mm", useUnmergedTree = true).performClick() // since 1.4.0 the step is chosen on the pad itself
        repeat(4) { rule.onNodeWithTag("pad_up").performClick(); rule.waitForIdle() }
        rule.waitUntil(10_000) { Sessions.get(id)!!.current.overlays.first { it.id == "pp1" }.cy < 760f }
        val top = Sessions.get(id)!!.current.overlays.first { it.id == "pp1" }
        assertTrue("inside the page", top.cy - top.h / 2 >= -0.5f)
        ui { Sessions.close(id); App.home() }
    }
}
