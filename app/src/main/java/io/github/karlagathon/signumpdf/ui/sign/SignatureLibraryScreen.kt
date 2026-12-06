package io.github.karlagathon.signumpdf.ui.sign

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import io.github.karlagathon.signumpdf.MainActivity
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.sign.SavedSignature
import io.github.karlagathon.signumpdf.sign.SignatureVault
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.EmptyState
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.MenuEntry
import io.github.karlagathon.signumpdf.ui.components.Panel
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.SMenu
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.ScreenColumn
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Unlock state of the signature vault for this app run (re-locks after 5 minutes). */
object VaultGate {
    var unlockedAt = 0L
    val open get() = !Prefs.signatureLock || System.currentTimeMillis() - unlockedAt < 5 * 60_000

    fun authenticate(onOk: () -> Unit, onFail: () -> Unit, title: Int = R.string.unlock_signatures) {
        val act = App.activity as? FragmentActivity ?: return onFail()
        val auth = if (Build.VERSION.SDK_INT >= 30) BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        else BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(act).canAuthenticate(auth) != BiometricManager.BIOMETRIC_SUCCESS) {
            App.toast(App.str(R.string.no_screen_lock)); return onFail()
        }
        val prompt = BiometricPrompt(act, ContextCompat.getMainExecutor(act), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { unlockedAt = System.currentTimeMillis(); onOk() }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { onFail() }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder().setTitle(App.str(title)).setAllowedAuthenticators(auth).build()
        )
    }
}

