package io.github.karlagathon.signumpdf.pdf

import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Form data import / export (FDF, XFDF, XML), simple dynamic fields (Acrobat AFSimple_Calculate sums and
 * number formats) and XFA data export. Everything runs locally.
 */
object FormData {

    // ------------------------------------------------------------------ export

    fun values(pdf: File): Map<String, String> = PdfTools.readFields(pdf).filter { it.type != FieldType.SIGNATURE }.associate { it.name to it.value }

    fun export(pdf: File, out: File, kind: String, docName: String) {
        when (kind) {
            "fdf" -> out.writeBytes(toFdf(values(pdf), docName))
            "xml" -> {
                val xfa = PdfEngine.withDoc(pdf) { d -> xfaData(d) }
                out.writeText(xfa ?: toXml(values(pdf)), Charsets.UTF_8)
            }
            else -> out.writeText(toXfdf(values(pdf), docName), Charsets.UTF_8)
        }
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    fun toXfdf(values: Map<String, String>, docName: String): String {
        // nested tree by dotted names, as Acrobat writes it
        class Node(val name: String) { val kids = LinkedHashMap<String, Node>(); var value: String? = null }
        val root = Node("")
        values.forEach { (full, v) ->
            var n = root
            full.split('.').forEach { part -> n = n.kids.getOrPut(part) { Node(part) } }
            n.value = v
        }
        val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<xfdf xmlns=\"http://ns.adobe.com/xfdf/\" xml:space=\"preserve\">\n<f href=\"${esc(docName)}\"/>\n<fields>\n")
        fun w(n: Node, ind: String) {
            sb.append("$ind<field name=\"${esc(n.name)}\">")
            if (n.value != null) sb.append("<value>").append(esc(n.value!!)).append("</value>")
            if (n.kids.isNotEmpty()) { sb.append('\n'); n.kids.values.forEach { w(it, "$ind  ") }; sb.append(ind) }
            sb.append("</field>\n")
        }
        root.kids.values.forEach { w(it, "") }
        sb.append("</fields>\n</xfdf>\n")
        return sb.toString()
    }

    fun toXml(values: Map<String, String>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<fields>\n")
        values.forEach { (k, v) -> append("  <field name=\"${esc(k)}\">${esc(v)}</field>\n") }
        append("</fields>\n")
    }

