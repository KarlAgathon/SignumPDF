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
/** [band] = left and right edge of the table column that is meant (1.6.1), null = the running text from [a] to [b] */
data class TextSel(val page: Int, val a: Int, val b: Int, val band: Pair<Float, Float>? = null) { fun norm() = if (a <= b) this else TextSel(page, b, a, band) }

/** Inline (on-page) editing of an existing text line. */
data class InlineEdit(val page: Int, val run: io.github.karlagathon.signumpdf.pdf.TextRun, val text: String, val bold: Boolean, val sizeFactor: Float, val color: Int?)

/** Formatting is separate from the preview sample and the actual document text. */
data class NewTextStyle(val familyId: String, val size: Float, val bold: Boolean, val italic: Boolean, val color: Int,
                        val underline: Boolean = false, val strike: Boolean = false, val highlight: Int = 0) {
    fun encode() = listOf(familyId, size.toString(), bold.toString(), italic.toString(), underline.toString(), color.toString(),
        strike.toString(), highlight.toString()).joinToString("|")

    companion object {
        /** the remembered style, or null when none was confirmed yet / the stored value is unusable */
        fun decode(value: String): NewTextStyle? {
            val p = value.split('|')
            if ((p.size != 6 && p.size != 8) || p[0].isBlank()) return null
            val size = p[1].toFloatOrNull()?.takeIf { it.isFinite() && it in 4f..200f } ?: return null
            val color = p[5].toIntOrNull() ?: return null
            return NewTextStyle(p[0], size, p[2] == "true", p[3] == "true", color, p[4] == "true",
                p.getOrNull(6) == "true", p.getOrNull(7)?.toIntOrNull() ?: 0)
        }

        /** what a new text starts with: the last confirmed style, else the app default */
        fun remembered(defaultFamily: String, defaultSize: Float = 12f): NewTextStyle =
            decode(io.github.karlagathon.signumpdf.data.Prefs.lastTextStyle)
                ?.takeIf { io.github.karlagathon.signumpdf.pdf.DocumentFonts.catalog.any { f -> f.id == it.familyId } }
                ?: NewTextStyle(defaultFamily, defaultSize, false, false, 0xFF000000.toInt())

        /** keep this style for every next text (called only on a confirmed Done, never on Cancel) */
        fun remember(style: NewTextStyle) = io.github.karlagathon.signumpdf.data.Prefs.putLastTextStyle(style.encode())
    }
}

data class NewTextDraft(val id: String, val page: Int, val x: Float, val y: Float, val style: NewTextStyle,
                        val revision: java.io.File, val text: String = "",
                        val dateHint: io.github.karlagathon.signumpdf.pdf.DateHint? = null,
                        /** id of the text object being edited in place (1.2.2); null = new text */
                        val editing: String? = null,
                        /** caret position when editing starts; -1 = end */
                        val caret: Int = -1,
                        /** 1.4.9: alignment chosen while typing (TextLayout145.LEFT…JUSTIFY); -1 = the remembered one */
                        val align: Int = -1)

/**
 * Inline editing of text that is part of the PDF (1.2.2). [d] is the selection / line found by the engine;
 * [family] null = keep the original font (Match original), otherwise a bundled font with the given style.
 */
data class NativeTextEdit(val d: Dlg, val page: Int, val rect: io.github.karlagathon.signumpdf.pdf.RectF2, val original: String,
                          val text: String, val baseSize: Float?, val canStyle: Boolean, val family: String? = null,
                          val bold: Boolean = false, val italic: Boolean = false, val color: Int? = null,
                          val size: Float? = null, val caret: Int = -1, val rev: java.io.File? = null)

/** A real form text / choice field being typed into (Fill Form, 1.2.3); [text] is committed as the field value. */
data class FieldEdit(val w: io.github.karlagathon.signumpdf.pdf.FormWidget, val text: String, val rev: java.io.File, val align: Int = w.align)

/**
 * Continuous Smart Fill over the real form fields (1.2.3 item 19): activated once, walks the fields in order;
 * every value is applied only by the user's tap on it. [order] holds widget keys ("field#index").
 */
