package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlinx.coroutines.launch

/**
 * 1.7.9 (Leo and the owner 26.12.2026, mockups "Leo 1-6"): Text, Shapes and the joystick stand on the left as a speed dial, while reading and
 * while editing. One touch on the page hides them together with the three dots, the next one brings them back. Nothing ever lies on them.
 */
object Dock179 {
    const val ICON = 46
    const val GAP = 16
    /** the icons with their gaps, and what is kept free beside them */
    const val HIGH = 3 * ICON + 2 * GAP
    const val BESIDE = 4 + ICON + 8

    /** Pure (tested), all in the same unit: the upper edge of the icons in a place [room] high; the bar covers [top]..[bottom] (null = no bar). null = no room for them. */
    fun place(room: Float, high: Float, top: Float?, bottom: Float?, air: Float): Float? {
        val middle = (room - high) / 2
        if (middle < 0f) return null
        if (top == null || bottom == null || bottom <= 0f || top >= room) return middle
        if (middle + high + air <= top || middle >= bottom + air) return middle
        val above = top - air - high; if (above >= air) return above
        val below = bottom + air; if (below + high <= room - air) return below
        return null
    }
}

/** Text or Shapes stands open on the page; the bar and the three dots wait until it is closed */
internal fun panel179(st: WsState): Boolean = st.dock144 == "shapes" && dockAvailable144(st)

/** the document is taken into editing first, and is clean again when nothing was added */
internal fun begin179(st: WsState): Boolean {
    if (st.editing153) return true
    val d = st.does159 ?: return false
    d.edit(); if (!st.editing153) return false
    st.quick179 = true; st.bar179 = false; return true
}

/** what the classic joystick can move: an added thing, the text being typed, a picture of the PDF */
internal fun movable179(st: WsState): Boolean = movable144(st) || (st.nativeSel != null && st.s.info?.canModify == true)

/** the icons and their panels in the document itself; [show] = the page was not cleared by a touch and nothing else is open */
@Composable
internal fun BoxScope.LeftDock179(st: WsState, actions: DocActions, show: Boolean) {
    if (!dockAvailable144(st)) return
    val scope = rememberCoroutineScope(); val sel = st.selectedOverlay()
    val typing = st.newTextDraft != null || st.inlineEdit != null || st.nativeEdit != null
    val words = typing || st.textSel != null || sel?.kind == OverlayKind.TEXT
    val moves = movable179(st) || (st.textSel != null && st.s.info?.canModify == true)
    val shape = sel != null && (sel.kind in SYMBOL_KINDS || sel.kind == OverlayKind.WHITEOUT)
    val gone = stringResource(R.string.m180_deleted); val undo = stringResource(R.string.undo)
    fun deleted() = App.toastAction(gone, undo) { App.scope.launch { st.selected = null; st.s.undo() } }
    fun pick(key: String) {
        io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("ICON_" + key.uppercase())   // 1.8.0: which icon was touched, never what is on the page
        st.choice144 = null; st.ctxMenu144 = false
        when (key) {
            "plus" -> if (st.one159 != null && Where180.sheet(st.one159!!) == "insert180") st.one159 = null else {
                // what is being written is finished first
                st.work180 = if (st.editing153) st.oneBar159.clear159 else null
                st.group161 = null; st.bar179 = false; st.dock144 = null; if (st.editing153) st.does159?.leave?.invoke(); st.one159 = "insert" }
            "text" -> { val open = st.bar179 && (st.tab180 != 2 || !words); st.tab180 = 0; st.dock144 = null; st.group161 = null; st.one159 = null; if (open) st.bar179 = false else { val ts = st.textSel; if (st.editing153 || begin179(st)) { if (ts != null) st.textSel = ts; st.bar179 = true } } }
            "shapes" -> if (st.dock144 == "shapes") st.dock144 = null else { st.one159 = null; st.group161 = null; st.bar179 = false
                if (typing) st.does159?.leave?.invoke()
                if (shape) st.dock144 = "shapes" else scope.launch { st.closeMenus144(); st.selected = null; st.textSel = null; st.annotSel = null; repeat(3) { withFrameNanos { } }; st.dock144 = "shapes" } }
            "move" -> if (st.dock144 == "move") { st.dock144 = null; Prefs.padAway179 = true } else { st.one159 = null; st.group161 = null; st.bar179 = false
                val ts = st.textSel
                if (ts != null) { if (begin179(st)) { st.wantMove179 = true; actions.liftSelection(ts) } } else st.dock144 = "move" }
            "trash" -> { val ts = st.textSel; val n = st.nativeSel; val an = st.annotSel; val r = st.region146; st.group161 = null; st.bar179 = false; st.dock144 = null
                when { sel != null -> { st.remove(sel.id); deleted() }
                    n != null -> { actions.applyNativeImage(n, delete = true); deleted() }
                    ts != null -> actions.eraseSelection(ts)
                    an != null -> actions.deleteAnnotation(an.first, an.second, offerUndo = true)
                    r != null -> actions.eraseRegion180(r) } }
        }
    }
    // whatever is touched gets the joystick by itself; once it was put away it comes only when it is called
    LaunchedEffect(st.selected) {
        val o = st.selectedOverlay() ?: return@LaunchedEffect
        if (st.editing153 && !st.bar179 && !Prefs.padAway179 && st.dock144 == null && st.newTextDraft == null && o.kind != OverlayKind.REDACT) st.dock144 = "move"
    }
    val some = !typing && ((sel != null && sel.kind != OverlayKind.REDACT) || st.nativeSel != null || st.textSel != null || st.annotSel != null || st.region146 != null)
    if (show && Prefs.dial179) Dial180(listOf(
        Key180("plus", Icons.Outlined.Add, stringResource(R.string.insert), on = st.one159?.let { Where180.sheet(it) == "insert180" } == true),
        Key180("text", Icons.Outlined.TextFields, stringResource(R.string.text), on = st.bar179 && words && st.tab180 != 2, lit = words && st.textSel?.let { true } != false, why = R.string.m180_first_text, tag = "dock144_text"),
        Key180("shapes", Icons.Outlined.Category, stringResource(R.string.mk_shapes), on = st.dock144 == "shapes", tag = "dock144_shapes"),
        Key180("move", Icons.Outlined.OpenWith, stringResource(R.string.dp_move), on = st.dock144 == "move", lit = moves, why = R.string.m180_first_move, tag = "dock144_move")) +
        listOfNotNull(if (some) Key180("trash", Icons.Outlined.DeleteOutline, stringResource(R.string.delete), red = true) else null),
        barTop = st.oneBar159.top159, barBottom = st.oneBar159.bottom179, faint = st.selDragging || st.live != null, onPick = ::pick)
    if (panel179(st)) DockPanel144(stringResource(R.string.mk_shapes), { st.dock144 = null }, key = "shapes") { ShapesDefaults144(st) }
}

