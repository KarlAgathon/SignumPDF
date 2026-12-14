package io.github.karlagathon.signumpdf.scan

import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import androidx.exifinterface.media.ExifInterface
import java.io.File
import kotlin.math.*

/** Fits four paper-to-background transitions in small windows of the original JPEG.
 * The capture has its own EXIF coordinate system, independent of the live camera preview. */
internal object CaptureEdges {
    private data class Point(val x: Double, val y: Double)
    private data class Line(val a: Point, val b: Point)
    private fun intersect(l: Line, r: Line): Point? {
        val dx = l.b.x-l.a.x
        val dy = l.b.y-l.a.y
        val ex = r.b.x-r.a.x
        val ey = r.b.y-r.a.y
        val det = dx*ey-dy*ex
        if (abs(det) < 1e-8) return null
        val t = ((r.a.x-l.a.x)*ey-(r.a.y-l.a.y)*ex)/det
        return Point(l.a.x+t*dx,l.a.y+t*dy)
    }

    data class Fit(val corners: FloatArray, val supportedSides: Int)

    fun geometryMatches(file: File, aspect: Float): Boolean {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        val ratio = bounds.outWidth.toFloat() / bounds.outHeight
        val orientation = ExifInterface(file).rotationDegrees
        val upright = if (orientation == 90 || orientation == 270) 1f / ratio else ratio
        return abs(upright / aspect - 1f) <= 0.035f
    }

    /**
     * beta.27 (owner 14.12.2026, blanket in the crop): when the photo and the live frame have different shapes the
     * outline used to be dropped and the photo's own (wrong) crop won. Both are centred views of the same sensor,
     * so the outline is mapped into the photo instead; null only for a shape too different to trust.
     */
    fun mapLive(file: File, corners: FloatArray, aspect: Float): FloatArray? {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || aspect <= 0f) return null
        val ratio = bounds.outWidth.toFloat() / bounds.outHeight
        val orientation = runCatching { ExifInterface(file).rotationDegrees }.getOrDefault(0)
        val photo = if (orientation == 90 || orientation == 270) 1f / ratio else ratio
        val k = photo / aspect
        if (abs(k - 1f) <= 0.035f) return corners
        if (k !in 0.6f..1.7f) return null
        val out = FloatArray(8) { i ->
            val v = corners[i]
            if (i % 2 == 0) (if (k > 1f) 0.5f + (v - 0.5f) / k else v)
            else (if (k < 1f) 0.5f + (v - 0.5f) * k else v)
        }
        return out.takeIf { CropGeometry.valid(it) }
    }

    fun refine(file: File, prior: FloatArray): FloatArray = fit(file, prior).corners

    @Suppress("DEPRECATION")
    fun fit(file: File, prior: FloatArray): Fit {
        val exif = ExifInterface(file)
        val degrees = exif.rotationDegrees
        val decoder = BitmapRegionDecoder.newInstance(file.path, false) ?: return Fit(prior, 0)
        try {
            val rawW = decoder.width-1
            val rawH = decoder.height-1
            val swapped = degrees == 90 || degrees == 270
            val w = if (swapped) rawH else rawW
            val h = if (swapped) rawW else rawH
            val shortestSide = (0..3).minOf { i ->
                val j = (i + 1) % 4
                hypot((prior[j*2] - prior[i*2]) * w, (prior[j*2+1] - prior[i*2+1]) * h)
            }
            val band = (shortestSide * 0.085f).roundToInt().coerceIn(8, 80)
            var supported = 0
            fun raw(x: Double,y: Double): android.graphics.Point {
                val u = x / w
                val v = y / h
                val rx = when (degrees) { 90 -> v; 180 -> 1-u; 270 -> 1-v; else -> u }
                val ry = when (degrees) { 90 -> 1-u; 180 -> 1-v; 270 -> u; else -> v }
                return android.graphics.Point(((if (exif.isFlipped) 1-rx else rx)*rawW).roundToInt().coerceIn(0,rawW),
                    (ry*rawH).roundToInt().coerceIn(0,rawH))
            }
            val points = List(4) { i -> Point(prior[2*i]*w.toDouble(),prior[2*i+1]*h.toDouble()) }
            val lines = points.indices.map { k ->
                val a = points[k]
                val b = points[(k+1)%4]
                val length = hypot(b.x-a.x,b.y-a.y)
                if (length < 20) return Fit(prior, 0)
                val nx = (a.y-b.y)/length
                val ny = (b.x-a.x)/length
                val samples = ArrayList<Pair<Double,Double>>()
                // beta.28 (speed): one region decode per side instead of eleven — decodeRegion re-reads the JPEG
                // every time, which made the full-photo edge fit the slowest step of a capture
                val allCoords = (1..11).map { j ->
                    val t = j/12.0
                    val x = a.x+(b.x-a.x)*t
                    val y = a.y+(b.y-a.y)*t
                    (-band..band).map { raw(x+it*nx,y+it*ny) }
                }
                val region = Rect(allCoords.minOf { c -> c.minOf { it.x } }, allCoords.minOf { c -> c.minOf { it.y } },
                    allCoords.maxOf { c -> c.maxOf { it.x } }+1, allCoords.maxOf { c -> c.maxOf { it.y } }+1)
                val strip = decoder.decodeRegion(region,null) ?: return Fit(prior, 0)
                try { for (j in 1..11) {
                    val t = j/12.0
                    val coords = allCoords[j - 1]
                    val colors = coords.map { strip.getPixel(it.x-region.left,it.y-region.top) }
                    fun score(i: Int): Double {
                        val before = colors[i - 3]
                        val after = colors[i + 3]
                        val contrast = listOf(0, 8, 16).sumOf { shift ->
                            abs((before ushr shift and 255) - (after ushr shift and 255))
                        } / 3.0
                        return contrast - 16.0 * abs(i - band) / band
                    }
                    val index = (3 until colors.size - 3).maxBy(::score)
                    if (score(index) >= 17) samples += t to (index-band).toDouble()
                } } finally { strip.recycle() }
                if (samples.size < 8) return@map Line(a, b)
                val median = samples.map { it.second }.sorted()[samples.size/2]
                val consistent = samples.filter { abs(it.second-median) <= max(4.0,band*0.25) }
                if (consistent.size < 7 || consistent.last().first-consistent.first().first < .55) return@map Line(a, b)
                val meanT = consistent.map { it.first }.average()
                val meanD = consistent.map { it.second }.average()
                val slope = consistent.sumOf { (it.first-meanT)*(it.second-meanD) } / consistent.sumOf { (it.first-meanT).pow(2) }
                // Place the boundary just outside the fitted edge.
                val start = meanD-slope*meanT+2.0
                supported++
                Line(Point(a.x+nx*start,a.y+ny*start),Point(b.x+nx*(start+slope),b.y+ny*(start+slope)))
            }
            val result = FloatArray(8)
            for (i in 0..3) {
                val point = intersect(lines[(i+3)%4], lines[i]) ?: return Fit(prior, 0)
                if (hypot(point.x-points[i].x,point.y-points[i].y) > band*1.6) return Fit(prior, 0)
                result[2*i] = (point.x/w).toFloat().coerceIn(0f,1f)
                result[2*i+1] = (point.y/h).toFloat().coerceIn(0f,1f)
            }
            return if (CropGeometry.valid(result)) Fit(result, supported) else Fit(prior, 0)
        } finally { decoder.recycle() }
    }
}
