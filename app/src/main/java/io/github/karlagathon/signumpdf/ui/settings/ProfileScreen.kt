package io.github.karlagathon.signumpdf.ui.settings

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
fun ProfileScreen() {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(Prefs.profileName) }
    var email by remember { mutableStateOf(Prefs.profileEmail) }
    var photo by remember { mutableStateOf(Prefs.profilePhoto) }
    val bmp = remember(photo) { photo?.let { runCatching { android.graphics.BitmapFactory.decodeFile(it) }.getOrNull() } }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        u ?: return@rememberLauncherForActivityResult
        runCatching {
            val src = ctx.contentResolver.openInputStream(u)!!.use { android.graphics.BitmapFactory.decodeStream(it) }
            val s = 400f / maxOf(src.width, src.height)
            val small = Bitmap.createScaledBitmap(src, (src.width * s).toInt().coerceAtLeast(1), (src.height * s).toInt().coerceAtLeast(1), true)
            val f = File(ctx.filesDir, "profile.jpg"); f.outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            photo = f.absolutePath; Prefs.putProfile(name, email, photo)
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
        SignumTopBar(stringResource(R.string.profile), onBack = { Prefs.putProfile(name, email, photo); App.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.align(Alignment.CenterHorizontally).size(110.dp).clip(CircleShape).border(2.dp, c.accent, CircleShape).clickable { pickPhoto.launch("image/*") },
                contentAlignment = Alignment.Center) {
                if (bmp != null) Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text(stringResource(R.string.profile_photo), color = c.muted, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(12.dp))
            STextField(name, { name = it; Prefs.putProfile(it, email, photo) }, stringResource(R.string.card_name))
            STextField(email, { email = it; Prefs.putProfile(name, it, photo) }, stringResource(R.string.card_email), Modifier.padding(top = 6.dp))
            Hint(stringResource(R.string.profile_hint))

            SectionTitle(stringResource(R.string.t_my_data))
            SButton(stringResource(R.string.t_my_data) + " (${MyData.items.size})", { App.go(Screen.MyData) }, Modifier.fillMaxWidth())

            SectionTitle(stringResource(R.string.backup))
            Hint(stringResource(R.string.backup_hint))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SButton(stringResource(R.string.backup_create), { askBackup = true }, Modifier.weight(1f))
                SButton(stringResource(R.string.backup_restore), { openBackup.launch(arrayOf("*/*")) }, Modifier.weight(1f), outlined = false)
            }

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
            Spacer(Modifier.height(30.dp))
        }
    }

    if (askBackup) PasswordTwice(stringResource(R.string.backup_create), stringResource(R.string.backup_pw_hint), { askBackup = false }) { pw ->
        askBackup = false
        App.launchBusy(App.str(R.string.backup_making)) {
            val b = withContext(Dispatchers.IO) { runCatching { Backup.create(ctx, pw.toCharArray()) }.getOrNull() }
            if (b == null) App.toast(App.str(R.string.err_generic))
            else { backupPw = b; saveBackup.launch("Signum-backup-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + ".signumbak") }
        }
    }
    restoreBytes?.let { data ->
        var pw by remember { mutableStateOf("") }
        SignumDialog(stringResource(R.string.backup_restore), { restoreBytes = null }, stringResource(R.string.backup_restore), {
            App.launchBusy(App.str(R.string.backup_restoring)) {
                val r = withContext(Dispatchers.IO) { runCatching { Backup.restore(ctx, data, pw.toCharArray()) } }
                r.onSuccess { res -> restoreBytes = null; name = Prefs.profileName; email = Prefs.profileEmail; photo = Prefs.profilePhoto
                    App.toast(App.str(R.string.backup_restored, res.signatures, res.certificates, res.myData)) }
                    .onFailure { e -> App.toast(App.str(if (e is Crypto.WrongPassword) R.string.err_password else R.string.err_damaged)) }
            }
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
