package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import io.github.karlagathon.signumpdf.pdf.ImageExport
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

/** 1.3.7 beta.8 (redesign 1.17): pictures are listed once and only the chosen ones are written as PNG. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class Beta137ImageExportTest {
    private lateinit var ctx: android.content.Context

    @Before fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        PDFBoxResourceLoader.init(ctx); PdfEngine.init(ctx)
    }

    @Test fun listAndExportChosen() {
        val f = File(ctx.cacheDir, "imgs.pdf")
        PDDocument().use { d ->
            repeat(2) { n ->
                val page = PDPage(PDRectangle.A4); d.addPage(page)
                val bmp = Bitmap.createBitmap(40 + n * 10, 30, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF336699.toInt()) }
                val img = LosslessFactory.createFromImage(d, bmp)
                PDPageContentStream(d, page).use { it.drawImage(img, 50f, 50f, 100f, 80f) }
            }
            d.save(f)
        }
        val found = ImageExport.list(f)
        assertEquals(2, found.size)
        assertEquals(listOf(0, 1), found.map { it.page })
        val names = mutableListOf<String>()
        val n = ImageExport.exportPng(f, setOf(1)) { name -> names += name; ByteArrayOutputStream() }
        assertEquals(1, n)
        assertEquals(listOf("page2_image2.png"), names)
    }
}
