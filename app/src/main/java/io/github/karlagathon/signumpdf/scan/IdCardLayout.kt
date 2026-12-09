package io.github.karlagathon.signumpdf.scan

/** Physical placement, measured from the top left of an A4 portrait sheet. */
internal object IdCardLayout {
    const val WIDTH = 210f
    const val HEIGHT = 297f
    const val GAP = 18f
    val scales = listOf(100, 125, 150)

    data class Box(val x: Float, val y: Float, val w: Float, val h: Float)

    fun scale(percent: Int) = percent.takeIf(scales::contains) ?: 100
    fun cardWidth(percent: Int) = 85.6f * scale(percent) / 100f
    fun cardHeight(percent: Int) = 54f * scale(percent) / 100f

    fun place(aspects: List<Float>, percent: Int): List<Box> {
        val width = cardWidth(percent)
        val height = cardHeight(percent)
        val slotTop = (HEIGHT - (aspects.size * height + (aspects.size - 1) * GAP)) / 2f
        return aspects.mapIndexed { index, aspect ->
            val w = minOf(width, height * aspect)
            val h = w / aspect
            Box((WIDTH - w) / 2f, slotTop + index * (height + GAP) + (height - h) / 2f, w, h)
        }
    }
}

/** Rear recipe is nullable in old drafts, which used the front's settings for both images. */
data class ScanSideEdits(
    val rotation: Int,
    val filter: String,
    val recipe: Int,
    val brightness: Int,
    val contrast: Int,
    val strength: Int,
)