/** 1.8.0: a white box that lies over something that can not be deleted; the user gives it another colour if he likes */
@Composable
internal fun cover180(st: WsState): Item144 = Item144("cover", null, stringResource(R.string.b144_cover), glyph = {
    Box(Modifier.size(26.dp, 18.dp).clip(RoundedCornerShape(2.dp)).background(Color.White).border(1.5.dp, Color(0xFFE3C98F), RoundedCornerShape(2.dp))) }) {
    st.closeMenus144(); st.selected = null
    if (st.mode == io.github.karlagathon.signumpdf.ui.WsMode.VIEW && st.s.info?.canModify == true) st.mode = io.github.karlagathon.signumpdf.ui.WsMode.EDIT
    st.pendingPlace = io.github.karlagathon.signumpdf.pdf.Overlay(newId(), OverlayKind.WHITEOUT, 0, 0f, 0f, 140f, 24f, color = 0xFFFFFFFF.toInt(), lockAspect = false)
    placeHint159(st)
}

/** the colour of the paper around a cover: what most of the points just outside its edge have. Pure part in [Paper180] (tested). */
internal suspend fun paper180(st: WsState, o: io.github.karlagathon.signumpdf.pdf.Overlay): Int? {
    val g = st.s.geoms.getOrNull(o.page) ?: return null; val k = 1.5f; val air = 5f
    val l = (o.cx - o.w / 2 - air).coerceAtLeast(0f); val t = (o.cy - o.h / 2 - air).coerceAtLeast(0f)
    val w = ((o.w + 2 * air).coerceAtMost(g.width - l) * k).toInt().coerceIn(4, 1500); val h = ((o.h + 2 * air).coerceAtMost(g.height - t) * k).toInt().coerceIn(4, 1500)
    val b = runCatching { st.s.renderer?.renderPart(o.page, (g.width * k).toInt(), (g.height * k).toInt(), (l * k).toInt(), (t * k).toInt(), w, h) }.getOrNull() ?: return null
    return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height); val bw = b.width; val bh = b.height; b.recycle(); Paper180.of(px, bw, bh, (air * k * .7f).toInt().coerceAtLeast(1)) }
}
internal object Paper180 {
    /** the most frequent colour of the outer ring, averaged inside its own group so that the grain of a scan does not matter */
    fun of(px: IntArray, w: Int, h: Int, ring: Int): Int? {
        val n = IntArray(4096); val sum = Array(3) { LongArray(4096) }
        for (y in 0 until h) for (x in 0 until w) { if (x >= ring && x < w - ring && y >= ring && y < h - ring) continue
            val c = px[y * w + x]; val r = c shr 16 and 255; val g = c shr 8 and 255; val b = c and 255; val i = (r shr 4 shl 8) or (g shr 4 shl 4) or (b shr 4)
            n[i]++; sum[0][i] += r.toLong(); sum[1][i] += g.toLong(); sum[2][i] += b.toLong() }
        val i = n.indices.maxByOrNull { n[it] } ?: return null; if (n[i] == 0) return null
        return (0xFF shl 24) or ((sum[0][i] / n[i]).toInt() shl 16) or ((sum[1][i] / n[i]).toInt() shl 8) or (sum[2][i] / n[i]).toInt()
    }
}

