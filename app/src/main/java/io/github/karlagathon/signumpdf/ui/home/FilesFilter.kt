package io.github.karlagathon.signumpdf.ui.home

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.V2
import io.github.karlagathon.signumpdf.ui.components.V2Chip
import io.github.karlagathon.signumpdf.ui.components.V2Go
import io.github.karlagathon.signumpdf.ui.components.V2Header
import io.github.karlagathon.signumpdf.ui.components.V2Label
import io.github.karlagathon.signumpdf.ui.components.V2Note
import io.github.karlagathon.signumpdf.ui.components.V2Tile
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import java.io.File

/** 1.4.0 item 17: what the Files list shows. Every kind except PDF is turned into a PDF when tapped. */
enum class FKind(val mimes: List<String>, val tint: Color) {
    PDF(listOf("application/pdf"), Color(0xFFE5484D)),
    IMAGES(listOf("image/jpeg", "image/png", "image/webp"), Color(0xFFA855F7)),
    WORD(listOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document"), Color(0xFF3B82F6)),
    EXCEL(listOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"), Color(0xFF22A06B)),
    POWERPOINT(listOf("application/vnd.openxmlformats-officedocument.presentationml.presentation"), Color(0xFFF97316)),
    TEXT(listOf("text/plain"), Color(0xFF9CA3AF)),
    WEB(listOf("text/html"), Color(0xFF14B8A6)),
    ALL(emptyList(), Color(0xFFE2C98F)),
}

enum class FSort { NEWEST, OPENED, NAME, LARGEST }

/** Sources are recognised by the folder the file sits in. */
enum class FSource(val match: (String) -> Boolean) {
    WHATSAPP({ it.contains("whatsapp") }),
    DOWNLOAD({ it.contains("/download") }),
    SCANS({ it.contains("/documents/signum") || it.contains("/signum/") }),
    VIBER({ it.contains("viber") }),
    TELEGRAM({ it.contains("telegram") }),
    MAIL({ it.contains("mail") || it.contains("outlook") || it.contains("attachment") }),
}

enum class FSpecial { SIGNED, FORMS, PASSWORD }

data class FilesFilter(
    val sort: FSort = FSort.NEWEST,
    val reversed: Boolean = false,
    val sources: Set<FSource> = emptySet(),
    /** 0 = today, 7, 30, -1 = any time */
    val days: Int = -1,
    val kind: FKind = FKind.PDF,
    val special: Set<FSpecial> = emptySet(),
) {
    val active: Int get() = sources.size + (if (days >= 0) 1 else 0) + (if (kind != FKind.PDF) 1 else 0) + special.size

    fun matches(f: DevFile, now: Long, flags: (DevFile) -> PdfFlags?): Boolean {
        val p = f.path.lowercase()
        if (sources.isNotEmpty() && sources.none { it.match(p) }) return false
        if (days >= 0) {
            val since = if (days == 0) java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0)
            }.timeInMillis else now - days * 86_400_000L
            if (f.modified < since) return false
        }
        if (special.isNotEmpty() && kind == FKind.PDF) {
            val fl = flags(f) ?: return false
            if (FSpecial.SIGNED in special && !fl.signed) return false
            if (FSpecial.FORMS in special && !fl.form) return false
            if (FSpecial.PASSWORD in special && !fl.password) return false
        }
        return true
    }

    fun order(list: List<DevFile>): List<DevFile> {
        val opened = if (sort == FSort.OPENED) Prefs.recents.mapNotNull { r -> r.path?.let { it to r.lastOpened } }.toMap() else emptyMap()
        val sorted = when (sort) {
            FSort.NEWEST -> list.sortedByDescending { it.modified }
            FSort.OPENED -> list.sortedWith(compareByDescending<DevFile> { opened[it.path] ?: 0L }.thenByDescending { it.modified })
            FSort.NAME -> list.sortedBy { it.name.lowercase() }
            FSort.LARGEST -> list.sortedByDescending { it.size }
        }
        return if (reversed) sorted.reversed() else sorted
    }
}

data class PdfFlags(val signed: Boolean, val form: Boolean, val password: Boolean)

/** Reads signature / form / password state once per file version (only when a "special" filter is used). */
object PdfFlagCache {
    private val cache = HashMap<String, PdfFlags>()
    @Synchronized fun peek(f: DevFile): PdfFlags? = cache[f.path + "@" + f.modified]
    fun read(f: DevFile): PdfFlags {
        peek(f)?.let { return it }
        val file = File(f.path)
        val flags = runCatching {
            if (PdfEngine.needsPassword(file)) PdfFlags(signed = false, form = false, password = true)
            else PdfEngine.info(file).let { PdfFlags(it.hasSignatures, it.hasForm, it.encrypted) }
        }.getOrDefault(PdfFlags(signed = false, form = false, password = false))
        synchronized(this) { cache[f.path + "@" + f.modified] = flags }
        return flags
    }
}

