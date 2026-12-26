package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.update.PartFile
import io.github.karlagathon.signumpdf.update.SmartUpdate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** owner 26.12.2026: does the update finish when the app is left? The download survives lost connections and a closed app. */
class PartFile178Test {
    private val whole = ByteArray(900_000) { (it * 31 + it / 251).toByte() }
    private val part = File.createTempFile("signum", ".part").apply { delete(); deleteOnExit() }

    /** a server that hands out [until] bytes at most and then drops the line */
    private fun server(have: Long, code: Int, until: Int = Int.MAX_VALUE) = object : HttpURLConnection(URL("https://example.org/a.apk")) {
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
        override fun getResponseCode() = code
        override fun getContentLengthLong() = whole.size - (if (code == 206) have else 0L)
        override fun getInputStream(): InputStream {
            val rest = whole.copyOfRange(if (code == 206) have.toInt() else 0, whole.size)
            val inner = ByteArrayInputStream(rest); var given = 0
            return object : InputStream() {
                override fun read() = error("not used")
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    if (given >= until) throw IOException("line lost")
                    return inner.read(b, off, minOf(len, until - given)).also { if (it > 0) given += it }
                }
            }
        }
    }

    private fun fetch(size: Long = whole.size.toLong(), tries: Int = 4, open: (Long) -> HttpURLConnection) = runBlocking { PartFile.fetch(part, size, { _, _ -> }, tries, { }, open) }

    @Test fun aLostLineGoesOnWhereItStopped() {
        val asked = ArrayList<Long>()
        fetch { have -> asked += have; server(have, if (have > 0) 206 else 200, 400_000) }
        assertArrayEquals(whole, part.readBytes()); assertEquals(listOf(0L, 400_000L, 800_000L), asked)
    }

    @Test fun aServerWithoutRangesStartsAgain() {
        var n = 0
        fetch { have -> server(have, 200, if (n++ == 0) 300_000 else Int.MAX_VALUE) }
        assertArrayEquals(whole, part.readBytes())
    }

    /** the phone closed the app between the last byte and the check: before, the server answered 416 and the update never went on */
    @Test fun aCompleteFileIsNotAskedForAgain() {
        part.writeBytes(whole)
        fetch { error("no connection needed") }
        assertArrayEquals(whole, part.readBytes())
    }

    @Test fun aRefusedRangeAndABusyServerAreTriedAgain() {
        part.writeBytes(ByteArray(100)); var n = 0
        fetch(0L) { have -> when (n++) { 0 -> server(have, 416); 1 -> server(have, 503); else -> server(have, 200) } }
        assertArrayEquals(whole, part.readBytes())
    }

    @Test fun withoutAnyLineItGivesUpAndKeepsThePart() {
        part.writeBytes(whole.copyOf(5000)); var n = 0
        assertTrue(runCatching { fetch { n++; throw IOException("offline") } }.exceptionOrNull() is IOException)
        assertEquals(4, n); assertEquals(5000L, part.length())
    }

    @Test fun aMissingFileIsAnErrorAtOnce() {
        var n = 0
        assertTrue(runCatching { fetch { have -> n++; server(have, 404) } }.isFailure); assertEquals(1, n)
    }

    @Test fun theWishLastsHalfAnHour() {
        assertTrue(SmartUpdate.stillWanted(1_000, 60_000)); assertFalse(SmartUpdate.stillWanted(1_000, 31 * 60_000L)); assertFalse(SmartUpdate.stillWanted(0, 5)); assertFalse(SmartUpdate.stillWanted(9_000, 5))
    }
}
