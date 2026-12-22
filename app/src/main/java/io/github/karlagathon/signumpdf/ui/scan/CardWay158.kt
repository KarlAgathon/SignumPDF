package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.theme.champagne

/** "Pažljivo" / "Brzo" (1.5.8, mockup "Postavke lična" A): two pictures, a tap chooses; one choice for Settings and the scanner. */
@Composable
internal fun CardWay158() {
    var careful by remember { mutableStateOf(Prefs.carefulCard158) }
    val fit = fit157()
    val still = remember { runCatching { android.provider.Settings.Global.getFloat(io.github.karlagathon.signumpdf.ui.App.appCtx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
    val move = if (still) null else rememberInfiniteTransition(label = "way158").animateFloat(0f, 1f, infiniteRepeatable(tween(1500, 700, FastOutSlowInEasing), RepeatMode.Restart), label = "way158")
    @Composable fun one(on: Boolean, title: Int, first: Int, second: Int, tag: String, modifier: Modifier, pick: () -> Unit) {
        val shape = RoundedCornerShape(24.dp)
        Box(modifier.clip(shape).background(Brush.linearGradient(if (on) listOf(Color(0xFF2B261B), Color(0xFF141311)) else listOf(Color(0xFF1C1C1F), Color(0xFF121214))))
            .border(if (on) 2.5.dp else 1.dp, if (on) Gold150 else Color(0xFF34343A), shape).clickable(role = Role.RadioButton, onClick = pick).semantics { selected = on }.testTag(tag)) {
            Column(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
                Canvas(Modifier.fillMaxWidth().height(if (fit.low) 120.dp else 168.dp).alpha(if (on) 1f else .72f)) {
                    val unit = size.height / 215f; val p = if (on) move?.value ?: .78f else .78f
                    if (tag == "way_careful158") carefulPicture158(Offset(size.width / 2, size.height / 2), unit, if (on) p else .78f) else fastPicture158(Offset(size.width / 2, size.height / 2), unit, if (on) (.35f + .65f * p) else 1f)
                }
                Text(stringResource(title), color = if (on) Gold150 else Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp))
                Text(stringResource(first), color = Color(0xFFF2EFE8), fontSize = 16.sp, modifier = Modifier.padding(horizontal = 20.dp).padding(top = 4.dp))
                Text(stringResource(second), color = Color(0xFFCFCBC2), fontSize = 16.sp, modifier = Modifier.padding(horizontal = 20.dp).padding(top = 2.dp))
            }
            if (on) Box(Modifier.align(Alignment.TopEnd).padding(14.dp).size(30.dp).clip(CircleShape).champagne(), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Check, null, tint = Color(0xFF18140C), modifier = Modifier.size(20.dp)) }
            else Box(Modifier.align(Alignment.TopEnd).padding(14.dp).size(28.dp).border(1.5.dp, Color(0xFF6B675D), CircleShape))
        }
    }
    fun choose(v: Boolean) { careful = v; Prefs.carefulCard158 = v }
    Column(Modifier.fillMaxWidth().testTag("card_way158")) {
        Text(stringResource(R.string.d158_way_question), color = Color(0xFFCFCBC2).takeIf { io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.dark } ?: io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.text2,
            fontSize = 17.sp, modifier = Modifier.padding(vertical = 10.dp))
        val a: @Composable (Modifier) -> Unit = { one(careful, R.string.d158_careful, R.string.d158_careful_1, R.string.d158_careful_2, "way_careful158", it) { choose(true) } }
        val b: @Composable (Modifier) -> Unit = { one(!careful, R.string.d158_fast, R.string.d158_fast_1, R.string.d158_fast_2, "way_fast158", it) { choose(false) } }
        if (fit.one) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { a(Modifier.weight(1f)); b(Modifier.weight(1f)) }
        else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { a(Modifier.fillMaxWidth()); b(Modifier.fillMaxWidth()) }
        Text(stringResource(R.string.d158_way_same), color = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.text2, fontSize = 14.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp))
    }
}
