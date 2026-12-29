package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import io.github.karlagathon.signumpdf.ui.components.Panel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import io.github.karlagathon.signumpdf.diagnostics.Diagnostics
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.LocalPostOffice
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Email
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Backup
import io.github.karlagathon.signumpdf.data.Crypto
import io.github.karlagathon.signumpdf.data.MyData
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.sign.CertStore
import io.github.karlagathon.signumpdf.sign.PdfSigner
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.Screen
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.ScreenColumn
import io.github.karlagathon.signumpdf.ui.components.SectionTitle
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Profile (name, email, photo – only on this phone), encrypted backup / restore and signing certificates. */
@Composable
fun ProfileScreen(section: Int? = null) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    // BUG 04: the profile is edited in a draft and only written with "Create profile" / "Save profile"
    var editing by remember { mutableStateOf(!Prefs.profileExists && false) }
    var name by remember { mutableStateOf(Prefs.profileName) }
    var email by remember { mutableStateOf(Prefs.profileEmail) }
    var photo by remember { mutableStateOf(Prefs.profilePhoto) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var smartHint by remember { mutableStateOf(false) }
    val dirty = editing && (name != Prefs.profileName || email != Prefs.profileEmail || photo != Prefs.profilePhoto)
    val emailOk = email.isBlank() || Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$").matches(email.trim())
    fun startEdit() { name = Prefs.profileName; email = Prefs.profileEmail; photo = Prefs.profilePhoto; editing = true }
    fun cancelEdit() {
        // a photo picked during editing but not saved is thrown away
        if (photo != Prefs.profilePhoto) photo?.let { runCatching { File(it).delete() } }
        name = Prefs.profileName; email = Prefs.profileEmail; photo = Prefs.profilePhoto; editing = false
    }
    fun saveProfile() {
        val created = !Prefs.profileExists
        val old = Prefs.profilePhoto
        var ph = photo
        if (ph != null && ph != old) {
            // the new photo replaces profile.jpg only now
            val dst = File(ctx.filesDir, "profile.jpg"); runCatching { File(ph!!).copyTo(dst, true); File(ph!!).delete() }; ph = dst.absolutePath
        }
        if (ph == null && old != null) runCatching { File(old).delete() }
        Prefs.putProfile(name.trim(), email.trim(), ph)
        photo = ph; editing = false
        App.toast(App.str(if (created) R.string.profile_created else R.string.profile_saved))
        // optional hint after creating: faster form filling with My data (never forced)
        if (created && Prefs.smartFill && "profile_smart_fill" !in Prefs.hiddenTips) smartHint = true
    }
    androidx.activity.compose.BackHandler(enabled = dirty || (editing && Prefs.profileExists)) { if (dirty) confirmDiscard = true else cancelEdit() }
    val bmp = remember(photo) { photo?.let { runCatching { android.graphics.BitmapFactory.decodeFile(it) }.getOrNull() } }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        u ?: return@rememberLauncherForActivityResult
        runCatching {
            val src = ctx.contentResolver.openInputStream(u)!!.use { android.graphics.BitmapFactory.decodeStream(it) }
            val s = 400f / maxOf(src.width, src.height)
            val small = Bitmap.createScaledBitmap(src, (src.width * s).toInt().coerceAtLeast(1), (src.height * s).toInt().coerceAtLeast(1), true)
            val f = File(ctx.filesDir, "profile_draft.jpg"); f.outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            photo = f.absolutePath
        }.onFailure { App.toast(App.str(R.string.err_image)) }
    }
    var backupPw by remember { mutableStateOf<ByteArray?>(null) }   // pending backup bytes, waiting for a file
    var askBackup by remember { mutableStateOf(false) }
    var restoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var lastBackup by remember {
        val sp = ctx.getSharedPreferences("signum", android.content.Context.MODE_PRIVATE)
        mutableStateOf(sp.getLong("bk_last_time", 0L) to sp.getLong("bk_last_size", 0L))
    }
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { u ->
        val b = backupPw; backupPw = null
        if (u != null && b != null) runCatching { ctx.contentResolver.openOutputStream(u)!!.use { it.write(b) } }
            .onSuccess {
                // beta.17 (1.4.7): remembered for the "last backup" card (device-only, never inside a backup)
                ctx.getSharedPreferences("signum", android.content.Context.MODE_PRIVATE).edit()
                    .putLong("bk_last_time", System.currentTimeMillis()).putLong("bk_last_size", b.size.toLong()).apply()
                lastBackup = System.currentTimeMillis() to b.size.toLong()
                App.toast(App.str(R.string.backup_saved))
            }.onFailure { App.toast(App.str(R.string.err_io)) }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u ?: return@rememberLauncherForActivityResult
        restoreBytes = runCatching { ctx.contentResolver.openInputStream(u)!!.use { it.readBytes() } }.getOrNull()
        if (restoreBytes == null) App.toast(App.str(R.string.err_read))
    }
    var p12 by remember { mutableStateOf<ByteArray?>(null) }
    val importP12 = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u ?: return@rememberLauncherForActivityResult
        p12 = runCatching { ctx.contentResolver.openInputStream(u)!!.use { it.readBytes() } }.getOrNull()
    }
    var makeCert by remember { mutableStateOf(false) }

    ScreenColumn {
        SignumTopBar(stringResource(section ?: R.string.profile), onBack = { if (dirty) confirmDiscard = true else if (editing && Prefs.profileExists) cancelEdit() else App.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Spacer(Modifier.height(16.dp))
            if (section == null || section == R.string.profile) {
            if (!editing && !Prefs.profileExists) {
                // 1.2.3 item 04: empty state – central profile icon, Add profile, what stays private
                Column(Modifier.fillMaxWidth().padding(top = 24.dp).testTag("profile_empty"), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(104.dp).clip(CircleShape).border(2.dp, c.accent, CircleShape), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Person, null, tint = c.accent, modifier = Modifier.size(58.dp))
                    }
                    Text(stringResource(R.string.profile_none), color = c.text, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.profile_local_hint), color = c.text2, style = MaterialTheme.typography.bodyMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    SButton("+  " + stringResource(R.string.profile_add), { startEdit() }, Modifier.fillMaxWidth().padding(top = 8.dp).testTag("profile_create"), primary = true)
                }
            } else {
                if (editing) ProfileEdit161(name, { name = it }, email, { email = it }, bmp, emailOk, name.isNotBlank() && emailOk && (dirty || !Prefs.profileExists), { pickPhoto.launch("image/*") }, { photo = null }, ::saveProfile)
                else ProfileCard161(bmp, ::startEdit) { confirmDelete = true }
            }

            Tiles161()

            }
            if (section == null || section == R.string.backup) {
            if (section == null) SectionTitle(stringResource(R.string.backup))
            // beta.17 — redesign 1.4.7: last-backup card, what is included with real counts, back up / restore
            Panel(Modifier.fillMaxWidth()) {
                val (time, bytes) = lastBackup
                val has = time > 0L
                val tone = if (has) androidx.compose.ui.graphics.Color(0xFF2FA866) else androidx.compose.ui.graphics.Color(0xFFE0A33B)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(tone.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
                        Icon(if (has) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff, null, tint = tone)
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(stringResource(R.string.backup_encrypted), color = c.text, style = MaterialTheme.typography.titleMedium)
                        Text(if (has) stringResource(R.string.bk_last, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(time)),
                                if (bytes < 1048576) "${bytes / 1024} KB" else String.format(Locale.getDefault(), "%.1f MB", bytes / 1048576.0))
                            else stringResource(R.string.bk_none), color = tone, style = MaterialTheme.typography.bodyMedium)
                        // beta.26 (1.4.7): older than 30 days → a gentle reminder in amber
                        if (has && Prefs.backupReminder && System.currentTimeMillis() - time > 30L * 86_400_000L)
                            Text(stringResource(R.string.bk_overdue), color = androidx.compose.ui.graphics.Color(0xFFE0A33B), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            SButton(stringResource(R.string.backup_create), { askBackup = true }, Modifier.fillMaxWidth(), primary = true)
            Text(stringResource(R.string.bk_included), color = c.text2, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
            Panel(Modifier.fillMaxWidth()) {
                @Composable fun line(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, n: Int?) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, tint = c.accent, modifier = Modifier.size(20.dp))
                        Text(label, color = c.text, modifier = Modifier.weight(1f).padding(start = 12.dp))
                        if (n != null) Text(n.toString(), color = c.text2, style = MaterialTheme.typography.titleSmall)
                        else Icon(Icons.Outlined.Check, null, tint = androidx.compose.ui.graphics.Color(0xFF2FA866), modifier = Modifier.size(18.dp))
                    }
                }
                line(Icons.Outlined.Draw, stringResource(R.string.bk_signatures), io.github.karlagathon.signumpdf.sign.SignatureVault.items.size)
                line(Icons.Outlined.Badge, stringResource(R.string.bk_people), MyData.items.size)
                line(Icons.Outlined.VerifiedUser, stringResource(R.string.bk_certs), CertStore.items.size)
                line(Icons.Outlined.Tune, stringResource(R.string.bk_settings), null)
                Hint(stringResource(R.string.bk_not))
            }
            SButton(stringResource(R.string.backup_restore), { openBackup.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth().padding(top = 8.dp))
            var remind by remember { mutableStateOf(Prefs.backupReminder) }
            SwitchRow(stringResource(R.string.bk_remind), stringResource(R.string.bk_remind_sub), remind) { remind = it; Prefs.backupReminder = it }

            }
            if (section == null || section == R.string.certs) {
            io.github.karlagathon.signumpdf.ui.components.V2Header(androidx.compose.material.icons.Icons.Outlined.WorkspacePremium, stringResource(R.string.certs), stringResource(R.string.certs_hint))
            CertStore.items.forEach { cert ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(cert.name, color = c.text)
                        Text((if (cert.selfMade) stringResource(R.string.cert_self) + " · " else "") + stringResource(R.string.cert_valid_to, DateFormat.getDateInstance().format(Date(cert.validTo))), color = c.muted, style = MaterialTheme.typography.bodySmall)
                    }
                    SButton(stringResource(R.string.delete), { CertStore.delete(cert.id) }, outlined = false)
                }
                HorizontalDivider(color = c.separator)
            }
            io.github.karlagathon.signumpdf.ui.components.V2Card(androidx.compose.material.icons.Icons.Outlined.AddCircleOutline, stringResource(R.string.cert_make), stringResource(R.string.x185_c_make), io.github.karlagathon.signumpdf.ui.components.V2.Gold, CertStore.items.isEmpty(), Modifier.padding(top = 12.dp).testTag("cert_make185"), radio = false) { makeCert = true }
            io.github.karlagathon.signumpdf.ui.components.V2Card(androidx.compose.material.icons.Icons.Outlined.FileOpen, stringResource(R.string.cert_import), stringResource(R.string.x185_c_import), io.github.karlagathon.signumpdf.ui.components.V2.Gold, false, Modifier.padding(top = 8.dp).testTag("cert_import185"), radio = false) { importP12.launch(arrayOf("application/x-pkcs12", "application/octet-stream", "*/*")) }
            }
            Spacer(Modifier.height(30.dp))
        }
    }

    if (confirmDiscard) SignumDialog(stringResource(R.string.profile_discard_title), { confirmDiscard = false }, stringResource(R.string.profile_save), {
        confirmDiscard = false; if (name.isNotBlank() && emailOk) saveProfile()
    }, extraLabel = stringResource(R.string.profile_discard), onExtra = { confirmDiscard = false; cancelEdit(); App.back() }, confirmEnabled = name.isNotBlank() && emailOk) {
        Text(stringResource(R.string.profile_discard_text), color = c.text)
    }
    if (smartHint) SignumDialog(stringResource(R.string.profile_sf_hint_title), { smartHint = false }, stringResource(R.string.t_my_data), {
        smartHint = false; App.go(Screen.MyData)
    }, dismissLabel = stringResource(R.string.skip), extraLabel = stringResource(R.string.dont_show_again), onExtra = {
        smartHint = false; Prefs.hideTip("profile_smart_fill")
    }) { Text(stringResource(R.string.profile_sf_hint_text), color = c.text) }
    if (confirmDelete) SignumDialog(stringResource(R.string.profile_delete), { confirmDelete = false }, stringResource(R.string.delete), {
        confirmDelete = false
        io.github.karlagathon.signumpdf.ui.lock.AppLock.confirmIfLocked {
            Prefs.deleteProfile(ctx); name = ""; email = ""; photo = null; App.toast(App.str(R.string.profile_deleted))
        }
    }) { Text(stringResource(R.string.profile_delete_text), color = c.text) }

    if (askBackup) PasswordTwice(stringResource(R.string.backup_create), stringResource(R.string.backup_pw_hint), { askBackup = false }) { pw ->
        askBackup = false
        App.launchBusy(App.str(R.string.backup_making), Diagnostics.Operation.BACKUP) {
            val b = withContext(Dispatchers.IO) { runCatching { Backup.create(ctx, pw.toCharArray()) }.getOrNull() }
            if (b == null) App.toast(App.str(R.string.err_generic))
            else { backupPw = b; saveBackup.launch("Signum-backup-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + ".signumbak") }
        }
    }
    restoreBytes?.let { data ->
        var pw by remember { mutableStateOf("") }
        var replace by remember { mutableStateOf(false) }
        SignumDialog(stringResource(R.string.backup_restore), { restoreBytes = null }, stringResource(R.string.backup_restore), {
            io.github.karlagathon.signumpdf.ui.lock.AppLock.confirmIfLocked { App.launchBusy(App.str(R.string.backup_restoring), Diagnostics.Operation.RESTORE) {
                val r = withContext(Dispatchers.IO) { runCatching { Backup.restore(ctx, data, pw.toCharArray(), replace) } }
                r.onSuccess { res -> restoreBytes = null; name = Prefs.profileName; email = Prefs.profileEmail; photo = Prefs.profilePhoto
                    App.toast(App.str(R.string.backup_restored, res.signatures, res.certificates, res.myData)) }
                    .onFailure { e -> App.info = App.str(if (e is Crypto.WrongPassword) R.string.backup_wrong_pw else R.string.backup_unsupported) + "\n" + App.str(R.string.backup_nothing_changed) }
            } }
        }, confirmEnabled = pw.isNotEmpty()) {
            Text(stringResource(R.string.backup_restore_hint), color = c.text2, style = MaterialTheme.typography.bodySmall)
            // beta.26 (1.4.7 Restore): add to what is here, or replace it
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                SButton(stringResource(R.string.bk_add), { replace = false }, Modifier.weight(1f).testTag("bk_mode_add"), selected = !replace)
                SButton(stringResource(R.string.bk_replace), { replace = true }, Modifier.weight(1f).testTag("bk_mode_replace"), selected = replace)
            }
            Text(stringResource(if (replace) R.string.bk_replace_sub else R.string.bk_add_sub), color = if (replace) c.error else c.text2,
                style = MaterialTheme.typography.bodySmall)
            STextField(pw, { pw = it }, stringResource(R.string.password), password = true)
        }
    }
    p12?.let { bytes ->
        var pw by remember { mutableStateOf("") }
        SignumDialog(stringResource(R.string.cert_import), { p12 = null }, stringResource(R.string.ok), {
            runCatching { CertStore.add(bytes, pw.toCharArray(), false) }.onSuccess { p12 = null; App.toast(App.str(R.string.cert_added, it.name)) }
                .onFailure { App.toast(App.str(R.string.err_password)) }
        }) { STextField(pw, { pw = it }, stringResource(R.string.password), password = true) }
    }
    if (makeCert) {
        var n by remember { mutableStateOf(name) }; var org by remember { mutableStateOf("") }
        SignumDialog(stringResource(R.string.cert_make), { makeCert = false }, stringResource(R.string.ok), {
            makeCert = false
            App.launchBusy(App.str(R.string.creating)) {
                val r = withContext(Dispatchers.IO) { runCatching {
                    val pw = java.util.UUID.randomUUID().toString().toCharArray()
                    CertStore.add(PdfSigner.createSelfSigned(n, email.ifBlank { null }, org.ifBlank { null }, pw), pw, true)
                } }
                r.onSuccess { App.toast(App.str(R.string.cert_added, it.name)) }.onFailure { App.toast(App.str(R.string.err_generic)) }
            }
        }, confirmEnabled = n.isNotBlank()) {
            Text(stringResource(R.string.cert_make_hint), color = c.text2, style = MaterialTheme.typography.bodySmall)
            STextField(n, { n = it }, stringResource(R.string.card_name))
            STextField(org, { org = it }, stringResource(R.string.card_company))
        }
    }
}

