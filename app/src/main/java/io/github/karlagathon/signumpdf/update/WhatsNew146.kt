package io.github.karlagathon.signumpdf.update

import io.github.karlagathon.signumpdf.ui.theme.choice152
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.IosShare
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 1.5.2: champagne on dark, its deep variant on the light theme (readable text) */
private val GoldW: Color @androidx.compose.runtime.Composable get() = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.homeIcon

/** 1.4.6 item 12: one change for the export — tag, short title, and the longer explanation when the manifest has it */
internal data class Change146(val tag: NoteTag?, val title: String, val detail: String)

/** short lines (always) joined with the detailed blocks ("[NEW] Title" line + explanation lines, blocks split by a blank line) */
internal fun changes146(notes: String, details: String): List<Change146> {
    val short = noteLines(notes)
    val blocks = details.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }.map { b ->
        val first = b.lineSequence().first().trim()
        val tag = NoteTag.entries.firstOrNull { first.startsWith(it.key, ignoreCase = true) }
        Change146(tag, (if (tag != null) first.substring(tag.key.length) else first).trim(), b.lines().drop(1).joinToString(" ") { it.trim() }.trim())
    }
    return if (blocks.isNotEmpty()) blocks else short.map { (t, s) -> Change146(t, s, "") }
}

/** full screen "What's new" (mockup "SIGNUM_1.4.6_Sta_je_novo"), scrollable, Back to close, Export at the top */
@Composable
internal fun WhatsNewScreen146(info: UpdateInfo, lang: String, onClose: () -> Unit) {
    val c = LocalSignum.current
    var export by remember { mutableStateOf(false) }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().navigationBarsPadding().testTag("whats_new146")) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(onClick = onClose).testTag("whats_new146_back"), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.text)
                }
                Text(stringResource(R.string.update_notes), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 6.dp))
                Row(Modifier.clip(RoundedCornerShape(20.dp)).border(1.dp, GoldW, RoundedCornerShape(20.dp)).clickable { export = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp).testTag("whats_new146_export"), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.IosShare, null, tint = GoldW, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.w146_export), color = c.text, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp))
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.dp, GoldW.copy(alpha = .5f), RoundedCornerShape(22.dp)).padding(16.dp)) {
                    Text(VERSION_FMT.format(info.versionName), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(listOf(info.published, BUILD_FMT.format(info.versionCode)).filter { it.isNotBlank() }.joinToString(" · "), color = c.text2, fontSize = 14.sp)
                }
                val groups = noteLines(info.notesFor(lang)).groupBy { it.first }
                listOf(NoteTag.NEW, NoteTag.FIXED, NoteTag.FASTER, null).forEach { t ->
                    val items = groups[t].orEmpty(); if (items.isEmpty()) return@forEach
                    Text(stringResource(t?.label ?: R.string.w146_other).uppercase(), color = GoldW, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                    items.forEach { (tag, text) ->
                        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(18.dp)).background(c.surface).padding(14.dp), verticalAlignment = Alignment.Top) {
                            if (tag != null) Text(stringResource(tag.label), color = if (tag == NoteTag.NEW) GoldW else c.text, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(end = 10.dp, top = 2.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF2E2914)).padding(horizontal = 8.dp, vertical = 3.dp))
                            Text(text, color = c.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.size(12.dp))
            }
            Row(Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 54.dp).clip(RoundedCornerShape(16.dp)).border(1.5.dp, GoldW, RoundedCornerShape(16.dp))
                .clickable(onClick = onClose).testTag("whats_new146_close"), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = GoldW)
                Text(stringResource(R.string.back), color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
            }
        }
    }
    if (export) ExportDialog146(info, lang) { export = false }
}

@Composable
private fun ExportDialog146(info: UpdateInfo, lang: String, onClose: () -> Unit) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var pdf by remember { mutableStateOf(true) }
    SignumDialog(stringResource(R.string.w146_export_title), onClose, stringResource(R.string.share), {
        onClose()
        App.launchBusy(App.str(R.string.exporting)) {
            val file = withContext(Dispatchers.IO) { WhatsNewExport.write(ctx, info, lang, pdf) }
            App.activity?.startActivity(FileIO.shareIntent(ctx, listOf(file), if (pdf) "application/pdf" else "text/plain"))
        }
    }, dismissLabel = stringResource(R.string.cancel)) {
        Text(stringResource(R.string.w146_export_sub), color = c.text2, fontSize = 14.sp)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(true to R.string.w146_pdf, false to R.string.w146_txt).forEach { (isPdf, label) ->
                val on = pdf == isPdf
                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).choice152(on, RoundedCornerShape(18.dp), c.surface2, c.separator).clickable { pdf = isPdf }.padding(14.dp)
                    .testTag(if (isPdf) "w146_pdf" else "w146_txt")) {
                    Text(stringResource(label), color = if (on) Champagne.Soft else c.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }
        }
    }
}

