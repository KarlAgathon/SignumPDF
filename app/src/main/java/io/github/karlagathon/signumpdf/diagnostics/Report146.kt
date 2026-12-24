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
