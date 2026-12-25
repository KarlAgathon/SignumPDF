package io.github.karlagathon.signumpdf.diagnostics

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import io.github.karlagathon.signumpdf.BuildConfig
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 1.6.9 — what the app uses: memory and processor every two seconds while it is open, the time of one scan,
 * heat and battery in the scanner, storage. Numbers only, kept on the phone, and only while Diagnostics is on.
 * What was not measured stays empty; nothing is filled in.
 */
internal object Resources169 {
    class Sample(val at: Long, val kib: Long, val cpu: Int?, val route: Diagnostics.Route)

    class Data {
        val last = ArrayList<Sample>()
        /** version -> screen -> highest memory */
        val peaks = LinkedHashMap<String, LinkedHashMap<Diagnostics.Route, Long>>()
        val scans = ArrayList<Measure169.Scan>()
        var beforeScanner: Long? = null
        var afterScanner: Long? = null
        /** 0 normal, 1 warm, 2 hot; null: this phone does not tell */
        var heat: Int? = null
        var batteryMs = 0L
        var batteryDrop = 0
    }

    private const val EVERY = 2_000L
    private const val KEPT = 300
    private const val KEPT_SCANS = 20
    private const val KEPT_VERSIONS = 3

    private val data = Data()
    private val lock = Any()
    private val clock = Measure169.Clock()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private var job: Job? = null
    private var file: File? = null
    private var context: Context? = null
    @Volatile private var route = Diagnostics.Route.HOME
    @Volatile private var running = false
    private var leftScannerAt = -1L
    private var lastKib = 0L
    private var batteryAt: Int? = null
    var revision by mutableIntStateOf(0)
        private set

    fun start(ctx: Context) {
        context = ctx.applicationContext
        if (running) return
        running = true
        if (file == null) {
            file = File(ctx.noBackupFilesDir, "local-diagnostics/resources.json")
            synchronized(lock) { load() }
        }
        // the chart shows one sitting; a new one starts an empty chart
        synchronized(lock) { data.last.clear() }
        batteryAt = null
        job = scope.launch {
            var cpu = Process.getElapsedCpuTime()
            var wall = SystemClock.elapsedRealtime()
            var turns = 0
            while (isActive) {
                delay(EVERY)
                val nowCpu = Process.getElapsedCpuTime()
                val now = SystemClock.elapsedRealtime()
                sample(now, Debug.getPss(), Measure169.cpu(nowCpu - cpu, now - wall, Runtime.getRuntime().availableProcessors()), now - wall)
                cpu = nowCpu; wall = now
                if (++turns % 15 == 0) save()
            }
        }
    }

    fun stop() {
        if (!running) return
        running = false
        job?.cancel(); job = null
        scope.launch { save() }
    }

    private fun sample(now: Long, kib: Long, cpu: Int?, since: Long) {
        if (!running || kib <= 0) return
        val here = route
        synchronized(lock) {
            lastKib = kib
            data.last.add(Sample(now, kib, cpu, here))
            while (data.last.size > KEPT) data.last.removeAt(0)
            val mine = data.peaks.getOrPut(BuildConfig.VERSION_NAME) { LinkedHashMap() }
            mine[here] = maxOf(mine[here] ?: 0L, kib)
            while (data.peaks.size > KEPT_VERSIONS) data.peaks.remove(data.peaks.keys.first())
            if (leftScannerAt >= 0 && here != Diagnostics.Route.SCAN && now - leftScannerAt >= 10_000) { data.afterScanner = kib; leftScannerAt = -1 }
            if (here == Diagnostics.Route.SCAN) scannerSample(since) else batteryAt = null
        }
        revision++
    }

