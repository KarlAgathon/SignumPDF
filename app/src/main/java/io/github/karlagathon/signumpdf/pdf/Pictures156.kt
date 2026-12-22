package io.github.karlagathon.signumpdf.pdf

import android.graphics.Bitmap
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceCMYK
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDIndexed
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject

/**
 * 1.5.6: pictures with a colour table (small warning signs, drawings) came out of the library three times side by side and
 * grey. They are read here directly from their own numbers; everything else goes the usual way.
 */
object Pictures156 {
    fun bitmap(x: PDImageXObject): Bitmap? {
        val px = runCatching { pixels(x) }.getOrNull() ?: return x.image
        return Bitmap.createBitmap(px, x.width, x.height, Bitmap.Config.ARGB_8888)
    }

    /** the picture as ARGB, or null when it is not one of the kinds read here */
    internal fun pixels(x: PDImageXObject): IntArray? {
        val o = x.cosObject; val w = x.width; val h = x.height; val bits = x.bitsPerComponent
        if (x.isStencil || w <= 0 || h <= 0 || w.toLong() * h > 40_000_000L) return null
        if (o.containsKey(COSName.SMASK) || o.containsKey(COSName.MASK)) return null
        val filters = x.stream.filters.orEmpty().map { it.name }
        if (filters.any { it in setOf("DCTDecode", "DCT", "JPXDecode", "JBIG2Decode", "CCITTFaxDecode", "CCF") }) return null
        val cs = x.colorSpace
        val n = when { cs is PDIndexed && bits in setOf(1, 2, 4, 8) -> 1; cs is PDDeviceCMYK && bits == 8 -> 4; else -> return null }
        val top = (1 shl bits) - 1
        x.decode?.let { d ->
            val usual = if (n == 1) listOf(0f, top.toFloat()) else List(8) { (it % 2).toFloat() }
            if (d.toFloatArray().toList() != usual) return null
        }
        val row = (w * n * bits + 7) / 8
        val data = x.createInputStream().use { it.readBytes() }
        if (data.size < row * h) return null
        fun argb(c: FloatArray): Int = (0xFF shl 24) or ((c[0].coerceIn(0f, 1f) * 255 + .5f).toInt() shl 16) or ((c[1].coerceIn(0f, 1f) * 255 + .5f).toInt() shl 8) or (c[2].coerceIn(0f, 1f) * 255 + .5f).toInt()
        val out = IntArray(w * h)
        if (n == 1) {
            // a number outside the table takes its last colour, as every reader does
            val table = IntArray(top + 1); var last = 0xFF000000.toInt()
            for (i in 0..top) { runCatching { argb(cs.toRGB(floatArrayOf(i.toFloat()))) }.getOrNull()?.let { last = it }; table[i] = last }
            for (y in 0 until h) for (i in 0 until w) {
                val at = i * bits; val b = data[y * row + at / 8].toInt() and 255
                out[y * w + i] = table[(b shr (8 - bits - at % 8)) and top]
            }
        } else {
            val seen = HashMap<Int, Int>()
            for (y in 0 until h) for (i in 0 until w) {
                val p = y * row + i * 4
                val key = ((data[p].toInt() and 255) shl 24) or ((data[p + 1].toInt() and 255) shl 16) or ((data[p + 2].toInt() and 255) shl 8) or (data[p + 3].toInt() and 255)
                out[y * w + i] = seen.getOrPut(key) { argb(cs.toRGB(FloatArray(4) { k -> (data[p + k].toInt() and 255) / 255f })) }
            }
        }
        return out
    }
}
