package io.github.karlagathon.signumpdf.pdf

import com.tom_roush.fontbox.ttf.CmapLookup
import com.tom_roush.fontbox.ttf.TTFParser
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.font.PDFontFactory
import com.tom_roush.pdfbox.pdmodel.font.PDSimpleFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import java.util.Collections
import java.util.IdentityHashMap

/**
 * P0 Unicode (1.2.4): fonts that are NOT embedded in a PDF must be substituted by the viewer. Adobe Acrobat has large
 * substitution fonts; Android's PdfRenderer (PDFium) only has small built-in fonts for the standard 14 names, which
 * contain the classic Western set (Š, Ž, š, ž …) but not č, ć, đ, Cyrillic and many more – those glyphs simply
 * disappeared in SIGNUM while Adobe showed them.
 *
 * For the VIEW-ONLY copy ([PdfTools.displayCopy]) every non-embedded font gets the matching DejaVu font program
 * (Sans / Serif / Mono, regular / bold / italic) attached, with its original encoding and widths kept, so the
 * layout stays the same and every character the encoding names can be drawn. The user's document is never
 * changed by this. Fonts without a usable character mapping (symbol fonts, symbolic fonts without encoding,
 * Type 3) are left alone.
 */
object FontFallback {

    private class Program(val asset: String) {
        val lookup: CmapLookup? by lazy {
            runCatching { PdfEngine.asset(asset).use { TTFParser().parse(it).getUnicodeCmapLookup() } }.getOrNull()
        }
        val bytes: ByteArray by lazy { PdfEngine.asset(asset).use { it.readBytes() } }
    }

    private val programs = HashMap<String, Program>()
    private fun program(asset: String) = synchronized(programs) { programs.getOrPut(asset) { Program(asset) } }

    /** The DejaVu file standing in for a font with this name and descriptor flags. */
    internal fun substituteAsset(baseFont: String, flags: Int, weight: Float): String {
        val n = baseFont.substringAfter('+').lowercase()
        val mono = (flags and 1) != 0 || listOf("courier", "mono", "consol", "typewriter").any { it in n }
        val serif = !mono && ((flags and 2) != 0 || listOf("times", "serif", "roman", "georgia", "garamond", "cambria", "minion", "book").any { it in n } && "sans" !in n)
        val bold = weight >= 600f || (flags and (1 shl 18)) != 0 || listOf("bold", "black", "heavy", "semibold", "demi").any { it in n }
        val italic = (flags and 64) != 0 || "italic" in n || "oblique" in n
        val family = when { mono -> "DejaVuSansMono"; serif -> "DejaVuSerif"; else -> "DejaVuSans" }
        val slant = if (serif) "Italic" else "Oblique"
        val style = when { bold && italic -> "-Bold$slant"; bold -> "-Bold"; italic -> "-$slant"; else -> "" }
        return "fonts/$family$style.ttf"
    }

    /** Fonts that have no character mapping a substitute could follow. */
    internal fun isSymbolName(baseFont: String): Boolean {
        val n = baseFont.substringAfter('+').lowercase()
        return listOf("symbol", "dingbat", "wingding", "webding", "marlett").any { it in n }
    }

    /**
     * Attaches substitute font programs to every non-embedded font used by the pages (also inside form XObjects,
     * e.g. painted form-field appearances). Returns the number of fonts changed.
     */
    fun substitute(d: PDDocument): Int {
        val seen: MutableSet<COSDictionary> = Collections.newSetFromMap(IdentityHashMap())
        val looked: MutableSet<COSDictionary> = Collections.newSetFromMap(IdentityHashMap())
        val embedded = HashMap<String, COSStream>()
        var count = 0
        fun visit(res: PDResources?, depth: Int) {
            if (res == null || depth > 8 || !looked.add(res.cosObject)) return
            val fonts = res.cosObject.getCOSDictionary(COSName.FONT)
            if (fonts != null) for (key in fonts.keySet()) {
                val f = fonts.getDictionaryObject(key) as? COSDictionary ?: continue
                if (!seen.add(f)) continue
                if (runCatching { fix(d, f, embedded) }.getOrDefault(false)) count++
            }
            // 1.8.5: pictures are not made ready here, only drawings that can hold text; what many pages share is looked at once
            val objects = res.cosObject.getCOSDictionary(COSName.XOBJECT) ?: return
            for (x in runCatching { res.xObjectNames.toList() }.getOrDefault(emptyList())) {
                if ((objects.getDictionaryObject(x) as? COSDictionary)?.getCOSName(COSName.SUBTYPE) != COSName.FORM) continue
                val xo = runCatching { res.getXObject(x) }.getOrNull()
                if (xo is PDFormXObject) visit(xo.resources, depth + 1)
            }
        }
        for (p in d.pages) visit(p.resources, 0)
        return count
    }

