package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.MyData
import io.github.karlagathon.signumpdf.data.PersonalField
import io.github.karlagathon.signumpdf.ocr.OcrEngine
import io.github.karlagathon.signumpdf.pdf.FieldType
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.SfCandidate
import io.github.karlagathon.signumpdf.pdf.SfLine
import io.github.karlagathon.signumpdf.pdf.SfNativeField
import io.github.karlagathon.signumpdf.pdf.SfPage
import io.github.karlagathon.signumpdf.pdf.SfSource
import io.github.karlagathon.signumpdf.pdf.SfType
import io.github.karlagathon.signumpdf.pdf.SmartFill
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.MenuEntry
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SMenu
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Pages checked at most per run (OCR of scanned pages is the slow part). */
private const val SF_MAX_PAGES = 30

/** One reviewed row: the detected candidate plus the user's choices (nothing is written until Apply). */
private data class SfRow(val c: SfCandidate, val type: SfType, val value: String, val include: Boolean,
    /** form field whose own box shows the value badly: write the value as page text there instead (field stays empty) */
    val asText: Boolean = false)

/**
 * Smart Fill (1.2.2): analyse → review → explicit Apply. Values come from "My personal data" (local) and can be
 * edited per row; nothing is inserted silently. Text values become normal editable text objects of the document
 * (move, resize, font, colour, delete, undo – one Undo removes the whole batch); form fields are filled by name.
 * Signatures are never part of the batch: each one is added with its own confirmation.
 */
