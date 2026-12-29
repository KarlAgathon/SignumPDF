package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationTextMarkup
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDSignatureField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import io.github.karlagathon.signumpdf.data.OpenResult
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfExtra
import io.github.karlagathon.signumpdf.pdf.PdfTools
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/** generated documents of every kind; nothing of anybody's */
internal class Kinds185(private val dir: File) {
    private val rnd = java.util.Random(7)
    fun noise(w: Int, h: Int, gray: Boolean = false): Bitmap { val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val row = IntArray(w)
        for (y in 0 until h) { for (x in 0 until w) { val v = rnd.nextInt(0xFFFFFF); row[x] = 0xFF000000.toInt() or if (gray) (v and 255) * 0x10101 else v }; b.setPixels(row, 0, w, 0, y, w, 1) }; return b }
    private fun words(d: PDDocument, p: PDPage, title: String, lines: Int = 30, size: Float = 11f) = PDPageContentStream(d, p, PDPageContentStream.AppendMode.APPEND, true, true).use { c -> val b = p.mediaBox
        c.beginText(); c.setFont(PDType1Font.HELVETICA_BOLD, size * 1.6f); c.newLineAtOffset(b.lowerLeftX + b.width * .08f, b.upperRightY - b.height * .08f); c.showText(title); c.setFont(PDType1Font.TIMES_ROMAN, size); c.setLeading(size * 1.35f); c.newLineAtOffset(0f, -size * 2)
        for (l in 1..lines) { c.showText("$title, Zeile $l: der Mieter zahlt die Miete im Voraus."); c.newLine() }; c.endText() }
    fun make(name: String, pages: Int = 1, size: PDRectangle = PDRectangle.A4, build: (PDDocument) -> Unit = {}): File = File(dir, "$name.pdf").also { f -> PDDocument().use { d -> for (i in 1..pages) d.addPage(PDPage(size).also { p -> words(d, p, "Seite $i", if (size.height > 300f) 30 else 2, if (size.height > 300f) 11f else 6f) }); build(d); d.save(f) } }
    private fun picture(d: PDDocument, p: PDPage, b: Bitmap, jpeg: Float?, x: Float = 60f, y: Float = 60f, w: Float = 470f, h: Float = 400f) { val im = if (jpeg != null) JPEGFactory.createFromImage(d, b, jpeg) else LosslessFactory.createFromImage(d, b); b.recycle(); PDPageContentStream(d, p, PDPageContentStream.AppendMode.APPEND, true, true).use { it.drawImage(im, x, y, w, h) } }
    fun big() = make("ein grosses Blatt") { d -> for (i in 0..2) picture(d, d.getPage(0), noise(2200, 2200), .95f, y = 40f + i * 220f, h = 210f) }
    fun book(pages: Int, name: String) = make(name, 1) { d -> val im = JPEGFactory.createFromImage(d, noise(260, 260), .8f)
        for (i in 2..pages) { val p = PDPage(PDRectangle.A4); d.addPage(p); words(d, p, "Kapitel $i", 36); if (i % 3 == 0) PDPageContentStream(d, p, PDPageContentStream.AppendMode.APPEND, true, true).use { it.drawImage(im, 380f, 90f, 150f, 150f) } }
        val o = PDDocumentOutline(); d.documentCatalog.documentOutline = o; for (i in 0 until pages step 10) o.addLast(PDOutlineItem().apply { title = "Kapitel ${i + 1}"; setDestination(d.getPage(i)) }) }
    private fun form(d: PDDocument, fill: Boolean, sign: Boolean = false) { val f = PDAcroForm(d); d.documentCatalog.acroForm = f; val r = com.tom_roush.pdfbox.pdmodel.PDResources(); r.put(COSName.getPDFName("Helv"), PDType1Font.HELVETICA); f.defaultResources = r; f.defaultAppearance = "/Helv 12 Tf 0 g"
        for (n in 1..12) { val t = PDTextField(f).apply { partialName = "feld$n"; defaultAppearance = "/Helv 12 Tf 0 g" }; f.fields.add(t); val w = t.widgets[0]; w.rectangle = PDRectangle(60f, 60f + n * 24f, 200f, 18f); w.page = d.getPage(0); w.isPrinted = true; d.getPage(0).annotations.add(w); if (fill) t.value = "Wert $n" }
        if (sign) { val s = PDSignatureField(f); f.fields.add(s); val w = s.widgets[0]; w.rectangle = PDRectangle(300f, 60f, 200f, 50f); w.page = d.getPage(0); d.getPage(0).annotations.add(w) } }
    private fun raw(name: String, from: File, change: (ByteArray) -> ByteArray) = File(dir, "$name.pdf").also { it.writeBytes(change(from.readBytes())) }
    private fun locked(name: String, user: String, owner: String, modify: Boolean, pages: Int = 2) = make(name, pages) { PdfEngine.protect(it, user, owner, allowModify = modify) }
    private fun overlays(name: String): File { val src = make("quelle_$name", 3); val out = File(dir, "$name.pdf")
        PdfEngine.export(src, out, listOf(Overlay("a", OverlayKind.TEXT, 0, 220f, 150f, 320f, 40f, text = "Dom Breza", fontSize = 22f), Overlay("b", OverlayKind.INK, 1, 330f, 470f, 160f, 60f, points = listOf(0f, 60f, 20f, 0f, 40f, 60f, 160f, 5f))), { null }, false, keepEditable = true); src.delete(); return out }
    private fun marks(name: String): File { val src = book(24, "quelle_$name"); val out = File(dir, "$name.pdf"); PdfExtra.writeMarks(src, out, listOf(2, 5, 19), "Lesezeichen") { "Seite $it" }; src.delete(); return out }

