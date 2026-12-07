package io.github.karlagathon.signumpdf.sign

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * 1.2.7 — on-device text recognition helps the signature detector: words read confidently as print are masked
 * (a printed name, a card title, an address is never offered as a signature) and "Signature / Potpis /
 * Unterschrift …" labels point to the place of the signature. Offline (bundled ML Kit model); nothing is uploaded.
 * Any failure or timeout simply means no hints — the detector then works on the strokes alone.
 */
object SigHints {
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    suspend fun of(bmp: Bitmap): SigDetect.Hint = withTimeoutOrNull(4000) {
        suspendCancellableCoroutine<SigDetect.Hint> { cont ->
            runCatching {
                recognizer.process(InputImage.fromBitmap(bmp, 0))
                    .addOnSuccessListener { res ->
                        val printed = ArrayList<IntArray>(); val labels = ArrayList<IntArray>()
                        for (block in res.textBlocks) for (line in block.lines) {
                            val lb = line.boundingBox ?: continue
                            if (SigDetect.LABEL.containsMatchIn(line.text)) labels += intArrayOf(lb.left, lb.top, lb.right, lb.bottom)
                            for (el in line.elements) {
                                val b = el.boundingBox ?: continue
                                val conf = runCatching { el.confidence }.getOrDefault(0f)
                                val letters = el.text.count { it.isLetterOrDigit() }
                                // only confident reads of real words/numbers count as print; a signature is rarely read so
                                if (conf >= 0.85f && letters >= 2) printed += intArrayOf(b.left, b.top, b.right, b.bottom)
                            }
                        }
                        if (cont.isActive) cont.resume(SigDetect.Hint(printed, labels))
                    }
                    .addOnFailureListener { if (cont.isActive) cont.resume(SigDetect.Hint()) }
            }.onFailure { if (cont.isActive) cont.resume(SigDetect.Hint()) }
        }
    } ?: SigDetect.Hint()
}
