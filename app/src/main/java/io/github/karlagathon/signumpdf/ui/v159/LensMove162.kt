package io.github.karlagathon.signumpdf.ui.v159

/**
 * 1.6.2 (owner 24.12.2026: "da sistem skonta kad se malo krećem brže"): what one finger does while the magnifier is on. A quick stroke up
 * or down moves the page, a slow finger reads. Speeds in dp per second. Pure (tested).
 */
internal object LensMove162 {
    /** from here on a stroke moves the page */
    const val QUICK = 520f
    /** below this the finger has come to rest, and it reads again without being lifted */
    const val CALM = 45f
    const val REST_MS = 220L

    fun slides(vx: Float, vy: Float): Boolean = kotlin.math.abs(vy) >= QUICK && kotlin.math.abs(vy) > kotlin.math.abs(vx) * 1.4f

    /** how fast the page goes on by itself while the finger stays near an edge; [depth] 0 = just inside the zone, 1 = at the edge */
    fun edge(depth: Float): Float { val d = depth.coerceIn(0f, 1f); return if (d <= 0f) 0f else 70f + 830f * d * d }

    /** the page under a finger: only the part that is really shown counts. With cut margins the hidden rest of a page reaches under the next one. */
    fun page(y: Float, shown: List<Triple<Int, Float, Float>>): Int? = shown.minByOrNull { (_, top, bottom) -> maxOf(top - y, y - bottom, 0f) }?.first
}
