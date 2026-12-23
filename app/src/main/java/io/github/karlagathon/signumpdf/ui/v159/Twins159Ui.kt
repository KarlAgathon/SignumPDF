package io.github.karlagathon.signumpdf.ui.v159

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karlagathon.signumpdf.R
import io.github.karlagathon.signumpdf.ui.components.SignumTopBar
import io.github.karlagathon.signumpdf.ui.components.fit157
import io.github.karlagathon.signumpdf.ui.home.DevFile
import io.github.karlagathon.signumpdf.ui.home.DeviceFiles
import io.github.karlagathon.signumpdf.ui.theme.Champagne
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Pure (tested): the same document more than once — the same bytes, whatever the files are called */
internal object Twins159 {
    private val known = java.util.concurrent.ConcurrentHashMap<String, String>()
    fun hash(f: File): String? = runCatching {
        val key = f.path + "|" + f.length() + "|" + f.lastModified()
        known[key] ?: run { val md = java.security.MessageDigest.getInstance("SHA-256"); f.inputStream().use { i -> val b = ByteArray(1 shl 16); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
            md.digest().joinToString("") { "%02x".format(it) }.also { known[key] = it } }
    }.getOrNull()
    /** only files of the same size are read at all; the oldest one of a group comes first */
    fun <T> find(files: List<T>, path: (T) -> String, size: (T) -> Long, time: (T) -> Long, hash: (T) -> String?): List<List<T>> =
        files.distinctBy(path).filter { size(it) > 0 }.groupBy(size).values.filter { it.size > 1 }.flatMap { g -> g.mapNotNull { f -> hash(f)?.let { it to f } }.groupBy({ it.first }, { it.second }).values }
            .filter { it.size > 1 }.map { g -> g.sortedBy(time) }.sortedByDescending { size(it.first()) * (it.size - 1) }
}

/** the pairs: one always stays, what is ticked goes to the Trash (and can come back from there) */
@Composable
internal fun Twins159Screen(groups: List<List<DevFile>>, onTrash: (List<String>) -> Unit, onClose: () -> Unit) = androidx.compose.ui.window.Dialog(onClose, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    var must by remember { mutableStateOf(false) }
    val fit = fit157(); var gone by remember(groups) { mutableStateOf(groups.flatMap { it.drop(1) }.map { it.path }.toSet()) }
    val stays = stringResource(R.string.d159_twin_stays); val one = stringResource(R.string.d159_twin_one)
    val day = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
    val row: @Composable (List<DevFile>, DevFile, Modifier) -> Unit = { g, f, m ->
        val off = f.path in gone; val s = RoundedCornerShape(20.dp)
        Row(m.clip(s).background(if (off) Color(0xFF151518) else Color(0xFF211D15)).border(if (off) 1.dp else 1.5.dp, if (off) Color(0xFF34343A) else Champagne.Soft, s)
            .clickable(role = Role.Checkbox) { must = false; if (off) gone = gone - f.path else if (g.count { it.path !in gone } > 1) gone = gone + f.path else must = true }
            .semantics { toggleableState = if (off) ToggleableState.On else ToggleableState.Off }.padding(horizontal = 12.dp, vertical = 9.dp).testTag("twin159"), verticalAlignment = Alignment.CenterVertically) {
            var b by remember(f.path) { mutableStateOf<android.graphics.Bitmap?>(null) }; LaunchedEffect(f.path) { b = withContext(Dispatchers.IO) { DeviceFiles.thumb(f.path, 160) } }
            Box(Modifier.size(44.dp, 58.dp).clip(RoundedCornerShape(6.dp)).background(Color.White)) { b?.takeIf { !it.isRecycled }?.let { Image(it.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) } }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(f.name.removeSuffix(".pdf"), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(f.folder + " · " + day.format(java.util.Date(f.modified)), color = Color(0xFFAAA69D), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (off) Tick159(true) else Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Lock, null, tint = Champagne.Soft, modifier = Modifier.size(18.dp)); Text(stays, color = Champagne.Soft, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 5.dp)) }
        }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF0A0A0B)).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).testTag("twins159")) {
        SignumTopBar(stringResource(R.string.d159_twins), onBack = onClose)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val wide = Modifier.widthIn(max = 1000.dp).fillMaxWidth()
            Text(stringResource(R.string.d159_twins_same), color = Color(0xFFC9C5BC), fontSize = 16.sp, modifier = wide)
            groups.forEachIndexed { i, g ->
                if (i > 0) Spacer(Modifier.height(8.dp))
                if (fit.one) g.chunked(2).forEach { two -> Row(wide.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) { two.forEach { row(g, it, Modifier.weight(1f).fillMaxHeight()) }; if (two.size == 1) Spacer(Modifier.weight(1f)) } }
                else g.forEach { row(g, it, wide) }
            }
        }
        if (!fit.low || must) Plate159(if (must) Icons.Outlined.Lock else Icons.Outlined.Delete, if (must) one else stringResource(R.string.d159_twins_back), null, "twins159_note", Modifier.align(Alignment.CenterHorizontally).widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 16.dp))
        Gold159(stringResource(R.string.d159_twins_go, gone.size), "twins159_go", Modifier.align(Alignment.CenterHorizontally).widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = if (fit.low) 6.dp else 14.dp), gone.isNotEmpty()) { onTrash(gone.toList()) }
    }
}
