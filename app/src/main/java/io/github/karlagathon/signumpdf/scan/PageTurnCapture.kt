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

    fun canCapture(scene: IntArray?, stable: Boolean, movingPage: Boolean = false, stationaryChanges: Boolean = false): Boolean {
        val previous = accepted ?: return stable && scene != null && scene.isNotEmpty()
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
            val earlier = candidate
            if (clearlyDifferent || (stable && similarNewPage)) {
                val consistent = earlier != null && scene.indices.sumOf { abs(scene[it] - earlier[it]) } * 2 < difference
                if (!consistent) candidate = scene.copyOf()
                differentFrames = if (consistent) (differentFrames + 1).coerceAtMost(6) else 1
            } else if (!similarNewPage) {
                candidate = null
                differentFrames = 0
            }
            return stable && differentFrames >= (if (clearlyDifferent) 4 else 6)
        }
        differentFrames = if (clearlyDifferent || (movingFrames >= 3 && similarNewPage)) differentFrames + 1 else 0
        return stable && (clearedView || differentFrames >= 4)
    }

    fun captured(scene: IntArray) {
        retry()
        accepted = scene.copyOf()
    }

    fun retry() {
        accepted = null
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
