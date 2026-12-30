package io.github.karlagathon.signumpdf.scan

import io.github.karlagathon.signumpdf.io.replaceDurably
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The pages of a scan in progress, kept in the app's private storage (not visible to other apps, not a PDF):
 * an interrupted scan (call, battery, app closed by Android) can be continued and accepted pages are never lost.
 * Removed when the PDF is created or the user discards the scan.
 */
enum class ScannerProvider { GOOGLE, SIGNUM }

internal enum class ScannerSelection(val preferred: ScannerProvider? = null) {
    SMART, SIGNUM(ScannerProvider.SIGNUM), GOOGLE(ScannerProvider.GOOGLE)
}

object ScanSession {
    data class Snapshot(val pages: List<Page>, val provider: ScannerProvider?, val needsReview: Boolean = false)
    data class Page(
        val file: String,
        val rotation: Int = 0,
        val crop: FloatArray = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f),
        val filter: String = ScanFilter.DOCUMENT_BW.name,
        val back: String? = null,
        val backCrop: FloatArray = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f),
        val kind: String = "DOCUMENT",
        val high: Boolean = false,
        val recipe: Int = 0,
        /** basic adjustment after the filter, -100..100, 0 = neutral (1.2.2) */
        val brightness: Int = 0,
        val contrast: Int = 0,
        /** 1.2.4: strength of the look 0..100 (100 = full) */
        val strength: Int = 100,
        val cardScale: Int = 100,
        val backEdits: ScanSideEdits? = null,
        /** 1.4.9: a saved signature placed on the page, "id|x|y|w" (fractions of the finished page) */
        val sign: String? = null,
        /** 1.7.4: the bent page is laid flat (UVDoc) */
        val flat: Boolean = false,
        /** 1.8.6: the edge of the front / the back was set by hand */
        val own: Boolean = false,
        val backOwn: Boolean = false,
    )

    fun dir(ctx: Context) = File(ctx.filesDir, "scan_session").apply { mkdirs() }
    private fun index(ctx: Context) = File(dir(ctx), "session.json")

    private fun backup(ctx: Context) = File(dir(ctx), "previous.json")

    @Synchronized fun save(ctx: Context, pages: List<Page>, provider: ScannerProvider? = ScannerProvider.GOOGLE) {
        val records = JSONArray()
        pages.forEach { p ->
            require(validFile(ctx, p.file) && (p.back == null || validFile(ctx, p.back)))
            require(CropGeometry.valid(p.crop) && CropGeometry.valid(p.backCrop) && p.rotation in setOf(0,90,180,270))
            records.put(JSONObject().put("f", p.file).put("r", p.rotation).put("c", JSONArray(p.crop.toList()))
                .put("fl", p.filter).put("b", p.back.orEmpty()).put("bc", JSONArray(p.backCrop.toList()))
                .put("k", p.kind).put("h", p.high).put("recipe", p.recipe)
                .put("br", p.brightness).put("ct", p.contrast).put("st", p.strength)
                .put("cardScale", IdCardLayout.scale(p.cardScale))
                .put("sg", p.sign.orEmpty())
                .put("fx", p.flat).put("ow", p.own).put("bo", p.backOwn)
                .put("rear", p.backEdits?.let {
                    JSONObject().put("r", it.rotation).put("fl", it.filter).put("recipe", it.recipe)
                        .put("br", it.brightness).put("ct", it.contrast).put("st", it.strength)
                }))
        }
        val data = JSONObject().put("v", 2).put("provider", provider?.name.orEmpty()).put("pages", records)
        val current = index(ctx)
        if (current.isFile && runCatching { readIndex(ctx, current) }.getOrNull()?.needsReview == false) {
            backup(ctx).replaceDurably(current.readBytes())
        }
        current.replaceDurably(data.toString().toByteArray())
    }

    private fun validFile(ctx: Context, path: String): Boolean {
        val file = File(path).canonicalFile
        return file.parentFile == dir(ctx).canonicalFile && file.isFile && file.length() > 0
    }

    private fun readIndex(ctx: Context, file: File): Snapshot {
        val data = JSONObject(file.readText())
        val version = data.getInt("v")
        require(version in 1..2)
        val records = data.getJSONArray("pages")
        val provider = if (version == 1) ScannerProvider.GOOGLE else data.getString("provider")
            .takeIf { it.isNotBlank() }?.let(ScannerProvider::valueOf)
        val pages = List(records.length()) { i ->
            val o = records.getJSONObject(i)
            fun quad(key: String) = o.getJSONArray(key).let { array ->
                require(array.length() == 8)
                FloatArray(8) { array.getDouble(it).toFloat() }.also { require(CropGeometry.valid(it)) }
            }
            val recipe = o.optInt("recipe")
            require(recipe in 0..1)
            Page(o.getString("f"), o.getInt("r"), quad("c"), o.getString("fl"),
                o.getString("b").ifEmpty { null }, quad("bc"), o.getString("k"), o.optBoolean("h"), recipe,
                brightness = o.optInt("br").coerceIn(-100, 100), contrast = o.optInt("ct").coerceIn(-100, 100),
                strength = o.optInt("st", 100).coerceIn(0, 100),
                cardScale = IdCardLayout.scale(o.optInt("cardScale", 100)),
                sign = o.optString("sg").takeIf { it.isNotBlank() },
                flat = o.optBoolean("fx"), own = o.optBoolean("ow"), backOwn = o.optBoolean("bo"),
                backEdits = o.optJSONObject("rear")?.let {
                    ScanSideEdits(it.optInt("r").takeIf { rotation -> rotation in setOf(0, 90, 180, 270) } ?: 0,
                        it.optString("fl", ScanFilter.AUTO.name), it.optInt("recipe").coerceIn(0, 1),
                        it.optInt("br").coerceIn(-100, 100), it.optInt("ct").coerceIn(-100, 100), it.optInt("st", 100).coerceIn(0, 100))
                })
        }
        val valid = pages.filter { validFile(ctx, it.file) && (it.back == null || validFile(ctx, it.back)) }
        return Snapshot(valid, provider, valid.size != pages.size)
    }

    @Synchronized fun restore(ctx: Context): Snapshot {
        val current = index(ctx)
        val files = dir(ctx).listFiles().orEmpty().filter { it.extension == "jpg" && it.length() > 0 }
        val primary = runCatching { readIndex(ctx, current) }.getOrNull()
        val older = runCatching { readIndex(ctx, backup(ctx)) }.getOrNull()
        if (primary != null && !primary.needsReview) {
            val owned = (primary.pages + older?.pages.orEmpty()).flatMap { listOfNotNull(it.file,it.back) }.toSet()
            val orphaned = files.filter { file ->
                if (file.absolutePath in owned || file.length() < 4) return@filter false
                val jpeg = file.inputStream().buffered().use { it.read() == 0xff && it.read() == 0xd8 }
                if (!jpeg) return@filter false
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(file.path, bounds)
                bounds.outWidth > 0 && bounds.outHeight > 0
            }.sortedBy { it.lastModified() }
            if (orphaned.isEmpty()) return primary
            return Snapshot(primary.pages + orphaned.map { Page(it.absolutePath, recipe = if (it.name.startsWith("internal_")) 1 else 0) },
                primary.provider, needsReview = true)
        }
        val known = (primary?.pages ?: older?.pages).orEmpty()
        val referenced = known.flatMap { listOfNotNull(it.file, it.back) }.toSet()
        val remainder = files.filterNot { it.absolutePath in referenced }.sortedBy { it.lastModified() }
        return Snapshot(known + remainder.map { Page(it.absolutePath) }, primary?.provider ?: older?.provider,
            current.exists() || backup(ctx).exists() || files.isNotEmpty())
    }

    fun load(ctx: Context): List<Page> = restore(ctx).pages

    @Synchronized fun prune(ctx: Context, keep: Collection<String>) {
        val primary = runCatching { readIndex(ctx, index(ctx)) }.getOrNull() ?: return
        if (primary.needsReview) return
        val older = if (backup(ctx).exists()) runCatching { readIndex(ctx, backup(ctx)) }.getOrNull() ?: return else null
        val retained = keep + listOfNotNull(primary, older).flatMap { state ->
            state.pages.flatMap { listOfNotNull(it.file, it.back) }
        }
        dir(ctx).listFiles().orEmpty().filter { it.extension == "jpg" && it.absolutePath !in retained }.forEach { it.delete() }
    }

    fun clear(ctx: Context) { dir(ctx).deleteRecursively() }

    fun newFile(ctx: Context, prefix: String = "p") = File(dir(ctx), "${prefix}_${System.nanoTime()}.jpg")
}
