package io.github.karlagathon.signumpdf.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import io.github.karlagathon.signumpdf.R

/**
 * 1.6.5 (owner 25.12.2026): one system for every menu. At most four entries and More on a bar; what is behind More, and every
 * panel of choices, takes two rows and scrolls up and down. A phone lying down has one row only, so the page stays in sight.
 */
internal object Menu165 {
    const val FRONT = 4
    /** Pure (tested): what stands on the bar and what waits under More */
    fun <T> split(all: List<T>): Pair<List<T>, List<T>> = if (all.size <= FRONT + 1) all to emptyList() else all.take(FRONT) to all.drop(FRONT)
    /** these take something away, so they are always red */
    val RED = setOf("delete", "remove", "erase", "x_erase", "sig_remove", "remove_now")
    val Red = Color(0xFFFF5A52)
    /** what a held entry says about itself; null = its name is enough */
    fun explain(key: String): Int? = when (key) {
        "move" -> R.string.h165_move
        "copy" -> R.string.h165_copy
        "delete", "remove" -> R.string.h165_delete
        "arrange" -> R.string.h165_layers
        "pages" -> R.string.h165_repeat
        "hide" -> R.string.h165_minimize
        "cover" -> R.string.h165_cover
        "ink" -> R.string.h165_ink
        "swap" -> R.string.h165_swap
        "note" -> R.string.h165_note
        else -> null
    }
}

/** how many rows of a panel are seen */
@Composable
internal fun rows165(): Int = if (LocalConfiguration.current.screenHeightDp < 500) 1 else 2

/** cells of one width in rows; more than fit are reached by scrolling, a strip of the next row shows that there is more */
@Composable
internal fun Grid165(count: Int, columns: Int, row: Int, modifier: Modifier = Modifier, cell: @Composable (Int, Modifier) -> Unit) {
    val seen = rows165()
    val lines = (count + columns - 1) / columns.coerceAtLeast(1)
    Column(modifier.fillMaxWidth().heightIn(max = (row * seen + if (lines > seen) 16 else 0).dp).verticalScroll(rememberScrollState())) {
        (0 until count).chunked(columns.coerceAtLeast(1)).forEach { line ->
            Row(Modifier.fillMaxWidth()) {
                line.forEach { i -> cell(i, Modifier.weight(1f)) }
                repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** the frame of the panel that stands above a bar */
internal fun Modifier.panel165(): Modifier = this.padding(horizontal = 6.dp, vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF151518)).border(1.dp, Color(0xFF34343A), RoundedCornerShape(16.dp))
