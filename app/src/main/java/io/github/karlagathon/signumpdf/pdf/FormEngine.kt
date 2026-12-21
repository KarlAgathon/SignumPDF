package io.github.karlagathon.signumpdf.pdf

import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSObject
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDColor
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceRGB
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceCharacteristicsDictionary
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDChoice
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDComboBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDListBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDNonTerminalField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDSignatureField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTerminalField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** What the user is looking at when a field is tapped (1.2.3, items 19, 20, 23). */
enum class WidgetKind { TEXT, CHECKBOX, RADIO, COMBO, LIST, SIGNATURE, PUSH, OTHER }

/** Which soft keyboard fits a text field; only from reliable metadata (format action) or a clear label. */
enum class FieldKeyboard { TEXT, EMAIL, PHONE, NUMBER, DATE }

/**
 * One widget (the visible box) of a real AcroForm field, in display space of its page. A field can have several
 * widgets (radio group, the same name on two pages); [widget] is its index in the field's /Kids order.
 */
data class FormWidget(
    val field: String,
    val widget: Int,
    val page: Int,
    val bounds: RectF2,
    val kind: WidgetKind,
    /** text value, selected export value(s) joined by '\n', or the field's /V state */
    val value: String,
    /** check box / radio button: the state this widget stands for (its "on" appearance name) */
    val onValue: String? = null,
    val checked: Boolean = false,
    val options: List<String> = emptyList(),
    val exportOptions: List<String> = emptyList(),
    val readOnly: Boolean = false,
    val required: Boolean = false,
    val multiline: Boolean = false,
    val maxLen: Int = -1,
    val comb: Boolean = false,
    val password: Boolean = false,
    val multiSelect: Boolean = false,
    val editableCombo: Boolean = false,
    val fontSize: Float = 0f,
    val keyboard: FieldKeyboard = FieldKeyboard.TEXT,
    /** /TU tool tip, else the partial name in words: what the field asks for */
    val label: String = "",
    val widgetCount: Int = 1,
    val hidden: Boolean = false,
    /** check box / radio: the value to set for this widget (export value from /Opt, else its state name) */
    val export: String? = null,
    /** radio group: export value of the selected button, if any */
    val groupValueExport: String? = null,
    /** 1.4.9: text field alignment (/Q): 0 left, 1 centre, 2 right */
    val align: Int = 0,
) {
    val fillable get() = !readOnly && !hidden && kind in setOf(WidgetKind.TEXT, WidgetKind.CHECKBOX, WidgetKind.RADIO, WidgetKind.COMBO, WidgetKind.LIST)
    val key get() = "$field#$widget"
}

/** A change of a field value; applied as the real /V (and /AS) with regenerated appearances. */
sealed interface FieldChange {
    data class Text(val value: String, val align: Int? = null) : FieldChange
    /** check box widget with [onValue] ticked or cleared */
    data class Check(val onValue: String, val checked: Boolean) : FieldChange
    /** radio group: the export state to select */
    data class Radio(val onValue: String) : FieldChange
    data class Choice(val values: List<String>) : FieldChange
}

/** Field properties that can be changed in Edit Form (structure); null = unchanged. */
data class FieldProps(
    val name: String? = null,
    val readOnly: Boolean? = null,
    val required: Boolean? = null,
    val multiline: Boolean? = null,
    val maxLen: Int? = null,
    val fontSize: Float? = null,
    val options: List<String>? = null,
)

enum class NewFormField { TEXT, MULTILINE, CHECKBOX, RADIO_GROUP, DROPDOWN, LIST, DATE, NUMBER }

/** A form structure problem found by [FormEngine.check]. */
data class FormProblem(val field: String, val what: String)

/**
 * Real AcroForm values and structure (1.2.3). Fill Form changes only values (/V, /AS, appearance streams);
 * Edit Form changes the structure (widgets, /Kids, /Fields, /Annots) and keeps names unique and radio groups whole.
 * Nothing is painted over the page; unsupported cases throw [UnsupportedEditException] before anything is saved.
 */
object FormEngine {
    private val TU = COSName.getPDFName("TU")
    private val MAX_LEN = COSName.getPDFName("MaxLen")
    private val OPT = COSName.getPDFName("Opt")
    private val KIDS = COSName.KIDS

    // ------------------------------------------------------------------ reading

    fun widgets(src: File, password: String? = null): List<FormWidget> = PdfEngine.withDoc(src, password) { d -> widgets(d) }

