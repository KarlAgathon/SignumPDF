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
import androidx.compose.material.icons.outlined.Category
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

/** the three icons alone; also Reading and Smart Read show them. [barTop]/[barBottom] in the window, -1 = no bar */
@Composable
internal fun BoxScope.Dial179(on: String?, movable: Boolean, aside: Boolean = false, barTop: Float = -1f, barBottom: Float = -1f, onPick: (String) -> Unit) {
    var room by remember { mutableIntStateOf(0) }; var from by remember { mutableFloatStateOf(0f) }
    val d = LocalDensity.current
    Box(Modifier.matchParentSize().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).onSizeChanged { room = it.height }.onGloballyPositioned { from = it.positionInWindow().y }) {
        if (room == 0) return@Box
        val y = with(d) { Dock179.place(room.toFloat(), Dock179.HIGH.dp.toPx(), if (barTop < 0f) null else barTop - from, if (barTop < 0f) null else barBottom - from, 8.dp.toPx()) } ?: return@Box
        Column(Modifier.offset { IntOffset((if (aside) 54.dp else 4.dp).roundToPx(), y.toInt()) }.testTag("dock144"), verticalArrangement = Arrangement.spacedBy(Dock179.GAP.dp)) {
            Key179(Icons.Outlined.TextFields, stringResource(R.string.text), "dock144_text", on == "text", true) { onPick("text") }
            Key179(Icons.Outlined.Category, stringResource(R.string.mk_shapes), "dock144_shapes", on == "shapes" || on == "object", true) { onPick("shapes") }
            Key179(Icons.Outlined.OpenWith, stringResource(R.string.dp_move), "dock144_move", on == "move", movable) { onPick("move") }
        }
    }
}

@Composable
private fun Key179(icon: ImageVector, label: String, tag: String, on: Boolean, lit: Boolean, run: () -> Unit) {
    val s = RoundedCornerShape(14.dp); val gold = Color(0xFFE2C98F); val grey = Color(0xFF8A8A8F)
    Box(Modifier.size(Dock179.ICON.dp).clip(s).background(if (on) Champagne.Chosen else Color(0xFF17171A).copy(alpha = .92f)).border(if (on) 2.dp else 1.dp, (if (lit) gold else grey).copy(alpha = .7f), s)
        .clickable(role = Role.Button, onClickLabel = label, onClick = run).semantics { contentDescription = label; selected = on }.testTag(tag), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (lit) gold else grey, modifier = Modifier.size(26.dp)) }
}

/** Text or Shapes stands open on the page; the bar and the three dots wait until it is closed */
internal fun panel179(st: WsState): Boolean = (st.dock144 == "text" || st.dock144 == "shapes") && paletteKind(st) == null && dockAvailable144(st)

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
internal fun BoxScope.LeftDock179(st: WsState, show: Boolean, openSymbolPanel: (String) -> Unit) {
    if (!dockAvailable144(st)) return
    val scope = rememberCoroutineScope(); val sel = st.selectedOverlay()
    /** lets go of the chosen thing; the dock is closed by that, so it opens a moment later */
    fun fresh(key: String) = scope.launch {
        st.closeMenus144(); st.selected = null; st.textSel = null; st.annotSel = null; repeat(3) { withFrameNanos { } }; st.dock144 = key }
    fun pick(key: String) {
        st.choice144 = null; st.ctxMenu144 = false
        // one thing is open at a time
        if (st.dock144 == key || (key == "shapes" && st.dock144 == "object")) { st.dock144 = null; if (key == "move") Prefs.padAway179 = true; return }
        if (key == "move") Prefs.padAway179 = false
        st.group161 = null; if (key != "move") st.one159 = null
        when (key) {
            "text" -> if (sel?.kind == OverlayKind.TEXT || st.newTextDraft != null || st.inlineEdit != null || (sel == null && paletteKind(st) == null)) st.dock144 = "text" else fresh("text")
            "shapes" -> when {
                sel != null && sel.kind in SYMBOL_KINDS -> { st.dock144 = null; openSymbolPanel(sel.id) }
                sel != null && sel.kind != OverlayKind.TEXT -> st.dock144 = "object"
                st.newTextDraft != null || st.inlineEdit != null || st.nativeEdit != null -> Unit
                sel == null && paletteKind(st) == null -> st.dock144 = "shapes"
                else -> fresh("shapes")
            }
            // nothing is chosen yet: the next thing that is touched gets the joystick
            else -> if (movable179(st)) st.dock144 = "move" else { st.one159 = null; if (begin179(st)) { st.selected = null; st.dock144 = "move" } }
        }
    }
    // whatever is touched gets the joystick by itself; once it was put away it comes only when it is called
    LaunchedEffect(st.selected) {
        val o = st.selectedOverlay() ?: return@LaunchedEffect
        if (st.editing153 && !st.bar179 && !Prefs.padAway179 && st.dock144 == null && st.newTextDraft == null && o.kind != OverlayKind.REDACT) st.dock144 = "move"
    }
    if (show && Prefs.dial179) Dial179(st.dock144, movable179(st), aside = st.oneBar159.side < 0, barTop = st.oneBar159.top159, barBottom = st.oneBar159.bottom179, onPick = ::pick)
    if (panel179(st)) when (st.dock144) {
        "text" -> DockPanel144(stringResource(R.string.b144_text_defaults), { st.dock144 = null }, key = "text") { TextDefaults144(st) }
        "shapes" -> DockPanel144(stringResource(R.string.mk_shapes), { st.dock144 = null }, key = "shapes") { ShapesDefaults144(st) }
    }
}

