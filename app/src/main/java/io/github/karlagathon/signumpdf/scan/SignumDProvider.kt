package io.github.karlagathon.signumpdf.scan

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * 1.7.3 test (owner 25.12.2026): the Signum D model lives in its OWN process (":signumd"). If Android kills it for memory or it
 * crashes, only this process ends; the app gets an error and switches the filter off. Not exported; pictures go through cache files.
 */
class SignumDProvider : ContentProvider() {
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != "run" || extras == null) return null
        // for the device test only: behaves like the system ending the process in the middle of the work
        if (extras.getBoolean("die")) android.os.Process.killProcess(android.os.Process.myPid())
        val started = android.os.SystemClock.elapsedRealtime()
        return try {
            val w = extras.getInt("w"); val h = extras.getInt("h")
            val input = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val bytes = File(extras.getString("in")!!).readBytes()
            input.copyPixelsFromBuffer(ByteBuffer.wrap(bytes))
            val steps = LongArray(3)
            val out = SignumDModel.clean(context!!, input, extras.getString("model")?.takeIf { io.github.karlagathon.signumpdf.BuildConfig.DEBUG },
                extras.getString("gain")?.let(::File), steps)
            val buffer = ByteBuffer.allocate(out.byteCount); out.copyPixelsToBuffer(buffer)
            File(extras.getString("out")!!).writeBytes(buffer.array())
            Bundle().apply {
                putBoolean("ok", true)
                putLong("ms", android.os.SystemClock.elapsedRealtime() - started)
                putInt("peak_mb", peakMb())
                putLong("load_ms", steps[0]); putLong("model_ms", steps[1]); putLong("apply_ms", steps[2])
            }
        } catch (e: Throwable) {
            Bundle().apply { putBoolean("ok", false); putString("error", e.javaClass.simpleName) }
        }
    }

    private fun peakMb(): Int = runCatching {
        File("/proc/self/status").readLines().first { it.startsWith("VmHWM:") }.filter { it.isDigit() }.toInt() / 1024
    }.getOrDefault(-1)

    override fun onCreate() = true
    override fun onTrimMemory(level: Int) { SignumDModel.release() }
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}

/**
 * The model (DocRes, MIT, ZZZHANG-jx/DocRes, "appearance" task, made small) looks at a 256 x 192 picture of the page and only says
 * how the light and the paper should change. That change is then applied to the full photo, so no letter is ever drawn by the model.
 */
object SignumDModel {
    const val ASSET = "models/signumd.onnx"
    private const val H = 256
    private const val W = 192

    // 1.7.4: the model stays loaded while pages keep coming, and is let go after a minute of rest
    private var session: OrtSession? = null
    private var sessionOf: String? = null
    private val rest by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    private val letGo = Runnable { release() }

    @Synchronized fun release() { session?.close(); session = null; sessionOf = null }

