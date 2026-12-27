package io.github.karlagathon.signumpdf

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentNameDictionary
import com.tom_roush.pdfbox.pdmodel.PDEmbeddedFilesNameTreeNode
import com.tom_roush.pdfbox.pdmodel.PDJavascriptNameTreeNode
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDMetadata
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification
import com.tom_roush.pdfbox.pdmodel.common.filespecification.PDEmbeddedFile
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionJavaScript
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.karlagathon.signumpdf.ai.ExtractiveSummary
import io.github.karlagathon.signumpdf.data.Crypto
import io.github.karlagathon.signumpdf.data.MyDataMatch
import io.github.karlagathon.signumpdf.office.PdfToLayout
import io.github.karlagathon.signumpdf.office.PdfToOffice
import io.github.karlagathon.signumpdf.pdf.Batch
import io.github.karlagathon.signumpdf.pdf.FormData
import io.github.karlagathon.signumpdf.pdf.Graphics
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfExtra
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.scan.ScanText
import io.github.karlagathon.signumpdf.sign.PdfSigner
import io.github.karlagathon.signumpdf.sign.SigningIdentity
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.GregorianCalendar
import java.util.zip.ZipFile

/** Release criteria of 1.1.0 as automated checks. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class Release110Test {
    private lateinit var dir: File
    private lateinit var ctx: Context

    @Before fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        PDFBoxResourceLoader.init(ctx); PdfEngine.init(ctx)
        dir = File(ctx.cacheDir, "r110").apply { deleteRecursively(); mkdirs() }
    }

    private fun doc(name: String = "doc.pdf", pages: Int = 1, lines: List<String> = listOf("Invoice SECRETWORD 2027", "Second line stays here")): File {
        val f = File(dir, name)
        PDDocument().use { d ->
            repeat(pages) {
                val p = PDPage(PDRectangle.A4); d.addPage(p)
                val font = PdfEngine.loadFont(d)
                PDPageContentStream(d, p).use { cs ->
                    lines.forEachIndexed { i, l -> cs.beginText(); cs.setFont(font, 14f); cs.newLineAtOffset(72f, 700f - i * 24f); cs.showText(l); cs.endText() }
                }
            }
            d.save(f)
        }
        return f
    }

    private fun text(f: File) = PdfEngine.withDoc(f) { PDFTextStripper().getText(it) }

    // ------------------------------------------------------------------ 1. erase = real deletion

    @Test fun eraseAreaRemovesTextSoItCannotBeCopiedOrFound() {
        val src = doc()
        val sc = PdfEngine.scanPage(src, 0)
        val run = sc.runs.first { it.text.contains("SECRETWORD") }
        // the area the user marks: the whole first line
        val area = RectF2(run.bounds.left - 2, run.bounds.top - 2, run.bounds.right + 2, run.bounds.bottom + 2)
        val mid = File(dir, "mid.pdf"); val out = File(dir, "erased.pdf")
        PdfEngine.replaceInRun(src, mid, 0, run.opIndices, area, "")
        Graphics.eraseGraphics(mid, out, 0, area)
        val t = text(out)
        assertFalse("erased text still extractable", t.contains("SECRETWORD"))
        assertFalse(PdfTools.search(PdfTools.pageTexts(out), "SECRETWORD").isNotEmpty())
        assertTrue("other text must stay", t.contains("Second line stays here"))
        // also not in the raw (decompressed) content stream
        val raw = PdfEngine.withDoc(out) { d -> d.getPage(0).contents.readBytes().toString(Charsets.ISO_8859_1) }
        assertFalse(raw.contains("SECRETWORD"))
    }

    @Test fun whiteBoxAloneIsNotDeletion() {
        // documents the honest limit: a white box over text leaves the text in the file
        val src = doc(); val out = File(dir, "wb.pdf")
        PdfEngine.withDoc(src) { d ->
            PDPageContentStream(d, d.getPage(0), PDPageContentStream.AppendMode.APPEND, true).use { cs -> cs.setNonStrokingColor(1f, 1f, 1f); cs.addRect(60f, 690f, 400f, 30f); cs.fill() }
            d.save(out)
        }
        assertTrue(text(out).contains("SECRETWORD"))
    }

    // ------------------------------------------------------------------ 2. sanitizer

    @Test fun sanitizerPhysicallyRemovesHiddenData() {
        val src = File(dir, "hidden.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            PDPageContentStream(d, p).use { cs -> cs.beginText(); cs.setFont(PdfEngine.loadFont(d), 12f); cs.newLineAtOffset(72f, 700f); cs.showText("Visible text"); cs.endText() }
            d.documentInformation.author = "AUTHORNAME_X"; d.documentInformation.creator = "SecretTool"
            d.documentCatalog.metadata = PDMetadata(d, "<x:xmpmeta>XMPSECRET</x:xmpmeta>".byteInputStream())
            val nd = PDDocumentNameDictionary(d.documentCatalog)
            val js = PDJavascriptNameTreeNode(); js.setNames(mapOf("x" to PDActionJavaScript("app.alert('JSSECRET')")))
            nd.setJavascript(js)
            val ef = PDEmbeddedFile(d, "ATTACHSECRET".byteInputStream())
            val efs = PDEmbeddedFilesNameTreeNode(); efs.setNames(mapOf("a.txt" to PDComplexFileSpecification().apply { file = "a.txt"; embeddedFile = ef }))
            nd.embeddedFiles = efs
            d.documentCatalog.names = nd
            d.documentCatalog.openAction = PDActionJavaScript("app.alert('OPENSECRET')")
            d.save(src)
        }
        val out = File(dir, "clean.pdf")
        val r = PdfExtra.sanitize(src, out)
        assertTrue(r.metadata); assertTrue(r.javascript >= 1); assertTrue(r.attachments >= 1); assertTrue(r.actions >= 1)
        // physically gone: not in the bytes of the new file (streams decoded by checking with the parser, plus raw scan)
        val raw = out.readBytes().toString(Charsets.ISO_8859_1)
        listOf("AUTHORNAME_X", "SecretTool", "XMPSECRET", "JSSECRET", "ATTACHSECRET", "OPENSECRET").forEach { assertFalse("$it still in file", raw.contains(it)) }
        PdfEngine.withDoc(out) { d ->
            assertNull(d.documentInformation.author)
            assertNull(d.documentCatalog.metadata)
            assertNull(d.documentCatalog.names?.javaScript)
            assertNull(d.documentCatalog.names?.embeddedFiles)
            assertNull(d.documentCatalog.cosObject.getDictionaryObject(COSName.getPDFName("OpenAction")))
        }
        assertTrue(text(out).contains("Visible text"))
    }

    // ------------------------------------------------------------------ 3. backup encryption

    @Test fun backupIsEncryptedAndWrongPasswordGivesNoAccess() {
        val plain = JSONObject().put("p_name", "Svire Test").put("mydata", "IBAN-LIKE-SECRET").toString().toByteArray()
        val enc = Crypto.withPassword(plain, "richtig123".toCharArray())
        assertFalse(enc.toString(Charsets.ISO_8859_1).contains("Svire Test"))
        assertFalse(enc.toString(Charsets.ISO_8859_1).contains("IBAN-LIKE-SECRET"))
        try { Crypto.openWithPassword(enc, "falsch123".toCharArray()); fail("wrong password must fail") } catch (e: Crypto.WrongPassword) { }
        // tampered file fails too
        val bad = enc.copyOf().also { it[it.size - 5] = (it[it.size - 5].toInt() xor 1).toByte() }
        try { Crypto.openWithPassword(bad, "richtig123".toCharArray()); fail("damaged file must fail") } catch (e: Crypto.WrongPassword) { }
        assertEquals(String(plain), String(Crypto.openWithPassword(enc, "richtig123".toCharArray())))
    }

    @Test fun backupFileOfSettingsIsEncrypted() {
        ctx.getSharedPreferences("signum", Context.MODE_PRIVATE).edit().putString("p_name", "PROFILE_NAME_X").putString("toolbar", "SIGNATURE:1").commit()
        io.github.karlagathon.signumpdf.data.Prefs.init(ctx)
        val data = io.github.karlagathon.signumpdf.data.Backup.create(ctx, "pw123456".toCharArray())
        assertFalse(data.toString(Charsets.ISO_8859_1).contains("PROFILE_NAME_X"))
        try { io.github.karlagathon.signumpdf.data.Backup.restore(ctx, data, "wrong!!".toCharArray()); fail() } catch (e: Crypto.WrongPassword) { }
        val json = JSONObject(String(Crypto.openWithPassword(data, "pw123456".toCharArray())))
        assertEquals("PROFILE_NAME_X", json.getJSONObject("prefs").getJSONObject("p_name").getString("v"))
    }

    // ------------------------------------------------------------------ 4. batch

    @Test fun batchFailureOnOneFileDoesNotStopTheOthers() = runBlocking {
        val a = doc("a.pdf"); val b = File(dir, "broken.pdf").apply { writeText("this is not a pdf") }; val c = doc("c.pdf")
        val res = Batch.run(listOf(Batch.Item("a.pdf", a), Batch.Item("broken.pdf", b), Batch.Item("c.pdf", c)), File(dir, "out"), "n") { s, o ->
            PdfExtra.addPageNumbers(s, o, 1, 4)
        }
        assertEquals(listOf(true, false, true), res.map { it.ok })
        assertNotNull(res[1].error)
        assertTrue(text(res[2].out!!).contains("1 / 1"))
    }

    // ------------------------------------------------------------------ 5. offline first

    @Test fun noTrackersAndOnlyApprovedNetworkHosts() {
        val srcRoot = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }
        val allowedHosts = setOf("generativelanguage.googleapis.com", "api.anthropic.com", "api.openai.com")
        val namespaceHosts = setOf("schemas.openxmlformats.org", "ns.adobe.com", "apache.org", "xml.org", "www.w3.org", "purl.org", "schemas.microsoft.com")
        val url = Regex("https?://([a-zA-Z0-9.-]+)")
        val bad = ArrayList<String>()
        srcRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { f ->
            val t = f.readText()
            // PDF/A registry and XMP namespace identifiers are inert metadata, not network targets.
            // Permit only these exact metadata lines in PdfArchive.kt, not their hosts globally.
            val archiveFile = f.relativeTo(srcRoot).invariantSeparatorsPath ==
                "io/github/karlagathon/signumpdf/pdf/PdfArchive.kt"
            t.lineSequence().forEach { line ->
                url.findAll(line).forEach { m ->
                    val h = m.groupValues[1]
                    val archivalMetadata = archiveFile && (
                        (h == "www.color.org" && line.trim() == "output.registryName = \"http://www.color.org\"") ||
                        (h == "www.aiim.org" && line.trim() == """<rdf:Description rdf:about="" xmlns:pdfaid="http://www.aiim.org/pdfa/ns/id/">""")
                    )
                    val modelRelease = f.name == "FairScanModel.kt" && h == "github.com" &&
                        line.contains("/pynicolas/fairscan-segmentation-model/releases/download/v1.2.0/")
                    // 1.7.9 (owner 26.12.2026): the coffee cup opens this one page in the browser, only after a touch; the app sends nothing there itself
                    val coffeeCup = f.name == "Cup179.kt" && h == "paypal.me" && line.contains("https://paypal.me/svire/")
                    // 1.8.0 (owner 27.12.2026): the same for a card, Google Pay or Apple Pay; this one line only checks the address of the payment page, the browser opens it
                    val coffeeCard = f.name == "Cup180.kt" && line.contains("""private val PAGE = Regex("https://buy\\.stripe\\.com/[A-Za-z0-9_-]{6,80}")""")
                    if (!archivalMetadata && !modelRelease && !coffeeCup && !coffeeCard && h !in allowedHosts && namespaceHosts.none { h.endsWith(it) }) {
                        bad += "undefined: $h"
                    }
                }
            }
            listOf("firebase", "crashlytics", "analytics", "appsflyer", "sentry", "mixpanel", "amplitude").forEach { w ->
                if (Regex("import [\\w.]*$w", RegexOption.IGNORE_CASE).containsMatchIn(t)) bad += "${f.name}: $w"
            }
        }
        assertTrue("unapproved network/tracker use: $bad", bad.isEmpty())
        // only CloudAi (opt-in, user's own key) and Smart Update (1.2.3: owner-set HTTPS manifest, switchable) open connections
        val net = srcRoot.walkTopDown().filter { it.isFile && it.extension == "kt" && it.readText().contains("openConnection(") }.map { it.name }.sorted().toList()
        assertEquals(listOf("CloudAi.kt", "FairScanModel.kt", "SmartUpdate.kt"), net)
        val upd = srcRoot.walkTopDown().first { it.name == "SmartUpdate.kt" }.readText()
        // Smart Update connects only to the configured manifest and the APK it names, and refuses anything but HTTPS
        assertEquals(2, Regex("openConnection\\(").findAll(upd).count())
        assertTrue(upd.contains("URL(BuildConfig.UPDATE_MANIFEST_URL).openConnection()") && upd.contains("URL(i.apkUrl).openConnection()"))
        assertTrue(upd.contains("!info.apkUrl.startsWith(\"https://\")") && upd.contains("c.url.protocol != \"https\""))
        val gradle = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() }.readText()
        listOf("firebase", "crashlytics", "analytics", "sentry").forEach { assertFalse("dependency $it", gradle.contains(it, ignoreCase = true) && !gradle.contains("exclude", true)) }
        val manifest = listOf(File("src/main/AndroidManifest.xml"), File("app/src/main/AndroidManifest.xml")).first { it.exists() }.readText()
        listOf("TransportBackendDiscovery", "JobInfoSchedulerService", "AlarmManagerSchedulerBroadcastReceiver").forEach {
            assertTrue("ML Kit telemetry upload must be removed: $it", Regex("$it\"\\s+tools:node=\"remove\"").containsMatchIn(manifest))
        }
    }

    // ------------------------------------------------------------------ certificate signatures

    @Test fun certificateSignatureVerifiesAndDetectsChanges() {
        val src = doc()
        val p12 = PdfSigner.createSelfSigned("Svire Test", "svire@example.org", null, "pw1234".toCharArray())
        val id = SigningIdentity.fromP12(p12, "pw1234".toCharArray())
        val signed = File(dir, "signed.pdf")
        PdfSigner.sign(src, signed, id, "Geprüft", "Neumünster", null)
        val r = PdfSigner.verify(signed)
        assertEquals(1, r.size); assertTrue(r[0].valid); assertTrue(r[0].coversWholeFile); assertTrue(r[0].selfSigned)
        // change one byte inside the signed range → signature broken
        val bytes = signed.readBytes()
        val i = String(bytes, Charsets.ISO_8859_1).indexOf("SECRETWORD").takeIf { it > 0 } ?: 200
        val tampered = File(dir, "tampered.pdf").apply { writeBytes(bytes.copyOf().also { it[i] = 'X'.code.toByte() }) }
        val r2 = runCatching { PdfSigner.verify(tampered) }.getOrDefault(emptyList())
        assertTrue(r2.isEmpty() || !r2[0].valid)
        // a later incremental edit → still valid but no longer covers the whole file
        val edited = File(dir, "edited.pdf").apply { writeBytes(signed.readBytes() + "\n% appended later\n".toByteArray()) }
        val r3 = PdfSigner.verify(edited)
        assertTrue(r3[0].valid); assertFalse(r3[0].coversWholeFile)
    }

    // ------------------------------------------------------------------ page numbers, bookmarks, repeat month

    @Test fun pageNumbersHeaderFooter() {
        val out = File(dir, "pn.pdf")
        PdfExtra.addPageNumbers(doc(pages = 3), out, 2, 4, header = "KOPFZEILE", footer = "FUSSZEILE", pageWord = "Seite", ofWord = "von")
        val t = text(out)
        assertTrue(t.contains("Seite 1 von 3")); assertTrue(t.contains("Seite 3 von 3")); assertTrue(t.contains("KOPFZEILE")); assertTrue(t.contains("FUSSZEILE"))
    }

    @Test fun bookmarkIsStoredInOutline() {
        val out = File(dir, "bm.pdf")
        PdfExtra.addBookmark(doc(pages = 3), out, 2, "Unterschrift")
        val o = PdfTools.outline(out)
        assertEquals("Unterschrift", o.single().title); assertEquals(2, o.single().page)
    }

    @Test fun datesMoveByMonths() {
        assertEquals("28.02.2027", PdfExtra.shiftDates("31.01.2027", 1))
        assertEquals("01.01.2027", PdfExtra.shiftDates("01.12.2026", 1))
        assertEquals("Februar 2027", PdfExtra.shiftDates("Januar 2027", 1))
        assertEquals("DECEMBER 2026", PdfExtra.shiftDates("JANUARY 2027", -1))
        assertEquals("2027-02-15", PdfExtra.shiftDates("2027-01-15", 1))
        assertEquals("02/2027", PdfExtra.shiftDates("01/2027", 1))
        assertEquals("5.2.27", PdfExtra.shiftDates("5.1.27", 1))
        assertEquals("Tel 0431 123456", PdfExtra.shiftDates("Tel 0431 123456", 1))
    }

    @Test fun repeatMonthCopiesFormWithNewDates() {
        val src = doc(lines = listOf("Dienstplan Januar 2027", "Datum: 15.01.2027"))
        val out = File(dir, "next.pdf")
        val n = PdfExtra.repeatMonth(src, out, 1)
        assertTrue(n >= 2)
        val t = text(out)
        assertTrue(t, t.contains("Februar 2027")); assertTrue(t, t.contains("15.02.2027"))
    }

    // ------------------------------------------------------------------ forms data

    private fun form(): File {
        val f = File(dir, "form.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            val af = PDAcroForm(d); d.documentCatalog.acroForm = af
            af.defaultResources = com.tom_roush.pdfbox.pdmodel.PDResources().apply { put(COSName.getPDFName("Helv"), com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA) }
            af.defaultAppearance = "/Helv 10 Tf 0 g"
            fun field(name: String, y: Float, js: String? = null) = PDTextField(af).apply {
                partialName = name; defaultAppearance = "/Helv 10 Tf 0 g"
                val w = widgets.first(); w.rectangle = PDRectangle(72f, y, 200f, 20f); w.page = p
                val an = p.annotations; an.add(w); p.annotations = an
                if (js != null) cosObject.setItem(COSName.AA, COSDictionary().apply { setItem(COSName.getPDFName("C"), COSDictionary().apply { setItem(COSName.S, COSName.getPDFName("JavaScript")); setString(COSName.getPDFName("JS"), js) }) })
            }
            af.fields = listOf(field("Name", 700f), field("Betrag1", 660f), field("Betrag2", 620f), field("Summe", 580f, "AFSimple_Calculate(\"SUM\", new Array (\"Betrag1\", \"Betrag2\"));"))
            d.save(f)
        }
        return f
    }

    @Test fun formDataXfdfFdfXmlRoundtripAndCalculation() {
        val f = form()
        val filled = File(dir, "filled.pdf")
        PdfTools.fillFields(f, filled, mapOf("Name" to "Šćepan Đurić", "Betrag1" to "1.234,50", "Betrag2" to "10,25"), flatten = false)
        val v = FormData.values(filled)
        assertEquals("Šćepan Đurić", v["Name"])
        assertEquals(1244.75, FormData.parseNumber(v["Summe"]!!)!!, 0.001)
        for (kind in listOf("xfdf", "fdf", "xml")) {
            val out = File(dir, "data.$kind"); FormData.export(filled, out, kind, "form.pdf")
            val back = FormData.match(FormData.parse(out.readBytes()), v.keys.toList())
            assertEquals(kind, "Šćepan Đurić", back["Name"]); assertEquals(kind, "1.234,50", back["Betrag1"])
        }
    }

    @Test fun myDataMatchesFieldNames() {
        val m = MyDataMatch.fill(listOf("Vorname", "Straße", "PLZ_Ort", "Telefon", "Unbekannt"), listOf("Ime" to "Svire", "Ulica i broj" to "Faldera 1", "Grad" to "24537 Neumünster", "Phone" to "0151 000"))
        assertEquals("Svire", m["Vorname"]); assertEquals("Faldera 1", m["Straße"]); assertEquals("24537 Neumünster", m["PLZ_Ort"]); assertEquals("0151 000", m["Telefon"]); assertNull(m["Unbekannt"])
    }

    // ------------------------------------------------------------------ excel, pptx

    @Test fun excelCellsAreRealNumbersAndDates() {
        assertEquals(46388L, PdfToOffice.excelDate("01.01.2027"))
        assertEquals("0.45", PdfToOffice.parsePercent("45 %"))
        assertEquals(12.5, PdfToOffice.parseMoney("12,50 €")!!.toDouble(), 0.0001)
        val src = File(dir, "table.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p); val font = PdfEngine.loadFont(d)
            PDPageContentStream(d, p).use { cs ->
                fun t(x: Float, y: Float, s: String) { cs.beginText(); cs.setFont(font, 11f); cs.newLineAtOffset(x, y); cs.showText(s); cs.endText() }
                t(72f, 700f, "Datum"); t(300f, 700f, "Betrag"); t(72f, 680f, "01.01.2027"); t(300f, 680f, "1.234,56")
            }
            d.save(src)
        }
        val out = File(dir, "t.xlsx")
        PdfToOffice.toXlsx(src, out)
        val sheet = ZipFile(out).use { z -> z.getInputStream(z.getEntry("xl/worksheets/sheet1.xml")).readBytes().toString(Charsets.UTF_8) }
        assertTrue(sheet, sheet.contains("<v>46388</v>")); assertTrue(sheet, sheet.contains("<v>1234.56</v>"))
    }

    @Test fun pptxExportHasSlidesTextAndPicture() {
        val src = doc(pages = 2)
        val out = File(dir, "p.pptx")
        val r = PdfToLayout.toPptx(src, out, exact = false) { _, w, h -> Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
        assertEquals(2, r.pages); assertTrue(r.textBoxes >= 4)
        ZipFile(out).use { z ->
            val s1 = z.getInputStream(z.getEntry("ppt/slides/slide1.xml")).readBytes().toString(Charsets.UTF_8)
            assertTrue(s1.contains("SECRETWORD")); assertNotNull(z.getEntry("ppt/media/page1.jpeg")); assertNotNull(z.getEntry("ppt/theme/theme1.xml"))
        }
        val ex = File(dir, "e.pptx")
        assertEquals(0, PdfToLayout.toPptx(src, ex, exact = true) { _, w, h -> Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }.textBoxes)
        val dx = File(dir, "e.docx")
        PdfToLayout.toDocxExact(src, dx) { _, w, h -> Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
        ZipFile(dx).use { z -> assertNotNull(z.getEntry("word/media/page2.jpeg")) }
    }

    // ------------------------------------------------------------------ text helpers

    @Test fun extractiveSummaryKeepsOrderAndLength() {
        val t = (1..20).joinToString(" ") { "Sentence number $it talks about the contract deadline and payment of the invoice." } +
            " The final payment deadline is 15.03.2027 for invoice 4711 and must not be missed."
        val s = ExtractiveSummary.summarize(t, 4)
        assertEquals(4, s.size)
        val idx = s.map { t.indexOf(it) }
        assertEquals(idx.sorted(), idx)
    }

    @Test fun scanNameAndBusinessCard() {
        val d = GregorianCalendar(2026, 9, 3).time
        assertEquals("03.10.2026 - ST NICOLAI KIEL", ScanText.suggestName(listOf("ST NICOLAI KIEL" to 30f, "Gemeindebrief" to 12f, "03.10.2026" to 10f), d))
        val c = ScanText.parseCard(listOf("Max Mustermann", "Pflegedienstleitung", "Muster Pflege GmbH", "Hauptstraße 5", "24534 Neumünster", "Tel. +49 4321 123456", "max@muster-pflege.de", "www.muster-pflege.de"))
        assertEquals("Max Mustermann", c.name); assertEquals("Muster Pflege GmbH", c.company)
        assertTrue(c.vcard().contains("EMAIL;TYPE=WORK:max@muster-pflege.de"))
    }

    @Test fun noteTextCanBeReadAndChanged() {
        val src = doc(); val a = File(dir, "n1.pdf"); val b = File(dir, "n2.pdf")
        PdfTools.addNote(src, a, 0, 100f, 100f, "Erste Notiz")
        val hit = PdfTools.annotations(a, 0).single()
        assertEquals(listOf(0 to hit), PdfTools.annotationIndex(a))
        assertEquals("Erste Notiz", hit.contents)
        PdfTools.setAnnotationText(a, b, 0, hit.index, "Geändert")
        assertEquals("Geändert", PdfTools.annotations(b, 0).single().contents)
    }

    @Test fun graphicObjectCanBeFoundMovedAndDeleted() {
        val src = File(dir, "logo.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            PDPageContentStream(d, p).use { cs -> cs.setNonStrokingColor(0.8f, 0.1f, 0.1f); cs.addRect(100f, 700f, 60f, 40f); cs.fill(); cs.moveTo(170f, 700f); cs.lineTo(200f, 740f); cs.lineTo(230f, 700f); cs.fill() }
            d.save(src)
        }
        val g = PdfEngine.geoms(src)[0]
        val obj = Graphics.objectAt(src, 0, 130f, g.height - 720f)
        assertNotNull(obj)
        val moved = File(dir, "moved.pdf")
        Graphics.transform(src, moved, obj!!, RectF2(obj.bounds.left + 50, obj.bounds.top + 50, obj.bounds.right + 50, obj.bounds.bottom + 50))
        assertNotNull(Graphics.objectAt(moved, 0, 180f, g.height - 670f))
        val del = File(dir, "del.pdf")
        Graphics.transform(src, del, obj, null)
        assertNull(Graphics.objectAt(del, 0, 130f, g.height - 720f))
    }

    @Suppress("unused") private val keepWidget = PDAnnotationWidget::class
}
