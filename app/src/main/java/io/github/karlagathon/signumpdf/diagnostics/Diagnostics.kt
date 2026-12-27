package io.github.karlagathon.signumpdf.diagnostics

import android.app.Activity
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.AtomicFile
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.karlagathon.signumpdf.BuildConfig
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLongArray

/** Records only aggregate numeric samples and enumerated operation/outcome codes. */
internal object Diagnostics {
    enum class Operation { PDF_OPEN, PDF_EDIT, TEXT_CASE, PDF_SAVE, SCAN_IMPORT, SCAN_SAVE, SCAN_SHARE,
        SCAN_EXTERNAL_FLOW, OCR, EXPORT, SHARE_PREPARE, PRINT_PREPARE, COMPRESS, BACKUP, RESTORE, OPENCV_INIT, SIGNUM_CAPTURE }
    enum class ScanEvent { GOOGLE_SELECTED, SIGNUM_SELECTED, CAMERA_DENIED_OR_UNAVAILABLE,
        GOOGLE_UNAVAILABLE, AUTOMATIC_ATTEMPT, MANUAL_ATTEMPT, QUALITY_REJECTED, MANUAL_QUALITY_OVERRIDE,
        DUPLICATE_WAIT, QUEUE_ONE, UNDER_4_MP, FROM_4_TO_12_MP, AT_LEAST_12_MP, AMBIGUOUS_BOUNDARY,
        // 1.2.10 build 29: ID back side — counts only (no images, no text)
        REAR_SAME_SIDE, REAR_OTHER_SIDE, REAR_UNSURE, REAR_CAPTURED, REAR_SKIPPED,
        // 1.3.7 beta: green -> capture request latency (buckets) and blocked second requests
        READY_TO_REQUEST_UNDER_50MS, READY_TO_REQUEST_50_TO_150MS, READY_TO_REQUEST_OVER_150MS, DUPLICATE_REQUEST_BLOCKED,
        // 1.3.7 beta.19 (owner 14.12.2026: "which model tries and cannot"): every detector on the full photo, the
        // source of the crop and the look — counts only, no images
        FAIRSCAN_MASK_USED, FAIRSCAN_MISSING, OPENCV_FOUND, OPENCV_AMBIGUOUS, OPENCV_NOTHING,
        YOLO_TRIED, YOLO_USED, YOLO_NO_RESULT, CROP_FROM_PHOTO, CROP_FROM_LIVE_OUTLINE, CROP_NONE, CROP_UNCERTAIN,
        LOOK_COLOUR_KEPT, LOOK_BW,
        // beta.23: DocAligner corner model on the full photo
        DOCALIGNER_USED, DOCALIGNER_UNSURE, DOCALIGNER_MISSING,
        // beta.28 (owner: "which model and which filter was active"): live DocAligner, waiting while the phone moves,
        // the look Auto chose for a new page, pages finished in the background
        DOCALIGNER_LIVE_USED, DOCALIGNER_LIVE_OVER_INNER, CAMERA_MOVING_HOLD,
        AUTO_LOOK_CLEAN, AUTO_LOOK_SHADOW_FREE, AUTO_LOOK_COLOUR, AUTO_LOOK_PHOTO, AUTO_LOOK_OTHER,
        NO_EDGE_NATURAL_LOOK, BACKGROUND_PAGE, BACKGROUND_STRIP_CUT }
    enum class Route { HOME, TOOLS, SETTINGS, SCAN, WORKSPACE, PAGES, READ, CONVERT, FILE_TOOL, OTHER }
    enum class Outcome { SUCCESS, FAILURE, CANCELLED, UNSUPPORTED, INTERRUPTED }
    enum class Coverage(val hours: Int) { CURRENT(0), DAY(24), WEEK(168) }

    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val LIMIT = 5L * 1024 * 1024
    private const val DAYS = 7 * 24 * HOUR
    private const val FRAME_BUCKETS = 251
    private lateinit var ctx: Context
    private lateinit var root: File
    private val worker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val writer = CoroutineScope(SupervisorJob() + worker)
    private val ui = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sampler: Job? = null
    private var frameThread: HandlerThread? = null
    private var window: Window? = null
    private var listener: Window.OnFrameMetricsAvailableListener? = null
    private var session: Session? = null
    private var sessionId: String? = null
    @Volatile private var generation = 0L
    @Volatile private var cutoff = 0L
    @Volatile private var consentEnd = Long.MAX_VALUE
    var enabled by mutableStateOf(false)
        private set
    var invitationPending by mutableStateOf(false)
        private set
    var revision by mutableLongStateOf(0)
        private set

