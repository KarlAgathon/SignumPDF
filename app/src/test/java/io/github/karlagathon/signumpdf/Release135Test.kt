package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.read.ReaderScale
import io.github.karlagathon.signumpdf.ui.read.readerPageWidth
import org.junit.Assert.assertEquals
import org.junit.Test

class Release135Test {
    @Test fun smartLandscapeKeepsTallPagesLegibleAndWidePagesIntact() {
        assertEquals(544f, readerPageWidth(800f, 400f, .71f, ReaderScale.AUTO), .01f)
        assertEquals(284f, readerPageWidth(800f, 400f, .71f, ReaderScale.PAGE), .01f)
        assertEquals(800f, readerPageWidth(800f, 400f, .71f, ReaderScale.WIDTH), .01f)
        assertEquals(560f, readerPageWidth(800f, 400f, 1.4f, ReaderScale.AUTO), .01f)
        assertEquals(400f, readerPageWidth(400f, 800f, .71f, ReaderScale.AUTO), .01f)
        assertEquals(0f, readerPageWidth(800f, 0f, .71f, ReaderScale.AUTO), 0f)
    }
}
