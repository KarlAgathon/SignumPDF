package io.github.karlagathon.signumpdf.scan

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.opencv.photo.Photo
import kotlin.math.max

/**
 * 1.7.3 (owner 25.12.2026, his folder with a black band at the foot): a large, solid, sharply edged dark band along an edge is
 * print, not shadow. The paper level there is taken from the paper around it, so the band stays dark instead of being bleached.
 * Deliberately narrow: at least 3 % of the page, nearly a full rectangle, at least 70 % of one side long, touching the border,
 * much darker than the paper, with light paper right beside it. A page without such a band is not changed by a single pixel.
 */
internal object PrintedBand {
    fun keep(gray: Mat, colour: Mat, level: Mat) {
        val owned = ArrayList<Mat>()
        fun mat() = Mat().also(owned::add)
        try {
            val k = 400.0 / max(gray.rows(), gray.cols())
            if (k >= 1.0) return
            val small = mat(); Imgproc.resize(gray, small, Size(), k, k, Imgproc.INTER_AREA); Imgproc.medianBlur(small, small, 3)
            val w = small.cols(); val h = small.rows()
            val values = ByteArray(w * h).also { small.get(0, 0, it) }
            val paper = percentile(values, null, 0.8)
            val dark = mat(); Imgproc.threshold(small, dark, 0.45 * paper, 255.0, Imgproc.THRESH_BINARY_INV)
            // a red or blue band is not as dark as a black one, but far more colourful than any shadow on paper
            val tiny = mat(); Imgproc.resize(colour, tiny, small.size(), 0.0, 0.0, Imgproc.INTER_AREA)
            val rgb = mat(); Imgproc.cvtColor(tiny, rgb, Imgproc.COLOR_RGBA2RGB); Imgproc.medianBlur(rgb, rgb, 3)
            val hsv = mat(); Imgproc.cvtColor(rgb, hsv, Imgproc.COLOR_RGB2HSV)
            val saturation = mat(); Core.extractChannel(hsv, saturation, 1)
            val strong = mat(); Imgproc.threshold(saturation, strong, 120.0, 255.0, Imgproc.THRESH_BINARY)
            val below = mat(); Imgproc.threshold(small, below, 0.75 * paper, 255.0, Imgproc.THRESH_BINARY_INV)
            Core.bitwise_and(strong, below, strong); Core.bitwise_or(dark, strong, dark)
            val nine = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(9.0, 9.0)).also(owned::add)
            Imgproc.morphologyEx(dark, dark, Imgproc.MORPH_CLOSE, nine)
            // thin things that only touch the band (lines of text near it) are cut off again
            val eleven = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(11.0, 11.0)).also(owned::add)
            Imgproc.morphologyEx(dark, dark, Imgproc.MORPH_OPEN, eleven)
            val labels = mat(); val stats = mat(); val centres = mat()
            val count = Imgproc.connectedComponentsWithStats(dark, labels, stats, centres, 8, CvType.CV_32S)
            val of = IntArray(w * h).also { labels.get(0, 0, it) }
            val found = ByteArray(w * h); var any = false
            val inner = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(7.0, 7.0)).also(owned::add)
            val outer = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(13.0, 13.0)).also(owned::add)
            for (i in 1 until count) {
                val s = IntArray(5).also { stats.get(i, 0, it) }
                val (x, y, bw, bh, area) = s
                if (area < 0.03 * w * h || area > 0.4 * w * h || area < 0.75 * bw * bh) continue
                if (bw < 0.7 * w && bh < 0.7 * h) continue
                if (x > 2 && y > 2 && x + bw < w - 2 && y + bh < h - 2) continue
                val part = ByteArray(w * h) { if (of[it] == i) 255.toByte() else 0 }
                val one = mat(); one.create(h, w, CvType.CV_8U); one.put(0, 0, part)
                val near = mat(); Imgproc.dilate(one, near, inner)
                val far = mat(); Imgproc.dilate(one, far, outer); Core.subtract(far, near, far)
                val ring = ByteArray(w * h).also { far.get(0, 0, it) }
                if (ring.all { it.toInt() == 0 } || percentile(values, ring, 0.5) < 0.65 * paper) continue
                for (p in part.indices) if (part[p].toInt() != 0) found[p] = 255.toByte()
                any = true
            }
            if (!any) return
            val mask = mat(); mask.create(h, w, CvType.CV_8U); mask.put(0, 0, found)
            Imgproc.dilate(mask, mask, nine)
            val smallLevel = mat(); Imgproc.resize(level, smallLevel, Size(w.toDouble(), h.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
            val filled = mat(); Photo.inpaint(smallLevel, mask, filled, 5.0, Photo.INPAINT_TELEA)
            val bigFill = mat(); Imgproc.resize(filled, bigFill, level.size(), 0.0, 0.0, Imgproc.INTER_LINEAR)
            val bigMask = mat(); Imgproc.resize(mask, bigMask, level.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
            bigFill.copyTo(level, bigMask)
        } finally { owned.forEach { it.release() } }
    }

    private fun percentile(values: ByteArray, only: ByteArray?, share: Double): Int {
        val histogram = IntArray(256); var n = 0
        for (i in values.indices) if (only == null || only[i].toInt() != 0) { histogram[values[i].toInt() and 255]++; n++ }
        var seen = 0
        for (v in 0..255) { seen += histogram[v]; if (seen >= n * share) return v }
        return 255
    }
}