@Composable
fun SignatureLibraryScreen(pickMode: Boolean, onPicked: (SavedSignature) -> Unit, onClose: () -> Unit = { App.back() }) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    var unlocked by remember { mutableStateOf(VaultGate.open) }
    var importBmp by remember { mutableStateOf<Pair<ByteArray, Bitmap>?>(null) }
    var drawing by remember { mutableStateOf(false) }
    // 1.2.4 item 01: five creation sources and editing of saved signatures
    var creating by remember { mutableStateOf<SigSource?>(null) }
    var editDraw by remember { mutableStateOf<String?>(null) }
    var editRaster by remember { mutableStateOf<SavedSignature?>(null) }
    var duplicateTarget by remember { mutableStateOf<SavedSignature?>(null) }
    var renameTarget by remember { mutableStateOf<SavedSignature?>(null) }
    var deleteTarget by remember { mutableStateOf<SavedSignature?>(null) }

    DisposableEffect(Prefs.signatureLock) {
        (App.activity as? MainActivity)?.setSecure(Prefs.signatureLock)
        onDispose { (App.activity as? MainActivity)?.setSecure(Prefs.appLock) }
    }
    LaunchedEffect(Unit) { if (!unlocked) VaultGate.authenticate({ unlocked = true }, { onClose() }) }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            val bytes = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            require(bytes.size < 30 shl 20)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)!!
            importBmp = bytes to bmp
        }.onFailure { App.toast(App.str(R.string.err_image)) }
    }

    if (unlocked) {
        when (creating) {
            SigSource.DRAW -> { DrawSignatureEditor(editDraw) { creating = null; editDraw = null }; return }
            SigSource.TYPE -> { TypeSignatureEditor { creating = null }; return }
            SigSource.SCAN, SigSource.EXTRACT -> { ExtractSignatureFlow(creating!!) { creating = null }; return }
            else -> Unit
        }
    }
    ScreenColumn {
        SignumTopBar(stringResource(R.string.my_signatures), onBack = onClose)
        if (!unlocked) { EmptyState(stringResource(R.string.signatures_locked)); return@ScreenColumn }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(Dims.margin).windowInsetsPadding(WindowInsets.navigationBars)) {
            Text(stringResource(R.string.sig_create_title), color = c.text, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SButton(stringResource(R.string.sig_src_draw), { editDraw = null; creating = SigSource.DRAW }, Modifier.weight(1f).testTag("sig_new_draw"), icon = Icons.Outlined.Draw)
                SButton(stringResource(R.string.sig_src_scan), { creating = SigSource.SCAN }, Modifier.weight(1f).testTag("sig_new_scan"), icon = Icons.Outlined.PhotoCamera)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SButton(stringResource(R.string.sig_src_extract), { creating = SigSource.EXTRACT }, Modifier.weight(1f).testTag("sig_new_extract"), icon = Icons.Outlined.Description)
                SButton(stringResource(R.string.sig_src_type), { creating = SigSource.TYPE }, Modifier.weight(1f).testTag("sig_new_type"), icon = Icons.Outlined.Keyboard)
            }
            Spacer(Modifier.height(8.dp))
            SButton(stringResource(R.string.sig_src_import), { pick.launch(arrayOf("image/png", "image/jpeg", "image/webp")) }, Modifier.fillMaxWidth().testTag("sig_new_import"), icon = Icons.Outlined.FileUpload)
            Hint(stringResource(R.string.signature_import_hint))
            Spacer(Modifier.height(10.dp))
            if (SignatureVault.items.isEmpty()) EmptyState(stringResource(R.string.no_signatures))
            SignatureVault.items.sortedByDescending { it.isDefault }.forEach { sig ->
                var menu by remember { mutableStateOf(false) }
                var bmp by remember(sig.id) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(sig.id) { bmp = withContext(Dispatchers.IO) { SignatureVault.loadBitmap(sig.id) } }
                Panel(Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { if (pickMode) onPicked(sig) else menu = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(150.dp).height(64.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFF2F2F2)), contentAlignment = Alignment.Center) {
                            bmp?.let { Image(it.asImageBitmap(), sig.name, Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit) }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(sig.name, color = c.text, style = MaterialTheme.typography.bodyLarge)
                            Text("${sig.w} × ${sig.h} px", color = c.muted, style = MaterialTheme.typography.bodySmall)
                            if (sig.isDefault) Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Star, null, tint = c.text2, modifier = Modifier.size(14.dp))
                                Text(" " + stringResource(R.string.default_label), color = c.text2, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Box {
                            SButton(stringResource(if (pickMode) R.string.use else R.string.more), { if (pickMode) onPicked(sig) else menu = true }, outlined = false)
                            SMenu(menu, { menu = false }, listOf(
                                MenuEntry(App.str(R.string.sig_edit)) {
                                    if (sig.kind == "draw" && SignatureVault.vector(sig.id) != null) { editDraw = sig.id; creating = SigSource.DRAW } else editRaster = sig
                                },
                                MenuEntry(App.str(R.string.duplicate)) { duplicateTarget = sig },
                                MenuEntry(App.str(R.string.rename)) { renameTarget = sig },
                                MenuEntry(App.str(R.string.set_default)) { SignatureVault.setDefault(sig.id) },
                                MenuEntry(App.str(R.string.delete)) { deleteTarget = sig },
                            ))
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Hint(stringResource(R.string.signature_legal_note))
        }
    }

    importBmp?.let { (bytes, bmp) -> ImportDialog(bytes, bmp) { importBmp = null } }
    editRaster?.let { s -> RasterEditDialog(s) { editRaster = null } }
    duplicateTarget?.let { s ->
        var n by remember(s) { mutableStateOf(App.str(R.string.sig_copy_name, s.name)) }
        SignumDialog(stringResource(R.string.duplicate), { duplicateTarget = null }, stringResource(R.string.ok), {
            SignatureVault.duplicate(s.id, n.trim().ifEmpty { s.name }); duplicateTarget = null
        }) { STextField(n, { n = it }, stringResource(R.string.name)) }
    }
    if (drawing) DrawPadDialog { drawing = false }
    renameTarget?.let { r ->
        var n by remember(r) { mutableStateOf(r.name) }
        SignumDialog(stringResource(R.string.rename), { renameTarget = null }, stringResource(R.string.ok), { SignatureVault.rename(r.id, n.trim().ifEmpty { r.name }); renameTarget = null }) {
            STextField(n, { n = it }, stringResource(R.string.name))
        }
    }
    deleteTarget?.let { r ->
        SignumDialog(stringResource(R.string.delete_signature), { deleteTarget = null }, stringResource(R.string.delete), { SignatureVault.delete(r.id); deleteTarget = null }) {
            Text(stringResource(R.string.delete_signature_text, r.name), color = c.text)
        }
    }
}

@Composable
private fun ImportDialog(bytes: ByteArray, bmp: Bitmap, close: () -> Unit) {
    val c = LocalSignum.current
    val transparent = bmp.hasAlpha() && run {
        // a PNG that really uses its alpha channel (corner pixel or any sampled pixel not opaque)
        val step = maxOf(1, bmp.width * bmp.height / 4000)
        var i = 0; var found = false
        while (i < bmp.width * bmp.height && !found) { if (android.graphics.Color.alpha(bmp.getPixel(i % bmp.width, i / bmp.width)) < 250) found = true; i += step }
        found
    }
    var name by remember { mutableStateOf(App.str(R.string.signature_default_name, SignatureVault.items.size + 1)) }
    var clean by remember { mutableStateOf(false) }
    var threshold by remember { mutableFloatStateOf(200f) }
    var cleaned by remember { mutableStateOf<Bitmap?>(null) }
    var thick by remember { mutableIntStateOf(0) }
    LaunchedEffect(clean, threshold, thick) {
        cleaned = if (clean || thick != 0) withContext(Dispatchers.Default) {
            val base = if (clean) SignatureVault.trim(SignatureVault.removeBackground(scaledForPreview(bmp, 1600), threshold.toInt())) else scaledForPreview(bmp, 1600)
            adjustThickness(base, thick)
        } else null
    }
    SignumDialog(stringResource(R.string.import_signature), close, stringResource(R.string.save), {
        runCatching {
            if ((clean || thick != 0) && cleaned != null) {
                val full = if (clean) SignatureVault.trim(SignatureVault.removeBackground(bmp, threshold.toInt())) else bmp
                SignatureVault.addBitmap(name.trim(), adjustThickness(full, thick), "import")
            } else SignatureVault.addPng(name.trim(), if (transparent) bytes else toPng(bmp), "import")
        }.onSuccess { App.toast(App.str(R.string.signature_saved)) }.onFailure { App.toast(App.str(R.string.err_image)) }
        close()
    }) {
        Box(Modifier.fillMaxWidth().heightIn(max = 180.dp).aspectRatio(bmp.width.toFloat() / bmp.height).clip(RoundedCornerShape(8.dp)).background(Color(0xFFE9E9E9))) {
            Image((cleaned ?: bmp).asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        Text(stringResource(if (transparent) R.string.png_transparent_ok else R.string.png_not_transparent), color = if (transparent) c.text2 else c.error, modifier = Modifier.padding(vertical = 6.dp))
        if (!transparent) {
            io.github.karlagathon.signumpdf.ui.components.SwitchRow(stringResource(R.string.remove_background), stringResource(R.string.remove_background_sub), clean) { clean = it }
            if (clean) {
                Text(stringResource(R.string.threshold, threshold.toInt()), color = c.text2)
                Slider(threshold, { threshold = it }, valueRange = 120f..250f, colors = io.github.karlagathon.signumpdf.ui.workspace.sliderColors())
            }
        }
        if (transparent || clean) {
            // raster pictures: thickness is a bounded pixel adjustment (±2 px), not vector editing
            Text(stringResource(R.string.sig_thickness, thick), color = c.text2)
            Slider(thick.toFloat(), { thick = it.toInt() }, valueRange = -2f..2f, steps = 3, colors = io.github.karlagathon.signumpdf.ui.workspace.sliderColors())
            Hint(stringResource(R.string.sig_raster_note))
        }
        STextField(name, { name = it }, stringResource(R.string.name))
    }
}

/** bounded raster thickening / thinning of a transparent picture's alpha (colour kept) */
internal fun adjustThickness(src: Bitmap, steps: Int): Bitmap {
    if (steps == 0) return src
    val w = src.width; val h = src.height
    val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
    val a = FloatArray(w * h) { (px[it] ushr 24) / 255f }
    io.github.karlagathon.signumpdf.sign.SigExtract.morph(a, w, h, steps.coerceIn(-2, 2))
    // colour of new edge pixels: the nearest original ink colour in the 3×3 neighbourhood
    val out = IntArray(w * h)
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x
        var rgb = px[i] and 0xFFFFFF
        if ((px[i] ushr 24) < 40) {
            loop@ for (dy in -2..2) for (dx in -2..2) {
                val xx = x + dx; val yy = y + dy
                if (xx in 0 until w && yy in 0 until h && (px[yy * w + xx] ushr 24) >= 128) { rgb = px[yy * w + xx] and 0xFFFFFF; break@loop }
            }
        }
        out[i] = ((a[i] * 255f).toInt().coerceIn(0, 255) shl 24) or rgb
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

/** 1.2.4: edit a saved raster signature – bounded thickness, opacity, optional recolour; preview on three backgrounds */
@Composable
private fun RasterEditDialog(sig: SavedSignature, close: () -> Unit) {
    val c = LocalSignum.current
    var src by remember { mutableStateOf<Bitmap?>(null) }
    var thick by remember { mutableIntStateOf(0) }
    var opacity by remember { mutableFloatStateOf(1f) }
    var recolor by remember { mutableStateOf<Int?>(null) }
    var out by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(sig.id) { src = withContext(Dispatchers.IO) { SignatureVault.loadBitmap(sig.id) } }
    LaunchedEffect(src, thick, opacity, recolor) {
        val s = src ?: return@LaunchedEffect
        out = withContext(Dispatchers.Default) {
            val t = adjustThickness(s, thick)
            val w = t.width; val h = t.height
            val px = IntArray(w * h); t.getPixels(px, 0, w, 0, 0, w, h)
            for (i in px.indices) {
                val a = ((px[i] ushr 24) * opacity).toInt().coerceIn(0, 255)
                px[i] = (a shl 24) or ((recolor ?: px[i]) and 0xFFFFFF)
            }
            Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
        }
    }
    SignumDialog(stringResource(R.string.sig_edit), close, stringResource(R.string.save), {
        out?.let { b -> runCatching { SignatureVault.replace(sig.id, b) }.onSuccess { App.toast(App.str(R.string.signature_saved)) } }
        close()
    }, confirmEnabled = out != null) {
        PreviewBackgrounds(out, original = src)
        Text(stringResource(R.string.sig_thickness, thick), color = c.text2)
        Slider(thick.toFloat(), { thick = it.toInt() }, valueRange = -2f..2f, steps = 3, colors = io.github.karlagathon.signumpdf.ui.workspace.sliderColors())
        Text(stringResource(R.string.opacity) + " " + (opacity * 100).toInt() + " %", color = c.text2)
        Slider(opacity, { opacity = it }, valueRange = 0.3f..1f, colors = io.github.karlagathon.signumpdf.ui.workspace.sliderColors())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SButton(stringResource(R.string.sig_original_colour), { recolor = null }, selected = recolor == null)
            INKS.take(3).forEach { ink -> Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).clickable { recolor = ink }.background(Color(ink))) }
        }
        Hint(stringResource(R.string.sig_raster_note))
    }
}

private fun scaledForPreview(b: Bitmap, max: Int): Bitmap {
    val s = minOf(1f, max.toFloat() / maxOf(b.width, b.height))
    return if (s >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * s).toInt(), (b.height * s).toInt(), true)
}

