package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.karlagathon.signumpdf.data.OpenResult
import io.github.karlagathon.signumpdf.data.Sessions
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 1.2.6 P0 addendum (reader sync): text inserted in the editor and not saved yet must be visible in reading mode.
 * Rendered-content assertions on the very file the reader shows; the editor state (undo / redo, unsaved) stays.
 */
@RunWith(AndroidJUnit4::class)
class ReaderSyncTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val sample = "Čale Ćumi Žale Đev Šlabo"

    private fun threePages(): File {
        PDFBoxResourceLoader.init(ctx)
        val f = File(ctx.cacheDir, "reader-sync-3p.pdf")
        PDDocument().use { d -> repeat(3) { d.addPage(PDPage(PDRectangle.A4)) }; d.save(f) }
        return f
    }

    /** dark pixels inside a box given in page points */
    private fun ink(b: Bitmap, pageW: Float, l: Float, t: Float, r: Float, bt: Float): Int {
        val k = b.width / pageW
        var n = 0
        for (y in (t * k).toInt() until (bt * k).toInt()) for (x in (l * k).toInt() until (r * k).toInt()) {
            val c = b.getPixel(x.coerceIn(0, b.width - 1), y.coerceIn(0, b.height - 1))
            if (((c shr 8) and 255) < 110) n++
        }
        return n
    }

    @Test fun unsavedTextIsVisibleInReadingModeAndEditorStateStays(): Unit = runBlocking {
        val s = (Sessions.openFile(ctx, threePages(), "Reader-Sync.pdf") as OpenResult.Ok).session
        try {
            assertNull("nothing pending → the revision itself is shown", s.readerSnapshot(ctx))
            val pageW = s.geoms[0].width
            s.setOverlays(listOf(Overlay("sync", OverlayKind.TEXT, 0, 220f, 150f, 320f, 40f, text = sample, fontSize = 22f)))
            val undoBefore = s.undoSteps().size
            assertTrue(s.dirty)

            val snap = s.readerSnapshot(ctx)
            assertNotNull(snap)
            val (entry, file) = snap!!
            assertTrue(entry === s.current)
            // rendered content: the inserted line is drawn on page 1 of the reader's file, not on the plain revision
            val shown = PageRenderer(file).use { it.renderBlocking(0, 1000, (1000 * s.geoms[0].height / pageW).toInt()) }!!
            val plain = PageRenderer(s.current.rev).use { it.renderBlocking(0, 1000, (1000 * s.geoms[0].height / pageW).toInt()) }!!
            assertTrue("inserted text visible in reading mode", ink(shown, pageW, 60f, 130f, 380f, 170f) > 150)
            assertEquals("the revision file itself was not changed", 0, ink(plain, pageW, 60f, 130f, 380f, 170f))
            // every character is really in the reader's file
            val text = PDDocument.load(file).use { PDFTextStripper().getText(it) }
            assertTrue("all of \"$sample\" in: $text", text.replace(Regex("\\s+"), " ").contains(sample))
            file.delete()

            // nothing was saved, undo / redo intact
            assertTrue(s.dirty)
            assertEquals(undoBefore, s.undoSteps().size)
            s.undo()
            assertNull("after undo nothing is pending any more", s.readerSnapshot(ctx))
            s.redo()
            val again = s.readerSnapshot(ctx)
            assertNotNull(again)
            assertTrue(again!!.first === s.current)
            again.second.delete()
        } finally { Sessions.close(s.id) }
    }
}
