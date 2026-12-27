package io.github.karlagathon.signumpdf.diagnostics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.BuildConfig
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.io.FileIO
import io.github.karlagathon.signumpdf.ui.components.SButton
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import io.github.karlagathon.signumpdf.update.Attempt180
import io.github.karlagathon.signumpdf.update.SmartUpdate
import io.github.karlagathon.signumpdf.update.Step180
import io.github.karlagathon.signumpdf.update.UpdateLog180
import io.github.karlagathon.signumpdf.update.Why180

private val Good180 = Color(0xFF3DBB78); private val Bad180 = Color(0xFFFF6B6F)

/** 1.8.0 (owner 27.12.2026): "Update and installation" — what happened with every update and exactly why one stopped */
@Composable
internal fun Updates180(onSend: () -> Unit) {
    val ctx = LocalContext.current; val c = LocalSignum.current
    val list = remember(UpdateLog180.revision) { UpdateLog180.all(ctx).reversed() }
    val yes = stringResource(R.string.u180_yes); val no = stringResource(R.string.u180_no)
    val last = list.firstOrNull()
    Card162("diag_updates180") {
        Row162(Icons.Outlined.SystemUpdate, stringResource(R.string.u180_title), last?.let { "${it.from} → ${it.to} · " + outcome(it) } ?: stringResource(R.string.u180_none), "diag_part_updates180", first = true) {
            Line180(stringResource(R.string.u180_now), "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            val may = SmartUpdate.canInstall(ctx)
            Line180(stringResource(R.string.u180_allowed), if (may) yes else no, if (may) null else Bad180)
            val free = UpdateLog180.free(ctx)
            Line180(stringResource(R.string.u180_free), FileIO.human(free), if (free < 700L * 1048576) Bad180 else null)
            Line180(stringResource(R.string.u180_saver), if (UpdateLog180.saver(ctx)) yes else no)
            Line180(stringResource(R.string.u180_net), net(UpdateLog180.wifi(ctx)))
            list.forEach { One180(it, yes, no) }
            SButton(stringResource(R.string.d160_send), onSend, Modifier.fillMaxWidth().padding(top = 12.dp).testTag("diag_updates180_send"), icon = Icons.Outlined.Share)
        }
    }
}

@Composable private fun net(wifi: Boolean?) = when (wifi) { true -> "Wi-Fi"; false -> stringResource(R.string.u180_mobile); null -> stringResource(R.string.u180_offline) }

@Composable private fun outcome(a: Attempt180): String = when { a.step == Step180.DONE -> stringResource(R.string.update_completed); a.why != null -> stringResource(a.why.text); else -> stringResource(a.step.text) }

@Composable
private fun One180(a: Attempt180, yes: String, no: String) {
    val c = LocalSignum.current; val locale = LocalConfiguration.current.locales[0]
    val done = a.step == Step180.DONE; val tone = if (done) Good180 else if (a.why != null && a.why != Why180.PAUSED) Bad180 else c.accent
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(c.surface).padding(14.dp).testTag("diag_update180_${a.at}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (done) Icons.Outlined.CheckCircle else if (a.why != null) Icons.Outlined.ErrorOutline else Icons.Outlined.Schedule, null, tint = tone, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text("${a.from} → ${a.to}", color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, locale).format(java.util.Date(a.at)), color = c.text2, fontSize = 12.5.sp)
            }
        }
        Text(outcome(a), color = tone, fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        // the way of an update in four parts; green is behind it, red is where it stopped
        val at = when (a.step) { Step180.START -> 0; Step180.DOWNLOAD -> 1; Step180.CHECK -> 2; Step180.INSTALL, Step180.ASKED -> 3; Step180.DONE -> 4 }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(4) { i -> Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (i < at) Good180 else if (i == at) tone else c.separator)) } }
        Text(stringResource(R.string.u180_reached, stringResource(a.step.text)), color = c.text2, fontSize = 12.5.sp, modifier = Modifier.padding(top = 5.dp, bottom = 4.dp))
        if (a.total > 0) Line180(stringResource(R.string.upd_step_download), "${FileIO.human(a.bytes)} / ${FileIO.human(a.total)} · ${(a.bytes * 100 / a.total).coerceIn(0, 100)} %")
        if (a.loadMs > 0) Line180(stringResource(R.string.u180_time), (a.loadMs / 1000).let { if (it < 60) "$it s" else "${it / 60} min ${it % 60} s" })
        Line180(stringResource(R.string.u180_net), net(a.wifi))
        a.fileOk?.let { Line180(stringResource(R.string.u180_file), if (it) "✓" else "✗", if (it) Good180 else Bad180) }
        Line180(stringResource(R.string.u180_free), FileIO.human(a.free)); Line180(stringResource(R.string.u180_saver), if (a.saver) yes else no)
        Line180(stringResource(R.string.u180_allowed), if (a.allowed) yes else no)
        a.detail?.let { Line180(stringResource(R.string.u180_answer), it) }
    }
}

@Composable
private fun Line180(name: String, value: String, tone: Color? = null) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(name, color = c.text2, fontSize = 13.5.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
        Text(value, color = tone ?: c.text, fontSize = 13.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.End, modifier = Modifier.widthIn(max = 210.dp))
    }
}
