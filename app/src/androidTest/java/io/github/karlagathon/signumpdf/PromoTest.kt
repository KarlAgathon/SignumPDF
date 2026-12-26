package io.github.karlagathon.signumpdf

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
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

/** 1.7.8: where scans are saved (settings, sorting, one scan elsewhere) and the window about SD2; upright, lying and on a tablet. Made-up papers only. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class PromoTest {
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
    private fun wait(tag: String, ms: Long = 40_000) = try { rule.waitUntil(ms) { rule.openMoreFor(tag); has(tag) } } catch (e: Throwable) { raw("FAIL_wait_$tag"); throw AssertionError("$tag not shown, top=${App.top}", e) }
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
    @org.junit.After fun clean() { runCatching { ui { ScanSession.clear(ctx); Prefs.recents.filter { it.uri.startsWith("file") }.forEach { Prefs.removeRecent(it.uri) }; Prefs.saveMore160 = false; Prefs.saveAsk160 = false; listOf("K163_CARD", "CARD_FAST", "DOCUMENT", "BOOK").forEach { k -> Prefs.setAfter160(k, afterDefault160(k)) } }; folder.deleteRecursively() } }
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

    private val places = io.github.karlagathon.signumpdf.io.SavePlace178
    private val own = io.github.karlagathon.signumpdf.io.SaveHere160
    @org.junit.After fun placeBack() { runCatching { ui { Prefs.saveTree166 = ""; Prefs.saveSort178 = true; io.github.karlagathon.signumpdf.ui.scan.Sd2Info178.close() } } }
    private fun shell(c: String) { android.os.ParcelFileDescriptor.AutoCloseInputStream(instr.uiAutomation.executeShellCommand(c)).use { it.readBytes() } }
    private fun kindScan(kind: String) { scan(listOf(1), null); val p = ScanSession.load(ctx); ScanSession.save(ctx, p.map { it.copy(kind = kind) }, io.github.karlagathon.signumpdf.scan.ScannerProvider.SIGNUM); ui { App.home(); App.go(Screen.Scan) }; wait("scan_expand_preview"); Thread.sleep(1200); rule.waitForIdle() }
    private fun toSave(stem: String) { tap("scan_finish"); if (has("where159")) tap("where159_new"); wait("scan160_name_card"); tap("scan160_name_card"); rule.onNodeWithTag("scan160_name", useUnmergedTree = true).performTextReplacement(stem); rule.waitForIdle(); rule.onNodeWithTag("scan160_name", useUnmergedTree = true).performImeAction(); keys(); wait("scan160_path"); Thread.sleep(700) }
    private fun save() { tap("scan_ready_save"); wait("scan167_done", 90_000); Thread.sleep(800) }
    private fun settings() { ui { App.home() }; Thread.sleep(500); ui { App.go(Screen.Settings) }; Thread.sleep(700); tap("settings_section_${R.string.nav_scan}"); wait("scan_page_folder") }
    private fun press(tag: String) { wait(tag); runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }; tap(tag) }

    private fun page(x: String) { settings(); runCatching { rule.onNodeWithTag("scan_page_folder", useUnmergedTree = true).performScrollTo() }; shot("800_scanning_$x"); assertTrue(words("scan_page_folder"), "Signum" in words("scan_page_folder")); press("scan_page_folder"); wait("save178_sort")
        shot("801_folder_$x"); assertTrue(words("save178_preview"), "Passports" in words("save178_preview")); press("save178_downloads"); assertEquals("downloads", Prefs.saveTree166); assertTrue("the switch stays", Prefs.saveSort178)
        press("save178_sort"); assertTrue(!Prefs.saveSort178); assertTrue(words("save178_preview"), "Passports" !in words("save178_preview")); shot("802_downloads_$x"); press("save178_sort"); press("save178_documents"); assertEquals("", Prefs.saveTree166); assertTrue(Prefs.saveSort178); back(); wait("scan_page_folder") }

    private fun window(x: String) { settings(); press("scan_page_document"); wait("start_filter_document"); ui { Prefs.setScanStartFilter("DOCUMENT", "AUTO"); Prefs.sd2Seen178 = false }; back(); press("scan_page_document"); wait("start_filter_document_signum_d2"); shot("810_filters_$x")
        val a = box("start_filter_document_auto"); val b = box("start_filter_document_signum_d2"); val d = box("start_filter_document_document_clean"); assertTrue("second: $a $b $d", a.left < b.left && b.left < d.left)
        press("start_filter_document_signum_d2"); wait("sd2_window"); shot("811_window_$x"); whole("sd2_use"); assertEquals("SIGNUM_D2", Prefs.scanStartFilter("DOCUMENT")); tap("sd2_use"); gone("sd2_window")
        // the second time it says nothing by itself, but the sign opens it
        press("start_filter_document_auto"); press("start_filter_document_signum_d2"); Thread.sleep(600); assertTrue(!has("sd2_window")); press("start_filter_document_auto"); press("sd2_mark"); wait("sd2_window"); tap("sd2_use"); gone("sd2_window"); assertEquals("SIGNUM_D2", Prefs.scanStartFilter("DOCUMENT")); back() }


    private fun asset(n: String): ByteArray = instr.context.assets.open("promo/$n").use { it.readBytes() }
    private val quad = floatArrayOf(.1375f, .1469f, .8458f, .125f, .9f, .8719f, .0958f, .8875f)
    private fun photo(): File = ScanSession.newFile(ctx, "promo").also { it.writeBytes(asset("promo_doc.jpg")) }
    private fun pic(n: String): Bitmap = asset(n).let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }
    private fun open(filter: String) { ui { ScanSession.clear(ctx) }; ScanSession.save(ctx, listOf(ScanSession.Page(photo().absolutePath, crop = quad, filter = filter, high = true)), io.github.karlagathon.signumpdf.scan.ScannerProvider.SIGNUM)
        ui { App.home(); App.go(Screen.Scan) }; wait("scan_expand_preview"); Thread.sleep(9000); rule.waitForIdle() }

    @Test fun a_home() { ui { App.home() }; Thread.sleep(1500); shot("p01_home") }
    @Test fun b_kinds() { ui { ScanSession.clear(ctx); App.home(); App.go(Screen.Scan) }; wait("kinds158"); Thread.sleep(1500); shot("p02_kinds") }
    @Test fun c_original() { open("ORIGINAL"); shot("p03_original") }
    @Test fun d_sd2() { open("SIGNUM_D2"); Thread.sleep(45000); shot("p04_sd2"); Thread.sleep(60000); shot("p05_sd2") }
    @Test fun e_save() { open("SIGNUM_D2"); tap("scan_finish"); if (has("where159")) tap("where159_new"); wait("scan160_name_card"); Thread.sleep(3000); shot("p06_save") }
    @Test fun f_settings() { settings(); shot("p07_scanning"); press("scan_page_speed"); wait("speed178_row_slow"); shot("p08_speed"); back(); press("scan_page_folder"); wait("save178_sort"); shot("p09_folder"); back(); press("scan_page_card"); Thread.sleep(800); shot("p10_card") }
    @Test fun g_sd2window() { settings(); ui { Prefs.setScanStartFilter("DOCUMENT", "AUTO"); Prefs.sd2Seen178 = false }; press("scan_page_document"); wait("start_filter_document_signum_d2"); press("start_filter_document_signum_d2"); wait("sd2_window"); Thread.sleep(800); shot("p11_sd2"); tap("sd2_use") }
    @Test fun h_update() { ui { App.home() }
        val ok = kotlinx.coroutines.runBlocking { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { io.github.karlagathon.signumpdf.update.SmartUpdate.checkWith(ctx, true) { String(asset("stable.json")) } } }
        android.util.Log.i("S154", "offer $ok"); Thread.sleep(1200); shot("p12_home_offer"); ui { App.go(Screen.Settings) }; Thread.sleep(900); shot("p13_settings"); runCatching { tap("settings_section_${R.string.updates_title}") }; Thread.sleep(1500); shot("p14_update") }

    /** the real bars, guide and panel over a sample letter instead of the picture of the emulator's camera */
    private fun camera(open: Boolean, name: String) { val b = pic("promo_doc.jpg").asImageBitmap(); val v = io.github.karlagathon.signumpdf.scan.Speed178.SLOW
        show { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
            CamTop158(androidx.compose.ui.res.stringResource(R.string.scan_kind_doc), true, {}, {}, true, {}, 0, false, true, {}, v, open, {})
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f).fillMaxWidth()) {
                androidx.compose.foundation.Image(b, null, androidx.compose.ui.Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                androidx.compose.foundation.Canvas(androidx.compose.ui.Modifier.fillMaxSize()) { val a = 2400f / 3200f; val cw = minOf(size.width, size.height * a); val ch = cw / a; val ox = (size.width - cw) / 2; val oy = (size.height - ch) / 2
                    outline163((0 until 4).map { Offset(ox + quad[it * 2] * cw, oy + quad[it * 2 + 1] * ch) }, true) }
                if (open) SpeedPanel178(v, {}) {}
            }
            CamBottom150(0, .7f, true, true, true, false, {}, {}, {}, {})
        } }; Thread.sleep(1500); shot(name) }
    @Test fun i_camera() { camera(false, "p15_camera"); camera(true, "p16_speed") }
    @Test fun j_card() { show { AfterView160(Shot160("x", false, ScanKind.CARD, Next160.TURN, false, 3), pic("promo_card.jpg"), {}, {}, {}) }; raw("p17_card") }
}