    private fun scannerSample(since: Long) {
        val ctx = context ?: return
        if (Build.VERSION.SDK_INT >= 29) runCatching {
            val status = (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus
            val level = when { status >= PowerManager.THERMAL_STATUS_SEVERE -> 2; status >= PowerManager.THERMAL_STATUS_LIGHT -> 1; else -> 0 }
            data.heat = maxOf(data.heat ?: 0, level)
        }
        runCatching {
            val battery = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            // while charging the number says nothing about the app
            if (battery.isCharging || level !in 1..100) { batteryAt = null; return }
            batteryAt?.let { before -> data.batteryMs += since; data.batteryDrop += (before - level).coerceAtLeast(0) }
            batteryAt = level
        }
    }

    fun navigate(next: Diagnostics.Route) {
        val before = route
        route = next
        if (next == before) return
        synchronized(lock) {
            if (next == Diagnostics.Route.SCAN) {
                clock.enter(SystemClock.elapsedRealtime())
                leftScannerAt = -1
                if (lastKib > 0) { data.beforeScanner = lastKib; data.afterScanner = null }
            } else if (before == Diagnostics.Route.SCAN) {
                clock.leave()
                leftScannerAt = SystemClock.elapsedRealtime()
            }
        }
    }

    fun cameraReady() { if (running) synchronized(lock) { clock.ready(SystemClock.elapsedRealtime()) } }
    fun shot() { if (running) synchronized(lock) { clock.shot(SystemClock.elapsedRealtime()) } }
    fun pageShown() { if (running) synchronized(lock) { clock.shown(SystemClock.elapsedRealtime()) } }
    fun tap() { if (running) synchronized(lock) { clock.tap() } }
    fun retake() { if (running) synchronized(lock) { clock.retake() } }

    fun scanDone() {
        if (!running) return
        synchronized(lock) {
            clock.done(SystemClock.elapsedRealtime())?.let { data.scans.add(it); while (data.scans.size > KEPT_SCANS) data.scans.removeAt(0) } ?: return
        }
        revision++
        scope.launch { save() }
    }

    fun <T> read(block: (Data) -> T): T = synchronized(lock) { block(data) }

    fun clear() {
        synchronized(lock) {
            data.last.clear(); data.peaks.clear(); data.scans.clear()
            data.beforeScanner = null; data.afterScanner = null; data.heat = null; data.batteryMs = 0; data.batteryDrop = 0
            clock.leave(); lastKib = 0; leftScannerAt = -1
        }
        scope.launch { runCatching { file?.let { AtomicFile(it).delete() } } }
        revision++
    }

    /** a few lines for the report that is sent */
    fun report(): String = read { d ->
        buildString {
            d.peaks.forEach { (version, screens) -> appendLine("memory_peak_kib_$version=" + screens.entries.joinToString(",") { "${it.key}:${it.value}" }) }
            d.beforeScanner?.let { b -> d.afterScanner?.let { a -> appendLine("scanner_memory_kib_before_after=$b,$a") } }
            Measure169.average(d.scans)?.let { appendLine("scan_avg_ms=open:${it.opening},frame:${it.framing},process:${it.processing},save:${it.saving},taps:${it.taps},retakes:${it.retakes},n:${d.scans.size}") }
            runCatching { io.github.karlagathon.signumpdf.scan.SignumD.report() }.getOrNull()?.let { appendLine(it) }
            d.heat?.let { appendLine("scanner_heat_highest=$it") }
            if (d.batteryMs > 0) appendLine("scanner_battery_percent_ms=${d.batteryDrop},${d.batteryMs}")
        }
    }

    // ------------------------------------------------------------------ storage

    class Storage(val app: Long, val documents: Long, val temporary: Long, val other: Long) {
        val total: Long get() = app + documents + temporary + other
    }

    /** folders of the cache that only hold copies made on the way */
    private val TEMPORARY = listOf("share", "print", "export", "camera", "tmp", "smartread", "whatsnew", "diagnostic-reports")
    /** anything younger may still be in use */
    private const val REST = 10 * 60_000L

    private fun temporaryFiles(ctx: Context): List<File> {
        val old = System.currentTimeMillis() - REST
        val inFolders = TEMPORARY.asSequence().flatMap { File(ctx.cacheDir, it).walkBottomUp() }
        val loose = ctx.cacheDir.listFiles().orEmpty().asSequence().filter { it.name.startsWith("scan") && (it.name.endsWith(".tmp") || it.name.endsWith(".pdf")) }
        return (inFolders + loose).filter { it.isFile && it.lastModified() < old }.toList()
    }

    private fun size(dir: File?): Long = dir?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L

    fun storage(ctx: Context): Storage {
        val info = ctx.applicationInfo
        val app = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).sumOf { File(it).length() }
        val documents = size(ctx.filesDir) + size(ctx.getExternalFilesDir(null))
        val temporary = temporaryFiles(ctx).sumOf { it.length() }
        val other = (size(ctx.cacheDir) - temporary).coerceAtLeast(0) + size(ctx.noBackupFilesDir) + size(File(ctx.applicationInfo.dataDir, "databases"))
        return Storage(app, documents, temporary, other)
    }

