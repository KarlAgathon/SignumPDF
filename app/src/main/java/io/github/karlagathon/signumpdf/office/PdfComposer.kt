package io.github.karlagathon.signumpdf.office

import android.graphics.BitmapFactory
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.util.Matrix
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import kotlin.math.max
import kotlin.math.min

data class TStyle(
    val bold: Boolean = false, val italic: Boolean = false, val size: Float = 11f,
    val color: Int = 0xFF000000.toInt(), val underline: Boolean = false,
)

sealed class Piece {
    class Txt(val text: String, val st: TStyle) : Piece()
    class Img(val bytes: ByteArray, val w: Float, val h: Float) : Piece()
}

class Placed(val piece: Piece, val text: String, val st: TStyle?, val width: Float, val height: Float)
class LaidLine(val items: List<Placed>, val width: Float, val ascent: Float, val height: Float)

enum class Align { LEFT, CENTER, RIGHT }

/**
 * Lays out styled text (and inline images) with the bundled DejaVu fonts (Unicode Latin, Cyrillic, Greek) and
 * draws it with PdfBox. Characters the fonts cannot show are replaced by '?' and counted, never silently dropped.
 * Italic is a slanted rendering of the regular face (no separate italic font is bundled).
 */
class PdfComposer(val doc: PDDocument) {
    val regular: PDFont = PdfEngine.loadFont(doc, false)
    val boldFont: PDFont = PdfEngine.loadFont(doc, true)
    private val encodable = HashMap<Char, Boolean>()
    private val images = HashMap<ByteArray, PDImageXObject?>()
    var replacedChars = 0
        private set
    var skippedImages = 0

    fun font(st: TStyle) = if (st.bold) boldFont else regular

    fun safe(s: String): String = buildString(s.length) {
        for (ch in s) {
            val ok = encodable.getOrPut(ch) { ch == ' ' || runCatching { regular.encode(ch.toString()); boldFont.encode(ch.toString()) }.isSuccess }
            if (ok) append(ch) else { append('?'); replacedChars++ }
        }
    }

    fun width(text: String, st: TStyle): Float = font(st).getStringWidth(safe(text)) / 1000f * st.size

    fun image(bytes: ByteArray): PDImageXObject? = images.getOrPut(bytes) {
        runCatching {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
            var sample = 1
            while (max(o.outWidth, o.outHeight) / sample > 2400) sample *= 2
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return@runCatching null
            if (bmp.hasAlpha()) LosslessFactory.createFromImage(doc, bmp) else JPEGFactory.createFromImage(doc, bmp, 0.9f)
        }.getOrNull().also { if (it == null) skippedImages++ }
    }

    /** Greedy line breaking. '\n' inside text forces a break. */
    fun layout(pieces: List<Piece>, maxW: Float, firstIndent: Float = 0f, emptySize: Float = 11f): List<LaidLine> {
        val lines = ArrayList<LaidLine>()
        var cur = ArrayList<Placed>()
        var w = firstIndent
        fun finish(force: Boolean) {
            while (cur.isNotEmpty() && cur.last().st != null && cur.last().text.isBlank()) { w -= cur.last().width; cur.removeAt(cur.size - 1) }
            if (cur.isEmpty() && !force) return
            val asc = cur.maxOfOrNull { if (it.st != null) it.st.size * 0.82f else it.height } ?: (emptySize * 0.82f)
            val h = cur.maxOfOrNull { if (it.st != null) it.st.size * 1.22f else it.height + 2f } ?: (emptySize * 1.22f)
            lines += LaidLine(merge(cur), max(0f, w), asc, h)
            cur = ArrayList(); w = 0f
        }
        for (p in pieces) when (p) {
            is Piece.Img -> {
                var iw = p.w; var ih = p.h
                if (iw > maxW) { ih *= maxW / iw; iw = maxW }
                if (w + iw > maxW && cur.isNotEmpty()) finish(false)
                cur += Placed(p, "", null, iw, ih); w += iw
            }
            is Piece.Txt -> {
                val tokens = Regex("\n|[ \t]+|[^ \t\n]+").findAll(p.text).map { it.value }
                for (t0 in tokens) {
                    if (t0 == "\n") { finish(true); continue }
                    val t = if (t0[0] == '\t') "    " else t0
                    if (t.isBlank() && cur.isEmpty()) continue
                    var tw = width(t, p.st)
                    if (w + tw > maxW && cur.isNotEmpty() && t.isNotBlank()) finish(false)
                    if (t.isBlank() && cur.isEmpty()) continue
                    var rest = t
                    while (tw > maxW - w && rest.length > 1) {
                        var k = rest.length
                        while (k > 1 && width(rest.substring(0, k), p.st) > maxW - w) k--
                        cur += Placed(p, rest.substring(0, k), p.st, width(rest.substring(0, k), p.st), p.st.size)
                        w += cur.last().width; finish(false)
                        rest = rest.substring(k); tw = width(rest, p.st)
                    }
                    cur += Placed(p, rest, p.st, tw, p.st.size); w += tw
                }
            }
        }
        finish(lines.isEmpty() || cur.isNotEmpty())
        return lines
    }