data class SmartFillRun(val order: List<String>, val index: Int, val applied: Int = 0, val skipped: Int = 0) {
    val current get() = order.getOrNull(index)
}

/** A tapped place waiting for the user's choice in the Smart Fill menu; [spot] null while it is being read. */
data class SmartPick(val page: Int, val x: Float, val y: Float, val spot: io.github.karlagathon.signumpdf.pdf.SfSpot?,
                     val fieldName: String? = null)

sealed interface Dlg {
    /** next update: empty form fields found before Save / Share */
    data class Unfilled(val missing: List<io.github.karlagathon.signumpdf.pdf.FormCheck.Missing>, val then: () -> Unit) : Dlg
    /** next update: large file before Share — offer a smaller copy */
    data class ShareSize(val bytes: Long) : Dlg
    /** 1.2.6 C01: earlier versions of this document */
    data object Versions : Dlg
    data class EditRun(val page: Int, val run: TextRun) : Dlg
    /** Edit exactly the selected text: one part per selected line (run + selected area on that line). */
    data class EditSel(val page: Int, val text: String, val parts: List<Pair<List<Int>, io.github.karlagathon.signumpdf.pdf.RectF2>>, val scanned: Boolean, val caseOnly: Boolean = false, val revision: java.io.File? = null, val run: TextRun? = null,
                       /** 1.5.6: the run of the first line, also when several lines are chosen; [styled] = every letter is known, so it can be coloured */
                       val first: TextRun? = run, val styled: Boolean = false) : Dlg
    data class NewText(val page: Int, val x: Float, val y: Float, val existing: Overlay?, val dateHint: io.github.karlagathon.signumpdf.pdf.DateHint? = null) : Dlg
    data class PageCrop(val page: Int) : Dlg
    /** beta.26: crop a picture that is part of the PDF */
    data class ImageCrop(val sel: NativeSel) : Dlg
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
    /** 1.3.7 beta.3 (redesign 1.20): pages, pages per sheet, with or without changes — then Android's print dialog */
    data object PrintSheet : Dlg
    /** 1.3.7 beta.4 (redesign 1.19): what to share — format, pages, password, lock, hidden info */
    data object ShareSheet : Dlg
    /** 1.3.7 beta.8 (redesign 1.17): choose the pictures to save as PNG */
    data object ImagePicker : Dlg
    data object Ocr : Dlg
    data object Forms : Dlg
    /** Smart Fill: detect fields, review, explicit apply (1.2.2) */
    data object SmartFill : Dlg
    data object Watermark : Dlg
    data object Protect : Dlg
    data object Compress : Dlg
    data object Export : Dlg
    data object Info : Dlg
    /** 1.3.8: move the open document's file to the trash */
    data class TrashDoc(val path: String) : Dlg
    /** 1.4.0: long press on the page — select the page image, mark text here, copy the line */
    data object SigWarn : Dlg
    data object SigChooser : Dlg
    data class SignatureSpot(val page: Int, val bounds: io.github.karlagathon.signumpdf.pdf.RectF2, val picking: Boolean = false) : Dlg
    data object Restricted : Dlg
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
    data object CloudConfirm : Dlg
    data object NanoDownload : Dlg
    data class Summary(val text: String, val mode: Int) : Dlg
    /** 1.4.0: summary — choose what and how long, then a result screen with page links */
    data object SummaryStart : Dlg
    data class SummaryResult(val result: io.github.karlagathon.signumpdf.ai.ExtractiveSummary.Result, val pages: Int, val nano: Boolean) : Dlg
    data class Translated(val src: String, val text: String, val from: String, val to: String) : Dlg
    /** 1.4.0: [pages] = the document's page texts when the whole document can be translated (scope tiles) */
    data class TranslatePick(val text: String, val pages: List<String>? = null) : Dlg
    data object FormData : Dlg
    /** 1.2.3 Edit Form: properties of a real field, and the confirmation before removing it */
    data class FieldProps(val w: io.github.karlagathon.signumpdf.pdf.FormWidget) : Dlg
    data class FieldRemove(val w: io.github.karlagathon.signumpdf.pdf.FormWidget) : Dlg
    /** 1.2.3: a pasted / copied object does not fit on the target page – the user chooses, nothing is cut off */
    data class NoFit(val overlay: Overlay) : Dlg
    data object MyDataPick : Dlg
}

