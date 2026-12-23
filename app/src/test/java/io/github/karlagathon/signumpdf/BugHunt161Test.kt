package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import io.github.karlagathon.signumpdf.pdf.CompressLevel
import io.github.karlagathon.signumpdf.pdf.Graphics
import io.github.karlagathon.signumpdf.pdf.LiftPicture159
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.PdfTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs

/** Looks for mistakes with pictures of other programs (made-up pictures only); written before the repair for 1.6.1 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BugHunt161Test {
    private val ctx get() = RuntimeEnvironment.getApplication()
    @Before fun setUp() { PDFBoxResourceLoader.init(ctx) }
    private fun n(s: String) = COSName.getPDFName(s)
    private val w = 64; private val h = 32

    private fun stream(d: PDDocument, data: ByteArray, width: Int, height: Int, space: com.tom_roush.pdfbox.cos.COSBase, jpeg: Boolean = false): COSStream {
        val s = d.document.createCOSStream()
        s.createRawOutputStream().use { it.write(data) }
        s.setItem(COSName.TYPE, COSName.XOBJECT); s.setItem(COSName.SUBTYPE, COSName.IMAGE)
        s.setInt(COSName.WIDTH, width); s.setInt(COSName.HEIGHT, height); s.setInt(COSName.BITS_PER_COMPONENT, 8); s.setItem(COSName.COLORSPACE, space)
        if (jpeg) s.setItem(COSName.FILTER, COSName.DCT_DECODE)
        return s
    }
    /** left half see-through, right half solid */
    private fun softness(d: PDDocument, jpeg: Boolean): COSStream {
        if (!jpeg) return stream(d, ByteArray(w * h) { if (it % w < w / 2) 0 else -1 }, w, h, COSName.DEVICEGRAY)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 0 until h) for (x in 0 until w) b.setPixel(x, y, if (x < w / 2) Color.BLACK else Color.WHITE)
        val o = ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, 100, o)
        return stream(d, o.toByteArray(), w, h, COSName.DEVICEGRAY, true)
    }
    private fun table() = COSArray().apply { add(n("Indexed")); add(COSName.DEVICERGB); add(COSInteger.get(1)); add(COSString(byteArrayOf(-56, 16, 32, 16, 48, -64))) }   // 0 red, 1 blue
    private fun red() = ByteArray(w * h * 3) { when (it % 3) { 0 -> -56; 1 -> 16; else -> 32 } }

    private fun pdf(name: String, pages: Int = 1, image: (PDDocument) -> COSStream): File {
        val f = File(ctx.cacheDir, "$name.pdf")
        PDDocument().use { d ->
            val x = PDImageXObject(PDStream(image(d)), null)
            repeat(pages) {
                val p = PDPage(PDRectangle(500f, 700f)); d.addPage(p); p.resources = PDResources(); p.resources.put(n("Im0"), x)
                val s = PDStream(d); s.createOutputStream().use { it.write("q 200 0 0 100 100 400 cm /Im0 Do Q".toByteArray()) }; p.setContents(s)
            }
            d.save(f)
        }
        return f
    }
    private fun lifted(src: File): Bitmap {
        val hit = Graphics.objectAt(src, 0, 200f, 250f)!!
        val o = LiftPicture159.lift(src, File(ctx.cacheDir, "rest161.pdf"), hit, File(ctx.cacheDir, "lifted161")); assertNotNull("not lifted", o)
        return BitmapFactory.decodeFile(o!!.ref)
    }
    private fun near(what: String, want: Int, got: Int) = assertTrue("$what: want ${Integer.toHexString(want)}, got ${Integer.toHexString(got)}",
        abs(Color.red(want) - Color.red(got)) < 40 && abs(Color.green(want) - Color.green(got)) < 40 && abs(Color.blue(want) - Color.blue(got)) < 40)

    @Test fun softEdgeKeptPlain() { val b = lifted(pdf("plain") { d -> stream(d, red(), w, h, COSName.DEVICERGB).also { it.setItem(COSName.SMASK, softness(d, false)) } })
        assertTrue("left alpha ${Color.alpha(b.getPixel(8, 16))}", Color.alpha(b.getPixel(8, 16)) < 20); assertTrue(Color.alpha(b.getPixel(56, 16)) > 235); near("right", 0xC81020, b.getPixel(56, 16)) }

    @Test fun softEdgeKeptWhenItIsAJpeg() { val b = lifted(pdf("jpegmask") { d -> stream(d, red(), w, h, COSName.DEVICERGB).also { it.setItem(COSName.SMASK, softness(d, true)) } })
        assertTrue("left alpha ${Color.alpha(b.getPixel(8, 16))}", Color.alpha(b.getPixel(8, 16)) < 20); assertTrue(Color.alpha(b.getPixel(56, 16)) > 235) }

    @Test fun colourTableWithSoftEdgeIsLiftedRight() { val b = lifted(pdf("tablemask") { d -> stream(d, ByteArray(w * h) { if (it / w < h / 2) 0 else 1 }, w, h, table()).also { it.setItem(COSName.SMASK, softness(d, false)) } })
        assertTrue("left alpha ${Color.alpha(b.getPixel(8, 8))}", Color.alpha(b.getPixel(8, 8)) < 20)
        near("upper right", 0xC81020, b.getPixel(56, 6)); near("lower right", 0x1030C0, b.getPixel(56, 26)) }

    private fun firstPicture(f: File, page: Int = 0) = PDDocument.load(f).use { d -> val r = d.getPage(page).resources; val x = r.getXObject(r.xObjectNames.first()) as PDImageXObject
        if (x.cosObject.filters?.toString()?.contains("DCTDecode") != true) null else x.cosObject.createRawInputStream().use { BitmapFactory.decodeStream(it) } }

    @Test fun compressKeepsTheColoursOfAColourTable() {
        val side = 240; val src = pdf("tablebig") { d -> stream(d, ByteArray(side * side) { if (it / side < side / 2) 0 else 1 }, side, side, table()) }
        val out = File(ctx.cacheDir, "tablebig_out.pdf"); PdfTools.compress(src, out, CompressLevel.entries.last())
        val b = firstPicture(out) ?: return                                  // left as it was: also right
        near("top", 0xC81020, b.getPixel(b.width / 2, b.height / 5)); near("bottom", 0x1030C0, b.getPixel(b.width / 2, b.height * 4 / 5))
    }

    @Test fun compressKeepsAnInkOfItsOwn() {
        // a "Separation" colour: 255 = full black, so this picture is black
        val side = 240; val src = pdf("ink") { d ->
            val f = com.tom_roush.pdfbox.cos.COSDictionary().apply { setInt(n("FunctionType"), 2); setItem(n("Domain"), COSArray().apply { add(COSInteger.get(0)); add(COSInteger.get(1)) })
                setItem(n("C0"), COSArray().apply { add(COSInteger.get(1)) }); setItem(n("C1"), COSArray().apply { add(COSInteger.get(0)) }); setInt(n("N"), 1) }
            stream(d, ByteArray(side * side) { -1 }, side, side, COSArray().apply { add(n("Separation")); add(n("Black")); add(COSName.DEVICEGRAY); add(f) }) }
        val out = File(ctx.cacheDir, "ink_out.pdf"); PdfTools.compress(src, out, CompressLevel.entries.last())
        val b = firstPicture(out) ?: return
        near("black ink", 0x000000, b.getPixel(b.width / 2, b.height / 2))
    }

    @Test fun compressChangesASharedPictureOnEveryPage() {
        val side = 400; val rnd = java.util.Random(7)
        val src = pdf("shared", 4) { d -> stream(d, ByteArray(side * side * 3).also { b -> for (i in b.indices) b[i] = (100 + rnd.nextInt(8)).toByte() }, side, side, COSName.DEVICERGB) }
        val out = File(ctx.cacheDir, "shared_out.pdf"); PdfTools.compress(src, out, CompressLevel.entries.last())
        for (p in 0 until 4) assertNotNull("page ${p + 1} still has the large picture (${src.length()} -> ${out.length()})", firstPicture(out, p))
        assertEquals(4, PdfEngine.geoms(out).size)
    }
}
