package io.github.karlagathon.signumpdf.ui.workspace

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.NextRow161
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlin.math.roundToInt

/** 1.6.1: always what was copied last — a thing of Signum or a text of another app */
internal object Clip161 {
    /** Pure (tested) */
    fun ownIsNewer(own: Long, phone: Long): Boolean = own > 0L && own >= phone

    private fun board(ctx: Context) = ctx.getSystemService(ClipboardManager::class.java)
    private fun phone(ctx: Context): Long = board(ctx)?.primaryClipDescription?.takeIf { it.hasMimeType("text/*") }?.timestamp ?: 0L
    private fun own(ctx: Context): Overlay? = OverlayClipboard.item?.takeIf { it.kind != OverlayKind.INK && ownIsNewer(OverlayClipboard.at, phone(ctx)) }

    fun any(ctx: Context): Boolean = OverlayClipboard.item?.let { it.kind != OverlayKind.INK } == true || phone(ctx) > 0L

    /** the next touch on the page puts it there */
    fun paste(st: WsState, ctx: Context) {
        val o = own(ctx)
        if (o != null) { st.selected = null; st.textSel = null; st.pendingPlace = o.copy(id = newId()); placeHint159(st); return }
        val t = board(ctx)?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString()?.trim()?.takeIf { it.isNotBlank() }
        if (t != null) placeText144(st, ctx, t.take(4000))
        else OverlayClipboard.item?.takeIf { it.kind != OverlayKind.INK }?.let { st.selected = null; st.pendingPlace = it.copy(id = newId()); placeHint159(st) }
    }

    /** copied, and the next touch already puts it there */
    fun copy(st: WsState, o: Overlay) {
        OverlayClipboard.item = o
        if (o.kind == OverlayKind.INK) { io.github.karlagathon.signumpdf.ui.App.toast(io.github.karlagathon.signumpdf.ui.App.str(R.string.d159_copied)); return }
        st.selected = null; st.dock144 = null; st.group161 = null; st.copied161 = true; st.pendingPlace = o.copy(id = newId())
    }

    /** a text of the PDF: for every other app, and the next touch puts it on the page as it looks here */
    fun copyText(st: WsState, actions: DocActions, ts: TextSel, ctx: Context) {
        val text = st.scans[st.scanKey(ts.page)]?.let { selectionText(it, ts) }.orEmpty()
        val size = st.scans[st.scanKey(ts.page)]?.let { selectionLines(it, ts).firstOrNull()?.height }?.let { it / 1.12f }?.coerceIn(5f, 150f)
        actions.copySelection(ts)
        if (st.dialog != null || text.isBlank() || st.s.info?.canModify != true) return
        placeText144(st, ctx, text.take(4000))
        val o = st.pendingPlace
        if (o != null && size != null) st.pendingPlace = relook161(ctx, o, Look161(o.text, o.fontFamilyId, (size * 2).toInt() / 2f, false, false, false, false, 0xFF000000.toInt(), 0, 0))
        st.copied161 = true; st.group161 = null
    }

    /** [o] one row below its place, on the page */
    fun below(st: WsState, o: Overlay): Overlay {
        val g = st.s.geoms.getOrNull(o.page) ?: return o
        return PageBounds.keepInside(o.copy(cy = NextRow161.of(o, st.overlays.filter { it.page == o.page } + Lines161.texts(st.scans[st.scanKey(o.page)], o).filter { kotlin.math.abs(it.cy - o.cy) > o.h * .5f }, g.height, rows161(st, o))), null, g)
    }

    /** in the same column, one row below */
    fun duplicate(st: WsState, o: Overlay) {
        val g = st.s.geoms.getOrNull(o.page) ?: return
        val dy = NextRow161.of(o, st.overlays.filter { it.page == o.page } + Lines161.texts(st.scans[st.scanKey(o.page)], o), g.height, rows161(st, o)) - o.cy
        val copy = o.copy(id = newId(), cy = o.cy + dy, points = o.points.mapIndexed { i, v -> if (i % 2 == 1) v + dy else v })
        st.add(PageBounds.keepInside(copy, null, g))
    }
}

/** a finger held on an empty place: Paste, right there */
@Composable
internal fun BoxScope.PasteHere161(st: WsState, place: (Overlay, Int, Float, Float) -> Unit) {
    val (page, x, y) = st.pasteAt161 ?: return
    val ctx = LocalContext.current
    var origin by remember { mutableStateOf(Offset.Zero) }; var area by remember { mutableStateOf(IntSize.Zero) }; var own by remember { mutableStateOf(IntSize.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot(); area = it.size }.clickable(interactionSource = null, indication = null) { st.pasteAt161 = null }) {
        val (o, k) = st.pagePlacement[page] ?: return@Box
        val px = o.x - origin.x + x * k; val py = o.y - origin.y + y * k; val shape = RoundedCornerShape(16.dp)
        Row(Modifier.offset { IntOffset((px - own.width / 2).roundToInt().coerceIn(8, (area.width - own.width - 8).coerceAtLeast(8)), (py - own.height - 28.dp.toPx()).roundToInt().coerceIn(8, (area.height - own.height - 8).coerceAtLeast(8))) }
            .onSizeChanged { own = it }.clip(shape).background(Color(0xFF101012)).border(1.4.dp, Champagne.Soft, shape)
            .clickable(role = Role.Button) { st.pasteAt161 = null; Clip161.paste(st, ctx); st.pendingPlace?.let { place(it, page, x, y); st.pendingPlace = null } }
            .padding(horizontal = 16.dp, vertical = 13.dp).testTag("paste161"), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ContentPaste, null, tint = Champagne.Soft, modifier = Modifier.size(23.dp))
            Text(stringResource(R.string.paste), color = Color.White, fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 9.dp))
        }
    }
}
