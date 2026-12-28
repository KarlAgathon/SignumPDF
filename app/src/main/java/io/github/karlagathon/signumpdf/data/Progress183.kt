package io.github.karlagathon.signumpdf.data

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asContextElement
import kotlinx.coroutines.launch
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream

enum class Kind183 { OPEN, SAVE }

/**
 * 1.8.3 (approved 28.12.2026): how far opening or saving a document really is. Only what is done counts: bytes that were copied, pages that were
 * written, steps that are over. Nothing runs ahead by a clock, and it never goes back. The work itself knows nothing of the screen: it finds the
 * progress of its own job ([here]); without one nothing happens.
 */
class Progress183(val kind: Kind183) {
    var part by mutableFloatStateOf(0f); private set
    /** the waiting picture was really on the screen (a short wait shows nothing) */
    @Volatile var shown = false
    /** the document is open / the file is written and checked */
    @Volatile var good = kind == Kind183.SAVE
    var done by mutableStateOf(false); private set
    var first by mutableStateOf<Bitmap?>(null); private set
    @Volatile private var low = 0f
    @Volatile private var high = 1f
    @Volatile private var inside = 0f

    /** [v] of the part that is worked on now ([window]) is done */
    @Synchronized fun reach(v: Float) {
        inside = maxOf(inside, v.coerceIn(0f, 1f))
        val now = low + (high - low) * inside
        // a new picture only when something can be seen of it
        if (now > part + .004f || (now >= 1f && part < 1f)) part = now
    }
    @Synchronized fun window(from: Float, to: Float) { low = from.coerceIn(0f, 1f); high = to.coerceIn(low, 1f); inside = 0f }
    fun finish() { part = 1f; done = true }

    /** counts bytes from where the work stands now up to [to] */
    inner class Meter(private val total: Long, private val to: Float) {
        private val from = inside
        private var bytes = 0L
        fun add(n: Int) { if (n > 0 && total > 0) { bytes += n; reach(from + (to - from).coerceAtLeast(0f) * (bytes.toFloat() / total).coerceAtMost(1f)) } }
    }

    companion object {
        private val job = ThreadLocal<Progress183?>()
        val here: Progress183? get() = job.get()
        internal fun element(p: Progress183) = job.asContextElement(p)
        fun at(v: Float) { here?.reach(v) }
        fun window(from: Float, to: Float) { here?.window(from, to) }
        fun meter(total: Long, to: Float): Progress183.Meter? = if (total > 0) here?.Meter(total, to) else null

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        /** the first page of what is being written. Only for a file of some size: a small one is saved before anybody could see it. Never a reason to fail */
        fun picture(file: File) {
            val p = here ?: return
            if (p.kind != Kind183.SAVE || p.first != null || (!p.shown && file.length() < 1_500_000L)) return
            // opened at once: the file may be gone a moment later
            val fd = runCatching { ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY) }.getOrNull() ?: return
            scope.launch { val b = runCatching { firstPage(fd) }.getOrNull(); runCatching { fd.close() }; if (b != null) p.first = b }
        }
        /** a protected or damaged file has no picture; the caller shows an empty sheet */
        fun firstPage(fd: ParcelFileDescriptor, pages: (Int) -> Unit = {}): Bitmap? = PdfRenderer(fd).use { r ->
            pages(r.pageCount)
            r.openPage(0).use { p ->
                val w = 440; val h = (w.toLong() * p.height / p.width.coerceAtLeast(1)).toInt().coerceIn(120, 880)
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { it.eraseColor(android.graphics.Color.WHITE); p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }
            }
        }
    }
}

/** the same stream; what is read from it is counted. Without a [meter] it is the stream itself */
internal fun InputStream.metered(meter: Progress183.Meter?): InputStream = if (meter == null) this else object : FilterInputStream(this) {
    override fun read(): Int = super.read().also { if (it >= 0) meter.add(1) }
    override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { meter.add(it) }
}
