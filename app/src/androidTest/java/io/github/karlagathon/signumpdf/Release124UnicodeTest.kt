package io.github.karlagathon.signumpdf

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import io.github.karlagathon.signumpdf.pdf.PageRenderer
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.ui.theme.SignumTheme
import io.github.karlagathon.signumpdf.ui.workspace.SpeedDialButton
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale

/**
 * 1.2.4 P0 Unicode on the real Android renderer (PdfRenderer / PDFium of the emulator image):
 * a) characters č ć đ Ć Č Đ and Cyrillic of the not-embedded-font fixtures: pixels inside each glyph box are counted
 *    for the raw file (how 1.2.3 drew it) and for SIGNUM's view (PageRenderer, with the font fallback). SIGNUM's view
 *    must have ink for every one of them; the raw numbers are reported to show whether the device reproduces it.
 * b) the bottom toolbar labels of all 18 languages never break inside a word (narrow phone, enlarged font).
 */
@RunWith(AndroidJUnit4::class)
class Release124UnicodeTest {
    @get:Rule val compose = createComposeRule()
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private val ctx get() = instr.targetContext

    private fun report(key: String, value: String) {
        instr.sendStatus(0, Bundle().apply { putString("unicode_$key", value) })
        android.util.Log.i("SIGNUM_UNICODE", "$key=$value")
    }

    private fun asset(name: String): File {
        val f = File(ctx.cacheDir, "u124_$name")
        instr.context.assets.open("unicode/$name").use { i -> f.outputStream().use { i.copyTo(it) } }
        return f
    }

    private data class Box(val ch: String, val l: Float, val t: Float, val r: Float, val b: Float)

    /** glyph boxes (PDF points, top-left origin) of the characters that matter for the defect */
    private fun boxes(f: File): List<Box> = PDDocument.load(f).use { d ->
        val out = ArrayList<Box>()
        val st = object : PDFTextStripper() {
            override fun writeString(text: String, positions: MutableList<TextPosition>) {
                for (p in positions) {
                    val u = p.unicode ?: continue
                    if (u.any { it.code in 0x100..0x17F || it.code in 0x400..0x4FF }) {
                        val h = p.fontSizeInPt.coerceAtLeast(p.heightDir)
                        out += Box(u, p.xDirAdj, p.yDirAdj - h * 0.95f, p.xDirAdj + p.widthDirAdj, p.yDirAdj + h * 0.1f)
                    }
                }
            }
        }
        st.startPage = 1; st.endPage = 1; st.getText(d)
        out
    }

    private fun ink(bmp: Bitmap, b: Box, scale: Float): Int {
        var n = 0
        val x0 = (b.l * scale).toInt().coerceIn(0, bmp.width - 1); val x1 = (b.r * scale).toInt().coerceIn(x0 + 1, bmp.width)
        val y0 = (b.t * scale).toInt().coerceIn(0, bmp.height - 1); val y1 = (b.b * scale).toInt().coerceIn(y0 + 1, bmp.height)
        for (y in y0 until y1) for (x in x0 until x1) {
            val c = bmp.getPixel(x, y)
            if (Color.red(c) + Color.green(c) + Color.blue(c) < 3 * 160) n++
        }
        return n
    }

