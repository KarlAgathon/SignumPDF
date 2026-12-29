package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.GppBad
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Add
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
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
import androidx.compose.ui.unit.sp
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
    /** built-in stamps in the app language (custom text stays exactly as typed); beta.26: ORIGINAL and more */
    val PRESET_IDS = listOf(R.string.stamp_checked, R.string.stamp_paid, R.string.stamp_copy, R.string.stamp_received,
        R.string.stamp_draft, R.string.stamp_confidential, R.string.stamp_original, R.string.stamp_true_copy,
        R.string.stamp_approved, R.string.stamp_rejected, R.string.stamp_urgent, R.string.stamp_done)
    val COLORS = listOf(0xFFC62828.toInt(), 0xFF1565C0.toInt(), 0xFF2E7D32.toInt(), 0xFF212121.toInt(), 0xFF6B7280.toInt())
    /** the colour a built-in stamp has in the sketch 1.4.5 (green = checked / paid, red = copy / confidential …) */
    fun presetColor(id: Int): Int = when (id) {
        R.string.stamp_checked, R.string.stamp_paid, R.string.stamp_approved, R.string.stamp_done, R.string.stamp_original -> COLORS[2]
        R.string.stamp_received, R.string.stamp_true_copy -> COLORS[1]
        R.string.stamp_draft -> COLORS[4]
        else -> COLORS[0]
    }

    /** beta.26 (1.4.5): a stamp as the user set it up; [round] = round seal with the text around and [middle] inside */
    data class Spec(val text: String, val color: Int, val round: Boolean = false, val middle: String = "", val framed: Boolean = true)

    fun saved(): List<Spec> = runCatching {
        val a = org.json.JSONArray(Prefs.customStamps)
        (0 until a.length()).map { i -> val o = a.getJSONObject(i)
            Spec(o.getString("t"), o.optInt("c", COLORS[1]), o.optBoolean("r"), o.optString("m"), o.optBoolean("f", true)) }
    }.getOrDefault(emptyList())

    fun save(list: List<Spec>) {
        val a = org.json.JSONArray()
        list.forEach { a.put(org.json.JSONObject().put("t", it.text).put("c", it.color).put("r", it.round).put("m", it.middle).put("f", it.framed)) }
        Prefs.customStamps = a.toString()
    }

    fun initials(name: String) = name.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString("") { it.first().uppercase() }.take(4)

    /** returns the stamp size in points */
    fun render(text: String, color: Int, framed: Boolean, out: File): Pair<Float, Float> =
        render(Spec(text, color, framed = framed), out)

    fun render(spec: Spec, out: File): Pair<Float, Float> {
        val bmp = bitmap(spec)
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val lines = spec.text.split('\n').filter { it.isNotBlank() }
        val scale = if (spec.round) 110f / bmp.width.coerceAtLeast(1)
            else 150f / bmp.width.coerceAtLeast(1) * (if (lines.size == 1 && lines[0].trim().length <= 4) 0.45f else 1f)
        val size = bmp.width * scale to bmp.height * scale
        bmp.recycle()
        return size
    }

    /** The stamp as a picture with a transparent background (also used for the previews in 1.4.5). */
    fun bitmap(spec: Spec): Bitmap = if (spec.round) roundSeal(spec) else rectangle(spec)

    private fun rectangle(spec: Spec): Bitmap {
        val color = spec.color
        val lines = spec.text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(" ") }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = 72f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); letterSpacing = 0.06f }
        val small = Paint(p).apply { textSize = 38f; typeface = Typeface.DEFAULT }
        val widths = lines.mapIndexed { i, l -> (if (i == 0) p else small).measureText(l) }
        val pad = 28f
        val w = (widths.maxOrNull() ?: 10f) + pad * 2
        val h = pad * 2 + 72f + (lines.size - 1) * 48f
        val bmp = Bitmap.createBitmap(w.toInt() + 8, h.toInt() + 8, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        // initials alone: an oval like a hand stamp (sketch 1.4.5), otherwise a rounded frame
        val oval = lines.size == 1 && lines[0].length <= 4
        if (spec.framed) {
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = 7f }
            if (oval) c.drawOval(RectF(6f, 6f, w + 2, h + 2), st) else c.drawRoundRect(RectF(4f, 4f, w + 4, h + 4), 18f, 18f, st)
        }
        var y = pad + 60f + 4
        lines.forEachIndexed { i, l ->
            val pp = if (i == 0) p else small
            c.drawText(l, 4 + (w - widths[i]) / 2, y, pp); y += 48f
        }
        return bmp
    }

    /** A round seal: double ring, the text running around the top, a star at the bottom, optional middle text. */
    private fun roundSeal(spec: Spec): Bitmap {
        val size = 520
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f; val cy = size / 2f
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = spec.color; style = Paint.Style.STROKE }
        ring.strokeWidth = 10f; c.drawCircle(cx, cy, size / 2f - 10f, ring)
        ring.strokeWidth = 4f; c.drawCircle(cx, cy, size / 2f - 92f, ring)
        val lines = spec.text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        val around = lines.firstOrNull() ?: " "
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = spec.color; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); letterSpacing = 0.12f }
        val r = size / 2f - 52f
        // the text fills at most 300° of the circle; the bottom keeps a small star
        tp.textSize = 50f
        val arc = (2 * Math.PI * r * 300 / 360).toFloat()
        while (tp.measureText(around) > arc && tp.textSize > 18f) tp.textSize -= 2f
        val path = android.graphics.Path().apply { addCircle(cx, cy, r, android.graphics.Path.Direction.CW) }
        val len = tp.measureText(around)
        val circumference = (2 * Math.PI * r).toFloat()
        // the path starts at 3 o'clock; centre the text on 12 o'clock (three quarters of the way round)
        val start = circumference * 0.75f - len / 2f
        c.drawTextOnPath(around, path, start, tp.textSize / 3f, tp)
        val star = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = spec.color; textSize = 46f; textAlign = Paint.Align.CENTER }
        c.drawText("★", cx, cy + r + 16f, star)
        val mid = spec.middle.ifBlank { lines.drop(1).joinToString(" ") }
        if (mid.isNotBlank()) {
            val mp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = spec.color; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textAlign = Paint.Align.CENTER }
            val parts = mid.split('\n').flatMap { it.chunked(14) }.take(3)
            mp.textSize = 58f
            val inner = (size / 2f - 100f) * 1.6f
            while (parts.any { mp.measureText(it) > inner } && mp.textSize > 18f) mp.textSize -= 2f
            val lh = mp.textSize * 1.15f
            var y = cy - lh * (parts.size - 1) / 2f + mp.textSize / 3f
            parts.forEach { c.drawText(it, cx, y, mp); y += lh }
        }
        return bmp
    }
}

