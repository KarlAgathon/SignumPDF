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
import androidx.compose.foundation.layout.fillMaxSize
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
class Update178Test {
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

    @Test fun a_settings() { for (land in ways()) { ui { App.home() }; turn(land); page(e(land)); window(e(land)) }; turn(false) }

    @Test fun b_tablet() { shell("wm size 1600x2560"); shell("wm density 320"); Thread.sleep(4000)
        try { for (land in ways()) { ui { App.home() }; turn(land); page("tab" + if (land) "_land" else ""); window("tab" + if (land) "_land" else "") } } finally { shell("wm size reset"); shell("wm density reset"); Thread.sleep(3000) } }

    @Test fun c_everyScanFindsItsFolder() {
        val stem = "Sorted ${System.currentTimeMillis() % 100000}"
        for ((place, sorted, kind) in listOf(Triple("", true, "WHITEBOARD"), Triple("downloads", true, "BOOK"), Triple("downloads", false, "DOCUMENT"), Triple("", false, "DOCUMENT"), Triple("", true, "DOCUMENT"))) {
            ui { Prefs.saveTree166 = place; Prefs.saveSort178 = sorted }; kindScan(kind); toSave(stem)
            val way = places.own(place, sorted, kind); assertTrue("$way: ${words("scan160_path")}", words("scan160_path").trim() == way.joinToString(" › ")); if (kind == "BOOK") { shot("820_place_$name"); turn(true); whole("scan_ready_save"); shot("821_place_${name}_land"); turn(false) }
            save(); val f = File(own.folder(way), "$stem.pdf"); assertTrue("there: $f ${f.parentFile?.list()?.toList()}", f.isFile && f.length() > 500)
            assertEquals(f.absolutePath, Prefs.recents.first().path); tap("scan167_done"); rule.waitUntil(10_000) { App.top == Screen.Home }; f.delete()
        }
    }

