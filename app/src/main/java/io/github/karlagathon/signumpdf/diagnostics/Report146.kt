package io.github.karlagathon.signumpdf.diagnostics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/**
 * 1.4.6 item 8 (owner 21.12.2026, mockup "SIGNUM_1.4.6_Pregled_izvjestaja"): the report preview in gold, black and
 * white — a summary card with the four numbers that matter, then the report's own sections, each folded with a short
 * line and opened with a tap. The numbers are read from the report text itself; a value that is not there shows "—".
 */
internal object ReportParse {
    data class Section(val name: String, val lines: List<String>)

    fun sections(report: String): List<Section> {
        val out = ArrayList<Section>(); var name = ""; var cur = ArrayList<String>()
        for (raw in report.lines()) {
            val l = raw.trimEnd()
            if (l.startsWith("[") && l.endsWith("]")) { if (name.isNotEmpty() || cur.isNotEmpty()) out += Section(name, cur); name = l.trim('[', ']'); cur = ArrayList() }
            else if (l.isNotBlank()) cur += l
        }
        if (name.isNotEmpty() || cur.isNotEmpty()) out += Section(name, cur)
        return out
    }

    /** "key=value" anywhere in a line, also after "; " (e.g. "coverage=DAY; recorded_sessions=41") */
    fun value(report: String, key: String): String? = report.lineSequence().flatMap { it.split(';').asSequence() }.map { it.trim() }
        .firstOrNull { it.startsWith("$key=") }?.substringAfter('=')?.trim()?.takeIf { it.isNotEmpty() && it != "N/A" }
}

@Composable
internal fun ReportPreview146(report: String) {
    val c = LocalSignum.current
    val gold = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.homeIcon
    val all = remember(report) { ReportParse.sections(report) }
    val head = all.firstOrNull { it.name.isEmpty() }
    val parts = all.filter { it.name.isNotEmpty() }
    fun v(k: String) = ReportParse.value(report, k)
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(22.dp)).background(c.surface2).padding(16.dp).testTag("report146_summary")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(SUMMARY_FMT.format(v("app_version") ?: "—", v("version_code") ?: "—"), color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            v("recorded_sessions")?.let { Text(stringResource(R.string.d146_sessions, it), color = c.text2, fontSize = 12.sp) }
        }
        HorizontalDivider(Modifier.padding(vertical = 10.dp), color = c.separator)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                v("observed_crashes") to R.string.d146_crashes,
                v("observed_anrs") to R.string.d146_freezes,
                v("pss_avg_mib")?.let { "%.0f MB".format(java.util.Locale.ROOT, it.toDoubleOrNull() ?: return@let null) } to R.string.d146_memory,
                v("average_core_equivalent_percent")?.let { "%.0f %%".format(java.util.Locale.ROOT, it.toDoubleOrNull() ?: return@let null) } to R.string.d146_cpu,
            ).forEach { (value, label) ->
                Column(Modifier.weight(1f)) {
                    Text(value ?: "—", color = if (value == "0") gold else c.text, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1)
                    Text(stringResource(label), color = c.text2, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
    head?.lines?.takeIf { it.isNotEmpty() }?.let { lines -> Fold(stringResource(R.string.d146_general), lines.size, lines, false) }
    parts.forEachIndexed { i, p -> Fold(p.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }, p.lines.size, p.lines, i == 0) }
}

@Composable
private fun Fold(title: String, count: Int, lines: List<String>, startOpen: Boolean) {
    val c = LocalSignum.current
    val gold = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.homeIcon
    var open by remember(title) { mutableStateOf(startOpen) }
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(shape).background(c.surface2)
        .border(if (open) 1.5.dp else 0.dp, if (open) gold else Color.Transparent, shape)) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 14.dp, vertical = 12.dp).testTag("report146_fold"),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(lines.firstOrNull()?.take(48) ?: "", color = c.text2, fontSize = 12.sp, maxLines = 1)
            }
            Text("$count", color = c.text2, fontSize = 12.sp, modifier = Modifier.padding(end = 6.dp))
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = gold)
        }
        if (open) Column(Modifier.fillMaxWidth().background(Color(0xFF101012)).padding(12.dp)) {
            lines.forEach { Text(it, color = c.text, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace) }
        }
    }
}

private const val SUMMARY_FMT = "SIGNUM %1\$s · build %2\$s"