    private fun pdfString(s: String): String =
        if (s.all { it.code in 32..126 }) "(" + s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)") + ")"
        else "<FEFF" + s.toByteArray(Charsets.UTF_16BE).joinToString("") { "%02X".format(it) } + ">"

    fun toFdf(values: Map<String, String>, docName: String): ByteArray {
        val fields = values.entries.joinToString("\n") { (k, v) ->
            val vv = if (v == "Off" || v == "Yes" || v == "On") "/$v" else pdfString(v)
            "<< /T ${pdfString(k)} /V $vv >>"
        }
        val body = "%FDF-1.2\n%âãÏÓ\n1 0 obj\n<< /FDF << /F ${pdfString(docName)} /Fields [\n$fields\n] >> >>\nendobj\ntrailer\n<< /Root 1 0 R >>\n%%EOF\n"
        return body.toByteArray(Charsets.ISO_8859_1)
    }

    /** XFA form data (datasets packet), if the document has an XFA form */
    private fun xfaData(d: PDDocument): String? {
        val xfa = (d.documentCatalog.cosObject.getDictionaryObject(COSName.ACRO_FORM) as? COSDictionary)?.getDictionaryObject(COSName.getPDFName("XFA")) ?: return null
        val bytes = when (xfa) {
            is COSStream -> xfa.createInputStream().use { it.readBytes() }
            is COSArray -> {
                var found: ByteArray? = null
                var i = 0
                while (i + 1 < xfa.size()) {
                    val n = (xfa.getObject(i) as? COSString)?.string
                    if (n == "datasets") found = (xfa.getObject(i + 1) as? COSStream)?.createInputStream()?.use { it.readBytes() }
                    i += 2
                }
                found
            }
            else -> null
        } ?: return null
        val s = String(bytes, Charsets.UTF_8)
        return if (s.trimStart().startsWith("<?xml")) s else "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n$s"
    }

    // ------------------------------------------------------------------ import

    /** Field name → value from FDF, XFDF, simple XML or XFA data XML. */
    fun parse(bytes: ByteArray): Map<String, String> {
        val head = String(bytes, 0, minOf(bytes.size, 64), Charsets.ISO_8859_1)
        return if (head.startsWith("%FDF")) parseFdf(bytes) else parseXml(bytes)
    }

    private fun parseXml(bytes: ByteArray): Map<String, String> {
        val f = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            // no external entities / DTDs (XXE)
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            isExpandEntityReferences = false
        }
        val doc = f.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
        val root = doc.documentElement
        val out = LinkedHashMap<String, String>()
        fun elems(n: Node) = (0 until n.childNodes.length).map { n.childNodes.item(it) }.filterIsInstance<Element>()
        if (root.localName == "xfdf" || root.nodeName == "xfdf") {
            fun walk(e: Element, prefix: String) {
                val name = e.getAttribute("name"); val full = if (prefix.isEmpty()) name else "$prefix.$name"
                elems(e).forEach { k ->
                    when (k.localName ?: k.nodeName) {
                        "value" -> out[full] = k.textContent
                        "value-richtext" -> out.putIfAbsent(full, k.textContent.trim())
                        "field" -> walk(k, full)
                    }
                }
            }
            elems(root).filter { (it.localName ?: it.nodeName) == "fields" }.forEach { fs -> elems(fs).forEach { walk(it, "") } }
            return out
        }
        val simple = elems(root).filter { (it.localName ?: it.nodeName) == "field" && it.hasAttribute("name") }
        if (simple.isNotEmpty()) { simple.forEach { out[it.getAttribute("name")] = it.textContent }; return out }
        // XFA data: leaf elements; key = element path, matched by last part on import
        fun leaves(e: Element, path: String) {
            val kids = elems(e)
            val p = if (path.isEmpty()) (e.localName ?: e.nodeName) else path + "." + (e.localName ?: e.nodeName)
            if (kids.isEmpty()) out[p] = e.textContent.trim() else kids.forEach { leaves(it, p) }
        }
        leaves(root, "")
        return out
    }

    /** Matches imported names to the form: exact name first, then the same last part (XFA paths, renamed parents). */
    fun match(imported: Map<String, String>, fieldNames: List<String>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        imported.forEach { (k, v) ->
            val exact = fieldNames.firstOrNull { it == k }
            val target = exact ?: fieldNames.firstOrNull { it.substringAfterLast('.').substringBefore('[') == k.substringAfterLast('.').substringBefore('[') }
            if (target != null && target !in out) out[target] = v
        }
        return out
    }

    private class Lex(val b: ByteArray) {
        var i = 0
        fun ws() { while (i < b.size) { val c = b[i].toInt().toChar(); if (c == '%') { while (i < b.size && b[i].toInt() != 10 && b[i].toInt() != 13) i++ } else if (c.isWhitespace() || c == '\u0000') i++ else break } }
        fun obj(): Any? {
            ws(); if (i >= b.size) return null
            val c = b[i].toInt().toChar()
            return when {
                c == '<' && i + 1 < b.size && b[i + 1].toInt().toChar() == '<' -> { i += 2; val m = LinkedHashMap<String, Any?>(); while (true) { ws(); if (i + 1 < b.size && b[i].toInt().toChar() == '>' && b[i + 1].toInt().toChar() == '>') { i += 2; break }; val k = obj() as? Name ?: break; m[k.n] = obj() }; m }
                c == '[' -> { i++; val l = ArrayList<Any?>(); while (true) { ws(); if (i >= b.size) break; if (b[i].toInt().toChar() == ']') { i++; break }; l += obj() }; l }
                c == '(' -> lit()
                c == '<' -> { i++; val sb = StringBuilder(); while (i < b.size && b[i].toInt().toChar() != '>') { val ch = b[i].toInt().toChar(); if (!ch.isWhitespace()) sb.append(ch); i++ }; i++; dec(sb.chunked(2).map { it.padEnd(2, '0').toInt(16).toByte() }.toByteArray()) }
                c == '/' -> { i++; val s = i; while (i < b.size && b[i].toInt().toChar().let { !it.isWhitespace() && it !in "/[]<>()" }) i++; Name(String(b, s, i - s, Charsets.ISO_8859_1).replace(Regex("#([0-9A-Fa-f]{2})")) { it.groupValues[1].toInt(16).toChar().toString() }) }
                else -> { val s = i; while (i < b.size && b[i].toInt().toChar().let { !it.isWhitespace() && it !in "/[]<>()" }) i++; if (s == i) { i++; null } else String(b, s, i - s, Charsets.ISO_8859_1) }
            }
        }
        private fun lit(): String {
            i++; var depth = 1; val o = java.io.ByteArrayOutputStream()
            while (i < b.size) {
                val c = b[i].toInt() and 255; i++
                when (c) {
                    '\\'.code -> { if (i >= b.size) break; val e = b[i].toInt() and 255; i++
                        when (e) { 'n'.code -> o.write(10); 'r'.code -> o.write(13); 't'.code -> o.write(9); 'b'.code -> o.write(8); 'f'.code -> o.write(12); 10, 13 -> Unit
                            in '0'.code..'7'.code -> { var v = e - 48; repeat(2) { if (i < b.size && (b[i].toInt() and 255) in 48..55) { v = v * 8 + (b[i].toInt() and 255) - 48; i++ } }; o.write(v) }
                            else -> o.write(e) } }
                    '('.code -> { depth++; o.write(c) }
                    ')'.code -> { depth--; if (depth == 0) return dec(o.toByteArray()); o.write(c) }
                    else -> o.write(c)
                }
            }
            return dec(o.toByteArray())
        }
        private fun dec(x: ByteArray): String =
            if (x.size >= 2 && (x[0].toInt() and 255) == 0xFE && (x[1].toInt() and 255) == 0xFF) String(x, 2, x.size - 2, Charsets.UTF_16BE)
            else if (x.size >= 3 && (x[0].toInt() and 255) == 0xEF && (x[1].toInt() and 255) == 0xBB) String(x, 3, x.size - 3, Charsets.UTF_8)
            else String(x, Charsets.ISO_8859_1)
    }
    private class Name(val n: String)

    private fun parseFdf(bytes: ByteArray): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        val lx = Lex(bytes)
        // find the "/FDF" dictionary: scan objects until one contains it
        val fieldsLists = ArrayList<List<Any?>>()
        while (lx.i < bytes.size) {
            val o = lx.obj()
            if (o is Map<*, *>) ((o["FDF"] as? Map<*, *>)?.get("Fields") as? List<*>)?.let { fieldsLists += it.toList() }
        }
        fun walk(f: Any?, prefix: String) {
            val m = f as? Map<*, *> ?: return
            val t = m["T"] as? String
            val full = when { t == null -> prefix; prefix.isEmpty() -> t; else -> "$prefix.$t" }
            when (val v = m["V"]) {
                is String -> out[full] = v
                is Name -> out[full] = v.n
                is List<*> -> out[full] = v.joinToString(", ") { (it as? String) ?: (it as? Name)?.n ?: "" }
            }
            (m["Kids"] as? List<*>)?.forEach { walk(it, full) }
        }
        fieldsLists.forEach { l -> l.forEach { walk(it, "") } }
        return out
    }

    // ------------------------------------------------------------------ dynamic fields

    private val CALC = Regex("""AFSimple_Calculate\s*\(\s*"(SUM|PRD|AVG|MIN|MAX)"\s*,\s*(?:new\s+Array\s*\(([^)]*)\)|"([^"]*)")\s*\)""")
    private val NUMFMT = Regex("""AFNumber_Format\s*\(\s*(\d+)\s*,\s*(\d+)""")

    private fun js(f: PDField, key: String): String? {
        val aa = f.cosObject.getDictionaryObject(COSName.AA) as? COSDictionary
            ?: f.widgets.firstOrNull()?.cosObject?.getDictionaryObject(COSName.AA) as? COSDictionary ?: return null
        val a = aa.getDictionaryObject(COSName.getPDFName(key)) as? COSDictionary ?: return null
        return when (val j = a.getDictionaryObject(COSName.getPDFName("JS"))) { is COSString -> j.string; is COSStream -> j.createInputStream().use { String(it.readBytes()) }; else -> null }
    }

    fun parseNumber(s: String): Double? {
        val t = s.trim().replace(Regex("[^0-9,.\\-]"), "")
        if (t.isEmpty() || t == "-") return null
        val lastC = t.lastIndexOf(','); val lastD = t.lastIndexOf('.')
        val norm = when {
            lastC > lastD -> t.replace(".", "").replace(',', '.')     // 1.234,56
            lastD > lastC -> t.replace(",", "")                       // 1,234.56
            else -> t
        }
        return norm.toDoubleOrNull()
    }

    fun formatNumber(v: Double, decimals: Int, sepStyle: Int): String {
        val s = String.format(Locale.US, "%,.${decimals}f", v)   // 1,234.56
        return when (sepStyle) {
            1 -> s.replace(",", "")
            2 -> s.replace(",", "\u0000").replace('.', ',').replace("\u0000", ".")
            3 -> s.replace(",", "").replace('.', ',')
            else -> s
        }
    }

    /** Re-computes Acrobat simple calculations (sum, product, average, min, max) in calculation order. Returns count. */
    fun recalculate(d: PDDocument): Int {
        val form = d.documentCatalog.acroForm ?: return 0
        val all = form.fieldTree.toList()
        val co = (form.cosObject.getDictionaryObject(COSName.getPDFName("CO")) as? COSArray)?.mapNotNull { o ->
            val dict = (o as? com.tom_roush.pdfbox.cos.COSObject)?.getObject() ?: o
            all.firstOrNull { it.cosObject === dict }
        }.orEmpty()
        val order = co + all.filter { it !in co }
        var n = 0
        for (f in order) {
            if (f !is PDTextField) continue
            val code = js(f, "C") ?: continue
            val m = CALC.find(code) ?: continue
            val names = (m.groupValues[2].ifEmpty { m.groupValues[3] }).split(',').map { it.trim().trim('"', '\'', ' ') }.filter { it.isNotEmpty() }
            val nums = names.mapNotNull { nm -> form.getField(nm)?.let { src -> if (src is PDCheckBox) null else parseNumber(src.valueAsString ?: "") } }
            if (nums.isEmpty()) continue
            val r = when (m.groupValues[1]) { "SUM" -> nums.sum(); "PRD" -> nums.fold(1.0) { a, b -> a * b }; "AVG" -> nums.average(); "MIN" -> nums.min(); else -> nums.max() }
            val fm = js(f, "F")?.let { NUMFMT.find(it) }
            val txt = if (fm != null) formatNumber(r, fm.groupValues[1].toInt(), fm.groupValues[2].toInt())
            else if (r == Math.floor(r)) r.toLong().toString() else formatNumber(r, 2, 1)
            runCatching { f.setValue(txt); n++ }
        }
        return n
    }
}