    private fun fontStream(d: PDDocument, asset: String, cache: HashMap<String, COSStream>): COSStream = cache.getOrPut(asset) {
        val bytes = program(asset).bytes
        d.document.createCOSStream().also { s ->
            // not packed: this copy is only for the screen of this phone, packing a font took longer than reading the document
            s.createOutputStream().use { it.write(bytes) }
            s.setInt(COSName.LENGTH1, bytes.size)
        }
    }

    private fun descriptor(base: String, existing: COSDictionary?, flags: Int): COSDictionary {
        val fd = existing ?: COSDictionary().also {
            it.setItem(COSName.TYPE, COSName.FONT_DESC)
            it.setItem(COSName.FONT_NAME, COSName.getPDFName(base.ifEmpty { "Substitute" }))
            it.setItem(COSName.FONT_BBOX, COSArray().apply { listOf(-1021, -463, 1793, 1232).forEach { v -> add(COSInteger.get(v.toLong())) } })
            it.setItem(COSName.ITALIC_ANGLE, COSFloat(0f))
            it.setInt(COSName.ASCENT, 928); it.setInt(COSName.DESCENT, -236)
            it.setInt(COSName.CAP_HEIGHT, 729); it.setInt(COSName.STEM_V, 80)
        }
        // non-symbolic: character codes are mapped through the encoding's glyph names to Unicode
        fd.setInt(COSName.FLAGS, (flags and 4.inv()) or 32)
        return fd
    }

    private fun fix(d: PDDocument, f: COSDictionary, cache: HashMap<String, COSStream>): Boolean {
        return when (f.getCOSName(COSName.SUBTYPE)?.name) {
            "Type1", "MMType1", "TrueType" -> !carried(f.getCOSDictionary(COSName.FONT_DESC)) && simple(d, f, cache)
            "Type0" -> !carried(((f.getDictionaryObject(COSName.DESCENDANT_FONTS) as? COSArray)?.takeIf { it.size() > 0 }?.getObject(0) as? COSDictionary)?.getCOSDictionary(COSName.FONT_DESC)) && composite(d, f, cache)
            else -> false // Type 3 fonts draw their own glyphs
        }
    }

    /**
     * 1.8.5: does the document carry this font itself? Its first bytes say so. Reading every font whole at every opening took a
     * long time in a real manual. Anything that does not look like a font goes on to the full check as before.
     */
    private fun carried(fd: COSDictionary?): Boolean {
        if (fd == null) return false
        for (key in listOf(COSName.FONT_FILE, COSName.FONT_FILE2, COSName.FONT_FILE3)) { val s = fd.getDictionaryObject(key) as? COSStream ?: continue
            val b = ByteArray(4); var n = 0
            runCatching { s.createInputStream().use { while (n < 4) { val r = it.read(b, n, 4 - n); if (r < 0) break; n += r } } }
            if (n < 4) return false
            val head = String(b, Charsets.ISO_8859_1)
            return head == "true" || head == "OTTO" || head.startsWith("%!") || b[0] == 0x80.toByte() || (b[0].toInt() == 0 && b[1].toInt() == 1 && b[2].toInt() == 0) || (b[0].toInt() == 1 && key == COSName.FONT_FILE3) }
        return false
    }

