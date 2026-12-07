package io.github.karlagathon.signumpdf

import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.font.PDFontFactory
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.karlagathon.signumpdf.pdf.EditMode
import io.github.karlagathon.signumpdf.pdf.FieldChange
import io.github.karlagathon.signumpdf.pdf.FontFallback
import io.github.karlagathon.signumpdf.pdf.FormEngine
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.TextShaping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest
import java.text.Normalizer

/**
 * 1.2.4 P0 Unicode: synthetic fixtures with not-embedded fonts (U1–U5, tools/make_unicode_fixtures.py) and the
 * owner's synthetic SIGNUM_Unicode_Test_BS_HR_SR.pdf. Checks what is drawn (fonts available for every glyph) AND
 * what is stored / extracted (field values, text), never only that a save succeeded.
 * Outputs for the independent PDFium check are written to build/test-output/unicode.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class Unicode124Test {
    private lateinit var dir: File
    private val outDir = File("build/test-output/unicode").apply { mkdirs() }

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        PDFBoxResourceLoader.init(ctx); PdfEngine.init(ctx)
        dir = File(ctx.cacheDir, "uni").apply { deleteRecursively(); mkdirs() }
    }

    private fun fixture(name: String): File = File(dir, name).also { f ->
        javaClass.classLoader!!.getResourceAsStream("fixtures/unicode/$name")!!.use { i -> f.outputStream().use { i.copyTo(it) } }
    }
    private fun sha(f: File) = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
    private fun text(f: File) = PDDocument.load(f).use { PDFTextStripper().getText(it) }
    /** NFC with runs of white space as one space (extractors add spacing between positioned glyph runs) */
    private fun nfc(s: String) = Normalizer.normalize(s, Normalizer.Form.NFC).replace(Regex("[ \\t]+"), " ")
    private fun keep(f: File, name: String) = f.copyTo(File(outDir, name), overwrite = true)

    /** every font drawn on any page (also inside form XObjects / painted appearances), with its embedded state */
    private fun fonts(f: File): List<Pair<String, Boolean>> = PDDocument.load(f).use { d ->
        val out = ArrayList<Pair<String, Boolean>>()
        fun visit(res: PDResources?, depth: Int) {
            if (res == null || depth > 8) return
            val fd = res.cosObject.getCOSDictionary(COSName.FONT)
            if (fd != null) for (k in fd.keySet()) {
                val dict = fd.getDictionaryObject(k) as? COSDictionary ?: continue
                val font = PDFontFactory.createFont(dict)
                out += (font.name ?: k.name) to font.isEmbedded
            }
            for (x in res.xObjectNames) (res.getXObject(x) as? PDFormXObject)?.let { visit(it.resources, depth + 1) }
        }
        d.pages.forEach { visit(it.resources, 0) }
        out
    }

    @Test fun reproducesTheDefectInputs() {
        // the fixtures really use fonts a viewer has to substitute
        for (n in listOf("U1_type1_differences.pdf", "U2_truetype_arial.pdf", "U3_type0_identity.pdf")) {
            assertTrue(n, fonts(fixture(n)).any { !it.second })
        }
    }

    @Test fun displayCopyGivesEveryNotEmbeddedFontAUnicodeProgram() {
        for (n in listOf("U1_type1_differences.pdf", "U2_truetype_arial.pdf", "U3_type0_identity.pdf", "U4_form_ap_helvetica.pdf")) {
            val src = fixture(n)
            val before = sha(src)
            val copy = PdfTools.displayCopy(src)
            assertNotNull(n, copy)
            assertEquals("$n: the document itself is never changed", before, sha(src))
            val f = fonts(copy!!)
            assertTrue("$n: not embedded after fallback: $f", f.all { it.second })
            // what the page says is unchanged
            val t = nfc(text(copy))
            if (n.startsWith("U4")) {
                listOf("Ana Čović", "Čakovec", "Amina Ćatić", "Đorđe Čengić").forEach { assertTrue("$n missing $it in $t", t.contains(it)) }
            } else {
                assertEquals(n, nfc(text(src)), t)
                assertTrue("$n: $t", t.contains("Ana Čović, Ćatić, Đurić, Šarić, Žužić"))
                if (n.startsWith("U3")) assertTrue(t.contains("Ђорђе Ћирић, Љиљана Његић"))
            }
            keep(copy, n.replace(".pdf", ".display.pdf"))
            copy.delete()
        }
    }

    @Test fun fieldsWithoutAppearanceAreShownWithEveryCharacter() {
        val src = fixture("U5_form_no_ap.pdf")
        val copy = PdfTools.displayCopy(src)!!
        val t = nfc(text(copy))
        listOf("Ana Čović", "Čakovec", "Amina Ćatić", "Đorđe Čengić").forEach { assertTrue("missing $it in $t", t.contains(it)) }
        assertTrue(fonts(copy).all { it.second })
        keep(copy, "U5_form_no_ap.display.pdf")
    }

    @Test fun ownersFixtureFillSaveReopenKeepsEveryCharacter() {
        val src = fixture("SIGNUM_Unicode_Test_BS_HR_SR.pdf")
        val before = FormEngine.widgets(src).associate { it.field to it.value }
        assertEquals("Ana Čović", before["p1_field1"])
        assertEquals("Милица Ђорђевић", before["p3_field1"])
        val values = mapOf(
            "p1_field1" to "Željka Ćosić-Čengić", "p1_field3" to "Čakovec – Đakovo",
            "p2_field1" to "Džemila Šehić", "p2_field2" to "Džemala Bijedića 24 đ",
            "p3_field1" to "Љиљана Његић", "p3_field2" to "Џона Ђурића 7", "p3_field3" to "Ћуприја",
        )
        val out = File(dir, "filled.pdf")
        FormEngine.fill(src, out, values.mapValues { FieldChange.Text(it.value) })
        val after = FormEngine.widgets(out).associate { it.field to it.value }
        values.forEach { (k, v) -> assertEquals(k, v, after[k]) }
        assertEquals("untouched field keeps its value", "Školska ulica 12", after["p1_field2"])
        // page content (static text) of every page is untouched
        PDDocument.load(src).use { a -> PDDocument.load(out).use { b ->
            for (i in 0 until a.numberOfPages) {
                assertEquals("page ${i + 1} content", a.getPage(i).contents.readBytes().toList(), b.getPage(i).contents.readBytes().toList())
            }
        } }
        // the appearances that are now drawn contain the same characters
        val copy = PdfTools.displayCopy(out)!!
        keep(out, "owner-fixture-filled.pdf"); keep(copy, "owner-fixture-filled.display.pdf")
        val t = nfc(text(copy))
        val diag = PDDocument.load(out).use { d ->
            d.documentCatalog.acroForm.fieldTree.joinToString("\n") { f ->
                val w = (f as? com.tom_roush.pdfbox.pdmodel.interactive.form.PDTerminalField)?.widgets?.firstOrNull()
                val ap = w?.normalAppearanceStream
                val fontsInAp = ap?.resources?.fontNames?.joinToString { n -> n.name + "=" + runCatching { ap.resources.getFont(n).name + "/emb=" + ap.resources.getFont(n).isEmbedded }.getOrDefault("?") }
                "${f.fullyQualifiedName}: DA=${(f as? com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField)?.defaultAppearance} AP fonts=[$fontsInAp] content=${ap?.contentStream?.toByteArray()?.let { String(it, Charsets.ISO_8859_1).take(160) }}"
            }
        }
        File(outDir, "owner-fixture-diagnostics.txt").writeText(diag + "\n\nextracted:\n" + t)
        values.values.forEach { assertTrue("drawn text missing $it in:\n$t\n$diag", t.contains(it)) }
        // the replaced prefilled value must not stay visible under the new one
        assertFalse("old value still drawn: $t", t.contains("Ana Čović"))
        assertTrue(fonts(copy).all { it.second })
        // reopen once more: saving again changes nothing about the values
        val again = File(dir, "again.pdf")
        FormEngine.fill(out, again, mapOf("p2_field3" to FieldChange.Text("Živinice")))
        val third = FormEngine.widgets(again).associate { it.field to it.value }
        values.forEach { (k, v) -> assertEquals(k, v, third[k]) }
    }

    @Test fun everyLocaleStringSurvivesAFieldExactly() {
        val lines = javaClass.classLoader!!.getResourceAsStream("fixtures/unicode/Unicode_regression_strings_UTF8.txt")!!
            .bufferedReader(Charsets.UTF_8).readLines().drop(1).filter { ':' in it }
        assertTrue(lines.size >= 17)
        val report = StringBuilder()
        for ((i, line) in lines.withIndex()) {
            val tag = line.substringBefore(':'); val value = line.substringAfter(": ")
            val src = fixture("U5_form_no_ap.pdf")
            val out = File(dir, "loc$i.pdf")
            FormEngine.fill(src, out, mapOf("hr_name" to FieldChange.Text(value)))
            val stored = FormEngine.widgets(out).first { it.field == "hr_name" }.value
            assertEquals("$tag: stored value must be exactly what was typed (NFC/NFD kept)", value, stored)
            val copy = PdfTools.displayCopy(out)!!
            val drawn = Normalizer.normalize(text(copy), Normalizer.Form.NFKC)
            val want = Normalizer.normalize(value, Normalizer.Form.NFKC)
            val ok = if (TextShaping.hasRtl(value)) {
                // Arabic is drawn shaped in visual order; extractors give the letters back, compare the letters
                val letters = want.filter { it.isLetterOrDigit() }.toList().sorted()
                val got = drawn.filter { it.isLetterOrDigit() }
                letters.all { ch -> got.count { it == ch } >= letters.count { it == ch } }
            } else drawn.contains(want)
            assertFalse("$tag: no replacement character", drawn.contains('�') || (drawn.contains('?') && !value.contains('?')))
            assertTrue("$tag: drawn text does not contain $want: $drawn", ok)
            assertTrue("$tag: all fonts embedded", fonts(copy).all { it.second })
            report.append(tag).append(": OK\n")
            if (i < 3 || TextShaping.hasRtl(value)) keep(copy, "locale-${tag.replace(Regex("[^A-Za-z]"), "")}.display.pdf")
        }
        File(outDir, "LOCALES.txt").writeText(report.toString())
    }

    @Test fun nativeEditOfNotEmbeddedFontEmbedsNewCharacters() {
        val src = fixture("U1_type1_differences.pdf")
        val run = PdfEngine.scanPage(src, 0).runs.first { it.text.startsWith("Ana") }
        val out = File(dir, "edit.pdf")
        val r = PdfEngine.replaceText(src, out, 0, run.opIndices, "Ana Ćosić Đurđević Љиљана")
        assertTrue(r.verified)
        assertEquals(EditMode.SUBSTITUTED, r.mode)
        val t = nfc(text(out))
        assertTrue(t, t.contains("Ana Ćosić Đurđević Љиљана"))
        assertTrue(t.contains("U1 Type1 Helvetica"))
        keep(out, "U1-edited.pdf")
    }

    @Test fun shapingKeepsLtrAndOrdersRtl() {
        val ltr = "Ana Čović — ЉЊЂЋЏ"
        assertTrue(TextShaping.visual(ltr) === ltr)
        val v = TextShaping.visual("الاسم")
        assertTrue("presentation forms", v.any { it.code in 0xFE70..0xFEFF })
        assertEquals("letters kept", 5, Normalizer.normalize(v, Normalizer.Form.NFKC).length)
        // visual order: the logical first letter (alef) is drawn last
        assertEquals('ا', Normalizer.normalize(v.last().toString(), Normalizer.Form.NFKC)[0])
        val nfd = "Č ć"
        assertTrue(TextShaping.visual(nfd) === nfd)
    }

    @Test fun substituteChoosesMatchingFace() {
        assertEquals("fonts/DejaVuSans.ttf", FontFallback.substituteAsset("Helvetica", 32, 0f))
        assertEquals("fonts/DejaVuSans-Bold.ttf", FontFallback.substituteAsset("Arial,Bold", 32, 0f))
        assertEquals("fonts/DejaVuSerif-Italic.ttf", FontFallback.substituteAsset("ABCDEF+TimesNewRomanPS-ItalicMT", 34, 0f))
        assertEquals("fonts/DejaVuSansMono.ttf", FontFallback.substituteAsset("Courier", 33, 0f))
        assertTrue(FontFallback.isSymbolName("ZapfDingbats"))
    }
}