/** the menu of what is chosen, or of the whole document when nothing is */
private fun openBar179(st: WsState) {
    st.oneBar159.again(); st.dock144 = null; st.wantMove179 = false
    if (st.newTextDraft != null || editTarget144(st) || st.selectedOverlay() != null) { st.tab180 = 2; st.group161 = null; st.bar179 = !st.bar179 }
    else { st.does159?.leave?.invoke(); st.one159 = "doc" }
}

/** the bar of editing, put away: the same three dots as while reading */
@Composable
internal fun BoxScope.QuickDots179(st: WsState, flat: Boolean, pages: Int, page: Int) {
    if (st.dialog != null) return
    if (!flat) { Dots153(App.background != null) { openBar179(st) }; return }
    Box(Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).padding(end = 10.dp, bottom = 12.dp)) {
        io.github.karlagathon.signumpdf.ui.read.Dots154(if (pages <= 1) 1f else (page + 1f) / pages, { openBar179(st) }) }
}

/** what happens by itself: writing opens the options of the text, Hide puts the bar into the dots, and after a quick touch the page is clean again */
@Composable
internal fun Quick179(st: WsState) {
    if (!st.editing153) return
    val typing = st.newTextDraft != null || st.inlineEdit != null || st.nativeEdit != null
    // 1.8.0 (owner: "the menu below comes without being asked"): writing opens nothing; the menus come only when they are called
    LaunchedEffect(typing) { if (typing) { if (st.dock144 == "move") st.dock144 = null } else {
        if (st.dock144 == null && !st.bar179 && !Prefs.padAway179 && st.selectedOverlay() != null && movable179(st)) st.dock144 = "move" } }
    LaunchedEffect(st.wantMove179, st.selected, st.dock144, typing) { if (st.wantMove179) {
        if (st.selected == null || typing) { kotlinx.coroutines.delay(20_000); st.wantMove179 = false }
        else { if (movable179(st)) { /* it was called with the icon, so it comes also after it was put away */ st.dock144 = "move"; st.group161 = null; st.bar179 = false }; kotlinx.coroutines.delay(400); st.wantMove179 = false } } }
    // owner 26.12.2026: "if I tapped Move, what do I need the other one for?" - the bar goes into the dots while the joystick is there
    LaunchedEffect(st.dock144 == "move") { if (st.dock144 == "move" && !typing) { st.group161 = null; st.bar179 = false } }
    val busy = typing || st.dock144 != null || st.dialog != null || App.busy != null || st.pendingPlace != null || st.pendingField != null || st.newTextStyle != null || st.selected != null || st.textSel != null || st.nativeSel != null ||
        st.annotSel != null || st.tool != Tool.SELECT || st.smartTap || st.smartPick != null || st.sfRun != null || st.fieldEdit != null || st.fillSession || st.formEditMode || st.region146 != null || st.live != null || st.sheet || st.lifted159 != null || st.pasteAt161 != null
    LaunchedEffect(busy, st.quick179) { if (st.quick179 && !busy) { kotlinx.coroutines.delay(500); if (st.editing153 && st.quick179) st.does159?.leave?.invoke() } }
}
