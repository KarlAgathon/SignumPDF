package io.github.karlagathon.signumpdf.ui.lock

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Crypto
import io.github.karlagathon.signumpdf.ui.App
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class RelockTimeout(val milliseconds: Long?) {
    IMMEDIATE(0L), SECONDS_30(30_000L), MINUTES_2(120_000L), MINUTES_5(300_000L),
    MINUTES_10(600_000L), MINUTES_15(900_000L), MINUTES_30(1_800_000L),
    HOUR_1(3_600_000L), COLD_START(null);

    fun elapsedSince(backgroundAt: Long, now: Long): Boolean =
        milliseconds?.let { now - backgroundAt >= it } ?: false
}

/** PIN verifier and lockout rules (pure, testable). The PIN itself is never stored or logged. */
object PinRules {
    /** 1.5.2 (owner 22.12.2026): the user chooses the length — 4 digits are enough for those who want it short */
    const val MIN = 4
    /** only a technical limit so the entry stays usable */
    const val MAX = 32
    const val FREE_TRIES = 5

    fun salt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    fun hash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.also { spec.clearPassword() }
    }

    fun verifier(pin: String, salt: ByteArray = salt()): ByteArray = salt + hash(pin, salt)

    fun matches(pin: String, verifier: ByteArray): Boolean {
        if (verifier.size != 48 || pin.length !in MIN..MAX) return false
        return MessageDigest.isEqual(hash(pin, verifier.copyOfRange(0, 16)), verifier.copyOfRange(16, 48))
    }

    fun valid(pin: String) = pin.length in MIN..MAX && pin.all { it.isDigit() }

    /** wait after [fails] wrong PINs: none for the first 5, then 30 s, 1 min, 2 min … up to 1 h */
    fun lockoutMs(fails: Int): Long = if (fails < FREE_TRIES) 0L else minOf(30_000L shl (fails - FREE_TRIES).coerceAtMost(7), 3_600_000L)

    /**
     * 1.5.2: how long the lock still waits, measured with the phone's running time since its start ([now], [setAt]) and
     * the number of starts ([boot], [setBoot]) — never with date and time, so changing the clock does not shorten it.
     * After a restart the running time begins at zero and the wait counts again from there.
     */
    fun remainingMs(waitMs: Long, setAt: Long, setBoot: Int, now: Long, boot: Int): Long {
        if (waitMs <= 0) return 0
        val passed = if (boot == setBoot && now >= setAt) now - setAt else now
        return (waitMs - passed.coerceAtLeast(0)).coerceIn(0, waitMs)
    }
}

/**
 * App lock (optional, works offline): fingerprint / face through Android's BiometricPrompt and/or an own PIN (4 digits or more).
 * Android decides which biometric appears in its prompt; the app cannot force fingerprint or face separately.
 * Privacy mode (hide from recents, block screenshots) is a separate switch.
 */
object AppLock {
    private lateinit var appCtx: Context
    private fun sp() = appCtx.getSharedPreferences("signum", Context.MODE_PRIVATE)

    var bio by mutableStateOf(false); private set
    /** face unlock of class "weak" (e.g. many Samsung phones) is allowed when the user chose face recognition */
    var bioWeak by mutableStateOf(false); private set
    var fingerprint by mutableStateOf(false); private set
    var pin by mutableStateOf(false); private set
    var relockTimeout by mutableStateOf(RelockTimeout.SECONDS_30); private set
    private var backgroundAt: Long? = null

    fun enteredBackground(now: Long) { backgroundAt = now }

    fun shouldRelockOnReturn(now: Long): Boolean {
        val since = backgroundAt ?: return false
        backgroundAt = null
        return enabled && relockTimeout.elapsedSince(since, now)
    }

    fun putRelockTimeout(timeout: RelockTimeout) = confirmIfLocked {
        sp().edit().putString("lock_timeout", timeout.name).apply()
        relockTimeout = timeout
    }
    val enabled get() = bio || pin
    var onboardingDone by mutableStateOf(true); private set

