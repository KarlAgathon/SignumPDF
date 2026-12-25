package io.github.karlagathon.signumpdf.ui.workspace

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.FlipToFront
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowRight
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Pages
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.DocumentFonts
import io.github.karlagathon.signumpdf.pdf.MarkupType
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.TextCase
import io.github.karlagathon.signumpdf.pdf.TextLayout145
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.BarItem157
import io.github.karlagathon.signumpdf.ui.components.rows165
import io.github.karlagathon.signumpdf.ui.components.Icons153
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

/*
 * 1.6.1 (owner 24.12.2026, idea A): one bar with six icons. An icon with a small gold triangle opens its group in the same row, the others
 * step aside, the arrow goes one step back. The same groups for a text that is typed, an added text and a text of the PDF.
 */

/** how a text looks, wherever it stands */
internal data class Look161(val text: String, val family: String, val size: Float, val bold: Boolean, val italic: Boolean, val underline: Boolean, val strike: Boolean, val color: Int, val highlight: Int, val align: Int)

/** Pure (tested): the steps of the bar */
internal object Path161 {
    fun back(path: String): String? = path.substringBeforeLast('/', "").ifEmpty { null }
    /** the group that is shown: [open] as far as it exists for the chosen thing */
    fun shown(open: String?, known: Set<String>): String? { var p = open; while (p != null && p !in known) p = back(p); return p }
    val SIZES = listOf(8f, 9f, 10f, 11f, 12f, 14f, 16f, 18f, 24f, 36f)
    /** one step larger or smaller */
    fun size(now: Float, up: Boolean): Float = ((if (up) kotlin.math.floor(now) + 1f else kotlin.math.ceil(now) - 1f)).coerceIn(5f, 150f)
}

/** the same object with another text or look, its left upper corner stays where it is */
internal fun relook161(ctx: Context, o: Overlay, l: Look161): Overlay {
    val n = o.copy(text = l.text, fontFamilyId = l.family, fontSize = l.size, bold = l.bold, italic = l.italic, underline = l.underline, strike = l.strike, color = l.color, highlight = l.highlight, align = l.align)
    if (n.text == o.text && n.fontFamilyId == o.fontFamilyId && n.fontSize == o.fontSize && n.bold == o.bold && n.italic == o.italic) return n
    val (w, h) = OverlayRender.measureText(ctx, n.text, n.fontSize, n.bold, n.fontFamilyId, n.italic)
    val r = Math.toRadians(o.rotation.toDouble()); val dx = (w - o.w) / 2; val dy = (h - o.h) / 2
    return n.copy(w = w, h = h, cx = o.cx + (dx * kotlin.math.cos(r) - dy * kotlin.math.sin(r)).toFloat(), cy = o.cy + (dx * kotlin.math.sin(r) + dy * kotlin.math.cos(r)).toFloat())
}

private fun lookOf161(o: Overlay) = Look161(o.text, o.fontFamilyId, o.fontSize, o.bold, o.italic, o.underline, o.strike, o.color, o.highlight, o.align)

/** what is shown in the bar now */
internal class Row161(val key: String, val items: List<BarItem157>, val words: Boolean, val back: (() -> Unit)?, val inside: (@Composable RowScope.() -> Unit)? = null)

