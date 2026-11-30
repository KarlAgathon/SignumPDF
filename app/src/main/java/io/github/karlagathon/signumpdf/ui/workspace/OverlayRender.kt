package io.github.karlagathon.signumpdf.ui.workspace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.sign.SignatureVault
import java.util.concurrent.ConcurrentHashMap

/** Same font and metrics on screen as in the written PDF (DejaVu Sans), so placed text looks identical. */
object OverlayRender {
    private var regular: Typeface? = null
    private var bold: Typeface? = null
    private val bitmaps = ConcurrentHashMap<String, Bitmap>()

    fun typeface(ctx: Context, b: Boolean): Typeface {
        if (regular == null) {
            regular = runCatching { Typeface.createFromAsset(ctx.assets, "fonts/DejaVuSans.ttf") }.getOrDefault(Typeface.DEFAULT)
            bold = runCatching { Typeface.createFromAsset(ctx.assets, "fonts/DejaVuSans-Bold.ttf") }.getOrDefault(Typeface.DEFAULT_BOLD)
        }
        return if (b) bold!! else regular!!
    }

    fun paint(ctx: Context, o: Overlay, pxPerPt: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = typeface(ctx, o.bold); textSize = o.fontSize * pxPerPt; color = o.color
    }

    /** Text box size in points for the given content. */
    fun measureText(ctx: Context, text: String, fontSize: Float, bold: Boolean): Pair<Float, Float> {
        val p = Paint().apply { typeface = typeface(ctx, bold); textSize = fontSize }
        val lines = text.split('\n')
        val w = (lines.maxOfOrNull { p.measureText(it) } ?: 0f) + 4f
        val h = fontSize * (1f + 1.25f * (lines.size - 1)) + fontSize * 0.35f
        return w.coerceAtLeast(fontSize) to h
    }

    fun bitmap(o: Overlay): Bitmap? {
        val key = o.kind.name + o.ref
        bitmaps[key]?.let { return it }
        val b = when (o.kind) {
            OverlayKind.SIGNATURE -> SignatureVault.loadBitmap(o.ref)
            OverlayKind.IMAGE -> PdfEngine.decodeBitmapFile(o.ref, 1600)
            else -> null
        } ?: return null
        bitmaps[key] = b
        return b
    }

    fun forget() = bitmaps.clear()
}
