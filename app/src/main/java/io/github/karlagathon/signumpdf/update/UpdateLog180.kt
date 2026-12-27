package io.github.karlagathon.signumpdf.update

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import io.github.karlagathon.signumpdf.R
import org.json.JSONArray
import org.json.JSONObject

/** why an update did not finish, in words a person understands ([text]); the technical answer stays beside it */
enum class Why180(val text: Int) {
    INTERNET(R.string.u180_why_internet), SERVER(R.string.u180_why_server), SPACE(R.string.u180_why_space), PERMISSION(R.string.u180_why_permission),
    FILE(R.string.u180_why_file), CANCELLED(R.string.u180_why_cancelled), BLOCKED(R.string.u180_why_blocked), CONFLICT(R.string.u180_why_conflict),
    DEVICE(R.string.u180_why_device), INVALID(R.string.u180_why_invalid), CLOSED(R.string.u180_why_closed), PAUSED(R.string.u180_why_paused), OTHER(R.string.u180_why_other)
}

/** how far it came */
enum class Step180(val text: Int) { START(R.string.upd_step_check), DOWNLOAD(R.string.upd_step_download), CHECK(R.string.upd_step_security), INSTALL(R.string.upd_step_install), ASKED(R.string.u180_step_asked), DONE(R.string.update_completed) }

data class Attempt180(
    val at: Long, val from: String, val to: String, val toCode: Long, val step: Step180 = Step180.START, val why: Why180? = null, val detail: String? = null,
    val bytes: Long = 0, val total: Long = 0, val loadMs: Long = 0, val wifi: Boolean? = null, val free: Long = 0, val saver: Boolean = false, val allowed: Boolean = true,
    val fileOk: Boolean? = null, val end: Long = 0,
) {
    fun json(): JSONObject = JSONObject().put("at", at).put("from", from).put("to", to).put("toCode", toCode).put("step", step.name).put("bytes", bytes).put("total", total)
        .put("loadMs", loadMs).put("free", free).put("saver", saver).put("allowed", allowed).put("end", end).apply {
            why?.let { put("why", it.name) }; detail?.let { put("detail", it) }; wifi?.let { put("wifi", it) }; fileOk?.let { put("fileOk", it) } }

    companion object {
        fun of(o: JSONObject) = Attempt180(o.getLong("at"), o.optString("from"), o.optString("to"), o.optLong("toCode"),
            Step180.entries.firstOrNull { it.name == o.optString("step") } ?: Step180.START, Why180.entries.firstOrNull { it.name == o.optString("why") },
            o.optString("detail").ifEmpty { null }, o.optLong("bytes"), o.optLong("total"), o.optLong("loadMs"), if (o.has("wifi")) o.optBoolean("wifi") else null,
            o.optLong("free"), o.optBoolean("saver"), o.optBoolean("allowed", true), if (o.has("fileOk")) o.optBoolean("fileOk") else null, o.optLong("end"))
    }
}

/**
 * 1.8.0 (owner 27.12.2026: "can the diagnostics show why the update failed?"): the last ten updates with everything needed to find the reason.
 * Kept on the phone only; it goes out only inside the report the user sends himself.
 */
object UpdateLog180 {
    const val KEEP = 10
    /** changes with every entry, so the open screen shows it */
    var revision by mutableIntStateOf(0); private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("update_log180", Context.MODE_PRIVATE)

    @Synchronized fun all(ctx: Context): List<Attempt180> = read(prefs(ctx).getString("list", null))

    internal fun read(text: String?): List<Attempt180> = runCatching { JSONArray(text ?: "[]").let { a -> (0 until a.length()).map { Attempt180.of(a.getJSONObject(it)) } } }.getOrDefault(emptyList())
    internal fun write(l: List<Attempt180>): String = JSONArray(l.takeLast(KEEP).map { it.json() }).toString()

    @Synchronized private fun put(ctx: Context, l: List<Attempt180>) { prefs(ctx).edit().putString("list", write(l)).commit(); android.os.Handler(android.os.Looper.getMainLooper()).post { revision++ } }

