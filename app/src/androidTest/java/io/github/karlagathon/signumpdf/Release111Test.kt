package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.ScannerProvider
import io.github.karlagathon.signumpdf.ui.scan.replaceCardSide
import io.github.karlagathon.signumpdf.ui.scan.cardSide
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.swipe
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
        val version = rule.onNodeWithTag("wordmark_version", useUnmergedTree = true)
        version.assertTextEquals("PREMIUM")
        val versionBounds = bounds(version)
        // redesign 1.1 (13.12.2026): the version sits between two thin gold lines, centred under the wordmark
        assertTrue("Version between the gold lines", versionBounds.left > l2.left && versionBounds.right < l2.right &&
            abs(versionBounds.center.x - l2.center.x) <= 4 * density && versionBounds.center.y in l2.top..l2.bottom)
        shot("40_premium_header")
        assertTrue("PREMIUM line must not be wider than the logo ($l2 vs $l1)", l2.width <= l1.width + 2f)
        assertTrue("left edges aligned ($l2 vs $l1)", abs(l2.left - l1.left) <= 2f)
        assertTrue("right edges aligned ($l2 vs $l1)", abs(l2.right - l1.right) <= 2f)
        assertTrue("PREMIUM directly below", l2.top >= l1.bottom - 2f && l2.top - l1.bottom < 12 * density)
    }

    @Test fun a2_homeActionsAndGlobalNavigation() {
        ui { App.home() }
        // next update: Home has Open, Scan, Sign, Print; bottom navigation Home, Tools, Files, Settings; no Edit on Home
        for (tag in listOf("home_open", "home_scan", "home_sign", "home_print", "nav_home", "nav_tools", "nav_files", "nav_settings")) {
            rule.onNodeWithTag(tag).assertExists()
        }
        rule.onAllNodesWithTag("home_edit").assertCountEquals(0)
        ui { App.toast("Test notification") }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Test notification").fetchSemanticsNodes().isNotEmpty() }
        shot("40b_home")
        rule.onNodeWithTag("nav_tools").performClick()
        shot("40c_tools")
        rule.onNodeWithTag("nav_home").performClick()
        rule.onNodeWithTag("nav_files").performClick()
        rule.onNodeWithText(ctx.getString(R.string.files_all_tabs)).assertIsSelected()
        shot("40d_files")
        rule.onNodeWithTag("nav_home").performClick()
    }

    @Test fun idCardReviewStartsOnA4AndAppliesScaleToTheDraft() {
        ui { ScanSession.clear(ctx); App.home() }
        fun side(colour: Int): File {
            val bitmap = Bitmap.createBitmap(856, 540, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(colour)
            return ScanSession.newFile(ctx, "card_test").also { file ->
                try { file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 98, it)) } }
                finally { bitmap.recycle() }
            }
        }
        try {
            val front = side(android.graphics.Color.RED)
            val rear = side(android.graphics.Color.BLUE)
            ScanSession.save(ctx, listOf(ScanSession.Page(front.absolutePath, filter = "ORIGINAL",
                back = rear.absolutePath, kind = "CARD")), ScannerProvider.SIGNUM)
            val index = File(ScanSession.dir(ctx), "session.json")
            val oldDraft = org.json.JSONObject(index.readText())
            oldDraft.getJSONArray("pages").getJSONObject(0).remove("cardScale")
            index.writeText(oldDraft.toString())
            ui { App.go(Screen.Scan) }
            rule.waitUntil(15_000) { rule.onAllNodesWithTag("scan_expand_preview").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("scan_id_tab_0").assertIsSelected()
            assertEquals(100, ScanSession.load(ctx).single().cardScale)
            shot("136_id_a4_actual")
            rule.onNodeWithTag("scan_id_tab_2").performClick()
            rule.onNodeWithTag("scan_id_tab_2").assertIsSelected()
            shot("136_id_rear")
            rule.waitUntil(15_000) { rule.onAllNodesWithTag("scan_expand_preview").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("scan_quick_rotate").performClick()
            assertEquals(0, ScanSession.load(ctx).single().rotation)
            assertEquals(90, ScanSession.load(ctx).single().backEdits?.rotation)
            rule.onNodeWithTag("scan_id_tab_0").assertIsSelected()
            rule.onNodeWithTag("scan_id_size").performClick()
            rule.onNodeWithTag("scan_id_scale_150").performScrollTo().performClick()
            assertEquals(100, ScanSession.load(ctx).single().cardScale)
            rule.onNodeWithText(ctx.getString(R.string.apply)).performClick()
            assertEquals(150, ScanSession.load(ctx).single().cardScale)
            rule.waitUntil(15_000) { rule.onAllNodesWithTag("scan_expand_preview").fetchSemanticsNodes().isNotEmpty() }
            shot("136_id_a4_enlarged")
        } finally { ui { App.home(); ScanSession.clear(ctx) } }
    }

    @Test fun idCardDraftHasIndependentSidesAndExportsAtAllThreeSizes() {
        val dir = java.nio.file.Files.createTempDirectory(ctx.cacheDir.toPath(), "id-a4-test").toFile()
        fun fixture(name: String, width: Int, height: Int, colour: Int): File {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(colour)
            // like a real card: a little black print and a white patch inside (beta.22 auto levels stretch each colour
            // channel between its darkest and brightest 1 % — a single flat colour has no range to keep)
            android.graphics.Canvas(bitmap).apply {
                val p = android.graphics.Paint()
                p.color = android.graphics.Color.BLACK; drawRect(width * .12f, height * .12f, width * .2f, height * .2f, p)
                p.color = android.graphics.Color.WHITE; drawRect(width * .22f, height * .12f, width * .3f, height * .2f, p)
            }
            return File(dir, name).also { file ->
                try { file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) } }
                finally { bitmap.recycle() }
            }
        }
        try {
            val front = fixture("front.png", 856, 540, android.graphics.Color.RED)
            val rear = fixture("rear.png", 540, 856, android.graphics.Color.BLUE)
            val page = io.github.karlagathon.signumpdf.ui.scan.ScanPage(
                front, back = rear, kind = io.github.karlagathon.signumpdf.ui.scan.ScanKind.CARD,
                filter = io.github.karlagathon.signumpdf.scan.ScanFilter.ORIGINAL)
            val frontEdited = page.replaceCardSide(false, page.cardSide(false).copy(rotation = 180, brightness = 3))
            assertEquals(0, frontEdited.cardSide(true).rotation)
            assertEquals(0, frontEdited.cardSide(true).brightness)
            val rearEdited = frontEdited.replaceCardSide(true, frontEdited.cardSide(true).copy(rotation = 90, contrast = 12))
            assertEquals(180, rearEdited.cardSide(false).rotation)
            assertEquals(12, rearEdited.cardSide(true).contrast)
            val out = File(dir, "cards.pdf")
            val sizes = listOf(100, 125, 150)
            val snapshot = sizes.map { page.copy(cardScale = it) } + page.copy(back = null)
            io.github.karlagathon.signumpdf.ui.scan.writeScanPdf(snapshot, out,
                io.github.karlagathon.signumpdf.pdf.PdfTools.PageLayout(
                    paper = io.github.karlagathon.signumpdf.pdf.PdfTools.Paper.LETTER,
                    orientation = io.github.karlagathon.signumpdf.pdf.PdfTools.Orientation.LANDSCAPE))
            PDDocument.load(out).use { doc ->
                assertEquals(4, doc.numberOfPages)
                doc.pages.forEachIndexed { index, p ->
                    assertEquals(595.28f, p.mediaBox.width, .01f)
                    assertEquals(841.89f, p.mediaBox.height, .01f)
                    // 1.3.7 beta (Master 26 item 02): each card side is its own full-resolution image on the white
                    // A4 page (front + back = 2 images, front only = 1), no longer one A4 bitmap with white margins
                    assertEquals(if (index < 3) 2 else 1, p.resources.xObjectNames.count())
                }
                val preferences = doc.documentCatalog.cosObject.getDictionaryObject(
                    com.tom_roush.pdfbox.cos.COSName.getPDFName("ViewerPreferences")) as com.tom_roush.pdfbox.cos.COSDictionary
                assertEquals("None", preferences.getNameAsString("PrintScaling"))
            }
            val fd = android.os.ParcelFileDescriptor.open(out, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
            android.graphics.pdf.PdfRenderer(fd).use { renderer ->
                repeat(renderer.pageCount) { index ->
                    renderer.openPage(index).use { pdfPage ->
                        val bitmap = Bitmap.createBitmap(420, 594, Bitmap.Config.ARGB_8888)
                        try {
                            bitmap.eraseColor(android.graphics.Color.WHITE)
                            pdfPage.render(bitmap, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val white = bitmap.getPixel(12, 12)
                            assertTrue(android.graphics.Color.red(white) >= 254 && android.graphics.Color.green(white) >= 254 &&
                                android.graphics.Color.blue(white) >= 254)
                            val reds = (0 until bitmap.height).filter { row ->
                                val pixel = bitmap.getPixel(210, row)
                                android.graphics.Color.red(pixel) > 180 && android.graphics.Color.blue(pixel) < 70
                            }
                            val blues = (0 until bitmap.height).filter { row ->
                                val pixel = bitmap.getPixel(210, row)
                                android.graphics.Color.blue(pixel) > 180 && android.graphics.Color.red(pixel) < 70
                            }
                            val percent = sizes.getOrElse(index) { 100 }
                            val row = reds[reds.size / 2]
                            val redWidth = (0 until bitmap.width).count { col ->
                                val pixel = bitmap.getPixel(col, row)
                                android.graphics.Color.red(pixel) > 180 && android.graphics.Color.blue(pixel) < 70
                            }
                            assertEquals(85.6f * percent / 100f, redWidth / 2f, 1f)
                            assertEquals(54f * percent / 100f, reds.size / 2f, 1f)
                            if (index < sizes.size) {
                                assertEquals(54f * percent / 100f, blues.size / 2f, 1f)
                                assertEquals(18f, (blues.first() - reds.last() - 1) / 2f, 1f)
                                assertEquals(297f, (reds.first() + blues.last() + 1) / 2f, 1f)
                            } else {
                                assertTrue(blues.isEmpty())
                                assertEquals(148.5f, (reds.first() + reds.last() + 1) / 4f, 1f)
                            }
                        } finally { bitmap.recycle() }
                    }
                }
            }
        } finally { dir.deleteRecursively() }
    }

    @Test fun photoRefinementSupportsLightAndDarkBackgroundEdges() {
        val width = 400
        val height = 300
        val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(image)
        canvas.drawColor(android.graphics.Color.rgb(24, 28, 37))
        val paint = android.graphics.Paint().apply { color = android.graphics.Color.rgb(231, 236, 241) }
        canvas.drawRect(0f, 130f, width.toFloat(), height.toFloat(), paint)
        paint.color = android.graphics.Color.rgb(146, 115, 93)
        canvas.drawRect(99f, 74f, 301f, 226f, paint)
        val jpeg = File.createTempFile("capture_edges_", ".jpg", ctx.cacheDir)
        try {
            jpeg.outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 98, it) }
            val prior = floatArrayOf(.26f, .26f, .74f, .26f, .74f, .74f, .26f, .74f)
            val actual = io.github.karlagathon.signumpdf.scan.CaptureEdges.fit(jpeg, prior)
            assertEquals(4, actual.supportedSides)
            val boundary = floatArrayOf(.25f, .25f, .75f, .25f, .75f, .75f, .25f, .75f)
            assertTrue(io.github.karlagathon.signumpdf.scan.CropDecision.cornerShift(boundary, actual.corners) < .02f)
        } finally {
            image.recycle()
            jpeg.delete()
        }
    }

    @Test fun polishScreensUseTheirExistingRoutes() {
        val sections = listOf(
            R.string.backup to "backup",
            R.string.diag_title to "diagnostics",
            R.string.default_pdf_title to "default_pdf",
            R.string.about to "about",
            R.string.security to "security",
            R.string.my_signatures to "signatures",
        )
        try {
            for ((section, label) in sections) {
                ui { App.home() }
                ui { App.go(Screen.Settings) }
                // redesign 1.4.9: Diagnostics and Default PDF app are tiles inside About
                if (section == R.string.diag_title || section == R.string.default_pdf_title) {
                    rule.onNodeWithTag("settings_section_${R.string.about}").performScrollTo().performClick()
                    rule.onNodeWithTag("about_tile_$section").performScrollTo().performClick()
                } else rule.onNodeWithTag("settings_section_$section").performScrollTo().performClick()
                rule.onNodeWithText(ctx.getString(section)).assertExists()
                shot("135_settings_$label")
            }
            ui { App.home(); App.go(Screen.Convert) }
            rule.onNodeWithText(ctx.getString(R.string.cv_pdf_xlsx)).performScrollTo().assertIsDisplayed()
            shot("135_convert_bottom")
        } finally { ui { App.home() } }
    }

    @Test fun stableUpdateBadgeOpensSettingsAndScrollsToUpdates() {
        val updater = io.github.karlagathon.signumpdf.update.SmartUpdate
        val manifest = { code: Int ->
            org.json.JSONObject().put("channel", "stable")
                .put("packageName", "io.github.karlagathon.signumpdf").put("versionCode", code)
                .put("versionName", "9.0.0").put("apkUrl", "https://example.org/signum.apk")
                .put("sha256", "a".repeat(64)).put("certSha256", BuildConfig.RELEASE_CERT_SHA256)
                .put("notes", org.json.JSONObject().put("en", "Test release notes.")).toString()
        }
        fun check(fetch: () -> String) = kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { updater.checkWith(ctx, true, fetch) }
        }
        ui { App.home() }
        try {
            assertTrue(check { manifest(BuildConfig.VERSION_CODE + 1) })
            shot("134_home_update_badge")
            // the dot sits on the Settings icon of the bottom bar, partly over its corner (offset), so it is only
            // checked to be there; the Settings / About rows below are checked as displayed
            rule.onNodeWithTag("update_badge", useUnmergedTree = true).assertExists()
            rule.onNodeWithTag("update_offer").assertDoesNotExist()
            val lastChecked = updater.lastSuccess
            assertTrue(lastChecked > 0)
            assertFalse(check { throw java.io.IOException("offline") })
            assertEquals(lastChecked, updater.lastSuccess)
            rule.onNodeWithTag("update_badge", useUnmergedTree = true).assertExists()
            rule.onNodeWithTag("nav_settings").performClick()
            // redesign 1.4.9: the gold dot sits on the About row; Updates is a tile inside About
            val aboutRow = rule.onNodeWithTag("settings_section_${R.string.about}")
            aboutRow.performScrollTo().assertIsDisplayed()
            rule.onNodeWithTag("update_available").assertDoesNotExist()
            shot("134_settings_update_row")
            aboutRow.performClick()
            rule.onNodeWithTag("about_tile_${R.string.updates_title}").performScrollTo().performClick()
            rule.onNodeWithTag("update_available").assertIsDisplayed()
            shot("134_updates_offline")
            assertTrue(check { manifest(BuildConfig.VERSION_CODE + 1) })
            rule.onNodeWithTag("update_now").assertIsDisplayed()
            shot("134_updates_available")
            assertTrue(check { manifest(BuildConfig.VERSION_CODE) })
            rule.onNodeWithTag("update_status").assertTextEquals(ctx.getString(R.string.update_up_to_date))
            shot("134_updates_current")
            ui { App.home() }
            rule.onNodeWithTag("update_badge", useUnmergedTree = true).assertDoesNotExist()
        } finally {
            check { manifest(BuildConfig.VERSION_CODE) }
            ui { App.home() }
        }
    }

    @Test fun b_actionMenuTilesBigAndNotCut() {
        val id = open()
        rule.onNodeWithTag("viewer_document_options").performClick()
        Thread.sleep(1500); shot("41a_more_opened")
        rule.waitUntil(20_000) { rule.onAllNodesWithTag("document_category_0").fetchSemanticsNodes().isNotEmpty() }
        val sheet = bounds(rule.onNodeWithTag("document_actions_sheet", useUnmergedTree = true))
        val filename = bounds(rule.onNodeWithTag("action_sheet_filename", useUnmergedTree = true))
        assertTrue(filename.top > sheet.top + density && filename.bottom <= sheet.bottom)
        assertTrue(filename.left >= sheet.left && filename.right <= sheet.right)
        rule.onNodeWithTag("document_print").assertExists()
        rule.onNodeWithTag("document_export").assertExists()
        for (index in 0..5) {
            val node = rule.onNodeWithTag("document_category_$index", useUnmergedTree = true)
            node.performScrollTo()
            val row = node.fetchSemanticsNode()
            assertTrue(row.size.width >= 48 * density && row.size.height >= 48 * density)
            for (child in row.children) {
                val outer = row.boundsInRoot
                val inner = child.boundsInRoot
                assertTrue(inner.left >= outer.left - 1f && inner.right <= outer.right + 1f)
                assertTrue(inner.top >= outer.top - 1f && inner.bottom <= outer.bottom + 1f)
            }
        }
        shot("41_action_menu")
        val scroll = rule.onNodeWithTag("document_actions_scroll", useUnmergedTree = true)
        val menu = rule.onNodeWithTag("document_actions_sheet", useUnmergedTree = true)
        rule.onNodeWithTag("document_print").performScrollTo()
        scroll.performTouchInput { swipeDown() }
        menu.assertIsDisplayed()
        scroll.performTouchInput { swipeUp() }
        menu.assertIsDisplayed()
        for (index in 0..5) {
            rule.onNodeWithTag("document_category_$index").performScrollTo().performClick()
            rule.onAllNodesWithTag("menu_tile", useUnmergedTree = true)[0].assertIsDisplayed()
            scroll.performTouchInput { swipeDown() }
            menu.assertIsDisplayed()
            rule.onNodeWithTag("document_actions_back").performClick()
        }
        rule.onNodeWithTag("document_actions_close").performClick()
        menu.assertDoesNotExist()
        ui { Sessions.close(id); App.home() }
    }

    @Test fun b2_viewerFourActionsAndFullscreenRestore() {
        val id = open()
        val toolbar = bounds(rule.onNodeWithTag("document_speed_dial"))
        var right = toolbar.left
        for (tag in listOf("doc_bar_edit", "doc_bar_sign", "doc_bar_save", "doc_bar_share", "viewer_document_options")) {  // next update
            val label = tag
            val item = bounds(rule.onNodeWithTag(tag))
            assertTrue("$label outside toolbar", item.left >= right - 1f && item.right <= toolbar.right + 1f)
            assertTrue("$label outside toolbar", item.top >= toolbar.top && item.bottom <= toolbar.bottom)
            right = item.right
        }
        shot("41b_viewer")
        rule.onNodeWithContentDescription("More actions").performClick()
        rule.onNodeWithText("Full screen").performScrollTo().performClick()
        rule.onNodeWithTag("viewer_restore_controls").assertExists()
        rule.onNodeWithTag("document_speed_dial").assertDoesNotExist()
        shot("41c_viewer_fullscreen")
        rule.onNodeWithTag("viewer_restore_controls").performClick()
        rule.onNodeWithTag("read_tools153").performClick()   // 1.5.3: the dots fan out, Tools brings the bars back
        rule.onNodeWithTag("document_speed_dial").assertExists()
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
        rule.onNodeWithText("Share").performClick()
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
        // redesign 1.4.2: the language opens its own list — phone language first, then BS / DE / EN / HR / SR
        ui { App.home(); App.go(Screen.Settings) }
        rule.onNodeWithTag("settings_section_${io.github.karlagathon.signumpdf.R.string.appearance}").performScrollTo().performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("lang_select").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("lang_select").performScrollTo().performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("lang_system").fetchSemanticsNodes().isNotEmpty() }
        shot("43_language_dropdown")
        listOf("Bosanski", "Deutsch", "English").forEach { n ->
            assertTrue(n, rule.onAllNodesWithText(n, substring = true).fetchSemanticsNodes().isNotEmpty())
        }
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
        listOf("0", "0", "0", "0", "ok").forEach { rule.onNodeWithTag("pin_$it").performClick() }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Wrong PIN", substring = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(App.locked)
        shot("46_lock_wrong_pin")
        listOf("1", "2", "3", "4", "ok").forEach { rule.onNodeWithTag("pin_$it").performClick() }
        rule.waitUntil(5_000) { !App.locked }
        ui { AppLock.disable() }
        assertFalse(AppLock.enabled)
    }

    private fun page(color: Int, label: String): File {
        val b = Bitmap.createBitmap(1200, 1700, Bitmap.Config.ARGB_8888)
        Canvas(b).apply { drawColor(android.graphics.Color.WHITE); drawText(label, 100f, 300f, Paint().apply { this.color = color; textSize = 160f }) }
        return ScanSession.newFile(ctx).also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
    }

    /** 1.3.7 beta.3 (redesign 1.7): Scan opens the camera at once — no scanner chooser, no single/continuous screen. */
    private fun assertNoChooserScreens() {
        Thread.sleep(2500)
        rule.waitForIdle()
        rule.onNodeWithTag("scanner_signum").assertDoesNotExist()
        rule.onNodeWithTag("scanner_google").assertDoesNotExist()
        rule.onNodeWithTag("scan_single_mode").assertDoesNotExist()
        rule.onNodeWithTag("scan_continuous_mode").assertDoesNotExist()
    }

    @Test fun newSessionsOfferSignumAndCanCancel() {
        ui { ScanSession.clear(ctx); App.home(); App.go(Screen.Scan) }
        assertNoChooserScreens()
        shot("120-scan-opens-camera")
        ui { App.home(); ScanSession.clear(ctx) }
    }

    @Test fun smartIdModeKeepsGoogleOutOfTheDefaultFlow() {
        val oldSelection = Prefs.scannerSelection
        val oldLayout = io.github.karlagathon.signumpdf.ui.scan.scanLayout()
        try {
            ui {
                ScanSession.clear(ctx)
                App.home()
                Prefs.scannerSelection = io.github.karlagathon.signumpdf.scan.ScannerSelection.SMART
                Prefs.putScanLayout("ID_CARD", "AUTO", 24f, "ID_CARD")
                App.go(Screen.Scan)
            }
            assertNoChooserScreens()
        } finally {
            ui {
                App.home()
                ScanSession.clear(ctx)
                Prefs.scannerSelection = oldSelection
                Prefs.putScanLayout(oldLayout.paper.name, oldLayout.orientation.name, oldLayout.marginPt, oldLayout.realSize.name)
            }
        }
    }

    @Test fun protectedDraftReauthenticatesAndRestoresHistory() = kotlinx.coroutines.runBlocking {
        val root = File(ctx.filesDir, "drafts")
        val dir = File(root, java.util.UUID.randomUUID().toString()).apply { mkdirs() }
        val original = File(dir, "rev_0.pdf")
        val edited = File(dir, "rev_1.pdf")
        val source = File(dir, "source.pdf")
        val tools = io.github.karlagathon.signumpdf.pdf.PdfTools
        try {
            tools.textToPdf("Before recovery", original)
            tools.textToPdf("After recovery", edited)
            tools.protect(original, source, "reader-test", "owner-test", false, false, true)
            fun entry(file: File) = org.json.JSONObject().put("rev", file.name).put("ov", org.json.JSONArray())
            val data = entry(edited).put("version", 2).put("name", "fixture.pdf")
                .put("history", org.json.JSONArray().put(entry(original)).put(entry(edited)))
                .put("pointer", 1).put("saved", 0)
            File(dir, "previous.json").writeText(data.toString())
            File(dir, "draft.json").writeText("{")
            val request = Sessions.recoverDraft(ctx, dir.name) as io.github.karlagathon.signumpdf.data.OpenResult.NeedPassword
            assertTrue(Sessions.unlock(request.pending, "wrong-test") is io.github.karlagathon.signumpdf.data.OpenResult.NeedPassword)
            val restored = Sessions.unlock(request.pending, "reader-test") as io.github.karlagathon.signumpdf.data.OpenResult.Ok
            val session = restored.session
            assertTrue(session.partialHistory && session.dirty && session.canUndo)
            assertFalse(requireNotNull(session.info).canCopy)
            val output = session.protectedCopy(ctx, false)
            try {
                assertTrue(PdfEngine.needsPassword(output))
                PdfEngine.withDoc(output, "owner-test") {
                    assertTrue(it.currentAccessPermission.isOwnerPermission)
                    assertTrue(PDFTextStripper().getText(it).contains("After recovery"))
                }
            } finally { output.delete() }
            session.undo()
            assertTrue(session.canRedo && !session.dirty)
            session.redo()
            assertTrue(session.dirty)
        } finally {
            Sessions.close(dir.name)
            dir.deleteRecursively()
        }
        Unit
    }

    @Test fun signumOffersSingleAndContinuousBeforeOpeningCamera() {
        ui { ScanSession.clear(ctx); App.home(); App.snack.currentSnackbarData?.dismiss() }
        ui { App.go(Screen.Scan) }
        assertNoChooserScreens()
        ui { App.home(); ScanSession.clear(ctx) }
    }

    private fun look156() {
        rule.waitForIdle()
        repeat(4) { if (runCatching { rule.onNodeWithTag("sr_opt_look", useUnmergedTree = true).assertIsDisplayed() }.isFailure)
            rule.onNodeWithTag("sr_opt_close", useUnmergedTree = true).performTouchInput { swipe(center, center.copy(x = center.x - 600f), 200) } }
        rule.onNodeWithTag("sr_opt_look", useUnmergedTree = true).performClick()
    }

    @Test fun readerFlipRendersATurnSettlesAndRemembersItsLayout() {
        fun readScale() = instr.uiAutomation.executeShellCommand("settings get global animator_duration_scale")
            .let { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).bufferedReader().use { r -> r.readText().trim() } }
        val scale = readScale()
        fun setScale(value: String) {
            val command = if (value == "null") "settings delete global animator_duration_scale"
                else "settings put global animator_duration_scale $value"
            android.os.ParcelFileDescriptor.AutoCloseInputStream(instr.uiAutomation.executeShellCommand(command))
                .use { it.readBytes() }
        }
        val file = File(ctx.cacheDir, "reader-flip.pdf")
        PDDocument().use { doc ->
            for (color in listOf(android.graphics.Color.RED, android.graphics.Color.BLUE)) {
                val p = PDPage(PDRectangle.A4)
                doc.addPage(p)
                PDPageContentStream(doc, p).use {
                    it.setNonStrokingColor(android.graphics.Color.red(color), 0, android.graphics.Color.blue(color))
                    it.addRect(0f, 0f, p.mediaBox.width, p.mediaBox.height)
                    it.fill()
                }
            }
            doc.save(file)
        }
        var id: String? = null
        try {
            android.util.Log.i("S154", "flip step 1"); setScale("1")
            android.util.Log.i("S154", "flip step 2"); ui {
                App.home()
                App.openFile(file, file.name) {
                    id = it.id
                    App.go(Screen.Reader(it.id))
                }
            }
            android.util.Log.i("S154", "flip step 3"); rule.waitUntil(20_000) { id != null && App.top is Screen.Reader }
            android.util.Log.i("S154", "flip step 4"); rule.onNodeWithTag("sr_menu_handle", useUnmergedTree = true).performClick(); look156()
            android.util.Log.i("S154", "flip step 5"); rule.onNodeWithTag("reader_scale_width").performClick()
            android.util.Log.i("S154", "flip step 6"); rule.onNodeWithTag("reader_layout_vertical").assertExists()
            shot("135_reader_scale_menu")
            android.util.Log.i("S154", "flip step 7"); rule.onNodeWithTag("reader_layout_flip").performScrollTo().performClick()
            android.util.Log.i("S154", "flip step 8"); rule.onNodeWithTag("sr_menu_handle", useUnmergedTree = true).performClick(); rule.onNodeWithTag("reader_hide150").performClick(); rule.waitForIdle()
            val pager = rule.onNodeWithTag("reader_pager")
            fun counter(text: String) = rule.waitUntil(8_000) {
                rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
            }
            fun hasRed() = pager.captureToImage().asAndroidBitmap().let {
                val color = it.getPixel(it.width / 2, it.height / 2)
                android.graphics.Color.red(color) > 160 && android.graphics.Color.blue(color) < 70
            }
            android.util.Log.i("S154", "flip step 9"); rule.waitUntil(10_000) { hasRed() }
            android.util.Log.i("S154", "flip step 10"); pager.performTouchInput {
                down(center)
                moveTo(center.copy(x = center.x * 0.30f), delayMillis = 180)
            }
            android.util.Log.i("S154", "flip step 11"); val during = pager.captureToImage().asAndroidBitmap()
            val turned = (during.width * 3 / 4 until during.width step 5).any { x ->
                (during.height / 4 until during.height * 3 / 4 step 5).any { y ->
                    val color = during.getPixel(x, y)
                    android.graphics.Color.blue(color) > 160 && android.graphics.Color.red(color) < 70
                }
            }
            android.util.Log.i("S154", "flip step 12"); pager.performTouchInput { cancel() }
            android.util.Log.i("S154", "flip step 13"); assertTrue("The incoming blue page is exposed beneath the turning red page", turned)
            android.util.Log.i("S154", "flip step 14"); rule.waitUntil(8_000) { Sessions.get(id!!)!!.lastPage == 0 }
            android.util.Log.i("S154", "flip step 15"); pager.performTouchInput { swipeLeft() }
            android.util.Log.i("S154", "flip step 16"); rule.waitUntil(8_000) { Sessions.get(id!!)!!.lastPage == 1 }
            android.util.Log.i("S154", "flip step 17"); pager.performTouchInput { swipeLeft() }
            android.util.Log.i("S154", "flip step 18"); rule.waitUntil(8_000) { Sessions.get(id!!)!!.lastPage == 1 }
            android.util.Log.i("S154", "flip step 19"); pager.performTouchInput { swipeRight() }
            android.util.Log.i("S154", "flip step 20"); rule.waitUntil(8_000) { Sessions.get(id!!)!!.lastPage == 0 }

            android.util.Log.i("S154", "flip step 21"); setScale("0")
            android.util.Log.i("S154", "flip step 22"); rule.waitUntil(5_000) { readScale().toFloatOrNull() == 0f }
            android.util.Log.i("S154", "flip step 23"); rule.onNodeWithTag("sr_menu_handle", useUnmergedTree = true).performClick(); look156()
            val reduced = ctx.getString(R.string.reader_flip_reduced_motion)
            android.util.Log.i("S154", "flip step 24"); counter(reduced)
            android.util.Log.i("S154", "flip step 25"); rule.onNodeWithTag("reader_layout_flip").assertExists(); rule.onNodeWithTag("reader_hide150").performClick()
            val sessionId = requireNotNull(id)
            android.util.Log.i("S154", "flip step 26"); ui { App.back() }
            android.util.Log.i("S154", "flip step 27"); rule.onNodeWithTag("reader").assertDoesNotExist()
            android.util.Log.i("S154", "flip step 28"); ui { App.go(Screen.Reader(sessionId)) }
            android.util.Log.i("S154", "flip step 29"); rule.onNodeWithTag("sr_menu_handle", useUnmergedTree = true).performClick(); look156()
            android.util.Log.i("S154", "flip step 30"); rule.onNodeWithTag("reader_layout_flip").assertIsSelected()
            android.util.Log.i("S154", "flip step 31"); counter(reduced)
        } finally {
            android.util.Log.i("S154", "flip step 32"); setScale(scale)
            android.util.Log.i("S154", "flip step 33"); ui { App.home(); id?.let(Sessions::close) }
            file.delete()
        }
    }

    @Test fun openCvFindsWhiteSheetOnPaleFabricWithFaintShadow() {
        val engine=io.github.karlagathon.signumpdf.scan.OpenCvScanner
        assertTrue(engine.initialize())
        val w=640; val h=800
        val gray=IntArray(w*h) { i ->
            val x=i%w; val y=i/w
            val paper=x in 125..515 && y in 120..680
            val shadow=x in 122..518 && y in 117..683 && !paper
            when {
                paper -> if(x in 165..470 && y in 180..570 && y%38 in 0..2) 85 else 222
                shadow -> 208
                else -> 217+(x%5)-2
            }
        }
        val q=requireNotNull(engine.analyze(gray,w,h).corners) { "Faint page boundary missed" }
        val xs=(0..3).map{q[it*2]}; val ys=(0..3).map{q[it*2+1]}
        assertTrue("Wrong pale page boundary: "+q.toList(),
            kotlin.math.abs(xs.min()-125f/w)<.05f &&
            kotlin.math.abs(xs.max()-515f/w)<.05f &&
            kotlin.math.abs(ys.min()-120f/h)<.05f &&
            kotlin.math.abs(ys.max()-680f/h)<.05f)
    }

    @Test fun exteriorCleanupRemovesThinConnectedBandButPreservesIsolatedInk() {
        val engine=io.github.karlagathon.signumpdf.scan.OpenCvScanner
        val src=Bitmap.createBitmap(800,1000,Bitmap.Config.ARGB_8888)
        val paint=Paint().apply{color=android.graphics.Color.BLACK}
        Canvas(src).apply{
            drawColor(android.graphics.Color.WHITE)
            drawRect(0f,0f,3f,1000f,paint)
            drawRect(25f,80f,45f,115f,paint)
        }
        val clean=engine.cleanExterior(src)
        try {
            assertTrue(clean.width in 795..798)
            assertEquals(1000,clean.height)
            assertEquals(android.graphics.Color.BLACK,clean.getPixel(30-(800-clean.width),90))
        } finally { if(clean!==src) clean.recycle(); src.recycle() }
        val ink=Bitmap.createBitmap(800,1000,Bitmap.Config.ARGB_8888)
        Canvas(ink).apply{
            drawColor(android.graphics.Color.WHITE)
            drawRect(0f,80f,4f,115f,paint)
        }
        try { assertTrue(engine.cleanExterior(ink)===ink) } finally { ink.recycle() }
    }

    @Test fun editToolbarOffersCurrentPageCropWithoutChangingOnCancel() {
        val id=open()
        val session=checkNotNull(Sessions.get(id))
        val before=session.current.rev
        try {
            rule.onNodeWithText("Edit").performClick()
            rule.onNodeWithText("Crop").performScrollTo().performClick()
            rule.onNodeWithText("Apply").assertExists()
            rule.onNodeWithText("Cancel").performClick()
            assertEquals(before,session.current.rev)
        } finally { ui { Sessions.close(id); App.home() } }
    }

    @Test fun openCvFindsColouredPageOnTextureAtEveryRightAngle() {
        val engine = io.github.karlagathon.signumpdf.scan.OpenCvScanner
        assertTrue(engine.initialize())
        val original = Bitmap.createBitmap(800,720,Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        Canvas(original).apply {
            drawColor(android.graphics.Color.rgb(162,150,138))
            // Fine fabric-like stripes and a large competing frame touching the image border.
            repeat(180) { y ->
                paint.color = android.graphics.Color.rgb(153+(y%3)*7,141+(y%3)*7,129+(y%3)*7)
                drawRect(0f,y*4f,800f,y*4f+2f,paint)
            }
            paint.color = android.graphics.Color.rgb(75,65,56)
            drawRect(0f,0f,45f,720f,paint)
            // Similar luminance to the fabric but clearly different colour.
            paint.color = android.graphics.Color.rgb(112,173,116)
            drawRect(150f,180f,630f,540f,paint)
            paint.color = android.graphics.Color.rgb(28,38,29)
            paint.textSize = 23f
            repeat(6) { drawText("SYNTHETIC DOCUMENT " + it,185f,225f+44f*it,paint) }
        }
        try {
            for (degrees in listOf(0,90,180,270)) {
                val bmp = if (degrees == 0) original else Bitmap.createBitmap(original,0,0,
                    original.width,original.height,android.graphics.Matrix().apply { postRotate(degrees.toFloat()) },true)
                try {
                    val pixels = IntArray(bmp.width*bmp.height)
                    bmp.getPixels(pixels,0,bmp.width,0,0,bmp.width,bmp.height)
                    val detection = engine.analyze(io.github.karlagathon.signumpdf.scan.QuadDetector.luminance(pixels),
                        bmp.width,bmp.height,pixels)
                    val q = requireNotNull(detection.corners) { "No document at " + degrees }
                    val xs=(0..3).map { q[2*it] }; val ys=(0..3).map { q[2*it+1] }
                    val expected = when (degrees) {
                        90 -> floatArrayOf(.25f,.1875f,.75f,.7875f)
                        180 -> floatArrayOf(.2125f,.25f,.8125f,.75f)
                        270 -> floatArrayOf(.25f,.2125f,.75f,.8125f)
                        else -> floatArrayOf(.1875f,.25f,.7875f,.75f)
                    }
                    val actual = floatArrayOf(xs.min(),ys.min(),xs.max(),ys.max())
                    assertTrue("Wrong document at " + degrees + ": " + actual.toList(),
                        actual.indices.all { kotlin.math.abs(actual[it]-expected[it]) < .06f })
                } finally { if (bmp !== original) bmp.recycle() }
            }
        } finally { original.recycle() }
    }

    @Test fun openCvRejectsFrameTouchingBackgroundWithoutPaper() {
        val engine = io.github.karlagathon.signumpdf.scan.OpenCvScanner
        assertTrue(engine.initialize())
        val w=640; val h=480
        val gray=IntArray(w*h) { i ->
            val x=i%w; val y=i/w
            if (x < 100) 40 else 145+(y%5)*3
        }
        assertTrue(engine.analyze(gray,w,h).corners == null)
    }

    @Test fun openCvProcessesSyntheticReceiptAtCaptureResolution() {
        val engine = io.github.karlagathon.signumpdf.scan.OpenCvScanner
        assertTrue(engine.initialize())
        val original = Bitmap.createBitmap(960, 720, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        Canvas(original).apply {
            drawColor(android.graphics.Color.DKGRAY)
            paint.color = android.graphics.Color.WHITE
            drawRect(140f, 60f, 820f, 660f, paint)
            paint.color = android.graphics.Color.BLACK
            paint.textSize = 28f
            repeat(10) { drawText("TEST 123.45  Item " + it, 190f, 140f + 48f * it, paint) }
        }
        val pixels = IntArray(960*720)
        original.getPixels(pixels,0,960,0,0,960,720)
        val detection = engine.analyze(io.github.karlagathon.signumpdf.scan.QuadDetector.luminance(pixels),960,720)
        val corners = requireNotNull(detection.corners)
        assertTrue(corners[0] < 0.16 && corners[0] > 0.11)
        assertTrue(corners[4] > 0.84 && corners[5] > 0.90)
        val flat = engine.rectify(original,corners)
        assertTrue(flat.width in 666..715)
        val output = engine.enhance(flat,io.github.karlagathon.signumpdf.scan.ScanFilter.DOCUMENT_BW_EXPLICIT)
        assertTrue(output.binary && !output.fallback)
        assertEquals(flat.width,output.bitmap.width)
        val binary = IntArray(output.bitmap.width*output.bitmap.height)
        output.bitmap.getPixels(binary,0,output.bitmap.width,0,0,output.bitmap.width,output.bitmap.height)
        assertTrue(binary.all { it == -1 || it == android.graphics.Color.BLACK })
        assertTrue(binary.count { it == android.graphics.Color.BLACK } > 1000)
        val evidence = File(ctx.filesDir,"screens").apply { mkdirs() }
        listOf("120-receipt-original" to original, "120-receipt-warp" to flat, "120-receipt-binary" to output.bitmap)
            .forEach { (name,bitmap) ->
                File(evidence,"$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                bitmap.recycle()
            }
    }

    @Test fun g0_scanFilterAndPdfPreserveFineRulesAtSourceResolution() {
        val width = 803
        val height = 601
        val png = File(ctx.cacheDir, "scan-rules.png")
        val source = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        source.eraseColor(android.graphics.Color.WHITE)
        for (x in 43..746) source.setPixel(x, 101, android.graphics.Color.BLACK)
        for (y in 102..501) source.setPixel(59, y, android.graphics.Color.BLACK)
        png.outputStream().use { source.compress(Bitmap.CompressFormat.PNG, 100, it) }
        source.recycle()
        val preview = checkNotNull(io.github.karlagathon.signumpdf.ui.scan.renderScanPage(
            io.github.karlagathon.signumpdf.ui.scan.ScanPage(
                png, filter = io.github.karlagathon.signumpdf.scan.ScanFilter.DOCUMENT_BW
            )
        ))
        assertTrue(preview.binary)
        assertFalse(preview.fallback)
        val output = File(ctx.cacheDir, "scan-rules.pdf")
        io.github.karlagathon.signumpdf.pdf.PdfTools.scanPagesToPdf(1, output, a4 = false) {
            Triple(preview.bitmap, preview.binary, 0.96f)
        }
        PDDocument.load(output).use { doc ->
            val resources = doc.getPage(0).resources
            val image = resources.getXObject(resources.xObjectNames.single()) as com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
            assertEquals(1, image.bitsPerComponent)
            assertEquals(width, image.width)
            assertEquals(height, image.height)
            val bitmap = image.image
            for (x in 43..746) assertEquals(android.graphics.Color.BLACK, bitmap.getPixel(x, 101))
            for (y in 102..501) assertEquals(android.graphics.Color.BLACK, bitmap.getPixel(59, y))
            assertEquals(android.graphics.Color.WHITE, bitmap.getPixel(0, 0))
            bitmap.recycle()
        }
        png.delete()
        output.delete()
    }

    @Test fun g1_defaultScanKeepsColourAndSourceDimensions() {
        val png = File(ctx.cacheDir, "scan-colour-stamp.png")
        val source = Bitmap.createBitmap(803, 601, Bitmap.Config.ARGB_8888)
        try {
            Canvas(source).apply {
                drawColor(android.graphics.Color.WHITE)
                drawRect(127f, 148f, 258f, 233f, Paint().apply { color = 0xff244dbc.toInt() })
            }
            png.outputStream().use { source.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val preview = checkNotNull(io.github.karlagathon.signumpdf.ui.scan.renderScanPage(
                io.github.karlagathon.signumpdf.ui.scan.ScanPage(png)
            ))
            try {
                assertFalse(preview.binary)
                assertEquals(source.width, preview.bitmap.width)
                assertEquals(source.height, preview.bitmap.height)
                val blue = preview.bitmap.getPixel(180, 190)
                assertTrue("The blue stamp retains its colour",
                    android.graphics.Color.blue(blue) > android.graphics.Color.red(blue) + 35)
            } finally { preview.bitmap.recycle() }
        } finally {
            source.recycle()
            png.delete()
        }
    }

    @Test fun g_scanRestoresDirectPreviewAndProtectsUnsavedPages() {
        ui { ScanSession.clear(ctx) }
        val source = page(android.graphics.Color.BLACK, "SAMPLE")
        ScanSession.save(ctx, listOf(ScanSession.Page(source.absolutePath)))
        ui { App.home(); App.snack.currentSnackbarData?.dismiss() }
        ui { App.go(Screen.Scan) }
        rule.waitUntil(15_000) { rule.onAllNodesWithTag("scan_finish").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(rule.onAllNodesWithTag("choose_signum").fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodesWithTag("cameraScan").fetchSemanticsNodes().isEmpty())
        rule.waitUntil(15_000) { rule.onAllNodesWithTag("scan_expand_preview").fetchSemanticsNodes().isNotEmpty() }
        // next update: page tools visible (Filter, Crop, Rotate, Retake); Continue, Share, Save, Export, Done below
        rule.onNodeWithTag("scan_preview").assertExists()
        listOf("scan_continue", "scan_finish", "scan_filters", "scan_quick_crop",
            "scan_quick_rotate", "scan_quick_retake", "scan_more_tools").forEach { tag -> rule.onNodeWithTag(tag).assertExists() }
        rule.onNodeWithTag("scan_expand_preview").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("scan_full_preview").fetchSemanticsNodes().isNotEmpty() }
        shot("50b_scan_fullscreen")
        rule.onNodeWithContentDescription("Show document controls").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("scan_filters").fetchSemanticsNodes().isNotEmpty() }
        shot("50c_scan_review")
        // A look is previewed until Apply. Other looks sit under "Other filters".
        rule.waitUntil(15_000) {
            rule.onAllNodes(androidx.compose.ui.test.hasTestTag("scan_filters") and androidx.compose.ui.test.isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("scan_filters").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("scan_look_original").fetchSemanticsNodes().isNotEmpty() }
        val originalRecipe = ScanSession.load(ctx).single().filter
        rule.onNodeWithTag("scan_look_original").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        assertEquals(originalRecipe, ScanSession.load(ctx).single().filter)
        rule.onNodeWithText(ctx.getString(R.string.apply)).performClick()
        rule.waitForIdle()
        assertEquals("ORIGINAL", ScanSession.load(ctx).single().filter)
        // the page renders again with the new look; the Filter button is enabled once it is shown
        fun filtersReady() = rule.waitUntil(15_000) {
            rule.onAllNodes(androidx.compose.ui.test.hasTestTag("scan_filters") and androidx.compose.ui.test.isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        filtersReady()
        rule.onNodeWithTag("scan_filters").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("scan_filters_other").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("scan_filters_other").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("scan_look_document_bw").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("scan_look_document_bw").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.onNodeWithText(ctx.getString(R.string.apply)).performClick()
        rule.waitForIdle()
        assertEquals("DOCUMENT_BW_EXPLICIT", ScanSession.load(ctx).single().filter)
        // Cancel keeps the applied look
        filtersReady()
        rule.onNodeWithTag("scan_filters").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Cancel").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()
        assertEquals("DOCUMENT_BW_EXPLICIT", ScanSession.load(ctx).single().filter)
        // categorized panel: one category at a time, existing actions reachable, clear close button
        rule.onNodeWithTag("scan_more_tools").performClick()
        rule.onNodeWithTag("scan_tools_panel").assertExists()
        listOf("scan_edit_crop", "scan_rotate_right", "scan_panel_filters").forEach { tag -> rule.onNodeWithTag(tag).assertExists() }
        shot("50d_scan_tools_panel")
        // the panel tab, not the new Export button under the page
        rule.onNode(hasText("Export") and androidx.compose.ui.test.SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab)).performClick()
        listOf("scan_export_jpg", "scan_export_png").forEach { tag -> rule.onNodeWithTag(tag).assertExists() }
        assertTrue(rule.onAllNodesWithTag("scan_rescan").fetchSemanticsNodes().isEmpty())
        rule.onNodeWithText("Manage").performClick()
        listOf("scan_panel_continue", "scan_insert_gallery", "scan_detect_blank").forEach { tag -> rule.onNodeWithTag(tag).assertExists() }
        // the panel's own Close (the filter hint under the page has a Close as well)
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Close") and androidx.compose.ui.test.hasAnyAncestor(
            androidx.compose.ui.test.hasTestTag("scan_tools_panel"))).performClick()
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithTag("scan_tools_panel").fetchSemanticsNodes().isEmpty())
        assertTrue(ScanSession.load(ctx).single().file == source.absolutePath)
        rule.onNodeWithTag("scan_finish").performClick()
        // 1.3.7 redesign (1.8 / 1.10): the save sheet — Share sits on the review screen, Done appears after saving
        rule.onNodeWithTag("scan_ready_save").assertExists()
        assertTrue(rule.onAllNodesWithTag("scan_ready_done").fetchSemanticsNodes().isEmpty())
        rule.onNodeWithText(ctx.getString(R.string.scan_back_to_editing)).performScrollTo().performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Keep scanning").performClick()
        assertTrue(ScanSession.load(ctx).single().file == source.absolutePath)
        ui { ScanSession.clear(ctx); App.home() }
    }

    @Test fun h_previewRetainsPageOrderFilterAndRotation() {
        ui { ScanSession.clear(ctx) }
        val pages = listOf(page(android.graphics.Color.BLACK, "ONE"), page(android.graphics.Color.BLACK, "TWO"))
        ScanSession.save(ctx, pages.map { ScanSession.Page(it.absolutePath, filter = "ORIGINAL") })
        ui { App.home(); App.go(Screen.Scan) }
        rule.waitUntil(15_000) { rule.onAllNodesWithTag("scan_finish").fetchSemanticsNodes().isNotEmpty() }
        // redesign 1.8: the page thumbnails replace the previous / next arrows
        rule.onNodeWithTag("scan_thumb_1").performClick()
        rule.waitForIdle()
        Thread.sleep(800)
        rule.onNodeWithTag("scan_more_tools").performClick()
        rule.onNodeWithText(ctx.getString(R.string.scan_cat_manage)).performClick()
        rule.onNodeWithTag("scan_move_earlier").performClick()
        rule.waitForIdle()
        Thread.sleep(800)
        rule.onNodeWithTag("scan_more_tools").performClick()
        rule.onNodeWithText(ctx.getString(R.string.scan_edit_enhance)).performClick()
        rule.onNodeWithTag("scan_rotate_right").performClick()
        rule.waitForIdle()
        val restored = ScanSession.load(ctx)
        assertEquals(listOf(pages[1].absolutePath, pages[0].absolutePath), restored.map { it.file })
        assertEquals(90, restored[0].rotation)
        assertEquals("ORIGINAL", restored[0].filter)
        shot("50_scan_page_preview")
        ui { ScanSession.clear(ctx); App.home() }
    }

    @Test fun i_recentsClearConfirmationAndSettingsBottom() {
        val historyFile = File(ctx.cacheDir, "SAMPLE-HISTORY.pdf")
        fixture().copyTo(historyFile, overwrite = true)
        val uri = android.net.Uri.fromFile(historyFile).toString()
        ui {
            App.home()
            io.github.karlagathon.signumpdf.data.Prefs.addRecent(
                io.github.karlagathon.signumpdf.data.RecentDoc(
                    uri, historyFile.name, historyFile.length(), "application/pdf",
                    System.currentTimeMillis(), historyFile.path,
                )
            )
        }
        try {
            rule.onNodeWithText("View all").performScrollTo().performClick()
            rule.onNodeWithText(historyFile.name).assertExists()
            shot("52_recent_documents")
            rule.onNodeWithText("Clear all").performClick()
            rule.onNodeWithText("Clear recent documents?").assertExists()
            shot("53_clear_recent_confirmation")
            rule.onNodeWithText("Cancel").performClick()
            rule.onNodeWithText(historyFile.name).assertExists()
            rule.onNodeWithText("Clear all").performClick()
            rule.onNode(hasText("Clear all") and hasAnyAncestor(isDialog())).performClick()
            rule.onNodeWithText(historyFile.name).assertDoesNotExist()
            assertTrue(historyFile.isFile)
            ui { App.home(); App.go(Screen.Settings) }
            rule.onNodeWithTag("settings_section_${R.string.about}").performScrollTo()
            shot("54_settings_bottom")
            rule.onNodeWithTag("settings_section_${R.string.about}").performClick()
        } finally {
            ui { io.github.karlagathon.signumpdf.data.Prefs.removeRecent(uri); App.home() }
            historyFile.delete()
        }
    }

    @Test fun j_addTextPreviewFontAndExactSize() {
        val id = open()
        val session = checkNotNull(Sessions.get(id))
        try {
            // Uredi v2 (15.12.2026): Text in the tool card, then a tap on the page — no form in between
            io.github.karlagathon.signumpdf.data.Prefs.putLastTextStyle("pt-sans|12.375|false|false|false|-16777216")
            rule.onNodeWithText("Edit").performClick()
            rule.onNodeWithTag("dock_text").performScrollTo().performClick()
            shot("56_text_tool_on")
            rule.waitUntil(10_000) {
                rule.onAllNodesWithTag("new_text_placement_0", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            rule.onNodeWithTag("new_text_placement_0", useUnmergedTree = true).performTouchInput {
                click(androidx.compose.ui.geometry.Offset(width * 0.3f, height * 0.3f))
            }
            rule.waitUntil(10_000) {
                rule.onAllNodesWithTag("new_text_on_page", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            rule.onNodeWithTag("new_text_on_page").assertExists()
            rule.onNodeWithTag("new_text_on_page").performClick()
            rule.onNodeWithTag("new_text_on_page").performTextInput("Čaša Љубав Straße")
            assertTrue(session.current.overlays.isEmpty())
            finishPaletteEdit()
            rule.waitUntil(20_000) { session.current.overlays.any { it.text == "Čaša Љубав Straße" } }
            val overlay = session.current.overlays.single { it.text == "Čaša Љубав Straße" }
            assertEquals("pt-sans", overlay.fontFamilyId)
            assertEquals(12.375f, overlay.fontSize)
        } catch (failure: AssertionError) {
            shot("56_text_editor_failure")
            throw failure
        } finally {
            ui { Sessions.close(id); App.home() }
        }
    }

    @Test fun addTextCanContinueWithEmptySampleAndCancelOnPage() {
        val id = open()
        val session = checkNotNull(Sessions.get(id))
        try {
            rule.onNodeWithText("Edit").performClick()
            rule.onNodeWithTag("dock_text").performScrollTo().performClick()
            assertTrue(session.current.overlays.isEmpty())
            rule.waitUntil(10_000) {
                rule.onAllNodesWithTag("new_text_placement_0", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            rule.onNodeWithTag("new_text_placement_0", useUnmergedTree = true).performTouchInput {
                click(androidx.compose.ui.geometry.Offset(width * 0.3f, height * 0.3f))
            }
            rule.waitUntil(10_000) {
                rule.onAllNodesWithTag("new_text_on_page", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            // Uredi v2: there is no Cancel any more — ✕ with an empty text leaves nothing behind
            rule.onNodeWithTag("new_text_on_page").performClick()
            assertTrue(session.current.overlays.isEmpty())
            finishPaletteEdit()
            rule.waitForIdle()
            assertTrue(session.current.overlays.isEmpty())
        } finally {
            ui { Sessions.close(id); App.home() }
        }
    }

    @Test fun z_localDiagnosticReportRejectsPrivateExceptionContent() {
        val activity = rule.activity
        val diagnostic = io.github.karlagathon.signumpdf.diagnostics.Diagnostics
        val secrets = listOf("private-filename.pdf", "content://secret/document", "UNIQUE_API_KEY_123")
        try {
            ui {
                diagnostic.setEnabled(activity, true)
                diagnostic.clear(activity)
                diagnostic.failure(java.io.IOException(secrets.joinToString("\n")))
                val ticket = diagnostic.begin(io.github.karlagathon.signumpdf.diagnostics.Diagnostics.Operation.PDF_SAVE)
                diagnostic.finish(ticket, io.github.karlagathon.signumpdf.diagnostics.Diagnostics.Outcome.CANCELLED)
                diagnostic.stop()
            }
            val report = kotlinx.coroutines.runBlocking {
                diagnostic.report(io.github.karlagathon.signumpdf.diagnostics.Diagnostics.Coverage.DAY, false)
            }
            assertTrue(report.contains("handled_IO_FAILURE=1"))
            assertTrue(report.contains("PDF_SAVE success=0 failure=0 cancelled=1"))
            for (secret in secrets) assertFalse(report.contains(secret))
        } finally {
            ui { diagnostic.setEnabled(activity, false); diagnostic.clear(activity) }
        }
    }

    /** 1.3.8: the menu's ✕ became "Hide"; finishing an edit (a tap beside it for users) is the menu's custom action */
    private fun finishPaletteEdit() {
        val node = rule.onNodeWithTag("floating_palette").fetchSemanticsNode()
        val action = node.config[androidx.compose.ui.semantics.SemanticsActions.CustomActions].last()
        rule.runOnIdle { action.action() }
        rule.waitForIdle()
    }
}
