package io.github.karlagathon.signumpdf.pdf

import org.json.JSONArray
import org.json.JSONObject

/**
 * Page geometry. "Display space" = the page as the user sees it (CropBox, /Rotate applied), origin top-left,
 * y down, unit = PDF point. It is a fixed affine function of PDF user space, independent of zoom/screen,
 * so every edit is stored in page coordinates and converted exactly when written into the PDF.
 */
data class PageGeom(
    val llx: Float, val lly: Float, val urx: Float, val ury: Float,
    val rotation: Int,
) {
    val cropW get() = urx - llx
    val cropH get() = ury - lly
    val width get() = if (rotation == 90 || rotation == 270) cropH else cropW
    val height get() = if (rotation == 90 || rotation == 270) cropW else cropH

    /** display -> PDF user space */
    fun toUser(dx: Float, dy: Float): FloatArray = when (rotation) {
        90 -> floatArrayOf(llx + dy, lly + dx)
        180 -> floatArrayOf(urx - dx, lly + dy)
        270 -> floatArrayOf(urx - dy, ury - dx)
        else -> floatArrayOf(llx + dx, ury - dy)
    }

    /** PDF user space -> display */
    fun toDisplay(x: Float, y: Float): FloatArray = when (rotation) {
        90 -> floatArrayOf(y - lly, x - llx)
        180 -> floatArrayOf(urx - x, y - lly)
        270 -> floatArrayOf(ury - y, urx - x)
        else -> floatArrayOf(x - llx, ury - y)
    }
}

data class RectF2(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
    fun contains(x: Float, y: Float, slop: Float = 0f) = x >= left - slop && x <= right + slop && y >= top - slop && y <= bottom + slop
    fun toJson(): JSONArray = JSONArray().put(left.toDouble()).put(top.toDouble()).put(right.toDouble()).put(bottom.toDouble())
    companion object {
        fun fromJson(a: JSONArray) = RectF2(a.getDouble(0).toFloat(), a.getDouble(1).toFloat(), a.getDouble(2).toFloat(), a.getDouble(3).toFloat())
    }
}

/** REDACT = a pending redaction mark; never written by export, only applied by Redactor into a new copy. */
enum class OverlayKind { TEXT, IMAGE, SIGNATURE, RECT, ELLIPSE, LINE, ARROW, TRIANGLE, INK, REDACT, WHITEOUT }

/** An annotation that already exists in the PDF (old signature stamp, ink, shape, comment...), in display space. */
data class AnnotHit(val index: Int, val bounds: RectF2, val subtype: String, val contents: String = "",
    /** 1.5.3: one rectangle per marked line (highlight, underline …), and the date when the PDF has one */
    val lines: List<RectF2> = emptyList(), val date: Long? = null, val argb: Int? = null,
    /** 1.5.6: how strong the line is (1 = thin) and how much is seen through (null = the PDF does not say) */
    val width: Float = 1f, val opacity: Float? = null)

/**
 * An object placed by the user that is not yet written into the PDF content. Lives in the draft (undoable,
 * movable, survives restarts) and is written as real page content (or an editable stamp) on Save/Print/Share.
 * Geometry is in display space (points): centre, size, clockwise rotation in degrees.
 */
