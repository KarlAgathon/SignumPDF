package io.github.karlagathon.signumpdf.scan

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession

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

    /**
     * 1.2.9 crash guard: a one-byte marker is 1 while the model runs. If the app ever dies inside the model (a
     * native crash cannot be caught), the marker is still 1 at the next start — the model is then switched off for
     * good on this phone and the classic scanner (as in 1.2.7) is used. The marker survives a crashed process.
     */
    private val dir get() = java.io.File(io.github.karlagathon.signumpdf.ui.App.appCtx.filesDir, "model-guard").apply { mkdirs() }
    private var marker: java.io.RandomAccessFile? = null

    /** off when it crashed here before (or the owner's switch is off) */
    val enabled: Boolean get() = !failed && io.github.karlagathon.signumpdf.data.Prefs.scanEdgeModel && !java.io.File(dir, "disabled").exists()
    /** switched off by itself after a crash inside the model */
    val crashedOff: Boolean get() = java.io.File(dir, "disabled").exists()

    private fun mark(busy: Boolean) {
        runCatching { marker?.let { it.seek(0); it.write(if (busy) 1 else 0) } }
    }

    class Result(val corners: FloatArray, val score: Float)

    private fun session(): OrtSession? {
        if (!enabled) return null
        val ready = session
        if (ready != null) return ready
        synchronized(this) {
            val again = session
            if (again != null) return again
            return try {
                val guard = java.io.File(dir, "busy")
                if (guard.exists() && guard.length() > 0 && guard.readBytes()[0].toInt() == 1) {
                    // the last run died inside the model: never again on this phone
                    java.io.File(dir, "disabled").writeText("crashed in the model")
                    failed = true
                    return null
                }
                marker = java.io.RandomAccessFile(guard, "rw").also { it.setLength(1); it.seek(0); it.write(0) }
                val bytes: ByteArray = io.github.karlagathon.signumpdf.ui.App.appCtx.assets.open("models/doccornernet_lean.onnx").use { it.readBytes() }
                val env: OrtEnvironment = OrtEnvironment.getEnvironment()
                val options = OrtSession.SessionOptions()
                // one thread, no spinning: the camera analysis and the capture never run the model at the same time
                options.setIntraOpNumThreads(1)
                options.setInterOpNumThreads(1)
                runCatching { options.addConfigEntry("session.intra_op.allow_spinning", "0") }
                mark(true)
                val created: OrtSession = env.createSession(bytes, options)
                mark(false)
                session = created
                created
            } catch (t: Throwable) {
                mark(false)
                failed = true
                null
            }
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

    @Synchronized
    fun detect(rgb: IntArray, w: Int, h: Int): Result? {
        if (w < 32 || h < 32 || rgb.size != w * h) return null
        val s: OrtSession = session() ?: return null
        val data = input(rgb, w, h)
        val direct = java.nio.ByteBuffer.allocateDirect(data.size * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()
        direct.put(data); direct.rewind()
        var tensor: OnnxTensor? = null
        var out: OrtSession.Result? = null
        return try {
            val env: OrtEnvironment = OrtEnvironment.getEnvironment()
            val shape = longArrayOf(1L, SIZE.toLong(), SIZE.toLong(), 3L)
            val t: OnnxTensor = OnnxTensor.createTensor(env, direct, shape)
            mark(true)
            tensor = t
            val inputs: Map<String, OnnxTensor> = mapOf(s.inputNames.first() to t)
            val result: OrtSession.Result = s.run(inputs)
            mark(false)
            out = result
            var coords: FloatArray? = null
            var logit = 0f
            for (i in 0 until result.size()) {
                val value: Any? = result.get(i).value
                val rows = value as? Array<*> ?: continue
                val row = rows.firstOrNull() as? FloatArray ?: continue
                if (row.size == 8) coords = row else if (row.size == 1) logit = row[0]
            }
            val c = coords
            if (c == null) null
            else Result(FloatArray(8) { c[it].coerceIn(0f, 1f) }, (1.0 / (1.0 + kotlin.math.exp(-logit.toDouble()))).toFloat())
        } catch (t: Throwable) {
            null
        } finally {
            mark(false)
            runCatching { out?.close() }
            runCatching { tensor?.close() }
        }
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
