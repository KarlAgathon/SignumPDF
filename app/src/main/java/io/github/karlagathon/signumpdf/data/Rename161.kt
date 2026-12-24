package io.github.karlagathon.signumpdf.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.io.File

/**
 * 1.6.1 (owner 24.12.2026: "it said the place does not allow it, but it did it; and Favourites kept the old name"): what counts is
 * the name the file really has afterwards, not what the storage app answers, and every list gets the new name.
 */
internal object Rename161 {
    /** the ending stays when only the name before it was typed */
    fun name(old: String, typed: String): String {
        val end = old.substringAfterLast('.', "").takeIf { it.length in 1..5 }?.let { ".$it" }.orEmpty()
        return if (end.isEmpty() || typed.endsWith(end, true)) typed else typed.trimEnd('.', ' ') + end
    }

    private fun shown(ctx: Context, uri: Uri): String? = if (uri.scheme == "file") uri.path?.let { File(it) }?.takeIf { it.exists() }?.name else runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } }.getOrNull()

    /** true = the file has the new name now; call it away from the main thread */
    fun run(ctx: Context, r: RecentDoc, wanted: String): Boolean {
        val old = Uri.parse(r.uri); val to = name(r.name, wanted)
        if (to == r.name) return true
        val file = r.path?.let { File(it) }?.takeIf { it.isFile } ?: old.takeIf { it.scheme == "file" }?.path?.let { File(it) }?.takeIf { it.isFile }
        val next = file?.let { File(it.parentFile, to) }
        if (next != null && next.exists() && !next.name.equals(file.name, true)) return false
        val answer = if (old.scheme == "file") null else runCatching { DocumentsContract.renameDocument(ctx.contentResolver, old, to) }.getOrNull()
        var uri = answer ?: old; var now = shown(ctx, uri)
        // the storage app refused, but the file itself may be changed ("All files access")
        if ((now == null || now == r.name) && file != null && next != null && (next.isFile && !file.exists() || file.exists() && runCatching { file.renameTo(next) }.getOrDefault(false))) {
            if (old.scheme == "file" || shown(ctx, old) == null) uri = Uri.fromFile(next)
            now = next.name
            android.media.MediaScannerConnection.scanFile(ctx, arrayOf(file.absolutePath, next.absolutePath), null, null)
        }
        // some storages add or change the ending themselves; only the old name (or none) means that nothing happened
        if (now == null || now == r.name) return false
        Prefs.renamed161(r, r.copy(uri = uri.toString(), name = now, path = if (r.path == null) null else file?.let { File(it.parentFile, now) }?.takeIf { it.isFile }?.absolutePath ?: r.path))
        return true
    }
}
