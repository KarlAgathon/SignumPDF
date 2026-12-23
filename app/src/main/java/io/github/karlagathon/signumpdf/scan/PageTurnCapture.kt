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
    /** 1.4.0, paper only: how much two frames of one unchanged page differ here (hand shake, light), per cell */
    private var lastScene: IntArray? = null
    private var noise = 0.0
    /** 1.4.0 (owner 16.12.2026 09:30): paper only — something happened since the last page (taken away, turned, a hand) */
    private var armed = false
    private var changedFrames = 0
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
            if (absentFrames >= 12) clearedView = true
            if (absentFrames >= 3) armed = true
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
            // 1.4.0 (owner 16.12.2026: "the first page instantly, the second it keeps searching"): the limits follow the
            // measured frame-to-frame noise of this scene instead of fixed numbers
            val prior = lastScene
            lastScene = scene.copyOf()
            if (prior != null && prior.size == scene.size) {
                val step = scene.indices.sumOf { abs(scene[it] - prior[it]) }.toDouble() / scene.size
                if (step < 8.0) noise = if (noise <= 0.0) step else noise * 0.8 + step * 0.2
            }
            val meanDiff = difference.toDouble() / scene.size
            val areasChanged = scene.indices.count { abs(scene[it] - previous[it]) > 10 }
            val adaptiveNew = meanDiff > maxOf(3.0, noise * 2.5) && areasChanged * 32 >= scene.size
            val strongNew = adaptiveNew && meanDiff > maxOf(6.0, noise * 4.0)
            nextPageInView = (clearlyDifferent || similarNewPage || neighbouringPage || layoutDifferent || adaptiveNew) && duplicateOf == 0
            val earlier = candidate
            // 1.4.0 (Leo's report: page 2 waited 10–33 s): a new page is counted while the hand settles too (not only on
            // fully stable frames); a frame belongs to the same new page when it is closer to it than to the old page, or
            // differs from it only by this scene's noise
            if ((clearlyDifferent && duplicateOf == 0) || nextPageInView) {
                val toCandidate = earlier?.let { e -> scene.indices.sumOf { abs(scene[it] - e[it]) } }
                val consistent = toCandidate != null && toCandidate < difference &&
                    (toCandidate * 2 < difference || toCandidate <= scene.size * maxOf(2.0, noise * 1.5))
                if (!consistent) candidate = scene.copyOf()
                differentFrames = if (consistent) (differentFrames + 1).coerceAtMost(6) else 1
            } else if (!nextPageInView) {
                candidate = null
                differentFrames = 0
            }
            // a similar page (same layout) still needs 6 frames so the current page is never taken twice
            // 1.4.0 (owner 16.12.2026 09:30: "page 1 instant, page 2 still fights — allow even the same page again"):
            // once the page was taken away or clearly changed, the next steady page is taken as fast as the first one.
            // The same page put back is allowed (the "already scanned" hint still shows).
            changedFrames = if (meanDiff > maxOf(6.0, noise * 4.0)) changedFrames + 1 else 0
            if (changedFrames >= 2) armed = true
            return stable && (armed || differentFrames >= (if (clearlyDifferent || strongNew) 4 else 6))
        }
        // ID cards (front -> back) use this path: unchanged since 1.3.7 — owner 16.12.2026: "do not break ID scanning"
        differentFrames = if (clearlyDifferent || (movingFrames >= 3 && similarNewPage)) differentFrames + 1 else 0
        return stable && (clearedView || differentFrames >= 4)
    }

    fun captured(scene: IntArray, corners: FloatArray? = null) {
        retry()
        history += scene.copyOf()
        accepted = scene.copyOf()
        acceptedCorners = corners?.takeIf { it.size == 8 }?.copyOf()
    }

    /** 1.6.0: the last picture is thrown away and taken once more */
    fun forget() { retry(); if (history.isNotEmpty()) history.removeAt(history.size - 1) }

    fun retry() {
        accepted = null
        acceptedCorners = null
        lastScene = null
        armed = false
        changedFrames = 0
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
