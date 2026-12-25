package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.scan.Panel173
import io.github.karlagathon.signumpdf.ui.scan.PanelMath173
import io.github.karlagathon.signumpdf.ui.scan.Sample173
import io.github.karlagathon.signumpdf.ui.scan.Step164
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class Card173Test {
    @Test fun thePanelSaysWhatHappens() {
        assertEquals(Panel173.PLACE, PanelMath173.state(Step164.PLACE, false, false, false))
        assertEquals(Panel173.SCANNING, PanelMath173.state(Step164.STILL, false, true, false))
        assertEquals(Panel173.TURN, PanelMath173.state(Step164.TURN, false, false, false))
        assertEquals(Panel173.NOTE, PanelMath173.state(Step164.STILL, false, false, true))
        assertEquals(Panel173.DONE, PanelMath173.state(Step164.PLACE, true, false, false))
    }

    @Test fun theRingClosesSideBySide() {
        assertEquals(0f, PanelMath173.ring(Panel173.PLACE, false, 2, 0f), .001f)
        assertEquals(.5f, PanelMath173.ring(Panel173.TURN, true, 2, 0f), .001f)
        assertEquals(1f, PanelMath173.ring(Panel173.DONE, false, 2, 0f), .001f)
    }

    /** an invented JPEG frame: the label with the place (APP1) goes, the rest stays byte for byte */
    @Test fun aSampleCarriesNoLabels() {
        fun b(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }
        val soi = b(0xFF, 0xD8); val jfif = b(0xFF, 0xE0, 0, 4, 1, 2); val exif = b(0xFF, 0xE1, 0, 5, 7, 7, 7)
        val scan = b(0xFF, 0xDA, 0, 2, 9, 9, 0xFF, 0xD9)
        assertArrayEquals(soi + jfif + scan, Sample173.bare(soi + jfif + exif + scan))
        assertEquals(0, Sample173.bare(b(1, 2, 3, 4)).size)
    }
}
