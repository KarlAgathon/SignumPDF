package io.github.karlagathon.signumpdf.diagnostics

import android.content.Context
import android.os.Build
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.ArrayDeque
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

/**
 * 1.4.5 — ADVANCED DIAGNOSTICS 2.0 (owner's master directive). One system, built on the existing local diagnostics:
 *
 *  - [Level]: OFF / BASIC / ADVANCED / LAB. OFF collects nothing optional; BASIC counts operations and errors;
 *    ADVANCED adds the scan timeline, model executions and decisions; LAB adds detailed per-frame / per-corner data.
 *  - [Models]: a universal registry. Every model or algorithm that runs through [exec] appears in the inventory,
 *    the timeline, the statistics, the decision log, the benchmark selection and the exports — no extra code needed.
 *  - Events go through a bounded ring buffer and are written asynchronously in batches (NDJSON, rotated, size
 *    limited). The camera, the UI thread and inference never wait for diagnostics; dropped events are counted.
 *  - Privacy: only fixed codes, numbers and model ids are stored — never document text, names, numbers, images or
 *    file paths. Nothing is uploaded; export happens only when the user chooses it.
 *  - Missing measurements are written as NOT_AVAILABLE with a reason — never as zero, never invented.
 */
object Diag2 {
    const val SCHEMA = "2.0"

    enum class Level { OFF, BASIC, ADVANCED, LAB }

    /** 1.8.1 (owner 27.12.2026): the most detailed level from the start; whoever chose another one keeps it */
    @Volatile var level: Level = Level.LAB
        private set

