package io.github.karlagathon.signumpdf.ui.workspace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import io.github.karlagathon.signumpdf.pdf.DocumentFonts
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.sign.SignatureVault


/** Uses the same static face in preview and PDF export. */
object OverlayRender {
    private val faces = android.util.LruCache<String, Typeface>(32)
    private val bitmaps = object : android.util.LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    fun typeface(ctx: Context, bold: Boolean, familyId: String = DocumentFonts.DEFAULT_ID, italic: Boolean = false): Typeface {
        val path = DocumentFonts.family(familyId).path(bold, italic)
        return faces.get(path) ?: Typeface.createFromAsset(ctx.assets, path).also { faces.put(path, it) }
    }

    fun paint(ctx: Context, o: Overlay, pxPerPt: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = typeface(ctx, o.bold, o.fontFamilyId, o.italic); textSize = o.fontSize * pxPerPt; color = o.color
        isUnderlineText = o.underline
        isStrikeThruText = o.strike
    }

    /** Text box size in points for the given content. */
    fun measureText(ctx: Context, text: String, fontSize: Float, bold: Boolean, familyId: String = DocumentFonts.DEFAULT_ID, italic: Boolean = false): Pair<Float, Float> {
        // 1.6.1: measured large and scaled down — at 9 pt the phone rounds every letter and the frame was too narrow or too wide
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.LINEAR_TEXT_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = typeface(ctx, bold, familyId, italic); textSize = 200f }
        val lines = text.split('\n')
        val w = (lines.maxOfOrNull { p.measureText(it) } ?: 0f) * fontSize / 200f + 4f
        val h = fontSize * (1f + 1.25f * (lines.size - 1)) + fontSize * 0.35f
        return w.coerceAtLeast(fontSize) to h
    }

    fun bitmap(o: Overlay): Bitmap? {
        val key = o.kind.name + o.ref
        bitmaps.get(key)?.let { return it }
        val b = when (o.kind) {
            OverlayKind.SIGNATURE -> SignatureVault.loadBitmap(o.ref)
            OverlayKind.IMAGE -> PdfEngine.decodeBitmapFile(o.ref, 1600)
            else -> null
        } ?: return null
        bitmaps.put(key, b)
        return b
    }

    fun forget() = bitmaps.evictAll()
}
