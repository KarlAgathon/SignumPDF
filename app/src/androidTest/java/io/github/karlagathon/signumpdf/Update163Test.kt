package io.github.karlagathon.signumpdf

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
import io.github.karlagathon.signumpdf.ui.scan.CardGuide163
import io.github.karlagathon.signumpdf.ui.scan.Say163
import io.github.karlagathon.signumpdf.ui.scan.ScanKind
import io.github.karlagathon.signumpdf.ui.scan.Step163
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
class Update163Test {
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
    private fun tap(tag: String) { wait(tag); if (tag.startsWith("sb_") || tag.startsWith("scan_page_") || tag.startsWith("settings_section_") || tag.startsWith("way_")) runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }; rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.waitForIdle() }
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

    /** the camera of the emulator sees no paper: here it is about what lies over the picture and what does not any more */
    @Test fun a_camera() {
        runCatching { instr.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.CAMERA) }
        val auto = Prefs.scanAutoCapture
        try { for (land in ways()) for (kind in listOf("DOCUMENT", "CARD", "PASSPORT")) {
            ui { App.home(); ScanSession.clear(ctx); Prefs.scanAutoCapture = true; Prefs.lastKind158 = kind; App.go(Screen.Scan) }; turn(land); wait("kinds158"); shot("900_kinds_${kind}_${e(land)}"); assertTrue("no careful way", !has("kind_way158"))
            tap("kinds_scan158"); wait("cameraScan"); wait("cam_hint"); Thread.sleep(5000); shot("901_camera_${kind}_${e(land)}"); whole("cam_hint")
            for (old in listOf("cam_steps150", "cam_turn152", "after160")) assertTrue("$old is gone", !has(old)) } }
        finally { turn(false); ui { Prefs.scanAutoCapture = auto; App.home(); ScanSession.clear(ctx) } }
    }
    @Test fun b_fourPoints() {
        for (land in ways()) for (sure in ways()) { turn(land)
            show { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                androidx.compose.foundation.Canvas(androidx.compose.ui.Modifier.fillMaxSize()) { drawRect(androidx.compose.ui.graphics.Color(0xFF5A4634)); val w = size.width; val h = size.height
                    val p = listOf(Offset(w * .28f, h * .32f), Offset(w * .7f, h * .3f), Offset(w * .72f, h * .62f), Offset(w * .29f, h * .64f)); drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(p[0].x, p[0].y); for (k in 1..3) lineTo(p[k].x, p[k].y); close() }, androidx.compose.ui.graphics.Color(0xFFF2F0EA))
                    outline163(p, sure) } } }
            shot("905_${if (sure) "sure" else "looking"}_${e(land)}") }
        turn(false)
    }
    /** a letter with the same heading on every page: the same page is known again although the hand moved, another page is another page; and a slanted page is set level */
    @Test fun e_samePage() {
        io.github.karlagathon.signumpdf.scan.OpenCvScanner.initialize()
        val r = java.util.Random(5); val word = listOf("Vertrag", "Leistung", "Arbeitszeit", "Zuschlag", "Kunde", "Betrag", "Monat", "gilt", "der", "und", "nach", "wird", "Frist", "Einsatz", "Regelung", "bis")
        fun sheet(n: Int): Bitmap { val b = Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b); c.drawColor(android.graphics.Color.WHITE); val p = android.graphics.Paint(1).apply { textSize = 58f; isFakeBoldText = true }; c.drawText("NORDLICHT.PFLEGE", 620f, 170f, p); p.textSize = 27f; p.isFakeBoldText = false
            for (k in 0 until 34 - n * 3) { val s = StringBuilder(); while (s.length < 62) s.append(word[r.nextInt(word.size)]).append(' '); c.drawText(s.toString(), 120f, 280f + k * (40f + n), p) }; return b }
        fun view(b: Bitmap, dx: Float, dy: Float, turn: Float, size: Float, light: Int): IntArray { val o = Bitmap.createBitmap(720, 960, Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(o); c.drawColor(0xFF3A2C22.toInt()); val m = android.graphics.Matrix(); val k = 600f * size / b.width
            m.postTranslate(-b.width / 2f, -b.height / 2f); m.postScale(k, k); m.postRotate(turn); m.postTranslate(360f + dx, 480f + dy); c.drawBitmap(b, m, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)); val px = IntArray(720 * 960).also { o.getPixels(it, 0, 720, 0, 0, 720, 960) }
            return IntArray(px.size) { ((android.graphics.Color.green(px[it]) * light / 255) + r.nextInt(7) - 3).coerceIn(0, 255) } }
        val s = io.github.karlagathon.signumpdf.scan.SameView163; val pages = (0..3).map { sheet(it) }; val first = pages.map { view(it, 0f, 0f, 0f, 1f, 165) }
        for (k in 0..3) { val t0 = android.os.SystemClock.elapsedRealtime(); val same = s.fields(first[k], view(pages[k], 28f, -22f, 2f, 1.03f, 180), 720, 960); val ms = android.os.SystemClock.elapsedRealtime() - t0; val other = (0..3).filter { it != k }.maxOf { s.fields(first[k], view(pages[it], 10f, 8f, 1f, 1f, 165), 720, 960) }
            println("S154 same page $same other $other in $ms ms"); assertTrue("same page: $same", same >= s.FIELDS); assertTrue("other page: $other", other < s.FIELDS) }
        // slanted: on a table, the crop goes along another edge than the lines
        val photo = Bitmap.createBitmap(1700, 2300, Bitmap.Config.ARGB_8888); android.graphics.Canvas(photo).apply { drawColor(0xFF3A2C22.toInt()); val m = android.graphics.Matrix(); m.setPolyToPoly(floatArrayOf(0f, 0f, 1240f, 0f, 1240f, 1754f, 0f, 1754f), 0, floatArrayOf(230f, 240f, 1450f, 300f, 1470f, 2060f, 220f, 2030f), 0, 4); drawBitmap(pages[0], m, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)) }
        val f = ScanSession.newFile(ctx, "slanted"); f.outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, 93, it) }
        fun q(vararg v: Float) = FloatArray(8) { v[it] / if (it % 2 == 0) 1700f else 2300f }
        val straight = q(230f, 240f, 1450f, 300f, 1470f, 2060f, 220f, 2030f); val bad = q(230f, 300f, 1450f, 240f, 1470f, 2060f, 220f, 2030f)
        val good = io.github.karlagathon.signumpdf.ui.scan.levelText163(f, bad); assertTrue("${good.toList()}", good[1] < bad[1] - .008f && good[3] > bad[3] + .008f); val left = io.github.karlagathon.signumpdf.ui.scan.levelText163(f, straight); assertTrue("a level page is left alone: ${left.toList()}", left.contentEquals(straight))
        for ((n, c) in listOf("before" to bad, "after" to good)) io.github.karlagathon.signumpdf.scan.Perspective.warp(photo, c).let { b -> File(ctx.filesDir, "screens").apply { mkdirs() }.resolve("930_level_$n.png").outputStream().use { o -> Bitmap.createScaledBitmap(b, 600, b.height * 600 / b.width, true).compress(Bitmap.CompressFormat.PNG, 100, o) } }
        f.delete()
    }
    /** every step of the guide with the sentence of the camera, upright and lying down */
    @Test fun d_guide() {
        val l = App.activity!!.resources.configuration.locales[0].language
        fun q(w: Float, a: Float) = floatArrayOf(.5f - w / 2, .5f - w * a / 3.17f, .5f + w / 2, .5f - w * a / 3.17f, .5f + w / 2, .5f + w * a / 3.17f, .5f - w / 2, .5f + w * a / 3.17f)
        for (land in ways()) { turn(land); val a = if (land) 4f / 3 else 3f / 4
            for ((name1, w, s) in listOf(Triple("place", 0f, Step163.PLACE), Triple("closer", .3f, Step163.CLOSER), Triple("still", .55f, Step163.STILL), Triple("sure", .7f, Step163.SURE), Triple("turn", 0f, Step163.TURN))) {
                show { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF6A5340))) {
                    val b = if (w > 0f) q(w, a) else null
                    CardGuide163(ScanKind.CARD, a, b, s)
                    Say163(s, androidx.compose.ui.res.stringResource(when (s) { Step163.PLACE -> R.string.d158_place; Step163.TURN -> R.string.scan_card_turn; Step163.CLOSER -> R.string.d158_closer; else -> R.string.d158_still }), false, false,
                        androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.TopCenter).padding(14.dp)) } }
                shot("920_${name1}_${l}_${e(land)}"); whole("cam_hint"); whole("card_guide163") } }
        turn(false)
    }
    /** owner's video: yellow stains and pale letters in the small pictures. A page with a warm shadow, as it lies under a lamp */
    @Test fun c_smallPictures() {
        val f = paper(1, null); val b = android.graphics.BitmapFactory.decodeFile(f.path).copy(Bitmap.Config.ARGB_8888, true); val w = b.width; val h = b.height; val px = IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h) }
        for (y in 0 until h) for (x in 0 until w) { val c = px[y * w + x]; val d = kotlin.math.hypot((x - w * .1f) / w, (y - h * .95f) / h); val s = (d / .55f).coerceIn(0f, 1f).let { .45f + .55f * it * it * (3 - 2 * it) }; val warm = 1f - (1f - s) * .28f
            px[y * w + x] = android.graphics.Color.rgb((android.graphics.Color.red(c) * s * .95f).toInt(), (android.graphics.Color.green(c) * s * .91f * (1f - (1f - warm) / 2)).toInt(), (android.graphics.Color.blue(c) * s * .8f * warm).toInt()) }
        b.setPixels(px, 0, w, 0, 0, w, h); f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        val page = io.github.karlagathon.signumpdf.ui.scan.ScanPage(f, filter = io.github.karlagathon.signumpdf.scan.ScanFilter.WHITEBOARD, recipe = 1)
        fun stained(p: Bitmap): Float { val q = IntArray(p.width * p.height).also { p.getPixels(it, 0, p.width, 0, 0, p.width, p.height) }; return q.count { android.graphics.Color.red(it) - android.graphics.Color.blue(it) > 30 } * 100f / q.size }
        val whole = stained(io.github.karlagathon.signumpdf.ui.scan.renderScanPage(page)!!.bitmap)
        for (side in listOf(200, 320, 700)) { val old = io.github.karlagathon.signumpdf.ui.scan.renderScanPage(page, side)!!.bitmap; val now = io.github.karlagathon.signumpdf.ui.scan.smallPicture163(page, side)!!
            for ((n, p) in listOf("old" to old, "now" to now)) File(ctx.filesDir, "screens").apply { mkdirs() }.resolve("910_${side}_$n.png").outputStream().use { p.compress(Bitmap.CompressFormat.PNG, 100, it) }
            println("S154 stains $side: before ${stained(old)} now ${stained(now)} page $whole"); assertEquals(side, maxOf(now.width, now.height)); assertTrue("$side: ${stained(now)} % stained, page $whole %", stained(now) <= whole + .6f) }
    }
}