    private lateinit var ctx: Context
    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "signum-diag2").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }
    private val ring = ArrayDeque<JSONObject>()
    private const val RING = 4000
    private const val BATCH = 64
    private const val FILE_LIMIT = 512 * 1024L
    private const val KEEP_FILES = 8
    val dropped = AtomicLong(0)
    val written = AtomicLong(0)
    private val pending = ArrayList<JSONObject>()
    val sessionId: String = UUID.randomUUID().toString().take(8)
    private val seq = AtomicLong(0)
    /** monotonic start of this process (durations), wall clock only for readable times */
    private val t0 = SystemClock.elapsedRealtimeNanos()

    fun init(context: Context) {
        ctx = context.applicationContext
        level = runCatching { Level.valueOf(prefs().getString("level", Level.LAB.name)!!) }.getOrDefault(Level.LAB)
        Models.registerBuiltIns()
    }

    private fun prefs() = ctx.getSharedPreferences("diag2", Context.MODE_PRIVATE)

    fun setLevel(l: Level) {
        level = l
        if (::ctx.isInitialized) prefs().edit().putString("level", l.name).apply()
        event("level", "set", "value" to l.name)
    }

    fun at(min: Level) = level != Level.OFF && level.ordinal >= min.ordinal

    fun dir(): File = File(ctx.filesDir, "diag2").apply { mkdirs() }

    // ------------------------------------------------------------------------------------------------ events

    /** one event; [fields] are numbers / fixed codes only (the privacy filter drops anything else) */
    fun event(kind: String, code: String, vararg fields: Pair<String, Any?>, min: Level = Level.BASIC) {
        if (!at(min) || !::ctx.isInitialized) return
        val e = JSONObject()
        e.put("seq", seq.incrementAndGet()); e.put("t_ms", (SystemClock.elapsedRealtimeNanos() - t0) / 1_000_000.0)
        e.put("wall", System.currentTimeMillis()); e.put("session", sessionId); e.put("kind", kind); e.put("code", Privacy.code(code))
        fields.forEach { (k, v) -> Privacy.put(e, k, v) }
        synchronized(ring) {
            if (ring.size >= RING) { ring.pollFirst(); dropped.incrementAndGet() }
            ring.addLast(e)
            pending += e
            if (pending.size >= BATCH) flushLocked()
        }
    }

    private fun flushLocked() {
        if (pending.isEmpty()) return
        val batch = ArrayList(pending); pending.clear()
        io.execute {
            runCatching {
                val d = dir()
                var f = File(d, "events-current.ndjson")
                if (f.length() > FILE_LIMIT) {
                    f.renameTo(File(d, "events-${System.currentTimeMillis()}.ndjson"))
                    d.listFiles { x -> x.name.startsWith("events-") && x.name != "events-current.ndjson" }
                        ?.sortedByDescending { it.name }?.drop(KEEP_FILES)?.forEach { it.delete() }
                    f = File(d, "events-current.ndjson")
                }
                f.appendText(batch.joinToString("\n", postfix = "\n") { it.toString() })
                written.addAndGet(batch.size.toLong())
            }
        }
    }

    fun flush() = synchronized(ring) { flushLocked() }

    /** events of the given period from the files on disk plus the ones still in memory (oldest first) */
    fun events(sinceWall: Long = 0L): List<JSONObject> {
        if (!::ctx.isInitialized) return emptyList()
        flush()
        io.submit { }.get()
        val out = ArrayList<JSONObject>()
        dir().listFiles { f -> f.name.endsWith(".ndjson") }?.sortedBy { if (it.name == "events-current.ndjson") "~" else it.name }?.forEach { f ->
            f.forEachLine { line -> runCatching { JSONObject(line) }.getOrNull()?.takeIf { it.optLong("wall") >= sinceWall }?.let(out::add) }
        }
        return out
    }

    fun clear() {
        synchronized(ring) { ring.clear(); pending.clear() }
        io.submit { dir().listFiles()?.forEach { it.delete() } }.get()
        dropped.set(0); written.set(0)
    }

    fun storageBytes(): Long = if (!::ctx.isInitialized) 0 else dir().listFiles()?.sumOf { it.length() } ?: 0

    // ------------------------------------------------------------------------------------------------ spans

    class Span internal constructor(val id: String, val op: String, val parent: String?, private val start: Long) {
        private var closed = false
        fun end(ok: Boolean = true, reason: String? = null, vararg fields: Pair<String, Any?>) {
            if (closed) return
            closed = true
            val ms = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
            event("span", op, "span" to id, "parent" to parent, "ms" to ms, "ok" to ok, "reason" to reason,
                "thread" to Thread.currentThread().name.take(24), *fields, min = Level.ADVANCED)
            Stats.add("op.$op", ms)
        }
    }

    /** a timed operation of the scan timeline (monotonic clock; overlapping spans are never summed) */
    fun begin(op: String, parent: Span? = null): Span =
        Span(UUID.randomUUID().toString().take(8), op, parent?.id, SystemClock.elapsedRealtimeNanos())

    inline fun <T> span(op: String, parent: Span? = null, block: (Span) -> T): T {
        val s = begin(op, parent)
        try { return block(s).also { s.end(true) } } catch (t: Throwable) { s.end(false, t.javaClass.simpleName); throw t }
    }

    // ------------------------------------------------------------------------------------------------ model executions

    /**
     * Universal model execution contract: every model / algorithm call goes through here. It is counted, timed
     * (first call = cold, later = warm), success / failure recorded, and the model appears everywhere automatically.
     */
    inline fun <T> exec(modelId: String, block: () -> T): T {
        val m = Models.touch(modelId)
        val start = SystemClock.elapsedRealtimeNanos()
        var ok = false
        try {
            val r = block()
            ok = r != null
            return r
        } finally {
            val ms = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
            m.record(ms, ok)
            event("exec", modelId, "ms" to ms, "ok" to ok, "cold" to (m.executions.get() == 1L), min = Level.ADVANCED)
        }
    }

    /** a scanner decision as it actually happened (not reconstructed afterwards) */
    fun decision(code: String, selected: String?, reason: String, vararg fields: Pair<String, Any?>) =
        event("decision", code, "selected" to selected, "reason" to reason, *fields, min = Level.ADVANCED)

    // ------------------------------------------------------------------------------------------------ device

    fun device(): JSONObject = JSONObject().apply {
        put("manufacturer", Build.MANUFACTURER); put("model", Build.MODEL); put("android", Build.VERSION.RELEASE)
        put("api", Build.VERSION.SDK_INT); put("abi", Build.SUPPORTED_ABIS.firstOrNull() ?: "NOT_AVAILABLE")
        put("cpu_cores", Runtime.getRuntime().availableProcessors())
        val am = ctx.getSystemService(android.app.ActivityManager::class.java)
        val mi = android.app.ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        put("ram_total_mb", mi.totalMem / 1048576); put("ram_available_mb", mi.availMem / 1048576)
        val rt = Runtime.getRuntime()
        put("java_heap_used_mb", (rt.totalMemory() - rt.freeMemory()) / 1048576)
        put("native_heap_mb", android.os.Debug.getNativeHeapAllocatedSize() / 1048576)
        put("thermal_status", if (Build.VERSION.SDK_INT >= 29) ctx.getSystemService(android.os.PowerManager::class.java)?.currentThermalStatus ?: "NOT_AVAILABLE"
            else NA("thermal status needs Android 10"))
        val bm = ctx.getSystemService(android.os.BatteryManager::class.java)
        put("battery_percent", bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: "NOT_AVAILABLE")
        put("power_save", ctx.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode ?: "NOT_AVAILABLE")
        put("gpu_memory", NA("not exposed by Android to apps"))
        put("cpu_frequency", NA("not readable without root on current Android"))
        put("npu", NA("no NNAPI / NPU execution provider configured"))
    }

    fun NA(reason: String) = JSONObject().put("value", "NOT_AVAILABLE").put("reason", reason)

    /**
     * 1.4.5 item 27: CPU of the process as two clearly named numbers — share of the whole phone (all cores = 100 %)
     * and the same load in "cores" (1.0 = one core fully busy). Never capped.
     */
    data class Cpu(val totalPercent: Double, val cores: Double, val coreCount: Int)

    fun cpu(processCpuMs: Long, elapsedMs: Long): Cpu? {
        if (elapsedMs <= 0 || processCpuMs < 0) return null
        val n = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val coresBusy = processCpuMs.toDouble() / elapsedMs
        return Cpu(coresBusy * 100 / n, coresBusy, n)
    }

    // ------------------------------------------------------------------------------------------------ fingerprint

    /** stable fingerprint of a configuration (sorted keys) */
    fun fingerprint(config: JSONObject): String {
        val keys = config.keys().asSequence().sorted().toList()
        val canon = keys.joinToString("|") { "$it=${config.opt(it)}" }
        return MessageDigest.getInstance("SHA-256").digest(canon.toByteArray()).joinToString("") { "%02x".format(it) }.take(16)
    }

    fun sha256(f: File): String? = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { ins -> val b = ByteArray(64 * 1024); while (true) { val n = ins.read(b); if (n < 0) break; md.update(b, 0, n) } }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    internal fun appCtx(): Context? = if (::ctx.isInitialized) ctx else null
}

