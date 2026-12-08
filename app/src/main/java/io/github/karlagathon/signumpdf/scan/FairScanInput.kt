package io.github.karlagathon.signumpdf.scan

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Model input contract for the pinned 256x256 FairScan model. */
internal object FairScanInput {
    const val SIZE = 256
    const val PIXELS = SIZE * SIZE

    fun encode(rgb: IntArray, buffer: ByteBuffer =
        ByteBuffer.allocateDirect(PIXELS * 3 * Float.SIZE_BYTES).order(ByteOrder.nativeOrder())): ByteBuffer {
        require(rgb.size == PIXELS)
        buffer.clear()
        for (pixel in rgb) {
            buffer.putFloat(((pixel ushr 16 and 255) - 127.5f) / 127.5f)
            buffer.putFloat(((pixel ushr 8 and 255) - 127.5f) / 127.5f)
            buffer.putFloat(((pixel and 255) - 127.5f) / 127.5f)
        }
        buffer.rewind()
        return buffer
    }

    /** Reject invalid or nearly empty/full masks before geometric refinement. */
    fun candidateMask(output: FloatArray, threshold: Float = 0.5f): ByteArray? {
        if (output.size != PIXELS || !threshold.isFinite()) return null
        val mask = ByteArray(PIXELS)
        var count = 0
        for (i in output.indices) {
            val value = output[i]
            if (!value.isFinite()) return null
            if (value >= threshold) {
                mask[i] = 255.toByte()
                count++
            }
        }
        if (count < PIXELS / 100 || count > PIXELS * 98 / 100) return null
        return mask
    }
}
