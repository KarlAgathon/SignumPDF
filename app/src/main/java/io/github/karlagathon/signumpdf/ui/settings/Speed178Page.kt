package io.github.karlagathon.signumpdf.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.scan.Speed178
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.scan.Gauge178
import io.github.karlagathon.signumpdf.ui.scan.time
import io.github.karlagathon.signumpdf.ui.scan.title
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** 1.7.8 (mockup "Brzina slikanja" 2): the same four steps as in the scanner, all of the same height, and what counts for every one of them */
@Composable
internal fun SpeedPage178() {
    val c = LocalSignum.current; var now by remember { mutableStateOf(Prefs.scanSpeed178) }; val grow = LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    val s = RoundedCornerShape(20.dp); val card = Modifier.fillMaxWidth().clip(s).background(c.surface).border(1.dp, c.cardOutline, s)
    @Composable fun head(t: String) = Text(t, color = c.text2, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 3.dp, top = 14.dp, bottom = 9.dp))
    @Composable fun rule() = Box(Modifier.fillMaxWidth().height(1.dp).background(c.separator))
    val steps: @Composable () -> Unit = {
        head(stringResource(R.string.speed178_sub))
        Column(card) { Speed178.entries.forEachIndexed { i, v ->
            if (i > 0) rule(); val on = v == now
            Row(Modifier.fillMaxWidth().height(76.dp * grow).background(if (on) c.homeIcon.copy(alpha = .14f) else Color.Transparent).clickable(role = Role.RadioButton) { now = v; Prefs.scanSpeed178 = v }
                .semantics { selected = on }.padding(horizontal = 15.dp).testTag("speed178_row_${v.name.lowercase()}"), verticalAlignment = Alignment.CenterVertically) {
                Gauge178(v, c.homeIcon, Modifier.size(32.dp))
                Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
                    Text(stringResource(v.title), color = if (on) c.homeIcon else c.text, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(when (v) { Speed178.FAST -> R.string.speed178_fast_sub; Speed178.NORMAL -> R.string.speed178_normal_sub; Speed178.CALM -> R.string.speed178_calm_sub; Speed178.SLOW -> R.string.speed178_slow_sub }),
                        color = c.text2, fontSize = 14.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                Text(v.time(), color = c.homeIcon, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                // the place of the tick is always kept, so the numbers stand below each other
                Box(Modifier.padding(start = 8.dp).size(22.dp)) { if (on) Icon(Icons.Outlined.Check, null, tint = c.homeIcon) }
            }
        } }
    }
    val notes: @Composable () -> Unit = {
        head(stringResource(R.string.speed178_all))
        Column(card) {
            @Composable fun note(icon: ImageVector, title: String, sub: String) = Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 15.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = c.homeIcon, modifier = Modifier.size(27.dp))
                Column(Modifier.weight(1f).padding(start = 14.dp)) { Text(title, color = c.text, fontSize = 17.sp); Text(sub, color = c.text2, fontSize = 14.sp, lineHeight = 18.sp) } }
            note(Icons.Outlined.CenterFocusStrong, stringResource(R.string.speed178_focus), stringResource(R.string.speed178_focus_sub)); rule()
            note(Icons.Outlined.Flip, stringResource(R.string.speed178_turn), stringResource(R.string.speed178_turn_sub))
        }
    }
    if (fit157().lying) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) { Column(Modifier.weight(1.15f)) { steps() }; Column(Modifier.weight(1f)) { notes() } }
    else Column(Modifier.fillMaxWidth()) { steps(); notes() }
}
