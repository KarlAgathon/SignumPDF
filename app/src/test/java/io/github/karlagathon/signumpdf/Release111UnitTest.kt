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

    @Test fun scanFormatRestartsInAutomatic() {
        Prefs.init(ctx)
        Prefs.putScanLayout("ID_CARD", "LANDSCAPE", 12f, "ID_CARD")
        assertEquals("ID_CARD", Prefs.scanPaper)
        Prefs.init(ctx)
        assertEquals("FIT", Prefs.scanPaper)
        assertEquals("AUTO", Prefs.scanOrientation)
        assertEquals("FIT", Prefs.scanRealSize)
        assertEquals(12f, Prefs.scanMargin, 0.001f)
    }

    @Test fun targetCompressionUsesExactBytesAndCleansDiscardedAttempts() {
        val src = File(dir, "size-test.pdf")
        PdfTools.textToPdf("Preserve this content", src)
        val original = src.readBytes()
        val work = File(dir, "attempts").apply { mkdir() }
        kotlinx.coroutines.runBlocking {
            val exact = PdfTools.compressToTarget(src, work, src.length())
            assertEquals(src.length(), exact.bytes)
            assertTrue(exact.file == null && work.listFiles()!!.isEmpty())
            val tiny = PdfTools.compressToTarget(src, work, 1)
            assertTrue(tiny.bytes > 1)
            assertEquals(tiny.file?.length() ?: src.length(), tiny.bytes)
            assertEquals(listOfNotNull(tiny.file), work.listFiles()!!.toList())
            assertTrue(original.contentEquals(src.readBytes()))
        }
    }

    @Test fun archivalCandidatePreservesSyntheticTextForIndependentValidation() {
        val src = File(dir, "ordinary.pdf")
        PdfTools.textToPdf("Synthetic archive 2026", src)
        val output = File("build/test-output/archive-candidate.pdf")
        output.parentFile!!.mkdirs()
        output.delete()
        src.copyTo(File(output.parentFile, "archive-negative.pdf"), overwrite = true)
        io.github.karlagathon.signumpdf.pdf.PdfArchive.prepareCandidate(ctx, src, output)
        assertEquals(PdfEngine.scanPage(src, 0).runs, PdfEngine.scanPage(output, 0).runs)
    }

    @Test fun emptyPageCandidatesExcludeNativeTextNotesAndPendingMarks() {
        val src = File(dir, "text.pdf")
        PdfTools.textToPdf("1", src)
        val blank = File(dir, "blank.pdf")
        PdfTools.insertBlank(src, blank, 1, PDRectangle.A4)
        assertEquals(listOf(1), PdfTools.emptyPages(blank, emptySet()))
        assertTrue(PdfTools.emptyPages(blank, setOf(1)).isEmpty())
        val annotated = File(dir, "annotated.pdf")
        PdfTools.addNote(blank, annotated, 1, 120f, 80f, "Comment")
        assertTrue(PdfTools.emptyPages(annotated, emptySet()).isEmpty())
    }

    @Test fun reviewedReplacementChangesOnlyTheSelectedOperator() {
        val src = File(dir, "replacement-source.pdf")
        PDDocument().use { doc ->
            repeat(2) {
                val page = PDPage()
                doc.addPage(page)
                PDPageContentStream(doc, page).use { stream ->
                    stream.beginText()
                    stream.setFont(com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA, 12f)
                    stream.newLineAtOffset(40f, 600f)
                    stream.showText("2026")
                    stream.endText()
                }
            }
            doc.save(src)
        }
        val options = io.github.karlagathon.signumpdf.pdf.SearchOptions()
        val plan = PdfEngine.planReplacements(src, "2026", "2027", options)
        assertEquals(2, plan.count { it.eligible })
        assertTrue(PdfEngine.planReplacements(src, "2026", "2027-2028", options).none { it.eligible })
        val out = File(dir, "replacement-result.pdf")
        PdfEngine.applyReplacements(src, out, listOf(plan.last()))
        assertEquals("2026", PdfEngine.scanPage(out, 0).runs.single().text)
        assertEquals("2027", PdfEngine.scanPage(out, 1).runs.single().text)
        assertEquals("2026", PdfEngine.scanPage(src, 1).runs.single().text)
    }

    @Test fun freshInstallPromptsForLanguageUntilConfirmedAndDefaultsToDark() {
        Prefs.init(ctx)
        assertTrue(Prefs.languageSetupNeeded)
        assertEquals(io.github.karlagathon.signumpdf.data.ThemeMode.DARK, Prefs.themeMode)
        assertEquals("", io.github.karlagathon.signumpdf.data.AppLang.current(ctx))
        Prefs.init(ctx)
        assertTrue(Prefs.languageSetupNeeded)

        Prefs.finishLanguageSetup()
        Prefs.init(ctx)
        assertFalse(Prefs.languageSetupNeeded)
    }

    @Test fun documentFontSizeAcceptsLocalizedFractionsAndRejectsInvalidInput() {
        fun parse(value: String) = io.github.karlagathon.signumpdf.ui.workspace.parseDocumentFontSize(value)
        assertEquals(6f, parse("6"))
        assertEquals(48f, parse("48,0"))
        assertEquals(12.375f, parse("12,375"))
        assertEquals(12.375f, parse("12.375"))
        for (invalid in listOf("", "12,", "1,2.3", "12e1", "NaN", "Infinity", "-12", "0", "5.99", "48.000001")) {
            assertEquals(invalid, null, parse(invalid))
        }
        val configuration = android.content.res.Configuration(ctx.resources.configuration)
        val labels = mapOf("en" to "Size", "de" to "Größe", "bs" to "Veličina", "hr" to "Veličina", "sr-Cyrl" to "Величина")
        for ((language, label) in labels) {
            configuration.setLocale(java.util.Locale.forLanguageTag(language))
            val localized = ctx.createConfigurationContext(configuration)
            assertEquals("$label: 12 pt", localized.getString(R.string.text_size_value, "12"))
            assertEquals("$label: 12 pt", localized.getString(R.string.font_size, 12))
        }
    }

    @Test fun recentHistoryUsesDocumentIdentityAndNeverDeletesFiles() {
        Prefs.init(ctx)
        val a = File(dir, "first/report.pdf").apply { parentFile!!.mkdirs(); writeText("first") }
        val b = File(dir, "second/report.pdf").apply { parentFile!!.mkdirs(); writeText("second") }
        fun record(uri: String, path: String?, time: Long) =
            io.github.karlagathon.signumpdf.data.RecentDoc(uri, "report.pdf", 12L, "application/pdf", time, path)
        val direct = "content://example.documents/document/demo%3AA"
        val throughTree = "content://example.documents/tree/demo%3A/document/demo%3AA"
        Prefs.addRecent(record(direct, a.path, 10))
        Prefs.addRecent(record(android.net.Uri.fromFile(b).toString(), b.path, 20))
        Prefs.addRecent(record(throughTree, null, 30))
        assertEquals(listOf(throughTree, android.net.Uri.fromFile(b).toString()), Prefs.recents.map { it.uri })
        assertEquals(a.path, Prefs.recents.first().path)
        Prefs.removeRecent(throughTree)
        Prefs.init(ctx)
        assertEquals(1, Prefs.recents.size)
        Prefs.clearRecents()
        Prefs.init(ctx)
        assertTrue(Prefs.recents.isEmpty())
        assertEquals("first", a.readText())
        assertEquals("second", b.readText())
    }

    /** 1.5.9 (owner 23.12.2026): "Clear" under Recent documents took "Continue reading" away as well */
    @Test fun clearingRecentsLeavesWhatIsBeingRead() {
        Prefs.init(ctx); Prefs.setKeepHistory(true)
        fun doc(n: String, t: Long) = io.github.karlagathon.signumpdf.data.RecentDoc("content://x/$n", "$n.pdf", 1, "application/pdf", t)
        fun reading() = Prefs.continueReading152().map { it.name }
        Prefs.clearRecents(keepReading = false)
        Prefs.addRecent(doc("letter", 1)); Prefs.setPageCount151("content://x/letter", 1)
        Prefs.addRecent(doc("book", 2)); Prefs.setPageCount151("content://x/book", 92)
        Prefs.addRecent(doc("guide", 3)); Prefs.setPageCount151("content://x/guide", 12)
        Prefs.clearRecents(); assertTrue(Prefs.recents.isEmpty()); assertEquals(listOf("guide.pdf", "book.pdf"), reading())
        Prefs.init(ctx); assertEquals("also after a restart", listOf("guide.pdf", "book.pdf"), reading())
        Prefs.hideContinue152(setOf("content://x/guide")); assertEquals("its own button still removes", listOf("book.pdf"), reading())
        Prefs.addRecent(doc("book", 9)); assertEquals("never twice", listOf("book.pdf"), reading()); assertEquals(1, Prefs.recents.size)
        Prefs.forgetRecent159("content://x/book"); assertTrue(Prefs.recents.isEmpty()); assertEquals(listOf("book.pdf"), reading())
        Prefs.setKeepHistory(false); assertTrue("no history at all when it is switched off", reading().isEmpty()); Prefs.setKeepHistory(true)
    }

    @Test fun existingInstallKeepsChosenThemeAndSkipsLanguageSetup() {
        ctx.getSharedPreferences("signum", Context.MODE_PRIVATE).edit()
            .putBoolean("toolbar_v112", true).putString("theme", "LIGHT").commit()
        Prefs.init(ctx)
        assertFalse(Prefs.languageSetupNeeded)
        assertEquals(io.github.karlagathon.signumpdf.data.ThemeMode.LIGHT, Prefs.themeMode)
    }

    @Test fun unicodeCaseConversionPreservesTheTextAndSeparators() {
        assertEquals("ČAŠA ЉУБАВ STRASSE", io.github.karlagathon.signumpdf.pdf.TextCase.UPPER.convert("Čaša љубав Straße"))
        assertEquals("љубав ђак", io.github.karlagathon.signumpdf.pdf.TextCase.LOWER.convert("ЉУБАВ ЂАК"))
        assertEquals("Љубав 1.25. Ђак!  Hello.", io.github.karlagathon.signumpdf.pdf.TextCase.SENTENCE.convert("љубав 1.25. ђак!  hELLO."))
        assertEquals("Čaša Đak", io.github.karlagathon.signumpdf.pdf.TextCase.TITLE.convert("čaša đak"))
    }

    @Test fun allBundledDocumentFacesEmbedAndKeepMixedScriptTextExtractable() {
        val source = File(dir, "type-source.pdf")
        val output = File(dir, "type-output.pdf")
        val catalog = io.github.karlagathon.signumpdf.pdf.DocumentFonts.catalog
        val lines = listOf("Čaša — Љубав — € 1.234,56 — Straße", "ABCDEFGHIJKLMNOPQRSTUVWXYZ",
            "abcdefghijklmnopqrstuvwxyz ČĆĐŠŽ čćđšž ÄÖÜäöüß",
            "АБВГДЂЕЖЗИЈКЛЉМНЊОПРСТЋУФХЦЧЏШ", "абвгдђежзијклљмнњопрстћуфхцчџш",
            "0123456789 !?.,:;() – — €")
        val sample = lines.joinToString("\n")
        PDDocument().use { document ->
            repeat(catalog.size) { document.addPage(PDPage(PDRectangle.A4)) }
            document.save(source)
        }
        val overlays = catalog.flatMapIndexed { index, family ->
            (0..3).map { variant ->
                io.github.karlagathon.signumpdf.pdf.Overlay(
                    "$index-$variant", io.github.karlagathon.signumpdf.pdf.OverlayKind.TEXT, index,
                    250f, 80f + 180f * variant, 450f, 110f, text = sample,
                    bold = variant and 1 != 0, italic = variant and 2 != 0, fontFamilyId = family.id,
                    fontSize = 12.375f, color = 0xff244a82.toInt(),
                )
            }
        }
        PdfEngine.export(source, output, overlays, { null }, stampSignatures = false)
        PdfEngine.withDoc(output) { document ->
            val extracted = PDFTextStripper().getText(document).lines()
            lines.forEach { line -> assertEquals(line, overlays.size, extracted.count { line in it }) }
            document.pages.forEach { page ->
                val fonts = page.resources.fontNames.map { page.resources.getFont(it) }
                assertEquals(4, fonts.size)
                assertTrue(fonts.all { it.isEmbedded })
                val parser = com.tom_roush.pdfbox.pdfparser.PDFStreamParser(page)
                parser.parse()
                val tokens = parser.tokens
                val sizes = tokens.indices.filter {
                    (tokens[it] as? com.tom_roush.pdfbox.contentstream.operator.Operator)?.name == "Tf"
                }.map { (tokens[it - 1] as com.tom_roush.pdfbox.cos.COSNumber).floatValue() }
                assertEquals(List(4) { 12.375f }, sizes)
            }
        }
        val evidence = File("build/test-output").apply { mkdirs() }
        output.copyTo(File(evidence, "text-editor-fonts.pdf"), overwrite = true)
        assertEquals(overlays.first(), io.github.karlagathon.signumpdf.pdf.Overlay.fromJson(overlays.first().toJson()))
    }

    @Test fun localeTagsKeepSerbianCyrillicSeparateFromSerbianLatin() {
        val app = io.github.karlagathon.signumpdf.data.AppLang
        assertEquals("hr", app.normalize("hr-HR"))
        assertEquals("sr-Cyrl", app.normalize("sr-Cyrl-RS"))
        assertEquals("sr-Cyrl", app.normalize("sr"))
        assertEquals("", app.normalize("sr-Latn-RS"))
        assertEquals("", app.normalize("nl-NL"))
        // 1.2.3 languages
        for (tag in listOf("tr", "ar", "es", "ru", "it", "bg", "ro", "fr", "pl", "sl", "da", "fi", "sv"))
            assertEquals(tag, app.normalize("$tag-XX".replace("-XX", "")))
        assertEquals("ar", app.normalize("ar-EG"))
        assertEquals("fr", app.normalize("fr-CA"))
    }

    @Test fun diagnosticsCpuUsesProcessCoreEquivalentsAndRejectsEmptyIntervals() {
        val diagnostics = io.github.karlagathon.signumpdf.diagnostics.Diagnostics
        assertEquals(150.0, diagnostics.cpuPercent(300, 200))
        assertEquals(null, diagnostics.cpuPercent(10, 0))
        assertEquals(null, diagnostics.cpuPercent(-1, 200))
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

    @Test fun monochromeScanEmbedsOriginalResolutionAsOneBitImage() {
        val output = File(dir, "mono.pdf")
        PdfTools.scanPagesToPdf(1, output, a4 = true) {
            val bitmap = Bitmap.createBitmap(13, 9, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            bitmap.setPixel(4, 4, android.graphics.Color.BLACK)
            Triple(bitmap, true, 0.90f)
        }
        PdfEngine.withDoc(output) { document ->
            val resources = document.getPage(0).resources
            val image = resources.getXObject(resources.xObjectNames.single()) as PDImageXObject
            assertEquals(1, image.bitsPerComponent)
            assertEquals(13, image.width)
            assertEquals(9, image.height)
            val decoded = image.cosObject.createInputStream().use { it.readBytes() }
            assertEquals(18, decoded.size)
            assertEquals(0xf7, decoded[4 * 2].toInt() and 255)
            assertEquals(0xff, decoded[3 * 2].toInt() and 255)
            assertEquals(0xf8, decoded[4 * 2 + 1].toInt() and 255)
        }
    }

    @Test fun everyNewScanSessionDefaultsToDocumentBlackAndWhite() {
        repeat(3) { session ->
            val pages = List(3) { page ->
                val file = ScanSession.newFile(ctx, if (page == 1) "g" else "p").apply { writeBytes(byteArrayOf(1)) }
                ScanSession.Page(file.absolutePath)
            }
            ScanSession.save(ctx, pages)
            assertEquals("Session $session", List(3) { "DOCUMENT_BW" }, ScanSession.load(ctx).map { it.filter })
            ScanSession.clear(ctx)
        }
    }

    @Test fun relockTimeoutsUseTimeSinceBackground() {
        val backgroundAt = 123_456L
        val values = listOf(0L, 30_000L, 120_000L, 300_000L, 600_000L, 900_000L, 1_800_000L, 3_600_000L)
        val timeouts = io.github.karlagathon.signumpdf.ui.lock.RelockTimeout.entries
        timeouts.dropLast(1).zip(values).forEach { (option, delay) ->
            assertFalse(option.name, option.elapsedSince(backgroundAt, backgroundAt + delay - 1))
            assertTrue(option.name, option.elapsedSince(backgroundAt, backgroundAt + delay))
        }
        assertFalse(timeouts.last().elapsedSince(backgroundAt, Long.MAX_VALUE))
    }

    @Test fun inlineImageAndNearbyPathsAreSelectedIndependently() {
        val src = File(dir, "graphic.pdf")
        val edited = File(dir, "removed.pdf")
        PDDocument().use { document ->
            val page = PDPage(PDRectangle(200f, 200f))
            document.addPage(page)
            val stream = com.tom_roush.pdfbox.pdmodel.common.PDStream(document)
            stream.createOutputStream().use {
                it.write("q 15 0 0 15 30 30 cm BI /W 1 /H 1 /BPC 8 /CS /RGB ID ".toByteArray())
                it.write(byteArrayOf(120, 110, 100))
                it.write(" EI Q 100 100 10 10 re f 113 100 10 10 re f".toByteArray())
            }
            page.setContents(stream)
            document.save(src)
        }
        val graphics = io.github.karlagathon.signumpdf.pdf.Graphics
        val image = graphics.objectAt(src, 0, 35f, 165f)!!
        assertTrue(image.items.single().image)
        val paths = graphics.objectAt(src, 0, 105f, 95f)!!
        assertEquals(2, paths.items.size)
        graphics.transform(src, edited, image, null)
        assertEquals(null, graphics.objectAt(edited, 0, 35f, 165f))
        assertEquals(2, graphics.objectAt(edited, 0, 105f, 95f)!!.items.size)
    }

    @Test fun coverUsesPageContentAndRetainsTextBelow() {
        val source = File(dir, "paper.pdf")
        val covered = File(dir, "cover.pdf")
        PDDocument().use { document ->
            val page = PDPage(PDRectangle(200f, 200f))
            document.addPage(page)
            PDPageContentStream(document, page).use { stream ->
                stream.beginText()
                stream.setFont(PdfEngine.loadFont(document), 12f)
                stream.newLineAtOffset(20f, 145f)
                stream.showText("Underlying")
                stream.endText()
            }
            document.save(source)
        }
        val overlay = io.github.karlagathon.signumpdf.pdf.Overlay(
            "cover", io.github.karlagathon.signumpdf.pdf.OverlayKind.WHITEOUT, 0,
            60f, 50f, 90f, 24f, color = 0xffc7b48a.toInt(),
        )
        PdfEngine.export(source, covered, listOf(overlay), { null }, stampSignatures = false)
        PdfEngine.withDoc(covered) { document ->
            val page = document.getPage(0)
            assertTrue(page.annotations.isEmpty())
            assertTrue(PDFTextStripper().getText(document).contains("Underlying"))
            assertTrue(PdfEngine.tokens(page).list.any { (it as? com.tom_roush.pdfbox.contentstream.operator.Operator)?.name == "f" })
        }
    }

    @Test fun astralPageOneImageIsRemovedWhenFixtureIsProvided() {
        val path = System.getenv("SIGNUM_ASTRAL_FIXTURE")
        org.junit.Assume.assumeTrue("Set SIGNUM_ASTRAL_FIXTURE to run Astral regression", path != null)
        val source = File(checkNotNull(path))
        assertTrue("Astral fixture is unavailable", source.isFile)
        val expanded = File(dir, "astral-expanded.pdf")
        val edited = File(dir, "astral-edited.pdf")
        val graphics = io.github.karlagathon.signumpdf.pdf.Graphics
        assertTrue(PdfTools.inlineForms(source, expanded, 0))

        val bounds = PdfEngine.withDoc(expanded) { document ->
            val page = document.getPage(0)
            graphics.items(page, PdfEngine.geom(page), PdfEngine.tokens(page)).single { it.image }.bounds
        }
        val candidates = listOf(0.5f, 0.25f, 0.75f).flatMap { x ->
            listOf(0.5f, 0.25f, 0.75f).map { y ->
                graphics.objectAt(expanded, 0, bounds.left + bounds.width * x, bounds.top + bounds.height * y)
            }
        }
        val image = candidates.filterNotNull().first { it.items.singleOrNull()?.image == true }
        graphics.transform(expanded, edited, image, null)
        PdfEngine.withDoc(edited) { document ->
            val page = document.getPage(0)
            val resources = page.resources
            assertFalse(resources.xObjectNames.any { resources.getXObject(it) is PDImageXObject })
            assertTrue(graphics.items(page, PdfEngine.geom(page), PdfEngine.tokens(page)).none { it.image })
        }
    }

    @Test fun removingImageFromNestedFormDoesNotChangeOtherPage() {
        val src = File(dir, "nested.pdf")
        val expanded = File(dir, "expanded.pdf")
        val edited = File(dir, "edited.pdf")
        PDDocument().use { document ->
            val image = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            val objectImage = LosslessFactory.createFromImage(document, image)
            image.recycle()
            val inner = com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject(document).apply {
                resources = com.tom_roush.pdfbox.pdmodel.PDResources()
                bBox = PDRectangle(100f, 100f)
            }
            inner.cosObject.createOutputStream().use { stream ->
                val name = inner.resources.add(objectImage)
                stream.write("q 50 0 0 50 10 10 cm /${name.name} Do Q".toByteArray())
            }
            val outer = com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject(document).apply {
                resources = com.tom_roush.pdfbox.pdmodel.PDResources()
                bBox = PDRectangle(100f, 100f)
            }
            outer.cosObject.createOutputStream().use { stream ->
                val name = outer.resources.add(inner)
                stream.write("q 1 0 0 1 5 5 cm /${name.name} Do Q".toByteArray())
            }
            repeat(2) {
                val page = PDPage(PDRectangle(200f, 200f))
                document.addPage(page)
                PDPageContentStream(document, page).use { it.drawForm(outer) }
            }
            document.save(src)
        }
        assertTrue(PdfTools.inlineForms(src, expanded, 0))
        val selected = io.github.karlagathon.signumpdf.pdf.Graphics.objectAt(expanded, 0, 40f, 160f)
        assertNotNull(selected)
        assertTrue(selected!!.items.single().image)
        io.github.karlagathon.signumpdf.pdf.Graphics.transform(expanded, edited, selected, null)
        assertEquals(null, io.github.karlagathon.signumpdf.pdf.Graphics.objectAt(edited, 0, 40f, 160f))
        PdfEngine.withDoc(edited) { document ->
            assertFalse(document.getPage(0).resources.xObjectNames.iterator().hasNext())
            assertTrue(document.getPage(1).resources.xObjectNames.iterator().hasNext())
        }
        val untouched = File(dir, "other-page.pdf")
        assertTrue(PdfTools.inlineForms(edited, untouched, 1))
        assertNotNull(io.github.karlagathon.signumpdf.pdf.Graphics.objectAt(untouched, 1, 40f, 160f))
    }

    @Test fun dateHintsRespectAcrobatFormatAndLanguage() {
        val date = java.util.Calendar.getInstance().apply {
            clear()
            set(2026, java.util.Calendar.DECEMBER, 2, 23, 1)
        }.time
        val hint = io.github.karlagathon.signumpdf.pdf.DateHint.field("Geburtsdatum", null)!!
        assertEquals("02.12.2026", hint.suggestions(date, "de")[0])
        assertEquals("12/02/2026", hint.suggestions(date, "en")[0])
        assertEquals("23:01", hint.suggestions(date, "bs")[1])
        val custom = io.github.karlagathon.signumpdf.pdf.DateHint.field("field", """AFDate_FormatEx("yyyy-mm-dd");""")!!
        assertEquals("2026-12-02", custom.suggestions(date, "en")[0])
    }

    @Test fun flatPageSignaturePlacementFitsAndDateIsNearLabel() {
        val label = io.github.karlagathon.signumpdf.pdf.CharBox("Signature", RectF2(35f, 90f, 90f, 105f), 0, false)
        val blank = File(dir, "page.pdf")
        PDDocument().use { document -> document.addPage(PDPage()); document.save(blank) }
        val spot = PdfTools.signatureSpot(blank, 0, 60f, 75f, listOf(label))!!
        val fitted = PdfTools.fitSignatureSpot(spot, 200, 80)
        assertEquals(2.5f, fitted.width / fitted.height, 0.01f)
        assertTrue(spot.contains(fitted.left, fitted.top))
        assertTrue(spot.contains(fitted.right, fitted.bottom))

        val date = label.copy(text = "Datum:")
        assertNotNull(io.github.karlagathon.signumpdf.pdf.DateHint.near(listOf(date), 105f, 99f))
        assertEquals(null, io.github.karlagathon.signumpdf.pdf.DateHint.near(listOf(date), 250f, 99f))
    }

    @Test fun localFoldersSaveRenameAndRefuseNonEmptyDeletion() {
        val docs = io.github.karlagathon.signumpdf.io.LocalDocuments(File(dir, "documents"))
        val folder = docs.createFolder("Scan")
        val source = File(dir, "source.pdf").apply { writeText("bytes") }
        val destination = docs.save(folder, "scan.pdf", source)
        assertEquals("bytes", destination.readText())
        val renamed = docs.renameFolder(folder, "Archive")
        assertEquals(listOf(renamed), docs.folders())
        assertTrue(runCatching { docs.deleteFolder(renamed) }.isFailure)
        assertTrue(File(renamed, destination.name).delete())
        docs.deleteFolder(renamed)
        assertTrue(docs.folders().isEmpty())
    }

    @Test fun incompleteScanIndexOffersRecoveryAndKeepsOriginals() {
        ScanSession.clear(ctx)
        val first = ScanSession.newFile(ctx).apply { writeBytes(byteArrayOf(1)) }
        val second = ScanSession.newFile(ctx).apply { writeBytes(byteArrayOf(2)) }
        val provider = io.github.karlagathon.signumpdf.scan.ScannerProvider.SIGNUM
        ScanSession.save(ctx,listOf(ScanSession.Page(first.path, recipe = 1)),provider)
        ScanSession.save(ctx,listOf(ScanSession.Page(first.path, recipe = 1),ScanSession.Page(second.path, recipe = 1)),provider)
        File(ScanSession.dir(ctx),"session.json").writeText("{")
        val restored = ScanSession.restore(ctx)
        assertTrue(restored.needsReview)
        assertEquals(provider,restored.provider)
        assertEquals(listOf(first.path,second.path),restored.pages.map { it.file })
        ScanSession.prune(ctx,emptyList())
        assertTrue(first.exists() && second.exists())
        ScanSession.clear(ctx)
    }

    @Test fun proportionalCropKeepsCenterAndRatioForEveryHandle() {
        val geometry = io.github.karlagathon.signumpdf.scan.CropGeometry
        val initial = floatArrayOf(0.1f,0.2f,0.9f,0.2f,0.9f,0.8f,0.1f,0.8f)
        for (corner in 0..3) {
            val result = geometry.resize(initial,corner,0.04f,0.03f,400,900)
            assertTrue(geometry.rectangular(result))
            assertEquals(1f, result[0]+result[4],0.0001f)
            assertEquals(1f, result[1]+result[5],0.0001f)
            assertEquals(0.8f/0.6f,(result[4]-result[0])/(result[5]-result[1]),0.0001f)
            assertTrue(geometry.valid(geometry.translate(result,1f,-1f)))
        }
    }

    @Test fun protectedCurrentRevisionRetainsOwnerUserAndRestrictions() {
        val plain = File(dir,"plain.pdf")
        val encrypted = File(dir,"encrypted.pdf")
        val edited = File(dir,"edited.pdf")
        val output = File(dir,"secured.pdf")
        PdfTools.textToPdf("Before",plain)
        PdfTools.protect(plain,encrypted,"reader-test","owner-test",false,false,true)
        PdfTools.textToPdf("After",edited)
        io.github.karlagathon.signumpdf.pdf.ProtectedOutput.write(encrypted,edited,output,"reader-test")
        assertTrue(PdfEngine.needsPassword(output))
        assertTrue(runCatching { PdfEngine.open(output,"wrong").close() }.isFailure)
        PdfEngine.withDoc(output,"reader-test") {
            assertFalse(it.currentAccessPermission.isOwnerPermission)
            assertFalse(it.currentAccessPermission.canPrint())
            assertFalse(it.currentAccessPermission.canExtractContent())
            assertTrue(it.currentAccessPermission.canModify())
            assertTrue(PDFTextStripper().getText(it).contains("After"))
        }
        PdfEngine.withDoc(output,"owner-test") { assertTrue(it.currentAccessPermission.isOwnerPermission) }
    }

    @Test fun closingAnInactiveDocumentPreservesTheActiveWorkspace() {
        val app = io.github.karlagathon.signumpdf.ui.App
        val oldStack = app.stack.toList()
        val mode = io.github.karlagathon.signumpdf.ui.WsMode.VIEW
        val first = io.github.karlagathon.signumpdf.ui.Screen.Workspace("first", mode)
        val second = io.github.karlagathon.signumpdf.ui.Screen.Workspace("second", mode)
        try {
            app.home()
            app.go(first)
            app.go(second)
            app.focusWorkspace(first.sessionId)
            assertEquals(first, app.top)
            app.focusWorkspace("unknown")
            assertEquals(first, app.top)
            app.focusWorkspace(second.sessionId)
            assertEquals(1, app.stack.count { it == first })
            assertEquals(1, app.stack.count { it == second })
            app.closeWorkspace(first.sessionId)
            assertEquals(second, app.top)
            assertFalse(app.stack.contains(first))
            app.closeWorkspace(second.sessionId)
            assertEquals(io.github.karlagathon.signumpdf.ui.Screen.Home, app.top)
        } finally {
            app.stack.clear()
            app.stack.addAll(oldStack)
        }
    }

    @Test fun currentExportRefusesPendingRedaction() {
        val src = File(dir, "rev_0.pdf")
        PdfTools.textToPdf("Synthetic confidential test", src)
        val session = io.github.karlagathon.signumpdf.data.DocumentSession("test", dir, null, "example.pdf", false, null)
        val mark = io.github.karlagathon.signumpdf.pdf.Overlay("mark", io.github.karlagathon.signumpdf.pdf.OverlayKind.REDACT, 0,
            60f, 60f, 60f, 20f)
        session.history.add(io.github.karlagathon.signumpdf.data.HistEntry(src, listOf(mark)))
        assertTrue(kotlinx.coroutines.runBlocking { runCatching { session.exportCurrent(ctx, false) }.isFailure })
    }

    @Test fun noOutputBoundaryCanBypassMarkedRedaction() = kotlinx.coroutines.runBlocking {
        val src = File(dir, "rev_0.pdf")
        PdfTools.textToPdf("Synthetic restricted source", src)
        val session = io.github.karlagathon.signumpdf.data.DocumentSession("protected", dir, null, "example.pdf", false, null)
        session.originalInfo = PdfEngine.info(src)
        val mark = io.github.karlagathon.signumpdf.pdf.Overlay("mark", io.github.karlagathon.signumpdf.pdf.OverlayKind.REDACT, 0,
            60f, 60f, 60f, 20f)
        session.history.add(io.github.karlagathon.signumpdf.data.HistEntry(src, listOf(mark)))
        assertTrue(runCatching { session.protectedCopy(ctx, true) }.isFailure)
        for (access in io.github.karlagathon.signumpdf.data.DocumentAccess.entries)
            assertTrue(runCatching { session.authorizedWorkingCopy(ctx, access) }.isFailure)
        var pageWriterCalled = false
        assertTrue(runCatching { session.commitPages(ctx) { _,_ -> pageWriterCalled = true } }.isFailure)
        assertFalse(pageWriterCalled)
        assertEquals(listOf(mark), session.current.overlays)
    }

    @Test fun missingDocumentPolicyFailsClosedAndUserRightsAreIndependent() {
        val session = io.github.karlagathon.signumpdf.data.DocumentSession("rights", dir, null, "test.pdf", false, null)
        val src = File(dir, "source.pdf")
        PdfTools.textToPdf("Verification fixture",src)
        val actions = io.github.karlagathon.signumpdf.data.DocumentAccess.entries
        for (action in actions) assertTrue(runCatching { session.requireAccess(action) }.isFailure)
        val original = PdfEngine.info(src)
        for (allowed in actions) {
            session.originalInfo = original.copy(canModify = allowed.name == "MODIFY",
                canAnnotate = allowed.name == "ANNOTATE", canCopy = allowed.name == "COPY",
                canPrint = allowed.name == "PRINT", canFill = allowed.name == "FILL", owner = allowed.name == "OWNER")
            for (checked in actions)
                assertEquals(allowed == checked, runCatching { session.requireAccess(checked) }.isSuccess)
        }
    }

    @Test fun verifiedDestinationCanReplaceLongerFileAndFailureKeepsOriginalBytes() {
        val io = io.github.karlagathon.signumpdf.io.FileIO
        val destination = File(dir,"destination.pdf").apply { writeText("Existing destination with extra trailing bytes") }
        val uri = android.net.Uri.fromFile(destination)
        val staged = File(dir,"replacement.pdf").apply { writeText("short") }
        io.writeToUri(ctx,staged,uri)
        assertEquals("short",destination.readText())
        val missing = File(dir,"missing.pdf")
        assertTrue(runCatching { io.writeToUri(ctx,missing,uri) }.isFailure)
        assertEquals("short",destination.readText())
    }

    @Test fun requiredImageCannotDisappearFromPdf() {
        val src = File(dir, "source.pdf")
        PdfTools.textToPdf("Synthetic test", src)
        val missing = io.github.karlagathon.signumpdf.pdf.Overlay("image", io.github.karlagathon.signumpdf.pdf.OverlayKind.IMAGE,
            0, 60f, 60f, 60f, 20f)
        val result = runCatching { PdfEngine.export(src, File(dir, "result.pdf"), listOf(missing), { null }, false) }
        assertTrue(result.isFailure)
    }

    @Test fun historyLimitAndMultiStepUndoRedo() = kotlinx.coroutines.runBlocking {
        val document = io.github.karlagathon.signumpdf.data.DocumentSession("test", dir, null, "test.pdf", false, null)
        val source = File(dir, "current.pdf")
        PdfTools.textToPdf("Synthetic source", source)
        document.originalInfo = PdfEngine.info(source)
        document.history.add(io.github.karlagathon.signumpdf.data.HistEntry(source, emptyList()))
        // 1.4.4: at least 100 undo steps (owner's package)
        repeat(105) { index ->
            val item = io.github.karlagathon.signumpdf.pdf.Overlay(
                "text-$index", io.github.karlagathon.signumpdf.pdf.OverlayKind.TEXT, 0,
                10f, 10f, 10f, 10f, text = "entry $index",
            )
            document.setOverlays(document.current.overlays + item)
        }
        assertEquals(io.github.karlagathon.signumpdf.data.DocumentSession.MAX_HISTORY, document.undoSteps().size)
        assertTrue(document.undoSteps().size >= 100)
        assertEquals("entry 104", document.undoSteps().first().detail)
        document.undo(4)
        assertEquals(101, document.current.overlays.size)
        assertEquals(4, document.redoSteps().size)
        document.redo(2)
        assertEquals(103, document.current.overlays.size)
    }

    @Test fun croppedPrintSelectionIsOnePageAndDashedUnderlineHasAppearance() {
        val source = File(dir, "pages.pdf")
        val marked = File(dir, "dashed.pdf")
        val clipped = File(dir, "clip.pdf")
        PDDocument().use { document -> repeat(2) { document.addPage(PDPage()) }; document.save(source) }
        val box = RectF2(20f, 30f, 100f, 54f)
        PdfTools.addMarkup(source, marked, 1, box, io.github.karlagathon.signumpdf.pdf.MarkupType.DASHED_UNDERLINE, 0xff000000.toInt())
        PdfEngine.withDoc(marked) { document ->
            val appearance = document.getPage(1).annotations.single().normalAppearanceStream
            val parser = com.tom_roush.pdfbox.pdfparser.PDFStreamParser(appearance)
            parser.parse()
            assertTrue(parser.tokens.any { (it as? com.tom_roush.pdfbox.contentstream.operator.Operator)?.name == "d" })
        }
        PdfTools.cropSelection(marked, clipped, 1, box)
        PdfEngine.withDoc(clipped) { document ->
            assertEquals(1, document.numberOfPages)
            assertEquals(box.width, document.getPage(0).cropBox.width, 0.01f)
            assertEquals(box.height, document.getPage(0).cropBox.height, 0.01f)
        }
    }

    @Test fun searchLocatesGlyphsAndNoteContents() {
        val first = RectF2(0f, 0f, 10f, 10f)
        val second = RectF2(10f, 0f, 20f, 10f)
        val glyphs = listOf(
            io.github.karlagathon.signumpdf.pdf.CharBox("A", first, 0, false),
            io.github.karlagathon.signumpdf.pdf.CharBox("B", second, 0, true),
        )
        assertEquals(listOf(listOf(first, second)), io.github.karlagathon.signumpdf.pdf.glyphMatches(glyphs, "a b"))
        val source = File(dir, "note-source.pdf")
        val annotated = File(dir, "note.pdf")
        PDDocument().use { document -> document.addPage(PDPage()); document.save(source) }
        PdfTools.addNote(source, annotated, 0, 60f, 80f, "uniqueNoteWord")
        val result = PdfTools.locateMatches(annotated, "uniquenoteword", emptyList()).single()
        assertEquals(0, result.page)
        assertEquals(io.github.karlagathon.signumpdf.pdf.SearchSource.NOTE, result.source)
        assertTrue(result.boxes.single().contains(60f, 80f, 20f))
    }

    // ------------------------------------------------------------------ BUG 03 languages

    @Test fun everyTextExistsInAllFiveLanguagesWithSamePlaceholders() {
        val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.exists() }
        fun keys(f: File) = Regex("""<string name="([^"]+)"([^>]*)>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(f.readText())
            .filter { !it.groupValues[2].contains("translatable=\"false\"") }.associate { it.groupValues[1] to it.groupValues[3] }
        val en = keys(File(res, "values/strings.xml"))
        // 1.2.3: every UI language folder (18 languages incl. English), not only the first five
        val folders = res.listFiles { f -> f.name.startsWith("values-") && File(f, "strings.xml").exists() }!!.map { it.name }
        assertEquals("17 translated folders + English", 17, folders.size)
        for (lang in folders) {
            val o = keys(File(res, "$lang/strings.xml"))
            val missing = en.keys.filter { it != "app_name" && it !in o }
            assertTrue("$lang missing: $missing", missing.isEmpty())
            val ph = Regex("""%%|%(?:\d+\$)?[+\-0 ]*(?:\.\d+)?[sdf]""")
            val bad = en.filter { (k, v) ->
                o[k] != null && ph.findAll(v).map { it.value }.toList().sorted() !=
                    ph.findAll(o.getValue(k)).map { it.value }.toList().sorted()
            }.keys
            assertTrue("$lang placeholders differ: $bad", bad.isEmpty())
        }
        // built-in stamps are translated
        val de = keys(File(res, "values-de/strings.xml")); val bs = keys(File(res, "values-bs/strings.xml"))
        assertEquals("CHECKED", en["stamp_checked"]); assertEquals("GEPRÜFT", de["stamp_checked"]); assertEquals("PROVJERENO", bs["stamp_checked"])
        assertFalse(en["d_stamps"]!!.contains("Geprüft"))
    }

    @Test fun noHardcodedTextInUi() {
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }
        val allowed = setOf("Signum", "PDF", "PREMIUM", "PNG", "JPEG", "—", "?", "+", "−", "A−", "A+",
            // letter samples of a font and a number format, the same in every language
            "%+.1f°", "Aa Čć Шш", "Čć Šš Žž Đđ · Ђђ Љљ Џџ",
            // the name of the service, the same in every language
            "Apple Pay")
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
