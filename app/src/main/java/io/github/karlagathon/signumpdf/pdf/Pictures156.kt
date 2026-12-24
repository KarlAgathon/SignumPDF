package io.github.karlagathon.signumpdf.pdf

import android.graphics.Bitmap
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject

/**
 * 1.5.6: pictures with a colour table (small warning signs, drawings) came out of the library three times side by side and
 * grey. They are read here directly from their own numbers; everything else goes the usual way.
 */
object Pictures156 {
    /**
     * 1.6.1 (owner's video 23.12.2026: a phone in a PDF got a black background as soon as it was touched): the library reads a soft edge
     * that is stored as a JPEG as "solid everywhere". The transparency is read here, from its own numbers.
     */
    fun bitmap(x: PDImageXObject): Bitmap? {
        val own = runCatching { pixels(x) }.getOrNull()
        val base = if (own != null) Bitmap.createBitmap(own, x.width, x.height, Bitmap.Config.ARGB_8888) else x.image ?: return null
        val soft = runCatching { Softness161.read(x) }.getOrNull() ?: return base
        return Softness161.put(base, soft)
    }

    /** true = the colours that [bitmap] gives are certainly those of the document; everything else is better left as it is */
    fun sure(x: PDImageXObject): Boolean {
        val o = x.cosObject
        if (x.isStencil || o.getDictionaryObject(COSName.MASK) is COSArray) return false
        if (o.containsKey(COSName.SMASK) || o.containsKey(COSName.MASK)) if (runCatching { Softness161.read(x) }.getOrNull() == null) return false
        if (runCatching { pixels(x) }.getOrNull() != null) return true
        var space: COSBase? = o.getDictionaryObject(COSName.COLORSPACE, COSName.getPDFName("CS"))
        if (space is COSArray && space.size() == 1) space = space.getObject(0)
        val last = x.stream.filters.orEmpty().lastOrNull()?.name
        return last in setOf("DCTDecode", "DCT") && parts(space) in setOf(1, 3) && x.decode == null
    }

    /** the colours of the picture (without its transparency), or null when it is not one of the kinds read here */
    internal fun pixels(x: PDImageXObject): IntArray? {
        val o = x.cosObject; val w = x.width; val h = x.height; val bits = x.bitsPerComponent
        if (x.isStencil || w <= 0 || h <= 0 || w.toLong() * h > 40_000_000L) return null
        if (o.getDictionaryObject(COSName.MASK) is COSArray) return null
        val filters = x.stream.filters.orEmpty().map { it.name }
        if (filters.any { it in setOf("DCTDecode", "DCT", "JPXDecode", "JBIG2Decode", "CCITTFaxDecode", "CCF") }) return null
        var space: COSBase? = o.getDictionaryObject(COSName.COLORSPACE, COSName.getPDFName("CS"))
        if (space is COSName) space = when (space.name) { "Indexed", "I" -> null; else -> space }
        val list = space as? COSArray
        val indexed = (list?.getObject(0) as? COSName)?.name in setOf("Indexed", "I")
        // 1.6.1: grey and RGB too; a grey picture came out of the library half transparent
        val n = when { indexed && bits in setOf(1, 2, 4, 8) -> 1; indexed -> return null; parts(space) == 1 && bits in setOf(2, 4, 8) -> 1; bits == 8 -> parts(space) ?: return null; else -> return null }
        val top = (1 shl bits) - 1
        x.decode?.let { d ->
            val usual = if (indexed) listOf(0f, top.toFloat()) else List(n * 2) { (it % 2).toFloat() }
            if (d.toFloatArray().toList() != usual) return null
        }
        val row = (w * n * bits + 7) / 8
        val data = x.createInputStream().use { it.readBytes() }
        if (data.size < row * h) return null
        val out = IntArray(w * h)
        if (n == 1 && !indexed) {
            val table = IntArray(top + 1) { i -> argb(floatArrayOf(i / top.toFloat())) }
            for (y in 0 until h) for (i in 0 until w) { val at = i * bits; out[y * w + i] = table[((data[y * row + at / 8].toInt() and 255) shr (8 - bits - at % 8)) and top] }
        } else if (n == 3) {
            for (y in 0 until h) for (i in 0 until w) { val p = y * row + i * 3
                out[y * w + i] = (0xFF shl 24) or ((data[p].toInt() and 255) shl 16) or ((data[p + 1].toInt() and 255) shl 8) or (data[p + 2].toInt() and 255) }
        } else if (n == 1) {
            // a number outside the table takes its last colour, as every reader does
            val base = parts(list!!.getObject(1)) ?: return null
            val colours = when (val l = list.getObject(3)) { is COSString -> l.bytes; is COSStream -> l.createInputStream().use { it.readBytes() }; else -> return null }
            val count = minOf(((list.getObject(2) as? COSNumber)?.intValue() ?: return null) + 1, colours.size / base)
            if (count < 1) return null
            val table = IntArray(top + 1) { i -> val at = i.coerceAtMost(count - 1) * base; argb(FloatArray(base) { k -> (colours[at + k].toInt() and 255) / 255f }) }
            for (y in 0 until h) for (i in 0 until w) {
                val at = i * bits; val b = data[y * row + at / 8].toInt() and 255
                out[y * w + i] = table[(b shr (8 - bits - at % 8)) and top]
            }
        } else {
            val seen = HashMap<Int, Int>()
            for (y in 0 until h) for (i in 0 until w) {
                val p = y * row + i * 4
                val key = ((data[p].toInt() and 255) shl 24) or ((data[p + 1].toInt() and 255) shl 16) or ((data[p + 2].toInt() and 255) shl 8) or (data[p + 3].toInt() and 255)
                out[y * w + i] = seen.getOrPut(key) { argb(FloatArray(4) { k -> (data[p + k].toInt() and 255) / 255f }) }
            }
        }
        return out
    }

    /** how many numbers one colour of [space] has; null = a kind that is not read here */
    private fun parts(space: COSBase?): Int? = when (space) {
        is COSName -> when (space.name) { "DeviceGray", "G", "CalGray" -> 1; "DeviceRGB", "RGB" -> 3; "DeviceCMYK", "CMYK" -> 4; else -> null }
        is COSArray -> when ((space.getObject(0) as? COSName)?.name) {
            "ICCBased" -> (space.getObject(1) as? COSStream)?.getInt(COSName.N)?.takeIf { it in setOf(1, 3, 4) }
            "CalGray" -> 1; "CalRGB" -> 3; "DeviceGray", "DeviceRGB", "DeviceCMYK" -> parts(space.getObject(0)); else -> null }
        else -> null
    }

    private fun argb(c: FloatArray): Int {
        val (r, g, b) = when (c.size) { 1 -> Triple(c[0], c[0], c[0]); 3 -> Triple(c[0], c[1], c[2]); else -> Triple((1 - c[0]) * (1 - c[3]), (1 - c[1]) * (1 - c[3]), (1 - c[2]) * (1 - c[3])) }
        fun v(f: Float) = (f.coerceIn(0f, 1f) * 255 + .5f).toInt()
        return (0xFF shl 24) or (v(r) shl 16) or (v(g) shl 8) or v(b)
    }
}
