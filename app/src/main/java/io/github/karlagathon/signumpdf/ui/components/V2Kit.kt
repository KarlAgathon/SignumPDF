package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/**
 * 1.4.0 design kit (owner 15./16.12.2026): nothing tiny, proportional, a little colour to make choices clear.
 * Big colour cards for "how", numbered gold steps, chips that say what they do, one gold button naming the action.
 */
object V2 {
    val Blue = Color(0xFF7FB0FF)
    val Green = Color(0xFF4ADE80)
    val Purple = Color(0xFFB79CFF)
    val Orange = Color(0xFFFFB067)
    val Red = Color(0xFFFF8A8E)
    val Gold = Color(0xFFE2C98F)
    val Gray = Color(0xFFCFCFCF)
}

/** 1.5.9 (owner: gold, black, white): choices no longer differ by colour; only a warning stays red */
private fun calm159(t: Color): Color = if (t == V2.Red) t else V2.Gold

/** Gold capital section label ("KOLIKO SMANJITI"), optional muted text on the right. */
@Composable
fun V2Label(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    val c = LocalSignum.current
    Row(modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp, start = 2.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), color = c.accent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, color = V2.Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Numbered step header: gold circle with the number, bold title, optional status on the right. */
@Composable
fun V2Step(n: Int, title: String, trailing: String? = null) {
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
            Text(n.toString(), color = Color(0xFF111111), fontWeight = FontWeight.Black, fontSize = 15.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(title, color = c.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, color = V2.Gold, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

/**
 * Big colour card for one way of doing something (Compress level, Split mode, OCR output…): coloured icon box,
 * title, short explanation, optional right part (estimate) and a radio mark.
 */
@Composable
fun V2Card(icon: ImageVector, title: String, desc: String?, tint: Color, selected: Boolean, modifier: Modifier = Modifier,
           badge: String? = null, right: (@Composable () -> Unit)? = null, radio: Boolean = true, onClick: () -> Unit) {
    @Suppress("NAME_SHADOWING") val tint = calm159(tint)
    val c = LocalSignum.current
    val shape = RoundedCornerShape(20.dp)
    Row(modifier.fillMaxWidth().clip(shape).background(tint.copy(alpha = if (c.dark) .10f else .14f))
        .border(1.5.dp, if (selected) tint else Color.Transparent, shape)
        .semantics { this.selected = selected }
        .clickable(role = Role.RadioButton, onClick = onClick).heightIn(min = 72.dp).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(54.dp).clip(RoundedCornerShape(16.dp)).background(tint.copy(alpha = .22f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (c.dark) tint else tint.darken(), modifier = Modifier.size(28.dp))
        }
        Column(Modifier.weight(1f)) {
            // 1.8.5: a long name is never broken in the middle of a word: then the small sign goes into the next line
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Text(title, color = c.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.5.sp)
                if (badge != null) Text(badge.uppercase(), color = Color(0xFF0B0B0B), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(tint).padding(horizontal = 6.dp, vertical = 2.dp))
            }
            if (desc != null) Text(desc, color = c.text2, fontSize = 13.sp, modifier = Modifier.padding(top = 3.dp))
        }
        right?.invoke()
        if (radio) Box(Modifier.size(26.dp).clip(CircleShape).background(if (selected) tint else Color.Transparent)
            .border(2.dp, if (selected) tint else c.muted, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Icon(Icons.Outlined.Check, null, tint = Color(0xFF0B0B0B), modifier = Modifier.size(16.dp))
        }
    }
}

/** Equal tile in a grid row (Ova / Sve / Od–do, Mala / Srednja / Velika…): big label, small muted line. */
@Composable
fun V2Tile(title: String, sub: String? = null, selected: Boolean, modifier: Modifier = Modifier, icon: ImageVector? = null,
           tint: Color? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(15.dp)
    Column(modifier.clip(shape).background(if (selected) c.accent.copy(alpha = .12f) else (tint?.copy(alpha = .12f) ?: c.surface))
        .border(1.5.dp, if (selected) c.accent else if (tint != null) Color.Transparent else c.cardOutline, shape)
        .semantics { this.selected = selected }
        .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick).heightIn(min = 58.dp).padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (icon != null) Icon(icon, null, tint = tint ?: c.accent, modifier = Modifier.size(24.dp).padding(bottom = 2.dp))
        AdaptiveLabel(title, if (!enabled) c.muted else if (selected) V2.Gold else (tint ?: c.text), maxSp = 15f, minSp = 11f)
        if (sub != null) Text(sub, color = c.muted, fontSize = 11.5.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** A coloured action button with icon above the label (Otvori / Podijeli / Kopiraj…). */
@Composable
fun V2Action(icon: ImageVector, label: String, tint: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    @Suppress("NAME_SHADOWING") val tint = calm159(tint)
    val c = LocalSignum.current
    Column(modifier.clip(RoundedCornerShape(17.dp)).background(tint.copy(alpha = .15f)).clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 70.dp).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = if (c.dark) tint else tint.darken(), modifier = Modifier.size(25.dp))
        Spacer(Modifier.size(4.dp))
        AdaptiveLabel(label, if (c.dark) tint else tint.darken(), maxSp = 13.5f, minSp = 10f)
    }
}

/** Row of equally wide [V2Action]s. */
@Composable
fun V2ActionRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/** Coloured chip (filter / quick choice). */
@Composable
fun V2Chip(label: String, selected: Boolean, tint: Color? = null, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    @Suppress("NAME_SHADOWING") val tint = tint?.let(::calm159)
    val c = LocalSignum.current
    val shape = RoundedCornerShape(13.dp)
    val col = tint ?: c.text
    Row(modifier.clip(shape).background(if (tint != null) tint.copy(alpha = .14f) else if (selected) c.accent.copy(alpha = .12f) else c.surface)
        .border(1.5.dp, if (selected) (tint ?: c.accent) else if (tint == null) c.cardOutline else Color.Transparent, shape)
        .semantics { this.selected = selected }
        .clickable(role = Role.Checkbox, onClick = onClick).heightIn(min = 42.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, tint = if (c.dark) col else col.darken(), modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(label, color = if (tint == null && selected) V2.Gold else if (c.dark) col else col.darken(), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1)
    }
}

/** Gold dashed-looking note with an icon (short explanations; never a warning that blocks). */
@Composable
fun V2Note(text: String, icon: ImageVector = Icons.Outlined.Info, tint: Color = V2.Gold, modifier: Modifier = Modifier) {
    val c = LocalSignum.current
    Row(modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = .08f))
        .border(1.dp, tint.copy(alpha = .45f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = if (c.dark) tint else tint.darken(), modifier = Modifier.size(22.dp))
        Text(text, color = c.text2, fontSize = 13.sp)
    }
}

/** Result line "Dobićeš 92 PDF datoteke". */
@Composable
fun V2Result(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    val c = LocalSignum.current
    Row(modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(16.dp)).background(c.accent.copy(alpha = .10f))
        .border(1.dp, c.accent.copy(alpha = .4f), RoundedCornerShape(16.dp)).padding(13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(24.dp))
        Text(text, color = if (c.dark) V2.Gold else c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Card with a header icon, title and explanation — top of a sheet ("Prepoznaj tekst / Sken postaje tekst…"). */
@Composable
fun V2Header(icon: ImageVector, title: String, desc: String?, tint: Color = V2.Gold) {
    @Suppress("NAME_SHADOWING") val tint = calm159(tint)
    val c = LocalSignum.current
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (c.dark) tint else tint.darken(), modifier = Modifier.size(26.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
            if (desc != null) Text(desc, color = c.text2, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** The one big gold button that names what it does. */
@Composable
fun V2Go(label: String, icon: ImageVector? = null, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    SButton(label, onClick, modifier.fillMaxWidth().heightIn(min = 56.dp), icon = icon, enabled = enabled, primary = true)
}

/** Simple grouped card (Security groups etc.). */
@Composable
fun V2Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalSignum.current
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).border(1.dp, c.cardOutline, RoundedCornerShape(20.dp))
        .padding(horizontal = 12.dp, vertical = 4.dp), content = content)
}

/** Light theme: the pastel tints are too pale on white; use a darker shade there. */
private fun Color.darken(): Color = Color(red * .62f, green * .62f, blue * .62f, alpha)
