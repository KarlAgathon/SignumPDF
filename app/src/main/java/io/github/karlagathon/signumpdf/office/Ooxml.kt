package io.github.karlagathon.signumpdf.office

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.StringReader
import java.util.zip.ZipInputStream

class OfficeFormatException(msg: String) : Exception(msg)

/** Minimal element tree. Attribute keys: local name, or "r:<local>" for the relationships namespace. */
class XNode(val name: String, val attrs: Map<String, String>) {
    val children = ArrayList<XNode>()
    val text = StringBuilder()
    fun attr(k: String): String? = attrs[k]
    fun child(n: String): XNode? = children.firstOrNull { it.name == n }
    fun all(n: String): List<XNode> = children.filter { it.name == n }
    fun path(vararg names: String): XNode? { var c: XNode? = this; for (n in names) c = c?.child(n); return c }
    /** Depth-first search for descendants with this name (not descending into matches). */
    fun find(n: String, out: MutableList<XNode> = ArrayList()): MutableList<XNode> {
        for (c in children) { if (c.name == n) out += c else c.find(n, out) }
        return out
    }
    fun first(n: String): XNode? { for (c in children) { if (c.name == n) return c; c.first(n)?.let { return it } }; return null }
}

/**
 * Bounded, path-safe reader for OOXML packages (zip). Guards: entry count, per-entry and total
 * uncompressed size (zip bombs), no DOCTYPE in XML (XXE / entity expansion), no path traversal.
 */
class OoxmlPackage private constructor(private val entries: Map<String, ByteArray>) {
    companion object {
        private const val MAX_ENTRIES = 4000
        private const val MAX_ENTRY = 60L shl 20
        private const val MAX_TOTAL = 250L shl 20
        const val REL_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

        fun open(file: File): OoxmlPackage {
            val map = HashMap<String, ByteArray>()
            var total = 0L
            ZipInputStream(file.inputStream().buffered()).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    if (map.size >= MAX_ENTRIES) throw OfficeFormatException("too many entries")
                    val name = e.name.replace('\\', '/').trimStart('/')
                    if (name.split('/').any { it == ".." }) throw OfficeFormatException("invalid entry path")
                    if (e.isDirectory) continue
                    val bo = ByteArrayOutputStream()
                    val buf = ByteArray(32 * 1024)
                    var n: Long = 0
                    while (true) {
                        val r = z.read(buf); if (r < 0) break
                        n += r; total += r
                        if (n > MAX_ENTRY || total > MAX_TOTAL) throw OfficeFormatException("document too large when unpacked")
                        bo.write(buf, 0, r)
                    }
                    map[name] = bo.toByteArray()
                }
            }
            if (map.isEmpty()) throw OfficeFormatException("not an Office Open XML file")
            return OoxmlPackage(map)
        }

        fun parse(bytes: ByteArray): XNode {
            val s = String(bytes, Charsets.UTF_8).let { if (it.startsWith("\uFEFF")) it.substring(1) else it }
            if (s.contains("<!DOCTYPE", ignoreCase = true) || s.contains("<!ENTITY", ignoreCase = true)) throw OfficeFormatException("DTD not allowed")
            val f = XmlPullParserFactory.newInstance(); f.isNamespaceAware = true
            val p = f.newPullParser()
            p.setInput(StringReader(s))
            val stack = ArrayList<XNode>()
            var root: XNode? = null
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                when (ev) {
                    XmlPullParser.START_TAG -> {
                        val a = HashMap<String, String>()
                        for (i in 0 until p.attributeCount) {
                            val ns = p.getAttributeNamespace(i) ?: ""
                            val k = if (ns == REL_NS) "r:" + p.getAttributeName(i) else p.getAttributeName(i)
                            a[k] = p.getAttributeValue(i)
                        }
                        val n = XNode(p.name, a)
                        stack.lastOrNull()?.children?.add(n)
                        if (root == null) root = n
                        stack += n
                        if (stack.size > 256) throw OfficeFormatException("nesting too deep")
                    }
                    XmlPullParser.END_TAG -> stack.removeAt(stack.size - 1)
                    XmlPullParser.TEXT -> stack.lastOrNull()?.text?.append(p.text)
                }
                ev = p.next()
            }
            return root ?: throw OfficeFormatException("empty XML")
        }
    }

    fun has(path: String) = entries.containsKey(path)
    fun bytes(path: String): ByteArray? = entries[path]
    fun xml(path: String): XNode? = entries[path]?.let { parse(it) }

    /** Relationships of a part: id -> resolved target path inside the package (external targets omitted). */
    fun rels(partPath: String): Map<String, String> {
        val dir = partPath.substringBeforeLast('/', "")
        val relPath = (if (dir.isEmpty()) "" else "$dir/") + "_rels/" + partPath.substringAfterLast('/') + ".rels"
        val x = xml(relPath) ?: return emptyMap()
        val out = HashMap<String, String>()
        for (r in x.all("Relationship")) {
            if (r.attr("TargetMode") == "External") continue
            val id = r.attr("Id") ?: continue
            val t = r.attr("Target") ?: continue
            out[id] = resolve(dir, t)
        }
        return out
    }

    private fun resolve(dir: String, target: String): String {
        if (target.startsWith("/")) return target.trimStart('/')
        val parts = ArrayList(if (dir.isEmpty()) emptyList() else dir.split('/'))
        for (seg in target.split('/')) when (seg) { ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.size - 1); ".", "" -> Unit; else -> parts += seg }
        return parts.joinToString("/")
    }

    /** Main document part from [Content_Types]/_rels/.rels. */
    fun mainPart(): String? {
        val x = xml("_rels/.rels") ?: return null
        return x.all("Relationship").firstOrNull { it.attr("Type")?.endsWith("/officeDocument") == true }?.attr("Target")?.trimStart('/')
    }
}

/** Escapes text for XML output and drops characters that are illegal in XML 1.0. */
fun xmlEsc(s: String): String = buildString(s.length) {
    for (ch in s) {
        when {
            ch == '&' -> append("&amp;"); ch == '<' -> append("&lt;"); ch == '>' -> append("&gt;"); ch == '"' -> append("&quot;")
            ch == '\t' || ch == '\n' || ch == '\r' -> append(ch)
            ch < ' ' || ch == '￾' || ch == '￿' -> Unit
            else -> append(ch)
        }
    }
}
