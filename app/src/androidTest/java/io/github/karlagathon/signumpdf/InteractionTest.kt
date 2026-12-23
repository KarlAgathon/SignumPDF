package io.github.karlagathon.signumpdf

import android.content.ClipboardManager
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import io.github.karlagathon.signumpdf.pdf.PdfEngine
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
 * Drives the real touch UI on a device: annotate (highlight by tap), long-press text selection + Copy,
 * selection -> Underline, inline editing directly on the page, pinch-to-resize of a placed signature,
 * and checks the visible result with Android's renderer (annotations must be visible in the viewer).
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class InteractionTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private val ctx get() = instr.targetContext

    private fun shot(name: String) {
        rule.waitForIdle(); Thread.sleep(1500)
        val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
        instr.uiAutomation.takeScreenshot()?.let { b -> File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    private fun ui(block: () -> Unit) { instr.runOnMainSync(block); rule.waitForIdle() }

    private fun fixture(): File {
        val f = File(ctx.cacheDir, "interaction.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            val font = PdfEngine.fontStream().use { PDType0Font.load(d, it) }
            PDPageContentStream(d, p).use { cs ->
                listOf("Highlight target line", "Selectable second line", "Editable third line", "Underline fourth line").forEachIndexed { i, t ->
                    cs.beginText(); cs.setFont(font, 22f); cs.newLineAtOffset(60f, 760f - i * 60f); cs.showText(t); cs.endText()
                }
            }
            d.save(f)
        }
        return f
    }

    private fun open(mode: WsMode): String {
        var id: String? = null
        ui { App.openFile(fixture(), "Interaction.pdf") { s -> id = s.id; App.go(Screen.Workspace(s.id, mode)) } }
        rule.waitUntil(30_000) { id != null && App.top is Screen.Workspace }
        Thread.sleep(2500); rule.waitForIdle()
        return id!!
    }

    /** Page node + px-per-point scale. Line i baseline is at display y = 842 - (760 - 60 i). */
    private fun page() = rule.onNodeWithContentDescription("Page 1")
    private fun scale(): Float = page().fetchSemanticsNode().size.width / 595.28f
    private fun lineY(i: Int) = 842f - (760f - 60f * i) - 7f

    private fun waitRev(id: String, before: String) = rule.waitUntil(20_000) { Sessions.get(id)?.current?.rev?.name != before }

    /** Finger down, held past the long-press timeout (real time), then dragged and lifted – like a person does. */
    private fun longPressDrag(from: Offset, to: Offset) {
        page().performTouchInput { down(from) }
        rule.mainClock.advanceTimeBy(1200); Thread.sleep(1200); rule.waitForIdle()
        rule.waitUntil(8_000) { App.top is Screen.Workspace }
        page().performTouchInput { moveTo(Offset((from.x + to.x) / 2, to.y)); moveTo(to) }
        rule.mainClock.advanceTimeBy(100)
        page().performTouchInput { up() }
        rule.waitForIdle()
    }

    /** since 1.4.4 the menu of the chosen text opens from the text control at the left, not by itself */
    private fun waitMenu() {
        try { rule.waitUntil(10_000) { menuState()?.textSel != null } } catch (e: Throwable) { shot("FAIL_not_chosen"); throw AssertionError("no text was chosen: zoom ${menuState()?.zoom}, place ${menuState()?.pagePlacement?.get(0)}, top ${App.top}", e) }
        ui { menuState()?.dock144 = "text" }
        try { copyShown() } catch (e: Throwable) { shot("FAIL_no_menu"); throw AssertionError("the menu is not there: ${menuState()?.textSel}, ${menuState()?.dock144}", e) }
    }
    private fun menuState() = (App.top as? Screen.Workspace)?.let { io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(it.sessionId) }
    private fun copyShown() = rule.waitUntil(10_000) { rule.onAllNodesWithText("Copy").fetchSemanticsNodes().isNotEmpty() }

    @Test fun a_selectThenHighlightIsVisible() {
        val id = open(WsMode.EDIT)
        val s = Sessions.get(id)!!
        val k = scale()
        longPressDrag(Offset(70f * k, lineY(0) * k), Offset(260f * k, lineY(0) * k))
        waitMenu()
        shot("30_selection_menu")
        val before = s.current.rev.name
        rule.onNodeWithTag("palette_highlight").performScrollTo().performClick()
        waitRev(id, before)
        rule.waitUntil(20_000) { s.renderer?.file == s.current.rev }
        // what the user sees: highlight-yellow pixels in a real screenshot of the app
        var seen = 0
        for (i in 0 until 20) {
            rule.mainClock.advanceTimeBy(500); rule.waitForIdle(); Thread.sleep(300)
            val scr = instr.uiAutomation.takeScreenshot() ?: continue
            seen = 0
            var y = 0
            while (y < scr.height) { var x = 0; while (x < scr.width) { val p = scr.getPixel(x, y); if (Color.red(p) > 230 && Color.green(p) > 225 && Color.blue(p) < 200) seen++; x += 3 }; y += 3 }
            if (seen > 60) break
        }
        shot("31_highlight_visible")
        assertTrue("highlight must be visible on screen ($seen)", seen > 60)
        PdfEngine.withDoc(s.current.rev) { d -> assertEquals("Highlight", d.getPage(0).annotations.single().subtype) }
        PageRenderer(s.current.rev).use { r ->
            val bmp = r.renderBlocking(0, 595, 842)!!
            var yellow = 0
            for (x in 60..300) { val px = bmp.getPixel(x, lineY(0).toInt()); if (Color.red(px) > 200 && Color.green(px) > 200 && Color.red(px) - Color.blue(px) > 25) yellow++ }
            assertTrue("highlight must be visible in the viewer ($yellow)", yellow > 20)
        }
        ui { Sessions.close(id); App.home() }
    }

    @Test fun b_longPressSelectCopyAndUnderline() {
        val id = open(WsMode.EDIT)
        val k = scale()
        longPressDrag(Offset(80f * k, lineY(1) * k), Offset(250f * k, lineY(1) * k))
        waitMenu()
        rule.onNodeWithText("Copy").performClick()
        val clip = ctx.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString() ?: ""
        assertTrue("clipboard: $clip", clip.startsWith("Selectable"))
        longPressDrag(Offset(80f * k, lineY(3) * k), Offset(300f * k, lineY(3) * k))
        waitMenu()
        val s = Sessions.get(id)!!
        val before = s.current.rev.name
        rule.onNodeWithTag("palette_underline").performScrollTo().performClick()
        waitRev(id, before)
        PdfEngine.withDoc(s.current.rev) { d -> assertEquals("Underline", d.getPage(0).annotations.single().subtype) }
        ui { Sessions.close(id); App.home() }
    }

    @Test fun c_editOnlyTheSelectedWord() {
        val id = open(WsMode.EDIT)
        val s = Sessions.get(id)!!
        val k = scale()
        // a plain tap on text must not open an editor any more
        page().performTouchInput { click(Offset(100f * k, lineY(2) * k)) }
        rule.waitForIdle(); Thread.sleep(1500)
        assertTrue("tap must not open an edit box", rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty())
        // long-press on the first word selects only that word -> Edit text shows only it
        shot("32a_after_plain_tap")
        longPressDrag(Offset(90f * k, lineY(2) * k), Offset(90f * k, lineY(2) * k))
        shot("32b_after_long_press")
        waitMenu()
        rule.onNodeWithText("Edit").performClick()
        rule.waitUntil(15_000) { rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        val shown = rule.onAllNodes(hasSetTextAction())[0].fetchSemanticsNode().config
            .getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.EditableText) { null }?.text
        shot("32_edit_box_selection_only")
        assertEquals("Editable", shown)
        rule.onAllNodes(hasSetTextAction())[0].performTextReplacement("Changed")
        val before = s.current.rev.name
        // 1.2.2: the selected text is edited directly on the page; Done writes it with the original font
        rule.onNodeWithTag("native_text_on_page").assertExists()
        shot("33a_format_palette")
        finishPaletteEdit()
        waitRev(id, before)
        val t = PdfEngine.withDoc(s.current.rev) { PDFTextStripper().getText(it) }
        assertTrue(t, t.contains("Changed third line")); assertFalse(t.contains("Editable"))
        shot("33_edit_saved")
        ui { Sessions.close(id); App.home() }
    }

    @Test fun f_selectionHitsTheTouchedLineAfterZoom() {
        val id = open(WsMode.EDIT)
        val k0 = scale()
        // zoom in (double tap) at the first line – since 1.2.2 the tapped point stays under the finger, so the first
        // line stays on screen; the touch must still map to the line under the finger
        page().performTouchInput { doubleClick(Offset(90f * k0, lineY(0) * k0)) }
        // the page finds its place in the next frames; on a phone they come by themselves, here the clock has to be moved
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(800); Thread.sleep(800); rule.waitForIdle()
        val k = scale()
        assertTrue("zoomed ($k0 -> $k)", k > k0 * 1.5f)
        // the test counts from the visible corner of the page, and the page now begins outside the screen
        val out = page().fetchSemanticsNode().let { it.positionInRoot - it.boundsInRoot.topLeft }
        longPressDrag(Offset(90f * k, lineY(0) * k) + out, Offset(200f * k, lineY(0) * k) + out)
        waitMenu()
        rule.onNodeWithText("Copy").performClick()
        val clip = ctx.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString() ?: ""
        shot("36_select_after_zoom")
        assertTrue("selected '$clip' instead of the first line", clip.startsWith("Highlight"))
        ui { Sessions.close(id); App.home() }
    }

    @Test fun g_eraseSelectedWordAndPrintInMenu() {
        val id = open(WsMode.EDIT)
        val s = Sessions.get(id)!!
        val k = scale()
        longPressDrag(Offset(90f * k, lineY(2) * k), Offset(90f * k, lineY(2) * k))
        waitMenu()
        val before = s.current.rev.name
        // Uredi v2: the tiles scroll left/right — bring each one into view before tapping it
        rule.onNodeWithTag("palette_more").performScrollTo().performClick()
        rule.onNodeWithText("Erase").performScrollTo().performClick()
        waitRev(id, before)
        val t = PdfEngine.withDoc(s.current.rev) { PDFTextStripper().getText(it) }
        assertFalse(t, t.contains("Editable")); assertTrue(t, t.contains("third line"))
        // Print, Share, Save as are one tap away in the ⋮ menu
        rule.onNodeWithContentDescription("More actions").performClick()
        fun overflowItem(label: String) = rule.onNode(hasText(label) and hasAnyAncestor(isDialog()))
        overflowItem("Print").assertExists()
        overflowItem("Share").assertExists()
        overflowItem("Save as…").assertExists()
        shot("37_overflow_menu")
        overflowItem("Save as…").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("fmt_go", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() || rule.onAllNodesWithTag("save_sheet145", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        shot("38_save_as_formats")
        ui { Sessions.close(id); App.home() }
    }

    @Test fun e_noModeBarOneToolbar() {
        val id = open(WsMode.EDIT)
        assertTrue(rule.onAllNodesWithText("Annotate").fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodesWithText("Fill & Sign").fetchSemanticsNodes().isEmpty())
        rule.onNodeWithTag("edit_dock").assertExists()
        rule.onNodeWithTag("dock_insert").assertExists()
        shot("35_one_toolbar")
        ui { Sessions.close(id); App.home() }
    }

    @Test fun d_pinchResizesSignature() {
        val id = open(WsMode.SIGN)
        val s = Sessions.get(id)!!
        val bmp = Bitmap.createBitmap(300, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.argb(255, 20, 30, 120)) }
        val sig = io.github.karlagathon.signumpdf.sign.SignatureVault.addBitmap("Pinch test", bmp)
        ui { s.setOverlays(listOf(Overlay("p1", OverlayKind.SIGNATURE, 0, 300f, 500f, 150f, 50f, ref = sig.id, lockAspect = true))) }
        Thread.sleep(1500)
        val k = scale()
        val c = Offset(300f * k, 500f * k)
        // the first touch chooses the signature, then two fingers resize it
        page().performTouchInput { click(c) }; rule.mainClock.advanceTimeBy(500); rule.waitForIdle()
        page().performTouchInput { pinch(c - Offset(40f, 0f), c - Offset(90f, 0f), c + Offset(40f, 0f), c + Offset(90f, 0f), durationMillis = 600) }
        rule.waitForIdle(); Thread.sleep(800)
        shot("33a_after_pinch")
        val w = s.current.overlays.single().w
        assertTrue("pinch must enlarge the signature (w=$w)", w > 200f)
        // one-finger drag moves it with the finger
        val o0 = s.current.overlays.single()
        page().performTouchInput { swipe(Offset(300f * k, 500f * k), Offset(300f * k + 100f * k, 500f * k + 50f * k), 500) }
        rule.waitForIdle(); Thread.sleep(500)
        val o1 = s.current.overlays.single()
        assertEquals(o0.cx + 100f, o1.cx, 15f); assertEquals(o0.cy + 50f, o1.cy, 15f)
        shot("34_signature_pinched")
        ui { Sessions.close(id); App.home() }
    }

    /** 1.3.7 beta: the floating edit menu — next to the selection, moved by its handle, kept, collapsed and restored */
    @Test fun h_floatingPaletteMovesCollapsesAndRestores() {
        val id = open(WsMode.EDIT)
        val k = scale()
        try {
            io.github.karlagathon.signumpdf.data.Prefs.putPalettePosition(false, "")
            longPressDrag(Offset(80f * k, lineY(1) * k), Offset(250f * k, lineY(1) * k))
            waitMenu()
            val palette = rule.onNodeWithTag("floating_palette")
            palette.assertExists()
            shot("60_palette_text_selection")
            // fully on screen and away from the bottom edge (not a bottom bar)
            val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
            val b0 = palette.fetchSemanticsNode().boundsInRoot
            assertTrue("inside the screen: $b0 in $root", b0.left >= root.left && b0.right <= root.right && b0.top >= root.top && b0.bottom <= root.bottom)
            // every action is at least 48 dp
            val min = 48f * ctx.resources.displayMetrics.density - 1f
            listOf("palette_copy", "palette_highlight", "palette_more", "palette_handle", "palette_hide").forEach { tag ->
                runCatching { rule.onNodeWithTag(tag).performScrollTo() }
                val r = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
                assertTrue("$tag is ${r.width} x ${r.height}", r.width >= min && r.height >= min)
            }
            // drag by the handle: the menu follows and the place is remembered
            rule.onNodeWithTag("palette_handle").performTouchInput { down(center); moveBy(Offset(0f, 300f)); moveBy(Offset(-200f, 500f)); up() }
            rule.waitForIdle()
            val b1 = palette.fetchSemanticsNode().boundsInRoot
            assertTrue("moved: $b0 -> $b1", kotlin.math.abs(b1.top - b0.top) > 100f || kotlin.math.abs(b1.left - b0.left) > 100f)
            assertTrue("position stored", io.github.karlagathon.signumpdf.data.Prefs.palettePortrait.isNotEmpty())
            shot("61_palette_moved")
            // Uredi v2: a submenu replaces the tiles; the gold back returns one step
            rule.onNodeWithTag("palette_more").performScrollTo().performClick()
            rule.onNodeWithText("Erase").assertExists()
            shot("62_palette_submenu")
            rule.onNodeWithTag("mk_back").performClick()
            rule.onNodeWithTag("palette_copy").assertExists()
            shot("63_palette_back")
            // no bottom edit bar while the menu is open
            assertTrue(rule.onAllNodesWithTag("document_speed_dial").fetchSemanticsNodes().isEmpty())
        } finally {
            io.github.karlagathon.signumpdf.data.Prefs.putPalettePosition(false, "")
            ui { Sessions.close(id); App.home() }
        }
    }
    /** 1.3.8: the menu's ✕ became "Hide"; finishing an edit (a tap beside it for users) is the menu's custom action */
    private fun finishPaletteEdit() {
        // since 1.5.6 text of the PDF has its own bar; the gold check in the strip finishes
        if (rule.onAllNodesWithTag("floating_palette").fetchSemanticsNodes().isEmpty()) { rule.onNodeWithTag("editing_done151").performClick(); rule.waitForIdle(); return }
        val node = rule.onNodeWithTag("floating_palette").fetchSemanticsNode()
        val action = node.config[androidx.compose.ui.semantics.SemanticsActions.CustomActions].last()
        rule.runOnIdle { action.action() }
        rule.waitForIdle()
    }
}