    /** name, how it is made; "!" = it must be refused, "#" = it asks for the password "geheim" */
    val all: List<Pair<String, () -> File>> = listOf<Pair<String, () -> File>>(
        "A4" to { make("A4") }, "A5" to { make("A5", 2, PDRectangle.A5) }, "Letter" to { make("Letter", 3, PDRectangle.LETTER) }, "Legal" to { make("Legal", 2, PDRectangle.LEGAL) }, "A3" to { make("A3", 2, PDRectangle.A3) }, "A0 Plan" to { make("A0 Plan", 1, PDRectangle.A0) },
        "Visitenkarte" to { make("Visitenkarte", 2, PDRectangle(241f, 156f)) }, "Etikett" to { make("Etikett", 1, PDRectangle(120f, 60f)) }, "Kassenbon" to { make("Kassenbon", 1, PDRectangle(226f, 1900f)) }, "Folien 16 zu 9" to { make("Folien 16 zu 9", 20, PDRectangle(960f, 540f)) }, "quer" to { make("quer", 4, PDRectangle(842f, 595f)) },
        "gedreht 90" to { make("gedreht 90", 3) { d -> d.pages.forEach { it.rotation = 90 } } }, "gedreht 180" to { make("gedreht 180", 3) { d -> d.pages.forEach { it.rotation = 180 } } }, "gedreht 270" to { make("gedreht 270", 3) { d -> d.pages.forEach { it.rotation = 270 } } }, "gedreht minus 90" to { make("gedreht minus 90", 2) { d -> d.pages.forEach { it.cosObject.setInt(COSName.ROTATE, -90) } } },
        "alles gemischt" to { make("alles gemischt", 2) { d -> d.addPage(PDPage(PDRectangle.A3)); d.addPage(PDPage(PDRectangle(300f, 900f)).apply { rotation = 90 }); d.addPage(PDPage(PDRectangle.A6)) } }, "beschnitten" to { make("beschnitten", 3) { d -> d.pages.forEach { it.cropBox = PDRectangle(60f, 120f, 400f, 560f) } } }, "Ursprung verschoben" to { make("Ursprung verschoben", 2, PDRectangle(-200f, 300f, 595f, 842f)) },
        "leere Seiten" to { make("leere Seiten") { d -> repeat(40) { d.addPage(PDPage(PDRectangle.A4)) } } }, "Foto JPEG" to { make("Foto JPEG") { d -> picture(d, d.getPage(0), noise(1200, 1000), .85f) } }, "Foto PNG" to { make("Foto PNG") { d -> picture(d, d.getPage(0), noise(700, 600), null) } }, "grau" to { make("grau") { d -> picture(d, d.getPage(0), noise(900, 700, true), .8f) } },
        "durchsichtig" to { make("durchsichtig") { d -> val b = Bitmap.createBitmap(500, 400, Bitmap.Config.ARGB_8888); android.graphics.Canvas(b).drawCircle(250f, 200f, 180f, android.graphics.Paint().apply { color = 0x66D02020 }); picture(d, d.getPage(0), b, null) } }, "Scan ohne Text" to { File(dir, "Scan ohne Text.pdf").also { f -> PDDocument().use { d -> repeat(5) { val p = PDPage(PDRectangle.A4); d.addPage(p); picture(d, p, noise(620, 877, true), .7f, 0f, 0f, 595f, 842f) }; d.save(f) } } },
        "ein grosses Blatt" to { big() }, "Buch 200 Seiten" to { book(200, "Buch 200 Seiten") }, "Buch 600 Seiten" to { book(600, "Buch 600 Seiten") }, "Fotobuch 30" to { make("Fotobuch 30", 30) { d -> d.pages.forEach { picture(d, it, noise(500, 420), .8f) } } },
        "Kapitel verschachtelt" to { make("Kapitel verschachtelt", 12) { d -> val o = PDDocumentOutline(); d.documentCatalog.documentOutline = o; for (i in 0..11) { val a = PDOutlineItem().apply { title = "Teil $i"; setDestination(d.getPage(i)) }; o.addLast(a); a.addLast(PDOutlineItem().apply { title = "Abschnitt"; setDestination(d.getPage(i)) }) } } }, "Lesezeichen von Signum" to { marks("Lesezeichen von Signum") }, "Text und Unterschrift von Signum" to { overlays("Text und Unterschrift von Signum") },
        "Notizen" to { make("Notizen", 3) { d -> for (p in d.pages) p.annotations.add(PDAnnotationText().apply { rectangle = PDRectangle(100f, 700f, 20f, 20f); contents = "Notiz" }) } }, "markierte Zeilen" to { make("markierte Zeilen") { d -> d.getPage(0).annotations.add(PDAnnotationTextMarkup(PDAnnotationTextMarkup.SUB_TYPE_HIGHLIGHT).apply { rectangle = PDRectangle(50f, 700f, 300f, 20f); quadPoints = floatArrayOf(50f, 720f, 350f, 720f, 50f, 700f, 350f, 700f) }) } }, "Links" to { make("Links", 2) { d -> d.getPage(0).annotations.add(PDAnnotationLink().apply { rectangle = PDRectangle(50f, 700f, 300f, 20f) }) } },
        "Formular leer" to { make("Formular leer") { form(it, false) } }, "Formular ausgefuellt" to { make("Formular ausgefuellt") { form(it, true) } }, "Formular mit Unterschriftsfeld" to { make("Formular mit Unterschriftsfeld") { form(it, false, true) } }, "Formular ohne Felder" to { make("Formular ohne Felder") { it.documentCatalog.acroForm = PDAcroForm(it) } },
        "nur lesen" to { locked("nur lesen", "", "chef", false) }, "geschuetzt mit Rechten" to { locked("geschuetzt mit Rechten", "", "chef", true, 40) }, "#Passwort" to { locked("Passwort", "geheim", "chef", true) }, "#Passwort lang" to { locked("Passwort lang", "geheim", "chef", true, 60) },
        "Titel und Verfasser" to { make("Titel und Verfasser") { it.documentInformation.apply { title = "Рачун Љубљана"; author = "Šćepan Đurić"; keywords = "a, b" } } }, "Name mit Zeichen" to { make("Račun ž đ (2) & Größe") }, "Name arabisch" to { make("فاتورة ١٢") }, "Name sehr lang" to { make("Vertrag " + "sehr langer Name ".repeat(6)) },
        "vom Drucker des Telefons" to { File(dir, "vom Drucker.pdf").also { f -> val d = android.graphics.pdf.PdfDocument(); repeat(6) { n -> val p = d.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, n + 1).create()); p.canvas.drawText("Seite ${n + 1}", 80f, 80f, android.graphics.Paint().apply { textSize = 30f }); d.finishPage(p) }; f.outputStream().use(d::writeTo); d.close() } }, "Text zu PDF" to { File(dir, "Text zu PDF.pdf").also { PdfTools.textToPdf("Sehr geehrte Damen und Herren, " .repeat(400), it, 13f) } },
        "Muell am Ende" to { raw("Muell am Ende", make("q1", 2)) { it + ByteArray(3000) { 65 } } }, "Muell am Anfang" to { raw("Muell am Anfang", make("q2", 2)) { "HTTP/1.1 200 OK\r\n\r\n".toByteArray() + it } }, "ohne Ende" to { raw("ohne Ende", make("q3", 3)) { it.copyOf(it.size - 30) } }, "falsches Verzeichnis" to { raw("falsches Verzeichnis", make("q4", 3)) { b -> String(b, Charsets.ISO_8859_1).replace(Regex("startxref\\s+\\d+"), "startxref\n17").toByteArray(Charsets.ISO_8859_1) } },
        "spaeter ergaenzt" to { val q = make("spaeter ergaenzt", 2); PDDocument.load(q).use { d -> d.documentInformation.title = "neu"; d.documentInformation.cosObject.isNeedToBeUpdated = true; d.documentCatalog.cosObject.isNeedToBeUpdated = true; val o = java.io.ByteArrayOutputStream(); d.saveIncremental(o); q.writeBytes(o.toByteArray()) }; q },
        "Seitenbaum tief" to { make("Seitenbaum tief", 6) { d -> val root = d.pages.cosObject; val kids = root.getDictionaryObject(COSName.KIDS) as COSArray; val sub = COSDictionary(); sub.setItem(COSName.TYPE, COSName.PAGES); sub.setItem(COSName.PARENT, root); sub.setInt(COSName.COUNT, kids.size()); sub.setItem(COSName.KIDS, kids); for (i in 0 until kids.size()) (kids.getObject(i) as COSDictionary).setItem(COSName.PARENT, sub); root.setItem(COSName.KIDS, COSArray().apply { add(sub) }) } },
        "viele Linien" to { make("viele Linien") { d -> PDPageContentStream(d, d.getPage(0), PDPageContentStream.AppendMode.APPEND, true, true).use { c -> for (i in 0 until 9000) { c.moveTo(rnd.nextInt(595).toFloat(), rnd.nextInt(842).toFloat()); c.lineTo(rnd.nextInt(595).toFloat(), rnd.nextInt(842).toFloat()); c.stroke() } } } }, "Seite ohne Inhalt" to { File(dir, "Seite ohne Inhalt.pdf").also { f -> PDDocument().use { d -> d.addPage(PDPage(PDRectangle.A4)); d.save(f) } } },
        "!leere Datei" to { File(dir, "leere Datei.pdf").also { it.writeBytes(ByteArray(0)) } }, "!nur Text" to { File(dir, "nur Text.pdf").also { it.writeText("Das ist kein PDF. ".repeat(50)) } }, "!halb geladen" to { raw("halb geladen", make("q5")) { it.copyOf(60) } }, "!ohne Seiten" to { File(dir, "ohne Seiten.pdf").also { f -> PDDocument().use { it.save(f) } } },
    )
}

