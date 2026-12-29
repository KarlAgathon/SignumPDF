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
import io.github.karlagathon.signumpdf.ui.read.Kind182
import io.github.karlagathon.signumpdf.ui.read.View182
import io.github.karlagathon.signumpdf.ui.read.ViewSheet182
import kotlinx.coroutines.launch

/** 1.8.2: View (chosen once and kept), the space between the pages; Settings, Crop and View in every language and on every kind of screen. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Update182Test {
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
        // lying, the window can begin beside the camera: what is known in the window is touched on the screen
        val from = origin(); val pts = listOfNotNull(a, b).map { it + from }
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


    private fun e(land: Boolean) = name + (if (land) "_land" else "") + "_" + ctx.resources.configuration.locales[0].language
    private fun nodes(tag: String) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
    private fun inside(tag: String) { wait(tag); val v = view(); nodes(tag).forEach { n -> val b = n.boundsInWindow; assertTrue("$tag is cut: $b of ${n.size}", (tag == "move_pad" || tag == "dock144_panel" || b.width >= n.size.width - 2 && b.height >= n.size.height - 2) && b.left >= -1 && b.right <= v.width + 1 && b.bottom <= v.height + 1) } }
    private fun gone(tag: String) = rule.waitUntil(15_000) { nodes(tag).isEmpty() }

    private val folder get() = File(ctx.filesDir, "documents/Papers").apply { mkdirs() }
    @org.junit.After fun clean() { runCatching { ui { Prefs.recents.filter { it.uri.startsWith("file") }.forEach { Prefs.removeRecent(it.uri) }; Prefs.padAway179 = false; Prefs.dial179 = true; View182.forget(); for (l in listOf(false, true)) for (k in KEYS) Prefs.putSheet180(k, l, Float.NaN, Float.NaN) }; folder.deleteRecursively() } }
    private fun state(id: String) = io.github.karlagathon.signumpdf.ui.workspace.WsStateRegistry.find(id)!!
    private fun ses(id: String) = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!
    private fun <T> on(run: () -> T): T = rule.runOnUiThread { run() }
    private val letter = "Stadtwerke Musterstadt\nMusterweg 12, 24500 Musterstadt\nTelefon 04321 123456\nservice@example.de\n\nSehr geehrte Damen und Herren,\nbitte zahlen Sie den offenen Betrag bis zum 15.01.2027.\nIBAN DE89 3704 0044 0532 0130 00\n\nDer Mieter zahlt kleine Reparaturen bis zu einem Betrag von 80 Euro im Einzelfall. Die Ruhezeiten von 22 Uhr bis 6 Uhr sind einzuhalten.\nMit freundlichen Gruessen"
    private fun open(name: String, text: String): String {
        val f = File(folder, "$name.pdf"); PdfTools.textToPdf(text, f, 13f); var id = ""
        ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle(); return id
    }


    private fun waitDots() = rule.waitUntil(20_000) { has("viewer_restore_controls") || has("sr_menu_handle") }
    private val dots get() = if (has("viewer_restore_controls")) "viewer_restore_controls" else "sr_menu_handle"
    @org.junit.Before fun calm() { ui { for (k in listOf("sheet180_doc180", "sheet180_view182", "sheet180_insert180", "dots180", "again180", "sr_dots154")) Prefs.retireHint(k); View182.forget(); Prefs.dial179 = true
        for (l in listOf(false, true)) for (k in KEYS) Prefs.putSheet180(k, l, Float.NaN, Float.NaN); for (k in listOf("doc180_find", "doc180_save", "doc180_read")) Prefs.putOrder180(k, null) } }
    private val long = (1..150).joinToString("\n") { "Absatz $it: Der Mieter zahlt die Miete im Voraus." }
    private val KINDS = listOf("scroll", "one", "flip", "smart")
    /** three dots, Document, View */
    private fun look() { waitDots(); tap(dots); val t = if (App.top is Screen.Workspace) "one159_view" else "sr_opt_view"; wait("doc180"); rule.bring(t); wait(t); inside(t); tap(t); wait("view182"); Thread.sleep(600); rule.waitForIdle(); inside("view182") }
    private fun choose(k: String) { look(); tap("view182_$k"); Thread.sleep(1200); rule.waitForIdle() }
    private fun again(name: String): String { val f = File(folder, "$name.pdf"); var id = ""; ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }; rule.waitUntil(30_000) { id.isNotEmpty() }; Thread.sleep(2500); rule.waitForIdle(); return id }
    private fun open3(name: String): String { val f = File(folder, "$name.pdf"); PdfTools.textToPdf(long, f, 14f); ui { Prefs.setPagePosition(android.net.Uri.fromFile(f).toString(), 0) }; return again(name) }
    private fun lit(k: String) = rule.onNodeWithTag("view182_$k", useUnmergedTree = true).fetchSemanticsNode().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Selected) == true

    /** what was never chosen stays as it was, what was chosen once opens so again, and one Back is enough */
    @Test fun a_choose() {
        var id = open3("Eins"); assertTrue(App.top is Screen.Workspace); shot("900_gap_${e(false)}"); assertTrue("the number between the pages", ses(id).geoms.size >= 3)
        tap(dots); wait("doc180"); Thread.sleep(500); shot("901_document_${e(false)}"); rule.bring("one159_view"); rule.waitForIdle(); assertTrue("in the line of Search", nodes("one159_view").first().positionInWindow.y == nodes("one159_search").first().positionInWindow.y); back()
        look(); shot("902_view_${e(false)}"); for (k in KINDS) inside("view182_$k"); assertTrue(lit("scroll") && has("view182_gap") && has("view182_all")); assertTrue("two pages have no room upright", has("view182_two") == (name == "tab"))
        tap("view182_gap"); Thread.sleep(600); assertTrue(!on { View182.gap }); shot("903_joined_${e(false)}"); tap("view182_gap"); Thread.sleep(400); assertTrue(on { View182.gap })
        tap("view182_one"); rule.waitUntil(10_000) { App.top is Screen.Reader }; Thread.sleep(1500); shot("904_one_${e(false)}"); assertTrue(has("reader_pager"))
        finger(Offset(w * .8f, h * .5f), Offset(w * .2f, h * .5f)); rule.waitUntil(8_000) { ses(id).lastPage == 1 }
        look(); assertTrue(lit("one")); shot("905_view_reader_${e(false)}"); back(); assertTrue("Back closes only the window", App.top is Screen.Reader && !has("view182"))
        back(); assertTrue("one Back closes the document, top=${App.top}", App.top == Screen.Home)
        id = again("Eins"); assertTrue("it opens the way it was chosen, top=${App.top}", App.top is Screen.Reader); assertEquals("on the same page", 1, on { ses(id).lastPage })
        val two = open3("Zwei"); assertTrue("every other document too", App.top is Screen.Reader && (App.top as Screen.Reader).sessionId == two); assertEquals(0, on { ses(two).lastPage })
        choose("flip"); Thread.sleep(800); assertTrue(App.top is Screen.Reader); shot("906_flip_${e(false)}")
        choose("smart"); rule.waitUntil(20_000) { App.top is Screen.SmartRead }; waitDots(); Thread.sleep(1500); look(); assertTrue(lit("smart") && has("view182_turn_flip")); tap("view182_turn_vertical"); Thread.sleep(500); shot("907_smart_${e(false)}"); back(); assertTrue("Mode is gone, View does it", !has("sr_opt_way")); assertEquals("never two views on top of each other", 1, on { App.stack.count { it is Screen.Reader || it is Screen.SmartRead } })
        back(); rule.waitUntil(8_000) { App.top == Screen.Home }
        again("Zwei"); rule.waitUntil(10_000) { App.top is Screen.SmartRead }; waitDots(); choose("scroll"); rule.waitUntil(10_000) { App.top is Screen.Workspace }; shot("908_back_to_scroll_${e(false)}"); back(); assertTrue(App.top == Screen.Home)
        again("Zwei"); assertTrue(App.top is Screen.Workspace)
    }

    @Test fun b_onlyThisOne() {
        open3("Eins"); choose("flip"); look(); tap("view182_all"); Thread.sleep(400); back(); back(); open3("Zwei"); assertTrue("the other one is as before, top=${App.top}", App.top is Screen.Workspace); again("Eins"); assertTrue(App.top is Screen.Reader)
        look(); tap("view182_all"); Thread.sleep(400); back(); back(); again("Zwei"); assertTrue("now for all", App.top is Screen.Reader)
    }

    /** signing and editing never lead away, and afterwards he is where he read */
    @Test fun c_editing() {
        val id = open3("Eins"); choose("one"); finger(Offset(w * .8f, h * .5f), Offset(w * .2f, h * .5f)); rule.waitUntil(8_000) { ses(id).lastPage == 1 }
        tap("dock180_plus"); rule.waitUntil(15_000) { App.top is Screen.Workspace }; wait("insert180"); shot("910_insert_${e(false)}"); back(); rule.waitUntil(10_000) { App.top is Screen.Reader }; assertEquals("the same page", 1, on { ses(id).lastPage }); back(); assertTrue(App.top == Screen.Home)
        val f = File(folder, "Eins.pdf"); var n = ""; ui { App.openDocument(android.net.Uri.fromFile(f)) { s -> n = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW, io.github.karlagathon.signumpdf.ui.StartAction.SIGN)) } }; rule.waitUntil(30_000) { n.isNotEmpty() }; Thread.sleep(3500); rule.waitForIdle(); assertTrue("signing stays in the document, top=${App.top}", App.top is Screen.Workspace); shot("911_sign_${e(false)}")
    }

    /** turned: five choices, large text, the same choice, and nothing is lost */
    @Test fun d_lying() {
        val id = open3("Eins"); turn(true); look(); shot("920_view_${e(true)}"); for (k in KINDS + "two") { rule.bring("view182_$k"); inside("view182_$k") }
        tap("view182_two"); rule.waitUntil(10_000) { App.top is Screen.Reader }; Thread.sleep(1500); shot("921_two_${e(true)}"); look(); assertTrue(lit("two")); back()
        turn(false); Thread.sleep(1500); assertTrue(App.top is Screen.Reader && has("reader_pager")); shot("922_upright_${e(false)}"); choose("flip"); turn(true); Thread.sleep(1500); shot("923_flip_turned_${e(true)}"); assertTrue(App.top is Screen.Reader)
        look(); shot("924_view_reader_${e(true)}"); tap("view182_scroll"); rule.waitUntil(10_000) { App.top is Screen.Workspace }; Thread.sleep(2000); shot("925_scroll_${e(true)}"); assertTrue(on { ses(id).geoms.size } >= 3); turn(false)
    }

    private var shows = 0
    private fun show(lang: String?, content: @androidx.compose.runtime.Composable () -> Unit) { val n = ++shows; ui { (App.activity as androidx.activity.ComponentActivity).setContent { val base = androidx.compose.ui.platform.LocalContext.current
        val conf = android.content.res.Configuration(base.resources.configuration).apply { if (lang != null) setLocale(java.util.Locale.forLanguageTag(lang)) }
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides object : android.view.ContextThemeWrapper(base, 0) { private val r = base.createConfigurationContext(conf).resources; override fun getResources() = r }, androidx.compose.ui.platform.LocalConfiguration provides conf,
            androidx.compose.ui.platform.LocalLayoutDirection provides if (lang == "ar") androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr) {
            SignumTheme { androidx.compose.runtime.key(n) { content() } } } } }; Thread.sleep(700); rule.waitForIdle() }

    /** Settings, View and Crop in all 18 languages: nothing cut, nothing over something else, two forms of every number */
    private fun languages(what: String) {
        val id = open3("Eins"); val s = ses(id)
        for (land in listOf(false, true)) { turn(land); for (l in listOf(null, "de", "bs", "hr", "sr-Cyrl", "ar", "bg", "da", "es", "fi", "fr", "it", "pl", "ro", "ru", "sl", "sv", "tr")) {
            val e = "${l ?: "en"}_$what" + if (land) "_land" else ""; val pic = l == null || l in listOf("de", "bs", "ru", "fi", "ar", "fr")
            show(l) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) { ViewSheet182(s, Kind182.SCROLL, {}, {}) } }
            wait("view182"); Thread.sleep(400); inside("view182"); for (k in KINDS) { runCatching { rule.onNodeWithTag("view182_$k", useUnmergedTree = true).performScrollTo() }; inside("view182_$k") }; for (k in listOf("gap", "all")) { runCatching { rule.onNodeWithTag("view182_$k", useUnmergedTree = true).performScrollTo() }; inside("view182_$k") }; if (pic) shot("930_view_$e")
            show(l) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) { ViewSheet182(s, Kind182.SMART, {}, {}, turn = io.github.karlagathon.signumpdf.ui.read.ReaderLayout.FLIP, two = land) } }
            wait("view182_turn_flip"); Thread.sleep(400); inside("view182"); for (k in listOf("vertical", "swipe", "flip")) { runCatching { rule.onNodeWithTag("view182_turn_$k", useUnmergedTree = true).performScrollTo() }; inside("view182_turn_$k") }; if (l == "de" || l == "ru") shot("933_smart_$e")
            show(l) { val fit = androidx.compose.ui.platform.LocalConfiguration.current; val beside = fit.orientation == 2; val a = Crop182(true, true, true, true, false, false, false, 0f, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
                androidx.compose.runtime.CompositionLocalProvider(io.github.karlagathon.signumpdf.ui.theme.LocalSignum provides io.github.karlagathon.signumpdf.ui.theme.DarkTokens) {
                    if (beside) androidx.compose.foundation.layout.Row(androidx.compose.ui.Modifier.fillMaxSize().padding(horizontal = 40.dp)) { androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.weight(1f)); CropTools182(a, true); CropBar182(a, true) }
                    else androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().padding(vertical = 40.dp)) { CropTop183({}) {}; androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.weight(1f)); CropTools182(a, false); CropBar182(a, false) } } }
            wait("crop_tools"); val row = listOf("crop_find", "crop_ratio", "crop_free", "crop_more", "crop_apply"); for (t in row + "crop_hide" + "crop_whole") inside(t); if (!land) { inside("crop_top"); inside("crop_hint") }; for (i in 0..3) assertTrue("$e ${row[i]}", !box(row[i]).deflate(1f).overlaps(box(row[i + 1]).deflate(1f))); if (pic) shot("931_crop_$e")
            show(l) { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().padding(vertical = 40.dp)) { io.github.karlagathon.signumpdf.ui.settings.Settings170(androidx.compose.ui.Modifier.weight(1f), androidx.compose.foundation.rememberScrollState(), true) {} } }
            wait("settings_section_${R.string.profile}"); Thread.sleep(400); if (has("settings182_more")) inside("settings182_more"); if (pic) shot("932_settings_$e")
        } }
        turn(false)
    }
    @Test fun e_languages() = languages(name)
    private fun shell(c: String) { instr.uiAutomation.executeShellCommand(c).use { java.io.FileInputStream(it.fileDescriptor).readBytes() } }
    /** a small phone with everything enlarged, one with everything small, and big letters */
    @Test fun f_density() {
        val font = ctx.resources.configuration.fontScale
        try { for ((n, size, dpi, letters) in listOf(listOf("small", "1080x2220", "540", "1.0"), listOf("fine", "1440x3120", "480", "1.0"), listOf("letters", "1080x2400", "480", "1.5"))) { shell("wm size $size"); shell("wm density $dpi"); shell("settings put system font_scale $letters"); Thread.sleep(4000); languages(n); closeAll() }
        } finally { shell("settings put system font_scale $font"); shell("wm size reset"); shell("wm density reset"); Thread.sleep(3000) }
    }
}
private val KEYS = listOf("insert180", "doc180", "view182")
