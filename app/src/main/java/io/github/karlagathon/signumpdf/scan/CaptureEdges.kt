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

    @Suppress("DEPRECATION")
    fun refine(file: File, prior: FloatArray): FloatArray {
        val exif = ExifInterface(file)
        val degrees = exif.rotationDegrees
        val decoder = BitmapRegionDecoder.newInstance(file.path, false) ?: return prior
        try {
            val rawW = decoder.width-1
            val rawH = decoder.height-1
            val swapped = degrees == 90 || degrees == 270
            val w = if (swapped) rawH else rawW
            val h = if (swapped) rawW else rawH
            val band = (min(w,h)*0.024).roundToInt().coerceIn(8,80)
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
                if (length < 20) return prior
                val nx = (a.y-b.y)/length
                val ny = (b.x-a.x)/length
                val samples = ArrayList<Pair<Double,Double>>()
                for (j in 1..11) {
                    val t = j/12.0
                    val x = a.x+(b.x-a.x)*t
                    val y = a.y+(b.y-a.y)*t
                    val coords = (-band..band).map { raw(x+it*nx,y+it*ny) }
                    val region = Rect(coords.minOf { it.x },coords.minOf { it.y },
                        coords.maxOf { it.x }+1,coords.maxOf { it.y }+1)
                    val tile = decoder.decodeRegion(region,null) ?: return prior
                    val gray = try { coords.map {
                        val rgb = tile.getPixel(it.x-region.left,it.y-region.top)
                        ((rgb ushr 16 and 255)*77+(rgb ushr 8 and 255)*150+(rgb and 255)*29)/256
                    } } finally { tile.recycle() }
                    val index = (3 until gray.size-3).maxBy { gray[it+3]-gray[it-3] }
                    if (gray[index+3]-gray[index-3] >= 22) samples += t to (index-band).toDouble()
                }
                if (samples.size < 8) return prior
                val median = samples.map { it.second }.sorted()[samples.size/2]
                val consistent = samples.filter { abs(it.second-median) <= max(4.0,band*0.25) }
                if (consistent.size < 7 || consistent.last().first-consistent.first().first < .55) return prior
                val meanT = consistent.map { it.first }.average()
                val meanD = consistent.map { it.second }.average()
                val slope = consistent.sumOf { (it.first-meanT)*(it.second-meanD) } / consistent.sumOf { (it.first-meanT).pow(2) }
                // Place the boundary just outside the fitted edge.
                val start = meanD-slope*meanT-3.0
                Line(Point(a.x+nx*start,a.y+ny*start),Point(b.x+nx*(start+slope),b.y+ny*(start+slope)))
            }
            val result = FloatArray(8)
            for (i in 0..3) {
                val point = intersect(lines[(i+3)%4], lines[i]) ?: return prior
                if (hypot(point.x-points[i].x,point.y-points[i].y) > band*1.6) return prior
                result[2*i] = (point.x/w).toFloat().coerceIn(0f,1f)
                result[2*i+1] = (point.y/h).toFloat().coerceIn(0f,1f)
            }
            return if (CropGeometry.valid(result)) result else prior
        } finally { decoder.recycle() }
    }
}
