package io.github.karlagathon.signumpdf.ui.scan

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.CompressLevel
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import java.io.File

/**
 * 1.3.7 beta.3 (redesign 1.10, agreed 14.12.2026): what a scan can be saved as. Only formats that really work
 * from a scan are offered: PDF, JPG, PNG, and Word / PowerPoint with each page as a picture (no text recognition).
 */
internal enum class ScanSaveFormat(val ext: String, val mime: String, val badge: String, val colour: Long, val label: Int) {
    PDF("pdf", "application/pdf", "PDF", 0xFFE5484D, R.string.scan_fmt_pdf),
    JPG("jpg", "image/jpeg", "JPG", 0xFFE0A13A, R.string.scan_fmt_jpg),
    PNG("png", "image/png", "PNG", 0xFF2F9E60, R.string.scan_fmt_png),
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "DOCX", 0xFF2B6FD6, R.string.scan_fmt_word),
    PPTX("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation", "PPTX", 0xFFD9653B, R.string.scan_fmt_ppt);

    val image get() = this == JPG || this == PNG
}

/** The file name with the extension of [f] (the stem is cleaned like a PDF name). */
internal fun scanFileName(readyName: String, f: ScanSaveFormat): String? =
    io.github.karlagathon.signumpdf.scan.ScanNames.pdfName(readyName.trim().substringBeforeLast('.', readyName.trim())
        .takeIf { it.isNotBlank() } ?: readyName)?.removeSuffix(".pdf")?.plus("." + f.ext)

/**
 * Writes the scan into [out] in format [f] (image formats: only [page] is written). Smaller = balanced
 * compression of the PDF; password = PDF password (opening needs it). Runs on a background thread.
 */
internal fun writeScanAs(snapshot: List<ScanPage>, layout: PdfTools.PageLayout, f: ScanSaveFormat, out: File, cacheDir: File,
                         smaller: Boolean, password: String?, page: Int = 0) {
    if (f.image) {
        val render = renderScanPage(snapshot[page]) ?: throw java.io.IOException()
        try {
            out.outputStream().use { check(render.bitmap.compress(
                if (f == ScanSaveFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                if (smaller) 80 else 95, it)) }
        } finally { render.bitmap.recycle() }
        return
    }
    val pdf = File.createTempFile("scan_save_", ".pdf", cacheDir)
    val small = File.createTempFile("scan_small_", ".pdf", cacheDir)
    try {
        writeScanPdf(snapshot, pdf, layout)
        var current = pdf
        if (smaller) { PdfTools.compress(pdf, small, CompressLevel.BALANCED); current = small }
        when (f) {
            ScanSaveFormat.PDF -> if (!password.isNullOrEmpty())
                PdfTools.protect(current, out, password, password, allowPrint = true, allowCopy = true, allowModify = false)
                else current.copyTo(out, overwrite = true)
            ScanSaveFormat.DOCX, ScanSaveFormat.PPTX -> io.github.karlagathon.signumpdf.pdf.PageRenderer(current).use { r ->
                val render: (Int, Int, Int) -> Bitmap? = { p, w, h -> r.renderBlocking(p, w, h, print = true) }
                if (f == ScanSaveFormat.DOCX) io.github.karlagathon.signumpdf.office.PdfToLayout.toDocxExact(current, out, render)
                else io.github.karlagathon.signumpdf.office.PdfToLayout.toPptx(current, out, exact = true, render)
            }
            else -> Unit
        }
    } finally { pdf.delete(); small.delete() }
}

@Composable
internal fun FormatStrip(selected: ScanSaveFormat, enabled: Boolean, onSelect: (ScanSaveFormat) -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("scan_save_formats"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ScanSaveFormat.entries.forEach { f ->
            val on = f == selected
            Column(Modifier.width(66.dp).clip(RoundedCornerShape(14.dp))
                .background(if (on) Color(0xFFC7AA72).copy(alpha = .12f) else c.surface)
                .border(1.dp, if (on) Color(0xFFC7AA72) else c.text.copy(alpha = .1f), RoundedCornerShape(14.dp))
                .clickable(enabled = enabled, role = Role.RadioButton) { onSelect(f) }
                .padding(vertical = 8.dp).testTag("scan_fmt_${f.ext}"),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(width = 28.dp, height = 34.dp).clip(RoundedCornerShape(5.dp)).background(Color(f.colour)),
                    contentAlignment = Alignment.BottomCenter) {
                    Text(f.badge, color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        modifier = Modifier.padding(bottom = 4.dp))
                }
                Text(stringResource(f.label), color = if (on) c.text else c.text2, style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp, start = 2.dp, end = 2.dp))
            }
        }
    }
}

@Composable
internal fun SaveChip(text: String, selected: Boolean, enabled: Boolean = true, tag: String = "", onClick: () -> Unit) {
    val c = LocalSignum.current
    Box(Modifier.clip(RoundedCornerShape(16.dp))
        .background(if (selected) Color(0xFFC7AA72).copy(alpha = .14f) else c.surface)
        .border(1.dp, if (selected) Color(0xFFC7AA72) else c.text.copy(alpha = .12f), RoundedCornerShape(16.dp))
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 7.dp).let { if (tag.isNotEmpty()) it.testTag(tag) else it }) {
        Text(text, color = if (selected) Color(0xFFF0DDB0) else c.text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
internal fun SaveSwitchRow(title: String, sub: String, checked: Boolean, enabled: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(enabled = enabled, role = Role.Switch) { onChange(!checked) }
        .padding(vertical = 6.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, style = MaterialTheme.typography.bodyLarge)
            Text(sub, color = c.text2, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked, null, enabled = enabled, colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF2F9E60)))
    }
}

/** Shares an already saved document (content uri) with other apps. */
internal fun shareSaved(uri: Uri, mime: String) {
    val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType(mime).putExtra(android.content.Intent.EXTRA_STREAM, uri)
        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    io.github.karlagathon.signumpdf.ui.App.activity?.startActivity(android.content.Intent.createChooser(i, null))
}

/** Opens a saved file: a PDF in Signum, anything else in the app Android picks. */
internal fun openSaved(uri: Uri, mime: String) {
    if (mime == "application/pdf") io.github.karlagathon.signumpdf.ui.App.openDocument(uri) {
        io.github.karlagathon.signumpdf.ui.App.go(io.github.karlagathon.signumpdf.ui.Screen.Workspace(it.id,
            io.github.karlagathon.signumpdf.ui.WsMode.VIEW))
    } else runCatching {
        io.github.karlagathon.signumpdf.ui.App.activity?.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW)
            .setDataAndType(uri, mime).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }.onFailure { io.github.karlagathon.signumpdf.ui.App.toast(io.github.karlagathon.signumpdf.ui.App.str(R.string.saved)) }
}
