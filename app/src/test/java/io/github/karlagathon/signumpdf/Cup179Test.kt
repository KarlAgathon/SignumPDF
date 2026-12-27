package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.home.Cup179
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.7.9: the coffee for the author */
class Cup179Test {
    @Test fun theLinkCarriesTheChosenAmount() { assertEquals(listOf("https://paypal.me/svire/3EUR", "https://paypal.me/svire/5EUR", "https://paypal.me/svire/10EUR"), Cup179.EUROS.map(Cup179::link)); assertTrue(runCatching { Cup179.link(4) }.isFailure) }
}
