package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.karlagathon.signumpdf.data.DocumentSession
import io.github.karlagathon.signumpdf.pdf.ImageObj
import io.github.karlagathon.signumpdf.pdf.OutlineEntry
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageScan
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.TextRun
import io.github.karlagathon.signumpdf.ui.WsMode

enum class Tool { SELECT, SELECT_TEXT, TEXT, IMAGE, SIGNATURE, RECT, ELLIPSE, LINE, ARROW, TRIANGLE, INK, HIGHLIGHT, UNDERLINE, STRIKE, NOTE, ERASER }

/** Pen styles for freehand drawing: width multiplier and opacity. */
enum class PenStyle(val alpha: Int) { PEN(255), MARKER(110), BRUSH(200) }

data class NativeSel(val page: Int, val img: ImageObj, val bounds: RectF2, val graphic: io.github.karlagathon.signumpdf.pdf.GraphicObj? = null)

/** Text selection on one page: indices into PageScan.chars, inclusive, a <= b after [norm]. */
data class TextSel(val page: Int, val a: Int, val b: Int) { fun norm() = if (a <= b) this else TextSel(page, b, a) }

/** Inline (on-page) editing of an existing text line. */
data class InlineEdit(val page: Int, val run: io.github.karlagathon.signumpdf.pdf.TextRun, val text: String, val bold: Boolean, val sizeFactor: Float, val color: Int?)

/** Formatting is separate from the preview sample and the actual document text. */
data class NewTextStyle(val familyId: String, val size: Float, val bold: Boolean, val italic: Boolean, val color: Int,
                        val underline: Boolean = false)

data class NewTextDraft(val id: String, val page: Int, val x: Float, val y: Float, val style: NewTextStyle,
                        val revision: java.io.File, val text: String = "",
                        val dateHint: io.github.karlagathon.signumpdf.pdf.DateHint? = null,
                        /** id of the text object being edited in place (1.2.2); null = new text */
                        val editing: String? = null,
                        /** caret position when editing starts; -1 = end */
                        val caret: Int = -1)

/**
 * Inline editing of text that is part of the PDF (1.2.2). [d] is the selection / line found by the engine;
 * [family] null = keep the original font (Match original), otherwise a bundled font with the given style.
 */
data class NativeTextEdit(val d: Dlg, val page: Int, val rect: io.github.karlagathon.signumpdf.pdf.RectF2, val original: String,
                          val text: String, val baseSize: Float?, val canStyle: Boolean, val family: String? = null,
                          val bold: Boolean = false, val italic: Boolean = false, val color: Int? = null,
                          val size: Float? = null, val caret: Int = -1, val rev: java.io.File? = null)

/** A tapped place waiting for the user's choice in the Smart Fill menu; [spot] null while it is being read. */
data class SmartPick(val page: Int, val x: Float, val y: Float, val spot: io.github.karlagathon.signumpdf.pdf.SfSpot?,
                     val fieldName: String? = null)

