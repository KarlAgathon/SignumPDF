package io.github.karlagathon.signumpdf.ui.sign

import androidx.compose.material3.MaterialTheme
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.sign.SigExtract
import io.github.karlagathon.signumpdf.sign.SignatureVault
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.components.Hint
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.components.STextField
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.components.SwitchRow
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.workspace.sliderColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The five ways to create a signature (1.2.4 item 01): all end in the same encrypted library. */
enum class SigSource { DRAW, SCAN, EXTRACT, TYPE, IMPORT }

/** Ink colours offered everywhere (original colour stays the default for scans). */
internal val INKS = listOf(0xFF0D1B4C.toInt(), 0xFF111111.toInt(), 0xFF1F4FB8.toInt(), 0xFF9B1C1C.toInt(), 0xFF1E6B3A.toInt())

@Composable
private fun InkRow(selected: Int?, allowOriginal: Boolean, onPick: (Int?) -> Unit) {
    val c = LocalSignum.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (allowOriginal) SButton(stringResource(R.string.sig_original_colour), { onPick(null) }, selected = selected == null)
        val names = listOf(R.string.sig_ink_navy, R.string.sig_ink_black, R.string.sig_ink_blue, R.string.sig_ink_red, R.string.sig_ink_green).map { stringResource(it) }
        INKS.forEachIndexed { i, ink ->
            Box(Modifier.size(44.dp).clip(CircleShape).clickable { onPick(ink) }
                .semantics { contentDescription = names.getOrElse(i) { "" } }
                .background(if (selected == ink) c.accent else c.separator).padding(if (selected == ink) 4.dp else 2.dp)
                .clip(CircleShape).background(Color(ink)))
        }
    }
}

/** Preview background: white, dark and checkerboard (transparent areas must really be transparent). */
@Composable
internal fun PreviewBackgrounds(bmp: Bitmap?, modifier: Modifier = Modifier, original: Bitmap? = null) {
    val c = LocalSignum.current
    var bg by remember { mutableIntStateOf(0) }
    var showOriginal by remember { mutableStateOf(false) }
    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, c.separator, RoundedCornerShape(10.dp))
            .then(when (bg) { 0 -> Modifier.background(Color.White); 1 -> Modifier.background(Color(0xFF121212)); else -> Modifier })) {
            if (bg == 2) Canvas(Modifier.fillMaxSize()) {
                val s = 12.dp.toPx(); var y = 0f; var row = 0
                while (y < size.height) { var x = if (row % 2 == 0) 0f else s; while (x < size.width) { drawRect(Color(0xFFCCCCCC), Offset(x, y), androidx.compose.ui.geometry.Size(s, s)); x += 2 * s }; y += s; row++ }
            }
            val show = if (showOriginal && original != null) original else bmp
            show?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().padding(8.dp), contentScale = ContentScale.Fit) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(R.string.sig_bg_white, R.string.sig_bg_dark, R.string.sig_bg_checker).forEachIndexed { i, l ->
                SButton(stringResource(l), { bg = i }, Modifier.weight(1f), selected = bg == i)
            }
            if (original != null) SButton(stringResource(if (showOriginal) R.string.sig_show_result else R.string.sig_show_original), { showOriginal = !showOriginal }, outlined = true)
        }
    }
}

// =================================================================== DRAW

/** Raw points of one stroke (canvas pixels) – kept unchanged; style is applied when drawing / exporting. */
data class SigStroke(val pts: List<Offset>, val pressure: List<Float> = emptyList())

/** beta.26 (sketch 1.4.5 "Nacrtaj"): [pen] 0 = ballpoint, 1 = fountain pen (width follows speed / pressure), 2 = marker */
data class DrawStyle(val width: Float = 3.2f, val color: Int = INKS[0], val opacity: Float = 1f, val smooth: Boolean = true, val pen: Int = 0)

/**
 * Width of the line at every point, or null when it is the same everywhere (then the smooth path is drawn).
 * A stylus gives real pressure; with a finger the fountain pen uses the speed (slow = wider, like ink).
 */
internal fun strokeWidths(st: SigStroke, style: DrawStyle, base: Float): FloatArray? {
    val n = st.pts.size
    if (n < 2) return null
    val pr = st.pressure.takeIf { it.size == n }
    val realPressure = pr != null && (pr.max() - pr.min()) > 0.05f
    return when (style.pen) {
        1 -> FloatArray(n) { i ->
            val f = if (realPressure) 0.45f + 1.1f * pr!![i].coerceIn(0f, 1f) else {
                val a = st.pts[max(0, i - 1)]; val b = st.pts[min(n - 1, i + 1)]
                val speed = kotlin.math.hypot(b.x - a.x, b.y - a.y) / 2f
                (1.45f - speed / (base * 3.2f)).coerceIn(0.45f, 1.45f)
            }
            base * f
        }.also { w -> for (k in 1 until n) w[k] = w[k - 1] * 0.6f + w[k] * 0.4f }   // ink flows, no jumps
        2 -> null
        else -> if (realPressure) FloatArray(n) { i -> base * (0.7f + 0.6f * pr!![i].coerceIn(0f, 1f)) } else null
    }
}

/** the base width in pixels: a marker is wider */
internal fun penBase(style: DrawStyle, density: Float) = style.width * density * (if (style.pen == 2) 1.9f else 1f)

