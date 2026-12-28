package io.github.karlagathon.signumpdf.io

import io.github.karlagathon.signumpdf.data.metered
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

    /** true when Signum may read every file on the device (Android "All files access") */
    fun allFiles(): Boolean = android.os.Build.VERSION.SDK_INT < 30 || android.os.Environment.isExternalStorageManager()

    /**
     * Real path of a document on the device's shared storage, when it can be found (Files app, Downloads,
     * MediaStore). Null for attachments that live inside other apps (Gmail, WhatsApp...).
     */
    fun realPath(ctx: Context, uri: Uri): String? = runCatching {
        if (uri.scheme == "file") return@runCatching uri.path
        val auth = uri.authority ?: return@runCatching null
        val root = android.os.Environment.getExternalStorageDirectory().absolutePath
        if (auth == "com.android.externalstorage.documents") {
            val id = android.provider.DocumentsContract.getDocumentId(uri)
            val (vol, rel) = id.split(':', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            return@runCatching if (vol.equals("primary", true)) "$root/$rel" else "/storage/$vol/$rel"
        }
        if (auth == "com.android.providers.downloads.documents") {
            val id = android.provider.DocumentsContract.getDocumentId(uri)
            if (id.startsWith("raw:")) return@runCatching id.removePrefix("raw:")
        }
        // MediaStore and many file managers expose the path in _data
        ctx.contentResolver.query(uri, arrayOf("_data"), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.takeIf { it.startsWith("/") } else null
        }
    }.getOrNull()?.takeIf { File(it).exists() }

    fun persist(ctx: Context, uri: Uri) {
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
    }

    fun copyToFile(ctx: Context, uri: Uri, dest: File, maxBytes: Long = 1L shl 31, meter: io.github.karlagathon.signumpdf.data.Progress183.Meter? = null): File {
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
                    meter?.add(n)
                }
            }
        }
        return dest
    }

    /** Checks the PDF signature bytes instead of trusting the extension or MIME type. */
    fun looksLikePdf(f: File): Boolean = runCatching {
        f.inputStream().use { val b = ByteArray(1024); val n = it.read(b); String(b, 0, maxOf(0, n), Charsets.ISO_8859_1).contains("%PDF-") }
    }.getOrDefault(false)

    private fun beforeWrite(ctx: Context, uri: Uri): File {
        val key = uri.toString().byteInputStream().use { it.sha256() }.joinToString("") { "%02x".format(it) }
        return File(File(ctx.noBackupFilesDir, "pending-writes"), key)
    }

    /** If a provider write was interrupted, reopening the same URI can recover its prior contents. */
    @Synchronized fun recoverInterrupted(ctx: Context, uri: Uri, destination: File): Boolean {
        val backup = beforeWrite(ctx, uri)
        if (!backup.isFile) return false
        val expected = File(backup.parentFile, backup.name + ".digest")
        val actual = runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.sha256() } }.getOrNull()
        if (actual != null && ((expected.isFile && expected.readBytes().contentEquals(actual)) ||
                    backup.inputStream().use { it.sha256() }.contentEquals(actual))) {
            backup.delete()
            expected.delete()
            return false
        }
        if (!looksLikePdf(backup)) return false
        backup.copyTo(destination, overwrite = true)
        return true
    }

    /** Keep the pre-write bytes across provider failures, short writes and process death. */
    @Synchronized fun writeToUri(ctx: Context, src: File, uri: Uri) {
        // 1.8.3: read, keep the old one, write and read again; the end is reached only when what was written is the same
        val meter = io.github.karlagathon.signumpdf.data.Progress183.meter(src.length() * 4, .97f)
        val expected = src.inputStream().use { it.metered(meter).sha256() }
        val backup = beforeWrite(ctx, uri)
        val directory = requireNotNull(backup.parentFile).apply { mkdirs() }
        val journal = File(directory, backup.name + ".digest")
        if (!backup.exists()) {
            val stage = File.createTempFile("previous-", ".tmp", directory)
            try {
                val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("Destination unreadable")
                input.use { from ->
                    stage.outputStream().use { out ->
                        from.metered(meter).copyTo(out)
                        out.fd.sync()
                    }
                }
                check(stage.renameTo(backup))
            } finally { stage.delete() }
        }
        fun writeVerified(file: File, digest: ByteArray, count: io.github.karlagathon.signumpdf.data.Progress183.Meter? = null) {
            val resolver = ctx.contentResolver
            val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Destination unwritable")
            stream.use { out -> file.inputStream().use { it.metered(count).copyTo(out) } }
            val saved = resolver.openInputStream(uri)?.use { it.metered(count).sha256() }
            if (saved == null || !saved.contentEquals(digest)) throw IOException("Destination verification failed")
        }
        journal.replaceDurably(expected)
        try {
            writeVerified(src, expected, meter)
        } catch (failure: Exception) {
            // If rollback also fails, preserve the original inside private storage for a later retry.
            try {
                writeVerified(backup, backup.inputStream().use { it.sha256() })
                backup.delete()
                journal.delete()
            } catch (rollback: Exception) { failure.addSuppressed(rollback) }
            throw failure
        }
        backup.delete()
        journal.delete()
    }

    fun shareUri(ctx: Context, file: File): Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)

    /**
     * 1.3.10 (crash 15.12.2026: tapping a favourite on Home): a PDF anywhere on the phone (Documents, Download …)
     * is opened by Signum itself through its own file: URI when no FileProvider root covers it — never a crash.
     */
    fun openUri(ctx: Context, file: File): Uri = runCatching { shareUri(ctx, file) }.getOrElse { Uri.fromFile(file) }

    fun stageForShare(ctx: Context, src: File, name: String): File {
        val dir = File(ctx.cacheDir, "share/${java.util.UUID.randomUUID()}").apply { check(mkdirs()) }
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