sealed interface Dlg {
    data class EditRun(val page: Int, val run: TextRun) : Dlg
    /** Edit exactly the selected text: one part per selected line (run + selected area on that line). */
    data class EditSel(val page: Int, val text: String, val parts: List<Pair<List<Int>, io.github.karlagathon.signumpdf.pdf.RectF2>>, val scanned: Boolean, val caseOnly: Boolean = false, val revision: java.io.File? = null, val run: TextRun? = null) : Dlg
    data class NewText(val page: Int, val x: Float, val y: Float, val existing: Overlay?, val dateHint: io.github.karlagathon.signumpdf.pdf.DateHint? = null) : Dlg
    data class PageCrop(val page: Int) : Dlg
    data class Note(val page: Int, val x: Float, val y: Float) : Dlg
    data class Outline(val items: List<OutlineEntry>) : Dlg
    data class Props(val overlay: Overlay) : Dlg
    data class CopyPages(val overlay: Overlay) : Dlg
    data class Link(val uri: String) : Dlg
    data class History(val redo: Boolean) : Dlg
    data object Annotations : Dlg
    data object Search : Dlg
    data object GoTo : Dlg
    data object Save : Dlg
    data object Close : Dlg
    data object PrintChoice : Dlg
    data object Ocr : Dlg
    data object Forms : Dlg
    /** Smart Fill: detect fields, review, explicit apply (1.2.2) */
    data object SmartFill : Dlg
    data object Watermark : Dlg
    data object Protect : Dlg
    data object Compress : Dlg
    data object Export : Dlg
    data object Info : Dlg
    data object SigWarn : Dlg
    data object SigChooser : Dlg
    data class SignatureSpot(val page: Int, val bounds: io.github.karlagathon.signumpdf.pdf.RectF2, val picking: Boolean = false) : Dlg
    data object Restricted : Dlg
    data object Toolbar : Dlg
    data object SaveFormat : Dlg
    data object SaveLocal : Dlg
    data object DateTime : Dlg
    data class NoteView(val page: Int, val hit: io.github.karlagathon.signumpdf.pdf.AnnotHit) : Dlg
    data class Comment(val sel: TextSel) : Dlg
    data object RedactConfirm : Dlg
    data object CertSign : Dlg
    data object RedactPending : Dlg
    data class Verify(val results: List<io.github.karlagathon.signumpdf.sign.SigCheck>) : Dlg
    data object Stamp : Dlg
    data object RepeatMonth : Dlg
    data object PageNumbers : Dlg
    data object Thumbs : Dlg
    data class Bookmark(val page: Int) : Dlg
    data object CloudConfirm : Dlg
    data class Summary(val text: String, val mode: Int) : Dlg
    data class Translated(val src: String, val text: String, val from: io.github.karlagathon.signumpdf.ai.Translate.Lang, val to: io.github.karlagathon.signumpdf.ai.Translate.Lang) : Dlg
    data class TranslatePick(val text: String) : Dlg
    data object FormData : Dlg
    data object MyDataPick : Dlg
}

class WsState(val s: DocumentSession, initialMode: WsMode) {
    var mode by mutableStateOf(initialMode)
    var tool by mutableStateOf(Tool.SELECT)
    var selected by mutableStateOf<String?>(null)
    var live by mutableStateOf<Overlay?>(null)
    var zoom by mutableFloatStateOf(1f)
    val scans = mutableStateMapOf<String, PageScan>()
    var nativeSel by mutableStateOf<NativeSel?>(null)
    /** an annotation already in the PDF (old signature, ink, shape, comment) chosen for removal */
    var annotSel by mutableStateOf<Pair<Int, io.github.karlagathon.signumpdf.pdf.AnnotHit>?>(null)
    var pendingPlace by mutableStateOf<Overlay?>(null)
    var textSel by mutableStateOf<TextSel?>(null)
    var selAnchor = 0
    var selAnchorEnd = 0
    var selDragging by mutableStateOf(false)
    var objectGesture = false
    /** Pen colour including the pen style's transparency (marker). */
    fun penColor(): Int = (inkColor and 0x00FFFFFF) or (penStyle.alpha shl 24)
    var inlineEdit by mutableStateOf<InlineEdit?>(null)
    var nativeEdit by mutableStateOf<NativeTextEdit?>(null)
    /** Smart Fill on tap (1.2.2): only after the user chose the Smart Fill icon; one tap, then it ends */
    var smartTap by mutableStateOf(false)
    var smartPick by mutableStateOf<SmartPick?>(null)
    /** zoom before / after the automatic edit zoom, to restore it when the user did not zoom by hand */
    var autoZoom: Pair<Float, Float>? = null
    var newTextStyle by mutableStateOf<NewTextStyle?>(null)
    var newTextDraft by mutableStateOf<NewTextDraft?>(null)
    val placingText get() = newTextStyle != null || newTextDraft != null

    fun startNewText(page: Int, x: Float, y: Float, style: NewTextStyle,
                     dateHint: io.github.karlagathon.signumpdf.pdf.DateHint? = null) {
        if (s.info?.canModify != true) { dialog = Dlg.Restricted; return }
        val geom = s.geoms.getOrNull(page) ?: return
        val left = x.coerceIn(0f, (geom.width - style.size - 4f).coerceAtLeast(0f))
        val top = y.coerceIn(0f, (geom.height - style.size * 1.35f).coerceAtLeast(0f))
        selected = null; annotSel = null; nativeSel = null; textSel = null
        pendingPlace = null; pendingField = null
        newTextStyle = null
        tool = Tool.TEXT
        newTextDraft = NewTextDraft(java.util.UUID.randomUUID().toString(), page, left, top, style,
            s.current.rev, dateHint = dateHint)
    }

