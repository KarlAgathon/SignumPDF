package io.github.karlagathon.signumpdf.ui.v159

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.scan.Qr159
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.BarItem157
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.theme.Champagne

/** reads a QR code from a grey picture, on the phone; null = none in it */
internal object QrRead159 {
    private val hints = mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE))
    fun grey(bytes: ByteArray, stride: Int, w: Int, h: Int): String? = read(PlanarYUVLuminanceSource(bytes, stride, h, 0, 0, w, h, false))
    // a light code on a dark ground is read as well
    private fun read(s: LuminanceSource): String? = one(s) ?: one(s.invert())
    private fun one(s: LuminanceSource): String? = runCatching { QRCodeReader().decode(BinaryBitmap(HybridBinarizer(s)), hints).text }.getOrNull()?.takeIf(String::isNotBlank)
    fun frame(p: ImageProxy): String? {
        val y = p.planes[0]; val b = y.buffer; b.rewind(); val bytes = ByteArray(b.remaining()); b.get(bytes)
        // the last line may be shorter than a whole one
        val full = if (bytes.size >= y.rowStride * p.height) bytes else bytes.copyOf(y.rowStride * p.height)
        return grey(full, y.rowStride, p.width, p.height)
    }
    fun picture(ctx: android.content.Context, uri: android.net.Uri): String? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1; while (maxOf(o.outWidth, o.outHeight) / s > 2000) s *= 2
        val b = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) } ?: return null
        val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height); val w = b.width; val h = b.height; b.recycle()
        grey(ByteArray(px.size) { i -> val p = px[i]; ((((p shr 16) and 255) * 299 + ((p shr 8) and 255) * 587 + (p and 255) * 114) / 1000).toByte() }, w, w, h)
    }.getOrNull()
}

/**
 * 1.6.2 (owner's video 24.12.2026: "bug sa qr kodom, ne može se izaći"): a code whose card was closed is still before the camera and was
 * read again at once, so nobody could leave. A closed code stays closed until it has been out of sight for a while. Pure (tested).
 */
internal class Closed162(private val away: Long = 2500) {
    private var text: String? = null
    private var seen = 0L
    fun close(t: String?, now: Long) { text = t; seen = now }
    /** may this code be shown? */
    fun shows(t: String, now: Long): Boolean {
        if (t != text) { text = null; return true }
        val back = now - seen > away; seen = now
        if (back) text = null
        return back
    }
}

/**
 * 1.5.9 (owner 23.12.2026, mockup "QR kod"): the camera reads the code and shows what it says. Nothing is opened, paid or joined
 * by itself — that needs a touch, and then the phone's own app does it.
 */
@Composable
internal fun QrScreen159(first: Qr159? = null, onClose: () -> Unit) {
    val ctx = LocalContext.current; val low = fit157().lying
    var found by remember { mutableStateOf(first) }
    var light by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }
    val scope = rememberCoroutineScope()
    val none = stringResource(R.string.d159_qr_none)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) scope.launch { val t = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { QrRead159.picture(ctx, u) }; if (t == null) App.toast(none) else { said = t; found = Qr159.of(t) } } }
    val closed = remember { Closed162() }; var said by remember { mutableStateOf<String?>(null) }
    fun shut() { closed.close(said, android.os.SystemClock.elapsedRealtime()); found = null }
    // Back closes the card first and then leaves; the X at the top always leaves
    BackHandler { if (found != null) shut() else onClose() }
    io.github.karlagathon.signumpdf.ui.components.LowBars158()

    val view: @Composable (Modifier) -> Unit = { m ->
        Box(m.background(Color.Black).clipToBounds()) {
            if (granted) Eye159(found == null, { camera = it }) { if (found == null && closed.shows(it, android.os.SystemClock.elapsedRealtime())) { said = it; found = Qr159.of(it) } }
            if (found == null) Frame159(Modifier.align(Alignment.Center))
            Row(Modifier.align(Alignment.TopStart).fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Key159(Icons.Outlined.Close, stringResource(R.string.close), "qr159_close") { onClose() }
                Box(Modifier.weight(1f).padding(horizontal = 6.dp)) { Text(stringResource(R.string.d159_qr), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xB3101012)).padding(horizontal = 14.dp, vertical = 9.dp)) }
                if (camera?.cameraInfo?.hasFlashUnit() == true) Key159(if (light) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff, stringResource(if (light) R.string.d158_flash_on else R.string.d158_flash_off), "qr159_light") {
                    light = !light; camera?.cameraControl?.enableTorch(light) }
                Key159(Icons.Outlined.PhotoLibrary, stringResource(R.string.gallery), "qr159_gallery") { pick.launch("image/*") }
            }
            if (found == null) Plate159(Icons.Outlined.QrCodeScanner, if (granted) stringResource(R.string.d159_qr_aim) else stringResource(R.string.sig_camera_denied), if (granted) stringResource(R.string.d159_qr_calm) else null, "qr159_hint",
                Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(18.dp).widthIn(max = 420.dp), onClick = if (granted) null else ({ ask.launch(Manifest.permission.CAMERA) }))
        }
    }
    val f = found
    if (low) Row(Modifier.fillMaxSize().background(Color(0xFF0A0A0B)).testTag("qr159")) {
        view(Modifier.weight(if (f == null) 1f else .46f).fillMaxHeight())
        if (f != null) Column(Modifier.weight(.54f).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical)).padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { Said159(f) }
            Bar159(actions159(f), BarItem157("close", Icons.Outlined.Close, stringResource(R.string.close)) { shut() }, "qr159_bar", Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    } else Box(Modifier.fillMaxSize().background(Color.Black).testTag("qr159")) {
        view(Modifier.matchParentSize())
        if (f != null) BoxWithConstraints(Modifier.matchParentSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp, vertical = 14.dp), contentAlignment = Alignment.BottomCenter) {
            val most = maxHeight * .6f
            Bar159(actions159(f), BarItem157("close", Icons.Outlined.Close, stringResource(R.string.close)) { shut() }, "qr159_bar", Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                head = { Column(Modifier.heightIn(max = most).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp)) { Said159(f) } })
        }
    }
}

