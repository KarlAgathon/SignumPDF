package io.github.karlagathon.signumpdf.ui.workspace

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * 1.4.7 (owner 21.12.2026: "nemam select all"): Android's own text toolbar hides "Select all" when the long-press
 * already covers the word it thinks is the whole text (e.g. "13.12.26"). SIGNUM has its own button in the text menu;
 * the open text field listens to [tick] and selects all of its text.
 */
object SelectAll147 {
    var tick by mutableIntStateOf(0)
    /** what the last [tick] asks for: true = select everything, false = 1.4.9 collapse the selection */
    var all = true
        private set
    fun request() { all = true; tick++ }

    /**
     * 1.4.9 (owner 21.12.2026: "Copy / Paste / Cut stays wherever I tap"): a tap anywhere else (page, menu, other box)
     * collapses the selection of the open text field, so Android's bubble closes at once; the caret stays.
     */
    fun collapse() { all = false; tick++ }

    @Volatile private var selectedAt = 0L
    /** the field's own gestures (long press, double tap) just made a selection: a touch then must not undo it */
    fun seen(v: TextFieldValue) { if (!v.selection.collapsed) selectedAt = android.os.SystemClock.uptimeMillis() }
    fun justSelected(): Boolean = android.os.SystemClock.uptimeMillis() - selectedAt < 450

    /** the whole text selected */
    fun all(v: TextFieldValue): TextFieldValue = v.copy(selection = TextRange(0, v.text.length))

    /**
     * Selection of PDF text, one step wider: the word → its whole line → the whole page.
     * [lineOf] gives the first and last char index of the line that holds a char.
     */
    fun widen(a: Int, b: Int, count: Int, lineOf: (Int) -> Pair<Int, Int>): Pair<Int, Int> {
        if (count <= 0) return a to b
        val lo = minOf(a, b).coerceIn(0, count - 1); val hi = maxOf(a, b).coerceIn(0, count - 1)
        val (la, _) = lineOf(lo); val (_, lb) = lineOf(hi)
        return if (la < lo || lb > hi) la to lb else 0 to count - 1
    }

    /** chars on one line: their vertical centres lie inside the band of the given char */
    fun lineOf(tops: FloatArray, bottoms: FloatArray, i: Int): Pair<Int, Int> {
        val n = tops.size
        fun same(j: Int): Boolean {
            val c = (tops[j] + bottoms[j]) / 2f
            val h = (bottoms[i] - tops[i]).coerceAtLeast(1f)
            return c >= tops[i] - h * .25f && c <= bottoms[i] + h * .25f
        }
        var s = i; while (s > 0 && same(s - 1)) s--
        var e = i; while (e < n - 1 && same(e + 1)) e++
        return s to e
    }
}

/** in an open text field: selects everything when the menu's "Select all" is tapped */
@Composable
internal fun SelectAllListener147(onCollapse: () -> Unit = {}, onFocus: () -> Unit = {}, onAll: () -> Unit) {
    val start = remember { SelectAll147.tick }
    val t = SelectAll147.tick
    LaunchedEffect(t) {
        if (t == start) return@LaunchedEffect
        if (SelectAll147.all) {
            // 1.4.10 (owner 21.12.2026 17:55: still no blue over the text): a field draws its selection only while it
            // has the focus — focus first, wait for it, then select (twice, so a late focus change cannot undo it)
            onFocus()
            androidx.compose.runtime.withFrameNanos { }
            onAll()
            androidx.compose.runtime.withFrameNanos { }
            kotlinx.coroutines.delay(60)
            onFocus()
            onAll()
        } else if (!SelectAll147.justSelected()) onCollapse()
    }
}

/** the selection made smaller to a caret at its end (no Copy / Paste / Cut bubble) */
internal fun collapsed(v: TextFieldValue): TextFieldValue =
    if (v.selection.collapsed) v else v.copy(selection = TextRange(v.selection.end))

/** 1.4.10: the selection is always drawn clearly blue over the text, with gold handles */
internal val SelectionColors149 = androidx.compose.foundation.text.selection.TextSelectionColors(
    handleColor = androidx.compose.ui.graphics.Color(0xFFE2C98F),
    backgroundColor = androidx.compose.ui.graphics.Color(0x804A90E2))
