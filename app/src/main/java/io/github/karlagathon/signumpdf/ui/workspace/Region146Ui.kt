package io.github.karlagathon.signumpdf.ui.workspace

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.Region146
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 1.4.6 item 4: one part of a scanned page, chosen with a tap (page points) */
data class RegionSel(val page: Int, val bounds: RectF2)

/** 1.4.6 item 4: the tap could mean more than one thing — the user chooses */
data class RegionAsk(val page: Int, val region: RectF2?, val word: Pair<Int, Int>?)

private val GoldR = Color(0xFFD4AF37)

/** renders the page at [width] px and finds the thing under (x, y) — page points in, page points out */
internal fun DocActions.findRegion(page: Int, x: Float, y: Float): RectF2? {
    val s = st.s
    val g = s.geoms.getOrNull(page) ?: return null
    val w = 1000
    val h = (w * g.height / g.width).toInt().coerceIn(1, 2400)
    val bmp = s.renderer?.renderBlocking(page, w, h, print = true) ?: return null
    try {
        val px = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
        val k = w / g.width
        val box = Region146.find(px, w, h, (x * k).toInt(), (y * k).toInt()) ?: return null
        val pad = 2f
        return RectF2(box[0] / k - pad, box[1] / k - pad, (box[2] + 1) / k + pad, (box[3] + 1) / k + pad)
    } finally { bmp.recycle() }
}

/** a sharp crop of the region (about 300 dpi), for "Cut out PNG", "Move" and "Edit text" */
internal fun DocActions.cropRegion(r: RegionSel, dpi: Int = 300): Bitmap? {
    val s = st.s
    val g = s.geoms.getOrNull(r.page) ?: return null
    val k = dpi / 72f
    val w = (g.width * k).toInt().coerceAtMost(4200); val scale = w / g.width
    val h = (g.height * scale).toInt()
    val page = s.renderer?.renderBlocking(r.page, w, h, print = true) ?: return null
    try {
        val l = (r.bounds.left * scale).toInt().coerceIn(0, w - 1); val t = (r.bounds.top * scale).toInt().coerceIn(0, h - 1)
        val rr = (r.bounds.right * scale).toInt().coerceIn(l + 1, w); val b = (r.bounds.bottom * scale).toInt().coerceIn(t + 1, h)
        return Bitmap.createBitmap(page, l, t, rr - l, b - t)
    } finally { page.recycle() }
}

/** "Cover with white": a white box over the part (the scan underneath stays, nothing is invented) */
internal fun DocActions.coverRegion(r: RegionSel) {
    val b = r.bounds
    st.region146 = null
    st.add(Overlay(newId(), OverlayKind.WHITEOUT, r.page, (b.left + b.right) / 2, (b.top + b.bottom) / 2, b.width + 2f, b.height + 2f,
        color = 0xFFFFFFFF.toInt(), lockAspect = false))
}

