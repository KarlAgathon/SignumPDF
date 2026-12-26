package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.Settled178
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.7.8: the full picture waits for the final outline, but never for ever */
class Settled178Test {
    @Test fun itWaitsUntilTheOutlineIsFinal() = runBlocking {
        Settled178.open("a"); var shown = false
        val page = launch { Settled178.await("a"); shown = true }
        delay(120); assertFalse(shown); Settled178.done("a"); page.join(); assertTrue(shown)
    }
    @Test fun anotherPageDoesNotWaitAndAHangingSearchIsLeft() = runBlocking {
        Settled178.open("b"); Settled178.await("c")
        Settled178.await("b", 200); assertTrue(Settled178.waiting("b")); Settled178.done("b"); assertFalse(Settled178.waiting("b"))
    }
}
