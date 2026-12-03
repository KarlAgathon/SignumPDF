package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs

/** Google's crop is usually final. Only trim a continuous, narrow, coloured surround
 * with a clean transition to neutral paper along the entire side. Ambiguity keeps the source. */
internal object GoogleScanEdges {
    fun crop(pixels: IntArray, w: Int, h: Int): FloatArray {
        if (w < 80 || h < 80 || pixels.size != w * h) return Perspective.FULL.copyOf()
        fun trim(depth: Int, length: Int, pixel: (Int, Int) -> Int): Int {
            val reference = pixel(0, length / 2)
            fun channels(rgb: Int) = intArrayOf(rgb ushr 16 and 255, rgb ushr 8 and 255, rgb and 255)
            val rgb = channels(reference)
            if (rgb.max() - rgb.min() < 36) return 0
            val limit = (depth * .065).toInt()
            for (d in 0 until limit) {
                var outside = true
                var paper = true
                for (i in 0 until length) {
                    val col = pixel(d, i)
                    val r = col ushr 16 and 255
                    val g = col ushr 8 and 255
                    val b = col and 255
                    if (maxOf(abs(r-rgb[0]), abs(g-rgb[1]), abs(b-rgb[2])) > 26) outside = false
                    if (minOf(r,g,b) < 178 || maxOf(r,g,b)-minOf(r,g,b) > 24) paper = false
                    if (!outside && !paper) return 0
                }
                if (paper) return if (d >= 4) d - 2 else 0
                if (!outside) return 0
            }
            return 0
        }
        val top = trim(h, w) { d,i -> pixels[d*w+i] }.toFloat()/h
        val bottom = 1f-trim(h,w) { d,i -> pixels[(h-d-1)*w+i] }.toFloat()/h
        val left = trim(w,h) { d,i -> pixels[i*w+d] }.toFloat()/w
        val right = 1f-trim(w,h) { d,i -> pixels[i*w+w-d-1] }.toFloat()/w
        return floatArrayOf(left,top,right,top,right,bottom,left,bottom)
    }
}