@Composable
internal fun row161(st: WsState, actions: DocActions, h: BarHooks, keyboard: Pair<Boolean, () -> Unit>?): Row161? {
    val s = st.s; val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val d = st.does159
    val may = s.info?.canModify == true; val annotate = s.info?.canAnnotate == true; val copyable = s.info?.canCopy != false
    val draft = st.newTextDraft; val ts = if (draft == null) st.textSel else null
    val sel = if (draft == null) st.selectedOverlay() else null; val native = if (draft == null) st.nativeSel else null; val annot = if (draft == null) st.annotSel else null
    if (draft == null && ts == null && sel == null && native == null && annot == null) return null
    val typed = sel?.takeIf { it.kind == OverlayKind.TEXT }
    val isText = draft != null || ts != null || typed != null
    val picture = sel?.kind == OverlayKind.IMAGE || sel?.kind == OverlayKind.SIGNATURE || native != null
    val g = s.geoms.getOrNull(sel?.page ?: native?.page ?: draft?.page ?: ts?.page ?: 0)

    // ---------------------------------------------------------------- what the icons do
    val look: Look161? = when {
        draft != null -> draft.style.let { Look161(draft.text, it.familyId, it.size, it.bold, it.italic, it.underline, it.strike, it.color, it.highlight, if (draft.align >= 0) draft.align else 0) }
        typed != null -> lookOf161(typed)
        else -> null
    }
    fun change(f: (Look161) -> Look161) {
        val dr = st.newTextDraft; val o = st.selectedOverlay()
        when {
            dr != null -> { val n = f(dr.style.let { Look161(dr.text, it.familyId, it.size, it.bold, it.italic, it.underline, it.strike, it.color, it.highlight, if (dr.align >= 0) dr.align else 0) })
                st.newTextDraft = dr.copy(text = n.text, align = if (dr.align >= 0 || n.align != 0) n.align else dr.align, style = NewTextStyle(n.family, n.size, n.bold, n.italic, n.color, n.underline, n.strike, n.highlight)) }
            o?.kind == OverlayKind.TEXT -> { val n = relook161(ctx, o, f(lookOf161(o))); st.update(n)
                NewTextStyle.remember(NewTextStyle(n.fontFamilyId, n.fontSize, n.bold, n.italic, n.color, n.underline, n.strike, n.highlight)) }
            // a text of the PDF is taken out of the page first, then it is changed like any other
            ts != null -> actions.liftSelection(ts) { relook161(ctx, it, f(lookOf161(it))) }
        }
    }
    fun colour(c: Int) {
        val rgb = c and 0xFFFFFF; val o = st.selectedOverlay(); val an = st.annotSel; val n = st.nativeSel
        when {
            an != null -> actions.restyleAnnotation(an.first, an.second, rgb or (0xFF shl 24))
            n?.graphic != null -> actions.recolorGraphic(n, if (st.group161 == "picture/line") null else rgb or (0xFF shl 24), if (st.group161 == "picture/line") rgb or (0xFF shl 24) else null)
            o != null && o.kind != OverlayKind.TEXT -> { st.update(o.copy(color = rgb or (o.color and 0xFF000000.toInt()))); if (o.kind in SYMBOL_KINDS) { st.shapeColor = rgb or (0xFF shl 24); Prefs.shapeColor144 = st.shapeColor } }
            else -> change { it.copy(color = rgb or (it.color and 0xFF000000.toInt())) }
        }
    }
    fun open(p: String) { st.group161 = p }
    if (st.style145 == "any161") CustomColourDialog((look?.color ?: sel?.color ?: 0xFF1565C0.toInt()) or (0xFF shl 24), { st.style145 = null }) { c -> st.style145 = null; colour(c) }
    val open = st.group161

    // ---------------------------------------------------------------- names
    val nMore = stringResource(R.string.more); val nMove = stringResource(R.string.dp_move); val nCopy = stringResource(R.string.sel_copy_short); val nText = stringResource(R.string.text); val nColour = stringResource(R.string.sel_colour)
    val nSize = stringResource(R.string.sort_size); val nLess = stringResource(R.string.smaller); val nLarger = stringResource(R.string.larger); val nStrong = stringResource(R.string.w161_strength); val nDelete = stringResource(R.string.delete)
    val nPicture = stringResource(if (sel?.kind == OverlayKind.SIGNATURE) R.string.signature else R.string.image); val nShape = stringResource(R.string.shape)

    fun i(key: String, icon: ImageVector?, label: String, on: Boolean = false, enabled: Boolean = true, group: Boolean = false, draw: (@Composable () -> Unit)? = null, colour: Color? = null, run: () -> Unit) =
        BarItem157(key, icon, label, on, colour, draw, dim = !enabled, group = group, run = run)
    fun sub(key: String, icon: ImageVector?, label: String, path: String, enabled: Boolean = true, draw: (@Composable () -> Unit)? = null, colour: Color? = null) = i(key, icon, label, enabled = enabled, group = true, draw = draw, colour = colour) { open(path) }

    val rows = LinkedHashMap<String, () -> List<BarItem157>>()

    // ---------------------------------------------------------------- Text
    if (isText) {
        val b = stringResource(R.string.bold); val it0 = stringResource(R.string.italic); val u = stringResource(R.string.underline); val sk = stringResource(R.string.strikeout); val f = stringResource(R.string.d153_font); val cs = stringResource(R.string.d159_bar_case)
        rows["text"] = { listOf(
            sub("font", Icons.Outlined.FontDownload, f, "text/fonts", may), sub("size", Icons.Outlined.FormatSize, nSize, "text/size", may),
            i("bold", Icons.Outlined.FormatBold, b, look?.bold == true, may) { change { it.copy(bold = !it.bold) } }, i("italic", Icons.Outlined.FormatItalic, it0, look?.italic == true, may) { change { it.copy(italic = !it.italic) } },
            i("underline", Icons.Outlined.FormatUnderlined, u, look?.underline == true, if (ts != null) annotate else may) { if (ts != null) actions.markSelection(ts, MarkupType.UNDERLINE, null) else change { it.copy(underline = !it.underline) } },
            sub("case", null, cs, "text/case", may, draw = { Letters161("Aa") }),
            i("strike", Icons.Outlined.FormatStrikethrough, sk, look?.strike == true, if (ts != null) annotate else may) { if (ts != null) actions.markSelection(ts, MarkupType.STRIKEOUT, null) else change { it.copy(strike = !it.strike) } }) }
        val now = look?.size
        rows["text/size"] = { listOf(i("smaller", Icons.Outlined.Remove, nLess) { change { it.copy(size = Path161.size(it.size, false)) } },
            i("size_now", null, nSize, draw = { Letters161(if (now == null) "–" else formatPt(now), true) }) { }, i("larger", Icons.Outlined.Add, nLarger) { change { it.copy(size = Path161.size(it.size, true)) } }) +
            Path161.SIZES.map { v -> i("size_${v.toInt()}", null, formatPt(v), now != null && kotlin.math.abs(now - v) < .05f, draw = { Letters161(formatPt(v)) }) { change { it.copy(size = v) } } } }
        val cases = listOf(Triple(TextCase.UPPER, "AA", stringResource(R.string.text_case_upper)), Triple(TextCase.LOWER, "aa", stringResource(R.string.text_case_lower)),
            Triple(TextCase.SENTENCE, "Aa", stringResource(R.string.text_case_sentence)), Triple(TextCase.TITLE, "AaBb", stringResource(R.string.text_case_title)))
        val locale = LocalConfiguration.current.locales[0]
        rows["text/case"] = { cases.map { (c, sample, name) -> i("case_${c.name}", null, name, draw = { Letters161(sample) }) {
            val oneLine = ts != null && st.scans[st.scanKey(ts.page)]?.chars?.let { l -> l.getOrNull(ts.norm().a)?.run == l.getOrNull(ts.norm().b)?.run } == true
            if (ts != null && oneLine && s.info?.hasSignatures != true) actions.editSelection(ts, caseOnly = true, case = c) else change { it.copy(text = c.convert(it.text, locale)) } } } }
        rows["text/fonts"] = {
            val all = DocumentFonts.catalog; val first = (Prefs.favouriteFonts.toList() + Prefs.recentFonts).mapNotNull { id -> all.firstOrNull { it.id == id } }.distinct()
            (first + all.filter { it !in first }).map { fam -> i("font_${fam.id}", null, fam.name, look?.family == fam.id, draw = { FontSample161(fam.id) }) {
                Prefs.recentFonts = (listOf(fam.id) + Prefs.recentFonts).distinct().take(8); change { it.copy(family = fam.id) } } }
        }
    }

    // ---------------------------------------------------------------- Colour
    val inked = isText || (sel != null && !picture && sel.kind != OverlayKind.REDACT) || (annot != null && annot.second.subtype in setOf("Highlight", "Underline", "StrikeOut"))
    val nowColour = (look?.color ?: sel?.color)?.and(0xFFFFFF)
    val names = androidx.compose.ui.res.stringArrayResource(R.array.document_colors); val own = stringResource(R.string.colour_custom); val marker = stringResource(R.string.highlight); val none = stringResource(R.string.mk_none)
    fun dots(run: (Int) -> Unit): List<BarItem157> = PALETTE.mapIndexed { n, c -> i("colour_$n", null, names.getOrElse(n) { own }, nowColour == (c and 0xFFFFFF), colour = Color(c)) { run(c) } }
    if (inked || native?.graphic != null) {
        rows["colour"] = { dots(::colour).toMutableList().apply {
            // black, blue and red are the ones that are used; the rainbow and the marker stand right behind them
            val quick = listOf(0, 1, 8).map { this[it] }; removeAll(quick); addAll(0, quick)
            add(3, i("rainbow", null, own, group = true, draw = { Rainbow161() }) { st.style145 = "any161" })
            if (isText) add(4, sub("marker", Icons.Outlined.BorderColor, marker, "colour/mark"))
            if (annot == null && native == null) add(if (isText) 5 else 4, sub("strength", Icons.Outlined.Opacity, nStrong, "colour/strength"))
        } }
        if (isText) rows["colour/mark"] = {
            val marks = listOf(0x80FFEB3B, 0x8066BB6A, 0x8064B5F6, 0x80F48FB1, 0x80FFB74D).map { it.toInt() }
            marks.mapIndexed { n, m -> i("mark_$n", null, marker, look?.highlight == m, colour = Color(m or (0xFF shl 24))) {
                if (ts != null) { st.markColor = m or (0xFF shl 24); st.markColorChosen = true; actions.markSelection(ts, MarkupType.HIGHLIGHT, null) } else change { it.copy(highlight = if (it.highlight == m) 0 else m) } } } +
                (if (ts == null) listOf(i("mark_none", Icons.Outlined.Block, none, look?.highlight == 0) { change { it.copy(highlight = 0) } }) else emptyList()) }
        rows["colour/strength"] = { emptyList() }
    }

    // ---------------------------------------------------------------- Copy
    val nCut = stringResource(R.string.b144_cut); val nPaste = stringResource(R.string.paste); val nDouble = stringResource(R.string.duplicate)
    val board = ctx.getSystemService(ClipboardManager::class.java)
    val mayPaste = may && Clip161.any(ctx)
    rows["copy"] = when {
        draft != null -> ({ listOf(
            i("copy", Icons.Outlined.ContentCopy, nCopy, enabled = draft.text.isNotEmpty()) { board?.setPrimaryClip(ClipData.newPlainText("text", draft.text)); App.toast(App.str(R.string.d159_copied)) },
            i("cut", Icons.Outlined.ContentCut, nCut, enabled = draft.text.isNotEmpty()) { board?.setPrimaryClip(ClipData.newPlainText("text", draft.text)); st.newTextDraft = draft.copy(text = "") },
            i("paste", Icons.Outlined.ContentPaste, nPaste, enabled = board?.primaryClipDescription?.hasMimeType("text/*") == true) {
                board?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString()?.take(4000)?.let { t -> st.newTextDraft?.let { dr -> st.newTextDraft = dr.copy(text = dr.text + t) } } },
            i("all", Icons.Outlined.SelectAll, App.str(R.string.w160_all)) { SelectAll147.request() },
            i("delete", Icons.Outlined.Delete, nDelete, enabled = draft.text.isNotEmpty()) { st.newTextDraft = draft.copy(text = "") }) })
        ts != null -> ({ listOf(
            i("copy", Icons.Outlined.ContentCopy, nCopy, enabled = copyable) { Clip161.copyText(st, actions, ts, ctx) },
            i("cut", Icons.Outlined.ContentCut, nCut, enabled = may && copyable) { val t = ts; actions.copySelection(t); actions.eraseSelection(t) },
            i("paste", Icons.Outlined.ContentPaste, nPaste, enabled = mayPaste) { Clip161.paste(st, ctx) },
            i("duplicate", Icons.Outlined.FilterNone, nDouble, enabled = may) { actions.liftSelection(ts, cut = false) { o -> Clip161.below(st, o) } },
            i("delete", Icons.Outlined.Delete, nDelete, enabled = may) { actions.eraseSelection(ts) }) })
        native != null -> ({ listOfNotNull(
            if (native.graphic == null) i("duplicate", Icons.Outlined.FilterNone, nDouble, enabled = may) { actions.duplicateImage(native) } else null,
            i("paste", Icons.Outlined.ContentPaste, nPaste, enabled = mayPaste) { st.nativeSel = null; Clip161.paste(st, ctx) },
            i("delete", Icons.Outlined.Delete, nDelete, enabled = may) { actions.applyNativeImage(native, delete = true) }) })
        sel != null -> ({ listOf(
            i("copy", Icons.Outlined.ContentCopy, nCopy) { Clip161.copy(st, sel) }, i("cut", Icons.Outlined.ContentCut, nCut) { Clip161.copy(st, sel); st.remove(sel.id) },
            i("paste", Icons.Outlined.ContentPaste, nPaste, enabled = mayPaste) { Clip161.paste(st, ctx) }, i("duplicate", Icons.Outlined.FilterNone, nDouble) { Clip161.duplicate(st, sel) },
            i("delete", Icons.Outlined.Delete, nDelete) { st.remove(sel.id) }) })
        else -> ({ emptyList() })
    }

    // ---------------------------------------------------------------- Move
    val movable = draft != null || (sel != null) || native != null
    if (movable && g != null) {
        val m = remember(sel?.id, draft?.id, native?.img, st.group161 == "move") { Mover161(st, sel, draft, native) }
        val nl = stringResource(R.string.move_left); val nr = stringResource(R.string.move_right); val nu = stringResource(R.string.move_up); val nd = stringResource(R.string.move_down)
        val step = st.precisionMm; val nCentre = stringResource(R.string.dp_center); val nTurnL = stringResource(R.string.rotate_left_1); val nTurnR = stringResource(R.string.rotate_right_1); val nBackThere = stringResource(R.string.dp_undo)
        rows["move"] = { listOfNotNull(
            BarItem157("knob", null, nMove, draw = { Knob161(st, { x, y -> m.by(x * st.precisionMm, y * st.precisionMm) }, m::end, if (rows165() == 1) 72.dp else 104.dp) }) { },
            i("left", Icons.AutoMirrored.Outlined.ArrowBack, nl) { m.by(-step, 0f); m.end() }, i("right", Icons.AutoMirrored.Outlined.ArrowForward, nr) { m.by(step, 0f); m.end() },
            i("up", Icons.Outlined.ArrowUpward, nu) { m.by(0f, -step); m.end() }, i("down", Icons.Outlined.ArrowDownward, nd) { m.by(0f, step); m.end() },
            i("step", null, "${if (step < 1f) formatPt(step) else step.toInt().toString()} mm", draw = { Letters161(if (step < 1f) formatPt(step) else step.toInt().toString(), true, "mm") }) { st.precisionMm = when { step < 1f -> 1f; step < 5f -> 5f; else -> .5f } },
            i("centre", Icons.Outlined.CenterFocusStrong, nCentre) { m.centre() },
            if (sel != null && sel.kind != OverlayKind.REDACT) i("turn_left", Icons.Outlined.RotateLeft, nTurnL) { m.turn(-1f) } else null,
            if (sel != null && sel.kind != OverlayKind.REDACT) i("turn_right", Icons.Outlined.RotateRight, nTurnR) { m.turn(1f) } else null,
            i("start", Icons.Outlined.RestartAlt, nBackThere) { m.back() }) }
    }

    // ---------------------------------------------------------------- Picture, signature, shape
    val nTurn = stringResource(R.string.scan_rotate); val nSwap = stringResource(R.string.replace_image); val nCrop = stringResource(R.string.crop); val nFlipH = stringResource(R.string.flip_horizontal); val nFlipV = stringResource(R.string.flip_vertical)
    fun by(f: Float) { val o = st.selectedOverlay(); val n = st.nativeSel
        if (o != null) st.update(if (o.kind == OverlayKind.TEXT) relook161(ctx, o, lookOf161(o).copy(size = o.fontSize * f)) else Step153.scale(o, f)) else if (n != null && g != null) st.nativeSel = n.copy(bounds = Step153.scale(n.bounds, f, g.width, g.height)) }
    val sizes = { listOf(i("smaller", Icons.Outlined.Remove, nLess) { by(1 / 1.1f) }, i("larger", Icons.Outlined.Add, nLarger) { by(1.1f) }) }
    if (picture) {
        val whole = native != null && native.graphic == null && may
        val nInk = stringResource(R.string.i145_ink_short); val nBare = stringResource(R.string.img_no_background); val nFill = stringResource(R.string.vec_fill); val nLine = stringResource(R.string.vec_line)
        rows["picture"] = { sizes() + listOfNotNull(
            if (sel != null) i("turn", Icons.AutoMirrored.Outlined.RotateRight, nTurn) { st.update(Step153.turn(sel)) } else if (whole) i("turn", Icons.AutoMirrored.Outlined.RotateRight, nTurn) { actions.turnNativeImage(native!!) } else null,
            if (sel?.kind == OverlayKind.IMAGE) i("swap", Icons.Outlined.FindReplace, nSwap) { actions.replaceTarget = sel; actions.replaceNative = null; h.replaceImage() }
            else if (whole) i("swap", Icons.Outlined.FindReplace, nSwap) { actions.replaceNative = native; actions.replaceTarget = null; h.replaceImage() } else null,
            if (whole) i("crop", Icons.Outlined.Crop, nCrop) { st.dialog = Dlg.ImageCrop(native!!) } else null,
            if (sel != null) i("ink", Icons.Outlined.Tune, nInk) { st.style145 = "ink" } else null,
            if (sel?.kind == OverlayKind.IMAGE) i("flip_h", Icons.Outlined.Flip, nFlipH) { actions.flipImage(sel, true) } else if (whole) i("flip_h", Icons.Outlined.Flip, nFlipH) { actions.editNativeImage(native!!, flipH = true) } else null,
            if (sel?.kind == OverlayKind.IMAGE) i("flip_v", Icons.Outlined.SwapVert, nFlipV) { actions.flipImage(sel, false) } else if (whole) i("flip_v", Icons.Outlined.SwapVert, nFlipV) { actions.editNativeImage(native!!, flipV = true) } else null,
            if (whole) sub("strength", Icons.Outlined.Opacity, nStrong, "picture/strength") else null,
            if (whole) i("bare", Icons.Outlined.AutoAwesome, nBare) { actions.removeImageBackground(native!!) } else null,
            if (native?.graphic?.items?.any { !it.image } == true && may) sub("fill", Icons.Outlined.FormatColorFill, nFill, "picture/fill") else null,
            if (native?.graphic?.items?.any { !it.image } == true && may) sub("line", Icons.Outlined.BorderColor, nLine, "picture/line") else null) }
        if (whole) rows["picture/strength"] = { listOf(75, 50, 25).map { p -> i("strength_$p", null, "$p %", draw = { Letters161("$p", true, "%") }) { actions.editNativeImage(native!!, opacity = p / 100f) } } }
        if (native?.graphic != null) { rows["picture/fill"] = { dots(::colour) }; rows["picture/line"] = { dots(::colour) } }
    }
    val shape = sel != null && !isText && !picture
    if (shape) rows["shape"] = { sizes() + listOfNotNull(
        if (sel!!.kind != OverlayKind.REDACT) i("turn", Icons.AutoMirrored.Outlined.RotateRight, nTurn) { st.update(Step153.turn(sel)) } else null) +
        (if (sel!!.kind in setOf(OverlayKind.WHITEOUT, OverlayKind.REDACT)) emptyList() else listOf(1f, 2f, 4f, 8f).map { w -> i("width_${w.toInt()}", null, "${w.toInt()} pt", sel.strokeWidth == w, draw = { Stroke161(w) }) { st.update(sel.copy(strokeWidth = w)) } }) }

    // ---------------------------------------------------------------- More
    val nAlign = stringResource(R.string.a145_alignment); val nList = stringResource(R.string.l145_list); val nArrange = stringResource(R.string.n165_layers); val nWrite = stringResource(if (ts != null) R.string.d153_change else R.string.mk_write)
    val nNote = stringResource(R.string.note); val nPrint = stringResource(R.string.t_print); val nPages = stringResource(R.string.n165_repeat); val nHide = stringResource(R.string.n165_minimize); val nTranslate = stringResource(R.string.translate)
    val nCover = stringResource(R.string.b144_cover); val nProps = stringResource(R.string.properties); val nPng = stringResource(R.string.img_save_png); val nDash = stringResource(R.string.d159_bar_dashed)
    val nFront = stringResource(R.string.b144_front); val nForward = stringResource(R.string.b144_forward); val nBackward = stringResource(R.string.b144_backward); val nToBack = stringResource(R.string.b144_to_back)
    val samePage = if (sel == null) emptyList() else s.current.overlays.filter { it.page == sel.page }; val at = samePage.indexOfFirst { it.id == sel?.id }
    val hideIt = i("hide", Icons.Outlined.KeyboardDoubleArrowRight, nHide) { st.oneBar159.hide() }
    fun printBounds(p: Int, b: RectF2) = actions.printSelection(p, b)
    val dates = draft?.dateHint?.suggestions(remember { java.util.Date() }, LocalConfiguration.current.locales[0].language)
    val extras: Map<String, io.github.karlagathon.signumpdf.ui.components.MarkExtra154> = if (ts == null) emptyMap() else textExtras159(st, actions, ts).filter { it.key in setOf("all", "translate", "aloud", "dashed", "print") }.associateBy { it.key }
    rows["more"] = { when {
        draft != null -> listOfNotNull(
            dates?.getOrNull(0)?.let { v -> i("date", Icons.Outlined.Event, v) { st.newTextDraft = st.newTextDraft?.copy(text = v) } }, dates?.getOrNull(1)?.let { v -> i("time", Icons.Outlined.Schedule, v) { st.newTextDraft = st.newTextDraft?.copy(text = v) } },
            sub("align", Icons.AutoMirrored.Outlined.FormatAlignLeft, nAlign, "align"), sub("list", Icons.AutoMirrored.Outlined.FormatListBulleted, nList, "list"), hideIt)
        ts != null -> listOfNotNull(
            i("change", Icons153.Pen, nWrite, enabled = may) { actions.editSelection(ts) }, i("note", Icons153.Note, nNote, enabled = annotate) { st.dialog = Dlg.Comment(ts) },
            extras["translate"]?.let { e -> i("translate", Icons.Outlined.Translate, nTranslate) { e.run() } }, extras["aloud"]?.let { e -> i("aloud", e.icon, e.label) { e.run() } }, extras["all"]?.let { e -> i("all", e.icon, e.label) { e.run() } },
            i("cover", Icons.Outlined.CropSquare, nCover, enabled = may) { cover161(st, paletteTarget(st, PaletteKind.TEXT_SELECTION)) }, extras["dashed"]?.let { e -> i("dashed", e.icon, nDash) { e.run() } },
            extras["print"]?.let { e -> i("print", e.icon, e.label) { e.run() } }, hideIt)
        native != null -> listOfNotNull(
            if (native.graphic == null && may) i("front", Icons.Outlined.FlipToFront, nFront) { actions.imageToFront(native, true) } else null, if (native.graphic == null && may) i("behind", Icons.Outlined.FlipToBack, nToBack) { actions.imageToFront(native, false) } else null,
            i("note", Icons153.Note, nNote, enabled = annotate) { st.nativeSel = null; st.dialog = Dlg.Note(native.page, native.bounds.left, native.bounds.top) },
            i("cover", Icons.Outlined.CropSquare, nCover, enabled = may) { cover161(st, native.page to native.bounds) }, if (native.graphic == null) i("png", Icons.Outlined.Image, nPng) { actions.saveImagePng(native) } else null,
            i("print", Icons.Outlined.Print, nPrint, enabled = s.info?.canPrint != false) { printBounds(native.page, native.bounds) }, hideIt)
        sel != null -> listOfNotNull(
            if (typed != null) i("change", Icons153.Pen, nWrite) { st.startEditOverlay(typed, typed.text.length) } else null,
            if (typed != null) sub("align", Icons.AutoMirrored.Outlined.FormatAlignLeft, nAlign, "align") else null, if (typed != null) sub("list", Icons.AutoMirrored.Outlined.FormatListBulleted, nList, "list") else null,
            if (sel.kind in setOf(OverlayKind.WHITEOUT, OverlayKind.REDACT)) i("ways", Icons.Outlined.Tune, nProps) { st.dock144 = "object" } else null,
            if (typed != null && copyable) i("translate", Icons.Outlined.Translate, nTranslate) { st.dialog = Dlg.TranslatePick(typed.text) } else null,
            i("note", Icons153.Note, nNote, enabled = annotate) { st.selected = null; st.dialog = Dlg.Note(sel.page, sel.cx, sel.cy - sel.h / 2) },
            if (samePage.size > 1) sub("arrange", Icons.Outlined.Layers, nArrange, "arrange") else null, if (sel.kind != OverlayKind.REDACT) i("pages", Icons.Outlined.Pages, nPages) { st.dialog = Dlg.CopyPages(sel) } else null,
            i("print", Icons.Outlined.Print, nPrint, enabled = s.info?.canPrint != false) { printBounds(sel.page, RectF2(sel.cx - sel.w / 2, sel.cy - sel.h / 2, sel.cx + sel.w / 2, sel.cy + sel.h / 2)) }, hideIt)
        else -> listOf(hideIt)
    } }
    if (sel != null && samePage.size > 1) rows["arrange"] = { listOf(
        i("to_front", Icons.Outlined.FlipToFront, nFront, enabled = at < samePage.lastIndex) { reorder161(st, sel, samePage.size) }, i("forward", Icons.Outlined.ArrowUpward, nForward, enabled = at < samePage.lastIndex) { reorder161(st, sel, at + 1) },
        i("backward", Icons.Outlined.ArrowDownward, nBackward, enabled = at > 0) { reorder161(st, sel, at - 1) }, i("to_back", Icons.Outlined.FlipToBack, nToBack, enabled = at > 0) { reorder161(st, sel, 0) }) }
    if (typed != null || draft != null) {
        val al = listOf(Triple(Icons.AutoMirrored.Outlined.FormatAlignLeft, stringResource(R.string.a145_left), 0), Triple(Icons.Outlined.FormatAlignCenter, stringResource(R.string.a145_center), 1),
            Triple(Icons.AutoMirrored.Outlined.FormatAlignRight, stringResource(R.string.a145_right), 2), Triple(Icons.Outlined.FormatAlignJustify, stringResource(R.string.a145_justify), 3))
        rows["align"] = { al.map { (icon, name, a) -> i("align_$a", icon, name, look?.align == a, enabled = a != 3 || look?.text.orEmpty().split('\n').count { it.trim().contains(' ') } >= 2) {
            change { it.copy(align = a, text = TextLayout145.trimLines(it.text)) }; Prefs.putTextAlign145(a) } } }
        val kind = TextLayout145.kindOf(look?.text.orEmpty()); val plain = stringResource(R.string.l145_none); val bullets = stringResource(R.string.l145_bullets)
        fun list(k: TextLayout145.ListKind, style: String) = change { it.copy(text = TextLayout145.apply(TextLayout145.trimLines(it.text), k, style)) }
        rows["list"] = { listOf(i("list_none", Icons.Outlined.FormatClear, plain, kind == TextLayout145.ListKind.NONE) { list(TextLayout145.ListKind.NONE, "") },
            i("list_bullets", Icons.AutoMirrored.Outlined.FormatListBulleted, bullets, kind == TextLayout145.ListKind.BULLET) { list(TextLayout145.ListKind.BULLET, "•") }) +
            listOf("1.", "1)", "a)", "A.", "I.").map { n -> i("list_$n", Icons.Outlined.FormatListNumbered, n, draw = { Letters161(n) }) { list(TextLayout145.ListKind.NUMBER, n) } } }
    }

    // ---------------------------------------------------------------- the row that is seen
    val shown = Path161.shown(open, rows.keys)
    if (shown != null) {
        val back = { st.group161 = Path161.back(shown) }
        if (shown == "colour/strength") return Row161(shown, emptyList(), false, back) { Strength161(((look?.color ?: sel?.color ?: -1) ushr 24).let { if (it == 0) 255 else it }, Modifier.weight(1f), isTs = ts != null) { a ->
            val o = st.selectedOverlay(); if (o != null && o.kind != OverlayKind.TEXT) st.update(o.copy(color = (o.color and 0xFFFFFF) or (a shl 24))) else change { it.copy(color = (it.color and 0xFFFFFF) or (a shl 24)) } } }
        // the joystick stands large beside its arrows
        if (shown == "move") return Row161(shown, rows.getValue(shown)(), true, back) { MovePanel165(st, rows.getValue(shown)(), Modifier.weight(1f)) }
        return Row161(shown, rows.getValue(shown)(), true, back)
    }
    val undo = if (keyboard != null) i("keyboard", if (keyboard.first) Icons.Outlined.KeyboardHide else Icons.Outlined.Keyboard, stringResource(R.string.d156_keyboard)) { keyboard.second() }
        else BarItem157("undo", Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), dim = !s.canUndo, long = { if (s.undoSteps().isNotEmpty()) st.dialog = Dlg.History(redo = false) }) { scope.launch { st.selected = null; s.undo() } }
    if (annot != null) return Row161("note", listOfNotNull(undo, i("change", Icons153.Pen, stringResource(R.string.d153_change)) { st.dialog = Dlg.NoteView(annot.first, annot.second) },
        if (inked) sub("colour", Icons.Outlined.Palette, nColour, "colour") else null, i("remove", Icons.Outlined.Delete, nDelete) { actions.deleteAnnotation(annot.first, annot.second) }), true, null)
    val copyIt = sub("copy", Icons.Outlined.ContentCopy, nCopy, "copy")
    // a text of the PDF is taken by the finger at once, the arrows are there as well
    val moveIt = i("move", Icons.Outlined.OpenWith, nMove, enabled = may, group = true) { open("move"); if (ts != null) actions.liftSelection(ts) }
    // 1.6.5: Delete stands on the bar itself; the first four are seen, everything else waits under More in two rows
    val deleteIt = rows.getValue("copy")().firstOrNull { it.key == "delete" }
    val context = if (isText) "text" else if (picture) "picture" else "shape"
    val others = listOfNotNull(
        if (isText) sub("text", Icons.Outlined.TextFields, nText, "text") else null,
        if (isText || (!picture && inked && sel?.kind != OverlayKind.WHITEOUT)) sub("colour", Icons.Outlined.Palette, nColour, "colour") else null,
        if (movable || (ts != null && may)) moveIt else null, copyIt,
        if (picture) sub("picture", if (sel?.kind == OverlayKind.SIGNATURE) Icons.Outlined.Draw else Icons.Outlined.Image, nPicture, "picture") else null,
        if (!isText && !picture) sub("shape", Icons.Outlined.PhotoSizeSelectLarge, nShape, "shape") else null) + rows.getValue("more")()
    @Suppress("UNUSED_VARIABLE") val rev = Prefs.barRevision145
    // what was chosen in 1.6.5–1.6.8 is the starting point; Delete stands fourth unless it is dragged elsewhere
    val old = "sel165_$context"
    val mine = One159.pick(Prefs.barLayout145(old, others.map { it.key }), others) { it.key }
    val start = listOfNotNull("undo" to undo) + mine.take(2).map { it.key to it } + listOfNotNull(deleteIt?.let { it.key to it }) +
        (mine.drop(2) + (others - mine.toSet())).map { it.key to it }
    val onFirst = 1 + mine.take(2).size + (if (deleteIt != null) 1 else 0)
    val default = start.mapIndexed { n, e -> e.first to (n < onFirst) }
    val layout = "sel169_$context"
    val by = start.toMap()
    val shownFirst = Bar169.merge(Prefs.savedBar169(layout), default).mapNotNull { by[it.first] }
    var reorder by remember { mutableStateOf(false) }
    val tune = BarItem157("tune", Icons.Outlined.Tune, stringResource(R.string.d159_bar_tune)) { reorder = true }
    if (reorder) Reorder169(layout, start, default) { reorder = false }
    return Row161("${context}_", shownFirst + tune, true, null)
}

