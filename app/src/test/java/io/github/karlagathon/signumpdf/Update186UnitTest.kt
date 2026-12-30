package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.scan.ScanKind
import io.github.karlagathon.signumpdf.ui.scan.ScanPage
import io.github.karlagathon.signumpdf.ui.scan.cardSide
import io.github.karlagathon.signumpdf.ui.scan.own186
import io.github.karlagathon.signumpdf.ui.scan.replaceCardSide
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Update186UnitTest {
    private val a = floatArrayOf(.1f, .1f, .9f, .1f, .9f, .9f, .1f, .9f)
    private val b = floatArrayOf(.1f, .05f, .9f, .05f, .9f, .9f, .1f, .9f)

    @Test fun whoseEdgeIsIt() {
        val p = ScanPage(File("x"), crop = a); val card = p.copy(kind = ScanKind.CARD)
        assertTrue("pulled", own186(p, b, null)); assertTrue("confirmed as it is", own186(p, a.copyOf(), null)); assertTrue("Auto and then pulled", own186(p, b, a))
        assertEquals("only Auto", false, own186(p, b, b.copyOf())); assertEquals("Auto takes it back", false, own186(p.copy(own = true), b, b.copyOf()))
        assertEquals("a card only looked at", false, own186(card, a.copyOf(), null)); assertTrue("a card pulled", own186(card, b, null)); assertTrue("stays his", own186(card.copy(own = true), a.copyOf(), null)) }

    @Test fun bothSidesOfACard() {
        val p = ScanPage(File("x"), crop = a, back = File("y"), backCrop = a, kind = ScanKind.CARD)
        val rear = p.replaceCardSide(true, p.cardSide(true).copy(crop = b, own = true)); assertEquals(false, rear.own); assertTrue(rear.backOwn); assertTrue(rear.cardSide(true).own); assertEquals(false, rear.cardSide(false).own)
        val front = rear.replaceCardSide(false, rear.cardSide(false).copy(crop = b, own = true)); assertTrue(front.own && front.backOwn) }
}