    private fun rawRender(f: File, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); bmp.eraseColor(Color.WHITE)
        ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { r -> r.openPage(0).use { it.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) } }
        }
        return bmp
    }

    @Test fun a_everyCharacterHasInkInSignumsView() {
        PDFBoxResourceLoader.init(ctx); PdfEngine.init(ctx)
        val scale = 3f
        val w = (595 * scale).toInt(); val h = (842 * scale).toInt()
        val failures = ArrayList<String>()
        for (name in listOf("U1_type1_differences.pdf", "U2_truetype_arial.pdf", "U3_type0_identity.pdf", "SIGNUM_Unicode_Test_BS_HR_SR.pdf")) {
            val f = asset(name)
            val bx = boxes(f)
            assertTrue("$name: no test characters found", bx.isNotEmpty())
            val raw = rawRender(f, w, h)
            val view = PageRenderer(f).use { pr -> kotlinx.coroutines.runBlocking { pr.render(0, w, h) }!! }
            val rawEmpty = bx.count { ink(raw, it, scale) == 0 }
            val viewEmpty = bx.filter { ink(view, it, scale) == 0 }
            report(name.substringBefore('_') + "_chars", bx.size.toString())
            report(name.substringBefore('_') + "_raw_platform_renderer_blank", rawEmpty.toString())
            report(name.substringBefore('_') + "_signum_view_blank", viewEmpty.size.toString())
            if (viewEmpty.isNotEmpty()) failures += "$name: " + viewEmpty.joinToString { it.ch }
            if (name.startsWith("U1")) {
                val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
                fun save(b: Bitmap, n: String) = File(dir, n).outputStream().use { o ->
                    Bitmap.createBitmap(b, 0, 0, b.width, (130 * scale).toInt()).compress(Bitmap.CompressFormat.PNG, 100, o)
                }
                save(raw, "70_unicode_U1_platform_raw.png"); save(view, "71_unicode_U1_signum_view.png")
            }
        }
        assertTrue("characters without ink in SIGNUM's view: $failures", failures.isEmpty())
    }

    @Test fun b_toolbarLabelsNeverBreakInsideAWord() {
        val tags = listOf("en", "de", "bs", "hr", "sr", "tr", "ar", "es", "ru", "it", "bg", "ro", "fr", "pl", "sl", "da", "fi", "sv")
        val bad = ArrayList<String>()
        data class Case(val labels: List<String>, val widthDp: Int, val fontScale: Float)
        var case by androidx.compose.runtime.mutableStateOf(Case(listOf("a", "b", "c", "d"), 360, 1f))
        compose.setContent {
            val d = LocalDensity.current
            val cs = case
            CompositionLocalProvider(LocalDensity provides Density(d.density, cs.fontScale)) {
                SignumTheme {
                    Row(Modifier.width(cs.widthDp.dp)) {
                        val icons = listOf(Icons.Outlined.Edit, Icons.Outlined.Draw, Icons.Outlined.SaveAs, Icons.Outlined.Share, Icons.Outlined.MoreVert)
                        cs.labels.forEachIndexed { i, l -> SpeedDialButton(icons[i], l, Modifier.weight(1f)) {} }
                    }
                }
            }
        }
        for (widthDp in listOf(320, 360)) for (fontScale in listOf(1f, 1.3f)) for (tag in tags) {
            val loc = if (tag == "sr") Locale.Builder().setLanguage("sr").setScript("Cyrl").build() else Locale.forLanguageTag(tag)
            val cfg = Configuration(ctx.resources.configuration).apply { setLocale(loc) }
            val res = ctx.createConfigurationContext(cfg).resources
            val labels = listOf(R.string.document_edit, R.string.bar_sign, R.string.save, R.string.share, R.string.more).map { res.getString(it) }  // next update: 5 buttons
            compose.runOnIdle { case = Case(labels, widthDp, fontScale) }
            compose.waitForIdle()
            for (l in labels.distinct()) {
                val node = compose.onAllNodesWithText(l, useUnmergedTree = true)[0].fetchSemanticsNode()
                val results = ArrayList<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
                val r = results.firstOrNull() ?: continue
                for (line in 0 until r.lineCount - 1) {
                    val end = r.getLineEnd(line)
                    if (end in 1 until l.length && !l[end - 1].isWhitespace() && !l[end].isWhitespace() && l[end - 1] != '-' && l[end - 1] != '/') {
                        bad += "$tag ${widthDp}dp x$fontScale: \"$l\" breaks after \"${l.substring(0, end)}\""
                    }
                }
            }
        }
        report("label_breaks", bad.size.toString())
        assertTrue("labels broken inside a word: $bad", bad.isEmpty())
    }

    /** 1.2.4 item 01: drawn signature → library as real RGBA PNG with transparent corners, strokes kept for editing */
    @Test fun c_drawnSignatureIsSavedTransparentAndEditable() {
        io.github.karlagathon.signumpdf.sign.SignatureVault.init(ctx)
        val before = io.github.karlagathon.signumpdf.sign.SignatureVault.items.map { it.id }.toSet()
        var closed = false
        compose.setContent { SignumTheme { io.github.karlagathon.signumpdf.ui.sign.DrawSignatureEditor(null) { closed = true } } }
        compose.onNode(androidx.compose.ui.test.hasTestTag("sig_draw_pad")).performTouchInput {
            swipe(androidx.compose.ui.geometry.Offset(width * 0.15f, height * 0.6f), androidx.compose.ui.geometry.Offset(width * 0.85f, height * 0.35f), 400)
        }
        compose.onNode(androidx.compose.ui.test.hasTestTag("sig_save")).performClick()
        compose.waitUntil(5000) { closed }
        val added = io.github.karlagathon.signumpdf.sign.SignatureVault.items.first { it.id !in before }
        try {
            org.junit.Assert.assertEquals("draw", added.kind)
            val bmp = io.github.karlagathon.signumpdf.sign.SignatureVault.loadBitmap(added.id)!!
            assertTrue("real alpha", bmp.hasAlpha())
            assertTrue("transparent corner", android.graphics.Color.alpha(bmp.getPixel(0, 0)) == 0)
            assertTrue("ink present", (0 until bmp.width step 4).any { x -> (0 until bmp.height step 4).any { y -> android.graphics.Color.alpha(bmp.getPixel(x, y)) > 200 } })
            assertTrue("strokes kept", io.github.karlagathon.signumpdf.sign.SignatureVault.vector(added.id)?.contains("\"s\"") == true)
            val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
            File(dir, "72_signature_drawn.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            io.github.karlagathon.signumpdf.sign.SignatureVault.delete(added.id)
        }
    }
}
