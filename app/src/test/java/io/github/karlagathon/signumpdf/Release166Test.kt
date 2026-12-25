package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.io.Place166
import io.github.karlagathon.signumpdf.ui.components.Grid166
import io.github.karlagathon.signumpdf.ui.components.Menu165
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Release166Test {
    @Test fun fourInFrontUprightEightWithRoom() {
        assertEquals(4, Grid166.front(412f)); assertEquals(8, Grid166.front(870f))
        val all = (1..12).toList()
        assertEquals(listOf(9, 10, 11, 12), Menu165.split(all, 8).second)
        assertEquals(all.take(9), Menu165.split(all.take(9), 8).first)
    }

    @Test fun rowsAboveStandOverTheIcons() {
        assertEquals(4, Grid166.perRow(8, 6)); assertEquals(1, Grid166.before(4, 6))
        assertEquals(6, Grid166.perRow(6, 6)); assertEquals(0, Grid166.before(6, 6))
        assertEquals(4, Grid166.perRow(4, 10)); assertEquals(3, Grid166.before(4, 10))
    }

    @Test fun barIsNeverWiderThanTheScreen() {
        for (area in listOf(320f, 360f, 412f, 640f, 870f, 1280f)) for (columns in 3..Grid166.most(area))
            assert(Grid166.cell(area, columns) * columns <= area - 16f) { "$area $columns" }
    }

    @Test fun theRealPlaceOfAFolder() {
        val x = "com.android.externalstorage.documents"
        assertEquals(listOf("Documents", "Signum"), Place166.parse(x, "primary:Documents/Signum")!!.folders)
        assertEquals(listOf("Documents", "Letters"), Place166.parse(x, "home:Letters")!!.folders)
        assertEquals(Place166.Store.CARD, Place166.parse(x, "1A2B-3C4D:Scans")!!.store)
        assertNull(Place166.parse("com.example.cloud", "abc123"))
    }
}
