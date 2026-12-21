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
    fun items(): List<Item> = load().orEmpty()

    /** null = the list exists but cannot be read right now: then nothing may be added, replaced or cleaned up */
    private fun load(): List<Item>? = runCatching {
        val f = index ?: return emptyList()
        if (!f.exists()) return emptyList()
        val arr = JSONArray(Sealed.readSmall(f).decodeToString())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Item(o.getString("id"), o.getString("name"), o.getString("orig"), o.getLong("at"), o.optLong("size"), o.getString("file"))
        }.filter { File(it.file).exists() }.sortedByDescending { it.deletedAt }
    }.getOrNull()

    @Synchronized
    private fun store(list: List<Item>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name).put("orig", it.origPath).put("at", it.deletedAt).put("size", it.size).put("file", it.file)) }
        runCatching { index?.let { Sealed.writeSmall(it, arr.toString().toByteArray()) } }
    }

    private fun drop(id: String) { load()?.let { all -> store(all.filterNot { it.id == id }) } }

    /** moves a device file into the trash; null when it could not be moved (the file stays where it was) */
    @Synchronized
    fun moveIn(path: String, now: Long = System.currentTimeMillis()): Item? {
        val src = File(path)
        if (!src.isFile) return null
        val known = load() ?: return null
        val id = "${now}_${(path.hashCode().toLong() and 0xffffffffL).toString(16)}"
        val size = src.length(); val changed = src.lastModified()
        for ((d, sealed) in dirs.map { it to true } + dirs.map { it to false }) {
            // 1.5.2: encrypted first (checked by reading it back before the original goes); the plain move is only the
            // way out when the phone cannot encrypt it (no room, Keystore refuses)
            val dst = File(d, if (sealed) id + Sealed.EXT else "$id.pdf")
            val ok = if (sealed) Sealed.sealFile(src, dst) && src.length() == size && src.lastModified() == changed && run {
                    dst.setLastModified(changed)
                    // the list knows the encrypted file before the original goes, so a crash in between loses nothing
                    store(listOf(Item(id, src.name, src.absolutePath, now, size, dst.absolutePath)) + known.filterNot { it.id == id })
                    val listed = load()?.any { it.id == id } == true
                    (listed && src.delete()).also { if (!it) store(known) }
                }
                else runCatching { src.renameTo(dst) }.getOrDefault(false) ||
                runCatching { src.copyTo(dst, overwrite = true).length() == src.length() && src.delete() }.getOrDefault(false)
            if (ok) {
                val item = Item(id, src.name, src.absolutePath, now, size, dst.absolutePath)
                store(listOf(item) + known.filterNot { it.id == id })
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
        if (!src.isFile) { drop(item.id); return null }
        val orig = File(item.origPath)
        orig.parentFile?.mkdirs()
        var dst = orig
        var n = 1
        while (dst.exists()) { dst = File(orig.parentFile, "${orig.nameWithoutExtension} ($n).${orig.extension.ifEmpty { "pdf" }}"); n++ }
        val ok = if (src.name.endsWith(Sealed.EXT)) runCatching {
                val changed = src.lastModified()
                Sealed.openFile(src, dst); dst.setLastModified(changed); src.delete(); true
            }.getOrDefault(false)
            else runCatching { src.renameTo(dst) }.getOrDefault(false) ||
            runCatching { src.copyTo(dst, overwrite = false).length() == src.length() && src.delete() }.getOrDefault(false)
        if (!ok) return null
        drop(item.id)
        rescan(dst.absolutePath)
        return dst.absolutePath
    }

    @Synchronized
    fun deleteForever(item: Item) {
        runCatching { File(item.file).delete() }
        drop(item.id)
    }

    @Synchronized
    fun empty() { items().forEach { runCatching { File(it.file).delete() } }; store(emptyList()) }

    /** removes everything older than [KEEP_DAYS]; also stray files the index lost */
    @Synchronized
    fun purge(now: Long = System.currentTimeMillis()) {
        val all = load() ?: return
        val (old, keep) = all.partition { now - it.deletedAt >= KEEP_DAYS * DAY }
        old.forEach { runCatching { File(it.file).delete() } }
        if (old.isNotEmpty()) store(keep)
        val known = keep.map { File(it.file).absolutePath }.toSet()
        dirs.forEach { d -> d.listFiles()?.filter { (it.name.endsWith(".pdf") || it.name.endsWith(Sealed.EXT)) && it.absolutePath !in known && now - it.lastModified() > DAY }?.forEach { it.delete() } }
    }

    /** 1.5.2: what older versions put into the trash unencrypted is encrypted once, one file at a time */
    fun sealOld() {
        items().filterNot { it.file.endsWith(Sealed.EXT) }.forEach { old ->
            synchronized(this) {
                val all = load() ?: return
                val item = all.firstOrNull { it.id == old.id && it.file == old.file } ?: return@synchronized
                val src = File(item.file)
                val dst = File(src.parentFile, item.id + Sealed.EXT)
                if (!Sealed.sealFile(src, dst)) return@synchronized
                dst.setLastModified(src.lastModified())
                store(all.map { if (it.id == item.id) it.copy(file = dst.absolutePath) else it })
                // the plain file goes only when the list really points to the encrypted one
                if (load()?.any { it.id == item.id && it.file == dst.absolutePath } == true) src.delete() else dst.delete()
            }
        }
    }

    private fun rescan(path: String) { ctx?.let { MediaScannerConnection.scanFile(it, arrayOf(path), null, null) } }
}