internal object StrokeCodec {
    fun encode(strokes: List<SigStroke>, style: DrawStyle, w: Int, h: Int): String = JSONObject().apply {
        put("v", 1); put("w", w); put("h", h)
        put("width", style.width.toDouble()); put("color", style.color); put("opacity", style.opacity.toDouble()); put("smooth", style.smooth)
        put("pen", style.pen)
        put("s", JSONArray().apply { strokes.forEach { st -> put(JSONArray().apply { st.pts.forEach { p -> put(p.x.toDouble()); put(p.y.toDouble()) } }) } })
        put("p", JSONArray().apply { strokes.forEach { st -> put(JSONArray().apply { st.pressure.forEach { put(it.toDouble()) } }) } })
    }.toString()

    fun decode(s: String): Triple<List<SigStroke>, DrawStyle, IntSize>? = runCatching {
        val o = JSONObject(s)
        val arr = o.getJSONArray("s")
        val pa = o.optJSONArray("p")
        val strokes = (0 until arr.length()).map { i -> val a = arr.getJSONArray(i)
            val pr = pa?.optJSONArray(i)?.let { q -> (0 until q.length()).map { q.getDouble(it).toFloat() } }.orEmpty()
            SigStroke((0 until a.length() / 2).map { k -> Offset(a.getDouble(2 * k).toFloat(), a.getDouble(2 * k + 1).toFloat()) }, pr) }
        Triple(strokes, DrawStyle(o.getDouble("width").toFloat(), o.getInt("color"), o.getDouble("opacity").toFloat(), o.getBoolean("smooth"), o.optInt("pen")), IntSize(o.getInt("w"), o.getInt("h")))
    }.getOrNull()

    /** path through the points; with [smooth] a centripetal-free Catmull-Rom → Bézier curve (no corners) */
    fun path(pts: List<Offset>, smooth: Boolean, k: Float = 1f): android.graphics.Path {
        val p = android.graphics.Path()
        if (pts.isEmpty()) return p
        p.moveTo(pts[0].x * k, pts[0].y * k)
        if (pts.size == 1) { p.lineTo(pts[0].x * k + 0.1f, pts[0].y * k); return p }
        if (!smooth || pts.size < 3) { pts.drop(1).forEach { p.lineTo(it.x * k, it.y * k) }; return p }
        for (i in 0 until pts.size - 1) {
            val p0 = pts[max(0, i - 1)]; val p1 = pts[i]; val p2 = pts[i + 1]; val p3 = pts[min(pts.size - 1, i + 2)]
            val c1 = Offset(p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f)
            val c2 = Offset(p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f)
            p.cubicTo(c1.x * k, c1.y * k, c2.x * k, c2.y * k, p2.x * k, p2.y * k)
        }
        return p
    }

    /** transparent PNG-ready bitmap: content bounds + stroke width padding (no clipping), 3× resolution */
    fun render(strokes: List<SigStroke>, style: DrawStyle, density: Float): Bitmap? {
        val all = strokes.flatMap { it.pts }
        if (all.isEmpty()) return null
        val k = 3f
        val half = penBase(style, density) * 1.5f / 2f + 2f
        val l = all.minOf { it.x } - half; val t = all.minOf { it.y } - half
        val r = all.maxOf { it.x } + half; val b = all.maxOf { it.y } + half
        val w = ((r - l) * k).roundToInt().coerceIn(8, 6000); val h = ((b - t) * k).roundToInt().coerceIn(8, 3000)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(bmp)
        cv.translate(-l * k, -t * k)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = style.color; alpha = (style.opacity * 255).roundToInt().coerceIn(10, 255)
            this.style = android.graphics.Paint.Style.STROKE; strokeWidth = penBase(style, density) * k
            strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND
        }
        strokes.forEach { st ->
            val w = strokeWidths(st, style, penBase(style, density))
            if (w == null) cv.drawPath(path(st.pts, style.smooth, k), paint)
            else for (i in 0 until st.pts.size - 1) {
                paint.strokeWidth = (w[i] + w[i + 1]) / 2f * k
                cv.drawLine(st.pts[i].x * k, st.pts[i].y * k, st.pts[i + 1].x * k, st.pts[i + 1].y * k, paint)
            }
        }
        return bmp
    }
}

