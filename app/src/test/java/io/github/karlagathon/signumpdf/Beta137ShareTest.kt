package io.github.karlagathon.signumpdf

import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.ui.workspace.ShareFormat
import io.github.karlagathon.signumpdf.ui.workspace.SharePrep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** 1.3.7 beta.4 (redesign 1.19): the share sheet's options change the shared file. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class Beta137ShareTest {
    private lateinit var dir: File

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        PDFBoxResourceLoader.init(ctx); PdfEngine.init(ctx)
        dir = File(ctx.cacheDir, "share-test").apply { deleteRecursively(); mkdirs() }
    }

    private fun source(): File = File(dir, "src.pdf").also { f ->
        PDDocument().use { d ->
            repeat(4) { d.addPage(PDPage(PDRectangle.A4)) }
            d.documentInformation.author = "Somebody"
            d.documentInformation.creator = "Some program"
            d.save(f)
        }
    }

    @Test fun pagesAndHiddenInfo() {
        val out = SharePrep.prepare(source(), File(dir, "o1"), "doc", ShareFormat.PDF, listOf(1, 3), null, stripHidden = true)
        assertEquals(1, out.size)
        PDDocument.load(out[0]).use { d ->
            assertEquals(2, d.numberOfPages)
            assertNull(d.documentInformation.author)
            assertNull(d.documentInformation.creator)
        }
    }

    @Test fun keepsInfoWhenNotAsked() {
        val out = SharePrep.prepare(source(), File(dir, "o2"), "doc", ShareFormat.PDF, null, null, stripHidden = false)
        PDDocument.load(out[0]).use { d ->
            assertEquals(4, d.numberOfPages)
            assertEquals("Somebody", d.documentInformation.author)
        }
        assertTrue(out[0].name == "doc.pdf")
    }
}