private fun cover161(st: WsState, at: Pair<Int, RectF2>?) {
    val (page, b) = at ?: return
    st.textSel = null; st.nativeSel = null
    st.add(Overlay(newId(), OverlayKind.WHITEOUT, page, (b.left + b.right) / 2, (b.top + b.bottom) / 2, b.width + 2f, b.height + 2f, color = 0xFFFFFFFF.toInt(), lockAspect = false))
}

/** in front of or behind the other things of the same page; the other pages keep their order */
private fun reorder161(st: WsState, sel: Overlay, to: Int) {
    val same = st.s.current.overlays.filter { it.page == sel.page }; val ids = same.map { it.id }.toMutableList(); ids.remove(sel.id); ids.add(to.coerceIn(0, ids.size), sel.id)
    val list = st.s.current.overlays.toMutableList(); val byId = same.associateBy { it.id }
    list.indices.filter { list[it].page == sel.page }.forEachIndexed { n, slot -> list[slot] = byId.getValue(ids[n]) }
    st.s.setOverlays(list)
}

/** moves what is chosen: an added thing, the text that is typed, a picture of the PDF */
private class Mover161(private val st: WsState, private val sel0: Overlay?, private val draft0: NewTextDraft?, private val native0: NativeSel?) {
    private fun geom(p: Int) = st.s.geoms.getOrNull(p)
    private fun box(d: NewTextDraft): RectF2 { val (w, h) = OverlayRender.measureText(App.appCtx, d.text.ifEmpty { " " }, d.style.size, d.style.bold, d.style.familyId, d.style.italic); return RectF2(d.x, d.y, d.x + maxOf(w, d.style.size * 2f), d.y + maxOf(h, d.style.size * 1.2f)) }
    fun by(x: Float, y: Float) {
        val d = st.newTextDraft; val o = st.selectedOverlay(); val n = st.nativeSel
        when {
            d != null -> geom(d.page)?.let { g -> val r = PageBounds.nudge(box(d), x, y, g); st.newTextDraft = d.copy(x = r.left, y = r.top) }
            o != null -> geom(o.page)?.let { g -> st.live = PageBounds.nudge(st.live?.takeIf { it.id == o.id } ?: o, x, y, g) }
            n != null -> geom(n.page)?.let { g -> st.nativeSel = n.copy(bounds = Step153.move(n.bounds, PageBounds.mmToPt(x), PageBounds.mmToPt(y), g.width, g.height)) }
        }
    }
    fun end() { st.live?.takeIf { it.id == st.selected }?.let { st.update(it) } }
    fun turn(deg: Float) { val o = st.selectedOverlay() ?: return; geom(o.page)?.let { st.update(PageBounds.rotate(o, deg, it)) } }
    fun centre() {
        val d = st.newTextDraft; val o = st.selectedOverlay(); val n = st.nativeSel
        when {
            d != null -> geom(d.page)?.let { g -> st.newTextDraft = d.copy(x = ((g.width - box(d).width) / 2f).coerceAtLeast(0f)) }
            o != null -> geom(o.page)?.let { g -> st.update(PageBounds.keepInside(o.copy(cx = g.width / 2), o, g)) }
            n != null -> geom(n.page)?.let { g -> st.nativeSel = n.copy(bounds = Step153.move(n.bounds, g.width / 2 - (n.bounds.left + n.bounds.right) / 2, 0f, g.width, g.height)) }
        }
    }
    /** where it was when the row was opened */
    fun back() {
        val d = st.newTextDraft
        if (d != null && draft0?.id == d.id) st.newTextDraft = d.copy(x = draft0.x, y = draft0.y)
        else if (sel0 != null && st.selected == sel0.id) st.selectedOverlay()?.let { st.update(it.copy(cx = sel0.cx, cy = sel0.cy, rotation = sel0.rotation)) }
        else if (native0 != null) st.nativeSel?.let { st.nativeSel = it.copy(bounds = native0.bounds) }
    }
}