/** 1.8.5 (owner 29.12.2026): opening 50 and more kinds of documents: nothing is lost by reading the file in one go, and it is faster than 1.8.4 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Open185Test {
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun say(t: String) { android.util.Log.i("SIGNUMTEST", t); File(File(ctx.filesDir, "screens").apply { mkdirs() }, "opens185.txt").appendText("$t\n") }
    private inline fun <T> ms(run: () -> T): Pair<T, Long> { val t = android.os.SystemClock.elapsedRealtime(); val r = run(); return r to android.os.SystemClock.elapsedRealtime() - t }
    /** 154 pages like the manual of a computer: six fonts of its own, links, pictures, packed the way large programs pack it */
    private fun manual(dir: File) = File(dir, "Handbuch 154.pdf").also { f -> InstrumentationRegistry.getInstrumentation().context.assets.open("manual154.pdf").use { i -> f.outputStream().use { i.copyTo(it) } } }
    private fun size(f: File) = if (f.length() > 1_000_000) "%.1f MB".format(java.util.Locale.US, f.length() / 1048576f) else "${f.length() / 1024} KB"

    @Test fun a_kinds() { com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx); val dir = File(ctx.filesDir, "documents/Kinds").apply { deleteRecursively(); mkdirs() }; val bad = ArrayList<String>(); var good = 0
        try { for ((label, make) in Kinds185(dir).all + ("Handbuch" to { manual(dir) })) { var f: File? = null
            try { f = make(); val uri = android.net.Uri.fromFile(f); val name = label.trimStart('!', '#'); val was = f.readBytes().contentHashCode()
                var (r, t) = ms { runBlocking { Sessions.open(ctx, uri) } }
                if (label.startsWith("!")) { assertTrue("refused calmly: $r", r is OpenResult.Error); say("$name: ${size(f)}, refused with a message"); good++; continue }
                if (label.startsWith("#")) { assertTrue("asks for the password", r is OpenResult.NeedPassword); val p = (r as OpenResult.NeedPassword).pending; assertTrue("a wrong one is not taken", runBlocking { Sessions.unlock(p, "falsch") } is OpenResult.NeedPassword); r = runBlocking { Sessions.unlock(p, "geheim") } }
                assertTrue("opened: $r ${(r as? OpenResult.Error)?.reason}", r is OpenResult.Ok); val s = (r as OpenResult.Ok).session
                try { val rev = s.current.rev
                    // the same as when every question reads the file for itself, as 1.8.4 did
                    assertEquals("pages", PdfEngine.geoms(rev), s.geoms); val own = PdfEngine.info(rev); val i = s.info!!; val src = s.originalInfo!!
                    assertEquals("facts", own.copy(encrypted = src.encrypted, canModify = src.canModify, canCopy = src.canCopy, canAnnotate = src.canAnnotate, canFill = src.canFill, canPrint = src.canPrint, owner = src.owner), i)
                    val key = if (label.startsWith("#")) "geheim" else null; assertEquals("rights", PdfEngine.info(f, key), src); assertEquals("bookmarks", PdfExtra.marks(rev), s.marks185)
                    if (label == "Lesezeichen von Signum") assertEquals(listOf(2, 5, 19), s.marks185); if (label == "Text und Unterschrift von Signum") assertEquals(listOf("a", "b"), s.current.overlays.map { it.id }.sorted())
                    if (label == "nur lesen") assertTrue("stays read only", !i.canModify)
                    for (p in listOf(0, s.geoms.size - 1).distinct()) { val g = s.geoms[p]; val b = s.renderer!!.renderBlocking(p, 300, (300 * g.height / g.width).toInt()); assertTrue("page $p is drawn", b != null); if (label !in listOf("leere Seiten", "Seite ohne Inhalt", "alles gemischt")) { val px = IntArray(b!!.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height); assertTrue("page $p is not empty", px.any { it != -1 }) } }
                    assertEquals("the file itself is untouched", was, f.readBytes().contentHashCode())
                    say("$name: ${size(f)}, ${s.geoms.size} pages, $t ms") } finally { s.close() }
                Sessions.close(s.id); good++
            } catch (e: Throwable) { bad += "$label: $e"; say("PROBLEM $label: $e") } finally { f?.let { x -> Prefs.removeRecent(android.net.Uri.fromFile(x).toString()); x.delete() } } } } finally { dir.deleteRecursively() }
        say("$good good, ${bad.size} bad"); assertTrue("$good good, bad: ${bad.joinToString("\n")}", bad.isEmpty() && good >= 50) }

    /** the reads that 1.8.4 did, one after the other, against the opening of now; the middle of five */
    @Test fun b_faster() { com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx); val dir = File(ctx.filesDir, "documents/Kinds2").apply { mkdirs() }; val k = Kinds185(dir)
        try { for (f in listOf(k.make("ein Blatt"), k.big(), k.book(200, "Buch 200"), k.book(600, "Buch 600"), manual(dir))) { val uri = android.net.Uri.fromFile(f); fun mid(l: List<Long>) = l.sorted()[l.size / 2]
            fun old() { PdfEngine.needsPassword(f); PdfEngine.info(f); PdfEngine.withDoc(f) { it.numberOfPages }; PdfEngine.info(f); PdfEngine.info(f); PdfEngine.liftSignumObjects(f, File(dir, "x.pdf"), File(dir, "x")) { false }; PdfEngine.geoms(f); PdfEngine.info(f); PdfTools.displayCopy(f)?.delete() }
            fun now() { PdfEngine.withDoc(f) { d -> PdfEngine.info(d); PdfExtra.marks(d); PdfEngine.geoms(d); PdfEngine.hasSignumObjects(d); PdfTools.displayCopy(d, f)?.delete() } }
            old(); now(); val a = mid(List(5) { ms { old() }.second }); val b = mid(List(5) { ms { now() }.second }); val c = mid(List(5) { ms { (runBlocking { Sessions.open(ctx, uri) } as OpenResult.Ok).session.let { Sessions.close(it.id) } }.second })
            say("reading ${f.name} ${size(f)}: as in 1.8.4 $a ms, now $b ms, whole opening now $c ms"); if (a > 200) assertTrue("${f.name} is read faster: $a $b", b < a * .5f); Prefs.removeRecent(uri.toString()) } } finally { dir.deleteRecursively() } }
}