/** statistics with the sample count always shown next to the percentiles */
object Stats {
    private val series = HashMap<String, ArrayDeque<Double>>()
    private const val KEEP = 2000

    fun add(key: String, v: Double) = synchronized(series) {
        val q = series.getOrPut(key) { ArrayDeque() }
        if (q.size >= KEEP) q.pollFirst()
        q.addLast(v)
    }

    data class Summary(val n: Int, val min: Double, val max: Double, val mean: Double, val p50: Double, val p90: Double,
                       val p95: Double, val p99: Double, val sd: Double) {
        fun json() = JSONObject().put("n", n).put("min", min).put("max", max).put("mean", mean).put("p50", p50).put("p90", p90)
            .put("p95", p95).put("p99", p99).put("sd", sd)
            .put("note", if (n < 20) "few samples — percentiles are rough" else "ok")
    }

    fun summary(values: List<Double>): Summary? {
        if (values.isEmpty()) return null
        val s = values.sorted()
        fun pct(p: Double) = s[((s.size - 1) * p).toInt().coerceIn(0, s.size - 1)]
        val mean = s.average()
        val sd = kotlin.math.sqrt(s.sumOf { (it - mean) * (it - mean) } / s.size)
        return Summary(s.size, s.first(), s.last(), mean, pct(.5), pct(.9), pct(.95), pct(.99), sd)
    }

    fun all(): Map<String, Summary> = synchronized(series) { series.mapValues { summary(it.value.toList())!! } }
}

