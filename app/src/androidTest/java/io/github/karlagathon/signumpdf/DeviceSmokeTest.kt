package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.data.ThemeMode
import io.github.karlagathon.signumpdf.ocr.OcrEngine
import io.github.karlagathon.signumpdf.office.OfficeConvert
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.Redactor
import io.github.karlagathon.signumpdf.sign.SignatureVault
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.home.QuickPrint
import kotlinx.coroutines.runBlocking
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
 * End-to-end checks on a real Android system (emulator in CI): the real app UI, Android's PdfRenderer,
 * ML Kit's bundled OCR model, the Android print spooler. Screenshots are captured from the running app
 * into files/screens (pulled by CI) – they are real captures, not mockups.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class DeviceSmokeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private val ctx get() = instr.targetContext
    private val device get() = UiDevice.getInstance(instr)

    /** Dismisses system dialogs of the slow CI emulator (e.g. "Pixel Launcher isn't responding") – not Signum's. */
    private fun dismissSystemDialogs() {
        repeat(3) {
            val w = device.findObject(By.text("Wait")) ?: device.findObject(By.text("Close app")) ?: return
            w.click(); Thread.sleep(600)
        }
    }

    private fun shot(name: String, settleMs: Long = 900) {
        rule.waitForIdle(); Thread.sleep(settleMs); dismissSystemDialogs(); rule.waitForIdle(); Thread.sleep(300)
        val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
        val bmp = instr.uiAutomation.takeScreenshot() ?: return
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun ui(block: () -> Unit) { instr.runOnMainSync(block); rule.waitForIdle() }

    @Test fun printedSerbianCyrillicUsesLocalModelAndPageCoordinates() {
        val bitmap = Bitmap.createBitmap(1500, 360, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 56f }
        canvas.drawText("Љиљана Ђорђевић", 80f, 130f, paint)
        canvas.drawText("Број документа 2026", 80f, 220f, paint)
        val previous = Prefs.cyrillicOcr
        try {
            Prefs.cyrillicOcr = true
            val result = runBlocking { OcrEngine.recognize(bitmap, 0.5f) }
            val text = result.lines.joinToString(" ") { it.text }
            assertTrue(text, text.contains("Љиљана Ђорђевић") && text.contains("2026"))
            assertTrue(result.words.isNotEmpty())
            assertTrue(result.words.all { it.box.left >= 0 && it.box.top >= 0 && it.box.right <= 750f && it.box.bottom <= 180f })
        } finally { Prefs.cyrillicOcr = previous; bitmap.recycle() }
    }

    private fun fixturePdf(): File {
        val f = File(ctx.cacheDir, "device-fixture.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            val font = PdfEngine.fontStream().use { PDType0Font.load(d, it) }
            PDPageContentStream(d, p).use { cs ->
                cs.beginText(); cs.setFont(font, 22f); cs.newLineAtOffset(60f, 760f); cs.showText("Service Agreement 2026"); cs.endText()
                cs.beginText(); cs.setFont(font, 12f); cs.newLineAtOffset(60f, 720f); cs.showText("Contract number 42 – čćšđž ÄÖÜ"); cs.endText()
                var y = 690f
                repeat(18) { i -> cs.beginText(); cs.setFont(font, 11f); cs.newLineAtOffset(60f, y); cs.showText("Clause ${i + 1}: The parties agree to the terms described in this synthetic test document."); cs.endText(); y -= 18f }
                cs.beginText(); cs.setFont(font, 11f); cs.newLineAtOffset(60f, 200f); cs.showText("Signature:"); cs.endText()
            }
            d.save(f)
        }
        return f
    }

    private fun signatureBitmap(): Bitmap {
        val b = Bitmap.createBitmap(600, 200, Bitmap.Config.ARGB_8888) // fully transparent background
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(10, 20, 90); strokeWidth = 9f; style = Paint.Style.STROKE }
        val c = Canvas(b)
        c.drawLine(30f, 150f, 200f, 40f, p); c.drawLine(200f, 40f, 300f, 160f, p); c.drawLine(300f, 160f, 420f, 50f, p); c.drawLine(420f, 50f, 570f, 140f, p)
        return b
    }

    private fun openInWorkspace(f: File, mode: WsMode): String {
        var id: String? = null
        ui { App.openFile(f, "Service-Agreement.pdf") { s -> id = s.id; App.go(Screen.Workspace(s.id, mode)) } }
        rule.waitUntil(30_000) { id != null && App.top is Screen.Workspace }
        rule.waitForIdle()
        return id!!
    }

    @Test fun a_homeDarkAndLight() {
        ui { Prefs.setTheme(ThemeMode.DARK) }
        // next update: Home buttons Open, Scan, Sign, Print
        assertTrue(rule.onAllNodesWithTag("home_print").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithTag("home_sign").fetchSemanticsNodes().isNotEmpty())
        shot("01_home_dark")
        ui { Prefs.setTheme(ThemeMode.LIGHT) }
        shot("02_home_light")
        ui { App.go(Screen.Tools) }; shot("03_tools_light")
        ui { App.home(); Prefs.setTheme(ThemeMode.DARK); App.go(Screen.Tools) }; shot("04_tools_dark")
        ui { App.home(); App.go(Screen.Settings) }; shot("05_settings_dark")
        ui { App.home(); App.go(Screen.Convert) }; shot("06_convert_dark")
        ui { App.home(); App.go(Screen.Profile) }; shot("06b_profile_backup_certs")
        ui { App.home(); App.go(Screen.MyData) }; shot("06c_my_data")
        ui { App.home(); App.go(Screen.Batch(emptyList())) }; shot("06d_batch")
        ui { App.home(); App.go(Screen.Tool(io.github.karlagathon.signumpdf.ui.ToolKind.SANITIZE)) }; shot("06e_sanitize")
        ui { App.home() }
    }

    @Test fun b_editSignExportOnDevice() {
        val sig = SignatureVault.addBitmap("Test signature", signatureBitmap())
        ui { App.go(Screen.Signatures) }; shot("07_signature_library")
        ui { App.home() }
        val id = openInWorkspace(fixturePdf(), WsMode.EDIT)
        shot("08_editor_edit_mode", 3000)
        val s = Sessions.get(id)!!
        // native text edit through the real engine on the device
        val run = PdfEngine.scanPage(s.current.rev, 0).runs.first { it.text.startsWith("Contract number 42") }
        runBlocking(kotlinx.coroutines.Dispatchers.Main) { s.commitNative { a, b -> PdfEngine.replaceText(a, b, 0, run.opIndices, "Contract number 77 – čćšđž ÄÖÜ") } }
        // place the transparent signature on the page (display space points)
        ui { s.setOverlays(listOf(Overlay("sig1", OverlayKind.SIGNATURE, 0, 200f, 620f, 180f, 60f, ref = sig.id, lockAspect = true))) }
        Thread.sleep(1500)
        shot("09_editor_signature_placed")
        val out = runBlocking { s.exportCurrent(ctx, stampSignatures = false) }
        val text = PdfEngine.withDoc(out) { PDFTextStripper().getText(it) }
        assertTrue(text.contains("Contract number 77"))
        assertFalse(text.contains("Contract number 42"))
        // render the exported page with Android's own PdfRenderer: stroke pixels dark, transparent area white
        PageRenderer(out).use { r ->
            val bmp = r.renderBlocking(0, 595, 842, print = true)!!
            // signature box centre 200,620 size 180x60 -> corners of the box must stay white (alpha respected)
            val corner = bmp.getPixel(115, 595)
            assertTrue("signature background must be transparent (no white box over text)", Color.red(corner) > 235 && Color.green(corner) > 235)
            var dark = 0
            for (x in 112..288) for (y in 592..648) { val px = bmp.getPixel(x, y); if (Color.blue(px) > Color.red(px) + 30 && Color.red(px) < 120) dark++ }
            assertTrue("signature strokes must be visible ($dark)", dark > 40)
        }
        ui { App.go(Screen.SmartRead(id)) }
        Thread.sleep(2500); shot("10_smart_read")
        ui { App.back() }
        // Quick Print of the current (edited + signed) revision -> Android print UI with preview
        ui { QuickPrint.printSession(s) }
        val opened = device.wait(Until.hasObject(By.pkg("com.android.printspooler")), 60_000)
        assertTrue("Android print UI did not open", opened == true)
        Thread.sleep(3500)
        shot("11_print_preview_system")
        device.pressBack(); Thread.sleep(800)
        if (device.hasObject(By.pkg("com.android.printspooler"))) device.pressBack()
        ui { App.home() }
    }

    @Test fun c_ocrOfflineOnDevice() {
        val b = Bitmap.createBitmap(1400, 400, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.drawColor(Color.WHITE)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 64f }
        c.drawText("Rechnung Nummer 4711", 60f, 150f, p)
        c.drawText("Größe Straße čćšđž", 60f, 300f, p)
        val res = runBlocking { OcrEngine.recognize(b, 1f) }
        val all = res.lines.joinToString(" ") { it.text }
        assertTrue("OCR result: $all", all.contains("Rechnung") && all.contains("4711"))
    }

    @Test fun d_officeAndRedactionOnDevice() {
        val docx = File(ctx.cacheDir, "sample.docx")
        instr.context.assets.open("sample.docx").use { i -> docx.outputStream().use { i.copyTo(it) } }
        val pdf = File(ctx.cacheDir, "sample-docx.pdf")
        val rep = OfficeConvert.toPdf(docx, pdf)
        assertTrue(rep.pages >= 2)
        assertTrue(PdfEngine.withDoc(pdf) { PDFTextStripper().getText(it) }.contains("Signum Fixture Report"))
        val id = openInWorkspace(pdf, WsMode.VIEW)
        shot("12_office_converted_view", 4000)
        // permanent redaction with Android's renderer
        val src = fixturePdf()
        val run = PdfEngine.scanPage(src, 0).runs.first { it.text.startsWith("Contract number") }
        val out = File(ctx.cacheDir, "redacted.pdf")
        val r = PageRenderer(src).use { rr -> Redactor.redact(src, out, mapOf(0 to listOf(run.bounds)), 150, { pg, w, h -> rr.renderBlocking(pg, w, h, print = true) }) }
        assertTrue(r.verified)
        val t = PdfEngine.withDoc(out) { PDFTextStripper().getText(it) }
        assertFalse(t.contains("Contract number"))
        assertTrue(t.contains("Service Agreement 2026"))
        ui { Sessions.close(id) }
        val rid = openInWorkspace(out, WsMode.VIEW)
        shot("13_redacted_copy", 4000)
        ui { Sessions.close(rid) }
        ui { App.home() }
        assertEquals(Screen.Home, App.top)
    }
}