@Composable
fun SmartFillDialog(st: WsState, a: DocActions, list: LazyListState, scope: CoroutineScope, dismiss: () -> Unit) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val s = st.s
    var progress by remember { mutableStateOf(0 to 1) }
    var done by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var limited by remember { mutableStateOf(false) }
    val rows = remember { mutableStateListOf<SfRow>() }
    var confirm by remember { mutableStateOf(false) }
    var current by remember { mutableIntStateOf(0) }
    val lang = ctx.resources.configuration.locales[0].language
    val today = remember(lang) {
        java.text.SimpleDateFormat(if (lang == "en") "dd/MM/yyyy" else "dd.MM.yyyy", java.util.Locale.ROOT).format(java.util.Date())
    }
    val profile = remember { MyData.fields().mapKeys { it.key.key } }

    LaunchedEffect(s.current.rev) {
        val rev = s.current.rev
        done = false; failed = false; rows.clear()
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val natives = runCatching { PdfTools.readFields(rev) }.getOrDefault(emptyList()).map {
                    SfNativeField(it.name, it.type == FieldType.TEXT, it.type == FieldType.SIGNATURE, it.value, it.readOnly, it.page, it.bounds)
                }
                val count = minOf(s.geoms.size, SF_MAX_PAGES)
                limited = s.geoms.size > SF_MAX_PAGES
                val pages = ArrayList<SfPage>()
                var renderer: PageRenderer? = null
                try {
                    for (p in 0 until count) {
                        ensureActive()
                        progress = (p + 1) to count
                        val g = s.geoms[p]
                        val scan = runCatching { PdfEngine.scanPage(rev, p) }.getOrNull()
                        if (scan != null && scan.hasText) {
                            pages += SfPage(p, g.width, g.height, joinRuns(scan.runs.map { SfLine(it.text, it.bounds) }), false)
                        } else {
                            val r = renderer ?: PageRenderer(rev).also { renderer = it }
                            val k = 2000f / maxOf(g.width, g.height)
                            val bmp = r.renderBlocking(p, (g.width * k).toInt(), (g.height * k).toInt(), print = true) ?: continue
                            val lines = try { OcrEngine.recognize(bmp, 1f / k).lines } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                catch (_: Exception) { emptyList() } finally { bmp.recycle() }
                            pages += SfPage(p, g.width, g.height, lines.map { SfLine(it.text, it.box) }, true)
                        }
                    }
                } finally { renderer?.close() }
                SmartFill.detect(pages, natives)
            }
        }
        result.onSuccess { found ->
            rows.addAll(found.map { cand -> SfRow(cand, cand.type, SmartFill.valueFor(cand.type, profile, today), cand.suggested) })
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; failed = true }
        done = true
    }

    fun jump(i: Int) {
        val row = rows.getOrNull(i) ?: return
        current = i
        if (row.c.page >= 0) scope.launch { list.animateScrollToItem(row.c.page) }
    }

    fun applyRows() {
        val chosen = rows.filter { it.include && it.value.isNotBlank() && it.type != SfType.SIGNATURE && it.type != SfType.UNKNOWN }
        val native = chosen.filter { it.c.source == SfSource.FORM_FIELD && it.c.fieldName != null && !it.asText }
            .associate { it.c.fieldName!! to it.value.trim() }
        // page text plus form fields the user chose to write as text (never both: the field itself stays untouched)
        val flat = chosen.filter { (it.c.source != SfSource.FORM_FIELD || it.asText) && it.c.target != null && it.c.page >= 0 }
        st.dialog = null
        var overflow = 0
        if (flat.isNotEmpty()) {
            if (s.info?.canModify != true) App.toast(App.str(R.string.sf_readonly))
            else {
                val added = flat.map { row ->
                    val t = row.c.target!!
                    var size = (t.height * 0.78f).coerceIn(7f, 12f)
                    var m = OverlayRender.measureText(ctx, row.value.trim(), size, false)
                    // shrink to fit the free space (down to 7 pt); never cut the text – overflow is reported instead
                    while (m.first > t.width && size > 7f) { size -= 0.5f; m = OverlayRender.measureText(ctx, row.value.trim(), size, false) }
                    if (m.first > t.width) overflow++
                    Overlay(newId(), OverlayKind.TEXT, row.c.page, t.left + m.first / 2f, (t.top + t.bottom) / 2f, m.first, m.second,
                        text = row.value.trim(), fontSize = size, lockAspect = false)
                }
                // one history step: Undo removes the whole batch; every item stays editable on its own
                s.setOverlays(s.current.overlays + added)
                st.selected = null
            }
        }
        val total = native.size + flat.size
        if (native.isNotEmpty()) App.launchBusy(App.str(R.string.applying)) {
            s.commitNative(access = io.github.karlagathon.signumpdf.data.DocumentAccess.FILL) { from, to -> PdfTools.fillFields(from, to, native, false) }
            App.toast(App.str(R.string.sf_done, total))
        } else if (total > 0) App.toast(App.str(R.string.sf_done, total))
        if (overflow > 0) App.toast(App.str(R.string.sf_overflow, overflow))
    }

    SignumDialogFull(dismiss) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(14.dp).testTag("smart_fill"),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.sf_title), color = c.text, style = MaterialTheme.typography.titleLarge)
            if (!done) {
                Text(stringResource(R.string.sf_analyzing, progress.first, progress.second), color = c.text2)
                LinearProgressIndicator(progress = { progress.first / progress.second.coerceAtLeast(1).toFloat() },
                    modifier = Modifier.fillMaxWidth(), color = MatteGoldWs, trackColor = c.separator)
                SButton(stringResource(R.string.cancel), dismiss, Modifier.fillMaxWidth())
                return@Column
            }
            val included = rows.count { it.include && it.value.isNotBlank() && it.type != SfType.SIGNATURE }
            val open = rows.count { (it.type == SfType.UNKNOWN || it.c.ambiguous) && !it.c.thirdParty }
            if (failed) Hint(stringResource(R.string.sf_failed))
            if (s.info?.hasSignatures == true) Hint(stringResource(R.string.sf_signed_doc))
            if (rows.isEmpty()) Hint(stringResource(R.string.sf_none))
            else Text(stringResource(R.string.sf_counts, rows.size, included, open), color = c.text2, modifier = Modifier.testTag("sf_counts"))
            if (limited) Hint(stringResource(R.string.sf_more_pages, SF_MAX_PAGES))
            if (profile.values.all { it.isBlank() }) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.sf_missing_data), color = c.text2, modifier = Modifier.weight(1f))
                SButton(stringResource(R.string.pd_title), { st.dialog = null; App.go(io.github.karlagathon.signumpdf.ui.Screen.MyData) }, outlined = false)
            }
            if (rows.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SButton(stringResource(R.string.previous), { jump((current - 1).coerceAtLeast(0)) }, enabled = current > 0)
                Text(stringResource(R.string.sf_field_of, current + 1, rows.size), color = c.text, modifier = Modifier.weight(1f))
                SButton(stringResource(R.string.next), { jump((current + 1).coerceAtMost(rows.lastIndex)) }, enabled = current < rows.lastIndex)
            }
            val listState = rememberLazyListState()
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(rows, key = { _, r -> r.c.id }) { i, row ->
                    SfRowView(row, i == current, today, profile, onFocus = { jump(i) },
                        onChange = { rows[i] = it },
                        onSignature = {
                            val target = row.c.target
                            if (target != null && s.info?.canModify == true) { st.dialog = Dlg.SignatureSpot(row.c.page, target) }
                            else { st.dialog = null; st.dialog = Dlg.SigChooser }
                        })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SButton(stringResource(R.string.sf_add_manual), {
                    st.dialog = Dlg.NewText(-1, 0f, 0f, null)
                }, Modifier.weight(1f).testTag("sf_add_manual"), outlined = false)
                SButton(stringResource(R.string.cancel), dismiss, Modifier.weight(1f), outlined = false)
                SButton(stringResource(R.string.apply), { confirm = true }, Modifier.weight(1f).testTag("sf_apply"), enabled = included > 0)
            }
        }
    }
    if (confirm) {
        val chosen = rows.filter { it.include && it.value.isNotBlank() && it.type != SfType.SIGNATURE && it.type != SfType.UNKNOWN }
        val replacing = chosen.count { it.c.existing.isNotBlank() }
        SignumDialog(stringResource(R.string.sf_title), { confirm = false }, stringResource(R.string.apply), {
            confirm = false; applyRows()
        }) {
            Hint(stringResource(R.string.sf_apply_confirm, chosen.size))
            if (replacing > 0) Hint(stringResource(R.string.sf_apply_replace, replacing))
        }
    }
}

