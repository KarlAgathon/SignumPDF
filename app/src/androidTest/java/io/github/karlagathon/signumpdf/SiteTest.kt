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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File

/** 1.5.9: touch and do, magnifier, QR codes, missing page, page choice, where to save, comparing, locked sharing, same documents — real touches, made-up papers. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class SiteTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private val ctx get() = instr.targetContext
    private fun ui(block: () -> Unit) { instr.runOnMainSync(block); rule.waitForIdle() }
    /** no first-time hints in the pictures of the page */
    @org.junit.Before fun calm() { ui { listOf("sheet180_insert180", "sheet180_doc180", "sheet180_text180", "sheet180_object180", "dots180", "again180").forEach { if (Prefs.showHint(it, 1)) Prefs.bumpHint(it) } } }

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
        instr.uiAutomation.takeScreenshot()?.let { b -> File(dir, "${ctx.resources.configuration.locales[0].language}_$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    private fun shot(name: String) {
        android.util.Log.i("S154", "shot $name")
        rule.waitForIdle(); Thread.sleep(900)
        val dir = File(ctx.filesDir, "screens").apply { mkdirs() }
        instr.uiAutomation.takeScreenshot()?.let { b -> File(dir, "${ctx.resources.configuration.locales[0].language}_$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    private fun has(tag: String) = rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun wait(tag: String, ms: Long = 40_000) = try { rule.waitUntil(ms) { rule.openMoreFor(tag); has(tag) } } catch (e: Throwable) { raw("FAIL_wait_$tag"); throw AssertionError("$tag not shown, top=${App.top}", e) }
    private fun tap(tag: String) { wait(tag); if (tag.startsWith("sb_") || tag.startsWith("scan_page_") || tag.startsWith("settings_section_") || tag.startsWith("way_") || tag.startsWith("one159_")) runCatching { rule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo() }; rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.waitForIdle() }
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

    private val lang get() = ctx.resources.configuration.locales[0].language
    private fun L(en: String, bs: String, de: String) = when (lang) { "bs" -> bs; "de" -> de; else -> en }
    private val letter get() = L("Riverside Housing\n14 Mill Lane, 24500 Sampletown\nPhone 04321 123456\nservice@example.org\n\nDear tenant,\nplease pay the open amount by 15.01.2027.\nIBAN DE89 3704 0044 0532 0130 00\n\nSmall repairs up to 80 euros are paid by the tenant. Quiet hours are from 22:00 to 06:00.\nKind regards",
        "Stambena uprava Obala\nMlinska ulica 14, 24500 Uzorgrad\nTelefon 04321 123456\nservis@example.org\n\nPostovani stanaru,\nmolimo platite otvoreni iznos do 15.01.2027.\nIBAN DE89 3704 0044 0532 0130 00\n\nMale popravke do 80 eura placa stanar. Kucni mir traje od 22:00 do 06:00.\nSrdacan pozdrav",
        "Hausverwaltung Uferblick\nMusterweg 14, 24500 Musterstadt\nTelefon 04321 123456\nservice@example.org\n\nSehr geehrte Mieterin, sehr geehrter Mieter,\nbitte zahlen Sie den offenen Betrag bis zum 15.01.2027.\nIBAN DE89 3704 0044 0532 0130 00\n\nKleine Reparaturen bis 80 Euro zahlt der Mieter. Die Ruhezeit gilt von 22:00 bis 06:00 Uhr.\nMit freundlichen Gruessen")
    private fun open(name: String, text: String): String {
        val f = File(folder, "$name.pdf"); PdfTools.textToPdf(text, f, 13f); var id = ""
        ui { App.home(); App.openDocument(android.net.Uri.fromFile(f)) { s -> id = s.id; App.go(Screen.Workspace(s.id, WsMode.VIEW)) } }
        rule.waitUntil(30_000) { id.isNotEmpty() && App.top is Screen.Workspace }; Thread.sleep(2500); rule.waitForIdle(); return id
    }
    private fun spots(id: String) = state(id).let { st -> rule.waitUntil(20_000) { rule.runOnUiThread { st.spots159[st.scanKey(0)] != null } }; rule.runOnUiThread { st.spots159[st.scanKey(0)]!! } }
    private fun touchSpot(id: String, k: Touch159.Kind) { val sp = spots(id).first { it.found.kind == k }; val b = sp.boxes.first(); val (o, s) = rule.runOnUiThread { state(id).pagePlacement[0]!! }
        finger(o + Offset((b.left + b.right) / 2 * s, (b.top + b.bottom) / 2 * s)); Thread.sleep(500) }

    private fun safe(what: String, run: () -> Unit) { try { run() } catch (e: Throwable) { android.util.Log.w("S154", "site $what", e); raw("FAIL_$what") } }
    private fun asset(n: String): ByteArray = instr.context.assets.open("promo/$n").use { it.readBytes() }
    private val quad = floatArrayOf(.1375f, .1469f, .8458f, .125f, .9f, .8719f, .0958f, .8875f)
    private fun doc(filter: String) { ui { ScanSession.clear(ctx) }; val f = ScanSession.newFile(ctx, "promo").also { it.writeBytes(asset("doc_$lang.jpg")) }
        ScanSession.save(ctx, listOf(ScanSession.Page(f.absolutePath, crop = quad, filter = filter, high = true)), io.github.karlagathon.signumpdf.scan.ScannerProvider.SIGNUM); ui { App.home(); App.go(Screen.Scan) }; wait("scan_expand_preview"); Thread.sleep(if (filter == "ORIGINAL") 9000 else 45000); rule.waitForIdle() }
    private fun paper(n: Int, of: Int?): File {
        val b = Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b); c.drawColor(android.graphics.Color.WHITE)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 60f }; c.drawText(L("Lease, part $n", "Ugovor o najmu, dio $n", "Mietvertrag, Teil $n"), 110f, 260f, p); p.textSize = 34f
        for (k in 0 until 22) c.drawText(L("The tenant pays the rent in advance. Paragraph ${n * 30 + k}", "Stanar placa kiriju unaprijed. Stav ${n * 30 + k}", "Der Mieter zahlt die Miete im Voraus. Absatz ${n * 30 + k}"), 110f, 380f + k * 52f, p)
        if (of != null) c.drawText(L("Page $n of $of", "Strana $n od $of", "Seite $n von $of"), 900f, 1680f, p)
        return ScanSession.newFile(ctx, "paper").also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }; b.recycle() }
    }
    private fun scan(numbers: List<Int>, of: Int?) { ui { ScanSession.clear(ctx) }; val f = numbers.map { paper(it, of) }; ScanSession.save(ctx, f.map { ScanSession.Page(it.absolutePath, filter = "ORIGINAL") }, io.github.karlagathon.signumpdf.scan.ScannerProvider.SIGNUM)
        ui { App.home(); App.go(Screen.Scan) }; wait("scan_thumb_1"); Thread.sleep(1500); rule.waitForIdle() }


    @Test fun a_document() { runCatching { instr.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.CAMERA) }
        val sig = io.github.karlagathon.signumpdf.pdf.Overlay("sig", io.github.karlagathon.signumpdf.pdf.OverlayKind.INK, 0, 300f, 520f, 170f, 60f, color = 0xFF1A3C9C.toInt(), strokeWidth = 2.2f, points = (0..160).flatMap { k -> val t = k / 160f; listOf(8f + 150f * t + 9f * kotlin.math.sin(t * 30f), 34f - 16f * kotlin.math.sin(t * 8f) - 13f * kotlin.math.cos(t * 30f) * (1f - .5f * t)) })
        val id = open("Letter", letter); ui { val s = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!; s.setOverlays(s.current.overlays + sig); Prefs.padAway179 = false }; Thread.sleep(1500); wait("dock144_text"); shot("dial")
        safe("phone") { touchSpot(id, Touch159.Kind.PHONE); wait("touched159"); shot("phone"); tap("touched159_close"); gone("touched159") }
        val word = L("Received, thank you", "Primljeno, hvala", "Erhalten, danke"); val mine = io.github.karlagathon.signumpdf.ui.workspace.OverlayRender.measureText(ctx, word, 16f, false).let { (a, b) -> io.github.karlagathon.signumpdf.pdf.Overlay("t", io.github.karlagathon.signumpdf.pdf.OverlayKind.TEXT, 0, 230f, 330f, a, b, text = word, fontSize = 16f) }
        safe("textpanel") { ui { val s = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!; s.setOverlays(s.current.overlays + mine) }; Thread.sleep(900); val (o, s) = rule.runOnUiThread { state(id).pagePlacement[0]!! }; finger(o + Offset(260f * s, 338f * s)); rule.waitUntil(10_000) { rule.runOnUiThread { state(id).selected } == "t" }; Thread.sleep(800); tap("dock144_text"); wait("text180"); Thread.sleep(700); shot("textpanel"); tap("text180_hide"); gone("text180"); ui { state(id).selected = null; val e = io.github.karlagathon.signumpdf.data.Sessions.get(id)!!; e.setOverlays(e.current.overlays.filter { it.id != "t" }) }; Thread.sleep(1500) }
        safe("menu") { wait("dock180_plus"); tap("dock180_plus"); wait("insert180"); Thread.sleep(900); shot("menu"); tap("insert180_hide"); gone("insert180") }
        safe("joystick") { Thread.sleep(500); val (o, s) = rule.runOnUiThread { state(id).pagePlacement[0]!! }; finger(o + Offset(300f * s, 520f * s)); wait("move_pad"); Thread.sleep(800); shot("joystick"); ui { state(id).selected = null }; Thread.sleep(1500) }
        safe("signed") { ui { state(id).selected = null }; Thread.sleep(1200); shot("signed") }
        safe("lock") { ui { state(id).dialog = io.github.karlagathon.signumpdf.ui.workspace.Dlg.ShareSheet }; wait("share159"); Thread.sleep(500); shot("lock"); back() }
        ui { App.closeWorkspace(id); App.home() } }
    @Test fun b_places() { ui { App.home() }; safe("tools") { tap("nav_tools"); Thread.sleep(800); shot("tools"); tap("nav_home") }
        safe("kinds") { ui { ScanSession.clear(ctx); Prefs.lastKind158 = "DOCUMENT"; App.go(Screen.Scan) }; wait("kinds158"); Thread.sleep(1200); shot("kinds"); ui { App.home() } }
        safe("pairs") { val x = L("Lease of the flat", "Ugovor za stan", "Mietvertrag Wohnung"); val y = L("Manual", "Uputstvo", "Anleitung"); val c = L("Copy 2", "Kopija 2", "Kopie 2"); for ((k, n) in listOf(x, y).withIndex()) PdfTools.textToPdf(n + " text ".repeat(40 + k * 60), File(folder, "$n.pdf")); val now = System.currentTimeMillis()
            File(folder, "$x.pdf").let { it.setLastModified(now - 5 * 86_400_000L); it.copyTo(File(folder, "$x (1).pdf")); it.copyTo(File(folder, "$c.pdf")) }; File(folder, "$y.pdf").let { it.setLastModified(now - 86_400_000L); it.copyTo(File(folder, "$y (1).pdf")) }
            tap("nav_files"); wait("files_twins159"); tap("files_twins159"); wait("twins159"); Thread.sleep(1500); shot("pairs"); back(); gone("twins159"); tap("nav_home") } }
    @Test fun c_scans() { runCatching { instr.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.CAMERA) }
        safe("missing") { scan(listOf(1, 2, 4, 5), 5); wait("gap159", 90_000); Thread.sleep(800); shot("missing") }
        safe("save") { scan(listOf(1, 2), null); tap("scan_finish"); if (has("where159")) tap("where159_new"); wait("scan_save_sheet"); Thread.sleep(1500); shot("save") }
        safe("before") { doc("ORIGINAL"); shot("before") }; safe("after") { doc("SIGNUM_D2"); shot("after") } }
    @Test fun d_alone() { safe("wifi") { show { QrScreen159(Qr159.of("WIFI:T:WPA;S:${L("Cafe Guest", "Kafe Gost", "Cafe Gast")};P:${L("Sample1", "Primjer1", "Beispiel1")};;")) {} }; wait("qr159_said"); shot("wifi") }
        safe("card") { val b = asset("card_$lang.jpg").let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }; show { io.github.karlagathon.signumpdf.ui.scan.AfterView160(io.github.karlagathon.signumpdf.ui.scan.Shot160("x", false, io.github.karlagathon.signumpdf.ui.scan.ScanKind.CARD, io.github.karlagathon.signumpdf.ui.scan.Next160.TURN, false, 3), b, {}, {}, {}) }; raw("card") }
        safe("compare") { val t = L("Lease", "Ugovor", "Mietvertrag")
            fun rent(n: Int) = L("The rent is $n euros a month.", "Kirija je $n eura mjesecno.", "Die Miete betraegt $n Euro im Monat.")
            val f = (1..70).joinToString("\n") { L("Paragraph $it of the contract stays as it is.", "Stav $it ugovora ostaje isti.", "Absatz $it des Vertrags bleibt gleich.") }
            val a = File(folder, "$t.pdf"); val b = File(folder, "$t 2.pdf"); PdfTools.textToPdf("$t\n${rent(650)}\n$f", a, 13f); PdfTools.textToPdf("$t\n${rent(690)}\n$f\n${L("The notice period is six months.", "Otkazni rok je sest mjeseci.", "Die Kuendigungsfrist betraegt sechs Monate.")}", b, 13f)
            show { CompareScreen159(a to b) }; wait("compare159"); tap("compare159_go"); wait("changes159"); Thread.sleep(2500); shot("compare") } }
}
