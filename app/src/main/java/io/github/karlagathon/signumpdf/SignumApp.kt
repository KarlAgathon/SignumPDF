package io.github.karlagathon.signumpdf

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import io.github.karlagathon.signumpdf.data.Prefs
import java.io.File

class SignumApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        Prefs.init(this)
        io.github.karlagathon.signumpdf.pdf.PdfTools.author = Prefs.profileName
        io.github.karlagathon.signumpdf.ui.App.appCtx = applicationContext
        io.github.karlagathon.signumpdf.pdf.PdfEngine.init(this)
        io.github.karlagathon.signumpdf.sign.SignatureVault.init(this)
        runCatching { io.github.karlagathon.signumpdf.data.MyData.init(this) }
        runCatching { io.github.karlagathon.signumpdf.sign.CertStore.init(this) }
        // Leftover share/print/export temp files from an earlier run are never needed again.
        listOf("share", "print", "export", "camera", "tmp").forEach { File(cacheDir, it).deleteRecursively() }
    }
}
