package io.github.karlagathon.signumpdf.pdf

/** 2-D affine matrices in PDF row-vector convention: [a b c d e f]. mul(m1, m2) = m1 × m2 (m1 applied first). */
object Affine {
    fun mul(m1: FloatArray, m2: FloatArray): FloatArray = floatArrayOf(
        m1[0] * m2[0] + m1[1] * m2[2],
        m1[0] * m2[1] + m1[1] * m2[3],
        m1[2] * m2[0] + m1[3] * m2[2],
        m1[2] * m2[1] + m1[3] * m2[3],
        m1[4] * m2[0] + m1[5] * m2[2] + m2[4],
        m1[4] * m2[1] + m1[5] * m2[3] + m2[5],
    )

    fun inv(m: FloatArray): FloatArray {
        val det = m[0] * m[3] - m[1] * m[2]
        require(kotlin.math.abs(det) > 1e-9f) { "singular" }
        return floatArrayOf(
            m[3] / det, -m[1] / det, -m[2] / det, m[0] / det,
            (m[2] * m[5] - m[3] * m[4]) / det, (m[1] * m[4] - m[0] * m[5]) / det,
        )
    }

    fun apply(m: FloatArray, x: Float, y: Float) = floatArrayOf(m[0] * x + m[2] * y + m[4], m[1] * x + m[3] * y + m[5])
}
