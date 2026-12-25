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
        // 1.7.4: the app ended during work that nobody was waiting for: only that early work is switched off, not the filter
        if (sp.getBoolean("running_early", false)) sp.edit().putBoolean("running_early", false).putBoolean("no_early", true).apply()
        // remembered pages are pictures of documents: nothing of them is kept from an earlier start
        runCatching { done().listFiles()?.forEach { it.delete() } }
        notice = sp.getBoolean("notice", false)
    }

    val blocked: Boolean get() = sp.getBoolean("blocked", false)
    /** 1.7.4: may pages be worked out ahead, while the user still takes pictures */
    val early: Boolean get() = !blocked && !sp.getBoolean("no_early", false)
    /** set on the thread that works ahead */
    val ahead = ThreadLocal<Boolean>()
    private fun done() = File(app.cacheDir, "signumd/done")
    fun previous(): ScanFilter = ScanFilter.restore(sp.getString("previous", null) ?: "WHITEBOARD")
        .takeIf { it != ScanFilter.SIGNUM_D } ?: ScanFilter.WHITEBOARD

    /** the user read the warning and chose it */
    fun enable(before: ScanFilter) {
        val keep = if (before == ScanFilter.SIGNUM_D) previous() else before
        sp.edit().putBoolean("blocked", false).putBoolean("no_early", false).putBoolean("notice", false).putString("previous", keep.name).apply()
        notice = false
    }

    fun seen() { sp.edit().putBoolean("notice", false).apply(); notice = false }

    private fun failed(why: String) {
        sp.edit().putBoolean("running", false).putBoolean("running_early", false).putBoolean("blocked", true).putBoolean("notice", true)
            .putInt("failures", sp.getInt("failures", 0) + 1).commit()
        val back = previous().name
        listOf("DOCUMENT", "BOOK", "WHITEBOARD", "BUSINESS").forEach { if (Prefs.scanStartFilter(it) == ScanFilter.SIGNUM_D.name) Prefs.setScanStartFilter(it, back) }
        notice = true
        Diag2.event("scan", "signum_d_failed", "reason" to why, "failures" to sp.getInt("failures", 0))
    }

    /**
     * the cleaned page, or null when the filter is off or just failed (the caller then uses the previous filter).
     * [page] names the page (photo and outline): the same page is then computed only once
     */
    @Synchronized fun run(source: Bitmap, page: String? = null): Bitmap? {
        if (blocked) return null
        val name = page?.let { java.security.MessageDigest.getInstance("SHA-1").digest(it.toByteArray()).joinToString("") { b -> "%02x".format(b) } }
        val began = android.os.SystemClock.elapsedRealtime()
        val ready = name?.let { File(done().apply { mkdirs() }, "${it}_${source.width}x${source.height}.raw") }
        if (ready != null && ready.length() == source.width * source.height * 4L) runCatching {
            val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            result.copyPixelsFromBuffer(ByteBuffer.wrap(ready.readBytes()))
            ready.setLastModified(System.currentTimeMillis())
            io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("SIGNUMD_REUSED_${android.os.SystemClock.elapsedRealtime() - began}ms")
            return result
        }
        val flag = if (ahead.get() == true) "running_early" else "running"
        val folder = File(app.cacheDir, "signumd").apply { mkdirs() }
        val input = File(folder, "in.raw"); val output = File(folder, "out.raw")
        try {
            val argb = if (source.config == Bitmap.Config.ARGB_8888) source else source.copy(Bitmap.Config.ARGB_8888, false)
            ByteBuffer.allocate(argb.byteCount).also { argb.copyPixelsToBuffer(it); input.writeBytes(it.array()) }
            if (argb !== source) argb.recycle()
            output.delete()
            sp.edit().putBoolean(flag, true).commit()
            val extras = Bundle().apply {
                putString("in", input.path); putString("out", output.path); name?.let { putString("gain", File(done(), "$it.gain").path) }; putInt("w", source.width); putInt("h", source.height)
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
            sp.edit().putBoolean(flag, false).putInt("runs", sp.getInt("runs", 0) + 1)
                .putLong("last_ms", answer.getLong("ms")).putInt("last_peak_mb", answer.getInt("peak_mb")).commit()
            io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("SIGNUMD_load${answer.getLong("load_ms")}_model${answer.getLong("model_ms")}_apply${answer.getLong("apply_ms")}_all${android.os.SystemClock.elapsedRealtime() - began}ms")
            if (ready != null) { output.renameTo(ready); trim() }
            Diag2.event("scan", "signum_d", "ms" to answer.getLong("ms"), "peak_mb" to answer.getInt("peak_mb"), "width" to source.width, "height" to source.height)
            return result
        } catch (e: Throwable) {
            failed(e.javaClass.simpleName)
            return null
        } finally { input.delete(); output.delete() }
    }

    private fun trim() {
        var room = 260L * 1024 * 1024
        done().listFiles()?.sortedByDescending { it.lastModified() }?.forEach { room -= it.length(); if (room < 0) it.delete() }
    }

    /** lines for the diagnostics report; "none yet" instead of invented zeros */
    fun report(): String {
        val runs = sp.getInt("runs", 0)
        return "Signum D: runs $runs, failures ${sp.getInt("failures", 0)}, " +
            if (runs == 0) "no measurement yet" else "last ${sp.getLong("last_ms", -1)} ms, model process peak ${sp.getInt("last_peak_mb", -1)} MB"
    }
}
