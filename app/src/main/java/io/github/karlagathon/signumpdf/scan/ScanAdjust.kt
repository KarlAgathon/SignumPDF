package io.github.karlagathon.signumpdf.scan

/**
 * Basic brightness / contrast for scanned pages (1.2.2). Pure integer math on ARGB pixels, applied once on the
 * rendered copy – the original photo is never touched, so there is no repeated lossy recompression.
 * UI range -100..100, 0 = neutral. Contrast pivots around mid grey; brightness shifts up to ±80 levels.
 */
object ScanAdjust {
    const val MIN = -100
    const val MAX = 100

    fun level(v: Int, brightness: Int, contrast: Int): Int {
        val b = brightness.coerceIn(MIN, MAX) * 0.8f
        val k = 1f + contrast.coerceIn(MIN, MAX) / 100f * 0.6f
        return ((v - 128) * k + 128f + b).let { kotlin.math.round(it).toInt() }.coerceIn(0, 255)
    }

    fun apply(pixels: IntArray, brightness: Int, contrast: Int) {
        if (brightness == 0 && contrast == 0) return
        val table = IntArray(256) { level(it, brightness, contrast) }
        for (i in pixels.indices) {
            val p = pixels[i]
            val a = p ushr 24
            val r = table[(p shr 16) and 0xFF]
            val g = table[(p shr 8) and 0xFF]
            val bl = table[p and 0xFF]
            pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or bl
        }
    }

    fun isBinary(pixels: IntArray): Boolean = pixels.all { it == -1 || it == 0xFF000000.toInt() }
}