    /** [kept]: where what the model said about this page is remembered; [steps]: ms for loading, the model, the large photo */
    @Synchronized fun clean(context: Context, input: Bitmap, file: String? = null, kept: File? = null, steps: LongArray? = null): Bitmap {
        rest.removeCallbacks(letGo)
        check(OpenCvScanner.initialize())
        val owned = ArrayList<Mat>()
        fun mat() = Mat().also(owned::add)
        try {
            val rgba = mat(); Utils.bitmapToMat(input, rgba)
            val full = mat(); Imgproc.cvtColor(rgba, full, Imgproc.COLOR_RGBA2BGR)
            rgba.release()
            val turned = full.cols() > full.rows()
            val page = if (turned) mat().also { Core.rotate(full, it, Core.ROTATE_90_COUNTERCLOCKWISE) } else full
            val soft = kept?.let { readGain(it, ::mat) } ?: run {
                val k = min(H.toDouble() / page.rows(), W.toDouble() / page.cols())
                val sw = max(1, (page.cols() * k).toInt()); val sh = max(1, (page.rows() * k).toInt())
                val small = mat(); Imgproc.resize(page, small, Size(sw.toDouble(), sh.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
                val x = mat(); Core.copyMakeBorder(small, x, 0, H - sh, 0, W - sw, Core.BORDER_REFLECT)
                val prompt = prompt(x, ::mat)
                val y = run(context, file, x, prompt, ::mat, steps)
                // gain = how much lighter the model made the background at every spot
                val before = background(x, ::mat); val after = background(y, ::mat)
                val b = mat(); before.convertTo(b, CvType.CV_32FC3)
                val a = mat(); after.convertTo(a, CvType.CV_32FC3)
                Core.max(a, org.opencv.core.Scalar(1.0, 1.0, 1.0), a)
                val small32 = mat(); Core.divide(b, a, small32)
                val cropped = small32.submat(0, sh, 0, sw).also(owned::add)
                val blurred = mat(); Imgproc.GaussianBlur(cropped, blurred, Size(0.0, 0.0), 1.2)
                kept?.let { writeGain(it, blurred) }
                blurred
            }
            val applying = android.os.SystemClock.elapsedRealtime()
            val gain = mat(); Imgproc.resize(soft, gain, Size(page.cols().toDouble(), page.rows().toDouble()), 0.0, 0.0, Imgproc.INTER_LINEAR)
            val result = applyGain(page, gain, ::mat)
            val blur = mat(); Imgproc.GaussianBlur(result, blur, Size(0.0, 0.0), 1.4)
            Core.addWeighted(result, 1.35, blur, -0.35, 0.0, result)
            snow(result, ::mat)
            val upright = if (turned) mat().also { Core.rotate(result, it, Core.ROTATE_90_CLOCKWISE) } else result
            val outRgba = mat(); Imgproc.cvtColor(upright, outRgba, Imgproc.COLOR_BGR2RGBA)
            return Bitmap.createBitmap(input.width, input.height, Bitmap.Config.ARGB_8888).also { Utils.matToBitmap(outRgba, it)
                steps?.set(2, android.os.SystemClock.elapsedRealtime() - applying) }
        } finally { owned.forEach { it.release() }; rest.postDelayed(letGo, 60_000) }
    }

    private fun prompt(x: Mat, mat: () -> Mat): Mat {
        val big = mat(); Imgproc.resize(x, big, Size(1024.0, 1024.0))
        val planes = ArrayList<Mat>(); Core.split(big, planes)
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(7.0, 7.0))
        val normed = planes.map { plane ->
            val bg = mat(); Imgproc.dilate(plane, bg, kernel); Imgproc.medianBlur(bg, bg, 21)
            val diff = mat(); Core.absdiff(plane, bg, diff); Core.bitwise_not(diff, diff)
            mat().also { Core.normalize(diff, it, 0.0, 255.0, Core.NORM_MINMAX, CvType.CV_8UC1) }
        }
        planes.forEach { it.release() }; kernel.release()
        val merged = mat(); Core.merge(normed, merged)
        return mat().also { Imgproc.resize(merged, it, Size(W.toDouble(), H.toDouble())) }
    }

    private fun background(source: Mat, mat: () -> Mat): Mat {
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(5.0, 5.0))
        val out = mat(); Imgproc.dilate(source, out, kernel); Imgproc.medianBlur(out, out, 7); kernel.release()
        return out
    }

