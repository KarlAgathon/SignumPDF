package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.data.Rename161
import io.github.karlagathon.signumpdf.pdf.CharBox
import io.github.karlagathon.signumpdf.pdf.Column161
import io.github.karlagathon.signumpdf.pdf.Ink161
import io.github.karlagathon.signumpdf.pdf.NextRow161
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.pdf.RectF2
import io.github.karlagathon.signumpdf.pdf.TextCase
import io.github.karlagathon.signumpdf.ui.workspace.Clip161
import io.github.karlagathon.signumpdf.ui.workspace.Lines161
import io.github.karlagathon.signumpdf.ui.workspace.One159
import io.github.karlagathon.signumpdf.ui.workspace.Path161
import io.github.karlagathon.signumpdf.ui.workspace.Snap144
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Release161Test {
    private fun text(id: String, left: Float, cy: Float, w: Float = 60f, h: Float = 13.5f) = Overlay(id, OverlayKind.TEXT, 0, left + w / 2, cy, w, h, text = "x", fontSize = 10f)

    @Test fun aCopyStandsInTheSameColumnLevelWithTheDate() {
        val all = listOf(text("d1", 10f, 100f), text("d2", 10f, 121f), text("d3", 10f, 143f), text("p1", 120f, 100f), text("p2", 120f, 121f))
        val y = NextRow161.of(all[4], all, 800f)
        assertEquals("level with the date of the next row", 143f, y, .01f)
        // that place is taken: the next free one
        val more = all + text("p3", 120f, 143f)
        assertEquals("one row further", 164f, NextRow161.of(all[4], more, 800f), 1.1f)
        // alone on the page: right below
        assertEquals(100f + 13.5f * 1.15f, NextRow161.of(all[0], listOf(all[0]), 800f), .01f)
        // at the lower edge it stays on the page
        assertTrue(NextRow161.of(text("e", 10f, 795f), listOf(text("e", 10f, 795f)), 800f) < 795f)
    }

    @Test fun aCopyFollowsTheRowsOfARuledTable() {
        val a = text("a", 120f, 101f); val rows = listOf(100f, 122f, 144f, 166f)
        assertEquals("as high in its row as the first", 123f, NextRow161.of(a, listOf(a), 800f, rows), .01f)
        assertEquals("level with what stands there", 121f, NextRow161.of(a, listOf(a, text("d", 10f, 121f)), 800f, rows), .01f)
        assertEquals("a taken row is passed", 145f, NextRow161.of(a, listOf(a, text("b", 120f, 122f)), 800f, rows), .01f)
    }

    @Test fun ruledLinesAreFoundAndLettersAreNot() {
        // lines at 20, 60, 100 (slightly slanted), words between them
        fun dark(y: Int, x: Int) = listOf(20, 60, 100).any { y == it + x / 120 || y == it + x / 120 + 1 } || (y in 34..44 && x % 9 < 3 && x in 30..160)
        val found = Lines161.rules(130, 10, 200) { y, x -> dark(y, x) }
        assertEquals(found.toString(), 3, found.size); listOf(21f, 61f, 101f).forEachIndexed { i, v -> assertEquals(v, found[i], 1.6f) }
        assertEquals(2, Lines161.rows(found, 20f).size); assertTrue(Lines161.rows(found, 5f).isEmpty())
        assertTrue(Lines161.rules(130, 10, 12) { _, _ -> true }.isEmpty())
    }

    @Test fun aThingIsPulledIntoTheMiddleOfARow() {
        val r = Snap144.snap(text("a", 300f, 124f), emptyList(), 600f, 800f, 4f, pull = true, rows = listOf(122f))
        assertEquals(122f, r.overlay.cy, .01f); assertEquals(listOf(122f), r.ys)
        assertTrue(Snap144.snap(text("a", 300f, 140f), emptyList(), 600f, 800f, 4f, pull = true, rows = listOf(122f)).ys.isEmpty())
    }

    // two rows of a table: "Ana  Kiel  88" / "Ivo  Bonn  12", one line of letters each
    private val table: List<CharBox> = buildList {
        for ((row, cells) in listOf(listOf("Ana", "Kiel", "88"), listOf("Ivo", "Bonn", "12"), listOf("Eva", "Jena", "7")).withIndex())
            for ((c, w) in cells.withIndex()) for ((k, ch) in w.withIndex()) { val l = 10f + c * 100f + k * 6f; add(CharBox(ch.toString(), RectF2(l, 20f + row * 20f, l + 5.5f, 32f + row * 20f), row, k == 0 && c > 0)) }
    }

    @Test fun aTableIsChosenByItsColumns() {
        assertEquals("only the cell", 3..6, Column161.cell(table, 4))
        val band = Column161.band(table, 4, 12)
        assertTrue(band.toString(), band != null)
        val got = Column161.pick(table, Column161.cell(table, 4).first, Column161.cell(table, 12).last, band).joinToString("") { it.text }
        assertEquals("KielBonn", got)
        // into another column: the running text as before
        assertNull(Column161.band(table, 4, 9))
        // ordinary lines have no columns
        val lines = buildList { for (r in 0..1) for (k in 0..20) add(CharBox("a", RectF2(10f + k * 6f, 20f + r * 14f, 15.5f + k * 6f, 32f + r * 14f), r, k % 5 == 0)) }
        assertNull(Column161.band(lines, 3, 30)); assertEquals(0..20, Column161.cell(lines, 3))
        assertEquals(lines.size, Column161.pick(lines, 0, lines.lastIndex, null).size)
    }

    @Test fun theColourOfTheWritingIsRead() {
        val px = IntArray(400) { 0xFFFDFDFC.toInt() }; for (i in 0 until 40) px[i * 9] = 0xFF1A3FAE.toInt(); for (i in 0 until 40) px[i * 9 + 1] = 0xFF8C9FD6.toInt()
        assertEquals(0xFF1A3FAE.toInt(), Ink161.of(px))
        assertEquals("only paper", 0xFF000000.toInt(), Ink161.of(IntArray(50) { -1 })); assertEquals(0xFF000000.toInt(), Ink161.of(IntArray(0)))
        val black = IntArray(100) { if (it % 7 == 0) 0xFF121212.toInt() else -1 }; assertEquals(0xFF000000.toInt(), Ink161.of(black))
    }

    @Test fun whatWasCopiedLastIsPasted() {
        assertTrue(Clip161.ownIsNewer(200, 100)); assertTrue(Clip161.ownIsNewer(200, 0)); assertFalse(Clip161.ownIsNewer(100, 200)); assertFalse(Clip161.ownIsNewer(0, 0))
    }

    @Test fun theBarGoesOneStepBack() {
        assertEquals("text", Path161.back("text/size")); assertNull(Path161.back("text"))
        val known = setOf("text", "text/size", "copy", "more")
        assertEquals("text/size", Path161.shown("text/size", known)); assertEquals("text", Path161.shown("text/other", known)); assertNull(Path161.shown("picture/line", known)); assertNull(Path161.shown(null, known))
        assertEquals(11f, Path161.size(10.4f, true), 0f); assertEquals(10f, Path161.size(10.4f, false), 0f); assertEquals(5f, Path161.size(5f, false), 0f)
        assertEquals("doc", One159.back("rest"))
        assertEquals(listOf("edit", "insert", "sign", "lens", "star", "search", "save"), One159.DOC.take(One159.FRONT - 1).map { it.key })
    }

    @Test fun fourWaysOfLetters() {
        val t = "OVO je Moj tekst. drugi dio"
        assertEquals("OVO JE MOJ TEKST. DRUGI DIO", TextCase.UPPER.convert(t)); assertEquals("ovo je moj tekst. drugi dio", TextCase.LOWER.convert(t))
        assertEquals("Ovo je moj tekst. Drugi dio", TextCase.SENTENCE.convert(t)); assertEquals("Ovo Je Moj Tekst. Drugi Dio", TextCase.TITLE.convert(t))
    }

    @Test fun aNewNameKeepsItsEnding() {
        assertEquals("novo.pdf", Rename161.name("staro.pdf", "novo")); assertEquals("novo.PDF", Rename161.name("staro.pdf", "novo.PDF")); assertEquals("novo", Rename161.name("staro", "novo")); assertEquals("a.b.pdf", Rename161.name("x.pdf", "a.b"))
    }

    @Test fun aRenamedFileHasTheNewNameEverywhere() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val f = java.io.File(ctx.cacheDir, "staro161.pdf").apply { writeText("x") }
        val doc = io.github.karlagathon.signumpdf.data.RecentDoc(android.net.Uri.fromFile(f).toString(), f.name, 1L, "application/pdf", 1L, f.absolutePath)
        val p = io.github.karlagathon.signumpdf.data.Prefs
        p.addRecent(doc); p.setFavoriteDoc(doc, true)
        assertTrue(Rename161.run(ctx, doc, "novo161"))
        assertTrue(java.io.File(ctx.cacheDir, "novo161.pdf").isFile); assertFalse(f.exists())
        assertTrue(p.recents.any { it.name == "novo161.pdf" }); assertTrue(p.favoriteDocs.any { it.name == "novo161.pdf" }); assertFalse(p.favoriteDocs.any { it.name == "staro161.pdf" })
        // a name that is taken is refused, and nothing changes
        java.io.File(ctx.cacheDir, "zauzeto161.pdf").writeText("y"); val now = p.recents.first { it.name == "novo161.pdf" }
        assertFalse(Rename161.run(ctx, now, "zauzeto161")); assertTrue(p.recents.any { it.name == "novo161.pdf" })
        p.setFavoriteDoc(now, false); p.removeRecent(now.uri)
    }
}
