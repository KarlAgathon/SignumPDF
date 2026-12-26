package io.github.karlagathon.signumpdf.io

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * 1.6.0 (owner 23.12.2026, mockup "SIGNUM_Korak_7": name and one button): a scan goes straight into Signum's own folder
 * Documents/Signum, without the folder window of Android. The file is read again after writing; when anything is wrong nothing stays
 * behind and the scan is still there. A file with the same name is never replaced.
 */
object SaveHere160 {
    /** Android 10 and newer need no permission for an own file there; before that the storage permission decides */
    fun possible(ctx: Context): Boolean = Build.VERSION.SDK_INT >= 29 ||
        ctx.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED

    /** 1.7.8: [folders] as they are shown ("Documents" or "Downloads" first, see [SavePlace178]) */
    private fun top(folders: List<String>) = if (folders.first() == "Downloads" || folders.first() == "Download") Environment.DIRECTORY_DOWNLOADS else Environment.DIRECTORY_DOCUMENTS
    fun folder(folders: List<String>): File = folders.drop(1).fold(Environment.getExternalStoragePublicDirectory(top(folders))) { d, n -> File(d, n) }

    /** Pure (tested): "Letter.pdf" → "Letter (2).pdf" while [taken] says that the name is used */
    fun free(name: String, taken: (String) -> Boolean): String {
        if (!taken(name)) return name
        val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        var k = 2
        while (taken(name.substring(0, dot) + " ($k)" + name.substring(dot))) k++
        return name.substring(0, dot) + " ($k)" + name.substring(dot)
    }

    /** Pure (tested): the folders of [path] as they are called on the phone: "/storage/emulated/0/Documents/Signum/a.pdf" → Documents, Signum */
    fun folders(path: String): List<String> {
        val rel = if (path.startsWith("/storage/emulated/")) path.removePrefix("/storage/emulated/").substringAfter('/', "") else path.removePrefix("/storage/").removePrefix("/sdcard/")
        return rel.split('/').filter { it.isNotEmpty() }.dropLast(1)
    }

    fun put(ctx: Context, temp: File, name: String, mime: String, folders: List<String>): Uri {
        val dir = folder(folders)
        if (Build.VERSION.SDK_INT < 29) {
            if (!dir.isDirectory && !dir.mkdirs()) throw IOException("folder")
            val f = File(dir, free(name) { File(dir, it).exists() })
            try { temp.copyTo(f, overwrite = false); check(temp.inputStream(), f.inputStream()) } catch (e: Throwable) { f.delete(); throw e }
            android.media.MediaScannerConnection.scanFile(ctx, arrayOf(f.absolutePath), arrayOf(mime), null)
            return Uri.fromFile(f)
        }
        val cr = ctx.contentResolver
        val uri = cr.insert(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, free(name) { File(dir, it).exists() }); put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, (listOf(top(folders)) + folders.drop(1)).joinToString("/")); put(MediaStore.MediaColumns.IS_PENDING, 1)
        }) ?: throw IOException("no target")
        try {
            (cr.openOutputStream(uri, "w") ?: throw IOException("no target")).use { out -> temp.inputStream().use { it.copyTo(out) } }
            check(temp.inputStream(), cr.openInputStream(uri) ?: throw IOException("unreadable"))
            cr.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Throwable) { runCatching { cr.delete(uri, null, null) }; throw e }
        return uri
    }

    private fun check(a: java.io.InputStream, b: java.io.InputStream) { if (!sum(a).contentEquals(sum(b))) throw IOException("written file differs") }
    private fun sum(s: java.io.InputStream): ByteArray = s.use { i -> val d = MessageDigest.getInstance("SHA-256"); val b = ByteArray(64 * 1024); while (true) { val n = i.read(b); if (n < 0) break; d.update(b, 0, n) }; d.digest() }
}