/** what a code says, in words; every line of a payment or a WiFi can be copied by itself */
@Composable
private fun Said159(f: Qr159) {
    val icon = when (f) { is Qr159.Web -> Icons.Outlined.Language; is Qr159.Pay -> Icons.Outlined.Payments; is Qr159.Wifi -> Icons.Outlined.Wifi; is Qr159.Mail -> Icons.Outlined.Mail
        is Qr159.Phone -> Icons.Outlined.Call; is Qr159.Contact -> Icons.Outlined.Person; is Qr159.Words -> Icons.Outlined.Notes }
    val name = stringResource(when (f) { is Qr159.Web -> R.string.d159_web; is Qr159.Pay -> R.string.d159_pay; is Qr159.Wifi -> R.string.d159_wifi; is Qr159.Mail -> R.string.d159_mail
        is Qr159.Phone -> R.string.d159_phone; is Qr159.Contact -> R.string.d159_person; is Qr159.Words -> R.string.d159_text })
    val rows: List<Pair<String, String>> = when (f) {
        is Qr159.Pay -> listOfNotNull(stringResource(R.string.d159_pay_to) to f.name, stringResource(R.string.d159_iban) to f.iban, f.amount?.let { stringResource(R.string.d159_pay_sum) to it }, f.purpose?.let { stringResource(R.string.d159_pay_why) to it })
        is Qr159.Wifi -> listOfNotNull(stringResource(R.string.d159_wifi_name) to f.name, f.key?.let { stringResource(R.string.password) to it })
        else -> emptyList()
    }
    Column(Modifier.fillMaxWidth().testTag("qr159_said")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Seal159(icon)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                if (rows.isNotEmpty()) Text(name, color = Color.White, fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold)
                else {
                    Text(name, color = Color(0xFFC9C5BC), fontSize = 14.sp)
                    when (f) {
                        // where it really leads stands out
                        is Qr159.Web -> Text(buildAnnotatedString { withStyle(SpanStyle(color = Champagne.Soft, fontWeight = FontWeight.Bold)) { append(f.host) }; append(f.rest) }, color = Color.White, fontSize = 18.sp, lineHeight = 23.sp,
                            maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("qr159_value"))
                        is Qr159.Contact -> { Text(f.name, color = Color.White, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("qr159_value")); f.lines.forEach { Text(it, color = Color(0xFFDEDACF), fontSize = 16.sp, lineHeight = 21.sp) } }
                        else -> Text(when (f) { is Qr159.Mail -> f.address; is Qr159.Phone -> f.number; else -> f.raw }, color = Color.White, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("qr159_value"))
                    }
                }
            }
        }
        val copy = stringResource(R.string.sel_copy_short)
        rows.forEachIndexed { i, (a, b) ->
            Row(Modifier.fillMaxWidth().padding(top = if (i == 0) 8.dp else 0.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { Go159.copy(b) }.padding(vertical = 7.dp, horizontal = 2.dp).testTag("qr159_row_$i"), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(a, color = Color(0xFFAAA69D), fontSize = 14.sp); Text(b, color = Color.White, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold) }
                Icon(Icons.Outlined.ContentCopy, copy, tint = Champagne.Soft, modifier = Modifier.padding(start = 8.dp).size(24.dp))
            }
            if (i < rows.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF26262A)))
        }
        if (f is Qr159.Pay) Text(stringResource(R.string.d159_pay_note), color = Color(0xFFC9C5BC), fontSize = 14.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun actions159(f: Qr159): List<BarItem157> {
    val all = when (f) { is Qr159.Web -> f.url; is Qr159.Mail -> f.address; is Qr159.Phone -> f.number; is Qr159.Contact -> (listOf(f.name) + f.lines).joinToString("\n")
        is Qr159.Pay -> listOfNotNull(f.name, f.iban, f.amount, f.purpose).joinToString("\n"); is Qr159.Wifi -> listOfNotNull(f.name, f.key).joinToString("\n"); is Qr159.Words -> f.raw }
    val copy = BarItem157("copy", Icons.Outlined.ContentCopy, stringResource(R.string.sel_copy_short), f is Qr159.Words) { Go159.copy(all) }
    val share = BarItem157("share", Icons.Outlined.Share, stringResource(R.string.share)) { Go159.share(all) }
    return when (f) {
        is Qr159.Web -> listOf(BarItem157("open", Icons.Outlined.OpenInNew, stringResource(R.string.open), true) { Go159.web(f.url) }, copy, share)
        is Qr159.Mail -> listOf(BarItem157("mail", Icons.Outlined.Mail, stringResource(R.string.d159_write), true) { Go159.mail(f.address) }, copy, share)
        is Qr159.Phone -> listOf(BarItem157("call", Icons.Outlined.Call, stringResource(R.string.d159_call), true) { Go159.dial(f.number) }, BarItem157("sms", Icons.Outlined.Sms, stringResource(R.string.d159_message)) { Go159.sms(f.number) }, copy)
        is Qr159.Contact -> listOf(BarItem157("contact", Icons.Outlined.PersonAdd, stringResource(R.string.d159_contact), true) { Go159.contact(f.name, f.lines.firstOrNull { l -> '@' !in l && l.count(Char::isDigit) >= 5 }, f.lines.firstOrNull { '@' in it }) }, copy, share)
        is Qr159.Wifi -> listOf(BarItem157("wifi", Icons.Outlined.Wifi, stringResource(R.string.d159_wifi_open), true) { runCatching { App.activity!!.startActivity(Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)) }.onFailure { App.toast(App.str(R.string.d159_no_app)) } }, copy, share)
        is Qr159.Pay, is Qr159.Words -> listOf(copy, share)
    }
}

