package io.github.karlagathon.signumpdf.ui.workspace

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ai.CloudAi
import io.github.karlagathon.signumpdf.ai.Translate
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.pdf.PdfExtra
import io.github.karlagathon.signumpdf.sign.CertStore
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.tools.PageThumb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat

/** Stamps and initials drawn as a PNG (transparent background) that is placed like an image. */
object Stamps {
    /** built-in stamps in the app language (custom text stays exactly as typed) */
    val PRESET_IDS = listOf(R.string.stamp_checked, R.string.stamp_done, R.string.stamp_copy, R.string.stamp_paid, R.string.stamp_received, R.string.stamp_draft, R.string.stamp_confidential)
    val COLORS = listOf(0xFFC62828.toInt(), 0xFF1565C0.toInt(), 0xFF2E7D32.toInt(), 0xFF212121.toInt())

    fun initials(name: String) = name.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString("") { it.first().uppercase() }.take(4)

    /** returns the stamp size in points */
    fun render(text: String, color: Int, framed: Boolean, out: File): Pair<Float, Float> {
        val lines = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(" ") }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = 72f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); letterSpacing = 0.06f }
        val small = Paint(p).apply { textSize = 38f; typeface = Typeface.DEFAULT }
        val widths = lines.mapIndexed { i, l -> (if (i == 0) p else small).measureText(l) }
        val pad = 28f
        val w = (widths.maxOrNull() ?: 10f) + pad * 2
        val h = pad * 2 + 72f + (lines.size - 1) * 48f
        val bmp = Bitmap.createBitmap(w.toInt() + 8, h.toInt() + 8, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (framed) {
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = 7f }
            c.drawRoundRect(RectF(4f, 4f, w + 4, h + 4), 18f, 18f, st)
        }
        var y = pad + 60f + 4
        lines.forEachIndexed { i, l ->
            val pp = if (i == 0) p else small
            c.drawText(l, 4 + (w - widths[i]) / 2, y, pp); y += 48f
        }
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val scale = 150f / bmp.width.coerceAtLeast(1) * (if (lines.size == 1 && lines[0].length <= 4) 0.45f else 1f)
        return bmp.width * scale to bmp.height * scale
    }
}

