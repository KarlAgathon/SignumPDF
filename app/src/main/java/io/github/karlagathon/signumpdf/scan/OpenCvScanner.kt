package io.github.karlagathon.signumpdf.scan

import android.graphics.Bitmap
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import kotlin.math.*

/** Version 1 of the internal camera recipe. Google pages never enter this pipeline. */
internal object OpenCvScanner {
    private var ready = false
    @Synchronized fun initialize(): Boolean {
        if (!ready) ready = try {
            if (!OpenCVLoader.initLocal()) false else {
                val probe = Mat.ones(2, 2, CvType.CV_8UC1)
                try { Core.countNonZero(probe) == 4 } finally { probe.release() }
            }
        } catch (_: LinkageError) { false } catch (_: RuntimeException) { false }
        return ready
    }

    private class Mats : AutoCloseable {
        private val owned = ArrayList<Mat>()
        fun <T : Mat> keep(mat: T): T = mat.also(owned::add)
        fun mat() = keep(Mat())
        override fun close() { owned.asReversed().forEach(Mat::release) }
    }

    enum class Quality { READY, NO_BOUNDARY, DARK, BRIGHT, BLURRED }
    data class Detection(val corners: FloatArray?, val quality: Quality, val scene: IntArray?) {
        val goodQuality get() = quality == Quality.READY
    }

