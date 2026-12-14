package io.github.karlagathon.signumpdf.scan

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfInt
import org.opencv.core.Size
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import java.io.File

/**
 * 1.12 optional HDR (owner 14.12.2026): three photos of the same page at −1 / 0 / +1 EV become one page where the
 * bright paper keeps its texture under strong light and the dark corners keep their print in a shadow.
 *
 * Only real pixels of the three photos are mixed — nothing is drawn, sharpened or guessed (rule 14.12.2026:
 * the scan must reproduce exactly what is on the paper):
 *  1. the photos are aligned by translation (median-threshold bitmaps, OpenCV AlignMTB);
 *  2. each photo gets a weight per area for how well exposed it is (close to mid-grey, not clipped), computed at a
 *     quarter of the size and smoothed, so the mix changes slowly and makes no edges of its own;
 *  3. the result is the weighted mean of the three photos.
 * If the hand moved too much between the shots (alignment shift over 3 % of the width), the middle photo is
 * kept as it is.
 */
object HdrMerge {
    fun merge(files: List<File>, out: File, quality: Int = 97): Boolean {
        if (files.size < 2) return false
        val imgs = files.map { Imgcodecs.imread(it.absolutePath, Imgcodecs.IMREAD_COLOR or Imgcodecs.IMREAD_IGNORE_ORIENTATION) }
        try {
            if (imgs.any { it.empty() } || imgs.map { it.size() }.distinct().size != 1) return false
            val ref = imgs[imgs.size / 2]
            // 1) align every photo to the middle one (translation only)
            val align = org.opencv.photo.Photo.createAlignMTB(6, 4, true)
            val refGray = Mat(); Imgproc.cvtColor(ref, refGray, Imgproc.COLOR_BGR2GRAY)
            val aligned = imgs.mapIndexed { i, m ->
                if (m === ref) m else {
                    val g = Mat(); Imgproc.cvtColor(m, g, Imgproc.COLOR_BGR2GRAY)
                    val shift = align.calculateShift(refGray, g)
                    g.release()
                    if (kotlin.math.abs(shift.x) > m.cols() * 0.03 || kotlin.math.abs(shift.y) > m.rows() * 0.03) {
                        refGray.release(); return false
                    }
                    val moved = Mat(); align.shiftMat(m, moved, shift); moved
                }
            }
            refGray.release()
            // 2) weights at a quarter of the size: well-exposedness exp(-(v-0.5)^2 / 0.08), no clipped pixels
            val small = Size(ref.cols() / 4.0, ref.rows() / 4.0)
            val weights = aligned.map { m ->
                val g = Mat(); Imgproc.cvtColor(m, g, Imgproc.COLOR_BGR2GRAY)
                val s = Mat(); Imgproc.resize(g, s, small, 0.0, 0.0, Imgproc.INTER_AREA); g.release()
                val f = Mat(); s.convertTo(f, CvType.CV_32F, 1.0 / 255.0); s.release()
                Core.subtract(f, org.opencv.core.Scalar(0.5), f)
                Core.multiply(f, f, f)
                Core.multiply(f, org.opencv.core.Scalar(-1.0 / 0.08), f)
                Core.exp(f, f)
                Core.add(f, org.opencv.core.Scalar(1e-4), f)
                Imgproc.GaussianBlur(f, f, Size(0.0, 0.0), small.width / 40.0)
                f
            }
            val sum = Mat.zeros(weights[0].size(), CvType.CV_32F)
            weights.forEach { Core.add(sum, it, sum) }
            // 3) weighted mean at full size: each weight scaled to 0..255, enlarged, applied per photo, added up
            val result = Mat.zeros(ref.size(), ref.type())
            weights.forEachIndexed { i, w ->
                Core.divide(w, sum, w)
                val w8 = Mat(); w.convertTo(w8, CvType.CV_8U, 255.0)
                val big = Mat(); Imgproc.resize(w8, big, ref.size(), 0.0, 0.0, Imgproc.INTER_LINEAR); w8.release()
                val big3 = Mat(); Core.merge(listOf(big, big, big), big3); big.release()
                val part = Mat(); Core.multiply(aligned[i], big3, part, 1.0 / 255.0); big3.release()
                Core.add(result, part, result); part.release()
                w.release()
            }
            sum.release()
            val ok = Imgcodecs.imwrite(out.absolutePath, result, MatOfInt(Imgcodecs.IMWRITE_JPEG_QUALITY, quality))
            result.release()
            aligned.forEach { if (it !in imgs) it.release() }
            // keep the camera's orientation tag: copy EXIF orientation of the middle photo
            if (ok) runCatching {
                val src = androidx.exifinterface.media.ExifInterface(files[files.size / 2].absolutePath)
                val dst = androidx.exifinterface.media.ExifInterface(out.absolutePath)
                src.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION)?.let {
                    dst.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, it); dst.saveAttributes()
                }
            }
            return ok
        } catch (_: Throwable) {
            return false
        } finally {
            imgs.forEach { it.release() }
        }
    }
}
