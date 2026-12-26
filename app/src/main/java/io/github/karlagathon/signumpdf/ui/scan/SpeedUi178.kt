package io.github.karlagathon.signumpdf.ui.scan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.scan.Speed178
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel
import io.github.karlagathon.signumpdf.ui.theme.champagne

internal val Speed178.title: Int get() = when (this) { Speed178.FAST -> R.string.speed178_fast; Speed178.NORMAL -> R.string.speed178_normal; Speed178.CALM -> R.string.speed178_calm; Speed178.SLOW -> R.string.speed178_slow }

/** 0.8 s, written as people write numbers in this language */
@Composable
internal fun Speed178.time(): String { val l = LocalConfiguration.current.locales[0]; return stringResource(R.string.speed178_sec, String.format(l, "%.1f", rest / 10f)) }

/** a small speedometer; its needle shows the step */
@Composable
internal fun Gauge178(speed: Speed178, color: Color, modifier: Modifier) = Canvas(modifier) {
    val line = size.minDimension * .085f; val r = size.minDimension * .40f; val m = Offset(size.width / 2, size.height * .60f)
    drawArc(color, 160f, 220f, false, Offset(m.x - r, m.y - r), Size(2 * r, 2 * r), style = Stroke(line, cap = StrokeCap.Round))
    val a = Math.toRadians(when (speed) { Speed178.FAST -> -15.0; Speed178.NORMAL -> -62.0; Speed178.CALM -> -118.0; Speed178.SLOW -> -165.0 })
    drawLine(color, m, Offset(m.x + (kotlin.math.cos(a) * r * .62).toFloat(), m.y + (kotlin.math.sin(a) * r * .62).toFloat()), line, StrokeCap.Round)
    drawCircle(color, line * .95f, m)
}

/** 1.7.8 (mockup "Brzina slikanja" 1 and 3): the four steps over the camera picture, every box of the same size. A touch beside them closes them */
@Composable
internal fun BoxScope.SpeedPanel178(now: Speed178, onClose: () -> Unit, onPick: (Speed178) -> Unit) {
    BackHandler { onClose() }
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = onClose))
    val s = RoundedCornerShape(22.dp); val grow = LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
    Column(Modifier.align(Alignment.BottomCenter).padding(10.dp).widthIn(max = 560.dp).fillMaxWidth().clip(s).background(Color(0xF217171A)).border(1.2.dp, Gold150, s)
        .clickable(remember { MutableInteractionSource() }, null) {}.padding(12.dp).testTag("speed178_panel")) {
        Text(stringResource(R.string.speed178_sub), color = Color(0xFFC9C9CE), fontSize = 14.sp, lineHeight = 18.sp, modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp))
        // whole pixels: with a share of the width one box could be a pixel wider than its neighbour
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) { val wide = with(LocalDensity.current) { ((constraints.maxWidth - 3 * 8.dp.roundToPx()) / 4).toDp() }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            for (v in Speed178.entries) {
                val on = v == now; val b = RoundedCornerShape(16.dp); val ink = if (on) Color(0xFF18140C) else Color.White
                Column(Modifier.width(wide).height(98.dp * grow).clip(b).then(if (on) Modifier.champagne() else Modifier.background(Color(0xFF202024))).border(1.dp, if (on) Color(0xFFEAD6A2) else Color(0xFF38383E), b)
                    .clickable(role = Role.RadioButton) { onPick(v) }.semantics { selected = on }.padding(horizontal = 4.dp).testTag("speed178_${v.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Gauge178(v, if (on) ink else Gold150, Modifier.size(34.dp))
                    AdaptiveLabel(stringResource(v.title), ink, Modifier.fillMaxWidth().padding(top = 3.dp), maxSp = 16f, minSp = 10f, lines = 1)
                    Text(v.time(), color = if (on) Color(0xFF4A3D1D) else Color(0xFFB4B4BA), fontSize = 13.sp, maxLines = 1)
                }
            }
        }
        }
    }
}