@Composable
fun ExtraDialogs(st: WsState, a: DocActions, list: LazyListState, scope: CoroutineScope) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val s = st.s
    val dismiss = { st.dialog = null }
    fun copy(t: String) {
        if (!a.redactionGate() || s.info?.canCopy != true) return
        ctx.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("text", t))
        App.toast(App.str(R.string.copied_chars, t.length))
    }
    when (val d = st.dialog) {
        Dlg.CertSign -> {
            val certs = CertStore.items
            var pick by remember { mutableStateOf(certs.firstOrNull()?.id) }
            var reason by remember { mutableStateOf("") }
            var loc by remember { mutableStateOf("") }
            SignumDialog(stringResource(R.string.t_cert_sign), dismiss, if (certs.isNotEmpty()) stringResource(R.string.sign_save_as) else null, {
                st.dialog = null; pick?.let { a.certSign(it, reason, loc) }
            }, confirmEnabled = pick != null, extraLabel = if (certs.isEmpty()) stringResource(R.string.certs) else null, onExtra = { st.dialog = null; App.go(Screen.Profile) }) {
                if (certs.isEmpty()) Text(stringResource(R.string.cert_none), color = c.text)
                certs.forEach { ce ->
                    SButton(ce.name + (if (ce.selfMade) " · " + stringResource(R.string.cert_self) else ""), { pick = ce.id }, Modifier.fillMaxWidth().padding(vertical = 2.dp), selected = pick == ce.id)
                }
                if (certs.isNotEmpty()) {
                    STextField(reason, { reason = it }, stringResource(R.string.sig_reason))
                    STextField(loc, { loc = it }, stringResource(R.string.sig_location))
                }
                Hint(stringResource(R.string.cert_sign_hint))
            }
        }

        Dlg.RedactPending -> SignumDialog(stringResource(R.string.redact_pending_title), dismiss, stringResource(R.string.redact_apply), {
            st.dialog = null; a.applyRedaction()
        }) {
            Text(stringResource(R.string.redact_pending_text), color = c.text)
        }

        is Dlg.Verify -> SignumDialog(stringResource(R.string.t_verify), dismiss, dismissLabel = stringResource(R.string.close)) {
            if (s.current.overlays.isNotEmpty()) Hint(stringResource(R.string.signed_doc_changed))
            if (d.results.isEmpty()) Text(stringResource(R.string.verify_none), color = c.text)
            d.results.forEachIndexed { i, r ->
                val ok = r.valid && r.coversWholeFile
                Text("${i + 1}. ${r.signer}", color = c.text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                r.date?.let { Text(DateFormat.getDateTimeInstance().format(it), color = c.text2, style = MaterialTheme.typography.bodySmall) }
                r.reason?.let { Text(it, color = c.text2, style = MaterialTheme.typography.bodySmall) }
                Text(stringResource(when {
                    !r.valid -> R.string.verify_broken
                    !r.coversWholeFile -> R.string.verify_changed_after
                    else -> R.string.verify_ok
                }), color = if (ok) c.accent else c.error)
                if (r.selfSigned) Hint(stringResource(R.string.verify_self))
                if (!r.certValidNow) Hint(stringResource(R.string.verify_expired))
                r.error?.let { Hint(it) }
            }
            Hint(stringResource(R.string.verify_hint))
        }

        Dlg.Stamp -> {
            val presets = Stamps.PRESET_IDS.map { stringResource(it) }
            var text by remember { mutableStateOf(presets[0]) }
            var color by remember { mutableStateOf(Stamps.COLORS[0]) }
            var framed by remember { mutableStateOf(true) }
            var withDate by remember { mutableStateOf(true) }
            val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(java.util.Date())
            val ini = Stamps.initials(Prefs.profileName)
            SignumDialog(stringResource(R.string.t_stamps), dismiss, stringResource(R.string.insert), {
                st.dialog = null; a.placeStamp(if (withDate) "$text\n$date" else text, color, framed)
            }, confirmEnabled = text.isNotBlank()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (ini.isNotEmpty()) SButton(ini, { text = ini; framed = false; withDate = false }, selected = text == ini)
                    presets.forEach { p -> SButton(p, { text = p }, selected = text == p, outlined = false) }
                }
                STextField(text, { text = it }, stringResource(R.string.stamp_text))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Stamps.COLORS.forEach { col ->
                        Box(Modifier.padding(4.dp).heightIn(min = 32.dp).aspectRatio(1f).clickable { color = col }
                            .then(Modifier.padding(if (color == col) 0.dp else 4.dp))
                            .then(Modifier.background(androidx.compose.ui.graphics.Color(col), androidx.compose.foundation.shape.CircleShape)))
                    }
                }
                SwitchRow(stringResource(R.string.stamp_frame), null, framed) { framed = it }
                SwitchRow(stringResource(R.string.stamp_date, date), null, withDate) { withDate = it }
                if (ini.isEmpty()) Hint(stringResource(R.string.stamp_initials_hint))
            }
        }

        Dlg.RepeatMonth -> {
            var months by remember { mutableIntStateOf(1) }
            val sample0 = stringResource(R.string.repeat_sample)
            val sample = PdfExtra.shiftDates(sample0, months)
            SignumDialog(stringResource(R.string.t_repeat_month), dismiss, stringResource(R.string.create_copy), {
                st.dialog = null; a.repeatMonth(months)
            }) {
                Text(stringResource(R.string.repeat_hint), color = c.text2)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SButton("−", { if (months > -12) months-- }, outlined = false)
                    Text(stringResource(R.string.repeat_months, months), color = c.text, modifier = Modifier.weight(1f))
                    SButton("+", { if (months < 12) months++ }, outlined = false)
                }
                Text("$sample0  →", color = c.muted, style = MaterialTheme.typography.bodySmall)
                Text(sample, color = c.accent)
            }
        }

        Dlg.PageNumbers -> {
            var fmt by remember { mutableIntStateOf(Prefs.pageNumFormat) }
            var pos by remember { mutableIntStateOf(Prefs.pageNumPos) }
            var start by remember { mutableStateOf("1") }
            var skip by remember { mutableStateOf(false) }
            var header by remember { mutableStateOf("") }
            var footer by remember { mutableStateOf("") }
            var size by remember { mutableStateOf(10f) }
            val total = s.geoms.size
            SignumDialog(stringResource(R.string.t_page_numbers), dismiss, stringResource(R.string.apply), {
                st.dialog = null; a.pageNumbers(fmt, pos, start.toIntOrNull() ?: 1, skip, header, footer, size)
            }) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..3).forEach { f -> SButton(PdfExtra.pageLabel(f, 1, total, stringResource(R.string.pn_page), stringResource(R.string.pn_of)), { fmt = f }, selected = fmt == f, outlined = false) }
                }
                Text(stringResource(R.string.pn_position), color = c.text2, modifier = Modifier.padding(top = 8.dp))
                Column {
                    listOf(0..2, 3..5).forEach { r ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            r.forEach { p -> SButton(listOf("↖", "↑", "↗", "↙", "↓", "↘")[p], { pos = p }, Modifier.weight(1f), selected = pos == p, outlined = false) }
                        }
                    }
                }
                STextField(start, { start = it.filter { ch -> ch.isDigit() }.take(5) }, stringResource(R.string.pn_start))
                SwitchRow(stringResource(R.string.pn_skip_first), null, skip) { skip = it }
                STextField(header, { header = it }, stringResource(R.string.pn_header))
                STextField(footer, { footer = it }, stringResource(R.string.pn_footer))
                Text(stringResource(R.string.font_size, size.toInt()), color = c.text2)
                androidx.compose.material3.Slider(size, { size = it }, valueRange = 7f..18f, colors = sliderColors())
            }
        }

        Dlg.Thumbs -> SignumDialog(stringResource(R.string.page_thumbs), dismiss, dismissLabel = stringResource(R.string.close),
            extraLabel = stringResource(R.string.bookmark_add), onExtra = { st.dialog = Dlg.Bookmark(s.lastPage.coerceIn(0, s.geoms.size - 1)) }) {
            LazyVerticalGrid(GridCells.Adaptive(96.dp), Modifier.fillMaxWidth().heightIn(max = 460.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(s.geoms) { i, g ->
                    Column(Modifier.clickable { st.dialog = null; scope.launch { list.scrollToItem(i) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                        PageThumb(s.renderer, i, g, 220, Modifier.fillMaxWidth().aspectRatio(g.width / g.height))
                        Text("${i + 1}", color = if (i == s.lastPage) c.accent else c.text2, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        is Dlg.Bookmark -> {
            var title by remember(d) { mutableStateOf(App.str(R.string.page_n, d.page + 1)) }
            SignumDialog(stringResource(R.string.bookmark_add), dismiss, stringResource(R.string.save), {
                st.dialog = null; a.addBookmark(d.page, title.trim())
            }, confirmEnabled = title.isNotBlank()) {
                STextField(title, { title = it }, stringResource(R.string.bookmark_title))
                Hint(stringResource(R.string.bookmark_hint, d.page + 1))
            }
        }

        Dlg.CloudConfirm -> {
            val p = CloudAi.Provider.entries[Prefs.aiProvider.coerceIn(0, CloudAi.Provider.entries.size - 1)]
            SignumDialog(stringResource(R.string.ai_confirm_title), dismiss, stringResource(R.string.ai_send), {
                st.dialog = null; a.summary(confirmedCloud = true)
            }, extraLabel = stringResource(R.string.ai_offline_instead), onExtra = { st.dialog = null; val m = Prefs.aiMode; Prefs.aiMode = 0; a.summary(); Prefs.aiMode = m }) {
                Text(stringResource(R.string.ai_confirm_text, p.label, s.name), color = c.text)
            }
        }

        is Dlg.Summary -> SignumDialog(stringResource(R.string.t_summary), dismiss, stringResource(R.string.copy), { copy(d.text) }, dismissLabel = stringResource(R.string.close)) {
            Text(listOf(R.string.ai_mode_a, R.string.ai_mode_b, R.string.ai_mode_c).getOrNull(d.mode)?.let { stringResource(it) } ?: "", color = c.muted, style = MaterialTheme.typography.bodySmall)
            Text(d.text, color = c.text, modifier = Modifier.padding(top = 6.dp))
            Hint(stringResource(R.string.summary_hint))
        }

        is Dlg.TranslatePick -> SignumDialog(stringResource(R.string.translate), dismiss) {
            Text(d.text.take(300), color = c.text2, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Translate.Lang.entries.forEach { l ->
                    SButton("${l.flag} ${stringResource(when (l) { Translate.Lang.DE -> R.string.lang_de; Translate.Lang.EN -> R.string.lang_en; Translate.Lang.BS -> R.string.lang_bs })}", { st.dialog = null; a.translateText(d.text, l) }, Modifier.weight(1f), outlined = false)
                }
            }
            Hint(stringResource(R.string.translate_hint))
        }

        is Dlg.Translated -> SignumDialog("${d.from.flag} → ${d.to.flag}", dismiss, stringResource(R.string.copy), { copy(d.text) }, dismissLabel = stringResource(R.string.close)) {
            Text(d.text, color = c.text)
        }

        else -> Unit
    }
}