    /** a new attempt; one that is still open goes on (Pause and Continue are one attempt) */
    @Synchronized fun begin(ctx: Context, to: UpdateInfo) {
        val l = all(ctx); val last = l.lastOrNull()
        if (last != null && last.end == 0L && last.toCode == to.versionCode) { put(ctx, l.dropLast(1) + last.copy(why = null, detail = null, wifi = wifi(ctx), free = free(ctx), saver = saver(ctx), allowed = SmartUpdate.canInstall(ctx))); return }
        val from = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty()
        put(ctx, l + Attempt180(System.currentTimeMillis(), from, to.versionName, to.versionCode, total = to.sizeBytes.coerceAtLeast(0), wifi = wifi(ctx), free = free(ctx), saver = saver(ctx), allowed = SmartUpdate.canInstall(ctx)))
    }

    @Synchronized fun change(ctx: Context, how: (Attempt180) -> Attempt180) {
        val l = all(ctx); val last = l.lastOrNull() ?: return
        if (last.end != 0L) return
        put(ctx, l.dropLast(1) + how(last))
    }

    fun failed(ctx: Context, why: Why180, detail: String?) = change(ctx) { it.copy(why = why, detail = detail?.take(300), end = System.currentTimeMillis()) }

    /** the next start tells how it ended: the new version runs, or the phone closed SIGNUM in the middle */
    @Synchronized fun settle(ctx: Context, installed: Long, working: Boolean) {
        val last = all(ctx).lastOrNull() ?: return
        if (installed >= last.toCode && last.step != Step180.DONE) {
            val l = all(ctx); put(ctx, l.dropLast(1) + last.copy(step = Step180.DONE, why = null, detail = null, end = System.currentTimeMillis()))
        } else if (!working && last.end == 0L && last.why != Why180.PAUSED) change(ctx) { it.copy(why = Why180.CLOSED, end = System.currentTimeMillis()) }
    }

    fun last(ctx: Context): Attempt180? = all(ctx).lastOrNull()

    fun wifi(ctx: Context): Boolean? = runCatching {
        val cm = ctx.getSystemService(ConnectivityManager::class.java); val c = cm.getNetworkCapabilities(cm.activeNetwork ?: return@runCatching null) ?: return@runCatching null
        c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }.getOrNull()
    fun online(ctx: Context): Boolean = runCatching { ctx.getSystemService(ConnectivityManager::class.java).activeNetwork != null }.getOrDefault(true)
    fun free(ctx: Context): Long = runCatching { ctx.filesDir.usableSpace }.getOrDefault(0L)
    fun saver(ctx: Context): Boolean = runCatching { ctx.getSystemService(PowerManager::class.java).isPowerSaveMode }.getOrDefault(false)

    /** Pure (tested): the reason behind an exception while downloading or checking */
    fun whyLoad(name: String, message: String?, checking: Boolean, online: Boolean): Why180 {
        val m = message.orEmpty()
        return when {
            "ENOSPC" in m || "No space" in m -> Why180.SPACE
            checking -> Why180.FILE
            Regex("HTTP \\d+").containsMatchIn(m) -> Why180.SERVER
            !online || name in setOf("UnknownHostException", "ConnectException", "SocketTimeoutException", "SocketException", "NoRouteToHostException", "SSLHandshakeException", "SSLException", "InterruptedIOException", "ProtocolException") || "cut off" in m -> Why180.INTERNET
            else -> Why180.OTHER
        }
    }

    /** Pure (tested): PackageInstaller's status numbers */
    fun whyInstall(status: Int): Why180 = when (status) {
        2 -> Why180.BLOCKED; 3 -> Why180.CANCELLED; 4 -> Why180.INVALID; 5 -> Why180.CONFLICT; 6 -> Why180.SPACE; 7 -> Why180.DEVICE; else -> Why180.OTHER
    }

    fun report(ctx: Context): String = buildString {
        appendLine("[UPDATES]")
        appendLine("update_attempts: ${all(ctx).size}")
        appendLine("install_allowed: ${SmartUpdate.canInstall(ctx)}")
        appendLine("free_mib: ${free(ctx) / 1048576}")
        all(ctx).reversed().forEach { a ->
            appendLine("${java.time.Instant.ofEpochMilli(a.at)} ${a.from} -> ${a.to} (${a.toCode}) step=${a.step} why=${a.why ?: "-"} detail=${a.detail ?: "-"} mib=${a.bytes / 1048576}/${a.total / 1048576} load_ms=${a.loadMs} " +
                "wifi=${a.wifi ?: "-"} free_mib=${a.free / 1048576} saver=${a.saver} allowed=${a.allowed} file_ok=${a.fileOk ?: "-"}")
        }
    }
}