/** the menu of the chosen text or object from the left stands open */
private fun menu179(st: WsState) = st.dock144 in setOf("text", "object") && paletteKind(st) != null

/** the bar instead of the joystick: only one of them is open */
private fun openBar179(st: WsState) { st.wantMove179 = false; st.oneBar159.again(); if (st.dock144 == "move") st.dock144 = null; st.bar179 = true }

/** the bar of editing, put away: the same three dots as while reading */
@Composable
internal fun BoxScope.QuickDots179(st: WsState, flat: Boolean, pages: Int, page: Int) {
    if (menu179(st) || st.dialog != null) return
    if (!flat) { Dots153(App.background != null) { openBar179(st) }; return }
    Box(Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).padding(end = 10.dp, bottom = 12.dp)) {
        io.github.karlagathon.signumpdf.ui.read.Dots154(if (pages <= 1) 1f else (page + 1f) / pages, { openBar179(st) }) }
}

/** what happens by itself: writing opens the options of the text, Hide puts the bar into the dots, and after a quick touch the page is clean again */
@Composable
internal fun Quick179(st: WsState) {
    if (!st.editing153) return
    val typing = st.newTextDraft != null || st.inlineEdit != null || st.nativeEdit != null
    LaunchedEffect(typing) { if (typing) { st.bar179 = true; if (st.dock144 == "move") st.dock144 = null } else if (st.quick179) { st.bar179 = false
        if (st.dock144 == null && !Prefs.padAway179 && st.selectedOverlay() != null && movable179(st)) st.dock144 = "move" } }
    LaunchedEffect(st.oneBar159.side) { if (st.oneBar159.side != 0) { st.oneBar159.side = 0; st.group161 = null; st.bar179 = false
        if (st.dock144 == null && !typing && !Prefs.padAway179 && movable179(st)) st.dock144 = "move" } }
    LaunchedEffect(st.wantMove179, st.selected, st.dock144, typing) { if (st.wantMove179) {
        if (st.selected == null || typing) { kotlinx.coroutines.delay(20_000); st.wantMove179 = false }
        else { if (!Prefs.padAway179 && movable179(st)) { st.dock144 = "move"; st.group161 = null; st.bar179 = false }; kotlinx.coroutines.delay(400); st.wantMove179 = false } } }
    // owner 26.12.2026: "if I tapped Move, what do I need the other one for?" - the bar goes into the dots while the joystick is there
    LaunchedEffect(st.dock144 == "move") { if (st.dock144 == "move" && !typing) { st.group161 = null; st.bar179 = false } }
    val busy = typing || st.dock144 != null || st.dialog != null || App.busy != null || st.pendingPlace != null || st.pendingField != null || st.newTextStyle != null || st.selected != null || st.textSel != null || st.nativeSel != null ||
        st.annotSel != null || st.tool != Tool.SELECT || st.smartTap || st.smartPick != null || st.sfRun != null || st.fieldEdit != null || st.fillSession || st.formEditMode || st.region146 != null || st.live != null || st.sheet || st.lifted159 != null
    LaunchedEffect(busy, st.quick179) { if (st.quick179 && !busy) { kotlinx.coroutines.delay(500); if (st.editing153 && st.quick179) st.does159?.leave?.invoke() } }
}
