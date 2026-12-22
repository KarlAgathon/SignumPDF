package io.github.karlagathon.signumpdf.scan

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.util.Log
import java.io.File
import java.nio.FloatBuffer
import java.security.MessageDigest
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * 1.4.6 item 7 (owner 21.12.2026, from his Neural Engine / ATLAS lab): the two detectors that proved best there,
 * ported with the lab's exact input contracts.
 *  - [Lean]: scanic DocCornerNet LEAN (MIT), 1.8 MB — live corners, ~8 ms per frame on his S23 Ultra.
 *  - [Sa24]: DocAligner 1.1.1 FastViT SA24 heatmaps (Apache-2.0), 83 MB — corners right after the capture.
 * Both run FIRST; when they find nothing usable, SIGNUM's existing detectors take over exactly as before. ID cards and
 * passports keep their own path (callers only use these for paper documents). Weights are staged at build time from
 * the authors' downloads and checked by SHA-256, never committed to Git. The user can switch both off in
 * Settings › Scanner (Prefs.atlasDetectors).
 */
object Atlas146 {
    const val LEAN_ASSET = "models/doccornernet_lean.onnx"
    const val LEAN_SHA = "4882f465e4fc57b6b1ade4d50efe0f245fd73e5bb294f74f2d97256ca4fcf48c"
    const val SA24_ASSET = "models/docaligner_fastvit_sa24.onnx"
    const val SA24_SHA = "7f9f5a8935b2eb22b3ee0245d34996063f54562df390d34714af2d76928695bc"
    const val SA24_BYTES = 83_084_930L

    /** corners TL, TR, BR, BL normalised 0..1 and the detector's own confidence (LEAN score; SA24 1f) */
    data class Found(val corners: FloatArray, val score: Float)

    private fun sha(f: File): String = MessageDigest.getInstance("SHA-256").let { md ->
        f.inputStream().use { i -> val b = ByteArray(1 shl 16); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
        md.digest().joinToString("") { "%02x".format(it) }
    }

    /** a file-backed copy in no-backup storage, so the 83 MB model never sits in the Java heap; checked once */
    private fun file(ctx: Context, asset: String, digest: String): File? {
        val dir = File(ctx.noBackupFilesDir, "models146").apply { mkdirs() }
        val out = File(dir, asset.substringAfterLast('/'))
        val ok = File(dir, out.name + ".ok")
        if (out.isFile && ok.isFile && ok.readText() == digest) return out
        val listed = runCatching { ctx.assets.list(asset.substringBeforeLast('/'))?.contains(out.name) == true }.getOrDefault(false)
        if (!listed) return null
        val tmp = File(dir, out.name + ".tmp")
        ctx.assets.open(asset).use { i -> tmp.outputStream().use { i.copyTo(it) } }
        if (sha(tmp) != digest) { tmp.delete(); return null }
        out.delete(); if (!tmp.renameTo(out)) { tmp.delete(); return null }
        ok.writeText(digest)
        return out
    }

    private fun session(path: String): OrtSession = OrtSession.SessionOptions().use { o ->
        o.setIntraOpNumThreads(2); o.setInterOpNumThreads(1)
        OrtEnvironment.getEnvironment().createSession(path, o)
    }

    /** drawn into a side x side picture exactly like the lab's TensorImage (filtered, no letterbox) */
    private fun pixels(src: Bitmap, side: Int): IntArray {
        val b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        try {
            Canvas(b).apply { drawColor(Color.BLACK); drawBitmap(src, Rect(0, 0, src.width, src.height), Rect(0, 0, side, side), Paint(Paint.FILTER_BITMAP_FLAG)) }
            return IntArray(side * side).also { b.getPixels(it, 0, side, 0, 0, side, side) }
        } finally { b.recycle() }
    }

    object Lean {
        private var tried = false
        private var s: OrtSession? = null
        private val mean = floatArrayOf(.485f, .456f, .406f)
        private val dev = floatArrayOf(.229f, .224f, .225f)

        @Synchronized fun prepare(ctx: Context) { open(ctx) }
        /** 1.5.8: gives the memory back; the next use opens it again */
        @Synchronized fun release() { runCatching { s?.close() }; s = null; tried = false }

        private fun open(ctx: Context): OrtSession? {
            if (!tried) { tried = true
                s = try { file(ctx, LEAN_ASSET, LEAN_SHA)?.let { session(it.path) } } catch (e: Throwable) { Log.w("Signum146", "LEAN unavailable: ${e.javaClass.simpleName}"); null }
            }
            return s
        }

        val available: Boolean get() = s != null

        /** null when the model is missing or not sure (score < 0.5 or an unusable outline) */
        @Synchronized
        fun detect(ctx: Context, frame: Bitmap): Found? = io.github.karlagathon.signumpdf.diagnostics.Diag2.exec("lean") {
            try {
                val ses = open(ctx) ?: return@exec null
                val px = pixels(frame, 224)
                val v = FloatArray(px.size * 3)
                for (i in px.indices) for (c in 0..2) v[i * 3 + c] = (((px[i] ushr (16 - c * 8)) and 255) / 255f - mean[c]) / dev[c]
                OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(v), longArrayOf(1, 224, 224, 3)).use { t ->
                    ses.run(mapOf("input" to t)).use { out ->
                        val coords = floats(out, "coords")
                        val score = (1.0 / (1.0 + exp(-floats(out, "score_logit").single().toDouble()))).toFloat()
                        coords.takeIf { score >= .5f && it.size == 8 && usable(it) }?.let { Found(it, score) }
                    }
                }
            } catch (e: Throwable) { Log.w("Signum146", "LEAN failed: ${e.javaClass.simpleName}"); null }
        }
    }