@Composable
fun DrawSignatureEditor(editId: String?, close: () -> Unit) {
    val c = LocalSignum.current
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val existing = remember(editId) { editId?.let { SignatureVault.vector(it) }?.let { StrokeCodec.decode(it) } }
    val strokes = remember { mutableStateListOf<SigStroke>().apply { existing?.first?.let { addAll(it) } } }
    val redo = remember { mutableStateListOf<SigStroke>() }
    val current = remember { mutableStateListOf<Offset>() }
    val currentP = remember { mutableStateListOf<Float>() }
    var style by remember { mutableStateOf(existing?.second ?: DrawStyle()) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var confirmClear by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(editId?.let { id -> SignatureVault.items.firstOrNull { it.id == id }?.name } ?: App.str(R.string.signature_default_name, SignatureVault.items.size + 1)) }
    BackHandler { close() }
    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        SignumTopBar(stringResource(R.string.draw_signature), onBack = close)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(10.dp)).background(Color.White)
                .border(1.dp, c.accent, RoundedCornerShape(10.dp)).testTag("sig_draw_pad")
                .onSizeChanged { size = it }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { current.clear(); currentP.clear(); current.add(it) },
                        onDrag = { ch, _ ->
                            ch.consume()
                            if (currentP.isEmpty()) currentP.add(ch.pressure)   // the first point gets the first real pressure
                            current.add(ch.position); currentP.add(ch.pressure)
                        },
                        onDragEnd = {
                            if (current.isNotEmpty()) {
                                strokes.add(SigStroke(current.toList(), currentP.toList().takeIf { it.size == current.size }.orEmpty())); redo.clear()
                            }
                            current.clear(); currentP.clear()
                        },
                    )
                }) {
                Canvas(Modifier.fillMaxSize()) {
                    val col = Color(style.color).copy(alpha = style.opacity * (if (style.pen == 2) 0.88f else 1f))
                    val base = penBase(style, density)
                    (strokes + listOf(SigStroke(current.toList(), currentP.toList()))).forEach { st ->
                        val pts = st.pts
                        if (pts.isEmpty()) return@forEach
                        val w = strokeWidths(st, style, base)
                        if (w == null) drawPath(StrokeCodec.path(pts, style.smooth).asComposePath(), col,
                            style = Stroke(base, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        else for (i in 0 until pts.size - 1)
                            drawLine(col, pts[i], pts[i + 1], (w[i] + w[i + 1]) / 2f, cap = StrokeCap.Round)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SButton(stringResource(R.string.undo), { strokes.removeLastOrNull()?.let { redo.add(it) } }, enabled = strokes.isNotEmpty(), outlined = true)
                SButton(stringResource(R.string.redo), { redo.removeLastOrNull()?.let { strokes.add(it) } }, enabled = redo.isNotEmpty(), outlined = true)
                SButton(stringResource(R.string.clear), { confirmClear = true }, enabled = strokes.isNotEmpty(), outlined = true)
            }
            // style applies to all strokes – before and after drawing; the points themselves are never changed
            // beta.26: pen type (a stylus's pressure is used by the ballpoint and the fountain pen)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(R.string.pen_ballpoint, R.string.pen_fountain, R.string.pen_marker).forEachIndexed { i, l ->
                    SButton(stringResource(l), { style = style.copy(pen = i) }, Modifier.weight(1f).testTag("sig_pen_$i"), selected = style.pen == i)
                }
            }
            Text(stringResource(R.string.stroke_width, style.width), color = c.text2)
            Slider(style.width, { style = style.copy(width = it) }, valueRange = 1f..9f, colors = sliderColors(), modifier = Modifier.testTag("sig_width"))
            Text(stringResource(R.string.opacity) + " " + (style.opacity * 100).roundToInt() + " %", color = c.text2)
            Slider(style.opacity, { style = style.copy(opacity = it) }, valueRange = 0.3f..1f, colors = sliderColors())
            InkRow(style.color, false) { it?.let { col -> style = style.copy(color = col) } }
            SwitchRow(stringResource(R.string.sig_smoothing), stringResource(R.string.sig_smoothing_sub), style.smooth) { style = style.copy(smooth = it) }
            SButton(stringResource(R.string.sig_reset_style), { style = DrawStyle() }, outlined = true)
            STextField(name, { name = it }, stringResource(R.string.name))
            Hint(stringResource(R.string.signature_legal_note))
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SButton(stringResource(R.string.cancel), close, Modifier.weight(1f), outlined = true)
            SButton(stringResource(R.string.save), {
                val bmp = StrokeCodec.render(strokes, style, density) ?: return@SButton
                val vec = StrokeCodec.encode(strokes, style, size.width, size.height)
                runCatching {
                    if (editId != null) { SignatureVault.replace(editId, bmp, vec); if (name.isNotBlank()) SignatureVault.rename(editId, name.trim()) }
                    else SignatureVault.addBitmap(name.trim().ifEmpty { App.str(R.string.signature_default_name, SignatureVault.items.size + 1) }, bmp, "draw", vec)
                }.onSuccess { App.toast(App.str(R.string.signature_saved)); close() }.onFailure { App.toast(App.str(R.string.err_image)) }
            }, Modifier.weight(1f).testTag("sig_save"), enabled = strokes.isNotEmpty(), outlined = false)
        }
    }
    if (confirmClear) SignumDialog(stringResource(R.string.clear), { confirmClear = false }, stringResource(R.string.clear), {
        redo.clear(); redo.addAll(strokes.reversed()); strokes.clear(); confirmClear = false
    }) { Text(stringResource(R.string.sig_clear_confirm), color = c.text) }
}

// =================================================================== TYPE

/** Bundled handwriting fonts (SIL Open Font License, licences in assets/licenses/hand). */
data class HandFont(val name: String, val file: String, val variable: Boolean = false)

val HAND_FONTS = listOf(
    HandFont("Great Vibes", "GreatVibes.ttf"), HandFont("Caveat", "Caveat-VF.ttf", true), HandFont("Bad Script", "BadScript.ttf"),
    HandFont("Pacifico", "Pacifico.ttf"), HandFont("Marck Script", "MarckScript.ttf"), HandFont("Dancing Script", "DancingScript-VF.ttf", true),
    HandFont("Allura", "Allura.ttf"), HandFont("Alex Brush", "AlexBrush.ttf"), HandFont("Kaushan Script", "KaushanScript.ttf"),
    HandFont("Sacramento", "Sacramento.ttf"), HandFont("Kalam", "Kalam.ttf"),
)

