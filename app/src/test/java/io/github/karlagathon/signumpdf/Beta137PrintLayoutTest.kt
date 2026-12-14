package io.github.karlagathon.signumpdf

import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PrintLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** 1.3.7 beta.3 (redesign 1.20): page choice and 1 / 2 / 4 pages per sheet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class Beta137PrintLayoutTest {
    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        PDFBoxResourceLoader.init(ctx); PdfEngine.init(ctx)
    }

    @Test fun pageChoices() {
        assertEquals(listOf(0, 1, 2, 3, 4), PrintLayout.pages(PrintLayout.Pick.ALL, 5, 0, ""))
        assertEquals(listOf(2), PrintLayout.pages(PrintLayout.Pick.CURRENT, 5, 2, ""))
        assertEquals(listOf(0, 2, 4), PrintLayout.pages(PrintLayout.Pick.ODD, 5, 0, ""))
        assertEquals(listOf(1, 3), PrintLayout.pages(PrintLayout.Pick.EVEN, 5, 0, ""))
        assertEquals(listOf(0, 1, 2, 6, 7), PrintLayout.pages(PrintLayout.Pick.RANGE, 9, 0, "1-3, 7-8"))
        assertNull(PrintLayout.pages(PrintLayout.Pick.RANGE, 9, 0, "4-20"))
        assertEquals(3, PrintLayout.sheets(5, 2))
        assertEquals(2, PrintLayout.sheets(5, 4))
    }

    @Test fun nUpMakesFewerSheets() {
        val dir = createTempDirectory()
        val src = File(dir, "five.pdf")
        PDDocument().use { d -> repeat(5) { d.addPage(PDPage(PDRectangle.A4)) }; d.save(src) }
        for ((per, expected) in listOf(1 to 5, 2 to 3, 4 to 2)) {
            val out = File(dir, "n$per.pdf")
            PrintLayout.nUp(src, out, per)
            PDDocument.load(out).use { d ->
                assertEquals(expected, d.numberOfPages)
                if (per == 2) assertEquals(PDRectangle.A4.height, d.getPage(0).mediaBox.width, .5f)
            }
        }
    }

    private fun createTempDirectory(): File = kotlin.io.path.createTempDirectory("print").toFile()
}
