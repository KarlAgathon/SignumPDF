package io.github.karlagathon.signumpdf

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitWidthDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PdfExtra
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.ui.components.Order185
import io.github.karlagathon.signumpdf.ui.workspace.Beside185
import io.github.karlagathon.signumpdf.ui.workspace.PageFrame185
import io.github.karlagathon.signumpdf.ui.workspace.Pop185
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.math.abs

/** 1.8.5: the rules behind the list beside the frame, the visible copy, the crop of a page, the order of the menus and the bookmarks in the PDF */
@RunWith(RobolectricTestRunner::class)
class Update185UnitTest {
    @Before fun box() { PDFBoxResourceLoader.init(ApplicationProvider.getApplicationContext()) }

    @Test fun theListOpensIntoTheFreeRoom() {
        val area = IntSize(1080, 2000); val menu = IntSize(500, 620)
        assertTrue("at the top it goes down", Pop185.at(Offset(500f, 200f), 60f, menu, area, 160f, 20f).y > 200f)
        assertTrue("at the bottom it goes up", Pop185.at(Offset(500f, 1800f), 60f, menu, area, 160f, 20f).y + menu.height < 1800f)
        for (x in 0..1080 step 90) for (y in 0..2000 step 100) for (a in listOf(area, IntSize(2000, 700), IntSize(740, 900))) { val p = Pop185.at(Offset(x.toFloat(), y.toFloat()), 60f, menu, a, 160f, 20f)
            assertTrue("on the screen $p", p.x >= 0 && p.y >= 0 && p.x + menu.width <= a.width && p.y + menu.height <= a.height)
            assertTrue("not over the icons $p", p.x >= 160f) }
    }

    private fun thing(cx: Float, cy: Float, w: Float = 120f, h: Float = 40f) = Overlay("a", OverlayKind.SIGNATURE, 0, cx, cy, w, h)
    private fun over(a: Overlay, b: Overlay) = abs(a.cx - b.cx) < (a.w + b.w) / 2 && abs(a.cy - b.cy) < (a.h + b.h) / 2

    @Test fun theCopyIsSeenAndNeverOnTheOriginal() {
        val o = thing(300f, 400f); val seen = RectF2(60f, 200f, 595f, 600f)
        assertEquals("the row below is the first choice", 300f to 446f, Beside185.place(o, emptyList(), emptyList(), seen, 595f, 842f, 46f))
        for (x in 125..530 step 45) for (y in 230..570 step 34) for (row in listOf(0f, 46f, 300f)) { val a = thing(x.toFloat(), y.toFloat()); val (cx, cy) = Beside185.place(a, emptyList(), emptyList(), seen, 595f, 842f, row); val c = a.copy(cx = cx, cy = cy)
            assertTrue("$x $y seen $cx $cy", cx - 60 >= 59f && cx + 60 <= 596f && cy - 20 >= 199f && cy + 20 <= 601f); assertTrue("$x $y apart", !over(a, c)) }
        val beside = thing(300f, 446f); val p = Beside185.place(o, listOf(beside), emptyList(), seen, 595f, 842f, 46f)
        assertTrue("not on another thing", !over(o.copy(cx = p.first, cy = p.second), beside))
        val large = thing(297f, 420f, 580f, 820f); assertTrue("a picture as large as the page still gets a copy beside it", Beside185.place(large, emptyList(), emptyList(), seen, 595f, 842f, 0f) != (297f to 420f))
    }

    @Test fun theFrameOfAPage() {
        val f = PageFrame185.FULL
        assertEquals(0, PageFrame185.hit(f, 5f, 5f, 300f, 400f, 40f)); assertEquals(2, PageFrame185.hit(f, 298f, 399f, 300f, 400f, 40f)); assertEquals(4, PageFrame185.hit(f, 6f, 200f, 300f, 400f, 40f)); assertEquals(8, PageFrame185.hit(f, 150f, 200f, 300f, 400f, 40f))
        assertEquals(listOf(.1f, .2f, 1f, 1f), PageFrame185.move(f, 0, .1f, .2f)); assertEquals(listOf(0f, 0f, .7f, 1f), PageFrame185.move(f, 6, -.3f, -.3f))
        for (part in 0..8) for (d in listOf(-2f, -.5f, .3f, 2f)) { val m = PageFrame185.move(listOf(.2f, .2f, .8f, .8f), part, d, d); assertTrue("$part $d $m", m.all { it >= -.001f && it <= 1.001f } && m[2] - m[0] >= PageFrame185.LEAST - .001f && m[3] - m[1] >= PageFrame185.LEAST - .001f) }
    }

