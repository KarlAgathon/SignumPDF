package io.github.karlagathon.signumpdf.ui.workspace

import io.github.karlagathon.signumpdf.ui.App
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.pdf.Overlay
import io.github.karlagathon.signumpdf.pdf.OverlayKind
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 1.4.5 item 21 (owner): colour, brightness, contrast and thickness of a signature, stamp or picture placed on the
 * page — only the existing strokes change (stronger, darker, another colour, thicker or thinner); nothing is drawn
 * or "repaired". Pure pixel maths on ARGB, testable without Android.
 */
object InkStyle145 {
    /**
     * [colour] = new ink colour (0 = keep), [brightness] / [contrast] −100…100 act on how strong the ink is,
     * [thickness] −2…2 pixels (thinner / thicker strokes). Transparent background stays transparent.
     */
    fun process(src: IntArray, w: Int, h: Int, colour: Int, brightness: Int, contrast: Int, thickness: Int): IntArray {
        // ink strength per pixel: alpha × darkness (white paper behind a stamp scan counts as no ink)
        val ink = FloatArray(src.size) { i ->
            val c = src[i]
            val a = (c ushr 24) / 255f
            val l = (((c shr 16) and 255) * 0.299f + ((c shr 8) and 255) * 0.587f + (c and 255) * 0.114f) / 255f
            a * (1f - l * 0.85f).coerceIn(0f, 1f)
        }
        var strength = ink
        // thicker / thinner: a small max / min filter on the strength
        repeat(kotlin.math.abs(thickness)) {
            val grow = thickness > 0
            val next = FloatArray(strength.size)
            for (y in 0 until h) for (x in 0 until w) {
                var v = strength[y * w + x]
                for (dy in -1..1) for (dx in -1..1) {
                    val yy = y + dy; val xx = x + dx
                    if (yy !in 0 until h || xx !in 0 until w) continue
                    val o = strength[yy * w + xx]
                    v = if (grow) maxOf(v, o) else minOf(v, o)
                }
                next[y * w + x] = v
            }
            strength = next
        }
        val k = (1f + contrast / 100f).coerceIn(0f, 2f)
        val b = brightness / 100f
        return IntArray(src.size) { i ->
            val s0 = strength[i]
            if (s0 <= 0.01f) return@IntArray 0
            // contrast around the middle, brightness lifts / lowers the ink
            val s = (((s0 - 0.5f) * k + 0.5f) + b).coerceIn(0f, 1f)
            val alpha = (s * 255f).toInt().coerceIn(0, 255)
            val rgb = if (colour != 0) colour and 0xFFFFFF else {
                val c = src[i]
                if ((c ushr 24) == 0) 0x111111 else c and 0xFFFFFF
            }
            (alpha shl 24) or rgb
        }
    }
}

/** the dialog for item 21; the result replaces the object's picture (the object becomes a picture object) */
@Composable
internal fun InkStyleDialog145(st: WsState, o: Overlay, onDone: () -> Unit) {
    val c = LocalSignum.current
    var colour by remember { mutableIntStateOf(0) }
    var bright by remember { mutableIntStateOf(0) }
    var contrast by remember { mutableIntStateOf(0) }
    var thick by remember { mutableIntStateOf(0) }
    var source by remember { mutableStateOf<Bitmap?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(o.id) {
        source = withContext(Dispatchers.IO) {
            runCatching {
                when (o.kind) {
                    OverlayKind.SIGNATURE -> io.github.karlagathon.signumpdf.sign.SignatureVault.loadBitmap(o.ref)
                    else -> io.github.karlagathon.signumpdf.pdf.PdfEngine.decodeBitmapFile(o.ref)
                }
            }.getOrNull()?.let { b -> // work on a size that keeps the preview quick
                val side = maxOf(b.width, b.height)
                if (side > 1600) Bitmap.createScaledBitmap(b, b.width * 1600 / side, b.height * 1600 / side, true) else b
            }
        }
    }
    LaunchedEffect(source, colour, bright, contrast, thick) {
        val b = source ?: return@LaunchedEffect
        preview = withContext(Dispatchers.Default) {
            val px = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
            val out = InkStyle145.process(px, b.width, b.height, colour, bright, contrast, thick)
            Bitmap.createBitmap(out, b.width, b.height, Bitmap.Config.ARGB_8888)
        }
    }
    SignumDialog(stringResource(R.string.i145_ink_title), onDone, stringResource(R.string.apply), {
        val result = preview
        if (result != null) {
            val dir = File(App.appCtx.filesDir, "objects").apply { mkdirs() }
            val f = File(dir, "ink_${o.id}_${System.nanoTime()}.png")
            runCatching { f.outputStream().use { result.compress(Bitmap.CompressFormat.PNG, 100, it) } }
                .onSuccess { st.update(o.copy(kind = OverlayKind.IMAGE, ref = f.absolutePath)) }
                .onFailure { App.fail(it) }
        }
        onDone()
    }) {
        Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(14.dp)).background(Color.White).testTag("ink145_preview"),
            contentAlignment = Alignment.Center) {
            preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().padding(8.dp), contentScale = ContentScale.Fit) }
                ?: Text(stringResource(R.string.loading), color = Color.DarkGray)
        }
        Text(stringResource(R.string.i145_colour), color = c.text, modifier = Modifier.padding(top = 10.dp))
        MkColours(if (colour == 0) 0xFF111111.toInt() else colour) { colour = it }
        Text(stringResource(R.string.scan_brightness) + "  $bright", color = c.text)
        Slider(bright.toFloat(), { bright = it.toInt() }, valueRange = -60f..60f, modifier = Modifier.testTag("ink145_bright"))
        Text(stringResource(R.string.scan_contrast) + "  $contrast", color = c.text)
        Slider(contrast.toFloat(), { contrast = it.toInt() }, valueRange = -60f..100f, modifier = Modifier.testTag("ink145_contrast"))
        Text(stringResource(R.string.i145_thickness) + "  ${if (thick > 0) "+$thick" else thick}", color = c.text)
        Slider(thick.toFloat(), { thick = it.toInt() }, valueRange = -2f..2f, steps = 3, modifier = Modifier.testTag("ink145_thick"))
    }
}
