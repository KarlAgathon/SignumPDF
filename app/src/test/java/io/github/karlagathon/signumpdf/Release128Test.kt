package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.update.noteItems
import io.github.karlagathon.signumpdf.update.notesLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

/** 1.2.8 — the new update window reads its "what's new" items from the manifest notes. */
class Release128Test {
    @Test fun notesBecomeTitledItems() {
        val items = noteItems("SIGNUM PDF 1.2.8 – header\n• Novi model za ivice: radi offline.\n• Bez dvotačke ovdje\nnije stavka")
        assertEquals(2, items.size)
        assertEquals("Novi model za ivice", items[0].title)
        assertEquals("radi offline.", items[0].text)
        assertEquals("Bez dvotačke ovdje", items[1].title)
        assertEquals("", items[1].text)
    }

    @Test fun croatianAndSerbianReadTheBosnianNotes() {
        assertEquals("bs", notesLanguage("hr")); assertEquals("bs", notesLanguage("sr")); assertEquals("de", notesLanguage("de"))
    }
}

/** 1.2.10 — the crash record keeps types and code positions, never the message (it could name a file). */
class Release1210Test {
    @Test fun crashRecordHasNoMessage() {
        val e = IllegalStateException("secret-file-name.pdf", RuntimeException("inner detail"))
        val text = io.github.karlagathon.signumpdf.diagnostics.CrashRecorder.describe("main", e)
        assertEquals(true, text.contains("exception=java.lang.IllegalStateException"))
        assertEquals(true, text.contains("caused_by=java.lang.RuntimeException"))
        assertEquals(false, text.contains("secret-file-name"))
        assertEquals(false, text.contains("inner detail"))
    }
}