internal object HandType {
    private val faces = HashMap<String, Typeface>()
    fun typeface(f: HandFont, weight: Int = 400): Typeface = synchronized(faces) {
        faces.getOrPut("${f.file}@$weight") {
            val b = Typeface.Builder(App.appCtx.assets, "fonts/hand/${f.file}")
            if (f.variable) b.setFontVariationSettings("'wght' $weight")
            b.build() ?: Typeface.DEFAULT
        }
    }

    /** characters of [text] the font itself has no glyph for (Android would silently draw them in another font) */
    fun missing(f: HandFont, text: String): String {
        val p = android.graphics.Paint().apply { typeface = typeface(f) }
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i); val s = String(Character.toChars(cp)); i += Character.charCount(cp)
            if (Character.isWhitespace(cp) || Character.getType(cp) == Character.NON_SPACING_MARK.toInt()) continue
            if (!p.hasGlyph(s) && s !in out) out.append(s)
        }
        return out.toString()
    }

    fun render(f: HandFont, text: String, color: Int, weight: Int, sizePx: Float = 160f): Bitmap? {
        if (text.isBlank()) return null
        val p = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = typeface(f, weight); textSize = sizePx; this.color = color }
        val layout = android.text.StaticLayout.Builder.obtain(text, 0, text.length, p, 100000).setIncludePad(true).build()
        val w = (0 until layout.lineCount).maxOf { layout.getLineWidth(it) }.roundToInt() + (sizePx * 0.6f).roundToInt()
        val h = layout.height + (sizePx * 0.4f).roundToInt()
        val bmp = Bitmap.createBitmap(w.coerceIn(8, 8000), h.coerceIn(8, 4000), Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(bmp); cv.translate(sizePx * 0.3f, sizePx * 0.2f)
        // StaticLayout draws a line from its own left edge; script swashes may go a little left of it
        layout.draw(cv)
        return SignatureVault.trim(bmp)
    }
}

@Composable
fun TypeSignatureEditor(close: () -> Unit) {
    val c = LocalSignum.current
    var text by remember { mutableStateOf(runCatching { io.github.karlagathon.signumpdf.data.MyData.fields().mapKeys { it.key.key }.let { d -> listOf(d["first_name"], d["last_name"]).filter { !it.isNullOrBlank() }.joinToString(" ") } }.getOrDefault("")) }
    var font by remember { mutableStateOf(HAND_FONTS[0]) }
    var color by remember { mutableIntStateOf(INKS[0]) }
    var weight by remember { mutableFloatStateOf(400f) }
    var name by remember { mutableStateOf(App.str(R.string.signature_default_name, SignatureVault.items.size + 1)) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(text, font, color, weight) {
        preview = withContext(Dispatchers.Default) { runCatching { HandType.render(font, text, color, weight.roundToInt()) }.getOrNull() }
    }
    val missing = remember(text, font) { HandType.missing(font, text) }
    BackHandler { close() }
    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        SignumTopBar(stringResource(R.string.sig_type_title), onBack = close)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            STextField(text, { text = it }, stringResource(R.string.sig_type_text), modifier = Modifier.testTag("sig_type_text"))
            PreviewBackgrounds(preview)
            if (missing.isNotEmpty()) Text(stringResource(R.string.sig_font_missing, font.name, missing), color = c.error)
            HAND_FONTS.forEach { f ->
                val lacks = remember(text, f) { HandType.missing(f, text) }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { font = f }
                    .border(1.dp, if (f == font) c.accent else c.separator, RoundedCornerShape(8.dp)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(text.ifBlank { f.name }, fontFamily = androidx.compose.ui.text.font.FontFamily(HandType.typeface(f)),
                        color = c.text, fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp),
                        maxLines = 1, modifier = Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(f.name, color = c.text2)
                        if (lacks.isNotEmpty()) Text(stringResource(R.string.sig_font_lacks, lacks), color = c.error)
                    }
                }
            }
            InkRow(color, false) { it?.let { col -> color = col } }
            if (font.variable) {
                Text(stringResource(R.string.sig_weight, weight.roundToInt()), color = c.text2)
                Slider(weight, { weight = it }, valueRange = 400f..700f, colors = sliderColors())
            } else Hint(stringResource(R.string.sig_weight_fixed, font.name))
            STextField(name, { name = it }, stringResource(R.string.name))
            Hint(stringResource(R.string.signature_legal_note))
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SButton(stringResource(R.string.cancel), close, Modifier.weight(1f), outlined = true)
            SButton(stringResource(R.string.save), {
                val bmp = preview ?: return@SButton
                runCatching { SignatureVault.addBitmap(name.trim().ifEmpty { text }, bmp, "type") }
                    .onSuccess { App.toast(App.str(R.string.signature_saved)); close() }.onFailure { App.toast(App.str(R.string.err_image)) }
            }, Modifier.weight(1f), enabled = preview != null, outlined = false)
        }
    }
}

// =================================================================== SCAN / EXTRACT FROM DOCUMENT / REFINE