/** Open workspaces by session id (weak), for device tests and diagnostics; never keeps a closed document alive. */
object WsStateRegistry {
    private val map = java.util.concurrent.ConcurrentHashMap<String, java.lang.ref.WeakReference<WsState>>()
    fun put(st: WsState) { map[st.s.id] = java.lang.ref.WeakReference(st) }
    fun find(id: String): WsState? = map[id]?.get()
}

class WsState(val s: DocumentSession, initialMode: WsMode) {
    init { WsStateRegistry.put(this) }
    var mode by mutableStateOf(initialMode)
    var tool by mutableStateOf(Tool.SELECT)
    var selected by mutableStateOf<String?>(null)
    var live by mutableStateOf<Overlay?>(null)
    var zoom by mutableFloatStateOf(1f)
    val scans = mutableStateMapOf<String, PageScan>()
    var nativeSel by mutableStateOf<NativeSel?>(null)
    /** 1.5.9: a picture of the PDF that was just picked; when nothing is done with it the document goes back to what it was */
    var lifted159 by mutableStateOf<Pair<io.github.karlagathon.signumpdf.data.HistEntry, String>?>(null)
    /** 1.4.6 item 4: a part of a scanned page chosen with a tap, and the "what do you mean?" question */
    var region146 by mutableStateOf<RegionSel?>(null)
    var regionAsk146 by mutableStateOf<RegionAsk?>(null)
    /** an annotation already in the PDF (old signature, ink, shape, comment) chosen for removal */
    var annotSel by mutableStateOf<Pair<Int, io.github.karlagathon.signumpdf.pdf.AnnotHit>?>(null)
    var pendingPlace by mutableStateOf<Overlay?>(null)
    var textSel by mutableStateOf<TextSel?>(null)
    /** 1.3.7 beta floating edit menu: collapsed into the edge button, the open submenu ("colour", "more", ...) */
    var paletteCollapsed by mutableStateOf(false)
    /** 1.3.8: the tool card and the Smart Fill card hidden to their left-edge tab (kept until the user calls them back) */
    var dockHidden by mutableStateOf(false)
    var sfHidden by mutableStateOf(false)
    /** Uredi v2: the Text tool stays chosen — after one text, the next tap on an empty spot starts another */
    var textChain by mutableStateOf(false)
    /** Uredi v2: where the tool dock is (empty = the tools; "draw", "draw/shapes", "insert/stamp" …) */
    var dockPath by mutableStateOf(listOf<String>())
    var paletteSub by mutableStateOf<String?>(null)
    /** where each visible page is on screen: top-left in root pixels and pixels per PDF point */
    /** 1.6.2: the part of a page that is shown (left, top, right, bottom as shares); with cut margins the hidden rest lies under the next page */
    var lensPage162: Int? = null
    var frame162: (Int) -> FloatArray = { io.github.karlagathon.signumpdf.ui.read.Trim157.WHOLE }
    val pagePlacement = mutableStateMapOf<Int, Pair<androidx.compose.ui.geometry.Offset, Float>>()
    var selAnchor = 0
    var selAnchorEnd = 0
    var selDragging by mutableStateOf(false)
    var objectGesture = false
    /** Pen colour including the pen style's transparency (marker). */
    fun penColor(): Int = (inkColor and 0x00FFFFFF) or (((penStyle.alpha * inkOpacity).toInt().coerceIn(20, 255)) shl 24)
    var inlineEdit by mutableStateOf<InlineEdit?>(null)
    var nativeEdit by mutableStateOf<NativeTextEdit?>(null)
    /** Smart Fill on tap (1.2.2): only after the user chose the Smart Fill icon; one tap, then it ends */
    var smartTap by mutableStateOf(false)
    var smartPick by mutableStateOf<SmartPick?>(null)
    /** zoom before / after the automatic edit zoom, to restore it when the user did not zoom by hand */
    var autoZoom: Pair<Float, Float>? = null
    /** 1.8.0: the view before a menu brought the chosen thing nearer */
    internal var menuZoom180: NearZoom180? = null
    /** 1.8.0: page and middle of what is chosen, in points */
    fun near180(): Triple<Int, Float, Float>? = selectedOverlay()?.let { Triple(it.page, it.cx, it.cy) }
        ?: textSel?.let { t -> scans[scanKey(t.page)]?.let { sc -> selectionLines(sc, t.norm()) }?.takeIf { it.isNotEmpty() }?.let { l -> Triple(t.page, (l.minOf { it.left } + l.maxOf { it.right }) / 2, (l.minOf { it.top } + l.maxOf { it.bottom }) / 2) } }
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
            NewTextStyle(o.fontFamilyId, o.fontSize, o.bold, o.italic, o.color, o.underline, o.strike, o.highlight), s.current.rev, o.text,
            editing = o.id, caret = caret, align = o.align)
    }

    fun cancelNewText() {
        newTextStyle = null
        newTextDraft = null
        tool = Tool.SELECT
    }
    // ---------------- 1.2.3 one interaction controller: Fill Form, Smart Fill run, Edit Form, precision
    /** real form widgets per revision file name (display space); loaded once per revision */
    val formWidgets = mutableStateMapOf<String, List<io.github.karlagathon.signumpdf.pdf.FormWidget>>()
    fun widgetsNow(): List<io.github.karlagathon.signumpdf.pdf.FormWidget>? = formWidgets[s.current.rev.name]
    fun widgetAt(page: Int, x: Float, y: Float): io.github.karlagathon.signumpdf.pdf.FormWidget? =
        widgetsNow()?.filter { it.page == page && !it.hidden && it.bounds.contains(x, y, 2f) }
            ?.minByOrNull { it.bounds.width * it.bounds.height }
    /** the last loaded widget list (kept while the next revision is being read) */
    var lastWidgets: List<io.github.karlagathon.signumpdf.pdf.FormWidget> = emptyList()
    /** next update: empty fields the user chose to go back to, and where they are in that list */
    var missingQueue by mutableStateOf<List<io.github.karlagathon.signumpdf.pdf.FormCheck.Missing>>(emptyList())
    var missingIndex by mutableStateOf(0)
    /** revision whose empty fields the user already accepted ("Continue anyway") */
    var missingAccepted: Any? = null
    var goToMissing: (io.github.karlagathon.signumpdf.pdf.FormCheck.Missing) -> Unit = {}
    /** Edit Form: widget to select once the next revision is loaded (after duplicate / add) */
    var formSelectKey: String? = null
    var fieldEdit by mutableStateOf<FieldEdit?>(null)
    /** filling fields: one Done ends the whole session (item 22) */
    var fillSession by mutableStateOf(false)
    /** the page layout (fit whole page) that was active when the fill session started; kept to avoid jumps */
    var fillFit = false
    var choicePick by mutableStateOf<io.github.karlagathon.signumpdf.pdf.FormWidget?>(null)
    var sfRun by mutableStateOf<SmartFillRun?>(null)
    /** Edit Form: deliberate structure editing of real fields (item 23); never active while filling */
    var formEditMode by mutableStateOf(false)
    var formSel by mutableStateOf<io.github.karlagathon.signumpdf.pdf.FormWidget?>(null)
    var formLive by mutableStateOf<io.github.karlagathon.signumpdf.pdf.RectF2?>(null)
    var formAdd by mutableStateOf<io.github.karlagathon.signumpdf.pdf.NewFormField?>(null)
    var formAddOptions: List<String> = emptyList()
    /** precision step for the D-pad in millimetres (item 21) */
    var precisionMm by mutableFloatStateOf(1f)
    var precisionOpen by mutableStateOf(false)
    /** 1.4.0 item 24: the move pad shows by itself for a selected text box; hidden to its own left tab by the user */
    var padHidden by mutableStateOf(false)
    /** 1.4.2: a tapped object shows its handles; its menu stays closed until the ⋯ is tapped */
    var objectMenuClosed by mutableStateOf(false)
    /** an object that has just been made keeps its menu open (new text) */
    var keepMenuFor by mutableStateOf<String?>(null)
    /** where the object was when the pad first moved it (Vrati) */
    var padStart by mutableStateOf<Overlay?>(null)
    /** 1.4.3: where the text being typed started (id, x, y) — the pad's Undo and offset */
    var padDraftStart by mutableStateOf<Triple<String, Float, Float>?>(null)
    /** where the user dragged the pad (pixels from its home at the bottom right) */
    /** 1.8.0: where the user put the joystick himself; when it would lie on the chosen thing it steps aside only for that one */
    var padHome180: androidx.compose.ui.geometry.Offset? = null
    var padOffset by mutableStateOf(androidx.compose.ui.geometry.Offset.Zero)
    /** explicit "Select object": a tap on an added text selects it instead of editing (item 20) */
    var selectObjects by mutableStateOf(false)
    var pendingField by mutableStateOf<io.github.karlagathon.signumpdf.pdf.PdfTools.NewField?>(null)
    var pendingFieldOptions: List<String> = emptyList()
    // ---------------- 1.4.4 Smart Editing (owner's package, 17.12.2026)
    /** the open submenu of the main bar: "edit", "insert" or null (main bar) — one at a time */
    var bar144 by mutableStateOf<String?>(null)
    /** the one open choice list above the bar ("save", "shapes", "date", "time"…), null = none */
    var choice144 by mutableStateOf<String?>(null)
    /** the one expanded control of the left dock: "text", "shapes", "move" or null (all minimized) */
    var dock144 by mutableStateOf<String?>(null)
    /** the selected object's ⋯ context menu, and its Arrange page */
    var ctxMenu144 by mutableStateOf(false)
    var ctxArrange144 by mutableStateOf(false)
    /** live alignment guides while an object is dragged (page, vertical x list, horizontal y list), never saved */
    /** 1.6.1: the open group of the one bar ("text", "text/size", "colour" …), the last copy waits for its place, a finger was held on an empty place */
    private var openGroup161 by mutableStateOf<String?>(null)
    /** 1.7.9 (owner 26.12.2026): Move is no row of the bar any more; from everywhere it opens the classic joystick */
    var group161: String?
        get() = openGroup161
        set(v) { if (v == "move") { openGroup161 = null; padHidden = false; io.github.karlagathon.signumpdf.data.Prefs.padAway179 = false; wantMove179 = true; dock144 = "move" } else openGroup161 = v }
    /** Move was asked for, but what is moved (a lifted word, a part of the page) is chosen only a moment later: the joystick waits for it */
    var wantMove179 by mutableStateOf(false)
    internal var grid161 by mutableStateOf<Grid161?>(null)
    /** the knob of the bar is held: neither the bar nor the page moves away meanwhile */
    var knob161 by mutableStateOf(false)
    var copied161 by mutableStateOf(false)
    var pasteAt161 by mutableStateOf<Triple<Int, Float, Float>?>(null)
    var guides144 by mutableStateOf<Triple<Int, List<Float>, List<Float>>?>(null)
    /** the keyboard was hidden with the keyboard chip / Back while a text stays open for editing */
    var imeHidden144 by mutableStateOf(false)
    /** what the INSERT menu places with the next tap (a ready object: date / time text, shape …) */
    // ---------------- 1.5.3
    /** editing: a tap picks what to change, the bar shows only the tools for that thing */
    var editing153 by mutableStateOf(false)
    /** the open step of a tool ("size", "move") */
    var sub153 by mutableStateOf<String?>(null)
    /** the list to open ("fonts", "colour") as soon as the chosen text is open for typing */
    var want153 by mutableStateOf<String?>(null)
    /** the note picked in My notes: circled on the page, with its small panel */
    var note153 by mutableStateOf<Note153?>(null)
    /** 1.5.4: the marking bar is open while reading, and the tool that stays switched on */
    var marking154 by mutableStateOf(false)
    /** 1.5.7: lying down the whole page is shown instead of the text from edge to edge */
    var whole157 by mutableStateOf(false)
    var markTool154 by mutableStateOf<io.github.karlagathon.signumpdf.ui.components.MarkTool154?>(null)
    val markBar154 = io.github.karlagathon.signumpdf.ui.components.MarkBarState154()
    /** 1.5.9, one bar: the row that is open ("doc", "insert", "shapes" …; null = closed), its place (the same as for chosen text), and what it needs from the screen */
    var one159 by mutableStateOf<String?>(null)
    val oneBar159 = io.github.karlagathon.signumpdf.ui.components.BarSpot157("mark")
    internal var does159 by mutableStateOf<Does159?>(null)
    /** the list whose order is being changed: 0 text, 1 insert, 2 picture, 3 document; -1 = none */
    var editBar159 by mutableStateOf(-1)
    /** the version of the document when Insert was chosen; null = nothing is being inserted */
    var inserting159 by mutableStateOf<Any?>(null)

    /** 1.5.9: numbers, dates, addresses … of the pages that were looked at (by [scanKey]), the one that was touched, the wide magnifier */
    val spots159 = mutableStateMapOf<String, List<io.github.karlagathon.signumpdf.pdf.Touch159.Spot>>()
    var touched159 by mutableStateOf<Pair<Int, io.github.karlagathon.signumpdf.pdf.Touch159.Spot>?>(null)
    var lens159 by mutableStateOf(false)
    /** 1.6.0: it makes room for the words that were chosen with it, and is there again afterwards */
    val lensOn160 get() = lens159 && !editing153 && (textSel == null || selDragging)
    /** where the magnifier opens: page and place on it; null = the middle of the screen */
    var lensAt159: Triple<Int, Float, Float>? = null
    /** 1.7.3: the words that were marked on the page when the magnifier was asked for; they stay marked in it */
    var lensSel173: TextSel? = null

    /** the first tab of the order / on-off sheet (0 main, 1 Edit, 2 Insert) */
    var orderTab153 by mutableIntStateOf(0)

    /** never greyed: a document that may not be changed says why */
    /** 1.7.9 (owner and Leo 26.12.2026): a thing was only touched: its handles and the joystick, no bar; the page is clean again as soon as it is let go */
    var quick179 by mutableStateOf(false)
    /** the bar of editing is open; false = it waits in the three dots */
    var bar179 by mutableStateOf(false)
    /** 1.8.0: a page chosen in the list of bookmarks; -1 = none */
    var goPage180 by mutableIntStateOf(-1)
    /** 1.8.0: the part of the text menu that was used last (0 text, 1 colour, 2 more) */
    /** the menu of a text: 2 = what to do with it (three dots), otherwise how it looks (Tt) */
    var tab180 by mutableIntStateOf(0)
    /** 1.8.0: upper and lower edge in the window of what was being worked on when a menu was called */
    var work180 by mutableStateOf<Pair<Float, Float>?>(null)
    /** 1.8.5: the place of the document in the window, and the copy that shines for a moment */
    var view185 = androidx.compose.ui.geometry.Rect.Zero
    var glow185 by mutableStateOf<String?>(null)
    /** 1.8.5: scrolls the pages by so many pixels and says how far they really went (set by the workspace) */
    var move185: (suspend (Float) -> Float)? = null
    /** how far the paper is pushed beyond its end, because a menu that was put there by hand would cover what is chosen */
    var lift185 by mutableFloatStateOf(0f)
    var look185: (() -> Unit)? = null
    /** a menu that was put somewhere by hand lies on what is chosen: the page steps aside, the menu stays */
    suspend fun aside185(by: Float) {
        if (by == 0f) { look185?.invoke(); return }
        val went = move185?.invoke(by) ?: return
        val was = oneBar159.clear159; androidx.compose.runtime.withFrameNanos { }; look185?.invoke()
        if (look185 == null && went != 0f) oneBar159.clear159 = was?.let { it.first - went to it.second - went }
    }
    fun startEditing153(quick: Boolean = false): Boolean {
        if (s.info?.canModify != true) { dialog = Dlg.Restricted; return false }
        closeMenus144(); dock144 = null; sub153 = null; note153 = null; marking154 = false; markTool154 = null
        tool = Tool.SELECT; mode = WsMode.EDIT; editing153 = true; lens159 = false; quick179 = quick; bar179 = false
        return true
    }

    fun closeMenus144() { bar144 = null; choice144 = null; ctxMenu144 = false; ctxArrange144 = false }

    var dialog by mutableStateOf<Dlg?>(null)
    var sheet by mutableStateOf(false)
    /** All tools: the open group (-1 = the overview) */
    var category185 by mutableIntStateOf(-1)
    /** 1.5.6: the search of this document */
    internal val search156 = io.github.karlagathon.signumpdf.ui.components.Search156()
    /** the last pictures of the pages on screen: they stay until the changed page is drawn */
    val lastBitmaps156 = object : LinkedHashMap<Int, android.graphics.Bitmap>(8, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, android.graphics.Bitmap>?) = size > 4
    }
    /** the look a tapped mark is about to get (null = not being changed) */
    var noteLook156 by mutableStateOf<io.github.karlagathon.signumpdf.ui.components.MarkStyle156?>(null)
    fun applyNoteLook156(actions: DocActions) {
        val n = note153; val look = noteLook156; noteLook156 = null
        val hit = n?.hit ?: return
        if (look == null || (look.argb == hit.argb && look.width == hit.width && look.opacity == hit.opacity)) return
        note153 = null; actions.restyleAnnotation(n.page, hit, look.argb, look)
    }
    // the draw panel starts with the last used pen (1.2.3 item 07)
    var inkColor by mutableIntStateOf(io.github.karlagathon.signumpdf.data.Prefs.penColor)
    var inkWidth by mutableFloatStateOf(io.github.karlagathon.signumpdf.data.Prefs.penWidth)
    var penStyle by mutableStateOf(runCatching { PenStyle.valueOf(io.github.karlagathon.signumpdf.data.Prefs.penStyle) }.getOrDefault(PenStyle.PEN))
    var inkOpacity by mutableFloatStateOf(io.github.karlagathon.signumpdf.data.Prefs.penOpacity.coerceIn(0.1f, 1f))
    var drawPanel by mutableStateOf(true)
    fun rememberPen() = io.github.karlagathon.signumpdf.data.Prefs.putPen(penStyle.name, inkWidth, inkColor, inkOpacity)
    // 1.4.4: the SHAPES defaults are kept across documents and restarts
    var shapeColor by mutableIntStateOf(io.github.karlagathon.signumpdf.data.Prefs.shapeColor144)
    var shapeWidth by mutableFloatStateOf(io.github.karlagathon.signumpdf.data.Prefs.shapeWidth144)
    var markColor by mutableIntStateOf(0xFFFFEB3B.toInt())
    /** 1.4.5: an open style dialog — "colour" (items 18/19) or "ink" (item 21) */
    var style145 by mutableStateOf<String?>(null)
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

    fun update(o: Overlay) {
        live = null
        val before = s.current.overlays.firstOrNull { it.id == o.id }
        val kept = s.geoms.getOrNull(o.page)?.let { g -> PageBounds.keepInside(o, before, g) } ?: o
        s.setOverlays(s.current.overlays.map { if (it.id == o.id) kept else it })
    }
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
object OverlayClipboard {
    /** when it was copied: what was copied last wins, here or in another app */
    var at = 0L
        private set
    var item: Overlay? = null
        set(v) { field = v; at = if (v == null) 0L else System.currentTimeMillis() }
}

/** highlight: the chosen colour (yellow by default); underline / strike-through: red until the user picks a colour */
fun markupColorFor(type: io.github.karlagathon.signumpdf.pdf.MarkupType, color: Int, chosen: Boolean): Int =
    if (type == io.github.karlagathon.signumpdf.pdf.MarkupType.HIGHLIGHT || chosen) color else 0xFFD32F2F.toInt()

/** 1.8.0: how much nearer a menu brings the page, and in how many frames */
internal const val NEAR180 = 1.25f
internal const val NEAR180_STEPS = 12
internal class NearZoom180(val page: Int, val x: Float, val y: Float, val from: Float, val to: Float)
