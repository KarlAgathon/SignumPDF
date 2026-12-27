package io.github.karlagathon.signumpdf

import io.github.karlagathon.signumpdf.ui.scan.Step164
import io.github.karlagathon.signumpdf.ui.scan.Say164
import io.github.karlagathon.signumpdf.ui.scan.CardGuide164
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.karlagathon.signumpdf.pdf.PdfTools
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Check
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.ui.workspace.TextSel as TextSel159
import io.github.karlagathon.signumpdf.pdf.PdfEngine
import io.github.karlagathon.signumpdf.pdf.Touch159
import io.github.karlagathon.signumpdf.scan.Qr159
import io.github.karlagathon.signumpdf.scan.ScanSession
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.theme.SignumTheme
import io.github.karlagathon.signumpdf.ui.v159.*
import io.github.karlagathon.signumpdf.ui.scan.ScanKind
import io.github.karlagathon.signumpdf.ui.scan.outline163
import androidx.compose.foundation.background
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextReplacement
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File

/** 1.6.3: the old camera (four points, then green), and small pictures without stains. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Update164Test {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private val ctx get() = instr.targetContext
    private fun ui(block: () -> Unit) { instr.runOnMainSync(block); rule.waitForIdle() }

    @org.junit.After fun closeAll() {
        runCatching { ui { App.activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            App.stack.filterIsInstance<Screen.Workspace>().map { it.sessionId }.distinct().forEach { App.closeWorkspace(it) } } }
    }

    /** what was on the screen when a test failed */
    @get:Rule val onFail = object : org.junit.rules.TestWatcher() {
        override fun failed(e: Throwable?, description: org.junit.runner.Description?) { runCatching { raw("FAIL_" + description?.methodName) } }
    }
    private fun raw(name: String) {
        val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
        instr.uiAutomation.takeScreenshot()?.let { b -> File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    private fun shot(name: String) {
        android.util.Log.i("S154", "shot $name")
        rule.waitForIdle(); Thread.sleep(900)
        val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
        instr.uiAutomation.takeScreenshot()?.let { b -> File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    private fun has(tag: String) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun wait(tag: String, ms: Long = 40_000) = try { rule.waitUntil(ms) { has(tag) } } catch (e: Throwable) { raw("FAIL_wait_$tag"); throw AssertionError("$tag not shown, top=${App.top}", e) }
    private fun tap(tag: String) { wait(tag); rule.bring(tag); if (tag.startsWith("sb_") || tag.startsWith("scan_page_") || tag.startsWith("settings_section_") || tag.startsWith("way_")) runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }; rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.waitForIdle() }
    /** a real finger through the whole system, not a simulated Compose event */
    private fun finger(a: Offset, b: Offset? = null, hold: Long = 0, steps: Int = 12) {
        val pts = listOfNotNull(a, b)
        val t0 = android.os.SystemClock.uptimeMillis()
        fun send(what: Int, o: Offset) = android.view.MotionEvent.obtain(t0, android.os.SystemClock.uptimeMillis(), what, o.x, o.y, 0)
            .also { it.source = android.view.InputDevice.SOURCE_TOUCHSCREEN; instr.uiAutomation.injectInputEvent(it, true); it.recycle() }
        send(android.view.MotionEvent.ACTION_DOWN, pts.first())
        // a long press runs on the clock of the Compose test
        if (hold > 0) { rule.mainClock.advanceTimeBy(hold); Thread.sleep(hold); rule.waitForIdle() }
        for (k in 1 until pts.size) for (i in 1..steps) { Thread.sleep(12); send(android.view.MotionEvent.ACTION_MOVE, pts[k - 1] + (pts[k] - pts[k - 1]) * (i / steps.toFloat())) }
        send(android.view.MotionEvent.ACTION_UP, pts.last()); rule.waitForIdle(); Thread.sleep(400)
    }
    private fun origin(): Offset { val at = IntArray(2); instr.runOnMainSync { App.activity?.window?.decorView?.getLocationOnScreen(at) }; return Offset(at[0].toFloat(), at[1].toFloat()) }
    private fun back() { instr.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK); Thread.sleep(700); rule.waitForIdle() }
    private val w get() = ctx.resources.displayMetrics.widthPixels.toFloat()
    private val h get() = ctx.resources.displayMetrics.heightPixels.toFloat()
    private fun turn(land: Boolean) { ui { App.activity?.requestedOrientation = if (land) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }; Thread.sleep(3000); rule.waitForIdle() }
    private fun box(tag: String, n: Int = 0) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()[n].boundsInWindow
    private val name get() = if (ctx.resources.configuration.smallestScreenWidthDp >= 600) "tab" else if (ctx.resources.configuration.fontScale > 1.2f) "big" else "phone"
    private fun view() = App.activity!!.window.decorView

    private val folder get() = File(ctx.filesDir, "documents/Papers").apply { mkdirs() }
    @org.junit.After fun clean() { runCatching { ui { ScanSession.clear(ctx); Prefs.recents.filter { it.uri.startsWith("file") }.forEach { Prefs.removeRecent(it.uri) }; Prefs.touch159 = true }; folder.deleteRecursively() } }
    private fun all(tag: String) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
    /** nothing is cut, and nothing hangs out of the screen */
    private fun whole(tag: String) { wait(tag); val v = App.activity!!.window.decorView; all(tag).forEach { n -> val b = n.boundsInWindow; assertTrue("$tag is cut: $b of ${n.size}", b.width >= n.size.width - 2 && b.height >= n.size.height - 2 && b.right <= v.width + 1 && b.bottom <= v.height + 1) } }
    private fun gone(tag: String) = rule.waitUntil(15_000) { !has(tag) }
    private fun e(land: Boolean) = name + if (land) "_land" else ""
    private fun textOf(x: androidx.compose.ui.semantics.SemanticsNode): String {
        val own = x.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty()
        return own + " " + x.children.joinToString(" ") { textOf(it) }
    }
    private fun words(tag: String): String { val n = all(tag).first(); return rule.runOnIdle { textOf(n) } }
    /** 1.5.9: in a document everything stands in the one bar */
    private fun one(key: String) { if (!has("one159")) tap(if (has("viewer_restore_controls")) "viewer_restore_controls" else "sr_menu_handle"); wait("one159_row"); reach(key); tap("one159_$key") }
    /** 1.6.1: what is not among the first eight waits under More */
    private fun reach(key: String) { fun roll(k: String) = runCatching { rule.onNodeWithTag("one159_row", useUnmergedTree = true).performScrollToKey(k) }
        if (has("one159_back") && key != "tune") { roll(key); rule.waitForIdle(); if (!has("one159_$key")) { tap("one159_back"); Thread.sleep(400) } }
        roll(key); rule.waitForIdle(); if (!has("one159_$key") && has("one159_row")) { roll("more"); rule.waitForIdle(); tap("one159_more"); Thread.sleep(400); roll(key); rule.waitForIdle() } }
    private fun state(id: String) = io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)!!
    private var shows = 0
    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) { val n = ++shows; ui { (App.activity as androidx.activity.ComponentActivity).setContent { SignumTheme { androidx.compose.runtime.key(n) { content() } } } }; Thread.sleep(800); rule.waitForIdle() }

    private val letter = "Stadtwerke Musterstadt\nMusterweg 12, 24500 Musterstadt\nTelefon 04321 123456\nservice@example.de\n\nSehr geehrte Damen und Herren,\nbitte zahlen Sie den offenen Betrag bis zum 15.01.2027.\nIBAN DE89 3704 0044 0532 0130 00\n\nDer Mieter zahlt kleine Reparaturen bis zu einem Betrag von 80 Euro im Einzelfall. Die Ruhezeiten von 22 Uhr bis 6 Uhr sind einzuhalten.\nMit freundlichen Gruessen"
    private fun open(name: String, text: String): String {
        val f = File(folder, "$name.pdf"); PdfTools.textToPdf(text, f, 13f); var id = ""
        ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle(); return id
    }
    private fun ways() = listOf(false, true)
    /** a finger with the given time for its way; [rest] = how long it then stays before it is lifted */
    private fun stroke(a: Offset, b: Offset, ms: Long, rest: Long = 0, during: () -> Unit = {}) {
        val t0 = android.os.SystemClock.uptimeMillis(); fun send(what: Int, o: Offset) = android.view.MotionEvent.obtain(t0, android.os.SystemClock.uptimeMillis(), what, o.x, o.y, 0).also { it.source = android.view.InputDevice.SOURCE_TOUCHSCREEN; instr.uiAutomation.injectInputEvent(it, true); it.recycle() }
        send(android.view.MotionEvent.ACTION_DOWN, a); val n = (if (ms < 200) ms / 25 else ms / 12).toInt().coerceAtLeast(3); for (i in 1..n) { Thread.sleep(12); send(android.view.MotionEvent.ACTION_MOVE, a + (b - a) * (i / n.toFloat())) }
        if (rest > 0) { for (k in 1..(rest / 50)) { Thread.sleep(50); send(android.view.MotionEvent.ACTION_MOVE, b + Offset(k % 2f, 0f)) }; during() }
        send(android.view.MotionEvent.ACTION_UP, b); rule.waitForIdle(); Thread.sleep(900); rule.waitForIdle()
    }
    private fun book() = (1..6).joinToString("\n") { p -> (1..60).joinToString("\n") { "Part $p line $it with some more words to read" } }

    private fun paper(n: Int, of: Int?): File {
        val b = Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b); c.drawColor(android.graphics.Color.WHITE)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 60f }; c.drawText("Mietvertrag, Teil $n", 110f, 260f, p); p.textSize = 34f
        for (k in 0 until 22) c.drawText("Der Mieter zahlt die Miete im Voraus. Absatz ${n * 30 + k}", 110f, 380f + k * 52f, p)
        if (of != null) c.drawText("Seite $n von $of", 900f, 1680f, p)
        return ScanSession.newFile(ctx, "paper").also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }; b.recycle() }
    }

    /** every step: the line on the card, however askew it lies, and one sentence below; upright and lying down */
    @Test fun a_guide() {
        val l = App.activity!!.resources.configuration.locales[0].language
        fun q(w: Float, a: Float) = floatArrayOf(.5f - w / 2, .5f - w * a / 3.17f + w * .07f, .5f + w / 2, .5f - w * a / 3.17f - w * .07f, .5f + w / 2 - w * .02f, .5f + w * a / 3.17f - w * .05f, .5f - w / 2 - w * .03f, .5f + w * a / 3.17f + w * .08f)
        for (land in ways()) { turn(land); val a = if (land) 4f / 3 else 3f / 4; val strip = if (land) 58f else 78f
            for ((name1, w, s) in listOf(Triple("place", 0f, Step164.PLACE), Triple("closer", .3f, Step164.CLOSER), Triple("still", .62f, Step164.STILL), Triple("taken", .7f, Step164.TAKEN), Triple("turn", .7f, Step164.TURN), Triple("hand", 0f, Step164.TURN))) {
                val words = listOf(when (s) { Step164.PLACE -> R.string.k164_place; Step164.TURN -> R.string.scan_card_turn; Step164.CLOSER -> R.string.d158_closer; Step164.TAKEN -> R.string.d158_taken; else -> R.string.d158_still }) + (if (s == Step164.PLACE) listOf(R.string.k164_passport) else listOf(R.string.cam_tap, R.string.cam_dark, R.string.cam_bright).takeIf { s == Step164.STILL }.orEmpty())
                for ((i, word) in words.withIndex()) { val high = strip * App.activity!!.resources.configuration.fontScale.coerceIn(1f, if (land) 1.2f else 1.25f)
                    show { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF6A5340)).systemBarsPadding()) {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f).fillMaxWidth()) { CardGuide164(ScanKind.CARD, a, if (w > 0f) q(w, a) else null, s) }
                        Say164(s, androidx.compose.ui.res.stringResource(word), androidx.compose.ui.Modifier.fillMaxWidth().height(high.dp).background(androidx.compose.ui.graphics.Color.Black)) } }
                    if (s == Step164.TURN) Thread.sleep(500)
                    shot("940_${name1}${if (i > 0) i else ""}_${l}_${e(land)}"); whole("cam_hint"); whole("card_guide164")
                    val say = box("say164"); val hint = box("cam_hint"); assertTrue("$name1: $hint in $say", hint.top >= say.top - 1 && hint.bottom <= say.bottom + 1 && hint.left >= say.left && hint.right <= say.right + 1) } } }
        turn(false)
    }
    /** the camera itself: the sentence stands below the picture, nothing stands above it; "Done" is the only way out for a card without a back */
    @Test fun b_camera() {
        runCatching { instr.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.CAMERA) }
        val auto = Prefs.scanAutoCapture
        try { for (land in ways()) for (kind in listOf("CARD", "PASSPORT", "DOCUMENT")) {
            ui { App.home(); ScanSession.clear(ctx); Prefs.scanAutoCapture = kind != "PASSPORT"; Prefs.lastKind158 = kind; App.go(Screen.Scan) }; turn(land); wait("kinds158")
            tap("kinds_scan158"); wait("cameraScan"); wait("cam_hint"); Thread.sleep(3500); shot("941_camera_${kind}_${e(land)}"); whole("cam_hint"); assertTrue("cam_skip_back is gone", !has("cam_skip_back"))
            if (kind != "DOCUMENT") { val picture = box("cam_picture164"); val say = box("say164"); assertTrue("below: $say, $picture", say.top >= picture.bottom - 1); assertTrue("the picture is large: $picture", picture.height > say.height * 2.5f) } else assertTrue(!has("say164")) } }
        finally { turn(false); ui { Prefs.scanAutoCapture = auto; App.home(); ScanSession.clear(ctx) } }
    }
}
