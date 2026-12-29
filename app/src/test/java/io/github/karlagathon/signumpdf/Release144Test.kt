package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.ui.workspace.Snap144
import io.github.karlagathon.signumpdf.update.UpdateRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** 1.4.4 private beta (owner's package 17.12.2026): per-device update file, Smart Snap, bar order, localization. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class Release144Test {
    private val cert = "c62672aa3282d152ccdc62426bce3e01822f7ed0a68ce8ee831bf7baf600929b"
    private val split = """{"channel":"stable","packageName":"${UpdateRules.PACKAGE}","versionCode":131,"versionName":"1.4.4",
        "apkUrl":"https://example.org/all.apk","sha256":"${"a".repeat(64)}","sizeBytes":100,"certSha256":"$cert",
        "abis":{"arm64-v8a":{"apkUrl":"https://example.org/64.apk","sha256":"${"b".repeat(64)}","sizeBytes":60},
                "armeabi-v7a":{"apkUrl":"https://example.org/32.apk","sha256":"${"c".repeat(64)}","sizeBytes":50}}}"""

    @Test fun updaterPicksTheFileForThisPhone() {
        assertEquals("https://example.org/64.apk", UpdateRules.parse(split, listOf("arm64-v8a", "armeabi-v7a")).apkUrl)
        assertEquals(60L, UpdateRules.parse(split, listOf("arm64-v8a")).sizeBytes)
        assertEquals("https://example.org/32.apk", UpdateRules.parse(split, listOf("armeabi-v7a", "armeabi")).apkUrl)
        assertEquals("c".repeat(64), UpdateRules.parse(split, listOf("armeabi-v7a")).sha256)
        // an unknown processor or a JVM without ABIs falls back to the complete APK
        assertEquals("https://example.org/all.apk", UpdateRules.parse(split, listOf("x86_64")).apkUrl)
        assertEquals("https://example.org/all.apk", UpdateRules.parse(split, emptyList()).apkUrl)
        // the version and the pinned certificate always come from the top level
        assertEquals(131L, UpdateRules.parse(split, listOf("arm64-v8a")).versionCode)
        assertEquals(cert, UpdateRules.parse(split, listOf("arm64-v8a")).certSha256)
    }

    private fun box(id: String, cx: Float, cy: Float, w: Float = 100f, h: Float = 40f) =
        Overlay(id, OverlayKind.RECT, 0, cx, cy, w, h)

    @Test fun snapPullsToNearbyEdgesAndCentres() {
        val other = box("b", 200f, 300f)
        // left edge 152 vs other's left edge 150: within 6 pt → pulled by −2
        val r = Snap144.snap(box("a", 202f, 500f), listOf(other), 600f, 800f, 6f, pull = true)
        assertTrue(r.aligned)
        assertEquals(200f, r.overlay.cx, 0.01f)
        assertEquals(listOf(150f), r.xs)
        // far away from everything: unchanged, no guides
        val far = Snap144.snap(box("a", 420f, 610f), listOf(other), 600f, 800f, 6f, pull = true)
        assertFalse(far.aligned)
        assertEquals(420f, far.overlay.cx, 0.01f)
        // page centre counts
        assertEquals(300f, Snap144.snap(box("a", 303f, 700f), emptyList(), 600f, 800f, 6f, true).overlay.cx, 0.01f)
        // guides only, no pull
        val g = Snap144.snap(box("a", 303f, 700f), emptyList(), 600f, 800f, 6f, pull = false)
        assertTrue(g.aligned); assertEquals(303f, g.overlay.cx, 0.01f)
        // objects on another page are ignored
        assertFalse(Snap144.snap(box("a", 202f, 500f), listOf(other.copy(page = 1)), 600f, 800f, 6f, true).xs.contains(150f))
    }

    private fun src(name: String): String {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }
        return root.walkTopDown().first { it.name == name }.readText()
    }

    @Test fun mainBarAndMenusKeepTheAgreedOrder() {
        val bar = src("Bar144.kt")
        fun order(vararg keys: String) {
            val pos = keys.map { bar.indexOf(it) }
            assertTrue("missing ${keys.toList()} → $pos", pos.all { it >= 0 })
            assertEquals("order of ${keys.toList()}", pos.sorted(), pos)
        }
        order("\"doc_bar_edit\"", "\"doc_bar_insert\"", "\"doc_bar_share\"", "\"doc_bar_save\"", "\"doc_bar_print\"", "\"viewer_document_options\"")
        order("Item144(\"text\"", "Item144(\"erase\"", "Item144(\"cover\"", "Item144(\"remove\"", "Item144(\"highlight\"",
            "Item144(\"underline\"", "Item144(\"strike\"", "Item144(\"comment\"")
        val menu = src("Dock144.kt")
        val ids = listOf("ctx144_copy", "ctx144_cut", "ctx144_paste", "ctx144_duplicate", "ctx144_delete")   /* 1.8.5: look A, approved 29.12.2026 */.map { menu.indexOf("\"$it\"") }
        assertTrue("context menu tags $ids", ids.all { it >= 0 })
        assertEquals("context menu order", ids.sorted(), ids)
    }

    @Test fun newStringsExistInAllLanguages() {
        val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.exists() }
        val en = File(res, "values/strings.xml").readText()
        val keys = Regex("""name="(b144_[a-z_]+)"""").findAll(en).map { it.groupValues[1] }.toList()
        assertTrue(keys.size >= 38)
        res.listFiles()!!.filter { it.name.startsWith("values") && File(it, "strings.xml").exists() }.forEach { d ->
            val t = File(d, "strings.xml").readText()
            keys.forEach { k -> assertTrue("${d.name} lacks $k", t.contains("name=\"$k\"")) }
        }
    }
}
