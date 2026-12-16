package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.foundation.layout.fillMaxHeight
import io.github.karlagathon.signumpdf.ui.components.V2Group
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.MainActivity
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.CategoryRow
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.components.goldTopLine
import io.github.karlagathon.signumpdf.ui.lock.AppLock
import io.github.karlagathon.signumpdf.ui.lock.RelockTimeout
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import java.io.File

private val Green = Color(0xFF2FA866)
private val Blue = Color(0xFF3B7BE0)
private val Gold = Color(0xFFC6A66B)
private val Amber = Color(0xFFE0A33B)
private val Red = Color(0xFFB4232A)

/**
 * 1.3.7 beta.17 — redesign 1.4.6 Security and privacy (agreed 14.12.2026). Everything shown here is a real,
 * existing setting: AppLock (fingerprint / face / PIN, relock time), privacy mode (FLAG_SECURE), signature lock,
 * recents, temporary files with their real size, Android permissions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecuritySettings() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val L = AppLock
    var protect by remember { mutableStateOf(false) }
    var showPerms by remember { mutableStateOf(false) }
    var confirmOff by remember { mutableStateOf(false) }

    // ---- status card
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(18.dp)).background(c.surface)
        .border(1.dp, c.cardOutline, RoundedCornerShape(18.dp)).goldTopLine().padding(16.dp).testTag("lock_status")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background((if (L.enabled) Green else c.muted).copy(alpha = .18f)),
                contentAlignment = Alignment.Center) {
                Icon(if (L.enabled) Icons.Outlined.Lock else Icons.Outlined.LockOpen, null, tint = if (L.enabled) Green else c.text2)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(stringResource(if (L.enabled) R.string.lock_on_done else R.string.lock_off_done), color = c.text,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (L.enabled) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    if (L.fingerprint || (L.bio && !L.bioWeak)) Chip(stringResource(R.string.lock_finger), Green)
                    if (L.bioWeak) Chip(stringResource(R.string.lock_face), Blue)
                    if (L.pin) Chip(stringResource(R.string.lock_pin), Gold)
                }
            }
        }
        if (!L.enabled) SButton(stringResource(R.string.lock_setup), { protect = true }, Modifier.fillMaxWidth().padding(top = 12.dp), primary = true)
    }

    // ---- how to unlock: colour tiles (tap = change the methods; Android decides which biometric window appears)
    Section(stringResource(R.string.sec_how))
    // 1.4.0 (owner): the three tiles are always the same size — short labels, equal height
    // 1.4.0 fix (owner's crash 16.12.2026): no intrinsic height here — the tile labels shrink to fit (BoxWithConstraints),
    // which cannot be measured intrinsically; the three tiles get one fixed height instead
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MethodTile(Icons.Outlined.Fingerprint, stringResource(R.string.sec_short_finger), Green, L.fingerprint || (L.bio && !L.bioWeak), Modifier.weight(1f)) {
            L.confirmIfLocked { protect = true } }
        MethodTile(Icons.Outlined.Face, stringResource(R.string.sec_short_face), Blue, L.bioWeak, Modifier.weight(1f)) {
            L.confirmIfLocked { protect = true } }
        MethodTile(Icons.Outlined.Pin, stringResource(R.string.sec_short_pin), Gold, L.pin, Modifier.weight(1f)) {
            L.confirmIfLocked { protect = true } }
    }
    Hint(stringResource(R.string.lock_bio_note))

    // ---- relock after: chips
    if (L.enabled) {
        Section(stringResource(R.string.lock_again_after))
        val options = RelockTimeout.entries.zip(listOf(
            R.string.lock_immediately, R.string.lock_30_seconds, R.string.lock_2_minutes,
            R.string.lock_5_minutes, R.string.lock_10_minutes, R.string.lock_15_minutes,
            R.string.lock_30_minutes, R.string.lock_1_hour, R.string.lock_cold_start,
        ))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.testTag("relock_timeout")) {
            options.forEach { (t, label) ->
                val on = L.relockTimeout == t
                Text(stringResource(label), color = if (on) Color(0xFF15120C) else c.text, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(18.dp))
                        .background(if (on) Gold else c.surface2).border(1.dp, if (on) Gold else c.cardOutline, RoundedCornerShape(18.dp))
                        .clickable { if (!on) L.putRelockTimeout(t) }.padding(horizontal = 14.dp, vertical = 9.dp))
            }
        }
    }

    // ---- 1.4.0 (owner 15.12.2026, mockup "SIGNUM Sigurnost v2"): the lower part as grouped cards with icons
    Section(stringResource(R.string.sec_extra))
    V2Group {
        IconSwitch(Icons.Outlined.Draw, Purple, stringResource(R.string.protect_signatures), stringResource(R.string.protect_signatures_sub), Prefs.signatureLock) { on ->
            if (on) Prefs.setSignatureLock(true) else AppLock.confirmIfLocked { Prefs.setSignatureLock(false) }
        }
        GroupDivider()
        IconSwitch(Icons.Outlined.VisibilityOff, Blue, stringResource(R.string.app_lock), stringResource(R.string.app_lock_sub), Prefs.appLock) { on ->
            val apply: () -> Unit = { Prefs.putAppLock(on); (App.activity as? MainActivity)?.setSecure(on); Unit }
            if (on) apply() else AppLock.confirmIfLocked(apply)
        }
    }

    Section(stringResource(R.string.privacy))
    V2Group {
        IconSwitch(Icons.Outlined.History, Gold, stringResource(R.string.keep_history), stringResource(R.string.keep_history_sub), Prefs.keepHistory) { Prefs.setKeepHistory(it) }
    }

    // what uses the internet — must stay true to the code (update check, Google scanner module, translation packs, AI model)
    Section(stringResource(R.string.net_title))
    V2Group {
        NetRow(Icons.Outlined.SystemUpdate, stringResource(R.string.net_updates), stringResource(R.string.net_chip_check), Amber)
        GroupDivider()
        NetRow(Icons.Outlined.DocumentScanner, stringResource(R.string.net_google_scanner), stringResource(R.string.net_chip_once), Amber)
        GroupDivider()
        NetRow(Icons.Outlined.Translate, stringResource(R.string.net_translation), stringResource(R.string.net_chip_once), Amber)
        GroupDivider()
        NetRow(Icons.Outlined.AutoAwesome, stringResource(R.string.net_ai_model), stringResource(R.string.net_chip_tap), Amber)
        GroupDivider()
        NetRow(Icons.Outlined.PictureAsPdf, stringResource(R.string.net_files_never), stringResource(R.string.net_chip_never), Green)
    }

    // temporary files with their real size
    val tempDirs = remember { listOf("print", "export", "camera", "tmp").map { File(ctx.cacheDir, it) } }
    var tempBytes by remember { mutableStateOf(tempDirs.sumOf { dirSize(it) }) }
    var confirmCleanup by remember { mutableStateOf(false) }
    Section(stringResource(R.string.sec_maintenance))
    V2Group {
        IconNav(Icons.Outlined.DeleteOutline, Red, stringResource(R.string.clear_temp), mb(tempBytes)) { confirmCleanup = true }
        GroupDivider()
        IconNav(Icons.Outlined.Shield, Green, stringResource(R.string.perm_settings), null) { showPerms = true }
    }
    if (confirmCleanup) SignumDialog(stringResource(R.string.clear_temp), { confirmCleanup = false }, stringResource(R.string.delete), {
        confirmCleanup = false
        tempDirs.forEach { it.deleteRecursively() }
        val cutoff = System.currentTimeMillis() - 3L * 24L * 60L * 60L * 1000L
        File(ctx.cacheDir, "share").listFiles()?.filter { it.name != "scans" && it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
        tempBytes = tempDirs.sumOf { dirSize(it) }
        App.toast(App.str(R.string.cleared))
    }) { Hint(stringResource(R.string.clear_temp_scope)) }
    if (showPerms) io.github.karlagathon.signumpdf.ui.home.PermissionsDialog { showPerms = false }

    // ---- turn the lock off (red, at the bottom)
    if (L.enabled) {
        Spacer(Modifier.height(16.dp))
        SButton(stringResource(R.string.lock_turn_off), { confirmOff = true }, Modifier.fillMaxWidth().testTag("lock_turn_off"), danger = true)
    }
    if (confirmOff) SignumDialog(stringResource(R.string.lock_turn_off), { confirmOff = false }, stringResource(R.string.lock_turn_off), {
        confirmOff = false
        L.confirmIfLocked { L.disable(); App.toast(App.str(R.string.lock_off_done)) }
    }, destructive = true)

    if (protect) androidx.compose.ui.window.Dialog({ protect = false },
        androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        io.github.karlagathon.signumpdf.ui.lock.ProtectScreen(onboarding = false) { protect = false }
    }
}

private fun dirSize(f: File): Long = if (!f.exists()) 0L else f.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
private fun mb(bytes: Long): String = if (bytes < 1024 * 1024) "${(bytes / 1024).coerceAtLeast(0)} KB"
    else String.format(java.util.Locale.getDefault(), "%.1f MB", bytes / 1048576.0)

@Composable
private fun Section(title: String) {
    Text(title, color = LocalSignum.current.text2, style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
}

@Composable
private fun Chip(label: String, colour: Color) {
    Text(label, color = colour, style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(colour.copy(alpha = .16f)).padding(horizontal = 10.dp, vertical = 4.dp))
}

@Composable
private fun MethodTile(icon: ImageVector, label: String, colour: Color, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalSignum.current
    Column(modifier.height(118.dp).clip(RoundedCornerShape(16.dp)).background(if (on) colour.copy(alpha = .12f) else c.surface2)
        .border(if (on) 1.5.dp else 1.dp, if (on) colour else c.cardOutline, RoundedCornerShape(16.dp))
        .clickable(onClick = onClick).padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(colour), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White)
        }
        io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel(label, c.text, Modifier.padding(top = 8.dp), maxSp = 15f, minSp = 11f)
        Spacer(Modifier.weight(1f))
        Box(Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape).background(if (on) colour else c.cardOutline))
    }
}

private val Purple = Color(0xFF8B5CF6)

@Composable
private fun GroupDivider() = androidx.compose.material3.HorizontalDivider(color = LocalSignum.current.separator)

@Composable
private fun IconBox(icon: ImageVector, colour: Color) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(colour.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = colour, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun IconSwitch(icon: ImageVector, colour: Color, title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().clickable(role = androidx.compose.ui.semantics.Role.Switch) { onChange(!checked) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconBox(icon, colour)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = c.text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            if (sub != null) Text(sub, color = c.muted, style = MaterialTheme.typography.bodySmall)
        }
        androidx.compose.material3.Switch(checked, onChange, colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedThumbColor = c.background, checkedTrackColor = c.accent, checkedBorderColor = c.accent,
            uncheckedThumbColor = c.text2, uncheckedTrackColor = c.surface2, uncheckedBorderColor = c.separator))
    }
}

@Composable
private fun IconNav(icon: ImageVector, colour: Color, title: String, value: String?, onClick: () -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBox(icon, colour)
        Text(title, color = c.text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        if (value != null) Text(value, color = io.github.karlagathon.signumpdf.ui.components.V2.Gold, style = MaterialTheme.typography.labelLarge)
        Icon(Icons.Outlined.KeyboardArrowRight, null, tint = c.muted)
    }
}

@Composable
private fun NetRow(icon: ImageVector, label: String, chip: String, colour: Color) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(22.dp))
        Text(label, color = c.text2, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        Chip(chip, colour)
    }
}
