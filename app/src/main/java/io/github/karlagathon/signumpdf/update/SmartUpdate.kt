package io.github.karlagathon.signumpdf.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.karlagathon.signumpdf.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/**
 * Smart Update (1.2.3 item 03). Reads a small JSON manifest from an HTTPS address the owner publishes (no token in
 * the app, no source code exposed), offers only an approved Stable build, downloads it with progress and checks
 * SHA-256, size, package, versionCode (no downgrade, no reinstall) and the signing certificate (the SIGNUM key)
 * before Android's own install confirmation. Documents, profile, signatures and settings are kept by Android's
 * normal update. Nothing is installed silently.
 */
data class UpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val sizeBytes: Long,
    val certSha256: String,
    val notes: Map<String, String>,
    val minSdk: Int,
    val published: String,
    /** 1.4.6 item 12: the detailed explanation of every change, for the "What's new" export (blocks split by an empty line) */
    val details: Map<String, String> = emptyMap(),
) {
    fun notesFor(lang: String): String = notes[lang] ?: notes["en"] ?: notes.values.firstOrNull().orEmpty()
    fun detailsFor(lang: String): String = details[lang] ?: details["en"] ?: ""
}

sealed interface UpdateVerdict {
    data class Available(val info: UpdateInfo) : UpdateVerdict
    data object UpToDate : UpdateVerdict
    /** the manifest is refused; [reason] is technical, shown in Details */
    data class Rejected(val reason: String) : UpdateVerdict
}

object UpdateRules {
    private val HEX64 = Regex("^[0-9a-f]{64}$")

    /** the phone's processor types, best first (empty in JVM tests) */
    fun deviceAbis(): List<String> = runCatching { Build.SUPPORTED_ABIS?.toList() }.getOrNull().orEmpty()

    /**
     * 1.4.4 (owner 17.12.2026): Stable comes as one small APK per processor type instead of one 436 MB APK for all.
     * The manifest's optional "abis" object maps an ABI (arm64-v8a, armeabi-v7a) to its own apkUrl / sha256 /
     * sizeBytes; the phone takes the first of its own ABIs that is listed. Older manifests and older app versions use
     * the top-level apkUrl, which stays a complete APK.
     */
    fun parse(json: String, abis: List<String> = deviceAbis()): UpdateInfo {
        val o = JSONObject(json)
        val notes = o.optJSONObject("notes")?.let { n -> n.keys().asSequence().associateWith { n.optString(it) } } ?: emptyMap()
        val split = o.optJSONObject("abis")
        val own = abis.firstNotNullOfOrNull { abi -> split?.optJSONObject(abi) }
        val src = own ?: o
        return UpdateInfo(
            versionCode = o.getLong("versionCode"), versionName = o.getString("versionName"),
            apkUrl = src.getString("apkUrl"), sha256 = src.getString("sha256").lowercase(), sizeBytes = src.optLong("sizeBytes", -1),
            certSha256 = o.getString("certSha256").lowercase().replace(":", ""), notes = notes,
            minSdk = o.optInt("minSdk", 26), published = o.optString("published"),
            details = o.optJSONObject("details")?.let { n -> n.keys().asSequence().associateWith { n.optString(it) } } ?: emptyMap(),
        ).also { require(o.optString("channel") == "stable") { "channel" }; require(o.optString("packageName") == PACKAGE) { "package" } }
    }

    const val PACKAGE = "io.github.karlagathon.signumpdf"

    /** decides from the manifest alone; the downloaded file is checked again by [verifyDownload] / [verifyArchive] */
    fun evaluate(json: String, installedCode: Long, sdk: Int, pinnedCert: String = BuildConfig.RELEASE_CERT_SHA256): UpdateVerdict {
        val info = try { parse(json) } catch (e: Exception) { return UpdateVerdict.Rejected("manifest: ${e.message}") }
        return when {
            !info.apkUrl.startsWith("https://") -> UpdateVerdict.Rejected("apk url is not https")
            !HEX64.matches(info.sha256) -> UpdateVerdict.Rejected("sha256 missing")
            info.certSha256 != pinnedCert.lowercase() -> UpdateVerdict.Rejected("certificate is not the SIGNUM release key")
            info.minSdk > sdk -> UpdateVerdict.Rejected("needs Android API ${info.minSdk}")
            info.versionCode <= installedCode -> UpdateVerdict.UpToDate // never a downgrade or the same build again
            else -> UpdateVerdict.Available(info)
        }
    }

    fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { i -> val b = ByteArray(64 * 1024); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** hash and size of the downloaded file */
    fun verifyDownload(f: File, info: UpdateInfo): String? = when {
        !f.exists() -> "missing"
        info.sizeBytes > 0 && f.length() != info.sizeBytes -> "size ${f.length()} != ${info.sizeBytes}"
        sha256(f) != info.sha256 -> "sha256 mismatch"
        else -> null
    }

    /** package, versionCode and signing certificate read from the APK itself (Android's parser) */
    fun verifyArchive(ctx: Context, apk: File, info: UpdateInfo, installedCode: Long, pinnedCert: String = BuildConfig.RELEASE_CERT_SHA256): String? {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val pi: PackageInfo = (if (Build.VERSION.SDK_INT >= 33) ctx.packageManager.getPackageArchiveInfo(apk.path, PackageManager.PackageInfoFlags.of(flags.toLong()))
            else @Suppress("DEPRECATION") ctx.packageManager.getPackageArchiveInfo(apk.path, flags)) ?: return "not an APK"
        val code = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
        val certs = certDigests(pi)
        return when {
            pi.packageName != PACKAGE -> "package ${pi.packageName}"
            code != info.versionCode -> "versionCode $code != ${info.versionCode}"
            code <= installedCode -> "downgrade"
            certs.isEmpty() -> "unsigned"
            certs.any { it != pinnedCert.lowercase() } -> "certificate"
            else -> null
        }
    }

    fun certDigests(pi: PackageInfo): List<String> {
        val sigs = if (Build.VERSION.SDK_INT >= 28) {
            val si = pi.signingInfo ?: return emptyList()
            if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory?.takeLast(1)?.toTypedArray() ?: emptyArray()
        } else @Suppress("DEPRECATION") pi.signatures ?: emptyArray()
        return sigs.map { s -> MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) } }
    }

    fun installedCode(ctx: Context): Long {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
    }
}

enum class UpdatePhase { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, VERIFYING, READY, STAGING, INSTALLING, CONFIRMATION, UNRESOLVED, COMPLETED, FAILED, NOT_CONFIGURED }

/**
 * 1.7.8 (owner 26.12.2026: "does the update finish when I leave the app?"): the file is fetched piece by piece. A lost connection (Wi-Fi to
 * mobile data, a lift) is tried again by itself from the place where it stopped; a file that was complete but not yet checked when the phone
 * closed the app is not asked for again. A server without ranges answers 200 and the file starts from zero.
 */
internal object PartFile {
    suspend fun fetch(part: File, size: Long, on: (Long, Long) -> Unit, tries: Int = 8,
                      wait: suspend (Long) -> Unit = { kotlinx.coroutines.delay(it) }, open: (Long) -> HttpURLConnection) {
        var failed = 0
        while (true) {
            coroutineContext.ensureActive()
            if (size > 0 && part.length() > size) part.delete()
            val have = part.length() // 0 when there is no file
            if (size > 0 && have == size) { on(have, size); return }
            try {
                val c = open(have)
                try {
                    val code = c.responseCode
                    if (code == 416 && have > 0) { part.delete(); throw java.io.IOException("HTTP 416") }
                    if (code == 429 || code >= 500) throw java.io.IOException("HTTP $code")
                    val resumed = code == 206 && have > 0
                    if (code != 200 && !resumed) error("HTTP $code")
                    var got = if (resumed) have else 0L
                    val all = if (size > 0) size else c.contentLengthLong.coerceAtLeast(0) + got
                    on(got, all)
                    c.inputStream.use { ins -> java.io.FileOutputStream(part, resumed).use { os ->
                        val b = ByteArray(64 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = ins.read(b); if (n < 0) break
                            os.write(b, 0, n); got += n; on(got, all)
                        }
                    } }
                    if (size > 0 && got < size) throw java.io.IOException("cut off at $got")
                    return
                } finally { c.disconnect() }
            } catch (e: java.io.IOException) {
                if (part.length() > have + 256 * 1024) failed = 0 // it moves on, only the line is bad
                if (++failed >= tries) throw e
                wait((1000L shl failed).coerceAtMost(30_000L))
            }
        }
    }
}

