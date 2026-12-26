package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.io.SavePlace178
import io.github.karlagathon.signumpdf.ui.scan.ScanKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.7.8: which folders a scan goes into */
class SavePlace178Test {
    private val p = SavePlace178

    @Test fun everyKindHasItsFolder() {
        val names = ScanKind.entries.filter { it != ScanKind.QR }.map { p.folderOf(it.name) }
        assertEquals("each its own", names.size, names.toSet().size); assertEquals(p.KINDS.toSet(), names.toSet())
        assertEquals("Documents", p.folderOf(null)); assertEquals("ID cards", p.folderOf("CARD"))
    }

    @Test fun sortedOrStraight() {
        assertEquals(listOf("Documents", "Signum", "Passports"), p.own(p.DOCUMENTS, true, "PASSPORT"))
        assertEquals(listOf("Downloads", "Signum", "Books"), p.own(p.DOWNLOADS, true, "BOOK"))
        assertEquals(listOf("Downloads"), p.own(p.DOWNLOADS, false, "BOOK"))
        assertEquals(listOf("Documents"), p.own(p.DOCUMENTS, false, null))
    }

    @Test fun aFolderCalledSignumGetsNoSecondOne() {
        assertEquals(listOf("Whiteboards"), p.below(listOf("Documents", "signum"), true, "WHITEBOARD"))
        assertEquals(listOf("Signum", "Business cards"), p.below(listOf("Work"), true, "BUSINESS"))
        assertEquals(listOf("Signum", "Documents"), p.below(emptyList(), true, "DOCUMENT"))
        assertEquals(emptyList<String>(), p.below(listOf("Work"), false, "CARD"))
    }

    /** beta 6: his folder below Download was deleted; the app can make it again. A folder at the top of the phone or on a card it cannot */
    @Test fun whatCanBeMadeAgain() {
        fun at(id: String) = io.github.karlagathon.signumpdf.io.Place166.parse("com.android.externalstorage.documents", id)!!
        assertEquals(listOf("Download", "S I G N U M"), p.again(at("primary:Download/S I G N U M"))); assertEquals(listOf("Documents", "Work"), p.again(at("primary:Documents/Work")))
        assertEquals(null, p.again(at("primary:Mine"))); assertEquals(null, p.again(at("1A2B-3C4D:Documents/Work")))
    }

    @Test fun onlyAnAddressIsAChosenFolder() { assertTrue(!p.chosen(p.DOCUMENTS) && !p.chosen(p.DOWNLOADS) && p.chosen("content://x/tree/primary%3AWork")) }
}