// ------------------------------------------------------------------------------------------------ small drawings

/** letters as an icon: Aa, 12, 5 mm; always one line, never larger than the icon beside it */
@Composable
internal fun Letters161(text: String, white: Boolean = false, below: String? = null) {
    val d = LocalDensity.current; val size = with(d) { (if (text.length > 3) 17 else 21).dp.toSp() }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = if (white) Color.White else Champagne.Soft, fontSize = if (below == null) size else with(d) { 16.dp.toSp() }, lineHeight = if (below == null) size * 1.2f else with(d) { 17.dp.toSp() }, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        if (below != null) Text(below, color = Color(0xFFC9C5BC), fontSize = with(d) { 10.dp.toSp() }, lineHeight = with(d) { 11.dp.toSp() }, maxLines = 1)
    }
}

/** the same two letters in every language: they only show the form of a font */
private const val SAMPLE161 = "Aa"

@Composable
private fun FontSample161(id: String) {
    val ctx = LocalContext.current; val face = remember(id) { runCatching { documentTypeface(ctx, id, false, false) }.getOrNull() }
    Text(SAMPLE161, color = Champagne.Soft, fontSize = with(LocalDensity.current) { 22.dp.toSp() }, fontFamily = face?.let { FontFamily(it) }, maxLines = 1)
}

