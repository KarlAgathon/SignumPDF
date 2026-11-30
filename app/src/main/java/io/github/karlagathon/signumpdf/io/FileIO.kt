package io.github.karlagathon.signumpdf.io

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException

data class UriMeta(val name: String, val size: Long, val mime: String, val writable: Boolean)

object FileIO {
    fun meta(ctx: Context, uri: Uri): UriMeta {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
        var size = -1L
        var writable = false
        runCatching {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { i -> c.getString(i)?.let { name = it } }
                    c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }?.let { i -> if (!c.isNull(i)) size = c.getLong(i) }
                    c.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS).takeIf { it >= 0 }?.let { i ->
                        writable = c.getInt(i) and DocumentsContract.Document.FLAG_SUPPORTS_WRITE != 0
                    }
                }
            }
        }
        val mime = ctx.contentResolver.getType(uri) ?: guessMime(name)
        return UriMeta(sanitize(name), size, mime, writable)
    }

    fun guessMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "pdf" -> "application/pdf"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "txt" -> "text/plain"
        "html", "htm" -> "text/html"
        "zip" -> "application/zip"
        else -> "application/octet-stream"
    }

    /** Removes path separators and control characters; never trusts provider names as paths. */
    fun sanitize(name: String): String {
        val n = name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trimStart('.')
        return n.ifEmpty { "document" }.take(120)
    }

    fun persist(ctx: Context, uri: Uri) {
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
    }

    fun copyToFile(ctx: Context, uri: Uri, dest: File, maxBytes: Long = 1L shl 31): File {
        dest.parentFile?.mkdirs()
        val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("cannot open")
        input.use { ins ->
            dest.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = ins.read(buf); if (n < 0) break
                    total += n
                    if (total > maxBytes) throw IOException("file too large")
                    out.write(buf, 0, n)
                }
            }
        }
        return dest
    }

    /** Checks the PDF signature bytes instead of trusting the extension or MIME type. */
    fun looksLikePdf(f: File): Boolean = runCatching {
        f.inputStream().use { val b = ByteArray(1024); val n = it.read(b); String(b, 0, maxOf(0, n), Charsets.ISO_8859_1).contains("%PDF-") }
    }.getOrDefault(false)

    /** Writes [src] to the content URI and verifies the written length when the provider reports it. */
    fun writeToUri(ctx: Context, src: File, uri: Uri) {
        val os = runCatching { ctx.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: ctx.contentResolver.openOutputStream(uri, "w") ?: throw IOException("cannot write")
        os.use { out -> src.inputStream().use { it.copyTo(out, 64 * 1024) } }
        val m = meta(ctx, uri)
        if (m.size >= 0 && m.size != src.length()) throw IOException("size mismatch after write")
    }

    fun shareUri(ctx: Context, file: File): Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)

    fun stageForShare(ctx: Context, src: File, name: String): File {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val out = File(dir, sanitize(name))
        src.copyTo(out, overwrite = true)
        return out
    }

    fun shareIntent(ctx: Context, files: List<File>, mime: String): Intent {
        val uris = files.map { shareUri(ctx, it) }
        val i = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        i.type = mime
        i.clipData = ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(i, null)
    }

    fun human(size: Long): String = when {
        size < 0 -> ""
        size < 1024 -> "$size B"
        size < 1024 * 1024 -> "%.0f KB".format(size / 1024.0)
        else -> "%.1f MB".format(size / 1048576.0)
    }

    fun baseName(name: String) = name.substringBeforeLast('.', name)
}
