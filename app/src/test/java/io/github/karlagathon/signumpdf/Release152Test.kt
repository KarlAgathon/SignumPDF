package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.data.Sealed
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.scan.LiveHints152
import io.github.karlagathon.signumpdf.ui.lock.PinRules
import io.github.karlagathon.signumpdf.ui.workspace.GoTo150
import io.github.karlagathon.signumpdf.ui.workspace.Symbol152
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

class Release152Test {
    private fun main() = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }

    // ---- encrypted files at rest (the Keystore step is replaced by a simple lock here)
    private val lock: (ByteArray) -> ByteArray = { b -> ByteArray(b.size + 1) { if (it == 0) 7 else (b[it - 1].toInt() xor 0x5A).toByte() } }
    private val unlock: (ByteArray) -> ByteArray = { b -> require(b[0].toInt() == 7); ByteArray(b.size - 1) { (b[it + 1].toInt() xor 0x5A).toByte() } }
    private fun seal(b: ByteArray) = ByteArrayOutputStream().also { Sealed.seal(ByteArrayInputStream(b), it, lock) }.toByteArray()
    private fun open(b: ByteArray) = ByteArrayOutputStream().also { Sealed.unseal(ByteArrayInputStream(b), it, unlock) }.toByteArray()

    @Test fun sealedFilesComeBackIdentical() {
        val mb = 1 shl 20
        for (n in listOf(0, 1, 1000, mb - 1, mb, mb + 1, 2 * mb, 3 * mb + 17)) {
            val plain = ByteArray(n) { (it * 31 + it / 251).toByte() }
            val s = seal(plain)
            assertArrayEquals("size $n", plain, open(s))
            if (n >= 1000) assertFalse(String(s, Charsets.ISO_8859_1).contains(String(plain.copyOf(64), Charsets.ISO_8859_1)))
        }
    }

    @Test fun changedOrCutFilesAreRefused() {
        val s = seal(ByteArray((2 shl 20) + 5) { it.toByte() })
        assertTrue(runCatching { open(s.copyOf().also { it[s.size / 2] = (it[s.size / 2] + 1).toByte() }) }.isFailure)
        assertTrue(runCatching { open(s.copyOf(s.size - 40)) }.isFailure)
        // cut exactly after the first block: the end mark is missing
        assertTrue(runCatching { open(s.copyOf(8 + 2 + 33 + 5 + (1 shl 20) + 16)) }.isFailure)
        assertTrue(runCatching { open(s + byteArrayOf(1)) }.isFailure)
        assertTrue(runCatching { open("%PDF-1.7".toByteArray()) }.isFailure)
    }

    @Test fun aDraftFolderIsSealedAndOpenedAgain() {
        val dir = Files.createTempDirectory("draft152").toFile()
        try {
            val files = mapOf("source.pdf" to ByteArray(5000) { 1 }, "rev_0.pdf" to ByteArray(70_000) { it.toByte() }, "lifted/a.png" to ByteArray(9) { 3 })
            files.forEach { (n, b) -> File(dir, n).apply { parentFile!!.mkdirs(); writeBytes(b) } }
            Sealed.sealDir(dir, lock, unlock)
            files.keys.forEach { assertFalse(it, File(dir, it).exists()); assertTrue(Sealed.isSealed(File(dir, it + Sealed.EXT))) }
            Sealed.sealDir(dir, lock, unlock) // again: nothing is sealed twice
            Sealed.openDir(dir, unlock)
            files.forEach { (n, b) -> assertArrayEquals(n, b, File(dir, n).readBytes()); assertFalse(File(dir, n + Sealed.EXT).exists()) }
        } finally { dir.deleteRecursively() }
    }

    @Test fun whenEncryptingFailsThePlainFileStays() {
        val dir = Files.createTempDirectory("draft152b").toFile()
        try {
            val f = File(dir, "rev_0.pdf").apply { writeText("%PDF") }
            Sealed.sealDir(dir, { throw IllegalStateException("no key") }, unlock)
            assertEquals("%PDF", f.readText()); assertEquals(1, dir.listFiles()!!.size)
        } finally { dir.deleteRecursively() }
    }

    @Test fun oldPlainListsAreStillRead() {
        val f = File.createTempFile("list152", ".json")
        try { f.writeText("[]"); assertEquals("[]", Sealed.readSmall(f).decodeToString()) } finally { f.delete() }
    }

    // ---- PIN
    @Test fun pinHasAnyLengthFromFourDigits() {
        assertFalse(PinRules.valid("123")); assertTrue(PinRules.valid("1234")); assertTrue(PinRules.valid("1234567890123"))
        assertFalse(PinRules.valid("12345a"))
        val v = PinRules.verifier("8642097531")
        assertTrue(PinRules.matches("8642097531", v)); assertFalse(PinRules.matches("8642", v)); assertFalse(PinRules.matches("86420975310", v))
    }

    @Test fun theWaitDoesNotDependOnTheClock() {
        assertEquals(30_000L, PinRules.remainingMs(30_000, 1_000_000, 5, 1_000_000, 5))
        assertEquals(10_000L, PinRules.remainingMs(30_000, 1_000_000, 5, 1_020_000, 5))
        assertEquals(0L, PinRules.remainingMs(30_000, 1_000_000, 5, 1_031_000, 5))
        // restarted: counted again from the start of the phone, never shorter by a new date
        assertEquals(25_000L, PinRules.remainingMs(30_000, 1_000_000, 5, 5_000, 6))
        assertEquals(0L, PinRules.remainingMs(0, 0, -1, 5, 6))
        val src = File(main(), "io/github/karlagathon/signumpdf/ui/lock/AppLock.kt").readText()
        assertFalse(src.contains("currentTimeMillis"))
    }

    // ---- Go to page
    @Test fun theNumberCanBeDeletedCompletely() {
        assertEquals("", GoTo150.clean("")); assertEquals("43", GoTo150.clean("4a3 ")); assertNull(GoTo150.parse("", 786))
        assertEquals(25, GoTo150.lastRead(25, 13, 786)); assertNull(GoTo150.lastRead(13, 13, 786)); assertNull(GoTo150.lastRead(0, 13, 786))
        assertNull(GoTo150.lastRead(900, 13, 786))
    }

    // ---- shape panel
    @Test fun shapeToolsFitTheShape() {
        fun o(k: OverlayKind, filled: Boolean = false) = Overlay("a", k, 0, 50f, 50f, 20f, 20f).copy(filled = filled)
        assertTrue("stroke" in Symbol152.tools(o(OverlayKind.ARROW))); assertFalse("fill" in Symbol152.tools(o(OverlayKind.ARROW)))
        assertTrue("fill" in Symbol152.tools(o(OverlayKind.RECT))); assertFalse("stroke" in Symbol152.tools(o(OverlayKind.ELLIPSE, true)))
        assertEquals(0f, Symbol152.lift(500f, 2000f, 600f), 0f); assertEquals(300f, Symbol152.lift(1700f, 2000f, 600f), 0f)
    }

    // ---- live hints (drawn test pictures only)
    private val full = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
    private fun rgb(v: Int) = (v shl 16) or (v shl 8) or v

    @Test fun fingerOnlyOverTheEdge() {
        val w = 300; val h = 420; val p = IntArray(w * h) { rgb(236) }
        assertFalse(LiveHints152.finger(p, w, h, full))
        for (y in 170 until 230) for (x in 250 until w) p[y * w + x] = (200 shl 16) or (140 shl 8) or 115
        assertTrue(LiveHints152.finger(p, w, h, full))
        val warm = IntArray(w * h) { (200 shl 16) or (140 shl 8) or 115 }
        assertFalse(LiveHints152.finger(warm, w, h, full))
    }

    @Test fun shadowIsNotPrint() {
        val w = 300; val h = 420; val g = IntArray(w * h) { 222 }
        for (y in 20 until 400 step 12) for (x in 20 until 280) for (k in 0 until 3) g[(y + k) * w + x] = 30
        assertFalse(LiveHints152.shadow(g, w, h, full))
        val s = IntArray(w * h) { i -> if (i % w < 150 && i / w > 210) 124 else 222 }
        assertTrue(LiveHints152.shadow(s, w, h, full))
        val bar = IntArray(w * h) { i -> if (i / w < 90) 25 else 222 }
        assertFalse(LiveHints152.shadow(bar, w, h, full))
    }

    @Test fun bothPassportLinesAreNeeded() {
        val w = 600; val h = 420
        fun page(vararg bands: ClosedFloatingPointRange<Float>) = IntArray(w * h) { i ->
            val v = (i / w).toFloat() / h
            if (bands.any { v in it } && (i % w) / 4 % 2 == 0) 40 else 215
        }
        assertTrue(LiveHints152.mrz(page(.80f..0.85f, .89f..0.94f), w, h, full))
        assertFalse(LiveHints152.mrz(page(.80f..0.85f), w, h, full))
        assertFalse(LiveHints152.mrz(IntArray(w * h) { 215 }, w, h, full))
    }

    @Test fun dinShapeOnlyWhenSeenStraight() {
        assertTrue(LiveHints152.aFormat(full, 1000, 1414)); assertTrue(LiveHints152.aFormat(full, 1414, 1000))
        assertFalse(LiveHints152.aFormat(full, 850, 1100))
        assertFalse(LiveHints152.aFormat(floatArrayOf(.1f, 0f, .9f, 0f, 1f, 1f, 0f, 1f), 1000, 1414))
    }

    @Test fun aSignMustStayForAWhile() {
        val c = LiveHints152.Calm(false)
        assertFalse(c.feed(true)); assertFalse(c.feed(true)); assertTrue(c.feed(true)); assertTrue(c.feed(false)); assertTrue(c.feed(false)); assertFalse(c.feed(false))
    }

    /** the hints are display only: nothing in the capture decision may read them, and ID cards are never looked at */
    @Test fun hintsNeverDecideACapture() {
        val src = File(main(), "io/github/karlagathon/signumpdf/ui/scan/CameraScan.kt").readText()
        val decision = src.substring(src.indexOf("val gate = gateFor(frameKind)"), src.indexOf("shootNow.value()"))
        assertFalse(decision.contains("152"))
        assertTrue(src.contains("if ((frameKind == ScanKind.DOCUMENT || frameKind == ScanKind.PASSPORT) && now0 - lastHint152"))
    }

    // ---- New Design
    @Test fun thePlainYellowIsGone() {
        val left = main().walkTopDown().filter { it.extension == "kt" && it.readText().contains("0xFFD4AF37") }.map { it.name }.toList()
        assertTrue("$left", left.isEmpty())
    }

    @Test fun versionIs152() {
        val g = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).first { it.exists() && it.readText().contains("versionCode") }.readText()
        assertTrue(g.contains("versionCode = 139")); assertTrue(g.contains("versionName = \"1.5.2\""))
    }
}
