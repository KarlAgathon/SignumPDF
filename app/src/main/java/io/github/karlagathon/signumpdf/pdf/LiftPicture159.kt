package io.github.karlagathon.signumpdf.pdf

import android.graphics.Bitmap
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * 1.5.9 (owner 23.12.2026): a signature that is already part of the PDF got a plain frame that moved alone, the picture followed only
 * after the finger was lifted. Now such a picture is taken out of the page and becomes the same object as a signature that was just
 * placed: gold frame, turn, resize, and it goes along with the finger. Only a picture that can be taken out without any loss:
 * one image, not clipped, not mirrored, no special mixing. Everything else stays as it is and keeps the old way.
 */
object LiftPicture159 {
    const val MOST = 16_000_000L

    /** the picture without its page: [out] is the page without it; null = it is left alone ([out] is not written) */
    fun lift(src: File, out: File, obj: GraphicObj, dir: File): Overlay? {
        val o = read(src, obj, dir) ?: return null
        return try { Graphics.transform(src, out, obj, null); o } catch (e: Exception) { File(o.ref).delete(); out.delete(); null }
    }

    private fun read(src: File, obj: GraphicObj, dir: File): Overlay? = PdfEngine.withDoc(src) { d ->
        val item = obj.items.singleOrNull()?.takeIf { it.image } ?: return@withDoc null
        val page = d.getPage(obj.page); val g = PdfEngine.geom(page); val t = PdfEngine.tokens(page)
        val name = t.list.getOrNull(item.start) as? COSName ?: return@withDoc null
        val x = page.resources?.getXObject(name) as? PDImageXObject ?: return@withDoc null
        if (x.isStencil || x.width.toLong() * x.height > MOST) return@withDoc null
        // a photo stays in its own file format: it would lose a little each time
        if (!x.cosObject.containsKey(COSName.SMASK) && x.stream.filters.orEmpty().any { it.name in setOf("DCTDecode", "JPXDecode") }) return@withDoc null
        // 1.6.1: only what can be read exactly; else it stays a picture of the page and is moved the old way
        if (!Pictures156.sure(x)) return@withDoc null
        val alpha = plain(page, g, t.list, item) ?: return@withDoc null
        val place = place(g, item.ctm) ?: return@withDoc null
        val bmp = Pictures156.bitmap(x) ?: return@withDoc null
        dir.mkdirs(); val id = UUID.randomUUID().toString(); val f = File(dir, "picture_$id.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Overlay(id, OverlayKind.IMAGE, obj.page, place[0], place[1], place[2], place[3], rotation = place[4], ref = f.absolutePath,
            color = ((alpha * 255).toInt().coerceIn(0, 255) shl 24), lockAspect = true)
    }

    /** Pure (tested): centre, width, height and turn of the unit square under [m]; null when it is mirrored or slanted */
    internal fun place(g: PageGeom, m: FloatArray): FloatArray? {
        fun at(x: Float, y: Float) = g.toDisplay(m[0] * x + m[2] * y + m[4], m[1] * x + m[3] * y + m[5])
        val bl = at(0f, 0f); val br = at(1f, 0f); val tl = at(0f, 1f); val tr = at(1f, 1f)
        val ax = br[0] - bl[0]; val ay = br[1] - bl[1]; val ux = tl[0] - bl[0]; val uy = tl[1] - bl[1]
        val w = hypot(ax, ay); val h = hypot(ux, uy)
        if (w < 1f || h < 1f || abs(ax * ux + ay * uy) > .01f * w * h || ax * uy - ay * ux > 0f) return null
        val turn = Math.toDegrees(atan2(ay, ax).toDouble()).toFloat()
        return floatArrayOf((bl[0] + tr[0]) / 2, (bl[1] + tr[1]) / 2, w, h, if (abs(turn) < .05f) 0f else turn)
    }

    /** how solid the picture is painted (1 = fully), or null when something cuts it or mixes it with the page */
    private fun plain(page: PDPage, g: PageGeom, list: List<Any>, item: GfxItem): Float? {
        class State(val ctm: FloatArray, val clip: RectF2?, val alpha: Float?)
        val stack = ArrayList<State>(); var s = State(floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f), null, 1f)
        var from = 0; var box: FloatArray? = null; var cuts = false; var plainBox = true
        for (i in 0 until min(item.start + 1, list.size)) {
            val op = (list[i] as? Operator)?.name ?: continue
            val n = list.subList(from, i).map { (it as? COSNumber)?.floatValue() ?: 0f }
            fun add(x: Float, y: Float) { val p = g.toDisplay(s.ctm[0] * x + s.ctm[2] * y + s.ctm[4], s.ctm[1] * x + s.ctm[3] * y + s.ctm[5])
                val b = box ?: floatArrayOf(p[0], p[1], p[0], p[1]).also { box = it }; b[0] = min(b[0], p[0]); b[1] = min(b[1], p[1]); b[2] = max(b[2], p[0]); b[3] = max(b[3], p[1]) }
            when (op) {
                "q" -> stack += s
                "Q" -> s = stack.removeLastOrNull() ?: s
                "cm" -> if (n.size >= 6) s = State(Affine.mul(n.take(6).toFloatArray(), s.ctm), s.clip, s.alpha)
                "re" -> if (n.size >= 4) { if (box != null) plainBox = false; add(n[0], n[1]); add(n[0] + n[2], n[1]); add(n[0], n[1] + n[3]); add(n[0] + n[2], n[1] + n[3]) }
                "m", "l" -> { plainBox = false; if (n.size >= 2) add(n[0], n[1]) }
                "c", "v", "y" -> { plainBox = false; n.chunked(2).forEach { if (it.size == 2) add(it[0], it[1]) } }
                "W", "W*" -> cuts = true
                "S", "s", "f", "F", "f*", "B", "B*", "b", "b*", "n" -> { val b = box
                    if (cuts) { val r = if (b == null || !plainBox) RectF2(0f, 0f, 0f, 0f) else RectF2(b[0], b[1], b[2], b[3])
                        s = State(s.ctm, s.clip?.let { RectF2(max(it.left, r.left), max(it.top, r.top), min(it.right, r.right), min(it.bottom, r.bottom)) } ?: r, s.alpha) }
                    box = null; cuts = false; plainBox = true }
                "gs" -> { val dict = (list.getOrNull(i - 1) as? COSName)?.let { page.resources?.getExtGState(it)?.cosObject }
                    if (dict != null) s = State(s.ctm, s.clip, mixed(dict, s.alpha)) }
            }
            from = i + 1
        }
        val c = s.clip; val b = item.bounds
        if (c != null && (c.left > b.left + .5f || c.top > b.top + .5f || c.right < b.right - .5f || c.bottom < b.bottom - .5f)) return null
        return s.alpha
    }

    private fun mixed(d: COSDictionary, before: Float?): Float? {
        d.getDictionaryObject(COSName.getPDFName("SMask"))?.let { if ((it as? COSName)?.name != "None") return null }
        d.getDictionaryObject(COSName.getPDFName("BM"))?.let { if ((it as? COSName)?.name !in setOf("Normal", "Compatible")) return null }
        return (d.getDictionaryObject(COSName.getPDFName("ca")) as? COSNumber)?.floatValue() ?: before
    }
}
