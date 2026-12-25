package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.Turn175
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

/** 1.7.5: the page somebody is looking at goes before small pictures and work done ahead. */
class Turn175Test {
    @Test fun theWaitedForPageGoesFirst() {
        val turn = Turn175(); val done = Collections.synchronizedList(ArrayList<String>())
        val busy = CountDownLatch(1); val release = CountDownLatch(1)
        val first = thread { turn.take { busy.countDown(); release.await(); done.add("running") } }
        busy.await()
        val others = listOf("ahead" to Turn175.AHEAD, "small" to Turn175.SMALL, "screen" to Turn175.NOW).mapIndexed { i, (name, rank) ->
            thread { turn.at(rank) { turn.take { done.add(name) } } }.also { while (turn.waiting() < i + 1) Thread.sleep(5) }
        }
        release.countDown(); first.join(5000); others.forEach { it.join(5000) }
        assertEquals(listOf("running", "screen", "small", "ahead"), done.toList())
    }

    @Test fun theSameThreadMayTakeItAgain() {
        val turn = Turn175()
        assertEquals(7, turn.take { turn.take { 7 } })
        assertEquals(8, turn.take { 8 })
    }

    @Test fun aFailureGivesTheTurnBack() {
        val turn = Turn175()
        runCatching { turn.take { error("boom") } }
        var other = 0; thread { other = turn.take { 1 } }.join(5000)
        assertEquals(1, other)
    }
}
