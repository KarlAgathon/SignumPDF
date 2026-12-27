package io.github.karlagathon.signumpdf.pdf

import com.tom_roush.pdfbox.contentstream.PDFStreamEngine
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.contentstream.operator.OperatorProcessor
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColor
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColorN
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColorSpace
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceCMYKColor
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceGrayColor
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceRGBColor
import com.tom_roush.pdfbox.contentstream.operator.state.Concatenate
import com.tom_roush.pdfbox.contentstream.operator.state.Restore
import com.tom_roush.pdfbox.contentstream.operator.state.Save
import com.tom_roush.pdfbox.contentstream.operator.state.SetGraphicsStateParameters
import com.tom_roush.pdfbox.contentstream.operator.state.SetMatrix
import com.tom_roush.pdfbox.contentstream.operator.text.BeginText
import com.tom_roush.pdfbox.contentstream.operator.text.EndText
import com.tom_roush.pdfbox.contentstream.operator.text.MoveText
import com.tom_roush.pdfbox.contentstream.operator.text.MoveTextSetLeading
import com.tom_roush.pdfbox.contentstream.operator.text.NextLine
import com.tom_roush.pdfbox.contentstream.operator.text.SetCharSpacing
import com.tom_roush.pdfbox.contentstream.operator.text.SetFontAndSize
import com.tom_roush.pdfbox.contentstream.operator.text.SetTextHorizontalScaling
import com.tom_roush.pdfbox.contentstream.operator.text.SetTextLeading
import com.tom_roush.pdfbox.contentstream.operator.text.SetTextRenderingMode
import com.tom_roush.pdfbox.contentstream.operator.text.SetTextRise
import com.tom_roush.pdfbox.contentstream.operator.text.SetWordSpacing
import com.tom_roush.pdfbox.contentstream.operator.text.ShowText
import com.tom_roush.pdfbox.contentstream.operator.text.ShowTextAdjusted
import com.tom_roush.pdfbox.contentstream.operator.text.ShowTextLine
import com.tom_roush.pdfbox.contentstream.operator.text.ShowTextLineAndSpace
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType3Font
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.util.Matrix
import com.tom_roush.pdfbox.util.Vector
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** One glyph as painted by a top-level content-stream operator. */
class GlyphRec(
    val opIndex: Int,
    val unicode: String?,
    val x0: Float, val y0: Float, val x1: Float, val y1: Float, // display-space bbox
    val baseX: Float, val baseY: Float,                          // display-space origin
    val size: Float,
    val font: PDFont,
    val color: Int,
    val trm: FloatArray,                                         // a b c d e f in user space
    val adv: Float = 0f,                                         // advance along the text direction (user space)
    val invisible: Boolean = false,                              // rendering mode 3 (e.g. OCR text layer)
    val ink: Int? = null,
)

class ImageRec(val opIndex: Int, val ctm: FloatArray, val bounds: RectF2, val pxW: Int, val pxH: Int)

/**
 * Walks the page content stream and records which top-level operator painted which glyph / image.
 * Operator indices match the token order of PDFStreamParser on the same page, so edits can be written back
 * into exactly those operators. Content inside form XObjects / Type3 glyph procedures is reported as not
 * directly editable (depth > 0).
 */
class ContentScanner(private val page: PDPage, private val geom: PageGeom) : PDFStreamEngine() {
    val glyphs = ArrayList<GlyphRec>()
    val images = ArrayList<ImageRec>()
    var nestedTextSeen = false
        private set
    private var opIndex = -1
    private var depth = 0

    init {
        addOperator(BeginText()); addOperator(EndText()); addOperator(Concatenate()); addOperator(Save())
        addOperator(Restore()); addOperator(SetGraphicsStateParameters()); addOperator(SetMatrix())
        addOperator(SetFontAndSize()); addOperator(ShowText()); addOperator(ShowTextAdjusted()); addOperator(ShowTextLine())
        addOperator(ShowTextLineAndSpace()); addOperator(MoveText()); addOperator(MoveTextSetLeading()); addOperator(NextLine())
        addOperator(SetCharSpacing()); addOperator(SetWordSpacing()); addOperator(SetTextHorizontalScaling())
        addOperator(SetTextLeading()); addOperator(SetTextRenderingMode()); addOperator(SetTextRise())
        addOperator(SetNonStrokingColor()); addOperator(SetNonStrokingColorN()); addOperator(SetNonStrokingColorSpace())
        addOperator(SetNonStrokingDeviceCMYKColor()); addOperator(SetNonStrokingDeviceGrayColor()); addOperator(SetNonStrokingDeviceRGBColor())
        addOperator(DoOp())
    }

    fun scan(): ContentScanner { processPage(page); return this }

    // 1.2.4: PDFBox runs some operators through others (T* → Td, ' → T* + Tj, " → Tw Tc ' …). Only operators that
    // are really in the content stream are counted; before, every T* shifted the index of all following operators,
    // so a later edit could address the wrong operator.
    private var inOperator = false

    override fun processOperator(operator: Operator, operands: MutableList<COSBase>) {
        if (inOperator) { super.processOperator(operator, operands); return }
        if (depth == 0) opIndex++
        inOperator = true
        try { super.processOperator(operator, operands) } finally { inOperator = false }
    }

