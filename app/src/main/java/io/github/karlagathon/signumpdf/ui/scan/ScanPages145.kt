package io.github.karlagathon.signumpdf.ui.scan

import io.github.karlagathon.signumpdf.ui.theme.Champagne
import io.github.karlagathon.signumpdf.ui.theme.choice152
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.scan.ScanFilter
import io.github.karlagathon.signumpdf.ui.components.SignumDialog
import io.github.karlagathon.signumpdf.ui.theme.LocalSignum

/**
 * 1.4.5 (owner's items 01–06): one "Pages" screen for a scan before it becomes a PDF — a grid of the pages with
 * big checkboxes; every action works on the ticked pages, or on the current page when nothing is ticked:
 * filter, automatic edges, rotation, brightness / contrast / quality, order, delete, share and save.
 */
internal class PagesActions145(
    val filter: (Set<Int>, ScanFilter) -> Unit,
    val autoEdges: (Set<Int>) -> Unit,
    val rotate: (Set<Int>, Int) -> Unit,
    val adjust: (Set<Int>, Int, Int, Int) -> Unit,
    val move: (Int, Int) -> Unit,
    val delete: (Set<Int>) -> Unit,
    val share: (Set<Int>) -> Unit,
    val save: (Set<Int>) -> Unit,
    val open: (Int) -> Unit,
)

/** 1.5.2: champagne on dark, its deep variant on the light theme (readable text) */
private val Gold145: Color @androidx.compose.runtime.Composable get() = io.github.karlagathon.signumpdf.ui.theme.LocalSignum.current.homeIcon

