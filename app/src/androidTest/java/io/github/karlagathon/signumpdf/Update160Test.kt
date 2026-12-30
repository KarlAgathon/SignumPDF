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
import androidx.compose.ui.test.performTextReplacement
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.ui.scan.*
import io.github.karlagathon.signumpdf.scan.ScanSession
import io.github.karlagathon.signumpdf.ui.WsMode
import io.github.karlagathon.signumpdf.ui.theme.SignumTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File

/** 1.6.0: choosing the kind, one row of tools, Crop, Save in one touch, Saved with the exact place, the picture after a shot, Settings by kind. Made-up papers only. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Update160Test {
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

    private fun has(tag: String) = rule.has180(tag)
    private fun wait(tag: String, ms: Long = 40_000) = try { rule.waitUntil(ms) { rule.bring180(tag) } } catch (e: Throwable) { raw("FAIL_wait_$tag"); throw AssertionError("$tag not shown, top=${App.top}", e) }
    private fun tap(tag: String) { if (rule.did180(tag)) return; wait(tag); if (tag.startsWith("sb_") || tag.startsWith("scan_page_") || tag.startsWith("settings_section_") || tag.startsWith("way_")) runCatching { rule.onNodeWithTag(rule.real180(tag), useUnmergedTree = true).performScrollTo() }; rule.onNodeWithTag(rule.real180(tag), useUnmergedTree = true).performClick(); rule.waitForIdle() }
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
    private fun box(tag: String, n: Int = 0) = rule.onAllNodesWithTag(rule.real180(tag), useUnmergedTree = true).fetchSemanticsNodes()[n].boundsInWindow
    private val name get() = if (ctx.resources.configuration.smallestScreenWidthDp >= 600) "tab" else if (ctx.resources.configuration.fontScale > 1.2f) "big" else "phone"
    private fun view() = App.activity!!.window.decorView

    private val folder get() = File(ctx.filesDir, "documents/Papers").apply { mkdirs() }
    @org.junit.After fun clean() { runCatching { ui { ScanSession.clear(ctx); Prefs.recents.filter { it.uri.startsWith("file") }.forEach { Prefs.removeRecent(it.uri) }; Prefs.saveMore160 = false; Prefs.saveAsk160 = false; listOf("K163_CARD", "CARD_FAST", "DOCUMENT", "BOOK").forEach { k -> Prefs.setAfter160(k, afterDefault160(k)) } }; folder.deleteRecursively() } }
    private fun all(tag: String) = rule.onAllNodesWithTag(rule.real180(tag), useUnmergedTree = true).fetchSemanticsNodes()
    /** nothing is cut, and nothing hangs out of the screen */
    private fun whole(tag: String) { wait(tag); val v = App.activity!!.window.decorView; all(tag).forEach { n -> val b = n.boundsInWindow; assertTrue("$tag is cut: $b of ${n.size}", b.width >= n.size.width - 2 && b.height >= n.size.height - 2 && b.right <= v.width + 1 && b.bottom <= v.height + 1) } }
    private fun gone(tag: String) = rule.waitUntil(15_000) { !has(tag) }
    private fun e(land: Boolean) = name + if (land) "_land" else ""
    private fun textOf(x: androidx.compose.ui.semantics.SemanticsNode): String {
        val own = x.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty()
        return own + " " + x.children.joinToString(" ") { textOf(it) }
    }
    private fun words(tag: String): String { val n = all(tag).first(); return rule.runOnIdle { textOf(n) } }
    private var shows = 0
    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) { val n = ++shows; ui { (App.activity as androidx.activity.ComponentActivity).setContent { SignumTheme { androidx.compose.runtime.key(n) { content() } } } }; Thread.sleep(800); rule.waitForIdle() }

    private fun paper(n: Int, of: Int?): File {
        val b = Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b); c.drawColor(android.graphics.Color.WHITE)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 60f }; c.drawText("Mietvertrag, Teil $n", 110f, 260f, p); p.textSize = 34f
        for (k in 0 until 22) c.drawText("Der Mieter zahlt die Miete im Voraus. Absatz ${n * 30 + k}", 110f, 380f + k * 52f, p)
        if (of != null) c.drawText("Seite $n von $of", 900f, 1680f, p)
        return ScanSession.newFile(ctx, "paper").also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }; b.recycle() }
    }
    private fun scan(numbers: List<Int>, of: Int?) { ui { ScanSession.clear(ctx) }; val f = numbers.map { paper(it, of) }; ScanSession.save(ctx, f.map { ScanSession.Page(it.absolutePath, filter = "ORIGINAL") }, io.github.karlagathon.signumpdf.scan.ScannerProvider.SIGNUM)
        ui { App.home(); App.go(Screen.Scan) }; wait("scan_expand_preview"); Thread.sleep(1500); rule.waitForIdle() }


    private fun keys() = ui { ctx.getSystemService(android.view.inputmethod.InputMethodManager::class.java).hideSoftInputFromWindow(view().windowToken, 0) }
    /** real time and the clock of the Compose test together */
    private fun pass(ms: Long) { val end = android.os.SystemClock.uptimeMillis() + ms; while (android.os.SystemClock.uptimeMillis() < end) { rule.mainClock.advanceTimeBy(50); Thread.sleep(50) }; rule.waitForIdle() }
    private fun ways() = listOf(false, true)
    private fun card(front: Boolean): Bitmap { val b = Bitmap.createBitmap(1600, 1008, Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b); val p = android.graphics.Paint(3); c.drawColor(0xFFDCE8EE.toInt()); p.color = 0xFF9AA7B0.toInt(); if (front) c.drawRect(90f, 220f, 480f, 760f, p)
        p.color = 0xFF16202A.toInt(); p.textSize = 84f; c.drawText(if (front) "MUSTERKARTE" else "RUECKSEITE", 560f, 190f, p); p.textSize = 52f; listOf("Name  Mustermann", "Vorname  Erika", "Nummer  0000 0000 00", "Nur ein Muster").forEachIndexed { k, s -> c.drawText(s, 560f, 340f + k * 120f, p) }; return b }
    private fun cardFile(front: Boolean) = ScanSession.newFile(ctx, "card").also { f -> f.outputStream().use { card(front).compress(Bitmap.CompressFormat.JPEG, 95, it) } }
    /** one finger on the entry of a row, rolled into sight first */
    private fun tool(key: String, tag: String = "scan149_tool_$key") { wait("scan149_tools"); runCatching { val rows = rule.onAllNodesWithTag("scan149_tools", useUnmergedTree = true); rows[rows.fetchSemanticsNodes().size - 1].performScrollToKey(key) }; runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }; rule.waitForIdle(); tap(tag); Thread.sleep(500) }
    /** all names of the row stand in one line */
    private fun oneLine() { val r = all("scan149_tools").last().boundsInWindow; assertTrue("one row: $r", r.height < 190 * ctx.resources.displayMetrics.density) }

    @Test fun a_kinds() {
        runCatching { instr.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.CAMERA) }
        for (land in ways()) { ui { ScanSession.clear(ctx); Prefs.lastKind158 = "DOCUMENT"; App.home() }; turn(land); ui { App.go(Screen.Scan) }; wait("kinds158"); Thread.sleep(900); shot("600_kinds_${e(land)}")
            for (t in listOf("kinds_prev160", "kinds_next160", "kinds_scan158", "kinds_close158")) whole(t)
            fun now() = all("kind_now158").first().let { n -> rule.runOnIdle { n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription).toString() } }
            val first = now(); tap("kinds_next160"); Thread.sleep(900); rule.waitForIdle(); val second = now(); assertTrue("$first → $second", first != second); shot("601_next_${e(land)}"); tap("kinds_prev160"); Thread.sleep(900); rule.waitForIdle(); assertEquals(first, now())
            // the dimmed neighbour can be touched as well
            val v = view(); if (!land) { finger(Offset(v.width * .06f, box("kind_now158").center.y)); Thread.sleep(900); assertTrue(first != now()) } }
        turn(false)
    }

    @Test fun b_oneRow() {
        scan(listOf(1, 2, 3), null)
        for (land in ways()) { turn(land); wait("scan_expand_preview"); Thread.sleep(1200); val page = box("scan_expand_preview"); shot("610_tools_${e(land)}"); oneLine(); for (t in listOf("scan_review_share", "scan_finish", "scan_continue")) whole(t)
            assertTrue("Save is the biggest", box("scan_finish").height >= box("scan_review_share").height)
            for (k in listOf("filter", "crop", "rotate", "format", "pages", "sign")) { tool(k); wait("scan149_panel"); shot("611_${k}_${e(land)}"); oneLine()
                // 1.6.2: while signing the page is larger
                if (k != "sign" && !(land && name != "tab")) assertEquals("the page keeps its size with $k", page.height, box("scan_expand_preview").height, 2f); back(); wait("scan160_area") } }
        turn(false); tool("filter"); tool("adjust"); wait("scan149_brightness_plus"); tap("scan149_brightness_plus"); Thread.sleep(800); assertEquals(10, ScanSession.load(ctx)[0].brightness); shot("612_light_$name"); back(); wait("scan149_panel"); back(); wait("scan160_area")
        tool("format"); tool("margin"); shot("613_margin_$name"); back(); back(); wait("scan160_area"); tool("pages"); tool("duplicate"); rule.waitUntil(15_000) { ScanSession.load(ctx).size == 4 }
        tool("remove"); wait("scan149_panel"); shot("614_remove_$name"); back(); back(); wait("scan160_area")
    }

    /** a tool of Crop that stands behind More */
    private fun cropTool(tag: String) { if (!has("crop_tools")) tap("crop_more"); wait("crop_tools"); runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }; tap(tag); Thread.sleep(400) }
    /** 1.8.2: one low row, the other tools behind More, whole sides that can be moved */
    @Test fun c_crop() {
        scan(listOf(1), null)
        for (land in ways()) { turn(land); tool("crop"); wait("scan_crop"); wait("corner_0"); Thread.sleep(1500); shot("620_crop_${e(land)}"); val row = listOf("crop_cancel", "crop_find", "crop_ratio", "crop_free", "crop_more", "crop_apply"); for (t in row) whole(t)
            for (i in row.indices) for (k in i + 1 until row.size) assertTrue("${row[i]} lies on ${row[k]}", !box(row[i]).deflate(1f).overlaps(box(row[k]).deflate(1f)))
            tap("crop_more"); wait("crop_tools"); Thread.sleep(500); for (t in listOf("crop_whole", "crop_a4", "crop_hide")) whole(t); shot("620b_more_${e(land)}"); val panel = box("crop_tools"); for (k in 0..3) assertTrue("corner $k under the panel", !panel.contains(box("corner_$k").center))
            val a = box("corner_0"); val d = box("corner_2"); cropTool("crop_straighten"); wait("crop_tilt"); shot("621_straighten_${e(land)}"); assertEquals("the picture stays where it is", a.center.x, box("corner_0").center.x, 2f); assertEquals(d.center.y, box("corner_2").center.y, 2f)
            cropTool("crop_zoom"); shot("621b_zoom_${e(land)}"); assertTrue("Zoom keeps the panel", has("crop_tools")); cropTool("crop_square"); gone("crop_tools"); shot("622_square_${e(land)}"); cropTool("crop_whole"); tap("crop_free"); Thread.sleep(400)
            for (k in 0..3) { val was = box("side_$k").center; val n = rule.onNodeWithTag("side_$k", useUnmergedTree = true); val dx = when (k) { 1 -> -90f; 3 -> 90f; else -> 0f }; val dy = when (k) { 0 -> 90f; 2 -> -90f; else -> 0f }
                n.performTouchInput { down(center); moveBy(androidx.compose.ui.geometry.Offset(dx / 2, dy / 2)); moveBy(androidx.compose.ui.geometry.Offset(dx, dy)) }; rule.waitForIdle(); val now = box("side_$k").center; n.performTouchInput { up() }; rule.waitForIdle(); Thread.sleep(300)
                assertTrue("side $k moved: $was $now", kotlin.math.abs(now.x - was.x) + kotlin.math.abs(now.y - was.y) > 40f) }
            assertEquals("the sides stay straight", box("corner_0").center.y, box("corner_1").center.y, 2f); shot("622b_sides_${e(land)}"); tap("crop_cancel"); gone("scan_crop") }
        turn(false)
    }

    /** 1.8.1 (Leo): see-through corners; the held one is enlarged above the finger, at the top beside it */
    @Test fun c2_loupe181() {
        scan(listOf(1), null)
        for (land in ways()) { turn(land); tool("crop"); wait("scan_crop"); wait("corner_0"); Thread.sleep(1200); cropTool("crop_whole"); tap("crop_free"); Thread.sleep(400)
            for (k in 0..3) { val n = rule.onNodeWithTag("corner_$k", useUnmergedTree = true); val dx = if (k == 0 || k == 3) 70f else -70f; val dy = if (k < 2) 90f else -90f
                n.performTouchInput { down(center); moveBy(androidx.compose.ui.geometry.Offset(dx / 2, dy / 2)); moveBy(androidx.compose.ui.geometry.Offset(dx, dy)) }; rule.waitForIdle(); wait("crop_loupe"); shot("623_loupe${k}_${e(land)}"); n.performTouchInput { up() }; gone("crop_loupe") }
            shot("624_corners_${e(land)}"); tap("crop_cancel"); gone("scan_crop") }
        turn(false)
    }

    private val frame186 = floatArrayOf(.10f, .152f, .90f, .148f, .905f, .85f, .095f, .853f)
    /** a paper with an orange stripe along its top on a brown table, like the letter of an insurance; made up */
    private fun stripe186(): File { val w = 2250; val h = 3000; val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val r = java.util.Random(3); val row = IntArray(w)
        for (y in 0 until h) { for (x in 0 until w) { val v = r.nextInt(14) + (if (x / 90 % 2 == 0) 6 else 0); row[x] = android.graphics.Color.rgb(74 + v, 50 + v, 30 + v) }; b.setPixels(row, 0, w, 0, y, w, 1) }
        val c = android.graphics.Canvas(b); val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); fun at(k: Int, down: Float = 0f): Pair<Float, Float> { val n = if (k == 0) 3 else 2; return (frame186[k * 2] + (frame186[n * 2] - frame186[k * 2]) * down) * w to (frame186[k * 2 + 1] + (frame186[n * 2 + 1] - frame186[k * 2 + 1]) * down) * h }
        fun part(q: List<Pair<Float, Float>>, colour: Int) { p.color = colour; c.drawPath(android.graphics.Path().apply { moveTo(q[0].first, q[0].second); q.drop(1).forEach { lineTo(it.first, it.second) }; close() }, p) }
        part(listOf(at(0), at(1), frame186[4] * w to frame186[5] * h, frame186[6] * w to frame186[7] * h), 0xFFE9EAEC.toInt()); part(listOf(at(0), at(1), at(1, .022f), at(0, .022f)), 0xFFD8714C.toInt())
        p.color = 0xFF202022.toInt(); p.textSize = 52f; for (k in 0 until 24) c.drawText("Sample insurance, line ${k + 1} of this letter", w * .18f, h * .24f + k * 74f, p)
        return ScanSession.newFile(ctx, "stripe").also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 94, it) }; b.recycle() } }
    /** how much of the uppermost percent of the page is orange */
    private fun orange186(b: Bitmap): Float { var n = 0; var all = 0; val y = (b.height * .010f).toInt(); for (x in b.width / 20 until b.width * 19 / 20 step 3) { val v = b.getPixel(x, y); all++; if (android.graphics.Color.red(v) > 140 && android.graphics.Color.red(v) - android.graphics.Color.blue(v) > 45 && android.graphics.Color.red(v) - android.graphics.Color.green(v) > 20) n++ }; return n / all.toFloat() }
    private fun say186(t: String) { android.util.Log.i("SIGNUMTEST", t); File(File(ctx.filesDir, "screens").apply { mkdirs() }, "crop186.txt").appendText("$t\n") }

    /** 1.8.6 (owner 30.12.2026): what the user cut is what he gets, with every look; what Signum cuts by itself stays as it was */
    @Test fun m_userCrop() { val f = stripe186(); assertTrue(io.github.karlagathon.signumpdf.scan.OpenCvScanner.initialize()); val bad = ArrayList<String>(); val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
        val base = ScanPage(f, crop = frame186.copyOf(), recipe = 1, filter = io.github.karlagathon.signumpdf.scan.ScanFilter.ORIGINAL); val plain = renderScanPage(base)!!.bitmap; assertTrue("the photo has it", orange186(plain) > .9f)
        for (look in io.github.karlagathon.signumpdf.scan.ScanFilter.documentOrder.filter { it.name != "SIGNUM_D" }) for (turned in listOf(0, 180)) { val auto = renderScanPage(base.copy(filter = look, rotation = turned))!!.bitmap; val own = renderScanPage(base.copy(filter = look, rotation = turned, own = true))!!.bitmap
            say186("${look.name} $turned: photo ${plain.width}x${plain.height}, by itself ${auto.width}x${auto.height}, by hand ${own.width}x${own.height}, orange by itself ${orange186(auto)}, by hand ${if (turned == 0) orange186(own) else -1f}")
            if (own.width != plain.width || own.height != plain.height) bad += "${look.name} $turned cut something"
            if (turned == 0 && look.name in listOf("SIGNUM_D3", "SIGNUM_D2", "AUTO", "SMART_BW") && orange186(own) < .8f) bad += "${look.name} lost the stripe: ${orange186(own)}"
            if (turned == 0 && look.name == "SIGNUM_D3") { for ((n, b) in listOf("itself" to auto, "hand" to own)) File(dir, "700_by_$n.png").outputStream().use { Bitmap.createScaledBitmap(b, 700, 700 * b.height / b.width, true).compress(Bitmap.CompressFormat.PNG, 100, it) } } }
        // the finished PDF
        val pdf = File(ctx.cacheDir, "crop186.pdf"); writeScanPdf(listOf(base.copy(filter = io.github.karlagathon.signumpdf.scan.ScanFilter.SIGNUM_D3, own = true)), pdf, PdfTools.PageLayout(paper = PdfTools.Paper.FIT, marginPt = 0f))
        val g = io.github.karlagathon.signumpdf.pdf.PdfEngine.geoms(pdf)[0]; val r = io.github.karlagathon.signumpdf.pdf.PageRenderer(pdf); val shown = try { r.renderBlocking(0, 900, (900 * g.height / g.width).toInt())!! } finally { r.close() }
        File(dir, "702_pdf.png").outputStream().use { shown.compress(Bitmap.CompressFormat.PNG, 100, it) }; if (orange186(shown) < .8f) bad += "the PDF lost the stripe: ${orange186(shown)}"; pdf.delete()
        assertTrue(bad.joinToString("; "), bad.isEmpty()) }

    /** the same with the finger: Crop, check mark, and once more with a corner pulled; and it is still so after the app was away */
    @Test fun m2_cropStays() { ui { ScanSession.clear(ctx) }; val f = stripe186(); ScanSession.save(ctx, listOf(ScanSession.Page(f.absolutePath, crop = frame186.copyOf(), filter = "SIGNUM_D3", recipe = 1)), io.github.karlagathon.signumpdf.scan.ScannerProvider.SIGNUM)
        ui { App.home(); App.go(Screen.Scan) }; wait("scan_expand_preview"); Thread.sleep(4000); rule.waitForIdle(); shot("710_before_$name"); assertTrue(!ScanSession.load(ctx)[0].own)
        tool("crop"); wait("corner_0"); Thread.sleep(1500); shot("711_crop_$name"); tap("crop_apply"); gone("scan_crop"); rule.waitUntil(15_000) { ScanSession.load(ctx)[0].own }; Thread.sleep(4000); shot("712_after_$name")
        tool("crop"); wait("corner_2"); Thread.sleep(1200); rule.onNodeWithTag("corner_2", useUnmergedTree = true).performTouchInput { down(center); moveBy(Offset(-20f, -20f)); moveBy(Offset(-20f, -20f)) }; rule.waitForIdle(); rule.onNodeWithTag("scan_crop", useUnmergedTree = true).performTouchInput { up() }; rule.waitForIdle(); tap("crop_apply"); gone("scan_crop")
        rule.waitUntil(15_000) { ScanSession.load(ctx)[0].let { it.own && it.crop[4] < frame186[4] - .002f } }; Thread.sleep(3000); shot("713_pulled_$name")
        ui { App.home() }; Thread.sleep(1000); ui { App.go(Screen.Scan) }; wait("scan_expand_preview"); Thread.sleep(3500); assertTrue("kept", ScanSession.load(ctx)[0].own); shot("714_again_$name") }

    /** 1.8.6: the page on the screen itself follows the crop, without leaving the scanner; how long it takes is written down */
    @Test fun m3_cropShows() { ui { ScanSession.clear(ctx) }; val f = stripe186(); ScanSession.save(ctx, listOf(ScanSession.Page(f.absolutePath, crop = frame186.copyOf(), filter = "SIGNUM_D3", recipe = 1)), io.github.karlagathon.signumpdf.scan.ScannerProvider.SIGNUM)
        fun seen(): Float { rule.waitForIdle(); val b = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()?.copy(Bitmap.Config.ARGB_8888, false) ?: return -1f; val x = b.width / 2; var n = 0; for (y in b.height / 20 until b.height * 2 / 3) { val v = b.getPixel(x, y); if (android.graphics.Color.red(v) > 150 && android.graphics.Color.red(v) - android.graphics.Color.blue(v) > 90 && android.graphics.Color.green(v) < 130) n++ }; b.recycle(); return n.toFloat() }
        fun until(what: String, good: () -> Boolean) { val t = System.currentTimeMillis(); while (!good() && System.currentTimeMillis() - t < 120_000) Thread.sleep(250); say186("$what after ${System.currentTimeMillis() - t} ms, orange rows ${seen()}"); assertTrue(what, good()) }
        for (k in 1..2) { val t = System.currentTimeMillis(); renderScanPage(ScanPage(f, crop = frame186.copyOf(), recipe = 1, filter = io.github.karlagathon.signumpdf.scan.ScanFilter.SIGNUM_D3, own = k == 2))!!; say186("one full picture ${System.currentTimeMillis() - t} ms") }
        ui { App.home(); App.go(Screen.Scan) }; wait("scan_expand_preview"); say186("before: orange rows ${seen()}"); shot("720_before_$name")
        tool("crop"); wait("corner_0"); Thread.sleep(1500); tap("crop_apply"); gone("scan_crop"); try { until("the stripe is there") { seen() >= 5f } } finally { shot("721_after_$name") } }

    @Test fun d_saveInOneTouch() {
        val dir = io.github.karlagathon.signumpdf.io.SaveHere160.folder(io.github.karlagathon.signumpdf.io.SavePlace178.own("", true, "DOCUMENT")); val stem = "Test paper ${System.currentTimeMillis() % 100000}"
        scan(listOf(1, 2), null); tap("scan_finish"); if (has("where159")) tap("where159_new"); wait("scan_save_sheet"); Thread.sleep(1500); shot("630_save_$name"); whole("scan_ready_save"); assertTrue(!has("scan_fmt_pdf"))
        turn(true); shot("631_save_${name}_land"); whole("scan_ready_save"); tap("scan160_more"); wait("scan_fmt_pdf"); Thread.sleep(1500); shot("632_more_${name}_land"); turn(false); shot("633_more_$name")
        // 1.6.6: the options stay behind their icon and are not remembered as open
        for (f in listOf("pdf", "jpg", "png", "docx", "pptx")) { wait("scan_fmt_$f"); val b = box("scan_fmt_$f"); assertTrue(b.width > 40) }
        back(); wait("scan160_name_card"); tap("scan160_name_card"); rule.onNodeWithTag("scan160_name", useUnmergedTree = true).performTextReplacement(stem); rule.waitForIdle(); keys(); Thread.sleep(800); tap("scan_ready_save"); wait("scan167_done", 90_000); Thread.sleep(1500); shot("634_saved_$name")
        // 1.6.7: after Save the same screen stays; Done goes Home
        val f = File(dir, "$stem.pdf"); assertTrue("really there: $f", f.isFile && f.length() > 1000)
        for (t in listOf("scan166_share", "scan167_done")) whole(t); turn(true); for (t in listOf("scan166_share", "scan167_done")) whole(t); shot("635_saved_${name}_land"); turn(false)
        tap("scan167_done"); wait("home_fresh160"); shot("636_home_$name"); assertEquals(f.absolutePath, Prefs.recents.first().path); assertEquals(0, ScanSession.load(ctx).size)
        // the same name again is never written over; and every kind of file really arrives
        for ((x, n) in listOf("pdf" to "$stem (2).pdf", "jpg" to "$stem-1.jpg", "docx" to "$stem.docx", "pptx" to "$stem.pptx", "png" to "$stem-2.png")) { scan(listOf(1, 2), null); tap("scan_finish"); if (has("where159")) tap("where159_new"); wait("scan160_more"); if (!has("scan_fmt_$x")) tap("scan160_more"); tap("scan_fmt_$x")
            back(); wait("scan160_name_card"); tap("scan160_name_card"); rule.onNodeWithTag("scan160_name", useUnmergedTree = true).performTextReplacement(stem); rule.waitForIdle(); keys(); Thread.sleep(800); if (x == "docx") shot("637_word_$name"); tap("scan_ready_save"); wait("scan167_done", 120_000); Thread.sleep(700); assertTrue("$n is there: ${dir.list()?.toList()}", File(dir, n).length() > 500); if (x == "jpg") shot("638_saved_jpg_$name")
            tap("scan167_done"); rule.waitUntil(10_000) { App.top == Screen.Home }; if (x == "pdf") wait("home_fresh160"); ui { App.home() } }
        dir.listFiles().orEmpty().filter { it.name.startsWith(stem) }.forEach { it.delete() }
    }

    @Test fun e_afterTheShot() {
        for (land in ways()) { turn(land); var went = 0; var again = 0; var done = 0; val pic = card(true)
            show { AfterView160(Shot160("x", false, ScanKind.CARD, Next160.TURN, false, 3), pic, { again++ }, { went++ }, { done++ }) }
            wait("after160_picture"); shot("640_after_${e(land)}"); assertTrue(words("after160_number"), words("after160_number").trim().first() in "123"); whole("after160_zoom"); for (t in listOf("after160_retake", "after160_next", "after160_done")) whole(t); pass(4200); assertEquals("goes on by itself", 1, went)
            show { AfterView160(Shot160("y", false, ScanKind.CARD, Next160.TURN, false, 3), pic, { again++ }, { went++ }, { done++ }) }
            wait("after160_picture"); finger(box("after160_view").center); wait("after160_whole"); pass(4200); assertEquals("touched: it waits", 1, went); shot("641_large_${e(land)}"); tap("after160_whole"); Thread.sleep(400); assertTrue(!has("after160_whole")); shot("642_calm_${e(land)}")
            tap("after160_retake"); tap("after160_done"); assertEquals(1 to 1, again to done)
            show { AfterView160(Shot160("z", true, ScanKind.CARD, Next160.LAST, true, -1), card(false), { again++ }, { went++ }, { done++ }) }; wait("after160_picture"); pass(2500); shot("643_back_${e(land)}"); assertEquals(1, went); tap("after160_done"); assertEquals(2, done)
            show { AfterView160(Shot160("d", false, ScanKind.DOCUMENT, Next160.MORE, false, 5), Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }, { again++ }, { went++ }, { done++ }) }; wait("after160_picture"); shot("644_page_${e(land)}") }
        turn(false)
        // the finished side is as sharp as the scan
        val f = cardFile(true); val page = ScanPage(f, crop = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f), kind = ScanKind.CARD, recipe = 1); assertTrue(afterPicture160(page, false)!!.width >= 1200)
    }

    @Test fun f_settings() {
        for (land in ways()) { ui { App.home() }; Thread.sleep(600); rule.waitForIdle(); turn(land); ui { App.go(Screen.Settings) }; Thread.sleep(800); val e = e(land); runCatching { rule.onNodeWithTag("settings_section_${R.string.nav_scan}", useUnmergedTree = true).performScrollTo() }; tap("settings_section_${R.string.nav_scan}"); wait("scan_page_card"); Thread.sleep(700); shot("650_scanning_$e")
            val tiles = listOf("card", "passport", "document", "book", "business", "whiteboard").map { box("scan_page_$it") }; assertTrue("all the same size: ${tiles.map { it.width to it.height }}", tiles.all { kotlin.math.abs(it.width - tiles[0].width) < 3 })
            tap("scanner_dropdown"); wait("scanner_option_google"); shot("651_main_$e"); tap("scanner_option_signum"); gone("scanner_option_google")
            for (p in listOf("card", "passport", "document", "book", "business", "whiteboard", "shake", "sound", "folder")) { tap("scan_page_$p"); Thread.sleep(500); shot("652_${p}_$e")
                if (p == "card") { wait("after160_2"); tap("after160_2"); Thread.sleep(300); assertTrue(words("after160_text"), "3" in words("after160_text")); runCatching { rule.onNodeWithTag("after160_3", useUnmergedTree = true).performScrollTo() }; tap("after160_3"); assertEquals(5, Prefs.after160("K163_CARD")); shot("653_five_$e")
                    val a = box("after160_3"); val b = box("after160_0"); finger(Offset(a.center.x, a.top + a.height * .3f), Offset(b.center.x, a.top + a.height * .3f)); assertEquals("drawn to Off", 0, Prefs.after160("K163_CARD")); tap("after160_4"); assertEquals(-1, Prefs.after160("K163_CARD")); tap("after160_2"); ui { Prefs.setAfter160("K163_CARD", 0) } }
                if (p == "book") { tap("book_choice_whole"); assertEquals("whole", Prefs.scanBookChoice); tap("book_choice_both") }
                if (p == "document") { runCatching { rule.onNodeWithTag("start_filter_document_original", useUnmergedTree = true).performScrollTo() }; tap("start_filter_document_original"); assertEquals("ORIGINAL", Prefs.scanStartFilter("DOCUMENT"));
                    runCatching { rule.onNodeWithTag("start_paper_A4", useUnmergedTree = true).performScrollTo() }; tap("start_paper_A4"); assertEquals("A4", Prefs.scanPaper); runCatching { rule.onNodeWithTag("start_margin_0", useUnmergedTree = true).performScrollTo() }; tap("start_margin_0"); assertEquals(0f, Prefs.scanMargin, .1f); shot("655_paper_$e"); tap("start_margin_24"); ui { Prefs.startPaper160 = "FIT" } }
                back(); wait("scan_page_card"); if (p == "document") { shot("654_chosen_$e"); ui { Prefs.setScanStartFilter("DOCUMENT", Prefs.startLook160("DOCUMENT")) } } } }
        turn(false)
    }

    @Test fun g_card() {
        ui { ScanSession.clear(ctx) }; ScanSession.save(ctx, listOf(ScanSession.Page(cardFile(true).absolutePath, kind = "CARD", back = cardFile(false).absolutePath)), io.github.karlagathon.signumpdf.scan.ScannerProvider.SIGNUM); ui { App.home(); App.go(Screen.Scan) }; wait("scan_id_tab_1"); Thread.sleep(2500)
        for (land in ways()) { turn(land); Thread.sleep(1500); shot("660_card_${e(land)}"); oneLine(); tap("scan_id_tab_1"); Thread.sleep(1500); shot("661_front_${e(land)}"); tap("scan_id_tab_0") }; turn(false)
    }

    /** the gold button takes a picture although "takes by itself" is on (owner 23.12.2026) */
    @Test fun h_theButtonAlwaysTakes() {
        runCatching { instr.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.CAMERA) }; val auto = Prefs.scanAutoCapture
        try { ui { ScanSession.clear(ctx); Prefs.scanAutoCapture = true; Prefs.lastKind158 = "DOCUMENT"; Prefs.setAfter160("K163_DOCUMENT", -1); App.home(); App.go(Screen.Scan) }; wait("kinds158"); tap("kinds_scan158"); wait("shutter"); Thread.sleep(5000)
            rule.waitUntil(60_000) { val s = all("shutter").firstOrNull(); s != null && rule.runOnUiThread { !s.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled) } }; whole("cam_auto"); whole("cam_flash158"); shot("665_camera_$name"); tap("shutter"); runCatching { tap("shutter") }
            val end = android.os.SystemClock.uptimeMillis() + 180_000; while (ScanSession.load(ctx).isEmpty() && android.os.SystemClock.uptimeMillis() < end) { rule.mainClock.advanceTimeBy(100); rule.waitForIdle(); Thread.sleep(200) }
            assertTrue("taken", ScanSession.load(ctx).isNotEmpty()); wait("after160"); shot("666_after_$name"); tap("after160_done"); gone("cameraScan"); wait("scan_preview"); shot("667_preview_$name")
        } finally { ui { Prefs.scanAutoCapture = auto; Prefs.setAfter160("K163_DOCUMENT", 0); App.home(); ScanSession.clear(ctx) } }
    }

    /** a held word stays under the finger, also on a page that begins in the middle of the screen; and the page grows once, not with every word */
    @Test fun i_wordUnderTheFinger() {
        val f = File(folder, "Held word.pdf"); PdfTools.textToPdf("First page\n" + (1..260).joinToString("\n") { "Line $it of a made-up paper with some words" }, f, 13f); var id = ""
        ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }; rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle()
        val st = io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)!!; val v = view(); var tries = 0
        // the second page begins in the middle
        while (tries++ < 12) { val top = rule.runOnUiThread { st.pagePlacement[1]?.first?.y }; if (top != null && top > v.height * .25f && top < v.height * .55f) break; finger(Offset(v.width * .5f, v.height * .7f), Offset(v.width * .5f, v.height * .55f), steps = 30); Thread.sleep(500) }
        fun at(): Pair<Offset, Float> = rule.runOnUiThread { st.pagePlacement[1]!! }
        val (o, k) = at(); assertTrue("page 2 begins in the middle: $o", o.y > v.height * .2f); val z0 = rule.runOnUiThread { st.zoom }; val press = Offset(v.width * .3f, o.y + v.height * .25f); val pt = (press - o) / k; shot("690_before_$name")
        finger(press, hold = 900); Thread.sleep(1500); rule.waitForIdle(); shot("691_held_$name"); val (o2, k2) = at(); val now = o2 + pt * k2; assertTrue("a word is chosen", rule.runOnUiThread { st.textSel != null }); val z1 = rule.runOnUiThread { st.zoom }; assertTrue("closer: $z0 → $z1", z1 > z0)
        assertTrue("under the finger: $press → $now", (now - press).getDistance() < 40f)
        finger(now + Offset(v.width * .1f, 90f), hold = 900); Thread.sleep(1200); rule.waitForIdle(); assertEquals("grows once", z1, rule.runOnUiThread { st.zoom }, .01f); shot("692_again_$name")
    }

    /** a picture inside a frame is moved: all of it is seen at the new place, nothing is left at the old one (drawn by Android itself) */
    @Test fun j_aMovedPictureIsWhole() {
        val src = File(folder, "Frame.pdf"); val out = File(folder, "Frame moved.pdf")
        com.tom_roush.pdfbox.pdmodel.PDDocument().use { d ->
            val p = com.tom_roush.pdfbox.pdmodel.PDPage(com.tom_roush.pdfbox.pdmodel.common.PDRectangle(500f, 700f)); d.addPage(p); p.resources = com.tom_roush.pdfbox.pdmodel.PDResources()
            p.resources.put(com.tom_roush.pdfbox.cos.COSName.getPDFName("Im0"), com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory.createFromImage(d, Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF1030C0.toInt()) }))
            val c = com.tom_roush.pdfbox.pdmodel.common.PDStream(d); c.createOutputStream().use { it.write("q 100 400 200 100 re W n q 200 0 0 100 100 400 cm /Im0 Do Q Q".toByteArray()) }; p.setContents(c); d.save(src)
        }
        val hit = io.github.karlagathon.signumpdf.pdf.Graphics.objectAt(src, 0, 200f, 250f)!!; val b = hit.bounds
        io.github.karlagathon.signumpdf.pdf.Graphics.transform(src, out, hit, io.github.karlagathon.signumpdf.pdf.RectF2(b.left + 150f, b.top + 200f, b.right + 150f, b.bottom + 200f))
        val bmp = Bitmap.createBitmap(500, 700, Bitmap.Config.ARGB_8888).apply { eraseColor(-1) }
        android.os.ParcelFileDescriptor.open(out, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { fd -> android.graphics.pdf.PdfRenderer(fd).use { r -> r.openPage(0).use { it.render(bmp, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) } } }
        fun blue(x: Int, y: Int) = bmp.getPixel(x, y).let { android.graphics.Color.blue(it) > 150 && android.graphics.Color.red(it) < 80 }
        for ((x, y) in listOf(256 to 406, 444 to 406, 256 to 494, 444 to 494, 350 to 450)) assertTrue("$x,$y is there", blue(x, y))
        for ((x, y) in listOf(110 to 210, 200 to 250, 290 to 290)) assertTrue("$x,$y is empty", !blue(x, y))
    }

    /** Smart Read: a finger that rests on a word and is then drawn to the side chooses text, the page stays; a swipe still turns it */
    @Test fun k_restThenDrawChoosesText() {
        val f = File(folder, "Smart words.pdf"); PdfTools.textToPdf((1..160).joinToString("\n") { "Line $it of a made-up paper with some words that are easy to read" }, f, 13f); var id = ""
        ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }; rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }
        for (land in listOf(true, false)) {
            ui { io.github.karlagathon.signumpdf.ui.read.ReaderPrefs.setSmart(io.github.karlagathon.signumpdf.ui.read.ReaderLayout.FLIP, land) }; turn(land)
            ui { App.go(Screen.SmartRead(id)) }; wait("sr_text156", 60_000); Thread.sleep(2500); rule.waitForIdle(); val v = view()
            fun at() = rule.onNodeWithTag("sr_text156", useUnmergedTree = true).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value()
            // a little into the text, so there is a page before
            finger(Offset(v.width * .85f, v.height * .5f), Offset(v.width * .2f, v.height * .5f), steps = 6); Thread.sleep(1500); rule.waitForIdle()
            val p = at(); assertTrue("a swipe turns the page", p > 0f)
            finger(Offset(v.width * .25f, v.height * .45f), Offset(v.width * .6f, v.height * .45f), hold = 320); Thread.sleep(900); rule.waitForIdle()
            assertEquals("the text stays where it is", p, at(), .5f); assertTrue("text is chosen", has("mark_bar154")); shot("693_smart_${e(land)}")
            back(); Thread.sleep(500); if (App.top is Screen.SmartRead) back(); rule.waitUntil(20_000) { App.top is Screen.Workspace }
        }
        turn(false)
    }

    /** the magnifier stays on: a held word is chosen, afterwards it is there again; two fingers move the page */
    @Test fun l_magnifierChooses() {
        val f = File(folder, "Under the lens.pdf"); PdfTools.textToPdf((1..160).joinToString("\n") { "Line $it of a made-up paper with some words." }, f, 13f); var id = ""
        ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }; rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle()
        val st = io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)!!
        for (sentence in listOf(false, true)) {
            ui { Prefs.lensWords159 = sentence; st.lens159 = true }; wait("lens159_pad"); Thread.sleep(1500); rule.waitForIdle(); val v = view(); // a line of text, never the empty place between two pages
            val p = rule.runOnUiThread { val (o, k) = st.pagePlacement[0]!!; val c = st.scans[st.scanKey(0)]!!.chars.minBy { c -> kotlin.math.abs(o.y + c.box.top * k - v.height * .4f) + kotlin.math.abs(o.x + c.box.left * k - v.width * .3f) }.box; Offset(o.x + (c.left + c.right) / 2 * k, o.y + (c.top + c.bottom) / 2 * k) }
            finger(p, hold = 900); try { rule.waitUntil(8000) { rule.runOnUiThread { st.textSel != null } } } catch (e: Throwable) { shot("695_lens_FAIL_$sentence"); throw AssertionError("nothing chosen, sentence $sentence, at $p", e) }; wait("mark_bar154"); assertTrue("it makes room", !has("lens159")); shot("694_lens_chosen_$sentence")
            val one = rule.runOnUiThread { st.textSel!!.norm() }; assertTrue("a word", one.b >= one.a)
            ui { st.textSel = null }; wait("lens159"); assertTrue("it is there again", rule.runOnUiThread { st.lens159 }); Thread.sleep(500)
            finger(p, p + Offset(v.width * .3f, 0f), hold = 900); rule.waitForIdle(); val more = rule.runOnUiThread { st.textSel!!.norm() }; assertTrue("drawn further: $one $more", more.b - more.a > one.b - one.a); ui { st.textSel = null }; wait("lens159_pad"); Thread.sleep(500)
            val y0 = rule.runOnUiThread { st.pagePlacement[0]!!.first.y }
            rule.onNodeWithTag("lens159_pad", useUnmergedTree = true).performTouchInput { down(0, Offset(width * .3f, height * .4f)); down(1, Offset(width * .6f, height * .4f)); for (i in 1..10) { updatePointerTo(0, Offset(width * .3f, height * (.4f - .02f * i))); updatePointerTo(1, Offset(width * .6f, height * (.4f - .02f * i))); move() }; up(0); up(1) }
            rule.waitForIdle(); Thread.sleep(500); rule.runOnUiThread { st.pagePlacement[0]?.first?.y ?: -9999f }.let { y1 -> assertTrue("the page moved: $y0 to $y1, $sentence", y1 < y0 - 100f) }; assertTrue("still on", has("lens159"))
            ui { st.lens159 = false }; Thread.sleep(400)
        }
    }

    /** the new words in the language of the app (set from outside) */
    @Test fun w_words() {
        val l = App.activity!!.resources.configuration.locales[0].language; ui { Prefs.saveMore160 = true }
        ui { App.home(); App.go(Screen.Settings) }; tap("settings_section_${R.string.nav_scan}"); wait("scan_page_card"); Thread.sleep(700); shot("670_${l}_scanning"); tap("scan_page_card"); Thread.sleep(500); shot("671_${l}_card"); back(); tap("scan_page_book"); Thread.sleep(500); shot("672_${l}_book")
        scan(listOf(1, 2), null); shot("673_${l}_tools"); tool("crop"); shot("674_${l}_crop"); tap("crop_free"); wait("corner_0"); Thread.sleep(1500); shot("675_${l}_crop"); tap("crop_cancel"); back(); tap("scan_finish"); if (has("where159")) tap("where159_new"); wait("scan_fmt_pdf"); Thread.sleep(1500); shot("676_${l}_save"); turn(true); shot("677_${l}_save_land"); turn(false)
        ui { ScanSession.clear(ctx); App.saved160 = Saved160(android.net.Uri.parse("content://x/1"), "Letter 23.12.2026.pdf", "/storage/emulated/0/Documents/Signum/Letter 23.12.2026.pdf", null, 412_000, 2, "application/pdf"); App.home(); App.go(Screen.Saved) }; wait("saved160"); shot("678_${l}_saved")
        show { AfterView160(Shot160("w", false, ScanKind.CARD, Next160.TURN, false, -1), card(true), {}, {}, {}) }; wait("after160_picture"); shot("679_${l}_after"); turn(true); shot("680_${l}_after_land"); turn(false)
    }
}
