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
            return DocLocation(readable(docId, internalName), provider, uri.toString(), parent)
        }
        return DocLocation(null, provider, uri.toString(), null)
    }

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
