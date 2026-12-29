package io.github.karlagathon.signumpdf.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

enum class ThemeMode { DARK, LIGHT, SYSTEM }
enum class ReadTheme { LIGHT, DARK, SEPIA, NIGHT }

data class RecentDoc(
    val uri: String,
    val name: String,
    val size: Long,
    val mime: String,
    val lastOpened: Long,
    /** real file path when Signum may read all files (re-opens even if the sharing app's grant expired) */
    val path: String? = null,
    val favorite: Boolean = false,
)

/** Small app-side settings store. No document content is ever written here. */
/** Buttons of the document's bottom bar; order and visibility are chosen by the user. */
enum class BarItem { SIGNATURE, TEXT, DRAW, SHAPE, NOTE, IMAGE, DATE, ERASER, FORMS, SEARCH, SMART_READ, PRINT, SHARE, SAVE }

object Prefs {
    private val defaultBarOff = setOf(BarItem.PRINT, BarItem.SHARE, BarItem.SAVE)
    /** (item, shown) in the user's order; new items appear at the end */
    var toolbar by mutableStateOf(BarItem.entries.map { it to (it !in defaultBarOff) })
        private set
    fun putToolbar(list: List<Pair<BarItem, Boolean>>) {
        toolbar = list
        sp.edit().putString("toolbar", list.joinToString(",") { "${it.first.name}:${if (it.second) 1 else 0}" }).apply()
    }
    private fun loadToolbar(): List<Pair<BarItem, Boolean>> {
        val raw = sp.getString("toolbar", null) ?: return BarItem.entries.map { it to (it !in defaultBarOff) }
        val saved = raw.split(',').mapNotNull { e -> val (n, v) = e.split(':').let { it.getOrNull(0) to it.getOrNull(1) }; runCatching { BarItem.valueOf(n!!) to (v == "1") }.getOrNull() }
        return saved + BarItem.entries.filter { b -> saved.none { it.first == b } }.map { it to false }
    }

    private lateinit var sp: SharedPreferences

    var themeMode by mutableStateOf(ThemeMode.DARK)
        private set
    var recents by mutableStateOf<List<RecentDoc>>(emptyList())
        private set
    var keepHistory by mutableStateOf(true)
        @JvmName("putKeepHistoryState") private set
    var signatureLock by mutableStateOf(false)
        @JvmName("putSignatureLockState") private set
    var readFontSize by mutableStateOf(19f)
    var readLineSpacing by mutableStateOf(1.45f)
    var readMargin by mutableStateOf(20f)
    var readTheme by mutableStateOf(ReadTheme.LIGHT)
    /** 1.4.0 Smart Read: SERIF / SANS / MONO and keep the screen on while reading */
    var readFont by mutableStateOf("SERIF")
    var readKeepOn by mutableStateOf(false)
    var flattenOnSave by mutableStateOf(true)
    var scanAutoEdges = true
    /** use the phone's smart document scanner (Google Play services, on-device) when available */
    var scanSmart by mutableStateOf(false)
        private set

    var languageSetupNeeded by mutableStateOf(false)
        private set

