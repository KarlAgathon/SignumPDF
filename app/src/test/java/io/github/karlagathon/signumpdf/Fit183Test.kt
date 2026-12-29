package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.data.Kind183
import io.github.karlagathon.signumpdf.data.Progress183
import io.github.karlagathon.signumpdf.data.metered
import io.github.karlagathon.signumpdf.scan.CropGeometry
import io.github.karlagathon.signumpdf.scan.Fit183
import io.github.karlagathon.signumpdf.ui.components.Sheet183
import io.github.karlagathon.signumpdf.ui.scan.Under183
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.8.3: where the photo lies while it is cropped, and how far a job is */
class Fit183Test {
    private val rooms = listOf(720f to 1000f, 1080f to 1700f, 1400f to 560f, 300f to 300f, 1812f to 1500f)
    @Test fun everyFrameCanBeHeld() { val r = java.util.Random(3)
        repeat(4000) { val (w, h) = rooms[it % rooms.size]; val ratio = .4f + r.nextFloat() * 2; val bw = minOf(w - 16, (h - 16) * ratio); val bh = bw / ratio
            val x0 = r.nextFloat() * .8f; val y0 = r.nextFloat() * .8f; val x1 = x0 + .05f + r.nextFloat() * (1 - x0 - .05f); val y1 = y0 + .05f + r.nextFloat() * (1 - y0 - .05f); val q = floatArrayOf(x0, y0, x1, y0, x1, y1, x0, y1)
            val l = Fit183.of(q, bw, bh, w, h, 40f); for (k in 0..3) { val x = Fit183.place(q[k * 2], w, l.x, l.zoom, bw); val y = Fit183.place(q[k * 2 + 1], h, l.y, l.zoom, bh); assertTrue("$x of $w, $y of $h", x >= 39f && x <= w - 39f && y >= 39f && y <= h - 39f)
                assertEquals(q[k * 2], Fit183.share(x, w, l.x, l.zoom, bw), .001f); assertEquals(q[k * 2 + 1], Fit183.share(y, h, l.y, l.zoom, bh), .001f) }
            assertTrue(l.zoom in .2f..3f) } }
    @Test fun nothingKnownIsNothingBroken() { val l = Fit183.of(floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f), 0f, 0f, 100f, 100f, 20f); assertEquals(1f, l.zoom, 0f) }
    @Test fun moreRoomOnlyOutwards() {
        assertTrue(Fit183.wantsRoom(980f, 960f, 1000f, 30f, 5f, -200f, 1300f)); assertTrue("not moved", !Fit183.wantsRoom(980f, 980f, 1000f, 30f, 5f, -200f, 1300f)); assertTrue("the photo ends there", !Fit183.wantsRoom(980f, 960f, 1000f, 30f, 5f, -200f, 960f)); assertTrue(Fit183.wantsRoom(20f, 60f, 1000f, 30f, 5f, -200f, 1300f)); assertTrue("inwards", !Fit183.wantsRoom(20f, 10f, 1000f, 30f, 5f, -200f, 1300f)) }
    @Test fun ratioWithAWholeSide() { val q = floatArrayOf(.3f, .3f, .7f, .32f, .68f, .7f, .28f, .66f); val a = CropGeometry.resizeSide(q, 1, .05f, 0f, 1500, 2000)
        val cx = (0..3).map { q[it * 2] }.average(); val cy = (0..3).map { q[it * 2 + 1] }.average(); val k = (a[2] - cx) / (q[2] - cx); assertTrue(k > 1.05)
        for (i in 0..7) assertEquals(((if (i % 2 == 0) cx else cy) + (q[i] - (if (i % 2 == 0) cx else cy)) * k).toFloat(), a[i], .0005f)
        assertTrue(CropGeometry.valid(CropGeometry.resizeSide(q, 3, 3f, 3f, 1500, 2000))); assertTrue(CropGeometry.valid(CropGeometry.resizeSide(q, 0, -9f, -9f, 1500, 2000))) }
    @Test fun wordsUnderThePage() { assertEquals(100f + 22f, Under183.of(400f, 600f, 2f, 44f)!!, .01f); assertNull(Under183.of(400f, 600f, .5f, 44f)); assertNull(Under183.of(0f, 600f, .5f, 44f)); assertNull(Under183.of(400f, 600f, Float.NaN, 44f)) }
    @Test fun finerOnlyWhereThereIsRoom() { val s = io.github.karlagathon.signumpdf.ui.scan.Sharp184
        assertTrue(s.may(false, false, 7600, 3000)); assertTrue(!s.may(true, false, 7600, 3000)); assertTrue(!s.may(false, true, 7600, 3000)); assertTrue("2 GB", !s.may(false, false, 1900, 900)); assertTrue("nearly full", !s.may(false, false, 7600, 300))
        assertTrue(s.fits(1200, 1600, 1800, 2400)); assertTrue("turned", !s.fits(1200, 1600, 2400, 1800)); assertTrue("not finer", !s.fits(1200, 1600, 1200, 1600)); assertTrue(!s.fits(0, 0, 10, 10)) }
    @Test fun sheets() { for (r in listOf(0f, Float.NaN, .1f, .7f, 1.4f, 30f)) { val (w, h) = Sheet183.size(r, 200f, 150f); assertTrue("$w $h", w in 1f..200.01f && h in 1f..150.01f) } }
    @Test fun neverBackAndCounted() { val p = Progress183(Kind183.SAVE); p.reach(.5f); p.reach(.2f); assertEquals(.5f, p.part, .001f); p.window(.6f, .8f); p.reach(.5f); assertEquals(.7f, p.part, .001f)
        val m = Progress183(Kind183.OPEN); val meter = m.Meter(1000, .4f); java.io.ByteArrayInputStream(ByteArray(1000)).metered(meter).use { it.readBytes() }; assertEquals(.4f, m.part, .01f); m.finish(); assertEquals(1f, m.part, 0f); assertTrue(m.done); assertNull(Progress183.here) }
}
