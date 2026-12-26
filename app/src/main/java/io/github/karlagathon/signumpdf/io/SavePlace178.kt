package io.github.karlagathon.signumpdf.io

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.IOException

/**
 * 1.7.8 (owner 26.12.2026, mockups "Save-folder" 1 to 3): where scans go is chosen once in the settings: Documents, Downloads or any
 * folder. When sorting is on, a folder "Signum" is made there with one folder for each kind, each only when it is needed. The names of the
 * folders are the same in every language, so nothing is made twice when the language is changed. A place chosen on the save screen
 * counts for that scan only and is taken exactly as it is.
 */
object SavePlace178 {
    /** the two places every phone has; anything else is the address of a folder chosen in Android's own window */
    const val DOCUMENTS = ""
    const val DOWNLOADS = "downloads"
    const val HOME = "Signum"
    val KINDS = listOf("Documents", "ID cards", "Passports", "Books", "Whiteboards", "Business cards")

    /** Pure (tested): the folder of a kind of scan */
    fun folderOf(kind: String?): String = when (kind) { "CARD" -> "ID cards"; "PASSPORT" -> "Passports"; "BOOK" -> "Books"; "WHITEBOARD" -> "Whiteboards"; "BUSINESS" -> "Business cards"; else -> "Documents" }

    /** where Android's own window begins: in the folder that counts now */
    fun start(place: String): Uri? = runCatching { if (chosen(place)) Uri.parse(place).let { DocumentsContract.buildDocumentUriUsingTree(it, DocumentsContract.getTreeDocumentId(it)) }
        else DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents") }.getOrNull()

    fun chosen(place: String) = place != DOCUMENTS && place != DOWNLOADS

    /** Pure (tested): what is made below [base]; a folder that is called Signum already does not get another one inside */
    fun below(base: List<String>, sorted: Boolean, kind: String?): List<String> =
        if (!sorted) emptyList() else (if (base.lastOrNull().equals(HOME, ignoreCase = true)) emptyList() else listOf(HOME)) + folderOf(kind)

    /** Pure (tested): the folders of one of the two places of the phone */
    fun own(place: String, sorted: Boolean, kind: String?): List<String> = listOf(if (place == DOWNLOADS) "Downloads" else "Documents").let { it + below(it, sorted, kind) }

    /** the right to write there is still given (it is lost when the folder is deleted or the card is taken out for good) */
    fun usable(ctx: Context, place: String): Boolean = !chosen(place) || runCatching {
        val uri = Uri.parse(place); ctx.contentResolver.persistedUriPermissions.any { it.isWritePermission && it.uri == uri }
    }.getOrDefault(false)

    /** the folder to write into below the chosen one. When a folder cannot be made there, the scan goes into the chosen folder itself: sorting never costs a scan. */
    fun parent(ctx: Context, tree: Uri, below: List<String>): Uri {
        val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        return try { var at = root; for (name in below) at = child(ctx, tree, at, name); at } catch (_: Exception) { root }
    }

    private fun child(ctx: Context, tree: Uri, parent: Uri, name: String): Uri {
        val cr = ctx.contentResolver; val dir = DocumentsContract.Document.MIME_TYPE_DIR
        cr.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(parent)),
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE), null, null, null)?.use { q ->
            while (q.moveToNext()) if (q.getString(2) == dir && q.getString(1).equals(name, ignoreCase = true)) return DocumentsContract.buildDocumentUriUsingTree(tree, q.getString(0))
        }
        return DocumentsContract.createDocument(cr, parent, dir, name) ?: throw IOException("no folder")
    }
}
