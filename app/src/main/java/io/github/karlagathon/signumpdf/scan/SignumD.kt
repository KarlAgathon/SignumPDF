package io.github.karlagathon.signumpdf.scan

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.diagnostics.Diag2
import java.io.File
import java.nio.ByteBuffer

/**
 * 1.7.3 test: the app's side of Signum D and its safety catch. Before every run a mark is written to disk; if the model process dies,
 * answers with an error, or the whole app is gone before the mark is cleared, the filter switches itself off: the kinds that started
 * with it go back to the filter they had, and the user is told. It can be switched on again by choosing it (with the warning).
 */
object SignumD {
    private lateinit var sp: SharedPreferences
    private lateinit var app: Context
    /** set when the user has to be told; the screens watch it */
    var notice by mutableStateOf(false)
        private set
    /** device test only */
    @Volatile var dieNextRun = false
    /** device test only: the debug app carries no models, the test hands one over as a file */
    @Volatile var testModel: String? = null

    fun init(context: Context) {
        app = context.applicationContext
        sp = app.getSharedPreferences("signumd", Context.MODE_PRIVATE)
        if (sp.getBoolean("running", false)) failed("app_ended")
        notice = sp.getBoolean("notice", false)
    }

    val blocked: Boolean get() = sp.getBoolean("blocked", false)
    fun previous(): ScanFilter = ScanFilter.restore(sp.getString("previous", null) ?: "WHITEBOARD")
        .takeIf { it != ScanFilter.SIGNUM_D } ?: ScanFilter.WHITEBOARD

    /** the user read the warning and chose it */
    fun enable(before: ScanFilter) {
        val keep = if (before == ScanFilter.SIGNUM_D) previous() else before
        sp.edit().putBoolean("blocked", false).putBoolean("notice", false).putString("previous", keep.name).apply()
        notice = false
    }

    fun seen() { sp.edit().putBoolean("notice", false).apply(); notice = false }

    private fun failed(why: String) {
        sp.edit().putBoolean("running", false).putBoolean("blocked", true).putBoolean("notice", true)
            .putInt("failures", sp.getInt("failures", 0) + 1).commit()
        val back = previous().name
        listOf("DOCUMENT", "BOOK", "WHITEBOARD", "BUSINESS").forEach { if (Prefs.scanStartFilter(it) == ScanFilter.SIGNUM_D.name) Prefs.setScanStartFilter(it, back) }
        notice = true
        Diag2.event("scan", "signum_d_failed", "reason" to why, "failures" to sp.getInt("failures", 0))
    }

    /** the cleaned page, or null when the filter is off or just failed (the caller then uses the previous filter) */
    @Synchronized fun run(source: Bitmap): Bitmap? {
        if (blocked) return null
        val folder = File(app.cacheDir, "signumd").apply { mkdirs() }
        val input = File(folder, "in.raw"); val output = File(folder, "out.raw")
        try {
            val argb = if (source.config == Bitmap.Config.ARGB_8888) source else source.copy(Bitmap.Config.ARGB_8888, false)
            ByteBuffer.allocate(argb.byteCount).also { argb.copyPixelsToBuffer(it); input.writeBytes(it.array()) }
            if (argb !== source) argb.recycle()
            output.delete()
            sp.edit().putBoolean("running", true).commit()
            val extras = Bundle().apply {
                putString("in", input.path); putString("out", output.path); putInt("w", source.width); putInt("h", source.height)
                testModel?.let { putString("model", it) }
                if (dieNextRun) { dieNextRun = false; putBoolean("die", true) }
            }
            // "unstable": the app is NOT taken down with the model process
            val client = app.contentResolver.acquireUnstableContentProviderClient(Uri.parse("content://${app.packageName}.signumd"))
                ?: throw IllegalStateException("no provider")
            val answer = try { client.call("run", null, extras) } finally { client.close() }
            check(answer != null && answer.getBoolean("ok")) { answer?.getString("error") ?: "no answer" }
            val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            result.copyPixelsFromBuffer(ByteBuffer.wrap(output.readBytes()))
            sp.edit().putBoolean("running", false).putInt("runs", sp.getInt("runs", 0) + 1)
                .putLong("last_ms", answer.getLong("ms")).putInt("last_peak_mb", answer.getInt("peak_mb")).commit()
            Diag2.event("scan", "signum_d", "ms" to answer.getLong("ms"), "peak_mb" to answer.getInt("peak_mb"), "width" to source.width, "height" to source.height)
            return result
        } catch (e: Throwable) {
            failed(e.javaClass.simpleName)
            return null
        } finally { input.delete(); output.delete() }
    }

    /** lines for the diagnostics report; "none yet" instead of invented zeros */
    fun report(): String {
        val runs = sp.getInt("runs", 0)
        return "Signum D: runs $runs, failures ${sp.getInt("failures", 0)}, " +
            if (runs == 0) "no measurement yet" else "last ${sp.getLong("last_ms", -1)} ms, model process peak ${sp.getInt("last_peak_mb", -1)} MB"
    }
}