    fun widgets(d: PDDocument): List<FormWidget> {
        val form = d.documentCatalog.acroForm ?: return emptyList()
        val pageOf = HashMap<COSBase, Int>()
        d.pages.forEachIndexed { i, p ->
            runCatching { p.annotations }.getOrDefault(emptyList()).forEach { pageOf[it.cosObject] = i }
        }
        val out = ArrayList<FormWidget>()
        for (f in form.fieldTree) {
            if (f !is PDTerminalField) continue
            val ws = runCatching { f.widgets }.getOrDefault(emptyList())
            val group = ArrayList<FormWidget>()
            ws.forEachIndexed { wi, w ->
                val page = pageOf[w.cosObject] ?: w.page?.let { p -> d.pages.indexOf(p).takeIf { it >= 0 } } ?: return@forEachIndexed
                val r = w.rectangle ?: return@forEachIndexed
                val g = PdfEngine.geom(d.getPage(page))
                val a = g.toDisplay(r.lowerLeftX, r.lowerLeftY); val b = g.toDisplay(r.upperRightX, r.upperRightY)
                val box = RectF2(min(a[0], b[0]), min(a[1], b[1]), max(a[0], b[0]), max(a[1], b[1]))
                group += describe(f, w, wi, ws.size, page, box)
            }
            if (f is PDRadioButton) {
                // every button offers the whole group's choices (export values in kid order)
                val exports = group.mapNotNull { it.export }
                val selected = group.firstOrNull { it.checked }?.export
                out += group.map { it.copy(options = exports, groupValueExport = selected) }
            } else out += group
        }
        return out
    }

    private fun describe(f: PDTerminalField, w: PDAnnotationWidget, wi: Int, count: Int, page: Int, box: RectF2): FormWidget {
        val name = f.fullyQualifiedName ?: ""
        val label = (f.cosObject.getString(TU) ?: f.alternateFieldName)?.trim()?.takeIf { it.isNotEmpty() }
            ?: words(f.partialName ?: name)
        val hidden = w.isHidden || w.isNoView
        val base = FormWidget(name, wi, page, box, WidgetKind.OTHER, "", readOnly = f.isReadOnly, required = f.isRequired,
            label = label, widgetCount = count, hidden = hidden)
        return when (f) {
            is PDTextField -> base.copy(kind = WidgetKind.TEXT, value = runCatching { f.value ?: "" }.getOrDefault(""),
                multiline = f.isMultiline, maxLen = f.maxLen, comb = f.isComb, password = f.isPassword,
                fontSize = daSize(f.defaultAppearance), keyboard = keyboardFor(f, label),
                align = runCatching { f.q }.getOrDefault(0).coerceIn(0, 2))
            is PDCheckBox -> {
                val on = onState(w) ?: runCatching { f.onValue }.getOrNull() ?: "Yes"
                val v = runCatching { f.value }.getOrDefault("Off") ?: "Off"
                val ex = runCatching { f.exportValues }.getOrDefault(emptyList()).getOrNull(wi) ?: on
                base.copy(kind = WidgetKind.CHECKBOX, value = v, onValue = on, checked = v == on, export = ex)
            }
            is PDRadioButton -> {
                val on = onState(w) ?: "Off"
                val v = runCatching { f.value }.getOrDefault("Off") ?: "Off"
                val ex = runCatching { f.exportValues }.getOrDefault(emptyList()).getOrNull(wi) ?: on
                base.copy(kind = WidgetKind.RADIO, value = v, onValue = on, checked = v == on, export = ex)
            }
            is PDComboBox -> base.copy(kind = WidgetKind.COMBO, value = runCatching { f.value.joinToString("\n") }.getOrDefault(""),
                options = runCatching { f.optionsDisplayValues }.getOrDefault(emptyList()),
                exportOptions = runCatching { f.optionsExportValues }.getOrDefault(emptyList()),
                editableCombo = f.isEdit, fontSize = daSize(f.defaultAppearance))
            is PDListBox -> base.copy(kind = WidgetKind.LIST, value = runCatching { f.value.joinToString("\n") }.getOrDefault(""),
                options = runCatching { f.optionsDisplayValues }.getOrDefault(emptyList()),
                exportOptions = runCatching { f.optionsExportValues }.getOrDefault(emptyList()),
                multiSelect = f.isMultiSelect, fontSize = daSize(f.defaultAppearance))
            is PDSignatureField -> base.copy(kind = WidgetKind.SIGNATURE,
                value = if (f.cosObject.getDictionaryObject(COSName.V) != null) "signed" else "")
            else -> if (f.fieldType == "Btn") base.copy(kind = WidgetKind.PUSH) else base
        }
    }

    /** the widget's "on" appearance state name (anything in /AP /N other than /Off) */
    internal fun onState(w: PDAnnotationWidget): String? {
        val n = w.appearance?.normalAppearance ?: return null
        if (!n.isSubDictionary) return null
        return n.subDictionary.keys.map { it.name }.firstOrNull { it != "Off" }
    }

    internal fun words(name: String): String = name.substringAfterLast('.')
        .replace(Regex("([a-z])([A-Z])"), "$1 $2").replace('_', ' ').replace('-', ' ').trim()

    private fun daSize(da: String?): Float = Regex("([0-9.]+)\\s+Tf").find(da ?: "")?.groupValues?.get(1)?.toFloatOrNull() ?: 0f