/** One update flow for the whole app (Settings and the start-up check share it). */
object SmartUpdate {
    var phase by mutableStateOf(UpdatePhase.IDLE); private set
    var info by mutableStateOf<UpdateInfo?>(null); private set
    var lastSuccess by mutableStateOf(0L); private set
    var installedNotes by mutableStateOf<UpdateInfo?>(null); private set
    var bytes by mutableStateOf(0L); private set
    var total by mutableStateOf(0L); private set
    var error by mutableStateOf<String?>(null); private set
    private var lastAutomaticAttempt: Long? = null
    private var cacheLoaded = false
    var stale by mutableStateOf(false); private set
    var revealSettingsUpdate = false

    private fun cache(ctx: Context) = ctx.getSharedPreferences("stable_availability", Context.MODE_PRIVATE)

    private fun restoreAvailability(ctx: Context) {
        val installed = UpdateRules.installedCode(ctx)
        if (!cacheLoaded) {
            cacheLoaded = true
            lastSuccess = cache(ctx).getLong("last_success", 0L)
            installedNotes = cachedNotes(ctx, "installed_notes", installed)
            val stored = cache(ctx).getString("manifest", null)
            info = stored?.let { UpdateRules.evaluate(it, installed, Build.VERSION.SDK_INT) }
                .let { (it as? UpdateVerdict.Available)?.info }
            if (info != null) { stale = true; phase = UpdatePhase.AVAILABLE }
            else if (stored != null) cache(ctx).edit().remove("manifest").apply()
        }
        if (info?.let { it.versionCode <= installed } == true) {
            info = null
            stale = false
            phase = UpdatePhase.UP_TO_DATE
            cache(ctx).edit().remove("manifest").apply()
        }
    }

    /** only the released app (not the .debug test app) and only with an owner-chosen HTTPS channel */
    val configured get() = BuildConfig.UPDATE_MANIFEST_URL.startsWith("https://") && BuildConfig.APPLICATION_ID == UpdateRules.PACKAGE

    private fun dir(ctx: Context) = File(ctx.cacheDir, "updates").apply { mkdirs() }

    suspend fun startupCheck(ctx: Context) {
        if (!configured) return
        restoreAvailability(ctx)
        UpdateLog180.settle(ctx, UpdateRules.installedCode(ctx), busy() || BackgroundUpdate.running || phase == UpdatePhase.READY)
        if (reconcileInstaller(ctx) || phase == UpdatePhase.COMPLETED) return
        if (!io.github.karlagathon.signumpdf.data.Prefs.updateCheck || busy()) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (lastAutomaticAttempt?.let { now - it < 15 * 60_000L } == true) return
        lastAutomaticAttempt = now
        check(ctx)
    }

    private fun busy() = phase in setOf(UpdatePhase.CHECKING, UpdatePhase.DOWNLOADING,
        UpdatePhase.VERIFYING, UpdatePhase.STAGING, UpdatePhase.INSTALLING, UpdatePhase.CONFIRMATION)

    suspend fun check(ctx: Context): Boolean = checkWith(ctx, configured, ::readManifest)

    internal suspend fun checkWith(ctx: Context, enabled: Boolean, fetch: () -> String): Boolean {
        if (!enabled) { phase = UpdatePhase.NOT_CONFIGURED; return false }
        if (busy()) return false
        restoreAvailability(ctx)
        phase = UpdatePhase.CHECKING
        error = null; why = null
        val result = try { withContext(Dispatchers.IO) {
            runCatching(fetch)
        } } catch (cancel: kotlinx.coroutines.CancellationException) {
            phase = if (info != null) UpdatePhase.AVAILABLE else UpdatePhase.IDLE
            throw cancel
        }
        return result.fold({ json ->
            io.github.karlagathon.signumpdf.ui.home.Support180.keep(json)
            when (val v = UpdateRules.evaluate(json, UpdateRules.installedCode(ctx), Build.VERSION.SDK_INT)) {
                is UpdateVerdict.Available -> {
                    lastSuccess = System.currentTimeMillis()
                    cache(ctx).edit().putLong("last_success", lastSuccess).putString("manifest", json).apply()
                    info = v.info
                    stale = false
                    phase = UpdatePhase.AVAILABLE
                    true
                }
                UpdateVerdict.UpToDate -> {
                    lastSuccess = System.currentTimeMillis()
                    val installed = UpdateRules.installedCode(ctx)
                    val listed = UpdateRules.parse(json).takeIf { it.versionCode == installed }
                    val editor = cache(ctx).edit().putLong("last_success", lastSuccess).remove("manifest")
                    if (listed != null) {
                        editor.putString("installed_notes", json)
                        installedNotes = listed
                    }
                    editor.apply()
                    info = null
                    stale = false
                    phase = UpdatePhase.UP_TO_DATE
                    true
                }
                is UpdateVerdict.Rejected -> {
                    // A malformed response cannot replace previously validated availability.
                    stale = info != null
                    error = v.reason
                    phase = UpdatePhase.FAILED
                    false
                }
            }
        }, { e ->
            stale = info != null
            why = UpdateLog180.whyLoad(e.javaClass.simpleName, e.message, false, UpdateLog180.online(ctx))
            error = e.message ?: e.javaClass.simpleName
            phase = UpdatePhase.FAILED
            false
        })
    }