/** privacy filter: fixed codes, numbers and booleans only; anything that looks like content is dropped */
object Privacy {
    fun code(s: String) = s.filter { it.isLetterOrDigit() || it in "._-:" }.take(60)

    fun put(o: JSONObject, key: String, v: Any?) {
        when (v) {
            null -> {}
            is Number, is Boolean -> o.put(code(key), v)
            is FloatArray -> o.put(code(key), JSONArray(v.map { (it * 10000).toInt() / 10000.0 }))
            is JSONObject -> o.put(code(key), v)
            is String -> o.put(code(key), code(v))
            else -> o.put(code(key), code(v.toString()))
        }
    }

    /** an exported report never contains these (paths, e-mail addresses, long digit runs) */
    fun clean(text: String): String = text
        .replace(Regex("""/(storage|data|sdcard)/[^\s"]*"""), "<path>")
        .replace(Regex("""content://[^\s"]*"""), "<uri>")
        .replace(Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}"""), "<email>")
        .replace(Regex("""\b\d{9,}\b"""), "<number>")
}

/** the universal model registry (inventory) */
object Models {
    enum class Kind { NEURAL_MODEL, ALGORITHM, EXTERNAL_SERVICE }

    class Entry(
        val id: String, val name: String, val kind: Kind, val purpose: String, val runtime: String,
        val asset: String? = null, val source: String? = null, val license: String? = null,
        val input: String = "NOT_AVAILABLE", val output: String = "NOT_AVAILABLE", val quantization: String = "NOT_AVAILABLE",
        val role: String = "primary",
    ) {
        val executions = AtomicLong(0); val failures = AtomicLong(0)
        @Volatile var firstMs: Double? = null; @Volatile var lastMs: Double? = null
        private val times = ArrayDeque<Double>()
        fun record(ms: Double, ok: Boolean) {
            val n = executions.incrementAndGet()
            if (!ok) failures.incrementAndGet()
            if (n == 1L) firstMs = ms
            lastMs = ms
            synchronized(times) { if (times.size >= 500) times.pollFirst(); times.addLast(ms) }
        }
        fun summary() = Stats.summary(synchronized(times) { times.drop(1).toList().ifEmpty { times.toList() } })
        fun json(withChecksum: Boolean): JSONObject = JSONObject().apply {
            put("id", id); put("name", name); put("kind", kind.name); put("purpose", purpose); put("runtime", runtime)
            put("role", role); put("input", input); put("output", output); put("quantization", quantization)
            put("source", source ?: "NOT_AVAILABLE"); put("license", license ?: "NOT_AVAILABLE")
            val file = locate()
            put("present", if (asset == null) "n/a (no model file)" else (file != null).toString())
            if (file != null) { put("file", file.name); put("size_bytes", file.length()); put("size_mb", "%.2f".format(Locale.ROOT, file.length() / 1048576.0)) }
            if (withChecksum && file != null) put("sha256", Diag2.sha256(file) ?: "NOT_AVAILABLE")
            put("executions", executions.get()); put("failures", failures.get())
            put("first_inference_ms", firstMs ?: "NOT_AVAILABLE"); put("last_inference_ms", lastMs ?: "NOT_AVAILABLE")
            summary()?.let { put("warm_inference_ms", it.json()) } ?: put("warm_inference_ms", "NOT_AVAILABLE")
            put("accelerator_requested", "CPU"); put("accelerator_actual", "CPU")
        }

        /** the real model file: bundled asset (copied to cache for hashing) or a downloaded copy */
        fun locate(): File? {
            val c = Diag2.appCtx() ?: return null
            val asset = this.asset ?: return null
            File(c.noBackupFilesDir, asset.substringAfterLast('/')).takeIf { it.isFile }?.let { return it }
            val dir = asset.substringBeforeLast('/', "")
            val listed = runCatching { c.assets.list(dir)?.contains(asset.substringAfterLast('/')) == true }.getOrDefault(false)
            if (!listed) return null
            val out = File(c.cacheDir, "diag2-models/" + asset.substringAfterLast('/'))
            if (!out.isFile) runCatching { out.parentFile?.mkdirs(); c.assets.open(asset).use { i -> out.outputStream().use { i.copyTo(it) } } }
            return out.takeIf { it.isFile }
        }
    }

    private val entries = LinkedHashMap<String, Entry>()

    fun register(e: Entry) = synchronized(entries) { entries.putIfAbsent(e.id, e) }
    fun all(): List<Entry> = synchronized(entries) { entries.values.toList() }
    /** a model that runs without being registered still appears (universal contract) */
    fun touch(id: String): Entry = synchronized(entries) {
        entries.getOrPut(id) { Entry(id, id, Kind.NEURAL_MODEL, "registered at first run", "NOT_AVAILABLE") }
    }

    fun registerBuiltIns() {
        // verified against the code: these are the models and algorithms SIGNUM really ships or calls
        register(Entry("fairscan", "FairScan segmentation v1.2.0", Kind.NEURAL_MODEL, "document mask (live and final page detection)",
            "LiteRT (TensorFlow Lite)", asset = "models/fairscan-v1.2.0.tflite", source = "github.com/pynicolas/fairscan-segmentation-model",
            license = "see Settings › Licences", input = "RGB image, resized", output = "per-pixel document mask"))
        // 1.4.6 item 7: the two ATLAS detectors run first; the others take over when they find nothing usable
        register(Entry("lean", "DocCornerNet LEAN (scanic)", Kind.NEURAL_MODEL, "live corners, first in the chain (paper documents)",
            "ONNX Runtime 1.22", asset = "models/doccornernet_lean.onnx", source = "github.com/marquaye/scanic", license = "MIT",
            input = "224x224 RGB, ImageNet mean/std, NHWC", output = "4 corners + score", quantization = "float32"))
        register(Entry("sa24", "DocAligner FastViT-SA24", Kind.NEURAL_MODEL, "corners right after capture, first in the chain (paper documents)",
            "ONNX Runtime 1.22", asset = "models/docaligner_fastvit_sa24.onnx", source = "github.com/DocsaidLab/DocAligner (release 1.1.1)", license = "Apache-2.0",
            input = "256x256 BGR /255, NCHW", output = "4 corner heat-maps 128x128", quantization = "float32"))
        register(Entry("docaligner", "DocAligner FastViT-T8", Kind.NEURAL_MODEL, "final corner regression after capture",
            "ONNX Runtime 1.22", asset = "models/docaligner_fastvit_t8.onnx", input = "RGB image", output = "4 corner heat-maps + confidence"))
        register(Entry("yolo_doc", "YOLO document region v1", Kind.NEURAL_MODEL, "coarse document region proposal (OpenCV still finds the edges)",
            "OpenCV DNN", asset = "models/yolo_doc_v1.onnx", input = "RGB image", output = "one bounding box", role = "fallback"))
        register(Entry("opencv_quad", "OpenCV quadrilateral detector", Kind.ALGORITHM, "edges and corners (contours, lines)", "OpenCV 4.13"))
        register(Entry("capture_edges", "Capture edge refinement", Kind.ALGORITHM, "full-resolution refinement of the final corners", "OpenCV 4.13"))
        register(Entry("scan_enhance", "SIGNUM filters (Auto, Document, Smart B&W…)", Kind.ALGORITHM, "paper normalisation, B&W, colour keeping", "Kotlin (CPU)"))
        register(Entry("tesseract_srp", "Tesseract (Serbian Cyrillic)", Kind.NEURAL_MODEL, "OCR, only when the user asks", "Tesseract4Android 4.9",
            asset = "ocr/srp.traineddata"))
        register(Entry("mlkit_text", "ML Kit text recognition (Latin)", Kind.NEURAL_MODEL, "OCR, only when the user asks", "Google ML Kit (bundled)"))
        register(Entry("google_scanner", "Google document scanner", Kind.EXTERNAL_SERVICE, "GOOGLE SCANNER option (black box)",
            "Google Play services", role = "option", input = "camera (inside Google's screen)", output = "page images"))
        register(Entry("mlkit_translate", "ML Kit translation", Kind.NEURAL_MODEL, "translate, only when the user asks", "Google ML Kit (downloaded language packs)"))
    }
}