    private fun keyboardFor(f: PDTextField, label: String): FieldKeyboard {
        val aa = f.cosObject.getCOSDictionary(COSName.AA)
        val js = listOf("F", "K").mapNotNull { aa?.getCOSDictionary(COSName.getPDFName(it))?.getString(COSName.getPDFName("JS")) }.joinToString(" ")
        return when {
            js.contains("AFNumber") || js.contains("AFPercent") -> FieldKeyboard.NUMBER
            js.contains("AFDate") -> FieldKeyboard.DATE
            else -> when (SmartFill.classify(label)) {
                SfType.EMAIL -> FieldKeyboard.EMAIL
                SfType.PHONE -> FieldKeyboard.PHONE
                SfType.BIRTH_DATE, SfType.DATE -> FieldKeyboard.DATE
                else -> FieldKeyboard.TEXT
            }
        }
    }

    /** Smart Fill order: page by page, top to bottom, then left to right (rows within a few points). */
    fun fillOrder(widgets: List<FormWidget>): List<FormWidget> = widgets
        .filter { it.fillable }
        .sortedWith(compareBy<FormWidget> { it.page }.thenBy { (it.bounds.top / 6f).toInt() }.thenBy { it.bounds.left })

    // ------------------------------------------------------------------ Fill Form (values)

    /** Applies value changes by field name; read-only and unknown fields are refused and nothing is written. */
    fun fill(src: File, out: File, changes: Map<String, FieldChange>, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val form = d.documentCatalog.acroForm ?: throw UnsupportedEditException("no form")
        for ((name, ch) in changes) {
            val f = form.getField(name) ?: throw UnsupportedEditException("no field $name")
            if (f.isReadOnly) throw UnsupportedEditException("read-only $name")
            apply(d, form, f, ch)
        }
        runCatching { FormData.recalculate(d) }
        form.needAppearances = false
        PdfEngine.saveVerified(d, out, password = password)
    }

    private fun apply(d: PDDocument, form: PDAcroForm, f: PDField, ch: FieldChange) {
        when (ch) {
            is FieldChange.Text -> {
                val t = f as? PDTextField ?: throw UnsupportedEditException("not a text field")
                val v = if (t.maxLen > 0 && ch.value.length > t.maxLen) throw UnsupportedEditException("max length") else ch.value
                // 1.4.9: alignment chosen while typing is the field's own /Q, so every PDF reader shows it the same
                ch.align?.let { q -> t.q = q.coerceIn(0, 2) }
                setText(d, form, t, v)
            }
            is FieldChange.Check -> {
                val c = f as? PDCheckBox ?: throw UnsupportedEditException("not a check box")
                if (ch.checked) c.setValue(ch.onValue) else c.unCheck()
            }
            is FieldChange.Radio -> {
                val r = f as? PDRadioButton ?: throw UnsupportedEditException("not a radio group")
                r.setValue(ch.onValue)
            }
            is FieldChange.Choice -> {
                val c = f as? PDChoice ?: throw UnsupportedEditException("not a choice field")
                val allowed = runCatching { c.optionsExportValues + c.optionsDisplayValues }.getOrDefault(emptyList())
                val editable = c is PDComboBox && c.isEdit
                if (!editable && ch.values.any { it !in allowed }) throw UnsupportedEditException("value not in list")
                // display values are mapped to export values where the field uses pairs
                val exp = runCatching { c.optionsExportValues }.getOrDefault(emptyList())
                val disp = runCatching { c.optionsDisplayValues }.getOrDefault(emptyList())
                val mapped = ch.values.map { v -> disp.indexOf(v).takeIf { it >= 0 && exp.size == disp.size }?.let { exp[it] } ?: v }
                choiceUnicode(d, form, c) { if (c is PDListBox && c.isMultiSelect) c.setValue(mapped) else c.setValue(mapped.firstOrNull() ?: "") }
            }
        }
    }

    /**
     * Sets a text field's value and appearance without losing a character (P0 Unicode, 1.2.4):
     * - the field's own font is used when it can draw every character;
     * - otherwise (č, ć, đ, Cyrillic, Arabic … or a font missing from the form resources) the embedded full
     *   Unicode font is used for this field, keeping the size; nothing is replaced, stripped or transliterated;
     * - right-to-left text (Arabic) is drawn shaped and in visual order while /V keeps the logical text.
     */
    /**
     * PDFBox keeps an existing appearance stream that has no "/Tx BMC … EMC" section and only appends the new text,
     * so the old value stayed visible under the new one (found with the owner's Unicode fixture). Such appearances
     * are dropped first; the new one is generated from the field's own settings (font, size, border, background).
     */
    internal fun freshAppearance(f: PDTerminalField) {
        for (w in f.widgets) {
            val ap = w.normalAppearanceStream ?: continue
            val content = runCatching { String(ap.contentStream.toByteArray(), Charsets.ISO_8859_1) }.getOrDefault("")
            if (!content.contains("/Tx BMC") && !content.contains("/Tx\nBMC")) w.appearance = null
        }
    }