@Composable
internal fun Rainbow161() = Box(Modifier.size(26.dp).clip(CircleShape).background(Brush.sweepGradient((0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) })).border(1.5.dp, Champagne.Soft, CircleShape))

@Composable
private fun Stroke161(w: Float) = Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { Box(Modifier.width(26.dp).height((w * 1.1f).coerceIn(1.5f, 9f).dp).clip(RoundedCornerShape(5.dp)).background(Champagne.Soft)) }

/** how strong: the thing itself changes when the finger lets go */
@Composable
private fun Strength161(now: Int, modifier: Modifier, isTs: Boolean, onPick: (Int) -> Unit) {
    var v by remember(now, isTs) { mutableFloatStateOf(now / 255f) }
    val name = stringResource(R.string.w161_strength)
    Slider(v, { v = it }, modifier.padding(horizontal = 8.dp).semantics { contentDescription = name }.testTag("strength161"), valueRange = .1f..1f, onValueChangeFinished = { onPick((v * 255).roundToInt().coerceIn(25, 255)) },
        colors = SliderDefaults.colors(thumbColor = Champagne.Light, activeTrackColor = Champagne.Soft, inactiveTrackColor = Color(0xFF3A352A)))
    Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) { Text("${(v * 100).roundToInt()} %", color = Color.White, fontSize = with(LocalDensity.current) { 14.dp.toSp() }, maxLines = 1) }
}