    fun init(ctx: Context) {
        appCtx = ctx.applicationContext
        val p = sp()
        // migration from 1.1.0: "app lock" there meant screen lock / biometric; keep it working, don't ask again
        if (!p.getBoolean("lock_v2", false)) {
            val e = p.edit().putBoolean("lock_v2", true)
            if (p.getBoolean("app_lock", false)) e.putBoolean("lock_bio", true).putBoolean("lock_devcred", true).putBoolean("onboard_lock_done", true)
            e.commit()
        }
        bio = p.getBoolean("lock_bio", false); bioWeak = p.getBoolean("lock_bio_weak", false)
        fingerprint = p.getBoolean("lock_fingerprint", bio && !bioWeak)
        relockTimeout = RelockTimeout.entries.firstOrNull { it.name == p.getString("lock_timeout", null) } ?: RelockTimeout.SECONDS_30
        pin = p.getString("lock_pin_v", null) != null
        onboardingDone = p.getBoolean("onboard_lock_done", false)
    }

    // ------------------------------------------------------------------ device capabilities

    data class Caps(val fingerprintHw: Boolean, val faceHw: Boolean, val strong: Int, val weak: Int) {
        val fingerprintReady get() = fingerprintHw && strong == BiometricManager.BIOMETRIC_SUCCESS
        /** face: strong (3D) face or, where Android exposes it, class-2 face unlock */
        val faceReady get() = faceHw && (strong == BiometricManager.BIOMETRIC_SUCCESS || weak == BiometricManager.BIOMETRIC_SUCCESS)
        val notEnrolled get() = strong == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED || weak == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
    }

