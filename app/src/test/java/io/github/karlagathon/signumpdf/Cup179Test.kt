package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.home.Cup179
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.7.9: the coffee for the author */
class Cup179Test {
    @Test fun theLinkCarriesTheChosenAmount() { assertEquals(listOf("https://paypal.me/svire/3EUR", "https://paypal.me/svire/5EUR", "https://paypal.me/svire/10EUR"), Cup179.EUROS.map(Cup179::link)); assertTrue(runCatching { Cup179.link(4) }.isFailure) }
    @Test fun afterPayPalItIsQuietForThirtyDays() { val now = 1_800_000_000_000L; val day = 86_400_000L
        assertTrue(Cup179.beats(now, 0)); assertFalse(Cup179.beats(now, now - 1)); assertFalse(Cup179.beats(now, now - 29 * day)); assertTrue(Cup179.beats(now, now - 30 * day)); assertTrue("clock put back", Cup179.beats(now, now + day)) }
    @Test fun twoSoftBeatsAndThenRest() { assertEquals(0f, Cup179.beat(0f), 0f); assertEquals(0f, Cup179.beat(1.1f), 0f); assertTrue(Cup179.beat(.25f) > .95f); assertTrue(Cup179.beat(.45f) < .3f); assertTrue(Cup179.beat(.65f) in .65f..0.75f) }
}