    private class Session(activity: Activity) {
        val id = UUID.randomUUID().toString()
        val date = System.currentTimeMillis() / MINUTE * MINUTE
        val started = SystemClock.elapsedRealtime()
        val cpuStart = Process.getElapsedCpuTime()
        val frames = AtomicLongArray(FRAME_BUCKETS)
        val missed = AtomicLongArray(3)
        val scanEvents = LongArray(ScanEvent.entries.size)
        val routes = IntArray(Route.entries.size)
        val ops = Array(Operation.entries.size) { LongArray(Outcome.entries.size + 2) }
        val refresh = activity.window.decorView.display?.refreshRate?.takeIf { it > 0 }
        val environment = JSONObject().apply {
            val config = activity.resources.configuration
            val metrics = activity.resources.displayMetrics
            put("window_dp", "${config.screenWidthDp}x${config.screenHeightDp}")
            put("density_dpi", metrics.densityDpi)
            put("font_scale", config.fontScale.toDouble())
            put("orientation", config.orientation)
            put("locale", config.locales[0].toLanguageTag())
            put("theme", if (config.uiMode and 0x30 == 0x20) "dark" else "light")
            put("refresh_hz", refresh?.toDouble() ?: JSONObject.NULL)
        }
        var pssCount = 0
        var pssTotal = 0L
        var pssMax = 0L
        var javaMax = 0L
        var nativeMax = 0L
        var lastSample = 0L
        var foreground = 0L
        var cpu = 0L
        var handled = 0
        val errors = linkedMapOf<String, Int>()
        var firstDraw: Long? = null
        var batteryStart: Int? = null
        var batteryEnd: Int? = null
        var charging: Boolean? = null

        fun snapshot() = JSONObject().apply {
            put("id", id)
            put("bucket", date)
            put("environment", environment)
            put("foreground_ms", foreground)
            put("cpu_ms", cpu)
            put("pss_samples", pssCount)
            put("pss_sum_kib", pssTotal)
            put("pss_peak_kib", pssMax)
            put("java_peak_bytes", javaMax)
            put("native_peak_bytes", nativeMax)
            put("samples", if (lastSample == 0L) 0 else 1)
            put("frames", org.json.JSONArray((0 until FRAME_BUCKETS).map(frames::get)))
            put("missed", missed.get(0))
            put("dropped", missed.get(1))
            put("deadline_samples", missed.get(2))
            put("routes", org.json.JSONArray(routes.toList()))
            put("handled", handled)
            put("error_codes", JSONObject(errors.toMap()))
            put("first_window_frame_ms", firstDraw ?: JSONObject.NULL)
            put("battery_start_percent", batteryStart ?: JSONObject.NULL)
            put("battery_end_percent", batteryEnd ?: JSONObject.NULL)
            put("charging", charging ?: JSONObject.NULL)
            put("scanner", JSONObject().apply {
                ScanEvent.entries.forEach { event ->
                    scanEvents[event.ordinal].takeIf { it > 0 }?.let { put(event.name, it) }
                }
            })
            put("operations", JSONObject().apply {
                Operation.entries.forEach { op ->
                    val samples = ops[op.ordinal]
                    if (samples.any { it != 0L }) put(op.name, org.json.JSONArray(samples.toList()))
                }
            })
        }
    }

    fun init(context: Context) {
        ctx = context.applicationContext
        root = File(ctx.noBackupFilesDir, "local-diagnostics")
        val settings = runCatching { AtomicFile(File(root, "consent")).readFully().decodeToString().split(',') }.getOrNull()
        cutoff = settings?.getOrNull(1)?.toLongOrNull() ?: 0L
        consentEnd = settings?.getOrNull(2)?.toLongOrNull() ?: Long.MAX_VALUE
        invitationPending = BuildConfig.DIAGNOSTICS_INVITE && settings == null
        enabled = startsOn(settings?.firstOrNull(), BuildConfig.DIAGNOSTICS_INVITE)
        byHand = settings?.firstOrNull() == "on"
        if (enabled) writer.launch { runCatching { prune() } }
    }

    /** 1.7.8 (owner 26.12.2026): on from the first start, only on this phone; who switches it off keeps it off. Pure (tested) */
    internal fun startsOn(stored: String?, asks: Boolean): Boolean = when (stored) { "on", "auto" -> true; null -> !asks; else -> false }

    /** switched on by the user himself, not only by default. "Sample" is there for everybody while diagnostics are on (owner 26.12.2026); it sends nothing by itself */
    var byHand by mutableStateOf(false)
        private set
    val samples: Boolean get() = enabled

    fun dismissInvitation() {
        invitationPending = false
        persistConsent()
    }

    fun setEnabled(activity: Activity, value: Boolean) {
        invitationPending = false
        byHand = value
        if (enabled == value) { persistConsent(); return }
        if (!value) {
            enabled = false
            consentEnd = System.currentTimeMillis()
            generation++
            stop()
        } else {
            enabled = true
            cutoff = System.currentTimeMillis()
            consentEnd = Long.MAX_VALUE
            start(activity)
        }
        persistConsent()
    }

    private fun persistConsent() {
        val status = if (!enabled) "off" else if (byHand) "on" else "auto"
        val since = cutoff
        val until = consentEnd
        writer.launch { runCatching { writeAtomic(File(root, "consent"), "$status,$since,$until") } }
    }

