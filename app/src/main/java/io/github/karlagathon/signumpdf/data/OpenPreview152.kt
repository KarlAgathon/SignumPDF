package io.github.karlagathon.signumpdf.data

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * 1.5.2 (mockup "Otvaranje"): while a document opens, the waiting card shows its real page count and first page as soon
 * as Android's own renderer can read the copied file — beside the normal opening, which does not wait for it. A
 * protected or unreadable file simply shows neither.
 */
internal object OpenPreview152 {
    data class Seen(val pages: Int, val first: Bitmap?)
    var seen by mutableStateOf<Seen?>(null); private set
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val turn = java.util.concurrent.atomic.AtomicInteger()

    fun reset() { turn.incrementAndGet(); seen = null }

    fun look(file: File) {
        val mine = turn.incrementAndGet()
        seen = null
        scope.launch {
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    PdfRenderer(fd).use { r ->
                        if (turn.get() == mine) seen = Seen(r.pageCount, null)
                        r.openPage(0).use { p ->
                            val w = 220; val h = (w * p.height / p.width.coerceAtLeast(1)).coerceIn(60, 440)
                            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            b.eraseColor(android.graphics.Color.WHITE)
                            p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            if (turn.get() == mine) seen = Seen(r.pageCount, b)
                        }
                    }
                }
            }
        }
    }
}