    override fun showType3Glyph(textRenderingMatrix: Matrix, font: PDType3Font, code: Int, unicode: String?, displacement: Vector) {
        // Never run Type3 glyph procedures here: they would disturb operator counting. Record the glyph only.
        showGlyph(textRenderingMatrix, font, code, unicode, displacement)
    }

    override fun showGlyph(textRenderingMatrix: Matrix, font: PDFont, code: Int, unicode: String?, displacement: Vector) {
        if (depth > 0) { nestedTextSeen = true; return }
        val m = textRenderingMatrix
        val a = m.scaleX; val b = m.shearY; val c = m.shearX; val d = m.scaleY; val e = m.translateX; val f = m.translateY
        val w = displacement.x
        fun pt(x: Float, y: Float): FloatArray = geom.toDisplay(a * x + c * y + e, b * x + d * y + f)
        val p = arrayOf(pt(0f, -0.22f), pt(w, -0.22f), pt(w, 0.9f), pt(0f, 0.9f))
        val o = pt(0f, 0f)
        val size = hypot(c.toDouble(), d.toDouble()).toFloat()
        val filled = runCatching { graphicsState.nonStrokingColor.toRGB() }.getOrNull(); val color = filled ?: 0
        val plain = graphicsState.textState.renderingMode?.isFill != false && graphicsState.nonStrokeAlphaConstant >= .99
        glyphs += GlyphRec(
            opIndex, unicode,
            p.minOf { it[0] }, p.minOf { it[1] }, p.maxOf { it[0] }, p.maxOf { it[1] },
            o[0], o[1], size, font, color, floatArrayOf(a, b, c, d, e, f),
            hypot(a.toDouble(), b.toDouble()).toFloat() * w,
            graphicsState.textState.renderingMode == com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode.NEITHER,
            if (plain) filled else null,
        )
    }

    private inner class DoOp : OperatorProcessor() {
        override fun getName(): String = "Do"
        override fun process(operator: Operator, operands: MutableList<COSBase>) {
            val name = operands.firstOrNull() as? COSName ?: return
            val res = resources ?: return
            val x = runCatching { res.getXObject(name) }.getOrNull() ?: return
            when (x) {
                is PDImageXObject -> if (depth == 0) {
                    val m = graphicsState.currentTransformationMatrix
                    val ctm = floatArrayOf(m.scaleX, m.shearY, m.shearX, m.scaleY, m.translateX, m.translateY)
                    val corners = listOf(0f to 0f, 1f to 0f, 1f to 1f, 0f to 1f).map { (u, v) ->
                        geom.toDisplay(ctm[0] * u + ctm[2] * v + ctm[4], ctm[1] * u + ctm[3] * v + ctm[5])
                    }
                    images += ImageRec(
                        opIndex, ctm,
                        RectF2(corners.minOf { it[0] }, corners.minOf { it[1] }, corners.maxOf { it[0] }, corners.maxOf { it[1] }),
                        x.width, x.height,
                    )
                }
                is PDFormXObject -> { depth++; try { showForm(x) } finally { depth-- } }
                else -> Unit
            }
        }
    }

    /** Groups glyphs into editable line runs. */
    fun runs(): List<Pair<TextRun, List<GlyphRec>>> {
        val out = ArrayList<Pair<TextRun, List<GlyphRec>>>()
        var cur = ArrayList<GlyphRec>()
        fun flush() {
            if (cur.isEmpty()) return
            val sb = StringBuilder()
            var complete = true
            for ((i, g) in cur.withIndex()) {
                if (i > 0) {
                    val prev = cur[i - 1]
                    val gap = g.x0 - prev.x1
                    if (gap > prev.size * 0.18f && sb.isNotEmpty() && sb.last() != ' ' && g.unicode != " ") sb.append(' ')
                }
                if (g.unicode == null) { complete = false; sb.append('�') } else sb.append(g.unicode)
            }
            val text = sb.toString()
            if (text.isNotBlank()) {
                val f = cur.first()
                out += TextRun(
                    opIndices = cur.map { it.opIndex }.distinct(),
                    text = text.trim(),
                    bounds = RectF2(cur.minOf { it.x0 }, cur.minOf { it.y0 }, cur.maxOf { it.x1 }, cur.maxOf { it.y1 }),
                    fontName = runCatching { f.font.name ?: "" }.getOrDefault(""),
                    fontSize = f.size,
                    unicodeComplete = complete,
                    invisible = cur.all { it.invisible },
                    ink = cur.filter { !it.unicode.isNullOrBlank() }.groupingBy { it.ink }.eachCount().maxByOrNull { it.value }?.key,
                ) to ArrayList(cur)
            }
            cur = ArrayList()
        }
        for (g in glyphs) {
            val last = cur.lastOrNull()
            if (last != null) {
                val sameLine = abs(g.baseY - last.baseY) < max(1f, min(g.size, last.size) * 0.35f)
                val gap = g.x0 - last.x1
                val close = gap > -last.size * 0.6f && gap < last.size * 2.2f
                val sameFont = g.font === last.font && abs(g.size - last.size) < 0.5f
                if (!(sameLine && close && sameFont)) flush()
            }
            cur.add(g)
        }
        flush()
        return out
    }
}