/** the same matte gold as the scan screens */
internal val MatteGoldWs = Color(0xFFC6A66B)

/** Joins text runs of one baseline into lines (runs closer than ~1.2 em), so "Vorname:" and "____" read as one line. */
internal fun joinRuns(runs: List<SfLine>): List<SfLine> {
    val sorted = runs.filter { it.text.isNotBlank() }.sortedWith(compareBy({ it.box.top }, { it.box.left }))
    val out = ArrayList<SfLine>()
    for (r in sorted) {
        val last = out.lastOrNull()
        val h = (r.box.bottom - r.box.top).coerceAtLeast(1f)
        val sameLine = last != null && minOf(last.box.bottom, r.box.bottom) - maxOf(last.box.top, r.box.top) > 0.5f * h
        if (last != null && sameLine && r.box.left - last.box.right in -2f..(1.2f * h)) {
            out[out.lastIndex] = SfLine(last.text + (if (r.box.left - last.box.right > 0.15f * h) " " else "") + r.text,
                RectF2(minOf(last.box.left, r.box.left), minOf(last.box.top, r.box.top), maxOf(last.box.right, r.box.right), maxOf(last.box.bottom, r.box.bottom)))
        } else out += r
    }
    return out
}

@Composable
private fun SfRowView(row: SfRow, focused: Boolean, today: String, profile: Map<String, String>, onFocus: () -> Unit,
                      onChange: (SfRow) -> Unit, onSignature: () -> Unit) {
    val c = LocalSignum.current
    var typeMenu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.surface)
            .border(if (focused) 1.5.dp else 1.dp, if (focused) MatteGoldWs else c.separator, shape)
            .clickable(onClick = onFocus).padding(10.dp).testTag("sf_row"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val selectable = row.type != SfType.SIGNATURE && row.type != SfType.UNKNOWN && !row.c.thirdParty && !row.c.consent
            Checkbox(row.include && selectable, { onChange(row.copy(include = it)) }, enabled = selectable,
                colors = CheckboxDefaults.colors(checkedColor = MatteGoldWs, checkmarkColor = Color.Black))
            Column(Modifier.weight(1f)) {
                Text(row.c.label, color = c.text, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.sf_page, row.c.page + 1) + " · " + stringResource(sfSourceLabel(row.c.source)),
                    color = c.text2, style = MaterialTheme.typography.bodySmall)
            }
            Box {
                SButton(stringResource(sfTypeLabel(row.type)) + " ▾", { typeMenu = true }, outlined = false)
                SMenu(typeMenu, { typeMenu = false }, SfType.entries.filter { it != SfType.UNKNOWN }.map { t ->
                    MenuEntry(App.str(sfTypeLabel(t))) {
                        typeMenu = false
                        // changing the meaning proposes the matching value; the user can still edit it
                        onChange(row.copy(type = t, value = SmartFill.valueFor(t, profile, today),
                            include = t != SfType.SIGNATURE && !row.c.thirdParty && !row.c.consent))
                    }
                })
            }
        }
        reasonFor(row)?.let { Text(stringResource(it), color = c.text2, style = MaterialTheme.typography.bodySmall) }
        if (row.c.existing.isNotBlank()) Text(stringResource(R.string.sf_existing, row.c.existing), color = c.text2,
            style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (row.type == SfType.SIGNATURE) {
            SButton(stringResource(R.string.sf_add_signature), onSignature, Modifier.fillMaxWidth().heightIn(min = 48.dp))
        } else if (row.type != SfType.UNKNOWN) {
            STextField(row.value, { onChange(row.copy(value = it)) }, stringResource(R.string.sf_value), Modifier.fillMaxWidth())
            if (row.c.source == SfSource.FORM_FIELD && row.c.target != null && row.c.page >= 0) Row(
                Modifier.fillMaxWidth().clickable { onChange(row.copy(asText = !row.asText)) }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(row.asText, { onChange(row.copy(asText = it)) },
                    colors = CheckboxDefaults.colors(checkedColor = MatteGoldWs, checkmarkColor = Color.Black))
                Text(stringResource(R.string.sf_as_text), color = c.text2, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun reasonFor(row: SfRow): Int? = when {
    row.c.thirdParty -> R.string.sf_reason_third
    row.c.consent -> R.string.sf_reason_consent
    row.type == SfType.SIGNATURE -> R.string.sf_reason_signature
    row.type == SfType.UNKNOWN || row.c.ambiguous -> R.string.sf_reason_unclear
    row.c.existing.isNotBlank() -> R.string.sf_reason_existing
    else -> null
}

private fun sfSourceLabel(s: SfSource): Int = when (s) {
    SfSource.FORM_FIELD -> R.string.sf_src_field
    SfSource.PAGE_TEXT -> R.string.sf_src_text
    SfSource.OCR -> R.string.sf_src_ocr
}

internal fun sfTypeLabel(t: SfType): Int = when (t) {
    SfType.FIRST_NAME -> PersonalField.FIRST_NAME.label
    SfType.LAST_NAME -> PersonalField.LAST_NAME.label
    SfType.FULL_NAME -> R.string.sf_full_name
    SfType.BIRTH_DATE -> PersonalField.BIRTH_DATE.label
    SfType.BIRTH_PLACE -> PersonalField.BIRTH_PLACE.label
    SfType.STREET -> PersonalField.STREET.label
    SfType.HOUSE_NUMBER -> PersonalField.HOUSE_NUMBER.label
    SfType.ADDRESS -> R.string.sf_address
    SfType.POSTAL_CODE -> PersonalField.POSTAL_CODE.label
    SfType.CITY -> PersonalField.CITY.label
    SfType.POSTAL_CITY -> R.string.sf_postal_city
    SfType.COUNTRY -> PersonalField.COUNTRY.label
    SfType.PHONE -> PersonalField.PHONE.label
    SfType.EMAIL -> PersonalField.EMAIL.label
    SfType.DATE -> R.string.sf_today
    SfType.PLACE_DATE -> R.string.sf_place_date
    SfType.SIGNATURE -> R.string.signature
    SfType.UNKNOWN -> R.string.sf_choose
}
