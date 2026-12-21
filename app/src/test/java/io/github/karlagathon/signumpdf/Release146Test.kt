package io.github.karlagathon.signumpdf

import android.graphics.Bitmap
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.util.Matrix
import io.github.karlagathon.signumpdf.diagnostics.ReportParse
import io.github.karlagathon.signumpdf.io.DocLocations
import io.github.karlagathon.signumpdf.pdf.Graphics
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.Region146
import io.github.karlagathon.signumpdf.scan.Atlas146
import io.github.karlagathon.signumpdf.update.NoteTag
import io.github.karlagathon.signumpdf.update.changes146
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

/** 1.4.6 (owner's list 21.12.2026): region tap, ATLAS detectors, locations, report, what's new, saved signatures. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class Release146Test {
    private val ctx get() = RuntimeEnvironment.getApplication()
    @Before fun setUp() { PDFBoxResourceLoader.init(ctx) }

    // ---------------------------------------------------------------- item 4: only the tapped part
    @Test fun regionIsTheThingUnderTheFingerNotThePage() {
        val w = 200; val h = 200
        val px = IntArray(w * h) { 0xFFFFFFFF.toInt() }
        // a "logo": two letters 3 px apart (one group), and a separate block of print far away
        for (y in 20..40) { for (x in 20..30) px[y * w + x] = 0xFF000000.toInt(); for (x in 34..44) px[y * w + x] = 0xFF000000.toInt() }
        for (y in 150..160) for (x in 120..180) px[y * w + x] = 0xFF000000.toInt()
        val box = Region146.find(px, w, h, 25, 30)!!
        assertEquals(20, box[0]); assertEquals(44, box[2]); assertEquals(20, box[1]); assertEquals(40, box[3])
        assertNull(Region146.find(px, w, h, 100, 100))                       // nothing near the tap
        // a table line across the page is not "a thing"
        val line = IntArray(w * h) { 0xFFFFFFFF.toInt() }.also { for (x in 0 until w) it[100 * w + x] = 0xFF000000.toInt() }
        assertNull(Region146.find(line, w, h, 50, 100))
        // a page that is all ink (photo) is too big
        assertNull(Region146.find(IntArray(w * h) { 0xFF101010.toInt() }, w, h, 50, 50))
    }

    // ---------------------------------------------------------------- item 7: ATLAS decode
    @Test fun sa24HeatmapsDecodeToOrderedCorners() {
        val maps = FloatArray(4 * 128 * 128)
        val pts = listOf(20 to 18, 108 to 20, 110 to 112, 18 to 110)          // TL TR BR BL in heat-map pixels
        pts.forEachIndexed { k, (x, y) -> for (dy in -2..2) for (dx in -2..2) maps[k * 16384 + (y + dy) * 128 + x + dx] = .9f }
        val q = Atlas146.decodeHeatmaps(maps, 1000, 1000)!!
        assertEquals(20.5f / 128, q[0], .02f); assertEquals(18.5f / 128, q[1], .02f)
        assertEquals(110.5f / 128, q[4], .02f); assertEquals(112.5f / 128, q[5], .02f)
        assertTrue(Atlas146.usable(q))
        assertNull(Atlas146.decodeHeatmaps(FloatArray(4 * 128 * 128), 100, 100))   // nothing found
        assertTrue(Atlas146.maxShift(q, q) == 0f)
    }

    @Test fun usableRejectsTinyAndInvalidOutlines() {
        assertTrue(!Atlas146.usable(floatArrayOf(.5f, .5f, .52f, .5f, .52f, .52f, .5f, .52f)))
        assertTrue(Atlas146.usable(floatArrayOf(.1f, .1f, .9f, .1f, .9f, .9f, .1f, .9f)))
    }

    // ---------------------------------------------------------------- item 3: exact place
    @Test fun storagePathsBecomeReadablePlaces() {
        assertEquals("primary:Download/a.pdf", DocLocations.relative("/storage/emulated/0/Download/a.pdf"))
        assertEquals("1A2B-3C4D:Scans/x.pdf", DocLocations.relative("/storage/1A2B-3C4D/Scans/x.pdf"))
        assertNull(DocLocations.relative("/data/user/0/app/x.pdf"))
        assertEquals("Internal storage/Download/a.pdf", DocLocations.readable("primary:Download/a.pdf", "Internal storage"))
    }

    // ---------------------------------------------------------------- item 8: report preview
    @Test fun reportSectionsAndNumbersAreReadFromTheReport() {
        val r = "SIGNUM PDF DIAGNOSTIC REPORT\napp_version=1.4.6\nversion_code=133\ncoverage=DAY; recorded_sessions=41\n\n[SUMMARY]\nobserved_crashes=0\nobserved_anrs=0\n\n[MEMORY]\npss_avg_mib=159.85\n"
        val s = ReportParse.sections(r)
        assertEquals(listOf("", "SUMMARY", "MEMORY"), s.map { it.name })
        assertEquals("1.4.6", ReportParse.value(r, "app_version"))
        assertEquals("41", ReportParse.value(r, "recorded_sessions"))
        assertEquals("0", ReportParse.value(r, "observed_crashes"))
        assertNull(ReportParse.value(r, "first_home"))
    }

    // ---------------------------------------------------------------- item 12: what's new export
    @Test fun detailedChangesComeFromTheDetailsBlocks() {
        val short = "- [NEW] One\n- [FIXED] Two"
        val details = "[NEW] Scan pages\nTick pages and filter them.\nAll at once.\n\n[FIXED] Edges\nNo white border."
        val ch = changes146(short, details)
        assertEquals(2, ch.size)
        assertEquals(NoteTag.NEW, ch[0].tag); assertEquals("Scan pages", ch[0].title); assertEquals("Tick pages and filter them. All at once.", ch[0].detail)
        // no details: the short lines are used
        assertEquals(listOf("One", "Two"), changes146(short, "").map { it.title })
    }

    // ---------------------------------------------------------------- item 2: saved signature stays movable
    @Test fun savedSignatureComesBackAsALiveObject() {
        val src = File(ctx.cacheDir, "sig_src.pdf"); val out = File(ctx.cacheDir, "sig_out.pdf"); val live = File(ctx.cacheDir, "sig_live.pdf")
        PDDocument().use { d -> d.addPage(PDPage(PDRectangle(551f, 792f))); d.save(src) }
        val bmp = Bitmap.createBitmap(60, 20, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF1030C0.toInt()) }
        val sig = Overlay("sig1", OverlayKind.SIGNATURE, 0, 275f, 657f, 150f, 50f, ref = "vault-id")
        for (stamp in listOf(false, true)) {
            PdfEngine.export(src, out, listOf(sig), { bmp }, stampSignatures = stamp, keepEditable = true)
            val lifted = PdfEngine.liftSignumObjects(out, live, File(ctx.cacheDir, "lifted")) { true }
            assertEquals("stamp=$stamp", 1, lifted.size)
            assertEquals(OverlayKind.SIGNATURE, lifted[0].kind)
            // nothing of the signature is left in the page itself
            PDDocument.load(live).use { d ->
                assertTrue(d.getPage(0).annotations.none { it.annotationName?.startsWith("signum-sig-") == true })
                assertTrue(PdfEngine.tokens(d.getPage(0)).list.none { it is com.tom_roush.pdfbox.contentstream.operator.Operator && it.name == "Do" })
            }
        }
    }

    /** the VIKING CARE case: an older Signum signature drawn as its own picture over a full-page scan */
    @Test fun oldSignatureOverAScanIsItsOwnObjectAndMoves() {
        val src = File(ctx.cacheDir, "scan_sig.pdf"); val moved = File(ctx.cacheDir, "scan_sig_moved.pdf")
        PDDocument().use { d ->
            val page = PDPage(PDRectangle(551.2f, 792f)); d.addPage(page)
            val scan = LosslessFactory.createFromImage(d, Bitmap.createBitmap(80, 110, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFF5F5F0.toInt()) })
            val ink = LosslessFactory.createFromImage(d, Bitmap.createBitmap(60, 20, Bitmap.Config.ARGB_8888).apply { eraseColor(0x881030C0.toInt()) })
            PDPageContentStream(d, page).use { cs -> cs.saveGraphicsState(); cs.transform(Matrix(551.2f, 0f, 0f, 792f, 0f, 0f)); cs.drawImage(scan, 0f, 0f, 1f, 1f); cs.restoreGraphicsState() }
            PDPageContentStream(d, page, PDPageContentStream.AppendMode.APPEND, true).use { cs ->
                cs.saveGraphicsState(); cs.transform(Matrix(150f, 0f, 0f, 49.97693f, 200.37329f, 109.56995f))
                cs.saveGraphicsState(); cs.drawImage(ink, 0f, 0f, 1f, 1f); cs.restoreGraphicsState(); cs.restoreGraphicsState()
            }
            d.save(src)
        }
        val hit = Graphics.objectAt(src, 0, 275f, 792f - 134.5f)
        assertNotNull(hit)
        assertEquals(150f, hit!!.bounds.width, 1f)                         // the signature, not the page
        val to = RectF2(hit.bounds.left + 40f, hit.bounds.top - 30f, hit.bounds.right + 40f, hit.bounds.bottom - 30f)
        Graphics.transform(src, moved, hit, to)
        val again = Graphics.objectAt(moved, 0, 315f, 792f - 164.5f)
        assertNotNull(again); assertEquals(150f, again!!.bounds.width, 1f)
        assertEquals(to.left, again.bounds.left, 1.5f)
    }

    @Test fun versionIs146() {
        val g = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        val code = Regex("versionCode = (\\d+)").find(g)!!.groupValues[1].toInt(); assertTrue(code >= 133)
    }
}