data class Overlay(
    val id: String,
    val kind: OverlayKind,
    val page: Int,
    val cx: Float, val cy: Float, val w: Float, val h: Float,
    val rotation: Float = 0f,
    val text: String = "",
    val fontSize: Float = 14f,
    val bold: Boolean = false,
    val color: Int = 0xFF000000.toInt(),
    val strokeWidth: Float = 2f,
    val ref: String = "",          // signature id or image file path
    val points: List<Float> = emptyList(), // INK: x0,y0,x1,y1... display space
    val lockAspect: Boolean = true,
    val filled: Boolean = false,
    val rounded: Boolean = false,
    val fontFamilyId: String = DocumentFonts.DEFAULT_ID,
    val italic: Boolean = false,
    /** text objects: underlined (1.2.2) */
    val underline: Boolean = false,
    /** text objects: struck through (Uredi v2, 15.12.2026) */
    val strike: Boolean = false,
    /** text objects: marker colour behind the text, 0 = none (Uredi v2) */
    val highlight: Int = 0,
    /** 1.4.5 item 36: text alignment — 0 left, 1 centre, 2 right, 3 justified (last line of a paragraph stays left) */
    val align: Int = 0,
) {
    /**
     * INK points mapped from where they were drawn into the object's current box (after move/resize), optionally
     * rotated about the centre – so freehand drawings can be moved, scaled and rotated like other objects.
     */
    fun inkPoints(withRotation: Boolean): List<Float> {
        if (points.size < 2) return points
        val xs = points.filterIndexed { i, _ -> i % 2 == 0 }; val ys = points.filterIndexed { i, _ -> i % 2 == 1 }
        val x0 = xs.min(); val y0 = ys.min()
        val pw = (xs.max() - x0).coerceAtLeast(0.001f); val ph = (ys.max() - y0).coerceAtLeast(0.001f)
        val sx = if (xs.max() - x0 < 0.01f) 0f else w / pw; val sy = if (ys.max() - y0 < 0.01f) 0f else h / ph
        val r = Math.toRadians(rotation.toDouble()); val c = kotlin.math.cos(r).toFloat(); val s = kotlin.math.sin(r).toFloat()
        val out = ArrayList<Float>(points.size)
        var i = 0
        while (i + 1 < points.size) {
            val lx = (points[i] - x0) * sx - w / 2; val ly = (points[i + 1] - y0) * sy - h / 2
            if (withRotation) { out += cx + lx * c - ly * s; out += cy + lx * s + ly * c } else { out += cx + lx; out += cy + ly }
            i += 2
        }
        return out
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("k", kind.name).put("p", page).put("cx", cx.toDouble()).put("cy", cy.toDouble())
        .put("w", w.toDouble()).put("h", h.toDouble()).put("r", rotation.toDouble()).put("t", text)
        .put("fs", fontSize.toDouble()).put("b", bold).put("c", color).put("sw", strokeWidth.toDouble())
        .put("ref", ref).put("pts", JSONArray().apply { points.forEach { put(it.toDouble()) } }).put("la", lockAspect).put("fill", filled).put("rounded", rounded).put("fontFamilyId", fontFamilyId).put("italic", italic).put("u", underline).put("st", strike).put("hl", highlight).put("al", align)

    companion object {
        fun fromJson(o: JSONObject): Overlay {
            val pts = o.optJSONArray("pts")
            return Overlay(
                id = o.getString("id"), kind = OverlayKind.valueOf(o.getString("k")), page = o.getInt("p"),
                cx = o.getDouble("cx").toFloat(), cy = o.getDouble("cy").toFloat(), w = o.getDouble("w").toFloat(),
                h = o.getDouble("h").toFloat(), rotation = o.optDouble("r", 0.0).toFloat(), text = o.optString("t"),
                fontSize = o.optDouble("fs", 14.0).toFloat(), bold = o.optBoolean("b"), color = o.optInt("c", 0xFF000000.toInt()),
                strokeWidth = o.optDouble("sw", 2.0).toFloat(), ref = o.optString("ref"),
                points = if (pts == null) emptyList() else (0 until pts.length()).map { pts.getDouble(it).toFloat() },
                lockAspect = o.optBoolean("la", true),
                filled = o.optBoolean("fill"),
                rounded = o.optBoolean("rounded"),
                fontFamilyId = o.optString("fontFamilyId", DocumentFonts.DEFAULT_ID),
                italic = o.optBoolean("italic"),
                underline = o.optBoolean("u"),
                strike = o.optBoolean("st"),
                highlight = o.optInt("hl", 0),
                align = o.optInt("al", 0).coerceIn(0, 3),
            )
        }
    }
}

/** A line/run of existing text on a page, mapped back to the content-stream operators that draw it. */
data class TextRun(
    val opIndices: List<Int>,
    val text: String,
    val bounds: RectF2,          // display space
    val fontName: String,
    val fontSize: Float,
    val unicodeComplete: Boolean,
    /** Invisible text (OCR layer over a scanned image): editing it must also change what is visible. */
    val invisible: Boolean = false,
    /** 1.8.0: the colour the document itself gives to the letters; null = a pattern, an outline or see-through, then it is measured on the page */
    val ink: Int? = null,
)

/** An existing image XObject drawn directly in the page content stream. */
data class ImageObj(val opIndex: Int, val bounds: RectF2, val pxW: Int, val pxH: Int)

data class LinkObj(val bounds: RectF2, val uri: String?, val pageIndex: Int?)

/** One selectable character (display space). [spaceBefore] = a word gap precedes it on the same line. */
data class CharBox(val text: String, val box: RectF2, val run: Int, val spaceBefore: Boolean)

data class PageScan(val runs: List<TextRun>, val images: List<ImageObj>, val links: List<LinkObj>, val hasText: Boolean, val chars: List<CharBox> = emptyList())

/** Optional formatting for a text replacement (forces drawing with the embedded DejaVu font). */
data class TextFormat(val bold: Boolean, val sizeFactor: Float = 1f, val color: Int? = null,
    val fontFamilyId: String? = null, val italic: Boolean = false)

data class DocInfo(
    val pageCount: Int,
    val encrypted: Boolean,
    val hasSignatures: Boolean,
    val hasXfa: Boolean,
    val hasForm: Boolean,
    val canModify: Boolean,
    val canPrint: Boolean = true,
    val canCopy: Boolean = true,
    val canAnnotate: Boolean = true,
    val canFill: Boolean = true,
    val owner: Boolean = true,
    /** 1.2.3 Document Info: metadata as stored in the file; null = not present (shown as "Unknown") */
    val title: String? = null,
    val author: String? = null,
    val subject: String? = null,
    val keywords: String? = null,
    val creator: String? = null,
    val producer: String? = null,
    /** epoch milliseconds */
    val created: Long? = null,
    val modified: Long? = null,
    val version: String? = null,
    /** first page size in PDF points (1/72 inch) */
    val pageWidthPt: Float? = null,
    val pageHeightPt: Float? = null,
    val fieldCount: Int = 0,
    val signatureCount: Int = 0,
)

enum class EditMode { NATIVE, SUBSTITUTED, SCAN_COVERED }
data class EditResult(val mode: EditMode, val verified: Boolean, val note: String = "")

class PdfPasswordException : Exception("password")
open class UnsupportedEditException(msg: String) : Exception(msg)
