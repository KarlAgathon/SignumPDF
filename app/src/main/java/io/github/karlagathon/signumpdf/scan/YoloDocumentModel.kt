package io.github.karlagathon.signumpdf.scan

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.opencv.android.Utils
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.dnn.Dnn
import org.opencv.dnn.Net
import org.opencv.imgproc.Imgproc
import java.security.MessageDigest
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** A coarse region proposal for locally provisioned PageScan weights. OpenCV still finds the edges. */
internal object YoloDocumentModel {
    private const val ASSET = "models/yolo_doc_v1.onnx"
    private const val INPUT = 960
    private const val ANCHORS = 18_900
    private const val LENGTH = 10_814_034
    private const val SHA256 = "ff0764cfadd1b69c9eabb9a60b99e0e78532e73299b220ae10b7f5f1fcee5083"
    private var attempted = false
    // OpenCV's Java Net has no close API. Reuse this network for the lifetime of the process.
    private var net: Net? = null

    data class Region(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width get() = right - left
        val height get() = bottom - top

        fun toImage(corners: FloatArray, imageW: Int, imageH: Int) = FloatArray(8) { i ->
            if (i % 2 == 0) (left + corners[i] * (width - 1)) / (imageW - 1)
            else (top + corners[i] * (height - 1)) / (imageH - 1)
        }
    }

    @Synchronized
    fun region(context: Context, image: Bitmap): Region? = io.github.karlagathon.signumpdf.diagnostics.Diag2.exec("yolo_doc") { region0(context, image) }

    private fun region0(context: Context, image: Bitmap): Region? = try {
        if (!attempted) {
            attempted = true
            val bytes = context.assets.open(ASSET).use { it.readBytes() }
            require(bytes.size == LENGTH &&
                MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) } == SHA256)
            val model = MatOfByte()
            try {
                model.alloc(bytes.size)
                model.put(0, 0, bytes)
                net = Dnn.readNetFromONNX(model).takeUnless { it.empty() }
            } finally { model.release() }
        }
        net?.let { infer(it, image) }
    } catch (_: java.io.FileNotFoundException) {
        null
    } catch (e: RuntimeException) {
        Log.w("SignumYolo", "Document region unavailable: ${e.javaClass.simpleName}")
        net = null
        null
    } catch (e: LinkageError) {
        Log.w("SignumYolo", "OpenCV DNN unavailable: ${e.javaClass.simpleName}")
        net = null
        null
    }

    fun refine(context: Context, image: Bitmap, profile: OpenCvScanner.Profile, fairScan: FairScanModel?): OpenCvScanner.Detection? {
        val box = region(context, image) ?: return null
        val pixels = IntArray(box.width * box.height)
        image.getPixels(pixels, 0, box.width, box.left, box.top, box.width, box.height)
        return refineRegion(box, pixels, image.width, image.height, profile, fairScan)
    }

    fun refineRegion(box: Region, pixels: IntArray, w: Int, h: Int, profile: OpenCvScanner.Profile,
                     fairScan: FairScanModel?, detectFlashGlare: Boolean = false): OpenCvScanner.Detection? {
        val result = OpenCvScanner.analyze(QuadDetector.luminance(pixels), box.width, box.height,
            pixels, profile, fairScan?.mask(pixels, box.width, box.height), detectFlashGlare)
        val corners = result.corners ?: return null
        return result.copy(corners = box.toImage(corners, w, h))
    }

    private fun infer(engine: Net, image: Bitmap): Region? {
        val ratio = INPUT.toDouble() / maxOf(image.width, image.height)
        val width = (image.width * ratio).roundToInt().coerceAtLeast(1)
        val height = (image.height * ratio).roundToInt().coerceAtLeast(1)
        val left = (INPUT - width) / 2
        val top = (INPUT - height) / 2
        val scaled = Bitmap.createScaledBitmap(image, width, height, true)
        val rgba = Mat()
        val canvas = Mat(INPUT, INPUT, CvType.CV_8UC3, Scalar(114.0, 114.0, 114.0))
        val content = canvas.submat(Rect(left, top, width, height))
        try {
            Utils.bitmapToMat(scaled, rgba)
            Imgproc.cvtColor(rgba, content, Imgproc.COLOR_RGBA2RGB)
            val input = Dnn.blobFromImage(canvas, 1.0 / 255, Size(INPUT.toDouble(), INPUT.toDouble()))
            try {
                engine.setInput(input)
                val output = engine.forward()
                try {
                    if (output.dims() != 3 || output.size(0) != 1 || output.size(1) != 5 ||
                        output.size(2) != ANCHORS || output.type() != CvType.CV_32FC1) return null
                    val values = FloatArray(5 * ANCHORS)
                    if (output.get(intArrayOf(0, 0, 0), values) != values.size * Float.SIZE_BYTES) return null
                    return regionFromOutput(values, image.width, image.height)
                } finally { output.release() }
            } finally { input.release() }
        } finally {
            content.release()
            canvas.release()
            rgba.release()
            if (scaled !== image) scaled.recycle()
        }
    }

    internal fun regionFromOutput(values: FloatArray, w: Int, h: Int): Region? {
        if (values.size != 5 * ANCHORS || w <= 16 || h <= 16) return null
        var best = -1
        var confidence = 0.25f
        for (i in 0 until ANCHORS) {
            val score = values[4 * ANCHORS + i]
            if (score.isFinite() && score >= confidence && score <= 1f) {
                best = i
                confidence = score
            }
        }
        if (best < 0) return null
        val x = values[best]
        val y = values[best + ANCHORS]
        val width = values[best + 2 * ANCHORS]
        val height = values[best + 3 * ANCHORS]
        if (!x.isFinite() || !y.isFinite() || !width.isFinite() || !height.isFinite() ||
            width !in 1f..INPUT.toFloat() || height !in 1f..INPUT.toFloat()) return null
        val ratio = INPUT.toDouble() / maxOf(w, h)
        val left = (INPUT - (w * ratio).roundToInt()) / 2
        val top = (INPUT - (h * ratio).roundToInt()) / 2
        val region = Region(
            floor((x - width * .65 - left) / ratio).toInt().coerceIn(0, w),
            floor((y - height * .65 - top) / ratio).toInt().coerceIn(0, h),
            ceil((x + width * .65 - left) / ratio).toInt().coerceIn(0, w),
            ceil((y + height * .65 - top) / ratio).toInt().coerceIn(0, h),
        )
        return region.takeIf { it.width > 16 && it.height > 16 && it.width.toDouble() * it.height < .95 * w * h }
    }
}