@Composable
fun ExtraDialogs(st: WsState, a: DocActions, list: LazyListState, scope: CoroutineScope) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val s = st.s
    val dismiss = { st.dialog = null; st.left185() }
    fun copy(t: String) {
        if (!a.redactionGate() || s.info?.canCopy != true) return
        ctx.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("text", t))
        App.toast(App.str(R.string.copied_chars, t.length))
    }
    when (val d = st.dialog) {
        Dlg.CertSign -> {
            // 1.4.0 item 23: numbered steps, certificate cards with validity, one gold button
            val certs = CertStore.items
            var pick by remember { mutableStateOf(certs.firstOrNull()?.id) }
            var reason by remember { mutableStateOf("") }
            var loc by remember { mutableStateOf("") }
            SignumDialog(stringResource(R.string.t_cert_sign), dismiss, dismissLabel = null, titled = false) {
                io.github.karlagathon.signumpdf.ui.components.V2Header(androidx.compose.material.icons.Icons.Outlined.WorkspacePremium, stringResource(R.string.t_cert_sign), stringResource(R.string.cs_explain), io.github.karlagathon.signumpdf.ui.components.V2.Blue)
                io.github.karlagathon.signumpdf.ui.components.V2Step(1, stringResource(R.string.cs_step_cert))
                if (certs.isEmpty()) {
                    io.github.karlagathon.signumpdf.ui.components.V2Note(stringResource(R.string.cert_none))
                    Spacer(Modifier.height(12.dp))
                    io.github.karlagathon.signumpdf.ui.components.V2Go(stringResource(R.string.certs), androidx.compose.material.icons.Icons.Outlined.WorkspacePremium) { st.dialog = null; App.go(Screen.Profile) }
                } else {
                    certs.forEach { ce ->
                        val until = DateFormat.getDateInstance(DateFormat.MEDIUM).format(java.util.Date(ce.validTo))
                        io.github.karlagathon.signumpdf.ui.components.V2Card(androidx.compose.material.icons.Icons.Outlined.WorkspacePremium, ce.name, (if (ce.selfMade) stringResource(R.string.cert_self) + " · " else "") + "→ " + until,
                            if (ce.validTo < System.currentTimeMillis()) io.github.karlagathon.signumpdf.ui.components.V2.Red else io.github.karlagathon.signumpdf.ui.components.V2.Gold, pick == ce.id, Modifier.padding(bottom = 8.dp)) { pick = ce.id }
                    }
                    io.github.karlagathon.signumpdf.ui.components.V2Step(2, stringResource(R.string.cs_step_details))
                    STextField(reason, { reason = it }, stringResource(R.string.sig_reason))
                    STextField(loc, { loc = it }, stringResource(R.string.sig_location))
                    io.github.karlagathon.signumpdf.ui.components.V2Note(stringResource(R.string.cert_sign_hint))
                    Spacer(Modifier.height(12.dp))
                    io.github.karlagathon.signumpdf.ui.components.V2Go(stringResource(R.string.sign_save_as), androidx.compose.material.icons.Icons.Outlined.WorkspacePremium, enabled = pick != null) {
                        st.dialog = null; pick?.let { a.certSign(it, reason, loc) }
                    }
                }
            }
        }

        Dlg.RedactPending -> io.github.karlagathon.signumpdf.ui.components.Say185(androidx.compose.material.icons.Icons.Outlined.Block, stringResource(R.string.redact_pending_title), stringResource(R.string.redact_pending_text), dismiss, answers = listOf(
            io.github.karlagathon.signumpdf.ui.components.Answer162(androidx.compose.material.icons.Icons.Outlined.Check, stringResource(R.string.redact_apply), "", "redact_pending185", io.github.karlagathon.signumpdf.ui.components.Kind162.MAIN) { st.dialog = null; a.applyRedaction() }))

        is Dlg.Verify -> SignumDialog(stringResource(R.string.t_verify), dismiss, dismissLabel = stringResource(R.string.close), titled = false) {
            io.github.karlagathon.signumpdf.ui.components.V2Header(androidx.compose.material.icons.Icons.Outlined.VerifiedUser, stringResource(R.string.t_verify), stringResource(R.string.vf_explain), io.github.karlagathon.signumpdf.ui.components.V2.Green)
            if (s.current.overlays.isNotEmpty()) io.github.karlagathon.signumpdf.ui.components.V2Note(stringResource(R.string.signed_doc_changed), androidx.compose.material.icons.Icons.Outlined.WarningAmber, io.github.karlagathon.signumpdf.ui.components.V2.Orange)
            if (d.results.isEmpty()) io.github.karlagathon.signumpdf.ui.components.V2Note(stringResource(R.string.verify_none))
            d.results.forEachIndexed { i, r ->
                val ok = r.valid && r.coversWholeFile
                val tint = if (ok) io.github.karlagathon.signumpdf.ui.components.V2.Green else io.github.karlagathon.signumpdf.ui.components.V2.Red
                io.github.karlagathon.signumpdf.ui.components.V2Card(if (ok) androidx.compose.material.icons.Icons.Outlined.VerifiedUser else androidx.compose.material.icons.Icons.Outlined.GppBad, "${i + 1}. ${r.signer}",
                    listOfNotNull(r.date?.let { DateFormat.getDateTimeInstance().format(it) }, r.reason,
                        stringResource(when { !r.valid -> R.string.verify_broken; !r.coversWholeFile -> R.string.verify_changed_after; else -> R.string.verify_ok })).joinToString("\n"),
                    tint, ok, Modifier.padding(top = 8.dp), radio = false) {}
                if (r.selfSigned) io.github.karlagathon.signumpdf.ui.components.V2Note(stringResource(R.string.verify_self))
                if (!r.certValidNow) io.github.karlagathon.signumpdf.ui.components.V2Note(stringResource(R.string.verify_expired), androidx.compose.material.icons.Icons.Outlined.WarningAmber, io.github.karlagathon.signumpdf.ui.components.V2.Orange)
                r.error?.let { io.github.karlagathon.signumpdf.ui.components.V2Note(it, androidx.compose.material.icons.Icons.Outlined.WarningAmber, io.github.karlagathon.signumpdf.ui.components.V2.Red) }
            }
            io.github.karlagathon.signumpdf.ui.components.V2Note(stringResource(R.string.verify_hint))
        }

        Dlg.Stamp -> {
            // beta.26 (1.4.5): ready stamps incl. ORIGINAL / COPY, saved own stamps, round seals, live preview
            val presets = Stamps.PRESET_IDS.map { it to stringResource(it) }
            val saved = remember { Stamps.saved() }
            var text by remember { mutableStateOf(presets[0].second) }
            var color by remember { mutableStateOf(Stamps.presetColor(presets[0].first)) }
            var framed by remember { mutableStateOf(true) }
            var round by remember { mutableStateOf(false) }
            var middle by remember { mutableStateOf("") }
            var withDate by remember { mutableStateOf(Prefs.stampDate) }
            val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(java.util.Date())
            val ini = Stamps.initials(Prefs.profileName)
            fun spec() = Stamps.Spec(if (withDate && !round) "$text\n$date" else text, color, round,
                if (round && withDate) listOf(middle, date).filter { it.isNotBlank() }.joinToString("\n") else middle, framed)
            val preview = remember(text, color, framed, round, middle, withDate) {
                runCatching { Stamps.bitmap(spec()).asImageBitmap() }.getOrNull()
            }
            SignumDialog(stringResource(R.string.t_stamps), dismiss, stringResource(R.string.insert), {
                st.dialog = null; a.placeStamp(spec())
            }, confirmEnabled = text.isNotBlank(), extraLabel = stringResource(R.string.save), onExtra = {
                Stamps.save((saved + Stamps.Spec(text, color, round, middle, framed)).distinct())
                App.toast(App.str(R.string.saved))
            }) {
                Box(Modifier.fillMaxWidth().height(110.dp).background(androidx.compose.ui.graphics.Color(0xFFFAF8F3),
                    androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).padding(10.dp), contentAlignment = Alignment.Center) {
                    preview?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxSize().testTag("stamp_preview"),
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
                }
                // beta.28 (owner: "how do I choose another stamp, it's complicated"): every stamp as a small picture,
                // two per row — one tap chooses it; the preview above shows exactly what will be placed
                val choices: List<Stamps.Spec> = buildList {
                    presets.forEach { (id, p) -> add(Stamps.Spec(p, Stamps.presetColor(id))) }
                    if (ini.isNotEmpty()) add(Stamps.Spec(ini, Stamps.COLORS[1]))
                    addAll(saved)
                }
                choices.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { sp ->
                            val on = text == sp.text && round == sp.round
                            val img = remember(sp) { runCatching { Stamps.bitmap(sp).asImageBitmap() }.getOrNull() }
                            Box(Modifier.weight(1f).height(64.dp)
                                .background(androidx.compose.ui.graphics.Color(0xFFFAF8F3), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                .border(if (on) 2.5.dp else 0.dp, if (on) c.accent else androidx.compose.ui.graphics.Color.Transparent,
                                    androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                .clickable {
                                    text = sp.text; color = sp.color; round = sp.round; middle = sp.middle; framed = sp.framed
                                    if (sp.text == ini) withDate = false
                                }.testTag("stamp_choice").padding(8.dp), contentAlignment = Alignment.Center) {
                                img?.let { androidx.compose.foundation.Image(it, sp.text, Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                STextField(text, { text = it }, stringResource(R.string.stamp_text))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SButton(stringResource(R.string.stamp_shape_rect), { round = false }, Modifier.weight(1f), selected = !round)
                    SButton(stringResource(R.string.stamp_shape_round), { round = true }, Modifier.weight(1f).testTag("stamp_round"), selected = round)
                }
                if (round) STextField(middle, { middle = it }, stringResource(R.string.stamp_center_text))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    Stamps.COLORS.forEach { col ->
                        Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape)
                            .background(if (color == col) c.accent else androidx.compose.ui.graphics.Color.Transparent)
                            .padding(4.dp).clip(androidx.compose.foundation.shape.CircleShape)
                            .background(androidx.compose.ui.graphics.Color(col)).clickable { color = col })
                    }
                }
                if (!round) SwitchRow(stringResource(R.string.stamp_frame), null, framed) { framed = it }
                SwitchRow(stringResource(R.string.stamp_date, date), null, withDate) { withDate = it }
                if (ini.isEmpty()) Hint(stringResource(R.string.stamp_initials_hint))
            }
        }

        Dlg.RepeatMonth -> {
            var months by remember { mutableIntStateOf(1) }
            val sample0 = stringResource(R.string.repeat_sample)
            val sample = PdfExtra.shiftDates(sample0, months)
            SignumDialog(stringResource(R.string.t_repeat_month), dismiss, dismissLabel = null, titled = false) {
                io.github.karlagathon.signumpdf.ui.components.V2Header(androidx.compose.material.icons.Icons.Outlined.EventRepeat, stringResource(R.string.t_repeat_month), stringResource(R.string.repeat_hint), io.github.karlagathon.signumpdf.ui.components.V2.Purple)
                io.github.karlagathon.signumpdf.ui.components.V2Step(1, stringResource(R.string.rm_step))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    io.github.karlagathon.signumpdf.ui.components.V2Action(androidx.compose.material.icons.Icons.Outlined.Remove, "−1", io.github.karlagathon.signumpdf.ui.components.V2.Gold, Modifier.weight(1f)) { if (months > -12) months-- }
                    Text(stringResource(R.string.repeat_months, months), color = io.github.karlagathon.signumpdf.ui.components.V2.Gold, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                        fontSize = 18.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1.4f))
                    io.github.karlagathon.signumpdf.ui.components.V2Action(androidx.compose.material.icons.Icons.Outlined.Add, "+1", io.github.karlagathon.signumpdf.ui.components.V2.Gold, Modifier.weight(1f)) { if (months < 12) months++ }
                }
                io.github.karlagathon.signumpdf.ui.components.V2Step(2, stringResource(R.string.rm_preview))
                Text(sample0, color = c.muted, fontSize = 14.sp)
                io.github.karlagathon.signumpdf.ui.components.V2Result(androidx.compose.material.icons.Icons.Outlined.EventRepeat, sample)
                Spacer(Modifier.height(12.dp))
                io.github.karlagathon.signumpdf.ui.components.V2Go(stringResource(R.string.create_copy), androidx.compose.material.icons.Icons.Outlined.EventRepeat) { st.dialog = null; a.repeatMonth(months) }
            }
        }

        Dlg.PageNumbers -> PageNumbersSheet(s.geoms.size, s.name, dismiss) { fmt, pos, start, skip, header, footer, size, only ->
            st.dialog = null; a.pageNumbers(fmt, pos, start, skip, header, footer, size, only)
        }

        Dlg.Thumbs -> SignumDialog(stringResource(R.string.page_thumbs), dismiss, dismissLabel = stringResource(R.string.close),
            extraLabel = stringResource(R.string.bookmark_add), onExtra = { mark185(s) }) {
            LazyVerticalGrid(GridCells.Adaptive(96.dp), Modifier.fillMaxWidth().heightIn(max = 460.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(s.geoms) { i, g ->
                    Column(Modifier.clickable { st.dialog = null; scope.launch { list.scrollToItem(i) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                        PageThumb(s.renderer, i, g, 220, Modifier.fillMaxWidth().aspectRatio(g.width / g.height))
                        Text("${i + 1}", color = if (i == s.lastPage) c.accent else c.text2, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Dlg.CloudConfirm -> {
            val p = CloudAi.Provider.entries[Prefs.aiProvider.coerceIn(0, CloudAi.Provider.entries.size - 1)]
            io.github.karlagathon.signumpdf.ui.components.Say185(androidx.compose.material.icons.Icons.Outlined.CloudUpload, stringResource(R.string.ai_confirm_title), stringResource(R.string.ai_confirm_text, p.label, s.name), dismiss, answers = listOf(
                io.github.karlagathon.signumpdf.ui.components.Answer162(androidx.compose.material.icons.Icons.Outlined.CloudUpload, stringResource(R.string.ai_send), "", "cloud_send185", io.github.karlagathon.signumpdf.ui.components.Kind162.MAIN) { st.dialog = null; a.summary(confirmedCloud = true) },
                io.github.karlagathon.signumpdf.ui.components.Answer162(androidx.compose.material.icons.Icons.Outlined.PhoneAndroid, stringResource(R.string.ai_offline_instead), "", "cloud_offline185") { st.dialog = null; val m = Prefs.aiMode; Prefs.aiMode = 0; a.summary(); Prefs.aiMode = m }))
        }

        Dlg.NanoDownload -> io.github.karlagathon.signumpdf.ui.components.Say185(androidx.compose.material.icons.Icons.Outlined.Download, stringResource(R.string.ai_nano_dl_title), stringResource(R.string.ai_nano_dl_text), dismiss, answers = listOf(
            io.github.karlagathon.signumpdf.ui.components.Answer162(androidx.compose.material.icons.Icons.Outlined.Download, stringResource(R.string.ai_nano_dl_go), "", "nano_go185", io.github.karlagathon.signumpdf.ui.components.Kind162.MAIN) { st.dialog = null; a.downloadNanoAndSummarize() },
            io.github.karlagathon.signumpdf.ui.components.Answer162(androidx.compose.material.icons.Icons.Outlined.PhoneAndroid, stringResource(R.string.ai_offline_instead), "", "nano_offline185") { st.dialog = null; val m = Prefs.aiMode; Prefs.aiMode = 0; a.summary(); Prefs.aiMode = m }))

        Dlg.SummaryStart -> SummaryStartSheet(s.geoms.size, list.firstVisibleItemIndex.coerceIn(0, (s.geoms.size - 1).coerceAtLeast(0)), dismiss) { r, max, nano ->
            st.dialog = null; a.summaryRun(r.first, r.last, max, nano)
        }
        is Dlg.SummaryResult -> SummaryResultSheet(d, s.name, dismiss,
            onJump = { p -> st.dialog = null; scope.launch { list.animateScrollToItem(p.coerceIn(0, (s.geoms.size - 1).coerceAtLeast(0))) } },
            onCopy = { copy(it) },
            onTranslate = { t -> st.dialog = Dlg.TranslatePick(t) },
            onShare = { t ->
                runCatching { App.activity?.startActivity(android.content.Intent.createChooser(
                    android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, t), null)) }
            })
        is Dlg.Summary -> SignumDialog(stringResource(R.string.t_summary), dismiss, stringResource(R.string.copy), { copy(d.text) }, dismissLabel = stringResource(R.string.close)) {
            Text(listOf(R.string.ai_mode_a, R.string.ai_mode_b, R.string.ai_mode_c).getOrNull(d.mode)?.let { stringResource(it) } ?: "", color = c.muted, style = MaterialTheme.typography.bodySmall)
            Text(d.text, color = c.text, modifier = Modifier.padding(top = 6.dp))
            Hint(stringResource(R.string.summary_hint))
        }

        is Dlg.TranslatePick -> TranslateSheet(d.text, d.pages, list.firstVisibleItemIndex.coerceIn(0, (s.geoms.size - 1).coerceAtLeast(0)), dismiss) { text, from, to ->
            st.dialog = null; a.translateText(text, from, to)
        }

        is Dlg.Translated -> {
            val savePdf = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/pdf")) { u ->
                if (u != null) App.launchBusy(App.str(R.string.saving)) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val f = java.io.File(ctx.cacheDir, "export/translated_${System.nanoTime()}.pdf").apply { parentFile?.mkdirs() }
                        io.github.karlagathon.signumpdf.pdf.PdfTools.textToPdf(d.text, f)
                        io.github.karlagathon.signumpdf.io.FileIO.writeToUri(ctx, f, u); f.delete()
                    }
                    App.toast(App.str(R.string.saved))
                }
            }
            TranslatedSheet(d, dismiss, onCopy = { copy(it) }, onSavePdf = { savePdf.launch(s.name.removeSuffix(".pdf") + " (" + d.to.uppercase() + ").pdf") },
                onShare = { t -> runCatching { ctx.startActivity(android.content.Intent.createChooser(
                    android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, t), null)) } })
        }

        else -> Unit
    }
}