    internal fun setText(d: PDDocument, form: PDAcroForm, t: PDTextField, v: String) {
        freshAppearance(t)
        val drawn = TextShaping.visualLines(v)
        fun put() {
            t.setValue(drawn)
            if (drawn != v) t.cosObject.setString(COSName.V, v)
        }
        val ownFontOk = runCatching { fieldFontCanShow(form, t, drawn) }.getOrDefault(false)
        if (ownFontOk) {
            try { put(); return } catch (_: Exception) { /* fall through to the Unicode font */ }
        }
        val fn = PdfTools.unicodeFormFont(d, form)
        val da = t.defaultAppearance ?: form.defaultAppearance ?: ""
        val size = Regex("([0-9.]+)\\s+Tf").find(da)?.groupValues?.get(1) ?: "0"
        val color = Regex("([0-9.]+\\s+){0,3}[0-9.]+\\s+(g|rg|k)\\b").find(da.replace(Regex("/\\S+\\s+[0-9.]+\\s+Tf"), ""))?.value ?: "0 g"
        t.defaultAppearance = "/${fn.name} $size Tf $color"
        put()
    }

    /** Runs [set] on a list / drop-down; if its font cannot draw an option (č, Cyrillic …) the embedded Unicode font is used. */
    internal fun choiceUnicode(d: PDDocument, form: PDAcroForm, c: PDChoice, set: () -> Unit) {
        freshAppearance(c)
        try { set(); return } catch (e: Exception) {
            if (e is UnsupportedEditException) throw e
        }
        val fn = PdfTools.unicodeFormFont(d, form)
        val da = c.defaultAppearance ?: form.defaultAppearance ?: ""
        val size = Regex("([0-9.]+)\\s+Tf").find(da)?.groupValues?.get(1) ?: "0"
        c.defaultAppearance = "/${fn.name} $size Tf 0 g"
        set()
    }

    /** true when the font named in the field's /DA exists in the form resources and has a glyph for every character */
    private fun fieldFontCanShow(form: PDAcroForm, t: PDTextField, text: String): Boolean {
        val da = t.defaultAppearance ?: form.defaultAppearance ?: return false
        val name = Regex("/(\\S+)\\s+[0-9.]+\\s+Tf").find(da)?.groupValues?.get(1) ?: return false
        val font = form.defaultResources?.getFont(COSName.getPDFName(name)) ?: return false
        // a font that is not embedded is drawn by every viewer with its own substitute: only safe for plain ASCII
        if (!font.isEmbedded && text.any { it.code > 126 }) return false
        for (line in text.split('\n')) {
            if (line.isEmpty()) continue
            val bytes = font.encode(line)
            val ins = java.io.ByteArrayInputStream(bytes)
            while (ins.available() > 0) {
                val code = font.readCode(ins)
                if (font is com.tom_roush.pdfbox.pdmodel.font.PDVectorFont && !font.hasGlyph(code)) return false
            }
        }
        return true
    }

    // ------------------------------------------------------------------ Edit Form (structure)

    private fun widgetOf(form: PDAcroForm, name: String, index: Int): Pair<PDTerminalField, PDAnnotationWidget> {
        val f = form.getField(name) as? PDTerminalField ?: throw UnsupportedEditException("no field $name")
        val w = f.widgets.getOrNull(index) ?: throw UnsupportedEditException("no widget $index")
        return f to w
    }

    private fun pageOfWidget(d: PDDocument, w: PDAnnotationWidget): PDPage =
        d.pages.firstOrNull { p -> p.annotations.any { it.cosObject === w.cosObject } } ?: w.page ?: throw UnsupportedEditException("widget without page")

    /** display-space rectangle → PDF rectangle of [page] */
    private fun userRect(page: PDPage, r: RectF2): PDRectangle {
        val g = PdfEngine.geom(page)
        val a = g.toUser(r.left, r.top); val b = g.toUser(r.right, r.bottom)
        return PDRectangle(min(a[0], b[0]), min(a[1], b[1]), abs(b[0] - a[0]), abs(b[1] - a[1]))
    }

    /** Clamps a display rectangle into the visible page (CropBox, rotation applied); never resizes it unless it cannot fit. */
    fun clampToPage(r: RectF2, g: PageGeom, minSize: Float = 6f): RectF2 {
        val w = r.width.coerceIn(minSize, g.width); val h = r.height.coerceIn(minSize, g.height)
        val l = r.left.coerceIn(0f, g.width - w); val t = r.top.coerceIn(0f, g.height - h)
        return RectF2(l, t, l + w, t + h)
    }

    /** Moves / resizes one widget; text and choice appearances are regenerated for the new size. */
    fun moveWidget(src: File, out: File, name: String, index: Int, to: RectF2, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val form = d.documentCatalog.acroForm ?: throw UnsupportedEditException("no form")
        val (f, w) = widgetOf(form, name, index)
        if (f is PDSignatureField && f.cosObject.getDictionaryObject(COSName.V) != null) throw UnsupportedEditException("signed field")
        val page = pageOfWidget(d, w)
        val box = clampToPage(to, PdfEngine.geom(page))
        w.rectangle = userRect(page, box)
        refreshAppearance(d, form, f)
        PdfEngine.saveVerified(d, out, password = password)
    }