    object Sa24 {
        private var tried = false
        private var s: OrtSession? = null

        /** SA24 needs ~250 MB while it runs: only when the phone really has room, never when Android reports low memory */
        fun roomFor(ctx: Context): Boolean = runCatching {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            !mi.lowMemory && mi.availMem > 700L * 1024 * 1024
        }.getOrDefault(false)

        private fun open(ctx: Context): OrtSession? {
            if (!tried) { tried = true
                s = try { file(ctx, SA24_ASSET, SA24_SHA)?.let { session(it.path) } } catch (e: Throwable) { Log.w("Signum146", "SA24 unavailable: ${e.javaClass.simpleName}"); null }
            }
            return s
        }

        /** frees the 83 MB session after the review screen is reached (scans are seconds apart) */
        @Synchronized fun release() { runCatching { s?.close() }; s = null; tried = false }

        @Synchronized
        fun detect(ctx: Context, photo: Bitmap, limitMs: Long = 1500): Found? = io.github.karlagathon.signumpdf.diagnostics.Diag2.exec("sa24") {
            try {
                val ses = open(ctx) ?: return@exec null
                val px = pixels(photo, 256)
                val n = px.size
                val v = FloatArray(n * 3)
                // BGR / 255, NCHW (DocAligner contract as in the lab)
                for (i in px.indices) for (c in 0..2) v[c * n + i] = ((px[i] ushr (c * 8)) and 255) / 255f
                OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(v), longArrayOf(1, 3, 256, 256)).use { t ->
                    OrtSession.RunOptions().use { ro ->
                        val timer = java.util.Timer(true)
                        timer.schedule(object : java.util.TimerTask() { override fun run() { runCatching { ro.setTerminate(true) } } }, limitMs)
                        try {
                            ses.run(mapOf("img" to t), ro).use { out ->
                                decodeHeatmaps(floats(out, "heatmap"), photo.width, photo.height)?.takeIf(::usable)?.let { Found(it, 1f) }
                            }
                        } finally { timer.cancel() }
                    }
                }
            } catch (e: Throwable) { Log.w("Signum146", "SA24 failed: ${e.javaClass.simpleName}"); null }
        }
    }

    private fun floats(out: OrtSession.Result, name: String): FloatArray {
        val fb = (out.get(name).orElseThrow() as OnnxTensor).floatBuffer
        return FloatArray(fb.remaining()).also(fb::get)
    }

    /** a convex outline covering 6 %–97 % of the picture (the lab's rule) */
    internal fun usable(q: FloatArray): Boolean {
        if (!CropGeometry.valid(q)) return false
        val twice = (0..3).sumOf { i -> val j = (i + 1) % 4; (q[i * 2] * q[j * 2 + 1] - q[j * 2] * q[i * 2 + 1]).toDouble() }
        return twice in .12..1.94
    }

    /** largest corner shift between two outlines, as a share of the picture side */
    internal fun maxShift(a: FloatArray, b: FloatArray): Float = (0 until 8).maxOf { kotlin.math.abs(a[it] - b[it]) }

    internal fun ordered(p: FloatArray): FloatArray {
        val cx = (0..3).sumOf { p[it * 2].toDouble() } / 4
        val cy = (0..3).sumOf { p[it * 2 + 1].toDouble() } / 4
        val cw = (0..3).sortedBy { atan2(p[it * 2 + 1] - cy, p[it * 2] - cx) }
        val start = cw.indices.minBy { val k = cw[it] * 2; p[k] + p[k + 1] }
        return FloatArray(8) { i -> p[cw[(start + i / 2) % 4] * 2 + i % 2] }
    }

    /** pure: 4 x 128 x 128 heatmaps -> corners. Threshold 0.3 after bilinear resize, largest component centroid (lab). */
    internal fun decodeHeatmaps(maps: FloatArray, width: Int, height: Int): FloatArray? {
        if (maps.size != 4 * 128 * 128) return null
        val scale = minOf(1f, 640f / maxOf(width, height))
        val w = (width * scale).roundToInt().coerceAtLeast(2)
        val h = (height * scale).roundToInt().coerceAtLeast(2)
        val active = BooleanArray(w * h)
        val queue = IntArray(active.size)
        val corners = FloatArray(8)
        for (ch in 0..3) {
            for (y in 0 until h) for (x in 0 until w) {
                val sx = ((x + .5f) * 128f / w - .5f).coerceIn(0f, 127f)
                val sy = ((y + .5f) * 128f / h - .5f).coerceIn(0f, 127f)
                active[y * w + x] = bilinear(maps, sx, sy, ch * 16384) >= .3f
            }
            var largest = 0
            for (i in active.indices) {
                if (!active[i]) continue
                active[i] = false; queue[0] = i
                var head = 0; var tail = 1; var sx = 0L; var sy = 0L
                while (head < tail) {
                    val p = queue[head++]; val x = p % w; val y = p / w
                    sx += x; sy += y
                    for (ny in maxOf(0, y - 1)..minOf(h - 1, y + 1)) for (nx in maxOf(0, x - 1)..minOf(w - 1, x + 1)) {
                        val q = ny * w + nx
                        if (active[q]) { active[q] = false; queue[tail++] = q }
                    }
                }
                if (tail > largest) { largest = tail; corners[ch * 2] = (sx.toFloat() / tail + .5f) / w; corners[ch * 2 + 1] = (sy.toFloat() / tail + .5f) / h }
            }
            if (largest < 3) return null
        }
        return ordered(corners)
    }

    private fun bilinear(d: FloatArray, x: Float, y: Float, off: Int): Float {
        val l = floor(x).toInt(); val t = floor(y).toInt()
        val r = minOf(l + 1, 127); val b = minOf(t + 1, 127)
        val fx = x - l; val fy = y - t
        fun at(xx: Int, yy: Int) = d[off + yy * 128 + xx]
        return at(l, t) * (1 - fx) * (1 - fy) + at(r, t) * fx * (1 - fy) + at(l, b) * (1 - fx) * fy + at(r, b) * fx * fy
    }
}
