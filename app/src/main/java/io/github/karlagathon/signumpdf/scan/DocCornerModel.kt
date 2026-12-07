package io.github.karlagathon.signumpdf.scan

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer

/**
 * 1.2.8 — on-device document corner model (DocCornerNet LEAN, MIT, ~1.8 MB, offline). It looks at the whole picture
 * the way the big scanner apps do and finds the four corners of a page, ID card or passport also on a busy or grey
 * background and with the phone held at an angle, where classic edge search struggles. OpenCV then refines the
 * corners on the full photo. Nothing leaves the phone.
 *
 * Input: upright RGB pixels; output: corners normalized 0..1 (TL, TR, BR, BL) and the probability that a document is
 * in the picture. Any failure (old device, missing runtime) returns null and the classic detector is used.
 */
object DocCornerModel {
    const val SIZE = 224
    private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val STD = floatArrayOf(0.229f, 0.224f, 0.225f)

    @Volatile private var session: OrtSession? = null
    @Volatile private var failed = false

    class Result(val corners: FloatArray, val score: Float)

    private fun session(): OrtSession? {
        if (failed) return null
        session?.let { return it }
        return synchronized(this) {
            session ?: runCatching {
                val bytes = io.github.karlagathon.signumpdf.App.appCtx.assets.open("models/doccornernet_lean.onnx").use { it.readBytes() }
                val env = OrtEnvironment.getEnvironment()
                val options = OrtSession.SessionOptions().apply { setIntraOpNumThreads(2) }
                env.createSession(bytes, options)
            }.onFailure { failed = true }.getOrNull().also { session = it }
        }
    }

    /**
     * NHWC float tensor of the picture stretched to 224 × 224, ImageNet-normalized — the model's input. Each cell
     * is the average of the source pixels it covers (like a smooth downscale), so fine texture does not alias.
     */
    fun input(rgb: IntArray, w: Int, h: Int): FloatArray {
        val out = FloatArray(SIZE * SIZE * 3)
        for (y in 0 until SIZE) {
            val ya = (y.toLong() * h / SIZE).toInt(); val yb = maxOf(ya + 1, ((y + 1).toLong() * h / SIZE).toInt())
            for (x in 0 until SIZE) {
                val xa = (x.toLong() * w / SIZE).toInt(); val xb = maxOf(xa + 1, ((x + 1).toLong() * w / SIZE).toInt())
                var r = 0L; var g = 0L; var bl = 0L; var n = 0
                for (yy in ya until minOf(yb, h)) for (xx in xa until minOf(xb, w)) {
                    val c = rgb[yy * w + xx]; r += (c shr 16) and 255; g += (c shr 8) and 255; bl += c and 255; n++
                }
                val o = (y * SIZE + x) * 3
                val k = 1f / (255f * maxOf(1, n))
                out[o] = (r * k - MEAN[0]) / STD[0]; out[o + 1] = (g * k - MEAN[1]) / STD[1]; out[o + 2] = (bl * k - MEAN[2]) / STD[2]
            }
        }
        return out
    }

    fun detect(rgb: IntArray, w: Int, h: Int): Result? {
        if (w < 32 || h < 32 || rgb.size != w * h) return null
        val s = session() ?: return null
        return runCatching {
            val env = OrtEnvironment.getEnvironment()
            OnnxTensor.createTensor(env, FloatBuffer.wrap(input(rgb, w, h)), longArrayOf(1, SIZE.toLong(), SIZE.toLong(), 3)).use { tensor ->
                s.run(mapOf(s.inputNames.first() to tensor)).use { out ->
                    var coords: FloatArray? = null; var logit = 0f
                    for (entry in out) {
                        val v = entry.value.value
                        @Suppress("UNCHECKED_CAST")
                        val row = (v as? Array<FloatArray>)?.firstOrNull() ?: continue
                        if (row.size == 8) coords = row else if (row.size == 1) logit = row[0]
                    }
                    val c = coords ?: return@use null
                    Result(FloatArray(8) { c[it].coerceIn(0f, 1f) }, (1.0 / (1.0 + kotlin.math.exp(-logit.toDouble()))).toFloat())
                }
            }
        }.getOrNull()
    }

    /**
     * The model's corners are used when it is sure there is a document and the four corners form a sensible
     * convex outline of a reasonable size (not a speck, not the whole frame edge to edge).
     */
    fun usable(r: Result?, minArea: Float = 0.02f): FloatArray? {
        if (r == null || r.score < 0.6f) return null
        val q = r.corners
        if (!CropGeometry.valid(q)) return null
        val area = CropDecision.area(q)
        return q.takeIf { area in minArea..0.97f }
    }
}
