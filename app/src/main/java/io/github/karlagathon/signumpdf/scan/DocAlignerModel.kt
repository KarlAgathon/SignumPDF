package io.github.karlagathon.signumpdf.scan

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import java.nio.FloatBuffer
import java.security.MessageDigest

/**
 * 1.3.7 beta.23 — DocAligner (DocsaidLab, Apache-2.0), heatmap corner model fastvit_t8_h_e_bifpn_256.
 * One 256 x 256 RGB picture in, four 128 x 128 heatmaps out (top-left, top-right, bottom-right, bottom-left).
 * Each corner is the confidence-weighted centre of its brightest heatmap blob. Owner test 14.12.2026: correct
 * corners on carpet, dim light, grey card on a dark laptop and white card on white paper.
 * The weights are staged at build time from the authors' download (never in Git) and checked by SHA-256.
 */
object DocAlignerModel {
    private const val ASSET = "models/docaligner_fastvit_t8.onnx"
    private const val SHA256 = "950070fd4a46e25d46db7c35d0ed77612d9063f70d4543c7c504f0da6a943a89"
    private const val SIZE = 256
    private const val MAP = 128
    private var attempted = false
    private var session: OrtSession? = null

    /** corners TL, TR, BR, BL normalised to 0..1, and the weakest corner's confidence (0..1) */
    data class Result(val corners: FloatArray, val confidence: Float)

    val available: Boolean get() = session != null

    /** beta.28 (speed): load and check the 13 MB model when the camera opens, not on the first frame or capture */
    @Synchronized
    fun prepare(context: Context) {
        try { load(context) } catch (e: Throwable) { Log.w("SignumDocAligner", "Corner model unavailable: ${e.javaClass.simpleName}"); session = null }
    }

    /** 1.5.8: gives the memory back; the next use loads the model again */
    @Synchronized fun release() { runCatching { session?.close() }; session = null; attempted = false }

    private fun load(context: Context) {
        if (attempted) return
        attempted = true
        val bytes = try { context.assets.open(ASSET).use { it.readBytes() } } catch (_: java.io.FileNotFoundException) { return }
        require(MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) } == SHA256)
        session = OrtEnvironment.getEnvironment().createSession(bytes, OrtSession.SessionOptions().apply { setIntraOpNumThreads(2) })
    }

    @Synchronized
    fun detect(context: Context, image: Bitmap): Result? = io.github.karlagathon.signumpdf.diagnostics.Diag2.exec("docaligner") { detect0(context, image) }

    @Synchronized
    private fun detect0(context: Context, image: Bitmap): Result? = try {
        load(context)
        session?.let { run(it, image) }
    } catch (_: java.io.FileNotFoundException) {
        null
    } catch (e: Throwable) {
        Log.w("SignumDocAligner", "Corner model unavailable: ${e.javaClass.simpleName}")
        session = null
        null
    }

    private fun run(s: OrtSession, image: Bitmap): Result? {
        val small = Bitmap.createScaledBitmap(image, SIZE, SIZE, true)
        val px = IntArray(SIZE * SIZE).also { small.getPixels(it, 0, SIZE, 0, 0, SIZE, SIZE) }
        if (small !== image) small.recycle()
        val input = FloatBuffer.allocate(3 * SIZE * SIZE)
        for (c in 0..2) { val shift = 16 - 8 * c; for (p in px) input.put(((p shr shift) and 255) / 255f) }
        input.rewind()
        val env = OrtEnvironment.getEnvironment()
        OnnxTensor.createTensor(env, input, longArrayOf(1, 3, SIZE.toLong(), SIZE.toLong())).use { tensor ->
            s.run(mapOf(s.inputNames.first() to tensor)).use { out ->
                @Suppress("UNCHECKED_CAST")
                val maps = (out[0].value as Array<Array<Array<FloatArray>>>)[0]
                return decode(maps)
            }
        }
    }

    /** pure: heatmaps [4][H][W] -> corners; null when a corner is missing */
    internal fun decode(maps: Array<Array<FloatArray>>): Result? {
        if (maps.size < 4) return null
        val h = maps[0].size; val w = maps[0][0].size
        val corners = FloatArray(8)
        var weakest = 1f
        for (k in 0 until 4) {
            val m = maps[k]
            var best = -1f; var by = 0; var bx = 0
            for (y in 0 until h) for (x in 0 until w) if (m[y][x] > best) { best = m[y][x]; by = y; bx = x }
            if (best < 0.15f) return null
            // weighted centre of the blob around the peak (values above half of the peak, 9 x 9 window)
            val cut = best * 0.5f
            var sw = 0.0; var sx = 0.0; var sy = 0.0
            for (y in (by - 4).coerceAtLeast(0)..(by + 4).coerceAtMost(h - 1))
                for (x in (bx - 4).coerceAtLeast(0)..(bx + 4).coerceAtMost(w - 1)) {
                    val v = m[y][x]; if (v >= cut) { sw += v; sx += v * x; sy += v * y }
                }
            corners[2 * k] = ((sx / sw + 0.5) / w).toFloat().coerceIn(0f, 1f)
            corners[2 * k + 1] = ((sy / sw + 0.5) / h).toFloat().coerceIn(0f, 1f)
            weakest = minOf(weakest, best)
        }
        return Result(corners, weakest)
    }
}
