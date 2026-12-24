package io.github.karlagathon.signumpdf.scan

import org.opencv.calib3d.Calib3d
import org.opencv.core.CvType
import org.opencv.core.DMatch
import org.opencv.core.Mat
import org.opencv.core.MatOfDMatch
import org.opencv.core.MatOfKeyPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.features2d.BFMatcher
import org.opencv.features2d.ORB

/**
 * 1.6.3: do two pictures of the camera show the same page, also when the hand has moved, turned or come nearer in between? Small marks of
 * the print are looked for in both; on the same page they fit together all over it. Pages of one letter share only their heading, so it
 * counts over how much of the picture they fit (measured on a real contract: same page 14 to 20 of 24 fields, other pages at most 9).
 */
internal object SameView163 {
    const val FIELDS = 12

    fun same(a: IntArray, b: IntArray, w: Int, h: Int): Boolean = runCatching { fields(a, b, w, h) >= FIELDS }.getOrDefault(false)

    fun fields(a: IntArray, b: IntArray, w: Int, h: Int): Int {
        val all = ArrayList<Mat>(); fun <T : Mat> keep(m: T): T { all += m; return m }
        val orb = ORB.create(1200, 1.2f, 6, 30, 0, 2, ORB.HARRIS_SCORE, 61, 10)
        try {
            fun grey(v: IntArray): Mat = keep(Mat(h, w, CvType.CV_8UC1)).also { m -> m.put(0, 0, ByteArray(w * h) { v[it].toByte() }) }
            val none = keep(Mat()); val ka = keep(MatOfKeyPoint()); val kb = keep(MatOfKeyPoint()); val da = keep(Mat()); val db = keep(Mat())
            orb.detectAndCompute(grey(a), none, ka, da); orb.detectAndCompute(grey(b), none, kb, db)
            if (da.rows() < 20 || db.rows() < 20) return 0
            val found = keep(MatOfDMatch()); BFMatcher.create(org.opencv.core.Core.NORM_HAMMING, true).match(da, db, found)
            val m: List<DMatch> = found.toList(); if (m.size < 12) return 0
            val pa = ka.toArray(); val pb = kb.toArray(); val from = m.map { pa[it.queryIdx].pt }; val to = m.map { pb[it.trainIdx].pt }
            val fit = keep(Mat()); val turn = keep(Calib3d.findHomography(keep(MatOfPoint2f(*from.toTypedArray<Point>())), keep(MatOfPoint2f(*to.toTypedArray<Point>())), Calib3d.RANSAC, 6.0, fit))
            if (turn.empty() || fit.empty()) return 0
            val hit = HashSet<Int>(); for (i in from.indices) if (fit.get(i, 0)[0] > 0) hit += (from[i].y * 6 / h).toInt().coerceIn(0, 5) * 4 + (from[i].x * 4 / w).toInt().coerceIn(0, 3)
            return hit.size
        } finally { all.forEach { it.release() } }
    }
}
