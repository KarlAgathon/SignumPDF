package io.github.karlagathon.signumpdf.pdf

/** 1.5.3: a picture of the PDF turned by 90° clockwise. Pure and tested; user space (y up), row vectors [a b c d e f]. */
object Turn153 {
    /** [box] = left, bottom, right, top of the picture */
    fun matrix(box: FloatArray, pageW: Float, pageH: Float): FloatArray {
        val w = (box[2] - box[0]).coerceAtLeast(.01f); val h = (box[3] - box[1]).coerceAtLeast(.01f)
        val cx = (box[0] + box[2]) / 2; val cy = (box[1] + box[3]) / 2
        // the turned picture is h wide and w high
        val k = minOf(1f, pageW / h, pageH / w)
        // (x, y) -> (cx + k (y - cy), cy - k (x - cx))
        return floatArrayOf(0f, -k, k, 0f, cx - k * cy, cy + k * cx)
    }
}
