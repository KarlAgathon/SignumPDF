package io.github.karlagathon.signumpdf

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.karlagathon.signumpdf.scan.FairScanModel
import io.github.karlagathon.signumpdf.scan.OpenCvScanner
import io.github.karlagathon.signumpdf.scan.QuadDetector
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ScannerBuild30DeviceTest {
    @Test fun androidInferenceAndClassicFallback() {
        val registry = InstrumentationRegistry.getInstrumentation()
        val app = registry.targetContext
        val fixture = File(app.filesDir, "fairscan-test.tflite")
        if (InstrumentationRegistry.getArguments().getString("requireFairScan") != "true") assumeTrue(fixture.isFile)
        assertTrue("Pinned fixture must be provisioned by the unsigned device test", fixture.isFile)
        val modelFile = File(app.noBackupFilesDir, "fairscan-v1.2.0.tflite")
        assertFalse("Use a fresh debug installation", modelFile.exists())
        assertTrue(OpenCvScanner.initialize())

        val w = 256
        val h = 256
        val rgb = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            val gray = when {
                x !in 35..219 || y !in 40..209 -> 45
                x in 43..211 && y in 52..201 && (y - 40) % 12 < 2 -> 65
                else -> 240
            }
            gray * 0x010101
        }
        val luminance = QuadDetector.luminance(rgb)
        try {
            FairScanModel(app).use { missing ->
                assertNull(missing.mask(rgb, w, h))
                assertNotNull(OpenCvScanner.analyze(luminance, w, h, rgb).corners)
            }
            modelFile.writeText("corrupt")
            FairScanModel(app).use { corrupt -> assertNull(corrupt.mask(rgb, w, h)) }
            FairScanModel.provision(app, Uri.fromFile(fixture))
            repeat(2) {
                val model = FairScanModel(app)
                model.use {
                    repeat(3) {
                        val mask = requireNotNull(model.mask(rgb, w, h))
                        val overlap = mask.indices.count { i -> mask[i] != 0.toByte() && i % w in 35..219 && i / w in 40..209 }
                        assertTrue("Segmentation misses the synthetic document", overlap > 26_000)
                        val found = OpenCvScanner.analyze(luminance, w, h, rgb, fairScanMask = mask)
                        assertNotNull(found.corners)
                        assertNotNull(found.scene)
                    }
                }
                assertNull(model.mask(rgb, w, h))
            }
        } finally {
            modelFile.delete()
        }
    }

    @Test fun segmentationAloneCannotCreateCorners() {
        assertTrue(OpenCvScanner.initialize())
        val mask = ByteArray(256 * 256) { i ->
            if (i % 256 in 100..150 && i / 256 in 32..222) 255.toByte() else 0
        }
        val gray = IntArray(640 * 800) { 180 }
        assertNull(OpenCvScanner.analyze(gray, 640, 800, fairScanMask = mask).corners)
    }
}
