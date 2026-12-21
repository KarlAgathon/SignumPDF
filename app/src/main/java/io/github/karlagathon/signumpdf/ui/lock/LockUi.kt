package io.github.karlagathon.signumpdf.ui.lock

import io.github.karlagathon.signumpdf.ui.theme.champagne
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import androidx.compose.foundation.horizontalScroll
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.delay

/** "Protect your Signum": shown once at first start (and once after the update), later from Settings. */
@Composable
fun ProtectScreen(onboarding: Boolean, onDone: () -> Unit) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val caps = remember { AppLock.caps(ctx) }
    var finger by remember { mutableStateOf(AppLock.fingerprint) }
    var face by remember { mutableStateOf(AppLock.bioWeak) }
    var pinOn by remember { mutableStateOf(AppLock.pin) }
    var none by remember { mutableStateOf(!AppLock.enabled && !onboarding) }
    var pinStep by remember { mutableStateOf(false) }
    fun finish(newPin: String?) {
        val useBio = finger || face
        val apply = {
            if (none) AppLock.disable() else AppLock.save(useBio, face, newPin, keepPin = pinOn && newPin == null, useFingerprint = finger)
            App.toast(App.str(if (none) R.string.lock_off_done else R.string.lock_on_done)); onDone()
        }
        // a biometric lock is only switched on after it worked once
        if (useBio && !none) AppLock.promptBiometricForSetup(face, apply) else apply()
    }
    BackHandler { if (pinStep) pinStep = false else { if (onboarding) AppLock.skipSetup(); onDone() } }
    Box(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (pinStep) PinSetup(onCancel = { pinStep = false }) { p -> finish(p) }
        else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            Icon(Icons.Outlined.VerifiedUser, null, tint = c.accent, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.lock_title), color = c.text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(stringResource(R.string.lock_sub), color = c.text2, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
            Option(Icons.Outlined.Fingerprint, R.string.lock_finger, if (caps.fingerprintReady) R.string.lock_finger_sub else if (caps.fingerprintHw) R.string.lock_not_enrolled else R.string.lock_no_hw,
                finger, enabled = caps.fingerprintReady, tag = "lock_finger") { finger = !finger; if (finger) none = false }
            Option(Icons.Outlined.Face, R.string.lock_face, if (caps.faceReady) R.string.lock_face_sub else if (caps.faceHw) R.string.lock_not_enrolled else R.string.lock_no_face,
                face, enabled = caps.faceReady, tag = "lock_face") { face = !face; if (face) none = false }
            Option(Icons.Outlined.Lock, R.string.lock_pin, R.string.lock_pin_sub, pinOn, enabled = true, tag = "lock_pin") { pinOn = !pinOn; if (pinOn) none = false }
            Option(Icons.Outlined.LockOpen, R.string.lock_none, R.string.lock_none_sub, none, enabled = true, tag = "lock_none") {
                none = !none; if (none) { finger = false; face = false; pinOn = false }
            }
            if (caps.fingerprintReady || caps.faceReady) Hint(stringResource(R.string.lock_bio_note))
            Spacer(Modifier.height(14.dp))
            val any = finger || face || pinOn || none
            SButton(stringResource(R.string.lock_continue), {
                if (pinOn && !AppLock.pin) pinStep = true else finish(null)
            }, Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("lock_continue"), enabled = any, outlined = false)
            if (pinOn && AppLock.pin) SButton(stringResource(R.string.lock_change_pin), { pinStep = true }, Modifier.fillMaxWidth().padding(top = 8.dp))
            Hint(stringResource(R.string.lock_forgot_info))
        }
    }
}

