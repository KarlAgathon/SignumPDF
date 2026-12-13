package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.contentstream.PDFStreamEngine
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import io.github.karlagathon.signumpdf.scan.IdCardLayout
import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.ui.scan.ScanKind
import io.github.karlagathon.signumpdf.ui.scan.ScanPage
import io.github.karlagathon.signumpdf.ui.scan.scanLayout
import io.github.karlagathon.signumpdf.ui.scan.writeScanPdf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

/** 1.3.7 beta, Master 26 item 02: ID card front and back as independent full-resolution images on A4. Synthetic cards. */
@RunWith(AndroidJUnit4::class)
class Beta137ScannerTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext

    private fun card(name: String, w: Int, h: Int, ink: Int): File {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.drawColor(Color.rgb(236, 226, 228))
        val p = Paint().apply { color = ink; textSize = h / 14f; isAntiAlias = true }
        for (i in 0 until 8) c.drawText("SPECIMEN 0123 ABCDEFG", w * 0.35f, h * (0.2f + i * 0.09f), p)
        c.drawRect(w * 0.05f, h * 0.3f, w * 0.28f, h * 0.85f, Paint().apply { color = Color.DKGRAY })
        val f = File(ctx.cacheDir, name)
        f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        b.recycle()
        return f
    }

    private class Placed(val w: Int, val h: Int, val x: Float, val y: Float, val dw: Float, val dh: Float)

    private fun placedImages(pdf: File): List<Placed> {
        PDFBoxResourceLoader.init(ctx)
        PDDocument.load(pdf).use { d ->
            assertEquals(1, d.numberOfPages)
            val page = d.getPage(0)
            assertEquals(595f, page.mediaBox.width, 1.5f); assertEquals(842f, page.mediaBox.height, 1.5f)
            val out = ArrayList<Placed>()
            object : PDFStreamEngine() {
                init {
                    addOperator(com.tom_roush.pdfbox.contentstream.operator.state.Concatenate())
                    addOperator(com.tom_roush.pdfbox.contentstream.operator.state.Save())
                    addOperator(com.tom_roush.pdfbox.contentstream.operator.state.Restore())
                    addOperator(com.tom_roush.pdfbox.contentstream.operator.state.SetMatrix())
                }
                override fun processOperator(operator: Operator, operands: List<COSBase>) {
                    if (operator.name == "Do") {
                        val x = resources.getXObject(operands[0] as COSName)
                        if (x is PDImageXObject) {
                            val m = graphicsState.currentTransformationMatrix
                            out += Placed(x.width, x.height, m.translateX, m.translateY, m.scalingFactorX, m.scalingFactorY)
                        }
                    } else super.processOperator(operator, operands)
                }
            }.processPage(page)
            return out
        }
    }

    @Test fun idCardSidesStayFullResolutionOnA4() {
        val front = card("beta137-front.jpg", 3000, 1892, Color.rgb(30, 30, 90))
        val back = card("beta137-back.jpg", 2900, 1830, Color.rgb(60, 30, 30))
        for (scale in IdCardLayout.scales) {
            val page = ScanPage(front, filter = ScanFilter.ORIGINAL, back = back, kind = ScanKind.CARD, cardScale = scale)
            val pdf = File(ctx.cacheDir, "beta137-id-$scale.pdf")
            writeScanPdf(listOf(page), pdf, scanLayout())
            val images = placedImages(pdf)
            assertEquals("two independent images at $scale %", 2, images.size)
            assertEquals(3000, images[0].w); assertEquals(1892, images[0].h)
            assertEquals(2900, images[1].w); assertEquals(1830, images[1].h)
            val mm = 72f / 25.4f
            val boxes = IdCardLayout.place(listOf(3000f / 1892, 2900f / 1830), scale)
            for ((img, box) in images.zip(boxes)) {
                assertEquals("width at $scale %", box.w * mm, img.dw, 1f)
                assertEquals("left at $scale %", box.x * mm, img.x, 1f)
                assertEquals("top at $scale %", 842f - (box.y + box.h) * mm, img.y, 1.5f)
                assertTrue("centred", abs((img.x + img.dw / 2) - 595f / 2) < 1.5f)
            }
            pdf.delete()
        }
        front.delete(); back.delete()
    }

    @Test fun singleSideIsCentredOnA4() {
        val front = card("beta137-single.jpg", 2400, 1514, Color.BLACK)
        val pdf = File(ctx.cacheDir, "beta137-single.pdf")
        writeScanPdf(listOf(ScanPage(front, filter = ScanFilter.ORIGINAL, kind = ScanKind.CARD)), pdf, scanLayout())
        val images = placedImages(pdf)
        assertEquals(1, images.size)
        assertEquals(2400, images[0].w)
        val centreY = images[0].y + images[0].dh / 2
        assertTrue("vertically centred", abs(centreY - 842f / 2) < 2f)
        pdf.delete(); front.delete()
    }
}
