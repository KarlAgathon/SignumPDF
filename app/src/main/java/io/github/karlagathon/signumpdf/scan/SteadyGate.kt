package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs

/**
 * Next update: automatic capture for real hands (older people, tremor, hurry, wind, a moving vehicle).
 *
 * The old rule wanted the page corners to move less than 1.5 % of the frame for 0.8 s in a row, followed by a 3-2-1
 * countdown that restarted on every small move, and a sharp frame. A slightly shaking hand never got there.
 *
 * Now:
 * - the corners are smoothed over several frames, so jitter does not count as movement;
 * - a move only counts when the smoothed outline shifts by more than [tolerance] (~4.5 % of the frame);
 * - small moves slow the progress down instead of starting from zero;
 * - blur does not block: the camera then takes a short burst and keeps the sharpest picture ([Sharpness]).
 */
class SteadyGate(
    private val tolerance: Float = 0.045f,
    private val holdMs: Long = 900L,
    private val minFrames: Int = 3,
    private val alpha: Float = 0.35f,
    /**
     * 1.2.10: the 1.2.4 scanner (owner's decision 08.12.2026 — it detected and captured best): the outline is the
     * average of the last two frames, any raw movement over [tolerance] (1.5 %) restarts the hold, nothing in between.
     */
    private val legacy: Boolean = false,
) {
    companion object {
        /** the automatic capture of SIGNUM 1.2.4: 1.5 % movement, 0.8 s steady, at least 4 frames in a row */
        fun v124() = SteadyGate(tolerance = 0.015f, holdMs = 800L, minFrames = 4, alpha = 0.5f, legacy = true)
    }
    private var smooth: FloatArray? = null
    private var progressMs = 0f
    private var lastTime = 0L
    private var frames = 0

    /** Smoothed outline (normalized 0..1 corners) for drawing, or null while no page is seen. */
    val outline: FloatArray? get() = smooth?.copyOf()

    /** 0..1: how far the automatic capture is; 1 = ready. */
    val progress: Float get() = (progressMs / holdMs).coerceIn(0f, 1f)

    val ready: Boolean get() = progress >= 1f && frames >= minFrames

    /** Feed one analysed frame. [corners] null = no page found. Returns the movement of the smoothed outline. */
    fun feed(corners: FloatArray?, now: Long): Float {
        val dt = if (lastTime == 0L) 0L else (now - lastTime).coerceIn(0L, 500L)
        lastTime = now
        if (corners == null) { reset(keepTime = true); return 1f }
        if (legacy) {
            val prev = smooth
            if (prev == null) { smooth = corners.copyOf(); frames = 0; progressMs = 0f; return 1f }
            val moved = (0 until 8).maxOf { abs(corners[it] - prev[it]) }
            smooth = FloatArray(8) { prev[it] * (1 - alpha) + corners[it] * alpha }
            if (moved > tolerance) { progressMs = 0f; frames = 0 } else { progressMs += dt; frames++ }
            return moved
        }
        val prev = smooth
        if (prev == null) { smooth = corners.copyOf(); frames = 1; progressMs = 0f; return 0f }
        val next = FloatArray(8) { prev[it] + (corners[it] - prev[it]) * alpha }
        val moved = (0 until 8).maxOf { abs(next[it] - prev[it]) }
        // a raw jump far outside the outline (another sheet, the page taken away) also counts as a big move
        val jump = (0 until 8).maxOf { abs(corners[it] - prev[it]) }
        smooth = next
        when {
            jump > tolerance * 3f || moved > tolerance -> { progressMs = 0f; frames = 0 }
            moved > tolerance / 2f -> { progressMs = (progressMs + dt * 0.4f); frames++ }   // shaky: slower, not reset
            else -> { progressMs += dt; frames++ }
        }
        return moved
    }

    fun reset(keepTime: Boolean = false) {
        smooth = null; progressMs = 0f; frames = 0
        if (!keepTime) lastTime = 0L
    }
}

/** Sharpness of a picture: variance of the Laplacian on the middle of the frame (higher = sharper). */
object Sharpness {
    fun score(gray: IntArray, w: Int, h: Int): Double {
        if (w < 8 || h < 8) return 0.0
        val x0 = w / 5; val x1 = w - w / 5; val y0 = h / 5; val y1 = h - h / 5
        var sum = 0.0; var sum2 = 0.0; var n = 0
        for (y in maxOf(1, y0) until minOf(h - 1, y1)) for (x in maxOf(1, x0) until minOf(w - 1, x1)) {
            val i = y * w + x
            val l = (4 * (gray[i] and 255) - (gray[i - 1] and 255) - (gray[i + 1] and 255) - (gray[i - w] and 255) - (gray[i + w] and 255)).toDouble()
            sum += l; sum2 += l * l; n++
        }
        if (n == 0) return 0.0
        val mean = sum / n
        return sum2 / n - mean * mean
    }

    /** Index of the sharpest picture. */
    fun best(scores: List<Double>): Int = scores.indices.maxByOrNull { scores[it] } ?: 0

    /** Below this the kept picture is called "a bit blurry" and the user is offered to retake it (never blocked). */
    const val SOFT = 40.0
}
