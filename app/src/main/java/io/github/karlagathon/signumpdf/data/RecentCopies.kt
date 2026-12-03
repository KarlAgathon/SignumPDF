package io.github.karlagathon.signumpdf.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.security.MessageDigest

/**
 * Apps like WhatsApp, Gmail or a browser often give only a temporary read grant ("Open with"). After that the
 * original cannot be opened again from Recents. For such files Signum keeps a private copy (app-internal
 * storage, never shared, removed with the Recents entry or "Clear") and opens it when the original is gone.
 */
object RecentCopies {
    private const val MAX_FILES = 30
    private const val MAX_BYTES = 100L shl 20
    private var root: File? = null

    fun init(ctx: Context) { root = File(ctx.filesDir, "recent-copies").apply { mkdirs() } }

    private fun key(uri: String) = MessageDigest.getInstance("SHA-256").digest(uri.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)

    fun fileFor(uri: String): File? = root?.let { File(it, key(uri) + ".pdf") }

    fun has(uri: String) = fileFor(uri)?.let { it.exists() && it.length() > 0 } == true

    /**
     * Keeps a private copy of every recent document (a lasting permission can still break when the file is moved,
     * renamed or the providing app changes), so Recents always open.
     */
    fun remember(ctx: Context, uri: Uri, src: File) {
        if (!Prefs.keepHistory) return
        val f = fileFor(uri.toString()) ?: return
        if (src.length() > MAX_BYTES) return
        runCatching { src.copyTo(f, overwrite = true); f.setLastModified(System.currentTimeMillis()) }
        root?.listFiles()?.sortedByDescending { it.lastModified() }?.drop(MAX_FILES)?.forEach { it.delete() }
    }

    fun delete(uri: String) { fileFor(uri)?.delete() }
    fun clear() { root?.listFiles()?.forEach { it.delete() } }
}