    fun analyze(gray: IntArray, w: Int, h: Int): Detection = Mats().use { m ->
        val image = m.keep(Mat(h, w, CvType.CV_8UC1))
        image.put(0, 0, ByteArray(gray.size) { gray[it].toByte() })
        val smooth = m.mat()
        Imgproc.GaussianBlur(image, smooth, Size(5.0, 5.0), 0.0)
        val threshold = (Core.mean(smooth).`val`[0] * 0.20).coerceIn(8.0, 48.0)
        val edge = m.mat()
        Imgproc.Canny(smooth, edge, threshold, threshold * 2.5)
        val kernel = m.keep(Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0,3.0)))
        Imgproc.morphologyEx(edge, edge, Imgproc.MORPH_CLOSE, kernel)
        val contours = ArrayList<MatOfPoint>()
        try {
            Imgproc.findContours(edge, contours, m.mat(), Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE)
            // A second gradient pass retains pale paper edges lost by thresholds set for darker surroundings.
            if (Core.mean(image).`val`[0] > 170.0) {
                val weaker = m.mat()
                Imgproc.Canny(smooth, weaker, 7.0, 22.0)
                Imgproc.morphologyEx(weaker, weaker, Imgproc.MORPH_CLOSE, kernel)
                val paleContours = ArrayList<MatOfPoint>()
                try { Imgproc.findContours(weaker, paleContours, m.mat(), Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE) }
                finally { contours.addAll(paleContours) }
            }
            var best = 0.0
            var winner: FloatArray? = null
            for (contour in contours) {
                val area = Imgproc.contourArea(contour) / (w.toDouble()*h)
                if (area !in 0.09..0.98) continue
                Mats().use { c ->
                    val curve = c.keep(MatOfPoint2f(*contour.toArray()))
                    val poly = c.keep(MatOfPoint2f())
                    Imgproc.approxPolyDP(curve, poly, Imgproc.arcLength(curve,true)*0.018, true)
                    val points = poly.toArray()
                    if (points.size != 4) return@use
                    val cx = points.map { it.x }.average()
                    val cy = points.map { it.y }.average()
                    val ring = points.sortedBy { atan2(it.y-cy, it.x-cx) }
                    val start = ring.indices.minBy { ring[it].x/w + ring[it].y/h }
                    val ordered = List(4) { ring[(start+it)%4] }
                    val q = FloatArray(8) { i ->
                        val point = ordered[i/2]
                        (if (i%2 == 0) point.x/(w-1) else point.y/(h-1)).toFloat()
                    }
                    if (!CropGeometry.valid(q)) return@use
                    // Sample both sides of each edge. Interior grid lines have paper on both sides.
                    var contrast = 0.0
                    var supported = 0
                    for (k in 0..3) {
                        val a = ordered[k]
                        val b = ordered[(k+1)%4]
                        var support = 0.0
                        for (step in 1..7) {
                            val x = a.x+(b.x-a.x)*step/8
                            val y = a.y+(b.y-a.y)*step/8
                            fun sample(t: Double): Int {
                                val px = (x+(cx-x)*t).roundToInt().coerceIn(0,w-1)
                                val py = (y+(cy-y)*t).roundToInt().coerceIn(0,h-1)
                                return gray[py*w+px]
                            }
                            support += abs(sample(0.055)-sample(-0.055))
                        }
                        support /= 7
                        if (support >= 8) supported++
                        contrast += min(support/64,1.0)
                    }
                    val score = area * (0.25 + contrast/4)
                    if (supported >= 3 && score > best) {
                        best = score
                        winner = FloatArray(8) { i ->
                            val center = if (i%2 == 0) cx/(w-1) else cy/(h-1)
                            (center+(q[i]-center)*1.015).toFloat().coerceIn(0f,1f)
                        }
                    }
                }
            }
            val q = winner ?: return@use Detection(null, Quality.NO_BOUNDARY, null)
            // Measure and fingerprint the page itself after rectification, independently of the background.
            val flat = warp(image,q,160,192,m)
            val mean = Core.mean(flat).`val`[0]
            val lap = m.mat()
            Imgproc.Laplacian(flat,lap,CvType.CV_32F)
            val deviation = m.keep(MatOfDouble())
            Core.meanStdDev(lap,m.keep(MatOfDouble()),deviation)
            val small = m.mat()
            Imgproc.resize(flat,small,Size(12.0,16.0),0.0,0.0,Imgproc.INTER_AREA)
            val pixels = ByteArray(192)
            small.get(0,0,pixels)
            val quality = when {
                mean < 38.0 -> Quality.DARK
                mean > 251.0 -> Quality.BRIGHT
                deviation.toArray()[0] < 5 -> Quality.BLURRED
                else -> Quality.READY
            }
            Detection(q, quality,
                IntArray(pixels.size) { (pixels[it].toInt() and 255)-mean.roundToInt() })
        } finally { contours.forEach(Mat::release) }
    }

    private fun warp(src: Mat,q: FloatArray,w: Int,h: Int,m: Mats): Mat {
        require(CropGeometry.valid(q))
        val corners = m.keep(MatOfPoint2f(*Array(4) { i ->
            Point(q[2*i]*(src.cols()-1.0),q[2*i+1]*(src.rows()-1.0))
        }))
        val target = m.keep(MatOfPoint2f(Point(),Point(w-1.0,0.0),Point(w-1.0,h-1.0),Point(0.0,h-1.0)))
        val transform = m.keep(Imgproc.getPerspectiveTransform(corners,target))
        return m.mat().also { Imgproc.warpPerspective(src,it,transform,Size(w.toDouble(),h.toDouble()),
            Imgproc.INTER_CUBIC,Core.BORDER_REPLICATE) }
    }

    fun rectify(input: Bitmap, q: FloatArray): Bitmap {
        if (q.contentEquals(Perspective.FULL)) return input
        return Mats().use { m ->
            val src = m.mat()
            Utils.bitmapToMat(input,src)
            fun distance(a: Int,b: Int) = hypot((q[2*a]-q[2*b])*input.width,(q[2*a+1]-q[2*b+1])*input.height)
            val w = max(distance(0,1),distance(2,3)).roundToInt().coerceAtLeast(2)
            val h = max(distance(1,2),distance(3,0)).roundToInt().coerceAtLeast(2)
            val flat = warp(src,q,w,h,m)
            Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888).also { Utils.matToBitmap(flat,it) }
        }
    }

    data class Output(val bitmap: Bitmap,val fallback: Boolean,val binary: Boolean)

    fun enhance(input: Bitmap, filter: ScanFilter): Output = Mats().use { m ->
        if (filter == ScanFilter.ORIGINAL) return@use Output(input,false,false)
        val rgba = m.mat()
        Utils.bitmapToMat(input,rgba)
        val gray = m.mat()
        Imgproc.cvtColor(rgba,gray,Imgproc.COLOR_RGBA2GRAY)
        val reduced = m.mat()
        Imgproc.resize(gray,reduced,Size(max(1,gray.cols()/24).toDouble(),max(1,gray.rows()/24).toDouble()),0.0,0.0,Imgproc.INTER_AREA)
        val kernel = m.keep(Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE,Size(9.0,9.0)))
        Imgproc.morphologyEx(reduced,reduced,Imgproc.MORPH_CLOSE,kernel)
        Imgproc.GaussianBlur(reduced,reduced,Size(5.0,5.0),0.0)
        val background = m.mat()
        Imgproc.resize(reduced,background,gray.size(),0.0,0.0,Imgproc.INTER_LINEAR)
        Core.max(background,Scalar(45.0),background)
        val normalized = m.mat()
        Core.divide(gray,background,normalized,245.0)
        var fallback = false
        var binary = false
        val out = when {
            filter.isDocumentBw || filter == ScanFilter.BW -> {
                val result = m.mat()
                val block = ((min(gray.rows(),gray.cols())/70).coerceIn(9,99) or 1)
                Imgproc.adaptiveThreshold(normalized,result,255.0,Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,Imgproc.THRESH_BINARY,block,8.0)
                if (filter == ScanFilter.DOCUMENT_BW) {
                    val fine = m.mat()
                    Imgproc.Laplacian(normalized,fine,CvType.CV_16S)
                    val peaks = m.mat()
                    Core.compare(fine,Scalar(26.0),peaks,Core.CMP_GT)
                    val count = Core.countNonZero(peaks)
                    Core.bitwise_and(peaks,result,peaks)
                    fallback = count > 16 && Core.countNonZero(peaks) > count * 0.15
                }
                binary = !fallback
                if (fallback) normalized else result
            }
            filter == ScanFilter.GRAY -> normalized
            else -> {
                val channel = m.mat()
                for (i in 0..2) {
                    Core.extractChannel(rgba,channel,i)
                    Core.divide(channel,background,channel,245.0)
                    Core.insertChannel(channel,rgba,i)
                }
                rgba
            }
        }
        Output(Bitmap.createBitmap(input.width,input.height,Bitmap.Config.ARGB_8888).also { Utils.matToBitmap(out,it) },fallback,binary)
    }
}