/** 1.2.4 items 02 + 06: camera, gallery or a page of a PDF → region → perspective → extraction → refine → save */
@Composable
fun ExtractSignatureFlow(start: SigSource, preset: Bitmap? = null, presetBox: IntArray? = null, close: () -> Unit) {
    val c = LocalSignum.current
    val ctx = LocalContext.current
    val tmpDir = remember { File(ctx.cacheDir, "camera/sig").apply { mkdirs() } }
    fun cleanup() { tmpDir.listFiles()?.forEach { it.delete() } }
    fun finish() { cleanup(); close() }
    // next update: a signature found on a scan arrives here already cut out (preset)
    var source by remember { mutableStateOf<Bitmap?>(preset) }
    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(0) }
    val camFile = remember { File(tmpDir, "capture.jpg") }

    fun load(decode: () -> Bitmap?) {
        App.launchBusy(App.str(R.string.loading)) {
            val b = withContext(Dispatchers.IO) { runCatching { decode() }.getOrNull() }
            if (b == null) App.toast(App.str(R.string.err_image)) else source = b
        }
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) load { decodeBounded(camFile.absolutePath) }
    }
    val camPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) takePicture.launch(androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", camFile))
        else App.toast(App.str(R.string.sig_camera_denied))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        load {
            val f = File(tmpDir, "gallery.img")
            ctx.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { i.copyTo(it) } }
            decodeBounded(f.absolutePath)
        }
    }
    val pdfPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        pdfUri = uri
        pageCount = runCatching { ctx.contentResolver.openFileDescriptor(uri, "r")!!.use { android.graphics.pdf.PdfRenderer(it).use { r -> r.pageCount } } }.getOrDefault(0)
        page = 0
        if (pageCount == 0) App.toast(App.str(R.string.err_image))
    }
    fun openCamera() = camPermission.launch(android.Manifest.permission.CAMERA)

    BackHandler { if (source != null && preset == null) source = null else finish() }
    val src = source
    if (src != null) { RegionAndRefine(src, { if (preset != null) finish() else source = null }, { finish() }, if (start == SigSource.SCAN) "scan" else "extract",
        initial = if (src === preset) presetBox else null); return }

    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        SignumTopBar(stringResource(if (start == SigSource.SCAN) R.string.sig_scan_title else R.string.sig_extract_title), onBack = { finish() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Hint(stringResource(if (start == SigSource.SCAN) R.string.sig_scan_hint else R.string.sig_extract_hint))
            SButton(stringResource(R.string.camera), { openCamera() }, Modifier.fillMaxWidth().testTag("sig_src_camera"))
            SButton(stringResource(R.string.gallery), { gallery.launch("image/*") }, Modifier.fillMaxWidth().testTag("sig_src_gallery"))
            if (start == SigSource.EXTRACT) SButton(stringResource(R.string.choose_pdf), { pdfPick.launch(arrayOf("application/pdf")) }, Modifier.fillMaxWidth().testTag("sig_src_pdf"))
            val uri = pdfUri
            if (uri != null && pageCount > 0) {
                Text(stringResource(R.string.sig_pdf_page, page + 1, pageCount), color = c.text)
                if (pageCount > 1) Slider(page.toFloat(), { page = it.roundToInt() }, valueRange = 0f..(pageCount - 1).toFloat(), steps = (pageCount - 2).coerceAtLeast(0), colors = sliderColors())
                SButton(stringResource(R.string.next), {
                    load {
                        ctx.contentResolver.openFileDescriptor(uri, "r")!!.use { fd ->
                            android.graphics.pdf.PdfRenderer(fd).use { r -> r.openPage(page).use { p ->
                                // the page is rendered only for this selection; the PDF is never changed
                                val k = min(2400f / max(p.width, p.height), 4f)
                                val b = Bitmap.createBitmap((p.width * k).roundToInt(), (p.height * k).roundToInt(), Bitmap.Config.ARGB_8888)
                                b.eraseColor(android.graphics.Color.WHITE)
                                p.render(b, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); b
                            } }
                        }
                    }
                }, Modifier.fillMaxWidth())
            }
            Hint(stringResource(R.string.sig_extract_privacy))
        }
    }
}

/** decodes a photo with at most [SigExtract.MAX_SIDE] pixels on its long side, upright (EXIF rotation applied) */
internal fun decodeBounded(path: String): Bitmap? {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, o)
    var sample = 1
    while (max(o.outWidth, o.outHeight) / sample > SigExtract.MAX_SIDE * 2) sample *= 2
    val b = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    val rot = runCatching { androidx.exifinterface.media.ExifInterface(path).rotationDegrees }.getOrDefault(0)
    val s = min(1f, SigExtract.MAX_SIDE.toFloat() / max(b.width, b.height))
    val m = android.graphics.Matrix().apply { postScale(s, s); postRotate(rot.toFloat()) }
    return if (s >= 1f && rot == 0) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true).also { if (it !== b) b.recycle() }
}

