package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs
import kotlin.math.min

internal object CropGeometry {
    fun valid(q: FloatArray): Boolean {
        if (q.size != 8 || q.any { !it.isFinite() || it !in 0f..1f }) return false
        return (0..3).all { k ->
            val a = k * 2
            val b = ((k + 1) % 4) * 2
            val c = ((k + 2) % 4) * 2
            (q[b] - q[a]) * (q[c+1] - q[b+1]) - (q[b+1] - q[a+1]) * (q[c] - q[b]) > 0.0001f
        }
    }

    fun rectangular(q: FloatArray) = valid(q) && abs(q[0]-q[6]) < 0.0001f &&
        abs(q[2]-q[4]) < 0.0001f && abs(q[1]-q[3]) < 0.0001f && abs(q[5]-q[7]) < 0.0001f

    fun resize(q: FloatArray, corner: Int, dx: Float, dy: Float, width: Int, height: Int): FloatArray {
        val cx = (q[0]+q[4])/2
        val cy = (q[1]+q[5])/2
        val x = (q[2*corner]-cx)*width
        val y = (q[2*corner+1]-cy)*height
        val factor = 1 + (x*dx*width + y*dy*height)/(x*x+y*y)
        val maxScale = min(min(cx,1-cx)*width/abs(x), min(cy,1-cy)*height/abs(y))
        val scale = factor.coerceIn(min(maxScale, 8f/min(abs(x),abs(y))), maxScale)
        return FloatArray(8) { i ->
            val center = if (i%2 == 0) cx else cy
            (center + (q[i]-center)*scale).coerceIn(0f,1f)
        }
    }

    fun translate(q: FloatArray, dx: Float, dy: Float): FloatArray {
        val x = dx.coerceIn(-q[0],1-q[4])
        val y = dy.coerceIn(-q[1],1-q[5])
        return FloatArray(8) { i -> q[i] + if (i%2 == 0) x else y }
    }
}
