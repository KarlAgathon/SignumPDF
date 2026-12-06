package io.github.karlagathon.signumpdf

import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import io.github.karlagathon.signumpdf.pdf.FieldChange
import io.github.karlagathon.signumpdf.pdf.FieldKeyboard
import io.github.karlagathon.signumpdf.pdf.FieldProps
import io.github.karlagathon.signumpdf.pdf.FormEngine
import io.github.karlagathon.signumpdf.pdf.NewFormField
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.UnsupportedEditException
import io.github.karlagathon.signumpdf.pdf.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest

/** 1.2.3 items 19, 20, 23: real AcroForm values and structure on a copy of the owner's SIGNUM_Form_Test.pdf. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class FormEngineTest {
    private lateinit var dir: File
    private lateinit var fixture: File

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        PDFBoxResourceLoader.init(ctx); PdfEngine.init(ctx)
        dir = File(ctx.cacheDir, "fe").apply { deleteRecursively(); mkdirs() }
        fixture = File(dir, "SIGNUM_Form_Test.pdf")
        javaClass.classLoader!!.getResourceAsStream("fixtures/SIGNUM_Form_Test.pdf")!!.use { i -> fixture.outputStream().use { i.copyTo(it) } }
    }

    private var n = 0
    private fun next() = File(dir, "out${n++}.pdf")
    private fun sha(f: File) = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }

    @Test fun readsEveryWidgetOfTheFixture() {
        val w = FormEngine.widgets(fixture)
        assertEquals(25, w.size)
        val byName = w.groupBy { it.field }
        assertEquals(3, byName["contact"]!!.size)
        assertTrue(byName["contact"]!!.all { it.kind == WidgetKind.RADIO })
        assertEquals(listOf("Email", "Phone", "Post"), byName["contact"]!!.map { it.onValue })
        assertEquals(WidgetKind.COMBO, byName["country"]!!.single().kind)
        assertEquals(WidgetKind.LIST, byName["doc_type"]!!.single().kind)
        assertEquals(6, byName["short_code"]!!.single().maxLen)
        assertTrue(byName["readonly"]!!.single().readOnly)
        assertTrue(byName["notes"]!!.single().multiline)
        assertEquals(FieldKeyboard.EMAIL, byName["email"]!!.single().keyboard)
        assertEquals(FieldKeyboard.PHONE, byName["phone"]!!.single().keyboard)
        assertEquals(1, byName["scan"]!!.single().page)
        // display space: first_name sits near the top of page 1 (PDF y 650..678 on an 842 pt page)
        val fnBox = byName["first_name"]!!.single().bounds
        assertEquals(842f - 678f, fnBox.top, 1f); assertEquals(40f, fnBox.left, 1f)
        // fill order: page 1 first, top to bottom
        val order = FormEngine.fillOrder(w).map { it.field }
        assertEquals("first_name", order.first())
        assertTrue(order.indexOf("comments") > order.indexOf("notes"))
        assertFalse("read-only is never offered", "readonly" in order)
    }

    @Test fun fillsRealValuesThatReopen() {
        val src = sha(fixture)
        val out = next()
        FormEngine.fill(fixture, out, mapOf(
            "first_name" to FieldChange.Text("Ana"),
            "last_name" to FieldChange.Text("Ćosić"),
            "contact" to FieldChange.Radio("Phone"),
            "scan" to FieldChange.Check("Yes", true),
            "country" to FieldChange.Choice(listOf(FormEngine.widgets(fixture).first { it.field == "country" }.options.last())),
            "notes" to FieldChange.Text("Line one\nLine two"),
        ))
        assertEquals("the original is never changed", src, sha(fixture))
        val w = FormEngine.widgets(out).groupBy { it.field }
        assertEquals("Ana", w["first_name"]!!.single().value)
        assertEquals("Ćosić", w["last_name"]!!.single().value)
        assertEquals(listOf(false, true, false), w["contact"]!!.map { it.checked })
        assertTrue(w["scan"]!!.single().checked)
        assertFalse("independent check boxes stay independent", w["edit"]!!.single().checked)
        assertEquals("Line one\nLine two", w["notes"]!!.single().value)
        PdfEngine.withDoc(out) { d ->
            val form = d.documentCatalog.acroForm
            val ln = form.getField("last_name").widgets.first()
            assertTrue("value has an appearance stream (no overlay)", ln.normalAppearanceStream != null)
            val radio = form.getField("contact")
            assertEquals("Phone", (radio.cosObject.getDictionaryObject(COSName.V) as COSName).name)
            assertEquals(listOf("Off", "Phone", "Off"), radio.widgets.map { (it.cosObject.getDictionaryObject(COSName.AS) as COSName).name })
        }
        assertTrue(FormEngine.check(out).isEmpty())
        // kept for the CI check with an independent reader (pypdf): values and /AS must be readable there too
        File(System.getProperty("user.dir") ?: ".", "build/test-output").apply { mkdirs() }.let { out.copyTo(File(it, "form-filled.pdf"), overwrite = true) }
    }

    @Test fun refusesReadOnlyMaxLengthAndForeignChoice() {
        fun refused(ch: Map<String, FieldChange>) = try { FormEngine.fill(fixture, next(), ch); fail("accepted $ch") } catch (_: UnsupportedEditException) {}
        refused(mapOf("readonly" to FieldChange.Text("x")))
        refused(mapOf("short_code" to FieldChange.Text("1234567")))
        refused(mapOf("country" to FieldChange.Choice(listOf("Atlantis"))))
        val ok = next()
        FormEngine.fill(fixture, ok, mapOf("short_code" to FieldChange.Text("123456")))
        assertEquals("123456", FormEngine.widgets(ok).first { it.field == "short_code" }.value)
    }

    @Test fun editFormKeepsStructureWhole() {
        // move + resize inside the page
        val moved = next()
        FormEngine.moveWidget(fixture, moved, "email", 0, RectF2(60f, 230f, 400f, 260f))
        val e = FormEngine.widgets(moved).first { it.field == "email" }
        assertEquals(60f, e.bounds.left, 0.5f); assertEquals(230f, e.bounds.top, 0.5f); assertEquals(340f, e.bounds.width, 0.5f)
        // outside the page is clamped back, size kept
        val clamped = next()
        FormEngine.moveWidget(moved, clamped, "email", 0, RectF2(500f, 830f, 840f, 860f))
        val c = FormEngine.widgets(clamped).first { it.field == "email" }.bounds
        assertTrue(c.right <= 595.3f && c.bottom <= 841.9f && c.left >= 0f); assertEquals(340f, c.width, 0.5f)

        // duplicate: unique name, empty value, same type
        val dup = next()
        val filled = next()
        FormEngine.fill(fixture, filled, mapOf("city" to FieldChange.Text("Sarajevo")))
        val newName = FormEngine.duplicate(filled, dup, "city", 0, 0f, 40f)
        assertEquals("city_2", newName)
        val dw = FormEngine.widgets(dup).groupBy { it.field }
        assertEquals("", dw["city_2"]!!.single().value)
        assertEquals("Sarajevo", dw["city"]!!.single().value)
        assertEquals(WidgetKind.TEXT, dw["city_2"]!!.single().kind)
        // the copy is fillable on its own
        val f2 = next(); FormEngine.fill(dup, f2, mapOf("city_2" to FieldChange.Text("Tuzla")))
        assertEquals("Sarajevo", FormEngine.widgets(f2).first { it.field == "city" }.value)

        // radio duplicate = one more option of the same group with a unique state
        val r2 = next()
        assertEquals("contact", FormEngine.duplicate(fixture, r2, "contact", 2, 150f, 0f))
        val radios = FormEngine.widgets(r2).filter { it.field == "contact" }
        assertEquals(4, radios.size); assertEquals(4, radios.mapNotNull { it.onValue }.toSet().size)
        val r3 = next(); FormEngine.fill(r2, r3, mapOf("contact" to FieldChange.Radio(radios.last().onValue!!)))
        assertEquals(1, FormEngine.widgets(r3).count { it.field == "contact" && it.checked })

        // remove one radio option: the group stays, the others keep working
        val rm = next()
        FormEngine.removeWidget(fixture, rm, "contact", 0) // the selected "Email"
        val left = FormEngine.widgets(rm).filter { it.field == "contact" }
        assertEquals(listOf("Phone", "Post"), left.map { it.onValue })
        assertTrue("no orphan: nothing selected after removing the selected option", left.none { it.checked })
        // remove a whole field: gone from /Fields and from the page /Annots, other widgets untouched
        val rm2 = next()
        FormEngine.removeWidget(rm, rm2, "notes", 0)
        val after = FormEngine.widgets(rm2)
        assertTrue(after.none { it.field == "notes" })
        assertEquals(25 - 2, after.size)
        assertTrue(FormEngine.check(rm2).isEmpty())
        listOf(moved, clamped, dup, r2, r3, rm).forEach { assertTrue(it.name, FormEngine.check(it).isEmpty()) }
        File(System.getProperty("user.dir") ?: ".", "build/test-output").apply { mkdirs() }.let { rm2.copyTo(File(it, "form-edited.pdf"), overwrite = true) }
    }

    @Test fun propertiesAndNewFields() {
        val p = next()
        val name = FormEngine.setProps(fixture, p, "comments", FieldProps(name = "remarks", required = true, maxLen = 200, fontSize = 9f))
        assertEquals("remarks", name)
        val r = FormEngine.widgets(p).first { it.field == "remarks" }
        assertTrue(r.required); assertEquals(200, r.maxLen); assertEquals(9f, r.fontSize, 0.01f)
        try { FormEngine.setProps(p, next(), "remarks", FieldProps(name = "email")); fail("duplicate name accepted") } catch (_: UnsupportedEditException) {}
        val o = next()
        FormEngine.setProps(fixture, o, "doc_type", FieldProps(options = listOf("Invoice", "Letter")))
        assertEquals(listOf("Invoice", "Letter"), FormEngine.widgets(o).first { it.field == "doc_type" }.options)

        var cur = fixture
        for (t in NewFormField.values()) {
            val out = next()
            FormEngine.add(cur, out, 1, RectF2(60f, 700f, 260f, 724f), t, "new_${t.name.lowercase()}", options = listOf("A", "B", "C"), count = 3)
            cur = out
        }
        val added = FormEngine.widgets(cur).filter { it.field.startsWith("new_") }
        assertEquals(NewFormField.values().size - 1 + 3, added.size) // radio group = 3 widgets
        assertEquals(3, added.count { it.field == "new_radio_group" })
        assertTrue(FormEngine.check(cur).isEmpty())
        val filled = next()
        FormEngine.fill(cur, filled, mapOf("new_radio_group" to FieldChange.Radio("C"), "new_checkbox" to FieldChange.Check("Yes", true),
            "new_list" to FieldChange.Choice(listOf("B")), "new_multiline" to FieldChange.Text("a\nb")))
        val fw = FormEngine.widgets(filled)
        assertEquals(listOf(false, false, true), fw.filter { it.field == "new_radio_group" }.map { it.checked })
        assertTrue(fw.first { it.field == "new_checkbox" }.checked)
        assertEquals("B", fw.first { it.field == "new_list" }.value)
    }

    @Test fun uniqueNames() {
        assertEquals("a", FormEngine.uniqueName("a", setOf("b")))
        assertEquals("a_2", FormEngine.uniqueName("a", setOf("a")))
        assertEquals("a_3", FormEngine.uniqueName("a_2", setOf("a", "a_2")))
    }
}
