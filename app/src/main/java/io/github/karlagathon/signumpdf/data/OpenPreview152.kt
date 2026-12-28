package io.github.karlagathon.signumpdf.data

import android.graphics.Bitmap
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
                    var n = 0
                    val b = Progress183.firstPage(fd) { n = it; if (turn.get() == mine) seen = Seen(it, null) }
                    if (turn.get() == mine) seen = Seen(n, b)
                }
            }
        }
    }
}
