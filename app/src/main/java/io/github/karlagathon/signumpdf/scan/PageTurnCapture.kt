package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs

/** Gates successive automatic captures until the page leaves the frame or the scene changes. */
internal class PageTurnCapture {
    private var capturedScene: IntArray? = null
    val waiting get() = capturedScene != null
    private var changedFrames = 0

    fun canCapture(scene: IntArray?, stable: Boolean): Boolean {
        val previous = capturedScene ?: return stable && scene != null
        val changed = scene == null || (previous.size == scene.size &&
            previous.indices.count { abs(previous[it] - scene[it]) > 18 } >= (previous.size + 2) / 3 &&
            previous.indices.sumOf { abs(previous[it] - scene[it]) } > previous.size * 12)
        changedFrames = if (changed) changedFrames + 1 else 0
        if (changedFrames >= 3) capturedScene = null
        return false
    }

    fun captured(scene: IntArray) {
        capturedScene = scene.copyOf()
        changedFrames = 0
    }

    fun retry() {
        capturedScene = null
        changedFrames = 0
    }
}
