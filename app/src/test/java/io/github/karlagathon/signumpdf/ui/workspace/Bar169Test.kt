package io.github.karlagathon.signumpdf.ui.workspace

import org.junit.Assert.assertEquals
import org.junit.Test

class Bar169Test {
    private val default = listOf("undo" to true, "move" to true, "copy" to true, "delete" to true, "layers" to false, "print" to false)
    private fun on(o: List<Pair<String, Boolean>>) = o.filter { it.second }.map { it.first }

    @Test fun nothingSaved() = assertEquals(default, Bar169.merge(null, default))

    @Test fun savedOrderStaysAndNewOnesWait() {
        val merged = Bar169.merge(listOf("copy" to true, "gone" to true, "undo" to false), default)
        assertEquals(listOf("copy", "delete"), on(merged))
        assertEquals(default.map { it.first }.sorted(), merged.map { it.first }.sorted())
    }

    @Test fun deleteCannotLeave() {
        assertEquals(default, Bar169.toggle(default, "delete"))
        assertEquals(listOf("delete"), on(Bar169.merge(listOf("delete" to false), listOf("delete" to true))))
    }

    @Test fun aFullBarMakesRoom() {
        val next = Bar169.toggle(default, "print")
        assertEquals(listOf("undo", "move", "delete", "print"), on(next))
        assertEquals("copy", next.first { !it.second }.first)
    }

    @Test fun offAndDrag() {
        assertEquals(listOf("undo", "copy", "delete"), on(Bar169.toggle(default, "move")))
        assertEquals(listOf("delete", "undo", "move", "copy"), on(Bar169.move(default, true, 3, 0)))
        assertEquals("print", Bar169.move(default, false, 1, 0).first { !it.second }.first)
    }
}
