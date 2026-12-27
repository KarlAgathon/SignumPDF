package io.github.karlagathon.signumpdf.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import io.github.karlagathon.signumpdf.BuildConfig
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.App
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.ui.v159.Go159
import org.json.JSONObject

/**
 * 1.8.0 (owner 27.12.2026, mockup "Solica s ikonama"): a coffee also without PayPal. The payment pages are named in the same list as the
 * updates of Signum, so they can come later without a new version; nothing else is fetched for it. Until then only the beta shows the buttons.
 */
object Support180 {
    private val PAGE = Regex("https://buy\\.stripe\\.com/[A-Za-z0-9_-]{6,80}")
    /** Pure (tested): only pages of the payment service itself, and only when every amount has one */
    fun read(json: String): Map<Int, String> = runCatching {
        val o = JSONObject(json).optJSONObject("support") ?: return emptyMap()
        Cup179.EUROS.associateWith { o.optString(it.toString()) }.takeIf { m -> m.values.all { PAGE.matches(it) } } ?: emptyMap()
    }.getOrDefault(emptyMap())
    fun keep(json: String) { runCatching { val m = read(json); Prefs.support180 = if (m.isEmpty()) "" else JSONObject().put("support", JSONObject(m.mapKeys { it.key.toString() })).toString() } }
    val pages: Map<Int, String> get() = read(Prefs.support180)
    /** the beta shows how it will look */
    val shown: Boolean get() = pages.isNotEmpty() || BuildConfig.APPLICATION_ID.endsWith(".beta")
    /** Pure (tested): the squares of the code, without a rim */
    fun squares(text: String): Array<BooleanArray> { val m = QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0)); return Array(m.height) { y -> BooleanArray(m.width) { x -> m.get(x, y) } } }
}

private const val CARD = "M4 7h9a2 2 0 0 1 2 2v6a2 2 0 0 1 -2 2h-9a2 2 0 0 1 -2 -2v-6a2 2 0 0 1 2 -2z M2 10.5h13 M17.6 9.2a4.6 4.6 0 0 1 0 5.6 M20 7a8 8 0 0 1 0 10"
private const val PHONE = "M9.1 2.5h5.8a2.6 2.6 0 0 1 2.6 2.6v13.8a2.6 2.6 0 0 1 -2.6 2.6h-5.8a2.6 2.6 0 0 1 -2.6 -2.6v-13.8a2.6 2.6 0 0 1 2.6 -2.6z M9.6 12.2l1.8 1.8 3.2 -3.6 M10.8 18.6h2.4"
private const val WALLET = "M4 7.5h14.5a1.5 1.5 0 0 1 1.5 1.5v9a1.5 1.5 0 0 1 -1.5 1.5h-13a1.5 1.5 0 0 1 -1.5 -1.5z M4 7.5a2 2 0 0 1 2 -2.5h10.5v2.5 M20 11.5h-4a2 2 0 0 0 0 4h4"

