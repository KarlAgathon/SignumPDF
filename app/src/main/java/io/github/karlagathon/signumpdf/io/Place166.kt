package io.github.karlagathon.signumpdf.io

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

/**
 * 1.6.6 (owner 25.12.2026: "Signum bas ima problema da pokaže tacnu lokaciji"): where a chosen folder really is, in the
 * words of the phone. What Android does not tell is not guessed: then the folder's name and the app it belongs to stand there.
 */
object Place166 {
    enum class Store { PHONE, CARD, OTHER }
    class At(val folders: List<String>, val store: Store, val provider: String? = null)

    /** Pure (tested): the id of a chosen folder → its folders and the storage they are on; null = the id says nothing */
    fun parse(authority: String, id: String): At? {
        fun parts(path: String) = path.split('/').filter { it.isNotEmpty() }
        if (id.startsWith("raw:/storage/emulated/")) return At(parts(id.removePrefix("raw:/storage/emulated/").substringAfter('/', "")), Store.PHONE)
        if (authority != "com.android.externalstorage.documents" || ':' !in id) return null
        val volume = id.substringBefore(':'); val path = parts(id.substringAfter(':'))
        return when (volume) {
            "primary" -> At(path, Store.PHONE)
            "home" -> At(listOf("Documents") + path, Store.PHONE)
            else -> At(path, Store.CARD)
        }
    }

    fun of(ctx: Context, tree: Uri): At {
        val authority = tree.authority.orEmpty()
        val id = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrDefault("")
        parse(authority, id)?.let { return it }
        val name = runCatching {
            ctx.contentResolver.query(DocumentsContract.buildDocumentUriUsingTree(tree, id), arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()
        val app = runCatching { ctx.packageManager.resolveContentProvider(authority, 0)?.loadLabel(ctx.packageManager)?.toString() }.getOrNull()
        return At(listOfNotNull(name), Store.OTHER, app)
    }
}