    private fun texts(n: android.view.accessibility.AccessibilityNodeInfo?, out: ArrayList<android.view.accessibility.AccessibilityNodeInfo>) { if (n == null) return; if (!n.text.isNullOrEmpty()) out.add(n); for (i in 0 until n.childCount) texts(n.getChild(i), out) }
    /** a button in Android's own window */
    private fun outside(vararg said: String): Boolean { repeat(30) { val l = ArrayList<android.view.accessibility.AccessibilityNodeInfo>(); texts(instr.uiAutomation.rootInActiveWindow, l)
        l.firstOrNull { n -> said.any { it.equals(n.text.toString(), ignoreCase = true) } }?.let { n -> var p: android.view.accessibility.AccessibilityNodeInfo? = n; while (p != null && !p.isClickable) p = p.parent; if (p != null && p.isEnabled) { p.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK); Thread.sleep(1500); return true } }; Thread.sleep(500) }; raw("FAIL_window"); return false }

    /** a folder chosen in Android's own window: as the place for everything it is sorted; chosen on the save screen it is for one scan, straight into it */
    @Test fun d_aChosenFolder() {
        val stem = "Chosen ${System.currentTimeMillis() % 100000}"
        val base = own.folder(listOf("Documents")); shell("mkdir -p ${base.absolutePath}")
        settings(); press("scan_page_folder"); press("save178_other"); assertTrue(outside("Use this folder")); assertTrue(outside("Allow")); Thread.sleep(1500); rule.waitForIdle()
        assertTrue(Prefs.saveTree166, places.chosen(Prefs.saveTree166)); assertTrue(places.usable(ctx, Prefs.saveTree166)); shot("830_chosen_$name")
        repeat(2) { n -> kindScan("PASSPORT"); toSave("$stem $n"); assertEquals("Documents › Signum › Passports", words("scan160_path").trim()); save(); tap("scan167_done"); rule.waitUntil(10_000) { App.top == Screen.Home } }
        val dir = own.folder(listOf("Documents", "Signum", "Passports")); for (n in 0..1) assertTrue("${dir.list()?.toList()}", File(dir, "$stem $n.pdf").length() > 500)
        assertEquals("made once", 1, own.folder(listOf("Documents", "Signum")).list().orEmpty().count { it.startsWith("Passports") })
        // one scan elsewhere: the settings stay
        ui { Prefs.saveTree166 = "downloads"; Prefs.saveSort178 = true }; kindScan("DOCUMENT"); toSave("$stem once"); tap("scan160_folder"); assertTrue(outside("Use this folder")); outside("Allow"); Thread.sleep(1500); rule.waitForIdle(); wait("scan178_once"); assertEquals("Documents", words("scan160_path").trim()); shot("831_once_$name")
        turn(true); assertEquals("Documents", words("scan160_path").trim()); turn(false); save(); assertTrue(File(base, "$stem once.pdf").length() > 500); assertEquals("downloads", Prefs.saveTree166); tap("scan167_done"); rule.waitUntil(10_000) { App.top == Screen.Home }
        kindScan("DOCUMENT"); toSave("$stem next"); assertEquals("Downloads › Signum › Documents", words("scan160_path").trim())
        // a folder that is gone: at the top of the phone it cannot be made again, so the scan goes to Documents and the screen says so
        ui { Prefs.saveTree166 = "content://com.android.externalstorage.documents/tree/primary%3AGone" }; kindScan("BOOK"); toSave("$stem gone"); wait("scan178_lost"); assertTrue(words("scan160_path"), words("scan160_path").trim().startsWith("Documents › Signum › Books")); shot("832_lost_$name"); save(); tap("scan167_done"); rule.waitUntil(10_000) { App.top == Screen.Home }
        assertTrue(File(own.folder(listOf("Documents", "Signum", "Books")), "$stem gone.pdf").length() > 500)
        // below Download it is made again (his video, 26.12.2026)
        ui { Prefs.saveTree166 = "content://com.android.externalstorage.documents/tree/primary%3ADownload%2FS%20I%20G%20N%20U%20M"; Prefs.saveSort178 = true }; val lost = own.folder(listOf("Download", "S I G N U M")); shell("rm -rf ${lost.absolutePath.replace(" ", "\\ ")}")
        kindScan("DOCUMENT"); toSave("$stem again"); assertEquals("Download › S I G N U M › Signum › Documents", words("scan160_path").trim()); save(); tap("scan167_done"); rule.waitUntil(10_000) { App.top == Screen.Home }
        assertTrue(File(lost, "Signum/Documents/$stem again.pdf").length() > 500); lost.deleteRecursively()
        for (d in listOf(dir, base)) d.listFiles().orEmpty().forEach { f -> if (f.name.startsWith(stem)) f.delete() }
    }

    /** owner 26.12.2026: four speeds in the scanner and in the settings, every box of the same size, in every language, upright, lying and on a tablet */
    private fun speeds(n: String) {
        val names = listOf("fast", "normal", "calm", "slow")
        ui { Prefs.scanSpeed178 = io.github.karlagathon.signumpdf.scan.Speed178.NORMAL }; settings(); wait("scan_page_speed"); runCatching { rule.onNodeWithTag("scan_page_speed", useUnmergedTree = true).performScrollTo() }; shot("840_row_$n"); tap("scan_page_speed"); wait("speed178_row_slow"); shot("841_page_$n")
        names.forEach { runCatching { rule.onNodeWithTag("speed178_row_$it", useUnmergedTree = true).performScrollTo() }; whole("speed178_row_$it") }; assertEquals("rows of one size", 1, names.map { all("speed178_row_$it")[0].size }.toSet().size)
        runCatching { rule.onNodeWithTag("speed178_row_calm", useUnmergedTree = true).performScrollTo() }; tap("speed178_row_calm"); assertEquals("CALM", Prefs.scanSpeed178.name); shot("842_calm_$n"); ui { App.home() }
    }
    private fun camera(n: String, lang: String?) {
        val land = ctx.resources.displayMetrics.let { App.activity!!.window.decorView.width > App.activity!!.window.decorView.height }; var picked: io.github.karlagathon.signumpdf.scan.Speed178? = null; val after = androidx.compose.runtime.mutableStateOf(3); val now = io.github.karlagathon.signumpdf.scan.Speed178.CALM
        show { val base = androidx.compose.ui.platform.LocalContext.current; val conf = android.content.res.Configuration(base.resources.configuration).apply { if (lang != null) setLocale(java.util.Locale.forLanguageTag(lang)) }
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides object : android.view.ContextThemeWrapper(base, 0) { private val r = base.createConfigurationContext(conf).resources; override fun getResources() = r }, androidx.compose.ui.platform.LocalConfiguration provides conf) {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                    if (land) CamSide158("Dokument", true, {}, {}, true, {}, 0, false, true, {}, now, true, {}, androidx.compose.ui.Modifier.width(108.dp).fillMaxHeight().padding(vertical = 30.dp))
                    else CamTop158("Dokument", true, {}, {}, true, {}, 0, false, true, {}, now, true, {})
                    SpeedPanel178(now, {}, after.value, { after.value = it }) { picked = it } } } }
        wait("speed178_panel"); val t = listOf("fast", "normal", "calm", "slow").map { "speed178_$it" }; t.forEach { whole(it) }; whole("cam_speed178"); whole("cam_auto"); whole("cam_flash158"); assertEquals("boxes of one size in $lang", 1, t.map { all(it)[0].size }.toSet().size)
        val a = listOf("0", "1", "3", "5", "-1").map { "after181_$it" }; a.forEach { whole(it) }; whole("speed178_panel"); assertEquals("boxes after the picture of one size in $lang", 1, a.map { all(it)[0].size }.toSet().size)
        assertTrue("nothing covers its neighbour", box("speed178_slow").let { x -> val y = box("after181_0"); !x.overlaps(y) }); tap("after181_-1"); assertEquals(-1, after.value); tap("after181_5"); assertEquals(5, after.value); assertTrue("it stays open", has("speed178_panel"))
        if (shots181 || lang == null || lang == "de" || lang == "ru" || lang == "fi") shot("843_camera_${lang ?: "en"}_$n"); tap("speed178_slow"); assertEquals("SLOW", picked?.name)
    }
    @Test fun f_speed() {
        val before = Prefs.scanSpeed178
        try { for (land in ways()) { ui { App.home() }; turn(land); speeds(e(land)) }; for (land in ways()) { turn(land); for (l in listOf(null, "de", "ru", "fi", "bg", "fr", "ar", "tr", "pl")) camera(e(land), l) } } finally { turn(false); ui { Prefs.scanSpeed178 = before } }
    }
    private var shots181 = false
    /** 1.8.1: before and after the picture in one panel, in all 18 languages */
    @Test fun j_time181() { shots181 = true
        try { for (land in ways()) { turn(land); for (l in listOf(null, "de", "bs", "hr", "sr-Cyrl", "ar", "bg", "da", "es", "fi", "fr", "it", "pl", "ro", "ru", "sl", "sv", "tr")) camera(e(land), l) } } finally { shots181 = false; turn(false) }
    }
    @Test fun g_speedTablet() { shell("wm size 1600x2560"); shell("wm density 320"); Thread.sleep(4000)
        try { for (land in ways()) { ui { App.home() }; turn(land); speeds("tab" + if (land) "_land" else "") }; for (land in ways()) { turn(land); camera("tab" + if (land) "_land" else "", null) } } finally { shell("wm size reset"); shell("wm density reset"); Thread.sleep(3000); ui { Prefs.scanSpeed178 = io.github.karlagathon.signumpdf.scan.Speed178.NORMAL } } }

    /** owner 26.12.2026: "mind the DPI": a small phone with everything enlarged, a large one with everything small, and big letters */
    @Test fun h_speedDensity() {
        val font = ctx.resources.configuration.fontScale; val before = Prefs.scanSpeed178
        // the camera replaces the app on the screen, so the settings are looked at first
        try { for (camera in listOf(false, true)) for ((n, size, dpi, letters) in listOf(listOf("dpi_small", "1080x2220", "540", "1.0"), listOf("dpi_fine", "1440x3120", "480", "1.0"), listOf("dpi_letters", "1080x2400", "480", "1.3"))) {
            shell("wm size $size"); shell("wm density $dpi"); shell("settings put system font_scale $letters"); Thread.sleep(4000)
            for (land in ways()) { if (!camera) ui { App.home() }; turn(land); val e = n + if (land) "_land" else ""; if (!camera) speeds(e) else for (l in listOf(null, "de", "ru", "fi")) camera(e, l) }
        } } finally { shell("settings put system font_scale $font"); shell("wm size reset"); shell("wm density reset"); Thread.sleep(3000); turn(false); ui { Prefs.scanSpeed178 = before } }
    }

    @Test fun e_everyLanguage() {
        val r = listOf(R.string.save178_title, R.string.save178_sort_on, R.string.save178_once, R.string.sd2_text, R.string.sd2_use, R.string.speed178_slow, R.string.speed178_sub, R.string.speed178_focus_sub, R.string.speed178_turn_sub)
        val en = r.map { ctx.createConfigurationContext(android.content.res.Configuration(ctx.resources.configuration).apply { setLocale(java.util.Locale.ENGLISH) }).getString(it) }
        for (l in listOf("ar", "bg", "bs", "da", "de", "es", "fi", "fr", "hr", "it", "pl", "ro", "ru", "sl", "sv", "tr", "sr-Cyrl")) { val c = ctx.createConfigurationContext(android.content.res.Configuration(ctx.resources.configuration).apply { setLocale(java.util.Locale.forLanguageTag(l)) }); r.forEachIndexed { i, s -> assertTrue("$l: ${c.getString(s)}", c.getString(s) != en[i]) } }
    }
}
