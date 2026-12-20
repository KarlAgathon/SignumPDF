package io.github.karlagathon.signumpdf.scan

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import android.util.Log
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * One optional, offline interpreter per SIGNUM camera session.
 * The separately provisioned model is FairScan v1.2.0 by the FairScan authors (GPL-3.0).
 */
internal class FairScanModel(private val context: Context) : AutoCloseable {
    private val source = modelFile(context)
    private val hasBundledModel by lazy { bundled(context) }
    private var interpreter: Interpreter? = null
    private var attemptedAt = Long.MIN_VALUE
    private var closed = false
    private val input by lazy { direct(FairScanInput.PIXELS * 3 * Float.SIZE_BYTES) }
    private val output by lazy { direct(FairScanInput.PIXELS * Float.SIZE_BYTES) }
    private val rgb by lazy { IntArray(FairScanInput.PIXELS) }
    private val values by lazy { FloatArray(FairScanInput.PIXELS) }

    @Synchronized
    fun mask(pixels: IntArray, w: Int, h: Int): ByteArray? = io.github.karlagathon.signumpdf.diagnostics.Diag2.exec("fairscan") { mask0(pixels, w, h) }

    private fun mask0(pixels: IntArray, w: Int, h: Int): ByteArray? {
        if (closed) return null
        val start = android.os.SystemClock.elapsedRealtime()
        return try {
            if (interpreter == null) {
                if (!source.isFile && !hasBundledModel) return null
                val modified = if (hasBundledModel) Long.MIN_VALUE + 1 else source.lastModified()
                if (attemptedAt == modified) return null
                attemptedAt = modified
                val model = try {
                    if (hasBundledModel) context.assets.open(ASSET).use { it.readNBytesCompat() }
                    else AtomicFile(source).openRead().use { it.readNBytesCompat() }
                } catch (_: IllegalArgumentException) {
                    return null
                }
                if (!valid(model)) return null
                val bytes = direct(model.size).apply { put(model); rewind() }
                interpreter = Interpreter(bytes, Interpreter.Options().setNumThreads(2))
                val engine = checkNotNull(interpreter)
                val size = FairScanInput.SIZE
                val incoming = engine.getInputTensor(0)
                val outgoing = engine.getOutputTensor(0)
                require(incoming.dataType() == DataType.FLOAT32 && outgoing.dataType() == DataType.FLOAT32)
                require(incoming.shape().contentEquals(intArrayOf(1, size, size, 3)))
                require(outgoing.shape().contentEquals(intArrayOf(1, size, size, 1)))
            }
            val engine = interpreter ?: return null
            resize(pixels, w, h, rgb)
            FairScanInput.encode(rgb, input)
            output.clear()
            engine.run(input, output)
            output.rewind()
            output.asFloatBuffer().get(values)
            val mask = FairScanInput.candidateMask(values)
            Log.v(TAG, "inferenceMs=${android.os.SystemClock.elapsedRealtime() - start} mask=${mask != null}")
            mask
        } catch (_: java.io.FileNotFoundException) {
            null
        } catch (e: Exception) {
            disable(e)
            null
        } catch (e: LinkageError) {
            disable(e)
            null
        }
    }

    private fun disable(error: Throwable) {
        Log.w(TAG, "Classic detection active: ${error.javaClass.simpleName}")
        close()
    }

    @Synchronized
    override fun close() {
        closed = true
        val engine = interpreter
        interpreter = null
        runCatching { engine?.close() }
    }

    companion object {
        private const val TAG = "SignumFairScan"
        private const val LENGTH = 4_921_040
        private const val SHA256 = "96e14d7e610dd0c27b768b228fbc553b4ec119ebe68f3a3594029a25400691d2"
        private fun modelFile(context: Context) = File(context.noBackupFilesDir, "fairscan-v1.2.0.tflite")
        private fun direct(size: Int) = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())

        private fun java.io.InputStream.readNBytesCompat(): ByteArray {
            val bytes = ByteArray(LENGTH)
            var offset = 0
            while (offset < LENGTH) {
                val count = read(bytes, offset, LENGTH - offset)
                require(count > 0) { "Invalid model size" }
                offset += count
            }
            require(read() == -1) { "Invalid model size" }
            return bytes
        }

