package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs

/** Decisions use rectified, exposure-normalized samples. Manual capture always remains available. */
internal class PageTurnCapture {
    private var accepted: IntArray? = null
    val waiting get() = accepted != null
    private var absentFrames = 0
    private var clearedView = false
    private var differentFrames = 0
    private var movingFrames = 0
    private var candidate: IntArray? = null
    private var acceptedCorners: FloatArray? = null
    var nextPageInView = false
        private set
    /** beta.20: every page taken in this session, to say "already scanned" when one comes back */
    private val history = ArrayList<IntArray>()
    /** 1-based number of an earlier page that is in view again, 0 = none */
    var duplicateOf = 0
        private set

    fun canCapture(scene: IntArray?, stable: Boolean, movingPage: Boolean = false, stationaryChanges: Boolean = false, corners: FloatArray? = null): Boolean {
        val previous = accepted ?: return stable && scene != null && scene.isNotEmpty()
        nextPageInView = false
        if (scene == null) {
            absentFrames++
            // 1.2.7: ~2 s without any outline = the page/card was really taken away (a flickering outline on a busy
            // background is not)
            if (absentFrames >= 7) clearedView = true
            differentFrames = 0
            movingFrames = 0
            candidate = null
            return false
        }
        absentFrames = 0
        if (scene.size != previous.size || scene.isEmpty()) {
            differentFrames = 0
            movingFrames = 0
            candidate = null
            return false
        }
        val changed = scene.indices.count { abs(scene[it] - previous[it]) > 18 }
        val difference = scene.indices.sumOf { abs(scene[it] - previous[it]) }
        // beta.20 (owner 14.12.2026: the 2nd of three text pages was never taken): two printed text pages have almost
        // the same brightness, so the absolute difference of the 12 x 16 sample stays tiny. The *layout* (where the
        // text blocks are) still differs: a low correlation of the contrast-normalised samples means another page.
        val r = correlation(scene, previous)
        val layoutDifferent = r != null && r < 0.55
        duplicateOf = history.indexOfFirst { old -> old.size == scene.size && (correlation(scene, old) ?: 0.0) > 0.92 &&
            scene.indices.sumOf { abs(scene[it] - old[it]) } < scene.size * 2 &&
            scene.indices.count { abs(scene[it] - old[it]) > 18 } * 40 < scene.size }.let { if (it < 0) 0 else it + 1 }
        val clearlyDifferent = changed * 3 >= scene.size && difference > scene.size * 12
        val similarNewPage = changed * 20 >= scene.size && difference > scene.size * 2
        if (movingPage && !stable) movingFrames = (movingFrames + 1).coerceAtMost(3)
        else if (!stable && !similarNewPage) movingFrames = 0
        if (stationaryChanges) {
            val origin = acceptedCorners
            val reframed = origin != null && corners != null && corners.size == 8 &&
                (0..1).any { axis ->
                    (0..3).sumOf { (corners[2 * it + axis] - origin[2 * it + axis]).toDouble() }
                        .let { kotlin.math.abs(it / 4) > 0.045 }
                }
            // Moving onto an adjacent sheet is supporting evidence. The rectified content
            // still has to change, so recentering the same sheet cannot arm the shutter.
            val neighbouringPage = reframed && changed * 32 >= scene.size && difference > scene.size * 1.25
            nextPageInView = (clearlyDifferent || similarNewPage || neighbouringPage || layoutDifferent) && duplicateOf == 0
            val earlier = candidate
            if ((clearlyDifferent && duplicateOf == 0) || (stable && nextPageInView)) {
                val consistent = earlier != null && scene.indices.sumOf { abs(scene[it] - earlier[it]) } * 2 < difference
                if (!consistent) candidate = scene.copyOf()
                differentFrames = if (consistent) (differentFrames + 1).coerceAtMost(6) else 1
            } else if (!nextPageInView) {
                candidate = null
                differentFrames = 0
            }
            return stable && differentFrames >= (if (clearlyDifferent) 4 else 6)
        }
        // 1.4.0 (user report 16.12.2026: "takes one page, says next page, then looks at it and won't shoot"): two white
        // text pages swapped on the same spot never differ by brightness, and the outline never disappears for 2 s.
        // A different text layout (and not a page taken before) is a new page too — confirmed over several frames.
        val newLayout = layoutDifferent && duplicateOf == 0 && similarNewPage
        nextPageInView = (clearlyDifferent || newLayout) && duplicateOf == 0
        differentFrames = if (clearlyDifferent || newLayout || (movingFrames >= 3 && similarNewPage)) differentFrames + 1 else 0
        return stable && (clearedView || differentFrames >= (if (clearlyDifferent) 4 else 5))
    }

    fun captured(scene: IntArray, corners: FloatArray? = null) {
        retry()
        history += scene.copyOf()
        accepted = scene.copyOf()
        acceptedCorners = corners?.takeIf { it.size == 8 }?.copyOf()
    }

    fun retry() {
        accepted = null
        acceptedCorners = null
        nextPageInView = false
        absentFrames = 0
        clearedView = false
        differentFrames = 0
        movingFrames = 0
        candidate = null
    }

    companion object {
        /** Pearson correlation of two samples; null when one of them is flat (no layout to compare) */
        fun correlation(a: IntArray, b: IntArray): Double? {
            if (a.size != b.size || a.isEmpty()) return null
            val ma = a.average(); val mb = b.average()
            var sab = 0.0; var saa = 0.0; var sbb = 0.0
            for (i in a.indices) { val x = a[i] - ma; val y = b[i] - mb; sab += x * y; saa += x * x; sbb += y * y }
            if (saa / a.size < 4.0 || sbb / b.size < 4.0) return null
            return sab / kotlin.math.sqrt(saa * sbb)
        }

        /**
         * 1.2.8: the back of an ID card must really be the other side — an outline that only flickered away and came
         * back on the same front is never taken as the back.
         */
        fun clearlyDifferent(scene: IntArray?, other: IntArray?): Boolean {
            if (scene == null || other == null || scene.isEmpty() || scene.size != other.size) return false
            val changed = scene.indices.count { kotlin.math.abs(scene[it] - other[it]) > 18 }
            val difference = scene.indices.sumOf { kotlin.math.abs(scene[it] - other[it]) }
            return changed * 3 >= scene.size && difference > scene.size * 12
        }
    }
}
