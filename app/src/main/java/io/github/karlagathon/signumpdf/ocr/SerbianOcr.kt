package io.github.karlagathon.signumpdf.ocr

import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import io.github.karlagathon.signumpdf.io.sha256
import io.github.karlagathon.signumpdf.io.writeDurably
import io.github.karlagathon.signumpdf.pdf.OcrLine
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.ui.App
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal object SerbianOcr {
    private const val digest = "b090f9bb22366d9b4b0cb6baa2136c4f75e992ddba01ecb78240896e359e4072"
    private val worker = Mutex()
    private val directory by lazy {
        val root = File(App.appCtx.filesDir, "ocr/$digest")
        val model = File(root, "tessdata/srp.traineddata")
        fun valid() = model.isFile && model.inputStream().use { input ->
            input.sha256().joinToString("") { "%02x".format(it) } == digest
        }
        if (!valid()) {
            model.parentFile!!.mkdirs()
            model.writeDurably { out -> App.appCtx.assets.open("ocr/srp.traineddata").use { it.copyTo(out) } }
            check(valid())
        }
        root
    }

    suspend fun recognize(image: Bitmap, scale: Float): OcrPage = worker.withLock {
        withContext(Dispatchers.Default) {
            val api = TessBaseAPI()
            try {
                check(api.init(directory.path, "srp", TessBaseAPI.OEM_LSTM_ONLY))
                api.setImage(image)
                api.getUTF8Text()
                currentCoroutineContext().ensureActive()
                val iterator = api.resultIterator ?: return@withContext OcrPage(emptyList(), null)
                try {
                    fun read(level: Int): List<OcrLine> = buildList {
                        iterator.begin()
                        do {
                            val text = iterator.getUTF8Text(level)?.trim().orEmpty()
                            if (text.isEmpty()) continue
                            val r = iterator.getBoundingRect(level) ?: continue
                            add(OcrLine(text, RectF2(r.left * scale, r.top * scale, r.right * scale, r.bottom * scale)))
                        } while (iterator.next(level))
                    }
                    OcrPage(read(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE), api.meanConfidence() / 100f,
                        read(TessBaseAPI.PageIteratorLevel.RIL_WORD))
                } finally { iterator.delete() }
            } finally { api.recycle() }
        }
    }
}