        private fun valid(bytes: ByteArray): Boolean =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) } == SHA256

        private const val ASSET = "models/fairscan-v1.2.0.tflite"
        fun bundled(context: Context): Boolean =
            context.assets.list("models")?.contains("fairscan-v1.2.0.tflite") == true

        fun installed(context: Context): Boolean = bundled(context) || modelFile(context).isFile

        fun provision(context: Context, uri: Uri) {
            val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use { it.readNBytesCompat() }
            install(context, bytes)
        }

        private val downloadLock = Any()
        @Volatile private var retryAfter = 0L

        /** The upstream publisher delivers the separate model. The installed copy is private. */
        fun prepare(context: Context) = synchronized(downloadLock) {
            if (bundled(context) || android.os.SystemClock.elapsedRealtime() < retryAfter) return@synchronized
            val installed = runCatching { AtomicFile(modelFile(context)).openRead().use { valid(it.readNBytesCompat()) } }
                .getOrDefault(false)
            if (installed) return@synchronized
            try {
                var url = java.net.URL("https://github.com/pynicolas/fairscan-segmentation-model/releases/download/v1.2.0/fairscan-segmentation-model.tflite")
                repeat(4) {
                    require(url.protocol == "https" && url.port in setOf(-1, 443) && url.userInfo == null)
                    require(url.host in setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com"))
                    val connection = url.openConnection() as javax.net.ssl.HttpsURLConnection
                    try {
                        connection.instanceFollowRedirects = false
                        connection.connectTimeout = 12_000
                        connection.readTimeout = 12_000
                        when (connection.responseCode) {
                            200 -> {
                                install(context, connection.inputStream.use { it.readNBytesCompat() })
                                return@synchronized
                            }
                            301, 302, 303, 307, 308 ->
                                url = java.net.URL(url, requireNotNull(connection.getHeaderField("Location")))
                            else -> throw java.io.IOException("Model download unavailable")
                        }
                    } finally {
                        connection.disconnect()
                    }
                }
                throw java.io.IOException("Too many model redirects")
            } catch (e: Exception) {
                retryAfter = android.os.SystemClock.elapsedRealtime() + 30_000
                Log.w(TAG, "Offline scanner active: ${e.javaClass.simpleName}")
            }
        }

        @Synchronized
        private fun install(context: Context, bytes: ByteArray) {
            require(valid(bytes)) { "Invalid model checksum" }
            val file = AtomicFile(modelFile(context))
            val stream = file.startWrite()
            try {
                stream.write(bytes)
                file.finishWrite(stream)
            } catch (e: Exception) {
                file.failWrite(stream)
                throw e
            }
        }

        /** Bilinear, half-pixel sampling in the same upright raster used by OpenCV. */
        internal fun resize(source: IntArray, w: Int, h: Int, dest: IntArray) {
            val size = FairScanInput.SIZE
            for (y in 0 until size) {
                val py = ((y + 0.5f) * h / size - 0.5f).coerceIn(0f, h - 1f)
                val top = floor(py).toInt()
                val bottom = (top + 1).coerceAtMost(h - 1)
                val fy = py - top
                for (x in 0 until size) {
                    val px = ((x + 0.5f) * w / size - 0.5f).coerceIn(0f, w - 1f)
                    val left = floor(px).toInt()
                    val right = (left + 1).coerceAtMost(w - 1)
                    val fx = px - left
                    var color = 0
                    for (shift in 16 downTo 0 step 8) {
                        val a = source[top * w + left] ushr shift and 255
                        val b = source[top * w + right] ushr shift and 255
                        val c = source[bottom * w + left] ushr shift and 255
                        val d = source[bottom * w + right] ushr shift and 255
                        val upper = a + (b - a) * fx
                        val lower = c + (d - c) * fx
                        color = color or ((upper + (lower - upper) * fy).roundToInt() shl shift)
                    }
                    dest[y * size + x] = color
                }
            }
        }
    }
}
