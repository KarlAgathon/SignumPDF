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
import io.github.karlagathon.signumpdf.pdf.PageScan
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.TextRun
import io.github.karlagathon.signumpdf.ui.WsMode

enum class Tool { SELECT, TEXT, IMAGE, SIGNATURE, RECT, ELLIPSE, LINE, INK, HIGHLIGHT, UNDERLINE, STRIKE, NOTE }

data class NativeSel(val page: Int, val img: ImageObj, val bounds: RectF2)

sealed interface Dlg {
    data class EditRun(val page: Int, val run: TextRun) : Dlg
    data class NewText(val page: Int, val x: Float, val y: Float, val existing: Overlay?) : Dlg
    data class Note(val page: Int, val x: Float, val y: Float) : Dlg
    data class Outline(val items: List<OutlineEntry>) : Dlg
    data class Props(val overlay: Overlay) : Dlg
    data class CopyPages(val overlay: Overlay) : Dlg
    data class Link(val uri: String) : Dlg
    data object Search : Dlg
    data object GoTo : Dlg
    data object Save : Dlg
    data object Close : Dlg
    data object PrintChoice : Dlg
    data object Ocr : Dlg
    data object Forms : Dlg
    data object Watermark : Dlg
    data object Protect : Dlg
    data object Compress : Dlg
    data object Export : Dlg
    data object Info : Dlg
    data object SigWarn : Dlg
    data object SigChooser : Dlg
    data object Restricted : Dlg
    data object RedactConfirm : Dlg
}

class WsState(val s: DocumentSession, initialMode: WsMode) {
    var mode by mutableStateOf(initialMode)
    var tool by mutableStateOf(Tool.SELECT)
    var selected by mutableStateOf<String?>(null)
    var live by mutableStateOf<Overlay?>(null)
    var zoom by mutableFloatStateOf(1f)
    val scans = mutableStateMapOf<String, PageScan>()
    var nativeSel by mutableStateOf<NativeSel?>(null)
    var pendingPlace by mutableStateOf<Overlay?>(null)
    var pendingField by mutableStateOf<io.github.karlagathon.signumpdf.pdf.PdfTools.NewField?>(null)
    var dialog by mutableStateOf<Dlg?>(null)
    var sheet by mutableStateOf(false)
    var inkColor by mutableIntStateOf(0xFF1A237E.toInt())
    var inkWidth by mutableFloatStateOf(1.6f)
    var markColor by mutableIntStateOf(0xFFFFEB3B.toInt())
    var sigWarned = false
    var pageTexts: Pair<String, List<String>>? = null

    fun scanKey(page: Int) = s.current.rev.name + "#" + page

    val overlays: List<Overlay> get() {
        val l = live
        return if (l == null) s.current.overlays else s.current.overlays.map { if (it.id == l.id) l else it }
    }

    fun selectedOverlay(): Overlay? = overlays.firstOrNull { it.id == selected }

    fun update(o: Overlay) { live = null; s.setOverlays(s.current.overlays.map { if (it.id == o.id) o else it }) }
    fun add(o: Overlay) { s.setOverlays(s.current.overlays + o); selected = o.id }
    fun remove(id: String) { if (selected == id) selected = null; s.setOverlays(s.current.overlays.filter { it.id != id }) }
}

/** Overlay clipboard shared across documents. */
object OverlayClipboard { var item: Overlay? = null }
