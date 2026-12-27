package io.github.karlagathon.signumpdf.pdf

import kotlin.math.abs

/** Pure (tested): the colour of the writing in a small picture of it. */
internal object Ink161 {
    /** the colour written in the document; nearly black is black, as in [of] */
    fun exact(rgb: Int): Int = if (((rgb shr 16) and 255) < 40 && ((rgb shr 8) and 255) < 40 && (rgb and 255) < 40) 0xFF000000.toInt() else (0xFF shl 24) or (rgb and 0xFFFFFF)
    fun of(px: IntArray): Int {
        if (px.isEmpty()) return 0xFF000000.toInt()
        fun coarse(p: Int) = ((p shr 20) and 15 shl 8) or ((p shr 12) and 15 shl 4) or ((p shr 4) and 15)
        val count = IntArray(4096); px.forEach { count[coarse(it)]++ }
        val common = count.indices.maxByOrNull { count[it] } ?: 0
        val paper = px.first { coarse(it) == common }
        fun far(p: Int) = abs(((p shr 16) and 255) - ((paper shr 16) and 255)) + abs(((p shr 8) and 255) - ((paper shr 8) and 255)) + abs((p and 255) - (paper and 255))
        val most = px.maxOf(::far); if (most < 60) return 0xFF000000.toInt()
        // the middle of the letters, not their soft edge
        val core = px.filter { far(it) >= most * .92f }
        fun mean(shift: Int) = core.sumOf { (it shr shift) and 255 } / core.size
        val r = mean(16); val g = mean(8); val b = mean(0)
        // nearly black is black, so an added text looks the same as before
        return if (r < 40 && g < 40 && b < 40) 0xFF000000.toInt() else (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
