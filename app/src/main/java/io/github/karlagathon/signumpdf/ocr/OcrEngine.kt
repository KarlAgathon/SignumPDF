package io.github.karlagathon.signumpdf.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import io.github.karlagathon.signumpdf.pdf.OcrLine
import io.github.karlagathon.signumpdf.pdf.RectF2
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class OcrPage(val lines: List<OcrLine>, val confidence: Float?, val words: List<OcrLine> = emptyList())

/**
 * Offline OCR with ML Kit's bundled Latin-script model (English, German, Bosnian/Croatian/Serbian Latin with
 * diacritics). Cyrillic and handwriting are not covered by this model. Nothing is uploaded.
 */
object OcrEngine {
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    /** [ptPerPx] converts bitmap pixels to page display points. */
    suspend fun recognize(bmp: Bitmap, ptPerPx: Float): OcrPage =
        if (io.github.karlagathon.signumpdf.data.Prefs.cyrillicOcr) SerbianOcr.recognize(bmp, ptPerPx)
        else recognizeLatin(bmp, ptPerPx)

    internal suspend fun recognizeLatin(bmp: Bitmap, ptPerPx: Float): OcrPage = suspendCancellableCoroutine { cont ->
        recognizer.process(InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener { res ->
                val lines = ArrayList<OcrLine>()
                val confs = ArrayList<Float>()
                val words = ArrayList<OcrLine>()
                for (b in res.textBlocks) for (l in b.lines) {
                    val r = l.boundingBox ?: continue
                    runCatching { l.confidence }.getOrNull()?.let { if (it > 0f) confs += it }
                    lines += OcrLine(l.text, RectF2(r.left * ptPerPx, r.top * ptPerPx, r.right * ptPerPx, r.bottom * ptPerPx))
                    for (word in l.elements) {
                        val box = word.boundingBox ?: continue
                        words += OcrLine(word.text, RectF2(box.left * ptPerPx, box.top * ptPerPx, box.right * ptPerPx, box.bottom * ptPerPx))
                    }
                }
                cont.resume(OcrPage(lines, if (confs.isEmpty()) null else confs.average().toFloat(), words))
            }
            .addOnFailureListener { cont.resumeWithException(it) }
    }
}
