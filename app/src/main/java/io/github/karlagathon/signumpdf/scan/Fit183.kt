package io.github.karlagathon.signumpdf.scan

import kotlin.math.min

/** how the photo lies in its room while it is cropped: [zoom] of its fitted size, moved by [x], [y] (pixels) from the middle */
internal data class Look183(val zoom: Float, val x: Float, val y: Float) {
    fun towards(o: Look183, k: Float) = Look183(zoom + (o.zoom - zoom) * k, x + (o.x - x) * k, y + (o.y - y) * k)
    fun near(o: Look183) = kotlin.math.abs(zoom - o.zoom) < .004f && kotlin.math.abs(x - o.x) < 1.5f && kotlin.math.abs(y - o.y) < 1.5f
}

/**
 * 1.8.3 (approved 28.12.2026, crop B: "the document first"): the paper comes as near as it fits, with a little of the table round it. Pure (tested).
 * [bw], [bh] = the photo as it is laid out, [rw], [rh] = the room, [edge] = what stays free at every side, so a corner can always be held.
 */
internal object Fit183 {
    const val MOST = 5f

    fun of(q: FloatArray, bw: Float, bh: Float, rw: Float, rh: Float, edge: Float, most: Float = 3f): Look183 {
        if (bw <= 0f || bh <= 0f || rw <= 0f || rh <= 0f || q.size != 8) return Look183(1f, 0f, 0f)
        val x0 = (0..3).minOf { q[it * 2] }; val x1 = (0..3).maxOf { q[it * 2] }; val y0 = (0..3).minOf { q[it * 2 + 1] }; val y1 = (0..3).maxOf { q[it * 2 + 1] }
        val w = ((x1 - x0) * bw).coerceAtLeast(1f); val h = ((y1 - y0) * bh).coerceAtLeast(1f)
        val zoom = min((rw - 2 * edge).coerceAtLeast(rw * .3f) / w, (rh - 2 * edge).coerceAtLeast(rh * .3f) / h).coerceIn(.2f, most)
        return hold(Look183(zoom, -((x0 + x1) / 2 - .5f) * bw * zoom, -((y0 + y1) / 2 - .5f) * bh * zoom), bw, bh, rw, rh, edge)
    }
    fun whole(bw: Float, bh: Float, rw: Float, rh: Float, edge: Float) = of(floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f), bw, bh, rw, rh, edge)

    /** no more emptiness at a side than [edge]; a photo that fits stands in the middle */
    fun hold(l: Look183, bw: Float, bh: Float, rw: Float, rh: Float, edge: Float): Look183 {
        val mx = ((bw * l.zoom + 2 * edge - rw) / 2).coerceAtLeast(0f); val my = ((bh * l.zoom + 2 * edge - rh) / 2).coerceAtLeast(0f)
        return Look183(l.zoom, l.x.coerceIn(-mx, mx), l.y.coerceIn(-my, my))
    }

    /** a place in the room as a share of the photo, and back */
    fun share(p: Float, room: Float, move: Float, zoom: Float, size: Float) = ((p - room / 2 - move) / zoom) / size + .5f
    fun place(s: Float, room: Float, move: Float, zoom: Float, size: Float) = room / 2 + move + (s - .5f) * size * zoom

    /** at one edge: the finger ([p]) is near it, went towards it since it touched ([start]), and the photo goes on behind it */
    fun wantsRoom(p: Float, start: Float, room: Float, near: Float, went: Float, photo0: Float, photo1: Float): Boolean =
        (p < near && start - p > went && photo0 < near - 1f) || (p > room - near && p - start > went && photo1 > room - near + 1f)
}