    private fun simple(d: PDDocument, f: COSDictionary, cache: HashMap<String, COSStream>): Boolean {
        val font = PDFontFactory.createFont(f) as? PDSimpleFont ?: return false
        if (font.isEmbedded) return false
        val base = f.getNameAsString(COSName.BASE_FONT) ?: ""
        if (isSymbolName(base)) return false
        val oldFd = f.getCOSDictionary(COSName.FONT_DESC)
        val flags = oldFd?.getInt(COSName.FLAGS, 32) ?: 32
        val hasEncoding = f.getDictionaryObject(COSName.ENCODING) != null
        if ((flags and 4) != 0 && !hasEncoding && f.getCOSName(COSName.SUBTYPE)?.name == "TrueType") return false
        // widths as the viewer used them so far (Widths array, or the standard 14 metrics)
        if (f.getDictionaryObject(COSName.WIDTHS) == null) {
            val w = COSArray()
            for (code in 0..255) w.add(COSFloat(runCatching { font.getWidth(code) }.getOrDefault(0f)))
            f.setInt(COSName.FIRST_CHAR, 0); f.setInt(COSName.LAST_CHAR, 255); f.setItem(COSName.WIDTHS, w)
        }
        if (!hasEncoding) f.setItem(COSName.ENCODING,
            if (f.getCOSName(COSName.SUBTYPE)?.name == "TrueType") COSName.WIN_ANSI_ENCODING else COSName.STANDARD_ENCODING)
        val weight = oldFd?.getFloat(COSName.FONT_WEIGHT, 0f) ?: 0f
        val asset = substituteAsset(base, flags, weight)
        val fd = descriptor(base, oldFd, flags)
        fd.setItem(COSName.FONT_FILE2, fontStream(d, asset, cache))
        f.setItem(COSName.FONT_DESC, fd)
        f.setItem(COSName.SUBTYPE, COSName.TRUE_TYPE)
        return true
    }

    private fun composite(d: PDDocument, f: COSDictionary, cache: HashMap<String, COSStream>): Boolean {
        val font = PDFontFactory.createFont(f) as? PDType0Font ?: return false
        if (font.isEmbedded) return false
        val desc = (f.getDictionaryObject(COSName.DESCENDANT_FONTS) as? COSArray)?.getObject(0) as? COSDictionary ?: return false
        val base = desc.getNameAsString(COSName.BASE_FONT) ?: f.getNameAsString(COSName.BASE_FONT) ?: ""
        if (isSymbolName(base)) return false
        val oldFd = desc.getCOSDictionary(COSName.FONT_DESC)
        val flags = oldFd?.getInt(COSName.FLAGS, 32) ?: 32
        val asset = substituteAsset(base, flags, oldFd?.getFloat(COSName.FONT_WEIGHT, 0f) ?: 0f)
        val lookup = program(asset).lookup ?: return false
        // CID → glyph of the substitute, through the Unicode value the PDF gives for each code (ToUnicode / CMap)
        val map = HashMap<Int, Int>()
        var maxCid = 0
        for (code in 0..0xFFFF) {
            val u = runCatching { font.toUnicode(code) }.getOrNull() ?: continue
            if (u.isEmpty()) continue
            val gid = lookup.getGlyphId(u.codePointAt(0))
            if (gid <= 0) continue
            val cid = runCatching { font.codeToCID(code) }.getOrDefault(code)
            if (cid < 0 || cid > 0xFFFF) continue
            map[cid] = gid; if (cid > maxCid) maxCid = cid
        }
        if (map.isEmpty()) return false
        val table = ByteArray((maxCid + 1) * 2)
        for ((cid, gid) in map) { table[cid * 2] = (gid shr 8).toByte(); table[cid * 2 + 1] = gid.toByte() }
        val c2g = d.document.createCOSStream().also { s -> s.createOutputStream(COSName.FLATE_DECODE).use { it.write(table) } }
        val fd = descriptor(base, oldFd, flags)
        fd.setItem(COSName.FONT_FILE2, fontStream(d, asset, cache))
        desc.setItem(COSName.FONT_DESC, fd)
        desc.setItem(COSName.SUBTYPE, COSName.CID_FONT_TYPE2)
        desc.setItem(COSName.CID_TO_GID_MAP, c2g)
        return true
    }
}