@Composable
private fun Option(icon: ImageVector, title: Int, sub: Int, on: Boolean, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).heightIn(min = 64.dp).clip(shape)
            .border(1.dp, if (on) c.accent else c.separator, shape).background(if (on) c.selectedFill else c.surface)
            .toggleable(value = on, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() }).testTag(tag).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (enabled) c.accent else c.muted, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(stringResource(title), color = if (enabled) c.text else c.muted, fontWeight = FontWeight.SemiBold)
            Text(stringResource(sub), color = c.text2, style = MaterialTheme.typography.bodySmall)
        }
        val box = RoundedCornerShape(4.dp)
        Box(Modifier.size(22.dp).clip(box).border(2.dp, if (enabled) c.accent else c.muted, box).background(if (on) c.accent else c.surface),
            contentAlignment = Alignment.Center) {
            if (on) Icon(Icons.Outlined.Check, null, tint = c.background, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun PinSetup(onCancel: () -> Unit, onPin: (String) -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf<Int?>(null) }
    PinPad(title = stringResource(if (first == null) R.string.lock_pin_new else R.string.lock_pin_repeat), message = msg?.let { stringResource(it) },
        hint = stringResource(R.string.d152_pin_hint), onCancel = onCancel) { p ->
        val f = first
        if (f == null) { first = p; msg = null; true }
        else if (f == p) { onPin(p); true }
        else { first = null; msg = R.string.lock_pin_mismatch; true }
    }
}

/**
 * PIN pad; [onEntered] returns true when the input should be cleared. 1.5.2: the PIN has as many digits as the user
 * likes (at least 4), so OK confirms it — the pad does not reveal how long the right PIN is.
 */
@Composable
fun PinPad(title: String, message: String?, onCancel: (() -> Unit)?, extra: (@Composable () -> Unit)? = null, hint: String? = null, onEntered: (String) -> Boolean) {
    val c = LocalSignum.current
    var pin by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(title, color = c.text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (hint != null) Text(hint, color = c.text2, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        // one dot per digit typed; with a long PIN the row scrolls and stays on the last digits
        val dots = rememberScrollState()
        LaunchedEffect(pin.length) { dots.scrollTo(dots.maxValue) }
        Row(Modifier.padding(vertical = 18.dp).heightIn(min = 16.dp).widthIn(max = 260.dp).horizontalScroll(dots).testTag("pin_dots"), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(maxOf(PinRules.MIN, pin.length)) { i ->
                Box(Modifier.size(16.dp).clip(CircleShape).border(2.dp, c.accent, CircleShape).background(if (i < pin.length) c.accent else c.background)) }
        }
        Text(message ?: " ", color = c.error, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, modifier = Modifier.heightIn(min = 36.dp))
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "<", "0", "ok")
        val ready = pin.length >= PinRules.MIN
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                row.forEach { k ->
                    Box(Modifier.size(72.dp).clip(CircleShape)
                        .then(if (k == "ok") Modifier.champagne(ready, c.surface) else Modifier.border(1.dp, c.separator, CircleShape))
                        .clickable(enabled = k != "ok" || ready, role = Role.Button) {
                            when (k) {
                                "<" -> pin = pin.dropLast(1)
                                "ok" -> if (onEntered(pin)) pin = ""
                                else -> if (pin.length < PinRules.MAX) pin += k
                            }
                        }.testTag("pin_$k"), contentAlignment = Alignment.Center) {
                        when (k) {
                            "<" -> Icon(Icons.AutoMirrored.Outlined.Backspace, stringResource(R.string.delete), tint = c.text)
                            "ok" -> Icon(Icons.Outlined.Check, stringResource(R.string.d152_pin_ok), tint = if (ready) Champagne.Ink else c.muted, modifier = Modifier.size(34.dp))
                            else -> Text(k, color = c.text, fontSize = 26.sp)
                        }
                    }
                }
            }
        }
        extra?.invoke()
        if (onCancel != null) SButton(stringResource(R.string.cancel), onCancel, Modifier.padding(top = 10.dp).widthIn(min = 160.dp))
    }
}

/**
 * Lock screen covering everything. [confirm] = re-authentication for a sensitive action (can be cancelled),
 * otherwise the app start / resume lock.
 */
@Composable
fun LockScreen(confirm: Boolean, onUnlocked: () -> Unit, onCancel: () -> Unit) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var msg by remember { mutableStateOf<String?>(null) }
    var wait by remember { mutableLongStateOf(AppLock.waitMs()) }
    var forgot by remember { mutableStateOf(false) }
    val title = App.str(if (confirm) R.string.lock_confirm else R.string.unlock_app)
    fun bio() = AppLock.promptBiometric(title, onUnlocked) {}
    LaunchedEffect(Unit) { if (AppLock.bio) bio() }
    LaunchedEffect(wait) { if (wait > 0) { delay(1000); wait = AppLock.waitMs() } }
    BackHandler { if (confirm) onCancel() else App.activity?.moveTaskToBack(true) }
    Box(Modifier.fillMaxSize().background(c.background).pointerInput(Unit) { detectTapGestures { } }.windowInsetsPadding(WindowInsets.safeDrawing).testTag("lock_screen")) {
        if (AppLock.pin) {
            PinPad(
                title = stringResource(if (confirm) R.string.lock_confirm else R.string.app_locked),
                message = if (wait > 0) stringResource(R.string.lock_wait, (wait / 1000 + 1).toInt()) else msg,
                onCancel = if (confirm) onCancel else null,
                extra = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        if (AppLock.biometricUsableNow(ctx)) SButton(stringResource(R.string.lock_use_bio), { bio() }, icon = Icons.Outlined.Fingerprint)
                        SButton(stringResource(R.string.lock_forgot), { forgot = true }, outlined = false)
                    }
                },
            ) { p ->
                when (val r = AppLock.checkPin(p)) {
                    AppLock.PinResult.Ok -> onUnlocked()
                    is AppLock.PinResult.Wrong -> msg = App.str(R.string.lock_wrong, r.left)
                    is AppLock.PinResult.Wait -> { wait = r.ms; msg = null }
                }
                true
            }
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(Icons.Outlined.Lock, null, tint = c.accent, modifier = Modifier.padding(16.dp).size(56.dp))
            Text(stringResource(if (confirm) R.string.lock_confirm else R.string.app_locked), color = c.text, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(20.dp))
            SButton(stringResource(R.string.unlock), { bio() }, outlined = false, icon = Icons.Outlined.Fingerprint)
            if (confirm) SButton(stringResource(R.string.cancel), onCancel, Modifier.padding(top = 8.dp))
            SButton(stringResource(R.string.lock_forgot), { forgot = true }, Modifier.padding(top = 8.dp), outlined = false)
        }
    }
    if (forgot) SignumDialog(stringResource(R.string.lock_forgot), { forgot = false }, stringResource(R.string.lock_open_app_info), {
        forgot = false
        runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }) { Text(stringResource(R.string.lock_forgot_text), color = c.text) }
}
