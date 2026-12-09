package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.scan.DocumentRecognition
import io.github.karlagathon.signumpdf.scan.RecognizedDocument
import io.github.karlagathon.signumpdf.ui.read.ReaderScale
import io.github.karlagathon.signumpdf.ui.read.readerPageWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test fun recognisesPassportOnlyWithValidMachineReadableChecks() {
        // ICAO sample, which contains fictional data.
        val header = "P<UTOERIKSSON<<ANNA<MARIA<<<<<<<<<<<<<<<<<<<"
        val data = "L898902C36UTO7408122F1204159ZE184226B<<<<<10"
        assertEquals(RecognizedDocument.PASSPORT, DocumentRecognition.classify(listOf(header, data), 1.41f))
        assertNull(DocumentRecognition.classify(listOf(header, data.replace("7408122", "7408123")), 1.41f))
        assertNull(DocumentRecognition.classify(listOf("PASSPORT", "Holiday photographs"), 1.41f))
    }

    @Test fun cardSuggestionsRequireTextEvidenceAndGeometry() {
        val licence = listOf("Führerschein", "1. TEST", "2. EXAMPLE", "3. 01.01.2000")
        assertEquals(RecognizedDocument.DRIVING_LICENCE, DocumentRecognition.classify(licence, 1.58f))
        assertNull(DocumentRecognition.classify(licence, .71f))
        assertEquals(RecognizedDocument.ID_CARD,
            DocumentRecognition.classify(listOf("IDENTITY CARD", "Surname", "Date of birth"), 1.58f))
        assertNull(DocumentRecognition.classify(listOf("BUSINESS CARD", "Marketing", "Contact"), 1.58f))
        assertNull(DocumentRecognition.classify(listOf("Driving licence", "Application instructions"), 1.58f))
    }
}
