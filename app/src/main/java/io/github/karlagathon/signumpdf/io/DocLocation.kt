package io.github.karlagathon.signumpdf.io

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract

/**
 * Where a document lives (1.2.3 item 05), described only from what Android tells us: a readable path for local
 * storage documents, otherwise the providing app (Downloads, Drive …) and the content URI. No filesystem path is
 * invented and no storage permission is needed.
 */
data class DocLocation(
    /** a readable place, e.g. "Internal storage/Download/form.pdf"; null when Android does not expose one */
    val path: String?,
    /** the app that provides the document (Files, Drive, Downloads …) */
    val provider: String?,
    /** the raw content URI, for "Copy location" */
    val uri: String?,
    /** a folder Android's file app can open, when the provider supports it */
    val parent: Uri?,
    /** 1.4.6 item 3: the real file path when Android reveals it (for "Show in Files" with the file highlighted) */
    val file: String? = null,
)

object DocLocations {
    private const val EXTERNAL = "com.android.externalstorage.documents"

    /** "primary:Download/a/b.pdf" → "Internal storage/Download/a/b.pdf"; SD cards keep their volume id */
    internal fun readable(docId: String, internalName: String): String? {
        val colon = docId.indexOf(':')
        if (colon <= 0) return null
        val volume = docId.substring(0, colon); val rel = docId.substring(colon + 1)
        val root = if (volume == "primary") internalName else volume
        return if (rel.isEmpty()) root else "$root/$rel"
    }

    internal fun parentDocId(docId: String): String? {
        val colon = docId.indexOf(':')
        if (colon <= 0) return null
        val rel = docId.substring(colon + 1)
        val slash = rel.lastIndexOf('/')
        return docId.substring(0, colon + 1) + (if (slash < 0) "" else rel.substring(0, slash))
    }

    fun of(ctx: Context, uri: Uri?, internalName: String): DocLocation {
        if (uri == null) return DocLocation(null, null, null, null)
        if (uri.scheme == "file") return DocLocation(uri.path, null, uri.toString(), null)
        val authority = uri.authority
        val provider = authority?.let { a ->
            runCatching { ctx.packageManager.resolveContentProvider(a, 0)?.loadLabel(ctx.packageManager)?.toString() }.getOrNull()
        }
        val docId = runCatching { if (DocumentsContract.isDocumentUri(ctx, uri)) DocumentsContract.getDocumentId(uri) else null }.getOrNull()
        if (authority == EXTERNAL && docId != null) {
            val parent = parentDocId(docId)?.let { DocumentsContract.buildDocumentUri(EXTERNAL, it) }
            return DocLocation(readable(docId, internalName), provider, uri.toString(), parent, fsPath(docId))
        }
        // 1.4.6 item 3 (owner 21.12.2026: "I need the exact location, not 'Provided by Downloads'"): Downloads and the
        // media index usually know the real place — asked from Android, never guessed
        val real = realPath(ctx, uri, docId)
        if (real != null) {
            val rel = relative(real)
            val parent = rel?.let { parentDocId(it)?.let { p -> DocumentsContract.buildDocumentUri(EXTERNAL, p) } }
            return DocLocation(rel?.let { readable(it, internalName) } ?: real, provider, uri.toString(), parent, real)
        }
        return DocLocation(null, provider, uri.toString(), null)
    }

    /** "/storage/emulated/0/Download/a.pdf" → "primary:Download/a.pdf"; "/storage/1A2B-3C4D/x.pdf" → "1A2B-3C4D:x.pdf" */
    internal fun relative(path: String): String? {
        val p = path.removePrefix("/storage/")
        if (p == path) return null
        return if (p.startsWith("emulated/0/")) "primary:" + p.removePrefix("emulated/0/")
        else p.substringBefore('/').takeIf { it.isNotEmpty() && '/' in p }?.let { "$it:" + p.substringAfter('/') }
    }

    private fun fsPath(docId: String): String? {
        val colon = docId.indexOf(':'); if (colon <= 0) return null
        val vol = docId.substring(0, colon)
        return (if (vol == "primary") "/storage/emulated/0/" else "/storage/$vol/") + docId.substring(colon + 1)
    }

    /** the real file of a Downloads / media document, as far as Android tells it (raw: ids, MediaStore, name + size) */
    private fun realPath(ctx: Context, uri: Uri, docId: String?): String? = runCatching {
        if (docId != null && docId.startsWith("raw:")) return@runCatching docId.removePrefix("raw:").takeIf { java.io.File(it).isFile }
        val cr = ctx.contentResolver
        fun q(u: Uri, sel: String? = null, args: Array<String>? = null): String? = runCatching {
            cr.query(u, arrayOf(android.provider.MediaStore.MediaColumns.DATA), sel, args, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()?.takeIf { java.io.File(it).isFile }
        if (uri.authority == "media") q(uri)?.let { return@runCatching it }
        if (docId != null && docId.startsWith("msf:")) {
            val id = docId.removePrefix("msf:")
            q(android.provider.MediaStore.Files.getContentUri("external"), "${android.provider.BaseColumns._ID}=?", arrayOf(id))?.let { return@runCatching it }
        }
        // name + size in Android's media index (needs Signum's "All files" access, otherwise nothing is found)
        var name: String? = null; var size = -1L
        cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) { name = c.getString(0); size = if (c.isNull(1)) -1L else c.getLong(1) }
        }
        val n = name ?: return@runCatching null
        val hits = ArrayList<String>()
        cr.query(android.provider.MediaStore.Files.getContentUri("external"),
            arrayOf(android.provider.MediaStore.MediaColumns.DATA, android.provider.MediaStore.MediaColumns.SIZE),
            "${android.provider.MediaStore.MediaColumns.DISPLAY_NAME}=?", arrayOf(n), null)?.use { c ->
            while (c.moveToNext()) { val d = c.getString(0) ?: continue; if (size < 0 || c.getLong(1) == size) hits += d }
        }
        hits.singleOrNull()?.takeIf { java.io.File(it).isFile }   // two files with the same name and size: not guessed
    }.getOrNull()

    /** opens the parent folder in Android's file app where the provider allows it; false = not possible */
    fun openFolder(ctx: Context, folder: Uri): Boolean = runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(folder, DocumentsContract.Document.MIME_TYPE_DIR)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrElse {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(folder, "vnd.android.document/root").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
        }.getOrDefault(false)
    }
}