    private fun refreshAppearance(d: PDDocument, form: PDAcroForm, f: PDTerminalField) {
        when (f) {
            is PDTextField -> runCatching { setText(d, form, f, f.value ?: "") }
            is PDChoice -> runCatching { if (f.value.isNotEmpty()) choiceUnicode(d, form, f) { f.setValue(f.value) } }
            else -> Unit // check boxes / radio buttons: their appearance BBox is scaled onto the new /Rect by every viewer
        }
    }

    private fun allNames(form: PDAcroForm): Set<String> = form.fieldTree.mapNotNull { it.fullyQualifiedName }.toSet()

    /** "name", "name_2", "name_3" … the first that is not used anywhere in the form */
    internal fun uniqueName(base: String, taken: Set<String>): String {
        val stem = base.replace(Regex("_\\d+$"), "")
        if (stem !in taken) return stem
        var i = 2
        while ("${stem}_$i" in taken) i++
        return "${stem}_$i"
    }

    /** A new widget dictionary with the same look; appearance streams are shared, not copied. */
    private fun cloneWidgetDict(src: COSDictionary, renameOn: Pair<String, String>? = null): COSDictionary {
        val c = COSDictionary()
        for ((k, v) in src.entrySet()) {
            if (k == COSName.PARENT || k == COSName.P || k == COSName.T || k == COSName.V || k == COSName.AS ||
                k == COSName.RECT || k == COSName.AP || k == KIDS || k == COSName.getPDFName("StructParent")) continue
            c.setItem(k, v)
        }
        val ap = src.getCOSDictionary(COSName.AP)
        if (ap != null) {
            val apc = COSDictionary()
            for ((k, v) in ap.entrySet()) {
                val sub = (if (v is COSObject) v.`object` else v) as? COSDictionary
                if (sub != null && renameOn != null && sub !is com.tom_roush.pdfbox.cos.COSStream) {
                    val s2 = COSDictionary()
                    for ((sk, sv) in sub.entrySet()) s2.setItem(if (sk.name == renameOn.first) COSName.getPDFName(renameOn.second) else sk, sv)
                    apc.setItem(k, s2)
                } else apc.setItem(k, v)
            }
            c.setItem(COSName.AP, apc)
        }
        c.setItem(COSName.TYPE, COSName.ANNOT)
        c.setItem(COSName.SUBTYPE, COSName.WIDGET)
        return c
    }

    /**
     * Duplicates a widget [dx]/[dy] points away (display space). A radio button becomes another option of the same
     * group (unique export value); every other field becomes a new field with a unique name and an empty value.
     * Returns the new field name.
     */
    fun duplicate(src: File, out: File, name: String, index: Int, dx: Float, dy: Float, password: String? = null): String =
        PdfEngine.withDoc(src, password) { d ->
            val form = d.documentCatalog.acroForm ?: throw UnsupportedEditException("no form")
            val (f, w) = widgetOf(form, name, index)
            if (f is PDSignatureField) throw UnsupportedEditException("signature field")
            val page = pageOfWidget(d, w)
            val g = PdfEngine.geom(page)
            val r = w.rectangle
            val a = g.toDisplay(r.lowerLeftX, r.lowerLeftY); val b = g.toDisplay(r.upperRightX, r.upperRightY)
            val box0 = RectF2(min(a[0], b[0]), min(a[1], b[1]), max(a[0], b[0]), max(a[1], b[1]))
            val box = clampToPage(RectF2(box0.left + dx, box0.top + dy, box0.right + dx, box0.bottom + dy), g)
            val result: String
            if (f is PDRadioButton) {
                val on = onState(w) ?: throw UnsupportedEditException("radio without state")
                val used = f.widgets.mapNotNull { onState(it) }.toSet()
                val newOn = uniqueName(on, used)
                val wd = cloneWidgetDict(w.cosObject, on to newOn)
                wd.setItem(COSName.PARENT, f.cosObject)
                wd.setItem(COSName.P, page.cosObject)
                wd.setItem(COSName.AS, COSName.Off)
                val nw = PDAnnotationWidget(wd)
                nw.rectangle = userRect(page, box)
                val kids = f.cosObject.getCOSArray(KIDS) ?: COSArray().also { f.cosObject.setItem(KIDS, it) }
                kids.add(wd)
                // /Opt (export values by kid position) stays consistent when present
                (f.cosObject.getDictionaryObject(OPT) as? COSArray)?.add(COSString(newOn))
                page.annotations = ArrayList(page.annotations + nw)
                result = name
            } else {
                val newName = uniqueName(f.partialName ?: name, allNames(form))
                val nf: PDTerminalField = when (f) {
                    is PDTextField -> PDTextField(form)
                    is PDCheckBox -> PDCheckBox(form)
                    is PDComboBox -> PDComboBox(form)
                    is PDListBox -> PDListBox(form)
                    else -> throw UnsupportedEditException("cannot duplicate this field")
                }
                val fd = nf.cosObject
                // field-level entries (flags, DA, options, actions …) without value and without the old widget
                for ((k, v) in f.cosObject.entrySet()) {
                    if (k == COSName.PARENT || k == COSName.T || k == COSName.V || k == KIDS || k == COSName.AS ||
                        k == COSName.RECT || k == COSName.AP || k == COSName.P || k == COSName.SUBTYPE || k == COSName.TYPE ||
                        k == COSName.F || k == COSName.getPDFName("MK") || k == COSName.getPDFName("StructParent")) continue
                    fd.setItem(k, v)
                }
                // inherited /Ff and /DA from a parent are made explicit so the copy keeps its behaviour
                fd.setInt(COSName.FF, f.fieldFlags)
                (f as? PDTextField)?.defaultAppearance?.let { fd.setString(COSName.DA, it) }
                (f as? PDChoice)?.defaultAppearance?.let { fd.setString(COSName.DA, it) }
                fd.setString(COSName.T, newName)
                val wd = cloneWidgetDict(w.cosObject)
                wd.setItem(COSName.P, page.cosObject)
                // merged field + widget dictionary (one widget): the common, compatible layout
                for ((k, v) in wd.entrySet()) fd.setItem(k, v)
                if (nf is PDCheckBox) { fd.setItem(COSName.AS, COSName.Off); fd.setItem(COSName.V, COSName.Off) }
                val nw = nf.widgets.first()
                nw.rectangle = userRect(page, box)
                form.fields = form.fields + nf
                page.annotations = ArrayList(page.annotations + nw)
                refreshAppearance(d, form, nf)
                result = newName
            }
            PdfEngine.saveVerified(d, out, password = password)
            result
        }

