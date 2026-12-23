package io.github.karlagathon.signumpdf.pdf

import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import kotlin.math.max
import kotlin.math.min

/**
 * 1.6.0 (owner's video 23.12.2026: "a moved picture loses a part"): programs like Word and InDesign draw a picture inside a frame that cuts
 * off everything outside it. Only the picture was moved and the frame stayed, so just the part above the old place was still seen.
 * Now the frame goes along. When other things of the page live in the same frame, the frame stays for them and a single picture is
 * drawn again outside it, with its own part of the frame.
 */
internal object MoveOut160 {
    /** an open "q": where it stands, the matrix there and what its frames leave visible (display points) */
    private class Level(val at: Int, val ctm: FloatArray, var clip: RectF2?)

    /** [q] = the "q" whose content has to be moved, [end] its "Q", [ctm] the matrix right after it, [alone] = nothing else is painted in it */
    class Frame(val q: Int, val end: Int, val ctm: FloatArray, val alone: Boolean, val clip: RectF2, val gs: COSName?)

    private val PAINT = setOf("S", "s", "f", "F", "f*", "B", "B*", "b", "b*", "Do", "BI", "sh", "Tj", "TJ", "'", "\"")
    private val ENDS = setOf("S", "s", "f", "F", "f*", "B", "B*", "b", "b*", "n")

    private fun both(a: RectF2?, b: RectF2) = if (a == null) b else RectF2(max(a.left, b.left), max(a.top, b.top), min(a.right, b.right), min(a.bottom, b.bottom))
    private fun holds(a: RectF2, b: RectF2) = a.left <= b.left + .6f && a.top <= b.top + .6f && a.right >= b.right - .6f && a.bottom >= b.bottom - .6f

    /** the frame that would cut the object at its new place; null = none does. [items] are the token ranges of the object */
    fun frame(list: List<Any>, g: PageGeom, items: List<IntRange>, to: RectF2): Frame? {
        val first = items.minOf { it.first }
        var ctm = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)
        val open = arrayListOf(Level(-1, ctm, null)); var gs: COSName? = null; val states = ArrayList<COSName?>()
        var from = 0; var box: FloatArray? = null; var cuts = false
        fun add(x: Float, y: Float) {
            val p = g.toDisplay(ctm[0] * x + ctm[2] * y + ctm[4], ctm[1] * x + ctm[3] * y + ctm[5])
            val b = box ?: floatArrayOf(p[0], p[1], p[0], p[1]).also { box = it }
            b[0] = min(b[0], p[0]); b[1] = min(b[1], p[1]); b[2] = max(b[2], p[0]); b[3] = max(b[3], p[1])
        }
        val back = ArrayList<FloatArray>()
        for (i in 0 until min(first, list.size)) {
            val op = (list[i] as? Operator)?.name ?: continue
            val n = list.subList(from, i).map { (it as? COSNumber)?.floatValue() ?: 0f }
            when (op) {
                "q" -> { back += ctm; open += Level(i, ctm, null); states += gs }
                "Q" -> if (open.size > 1) { open.removeAt(open.size - 1); ctm = back.removeAt(back.size - 1); gs = states.removeAt(states.size - 1) }
                "cm" -> if (n.size >= 6) ctm = Affine.mul(n.take(6).toFloatArray(), ctm)
                "gs" -> gs = list.getOrNull(i - 1) as? COSName
                "re" -> if (n.size >= 4) { add(n[0], n[1]); add(n[0] + n[2], n[1]); add(n[0], n[1] + n[3]); add(n[0] + n[2], n[1] + n[3]) }
                "m", "l" -> if (n.size >= 2) add(n[0], n[1])
                "c", "v", "y" -> n.chunked(2).forEach { if (it.size == 2) add(it[0], it[1]) }
                "W", "W*" -> cuts = true
                in ENDS -> { val b = box; if (cuts && b != null) open.last().let { it.clip = both(it.clip, RectF2(b[0], b[1], b[2], b[3])) }; box = null; cuts = false }
            }
            from = i + 1
        }
        val level = open.firstOrNull { l -> l.clip.let { it != null && !holds(it, to) } } ?: return null
        val seen = open.mapNotNull { it.clip }.reduce { a, b -> both(a, b) }
        var deep = 0; var end = list.size
        for (i in level.at + 1 until list.size) when ((list[i] as? Operator)?.name) { "q" -> deep++; "Q" -> if (deep-- == 0) { end = i; break } }
        val alone = level.at >= 0 && end < list.size && items.all { it.first > level.at && it.last < end } &&
            (level.at + 1 until end).none { i -> (list[i] as? Operator)?.name in PAINT && items.none { i in it } }
        return Frame(level.at, end, level.ctm, alone, seen, gs)
    }

    /** the operators that put everything after them through [move] (given in page units), when [ctm] is the matrix there */
    fun shift(ctm: FloatArray, move: FloatArray): List<Any> = cm(Affine.mul(Affine.mul(ctm, move), Affine.inv(ctm)))

    /** a single picture drawn once more behind the frame, with exactly the part of it that was seen */
    fun again(f: Frame, g: PageGeom, name: COSName, ctm: FloatArray, bounds: RectF2, move: FloatArray): List<Any> {
        val r = ArrayList<Any>()
        r.add(op("q")); if (f.q >= 0) r.addAll(cm(Affine.inv(f.ctm))); r.addAll(cm(move))
        val c = both(f.clip, bounds)
        if (!holds(f.clip, bounds) && c.right > c.left && c.bottom > c.top) {
            val a = g.toUser(c.left, c.top); val b = g.toUser(c.right, c.bottom)
            listOf(min(a[0], b[0]), min(a[1], b[1]), kotlin.math.abs(a[0] - b[0]), kotlin.math.abs(a[1] - b[1])).forEach { r.add(COSFloat(it)) }
            r.add(op("re")); r.add(op("W")); r.add(op("n"))
        }
        if (f.gs != null) { r.add(f.gs); r.add(op("gs")) }
        r.addAll(cm(ctm)); r.add(name); r.add(op("Do")); r.add(op("Q"))
        return r
    }

    /**
     * Moves the object ([items], already found) by [move] (page units) and returns true when a frame had to be taken care of; false =
     * nothing cuts it at its new place, [list] is unchanged and the ordinary way is right.
     */
    fun move(list: MutableList<Any>, g: PageGeom, items: List<GfxItem>, to: RectF2, move: FloatArray): Boolean {
        val f = frame(list, g, items.map { it.start..it.end }, to) ?: return false
        if (f.alone) { list.addAll(f.q + 1, shift(f.ctm, move)); return true }
        val one = items.singleOrNull()?.takeIf { it.image } ?: return false
        val name = list.getOrNull(one.start) as? COSName ?: return false
        val drawn = again(f, g, name, one.ctm, one.bounds, move)
        // behind the end of the frame; a frame of the whole page is closed first
        if (f.q >= 0 && f.end >= list.size) return false
        if (f.q >= 0) list.addAll(f.end + 1, drawn) else { list.add(op("Q")); list.addAll(drawn) }
        repeat(one.end - one.start + 1) { list.removeAt(one.start) }
        if (f.q < 0) list.add(0, op("q"))
        return true
    }

    private fun op(n: String): Operator = Operator.getOperator(n)
    private fun cm(m: FloatArray): List<Any> = ArrayList<Any>().apply { m.forEach { add(COSFloat(it)) }; add(op("cm")) }
}
