package io.github.karlagathon.signumpdf.io

import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DurableCaptureTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun failedCopyCannotAppearAsARecoverablePhoto() {
        val photo = folder.root.resolve("internal_1.jpg")
        fun failCopy() = photo.writeDurably { output ->
            output.write(byteArrayOf(1, 2))
            throw IOException("Interrupted copy")
        }

        assertThrows(IOException::class.java) { failCopy() }
        assertFalse(photo.exists())
        assertEquals(0, folder.root.listFiles()!!.size)

        val original = byteArrayOf(3, 4, 5)
        photo.replaceDurably(original)
        assertThrows(IOException::class.java) { failCopy() }
        assertArrayEquals(original, photo.readBytes())
        assertEquals(1, folder.root.listFiles()!!.size)
    }
}