    /**
     * Removes one widget. The last widget removes the whole field (no orphan field is left); a radio button removes
     * only that option and keeps the group. Graphics drawn in the page content (a printed frame) are not touched.
     */
    fun removeWidget(src: File, out: File, name: String, index: Int, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val form = d.documentCatalog.acroForm ?: throw UnsupportedEditException("no form")
        val (f, w) = widgetOf(form, name, index)
        if (f is PDSignatureField && f.cosObject.getDictionaryObject(COSName.V) != null) throw UnsupportedEditException("signed field")
        d.pages.forEach { p ->
            val a = p.annotations
            val keep = a.filter { it.cosObject !== w.cosObject }
            if (keep.size != a.size) p.annotations = ArrayList(keep)
        }
        val widgets = f.widgets
        if (widgets.size <= 1 || w.cosObject === f.cosObject) {
            removeField(form, f)
        } else {
            val kids = f.cosObject.getCOSArray(KIDS)
            val pos = (0 until (kids?.size() ?: 0)).firstOrNull { i -> (kids!!.getObject(i) as? COSDictionary) === w.cosObject }
            if (pos != null) {
                kids!!.remove(pos)
                (f.cosObject.getDictionaryObject(OPT) as? COSArray)?.let { opt -> if (pos < opt.size()) opt.remove(pos) }
            }
            if (f is PDRadioButton || f is PDCheckBox) {
                val removedOn = onState(w)
                val v = f.cosObject.getDictionaryObject(COSName.V)
                if (removedOn != null && (v as? COSName)?.name == removedOn) {
                    f.cosObject.setItem(COSName.V, COSName.Off)
                    f.widgets.forEach { it.cosObject.setItem(COSName.AS, COSName.Off) }
                }
            }
        }
        PdfEngine.saveVerified(d, out, password = password)
    }

    private fun removeField(form: PDAcroForm, f: PDField) {
        val parent = f.parent
        if (parent == null) form.fields = form.fields.filter { it.cosObject !== f.cosObject }
        else {
            parent.children = parent.children.filter { it.cosObject !== f.cosObject }
            // an empty parent node would be an orphan: remove it as well
            if (parent.children.isEmpty()) removeField(form, parent)
        }
    }

