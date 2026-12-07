package io.github.karlagathon.signumpdf.data

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * 1.2.6 C01: document versions. Before "Save changes" overwrites the original, its current content is kept here
 * (app-private storage, never shared). At most [KEEP] versions per document, the oldest is dropped. A version is
 * only ever restored as a NEW copy (never silently over the original) and deleted only when the user asks.
 */
object Versions {
    const val KEEP = 5
    data class Version(val file: File, val time: Long, val size: Long)

    private fun dir(ctx: Context, uri: String) = File(ctx.filesDir, "versions/" + Integer.toHexString(uri.hashCode()))

    fun list(ctx: Context, uri: String): List<Version> =
        dir(ctx, uri).listFiles { f -> f.name.endsWith(".pdf") }.orEmpty()
            .map { Version(it, it.name.removeSuffix(".pdf").toLongOrNull() ?: it.lastModified(), it.length()) }
            .sortedByDescending { it.time }

    /** keeps the original as it is right now; never throws (a version is a bonus, not a condition for saving) */
    fun keep(ctx: Context, uri: Uri) = runCatching {
        val d = dir(ctx, uri.toString()).apply { mkdirs() }
        val tmp = File(d, "${System.currentTimeMillis()}.part")
        ctx.contentResolver.openInputStream(uri)!!.use { i -> tmp.outputStream().use { i.copyTo(it) } }
        if (tmp.length() < 8) { tmp.delete(); return@runCatching }
        tmp.renameTo(File(d, tmp.name.removeSuffix(".part") + ".pdf"))
        prune(d, KEEP)
    }

    internal fun prune(d: File, keep: Int) {
        d.listFiles { f -> f.name.endsWith(".pdf") }.orEmpty().sortedByDescending { it.name.removeSuffix(".pdf").toLongOrNull() ?: 0L }
            .drop(keep).forEach { it.delete() }
    }

    fun delete(v: Version) { v.file.delete() }
}
