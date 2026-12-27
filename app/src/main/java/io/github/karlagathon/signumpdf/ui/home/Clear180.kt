package io.github.karlagathon.signumpdf.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/** 1.8.0 (owner 27.12.2026, "broom A"): the same slanted broom wherever a list is cleared */
internal val Broom180: ImageVector by lazy {
    ImageVector.Builder("Broom180", 24.dp, 24.dp, 24f, 24f).apply {
        listOf("M20.5 3.5L13.8 10.2", "M11.3 8.8L15.2 12.7", "M11.3 8.8C8.5 10.3 5.8 11 3.2 11.3C3.8 15.5 7.5 20 12.7 20.8C13 18.2 13.7 15.5 15.2 12.7Z", "M6.3 14.8L9 12.8M9.3 18L11.5 15.3").forEach {
            addPath(addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) }
    }.build()
}
internal val Soft180 = Color(0xFFF0786F)

@Composable
internal fun ClearKey180(tag: String, run: () -> Unit) {
    val dark = LocalSignum.current.dark; val tone = if (dark) Soft180 else Color(0xFFB3362D); val shape = RoundedCornerShape(19.dp)
    Box(Modifier.heightIn(min = 48.dp).clickable(androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, role = Role.Button, onClick = run).testTag(tag), contentAlignment = Alignment.Center) {
        Row(Modifier.heightIn(min = 38.dp).clip(shape).background(if (dark) Color(0xFF211413) else Color(0xFFFBE9E7)).border(1.dp, if (dark) Color(0xFF5B2A27) else Color(0xFFE5B5B0), shape).padding(start = 11.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Broom180, null, tint = tone, modifier = Modifier.size(21.dp))
            Text(stringResource(R.string.recents_clear), color = tone, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 7.dp)) } }
}