    /**
     * 1.7.4 (owner: "the board look makes paper white as snow, that is what Signum D still lacks"): what is left of creases
     * and soft shadows is levelled out. Only where the paper has no colour of its own: coloured fields, stamps and ink stay.
     */
    private fun snow(page: Mat, mat: () -> Mat) {
        val w = page.cols(); val h = page.rows()
        val gray = mat(); Imgproc.cvtColor(page, gray, Imgproc.COLOR_BGR2GRAY)
        val stroke = ((min(w, h) / 60).coerceIn(7, 41) or 1).toDouble()
        val quiet = mat(); Imgproc.medianBlur(gray, quiet, 5)
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(stroke, stroke))
        val bare = mat(); Imgproc.dilate(quiet, bare, kernel); kernel.release()
        val reduced = mat(); Imgproc.resize(bare, reduced, Size(max(1, w / 8).toDouble(), max(1, h / 8).toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
        Imgproc.medianBlur(reduced, reduced, 5); Imgproc.GaussianBlur(reduced, reduced, Size(7.0, 7.0), 0.0)
        val level = mat(); Imgproc.resize(reduced, level, page.size(), 0.0, 0.0, Imgproc.INTER_LINEAR)
        val planes = ArrayList<Mat>(); Core.split(page, planes)
        val most = mat(); Core.max(planes[0], planes[1], most); Core.max(most, planes[2], most)
        val least = mat(); Core.min(planes[0], planes[1], least); Core.min(least, planes[2], least)
        planes.forEach { it.release() }
        val colour = mat(); Core.subtract(most, least, colour); Imgproc.GaussianBlur(colour, colour, Size(0.0, 0.0), 2.0)
        val px = ByteArray(w * 3); val paper = ByteArray(w); val tint = ByteArray(w)
        for (y in 0 until h) {
            page.get(y, 0, px); level.get(y, 0, paper); colour.get(y, 0, tint)
            for (x in 0 until w) {
                val around = paper[x].toInt() and 255
                val share = ((32 - (tint[x].toInt() and 255)) / 14f).coerceIn(0f, 1f) * ((around - 150) / 30f).coerceIn(0f, 1f)
                if (share <= 0f) continue
                val lift = 250f / around.coerceIn(175, 250)
                for (i in x * 3 until x * 3 + 3) {
                    val v = (px[i].toInt() and 255).toFloat()
                    var white = min(v * lift, 255f)
                    if (white > 215f) white += (255f - white) * ((white - 215f) / 25f).coerceAtMost(1f)
                    px[i] = (v + (white - v) * share + 0.5f).toInt().toByte()
                }
            }
            page.put(y, 0, px)
        }
    }

    private fun writeGain(file: File, gain: Mat) {
        val values = FloatArray(gain.rows() * gain.cols() * 3).also { gain.get(0, 0, it) }
        val buffer = ByteBuffer.allocate(8 + values.size * 4).putInt(gain.rows()).putInt(gain.cols())
        buffer.asFloatBuffer().put(values)
        runCatching { val part = File(file.path + ".part"); part.writeBytes(buffer.array()); part.renameTo(file) }
    }

    private fun readGain(file: File, mat: () -> Mat): Mat? = runCatching {
        if (!file.isFile) return@runCatching null
        val buffer = ByteBuffer.wrap(file.readBytes()); val rows = buffer.int; val cols = buffer.int
        if (rows !in 1..H || cols !in 1..W || buffer.remaining() != rows * cols * 12) return@runCatching null
        val values = FloatArray(rows * cols * 3).also { buffer.asFloatBuffer().get(it) }
        mat().also { it.create(rows, cols, CvType.CV_32FC3); it.put(0, 0, values) }
    }.getOrNull()

    private fun loaded(context: Context, file: String?): OrtSession {
        val wanted = file ?: ASSET
        session?.let { if (sessionOf == wanted) return it }
        release()
        val bytes = if (file != null) File(file).readBytes() else context.assets.open(ASSET).use { it.readBytes() }
        return OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(4)
            // less memory matters more here than the last bit of speed
            options.setCPUArenaAllocator(false)
            options.setMemoryPatternOptimization(false)
            OrtEnvironment.getEnvironment().createSession(bytes, options)
        }.also { session = it; sessionOf = wanted }
    }

    private fun run(context: Context, file: String?, x: Mat, prompt: Mat, mat: () -> Mat, steps: LongArray?): Mat {
        val image = ByteArray(H * W * 3).also { x.get(0, 0, it) }
        val extra = ByteArray(H * W * 3).also { prompt.get(0, 0, it) }
        val values = ByteBuffer.allocateDirect(4 * 6 * H * W).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (source in listOf(image, extra)) for (c in 0 until 3) for (i in 0 until H * W) values.put((source[i * 3 + c].toInt() and 255) / 255f)
        values.rewind()
        val began = android.os.SystemClock.elapsedRealtime()
        val model = loaded(context, file)
        val ready = android.os.SystemClock.elapsedRealtime()
        OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), values, longArrayOf(1, 6, H.toLong(), W.toLong())).use { tensor ->
            model.run(mapOf("x" to tensor)).use { result ->
                val data = (result[0] as OnnxTensor).floatBuffer
                val pixels = ByteArray(H * W * 3)
                for (c in 0 until 3) for (i in 0 until H * W) pixels[i * 3 + c] = (data.get(c * H * W + i).coerceIn(0f, 1f) * 255).toInt().toByte()
                steps?.set(0, ready - began); steps?.set(1, android.os.SystemClock.elapsedRealtime() - ready)
                return mat().also { it.create(H, W, CvType.CV_8UC3); it.put(0, 0, pixels) }
            }
        }
    }

    /** photo / gain, then the ink a little deeper; row by row so a large photo does not need a float copy of itself */
    private fun applyGain(page: Mat, gain: Mat, mat: () -> Mat): Mat {
        val w = page.cols(); val h = page.rows()
        val out = mat().also { it.create(h, w, CvType.CV_8UC3) }
        val curve = ByteArray(1021) { i ->
            val v = min(i / 4f, 255f) / 255f
            val t = if (v < 0.55f) 0.55f * (v / 0.55f).pow(1.3f) else v
            (t * 255).roundToInt().toByte()
        }
        val px = ByteArray(w * 3); val g = FloatArray(w * 3)
        for (y in 0 until h) {
            page.get(y, 0, px); gain.get(y, 0, g)
            for (i in px.indices) {
                val v = (px[i].toInt() and 255) / max(g[i], 1e-3f)
                px[i] = curve[(min(v, 255f) * 4).toInt()]
            }
            out.put(y, 0, px)
        }
        return out
    }
}