@Composable
fun PasswordTwice(title: String, hint: String, onCancel: () -> Unit, onOk: (String) -> Unit) {
    val c = LocalSignum.current
    var a by remember { mutableStateOf("") }; var b by remember { mutableStateOf("") }
    SignumDialog(title, onCancel, stringResource(R.string.ok), { onOk(a) }, confirmEnabled = a.length >= 6 && a == b) {
        Text(hint, color = c.text2, style = MaterialTheme.typography.bodySmall)
        STextField(a, { a = it }, stringResource(R.string.password), password = true)
        STextField(b, { b = it }, stringResource(R.string.password_repeat), Modifier.padding(top = 6.dp), password = true)
        if (b.isNotEmpty() && a != b) Text(stringResource(R.string.password_mismatch), color = c.error)
    }
}

/**
 * My personal data (1.2.2): fixed fields for Smart Fill plus free rows (also the rows of older versions, never
 * dropped). Encrypted on the phone with the Keystore key; behind the app lock when one is set. No cloud.
 */
@Composable
fun MyDataScreen() {
    val c = LocalSignum.current
    var unlocked by remember { mutableStateOf(!io.github.karlagathon.signumpdf.ui.lock.AppLock.enabled) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!unlocked) io.github.karlagathon.signumpdf.ui.lock.AppLock.confirmIfLocked { unlocked = true }
    }
    val values = remember { androidx.compose.runtime.mutableStateMapOf<io.github.karlagathon.signumpdf.data.PersonalField, String>().apply { putAll(MyData.fields()) } }
    val rows = remember { mutableStateListOf<Pair<String, String>>().apply { addAll(MyData.custom()) } }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    fun dirty() = values.toMap() != MyData.fields() || rows.toList() != MyData.custom()
    fun save() {
        runCatching { MyData.save(values.toMap(), rows.toList()) }
            .onSuccess { App.toast(App.str(R.string.saved)) }.onFailure { App.fail(it) }
    }
    androidx.activity.compose.BackHandler { if (unlocked && dirty()) confirmLeave = true else App.back() }
    ScreenColumn(Modifier.imePadding()) {
        SignumTopBar(stringResource(R.string.pd_title), onBack = { if (unlocked && dirty()) confirmLeave = true else App.back() })
        if (!unlocked) {
            Column(Modifier.fillMaxWidth().padding(Dims.margin), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Hint(stringResource(R.string.pd_locked))
                SButton(stringResource(R.string.unlock), { io.github.karlagathon.signumpdf.ui.lock.AppLock.confirmIfLocked { unlocked = true } }, outlined = false)
            }
            return@ScreenColumn
        }
        Column(Modifier.weight(1f)
            .verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).testTag("personal_data"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Hint(stringResource(R.string.pd_sub))
            if (MyData.unreadable) Hint(stringResource(R.string.pd_unreadable))
            if (!io.github.karlagathon.signumpdf.ui.lock.AppLock.enabled) Hint(stringResource(R.string.pd_lock_hint))
            DataGroups161(values, { Modifier.showAboveKeyboard() }) { f, v -> values[f] = v }
            Text(stringResource(R.string.pd_other), color = c.text2, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
            rows.forEachIndexed { i, (k, v) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    STextField(k, { rows[i] = it to v }, stringResource(R.string.md_label), Modifier.weight(0.4f).showAboveKeyboard())
                    STextField(v, { rows[i] = k to it }, stringResource(R.string.md_value), Modifier.weight(0.6f).showAboveKeyboard())
                    SButton("✕", { rows.removeAt(i) }, outlined = false)
                }
            }
            SButton(stringResource(R.string.md_add), { rows.add("" to "") }, Modifier.fillMaxWidth(), outlined = false)
            SButton(stringResource(R.string.pd_delete_all), { confirmDelete = true }, Modifier.fillMaxWidth().padding(vertical = 6.dp), outlined = false)
        }
        // always on the screen, also above the keyboard
        Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = Dims.margin, vertical = 10.dp)) { Save161(dirty(), "pd_save") { save() } }
    }
    if (confirmDelete) SignumDialog(stringResource(R.string.pd_delete_all), { confirmDelete = false }, stringResource(R.string.delete), {
        confirmDelete = false
        MyData.deleteAll(); values.putAll(MyData.fields()); rows.clear()
        App.toast(App.str(R.string.pd_deleted))
    }) { Hint(stringResource(R.string.pd_delete_confirm)) }
    if (confirmLeave) SignumDialog(stringResource(R.string.pd_unsaved), { confirmLeave = false }, stringResource(R.string.save), {
        confirmLeave = false; save(); App.back()
    }, extraLabel = stringResource(R.string.discard), onExtra = { confirmLeave = false; App.back() })
}

private fun Modifier.showAboveKeyboard() = composed {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val ime = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, ime) {
        if (focused && ime > 0) requester.bringIntoView()
    }
    bringIntoViewRequester(requester).onFocusChanged { focused = it.isFocused }
}

@Suppress("unused") private fun human(b: Long) = FileIO.human(b)