    fun finishLanguageSetup() {
        sp.edit().putBoolean("language_setup_done", true).apply()
        languageSetupNeeded = false
    }

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("signum", Context.MODE_PRIVATE)
        // Existing installs already have preferences, including the previous toolbar migration marker.
        // Record the decision before initializing preferences so a fresh install still prompts after a restart.
        if (!sp.contains("language_setup_done")) {
            sp.edit().putBoolean("language_setup_done", sp.all.isNotEmpty()).apply()
        }
        languageSetupNeeded = !sp.getBoolean("language_setup_done", false)
        // 1.8.1: papers start with SD3 (owner 27.12.2026); who had SD2 as the start gets it once, any other choice stays. After the question about the language: a new install must still be empty there
        if (!sp.contains("sd3_start181")) sp.edit().apply { if (sp.getString("scan_start_filter_DOCUMENT", null) == "SIGNUM_D2") remove("scan_start_filter_DOCUMENT") }.putBoolean("sd3_start181", true).apply()
        themeMode = runCatching { ThemeMode.valueOf(sp.getString("theme", "DARK")!!) }.getOrDefault(ThemeMode.DARK)
        keepHistory = sp.getBoolean("history", true)
        signatureLock = sp.getBoolean("sig_lock", false)
        readFontSize = sp.getFloat("r_size", 19f)
        readLineSpacing = sp.getFloat("r_line", 1.45f)
        readMargin = sp.getFloat("r_margin", 20f)
        readTheme = runCatching { ReadTheme.valueOf(sp.getString("r_theme2", "LIGHT")!!) }.getOrDefault(ReadTheme.LIGHT)
        readFont = sp.getString("r_font", "SERIF")!!; readKeepOn = sp.getBoolean("r_keep_on", false)
        flattenOnSave = sp.getBoolean("flatten", true)
        scanAutoEdges = sp.getBoolean("scan_auto", true)
        scanSmart = sp.getBoolean("scan_smart2", false)
        val savedRecents = loadRecents().sortedByDescending { it.lastOpened }
        val distinctRecents = mutableListOf<RecentDoc>()
        savedRecents.forEach { doc ->
            val index = distinctRecents.indexOfFirst { sameRecent(it, doc) }
            if (index < 0) distinctRecents += doc else {
                val newest = distinctRecents[index]
                distinctRecents[index] = newest.copy(
                    favorite = newest.favorite || doc.favorite, path = newest.path ?: doc.path,
                )
            }
        }
        recents = distinctRecents.take(30)
        if (recents != savedRecents) storeRecents()
        if (!sp.getBoolean("toolbar_v112", false)) {
            sp.edit().remove("toolbar").putBoolean("toolbar_v112", true).apply()
        }
        toolbar = loadToolbar()
        snap144 = sp.getBoolean("b144_snap", true); guides144 = sp.getBoolean("b144_guides", true)
        feedback144 = sp.getBoolean("b144_feedback162", false)
        unsavedWarn144 = sp.getBoolean("b144_unsaved_warn", true); autoRecovery144 = sp.getBoolean("b144_auto_recovery", true)
        recoverySeconds144 = sp.getInt("b144_recovery_s", 10).coerceIn(5, 300); recoveryDays144 = sp.getInt("b144_recovery_d", 7).coerceIn(1, 30)
        favorites = sp.getStringSet("favs", emptySet())!!.toSet()
        // 1.4.4: favourites live in their own list; stars saved inside the history move there once
        favoriteDocs = loadFavoriteDocs()
        if (!sp.contains("fav_docs")) {
            favoriteDocs = savedRecents.filter { it.favorite }.fold(emptyList()) { acc, d -> if (acc.any { sameRecent(it, d) }) acc else acc + d }
            storeFavoriteDocs()
        }
        easyView = sp.getBoolean("easy_view", false)
        profileName = sp.getString("p_name", "")!!; profileEmail = sp.getString("p_mail", "")!!
        profilePhoto = sp.getString("p_photo", "")!!.ifEmpty { null }
        appLock = sp.getBoolean("app_lock", false)
        nightView = sp.getBoolean("night_view", false)
        sepia157 = sp.getBoolean("paper_sepia157", false)
        touch159State = sp.getBoolean("touch159", true)
        dial179State = sp.getBoolean("dial179", true)
        darkPagesMode = sp.getInt("dark_pages", if (nightView) 2 else 0).coerceIn(0, 2)
        textSize = sp.getInt("text_size", 1).coerceIn(0, 3)
        aiSummary = sp.getBoolean("ai_summary_on", false)
        lastTextStyle = sp.getString("last_text_style", "") ?: ""
        palettePortrait = sp.getString("palette_pos_portrait", "") ?: ""
        paletteLandscape = sp.getString("palette_pos_landscape", "") ?: ""
        smartFill = sp.getBoolean("smart_fill", true)
        penStyle = sp.getString("pen_style", "PEN") ?: "PEN"
        penWidth = sp.getFloat("pen_width", 1.6f)
        penColor = sp.getInt("pen_color", 0xFF1A237E.toInt())
        penOpacity = sp.getFloat("pen_opacity", 1f)
        hiddenTips = sp.getStringSet("hidden_tips", emptySet())!!.toSet()
        updateCheck = sp.getBoolean("update_check", true)
        reading159 = loadRecents("continue_kept159")
        continueHidden152 = sp.getStringSet("continue_hidden152", null)?.toSet() ?: emptySet()
        scanPaper = "FIT"
        scanOrientation = "AUTO"
        scanMargin = sp.getFloat("scan_margin", 24f)
        scanRealSize = "FIT"
    }

    // 1.2.3 item 07: the draw panel remembers the last pen, width, colour and opacity
    var penStyle = "PEN"; private set
    var penWidth = 1.6f; private set
    var penColor = 0xFF1A237E.toInt(); private set
    var penOpacity = 1f; private set
    fun putPen(style: String, width: Float, color: Int, opacity: Float) {
        penStyle = style; penWidth = width; penColor = color; penOpacity = opacity
        sp.edit().putString("pen_style", style).putFloat("pen_width", width).putInt("pen_color", color).putFloat("pen_opacity", opacity).apply()
    }

    // 1.2.3 item 06: optional help per tool ("Don't show again"); safety warnings are never hidden this way
    var hiddenTips by mutableStateOf<Set<String>>(emptySet()); private set
    fun hideTip(key: String) { hiddenTips = hiddenTips + key; sp.edit().putStringSet("hidden_tips", hiddenTips).apply() }
    fun resetTips() { hiddenTips = emptySet(); sp.edit().remove("hidden_tips").apply() }
    /** 1.4.0: one-time hints are shown a few times only (key → how often it was shown); scrolling/using retires it */
    fun hintShown(key: String): Int = sp.getInt("hint_n_$key", 0)
    fun bumpHint(key: String) { sp.edit().putInt("hint_n_$key", hintShown(key) + 1).apply() }
    fun retireHint(key: String) { sp.edit().putInt("hint_n_$key", 99).apply() }
    fun showHint(key: String, times: Int = 4): Boolean = key !in hiddenTips && hintShown(key) < times

    // Paper and orientation are kept for the current app session. Custom margins remain a preference.
    var scanPaper by mutableStateOf("FIT"); private set
    var scanOrientation by mutableStateOf("AUTO"); private set
    var scanMargin by mutableStateOf(24f); private set
    var scanRealSize by mutableStateOf("FIT"); private set
    fun putScanLayout(paper: String, orientation: String, margin: Float, realSize: String = "FIT") {
        scanPaper = paper; scanOrientation = orientation; scanMargin = margin; scanRealSize = realSize
        sp.edit().putFloat("scan_margin", margin).apply()
    }
    /** 1.6.0: paper and margin every new scan of papers begins with (Settings, Scanning, Document); changed on a page they count for that scan only */
    var startPaper160: String
        get() = sp.getString("start_paper160", "FIT") ?: "FIT"
        set(v) { sp.edit().putString("start_paper160", v).apply(); layoutToStart160() }
    var startMargin160: Float
        get() = sp.getFloat("start_margin160", scanMargin)
        set(v) { sp.edit().putFloat("start_margin160", v).apply(); layoutToStart160() }
    fun layoutToStart160() {
        if (sp.contains("start_paper160")) { scanPaper = startPaper160; scanRealSize = "FIT" }
        if (sp.contains("start_margin160")) scanMargin = startMargin160
    }

    // 1.2.3 item 03: Smart Update check at start (default on)
    var updateCheck by mutableStateOf(true); private set
    fun putUpdateCheck(on: Boolean) { updateCheck = on; sp.edit().putBoolean("update_check", on).apply() }

    fun setTheme(m: ThemeMode) { themeMode = m; sp.edit().putString("theme", m.name).apply() }
    fun setSignatureLock(on: Boolean) { signatureLock = on; sp.edit().putBoolean("sig_lock", on).apply() }
    fun putScanAutoEdges(on: Boolean) { scanAutoEdges = on; sp.edit().putBoolean("scan_auto", on).apply() }
    fun putScanSmart(on: Boolean) { scanSmart = on; sp.edit().putBoolean("scan_smart2", on).apply() }
    fun setFlatten(on: Boolean) { flattenOnSave = on; sp.edit().putBoolean("flatten", on).apply() }
    fun saveReader() {
        sp.edit().putFloat("r_size", readFontSize).putFloat("r_line", readLineSpacing)
            .putFloat("r_margin", readMargin).putString("r_theme2", readTheme.name)
            .putString("r_font", readFont).putBoolean("r_keep_on", readKeepOn).apply()
    }

    @Synchronized
    fun setKeepHistory(on: Boolean) {
        keepHistory = on
        sp.edit().putBoolean("history", on).apply()
        if (!on) { clearRecents(keepReading = false); RecentCopies.clear() }
    }

    @Synchronized
    fun addRecent(doc: RecentDoc) {
        if (!keepHistory) return
        val matching = recents.filter { sameRecent(it, doc) }
        val updated = doc.copy(
            favorite = false,
            path = doc.path ?: matching.firstNotNullOfOrNull { it.path },
        )
        recents = (listOf(updated) + recents.filterNot { it in matching }).take(30)
        storeRecents()
        if (reading159.any { sameRecent(it, doc) }) keepReading159(reading159.filterNot { sameRecent(it, doc) })
        // 1.5.2: a document removed from "Continue reading" comes back there once it is opened again
        if (continueHidden152.isNotEmpty()) hideContinue152(continueHidden152 - doc.uri - matching.map { it.uri }.toSet())
    }

    @Synchronized
    fun removeRecent(uri: String) {
        recents = recents.filterNot { it.uri == uri }
        storeRecents()
        if (reading159.any { it.uri == uri }) keepReading159(reading159.filterNot { it.uri == uri })
    }

    /** taken out of "Recent documents" by the user: what is being read stays under "Continue reading" */
    @Synchronized
    fun forgetRecent159(uri: String) {
        val stays = continueReading152().filter { it.uri == uri }
        removeRecent(uri)
        if (stays.isNotEmpty()) keepReading159(stays + reading159)
    }

    /** 1.6.1: one file has a new name: it stays in its place in Recents, in Favourites (both lists) and under "Continue reading" */
    @Synchronized
    fun renamed161(old: RecentDoc, new: RecentDoc) {
        fun same(d: RecentDoc) = sameRecent(d, old) || (old.path != null && d.path == old.path)
        fun change(d: RecentDoc) = if (same(d)) d.copy(uri = if (d.uri == old.uri || new.uri != old.uri) new.uri else d.uri, name = new.name, path = if (d.path == null) null else new.path) else d
        if (recents.any(::same)) { recents = recents.map(::change); storeRecents() }
        if (favoriteDocs.any(::same)) { favoriteDocs = favoriteDocs.map(::change); storeFavoriteDocs() }
        if (reading159.any(::same)) keepReading159(reading159.map(::change))
        val from = old.path; val to = new.path
        if (from != null && to != null && from != to) moveFavorite(from, to)
        if (new.uri != old.uri) { setPagePosition(new.uri, pagePosition(old.uri)); setPageCount151(new.uri, pageCount151(old.uri)) }
    }

    /**
     * 1.4.4 (owner 17.12.2026): Favourites are their own list, fully independent of the history. Removing a document
     * from Recents (or clearing / switching off the history, or the 30-entry limit) never takes it out of Favourites,
     * removing a favourite never touches Recents, and neither ever deletes the PDF itself.
     */
    var favoriteDocs by mutableStateOf<List<RecentDoc>>(emptyList())
        private set

    fun isFavoriteDoc(doc: RecentDoc): Boolean =
        favoriteDocs.any { sameRecent(it, doc) } || (doc.path != null && doc.path in favorites)

    @Synchronized
    fun setFavoriteDoc(doc: RecentDoc, on: Boolean) {
        val rest = favoriteDocs.filterNot { sameRecent(it, doc) }
        favoriteDocs = if (on) listOf(doc.copy(favorite = true)) + rest else rest
        storeFavoriteDocs()
        // the Files screen stars by device path: keep the same star there
        doc.path?.let { p -> if ((p in favorites) != on) toggleFavorite(p) }
    }

    /** a favourite whose file was renamed or moved keeps its star */
    @Synchronized
    fun replaceFavoriteDoc(old: RecentDoc, new: RecentDoc) {
        if (favoriteDocs.none { sameRecent(it, old) }) return
        favoriteDocs = favoriteDocs.map { if (sameRecent(it, old)) new.copy(favorite = true) else it }
        storeFavoriteDocs()
    }

    @Synchronized
    fun setFavorite(uri: String, on: Boolean) {
        val doc = recents.firstOrNull { it.uri == uri } ?: favoriteDocs.firstOrNull { it.uri == uri } ?: return
        setFavoriteDoc(doc, on)
    }

    private fun storeFavoriteDocs() {
        val arr = JSONArray()
        favoriteDocs.forEach {
            arr.put(JSONObject().put("u", it.uri).put("n", it.name).put("s", it.size).put("m", it.mime).put("t", it.lastOpened).put("p", it.path ?: ""))
        }
        sp.edit().putString("fav_docs", arr.toString()).apply()
    }

    private fun loadFavoriteDocs(): List<RecentDoc> = runCatching {
        val arr = JSONArray(sp.getString("fav_docs", "[]"))
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            RecentDoc(o.getString("u"), o.getString("n"), o.optLong("s"), o.optString("m"), o.optLong("t"), o.optString("p").ifEmpty { null }, true)
        }
    }.getOrDefault(emptyList())

    private fun sameRecent(a: RecentDoc, b: RecentDoc): Boolean {
        if (a.uri == b.uri) return true
        fun documentIdentity(value: String): Pair<String, String>? {
            val uri = android.net.Uri.parse(value)
            if (uri.scheme != "content") return null
            val authority = uri.authority ?: return null
            val id = runCatching { android.provider.DocumentsContract.getDocumentId(uri) }.getOrNull()
            return id?.let { authority to it }
        }
        val document = documentIdentity(a.uri)
        if (document != null && document == documentIdentity(b.uri)) return true
        fun localIdentity(doc: RecentDoc): String? {
            val uri = android.net.Uri.parse(doc.uri)
            val path = doc.path ?: if (uri.scheme == "file") uri.path else null
            if (path == null) return null
            return runCatching { java.io.File(path).canonicalPath }.getOrNull()
        }
        val local = localIdentity(a)
        return local != null && local == localIdentity(b)
    }
    /** date/time insert: kind 0 date, 1 time, 2 both; pattern index; 24h clock */
    var dtKind: Int
        get() = sp.getInt("dt_kind", 0)
        set(v) { sp.edit().putInt("dt_kind", v).apply() }
    var dtPattern: Int
        get() = sp.getInt("dt_pat", 0)
        set(v) { sp.edit().putInt("dt_pat", v).apply() }
    var dt24: Boolean
        get() = sp.getBoolean("dt_24", true)
        set(v) { sp.edit().putBoolean("dt_24", v).apply() }
    var cyrillicOcr: Boolean
        get() = sp.getBoolean("ocr_cyrillic", false)
        set(value) { sp.edit().putBoolean("ocr_cyrillic", value).apply() }
    var scanAutoCapture: Boolean
        get() = sp.getBoolean("scan_autocap", true)
        set(v) { sp.edit().putBoolean("scan_autocap", v).apply() }
    /** 1.5.0 (owner 21.12.2026): "Više stranica zaredom" — off = one picture, then the scan preview */
    var scanContinuous150: Boolean
        get() = sp.getBoolean("scan_continuous150", false)
        set(v) { sp.edit().putBoolean("scan_continuous150", v).apply() }
    /** 1.6.0: how long a picture stays after it was taken, in seconds; 0 = not at all, -1 = until touched ([key] see afterKey160) */
    fun after160(key: String): Int = sp.getInt("after160_$key", io.github.karlagathon.signumpdf.ui.scan.afterDefault160(key))
    fun setAfter160(key: String, seconds: Int) { sp.edit().putInt("after160_$key", seconds).apply() }
    /** 1.6.0: the save screen: "More options" stays as it was left, and where a scan goes (false = Documents/Signum at once) */
    /** 1.6.6: where scans are saved; 1.7.8: see SavePlace178 (empty = Documents, "downloads", or the address of a chosen folder) */
    var saveTree166: String
        get() = sp.getString("save_tree166", "").orEmpty()
        set(v) { sp.edit().putString("save_tree166", v).apply() }
    /** 1.7.8: a Signum folder with one folder for each kind. Whoever had chosen a folder before keeps it as it was, without new folders in it */
    var saveSort178: Boolean
        get() = sp.getBoolean("save_sort178", saveTree166.isEmpty())
        set(v) { sp.edit().putBoolean("save_sort178", v).apply() }
    /** 1.7.8: how calmly the camera takes a picture, see scan/Speed178 */
    var scanSpeed178: io.github.karlagathon.signumpdf.scan.Speed178
        get() = io.github.karlagathon.signumpdf.scan.Speed178.of(sp.getString("scan_speed178", null))
        set(v) { sp.edit().putString("scan_speed178", v.name).apply() }
    /** 1.7.8: the window about SD2 was shown once */
    /** 1.8.0: the payment pages for a coffee, as the update list of Signum names them */
    var support180: String
        get() = sp.getString("support180", "") ?: ""
        set(v) { sp.edit().putString("support180", v).apply() }
    /** 1.7.9: when he last went on to PayPal; the cup is quiet for 30 days then */
    var cupWent179: Long
        get() = sp.getLong("cup_went179", 0L)
        set(v) { sp.edit().putLong("cup_went179", v).apply() }
    var sd2Seen178: Boolean
        get() = sp.getBoolean("sd2_seen178", false)
        set(v) { sp.edit().putBoolean("sd2_seen178", v).apply() }
    var saveMore160: Boolean
        get() = sp.getBoolean("save_more160", false)
        set(v) { sp.edit().putBoolean("save_more160", v).apply() }
    var saveAsk160: Boolean
        get() = sp.getBoolean("save_ask160", false)
        set(v) { sp.edit().putBoolean("save_ask160", v).apply() }
    /** 1.5.9: numbers, dates and addresses on a page can be touched (thin gold line) */
    var touch159: Boolean
        get() = touch159State
        set(v) { touch159State = v; sp.edit().putBoolean("touch159", v).apply() }
    private var touch159State by mutableStateOf(true)
    /** 1.7.9: the joystick was put away; it comes only when it is called */
    var padAway179: Boolean
        get() = sp.getBoolean("pad_away179", false)
        set(v) { sp.edit().putBoolean("pad_away179", v).apply() }
    /** 1.7.9: Text, Shapes and the joystick on the left of every document */
    var dial179: Boolean
        get() = dial179State
        set(v) { dial179State = v; sp.edit().putBoolean("dial179", v).apply() }
    private var dial179State by mutableStateOf(true)
    /** 1.5.9 the wide magnifier: how large, whole sentence or the page itself, paper (0 white, 1 cream, 2 black) */
    var lensZoom159: Int
        get() = sp.getInt("lens_zoom159", 1).coerceIn(0, 4)
        set(v) { sp.edit().putInt("lens_zoom159", v).apply() }
    /** how often it was said that a held word is chosen (1.6.0) */
    /** 1.6.2: what "Text" does is said once */
    var firstOcr162: Boolean
        get() = sp.getBoolean("first_ocr162", true)
        set(v) { sp.edit().putBoolean("first_ocr162", v).apply() }
    var lensHow160: Int
        get() = sp.getInt("lens_how160", 0)
        set(v) { sp.edit().putInt("lens_how160", v).apply() }
    var lensWords159: Boolean
        get() = sp.getBoolean("lens_words159", false)
        set(v) { sp.edit().putBoolean("lens_words159", v).apply() }
    var lensPaper159: Int
        get() = sp.getInt("lens_paper159", 0).coerceIn(0, 2)
        set(v) { sp.edit().putInt("lens_paper159", v).apply() }
    /** 1.5.8: the kind that was scanned last stands in the middle */
    var lastKind158: String
        get() = sp.getString("scan_last_kind158", "DOCUMENT") ?: "DOCUMENT"
        set(v) { sp.edit().putString("scan_last_kind158", v).apply() }
    /** next update: "Easy view" (larger text and buttons, stronger contrast); observable so the UI switches at once */
    var easyView by mutableStateOf(false)
        private set
    fun putEasyView(on: Boolean) { easyView = on; sp.edit().putBoolean("easy_view", on).apply() }
    /** next update: the first-start introduction was shown */
    var introDone: Boolean
        get() = sp.getBoolean("intro_done", false)
        set(v) { sp.edit().putBoolean("intro_done", v).apply() }
    /** 1.2.6 S03: shake tolerance for automatic capture (ON = tolerant, OFF = strict stability); default ON */
    /** 1.2.7: the filters were opened once — the small dot on the Filter button is no longer shown */
    var scanFiltersSeen: Boolean
        get() = sp.getBoolean("scan_filters_seen", false)
        set(v) { sp.edit().putBoolean("scan_filters_seen", v).apply() }
    var scanFlashMode: Int
        get() = sp.getInt("scan_flash_mode", 0).coerceIn(0, 2)
        set(value) { sp.edit().putInt("scan_flash_mode", value).apply() }

    internal var scannerSelection: io.github.karlagathon.signumpdf.scan.ScannerSelection
        get() = io.github.karlagathon.signumpdf.scan.ScannerSelection.entries
            .firstOrNull { it.name == sp.getString("scanner_selection", null) }
            // 1.4.5: SIGNUM SCANNER is the default; the retired "Smart" choice counts as SIGNUM
            ?.let { if (it == io.github.karlagathon.signumpdf.scan.ScannerSelection.SMART) io.github.karlagathon.signumpdf.scan.ScannerSelection.SIGNUM else it }
            ?: io.github.karlagathon.signumpdf.scan.ScannerSelection.SIGNUM
        set(value) { sp.edit().putString("scanner_selection", value.name).apply() }

    /** 1.4.6 item 7: LEAN (live) + SA24 (after capture) first in the corner chain; on by default, one switch turns both off */
    var atlasDetectors: Boolean
        get() = sp.getBoolean("atlas_detectors_146", true)
        set(v) { sp.edit().putBoolean("atlas_detectors_146", v).apply() }

    /** redesign 1.4.3: shaking hand 0 (steady) … 10 (shakes a lot); default 6. Older on/off setting maps to 7 / 4. */
    var scanShakeLevel: Int
        get() = if (sp.contains("scan_shake_level")) sp.getInt("scan_shake_level", 6).coerceIn(0, 10)
            else if (sp.contains("scan_shake_tolerant")) (if (sp.getBoolean("scan_shake_tolerant", false)) 7 else 4) else 6
        set(v) { sp.edit().putInt("scan_shake_level", v.coerceIn(0, 10)).apply() }
    /** allowed outline movement as a fraction of the frame: level 0 = 1.2 %, 6 = 4.1 %, 10 = 6 % */
    val scanShakeTolerance: Float get() = .012f + scanShakeLevel * .0048f
    var scanShakeTolerant: Boolean
        get() = scanShakeLevel >= 6
        set(v) { scanShakeLevel = if (v) 7 else 4 }
    /** redesign 1.4.9 Printing: defaults handed to Android's print dialog (the user can still change them there) */
    var printPaper: String
        get() = sp.getString("print_paper", "A4") ?: "A4"
        set(v) { sp.edit().putString("print_paper", v).apply() }
    var printMono: Boolean
        get() = sp.getBoolean("print_mono", false)
        set(v) { sp.edit().putBoolean("print_mono", v).apply() }
    var printDuplex: Boolean
        get() = sp.getBoolean("print_duplex", false)
        set(v) { sp.edit().putBoolean("print_duplex", v).apply() }
    /** beta.26 (1.4.5): people whose signatures are kept besides the user (names as typed, one per line) */
    var signaturePeople: List<String>
        get() = (sp.getString("sig_people", "") ?: "").split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        set(v) { sp.edit().putString("sig_people", v.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n")).apply() }
    /** beta.26 (1.4.5): the date is added under a stamp's text by default */
    var stampDate: Boolean
        get() = sp.getBoolean("stamp_date", true)
        set(v) { sp.edit().putBoolean("stamp_date", v).apply() }
    /** beta.26 (1.4.5): own stamps, JSON array of {t: text, c: colour, r: round, m: middle text} */
    var customStamps: String
        get() = sp.getString("custom_stamps", "[]") ?: "[]"
        set(v) { sp.edit().putString("custom_stamps", v).apply() }
    /** beta.26 (1.4.7): remind on the start screen when the last backup is older than 30 days */
    var backupReminder: Boolean
        get() = sp.getBoolean("backup_reminder", true)
        set(v) { sp.edit().putBoolean("backup_reminder", v).apply() }
    /** beta.26 (1.4.4): Save — 0 = the same file, 1 = a new copy, 2 = ask every time */
    /**
     * 1.4.5 item 17 (owner: "everything can be changed"): order and on/off of the main bar and of the Edit / Insert
     * lists. Stored as "id:1,id:0,…"; ids the app adds later appear at the end, switched on.
     */
    fun barLayout145(key: String, defaults: List<String>): List<Pair<String, Boolean>> {
        val saved = sp.getString("bar145_$key", null)?.split(',')?.mapNotNull { e ->
            val p = e.split(':'); if (p.size == 2 && p[0] in defaults) p[0] to (p[1] == "1") else null
        }.orEmpty().distinctBy { it.first }
        return saved + defaults.filter { d -> saved.none { it.first == d } }.map { it to true }
    }
    /** 1.6.9: the saved choice as it is, null when nothing was ever chosen */
    fun savedBar169(key: String): List<Pair<String, Boolean>>? = sp.getString("bar145_$key", null)?.split(',')?.mapNotNull { e ->
        val p = e.split(':'); if (p.size == 2) p[0] to (p[1] == "1") else null
    }
    fun setBarLayout145(key: String, layout: List<Pair<String, Boolean>>?) {
        if (layout == null) sp.edit().remove("bar145_$key").apply()
        else sp.edit().putString("bar145_$key", layout.joinToString(",") { "${it.first}:${if (it.second) 1 else 0}" }).apply()
        barRevision145++
    }
    /** 1.4.5 item 36: the last alignment, used for the next new text */
    val textAlign145: Int get() = sp.getInt("text_align145", 0).coerceIn(0, 3)
    fun putTextAlign145(v: Int) { sp.edit().putInt("text_align145", v.coerceIn(0, 3)).apply() }

    /** 1.4.5 item 18: see-through amount of new highlights (0.1 … 0.9) */
    val markOpacity145: Float get() = sp.getFloat("mark_opacity145", 0.42f).coerceIn(0.1f, 0.9f)
    fun putMarkOpacity145(v: Float) {
        sp.edit().putFloat("mark_opacity145", v.coerceIn(0.1f, 0.9f)).apply()
        io.github.karlagathon.signumpdf.pdf.PdfTools.highlightOpacity = v.coerceIn(0.1f, 0.9f)
    }
    /** bumped on every change so the bars recompose */
    var barRevision145 by mutableStateOf(0)

    /** 1.4.5 item 26: the last format chosen in a format sheet (per sheet), pre-selected next time */
    fun lastFormat(key: String): String? = sp.getString("fmt_last_$key", null)
    fun setLastFormat(key: String, id: String) { sp.edit().putString("fmt_last_$key", id).apply() }

    var saveMode: Int
        get() = sp.getInt("save_mode", 2).coerceIn(0, 2)
        set(v) { sp.edit().putInt("save_mode", v.coerceIn(0, 2)).apply() }
    /** beta.26 (1.4.4): tap near a date label offers today's date */
    var offerDate: Boolean
        get() = sp.getBoolean("offer_date", true)
        set(v) { sp.edit().putBoolean("offer_date", v).apply() }
    /** beta.26 (1.4.4): tap on a signature line offers a signature */
    var offerSignature: Boolean
        get() = sp.getBoolean("offer_signature", true)
        set(v) { sp.edit().putBoolean("offer_signature", v).apply() }
    /** beta.26 (1.4.4): list empty form fields before saving and sharing */
    var checkEmptyFields: Boolean
        get() = sp.getBoolean("check_empty_fields", true)
        set(v) { sp.edit().putBoolean("check_empty_fields", v).apply() }
    /** beta.26 (1.4.4 Fonts): favourite and recently used font ids */
    var favouriteFonts: Set<String>
        get() = sp.getStringSet("fav_fonts", emptySet())?.toSet() ?: emptySet()
        set(v) { sp.edit().putStringSet("fav_fonts", v).apply() }
    var recentFonts: List<String>
        get() = (sp.getString("recent_fonts", "") ?: "").split(',').filter { it.isNotEmpty() }
        set(v) { sp.edit().putString("recent_fonts", v.distinct().take(4).joinToString(",")).apply() }
    /** beta.26 (1.6): the last own colour chosen with "+" (0 = none yet) */
    var customColour: Int
        get() = sp.getInt("custom_colour", 0)
        set(v) { sp.edit().putInt("custom_colour", v).apply() }
    /** beta.26 (1.4.3 rest): continuous pages are finished in the background so the camera never waits */
    var scanBackground: Boolean
        get() = sp.getBoolean("scan_background", true)
        set(v) { sp.edit().putBoolean("scan_background", v).apply() }
    /** beta.26: shutter sound and a short vibration when a page is taken */
    var scanSound: Boolean
        get() = sp.getBoolean("scan_sound", true)
        set(v) { sp.edit().putBoolean("scan_sound", v).apply() }
    var scanVibrate: Boolean
        get() = sp.getBoolean("scan_vibrate", true)
        set(v) { sp.edit().putBoolean("scan_vibrate", v).apply() }
    /** 15.12.2026: faster shutter (no multi-frame processing of the phone); off = best quality */
    var scanFast: Boolean
        get() = sp.getBoolean("scan_fast", false)
        set(v) { sp.edit().putBoolean("scan_fast", v).apply() }
    /** 1.12: HDR — three exposures merged into one page (slower, for strong light and shadows) */
    var scanHdr: Boolean
        get() = sp.getBoolean("scan_hdr", false)
        set(v) { sp.edit().putBoolean("scan_hdr", v).apply() }
    /** beta.26: quality of the page image in the PDF: 0 = smaller file, 1 = standard, 2 = best (print) */
    var scanQuality: Int
        get() = sp.getInt("scan_quality", 1).coerceIn(0, 2)
        set(v) { sp.edit().putInt("scan_quality", v.coerceIn(0, 2)).apply() }
    /** redesign 1.4.3: the filter a new page of each kind starts with ("AUTO" = Signum picks) */
    fun scanStartFilter(kind: String): String = sp.getString("scan_start_filter_$kind", null) ?: if (kind == "PASSPORT") scanStartFilter("CARD") else startLook160(kind)
    /** 1.6.0 (owner 23.12.2026): what each kind begins with until the user chooses something else. 1.7.8 (owner 26.12.2026): paper documents begin with SD2. 1.8.1 (owner 27.12.2026): papers with SD3, business cards with Auto like the other cards */
    fun startLook160(kind: String): String = when (kind) { "DOCUMENT" -> "SIGNUM_D3"; "WHITEBOARD" -> "WHITEBOARD"; "BOOK" -> "DOCUMENT_BW"; else -> "AUTO" }
    fun setScanStartFilter(kind: String, filter: String) { sp.edit().putString("scan_start_filter_$kind", filter).apply() }
    /** 1.2.6 S04: remembered open-book choice ("left", "right", "both", "whole"); empty = ask each time (1.5.8: both pages unless chosen otherwise) */
    var scanBookChoice: String
        get() = sp.getString("scan_book_choice", "both") ?: ""
        set(v) { sp.edit().putString("scan_book_choice", v).apply() }
    // ---------------- 1.4.4 Smart Editing (owner's package 17.12.2026)
    /** SHAPES defaults: colour and line thickness, kept until changed */
    var shapeColor144: Int
        get() = sp.getInt("b144_shape_color", 0xFF1A237E.toInt())
        set(v) { sp.edit().putInt("b144_shape_color", v).apply() }
    var shapeWidth144: Float
        get() = sp.getFloat("b144_shape_width", 2f)
        set(v) { sp.edit().putFloat("b144_shape_width", v).apply() }
    var shapeFilled144: Boolean
        get() = sp.getBoolean("b144_shape_filled", false)
        set(v) { sp.edit().putBoolean("b144_shape_filled", v).apply() }
    /** joystick size: 70 % of the original by default, changed by dragging its corner */
    var padScale144: Float
        get() = sp.getFloat("b144_pad_scale", 0.7f)
        set(v) { sp.edit().putFloat("b144_pad_scale", v).apply() }
    /** 1.4.9: where the Text / Shapes panels were left (px from top-left, NaN = default) and their size */
    fun panel149(key: String): Triple<Float, Float, Float> = Triple(sp.getFloat("p149_${key}_x", Float.NaN),
        sp.getFloat("p149_${key}_y", Float.NaN), sp.getFloat("p149_${key}_s", 1f))
    /** 1.5.4: the marking bar — its height on the screen (0 … 1) and the side it was last hidden at */
    /** 1.5.6: colour, line strength and opacity of each marking tool, as "argb;width;opacity" */
    fun markStyle156(key: String): String? = sp.getString("mark_style156_$key", null)
    fun putMarkStyle156(key: String, v: String) { sp.edit().putString("mark_style156_$key", v).apply() }
    /** 1.5.6: own colours, the last one first */
    var ownColours156: List<Int>
        get() = sp.getString("own_colours156", "").orEmpty().split(',').mapNotNull { it.toIntOrNull() }
        set(v) { sp.edit().putString("own_colours156", v.distinct().take(5).joinToString(",")).apply() }
    /** 1.5.7: where a bar was left (share of the free room), upright and lying down apart */
    fun barX157(key: String, lying: Boolean): Float = sp.getFloat("bar166_${key}_${lying}_x", .5f).coerceIn(0f, 1f)
    fun barY157(key: String, lying: Boolean): Float = sp.getFloat("bar166_${key}_${lying}_y", 1f).coerceIn(0f, 1f)
    fun putBar157(key: String, lying: Boolean, x: Float, y: Float) { sp.edit().putFloat("bar166_${key}_${lying}_x", x).putFloat("bar166_${key}_${lying}_y", y).apply() }
    /** 1.5.7: the pages of a document look like old paper (display only) */
    var sepia157 by mutableStateOf(false)
        private set
    fun putSepia157(on: Boolean) { sepia157 = on; sp.edit().putBoolean("paper_sepia157", on).apply() }
    /** 1.8.0: where a menu was put by hand, as a share of the free room; NaN = never moved, it finds its place itself. Upright and lying apart. */
    fun sheet180(key: String, lying: Boolean): Pair<Float, Float> = sp.getFloat("sheet180_${key}_${lying}_x", Float.NaN) to sp.getFloat("sheet180_${key}_${lying}_y", Float.NaN)
    fun putSheet180(key: String, lying: Boolean, x: Float, y: Float) { sp.edit().putFloat("sheet180_${key}_${lying}_x", x).putFloat("sheet180_${key}_${lying}_y", y).apply() }
    /** 1.8.0: pages the user marked himself; kept on the phone, the PDF is not changed */
    fun bookmarks180(doc: String): List<Int> { markRevision180; return io.github.karlagathon.signumpdf.ui.read.Marks180.read(sp.getString("marks180_$doc", null)) }
    /** 1.8.5: null = nothing was ever marked here, then the marks of the PDF itself count; "-" = all were taken away */
    fun marks185(doc: String): List<Int>? { markRevision180; return sp.getString("marks180_$doc", null)?.let { io.github.karlagathon.signumpdf.ui.read.Marks180.read(it) } }
    fun putBookmarks180(doc: String, l: List<Int>) { sp.edit().apply { if (l.isEmpty()) putString("marks180_$doc", "-") else putString("marks180_$doc", l.joinToString(",")) }.apply(); markRevision180++ }
    private var markRevision180 by mutableStateOf(0)
    /** 1.8.0: order and hidden icons of one group of a menu; null = as it came */
    fun order180(key: String): List<Pair<String, Boolean>>? { orderRevision180; return sp.getString("order180_$key", null)?.split(',')?.mapNotNull { e -> e.split(':').takeIf { it.size == 2 }?.let { it[0] to (it[1] == "1") } } }
    fun putOrder180(key: String, list: List<Pair<String, Boolean>>?) { sp.edit().apply { if (list == null) remove("order180_$key") else putString("order180_$key", list.joinToString(",") { "${it.first}:${if (it.second) 1 else 0}" }) }.apply(); orderRevision180++ }
    var orderRevision180 by mutableStateOf(0); private set

    fun putPanel149(key: String, x: Float, y: Float, scale: Float) {
        sp.edit().putFloat("p149_${key}_x", x).putFloat("p149_${key}_y", y).putFloat("p149_${key}_s", scale).apply()
    }
    /** Settings › Smart Editing: Smart Snap, Alignment Guides, Alignment Feedback (all on by default) */
    var snap144 by mutableStateOf(true)
        private set
    var guides144 by mutableStateOf(true)
        private set
    // 1.6.2: the note "Aligned" only for who wants it; the line says it
    var feedback144 by mutableStateOf(false)
        private set
    fun putSnap144(v: Boolean) { snap144 = v; sp.edit().putBoolean("b144_snap", v).apply() }
    fun putGuides144(v: Boolean) { guides144 = v; sp.edit().putBoolean("b144_guides", v).apply() }
    fun putFeedback144(v: Boolean) { feedback144 = v; sp.edit().putBoolean("b144_feedback162", v).apply() }
    /** Settings › Document Protection */
    var unsavedWarn144 by mutableStateOf(true)
        private set
    var autoRecovery144 by mutableStateOf(true)
        private set
    var recoverySeconds144 by mutableStateOf(10)
        private set
    var recoveryDays144 by mutableStateOf(7)
        private set
    fun putUnsavedWarn144(v: Boolean) { unsavedWarn144 = v; sp.edit().putBoolean("b144_unsaved_warn", v).apply() }
    fun putAutoRecovery144(v: Boolean) { autoRecovery144 = v; sp.edit().putBoolean("b144_auto_recovery", v).apply() }
    fun putRecoverySeconds144(v: Int) { recoverySeconds144 = v; sp.edit().putInt("b144_recovery_s", v).apply() }
    fun putRecoveryDays144(v: Int) { recoveryDays144 = v; sp.edit().putInt("b144_recovery_d", v).apply() }

    /** next update: the look new scanned pages start with (the last one applied; Auto at first) */
    var scanLastFilter: String
        get() = sp.getString("scan_last_filter", "AUTO") ?: "AUTO"
        set(v) { sp.edit().putString("scan_last_filter", v).apply() }
    /** favourite files (device paths) */
    var favorites by mutableStateOf(setOf<String>())
        private set
    fun toggleFavorite(path: String) { favorites = if (path in favorites) favorites - path else favorites + path; sp.edit().putStringSet("favs", favorites).apply() }
    fun moveFavorite(from: String, to: String) { if (from in favorites) { favorites = favorites - from + to; sp.edit().putStringSet("favs", favorites).apply() } }
    // profile (local only)
    var profileName by mutableStateOf("")
    var profileEmail by mutableStateOf("")
    var profilePhoto by mutableStateOf<String?>(null)
    fun putProfile(name: String, email: String, photo: String?) {
        profileName = name; profileEmail = email; profilePhoto = photo
        io.github.karlagathon.signumpdf.pdf.PdfTools.author = name
        sp.edit().putString("p_name", name).putString("p_mail", email).putString("p_photo", photo ?: "").commit()
    }
    /** a local profile exists once it was saved (1.1.0 profiles with a name, email or photo count as existing) */
    val profileExists: Boolean get() = profileName.isNotBlank() || profileEmail.isNotBlank() || profilePhoto != null
    /** removes only the local profile (name, email, photo). PDFs, my data, signatures and certificates stay. */
    fun deleteProfile(ctx: android.content.Context) {
        profilePhoto?.let { runCatching { java.io.File(it).delete() } }
        putProfile("", "", null)
    }
    /** privacy mode: biometric / device PIN lock on open and hidden from recents + screenshots */
    var appLock by mutableStateOf(false)
        private set
    fun putAppLock(on: Boolean) { appLock = on; sp.edit().putBoolean("app_lock", on).apply() }
    /** night view for documents (inverted page colours) */
    /**
     * 1.3.7 beta: where the user put the floating edit menu, per orientation — "x,y" as fractions of the free document
     * area (top-left of the menu), "" = next to the selection. Only a position, never document content.
     */
    /**
     * 1.3.7 beta (Master 26 item 03, owner's user report 13.12.2026): the last CONFIRMED text formatting — font,
     * size, bold, italic, underline, colour — kept for every next text or field, across documents and restarts,
     * until the user changes it again. "family|size|bold|italic|underline|argb"; "" = never set. Never document text.
     */
    var lastTextStyle by mutableStateOf(""); private set
    fun putLastTextStyle(value: String) { lastTextStyle = value; sp.edit().putString("last_text_style", value).apply() }
    var palettePortrait by mutableStateOf(""); private set
    var paletteLandscape by mutableStateOf(""); private set
    fun putPalettePosition(landscape: Boolean, value: String) {
        if (landscape) paletteLandscape = value else palettePortrait = value
        sp.edit().putString(if (landscape) "palette_pos_landscape" else "palette_pos_portrait", value).apply()
    }
    var nightView by mutableStateOf(false)
        private set
    fun putNightView(on: Boolean) { nightView = on; sp.edit().putBoolean("night_view", on).apply()
        if (darkPagesMode != 1 || on) { darkPagesMode = if (on) 2 else 0; sp.edit().putInt("dark_pages", darkPagesMode).apply() } }
    /** beta.26 (1.4.2): dark pages — 0 = off, 1 = with the app theme, 2 = always */
    var darkPagesMode by mutableStateOf(0); private set
    fun putDarkPagesMode(m: Int) {
        darkPagesMode = m.coerceIn(0, 2); sp.edit().putInt("dark_pages", darkPagesMode).apply()
        nightView = darkPagesMode == 2; sp.edit().putBoolean("night_view", nightView).apply()
    }
    /** beta.26 (1.4.2): text size in 4 steps (0 small, 1 normal, 2 large, 3 largest) */
    var textSize by mutableStateOf(1); private set
    fun putTextSize(v: Int) { textSize = v.coerceIn(0, 3); sp.edit().putInt("text_size", textSize).apply() }
    /** Smart Fill suggestions (1.2.2); off = no Smart Fill icon, menu entry or field suggestions anywhere */
    var smartFill by mutableStateOf(true)
        private set
    fun putSmartFill(on: Boolean) { smartFill = on; sp.edit().putBoolean("smart_fill", on).apply() }
    /** 1.4.0 (owner 15.12.2026): AI summary can be switched off completely and is OFF by default — when off it is
     *  not offered anywhere (document menu, Tools) */
    var aiSummary by mutableStateOf(false)
        private set
    fun putAiSummary(on: Boolean) { aiSummary = on; sp.edit().putBoolean("ai_summary_on", on).apply() }
    /** AI summary: 0 offline (extractive), 1 on-device Gemini Nano, 2 cloud with own key */
    var aiMode: Int
        get() = sp.getInt("ai_mode", 0)
        set(v) { sp.edit().putInt("ai_mode", v).apply() }
    var aiProvider: Int
        get() = sp.getInt("ai_provider", 0)
        set(v) { sp.edit().putInt("ai_provider", v).apply() }
    /** API key, encrypted with the phone's keystore (never part of a backup) */
    var aiKey: String
        get() = runCatching { sp.getString("ai_key", null)?.let { String(Crypto.localDecrypt(android.util.Base64.decode(it, 0))) } }.getOrNull() ?: ""
        set(v) { sp.edit().apply { if (v.isBlank()) remove("ai_key") else putString("ai_key", android.util.Base64.encodeToString(Crypto.localEncrypt(v.trim().toByteArray()), android.util.Base64.NO_WRAP)) }.apply() }
    var pageNumFormat: Int
        get() = sp.getInt("pn_fmt", 0)
        set(v) { sp.edit().putInt("pn_fmt", v).apply() }
    var pageNumPos: Int
        get() = sp.getInt("pn_pos", 4)
        set(v) { sp.edit().putInt("pn_pos", v).apply() }
    var officeExact: Boolean
        get() = sp.getBoolean("office_exact", false)
        set(v) { sp.edit().putBoolean("office_exact", v).apply() }
    var permsAsked: Boolean
        get() = sp.getBoolean("perms_asked", false)
        set(v) { sp.edit().putBoolean("perms_asked", v).apply() }

    @Synchronized
    fun clearRecents(keepReading: Boolean = true) {
        keepReading159(if (keepReading) continueReading152() else emptyList())
        recents = emptyList(); storeRecents()
    }

    @Synchronized fun putRecents180(list: List<RecentDoc>) { recents = (recents + list.filterNot { o -> recents.any { sameRecent(it, o) } }).take(30); storeRecents() }

    /** 1.5.9 (owner 23.12.2026): being read, but no longer among the recent documents. "Continue reading" has its own button for removing */
    private var reading159 by mutableStateOf<List<RecentDoc>>(emptyList())
    private fun keepReading159(list: List<RecentDoc>) { reading159 = list.distinctBy { it.uri }.take(30); sp.edit().putString("continue_kept159", json(reading159)).apply() }

    fun readingPosition(key: String): Int = sp.getInt("pos_$key", 0)
    fun setReadingPosition(key: String, v: Int) { sp.edit().putInt("pos_$key", v).apply() }

    /** Workspace page a document was left on (Recents resume); key is the document's URI. */
    fun pagePosition(uri: String): Int = sp.getInt("page_" + uri.hashCode(), 0)
    fun setPagePosition(uri: String, page: Int) { if (pagePosition(uri) != page) sp.edit().putInt("page_" + uri.hashCode(), page).apply() }
    /** 1.5.1: page count beside the position, for the "Nastavi čitati" card (0 = not known) */
    fun pageCount151(uri: String): Int = sp.getInt("pages_" + uri.hashCode(), 0)
    fun setPageCount151(uri: String, n: Int) { if (pageCount151(uri) != n) sp.edit().putInt("pages_" + uri.hashCode(), n).apply() }

    /** 1.5.2: documents taken off "Continue reading" (their file, Recents entry and page stay as they are) */
    var continueHidden152 by mutableStateOf<Set<String>>(emptySet()); private set
    @Synchronized
    fun hideContinue152(uris: Set<String>) {
        continueHidden152 = uris.filter { u -> recents.any { it.uri == u } || reading159.any { it.uri == u } }.toSet()
        sp.edit().putStringSet("continue_hidden152", continueHidden152).apply()
    }
    fun continueReading152(): List<RecentDoc> = (recents + reading159.filterNot { k -> recents.any { sameRecent(it, k) } }).filter { pageCount151(it.uri) > 1 && it.uri !in continueHidden152 }

    /** 1.5.2: the page (1-based) that was being read before the last "Go to page" jump; 0 = none */
    fun lastRead152(uri: String): Int = sp.getInt("lastread_" + uri.hashCode(), 0)
    fun setLastRead152(uri: String, page: Int) { sp.edit().putInt("lastread_" + uri.hashCode(), page).apply() }

    private fun storeRecents() { sp.edit().putString("recents", json(recents)).apply() }

    private fun json(docs: List<RecentDoc>): String {
        val arr = JSONArray()
        docs.forEach {
            arr.put(JSONObject().put("u", it.uri).put("n", it.name).put("s", it.size).put("m", it.mime).put("t", it.lastOpened).put("p", it.path ?: "").put("f", it.favorite))
        }
        return arr.toString()
    }

    private fun loadRecents(key: String = "recents"): List<RecentDoc> = runCatching {
        val arr = JSONArray(sp.getString(key, "[]"))
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            RecentDoc(o.getString("u"), o.getString("n"), o.optLong("s"), o.optString("m"), o.optLong("t"), o.optString("p").ifEmpty { null }, o.optBoolean("f"))
        }
    }.getOrDefault(emptyList())
}
