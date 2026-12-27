package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.LongPaper181
import io.github.karlagathon.signumpdf.scan.Patience178
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LongPaper181Test {
    /** the label in the owner's video of 27.12.2026, measured in the picture of 270 x 359 */
    private val label = floatArrayOf(.111f, .404f, .737f, .409f, .752f, .588f, .093f, .585f)

    @Test fun theLabelIsTaken() {
        val r = LongPaper181.ratio(label, 270f, 359f); assertTrue("$r", r in 2.2..3.0); assertTrue(LongPaper181.long(r)); assertFalse(LongPaper181.wrong(r, 0)); assertTrue(Patience178.sheet(label, 270f / 359f))
    }

    @Test fun onlyWhenAFinderOfPapersSeesIt() { assertTrue(LongPaper181.wrong(2.5, 2_000)); assertFalse(LongPaper181.wrong(2.5, 900)) }

    @Test fun theHeadOfAFormIsStillNoPage() { assertTrue(LongPaper181.wrong(6.0, 0)); assertFalse(LongPaper181.long(6.0)) }

    @Test fun ordinaryPagesAreAsBefore() { for (r in listOf(1.0, 1.414, 1.59, 2.19)) { assertFalse(LongPaper181.wrong(r, Long.MAX_VALUE)); assertFalse(LongPaper181.long(r)) }
        assertEquals(1.0, LongPaper181.ratio(floatArrayOf(.2f, .2f, .8f, .2f, .8f, .8f, .2f, .8f), 100f, 100f), 1e-4) }
}