    /** Changes field properties; a new name must be unique and a simple name (no '.'). */
    fun setProps(src: File, out: File, name: String, p: FieldProps, password: String? = null): String = PdfEngine.withDoc(src, password) { d ->
        val form = d.documentCatalog.acroForm ?: throw UnsupportedEditException("no form")
        val f = form.getField(name) as? PDTerminalField ?: throw UnsupportedEditException("no field $name")
        if (f is PDSignatureField && f.cosObject.getDictionaryObject(COSName.V) != null) throw UnsupportedEditException("signed field")
        p.readOnly?.let { f.isReadOnly = it }
        p.required?.let { f.isRequired = it }
        if (f is PDTextField) {
            p.multiline?.let { f.isMultiline = it }
            p.maxLen?.let { m ->
                if (m <= 0) f.cosObject.removeItem(MAX_LEN) else {
                    if ((f.value ?: "").length > m) throw UnsupportedEditException("value longer than max length")
                    f.maxLen = m
                }
            }
        }
        p.fontSize?.let { size ->
            val da = (f as? PDTextField)?.defaultAppearance ?: (f as? PDChoice)?.defaultAppearance ?: form.defaultAppearance ?: "/Helv 0 Tf 0 g"
            val nd = if (Regex("[0-9.]+\\s+Tf").containsMatchIn(da)) da.replace(Regex("[0-9.]+(\\s+Tf)"), "${size}$1") else "$da ${size} Tf"
            when (f) { is PDTextField -> f.defaultAppearance = nd; is PDChoice -> f.defaultAppearance = nd; else -> Unit }
        }
        if (f is PDChoice && p.options != null) {
            val opts = p.options.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (opts.isEmpty()) throw UnsupportedEditException("no options")
            val keep = runCatching { f.value }.getOrDefault(emptyList()).filter { it in opts }
            f.setOptions(opts)
            runCatching { if (keep.isEmpty()) f.cosObject.removeItem(COSName.V) else f.setValue(keep) }
        }
        var result = name
        p.name?.trim()?.let { nn ->
            if (nn.isEmpty() || nn.contains('.')) throw UnsupportedEditException("invalid name")
            val full = (f.parent?.fullyQualifiedName?.let { "$it." } ?: "") + nn
            if (full != name) {
                if (full in allNames(form)) throw UnsupportedEditException("name exists")
                f.partialName = nn
                result = full
            }
        }
        refreshAppearance(d, form, f)
        PdfEngine.saveVerified(d, out, password = password)
        result
    }

    /** Adds a new field; a radio group gets [count] buttons side by side in [rect]. Returns the new name. */
    fun add(src: File, out: File, pageIndex: Int, rect: RectF2, type: NewFormField, base: String,
            options: List<String> = emptyList(), count: Int = 2, password: String? = null): String = PdfEngine.withDoc(src, password) { d ->
        val cat = d.documentCatalog
        val form = cat.acroForm ?: PDAcroForm(d).also { cat.acroForm = it }
        val name = uniqueName(base, allNames(form))
        val page = d.getPage(pageIndex)
        val g = PdfEngine.geom(page)
        val box = clampToPage(rect, g)
        val fontName = PdfTools.unicodeFormFont(d, form)
        if (form.defaultAppearance.isNullOrEmpty()) form.defaultAppearance = "/${fontName.name} 0 Tf 0 g"
        val mk = { PDAppearanceCharacteristicsDictionary(COSDictionary()).apply {
            borderColour = PDColor(floatArrayOf(0.2f, 0.2f, 0.2f), PDDeviceRGB.INSTANCE)
            if (g.rotation != 0) rotation = g.rotation
        } }
        when (type) {
            NewFormField.RADIO_GROUP -> {
                val n = count.coerceIn(2, 8)
                val f = PDRadioButton(form)
                f.partialName = name
                val size = min(box.height, box.width / (n * 2 - 1)).coerceAtLeast(8f)
                val kids = ArrayList<PDAnnotationWidget>()
                for (i in 0 until n) {
                    val on = options.getOrNull(i)?.takeIf { it.isNotBlank() }?.replace(' ', '_') ?: "Option${i + 1}"
                    val w = PDAnnotationWidget()
                    val l = box.left + i * size * 2
                    w.rectangle = userRect(page, RectF2(l, box.top, l + size, box.top + size))
                    w.page = page; w.isPrinted = true; w.appearanceCharacteristics = mk()
                    w.appearance = toggleAppearance(d, size, on, radio = true)
                    w.cosObject.setItem(COSName.AS, COSName.Off)
                    w.cosObject.setItem(COSName.PARENT, f.cosObject)
                    kids += w
                }
                f.widgets = kids
                f.cosObject.setItem(COSName.V, COSName.Off)
                form.fields = form.fields + f
                page.annotations = ArrayList(page.annotations + kids)
            }
            else -> {
                val field: PDTerminalField = when (type) {
                    NewFormField.TEXT, NewFormField.DATE, NewFormField.NUMBER, NewFormField.MULTILINE -> PDTextField(form).also {
                        it.defaultAppearance = "/${fontName.name} ${if (type == NewFormField.MULTILINE) 10 else 11} Tf 0 g"
                        if (type == NewFormField.MULTILINE) it.isMultiline = true
                    }
                    NewFormField.CHECKBOX -> PDCheckBox(form)
                    NewFormField.DROPDOWN -> PDComboBox(form).also { it.defaultAppearance = "/${fontName.name} 11 Tf 0 g"; it.setOptions(options.ifEmpty { listOf("—") }) }
                    NewFormField.LIST -> PDListBox(form).also { it.defaultAppearance = "/${fontName.name} 10 Tf 0 g"; it.setOptions(options.ifEmpty { listOf("—") }) }
                    NewFormField.RADIO_GROUP -> error("handled above")
                }
                field.partialName = name
                val w = field.widgets.first()
                w.rectangle = userRect(page, box)
                w.page = page; w.isPrinted = true; w.appearanceCharacteristics = mk()
                if (type == NewFormField.CHECKBOX) {
                    w.appearance = toggleAppearance(d, min(box.width, box.height), "Yes", radio = false)
                    w.cosObject.setItem(COSName.AS, COSName.Off)
                    field.cosObject.setItem(COSName.V, COSName.Off)
                }
                fun js(code: String) = COSDictionary().apply { setItem(COSName.S, COSName.getPDFName("JavaScript")); setString(COSName.getPDFName("JS"), code) }
                if (type == NewFormField.DATE) field.cosObject.setItem(COSName.AA, COSDictionary().apply {
                    setItem(COSName.getPDFName("F"), js("AFDate_FormatEx(\"dd.mm.yyyy\");")); setItem(COSName.getPDFName("K"), js("AFDate_KeystrokeEx(\"dd.mm.yyyy\");"))
                })
                if (type == NewFormField.NUMBER) field.cosObject.setItem(COSName.AA, COSDictionary().apply {
                    setItem(COSName.getPDFName("F"), js("AFNumber_Format(2, 2, 0, 0, \"\", true);")); setItem(COSName.getPDFName("K"), js("AFNumber_Keystroke(2, 2, 0, 0, \"\", true);"))
                })
                page.annotations = ArrayList(page.annotations + w)
                form.fields = form.fields + field
                when (field) {
                    is PDTextField -> runCatching { field.setValue("") }
                    is PDComboBox -> runCatching { field.setValue(options.firstOrNull() ?: "—") }
                    is PDListBox -> runCatching { field.setValue(emptyList<String>()) }
                    else -> Unit
                }
            }
        }
        PdfEngine.saveVerified(d, out, password = password)
        name
    }

