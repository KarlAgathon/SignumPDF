package io.github.karlagathon.signumpdf.scan

import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import java.io.File

/** Inspect the source at its native resolution, including the margins. An undecodable tile is uncertain. */
internal object BlankScan {
    @Suppress("DEPRECATION")
    fun candidate(file: File): Boolean {
        val decoder = BitmapRegionDecoder.newInstance(file.path, false) ?: return false
        val minimum = IntArray(3) { 255 }
        val maximum = IntArray(3)
        val pixels = IntArray(256 * 256)
        try {
            for (y in 0 until decoder.height step 256) for (x in 0 until decoder.width step 256) {
                val area = Rect(x, y, minOf(x + 256, decoder.width), minOf(y + 256, decoder.height))
                val tile = decoder.decodeRegion(area, null) ?: return false
                try {
                    tile.getPixels(pixels, 0, tile.width, 0, 0, tile.width, tile.height)
                    for (i in 0 until tile.width * tile.height) {
                        val rgb = pixels[i]
                        for (channel in 0..2) {
                            val value = rgb ushr (8 * channel) and 255
                            minimum[channel] = minOf(minimum[channel], value)
                            maximum[channel] = maxOf(maximum[channel], value)
                            if (value < 225 || maximum[channel] - minimum[channel] > 2) return false
                        }
                    }
                } finally { tile.recycle() }
            }
            return maximum.max() - minimum.min() <= 4
        } finally { decoder.recycle() }
    }
}
