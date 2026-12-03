package io.github.karlagathon.signumpdf.ui.settings

import io.github.karlagathon.signumpdf.diagnostics.Diagnostics
import androidx.compose.ui.platform.testTag
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
    }
    androidx.activity.compose.BackHandler(enabled = dirty) { confirmDiscard = true }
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
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { u ->
        val b = backupPw; backupPw = null
        if (u != null && b != null) runCatching { ctx.contentResolver.openOutputStream(u)!!.use { it.write(b) } }
            .onSuccess { App.toast(App.str(R.string.backup_saved)) }.onFailure { App.toast(App.str(R.string.err_io)) }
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
        SignumTopBar(stringResource(section ?: R.string.profile), onBack = { if (dirty) confirmDiscard = true else App.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Spacer(Modifier.height(16.dp))
            if (section == null || section == R.string.profile) {
            if (!editing && !Prefs.profileExists) {
                // no profile yet: one clear way to create it
                Text(stringResource(R.string.profile_none), color = c.text, style = MaterialTheme.typography.titleMedium)
                Hint(stringResource(R.string.profile_local_hint))
                SButton("+  " + stringResource(R.string.profile_create), { startEdit() }, Modifier.fillMaxWidth().padding(top = 8.dp).testTag("profile_create"), outlined = false)
            } else {
                Box(Modifier.align(Alignment.CenterHorizontally).size(110.dp).clip(CircleShape).border(2.dp, c.accent, CircleShape)
                    .then(if (editing) Modifier.clickable { pickPhoto.launch("image/*") } else Modifier),
                    contentAlignment = Alignment.Center) {
                    if (bmp != null) Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Text(if (editing) stringResource(R.string.profile_photo) else io.github.karlagathon.signumpdf.ui.workspace.Stamps.initials(Prefs.profileName).ifEmpty { "?" }, color = c.muted, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.height(12.dp))
                if (editing) {
                    if (photo != null) SButton(stringResource(R.string.profile_photo_remove), { photo = null }, Modifier.align(Alignment.CenterHorizontally), outlined = false)
                    STextField(name, { name = it }, stringResource(R.string.card_name) + " *", Modifier.testTag("profile_name"))
                    STextField(email, { email = it }, stringResource(R.string.card_email), Modifier.padding(top = 6.dp).testTag("profile_email"))
                    if (!emailOk) Text(stringResource(R.string.profile_email_invalid), color = c.error, style = MaterialTheme.typography.bodySmall)
                    Hint(stringResource(R.string.profile_local_hint))
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SButton(stringResource(R.string.cancel), { cancelEdit() }, Modifier.weight(1f))
                        SButton(stringResource(if (Prefs.profileExists) R.string.profile_save else R.string.profile_create), { saveProfile() }, Modifier.weight(1f).testTag("profile_save"),
                            enabled = name.isNotBlank() && emailOk, outlined = false)
                    }
                } else {
                    Text(Prefs.profileName.ifBlank { "—" }, color = c.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
                    if (Prefs.profileEmail.isNotBlank()) Text(Prefs.profileEmail, color = c.text2, modifier = Modifier.align(Alignment.CenterHorizontally))
                    Text(stringResource(R.string.profile_local_badge), color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp))
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SButton(stringResource(R.string.profile_edit), { startEdit() }, Modifier.weight(1f))
                        SButton(stringResource(R.string.profile_delete), { confirmDelete = true }, Modifier.weight(1f), outlined = false)
                    }
                }
            }

            SectionTitle(stringResource(R.string.t_my_data))
            SButton(stringResource(R.string.t_my_data) + " (${MyData.items.size})", { App.go(Screen.MyData) }, Modifier.fillMaxWidth())

            }
            if (section == null || section == R.string.backup) {
            SectionTitle(stringResource(R.string.backup))
            Hint(stringResource(R.string.backup_hint))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SButton(stringResource(R.string.backup_create), { askBackup = true }, Modifier.weight(1f))
                SButton(stringResource(R.string.backup_restore), { openBackup.launch(arrayOf("*/*")) }, Modifier.weight(1f), outlined = false)
            }

            }
            if (section == null || section == R.string.certs) {
            SectionTitle(stringResource(R.string.certs))
            Hint(stringResource(R.string.certs_hint))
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                SButton(stringResource(R.string.cert_import), { importP12.launch(arrayOf("application/x-pkcs12", "application/octet-stream", "*/*")) }, Modifier.weight(1f))
                SButton(stringResource(R.string.cert_make), { makeCert = true }, Modifier.weight(1f), outlined = false)
            }
            }
            Spacer(Modifier.height(30.dp))
        }
    }

    if (confirmDiscard) SignumDialog(stringResource(R.string.profile_discard_title), { confirmDiscard = false }, stringResource(R.string.profile_save), {
        confirmDiscard = false; if (name.isNotBlank() && emailOk) saveProfile()
    }, extraLabel = stringResource(R.string.profile_discard), onExtra = { confirmDiscard = false; cancelEdit(); App.back() }, confirmEnabled = name.isNotBlank() && emailOk) {
        Text(stringResource(R.string.profile_discard_text), color = c.text)
    }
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
        SignumDialog(stringResource(R.string.backup_restore), { restoreBytes = null }, stringResource(R.string.backup_restore), {
            io.github.karlagathon.signumpdf.ui.lock.AppLock.confirmIfLocked { App.launchBusy(App.str(R.string.backup_restoring), Diagnostics.Operation.RESTORE) {
                val r = withContext(Dispatchers.IO) { runCatching { Backup.restore(ctx, data, pw.toCharArray()) } }
                r.onSuccess { res -> restoreBytes = null; name = Prefs.profileName; email = Prefs.profileEmail; photo = Prefs.profilePhoto
                    App.toast(App.str(R.string.backup_restored, res.signatures, res.certificates, res.myData)) }
                    .onFailure { e -> App.info = App.str(if (e is Crypto.WrongPassword) R.string.backup_wrong_pw else R.string.backup_unsupported) + "\n" + App.str(R.string.backup_nothing_changed) }
            } }
        }, confirmEnabled = pw.isNotEmpty()) {
            Text(stringResource(R.string.backup_restore_hint), color = c.text2, style = MaterialTheme.typography.bodySmall)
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

/** My data: label / value pairs for one-tap form filling. */
@Composable
fun MyDataScreen() {
    val c = LocalSignum.current
    val defaults = listOf(R.string.md_name, R.string.md_street, R.string.md_city, R.string.md_phone, R.string.md_email, R.string.md_car, R.string.md_staff_no, R.string.md_birth)
    val rows = remember {
        mutableStateListOf<Pair<String, String>>().apply {
            addAll(MyData.items.ifEmpty { defaults.map { App.str(it) to "" } })
        }
    }
    ScreenColumn {
        SignumTopBar(stringResource(R.string.t_my_data), onBack = { MyData.put(rows.toList()); App.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Hint(stringResource(R.string.md_hint))
            rows.forEachIndexed { i, (k, v) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    STextField(k, { rows[i] = it to v }, stringResource(R.string.md_label), Modifier.weight(0.4f))
                    STextField(v, { rows[i] = k to it }, stringResource(R.string.md_value), Modifier.weight(0.6f))
                    SButton("✕", { rows.removeAt(i) }, outlined = false)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 10.dp)) {
                SButton(stringResource(R.string.md_add), { rows.add("" to "") }, Modifier.weight(1f), outlined = false)
                SButton(stringResource(R.string.save), { MyData.put(rows.toList()); App.toast(App.str(R.string.saved)) }, Modifier.weight(1f))
            }
            @Suppress("UNUSED_EXPRESSION") c
        }
    }
}

@Suppress("unused") private fun human(b: Long) = FileIO.human(b)
