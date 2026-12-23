package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import io.github.karlagathon.signumpdf.pdf.Graphics
import io.github.karlagathon.signumpdf.pdf.LiftPicture159
import io.github.karlagathon.signumpdf.pdf.MoveOut160
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.RectF2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** 1.6.0 (owner's video 23.12.2026): a picture that is moved or made larger is not cut off by the frame of its old place */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class MovePicture160Test {
    private val ctx get() = RuntimeEnvironment.getApplication()
    @Before fun setUp() { PDFBoxResourceLoader.init(ctx) }

    private fun page(name: String, content: String, rotate: Int = 0): File {
        val f = File(ctx.cacheDir, "$name.pdf")
        PDDocument().use { d ->
            val p = PDPage(PDRectangle(500f, 700f)); d.addPage(p); p.rotation = rotate
            p.resources = PDResources()
            for ((n, c) in listOf("Im0" to 0xFF1030C0.toInt(), "Im1" to 0xFFC01030.toInt()))
                p.resources.put(COSName.getPDFName(n), LosslessFactory.createFromImage(d, Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888).apply { eraseColor(c) }))
            val s = PDStream(d); s.createOutputStream().use { it.write(content.toByteArray()) }; p.setContents(s)
            d.save(f)
        }
        return f
    }

    /** nothing cuts the picture there any more (a picture that is cut cannot be lifted out) */
    private fun whole(f: File, x: Float, y: Float): RectF2? {
        val hit = Graphics.objectAt(f, 0, x, y) ?: return null
        return LiftPicture159.lift(f, File(ctx.cacheDir, "rest.pdf"), hit, File(ctx.cacheDir, "lifted160"))?.let { hit.bounds }
    }
    private fun balanced(f: File) = PDDocument.load(f).use { d ->
        var deep = 0
        for (t in PdfEngine.tokens(d.getPage(0)).list) when ((t as? Operator)?.name) { "q" -> deep++; "Q" -> { deep--; assertTrue("Q without q", deep >= 0) } }
        assertEquals("open q", 0, deep)
    }

    private val alone = "q 100 400 200 100 re W n q 200 0 0 100 100 400 cm /Im0 Do Q Q"
    private fun RectF2.by(x: Float, y: Float) = RectF2(left + x, top + y, right + x, bottom + y)

    @Test fun theFrameGoesAlong() {
        val src = page("alone", alone); val out = File(ctx.cacheDir, "alone_out.pdf")
        val hit = Graphics.objectAt(src, 0, 200f, 250f)!!
        Graphics.transform(src, out, hit, hit.bounds.by(120f, 90f)); balanced(out)
        val b = whole(out, 320f, 340f); assertNotNull(b); assertEquals(220f, b!!.left, 1f); assertEquals(290f, b.top, 1f); assertEquals(200f, b.width, 1f)
    }

    @Test fun theOtherWayToMoveItToo() {
        val src = page("alone2", alone); val out = File(ctx.cacheDir, "alone2_out.pdf")
        val im = PdfEngine.scanPage(src, 0).images.single()
        PdfEngine.transformImage(src, out, 0, im.opIndex, RectF2(20f, 20f, 420f, 220f)); balanced(out)
        val b = whole(out, 220f, 120f); assertNotNull(b); assertEquals(400f, b!!.width, 1f); assertEquals(200f, b.height, 1f)
    }

    @Test fun whatElseIsInTheFrameStaysWhereItWas() {
        val src = page("two", "q 50 350 300 200 re W n q 100 0 0 50 60 400 cm /Im1 Do Q q 100 0 0 50 200 400 cm /Im0 Do Q Q 0 0 10 10 re f"); val out = File(ctx.cacheDir, "two_out.pdf")
        val hit = Graphics.objectAt(src, 0, 250f, 275f)!!
        Graphics.transform(src, out, hit, hit.bounds.by(150f, 300f)); balanced(out)
        val b = whole(out, 400f, 575f); assertNotNull(b); assertEquals(350f, b!!.left, 1f)
        val stays = whole(out, 110f, 275f); assertNotNull(stays); assertEquals(60f, stays!!.left, 1f)
    }

    @Test fun aFrameForTheWholePageToo() {
        val src = page("open", "50 350 300 200 re W n q 100 0 0 50 200 400 cm /Im0 Do Q"); val out = File(ctx.cacheDir, "open_out.pdf")
        val hit = Graphics.objectAt(src, 0, 250f, 275f)!!
        Graphics.transform(src, out, hit, hit.bounds.by(150f, 300f)); balanced(out)
        val b = whole(out, 400f, 575f); assertNotNull(b); assertEquals(350f, b!!.left, 1f)
    }

    @Test fun aPageLyingDownToo() {
        val src = page("turned", alone, 90); val out = File(ctx.cacheDir, "turned_out.pdf")
        val hit = PdfEngine.scanPage(src, 0).images.single().bounds.let { Graphics.objectAt(src, 0, (it.left + it.right) / 2, (it.top + it.bottom) / 2)!! }
        val to = hit.bounds.by(-130f, 60f)
        Graphics.transform(src, out, hit, to); balanced(out)
        val b = whole(out, (to.left + to.right) / 2, (to.top + to.bottom) / 2); assertNotNull(b); assertEquals(to.left, b!!.left, 1f); assertEquals(to.top, b.top, 1f)
    }

    @Test fun aPictureThatWasCutOnPurposeStaysCut() {
        // only the left half of the picture is meant to be seen
        val src = page("crop", "q 100 400 100 100 re W n q 200 0 0 100 100 400 cm /Im0 Do Q Q"); val out = File(ctx.cacheDir, "crop_out.pdf")
        val hit = Graphics.objectAt(src, 0, 150f, 250f)!!
        Graphics.transform(src, out, hit, hit.bounds.by(120f, 90f)); balanced(out)
        assertNull(whole(out, 270f, 340f))
        PDDocument.load(out).use { d ->
            val page = d.getPage(0); val t = PdfEngine.tokens(page); val g = PdfEngine.geom(page); val it = Graphics.items(page, g, t).single { it.image }
            val f = MoveOut160.frame(t.list, g, listOf(it.start..it.end), it.bounds)!!
            assertEquals(220f, f.clip.left, 1f); assertEquals(320f, f.clip.right, 1f); assertEquals(290f, f.clip.top, 1f)
        }
    }

    @Test fun withoutAFrameNothingChanges() {
        val src = page("plain", "q 200 0 0 100 100 400 cm /Im0 Do Q")
        PDDocument.load(src).use { d ->
            val page = d.getPage(0); val t = PdfEngine.tokens(page); val g = PdfEngine.geom(page); val it = Graphics.items(page, g, t).single { it.image }
            assertNull(MoveOut160.frame(t.list, g, listOf(it.start..it.end), it.bounds.by(100f, 100f)))
        }
    }
}
