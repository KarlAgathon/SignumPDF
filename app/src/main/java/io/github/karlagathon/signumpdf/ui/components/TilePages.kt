package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.ui.theme.Dims
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** one named (or nameless) group of equally sized tiles */
internal class TileGroup<T>(val title: String?, val items: List<T>)

private class Line<T>(val title: String?, val items: List<T>)

private val GAP = 10.dp
private val PAD = 8.dp

/** every page holds whole rows only; a group that runs over starts the next page with its title again */
private fun <T> pack(groups: List<TileGroup<T>>, columns: Int, room: Float, tile: Float, header: Float, gap: Float): List<List<Line<T>>> {
    val pages = mutableListOf<MutableList<Line<T>>>(mutableListOf())
    var used = 0f
    groups.forEach { group ->
        var named = false
        group.items.chunked(columns).forEach { row ->
            fun need() = tile + (if (!named && group.title != null) header + gap else 0f) + (if (used > 0f) gap else 0f)
            if (used > 0f && used + need() > room + .5f) { pages.add(mutableListOf()); used = 0f; named = false }
            used += need()
            pages.last().add(Line(group.title.takeIf { !named }, row))
            named = true
        }
    }
    return pages
}

/**
 * 1.7.2 (owner): big tiles, all the same size, never cut. The height of a tile comes from the screen it is on,
 * and the list always comes to rest on a whole page of rows.
 * [target] is the height a tile would like to have, given the room of one page.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun <T> TilePages(
    groups: List<TileGroup<T>>,
    columns: Int,
    target: (room: Dp, cell: Dp) -> Dp,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
    tile: @Composable (item: T, height: Dp, modifier: Modifier) -> Unit,
) {
    val c = LocalSignum.current
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val font = density.fontScale
        val room = (maxHeight - PAD * 2).coerceAtLeast(1.dp)
        val header = (30f * font.coerceAtLeast(1f)).dp
        val cell = (maxWidth - Dims.margin * 2 - GAP * (columns - 1)) / columns
        val wanted = target(room, cell)
        val grouped = groups.any { it.title != null }
        // the tallest one tile may be and still stand whole on a page
        val most = (room - if (grouped) header + GAP else 0.dp).coerceAtLeast(1.dp)
        val best = (-15..15).map { (wanted * (1f + it / 100f)).coerceAtMost(most) }
            .minWith(compareBy<Dp> { pack(groups, columns, room.value, it.value, header.value, GAP.value).size }.thenBy { abs(it.value - wanted.value) })
        val height = best.value.let { floor(it) }.dp
        val pages = pack(groups, columns, room.value, height.value, header.value, GAP.value)
        val pagePx = constraints.maxHeight
        val page = with(density) { pagePx.toDp() }
        val snap = remember(scroll, pagePx, pages.size) {
            object : SnapLayoutInfoProvider {
                override fun calculateApproachOffset(velocity: Float, decayOffset: Float) = 0f
                override fun calculateSnapOffset(velocity: Float): Float {
                    val at = scroll.value.toFloat() / pagePx
                    val to = when { velocity > 400f -> floor(at) + 1f; velocity < -400f -> ceil(at) - 1f; else -> at.roundToInt().toFloat() }
                    return to.coerceIn(0f, (pages.size - 1).toFloat()) * pagePx - scroll.value
                }
            }
        }
        // after turning the phone (or when the bars come and go) the old position may lie between two pages.
        // It is put right only once the new length of the list is known: earlier it would be held to the old one.
        LaunchedEffect(scroll, pagePx, pages.size) {
            snapshotFlow { scroll.maxValue }.collect { most ->
                if (most != Int.MAX_VALUE) scroll.scrollTo((scroll.value.toFloat() / pagePx).roundToInt().coerceIn(0, pages.size - 1) * pagePx)
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(scroll, flingBehavior = rememberSnapFlingBehavior(snap))) {
            pages.forEach { lines ->
                Column(Modifier.fillMaxWidth().height(page).padding(horizontal = Dims.margin, vertical = PAD),
                    verticalArrangement = Arrangement.spacedBy(GAP)) {
                    lines.forEach { line ->
                        line.title?.let {
                            Box(Modifier.fillMaxWidth().height(header), contentAlignment = Alignment.BottomStart) {
                                Text(it.uppercase(), color = c.accent, fontSize = 15.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                                    modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                        Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                            line.items.forEach { tile(it, height, Modifier.weight(1f).fillMaxHeight()) }
                            repeat(columns - line.items.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        // small dots: there is more above or below
        if (pages.size > 1) Column(Modifier.align(Alignment.CenterEnd).padding(end = 5.dp).testTag("tile_dots"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val now = (scroll.value.toFloat() / pagePx).roundToInt()
            repeat(pages.size) { Box(Modifier.size(6.dp).clip(CircleShape).background(if (it == now) c.accent else c.cardOutline)) }
        }
    }
}

/** the face of every big tile: rounded, a gold edge on top */
@Composable
internal fun Modifier.bigTile(run: () -> Unit, edge: Boolean = false): Modifier {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(18.dp)
    val gold = c.accent
    return clip(shape).background(c.surface).border(if (edge) 1.5.dp else 1.dp, if (edge) gold else c.cardOutline, shape)
        .drawWithContent {
            drawContent()
            val w = 2.5.dp.toPx()
            clipRect(bottom = 16.dp.toPx()) {
                drawRoundRect(gold.copy(alpha = .65f), topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w), cornerRadius = CornerRadius(17.dp.toPx()), style = Stroke(w))
            }
        }
        .clickable(role = Role.Button, onClick = run)
}

/** how much pictures and names grow or shrink with the height of their tile */
internal fun tileScale(height: Dp): Float = (height.value / 146f).coerceIn(.8f, 1.25f)

/** 1.7.2 (approved 25.12.2026, "A without glow"), Settings: a gold rim that catches the light, no glow */
@Composable
internal fun Modifier.goldTile(run: () -> Unit): Modifier {
    val c = LocalSignum.current
    val shape = RoundedCornerShape(22.dp)
    val face = if (c.dark) Brush.verticalGradient(listOf(Color(0xFF1B1A17), Color(0xFF141413))) else SolidColor(c.surface)
    val rim = if (c.dark) Brush.linearGradient(0f to Color(0xFFF7DFA0), .35f to Color(0xFF8A6A2C), .65f to Color(0xFF3B3220), 1f to Color(0xFFC9A464))
        else SolidColor(c.accent)
    return clip(shape).background(face).border(1.5.dp, rim, shape).clickable(role = Role.Button, onClick = run)
}

/** the picture of a setting stands in a thin gold ring */
@Composable
internal fun GoldRing(icon: ImageVector, size: Dp) {
    val c = LocalSignum.current
    Box(Modifier.size(size).clip(CircleShape).background(if (c.dark) Color(0xFF1F1C14) else c.surface2)
        .border(1.5.dp, if (c.dark) Color(0xFFB8944F) else c.accent, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (c.dark) Color(0xFFF6DC9B) else c.accent, modifier = Modifier.size(size * .58f))
    }
}
