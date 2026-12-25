package io.github.karlagathon.signumpdf.scan

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.io.File
import java.nio.FloatBuffer

/**
 * 1.7.4 (owner 25.12.2026): a bent or folded page is laid flat, only when the owner asks for it. UVDoc (MIT,
 * tanguymagne/UVDoc) looks at a small picture of the photo and answers with a coarse net of 31 x 45 points: where on the
 * photo each place of the flat page is to be found. The full photo is then read through that net; no letter is drawn by the model.
 */
object Flatten174 {
    const val ASSET = "models/uvdoc.onnx"
    private const val IN_W = 488
    private const val IN_H = 712
    const val GRID_W = 31
    const val GRID_H = 45

    /** for tests on the debug build, which does not carry the release models */
    @Volatile var testModel: String? = null

    private val nets = object : LinkedHashMap<String, FloatArray>(16, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, FloatArray>?) = size > 64
    }

    /** where the net of [key] is remembered; asked once per page, however many looks and sizes follow */
    @Synchronized fun net(context: Context, key: String, photo: () -> Bitmap): FloatArray {
        nets[key]?.let { return it }
        val image = photo()
        val began = android.os.SystemClock.elapsedRealtime()
        val values = try { ask(context, image) } finally { image.recycle() }
        io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("FLATTEN_${android.os.SystemClock.elapsedRealtime() - began}ms")
        nets[key] = values
        return values
    }

    private fun ask(context: Context, input: Bitmap): FloatArray {
        check(OpenCvScanner.initialize())
        val rgba = Mat(); val rgb = Mat(); val small = Mat()
        try {
            Utils.bitmapToMat(input, rgba)
            Imgproc.cvtColor(rgba, rgb, Imgproc.COLOR_RGBA2RGB)
            Imgproc.resize(rgb, small, Size(IN_W.toDouble(), IN_H.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
            val bytes = ByteArray(IN_W * IN_H * 3).also { small.get(0, 0, it) }
            val planes = FloatArray(IN_W * IN_H * 3)
            for (i in 0 until IN_W * IN_H) for (c in 0 until 3) planes[c * IN_W * IN_H + i] = (bytes[i * 3 + c].toInt() and 255) / 255f
            val model = testModel?.let { File(it).readBytes() } ?: context.assets.open(ASSET).use { it.readBytes() }
            val env = OrtEnvironment.getEnvironment()
            OrtSession.SessionOptions().use { options ->
                options.setIntraOpNumThreads(4)
                env.createSession(model, options).use { session ->
                    OnnxTensor.createTensor(env, FloatBuffer.wrap(planes), longArrayOf(1, 3, IN_H.toLong(), IN_W.toLong())).use { tensor ->
                        session.run(mapOf(session.inputNames.first() to tensor)).use { answer ->
                            val out = (answer[0] as OnnxTensor).floatBuffer
                            require(out.remaining() == 2 * GRID_W * GRID_H)
                            val values = FloatArray(out.remaining()).also { out.get(it) }
                            require(values.all { it.isFinite() })
                            return values
                        }
                    }
                }
            }
        } finally { rgba.release(); rgb.release(); small.release() }
    }

    /** one row of the flat page: where on the photo (in its pixels) every point of the row is read */
    fun row(net: FloatArray, y: Int, outW: Int, outH: Int, inW: Int, inH: Int, xs: FloatArray, ys: FloatArray) {
        val gy = if (outH > 1) y * (GRID_H - 1f) / (outH - 1) else 0f
        val y0 = gy.toInt().coerceIn(0, GRID_H - 2); val fy = gy - y0
        for (x in 0 until outW) {
            val gx = if (outW > 1) x * (GRID_W - 1f) / (outW - 1) else 0f
            val x0 = gx.toInt().coerceIn(0, GRID_W - 2); val fx = gx - x0
            val a = y0 * GRID_W + x0
            fun at(o: Int): Float {
                val top = net[o + a] + (net[o + a + 1] - net[o + a]) * fx
                val low = net[o + a + GRID_W] + (net[o + a + GRID_W + 1] - net[o + a + GRID_W]) * fx
                return top + (low - top) * fy
            }
            xs[x] = (at(0) + 1f) / 2f * (inW - 1)
            ys[x] = (at(GRID_W * GRID_H) + 1f) / 2f * (inH - 1)
        }
    }

    /** [photo] read through the net into a flat page of [w] x [h] */
    fun apply(photo: Bitmap, net: FloatArray, w: Int, h: Int): Bitmap {
        check(OpenCvScanner.initialize())
        val source = Mat(); val mapX = Mat(h, w, CvType.CV_32FC1); val mapY = Mat(h, w, CvType.CV_32FC1); val out = Mat()
        try {
            Utils.bitmapToMat(photo, source)
            val xs = FloatArray(w); val ys = FloatArray(w)
            for (y in 0 until h) { row(net, y, w, h, photo.width, photo.height, xs, ys); mapX.put(y, 0, xs); mapY.put(y, 0, ys) }
            Imgproc.remap(source, out, mapX, mapY, Imgproc.INTER_LINEAR, org.opencv.core.Core.BORDER_REPLICATE, org.opencv.core.Scalar(0.0))
            return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { Utils.matToBitmap(out, it) }
        } finally { source.release(); mapX.release(); mapY.release(); out.release() }
    }

    /** the part of the photo the net is asked about: round the four corners, with a little of the table left */
    fun frame(crop: FloatArray, margin: Float = .05f): FloatArray {
        val x = FloatArray(4) { crop[it * 2] }; val y = FloatArray(4) { crop[it * 2 + 1] }
        val mx = (x.max() - x.min()) * margin; val my = (y.max() - y.min()) * margin
        return floatArrayOf((x.min() - mx).coerceAtLeast(0f), (y.min() - my).coerceAtLeast(0f),
            (x.max() + mx).coerceAtMost(1f), (y.max() + my).coerceAtMost(1f))
    }
}
