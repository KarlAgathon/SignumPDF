package io.github.karlagathon.signumpdf

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.karlagathon.signumpdf.data.Backup
import io.github.karlagathon.signumpdf.data.Crypto
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.Redactor
import io.github.karlagathon.signumpdf.scan.ScanSession
import io.github.karlagathon.signumpdf.ui.lock.AppLock
import io.github.karlagathon.signumpdf.ui.lock.PinRules
import io.github.karlagathon.signumpdf.ui.workspace.markupColorFor
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class Release111UnitTest {
    private lateinit var ctx: Context
    private lateinit var dir: File

    @Before fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        PDFBoxResourceLoader.init(ctx); PdfEngine.init(ctx)
        dir = File(ctx.cacheDir, "r111").apply { deleteRecursively(); mkdirs() }
        ctx.getSharedPreferences("signum", Context.MODE_PRIVATE).edit().clear().commit()
    }

    // ------------------------------------------------------------------ BUG 02 redaction output

    @Test fun redactionRemovesTextAndImagePixelsAndLeavesNoOldRevision() {
        val src = File(dir, "src.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            val red = Bitmap.createBitmap(100, 60, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFE01010.toInt()) }
            val img = LosslessFactory.createFromImage(d, red)
            val font = PdfEngine.loadFont(d)
            PDPageContentStream(d, p).use { cs ->
                cs.beginText(); cs.setFont(font, 14f); cs.newLineAtOffset(72f, 700f); cs.showText("IBAN TOPSECRET 4711"); cs.endText()
                cs.beginText(); cs.setFont(font, 14f); cs.newLineAtOffset(72f, 600f); cs.showText("Public line stays"); cs.endText()
                cs.drawImage(img, 300f, 300f, 100f, 60f)
            }
            d.save(src)
        }
        // incremental edit in the source: an old revision with the secret still inside the file
        val src2 = File(dir, "src2.pdf")
        PDDocument.load(src).use { d -> d.documentInformation.title = "TOPSECRET title"; d.documentInformation.cosObject.isNeedToBeUpdated = true; src2.outputStream().use { d.saveIncremental(it) } }
        assertTrue("fixture has two revisions", Regex("%%EOF").findAll(src2.readBytes().toString(Charsets.ISO_8859_1)).count() >= 2)
        val textArea = RectF2(60f, 842f - 718f, 260f, 842f - 694f)
        val imageArea = RectF2(290f, 842f - 370f, 410f, 842f - 290f)
        val out = File(dir, "red.pdf")
        // the page is rendered by the app; here a white page stands in for Android's renderer
        val r = Redactor.redact(src2, out, mapOf(0 to listOf(textArea, imageArea)), 150, { _, w, h -> Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(-1) } })
        assertTrue(r.verified)
        val t = PdfEngine.withDoc(out) { PDFTextStripper().getText(it) }
        assertFalse(t.contains("TOPSECRET")); assertTrue(t.contains("Public line stays"))
        assertFalse(PdfTools.search(PdfTools.pageTexts(out), "TOPSECRET").isNotEmpty())
        // one revision only (a full rewrite, nothing to recover from an older part of the file)
        val raw = out.readBytes().toString(Charsets.ISO_8859_1)
        assertEquals(1, Regex("%%EOF").findAll(raw).count())
        assertFalse(raw.contains("TOPSECRET"))
        PdfEngine.withDoc(out) { d ->
            val res = d.getPage(0).resources
            val imgs = res.xObjectNames.map { res.getXObject(it) }.filterIsInstance<PDImageXObject>()
            assertEquals("page is one burned-in image", 1, imgs.size)
            val bmp = imgs[0].image
            val k = bmp.width / 595.28f
            // the black box is in the output itself (visible in every viewer and in print) …
            val bx = (350 * k).toInt(); val by = ((842 - 330) * k).toInt()
            val px = bmp.getPixel(bx, by)
            assertTrue("redacted image area must be black (%08x)".format(px), (px shr 16 and 255) < 40 && (px shr 8 and 255) < 40 && (px and 255) < 40)
            // … and no red pixel of the original image survives anywhere
            var redPx = 0
            for (y in 0 until bmp.height step 3) for (x in 0 until bmp.width step 3) { val c = bmp.getPixel(x, y); if ((c shr 16 and 255) > 180 && (c shr 8 and 255) < 80) redPx++ }
            assertEquals(0, redPx)
        }
        // saving the redacted copy again (Save as / share export) keeps it clean
        val again = File(dir, "again.pdf")
        PdfEngine.withDoc(out) { d -> PdfEngine.saveVerified(d, again) }
        assertFalse(PdfEngine.withDoc(again) { PDFTextStripper().getText(it) }.contains("TOPSECRET"))
    }

    // ------------------------------------------------------------------ BUG 04 backup / restore safety

    @Test fun backupRestoreIsCheckedBeforeAnythingChanges() {
        val sp = ctx.getSharedPreferences("signum", Context.MODE_PRIVATE)
        sp.edit().putString("p_name", "Owner").putBoolean("app_lock", true).putString("lock_pin_v", "VERIFIER").putBoolean("lock_bio", true).commit()
        Prefs.init(ctx)
        val data = Backup.create(ctx, "pw123456".toCharArray())
        val json = JSONObject(String(Crypto.openWithPassword(data, "pw123456".toCharArray())))
        val prefs = json.getJSONObject("prefs")
        assertTrue(prefs.has("p_name"))
        // the app lock (PIN verifier, lock state) is device-only and never in a backup
        assertFalse(prefs.has("lock_pin_v")); assertFalse(prefs.has("lock_bio")); assertFalse(prefs.has("app_lock"))
        // wrong password / damaged file / other file: rejected, nothing changed
        sp.edit().putString("p_name", "Current").commit()
        for ((bytes, pw) in listOf(data to "wrong!!", data.copyOf().also { it[it.size - 3] = (it[it.size - 3] + 1).toByte() } to "pw123456")) {
            try { Backup.restore(ctx, bytes, pw.toCharArray()); fail() } catch (e: Crypto.WrongPassword) { }
            assertEquals("Current", sp.getString("p_name", null))
        }
        val other = Crypto.withPassword(JSONObject().put("app", "Something else").toString().toByteArray(), "pw".toCharArray())
        try { Backup.check(other, "pw".toCharArray()); fail() } catch (e: Backup.UnsupportedBackup) { }
        val newer = Crypto.withPassword(JSONObject().put("app", "Signum PDF").put("v", 9).put("prefs", JSONObject()).toString().toByteArray(), "pw".toCharArray())
        try { Backup.check(newer, "pw".toCharArray()); fail() } catch (e: Backup.UnsupportedBackup) { }
        assertEquals("Current", sp.getString("p_name", null))
    }

    // ------------------------------------------------------------------ BUG 05 app lock

    @Test fun pinVerifierAndLockout() {
        val v = PinRules.verifier("4711")
        assertEquals(48, v.size)
        assertTrue(PinRules.matches("4711", v)); assertFalse(PinRules.matches("4712", v)); assertFalse(PinRules.matches("471", v))
        assertFalse("verifier must not contain the PIN", String(v, Charsets.ISO_8859_1).contains("4711"))
        assertFalse(PinRules.valid("12a4")); assertTrue(PinRules.valid("0000"))
        assertEquals(0L, PinRules.lockoutMs(4)); assertEquals(30_000L, PinRules.lockoutMs(5)); assertEquals(60_000L, PinRules.lockoutMs(6))
        assertEquals(3_600_000L, PinRules.lockoutMs(40))
    }

    @Test fun lockFrom110IsKeptOnUpdateAndNotAskedAgain() {
        ctx.getSharedPreferences("signum", Context.MODE_PRIVATE).edit().putBoolean("app_lock", true).commit()
        AppLock.init(ctx)
        assertTrue(AppLock.enabled); assertTrue(AppLock.bio); assertTrue(AppLock.onboardingDone)
        // a 1.1.0 user without lock gets the one-time setup screen
        ctx.getSharedPreferences("signum", Context.MODE_PRIVATE).edit().clear().commit()
        AppLock.init(ctx)
        assertFalse(AppLock.enabled); assertFalse(AppLock.onboardingDone)
    }

    // ------------------------------------------------------------------ BUG 08 markup colours

    @Test fun markupColourIsPredictable() {
        val yellow = 0xFFFFEB3B.toInt(); val blue = 0xFF1565C0.toInt()
        val H = io.github.karlagathon.signumpdf.pdf.MarkupType.HIGHLIGHT; val U = io.github.karlagathon.signumpdf.pdf.MarkupType.UNDERLINE
        val S = io.github.karlagathon.signumpdf.pdf.MarkupType.STRIKEOUT
        assertEquals(yellow, markupColorFor(H, yellow, false))
        assertEquals(0xFFD32F2F.toInt(), markupColorFor(U, yellow, false))
        assertEquals(0xFFD32F2F.toInt(), markupColorFor(S, yellow, false))
        // once the user picks a colour it applies to all three, shown under each button
        assertEquals(blue, markupColorFor(U, blue, true)); assertEquals(yellow, markupColorFor(U, yellow, true))
    }

    // ------------------------------------------------------------------ BUG 09 scan session

    @Test fun scanSessionKeepsAcceptedPagesInOrder() {
        val files = (1..3).map { ScanSession.newFile(ctx).apply { writeBytes(byteArrayOf(1, 2, 3)) } }
        val stray = ScanSession.newFile(ctx).apply { writeBytes(byteArrayOf(9)) }
        ScanSession.save(ctx, files.mapIndexed { i, f -> ScanSession.Page(f.absolutePath, rotation = i * 90, filter = "GRAY") })
        val back = ScanSession.load(ctx)
        assertEquals(files.map { it.absolutePath }, back.map { it.file })
        assertEquals(listOf(0, 90, 180), back.map { it.rotation })
        ScanSession.prune(ctx, back.map { it.file })
        assertFalse("retaken / removed shot deleted", stray.exists())
        assertTrue(files.all { it.exists() })
        ScanSession.clear(ctx)
        assertTrue(ScanSession.load(ctx).isEmpty())
    }

    // ------------------------------------------------------------------ BUG 03 languages

    @Test fun everyTextExistsInAllThreeLanguagesWithSamePlaceholders() {
        val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.exists() }
        fun keys(f: File) = Regex("""<string name="([^"]+)"([^>]*)>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(f.readText())
            .filter { !it.groupValues[2].contains("translatable=\"false\"") }.associate { it.groupValues[1] to it.groupValues[3] }
        val en = keys(File(res, "values/strings.xml"))
        for (lang in listOf("values-de", "values-bs")) {
            val o = keys(File(res, "$lang/strings.xml"))
            val missing = en.keys.filter { it != "app_name" && it !in o }
            assertTrue("$lang missing: $missing", missing.isEmpty())
            val ph = Regex("%\\d\\$[sdf+]|%[sd]")
            val bad = en.filter { (k, v) -> o[k] != null && ph.findAll(v).map { it.value }.toSet() != ph.findAll(o[k]!!).map { it.value }.toSet() }.keys
            assertTrue("$lang placeholders differ: $bad", bad.isEmpty())
        }
        // built-in stamps are translated
        val de = keys(File(res, "values-de/strings.xml")); val bs = keys(File(res, "values-bs/strings.xml"))
        assertEquals("CHECKED", en["stamp_checked"]); assertEquals("GEPRÜFT", de["stamp_checked"]); assertEquals("PROVJERENO", bs["stamp_checked"])
        assertFalse(en["d_stamps"]!!.contains("Geprüft"))
    }

    @Test fun noHardcodedTextInUi() {
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }
        val allowed = setOf("Signum", "PDF", "PREMIUM", "PNG", "JPEG", "—", "?", "+", "−", "A−", "A+")
        val bad = ArrayList<String>()
        src.walkTopDown().filter { it.extension == "kt" && "/ui/" in it.path }.forEach { f ->
            Regex("""(?<![A-Za-z])(?:Text|SButton|Hint)\(\s*"([^"$]{2,})"""").findAll(f.readText()).forEach { m ->
                val v = m.groupValues[1]
                // format previews like "24h · 23:10" are not words
                if (v !in allowed && v.any { it.isLetter() } && !Regex("^[0-9hAPM :·.]+$").matches(v)) bad += "${f.name}: $v"
            }
        }
        assertTrue("hardcoded UI text: $bad", bad.isEmpty())
    }

}