/** one way to pay: our own picture, the name, and what is needed for it */
@Composable
private fun Way180(picture: String, name: String, sub: String, ground: Brush, ink: Color, rim: Color?, on: Boolean, tag: String, run: () -> Unit) {
    val shape = RoundedCornerShape(16.dp); val path = remember(picture) { PathParser().parsePathString(picture).toPath() }
    Row(Modifier.fillMaxWidth().padding(top = 11.dp).alpha(if (on) 1f else .4f).clip(shape).background(ground).then(if (rim != null) Modifier.border(1.3.dp, rim, shape) else Modifier)
        .clickable(enabled = on, role = Role.Button, onClick = run).heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 8.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(28.dp)) { val k = size.minDimension / 24f; scale(k, k, Offset.Zero) { drawPath(path, ink, style = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(name, color = ink, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = ink.copy(alpha = .78f), fontSize = 13.sp, lineHeight = 16.sp)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = ink.copy(alpha = .75f), modifier = Modifier.size(24.dp))
    }
}

private val GOLD = Brush.verticalGradient(listOf(Color(0xFFF0DCA8), Color(0xFFC6A45C)))

@Composable
internal fun ColumnScope.Ways180(euro: Int, close: () -> Unit) {
    val on = euro > 0; val pages = remember { Support180.pages }; val soon = stringResource(R.string.cup180_soon)
    fun went(url: String) { Prefs.cupWent179 = System.currentTimeMillis(); Cup179.wentAt = android.os.SystemClock.elapsedRealtime(); close(); Go159.web(url) }
    if (Support180.shown) {
        Way180(CARD, "Google Pay", stringResource(R.string.cup180_card), GOLD, Color(0xFF17130A), null, on, "cup_card") { val p = pages[euro]; if (p == null) App.toast(soon) else went(p) }
        Way180(PHONE, "Apple Pay", stringResource(R.string.cup180_iphone), Brush.verticalGradient(listOf(Color(0xFF0B0B0C), Color.Black)), Color(0xFFF0DCA8), Color(0xFFA88F5B), on, "cup_apple") { if (pages[euro] == null) App.toast(soon) else Cup179.apple = euro }
    }
    Way180(WALLET, "PayPal", stringResource(R.string.cup180_paypal), Brush.verticalGradient(listOf(Color(0xFF1F7BE0), Color(0xFF0B52A8))), Color.White, null, on, "cup_go") { went(Cup179.link(euro)) }
}

/** Apple Pay exists only on Apple devices: the same page, opened there with the camera or with the link */
@Composable
internal fun ColumnScope.Apple180(euro: Int) {
    val c = LocalSignum.current; val page = remember(euro) { Support180.pages[euro] } ?: return; val code = remember(page) { Support180.squares(page) }
    Text("Apple Pay", color = c.text, fontSize = 23.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(stringResource(R.string.cup180_apple), color = c.text2, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp))
    Box(Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp).semantics { contentDescription = "QR" }.testTag("cup_code")) {
        Canvas(Modifier.size(190.dp)) { val n = code.size; val k = size.minDimension / n
            for (y in 0 until n) for (x in 0 until n) if (code[y][x]) drawRect(Color.Black, Offset(x * k, y * k), Size(k + .6f, k + .6f)) } }
    Text("$euro €", color = c.text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    val shape = RoundedCornerShape(16.dp)
    Box(Modifier.fillMaxWidth().padding(top = 12.dp).clip(shape).background(GOLD).clickable(role = Role.Button) { Go159.share(page) }.heightIn(min = 54.dp).padding(horizontal = 12.dp, vertical = 8.dp).testTag("cup_send"), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.cup180_send), color = Color(0xFF17130A), fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
    Box(Modifier.fillMaxWidth().padding(top = 10.dp).clip(shape).border(1.dp, c.cardOutline, shape).clickable(role = Role.Button) { Cup179.apple = 0 }.heightIn(min = 50.dp).padding(horizontal = 12.dp, vertical = 8.dp).testTag("cup_back"), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.back), color = c.text, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold) }
}

/** back from the payment page */
@Composable
internal fun ColumnScope.Thanks180(close: () -> Unit) {
    val c = LocalSignum.current; val shape = RoundedCornerShape(16.dp)
    CupPicture179(Modifier.size(96.dp).align(Alignment.CenterHorizontally)) { null }
    Text(stringResource(R.string.cup180_thanks), color = c.text, fontSize = 25.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    Text(stringResource(R.string.cup180_thanks_text), color = c.text2, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp))
    Box(Modifier.fillMaxWidth().clip(shape).background(GOLD).clickable(role = Role.Button, onClick = close).heightIn(min = 54.dp).testTag("cup_thanks_close"), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.close), color = Color(0xFF17130A), fontSize = 17.sp, fontWeight = FontWeight.Bold) }
}