/** the joystick in the bar: drag the gold knob, the thing glides; further out is faster, let go and it springs back */
@Composable
private fun Knob161(st: WsState, onMove: (Float, Float) -> Unit, onEnd: () -> Unit, across: androidx.compose.ui.unit.Dp = 40.dp) {
    val scope = rememberCoroutineScope(); val move by rememberUpdatedState(onMove); val end by rememberUpdatedState(onEnd)
    var knob by remember { mutableStateOf(Offset.Zero) }; val r = with(LocalDensity.current) { (across * .33f).toPx() }
    DisposableEffect(Unit) { onDispose { st.oneBar159.still161 = null; st.knob161 = false } }
    Box(Modifier.requiredSize(across).onGloballyPositioned { st.oneBar159.still161 = it.boundsInWindow() }.clip(CircleShape).background(Color(0xFF2A261D)).border(1.dp, Champagne.Line, CircleShape)
        .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }
        .pointerInput(Unit) {
            var job: kotlinx.coroutines.Job? = null
            fun stop() { job?.cancel(); knob = Offset.Zero; end(); st.knob161 = false }
            detectDragGestures(onDragStart = { st.knob161 = true; job = scope.launch { while (true) { val v = knob / r; if (hypot(v.x, v.y) > .15f) move(v.x, v.y); delay(60) } } }, onDragEnd = { stop() }, onDragCancel = { stop() }) { ch, d ->
                ch.consume(); val n = knob + d; val len = hypot(n.x, n.y); knob = if (len > r) n * (r / len) else n }
        }.testTag("pad_knob"), contentAlignment = Alignment.Center) {
        Box(Modifier.offset { IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }.size(across * .5f).clip(CircleShape).background(Brush.radialGradient(listOf(Champagne.Light, Champagne.Line))))
    }
}
