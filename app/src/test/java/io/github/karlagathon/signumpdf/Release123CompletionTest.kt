package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.io.DocLocations
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.PageGeom
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.scan.CaptureCountdown
import io.github.karlagathon.signumpdf.ui.workspace.PageBounds
import io.github.karlagathon.signumpdf.update.UpdateRules
import io.github.karlagathon.signumpdf.update.UpdateVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 1.2.3 mandatory completion: items 01 (countdown), 03 (update rules), 05 (location), 21 (page bounds). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class Release123CompletionTest {
    private val a4 = PageGeom(0f, 0f, 595f, 842f, 0)
    private fun box(cx: Float, cy: Float, w: Float, h: Float, r: Float = 0f, kind: OverlayKind = OverlayKind.RECT, sw: Float = 2f) =
        Overlay("o", kind, 0, cx, cy, w, h, rotation = r, strokeWidth = sw)

    // ---------------- 21 boundary protection and precision steps
    @Test fun objectsStayOnThePageWithTransformedCorners() {
        // dragged past the right edge: back inside, size unchanged
        val o = PageBounds.keepInside(box(590f, 400f, 100f, 50f), null, a4)
        assertTrue(PageBounds.inside(o, a4)); assertEquals(100f, o.w, 0f)
        // rotated 45°: the rotated corners decide (not the unrotated box)
        val r = PageBounds.keepInside(box(40f, 40f, 100f, 100f, 45f), null, a4)
        val (hx, hy) = PageBounds.halfExtents(r)
        assertEquals(100f * Math.sqrt(2.0).toFloat() / 2f + 1f, hx, 1.5f)
        assertTrue(r.cx - hx >= -0.01f && r.cy - hy >= -0.01f)
        // a resize stops at the largest size that fits (aspect kept)
        val before = box(300f, 400f, 200f, 100f, kind = OverlayKind.IMAGE)
        val tooBig = PageBounds.keepInside(before.copy(w = 900f, h = 450f), before, a4)
        assertEquals(595f, tooBig.w, 0.5f); assertEquals(2f, tooBig.w / tooBig.h, 0.001f)
        assertTrue(PageBounds.inside(tooBig, a4))
        // a rotation that would push a long object off the page is refused as well
        val bar = box(297f, 20f, 580f, 10f)
        val turned = PageBounds.rotate(bar, 90f, PageGeom(0f, 0f, 595f, 400f, 0))
        assertEquals(0f, turned.rotation, 0f)
    }

    @Test fun precisionStepsAreMillimetres() {
        val o = box(100f, 100f, 20f, 20f, kind = OverlayKind.IMAGE)
        assertEquals(100f + 72f / 25.4f, PageBounds.nudge(o, 1f, 0f, a4).cx, 0.001f)
        assertEquals(100f + 5f * 72f / 25.4f, PageBounds.nudge(o, 0f, 5f, a4).cy, 0.001f)
        assertEquals(100f - 0.1f * 72f / 25.4f, PageBounds.nudge(o, -0.1f, 0f, a4).cx, 0.0001f)
        // stops at the edge instead of leaving the page
        val edge = PageBounds.nudge(box(11f, 100f, 20f, 20f, kind = OverlayKind.IMAGE), -5f, 0f, a4)
        assertEquals(10f, edge.cx, 0.001f)
        assertEquals(359f, PageBounds.rotate(o, -1f, a4).rotation, 0.001f)
        // form widget rectangle
        val r = PageBounds.nudge(RectF2(0f, 0f, 50f, 20f), -1f, 1f, a4)
        assertEquals(0f, r.left, 0f); assertEquals(72f / 25.4f, r.top, 0.001f)
    }

    @Test fun copiesToSmallerPagesAreNeverCutSilently() {
        val big = box(300f, 400f, 500f, 300f, kind = OverlayKind.IMAGE)
        val a6 = PageGeom(0f, 0f, 298f, 420f, 0)
        assertNull(PageBounds.placeOnPage(big, 1, a6))
        val shrunk = PageBounds.shrinkToFit(big.copy(page = 1), a6)
        assertTrue(PageBounds.inside(shrunk, a6))
        assertEquals(500f / 300f, shrunk.w / shrunk.h, 0.001f)
        // rotated page: display width/height are swapped by PageGeom
        val landscape = PageGeom(0f, 0f, 595f, 842f, 90)
        assertEquals(842f, landscape.width, 0f)
        val wide = box(400f, 200f, 800f, 100f, kind = OverlayKind.IMAGE)
        assertTrue(PageBounds.placeOnPage(wide, 2, landscape) != null)
        assertNull(PageBounds.placeOnPage(wide, 2, a4))
    }

    // ---------------- 01 countdown
    @Test fun countdownShowsThreeTwoOneAndResetsOnMovement() {
        val c = CaptureCountdown(stepMs = 450)
        assertEquals(3 to false, c.update(1000, true))
        assertEquals(2 to false, c.update(1460, true))
        assertEquals(1 to false, c.update(1910, true))
        // movement: reset, starts again at 3
        assertEquals(null to false, c.update(2000, false))
        assertEquals(3 to false, c.update(2100, true))
        assertEquals(2 to false, c.update(2550, true))
        assertEquals(1 to false, c.update(3000, true))
        assertEquals(null to true, c.update(3450, true))
        // fired once; the next steady phase begins a new countdown
        assertEquals(3 to false, c.update(4000, true))
    }

    // ---------------- 03 update rules (manifest only; download and archive checks are on device)
    private val cert = "c62672aa3282d152ccdc62426bce3e01822f7ed0a68ce8ee831bf7baf600929b"
    private fun manifest(code: Long = 22, channel: String = "stable", pkg: String = UpdateRules.PACKAGE, url: String = "https://example.org/s.apk",
                         sha: String = "a".repeat(64), c: String = cert, minSdk: Int = 26) =
        """{"channel":"$channel","packageName":"$pkg","versionCode":$code,"versionName":"1.2.4","apkUrl":"$url","sha256":"$sha",
           "sizeBytes":10,"certSha256":"$c","minSdk":$minSdk,"notes":{"en":"Fixes","bs":"Ispravke"}}"""

    @Test fun onlyApprovedStableUpdatesAreOffered() {
        val ok = UpdateRules.evaluate(manifest(), 21, 34, cert)
        assertTrue(ok is UpdateVerdict.Available)
        assertEquals("Ispravke", (ok as UpdateVerdict.Available).info.notesFor("bs"))
        assertEquals("Fixes", ok.info.notesFor("fi"))
        assertEquals(UpdateVerdict.UpToDate, UpdateRules.evaluate(manifest(code = 21), 21, 34, cert))
        assertEquals("never a downgrade", UpdateVerdict.UpToDate, UpdateRules.evaluate(manifest(code = 20), 21, 34, cert))
        assertTrue(UpdateRules.evaluate(manifest(channel = "test"), 21, 34, cert) is UpdateVerdict.Rejected)
        assertTrue(UpdateRules.evaluate(manifest(pkg = "com.other"), 21, 34, cert) is UpdateVerdict.Rejected)
        assertTrue(UpdateRules.evaluate(manifest(url = "http://example.org/s.apk"), 21, 34, cert) is UpdateVerdict.Rejected)
        assertTrue(UpdateRules.evaluate(manifest(sha = "123"), 21, 34, cert) is UpdateVerdict.Rejected)
        assertTrue("wrong certificate", UpdateRules.evaluate(manifest(c = "b".repeat(64)), 21, 34, cert) is UpdateVerdict.Rejected)
        assertTrue(UpdateRules.evaluate(manifest(minSdk = 40), 21, 34, cert) is UpdateVerdict.Rejected)
        assertTrue(UpdateRules.evaluate("not json", 21, 34, cert) is UpdateVerdict.Rejected)
    }

    @Test fun downloadedFileMustMatchHashAndSize() {
        val f = java.io.File.createTempFile("upd", ".apk").apply { writeText("0123456789") }
        val sha = UpdateRules.sha256(f)
        val info = UpdateRules.parse(manifest(sha = sha))
        assertNull(UpdateRules.verifyDownload(f, info))
        f.appendText("x")
        assertTrue(UpdateRules.verifyDownload(f, info) != null)
        f.writeText("012345678X")
        assertTrue("corrupt APK", UpdateRules.verifyDownload(f, info)!!.contains("sha256"))
        f.delete()
    }

    // ---------------- 05 location
    @Test fun storageLocationsAreReadableWithoutGuessing() {
        assertEquals("Internal storage/Download/Forms/a.pdf", DocLocations.readable("primary:Download/Forms/a.pdf", "Internal storage"))
        assertEquals("1A2B-3C4D/Scans/b.pdf", DocLocations.readable("1A2B-3C4D:Scans/b.pdf", "Internal storage"))
        assertEquals("primary:Download/Forms", DocLocations.parentDocId("primary:Download/Forms/a.pdf"))
        assertEquals("primary:", DocLocations.parentDocId("primary:a.pdf"))
        assertNull(DocLocations.parentDocId("raw"))
        assertFalse(DocLocations.readable("raw", "x") != null)
    }
}