/** "Move (covers the old place)": a picture of the part becomes a movable object; its old place is covered white */
internal fun DocActions.liftRegion(r: RegionSel) {
    App.launchBusy(App.str(R.string.applying)) {
        val file = withContext(Dispatchers.IO) {
            val bmp = cropRegion(r) ?: return@withContext null
            try {
                val dir = File(st.s.dir, "objects").apply { mkdirs() }
                File(dir, "region_${newId()}.png").also { f -> f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            } finally { bmp.recycle() }
        } ?: return@launchBusy
        val b = r.bounds
        coverRegion(r)
        val img = Overlay(newId(), OverlayKind.IMAGE, r.page, (b.left + b.right) / 2, (b.top + b.bottom) / 2, b.width, b.height, ref = file.absolutePath)
        st.add(img)
        st.selected = img.id
        st.dock144 = "move"
    }
}

/** "Cut out PNG": the part as a picture file */
internal fun DocActions.saveRegionPng(r: RegionSel) {
    pendingAny = { uri ->
        App.launchBusy(App.str(R.string.exporting)) {
            withContext(Dispatchers.IO) {
                val bmp = cropRegion(r) ?: error("render")
                try { ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: error("write") }
                finally { bmp.recycle() }
            }
            App.toast(App.str(R.string.exported))
        }
    }
    anyLauncher("${st.s.name.substringBeforeLast('.')}-page${r.page + 1}-part.png", "image/png")
}

/**
 * 1.4.6 item 5 (owner: "like Infix — OCR the selected part, then edit"): only this part is read, on the phone; the
 * user checks and changes the text; then the old part is covered in the paper's colour and the new text is placed in
 * the same box with a similar size. On a scan the font can only be similar, never the identical one.
 */
internal fun DocActions.ocrRegion(r: RegionSel, done: (String, Float) -> Unit) {
    App.launchBusy(App.str(R.string.loading)) {
        val (text, lines) = withContext(Dispatchers.IO) {
            val bmp = cropRegion(r) ?: return@withContext "" to 1
            try {
                val page = io.github.karlagathon.signumpdf.ocr.OcrEngine.recognize(bmp, 72f / 300f)
                page.lines.joinToString("\n") { it.text } to page.lines.size.coerceAtLeast(1)
            } finally { bmp.recycle() }
        }
        // the letters' size from the box: the line height in points, a little under (cap height + descenders)
        val size = (r.bounds.height / lines * 0.72f).coerceIn(6f, 48f)
        done(text, size)
    }
}

internal fun DocActions.replaceRegionText(r: RegionSel, text: String, size: Float) {
    val b = r.bounds
    st.region146 = null
    st.add(Overlay(newId(), OverlayKind.WHITEOUT, r.page, (b.left + b.right) / 2, (b.top + b.bottom) / 2, b.width + 2f, b.height + 2f,
        color = 0xFFFFFFFF.toInt(), lockAspect = false))
    if (text.isNotBlank()) st.add(Overlay(newId(), OverlayKind.TEXT, r.page, (b.left + b.right) / 2, (b.top + b.bottom) / 2, b.width, b.height,
        text = text, fontSize = size, color = 0xFF111111.toInt(), lockAspect = false))
}

/** the bar shown while a part is chosen (mockup "SIGNUM_1.4.6_Dodir_logo") */
@Composable
internal fun Region146Bar(st: WsState, actions: DocActions) {
    val r = st.region146 ?: return
    val c = LocalSignum.current
    var edit by remember(r) { mutableStateOf<Pair<String, Float>?>(null) }
    Column(Modifier.fillMaxWidth().padding(10.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xFF16161A))
        .border(1.5.dp, GoldR.copy(alpha = .6f), RoundedCornerShape(26.dp)).padding(vertical = 10.dp).testTag("region146_bar")) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, null, tint = GoldR, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.r146_found), color = GoldR, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 8.dp))
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(18.dp)).clickable { st.region146 = null }.testTag("region146_close"), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Close, stringResource(R.string.cancel), tint = c.text2)
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp, start = 8.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            @Composable fun act(icon: ImageVector, label: Int, sub: Int?, tag: String, run: () -> Unit) {
                Column(Modifier.width(92.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = run).padding(vertical = 8.dp).testTag(tag),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icon, null, tint = GoldR, modifier = Modifier.size(26.dp))
                    Text(stringResource(label), color = c.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                    if (sub != null) Text(stringResource(sub), color = c.text2, fontSize = 10.sp, maxLines = 2, lineHeight = 12.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            act(Icons.Outlined.TextFields, R.string.r146_edit_text, R.string.r146_edit_text_sub, "region146_edit") {
                actions.ocrRegion(r) { t, size -> edit = t to size }
            }
            act(Icons.Outlined.OpenWith, R.string.r146_move, R.string.r146_move_sub, "region146_move") { actions.liftRegion(r) }
            act(Icons.Outlined.CropSquare, R.string.r146_cover, R.string.r146_cover_sub, "region146_cover") { actions.coverRegion(r) }
            act(Icons.Outlined.Crop, R.string.r146_png, null, "region146_png") { actions.saveRegionPng(r) }
        }
    }
    edit?.let { (text0, size) ->
        var text by remember(text0) { mutableStateOf(text0) }
        SignumDialog(stringResource(R.string.r146_edit_text), { edit = null }, stringResource(R.string.apply), {
            edit = null; actions.replaceRegionText(r, text, size)
        }, dismissLabel = stringResource(R.string.cancel)) {
            Text(stringResource(if (text0.isBlank()) R.string.r146_ocr_empty else R.string.r146_ocr_check), color = c.text2, fontSize = 14.sp)
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().padding(top = 10.dp).testTag("region146_text"), minLines = 2)
            Text(stringResource(R.string.r146_font_note), color = c.text2, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** "What do you want to select?" (mockup "SIGNUM_1.4.6_Sta_oznaciti") */
@Composable
internal fun Region146Ask(st: WsState, actions: DocActions) {
    val a = st.regionAsk146 ?: return
    val c = LocalSignum.current
    SignumDialog(stringResource(R.string.r146_ask_title), { st.regionAsk146 = null }, dismissLabel = stringResource(R.string.cancel)) {
        Text(stringResource(R.string.r146_ask_sub), color = c.text2, fontSize = 14.sp)
        @Composable fun opt(icon: ImageVector, title: Int, sub: Int, tag: String, run: () -> Unit) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(18.dp)).background(c.surface2)
                .clickable { st.regionAsk146 = null; run() }.padding(14.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(GoldR.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = GoldR)
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(stringResource(title), color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(sub), color = c.text2, fontSize = 13.sp)
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = c.text2)
            }
        }
        a.region?.let { reg -> opt(Icons.Outlined.Image, R.string.r146_ask_part, R.string.r146_ask_part_sub, "region146_ask_part") { st.region146 = RegionSel(a.page, reg) } }
        a.word?.let { w -> opt(Icons.Outlined.EditNote, R.string.r146_ask_text, R.string.r146_ask_text_sub, "region146_ask_text") { st.textSel = TextSel(a.page, w.first, w.second) } }
        opt(Icons.Outlined.SelectAll, R.string.r146_ask_page, R.string.r146_ask_page_sub, "region146_ask_page") {
            val g = st.s.geoms.getOrNull(a.page) ?: return@opt
            actions.pickGraphic(a.page, g.width / 2, g.height / 2, allowPageImage = true) { }
        }
    }
}