@Composable
private fun RegionAndRefine(src0: Bitmap, back: () -> Unit, done: () -> Unit, kind: String, initial: IntArray? = null) {
    val c = LocalSignum.current
    var src by remember { mutableStateOf(src0) }
    // quad corners in source pixels: tl, tr, br, bl
    var quad by remember { mutableStateOf<FloatArray?>(null) }
    var cands by remember { mutableStateOf<List<IntArray>>(emptyList()) }
    var region by remember { mutableStateOf<Bitmap?>(null) }
    // 1.2.7: printed words in the source (from on-device text recognition) — never part of a signature
    var printed by remember { mutableStateOf<List<IntArray>>(emptyList()) }
    LaunchedEffect(src) {
        val k = min(1f, 1400f / max(src.width, src.height))
        val small = withContext(Dispatchers.Default) {
            Bitmap.createScaledBitmap(src, max(1, (src.width * k).roundToInt()), max(1, (src.height * k).roundToInt()), true)
        }
        val hint = io.github.karlagathon.signumpdf.sign.SigHints.of(small)
        val (cs, w, h) = withContext(Dispatchers.Default) {
            val px = IntArray(small.width * small.height); small.getPixels(px, 0, small.width, 0, 0, small.width, small.height)
            // 1.2.7: only handwriting is suggested — never printed letters (no fallback to "any dark block")
            val ranked = io.github.karlagathon.signumpdf.sign.SigDetect.rank(px, small.width, small.height, hint = hint)
            Triple(ranked.map { r -> IntArray(4) { (r[it] / k).roundToInt() } }, src.width, src.height)
        }
        printed = hint.printed.map { r -> IntArray(4) { (r[it] / k).roundToInt() } }
        cands = (listOfNotNull(initial) + cs).distinctBy { it.toList() }
        val first = cands.firstOrNull() ?: intArrayOf(w / 8, h / 3, w * 7 / 8, h * 2 / 3)
        quad = rectQuad(first)
    }
    val r = region
    if (r != null) { RefineScreen(r, { region = null }, done, kind); return }
    BackHandler { back() }
    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        SignumTopBar(stringResource(R.string.sig_region_title), onBack = back)
        Box(Modifier.padding(horizontal = 16.dp)) { Hint(stringResource(R.string.sig_region_hint)) }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
            val scale = min(constraints.maxWidth.toFloat() / src.width, constraints.maxHeight.toFloat() / src.height)
            val dw = src.width * scale; val dh = src.height * scale
            val dens = androidx.compose.ui.platform.LocalDensity.current
            Box(Modifier.size(with(dens) { dw.toDp() }, with(dens) { dh.toDp() })) {
                Image(src.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                val q = quad
                if (q != null) Canvas(Modifier.fillMaxSize().testTag("sig_region").pointerInput(src) {
                    var drag = -1
                    detectDragGestures(
                        onDragStart = { pos ->
                            val qq = quad ?: return@detectDragGestures
                            drag = (0 until 4).minByOrNull { val dx = qq[2 * it] * scale - pos.x; val dy = qq[2 * it + 1] * scale - pos.y; dx * dx + dy * dy } ?: -1
                            val dx = qq[2 * drag] * scale - pos.x; val dy = qq[2 * drag + 1] * scale - pos.y
                            if (dx * dx + dy * dy > (48.dp.toPx()).let { it * it }) drag = 4 // move the whole region
                        },
                        onDrag = { ch, d ->
                            ch.consume()
                            val qq = quad?.copyOf() ?: return@detectDragGestures
                            if (drag in 0..3) {
                                qq[2 * drag] = (qq[2 * drag] + d.x / scale).coerceIn(0f, src.width.toFloat())
                                qq[2 * drag + 1] = (qq[2 * drag + 1] + d.y / scale).coerceIn(0f, src.height.toFloat())
                            } else if (drag == 4) for (i in 0 until 4) {
                                qq[2 * i] = (qq[2 * i] + d.x / scale).coerceIn(0f, src.width.toFloat())
                                qq[2 * i + 1] = (qq[2 * i + 1] + d.y / scale).coerceIn(0f, src.height.toFloat())
                            }
                            quad = qq
                        },
                    )
                }) {
                    val p = Path().apply { moveTo(q[0] * scale, q[1] * scale); for (i in 1 until 4) lineTo(q[2 * i] * scale, q[2 * i + 1] * scale); close() }
                    drawPath(p, Color(0xFFC6A66B), style = Stroke(2.dp.toPx()))
                    for (i in 0 until 4) drawCircle(Color(0xFFC6A66B), 9.dp.toPx(), Offset(q[2 * i] * scale, q[2 * i + 1] * scale))
                }
            }
        }
        if (cands.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // 1.2.6: each suggestion shows its real area, not just "Suggestion 1 / 2"
            cands.forEachIndexed { i, cr ->
                val thumb = remember(src, cr.toList()) {
                    runCatching { Bitmap.createBitmap(src, cr[0].coerceIn(0, src.width - 1), cr[1].coerceIn(0, src.height - 1),
                        (cr[2] - cr[0]).coerceIn(1, src.width - cr[0].coerceIn(0, src.width - 1)), (cr[3] - cr[1]).coerceIn(1, src.height - cr[1].coerceIn(0, src.height - 1))) }.getOrNull()
                }
                Column(Modifier.border(1.dp, c.accent, RoundedCornerShape(8.dp)).clickable { quad = rectQuad(cr) }.padding(4.dp)
                    .testTag("sig_candidate_$i"), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (thumb != null) Image(thumb.asImageBitmap(), stringResource(R.string.sig_candidate, i + 1),
                        Modifier.size(width = 96.dp, height = 40.dp).background(Color.White), contentScale = ContentScale.Fit)
                    Text(stringResource(R.string.sig_candidate, i + 1), color = c.text2, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SButton(stringResource(R.string.rotate_left), { src = rotate(src, -90f); quad = null }, Modifier.weight(1f), outlined = true)
            SButton(stringResource(R.string.rotate_right), { src = rotate(src, 90f); quad = null }, Modifier.weight(1f), outlined = true)
            SButton(stringResource(R.string.next), {
                val q = quad ?: return@SButton
                App.launchBusy(App.str(R.string.loading)) {
                    region = withContext(Dispatchers.Default) { cut(src, q, printed) }
                }
            }, Modifier.weight(1f).testTag("sig_region_next"), enabled = quad != null, outlined = false)
        }
    }
}

private fun rectQuad(r: IntArray) = floatArrayOf(r[0].toFloat(), r[1].toFloat(), r[2].toFloat(), r[1].toFloat(), r[2].toFloat(), r[3].toFloat(), r[0].toFloat(), r[3].toFloat())

private fun rotate(b: Bitmap, deg: Float): Bitmap = Bitmap.createBitmap(b, 0, 0, b.width, b.height, android.graphics.Matrix().apply { postRotate(deg) }, true)

/** the quad straightened to a rectangle (perspective corrected), size from its edge lengths */
private fun cut(src: Bitmap, q: FloatArray, printed: List<IntArray> = emptyList()): Bitmap {
    fun d(a: Int, b: Int) = kotlin.math.hypot(q[2 * a] - q[2 * b], q[2 * a + 1] - q[2 * b + 1])
    var ow = max(d(0, 1), d(3, 2)).roundToInt().coerceAtLeast(8); var oh = max(d(0, 3), d(1, 2)).roundToInt().coerceAtLeast(8)
    val k = min(1f, SigExtract.MAX_SIDE.toFloat() / max(ow, oh)); ow = (ow * k).roundToInt().coerceAtLeast(8); oh = (oh * k).roundToInt().coerceAtLeast(8)
    val px = IntArray(src.width * src.height); src.getPixels(px, 0, src.width, 0, 0, src.width, src.height)
    // 1.2.7: a printed label inside the chosen area ("POTPIS / SIGNATURE") is left out of the signature
    for (b in printed) for (y in max(0, b[1] - 2) until min(src.height, b[3] + 2)) for (x in max(0, b[0] - 2) until min(src.width, b[2] + 2)) px[y * src.width + x] = -1
    val out = SigExtract.warp(px, src.width, src.height, q, ow, oh)
    return Bitmap.createBitmap(out, ow, oh, Bitmap.Config.ARGB_8888)
}

@Composable
private fun RefineScreen(region: Bitmap, back: () -> Unit, done: () -> Unit, kind: String) {
    val c = LocalSignum.current
    val prepared = remember(region) {
        val px = IntArray(region.width * region.height); region.getPixels(px, 0, region.width, 0, 0, region.width, region.height)
        SigExtract.prepare(px, region.width, region.height)
    }
    var opt by remember { mutableStateOf(SigExtract.Options()) }
    // automatic matte for the options; manual restore / erase edits on top of it with undo
    var auto by remember { mutableStateOf<FloatArray?>(null) }
    val edits = remember { mutableStateListOf<Triple<Offset, Float, Boolean>>() }   // centre, radius (source px), restore?
    val undone = remember { mutableStateListOf<Triple<Offset, Float, Boolean>>() }
    var brush by remember { mutableIntStateOf(0) }   // 0 off, 1 restore, 2 erase
    var result by remember { mutableStateOf<SigExtract.Result?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var name by remember { mutableStateOf(App.str(R.string.signature_default_name, SignatureVault.items.size + 1)) }
    var confirmIssues by remember { mutableStateOf(false) }

    LaunchedEffect(opt) { auto = withContext(Dispatchers.Default) { SigExtract.matte(prepared, opt.copy(opacity = 1f, recolor = null)).first } }
    LaunchedEffect(auto, edits.size, opt) {
        val a0 = auto ?: return@LaunchedEffect
        val res = withContext(Dispatchers.Default) {
            val a = a0.copyOf()
            edits.forEach { (p, rad, restore) -> applyBrush(a, prepared, p, rad, restore) }
            SigExtract.compose(prepared, a, opt)
        }
        result = res
        preview = Bitmap.createBitmap(res.argb, res.w, res.h, Bitmap.Config.ARGB_8888)
    }
    BackHandler { back() }
    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        SignumTopBar(stringResource(R.string.sig_refine_title), onBack = back)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState(), enabled = brush == 0).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (brush == 0) PreviewBackgrounds(preview, original = region)
            else {
                // brush on the matte, in source coordinates; the region picture is shown with the current result
                BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(region.width.toFloat() / region.height).heightIn(max = 360.dp)) {
                    val scale = constraints.maxWidth.toFloat() / region.width
                    val radius = max(region.width, region.height) * 0.025f
                    Image(region.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, alpha = 0.35f)
                    result?.let { r ->
                        val full = remember(r) { Bitmap.createBitmap(r.argb, r.w, r.h, Bitmap.Config.ARGB_8888) }
                        val dens = androidx.compose.ui.platform.LocalDensity.current
                        Box(Modifier.padding(start = with(dens) { (r.crop[0] * scale).toDp() }, top = with(dens) { (r.crop[1] * scale).toDp() })
                            .size(with(dens) { (r.w * scale).toDp() }, with(dens) { (r.h * scale).toDp() })) {
                            Image(full.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                        }
                    }
                    Box(Modifier.fillMaxSize().testTag("sig_brush").pointerInput(brush) {
                        detectDragGestures(onDrag = { ch, _ ->
                            ch.consume()
                            edits.add(Triple(Offset(ch.position.x / scale, ch.position.y / scale), radius, brush == 1)); undone.clear()
                        })
                    })
                }
            }
            result?.issues?.takeIf { it.isNotEmpty() }?.let { iss ->
                Text(iss.map { stringResource(issueRes(it)) }.joinToString("\n"), color = c.error, modifier = Modifier.testTag("sig_issues"))
            }
            // 1.2.7: two rows of equal buttons that fit any screen (no "Poništi" cut off at the edge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                SButton(stringResource(R.string.sig_brush_off), { brush = 0 }, Modifier.weight(1f), selected = brush == 0)
                SButton(stringResource(R.string.sig_brush_restore), { brush = 1 }, Modifier.weight(1f), selected = brush == 1)
                SButton(stringResource(R.string.sig_brush_erase), { brush = 2 }, Modifier.weight(1f), selected = brush == 2)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                SButton(stringResource(R.string.undo), { edits.removeLastOrNull()?.let { undone.add(it) } }, Modifier.weight(1f), enabled = edits.isNotEmpty(), outlined = true)
                SButton(stringResource(R.string.redo), { undone.removeLastOrNull()?.let { edits.add(it) } }, Modifier.weight(1f), enabled = undone.isNotEmpty(), outlined = true)
                SButton(stringResource(R.string.reset), { edits.clear(); undone.clear(); opt = SigExtract.Options() }, Modifier.weight(1f), outlined = true)
            }
            Text(stringResource(R.string.sig_cleanup, (opt.cleanup * 100).roundToInt()), color = c.text2)
            Slider(opt.cleanup, { opt = opt.copy(cleanup = it) }, valueRange = 0f..1f, colors = sliderColors())
            Text(stringResource(R.string.sig_thickness, opt.thickness), color = c.text2)
            Slider(opt.thickness.toFloat(), { opt = opt.copy(thickness = it.roundToInt()) }, valueRange = -2f..2f, steps = 3, colors = sliderColors())
            Text(stringResource(R.string.opacity) + " " + (opt.opacity * 100).roundToInt() + " %", color = c.text2)
            Slider(opt.opacity, { opt = opt.copy(opacity = it) }, valueRange = 0.3f..1f, colors = sliderColors())
            SwitchRow(stringResource(R.string.sig_ruled_lines), stringResource(R.string.sig_ruled_lines_sub), opt.removeRuledLines) { opt = opt.copy(removeRuledLines = it) }
            InkRow(opt.recolor, true) { opt = opt.copy(recolor = it) }
            STextField(name, { name = it }, stringResource(R.string.name))
            Hint(stringResource(R.string.sig_extract_limits))
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SButton(stringResource(R.string.sig_retake), back, Modifier.weight(1f), outlined = true)
            SButton(stringResource(R.string.save), {
                val r = result ?: return@SButton
                if (r.issues.isNotEmpty() && !confirmIssues) { confirmIssues = true; return@SButton }
                save(r, name, kind, done)
            }, Modifier.weight(1f).testTag("sig_save"), enabled = result != null && result?.issues?.contains(SigExtract.Issue.EMPTY) != true, outlined = false)
        }
    }
    if (confirmIssues) SignumDialog(stringResource(R.string.sig_issues_title), { confirmIssues = false }, stringResource(R.string.sig_save_anyway), {
        confirmIssues = false; result?.let { save(it, name, kind, done) }
    }, dismissLabel = stringResource(R.string.sig_keep_refining)) {
        Text(result?.issues.orEmpty().map { stringResource(issueRes(it)) }.joinToString("\n") + "\n\n" + stringResource(R.string.sig_issues_text), color = c.text)
    }
}

