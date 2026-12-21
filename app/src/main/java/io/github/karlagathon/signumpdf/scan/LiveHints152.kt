package io.github.karlagathon.signumpdf.scan

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 1.5.2 (mockups "Dokument naznake" / "Pasoš vodič"): small helps in the live camera picture. They only ever SHOW
 * something — no hint starts, blocks or changes a capture, the outline or the picture, and nothing that is seen here
 * is read out, stored or logged. ID cards are never looked at. When a sign is not clear, nothing is shown.
 */
internal object LiveHints152 {
    enum class Hint { NONE, FINGER, SHADOW }
    data class Result(val hint: Hint = Hint.NONE, val aFormat: Boolean = false, val mrz: Boolean = false)

    /** point (u right, v down, 0..1) of the outline TL, TR, BR, BL, as picture coordinates 0..1 */
    fun at(q: FloatArray, u: Float, v: Float): Pair<Float, Float> =
        ((1 - v) * ((1 - u) * q[0] + u * q[2]) + v * ((1 - u) * q[6] + u * q[4])) to
            ((1 - v) * ((1 - u) * q[1] + u * q[3]) + v * ((1 - u) * q[7] + u * q[5]))

    /**
     * DIN A pages (A4, A5 … all have the same shape 1 : 1.414). Only a page seen nearly straight is judged. The camera
     * cannot tell A4 from A5 — that needs the distance — so the title says "A4 / A5".
     */
    fun aFormat(q: FloatArray, w: Int, h: Int): Boolean {
        fun d(a: Int, b: Int) = hypot(((q[a * 2] - q[b * 2]) * w).toDouble(), ((q[a * 2 + 1] - q[b * 2 + 1]) * h).toDouble())
        val top = d(0, 1); val bottom = d(3, 2); val left = d(0, 3); val right = d(1, 2)
        if (min(min(top, bottom), min(left, right)) < 40) return false
        if (min(top, bottom) / max(top, bottom) < .93 || min(left, right) / max(left, right) < .93) return false
        val a = (top + bottom) / 2; val b = (left + right) / 2
        return max(a, b) / min(a, b) in 1.375..1.455
    }

    private fun skin(rgb: Int): Boolean {
        val r = rgb shr 16 and 255; val g = rgb shr 8 and 255; val b = rgb and 255
        val y = .299 * r + .587 * g + .114 * b
        val cb = 128 - .169 * r - .331 * g + .5 * b; val cr = 128 + .5 * r - .419 * g - .081 * b
        return y > 50 && cr in 140.0..180.0 && cb in 80.0..122.0 && r > g && g >= b - 8
    }

    /** a finger reaches over the edge into the paper: a skin-coloured, joined patch at one side on an otherwise neutral page */
    fun finger(rgb: IntArray, w: Int, h: Int, q: FloatArray): Boolean {
        fun px(u: Float, v: Float): Int { val (x, y) = at(q, u, v); return rgb[(y * (h - 1)).roundToInt().coerceIn(0, h - 1) * w + (x * (w - 1)).roundToInt().coerceIn(0, w - 1)] }
        // warm light or coloured paper would make everything look like skin: then nothing can be said
        var mid = 0
        for (j in 0 until 14) for (i in 0 until 14) if (skin(px(.2f + .6f * i / 13, .2f + .6f * j / 13))) mid++
        if (mid > 8) return false
        val n = 48
        for (side in 0 until 4) {
            var run = 0; var best = 0
            for (k in 0 until n) {
                val s = (k + .5f) / n
                // three depths inside the page: a finger covers all of them, the background showing at the edge does not
                val hit = floatArrayOf(.02f, .045f, .07f).all { d ->
                    skin(when (side) { 0 -> px(s, d); 1 -> px(1 - d, s); 2 -> px(s, 1 - d); else -> px(d, s) }) }
                run = if (hit) run + 1 else 0; best = max(best, run)
            }
            if (best in 3..24) return true
        }
        return false
    }