@Composable
private fun Key159(icon: ImageVector, label: String, tag: String, run: () -> Unit) = Box(Modifier.padding(2.dp).size(48.dp).clip(CircleShape).background(Color(0xB3101012)).clickable(role = Role.Button, onClick = run)
    .semantics { contentDescription = label }.testTag(tag), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp)) }

/** four gold corners: here the code should be */
@Composable
private fun Frame159(modifier: Modifier) = androidx.compose.foundation.Canvas(modifier.size(210.dp)) {
    val s = size.width; val l = s * .24f; val r = 22.dp.toPx(); val st = androidx.compose.ui.graphics.drawscope.Stroke(5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
    for (k in 0..3) rotate(90f * k) { drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(0f, l); lineTo(0f, r); quadraticTo(0f, 0f, r, 0f); lineTo(l, 0f) }, Champagne.Soft, style = st) }
}

/** the camera; every picture is only looked at for a code and thrown away */
@Composable
private fun Eye159(looking: Boolean, onCamera: (Camera) -> Unit, onText: (String) -> Unit) {
    val owner = LocalLifecycleOwner.current
    val now by rememberUpdatedState(looking); val say by rememberUpdatedState(onText)
    val alive = remember { java.util.concurrent.atomic.AtomicBoolean(true) }
    val worker = remember { java.util.concurrent.Executors.newSingleThreadExecutor() }
    val used = remember { arrayOfNulls<Pair<ProcessCameraProvider, List<androidx.camera.core.UseCase>>>(1) }
    DisposableEffect(Unit) { onDispose { alive.set(false); used[0]?.let { (p, u) -> runCatching { p.unbind(*u.toTypedArray()) } }; worker.shutdown() } }
    AndroidView(factory = { c ->
        PreviewView(c).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER; implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            val main = ContextCompat.getMainExecutor(c); val future = ProcessCameraProvider.getInstance(c)
            future.addListener({ runCatching {
                if (!alive.get()) return@runCatching
                val p = future.get(); val show = Preview.Builder().build().also { it.surfaceProvider = surfaceProvider }
                @Suppress("DEPRECATION")
                val look = ImageAnalysis.Builder().setTargetResolution(android.util.Size(1280, 960)).setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                look.setAnalyzer(worker) { img -> val t = try { if (now && alive.get()) QrRead159.frame(img) else null } catch (e: Exception) { null } finally { img.close() }
                    if (t != null) main.execute { if (alive.get()) say(t) } }
                onCamera(p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, show, look)); used[0] = p to listOf(show, look)
            }.onFailure { io.github.karlagathon.signumpdf.diagnostics.Diagnostics.mark("QR_CAMERA_FAILED") } }, main)
        }
    }, modifier = Modifier.fillMaxSize().semantics { contentDescription = "" })
}
