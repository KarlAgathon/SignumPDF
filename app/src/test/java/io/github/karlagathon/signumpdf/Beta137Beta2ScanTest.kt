package io.github.karlagathon.signumpdf

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 1.3.7 beta.2 (owner 14.12.2026): scan speed and quality changes keep their texts and limits in place. */
class Beta137Beta2ScanTest {
    private val res = File("src/main/res").takeIf { it.isDirectory } ?: File("app/src/main/res")
    private val src = File("src/main/java").takeIf { it.isDirectory } ?: File("app/src/main/java")

    @Test fun closerHintExistsInEveryLanguage() {
        val dirs = res.listFiles { f -> f.name == "values" || f.name.startsWith("values-") }!!
            .filter { File(it, "strings.xml").isFile && File(it, "strings.xml").readText().contains("scan_card_fit") }
        assertTrue(dirs.size >= 18)
        for (d in dirs) assertTrue(d.name, File(d, "strings.xml").readText().contains("name=\"scan_card_closer\""))
    }

    @Test fun reviewAndIdPreviewKeepDetail() {
        val scan = File(src, "io/github/karlagathon/signumpdf/ui/scan/ScanScreen.kt").readText()
        assertTrue(scan.contains("PREVIEW_MAX = 4096"))
        assertTrue(scan.contains("minOf(3508, maxSide)"))
    }

    @Test fun automaticShotWithOutlineIsKept() {
        val scan = File(src, "io/github/karlagathon/signumpdf/ui/scan/ScanScreen.kt").readText()
        assertTrue(scan.contains("!(!manual && cropChoice.corners != null)"))
    }
}