@Composable
internal fun ScanPagesSheet145(count: Int, current: Int, enabled: Boolean, labels: Map<ScanFilter, Int>,
                               thumb: @Composable (Int) -> android.graphics.Bitmap?, actions: PagesActions145, onClose: () -> Unit) {
    val c = LocalSignum.current
    var ticked by remember { mutableStateOf(setOf<Int>()) }
    var sheet by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    // nothing ticked = the current page (owner: "trenutna, odabrane ili sve")
    fun targets(): Set<Int> = ticked.filter { it in 0 until count }.toSet().ifEmpty { setOf(current.coerceIn(0, (count - 1).coerceAtLeast(0))) }
    BackHandler { if (sheet != null) sheet = null else onClose() }
    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing).testTag("scan_pages145")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { onClose() }.testTag("pages145_back"),
                contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = c.text) }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(stringResource(R.string.p145_pages_title), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(if (ticked.isEmpty()) stringResource(R.string.p145_none_ticked)
                    else stringResource(R.string.p145_ticked_n, ticked.size, count), color = c.text2, fontSize = 13.sp, maxLines = 2)
            }
            val all = ticked.size == count && count > 0
            Row(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).choice152(all, RoundedCornerShape(22.dp), c.surface, c.separator)
                .clickable(role = Role.Checkbox) { ticked = if (all) emptySet() else (0 until count).toSet() }
                .padding(horizontal = 14.dp).testTag("pages145_all"), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (all) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank, null,
                    tint = if (all) Champagne.Soft else c.text, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.p145_select_all), color = if (all) Champagne.Soft else c.text, fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
            }
        }
        LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(List(count) { it }) { i, _ ->
                val on = i in ticked
                val shape = RoundedCornerShape(14.dp)
                Column(Modifier.clip(shape).background(c.surface)
                    .border(if (on) 3.dp else 1.dp, if (on) Gold145 else if (i == current) c.text2 else c.separator, shape)
                    .clickable(enabled = enabled, role = Role.Checkbox) { ticked = if (on) ticked - i else ticked + i }
                    .padding(6.dp).testTag("pages145_page_$i")) {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(8.dp)).background(Color.White)) {
                        thumb(i)?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", color = if (on) Gold145 else c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        // order: arrows for anyone who cannot drag (owner, item 05)
                        Box(Modifier.size(36.dp).clip(CircleShape).clickable(enabled = enabled && i > 0, role = Role.Button) { actions.move(i, i - 1)
                            ticked = ticked.map { if (it == i) i - 1 else if (it == i - 1) i else it }.toSet() }
                            .testTag("pages145_left_$i"), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.p145_move_earlier), tint = if (i > 0) c.text else c.muted, modifier = Modifier.size(18.dp))
                        }
                        Box(Modifier.size(36.dp).clip(CircleShape).clickable(enabled = enabled && i < count - 1, role = Role.Button) { actions.move(i, i + 1)
                            ticked = ticked.map { if (it == i) i + 1 else if (it == i + 1) i else it }.toSet() }
                            .testTag("pages145_right_$i"), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, stringResource(R.string.p145_move_later), tint = if (i < count - 1) c.text else c.muted, modifier = Modifier.size(18.dp))
                        }
                        Icon(if (on) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank, null,
                            tint = if (on) Gold145 else c.text2, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
        // one row of large actions; on narrow phones it scrolls sideways
        LazyRow(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)) {
            val list: List<Triple<ImageVector, Int, () -> Unit>> = listOf(
                Triple(Icons.Outlined.Tune, R.string.scan_cat_enhance) { sheet = "filter" },
                Triple(Icons.Outlined.AutoFixHigh, R.string.p145_auto_edges) { actions.autoEdges(targets()) },
                Triple(Icons.AutoMirrored.Outlined.RotateRight, R.string.scan_rot_right) { actions.rotate(targets(), 90) },
                Triple(Icons.AutoMirrored.Outlined.RotateLeft, R.string.scan_rot_left) { actions.rotate(targets(), 270) },
                Triple(Icons.Outlined.WbSunny, R.string.p145_adjust) { sheet = "adjust" },
                Triple(Icons.Outlined.Share, R.string.share) { actions.share(targets()) },
                Triple(Icons.Outlined.Save, R.string.save) { actions.save(targets()) },
                Triple(Icons.Outlined.Delete, R.string.remove) { confirmDelete = true },
            )
            items(list) { (icon, label, run) ->
                val danger = icon == Icons.Outlined.Delete
                Column(Modifier.width(84.dp).heightIn(min = 72.dp).clip(RoundedCornerShape(16.dp)).background(c.surface)
                    .border(1.dp, Color(0xFF3C3624), RoundedCornerShape(16.dp))
                    .clickable(enabled = enabled && count > 0, role = Role.Button, onClick = run).padding(vertical = 8.dp, horizontal = 4.dp)
                    .testTag("pages145_act_$label"), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icon, null, tint = if (danger) Color(0xFFE5484D) else Gold145, modifier = Modifier.size(26.dp))
                    Text(stringResource(label), color = if (danger) Color(0xFFE5484D) else c.text, fontSize = 12.sp, maxLines = 2,
                        textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
    if (sheet == "filter") SignumDialog(stringResource(R.string.scan_cat_enhance), { sheet = null }) {
        Text(stringResource(R.string.p145_applies_to, targets().size), color = c.text2, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        ScanFilter.documentOrder.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { f ->
                    Box(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(c.surface)
                        .border(1.dp, Color(0xFF3C3624), RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button) { actions.filter(targets(), f); sheet = null }
                        .padding(horizontal = 10.dp).testTag("pages145_filter_${f.name.lowercase()}"), contentAlignment = Alignment.Center) {
                        Text(stringResource(labels.getValue(f)), color = c.text, fontSize = 14.sp, maxLines = 2, textAlign = TextAlign.Center)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    if (sheet == "adjust") {
        var b by remember { mutableIntStateOf(0) }
        var k by remember { mutableIntStateOf(0) }
        var s by remember { mutableIntStateOf(100) }
        SignumDialog(stringResource(R.string.p145_adjust), { sheet = null }, stringResource(R.string.p145_apply), {
            actions.adjust(targets(), b, k, s); sheet = null
        }) {
            Text(stringResource(R.string.p145_applies_to, targets().size), color = c.text2, fontSize = 13.sp)
            Text(stringResource(R.string.scan_brightness) + "  $b", color = c.text, modifier = Modifier.padding(top = 10.dp))
            Slider(b.toFloat(), { b = it.toInt() }, valueRange = -100f..100f, modifier = Modifier.testTag("pages145_brightness"))
            Text(stringResource(R.string.scan_contrast) + "  $k", color = c.text)
            Slider(k.toFloat(), { k = it.toInt() }, valueRange = -100f..100f, modifier = Modifier.testTag("pages145_contrast"))
            Text(stringResource(R.string.p145_quality) + "  $s %", color = c.text)
            Slider(s.toFloat(), { s = it.toInt() }, valueRange = 0f..100f, modifier = Modifier.testTag("pages145_quality"))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { b = 0; k = 0; s = 100 }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Check, null, tint = Gold145)
                Text(stringResource(R.string.p145_reset), color = Gold145, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
    if (confirmDelete) SignumDialog(stringResource(R.string.remove), { confirmDelete = false }, stringResource(R.string.remove), {
        confirmDelete = false
        val t = targets()
        ticked = emptySet()
        actions.delete(t)
    }, dismissLabel = stringResource(R.string.cancel)) {
        Text(stringResource(R.string.p145_delete_n, targets().size), color = c.text)
    }
}