    /**
     * a clear shadow on the paper: a joined, evenly darker part of the blank paper that begins at an edge. Print, photos
     * and black bars are not a shadow (they are uneven, or much darker than a shadow).
     */
    fun shadow(gray: IntArray, w: Int, h: Int, q: FloatArray): Boolean {
        val n = 10; val light = IntArray(n * n); val flat = BooleanArray(n * n)
        val s = IntArray(36)
        for (j in 0 until n) for (i in 0 until n) {
            for (t in 0 until 6) for (r in 0 until 6) {
                val (x, y) = at(q, .03f + .94f * (i + (r + .5f) / 6) / n, .03f + .94f * (j + (t + .5f) / 6) / n)
                s[t * 6 + r] = gray[(y * (h - 1)).roundToInt().coerceIn(0, h - 1) * w + (x * (w - 1)).roundToInt().coerceIn(0, w - 1)]
            }
            s.sort(); light[j * n + i] = s[30]
            flat[j * n + i] = s[30] - s[15] < 14
        }
        val paper = light.sortedArray()[(n * n * .85).toInt()]
        if (paper < 110) return false
        val dark = BooleanArray(n * n) { flat[it] && light[it] < paper * .68 && light[it] > paper * .34 }
        val seen = BooleanArray(n * n)
        for (st in dark.indices) if (dark[st] && !seen[st]) {
            val todo = ArrayDeque(listOf(st)); seen[st] = true; var size = 0; var edge = false
            while (todo.isNotEmpty()) {
                val p = todo.removeFirst(); size++
                val x = p % n; val y = p / n
                if (x == 0 || y == 0 || x == n - 1 || y == n - 1) edge = true
                for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                    val a = x + dx; val b = y + dy
                    if (a in 0 until n && b in 0 until n && dark[b * n + a] && !seen[b * n + a]) { seen[b * n + a] = true; todo.add(b * n + a) }
                }
            }
            if (edge && size in 10..60) return true
        }
        return false
    }

    /**
     * Passport: are both lines of the machine-readable zone visible at the bottom of the page? Only the pattern of the
     * two long, evenly filled lines is looked for; no character is recognised.
     */
    fun mrz(gray: IntArray, w: Int, h: Int, q: FloatArray): Boolean {
        val cols = 220; val rows = 60
        val row = BooleanArray(rows)
        for (j in 0 until rows) {
            val v = .70f + .29f * (j + .5f) / rows
            val line = IntArray(cols) { i ->
                val (x, y) = at(q, .05f + .90f * (i + .5f) / cols, v)
                gray[(y * (h - 1)).roundToInt().coerceIn(0, h - 1) * w + (x * (w - 1)).roundToInt().coerceIn(0, w - 1)]
            }
            // text = many light/dark changes spread over the whole width (all ten parts of the line have some)
            var parts = 0
            for (p in 0 until 10) {
                var changes = 0
                for (i in p * 22 + 1 until p * 22 + 22) if (abs(line[i] - line[i - 1]) >= 16) changes++
                if (changes >= 4) parts++
            }
            row[j] = parts >= 8
        }
        val bands = ArrayList<IntRange>()
        var from = -1
        for (j in 0..rows) {
            val on = j < rows && row[j]
            if (on && from < 0) from = j
            if (!on && from >= 0) { if (j - from >= 3) bands += from until j; from = -1 }
        }
        val last = bands.takeLast(2)
        if (last.size < 2) return false
        val a = last[0].count(); val b = last[1].count()
        return max(a, b) <= min(a, b) * 2 + 2 && a <= 20 && b <= 20 && last[1].first - last[0].last <= 16
    }

    /** a sign counts only when it was there in [need] looks in a row, and it stays for [keep] looks after it went away */
    class Calm<T>(private val none: T, private val need: Int = 3, private val keep: Int = 2) {
        private var last = none; private var run = 0; private var gone = 0
        var shown: T = none
            private set
        fun feed(v: T): T {
            if (v == last) run++ else { last = v; run = 1 }
            if (v != none && run >= need) { shown = v; gone = 0 }
            else if (v != shown && ++gone > keep) { shown = none; gone = 0 }
            return shown
        }
    }
}