    fun caps(ctx: Context): Caps {
        val pm = ctx.packageManager
        val bm = BiometricManager.from(ctx)
        return Caps(
            pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT),
            Build.VERSION.SDK_INT >= 29 && pm.hasSystemFeature(PackageManager.FEATURE_FACE),
            bm.canAuthenticate(BIOMETRIC_STRONG), bm.canAuthenticate(BIOMETRIC_WEAK),
        )
    }

    // ------------------------------------------------------------------ setup

    fun save(useBio: Boolean, faceWeak: Boolean, newPin: String?, keepPin: Boolean, useFingerprint: Boolean = useBio && !faceWeak) {
        val e = sp().edit().putBoolean("lock_bio", useBio).putBoolean("lock_bio_weak", useBio && faceWeak)
            .putBoolean("lock_fingerprint", useFingerprint).putBoolean("onboard_lock_done", true).remove("lock_devcred")
        when {
            newPin != null -> e.putString("lock_pin_v", Base64.encodeToString(Crypto.localEncrypt(PinRules.verifier(newPin)), Base64.NO_WRAP)).putInt("lock_fail", 0).putLong("lock_wait", 0).remove("lock_until")
            !keepPin -> e.remove("lock_pin_v").remove("lock_fail").remove("lock_until").remove("lock_wait")
        }
        e.commit()
        init(appCtx)
    }

    fun skipSetup() { sp().edit().putBoolean("onboard_lock_done", true).commit(); onboardingDone = true }

    fun disable() = save(useBio = false, faceWeak = false, newPin = null, keepPin = false)

    // ------------------------------------------------------------------ PIN

    sealed interface PinResult { data object Ok : PinResult; data class Wrong(val left: Int) : PinResult; data class Wait(val ms: Long) : PinResult }

    private fun boot(): Int = runCatching { android.provider.Settings.Global.getInt(appCtx.contentResolver, android.provider.Settings.Global.BOOT_COUNT) }.getOrDefault(-1)
    private fun running(): Long = android.os.SystemClock.elapsedRealtime()

    private fun startWait(ms: Long) = sp().edit().putLong("lock_wait", ms).putLong("lock_wait_at", running()).putInt("lock_wait_boot", boot()).remove("lock_until")

    fun waitMs(): Long {
        val p = sp()
        // a wait started by an older version (kept by date and time) goes on with its full length for these wrong tries
        if (p.getLong("lock_until", 0) > 0) startWait(PinRules.lockoutMs(p.getInt("lock_fail", 0))).commit()
        return PinRules.remainingMs(p.getLong("lock_wait", 0), p.getLong("lock_wait_at", 0), p.getInt("lock_wait_boot", -1), running(), boot())
    }

    fun checkPin(entered: String): PinResult {
        val w = waitMs(); if (w > 0) return PinResult.Wait(w)
        val v = runCatching { Crypto.localDecrypt(Base64.decode(sp().getString("lock_pin_v", null), Base64.NO_WRAP)) }.getOrNull()
        if (v != null && PinRules.matches(entered, v)) { sp().edit().putInt("lock_fail", 0).putLong("lock_wait", 0).commit(); return PinResult.Ok }
        val fails = sp().getInt("lock_fail", 0) + 1
        val lock = PinRules.lockoutMs(fails)
        startWait(lock).putInt("lock_fail", fails).commit()
        return if (lock > 0) PinResult.Wait(lock) else PinResult.Wrong(PinRules.FREE_TRIES - fails)
    }

    // ------------------------------------------------------------------ biometric

    private fun authenticators(): Int {
        val bm = BiometricManager.from(appCtx)
        var a = if (bioWeak) BIOMETRIC_WEAK else BIOMETRIC_STRONG
        // 1.1.0 users: their lock also accepted the phone's screen lock.
        // Biometric-only lock whose fingerprints / face were removed from the phone: the phone's own screen lock
        // (PIN / pattern / password, protected by Android) is accepted instead, so nobody is locked out.
        val devcred = sp().getBoolean("lock_devcred", false) || (!pin && bm.canAuthenticate(a) != BiometricManager.BIOMETRIC_SUCCESS)
        if (devcred) a = if (Build.VERSION.SDK_INT >= 30) a or DEVICE_CREDENTIAL else BIOMETRIC_WEAK or DEVICE_CREDENTIAL
        return a
    }

    /** shows Android's biometric prompt; [onOther] when the user chooses the PIN or cancels */
    fun promptBiometric(title: String, onOk: () -> Unit, onOther: () -> Unit) {
        val act = App.activity as? FragmentActivity ?: return onOther()
        val auth = authenticators()
        if (BiometricManager.from(act).canAuthenticate(auth) != BiometricManager.BIOMETRIC_SUCCESS) return onOther()
        val prompt = BiometricPrompt(act, ContextCompat.getMainExecutor(act), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onOk()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onOther()
        })
        val info = BiometricPrompt.PromptInfo.Builder().setTitle(title).setAllowedAuthenticators(auth).setConfirmationRequired(false)
        if (auth and DEVICE_CREDENTIAL == 0) info.setNegativeButtonText(App.str(if (pin) R.string.lock_use_pin else R.string.cancel))
        prompt.authenticate(info.build())
    }

    /** setup: the chosen biometric must work once before it is switched on */
    fun promptBiometricForSetup(face: Boolean, onOk: () -> Unit) {
        val act = App.activity as? FragmentActivity ?: return
        val a = if (face) BIOMETRIC_WEAK else BIOMETRIC_STRONG
        if (BiometricManager.from(act).canAuthenticate(a) != BiometricManager.BIOMETRIC_SUCCESS) { App.info = App.str(R.string.lock_not_enrolled); return }
        BiometricPrompt(act, ContextCompat.getMainExecutor(act), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onOk()
        }).authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(App.str(R.string.lock_test_bio)).setAllowedAuthenticators(a).setConfirmationRequired(false).setNegativeButtonText(App.str(R.string.cancel)).build())
    }

    fun biometricUsableNow(ctx: Context) = bio && BiometricManager.from(ctx).canAuthenticate(authenticators()) == BiometricManager.BIOMETRIC_SUCCESS

    /** runs [action] directly without a lock, otherwise after the user unlocked again (sensitive operations) */
    fun confirmIfLocked(action: () -> Unit) {
        if (!enabled) action() else App.reauth = action
    }
}
