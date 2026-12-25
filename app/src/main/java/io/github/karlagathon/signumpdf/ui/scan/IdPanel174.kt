package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.AdaptiveLabel

/** what the panel under the picture of a card says (owner's approved animation, 25.12.2026) */
internal enum class Panel173 { PLACE, CLOSER, STILL, SCANNING, TAKEN, TURN, NOTE, DONE }

/** Pure (tested). */
internal object PanelMath173 {
    fun state(step: Step164, done: Boolean, capturing: Boolean, note: Boolean): Panel173 = when {
        done -> Panel173.DONE
        capturing || step == Step164.SURE -> Panel173.SCANNING
        step == Step164.TAKEN -> Panel173.TAKEN
        note -> Panel173.NOTE
        step == Step164.TURN -> Panel173.TURN
        step == Step164.CLOSER -> Panel173.CLOSER
        step == Step164.PLACE -> Panel173.PLACE
        else -> Panel173.STILL
    }
    /** how much of the ring is closed: each side of a card is half of it */
    fun ring(state: Panel173, back: Boolean, sides: Int, steady: Float): Float {
        if (state == Panel173.DONE) return 1f
        val part = if (state == Panel173.SCANNING) maxOf(steady, .8f) else if (state == Panel173.STILL) steady * .6f else 0f
        return ((if (back) 1f else 0f) + part.coerceIn(0f, 1f)) / sides
    }
}

private val Gold = Color(0xFFD9B871)
private val Ink = Color(0xFF100D06)

@Composable
internal fun IdPanel173(state: Panel173, kind: ScanKind, back: Boolean, steady: Float, note: String, onNoBack: () -> Unit, modifier: Modifier) {
    val done = state == Panel173.DONE
    val sides = if (kind == ScanKind.CARD) 2 else 1
    val title = stringResource(when (state) {
        Panel173.DONE -> R.string.k173_done
        Panel173.SCANNING -> R.string.k173_scanning
        Panel173.TAKEN -> R.string.d158_taken
        Panel173.TURN -> R.string.scan_card_turn
        Panel173.CLOSER -> R.string.d158_closer
        Panel173.PLACE -> if (kind == ScanKind.PASSPORT) R.string.k164_passport else R.string.k164_place
        else -> R.string.d158_still
    })
    val under = when (state) {
        Panel173.PLACE -> stringResource(R.string.k173_frame)
        Panel173.STILL -> stringResource(R.string.k173_finding)
        Panel173.SCANNING -> stringResource(R.string.d158_still)
        Panel173.TURN -> stringResource(R.string.k173_slowly)
        Panel173.DONE -> if (sides == 2) stringResource(R.string.k173_two) else ""
        else -> ""
    }
    val colour = when (state) { Panel173.DONE -> Ink; Panel173.SCANNING, Panel173.TAKEN -> Green163; Panel173.TURN -> Gold; else -> Color.White }
    BoxWithConstraints(modifier.background(Color.Black).padding(horizontal = 8.dp, vertical = 6.dp).testTag("say164")) {
        val ring = (maxHeight - 20.dp).coerceIn(40.dp, 84.dp)
        val low = maxHeight < 110.dp
        Row(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(if (done) Gold else Color(0xFF0E0E10))
            .border(1.5.dp, Gold, RoundedCornerShape(22.dp)).padding(horizontal = 12.dp).testTag(if (done) "panel173_done" else "panel173"),
            verticalAlignment = Alignment.CenterVertically) {
            Ring173(state, back, PanelMath173.ring(state, back, sides, steady), Modifier.size(ring))
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.Center) {
                AdaptiveLabel(if (state == Panel173.NOTE) note else title, colour, Modifier.fillMaxWidth().testTag("cam_hint"),
                    maxSp = if (done) 32f else 24f, minSp = 13f, lines = 2)
                if (under.isNotEmpty()) AdaptiveLabel(under, if (done) Ink else Color(0xFFB9B9BE), Modifier.fillMaxWidth(), maxSp = 16f, minSp = 11f, lines = 1)
                if (!low && !done && state != Panel173.TURN && sides == 2)
                    AdaptiveLabel(stringResource(if (back) R.string.k173_back else R.string.k173_front), Gold, Modifier.fillMaxWidth(), maxSp = 15f, minSp = 11f, lines = 1)
            }
            // a card without a back side is finished here as well as with "Done"
            if (state == Panel173.TURN) Box(Modifier.padding(start = 8.dp).widthIn(max = 130.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
                .border(1.5.dp, Gold, RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onNoBack).padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("panel173_noback"), contentAlignment = Alignment.Center) {
                AdaptiveLabel(stringResource(R.string.k173_noback), Gold, maxSp = 14f, minSp = 10f, lines = 2)
            }
        }
    }
}

/** the ring that closes side by side, with a small card in it; at the end a check mark */
@Composable
private fun Ring173(state: Panel173, back: Boolean, part: Float, modifier: Modifier) = Canvas(modifier) {
    val w = size.minDimension * .085f; val at = Offset(w / 2, w / 2); val s = Size(size.width - w, size.height - w)
    if (state == Panel173.DONE) {
        drawCircle(Ink)
        val d = size.minDimension
        drawLine(Gold, Offset(d * .28f, d * .53f), Offset(d * .44f, d * .68f), w, StrokeCap.Round)
        drawLine(Gold, Offset(d * .44f, d * .68f), Offset(d * .73f, d * .35f), w, StrokeCap.Round)
        return@Canvas
    }
    drawArc(Color(0xFF3A3A3E), 0f, 360f, false, at, s, style = Stroke(w))
    drawArc(Green163, -90f, 360f * part, false, at, s, style = Stroke(w, cap = StrokeCap.Round))
    val cw = size.width * .5f; val ch = cw * .66f; val o = Offset((size.width - cw) / 2, (size.height - ch) / 2)
    drawRoundRect(if (back) Color(0xFF2B4478) else Color(0xFFE4EAEE), o, Size(cw, ch), CornerRadius(cw * .1f))
    val line = if (back) Color(0xFFE4EAEE) else Color(0xFF6B7785)
    if (back) for (i in 0..2) drawRect(line, o + Offset(cw * .12f, ch * (.3f + .2f * i)), Size(cw * .76f, ch * .09f))
    else { for (i in 0..2) drawRect(line, o + Offset(cw * .1f, ch * (.3f + .2f * i)), Size(cw * .46f, ch * .09f)); drawRect(line, o + Offset(cw * .64f, ch * .22f), Size(cw * .26f, ch * .56f)) }
    if (state == Panel173.TURN) {
        val d = size.minDimension
        drawArc(Gold, 205f, 130f, false, Offset(d * .2f, d * .13f), Size(d * .6f, d * .5f), style = Stroke(w * .6f, cap = StrokeCap.Round))
        drawLine(Gold, Offset(d * .77f, d * .27f), Offset(d * .76f, d * .17f), w * .6f, StrokeCap.Round)
        drawLine(Gold, Offset(d * .77f, d * .27f), Offset(d * .67f, d * .27f), w * .6f, StrokeCap.Round)
    }
}
