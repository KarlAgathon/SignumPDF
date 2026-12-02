package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.scan.ScanSession
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.lock.AppLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File
import kotlin.math.abs

/** 1.1.1 on a device (emulator): header, menu, redaction gate, language select, profile, app lock, scanner flow. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Release111Test {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private val ctx get() = instr.targetContext
    private val density get() = ctx.resources.displayMetrics.density

    private fun ui(block: () -> Unit) { instr.runOnMainSync(block); rule.waitForIdle() }
    private fun shot(name: String) {
        rule.waitForIdle(); Thread.sleep(1200)
        val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
        instr.uiAutomation.takeScreenshot()?.let { b -> File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    private fun bounds(n: SemanticsNodeInteraction) = n.fetchSemanticsNode().boundsInRoot

    private fun fixture(): File {
        val f = File(ctx.cacheDir, "r111.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            val font = PdfEngine.fontStream().use { PDType0Font.load(d, it) }
            PDPageContentStream(d, p).use { cs ->
                listOf("IBAN SECRET 4711", "Public line stays").forEachIndexed { i, t ->
                    cs.beginText(); cs.setFont(font, 22f); cs.newLineAtOffset(60f, 760f - i * 60f); cs.showText(t); cs.endText()
                }
            }
            d.save(f)
        }
        return f
    }

    private fun open(): String {
        var id: String? = null
        ui { App.openFile(fixture(), "R111.pdf") { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(30_000) { id != null && App.top is Screen.Workspace }
        Thread.sleep(2000); rule.waitForIdle()
        return id!!
    }

    @Test fun a_premiumHeaderAlignedToWordmark() {
        ui { App.home() }
        rule.waitUntil(15_000) { rule.onAllNodesWithTag("premium_line", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val l1 = bounds(rule.onNodeWithTag("wordmark_line1", useUnmergedTree = true))
        val l2 = bounds(rule.onNodeWithTag("premium_line", useUnmergedTree = true))
        shot("40_premium_header")
        assertTrue("PREMIUM line must not be wider than the logo ($l2 vs $l1)", l2.width <= l1.width + 2f)
        assertTrue("left edges aligned ($l2 vs $l1)", abs(l2.left - l1.left) <= 2f)
        assertTrue("right edges aligned ($l2 vs $l1)", abs(l2.right - l1.right) <= 2f)
        assertTrue("PREMIUM directly below", l2.top >= l1.bottom - 2f && l2.top - l1.bottom < 12 * density)
    }

    @Test fun b_actionMenuTilesBigAndNotCut() {
        val id = open()
        rule.onNodeWithText("More").performClick()
        Thread.sleep(1500); shot("41a_more_opened")
        rule.waitUntil(20_000) { rule.onAllNodesWithTag("menu_tile", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        Thread.sleep(800); rule.waitForIdle()
        shot("41_action_menu")
        val sheet = bounds(rule.onNodeWithTag("document_actions_sheet", useUnmergedTree = true))
        val filename = bounds(rule.onNodeWithTag("action_sheet_filename", useUnmergedTree = true))
        assertTrue(filename.top > sheet.top + density && filename.bottom <= sheet.bottom)
        assertTrue(filename.left >= sheet.left && filename.right <= sheet.right)
        val tiles = rule.onAllNodesWithTag("menu_tile", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("menu has tiles", tiles.size >= 8)
        for (t in tiles) {
            assertTrue("tile too small: ${t.size}", t.size.width >= 48 * density && t.size.height >= 48 * density)
        }
        // no label is cut or replaced by "…" (layout without visual overflow)
        val texts = rule.onAllNodesWithTag("menu_tile", useUnmergedTree = true).fetchSemanticsNodes()
        // every label (and icon) lies completely inside its tile: nothing is clipped by the tile edge
        for (t in texts) for (child in t.children) {
            val o = t.boundsInRoot; val i = child.boundsInRoot
            assertTrue("label cut in tile: $i vs $o", i.left >= o.left - 1f && i.right <= o.right + 1f && i.top >= o.top - 1f && i.bottom <= o.bottom + 1f)
        }
        ui { Sessions.close(id); App.home() }
    }

    @Test fun b2_speedDialDisplaysAllSevenActions() {
        val id = open()
        val toolbar = bounds(rule.onNodeWithTag("document_speed_dial"))
        var right = toolbar.left
        for (label in listOf("Save as", "Edit", "Signature", "Print", "Share", "Export", "More")) {
            val item = bounds(rule.onNodeWithText(label))
            assertTrue("$label outside toolbar", item.left >= right - 1f && item.right <= toolbar.right + 1f)
            assertTrue("$label outside toolbar", item.top >= toolbar.top && item.bottom <= toolbar.bottom)
            right = item.right
        }
        ui { Sessions.close(id); App.home() }
    }

    @Test fun b3_searchResultDrawsHighlightOverPage() {
        val id = open()
        rule.onNodeWithContentDescription("More actions").performClick()
        rule.onNodeWithText("Search").performClick()
        rule.onNodeWithText("Search in document").performTextInput("Public")
        rule.onNode(hasText("Search") and hasClickAction()).performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Page text", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Page text", substring = true).performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("search_highlight_0", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        ui { Sessions.close(id); App.home() }
    }

    @Test fun c_pendingRedactionBlocksShareAndApplyRemovesText() {
        val id = open()
        val s = Sessions.get(id)!!
        // a redaction mark over the first line (display space, points)
        ui { s.setOverlays(listOf(Overlay("r1", OverlayKind.REDACT, 0, 160f, 842f - 767f, 220f, 30f))) }
        rule.onNodeWithText("More").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Share").fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("Share")[0].performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Redaction not applied yet").fetchSemanticsNodes().isNotEmpty() }
        shot("42_redaction_gate")
        rule.onNodeWithText("Apply redaction").performClick()
        rule.waitUntil(60_000) { (App.top as? Screen.Workspace)?.sessionId?.let { it != id } == true }
        val red = Sessions.get((App.top as Screen.Workspace).sessionId)!!
        val text = PdfEngine.withDoc(red.current.rev) { PDFTextStripper().getText(it) }
        assertFalse("secret must be gone: $text", text.contains("SECRET"))
        assertTrue(text.contains("Public line stays"))
        // and the printed / shared export of the redacted copy has no secret either
        val exp = kotlinx.coroutines.runBlocking { red.exportCurrent(ctx, stampSignatures = false) }
        assertFalse(PdfEngine.withDoc(exp) { PDFTextStripper().getText(it) }.contains("SECRET"))
        ui { Sessions.close(red.id); Sessions.close(id); App.home() }
    }

    @Test fun d_languageDropdownAsWideAsItsButton() {
        ui { App.home(); App.go(Screen.Settings) }
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("lang_select").fetchSemanticsNodes().isNotEmpty() }
        val anchor = bounds(rule.onNodeWithTag("lang_select"))
        rule.onNodeWithTag("lang_select").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("select_item").fetchSemanticsNodes().size >= 4 }
        shot("43_language_dropdown")
        val items = rule.onAllNodesWithTag("select_item").fetchSemanticsNodes()
        assertEquals(4, items.size)
        for (it in items) assertTrue("item width ${it.boundsInRoot.width} vs button ${anchor.width}", it.boundsInRoot.width >= anchor.width - 24 * density)
        listOf("Bosanski", "Deutsch", "English").forEach { n -> assertTrue(rule.onAllNodesWithText(n, substring = true).fetchSemanticsNodes().isNotEmpty()) }
        instr.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK); rule.waitForIdle()
        ui { App.home() }
    }

    @Test fun e_profileCreateSaveDelete() {
        ui { Prefs.putProfile("", "", null); App.home(); App.go(Screen.Profile) }
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("profile_create").fetchSemanticsNodes().isNotEmpty() }
        shot("44_profile_empty")
        rule.onNodeWithTag("profile_create").performClick()
        rule.onNodeWithTag("profile_name").performTextReplacement("Test Person")
        rule.onNodeWithTag("profile_email").performTextReplacement("not-an-email")
        rule.waitUntil(5_000) { rule.onAllNodesWithText("This does not look like an email address").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("profile_email").performTextReplacement("test@example.org")
        assertEquals("nothing saved before Create", "", Prefs.profileName)
        rule.onNodeWithTag("profile_save").performClick()
        rule.waitUntil(5_000) { Prefs.profileName == "Test Person" }
        assertEquals("test@example.org", Prefs.profileEmail)
        shot("45_profile_saved")
        rule.onNodeWithText("Delete profile").performClick()
        rule.onAllNodesWithText("Delete")[0].performClick()
        rule.waitUntil(5_000) { Prefs.profileName.isEmpty() }
        ui { App.home() }
    }

    @Test fun f_pinLockBlocksAndUnlocks() {
        ui { AppLock.save(useBio = false, faceWeak = false, newPin = "1234", keepPin = false) }
        ui { App.locked = true }
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("lock_screen").fetchSemanticsNodes().isNotEmpty() }
        // nothing of the app is composed while locked
        assertTrue(rule.onAllNodesWithTag("premium_line").fetchSemanticsNodes().isEmpty())
        listOf("0", "0", "0", "0").forEach { rule.onNodeWithTag("pin_$it").performClick() }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Wrong PIN", substring = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(App.locked)
        shot("46_lock_wrong_pin")
        listOf("1", "2", "3", "4").forEach { rule.onNodeWithTag("pin_$it").performClick() }
        rule.waitUntil(5_000) { !App.locked }
        ui { AppLock.disable() }
        assertFalse(AppLock.enabled)
    }

    private fun page(color: Int, label: String): File {
        val b = Bitmap.createBitmap(1200, 1700, Bitmap.Config.ARGB_8888)
        Canvas(b).apply { drawColor(android.graphics.Color.WHITE); drawText(label, 100f, 300f, Paint().apply { this.color = color; textSize = 160f }) }
        return ScanSession.newFile(ctx).also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
    }

    @Test fun g_scannerChooserAndCameraOpens() {
        instr.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.CAMERA)
        ui { ScanSession.clear(ctx); App.home(); App.go(Screen.Scan) }
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("choose_signum").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(rule.onAllNodesWithTag("choose_google").fetchSemanticsNodes().isNotEmpty())
        val google = rule.onNodeWithTag("choose_google")
        val signum = rule.onNodeWithTag("choose_signum")
        assertTrue(bounds(google).top < bounds(signum).top)
        val available = com.google.android.gms.common.GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(ctx) ==
            com.google.android.gms.common.ConnectionResult.SUCCESS
        (if (available) google else signum).assertIsSelected()
        shot("47_scanner_choice")
        rule.onNodeWithTag("choose_signum").performClick()
        rule.waitUntil(15_000) { rule.onAllNodesWithTag("cameraScan").fetchSemanticsNodes().isNotEmpty() }
        Thread.sleep(2500)
        shot("48_signum_camera")
        rule.onNodeWithContentDescription("Close").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("choose_signum").fetchSemanticsNodes().isNotEmpty() }
        ui { App.home() }
    }

    @Test fun h_reviewKeepsAllPagesReorderAndCreatePdf() {
        // an interrupted scan with three accepted pages (as written by the scanner)
        ui { ScanSession.clear(ctx) }
        val pages = listOf(page(android.graphics.Color.BLACK, "ONE"), page(android.graphics.Color.BLACK, "TWO"), page(android.graphics.Color.BLACK, "THREE"))
        ScanSession.save(ctx, pages.map { ScanSession.Page(it.absolutePath, filter = "ORIGINAL") })
        ui { App.home(); App.go(Screen.Scan) }
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Unfinished scan").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Continue").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Review – 3 pages").fetchSemanticsNodes().isNotEmpty() }
        Thread.sleep(1500)
        shot("49_scan_review")
        // move page 3 to the front, open it full screen, rotate, done
        rule.onNodeWithTag("scan_earlier_2", useUnmergedTree = true).performScrollTo().performClick(); rule.waitForIdle(); Thread.sleep(500)
        rule.onNodeWithTag("scan_earlier_1", useUnmergedTree = true).performScrollTo().performClick(); rule.waitForIdle(); Thread.sleep(500)
        assertEquals("page THREE moved to the front", pages[2].absolutePath, ScanSession.load(ctx)[0].file)
        rule.onNodeWithContentDescription("Page 1").performScrollTo().performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("scan_preview").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Rotate right").performClick()
        Thread.sleep(1200)
        shot("50_scan_page_preview")
        rule.onNodeWithTag("scan_continue").performClick()   // "Done"
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("scan_review").fetchSemanticsNodes().isNotEmpty() }
        val stored = ScanSession.load(ctx)
        assertEquals(3, stored.size)
        assertEquals(pages[2].absolutePath, stored[0].file)
        assertEquals(90, stored[0].rotation)
        rule.onNodeWithTag("scan_create").performClick()
        rule.waitUntil(60_000) { App.top is Screen.Workspace }
        val s = Sessions.get((App.top as Screen.Workspace).sessionId)!!
        assertEquals(3, PdfEngine.withDoc(s.current.rev) { it.numberOfPages })
        // the first page is the rotated "THREE" page: landscape
        val g = PdfEngine.geoms(s.current.rev)
        assertTrue("rotated page landscape", g[0].width > g[0].height)
        assertTrue("session cleared after Create PDF", ScanSession.load(ctx).isEmpty())
        ui { Sessions.close(s.id); App.home() }
    }
}

private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onAllNodesWithContentDescription(d: String) =
    this.onAllNodes(androidx.compose.ui.test.hasContentDescription(d))