private fun toPng(b: Bitmap): ByteArray = java.io.ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

@Composable
private fun DrawPadDialog(close: () -> Unit) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    val current = remember { mutableStateListOf<Offset>() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var name by remember { mutableStateOf(App.str(R.string.signature_default_name, SignatureVault.items.size + 1)) }
    val c = LocalSignum.current
    SignumDialog(stringResource(R.string.draw_signature), close, stringResource(R.string.save), {
        if (strokes.isNotEmpty() && size.width > 0) {
            // render at 3x for a crisp transparent PNG
            val k = 3f
            val bmp = Bitmap.createBitmap((size.width * k).toInt(), (size.height * k).toInt(), Bitmap.Config.ARGB_8888)
            val cv = android.graphics.Canvas(bmp)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0D1B4C.toInt(); style = android.graphics.Paint.Style.STROKE; strokeWidth = 3.2f * k
                strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND
            }
            strokes.forEach { s ->
                val path = android.graphics.Path()
                s.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x * k, o.y * k) else path.lineTo(o.x * k, o.y * k) }
                cv.drawPath(path, p)
            }
            SignatureVault.addBitmap(name.trim(), SignatureVault.trim(bmp))
            App.toast(App.str(R.string.signature_saved))
        }
        close()
    }, extraLabel = stringResource(R.string.clear), onExtra = { strokes.clear() }, confirmEnabled = strokes.isNotEmpty()) {
        Box(
            Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).border(1.dp, c.accent, RoundedCornerShape(10.dp))
                .onSizeChanged { size = it }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { current.clear(); current.add(it) },
                        onDrag = { ch, _ -> ch.consume(); current.add(ch.position) },
                        onDragEnd = { strokes.add(current.toList()); current.clear() },
                    )
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                (strokes + listOf(current.toList())).forEach { s ->
                    if (s.size > 1) {
                        val path = Path(); path.moveTo(s[0].x, s[0].y); s.drop(1).forEach { path.lineTo(it.x, it.y) }
                        drawPath(path, Color(0xFF0D1B4C), style = Stroke(3.2f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
        Hint(stringResource(R.string.draw_hint))
        STextField(name, { name = it }, stringResource(R.string.name))
    }
}
