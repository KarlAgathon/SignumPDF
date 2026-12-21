package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 1.4.9 (owner 21.12.2026: "one row I can scroll left and right without end"): a row that repeats its items, so a
 * swipe never hits a wall. With few items (everything fits) it is a plain row.
 */
object Loop149 {
    /** a start index in the middle of the virtual list that shows item 0 first */
    fun start(n: Int): Int = if (n <= 0) 0 else (LOOP_COUNT / 2) - ((LOOP_COUNT / 2) % n)
    fun item(i: Int, n: Int): Int = if (n <= 0) 0 else ((i % n) + n) % n
    const val LOOP_COUNT = 100_000
}

@Composable
internal fun <T> LoopRow149(items: List<T>, loop: Boolean = items.size > 4, gap: Dp = 6.dp, tag: String = "loop149",
                            itemContent: @Composable (T) -> Unit) {
    val n = items.size
    val state = rememberLazyListState(if (loop) Loop149.start(n) else 0)
    LazyRow(Modifier.fillMaxWidth().testTag(tag), state = state, contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Top) {
        if (loop) items(Loop149.LOOP_COUNT) { i -> itemContent(items[Loop149.item(i, n)]) }
        else items(n) { i -> itemContent(items[i]) }
    }
}
