package io.github.karlagathon.signumpdf.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject

/** 1.6.1: how solid every point of a picture is (0 = nothing, 255 = solid), read from the /SMask or /Mask of the picture */
internal object Softness161 {
    /** [matte] = the colour the picture was mixed with before it was stored, null = it was not */
    class Soft(val w: Int, val h: Int, val alpha: ByteArray, val matte: FloatArray?)

    fun read(x: PDImageXObject): Soft? {
        val soft = x.cosObject.getDictionaryObject(COSName.SMASK) as? COSStream
        val hard = x.cosObject.getDictionaryObject(COSName.MASK) as? COSStream
        val m = PDImageXObject(PDStream(soft ?: hard ?: return null), null); val w = m.width; val h = m.height
        if (w <= 0 || h <= 0 || w.toLong() * h > 40_000_000L) return null
        val turned = (m.cosObject.getDictionaryObject(COSName.DECODE) as? COSArray)?.let { ((it.getObject(0) as? COSNumber)?.floatValue() ?: 0f) > ((it.getObject(1) as? COSNumber)?.floatValue() ?: 1f) } ?: false
        // a hard mask says where the picture is NOT painted
        val flip = if (soft != null) turned else !turned
        val last = m.stream.filters.orEmpty().lastOrNull()?.name
        val a = when (last) {
            "DCTDecode", "DCT" -> { val b = m.cosObject.createRawInputStream().use { raw -> if (m.stream.filters.size > 1) m.createInputStream(listOf("DCTDecode", "DCT")).use { BitmapFactory.decodeStream(it) } else BitmapFactory.decodeStream(raw) } ?: return null
                if (b.width != w || b.height != h) return null
                val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h); b.recycle(); ByteArray(px.size) { (px[it] and 255).toByte() } }
            "JPXDecode", "JBIG2Decode" -> return null
            else -> unpack(m.createInputStream().use { it.readBytes() }, w, h, if (soft != null) m.bitsPerComponent else 1) ?: return null
        }
        if (flip) for (i in a.indices) a[i] = (255 - (a[i].toInt() and 255)).toByte()
        val matte = (m.cosObject.getDictionaryObject(COSName.getPDFName("Matte")) as? COSArray)?.toFloatArray()?.takeIf { it.size == 1 || it.size == 3 }?.let { if (it.size == 1) floatArrayOf(it[0], it[0], it[0]) else it }
        return Soft(w, h, a, matte)
    }

    /** Pure (tested): numbers of 1, 2, 4, 8 or 16 bits become 0..255 */
    fun unpack(data: ByteArray, w: Int, h: Int, bits: Int): ByteArray? {
        if (bits !in setOf(1, 2, 4, 8, 16)) return null
        val row = (w * bits + 7) / 8; if (data.size < row.toLong() * h) return null
        if (bits == 8) return data.copyOf(w * h)
        val out = ByteArray(w * h); val top = (1 shl minOf(bits, 8)) - 1
        for (y in 0 until h) for (i in 0 until w) out[y * w + i] = if (bits == 16) data[y * row + i * 2] else { val at = i * bits
            ((((data[y * row + at / 8].toInt() and 255) shr (8 - bits - at % 8)) and top) * 255 / top).toByte() }
        return out
    }

    /** the picture with its transparency; the larger of both sizes counts, so neither loses anything */
    fun put(base: Bitmap, s: Soft): Bitmap {
        val w = maxOf(base.width, s.w); val h = maxOf(base.height, s.h)
        val full = if (base.width == w && base.height == h) base else Bitmap.createScaledBitmap(base, w, h, true)
        val px = IntArray(w * h); full.getPixels(px, 0, w, 0, 0, w, h)
        val m = s.matte?.let { v -> FloatArray(3) { v[it].coerceIn(0f, 1f) * 255f } }
        for (y in 0 until h) { val my = if (s.h == h) y else (y * s.h / h)
            for (x in 0 until w) { val i = y * w + x; val a = s.alpha[my * s.w + if (s.w == w) x else (x * s.w / w)].toInt() and 255; var c = px[i]
                if (m != null && a in 1..254) { fun back(v: Int, k: Int) = (m[k] + (v - m[k]) * 255f / a).toInt().coerceIn(0, 255)
                    c = (back((c shr 16) and 255, 0) shl 16) or (back((c shr 8) and 255, 1) shl 8) or back(c and 255, 2) }
                px[i] = (a shl 24) or (c and 0xFFFFFF) } }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }
}
