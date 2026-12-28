package io.github.karlagathon.signumpdf.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R

/** Pure (tested): how far under the middle of a room of [w] to [h] the words stand; null = the page fills it, so they stand at its lower edge on a dark ground */
internal object Under183 {
    fun of(w: Float, h: Float, ratio: Float, need: Float): Float? {
        if (w <= 0f || h <= 0f || ratio <= 0f || !ratio.isFinite()) return null
        val page = minOf(h, w / ratio); val free = (h - page) / 2
        return if (free >= need) page / 2 + need / 2 else null
    }
}

/** 1.8.3 (approved 28.12.2026): "Polishing…" under the scan while its picture is finished, then a short green "Done" that goes by itself */
@Composable
internal fun BoxScope.Polish183(working: Boolean, page: Any, ratio: Float, room: Boolean) {
    var was by remember(page) { mutableStateOf(false) }; var done by remember(page) { mutableStateOf(false) }
    LaunchedEffect(page, working) {
        // what is over in a moment says nothing, and no "Done" for what nobody saw
        if (working) { done = false; kotlinx.coroutines.delay(200); was = true }
        else if (was) { was = false; done = true; kotlinx.coroutines.delay(1300); done = false }
    }
    if (!(working && was) && !done) return
    BoxWithConstraints(Modifier.matchParentSize().padding(8.dp)) {
        val y = Under183.of(maxWidth.value, maxHeight.value, ratio, 44f)
        if (y == null && !room) return@BoxWithConstraints
        Row((if (y != null) Modifier.align(Alignment.Center).offset(y = y.dp) else Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xE61A1916)).padding(horizontal = 14.dp, vertical = 7.dp))
            .semantics { liveRegion = LiveRegionMode.Polite }.testTag(if (done) "scan183_done" else "scan160_wait"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { if (done) Icon(Icons.Outlined.Check, null, tint = Color(0xFF5FD08A), modifier = Modifier.size(20.dp)) else Wait178(Modifier.size(18.dp), Gold149, 2.5.dp) }
            Text(stringResource(if (done) R.string.done else R.string.s183_polish), color = if (done) Color(0xFF8FE0AE) else Color(0xFFF0DDAE), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