    private fun readManifest(): String {
        val c = (URL(BuildConfig.UPDATE_MANIFEST_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            useCaches = false
        }
        try {
            if (c.responseCode != 200) error("HTTP ${c.responseCode}")
            if (c.url.protocol != "https") error("redirected to ${c.url.protocol}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    /** download + all checks; leaves a verified APK ready for Android's installer */
    suspend fun download(ctx: Context): File? {
        if (!check(ctx)) return null
        val i = info ?: return null
        UpdateLog180.begin(ctx, i); why = null
        val began = android.os.SystemClock.elapsedRealtime()
        phase = UpdatePhase.DOWNLOADING; bytes = 0; total = i.sizeBytes.coerceAtLeast(0); error = null
        val out = File(dir(ctx), "SIGNUM-${i.versionCode}.apk")
        val part = File(dir(ctx), out.name + ".part")
        try {
            withContext(Dispatchers.IO) {
                if (out.exists()) {
                    phase = UpdatePhase.VERIFYING
                    if (UpdateRules.verifyDownload(out, i) == null &&
                        UpdateRules.verifyArchive(ctx, out, i, UpdateRules.installedCode(ctx)) == null) return@withContext
                    if (!out.delete()) error("Cannot replace cached download")
                    phase = UpdatePhase.DOWNLOADING
                }
                // files of older versions only take room
                dir(ctx).listFiles()?.forEach { if (it.name != out.name && it.name != part.name) it.delete() }
                UpdateLog180.change(ctx) { it.copy(step = Step180.DOWNLOAD) }
                PartFile.fetch(part, i.sizeBytes, { got, all -> bytes = got; if (total <= 0) total = all }) { have ->
                    val c = (URL(i.apkUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000; readTimeout = 30_000
                        if (have > 0) setRequestProperty("Range", "bytes=$have-")
                    }
                    try { c.responseCode; if (c.url.protocol != "https") error("redirected to ${c.url.protocol}"); c } catch (e: Exception) { c.disconnect(); throw e }
                }
                phase = UpdatePhase.VERIFYING
                UpdateLog180.change(ctx) { it.copy(step = Step180.CHECK, bytes = part.length(), loadMs = it.loadMs + android.os.SystemClock.elapsedRealtime() - began) }
                UpdateRules.verifyDownload(part, i)?.let { error(it) }
                UpdateRules.verifyArchive(ctx, part, i, UpdateRules.installedCode(ctx))?.let { error(it) }
                if (out.exists()) out.delete()
                if (!part.renameTo(out)) error("rename")
            }
            UpdateLog180.change(ctx) { it.copy(step = Step180.CHECK, bytes = out.length(), fileOk = true) }
            phase = UpdatePhase.READY
            return out
        } catch (e: kotlinx.coroutines.CancellationException) {
            // paused / cancelled: the part already downloaded is kept for the next start (1.4.5 item 30)
            UpdateLog180.change(ctx) { it.copy(why = Why180.PAUSED, bytes = bytes, loadMs = it.loadMs + android.os.SystemClock.elapsedRealtime() - began) }
            phase = UpdatePhase.AVAILABLE; throw e
        } catch (e: Exception) {
            // a failed check deletes the part (never install or resume something that did not verify); a network
            // error keeps it so the download can continue
            val checking = phase == UpdatePhase.VERIFYING
            if (checking) part.delete()
            fail(ctx, UpdateLog180.whyLoad(e.javaClass.simpleName, e.message, checking, UpdateLog180.online(ctx)), "${e.javaClass.simpleName}: ${e.message}") { it.copy(bytes = bytes, fileOk = if (checking) false else it.fileOk) }
            error = e.message ?: e.javaClass.simpleName; phase = UpdatePhase.FAILED
            return null
        }
    }

    /** 1.8.0: what the screen says about the last failure */
    var why by mutableStateOf<Why180?>(null); private set
    private fun fail(ctx: Context, w: Why180, detail: String?, more: (Attempt180) -> Attempt180 = { it }) { why = w; UpdateLog180.change(ctx, more); UpdateLog180.failed(ctx, w, detail) }
    /** the phone does not let SIGNUM install: noted, because the user only sees Android's settings page */
    fun notAllowed(ctx: Context) { info?.let { UpdateLog180.begin(ctx, it) }; UpdateLog180.failed(ctx, Why180.PERMISSION, null); why = Why180.PERMISSION }

    fun canInstall(ctx: Context) = Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    private fun cachedNotes(ctx: Context, key: String, installed: Long): UpdateInfo? =
        cache(ctx).getString(key, null)?.let { json ->
            runCatching { UpdateRules.parse(json) }.getOrNull()?.takeIf { it.versionCode == installed }
        }

    /** PackageInstaller status describes its session. Completion is confirmed by the installed version. */
    private fun reconcileInstaller(ctx: Context): Boolean {
        val prefs = cache(ctx)
        val target = prefs.getLong("installer_target", -1)
        if (target <= 0) return false
        val id = prefs.getInt("installer_session", -1)
        val installed = UpdateRules.installedCode(ctx)
        if (installed >= target) {
            installedNotes = cachedNotes(ctx, "installer_manifest", installed)
            val finished = prefs.edit().remove("manifest")
            prefs.getString("installer_manifest", null)?.takeIf { installedNotes != null }?.let {
                finished.putString("installed_notes", it)
            }
            finished.apply()
            clearInstaller(ctx)
            File(dir(ctx), "SIGNUM-$target.apk").delete()
            if (info?.versionCode?.let { it <= installed } == true) info = null
            stale = false
            phase = UpdatePhase.COMPLETED
            return true
        }
        if (phase == UpdatePhase.STAGING) return true
        if (!prefs.getBoolean("installer_handoff", false)) {
            runCatching { ctx.packageManager.packageInstaller.abandonSession(id) }
            clearInstaller(ctx)
            phase = UpdatePhase.UNRESOLVED
            return true
        }
        val session = ctx.packageManager.packageInstaller.getSessionInfo(id)
        if (session?.appPackageName == UpdateRules.PACKAGE) {
            if (phase != UpdatePhase.CONFIRMATION && phase != UpdatePhase.INSTALLING) {
                // 1.7.8: the app was closed while Android's question was still open; nobody can answer it any more, so it is taken back
                // and the update is offered again (the checked file is still there) instead of waiting for ever
                runCatching { ctx.packageManager.packageInstaller.abandonSession(id) }
                clearInstaller(ctx)
                UpdateLog180.settle(ctx, installed, false)
                return false
            }
        } else {
            clearInstaller(ctx)
            phase = UpdatePhase.UNRESOLVED
        }
        return true
    }

    private fun clearInstaller(ctx: Context) {
        cache(ctx).edit().remove("installer_target").remove("installer_session").remove("installer_manifest").remove("installer_handoff").apply()
    }

    suspend fun install(ctx: Context, apk: File) {
        if (phase != UpdatePhase.READY) return
        val selected = info ?: return
        val installer = ctx.packageManager.packageInstaller
        phase = UpdatePhase.STAGING
        UpdateLog180.change(ctx) { it.copy(step = Step180.INSTALL) }
        var id = -1
        var committed = false
        try {
            withContext(Dispatchers.IO) {
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(UpdateRules.PACKAGE)
                    setSize(apk.length())
                    if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
                }
                id = installer.createSession(params)
                val prefs = cache(ctx)
                check(prefs.edit().putInt("installer_session", id).putLong("installer_target", selected.versionCode)
                    .putString("installer_manifest", prefs.getString("manifest", null)).commit())
                installer.openSession(id).use { session ->
                    session.openWrite("signum.apk", 0, apk.length()).use { output ->
                        apk.inputStream().use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                coroutineContext.ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                            }
                        }
                        session.fsync(output)
                    }
                    val intent = Intent(ctx, UpdateInstallReceiver::class.java)
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                    withContext(Dispatchers.Main) {
                        check(prefs.edit().putBoolean("installer_handoff", true).commit())
                        phase = UpdatePhase.INSTALLING
                        session.commit(PendingIntent.getBroadcast(ctx, id, intent, flags).intentSender)
                        committed = true
                        want(ctx, false)
                    }
                }
            }
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            if (!committed) phase = UpdatePhase.READY
            throw cancel
        } catch (failure: Exception) {
            fail(ctx, if (UpdateLog180.whyLoad("", failure.message, false, true) == Why180.SPACE) Why180.SPACE else Why180.OTHER, "${failure.javaClass.simpleName}: ${failure.message}")
            phase = UpdatePhase.FAILED
            error = failure.javaClass.simpleName
        } finally {
            if (!committed) {
                if (id >= 0) runCatching { installer.abandonSession(id) }
                clearInstaller(ctx)
            }
        }
    }

    /** Android's own question, kept because Android does not let an app in the background open it */
    private var question: Intent? = null

    /** the user asked for the update: remembered for half an hour, so it goes on when he comes back to the app */
    fun want(ctx: Context, on: Boolean) { cache(ctx).edit().apply { if (on) putLong("wanted_at", System.currentTimeMillis()) else remove("wanted_at") }.apply() }
    fun wanted(ctx: Context): Boolean = stillWanted(cache(ctx).getLong("wanted_at", 0L), System.currentTimeMillis())
    internal fun stillWanted(at: Long, now: Long) = at > 0 && now - at in 0..30 * 60_000L

    /** 1.8.0: Android's question was on the screen; when it was, and that it was */
    private var shownAt = 0L

    private fun show(ctx: Context, q: Intent): Boolean = runCatching { ctx.startActivity(Intent(q).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess.also { ok ->
        if (ok) { shownAt = android.os.SystemClock.elapsedRealtime(); UpdateLog180.change(ctx) { it.copy(step = Step180.ASKED) } } }

    /**
     * back in the app: opens Android's question when it could not be shown before. true = there is one, shown now or already.
     * 1.8.0: never a second time by itself. Android closes its question as soon as it is answered and installs behind SIGNUM; 1.7.8 took that
     * for "still waiting", asked again in the middle and the phone said the update could not be completed.
     */
    fun askAgain(ctx: Context): Boolean {
        val q = question ?: return false
        if (phase != UpdatePhase.CONFIRMATION) { question = null; return false }
        if (shownAt == 0L) show(ctx, q)
        return true
    }

    /** the user left Android's question without an answer: he may open it again himself, once nothing can be running any more */
    fun mayShowAgain(ctx: Context): Boolean = phase == UpdatePhase.CONFIRMATION && question != null && waitedEnough(shownAt, android.os.SystemClock.elapsedRealtime()) &&
        runCatching { ctx.packageManager.packageInstaller.getSessionInfo(cache(ctx).getInt("installer_session", -1)) != null }.getOrDefault(false)
    internal fun waitedEnough(shown: Long, now: Long) = shown > 0 && now - shown >= 30_000L
    fun showAgain(ctx: Context) { question?.let { if (mayShowAgain(ctx)) show(ctx, it) } }

    internal fun installResult(ctx: Context, intent: Intent) {
        val id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        if (id < 0 || cache(ctx).getInt("installer_session", -1) != id) return
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                phase = UpdatePhase.CONFIRMATION
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                question = confirm; shownAt = 0L
                if (confirm != null && !BackgroundUpdate.foreground) UpdateService.notifyReady(ctx) // opened by askAgain when the user comes back
                else if (confirm == null || !show(ctx, confirm)) {
                    fail(ctx, Why180.OTHER, "Android's question could not be opened")
                    runCatching { ctx.packageManager.packageInstaller.abandonSession(id) }
                    clearInstaller(ctx)
                    phase = UpdatePhase.UNRESOLVED
                }
            }
            PackageInstaller.STATUS_SUCCESS -> if (!reconcileInstaller(ctx)) phase = UpdatePhase.UNRESOLVED
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                clearInstaller(ctx); question = null
                fail(ctx, Why180.CANCELLED, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
                phase = if (info != null) UpdatePhase.READY else UpdatePhase.IDLE
            }
            else -> {
                clearInstaller(ctx); question = null
                val said = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                fail(ctx, UpdateLog180.whyInstall(status), "Android ($status) ${said.orEmpty()}".trim())
                phase = UpdatePhase.FAILED
                error = "Android ($status)"
            }
        }
    }

    fun reset() { if (phase == UpdatePhase.FAILED) phase = if (info != null) UpdatePhase.AVAILABLE else UpdatePhase.IDLE; error = null; why = null }
    fun cleanup(ctx: Context) { File(ctx.cacheDir, "updates").listFiles()?.forEach { it.delete() } }
}

/** Receives the installer's answer; asks the user via Android's confirmation screen when Android requires it. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SmartUpdate.installResult(context, intent)
    }
}
