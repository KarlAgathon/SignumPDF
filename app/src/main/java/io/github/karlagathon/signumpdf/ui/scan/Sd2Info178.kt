package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.data.Prefs
import io.github.karlagathon.signumpdf.ui.components.Panel
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** 1.7.8 (owner 26.12.2026, mockup "SD2-prozor"): what SD2 is. By itself only the first time it is chosen, later with the blue sign or a second touch. */
object Sd2Info178 {
    internal var open by mutableStateOf<(() -> Unit)?>(null)
        private set
    /** [again] = it was the chosen filter already */
    fun chosen(again: Boolean) { if (again || !Prefs.sd2Seen178) show {} }
    fun show(use: () -> Unit) { Prefs.sd2Seen178 = true; open = use }
    fun close() { open = null }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Sd2Dialog178() {
    val use = Sd2Info178.open ?: return
    val c = LocalSignum.current; val title = "Signum Document Filter 2"
    BasicAlertDialog(onDismissRequest = Sd2Info178::close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Panel(Modifier.padding(20.dp).widthIn(max = 460.dp).fillMaxWidth().semantics { paneTitle = title }.testTag("sd2_window")) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val s = RoundedCornerShape(15.dp)
                    Box(Modifier.size(50.dp).clip(s).background(c.homeIcon.copy(alpha = .14f)).border(1.dp, c.cardOutline, s), contentAlignment = Alignment.Center) { Text(stringResource(R.string.scan_look_signum_d2), color = c.homeIcon, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) { Text(title, color = c.text, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.sd2_sub), color = c.text2, fontSize = 14.sp, lineHeight = 18.sp) }
                }
                Text(stringResource(R.string.sd2_text), color = c.text, fontSize = 16.sp, lineHeight = 23.sp, modifier = Modifier.padding(top = 18.dp, bottom = 10.dp))
                listOf(R.string.sd2_colours, R.string.sd2_signatures, R.string.sd2_paper).forEach { l ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.Check, null, tint = c.homeIcon, modifier = Modifier.size(21.dp)); Text(stringResource(l), color = c.text, fontSize = 16.sp, lineHeight = 21.sp) } }
            }
            SButton(stringResource(R.string.sd2_use), { use(); Sd2Info178.close() }, Modifier.fillMaxWidth().padding(top = 14.dp).testTag("sd2_use"), primary = true)
        }
    }
}

/** the blue sign alone */
@Composable
internal fun Sd2Dot178(size: Dp, modifier: Modifier = Modifier) = Box(modifier.size(size).clip(CircleShape).background(Color(0xFF3D7DE0)), contentAlignment = Alignment.Center) {
    Text("!", color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * .66f).sp, lineHeight = (size.value * .66f).sp) }

/** the blue sign that opens the window; the place to touch is bigger than the sign */
@Composable
internal fun Sd2Mark178(modifier: Modifier = Modifier, use: () -> Unit) { val about = stringResource(R.string.sd2_about)
    Box(modifier.size(32.dp).clip(CircleShape).clickable(role = Role.Button) { Sd2Info178.show(use) }.semantics { contentDescription = about }.testTag("sd2_mark"), contentAlignment = Alignment.TopEnd) { Sd2Dot178(20.dp) } }
