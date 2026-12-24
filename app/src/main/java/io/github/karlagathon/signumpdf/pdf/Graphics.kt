package io.github.karlagathon.signumpdf.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** One painted path or image on the page: token range [start, end] (operands included), display bounds, CTM. */
data class GfxItem(val start: Int, val end: Int, val bounds: RectF2, val ctm: FloatArray, val image: Boolean)

/** A graphic object as the user sees it (a logo, a drawn signature, a stamp): nearby items grouped together. */
data class GraphicObj(val page: Int, val bounds: RectF2, val items: List<GfxItem>, val requiresInlining: Boolean = false)

data class EraseResult(val textRuns: Int, val paths: Int, val images: Int, val covered: Boolean)

/**
 * Vector drawings and images in a page's (top-level) content stream: find them, group them into objects,
 * delete or move them, and erase an area for real (text, paths and image pixels inside it are removed).
 * Run [PdfTools.inlineForms] first so content inside form XObjects is reachable.
 */
object Graphics {
    private val CONSTRUCT = setOf("m", "l", "c", "v", "y", "h", "re")
    private val PAINT = setOf("S", "s", "f", "F", "f*", "B", "B*", "b", "b*", "n")

    internal fun items(page: PDPage, g: PageGeom, t: PdfEngine.Tokens): List<GfxItem> {
        val out = ArrayList<GfxItem>()
        val stack = ArrayList<FloatArray>()
        var ctm = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)
        var inText = false
        var pathStart = -1
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        fun addPt(x: Float, y: Float) {
            val ux = ctm[0] * x + ctm[2] * y + ctm[4]; val uy = ctm[1] * x + ctm[3] * y + ctm[5]
            val d = g.toDisplay(ux, uy)
            minX = min(minX, d[0]); maxX = max(maxX, d[0]); minY = min(minY, d[1]); maxY = max(maxY, d[1])
        }
        var operandStart = 0
        for (i in t.list.indices) {
            val tok = t.list[i]
            if (tok !is Operator) continue
            val ops = t.list.subList(operandStart, i).map { (it as? COSNumber)?.floatValue() ?: 0f }
            when (val n = tok.name) {
                "q" -> stack += ctm.copyOf()
                "Q" -> ctm = stack.removeLastOrNull() ?: ctm
                "cm" -> if (ops.size >= 6) ctm = Affine.mul(ops.take(6).toFloatArray(), ctm)
                "BT" -> inText = true
                "ET" -> inText = false
                "Do", "BI" -> if (!inText) {
                    val name = t.list.getOrNull(i - 1) as? COSName
                    if (n == "BI" || (name != null && page.resources?.getXObject(name) is PDImageXObject)) {
                        val corners = listOf(0f to 0f, 1f to 0f, 0f to 1f, 1f to 1f).map { (x, y) ->
                            g.toDisplay(ctm[0] * x + ctm[2] * y + ctm[4], ctm[1] * x + ctm[3] * y + ctm[5])
                        }
                        val bounds = RectF2(corners.minOf { it[0] }, corners.minOf { it[1] }, corners.maxOf { it[0] }, corners.maxOf { it[1] })
                        out += GfxItem(if (n == "BI") i else i - 1, i, bounds, ctm.copyOf(), true)
                    }
                }
                else -> if (!inText) {
                    if (n in CONSTRUCT) {
                        if (pathStart < 0) {
                            pathStart = operandStart
                            minX = Float.MAX_VALUE; minY = Float.MAX_VALUE; maxX = -Float.MAX_VALUE; maxY = -Float.MAX_VALUE
                        }
                        when (n) {
                            "re" -> if (ops.size >= 4) { addPt(ops[0], ops[1]); addPt(ops[0] + ops[2], ops[1] + ops[3]); addPt(ops[0] + ops[2], ops[1]); addPt(ops[0], ops[1] + ops[3]) }
                            "h" -> Unit
                            else -> ops.chunked(2).forEach { if (it.size == 2) addPt(it[0], it[1]) }
                        }
                    } else if (n in PAINT && pathStart >= 0) {
                        // a clipping path ("W n") is not a visible object
                        if (n != "n" && minX <= maxX) out += GfxItem(pathStart, i, RectF2(minX, minY, maxX, maxY), ctm.copyOf(), false)
                        pathStart = -1
                    }
                }
            }
            operandStart = i + 1
        }
        return out
    }

    private fun near(a: RectF2, b: RectF2, gap: Float) =
        a.left - gap < b.right && b.left - gap < a.right && a.top - gap < b.bottom && b.top - gap < a.bottom

    private fun union(a: RectF2, b: RectF2) = RectF2(min(a.left, b.left), min(a.top, b.top), max(a.right, b.right), max(a.bottom, b.bottom))

    /**
     * The object under (x, y): the smallest drawn item there, grown with neighbouring small items (dots and
     * letters of a logo). Page backgrounds, frames and table lines are not grabbed.
     */
    fun objectAt(src: File, pageIndex: Int, x: Float, y: Float, password: String? = null): GraphicObj? = PdfEngine.withDoc(src, password) { d ->
        val page = d.getPage(pageIndex); val g = PdfEngine.geom(page)
        val all = items(page, g, PdfEngine.tokens(page))
        val pageArea = g.width * g.height
        fun small(it: GfxItem) = it.bounds.width * it.bounds.height < pageArea * 0.35f && !(it.bounds.width > g.width * 0.7f && it.bounds.height < 3f) && !(it.bounds.height > g.height * 0.7f && it.bounds.width < 3f)
        val cand = all.filter { it.image || small(it) }
        val hit = cand.filter { it.bounds.contains(x, y, 4f) }.minByOrNull { it.bounds.width * it.bounds.height } ?: return@withDoc null
        if (hit.image) return@withDoc GraphicObj(pageIndex, hit.bounds, listOf(hit))
        val group = arrayListOf(hit); var box = hit.bounds
        var grew = true
        while (grew) {
            grew = false
            for (it in cand) {
                if (it.image || it in group) continue
                if (near(box, it.bounds, 6f) && it.bounds.width * it.bounds.height < pageArea * 0.12f) {
                    val nb = union(box, it.bounds)
                    if (nb.width * nb.height > pageArea * 0.4f) continue
                    group += it; box = nb; grew = true
                }
            }
        }
        GraphicObj(pageIndex, box, group.sortedBy { it.start })
    }

    /** Deletes the object (newBounds == null) or moves/resizes it to [newBounds]. */
    fun transform(src: File, out: File, obj: GraphicObj, newBounds: RectF2?, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        val page = d.getPage(obj.page); val g = PdfEngine.geom(page)
        val t = PdfEngine.tokens(page)
        val now = items(page, g, t)
        // the content must still be what was found
        obj.items.forEach { o -> require(now.any { it.start == o.start && it.end == o.end }) { "content changed" } }
        fun userBox(r: RectF2): FloatArray {
            val a = g.toUser(r.left, r.top); val b = g.toUser(r.right, r.bottom)
            return floatArrayOf(min(a[0], b[0]), min(a[1], b[1]), max(a[0], b[0]), max(a[1], b[1]))
        }
        val pMat = newBounds?.let {
            val o = userBox(obj.bounds); val n = userBox(it)
            val sx = (n[2] - n[0]) / max(0.01f, o[2] - o[0]); val sy = (n[3] - n[1]) / max(0.01f, o[3] - o[1])
            floatArrayOf(sx, 0f, 0f, sy, n[0] - sx * o[0], n[1] - sy * o[1])
        }
        val removedImages = obj.items.filter { it.image }.mapNotNull { t.list[it.start] as? COSName }.toSet()
        // 1.6.0: a frame that cuts the object goes along, else a part of it is gone at the new place
        val framed = newBounds != null && pMat != null && MoveOut160.move(t.list, g, obj.items, newBounds, pMat)
        if (!framed) for (it in obj.items.sortedByDescending { it.start }) {
            val slice = ArrayList(t.list.subList(it.start, it.end + 1))
            repeat(it.end - it.start + 1) { _ -> t.list.removeAt(it.start) }
            if (pMat != null) {
                val m = Affine.mul(Affine.mul(it.ctm, pMat), Affine.inv(it.ctm))
                val repl = ArrayList<Any>()
                repl += Operator.getOperator("q"); m.forEach { v -> repl += COSFloat(v) }; repl += Operator.getOperator("cm")
                repl.addAll(slice); repl += Operator.getOperator("Q")
                t.list.addAll(it.start, repl)
            }
        }
        if (newBounds == null && removedImages.isNotEmpty()) {
            val resources = page.resources?.cosObject
            val xObjects = resources?.getCOSDictionary(COSName.XOBJECT)
            if (resources != null && xObjects != null) {
                val stillUsed = t.list.indices.mapNotNull { index ->
                    if ((t.list[index] as? Operator)?.name == "Do") t.list.getOrNull(index - 1) as? COSName else null
                }.toSet()
                val remaining = COSDictionary(xObjects)
                (removedImages - stillUsed).forEach { remaining.removeItem(it) }
                page.resources = PDResources(COSDictionary(resources).apply { setItem(COSName.XOBJECT, remaining) })
            }
        }
        PdfEngine.writeTokens(d, page, t.list)
        PdfEngine.saveVerified(d, out)
    }

    /**
     * beta.26 (redesign 1.6): new fill and / or line colour for a vector object (a logo, a drawn shape, a stamp).
     * Each path of the object is painted in its own q … Q with the new colour set right before it, so nothing
     * else on the page changes. Pictures inside the object keep their own colours.
     */
    fun recolor(src: File, out: File, obj: GraphicObj, fill: Int?, stroke: Int?, password: String? = null) = PdfEngine.withDoc(src, password) { d ->
        require(fill != null || stroke != null)
        val page = d.getPage(obj.page); val g = PdfEngine.geom(page)
        val t = PdfEngine.tokens(page)
        val now = items(page, g, t)
        obj.items.forEach { o -> require(now.any { it.start == o.start && it.end == o.end }) { "content changed" } }
        fun rgb(c: Int) = listOf(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f).map { COSFloat(it) }
        var changed = 0
        for (it in obj.items.filter { !it.image }.sortedByDescending { it.start }) {
            t.list.add(it.end + 1, Operator.getOperator("Q"))
            val head = ArrayList<Any>()
            head += Operator.getOperator("q")
            if (fill != null) { head.addAll(rgb(fill)); head += Operator.getOperator("rg") }
            if (stroke != null) { head.addAll(rgb(stroke)); head += Operator.getOperator("RG") }
            t.list.addAll(it.start, head)
            changed++
        }
        require(changed > 0) { "no vector paths" }
        PdfEngine.writeTokens(d, page, t.list)
        PdfEngine.saveVerified(d, out)
    }

    /**
     * Real erase of [area] (display space): paths mostly inside are removed, images fully inside are removed and
     * images that only overlap have their pixels replaced. Partially intersecting vector paths are clipped.
     * Text is removed separately by the caller.
     */
    fun eraseGraphics(src: File, out: File, pageIndex: Int, area: RectF2, password: String? = null): EraseResult = PdfEngine.withDoc(src, password) { d ->
        val page = d.getPage(pageIndex); val g = PdfEngine.geom(page)
        val t = PdfEngine.tokens(page)
        val all = items(page, g, t)
        var paths = 0; var images = 0
        val clipped = mutableListOf<GfxItem>()
        fun inter(a: RectF2, b: RectF2): Float = max(0f, min(a.right, b.right) - max(a.left, b.left)) * max(0f, min(a.bottom, b.bottom) - max(a.top, b.top))
        val removeRanges = ArrayList<IntRange>()
        for (it in all) {
            val ia = inter(it.bounds, area); if (ia <= 0f) continue
            val frac = ia / max(0.01f, it.bounds.width * it.bounds.height)
            if (!it.image) {
                if (frac >= 0.98f) removeRanges += it.start..it.end else clipped += it
                paths++
            } else if (frac >= 0.98f) { removeRanges += it.start..it.end; images++ }
            else {
                // paint the erased part of the picture white (e.g. a signature or a stamp on a scanned page)
                val name = t.list[it.start] as? COSName ?: continue
                val xo = page.resources?.getXObject(name) as? PDImageXObject ?: continue
                val bmp0 = Pictures156.bitmap(xo) ?: continue
                val bmp = bmp0.copy(Bitmap.Config.ARGB_8888, true)
                // image unit square -> display bounds (axis-aligned images: scans, photos)
                val bx = it.bounds
                val fx0 = (max(area.left, bx.left) - bx.left) / bx.width; val fx1 = (min(area.right, bx.right) - bx.left) / bx.width
                val fy0 = (max(area.top, bx.top) - bx.top) / bx.height; val fy1 = (min(area.bottom, bx.bottom) - bx.top) / bx.height
                // the image's own orientation relative to the page (flipped matrices are common)
                val flipX = it.ctm[0] < 0; val flipY = it.ctm[3] > 0 == (g.rotation == 0 || g.rotation == 180)
                val px0 = (if (flipX) 1 - fx1 else fx0) * bmp.width; val px1 = (if (flipX) 1 - fx0 else fx1) * bmp.width
                val py0 = (if (flipY) fy0 else 1 - fy1) * bmp.height; val py1 = (if (flipY) fy1 else 1 - fy0) * bmp.height
                Canvas(bmp).drawRect(px0, py0, px1, py1, Paint().apply { color = Color.WHITE; style = Paint.Style.FILL })
                val jpeg = (xo.suffix == "jpg" || xo.suffix == "jpeg") && !xo.cosObject.containsKey(COSName.SMASK) && !xo.cosObject.containsKey(COSName.MASK)
                val ni = if (jpeg) JPEGFactory.createFromImage(d, bmp, 0.9f) else LosslessFactory.createFromImage(d, bmp)
                val newName = page.resources.add(ni)
                t.list[it.start] = newName
                images++
            }
        }
        val deletions = removeRanges.associateBy { it.first }
        val clips = clipped.associateBy { it.start }
        for (index in (deletions.keys + clips.keys).sortedDescending()) {
            val deletion = deletions[index]
            if (deletion != null) {
                repeat(deletion.last - deletion.first + 1) { t.list.removeAt(index) }
                continue
            }
            val item = clips.getValue(index)
            val inverse = Affine.inv(item.ctm)
            val tokens = mutableListOf<Any>(Operator.getOperator("q"))
            fun appendPolygon(rect: RectF2) {
                val corners = listOf(rect.left to rect.top, rect.right to rect.top, rect.right to rect.bottom, rect.left to rect.bottom)
                corners.forEachIndexed { corner, (x, y) ->
                    val user = g.toUser(x, y)
                    val point = Affine.apply(inverse, user[0], user[1])
                    tokens.add(COSFloat(point[0]))
                    tokens.add(COSFloat(point[1]))
                    tokens.add(Operator.getOperator(if (corner == 0) "m" else "l"))
                }
                tokens.add(Operator.getOperator("h"))
            }
            appendPolygon(RectF2(0f, 0f, g.width, g.height))
            appendPolygon(RectF2(max(0f, area.left), max(0f, area.top), min(g.width, area.right), min(g.height, area.bottom)))
            tokens.add(Operator.getOperator("W*"))
            tokens.add(Operator.getOperator("n"))
            t.list.add(item.end + 1, Operator.getOperator("Q"))
            t.list.addAll(index, tokens)
        }
        PdfEngine.writeTokens(d, page, t.list)
        PdfEngine.saveVerified(d, out)
        EraseResult(0, paths, images, false)
    }

    @Suppress("unused") private fun r(v: Float) = v.roundToInt()
}
