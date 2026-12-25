package io.github.karlagathon.signumpdf

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import io.github.karlagathon.signumpdf.data.Prefs
import java.io.File

class SignumApp : Application() {
    override fun attachBaseContext(base: android.content.Context) { super.attachBaseContext(io.github.karlagathon.signumpdf.data.AppLang.wrap(base)) }

    override fun onCreate() {
        super.onCreate()
        // 1.7.3: the model process of Signum D starts nothing of the app (no settings, no trash, no cache cleaning)
        val process = if (android.os.Build.VERSION.SDK_INT >= 28) getProcessName() else runCatching { File("/proc/self/cmdline").readText().trimEnd('\u0000') }.getOrDefault("")
        if (process.endsWith(":signumd")) return
        PDFBoxResourceLoader.init(applicationContext)
        Prefs.init(this)
        io.github.karlagathon.signumpdf.diagnostics.Diagnostics.init(this)
        io.github.karlagathon.signumpdf.diagnostics.Diag2.init(this)
        io.github.karlagathon.signumpdf.scan.SignumD.init(this)
        // 1.2.10: a crash leaves its type and code position for the next diagnostics report
        io.github.karlagathon.signumpdf.diagnostics.CrashRecorder.init(this)
        io.github.karlagathon.signumpdf.ui.lock.AppLock.init(this)
        // fresh process (cold start, also after Android ended the app in the background): locked if a lock is set
        io.github.karlagathon.signumpdf.ui.App.locked = io.github.karlagathon.signumpdf.ui.lock.AppLock.enabled
        io.github.karlagathon.signumpdf.pdf.PdfTools.author = Prefs.profileName
        io.github.karlagathon.signumpdf.ui.App.appCtx = applicationContext
        io.github.karlagathon.signumpdf.pdf.PdfEngine.init(this)
        io.github.karlagathon.signumpdf.sign.SignatureVault.init(this)
        runCatching { io.github.karlagathon.signumpdf.data.MyData.init(this) }
        runCatching { io.github.karlagathon.signumpdf.sign.CertStore.init(this) }
        // 1.3.8: the trash empties files older than 30 days by itself (checked at every start, off the main thread)
        Thread { runCatching { io.github.karlagathon.signumpdf.data.Trash.init(this); io.github.karlagathon.signumpdf.data.Trash.sealOld() } }.start()
        // 1.5.2: unsaved work left from the last run is encrypted
        runCatching { io.github.karlagathon.signumpdf.data.Sessions.sealLeftovers(this) }
        // Leftover share/print/export temp files from an earlier run are never needed again.
        listOf("share", "print", "export", "camera", "tmp").forEach { File(cacheDir, it).deleteRecursively() }
    }

    /** 1.2.4 item 04: page bitmaps and decrypted signature previews are caches – released when memory is short */
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        io.github.karlagathon.signumpdf.pdf.PageRenderer.trimAll(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) { io.github.karlagathon.signumpdf.sign.SignatureVault.clearCache(); less158() }
    }

    /**
     * 1.5.8: Android ended the app in the background again and again because it held too much memory. Small pictures and the models of
     * the scanner are given back (they load again by themselves); never while the scanner is open.
     */
    private fun less158() {
        io.github.karlagathon.signumpdf.ui.home.favCache.evictAll()
        io.github.karlagathon.signumpdf.ui.workspace.OverlayRender.forget()
        io.github.karlagathon.signumpdf.ui.home.DeviceFiles.forget158()
        if (io.github.karlagathon.signumpdf.ui.App.stack.any { it == io.github.karlagathon.signumpdf.ui.Screen.Scan }) return
        Thread({ runCatching { io.github.karlagathon.signumpdf.scan.DocAlignerModel.release(); io.github.karlagathon.signumpdf.scan.Atlas146.Lean.release(); io.github.karlagathon.signumpdf.scan.Atlas146.Sa24.release() } }, "less158").start()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        less158()
        io.github.karlagathon.signumpdf.pdf.PageRenderer.trimAll(android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
        io.github.karlagathon.signumpdf.sign.SignatureVault.clearCache()
    }
}
