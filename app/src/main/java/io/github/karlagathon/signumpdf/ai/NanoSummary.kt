package io.github.karlagathon.signumpdf.ai

import android.content.Context
import com.google.mlkit.genai.common.DownloadCallback
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.summarization.Summarization
import com.google.mlkit.genai.summarization.SummarizationRequest
import com.google.mlkit.genai.summarization.SummarizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * B: on-device Gemini Nano through ML Kit GenAI (AICore). Only on supported phones, English input only.
 * Nothing leaves the phone; the model itself is downloaded once by the system (Google AICore).
 */
object NanoSummary {
    sealed interface Status { data object Ready : Status; data object Download : Status; data object Unsupported : Status }

    private fun client(ctx: Context) = Summarization.getClient(
        SummarizerOptions.builder(ctx)
            .setInputType(SummarizerOptions.InputType.ARTICLE)
            .setOutputType(SummarizerOptions.OutputType.THREE_BULLETS)
            .setLanguage(SummarizerOptions.Language.ENGLISH)
            .build()
    )

    suspend fun status(ctx: Context): Status = withContext(Dispatchers.IO) {
        runCatching {
            val c = client(ctx)
            try {
                when (c.checkFeatureStatus().get()) {
                    FeatureStatus.AVAILABLE -> Status.Ready
                    FeatureStatus.DOWNLOADABLE, FeatureStatus.DOWNLOADING -> Status.Download
                    else -> Status.Unsupported
                }
            } finally { c.close() }
        }.getOrDefault(Status.Unsupported)
    }

    suspend fun summarize(ctx: Context, text: String): String {
        val c = client(ctx)
        try {
            val st = withContext(Dispatchers.IO) { c.checkFeatureStatus().get() }
            if (st == FeatureStatus.UNAVAILABLE) error("unsupported")
            if (st != FeatureStatus.AVAILABLE) suspendCancellableCoroutine { cont ->
                c.downloadFeature(object : DownloadCallback {
                    override fun onDownloadStarted(bytesToDownload: Long) {}
                    override fun onDownloadProgress(totalBytesDownloaded: Long) {}
                    override fun onDownloadCompleted() { if (cont.isActive) cont.resume(Unit) }
                    override fun onDownloadFailed(e: GenAiException) { if (cont.isActive) cont.resumeWith(Result.failure(e)) }
                })
            }
            // the model accepts about 4000 tokens: keep the beginning of the document
            val input = text.split(Regex("\\s+")).take(2800).joinToString(" ")
            return withContext(Dispatchers.IO) { c.runInference(SummarizationRequest.builder(input).build()).get().summary }
        } finally { c.close() }
    }
}
