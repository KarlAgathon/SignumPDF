package io.github.karlagathon.signumpdf.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

/**
 * Renders pages of one revision file with the platform PDF renderer (PDFium). Bitmaps are derived data only;
 * the PDF file is the canonical document. Memory is bounded by an LRU cache sized in bytes.
 */
/** [prepared]: the view-only copy when it was made a moment ago while the document was read (it may say that none is needed) */
class PageRenderer(val file: File, prepared: (() -> File?)? = null) : Closeable {
    /**
     * Android's PdfRenderer does not draw annotations or form-field appearances. When the file has any, a
     * view-only copy with their appearance streams painted into the page is rendered instead. The document
     * itself is never changed by this.
     */
    private val viewFile: File? = if (prepared != null) prepared() else runCatching { PdfTools.displayCopy(file) }.getOrNull()
    private val pfd = ParcelFileDescriptor.open(viewFile ?: file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(pfd)
    private val lock = Mutex()
    private val cacheBytes = (Runtime.getRuntime().maxMemory() / 6).toInt().coerceIn(16 shl 20, 160 shl 20)
    private val cache = object : LruCache<String, Bitmap>(cacheBytes) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    @Volatile private var closed = false
    val pageCount: Int = renderer.pageCount

    init { synchronized(live) { live.add(java.lang.ref.WeakReference(this)) } }

    /** 1.2.4 item 04: give memory back when Android asks (bitmaps are derived data, re-rendered when needed) */
    fun trim(level: Int) {
        when {
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> cache.evictAll()   // 1.6.1: nothing is kept while the app is not seen, the pages are drawn again in a moment
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> cache.trimToSize(cache.maxSize() / 2)
        }
    }

    companion object {
        private val live = ArrayList<java.lang.ref.WeakReference<PageRenderer>>()
        fun trimAll(level: Int) {
            val now = synchronized(live) { live.removeAll { it.get() == null }; live.mapNotNull { it.get() } }
            now.forEach { if (!it.closed) it.trim(level) }
        }
    }

    fun cached(page: Int, widthPx: Int): Bitmap? = cache.get("$page@$widthPx")

    /**
     * Best already-rendered bitmap of [page] at any resolution (closest to [widthPx]) so a page never shows
     * white while its sharper render is pending (e.g. right after a pinch). Never renders.
     */
    fun cachedClosest(page: Int, widthPx: Int): Bitmap? {
        cache.get("$page@$widthPx")?.let { return it }
        val prefix = "$page@"
        return cache.snapshot().entries
            .filter { it.key.startsWith(prefix) && !it.value.isRecycled }
            .minByOrNull { kotlin.math.abs((it.key.substring(prefix.length).toIntOrNull() ?: 0) - widthPx) }
            ?.value
    }

    suspend fun render(page: Int, widthPx: Int, heightPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        val key = "$page@$widthPx"
        cache.get(key)?.let { return@withContext it }
        lock.withLock {
            if (closed || page !in 0 until pageCount) return@withLock null
            val w = widthPx.coerceIn(16, 4096); val h = heightPx.coerceIn(16, 6144)
            val bmp = try { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) } catch (e: OutOfMemoryError) { cache.evictAll(); return@withLock null }
            bmp.eraseColor(Color.WHITE)
            // 1.6.1: a damaged page stays white, the app and the other pages go on
            if (runCatching { renderer.openPage(page).use { it.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) } }.isFailure) return@withLock bmp
            cache.put(key, bmp)
            bmp
        }
    }

    /** 1.5.7: a part of a page that is [fullW] x [fullH] pixels large, at exactly that size */
    suspend fun renderPart(page: Int, fullW: Int, fullH: Int, x: Int, y: Int, w: Int, h: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (w <= 0 || h <= 0) return@withContext null
        lock.withLock {
            if (closed || page !in 0 until pageCount) return@withLock null
            val bmp = try { Bitmap.createBitmap(w.coerceAtMost(4096), h.coerceAtMost(4096), Bitmap.Config.ARGB_8888) } catch (e: OutOfMemoryError) { cache.evictAll(); return@withLock null }
            bmp.eraseColor(Color.WHITE)
            runCatching { renderer.openPage(page).use { p ->
                val m = android.graphics.Matrix().apply { setScale(fullW.toFloat() / p.width.coerceAtLeast(1), fullH.toFloat() / p.height.coerceAtLeast(1)); postTranslate(-x.toFloat(), -y.toFloat()) }
                p.render(bmp, null, m, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) } }
            bmp
        }
    }

    /** Blocking render for exports / OCR (caller already on a worker thread). */
    fun renderBlocking(page: Int, widthPx: Int, heightPx: Int, print: Boolean = false): Bitmap? = synchronized(this) {
        if (closed) return null
        val bmp = Bitmap.createBitmap(widthPx.coerceIn(16, 5000), heightPx.coerceIn(16, 7000), Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        kotlinx.coroutines.runBlocking {
            lock.withLock {
                renderer.openPage(page).use {
                    it.render(bmp, null, null, if (print) PdfRenderer.Page.RENDER_MODE_FOR_PRINT else PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                }
            }
        }
        bmp
    }

    override fun close() {
        viewFile?.let { f -> kotlin.concurrent.thread { Thread.sleep(500); f.delete() } }
        if (closed) return
        kotlinx.coroutines.runBlocking { lock.withLock { closed = true; cache.evictAll(); runCatching { renderer.close() }; runCatching { pfd.close() } } }
    }
}