    private fun merge(items: List<Placed>): List<Placed> {
        val out = ArrayList<Placed>()
        for (it in items) {
            val l = out.lastOrNull()
            if (l != null && l.st != null && it.st != null && l.st == it.st) out[out.size - 1] = Placed(l.piece, l.text + it.text, l.st, l.width + it.width, l.height)
            else out += it
        }
        return out
    }

    /** Draws a laid-out line. [top] is measured from the page top; returns the line height. */
    fun drawLine(cs: PDPageContentStream, pageH: Float, line: LaidLine, x: Float, top: Float, maxW: Float, align: Align): Float {
        var cx = x + when (align) { Align.LEFT -> 0f; Align.CENTER -> (maxW - line.width) / 2; Align.RIGHT -> maxW - line.width }
        val baseline = pageH - (top + line.ascent + (line.height - line.ascent) * 0.35f)
        for (p in line.items) {
            val st = p.st
            if (st == null) {
                val img = image((p.piece as Piece.Img).bytes)
                if (img != null) cs.drawImage(img, cx, baseline, p.width, p.height)
            } else if (p.text.isNotEmpty()) {
                val c = st.color
                cs.beginText()
                cs.setFont(font(st), st.size)
                cs.setNonStrokingColor(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f)
                cs.setTextMatrix(Matrix(1f, 0f, if (st.italic) 0.2f else 0f, 1f, cx, baseline))
                cs.showText(io.github.karlagathon.signumpdf.pdf.TextShaping.visual(safe(p.text)))
                cs.endText()
                if (st.underline) {
                    cs.setStrokingColor(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f)
                    cs.setLineWidth(max(0.5f, st.size / 18f))
                    cs.moveTo(cx, baseline - st.size * 0.12f); cs.lineTo(cx + p.width, baseline - st.size * 0.12f); cs.stroke()
                }
            }
            cx += p.width
        }
        return line.height
    }

    fun rgb(cs: PDPageContentStream, c: Int, stroke: Boolean) {
        val r = ((c shr 16) and 255) / 255f; val g = ((c shr 8) and 255) / 255f; val b = (c and 255) / 255f
        if (stroke) cs.setStrokingColor(r, g, b) else cs.setNonStrokingColor(r, g, b)
    }
}

/** Top-to-bottom page flow for document-like content. */
class Flow(val c: PdfComposer, val size: PDRectangle, val mTop: Float, val mBottom: Float, val mLeft: Float, val mRight: Float) {
    lateinit var cs: PDPageContentStream
    var y = 0f
    var pages = 0
    val contentW get() = size.width - mLeft - mRight
    val bottom get() = size.height - mBottom
    private var open = false

    fun newPage() {
        if (open) cs.close()
        val p = PDPage(size); c.doc.addPage(p)
        cs = PDPageContentStream(c.doc, p)
        open = true; y = mTop; pages++
    }

    fun ensure(h: Float) { if (!open) newPage() else if (y + h > bottom && y > mTop + 0.5f) newPage() }

    fun lines(lines: List<LaidLine>, x: Float, w: Float, align: Align) {
        for (l in lines) { ensure(l.height); y += c.drawLine(cs, size.height, l, x, y, w, align) }
    }

    fun close() { if (open) cs.close(); open = false; if (pages == 0) { c.doc.addPage(PDPage(size)); pages = 1 } }

    fun hLine(x0: Float, x1: Float, yTop: Float, gray: Float = 0.55f, w: Float = 0.5f) {
        cs.setStrokingColor(gray, gray, gray); cs.setLineWidth(w)
        cs.moveTo(x0, size.height - yTop); cs.lineTo(x1, size.height - yTop); cs.stroke()
    }

    fun vLine(x: Float, y0: Float, y1: Float, gray: Float = 0.55f, w: Float = 0.5f) {
        cs.setStrokingColor(gray, gray, gray); cs.setLineWidth(w)
        cs.moveTo(x, size.height - y0); cs.lineTo(x, size.height - y1); cs.stroke()
    }

    @Suppress("unused") private fun unused() = min(0, 0)
}