    @Test fun oneOrderForEveryMenu() {
        assertEquals(2, Order185.of("text180", listOf("font", "style", "para"))); assertEquals(3, Order185.of("text180", listOf("edit", "read", "safe"))); assertEquals(0, Order185.of("doc180", emptyList())); assertEquals(1, Order185.of("insert180", emptyList())); assertEquals(-1, Order185.of("object180", emptyList()))
        for (m in Order185.MENUS) for (p in m.parts) assertEquals("${m.id} ${p.key}", p.items.size, p.items.map { it.first }.toSet().size)
        assertEquals(listOf("b" to true, "a" to false, "c" to true), Order185.now(listOf("b" to true, "old" to true, "a" to false), listOf("a", "b", "c")))
    }

    private fun doc(name: String, pages: Int, chapters: Boolean): File { val f = File(ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir, name); PDDocument().use { d ->
        repeat(pages) { d.addPage(PDPage()) }
        if (chapters) { val o = PDDocumentOutline(); d.documentCatalog.documentOutline = o; for (p in listOf(0, 3)) o.addLast(PDOutlineItem().apply { title = "Chapter $p"; destination = PDPageFitWidthDestination().apply { page = d.getPage(p) } }) }
        d.save(f) }; return f }

    @Test fun bookmarksAreInThePdf() {
        for (chapters in listOf(false, true)) {
            val a = doc("m$chapters.pdf", 9, chapters); val b = File(a.parentFile, "b.pdf"); val c = File(a.parentFile, "c.pdf"); val e = File(a.parentFile, "e.pdf")
            assertEquals(emptyList<Int>(), PdfExtra.marks(a))
            PdfExtra.writeMarks(a, b, listOf(7, 2, 40), "Bookmarks") { "Page $it" }
            assertEquals("chapters $chapters", listOf(2, 7), PdfExtra.marks(b))
            // every other program finds them as ordinary bookmarks with the right page
            PDDocument.load(b).use { d -> val all = ArrayList<Pair<String, Int>>()
                fun walk(n: PDOutlineNode) { for (i: PDOutlineItem in n.children()) { all += i.title to d.pages.indexOf(i.findDestinationPage(d)); walk(i) } }
                walk(d.documentCatalog.documentOutline); assertTrue("$all", ("Page 3" to 2) in all && ("Page 8" to 7) in all) }
            assertEquals("the chapters stay alone in Contents", if (chapters) listOf("Chapter 0", "Chapter 3") else emptyList<String>(), PdfTools.outline(b).map { it.title })
            PdfExtra.writeMarks(b, c, listOf(5), "Bookmarks") { "Page $it" }; assertEquals("written again, never twice", listOf(5), PdfExtra.marks(c)); assertEquals(if (chapters) 2 else 0, PdfTools.outline(c).size)
            PdfExtra.writeMarks(c, e, emptyList(), "Bookmarks") { "Page $it" }; assertEquals(emptyList<Int>(), PdfExtra.marks(e)); assertEquals(if (chapters) 2 else 0, PdfTools.outline(e).size)
            // a page is taken away: the marks of the others go along with their pages
            val g = File(a.parentFile, "g.pdf"); PdfTools.delete(b, g, listOf(0)); assertEquals(listOf(1, 6), PdfExtra.marks(g))
        }
    }

    @Test fun aSizeIsTypedByHand() { val s = io.github.karlagathon.signumpdf.ui.workspace.Size185
        fun keys(k: String) = k.fold("") { t, c -> s.press(t, c.toString()) }
        assertEquals("15", keys("15")); assertEquals("10,5", keys("10,5")); assertEquals("10,5", keys("10,57")); assertEquals("15", keys("151")); assertEquals("150", keys("150")); assertEquals("150,", keys("150,5")); assertEquals("1", keys("15<")); assertEquals("", keys(",<")); assertEquals("7", keys("07"))
        assertEquals(null, s.typed("")); assertEquals(null, s.typed("1")); assertEquals(15f, s.typed("15")!!, 0f); assertEquals(10.5f, s.typed("10,5")!!, 0f); assertEquals(10f, s.typed("10,")!!, 0f) }
}