/** Non-PDF documents of one kind from Android's media index. */
fun mediaFiles(ctx: Context, kind: FKind): List<DevFile> = runCatching {
    val mimes = if (kind == FKind.ALL) FKind.entries.filter { it != FKind.ALL && it != FKind.PDF }.flatMap { it.mimes } else kind.mimes
    val base = MediaStore.Files.getContentUri("external")
    val proj = arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.DATA, MediaStore.Files.FileColumns.DISPLAY_NAME,
        MediaStore.Files.FileColumns.SIZE, MediaStore.Files.FileColumns.DATE_MODIFIED, MediaStore.Files.FileColumns.MIME_TYPE)
    val where = MediaStore.Files.FileColumns.MIME_TYPE + " IN (" + mimes.joinToString(",") { "?" } + ")"
    val out = ArrayList<DevFile>()
    ctx.contentResolver.query(base, proj, where, mimes.toTypedArray(), MediaStore.Files.FileColumns.DATE_MODIFIED + " DESC")?.use { c ->
        while (c.moveToNext() && out.size < 2000) {
            val path = c.getString(1) ?: continue
            out += DevFile(ContentUris.withAppendedId(base, c.getLong(0)), path, c.getString(2) ?: File(path).name, c.getLong(3),
                c.getLong(4) * 1000, c.getString(5) ?: "")
        }
    }
    out
}.getOrDefault(emptyList())

fun kindOf(mime: String): FKind = FKind.entries.firstOrNull { k -> k != FKind.ALL && mime in k.mimes } ?: FKind.PDF

@Composable
fun kindLabel(k: FKind): String = when (k) {
    FKind.PDF -> "PDF"
    FKind.IMAGES -> stringResource(R.string.fs_k_images)
    FKind.WORD -> "Word"
    FKind.EXCEL -> "Excel"
    FKind.POWERPOINT -> "PowerPoint"
    FKind.TEXT -> stringResource(R.string.fs_k_text)
    FKind.WEB -> "Web"
    FKind.ALL -> stringResource(R.string.fs_any)
}

@Composable
fun sourceLabel(s: FSource): String = when (s) {
    FSource.WHATSAPP -> "WhatsApp"
    FSource.DOWNLOAD -> stringResource(R.string.fs_src_download)
    FSource.SCANS -> stringResource(R.string.fs_src_scans)
    FSource.VIBER -> "Viber"
    FSource.TELEGRAM -> "Telegram"
    FSource.MAIL -> stringResource(R.string.fs_src_mail)
}

@Composable
fun specialLabel(s: FSpecial): String = stringResource(when (s) {
    FSpecial.SIGNED -> R.string.fs_signed; FSpecial.FORMS -> R.string.fs_forms; FSpecial.PASSWORD -> R.string.fs_password })

@Composable
fun daysLabel(d: Int): String = if (d == 0) stringResource(R.string.fs_today) else stringResource(R.string.fs_days, d)

/** The "Poredaj i filtriraj" sheet. [count] tells how many documents a filter would show (for the gold button). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilesFilterSheet(initial: FilesFilter, count: (FilesFilter) -> Int?, onDismiss: () -> Unit, onShow: (FilesFilter) -> Unit) {
    val c = LocalSignum.current
    var f by remember { mutableStateOf(initial) }
    SignumDialog(stringResource(R.string.fs_title), onDismiss, dismissLabel = null) {
        V2Header(Icons.Outlined.FilterList, stringResource(R.string.fs_title), null)
        V2Label(stringResource(R.string.fs_sort))
        val sorts = listOf(FSort.NEWEST to R.string.fs_newest, FSort.OPENED to R.string.fs_opened, FSort.NAME to R.string.fs_name, FSort.LARGEST to R.string.fs_largest)
        sorts.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (s, l) ->
                    val on = f.sort == s
                    V2Tile(stringResource(l), null, on, Modifier.weight(1f).testTag("fs_sort_${s.name.lowercase()}"),
                        icon = if (on) (if (f.reversed) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward) else null) {
                        f = if (on) f.copy(reversed = !f.reversed) else f.copy(sort = s, reversed = false)
                    }
                }
            }
        }
        Text(stringResource(R.string.fs_reverse_hint), color = c.muted, fontSize = 12.sp)
        V2Label(stringResource(R.string.fs_source))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FSource.entries.forEach { s -> V2Chip(sourceLabel(s), s in f.sources) { f = f.copy(sources = if (s in f.sources) f.sources - s else f.sources + s) } }
        }
        V2Label(stringResource(R.string.fs_when))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 7, 30, -1).forEach { d ->
                V2Tile(if (d < 0) stringResource(R.string.fs_any) else daysLabel(d), null, f.days == d, Modifier.weight(1f)) { f = f.copy(days = d) }
            }
        }
        V2Label(stringResource(R.string.fs_kind))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FKind.entries.forEach { k -> V2Chip(kindLabel(k), f.kind == k, tint = if (f.kind == k) k.tint else null) {
                f = f.copy(kind = k, special = if (k == FKind.PDF) f.special else emptySet()) } }
        }
        if (f.kind != FKind.PDF) V2Note(stringResource(R.string.fs_kind_note))
        if (f.kind == FKind.PDF) {
            V2Label(stringResource(R.string.fs_special))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FSpecial.entries.forEach { s -> V2Chip(specialLabel(s), s in f.special, tint = if (s in f.special) V2.Blue else null) {
                    f = f.copy(special = if (s in f.special) f.special - s else f.special + s) } }
            }
        }
        Spacer(Modifier.size(14.dp))
        val n = count(f)
        V2Go(if (n == null) stringResource(R.string.fs_checking) else stringResource(R.string.fs_show, n), Icons.Outlined.FilterList,
            Modifier.testTag("fs_show")) { onShow(f) }
        if (f != FilesFilter()) Text(stringResource(R.string.fs_reset), color = V2.Gold, fontSize = 14.sp,
            modifier = Modifier.padding(top = 10.dp).clickable { f = FilesFilter() })
    }
}