/** builds the detailed export: white paper, gold headings, black text (prints well); nothing but the notes is included */
internal object WhatsNewExport {
    fun write(ctx: Context, info: UpdateInfo, lang: String, pdf: Boolean): File {
        val dir = File(ctx.cacheDir, "whatsnew").apply { mkdirs() }
        val items = changes146(info.notesFor(lang), info.detailsFor(lang))
        val name = "SIGNUM-${info.versionName}-" + ctx.getString(R.string.w146_file)
        val tagText = { t: NoteTag? -> t?.let { ctx.getString(it.label) } ?: ctx.getString(R.string.w146_other) }
        if (!pdf) {
            val out = File(dir, "$name.txt")
            out.writeText(buildString {
                append(VERSION_FMT.format(info.versionName)).append(" — ").append(ctx.getString(R.string.update_notes)).append('\n')
                append(listOf(info.published, BUILD_FMT.format(info.versionCode)).filter { it.isNotBlank() }.joinToString(" · ")).append("\n\n")
                items.forEach { ch ->
                    append('[').append(tagText(ch.tag)).append("] ").append(ch.title).append('\n')
                    if (ch.detail.isNotBlank()) append("    ").append(ch.detail).append('\n')
                    append('\n')
                }
            })
            return out
        }
        val out = File(dir, "$name.pdf")
        val doc = PdfDocument()
        val pageW = 595; val pageH = 842; val margin = 48f
        val gold = 0xFFB8932E.toInt(); val ink = 0xFF141414.toInt(); val grey = 0xFF5A5A5A.toInt()
        val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = 0f
        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
            canvas = page!!.canvas
            y = margin
            canvas!!.drawRect(0f, 0f, pageW.toFloat(), 6f, Paint().apply { color = gold })
        }
        fun layout(text: String, size: Float, color: Int, face: Typeface = Typeface.DEFAULT, width: Float = pageW - 2 * margin): StaticLayout {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = face }
            return StaticLayout.Builder.obtain(text, 0, text.length, tp, width.toInt()).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f, 1f).build()
        }
        fun draw(l: StaticLayout, x: Float = margin) {
            if (y + l.height > pageH - margin) newPage()
            canvas!!.save(); canvas!!.translate(x, y); l.draw(canvas!!); canvas!!.restore(); y += l.height
        }
        newPage()
        draw(layout("Signum", 34f, ink, bold))
        draw(layout(VERSION_FMT.format(info.versionName) + " — " + ctx.getString(R.string.update_notes), 18f, gold, bold))
        draw(layout(listOf(info.published, BUILD_FMT.format(info.versionCode)).filter { it.isNotBlank() }.joinToString(" · ") + "   ·   " +
            ctx.getString(R.string.w146_counts, items.count { it.tag == NoteTag.NEW }, items.count { it.tag == NoteTag.FIXED }), 11f, grey))
        y += 18f
        items.forEach { ch ->
            val tag = tagText(ch.tag).uppercase()
            val tagL = layout(tag, 9f, if (ch.tag == NoteTag.NEW) gold else ink, bold)
            val title = layout(ch.title, 13.5f, ink, bold, pageW - 2 * margin - 78f)
            val detail = ch.detail.takeIf { it.isNotBlank() }?.let { layout(it, 11f, grey, width = pageW - 2 * margin - 78f) }
            val h = maxOf(title.height + (detail?.height ?: 0) + 6f, 22f) + 14f
            if (y + h > pageH - margin) newPage()
            val cv = canvas!!
            cv.drawRoundRect(RectF(margin, y + 2f, margin + 66f, y + 20f), 9f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF4EBD2.toInt() })
            cv.save(); cv.translate(margin + (66f - tagL.getLineWidth(0)) / 2, y + 6f); tagL.draw(cv); cv.restore()
            cv.save(); cv.translate(margin + 78f, y); title.draw(cv); cv.restore()
            detail?.let { cv.save(); cv.translate(margin + 78f, y + title.height + 4f); it.draw(cv); cv.restore() }
            y += h
            cv.drawLine(margin, y - 7f, pageW - margin, y - 7f, Paint().apply { color = 0xFFE6E0CF.toInt(); strokeWidth = 0.6f })
        }
        page?.let { doc.finishPage(it) }
        out.outputStream().use { doc.writeTo(it) }
        doc.close()
        return out
    }
}

private const val VERSION_FMT = "SIGNUM %1\$s"
private const val BUILD_FMT = "build %1\$d"
