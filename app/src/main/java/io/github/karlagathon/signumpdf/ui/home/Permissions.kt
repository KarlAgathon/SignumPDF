package io.github.karlagathon.signumpdf.ui.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

object Perms {
    fun camera(ctx: Context) = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    fun photos(ctx: Context) = ContextCompat.checkSelfPermission(ctx,
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    fun allGranted(ctx: Context) = FileIO.allFiles() && camera(ctx) && photos(ctx)

    fun allFilesIntent(ctx: Context): Intent =
        if (Build.VERSION.SDK_INT >= 30) runCatching {
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + ctx.packageName))
        }.getOrDefault(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))
}

/** One place that asks for everything Signum needs, explains why, and shows what is already allowed. */
@Composable
fun PermissionsDialog(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val c = LocalSignum.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    val runtime = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    @Suppress("UNUSED_EXPRESSION") tick
    SignumDialog(stringResource(R.string.perm_title), onDone, stringResource(R.string.done), onDone, dismissLabel = null) {
        Text(stringResource(R.string.perm_intro), color = c.text2, style = MaterialTheme.typography.bodyMedium)
        PermRow(stringResource(R.string.perm_files), stringResource(R.string.perm_files_sub), FileIO.allFiles()) {
            runCatching { ctx.startActivity(Perms.allFilesIntent(ctx)) }
        }
        PermRow(stringResource(R.string.perm_camera), stringResource(R.string.perm_camera_sub), Perms.camera(ctx)) {
            runtime.launch(arrayOf(Manifest.permission.CAMERA))
        }
        PermRow(stringResource(R.string.perm_photos), stringResource(R.string.perm_photos_sub), Perms.photos(ctx)) {
            runtime.launch(arrayOf(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE))
        }
        if (!Perms.allGranted(ctx)) SButton(stringResource(R.string.perm_allow_all), {
            runtime.launch(arrayOf(Manifest.permission.CAMERA, if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE))
            if (!FileIO.allFiles()) runCatching { ctx.startActivity(Perms.allFilesIntent(ctx)) }
        }, Modifier.fillMaxWidth().padding(top = 8.dp))
    }
}

@Composable
private fun PermRow(title: String, sub: String, granted: Boolean, ask: () -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, style = MaterialTheme.typography.bodyLarge)
            Text(sub, color = c.text2, style = MaterialTheme.typography.bodySmall)
        }
        if (granted) Text("✓ " + stringResource(R.string.perm_ok), color = c.accent, style = MaterialTheme.typography.labelLarge)
        else SButton(stringResource(R.string.perm_allow), ask, outlined = true)
    }
}