    fun start(activity: Activity) {
        if (!enabled || session != null) return
        Resources169.start(activity)
        val current = Session(activity)
        session = current
        sessionId = current.id
        recordReturnedScan(current)
        val thread = HandlerThread("signum-frame-metrics").apply { start() }
        val observer = Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
            val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            if (total > 0) {
                val deadline = if (Build.VERSION.SDK_INT >= 31) metrics.getMetric(FrameMetrics.DEADLINE) else -1
                val budget = if (deadline > 0) deadline else current.refresh?.let { (1_000_000_000 / it).toLong() }
                if (budget != null) {
                    current.missed.incrementAndGet(2)
                    if (total > budget) current.missed.incrementAndGet(0)
                }
                current.frames.incrementAndGet((total / 1_000_000).coerceIn(0, FRAME_BUCKETS - 1L).toInt())
            }
            if (dropped > 0) current.missed.addAndGet(1, dropped.toLong())
        }
        frameThread = thread
        runCatching { activity.window.addOnFrameMetricsAvailableListener(observer, Handler(thread.looper)) }
            .onSuccess { listener = observer; window = activity.window }
        sampler = ui.launch {
            while (isActive) {
                collect(current)
                delay(25_000)
            }
        }
    }

    fun stop() {
        Resources169.stop()
        val current = session
        session = null
        sampler?.cancel()
        sampler = null
        listener?.let { observer -> runCatching { window?.removeOnFrameMetricsAvailableListener(observer) } }
        listener = null
        window = null
        frameThread?.quitSafely()
        frameThread = null
        if (enabled && current != null) {
            current.foreground = SystemClock.elapsedRealtime() - current.started
            current.cpu = Process.getElapsedCpuTime() - current.cpuStart
            flush(current)
        }
    }

    fun navigate(route: Route) { Resources169.navigate(route); CrashRecorder.screen = route.name; session?.let { it.routes[route.ordinal]++ } }

    private var scanStart: Pair<Long, Long>? = null
    private var returnedScan: Triple<Long, Long, Outcome>? = null

    /** beta.19: this session's scanner counts, for the Scanner card in Diagnostics */
    fun scanCounts(): Map<ScanEvent, Long> = session?.scanEvents?.let { a -> ScanEvent.entries.associateWith { a[it.ordinal] }.filterValues { it > 0 } } ?: emptyMap()

    fun scanEvent(event: ScanEvent) {
        if (enabled) session?.scanEvents?.let { it[event.ordinal]++ }
        if (event == ScanEvent.AUTOMATIC_ATTEMPT || event == ScanEvent.MANUAL_ATTEMPT) Resources169.shot()
        mark("SCAN " + event.name)
    }

    /**
     * 1.5 timeline: the last few hundred events with their time (fixed codes only — never text, names or content),
     * kept in a small local file so a report can show what happened in which order.
     */
    private val timelineLock = Any()
    private fun timelineFile() = File(ctx.filesDir, "diagnostics/timeline.log")
    fun mark(code: String) {
        // 1.4.5: every existing timeline mark is also an event of Advanced Diagnostics 2.0 (one system)
        Diag2.event("mark", code)
        if (!enabled || !::ctx.isInitialized) return
        val line = java.time.LocalDateTime.now().withNano(0).toString().replace('T', ' ') + "  " + code.filter { it.isLetterOrDigit() || it in " _:-" }.take(60)
        worker.executor.execute {
            synchronized(timelineLock) {
                runCatching {
                    val f = timelineFile().apply { parentFile?.mkdirs() }
                    val lines = (if (f.isFile) f.readLines() else emptyList()) + line
                    f.writeText(lines.takeLast(400).joinToString("\n") + "\n")
                }
            }
        }
    }
    fun timeline(last: Int = 400): List<String> = synchronized(timelineLock) {
        runCatching { timelineFile().takeIf { it.isFile }?.readLines()?.takeLast(last) }.getOrNull().orEmpty()
    }

    /** green outline -> ImageCapture request, in milliseconds (only the bucket is kept) */
    fun captureLatency(ms: Long) = scanEvent(when {
        ms < 50 -> ScanEvent.READY_TO_REQUEST_UNDER_50MS
        ms <= 150 -> ScanEvent.READY_TO_REQUEST_50_TO_150MS
        else -> ScanEvent.READY_TO_REQUEST_OVER_150MS
    })

    fun externalScanOpened() {
        if (enabled) scanStart = generation to SystemClock.elapsedRealtime()
    }

    fun externalScanReturned(success: Boolean) {
        val (epoch, start) = scanStart ?: return
        scanStart = null
        if (!enabled || epoch != generation) return
        returnedScan = Triple(epoch, (SystemClock.elapsedRealtime() - start).coerceAtLeast(0),
            if (success) Outcome.SUCCESS else Outcome.CANCELLED)
        session?.let(::recordReturnedScan)
    }

    private fun recordReturnedScan(current: Session) {
        val (epoch, duration, outcome) = returnedScan ?: return
        returnedScan = null
        if (epoch == generation) record(current, Operation.SCAN_EXTERNAL_FLOW, outcome, duration)
    }

    fun firstHomeFrame() {
        session?.let { if (it.firstDraw == null) it.firstDraw = SystemClock.elapsedRealtime() - it.started }
    }

    data class Ticket(val op: Operation, val start: Long, val sessionId: String)
    fun begin(op: Operation): Ticket? = session?.let { Ticket(op, SystemClock.elapsedRealtime(), it.id) }

    fun finish(ticket: Ticket?, outcome: Outcome) {
        val current = session ?: return
        if (ticket == null || ticket.sessionId != current.id) return
        val ms = (SystemClock.elapsedRealtime() - ticket.start).coerceAtLeast(0)
        record(current, ticket.op, outcome, ms)
        if (outcome == Outcome.SUCCESS && (ticket.op == Operation.SCAN_SAVE || ticket.op == Operation.SCAN_SHARE)) Resources169.scanDone()
        mark("${ticket.op.name} ${outcome.name} ${ms}ms")
    }

    private fun record(current: Session, operation: Operation, outcome: Outcome, duration: Long) {
        val row = current.ops[operation.ordinal]
        row[outcome.ordinal]++
        row[Outcome.entries.size] += duration
        row[Outcome.entries.size + 1] = maxOf(row[Outcome.entries.size + 1], duration)
    }

    fun failure(error: Throwable?) {
        val current = session ?: return
        val code = when (error) {
            is java.io.IOException -> "IO_FAILURE"
            is OutOfMemoryError -> "OUT_OF_MEMORY"
            is SecurityException -> "RESTRICTED"
            is io.github.karlagathon.signumpdf.pdf.UnsupportedEditException -> "UNSUPPORTED"
            is kotlinx.coroutines.CancellationException -> return
            else -> "OTHER"
        }
        current.handled++
        current.errors[code] = (current.errors[code] ?: 0) + 1
        // 1.2.4 item 04: which unsupported PDF operation – a fixed code, never a field name or any content
        if (error is io.github.karlagathon.signumpdf.pdf.UnsupportedEditException) {
            val op = "UNSUPPORTED:" + unsupportedCode(error.message.orEmpty())
            current.errors[op] = (current.errors[op] ?: 0) + 1
        }
    }

    /** maps the engine's reason to a fixed, content-free operation code */
    internal fun unsupportedCode(message: String): String {
        val m = message.lowercase(Locale.ROOT)
        val known = listOf(
            "read-only" to "FIELD_READ_ONLY", "max length" to "FIELD_MAX_LENGTH", "value not in list" to "CHOICE_VALUE",
            "signed field" to "SIGNED_FIELD", "signature field" to "SIGNATURE_FIELD", "no form" to "NO_FORM", "no field" to "FIELD_MISSING",
            "font cannot" to "FONT_CANNOT_ENCODE", "cannot safely" to "FONT_OR_SPACE", "complete line" to "FONT_CHANGE_PARTIAL_LINE",
            "text changed" to "STALE_TEXT", "stale revision" to "STALE_REVISION", "unverified" to "UNVERIFIED_RESULT",
            "could not be verified" to "UNVERIFIED_RESULT", "not a text operator" to "TEXT_OPERATOR", "no text operator" to "TEXT_OPERATOR",
            "operator not found" to "TEXT_OPERATOR", "image" to "IMAGE_OPERATOR", "selection" to "SELECTION", "radio" to "RADIO",
            "check box" to "CHECKBOX", "choice" to "CHOICE", "name" to "FIELD_NAME", "duplicate" to "DUPLICATE", "widget" to "WIDGET",
        )
        return known.firstOrNull { m.contains(it.first) }?.second ?: "OTHER"
    }

    private suspend fun collect(current: Session) {
        val runtime = Runtime.getRuntime()
        val heap = runtime.totalMemory() - runtime.freeMemory()
        val native = Debug.getNativeHeapAllocatedSize()
        val (pss, battery) = withContext(Dispatchers.IO) {
            val memory = runCatching {
                val info = Debug.MemoryInfo()
                Debug.getMemoryInfo(info)
                info.totalPss
            }.getOrNull()
            val status = runCatching {
                ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            }.getOrNull()
            memory to status
        }
        if (!enabled || session !== current) return
        current.lastSample = SystemClock.elapsedRealtime()
        current.foreground = current.lastSample - current.started
        current.cpu = Process.getElapsedCpuTime() - current.cpuStart
        current.javaMax = maxOf(current.javaMax, heap)
        current.nativeMax = maxOf(current.nativeMax, native)
        if (pss != null && pss > 0) {
            current.pssCount++
            current.pssTotal += pss
            current.pssMax = maxOf(current.pssMax, pss.toLong())
        }
        battery?.let {
            val level = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level in 0..scale && scale > 0) {
                val percent = level * 100 / scale
                if (current.batteryStart == null) current.batteryStart = percent
                current.batteryEnd = percent
            }
            current.charging = it.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1).takeIf { p -> p >= 0 }?.let { p -> p != 0 }
        }
        flush(current)
    }

    private fun flush(current: Session) {
        val epoch = generation
        val value = current.snapshot().toString()
        writer.launch {
            if (epoch == generation && enabled) runCatching {
                writeAtomic(File(root, "session-${current.id}.json"), value)
                prune()
            }
        }
        revision++
    }

    private fun writeAtomic(target: File, value: String) {
        root.mkdirs()
        val atomic = AtomicFile(target)
        val stream = atomic.startWrite()
        try {
            stream.write(value.encodeToByteArray())
            atomic.finishWrite(stream)
        } catch (failure: Exception) {
            atomic.failWrite(stream)
            throw failure
        }
    }

    private fun segments() = root.listFiles().orEmpty().filter {
        it.isFile && it.name.startsWith("session-") && it.name.endsWith(".json")
    }

    private fun prune() {
        val expiry = System.currentTimeMillis() - DAYS
        val kept = segments().sortedByDescending(File::lastModified)
        var size = 0L
        for (file in kept) {
            size += file.length()
            if (size > LIMIT || file.lastModified() < expiry) file.delete()
        }
        tempReports().listFiles().orEmpty().filter { it.lastModified() < System.currentTimeMillis() - DAYS }.forEach { it.delete() }
    }

    fun clear(activity: Activity) {
        generation++
        cutoff = System.currentTimeMillis()
        sampler?.cancel()
        val wasEnabled = enabled
        enabled = false
        stop()
        sessionId = null
        Resources169.clear()
        writer.launch {
            segments().forEach { AtomicFile(it).delete() }
            tempReports().listFiles().orEmpty().forEach { it.delete() }
            withContext(Dispatchers.Main) { revision++ }
        }
        enabled = wasEnabled
        if (wasEnabled) start(activity)
        persistConsent()
    }

    data class Status(
        val sessions: Int, val bytes: Long, val latest: Long?, val hasCrash: Boolean,
        val activeMs: Long?, val ramMiB: Long?, val cpu: Double?, val framesOnTime: Double?,
        val crashes: Int?, val errors: Int?,
    )

    suspend fun status(coverage: Coverage = Coverage.DAY): Status {
        val snapshot = session?.snapshot()
        val currentId = sessionId
        return withContext(worker) {
        val after = if (coverage == Coverage.CURRENT) snapshot?.optLong("bucket") ?: System.currentTimeMillis()
            else System.currentTimeMillis() - HOUR * coverage.hours
        val logs = segments()
        val data = recordsForCoverage(logs, coverage, snapshot, currentId, after)
        val exits = exits(after)
        val elapsed = data.sumOf { it.optLong("foreground_ms") }
        val pss = data.sumOf { it.optLong("pss_samples") }
        val observedFrames = data.sumOf { it.optLong("deadline_samples") }
        val missedFrames = data.sumOf { it.optLong("missed") }
        Status(logs.size, logs.sumOf(File::length), logs.maxOfOrNull(File::lastModified),
            exits.any { it.first.substringBefore(' ') in crashReasons }, elapsed.takeIf { data.isNotEmpty() },
            if (pss > 0) data.sumOf { it.optLong("pss_sum_kib") } / pss / 1024 else null,
            cpuPercent(data.sumOf { it.optLong("cpu_ms") }, elapsed),
            if (observedFrames > 0) 100.0 - missedFrames * 100.0 / observedFrames else null,
            if (Build.VERSION.SDK_INT >= 30 && cutoff != 0L) exits.count { it.first.startsWith("CRASH") } else null,
            data.sumOf { it.optInt("handled") }.takeIf { data.isNotEmpty() })
        }
    }

    private fun recordsForCoverage(logs: List<File>, coverage: Coverage, snapshot: JSONObject?, currentId: String?, after: Long): List<JSONObject> {
        val saved = logs.sortedByDescending(File::lastModified).take(500).mapNotNull { file ->
            runCatching { JSONObject(AtomicFile(file).readFully().decodeToString()) }.getOrNull()
        }
        return (listOfNotNull(snapshot) + saved).distinctBy { it.optString("id") }.filter {
            if (coverage == Coverage.CURRENT) it.optString("id") == currentId else it.optLong("bucket") >= after
        }.sortedBy { it.optLong("bucket") }
    }

    private val crashReasons = setOf("CRASH", "CRASH_NATIVE", "ANR")
    private fun exits(after: Long): List<Pair<String, Long>> {
        if (Build.VERSION.SDK_INT < 30 || cutoff == 0L) return emptyList()
        return runCatching {
            ctx.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(ctx.packageName, 0, 25)
                .filter { it.timestamp >= maxOf(cutoff, after) && it.timestamp <= consentEnd }
                .map { result ->
                    val reason = when (result.reason) {
                        ApplicationExitInfo.REASON_CRASH -> "CRASH"
                        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
                        ApplicationExitInfo.REASON_ANR -> "ANR"
                        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
                        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
                        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "PACKAGE_UPDATED"
                        else -> "OTHER"
                    }
                    // 1.7.3: which part of the app it was ("main", "signumd" …)
                    val part = result.processName.substringAfter(':', "main").filter { it.isLetterOrDigit() || it == '_' }.take(24)
                    "$reason $part" to (result.timestamp / HOUR * HOUR)
                }
        }.getOrDefault(emptyList())
    }

    /**
     * 1.2.9: where a crash happened — only library names, SIGNUM/runtime class names and exception types from the
     * system's crash record (tombstone / description); no memory, no paths, no document data.
     */
    internal fun crashTokens(raw: String): List<String> {
        // 1.2.10: the most telling first (the 1.2.9 list was filled by library names of all threads):
        // our code and the scanner libraries, abort/JNI messages, C++ functions in order, then libraries
        val ours = Regex("(?:io\\.github\\.karlagathon|ai\\.onnxruntime|org\\.opencv|androidx\\.camera)[A-Za-z0-9_.$]{2,120}|Java_[A-Za-z0-9_]{4,120}|(?:Ort|onnxruntime|Mlas|cv::)[A-Za-z0-9_:]{2,80}")
            .findAll(raw).map { it.value }.toList()
        val messages = Regex("(?:Abort|abort|JNI DETECTED|Fatal|terminat|Check failed|Scudo|out of memory|OutOfMemory)[ -~]{0,140}")
            .findAll(raw).map { it.value.trim() }.toList()
        val functions = Regex("[A-Za-z_][A-Za-z0-9_]*::[A-Za-z0-9_:~<>]{3,100}").findAll(raw).map { it.value }.take(40).toList()
        val signals = Regex("SIG[A-Z]{3,6}").findAll(raw).map { it.value }.toList()
        val libs = Regex("lib[A-Za-z0-9_+.-]{2,40}\\.so").findAll(raw).map { it.value }.toList()
        val types = Regex("[A-Za-z0-9_.]{0,60}(?:Exception|Error)\\b").findAll(raw).map { it.value }.toList()
        return (ours + messages + signals + types + functions + libs).filterNot { it.contains("/") }.distinct().take(60)
    }

    private fun crashDetails(after: Long): List<String> {
        if (Build.VERSION.SDK_INT < 30 || cutoff == 0L) return emptyList()
        return runCatching {
            ctx.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(ctx.packageName, 0, 25)
                .filter { (it.reason == ApplicationExitInfo.REASON_CRASH || it.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) &&
                    it.timestamp >= maxOf(cutoff, after) && it.timestamp <= consentEnd }
                .take(6).map { info ->
                    val trace = runCatching { info.traceInputStream?.use { input -> input.readBytes().let { if (it.size > 1_000_000) it.copyOf(1_000_000) else it } } }.getOrNull()
                    val text = (info.description ?: "") + " " + (trace?.let { String(it, Charsets.ISO_8859_1) } ?: "")
                    crashTokens(text).joinToString(" ")
                }
        }.getOrDefault(emptyList())
    }

    internal fun cpuPercent(cpu: Long, elapsed: Long): Double? =
        if (elapsed > 0 && cpu >= 0) cpu.toDouble() * 100 / elapsed else null

    suspend fun report(coverage: Coverage, crashes: Boolean): String {
        val snapshot = session?.snapshot()
        val currentId = sessionId
        val consent = enabled
        return withContext(worker) {
            val after = if (coverage == Coverage.CURRENT) snapshot?.optLong("bucket") ?: System.currentTimeMillis()
                else System.currentTimeMillis() - coverage.hours * HOUR
            val records = segments()
            val combined = recordsForCoverage(records, coverage, snapshot, currentId, after)
            val exits = exits(after)
            val count = combined.sumOf { it.optInt("pss_samples") }
            val seconds = combined.sumOf { it.optLong("foreground_ms") }
            val cpu = combined.sumOf { it.optLong("cpu_ms") }
            val frameBins = LongArray(FRAME_BUCKETS) { i -> combined.sumOf { it.optJSONArray("frames")?.optLong(i) ?: 0 } }
            val frameCount = frameBins.sum()
            fun percentile(fraction: Double): String {
                if (frameCount == 0L) return "N/A"
                val target = kotlin.math.ceil(frameCount * fraction).toLong()
                var seen = 0L
                val bucket = frameBins.indexOfFirst { seen += it; seen >= target }
                return if (bucket == FRAME_BUCKETS - 1) "250+" else bucket.toString()
            }
            val latest = combined.lastOrNull()
            fun format(value: Double?) = value?.let { "%.2f".format(Locale.ROOT, it) } ?: "N/A"
            fun peak(key: String) = combined.maxOfOrNull { it.optLong(key) }?.takeIf { it > 0 } ?: "N/A"
            buildString {
                appendLine(if (crashes) "SIGNUM PDF CRASH REPORT" else "SIGNUM PDF DIAGNOSTIC REPORT")
                appendLine("schema_version=1")
                append(Resources169.report())
                appendLine("app_version=${BuildConfig.VERSION_NAME}")
                appendLine("version_code=${BuildConfig.VERSION_CODE}")
                appendLine("build_type=${BuildConfig.BUILD_TYPE}")
                appendLine("report_created_utc=${Instant.now().truncatedTo(ChronoUnit.HOURS)}")
                appendLine("coverage=${coverage.name}; recorded_sessions=${combined.size}")
                appendLine("recording_enabled=$consent")
                appendLine("history_truncated=${records.size > 500}")
                appendLine("privacy=local_only; content_not_collected")
                appendLine("\n[DEVICE_AND_ENVIRONMENT]")
                appendLine("android_api=${Build.VERSION.SDK_INT}")
                appendLine("manufacturer=${safe(Build.MANUFACTURER)}")
                appendLine("model=${safe(Build.MODEL)}")
                appendLine("primary_abi=${safe(Build.SUPPORTED_ABIS.firstOrNull().orEmpty())}")
                appendLine("cpu_cores=${Runtime.getRuntime().availableProcessors()}")
                val environment = latest?.optJSONObject("environment")
                listOf("window_dp", "density_dpi", "font_scale", "orientation", "locale", "theme", "refresh_hz").forEach {
                    appendLine("$it=${safe(environment?.optString(it).orEmpty().ifEmpty { "N/A" })}")
                }
                appendLine("\n[SUMMARY]")
                appendLine("first_home_compose_frame_since_resume_ms=${latest?.opt("first_window_frame_ms") ?: "N/A"}")
                appendLine("foreground_ms=${if (combined.isEmpty()) "N/A" else seconds}")
                appendLine("observed_crashes=${if (Build.VERSION.SDK_INT >= 30 && cutoff != 0L) exits.count { it.first.startsWith("CRASH") } else "N/A"}")
                appendLine("observed_anrs=${if (Build.VERSION.SDK_INT >= 30 && cutoff != 0L) exits.count { it.first.substringBefore(' ') == "ANR" } else "N/A"}")
                appendLine("handled_failures=${combined.sumOf { it.optInt("handled") }}")
                if (!crashes) {
                    appendLine("\n[MEMORY]")
                    appendLine("pss_sample_count=$count")
                    appendLine("pss_avg_mib=${format(if (count > 0) combined.sumOf { it.optLong("pss_sum_kib") }.toDouble() / count / 1024 else null)}")
                    appendLine("pss_peak_observed_kib=${peak("pss_peak_kib")}")
                    appendLine("java_heap_peak_observed_bytes=${peak("java_peak_bytes")}")
                    appendLine("native_heap_peak_observed_bytes=${peak("native_peak_bytes")}")
                    appendLine("\n[CPU]")
                    appendLine("process_cpu_ms=${if (seconds > 0) cpu else "N/A"}")
                    appendLine("average_core_equivalent_percent=${format(cpuPercent(cpu, seconds))}")
                    appendLine("\n[RENDERING]")
                    appendLine("frame_count=$frameCount")
                    appendLine("method=${if (Build.VERSION.SDK_INT >= 31) "deadline_api31_or_refresh_rate" else "approximate_refresh_rate"}")
                    appendLine("dropped_reports=${combined.sumOf { it.optLong("dropped") }}")
                    val deadlineSamples = combined.sumOf { it.optLong("deadline_samples") }
                    appendLine("deadline_samples=$deadlineSamples")
                    appendLine("missed_deadline_percent=${format(if (deadlineSamples > 0) combined.sumOf { it.optLong("missed") } * 100.0 / deadlineSamples else null)}")
                    listOf(.50, .95, .99, 1.0).forEach { appendLine("frame_p${(it * 100).toInt()}_ms=${percentile(it)}") }
                    appendLine("\n[BATTERY_DEVICE_CONTEXT]")
                    appendLine("start_percent=${combined.firstOrNull()?.opt("battery_start_percent") ?: "N/A"}")
                    appendLine("end_percent=${latest?.opt("battery_end_percent") ?: "N/A"}")
                    appendLine("charging=${latest?.opt("charging") ?: "N/A"}")
                    appendLine("attribution=whole_device_not_app_specific")
                    appendLine("\n[NAVIGATION]")
                    Route.entries.forEach { route ->
                        val visits = combined.sumOf { it.optJSONArray("routes")?.optInt(route.ordinal) ?: 0 }
                        if (visits > 0) appendLine("${route.name} visits=$visits")
                    }
                    appendLine("\n[SCANNER]")
                    appendLine("opencv_packaged=4.13.0")
                    ScanEvent.entries.forEach { event ->
                        val total = combined.sumOf { it.optJSONObject("scanner")?.optLong(event.name) ?: 0L }
                        if (total > 0) appendLine("${event.name}=$total")
                    }
                    appendLine("\n[OPERATIONS]")
                    Operation.entries.forEach { op ->
                        val values = combined.mapNotNull { it.optJSONObject("operations")?.optJSONArray(op.name) }
                        if (values.isNotEmpty()) {
                            val counts = Outcome.entries.joinToString(" ") { outcome -> "${outcome.name.lowercase(Locale.ROOT)}=${values.sumOf { it.optLong(outcome.ordinal) }}" }
                            appendLine("${op.name}${if (op == Operation.SCAN_EXTERNAL_FLOW) " user_interaction_included=true" else ""} $counts duration_ms_total=${values.sumOf { it.optLong(Outcome.entries.size) }} max_ms=${values.maxOf { it.optLong(Outcome.entries.size + 1) }}")
                        }
                    }
                }
                appendLine("\n[ERRORS_AND_EXIT_REASONS]")
                for ((reason, bucket) in exits) appendLine("$reason ${Instant.ofEpochMilli(bucket)}")
                crashDetails(after).forEachIndexed { k, line -> appendLine("crash_where_${k + 1}=$line") }
                // 1.2.10: the last Java crash as recorded by SIGNUM itself (types and code positions only)
                CrashRecorder.last()?.let { appendLine("\n[LAST_CRASH]"); append(it) }
                for (code in listOf("IO_FAILURE", "OUT_OF_MEMORY", "RESTRICTED", "UNSUPPORTED", "OTHER")) {
                    val failures = combined.sumOf { it.optJSONObject("error_codes")?.optInt(code) ?: 0 }
                    if (failures != 0) appendLine("handled_$code=$failures")
                }
                // 1.2.4: unsupported PDF operations by code (no content, no field names)
                val opCodes = combined.flatMap { r -> r.optJSONObject("error_codes")?.keys()?.asSequence()?.filter { it.startsWith("UNSUPPORTED:") }?.toList().orEmpty() }.toSortedSet()
                for (code in opCodes) appendLine("unsupported_operation_${code.removePrefix("UNSUPPORTED:")}=${combined.sumOf { it.optJSONObject("error_codes")?.optInt(code) ?: 0 }}")
                if (!crashes) {
                    appendLine("\n[TIMELINE]")
                    timeline(200).forEach { appendLine(it) }
                }
                Diag2.appCtx()?.let { appendLine(); append(io.github.karlagathon.signumpdf.update.UpdateLog180.report(it)) }
                appendLine("\n[LIMITATIONS]")
                appendLine("The model and display details may identify a device in combination. Missing data is N/A.")
                appendLine("Observed process exits may be incomplete. Android 8–10 do not expose historical exit reasons. Exit history is limited to the latest consent interval.")
                appendLine("CPU is process core-equivalent utilization during observed foreground use. Peak memory is the highest of periodic samples (sampled peak), not the true instantaneous peak. Battery figures are whole-device, not app usage.")
                appendLine("Frame durations are aggregated to 1 ms buckets. The last bucket includes frames 250 ms and longer.")
                appendLine("Battery data is whole-device context. No document text, filenames or personal data collected.")
                appendLine("END OF REPORT")
            }.replace("=null\n", "=N/A\n")
        }
    }

    /** 1.5: the report and the timeline together in one ZIP (no pictures, no document content) */
    suspend fun stageZip(report: String): File = withContext(worker) {
        val directory = tempReports().apply { mkdirs() }
        val stamp = Instant.now().toString().replace(':', '-')
        val out = File(directory, "SIGNUM-DIAGNOSTICS_${BuildConfig.VERSION_NAME}_$stamp.zip")
        java.util.zip.ZipOutputStream(out.outputStream().buffered()).use { z ->
            z.putNextEntry(java.util.zip.ZipEntry("report.txt")); z.write(report.toByteArray()); z.closeEntry()
            z.putNextEntry(java.util.zip.ZipEntry("timeline.txt")); z.write(timeline().joinToString("\n").toByteArray()); z.closeEntry()
        }
        out
    }

    private fun safe(s: String) = s.filter { it.isLetterOrDigit() || it in " ._-/" }.take(80)
    private fun tempReports() = File(ctx.cacheDir, "diagnostic-reports")

    suspend fun stageReport(report: String): File = withContext(worker) {
        val directory = tempReports().apply { mkdirs() }
        val files = directory.listFiles().orEmpty().sortedByDescending(File::lastModified)
        files.filter { it.lastModified() < System.currentTimeMillis() - DAYS }.forEach { it.delete() }
        val retained = directory.listFiles().orEmpty()
        if (retained.sumOf(File::length) + report.toByteArray().size > LIMIT) throw java.io.IOException()
        val stamp = Instant.now().toString().replace(':', '-')
        File(directory, "SIGNUM-DIAGNOSTICS_${BuildConfig.VERSION_NAME}_$stamp.txt").apply { writeText(report) }
    }
}
