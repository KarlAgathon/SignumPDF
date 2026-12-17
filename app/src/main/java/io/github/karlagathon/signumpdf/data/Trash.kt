package io.github.karlagathon.signumpdf.data

import android.content.Context
import android.media.MediaScannerConnection
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 1.3.8 (owner + user feedback 15.12.2026): "Obriši" never destroys a PDF at once. The file moves into Signum's trash
 * (app storage, never shared), can be restored to where it was for 30 days, and is then removed for good by itself —
 * like Gmail or the Gallery. Only files Signum can really reach (a path on the device) go to the trash; a document
 * another app only lent to Signum is never touched, at most its Recents entry is removed.
 */
object Trash {
    const val KEEP_DAYS = 30
    private const val DAY = 24L * 60 * 60 * 1000

    data class Item(val id: String, val name: String, val origPath: String, val deletedAt: Long, val size: Long, val file: String) {
        fun daysLeft(now: Long = System.currentTimeMillis()): Int =
            (KEEP_DAYS - ((now - deletedAt) / DAY).toInt()).coerceAtLeast(0)
    }

    private var dirs: List<File> = emptyList()
    private var index: File? = null
    private var ctx: Context? = null

    /** the trash lives on the same storage as the documents when possible (a move, not a copy), else in app storage */
    fun init(context: Context) {
        ctx = context.applicationContext
        val ext = runCatching { context.getExternalFilesDir("trash") }.getOrNull()
        val int = File(context.filesDir, "trash")
        dirs = listOfNotNull(ext, int).onEach { it.mkdirs() }
        index = File(int, "index.json")
        purge()
    }

    @Synchronized
    fun items(): List<Item> = runCatching {
        val f = index ?: return emptyList()
        if (!f.exists()) return emptyList()
        val arr = JSONArray(f.readText())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Item(o.getString("id"), o.getString("name"), o.getString("orig"), o.getLong("at"), o.optLong("size"), o.getString("file"))
        }.filter { File(it.file).exists() }.sortedByDescending { it.deletedAt }
    }.getOrDefault(emptyList())

    @Synchronized
    private fun store(list: List<Item>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name).put("orig", it.origPath).put("at", it.deletedAt).put("size", it.size).put("file", it.file)) }
        runCatching { index?.writeText(arr.toString()) }
    }

    /** moves a device file into the trash; null when it could not be moved (the file stays where it was) */
    @Synchronized
    fun moveIn(path: String, now: Long = System.currentTimeMillis()): Item? {
        val src = File(path)
        if (!src.isFile) return null
        val id = "${now}_${(path.hashCode().toLong() and 0xffffffffL).toString(16)}"
        for (d in dirs) {
            val dst = File(d, "$id.pdf")
            val ok = runCatching { src.renameTo(dst) }.getOrDefault(false) ||
                runCatching { src.copyTo(dst, overwrite = true).length() == src.length() && src.delete() }.getOrDefault(false)
            if (ok) {
                val item = Item(id, src.name, src.absolutePath, now, dst.length(), dst.absolutePath)
                store(listOf(item) + items().filterNot { it.id == id })
                Prefs.favorites.takeIf { path in it }?.let { Prefs.toggleFavorite(path) }
                // the file itself went to the trash: its favourite goes with it (a history entry is only removed below)
                Prefs.favoriteDocs.filter { it.path == path }.forEach { Prefs.setFavoriteDoc(it, false) }
                Prefs.recents.filter { it.path == path }.forEach { Prefs.removeRecent(it.uri) }
                rescan(path)
                return item
            }
            runCatching { if (dst.exists() && src.exists()) dst.delete() }
        }
        return null
    }

    /** puts the file back where it was (a free name next to it when that place is taken); the new path or null */
    @Synchronized
    fun restore(item: Item): String? {
        val src = File(item.file)
        if (!src.isFile) { store(items().filterNot { it.id == item.id }); return null }
        val orig = File(item.origPath)
        orig.parentFile?.mkdirs()
        var dst = orig
        var n = 1
        while (dst.exists()) { dst = File(orig.parentFile, "${orig.nameWithoutExtension} ($n).${orig.extension.ifEmpty { "pdf" }}"); n++ }
        val ok = runCatching { src.renameTo(dst) }.getOrDefault(false) ||
            runCatching { src.copyTo(dst, overwrite = false).length() == src.length() && src.delete() }.getOrDefault(false)
        if (!ok) return null
        store(items().filterNot { it.id == item.id })
        rescan(dst.absolutePath)
        return dst.absolutePath
    }

    @Synchronized
    fun deleteForever(item: Item) {
        runCatching { File(item.file).delete() }
        store(items().filterNot { it.id == item.id })
    }

    @Synchronized
    fun empty() { items().forEach { runCatching { File(it.file).delete() } }; store(emptyList()) }

    /** removes everything older than [KEEP_DAYS]; also stray files the index lost */
    @Synchronized
    fun purge(now: Long = System.currentTimeMillis()) {
        val all = items()
        val (old, keep) = all.partition { now - it.deletedAt >= KEEP_DAYS * DAY }
        old.forEach { runCatching { File(it.file).delete() } }
        if (old.isNotEmpty()) store(keep)
        val known = keep.map { File(it.file).absolutePath }.toSet()
        dirs.forEach { d -> d.listFiles()?.filter { it.name.endsWith(".pdf") && it.absolutePath !in known && now - it.lastModified() > DAY }?.forEach { it.delete() } }
    }

    private fun rescan(path: String) { ctx?.let { MediaScannerConnection.scanFile(it, arrayOf(path), null, null) } }
}