    private fun toggleAppearance(d: PDDocument, size: Float, on: String, radio: Boolean): PDAppearanceDictionary {
        fun ap(checked: Boolean) = PDAppearanceStream(d).also { st ->
            st.bBox = PDRectangle(size, size); st.resources = PDResources()
            PDPageContentStream(d, st).use { cs ->
                cs.setStrokingColor(0.2f, 0.2f, 0.2f); cs.setLineWidth(1f)
                if (radio) {
                    circle(cs, size / 2, size / 2, size / 2 - 0.5f); cs.stroke()
                    if (checked) { cs.setNonStrokingColor(0f, 0f, 0f); circle(cs, size / 2, size / 2, size / 4); cs.fill() }
                } else {
                    cs.addRect(0.5f, 0.5f, size - 1f, size - 1f); cs.stroke()
                    if (checked) { cs.setLineWidth(max(1.2f, size / 10f)); cs.moveTo(size * 0.2f, size * 0.5f); cs.lineTo(size * 0.42f, size * 0.22f); cs.lineTo(size * 0.8f, size * 0.8f); cs.stroke() }
                }
            }
        }
        val normal = COSDictionary()
        normal.setItem(COSName.getPDFName(on), ap(true).cosObject)
        normal.setItem(COSName.Off, ap(false).cosObject)
        return PDAppearanceDictionary().also { it.cosObject.setItem(COSName.N, normal) }
    }

    private fun circle(cs: PDPageContentStream, cx: Float, cy: Float, r: Float) {
        val k = 0.5523f * r
        cs.moveTo(cx + r, cy)
        cs.curveTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r)
        cs.curveTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy)
        cs.curveTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r)
        cs.curveTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy)
        cs.closePath()
    }

    // ------------------------------------------------------------------ integrity

    /**
     * Structure check after an edit: unique names, every terminal field has a widget on a page, every widget on a
     * page belongs to a field in /Fields, radio groups have at most one selected state.
     */
    fun check(src: File, password: String? = null): List<FormProblem> = PdfEngine.withDoc(src, password) { d ->
        val form = d.documentCatalog.acroForm ?: return@withDoc emptyList()
        val problems = ArrayList<FormProblem>()
        val names = form.fieldTree.mapNotNull { if (it is PDTerminalField) it.fullyQualifiedName else null }
        names.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { problems += FormProblem(it, "duplicate name") }
        val onPages = HashSet<COSBase>()
        d.pages.forEach { p -> p.annotations.forEach { if (it is PDAnnotationWidget) onPages += it.cosObject } }
        val inFields = HashSet<COSBase>()
        for (f in form.fieldTree) {
            if (f is PDNonTerminalField && f.children.isEmpty()) problems += FormProblem(f.fullyQualifiedName ?: "", "empty parent")
            if (f !is PDTerminalField) continue
            val ws = f.widgets
            if (ws.isEmpty()) problems += FormProblem(f.fullyQualifiedName ?: "", "no widget")
            ws.forEach { w -> inFields += w.cosObject; if (w.cosObject !in onPages) problems += FormProblem(f.fullyQualifiedName ?: "", "widget not on a page") }
            if (f is PDRadioButton) {
                val on = ws.count { (it.cosObject.getDictionaryObject(COSName.AS) as? COSName)?.name.let { s -> s != null && s != "Off" } }
                if (on > 1) problems += FormProblem(f.fullyQualifiedName ?: "", "more than one radio selected")
            }
        }
        (onPages - inFields).forEach { _ -> problems += FormProblem("", "orphan widget") }
        problems
    }
}