private fun save(r: SigExtract.Result, name: String, kind: String, done: () -> Unit) {
    runCatching {
        val bmp = Bitmap.createBitmap(r.argb, r.w, r.h, Bitmap.Config.ARGB_8888)
        SignatureVault.addBitmap(name.trim().ifEmpty { App.str(R.string.signature_default_name, SignatureVault.items.size + 1) }, bmp, kind)
    }.onSuccess { App.toast(App.str(R.string.signature_saved)); done() }.onFailure { App.toast(App.str(R.string.err_image)) }
}

/** soft round brush on the matte: restore takes the ink evidence back (never invents ink), erase removes it */
private fun applyBrush(a: FloatArray, p: SigExtract.Prepared, centre: Offset, r: Float, restore: Boolean) {
    val x0 = (centre.x - r).toInt().coerceAtLeast(0); val x1 = (centre.x + r).toInt().coerceAtMost(p.w - 1)
    val y0 = (centre.y - r).toInt().coerceAtLeast(0); val y1 = (centre.y + r).toInt().coerceAtMost(p.h - 1)
    for (y in y0..y1) for (x in x0..x1) {
        val dx = x - centre.x; val dy = y - centre.y
        val f = (1f - kotlin.math.sqrt(dx * dx + dy * dy) / r).coerceIn(0f, 1f)
        if (f <= 0f) continue
        val i = y * p.w + x
        a[i] = if (restore) max(a[i], (p.score[i] * 2.5f).coerceIn(0f, 1f) * f + a[i] * (1 - f)) else a[i] * (1 - f)
    }
}

private fun issueRes(i: SigExtract.Issue): Int = (when (i) {
    SigExtract.Issue.EMPTY -> R.string.sig_issue_empty
    SigExtract.Issue.CLIPPED -> R.string.sig_issue_clipped
    SigExtract.Issue.LOW_CONTRAST -> R.string.sig_issue_low_contrast
    SigExtract.Issue.NOISY -> R.string.sig_issue_noisy
    SigExtract.Issue.UNCERTAIN -> R.string.sig_issue_uncertain
    SigExtract.Issue.BLURRY -> R.string.sig_issue_blurry
    SigExtract.Issue.GLARE -> R.string.sig_issue_glare
    SigExtract.Issue.PRINTED_OVERLAP -> R.string.sig_issue_printed
})
