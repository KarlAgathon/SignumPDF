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

    fun canCapture(scene: IntArray?, stable: Boolean, movingPage: Boolean = false, stationaryChanges: Boolean = false, corners: FloatArray? = null): Boolean {
        val previous = accepted ?: return stable && scene != null && scene.isNotEmpty()
        nextPageInView = false
        if (scene == null) {
            absentFrames++
            // 1.2.7: ~2 s without any outline = the page/card was really taken away (a flickering outline on a busy
            // background is not)
            if (absentFrames >= 12) clearedView = true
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
            nextPageInView = clearlyDifferent || similarNewPage || neighbouringPage
            val earlier = candidate
            if (clearlyDifferent || (stable && nextPageInView)) {
                val consistent = earlier != null && scene.indices.sumOf { abs(scene[it] - earlier[it]) } * 2 < difference
                if (!consistent) candidate = scene.copyOf()
                differentFrames = if (consistent) (differentFrames + 1).coerceAtMost(6) else 1
            } else if (!nextPageInView) {
                candidate = null
                differentFrames = 0
            }
            return stable && differentFrames >= (if (clearlyDifferent) 4 else 6)
        }
        differentFrames = if (clearlyDifferent || (movingFrames >= 3 && similarNewPage)) differentFrames + 1 else 0
        return stable && (clearedView || differentFrames >= 4)
    }

    fun captured(scene: IntArray, corners: FloatArray? = null) {
        retry()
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
