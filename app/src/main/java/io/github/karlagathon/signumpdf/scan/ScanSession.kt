package io.github.karlagathon.signumpdf.scan

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The pages of a scan in progress, kept in the app's private storage (not visible to other apps, not a PDF):
 * an interrupted scan (call, battery, app closed by Android) can be continued and accepted pages are never lost.
 * Removed when the PDF is created or the user discards the scan.
 */
object ScanSession {
    data class Page(
        val file: String,
        val rotation: Int = 0,
        val crop: FloatArray = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f),
        val filter: String = ScanFilter.DOCUMENT_BW.name,
        val back: String? = null,
        val backCrop: FloatArray = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f),
        val kind: String = "DOCUMENT",
        val high: Boolean = false,
    )

    fun dir(ctx: Context) = File(ctx.filesDir, "scan_session").apply { mkdirs() }
    private fun index(ctx: Context) = File(dir(ctx), "session.json")

    fun save(ctx: Context, pages: List<Page>) {
        val a = JSONArray()
        pages.forEach { p ->
            a.put(JSONObject().put("f", p.file).put("r", p.rotation).put("c", JSONArray(p.crop.toList())).put("fl", p.filter)
                .put("b", p.back ?: "").put("bc", JSONArray(p.backCrop.toList())).put("k", p.kind).put("h", p.high))
        }
        val tmp = File(dir(ctx), "session.tmp")
        tmp.writeText(JSONObject().put("v", 1).put("pages", a).toString())
        tmp.renameTo(index(ctx))   // atomic replace: a crash while saving keeps the previous list
    }

    fun load(ctx: Context): List<Page> = runCatching {
        val a = JSONObject(index(ctx).readText()).getJSONArray("pages")
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            fun arr(k: String) = o.getJSONArray(k).let { j -> FloatArray(8) { j.getDouble(it).toFloat() } }
            Page(o.getString("f"), o.getInt("r"), arr("c"), o.getString("fl"), o.getString("b").ifEmpty { null }, arr("bc"), o.getString("k"), o.optBoolean("h"))
        }.filter { File(it.file).exists() }
    }.getOrDefault(emptyList())

    /** keeps only the files still used by [keep] (retaken / removed pages are deleted right away) */
    fun prune(ctx: Context, keep: Collection<String>) {
        dir(ctx).listFiles()?.forEach { f -> if (f.name.endsWith(".jpg") && f.absolutePath !in keep) f.delete() }
    }

    fun clear(ctx: Context) { dir(ctx).deleteRecursively() }

    fun newFile(ctx: Context, prefix: String = "p") = File(dir(ctx), "${prefix}_${System.nanoTime()}.jpg")
}
