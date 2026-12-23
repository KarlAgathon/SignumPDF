package io.github.karlagathon.signumpdf.ui.scan

import androidx.exifinterface.media.ExifInterface
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.scan.CardEdge159
import io.github.karlagathon.signumpdf.scan.CropGeometry
import java.io.File
import kotlin.math.hypot

/**
 * 1.5.9 (owner 23.12.2026): the exact cut of an ID card, only for Careful. Fast never comes here. null = the card is cut as it always
 * was. The picture is only measured on a smaller copy; the photo itself, its resolution and its look stay untouched.
 */
internal fun cardCut159(photo: File, kind: ScanKind, edges: FloatArray): FloatArray? {
    if (kind != ScanKind.CARD || !Prefs.carefulCard158 || !CropGeometry.valid(edges)) return null
    return runCatching {
        val bmp = PdfTools.loadBitmapOriented(photo.path, 2400) ?: return null
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }; bmp.recycle()
        val film = runCatching { ExifInterface(photo).getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, 0) }.getOrDefault(0).takeIf { it in 12..120 } ?: 24
        CardEdge159.find(px, w, h, edges, film / 43.27 * hypot(w.toDouble(), h.toDouble()))
    }.getOrNull()
}