    /** Edit an existing text object in place: caret on the page, same style, one undo step on Done. */
    fun startEditOverlay(o: Overlay, caret: Int) {
        if (s.info?.canModify != true) { dialog = Dlg.Restricted; return }
        selected = null; annotSel = null; nativeSel = null; textSel = null
        pendingPlace = null; pendingField = null; newTextStyle = null
        tool = Tool.TEXT
        newTextDraft = NewTextDraft(java.util.UUID.randomUUID().toString(), o.page, o.cx - o.w / 2, o.cy - o.h / 2,
            NewTextStyle(o.fontFamilyId, o.fontSize, o.bold, o.italic, o.color, o.underline), s.current.rev, o.text,
            editing = o.id, caret = caret)
    }

    fun cancelNewText() {
        newTextStyle = null
        newTextDraft = null
        tool = Tool.SELECT
    }
    var pendingField by mutableStateOf<io.github.karlagathon.signumpdf.pdf.PdfTools.NewField?>(null)
    var pendingFieldOptions: List<String> = emptyList()
    var dialog by mutableStateOf<Dlg?>(null)
    var sheet by mutableStateOf(false)
    var searchHits by mutableStateOf<List<io.github.karlagathon.signumpdf.pdf.LocatedSearchHit>>(emptyList())
    var searchIndex by mutableIntStateOf(0)
    var inkColor by mutableIntStateOf(0xFF1A237E.toInt())
    var inkWidth by mutableFloatStateOf(1.6f)
    var penStyle by mutableStateOf(PenStyle.PEN)
    var shapeColor by mutableIntStateOf(0xFF1A237E.toInt())
    var shapeWidth by mutableFloatStateOf(2f)
    var markColor by mutableIntStateOf(0xFFFFEB3B.toInt())
    /** BUG 08: until the user picks a colour, highlight is yellow and underline / strike-through are red (shown in the menu) */
    var markColorChosen by mutableStateOf(false)
    fun markupColor(type: io.github.karlagathon.signumpdf.pdf.MarkupType): Int = markupColorFor(type, markColor, markColorChosen)
    var sigWarned = false
    var pageTexts: Pair<String, List<String>>? = null

    fun scanKey(page: Int) = s.current.rev.name + "#" + page

    val overlays: List<Overlay> get() {
        val l = live
        return if (l == null) s.current.overlays else s.current.overlays.map { if (it.id == l.id) l else it }
    }

    fun selectedOverlay(): Overlay? = overlays.firstOrNull { it.id == selected }

    fun update(o: Overlay) { live = null; s.setOverlays(s.current.overlays.map { if (it.id == o.id) o else it }) }
    fun add(o: Overlay) {
        if (s.info?.canModify != true) { dialog = Dlg.Restricted; return }
        val placed = try {
            when (o.kind) {
                OverlayKind.SIGNATURE -> o.copy(ref = io.github.karlagathon.signumpdf.sign.SignatureVault.place(o.ref, s.dir))
                OverlayKind.IMAGE -> {
                    val source = java.io.File(o.ref)
                    if (source.parentFile == s.dir) o else {
                        val target = java.io.File.createTempFile("placed_", ".img", s.dir)
                        source.copyTo(target, overwrite = true)
                        o.copy(ref = target.path)
                    }
                }
                else -> o
            }
        } catch (failure: Exception) {
            io.github.karlagathon.signumpdf.ui.App.fail(failure)
            return
        }
        s.setOverlays(s.current.overlays + placed)
        selected = placed.id
    }
    fun remove(id: String) { if (selected == id) selected = null; s.setOverlays(s.current.overlays.filter { it.id != id }) }
}

/** Overlay clipboard shared across documents. */
object OverlayClipboard { var item: Overlay? = null }

/** highlight: the chosen colour (yellow by default); underline / strike-through: red until the user picks a colour */
fun markupColorFor(type: io.github.karlagathon.signumpdf.pdf.MarkupType, color: Int, chosen: Boolean): Int =
    if (type == io.github.karlagathon.signumpdf.pdf.MarkupType.HIGHLIGHT || chosen) color else 0xFFD32F2F.toInt()