    /** returns how much was freed */
    fun cleanTemporary(ctx: Context): Long = temporaryFiles(ctx).sumOf { f -> val n = f.length(); if (f.delete()) n else 0L }

    // ------------------------------------------------------------------ on disk

    private fun save() {
        val target = file ?: return
        val text = synchronized(lock) {
            JSONObject().apply {
                put("last", JSONArray(data.last.map { JSONArray(listOf(it.at, it.kib, it.cpu ?: -1, it.route.name)) }))
                put("peaks", JSONObject().also { o -> data.peaks.forEach { (v, m) -> o.put(v, JSONObject().also { r -> m.forEach { (k, n) -> r.put(k.name, n) } }) } })
                put("order", JSONArray(data.peaks.keys.toList()))
                put("scans", JSONArray(data.scans.map { JSONArray(listOf(it.opening, it.framing, it.processing, it.saving, it.taps, it.retakes)) }))
                data.beforeScanner?.let { put("before", it) }; data.afterScanner?.let { put("after", it) }; data.heat?.let { put("heat", it) }
                put("battery_ms", data.batteryMs); put("battery_drop", data.batteryDrop)
            }.toString()
        }
        runCatching {
            target.parentFile?.mkdirs()
            val atomic = AtomicFile(target)
            val out = atomic.startWrite()
            try { out.write(text.encodeToByteArray()); atomic.finishWrite(out) } catch (e: Exception) { atomic.failWrite(out); throw e }
        }
    }

    private fun load() {
        val o = runCatching { JSONObject(AtomicFile(file ?: return).readFully().decodeToString()) }.getOrNull() ?: return
        runCatching {
            fun screen(name: String) = Diagnostics.Route.entries.firstOrNull { it.name == name }
            o.optJSONArray("order")?.let { order ->
                for (i in 0 until order.length()) {
                    val version = order.getString(i)
                    val m = o.getJSONObject("peaks").optJSONObject(version) ?: continue
                    val row = LinkedHashMap<Diagnostics.Route, Long>()
                    m.keys().forEach { k -> screen(k)?.let { row[it] = m.getLong(k) } }
                    data.peaks[version] = row
                }
            }
            o.optJSONArray("scans")?.let { a ->
                for (i in 0 until a.length()) a.getJSONArray(i).let { s ->
                    data.scans.add(Measure169.Scan(s.getLong(0), s.getLong(1), s.getLong(2), s.getLong(3), s.getInt(4), s.getInt(5)))
                }
            }
            if (o.has("before")) data.beforeScanner = o.getLong("before")
            if (o.has("after")) data.afterScanner = o.getLong("after")
            if (o.has("heat")) data.heat = o.getInt("heat")
            data.batteryMs = o.optLong("battery_ms"); data.batteryDrop = o.optInt("battery_drop")
        }
    }
}
