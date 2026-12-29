package io.github.karlagathon.signumpdf.ui.scan

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import io.github.karlagathon.signumpdf.pdf.PdfTools
import java.io.File
import kotlin.math.abs

/** 1.8.4: the finer picture of the photo while it is cropped; null = the usual one is good enough, or all this phone should carry */
internal object Sharp184 {
    const val SIDE = 2400
    /** Pure (tested): [all], [free] = memory of the phone in MB */
    fun may(small: Boolean, short: Boolean, all: Long, free: Long) = !small && !short && all >= 2500 && free >= 450

    fun of(ctx: Context, file: File, usual: Bitmap?): Bitmap? = try {
        val m = ctx.getSystemService(ActivityManager::class.java); val i = ActivityManager.MemoryInfo().also { m.getMemoryInfo(it) }
        if (usual == null || !may(m.isLowRamDevice, i.lowMemory, i.totalMem / 1048576, i.availMem / 1048576)) null
        else PdfTools.loadBitmapOriented(file.absolutePath, SIDE)?.takeIf { fits(usual.width, usual.height, it.width, it.height) }
    } catch (_: Exception) { null } catch (_: OutOfMemoryError) { null }

    /** Pure (tested): really finer, and the same photo standing the same way */
    fun fits(w: Int, h: Int, w2: Int, h2: Int) = w > 0 && h > 0 && w2 > 0 && h2 > 0 && maxOf(w2, h2) > maxOf(w, h) * 1.1f && abs(w2.toFloat() / h2 - w.toFloat() / h) < .02f * w / h
}
