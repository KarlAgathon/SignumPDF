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

    /**
     * Downloads the model through Google AICore, only after the user agreed. [progress] gets 0..100, or -1 while
     * the size is not known yet.
     */
    suspend fun download(ctx: Context, progress: (Int) -> Unit = {}) {
        val c = client(ctx)
        try {
            var total = 0L
            suspendCancellableCoroutine { cont ->
                c.downloadFeature(object : DownloadCallback {
                    override fun onDownloadStarted(bytesToDownload: Long) { total = bytesToDownload; progress(if (total > 0) 0 else -1) }
                    override fun onDownloadProgress(totalBytesDownloaded: Long) {
                        progress(if (total > 0) ((totalBytesDownloaded * 100) / total).toInt().coerceIn(0, 100) else -1)
                    }
                    override fun onDownloadCompleted() { progress(100); if (cont.isActive) cont.resume(Unit) }
                    override fun onDownloadFailed(e: GenAiException) { if (cont.isActive) cont.resumeWith(Result.failure(e)) }
                })
            }
        } finally { c.close() }
    }

    suspend fun summarize(ctx: Context, text: String): String {
        val c = client(ctx)
        try {
            val st = withContext(Dispatchers.IO) { c.checkFeatureStatus().get() }
            if (st == FeatureStatus.UNAVAILABLE) error("unsupported")
            // beta.28 (owner 15.12.2026): never a silent download in the middle of a summary; the user is asked first
            if (st != FeatureStatus.AVAILABLE) error("needs download")
            // the model accepts about 4000 tokens: keep the beginning of the document
            val input = text.split(Regex("\\s+")).take(2800).joinToString(" ")
            return withContext(Dispatchers.IO) { c.runInference(SummarizationRequest.builder(input).build()).get().summary }
        } finally { c.close() }
    }
}
